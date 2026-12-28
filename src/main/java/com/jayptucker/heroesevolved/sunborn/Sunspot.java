package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Sunspot: a lens in the air over a spot, and the sun through it. The ring on the ground tightens to a point while the
 * lens gathers (time to step out of it), and then the column is down. Held, the burning spot goes where you look.
 */
public final class Sunspot {
    public static final double STEER_DRAIN = 5, STEER_LIGHT = 6;

    private Sunspot() {}

    static boolean press(ServerPlayer p, Press how, double power) {
        boolean lance = has(p, "solar_lance");
        double radius = lance ? LANCE : SPOT;
        switch (how) {
            case AIR -> {
                pose(p, ArmPose.SUN_CALL, 20);
                Casts.start(new Spot(p, StyleOps.ground(p.serverLevel(), p.position()), radius, power, false, null, 12));
            }
            case SPRINT -> {
                pose(p, ArmPose.SUN_CALL, 18);
                Vec3 way = StyleHits.level(p);
                for (int i = 0; i < 4; i++) Casts.start(new Spot(p, StyleOps.ground(p.serverLevel(), p.position().add(way.scale(4 + i * 3.2)).add(0, 1, 0)), radius * .75, power * .7, false, null, 10 + i * 4));
            }
            case SNEAK -> { pose(p, ArmPose.SUN_CALL, 18); SunbornNodes.pool(p, spot(p), radius + 1, POOL_TICKS * 2); }
            case DODGE -> {
                pose(p, ArmPose.SUN_CALL, 14);
                Vec3 was = SunshotStyle.STYLE.afterimage(p);
                Casts.start(new Spot(p, StyleOps.ground(p.serverLevel(), was == null ? p.position() : was), radius, power, false, null, 9));
            }
            default -> {
                pose(p, ArmPose.SUN_CALL, FOCUS + 4);
                LivingEntity foe = StyleHits.aimed(p, SPOT_RANGE, 1);
                Vec3 at = foe != null ? StyleOps.ground(p.serverLevel(), foe.position().add(0, .3, 0)) : spot(p);
                if (foe != null) SunbornNodes.mark(p, foe);
                boolean follow = has(p, "sun_trail");
                Casts.start(new Spot(p, at, radius, power, true, follow ? foe : null, lance ? LANCE_FOCUS : FOCUS));
                // Burning Sky: it comes down in three places at once.
                if (has(p, "burning_sky")) {
                    List<LivingEntity> more = new ArrayList<>(StyleHits.foes(p, at, 14).stream().filter(t -> t != foe && t.position().distanceTo(at) > radius).toList());
                    for (int i = 0; i < 2; i++) {
                        Vec3 to = i < more.size() ? more.get(i).position() : at.add(StyleHits.right(StyleHits.level(p)).scale(i == 0 ? 6 : -6));
                        Casts.start(new Spot(p, StyleOps.ground(p.serverLevel(), to.add(0, .6, 0)), radius, power * .7, false, null, (lance ? LANCE_FOCUS : FOCUS) + 3 + i * 3));
                    }
                }
            }
        }
        return true;
    }

    private static Vec3 spot(ServerPlayer p) { return StyleOps.ground(p.serverLevel(), aim(p, SPOT_RANGE).add(0, .3, 0)); }

    static final class Spot extends Casts.Cast {
        Vec3 at;
        final double radius, power;
        private final boolean main;
        private final LivingEntity follow;
        private final int focus;
        private final Map<UUID, Integer> burnt = new HashMap<>();
        private boolean wide, steering;
        private int until;
        Spot(ServerPlayer p, Vec3 at, double radius, double power, boolean main, LivingEntity follow, int focus) {
            super(p, NewPowers.SUNBORN);
            this.at = at; this.radius = radius; this.power = power; this.main = main; this.follow = follow; this.focus = focus;
            until = focus + COLUMN_TICKS;
            show(p, Piece.SUN_SPOT, at, at.add(0, 1, 0), radius, null, focus | (p.level().isDay() ? 0 : 1 << 16));
            stands(Piece.SUN_SPOT, at, focus + COLUMN_TICKS);
            sound(p, at, SoundEvents.BEACON_ACTIVATE, .8F, 1.6F);
        }
        @Override protected boolean loose() { return !main || !steering; }
        double reach() { return radius * (wide ? 2 : 1) * (Daylight.DAYLIGHT.surging(p) ? 1.25 : 1); }
        @Override protected boolean tick() {
            if (age < focus) return true;
            if (age == focus) {
                strike(radius > 4 ? 13 : 7);
                // Whatever an Overgrowth friend has growing in it is in blossom.
                com.jayptucker.heroesevolved.overgrowth.OvergrowthService.sunlit(p, at, reach());
                shake(p, at, 18, radius > 4 ? .5F : .25F, 7);
                sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), .35F, 2);
                sound(p, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, .9F);
                steering = main && radius < 4 && (Press.held(p, Move.SUNSPOT.key) || follow != null || Daylight.DAYLIGHT.surging(p) && has(p, "daystar"));
                if (steering) { until = 1200; stands(null, at, 0); show(p, Piece.SUN_SPOT_HELD, at, at, radius, p, 1200); }
                return true;
            }
            if (!steering) return age < until;
            boolean free = follow != null && follow.isAlive() && age < focus + 100;
            boolean held = Press.held(p, Move.SUNSPOT.key);
            if (!held && !free && !(Daylight.DAYLIGHT.surging(p) && has(p, "daystar"))) return false;
            if (held && age % 5 == 0 && (!OverexertionService.drain(p, STEER_DRAIN / 4) || Daylight.DAYLIGHT.pay(p, STEER_LIGHT / 4) < .6)) return false;
            if (held && age == focus + 1) pose(p, ArmPose.SUN_STEER, 1200);
            Vec3 want = free ? follow.position() : spot(p), step = want.subtract(at);
            if (step.length() > .05) at = StyleOps.ground(level, at.add(step.normalize().scale(Math.min(step.length(), free ? .26 : .42))).add(0, 1.2, 0));
            if (age % 2 == 0) show(p, Piece.SUN_SPOT_AT, at, at.add(0, 1, 0), radius * (wide ? 2 : 1), null, p.getId());
            for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1, 0), reach() + .5)) {
                if (Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) > reach() || age - burnt.getOrDefault(foe.getUUID(), -100) < 6) continue;
                burnt.put(foe.getUUID(), age);
                Casts.hurt(p, foe, damage(p, 1.6 * power * (undead(foe) ? 1.5 : 1)));
                com.jayptucker.heroesevolved.entropy.Places.lit(p, foe);
                Light.strike(p, Casts.centre(foe), new Vec3(0, 1, 0), .6, foe);
            }
            if (age % 12 == 0) sound(p, at, SoundEvents.BEACON_AMBIENT, 1, 1.8F);
            if (age % 4 == 0) com.jayptucker.heroesevolved.overgrowth.OvergrowthService.sunlit(p, at, reach());
            return true;
        }
        private void strike(double base) {
            com.jayptucker.heroesevolved.shade.ShadeNodes.flash(p.serverLevel(), at, reach() + 1.5, p);
            for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1.5, 0), reach() + 2)) {
                double d = Math.hypot(foe.getX() - at.x, foe.getZ() - at.z);
                if (d > reach() + foe.getBbWidth() * .5 || foe.getY() < at.y - 3) continue;
                Casts.hurt(p, foe, damage(p, base * power * (1 - .3 * Math.min(1, d / reach())) * (undead(foe) ? 1.35 : 1)));
                com.jayptucker.heroesevolved.entropy.Places.lit(p, foe);
                Casts.move(foe, foe.position().subtract(at).multiply(1, 0, 1).normalize().scale(.2).add(0, .15, 0));
                Light.strike(p, Casts.centre(foe), new Vec3(0, 1, 0), 1.2, foe);
            }
        }
        @Override protected void end() { if (steering) { show(p, Piece.SUN_SPOT_AT, at, at, 0.05, null, p.getId() | 1 << 30); ArmPosePayload.clear(p); } }
    }

    /** Whose standing Sunspot anything going from {@code from} to {@code to} passes down through (a Heavyweight's throw comes out white-hot), or null. */
    public static @org.jetbrains.annotations.Nullable ServerPlayer through(net.minecraft.server.level.ServerLevel level, Vec3 from, Vec3 to) {
        for (Spot s : Casts.all(Spot.class)) {
            if (s.level != level || s.at == null) continue;
            Vec3 way = to.subtract(from).multiply(1, 0, 1), off = s.at.subtract(from).multiply(1, 0, 1);
            double k = way.lengthSqr() < 1e-6 ? 0 : Math.clamp(off.dot(way) / way.lengthSqr(), 0, 1);
            double y = from.y + (to.y - from.y) * k;
            if (off.subtract(way.scale(k)).length() < s.reach() && y > s.at.y - 1 && y < s.at.y + 24) return s.p;
        }
        return null;
    }

    /** Focal Point: a beam laid into your own column opens it to twice as wide, and it strikes again. */
    static void widen(ServerPlayer p, Vec3 beamEnd) {
        for (Spot s : Casts.all(Spot.class)) if (s.p == p && !s.wide && s.age >= s.focus && Math.hypot(beamEnd.x - s.at.x, beamEnd.z - s.at.z) < s.radius) {
            s.wide = true;
            if (!s.steering) s.until = Math.max(s.until, s.age + COLUMN_TICKS);
            show(p, Piece.SUN_SPOT, s.at, s.at.add(0, 1, 0), s.radius * 2, null, 1);
            s.strike(5);
            sound(p, s.at, SoundEvents.BEACON_POWER_SELECT, 1, 1.6F);
        }
    }
}
