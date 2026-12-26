package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.render.FlareSkyRenderer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.fbm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.noise;
import static com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.*;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.clamp;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.lerp;
import static net.minecraft.util.Mth.sin;
import static net.minecraft.util.Mth.sqrt;

/**
 * The sun as someone adrift in space sees it struck (endgame/hole/DriftGeometry; part of {@link DriftArt}). It is the sun
 * of the sky they know: square, a burning block, pale and calm (round where a shader pack draws a round one, the question
 * {@code render/FlareSkyRenderer} asks). The beam of the twenty powers, braided round a white heart, goes by close enough to
 * touch and narrows away to it, and from the blow on it is <b>the solar flare's sun in its first phase</b> (the user,
 * December 21, 2026): the same deep gold with a pale core, the same glow, twelve rays and loops, a little swollen
 * ({@link FlareGeometry#sunScale}), and the same wave of energy sweeping out of both its sides ({@link FlareSkyRenderer#wave}, the
 * sky's own). And <b>it stays hurt</b>: a corner blown out of it, black at the rim and white-hot inside, cracks across its
 * face with the powers' colours in them, pieces of it thrown out, fire bleeding from the hole. A small blue Earth lies in the
 * wave's way.
 */
final class DriftSunArt {
    private static final float[] CORE = rgb(0xFFF2C4), HOT = rgb(0xFFBE38), ORANGE = rgb(0xFF6D14), DEEP = rgb(0xA81F08), CHAR = rgb(0x1C0603), SCORCH = rgb(0x5A1606),
            GOLD = rgb(0xFFB040), WHITE = rgb(0xFFFFFF),
            SEA = rgb(0x1A4A8E), LAND = rgb(0x3F6E34), DESERT = rgb(0xA88C5A), ICE = rgb(0xE8F0F6), AIR = rgb(0x6FAEFF), NIGHT = rgb(0x0A1020), CITY = rgb(0xFFC76A);
    /**
     * Its core and edge: calm, as vanilla's; and in the flare's first phase, FlareSkyRenderer's sun without heat, a shade
     * deeper: this near and on black, the sky's own numbers came out peach.
     */
    private static final float[] CALM_CORE = {1, 1, .86F}, CALM_EDGE = {1, .87F, .36F}, FLARE_CORE = {1, .97F, .66F}, FLARE_EDGE = {1, .58F, .13F};
    static final int GIFTS = 20;
    /** How far it is turned from facing them (degrees): enough to see it is a body, its struck corner's two sides showing. */
    private static final float TURNED_Y = 13, TURNED_X = 9;
    private static final Vec3 AX, AY, AZ;
    static {
        double a = Math.toRadians(TURNED_Y), b = Math.toRadians(TURNED_X);
        Vec3 toward = SUN.reverse(), z = toward.scale(Math.cos(a)).add(RIGHT.scale(Math.sin(a)));
        AX = RIGHT.scale(Math.cos(a)).subtract(toward.scale(Math.sin(a)));
        AY = UP.scale(Math.cos(b)).add(z.scale(Math.sin(b)));
        AZ = z.scale(Math.cos(b)).subtract(UP.scale(Math.sin(b)));
    }
    /** Where it is struck, in halves of it from its middle: near the corner the beam comes in over. And how far the hole reaches. */
    private static final float[] SQUARE_WOUND = {-.64F, .62F, 1}, ROUND_WOUND = {-.52F, .48F, .706F};
    private static final float HOLE = .58F;
    private static final int FINE = 84, DEEP_ROWS = 36;
    private static final float[][][] FACE = new float[121][121][3];
    private static final double[][][] AT = new double[121][121][3];

    private DriftSunArt() {}

    static float[] gift(int i) { return rgb(MimicColors.color(Math.floorMod(i, GIFTS))); }

    static boolean round() { return IrisLink.roundSun(); }

    private static float[] struckAt() { return round() ? ROUND_WOUND : SQUARE_WOUND; }

    /** Half its width: swollen to the flare's first phase by the blow, with a jolt. */
    private static float half(float t) {
        float after = t - HIT;
        return SUN_SIZE * lerp(smooth(0, 14, after), 1, FlareGeometry.sunScale(0)) * (after < 0 ? 1 : 1 + .07F * (float) Math.exp(-after / 5));
    }

    /** How far into the flare's first phase it is, 0 to 1. */
    private static float flaring(float t) { return smooth(HIT, HIT + 16, t); }

    /** A point on it or round it, in halves of it from its middle along its own axes. */
    private static Vec3 place(Vec3 sun, float half, double x, double y, double z) {
        return sun.add(AX.scale(x * half)).add(AY.scale(y * half)).add(AZ.scale(z * half));
    }

    private static Vec3 wound(Vec3 sun, float half) { float[] w = struckAt(); return place(sun, half, w[0], w[1], w[2]); }

    static void draw(Canvas c, float t) {
        Vec3 eye = c.camera(), sun = eye.add(SUN.scale(SUN_FAR));
        // Nothing of it is in sight while they look the other way.
        if (t < TURN - 4 || t > SWUNG) return;
        float after = t - HIT, comfort = VisualComfort.reduceFlashing() ? .5F : 1, half = half(t);
        if (c.solid()) {
            body(c, sun, half, t, after);
            if (after > 0) pieces(c, sun, half, t, after);
            Vec3 earth = eye.add(EARTH.scale(EARTH_FAR)), light = sun.subtract(earth).normalize().add(EARTH.scale(-.55)).normalize();
            if (round()) SpaceStage.globe(c, earth, EARTH_SIZE, EARTH_THIN, 26, 52, (nx, ny, nz, into) -> earthSkin(nx, ny, nz, light, into));
            else block(c, earth, EARTH_SIZE * .8F, t, light);
        }
        if (c.soft() && after > 0) {
            wave(c, sun, half, t, after);
            cracks(c, sun, half, after);
        }
        if (c.glow()) {
            Vec3 earth = eye.add(EARTH.scale(EARTH_FAR));
            c.glow(earth, EARTH_SIZE * 1.4F, AIR, round() ? .5F : .35F);
            if (!round()) block(c, earth, EARTH_SIZE * .86F, t, null);
            shine(c, sun, half, t, comfort);
            if (after > 0) {
                cracks(c, sun, half, after);
                pieces(c, sun, half, t, after);
                bleeding(c, sun, half, t, after);
                blow(c, sun, half, after, t, comfort);
            }
        }
        beam(c, eye, sun, t, comfort);
    }

    // ------------------------------------------------------------------
    // Its body
    // ------------------------------------------------------------------

    private interface Sheet { void at(float u, float v, float[] into); }

    private static void body(Canvas c, Vec3 sun, float half, float t, float after) {
        if (round()) {
            // The half of it they see, ring by ring, each point's place on the ball.
            sheet(c, sun, half, t, after, 44, 120, (u, v, p) -> {
                float r = sin(PI / 2 * u) * .9999F, a = TWO_PI * v;
                p[0] = cos(a) * r; p[1] = sin(a) * r; p[2] = sqrt(1 - r * r);
            });
            return;
        }
        sheet(c, sun, half, t, after, FINE, FINE, (u, v, p) -> { p[0] = 2 * u - 1; p[1] = 2 * v - 1; p[2] = 1; });
        sheet(c, sun, half, t, after, DEEP_ROWS, FINE, (u, v, p) -> { p[0] = -1; p[1] = 2 * v - 1; p[2] = 1 - 2 * u * u; });
        sheet(c, sun, half, t, after, DEEP_ROWS, FINE, (u, v, p) -> { p[0] = 2 * v - 1; p[1] = 1; p[2] = 1 - 2 * u * u; });
    }

    /** One side of it, coloured point by point, the hole pressed into it. */
    private static void sheet(Canvas c, Vec3 sun, float half, float t, float after, int rows, int cols, Sheet shape) {
        float[] p = new float[3], w = struckAt();
        float open = after <= 0 ? 0 : HOLE * (1 - (float) Math.exp(-after / 4)) * (1 + .0012F * after);
        double wl = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]), ix = -w[0] / wl, iy = -w[1] / wl, iz = -w[2] / wl;
        for (int i = 0; i <= rows; i++) for (int j = 0; j <= cols; j++) {
            shape.at(i / (float) rows, j / (float) cols, p);
            float x = p[0], y = p[1], z = p[2];
            double qx = x - w[0], qy = y - w[1], qz = z - w[2], from = Math.sqrt(qx * qx + qy * qy + qz * qz);
            // The hole's edge is torn, never a clean round.
            float reach = open * (.72F + .62F * fbm(x * 3.4F + 40, y * 3.4F + 3, z * 3.4F, 2)), s = open <= 0 ? 9 : (float) (from / Math.max(.001F, reach));
            skin(x, y, z, t, s, FACE[i][j]);
            if (s < 1) {
                // Pressed in along the way to its middle, onto the far side of what was blown out.
                double b = qx * ix + qy * iy + qz * iz, k = (-b + Math.sqrt(Math.max(0, b * b - from * from + reach * reach))) * (.8 + .3 * noise(x * 9, y * 9, z * 9));
                x += (float) (ix * k); y += (float) (iy * k); z += (float) (iz * k);
            }
            AT[i][j][0] = sun.x + (AX.x * x + AY.x * y + AZ.x * z) * half;
            AT[i][j][1] = sun.y + (AX.y * x + AY.y * y + AZ.y * z) * half;
            AT[i][j][2] = sun.z + (AX.z * x + AY.z * y + AZ.z * z) * half;
        }
        for (int i = 0; i < rows; i++) for (int j = 0; j < cols; j++) {
            point(c, i, j); point(c, i + 1, j); point(c, i + 1, j + 1);
            point(c, i, j); point(c, i + 1, j + 1); point(c, i, j + 1);
        }
    }

    private static void point(Canvas c, int i, int j) { c.v(AT[i][j][0], AT[i][j][1], AT[i][j][2], FACE[i][j], 1); }

    /**
     * Its colour at a point: pale at its core and gold at its edge, as the sky's sun is, boiling; {@code s} how far from the
     * hole's middle, 1 at its torn rim: white-hot deep in it, black where it tore, scorched round that.
     */
    private static void skin(float x, float y, float z, float t, float s, float[] out) {
        boolean ball = round(), side = !ball && z < .999F;
        float flare = flaring(t), k = side ? 1 : ball ? sqrt(x * x + y * y) : Math.max(Math.abs(x), Math.abs(y));
        // Broad cells that turn into one another, and brighter veins between them. Dimmed red last and blue first: gold
        // dimmed evenly turns olive.
        float warp = .6F * fbm(x * 2.2F + 5, y * 2.2F + t * .006F, z * 2.2F, 2);
        float cells = fbm(x * 4.6F + warp + t * .008F, y * 4.6F - t * .006F, z * 4.6F + warp, 3);
        float vein = 1 - Math.abs(2 * fbm(x * 3 + 31 + warp, y * 3 + t * .006F, z * 3 - 7, 3) - 1);
        vein *= vein; vein *= vein; vein *= vein;
        float dark = clamp((.62F - cells) * 2.4F, 0, 1) * lerp(flare, .16F, .8F) * (.35F + .65F * k);
        k = lerp(flare, k * k, (float) Math.pow(k, 1.15));
        for (int q = 0; q < 3; q++) {
            float base = lerp(flare, lerp(k, CALM_CORE[q], CALM_EDGE[q]), lerp(k, FLARE_CORE[q], FLARE_EDGE[q])) * (side ? .86F : 1);
            out[q] = base * (1 - dark * (q == 0 ? .1F : q == 1 ? .5F : .8F)) + CORE[q] * vein * .25F * flare;
        }
        if (s < 1.7F) {
            float torn = s + .3F * (noise(x * 13, y * 13, z * 13) - .5F);
            if (s < 1) {
                float heat = 1 - torn + .12F * sin(t * .5F + 6 * noise(x * 6 + 9, y * 6, z * 6));
                float[] in = heat < .1F ? CHAR : heat < .26F ? mix(CHAR, DEEP, (heat - .1F) / .16F) : heat < .44F ? mix(DEEP, ORANGE, (heat - .26F) / .18F)
                        : heat < .66F ? mix(ORANGE, HOT, (heat - .44F) / .22F) : mix(HOT, WHITE, clamp((heat - .66F) / .2F, 0, 1));
                System.arraycopy(in, 0, out, 0, 3);
            } else {
                float burnt = 1 - smooth(1, 1.55F, torn);
                float[] crust = mix(SCORCH, CHAR, burnt * burnt);
                for (int q = 0; q < 3; q++) out[q] = lerp(.94F * burnt, out[q], crust[q]);
            }
        }
        for (int q = 0; q < 3; q++) out[q] = clamp(out[q], 0, 1);
    }

    // ------------------------------------------------------------------
    // Its light: the sky's sun's own shapes
    // ------------------------------------------------------------------

    /** How far its outline reaches at {@code a}, in halves of it (FlareSkyRenderer.edge). */
    private static float edge(float a) { return round() ? 1 : 1 / Math.max(Math.abs(cos(a)), Math.abs(sin(a))); }

    /** A point flat round it as they see it, {@code out} halves from its middle at {@code a}. */
    private static Vec3 flat(Vec3 sun, float half, float a, float out) { return sun.add(RIGHT.scale(cos(a) * out * half)).add(UP.scale(sin(a) * out * half)); }

    /** A glow shaped as it is: whole out to {@code inner}, gone by {@code outer} (halves of it). */
    private static void glow(Canvas c, Vec3 sun, float half, float inner, float outer, float[] col, float alpha) {
        if (alpha <= .003F) return;
        int round = 48, rings = 14;
        for (int i = 0; i < round; i++) {
            float a0 = TWO_PI * i / round, a1 = TWO_PI * (i + 1) / round, e0 = edge(a0), e1 = edge(a1);
            for (int k = -1; k < rings; k++) {
                float t0 = Math.max(0, k) / (float) rings, t1 = (k + 1) / (float) rings;
                float q0 = k < 0 ? inner * .5F : lerp(t0, inner, outer), q1 = lerp(t1, inner, outer), f0 = alpha * (float) Math.pow(1 - t0, 2.5), f1 = alpha * (float) Math.pow(1 - t1, 2.5);
                Vec3 p00 = flat(sun, half, a0, e0 * q0), p01 = flat(sun, half, a0, e0 * q1), p10 = flat(sun, half, a1, e1 * q0), p11 = flat(sun, half, a1, e1 * q1);
                c.tri(p00, p01, p11, col, f0, f1, f1);
                c.tri(p00, p11, p10, col, f0, f1, f0);
            }
        }
    }

    private static void shine(Canvas c, Vec3 sun, float half, float t, float comfort) {
        float flare = flaring(t), seconds = t * .11F, pulse = .85F + .15F * sin(seconds * 1.7F), after = t - HIT;
        // Calm: a soft light round it. Struck: the flare's, wider and deeper, breathing.
        glow(c, sun, half, .9F, lerp(flare, 2.9F, 4.4F), mix(CALM_EDGE, new float[]{1, .61F, .2F}, flare), lerp(flare, .28F, .5F));
        glow(c, sun, half, 1, lerp(flare, 1.7F, 2.6F), mix(CALM_EDGE, new float[]{1, .66F, .23F}, flare), lerp(flare, .3F, .45F) * pulse);
        // The bloom it starts with: all round it, wider and wider, and gone.
        if (after > 0) glow(c, sun, half, 1, 2 + 5 * Math.min(1, after / 14), GOLD, .8F * (float) Math.exp(-after / 6) * comfort);
        for (int k = 0; k < 12; k++) {
            float at = TWO_PI * k / 12 + seconds * .01F + (k % 2) * .13F, wide = .07F + .03F * (k % 2);
            float reach = (2.1F + .8F * (k % 3) / 2F + .35F * sin(seconds * .6F + k * 1.9F)) * lerp(flare, .75F, 1) * edge(at);
            c.ribbon(new Vec3[]{flat(sun, half, at, .9F * edge(at)), flat(sun, half, at, reach)}, new float[]{half * wide * 1.2F, half * .012F}, FLARE_EDGE, new float[]{lerp(flare, .16F, .6F) * pulse, 0});
        }
        // Loops of fire off its edge, rising and falling: the sky's five, each of several threads up this close.
        float out = smooth(HIT + 2, HIT + 22, t);
        if (out > 0) for (int k = 0; k < 5; k++) {
            float at = k * 2.39996F + seconds * .015F * (k % 2 == 0 ? 1 : -1), rise = (.25F + .2F * sin(seconds * .4F + k * 1.3F)) * out, span = .22F + .06F * (k % 3);
            for (int strand = 0; strand < 5; strand++) {
                Vec3[] arc = new Vec3[17];
                float grow = strand == 0 ? 1 : .6F + .5F * hash(1119, k * 5 + strand), sway = .02F * sin(t * .06F + k + strand * 2);
                for (int i = 0; i < arc.length; i++) {
                    float q = i / (arc.length - 1F), a = at + (q - .5F) * span * (.6F + .4F * grow) + sway * sin(PI * q);
                    arc[i] = flat(sun, half, a, .97F * edge(a) + rise * grow * (float) Math.pow(sin(PI * q), .7));
                }
                float a = (strand == 0 ? .35F : .6F) * out;
                c.ribbon(arc, half * (strand == 0 ? .06F : .01F + .012F * hash(1121, k * 5 + strand)), strand < 2 ? ORANGE : strand == 2 ? CORE : HOT, a, a);
            }
        }
    }

    /** The flare setting out: the sky's own wave of energy ({@link FlareSkyRenderer#wave}), tearing out of both its sides as big as its first phase. */
    private static void wave(Canvas c, Vec3 sun, float half, float t, float after) {
        float grown = 1 - (float) Math.exp(-Math.max(0, after - 3) / 11);
        if (grown <= .02F) return;
        double scale = SUN_SIZE / FlareSkyRenderer.SUN_HALF * FlareSkyRenderer.SKY_DISTANCE;
        FlareSkyRenderer.wave((x, y, z, r, g, b, a) -> {
            double u = x / y * scale, v = z / y * scale;
            c.v(sun.x + RIGHT.x * u + UP.x * v, sun.y + RIGHT.y * u + UP.y * v, sun.z + RIGHT.z * u + UP.z * v, r, g, b, a);
        }, FlareGeometry.front(.1F) * grown, t * .11F, .95F * Math.min(1, grown * 1.6F), 1);
    }

    // ------------------------------------------------------------------
    // What was done to it
    // ------------------------------------------------------------------

    /** Cracks across its face from the hole, each a line of points in halves of it ({x, y}), some forking. */
    private static List<float[][]> lines;
    private static boolean linesRound;

    private static List<float[][]> lines() {
        boolean ball = round();
        if (lines != null && linesRound == ball) return lines;
        List<float[][]> all = new ArrayList<>();
        float[] w = struckAt();
        for (int i = 0; i < 11; i++) {
            float a = -1.75F + 2.1F * (i + .5F * hash(1201, i)) / 11 * 1.05F;
            crack(all, w[0], w[1], a, i % 3 == 0 ? 1.9F : .7F + .8F * hash(1203, i), i * 31, 0, ball);
        }
        linesRound = ball;
        return lines = all;
    }

    private static void crack(List<float[][]> all, float x, float y, float a, float length, int seed, int depth, boolean ball) {
        List<float[]> points = new ArrayList<>();
        float gone = 0, way = a;
        for (int k = 0; gone < length && k < 40; k++) {
            points.add(new float[]{x, y});
            float step = .045F + .06F * hash(1211 + seed, k);
            way = a + 1.15F * (hash(1213 + seed, k) - .5F);
            x += cos(way) * step; y += sin(way) * step; gone += step;
            if (ball ? x * x + y * y > .9F : Math.max(Math.abs(x), Math.abs(y)) > .995F) break;
            if (depth < 2 && k > 4 && gone < length * .5F && hash(1217 + seed, k) > .76F) crack(all, x, y, way + (hash(1219 + seed, k) > .5F ? .8F : -.8F), (length - gone) * .55F, seed + 7 + k * 3, depth + 1, ball);
        }
        if (points.size() > 2) all.add(points.toArray(new float[0][]));
    }

    /** Black splits running out over its face, a white-hot line down each; the powers' colours burn in them, then cool to gold. */
    private static void cracks(Canvas c, Vec3 sun, float half, float after) {
        boolean ball = round();
        float ran = 2.4F * (1 - (float) Math.exp(-after / 9)), cooled = 1 - (float) Math.exp(-after / 70);
        float[] w = struckAt();
        List<float[][]> all = lines();
        for (int i = 0; i < all.size(); i++) {
            float[][] line = all.get(i);
            int n = line.length;
            Vec3[] at = new Vec3[n];
            float[] wide = new float[n], alpha = new float[n];
            for (int k = 0; k < n; k++) {
                float x = line[k][0], y = line[k][1], far = sqrt((x - w[0]) * (x - w[0]) + (y - w[1]) * (y - w[1]));
                at[k] = place(sun, half, x, y, (ball ? sqrt(Math.max(0, 1 - x * x - y * y)) : 1) + .012F);
                wide[k] = clamp(1.15F - .45F * far, .3F, 1) * (1 - .8F * k / (n - 1F));
                // Nothing over the hole itself.
                alpha[k] = smooth(0, .12F, ran - far) * smooth(HOLE * .72F, HOLE * .95F, far);
            }
            if (c.soft()) ribbon(c, at, wide, half * .055F, alpha, .95F, CHAR);
            else {
                float flicker = .85F + .15F * sin(after * .7F + i * 2);
                ribbon(c, at, wide, half * .085F, alpha, .5F * flicker, mix(gift(i * 7), ORANGE, cooled));
                ribbon(c, at, wide, half * .026F, alpha, flicker, mix(gift(i * 7), HOT, .85F * cooled));
                ribbon(c, at, wide, half * .006F, alpha, flicker, CORE);
            }
        }
    }

    private static void ribbon(Canvas c, Vec3[] at, float[] wide, float width, float[] alpha, float strength, float[] col) {
        float[] w = new float[wide.length], a = new float[wide.length];
        for (int k = 0; k < w.length; k++) { w[k] = wide[k] * width; a[k] = alpha[k] * strength; }
        c.ribbon(at, w, col, a);
    }

    /** What was blown out of it: blocks of its crust, still burning, thrown wide of the hole and hanging there. */
    private static void pieces(Canvas c, Vec3 sun, float half, float t, float after) {
        float[] w = struckAt();
        double wl = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]);
        for (int i = 0; i < 46; i++) {
            float big = hash(1231, i), size = .016F + .075F * big * big * big, far = (.12F + (1.15F - .55F * big) * hash(1233, i)) * (1 - (float) Math.exp(-after / 13)) + .0016F * after;
            double dx = w[0] / wl + 1.5 * (hash(1235, i) - .62), dy = w[1] / wl + 1.5 * (hash(1237, i) - .4), dz = w[2] / wl * .5 + .5 * hash(1239, i);
            Vec3 at = place(sun, half, w[0] * .96 + dx * far, w[1] * .96 + dy * far, w[2] * .9 + dz * far);
            if (c.solid()) c.box(at, half * size, half * size * (.7F + .5F * hash(1241, i)), half * size, t * (.02F + .05F * hash(1243, i)) + i, t * .03F * hash(1245, i) + i, i,
                    mix(i % 3 == 0 ? CHAR : SCORCH, ORANGE, i % 3 == 0 ? .15F : .55F * hash(1247, i)), 1);
            else c.glow(at, half * size * 2.4F, i % 4 == 0 ? gift(i) : ORANGE, .5F);
        }
    }

    /** Fire bleeding out of the hole, pulled up and away from it, the powers' colours in it. */
    private static void bleeding(Canvas c, Vec3 sun, float half, float t, float after) {
        float[] w = struckAt();
        float out = 1 - (float) Math.exp(-after / 10), beat = .9F + .1F * sin(t * .6F);
        c.glow(place(sun, half, w[0] * .82, w[1] * .82, w[2] * 1.02), half * .34F, HOT, .55F * beat);
        c.glow(place(sun, half, w[0] * .86, w[1] * .86, w[2] * 1.02), half * .17F, WHITE, .6F * beat);
        int n = 14;
        for (int i = 0; i < 22; i++) {
            Vec3[] line = new Vec3[n];
            float[] wide = new float[n], alpha = new float[n];
            float lean = 1.6F * (hash(1251, i) - .5F), length = (.45F + .75F * hash(1253, i)) * out, ox = .3F * (hash(1255, i) - .5F), oy = .3F * (hash(1257, i) - .5F);
            boolean soft = i % 3 == 0;
            for (int k = 0; k < n; k++) {
                float q = k / (n - 1F), a = 2.36F + lean * q + .22F * sin(q * 5 - t * .22F + i * 1.9F) * q, r = .12F + length * q;
                line[k] = place(sun, half, w[0] * .8 + ox * (1 - q) + cos(a) * r, w[1] * .8 + oy * (1 - q) + sin(a) * r, w[2] * .85 + .35 * sin(PI * q * .8F));
                wide[k] = half * (soft ? .05F + .06F * q : .011F + .012F * q);
                alpha[k] = (soft ? .3F : .7F) * smooth(0, .15F, q) * (1 - q) * (.8F + .2F * sin(t * .5F - q * 6 + i));
            }
            c.ribbon(line, wide, i % 3 == 1 ? gift(i) : soft ? ORANGE : HOT, alpha);
        }
    }

    /** The blow itself: a white flash where it goes in, and light standing out of it. */
    private static void blow(Canvas c, Vec3 sun, float half, float after, float t, float comfort) {
        float flash = (float) Math.exp(-after / 5), burn = struck(t);
        Vec3 up = wound(sun, half).subtract(SUN.scale(half * .5));
        c.glow(up, half * (.2F + .8F * flash), WHITE, Math.max(.6F * burn, flash) * comfort);
        c.glow(up, half * (.5F + 3 * flash), GOLD, (.3F * burn + .75F * flash) * comfort);
        for (int i = 0; i < 26; i++) {
            float a = hash(1141, i) * TWO_PI, far = half * (.35F + hash(1143, i)) * (.5F * burn + 1.2F * flash) * (.8F + .2F * sin(t * .8F + i));
            c.line(up, up.add(RIGHT.scale(cos(a) * far)).add(UP.scale(sin(a) * far)), half * .035F, i % 2 == 0 ? CORE : gift(i), .7F * comfort * Math.min(1, burn + flash), 0);
        }
    }

    // ------------------------------------------------------------------
    // The beam
    // ------------------------------------------------------------------

    /**
     * Where the beam's middle is, {@code d} blocks past their shoulder (behind them below 0): a long curve in from high on
     * their left, straightening as it gets there, so its head crosses all of the sky between them and the sun.
     */
    private static Vec3 along(Vec3 beside, Vec3 struck, double d) {
        Vec3 way = struck.subtract(beside);
        if (d < 0) return beside.add(way.normalize().scale(d)).add(RIGHT.scale(d * .1)).subtract(UP.scale(d * .12));
        double q = Math.min(1, asinh(d / NEAR) / AWAY), wide = d * .5 * Math.pow(1 - q, 1.6), bend = 1 + .35 * Math.sin(q * 5);
        return beside.add(way.scale(d / way.length())).subtract(RIGHT.scale(wide * bend)).add(UP.scale(wide * .42));
    }

    /** All twenty powers, wound round one white heart: as wide as a house beside them, a thread by the time it gets there. */
    private static void beam(Canvas c, Vec3 eye, Vec3 sun, float t, float comfort) {
        float head = DriftGeometry.beam(t), end = beamEnd(t);
        if (!c.glow() || t < PASS - 8 || end >= 1) return;
        // From where they float before it passes (the stage's own place, so it goes by as they drift).
        Vec3 beside = DriftGeometry.eye(PASS).subtract(RIGHT.scale(5)).add(UP.scale(3.6)), struck = wound(sun, half(t));
        double whole = struck.distanceTo(beside), from = Math.max(-60, end * whole), to = head * whole;
        if (to <= from + 1) return;
        int n = 64;
        Vec3[] heart = new Vec3[n];
        float[] far = new float[n];
        // Points close together near them and far apart far off, as they look.
        double lo = asinh(from / NEAR), hi = asinh(to / NEAR);
        for (int k = 0; k < n; k++) {
            far[k] = (float) (NEAR * Math.sinh(lo + (hi - lo) * k / (n - 1)));
            heart[k] = along(beside, struck, far[k]);
        }
        Vec3 way = struck.subtract(beside).normalize(), side = way.cross(UP).normalize(), over = side.cross(way);
        float[] wide = new float[n], alpha = new float[n];
        // Its two ends fade: the last of it, and its very front (its head has a light of its own).
        float[] ends = new float[n];
        for (int k = 0; k < n; k++) ends[k] = Math.min(1, Math.min(k / 6F, head < 1 ? (n - 1 - k) / 4F : 1));
        for (int layer = 0; layer < 3; layer++) {
            for (int k = 0; k < n; k++) {
                float d = Math.max(0, far[k]);
                wide[k] = layer == 0 ? 4 + d * .018F : layer == 1 ? .8F + d * .0065F : .28F + d * .0026F;
                alpha[k] = (layer == 0 ? .08F : layer == 1 ? .3F : .95F) * ends[k];
            }
            c.ribbon(heart, wide, layer == 0 ? GOLD : layer == 1 ? CORE : WHITE, alpha);
        }
        for (int i = 0; i < GIFTS; i++) {
            Vec3[] strand = new Vec3[n];
            float loose = .7F + .75F * hash(1121, i), beat = hash(1123, i) * 6, turns = (i % 2 == 0 ? 1.5F : 1.05F) + .4F * hash(1125, i);
            for (int k = 0; k < n; k++) {
                float d = Math.max(0, far[k]), a = i * TWO_PI / GIFTS + turns * (float) asinh(far[k] / NEAR) - t * .3F;
                float r = (1.9F + d * .0115F) * loose * (1 + .2F * sin(t * .4F + beat + k * .33F));
                strand[k] = heart[k].add(side.scale(cos(a) * r)).add(over.scale(sin(a) * r));
            }
            // Each a bright thread in a soft sheath of its own colour.
            for (int layer = 0; layer < 2; layer++) {
                for (int k = 0; k < n; k++) {
                    float d = Math.max(0, far[k]);
                    wide[k] = layer == 0 ? .5F + d * .0042F : .13F + d * .0013F;
                    alpha[k] = (layer == 0 ? .26F : .78F) * ends[k];
                }
                c.ribbon(strand, wide, gift(i), alpha);
            }
        }
        // Its head, and pieces of light shed along it.
        if (head < 1) {
            Vec3 tip = along(beside, struck, to);
            float size = 1.6F + (float) Math.max(0, to) * .02F;
            c.glow(tip, size * 3, GOLD, .4F * comfort);
            c.glow(tip, size, WHITE, 1);
        }
        for (int i = 0; i < 70; i++) {
            float k = hash(1131, i) + t * .05F, q = k - (float) Math.floor(k);
            double d = NEAR * Math.sinh(lo + (hi - lo) * q);
            float near = (float) Math.max(0, d), a = hash(1133, i) * TWO_PI + t * .1F, r = (2.6F + near * .015F) * (.8F + 1.1F * hash(1135, i));
            c.glow(along(beside, struck, d).add(side.scale(cos(a) * r)).add(over.scale(sin(a) * r)), .1F + near * .0026F, gift(i), .9F * sin(PI * q));
        }
    }

    private static double asinh(double x) { return x < 0 ? -asinh(-x) : Math.log(x + Math.sqrt(x * x + 1)); }

    // ------------------------------------------------------------------
    // Earth
    // ------------------------------------------------------------------

    /** Earth: blue seas, green and tan land, ice at the poles, lit from {@code light}; its dark side dotted with cities. */
    private static void earthSkin(float nx, float ny, float nz, Vec3 light, float[] into) {
        float day = clamp((float) (nx * light.x + ny * light.y + nz * light.z) * 1.6F + .12F, 0, 1);
        paint(nx, ny, nz, Math.abs(ny) > .87F + .05F * noise(nx * 5, 3, nz * 5), day, into);
    }

    /** Its colour in the direction ({@code nx, ny, nz}) from its middle, by day (1) or night (0). */
    static void paint(float nx, float ny, float nz, boolean ice, float day, float[] into) {
        float land = fbm(nx * 1.9F + 3.1F, ny * 1.9F - 1.7F, nz * 1.9F + .4F, 4);
        boolean ground = land > .54F;
        float[] base;
        if (ice) base = ICE;
        else if (ground) base = mix(LAND, DESERT, clamp((1 - Math.abs(ny) * 2.2F) * (land - .5F) * 6, 0, 1));
        else base = mix(SEA, rgb(0x2E7FB0), clamp((land - .48F) * 14, 0, 1));
        float cities = ground && !ice && day < .2F ? clamp((noise(nx * 46, ny * 46, nz * 46) - .66F) * 5, 0, 1) * (1 - day / .2F) : 0;
        for (int q = 0; q < 3; q++) into[q] = Math.min(1, base[q] * day + NIGHT[q] * (1 - day) + CITY[q] * cities);
        into[3] = 1;
    }

    /** Earth lies well off the middle of a wide lens as they look at the sun, which drew it a third too wide: taken off here (SpaceStage.globe). */
    private static final Vec3 EARTH_SIDE = EARTH.cross(new Vec3(0, 1, 0)).normalize(), EARTH_THIN = EARTH_SIDE.scale(Math.sqrt(1 - EARTH.dot(SUN)));
    /** Pixels along each side of the square Earth, as on a block. */
    private static final int PIXELS = 16;

    /**
     * Earth where the sun is square (the user, December 21, 2026: "make the earth square, too"): a block of the game's, its
     * seas and land in pixels, ice over its top and bottom, turned to show three of its sides and slowly turning. With no
     * {@code light}, the thin air round it instead.
     */
    private static void block(Canvas c, Vec3 at, float half, float t, Vec3 light) {
        double a = Math.toRadians(34 - t * .07), b = Math.toRadians(24);
        Vec3 toward = EARTH.reverse(), right = EARTH_SIDE, up = right.cross(EARTH);
        Vec3 z = toward.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
        Vec3[] axes = {right.scale(Math.cos(a)).subtract(toward.scale(Math.sin(a))), up.scale(Math.cos(b)).add(z.scale(Math.sin(b))), z.scale(Math.cos(b)).subtract(up.scale(Math.sin(b)))};
        // Its up leans toward them with the rest of it, so the third axis is what is left square to the other two.
        axes[0] = axes[1].cross(axes[2]).normalize();
        block(c, at, half, axes, EARTH, EARTH_THIN, light);
    }
    /** The same, turned to lie along {@code axes} and seen from along {@code seen} ({@link LastNightSpace} goes round it): {@code thin} is what a wide lens has to be spared. */
    static void block(Canvas c, Vec3 at, float half, Vec3[] axes, Vec3 seen, Vec3 thin, Vec3 light) {
        float[] p = new float[3], col = new float[4];
        for (int face = 0; face < 6; face++) {
            int n = face / 2, u = (n + 1) % 3, v = (n + 2) % 3, side = face % 2 == 0 ? 1 : -1;
            Vec3 out = axes[n].scale(side), mid = at.add(thinned(out, thin).scale(half));
            if (out.dot(seen) >= 0) continue;
            Vec3 across = thinned(axes[u], thin), along = thinned(axes[v], thin);
            if (light == null) {
                Vec3 du = across.scale(half), dv = along.scale(half);
                Vec3 p00 = mid.subtract(du).subtract(dv), p10 = mid.add(du).subtract(dv), p11 = mid.add(du).add(dv), p01 = mid.subtract(du).add(dv);
                c.tri(p00, p10, p11, AIR, .16F, .16F, .16F);
                c.tri(p00, p11, p01, AIR, .16F, .16F, .16F);
                continue;
            }
            float day = clamp((float) out.dot(light) * 1.1F + .32F, .1F, 1);
            for (int i = 0; i < PIXELS; i++) for (int j = 0; j < PIXELS; j++) {
                p[n] = side; p[u] = (2 * i + 1F) / PIXELS - 1; p[v] = (2 * j + 1F) / PIXELS - 1;
                float ragged = noise(p[0] * 4 + 9, p[1] * 2, p[2] * 4 + 5), far = sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                boolean ice = n == 1 ? Math.max(Math.abs(p[0]), Math.abs(p[2])) < .7F + .5F * ragged : Math.abs(p[1]) > .7F + .3F * ragged;
                paint(p[0] / far, p[1] / far, p[2] / far, ice, day, col);
                double u0 = (2.0 * i / PIXELS - 1) * half, u1 = (2.0 * (i + 1) / PIXELS - 1) * half, v0 = (2.0 * j / PIXELS - 1) * half, v1 = (2.0 * (j + 1) / PIXELS - 1) * half;
                pixel(c, mid, across, along, u0, v0, col); pixel(c, mid, across, along, u1, v0, col); pixel(c, mid, across, along, u1, v1, col);
                pixel(c, mid, across, along, u0, v0, col); pixel(c, mid, across, along, u1, v1, col); pixel(c, mid, across, along, u0, v1, col);
            }
        }
    }

    private static Vec3 thinned(Vec3 v, Vec3 thin) { return v.subtract(thin.scale(v.dot(thin))); }

    private static void pixel(Canvas c, Vec3 mid, Vec3 across, Vec3 along, double u, double v, float[] col) {
        c.v(mid.x + across.x * u + along.x * v, mid.y + across.y * u + along.y * v, mid.z + across.z * u + along.z * v, col[0], col[1], col[2], 1);
    }
}
