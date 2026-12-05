package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.story.AvenueService;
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

    /** Whether the scene playing is the Time vision (not the Last Day or the avenue at 6:14). */
    public static boolean isVision() { return vision; }
    static long arrival = -1, detonation = -1, freeze = -1;
    /**
     * The Last Day's prologue: the light appears ({@link #light}) and grows for {@link #run} ticks, surging, but never
     * goes off while anyone is there to see it. {@link #underground} once this player is down in the safe house.
     */
    static boolean prologue, underground;
    static long light = -1;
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
        arrival = detonation = freeze = light = -1;
        facades = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Facades.GUESS;
        snatch = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch.NONE;
        rescue = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue.NONE;
        finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.NONE;
        frozenAt = 0;
        still = -1;
        stillSpun = wave = -1;
        waveLead = 30;
        rewind = IntroBlast.REWIND_TICKS;
        beginning = false;
    }

    /** Whether the vision's first act is showing the Last Day's film held still (or spinning back from it). */
    public static boolean isStill() { return active && still >= 0; }

    /** The held film's tick this frame: the still, or running back toward the blast being taken hold of after the grab. */
    static float stillAt(float partial) {
        if (!active || still < 0) return -1;
        if (stillSpun < 0) return still;
        float k = Mth.clamp((now(partial) - stillSpun) / SPIN_BACK, 0, 1);
        return Mth.lerp(k * k * (3 - 2 * k), still, com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.HOLD);
    }

    /**
     * The vision's own clock while time is stopped, in ticks since arriving at Ted's side: held where it stopped, then
     * run back to the arrival over {@link #rewind} ticks (eased at both ends), where the beginning holds.
     */
    static float visionClock(float partial) {
        float span = freeze - arrival;
        float since = now(partial) - freeze;
        if (since < IntroBlast.FREEZE_TICKS) return span;
        float r = Mth.clamp((since - IntroBlast.FREEZE_TICKS) / rewind, 0, 1);
        return span * (1 - r * r * (3 - 2 * r));
    }

    static float now(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime() + partial;
    }

    /** Ticks from arrival to the flash, on the avenue at 6:14 (the vision's light comes when Ted's wave does). */
    static int lead() { return AvenueService.LIGHT_TICK; }

    /** Ticks since the flash, as the scene shows them: still while frozen, falling while rewinding. */
    public static float t(float partial) {
        if (!active) return Float.NEGATIVE_INFINITY;
        if (prologue) {
            float since = sinceLight(partial);
            if (finale.playing(since) || finale.on() && since >= finale.start()) return finale.blastTime(finale.c(since));
            return NEVER;
        }
        // The vision's first act: the film's blast, held where it was when Sylar appeared.
        if (still >= 0) return finale.blastTime(stillAt(partial));
        // It has all run back: long before the light.
        if (vision && beginning) return -10000;
        float now = now(partial);
        if (freeze >= 0) {
            float since = now - freeze;
            if (since < IntroBlast.FREEZE_TICKS) return frozenAt;
            // The vision runs all the way back to the arrival, the blast with it (its own clock is the scene's, less
            // the ticks from arriving to the light).
            if (vision && detonation >= 0) return visionClock(partial) - (detonation - arrival);
            float r = Mth.clamp((since - IntroBlast.FREEZE_TICKS) / IntroBlast.REWIND_TICKS, 0, 1);
            float eased = r * r * (3 - 2 * r);
            return Mth.lerp(eased, frozenAt, REWOUND);
        }
        if (detonation >= 0) return now - detonation;
        // At Ted's side the light comes when his wave says: steady till then, rising over the wave's last ticks.
        if (vision) return wave >= 0 ? now - wave - waveLead : -BEFORE_WAVE;
        if (arrival >= 0) return now - arrival - lead();
        return Float.NEGATIVE_INFINITY;
    }

    /** Ticks since the prologue's light appeared, or -1 before it. */
    static float sinceLight(float partial) { return prologue && light >= 0 ? now(partial) - light : -1; }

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
        return freeze >= 0 && now(partial) - freeze < IntroBlast.FREEZE_TICKS;
    }

    static boolean rewinding(float partial) {
        return freeze >= 0 && now(partial) - freeze >= IntroBlast.FREEZE_TICKS;
    }

    /** Time held or running backwards. */
    static boolean stopped() { return freeze >= 0; }
}
