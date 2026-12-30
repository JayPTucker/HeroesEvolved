package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the water does while it lies there: trips, mends, holds, takes in shots, and carries a friend's lightning. */
public final class Undertows {
    static final int TIED = 80;
    static final double ROPE = 4;

    private static final class Knot {
        final ServerPlayer p; final LivingEntity t; final Vec3 at; final long until;
        Knot(ServerPlayer p, LivingEntity t, Vec3 at, long until) { this.p = p; this.t = t; this.at = at; this.until = until; }
    }
    private static final List<Knot> KNOTS = new ArrayList<>();
    private static boolean running;

    private Undertows() {}

    /** Every fifth tick for water lying about. */
    static void pool(ServerPlayer p, Waters.Body b, long now) {
        double reach = HydroGeometry.POOL * HydroMoves.wide(p);
        for (LivingEntity t : StyleHits.foes(p, b.at.add(0, .3, 0), reach + .4)) {
            if (Math.abs(t.getY() - b.at.y) > 1.2) continue;
            HydroService.soak(t, 80);
            if (!b.trap) continue;
            // Down they go: feet first, the way they were walking.
            b.trap = false;
            HydroService.hit(p, t, HydroMoves.damage(p, 4));
            Casts.move(t, Swells.flat(t.getDeltaMovement(), t.getLookAngle().multiply(1, 0, 1)).scale(-.35).add(0, .5, 0));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4, false, false, true), p);
            HydroMoves.show(p, Piece.HYDRO_RING, b.at, b.at, HydroMoves.look(p, 1.8), null);
            HydroMoves.sound(p, b.at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1.2F);
        }
        // Sea's Blessing: standing in their own.
        if (now % 20 < 5 && HydroMoves.has(p, "hydro_2_0") && p.position().distanceToSqr(b.at) < reach * reach + 1) bless(p);
        Fishing.lying(p, b, now);
    }
    static void bless(ServerPlayer p) {
        p.heal(1);
        HydroService.cleanse(p);
        HydroMoves.show(p, Piece.HYDRO_MEND, p.position(), p.position(), p.getBbHeight(), p);
    }

    /** The wet way it went: friends run a third faster along it, and foes slip. */
    static void slick(Waters.Wet w) {
        double reach = HydroGeometry.length(w.road()) * .5 + 3;
        Vec3 mid = HydroGeometry.along(w.road(), reach - 3);
        for (LivingEntity t : w.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(mid, mid).inflate(reach, 6, reach))) {
            if (!t.isAlive() || !Waters.onWet(t, w)) continue;
            if (t == w.owner() || com.jayptucker.heroesevolved.team.Allies.allied(w.owner(), t)) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15, 1, true, false));
            else if (HydroService.hostile(w.owner(), t)) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 2, false, false, true), w.owner());
                HydroService.soak(t, 60);
                if (t.onGround() && t.getDeltaMovement().horizontalDistanceSqr() > .002) Casts.move(t, t.getDeltaMovement().multiply(1.8, 0, 1.8).add(0, .05, 0));
            }
        }
    }

    static void knot(ServerPlayer p, LivingEntity t, Vec3 at) {
        if (Casts.boss(t)) return;
        KNOTS.removeIf(k -> k.t == t);
        KNOTS.add(new Knot(p, t, HydroGeometry.ground(p.serverLevel(), at, 1, 8) instanceof Vec3 g ? g : at, Waters.now(p) + TIED));
        HydroMoves.show(p, Piece.HYDRO_KNOT, t.position(), t.position(), t.getBbHeight(), t);
    }
    public static boolean tied(LivingEntity t) { return KNOTS.stream().anyMatch(k -> k.t == t); }

    /** Whether a shot is somebody else's, and not a friend's. */
    static boolean theirs(ServerPlayer p, Projectile shot) {
        return shot.isAlive() && shot.getOwner() != p && !(shot.getOwner() instanceof LivingEntity by && HydroService.friend(p, by));
    }
    /** It sinks in; with Return Current it is kept, and comes home with the water point first. */
    static void sink(ServerPlayer p, Waters.Body b, Projectile shot) {
        HydroMoves.show(p, Piece.HYDRO_SPLASH, shot.position(), shot.position().add(shot.getDeltaMovement()), .6, null);
        HydroMoves.sound(p, shot.position(), SoundEvents.PLAYER_SPLASH, .6F, 1.5F);
        if (HydroMoves.has(p, "hydro_return_current")) b.shots = Math.min(5, b.shots + 1);
        shot.discard();
    }

    /** Live Wire: a friend's lightning in it runs to everyone it touches, and all along the way it went. */
    public static void shocked(ServerPlayer by, Vec3 at, float damage) {
        if (running) return;
        Waters.Body b = Waters.near(by.serverLevel(), at, 2.4);
        if (b == null || b.owner != by && !com.jayptucker.heroesevolved.team.Allies.allied(by, b.owner)) return;
        running = true;
        try {
            Set<LivingEntity> all = new HashSet<>(StyleHits.foes(by, b.at.add(0, .5, 0), HydroGeometry.POOL * HydroMoves.wide(b.owner) + 1));
            for (Waters.Wet w : Waters.WETS) if (w.owner() == b.owner && w.level() == by.level())
                for (LivingEntity t : StyleHits.foes(by, HydroGeometry.along(w.road(), HydroGeometry.length(w.road()) * .5), HydroGeometry.length(w.road()) * .5 + 2)) if (Waters.onWet(t, w)) all.add(t);
            for (LivingEntity t : all) {
                HydroMoves.show(by, Piece.HYDRO_LIVE, b.at.add(0, .3, 0), Casts.centre(t), 1, t);
                com.jayptucker.heroesevolved.electro.ElectroService.shock(by, t, damage * .6F);
            }
        } finally { running = false; }
    }

    static void tick(MinecraftServer server) {
        for (Knot k : List.copyOf(KNOTS)) {
            if (!k.t.isAlive() || k.p.isRemoved() || Waters.now(k.p) > k.until || k.t.level() != k.p.level()) { KNOTS.remove(k); continue; }
            Vec3 in = k.at.subtract(k.t.position());
            if (in.horizontalDistance() > ROPE) Casts.move(k.t, in.multiply(1, 0, 1).normalize().scale(.45).add(0, .04, 0));
            if ((k.until - Waters.now(k.p)) % 10 == 0) HydroMoves.show(k.p, Piece.HYDRO_ROPE, k.at, Casts.centre(k.t), 1, k.t);
        }
    }
    static void forget(ServerPlayer p) { KNOTS.removeIf(k -> k.p == p); }
    static void clear() { KNOTS.clear(); }
}
