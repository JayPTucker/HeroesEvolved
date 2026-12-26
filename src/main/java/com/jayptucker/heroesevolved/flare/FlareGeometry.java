package com.jayptucker.heroesevolved.flare;

/**
 * The solar flare's numbers, shared by the server ({@link SolarFlare}, {@link FlareLand}, {@link HeatFatigue}) and the
 * drawing ({@code client/FlareClient}, {@code render/FlareSkyRenderer}, {@code gui/FlareHudOverlay}), so the sky, the
 * countdown, the heat and the land agree. Progress runs from 0 at Sylar's death to 1 when it hits. Like a real flare it
 * is a storm first (its light and its particles come ahead of the rest: static at once, auroras and brownouts
 * building). Its heat comes on its last day, faint, building to the hit; after the hit the land goes on getting worse
 * for days (the user, December 19, 2026: "Its last day, building", replacing December 18's "Storm, no heat").
 */
public final class FlareGeometry {
    /**
     * The chat beats (story.heroesevolved.flare.beat.N), by progress: the start, the satellites, the storm building,
     * nearly here, and (added last, so a world's saved beats keep their meaning) its heat reaching the ground.
     */
    public static final float[] BEATS = {0, .3F, .6F, .9F, .75F};
    /** Its last hours (the Journal's warning), and its last day, from which its heat reaches the ground. */
    public static final float LAST_HOURS = .9F, CLOSE = .75F;

    public enum Stage { NONE, STORM, ARRIVED }

    /**
     * How far along the new world's flare looks from the day its sun is struck ({@link SunStrike}), with no countdown started: its
     * light only, no storm and no heat. A countdown that starts there never shows less. (Before that day the sun is whole.
     * The user, December 24, 2026: "When we fall, we will see the sun normally".)
     */
    public static final float WAITING = .3F;

    /** The stage at {@code progress} (negative: none yet). */
    public static Stage stage(float progress) {
        if (progress < 0) return Stage.NONE;
        return progress >= 1 ? Stage.ARRIVED : Stage.STORM;
    }

    // ---- the new world's two and a half real weeks (FlareWatch) ----
    /** The flare's last day in the new world is a real one: its heat, and everything that comes with it, starts there. */
    public static final long LAST_DAY = java.time.Duration.ofDays(1).toMillis();

    /**
     * The new world's countdown as the same stages: with {@code remaining} milliseconds left of {@code length}, the storm
     * builds up to {@link #CLOSE} while there is more than a real day to go, and the last quarter is that last day.
     */
    public static float realTime(long remaining, long length) {
        if (remaining <= 0) return 1;
        if (remaining <= LAST_DAY) return Math.min(.9999F, 1 - (1 - CLOSE) * remaining / LAST_DAY);
        return CLOSE * Math.clamp((length - remaining) / (float) Math.max(1, length - LAST_DAY), 0, 1);
    }

    /** How bright the new world's auroras are on {@code night} (the world's day) before anyone knows why: most nights a glow anyone would look up at, some nights the whole sky. */
    public static float signs(long night) {
        float h = (float) (((night + 1) * 0x9E3779B97F4A7C15L >>> 40) & 0xFFFF) / 65536F;
        return .3F + .42F * h * h;
    }

    /** How strong the storm is (auroras, brownouts), 0 to 1: faint at the start, building to its strongest as it hits. */
    public static float storm(float progress) {
        return progress < 0 ? 0 : .2F + .8F * Math.min(1, progress);
    }

    /**
     * How strong the sun's heat is, 0 to 1: nothing before its last day ({@link #CLOSE}), then a tenth, building as the
     * square of the way left toward its peak at the hit, held from then on.
     */
    public static float heat(float progress) {
        if (progress < CLOSE) return 0;
        if (progress >= 1) return 1;
        float t = (progress - CLOSE) / (1 - CLOSE);
        return .1F + .9F * t * t;
    }

    /**
     * How light the new world's nights are, 0 to 1: on its last day it is wider than the world, and what goes past the edge of it stands round the whole
     * horizon until morning. By 18 hours you can read by it at midnight; by six there is no night to speak of. Out of the sky once it has hit.
     */
    public static float night(float progress) {
        return progress < CLOSE || progress >= 1 ? 0 : 1 - (float) Math.pow(1 - (progress - CLOSE) / (1 - CLOSE), 1.6);
    }
    /** What is left of the dark at its lightest: how bright the sky's own light is at midnight, of 1 at noon ({@code .2} on any other night). */
    public static float midnight(float night) { return .2F + .64F * night; }

    // ---- the land under it (FlareLand, HeatFatigue) ----
    /** How many of the world's days after the hit the land takes to go as far as it will. */
    public static final float SWELTER_DAYS = 3;
    /** The land's share of it before the hit: grass dying and fires from its last day, the rest after. */
    public static final float SWELTER_AT_HIT = .3F;

    /**
     * How far the land has gone, 0 to 1: nothing before its last day, building to {@link #SWELTER_AT_HIT} at the hit,
     * then on to all of it {@link #SWELTER_DAYS} days after.
     */
    public static float swelter(float progress, double daysAfter) {
        if (progress < CLOSE) return 0;
        if (progress < 1) return SWELTER_AT_HIT * (progress - CLOSE) / (1 - CLOSE);
        return SWELTER_AT_HIT + (1 - SWELTER_AT_HIT) * (float) Math.clamp(daysAfter / SWELTER_DAYS, 0, 1);
    }

    /** How far past the hit the land has gone, 0 at the hit to 1 at its worst: the ground parching, the mobs lying down. */
    public static float afterHit(float swelter) {
        return Math.clamp((swelter - SWELTER_AT_HIT) / (1 - SWELTER_AT_HIT), 0, 1);
    }

    /** Open water boils by day from here: about a day after the hit. */
    public static final float BOIL = .5F;
    public static boolean boiling(float swelter) { return swelter >= BOIL; }

    /** Each second round every player, this many columns of the land are looked at, out this far. */
    public static final int LAND_SAMPLES = 16, LAND_REACH = 40;
    /** The chance a looked-at column's grass and plants die (times the heat), its snow and ice melt (times the heat). */
    public static final float WITHER = .6F, MELT = 1;
    /** The chance a looked-at column of bare dirt parches to coarse dirt (times {@link #afterHit}). */
    public static final float PARCH = .4F;
    /**
     * The chance a looked-at flammable top catches fire (times the heat squared and one more for the land's swelter):
     * now and then on its last day, about one a quarter-minute in a wood at the hit, twice that days after.
     */
    public static final float KINDLE = .006F;
    public static float kindle(float heat, float swelter) { return KINDLE * heat * heat * (1 + swelter); }
    /** How much of its fire there is while the story keeps it standing where it is ({@link FlareWatch#stands}): a group may live under it for weeks. No creature catches fire then. */
    public static final float STANDS_FIRE = .125F;

    /** The chance each second a creature in the open by day catches fire (times the heat), and for how long, in ticks; the undead at the hit always burn. */
    public static final float MOB_FIRE = .15F;
    public static final int MOB_BURN = 60;
    /** From this heat on, a player past the top of the gauge catches fire, for this many ticks each time it burns them. */
    public static final float PLAYER_FIRE_HEAT = .5F;
    public static final int PLAYER_FIRE = 40;
    /** Fire hurts this many times more at the heat's peak ({@code 1 + heat}). */
    public static float fireScale(float heat) { return 1 + heat; }
    /** Boiling water hurts what is in it this much, on half the seconds. */
    public static final float BOIL_HURT = 1.5F, BOIL_CHANCE = .5F;

    /**
     * The flare's front as seen from Earth: its angle out from the sun, in degrees. It grows as one over the distance
     * left, as anything coming straight at you does: a rim just past the sun's edge at the start, a third of the way
     * to the horizon by its last day, past half in its last hours, rushing over the sky at the end.
     */
    public static float front(float progress) {
        if (progress < 0) return 0;
        double left = Math.max(.01, 1 - Math.min(progress, 1));
        return (float) Math.min(FRONT_MAX, Math.toDegrees(Math.atan(FRONT_SPREAD / left)));
    }
    /** {@link #front}'s spread (the tangent of its angle with all of the way left) and the widest it is drawn. */
    public static final double FRONT_SPREAD = .15;
    public static final float FRONT_MAX = 84;

    /** The sun's disc, as a multiple of its own size: a little swollen as it nears, much larger once it hits. */
    public static float sunScale(float progress) {
        if (progress < 0) return 1;
        return progress >= 1 ? 2.6F : 1.15F + .35F * progress;
    }

    // ---- the heat on a body ----
    /** A player's heat gauge rises this much a second in the open at full heat, and falls this much a second in shade. */
    public static final float HEAT_RISE = 1 / 45F, HEAT_FALL = 1 / 20F;
    /** Past a full gauge it hurts this much every {@link #HEAT_HURT_EVERY} ticks (hazard damage, armour ignored). */
    public static final float HEAT_HURT = 2;
    public static final int HEAT_HURT_EVERY = 40;
    /** The undead in the open by day burn this long, rain or no rain. */
    public static final int UNDEAD_FIRE = 8 * 20;
    /** How far from each player (and 24 up and down) mobs catch fire, water scalds, villagers head home and mobs lie down. */
    public static final int UNDEAD_REACH = 48;

    // ---- the storm round a body ----
    /** Each player's next brownout at the start comes this many ticks from the last, at least and at most; {@link #brownoutGap} shortens it. */
    public static final int BROWNOUT_MIN = 6 * 60 * 20, BROWNOUT_MAX = 12 * 60 * 20;
    /** A brownout lasts this long, round this far. */
    public static final int BROWNOUT_TICKS = 80, BROWNOUT_RADIUS = 24;
    /** How much of the start's gap is left between brownouts at {@code progress}: all of it at first, a quarter as it hits. */
    public static float brownoutGap(float progress) { return 1 - .75F * Math.clamp(progress, 0, 1); }
    /** Static breaks in on a carried radio this often from the very start (once it hits, twice as often), for this many seconds. */
    public static final int STATIC_MIN = 60 * 20, STATIC_MAX = 150 * 20;
    public static final float STATIC_SECONDS = 3;

    private FlareGeometry() {}
}
