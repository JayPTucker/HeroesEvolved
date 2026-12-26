package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.NightFilm;
import com.jayptucker.heroesevolved.reborn.NightGeometry;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Six;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Stage;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The light of the main street in the two films of the night Guynorman comes to town ({@link NightFilm}, on {@link NightGeometry}'s beats): each
 * of its lamps throws a cone on the road that can be seen from the other end of it, stutters before it goes, and leaves its wire glowing a moment
 * after. And under the last of them to come back there is a little gold in the air, sinking, and something violet that has just shut.
 */
final class StreetArt {
    private static final float[] WARM = rgb(0xFFC777), WIRE = rgb(0xFF6A2A), GOLD = rgb(0xFFCF6A), PALE = rgb(0xFFF0C8), VIOLET = rgb(0x9A5CFF);

    private StreetArt() {}

    static boolean live() { return NightFilm.shows(0) != null; }

    static void drawLive(Canvas c) {
        Stage stage = NightFilm.shows(c.partial());
        if (stage == null) return;
        float t = NightFilm.t(c.partial());
        for (int i = 0; i < stage.street().lamps().size(); i++) {
            float on = NightFilm.first() ? goes(t - stage.goes(i), i) : comes(t - stage.comes(i), i), wire = NightFilm.first() ? t - stage.goes(i) : -1;
            Vec3 lamp = Vec3.atCenterOf(stage.street().lamps().get(i));
            if (c.glow() && on > .01F) lit(c, lamp, stage.street().high(stage.down(i)), on, i);
            if (c.glow() && wire >= 0 && wire < 12) Radiance.glow(c, lamp, .22F, WIRE, .9F * (1 - wire / 12), .4F, .2F, i);
        }
        if (!NightFilm.first() && t >= Six.LAST) taken(c, stage.under(stage.last()), t - Six.LAST);
    }

    /** How bright a lamp is that goes out at 0. */
    private static float goes(float t, int i) { return t >= 0 ? 0 : t < -7 ? 1 : hash(311 + i, (int) Math.floor(t / 1.5F)) > .5F ? 1 : .35F; }
    /** And one that comes on then. */
    private static float comes(float t, int i) { return t < 0 ? 0 : t < 5 ? hash(317 + i, (int) Math.floor(t / 1.2F)) > .45F ? 1 : .25F : 1; }

    private static void lit(Canvas c, Vec3 lamp, double road, float on, int i) {
        Vec3 foot = new Vec3(lamp.x, road + .04, lamp.z);
        Radiance.glow(c, lamp, .95F, WARM, .75F * on, .7F, .25F, i * 1.7F);
        Radiance.shaft(c, lamp.add(0, -.2, 0), foot, .3F, 1.9F, WARM, .2F * on, 1.6F, .8F, i * 3.1F);
        c.disc(foot, Canvas.UP, 2.5F, WARM, .2F * on, 0);
    }

    /** What is left where somebody ought to be. */
    private static void taken(Canvas c, Vec3 foot, float t) {
        float open = .75F * (1 - Canvas.smooth(2, 15, t));
        if (open > .01F) {
            FreighterArt.lens(c, foot.add(0, .1, 0), 2.7, open, Math.min(1, open * 4), c.time());
            if (c.glow()) Radiance.lamp(c, foot.add(0, 1.4, 0), 6, VIOLET, .8F * open, true, 0, 5);
        }
        if (!c.glow()) return;
        // It hangs a while where they stood, and comes down.
        for (int i = 0; i < 46; i++) {
            float a = hash(401, i) * Mth.TWO_PI, r = .12F + .5F * hash(403, i), high = 2.1F * hash(407, i) - t * (.008F + .014F * hash(409, i)), fade = 1 - Canvas.smooth(40 + 30 * hash(411, i), 76, t);
            if (high < .02F || fade <= 0) continue;
            float drift = Mth.sin(c.time() * .06F + i * 1.7F) * .07F;
            c.glow(foot.add(Mth.cos(a) * r + drift, high, Mth.sin(a) * r - drift), .03F + .03F * hash(413, i), i % 3 == 0 ? PALE : GOLD, fade * (.6F + .4F * Mth.sin(c.time() * .3F + i * 2.3F)));
        }
        c.glow(foot.add(0, 1, 0), .9F, GOLD, .18F * (1 - Canvas.smooth(10, 60, t)));
    }
}
