package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.reborn.MorningFilm;
import com.jayptucker.heroesevolved.entity.client.KeeperRenderer;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.keeper.KeeperAct;
import com.jayptucker.heroesevolved.keeper.KeeperEntity;
import com.jayptucker.heroesevolved.keeper.KeeperGeometry.Light;
import com.jayptucker.heroesevolved.keeper.KeeperPose;
import com.jayptucker.heroesevolved.keeper.KeeperRig;
import com.jayptucker.heroesevolved.keeper.KeeperRig.Bone;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.LighthouseArt.*;
import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/**
 * The keeper's light, and all he does through it (docs/relics-and-dungeons.md; the sketches are tools/effect-sketches/keeper.js). Three
 * colours, always the same three: what he sees is the lamp's warm white, where he reaches is violet, and the rest is dark. The light is a
 * slice of the room with a shadow behind whatever stands in it, cut with {@code KeeperGeometry.far}, which is what the server asks as well: a
 * shadow somebody can see is a shadow they are safe in. His body is {@link KeeperRenderer}'s.
 */
public final class KeeperArt {
    private static final float[] GOLD = rgb(0xFFC23C), FLAME = rgb(0xFF8A3C), EMBER = rgb(0xFF6A2A), SKY = rgb(0xD0482C), PANE = rgb(0x9FD6CF), COAT = rgb(0x24334A), COAT_DARK = rgb(0x1B2738),
            LEAF = rgb(0x4C8F33), STEM = rgb(0x54402A), RUST = rgb(0x9A4E22), DUST = rgb(0x75624F), PIT = rgb(0x08020F), MORNING = rgb(0xFFC98A);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float TAU = (float) (Math.PI * 2);
    /** How far its light can go in the room, from wherever it stands in it. */
    private static final double ACROSS = 24;

    private KeeperArt() {}

    /** One line of the light: which way, how far before something stands in it, and how bright it is there (it is soft at both sides). */
    private record Ray(double way, double far, float edge, boolean wall) {}
    /** Him and his light in the frame being drawn. */
    private record Frame(KeeperEntity him, double now, Vec3 foot, Vec3 at, float yaw, KeeperPose pose, Map<Bone, GuyRig.Placed> bones, KeeperAct act, double t, Light light, List<Vec3> people, List<Ray> rays) {
        Vec3 hand() { return KeeperRig.world(at, yaw, bones, Bone.HAND_R, 0, -4.5, 0); }
        Vec3 ahead() { return polar(angle(yaw), 1); }
    }
    /** What he was at before this, for what has to shut behind it. */
    private record Before(KeeperAct act, @Nullable Vec3 aim, double angle, double t, double at) {}

    private static @Nullable Frame frame;
    private static int count = -1, whose = -1;
    private static @Nullable Before before;
    private static Before going = new Before(KeeperAct.WALK, null, 0, 0, 0);
    private static Vec3 point = Vec3.ZERO;
    private static double pointAt;

    static boolean live() { return KeeperEntity.client() != null; }

    static void draw(Canvas c, Active a, float t) { trail(c, a, t); }

    static void drawLive(Canvas c) {
        KeeperEntity him = KeeperEntity.client();
        if (him == null || him.level() != c.level || him.distanceToSqr(c.camera()) > 170 * 170) return;
        if (him.played != null) { morning(c, him); return; }
        Frame f = frame(c, him);
        float was = c.daylight;
        lens(c, f);
        beam(c, f);
        does(c, f);
        c.daylight = was;
    }

    private static Frame frame(Canvas c, KeeperEntity him) {
        if (frame != null && frame.him == him && frame.now == c.now()) return frame;
        float partial = c.partial();
        double now = c.now();
        KeeperPose pose = KeeperRenderer.pose(him, partial);
        Vec3 foot = him.foot();
        List<Entity> in = people(c, foot);
        List<Vec3> people = in.stream().map(e -> e.getPosition(partial)).toList();
        Light light = him.light(partial);
        if (whose != him.getId() || count != him.count()) {
            before = whose == him.getId() ? going : null;
            whose = him.getId();
            count = him.count();
        }
        going = new Before(him.act(), him.aim(), light.angle(), him.drawn(partial), now);
        List<Ray> rays = light.power() < .02 || him.act() == KeeperAct.BURN && him.drawn(partial) > BURN_STARTS && him.drawn(partial) < BURN_STOPS ? List.of() : rays(c, light, people, him.act() == KeeperAct.FACE ? him.aim() : null);
        falls(c, him, light, in, now);
        return frame = new Frame(him, now, foot, him.getPosition(partial), him.facing(partial), pose, KeeperRig.bones(pose, him.clock(partial)), him.act(), him.drawn(partial), light, people, rays);
    }
    /** Whoever throws a shadow in there: everybody, and all of somebody who is several. */
    private static List<Entity> people(Canvas c, Vec3 foot) {
        return c.level.getEntities((Entity) null, new AABB(foot, foot).inflate(WALL + 1, 4, WALL + 1), e -> e instanceof Player p && !p.isSpectator() && p.isAlive() || e.getType() == ModEntities.SHAPE_DECOY.get());
    }
    private static List<Ray> rays(Canvas c, Light light, List<Vec3> people, @Nullable Vec3 glass) {
        int n = Math.max(14, (int) Math.ceil(light.half() / Math.toRadians(14) * 34));
        List<Vec3> things = new ArrayList<>(people);
        if (glass != null) things.add(glass);
        List<Ray> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            double q = light.angle() - light.half() + 2 * light.half() * i / n;
            double wall = far(c.level, light.from(), q, ACROSS, List.of()), far = things.isEmpty() ? wall : far(c.level, light.from(), q, ACROSS, things);
            out.add(new Ray(q, far, (float) Math.sqrt(1 - Math.abs(i / (double) n * 2 - 1)), far > wall - .1));
        }
        return out;
    }

    /** How light it is on him, as a block's light is: for {@link KeeperRenderer}. */
    public static int fallsOn(KeeperEntity him) {
        Light light = him.light(0);
        double on = 3 + 3 * light.power();
        if (him.holds()) on = Math.max(on, 11 * light.power());
        else if (light.power() > .3 && light.off(him.position()) < light.half()) on = 13;
        Entity sun = him.sun();
        if (sun != null && him.shines() > 0) on = Math.max(on, 14 * (1 - Math.min(1, flat(sun.position(), him.position()) / (him.shines() + 1.5))));
        if (him.act() == KeeperAct.FACE || him.act() == KeeperAct.BLIND) on = 14;
        return (int) on;
    }

    /** Who is how lit by it, as a block's light is: it comes on them and goes off them as fast as light in a room seems to. */
    private static final Map<Integer, Float> LIT = new HashMap<>();
    private static double litAt;
    private static void falls(Canvas c, KeeperEntity him, Light light, List<Entity> in, double now) {
        double gap = Math.clamp(now - litAt, 0, 10);
        litAt = now;
        LIT.keySet().retainAll(in.stream().map(Entity::getId).toList());
        Entity sun = him.sun();
        for (Entity e : in) {
            Vec3 at = e.getPosition(c.partial());
            double on = 0;
            if (light.power() > .02 && light.off(at) < light.half() + .3) {
                List<Vec3> others = in.stream().filter(o -> o != e).map(o -> o.getPosition(c.partial())).toList();
                if (clear(c.level, light.from(), at, others)) on = 15 * light.power() * (1 - smooth(light.half() * .7, light.half() + Math.atan2(PERSON, Math.max(.6, flat(light.from(), at))), light.off(at)));
            }
            if (sun != null && him.shines() > 0) on = Math.max(on, e == sun ? 15 : 14 * (1 - Math.min(1, flat(sun.position(), at) / (him.shines() + 1.5))));
            LIT.merge(e.getId(), (float) on, (was, is) -> (float) (was + (is - was) * (1 - Math.exp(-.8 * gap))));
        }
    }
    /** What {@code e} is drawn in, with his light on them ({@code mixin/LampLitMixin}). */
    public static int on(Entity e, int packed) {
        Float lit = LIT.isEmpty() ? null : LIT.get(e.getId());
        return lit == null || !live() ? packed : LightTexture.pack(Math.max(LightTexture.block(packed), Math.round(lit)), LightTexture.sky(packed));
    }

    // ------------------------------------------------------------------
    // The morning (client/reborn/MorningFilm)
    // ------------------------------------------------------------------

    /** The lens put down on the boards, day coming in over them, and what the lens does with that. */
    private static void morning(Canvas c, KeeperEntity him) {
        float partial = c.partial(), dawn = MorningFilm.dawn(partial), finds = MorningFilm.finds(partial);
        Vec3 floor = MorningFilm.floor(), at = MorningFilm.lies();
        LIT.clear();
        glass(c, at, Math.PI, .25 * dawn, 0, HELD, 0);
        if (!c.glow() || dawn <= .01) return;
        List<Vec3> things = new ArrayList<>(people(c, floor).stream().map(e -> e.getPosition(partial)).toList());
        things.add(MorningFilm.sits());
        things.add(at.with(Direction.Axis.Y, floor.y));
        // Through the panes and across the floor, as far as the sun is low; behind every post and everybody it is still night.
        double reach = lerp(dawn, 3, 17), wide = .25;
        for (int i = -38; i < 38; i++) {
            double z = i * wide, x = Math.sqrt(Math.max(0, (WALL + .3) * (WALL + .3) - z * z)), bar = Math.abs(z - .5 - Math.rint(z - .5)) < .13 ? .45 : 1;
            double far = far(c.level, floor.add(x, 0, z + wide / 2), Math.PI, reach, things), to = x - far;
            // (Not over the stair: there is nothing there for it to lie on.)
            boolean stair = Math.abs(z + wide / 2) < 3.5;
            for (double[] on : stair ? new double[][] {{x, 9.5}, {6.5, -99}} : new double[][] {{x, -99}}) {
                double from = on[0], end = Math.max(on[1], to), k0 = .62 * dawn * bar * (1 - (x - from) / reach), k1 = .62 * dawn * bar * (1 - (x - end) / reach);
                if (end < from) quad(c, floor.add(from, .035, z), floor.add(from, .035, z + wide), floor.add(end, .035, z + wide), floor.add(end, .035, z), MORNING, k0, k0, k1, k1);
            }
            if (i % 3 == 0) quad(c, floor.add(x, 4.2, z), floor.add(x, 0, z), floor.add(to, 0, z), floor.add(to, 4.2 * (1 - far / 26), z), MORNING, .05 * dawn, .1 * dawn, .08 * dawn * (1 - far / reach), 0);
        }
        c.glow(at, .7F, LIGHT, .8F * dawn);
        Player tenth = MorningFilm.tenth();
        if (finds <= 0 || tenth == null) return;
        // Every bit of morning that goes into it comes out of it in one place, and the place moves.
        Vec3 to = at.with(Direction.Axis.Y, floor.y).add(-1.1, .05, -.2).lerp(tenth.getPosition(partial).add(.35, .05, 0), finds);
        float r = (float) lerp(finds, .28, .62);
        c.disc(to, UP, r * 1.7F, GOLD, .5F * dawn, 0);
        c.disc(to.add(0, .01, 0), UP, r, LIGHT, .9F * dawn, .55F * dawn);
        c.ring(to.add(0, .02, 0), r * 1.05F, .07F, FLAME, .55F * dawn);
        for (double[] w : new double[][] {{.8, .1}, {.4, .16}}) c.line(at, to, (float) (r * w[0]), LIGHT, (float) w[1] * dawn, (float) w[1] * dawn);
        double up = smooth(.7, 1, finds);
        if (up > 0) c.glow(tenth.getPosition(partial).add(0, .9 * up, 0), (float) (.9 + .7 * up), GOLD, (float) (.5 * up));
    }

    // ------------------------------------------------------------------
    // What it is drawn with
    // ------------------------------------------------------------------

    /** Something solid, in so much light. */
    private static void under(Canvas c, double k, Runnable draw) {
        float was = c.daylight;
        c.daylight = (float) Math.min(1, k);
        draw.run();
        c.daylight = was;
    }
    private static Vec3 round(Vec3 at, double way, double r, double up) { return new Vec3(at.x + Math.cos(way) * r, at.y + up, at.z + Math.sin(way) * r); }
    private static void quad(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] col, double a0, double a1, double a2, double a3) {
        c.tri(p0, p1, p2, col, (float) a0, (float) a1, (float) a2);
        c.tri(p0, p2, p3, col, (float) a0, (float) a2, (float) a3);
    }
    private static float part(double x) { return (float) Math.clamp(x, 0, 1); }
    private static double lerp(double k, double a, double b) { return a + (b - a) * k; }

    /** The way through that he makes in the light: a slit in it, violet at the lips, and nothing behind. {@code k}: how far it is open. */
    private static void slit(Canvas c, Vec3 at, Vec3 through, double r, double k) {
        if (k <= .01 || c.solid()) return;
        Vec3 n = through.normalize(), side = Math.abs(n.y) > .95 ? new Vec3(1, 0, 0) : n.cross(UP).normalize(), up = side.cross(n);
        int pts = 18;
        for (int i = 0; i < pts; i++) {
            Vec3 a = lip(at, side, up, r, k, i, 1, pts), b = lip(at, side, up, r, k, i + 1, 1, pts);
            if (c.soft()) c.tri(at, a, b, PIT, .98F, .94F, .94F);
            else {
                double w0 = 1.35 + .1 * Math.sin(i * 2 + c.time() * .4), w1 = 1.35 + .1 * Math.sin((i + 1) % pts * 2 + c.time() * .4);
                quad(c, lip(at, side, up, r, k, i, .92, pts), lip(at, side, up, r, k, i + 1, .92, pts), lip(at, side, up, r, k, i + 1, w1, pts), lip(at, side, up, r, k, i, w0, pts), VIOLET, .85 * k, .85 * k, 0, 0);
                quad(c, lip(at, side, up, r, k, i, .9, pts), lip(at, side, up, r, k, i + 1, .9, pts), lip(at, side, up, r, k, i + 1, 1.02, pts), lip(at, side, up, r, k, i, 1.02, pts), VIOLET_HOT, .6 * k, .6 * k, .3 * k, .3 * k);
            }
        }
    }
    private static Vec3 lip(Vec3 at, Vec3 side, Vec3 up, double r, double k, int i, double s, int pts) {
        double q = i * Math.PI * 2 / pts;
        return at.add(side.scale(Math.cos(q) * r * s * .42 * k)).add(up.scale(Math.sin(q) * r * s * (.6 + .4 * k)));
    }
    /** His pole where it isn't in his hand: from {@code from} that way, {@code long_} blocks of it, and the hook on its end. */
    private static void pole(Canvas c, Vec3 from, Vec3 way, double long_, float s) {
        if (!c.solid() || long_ < .1) return;
        Vec3 n = way.normalize(), end = from.add(n.scale(long_)), side = Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : n.cross(UP).normalize(), up = side.cross(n);
        limb(c, from, end, .055F * s, .055F * s, BRASS, BRASS_DARK);
        Vec3 p = end;
        for (int i = 1; i <= 7; i++) {
            double q = i / 7. * Math.PI * 1.25;
            Vec3 e = end.add(n.scale(Math.sin(q) * .5 * s)).add(up.scale((Math.cos(q) - 1) * .42 * s));
            float w = .075F * s * (1.2F - i * .1F);
            limb(c, p, e, w, w, WARM_BRASS, WARM_BRASS);
            p = e;
        }
    }
    private static final float[] WARM_BRASS = rgb(0xD8A552);
    /** Where a blow is about to land: it fills to the ring exactly as it does. */
    private static void mark(Canvas c, Vec3 at, double k, double r) {
        if (k <= 0 || k >= 1) return;
        if (c.soft()) c.disc(at.add(0, .05, 0), UP, (float) (r * k), mix(VIOLET, DARK, .35F), .45F, .6F);
        if (!c.glow()) return;
        c.ring(at.add(0, .07, 0), (float) r, .1F, VIOLET_HOT, part(k * 4) * .85F);
        c.disc(at.add(0, .06, 0), UP, (float) (r * k), VIOLET, .3F, .55F);
    }
    private static void lands(Canvas c, Vec3 at, double age, double r, float[] col, int seed) {
        if (age < 0 || age > 26) return;
        if (c.glow()) {
            float k = part(age / 10);
            if (k < 1) { c.ring(at.add(0, .08, 0), (float) (r * (.5 + 1.2 * k)), .18F * (1 - k), col, .8F * (1 - k)); c.glow(at.add(0, .5, 0), (float) r * 1.5F, col, .6F * (1 - k)); }
        }
        if (c.solid()) under(c, .5, () -> {
            for (int i = 0; i < 16; i++) {
                double q = hash(seed, i) * TAU, out = r * .3 + age * (.06 + .1 * hash(seed, i + 20)), up = age * (.14 + .16 * hash(seed, i + 40)) - .017 * age * age;
                if (up < 0) continue;
                float s = .05F + .07F * hash(seed, i + 60);
                c.box(round(at, q, out, up), s, s * .6F, s, (float) (q + age * .3), (float) (age * .2), 0, DUST, 1);
            }
        });
        if (c.soft()) for (int i = 0; i < 9; i++) {
            double q = i * TAU / 9 + seed;
            c.glow(round(at, q, r * (.4 + .05 * age), .25 + .01 * age), (float) (.4 + .03 * age), DUST, part(1 - age / 22) * .3F, at.y);
        }
    }

    // ------------------------------------------------------------------
    // The light
    // ------------------------------------------------------------------

    /** Over the floor and in the air, and on whatever it stops at. */
    private static void beam(Canvas c, Frame f) {
        Light light = f.light;
        if (!c.glow() || f.rays.isEmpty()) return;
        double held = f.him.holds() ? 1 : 0, from = held > 0 ? .4 : 1.6, high = held > 0 ? HELD_HIGH : LENS;
        // (Drawn in on one of them, it is brighter; and with somebody's leaves on the glass there are only specks of it.)
        double k = light.power() * (1 + .35 * (1 - Math.min(1, light.half() / HALF)));
        slice(c, light.from(), f.rays, from, high, k, WARM);
        if (f.him.cover() == 1) for (int i = 0; i < 7; i++) {
            Ray r = f.rays.get(Math.min(f.rays.size() - 1, (int) ((i + .5) / 7 * f.rays.size())));
            c.line(light.from().add(0, high, 0), round(light.from(), r.way, r.far, .1), .12F, mix(LIGHT, LEAF, .5F), .5F, .3F);
        }
        // It goes on out over the land, where there is glass.
        Ray mid = f.rays.get(f.rays.size() / 2);
        Vec3 out = round(light.from(), mid.way, mid.far, SIGHT), past = round(light.from(), mid.way, mid.far + .3, SIGHT);
        if (flat(out, f.foot) < WALL - 1 || !c.level.getBlockState(BlockPos.containing(past)).is(Tags.Blocks.GLASS_PANES) && !c.level.getBlockState(BlockPos.containing(past)).is(Tags.Blocks.GLASS_BLOCKS)) return;
        abroad(c, f.foot.add(0, high, 0), mid.way, k * (f.act == KeeperAct.HOME ? 1.5 : 1));
    }
    /** The lamp's light out in the night, as anybody out there sees it. */
    static void abroad(Canvas c, Vec3 lamp, double way, double k) {
        Vec3 side = polar(way + Math.PI / 2, 1);
        for (int i = 0; i < 6; i++) {
            double q0 = -1 + i / 3., q1 = q0 + 1 / 3., e0 = 1 - Math.abs(q0), e1 = 1 - Math.abs(q1);
            Vec3 a = round(lamp, way, WALL + .4, 0), b = round(lamp, way, 100, -9);
            quad(c, a.add(side.scale(2.6 * q0)), a.add(side.scale(2.6 * q1)), b.add(side.scale(17 * q1)), b.add(side.scale(17 * q0)), WARM, .22 * k * e0, .22 * k * e1, 0, 0);
            quad(c, a.add(0, 1.5 * q0, 0), a.add(0, 1.5 * q1, 0), b.add(0, 11 * q1, 0), b.add(0, 11 * q0, 0), WARM, .22 * k * e0, .22 * k * e1, 0, 0);
        }
        double far = c.camera().distanceTo(lamp);
        if (far > 30) {
            // Looked at from out there it is a star, and for a moment as it comes round it is all there is.
            Vec3 to = c.camera().subtract(lamp);
            float at = part(1 - Math.abs(wrap(Math.atan2(to.z, to.x) - way)) / .32);
            c.glow(lamp, (float) (3 + far * .02 * (1 + 5 * at * at)), LIGHT, (float) k * (.45F + .5F * at));
        }
    }
    private static void slice(Canvas c, Vec3 from, List<Ray> rays, double start, double high, double k, float[] col) {
        for (int i = 0; i + 1 < rays.size(); i++) {
            Ray a = rays.get(i), b = rays.get(i + 1);
            double e0 = a.edge * k, e1 = b.edge * k, s0 = Math.min(start, a.far), s1 = Math.min(start, b.far);
            quad(c, round(from, a.way, s0, .04), round(from, b.way, s1, .04), round(from, b.way, b.far, .04), round(from, a.way, a.far, .04), col, .5 * e0, .5 * e1, .36 * e1, .36 * e0);
            // In the air: a sheet from the lens to the floor's far edge, and a few standing ones, so it has a thickness from anywhere.
            quad(c, round(from, a.way, s0, high), round(from, b.way, s1, high), round(from, b.way, b.far, 1.5 + .06 * b.far), round(from, a.way, a.far, 1.5 + .06 * a.far), col, .11 * e0, .11 * e1, .06 * e1, .06 * e0);
            if (i % 4 == 0) quad(c, round(from, a.way, s0 * .7, high - .7), round(from, a.way, a.far, .1), round(from, a.way, a.far, 2.9 + .05 * a.far), round(from, a.way, s0 * .7, high + .5), col, .05 * e0, .035 * e0, .02 * e0, .05 * e0);
            // On the wall it stops at; whoever it stops at is lit by it themselves ({@link #on}).
            if (a.wall && b.wall && Math.abs(a.far - b.far) < 1) quad(c, round(from, a.way, a.far - .04, 0), round(from, b.way, b.far - .04, 0), round(from, b.way, b.far - .04, 3), round(from, a.way, a.far - .04, 3), col, .32 * e0, .32 * e1, .08 * e1, .08 * e0);
        }
    }

    /** Where the lens is, how big it is there, and how much light is in it. */
    private static void lens(Canvas c, Frame f) {
        KeeperEntity him = f.him;
        float partial = c.partial();
        double k = f.light.power(), small = Math.max(him.sureness(partial), f.act.reaches() || f.act == KeeperAct.PULL ? 1 : 0), way = f.light.angle(), size = 1;
        Vec3 at = f.foot.add(0, LENS, 0);
        if (f.act == KeeperAct.DOWN) {
            // Beside him, on the boards.
            at = f.at.add(.4, 1.55 * HELD, 1.15); size = HELD; way = 0;
        } else if (him.holds()) {
            Vec3 arm = him.lens(partial);
            double took = f.act == KeeperAct.TAKES ? smooth(LIFTS, LIFTS + 30, f.t) : 1, up = f.act == KeeperAct.TAKES ? smooth(LIFTS, LIFTS + 14, f.t) * (1 - smooth(LIFTS + 14, LIFTS + 30, f.t)) : 0;
            size = lerp(took, 1, HELD);
            at = at.lerp(arm.add(0, f.act == KeeperAct.BURN ? .15 : 0, 0), took).add(0, .9 * up, 0);
        }
        glass(c, at, way, k, small, size, him.cover());
        if (him.cover() > 0) cover(c, at, size, him.cover(), him.holds() ? null : f.foot);
    }
    /** Rings of glass round a flame. While he has it, it is his eye: something in it turns, and narrows when it has found you. */
    static void glass(Canvas c, Vec3 at, double way, double k, double small, double s, float cover) {
        float f = (float) s;
        if (c.solid()) under(c, .3 + .5 * k, () -> {
            for (double[] ring : new double[][] {{-1.5, 1.05}, {1.5, .95}, {.78, 1.3}, {-.78, 1.3}}) for (int i = 0; i < 12; i++) {
                double q = i * Math.PI / 6 + way;
                c.box(round(at, q, ring[1] * s, ring[0] * s), .09F * f, .05F * f, (float) (.3 * ring[1] * s), (float) -q, 0, 0, i % 3 == 0 ? BRASS_DARK : BRASS, 1);
            }
            for (int i = 0; i < 4; i++) { double q = way + Math.PI / 4 + i * Math.PI / 2; limb(c, round(at, q, 1.0 * s, -1.5 * s), round(at, q, 1.42 * s, 0), .04F * f, .04F * f, BRASS_DARK, BRASS_DARK); limb(c, round(at, q, 1.42 * s, 0), round(at, q, .95 * s, 1.5 * s), .04F * f, .04F * f, BRASS_DARK, BRASS_DARK); }
        });
        double[][] bands = {{-1.45, .95, -.85, 1.25}, {-.75, 1.28, 0, 1.42}, {0, 1.42, .75, 1.28}, {.85, 1.25, 1.45, .95}};
        float[] tint = mix(PANE, LIGHT, (float) (.7 * k));
        for (double[] b : bands) for (int i = 0; i < 16; i++) {
            double q0 = i * Math.PI / 8 + way, q1 = q0 + Math.PI / 8, g = .6 + .4 * hash(3, i);
            Vec3 p0 = round(at, q0, b[1] * s, b[0] * s), p1 = round(at, q1, b[1] * s, b[0] * s), p2 = round(at, q1, b[3] * s, b[2] * s), p3 = round(at, q0, b[3] * s, b[2] * s);
            if (c.soft()) quad(c, p0, p1, p2, p3, tint, .3 * g, .3, .22 * g, .22);
            if (c.glow()) quad(c, p0, p1, p2, p3, tint, .04 + .13 * k * g, .04 + .1 * k, .03 + .07 * k * g, .03 + .08 * k);
        }
        Vec3 front = polar(way, 1), eye = at.add(front.scale(1.46 * s));
        float r = .62F * f;
        if (c.glow()) {
            c.glow(at, 3.1F * f, WARM, (float) (.3 * k * (.92 + .08 * Math.sin(c.time() * .9))));
            c.glow(at, .8F * f, LIGHT, (float) (.7 * k));
            c.ring(eye, front, r * 1.05F, .12F * f, 0, TAU, VIOLET, (float) (.7 * k));
        }
        if (c.soft() && k > .02) {
            float wide = (float) (r * lerp(small, .62, .2));
            c.disc(eye.add(front.scale(.03)), front, wide * 1.4F, VIOLET, (float) (.7 * k), 0);
            c.disc(eye.add(front.scale(.05)), front, wide, DARK, (float) k, (float) (.9 * k));
        }
    }
    /** Leaves over the glass (1), or rust in the foot of it, or on it (2). */
    private static void cover(Canvas c, Vec3 at, double s, float how, @Nullable Vec3 foot) {
        if (!c.solid()) return;
        under(c, .7, () -> {
            if (how == 1) {
                for (int i = 0; i < 90; i++) {
                    double q = hash(6, i) * TAU, y = -1.45 + 2.9 * hash(7, i), r = 1.02 + .42 * Math.sin((y + 1.5) / 3 * Math.PI);
                    float k = .7F + .6F * hash(9, i);
                    c.box(round(at, q, (r + .08) * s, y * s), .03F, (float) (.2 * s), (float) (.17 * s), (float) -q, 0, hash(8, i) * 2, new float[] {LEAF[0] * k, LEAF[1] * k, LEAF[2] * k}, 1);
                }
                for (int i = 0; i < 5; i++) {
                    Vec3 a = round(at, i * 1.25, 1.5 * s, -LENS * s);
                    for (int j = 1; j <= 8; j++) { Vec3 b = round(at, i * 1.25 + j * .16, (1.06 + .42 * Math.sin(Math.min(1, j / 8.) * Math.PI)) * s, (-1.65 + j * .38) * s); limb(c, a, b, .05F, .05F, STEM, STEM); a = b; }
                }
            } else for (int i = 0; i < 70; i++) {
                double q = hash(16, i) * TAU, y = foot == null ? -1.4 + 2.8 * hash(17, i) : -1.9 + .7 * hash(17, i), r = foot == null ? 1.02 + .42 * Math.sin((y + 1.5) / 3 * Math.PI) : 1.05;
                float k = .6F + .7F * hash(19, i), size = (float) ((.07 + .13 * hash(18, i)) * s);
                c.box(round(at, q, r * s, y * s), .05F, size, size, (float) -q, 0, hash(18, i), new float[] {RUST[0] * k, RUST[1] * k, RUST[2] * k}, 1);
            }
        });
    }

    // ------------------------------------------------------------------
    // What he does through it
    // ------------------------------------------------------------------

    private static void does(Canvas c, Frame f) {
        double t = f.t, now = c.now();
        Vec3 aim = f.him.aim();
        switch (f.act) {
            case REACH, CAUGHT, MISSED -> {
                double at = f.act == KeeperAct.REACH ? t : REACH_LANDS + t, end = REACH_LANDS + (f.act == KeeperAct.MISSED ? MISSED : CAUGHT);
                if (aim == null) break;
                if (f.act == KeeperAct.REACH) mark(c, aim, (t - RING) / (REACH_LANDS - RING), REACH);
                slit(c, f.hand().add(f.ahead().scale(.1)), f.ahead(), .62, smooth(RING, RING + 6, at) * (1 - smooth(end - 8, end - 2, at)));
                strike(c, aim, f.light.from(), at, RING, REACH_LANDS, end);
            }
            case ROUND -> round(c, f);
            case HOME -> { for (int i = 0; i < 2; i++) comer(c, f, angle(f.foot, aim == null ? f.at : aim), i, t, -1); }
            case GROPE -> {
                // What he was reaching through shuts, and whoever was on the light falls off it.
                double since = before == null ? 99 : now - before.at;
                if (before != null && before.act == KeeperAct.REACH && before.aim != null && before.t > RING && since < 9) {
                    Vec3 way = polar(angle(f.light.from(), before.aim), 1);
                    slit(c, before.aim.add(way.scale(-1.5)).add(0, 3.5, 0), way.add(0, -.7, 0), 1.25, 1 - since / 9);
                }
                if (before != null && before.act == KeeperAct.PULL && before.aim != null && since < 9) slit(c, before.aim.add(0, 1.75, 0).add(polar(angle(f.light.from(), before.aim), 1.1)), polar(angle(f.light.from(), before.aim), 1), 1.15, 1 - since / 9);
                if (before != null && before.act == KeeperAct.HOME && since < 30) for (int i = 0; i < 2; i++) comer(c, f, before.angle, i, before.t, since);
            }
            case PULL, STAMP -> hook(c, f, aim);
            case FACE -> face(c, f, aim);
            case BURN -> burning(c, f, aim);
            case SNUFF -> { if (c.glow()) c.glow(f.him.lens(c.partial()).add(0, .3, 0), 1.2F, FLAME, (float) (.8 * smooth(12, 22, t) * (1 - smooth(SNUFFS - 2, SNUFFS + 10, t)))); }
            case SWING -> swing(c, f);
            case STRIKE -> { if (aim != null) { mark(c, aim, t / STRIKE_LANDS, STRIKE); lands(c, aim, t - STRIKE_LANDS, STRIKE, VIOLET, 71); } }
            case BLIND -> { if (c.glow() && aim != null) blind(c, f, aim); }
            default -> { }
        }
        if (f.him.part() == 3 && f.act != KeeperAct.DOWN) shines(c, f);
    }

    /** His arm and his hook come out of the light over {@code at}, and down on it. */
    private static void strike(Canvas c, Vec3 at, Vec3 from, double t, double starts, double hit, double end) {
        double open = smooth(starts, starts + 7, t) * (1 - smooth(end - 8, end, t));
        if (open <= 0) return;
        Vec3 way = polar(angle(from, at), 1), top = at.add(way.scale(-1.5)).add(0, 3.5, 0);
        double down = Math.clamp((t - hit + 4) / 4, 0, 1), k = t < hit - 4 ? .12 * smooth(starts + 4, hit - 6, t) - .1 * smooth(hit - 12, hit - 4, t) : down * down * down * (1 - smooth(end - 16, end - 4, t));
        slit(c, top, way.add(0, -.7, 0), 1.25, open);
        if (open > .5 && c.solid()) under(c, .85, () -> {
            Vec3 hand = top.add(way.scale(.1)).lerp(at.add(way.scale(-.75)).add(0, 1.5, 0), k), dir = at.add(0, .35 - .3 * k, 0).subtract(hand).normalize();
            limb(c, top, hand, .19F, .16F, COAT, COAT_DARK);
            limb(c, top.lerp(hand, .75), hand.add(dir.scale(.12)), .12F, .1F, HIDE, HIDE_EDGE);
            for (int i = -1; i <= 1; i++) limb(c, hand, hand.add(dir.scale(.3)).add(way.cross(UP).scale(i * .09)), .035F, .025F, HIDE_EDGE, HIDE_EDGE);
            pole(c, hand.add(dir.scale(-.35)), dir, 1.9, 1.15F);
        });
        if (c.glow()) c.line(top, at, .7F, VIOLET, .22F * (float) open, .05F * (float) open);
        lands(c, at, t - hit, REACH, VIOLET, 31);
    }
    /** The lamp takes his pole round with it: the light goes first, and that is the warning. */
    private static void round(Canvas c, Frame f) {
        double age = f.him.age(c.partial()), k = smooth(8, 24, age) * (1 - smooth(ROUND_ENDS - 30, ROUND_ENDS - 22, age)), bar = f.light.angle() - BEHIND;
        if (k <= 0) return;
        double long_ = far(c.level, f.foot.add(0, POLE_HIGH - SIGHT, 0), bar, POLE_OUT, List.of());
        under(c, .75, () -> pole(c, round(f.foot, bar, lerp(k, 3, .4), POLE_HIGH), polar(bar, 1), Math.max(.2, (long_ - .9) * k), 1.15F));
        if (!sweeps(age) || !c.glow()) { if (age > SETS + OUT) lands(c, round(f.foot, bar, 1.2, .3), age - SETS - OUT, .6, WARM, 5); return; }
        double way = age < SETS + OUT ? -1 : 1;
        for (int i = 0; i < 9; i++) {
            double q = bar + way * .05 * i, q1 = q + way * .05, a = .4 * (1 - i / 9.), a1 = .4 * (1 - (i + 1) / 9.);
            quad(c, round(f.foot, q, 1.4, POLE_HIGH), round(f.foot, q, long_, POLE_HIGH), round(f.foot, q1, long_, POLE_HIGH), round(f.foot, q1, 1.4, POLE_HIGH), VIOLET, a * .4, a, a1, a1 * .4);
        }
        c.line(round(f.foot, bar, 1.4, .06), round(f.foot, bar, long_, .06), .35F, VIOLET, .35F, .5F);
    }
    /** One of them finding its way home by it: from far out up the light, or off it into the dark once it has been turned. */
    private static void comer(Canvas c, Frame f, double way, int i, double t, double falls) {
        double k = Math.clamp((t - COMES[i] + 74) / 74, 0, 1);
        if (k <= 0 || t > COMES[i] + 6 || c.soft() && k < .9) return;
        double r = lerp(k, 44, WALL - 1.6), off = (i - 1) * .06, high = r > WALL ? -(r - WALL) * .16 : 0;
        Vec3 at = round(f.foot, way + off, r, high - (falls > 0 ? .012 * falls * falls : 0)), side = polar(way + Math.PI / 2, 1), in = polar(way, -1);
        double step = falls >= 0 ? 0 : Math.sin(t * .5 + i * 2) * .5, tips = Math.max(0, falls) * .05;
        if (c.solid() && t < COMES[i]) under(c, .5, () -> {
            Vec3 hip = at.add(0, 1.5, 0), top = at.add(in.scale(.15 + tips)).add(0, 2.5 - tips * .4, 0), head = top.add(in.scale(.18 + tips * .4)).add(0, .3, 0);
            for (int s = -1; s <= 1; s += 2) {
                limb(c, hip.add(side.scale(s * .14)), at.add(side.scale(s * .16)).add(in.scale(step * s)), .08F, .06F, HIDE, HIDE_EDGE);
                limb(c, top.add(side.scale(s * .28)), hip.add(side.scale(s * .36)).add(in.scale(.5 * smooth(.6, 1, k) - step * s * .5)).add(0, falls > 0 ? .9 : .1, 0), .065F, .05F, HIDE, HIDE_EDGE);
            }
            limb(c, hip, top, .2F, .27F, HIDE_EDGE, HIDE);
            c.box(head, .15F, .17F, .15F, (float) -way, 0, 0, HIDE, 1);
        });
        if (c.glow()) for (int s = -1; s <= 1; s += 2) c.glow(at.add(in.scale(.45 + tips)).add(side.scale(s * .07)).add(0, 2.8 - tips * .4, 0), .12F, VIOLET_HOT, falls > 0 ? part(1 - falls / 30) : .9F);
        if (Math.abs(r - WALL) < 1.7 && falls < 0) slit(c, round(f.foot, way + off, WALL + .1, 1.35), polar(way, 1), 1.35, 1 - Math.abs(r - WALL) / 1.7);
    }
    /** The hook comes out of the light behind somebody, and has them through it to his feet. */
    private static void hook(Canvas c, Frame f, @Nullable Vec3 aim) {
        double t = f.t;
        boolean pulls = f.act == KeeperAct.PULL;
        Vec3 there = pulls ? aim : before != null && before.act == KeeperAct.PULL ? before.aim : null, ahead = f.ahead();
        double open = pulls ? smooth(4, 12, t) : 1 - smooth(4, THROUGH, t);
        slit(c, f.hand().add(ahead.scale(1.2)), ahead, .5, open);
        if (there != null) {
            Vec3 way = polar(angle(f.light.from(), there), 1), out = there.add(way.scale(1.1)).add(0, 1.75, 0);
            slit(c, out, way, 1.15, open);
            under(c, .8, () -> pole(c, out, way.scale(-1), Math.max(.12, lerp(smooth(10, HOOK - 6, pulls ? t : HOOK), .1, .8) - (pulls ? 0 : .7 * smooth(0, 6, t))), 1.1F));
            if (pulls && c.glow()) {
                float hum = .5F + .5F * (float) Math.sin(c.time() * 1.3);
                c.ring(there.add(0, .07, 0), (float) SLIPS, .08F, VIOLET_HOT, (.4F + .4F * hum) * (float) open);
                c.disc(there.add(0, .06, 0), UP, (float) (SLIPS * t / HOOK), VIOLET, .3F, .5F);
            }
        }
        if (open > .3 && c.solid()) under(c, .7, () -> limb(c, f.hand().add(ahead.scale(-1.3)), f.hand().add(ahead.scale(1.2)), .055F, .055F, BRASS, BRASS_DARK));
        if (pulls || aim == null) return;
        slit(c, aim.add(0, .9, 0).add(ahead.scale(.2)), ahead, .95, smooth(5, THROUGH, t) * (1 - smooth(THROUGH + 4, THROUGH + 12, t)));
        mark(c, aim, (t - THROUGH) / (STAMPS - THROUGH), STRIKE);
        lands(c, aim, t - STAMPS, STRIKE, VIOLET, 47);
    }
    /** The light has been sent back at him, and he can see what it sees. */
    private static void face(Canvas c, Frame f, @Nullable Vec3 aim) {
        if (aim == null || !c.glow()) return;
        double on = smooth(2, 14, f.t) * (1 - smooth(LOOKS_AT_HIMSELF - 8, LOOKS_AT_HIMSELF - 4, f.t)), out = flat(aim, f.at);
        if (f.t > LOOKS_AT_HIMSELF - 6) { lands(c, aim, f.t - LOOKS_AT_HIMSELF + 6, 1, LIGHT, 9); }
        if (on <= 0) return;
        double way = angle(aim, f.at);
        List<Ray> back = new ArrayList<>();
        for (int i = 0; i <= 18; i++) { double q = way - .17 + .34 * i / 18; back.add(new Ray(q, far(c.level, aim, q, Math.abs(wrap(q - way)) * out < .45 ? out : ACROSS, List.of()), (float) Math.sqrt(1 - Math.abs(i / 9. - 1)), false)); }
        slice(c, aim, back, .4, 1.6, on, LIGHT);
        c.glow(aim.add(0, 1.6, 0).add(polar(way, .3)), 1.8F, LIGHT, (float) (.8 * on));
        Vec3 head = KeeperRig.world(f.at, f.yaw, f.bones, Bone.HEAD, 0, 3, 6);
        c.glow(head, 1.1F, LIGHT, (float) (.45 * on));
    }
    /** All of it drawn in to one white point on the boards. */
    private static void burning(Canvas c, Frame f, @Nullable Vec3 aim) {
        if (aim == null) return;
        double now = c.now(), gap = Math.min(8, now - pointAt);
        if (gap > 0) { point = gap > 6 || point.distanceTo(aim) > 6 ? aim : point.lerp(aim, 1 - Math.exp(-.55 * gap)); pointAt = now; }
        if (!c.glow()) return;
        double k = smooth(BURN_STARTS - 16, BURN_STARTS, f.t) * (1 - smooth(BURN_STOPS, BURN_STOPS + 10, f.t));
        if (k <= 0) return;
        Vec3 from = f.him.lens(c.partial()).add(0, .15, 0);
        // On somebody who drinks it, it stops at them.
        Entity sun = null;
        for (Entity e : c.level.getEntities((Entity) null, new AABB(point, point).inflate(.9, 2, .9), e -> e instanceof Player)) sun = e;
        Vec3 at = point.add(0, .06, 0);
        for (double[] w : new double[][] {{.62, .3}, {.36, .42}, {.14, .8}}) c.line(from, at, (float) w[0], LIGHT, (float) (w[1] * k * .6), (float) (w[1] * k));
        c.glow(at.add(0, .05, 0), 1.7F, LIGHT, (float) (.9 * k));
        c.glow(at.add(0, .1, 0), 3.4F, FLAME, (float) (.4 * k));
        c.ring(at, (float) POINT * .7F, .16F, LIGHT, (float) k);
        if (sun != null) c.glow(sun.getPosition(c.partial()).add(0, 1.1, 0), 1.6F, GOLD, (float) (.4 * k));
    }
    /** What it has crossed goes on burning. */
    private static void trail(Canvas c, Active a, float t) {
        double k = Math.min(1, t / 4) * (1 - smooth(a.seed() - 30, a.seed(), t));
        if (k <= 0) return;
        Vec3 at = a.origin();
        int dice = (int) (at.x * 31 + at.z * 57);
        if (c.soft()) c.disc(at.add(0, .03, 0), UP, .75F, new float[] {.04F, .02F, .01F}, (float) (.8 * k), 0);
        if (!c.glow()) return;
        for (int i = 0; i < 3; i++) {
            double q = hash(dice, i) * TAU, high = (.6 + .5 * hash(dice, i + 9)) * k * (.8 + .2 * Math.sin(c.time() * .6 + i * 2 + dice));
            Vec3 on = round(at, q, .3 * hash(dice, i + 5), .02), e = polar(q + 1.2, .16);
            c.tri(on.add(e), on.subtract(e), on.add(.06 * Math.sin(c.time() * .3 + i), high, 0), FLAME, (float) (.85 * k), (float) (.85 * k), 0);
            e = polar(q + 2.8, .1);
            c.tri(on.add(e), on.subtract(e), on.add(0, high * .6, .04 * Math.sin(c.time() * .4 + i)), LIGHT, (float) (.6 * k), (float) (.6 * k), 0);
        }
        c.glow(at.add(0, .12, 0), .9F, EMBER, (float) (.45 * k));
    }
    /** The pole, right round himself. */
    private static void swing(Canvas c, Frame f) {
        mark(c, f.at, f.t / SWING_LANDS, SWING);
        if (!c.glow() || f.t < SWING_LANDS - 2 || f.t > SWING_LANDS + 16) return;
        double k = smooth(SWING_LANDS - 2, SWING_LANDS + 6, f.t), fades = 1 - smooth(SWING_LANDS + 5, SWING_LANDS + 16, f.t), lead = angle(f.yaw) + Math.PI / 2 - TAU * k;
        for (int i = 0; i < 40; i++) {
            double q = lead + TAU * k * i / 40, q1 = lead + TAU * k * (i + 1) / 40, a = .55 * fades * (1 - i / 44.);
            quad(c, round(f.at, q, 1.6, 1.2), round(f.at, q, SWING, .7), round(f.at, q1, SWING, .7), round(f.at, q1, 1.6, 1.2), VIOLET, a * .2, a, a, a * .2);
        }
    }
    /** All that light at once. */
    private static void blind(Canvas c, Frame f, Vec3 aim) {
        double t = f.t, all = smooth(0, 4, t) * (1 - smooth(24, 74, t));
        if (all <= 0) return;
        Vec3 from = aim.add(0, 1.2, 0);
        c.ring(aim.add(0, .2, 0), (float) (1 + 11 * smooth(0, 20, t)), .8F, GOLD, (float) (.7 * all));
        c.glow(from, (float) (3 + 4 * all), GOLD, (float) (.55 * all));
        for (int i = 0; i < 12; i++) {
            double q = i * TAU / 12 + c.time() * .01;
            Vec3 e = from.add(polar(q, 9)).add(0, 5 + 3 * Math.sin(i * 2), 0), s = polar(q + Math.PI / 2, .8);
            c.tri(from, e.add(s), e.subtract(s), GOLD, (float) (.4 * all), 0, 0);
        }
    }
    /** The only light left in the room is somebody: as far as they shine, with a shadow behind every post. Nobody shines: the red of the sky. */
    private static void shines(Canvas c, Frame f) {
        if (!c.glow()) return;
        double in = f.act == KeeperAct.SNUFF ? smooth(SNUFFS - 6, SNUFFS + 6, f.t) : 1;
        Entity sun = f.him.sun();
        if (sun == null) { c.disc(f.foot.add(0, .04, 0), UP, (float) WALL, SKY, (float) (.10 * in), (float) (.26 * in)); return; }
        Vec3 at = sun.getPosition(c.partial()), from = at.with(Direction.Axis.Y, f.foot.y);
        double r = f.him.shines();
        shone += (r - shone) * .12;
        if (shone < .1) return;
        int n = 72;
        List<Vec3> others = f.people.stream().filter(p -> p.distanceToSqr(at) > .3).toList();
        double[] far = new double[n + 1];
        for (int i = 0; i <= n; i++) far[i] = i == n ? far[0] : Math.min(shone, far(c.level, from, i * TAU / n, shone, others));
        for (int i = 0; i < n; i++) for (int j = 0; j < 4; j++) {
            double q0 = i * TAU / n, q1 = q0 + TAU / n, f0 = j / 4., f1 = (j + 1) / 4.;
            quad(c, round(from, q0, far[i] * f0, .05), round(from, q1, far[i + 1] * f0, .05), round(from, q1, far[i + 1] * f1, .05), round(from, q0, far[i] * f1, .05), GOLD, falls(far[i] * f0) * in, falls(far[i + 1] * f0) * in, falls(far[i + 1] * f1) * in, falls(far[i] * f1) * in);
        }
        c.glow(at.add(0, 1.1, 0), (float) (1.6 + .2 * shone), GOLD, (float) (.4 * in));
    }
    private static double shone;
    private static double falls(double r) { double k = Math.max(0, 1 - r / shone); return .55 * k * k + .06 * k; }
}
