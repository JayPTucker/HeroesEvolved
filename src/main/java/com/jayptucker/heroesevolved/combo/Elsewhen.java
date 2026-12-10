package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Elsewhen (Vibe and Space-Time): Vibe tears breaches open round the foe, one after another; the time-bender turns a
 * crown backward and sets each one to a different moment, a clock in each mouth spinning back and stopping at its hour;
 * out of every breach steps the foe itself, as it was then, and all its past selves walk in and slam into it at once.
 * The breaches slam shut and the foe is left reeling, a few seconds out of step.
 *
 * <p>The breaches are drawn by {@code VibeArt}, the clocks and the trails by {@code TimeArt}, and the past selves (the
 * foe's own body) by {@code BodyCopies}, on these beats; {@link #spot} and {@link #self} place them for all three.</p>
 */
public final class Elsewhen implements PowerCombos.Combo {
    public static final Elsewhen COMBO = new Elsewhen();

    /** The breaches round the foe, and how far out they stand. */
    public static final int BREACHES = 4;
    public static final double RADIUS = 2.8;
    /**
     * Breach {@code i} opens at {@link #opens}; the clocks are set by SET; the past selves step out at STEP, walk in, and
     * rush the last stretch from RUSH to LAND; the breaches shut a few ticks after.
     */
    public static final int FIRST = 2, EVERY = 3, SET = FIRST + BREACHES * EVERY + 4, STEP = SET + 4, RUSH = STEP + 8,
            LAND = RUSH + 4, SHUT = LAND + 4, TICKS = LAND + 20;
    /** How long the foe is left out of step (slowed) after the blow. */
    public static final int DAZED = 50;

    private Elsewhen() {}

    /** The tick breach {@code i} opens. */
    public static int opens(int i) { return FIRST + i * EVERY; }

    /** Where breach {@code i} stands round a foe at {@code feet}: corners of a square turned off the line to Vibe, so none is on a player. */
    public static Vec3 spot(Vec3 feet, Vec3 vibe, int i) {
        Vec3 d = vibe.subtract(feet).multiply(1, 0, 1);
        double base = d.lengthSqr() < 1e-4 ? 0 : Math.atan2(d.z, d.x);
        double angle = base + Math.PI / 4 + i * Math.PI * 2 / BREACHES;
        return feet.add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
    }

    /** A breach mouth's half-height round a foe this tall: room for it to step through. */
    public static float mouthHalfHeight(float h) { return Math.max(1.05F, h * .62F); }

    /** A breach mouth's half-width round a foe this wide. */
    public static float mouthHalfWidth(float w) { return Math.max(.7F, w * .8F); }

    /** The middle of a breach mouth standing at {@code spot} (its foot on the ground). */
    public static Vec3 mouth(Vec3 spot, float h) { return spot.add(0, mouthHalfHeight(h) * .95, 0); }

    /**
     * Where past self {@code i} stands at {@code t}: in its breach until STEP, walking in to arm's length by RUSH, then into
     * the foe by LAND. Feet, relative to nothing: a world position.
     */
    public static Vec3 self(Vec3 feet, Vec3 vibe, int i, float t) {
        Vec3 spot = spot(feet, vibe, i);
        float walk = Mth.clamp((t - STEP) / (RUSH - STEP), 0, 1), rush = Mth.clamp((t - RUSH) / (LAND - RUSH), 0, 1);
        double out = (RADIUS - .2) + (1.2 - (RADIUS - .2)) * walk * (2 - walk) - 1.2 * rush * rush;
        return feet.add(spot.subtract(feet).normalize().scale(Math.max(0, out)));
    }

    @Override public String id() { return "elsewhen"; }
    @Override public ResourceLocation first() { return ModAbilities.VIBE_ID; }
    @Override public ResourceLocation second() { return ModAbilities.TIME_MANIPULATION_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer vibe = run.first, time = run.second;
        ArmPosePayload.show(vibe, ArmPose.VIBE_OPEN, EVERY * 2);
        ArmPosePayload.show(time, ArmPose.TIME_WIND, STEP);
        // Every piece is placed from where Vibe stood as it began (the target), so the breaches, the clocks and the selves
        // agree however the players move after.
        Vec3 from = vibe.position();
        run.state = from;
        float height = run.target.getBbHeight();
        PowerCombos.show(run.level(), Piece.COMBO_ELSEWHEN_BREACHES, run.anchor, from, height, vibe, run.target.getId());
        PowerCombos.show(run.level(), Piece.COMBO_ELSEWHEN_CLOCKS, run.anchor, from, height, time, run.target.getId());
        // The past selves: the foe's own body drawn again on Elsewhen.self's path, bound to the foe.
        PowerCombos.show(run.level(), Piece.COMBO_ELSEWHEN_SELVES, run.anchor, from, height, run.target, run.target.getId());
    }

    @Override public void tick(Run run) {
        int age = run.age();
        for (int i = 0; i < BREACHES; i++)
            if (age == opens(i)) {
                PowerCombos.sound(run.level(), spot(run.anchor, (Vec3) run.state, i), ModSounds.VIBE_BREACH.get(), .9F, 1F + i * .08F);
                if (i > 0 && i % 2 == 0) ArmPosePayload.show(run.first, ArmPose.VIBE_OPEN, EVERY * 2);
            }
        if (age > SET - 8 && age <= SET && age % 2 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.NOTE_BLOCK_HAT.value(), .5F, 2F - (age - SET + 8) * .1F);
        if (age == SET) PowerCombos.sound(run.level(), run.anchor, ModSounds.TIME_STOP.get(), .8F, 1.5F);
        if (age == STEP) {
            ArmPosePayload.show(run.second, ArmPose.TIME_FRAME, RUSH - STEP);
            PowerCombos.sound(run.level(), run.anchor, ModSounds.TIME_BLINK.get(), 1F, .7F);
        }
        if (age == RUSH - 2) ArmPosePayload.show(run.second, ArmPose.TIME_THROW, 14);
        if (age == RUSH) PowerCombos.sound(run.level(), run.anchor, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .6F);
        if (age == SHUT) PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_SHUT.get(), 1.2F, 1F);
    }

    @Override public void land(Run run) {
        ServerPlayer time = run.second;
        // Every past self lands at once: all of it the time-bender's, and nothing any foe is immune to.
        PowerCombos.strike(run, time, damage -> StyleHits.hurt(time, run.target, damage));
        if (run.target.isAlive()) run.target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZED, 2), time);
        PowerCombos.splash(run, time, (other, damage) -> StyleHits.hurt(time, other, damage));
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, .6F);
        PowerCombos.sound(run.level(), run.foe(), ModSounds.TIME_BLINK.get(), 1.4F, 1.3F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .32F, 10);
    }
}
