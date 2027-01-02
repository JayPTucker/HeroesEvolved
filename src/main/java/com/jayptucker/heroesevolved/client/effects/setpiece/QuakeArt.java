package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Shocks through the ground, for Geokinesis's halves of its combos: clear, shimmering pressure rings, with the ground
 * answering in dark cracks and grit. Three primitives draw every piece:
 * <ul>
 *   <li>{@link #pressure}: a ring of warped air whose edge wobbles;</li>
 *   <li>{@link #crack}: a dark jagged fracture, drawn with normal blending so black shows;</li>
 *   <li>{@link #grit}: flecks of dust and stone thrown out and falling.</li>
 * </ul>
 * Palette: {@code CFE6FF} wave, {@code FFFFFF} core, {@code 7FA8D8} deep, {@code A8946E} dust, {@code 2A2622} crack.
 */
final class QuakeArt {
    private static final float[] WAVE = rgb(0xCFE6FF), CORE = rgb(0xFFFFFF), DEEP = rgb(0x7FA8D8), DUST = rgb(0xA8946E),
            CRACK = rgb(0x2A2622), STONE = rgb(0x6E675E);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private QuakeArt() {}

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** A ring of warped air across {@code axis}: a wobbling bright edge, a white core, a soft blue halo. */
    static void pressure(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float alpha, float wobble, float phase) {
        if (alpha < 0.01F || radius < 0.03F) return;
        Vec3 n = axis.lengthSqr() < 1.0E-6 ? UP : axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n).normalize() : UP.cross(n).normalize(), v = n.cross(u).normalize();
        int points = Math.max(24, Math.min(80, (int) (radius * 20)));
        Vec3[] ring = new Vec3[points + 1];
        for (int i = 0; i <= points; i++) {
            float ang = i * TWO_PI / points, r = radius * (1 + wobble * sin(ang * 6 + phase));
            ring[i] = at.add(u.scale(cos(ang) * r)).add(v.scale(sin(ang) * r));
        }
        if (c.soft()) c.ribbon(ring, width * 3, DEEP, alpha * 0.18F, alpha * 0.18F);
        if (c.glow()) {
            c.ribbon(ring, width, WAVE, alpha * 0.75F, alpha * 0.75F);
            c.ribbon(ring, width * 0.35F, CORE, alpha * 0.6F, alpha * 0.6F);
        }
    }

    /** A dark jagged fracture from one point to another (normal blending, so it shows dark). */
    static void crack(Canvas c, Vec3 from, Vec3 to, int seed, float width, float alpha) {
        if (!c.soft() || alpha < 0.01F) return;
        c.bolt(from, to, seed, 0.12F, width, CRACK, alpha);
    }

    /** Flecks of dust and stone thrown along {@code push} with some spread, slowing and falling over {@code life} ticks. */
    static void grit(Canvas c, Vec3 at, Vec3 push, int count, float spread, float t, float life, int seed) {
        if (!c.soft() || t > life) return;
        float k = t / life, alpha = (1 - k) * 0.85F;
        for (int i = 0; i < count; i++) {
            Vec3 d = new Vec3(hash(seed, i) - 0.5, hash(seed, i + 100) - 0.3, hash(seed, i + 200) - 0.5).scale(spread * 2).add(push);
            Vec3 p = at.add(d.scale(1 - (1 - k) * (1 - k))).add(0, -0.4 * k * k, 0);
            Vec3 tail = p.subtract(d.normalize().scale(0.08));
            c.line(tail, p, 0.035F, i % 3 == 0 ? STONE : DUST, alpha, alpha * 0.6F);
        }
    }

}
