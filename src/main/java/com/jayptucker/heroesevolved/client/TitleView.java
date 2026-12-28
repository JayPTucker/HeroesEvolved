package com.jayptucker.heroesevolved.client;

/**
 * How the Earth is looked at behind the menus, and what else is in the picture, at one moment. The title has its own
 * ({@link TitleScene}), every other menu a place of its own on the same Earth ({@link TitlePlace}), and {@link TitleCamera}
 * flies from one to the next.
 *
 * <p>The Earth's half width is 1 and its middle is 0, so its top is at {@code y} 1. What stands on the screen is measured in
 * screen heights, across from the middle and down from the top.
 *
 * @param turn   which way the camera looks, round the Earth's upright; {@code tilt} how far down, both in radians
 * @param away   how far it is from the place it looks at ({@code x, y, z})
 * @param sees   how much it sees: the height of its picture a length of 1 off
 * @param middle how far down the screen that place is
 * @param sunX   the covered sun, and {@code sunY}; {@code sunSize} half its width
 * @param light  where the sun's light comes from as the camera sees it, across; {@code lightUp} up, with 0.62 ahead
 * @param name   how much of the mod's name shows
 * @param dusk   how dark the lower half goes, for the title's buttons
 */
record TitleView(float turn, float tilt, float away, float sees, float x, float y, float z, float middle,
                 float sunX, float sunY, float sunSize, float light, float lightUp, float name, float dusk) {
    /** How many numbers it is, for whoever goes from one to another a number at a time. */
    static final int PARTS = 15;

    /** Its numbers; what is a size as its logarithm, so that coming nearer looks as quick far off as close by. */
    float[] parts() {
        return new float[]{turn, tilt, log(away), log(sees), x, y, z, middle, sunX, sunY, log(sunSize), light, lightUp, name, dusk};
    }

    static TitleView of(float[] p) {
        return new TitleView(p[0], p[1], exp(p[2]), exp(p[3]), p[4], p[5], p[6], p[7], p[8], p[9], exp(p[10]), p[11], p[12], p[13], p[14]);
    }

    private static float log(float size) {
        return (float) Math.log(size);
    }

    private static float exp(float power) {
        return (float) Math.exp(power);
    }
}
