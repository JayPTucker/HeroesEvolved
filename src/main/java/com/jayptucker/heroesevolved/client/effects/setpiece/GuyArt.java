package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.entity.client.GuyRenderer;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyLook;
import com.jayptucker.heroesevolved.guynorman.GuyPose;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Bone;
import com.jayptucker.heroesevolved.guynorman.GuyThing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Guynorman's fight (docs/guynorman.md): what he breaks, he breaks twice. Everything here is one of three things: <b>panes</b> of stopped time, uneven
 * and cracked, that hang where he struck; <b>the ground itself</b>, in its own blocks, tipped, thrown and lifted; and the light of whichever
 * blade is lit, which comes out of his arm and nowhere else. Ported from tools/effect-sketches/guynorman.js, number for number. What of it is a piece
 * of him (a fist, a blade) is {@code GuyRenderer}'s; where it all is, {@link GuyLook}'s; when, the server's ({@link GuyThing}).
 */
final class GuyArt {
    private static final float TAU = Mth.TWO_PI;
    private static final float[] V = rgb(0xB072FF), PALE = rgb(0xE9D6FF), DEEP = rgb(0x3A1A66), BLACK = {0, 0, 0}, WHITE = {1, 1, 1}, GOLD = rgb(0xFFCF6A),
            AMBER = rgb(0xFFB347), BLUE = rgb(0x7FD4FF), COLD = rgb(0xD8FBFF), RED = rgb(0xFF5A6E), WARN = rgb(0xFF7A5A), NIGHT = rgb(0x1A2F8A),
            ICE = {.62F, .84F, .95F}, FLESH = {.66F, .4F, .42F}, STEEL = rgb(0x9AA2AE);

    private GuyArt() {}

    // ------------------------------------------------------------------
    // Who is here
    // ------------------------------------------------------------------

    private static ClientLevel foundIn;
    private static long foundAt = -1000;
    private static List<GuyEntity> found = List.of();
    /** Where each piece of the yard's shadow is drawn: the server moves it every other tick, and it slides. */
    private static final Map<Integer, Vec3> OVER = new HashMap<>();
    private static double lastFrame;

    /** Whether he is anywhere near. */
    static boolean live() {
        ClientLevel level = Minecraft.getInstance().level;
        long tick = level == null ? 0 : level.getGameTime();
        if (level != foundIn || tick != foundAt) {
            foundIn = level; foundAt = tick; found = List.of();
            if (level != null) for (Entity e : level.entitiesForRendering()) if (e instanceof GuyEntity g) { if (found.isEmpty()) found = new ArrayList<>(); found.add(g); }
            if (found.isEmpty()) OVER.clear();
        }
        return !found.isEmpty();
    }

    static void drawLive(Canvas c) {
        if (!live()) return;
        for (GuyEntity g : found) {
            if (GuyRenderer.unseen(g)) continue;
            Vec3 at = g.getPosition(c.partial());
            Body b = new Body(g, at, g.facing(c.partial()), GuyRig.bones(GuyRenderer.pose(g, c.partial(), at)), GuyRenderer.pose(g, c.partial(), at), g.drawn(c.partial()));
            him(c, b);
            for (GuyThing t : g.things()) thing(c, b, t, c.now());
        }
        lastFrame = c.now();
    }

    /** Him in this frame. */
    private record Body(GuyEntity him, Vec3 pos, float yaw, Map<Bone, GuyRig.Placed> bones, GuyPose pose, double t) {
        Vec3 at(Bone bone, double x, double y, double z) { return GuyRig.world(pos, yaw, bones, bone, x, y, z); }
        Vec3 at(Bone bone) { return at(bone, 0, 0, 0); }
    }

    // ------------------------------------------------------------------
    // What things are drawn with
    // ------------------------------------------------------------------

    private static float dice(int seed, int i) { return hash(seed, i); }
    private static float out(float k) { return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float part(double x) { return (float) Mth.clamp(x, 0, 1); }

    /** What the ground at {@code at} is made of. */
    private static BlockState ground(Canvas c, Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, at.y - .3, at.z);
        BlockState s = c.level.getBlockState(p);
        if (s.isAir() || s.getCollisionShape(c.level, p).isEmpty()) s = c.level.getBlockState(p.below());
        return s.isAir() || s.hasBlockEntity() ? Blocks.STONE.defaultBlockState() : s;
    }
    /** The dark under something that is off the ground. */
    private static void shade(Canvas c, Vec3 at, double floor, double r, double a) { if (c.soft()) c.disc(new Vec3(at.x, floor + .03, at.z), UP, (float) r, BLACK, (float) a, 0); }
    /** Where a blow is about to land: it fills to the edge exactly as it does. */
    private static void warn(Canvas c, Vec3 at, double r, double k, float[] col, double gone) {
        if (k <= 0 || gone >= 1) return;
        float a = (float) ((1 - gone) * Math.min(1, k * 4));
        Vec3 p = at.add(0, .05, 0);
        if (c.soft()) {
            c.disc(p, UP, (float) r, mix(col, BLACK, .45F), .3F * a, .42F * a);
            c.disc(p.add(0, .01, 0), UP, (float) (r * k), col, .5F * a, .62F * a);
        }
        if (c.glow()) c.ring(p, (float) r, .09F, col, .75F * a);
    }
    /** A pane of stopped time: an uneven sheet, cracked into wedges that don't quite meet. {@code open}: how far apart they have come. */
    private static void pane(Canvas c, Vec3 at, Vec3 n, double r, int seed, double alpha, double open) {
        if (alpha <= .01 || c.solid()) return;
        Vec3 axis = n.normalize(), u = (Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(), v = axis.cross(u);
        int sides = 7;
        Vec3 mid = on(at, u, v, dice(seed, 40) * TAU, r * .22);
        for (int i = 0; i < sides; i++) {
            int j = (i + 1) % sides;
            double a0 = (i + .7 * (dice(seed, i) - .5)) * TAU / sides, a1 = (j + .7 * (dice(seed, j) - .5)) * TAU / sides, am = (a0 + a1 + (a1 < a0 ? TAU : 0)) / 2;
            double apart = open * r * (.6 + dice(seed, i + 60));
            Vec3 off = u.scale(Math.cos(am) * apart).add(v.scale(Math.sin(am) * apart)).add(axis.scale((dice(seed, i + 80) - .5) * open * r * 1.2));
            Vec3 a = on(at, u, v, a0, r * (.62 + .55 * dice(seed, i + 20))).add(off), b = on(at, u, v, a1, r * (.62 + .55 * dice(seed, j + 20))).add(off), m = mid.add(off);
            float k = .55F + .45F * dice(seed, i + 100), s = (float) alpha;
            if (c.soft()) c.tri(m, a, b, mix(DEEP, V, .35F + .4F * k), s * .62F, s * .8F, s * .8F);
            else c.tri(m, a, b, V, s * .1F * k, s * .34F * k, s * .34F * k);
        }
    }
    private static Vec3 on(Vec3 at, Vec3 u, Vec3 v, double a, double r) { return at.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r)); }
    /** Ground that has been struck: slabs of it, in its own blocks, tipped up round the place. */
    static void crater(Canvas c, Vec3 at, double r, double k, int seed) {
        if (!c.solid() || k <= 0) return;
        BlockState of = ground(c, at);
        int n = (int) Math.round(9 + r * 3);
        for (int i = 0; i < n; i++) {
            float a = (i + .4F * dice(seed, i)) * TAU / n, s = .26F + .34F * dice(seed, i + 30 + 30), up = (float) k * (.3F + .5F * dice(seed, i + 90));
            double d = r * (.62 + .4 * dice(seed, i + 30));
            c.block(of, at.add(Math.cos(a) * d, -.1 + up * s, Math.sin(a) * d), s * 1.25F, .16F, s, a, 0, .75F * up);
        }
        for (int i = 0; i < n; i++) {
            double a = dice(seed, i + 200) * TAU, d = r * .6 * Math.sqrt(dice(seed, i + 230));
            float s = .2F + .3F * dice(seed, i + 260);
            c.block(Blocks.COARSE_DIRT.defaultBlockState(), at.add(Math.cos(a) * d, -.02 - .02 * i / n, Math.sin(a) * d), s, .05F, s * .8F, (float) a, 0, 0);
        }
    }
    /** Ground thrown up by a blow, {@code age} ticks ago. */
    static void burst(Canvas c, Vec3 at, double age, int n, int seed, double speed, double size) { burst(c, at, age, n, seed, speed, size, null); }
    static void burst(Canvas c, Vec3 at, double age, int n, int seed, double speed, double size, float[] col) {
        if (!c.solid() || age < 0 || age > 34) return;
        BlockState of = col == null ? ground(c, at) : null;
        for (int i = 0; i < n; i++) {
            double a = dice(seed, i) * TAU, v = speed * (.45 + .8 * dice(seed, i + 40)), up = speed * (.7 + 1.1 * dice(seed, i + 80)), y = up * age - .024 * age * age;
            if (y < -.4) continue;
            float s = (float) (size * (.35 + .9 * dice(seed, i + 120)) * (age > 26 ? (34 - age) / 8 : 1));
            Vec3 p = at.add(Math.cos(a) * (.6 + v * age), Math.max(s, y), Math.sin(a) * (.6 + v * age));
            if (of != null) c.block(of, p, s, s * .8F, s, (float) (age * .3 + i), (float) (age * .21 * (i % 2 == 0 ? -1 : 1)), 0);
            else c.box(p, s, s * .8F, s, (float) (age * .3 + i), (float) (age * .21 * (i % 2 == 0 ? -1 : 1)), 0, shade(col, .7F + .5F * dice(seed, i + 160)), 1);
        }
    }
    private static float[] shade(float[] c, float k) { return new float[] {Math.min(1, c[0] * k), Math.min(1, c[1] * k), Math.min(1, c[2] * k)}; }
    /** The dust off it, low and wide. */
    static void dust(Canvas c, Vec3 at, double age, double r, double a) {
        if (!c.soft() || age < 0 || age > 26) return;
        double k = 1 - age / 26, far = r * (.7 + .8 * out((float) (age / 26)));
        Vec3 to = c.camera().subtract(at);
        for (int i = 0; i < 12; i++) {
            double q = i * TAU / 12 + dice(5, i);
            c.disc(at.add(Math.cos(q) * far, .25 + .03 * age, Math.sin(q) * far), to, (float) (.7 + .05 * age), new float[] {.62F, .58F, .54F}, (float) (a * k * .6), 0);
        }
    }
    private static void flash(Canvas c, Vec3 at, double age, float[] col, double size) {
        if (!c.glow() || age < 0 || age > 12) return;
        c.glow(at, (float) (size * (1.6 + age * .16)), col, (float) (.75 * Math.max(0, 1 - age / 9)));
        c.ring(at.add(0, .06, 0), (float) (size * (.5 + age * .42)), (float) (.16 * size), col, (float) (.8 * (1 - age / 12)));
    }
    /** Electricity between two places: three strands of it, new every other tick. */
    private static void arc(Canvas c, Vec3 a, Vec3 b, double jitter, double k, int seed) {
        if (k <= .02 || c.solid()) return;
        int roll = (int) (c.tick() / 2 % 4096) * 17 + seed;
        for (int i = 0; i < 3; i++) {
            if (c.soft()) c.bolt(a, b, roll + i, (float) jitter, .1F, NIGHT, (float) (.5 * k));
            else { c.bolt(a, b, roll + i, (float) jitter, .09F, BLUE, (float) (.8 * k)); c.bolt(a, b, roll + i, (float) jitter, .03F, WHITE, (float) (.9 * k)); }
        }
    }

    // ------------------------------------------------------------------
    // Him
    // ------------------------------------------------------------------

    private static void him(Canvas c, Body b) {
        double floor = b.pos.y, t = b.t;
        Vec3 hand = b.at(Bone.HAND);
        shade(c, b.pos, floor, 2, .42);
        shade(c, hand, floor, 1.5 * b.pose.size(), .42 * Math.clamp(1.3 - (hand.y - floor) / 7, .25, 1));
        for (GuyBlade blade : GuyBlade.values()) if (!blade.in(b.him.gone())) blaze(c, b, blade, b.pose.lit(blade));
        GuyAct act = b.him.act();
        double split = b.pose.split() / 3.6;
        Vec3 core = b.at(Bone.CORE, -.5, -16, 8);
        if (c.glow() && split > .05) {
            c.glow(core, 1.9F, V, (float) (.6 * split));
            c.glow(core, .9F, PALE, (float) (.55 * split));
        }
        switch (act) {
            case SPLIT -> { burst(c, b.at(Bone.FORE, 0, -14, 12), t - 6, 10, 33, .14, .09, V); flash(c, core, t - 6, V, 1); }
            case GROW -> {
                // What draws itself shut across it.
                knits(c, b, part(t / 28) * (1 - smooth(38, 48, (float) t)));
                flash(c, new Vec3(hand.x, floor + .1, hand.z), t - 34, RED, 1.7);
            }
            case WEDGED -> wedged(c, b, t);
            case BROKEN -> broken(c, b, t);
            case SHOCKED -> {
                double k = .85 * (1 - smooth(20, 34, (float) t));
                for (int i = 0; i < 6; i++) arc(c, b.at(Bone.FORE, 10 * Math.cos(i * 1.7), -5 * i, 10 * Math.sin(i * 1.3)), b.at(i % 2 == 1 ? Bone.UPPER : Bone.HAND, 6 * Math.sin(t + i), -8, 9), .5, k, 300 + i * 13);
                if (c.glow()) c.glow(b.at(Bone.HAND, 0, 0, 8), 2.2F, BLUE, (float) (.6 * k));
            }
            case FROZEN -> {
                if (c.solid()) for (int i = 0; i < 9; i++) {
                    double a = i * TAU / 9, k = 1 - smooth(58, 68, (float) t);
                    c.shard(new Vec3(hand.x + Math.cos(a) * 1.1, floor, hand.z + Math.sin(a) * 1.1), new Vec3(hand.x + Math.cos(a) * .7, floor + (.9 + .8 * dice(3, i)) * k, hand.z + Math.sin(a) * .7), (float) (.3 * k + .01), 5, i, ICE, 1);
                }
                flash(c, hand, t, COLD, 1.4);
            }
            case HAUL -> {
                Vec3 aim = b.him.aim();
                if (aim != null) { crater(c, aim, 1.7, smooth(24, 27, (float) t) * (1 - smooth(70, 80, (float) t)), 9); burst(c, aim, t - 24, 12, 8, .18, .16); dust(c, aim, t - 24, 1.6, .4); }
            }
            case SHOVE -> dust(c, b.pos.add(GuyGeometry.ahead(Vec3.ZERO, b.yaw, 1.6, .5)), t - GuyGeometry.SHOVE_LANDS, 1.8, .4);
            default -> {}
        }
        if (act == GuyAct.STAND && b.him.part() < 3 && c.solid()) groove(c, b);
    }
    /** A lit blade: its light, and the light it throws. */
    private static void blaze(Canvas c, Body b, GuyBlade blade, double k) {
        if (k <= .01 || !c.glow()) return;
        Vec3[] e = GuyRig.edge(b.pos, b.yaw, b.bones, blade);
        float[] col = {blade.red(), blade.green(), blade.blue()};
        Vec3 m = e[0].lerp(e[1], .55);
        float f = .85F + .15F * Mth.sin(c.time() * 1.1F), s = (float) k;
        c.glow(m, 1.5F, col, .5F * s * f);
        c.glow(e[1], .8F, col, .7F * s * f);
        c.ribbon(new Vec3[] {e[0], m, e[1]}, new float[] {.24F, .34F, .12F}, col, new float[] {.2F * s, .6F * s * f, .5F * s});
    }
    /** The groove his knuckles leave. */
    private static void groove(Canvas c, Body b) {
        if (b.him.pace(c.partial()) < .3) return;
        Vec3 hand = b.at(Bone.HAND);
        BlockState of = Blocks.COARSE_DIRT.defaultBlockState();
        for (int i = 0; i < 9; i++) { Vec3 p = hand.add(GuyGeometry.ahead(Vec3.ZERO, b.yaw, -.6 - i * .38, .1 * Math.sin(i))); c.block(of, new Vec3(p.x, b.pos.y + .005, p.z), .22F, .02F, .3F - .02F * i, b.yaw * Mth.DEG_TO_RAD, 0, 0); }
    }
    /** Flesh drawing itself across the split. */
    private static void knits(Canvas c, Body b, double reach) {
        if (!c.solid() || reach <= .02) return;
        for (int i = 0; i < 8; i++) {
            double y = -4 - i * 3.7;
            boolean left = i % 2 == 1;
            Vec3 from = b.at(left ? Bone.JAW_L : Bone.JAW_R, left ? -3 : 3, y, 11), to = b.at(left ? Bone.JAW_R : Bone.JAW_L, left ? 3 : -3, y - 1.5, 11);
            bar(c, from, from.lerp(to, reach), .075F, shade(FLESH, 1 + .2F * dice(6, i)));
        }
    }
    private static void bar(Canvas c, Vec3 a, Vec3 b, float thick, float[] col) {
        Vec3 d = b.subtract(a);
        c.box(a.lerp(b, .5), (float) d.length() / 2 + .03F, thick, thick, (float) Math.atan2(d.z, d.x), 0, (float) Math.atan2(d.y, Math.hypot(d.x, d.z)), col, 1);
    }
    /** Something is in it, and it can't close. */
    private static void wedged(Canvas c, Body b, double t) {
        Vec3 from = b.at(Bone.JAW_R, 1, -17, 9), to = b.at(Bone.JAW_L, -1, -14, 9), m = from.lerp(to, .5), way = to.subtract(from).normalize().scale(.2);
        if (c.solid()) bar(c, from.subtract(way), to.add(way), .11F, STEEL);
        if (c.glow()) c.glow(m, .8F, GOLD, .35F + .2F * Mth.sin((float) t * .55F));
        knits(c, b, .45 * part(t / 28) * (.8 + .2 * Math.sin(t * .5)));
    }
    /** What the broken blade was for goes off in his own arm. */
    private static void broken(Canvas c, Body b, double t) {
        GuyBlade blade = b.him.broke();
        float[] col = {blade.red(), blade.green(), blade.blue()};
        Vec3 root = b.at(Bone.of(blade));
        flash(c, root, t, col, 1.7);
        flash(c, b.at(Bone.of(blade), 0, blade.length * .5, 0), t - 1, WHITE, .7);
        // The blade itself, in three pieces.
        if (c.solid() && t < 60) for (int i = 0; i < 3; i++) {
            Vec3 p = b.pos.add(GuyGeometry.ahead(Vec3.ZERO, b.yaw, .8 + (.05 + .06 * dice(4, i)) * Math.min(t, 24), 1.6 + (dice(6, i) - .3) * .2 * Math.min(t, 24)));
            double y = Math.max(.06, 2.6 + i * .5 + (.2 + .08 * dice(5, i)) * t - .018 * t * t);
            boolean down = y <= .07;
            c.box(new Vec3(p.x, b.pos.y + y, p.z), .16F, .42F, .03F, i * 2F, down ? Mth.HALF_PI : (float) (t * .4 + i), 0, mix(STEEL, col, part(.6 * (1 - t / 16))), 1);
        }
        float fx = part((t - 2) / 6) * (1 - smooth(68, 82, (float) t));
        if (fx <= 0) return;
        switch (blade) {
            case COLD -> { if (c.solid()) for (int i = 0; i < 26; i++) {
                double a = i * 2.4, y = -4 - 34 * dice(7, i), far = 20 + 13 * dice(8, i);
                Vec3 from = b.at(Bone.FORE, Math.cos(a) * 9, y, Math.sin(a) * 9), to = b.at(Bone.FORE, Math.cos(a) * far, y - 3, Math.sin(a) * far);
                c.shard(from, from.lerp(to, fx), .3F * fx + .01F, 5, i, shade(ICE, 1.15F + .35F * dice(9, i)), 1);
            } }
            case VOLT -> { for (int i = 0; i < 7; i++) { double a = i * 1.7 + Math.floor(t / 3); arc(c, b.at(Bone.FORE, 15 * Math.cos(a), -3 - i * 5, 15 * Math.sin(a)), b.at(Bone.FORE, 16 * Math.cos(a + 1.3), -8 - i * 4, 17 * Math.sin(a + 1.3)), .6, fx, 400 + i * 9); }; }
            case TIME -> {
                Vec3 axis = b.at(Bone.FORE, 0, -18, 0);
                for (int i = 0; i < 9; i++) { double a = i * 2.1; Vec3 p = b.at(Bone.FORE, Math.cos(a) * 17, -2 - 4 * i, Math.sin(a) * 17); pane(c, p, p.subtract(b.at(Bone.FORE, 0, -2 - 4 * i, 0)), .62, 500 + i, .85 * fx, .05); }
                if (c.glow()) c.glow(axis, 2.6F, V, .4F * fx);
            }
            case LIFT -> {
                Vec3 hand = b.at(Bone.HAND);
                if (c.glow()) { c.glow(hand, 2.4F, AMBER, .6F * fx); c.disc(b.at(Bone.HAND, 0, 12, 0), UP, 1.7F, AMBER, .6F * fx, 0); }
                for (int i = 0; i < 6; i++) { double a = i * TAU / 6 + t * .04; c.block(ground(c, b.pos), hand.add(Math.cos(a) * 2, .6 + .3 * Math.sin(t * .2 + i), Math.sin(a) * 2), .2F, .15F, .18F, (float) a, (float) t * .05F, 0); }
            }
            case HEAL -> { if (c.solid()) for (int i = 0; i < 22; i++) {
                double a = i * 2.2, y = -2 - 34 * dice(17, i), far = 17 + 10 * dice(18, i);
                Vec3 from = b.at(Bone.FORE, Math.cos(a) * 9, y, Math.sin(a) * 9), to = b.at(Bone.FORE, Math.cos(a) * far, y - 2, Math.sin(a) * far);
                bar(c, from, from.lerp(to, fx), .12F + .15F * dice(19, i), shade(new float[] {.9F, .56F, .5F}, .9F + .35F * dice(20, i)));
            } }
        }
        if (c.glow() && blade != GuyBlade.LIFT && blade != GuyBlade.TIME) c.glow(b.at(Bone.FORE, 0, -18, 0), 2.6F, col, .4F * fx);
    }

    // ------------------------------------------------------------------
    // What stands about
    // ------------------------------------------------------------------

    private static void thing(Canvas c, Body b, GuyThing t, double now) {
        double gone = t.over() == 0 ? 0 : smooth(0, 12, (float) (now - t.over()));
        int dice = GuyLook.dice(t);
        switch (t.kind()) {
            case BLOW -> blow(c, b, t, now, gone, dice);
            case SWEEP -> sweep(c, b, t, now, gone, dice);
            case SLAB -> slab(c, b, t, now, dice);
            case RODS -> rods(c, t, now, gone, dice);
            case FROST -> frost(c, t, now);
            case PATCH -> patch(c, t, now, gone, dice);
            case FIST -> fist(c, b, t, now, gone, dice);
            case HELD -> held(c, t, now);
        }
    }

    private static void blow(Canvas c, Body b, GuyThing t, double now, double gone, int dice) {
        double r = GuyGeometry.SLAM, first = now - t.lands(), second = t.again() == 0 ? -1 : now - t.again(), size = b.him.size();
        Vec3 at = t.at();
        // (An aimed fist's own shadow is under it; the mark is where it lands.)
        warn(c, at, r, part(1 + first / Math.max(1, t.lands() - t.born())), V, Math.max(gone, smooth(0, 4, (float) first)));
        if (first < 0) return;
        double away = t.again() != 0 ? smooth(GuyGeometry.BROKEN_GROUND - 20, GuyGeometry.BROKEN_GROUND, (float) second) : t.seed() == 1 ? smooth(GuyGeometry.BROKEN_GROUND - 20, GuyGeometry.BROKEN_GROUND, (float) first) : gone;
        crater(c, at, r * .8, (.55 * smooth(-.5F, 1, (float) first) + (t.again() == 0 ? 0 : .65 * smooth(-.5F, 1, (float) second))) * (1 - away), dice);
        burst(c, at, first, 18, dice + 21, .3, .2);
        dust(c, at, first, 2.2, .4);
        flash(c, at, first, V, 1);
        double hangs = GuyLook.hangs(t, now);
        if (hangs > .01) {
            double fall = GuyLook.falls(t, now), y = 1.7 * size * (1 - fall);
            Vec3 way = b.at(Bone.UPPER).subtract(at).multiply(1, 0, 1).normalize().scale(.55).add(0, 1, 0).normalize();
            for (int i = 0; i < 6; i++) {
                double k = i / 5D;
                Vec3 p = at.add(0, y + .3, 0).add(way.scale((.4 + k * 3.4) * (1 - .75 * fall)));
                pane(c, p, way.add(.15 * Math.sin(i * 2.1), .1, .2 * Math.cos(i * 1.7)), size * (1.15 - .1 * i), dice + 31 + i, hangs * (.9 - .11 * i), .07 + .025 * Math.sin(c.time() * .2 + i));
            }
            if (c.glow()) c.glow(at.add(0, y + .3, 0), (float) (2.4 * size), V, (float) (.28 * hangs));
            shade(c, at, at.y, 1.5 * size, .3 * hangs);
            // Where it will land again, faintly for as long as it hangs, and filling once his hand closes.
            if (c.glow()) c.ring(at.add(0, .06, 0), (float) r, .06F, V, (float) (.3 * hangs));
            if (t.again() != 0) warn(c, at, r, part(1 + second / GuyGeometry.CLOSES), V, 0);
        }
        if (t.again() == 0 || second < 0) return;
        crater(c, at, r * 1.25, .8 * smooth(-.5F, 2, (float) second) * (1 - away), dice + 14);
        burst(c, at, second, 30, dice + 51, .42, .26);
        dust(c, at, second, 3.2, .5);
        flash(c, at, second, V, 1.7);
        if (second < 12) for (int i = 0; i < 7; i++) { double a = i * TAU / 7, d = .8 + second * .34; pane(c, at.add(Math.cos(a) * d, .5 + .1 * second, Math.sin(a) * d), new Vec3(Math.cos(a), .4, Math.sin(a)), .8, dice + 70 + i, .8 * (1 - second / 12), .2); }
    }

    private static void sweep(Canvas c, Body b, GuyThing t, double now, double gone, int dice) {
        double in = now - t.lands(), back = GuyLook.back(t, now), swing = GuyGeometry.SWEEP_ENDS - GuyGeometry.SWEEP_STARTS;
        // Where it will go; and, once it has, where it will go again.
        double fill = part(1 + in / Math.max(1, t.lands() - t.born() - 4)), on = smooth(0, 4, (float) (now - t.born())) * (1 - smooth(7, 11, (float) in)) * (1 - gone);
        sector(c, t, fill, on, false);
        if (t.again() != 0) { double left = t.again() - now; sector(c, t, part(1 - left / 14), left > 14 || back >= 0 ? 0 : 1 - gone, true); }
        int n = 13;
        for (int i = 0; i < n; i++) {
            double q = i / (n - 1D), born = swing * q, al = t.again() == 0 ? 0 : smooth((float) born, (float) born + 4, (float) in) * (1 - gone) * (back >= 0 && back > 1 - q || now > t.again() + GuyGeometry.SWEEP_BACK ? 0 : 1);
            Vec3 p = GuyLook.cut(t, q);
            pane(c, p.add(0, 1.15 + .12 * Math.sin(i * 2.4), 0), p.subtract(t.at()).normalize().add(0, .12 * Math.sin(i), 0), 1.25, dice + 200 + i, al, .06 + .03 * Math.sin(c.time() * .2 + i));
        }
        if (back >= 0 && c.glow()) c.glow(GuyLook.cut(t, 1 - back).add(0, .9, 0), 3, V, .6F);
        for (int i = 0; i < 6; i++) {
            Vec3 p = GuyLook.cut(t, (i + .5) / 6);
            burst(c, p, in - 1 - i * 1.3, 4, dice + 90 + i, .16, .13);
            if (t.again() != 0) burst(c, p, now - t.again() - (5 - i) * 1.1, 6, dice + 110 + i, .24, .17);
        }
    }
    /** The half ring it goes through, filled from the side it comes from. */
    private static void sector(Canvas c, GuyThing t, double fill, double al, boolean back) {
        if (al <= .01 || c.solid()) return;
        int n = 26;
        for (int i = 0; i < n; i++) {
            double q0 = i / (double) n, q1 = (i + 1) / (double) n;
            boolean lit = (back ? 1 - q1 : q0) <= fill;
            Vec3 a = edge(t, q0, GuyGeometry.SWEEP_IN), b = edge(t, q0, GuyGeometry.SWEEP_OUT), d = edge(t, q1, GuyGeometry.SWEEP_IN), e = edge(t, q1, GuyGeometry.SWEEP_OUT);
            if (c.soft()) {
                float[] col = lit ? V : mix(V, BLACK, .5F);
                float s = (float) (al * (lit ? .6 : .34));
                c.tri(a, b, e, col, s, s, s);
                c.tri(a, e, d, col, s, s, s);
            } else { c.line(a, d, .07F, V, (float) (.7 * al), (float) (.7 * al)); c.line(b, e, .07F, V, (float) (.7 * al), (float) (.7 * al)); }
        }
    }
    private static Vec3 edge(GuyThing t, double q, double r) {
        double a = GuyGeometry.SWEEP_FROM + .1 + (GuyGeometry.SWEEP_TO - GuyGeometry.SWEEP_FROM - .2) * q;
        return GuyGeometry.ahead(t.at(), t.yaw(), Math.cos(a) * r, Math.sin(a) * r).add(0, .06, 0);
    }

    private static void slab(Canvas c, Body b, GuyThing t, double now, int dice) {
        int i = t.seed();
        Vec3 from = t.spots().get(0), was = OVER.getOrDefault(t.id(), t.at());
        double k = now >= t.lands() ? 1 : 1 - Math.exp(-Math.clamp(now - lastFrame, 0, 4) * .45);
        Vec3 over = was.lerp(t.at(), k), at = GuyLook.slab(t, now, over);
        OVER.put(t.id(), over);
        double up = part((now - t.born() - i * 1.6) / 22), after = now - t.lands(), away = smooth(80, 98, (float) after);
        float size = (float) GuyGeometry.slab(i);
        if (up <= 0) return;
        BlockState of = ground(c, from);
        // The hole it came out of.
        if (c.solid()) {
            float s = size * (1 - (float) away);
            c.block(Blocks.COARSE_DIRT.defaultBlockState(), from.add(0, .012, 0), s, .012F, s * .94F, 0, 0, 0);
            for (int j = 0; j < 9; j++) { double a = j * TAU / 9; c.block(Blocks.COARSE_DIRT.defaultBlockState(), from.add(Math.cos(a) * s, .03, Math.sin(a) * s), .2F, .07F, .16F, (float) a, 0, .2F); }
        }
        boolean lies = after >= 0;
        if (away < 1) {
            float turn = .3F * i + (float) ((lies ? t.lands() - t.born() : now - t.born()) * .012), tip = lies ? .12F : (float) (.16 * Math.sin(now % 24000 * .06 + i * 2));
            Vec3 p = lies ? at.add(0, -.3 * away, 0) : at;
            c.block(of, p, size, .26F, size * .94F, turn, tip, tip * .7F);
            if (c.solid()) for (int j = 0; j < 5; j++) {
                double x = (dice(i, j) - .5) * size * 1.3, z = (dice(i, j + 20) - .5) * size * 1.3, cs = Math.cos(turn), sn = Math.sin(turn);
                c.block(Blocks.COARSE_DIRT.defaultBlockState(), p.add(x * cs - z * sn, -.36 - .12 * dice(i, j + 9), x * sn + z * cs), size * .34F, .24F, size * .3F, turn, tip, tip * .7F);
            }
            // How hard he has hold of it.
            float grip = lies || t.again() != 0 ? 0 : (float) (b.pose.lit(GuyBlade.LIFT) * up);
            if (grip > .02F) {
                if (c.glow()) c.disc(p.add(0, -.62, 0), UP, size * 1.35F, AMBER, .75F * grip, 0);
                if (c.soft()) c.disc(p.add(0, -.64, 0), UP, size * 1.1F, AMBER, .55F * grip, .1F * grip);
            }
        }
        if (!lies) {
            shade(c, over, t.at().y, size * 1.35, .5 * up);
            if (t.again() == 0) warn(c, new Vec3(over.x, t.at().y, over.z), GuyGeometry.SLAB, part(1 + after / GuyGeometry.SLAB_STOPS), AMBER, 0);
        }
        burst(c, t.at(), after, 9, dice + 40, .24, .17);
        dust(c, t.at(), after, 1.3, .4);
    }

    private static void rods(Canvas c, GuyThing t, double now, double gone, int dice) {
        double hum = smooth((float) (GuyLook.leaves(t, 3) + 9 - t.born()), (float) (GuyLook.leaves(t, 3) + 15 - t.born()), (float) (now - t.born())) * (now < t.lands() ? 1 : 0) * (1 - gone),
                fill = part((now - GuyLook.leaves(t, 3) - 11) / Math.max(1, t.lands() - GuyLook.leaves(t, 3) - 11)), on = GuyLook.closed(t, now), open = t.seed() == 0 ? 1 : 1 - smooth(0, 6, (float) (now - t.again()));
        Vec3[] foot = new Vec3[GuyGeometry.RODS];
        for (int i = 0; i < foot.length; i++) foot[i] = GuyGeometry.rod(t.at(), t.yaw(), i);
        for (int i = 0; i < foot.length; i++) {
            Vec3 f = foot[i], n = foot[(i + 1) % foot.length], a = f.add(0, .05, 0), b = n.add(0, .05, 0), m = t.at().add(0, .05, 0);
            float al = (float) (hum * open), lit = (float) on;
            // The floor between them fills as the time runs out.
            if (c.soft()) { c.tri(m, a, b, NIGHT, .4F * al, .4F * al, .4F * al); c.tri(m, m.lerp(a, fill), m.lerp(b, fill), BLUE, .5F * al, .6F * al, .6F * al); }
            if (c.glow()) { c.line(a, b, .1F, BLUE, .7F * al, .7F * al); if (lit > 0) c.tri(m, a, b, BLUE, .2F * lit, .5F * lit, .5F * lit); }
            for (int j = 0; j < 3 && lit > .02F; j++) arc(c, f.add(0, .3 + j * .9, 0), n.add(0, .3 + j * .9, 0), .7, lit, dice + i * 11 + j);
            if (on > .02) arc(c, f.add(0, 1.4, 0), t.at().add(0, .1, 0), .6, lit * .7, dice + 60 + i);
            double in = now - GuyLook.leaves(t, i), down = GuyLook.toppled(t, i, now);
            if (in < 0 || t.over() != 0) continue;
            double k = Math.min(1, in / GuyGeometry.ROD_FLIES);
            Vec3 at = k < 1 ? t.spots().get(0).lerp(f, k).add(0, 2.4 * Math.sin(k * Math.PI), 0) : f.add(0, 1.2, 0);
            if (c.glow() && down < .5) c.glow(at, 1.3F, BLUE, (float) (.35 * (k < 1 ? .7 : .35 + .25 * Math.sin(c.time() * .8 + i) * hum) + .6 * on));
            burst(c, f, in - GuyGeometry.ROD_FLIES, 7, dice + 60 + i, .14, .12);
            if (k >= 1) crater(c, f, .55, .5 * (1 - smooth(36, 46, (float) (now - t.lands()))), dice + 60 + i);
        }
    }

    private static void frost(Canvas c, GuyThing t, double now) {
        int rows = t.spots().size();
        double lost = t.over() == 0 ? -1 : now - t.over(), all = t.lands() + (double) rows * GuyGeometry.COLD_EVERY;
        for (int i = 0; i < rows; i++) for (int j = 0; j < 4; j++) {
            double age = now - t.lands() - i * GuyGeometry.COLD_EVERY - 3 * dice(i, j) + 1.5;
            if (age < 0) continue;
            Vec3 at = t.spots().get(i).add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), 0, -3 + j * 2));
            // It breaks from the far end back to his hand.
            double breaks = lost < 0 ? -1 : lost - 14D * (rows - 1 - i) / (rows + 2);
            if (breaks >= 0) { burst(c, at, breaks, 2, i * 9 + j, .16, .16, ICE); continue; }
            float k = part(age / 7), yaw = (t.yaw() + 90) * Mth.DEG_TO_RAD;
            if (c.solid()) {
                c.box(at.add(0, .03, 0), .45F * k, .045F, .99F * k, yaw, 0, 0, shade(ICE, .86F + .24F * dice(i, j + 5)), 1);
                float s = out(part((age - GuyGeometry.COLD_SPIKES) / 6));
                if (s > 0) for (int q = 0; q < 3; q++) {
                    Vec3 p = at.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), (dice(i * 3 + j, q) - .5) * .7, (dice(i * 3 + j, q + 9) - .5) * 1.6));
                    double tall = (.55 + .9 * dice(i * 3 + j, q + 18)) * s;
                    c.shard(p, p.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), .25 * (dice(i, q + j) - .5) + .14, .3 * (dice(j, q + i) - .5))).add(0, tall, 0), .16F * s + .02F, 5, q, shade(ICE, 1.05F), 1);
                }
            }
            if (c.glow() && age < 9) c.glow(at.add(0, .1, 0), .9F, COLD, (float) (.5 * (1 - age / 9)), at.y);
        }
        // The mark goes before it: the step it reaches next.
        int next = (int) Math.floor((now - t.lands()) / GuyGeometry.COLD_EVERY) + 1;
        if (lost < 0 && now < all && c.soft()) for (int i = Math.max(0, next); i < Math.min(rows, next + 3); i++) {
            Vec3 at = t.spots().get(i).add(0, .05, 0), a = at.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), -.42, -4)), b = at.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), -.42, 4)), d = at.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), .42, -4)), e = at.add(GuyGeometry.ahead(Vec3.ZERO, t.yaw(), .42, 4));
            float s = (float) (.42 * smooth(0, 10, (float) (now - t.born())) * (1 - (i - next) * .3));
            c.tri(a, b, e, COLD, s, s, s);
            c.tri(a, e, d, COLD, s, s, s);
        }
    }

    private static void patch(Canvas c, GuyThing t, double now, double gone, int dice) {
        double in = now - t.lands(), end = t.over() == 0 ? -1 : now - t.over(), on = smooth(0, 3, (float) in) * (t.over() == 0 ? 1 : 1 - smooth(0, 3, (float) end));
        float r = (float) GuyGeometry.PATCH;
        warn(c, t.at(), r, part(1 + in / Math.max(1, t.lands() - t.born())), V, Math.max(gone, smooth(0, 2, (float) in)));
        if (in >= 0 && on > .01) stopped(c, t.at(), r, 2.6F, on, dice);
        if (end >= 0 && end < 14 && in > 0) for (int q = 0; q < 8; q++) { double a = q * TAU / 8, d = 1.6 + end * .16; pane(c, t.at().add(Math.cos(a) * d, .9 + .5 * Math.sin(q * 2) + .03 * end, Math.sin(a) * d), new Vec3(Math.cos(a), .2, Math.sin(a)), .75, dice + 600 + q, .9 * (1 - end / 14), .12 + .02 * end); }
    }
    /** A piece of the world that has stopped, with whatever was in the air there. */
    private static void stopped(Canvas c, Vec3 at, float r, float high, double on, int dice) {
        float k = (float) on;
        if (c.soft()) { c.disc(at.add(0, .06, 0), UP, r, mix(DEEP, V, .55F), .62F * k, .8F * k); c.shell(at, r, high, r, Mth.HALF_PI, mix(DEEP, V, .6F), .34F * k, .25F, Canvas.PLAIN, 0); }
        if (c.glow()) { c.ring(at.add(0, .07, 0), r, .12F, V, .9F * k); c.shell(at, r, high, r, Mth.HALF_PI, V, .4F * k, .06F, Canvas.PLAIN, 0); }
        BlockState of = c.solid() ? ground(c, at) : null;
        if (of != null) for (int q = 0; q < 14; q++) { double a = dice(dice + 3, q) * TAU, d = r * .85 * Math.sqrt(dice(dice + 4, q)); c.block(of, at.add(Math.cos(a) * d, .3 + 1.9 * dice(dice + 5, q), Math.sin(a) * d), .05F + .08F * dice(dice + 6, q), .05F, .06F, (float) a, (float) a, 0); }
    }

    private static void fist(Canvas c, Body b, GuyThing t, double now, double gone, int dice) {
        double in = now - t.lands(), k = GuyLook.thrown(t, now), size = b.him.size();
        if (t.seed() == 0) warn(c, t.at(), GuyGeometry.HURL, part(1 + in / Math.max(1, t.lands() - t.born())), V, Math.max(gone, smooth(0, 4, (float) in)));
        if (t.over() == 0 && k > 0 && k < 1) {
            Vec3 from = t.spots().get(0), p = from.lerp(t.at(), k * k).add(0, 1.4 * Math.sin(k * Math.PI) + .7, 0), way = from.subtract(t.at()).normalize();
            for (int i = 0; i < 5; i++) pane(c, p.add(way.scale(.6 + i * .8)), way.add(.1 * Math.sin(i), .1, 0), size * (1.05 - .12 * i), dice + i, .8 - .13 * i, .1);
            if (c.glow()) c.glow(p, (float) (2.2 * size), V, .4F);
        }
        burst(c, t.at(), in, 16, dice + 9, .3, .2);
        dust(c, t.at(), in, 2, .4);
        flash(c, t.at(), in, V, 1.2);
        if (in >= 0 && in < 12) for (int i = 0; i < 6; i++) { double a = i * TAU / 6, d = .6 + in * .3; pane(c, t.at().add(Math.cos(a) * d, .5 + .1 * in, Math.sin(a) * d), new Vec3(Math.cos(a), .4, Math.sin(a)), .7, dice + 70 + i, .8 * (1 - in / 12), .2); }
    }

    /** Whoever can't move: what has them is drawn round them. */
    private static void held(Canvas c, GuyThing t, double now) {
        int what = t.seed() & 3;
        Entity who = c.level.getEntity(t.seed() >> 2);
        Vec3 at = who == null ? t.at() : who.getPosition(c.partial());
        double on = smooth(0, 4, (float) (now - t.born())) * (1 - smooth((float) (t.lands() - t.born()) - 3, t.lands() - t.born(), (float) (now - t.born())));
        if (on <= 0) return;
        if (what == 0) {
            for (int i = 0; i < 6; i++) { double a = i * TAU / 6 + .4; pane(c, at.add(Math.cos(a) * .75, .5 + .32 * (i % 3), Math.sin(a) * .75), new Vec3(Math.cos(a), .2, Math.sin(a)), .55, t.id() * 9 + i, .62 * on, .08); }
            if (c.glow()) c.glow(at.add(0, 1, 0), 1.5F, V, (float) (.25 * on));
        } else if (what == 1) {
            if (c.solid()) for (int i = 0; i < 8; i++) { double a = i * TAU / 8; c.shard(at.add(Math.cos(a) * .5, 0, Math.sin(a) * .5), at.add(Math.cos(a) * .26, (.5 + .4 * dice(t.id(), i)) * on, Math.sin(a) * .26), (float) (.17 * on), 5, i, shade(ICE, .9F + .2F * dice(t.id(), i + 9)), 1); }
        } else for (int i = 0; i < 3; i++) arc(c, at.add(.4 * Math.cos(i * 2), .2 + .5 * i, .4 * Math.sin(i * 2)), at.add(.4 * Math.cos(i * 2 + 2.5), .7 + .4 * i, .4 * Math.sin(i * 2 + 2.5)), .25, on, 700 + i * 5);
    }
}
