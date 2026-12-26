package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.client.reborn.Held.Flat;
import com.jayptucker.heroesevolved.client.reborn.Held.Pen;
import com.jayptucker.heroesevolved.client.reborn.Held.Shade;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.MendGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What Peter's hands have hold of at the end of Chapter Two ({@link MendFilm}), and what of it is still there afterwards ({@code reborn/Bedside}): a lantern, a
 * jar with what was in Guynorman in it, blankets, a plate, a bandage, and the door of a stove.
 */
final class MendProps {
    static final int HIS = 0xFFD9AE8C, CUFF = 0xFF7D7466, HERS = 0xFFECC8A6, DENIM = 0xFF5B6F8E;
    private static final int IRON = 0xFF35323A, BRASS = 0xFFB08A46, LINEN = 0xFFE9E0CC, CHINA = 0xFFEDE7DA, EDGE = 0xFF6C8FB4, MEAT = 0xFF7A4326, GRAVY = 0xFF4B2615, POTATO = 0xFFD9B25E, PEA = 0xFF5E9A34,
            VIOLET = 0xFF9A5CFF, LILAC = 0xFFDCC4FF, STOVE = 0xFF2A282D, SCAR = 0xFFC46F66;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private MendProps() {}

    static float hash(int a, int b) { int n = a * 374761393 + b * 668265263; n = (n ^ n >>> 13) * 1274126177; return ((n ^ n >>> 16) & 0xFFFF) / 65535F; }

    // ------------------------------------------------------------------ light

    /** A lamp: where it is, how much of it there is, and its colour as three numbers that are 1 for white. */
    record Lamp(Vec3 at, float much, float r, float g, float b) {}
    static Lamp oil(Vec3 at, float much) { return new Lamp(at, much, 1.2F, 1, .7F); }
    /** By these, and otherwise by {@code dark}: how much of a colour there is with none of them on it. */
    static Shade by(float dark, Lamp... lamps) {
        return (at, n, c) -> {
            float r = dark * 1.04F, g = dark * .95F, b = dark * .92F;
            for (Lamp l : lamps) {
                Vec3 to = l.at.subtract(at);
                double far = Math.max(.02, to.length());
                // (What it doesn't reach isn't black: there are walls round it, and they give some of it back.)
                float k = l.much * (float) (Math.max(0, .42 + .58 * n.dot(to) / far) / (1 + .5 * far * far));
                r += k * l.r; g += k * l.g; b += k * l.b;
            }
            return Held.times(c, r, g, b);
        };
    }

    // ------------------------------------------------------------------ the lantern

    /** Hung by its ring at {@code ring}, {@code much} of a flame in it; {@code size} 1 is as big as the game's own. */
    static void lantern(Pen pen, Vec3 ring, float size, float much, float swing) {
        Vec3 down = new Vec3(Mth.sin(swing), -Mth.cos(swing), 0), side = new Vec3(0, 0, 1), over = down.cross(side);
        java.util.function.DoubleFunction<Vec3> on = d -> ring.add(down.scale(d * size));
        // Its ring, its hat, the glass with what burns in it, four bars and a foot.
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = a + Math.PI / 4;
            pen.box(ring.add(over.scale(.05 * size * Math.sin(a))).add(down.scale(size * (.05 - .05 * Math.cos(a)))), ring.add(over.scale(.05 * size * Math.sin(b))).add(down.scale(size * (.05 - .05 * Math.cos(b)))), side, .014F * size, .014F * size, IRON);
        }
        pen.taper(on.apply(.1), on.apply(.15), side, .1F * size, .1F * size, .26F * size, .26F * size, IRON);
        pen.box(on.apply(.15), on.apply(.18), side, .3F * size, .3F * size, IRON);
        int flame = Held.mix(0xFF5A3014, 0xFFFFE2A0, Mth.clamp(much, 0, 1)), heart = Held.mix(0xFF7A3A12, 0xFFFFFBE6, Mth.clamp(much, 0, 1));
        pen.with(Held.BRIGHT).box(on.apply(.18), on.apply(.44), side, .235F * size, .235F * size, flame);
        for (int i = 0; i < 4; i++) {
            Vec3 at = side.scale((i & 1) == 0 ? -.125 * size : .125 * size).add(over.scale((i & 2) == 0 ? -.125 * size : .125 * size));
            pen.box(on.apply(.17).add(at), on.apply(.45).add(at), side, .03F * size, .03F * size, IRON);
            Vec3 out = ((i & 1) == 0 ? side : over).scale((i & 2) == 0 ? .119 * size : -.119 * size), across = (i & 1) == 0 ? over : side;
            pen.with(Held.BRIGHT).side(on.apply(.24).add(out).add(across.scale(.05 * size)), on.apply(.24).add(out).add(across.scale(-.05 * size)), on.apply(.42).add(out).add(across.scale(-.07 * size)), on.apply(.42).add(out).add(across.scale(.07 * size)), heart);
        }
        pen.box(on.apply(.44), on.apply(.5), side, .3F * size, .3F * size, IRON);
        pen.box(on.apply(.2).add(over.scale(.16 * size)), on.apply(.2).add(over.scale(.2 * size)), side, .05F * size, .05F * size, BRASS);
    }
    /** Where the light of it comes from. */
    static Vec3 flame(Vec3 ring, float size) { return ring.add(0, -.32 * size, 0); }

    // ------------------------------------------------------------------ the jar

    /** Its foot is at {@code foot}. What is in it is what was in him. */
    static void jar(Pen pen, Vec3 foot, float turn, float time, float size) {
        Vec3 a = new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), b = new Vec3(-a.z, 0, a.x);
        float s = size, beat = .82F + .18F * Mth.sin(time * .21F);
        Vec3 heart = foot.add(0, .13 * s + .006 * Mth.sin(time * .09F), 0), lean = UP.add(a.scale(.32)).add(b.scale(.14)).normalize();
        Vec3 tip = heart.add(lean.scale(.105 * s)), tail = heart.add(lean.scale(-.095 * s)), waist = heart.add(lean.scale(-.02 * s));
        Vec3 u = lean.cross(b).normalize(), v = lean.cross(u);
        Pen bright = pen.with(Held.BRIGHT);
        for (int i = 0; i < 5; i++) {
            double t0 = i * Math.PI * .4 + time * .01, t1 = t0 + Math.PI * .4;
            Vec3 p = waist.add(u.scale(.034 * s * Math.cos(t0))).add(v.scale(.034 * s * Math.sin(t0))), q = waist.add(u.scale(.034 * s * Math.cos(t1))).add(v.scale(.034 * s * Math.sin(t1)));
            int c = Held.times(Held.mix(VIOLET, LILAC, i * .23F), beat);
            bright.side(p, q, tip, tip, c);
            bright.side(p, q, tail, tail, Held.times(c, .8F));
        }
        // The glass: only its edges, where the light gets hold of it.
        double r = .095 * s;
        Vec3[] at = new Vec3[8];
        for (int i = 0; i < 8; i++) { double w = i * Math.PI / 4; at[i] = a.scale(r * Math.cos(w)).add(b.scale(r * Math.sin(w))); }
        for (int i = 0; i < 8; i++) {
            Vec3 p = foot.add(at[i]), q = foot.add(at[(i + 1) % 8]);
            bright.side(p, q, q.add(0, .24 * s, 0), p.add(0, .24 * s, 0), Held.times(i % 2 == 0 ? 0x40E6DCFF : 0x26CFC2F0, .9F));
            if (i % 2 == 0) bright.side(p.scale(1), p.add(at[i].scale(.02)).add(b.scale(.008 * s)), p.add(b.scale(.008 * s)).add(0, .23 * s, 0), p.add(0, .23 * s, 0), 0x90FFF6EC);
        }
        pen.box(foot, foot.add(0, .012 * s, 0), a, .17F * s, .17F * s, 0xFFB9B4C6);
        // Marmalade, it says. The lid is hers.
        pen.box(foot.add(0, .235 * s, 0), foot.add(0, .285 * s, 0), a, .2F * s, .2F * s, 0xFFC0443A);
        for (int i = 0; i < 4; i++) pen.box(foot.add(a.scale((-.075 + .05 * i) * s)).add(0, .283 * s, 0), foot.add(a.scale((-.075 + .05 * i) * s)).add(0, .288 * s, 0), a, .024F * s, .196F * s, i % 2 == 0 ? LINEN : 0xFFC0443A);
        Vec3 label = foot.add(b.scale(-.098 * s)).add(0, .1 * s, 0);
        pen.box(label.add(0, -.045 * s, 0), label.add(0, .045 * s, 0), b, .105F * s, .004F * s, LINEN);
        pen.box(label.add(b.scale(-.003 * s)).add(0, -.02 * s, 0), label.add(b.scale(-.003 * s)).add(0, .018 * s, 0), b, .042F * s, .004F * s, 0xFFE08A2A);
    }

    // ------------------------------------------------------------------ every blanket in town

    /** How high he is under them, in the barn's own numbers, at so far along him and so far from the middle of him. */
    private static double lies(double x, double z, double thick) {
        double[][] top = {{10.02, 1.04}, {10.2, 1.74}, {10.45, 1.84}, {10.9, 1.8}, {11.25, 1.68}, {11.55, 1.6}, {11.8, 1.9}, {12.1, 2.12}, {12.4, 2.35}, {12.6, 2.6}, {12.75, 2.96}, {13.0, 3.1}, {13.3, 3.12}};
        double y = top[top.length - 1][1];
        for (int i = 0; i + 1 < top.length; i++) if (z < top[i + 1][0]) { double k = Mth.clamp((z - top[i][0]) / (top[i + 1][0] - top[i][0]), 0, 1); y = Mth.lerp(k, top[i][1], top[i + 1][1]); break; }
        // (One over another comes down farther out as well, or the one below would show through where they are steep.)
        double off = Math.abs(x - 6.42), falls = MendGeometry.smooth(.86 + thick, 1.3 + thick, off);
        return Math.max(1.02 + thick, Mth.lerp(falls, y, 1.02) + thick + .03 * Math.sin(x * 9 + z * 5) * (1 - falls) + .02 * Math.sin(z * 13 - x * 4));
    }
    private static final int[][] PATCHES = {{0xFF8E4A3C, 0xFFB5764A, 0xFF6E3B34, 0xFFC79A62}, {0xFF4C6480, 0xFF6F8AA0, 0xFF39506B, 0xFF93A9B4}, {0xFFC9A24E, 0xFF7E9462, 0xFFB65C4A, 0xFFE4D6B4, 0xFF56748C, 0xFFD98E54}};
    /** All of them, and the last of them drawn up so far: 0 over his feet, and 1 under his chin. */
    static void blankets(Pen pen, Site site, double up) {
        blanket(pen, site, 0, 5.2, 7.62, 10.0, 11.75, 0);
        blanket(pen, site, 1, 5.08, 7.54, 10.8, 12.3, .045);
        blanket(pen, site, 2, 5.05, 7.79, 10.4, top(up), .1);
    }
    /** Where the edge of the last one is, along him. */
    static double top(double up) { return Mth.lerp(up, 11.2, 12.9); }
    /** A point of that edge, {@code off} from the middle of it. */
    static Vec3 edge(double up, double off) { double z = top(up); return new Vec3(6.42 + off, lies(6.42 + off, z, .125), z); }
    private static void blanket(Pen pen, Site site, int which, double x0, double x1, double z0, double z1, double thick) {
        int across = 14, along = Math.max(4, (int) Math.round((z1 - z0) / .135));
        Vec3[][] at = new Vec3[along + 1][across + 1];
        for (int j = 0; j <= along; j++) for (int i = 0; i <= across; i++) {
            double x = Mth.lerp(i / (double) across, x0, x1), z = Mth.lerp(j / (double) along, z0, z1) + .03 * Math.sin(i * 1.3 + which);
            // (What is drawn up is in folds where it was.)
            at[j][i] = MendGeometry.at(site, new Vec3(x, lies(x, z, thick), z));
        }
        int[] of = PATCHES[which];
        for (int j = 0; j < along; j++) for (int i = 0; i < across; i++) {
            int c = which == 2 ? of[(int) (hash(i / 2 + 7, j / 2 + 3) * of.length) % of.length] : of[(i / 3 + (which == 1 ? j / 3 : 0)) % of.length];
            if (which == 2 && (i % 2 == 0 ^ j % 2 == 0)) c = Held.times(c, .93F);
            if (j == along - 1) c = Held.times(LINEN, .95F);
            Vec3 a = at[j][i], b = at[j][i + 1], d = at[j + 1][i + 1], e = at[j + 1][i];
            pen.side(a, b, d, e, a.add(d).scale(.5).add(0, -1, 0), c);
        }
        // Its edge has a thickness.
        for (int i = 0; i < across; i++) { Vec3 a = at[along][i], b = at[along][i + 1]; pen.side(a, b, b.add(0, -.05, 0), a.add(0, -.05, 0), at[along - 1][i], LINEN); }
    }

    // ------------------------------------------------------------------ supper

    /** The good china, level, with its middle at {@code at}. */
    static void plate(Pen pen, Vec3 at, float yaw, float size, boolean eaten) {
        float s = size;
        Vec3 a = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)), b = new Vec3(-a.z, 0, a.x);
        for (int i = 0; i < 4; i++) { double w = i * Math.PI / 4; Vec3 d = a.scale(Math.cos(w)).add(b.scale(Math.sin(w))); pen.box(at.add(d.scale(-.31 * s)), at.add(d.scale(.31 * s)), UP, .256F * s, .03F * s, CHINA); }
        for (int i = 0; i < 16; i++) {
            double w = i * Math.PI / 8;
            Vec3 d = a.scale(Math.cos(w)).add(b.scale(Math.sin(w))), t = d.cross(UP);
            pen.box(at.add(d.scale(.315 * s)).add(t.scale(-.064 * s)).add(0, .024 * s, 0), at.add(d.scale(.315 * s)).add(t.scale(.064 * s)).add(0, .024 * s, 0), UP, .05F * s, .02F * s, i % 2 == 0 ? EDGE : CHINA);
        }
        if (eaten) return;
        Vec3 meat = at.add(a.scale(-.07 * s)).add(b.scale(.05 * s)).add(0, .045 * s, 0), long_ = a.scale(.86).add(b.scale(.5)).normalize();
        pen.box(meat.add(long_.scale(-.12 * s)), meat.add(long_.scale(.12 * s)), UP, .18F * s, .06F * s, MEAT);
        pen.box(meat.add(long_.scale(-.09 * s)).add(0, .034 * s, 0), meat.add(long_.scale(.07 * s)).add(0, .034 * s, 0), UP, .13F * s, .012F * s, GRAVY);
        pen.box(at.add(a.scale(.05 * s)).add(b.scale(-.16 * s)).add(0, .045 * s, 0), at.add(a.scale(.16 * s)).add(b.scale(-.12 * s)).add(0, .045 * s, 0), UP, .1F * s, .07F * s, POTATO);
        pen.box(at.add(a.scale(-.11 * s)).add(b.scale(-.17 * s)).add(0, .04 * s, 0), at.add(a.scale(-.02 * s)).add(b.scale(-.2 * s)).add(0, .04 * s, 0), UP, .085F * s, .06F * s, POTATO);
        for (int i = 0; i < 9; i++) { Vec3 pea = at.add(a.scale((.12 + .11 * hash(61, i)) * s)).add(b.scale((.02 + .16 * hash(62, i)) * s)).add(0, (.03 + .02 * (i % 2)) * s, 0); pen.box(pea.add(0, -.015 * s, 0), pea.add(0, .015 * s, 0), a, .032F * s, .032F * s, PEA); }
    }

    // ------------------------------------------------------------------ her arm

    /** Her forearm from {@code elbow} to {@code wrist}, {@code up} being the top of it; and its bandage, {@code off} of it off (0 to 1), the end of it at {@code pulls}. */
    static void arm(Pen pen, Vec3 elbow, Vec3 wrist, Vec3 up, float off, Vec3 pulls) {
        Vec3 way = wrist.subtract(elbow), dir = way.normalize(), side = dir.cross(up).normalize(), top = side.cross(dir).normalize();
        pen.taper(elbow, wrist, top, .12F, .11F, .092F, .08F, HERS);
        // Her sleeve, pushed up; and her hand, which is open.
        pen.box(elbow.add(dir.scale(-.12)), elbow.add(dir.scale(.05)), top, .15F, .14F, 0xFF2E3B50);
        pen.box(elbow.add(dir.scale(.035)), elbow.add(dir.scale(.065)), top, .158F, .148F, 0xFF3D4C64);
        pen.hand(Flat.of(wrist.add(dir.scale(.052)), dir, top), true, new float[] {.22F, .26F, .32F, .4F, .3F}, elbow, HERS, HERS);
        // It is long, and it has healed: that is what a scar is.
        Vec3[] cut = new Vec3[7];
        for (int i = 0; i < 7; i++) cut[i] = elbow.add(way.scale(.3 + .085 * i)).add(side.scale(.012 * Math.sin(i * 2.1) + .02 - .006 * i)).add(top.scale(.0515 - .0018 * i));
        for (int i = 0; i < 6; i++) pen.box(cut[i], cut[i + 1], top, .013F - .001F * Math.abs(i - 2.5F), .006F, i % 2 == 0 ? SCAR : 0xFFD48A7C);
        for (int i = 1; i < 6; i++) pen.box(cut[i].add(side.scale(-.017)), cut[i].add(side.scale(.017)), top, .005F, .005F, 0xFFCC8478);
        int turns = 9;
        float left = turns * (1 - off);
        for (int i = 0; i < turns; i++) {
            if (i >= left) break;
            double k = .2 + .072 * i;
            Vec3 at = elbow.add(way.scale(k)), lean = dir.scale(.036).add(side.scale(i % 2 == 0 ? .008 : -.008));
            pen.box(at.subtract(lean), at.add(lean), top, .134F - .003F * i, .122F - .003F * i, i % 2 == 0 ? LINEN : 0xFFD9CDB4);
        }
        if (off <= 0 || off >= 1) return;
        // What is off of it, from the last turn that is on, round and up to his hand.
        double turn = (left - Math.floor(left)) * Math.PI * 2;
        Vec3 from = elbow.add(way.scale(.2 + .072 * Math.max(0, Math.floor(left)))).add(side.scale(.07 * Math.cos(turn))).add(top.scale(.065 * Math.sin(turn)));
        strip(pen, from, pulls, dir, .05F, .1 + .1 * off);
    }
    /** Cloth between two places, with a belly in it. */
    static void strip(Pen pen, Vec3 from, Vec3 to, Vec3 wide, float w, double sags) {
        int n = 10;
        Vec3 was = from;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n;
            Vec3 at = from.lerp(to, k).add(0, -sags * 4 * k * (1 - k), 0), half = wide.scale(w / 2);
            pen.side(was.subtract(half), was.add(half), at.add(half), at.subtract(half), was.add(0, -1, 0), i % 2 == 0 ? LINEN : 0xFFDDD2BC);
            was = at;
        }
    }

    // ------------------------------------------------------------------ hers, in the armchair

    /** Up over her knees, along her lap and up her front: x and y in the shop's own numbers. */
    private static final double[][] LAP = {{11.62, 6.1}, {11.6, 6.45}, {11.64, 6.78}, {11.82, 6.88}, {12.08, 6.9}, {12.2, 7.02}, {12.24, 7.22}, {12.3, 7.36}};
    /** Where the edge of it is when it is up so far, {@code off} the middle of her. */
    static Vec3 hem(double up, double off) {
        double at = Mth.lerp(up, 3.2, LAP.length - 1);
        int i = Math.min(LAP.length - 2, (int) at);
        return new Vec3(Mth.lerp(at - i, LAP[i][0], LAP[i + 1][0]), Mth.lerp(at - i, LAP[i][1], LAP[i + 1][1]) + .02, 4.5 + off);
    }
    /** Her own blanket, over her knees, and drawn {@code up} so far. */
    static void over(Pen pen, Site site, double up) {
        int across = 10, along = 14;
        Vec3[][] at = new Vec3[along + 1][across + 1];
        double end = Mth.lerp(up, 3.2, LAP.length - 1);
        for (int j = 0; j <= along; j++) for (int i = 0; i <= across; i++) {
            double w = end * j / along, z = 4.5 + (i / (double) across - .5) * (.98 - .12 * w / LAP.length);
            int n = Math.min(LAP.length - 2, (int) w);
            double x = Mth.lerp(w - n, LAP[n][0], LAP[n + 1][0]), y = Mth.lerp(w - n, LAP[n][1], LAP[n + 1][1]), side = Math.abs(i / (double) across - .5) * 2;
            at[j][i] = MendGeometry.at(site, new Vec3(x + .03 * Math.sin(i * 1.9 + j), y + .015 * Math.sin(i * 2.3 - j * 1.3) - .1 * Math.pow(side, 6), z));
        }
        Vec3 in = MendGeometry.at(site, new Vec3(12.5, 6.4, 4.5));
        for (int j = 0; j < along; j++) for (int i = 0; i < across; i++) {
            int c = j == along - 1 ? LINEN : (i / 2 + j / 2) % 2 == 0 ? 0xFF7F8FA6 : (i / 2) % 2 == 0 ? 0xFFB9A07A : 0xFF9A5B50;
            pen.side(at[j][i], at[j][i + 1], at[j + 1][i + 1], at[j + 1][i], in, c);
        }
    }

    // ------------------------------------------------------------------ the stove

    /** Where the block of it is ({@code at}: the middle of its foot), its front looking {@code out}; its door so far open, and what burns in it. */
    static void stove(Pen pen, Vec3 at, Vec3 out, float open, float fire, float time) {
        Vec3 side = out.cross(UP), back = out.scale(-1);
        java.util.function.Function<double[], Vec3> on = p -> at.add(side.scale(p[0])).add(0, p[1], 0).add(out.scale(p[2]));
        Vec3 heart = at.add(0, .45, 0);
        Pen dark = pen;
        // Its legs, its body round the mouth of it, its top, and the pipe.
        for (int i = 0; i < 4; i++) { double x = (i & 1) == 0 ? -.36 : .36, z = (i & 2) == 0 ? -.34 : .34; dark.box(on.apply(new double[] {x, 0, z}), on.apply(new double[] {x, .14, z}), out, .1F, .1F, STOVE); }
        dark.box(on.apply(new double[] {-.42, .5, -.02}), on.apply(new double[] {-.29, .5, -.02}), out, .76F, .82F, STOVE);
        dark.box(on.apply(new double[] {.29, .5, -.02}), on.apply(new double[] {.42, .5, -.02}), out, .76F, .82F, STOVE);
        dark.box(on.apply(new double[] {0, .12, -.02}), on.apply(new double[] {0, .22, -.02}), out, .62F, .82F, STOVE);
        dark.box(on.apply(new double[] {0, .72, -.02}), on.apply(new double[] {0, .88, -.02}), out, .62F, .82F, STOVE);
        dark.box(on.apply(new double[] {0, .88, 0}), on.apply(new double[] {0, .94, 0}), out, .94F, .92F, Held.times(STOVE, 1.25F));
        dark.box(on.apply(new double[] {0, .94, -.2}), on.apply(new double[] {0, 2.2, -.2}), out, .2F, .2F, STOVE);
        // In it: bricks that have been hot for years, a bed of what is left, and what is on that.
        Pen glows = pen.with(Held.BRIGHT);
        float beat = .8F + .12F * Mth.sin(time * .31F) + .08F * Mth.sin(time * .83F);
        int wall = Held.times(Held.mix(0xFF140A08, 0xFF7A3014, fire), beat);
        glows.side(on.apply(new double[] {-.29, .22, -.36}), on.apply(new double[] {.29, .22, -.36}), on.apply(new double[] {.29, .72, -.36}), on.apply(new double[] {-.29, .72, -.36}), wall);
        for (int s = -1; s <= 1; s += 2) glows.side(on.apply(new double[] {.288 * s, .22, -.36}), on.apply(new double[] {.288 * s, .22, .36}), on.apply(new double[] {.288 * s, .72, .36}), on.apply(new double[] {.288 * s, .72, -.36}), Held.times(wall, .8F));
        for (int i = 0; i < 26; i++) {
            double x = -.25 + .5 * hash(i, 1), z = -.3 + .5 * hash(i, 2);
            float hot = (.35F + .65F * hash(i, 3)) * (.7F + .3F * Mth.sin(time * (.1F + .2F * hash(i, 4)) + i));
            glows.box(on.apply(new double[] {x, .2, z}), on.apply(new double[] {x, .25 + .05 * hash(i, 5), z}), out, .09F, .08F, Held.mix(0xFF2A100A, 0xFFFF7A22, hot * (.35F + .65F * fire)));
        }
        glows.box(on.apply(new double[] {-.24, .3, -.14}), on.apply(new double[] {.25, .31, -.08}), UP, .1F, .1F, Held.mix(0xFF2C1810, 0xFF9A3E14, .4F * beat));
        glows.box(on.apply(new double[] {-.2, .31, -.27}), on.apply(new double[] {.22, .29, -.23}), UP, .1F, .1F, Held.mix(0xFF2C1810, 0xFF8A3410, .5F * beat));
        flames(glows, on.apply(new double[] {0, .32, -.2}), side, out, .5F, .34F * fire, time, 9);
        // The door of it, with its slots, on the hinge at the left.
        double a = open * 2.05;
        Vec3 hinge = on.apply(new double[] {.31, .47, .42}), way = side.scale(-Math.cos(a)).add(out.scale(Math.sin(a))), face = way.cross(UP);
        dark.box(hinge.add(way.scale(.01)), hinge.add(way.scale(.62)), face, .52F, .05F, Held.times(STOVE, 1.35F));
        for (int i = 0; i < 4; i++) { Vec3 slot = hinge.add(way.scale(.18 + .09 * i)); for (int s = -1; s <= 1; s += 2) glows.side(slot.add(face.scale(.027 * s)).add(0, -.1, 0), slot.add(way.scale(.035)).add(face.scale(.027 * s)).add(0, -.1, 0), slot.add(way.scale(.035)).add(face.scale(.027 * s)).add(0, .08, 0), slot.add(face.scale(.027 * s)).add(0, .08, 0), Held.mix(0xFF160C0A, 0xFFFF9A3C, (.35F + .5F * fire) * beat * (1 - open * .7F))); }
        dark.box(hinge.add(way.scale(.54)).add(face.scale(-.05)), hinge.add(way.scale(.6)).add(face.scale(-.05)), face, .05F, .06F, BRASS);
    }
    /** Fire as the game has it: squares of it, going up. */
    static void flames(Pen bright, Vec3 foot, Vec3 side, Vec3 out, float wide, float high, float time, int columns) {
        if (high < .01F) return;
        for (int row = 0; row < 2; row++) for (int i = 0; i < columns; i++) {
            float x = (i + .5F) / columns - .5F, n = .5F + .5F * Mth.sin(time * (.33F + .13F * (i % 3)) + i * 2.4F + row * 1.7F) * Mth.sin(time * .19F + i * 1.1F + row), tall = high * (1.15F - 1.5F * Math.abs(x)) * (.4F + .75F * n);
            Vec3 at = foot.add(side.scale(x * wide)).add(out.scale(row * .07));
            float w = wide / columns * .98F;
            bright.box(at, at.add(0, tall, 0), out, w, .02F, row == 0 ? 0xFFF2701C : 0xFFFFA82E);
            bright.box(at.add(out.scale(.012)), at.add(out.scale(.012)).add(0, tall * .52, 0), out, w * .8F, .02F, 0xFFFFE07A);
        }
    }
}
