package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * Special Delivery (December 2026): the speedster seizes the foe they look at, up to {@link #REACH} blocks away, and
 * runs it up to {@link #CARRY} blocks the way they face, along a path both bodies fit (quarter-block steps, as Slipstream
 * Rescue carries a friend). Where the run ends the foe is dropped, hit for {@link #drop} and dazed for {@link #DAZE}
 * ticks; if a wall ended it, the foe is slammed into the wall for {@link #wall} more. A boss is never carried
 * ({@code Signatures.boss}), nor a foe riding or ridden or held in stopped time: those only take the blow.
 *
 * <p>Both bodies are moved by teleport, so the carry needs no motion payload; the drawing is {@code Piece.SPEED_DELIVERY}.
 * The blow is the speedster's own ({@code SpeedService.hit}), so it obeys PvP and is not a punch for punch bonuses.
 */
public final class SpecialDelivery {
    /** How far the foe may be, how far it is run, and how long it is dazed (ticks). */
    public static final double REACH = 12, CARRY = 16;
    public static final int DAZE = 30;

    private SpecialDelivery() {}

    public static float drop(int tier) { return 4 + .5F * tier; }

    public static float wall(int tier) { return 2 + .5F * tier; }

    /** The foe the hands would close on now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, REACH, ClipContext.Fluid.NONE, t -> ExpansionSkills.hostile(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return aim(p) != null; }

    /** Whether this foe can be lifted and run: not a boss, not riding or ridden, not held in stopped time. */
    public static boolean carriable(LivingEntity t) {
        return !Signatures.boss(t) && !t.isPassenger() && !t.isVehicle() && SpaceTimeService.holder(t) == null;
    }

    static boolean cast(ServerPlayer p, int tier) {
        LivingEntity t = aim(p);
        if (t == null) return false;
        ServerLevel level = p.serverLevel();
        Vec3 heading = heading(p, t);
        // Behind the foe on your side of it, close enough to take hold.
        double gap = t.getBbWidth() * .5 + p.getBbWidth() * .5 + .35;
        Vec3 grab = new Vec3(t.getX(), p.getY(), t.getZ()).subtract(heading.scale(gap));
        Vec3 start = p.position();
        if (start.distanceToSqr(grab) > .25) {
            Vec3 reached = SpeedService.swept(p, grab.subtract(start));
            if (reached.distanceToSqr(grab) > 4) return false;
            grab = reached;
        } else grab = start;

        ArmPosePayload.show(p, ArmPose.SPEED_RESCUE, 14);
        level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, .8F);
        if (!carriable(t)) {
            // It keeps its feet: the run ends in one blow where it stands.
            if (grab.distanceToSqr(start) > .25) SpeedService.move(p, grab);
            t.invulnerableTime = 0;
            SpeedService.hit(p, t, drop(tier));
            SetPiecePayload.sendSeeded(level, Piece.SPEED_ROUND_HIT, t.getBoundingBox().getCenter(), grab.add(0, 1.1, 0),
                    t.getBbHeight(), null, 0, t.getId());
            SpeedSkills.onto(p, t, 4);
            return true;
        }

        // Sweep both bodies with the same offset before moving either; the foe meeting a wall is the slam.
        Vec3 foeFrom = t.position(), runnerTo = grab, foeTo = foeFrom;
        boolean walled = false;
        for (double d = .25; d <= CARRY + 1e-6; d += .25) {
            Vec3 offset = heading.scale(d);
            boolean foeClear = SpeedService.safe(t, foeFrom.add(offset)), runnerClear = SpeedService.safe(p, grab.add(offset));
            if (!foeClear || !runnerClear) {
                walled = !foeClear && !level.noCollision(t, t.getBoundingBox().move(foeFrom.add(offset).subtract(foeFrom)));
                break;
            }
            runnerTo = grab.add(offset);
            foeTo = foeFrom.add(offset);
        }

        if (runnerTo.distanceToSqr(start) > .25) SpeedService.move(p, runnerTo);
        place(t, foeTo);
        SetPiecePayload.sendSeeded(level, Piece.SPEED_DELIVERY, foeFrom, foeTo, t.getBbHeight(), null, 0, walled ? 1 : 0);

        t.invulnerableTime = 0;
        SpeedService.hit(p, t, drop(tier) + (walled ? wall(tier) : 0));
        if (t.isAlive()) {
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZE, 3, false, false, true), p);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DAZE, 1, false, false, true), p);
            if (t instanceof Mob mob) mob.getNavigation().stop();
            // Let go at a run, it skids on a step; against a wall it simply drops.
            if (!walled) Signatures.fling(t, heading.scale(.35).add(0, .15, 0));
        }
        // Put down, and everything else they had comes down on top of it.
        SpeedSkills.onto(p, t, 4);
        if (walled) level.playSound(null, t.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, .9F, .7F);
        level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, .9F);
        return true;
    }

    /** The way you face, level; straight at the foe if you look straight up or down. */
    private static Vec3 heading(ServerPlayer p, LivingEntity t) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() > 1e-4) return look.normalize();
        Vec3 toward = t.position().subtract(p.position()).multiply(1, 0, 1);
        return toward.lengthSqr() > 1e-4 ? toward.normalize() : Vec3.directionFromRotation(0, p.getYRot());
    }

    /** Sets a body down at once, on every client (Shortcut's pull does the same). */
    static void place(LivingEntity t, Vec3 to) {
        if (t instanceof ServerPlayer sp) {
            sp.teleportTo(sp.serverLevel(), to.x, to.y, to.z, sp.getYRot(), sp.getXRot());
            sp.setDeltaMovement(Vec3.ZERO);
            sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
        } else {
            t.teleportTo(to.x, to.y, to.z);
            if (t.position().distanceToSqr(to) > 1e-6) t.moveTo(to.x, to.y, to.z, t.getYRot(), t.getXRot());
            t.setDeltaMovement(Vec3.ZERO);
            ((ServerLevel) t.level()).getChunkSource().broadcast(t, new ClientboundTeleportEntityPacket(t));
        }
        t.resetFallDistance();
        t.hurtMarked = true;
        SnapBodyPayload.send(t);
    }
}
