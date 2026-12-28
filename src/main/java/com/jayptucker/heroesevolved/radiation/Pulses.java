package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Electromagnetic Pulse: out of all of them at once. Anything with a wire in it dies and everyone near is shoved. Kept in a moment, it
 * goes twice as far; in the air it comes down like a bell; running, it goes on ahead and opens the doors; sneaking, it's the other way
 * round, and takes what's making a friend ill; and after a dodge it's only for whatever's in the hand that swung.
 */
public final class Pulses {
    private static final int KEEP = 22;
    private Pulses() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> Casts.start(new Keep(p));
            case AIR -> Casts.start(new Bell(p));
            case SPRINT -> Casts.start(new Ahead(p));
            case SNEAK -> { LivingEntity t = patient(p); if (t == null) return refuse(p, "radiation.heroesevolved.nobody_sick"); Casts.start(new Draw(p, t)); }
            case DODGE -> { return disarm(p); }
        }
        return true;
    }

    private static final class Keep extends Hands {
        Keep(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_HOLD_IN, KEEP + 6); }
        @Override protected boolean tick() {
            if (age % 4 == 1) show(p, Piece.RAD_GATHER, p.position().add(0, 1.1, 0), p.position(), .8 + age * .06, p);
            if (age < 3 || held(Move.PULSE) && age < KEEP) return true;
            fire(p, age >= Press.HOLD);
            return false;
        }
    }
    /** Out it goes. */
    public static void fire(ServerPlayer p, boolean kept) {
        Vec3 at = p.position();
        double r = kept ? RadiationGeometry.KEPT : RadiationGeometry.PULSE;
        boolean dead = has(p, RadiationSkills.DEAD_ZONE);
        var grid = RadiationEmp.pulse(p, at, (int) r, RadiationGeometry.PULSE_TICKS + (dead ? RadiationGeometry.DEAD_ZONE : 0));
        if (grid.machines() > 0) say(p, grid.machines() == 1 ? "radiation.heroesevolved.machine" : "radiation.heroesevolved.machines", grid.machines());
        Vents.Vent v = new Vents.Vent(p, 20);
        Vents.land(v, Vents.round(p, at, Math.min(r, 16)), .5, 1, t -> Vents.outward(at, 1.2 - .7 * Math.min(1, t.distanceTo(p) / r), .32).by(t));
        // Kept in, it shows who's behind the walls.
        for (LivingEntity t : foes(p, at, r)) {
            if (kept) t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
            com.jayptucker.heroesevolved.weapons.Jamming.jam(t, 60 + (dead ? RadiationGeometry.DEAD_ZONE : 0), p);
        }
        v.close();
        pose(p, ArmPose.RAD_OPEN, 14);
        show(p, Piece.RAD_DOME, at.add(0, 1, 0), at.add(0, 2, 0), r, null, dead ? 2 : 0);
        sound(p, at, SoundEvents.BEACON_DEACTIVATE, 1.4F, .6F);
        sound(p, at, SoundEvents.LIGHTNING_BOLT_IMPACT, .8F, .6F);
        CameraShakePayload.sendAround(p.serverLevel(), at, 16, .6F, 8);
        RadiationHidden.microwave(p, at);
        if (has(p, RadiationSkills.SECOND_WAVE)) after(p, 40, () -> {
            Vec3 mid = p.position();
            show(p, Piece.RAD_DOME, mid.add(0, 1, 0), mid.add(0, 2, 0), r, null, 1);
            sound(p, mid, SoundEvents.BEACON_ACTIVATE, 1.2F, .7F);
            // It comes back in, and brings them with it.
            Vents.land(new Vents.Vent(p, 0), foes(p, mid, r).stream().filter(t -> Vents.reaches(p, mid.add(0, 1, 0), t)).toList(), .25, 1, t -> {
                Vec3 in = mid.subtract(t.position());
                return in.horizontalDistance() < 2 ? Vec3.ZERO : flat(in, 0).scale(Math.min(1.5, .3 + in.horizontalDistance() * .11)).add(0, .28, 0);
            });
        });
    }

    /** Down round them like a bell. Nobody under it can jump, or run. */
    private static final class Bell extends Out {
        final Vec3 at; final double high;
        Bell(ServerPlayer p) {
            super(p);
            Vec3 g = ground(p, p.position(), 24);
            at = g == null ? p.position().add(0, -8, 0) : g;
            high = Math.max(3.2, Math.min(9, p.getY() - at.y + .4));
            pose(p, ArmPose.RAD_BELL, 16);
            show(p, Piece.RAD_BELL, at.add(0, high, 0), at, RadiationGeometry.BELL, null);
            sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1, .6F);
        }
        @Override protected boolean tick() {
            if (age < RadiationGeometry.BELL_FALLS) return true;
            if (age == RadiationGeometry.BELL_FALLS) {
                Vents.Vent v = new Vents.Vent(p, 20);
                Vents.land(v, foes(p, at.add(0, 1, 0), RadiationGeometry.BELL), .6, 2, null);
                v.close();
                RadiationEmp.pulse(p, at, (int) RadiationGeometry.BELL, RadiationGeometry.PULSE_TICKS);
                sound(p, at, SoundEvents.BELL_RESONATE, 1.4F, .6F);
            }
            for (LivingEntity t : foes(p, at.add(0, 1, 0), RadiationGeometry.BELL)) {
                if (Casts.boss(t)) continue;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6, 4, false, false));
                Vec3 m = t.getDeltaMovement();
                if (m.y > 0) StyleMotion.push(t, new Vec3(m.x * .3, 0, m.z * .3));
            }
            return age < RadiationGeometry.BELL_FALLS + RadiationGeometry.BELL_TICKS;
        }
    }

    /** It gets there before they do: traps dead, iron doors open. */
    private static final class Ahead extends Out {
        final Vents.Vent v = new Vents.Vent(p, 10);
        final Vec3 from = p.position(), way = forward(p);
        final Set<UUID> struck = new HashSet<>();
        Ahead(ServerPlayer p) {
            super(p);
            pose(p, ArmPose.RAD_THROW_OPEN, 12);
            show(p, Piece.RAD_FRONT, from, from.add(way.scale(RadiationGeometry.AHEAD)), 1.6, null, 1);
            sound(p, from, SoundEvents.BEACON_DEACTIVATE, 1.1F, 1.2F);
        }
        @Override protected boolean tick() {
            Vec3 a = from.add(way.scale(RadiationGeometry.AHEAD * (age - 1) / RadiationGeometry.AHEAD_TICKS)).add(0, .9, 0), b = from.add(way.scale(RadiationGeometry.AHEAD * age / RadiationGeometry.AHEAD_TICKS)).add(0, .9, 0);
            Vents.land(v, Vents.line(p, a, b, 1.5).stream().filter(t -> struck.add(t.getUUID())).toList(), .5, 1, Vents.along(way, .6, .2));
            if (age % 3 == 1) RadiationEmp.pulse(p, b, 3, RadiationGeometry.PULSE_TICKS);
            BlockPos mid = BlockPos.containing(b);
            for (BlockPos at : BlockPos.betweenClosed(mid.offset(-1, -1, -1), mid.offset(1, 1, 1))) open(at);
            return age < RadiationGeometry.AHEAD_TICKS;
        }
        private void open(BlockPos at) {
            BlockState s = level.getBlockState(at);
            boolean door = s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && !d.type().canOpenByHand(), trap = s.is(Blocks.IRON_TRAPDOOR);
            if (!door && !trap || s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN) || !WorldMutationPolicy.mayUse(p, level, at)) return;
            if (door) ((net.minecraft.world.level.block.DoorBlock) s.getBlock()).setOpen(p, level, s, at.immutable(), true);
            else { level.setBlock(at.immutable(), s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, true), 3); sound(p, Vec3.atCenterOf(at), SoundEvents.IRON_TRAPDOOR_OPEN, 1, 1); }
        }
        @Override protected void end() { v.close(); }
    }

    // ---- Give it here
    private static boolean ill(LivingEntity t) { return RadiationSickness.depth(t) > 0 || t.isOnFire() || t.getActiveEffects().stream().anyMatch(e -> !e.getEffect().value().isBeneficial()); }
    /** The friend they look at who's in a bad way, or the nearest one. */
    static LivingEntity patient(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return Casts.friends(p, p.position(), 10, false).stream().filter(t -> ill(t) && Vents.reaches(p, eye, t))
                .min(java.util.Comparator.comparingDouble(t -> t.distanceTo(p) * (1.6 - t.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)))).orElse(null);
    }
    /** Takes everything that's making somebody ill, and says how much of it there was. */
    static int cure(LivingEntity t) {
        int n = RadiationSickness.take(t) > 0 ? 1 : 0;
        for (var e : List.copyOf(t.getActiveEffects())) if (!e.getEffect().value().isBeneficial() && t.removeEffect(e.getEffect())) n++;
        if (t.isOnFire()) { t.clearFire(); n++; }
        return n;
    }
    private static final class Draw extends Hands {
        final LivingEntity t;
        Draw(ServerPlayer p, LivingEntity t) { super(p); this.t = t; pose(p, ArmPose.RAD_GIVE_HERE, 26); sound(p, t.position(), SoundEvents.BREWING_STAND_BREW, 1, .8F); }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.distanceToSqr(p) > 144) return false;
            if (age % 5 == 1) show(p, Piece.RAD_DRAW, t.getBoundingBox().getCenter(), palms(p), 1, p, 0);
            if (age < 16) return true;
            int n = cure(t);
            if (n > 0) RadiationService.addMass(p, Math.min(40, 10 * n));
            sound(p, t.position(), SoundEvents.PLAYER_LEVELUP, .4F, 1.7F);
            return false;
        }
    }

    /** Only at the hand. It can't hold on to what's in it. */
    private static boolean disarm(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return refuse(p, "radiation.heroesevolved.nobody");
        Vents.Vent v = new Vents.Vent(p, 10);
        pose(p, ArmPose.RAD_TAKE, 14);
        Vents.land(v, List.of(t), .5, 2, null);
        com.jayptucker.heroesevolved.weapons.Jamming.jam(t, 60, p);
        ItemStack held = t.getMainHandItem();
        if (t instanceof ServerPlayer other && !held.isEmpty()) other.getCooldowns().addCooldown(held.getItem(), 40);
        if (t instanceof net.minecraft.world.entity.Mob mob) mob.stopUsingItem();
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 4, false, false));
        Vec3 at = t.getBoundingBox().getCenter();
        show(p, Piece.RAD_DOME, at, at.add(0, 1, 0), 1.6, null, 0);
        sound(p, at, SoundEvents.FIRE_EXTINGUISH, 1, 1.3F);
        return true;
    }
}
