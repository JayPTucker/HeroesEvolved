package com.jayptucker.heroesevolved.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;

/**
 * Flies from one menu's place on the title's Earth to the next. Each view is followed exactly, however it moves of itself;
 * when another takes its place, what lay between the two dies away over a second and a half, from whatever speed it had. So
 * the title's intro is as it was set, and a menu left half way through a flight turns the camera round without a jolt.
 */
final class TitleCamera {
    /** How fast what is left of a flight dies away, a second. */
    private static final float QUICK = 3.3F;
    /** The name is gone before the next menu can be read. */
    private static final float NAME_QUICK = 9;
    /**
     * It takes off as it leaves, this fast (the Earth's half width a second), for a third of it at the top. Straight from one place to the
     * next it would go through mountains, and from the ice to the title through the Earth's edge; at 2 it still would.
     */
    private static final float LEAP = 2.7F;
    private static final int TURN = 0, TILT = 1, UP = 5, NAME = 13;
    /** After so long unseen, in seconds, the menus open where they look, with no flight there. */
    private static final float STALE = 1;

    private static final float[] left = new float[TitleView.PARTS], speed = new float[TitleView.PARTS];
    private static float[] last, seen;
    private static long drawn;
    private static float turned, tilted;

    private static TitlePlace place = TitlePlace.HOME, from = TitlePlace.HOME;
    private static float step;
    private static String shown = "";
    private static long arrived;

    private TitleCamera() {}

    /** The title: its own view, or on the way back to it. {@code anew}: its intro has just begun, on black. */
    static TitleView title(TitleView own, boolean anew, long now, float motion) {
        boolean other = place != TitlePlace.HOME;
        place = TitlePlace.HOME;
        step = 0;
        shown = "";
        return follow(own, other, anew || motion <= 0, now);
    }

    /** Any other menu. */
    static TitleView menu(Screen screen, float room, long now, float motion) {
        boolean other = false;
        String name = screen.getClass().getName();
        if (!name.equals(shown)) {
            shown = name;
            TitlePlace own = TitlePlace.of(screen);
            // One the title opens that has no place: all of the Earth, from above.
            TitlePlace to = own != null ? own : place == TitlePlace.HOME ? TitlePlace.CROWN : place;
            float aside = own != null ? 0 : (name.hashCode() * 31 >>> 8 & 255) / 127.5F - 1;
            other = to != place || aside != step;
            if (to != place) arrived = now;
            place = to;
            step = aside;
        }
        return follow(place.view(step, room, (now - arrived) / 1e9F, motion), other, motion <= 0, now);
    }

    /**
     * How far the camera has turned and tilted in its flights and over its places, for the stars to go by. Not what the title does of itself:
     * there it is the Earth that turns, and the stars stay.
     */
    static float turned() {
        return turned;
    }

    static float tilted() {
        return tilted;
    }

    private static TitleView follow(TitleView aim, boolean other, boolean cut, long now) {
        boolean moved = place != from;
        from = place;
        float[] goal = aim.parts();
        float passed = (now - drawn) / 1e9F;
        drawn = now;
        if (last == null || cut || passed > STALE || passed < 0) {
            java.util.Arrays.fill(left, 0);
            java.util.Arrays.fill(speed, 0);
            seen = null;
        } else {
            for (int i = 0; i < left.length; i++) {
                if (other) left[i] += last[i] - goal[i];
                if (i == TURN) left[i] = Mth.positiveModulo(left[i] + Mth.PI, Mth.TWO_PI) - Mth.PI;
                if (other && i == UP && moved) speed[i] += LEAP;
                float quick = i == NAME ? NAME_QUICK : QUICK;
                float push = speed[i] + quick * left[i], fade = (float) Math.exp(-quick * passed);
                left[i] = (left[i] + push * passed) * fade;
                speed[i] = (speed[i] - quick * push * passed) * fade;
            }
        }
        boolean still = place == TitlePlace.HOME && !other && last != null;
        float turning = still ? goal[TURN] - last[TURN] : 0, tilting = still ? goal[TILT] - last[TILT] : 0;
        last = goal.clone();
        for (int i = 0; i < left.length; i++) goal[i] += left[i];
        if (seen != null) {
            turned += Mth.positiveModulo(goal[TURN] - seen[TURN] - turning + Mth.PI, Mth.TWO_PI) - Mth.PI;
            tilted += goal[TILT] - seen[TILT] - tilting;
        }
        seen = goal.clone();
        return TitleView.of(goal);
    }
}
