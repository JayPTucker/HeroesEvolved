package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SpeedCyclonePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.TornadoWind;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Maelstrom. The water starts to turn where it is and drags in everybody near. Held, it stands up into the waterspout and goes
 * where they look until they let it down as a Deluge. It can have them on top, walk the way they run, lie quiet and mend friends,
 * or swallow only whoever swung at them.
 */
final class Whirls {
    static final double PULL = 7, QUIET = 3.5;
    static final int TURNS = 100, WALKS = 140, TOP = 140, CALM = 160, UNDER = 60;
    static final String DRAIN = "hydro_maelstrom";

    private Whirls() {}

    static boolean press(ServerPlayer p, Press how) {
        LivingEntity missed = how == Press.DODGE ? HydroMoves.attacker(p, HydroGeometry.LEASH) : null;
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        if (missed != null && Casts.boss(missed)) missed = null;
        if (missed != null) { Casts.start(new Under(p, b, missed)); HydroMoves.pose(p, ArmPose.WATER_LAY, 16); }
        else if (how == Press.SNEAK) { Casts.start(new Quiet(p, b)); HydroMoves.pose(p, ArmPose.WATER_LAY, 16); }
        else Casts.start(new Whirl(p, b, how));
        HydroMoves.sound(p, b.at, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.6F, .6F);
        return true;
    }
    static boolean storming(ServerPlayer p) { Whirl w = Casts.running(p, Whirl.class); return w != null && w.spout; }
    /** The key again: a standing waterspout comes down. */
    static boolean bringDown(ServerPlayer p) {
        Whirl w = Casts.running(p, Whirl.class);
        if (w == null || !w.spout || w.age < Press.HOLD + 10) return false;
        w.stop();
        return true;
    }

    /** Where it starts to turn: where it lies, or for water at the waist, the ground they look at. */
    private static Vec3 source(ServerPlayer p, Waters.Body b) {
        LivingEntity foe = HydroMoves.aimed(p);
        Vec3 from = Waters.from(b, foe == null ? null : foe.position());
        if (!b.away() && from.distanceToSqr(HydroGeometry.waist(p, 1)) < .1) {
            from = foe != null && foe.distanceTo(p) < 14 ? foe.position() : HydroMoves.ground(p, 12);
            HydroMoves.show(p, Piece.HYDRO_CRACK, HydroGeometry.waist(p, 1), from, HydroMoves.look(p, 1), p);
        }
        Vec3 floor = HydroGeometry.ground(p.serverLevel(), from.add(0, .3, 0), 2, 12);
        return floor != null ? floor : from;
    }

    static final class Whirl extends HydroMoves.Flow {
        private Vec3 at; private final Press how; boolean spout; private int up; private final Set<UUID> caught = new HashSet<>();
        Whirl(ServerPlayer p, Waters.Body b, Press how) {
            super(p, b);
            this.how = how;
            at = how == Press.AIR ? floor(p.position()) : source(p, b);
            if (how == Press.AIR && b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), at.add(0, .4, 0), HydroMoves.look(p, 1), null);
            HydroMoves.pose(p, ArmPose.WATER_CALL, 14);
            if (how == Press.AIR) HydroMoves.flag(p, HydroMoves.SPOUT, true);
            told();
        }
        private Vec3 floor(Vec3 on) { Vec3 f = HydroGeometry.ground(level, on.add(0, .3, 0), 2, 24); return f != null ? f : on; }
        private void told() { Waters.set(b, Waters.Shape.WHIRL, at, at, lasts(), List.of()); }
        private int lasts() { return how == Press.SPRINT ? WALKS : how == Press.AIR ? TOP : TURNS; }
        private double reach() { return PULL * Math.max(.8, HydroMoves.wide(p)); }

        @Override protected boolean tick() {
            if (spout) return spout();
            if (age == Press.HOLD && (how == Press.TAP || how == Press.DODGE) && Press.held(p, HydroMoves.Move.WHIRL.key)) { stand(); return true; }
            if (age > lasts() || at.distanceToSqr(p.position()) > HydroGeometry.LEASH * HydroGeometry.LEASH) return false;
            if (how == Press.SPRINT || how == Press.AIR) walk(how == Press.SPRINT ? .3 : .24);
            if (how == Press.AIR && !top()) return false;
            if (age < 6) return true;
            pull();
            if (age % 20 == 0) HydroMoves.sound(p, at, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.4F, .7F);
            return true;
        }
        private void walk(double pace) {
            Vec3 way = HydroMoves.level(p);
            Vec3 next = HydroGeometry.ground(level, at.add(way.scale(pace)).add(0, .3, 0), 2, 4);
            if (next == null) return;
            at = next; b.at = at;
            if (age % 5 == 0) told();
        }
        /** Its owner stands on top of it, five blocks up. */
        private boolean top() {
            if (p.isShiftKeyDown() || p.isPassenger()) return false;
            Vec3 want = at.add(0, 5 * Math.min(1, age / 14.0), 0), way = want.subtract(p.position());
            StyleMotion.push(p, new Vec3(way.x * .4, Math.clamp(way.y * .3, -.5, .6), way.z * .4));
            p.resetFallDistance(); StyleMotion.cushion(p, 40);
            if (age % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_CALL, 12);
            return true;
        }
        private void pull() {
            double reach = reach();
            boolean deep = HydroMoves.has(p, "hydro_deep_end");
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), reach + .5)) {
                Vec3 in = at.subtract(t.position()).multiply(1, 0, 1);
                double far = in.length();
                if (Math.abs(t.getY() - at.y) > 3 || !HydroService.exposed(p, at.add(0, 1, 0), Casts.centre(t))) continue;
                if (caught.add(t.getUUID())) HydroService.soak(t, 160);
                Vec3 dir = far < .05 ? Vec3.ZERO : in.scale(1 / far);
                // In, and round: the nearer the middle, the more round.
                double round = Math.clamp(1.4 - far / reach, .3, 1.2) * .26, draw = far < 1.1 ? 0 : .16 + .1 * far / reach;
                if (age % 2 == 0) Casts.move(t, dir.scale(draw).add(StyleHits.right(dir).scale(round)).add(0, deep ? -.1 : t.onGround() ? .02 : -.08, 0));
                if (deep) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false, true), p);
                if (age % 15 == 0 && far < 3) HydroService.hit(p, t, HydroMoves.damage(p, 1.6));
            }
        }

        // The waterspout: the old one, fitted to the rule.
        private void stand() {
            spout = true; up = age;
            StaminaDrain.start(p, DRAIN, PowerBalance.drain(DRAIN, 12), false, this::stop);
            HydroMoves.show(p, Piece.HYDRO_WHIRLPOOL, at, at, HydroGeometry.SPOUT_RING, null);
            HydroMoves.sound(p, p.position(), SoundEvents.CONDUIT_ACTIVATE, .9F, .7F);
            Waters.set(b, Waters.Shape.HELD, at, at, 0, List.of());
        }
        private boolean spout() {
            if (!HydroService.canBend(p)) return false;
            if ((age - up) % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_CALL, 12);
            int built = age - up - HydroGeometry.SPOUT_WINDUP;
            if (built < 0) return true;
            Vec3 toward = HydroMoves.ground(p, HydroGeometry.SPOUT_REACH).subtract(at).multiply(1, 0, 1);
            if (toward.length() > .2) {
                Vec3 landed = HydroGeometry.ground(level, at.add(toward.normalize().scale(Math.min(.18, toward.length()))).add(0, .3, 0), 3, 12);
                if (landed != null) at = landed;
            }
            b.at = at;
            if (built % 2 == 0) SpeedCyclonePayload.send(level, p, at, HydroGeometry.SPOUT_RING, built, built, false, true, SpeedCyclonePayload.HYDRO);
            TornadoWind.blowTempest(p, level, at, built, HydroGeometry.SPOUT_RING, HydroGeometry.SPOUT_PULL, HydroMoves.damage(p, 2.4), true, caught, Waters.now(p));
            if (built % 20 == 0) {
                for (UUID id : caught) if (level.getEntity(id) instanceof LivingEntity t && t.isAlive()) HydroService.soak(t, 120);
                HydroMoves.sound(p, at, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.8F, .5F);
            }
            return built < HydroGeometry.SPOUT_TICKS;
        }
        private void deluge(int built) {
            double radius = HydroGeometry.SPOUT_RING + 2;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1, 0, radius + 1).expandTowards(0, 30, 0).move(0, -2, 0), e -> e != p && HydroService.hostile(p, e))) {
                boolean held = caught.contains(t.getUUID());
                if (!held && (t.position().subtract(at).horizontalDistance() > radius || !TornadoWind.exposed(p, at, t))) continue;
                HydroService.hit(p, t, HydroMoves.damage(p, 9));
                Vec3 out = Swells.flat(t.position().subtract(at), new Vec3(1, 0, 0));
                Casts.move(t, out.scale(.6).add(0, held && t.getY() > at.y + 2 ? -1.3 : .3, 0));
            }
            SpeedCyclonePayload.send(level, p, at, HydroGeometry.SPOUT_RING, built, built, true, true, SpeedCyclonePayload.HYDRO);
            HydroMoves.show(p, Piece.HYDRO_DELUGE, at, at, HydroMoves.look(p, radius), null);
            HydroMoves.sound(p, at, SoundEvents.GENERIC_SPLASH, 2, .5F);
            HydroMoves.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2, .4F);
            CameraShakePayload.sendAround(level, at, radius * 3, .55F, 10);
            HydroService.douse(p, at, 3);
        }
        @Override void letGo() {
            if (how == Press.AIR) { HydroMoves.flag(p, HydroMoves.SPOUT, false); StyleMotion.cushion(p, 60); }
            if (spout) {
                StaminaDrain.stop(p, DRAIN);
                int built = age - up - HydroGeometry.SPOUT_WINDUP;
                if (built >= 0 && p.isAlive() && p.serverLevel() == level) deluge(built);
                HydroMoves.unpose(p);
            }
            if (HydroMoves.has(p, "hydro_plughole") && p.isAlive() && p.serverLevel() == level) plug();
        }
        /** Plughole: it all goes, and they come up wherever its owner is looking. */
        private void plug() {
            Vec3 out = HydroMoves.ground(p, 24);
            HydroMoves.show(p, Piece.HYDRO_PLUG, at, out, HydroMoves.look(p, reach() * .6), null);
            HydroMoves.sound(p, at, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.8F, 1.6F);
            HydroMoves.sound(p, out, SoundEvents.GENERIC_SPLASH, 1.6F, .7F);
            int i = 0;
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), 4)) {
                if (Casts.boss(t) || i >= 8) continue;
                double a = i++ * 2.4;
                Vec3 spot = HydroGeometry.ground(level, out.add(Math.cos(a) * .4 * i, .3, Math.sin(a) * .4 * i), 2, 4);
                if (spot == null || !level.noCollision(t, t.getBoundingBox().move(spot.subtract(t.position())))) spot = out;
                t.teleportTo(spot.x, spot.y, spot.z);
                HydroService.hit(p, t, HydroMoves.damage(p, 2));
                Casts.move(t, new Vec3(0, .75, 0));
            }
        }
        @Override void settle() { Waters.lie(b, at); }
    }

    /** Lying still. Friends who stand in it mend. */
    static final class Quiet extends HydroMoves.Flow {
        private final Vec3 at;
        Quiet(ServerPlayer p, Waters.Body b) {
            super(p, b);
            at = b.away() ? Waters.from(b).subtract(0, .5, 0) : p.position();
            Waters.set(b, Waters.Shape.POOL, at, at, CALM, List.of());
        }
        @Override protected boolean tick() {
            double reach = QUIET * Math.max(.8, HydroMoves.wide(p));
            if (age % 20 == 0) {
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, 2, reach), t -> t.isAlive() && (t == p || HydroService.friend(p, t)) && t.position().distanceToSqr(at) < reach * reach + 1)) {
                    t.heal(1.5F); t.clearFire();
                    HydroMoves.show(p, Piece.HYDRO_MEND, t.position(), t.position(), t.getBbHeight(), t);
                }
                for (LivingEntity t : StyleHits.foes(p, at.add(0, .4, 0), reach)) HydroService.soak(t, 60);
                HydroMoves.sound(p, at, SoundEvents.WATER_AMBIENT, .7F, 1.4F);
            }
            return age < CALM && at.distanceToSqr(p.position()) < HydroGeometry.LEASH * HydroGeometry.LEASH;
        }
        @Override void settle() { Waters.lie(b, at); }
    }

    /** Only the one who swung goes under, up to the neck. */
    static final class Under extends HydroMoves.Flow {
        private final LivingEntity foe; private final Vec3 at;
        Under(ServerPlayer p, Waters.Body b, LivingEntity foe) {
            super(p, b);
            this.foe = foe; at = foe.position();
            HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), at, HydroMoves.look(p, 1), null);
            HydroMoves.show(p, Piece.HYDRO_DROWN, at, at, foe.getBbHeight(), foe);
            HydroMoves.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .5F);
            Waters.set(b, Waters.Shape.WHIRL, at, at, UNDER, List.of());
        }
        @Override protected boolean tick() {
            if (!foe.isAlive() || age > UNDER) return false;
            Vec3 in = at.subtract(foe.position());
            Casts.move(foe, new Vec3(Math.clamp(in.x * .5, -.4, .4), -.1, Math.clamp(in.z * .5, -.4, .4)));
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 9, true, false));
            foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 5, 9, true, false));
            if (age % 15 == 0) { HydroService.hit(p, foe, HydroMoves.damage(p, 1.8)); HydroMoves.sound(p, at, SoundEvents.PLAYER_HURT_DROWN, .5F, .8F); }
            return true;
        }
        @Override void settle() { Waters.lie(b, at); }
    }
}
