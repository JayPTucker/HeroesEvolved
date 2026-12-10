package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.amplify.AmpService;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.telepathy.TeleMotion;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Synapse (Telepathy and Electrokinesis): the telepath reaches into the foe's mind and lights its nerves, violet
 * lines spreading from the head down the spine and out along every limb; the electrokinetic calls lightning down
 * exactly those lines, from the head to the hands and feet, and the foe locks up and stays stunned.
 *
 * <p>The nerves are {@link #NERVES}, in the body's own frame and measured in its height and width, so both halves of
 * the drawing light the same lines; a point's {@link #depth} says when the telepath's light and the current reach it.</p>
 */
public final class Synapse implements PowerCombos.Combo {
    public static final Synapse COMBO = new Synapse();

    /**
     * The thread reaches the head by READ; the nerves light from READ to MAPPED; the bolt reaches the head at LAND
     * and runs to the extremities by LAND + RUN; the foe is stunned for STUN ticks after.
     */
    public static final int READ = 6, MAPPED = 20, LAND = 26, RUN = 4, STUN = 60, TICKS = LAND + 20;

    /**
     * The nerves: polylines of (across, up) pairs, across in the body's widths from the middle and up in its heights
     * from the feet. The brain, the spine, two arms, two legs and the ribs.
     */
    public static final float[][] NERVES = {
            {0, .86F, .3F, .93F}, {0, .86F, -.3F, .93F}, {0, .86F, 0, .97F},
            {0, .86F, 0, .76F, 0, .62F, 0, .47F},
            {0, .74F, .6F, .73F, .68F, .57F, .68F, .4F}, {0, .74F, -.6F, .73F, -.68F, .57F, -.68F, .4F},
            {0, .47F, .2F, .45F, .22F, .25F, .22F, .04F}, {0, .47F, -.2F, .45F, -.22F, .25F, -.22F, .04F},
            {0, .66F, .35F, .62F}, {0, .66F, -.35F, .62F}, {0, .56F, .3F, .52F}, {0, .56F, -.3F, .52F}};

    /** How far a point is from the head along the nerves, 0 at the head, about 1 at the hands and feet. */
    public static float depth(float across, float up) { return Math.max(0, (.86F - up) / .82F) + Math.abs(across) * .25F; }

    private Synapse() {}

    @Override public String id() { return "synapse"; }
    @Override public ResourceLocation first() { return ModAbilities.TELEPATHY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer mind = run.first, electro = run.second;
        ArmPosePayload.show(mind, ArmPose.TELE_READ, LAND - (int) TeleMotion.POINTING);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CUP, LAND - ElectroGeometry.STRIKE_DELAY);
        PowerCombos.show(run, Piece.COMBO_SYNAPSE_NERVES, Piece.COMBO_SYNAPSE_BOLT, run.target.getBbHeight());
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1F, 1.3F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age == READ) {
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, .6F);
            PowerCombos.shudder(run.target);
        }
        if (age > READ && age < MAPPED && age % 3 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_CHIME, .7F, .8F + (age - READ) * .05F);
        if (age == LAND - ElectroGeometry.STRIKE_DELAY)
            ArmPosePayload.show(run.second, ArmPose.ELECTRO_CALL, ElectroGeometry.STRIKE_DELAY + 8);
        if (age == LAND - (int) TeleMotion.POINTING) ArmPosePayload.show(run.first, ArmPose.TELE_COMMAND, 14);
        if (age == LAND - 6) PowerCombos.sound(run.level(), run.anchor, ModSounds.ELECTRO_POWER_UP.get(), 1F, 1.2F);
    }

    @Override public void land(Run run) {
        ServerPlayer mind = run.first, electro = run.second;
        // The current is the electrokinetic's; the lines it runs on are the telepath's: it locks the foe up.
        PowerCombos.strike(run, electro, damage -> ElectroService.shock(electro, run.target, damage));
        AmpService.stun(run.target, STUN);
        PowerCombos.splash(run, electro, (other, damage) -> ElectroService.shock(electro, other, damage));
        PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_BOLT.get(), 1.3F, 1F);
        PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_FRY.get(), 1F, 1.1F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.WARDEN_NEARBY_CLOSE, .6F, 1.6F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 20, .22F, 8);
        PowerCombos.later(run.level().getServer(), 10, () -> { if (run.target.isAlive()) PowerCombos.shudder(run.target); });
        PowerCombos.later(run.level().getServer(), 30, () -> { if (run.target.isAlive()) PowerCombos.shudder(run.target); });
    }
}
