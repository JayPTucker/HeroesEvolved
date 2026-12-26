package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.ReunionFilm;
import com.jayptucker.heroesevolved.reborn.ReunionGeometry;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The ball of string Peter is winding when Claire comes in ({@link ReunionFilm}, on {@link ReunionGeometry}'s beats): a loose end
 * from one hand to it while he winds; and when he hears her it goes down, and rolls the length of the aisle to her feet, letting
 * out string behind it. Nothing else in that shop is drawn: the rest is people.
 */
final class ReunionArt {
    private static final float[] STRING = rgb(0xD8C7A0), SHADE = rgb(0xA8925F), PALE = rgb(0xEFE3C4);

    private ReunionArt() {}

    static boolean live() { return ReunionFilm.shows(0) != null; }

    static void drawLive(Canvas c) {
        PictureHouse.Spot shop = ReunionFilm.shows(c.partial());
        if (shop == null) return;
        float t = ReunionFilm.t(c.partial());
        if (t >= ReunionGeometry.SEES) return;
        Vec3 ball = ReunionGeometry.ball(t), at = shop.at(ball.x, ball.y, ball.z), way = shop.at(12, 1, 3).subtract(shop.at(12, 1, 4));
        float yaw = (float) Mth.atan2(way.x, way.z), over = (float) (ReunionGeometry.rolled(t) / ReunionGeometry.BALL), r = (float) ReunionGeometry.BALL;
        if (c.solid()) {
            // Lumpy, not a cube: three boxes through one another, each turned its own way, and turning over as it goes.
            c.box(at, r * .82F, r * .82F, r * .82F, yaw, over, .3F, STRING, 1);
            c.box(at, r * .8F, r * .8F, r * .8F, yaw + .8F, over + .7F, .9F, PALE, 1);
            c.box(at, r * .84F, r * .7F, r * .84F, yaw + .4F, over + 1.6F, 1.5F, SHADE, 1);
            return;
        }
        if (!c.soft()) return;
        int n = 18;
        Vec3[] line = new Vec3[n + 1];
        if (t < ReunionGeometry.DROPS) {
            // Off the ball, up round his other hand, which goes round it.
            float turn = t * Mth.TWO_PI / 15;
            Vec3 hand = ReunionGeometry.HIS.add(-.14 + .1 * Mth.cos(turn), 1.24 + .1 * Mth.sin(turn), .5);
            for (int i = 0; i <= n; i++) { double k = i / (double) n; Vec3 p = ball.lerp(hand, k); line[i] = shop.at(p.x, p.y - .07 * Math.sin(k * Math.PI), p.z); }
        } else {
            // Out along the floor behind it, in the way it went.
            for (int i = 0; i <= n; i++) {
                Vec3 p = ReunionGeometry.ball(Mth.lerp(i / (float) n, ReunionGeometry.DROPS, t));
                line[i] = shop.at(p.x + .03 * Mth.sin(i * 1.7F), p.y < 1.3 ? 1.012 : p.y, p.z);
            }
        }
        float[] w = new float[n + 1], a = new float[n + 1];
        java.util.Arrays.fill(w, .011F);
        java.util.Arrays.fill(a, 1);
        c.ribbon(line, w, STRING, a);
    }
}
