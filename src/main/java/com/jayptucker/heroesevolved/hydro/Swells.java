package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Crashing Wave. It stands up out of wherever the water is and rolls the way they point; held, it climbs until they let go. It
 * can stay where it is and be a wall, break straight down in a ring, carry them on top, or go through them and take whoever
 * they dodged with it. Twice as far downhill and half as far up ({@link HydroGeometry#slope}).
 */
final class Swells {
    static final double HEIGHT = 2.4, TALLEST = 5, REACH = 16, BLOW = 6, RING = 5;
    static final int CLIMB = 36;

    private Swells() {}

    static boolean press(ServerPlayer p, Press how) {
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        Vec3 dir = HydroMoves.level(p);
        switch (how) {
            case SNEAK -> Casts.start(new Wall(p, b, dir));
            case AIR -> Casts.start(new Down(p, b));
            case SPRINT -> {
                if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), p.position().add(0, .3, 0), HydroMoves.look(p, 1), p);
                Casts.start(new Roll(p, b, p.position(), dir, REACH, HEIGHT, BLOW, true, false));
                HydroMoves.pose(p, ArmPose.WATER_SURF, 26);
            }
            case DODGE -> {
                // From behind them, through them, and through whoever swung.
                LivingEntity foe = HydroMoves.attacker(p, 12);
                Vec3 at = foe == null ? dir : flat(foe.position().subtract(p.position()), dir);
                Vec3 back = HydroGeometry.ground(p.serverLevel(), p.position().subtract(at.scale(2.4)).add(0, .3, 0), 2, 4);
                if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), p.position().add(0, .3, 0), HydroMoves.look(p, 1), null);
                HydroMoves.pose(p, ArmPose.WATER_SEND, 18);
                Casts.start(new Roll(p, b, back != null ? back : p.position(), at, REACH, HEIGHT, BLOW, false, true));
            }
            default -> Casts.start(new Climb(p, b, dir));
        }
        HydroMoves.sound(p, b.at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.1F, .55F);
        return true;
    }
    static Vec3 flat(Vec3 way, Vec3 or) { Vec3 f = way.multiply(1, 0, 1); return f.lengthSqr() < 1e-4 ? or : f.normalize(); }

    /** Where it stands up: just ahead of them if it was round their waist. */
    static Vec3 source(ServerPlayer p, Waters.Body b, Vec3 dir) {
        LivingEntity foe = HydroMoves.aimed(p);
        Vec3 from = Waters.from(b, foe == null ? null : foe.position());
        if (from.distanceToSqr(HydroGeometry.waist(p, 1)) < .1) from = p.position().add(dir.scale(1.8)).add(0, .4, 0);
        Vec3 floor = HydroGeometry.ground(p.serverLevel(), from, 2, 6);
        return floor != null ? floor : from;
    }

    /** Another wave of theirs, from a skill. */
    static void roll(ServerPlayer p, Waters.Body b, Vec3 from, Vec3 dir, double reach, double tall, double blow) {
        Casts.start(new Roll(p, b, from, dir, reach, HEIGHT * tall, blow, false, false));
    }

    /** It climbs for as long as the key is down. */
    static final class Climb extends HydroMoves.Flow {
        private final Vec3 at; private double height = HEIGHT * .5;
        Climb(ServerPlayer p, Waters.Body b, Vec3 dir) {
            super(p, b);
            at = source(p, b, dir);
            HydroMoves.pose(p, ArmPose.WATER_LIFT, 10);
            Waters.set(b, Waters.Shape.CLIMB, at, at.add(dir), CLIMB, List.of());
        }
        @Override protected boolean tick() {
            boolean held = Press.held(p, HydroMoves.Move.WAVE.key);
            height = HydroGeometry.climb(age);
            if (held && age < CLIMB && HydroService.canBend(p)) {
                if (age % 8 == 0) { HydroMoves.pose(p, ArmPose.WATER_LIFT, 10); HydroMoves.sound(p, at, SoundEvents.PLAYER_SWIM, .8F, .5F + age * .012F); }
                return true;
            }
            b.worker = null;
            HydroMoves.pose(p, ArmPose.WATER_HEAVE, 14);
            double tall = Math.max(HEIGHT, height);
            Casts.start(new Roll(p, b, at, HydroMoves.level(p), REACH, tall, BLOW * (1 + (tall - HEIGHT) / (TALLEST - HEIGHT) * .7), false, false));
            HydroMoves.sound(p, at, SoundEvents.GENERIC_SPLASH, 1.2F, (float) (.85 - tall * .07));
            return false;
        }
    }

    /** One wave rolling over the ground. */
    static final class Roll extends HydroMoves.Flow {
        private final double height, blow, half; private final boolean ridden, through; private final Vec3 dir; private final List<Vec3> road; private final double length;
        private final Set<UUID> caught = new HashSet<>(); private Vec3 now; private boolean broke, back;
        Roll(ServerPlayer p, Waters.Body b, Vec3 from, Vec3 dir, double reach, double height, double blow, boolean ridden, boolean through) {
            super(p, b);
            this.dir = dir; this.height = height; this.blow = blow; this.ridden = ridden; this.through = through;
            half = HydroGeometry.waveHalf(height, Waters.size(p));
            road = HydroGeometry.slope(level, from, dir, reach);
            length = HydroGeometry.length(road); now = from;
            Waters.set(b, Waters.Shape.WAVE, from, from.add(dir), (int) Math.round(height * 10), road);
        }
        @Override protected boolean tick() {
            double front = HydroGeometry.waveFront(age, length);
            Vec3 was = now;
            now = HydroGeometry.along(road, front);
            b.at = now;
            if (age <= HydroGeometry.WAVE_RISE) return true;
            Vec3 right = StyleHits.right(dir);
            double far = now.distanceTo(was);
            for (net.minecraft.world.entity.Entity e : level.getEntities(p, new AABB(was, now).inflate(half + 1.5, 0, half + 1.5).expandTowards(0, height + 1, 0).move(0, -1, 0), e -> e.isAlive() && !e.isSpectator())) {
                Vec3 rel = e.position().subtract(now);
                double along = rel.dot(dir);
                if (Math.abs(rel.dot(right)) > half + e.getBbWidth() * .5 || along < -1.4 - far || along > 1.1) continue;
                if (e instanceof Projectile shot) { if (Undertows.theirs(p, shot)) Undertows.sink(p, b, shot); continue; }
                if (!(e instanceof LivingEntity t)) continue;
                if (HydroService.friend(p, t)) { t.clearFire(); continue; }
                if (!HydroService.hostile(p, t) || !HydroService.exposed(p, now.add(0, height * .5, 0), Casts.centre(t))) continue;
                if (caught.add(t.getUUID())) {
                    HydroService.hit(p, t, HydroMoves.damage(p, blow));
                    EvolutionTrials.advance(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID);
                    Casts.move(t, dir.scale(1.0).add(0, .42, 0));
                } else if (HydroMoves.has(p, "hydro_0_2") || through) Casts.move(t, dir.scale(.92).add(0, t.onGround() ? .2 : .02, 0));
            }
            if (ridden) {
                // On top of it, looking over the lip.
                Vec3 up = now.add(0, Math.min(2.2, height), 0), way = up.subtract(p.position());
                if (way.horizontalDistance() < 6 && !p.isShiftKeyDown()) { StyleMotion.push(p, way.scale(.55)); p.resetFallDistance(); StyleMotion.cushion(p, 20); }
            }
            if (age % 2 == 0) for (int i = -1; i <= 1; i++) HydroService.douse(p, now.add(right.scale(i * half * .7)).add(0, .5, 0), 0);
            if (age % 5 == 0) HydroMoves.sound(p, now, SoundEvents.PLAYER_SPLASH, .7F, .6F);
            HydroNodes.over(p, now, half);
            broke = front >= length;
            return !broke;
        }
        @Override void settle() {
            // It breaks: whatever Riptide carried comes down hard.
            if (HydroMoves.has(p, "hydro_0_2")) for (UUID id : caught) if (level.getEntity(id) instanceof LivingEntity t && t.isAlive() && t.position().distanceToSqr(now) < 16) {
                HydroService.hit(p, t, HydroMoves.damage(p, 3));
                Casts.move(t, new Vec3(0, -.7, 0));
            }
            HydroMoves.show(p, Piece.HYDRO_BREAK, now, now.add(dir), HydroMoves.look(p, half), null);
            HydroMoves.sound(p, now, SoundEvents.GENERIC_SPLASH, 1.2F, .7F);
            if (height > 4) CameraShakePayload.sendAround(level, now, 16, .25F, 8);
            Waters.wet(p, road);
            Waters.lie(b, now);
            if (broke && !back && blow > 0 && HydroMoves.has(p, "hydro_seventh_wave")) again(this);
        }
    }

    /** Seventh Wave: broken, it rolls back the way it came. */
    private static void again(Roll was) {
        Vec3 from = was.now;
        HydroMoves.after(was.p, 8, () -> {
            if (was.b.worker != null || was.b.shape != Waters.Shape.LYING) return;
            Roll home = new Roll(was.p, was.b, from, was.dir.scale(-1), Math.max(4, was.length), was.height, was.blow * .7, false, false);
            home.back = true;
            Casts.start(home);
        });
    }

    /** Straight down: with them if they carry it, or where it is. */
    static final class Down extends HydroMoves.Flow {
        private final boolean mine; private final Vec3 at;
        Down(ServerPlayer p, Waters.Body b) {
            super(p, b);
            LivingEntity foe = HydroMoves.aimed(p);
            Vec3 from = Waters.from(b, foe == null ? null : foe.position());
            mine = !b.away() && from.distanceToSqr(HydroGeometry.waist(p, 1)) < .1;
            Vec3 floor = HydroGeometry.ground(level, mine ? p.position() : from, 1, 24);
            at = floor != null ? floor : from;
            HydroMoves.pose(p, ArmPose.WATER_LAY, 14);
            HydroMoves.show(p, Piece.HYDRO_RING_MARK, at, at, RING, null);
            if (mine) { Casts.launch(p, new Vec3(0, -1.4, 0)); StyleMotion.cushion(p, 60); }
            Waters.set(b, Waters.Shape.CLIMB, at, at.add(HydroMoves.level(p)), CLIMB, List.of());
        }
        @Override protected boolean tick() {
            b.at = at;
            if (age < 9 || mine && !p.onGround() && !p.isInWater() && age < 30) return true;
            Vec3 on = mine ? p.position() : at;
            for (LivingEntity t : StyleHits.foes(p, on.add(0, .5, 0), RING * HydroMoves.wide(p) + .5)) {
                if (Math.abs(t.getY() - on.y) > 3 || !HydroService.exposed(p, on.add(0, 1, 0), Casts.centre(t))) continue;
                HydroService.hit(p, t, HydroMoves.damage(p, BLOW));
                if (!Casts.boss(t)) StyleHits.away(t, on, HydroMoves.level(p), .95, .45);
            }
            HydroMoves.show(p, Piece.HYDRO_RING, on, on, HydroMoves.look(p, RING * HydroMoves.wide(p)), null);
            HydroMoves.sound(p, on, SoundEvents.GENERIC_SPLASH, 1.5F, .5F);
            CameraShakePayload.sendAround(level, on, 14, .25F, 7);
            HydroService.douse(p, on, 3);
            return false;
        }
    }

    /** It stays where it is: a wall of it, across the way they look. Shots sink in it. */
    static final class Wall extends HydroMoves.Flow {
        final Vec3 at, dir; final int lasts; final double half, height;
        Wall(ServerPlayer p, Waters.Body b, Vec3 dir) {
            super(p, b);
            this.dir = dir;
            Vec3 from = source(p, b, dir);
            Vec3 floor = b.away() || from.distanceToSqr(p.position()) > 16 ? from : HydroGeometry.ground(level, p.position().add(dir.scale(2.5)).add(0, .3, 0), 2, 4);
            at = floor != null ? floor : from;
            lasts = HydroMoves.has(p, "hydro_breakwater") ? HydroGeometry.BREAKWATER : HydroGeometry.WALL;
            height = 3.1; half = 3 * Math.max(.8, HydroMoves.wide(p));
            HydroMoves.pose(p, ArmPose.WATER_LIFT, 16);
            HydroMoves.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .7F);
            Waters.set(b, Waters.Shape.WALL, at, at.add(dir), lasts, List.of());
        }
        boolean in(Vec3 point, double pad) {
            Vec3 rel = point.subtract(at);
            return Math.abs(rel.dot(dir)) <= .7 + pad && Math.abs(rel.dot(StyleHits.right(dir))) <= half + pad && rel.y >= -.5 && rel.y <= height + .1;
        }
        @Override protected boolean tick() {
            if (age >= lasts || at.distanceToSqr(p.position()) > HydroGeometry.LEASH * HydroGeometry.LEASH) return false;
            if (age < 4) return true;
            AABB box = new AABB(at, at).inflate(half + 1, 0, half + 1).expandTowards(0, height + .5, 0).move(0, -.5, 0);
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box.inflate(1))) {
                if (!Undertows.theirs(p, shot)) continue;
                Vec3 on = shot.getDeltaMovement();
                // A fast one is through it between two ticks.
                boolean crosses = false;
                for (double k = 0; k <= 1 && !crosses; k += .25) crosses = in(shot.position().add(on.scale(k)), .25);
                if (crosses) Undertows.sink(p, b, shot);
            }
            if (age % 5 == 0) for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, box, e -> HydroService.hostile(p, e) && in(e.position().add(0, .5, 0), e.getBbWidth() * .5))) {
                HydroService.soak(t, 120);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false, true), p);
                if (t.isAlive() && age % 10 == 0) StyleHits.away(t, at.add(dir.scale(t.position().subtract(at).dot(dir) > 0 ? -2 : 2)), dir, Casts.boss(t) ? 0 : .25, 0);
            }
            return true;
        }
        @Override void settle() { HydroMoves.sound(p, at, SoundEvents.PLAYER_SPLASH, 1, .7F); Waters.lie(b, at); }
    }
}
