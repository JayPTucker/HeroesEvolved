package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws lightning the way vanilla draws its own bolts: untextured quads in the additive lightning
 * render type, so overlapping layers add up to a glow instead of stacking into a grey ribbon. Each
 * stroke is one continuous camera-facing ribbon along a polyline, tapering from start to end.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LightningRenderer {
    private static final int MAX_STROKES = 1200;
    /**
     * {@code soft} strokes fade from a bright centre line to nothing at their edges: a glow, not a slab.
     * {@code dark} strokes (cracks, soot, shadow) can't be drawn additively, where black adds nothing, so
     * they are blended normally in a second pass.
     */
    private record Stroke(Vec3[] points, float startWidth, float endWidth, float r, float g, float b, float alpha,
                          int born, int delay, int life, boolean flicker, boolean soft, boolean dark, int actor, double began,
                          EffectClock bent, boolean timeless) {}
    private static final List<Stroke> STROKES = new ArrayList<>();
    /**
     * Shapes a caller redraws every tick (a time field's edge), each set under its key: drawn at full strength, without
     * fading or flicker, until the key is drawn again, and gone a tick after it stops being drawn. An edge drawn with its
     * field's pulse every ten ticks faded to a tenth between pulses, so it blinked.
     */
    private static final Map<Object, List<Stroke>> HELD = new HashMap<>();
    private static final Map<Object, Integer> HELD_AT = new HashMap<>();
    private static List<Stroke> holding;
    private static MultiBufferSource.BufferSource buffers;
    private static ClientLevel world;
    private static int clock;

    private LightningRenderer() {}

    /** Adds one stroke along {@code points}. Width is the half-width in blocks. */
    static void stroke(List<Vec3> points, float startWidth, float endWidth, int color, float alpha, int life, int delay) {
        stroke(points, startWidth, endWidth, color, alpha, life, delay, true);
    }

    static void stroke(List<Vec3> points, float startWidth, float endWidth, int color, float alpha, int life, int delay, boolean soft) {
        if (points.size() < 2 || holding == null && STROKES.size() >= MAX_STROKES) return;
        float r = ((color >> 16) & 255) / 255F, g = ((color >> 8) & 255) / 255F, b = (color & 255) / 255F;
        boolean dark = 0.3F * r + 0.59F * g + 0.11F * b < 0.3F;
        if (holding != null) {
            holding.add(new Stroke(points.toArray(Vec3[]::new), startWidth, endWidth, r, g, b, alpha, clock, 0, 1, false, soft, dark, -1, 0,
                    new EffectClock(), true));
            return;
        }
        STROKES.add(new Stroke(points.toArray(Vec3[]::new), startWidth, endWidth, r, g, b, alpha, clock, delay, Math.max(1, life),
                life > 3 && !dark, soft, dark, com.jayptucker.heroesevolved.client.ClientMobTime.actor(),
                com.jayptucker.heroesevolved.client.ClientMobTime.start(com.jayptucker.heroesevolved.client.ClientMobTime.actor(), Minecraft.getInstance().level.getGameTime()),
                new EffectClock(), PowerParticle.spawningTimeless()));
    }

    /**
     * Draws {@code draw}'s strokes as {@code key}'s held set (see {@link #HELD}), replacing the set it drew last tick.
     * Their life and delay are ignored.
     */
    static void hold(Object key, Runnable draw) {
        List<Stroke> set = new ArrayList<>();
        holding = set;
        try { draw.run(); } finally { holding = null; }
        HELD.put(key, set);
        HELD_AT.put(key, clock);
    }

    /** A four-pointed glint: crossed thin ribbons, for the bright point where current lands or leaves. */
    /** Points round a circle at {@code center} in the plane of {@code a} and {@code b} (closed: the last equals the first). */
    static List<Vec3> circle(Vec3 center, Vec3 a, Vec3 b, double radius, int points) {
        List<Vec3> out = new ArrayList<>(points + 1);
        for (int i = 0; i <= points; i++) {
            double angle = i * Math.PI * 2 / points;
            out.add(center.add(a.scale(Math.cos(angle) * radius)).add(b.scale(Math.sin(angle) * radius)));
        }
        return out;
    }

    static void star(Vec3 center, float size, int color, float alpha, int life, int delay) {
        for (int i = 0; i < 3; i++) {
            double angle = i * Math.PI / 3;
            Vec3 arm = new Vec3(Math.cos(angle), Math.sin(angle * 2) * 0.6, Math.sin(angle)).normalize().scale(size);
            stroke(List.of(center.subtract(arm), center, center.add(arm)), size * 0.035F, size * 0.035F, color, alpha, life, delay);
        }
        stroke(List.of(center.add(0, -size * 0.6, 0), center.add(0, size * 0.6, 0)), size * 0.06F, size * 0.06F, color, alpha * 0.6F, life, delay);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { STROKES.clear(); HELD.clear(); HELD_AT.clear(); world = level; }
        if (Minecraft.getInstance().isPaused()) return;
        clock++;
        // A stroke not on a mob (whose clock already bends) runs at the pace of the time it hangs in (Trello #292).
        for (Stroke s : STROKES)
            if (s.actor < 0 && !s.timeless) s.bent.tick(clock - s.born - s.delay, EffectClock.rateAlong(s.points[0], s.points[s.points.length - 1]));
        STROKES.removeIf(s -> age(s, 0) >= s.life);
        HELD_AT.values().removeIf(at -> clock - at > 1);
        HELD.keySet().retainAll(HELD_AT.keySet());
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || STROKES.isEmpty() && HELD.isEmpty() || world == null) return;
        if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(512 * 1024));
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (boolean darkPass : new boolean[] {false, true}) {
            RenderType type = darkPass ? EffectShaders.debugQuads() : EffectShaders.lightning();
            VertexConsumer out = buffers.getBuffer(type);
            for (Stroke s : STROKES) {
                if (s.dark != darkPass) continue;
                float age = age(s, partial);
                if (age < 0) continue;
                float progress = Math.min(1, age / s.life);
                float fade = (1 - progress) * (1 - progress * 0.5F);
                // Long-lived strokes (a held stream) shimmer from frame to frame.
                if (s.flicker) fade *= 0.75F + 0.25F * (float) Math.abs(Math.sin(age * 7.3 + s.points[0].x * 13));
                float alpha = s.alpha * fade;
                if (alpha < 0.01F || s.points[0].distanceToSqr(camera) > 200 * 200 && s.points[s.points.length - 1].distanceToSqr(camera) > 200 * 200) continue;
                ribbon(out, s, camera, alpha);
            }
            for (List<Stroke> set : HELD.values())
                for (Stroke s : set)
                    if (s.dark == darkPass && !(s.points[0].distanceToSqr(camera) > 200 * 200 && s.points[s.points.length - 1].distanceToSqr(camera) > 200 * 200))
                        ribbon(out, s, camera, s.alpha);
            buffers.endBatch(type);
        }
    }

    private static float age(Stroke s, float partial) {
        return s.actor < 0 ? (float) s.bent.age(clock - s.born - s.delay, partial)
                : (float) com.jayptucker.heroesevolved.client.ClientMobTime.elapsed(s.actor, s.began, partial) - s.delay;
    }

    private static void ribbon(VertexConsumer out, Stroke s, Vec3 camera, float alpha) {
        Vec3[] p = s.points;
        Vec3 previousLeft = null, previousMiddle = null, previousRight = null;
        for (int i = 0; i < p.length; i++) {
            // Each point's sideways offset uses its local direction, so neighbouring quads share an edge.
            Vec3 tangent = p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
            Vec3 across = tangent.cross(camera.subtract(p[i]));
            if (across.lengthSqr() < 1.0E-8) across = tangent.cross(new Vec3(0, 1, 0));
            if (across.lengthSqr() < 1.0E-8) continue;
            float width = s.startWidth + (s.endWidth - s.startWidth) * i / (float) (p.length - 1);
            // Thin out right in front of the camera, so a bolt leaving your own hand stays a bolt, not a wall.
            width *= (float) Math.clamp(p[i].distanceTo(camera) / 3.0, 0.15, 1.0);
            across = across.normalize().scale(width);
            Vec3 middle = p[i].subtract(camera), left = middle.subtract(across), right = middle.add(across);
            if (previousLeft != null) {
                if (s.soft) {
                    // Bright along the middle, transparent at both edges.
                    vertex(out, previousLeft, s, 0); vertex(out, previousMiddle, s, alpha); vertex(out, middle, s, alpha); vertex(out, left, s, 0);
                    vertex(out, previousMiddle, s, alpha); vertex(out, previousRight, s, 0); vertex(out, right, s, 0); vertex(out, middle, s, alpha);
                } else {
                    vertex(out, previousLeft, s, alpha); vertex(out, previousRight, s, alpha); vertex(out, right, s, alpha); vertex(out, left, s, alpha);
                }
            }
            previousLeft = left; previousMiddle = middle; previousRight = right;
        }
    }

    private static void vertex(VertexConsumer out, Vec3 at, Stroke s, float alpha) {
        out.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(s.r, s.g, s.b, alpha);
    }
}
