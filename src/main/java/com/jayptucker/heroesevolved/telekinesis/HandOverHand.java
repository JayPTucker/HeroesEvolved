package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Hand over Hand (Levitation, December 2026, in the slot Raise the Party left when it became Levitate's Rank III reward):
 * the far hand grips the block or the foe you aim at (up to {@link KineticGeometry#HAUL_RANGE} blocks) and hauls you to
 * it. On a wall or under a ceiling you cling for a second (Shift lets go); on a top face you land; at a foe you arrive
 * with a palm, {@link KineticGeometry#HAUL_DAMAGE} + tier, and it is knocked on (a boss stands). A free second press,
 * during the haul or just after it, lets go with a spring up and on: over the ledge you were hauled to, or onward.
 *
 * <p>You are moved the way the rest of the kit moves a player: a motion packet every tick, under 3.9 blocks a tick, so the
 * client's own collision keeps you out of walls. The haul keeps its {@code ServerPlayer} and ticks on the server tick; the
 * drawing ({@code KineticArt.haul}) is re-sent every ten ticks while you are held, and a let-go piece replaces it.
 */
public final class HandOverHand {
    private static final class Haul {
        final ServerPlayer owner; final ServerLevel level; final LivingEntity foe; final Vec3 grip, normal, dest; final boolean cling;
        final int tier, limit; int age, clung, vaultUntil = -1; boolean arrived;
        Haul(ServerPlayer owner, LivingEntity foe, Vec3 grip, Vec3 normal, Vec3 dest, boolean cling, int tier, int limit) {
            this.owner = owner; this.level = owner.serverLevel(); this.foe = foe; this.grip = grip; this.normal = normal;
            this.dest = dest; this.cling = cling; this.tier = tier; this.limit = limit;
        }
    }
    /** Where the hand takes hold: a foe (grip null) or a block face (grip, its normal, where your feet go). */
    public record Hold(LivingEntity foe, Vec3 grip, Vec3 normal, Vec3 dest, boolean cling) {}

    private static final Map<UUID, Haul> HAULS = new HashMap<>();

    private HandOverHand() {}

    /** What the hand would take hold of now: the foe in your sights, else the block face you aim at, or null. */
    public static Hold aim(ServerPlayer p) {
        LivingEntity foe = Targeting.livingEntityInSight(p, HAUL_RANGE * .5, t -> TelekinesisService.hostile(p, t));
        if (foe != null && foe.distanceTo(p) >= HAUL_MIN)
            return new Hold(foe, foe.getBoundingBox().getCenter(), flat(p.position().subtract(foe.position())), foeDest(p, foe), false);
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(HAUL_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        Direction face = hit.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal()), grip = hit.getLocation();
        // Feet on a top face; hanging under a ceiling; on a wall, your hands at the grip.
        Vec3 dest = face == Direction.UP ? grip.add(0, .02, 0)
                : face == Direction.DOWN ? grip.subtract(0, p.getBbHeight() + .1, 0)
                : grip.add(normal.scale(p.getBbWidth() * .5 + .05)).subtract(0, 1.2, 0);
        if (dest.distanceTo(p.position()) < HAUL_MIN) return null;
        return new Hold(null, grip, normal, dest, face != Direction.UP);
    }

    private static Vec3 foeDest(ServerPlayer p, LivingEntity foe) {
        Vec3 back = flat(p.position().subtract(foe.position()));
        return foe.position().add(back.scale(foe.getBbWidth() * .5 + .7));
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 level = new Vec3(v.x, 0, v.z);
        return level.lengthSqr() < 1e-5 ? new Vec3(0, 0, -1) : level.normalize();
    }

    public static boolean canUse(ServerPlayer p) {
        return !HAULS.containsKey(p.getUUID()) && !p.isFallFlying() && aim(p) != null;
    }

    static boolean start(ServerPlayer p, int tier) {
        Hold hold = aim(p);
        if (hold == null) return false;
        Haul haul = new Haul(p, hold.foe(), hold.grip(), hold.normal(), hold.dest(), hold.cling(), tier,
                haulTicks(hold.dest().distanceTo(p.position())));
        HAULS.put(p.getUUID(), haul);
        ArmPosePayload.show(p, ArmPose.KINETIC_HOLD, 14);
        showHeld(haul);
        TelekinesisService.sound(p, SoundEvents.BREEZE_CHARGE, .7F, .9F);
        TelekinesisService.soundAt(p.serverLevel(), hold.grip(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), .7F, .7F);
        return true;
    }

    static void tick() {
        for (var entry : List.copyOf(HAULS.entrySet())) {
            Haul haul = entry.getValue();
            if (HAULS.get(entry.getKey()) != haul) continue;
            ServerPlayer p = haul.owner;
            if (!TelekinesisSkillService.eligible(p) || p.serverLevel() != haul.level || haul.foe != null && !haul.arrived
                    && (!haul.foe.isAlive() || haul.foe.level() != haul.level)) {
                HAULS.remove(entry.getKey(), haul);
                if (!haul.arrived || haul.clung > 0) letGo(haul);
                continue;
            }
            haul.age++;
            p.resetFallDistance();
            if (haul.arrived) {
                if (haul.clung > 0) {
                    // Clinging: held still on the wall until Shift, or the second runs out; a spring stays open a moment.
                    if (p.isShiftKeyDown() || --haul.clung <= 0) {
                        haul.clung = 0;
                        haul.vaultUntil = haul.age + HAUL_VAULT_WINDOW;
                        letGo(haul);
                    } else {
                        stay(p);
                        if (haul.age % 10 == 0) showHeld(haul);
                    }
                }
                if (haul.clung <= 0 && haul.age > haul.vaultUntil) HAULS.remove(entry.getKey(), haul);
                continue;
            }
            Vec3 dest = haul.foe != null ? foeDest(p, haul.foe) : haul.dest;
            Vec3 way = dest.subtract(p.position());
            boolean there = haul.foe != null
                    ? p.distanceTo(haul.foe) - haul.foe.getBbWidth() * .5 <= HAUL_STRIKE_REACH
                    : way.length() <= HAUL_ARRIVE;
            if (there || haul.age > haul.limit) { arrive(haul, there); continue; }
            // Onto a top face the feet arc up over the lip instead of running into the block's side.
            double across = Math.hypot(way.x, way.z);
            if (haul.foe == null && !haul.cling && across > .6) way = way.add(0, Math.min(1.5, across * .4), 0);
            double speed = Math.min(haulSpeed(haul.age), way.length());
            // Gravity is made up for in the motion, as Grip does for what it holds.
            TelekinesisService.setVelocity(p, way.normalize().scale(speed).add(0, .08, 0));
            if (haul.age % 10 == 0) {
                showHeld(haul);
                ArmPosePayload.show(p, ArmPose.KINETIC_HOLD, 14);
            }
        }
    }

    private static void arrive(Haul haul, boolean there) {
        ServerPlayer p = haul.owner;
        haul.arrived = true;
        haul.vaultUntil = haul.age + HAUL_VAULT_WINDOW;
        p.resetFallDistance();
        if (haul.foe != null) {
            letGo(haul);
            TelekinesisService.setVelocity(p, flat(p.position().subtract(haul.foe.position())).scale(.25).add(0, .2, 0));
            if (there) strike(haul);
            return;
        }
        if (there && haul.cling) {
            haul.clung = HAUL_CLING;
            stay(p);
            showHeld(haul);
            TelekinesisService.soundAt(haul.level, haul.grip, SoundEvents.ANVIL_STEP, .7F, 1.2F);
            return;
        }
        letGo(haul);
        TelekinesisService.setVelocity(p, Vec3.ZERO);
    }

    /** You arrive at the foe with a palm: 2 + tier, and it is knocked on along your way (a boss stands). */
    private static void strike(Haul haul) {
        ServerPlayer p = haul.owner;
        LivingEntity foe = haul.foe;
        if (!TelekinesisService.hostile(p, foe)) return;
        float damage = HAUL_DAMAGE + haul.tier;
        foe.invulnerableTime = 0;
        foe.hurt(p.damageSources().playerAttack(p), damage);
        Vec3 on = flat(foe.position().subtract(p.position()));
        if (!Signatures.boss(foe)) {
            TelekinesisService.setVelocity(foe, on.scale(1.1).add(0, .35, 0));
            if (TelekinesisSkillService.has(p, "1_0")) TelekinesisService.thrown(p, foe, damage, 24);
        }
        Vec3 at = foe.getBoundingBox().getCenter().subtract(on.scale(foe.getBbWidth() * .5));
        TelekinesisService.show(haul.level, Piece.KINETIC_IMPACT, at, at.subtract(on), Math.max(1, foe.getBbWidth() * 1.4F), null, -1);
        ArmPosePayload.show(p, ArmPose.KINETIC_PIN, 10);
        TelekinesisService.soundAt(haul.level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .8F);
    }

    /** The free second press: let go with a spring up and on (over the ledge, or onward from the haul). */
    public static boolean vault(ServerPlayer p) {
        Haul haul = HAULS.get(p.getUUID());
        if (haul == null || haul.arrived && haul.age > haul.vaultUntil && haul.clung <= 0) return false;
        HAULS.remove(p.getUUID());
        if (!haul.arrived || haul.clung > 0) letGo(haul);
        Vec3 on = flat(p.getLookAngle());
        TelekinesisService.setVelocity(p, on.scale(.42).add(0, .62, 0));
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false));
        TelekinesisService.show(p.serverLevel(), Piece.KINETIC_STEP, p.position(), p.position().add(on), 1, p, p.getId());
        ArmPosePayload.show(p, ArmPose.KINETIC_RELEASE, 12);
        TelekinesisService.sound(p, SoundEvents.BREEZE_JUMP, .8F, 1.2F);
        return true;
    }

    /** The hand opens: the drawing's let-go replaces the held one, and the way down is gentle. */
    private static void letGo(Haul haul) {
        ServerPlayer p = haul.owner;
        Entity bound = haul.foe != null ? haul.foe : p;
        Vec3 grip = haul.foe != null ? haul.foe.getBoundingBox().getCenter() : haul.grip;
        TelekinesisService.show(haul.level, Piece.KINETIC_HAUL, grip, grip.add(haul.normal), 2, bound, p.getId());
        if (!p.isAlive()) return;
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        ArmPosePayload.clear(p);
    }

    /** Held still on the wall: no motion, sent every tick (the client would otherwise fall between sends). */
    private static void stay(ServerPlayer p) {
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.resetFallDistance();
    }

    private static void showHeld(Haul haul) {
        Entity bound = haul.foe != null ? haul.foe : haul.owner;
        Vec3 grip = haul.foe != null ? haul.foe.getBoundingBox().getCenter() : haul.grip;
        TelekinesisService.show(haul.level, Piece.KINETIC_HAUL, grip, grip.add(haul.normal), 1, bound, haul.owner.getId());
    }

    /** Whether this player is on the far hand (hauled or clinging), for the admin status and tests. */
    public static boolean hauling(ServerPlayer p) {
        Haul haul = HAULS.get(p.getUUID());
        return haul != null && (!haul.arrived || haul.clung > 0);
    }

    /** Whether this player clings to the wall the hand hauled them to. */
    public static boolean clinging(ServerPlayer p) {
        Haul haul = HAULS.get(p.getUUID());
        return haul != null && haul.arrived && haul.clung > 0;
    }

    public static void forget(ServerPlayer p) {
        Haul haul = HAULS.remove(p.getUUID());
        if (haul != null && (!haul.arrived || haul.clung > 0)) letGo(haul);
    }

    static void clear() { HAULS.clear(); }
}
