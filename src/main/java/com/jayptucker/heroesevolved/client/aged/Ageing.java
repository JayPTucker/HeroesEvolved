package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.entropy.Stuff;
import net.minecraft.util.Mth;

/**
 * What going old looks like, for everything Entropy touches (docs/entropy.md): bodies, armour, held things and blocks are
 * all painted by {@link #tone}, a pixel at a time, by how far behind the edge the pixel is. Green is going and only ever a
 * thin crust; brown is ready to break; warm grey is done. One palette, so it reads as one power everywhere.
 */
public final class Ageing {
    public static final int VERD_L = 0xB9E6CD, VERD = 0x74C2A2, VERD_D = 0x2F6D5B, RUST_L = 0xA06A45, RUST = 0x74462C, RUST_D = 0x3D2719,
            ASH_L = 0xADA79D, ASH = 0x7F7971, ASH_D = 0x494541, LEAF = 0x755435, LEAF_L = 0x9A7448, LEAF_D = 0x3B2A1B, EARTH = 0x5D432C, EARTH_L = 0x86663F, EARTH_D = 0x2A1D13;
    /** How wide the green crust is, and how far behind it green flecks are still turning, in blocks. */
    public static final float EDGE = .12F, FLECKS = .14F, SETTLED = EDGE + FLECKS;
    /** {@link #tone}: the edge hasn't reached this pixel. */
    public static final int FRESH = -1;
    /** An open hand in half pixels, seven by seven, fingers up. */
    public static final String[] HAND = {"X.X.X..", "X.X.X..", "XXXXX.X", "XXXXXXX", "XXXXXX.", ".XXXX..", ".XXX..."};

    private Ageing() {}

    /** Whether the hand covers this point of its print, in half pixels: {@code x} across, {@code y} up from the middle of the palm. */
    public static boolean inHand(float x, float y) {
        int i = Mth.floor(x + 3.5F), j = Mth.floor(3.5F - y);
        return j >= 0 && j < 7 && i >= 0 && i < 7 && HAND[j].charAt(i) == 'X';
    }

    // ---- Noise

    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }
    private static float at(int s, int x, int y, int z) { return hash(s + y * 131 + z * 8191, x + y * 57 + z * 911); }
    /** Smooth noise, 0 to 1. */
    public static float noise(int s, double x, double y, double z) {
        int i = Mth.floor(x), j = Mth.floor(y), k = Mth.floor(z);
        float u = ease((float) (x - i)), v = ease((float) (y - j)), w = ease((float) (z - k));
        return Mth.lerp(w, Mth.lerp(v, Mth.lerp(u, at(s, i, j, k), at(s, i + 1, j, k)), Mth.lerp(u, at(s, i, j + 1, k), at(s, i + 1, j + 1, k))),
                Mth.lerp(v, Mth.lerp(u, at(s, i, j, k + 1), at(s, i + 1, j, k + 1)), Mth.lerp(u, at(s, i, j + 1, k + 1), at(s, i + 1, j + 1, k + 1))));
    }
    private static float ease(float f) { return f * f * (3 - 2 * f); }
    /** How far the edge runs ahead or hangs back at a spot (blocks), so it is never a clean curve. */
    public static float ragged(double x, double y, double z) { return (noise(5, x * 4.4, y * 4.4, z * 4.4) - .5F) * .34F + (noise(9, x * 13, y * 13, z * 13) - .5F) * .12F; }
    /** Blotches, 0 to 1. */
    public static float mottle(double x, double y, double z) { return noise(21, x * 7, y * 7, z * 7) * .65F + noise(23, x * 17, y * 17, z * 17) * .35F; }

    // ---- Colour

    public static int mix(int a, int b, float k) {
        k = Mth.clamp(k, 0, 1);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255)), l = Math.round(Mth.lerp(k, a & 255, b & 255));
        return r << 16 | g << 8 | l;
    }
    public static int dim(int c, float k) {
        return Math.min(255, Math.round((c >> 16 & 255) * k)) << 16 | Math.min(255, Math.round((c >> 8 & 255) * k)) << 8 | Math.min(255, Math.round((c & 255) * k));
    }
    /** How light a colour is, 0 to 1. */
    public static float light(int c) { return ((c >> 16 & 255) * .35F + (c >> 8 & 255) * .5F + (c & 255) * .15F) / 255F; }
    public static float[] rgb(int c) { return new float[]{(c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F}; }
    /** For a {@code NativeImage}, which keeps its bytes the other way round. */
    public static int abgr(int rgb, int alpha) { return alpha << 24 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255; }

    /** The colour a pixel of this stuff, {@code base} when new, ends up. {@code h2}, {@code m}: its own noise and blotch. */
    public static int old(Stuff of, int base, float h2, float m) {
        float l = light(base);
        return switch (of) {
            case IRON -> dim(m < .4F ? mix(RUST_D, RUST, m / .4F * .9F) : mix(RUST, RUST_L, (m - .4F) * 1.5F), .5F + .85F * l);
            case COPPER -> dim(m < .45F ? mix(VERD_D, 0x5F8F72, m / .45F) : mix(0x5F8F72, 0x8FB79A, (m - .45F) * 1.1F), .7F + .4F * l);
            case STONE -> dim(mix(mix(base, EARTH, .62F), 0x8B7458, m * .7F), (.72F + .5F * l) * (m < .36F && h2 > .55F ? .55F : 1));
            case WOOD -> dim(mix(LEAF_D, LEAF, .25F + .85F * m), (.55F + .95F * l) * (m < .42F && h2 > .6F ? .6F : 1));
            // Diamond and its kind don't rust: the shine goes, and they craze.
            case HARD -> h2 > .82F ? ASH_D : mix(dim(base, .5F), h2 < .3F ? RUST_D : ASH, .35F + .3F * m);
            case NEVER -> h2 > .85F ? 0x2E2512 : mix(dim(base, .55F), 0x5A4A22, .4F + .4F * m);
            // Skin, cloth, leather and bone go brown and papery, like a leaf in winter.
            // Its own lights and darks are kept, or a face goes blank; the dark spots come in patches, never a sprinkle.
            default -> {
                float k = l * 1.35F + (m - .5F) * .42F - .04F;
                int c = k < .3F ? mix(LEAF_D, LEAF, k / .3F * .8F) : k < .62F ? mix(mix(LEAF_D, LEAF, .8F), LEAF_L, (k - .3F) / .32F) : mix(LEAF_L, 0xC2A272, (k - .62F) / .45F);
                yield dim(mix(c, base, .16F), m < .34F && h2 > .5F ? .62F : m > .7F && h2 > .7F ? 1.12F : 1);
            }
        };
    }

    /** Dust and ash, blotched. */
    public static int ash(float m, float h2) { return h2 > .9F ? mix(ASH, ASH_D, .65F) : m < .4F ? mix(ASH_D, ASH, .3F + m) : mix(ASH, ASH_L, (m - .4F) * 1.5F); }

    /**
     * A pixel's colour with the edge {@code b} blocks past it (below 0: not there yet), or {@link #FRESH}. {@code dead}, 0
     * to 1, is how grey the edge has gone since it ran out of anything new; {@code spent} how far the pixel has gone from
     * ready to done.
     */
    public static int tone(Stuff of, int base, float b, float h1, float h2, float h3, float m, float dead, float spent) {
        if (b < -.05F) return FRESH;
        if (b < 0) return mix(base, ASH_D, .3F * (1 + b / .05F));
        int c;
        if (b < EDGE) {
            c = h1 < .18F ? VERD_D : h1 < .55F ? VERD : VERD_L;
            if (dead > 0) c = mix(c, h1 < .5F ? ASH : ASH_L, dead);
        } else if (b < SETTLED && h3 > (b - EDGE) / FLECKS) c = dead > 0 ? mix(VERD_D, ASH_D, dead) : h1 < .6F ? VERD_D : VERD;
        else c = old(of, base, h2, m);
        return spent > 0 ? mix(c, ash(m, h2), spent) : c;
    }
}
