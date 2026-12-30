package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.regeneration.Growth;
import net.minecraft.util.Mth;

/**
 * What each growth looks like on a part of a body, as boxes, in the part's own space: x the way they face, y up, z to the side, in
 * model pixels from the middle of the part. {@link GrowthLayer} puts them on a player and {@code RegenArt} on anything else, so
 * bone's the same bone wherever it is.
 */
public final class GrowthModel {
    public static final float[] BLOOD = c(0xb5202f), SKIN = c(0xf5b5a4), BONE = c(0xece5d2), CHAR = c(0x1e1816), EMBER = c(0xff7a30), PLATE = c(0xb9857c), BARB = c(0x3a2c30),
            BITTER = c(0x2c4a1e), VENOM = c(0x9bd03a), MEAT = c(0x8e2a30), LIVID = c(0x646650);
    private GrowthModel() {}

    /** A box: its middle, half its size, and which way its three sides point (nine numbers, or null for straight). {@code lit} glows by itself. */
    public interface Sink { void box(float x, float y, float z, float a, float b, float c, float[] turn, float[] colour, boolean lit); }

    static float[] c(int v) { return new float[] {(v >> 16 & 255) / 255F, (v >> 8 & 255) / 255F, (v & 255) / 255F}; }
    static float[] by(float[] c, float k) { return new float[] {Math.min(1, c[0] * k), Math.min(1, c[1] * k), Math.min(1, c[2] * k)}; }
    static float[] mix(float[] a, float[] b, float k) { return new float[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])}; }
    public static float hash(int i, int s) { int h = i * 374761393 + s * 668265263; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535F; }
    private static float[] rotZ(float a) { float s = Mth.sin(a), k = Mth.cos(a); return new float[] {k, s, 0, -s, k, 0, 0, 0, 1}; }
    private static float[] rotX(float a) { float s = Mth.sin(a), k = Mth.cos(a); return new float[] {1, 0, 0, 0, k, s, 0, -s, k}; }
    /** Its long side along (x, y, z). */
    private static float[] along(float x, float y, float z) {
        float l = Mth.sqrt(x * x + y * y + z * z), f = Mth.sqrt(x * x + z * z);
        x /= l; y /= l; z /= l;
        if (f < 1e-4F) return rotZ(Mth.HALF_PI);
        float sx = -z / (f / l), sz = x / (f / l);
        return new float[] {x, y, z, y * sz, z * sx - x * sz, -y * sx, sx, 0, sz};
    }
    public static float[] colour(Growth k) { return switch (k) { case CHAR -> EMBER; case PLATE -> PLATE; case BONE -> BONE; case BARBS -> BARB; case BITTER -> VENOM; }; }
    /** What it's made of, rather than what it does: what drops off when it sheds. */
    public static float[] matter(Growth k) { return switch (k) { case CHAR -> CHAR; case BITTER -> BITTER; default -> colour(k); }; }

    /** Open: a red mark with the inside of them in it, {@code w} of the way there. */
    public static void wound(Sink to, float hx, float hy, float hz, float w) {
        if (w < .03F) return;
        to.box(hx * .55F, -.8F, hz * .3F, hx * .55F + .12F, 2.4F * w, hz * .75F + .1F, null, BLOOD, false);
        to.box(hx * .6F, -1.2F, hz * .3F, hx * .55F + .2F, 1.2F * w, hz * .35F, null, by(BLOOD, .45F), false);
    }
    /** Shut, and new. */
    public static void skin(Sink to, float hx, float hy, float hz, float n) {
        if (n > .03F) to.box(hx * .5F, -.8F, hz * .25F, hx * .6F + .16F, 2.6F * n, hz * .8F + .14F, null, SKIN, false);
    }

    /**
     * One growth: {@code a} of the way out, {@code big} how much of it there is, {@code trunk} on the body and not a limb. {@code clock} in
     * ticks, for what's still hot in it.
     */
    public static void growth(Sink to, Growth kind, boolean trunk, float hx, float hy, float hz, float a, float big, float clock) {
        if (a < .03F) return;
        float g = a * big, beat = .6F + .4F * Mth.sin(clock * .2F);
        int zf = trunk ? 2 : 1;
        switch (kind) {
            case CHAR -> {
                to.box(0, trunk ? 1 : -2, 0, hx + .35F * a, (trunk ? 4.4F : 4) * a, hz + .35F * a, null, CHAR, false);
                for (int i = 0; i < 7 * zf; i++) {
                    float y = (trunk ? 4.5F : 1.4F) - 1.15F * (i % 7), s = i % 2 == 0 ? -1 : 1;
                    to.box((hash(i, 2) - .3F) * hx * 1.4F, y, s * hz * (.5F + .5F * hash(i, 3)), (.7F + .8F * hash(i, 4)) * g, .7F * g, (.7F + .7F * hash(i, 5)) * g, rotZ(hash(i, 7) - .5F), by(CHAR, 1.3F + hash(i, 6)), false);
                }
                float[] hot = by(EMBER, .7F + .5F * beat);
                for (int i = 0; i < 5 * zf; i++) {
                    float y = (trunk ? 3.6F : .8F) - 1.5F * (i % 5);
                    to.box(hx + .42F * a, y, (hash(i, 8) - .5F) * hz * 1.3F, .05F, .7F * a, .14F, rotX(hash(i, 9) * 2 - 1), hot, true);
                    to.box((hash(i, 8) - .5F) * hx, y - .6F, (i % 2 == 0 ? 1 : -1) * (hz + .42F * a), .14F, .7F * a, .05F, null, hot, true);
                }
            }
            case PLATE -> {
                for (int i = 0; i < 4; i++) {
                    float y = (trunk ? 4.4F : 1.6F) - (trunk ? 2.6F : 2.2F) * i, w = .55F + .14F * i;
                    float[] col = mix(PLATE, BONE, .12F + .2F * (i % 2));
                    to.box(.15F, y, 0, (hx + w) * Math.min(1, a), 1.25F * g, hz + w * a, rotZ(.1F), col, false);
                    to.box(hx + w, y - 1.05F * g, 0, .35F * g, .3F, hz + w, null, by(col, .62F), false);
                }
            }
            case BONE -> {
                if (trunk) for (int i = 0; i < 4; i++) for (int s = -1; s < 2; s += 2) {
                    to.box(hx + .35F, 4 - 2.1F * i, s * 2, .55F * a, .62F * g, 2 * a, rotX(s * .2F), by(BONE, .95F + .06F * (i % 2)), false);
                    to.box(0, 4 - 2.1F * i, s * (hz + .35F), hx * a, .55F * g, .5F * a, null, by(BONE, .9F), false);
                } else {
                    to.box(0, -5, 0, hx + 1.3F * g - .3F, 2.1F * g, hz + 1.3F * g - .3F, null, BONE, false);
                    to.box(.4F, -1.6F, 0, hx + .45F * a, 2 * a, hz + .3F * a, null, by(BONE, .9F), false);
                    to.box(-.3F, .9F, 0, hx + .95F * a, .95F * g, hz + .95F * a, null, BONE, false);
                    for (int i = 0; i < 3; i++) to.box(hx + 1.2F * g, -4.2F - .9F * (i % 2), (i - 1) * 1.5F, .75F * g, .62F * g, .55F * g, null, by(BONE, 1.05F), false);
                    to.box(-hx - .8F * g, 1.2F, 0, 1.3F * g, .5F, .5F, rotZ(-.7F), by(BONE, .95F), false);
                }
            }
            case BARBS -> {
                to.box(0, trunk ? 0 : -2, 0, hx + .12F, (trunk ? 5 : 3.6F) * a, hz + .12F, null, mix(PLATE, BARB, .7F), false);
                int n = 16 * zf;
                for (int i = 0; i < n; i++) {
                    float r = i * 2.4F, nx = Mth.cos(r), ny = trunk ? .35F : -.15F, nz = Mth.sin(r), y = (trunk ? 5 : 1.4F) - (trunk ? 10 : 6.6F) * ((i + .5F) / n), l = (1.2F + .9F * hash(i, 4)) * g;
                    float[] turn = along(nx, ny, nz);
                    to.box(nx * (hx + l * .5F), y - l * .2F, nz * (hz + l * .5F), l, .34F, .34F, turn, i % 3 == 0 ? by(BARB, 1.6F) : BARB, false);
                    to.box(nx * (hx + l * 1.6F), y + ny * l * .9F - l * .2F, nz * (hz + l * 1.6F), .5F * l, .17F, .17F, turn, BONE, false);
                }
            }
            case BITTER -> {
                to.box(0, trunk ? 0 : -2, 0, hx + .08F, (trunk ? 5.4F : 3.9F) * a, hz + .08F, null, LIVID, false);
                float[] glow = mix(BITTER, VENOM, .25F + .6F * (float) Math.pow(.5F + .5F * Mth.sin(clock * .22F), 3));
                for (int i = 0; i < 6 * zf; i++) {
                    float y = (trunk ? 4.4F : 1) - 1.35F * (i % 6), s = i % 2 == 0 ? -1 : 1, z = trunk ? (i < 6 ? 2 : -2) : 0;
                    to.box(hx + .14F, y, z + s * .5F, .1F, .95F * a, .24F, rotX(s * .6F), glow, true);
                    to.box(s * .5F, y, (i % 4 < 2 ? 1 : -1) * (hz + .14F), .24F, .95F * a, .1F, rotZ(s * .6F), glow, true);
                }
            }
        }
    }
}
