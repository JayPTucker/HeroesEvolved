package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** Force Push: from the back foot, through the hip, and they don't know what hit them. */
final class Pushes {
    private Pushes() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> stamp(p);
            case SPRINT -> shove(p);
            case SNEAK -> quiet(p);
            case DODGE -> handBack(p);
            default -> { Casts.start(new Aim(p)); yield true; }
        };
    }
    private static final class Aim extends Hands {
        Aim(ServerPlayer p) { super(p); pose(p, ArmPose.FORCE_DRAW, 12); }
        @Override protected boolean tick() {
            if (!held(Move.PUSH)) { plate(p); return false; }
            if (age < Press.HOLD) return true;
            if (!lift(p)) plate(p);
            return false;
        }
    }

    // ---- A plate
    static void plate(ServerPlayer p) {
        if (Outside.go(p)) return;
        pose(p, ArmPose.FORCE_THROW, 14);
        sound(p, p.getEyePosition(), SoundEvents.WIND_CHARGE_THROW, .8F, .8F);
        if (has(p, InvisibilitySkills.SKIPPING_LENS) && SkippingLens.cast(p)) return;
        Casts.start(new Plate(p));
        InvisibilityService.gives(p);
    }
    /** It only shows when it hits. */
    private static final class Plate extends Out {
        final boolean hard = has(p, InvisibilitySkills.HARD_PUSH);
        final double range = hard ? ForceGeometry.FAR_PLATE : ForceGeometry.PLATE;
        final Vec3 way = p.getLookAngle(), from = p.getEyePosition();
        final Set<UUID> struck = new HashSet<>();
        double gone;
        boolean clear = !Panes.shining(p);
        Plate(ServerPlayer p) { super(p); drawn(ForceMoves.hand(p), from.add(way.scale(range))); }
        final int seed = p.getRandom().nextInt();
        /** Only their own side sees it. Told again when it stops, it stops there too. */
        private void drawn(Vec3 a, Vec3 b) { ForceFieldService.unseen(p, Piece.FORCE_PLATE, p, a, b, 1, seed, true); }
        @Override protected void end() { Vec3 at = from.add(way.scale(gone)); drawn(at, at); }
        @Override protected boolean tick() {
            double to = Math.min(range, gone + ForceGeometry.PLATE_SPEED);
            Vec3 a = from.add(way.scale(gone)), b = from.add(way.scale(to));
            var wall = level.clip(new net.minecraft.world.level.ClipContext(a, b, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            boolean stop = wall.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
            if (stop) b = wall.getLocation();
            Vec3 end = b;
            List<LivingEntity> met = level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1), t -> t != p && t.isAlive() && ForceFieldService.foe(p, t) && !struck.contains(t.getUUID())
                    && t.getBoundingBox().inflate(.55).clip(a.subtract(way.scale(.6)), end).isPresent());
            met = met.stream().sorted(Comparator.comparingDouble(t -> t.distanceToSqr(a))).toList();
            for (LivingEntity t : met) {
                struck.add(t.getUUID());
                if (ForceFieldService.roll(p, t, way)) { smack(p, middle(t), way, 1); return false; }
                double k = Panes.nowhere(p, clear);
                clear = false;
                ForceFieldService.hurt(p, t, (float) (ForceGeometry.plate(tier(p)) * k));
                if (!Casts.boss(t)) ForceFieldService.throwAway(t, way.multiply(1, 0, 1).normalize().scale(hard ? 1.5 : 1.15).add(0, .32, 0));
                smack(p, middle(t).subtract(way.scale(.4)), way, 1);
                if (!hard) return false;
            }
            gone = to;
            if (stop) { smack(p, end, way, .8); return false; }
            return gone < range;
        }
    }
    static void smack(ServerPlayer p, Vec3 at, Vec3 way, double size) {
        show(p, Piece.FORCE_SMACK, at, at.add(way), size, null);
        sound(p, at, SoundEvents.GLASS_HIT, 1.3F, .8F);
        sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .8F);
    }

    // ---- One under them, and up
    static boolean lift(ServerPlayer p) {
        Vec3 at = spot(p, ForceGeometry.LIFT_RANGE);
        if (at == null) return false;
        List<LivingEntity> on = foes(p, at.add(0, .9, 0), ForceGeometry.LIFT_WIDE * .75);
        if (on.isEmpty()) return false;
        pose(p, ArmPose.FORCE_LIFT, 24);
        Pane pane = Panes.put(new Pane(p, Pane.Kind.LIFT, at, new Vec3(0, 1, 0), ForceGeometry.LIFT_WIDE, ForceGeometry.LIFT_WIDE, most(p), ForceGeometry.LIFT_UP + ForceGeometry.LIFT_TICKS));
        sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F);
        double k = Panes.nowhere(p, pane.clear());
        InvisibilityService.gives(p);
        Casts.start(new Out(p) {
            final Map<LivingEntity, Vec3> where = new HashMap<>();
            { for (LivingEntity t : on) { if (Casts.boss(t)) ForceFieldService.hurt(p, t, (float) (ForceGeometry.plate(tier(p)) * k)); else where.put(t, t.position().subtract(at).multiply(.6, 0, .6)); } }
            @Override protected boolean tick() {
                if (pane.gone || age >= ForceGeometry.LIFT_UP + ForceGeometry.LIFT_TICKS) return false;
                double up = ForceGeometry.lifted(age);
                for (var e : where.entrySet()) {
                    LivingEntity t = e.getKey();
                    if (!t.isAlive() || t.level() != level) continue;
                    Vec3 to = at.add(e.getValue()).add(0, up + .02, 0);
                    if (!level.noCollision(t, t.getBoundingBox().move(to.subtract(t.position())))) to = t.position();
                    t.teleportTo(to.x, to.y, to.z);
                    t.setDeltaMovement(Vec3.ZERO);
                    t.resetFallDistance();
                }
                return true;
            }
            /** And it isn't there any more. */
            @Override protected void end() {
                if (!pane.gone) Panes.end(pane, 0);
                for (LivingEntity t : where.keySet()) if (t.isAlive()) { ForceFieldService.hurt(p, t, (float) ((3 + tier(p)) * k)); t.setDeltaMovement(0, -.5, 0); t.hurtMarked = true; t.fallDistance = 4; }
            }
        });
        return true;
    }

    // ---- Down, and they bounce
    private static boolean stamp(ServerPlayer p) {
        Vec3 g = ground(p, p.position(), 5);
        pose(p, ArmPose.FORCE_STAMP, 12);
        Vec3 v = p.getDeltaMovement();
        StyleMotion.push(p, new Vec3(v.x * 1.1, .95, v.z * 1.1));
        StyleMotion.cushion(p, 100);
        p.resetFallDistance();
        Vec3 at = g == null ? p.position() : g;
        show(p, Piece.FORCE_SMACK, at.add(0, .05, 0), at.add(0, 1, 0), 1.7, null);
        sound(p, at, SoundEvents.SLIME_BLOCK_FALL, 1, 1.4F);
        for (LivingEntity t : foes(p, at.add(0, .8, 0), 3)) { ForceFieldService.hurt(p, t, 4 + tier(p)); if (!Casts.boss(t)) Panes.flat(t, 24); }
        InvisibilityService.gives(p);
        return true;
    }

    // ---- The whole wall goes
    private static boolean shove(ServerPlayer p) {
        pose(p, ArmPose.FORCE_SHOVE, 16);
        Vec3 way = forward(p), from = p.position();
        ForceFieldService.show(p, Piece.FORCE_WAVE, from.add(0, 1.2, 0), from.add(0, 1.2, 0).add(way.scale(ForceGeometry.SHOVE)), ForceGeometry.SHOVE_WIDE, null, true);
        sound(p, from, SoundEvents.WIND_CHARGE_BURST.value(), 1, .7F);
        double k = Panes.nowhere(p, !Panes.shining(p));
        InvisibilityService.gives(p);
        Casts.start(new Out(p) {
            final Set<UUID> struck = new HashSet<>();
            @Override protected boolean tick() {
                double d = age * ForceGeometry.SHOVE_SPEED;
                Vec3 at = from.add(0, 1, 0).add(way.scale(d));
                for (LivingEntity t : foes(p, at, ForceGeometry.SHOVE_WIDE)) {
                    Vec3 off = middle(t).subtract(at);
                    if (Math.abs(off.dot(way)) > 1.1 || !StyleHits.exposed(p, from.add(0, 1.3, 0), middle(t))) continue;
                    if (struck.add(t.getUUID())) { ForceFieldService.hurt(p, t, (float) ((5 + tier(p)) * k)); show(p, Piece.FORCE_SMACK, middle(t).subtract(way.scale(.4)), middle(t).add(way), .8, null); }
                    if (!Casts.boss(t)) ForceFieldService.throwAway(t, way.scale(.95).add(0, .16, 0));
                }
                return d < ForceGeometry.SHOVE;
            }
        });
        return true;
    }

    // ---- Quietly
    /** A door, a lamp, a button, or somebody who's standing too near the edge. */
    private static boolean quiet(ServerPlayer p) {
        pose(p, ArmPose.FORCE_QUIET, 16);
        LivingEntity t = StyleHits.aimed(p, ForceGeometry.QUIET_REACH, .5);
        if (t != null) {
            if (!Casts.boss(t)) ForceFieldService.throwAway(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.62).add(0, .1, 0));
            return true;
        }
        var hit = p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(ForceGeometry.QUIET_REACH)), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        BlockPos at = hit.getBlockPos();
        var s = p.level().getBlockState(at);
        if (!HiddenThings.mayTouch(p, at)) return true;
        var block = s.getBlock();
        if (block instanceof net.minecraft.world.level.block.DoorBlock || block instanceof net.minecraft.world.level.block.TrapDoorBlock || block instanceof net.minecraft.world.level.block.FenceGateBlock
                || block instanceof net.minecraft.world.level.block.LeverBlock || block instanceof net.minecraft.world.level.block.ButtonBlock || block instanceof net.minecraft.world.level.block.BellBlock) s.useWithoutItem(p.level(), p, hit);
        else if (s.is(net.minecraft.tags.BlockTags.CANDLES) && s.hasProperty(net.minecraft.world.level.block.AbstractCandleBlock.LIT) && s.getValue(net.minecraft.world.level.block.AbstractCandleBlock.LIT)) net.minecraft.world.level.block.AbstractCandleBlock.extinguish(p, s, p.level(), at);
        return true;
    }

    // ---- There, have it back
    private static boolean handBack(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return refuse(p, "invisibility.heroesevolved.nobody");
        double back = Panes.handBack(p);
        pose(p, ArmPose.FORCE_HANDBACK, 14);
        Vec3 way = middle(t).subtract(p.getEyePosition()).normalize();
        InvisibilityService.gives(p);
        after(p, 3, () -> {
            if (!t.isAlive()) return;
            ForceFieldService.hurt(p, t, (float) (4 + tier(p) + back));
            if (!Casts.boss(t)) ForceFieldService.throwAway(t, way.multiply(1, 0, 1).normalize().scale(.9 + back * .05).add(0, .35, 0));
            smack(p, middle(t).subtract(way.scale(.4)), way, .9 + back * .05);
            CameraShakePayload.sendAround(p.serverLevel(), t.position(), 12, (float) (.2 + back * .03), 6);
        });
        return true;
    }
}
