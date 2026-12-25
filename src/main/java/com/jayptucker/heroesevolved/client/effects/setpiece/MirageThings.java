package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Box;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.*;

/**
 * The lies the game has no model for, as boxes about joints: the thing with wings, the snake, the giant out of the story, a hammer, an
 * anvil, an arrow. In a model's own sixteenths, x the way it faces, y up, z to its right; each is a list of boxes so
 * {@link MirageShapes#cut} can slice it.
 */
final class MirageThings {
    private static final float[] NOSE = rgb(0x15110F), WOOD = rgb(0x5B4327), STONE = rgb(0x7F7D7B), COBBLE = rgb(0x656361), IRON = rgb(0x47494D), IRON_L = rgb(0x64666B);

    private MirageThings() {}

    /** A body being put together. */
    private static final class Rig {
        final List<Box> out = new ArrayList<>();
        final Vec3 at, mid;
        final double u;
        final double[] face, tip;
        Rig(Vec3 at, float yaw, double size, double[] tip, Vec3 mid) { this.at = at; u = size / 16; face = turned(yaw); this.tip = tip; this.mid = mid; }
        void put(double[] m, Vec3 pivot, double x, double y, double z, double hx, double hy, double hz, float[] col) {
            Vec3 l = pivot.add(mv(m, x, y, z)), q = tip == null ? l : mv(tip, l.subtract(mid)).add(mid), w = mv(face, q);
            out.add(new Box(at.x + w.x * u, at.y + w.y * u, at.z + w.z * u, hx * u, hy * u, hz * u, mm(face, tip == null ? m : mm(tip, m)), col));
        }
    }
    /** Turns x to the way a yaw looks, and z to its right. */
    static double[] turned(float yaw) { Vec3 f = ahead(yaw); return new double[]{f.x, 0, -f.z, 0, 1, 0, f.z, 0, f.x}; }
    private static Vec3 p(double x, double y, double z) { return new Vec3(x, y, z); }
    static float[] times(float[] c, float k) { return new float[]{Math.min(1, c[0] * k), Math.min(1, c[1] * k), Math.min(1, c[2] * k)}; }

    // ---- Something with wings

    /** As wide as a house: a bald head, a hooked beak and very long feathers. {@code flap}: how high its wings are; {@code claws}, 0 to 1. */
    static List<Box> wings(Vec3 at, float yaw, double size, float flap, float claws, float tip) {
        float[] f0 = rgb(0x2F2620), f1 = rgb(0x47392E), ruff = rgb(0xD8CDBB), skin = rgb(0xB5705F), beak = rgb(0xCAA65A);
        Rig r = new Rig(at, yaw, size, tip == 0 ? null : rotZ(tip), Vec3.ZERO);
        Vec3 o = Vec3.ZERO, neck = p(6.4, 1.6, 0);
        r.put(SQUARE, o, -1, 0, 0, 6, 2.6, 2.9, f0); r.put(SQUARE, o, 5.4, .7, 0, 1.4, 2.2, 2.5, ruff);
        double[] h = rotZ(-.35);
        r.put(h, neck, 1.8, 0, 0, 2, 1, 1, skin); r.put(h, neck, 4.4, .4, 0, 1.4, 1.3, 1.3, skin); r.put(h, neck, 6.6, .1, 0, 1.2, .6, .6, beak); r.put(h, neck, 7.7, -.6, 0, .4, .8, .5, beak);
        for (int s = -1; s <= 1; s += 2) {
            r.put(h, neck, 5, .8, s * 1.32, .35, .35, .08, NOSE);
            double[] a = rotX(-s * flap), b = rotX(-s * flap * .35);
            Vec3 joint = p(0, 1.4, s * 2.4), end = joint.add(mv(a, 0, 0, s * 13));
            r.put(a, joint, 1.8, .2, s * 6.5, 1.5, .75, 6.8, f1); r.put(a, joint, -2.6, 0, s * 6.5, 3.4, .35, 6.6, f0);
            r.put(b, end, 1.2, .2, s * 3, 1.5, .6, 3.2, f1); r.put(b, end, -2, 0, s * 3, 2.6, .32, 3.2, f0);
            for (int i = 0; i < 5; i++) r.put(mm(b, rotY(-s * (.12 + .2 * i) + s * .1)), end.add(mv(b, 2 - i * 1.25, 0, s * 5.4)), 0, 0, s * (3.6 - .35 * i), .5, .2, 3.7 - .35 * i, f0);
            double[] leg = rotZ(-.9 + 1.5 * claws);
            r.put(leg, p(-1, -2, s * 1.5), 0, -1.9, 0, .5, 2, .5, beak);
            for (double z = -.8; z < 1; z += .8) r.put(leg, p(-1, -2, s * 1.5), .7, -4, z, .95, .35, .28, NOSE);
        }
        for (int i = -1; i <= 1; i++) r.put(rotY(i * .144), p(-6.6, 0, 0), -3.6, 0, i * 1.6, 3.6, .25, .9, i == 0 ? f1 : f0);
        return r.out;
    }

    // ---- A snake

    private static Vec3 coil(Vec3 a, Vec3 d, Vec3[] ax, Vec3 to, Vec3 off, double u, float t, double wide) {
        if (u < .62) return on(a.add(d.scale(.22 + .78 * u / .62)), ax, u * 21 + t * .1, wide);
        double v = (u - .62) / .38;
        return off.add(to.scale(-.2 * Math.sin(v * 2.6) + .16 * v * v * (.8 + .4 * Math.sin(t * .3)))).add(0, .12 + .66 * v + .02 * Math.sin(t * .5), .06 * Math.sin(t * .35 + v * 4));
    }
    /** Wound round an arm that runs from {@code a} to {@code b}, its head reared up off the hand and looking at {@code face}. */
    static List<Box> snake(Vec3 a, Vec3 b, Vec3 face, float t, float jaw, double wide) {
        List<Box> out = new ArrayList<>();
        float[] green = rgb(0x5A8A3A), dark = rgb(0x3F6A2C), yellow = rgb(0xD2B94E);
        Vec3 d = b.subtract(a), to = norm(new Vec3(face.x - b.x, 0, face.z - b.z)), off = b.subtract(to.scale(.1));
        Vec3[] ax = basis(d);
        int n = 40;
        for (int i = 0; i < n; i++) {
            Vec3 p = coil(a, d, ax, to, off, i / (double) n, t, wide), q = coil(a, d, ax, to, off, (i + 1) / (double) n, t, wide), m = p.lerp(q, .5);
            double l = p.distanceTo(q), r = .03 + .032 * Math.sin(Math.PI * Math.clamp((i + 4) / (n + 6.0), 0, 1));
            out.add(new Box(m.x, m.y, m.z, l * .66, r, r, along(q.subtract(p)), i % 5 == 2 ? yellow : i % 2 == 0 ? dark : green));
        }
        Vec3 h = coil(a, d, ax, to, off, 1, t, wide), g = norm(face.subtract(h));
        double[] m = along(g);
        add(out, h.add(g.scale(.1)).add(0, .04, 0), .15, .045, .1, mm(m, rotZ(.35 * jaw)), green);
        add(out, h.add(g.scale(.08)).add(0, -.045 - .035 * jaw, 0), .13, .022, .08, mm(m, rotZ(-.5 * jaw)), yellow);
        add(out, h.add(g.scale(.32)).add(0, -.01, 0), .09, .01, .014, m, rgb(0xC02A35));
        add(out, h.add(g.scale(.02)).add(0, .02, 0), .05, .09, .13, m, dark);
        return out;
    }
    private static Vec3[] basis(Vec3 axis) { Vec3 n = norm(axis), a = norm(Math.abs(n.y) > .9 ? n.cross(new Vec3(1, 0, 0)) : n.cross(UP)); return new Vec3[]{a, n.cross(a)}; }
    private static Vec3 on(Vec3 at, Vec3[] b, double a, double r) { return at.add(b[0].scale(Math.cos(a) * r)).add(b[1].scale(Math.sin(a) * r)); }
    static void add(List<Box> out, Vec3 at, double hx, double hy, double hz, double[] m, float[] col) { out.add(new Box(at.x, at.y, at.z, hx, hy, hz, m, col)); }

    // ---- The giant in the story

    /** How it stands: legs, knees, arms up and out, how far it leans and looks down. In radians. */
    static final class Stance { double legR, legL, kneeR, kneeL, raiseR, raiseL, spreadR, spreadL, lean, look; }

    /** Iron-shod boots, patched trousers, a belt you could moor a boat with, a beard like a hedge. Forty sixteenths of {@code size} to the crown of its hat. */
    static List<Box> giant(Vec3 at, float yaw, double size, Stance s) {
        float[] boot = rgb(0x4B3222), sole = rgb(0x241A14), iron = rgb(0x8D9096), trousers = rgb(0x59643A), patch = rgb(0x9A5A34), coat = rgb(0x6D3A2C), shirt = rgb(0xCDBF9C), belt = rgb(0x1D1917),
                buckle = rgb(0xC99A45), skin = rgb(0xC58D6C), nose = rgb(0xC26A55), hair = rgb(0xA9552A), hat = rgb(0xA98A4A);
        Rig r = new Rig(at, yaw, size, null, null);
        for (int d = -1; d <= 1; d += 2) {
            double[] m = rotZ(d > 0 ? s.legR : s.legL), k = mm(m, rotZ(-(d > 0 ? s.kneeR : s.kneeL)));
            Vec3 hip = p(0, 15.2, d * 4), knee = hip.add(mv(m, 0, -5, 0));
            r.put(m, hip, 0, -2.6, 0, 2.9, 3.2, 3, trousers); r.put(k, knee, 0, -.6, 0, 2.7, 2.4, 2.8, trousers);
            if (d > 0) { r.put(k, knee, 2.75, .2, .4, .15, 1.4, 1.5, patch); for (double z = -1; z < 2; z += 1.4) r.put(k, knee, 2.92, 1.4, z, .08, .5, .14, shirt); }
            r.put(k, knee, 0, -3, 0, 3.4, .8, 3.5, boot); r.put(k, knee, 0, -5.8, 0, 2.9, 2.6, 3, boot); r.put(k, knee, 0, -5.2, 0, 3.1, .6, 3.2, sole);
            r.put(k, knee, 3.15, -5.2, 0, .2, 1.1, 1.4, iron); r.put(k, knee, 3.3, -5.2, 0, .1, .55, .8, sole);
            r.put(k, knee, 1.7, -8.5, 0, 4.7, 1.3, 3.3, boot); r.put(k, knee, 5.3, -8.6, 0, 1.3, 1.2, 3.35, iron); r.put(k, knee, 1.7, -9.85, 0, 4.9, .35, 3.5, sole);
        }
        double[] l = rotZ(-s.lean);
        Vec3 o = p(0, 14.6, 0);
        r.put(l, o, 0, 2.6, 0, 4.4, 3.4, 6.9, coat); r.put(l, o, -1, -1.6, 0, 3.8, 2.4, 7.1, coat); r.put(l, o, 4.2, 5.2, 0, 1.2, 3.2, 5, shirt); r.put(l, o, .4, 2.4, 0, 5.3, 1, 7.2, belt);
        r.put(l, o, 5.75, 2.4, 0, .2, 1.5, 1.7, buckle); r.put(l, o, 5.9, 2.4, 0, .12, .8, 1, belt); r.put(l, o, 0, 9.8, 0, 4.2, 4.6, 7.4, coat); r.put(l, o, 4.25, 9.4, 0, .2, 4.4, 2.2, shirt);
        for (int d = -1; d <= 1; d += 2) {
            r.put(l, o, 4.4, 8.6, d * 3, .25, 5.2, .8, times(coat, .8F));
            double[] m = mm(l, mm(rotX(-d * (d > 0 ? s.spreadR : s.spreadL)), rotZ(d > 0 ? s.raiseR : s.raiseL)));
            Vec3 arm = o.add(mv(l, 0, 13, d * 8.6));
            r.put(m, arm, 0, -4.6, 0, 2.3, 5.8, 2.4, coat); r.put(m, arm, 0, -10.2, 0, 2.6, .9, 2.7, shirt); r.put(m, arm, 0, -12.6, 0, 1.6, 1.9, 2.2, skin);
            for (int i = 0; i < 4; i++) r.put(m, arm, .2, -15.6, -1.65 + i * 1.1, .55, 1.6, .48, skin);
            r.put(m, arm, 1.9, -13, -d * 1.9, .6, 1.4, .6, skin);
        }
        Vec3 n = o.add(mv(l, .6, 14.4, 0));
        double[] h = mm(l, rotZ(-s.look));
        r.put(h, n, 0, 3.2, 0, 3.7, 3.6, 3.8, skin); r.put(h, n, 4.4, 2.7, 0, 1.1, 1.1, 1.2, nose);
        for (int d = -1; d <= 1; d += 2) {
            r.put(h, n, 3.75, 4.3, d * 1.7, .12, .45, .55, rgb(0xEDE6D9)); r.put(h, n, 3.85, 4.2, d * 1.6, .12, .3, .28, NOSE);
            r.put(h, n, 4, 5.2, d * 1.8, .35, .4, 1.1, hair); r.put(h, n, -.2, 3.2, d * 4.1, .9, 1.2, .5, nose);
        }
        r.put(h, n, 2.6, -1.6, 0, 2.2, 3.2, 4, hair); r.put(h, n, 3.4, -4.4, 0, 1.3, 1.8, 2.8, hair); r.put(h, n, 0, 1, 0, 3.9, 1.6, 4.05, hair);
        r.put(h, n, 0, 6.8, 0, 6.4, .45, 6.6, hat); r.put(h, n, 0, 8.6, 0, 3.5, 1.8, 3.6, hat); r.put(h, n, 0, 7.6, 0, 3.65, .5, 3.75, coat);
        r.put(mm(h, rotZ(.5)), n.add(mv(h, -.5, 8.6, 3.6)), 0, 2, 0, .5, 2.4, .12, shirt);
        return r.out;
    }

    /** One giant hand, palm down, its sleeve going up into the haze. */
    static List<Box> hand(Vec3 at, float yaw, double size, float curl) {
        float[] skin = rgb(0xC58D6C), coat = rgb(0x6D3A2C), shirt = rgb(0xCDBF9C);
        Rig r = new Rig(at, yaw, size, null, null);
        r.put(SQUARE, p(0, 1.3, 0), 0, 0, 0, 3.2, 1.1, 3, skin); r.put(SQUARE, p(0, 1.3, 0), 0, .9, 0, 2.4, .6, 2.2, times(skin, .95F));
        for (int i = 0; i < 4; i++) {
            double[] m = mm(rotY(-.12 * (i - 1.5)), rotZ(-curl));
            Vec3 knuckle = p(3.1, 1.2, -2.25 + i * 1.5);
            r.put(m, knuckle, 2.1, 0, 0, 2.3 - .21 * Math.abs(i - 1.5), .8, .66, skin); r.put(m, knuckle, 3.9, .55, 0, .45, .3, .5, times(skin, 1.25F));
        }
        r.put(rotY(.75), p(.6, 1, 2.8), 1.6, 0, .6, 2, .85, .8, skin);
        double[] a = rotZ(-.55);
        Vec3 wrist = p(-2.8, 1.8, 0);
        r.put(a, wrist, -2.2, 0, 0, 2.4, 1.5, 2.1, skin); r.put(a, wrist, -5.2, .1, 0, 1.2, 2.3, 2.9, shirt); r.put(a, wrist, -13, .2, 0, 7, 2.6, 3.2, coat);
        return r.out;
    }

    // ---- Small things

    /** A great hammer: {@code at} the middle of its handle, its head along {@code m}'s x. */
    static List<Box> hammer(Vec3 at, double[] m, double k) {
        List<Box> out = new ArrayList<>();
        double[][] parts = {{0, 0, .62, .05, .05}, {.72, 0, .24, .42, .24}, {.72, .42, .27, .07, .27}, {.72, -.42, .27, .07, .27}};
        float[][] cols = {WOOD, STONE, COBBLE, COBBLE};
        for (int i = 0; i < 4; i++) add(out, at.add(mv(m, parts[i][0], parts[i][1], 0).scale(k)), parts[i][2] * k, parts[i][3] * k, parts[i][4] * k, m, cols[i]);
        return out;
    }
    static List<Box> anvil(Vec3 at, float yaw) {
        List<Box> out = new ArrayList<>();
        double[] m = turned(yaw);
        add(out, at.add(0, .125, 0), .375, .125, .375, m, IRON); add(out, at.add(0, .28, 0), .25, .03, .31, m, IRON_L); add(out, at.add(0, .47, 0), .125, .16, .25, m, IRON); add(out, at.add(0, .81, 0), .3125, .19, .5, m, IRON_L);
        return out;
    }
    /** An arrow, its point at {@code to}, come the way {@code way}. */
    static List<Box> arrow(Vec3 to, Vec3 way, float[] col) {
        List<Box> out = new ArrayList<>();
        Vec3 d = norm(way);
        double[] m = along(d);
        add(out, to.subtract(d.scale(.42)), .42, .025, .025, m, col); add(out, to.subtract(d.scale(.03)), .07, .055, .055, m, COBBLE);
        add(out, to.subtract(d.scale(.74)), .11, .1, .012, m, rgb(0xE2DED6)); add(out, to.subtract(d.scale(.74)), .11, .012, .1, m, rgb(0xE2DED6));
        return out;
    }

    // ---- The little town over a great Mirage's head

    private static List<Box> town;
    /** Two houses, a tree and a tower, as at home. */
    static List<Box> town() {
        if (town != null) return town;
        List<Box> out = new ArrayList<>();
        house(out, -3.4, 0, rgb(0x8A5A34)); house(out, 3.2, .6, rgb(0x5F6F86));
        add(out, p(-.1, 1.8, 1.4), .28, 1.8, .28, SQUARE, WOOD); add(out, p(-.1, 4, 1.4), 1.3, .8, 1.3, SQUARE, rgb(0x4F7A35)); add(out, p(-.1, 5.1, 1.4), .8, .5, .8, SQUARE, rgb(0x5B8A3D));
        for (int y = 0; y < 7; y++) add(out, p(0, y + .5, -2.2), 1.1, .5, 1.1, SQUARE, y % 3 == 2 ? COBBLE : STONE);
        add(out, p(0, 7.6, -2.2), 1.4, .6, 1.4, SQUARE, rgb(0x8A5A34)); add(out, p(0, 8.6, -2.2), .8, .5, .8, SQUARE, rgb(0x8A5A34));
        return town = out;
    }
    private static void house(List<Box> out, double x, double z, float[] roof) {
        add(out, p(x, .5, z), 2.5, .5, 2.5, SQUARE, COBBLE); add(out, p(x, 2, z), 2.4, 1, 2.4, SQUARE, rgb(0xA98755)); add(out, p(x, 1, z - 2.5), .5, 1, .1, SQUARE, WOOD);
        for (int s = -1; s <= 1; s += 2) add(out, p(x + s * 1.5, 2, z - 2.45), .35, .4, .08, SQUARE, rgb(0xE9C77A));
        for (int k = 0; k < 4; k++) add(out, p(x, 3.3 + k * .72, z), 2.85, .38, 3 - k * .85, SQUARE, times(roof, 1 - .05F * k));
    }
}
