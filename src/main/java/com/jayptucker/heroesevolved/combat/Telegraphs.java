package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Where a hit that hurts the players' side is about to land: one question in one place (December 20, 2026, for Peter's
 * ally AI, who steps out of them). Every telegraphed area hit fixes its spot when its windup starts (AGENTS.md), and the
 * code that fixes it adds it here with the same numbers its drawing and its landing use: a circle, a lane, or the move's
 * own test of a spot ({@link #area}). Fed by gifted mobs' marks and bursts ({@code gifted/GiftedMob}), Sylar's marks
 * ({@code story/sylar/SylarMoves}), the Wither's ({@code wither/WitherMoves.warn}) and both End fights' ({@code endgame/SealFight},
 * {@code endgame/InheritanceMoves}). A warning lasts until its hit lands; nothing is saved.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Telegraphs {
    /** Spots this far apart are tried when looking for somewhere a warning doesn't reach. */
    public static final double STEP = 1.5;
    /** A spot is only counted outside a warning with this much room to spare. */
    public static final double MARGIN = .8;
    /** Warnings reach this far above and below their spot (a hit on the floor still catches a player mid-jump). */
    static final double HEIGHT = 3;

    /** One warning: where, its test of a spot (with room to spare), and the game tick it lands on. */
    public record Warning(ResourceKey<Level> world, Vec3 at, double reach, Margined hits, long lands) {
        public boolean covers(Vec3 spot, double margin) { return hits.test(spot, margin); }
    }

    /** A test of a spot with {@code margin} blocks to spare. */
    @FunctionalInterface
    public interface Margined { boolean test(Vec3 spot, double margin); }

    private static final List<Warning> ACTIVE = new ArrayList<>();

    private Telegraphs() {}

    /** A hit landing on everything within {@code radius} of {@code at}, {@code ticks} from now. */
    public static void circle(ServerLevel level, Vec3 at, double radius, int ticks) {
        if (radius <= 0) return;
        add(level, at, radius, (spot, m) -> Math.abs(spot.y - at.y) < HEIGHT && spot.subtract(at).horizontalDistanceSqr() < sq(radius + m), ticks);
    }

    /** A hit landing on everything within {@code halfWidth} of the line from {@code a} to {@code b}, {@code ticks} from now. */
    public static void lane(ServerLevel level, Vec3 a, Vec3 b, double halfWidth, int ticks) {
        if (halfWidth <= 0) return;
        Vec3 mid = a.add(b).scale(.5);
        add(level, mid, a.distanceTo(b) / 2 + halfWidth, (spot, m) -> flatDistance(a, b, spot) < halfWidth + m
                && spot.y > Math.min(a.y, b.y) - HEIGHT && spot.y < Math.max(a.y, b.y) + HEIGHT, ticks);
    }

    /** A hit of any other shape near {@code at} (within {@code reach}): {@code hits} is the move's own test of a spot. */
    public static void area(ServerLevel level, Vec3 at, double reach, Predicate<Vec3> hits, int ticks) {
        add(level, at, reach, (spot, m) -> hits.test(spot), ticks);
    }

    private static void add(ServerLevel level, Vec3 at, double reach, Margined hits, int ticks) {
        long now = level.getGameTime();
        ACTIVE.removeIf(w -> w.lands < now);
        ACTIVE.add(new Warning(level.dimension(), at, reach, hits, now + Math.max(1, ticks)));
    }

    /** The warning about to land soonest on {@code e} where it stands (with {@link #MARGIN} to spare), or null. */
    public static @Nullable Warning over(Entity e) {
        return over(e.level(), e.position(), MARGIN);
    }

    /** The warning about to land soonest on {@code spot}, or null. */
    public static @Nullable Warning over(Level level, Vec3 spot, double margin) {
        if (ACTIVE.isEmpty()) return null;
        long now = level.getGameTime();
        Warning soonest = null;
        for (Warning w : ACTIVE)
            if (w.lands >= now && w.world == level.dimension() && spot.distanceToSqr(w.at) < sq(w.reach + margin + HEIGHT)
                    && w.covers(spot, margin) && (soonest == null || w.lands < soonest.lands)) soonest = w;
        return soonest;
    }

    /** Whether no warning covers {@code spot}. */
    public static boolean clear(Level level, Vec3 spot) { return over(level, spot, MARGIN) == null; }

    /**
     * The nearest spot within {@code reach} of {@code mob} that no warning covers and it could stand on (room for its
     * body, ground under it, not much higher or lower), or null if there is none. {@code prefer} breaks a near tie: a
     * spot nearer it wins (the foe it wants to stay in reach of).
     */
    public static @Nullable Vec3 refuge(Mob mob, double reach, @Nullable Vec3 prefer) {
        Level level = mob.level();
        Vec3 from = mob.position();
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (double r = STEP; r <= reach + 1e-6; r += STEP) {
            int around = Math.max(8, (int) Math.round(r * 5));
            for (int i = 0; i < around; i++) {
                double angle = Math.PI * 2 * i / around;
                Vec3 spot = footing(mob, from.add(Math.cos(angle) * r, 0, Math.sin(angle) * r));
                if (spot == null || !clear(level, spot)) continue;
                double score = r * r + (prefer == null ? 0 : .15 * spot.distanceToSqr(prefer));
                if (score < bestScore) { bestScore = score; best = spot; }
            }
            if (best != null) return best;
        }
        return null;
    }

    /** {@code at} moved to the ground within a block and a half up or down, if the mob's body fits there; else null. */
    public static @Nullable Vec3 footing(Mob mob, Vec3 at) {
        for (double dy : new double[]{0, 1, -1, 1.5, -1.5}) {
            Vec3 spot = new Vec3(at.x, Math.floor(at.y + dy), at.z);
            var box = mob.getBoundingBox().move(spot.subtract(mob.position()));
            if (mob.level().noCollision(mob, box) && !mob.level().noCollision(mob, box.move(0, -.5, 0))) return spot;
        }
        return null;
    }

    /** How many warnings are waiting to land (tests, the console). */
    public static int active(Level level) {
        long now = level.getGameTime();
        int n = 0;
        for (Warning w : ACTIVE) if (w.lands >= now && w.world == level.dimension()) n++;
        return n;
    }

    /** Forgets every warning (tests). */
    public static void clear() { ACTIVE.clear(); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { ACTIVE.clear(); }

    private static double flatDistance(Vec3 a, Vec3 b, Vec3 p) {
        double abx = b.x - a.x, abz = b.z - a.z, len = abx * abx + abz * abz;
        double t = len < 1e-6 ? 0 : Math.clamp(((p.x - a.x) * abx + (p.z - a.z) * abz) / len, 0, 1);
        double dx = p.x - (a.x + abx * t), dz = p.z - (a.z + abz * t);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double sq(double v) { return v * v; }
}
