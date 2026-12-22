package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.dungeon.CoilEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.NavigatorEntity;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Everything drawn in the Halcyon Drift (docs/relics-and-dungeons.md), in three hands. The <b>Endborn</b>: a violet seam, a
 * lens of nothing with a bright edge, which opens where one will step out. The <b>ship</b>: amber hazard marks, steam, and
 * the magnets' cold light running up the walls. The <b>Navigator</b>: a compass, ivory and red on the deck, whose north is
 * gold and safe, and whose needle and rose are driven by the server's own ticks ({@link com.jayptucker.heroesevolved.dungeon.FreighterGeometry}).
 */
final class FreighterArt {
    private static final float[] SEAM = rgb(0xB56CFF), SEAM_HOT = rgb(0xF0DCFF), VOID = rgb(0x05010C),
            AMBER = rgb(0xFFA62B), AMBER_HOT = rgb(0xFFE6B0), STEAM = rgb(0xE9EEF2),
            FIELD = rgb(0x3FD6E0), FIELD_HOT = rgb(0xDFFFFF), COPPER = rgb(0xB8683E), COPPER_DARK = rgb(0x6A3A26), CORE_DARK = rgb(0x1C2226), IRON = rgb(0x4A4E54), RUST = rgb(0x7A4630),
            IVORY = rgb(0xF2E8CF), RED = rgb(0xE8402E), RED_HOT = rgb(0xFFC9A8), GOLD = rgb(0xFFD25A), GOLD_HOT = rgb(0xFFF6D8);
    private static final BlockState CRATE = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), PLANK = Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState(),
            BEAM = Blocks.IRON_BLOCK.defaultBlockState();
    /** How far above a floor its marks lie, so they never fight it. */
    private static final double LIFT = .04;

    private FreighterArt() {}

    /** How bright a whole strip or deck may go white as it is struck: a glow that shows where, never a white-out. */
    private static float flash() { return com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing() ? .16F : .42F; }

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case ENDBORN_SEAM -> seam(c, a, t);
            case ENDBORN_GONE -> gone(c, a, t);
            case ENDBORN_RING -> slam(c, a, t);
            case ENDBORN_CARGO -> cargo(c, a, t);
            case HOLD_TURN -> turn(c, a, t);
            case STEAM_JET -> steam(c, a, t);
            case NAV_BEARING -> bearing(c, a, t);
            case NAV_DEADFALL -> deadfall(c, a, t);
            case NAV_NORTH -> north(c, a, t);
            case NAV_THREAD -> thread(c, a, t);
            case NAV_PHASE -> phase(c, a, t);
            case NAV_DEATH -> death(c, a, t);
            case COIL_HIT -> coilHit(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ flat shapes on a floor (or, from below, a ceiling)

    private static Vec3 on(Vec3 at, double x, double z) { return new Vec3(at.x + x, at.y, at.z + z); }
    private static void quad(Canvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, float[] col, float a0, float a1) {
        // Both faces: a mark on a ceiling is read from under it.
        c.tri(a, b, d, col, a0, a0, a1); c.tri(a, d, e, col, a0, a1, a1);
        c.tri(a, d, b, col, a0, a1, a0); c.tri(a, e, d, col, a0, a1, a1);
    }
    /** A flat strip from {@code a} to {@code b}, {@code half} wide each way. */
    private static void strip(Canvas c, Vec3 a, Vec3 b, double half, float[] col, float a0, float a1) {
        Vec3 d = b.subtract(a);
        double l = Math.max(1e-4, Math.sqrt(d.x * d.x + d.z * d.z));
        Vec3 s = new Vec3(-d.z / l * half, 0, d.x / l * half);
        quad(c, a.add(s), a.subtract(s), b.subtract(s), b.add(s), col, a0, a1);
    }
    /** A flat ring, from radius {@code r0} to {@code r1}. */
    private static void band(Canvas c, Vec3 at, double r0, double r1, float[] col, float a0, float a1) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            double x = TWO_PI * i / n, y = TWO_PI * (i + 1) / n;
            quad(c, on(at, Math.cos(x) * r0, Math.sin(x) * r0), on(at, Math.cos(y) * r0, Math.sin(y) * r0), on(at, Math.cos(y) * r1, Math.sin(y) * r1), on(at, Math.cos(x) * r1, Math.sin(x) * r1), col, a0, a1);
        }
    }
    /** A mark that closes: a rim that is always there, and a filling ring that reaches it as {@code k} reaches 1. */
    private static void closing(Canvas c, Vec3 at, double radius, float k, float[] col, float[] hot, float alpha) {
        if (c.solid()) return;
        if (c.soft()) { band(c, at, 0, radius * k, col, .12F * alpha, .34F * alpha); band(c, at, radius - .1, radius, col, .85F * alpha, .85F * alpha); return; }
        band(c, at, radius - .16, radius + .05, col, .15F * alpha, .55F * alpha);
        band(c, at, Math.max(0, radius * k - .22), radius * k, hot, 0, (.35F + .5F * k) * alpha);
    }
    private static Vec3 side(Canvas c, Vec3 at) {
        Vec3 to = c.camera().subtract(at);
        double l = Math.max(1e-3, Math.sqrt(to.x * to.x + to.z * to.z));
        return new Vec3(-to.z / l, 0, to.x / l);
    }

    // ------------------------------------------------------------------ the Endborn's seam

    /** An upright lens {@code high} tall, open {@code k}: black inside, its two edges bright. */
    private static void lens(Canvas c, Vec3 foot, double high, float k, float alpha, float time) {
        if (k <= 0 || alpha <= 0) return;
        int n = 14;
        Vec3 side = side(c, foot);
        Vec3[] left = new Vec3[n + 1], right = new Vec3[n + 1], middle = new Vec3[n + 1];
        float[] width = new float[n + 1], dark = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float v = i / (float) n, bulge = sin(v * PI);
            double w = .46 * k * Math.pow(bulge, .8) * (1 + .1 * sin(v * 9 + time * .7F));
            middle[i] = foot.add(0, .05 + v * high, 0);
            left[i] = middle[i].subtract(side.scale(w));
            right[i] = middle[i].add(side.scale(w));
            width[i] = (float) w; dark[i] = .96F * alpha;
        }
        if (c.soft()) c.ribbon(middle, width, VOID, dark);
        if (!c.glow()) return;
        for (Vec3[] edge : new Vec3[][]{left, right}) { c.ribbon(edge, .11F, SEAM, .55F * alpha, .55F * alpha); c.ribbon(edge, .035F, SEAM_HOT, alpha, alpha); }
        c.glow(foot.add(0, high * .5, 0), 1.1F * k, SEAM, .22F * alpha);
    }
    private static void seam(Canvas c, Active a, float t) {
        int opens = Math.max(1, a.seed());
        float k = smooth(0, opens, t), shut = 1 - smooth(opens + 2, opens + 9, t);
        if (shut <= 0) return;
        Vec3 at = a.origin();
        // First a hair-thin line that draws itself, so the eye finds the place; then it opens as they come.
        lens(c, at, 3, Math.max(.07F, k * k) * shut, Math.min(1, t / 2.5F) * shut, t);
        Vec3 floor = at.add(0, LIFT, 0);
        if (c.glow()) band(c, floor, .1, .85 * (.4 + .6 * k), SEAM, .5F * shut, 0);
        if (c.solid()) for (int i = 0; i < 7; i++) {
            // Grit off the deck, drawn into it.
            float in = (t * .09F + hash(a.start() == 0 ? 7 : (int) a.start(), i)) % 1, ang = hash(i, 3) * TWO_PI + in * 2.4F, r = (1 - in) * 1.3F;
            c.box(at.add(cos(ang) * r, .1 + in * 1.7, sin(ang) * r), .035F * shut, .035F * shut, .035F * shut, ang, in * 5, 0, IRON, 1);
        }
    }
    private static void gone(Canvas c, Active a, float t) {
        float k = 1 - smooth(0, 9, t);
        lens(c, a.origin(), Math.max(1.6, a.scale()), k, Math.min(1, k * 1.6F), t);
        if (c.glow() && t < 7) {
            // A thread from where it was to where it is, so nobody loses it.
            Vec3 from = a.origin().add(0, 1.4, 0), to = a.target().add(0, 1.4, 0);
            c.line(from.lerp(to, smooth(0, 7, t)), to, .06F, SEAM, .1F, .5F * (1 - t / 7));
        }
    }

    // ------------------------------------------------------------------ a Hauler's fists, and what it throws

    private static void slam(Canvas c, Active a, float t) {
        int lands = Math.max(1, a.seed());
        Vec3 at = a.origin().add(0, LIFT, 0);
        if (t < lands) closing(c, at, a.scale(), t / lands, AMBER, AMBER_HOT, Math.min(1, t / 3));
        else impact(c, at, a.scale(), t - lands, (int) a.start(), AMBER, IRON);
    }
    /** What a heavy thing does to a steel deck: a ring, a flash, and plate thrown up and falling. */
    private static void impact(Canvas c, Vec3 at, double radius, float t, int seed, float[] col, float[] chip) {
        if (t > 18) return;
        float out = smooth(0, 7, t), fade = 1 - t / 18;
        if (c.glow()) { band(c, at, radius * out * .72, radius * out * 1.12, col, 0, .7F * fade * fade); c.glow(at.add(0, .2, 0), (float) radius * .8F, col, .5F * Math.max(0, 1 - t / 5)); }
        if (!c.solid()) return;
        for (int i = 0; i < 14; i++) {
            float ang = hash(seed, i) * TWO_PI, sp = .1F + hash(seed, i + 40) * .16F, up = .2F + hash(seed, i + 80) * .22F, r = (float) radius * .3F + sp * t;
            double y = up * t - .025 * t * t;
            if (y < -.05) continue;
            float s = .05F + hash(seed, i + 120) * .07F;
            c.box(at.add(cos(ang) * r, y, sin(ang) * r), s, s * .4F, s * .8F, ang, t * (.3F + sp), t * .4F, i % 3 == 0 ? RUST : chip, 1);
        }
    }
    private static void cargo(Canvas c, Active a, float t) {
        int lands = Math.max(1, a.seed()), leaves = EndbornEntity.THROW_LEAVES;
        Vec3 at = a.target().add(0, LIFT, 0);
        if (t < lands) {
            closing(c, at, a.scale(), t / lands, AMBER, AMBER_HOT, Math.min(1, t / 3));
            if (t >= leaves && c.solid()) {
                float k = (t - leaves) / (lands - leaves);
                Vec3 p = a.origin().lerp(a.target().add(0, .5, 0), k).add(0, 2.6 * 4 * k * (1 - k), 0);
                c.block(CRATE, p, .5F, .5F, .5F, t * .3F, t * .42F, 0);
            }
            return;
        }
        impact(c, at, a.scale(), t - lands, (int) a.start(), AMBER, RUST);
        crateBreaks(c, a.target(), t - lands, (int) a.start(), 1);
    }
    private static void crateBreaks(Canvas c, Vec3 at, float t, int seed, int down) {
        if (!c.solid() || t > 18) return;
        for (int i = 0; i < 9; i++) {
            float ang = hash(seed, i + 7) * TWO_PI, r = t * (.06F + hash(seed, i + 21) * .13F), s = (1 - t / 18) * (.12F + hash(seed, i + 33) * .1F);
            double y = Math.max(.08, .4 + (.16 + hash(seed, i + 50) * .2) * t - .03 * t * t);
            c.block(PLANK, at.add(cos(ang) * r, y * down, sin(ang) * r), s, s * .28F, s * 1.6F, ang, y > .1 ? t * .4F : 0, 0);
        }
    }

    // ------------------------------------------------------------------ the ship

    /** The magnets' light runs along the walls' frames toward the floor-to-be, faster and faster, and strikes it as she turns. */
    private static void turn(Canvas c, Active a, float t) {
        Vec3 lo = a.origin(), hi = a.target();
        boolean up = a.seed() == 1;
        float warns = a.scale(), k = Math.min(1, t / warns);
        double high = hi.y - lo.y;
        if (t < warns + 10) {
            float after = Math.max(0, t - warns) / 10, alpha = Math.min(1, t / 4) * (1 - after);
            for (double x = lo.x + 1.5; x < hi.x; x += 4) for (int s = 0; s < 2; s++) {
                double z = s == 0 ? lo.z + .06 : hi.z - .06;
                // Three pulses, each climbing sooner than the last.
                for (int p = 0; p < 3; p++) {
                    float run = t < warns ? (t * (.02F + .05F * k) + p / 3F) % 1 : 1;
                    double y0 = high * run, y1 = Math.max(0, y0 - 1.6);
                    Vec3 head = new Vec3(x, up ? lo.y + y0 : hi.y - y0, z), tail = new Vec3(x, up ? lo.y + y1 : hi.y - y1, z);
                    if (c.glow()) { c.line(tail, head, .3F, FIELD, 0, .75F * alpha); c.line(tail, head, .09F, FIELD_HOT, 0, alpha); c.glow(head, .4F, FIELD, .35F * alpha); }
                }
            }
            // Where everyone will land, lit up as it comes: an arrowed grid on the ceiling, or on the deck.
            double y = up ? hi.y - .06 : lo.y + .06;
            float lit = smooth(.25F, 1, k) * (1 - after);
            if (!c.solid()) for (double x = lo.x + 1.5; x < hi.x; x += 4) strip(c, new Vec3(x, y, lo.z), new Vec3(x, y, hi.z), c.glow() ? .3 : .12, FIELD, .45F * lit, .45F * lit);
        }
        // Everything loose goes over with her.
        if (c.solid() && t > warns - 12 && t < warns + 40) for (int i = 0; i < 46; i++) {
            float go = t - warns + 10 * hash(i, 5), fall = Math.max(0, go);
            double y = Math.min(high - .3, .03 * fall * fall);
            float shake = go < 0 ? .03F * sin(t * 2.3F + i) : 0, s = .03F + .05F * hash(i, 9);
            Vec3 at = new Vec3(lerp(hash(i, 1), lo.x, hi.x), up ? lo.y + .1 + y + shake : hi.y - .1 - y + shake, lerp(hash(i, 2), lo.z, hi.z));
            c.box(at, s, s * .5F, s, fall * .2F + i, fall * .15F, 0, i % 3 == 0 ? RUST : IRON, 1);
        }
    }

    private static void steam(Canvas c, Active a, float t) {
        int warns = Math.max(1, a.seed());
        Vec3 from = a.origin().add(0, LIFT, 0), to = a.target().add(0, LIFT, 0);
        double half = a.scale();
        if (t < warns) {
            float k = t / warns, in = Math.min(1, t / 3);
            if (!c.solid()) {
                Vec3 s = new Vec3(half, 0, 0);
                strip(c, from.add(s), to.add(s), c.glow() ? .14 : .06, AMBER, .8F * in, .8F * in);
                strip(c, from.subtract(s), to.subtract(s), c.glow() ? .14 : .06, AMBER, .8F * in, .8F * in);
                // It fills from both pipes to the middle, and meets as it blows.
                strip(c, from, from.lerp(to, k / 2), half, AMBER, (c.soft() ? .26F : .1F) * in, (c.soft() ? .26F : .3F) * in);
                strip(c, to, to.lerp(from, k / 2), half, AMBER, (c.soft() ? .26F : .1F) * in, (c.soft() ? .26F : .3F) * in);
            }
            if (c.soft()) for (int i = 0; i < 6; i++) {
                float up = (t * .07F + i / 6F) % 1;
                Vec3 p = (i % 2 == 0 ? from : to).add((hash(i, 2) - .5) * .5, 1.2 + up * .8, (i % 2 == 0 ? .3 : -.3) * (1 + up * 2));
                c.glow(p, .18F + .3F * up, STEAM, .3F * k * (1 - up));
            }
            return;
        }
        float b = t - warns;
        if (b > 22 || !c.soft()) { if (c.glow() && b < 5) strip(c, from, to, half, AMBER_HOT, .5F * (1 - b / 5), .5F * (1 - b / 5)); return; }
        float alpha = (1 - smooth(8, 22, b)) * .55F, reach = smooth(0, 4, b);
        for (int i = 0; i < 26; i++) {
            float along = hash(i, 11) * .5F * reach, up = .4F + hash(i, 12) * 1.9F + b * .05F, r = .35F + .5F * hash(i, 13) + b * .035F;
            Vec3 p = (i % 2 == 0 ? from.lerp(to, along) : to.lerp(from, along)).add((hash(i, 14) - .5) * half * 1.7, up, 0);
            c.cloud(p, r, r * .85F, r, i % 5, i + b * .03F, alpha, Shades.smoke(c, STEAM, 0));
        }
    }

    // ------------------------------------------------------------------ the Navigator's compass

    /** A compass needle lying on the deck: a long lozenge, red one side of its ridge and ivory the other, a brass boss on it. */
    private static void needle(Canvas c, Vec3 at, double angle, double length, double wide, float[] lit, float alpha) {
        Vec3 d = new Vec3(Math.cos(angle), 0, Math.sin(angle)), s = new Vec3(-d.z, 0, d.x);
        Vec3 tip = at.add(d.scale(length)), tail = at.subtract(d.scale(length * .3)), l = at.add(s.scale(wide)), r = at.subtract(s.scale(wide));
        if (c.soft()) {
            both(c, l, tip, at, lit, alpha); both(c, at, tip, r, Canvas.mix(lit, VOID, .35F), alpha);
            both(c, l, at, tail, IVORY, alpha); both(c, at, r, tail, Canvas.mix(IVORY, VOID, .3F), alpha);
            band(c, at.add(0, .012, 0), 0, wide * .55, GOLD, alpha, alpha);
        }
        if (c.glow()) { strip(c, at, tip, wide * 1.4, lit, .3F * alpha, .05F * alpha); c.glow(tip.add(0, .1, 0), (float) wide * 2.4F, lit, .4F * alpha); }
    }
    private static void both(Canvas c, Vec3 a, Vec3 b, Vec3 d, float[] col, float alpha) { c.tri(a, b, d, col, alpha, alpha, alpha); c.tri(a, d, b, col, alpha, alpha, alpha); }

    private static void bearing(Canvas c, Active a, float t) {
        boolean over = a.seed() == 1;
        double lift = over ? -LIFT : LIFT;
        Vec3 at = a.origin().add(0, lift, 0), end = a.target().add(0, lift, 0), way = end.subtract(at);
        double true_ = Math.atan2(way.z, way.x), half = a.scale();
        if (t < BEARING_STRIKES) {
            // It swings in fast, slows, and stops dead on them with a third of its time left.
            float settle = Mth.clamp(1 - t / (BEARING_STRIKES * .6F), 0, 1), in = Math.min(1, t / 3);
            double angle = true_ + settle * settle * settle * 6;
            needle(c, at, angle, 3.4, .42, RED, in);
            if (settle > 0 || c.solid()) return;
            float k = smooth(BEARING_STRIKES * .6F, BEARING_STRIKES, t);
            Vec3 s = new Vec3(-Math.sin(true_) * half, 0, Math.cos(true_) * half);
            strip(c, at.add(s), end.add(s), c.glow() ? .16 : .06, RED, .85F, .85F);
            strip(c, at.subtract(s), end.subtract(s), c.glow() ? .16 : .06, RED, .85F, .85F);
            strip(c, at, at.lerp(end, k), half, RED, c.soft() ? .3F : .14F, c.soft() ? .3F : .35F);
            return;
        }
        float b = t - BEARING_STRIKES, fade = 1 - smooth(5, 15, b);
        if (c.glow()) strip(c, at, end, half * (1 + b * .04), RED_HOT, flash() * fade * fade, flash() * fade * fade);
        // Iron, up through the plates down the whole line, one after another and all inside three ticks.
        if (c.solid()) for (int i = 1; i < 26; i++) {
            float k = i / 26F, up = smooth(k * 3, k * 3 + 1.6F, b) * fade;
            if (up <= 0) continue;
            double off = (hash(i, 4) - .5) * half;
            Vec3 base = at.lerp(end, k).add(-Math.sin(true_) * off, 0, Math.cos(true_) * off);
            float high = (1.1F + hash(i, 6) * .9F) * up;
            Vec3 tip = base.add(way.normalize().scale(high * .7)).add(0, over ? -high : high, 0);
            c.shard(base, tip, .13F, 4, i, i % 4 == 0 ? RUST : IRON, 1);
        }
    }

    private static void deadfall(Canvas c, Active a, float t) {
        boolean over = a.target().y < a.origin().y;
        Vec3 at = a.origin().add(0, over ? -LIFT : LIFT, 0);
        int drops = 11;
        if (t < DEADFALL_LANDS) {
            closing(c, at, a.scale(), t / DEADFALL_LANDS, RED, RED_HOT, Math.min(1, t / 3));
            if (!c.solid()) return;
            // It shakes loose overhead first, then comes down on the last ticks.
            float k = Math.max(0, (t - (DEADFALL_LANDS - drops)) / drops);
            Vec3 p = a.target().lerp(a.origin(), k * k).add(k > 0 ? 0 : .05 * sin(t * 2.7F), over ? .5 : -.5 + k * k * 1.1, 0);
            int kind = Math.floorMod(a.seed(), 3);
            if (kind == 0) c.block(BEAM, p, .3F, 1.3F, .3F, a.seed(), .3F, 0);
            else c.block(CRATE, p, .75F, .75F, .75F, a.seed() + t * .02F, k * 1.4F, k * .8F);
            for (int i = 0; i < 4; i++) c.box(a.target().add(hash(i, a.seed()) - .5, over ? .1 : -.1 - ((t * .05 + i * .25) % 1) * 1.5, hash(i, a.seed() + 9) - .5), .03F, .03F, .03F, i, t, 0, RUST, 1);
            return;
        }
        impact(c, at, a.scale(), t - DEADFALL_LANDS, a.seed(), RED, IRON);
        crateBreaks(c, a.origin(), t - DEADFALL_LANDS, a.seed(), over ? -1 : 1);
    }

    /** How far the after hold's deck runs from the rose's middle along {@code angle}. */
    private static double edge(double angle) {
        double x = Math.abs(Math.cos(angle)), z = Math.abs(Math.sin(angle));
        return Math.min(x < 1e-4 ? 99 : 13.4 / x, z < 1e-4 ? 99 : 9.4 / z);
    }
    /** One point of the rose, from its middle to the walls. */
    private static void wedge(Canvas c, Vec3 at, int point, double from, float[] col, float inner, float outer) {
        double half = Math.PI / POINTS;
        int n = 6;
        for (int i = 0; i < n; i++) {
            double x = angle(point) - half + 2 * half * i / n, y = angle(point) - half + 2 * half * (i + 1) / n, rx = edge(x), ry = edge(y);
            quad(c, on(at, Math.cos(x) * from, Math.sin(x) * from), on(at, Math.cos(y) * from, Math.sin(y) * from),
                    on(at, Math.cos(y) * ry, Math.sin(y) * ry), on(at, Math.cos(x) * rx, Math.sin(x) * rx), col, inner, outer);
        }
    }
    private static void north(Canvas c, Active a, float t) {
        int safe = Math.floorMod(a.seed(), POINTS);
        Vec3 at = a.origin().add(0, LIFT, 0);
        float in = smooth(0, 8, t), told = smooth(NORTH_SETTLES - 2, NORTH_SETTLES + 5, t), k = smooth(NORTH_SETTLES, NORTH_STRIKES, t);
        if (t < NORTH_STRIKES) {
            if (!c.solid()) for (int i = 0; i < POINTS; i++) {
                boolean north = i == safe;
                // The star first, all of it ivory; when the needle stops, north goes gold and the rest go red and fill.
                float[] col = told <= 0 ? IVORY : Canvas.mix(IVORY, north ? GOLD : RED, told);
                double r = (i % 2 == 0 ? 8.6 : 6.2) * in, x = angle(i), w = i % 2 == 0 ? 1.25 : .95;
                Vec3 tip = on(at, Math.cos(x) * r, Math.sin(x) * r).add(0, .015, 0), mid = at.add(0, .015, 0);
                Vec3 l = on(mid, Math.cos(x + Math.PI / POINTS) * w * 1.7, Math.sin(x + Math.PI / POINTS) * w * 1.7), q = on(mid, Math.cos(x - Math.PI / POINTS) * w * 1.7, Math.sin(x - Math.PI / POINTS) * w * 1.7);
                if (c.soft()) { both(c, mid, l, tip, col, .75F * in); both(c, mid, tip, q, Canvas.mix(col, VOID, .45F), .75F * in); }
                double e0 = x - Math.PI / POINTS;
                strip(c, on(at, Math.cos(e0) * 1.6, Math.sin(e0) * 1.6), on(at, Math.cos(e0) * edge(e0) * in, Math.sin(e0) * edge(e0) * in), c.glow() ? .1 : .045, IVORY, .5F * in, .35F * in);
                if (told <= 0) continue;
                float beat = north ? .8F + .2F * sin(t * .35F) : 1;
                wedge(c, at, i, 0, col, (north ? .1F : .06F + .22F * k) * told * beat, (north ? (c.glow() ? .42F : .5F) : (c.glow() ? .12F : .12F) + .3F * k) * told * beat);
            }
            // North stands up off the floor too: a gold curtain at the wall, seen over heads and through the marks.
            if (c.glow() && told > 0) {
                double half = Math.PI / POINTS;
                for (int i = 0; i < 6; i++) {
                    double x = angle(safe) - half + 2 * half * i / 6, y = angle(safe) - half + 2 * half * (i + 1) / 6;
                    Vec3 p = on(at, Math.cos(x) * edge(x), Math.sin(x) * edge(x)), q = on(at, Math.cos(y) * edge(y), Math.sin(y) * edge(y)), up = new Vec3(0, 3.4 * told, 0);
                    quad(c, p, q, q.add(up), p.add(up), GOLD, .5F * told, 0);
                }
            }
            if (!c.solid()) { band(c, at.add(0, .01, 0), 8.9 * in, 9.05 * in, told > 0 ? GOLD : IVORY, .7F * in, .7F * in); }
            needle(c, at.add(0, .05, 0), angle(safe) + needleLeft(t), 5.4 * in, .5, told > 0 ? GOLD : RED, in);
            return;
        }
        float b = t - NORTH_STRIKES, fade = 1 - smooth(8, 24, b);
        for (int i = 0; i < POINTS; i++) {
            if (i == safe) { if (c.glow()) wedge(c, at, i, 0, GOLD, .15F * fade, .5F * fade); continue; }
            if (c.glow()) wedge(c, at, i, 0, RED_HOT, flash() * fade * fade, flash() * .7F * fade * fade);
            if (c.solid()) for (int s = 0; s < 13; s++) {
                int id = i * 31 + s;
                double x = angle(i) + (hash(id, 2) - .5) * Math.PI * 2 / POINTS * .92, r = 1.4 + hash(id, 3) * (edge(x) - 1.9);
                float up = smooth((float) r * .16F, (float) r * .16F + 1.8F, b) * fade, high = (1.4F + hash(id, 5) * 1.7F) * up;
                if (up <= 0) continue;
                Vec3 base = on(at, Math.cos(x) * r, Math.sin(x) * r);
                c.shard(base, base.add((hash(id, 7) - .5) * high * .5, high, (hash(id, 8) - .5) * high * .5), .16F, 4, id, id % 4 == 0 ? RUST : IRON, 1);
            }
        }
    }

    private static Vec3 heart(Canvas c, Active a) {
        Entity e = c.level.getEntity(a.entity());
        return e == null ? a.target() : e.getPosition(c.partial()).add(0, e.getBbHeight() * .62, 0);
    }
    /** A coil taking a blow for her, or the thread between them snapping back on her. */
    private static void thread(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Vec3 from = a.origin(), to = heart(c, a);
        boolean snaps = a.seed() == 1;
        float life = snaps ? 14 : 8, k = t / life;
        if (k >= 1) return;
        int beat = (int) (t / 2);
        if (snaps) { c.bolt(from.lerp(to, k), to, beat * 7 + 3, .7F, .1F, FIELD, 1 - k); c.glow(to, 1.8F * (1 - k), FIELD, .7F * (1 - k)); c.ring(to, side(c, to).cross(new Vec3(0, 1, 0)), 2.6F * smooth(0, 1, k), .12F, 0, TWO_PI, FIELD_HOT, 1 - k); }
        else { c.bolt(from, to, beat * 7 + a.entity(), .35F, .05F, FIELD, .8F * (1 - k)); c.ring(to, side(c, to).cross(new Vec3(0, 1, 0)), .75F + .5F * k, .08F, 0, TWO_PI, FIELD, .8F * (1 - k)); }
    }
    private static void phase(Canvas c, Active a, float t) {
        Vec3 at = a.origin().add(0, LIFT, 0);
        float k = t / 40, out = smooth(0, 16, t);
        if (c.glow()) {
            band(c, at, 11 * out * .8, 11 * out, SEAM, 0, .8F * (1 - out));
            band(c, at, 7 * out * .8, 7 * out, GOLD, 0, .6F * (1 - out));
            for (int i = 0; i < 6; i++) { double x = i * Math.PI / 3 + t * .06; c.bolt(at.add(0, 1.6, 0), at.add(Math.cos(x) * 5 * out, 3 + Math.sin(i * 2.1) * 2, Math.sin(x) * 5 * out), (int) (t / 2) * 11 + i, .6F, .07F, SEAM, Math.max(0, 1 - k * 1.6F)); }
        }
        if (c.solid()) for (int i = 0; i < 30; i++) {
            float ang = hash(i, 1) * TWO_PI, r = 1 + 5 * hash(i, 2) * out, s = .05F + .07F * hash(i, 3);
            c.box(at.add(cos(ang + t * .05F) * r, .2 + hash(i, 4) * 3.4 * smooth(0, 20, t) * (1 - smooth(26, 40, t)), sin(ang + t * .05F) * r), s, s, s, ang + t * .2F, t * .1F, 0, i % 3 == 0 ? RUST : IRON, 1);
        }
    }
    /** The iron goes out of her: filings lift off, circle, and are drawn down into the compass in her hands. */
    private static void death(Canvas c, Active a, float t) {
        Vec3 hands = a.origin().add(0, 1.1, 0);
        float draw = smooth(16, 78, t), flash = t < 80 ? 0 : 1 - smooth(80, 98, t);
        if (c.solid() && t < 80) for (int i = 0; i < 70; i++) {
            float ang = hash(i, 1) * TWO_PI + t * (.04F + .16F * draw), r = (.5F + 2.6F * hash(i, 2)) * (1 - draw) * smooth(0, 14, t) + .1F, s = .03F + .05F * hash(i, 3);
            c.box(hands.add(cos(ang) * r, (hash(i, 4) * 2.6 - .8) * (1 - draw), sin(ang) * r), s, s * .5F, s, ang, t * .1F + i, 0, i % 4 == 0 ? RUST : IRON, 1);
        }
        if (!c.glow()) return;
        c.glow(hands, .5F + 1.6F * draw, GOLD, .7F * draw * (t < 80 ? 1 : flash));
        c.ring(hands, new Vec3(0, 1, 0), 2.6F * (1 - draw) + .3F, .06F, 0, TWO_PI, GOLD, .8F * Math.min(draw * 2, 1) * (t < 80 ? 1 : 0));
        if (flash > 0) { c.glow(hands, 5 * (1 - flash) + 1.5F, GOLD_HOT, flash); band(c, a.origin().add(0, LIFT, 0), 12 * (1 - flash) * .85, 12 * (1 - flash), GOLD, 0, flash); }
    }

    // ------------------------------------------------------------------ the coils

    static boolean live() { return !CoilEntity.client().isEmpty(); }
    static void drawLive(Canvas c) { for (CoilEntity e : CoilEntity.client()) if (e.distanceToSqr(c.camera()) < 96 * 96) coil(c, e); }

    /** A dark iron core in six copper windings; lit, the field stands in it and a thread of it runs to her. */
    private static void coil(Canvas c, CoilEntity e) {
        float time = e.tickCount + c.partial(), lit = e.lit() ? 1 : 0, left = e.getHealth() / e.getMaxHealth();
        Vec3 at = e.getPosition(c.partial());
        float shiver = e.lit() ? .012F * sin(time * 3.1F) : 0;
        if (c.solid()) {
            c.box(at.add(0, .1, 0), .55F, .1F, .55F, 0, 0, 0, IRON, 1);
            c.box(at.add(0, 1.05, 0), .15F, .95F, .15F, time * .02F * lit, 0, 0, CORE_DARK, 1);
            c.box(at.add(0, 2.02, 0), .3F, .06F, .3F, .78F, 0, 0, IRON, 1);
            for (int ring = 0; ring < 6; ring++) {
                double y = .4 + ring * .27 + (e.lit() ? .03 * Math.sin(time * .2 + ring) : 0);
                float r = ring % 5 == 0 ? .32F : .42F, sag = e.lit() ? 0 : .35F * (hash(e.getId(), ring) - .5F);
                for (int i = 0; i < 8; i++) {
                    float ang = i * TWO_PI / 8 + ring * .2F;
                    c.box(at.add(cos(ang) * r + shiver, y - (e.lit() ? 0 : ring * .05) + sag * cos(ang), sin(ang) * r), .055F, .06F, .19F, -ang, 0, sag, e.lit() ? COPPER : COPPER_DARK, 1);
                }
            }
            return;
        }
        if (!e.lit() || !c.glow()) return;
        Vec3 mid = at.add(0, 1.1, 0);
        c.line(at.add(0, .2, 0), at.add(0, 2, 0), .34F, FIELD, .55F, .55F);
        c.line(at.add(0, .2, 0), at.add(0, 2, 0), .1F, FIELD_HOT, 1, 1);
        c.glow(mid, 1.3F, FIELD, .3F + .06F * sin(time * .3F));
        // The more it has taken, the more it spits.
        int spits = 1 + Math.round(3 * (1 - left));
        for (int i = 0; i < spits; i++) {
            int beat = (int) (time / 3) * 13 + i * 5 + e.getId();
            float ang = hash(beat, 1) * TWO_PI;
            c.bolt(mid.add(0, hash(beat, 2) - .5, 0), at.add(cos(ang) * .9, .1 + hash(beat, 3) * 1.9, sin(ang) * .9), beat, .2F, .03F, FIELD, .8F);
        }
        NavigatorEntity her = null;
        for (EndbornEntity n : e.level().getEntitiesOfClass(EndbornEntity.class, e.getBoundingBox().inflate(32))) if (n instanceof NavigatorEntity v) her = v;
        if (her == null || her.act() == EndbornEntity.Act.DYING) return;
        Vec3 to = her.getPosition(c.partial()).add(0, her.getBbHeight() * .62, 0), from = at.add(0, 2.05, 0);
        Vec3[] line = new Vec3[13];
        for (int i = 0; i < line.length; i++) { float k = i / 12F; line[i] = from.lerp(to, k).add(0, 1.1 * sin(k * PI) + .05 * sin(time * .5F + i), 0); }
        c.ribbon(line, .035F, FIELD, .5F, .3F);
        float run = (time * .035F + e.getId() * .3F) % 1;
        int seg = Math.min(11, (int) (run * 12));
        c.glow(line[seg].lerp(line[seg + 1], run * 12 - seg), .16F, FIELD_HOT, .8F);
    }
    private static void coilHit(Canvas c, Active a, float t) {
        float k = t / 16, size = a.scale();
        boolean burst = a.seed() == 1;
        if (c.glow()) {
            c.glow(a.origin(), size * 1.6F * (1 + k), FIELD_HOT, Math.max(0, 1 - k * 2.4F));
            for (int i = 0; i < (burst ? 9 : 3); i++) { float ang = hash(i, (int) a.start()) * TWO_PI, up = hash(i, 9) * 2 - .6F; c.bolt(a.origin(), a.origin().add(cos(ang) * size * 1.5 * (.4 + k), up * size, sin(ang) * size * 1.5 * (.4 + k)), i + (int) (t / 2) * 9, .3F, .05F, FIELD, Math.max(0, 1 - k * 1.5F)); }
        }
        if (burst && c.solid()) for (int i = 0; i < 16; i++) {
            float ang = hash(i, 21) * TWO_PI, r = t * (.08F + .14F * hash(i, 22)), s = .05F + .06F * hash(i, 23);
            double y = (.12 + .2 * hash(i, 24)) * t - .025 * t * t;
            c.box(a.origin().add(cos(ang) * r, Math.max(-1, y), sin(ang) * r), s, s * .5F, s * 1.8F, ang + t * .2F, t * .3F, 0, i % 3 == 0 ? IRON : COPPER, 1 );
        }
    }
}
