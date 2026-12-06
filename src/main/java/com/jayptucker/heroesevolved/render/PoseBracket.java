package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Bends a body inside its own render (a fighting turn, a flyer's pitch, a skater's lean, a carried body) without a push
 * of our own, so the pose stack can never be left deeper than it was.
 * <p>
 * A pose pushed in a render's Pre event and popped in its Post is only popped if Post comes, and Post never comes when a
 * later handler cancels the render (ours: a shapeshifter's stand-in, a speedster's cyclone, a dialogue, a rewind; or
 * another mod's). Pushes counted by entity id also go wrong when the same player is rendered inside their own render (a
 * finisher's body copies do exactly that): the inner Post cleared the id and the outer one never popped. Either way the
 * frame ended one entry deep and the game stopped with "Pose stack not empty" (December 2026, the Wither fight in the MCA
 * test pack). So a bend is laid onto the entry already on top, after remembering its matrices, and the render's Post
 * writes them back into that same entry. A cancelled render's entry is popped by whoever pushed it, so nothing is left
 * over whether Post comes or not.
 * <p>
 * Several handlers may bend one render ({@link #open} keeps the entry once); {@link #close} restores the entry that is on
 * top at Post, which is the one that render opened, so a render nested inside another of the same body closes only its
 * own.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PoseBracket {
    /** Which render a bend belongs to: a player's render ({@code RenderPlayerEvent}) or the living render inside it. */
    public enum Kind { PLAYER, LIVING }

    private record Saved(PoseStack.Pose entry, Matrix4f pose, Matrix3f normal) {}

    /** Per body and kind, the entries bent and not yet given back, innermost render first. */
    private static final Map<Long, ArrayDeque<Saved>> OPEN = new HashMap<>();

    private PoseBracket() {}

    /** Before laying a bend onto {@code stack} for {@code entity}'s render: remembers the top entry as it is, once. */
    public static void open(PoseStack stack, Entity entity, Kind kind) {
        PoseStack.Pose top = stack.last();
        ArrayDeque<Saved> open = OPEN.computeIfAbsent(key(entity, kind), k -> new ArrayDeque<>());
        if (!open.isEmpty() && open.peek().entry() == top) return;
        open.push(new Saved(top, new Matrix4f(top.pose()), new Matrix3f(top.normal())));
    }

    /** At the render's Post: writes the bent entry back as it was. Safe to call from every handler that bent it. */
    public static void close(PoseStack stack, Entity entity, Kind kind) {
        ArrayDeque<Saved> open = OPEN.get(key(entity, kind));
        if (open == null || open.isEmpty() || open.peek().entry() != stack.last()) return;
        Saved saved = open.pop();
        saved.entry().pose().set(saved.pose());
        saved.entry().normal().set(saved.normal());
        if (open.isEmpty()) OPEN.remove(key(entity, kind));
    }

    /** Whether {@code entity}'s render of this kind has bent the entry now on top of {@code stack}. */
    public static boolean bent(PoseStack stack, Entity entity, Kind kind) {
        ArrayDeque<Saved> open = OPEN.get(key(entity, kind));
        return open != null && !open.isEmpty() && open.peek().entry() == stack.last();
    }

    private static long key(Entity entity, Kind kind) {
        return ((long) entity.getId() << 1) | kind.ordinal();
    }

    /** What a cancelled render left open belongs to entries already popped: forget it once the frame is drawn. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) { OPEN.clear(); }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) OPEN.clear();
    }
}
