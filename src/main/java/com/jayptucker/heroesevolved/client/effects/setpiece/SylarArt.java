package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Sylar in the Collection. One idea: <b>he sees how it works</b>. Every telegraph is a watchmaker's schematic in brass
 * whose parts float apart and slide together, seating as the move lands (a ring of eight arcs, a line of segments, a
 * hand, a wedge of the dial); the stolen power's colour fills what has assembled. His own telekinesis is violet. The
 * cases glow with what they hold, and while he draws on one, a thread runs from it to his hand and its glass is
 * outlined in gilt: that is the case to break.
 *
 * <p>Palette: {@code C9A24A} brass, {@code 6E5220} deep brass halo, {@code FFE7A8} gilt core (the schematics);
 * {@code 4B2F8F}, {@code B9A6FF}, {@code EDE6FF} (his telekinesis); {@code 5B3FD1}, {@code 9A7CFF}, {@code C9C2FF}
 * (stopped time); {@code A32813}, {@code F76A13}, {@code FFBE42} (the second hand's fire); {@code FFF6E0} the light;
 * {@code 2A2420} soot. Stolen powers fill in their {@link MimicColors} colour.</p>
 *
 * <p>Floor angles are the server's (twelve toward -z, clockwise from above); every number is {@link SylarGeometry}'s.</p>
 */
final class SylarArt {
    static final float[] BRASS = rgb(0xC9A24A), DEEP = rgb(0x6E5220), GILT = rgb(0xFFE7A8), TK_DEEP = rgb(0x4B2F8F),
            TK = rgb(0xB9A6FF), TK_CORE = rgb(0xEDE6FF), STOP_DEEP = rgb(0x5B3FD1), STOP = rgb(0x9A7CFF), STOP_PALE = rgb(0xC9C2FF),
            FIRE_EDGE = rgb(0xA32813), FIRE = rgb(0xF76A13), FIRE_GOLD = rgb(0xFFBE42), LIGHT = rgb(0xFFF6E0), SUN = rgb(0xFF9A3C),
            SOOT = rgb(0x2A2420), STONE = rgb(0x4A4A50), GLASS = rgb(0xDDEEF2), RED = rgb(0xB3262E), WHITE = rgb(0xFFFFFF);

    private SylarArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static float clock(Canvas c, float t) { return c.level != null ? (c.tick() % 24000) + c.tickPartial() : t; }
    private static float[] colour(int index) { return rgb(MimicColors.color(index)); }

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case SYLAR_HURL_MARK, SYLAR_ICE_MARK -> ringMark(c, a, t);
            case SYLAR_IMPACT -> impact(c, a, t);
            case SYLAR_REEL_MARK -> reelMark(c, a, t);
            case SYLAR_REEL, SYLAR_SHOVE -> tkLine(c, a, t);
            case SYLAR_LATTICE_MARK -> lineMark(c, a, t, SylarGeometry.LATTICE_REACH);
            case SYLAR_LATTICE -> lattice(c, a, t);
            case SYLAR_ICE -> ice(c, a, t);
            case SYLAR_FAULT_MARK -> faultMark(c, a, t);
            case SYLAR_FAULT -> fault(c, a, t);
            case SYLAR_RING_MARK -> ringMark(c, a, t);
            case SYLAR_RING -> ring(c, a, t);
            case SYLAR_HAND_MARK -> handMark(c, a, t);
            case SYLAR_HAND -> hand(c, a, t);
            case SYLAR_BLUR_MARK -> blurMark(c, a, t);
            case SYLAR_BLUR -> blur(c, a, t);
            case SYLAR_LIGHT_MARK -> lightMark(c, a, t);
            case SYLAR_LIGHT -> light(c, a, t);
            case SYLAR_BACKFIRE -> backfire(c, a, t);
            case SYLAR_STAGGER -> stagger(c, a, t);
            case SYLAR_PHASE -> phase(c, a, t);
            case SYLAR_ARRIVE -> arrive(c, a, t);
            case SYLAR_BLADE_MARK -> bladeMark(c, a, t);
            case SYLAR_BLADE -> blade(c, a, t);
            case SYLAR_SMOKE -> smoke(c, a, t);
            case SYLAR_SHELL -> shell(c, a, t);
            case SYLAR_REACH_MARK -> reachMark(c, a, t);
            case SYLAR_THROW_MARK -> assembleLine(c, a.origin(), a.target(), a.scale(), Mth.clamp(t / a.piece().ticks, 0, 1), TK, fade(t, a.piece().ticks, 1, 1));
            case SYLAR_WRECK -> wreck(c, a, t);
            case SYLAR_LIFT -> lift(c, a, t);
            case SYLAR_INSIGHT -> insight(c, a, t);
            case SYLAR_THRUST_MARK -> thrustMark(c, a, t);
            case SYLAR_THRUST -> thrust(c, a, t);
            case SYLAR_SLAM_MARK -> slamMark(c, a, t);
            case SYLAR_CLASH -> clash(c, a, t);
            case SYLAR_UNBOUND -> unbound(c, a, t);
            case SYLAR_FLING_MARK -> flingMark(c, a, t);
            case GIFT_LANDING_MARK -> ringMark(c, a, t);
            case GIFT_LANE_MARK -> lineMark(c, a, t, a.scale());
            default -> {}
        }
    }

    // ------------------------------------------------------------------
    // Primitives: a three-layer line, the floor's clock angles, and the schematic's parts sliding together
    // ------------------------------------------------------------------

    static void beam(Canvas c, Vec3 a, Vec3 b, float w, float[] halo, float[] body, float[] core, float alpha) {
        if (alpha < 0.01F) return;
        c.line(a, b, w * 3.2F, halo, alpha * 0.32F, alpha * 0.32F);
        c.line(a, b, w, body, alpha * 0.85F, alpha * 0.85F);
        c.line(a, b, w * 0.35F, core, alpha, alpha);
    }

    /** A point on the floor round {@code at}, at clock angle {@code g} and radius {@code r}. */
    static Vec3 at(Vec3 at, double g, double r) { return at.add(Math.sin(g) * r, 0, -Math.cos(g) * r); }

    /** An arc of the floor's clock, as points, from angle {@code g0} to {@code g1} at radius {@code r}. */
    static Vec3[] arc(Vec3 centre, double r, double g0, double g1) {
        int n = Math.max(2, (int) (Math.abs(g1 - g0) * r / 0.6) + 1);
        Vec3[] pts = new Vec3[n];
        for (int i = 0; i < n; i++) pts[i] = at(centre, g0 + (g1 - g0) * i / (n - 1), r);
        return pts;
    }

    static void arc3(Canvas c, Vec3 centre, double r, double g0, double g1, float w, float alpha) {
        if (alpha < 0.01F) return;
        Vec3[] pts = arc(centre, r, g0, g1);
        c.ribbon(pts, w * 3.2F, DEEP, alpha * 0.3F, alpha * 0.3F);
        c.ribbon(pts, w, BRASS, alpha * 0.85F, alpha * 0.85F);
        c.ribbon(pts, w * 0.35F, GILT, alpha, alpha);
    }

    /** How far part {@code i} of {@code n} has seated when the whole schematic is {@code k} assembled: they arrive in turn. */
    static float seat(float k, int i, int n) {
        float start = 0.45F * i / Math.max(1, n);
        float u = Mth.clamp((k - start) / 0.55F, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /**
     * A ring of eight brass arcs on the floor, flung outward and up and turned, sliding in to radius {@code r} as
     * {@code k} reaches 1; twelve hour ticks show once it is half built, the inside fills with {@code fill}, and the
     * last part seats with a click of light.
     */
    static void assembleRing(Canvas c, Vec3 centre, float r, float k, float[] fill, float alpha) {
        if (!c.glow()) return;
        Vec3 p = centre.add(0, 0.06, 0);
        float w = Math.max(0.05F, r * 0.03F);
        for (int i = 0; i < 8; i++) {
            float s = seat(k, i, 8), off = 1 - s;
            double g0 = i * PI / 4 + 0.07, g1 = (i + 1) * PI / 4 - 0.07, turn = off * 0.7 * (i % 2 == 0 ? 1 : -1);
            Vec3 lift = p.add(0, off * 1.3, 0);
            arc3(c, lift, r * (1 + off * 0.55F), g0 + turn, g1 + turn, w, alpha * (0.25F + 0.75F * s));
        }
        if (k > 0.35F) {
            float tk = smooth(0.35F, 0.8F, k);
            for (int h = 0; h < 12; h++) {
                double g = h * PI / 6;
                c.line(at(p, g, r * (h % 3 == 0 ? 0.78F : 0.86F)), at(p, g, r * 0.97F), w * (h % 3 == 0 ? 1.4F : 0.9F), GILT, alpha * tk * 0.8F, alpha * tk * 0.8F);
            }
        }
        // Cross hairs slide in from outside to the middle.
        for (int i = 0; i < 4; i++) {
            double g = i * PI / 2 + PI / 4;
            float s = seat(k, i, 4);
            beam(c, at(p, g, r * (1.6F - 0.9F * s)), at(p, g, r * (0.55F - 0.3F * s)), w * 0.7F, DEEP, BRASS, GILT, alpha * 0.6F * s);
        }
        c.disc(p, UP, r, fill, alpha * 0.32F * k * k, alpha * 0.14F * k * k);
        if (k > 0.94F) c.ring(p, UP, r, w * 4, 0, TWO_PI, GILT, alpha * (k - 0.94F) / 0.06F * 0.6F);
    }

    /**
     * A line of brass segments, flung aside and up and sliding into place from both ends toward the middle as {@code k}
     * reaches 1, with a ruler's ticks along it and the danger strip ({@code reach} either side) filling with {@code fill}.
     */
    static void assembleLine(Canvas c, Vec3 a, Vec3 b, double reach, float k, float[] fill, float alpha) {
        if (!c.glow()) return;
        Vec3 d = b.subtract(a);
        double length = d.horizontalDistance();
        if (length < 0.1) return;
        Vec3 dir = new Vec3(d.x, 0, d.z).normalize(), side = new Vec3(-dir.z, 0, dir.x);
        int n = Math.max(2, (int) (length / 1.6));
        float w = 0.07F;
        for (int i = 0; i < n; i++) {
            // From both ends toward the middle.
            int order = Math.min(i, n - 1 - i) * 2 + (i < n / 2 ? 0 : 1);
            float s = seat(k, order, n), off = 1 - s;
            double u0 = (i + 0.08) / n, u1 = (i + 0.92) / n;
            Vec3 shift = side.scale(off * 1.6 * (i % 2 == 0 ? 1 : -1)).add(0, off * 1.1 + 0.06, 0);
            beam(c, a.add(d.scale(u0)).add(shift), a.add(d.scale(u1)).add(shift), w, DEEP, BRASS, GILT, alpha * (0.25F + 0.75F * s));
        }
        float tk = smooth(0.3F, 0.85F, k);
        for (double u = 0; u <= length; u += 1) {
            Vec3 m = a.add(dir.scale(u)).add(0, 0.06, 0);
            float big = Math.round(u) % 4 == 0 ? 1 : 0.55F;
            c.line(m.add(side.scale(reach * big)), m.add(side.scale(-reach * big)), 0.035F, GILT, alpha * tk * 0.55F, alpha * tk * 0.55F);
        }
        Vec3 l0 = a.add(side.scale(reach)).add(0, 0.05, 0), r0 = a.add(side.scale(-reach)).add(0, 0.05, 0);
        Vec3 l1 = b.add(side.scale(reach)).add(0, 0.05, 0), r1 = b.add(side.scale(-reach)).add(0, 0.05, 0);
        float fa = alpha * 0.28F * k * k;
        c.tri(l0, r0, r1, fill, fa, fa, fa);
        c.tri(l0, r1, l1, fill, fa, fa, fa);
        if (k > 0.94F) beam(c, a.add(0, 0.08, 0), b.add(0, 0.08, 0), 0.12F, DEEP, BRASS, WHITE, alpha * (k - 0.94F) / 0.06F);
    }

    /** A gear: a ring with square teeth, turned by {@code spin}, lying across {@code axis}. */
    static void gear(Canvas c, Vec3 at, Vec3 axis, float r, int teeth, float spin, float alpha) {
        c.ring(at, axis, r, r * 0.1F, 0, TWO_PI, BRASS, alpha);
        c.ring(at, axis, r * 0.3F, r * 0.06F, 0, TWO_PI, GILT, alpha * 0.8F);
        for (int i = 0; i < teeth; i++) {
            float ang = spin + i * TWO_PI / teeth;
            c.spoke(at, axis, ang, r, r * 1.14F, r * 0.09F, BRASS, alpha);
            if (i % (teeth / 4) == 0) c.spoke(at, axis, ang, r * 0.3F, r, r * 0.05F, DEEP, alpha * 0.8F);
        }
    }

    private static Vec3 handOf(Entity e, float partial) {
        Vec3 p = e.getPosition(partial);
        float yaw = (e instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        return p.add(0, 1.45, 0).add(-Mth.sin(yaw) * 0.45, 0, Mth.cos(yaw) * 0.45);
    }

    // ------------------------------------------------------------------
    // Telegraphs and what they do
    // ------------------------------------------------------------------

    /** Hurl's landing, Icefall's ring, Appraisal's ring, Resonance's start: a ring assembling where it will land. */
    private static void ringMark(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1);
        float r = a.piece() == Piece.SYLAR_RING_MARK ? (float) SylarGeometry.RING_START : a.scale();
        assembleRing(c, a.origin(), r, k, colour(a.seed()), fade(t, life, 1, 2));
    }

    /** The slab lands: a ring of dust thrown out, chips of stone, a flash. */
    private static void impact(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 14), r = a.scale();
        Vec3 at = a.origin();
        if (c.soft()) {
            float k = smooth(0, 14, t);
            c.ring(at.add(0, 0.3 + k * 0.4, 0), UP, r * (0.6F + 1.2F * k), 0.6F + k, 0, TWO_PI, STONE, f * 0.35F);
            for (int i = 0; i < (minimal() ? 4 : 10); i++) {
                float ang = TWO_PI * hash(a.seed(), i), sp = 0.15F + 0.2F * hash(a.seed(), 20 + i);
                Vec3 chip = at.add(Mth.cos(ang) * sp * t, 0.2 + 0.32 * t - 0.03 * t * t, Mth.sin(ang) * sp * t);
                if (chip.y > at.y) c.box(chip, 0.2F, 0.2F, 0.2F, t * 10 + i * 40, t * 7, 0, STONE, f);
            }
        }
        if (c.glow() && t < 5) c.glow(at.add(0, 0.6, 0), r * 1.1F, GILT, 0.6F * (1 - t / 5));
    }

    /** Reel In's hook: a violet ring closing round whoever climbed out of reach, a dashed line back to his hand. */
    private static void reelMark(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 1, 1);
        Entity e = a.bound(c);
        Vec3 body = e != null ? e.getPosition(c.partial).add(0, 1, 0) : a.origin().add(0, 1, 0);
        for (int i = 0; i < 6; i++) {
            float s = seat(k, i, 6), off = 1 - s;
            float g0 = i * TWO_PI / 6 + off, g1 = g0 + TWO_PI / 6 - 0.15F;
            c.ring(body.add(0, (i % 2 - 0.5) * off, 0), UP, 0.7F + off * 1.2F, 0.06F, g0, g1, TK, f * (0.3F + 0.7F * s));
        }
        Vec3 hand = a.target();
        for (int i = 0; i < 10; i++) {
            if (i % 2 == 1) continue;
            Vec3 p0 = hand.lerp(body, i / 10.0), p1 = hand.lerp(body, (i + 1) / 10.0);
            c.line(p0, p1, 0.05F, TK, f * k, f * k);
        }
    }

    /** Telekinesis in a line: a violet pull from his hand to someone (Reel In), or a shove that throws them back. */
    private static void tkLine(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float f = fade(t, a.piece().ticks, 0.5F, 6);
        Entity e = a.bound(c);
        Vec3 from = a.origin(), to = a.piece() == Piece.SYLAR_REEL && e != null
                ? e.getPosition(c.partial).add(0, 1, 0) : a.target();
        beam(c, from, to, 0.08F, TK_DEEP, TK, TK_CORE, f);
        Vec3 dir = to.subtract(from).normalize();
        for (int i = 0; i < 3; i++) {
            float u = Mth.clamp(t / 6F - i * 0.25F, 0, 1);
            c.ring(from.lerp(to, u), dir, 0.25F + 0.45F * u, 0.05F, 0, TWO_PI, TK, f * (1 - u * 0.6F));
        }
    }

    /** Arc Lattice's line and Your Own's line: segments sliding into place, the strip filling with the power's colour. */
    private static void lineMark(Canvas c, Active a, float t, double reach) {
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1);
        Vec3 from = a.origin(), to = a.target();
        assembleLine(c, from, to, reach, k, colour(a.seed()), fade(t, life, 1, 1));
        // The line itself, strung and waiting where it will strike (Electrokinesis's: an open circuit).
        if (a.piece() == Piece.SYLAR_LATTICE_MARK) CircuitArt.strung(c, from, to, Mth.floor(from.x * 31 + to.z * 17), t, life);
    }

    /** The lattice strikes: Electrokinesis's own stroke from one case to the other, struck again twice, flashing at each end. */
    private static void lattice(Canvas c, Active a, float t) {
        float f = fade(t, a.piece().ticks, 0.5F, 8);
        ElectroArt.bolt(c, a.origin(), a.target(), t, 0.16F, f, a.seed(), 0, 2, 4, false);
        if (c.glow()) {
            float[] ion = rgb(0x84D5FF);
            c.glow(a.origin(), 0.7F, ion, f * 0.55F);
            c.glow(a.target(), 0.7F, ion, f * 0.55F);
        }
    }

    /** Icefall: shards of ice burst up through the ring and stand a moment, then sink. */
    private static void ice(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 10), r = a.scale();
        float rise = smooth(0, 4, t), sink = smooth(life - 10, life, t);
        float[] frost = rgb(0xBFEFFF), pale = rgb(0xEAF8FF);
        if (c.soft()) {
            int n = minimal() ? 7 : 14;
            for (int i = 0; i < n; i++) {
                float ang = TWO_PI * hash(a.seed(), i), d = r * (float) Math.sqrt(hash(a.seed(), 30 + i));
                float h = (0.9F + 1.6F * hash(a.seed(), 60 + i)) * rise * (1 - sink * 0.9F);
                Vec3 base = a.origin().add(Mth.cos(ang) * d, -0.1, Mth.sin(ang) * d);
                Vec3 tip = base.add((hash(a.seed(), 90 + i) - 0.5) * 0.5, h, (hash(a.seed(), 120 + i) - 0.5) * 0.5);
                if (h > 0.05F) c.shard(base, tip, 0.18F + 0.12F * hash(a.seed(), 150 + i), 5, ang, i % 3 == 0 ? pale : frost, 0.8F * f);
            }
        }
        if (c.glow()) {
            c.ring(a.origin().add(0, 0.06, 0), UP, r, 0.1F, 0, TWO_PI, pale, f * 0.6F);
            if (t < 6) c.glow(a.origin().add(0, 1, 0), r * 1.2F, pale, 0.5F * (1 - t / 6));
        }
    }

    /** Fault Line's schematic, with the crack itself growing dark along it. */
    private static void faultMark(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 1, 1);
        assembleLine(c, a.origin(), a.target(), SylarGeometry.FAULT_REACH, k, colour(a.seed()), f);
        if (c.soft()) crack(c, a.origin(), a.target(), a.seed(), k, f * 0.8F);
    }

    private static void crack(Canvas c, Vec3 a, Vec3 b, int seed, float reach, float alpha) {
        Vec3 d = b.subtract(a), side = new Vec3(-d.z, 0, d.x).normalize();
        int n = 24;
        Vec3[] pts = new Vec3[(int) (n * reach) + 1];
        for (int i = 0; i < pts.length; i++) {
            float u = i / (float) n;
            pts[i] = a.add(d.scale(u)).add(side.scale((hash(seed, i) - 0.5) * 0.7)).add(0, 0.04, 0);
        }
        if (pts.length >= 2) c.ribbon(pts, 0.28F, SOOT, alpha, alpha);
    }

    /** The floor heaves along the crack: blocks of stone jump and fall back, dust behind them. */
    private static void fault(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 10);
        Vec3 from = a.origin(), d = a.target().subtract(from);
        double length = d.horizontalDistance();
        if (c.soft()) {
            crack(c, from, a.target(), a.seed(), 1, f);
            for (int i = 0; i < (minimal() ? 6 : 14); i++) {
                float u = (i + hash(a.seed(), i)) / 14F, delay = u * 6;
                float age = t - delay;
                if (age < 0 || age > 14) continue;
                float h = Math.max(0, 0.9F * age - 0.07F * age * age);
                Vec3 p = from.add(d.scale(u)).add(0, h, 0);
                c.box(p, 0.7F, 0.5F, 0.7F, i * 37, age * 6, 0, STONE, f);
            }
        }
        if (c.glow() && t < 4) c.glow(from.add(d.scale(0.5)).add(0, 0.5, 0), (float) length * 0.25F, GILT, 0.4F * (1 - t / 4));
    }

    /** Resonance rolls out: a low wall of sound, shimmering gold, moving at exactly the server's speed. */
    private static void ring(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 1, 6);
        float r = (float) SylarGeometry.ringRadius(t);
        // The hall's ring runs to the wall; the street's (scale: how far it rolls) stops where the server stops it.
        float max = a.scale() > 1.5F ? a.scale() + 0.5F : (float) SylarGeometry.FLOOR_R + 1.5F;
        if (r > max) return;
        float[] gold = colour(MimicColors.index("sonic_resonance"));
        Vec3 base = a.origin().add(0, 0.02, 0);
        if (c.glow()) {
            c.tube(base, r, 0.9F, gold, f * 0.45F, f * 0.05F, Canvas.PLAIN, 0);
            for (int i = 0; i < 3; i++) c.ring(base.add(0, 0.3 * i, 0), UP, r, 0.06F, 0, TWO_PI, i == 0 ? WHITE : gold, f * (0.9F - i * 0.25F));
            c.ring(base.add(0, 3.2, 0), UP, r, 0.04F, 0, TWO_PI, gold, f * 0.3F);
        }
    }

    /** The Second Hand's schematic: the hand along its starting radius, and a dashed arc showing the way it will turn. */
    private static void handMark(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 1, 1);
        Vec3 centre = a.origin();
        double g0 = SylarGeometry.angleOf(a.target().x - centre.x, a.target().z - centre.z);
        Vec3 inner = at(centre, g0, SylarGeometry.HAND_INNER);
        assembleLine(c, inner, a.target(), SylarGeometry.HAND_REACH, k, FIRE, f);
        if (!c.glow()) return;
        double sweep = a.scale(), mid = (SylarGeometry.HAND_INNER + handOuter(a)) / 2;
        // The street's half turn (the frozen city) is read on asphalt and in brown dust, where the hall's thin dashes
        // vanish: there the dashes are wider and the lane's inner and outer edges are drawn too.
        boolean street = true;
        int dashes = 12;
        for (int i = 0; i < dashes; i++) {
            if (i * 1F / dashes > k) break;
            double ga = g0 + sweep * i / dashes, gb = g0 + sweep * (i + 0.55) / dashes;
            arc3(c, centre.add(0, 0.07, 0), mid, ga, gb, street ? 0.2F : 0.08F, f * 0.8F);
            if (street) {
                arc3(c, centre.add(0, 0.06, 0), SylarGeometry.HAND_INNER, ga, gb, 0.1F, f * 0.65F);
                arc3(c, centre.add(0, 0.06, 0), handOuter(a), ga, gb, 0.1F, f * 0.65F);
            }
        }
        Vec3 tip = at(centre, g0 + sweep * k, mid).add(0, 0.07, 0);
        c.glow(tip, 0.5F, FIRE_GOLD, f * k);
    }

    /**
     * The hand of fire sweeping its turn ({@code scale}: a quarter in the hall, a half in the street) at the server's
     * rate, a fading wake of embers behind it.
     */
    private static void hand(Canvas c, Active a, float t) {
        float life = a.piece().ticks;
        Vec3 centre = a.origin();
        double g0 = SylarGeometry.angleOf(a.target().x - centre.x, a.target().z - centre.z), outer = handOuter(a);
        float f = fade(t, life + 6, 0.5F, 6);
        if (c.glow()) {
            for (int trail = 0; trail < 6; trail++) {
                double gt = SylarGeometry.handAngle(g0, Math.max(0, t - trail * 1.5F), a.scale());
                float fa = f * (1 - trail / 6F);
                sheet(c, centre, gt, trail == 0 ? 1.15F : 0.8F - trail * 0.1F, fa, outer);
            }
        }
    }

    /** How far out the hand reaches: to where its target lies (the hall's wall, or twelve blocks in the street). */
    private static double handOuter(Active a) {
        return Math.max(SylarGeometry.HAND_INNER + 1, Math.hypot(a.target().x - a.origin().x, a.target().z - a.origin().z));
    }

    /** A low sheet of flame along the radius at angle {@code g}, from the dais's edge out to {@code r1}. */
    private static void sheet(Canvas c, Vec3 centre, double g, float height, float alpha, double r1) {
        double r0 = SylarGeometry.HAND_INNER;
        int n = 14;
        for (int i = 0; i < n; i++) {
            double ra = r0 + (r1 - r0) * i / n, rb = r0 + (r1 - r0) * (i + 1) / n;
            float wob = 0.2F * Mth.sin(i * 1.7F + (float) g * 20);
            Vec3 a0 = at(centre, g, ra).add(0, 0.02, 0), b0 = at(centre, g, rb).add(0, 0.02, 0);
            Vec3 a1 = a0.add(0, height + wob, 0), b1 = b0.add(0, height - wob, 0);
            c.tri(a0, b0, b1, FIRE, alpha * 0.8F, alpha * 0.8F, 0);
            c.tri(a0, b1, a1, FIRE, alpha * 0.8F, 0, 0);
            c.tri(a0, b0, b0.add(0, height * 0.45, 0), FIRE_GOLD, alpha, alpha, alpha * 0.3F);
        }
        beam(c, at(centre, g, r0).add(0, 0.05, 0), at(centre, g, r1).add(0, 0.05, 0), 0.1F, FIRE_EDGE, FIRE, FIRE_GOLD, alpha);
        // The band it burns along the floor, as wide as its reach.
        double half = SylarGeometry.HAND_REACH;
        Vec3 side = new Vec3(Math.cos(g), 0, Math.sin(g)).scale(half);
        Vec3 a0 = at(centre, g, r0).add(0, 0.04, 0), b0 = at(centre, g, r1).add(0, 0.04, 0);
        c.tri(a0.add(side), a0.subtract(side), b0.subtract(side), FIRE, alpha * 0.45F, alpha * 0.45F, alpha * 0.45F);
        c.tri(a0.add(side), b0.subtract(side), b0.add(side), FIRE, alpha * 0.45F, alpha * 0.45F, alpha * 0.45F);
    }

    /** Blur's three dashes assembling in turn. */
    private static void blurMark(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = Mth.clamp((t / life) * 1.2F - a.seed() * 0.1F, 0, 1);
        assembleLine(c, a.origin(), a.target(), SylarGeometry.BLUR_REACH, k, colour(MimicColors.index("superspeed")), fade(t, life, 1, 1));
    }

    /** A dash: a streak of gold where he ran. */
    private static void blur(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float f = fade(t, a.piece().ticks, 0.5F, 6);
        float[] gold = colour(MimicColors.index("superspeed"));
        Vec3 from = a.origin().add(0, 1, 0), to = a.target().add(0, 1, 0);
        beam(c, from, to, 0.18F, rgb(0xFF8C1E), gold, rgb(0xFFF4C8), f);
        StoryArt.filament(c, from, to, a.seed(), 0.3F, 0.03F, f * 0.7F);
    }

    /**
     * The Light at 6:14: rays assemble outward from him to the walls, each stopping at the first block in its way, so the
     * shadows behind the pillars show where to stand. A light that will fail (scale 2) shakes apart at seven tenths.
     */
    private static void lightMark(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Entity e = a.bound(c);
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 1, 1);
        boolean fails = a.scale() > 1.5F;
        float broken = fails ? smooth(0.68F, 0.8F, k) : 0;
        Vec3 eye = e != null ? e.getEyePosition(c.partial) : a.target();
        float sunR = 0.4F + 1.4F * k * (1 - broken);
        c.glow(eye, sunR * 2.2F, SUN, f * (0.4F + 0.4F * k) * (1 - broken));
        c.glow(eye, sunR, LIGHT, f * 0.9F * (1 - broken));
        int rays = minimal() ? 24 : 48;
        // The ground it lights round: the hall's middle, or where he rose in the street (the fireball's ground zero).
        Vec3 centre = a.origin();
        for (int i = 0; i < rays; i++) {
            double g = i * TWO_PI / rays;
            Vec3 end = at(centre, g, SylarGeometry.FLOOR_R).add(0, 0.8, 0);
            Vec3 stop = clipped(c, eye, end, e);
            float s = seat(k, (i * 7) % rays, rays);
            if (s <= 0.01F) continue;
            Vec3 drop = new Vec3(0, -broken * 3 * hash(i, 3), 0);
            Vec3 tip = eye.lerp(stop, s).add(drop);
            float al = f * (0.25F + 0.6F * s) * (1 - broken);
            c.line(eye, tip, 0.05F, BRASS, al, al * 0.6F);
            c.line(eye, tip, 0.016F, GILT, al, al);
            if (!fails && s > 0.95F && stop.distanceToSqr(end) > 1) c.glow(stop, 0.35F, GILT, al);
        }
    }

    private static Vec3 clipped(Canvas c, Vec3 from, Vec3 to, Entity e) {
        if (c.level == null) return to;
        var hit = c.level.clip(e != null ? new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)
                : new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    /** The light lands: a white sun where he hangs, and every ray that reaches the walls burning white. */
    private static void light(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Entity e = a.bound(c);
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 24);
        Vec3 eye = a.origin();
        float grow = smooth(0, 6, t);
        c.glow(eye, 3 + 10 * grow, LIGHT, f * 0.9F);
        c.glow(eye, 6 + 18 * grow, SUN, f * 0.45F);
        c.sphere(eye, 1.2F + 2.5F * grow, LIGHT, f * 0.5F);
        Vec3 centre = a.target();
        int rays = minimal() ? 24 : 48;
        for (int i = 0; i < rays; i++) {
            Vec3 end = at(centre, i * TWO_PI / rays, SylarGeometry.FLOOR_R).add(0, 0.8, 0);
            Vec3 stop = clipped(c, eye, end, e);
            c.line(eye, stop, 0.35F, SUN, f * 0.4F, f * 0.2F);
            c.line(eye, stop, 0.08F, LIGHT, f, f * 0.7F);
        }
        c.ring(centre.add(0, 0.05, 0), UP, (float) SylarGeometry.FLOOR_R * grow, 0.6F, 0, TWO_PI, LIGHT, f * 0.6F);
    }

    /** A backfire: the case bursts, glass flies, and the power lashes into his chest. */
    private static void backfire(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 14);
        float[] col = colour(a.seed());
        Entity e = a.bound(c);
        Vec3 from = a.origin(), to = e != null ? e.getPosition(c.partial).add(0, 1.1, 0) : a.target();
        if (c.glow()) {
            c.glow(from, 2.4F * smooth(0, 4, t), col, f * 0.8F);
            for (int i = 0; i < 3; i++) StoryArt.filament(c, from, to, a.seed() + i * 13 + (int) (t / 2), 0.6F, 0.06F, f);
            c.glow(to, 1.4F, col, f * 0.7F);
        }
        if (c.soft()) for (int i = 0; i < (minimal() ? 5 : 12); i++) {
            float ang = TWO_PI * hash(a.seed(), i), pitch = hash(a.seed(), 30 + i) * 1.2F, sp = 0.18F + 0.15F * hash(a.seed(), 60 + i);
            Vec3 p = from.add(Mth.cos(ang) * Mth.cos(pitch) * sp * t, Mth.sin(pitch) * sp * t - 0.02 * t * t, Mth.sin(ang) * Mth.cos(pitch) * sp * t);
            c.box(p, 0.16F, 0.02F, 0.12F, t * 20 + i * 30, t * 13, i * 9, GLASS, f * 0.7F);
        }
    }

    /** His concentration breaks: the loupe at his eye cracks apart in brass shards. */
    private static void stagger(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float f = fade(t, a.piece().ticks, 0.5F, 12);
        Entity e = a.bound(c);
        Vec3 eye = e != null ? e.getEyePosition(c.partial) : a.origin();
        for (int i = 0; i < 8; i++) {
            float ang = i * TWO_PI / 8 + hash(a.seed(), i), d = 0.15F + 0.09F * t;
            Vec3 p = eye.add(Mth.cos(ang) * d, Mth.sin(ang) * d - 0.01 * t * t, 0);
            c.line(p, p.add(Mth.cos(ang) * 0.2, Mth.sin(ang) * 0.2, 0.05), 0.04F, BRASS, f, f);
        }
        c.glow(eye, 0.7F, GILT, f * 0.6F);
    }

    /** A phase changes: a violet shove rolls out from him, and a ring of the new phase's colour flashes on the floor. */
    private static void phase(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, f = fade(t, life, 0.5F, 14), k = smooth(0, 16, t);
        Vec3 at = a.origin();
        for (int i = 0; i < 3; i++) {
            float r = 1 + 9 * Mth.clamp(k - i * 0.12F, 0, 1);
            c.ring(at.add(0, 0.6 + i * 0.4, 0), UP, r, 0.12F, 0, TWO_PI, TK, f * (1 - k * 0.5F));
        }
        float[] col = a.scale() >= 3 ? GILT : RED;
        Entity e = a.bound(c);
        Vec3 ground = a.target();
        c.ring(ground.add(0, 0.05, 0), UP, (float) SylarGeometry.FLOOR_R * k, 0.4F, 0, TWO_PI, col, f * 0.5F);
    }

    /** How long what held him stands shut in his eyes, and when its last part has let go. */
    private static final float SHUT = 5, UNSEATED = 13;

    /**
     * What tried to hold him, as he sees it: a cage of brass closes round where he stood, a hand sweeps round it, and each
     * bar it passes lets go and flies. In the middle the second he stepped out of shuts behind him, a slit of violet light.
     */
    private static void unbound(Canvas c, Active a, float t) {
        float life = a.piece().ticks, tall = Math.max(1.4F, a.scale()) + 0.35F, r = 0.85F, f = fade(t, life, 1, 9);
        Vec3 feet = a.origin().add(0, 0.05, 0);
        float in = smooth(0, SHUT * 0.8F, t), sweep = Mth.clamp((t - SHUT) / (UNSEATED - SHUT), 0, 1);
        int bars = minimal() ? 6 : 10;
        for (int i = 0; i < bars; i++) {
            double g = i * TWO_PI / bars;
            float gone = Math.max(0, t - Mth.lerp(i / (float) bars, SHUT, UNSEATED)), spin = 0.10F + 0.16F * hash(a.seed(), i);
            double out = r + (1 - in) * 1.1 + gone * (0.13 + 0.09 * hash(a.seed(), 30 + i));
            Vec3 mid = at(feet, g + gone * 0.02, out).add(0, tall / 2 + (1 - in) * 0.6 + gone * 0.16 - gone * gone * 0.012, 0);
            if (mid.y < feet.y) continue;
            // Each a slim brass rod with a bead at either end, tumbling as it goes and drawn back to nothing: never a plank in your face.
            float roll = gone * spin * (i % 2 == 0 ? 1 : -1), half = tall * 0.48F * (1 - 0.85F * smooth(5, 15, gone));
            double tilt = Math.cos(roll) * Math.cos(roll * 0.6), lean = Math.cos(roll) * Math.sin(roll * 0.6);
            Vec3 along = new Vec3(-Math.sin(roll) * Math.cos(g) - lean * Math.sin(g), tilt, -Math.sin(roll) * Math.sin(g) + lean * Math.cos(g)).scale(half);
            if (c.solid()) {
                c.box(mid, 0.026F, half, 0.026F, (float) g, roll * 0.6F, roll, BRASS, 1);
                for (int end = -1; end <= 1; end += 2) c.box(mid.add(along.scale(end)), 0.05F, 0.05F, 0.05F, (float) g, roll * 0.6F, roll, GILT, 1);
            }
            if (c.glow()) {
                // Hot from the hand that let it go, cooling as it flies.
                beam(c, mid.subtract(along), mid.add(along), 0.07F, DEEP, BRASS, GILT, f * in * (gone <= 0 ? 0.75F : Math.max(0.25F, 1 - gone / 9)));
                // Where it let go: a click of light, at its foot and its head.
                if (gone > 0 && gone < 4) for (int end = 0; end < 2; end++) c.glow(at(feet, g, r).add(0, end * tall, 0), 0.22F, GILT, (1 - gone / 4) * f);
            }
        }
        if (!c.glow()) return;
        // Its two hoops: shut while it stands, then the top one lifts off tilting and the bottom one drops and spreads.
        float loose = Math.max(0, t - UNSEATED + 3);
        for (int end = 0; end < 2; end++) {
            float up = end == 1 ? tall + loose * 0.12F : 0, wide = r + (1 - in) * 0.8F + loose * (end == 1 ? 0.03F : 0.12F);
            Vec3 axis = end == 1 ? new Vec3(Mth.sin(loose * 0.09F) * 0.9, 1, 0.25 * Mth.sin(loose * 0.07F)).normalize() : UP;
            float shown = f * in * (1 - smooth(4, 14, loose));
            c.ring(feet.add(0, up, 0), axis, wide, 0.09F, 0, TWO_PI, BRASS, shown);
            c.ring(feet.add(0, up, 0), axis, wide, 0.03F, 0, TWO_PI, GILT, shown);
        }
        // The hand that goes round it.
        if (t >= SHUT && sweep < 1) for (int end = 0; end < 2; end++) {
            Vec3 hub = feet.add(0, end * tall, 0);
            beam(c, hub, at(hub, sweep * TWO_PI, r), 0.045F, DEEP, BRASS, GILT, f);
        }
        // The second he stepped out of, shutting.
        float slit = Mth.clamp(1 - t / 9, 0, 1);
        if (slit > 0) {
            Vec3 foot = feet.add(0, 0.1, 0), head = feet.add(0, tall - 0.2, 0);
            c.line(foot, head, 0.42F * slit * slit, STOP_DEEP, 0.35F * slit, 0.35F * slit);
            c.line(foot, head, 0.16F * slit, STOP, 0.8F * slit, 0.8F * slit);
            c.line(foot, head, 0.05F, STOP_PALE, slit, slit);
        }
    }

    /** The ring he throws you out of: it seats under you as any mark of his does, and its arrows climb, faster as it closes. */
    private static void flingMark(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 1, 2), r = a.scale();
        assembleRing(c, a.origin(), r, k, colour(a.seed()), f);
        if (!c.glow()) return;
        for (int i = 0; i < 3; i++) {
            float climb = Mth.frac(k * k * 2.4F + i / 3F), y = 0.2F + climb * 2.3F, shown = f * k * Mth.sin(climb * PI);
            for (int j = 0; j < 4; j++) {
                double g = j * PI / 2 + PI / 4;
                Vec3 tip = at(a.origin(), g, r * 0.82).add(0, y + 0.34, 0);
                c.line(at(a.origin(), g - 0.26, r * 0.82).add(0, y, 0), tip, 0.05F, TK, shown, shown);
                c.line(at(a.origin(), g + 0.26, r * 0.82).add(0, y, 0), tip, 0.05F, TK, shown, shown);
            }
        }
    }

    /** Folded into or out of the hall: a clock face opens round them (arriving) or closes on them (leaving, home). */
    private static void arrive(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        Entity e = a.bound(c);
        Vec3 at = e != null ? e.getPosition(c.partial).add(0, 1, 0) : a.origin().add(0, 1, 0);
        boolean leaving = a.scale() < 1.5F;
        float k = leaving ? 1 - smooth(0, life * 0.8F, t) : smooth(0, life * 0.6F, t);
        float r = 0.3F + 1.6F * k;
        c.ring(at, UP, r, 0.08F, 0, TWO_PI, BRASS, f);
        c.ring(at, UP, r * 0.82F, 0.04F, 0, TWO_PI, GILT, f * 0.8F);
        for (int h = 0; h < 12; h++) c.spoke(at, UP, h * TWO_PI / 12, r * 0.86F, r, 0.05F, GILT, f);
        float hand = t * 0.5F * (leaving ? -1 : 1);
        c.spoke(at, UP, hand, 0, r * 0.8F, 0.06F, GILT, f);
        c.glow(at, r, GILT, f * 0.25F);
    }

    // ------------------------------------------------------------------
    // The frozen city (his second fight, story/sylar/FrozenCityFight)
    // ------------------------------------------------------------------

    /** Whether the Sylar {@code a} is bound to has stopped winding up (broken off): its mark goes with it. */
    private static boolean brokenOff(Canvas c, Active a, float t) {
        return t > 2 && a.bound(c) instanceof SylarEntity s && (s.flags() & (SylarEntity.CASTING | SylarEntity.BRACED)) == 0;
    }

    /**
     * Hiro's Blade: a wedge of the road in front of him, its arcs and edges sliding in from outside and seating as the
     * slash comes ({@code scale}: the half angle; {@code seed}: the windup, shorter straight out of the smoke).
     */
    private static void bladeMark(Canvas c, Active a, float t) {
        if (!c.glow() || brokenOff(c, a, t)) return;
        float life = a.seed() > 0 && a.seed() <= a.piece().ticks ? a.seed() : a.piece().ticks;
        if (t > life + 1) return;
        float k = Mth.clamp(t / life, 0, 1), f = fade(t, life + 1, 1, 1);
        Vec3 o = a.origin().add(0, 0.06, 0);
        double r = Math.hypot(a.target().x - o.x, a.target().z - o.z), half = a.scale();
        double g0 = SylarGeometry.angleOf(a.target().x - o.x, a.target().z - o.z);
        for (int i = 0; i < 5; i++) {
            float s = seat(k, i, 5), off = 1 - s;
            double ga = g0 - half + 2 * half * i / 5 + 0.03, gb = g0 - half + 2 * half * (i + 1) / 5 - 0.03;
            arc3(c, o.add(0, off * 1.1, 0), r * (1 + off * 0.4), ga, gb, 0.07F, f * (0.25F + 0.75F * s));
        }
        if (half < 3) for (int side = -1; side <= 1; side += 2) {
            float s = seat(k, side < 0 ? 0 : 1, 2);
            double g = g0 + side * half;
            beam(c, at(o, g, 0.4 + (1 - s) * r * 0.5), at(o, g, r), 0.06F, DEEP, BRASS, GILT, f * (0.3F + 0.7F * s));
        }
        // The wedge fills red as it nears.
        int n = half > 3 ? 20 : 8;
        float fill = f * 0.3F * k * k;
        for (int i = 0; i < n; i++) {
            double ga = g0 - half + 2 * half * i / n, gb = g0 - half + 2 * half * (i + 1) / n;
            c.tri(o, at(o, ga, r), at(o, gb, r), RED, fill, fill, fill);
        }
        if (k > 0.94F) arc3(c, o, r, g0 - half, g0 + half, 0.14F, f * (k - 0.94F) / 0.06F);
    }

    /** The slash: a bright crescent sweeping across the wedge at waist height, then a fading wake. */
    private static void blade(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float f = fade(t, a.piece().ticks, 0.3F, 6);
        Vec3 o = a.origin().add(0, 1.1, 0);
        double r = Math.hypot(a.target().x - o.x, a.target().z - o.z), half = a.scale();
        double g0 = SylarGeometry.angleOf(a.target().x - o.x, a.target().z - o.z);
        float k = smooth(0, half > 3 ? 6 : 4, t);
        // Seed 1: a cut from his left, or all the way round, goes the other way.
        int way = a.seed() == 1 ? -1 : 1;
        double from = g0 + half * way, to = from - 2 * half * way * k;
        Vec3[] outer = arc(o, r * 0.85, to, from), inner = arc(o, r * 0.55, to, from);
        c.ribbon(outer, 0.5F, rgb(0xD8E4F0), f * 0.35F, f * 0.05F);
        c.ribbon(outer, 0.12F, WHITE, f, f * 0.2F);
        c.ribbon(inner, 0.08F, GILT, f * 0.6F, f * 0.1F);
        c.glow(at(o, to, r * 0.75), 0.6F, WHITE, f * (1 - k * 0.5F));
    }

    /** Whether a mark's {@code seed} says its cut waits in stopped time (story/sylar/FrozenCityBlade.SECOND). */
    private static boolean held(int seed) { return seed >= com.jayptucker.heroesevolved.story.sylar.FrozenCityBlade.SECOND; }
    private static int windup(int seed) { return held(seed) ? seed - com.jayptucker.heroesevolved.story.sylar.FrozenCityBlade.SECOND : seed; }

    /**
     * A lane his sword is about to come down ({@code scale}: half its width; {@code seed}: its windup): two brass edges run
     * out from his feet to its end, the road between them fills red behind a bright front that reaches the end exactly as
     * the cut lands, and chevrons say which way. A cut held in stopped time fills violet, and nobody's body winds it up.
     */
    private static void thrustMark(Canvas c, Active a, float t) {
        boolean held = held(a.seed());
        float life = windup(a.seed());
        if (!c.glow() || !held && brokenOff(c, a, t) || t > life + 1) return;
        float k = Mth.clamp(t / life, 0, 1), f = fade(t, life + 1, 1, 1);
        Vec3 o = a.origin().add(0, 0.06, 0), d = new Vec3(a.target().x - o.x, 0, a.target().z - o.z);
        double length = d.length();
        if (length < 0.2) return;
        Vec3 dir = d.scale(1 / length), side = new Vec3(-dir.z, 0, dir.x).scale(a.scale());
        float[] body = held ? TK : BRASS, deep = held ? TK_DEEP : DEEP, fill = held ? TK : RED;
        float out = smooth(0, 0.35F, k);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 e = side.scale(s);
            beam(c, o.add(e), o.add(e).add(dir.scale(length * out)), 0.06F, deep, body, held ? WHITE : GILT, f * 0.9F);
        }
        Vec3 tip = o.add(dir.scale(length * out));
        beam(c, tip.add(side), tip.add(side.scale(-1)), 0.06F, deep, body, held ? WHITE : GILT, f * out);
        // The danger, filling to the end.
        Vec3 front = o.add(dir.scale(length * k)), l = o.add(side), r = o.add(side.scale(-1));
        float fa = f * (0.12F + 0.24F * k);
        c.tri(l, r, front.add(side.scale(-1)), fill, fa, fa, fa);
        c.tri(l, front.add(side.scale(-1)), front.add(side), fill, fa, fa, fa);
        c.line(front.add(side), front.add(side.scale(-1)), 0.09F, held ? WHITE : GILT, f * 0.8F, f * 0.8F);
        for (double u = 1.2; u < length * out - 0.3; u += 1.8) {
            Vec3 m = o.add(dir.scale(u + 0.45)), b0 = o.add(dir.scale(u)).add(side.scale(0.55)), b1 = o.add(dir.scale(u)).add(side.scale(-0.55));
            c.line(b0, m, 0.05F, body, f * 0.3F, f * 0.6F);
            c.line(b1, m, 0.05F, body, f * 0.3F, f * 0.6F);
        }
        if (k > 0.9F) beam(c, o, tip, 0.1F, deep, body, WHITE, f * (k - 0.9F) / 0.1F);
    }

    /** The cut down the lane: a hard white line with its wake peeling off either side. */
    private static void thrust(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        boolean held = held(a.seed());
        float f = fade(t, a.piece().ticks, 0.3F, 8), k = smooth(0, 2.5F, t);
        Vec3 o = a.origin().add(0, 1.15, 0), d = a.target().add(0, 1.15, 0).subtract(o), dir = d.normalize();
        Vec3 side = new Vec3(-dir.z, 0, dir.x), tip = o.add(d.scale(k));
        float[] glow = held ? TK : rgb(0xD8E4F0);
        c.line(o, tip, 0.5F, glow, 0, f * 0.35F);
        c.line(o, tip, 0.1F, WHITE, f * 0.2F, f);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 off = side.scale(s * (0.12 + 0.09 * t)).add(0, 0.02 * t, 0);
            c.line(o.add(d.scale(0.15)).add(off), tip.add(off.scale(0.4)), 0.05F, held ? TK : GILT, 0, f * 0.5F);
        }
        c.glow(tip, 0.55F, WHITE, f * (1 - k * 0.4F));
    }

    /** Where he comes down ({@code scale}: its radius, {@code seed}: the windup): the ring seats, and red closes in on its middle. */
    private static void slamMark(Canvas c, Active a, float t) {
        float life = windup(a.seed());
        if (!c.glow() || brokenOff(c, a, t) || t > life + 1) return;
        float k = Mth.clamp(t / life, 0, 1), f = fade(t, life + 1, 1, 1);
        assembleRing(c, a.origin(), a.scale(), k, RED, f);
        Vec3 p = a.origin().add(0, 0.08, 0);
        c.ring(p, UP, a.scale() * (1 - 0.94F * k), 0.12F, 0, TWO_PI, RED, f * 0.85F);
    }

    /** Steel on a raised shield (seed 0), a blow let by (1), or his guard broken open (2). */
    private static void clash(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float f = fade(t, a.piece().ticks, 0.2F, 9), size = a.scale();
        Vec3 o = a.origin(), from = a.target().subtract(o);
        Vec3 axis = from.lengthSqr() < 1.0E-4 ? UP : from.normalize();
        int kind = a.seed();
        float[] col = kind == 1 ? TK : GILT;
        c.ring(o, axis, size * (0.25F + 0.32F * t), 0.09F * size * (1 - t / 16), 0, TWO_PI, col, f);
        if (kind == 1) { c.ring(o, axis, size * (0.1F + 0.2F * t), 0.04F, 0, TWO_PI, WHITE, f * 0.7F); return; }
        Vec3 u = axis.cross(Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : UP).normalize(), v = axis.cross(u);
        int n = kind == 2 ? 18 : 11;
        for (int i = 0; i < n; i++) {
            float ang = i * TWO_PI / n + hash(a.seed() + 3, i), sp = size * (0.12F + 0.1F * hash(i, 7));
            Vec3 way = u.scale(Mth.cos(ang)).add(v.scale(Mth.sin(ang))).add(axis.scale(0.5));
            Vec3 head = o.add(way.scale(sp * t * 1.6)).add(0, -0.012 * t * t, 0);
            c.line(head.subtract(way.scale(0.16 + sp)), head, 0.035F * size, kind == 2 ? BRASS : GILT, 0, f);
        }
        c.glow(o, size * (kind == 2 ? 1.5F : 0.8F), WHITE, f * (1 - smooth(0, 4, t)));
        // His guard goes: the watch he fights by flies apart.
        if (kind == 2) for (int i = 0; i < 3; i++)
            gear(c, o.add(u.scale(Math.cos(i * 2.1) * 0.12 * t)).add(v.scale(Math.sin(i * 2.1) * 0.12 * t)).add(0, -0.01 * t * t, 0), axis, 0.28F + 0.1F * i, 8 + 2 * i, t * (0.3F - 0.25F * i), f);
    }

    /**
     * He sees how it is done (time/wayback/WayBackButterfly): round the one who came back, brass parts gather out of the
     * air and seat as the works of a watch he has never seen inside: three rings at their ankles, waist and shoulders, a dial
     * standing behind them whose hands run backwards, and the escapement that lets go. Thin threads read each part to his
     * eye. When the last seats it clicks, folds up small, and goes to him.
     */
    private static void insight(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, k = Mth.clamp(t / 46, 0, 1), away = smooth(58, life - 2, t), f = fade(t, life, 3, 4);
        Entity e = a.bound(c);
        Vec3 feet = a.origin(), eye = a.target(), mid = feet.add(0, 1.15, 0);
        Vec3 toward = new Vec3(eye.x - feet.x, 0, eye.z - feet.z).normalize(), side = new Vec3(-toward.z, 0, toward.x);
        if (e != null) { Vec3 at = e.getPosition(c.partial); feet = new Vec3(at.x, feet.y, at.z); mid = feet.add(0, 1.15, 0); }
        // Seated, it all folds into one bright point and runs home to his eye.
        Vec3 home = mid.lerp(eye, away * away);
        float size = 1 - 0.96F * away;
        double[] heights = {-1.0, 0, 0.62};
        float[] radii = {0.95F, 0.78F, 0.62F};
        for (int r = 0; r < 3; r++) {
            Vec3 centre = home.add(0, heights[r] * size, 0);
            float spin = t * (r == 1 ? -0.09F : 0.07F);
            for (int i = 0; i < 6; i++) {
                float s = seat(k, r * 6 + i, 18), off = 1 - s;
                double g0 = i * PI / 3 + 0.08 + spin + off, g1 = (i + 1) * PI / 3 - 0.08 + spin + off;
                arc3(c, centre.add(0, off * (r == 0 ? 0.9 : -0.6), 0), radii[r] * size * (1 + off * 1.3), g0, g1, 0.035F * size + 0.006F, f * s);
            }
            for (int i = 0; i < 12; i++) {
                float s = seat(k, r * 6 + i / 2, 18);
                double g = i * PI / 6 + spin;
                c.line(at(centre, g, radii[r] * size), at(centre, g, radii[r] * size * 1.12), 0.035F * size, BRASS, f * s * 0.8F, f * s * 0.8F);
            }
        }
        // The dial behind them, its hands running back.
        Vec3 dial = home.add(toward.scale(-0.75 * size)).add(0, 0.35 * size, 0);
        float d = smooth(0.25F, 0.85F, k);
        if (d > 0.01F) {
            float r = 0.85F * size * (0.6F + 0.4F * d);
            gear(c, dial, toward, r, 24, -t * 0.03F, f * d * 0.4F);
            for (int h = 0; h < 12; h++) c.spoke(dial, toward, h * TWO_PI / 12, r * 0.8F, r * 0.93F, 0.03F * size, GILT, f * d);
            float back = -(float) Math.pow(Math.max(0, t - 12), 1.5) * 0.035F;
            c.spoke(dial, toward, back, 0, r * 0.75F, 0.035F * size, WHITE, f * d);
            c.spoke(dial, toward, back / 12, 0, r * 0.5F, 0.05F * size, GILT, f * d);
            gear(c, dial.add(side.scale(0.78 * size)).add(0, -0.62 * size, 0), toward, 0.3F * size, 12, t * 0.09F, f * d * 0.7F);
        }
        // Threads: each part read, one after another.
        if (away < 0.5F) for (int i = 0; i < 5; i++) {
            float s = seat(k, i, 5) * (1 - away * 2);
            Vec3 part = home.add(toward.scale(0.4)).add(side.scale(0.7 * Math.cos(i * 1.9 + t * 0.03))).add(0, -0.9 + i * 0.42, 0);
            c.line(eye, part, 0.012F, GILT, f * s * 0.5F, f * s * 0.7F);
        }
        float click = smooth(44, 47, t) * (1 - smooth(47, 56, t));
        if (click > 0.01F) { c.glow(home, 1.6F, GILT, f * click * 0.6F); c.ring(home, UP, 0.9F + 0.12F * (t - 44), 0.05F, 0, TWO_PI, WHITE, f * click); }
        if (away > 0) c.glow(home, 0.25F + 0.3F * (1 - away), GILT, f * away);
        c.glow(eye, 0.12F + 0.12F * away, GILT, f * (0.4F + 0.6F * away));
    }

    /**
     * Black smoke: a column of soot gathering in on itself where he will step out (or where he stepped from), a few
     * brass sparks in it. {@code scale} 2 is a phase's arrival: wider and taller.
     */
    private static void smoke(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 2, 6);
        boolean big = a.scale() >= 1.5F;
        float size = big ? 1.8F : 1;
        Vec3 at = a.origin();
        float gather = 1 - 0.6F * smooth(0, life * 0.7F, t);
        int n = minimal() ? 8 : 18;
        if (c.soft()) {
            for (int i = 0; i < n; i++) {
                float ang = TWO_PI * hash(a.seed(), i) + t * (0.18F + 0.1F * hash(a.seed(), 30 + i));
                float rad = (0.4F + 0.9F * hash(a.seed(), 60 + i)) * gather * size;
                float h = (0.1F + 2.3F * hash(a.seed(), 90 + i)) * size + 0.03F * t;
                c.sphere(at.add(Mth.cos(ang) * rad, h, Mth.sin(ang) * rad), (0.35F + 0.3F * hash(a.seed(), 120 + i)) * size, SOOT, f * 0.55F);
            }
        }
        if (c.glow()) {
            for (int i = 0; i < 5; i++) {
                float ang = TWO_PI * hash(a.seed(), 200 + i) - t * 0.3F, rad = 0.7F * gather * size;
                Vec3 p = at.add(Mth.cos(ang) * rad, (0.4 + 1.6 * hash(a.seed(), 210 + i)) * size, Mth.sin(ang) * rad);
                c.glow(p, 0.12F, GILT, f * 0.8F);
            }
            c.ring(at.add(0, 0.05, 0), UP, 1.1F * size * gather, 0.06F, 0, TWO_PI, BRASS, f * 0.5F);
        }
    }

    /**
     * The debris shell: violet bands of his telekinesis round his waist and chest binding the slabs that circle him (the
     * slabs themselves are real blocks in the air), a brass ring at his feet. It goes when the shell does.
     */
    private static void shell(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        if (!(a.bound(c) instanceof SylarEntity s) || !s.shelled() && t > 4) return;
        float f = fade(t, a.piece().ticks, 4, 6), now = clock(c, t);
        Vec3 feet = s.getPosition(c.partial);
        float r = (float) com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.SHELL_RADIUS;
        for (int i = 0; i < 3; i++) {
            float h = 0.7F + 0.45F * i, spin = now * (0.08F + 0.03F * i) * (i % 2 == 0 ? 1 : -1);
            c.ring(feet.add(0, h, 0), UP, r, 0.05F, spin, spin + TWO_PI * 0.8F, TK, f * 0.55F);
        }
        c.ring(feet.add(0, 0.06, 0), UP, r + 0.3F, 0.07F, 0, TWO_PI, BRASS, f * 0.6F);
        c.glow(feet.add(0, 1.1, 0), r * 1.1F, TK, f * 0.12F);
    }

    /**
     * Reach for the Holder: a line of brass segments with a violet core, seating one after another from his hand out to
     * the holder over its three seconds, and a ring closing round them. Cut, it goes.
     */
    private static void reachMark(Canvas c, Active a, float t) {
        if (!c.glow() || brokenOff(c, a, t)) return;
        Entity e = a.bound(c);
        float life = a.piece().ticks, k = Mth.clamp(t / life, 0, 1), f = fade(t, life, 2, 1);
        Vec3 from = e != null ? handOf(e, c.partial) : a.origin(), to = a.target();
        double length = from.distanceTo(to);
        if (length < 0.5) return;
        Vec3 d = to.subtract(from);
        int n = Math.max(3, (int) (length / 1.2));
        for (int i = 0; i < n; i++) {
            float s = seat(k, i, n), off = 1 - s;
            if (s <= 0.01F) continue;
            Vec3 lift = new Vec3(0, off * 1.4 * (i % 2 == 0 ? 1 : -1), 0);
            Vec3 p0 = from.add(d.scale((i + 0.1) / n)).add(lift), p1 = from.add(d.scale((i + 0.9) / n)).add(lift);
            beam(c, p0, p1, 0.06F, DEEP, BRASS, GILT, f * (0.3F + 0.7F * s));
            c.line(p0, p1, 0.03F, TK_CORE, f * s, f * s);
        }
        float ring = 1.5F - 0.9F * k;
        for (int i = 0; i < 4; i++) {
            float g0 = i * TWO_PI / 4 + t * 0.05F;
            c.ring(to, UP, ring, 0.06F, g0, g0 + TWO_PI / 4 - 0.25F, TK, f * (0.4F + 0.6F * k));
        }
        c.glow(to, 0.6F + 0.6F * k, TK, f * 0.4F * k);
    }

    /**
     * The hanging wreckage: a violet outline round the slab, trembling, a dashed line down to the ring it would fall in,
     * and how near it is to falling as a gilt arc round that ring; to anyone whose power can bring it down (seed 1), a gilt
     * glint on the slab.
     */
    private static void wreck(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, f = fade(t, life, 3, 3), now = clock(c, t);
        Vec3 at = a.origin();
        Vec3 shake = new Vec3(Mth.sin(now * 1.7F) * 0.03, 0, Mth.cos(now * 1.3F) * 0.03);
        double hx = 1.6, hy = 0.6, hz = 1.1;
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) v[i] = at.add(shake).add((i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz);
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) c.line(v[e[0]], v[e[1]], 0.04F, TK, f * 0.7F, f * 0.7F);
        Vec3 ground = a.target().add(0, 0.06, 0);
        for (int i = 0; i < 8; i += 2) c.line(at.lerp(ground, i / 8.0), at.lerp(ground, (i + 1) / 8.0), 0.03F, TK, f * 0.5F, f * 0.5F);
        float r = (float) com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.WRECK_UNDER;
        c.ring(ground, UP, r, 0.05F, 0, TWO_PI, TK, f * 0.4F);
        if (a.scale() > 0.01F) c.ring(ground, UP, r, 0.12F, 0, TWO_PI * Math.min(1, a.scale()), GILT, f * 0.8F);
        if (a.seed() == 1) {
            float wink = 0.5F + 0.5F * Mth.sin(now * 0.25F);
            c.glow(at.add(hx * 0.7, hy, -hz * 0.6), 0.25F + 0.25F * wink, GILT, f * (0.4F + 0.6F * wink));
        }
    }

    /** Lifting a friend: a violet ring at their feet, the share lifted filling it in gilt, and a flash when they stand. */
    private static void lift(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, f = fade(t, life, 1, 4);
        Entity e = a.bound(c);
        Vec3 feet = (e != null ? e.getPosition(c.partial) : a.origin()).add(0, 0.06, 0);
        float share = Mth.clamp(a.scale(), 0, 1);
        c.ring(feet, UP, 0.95F, 0.05F, 0, TWO_PI, TK, f * 0.6F);
        if (share > 0.01F) c.ring(feet, UP, 0.95F, 0.11F, 0, TWO_PI * share, GILT, f);
        if (share >= 0.999F) {
            float k = smooth(0, life, t);
            c.ring(feet.add(0, 0.3 + 1.4 * k, 0), UP, 0.9F + 0.5F * k, 0.06F, 0, TWO_PI, GILT, f * (1 - k));
            c.glow(feet.add(0, 1, 0), 1.2F, GILT, 0.5F * (1 - k));
        }
    }
}
