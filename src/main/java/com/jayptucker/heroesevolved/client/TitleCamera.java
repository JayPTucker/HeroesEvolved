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
    /**
     * The covered sun goes over the name and the words of a menu, not through them: pushed up as the camera leaves (screen heights a second,
     * a second; the push dies away at {@code LIFT_FADE}), and across it is there first, so that it comes down into the name from above.
     */
    private static final float LIFT = 14, LIFT_FADE = 8, ACROSS_QUICK = 4.4F;
    /** How quickly the moon lags and catches up again. */
    private static final float SLIP_QUICK = 9;
    /** It still turns a little as it arrives. */
    private static final float ROLL_QUICK = 2.7F;
    private static final int TURN = 0, TILT = 1, UP = 5, SUN_X = 8, SUN_Y = 9, NAME = 13;
    /** After so long unseen, in seconds, the menus open where they look, with no flight there. */
    private static final float STALE = 1;

    private static final float[] left = new float[TitleView.PARTS], speed = new float[TitleView.PARTS];
    private static float[] last, seen;
    private static long drawn;
    private static float turned, tilted;
    /** What is left of the push up, and of the quarter turn that the moon makes on its way; how far the sun is out from behind it. */
    private static float lift, roll, rolling, slipX, slipY;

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

    /**
     * The moon on a flight. It is nearer than the sun behind it, so as the camera moves they part: the moon goes ahead, and the sun comes out
     * on the side it goes away from. {@code turn} is what is left of its quarter turn, about its upright, {@code lean} how far it leans back or
     * forth; {@code x, y} which way the sun is out and by how much, up to 1.
     */
    record Swing(float turn, float lean, float x, float y) {
        float out() {
            return Mth.sqrt(x * x + y * y);
        }
    }

    static Swing swing() {
        return new Swing(roll, Mth.clamp(speed[SUN_Y] * 0.22F, -0.45F, 0.45F), slipX, slipY);
    }

    private static void swing(float passed) {
        int steps = Math.max(1, Mth.ceil(passed * 240));
        float each = passed / steps;
        for (int i = 0; i < steps; i++) {
            speed[SUN_Y] -= lift * each;
            left[SUN_Y] -= lift * each * each / 2;
            lift *= (float) Math.exp(-LIFT_FADE * each);
            float push = rolling + ROLL_QUICK * roll, fade = (float) Math.exp(-ROLL_QUICK * each);
            roll = (roll + push * each) * fade;
            rolling = (rolling - ROLL_QUICK * push * each) * fade;
            float x = -speed[SUN_X], y = -speed[SUN_Y], fast = Mth.sqrt(x * x + y * y), much = 1 / (fast + 0.45F), near = 1 - (float) Math.exp(-SLIP_QUICK * each);
            slipX += (x * much - slipX) * near;
            slipY += (y * much - slipY) * near;
        }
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
            lift = roll = rolling = slipX = slipY = 0;
        } else {
            if (other && moved) {
                // (No higher than leaves all of it in the picture.)
                lift = LIFT * Mth.clamp((Math.min(last[SUN_Y] + left[SUN_Y], goal[SUN_Y]) - 0.07F) / 0.18F, 0.35F, 1);
                // (A block looks the same a quarter turn on, so it can begin with one still to go.)
                roll -= (goal[SUN_X] < last[SUN_X] + left[SUN_X] ? -1 : 1) * Mth.HALF_PI;
            }
            for (int i = 0; i < left.length; i++) {
                if (other) left[i] += last[i] - goal[i];
                if (i == TURN) left[i] = Mth.positiveModulo(left[i] + Mth.PI, Mth.TWO_PI) - Mth.PI;
                if (other && i == UP && moved) speed[i] += LEAP;
                float quick = i == NAME ? NAME_QUICK : i == SUN_X ? ACROSS_QUICK : QUICK;
                float push = speed[i] + quick * left[i], fade = (float) Math.exp(-quick * passed);
                left[i] = (left[i] + push * passed) * fade;
                speed[i] = (speed[i] - quick * push * passed) * fade;
            }
            swing(passed);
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
