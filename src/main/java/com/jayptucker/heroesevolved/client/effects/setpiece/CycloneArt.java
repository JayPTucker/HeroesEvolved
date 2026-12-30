package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * A slow Cyclone's vacuum: the air dragged out of the ring. Pale pressure rings collapse inward at several heights, dust
 * and motes are sucked toward the eye, and a faint dome of thinned air hangs over it. Re-sent every ten ticks as a
 * twelve-tick piece that fades in and out over two, so the copies hand over seamlessly. Each creature choking in it has
 * its breath drawn out toward the eye ({@link #gasp}).
 */
final class CycloneArt {
    private static final float[] AIR = rgb(0xDCE6EC), PALE = rgb(0xF4F8FA), DUSK = rgb(0x6C7884), GOLD = rgb(0xFFC23A);

    private CycloneArt() {}

    static void vacuum(Canvas c, Active a, float t) {
        float f = Canvas.fade(t, a.piece().ticks, 2, 2);
        if (f <= 0) return;
        Vec3 o = a.origin();
        float r = a.scale(), now = (c.level == null ? t : c.level.getGameTime() % 24000L) + c.partial;
        int seed = (int) Math.floor(o.x * 11 + o.z * 5);
        if (c.soft()) {
            c.disc(o.add(0, 0.04, 0), UP, r, DUSK, 0.12F * f, 0.02F * f);
            c.shell(o, r, r * 0.55F, r, Mth.HALF_PI, AIR, 0.14F * f, 0.03F, Canvas.PLAIN, now * 0.02F);
        }
        if (c.glow()) {
            // The air going in, in long bent draughts, and lifting as it gets to the eye. There's less of it every time.
            for (int k = 0; k < 11; k++) {
                float cycle = (now * 0.028F + hash(seed, k + 60)) % 1, from = k * TWO_PI / 11 + hash(seed, k + 80) * 0.5F, h = 0.12F + hash(seed, k + 100) * 1.1F;
                Vec3[] p = new Vec3[12];
                float[] w = new float[12], al = new float[12];
                for (int i = 0; i < 12; i++) {
                    float on = Mth.clamp(cycle * 1.35F - 0.35F * (1 - i / 11F), 0, 1), d = r * (1 - on) + 0.25F, ang = from + 2.1F * on * on;
                    p[i] = o.add(cos(ang) * d, h + 1.5 * on * on * on, sin(ang) * d);
                    float thick = sin(Mth.PI * i / 11F);
                    w[i] = 0.05F + 0.16F * thick;
                    al[i] = 0.55F * f * thick * sin(Mth.PI * Math.min(1, cycle * 1.05F));
                }
                c.ribbon(p, w, k % 3 == 0 ? PALE : AIR, al);
            }
            // Motes sucked in from the edge, spiralling a little with the run.
            for (int i = 0; i < 16; i++) {
                float cycle = (now * 0.03F + hash(seed, i)) % 1;
                float ang = hash(seed, i + 20) * TWO_PI + cycle * 1.2F, d = r * (1 - cycle);
                Vec3 p = o.add(cos(ang) * d, 0.2 + hash(seed, i + 40) * 1.8, sin(ang) * d);
                c.glow(p, 0.08F, i % 5 == 0 ? GOLD : PALE, 0.7F * f * Mth.sin(cycle * Mth.PI));
            }
        }
    }

    /**
     * A breath torn out of a creature choking in the vacuum, every half second while it chokes: three pale wisps pulled
     * from its mouth toward the eye of the ring, stretching and curling as they thin, and a ring of thinned air closing
     * round its throat. Bound to the creature, so it stays at its mouth while it's held.
     */
    static void gasp(Canvas c, Active a, float t) {
        float f = Canvas.fade(t, a.piece().ticks, 1, 7);
        if (f <= 0) return;
        Entity e = a.bound(c);
        float partial = c.partial();
        Vec3 eye = e instanceof LivingEntity l ? l.getEyePosition(partial) : a.origin();
        Vec3 look = e != null ? e.getViewVector(partial).multiply(1, 0, 1) : a.target().subtract(eye).multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : look.normalize();
        float width = Mth.clamp(a.scale(), 0.3F, 2F);
        Vec3 mouth = eye.add(0, -0.14 * Math.min(1, width / 0.6F), 0).add(look.scale(width * 0.5 + 0.04));
        if (c.soft()) {
            // The throat tightening: a ring of thinned air closing round it.
            float k = Mth.clamp(t / a.piece().ticks, 0, 1);
            c.ring(mouth.add(0, -0.12, 0).subtract(look.scale(width * 0.3)), UP, width * (0.55F - 0.25F * k), 0.035F, 0, TWO_PI, AIR, 0.45F * f);
            return;
        }
        if (!c.glow()) return;
        Vec3 to = a.target().subtract(mouth);
        double d = to.length();
        if (d < 1e-3) return;
        Vec3 dir = to.scale(1 / d), side = dir.cross(UP);
        side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
        float now = (c.level == null ? t : c.level.getGameTime() % 24000L) + partial;
        double reach = Math.min(d, 0.5 + 2.6 * Mth.clamp(t / 9F, 0, 1));
        int seed = a.seed(), n = 10;
        for (int w = 0; w < 4; w++) {
            Vec3[] points = new Vec3[n];
            float[] widths = new float[n], alphas = new float[n];
            float phase = hash(seed, w) * TWO_PI;
            for (int j = 0; j < n; j++) {
                float s = j / (n - 1F);
                double spread = (w - 1.5) * 0.05;
                double curl = sin(s * Mth.PI * 2.2F + now * 0.45F + phase) * 0.22 * s;
                double lift = cos(s * Mth.PI * 1.7F + now * 0.4F + phase) * 0.14 * s + spread * s;
                points[j] = mouth.add(dir.scale(reach * s)).add(side.scale(curl + spread)).add(0, lift, 0);
                widths[j] = 0.1F * (1 - s) + 0.02F;
                alphas[j] = f * (0.7F - 0.55F * s) * Mth.clamp(0.3F + s * 5, 0, 1);
            }
            c.ribbon(points, widths, w % 2 == 0 ? PALE : AIR, alphas);
        }
        c.glow(mouth, 0.18F * width, PALE, 0.5F * f);
    }
}
