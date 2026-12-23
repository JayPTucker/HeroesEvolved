package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.entropy.Stripped;
import com.jayptucker.heroesevolved.overgrowth.BeforeYouKnowIt;
import com.jayptucker.heroesevolved.shade.HoldThatPose;
import com.jayptucker.heroesevolved.heavyweight.WaitForIt;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * The light catching up: every image on a road sets off together and runs down it to where its runner stopped, through
 * whatever is on the road now. It is a sweep along the road's own points on one clock, sent once, so what the client
 * draws going through a foe is what hits it. Nothing is marked and nothing follows: whoever steps off the road is missed.
 *
 * <p>Each foe is hit once, on the first image to touch it, for all that will go through it (one hit an image would lose all
 * but the first to the hurt timer); the rest shove it along, and the last throws it. The blow comes from where the light
 * comes from, so a shield held toward it stops it.
 */
public final class Arrival extends Casts.Cast {
    /** STOP: home to where they stand. RUN: catches them running. MEET: they run to meet it. LEFT: out of the dark, past red.
     *  ALL: every image leaves the road for one foe. COUNTER: one image, through whoever struck it. */
    public enum Kind { STOP, RUN, MEET, LEFT, ALL, COUNTER }
    /** What one image does to whoever it runs through, before Level. */
    static final double EACH = 1.5;

    private static final class Struck { int left; boolean thrown; long at; }

    final Road road;
    /** Whose light it is: {@code p}, or a friend {@code p} has running (Everybody Run). */
    private final ServerPlayer runner;
    final Kind kind;
    private final double weight, v;
    private final int delay, most;
    private final LivingEntity foe;
    private final List<Road.Image> flying;
    private final Map<UUID, Struck> struck = new HashMap<>();
    private final Set<UUID> pulled = new HashSet<>();
    private final Road.Loop loop;
    /** An Entropy's hand on every image of it, or null. */
    private final Stripped.Load printed;
    /** Ends the moment it has brought enough light to see by (Left Behind). */
    private Runnable met;
    private int home;

    private Arrival(ServerPlayer p, Road road, Kind kind, double weight, int delay, double v, LivingEntity foe) {
        super(p, NewPowers.REDSHIFT);
        this.road = road; runner = road.runner; this.kind = kind; this.weight = weight; this.delay = delay; this.v = v; this.foe = foe;
        flying = new ArrayList<>(road.images);
        most = 2 * images(RedshiftService.level(p));
        loop = kind == Kind.STOP || kind == Kind.LEFT ? road.loop() : null;
        printed = Stripped.sets(runner);
    }

    /** Brings the light down the road {@code p} is on, {@code delay} ticks from now; false with no light out. */
    static Arrival start(ServerPlayer p, Kind kind, double weight, int delay, LivingEntity foe) {
        Road road = Run.road(p);
        if (road == null || road.images.isEmpty()) return null;
        return start(p, Run.take(p), kind, weight, delay, kind == Kind.RUN ? Math.max(LIGHT, Run.speed(p) * 1.7) : LIGHT, foe);
    }
    static Arrival start(ServerPlayer p, Road road, Kind kind, double weight, int delay, double v, LivingEntity foe) {
        if (road.points.size() == 1) road.step(road.runner.position().add(0, .02, 0), road.runner.yBodyRot, 0, 0, true);
        road.dark();
        HoldThatPose.home(road);
        Arrival a = Casts.start(new Arrival(p, road, kind, weight, delay, v, foe));
        road.light(delay, v, kind.ordinal(), foe == null ? -1 : foe.getId());
        RedshiftService.sound(p, road.at(road.images.getFirst().s), RedshiftSounds.COMING, .7F, kind == Kind.LEFT ? .6F : 1);
        if (a.loop != null) RedshiftNodes.find(p, "full_circle");
        return a;
    }

    /** One image alone, from where it stands through {@code foe} to its runner: the blow that struck it, answered. */
    static Arrival counter(ServerPlayer p, Vec3 from, float force, LivingEntity foe, double weight, int delay) {
        Road road = new Road(p);
        Vec3 through = foe == null ? p.position() : new Vec3(foe.getX(), (from.y + p.getY()) / 2, foe.getZ());
        List<Vec3> line = List.of(from, through, p.position());
        double phase = 0;
        for (int i = 0; i + 1 < line.size(); i++) {
            Vec3 a = line.get(i), b = line.get(i + 1);
            int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / .6));
            for (int j = i == 0 ? 0 : 1; j <= n; j++) {
                road.step(a.lerp(b, j / (double) n), RedshiftGeometry.yaw(b.subtract(a)), (float) phase, 1, false);
                phase += stride(a.distanceTo(b) / n);
            }
        }
        if (road.empty()) return null;
        road.leave(road.length(), force);
        return start(p, road, Kind.COUNTER, weight, delay, LIGHT, null);
    }

    Arrival onMet(Runnable then) { met = then; return this; }

    /** Late images on their way home now. */
    static int coming(ServerPlayer p) {
        int n = 0;
        for (Arrival a : Casts.all(Arrival.class)) if (a.p == p) n += a.flying.size();
        return n;
    }

    /** It is already on its way, whatever becomes of who it is late for. */
    @Override protected boolean loose() { return true; }

    /** What an image does, at {@code force}. */
    private double each() { return EACH * NewPowers.grown(RedshiftService.level(p)) * weight; }

    @Override protected boolean tick() {
        // It comes to where they are, not to where they were when it set off.
        if (kind == Kind.STOP || kind == Kind.RUN || kind == Kind.COUNTER) road.step(runner.position(), runner.yBodyRot, 0, 0, false);
        int e = age - delay;
        if (loop != null && e >= -4) pull();
        if (e <= 0) return true;
        return kind == Kind.ALL && foe != null ? leaves(e) : comes(e);
    }

    private boolean comes(int e) {
        double was = go(e - 1, v), now = go(e, v), length = road.length();
        double half = kind == Kind.LEFT && has(p, "on_its_way") ? 4 : 0;
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, road.bounds().inflate(half), t -> Casts.foe(p, t));
        Map<Road.Image, LivingEntity> stopped = stopped(near, was, now, length);
        for (LivingEntity t : near) for (Road.Image i : flying) {
            double a = i.s + was, b = Math.min(length, i.s + now);
            if (a >= length) continue;
            LivingEntity by = stopped.get(i);
            if (by != null && by != t) b = Math.min(b, touch(by.getBoundingBox(), a, b));
            double at = touch(t.getBoundingBox().inflate(half, 0, half), a, b);
            if (at >= 0) through(t, i, at, half);
        }
        if (!stopped.isEmpty()) {
            // It ends there: whoever stands behind them is safe, and none of it comes home.
            flying.removeAll(stopped.keySet()); road.images.removeAll(stopped.keySet());
            for (LivingEntity by : new HashSet<>(stopped.values())) WaitForIt.stopped(by, road.at(Math.max(road.tail(), road.near(by.position(), road.tail(), null) - 2)).add(0, 1, 0));
            road.light(-e, v, kind.ordinal(), foe == null ? -1 : foe.getId());
        }
        BeforeYouKnowIt.light(road, flying, was, now);
        for (Road.Image i : List.copyOf(flying)) {
            double s = Math.min(length, i.s + now);
            boolean here = s >= length;
            if (kind == Kind.LEFT && road.at(s).distanceToSqr(runner.position()) < 2.6) here = true;
            if (!here) continue;
            flying.remove(i);
            if (home++ == 0) { firstHome(); Stripped.home(runner, false); }
            RedshiftService.sound(p, runner.position(), RedshiftSounds.HOME, flying.isEmpty() ? 1 : .45F, flying.isEmpty() ? .7F : 1 + home * .06F);
            if (i.burning) runner.extinguishFire();
            // Whoever goes back to meet their light takes it all from there: the road behind them has no light left on it.
            if (kind == Kind.LEFT && s < length - 1.5) flying.clear();
        }
        if (!flying.isEmpty() && e < 400) return true;
        road.gone();
        return false;
    }
    /** Images that run into a Heavyweight nothing moves on this tick, and into whom. */
    private Map<Road.Image, LivingEntity> stopped(List<LivingEntity> near, double was, double now, double length) {
        Map<Road.Image, LivingEntity> out = new HashMap<>();
        for (LivingEntity t : near) if (WaitForIt.stands(t)) for (Road.Image i : flying) {
            double a = i.s + was, b = Math.min(length, i.s + now);
            if (a >= length) continue;
            double at = touch(t.getBoundingBox(), a, b);
            LivingEntity known = out.get(i);
            if (at >= 0 && (known == null || at < touch(known.getBoundingBox(), a, b))) out.put(i, t);
        }
        return out;
    }
    private void firstHome() { if (met != null) { met.run(); met = null; } }

    /** Where between {@code a} and {@code b} along the light meets {@code box}, or -1. */
    private double touch(AABB box, double a, double b) {
        for (double s = a; s < b + .45; s += .45) if (road.touches(Math.min(s, b), box)) return Math.min(s, b);
        return -1;
    }

    private void through(LivingEntity t, Road.Image by, double at, double half) {
        long now = Reserve.now(p);
        Vec3 way = road.way(at);
        Struck s = struck.get(t.getUUID());
        if (s == null) {
            s = new Struck();
            struck.put(t.getUUID(), s);
            // Everything that will go through them: each image behind this point, once for each time the road goes by them.
            double sum = 0;
            int n = 0;
            for (double c : crossings(t.getBoundingBox().inflate(half, 0, half), at)) for (Road.Image i : flying) if (i.s <= c + .5 && n < most) { sum += i.force; n++; }
            s.left = Math.max(1, n);
            blow(t, Math.max(by.force, sum) * each(), road.at(Math.max(road.tail(), at - 1.5)).add(0, 1, 0));
            RedshiftNodes.arrived(p, t, kind);
        }
        if (s.thrown || s.at == now) return;
        s.at = now;
        if (by.burning) t.igniteForSeconds(4);
        if (printed != null) printed.through(t, way, s.left <= 1);
        Vec3 on = Casts.centre(t);
        show(p, Piece.RS_STRUCK, on, on.add(way), Math.clamp(t.getBbWidth() * .8, .5, 1.8), t, p.getRandom().nextInt(900));
        if (--s.left <= 0) {
            s.thrown = true;
            if (!WaitForIt.stands(t)) Casts.move(t, way.multiply(1, 0, 1).scale(.95 * Math.sqrt(weight)).add(0, .32, 0));
        } else Casts.move(t, way.multiply(1, 0, 1).scale(.16).add(0, t.onGround() ? .06 : 0, 0));
        RedshiftService.sound(p, on, RedshiftSounds.THROUGH, .6F, .9F + p.getRandom().nextFloat() * .2F);
    }
    private List<Double> crossings(AABB box, double from) {
        List<Double> out = new ArrayList<>();
        double in = -1;
        for (double s = road.tail(); s <= road.length() + .5; s += .5) {
            boolean on = road.touches(Math.min(s, road.length()), box);
            if (on && in < 0) in = s;
            if (!on && in >= 0) { if (s >= from) out.add((in + s) / 2); in = -1; }
        }
        if (in >= 0) out.add(road.length());
        if (out.isEmpty()) out.add(from);
        return out;
    }

    /** All on One: every image leaves the road and goes for the one they look at. */
    private boolean leaves(int e) {
        if (!foe.isAlive() || foe.level() != level) { road.gone(); return false; }
        Vec3 to = Casts.centre(foe);
        double gone = go(e, v * 1.35);
        double sum = 0;
        for (Road.Image i : flying) sum += i.force;
        for (Road.Image i : List.copyOf(flying)) {
            Vec3 from = road.at(i.s).add(0, 1, 0);
            if (from.distanceTo(to) > gone + .6) continue;
            flying.remove(i);
            Vec3 way = to.subtract(from).normalize();
            Struck s = struck.get(foe.getUUID());
            if (s == null) {
                struck.put(foe.getUUID(), s = new Struck());
                blow(foe, sum * each(), from);
                RedshiftNodes.arrived(p, foe, kind);
                firstHome();
            }
            show(p, Piece.RS_STRUCK, to, to.add(way), Math.clamp(foe.getBbWidth(), .6, 2), foe, p.getRandom().nextInt(900));
            RedshiftService.sound(p, to, RedshiftSounds.THROUGH, .7F, .9F + home * .04F);
            Casts.move(foe, flying.isEmpty() ? way.multiply(1, 0, 1).scale(1).add(0, .35, 0) : way.multiply(1, 0, 1).scale(.12));
        }
        if (!flying.isEmpty() && e < 200) return true;
        road.gone();
        return false;
    }

    /** Full Circle: everything inside a road that closes on itself is drawn to its middle as the light goes round. */
    private void pull() {
        for (LivingEntity t : StyleHits.foes(p, loop.middle().add(0, 1, 0), loop.radius() + 1)) {
            Vec3 in = loop.middle().subtract(t.position()).multiply(1, 0, 1);
            if (in.length() < .8 || in.length() > loop.radius()) continue;
            Casts.move(t, in.normalize().scale(Math.min(.42, in.length() * .16)).add(0, t.getDeltaMovement().y, 0));
            if (pulled.add(t.getUUID())) show(p, Piece.RS_PULL, t.position(), loop.middle(), 1, t);
        }
    }

    private void blow(LivingEntity t, double damage, Vec3 from) {
        StyleHits.hurt(t, new Light(p, from), (float) damage);
        if (!t.isAlive()) counted(p);
    }

    @Override protected void end() { Stripped.home(runner, true); road.dark(); if (!flying.isEmpty()) road.gone(); }

    /** A player's own blow, that comes from where their light does: a shield turned to them doesn't stop it, one turned to the light does. */
    public static final class Light extends DamageSource {
        private final Vec3 from;
        public Light(ServerPlayer p, Vec3 from) {
            super(p.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.PLAYER_ATTACK), (Entity) p);
            this.from = from;
        }
        @Override public Vec3 getSourcePosition() { return from; }
    }
}
