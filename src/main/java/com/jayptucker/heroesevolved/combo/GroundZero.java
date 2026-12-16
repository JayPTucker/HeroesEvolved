package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Ground Zero (Regeneration and Induced Radioactivity): the regenerator charges in and seizes the foe, and holds on. The
 * radioactive player grows a core of heat in cupped hands and throws it at the two of them; it swells white between them
 * and goes off. The foe takes the blast. The regenerator burns in it: the heart monitor over them flattens, and then the
 * heart starts again and they get up, mended.
 *
 * <p>The regenerator never takes damage here; only the drawing burns them. Every foe within {@link #RADIUS} takes the
 * blast's splash, and the ring on the ground that shows that reach fills as the blast lands.</p>
 *
 * <p>The regenerator's run in, the core and the blast are drawn by {@code RadiationArt}, the hold, the burn and the
 * heartbeat by {@code RegenArt}, from the shape and beats here.</p>
 */
public final class GroundZero implements PowerCombos.Combo {
    public static final GroundZero COMBO = new GroundZero();

    /**
     * The regenerator reaches the foe at GRAB. The core grows in the radioactive player's hands until THROW, flies to the
     * pair in FLY ticks, swells between them from CRITICAL and goes off at LAND. The regenerator's heart starts again at
     * BEAT and they are mended by MENDED.
     */
    public static final int GRAB = 8, THROW = 18, FLY = 5, CRITICAL = THROW + FLY, LAND = CRITICAL + 6, BEAT = LAND + 9,
            MENDED = LAND + 20, TICKS = LAND + 28;

    /** The blast's reach on the ground: every foe in it takes the splash. */
    public static final float RADIUS = (float) PowerCombos.SPLASH_RADIUS;

    private GroundZero() {}

    /** Which side the regenerator holds on: the side they came from. */
    public static Vec3 side(Vec3 ground, Vec3 start) {
        Vec3 s = start.subtract(ground).multiply(1, 0, 1);
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** Where the regenerator stands holding a foe {@code width} across, on the ground at {@code ground}. */
    public static Vec3 grip(Vec3 ground, Vec3 start, float width) {
        return ground.add(side(ground, start).scale(width * .5 + .45));
    }

    /** Where the regenerator is at {@code t}: running in from {@code start}, then holding on. */
    public static Vec3 regen(Vec3 ground, Vec3 start, float width, float t) {
        Vec3 grip = grip(ground, start, width);
        if (t >= GRAB) return grip;
        float u = Mth.clamp(t / GRAB, 0, 1), e = u * u * (3 - 2 * u);
        return start.lerp(grip, e).add(0, Math.sin(u * Math.PI) * .3, 0);
    }

    /** Where the core goes off: between the two, at the regenerator's chest or the foe's middle, whichever is lower. */
    public static Vec3 core(Vec3 ground, float height) { return ground.add(0, Math.min(height * .5, 1.2), 0); }

    @Override public String id() { return "ground_zero"; }
    @Override public ResourceLocation first() { return ModAbilities.REGENERATION_ID; }
    @Override public ResourceLocation second() { return ModAbilities.RADIATION_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return 8; }

    @Override public void start(Run run) {
        ServerPlayer regen = run.first, rad = run.second;
        Vec3 start = regen.position();
        run.state = start;
        ArmPosePayload.show(regen, ArmPose.REGEN_TACKLE, GRAB + 1);
        ArmPosePayload.show(rad, ArmPose.RAD_CUP, THROW);
        PowerCombos.hover(regen, true);
        int foe = run.target.getId();
        float h = run.height();
        // Both carry the ground under the foe and the regenerator's start, so both find the same grip and core.
        PowerCombos.show(run.level(), Piece.COMBO_ZERO_CORE, run.ground, start, h, rad, foe);
        PowerCombos.show(run.level(), Piece.COMBO_ZERO_BODY, run.ground, start, h, regen, foe);
        PowerCombos.sound(run.level(), rad.position(), SoundEvents.BEACON_POWER_SELECT, .7F, .7F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 start = (Vec3) run.state, at = core(run.ground, run.height());
        float w = run.width();
        if (age <= GRAB) PowerCombos.glide(run.first, regen(run.ground, start, w, age), regen(run.ground, start, w, Math.min(GRAB, age + 1)));
        if (age == GRAB) {
            PowerCombos.still(run.first);
            PowerCombos.hover(run.first, false);
            PowerCombos.face(run.first, run.foe());
            ArmPosePayload.show(run.first, ArmPose.REGEN_HARDEN, LAND - GRAB + 2);
            PowerCombos.sound(run.level(), at, SoundEvents.PLAYER_ATTACK_STRONG, 1F, .7F);
            PowerCombos.flinch(run.target);
        }
        if (age < THROW && age % 4 == 0) PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BEACON_AMBIENT, .9F, .7F + age * .04F);
        if (age == THROW) {
            ArmPosePayload.show(run.second, ArmPose.RAD_POINT, 12);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BLAZE_SHOOT, 1F, .6F);
        }
        if (age == CRITICAL) {
            PowerCombos.shudder(run.target);
            PowerCombos.sound(run.level(), at, SoundEvents.BEACON_DEACTIVATE, 1.4F, .5F);
            PowerCombos.sound(run.level(), at, SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.2F);
        }
        // The heart starting again, twice; then up.
        if (age == LAND + 4) ArmPosePayload.show(run.first, ArmPose.REGEN_RISE, MENDED - LAND);
        if (age == BEAT || age == BEAT + 3) PowerCombos.sound(run.level(), run.first.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5F, 1.1F);
        if (age == MENDED) PowerCombos.sound(run.level(), run.first.position(), SoundEvents.PLAYER_LEVELUP, .5F, 1.6F);
    }

    @Override public void land(Run run) {
        ServerPlayer regen = run.first, rad = run.second;
        // The blast (the radioactive player's) and the grip that held the foe in it (the regenerator's). Every foe in reach
        // takes the splash and the sickness; the regenerator, at its heart, takes nothing.
        PowerCombos.strike(run, rad, damage -> {
            run.target.hurt(PowerDamage.of(rad), damage * .7F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(regen, run.target, damage * .3F);
            RadiationService.irradiate(run.target, rad, 2, 200);
        });
        PowerCombos.splash(run, rad, (other, damage) -> {
            other.hurt(PowerDamage.of(rad), damage);
            RadiationService.irradiate(other, rad, 1, 120);
        });
        Vec3 at = core(run.ground, run.height());
        PowerCombos.sound(run.level(), at, SoundEvents.GENERIC_EXPLODE.value(), 2F, .6F);
        PowerCombos.sound(run.level(), at, SoundEvents.WARDEN_SONIC_BOOM, 1F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .5F, 12);
        run.first.resetFallDistance();
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.hover(run.first, false);
        run.first.resetFallDistance();
    }
}
