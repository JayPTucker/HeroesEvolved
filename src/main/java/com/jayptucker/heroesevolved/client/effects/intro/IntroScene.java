package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * The client's clock for the light at 6:14. Everything drawn for it is a function of one number,
 * {@link #t}: ticks since the flash, negative before it. When time stops for this visitor the clock
 * holds still, then runs back to just before the flash, so the whole explosion plays in reverse.
 */
public final class IntroScene {
    /** In the city for the Time vision or an evening on the avenue. */
    static boolean active;
    /** The Time vision, where time stops and runs back; the avenue simply ends. */
    static boolean vision;

    /** Whether the scene playing is the Time vision (not the Last Day). */
    public static boolean isVision() { return vision; }
    static long arrival = -1, detonation = -1, freeze = -1;
    /**
     * The Last Day's prologue: the light appears ({@link #light}) and grows for {@link #run} ticks, surging, but never
     * goes off while anyone is there to see it. {@link #underground} once this player is down in the safe house.
     */
    static boolean prologue, underground;
    static long light = IntroScene.DARK;
    /**
     * {@link #light} when it hasn't come. Not -1: a day jumped far into its light in a world minutes old (the console showing
     * the film) began before the world did, and the whole film once went undrawn for it.
     */
    static final long DARK = Long.MIN_VALUE / 2;
    static int run = 1800;
    /** The fight's facades, as the server found them when the light came (story/prologue/LastDayFight). */
    static com.jayptucker.heroesevolved.story.prologue.LastDayFight.Facades facades = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Facades.GUESS;
    /** Sylar's snatch, if it has begun (story/prologue/LastDaySnatch): the fight is held while it plays. */
    static com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch snatch = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch.NONE;
    /** Peter freeing Guynorman and his breach, and the cinematic (story/prologue/LastDayFinale), once each has begun. */
    static com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue rescue = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue.NONE;
    static com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.NONE;
    /** The prologue's clock: always long before the flash. */
    private static final float NEVER = -100000;
    static float frozenAt;
    /** Where the rewind ends: a second before the flash. */
    static final float REWOUND = -20;
    /**
     * The Space-Time vision's first act: the Last Day's film held at this tick (-1 when not), and when the grab spun it
     * back (-1 before), after which it runs back toward Peter taking hold of the blast over {@link #SPIN_BACK} ticks.
     */
    static float still = -1;
    /** The held frame is only watched (the way back, Vibe's vision of it): nothing to reach for. */
    static boolean watchOnly;
    /**
     * The way back's own frozen moment (not Vibe's vision of it): when the stab began to run the film on from the still
     * (-1 before), toward {@code WayBackMoment.STAB_HELD}, where it holds again.
     */
    static boolean moment;
    static long stabAt = -1;
    /**
     * The way back's hold ({@code time/wayback/WayBackHold}): blocks the frozen dust has come nearer as the grip slipped,
     * where it came from on the last slip, when that was (-1 before any), and when the hold was lost (-1 while held).
     */
    static float crept, creptFrom;
    static long slipAt = -1, lostAt = -1;
    /** When Sylar began to wake in the held frame (WakeFilm: the film's own two move on its clock from here), or -1. */
    public static long wakeAt = -1;
    /** When Sylar's second fight began (the film's Sylar stands down, Peter lies in the road), or -1. */
    public static long fightAt = -1;
    /** When Sylar was beaten in the second fight (the music turns there: client/sound/WayBackMusic), or -1. */
    public static long beatenAt = -1;
    /** When the real Peter took the film's Peter's place in the road (the way back's Peter scene), or -1. */
    public static long peterAt = -1;
    /**
     * When Sylar folded away with Claire (time/wayback/WayBackTheft), or -1 while she is still in Noah's arms. A moment
     * held in a world where he already took her starts with her gone ({@link #GONE_BEFORE} ago).
     */
    public static long claireGoneAt = -1;
    static final long GONE_BEFORE = 1000;
    /** Ticks a slip's shudder lasts, and blocks it swings at first. */
    static final float SHUDDER = 14, SHUDDER_SWING = 0.55F;
    static long stillSpun = -1;
    static final float SPIN_BACK = 24;
    /** Act two: when Ted's wave went out (-1 before) and the ticks from it to the light. */
    static long wave = -1;
    static int waveLead = 30;
    /** Act two's rewind: how long it takes (set as time stops), and the beginning it holds at once it has run back. */
    static int rewind = IntroBlast.REWIND_TICKS;
    static boolean beginning;
    /** Before Ted's wave, how long before the light the vision's clock says it is (his glow steady, not yet rising). */
    static final float BEFORE_WAVE = 300;

    private IntroScene() {}

    static void reset() {
        active = false;
        vision = false;
        prologue = underground = false;
        arrival = detonation = freeze = -1;
        light = DARK;
        facades = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Facades.GUESS;
        snatch = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch.NONE;
        rescue = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue.NONE;
        finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.NONE;
        frozenAt = 0;
        still = -1;
        watchOnly = false;
        moment = false;
        stabAt = -1;
        crept = creptFrom = 0;
        slipAt = lostAt = wakeAt = fightAt = beatenAt = peterAt = claireGoneAt = -1;
        stillSpun = wave = -1;
        waveLead = 30;
        rewind = IntroBlast.REWIND_TICKS;
        beginning = false;
    }

    /** Whether the held film is moving now (the way back's stab running on), rather than held dead still. */
    static boolean stabbing(float partial) {
        return stabAt >= 0 && stillAt(partial) < com.jayptucker.heroesevolved.time.wayback.WayBackMoment.STAB_HELD;
    }

    /**
     * Blocks the frozen blast has come nearer than the film holds it: eased in over a few ticks after each slip and
     * shuddering as it settles; once the hold is lost, time runs and it comes on at the film's own speed when time
     * resumes ({@code Finale.edge} after {@code RESUMES}), gathering pace over its first ticks.
     */
    public static float creep(float partial) {
        if (!inMoment()) return 0;
        float at = crept;
        if (slipAt >= 0) {
            float k = since(slipAt, partial), in = Mth.clamp(k / 4, 0, 1);
            at = Mth.lerp(in * in * (3 - 2 * in), creptFrom, crept) + tremble(partial) * Mth.sin(k * 2.4F);
        }
        if (lostAt >= 0) {
            float k = Math.max(0, since(lostAt, partial));
            at += IntroBlast.SPEED * 1.6F * k * k / (k + 8);
        }
        return at;
    }

    /** How hard what hangs in the frozen air is shaking now, in blocks: a slip's shudder dying away, 0 otherwise. */
    public static float tremble(float partial) {
        if (!inMoment() || slipAt < 0) return 0;
        float k = since(slipAt, partial);
        return k < 0 || k > SHUDDER ? 0 : SHUDDER_SWING * (1 - k / SHUDDER);
    }

    /** Whether the held moment's Claire is gone from Noah's arms: Sylar took her (the way back's theft, or an earlier one). */
    public static boolean claireGone() { return active && claireGoneAt >= 0; }

    /** Whether the way back's hold is lost: time is running, and the blast is coming on. */
    public static boolean lost() { return lostAt >= 0; }

    /** Whether this is the way back's frozen moment (not the awakening, nor Vibe's vision of it). */
    public static boolean inMoment() { return active && moment && still >= 0; }

    /**
     * Whether Sylar's fight is on in the way back, as this client knows it: the moment held after the stab. The city's
     * rules ask it through {@code WayBack.fighting} on this side (registered by {@link IntroDirector}); the server decides.
     */
    public static boolean fightOn() { return inMoment() && stabAt >= 0; }

    /** Whether the vision's first act is showing the Last Day's film held still (or spinning back from it). */
    public static boolean isStill() { return active && still >= 0; }

    /** The held film's tick this frame: the still, or running back toward the blast being taken hold of after the grab. */
    static float stillAt(float partial) {
        if (!active || still < 0) return -1;
        // The way back: the frame lurches and the film runs on at its own pace to just past the thrust, and holds.
        if (stabAt >= 0) return Math.min(com.jayptucker.heroesevolved.time.wayback.WayBackMoment.STAB_HELD, still + Math.max(0, since(stabAt, partial)));
        if (stillSpun < 0) return still;
        float k = Mth.clamp(since(stillSpun, partial) / SPIN_BACK, 0, 1);
        return Mth.lerp(k * k * (3 - 2 * k), still, com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.HOLD);
    }

    /**
     * The vision's own clock while time is stopped, in ticks since arriving at Ted's side: held where it stopped, then
     * run back to the arrival over {@link #rewind} ticks (eased at both ends), where the beginning holds.
     */
    static float visionClock(float partial) {
        float span = freeze - arrival;
        float since = since(freeze, partial);
        if (since < IntroBlast.FREEZE_TICKS) return span;
        float r = Mth.clamp((since - IntroBlast.FREEZE_TICKS) / rewind, 0, 1);
        return span * (1 - r * r * (3 - 2 * r));
    }

    /** The scene's clock ({@link com.jayptucker.heroesevolved.client.FilmClock}), and ticks by it since {@code start}. */
    static double now(float partial) { return com.jayptucker.heroesevolved.client.FilmClock.now(partial); }
    static float since(double start, float partial) { return com.jayptucker.heroesevolved.client.FilmClock.since(start, partial); }

    /** Ticks from arrival to the flash when no wave has set it (the vision's light comes when Ted's wave does). */
    static int lead() { return 4 * 60 * 20; }

    /** Ticks since the flash, as the scene shows them: still while frozen, falling while rewinding. */
    public static float t(float partial) {
        if (!active) return Float.NEGATIVE_INFINITY;
        if (prologue) {
            float since = sinceLight(partial);
            if (finale.playing(since) || finale.on() && since >= finale.start()) return finale.blastTime(finale.c(since));
            return NEVER;
        }
        // The vision's first act: the film's blast, held where it was when Sylar appeared (in the way back, as near as the
        // holder's grip has let it come).
        if (still >= 0) return finale.blastTime(stillAt(partial), creep(partial));
        // It has all run back: long before the light.
        if (vision && beginning) return -10000;
        if (freeze >= 0) {
            float since = since(freeze, partial);
            if (since < IntroBlast.FREEZE_TICKS) return frozenAt;
            // The vision runs all the way back to the arrival, the blast with it (its own clock is the scene's, less
            // the ticks from arriving to the light).
            if (vision && detonation >= 0) return visionClock(partial) - (detonation - arrival);
            float r = Mth.clamp((since - IntroBlast.FREEZE_TICKS) / IntroBlast.REWIND_TICKS, 0, 1);
            float eased = r * r * (3 - 2 * r);
            return Mth.lerp(eased, frozenAt, REWOUND);
        }
        if (detonation >= 0) return since(detonation, partial);
        // At Ted's side the light comes when his wave says: steady till then, rising over the wave's last ticks.
        if (vision) return wave >= 0 ? since(wave, partial) - waveLead : -BEFORE_WAVE;
        if (arrival >= 0) return since(arrival, partial) - lead();
        return Float.NEGATIVE_INFINITY;
    }

    /** Ticks since the prologue's light appeared, or -1 before it. */
    static float sinceLight(float partial) { return prologue && light != DARK ? since(light, partial) : -1; }

    /**
     * How much of the Last Day's dust is on {@code body}, from 0 to 1: settling over the second after the wave reached
     * where it stands ({@code PrologueTimeline.hits}, the server's own knock-down sum). Down in the safe house everyone came
     * from the street after it, so they all carry it. 0 outside the Last Day.
     */
    public static float lastDayDust(net.minecraft.world.entity.Entity body, float partial) {
        float t = sinceLight(partial);
        if (t < com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.WAVE || !TimeIntroService.isCity(body.level())) return 0;
        if (body.getY() < com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y - 4)
            return Mth.clamp((t - com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.WAVE - 60) / 20F, 0, 1);
        double x = Mth.lerp(partial, body.xo, body.getX()), z = Mth.lerp(partial, body.zo, body.getZ());
        return Mth.clamp((t - com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.hits(x, z) - 3) / 18F, 0, 1);
    }

    static boolean frozen(float partial) {
        return freeze >= 0 && since(freeze, partial) < IntroBlast.FREEZE_TICKS;
    }

    static boolean rewinding(float partial) {
        return freeze >= 0 && since(freeze, partial) >= IntroBlast.FREEZE_TICKS;
    }

    /** Time held or running backwards. */
    static boolean stopped() { return freeze >= 0; }
}
