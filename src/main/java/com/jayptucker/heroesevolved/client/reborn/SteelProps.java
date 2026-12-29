package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.reborn.Held.Flat;
import com.jayptucker.heroesevolved.client.reborn.Held.Pen;
import com.jayptucker.heroesevolved.reborn.SteelGeometry;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

import static com.jayptucker.heroesevolved.reborn.SteelGeometry.PX;

/**
 * What is on Guynorman's kitchen table while he takes the steel out of somebody ({@link SteelFilm}): his tablecloth, a candle, the tweezers he does his clocks
 * with, an enamel dish, and what was Hiro's sword. That is only ever seen as a piece of itself, and one piece has a face in it.
 */
final class SteelProps {
    static final int LINEN = 0xFFEFE8D8, STRIPE = 0xFF7E98B8, BLOOD = 0xFF7C1418, WET = 0xFFA81E22, STEEL = 0xFFC3CCDA, LIGHT = 0xFFF2F6FF, DARK = 0xFF7C879C, VIOLET = 0xFFA86BFF, LILAC = 0xFFE2D2FF,
            JAM = 0xFFE07A1E, ENAMEL = 0xFFF1EFE8, RIM = 0xFF35507E, WAX = 0xFFEFE3C4, BRASS = 0xFFB59352;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SteelProps() {}

    private static float hash(int a, int b) { return MendProps.hash(a, b); }
    /** From a place in the lab's drawing to where that is. */
    interface Place { Vec3 at(double x, double y, double z); }

    // ------------------------------------------------------------------ the cloth

    private static final double WEST = 5.86, EAST = 8.12, NORTH = 24.4, SOUTH = 25.62, THICK = 2.4 * PX;
    /** Folded, and thrown along the table from his end of it as far as {@code out} (0 to 1); {@code stained}: how far what is on it has spread. */
    static void cloth(Pen pen, Place lab, float out, float stained) {
        if (out <= 0) return;
        int along = 26, across = 12;
        double end = Mth.lerp(out, WEST + .1, EAST);
        Vec3[][] at = new Vec3[along + 1][across + 1];
        for (int i = 0; i <= along; i++) for (int j = 0; j <= across; j++) {
            double x = Mth.lerp(i / (double) along, WEST, end), z = Mth.lerp(j / (double) across, NORTH, SOUTH);
            // (What has just come down still has air under it.)
            double billows = (1 - out) * .22 * Math.sin(Math.PI * i / along) + (1 - out) * .1 * (i / (double) along), folds = .006 * Math.sin(x * 9 + z * 4) + .005 * Math.sin(z * 17 - x * 3);
            at[i][j] = lab.at(x + .02 * Math.sin(z * 11), SteelGeometry.TOP + THICK + billows + folds, z + .012 * Math.sin(x * 13));
        }
        Vec3 under = lab.at((WEST + EAST) / 2, SteelGeometry.TOP - 1, (NORTH + SOUTH) / 2);
        for (int i = 0; i < along; i++) for (int j = 0; j < across; j++) {
            boolean hem = j == 1 || j == across - 2 || i == along - 2 || i == 1;
            int c = Held.times(hem ? STRIPE : LINEN, .97F + .05F * hash(i, j));
            pen.side(at[i][j], at[i + 1][j], at[i + 1][j + 1], at[i][j + 1], under, c);
        }
        for (int i = 0; i < along; i++) for (int j = 0; j <= across; j += across) edge(pen, at[i][j], at[i + 1][j], under);
        for (int j = 0; j < across; j++) for (int i = 0; i <= along; i += along) edge(pen, at[i][j], at[i][j + 1], under);
        if (stained <= 0) return;
        // Theirs, on his tablecloth: squares of it, from under their right side and out toward him.
        for (int n = 0; n < 46; n++) {
            double far = hash(n, 1), x = 6.72 + .42 * (hash(n, 2) - .5) * (1 + far), z = 25.27 + .2 * far * hash(n, 5);
            if (far > stained) continue;
            Vec3 a = lab.at(x, SteelGeometry.TOP + THICK + .012 + .0006 * n, z);
            double s = .022 + .03 * hash(n, 3);
            Vec3 e = lab.at(x + s, SteelGeometry.TOP, z).subtract(lab.at(x, SteelGeometry.TOP, z)), f = lab.at(x, SteelGeometry.TOP, z + s).subtract(lab.at(x, SteelGeometry.TOP, z));
            pen.side(a.subtract(e), a.subtract(f).add(e.scale(0)), a.add(e), a.add(f), under, 0xFF000000 | Held.mix(BLOOD, WET, hash(n, 4)));
        }
    }
    private static void edge(Pen pen, Vec3 a, Vec3 b, Vec3 heart) {
        for (int k = 0; k < 3; k++) pen.side(a.add(0, -THICK * k / 3, 0), b.add(0, -THICK * k / 3, 0), b.add(0, -THICK * (k + .86) / 3, 0), a.add(0, -THICK * (k + .86) / 3, 0), heart, Held.times(LINEN, k == 1 ? .92F : 1));
    }

    // ------------------------------------------------------------------ his candle, his tweezers and his dish

    /** So {@code many} of them, as the game has them, their foot at {@code at}; {@code time} is the room's own. */
    static void candle(Pen pen, Vec3 at, int many, boolean lit, float time) {
        double[][][] all = {{{0, 0, 6}}, {{.0625, -.0625, 6}, {-.125, 0, 5}}, {{0, .0625, 3}, {-.125, 0, 5}, {.0625, -.0625, 6}}, {{.0625, .0625, 3}, {-.125, .0625, 5}, {.0625, -.0625, 5}, {-.0625, -.125, 6}}};
        double[][] stands = all[Mth.clamp(many, 1, 4) - 1];
        for (int i = 0; i < stands.length; i++) {
            Vec3 foot = at.add(stands[i][0], 0, stands[i][1]), top = foot.add(0, stands[i][2] / 16, 0);
            pen.box(foot, top, new Vec3(1, 0, 0), .125F, .125F, WAX);
            pen.box(top, top.add(0, .03, 0), new Vec3(1, 0, 0), .02F, .02F, 0xFF2A2420);
            if (!lit) continue;
            Pen glows = pen.with(Held.BRIGHT);
            float waves = 1 + .12F * Mth.sin(time * .9F + i * 2) + .08F * Mth.sin(time * 2.1F + i);
            Vec3 lean = new Vec3(.004 * Mth.sin(time * .5F + i), 0, .004 * Mth.sin(time * .4F + 2 * i));
            glows.taper(top.add(0, .025, 0), top.add(lean).add(0, .15 * waves, 0), new Vec3(1, 0, 0), .06F, .06F, .012F, .012F, 0xFFFFA83A);
            glows.taper(top.add(0, .03, 0), top.add(lean).add(0, .1 * waves, 0), new Vec3(1, 0, 0), .066F, .036F, .012F, .012F, 0xFFFFF0B0);
        }
    }
    static Vec3 flame(Vec3 candle) { return candle.add(0, .42, 0); }

    /** A watchmaker's: long, out of the end of his hand at {@code hand} to where they meet at {@code tip}; {@code open}: how far apart that end of them is. */
    static void tweezers(Pen pen, Vec3 hand, Vec3 tip, Vec3 across, float open) {
        Vec3 way = tip.subtract(hand), side = across.subtract(way.scale(across.dot(way) / way.lengthSqr())).normalize();
        for (int s = -1; s <= 1; s += 2) {
            Vec3 a = hand.add(side.scale(.006 * s)).add(way.scale(-.12)), b = hand.add(way.scale(.45)).add(side.scale(s * (.014 + .4 * open))), c = tip.add(side.scale(s * (.0035 + open)));
            pen.taper(a, b, side, .024F, .009F, .02F, .007F, STEEL);
            pen.taper(b, c, side, .02F, .007F, .006F, .005F, LIGHT);
        }
        pen.box(hand.add(way.scale(.05)), hand.add(way.scale(.2)), side, .028F, .034F, BRASS);
    }

    /** White enamel with a blue edge, its foot at {@code at}. {@code wet}: a little of what came with it is in it. */
    static void dish(Pen pen, Vec3 at, float wet, float rings) {
        double shake = .004 * rings;
        Vec3 foot = at.add(shake, .006, 0);
        for (int i = 0; i < 4; i++) { double w = i * Math.PI / 4; Vec3 d = new Vec3(Math.cos(w), 0, Math.sin(w)); pen.box(foot.add(d.scale(-.115)), foot.add(d.scale(.115)), UP, .095F, .012F, ENAMEL); }
        for (int i = 0; i < 16; i++) {
            double w = i * Math.PI / 8;
            Vec3 d = new Vec3(Math.cos(w), 0, Math.sin(w)), t = d.cross(UP);
            Vec3 in = foot.add(d.scale(.112)), out = foot.add(d.scale(.165)).add(0, .062, 0);
            Vec3 l = t.scale(.0225), m = t.scale(.0335);
            Vec3 mid = foot.add(0, .2, 0);
            pen.side(in.subtract(l), in.add(l), out.add(m), out.subtract(m), pen.shade().of(in, mid.subtract(in).normalize(), ENAMEL));
            pen.side(in.subtract(l).add(d.scale(.008)), in.add(l).add(d.scale(.008)), out.add(m).add(d.scale(.008)), out.subtract(m).add(d.scale(.008)), foot, Held.times(ENAMEL, .9F));
            pen.box(out.subtract(m).add(d.scale(.004)), out.add(m).add(d.scale(.004)), UP, .02F, .014F, RIM);
        }
        if (wet > 0) for (int n = 0; n < 12; n++) {
            double w = hash(n, 31) * 6.283, r = .085 * Math.sqrt(hash(n, 32)) * wet, s = .009 + .012 * hash(n, 33);
            Vec3 p = foot.add(r * Math.cos(w), .0075 + .0004 * n, r * Math.sin(w));
            pen.side(p.add(-s, 0, -s), p.add(s, 0, -s), p.add(s, 0, s), p.add(-s, 0, s), foot.add(0, -1, 0), n % 3 == 0 ? WET : BLOOD);
        }
    }

    /** Where a dish has stood, for whoever is looking. */
    static void ring(Pen pen, Vec3 at, float shows) {
        for (int i = 0; i < 22; i++) {
            if (hash(i, 61) < .3F) continue;
            double w = i * Math.PI / 11, a = w + Math.PI / 12;
            Vec3 p = at.add(.112 * Math.cos(w), .004, .112 * Math.sin(w)), q = at.add(.112 * Math.cos(a), .004, .112 * Math.sin(a)), r = at.add(.126 * Math.cos(a), .004, .126 * Math.sin(a)), s = at.add(.126 * Math.cos(w), .004, .126 * Math.sin(w));
            pen.side(p, q, r, s, at.add(0, -1, 0), (int) (190 * shows) << 24 | BLOOD & 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ what was a sword

    /** One of the pieces in them, from {@code base} at the skin out to {@code tip}: {@code rings}: it has been touched, and answers. */
    static void stuck(Pen pen, Vec3 base, Vec3 tip, Vec3 down, float wide, float thick, float rings, int seed) {
        Vec3 way = tip.subtract(base);
        if (way.lengthSqr() < 1e-7) return;
        Vec3 out = way.normalize(), side = down.subtract(out.scale(down.dot(out))).normalize(), flat = out.cross(side);
        Vec3 in = base.subtract(out.scale(.02));
        int steel = Held.mix(STEEL, LILAC, rings);
        Pen lit = rings > .02F ? pen.with((at, n, c) -> Held.mix(pen.shade().of(at, n, c), c, rings)) : pen;
        // The back of the blade, the ridge, and the edge that is still an edge; and the end where it broke.
        slab(lit, in, tip.subtract(out.scale(wide * (.2 + .5 * hash(seed, 1)))), side, flat, wide * .5F, 0, thick, steel);
        slab(lit, in, tip, side, flat, 0, wide * .34F, thick * .8F, Held.mix(STEEL, LIGHT, .35F));
        slab(lit, in, tip.subtract(out.scale(wide * .3)), side, flat, wide * .34F, wide * .5F, thick * .3F, LIGHT);
        Pen glows = pen.with(Held.BRIGHT);
        // Where it goes in there is a thread of light.
        Vec3 l = side.scale(wide * .62), m = flat.scale(thick * .9);
        glows.side(base.subtract(l).subtract(m), base.add(l).subtract(m), base.add(l).add(m), base.subtract(l).add(m), Held.times(BLOOD, .7F));
        if (rings > .02F) glows.box(base.subtract(l), base.add(l), flat, thick * (.3F + rings), .006F, Held.mix(VIOLET, LILAC, rings));
    }
    /** Between {@code from} and {@code to} of the way across it: the first of them on the back's side when it is more. */
    private static void slab(Pen pen, Vec3 a, Vec3 b, Vec3 side, Vec3 flat, float from, float to, float thick, int c) {
        float s = to > from ? 1 : -1, lo = Math.min(from, to), hi = Math.max(from, to);
        Vec3 off = side.scale(s * (lo + hi) / 2);
        pen.box(a.add(off), b.add(off), flat, hi - lo, thick, c);
    }

    /** The seam one of them leaves, across {@code at} on the skin. {@code bright}: as it shuts; the scar of it stays. */
    static void seam(Pen pen, Vec3 at, Vec3 along, Vec3 out, float length, float bright, float shut, int seed) {
        if (shut <= 0) return;
        Vec3 across = along.cross(out).normalize(), p = at.add(along.scale(-length / 2)).add(out.scale(.004));
        int c = Held.mix(Held.mix(0xFF7A4A50, 0xFF9C8FB8, .4F), LILAC, bright);
        Pen glows = pen.with(Held.BRIGHT);
        for (int i = 0; i < 4; i++) {
            Vec3 q = at.add(along.scale(length * ((i + 1) / 4.0 - .5))).add(across.scale(i == 3 ? 0 : .013 * (hash(seed, i) - .5) * 2)).add(out.scale(.004));
            (bright > .05F ? glows : pen).box(p, q, out, .006F + .006F * bright, .003F, c);
            p = q;
        }
        if (bright > .02F) for (int ring = 0; ring < 3; ring++) {
            Vec3 l = along.scale(length * (.5 + .16 * ring)), m = across.scale(.018 + .02 * ring), o = at.add(out.scale(.0025 - .0006 * ring));
            glows.side(o.subtract(l), o.subtract(m), o.add(l), o.add(m), (int) (bright * (90 - 26 * ring)) << 24 | VIOLET & 0xFFFFFF);
        }
    }

    /** A face as somebody has it, and the hair over it: eight by eight. */
    static int @Nullable [] face(String name) {
        try (var in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png")); NativeImage skin = NativeImage.read(in)) {
            int[] out = new int[64];
            for (int i = 0; i < 64; i++) {
                int under = skin.getPixelRGBA(8 + i % 8, 8 + i / 8), over = skin.getPixelRGBA(40 + i % 8, 8 + i / 8), c = over >>> 24 > 128 ? over : under;
                out[i] = 0xFF000000 | (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255;
            }
            return out;
        } catch (IOException gone) { HeroesEvolved.LOGGER.warn("No face of {} for the steel", name, gone); return null; }
    }

    /** How long the piece that comes out is, and how wide. */
    static final double LONG = .1, WIDE = .056;
    /**
     * The piece, flat before whoever looks at {@code on}: the back of the blade on top, its edge below, and a break at both ends. {@code face}: what it has
     * in it, {@code seen} of it (0 to 1), {@code off} so far to one side of the middle; {@code glare}: where a light goes over it, from -1 to 1 and out of sight
     * past them. {@code fine}: how many squares it is of from end to end.
     */
    static void piece(Pen pen, Flat on, int @Nullable [] face, float seen, float off, float glare, float blood, int fine) {
        side(pen, on, face, seen, off, glare, blood, fine, 0);
        side(pen, new Flat(on.on(0, 0, -.01), on.right(), on.up(), on.out()), null, 0, 0, -3, blood * .6F, 14, 1);
        // It has a thickness.
        for (int j = 0; j < 6; j++) {
            float v0 = j / 6F, v1 = (j + 1) / 6F;
            pen.side(spot(on, left(v0), v0, 0), spot(on, left(v0), v0, -.01), spot(on, left(v1), v1, -.01), spot(on, left(v1), v1, 0), on.at(), Held.mix(DARK, VIOLET, .35F));
            pen.side(spot(on, right(v0), v0, 0), spot(on, right(v0), v0, -.01), spot(on, right(v1), v1, -.01), spot(on, right(v1), v1, 0), on.at(), Held.mix(DARK, VIOLET, .35F));
        }
        pen.side(spot(on, left(0), 0, 0), spot(on, right(0), 0, 0), spot(on, right(0), 0, -.01), spot(on, left(0), 0, -.01), on.at(), STEEL);
        pen.side(spot(on, left(1), 1, 0), spot(on, right(1), 1, 0), spot(on, right(1), 1, -.01), spot(on, left(1), 1, -.01), on.at(), LIGHT);
    }
    private static void side(Pen pen, Flat on, int @Nullable [] face, float seen, float off, float glare, float blood, int fine, int back) {
        int nx = fine, ny = Math.max(5, Math.round(fine * (float) (WIDE / LONG)));
        Vec3 out = back == 0 ? on.out() : on.out().scale(-1);
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            float u = (i + .5F) / nx, v = (j + .5F) / ny;
            if (u < left(v) || u > right(v)) continue;
            int c = steel(u, v, i, j);
            if (face != null && seen > 0) {
                // (From the brows to under the nose: as much of anybody as there is room for. It is as wide as the face, and the steel is not quite flat.)
                float x = (u - .5F + off + .006F * Mth.sin(v * 9)) * 8.4F + 4, y = (v - .5F) * 8.4F * (float) (WIDE / LONG) + 4.15F;
                int in = x >= 0 && x < 8 && y >= 0 && y < 8 ? face[(int) y * 8 + (int) x] : 0xFF10121C;
                // It is steel first: there is only ever as much of a face in it as the light it is in gives back, most in the flat of it and least along the edge.
                float gives = seen * (v > hamon(u) ? .42F : v < .09F ? .3F : .8F) * (1 - .55F * Mth.clamp((Math.abs(u - .5F) - .3F) / .2F, 0, 1)), line = .95F + .08F * hash(7, j), slope = v < .3F ? 1.06F - .5F * (v - .09F) : .84F + .22F * (v - .3F);
                c = Held.mix(c, Held.times(in, .74F * line * slope, .8F * line * slope, line * slope), gives);
            }
            float shine = Mth.clamp(1 - Math.abs(u * 1.0F + v * .5F - .75F - glare * 1.1F) * 4, 0, 1);
            c = Held.mix(c, 0xFFFFFFFF, shine * shine);
            if (blood > 0 && u > right(v) - .03F - .13F * hash(i / 2, 77) * blood * (.4F + v)) c = Held.mix(c, hash(i, j) > .8F ? WET : BLOOD, .92F);
            Vec3 a = at(on, i, j, nx, ny), b = at(on, i + 1, j, nx, ny), d = at(on, i + 1, j + 1, nx, ny), e = at(on, i, j + 1, nx, ny);
            pen.side(a, b, d, e, pen.shade().of(a, out, c) & 0xFFFFFF | 0xFF000000);
        }
    }
    private static Vec3 at(Flat on, int i, int j, int nx, int ny) { return spot(on, i / (float) nx, j / (float) ny, 0); }
    private static Vec3 spot(Flat on, float u, float v, double out) { return on.on((u - .5) * LONG, (.5 - v) * WIDE, out); }
    /** Where it broke, at so far down it. */
    private static float left(float v) { return .02F + .11F * v + (v > .3F && v < .55F ? .035F : 0) + .012F * Mth.sin(v * 31); }
    private static float right(float v) { return .97F - .15F * (1 - v) - (v > .62F ? .05F * (v - .62F) / .38F : 0) + .014F * Mth.sin(v * 27 + 1); }
    /** The line that is left along the edge of a blade by the clay it was hardened in. */
    private static float hamon(float u) { return .77F + .035F * Mth.sin(u * 23) + .02F * Mth.sin(u * 51 + 1); }
    private static int steel(float u, float v, int i, int j) {
        float grain = .97F + .05F * hash(i / 5, j) + .02F * Mth.sin(u * 40 + v * 7);
        if (v < .09F) return Held.times(DARK, 1.1F * grain);
        if (v > hamon(u)) return Held.times(LIGHT, grain * (v > .95F ? 1.05F : .97F));
        // The ridge along it, where the light changes.
        float slope = v < .3F ? 1.04F - .5F * (v - .09F) : .74F + .28F * (v - .3F);
        return Held.times(STEEL, slope * grain * .92F, slope * grain * .95F, slope * grain);
    }

    // ------------------------------------------------------------------ their shirt

    /**
     * {@code skin} with the shirt pulled up off the belly, under {@code as}, for as long as a film has it ({@link #forget}). What is under a shirt is the colour of
     * whoever's face it is. Null if it can't be read.
     */
    static @Nullable ResourceLocation bared(ResourceLocation skin, ResourceLocation as) {
        try {
            GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(skin).getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || h < 64 || w > 1024 || h > 1024) return null;
            NativeImage image = new NativeImage(w, h, false);
            image.downloadTexture(0, false);
            int k = w / 64, r = 0, g = 0, b = 0;
            int[][] cheeks = {{9, 13}, {14, 13}, {9, 14}, {14, 14}, {11, 13}, {12, 13}};
            for (int[] at : cheeks) { int c = image.getPixelRGBA(at[0] * k + k / 2, at[1] * k + k / 2); r += c & 255; g += c >> 8 & 255; b += c >> 16 & 255; }
            r /= cheeks.length; g /= cheeks.length; b /= cheeks.length;
            // Round the body: its right side, its front, its left side and its back, in the skin's own order.
            for (int x = 16; x < 40; x++) for (int y = 21; y < 32; y++) {
                float shade = .95F + .07F * hash(x, y);
                boolean front = x >= 20 && x < 28;
                if (y == 21) {
                    // The hem of it, rolled.
                    for (int i = 0; i < k * k; i++) { int px = x * k + i % k, py = y * k + i / k, c = image.getPixelRGBA(px, py); image.setPixelRGBA(px, py, c & 0xFF000000 | (int) ((c >> 16 & 255) * .62F) << 16 | (int) ((c >> 8 & 255) * .62F) << 8 | (int) ((c & 255) * .62F)); }
                    continue;
                }
                if (front && (x == 23 || x == 24) && y < 28) shade *= .95F;
                if (front && (y == 23 || y == 26) && x != 23 && x != 24) shade *= .94F;
                if (front && x == 24 && y == 29) shade *= .72F;
                if (!front) shade *= .92F;
                if (y == 22) shade *= .84F;
                for (int i = 0; i < k * k; i++) image.setPixelRGBA(x * k + i % k, y * k + i / k, 0xFF000000 | Math.min(255, (int) (b * shade)) << 16 | Math.min(255, (int) (g * shade)) << 8 | Math.min(255, (int) (r * shade)));
            }
            Minecraft.getInstance().getTextureManager().register(as, new DynamicTexture(image));
            return as;
        } catch (RuntimeException unread) {
            HeroesEvolved.LOGGER.debug("Couldn't read {} to pull the shirt up", skin, unread);
            return null;
        }
    }
    static void forget(ResourceLocation as) { Minecraft.getInstance().getTextureManager().release(as); }
}
