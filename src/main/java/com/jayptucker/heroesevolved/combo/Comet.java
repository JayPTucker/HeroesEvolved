package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Comet (Telekinesis and Pyrokinesis): the far hand closes on the foe and lifts it high; the pyrokinetic throws fire
 * up after it until it hangs there burning; then the hand brings it down in an arc, a comet with a tail of flame, and
 * it lands beyond where it stood in a ring of fire.
 *
 * <p>The foe moves on {@link #at}, which the server (moving the body) and the art (drawing it, its flames and the hand)
 * share. A boss is not lifted: the fire gathers into a burning ball over it instead, and the hand throws that down
 * onto it ({@link #UNHELD} in the scale says which).</p>
 */
public final class Comet implements PowerCombos.Combo {
    public static final Comet COMBO = new Comet();

    /** Lifted until LIFTED; set alight from IGNITE; thrown at THROW; lands at LAND. */
    public static final int LIFTED = 14, IGNITE = 12, THROW = 26, LAND = 34, TICKS = 56;
    /** The part of the blow that is fire (the rest is the impact). */
    static final float FIRE_SHARE = .4F;
    /** How high the foe is lifted, and how far beyond where it stood it lands. */
    public static final double RISE = 4.5, THROW_DISTANCE = 3.5;
    /** Added to a piece's scale (the foe's height) when the foe is not held (a boss): only a ball of fire flies. */
    public static final float UNHELD = 32;

    private Comet() {}

    /**
     * Where the foe (or the ball of fire) is {@code t} ticks into the move: lifted from {@code anchor}, hanging with a
     * slow bob, then flung along an arc to {@code landing}, gathering speed.
     */
    public static Vec3 at(Vec3 anchor, Vec3 landing, float t) {
        Vec3 top = anchor.add(0, RISE, 0);
        if (t <= LIFTED) {
            float u = Mth.clamp(t / LIFTED, 0, 1);
            float eased = 1 - (1 - u) * (1 - u) * (1 - u);
            return anchor.add(0, RISE * eased, 0);
        }
        if (t <= THROW) {
            // Hanging; drawn back up a little just before the throw.
            float bob = Mth.sin((t - LIFTED) * .45F) * .12F;
            float wind = smooth(THROW - 4, THROW, t) * .5F;
            return top.add(0, bob + wind, 0);
        }
        float u = Mth.clamp((t - THROW) / (LAND - THROW), 0, 1);
        Vec3 from = top.add(0, .5, 0);
        Vec3 along = from.lerp(landing, u * u);
        return along.add(0, Mth.sin(Mth.PI * u) * 1.3 * (1 - u), 0);
    }

    private static float smooth(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    @Override public String id() { return "comet"; }
    @Override public ResourceLocation first() { return ModAbilities.TELEKINESIS_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PYROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The move carries the foe itself. */
    @Override public boolean pins() { return false; }

    /** The top of the lift, the wind-up included. */
    @Override public double rise() { return RISE + 1; }

    @Override public void start(Run run) {
        ServerPlayer tk = run.first, pyro = run.second;
        Vec3 landing = run.held ? landing(run) : run.anchor;
        run.state = landing;
        ArmPosePayload.show(tk, ArmPose.KINETIC_SKYFALL, THROW);
        float scale = run.height() + (run.held ? 0 : UNHELD);
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_COMET_LIFT, run.anchor, landing, scale, tk, foe);
        PowerCombos.show(run.level(), Piece.COMBO_COMET_FIRE, run.anchor, landing, scale, pyro, foe);
        // A held foe is drawn on the path itself, every frame, rather than where the last position packet left it.
        if (run.held) PowerCombos.show(run.level(), Piece.COMBO_COMET_BODY, run.anchor, landing, scale, run.target, foe);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.ILLUSIONER_CAST_SPELL, 1F, .7F);
    }

    /** Where a held foe comes down: beyond where it stood, away from the hand, on the ground there if there is room. */
    private static Vec3 landing(Run run) {
        Vec3 away = run.anchor.subtract(run.first.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? run.first.getLookAngle().multiply(1, 0, 1) : away;
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        ServerLevel level = run.level();
        LivingEntity foe = run.target;
        for (double d = THROW_DISTANCE; d > 0.4; d -= .5) {
            Vec3 spot = run.anchor.add(away.scale(d));
            // The ground under the spot, from a little above it to a few blocks below.
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos below = BlockPos.containing(spot.x, Math.floor(run.anchor.y) + dy - 1, spot.z);
                Vec3 feet = new Vec3(spot.x, below.getY() + 1, spot.z);
                if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) continue;
                if (level.noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(feet))) return feet;
                break;
            }
        }
        return run.anchor;
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 landing = (Vec3) run.state;
        if (run.held && age <= LAND) PowerCombos.carry(run, at(run.anchor, landing, age));
        if (age == IGNITE - 4) ArmPosePayload.show(run.second, ArmPose.FIRE_RISE, 14);
        if (age == IGNITE) {
            PowerCombos.sound(run.level(), run.foe(), SoundEvents.FIRECHARGE_USE, 1.2F, .8F);
            // Alight for the show: the engine keeps its fire ticks off a held foe until the blow (only the blow may kill).
            if (run.held) run.target.igniteForSeconds(4);
        }
        if (age > IGNITE && age < THROW && age % 4 == 0) PowerCombos.sound(run.level(), run.foe(), SoundEvents.FIRE_AMBIENT, 1.2F, .9F);
        if (age == THROW) {
            ArmPosePayload.show(run.first, ArmPose.KINETIC_SLAM, 14);
            PowerCombos.sound(run.level(), run.foe(), SoundEvents.BLAZE_SHOOT, 1.3F, .6F);
        }
        if (age == LIFTED) PowerCombos.shudder(run.target);
    }

    @Override public void land(Run run) {
        ServerPlayer tk = run.first, pyro = run.second;
        // The impact is the telekinetic's (a slam); the fire is the pyrokinetic's share. A creature made of fire
        // (PyroService.fireborn: a blaze) takes all of it as the impact, or the combo would do nothing to it.
        float fire = PyroService.fireborn(run.target) ? 0 : FIRE_SHARE;
        PowerCombos.strike(run, tk, damage -> {
            StyleHits.hurt(tk, run.target, damage * (1 - fire));
            if (fire > 0) PyroService.burn(pyro, run.target, damage * fire, 5);
        });
        PowerCombos.splash(run, tk, (other, damage) -> {
            StyleHits.hurt(tk, other, damage);
            if (other.isAlive()) other.igniteForSeconds(2);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GENERIC_EXPLODE.value(), 1.1F, .8F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.FIRECHARGE_USE, 1.4F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .4F, 12);
    }

    @Override public void end(Run run, boolean broken) {
        if (run.target.isAlive()) run.target.resetFallDistance();
    }
}
