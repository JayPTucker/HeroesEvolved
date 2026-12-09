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
 * A village's meltdown ({@code village/VillagerMeltdown}): the villager the Eclipse woke a power in, glowing hotter as
 * his minute runs out, and the column of light over the safe point his village is carried to. Both are re-sent every
 * ten ticks and live twelve, fading in and out over two, so the copies overlap into one steady picture.
 */
final class VillageArt {
    private static final float[] EMBER = rgb(0xFF4A0C), HEAT = rgb(0xFF9330), WHITE_HOT = rgb(0xFFF2D2),
            COLD = rgb(0x9FE6FF), SAFE = rgb(0x9CF5B0), PALE = rgb(0xEAFFF0), STEAM = rgb(0xE6EEF2), MIND = rgb(0xB7A2FF);

    private VillageArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (!c.glow() && !c.soft()) return;
        float life = a.piece().ticks, f = Mth.clamp(t / 2, 0, 1) * Mth.clamp((life - t) / 2, 0, 1);
        if (f <= 0) return;
        // A clock that runs on across the re-sent copies, so pulses and turns don't restart every ten ticks.
        float clock = c.level != null ? (c.level.getGameTime() % 24000) + c.partial : t;
        switch (a.piece()) {
            case VILLAGE_MELTDOWN -> meltdown(c, a, f, clock);
            case VILLAGE_SAFE -> { if (c.glow()) safe(c, a, f, clock); }
            default -> {}
        }
    }

    /**
     * The villager: a warm light under his skin that swells and quickens as it builds, cracks of white along him, rings
     * of heat drawing in, and at the end a pillar of light. While something holds it in, a cold ring closes round him.
     */
    private static void meltdown(Canvas c, Active a, float f, float clock) {
        float scale = Math.max(0, a.scale());
        int flags = (int) Math.floor(scale);
        boolean held = (flags & 2) != 0, cooled = (flags & 4) != 0, calmed = (flags & 8) != 0;
        float k = Mth.clamp(scale - flags, 0, 1);
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        Vec3 body = feet.add(0, 1.0, 0);
        int seed = a.seed() >>> 4;
        if (c.soft()) {
            // Cooled: steam boils off him in soft white puffs, more the hotter he is (drawn solid, so it reads by day).
            if (cooled)
                for (int i = 0; i < 7; i++) {
                    float phase = (clock * (0.025F + 0.02F * k) + i / 7F) % 1, ang = hash(seed, i + 40) * TWO_PI + phase * 1.5F;
                    Vec3 at = feet.add(cos(ang) * (0.3 + 0.5 * phase), 0.4 + 2.4 * phase, sin(ang) * (0.3 + 0.5 * phase));
                    Vec3 toEye = c.camera().subtract(at);
                    c.disc(at, toEye.lengthSqr() < 1e-4 ? UP : toEye.normalize(), 0.22F + 0.55F * phase, STEAM, f * 0.5F * (1 - phase) * (0.5F + 0.5F * k), 0);
                }
            return;
        }
        float rate = 0.25F + 0.9F * k;
        float pulse = 1 + (0.12F + 0.2F * k) * sin(clock * rate);
        c.glow(body, (0.9F + 3.2F * k * k) * pulse, HEAT, f * (0.22F + 0.35F * k));
        c.glow(body, (0.45F + 1.1F * k) * pulse, WHITE_HOT, f * (0.55F + 0.35F * k));
        // Cracks of light over him, more of them as it builds.
        int cracks = 2 + Math.round(6 * k);
        for (int i = 0; i < cracks; i++) {
            float ang = hash(seed, i) * TWO_PI + clock * 0.02F;
            Vec3 p0 = feet.add(cos(ang) * 0.32, 0.2 + hash(seed, i + 10) * 1.5, sin(ang) * 0.32);
            Vec3 p1 = p0.add(cos(ang + 0.6F) * 0.12, (hash(seed, i + 20) - 0.5) * 0.7, sin(ang + 0.6F) * 0.12);
            c.bolt(p0, p1, seed + i + (int) (clock / 3), 0.15F, 0.03F + 0.03F * k, i % 2 == 0 ? WHITE_HOT : HEAT, f * (0.5F + 0.4F * k));
        }
        // Rings of heat drawn in toward him, quicker as it comes.
        for (int i = 0; i < 3; i++) {
            float phase = (clock * (0.02F + 0.06F * k) + i / 3F) % 1;
            float r = (2.5F + 3 * k) * (1 - phase) + 0.4F;
            c.ring(body, UP, r, 0.05F + 0.06F * k, 0, TWO_PI, i == 0 ? WHITE_HOT : HEAT, f * 0.6F * phase * (0.35F + 0.65F * k));
        }
        // The ground scorching under him.
        c.ring(feet.add(0, 0.06, 0), UP, 0.8F + 2.2F * k, 0.12F, 0, TWO_PI, EMBER, f * 0.45F * k);
        // The last stretch: a pillar of light climbs out of him.
        float pillar = Mth.clamp((k - 0.75F) / 0.25F, 0, 1);
        if (pillar > 0) c.line(body.add(0, -0.8, 0), body.add(0, 4 + 26 * pillar, 0), 0.15F + 0.6F * pillar, WHITE_HOT, f * 0.55F * pillar, 0);
        if (cooled) {
            // Cooled: a pale skin of cold over the heat, low at his feet where the water is.
            c.ring(feet.add(0, 0.12, 0), UP, 0.7F + 0.1F * sin(clock * 0.1F), 0.08F, 0, TWO_PI, COLD, f * 0.45F);
            c.glow(body, 1.1F, COLD, f * 0.12F);
        }
        if (calmed) {
            // A telepath easing his mind: slow rings breathe in and out round his head, out of time with the heat.
            Vec3 head = feet.add(0, 1.75, 0);
            float breath = 0.5F + 0.5F * sin(clock * 0.08F);
            c.ring(head, UP, 0.45F + 0.35F * breath, 0.04F, 0, TWO_PI, MIND, f * (0.35F + 0.3F * breath));
            c.ring(head.add(0, 0.12, 0), UP, 0.3F + 0.25F * (1 - breath), 0.03F, 0, TWO_PI, MIND, f * 0.4F);
            c.glow(head, 0.7F, MIND, f * 0.15F);
        }
        if (held) {
            // Held: a cold band closes round him and the heat falls back.
            float spin = clock * 0.15F;
            c.ring(body, UP, 1.3F, 0.1F, spin, spin + TWO_PI * 0.8F, COLD, f * 0.7F);
            c.ring(body.add(0, 0.5, 0), UP, 1.1F, 0.06F, -spin, -spin + TWO_PI * 0.6F, COLD, f * 0.5F);
            c.glow(body, 1.6F, COLD, f * 0.25F);
        }
    }

    // ------------------------------------------------------------------
    // Distress flares, drawn live over every village calling for help
    // ------------------------------------------------------------------

    /**
     * Each kind of trouble's flare (by {@code EmergencyBand.Trouble} ordinal): other, meltdown, renegade, raid, and the
     * three overloads (wildfire ember orange, supercell slate green, blizzard ice blue), a great meteor (Helixite teal),
     * the Company (steel), and Sylar's Ultimatum (his brass).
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

    /**
     * The safe point: a soft green column of light that can be seen across the village, a ring on the ground the size of
     * the safe area, and dashes turning slowly round it.
     */
    private static void safe(Canvas c, Active a, float f, float clock) {
        Vec3 at = a.origin().add(0, 0.08, 0);
        float r = Math.max(1, a.scale());
        float breathe = 0.85F + 0.15F * sin(clock * 0.12F);
        c.line(at, at.add(0, 48, 0), 0.9F * breathe, SAFE, f * 0.35F, 0);
        c.line(at, at.add(0, 30, 0), 0.3F, PALE, f * 0.55F, 0);
        c.glow(at.add(0, 0.6, 0), 2.2F * breathe, SAFE, f * 0.3F);
        c.ring(at, UP, r, 0.14F, 0, TWO_PI, SAFE, f * 0.55F);
        int dashes = 12;
        for (int i = 0; i < dashes; i++) {
            float from = clock * 0.01F + i * TWO_PI / dashes;
            c.ring(at.add(0, 0.05, 0), UP, r + 0.5F, 0.1F, from, from + TWO_PI / dashes * 0.45F, PALE, f * 0.6F);
        }
    }
}
