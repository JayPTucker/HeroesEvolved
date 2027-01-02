package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a body (or one layer of it, or one thing it holds) that isn't simply standing in the world: someone in a cutscene,
 * a copy, a shape worn, a body burning. Whatever other mods hang on a body is drawn with it, and some of it only works on
 * a real player in the real world. If it fails, that much is left out and the rest of the picture is drawn: <b>every call of
 * a renderer for a body of ours goes through here</b> ({@code tools/shared-buffers.py} looks for one that doesn't).
 *
 * <p>Catching alone isn't enough. What failed may have left the pose deeper than it was ("Pose stack not empty" at the end
 * of the frame) and half a corner in a buffer ("Missing elements in vertex" when that buffer is drawn), so both are put
 * right.</p>
 */
public final class Careful {
    public interface Drawing { void into(MultiBufferSource buffers); }

    /** What has failed, and how often, since the game started. */
    private static final Map<String, Integer> FAILED = new LinkedHashMap<>();

    private Careful() {}

    /** Runs {@code drawing}, and says whether it worked. {@code what} (an entity, a layer, a name) is only for the log. */
    public static boolean draw(Object what, PoseStack pose, MultiBufferSource buffers, Drawing drawing) {
        PoseStack.Pose was = pose.last();
        Kept kept = new Kept(buffers);
        try {
            drawing.into(kept);
            return true;
        } catch (RuntimeException | LinkageError failed) {
            for (VertexConsumer half : kept.given) finish(half);
            while (pose.last() != was && !pose.clear()) pose.popPose();
            failed(name(what), failed);
            return false;
        }
    }

    /** Says so in the log once: it will fail every frame it is drawn in. */
    static void failed(String name, Throwable failed) {
        if (FAILED.merge(name, 1, Integer::sum) == 1) HeroesEvolved.LOGGER.warn("{} can't be drawn in a cutscene or an effect, and is left out of it", name, failed);
    }

    private static int inside;
    /** Runs {@code drawing} with every layer of every body in it drawn so: for the game's own code that takes no buffers from us, as a portrait's in a screen. */
    public static void layers(Runnable drawing) {
        inside++;
        try { drawing.run(); } finally { inside--; }
    }
    /** Whether a layer that is drawn into {@code buffers} now is one of ours to be careful with ({@code mixin/BurntLayerMixin}). */
    public static boolean needed(MultiBufferSource buffers) { return inside > 0 || buffers instanceof Through; }

    /** What has failed, and how often. Nothing should: the game without the other mods' faults, and ours, never fails here. */
    public static Map<String, Integer> failed() { return Map.copyOf(FAILED); }

    private static String name(Object what) {
        if (what instanceof Entity e) return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        return what instanceof RenderLayer<?, ?> ? what.getClass().getName() : String.valueOf(what);
    }

    /** Gives a corner that was begun whatever it still lacks. One that lacks nothing is left as it is. */
    private static void finish(VertexConsumer out) {
        quietly(() -> out.setColor(0, 0, 0, 0));
        quietly(() -> out.setUv(0, 0));
        quietly(() -> out.setUv1(0, 10));
        quietly(() -> out.setUv2(0, 0));
        quietly(() -> out.setNormal(0, 1, 0));
    }
    private static void quietly(Runnable set) { try { set.run(); } catch (RuntimeException over) { /* Its buffer is drawn already, and there is nothing to finish. */ } }

    /** Remembers every buffer it was asked for. */
    private static final class Kept extends Through {
        private final List<VertexConsumer> given = new ArrayList<>(8);
        Kept(MultiBufferSource inner) { super(inner); }
        @Override public VertexConsumer getBuffer(RenderType type) {
            VertexConsumer out = inner.getBuffer(type);
            if (given.isEmpty() || given.getLast() != out) given.add(out);
            return out;
        }
    }
}
