package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.helix.EclipseCharging;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Helixite and the Eclipse. While a Block of Helixite soaks under the open sky at totality, the corona pours down to
 * it as a column: a faint white-gold shaft from high above, a bright core thread, and strands of light winding down
 * round it that tighten as the block fills, with a ring on its top face closing in. When it turns, its twelve edges
 * snap white-gold (the seams the texture draws) and a ring opens across the ground.
 *
 * <p>Palette: the Eclipse's corona, {@code FFF4D6} core, {@code FFD86A} gold and {@code F3B04A} amber, over Helixite's
 * own {@code 60DED0} teal where the light meets the crystal.
 */
final class HelixArt {
    private static final float[] CORE = rgb(0xFFF4D6), GOLD = rgb(0xFFD86A), AMBER = rgb(0xF3B04A), TEAL = rgb(0x60DED0);
    /** How high the column starts: well above anything a player builds round it. */
    private static final float HEIGHT = 48;

    private HelixArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        switch (a.piece()) {
            case HELIX_CORONA -> corona(c, a, t);
            case HELIX_ECLIPSED -> eclipsed(c, a, t);
            case HELIX_BEAM -> beam(c, a, t);
            default -> {}
        }
    }

    /** The column pouring into a soaking block. Re-sent every second as a 24-tick piece, so copies overlap. */
    private static void corona(Canvas c, Active a, float t) {
        Vec3 top = a.origin();
        float soaked = clamp(a.scale() + t / (20F * EclipseCharging.SECONDS), 0, 1);
        float alpha = fade(t, 24, 3, 3) * 0.5F;
        float time = c.time();
        Vec3 sky = top.add(0, HEIGHT, 0);
        if (c.soft()) {
            // A wide faint shaft, brighter near the block as it fills.
            c.tube(top, 0.55F, HEIGHT, AMBER, alpha * (0.10F + 0.10F * soaked), 0, PLAIN, 0);
            c.ring(top.add(0, 0.01, 0), UP, 0.62F - 0.3F * soaked, 0.06F, 0, TWO_PI, GOLD, alpha * 0.6F);
            return;
        }
        c.line(sky, top, 0.05F + 0.05F * soaked, CORE, 0, alpha * 1.6F);
        // Three strands wind down round the core, tightening as the block fills.
        for (int i = 0; i < 3; i++) {
            float phase = time * 0.06F + i * TWO_PI / 3;
            c.helix(top, 14, 0.15F, 0.9F - 0.5F * soaked, 3.5F, phase, 0.035F, i == 1 ? TEAL : GOLD, alpha * 1.2F, 40);
        }
        // Beads of light sliding down the core into the crystal.
        for (int i = 0; i < 4; i++) {
            float k = ((time * 0.035F + i * 0.25F) % 1F);
            c.glow(top.add(0, (1 - k) * 14, 0), 0.12F, CORE, alpha * (0.4F + 0.8F * k));
        }
        c.glow(top.add(0, -0.5, 0), 0.6F + 0.5F * soaked, GOLD, alpha * (0.5F + 0.6F * soaked));
    }

    /**
     * The Meteor Deflector's shot: a white-gold core thread from the lens to the rock with two strands winding round it,
     * a flare on the lens, and a ring opening where it strikes (the meteor's own hit flash answers it too).
     */
    private static void beam(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float alpha = fade(t, 14, 1, 9), width = 0.12F * a.scale();
        Vec3 along = to.subtract(from);
        if (c.soft()) {
            c.line(from, to, width * 3.5F, AMBER, alpha * 0.35F, alpha * 0.35F);
            c.glow(from, 1.2F * a.scale(), GOLD, alpha * 0.6F);
            return;
        }
        c.line(from, to, width, CORE, alpha, alpha);
        float time = c.time();
        Vec3 axis = along.normalize();
        Vec3 u = Math.abs(axis.y) < 0.9 ? axis.cross(new Vec3(0, 1, 0)).normalize() : axis.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 v = axis.cross(u);
        for (int i = 0; i < 2; i++) {
            Vec3 last = from;
            for (int k = 1; k <= 24; k++) {
                float s = k / 24F;
                float turn = s * 14 + time * 0.4F + i * PI;
                Vec3 side = u.scale(cos(turn)).add(v.scale(sin(turn))).scale(0.35 * a.scale() * (1 - 0.6 * s));
                Vec3 at = from.add(along.scale(s)).add(side);
                c.line(last, at, 0.04F, i == 0 ? GOLD : TEAL, alpha * 0.9F, alpha * 0.9F);
                last = at;
            }
        }
        c.glow(from, 0.7F * a.scale(), CORE, alpha);
        c.ring(to, along.normalize(), 0.6F + t * 0.35F * a.scale(), 0.08F, 0, TWO_PI, GOLD, alpha);
    }

    /** The block turning: its edges flash white-gold, a ring runs out across the ground, a flash at its heart. */
    private static void eclipsed(Canvas c, Active a, float t) {
        Vec3 top = a.origin();
        Vec3 centre = top.add(0, -0.5, 0);
        float alpha = fade(t, 30, 1, 22);
        if (c.soft()) {
            c.ring(top.add(0, -0.98, 0), UP, 0.8F + t * 0.22F, 0.12F, 0, TWO_PI, AMBER, alpha * 0.5F);
            return;
        }
        double h = 0.505;
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++)
            corners[i] = centre.add((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h);
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) c.line(corners[e[0]], corners[e[1]], 0.05F, CORE, alpha, alpha);
        c.glow(centre, 1.4F - 0.02F * t, GOLD, alpha * 0.9F);
        c.ring(top.add(0, -0.98, 0), UP, 0.8F + t * 0.22F, 0.05F, 0, TWO_PI, CORE, alpha * 0.8F);
    }
}
