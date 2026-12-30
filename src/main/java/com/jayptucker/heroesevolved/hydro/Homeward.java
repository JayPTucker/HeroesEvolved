package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Call the Tide: it comes home, along the ground, and everyone in between is on its way. The rule of the whole power. The ground
 * darkens first ({@link HydroGeometry#WARNING}), so a step to the side is enough; each foe is hit once a trip.
 */
public final class Homeward {
    static final double BLOW = 5.5, SWELL_BLOW = 4;

    private Homeward() {}

    /** Where a trip ends and what it is for. */
    enum For { HOME, UNDER, FRIEND, MEND, LEGS, FOLLOW, DAGGERS }

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SPRINT) return Riding.start(p);
        if (how == Press.SNEAK) { LivingEntity friend = friend(p); return friend != null && send(p, friend); }
        List<Waters.Body> out = Waters.of(p).stream().filter(b -> b.away() && b.shape != Waters.Shape.GONE).toList();
        if (out.isEmpty()) return how == Press.AIR && under(p);
        HydroMoves.pose(p, ArmPose.WATER_GATHER, HydroGeometry.WARNING + 12);
        HydroMoves.sound(p, p.position(), SoundEvents.CONDUIT_AMBIENT_SHORT, 1, 1.4F);
        LivingEntity legs = how == Press.DODGE ? HydroMoves.attacker(p, 12) : null;
        for (Waters.Body b : out) call(p, b, how == Press.AIR ? For.UNDER : legs != null ? For.LEGS : For.HOME, legs);
        return true;
    }

    /** Sets one of theirs on its way home. */
    static Trip call(ServerPlayer p, Waters.Body b, For why, @Nullable LivingEntity by) {
        Waters.stopWork(b);
        if (b.shape == Waters.Shape.FROZEN) HydroMoves.show(p, Piece.HYDRO_SHATTER, b.at, b.at.add(0, 1, 0), HydroMoves.wide(p), null);
        return Casts.start(new Trip(p, b, why, by));
    }
    /** They have walked out of reach of it: it gets up and comes along by itself, hurting nobody. */
    static void follow(ServerPlayer p, Waters.Body b) { call(p, b, For.FOLLOW, null); }

    /** The friend they look at, or whoever of theirs is nearest the look. */
    static @Nullable LivingEntity friend(ServerPlayer p) {
        LivingEntity seen = Targeting.livingEntityInSight(p, HydroGeometry.LEASH, t -> t != p && HydroService.friend(p, t));
        if (seen != null) return seen;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return Casts.friends(p, p.position(), 16, false).stream().filter(t -> Casts.centre(t).subtract(eye).normalize().dot(look) > .8)
                .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    private static boolean send(ServerPlayer p, LivingEntity friend) {
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        HydroMoves.pose(p, ArmPose.WATER_SEND, 16);
        Casts.start(new Trip(p, b, For.FRIEND, friend));
        return true;
    }

    /** It is round their waist already: it comes up under them where they are. */
    private static boolean under(ServerPlayer p) {
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        lift(p);
        return true;
    }
    private static void lift(ServerPlayer p) {
        Casts.launch(p, HydroMoves.level(p).scale(.35).add(0, .78, 0));
        HydroMoves.pose(p, ArmPose.WATER_LEAP, 16);
        HydroMoves.show(p, Piece.HYDRO_VAULT, p.position().add(0, -.4, 0), p.position().add(HydroMoves.level(p)), 1.3, p);
        HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1.1F);
    }

    /** One of theirs on its way. */
    static final class Trip extends HydroMoves.Flow {
        final For why;
        private final LivingEntity to, by;
        private List<Vec3> road = new ArrayList<>();
        private double length, front;
        private boolean swell, overshoots, lost;
        private int chased, arrived;
        private final Set<UUID> met = new HashSet<>();
        private final List<LivingEntity> aboard = new ArrayList<>();
        /** How many foes this trip has been through. */
        int through;
        /** How many fires it has put out on the way. */
        int fires;
        private Vec3 was;

        Trip(ServerPlayer p, Waters.Body b, For why, LivingEntity by) {
            super(p, b);
            this.why = why; this.by = by;
            to = why == For.FRIEND || why == For.MEND ? by : p;
            Vec3 from = b.away() ? b.at : p.position();
            // Between the attacker's legs, and then home.
            road = why == For.LEGS ? join(way(from, by.position()), way(by.position(), goal())) : way(from, goal());
            if (road == null) { lost = true; road = List.of(from, goal()); }
            overshoots = why == For.HOME && HydroMoves.has(p, "hydro_overshoot");
            if (overshoots) road = join(road, past());
            length = HydroGeometry.length(road);
            was = road.getFirst();
            show(false);
            // A blow of the hands doesn't wait: the ground has gone dark by the time it is out there.
            if (why == For.DAGGERS || why == For.FOLLOW) age = HydroGeometry.WARNING - 2;
        }
        private Vec3 goal() {
            Vec3 floor = HydroGeometry.ground(level, to.position().add(0, .2, 0), 1, 24);
            return floor != null ? floor : to.position();
        }
        private List<Vec3> way(Vec3 a, Vec3 z) { return HydroGeometry.road(level, a, z, 72); }
        private static List<Vec3> join(List<Vec3> a, List<Vec3> z) {
            if (a == null || z == null) return null;
            List<Vec3> all = new ArrayList<>(a);
            all.addAll(z.subList(1, z.size()));
            return all;
        }
        /** As far again out of the other side of them. */
        private List<Vec3> past() {
            Vec3 a = road.getFirst(), z = road.getLast(), on = z.subtract(a).multiply(1, 0, 1);
            if (on.lengthSqr() < 4) return List.of(z, z);
            return HydroGeometry.slope(level, z, on.normalize(), Math.min(HydroGeometry.LEASH * .5, on.length()));
        }

        private void show(boolean slow) {
            // The ground it is about to cross goes dark, and then it comes: the client runs it on the same count.
            Waters.set(b, Waters.Shape.COMING, road.getFirst(), road.getLast(), slow ? -1 : (int) Math.ceil(length / HydroGeometry.RUN) + HydroGeometry.WARNING, lost ? List.of() : road);
        }

        @Override protected boolean tick() {
            if (lost) return age < 30;
            if (age == Press.HOLD && why == For.HOME && Press.held(p, HydroMoves.Move.CALL.key)) { swell = true; overshoots = false; show(true); }
            if (age <= HydroGeometry.WARNING) return true;
            if (age == HydroGeometry.WARNING + 1) HydroMoves.sound(p, road.getFirst(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .9F, swell ? .6F : 1);
            double next = Math.min(length, HydroGeometry.front(age, swell));
            Vec3 now = HydroGeometry.along(road, next);
            b.at = now;
            if (why != For.FOLLOW) sweep(was, now);
            Doors.pass(p, was, now);
            if (age % 4 == 0) { HydroMoves.sound(p, now, SoundEvents.PLAYER_SPLASH, .5F, swell ? .6F : 1.1F); fires += HydroService.douse(p, now.add(0, .4, 0), 1); }
            was = now; front = next;
            if (next < length) return true;
            // They have moved on since it was called: it goes on after them.
            if (to.isAlive() && !overshoots && to.position().distanceToSqr(road.getLast()) > 4 && chased++ < 4) {
                List<Vec3> more = way(now, goal());
                if (more != null) { Waters.wet(p, road); road = more; length = HydroGeometry.length(more); age = HydroGeometry.WARNING; was = now; Waters.set(b, Waters.Shape.COMING, now, more.getLast(), swell ? -2 : 1, more); return true; }
            }
            return false;
        }

        /** Everyone on this stretch of it. */
        private void sweep(Vec3 a, Vec3 z) {
            double wide = (swell ? HydroGeometry.SWELL_WIDTH : HydroGeometry.RUN_WIDTH) * HydroMoves.wide(p);
            Vec3 on = z.subtract(a).multiply(1, 0, 1), dir = on.lengthSqr() < 1e-6 ? HydroMoves.level(p) : on.normalize(), mid = a.lerp(z, .5);
            double reach = a.distanceTo(z) * .5 + wide + 3.5;
            if (HydroMoves.has(p, "hydro_0_0")) for (LivingEntity t : StyleHits.foes(p, mid.add(0, .6, 0), reach + 1)) {
                // Undertow: near is as good as in the way.
                Vec3 at = HydroGeometry.nearest(a, z, t.position()), in = at.subtract(t.position()).multiply(1, 0, 1);
                if (!met.contains(t.getUUID()) && in.length() > wide && in.length() < 3 + wide && Math.abs(t.getY() - z.y) < 2.5) Casts.move(t, in.normalize().scale(.55).add(0, .05, 0));
            }
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(a, z).inflate(wide + 1, 2.2, wide + 1))) {
                if (!t.isAlive() || t == p) continue;
                Vec3 at = HydroGeometry.nearest(a, z, t.position());
                if (t.position().subtract(at).horizontalDistance() > wide + t.getBbWidth() * .5 || t.getY() - at.y > 1.8 || at.y - t.getY() > 2) continue;
                if (HydroService.hostile(p, t)) { if (met.add(t.getUUID())) hit(t, dir); else if (swell) Casts.move(t, dir.scale(HydroGeometry.SWELL * 1.15).add(0, .04, 0)); }
                else if (HydroService.friend(p, t) && met.add(t.getUUID())) { wash(t); if (HydroMoves.has(p, "hydro_soothing_tide")) { t.heal(HydroMoves.damage(p, 3)); HydroMoves.show(p, Piece.HYDRO_MEND, t.position(), t.position(), t.getBbHeight(), t); } if (!b.potion.isEmpty()) Fishing.dose(p, b, t); }
            }
        }

        private void hit(LivingEntity t, Vec3 dir) {
            // Gathering Way: every one of them makes it hit the next harder.
            double base = swell ? SWELL_BLOW : why == For.DAGGERS ? 2.4 : BLOW, gathers = HydroMoves.has(p, "hydro_gathering_way") ? Math.min(2, 1 + .2 * through) : 1;
            int shots = through == 0 ? Math.min(5, b.shots) : 0;
            HydroService.hit(p, t, HydroMoves.damage(p, base * gathers + shots * 1.5));
            if (shots > 0) b.shots = 0;
            if (why == For.DAGGERS) HydroCombat.ice(p, t);
            if (!b.potion.isEmpty()) Fishing.dose(p, b, t);
            through++;
            Tides.TIDES.glow(p, Tides.SWEPT);
            EvolutionTrials.advance(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID);
            HydroMoves.show(p, Piece.HYDRO_DASHED, Casts.centre(t), Casts.centre(t).add(dir), t.getBbHeight(), t);
            HydroMoves.sound(p, t.position(), SoundEvents.GENERIC_SPLASH, .7F, 1.2F);
            boolean carry = why == For.LEGS && t == by || why == For.HOME && HydroMoves.has(p, "hydro_all_aboard") && aboard.size() < HydroGeometry.carries(Waters.size(p));
            if (carry && !Casts.boss(t)) { aboard.add(t); HydroMoves.after(p, 1, () -> carry(t)); }
            else Casts.move(t, dir.scale(swell ? .6 : .5).add(0, .36, 0));
        }
        /** Brought along with it, to where it is going. */
        private void carry(LivingEntity t) {
            Casts.start(new HydroMoves.Flow(p, null) {
                @Override protected boolean tick() {
                    if (!t.isAlive() || Trip.this.over() && age > 2 || age > 60) { if (t.isAlive()) Casts.move(t, new Vec3(0, .1, 0)); return false; }
                    Vec3 way = Trip.this.b.at.subtract(t.position());
                    // Put down in front of them, not on them.
                    if (t.position().subtract(p.position()).horizontalDistance() < 2) { Casts.move(t, Vec3.ZERO); return false; }
                    Casts.move(t, way.length() > 3 ? way.scale(.5) : way.scale(.7).add(0, .06, 0));
                    return true;
                }
            });
        }

        @Override void settle() {
            if (lost) { Waters.home(b); return; }
            Waters.wet(p, road);
            Fishing.home(p, b, this);
            boolean friends = why == For.FRIEND || why == For.MEND, stands = !friends && why != For.FOLLOW && through >= 5 && HydroMoves.has(p, "hydro_tsunami_heart");
            if (friends) {
                if (!(to.isAlive() && b.at.distanceToSqr(to.position()) < 9)) { Waters.lie(b, b.at); return; }
                wash(to);
                HydroMoves.sound(p, to.position(), SoundEvents.PLAYER_SPLASH, 1, 1.3F);
                if (why == For.MEND) { Waters.guest(b, to); HydroNodes.mend(p, to); } else Waters.lie(b, to.position());
                return;
            }
            if (front < length && b.at.distanceToSqr(p.position()) > 4 || overshoots) { Waters.lie(b, b.at); if (!stands) return; }
            else {
                Waters.home(b);
                HydroMoves.show(p, Piece.HYDRO_CAUGHT, p.position(), p.position().add(HydroMoves.level(p)), HydroMoves.look(p, 1), p);
                HydroMoves.sound(p, p.position(), SoundEvents.GENERIC_SPLASH, .7F, 1.4F);
                if (why == For.UNDER) lift(p);
                else if (why != For.FOLLOW && why != For.DAGGERS) HydroMoves.pose(p, ArmPose.WATER_CATCH, 14);
            }
            // Tsunami Heart: it doesn't lie down. It stands up behind them as tall as a house, and goes back.
            if (stands) {
                Vec3 back = road.getFirst().subtract(p.position()).multiply(1, 0, 1), dir = back.lengthSqr() < 1 ? HydroMoves.level(p) : back.normalize();
                HydroMoves.after(p, 6, () -> {
                    Waters.stopWork(b);
                    CameraShakePayload.sendAround(level, p.position(), 24, .3F, 14);
                    // With their back to a wall it stands up where they are.
                    Vec3 behind = p.position().subtract(dir.scale(3));
                    boolean room = HydroService.exposed(p, p.getEyePosition(), behind.add(0, 1, 0)) && HydroGeometry.ground(level, behind.add(0, .3, 0), 2, 4) != null;
                    Swells.roll(p, b, room ? behind : p.position(), dir, 22, 2, 9);
                });
            }
        }
    }

    /** A friend it goes over: fire, poison, the lot. */
    static void wash(LivingEntity t) {
        t.clearFire();
        for (MobEffectInstance effect : List.copyOf(t.getActiveEffects())) if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) t.removeEffect(effect.getEffect());
    }
}
