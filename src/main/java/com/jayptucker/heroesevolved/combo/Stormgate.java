package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.RiftFall;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Stormgate (Vibe and Electrokinesis): Vibe tears a breach open high over the foe, into a storm somewhere else; the
 * electrokinetic reaches up and draws the far storm's lightning through it: it crawls round the breach's lip, and bolt
 * after bolt comes down on the foe, the last one colossal. Then the breach slams shut.
 *
 * <p>The breach is drawn by {@code VibeArt}, everything electric by {@code ElectroArt}, on these beats; {@link #gate}
 * and {@link #boltAt} place and time them for both.</p>
 */
public final class Stormgate implements PowerCombos.Combo {
    public static final Stormgate COMBO = new Stormgate();

    /**
     * The breach is open by OPEN; the far storm answers from CALL; the small bolts come down at {@link #boltAt}; the great
     * one at LAND; the breach shuts at SHUT.
     */
    public static final int OPEN = 10, CALL = 12, BOLTS = 3, FIRST_BOLT = RiftFall.WARNING, BOLT_EVERY = 4,
            LAND = FIRST_BOLT + BOLTS * BOLT_EVERY, SHUT = LAND + 10, TICKS = LAND + 26;
    /** How high over the foe's feet the breach opens, and its half-width. */
    public static final double SKY = 8;
    public static final float MOUTH = 1.9F;

    private Stormgate() {}

    /** The breach's middle, over a foe at {@code feet}. */
    public static Vec3 gate(Vec3 feet) { return feet.add(0, SKY, 0); }

    /** The tick small bolt {@code i} comes down. */
    public static int boltAt(int i) { return FIRST_BOLT + i * BOLT_EVERY; }

    @Override public String id() { return "stormgate"; }
    @Override public ResourceLocation first() { return ModAbilities.VIBE_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The breach overhead. */
    @Override public double rise() { return SKY + 1; }

    @Override public void start(Run run) {
        ServerPlayer vibe = run.first, electro = run.second;
        // Rift Fall's gesture: arms up tearing the sky, dragged down RiftFall.WARNING ticks in, as the first bolt comes through.
        ArmPosePayload.show(vibe, ArmPose.VIBE_RIFT, RiftFall.WARNING + 10);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CUP, LAND - ElectroGeometry.STRIKE_DELAY);
        float height = run.target.getBbHeight();
        PowerCombos.show(run, Piece.COMBO_STORMGATE_BREACH, Piece.COMBO_STORMGATE_BOLTS, height);
        PowerCombos.sound(run.level(), gate(run.anchor), ModSounds.VIBE_BREACH.get(), 1.4F, .7F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 sky = gate(run.anchor);
        if (age == CALL) PowerCombos.sound(run.level(), sky, ModSounds.ELECTRO_THUNDER.get(), .8F, .7F);
        if (age > CALL && age < LAND && age % 3 == 0) PowerCombos.sound(run.level(), sky, ModSounds.ELECTRO_ARC.get(), .7F, .8F + age * .02F);
        // The great bolt is called down: the hand up at the sky, snapped forward as it lands.
        if (age == LAND - ElectroGeometry.STRIKE_DELAY) ArmPosePayload.show(run.second, ArmPose.ELECTRO_CALL, ElectroGeometry.STRIKE_DELAY + 8);
        // The small bolts: each one lands on the foe (a flinch; the blow is all at once, at LAND).
        for (int i = 0; i < BOLTS; i++)
            if (age == boltAt(i)) {
                PowerCombos.shudder(run.target);
                PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_BOLT.get(), 1.2F, 1.1F + i * .1F);
                PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_IMPACT, .6F, 1.4F);
            }
        if (age == SHUT) PowerCombos.sound(run.level(), sky, ModSounds.VIBE_SHUT.get(), 1.4F, .7F);
    }

    @Override public void land(Run run) {
        ServerPlayer electro = run.second;
        PowerCombos.strike(run, electro, damage -> ElectroService.shock(electro, run.target, damage));
        PowerCombos.splash(run, electro, (other, damage) -> ElectroService.shock(electro, other, damage));
        PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_THUNDER.get(), 2F, .7F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2F, .9F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 36, .42F, 12);
    }
}
