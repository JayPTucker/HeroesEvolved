package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.entity.client.TrainMesh;
import com.jayptucker.heroesevolved.entity.client.TrainMesh.Stand;
import com.jayptucker.heroesevolved.reborn.NineFifteenGeometry;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import com.jayptucker.heroesevolved.signal.PassingPayload.Phase;
import com.jayptucker.heroesevolved.signal.SignalLever;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * What is drawn in the tunnel of the 9:14 besides whoever stands in its hall (docs/the-nine-fourteen.md). Light means there what it means
 * for a Redshift: teal is on its way, ember red is held back. The rails sing teal before the train's light comes down them; at red all of that stands
 * still and is red. The train itself is iron and wood ({@link TrainMesh}), lit by its own lamps, with its dust hanging round it.
 */
final class TunnelArt {
    static final float[] RED = rgb(0xFF3418), TEAL = rgb(0x1FE0CC), HOT = rgb(0xFF3FA6), WARM = rgb(0xFFDC98), IRON = rgb(0x3A3F46), IRON_DARK = rgb(0x22262B), STEEL = rgb(0x9AA2AB), BRASS = rgb(0xB58A45),
            ENAMEL = rgb(0xC4412D), CREAM = rgb(0xE8DCB8), DUST = rgb(0xCDB79A);
    private static final Vec3 UP = new Vec3(0, 1, 0), WEST = new Vec3(-1, 0, 0);
    /** The vehicles' middles, that far behind its nose. */
    static final double[] BEHIND = {4.3, 13.2, 22.6, 32};

    private TunnelArt() {}

    static boolean live() { return corner() != null; }

    /** The tunnel's own cell 0,0,0 in the world this client is in, if whoever looks is in or by it. */
    static @Nullable Vec3 corner() {
        Minecraft mc = Minecraft.getInstance();
        BlockPos at = mc.level == null ? null : Sealed.origin(mc.level, Tunnel.NAME);
        if (at == null) return null;
        Vec3 corner = Vec3.atLowerCornerOf(at).subtract(MOUTH, GROUND, CZ), eye = mc.gameRenderer.getMainCamera().getPosition().subtract(corner);
        return eye.x < MOUTH - 40 || eye.x > LONG + 10 || eye.y < -6 || eye.y > HIGH + 14 || Math.abs(eye.z - MZ) > 44 ? null : corner;
    }

    static void drawLive(Canvas c) {
        Vec3 corner = corner();
        if (corner == null) return;
        for (SignalLever l : SignalLever.client()) if (l.distanceToSqr(c.camera()) < 70 * 70) lever(c, l);
        passing(c, corner);
        double x = c.camera().x - corner.x;
        if (x > LINE_END) hangs(c, corner);
        if (x < MOUTH + 34) comesOut(c, corner);
    }

    // ------------------------------------------------------------------ the light of it, going by

    private static void passing(Canvas c, Vec3 corner) {
        PassingPayload p = PassingPayload.now();
        double now = c.now();
        float red = PassingPayload.red(now);
        if (p.phase() == Phase.QUIET) return;
        double age = PassingPayload.age(now), nose = PassingPayload.nose(now);
        boolean runs = p.phase() == Phase.RUNS;
        float k = runs ? 1 : (float) smooth(0, p.sings() * .8F, (float) age), gone = runs ? 1 - smooth(gone(p.hall()) - 6, gone(p.hall()), (float) age) : 1;
        float[] col = mix(TEAL, RED, red);
        double west = p.hall() ? HALL : 16;
        for (int n = 0; n < 2; n++) {
            if ((p.lines() >> n & 1) == 0) continue;
            boolean lit = (p.lit() >> n & 1) != 0;
            // The rails: light runs along them, thicker and thicker, on the line it will take.
            if (c.glow()) TrainMesh.sing(n, col, k * gone * (.75F + .25F * sin((float) age * (1 - red) * (.5F + k))));
            double z = lineZ(n), from = p.hall() ? HALL_WAITS + 4 : LINE_END;
            bed(c, corner, west, runs ? Math.min(from, nose) : from, z, col, k * gone, p.hall() ? .16F : .24F, (float) age * (1 - red));
            if (lit) train(c, corner, nose, z, k * gone, red, runs);
        }
    }
    /** Light over the bed of a line, brighter the nearer to where it comes from, with bars of it running on ahead. */
    private static void bed(Canvas c, Vec3 corner, double x0, double x1, double z, float[] col, float k, float strength, float run) {
        if (!c.soft() && !c.glow() || k <= .01F || x1 - x0 < 1) return;
        double y = FEET + .17;
        if (c.soft()) {
            quad(c, corner, x0, x1, z - TRAIN, z + TRAIN, y, col, .10F * k, strength * 1.5F * k);
            return;
        }
        for (int side = -1; side <= 1; side += 2) quad(c, corner, x0, x1, z + side * RAIL - .13, z + side * RAIL + .13, y + .02, col, .25F * k, .8F * k);
        for (int i = 0; i < 6; i++) {
            double u = (i / 6. + run * .045) % 1, x = x1 - (x1 - x0) * u * u;
            for (int side = -1; side <= 1; side += 2) c.glow(corner.add(x, y + .1, z + side * RAIL), .55F, col, (float) (.8 * k * sin((float) (u * PI))));
        }
    }
    private static void quad(Canvas c, Vec3 corner, double x0, double x1, double z0, double z1, double y, float[] col, float a0, float a1) {
        Vec3 a = corner.add(x0, y, z0), b = corner.add(x1, y, z0), d = corner.add(x1, y, z1), e = corner.add(x0, y, z1);
        c.tri(a, b, d, col, a0, a1, a1);
        c.tri(a, d, e, col, a0, a1, a0);
    }
    /** All of it, in nothing but light: pressed teal in front and drawn out red behind. Before it is let go only its lamps are seen, and the air bunched up in front of them. */
    static void train(Canvas c, Vec3 corner, double nose, double z, float k, float red, boolean runs) {
        Vec3 front = corner.add(nose, FEET, z);
        if (c.solid() && runs) for (int i = 0; i < 4; i++) {
            float behind = i / 3F;
            TrainMesh.ghost(Stand.level(front.add(BEHIND[i], .15, 0), WEST), i == 0, mix(mix(TEAL, RED, red), RED, smooth(0, 1, behind)), (.62F - .16F * behind) * k);
        }
        float[] col = mix(TEAL, RED, red), lamps = mix(WARM, RED, red * .7F);
        if (c.soft()) {
            Vec3 at = front.add(-.4, 1.9, 0);
            Radiance.lamp(c, at, runs ? 15 : 9, mix(WARM, col, .45F), (runs ? 1.1F : .7F) * k, runs, 0, 9);
            Radiance.glow(c, at, runs ? 5.2F : 3.4F, col, .34F * k, .1F, .1F, 11);
            for (int side = -1; side <= 1; side += 2) Radiance.glow(c, front.add(-.1, 1.75, side * .94), 1.1F, lamps, .8F * k, .5F, 0, 12 + side);
            Radiance.glow(c, front.add(.2, 3.7, 0), 1.3F, lamps, .85F * k, .5F, 0, 15);
            return;
        }
        if (!c.glow()) return;
        // The air in front of it, bunched up: closer together the harder it is held.
        for (int i = 0; i < 4; i++) c.ring(front.add(-.7 - i * (.95 - .6 * red), 2, 0), WEST, 1.5F + .12F * i, .1F + .05F * red, 0, TWO_PI, col, (.5F - .1F * i) * k * (1 + .4F * red));
        if (!runs) return;
        for (int i = 0; i < 14; i++) {
            double u = hash(7, i) * LIGHT_LONG, h = .4 + 3.4 * hash(8, i), side = hash(9, i) > .5 ? 1.5 : -1.5;
            c.line(front.add(u, h, side), front.add(u + 2.5 + 3 * hash(10, i), h, side), .05F, mix(col, RED, (float) (u / LIGHT_LONG)), .7F * k, 0);
        }
    }

    // ------------------------------------------------------------------ the crash, held

    private static void hangs(Canvas c, Vec3 corner) {
        TrainPayload train = TrainPayload.now();
        if (train.hang() != TrainPayload.Hang.HELD) return;
        Stand[] cars = new Stand[CARS.size()];
        for (int i = 0; i < cars.length; i++) cars[i] = TrainMesh.car(c.level, corner, i, c.partial());
        Vec3 eye = c.camera();
        chalk(c, corner);
        if (c.soft()) {
            // Its lamps, burning as they were: ahead of the engine into the hall, and out of every window.
            Vec3 lamp = cars[0].point(4.2, 3.7, 0);
            Radiance.glow(c, lamp, 1.7F, WARM, .8F, .5F, .05F, 21);
            for (int side = -1; side <= 1; side += 2) Radiance.glow(c, cars[0].point(3.95, 1.72, side * .94), 1.1F, WARM, .7F, .5F, 0, 23 + side);
            Radiance.lamp(c, cars[0].point(5.4, 2.6, 0), 13, WARM, .75F, true, 0, 25);
            for (int i = 1; i < cars.length; i++) for (int b = 0; b < 5; b++) {
                Vec3 at = cars[i].point((b - 2) * 1.82, 3.4, 0);
                if (at.distanceToSqr(eye) < 34 * 34) Radiance.glow(c, at, 1.5F, WARM, .32F, .25F, .05F, 30 + i * 5 + b);
            }
            for (int i = 1; i < cars.length; i++) if (cars[i].at().distanceToSqr(eye) < 26 * 26) Radiance.lamp(c, cars[i].point(0, 2.6, 0), 9, WARM, .55F, false, 0, 50 + i);
        }
        if (!c.glow()) return;
        // The lamplight that is on its way out of the windows: a little of it hangs in each.
        for (int i = 1; i < cars.length; i++) if (cars[i].at().distanceToSqr(eye) < 40 * 40) for (int side = -1; side <= 1; side += 2) for (int b = 0; b < 5; b++) for (double[] w : WINDOWS) {
            double x = (b - 2) * 1.825, z = side * 1.36;
            Vec3 lo0 = cars[i].point(x + w[0], 2.71, z), lo1 = cars[i].point(x + w[1], 2.71, z), hi0 = cars[i].point(x + w[0], 3.59, z), hi1 = cars[i].point(x + w[1], 3.59, z);
            c.tri(lo0, lo1, hi1, WARM, .1F, .1F, .26F);
            c.tri(lo0, hi1, hi0, WARM, .1F, .26F, .26F);
            Vec3 out0 = cars[i].point(x + w[0] - .12, 1.2, side * 3.3), out1 = cars[i].point(x + w[1] + .12, 1.2, side * 3.3);
            c.tri(hi0, hi1, out1, WARM, .1F, .1F, 0);
            c.tri(hi0, out1, out0, WARM, .1F, 0, 0);
        }
        // The dust of it, which hasn't fallen either: every grain where it was, and only the light on it alive.
        for (int i = 0; i < 150; i++) {
            Vec3 at = corner.add(FALL - 6 + 40 * hash(61, i) * hash(62, i) + 2, FEET + .4 + 8.5 * hash(63, i), MZ + (hash(64, i) - .5) * 13);
            if (at.distanceToSqr(eye) > 22 * 22) continue;
            c.glow(at, .035F + .05F * hash(65, i), DUST, .5F * (.6F + .4F * sin(c.time() * .05F + i)));
        }
        // Sparks, off the engine's wheels: struck, and not gone out.
        for (int i = 0; i < 34; i++) {
            Vec3 from = cars[0].point(1.5 - 5 * hash(71, i), .1, hash(72, i) > .5 ? 1 : -1), way = new Vec3(.3 + 1.6 * hash(73, i), .2 + 1.2 * hash(74, i), (hash(75, i) - .5) * 1.6).scale(.3 + 1.3 * hash(76, i)), at = from.add(way);
            c.line(at, at.add(way.scale(.16)), .035F, mix(rgb(0xFFB04A), RED, hash(77, i)), .9F, .1F);
        }
    }

    // ------------------------------------------------------------------ what came out of the mouth of it (reborn/NineFifteen)

    /** How long what is thrown out of it is in the air, and how many pieces that is. */
    private static final float FALLS = 26;
    private static final int BRICKS = 84;
    /** The film's dust and light; and what lies in the mouth of it from then on, for good. */
    private static void comesOut(Canvas c, Vec3 corner) {
        float t = NineFifteenFilm.t(c.partial());
        boolean film = t >= 0;
        if (!film && TrainPayload.now().hang() != TrainPayload.Hang.ARRIVED) return;
        float since = film ? t - NineFifteenGeometry.BOOM : 1000;
        if (c.solid() && since > 0) for (int i = 0; i < BRICKS; i++) brick(c, corner, i, since);
        // On the arm's own glass: red, until it drops.
        float clear = film ? smooth(NineFifteenGeometry.DROPS + 1, NineFifteenGeometry.DROPS + 6, t) : 1;
        float[] says = mix(RED, TEAL, clear);
        Vec3 pin = NineFifteenGeometry.at(corner, NineFifteenGeometry.PIN[0] + .2, NineFifteenGeometry.PIN[1] + .1, NineFifteenGeometry.PIN[2] + .22);
        if (since > FALLS) {
            if (c.soft()) { Radiance.glow(c, pin, 1.1F, says, .75F, .5F, 0, 90); Radiance.lamp(c, pin.add(-.5, .2, .4), 6, says, .6F, false, 0, 91); }
            if (c.glow()) c.glow(pin, .16F, mix(says, new float[] {1, 1, 1}, .5F), .9F);
        }
        if (!film) return;
        Vec3 deep = NineFifteenGeometry.at(corner, -7, 2.1, 0);
        // A red light a long way in; all of it at once; and nothing but dust, with the evening in it.
        float held = (1 - smooth(-6, 0, since)) * smooth(4, 30, t) * (.85F + .15F * sin(t * .5F)), all = smooth(-2, 0, since) * (1 - smooth(0, 14, since));
        if (c.soft()) {
            if (held > .01F) { Radiance.glow(c, NineFifteenGeometry.at(corner, -14, 2, 0), 5, RED, .5F * held, .25F, .1F, 92); Radiance.lamp(c, NineFifteenGeometry.at(corner, -11, 2.2, 0), 12, RED, .8F * held, true, 0, 93); }
            if (all > .01F) { Radiance.glow(c, deep, 11, HOT, .95F * all, .6F, .1F, 94); Radiance.lamp(c, deep.add(-2, 1, 0), 22, mix(HOT, WARM, .4F), 1.6F * all, false, 0, 95); }
        }
        // The evening, straight in at them.
        if (c.soft()) Radiance.lamp(c, NineFifteenGeometry.at(corner, 8.5, 3.6, -1.5), 15, WARM, .7F * smooth(20, 90, since), true, 0, 96);
        if (since < 2) return;
        // It rolls out along the ground, higher as it goes, and thins from the front of it, until there is only what is between them and the dark.
        float[] lit = mix(DUST, WARM, .35F);
        if (!c.solid() && !c.glow()) for (int i = 0; i < 96; i++) {
            float a = since - 2 - 34 * hash(111, i);
            if (a < 0) continue;
            float k = smooth(0, 9, a) * (1 - smooth(50 + 60 * hash(113, i), 110 + 80 * hash(113, i), since));
            if (k <= .01F) continue;
            double out = -7 + 14.5 * hash(112, i) * (1 - Math.exp(-a * (.045 + .03 * hash(116, i)))) + .006 * a, aside = (hash(115, i) - .5) * (9 + .35 * Math.max(0, out));
            float r = 1.1F + 1.3F * hash(117, i) + .012F * a, high = .4F + 4.4F * hash(114, i) * hash(118, i) + .005F * a;
            // (Nobody's face has a billow through it: what is out there already is thinner.)
            Vec3 at = NineFifteenGeometry.at(corner, out, high, aside);
            // (Nor has the lens: from inside one there is nothing but its folds.)
            k *= smooth(r * 1.1F, r * 1.1F + 2.6F, (float) at.distanceTo(c.camera()));
            if (k > .01F) c.cloud(at, r, r * .78F, r, i % 7, i + a * .012F, k * (out > 2 ? .22F : .38F), Shades.smoke(c, mix(DUST, lit, hash(119, i)), 0));
        }
        if (c.glow()) for (int i = 0; i < 90; i++) {
            float a = since - 14 - 50 * hash(121, i);
            if (a < 0) continue;
            Vec3 at = NineFifteenGeometry.at(corner, -2 + 9.5 * hash(122, i) + .004 * a, .3 + 3.6 * hash(123, i) + .12 * sin(a * .05F + i), (hash(124, i) - .5) * 8 + .1 * sin(a * .04F + 2 * i));
            c.glow(at, .02F + .025F * hash(125, i), WARM, .55F * smooth(0, 12, a) * (.5F + .5F * sin(a * .11F + i)));
        }
    }
    /** One piece of the arch and of him: it comes out of the dark in a curve, and lies where it fell, most of it in a heap by the north wall. */
    private static void brick(Canvas c, Vec3 corner, int i, float since) {
        boolean heap = i < BRICKS * 3 / 5;
        double pile = Math.sqrt(hash(131, i)), turn = hash(132, i) * TWO_PI;
        double out = heap ? -1.5 + 1.5 * pile * cos((float) turn) : -3 + 6.5 * hash(131, i), aside = heap ? 4.5 + .85 * pile * sin((float) turn) : (hash(132, i) > .5 ? 1 : -1) * (3.5 + 1.8 * hash(134, i));
        float big = .13F + .13F * hash(133, i), lies = heap ? (float) (1.5 * (1 - pile) * hash(135, i)) + big * .8F : big * .7F;
        float k = clamp((since - 3 - 5 * hash(136, i)) / (FALLS * (.55F + .4F * hash(137, i))), 0, 1);
        if (k <= 0) return;
        Vec3 from = NineFifteenGeometry.at(corner, -9, 1.6, aside * .3), to = NineFifteenGeometry.at(corner, out, lies, aside), at = from.lerp(to, k).add(0, 4 * (1.1 + 1.6 * hash(138, i)) * k * (1 - k), 0);
        if (at.distanceToSqr(c.camera()) > 40 * 40) return;
        float spins = (1 - k) * (6 + 8 * hash(139, i));
        c.block((i % 4 == 0 ? Blocks.STONE_BRICKS : i % 7 == 0 ? Blocks.COBBLESTONE : Blocks.BRICKS).defaultBlockState(), at, big * 1.25F, big * .75F, big, (float) turn + spins, (heap ? .5F : .16F) * (hash(140, i) - .5F) + spins, (heap ? .5F : .16F) * (hash(141, i) - .5F));
    }

    /** The windows of one compartment, from its middle: a door's between two narrow ones. */
    private static final double[][] WINDOWS = {{-.72, -.36}, {-.24, .24}, {.4, .76}};

    /** A stroke of chalk for every night he came, in fives. They stop half way along a row. */
    private static void chalk(Canvas c, Vec3 corner) {
        Vec3 slate = corner.add(159, FEET + 1, CZ - 8 + .012);
        if (!c.solid() || slate.distanceToSqr(c.camera()) > 30 * 30) return;
        for (int i = 0; i < NIGHTS; i++) {
            int row = i / 40, n = i % 40, five = n / 5, in = n % 5;
            double x = .2 + five * .345, y = 1.76 - row * .3;
            float shake = .02F * (hash(91, i) - .5F), k = .78F + .2F * hash(92, i);
            float[] chalk = {.9F * k, .88F * k, .82F * k};
            if (in < 4) stroke(c, slate, x + in * .055 + shake, y, x + in * .055 - shake * 1.5, y - .2, chalk);
            else stroke(c, slate, x - .05, y - .15 + shake, x + .22, y - .05 - shake, chalk);
        }
    }
    private static final int NIGHTS = 183;
    private static void stroke(Canvas c, Vec3 on, double x0, double y0, double x1, double y1, float[] col) {
        double l = Math.hypot(x1 - x0, y1 - y0), px = -(y1 - y0) / l * .009, py = (x1 - x0) / l * .009;
        Vec3 a = on.add(x0 - px, y0 - py, 0), b = on.add(x0 + px, y0 + py, 0), d = on.add(x1 + px, y1 + py, 0), e = on.add(x1 - px, y1 - py, 0);
        c.tri(a, b, d, col, 1, 1, 1);
        c.tri(a, d, e, col, 1, 1, 1);
    }

    // ------------------------------------------------------------------ the levers

    /** A railwayman's lever, as tall as he was: iron, a brass catch, an enamel plate, and a lamp on it that shows what it says. */
    private static void lever(Canvas c, SignalLever e) {
        Vec3 at = e.getPosition(c.partial());
        float over = lerp(c.partial(), e.drawnBefore, e.drawn), lean = (.42F - .84F * over);
        boolean points = e.kind() == SignalLever.Kind.POINTS;
        // It leans along the line: away from whoever stands at it, and towards them as it comes over.
        Vec3 foot = at.add(0, .28, 0), way = new Vec3(sin(lean), cos(lean), 0), top = foot.add(way.scale(1.35));
        if (c.solid()) {
            c.box(at.add(0, .06, 0), .52F, .06F, .3F, 0, 0, 0, IRON_DARK, 1);
            for (int s = -1; s <= 1; s += 2) c.box(at.add(0, .24, s * .13), .4F, .14F, .03F, 0, 0, 0, points ? ENAMEL : IRON, 1);
            c.box(foot.add(way.scale(.62)), .045F, .72F, .045F, 0, 0, -lean, STEEL, 1);
            c.box(top, .06F, .16F, .06F, 0, 0, -lean, BRASS, 1);
            c.box(foot.add(way.scale(.98)).add(-.08, 0, 0), .02F, .22F, .035F, 0, 0, -lean, BRASS, 1);
            c.box(at.add(.44, .62, 0), .03F, .5F, .03F, 0, 0, 0, IRON, 1);
            c.box(at.add(.44, 1.05, 0), .02F, .16F, .2F, 0, 0, 0, CREAM, 1);
            c.box(at.add(.425, 1.05, 0), .02F, .045F, .17F, 0, 0, 0, ENAMEL, 1);
            c.box(at.add(.44, 1.3, 0), .1F, .1F, .1F, 0, 0, 0, IRON_DARK, 1);
        }
        float[] col = mix(TEAL, RED, smooth(.4F, .9F, over));
        Vec3 lamp = at.add(.44, 1.3, 0);
        if (c.soft()) { Radiance.glow(c, lamp, .5F + .5F * over, col, .5F + .4F * over, .4F, 0, 80 + e.index()); if (over > .5F) Radiance.lamp(c, lamp.add(0, .4, 0), 7, RED, .7F * over, false, 0, 81); }
        if (c.glow() && points && over > .01F && over < 1) c.ring(at.add(0, 1.95, 0), new Vec3(1, 0, 0), .24F, .05F, -PI / 2, -PI / 2 + TWO_PI * over, col, .9F);
    }
}
