package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Ice Storm (Cryokinesis and Electrokinesis): the cryokinetic throws the cold up off both palms into a small black cloud
 * over the foe, and hail starts to rattle down on it; the electrokinetic sends a bolt up into the cloud, charging it until
 * it flickers from inside like a thunderhead; then hail and lightning hammer down together.
 *
 * <p>The cloud and the hail are drawn by {@code CryoArt}, the charge and the lightning by {@code ElectroArt}, on these
 * beats; {@link #cloud} and {@link #cloudRadius} place the cloud for both.</p>
 */
public final class IceStorm implements PowerCombos.Combo {
    public static final IceStorm COMBO = new IceStorm();

    /**
     * The cloud gathers until FORMED; hail falls from HAIL; the charge is cupped until the hand goes up at the sky
     * ({@code ELECTRO_CALL}, {@link ElectroGeometry#STRIKE_DELAY} before the blow); the leader goes up into the cloud at
     * CHARGE as the hand rises, and it is lit through by LIT; the storm comes down at LAND as the hand snaps forward.
     */
    public static final int HAIL = 8, FORMED = 12, CHARGE = 22, LIT = 29, LAND = 32, TICKS = 54;
    /** How many bolts come down at the blow, and how many ticks apart. */
    public static final int BOLTS = 3, BOLT_EVERY = 2;

    private IceStorm() {}

    /** The cloud's middle, over a foe this tall standing at {@code feet}. */
    public static Vec3 cloud(Vec3 feet, float h) { return feet.add(0, h + 2.6, 0); }

    /** The cloud's reach round a foe this wide. */
    public static float cloudRadius(float width) { return 1.7F + width * .6F; }

    @Override public String id() { return "ice_storm"; }
    @Override public ResourceLocation first() { return ModAbilities.CRYOKINESIS_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The cloud overhead (over a foe of ordinary height). */
    @Override public double rise() { return 5.5; }

    @Override public void start(Run run) {
        ServerPlayer cryo = run.first, electro = run.second;
        ArmPosePayload.show(cryo, ArmPose.CRYO_WHITEOUT, LAND);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CUP, LAND - ElectroGeometry.STRIKE_DELAY);
        float height = run.target.getBbHeight();
        PowerCombos.show(run, Piece.COMBO_STORM_HAIL, Piece.COMBO_STORM_BOLTS, height);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.POWDER_SNOW_STEP, 1.2F, .5F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age < FORMED && age % 3 == 0) PowerCombos.sound(run.level(), run.anchor, SoundEvents.ELYTRA_FLYING, .25F, 1.6F);
        // Hail: a rattle on the foe, cold up to the point of freezing (never past it, or the blow would shatter for more).
        if (age >= HAIL && age < LAND && age % 4 == 0) {
            int room = run.target.getTicksRequiredToFreeze() - 1 - run.target.getTicksFrozen();
            if (room > 0) CryoService.chill(run.target, Math.min(20, room), run.first);
            // A flinch only as the hail begins: one every stone kept the foe in vanilla's red hurt tint the whole time.
            if (age == HAIL) PowerCombos.shudder(run.target);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_HIT, .8F, 1.5F + (age % 8) * .05F);
        }
        // The bolt is called down: the hand up at the sky, snapped forward as it lands.
        if (age == LAND - ElectroGeometry.STRIKE_DELAY) ArmPosePayload.show(run.second, ArmPose.ELECTRO_CALL, ElectroGeometry.STRIKE_DELAY + 8);
        if (age == CHARGE) {
            PowerCombos.sound(run.level(), run.second.position(), ModSounds.ELECTRO_BOLT.get(), 1F, 1.2F);
            PowerCombos.sound(run.level(), cloud(run.anchor, run.target.getBbHeight()), ModSounds.ELECTRO_THUNDER.get(), .5F, 1.4F);
        }
        if (age > CHARGE && age < LAND && age % 3 == 0)
            PowerCombos.sound(run.level(), cloud(run.anchor, run.target.getBbHeight()), ModSounds.ELECTRO_ARC.get(), .6F, .9F + (age - CHARGE) * .03F);
    }

    @Override public void land(Run run) {
        ServerPlayer cryo = run.first, electro = run.second;
        // Mostly the lightning; the rest the hail's weight of ice.
        PowerCombos.strike(run, electro, damage -> {
            CryoService.shatterHit(cryo, run.target, damage * .4F);
            // Two hits on one tick: without this the shock only deals what it has over the shatter (19.8 of 33).
            run.target.invulnerableTime = 0;
            ElectroService.shock(electro, run.target, damage * .6F);
        });
        PowerCombos.splash(run, electro, (other, damage) -> {
            ElectroService.shock(electro, other, damage);
            CryoService.chill(other, 40, cryo);
        });
        PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_THUNDER.get(), 1.6F, .9F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GLASS_BREAK, 1.2F, .8F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .32F, 9);
    }
}
