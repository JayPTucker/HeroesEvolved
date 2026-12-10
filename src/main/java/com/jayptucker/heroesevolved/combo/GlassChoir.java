package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sonic.SonicService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Glass Choir (Cryokinesis and Sonic Resonance; id {@code shatter_note}, its first name, kept so cooldowns and balance match): frost climbs the foe and glazes it in a thin skin of ice. The sonic
 * hums, and sends one note after another into it, each higher than the last; every note that lands rings the glaze and
 * cracks it further, until the last, a cry, finds its pitch and the glaze bursts.
 *
 * <p>The glaze and its cracks are drawn by {@code CryoArt}, the notes by {@code SonicArt}, on these beats: note
 * {@code i} leaves the mouth at {@link #noteAt} and rings the glaze {@link #TRAVEL} ticks later.</p>
 */
public final class GlassChoir implements PowerCombos.Combo {
    public static final GlassChoir COMBO = new GlassChoir();

    /**
     * The glaze is whole by GLAZED; NOTES notes leave the mouth from FIRST_NOTE, one every NOTE_EVERY ticks, each
     * ringing the glaze TRAVEL ticks later; the cry leaves at CRY and the glaze bursts at LAND.
     */
    public static final int GLAZED = 10, NOTES = 4, FIRST_NOTE = 12, NOTE_EVERY = 5, TRAVEL = 3,
            CRY = FIRST_NOTE + NOTES * NOTE_EVERY, LAND = CRY + TRAVEL, TICKS = LAND + 20;

    private GlassChoir() {}

    /** The tick note {@code i} leaves the sonic's mouth; the cry is note {@link #NOTES}. */
    public static int noteAt(int i) { return FIRST_NOTE + i * NOTE_EVERY; }

    /** The tick note {@code i} rings the glaze. */
    public static int ringsAt(int i) { return noteAt(i) + TRAVEL; }

    /** How cracked the glaze is at {@code t}: 0 whole, 1 at the cry (one step a note). */
    public static float cracked(float t) {
        int rung = 0;
        for (int i = 0; i < NOTES; i++) if (t >= ringsAt(i)) rung++;
        return rung / (float) NOTES;
    }

    @Override public String id() { return "shatter_note"; }
    @Override public ResourceLocation first() { return ModAbilities.CRYOKINESIS_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SONIC_RESONANCE_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer cryo = run.first, sonic = run.second;
        ArmPosePayload.show(cryo, ArmPose.CRYO_WEAVE, GLAZED + 2);
        ArmPosePayload.show(sonic, ArmPose.SONIC_HUM, CRY - 2);
        PowerCombos.show(run, Piece.COMBO_SHATTER_GLAZE, Piece.COMBO_SHATTER_NOTES, run.height());
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.POWDER_SNOW_STEP, 1.2F, .6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age < GLAZED && age % 2 == 0) {
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_PLACE, .6F, .9F + age * .05F);
            // Cold right up to the point of freezing, never past it: a frozen foe would shatter for half again.
            int room = run.target.getTicksRequiredToFreeze() - 1 - run.target.getTicksFrozen();
            if (room > 0) CryoService.chill(run.target, Math.min(30, room), run.first);
        }
        for (int i = 0; i < NOTES; i++) {
            // Each note a step higher; each that lands rings the ice and cracks it.
            if (age == noteAt(i)) PowerCombos.sound(run.level(), run.second.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1F, .7F + i * .25F);
            if (age == ringsAt(i)) {
                PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, .8F + i * .25F);
                PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_HIT, .9F, 1.2F + i * .15F);
            }
        }
        if (age == CRY - 2) ArmPosePayload.show(run.second, ArmPose.SONIC_CRY, 14);
        if (age == CRY) PowerCombos.sound(run.level(), run.second.position(), ModSounds.SONIC_CRY.get(), 1.2F, 1.5F);
    }

    @Override public void land(Run run) {
        ServerPlayer cryo = run.first, sonic = run.second;
        // The glaze bursting on it (the cryokinetic's) and the note that burst it (the sonic's): a foe cold can't touch
        // still takes the sound.
        PowerCombos.strike(run, sonic, damage -> {
            CryoService.shatterHit(cryo, run.target, damage * .45F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            SonicService.hit(sonic, run.target, damage * .55F);
        });
        PowerCombos.splash(run, sonic, (other, damage) -> {
            SonicService.hit(sonic, other, damage);
            CryoService.chill(other, 40, cryo);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GLASS_BREAK, 1.6F, 1.3F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, 1.2F);
        PowerCombos.sound(run.level(), run.foe(), ModSounds.SONIC_BURST.get(), 1F, 1.2F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 24, .28F, 8);
    }
}
