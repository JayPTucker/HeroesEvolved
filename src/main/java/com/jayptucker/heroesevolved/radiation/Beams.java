package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Meltdown Beam: all of it, in a line, and it doesn't stop at the first one. A tap is a lance; held, it goes on until they're cool;
 * pointed down it pushes them up; running, it's a sweep right across; sneaking, it's as thin as a wire and cuts; and after a dodge it's
 * through whoever swung and whoever's behind them.
 */
public final class Beams {
    private Beams() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> Casts.start(new Beam(p));
            case AIR -> Casts.start(new Rise(p));
            case SPRINT -> Casts.start(new Sweep(p));
            case SNEAK -> Casts.start(new Wire(p));
            case DODGE -> { return through(p); }
        }
        return true;
    }
    static final double REACH = com.jayptucker.heroesevolved.ability.ProjectileRanges.RADIATION_BEAM;

    /** How far a line goes before something solid; a block thick is nothing to it, over eighty, with Straight Through. */
    private static Vec3 end(ServerPlayer p, Vec3 from, Vec3 way, double reach) {
        Vec3 to = StyleHits.reach(p, from, way, reach);
        if (Core.in(p) > Core.OVER && has(p, RadiationSkills.STRAIGHT) && from.distanceTo(to) < reach - 1.5) {
            Vec3 past = to.add(way.scale(1.45));
            if (p.level().getBlockState(BlockPos.containing(past)).getCollisionShape(p.level(), BlockPos.containing(past)).isEmpty()) return StyleHits.reach(p, past, way, reach - from.distanceTo(past));
        }
        return to;
    }
    /** One line of it, through everybody. {@code seed}: 0 a lance, 1 held. */
    static List<LivingEntity> ray(Vents.Vent v, Vec3 way, double reach, double share, int depth, double wide, int seed) {
        ServerPlayer p = v.p;
        Vec3 eye = p.getEyePosition(), to = end(p, eye, way, reach);
        List<LivingEntity> hit = Vents.line(p, eye, to, wide);
        show(p, Piece.RAD_RAY, palms(p), to, seed == 0 ? .5 + .4 * v.hot() : .34 + .3 * v.hot(), p, seed);
        Vents.land(v, hit, share, depth, seed == 0 ? Vents.along(way, .4, .1) : null);
        return hit;
    }
    /** A lance: once, and through the lot of them. */
    public static List<LivingEntity> lance(ServerPlayer p, double share, int depth, double reach) {
        Vents.Vent v = new Vents.Vent(p, 10);
        Vec3 way = p.getLookAngle();
        List<LivingEntity> hit = ray(v, way, reach, share, depth, RadiationGeometry.BEAM_WIDE, 0);
        // Fork: out of the first of them as three.
        if (!hit.isEmpty() && has(p, RadiationSkills.FORK)) {
            LivingEntity first = hit.getFirst();
            Vec3 from = first.getBoundingBox().getCenter();
            for (int side = -1; side <= 1; side += 2) {
                Vec3 d = way.yRot(side * .42F), to = StyleHits.reach(p, from, d, 14);
                List<LivingEntity> more = Vents.line(p, from, to, RadiationGeometry.BEAM_WIDE).stream().filter(t -> !hit.contains(t)).toList();
                Vents.land(v, more, share * .7, depth, Vents.along(d, .3, .1));
                show(p, Piece.RAD_RAY, from, to, .4, null, 2);
            }
        }
        v.close();
        sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, .7F);
        sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1, .8F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), 6, .4F, 5);
        return hit;
    }

    private static final class Beam extends Hands {
        final Map<UUID, Integer> on = new HashMap<>();
        boolean held;
        Beam(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_BEAM, 14); }
        @Override protected boolean tick() {
            if (age == 3) lance(p, 1, 3, REACH);
            if (age < Press.HOLD + 1) return true;
            if (!held(Move.BEAM) || Core.in(p) < 1 || age > 400) return false;
            if (!held) { held = true; pose(p, ArmPose.RAD_BEAM, 420); }
            if (age % 4 == 0) {
                Vents.Vent v = new Vents.Vent(p, 2);
                List<LivingEntity> hit = ray(v, p.getLookAngle(), REACH, .22, age % 20 == 0 ? 2 : 0, RadiationGeometry.BEAM_WIDE, 1);
                // Burn-In: the longer it's on the same one, the hotter it gets.
                on.keySet().removeIf(id -> hit.stream().noneMatch(t -> t.getUUID().equals(id)));
                boolean in = has(p, RadiationSkills.BURN_IN);
                for (LivingEntity t : hit) { int n = on.merge(t.getUUID(), 1, Integer::sum); if (in) Vents.hurt(p, t, v.worth * .22 * Math.min(1, n / 15.0)); }
            }
            if (age % 20 == 0) sound(p, p.position(), SoundEvents.BEACON_AMBIENT, 1.5F, 1.4F);
            return true;
        }
        @Override protected void end() { if (held) { pose(p, ArmPose.RAD_SAG, 16); sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.6F); } }
    }

    /** Pointed down, and up they go. */
    private static final class Rise extends Hands {
        Rise(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_DOWN, 210); sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1, .8F); }
        @Override protected boolean tick() {
            p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 4, 7, false, false, false));
            p.resetFallDistance();
            if (age % 4 == 1) {
                Vents.Vent v = new Vents.Vent(p, 2.4);
                Vec3 from = p.position().add(0, .5, 0), to = StyleHits.reach(p, from, new Vec3(0, -1, 0), 40);
                Vents.land(v, Vents.line(p, from, to, 1), .3, age % 20 == 1 ? 2 : 0, Vents.outward(to, .3, .1));
                show(p, Piece.RAD_RAY, p.position().add(0, .7, 0), to, .5, p, 1);
            }
            return age < 10 || held(Move.BEAM) && Core.in(p) >= 1 && age < 200;
        }
        @Override protected void end() { p.removeEffect(MobEffects.LEVITATION); StyleMotion.cushion(p, 160); ArmPosePayload.clearIf(p, ArmPose.RAD_DOWN); }
    }

    /** Right across the lot of them, and they never stopped running. */
    private static final class Sweep extends Out {
        final Vents.Vent v = new Vents.Vent(p, 10);
        final Vec3 way = forward(p);
        final Set<UUID> struck = new HashSet<>();
        Sweep(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_SWEEP, RadiationGeometry.SWEEP_TICKS + 4); sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, 1); }
        @Override protected boolean tick() {
            Vec3 from = p.position().add(0, 1.1, 0), was = RadiationGeometry.sweep(way, age - 1), is = RadiationGeometry.sweep(way, age), end = StyleHits.reach(p, from, is, RadiationGeometry.SWEEP);
            show(p, Piece.RAD_RAY, from.add(is.scale(.6)), end, .42, null, 1);
            double a = Math.atan2(was.z, was.x), b = Math.atan2(is.z, is.x);
            List<LivingEntity> hit = foes(p, from, RadiationGeometry.SWEEP).stream().filter(t -> {
                Vec3 to = t.getBoundingBox().getCenter().subtract(from);
                double g = Math.atan2(to.z, to.x), slack = .08 + (t.getBbWidth() / 2 + .4) / Math.max(1, to.horizontalDistance());
                return Math.abs(to.y) < 2.4 && between(g, a, b, slack) && !struck.contains(t.getUUID()) && Vents.reaches(p, from, t);
            }).toList();
            hit.forEach(t -> struck.add(t.getUUID()));
            Vents.land(v, hit, .85, 2, Vents.outward(p.position(), .45, .15));
            return age < RadiationGeometry.SWEEP_TICKS;
        }
        private static boolean between(double g, double a, double b, double slack) {
            double mid = a + turn(b - a) / 2;
            return Math.abs(turn(g - mid)) <= Math.abs(turn(b - a)) / 2 + slack;
        }
        private static double turn(double r) { return Math.atan2(Math.sin(r), Math.cos(r)); }
        @Override protected void end() { v.close(); }
    }

    /** Thin as a wire: a door in an iron wall, or a light in a cave. It hardly costs anything, and it goes on as long as they like. */
    private static final class Wire extends Hands {
        BlockPos on; double cut;
        Wire(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_FINGER, 1210); }
        @Override protected boolean tick() {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(RadiationGeometry.WIRE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 at = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(look.scale(RadiationGeometry.WIRE));
            if (age % 3 == 1) show(p, Piece.RAD_RAY, RadiationGeometry.hand(p, 1), at, .09, p, 1);
            if (age % 20 == 0) Core.pay(p, 1);
            if (age % 10 == 1) { com.jayptucker.heroesevolved.sunborn.SunbornNodes.lightBlock(level, at.subtract(look.scale(.6)), 14, 13); sound(p, at, SoundEvents.FIRE_AMBIENT, .5F, 1.8F); }
            if (age % 10 == 5) for (LivingEntity t : Vents.line(p, eye, at, .15)) { Vents.hurt(p, t, 1.5); RadiationSickness.give(t, p, 1); if (Core.counts(p, t)) Core.fought(p); }
            cut(hit);
            return age < 8 || held(Move.BEAM) && age < 1200;
        }
        private void cut(BlockHitResult hit) {
            BlockPos pos = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().immutable() : null;
            if (pos == null || !pos.equals(on)) { crack(-1); on = pos; cut = 0; }
            if (pos == null || !held(Move.BEAM)) return;
            BlockState s = level.getBlockState(pos);
            float hard = s.getDestroySpeed(level, pos);
            // Iron's nothing to it. Obsidian is.
            if (hard < 0 || hard > 10 || s.hasBlockEntity()) return;
            cut += 1 / (4 + 2.2 * hard);
            if (cut < 1) { if (age % 3 == 0) crack((int) (cut * 10)); return; }
            crack(-1);
            on = null;
            if (WorldMutationPolicy.canEdit(p, level, pos)) { level.destroyBlock(pos, true, p); sound(p, Vec3.atCenterOf(pos), SoundEvents.FIRE_EXTINGUISH, .5F, 1.2F); }
            else WorldMutationPolicy.tell(p, level, pos);
        }
        private void crack(int stage) { if (on != null) level.destroyBlockProgress(-7000 - p.getId(), on, stage); }
        @Override protected void end() { crack(-1); ArmPosePayload.clearIf(p, ArmPose.RAD_FINGER); }
    }

    /** Through them, and through whoever's behind. */
    private static boolean through(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return refuse(p, "radiation.heroesevolved.nobody");
        Vents.Vent v = new Vents.Vent(p, 10);
        pose(p, ArmPose.RAD_JAB, 14);
        ray(v, t.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize(), 24, 1.25, 4, .7, 0);
        sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, .9F);
        return true;
    }
}
