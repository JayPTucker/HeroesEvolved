package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Ice Age (Space-Time and Cryokinesis): the time-bender flicks the foe's moment forward, so time round it alone runs
 * fast: a clock under it races and sand pours. The cryokinetic's frost, fed into that hurried time, grows a century's
 * worth in seconds, a glacier built up round the foe layer on layer while days flicker across it. Then the time-bender
 * snaps their fingers, time snaps back, and the glacier crushes in on the foe and shatters.
 *
 * <p>The clock and the hurried time are drawn by {@code TimeArt}, the glacier and its shattering by {@code CryoArt}, on
 * these beats; {@link #radius}, {@link #height}, {@link #layerAt} and {@link #layerRadius} shape the glacier for both.</p>
 */
public final class IceAge implements PowerCombos.Combo {
    public static final IceAge COMBO = new IceAge();

    /**
     * The clock is down and time running fast by HURRIED; frost reaches the foe at FROST; layer {@code i} of the glacier
     * lands at {@link #layerAt}; the last is down by WHOLE; time snaps back at SNAP and the glacier crushes in by LAND.
     */
    public static final int HURRIED = 8, FROST = 8, LAYERS = 6, FIRST_LAYER = 11, EVERY = 4,
            WHOLE = FIRST_LAYER + (LAYERS - 1) * EVERY, SNAP = WHOLE + 4, LAND = SNAP + 4, TICKS = LAND + 24;

    private IceAge() {}

    /** The tick layer {@code i} (0 at the ground) lands. */
    public static int layerAt(int i) { return FIRST_LAYER + i * EVERY; }

    /** The glacier's radius at the ground round a foe this wide. */
    public static float radius(float width) { return Math.max(1.15F, width * .9F + .75F); }

    /** The glacier's height over a foe this tall. */
    public static float height(float h) { return h * 1.2F + .5F; }

    /** How far out layer {@code i} stands: a mound, narrowing as it climbs. */
    public static float layerRadius(int i, float width) { return radius(width) * (1 - .5F * i / LAYERS); }

    @Override public String id() { return "ice_age"; }
    @Override public ResourceLocation first() { return ModAbilities.TIME_MANIPULATION_ID; }
    @Override public ResourceLocation second() { return ModAbilities.CRYOKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer time = run.first, cryo = run.second;
        ArmPosePayload.show(time, ArmPose.TIME_TURN, HURRIED + 2);
        ArmPosePayload.show(cryo, ArmPose.CRYO_WEAVE, WHOLE + 2);
        float height = run.target.getBbHeight();
        PowerCombos.show(run, Piece.COMBO_ICEAGE_CLOCK, Piece.COMBO_ICEAGE_GLACIER, height);
        PowerCombos.sound(run.level(), run.anchor, ModSounds.TIME_SLOW_START.get(), .9F, 1.6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        // The clock's tick, faster and faster as the hurried time takes hold.
        int every = age < HURRIED ? 4 : age < WHOLE - 6 ? 2 : 1;
        if (age < SNAP && age % every == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.NOTE_BLOCK_HAT.value(), .45F, 1.4F + Math.min(.6F, age * .02F));
        if (age == HURRIED + 1) ArmPosePayload.show(run.first, ArmPose.TIME_FRAME, SNAP - HURRIED - 3);
        if (age >= FROST && age < WHOLE && age % 3 == 0) {
            // Cold right up to the point of freezing, never past it, as Thermal Shock: a frozen foe shatters for half again.
            int room = run.target.getTicksRequiredToFreeze() - 1 - run.target.getTicksFrozen();
            if (room > 0) CryoService.chill(run.target, Math.min(40, room), run.second);
        }
        for (int i = 0; i < LAYERS; i++)
            if (age == layerAt(i)) {
                PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_PLACE, 1F, .6F + i * .1F);
                PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_PLACE, .8F, .7F + i * .08F);
            }
        if (age == WHOLE) PowerCombos.shudder(run.target);
        if (age == SNAP - 2) ArmPosePayload.show(run.first, ArmPose.TIME_SNAP, 12);
        if (age == SNAP) {
            PowerCombos.sound(run.level(), run.anchor, ModSounds.TIME_STOP.get(), 1F, 1.3F);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_HIT, 1.2F, .5F);
        }
        if (age == LAND - 2) ArmPosePayload.show(run.second, ArmPose.CRYO_SHATTER, 14);
    }

    @Override public void land(Run run) {
        ServerPlayer time = run.first, cryo = run.second;
        // Half the ice shattering on it (the cryokinetic's), half the glacier's weight crushing in (the time-bender's):
        // a foe cold cannot touch still takes the crush.
        PowerCombos.strike(run, cryo, damage -> {
            CryoService.shatterHit(cryo, run.target, damage * .5F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(time, run.target, damage * .5F);
        });
        if (run.target.isAlive()) CryoService.chill(run.target, 60, cryo);
        PowerCombos.splash(run, cryo, (other, damage) -> {
            CryoService.shatterHit(cryo, other, damage);
            CryoService.chill(other, 60, cryo);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GLASS_BREAK, 1.6F, .5F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.ANVIL_LAND, .7F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .34F, 10);
    }
}
