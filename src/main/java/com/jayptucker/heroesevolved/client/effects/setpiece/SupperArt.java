package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.SupperFilm;
import com.jayptucker.heroesevolved.reborn.SupperGeometry;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * What answers Guynorman from the drawer he keeps the piece of the sword in, when he looks at it ({@link SupperFilm}, on
 * {@link SupperGeometry}'s beats): a hair of violet light all round the front of it, brightest along the foot, and a thin sheet of it
 * let out across his kitchen floor.
 */
final class SupperArt {
    private static final float[] VIOLET = rgb(0x9A5CFF), PALE = rgb(0xE2CCFF);
    /** Half the width of the drawer's front and half its height, and how far out over the floor its light reaches. */
    private static final double WIDE = .44, HIGH = .4, REACHES = 1.7;

    private SupperArt() {}

    static boolean live() { return SupperFilm.shows(0) != null; }

    static void drawLive(Canvas c) {
        PictureHouse.Spot lab = SupperFilm.shows(c.partial());
        float glow = lab == null ? 0 : SupperGeometry.glows(SupperFilm.t(c.partial()));
        if (glow <= .01F || !c.glow()) return;
        Vec3 front = SupperGeometry.KEPT;
        double x = front.x - .012;
        Vec3[] corner = {lab.at(x, front.y - HIGH, front.z - WIDE), lab.at(x, front.y - HIGH, front.z + WIDE), lab.at(x, front.y + HIGH, front.z + WIDE), lab.at(x, front.y + HIGH, front.z - WIDE)};
        for (int i = 0; i < 4; i++) {
            float bright = i == 0 ? 1 : .55F;
            c.line(corner[i], corner[(i + 1) % 4], .05F, VIOLET, .55F * glow * bright, .55F * glow * bright);
            c.line(corner[i], corner[(i + 1) % 4], .016F, PALE, glow * bright, glow * bright);
        }
        // Out along the boards, wider and fainter the further it gets.
        double floor = SupperGeometry.FLOOR - .05;
        for (int i = 0; i < 7; i++) {
            double k = (i + .5) / 7 - .5;
            Vec3 from = lab.at(x, floor, front.z + k * 2 * WIDE), to = lab.at(x - REACHES * (1 - .5 * Math.abs(k)), floor, front.z + k * 3.6 * WIDE);
            c.line(from, to, .13F, VIOLET, .26F * glow, 0);
        }
        c.glow(lab.at(x - .1, front.y - HIGH, front.z), .5F, VIOLET, .3F * glow);
    }
}
