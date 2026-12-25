package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.EclipseCharging;
import com.jayptucker.heroesevolved.helix.EclipseGlasses;
import com.jayptucker.heroesevolved.network.ClientEclipseState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Helixite and the Eclipse. While a Block of Helixite soaks under the open sky at totality, the corona pours down to
 * it as a column: a faint white-gold shaft from high above, a bright core thread, and strands of light winding down
 * round it that tighten as the block fills, with a ring on its top face closing in. When it turns, its twelve edges
 * snap white-gold (the seams the texture draws) and a ring opens across the ground.
 *
 * <p>The Eclipse armour drinks the same light: a thread runs from the eclipsed sun (or a Corona Cell in the hand, or
 * lightning) into the seams of the piece it is filling, a ring closing round the body at that piece's height; a piece
 * that fills catches all at once; and a blow the charge soaks flashes where it lands, a ring on its plane and chips of
 * light thrown off it.
 *
 * <p>Palette: the Eclipse's corona, {@code FFF4D6} core, {@code FFD86A} gold and {@code F3B04A} amber, over Helixite's
 * own {@code 60DED0} teal where the light meets the crystal. Under a ring of fire what comes down is fire: {@code FF9A3C} and {@code FF5A1E}.
 */
final class HelixArt {
    private static final float[] CORE = rgb(0xFFF4D6), GOLD = rgb(0xFFD86A), AMBER = rgb(0xF3B04A), TEAL = rgb(0x60DED0),
            SPARK = rgb(0xD8ECFF), FLAME = rgb(0xFF9A3C), EMBER = rgb(0xFF5A1E);
    /** Where each piece's seams sit up a body, as a share of its height: helm, cuirass, greaves, sabatons. */
    private static final float[] SEAM_HEIGHT = {0.86F, 0.62F, 0.36F, 0.07F};
    /** How high the column starts: well above anything a player builds round it. */
    private static final float HEIGHT = 48;

    private HelixArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        switch (a.piece()) {
            case HELIX_CORONA -> corona(c, a, t);
            case HELIX_ECLIPSED -> eclipsed(c, a, t);
            case HELIX_BEAM -> beam(c, a, t);
            case ECLIPSE_THREAD -> thread(c, a, t);
            case ECLIPSE_LIT -> lit(c, a, t);
            case ECLIPSE_SOAK -> soak(c, a, t);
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
        boolean ring = ClientEclipseState.ringUp();
        float[] gold = ring ? FLAME : GOLD, cool = ring ? EMBER : TEAL;
        if (c.soft()) {
            // A wide faint shaft, brighter near the block as it fills.
            c.tube(top, 0.55F, HEIGHT, ring ? EMBER : AMBER, alpha * (0.10F + 0.10F * soaked), 0, PLAIN, 0);
            c.ring(top.add(0, 0.01, 0), UP, 0.62F - 0.3F * soaked, 0.06F, 0, TWO_PI, gold, alpha * 0.6F);
            return;
        }
        c.line(sky, top, 0.05F + 0.05F * soaked, CORE, 0, alpha * 1.6F);
        // Three strands wind down round the core, tightening as the block fills.
        for (int i = 0; i < 3; i++) {
            float phase = time * 0.06F + i * TWO_PI / 3;
            c.helix(top, 14, 0.15F, 0.9F - 0.5F * soaked, 3.5F, phase, 0.035F, i == 1 ? cool : gold, alpha * 1.2F, 40);
        }
        // Beads of light sliding down the core into the crystal.
        for (int i = 0; i < 4; i++) {
            float k = ((time * 0.035F + i * 0.25F) % 1F);
            c.glow(top.add(0, (1 - k) * 14, 0), 0.12F, CORE, alpha * (0.4F + 0.8F * k));
        }
        c.glow(top.add(0, -0.5, 0), 0.6F + 0.5F * soaked, gold, alpha * (0.5F + 0.6F * soaked));
    }

    /**
     * The Sky Shield's shot: a white-gold core thread from the lens to the rock with two strands winding round it,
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

    // ------------------------------------------------------------------ the Eclipse armour

    private static int slot(Active a) { return Math.floorMod(a.seed(), 4); }

    private static int from(Active a) { return Math.floorMod(a.seed(), 16) / 4; }

    private static float height(Canvas c, Active a) {
        Entity e = a.bound(c);
        return e != null ? e.getBbHeight() : 1.8F;
    }

    /** The middle of a piece's seams on the body the piece is bound to. */
    private static Vec3 seam(Canvas c, Active a) {
        return a.at(c).add(0, height(c, a) * SEAM_HEIGHT[slot(a)], 0);
    }

    /** Where the light comes from: the eclipsed sun (the real sun's place in the sky), the hand, or the bolt above. */
    private static Vec3 source(Canvas c, Active a, Vec3 seam) {
        Entity e = a.bound(c);
        switch (from(a)) {
            case EclipseArmour.FROM_CELL -> {
                if (e == null) return seam.add(0, 1, 0);
                Vec3 look = e.getViewVector(c.partial()).multiply(1, 0, 1);
                if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
                return e.getPosition(c.partial()).add(0, e.getBbHeight() * 0.52, 0).add(look.normalize().scale(0.55));
            }
            case EclipseArmour.FROM_LIGHTNING -> { return seam.add(0, 3, 0); }
            default -> {
                // (Where this screen has it: a shader pack may lean its path.)
                Vec3 sun = c.level != null ? EclipseGlasses.sun(c.level, IrisLink.sunPathRotation()) : UP;
                if (sun.y < 0.25) sun = new Vec3(sun.x, 0.25, sun.z).normalize();
                return seam.add(sun.scale(HEIGHT));
            }
        }
    }

    /** The thread into a filling piece. Re-sent every second as a 24-tick piece, so copies overlap. */
    private static void thread(Canvas c, Active a, float t) {
        Vec3 seam = seam(c, a), src = source(c, a, seam);
        boolean sun = from(a) == EclipseArmour.FROM_SUN;
        float full = clamp(a.scale(), 0, 1);
        float alpha = sun ? fade(t, 24, 3, 3) * 0.6F : fade(t, 24, 2, 14);
        float time = c.time();
        float bodyR = 0.42F + 0.08F * (slot(a) == 1 ? 1 : 0);
        if (c.soft()) {
            c.line(src, seam, 0.3F, AMBER, alpha * 0.08F, alpha * 0.35F);
            c.glow(seam, 0.55F + 0.35F * full, GOLD, alpha * 0.45F);
            c.ring(seam, UP, bodyR + 0.25F * (1 - full), 0.05F, 0, TWO_PI, GOLD, alpha * 0.6F);
            return;
        }
        c.line(src, seam, 0.035F + 0.02F * full, CORE, alpha * 0.5F, alpha * 1.5F);
        Vec3 along = seam.subtract(src), axis = along.normalize();
        Vec3 u = Math.abs(axis.y) < 0.9 ? axis.cross(UP).normalize() : axis.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 v = axis.cross(u);
        // Two strands winding round the core, closing in as they reach the body.
        for (int i = 0; i < 2; i++) {
            Vec3 last = null;
            for (int k = 0; k <= 30; k++) {
                float s = 0.55F + 0.45F * k / 30F;
                float turn = s * 18 + time * 0.3F + i * PI;
                Vec3 side = u.scale(cos(turn)).add(v.scale(sin(turn))).scale(0.3 * (1 - s) + 0.04);
                Vec3 at = src.add(along.scale(s)).add(side);
                if (last != null) c.line(last, at, 0.025F, i == 0 ? GOLD : TEAL, alpha * s, alpha * s);
                last = at;
            }
        }
        // Beads of light sliding down into the seams.
        for (int i = 0; i < 4; i++) {
            float k = (time * 0.04F + i * 0.25F) % 1F;
            c.glow(src.add(along.scale(0.6 + 0.4 * k)), 0.1F, CORE, alpha * (0.3F + 0.9F * k));
        }
        // The ring round the body at the piece's height, tightening onto it as it fills, and the seam's own glow.
        c.ring(seam, UP, bodyR + 0.2F * (1 - full), 0.03F, 0, TWO_PI, CORE, alpha);
        c.glow(seam, 0.35F + 0.3F * full, GOLD, alpha * (0.5F + 0.5F * full));
    }

    /** A piece's seams catching all at once: a bright ring snapping round the body at its height, then opening. */
    private static void lit(Canvas c, Active a, float t) {
        Vec3 seam = seam(c, a);
        float alpha = fade(t, 30, 1, 22) * clamp(a.scale(), 0.3F, 1);
        float[] colour = from(a) == EclipseArmour.FROM_LIGHTNING ? SPARK : CORE;
        if (c.soft()) {
            c.ring(seam, UP, 0.45F + t * 0.06F, 0.12F, 0, TWO_PI, AMBER, alpha * 0.45F);
            c.glow(seam, 0.9F, GOLD, alpha * 0.4F);
            return;
        }
        c.ring(seam, UP, 0.42F + t * 0.045F, 0.04F, 0, TWO_PI, colour, alpha);
        c.ring(seam, UP, 0.4F, 0.03F, 0, TWO_PI, GOLD, alpha * clamp(1 - t / 8F, 0, 1));
        c.glow(seam, 0.7F - 0.015F * t, colour, alpha * 0.8F);
    }

    /** A blow the charge soaked: a flash on the struck side, a ring on its plane, chips of light thrown off it. */
    private static void soak(Canvas c, Active a, float t) {
        Vec3 chest = a.at(c).add(0, height(c, a) * 0.62, 0);
        Vec3 toward = a.target().subtract(a.origin());
        Vec3 dir = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        // Well clear of the body: at 0.42 the flash's billboard cut into a turned head and left a dark wedge on the helm.
        Vec3 face = chest.add(dir.scale(0.62));
        float size = a.scale(), alpha = fade(t, 14, 1, 10);
        if (c.soft()) {
            c.glow(face, 0.4F * size, GOLD, alpha * 0.45F);
            return;
        }
        c.glow(face, 0.3F * size * (1 - t / 20F), CORE, alpha);
        c.ring(face, dir, 0.25F + t * 0.07F * size, 0.035F, 0, TWO_PI, GOLD, alpha);
        Vec3 u = Math.abs(dir.y) < 0.9 ? dir.cross(UP).normalize() : dir.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 v = dir.cross(u);
        for (int i = 0; i < 6; i++) {
            float turn = TWO_PI * (i + hash(a.seed(), i)) / 6, out = 0.3F + 0.5F * hash(a.seed(), i + 9);
            Vec3 way = u.scale(cos(turn)).add(v.scale(sin(turn))).add(dir.scale(out)).normalize();
            float k = t / 14F;
            Vec3 from = face.add(way.scale(0.1 + 0.9 * k * size)), to = face.add(way.scale(0.2 + 1.0 * k * size));
            c.line(from, to, 0.03F, i % 2 == 0 ? GOLD : CORE, alpha, alpha * 0.3F);
        }
    }
}
