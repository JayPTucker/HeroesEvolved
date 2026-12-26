package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.SupperFilm;
import com.jayptucker.heroesevolved.reborn.SupperGeometry;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;

/**
 * The light in Guynorman's kitchen ({@link SupperFilm}, on {@link SupperGeometry}'s beats). On the evenings that have a sun it comes in
 * low at his west windows and crosses the table while the hours go by. Afterwards there is one candle, until he puts it out. And what
 * he keeps in the drawer answers him when he looks at it: a hair of violet all round the front of it, and a thin sheet let out over
 * the floor; the second time it goes on coming, as far as her chair, and up over the hand with the scarf in it.
 */
final class SupperArt {
    private static final float[] VIOLET = rgb(0x9A5CFF), PALE = rgb(0xE2CCFF), SUN = rgb(0xFFB25C), FIRE = rgb(0xFFC36B), WICK = rgb(0xFFF3D0), HAZE = rgb(0x8C94AE);
    /** Half the width of the drawer's front and half its height, and how far out over the floor its light reaches. */
    private static final double WIDE = .44, HIGH = .4, REACHES = 1.7;
    /** His west windows: where each begins and ends, their foot and their head, and the wall's inner face. */
    private static final double[][] WINDOWS = {{23.08, 24.92}, {27.08, 28.92}};
    private static final double SILL = 2.05, LINTEL = 3.95, WALL = 2.02;

    private SupperArt() {}

    static boolean live() { return SupperFilm.shows(0) != null; }

    static void drawLive(Canvas c) {
        PictureHouse.Spot lab = SupperFilm.shows(c.partial());
        if (lab == null || !c.glow()) return;
        float t = SupperFilm.t(c.partial());
        drawer(c, lab, t);
        int now = remembered(t), going = going(t);
        if (now >= 0) sun(c, lab, now, (t - evening(now)) / EVENINGS.get(now).lasts());
        else if (going >= 0) sun(c, lab, goes(going), EVENINGS.get(goes(going)).kept() / EVENINGS.get(goes(going)).lasts());
        if (t >= ALONE - 1 && t < PINCHED) candle(c, lab, t);
        else if (t >= PINCHED && t < TURNS) smoke(c, lab, t - PINCHED);
    }

    // ------------------------------------------------------------------ the sun

    /** Low at the west windows as an evening goes on ({@code k}, 0 to 1): it comes further in the lower it gets, and then it is gone. */
    private static void sun(Canvas c, PictureHouse.Spot lab, int evening, float k) {
        float much = evening == 0 ? 1 : evening == 4 ? .6F : 0;
        if (much <= 0) return;
        float bright = much * (1 - .7F * k * k);
        // How far along the floor it goes for every block it comes down, and to the south meanwhile.
        double along = 2.1 + 3.4 * k, aside = -.5 + 1.1 * k;
        for (double[] w : WINDOWS) for (int half = 0; half < 2; half++) {
            // Each half of a window lets in one soft shaft, and what comes to the table lies along it.
            double z = Mth.lerp(.27 + .46 * half, w[0], w[1]), middle = (SILL + LINTEL) / 2, down = middle - TOP;
            Vec3 from = lab.at(WALL, middle, z), to = lab.at(WALL + down * along, TOP, z + down * aside), on = to.add(to.subtract(from).normalize().scale(.6));
            Radiance.shaft(c, from, on, .62F, .72F, SUN, .42F * bright, 2, .55F, evening * 3.1F + half + (float) w[0]);
            for (int i = 0; i < 4; i++) {
                double u = (i - 1.5) * .62;
                c.disc(lab.at(WALL + down * along + u * along * .5, TOP + .012, z + down * aside + u * aside * .5), Canvas.UP, .74F, SUN, .17F * bright, 0);
            }
            if (half == 1) continue;
            // Dust, going nowhere.
            for (int i = 0; i < 16; i++) {
                double in = Canvas.hash(41, i) * 1.7, x = WALL + in * along, y = LINTEL - Canvas.hash(43, i) * 1.5 - in * .8;
                double across = Mth.lerp(Canvas.hash(47, i), w[0], w[1]) + in * aside;
                float drift = Mth.sin(c.time() * .021F + i * 2.1F);
                if (y > TOP) c.glow(lab.at(x + drift * .16, y + .05 * drift, across), .022F, WICK, .35F * bright * (.5F + .5F * Mth.sin(c.time() * .05F + i)));
            }
        }
    }

    // ------------------------------------------------------------------ the candle

    private static void candle(Canvas c, PictureHouse.Spot lab, float t) {
        float flicker = 1 + .06F * Mth.sin(t * .9F) + .04F * Mth.sin(t * 2.3F), low = 1 - Mth.clamp((t - (PINCHED - 5)) / 5, 0, 1);
        Vec3 at = lab.at(FLAME.x, FLAME.y, FLAME.z);
        c.glow(at, .055F * flicker, WICK, low);
        c.glow(at.add(0, .05, 0), .1F * flicker, FIRE, .9F * low);
        c.glow(at, 1.1F * flicker, FIRE, .2F * low);
        c.glow(at, 2.6F, FIRE, .1F * low);
        c.disc(lab.at(FLAME.x, TOP + .014, FLAME.z), Canvas.UP, 1.25F * flicker, FIRE, .34F * low, 0);
    }

    /** It goes up from the wick a little way, and there is less and less of it. */
    private static void smoke(Canvas c, PictureHouse.Spot lab, float age) {
        float left = 1 - Mth.clamp((age - 14) / 40, 0, 1);
        if (left <= 0) return;
        int n = 14;
        Vec3[] up = new Vec3[n];
        float[] width = new float[n], alpha = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), high = u * Math.min(1.15F, age * .055F);
            up[i] = lab.at(FLAME.x + .07 * u * Mth.sin(high * 6 - age * .13F), FLAME.y - .1 + high, FLAME.z + .06 * u * Mth.sin(high * 4.4F - age * .1F + 1));
            width[i] = .014F + .05F * u;
            alpha[i] = .34F * left * (1 - u) * Math.min(1, i * .5F);
        }
        c.ribbon(up, width, HAZE, alpha);
    }

    // ------------------------------------------------------------------ the drawer

    private static void drawer(Canvas c, PictureHouse.Spot lab, float t) {
        float glow = glows(t);
        if (glow <= .01F) return;
        Vec3 front = KEPT;
        double x = front.x - .012;
        Vec3[] corner = {lab.at(x, front.y - HIGH, front.z - WIDE), lab.at(x, front.y - HIGH, front.z + WIDE), lab.at(x, front.y + HIGH, front.z + WIDE), lab.at(x, front.y + HIGH, front.z - WIDE)};
        for (int i = 0; i < 4; i++) {
            float bright = i == 0 ? 1 : .55F;
            c.line(corner[i], corner[(i + 1) % 4], .05F, VIOLET, .55F * glow * bright, .55F * glow * bright);
            c.line(corner[i], corner[(i + 1) % 4], .016F, PALE, glow * bright, glow * bright);
        }
        // Out along the boards, wider and fainter the further it gets.
        double floor = FLOOR - .05;
        for (int i = 0; i < 7; i++) {
            double k = (i + .5) / 7 - .5;
            Vec3 from = lab.at(x, floor, front.z + k * 2 * WIDE), to = lab.at(x - REACHES * (1 - .5 * Math.abs(k)), floor, front.z + k * 3.6 * WIDE);
            c.line(from, to, .13F, VIOLET, .26F * glow, 0);
        }
        c.glow(lab.at(x - .1, front.y - HIGH, front.z), .5F, VIOLET, .3F * glow);
        float creeps = creeps(t);
        if (creeps > 0) comes(c, lab, t, creeps, glow);
    }

    /** Over the floor to her chair, in threads that find their own way there; and it is on him. */
    private static void comes(Canvas c, PictureHouse.Spot lab, float t, float k, float glow) {
        Vec3 from = new Vec3(KEPT.x - .1, FLOOR + .015, KEPT.z), to = new Vec3(HERS_TO_SIT.x + .1, FLOOR + .015, HERS_TO_SIT.z + .5);
        for (int s = 0; s < 6; s++) {
            int n = 18;
            Vec3[] way = new Vec3[n];
            float[] width = new float[n], alpha = new float[n];
            float late = Canvas.hash(61, s) * .25F, on = Mth.clamp((k - late) / (1 - late), 0, 1);
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F) * on;
                double bow = Math.sin(u * Math.PI) * (Canvas.hash(63, s) - .5) * 2.2, side = .12 * Math.sin(u * 9 + s * 1.7 + t * .06);
                way[i] = lab.at(Mth.lerp(u, from.x, to.x) - bow * .7 + side, from.y + .002 * s, Mth.lerp(u, from.z + (Canvas.hash(65, s) - .5) * .8, to.z) - bow * .7 + side);
                width[i] = .035F + .10F * u;
                alpha[i] = (.75F - .45F * u) * glow * (1 - Mth.clamp((i / (n - 1F) - .82F) / .18F, 0, 1) * (1 - on));
            }
            c.ribbon(way, width, VIOLET, alpha);
            for (int i = 0; i < n; i++) { width[i] *= .28F; alpha[i] *= .9F; }
            c.ribbon(way, width, PALE, alpha);
        }
        // Up the legs of the chair, and on the hand that has the scarf in it.
        float up = Mth.clamp((k - .85F) / .15F, 0, 1);
        if (up <= 0) return;
        c.disc(lab.at(to.x, FLOOR + .02, to.z - .3), Canvas.UP, 1.1F * up, VIOLET, .4F * glow * up, 0);
        c.glow(lab.at(HERS_TO_SIT.x + .25, 1.9, HERS_TO_SIT.z + .45), .95F, VIOLET, .30F * glow * up);
        c.glow(lab.at(9.85, TOP + .15, 24.95), .4F, VIOLET, .5F * glow * up);
    }
}
