package com.jayptucker.heroesevolved.client;

import net.minecraft.util.Mth;

/**
 * Where everything on the title screen is at one moment, for whatever draws it: the stars, the sun and the moon over it
 * ({@link TitleEclipse}), the Earth and its aurora ({@link TitleSky}) and the name ({@link TitleMenu}).
 *
 * <p>The story it tells, in seconds: the sun comes up behind the mountains of a world of blocks (0), the moon starts over
 * it (1.5) and covers it (3.3), and in the dark the aurora catches under the eclipse and runs both ways round the world
 * until its ends meet (6.6). Meanwhile the camera backs away and up, and the covered sun goes to its place in the name
 * (5.6). The beats sit on the swell of the intro's music.
 *
 * @param age      seconds since it began
 * @param motion   how much the player lets the menu move (their Panorama Scroll Speed), 0 to 1
 * @param menuTop  where the buttons begin; the name stands in the middle of what is above
 * @param scale    how large the name is drawn
 * @param day      how much daylight there is
 * @param covered  how far the moon is over the sun
 * @param crown    how much of the light round a covered sun shows
 * @param sunX     the middle of the sun; {@code sunScale} how large it is, as {@code scale} is for the name
 */
record TitleScene(int width, int height, float age, float motion, int menuTop, float scale,
                  float day, float covered, float crown, float sunX, float sunY, float sunScale) {
    /** The moon is over the sun. */
    static final float TOTALITY = 3.3F;
    /** The camera is where it stays, and the sun is in the name. */
    private static final float SETTLED = 6.2F, DOCKED = 5.6F;
    /** Which way round the Earth is when the camera settles: with mountains before the sun as it came up. */
    private static final float FACING = 5.41F;
    /** How fast it turns, in turns of a radian a second: once round in seven minutes and a half. */
    private static final float TURNING = 0.014F;
    private static final int ECLIPSE_LETTER = 52;

    static TitleScene at(int width, int height, int menuTop, float age, float motion) {
        float scale = Math.min(width * 0.70F / 560, menuTop / 191.0F);
        float nameX = width / 2.0F + ECLIPSE_LETTER * scale, nameY = menuTop * 0.55F;
        float day = ease(age, 0.05F, 0.7F) * (1 - ease(age, 2.1F, TOTALITY));
        float risen = Mth.lerp(ease(age, -0.9F, TOTALITY), 0.80F * height, 0.33F * height);
        return new TitleScene(width, height, age, motion, menuTop, scale, day, ease(age, 1.5F, TOTALITY), ease(age, 2.95F, 3.5F),
                Mth.lerp(ease(age, 2.4F, DOCKED), width / 2.0F, nameX), Mth.lerp(ease(age, 2.8F, DOCKED), risen, nameY),
                Mth.lerp(ease(age, 2.6F, DOCKED), height * 0.115F / TitleEclipse.HALF, scale));
    }

    /** How far the camera has gone from where it began to where it stays. */
    float settled() {
        return ease(age, -0.4F, SETTLED);
    }

    /** The middle of the name. */
    float nameY() {
        return menuTop * 0.55F;
    }

    /** What the Earth's shader is told of the camera: its turn round the world, its tilt, how far off it is, how wide it sees. */
    float[] eye() {
        float go = settled();
        // A narrow window sees more of the sides, so the Earth and its aurora still fit.
        float room = Math.min(1, (float) width / height / 1.6F);
        return new float[]{
                FACING - 0.62F * (1 - go) * motion + (Math.max(age - 1, 0) * TURNING * motion) % Mth.TWO_PI,
                Mth.lerp(ease(age, -0.6F, 4.4F), 0.06F, 0.43F),
                Mth.lerp(go, 3.3F, 5.4F),
                Mth.lerp(go, 0.50F, 0.60F) / (room * Mth.lerp(go, 1, 1.32F))};
    }

    /** How far down the screen the middle of the Earth is, in screen heights. */
    float middle() {
        return Mth.lerp(settled(), 1.52F, 0.93F);
    }

    /** Where its light comes from, as the camera sees it, and how much daylight there is. */
    float[] sun() {
        return new float[]{0.10F, Mth.lerp(ease(age, 0, TOTALITY), 0.10F, 0.42F), 0.62F, day};
    }

    /** How far round the aurora has caught, how strong it is, its clock and the clouds'. */
    float[] glow() {
        return new float[]{ease(age, TOTALITY - 0.05F, 6.6F), ease(age, TOTALITY - 0.05F, 4.4F), 30 + age * motion, age * motion};
    }

    /** The light the covered sun leaves on the land's edges, the lamps of its towns, and how much of all of it there is yet. */
    float[] rim() {
        return new float[]{ease(age, 2.2F, TOTALITY), 1, ease(age, 0.02F, 0.30F), 0};
    }

    static float ease(float age, float from, float to) {
        float t = Mth.clamp((age - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
