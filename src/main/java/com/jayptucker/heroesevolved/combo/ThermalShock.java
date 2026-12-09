package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Thermal Shock (Cryokinesis and Pyrokinesis): frost climbs the foe from its feet and seals it in a prism of ice while
 * the pyrokinetic feeds a fire between cupped palms; at the last moment they drop into a horse stance and thrust a palm
 * of fire into the ice, and the cold and the heat meet: the prism bursts into flying shards in a blast of steam.
 *
 * <p>The ice and the shards are drawn by {@code CryoArt}, the fire and the steam by {@code PyroArt}, on these beats.</p>
 */
public final class ThermalShock implements PowerCombos.Combo {
    public static final ThermalShock COMBO = new ThermalShock();

    /** Frost climbs until SEALED; the fire gathers until PALM, when the jet leaves the palm; it meets the ice at LAND. */
    public static final int SEALED = 16, PALM = 24, LAND = 30, TICKS = 50;

    private ThermalShock() {}

    @Override public String id() { return "thermal_shock"; }
    @Override public ResourceLocation first() { return ModAbilities.CRYOKINESIS_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PYROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer cryo = run.first, pyro = run.second;
        ArmPosePayload.show(cryo, ArmPose.CRYO_PRISON, LAND);
        ArmPosePayload.show(pyro, ArmPose.FIRE_FORGE, PALM - 2);
        float height = run.target.getBbHeight();
        PowerCombos.show(run.level(), Piece.COMBO_THERMAL_FROST, run.anchor, pyro.position(), height, cryo, run.target.getId());
        PowerCombos.show(run.level(), Piece.COMBO_THERMAL_FIRE, run.anchor, cryo.position(), height, pyro, run.target.getId());
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.POWDER_SNOW_STEP, 1.2F, .6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age < SEALED && age % 3 == 0) {
            // Cold right up to the point of freezing, never past it: a frozen foe shatters for half again, and that made
            // this combo hit 60% harder than the others. (One frozen before the combo began still shatters.)
            int room = run.target.getTicksRequiredToFreeze() - 1 - run.target.getTicksFrozen();
            if (room > 0) CryoService.chill(run.target, Math.min(40, room), run.first);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_STEP, .7F, .7F + age * .05F);
        }
        if (age == SEALED) {
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_PLACE, 1.2F, .5F);
            PowerCombos.shudder(run.target);
        }
        if (age > 4 && age < PALM && age % 4 == 0) PowerCombos.sound(run.level(), run.second.position(), SoundEvents.FIRE_AMBIENT, 1F, 1.2F);
        // The fire palm thrusts two ticks into its gesture, as the jet leaves it.
        if (age == PALM - 2) ArmPosePayload.show(run.second, ArmPose.FIRE_PALM, 16);
        if (age == PALM) PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BLAZE_SHOOT, 1.2F, .8F);
    }

    @Override public void land(Run run) {
        ServerPlayer cryo = run.first;
        PowerCombos.strike(run, cryo, damage -> CryoService.shatterHit(cryo, run.target, damage));
        PowerCombos.splash(run, cryo, (other, damage) -> {
            CryoService.shatterHit(cryo, other, damage);
            CryoService.chill(other, 60, cryo);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GLASS_BREAK, 1.6F, .6F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.FIRE_EXTINGUISH, 1.6F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .32F, 9);
    }
}
