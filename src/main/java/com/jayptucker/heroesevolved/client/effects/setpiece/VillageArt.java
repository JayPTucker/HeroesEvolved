package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * The distress flare over a village that calls for help, drawn live ({@code client/ClientDistress}) however far off it is, and how it ends: all
 * clear, some lost, or ash.
 */
final class VillageArt {
    private static final float[] EMBER = rgb(0xFF4A0C), HEAT = rgb(0xFF9330), WHITE_HOT = rgb(0xFFF2D2),
            COLD = rgb(0x9FE6FF), SAFE = rgb(0x9CF5B0), PALE = rgb(0xEAFFF0), STEAM = rgb(0xE6EEF2), MIND = rgb(0xB7A2FF);

    private VillageArt() {}

    // ------------------------------------------------------------------
    // Distress flares, drawn live over every village calling for help
    // ------------------------------------------------------------------

    /**
     * Each kind of trouble's flare (by {@code EmergencyBand.Trouble} ordinal): other, meltdown, renegade, raid, and the
     * three storms (wildfire ember orange, supercell slate green, blizzard ice blue), a great meteor (Helixite teal),
     * the Company (steel), and Sylar (his brass).
     */
    private static final float[][] FLARE = {rgb(0xFFB040), rgb(0xFFC650), rgb(0xE0303A), rgb(0xB45AFF),
            rgb(0xFF5A14), rgb(0x7FA58E), rgb(0x9FDCFF), rgb(0x3CE0C8), rgb(0x8EA6C8), rgb(0xC9A24A)};
    /** The flare climbs this high; beyond {@link #FAR} it is drawn nearer and smaller, so it looks the same. */
    private static final float FLARE_HEIGHT = 150, FAR = 320;
    /** How a flare ends: all clear (green), some lost (amber), and the ash a fallen village's column turns to. */
    private static final float[] ALL_CLEAR = rgb(0x5CFF8A), SOME_LOST = rgb(0xFFB347), ASH = rgb(0x3A3634);

    static boolean flaresLive() { return com.jayptucker.heroesevolved.client.ClientDistress.any(); }

    /**
     * Every distress flare: a tall column of light over the village in its trouble's colour, wide enough to see from
     * hundreds of blocks, with a flare shell climbing it every two seconds and bursting into a ring at the top. Past
     * {@link #FAR} blocks the whole flare is drawn nearer the camera and smaller in proportion (it covers the same part of
     * the sky), so the far plane never clips it. Close by it thins out, so it doesn't fill the view at the village.
     */
    static void flares(Canvas c) {
        if (c.level == null || !c.glow() && !c.soft()) return;
        long now = c.level.getGameTime();
        Vec3 camera = c.camera();
        for (var flare : com.jayptucker.heroesevolved.client.ClientDistress.all()) {
            float[] col = FLARE[Math.clamp(flare.kind(), 0, FLARE.length - 1)];
            Vec3 base = flare.at();
            double distance = Math.sqrt(Math.pow(base.x - camera.x, 2) + Math.pow(base.z - camera.z, 2));
            float near = Canvas.smooth(16, 56, (float) distance);
            if (near <= 0) continue;
            float k = distance > FAR ? (float) (FAR / distance) : 1;
            Vec3 at = camera.add(base.subtract(camera).scale(k));
            float age = now - flare.since() + c.partial, f = Mth.clamp(age / 20, 0, 1) * near;
            // About 1% of the distance wide: a few pixels at any range, so it can be picked out on the horizon.
            float height = FLARE_HEIGHT * k, width = Math.max(.8F, (float) distance * .012F) * k;
            Vec3 top = at.add(0, height, 0);
            if (flare.ending()) { ending(c, flare, col, at, k, height, width, near, now); continue; }
            if (c.soft()) {
                // Its colour, with normal blending, so a crimson flare is crimson at noon rather than washed to pink.
                c.line(at, top.subtract(0, height * .15, 0), width, col, f * .85F, f * .1F);
                continue;
            }
            // Light only rims and cores it: a strong white core turned every flare the same pink-white at range.
            c.line(at, top, width * 3, col, f * .14F, 0);
            c.line(at, top, width * .6F, col, f * .35F, f * .06F);
            c.line(at, top.subtract(0, height * .3, 0), width * .18F, PALE, f * .5F, 0);
            c.glow(at.add(0, 1.5 * k, 0), width * 4, col, f * .35F);
            // The shell: up in twenty ticks, a burst at the top that opens and fades over the next twenty.
            float cycle = age % 40;
            if (cycle < 20) {
                float up = Canvas.smooth(0, 20, cycle);
                Vec3 shell = at.add(0, height * up, 0);
                c.glow(shell, width * 2.2F, col, f * .8F);
                c.glow(shell, width * .9F, WHITE_HOT, f * .9F);
            } else {
                float open = Canvas.smooth(20, 40, cycle);
                c.ring(top, UP, (8 + 18 * open) * k, width * .8F, 0, TWO_PI, col, f * .6F * (1 - open));
                c.glow(top, (6 + 10 * open) * k, col, f * .35F * (1 - open));
            }
        }
    }

    /**
     * How a flare ends, for everyone who could see it ({@code EmergencyBand.settle}): the trouble is over, and the sky says
     * how from hundreds of blocks off. <b>All clear</b> (the village came through): the column turns green and three
     * green-white shells go up one after another, each bursting into a wide ring. <b>Some lost</b> (it was hit): amber,
     * one shell. <b>Fallen</b>: no shells; the column sinks into the village from the top and goes to ash, smoke and
     * dying embers rising where it was. Then it fades.
     */
    private static void ending(Canvas c, com.jayptucker.heroesevolved.client.ClientDistress.Flare flare, float[] trouble, Vec3 at,
                               float k, float height, float width, float near, long now) {
        float e = now - flare.ended() + c.partial;
        float fade = near * (1 - Canvas.smooth(.55F, 1, e / com.jayptucker.heroesevolved.client.ClientDistress.ENDING));
        if (fade <= 0) return;
        int outcome = flare.outcome();
        if (outcome == 3) {
            // Fallen: the column sinks from the top and turns to ash; smoke climbs where it stood.
            float sink = Canvas.smooth(0, 70, e);
            float[] col = Canvas.mix(trouble, ASH, Canvas.smooth(0, 30, e));
            Vec3 top = at.add(0, height * (1 - sink * .92F), 0);
            if (c.soft()) {
                for (int i = 0; i < 3; i++) {
                    float rise = (e * .9F + i * 14) % 42 / 42;
                    Vec3 puff = at.add(0, height * (.08 + .34 * rise), 0);
                    c.glow(puff, width * (3 + 5 * rise), ASH, fade * .45F * (1 - rise));
                }
                c.line(at, top, width, col, fade * .8F, fade * .3F);
                return;
            }
            c.line(at, top, width * 2.2F, col, fade * .1F * (1 - sink), 0);
            // Embers where it stood, dying out, and sparks going up with the smoke: by night, ash alone can't be seen.
            float embers = fade * (1 - Canvas.smooth(30, 130, e));
            c.glow(at.add(0, 1.2 * k, 0), width * 5, EMBER, embers * .45F);
            for (int i = 0; i < 5; i++) {
                float rise = (e * 1.1F + i * 8) % 40 / 40;
                double sway = Math.sin(i * 2.1 + e * .07) * width * 2;
                Vec3 spark = at.add(sway, height * .3 * rise + k, Math.cos(i * 1.7 + e * .05) * width * 2);
                c.glow(spark, width * .9F, EMBER, embers * .8F * (1 - rise));
            }
            return;
        }
        boolean clear = outcome == 1;
        float[] col = Canvas.mix(trouble, clear ? ALL_CLEAR : SOME_LOST, Canvas.smooth(0, 12, e));
        Vec3 top = at.add(0, height, 0);
        boolean soft = c.soft();
        if (soft) c.line(at, top.subtract(0, height * .15, 0), width, col, fade * .85F, fade * .1F);
        else {
            c.line(at, top, width * 3, col, fade * .16F, 0);
            c.line(at, top, width * .6F, col, fade * .4F, fade * .08F);
            c.glow(at.add(0, 1.5 * k, 0), width * 4, col, fade * .4F);
        }
        // The shells: three for all clear, ten ticks apart; one for some lost. Each climbs for sixteen ticks, then opens.
        int shells = clear ? 3 : 1;
        for (int i = 0; i < shells; i++) {
            float t = e - i * 10;
            if (t < 0) continue;
            if (soft) {
                // Each ring's colour with normal blending too, as the column's: added light alone washes to white by day.
                if (t < 16) continue;
                float open = Canvas.smooth(16, 56, t), r = (12 + (clear ? 34 : 20) * open) * k;
                c.ring(top.add(0, (i - 1) * 6 * k, 0), UP, r, width * (1.1F - .5F * open), 0, TWO_PI, col, fade * .6F * (1 - open));
                continue;
            }
            if (t < 16) {
                Vec3 shell = at.add(0, height * Canvas.smooth(0, 16, t), 0);
                c.glow(shell, width * 2.4F, col, fade * .85F);
                c.glow(shell, width, WHITE_HOT, fade * .9F);
                continue;
            }
            float open = Canvas.smooth(16, 56, t), r = (12 + (clear ? 34 : 20) * open) * k;
            Vec3 burst = top.add(0, (i - 1) * 6 * k, 0);
            c.ring(burst, UP, r, width * (1.1F - .5F * open), 0, TWO_PI, col, fade * .75F * (1 - open));
            // A white-hot inner ring for all clear; amber stays amber, or at a distance it reads as white.
            c.ring(burst, UP, r * .62F, width * .6F, 0, TWO_PI, clear ? WHITE_HOT : col, fade * .5F * (1 - open));
            c.glow(burst, (8 + 14 * open) * k, col, fade * .45F * (1 - open));
        }
    }
}
