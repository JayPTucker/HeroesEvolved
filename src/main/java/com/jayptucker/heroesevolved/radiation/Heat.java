package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Radiant Heat: out of the hands. Tapped, both palms at once; held, it's left open for as long as there's any; in the air it goes
 * straight down and holds them up there; running, it goes on ahead. Sneaking, it's one finger and a lot of care ({@link Finger}: what
 * melts, boils, dries, lights and smelts). After a dodge, it's a handprint on the arm that swung, and all five.
 */
final class Heat {
    private Heat() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> Casts.start(new Open(p));
            case AIR -> Casts.start(new Down(p));
            case SPRINT -> Casts.start(new Front(p));
            case SNEAK -> Casts.start(new Finger(p));
            case DODGE -> { return print(p); }
        }
        return true;
    }

    private static final class Open extends Hands {
        final Map<UUID, Integer> baked = new HashMap<>();
        boolean open;
        Open(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_PALMS, 14); }
        @Override protected boolean tick() {
            if (age == 2) out(new Vents.Vent(p, 10), RadiationGeometry.HEAT_CONE, 1, 3, false);
            if (age < Press.HOLD) return true;
            if (!held(Move.HEAT)) return false;
            if (!open) { open = true; pose(p, ArmPose.RAD_PALMS, 220); }
            if (age % 10 == 0) {
                if (Core.in(p) < 1 || age > 200) return false;
                out(new Vents.Vent(p, 5), RadiationGeometry.OPEN_CONE, .35, 2, true);
            }
            return true;
        }
        private void out(Vents.Vent v, double cone, double share, int depth, boolean on) {
            Vec3 from = palms(p), way = p.getLookAngle();
            boolean both = has(p, RadiationSkills.BOTH_WAYS);
            List<LivingEntity> hit = new ArrayList<>(Vents.cone(p, p.getEyePosition(), way, RadiationGeometry.HEAT, cone));
            if (both) for (LivingEntity t : Vents.cone(p, p.getEyePosition(), way.scale(-1), RadiationGeometry.HEAT, cone)) if (!hit.contains(t)) hit.add(t);
            Vents.land(v, hit, share, depth, t -> flat(t.position().subtract(p.position()), p.getYRot()).scale(on ? .18 : .7).add(0, on ? .04 : .26, 0));
            // Kiln: a second in it, and whatever they're wearing has gone soft.
            if (on && has(p, RadiationSkills.KILN)) for (LivingEntity t : hit) if (baked.merge(t.getUUID(), 1, Integer::sum) >= 2) RadiationSkills.soften(p, t);
            if (!on) v.close();
            double wide = RadiationGeometry.HEAT * Math.tan(Math.acos(cone));
            show(p, Piece.RAD_CONE, from, from.add(way.scale(RadiationGeometry.HEAT)), wide, p, on ? 1 : 0);
            if (both) { Vec3 back = p.position().add(0, 1.2, 0).subtract(forward(p).scale(.2)); show(p, Piece.RAD_CONE, back, back.subtract(way.scale(RadiationGeometry.HEAT)), wide, null, on ? 3 : 2); }
            sound(p, from, on ? SoundEvents.BLAZE_BURN : SoundEvents.FIRECHARGE_USE, on ? 1.2F : 1, on ? .6F : .7F);
        }
        @Override protected void end() { if (open) pose(p, ArmPose.RAD_SAG, 16); }
    }

    /** Straight down, for as long as there's any left, and it holds them up there. */
    private static final class Down extends Hands {
        Down(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_DOWN, 210); }
        @Override protected boolean tick() {
            p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 4, 0, false, false, false));
            p.resetFallDistance();
            if (age % 10 == 2) {
                Vents.Vent v = new Vents.Vent(p, age == 2 ? 10 : 5);
                Vec3 from = p.position(), low = ground(p, from, RadiationGeometry.DOWN), to = low == null ? from.add(0, -RadiationGeometry.DOWN, 0) : low;
                List<LivingEntity> hit = Vents.line(p, from.add(0, .4, 0), to, RadiationGeometry.DOWN_WIDE);
                Vents.land(v, hit, age == 2 ? .8 : .35, 2, Vents.outward(to, .35, .1));
                if (age == 2) v.close();
                show(p, Piece.RAD_CONE, from.add(0, .75, 0), to, RadiationGeometry.DOWN_WIDE, p, 5);
                sound(p, from, SoundEvents.BLAZE_BURN, 1.2F, .6F);
            }
            return age < 8 || held(Move.HEAT) && age < 200 && !p.onGround() && (Core.in(p) >= 1);
        }
        @Override protected void end() { p.removeEffect(MobEffects.LEVITATION); StyleMotion.cushion(p, 80); ArmPosePayload.clearIf(p, ArmPose.RAD_DOWN); }
    }

    /** It comes off the front of them, and goes on ahead. */
    private static final class Front extends Out {
        final Vents.Vent v = new Vents.Vent(p, 10);
        final Vec3 from = p.position(), way = forward(p);
        final Set<UUID> struck = new HashSet<>();
        Front(ServerPlayer p) {
            super(p);
            pose(p, ArmPose.RAD_THROW_OPEN, 12);
            show(p, Piece.RAD_FRONT, from, from.add(way.scale(RadiationGeometry.FRONT)), RadiationGeometry.FRONT_WIDE, null);
            sound(p, from, SoundEvents.FIRECHARGE_USE, 1, .6F);
        }
        @Override protected boolean tick() {
            double was = RadiationGeometry.FRONT * (age - 1) / RadiationGeometry.FRONT_TICKS, is = RadiationGeometry.FRONT * age / RadiationGeometry.FRONT_TICKS;
            Vec3 a = from.add(way.scale(was)).add(0, .9, 0), b = from.add(way.scale(is)).add(0, .9, 0);
            List<LivingEntity> hit = Vents.line(p, a, b, RadiationGeometry.FRONT_WIDE).stream().filter(t -> struck.add(t.getUUID())).toList();
            Vents.land(v, hit, 1, 2, Vents.along(way, .75, .25));
            return age < RadiationGeometry.FRONT_TICKS;
        }
        @Override protected void end() { v.close(); }
    }

    /** They've got its arm. All five. */
    private static boolean print(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return refuse(p, "radiation.heroesevolved.nobody");
        Vents.Vent v = new Vents.Vent(p, 10);
        pose(p, ArmPose.RAD_TAKE, 14);
        Vents.land(v, List.of(t), 1, RadiationSickness.DEEPEST, Vents.along(t.position().subtract(p.position()), .3, .12));
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false));
        Vec3 at = t.getBoundingBox().getCenter();
        show(p, Piece.RAD_PRINT, at, palms(p), 1, t);
        sound(p, at, SoundEvents.FIRE_EXTINGUISH, .9F, .8F);
        return true;
    }

    // ---- One finger
    /** Holds a finger to one thing until it gives. */
    private static final class Finger extends Hands {
        BlockPos on; BlockState was; int spent;
        boolean did;
        Finger(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_FINGER, 410); }
        @Override protected boolean tick() {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            boolean pressed = held(Move.HEAT) && age < 400;
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
            Vec3 at = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(look.scale(5));
            // Food on the ground, or ore, or sand: a piece at a time.
            ItemEntity item = level.getEntitiesOfClass(ItemEntity.class, new AABB(eye, at).inflate(.6), e -> e.getBoundingBox().inflate(.45).clip(eye, at.add(look.scale(.5))).isPresent()).stream().findFirst().orElse(null);
            if (item != null) {
                if (++spent % 8 == 0 && !Melting.cook(level, item, 1)) return false;
                draw(item.position().add(0, .15, 0));
                did = true;
                return pressed || age < 12;
            }
            if (hit.getType() != HitResult.Type.BLOCK) return pressed || age < 8;
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!pos.equals(on) || state != was) { on = pos; was = state; spent = 0; }
            int needs = Melting.ticks(level, pos, state);
            if (needs > 0) {
                draw(at);
                if (++spent >= needs) {
                    if (!WorldMutationPolicy.canEdit(p, level, pos)) { WorldMutationPolicy.tell(p, level, pos); return false; }
                    Melting.melt(p, level, pos, state);
                    Core.pay(p, 2);
                    spent = 0; did = true;
                }
                // A tap still finishes what it's on.
                return pressed || spent > 0 && age < 40;
            }
            if (age == 1 && !pressed) say(p, "radiation.heroesevolved.wont_melt");
            return pressed || age < 6;
        }
        private void draw(Vec3 at) { if (age % 3 == 1) { show(p, Piece.RAD_RAY, RadiationGeometry.hand(p, 1), at, .1, p, 1); if (age % 9 == 1) { level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, .05, .05, .05, .01); sound(p, at, SoundEvents.FIRE_AMBIENT, .5F, 1.7F); } } }
        @Override protected void end() { ArmPosePayload.clearIf(p, ArmPose.RAD_FINGER); }
    }
}
