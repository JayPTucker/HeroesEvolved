package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Thousand Thunders (Space-Time and Electrokinesis): the time-bender tears space open round the foe, one fold after
 * another, and out of each steps a copy of the electrokinetic, real skin and all; the copies call the charge into their
 * hands together, and on one tick every one of them, and the real one too, fires a bolt into the foe.
 *
 * <p>The copies are drawn by {@code BodyCopies} (the electrokinetic's own body, re-drawn at each {@link #spot}), the
 * folds by {@code TimeArt} and the bolts by {@code ElectroArt}, all on these beats.</p>
 */
public final class ThousandThunders implements PowerCombos.Combo {
    public static final ThousandThunders COMBO = new ThousandThunders();

    /** How many copies ring the foe, and how far from it they stand. */
    public static final int COPIES = 6;
    public static final double RADIUS = 3.2;
    /** The first fold opens at FOLD, the next EVERY ticks later; a copy steps out over STEP ticks. */
    public static final int FOLD = 4, EVERY = 2, STEP = 5;
    /** The charge gathers in every hand from CHARGE; the bolts land at LAND; the copies fade and the folds shut by CLOSED. */
    public static final int CHARGE = 18, LAND = 32, CLOSED = 48, TICKS = 54;

    private ThousandThunders() {}

    /** Where copy {@code i} stands round the foe: spaced evenly, half a step off the line to the real one. */
    public static Vec3 spot(Vec3 foe, Vec3 electro, int i) {
        Vec3 d = electro.subtract(foe);
        double base = d.x * d.x + d.z * d.z < 1e-4 ? 0 : Math.atan2(d.z, d.x);
        double angle = base + Math.PI / COPIES + i * 2 * Math.PI / COPIES;
        return foe.add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
    }

    /** The tick copy {@code i}'s fold opens. */
    public static int opens(int i) { return FOLD + i * EVERY; }

    /** The tick copy {@code i} steps back into its fold after the bolts; its fold is shut four ticks later. */
    public static int leaves(int i) { return LAND + 6 + i; }

    /** Where copy {@code i}'s charging hand is: a little in front of its chest, toward the foe. */
    public static Vec3 hand(Vec3 foe, Vec3 electro, int i) {
        Vec3 at = spot(foe, electro, i), in = foe.subtract(at).multiply(1, 0, 1).normalize();
        return at.add(in.scale(.55)).add(0, 1.3, 0);
    }

    @Override public String id() { return "thousand_thunders"; }
    @Override public ResourceLocation first() { return ModAbilities.TIME_MANIPULATION_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer time = run.first, electro = run.second;
        ArmPosePayload.show(time, ArmPose.TIME_SPLIT, FOLD + COPIES * EVERY + 6);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CALL, LAND - 2);
        float height = run.height();
        // Both pieces carry the foe's feet and the electrokinetic's, so the folds and the copies stand on the same spots.
        // The copies stand on the ground round the foe, under one hovering a little way up too; the bolts find its body.
        PowerCombos.show(run.level(), Piece.COMBO_THUNDER_FOLD, run.ground, electro.position(), height, time, run.target.getId());
        PowerCombos.show(run.level(), Piece.COMBO_THUNDER_BOLTS, run.ground, electro.position(), height, electro, run.target.getId());
        PowerCombos.sound(run.level(), time.position(), SoundEvents.BEACON_ACTIVATE, .8F, 1.6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        for (int i = 0; i < COPIES; i++)
            if (age == opens(i))
                PowerCombos.sound(run.level(), spot(run.anchor, run.second.position(), i), SoundEvents.ENDERMAN_TELEPORT, .45F, 1.5F + i * .06F);
        if (age >= CHARGE && age < LAND && (age - CHARGE) % 4 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.BEEHIVE_WORK, .7F, .6F + (age - CHARGE) * .05F);
        if (age == CHARGE) PowerCombos.shudder(run.target);
        if (age == LAND - 2) ArmPosePayload.show(run.second, ArmPose.ELECTRO_RELEASE, 12);
    }

    @Override public void land(Run run) {
        ServerPlayer electro = run.second;
        PowerCombos.strike(run, electro, damage -> ElectroService.shock(electro, run.target, damage));
        PowerCombos.splash(run, electro, (other, damage) -> ElectroService.shock(electro, other, damage));
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_THUNDER, 1.1F, 1.3F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.TRIDENT_THUNDER.value(), 1.3F, 1.1F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .35F, 10);
    }
}
