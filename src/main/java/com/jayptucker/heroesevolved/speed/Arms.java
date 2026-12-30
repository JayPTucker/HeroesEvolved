package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Wind Arms, six ways: a clap, both arms spinning ({@link SpeedWindArms}), a wedge, a draught, and somebody's own swing given back. */
final class Arms {
    private Arms() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> SpeedWindArms.start(p, true);
            case SPRINT -> { Casts.stop(p, Wedge.class); SpeedMoves.go(new Wedge(p)); yield true; }
            case SNEAK -> tidy(p);
            case DODGE -> back(p);
            default -> { SpeedMoves.go(new Clap(p)); yield true; }
        };
    }
    /** One wall of air, 8 blocks. If the key's still down, the arms go on. */
    private static final class Clap extends SpeedMoves.Hands {
        Clap(ServerPlayer p) { super(p); }
        @Override protected void open() {
            Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
            for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(WakeGeometry.CLAP + 1), e -> e.isAlive() && !e.isSpectator())) {
                Vec3 rel = e.getBoundingBox().getCenter().subtract(eye);
                double along = rel.dot(look);
                if (along < -.4 || along > WakeGeometry.CLAP || rel.subtract(look.scale(along)).length() > WakeGeometry.CLAP_WIDE + e.getBbWidth() / 2) continue;
                double k = 1 - .45 * Math.max(0, along) / WakeGeometry.CLAP;
                if (e instanceof Projectile shot) { if (Shots.hostile(p, shot)) Shots.turn(shot, look, p); }
                else if (e instanceof LivingEntity t) {
                    if (!Casts.foe(p, t) || !StyleHits.exposed(p, eye, SpeedMoves.middle(t))) continue;
                    StyleHits.hurt(p, t, 2 + SpeedMoves.tier(p) * .5F);
                    StyleHits.shove(t, look.scale(1.5 * k).add(0, .22, 0));
                } else if (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof PrimedTnt) StyleMotion.push(e, look.scale(1.1 * k).add(0, .15, 0));
            }
            SpeedMoves.pose(p, ArmPose.SPEED_CLAP, 14);
            SpeedMoves.show(p, Piece.WAKE_CLAP, p.position(), p.position().add(look), 1, null);
            SpeedMoves.sound(p, eye, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, 1.1F);
            SpeedMoves.sound(p, eye, SoundEvents.FIREWORK_ROCKET_BLAST, .6F, 1.7F);
        }
        @Override protected boolean tick() {
            if (!held(Move.ARMS)) return false;
            if (age < Press.HOLD) return true;
            SpeedWindArms.start(p, false);
            return false;
        }
    }
    /** For four seconds the air in front of them goes first. */
    static final class Wedge extends SpeedMoves.Out {
        final Set<UUID> moved = new HashSet<>();
        Wedge(ServerPlayer p) { super(p); }
        @Override protected void open() {
            SpeedMoves.pose(p, ArmPose.SPEED_WEDGE, 14);
            SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_CHARGE, .9F, 1.2F);
        }
        @Override protected boolean tick() {
            Vec3 way = SpeedMoves.forward(p), nose = p.position().add(way.scale(1.9)).add(0, 1, 0);
            if (age % 4 == 1) SpeedMoves.show(p, Piece.WAKE_WEDGE, p.position(), p.position().add(way), age, p);
            if (age % 14 == 0) SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_IDLE_AIR, .6F, 1.5F);
            if (age % 20 == 0) moved.clear();
            for (LivingEntity t : SpeedMoves.foes(p, nose, 1.9)) {
                if (Wake.heavy(t) || Wake.carries(p, t) || !moved.add(t.getUUID())) continue;
                Vec3 side = StyleHits.right(way).scale(t.position().subtract(p.position()).dot(StyleHits.right(way)) >= 0 ? 1 : -1);
                StyleHits.hurt(p, t, 1 + SpeedMoves.tier(p) * .5F);
                StyleHits.shove(t, side.scale(.95).add(way.scale(.45)).add(0, .3, 0));
            }
            for (Projectile shot : Shots.near(p, nose, 2.4)) if (shot.getDeltaMovement().dot(way) < 0) Shots.turn(shot, StyleHits.right(way).scale(shot.getId() % 2 == 0 ? .8 : -.8).add(0, .5, 0).normalize(), p);
            doors(way);
            p.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            return age < WakeGeometry.WEDGE;
        }
        /** What opens, opens. */
        private void doors(Vec3 way) {
            AABB box = p.getBoundingBox().expandTowards(way.scale(3)).inflate(.2);
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, p.getY() + .1, box.minZ), BlockPos.containing(box.maxX, p.getY() + 1, box.maxZ))) {
                BlockState s = p.level().getBlockState(at);
                if (s.getBlock() instanceof DoorBlock door && door.type().canOpenByHand() && !s.getValue(DoorBlock.OPEN) && p.serverLevel().mayInteract(p, at)) door.setOpen(p, p.level(), s, at.immutable(), true);
                else if (s.getBlock() instanceof FenceGateBlock && !s.getValue(FenceGateBlock.OPEN) && p.serverLevel().mayInteract(p, at)) {
                    p.level().setBlock(at.immutable(), s.setValue(FenceGateBlock.OPEN, true), 10);
                    SpeedMoves.sound(p, at.getCenter(), SoundEvents.FENCE_GATE_OPEN, .8F, 1.2F);
                }
            }
        }
    }
    /** Fires go out, and whatever's on the floor comes to their feet. */
    private static boolean tidy(ServerPlayer p) {
        Vec3 at = p.position();
        Elements.blowOut(p, p.serverLevel(), new AABB(at, at).inflate(WakeGeometry.TIDY * .6, 3, WakeGeometry.TIDY * .6), 48);
        for (LivingEntity f : Casts.friends(p, at, WakeGeometry.TIDY * .6, true)) f.clearFire();
        int n = 0;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(WakeGeometry.TIDY, 4, WakeGeometry.TIDY), e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) {
            Vec3 d = at.add(0, .2, 0).subtract(e.position());
            StyleMotion.push(e, d.scale(.13).add(0, .16 + Math.min(.2, d.length() * .015), 0));
            if (e instanceof ItemEntity i) i.setNoPickUpDelay();
            if (++n >= 64) break;
        }
        SpeedMoves.pose(p, ArmPose.SPEED_SWEEP_IN, 18);
        SpeedMoves.show(p, Piece.WAKE_TIDY, at, at.add(SpeedMoves.forward(p)), WakeGeometry.TIDY, null);
        SpeedMoves.sound(p, at, SoundEvents.BREEZE_IDLE_GROUND, .9F, 1.3F);
        return true;
    }
    /** Their own swing, blown back into them. */
    private static boolean back(ServerPlayer p) {
        LivingEntity t = SpeedMoves.attacker(p, WakeGeometry.BLOWN_BACK);
        if (t == null) return false;
        SpeedMoves.face(p, t);
        var attack = t.getAttribute(Attributes.ATTACK_DAMAGE);
        float own = (float) Math.clamp(attack == null ? 4 : attack.getValue(), 4, 10);
        Vec3 way = t.position().subtract(p.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-3 ? SpeedMoves.forward(p) : way.normalize();
        SpeedMoves.pose(p, ArmPose.SPEED_BLOWBACK, 12);
        SpeedMoves.show(p, Piece.WAKE_CLAP, p.position(), p.position().add(way), .8, null);
        if (Wake.heavy(t)) StyleHits.hurt(p, t, own); else { StyleHits.hurt(p, t, own * .5F); Stops.fling(p, t, own, way.scale(1.7).add(0, .3, 0)); }
        SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_DEFLECT, 1, .9F);
        return true;
    }
}
