package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Prism: a solid of light that splits what passes through it. Tapped it hangs before you for your next three shots; held
 * it stays there and a beam through it comes out as five; sneaking it is set down, and whatever meets it bends to the
 * foe you mark. In the air it is something to stand on; sprinting it runs ahead and splits shots aimed at you away.
 */
public final class Prisms {
    private static final int SHOTS = 3;

    private Prisms() {}

    static boolean press(ServerPlayer p, Press how, double power) {
        switch (how) {
            case AIR -> under(p);
            case SPRINT -> { pose(p, ArmPose.SUN_PRISM, 14); Casts.start(new Set(p, ahead(p), StyleHits.level(p), Kind.RUNNING)); }
            case SNEAK -> {
                Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 14).subtract(p.getLookAngle().scale(.9));
                List<Set> mine = Casts.all(Set.class).stream().filter(s -> s.p == p && s.kind == Kind.SET).toList();
                if (mine.size() >= (has(p, "mirror_hall") ? 4 : 1)) mine.getFirst().stop();
                pose(p, ArmPose.SUN_PRISM, 14);
                Casts.start(new Set(p, at, p.getLookAngle(), Kind.SET));
            }
            case DODGE -> {
                LivingEntity striker = Press.evaded(p);
                Vec3 to = striker != null ? Casts.centre(striker).subtract(p.getEyePosition()).normalize() : p.getLookAngle();
                pose(p, ArmPose.SUN_PRISM, 12);
                Set guard = new Set(p, p.getEyePosition().add(to.scale(1.6)), to, Kind.GUARD);
                guard.striker = striker;
                Casts.start(guard);
            }
            default -> {
                for (Set s : Casts.all(Set.class)) if (s.p == p && s.kind == Kind.HELD) s.stop();
                pose(p, ArmPose.SUN_PRISM, 16);
                Casts.start(new Set(p, ahead(p), p.getLookAngle(), Kind.HELD));
            }
        }
        sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1.2F, 1.5F);
        return true;
    }

    private static Vec3 ahead(ServerPlayer p) { return p.getEyePosition().add(p.getLookAngle().scale(1.7)); }

    enum Kind { HELD, SET, RUNNING, GUARD }

    /** One prism in the world. */
    static final class Set extends Casts.Cast {
        Vec3 at, facing;
        final Kind kind;
        final boolean set;
        LivingEntity striker;
        private int shots = SHOTS, freed = -1;
        Set(ServerPlayer p, Vec3 at, Vec3 facing, Kind kind) {
            super(p, NewPowers.SUNBORN);
            this.at = at; this.facing = facing; this.kind = kind; set = kind == Kind.SET;
            if (kind == Kind.HELD) flag(p, PRISM, true);
            else {
                show(p, Piece.SUN_PRISM, at, at.add(facing), kind == Kind.RUNNING ? 1.4 : 1, null, life() | (kind == Kind.RUNNING ? 1 << 16 : 0));
                stands(Piece.SUN_PRISM, at, life());
            }
        }
        private int life() { return switch (kind) { case HELD -> PRISM_TICKS; case SET -> PRISM_SET; case RUNNING -> 34; case GUARD -> 30; }; }
        @Override protected boolean tick() {
            if (kind == Kind.HELD) {
                at = ahead(p); facing = p.getLookAngle();
                boolean held = Press.held(p, Move.PRISM.key);
                if (freed < 0 && !held) freed = age;
                if (freed < 0 && age > Press.HOLD) {
                    if (age == Press.HOLD + 1) pose(p, ArmPose.SUN_PRISM_HOLD, 1200);
                    if (age % 5 == 0 && !OverexertionService.drain(p, .6)) return false;
                    shots = SHOTS;
                    return age < 1200;
                }
                return shots > 0 && age - Math.max(0, freed) < PRISM_TICKS;
            }
            if (kind == Kind.RUNNING) at = at.add(facing.scale(.42));
            if (kind == Kind.RUNNING || kind == Kind.GUARD) for (Projectile shot : Shots.near(p, at, 6)) {
                Vec3 met = Shots.meets(shot, at, 1.8);
                if (met == null) continue;
                shot.setPos(met);
                boolean back = kind == Kind.GUARD && striker != null && striker.isAlive();
                Shots.turn(shot, back ? Casts.centre(striker).subtract(met) : StyleHits.right(facing).scale(p.getRandom().nextBoolean() ? 1 : -1).add(0, .5, 0), back ? p : null);
                Light.strike(p, met, facing, .8, null);
                sound(p, met, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.7F);
            }
            return age < life();
        }
        @Override protected void end() {
            if (kind != Kind.HELD) return;
            flag(p, PRISM, false);
            if (Casts.running(p, BurningGlass.Held.class) == null) ArmPosePayload.clear(p);
        }

        Vec3 met(Vec3 a, Vec3 b) {
            Vec3 way = b.subtract(a);
            double k = Math.clamp(at.subtract(a).dot(way) / Math.max(1e-6, way.lengthSqr()), 0, 1);
            return a.add(way.scale(k));
        }
        /** A shot goes through: how many it comes out as. */
        int spend(ServerPlayer by, Light.Shot shot) {
            if (kind == Kind.HELD) shots--;
            show(p, Piece.SUN_PRISM_FLASH, at, at.add(facing), 1, null);
            sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.9F);
            return set ? has(p, "mirror_hall") ? 2 : 1 : has(p, "spectrum") ? 7 : 3;
        }
        /** Who the light that leaves it goes to: the foe you mark first, then the nearest. */
        List<LivingEntity> finds(ServerPlayer by, Vec3 from, int n) {
            LivingEntity marked = SunbornNodes.mark(p);
            List<LivingEntity> list = new ArrayList<>(StyleHits.foes(p, from, 32).stream().filter(t -> StyleHits.exposed(p, from, Casts.centre(t)))
                    .sorted(Comparator.comparingDouble(t -> t == marked ? -1 : t.distanceToSqr(from) * (SunbornNodes.haloed(t) ? .2 : 1))).toList());
            return list.size() > n ? list.subList(0, n) : list;
        }
    }

    /**
     * The first prism light from {@code a} to {@code b} passes through. Mirror Hall's set prisms are asked too when one of
     * them stands between another and its foe, which is how a shot runs from prism to prism.
     */
    static Set meets(ServerPlayer p, Vec3 a, Vec3 b, java.util.Set<?> met) {
        Set first = null;
        double least = Double.MAX_VALUE;
        for (Set s : Casts.all(Set.class)) {
            if (s.level != p.serverLevel() || s.kind == Kind.GUARD || met.contains(s) || s.p != p && !com.jayptucker.heroesevolved.team.Allies.allied(p, s.p)) continue;
            Vec3 at = s.met(a, b);
            if (at.distanceTo(s.at) > PRISM_RADIUS || at.distanceToSqr(a) > least) continue;
            least = at.distanceToSqr(a); first = s;
        }
        return first;
    }

    /** In the air: a prism under the feet, solid enough to stand on for a moment. */
    private static void under(ServerPlayer p) {
        Vec3 at = p.position().subtract(0, .5, 0);
        pose(p, ArmPose.SUN_HOVER, 40);
        show(p, Piece.SUN_PRISM, at, at.add(0, 1, 0), 1.7, null, 44 | 1 << 17);
        Casts.start(new Casts.Cast(p, NewPowers.SUNBORN) {
            @Override protected boolean tick() {
                Vec3 v = p.getKnownMovement();
                boolean over = Math.hypot(p.getX() - at.x, p.getZ() - at.z) < 1.5;
                if (!over || p.isShiftKeyDown() || age > 40) {
                    // Stepping off it gives a last push up.
                    if (age > 40 || !p.isShiftKeyDown()) Casts.launch(p, new Vec3(v.x, .5, v.z));
                    return false;
                }
                Casts.launch(p, new Vec3(v.x * .9, Math.clamp((at.y + .5 - p.getY()) * .4, -.3, .3), v.z * .9));
                return true;
            }
        });
    }
}
