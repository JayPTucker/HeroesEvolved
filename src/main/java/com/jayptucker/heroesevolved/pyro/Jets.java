package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Flame Flight's six presses. The flying itself is {@link PyroFlightService}: this is when the jets light, when they go dark
 * and it is only a glide, and what they leave behind them: a low run's burning ground, and a Contrail that goes up from one end.
 */
final class Jets {
    /** How near the ground a press while flying lands instead of diving, and how long a trail hangs. */
    static final double LANDS = 3;
    static final int HANGS = 120, LOW_RUN = 70, EVERY = 6;

    private record Trail(ServerPlayer owner, ServerLevel level, Vec3 from, Vec3 to, long until) {}
    private static final List<Trail> TRAILS = new ArrayList<>();

    private Jets() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case DODGE -> sideways(p);
            case SPRINT -> {
                PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1.1F, .7F);
                Casts.stop(p, LowRun.class);
                Casts.start(new LowRun(p));
                yield true;
            }
            case SNEAK -> { if (!PyroFlightService.toggle(p, 0)) yield false; PyroFlightService.dark(p, true); yield true; }
            default -> PyroFlightService.toggle(p, 0);
        };
    }

    /** The key while they fly: free, so leaving the sky always is. Near the ground it lands; higher up it is a Meteor Dive. */
    static boolean flying(ServerPlayer p, Press how) {
        switch (how) {
            case SNEAK -> PyroFlightService.dark(p, !PyroFlightService.isDark(p));
            case DODGE -> { sideways(p); Press.spend(p); }
            default -> {
                boolean low = FlightService.ground(p.serverLevel(), p.position(), 0, (int) LANDS) != null;
                if (low || !PyroFlightService.dive(p)) PyroFlightService.stop(p, true);
            }
        }
        return true;
    }

    /** One burst sideways: where they were is on fire. */
    private static boolean sideways(ServerPlayer p) {
        Vec3 right = StyleHits.right(StyleHits.level(p)), was = p.position();
        LivingEntity foe = Press.evaded(p);
        double side = foe != null ? p.position().subtract(foe.position()).dot(right) : p.getDeltaMovement().dot(right);
        Vec3 way = right.scale(side < 0 ? -1 : 1);
        PyroMoves.pose(p, ArmPose.FIRE_STEP, 12);
        PyroMoves.show(p, Piece.PYRO_JET_STEP, was, was.add(way.scale(5)), PyroMoves.hue(p, 1), p);
        PyroMoves.sound(p, was, SoundEvents.BLAZE_SHOOT, 1, 1.2F);
        Casts.launch(p, way.scale(1.35).add(0, PyroFlightService.isFlying(p) ? 0 : .22, 0));
        StyleMotion.cushion(p, 60);
        Vec3 ahead = StyleHits.level(p);
        Dragon.Walls.raise(p, was.subtract(ahead.scale(1.2)), was.add(ahead.scale(1.2)), 60);
        for (LivingEntity t : StyleHits.foes(p, was.add(0, .9, 0), 2.2)) PyroService.burn(p, t, PyroMoves.damage(p, 3), 5);
        return true;
    }

    /** Skimming the ground on the jets: whatever they run over is alight behind them. */
    static final class LowRun extends PyroMoves.Fire {
        private Vec3 was;
        LowRun(ServerPlayer p) { super(p); was = p.position(); PyroMoves.flag(p, PyroMoves.LOW_RUN, true); PyroMoves.pose(p, ArmPose.PYRO_LOWRUN, LOW_RUN); }
        @Override protected boolean tick() {
            if (age > LOW_RUN || p.isInWaterOrBubble() || p.horizontalCollision && age > 6 || p.isShiftKeyDown() || age > 8 && !p.isSprinting() || PyroFlightService.isFlying(p)) return false;
            if (age % 5 == 0 && !OverexertionService.drain(p, 2)) return false;
            Vec3 way = StyleHits.level(p).scale(.82);
            StyleMotion.push(p, new Vec3(way.x, p.onGround() ? .02 : Math.max(-.6, p.getDeltaMovement().y - .02), way.z));
            p.resetFallDistance();
            if (p.position().distanceToSqr(was) > 1.7 * 1.7) { Dragon.Walls.raise(p, was, p.position(), 60); was = p.position(); }
            if (age % 10 == 0) PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_BURN, .8F, .8F);
            return true;
        }
        @Override protected void end() { PyroMoves.flag(p, PyroMoves.LOW_RUN, false); PyroMoves.unpose(p); }
    }

    // ---- Contrail

    /** The jets burned from {@code from} to {@code to}: with Contrail it hangs there. */
    static void trail(ServerPlayer p, Vec3 from, Vec3 to) {
        if (!PyroMoves.has(p, "contrail") || from.distanceToSqr(to) < .5 || from.distanceToSqr(to) > 40 * 40) return;
        TRAILS.add(new Trail(p, p.serverLevel(), from, to, p.serverLevel().getGameTime() + HANGS));
        PyroMoves.show(p, Piece.PYRO_TRAIL, from, to, 1, null);
    }

    /** Fire touches a trail somewhere: it goes up from there, both ways at once. */
    static void touched(ServerPlayer owner, Vec3 at, double radius) { catches(owner, at, at, radius); }
    static void catches(ServerPlayer owner, Vec3 a, Vec3 b, double radius) {
        if (TRAILS.isEmpty()) return;
        List<Trail> mine = TRAILS.stream().filter(t -> t.owner == owner && t.level == owner.level()).toList();
        int lit = -1;
        for (int i = 0; i < mine.size() && lit < 0; i++) for (int k = 0; k <= 4; k++) {
            Vec3 on = mine.get(i).from.lerp(mine.get(i).to, k / 4.0);
            if (nearest(a, b, on).distanceToSqr(on) < radius * radius + .6) { lit = i; break; }
        }
        if (lit < 0) return;
        TRAILS.removeAll(mine);
        for (int i = 0; i < mine.size(); i++) {
            Trail t = mine.get(i);
            PyroMoves.after(owner, 1 + 2 * Math.abs(i - lit), () -> {
                PyroMoves.show(owner, Piece.PYRO_TRAIL, t.from, t.to, PyroMoves.hue(owner, 2), null);
                Vec3 mid = t.from.lerp(t.to, .5);
                PyroMoves.sound(owner, mid, SoundEvents.FIRECHARGE_USE, .8F, 1.1F);
                for (LivingEntity foe : StyleHits.foes(owner, mid, t.from.distanceTo(t.to) * .5 + 2.2))
                    if (nearest(t.from, t.to, Casts.centre(foe)).distanceToSqr(Casts.centre(foe)) < 5) PyroService.burn(owner, foe, PyroMoves.damage(owner, 5), 5);
            });
        }
    }
    static Vec3 nearest(Vec3 a, Vec3 b, Vec3 to) {
        Vec3 line = b.subtract(a);
        double length = line.lengthSqr();
        return length < 1e-4 ? a : a.add(line.scale(Math.clamp(to.subtract(a).dot(line) / length, 0, 1)));
    }

    static void tick(MinecraftServer server) { TRAILS.removeIf(t -> t.level.getGameTime() > t.until || t.owner.isRemoved()); }
    static void forget(ServerPlayer p) { TRAILS.removeIf(t -> t.owner == p); }
    static void clear() { TRAILS.clear(); }
}
