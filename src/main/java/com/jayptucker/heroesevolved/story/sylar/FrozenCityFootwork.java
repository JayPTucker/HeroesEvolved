package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.time.wayback.WayBackDust;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * What Sylar does between moves in the frozen city: he never stands and waits. He keeps his sword's reach and a little more
 * between you, walks round you with it up, one way and then the other, now and then comes straight at you, gives ground when
 * you crowd him, runs when you do, and goes for anyone who stops to eat, drink or lift a friend. It is Peter's circling
 * (story/companion/CompanionEntity: a side to go round by, changed when a wall stops it) on the boss's side.
 * <p>
 * He walks by his own movement, set each tick, not by pathfinding, so he can go sideways and face you; only a long approach
 * is pathed. A push he is still riding is left alone, so he can be thrown (into a wall: {@code FrozenCityFight.crash}).
 */
final class FrozenCityFootwork {
    private FrozenCityFootwork() {}

    /** The fighter nearest him, or null. */
    static @Nullable ServerPlayer nearest(Fight f) {
        ServerPlayer near = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : f.fighters()) { double d = p.distanceToSqr(f.sylar); if (d < best) { best = d; near = p; } }
        return near;
    }

    /** A new rest: which way round he goes, and whether this time he simply walks at you. */
    static void fresh(Fight f) {
        if (f.level.random.nextInt(3) == 0) f.circling = -f.circling;
        f.stalking = f.level.random.nextInt(10) < 3;
    }

    /** One tick of it, while he rests. */
    static void tick(Fight f, List<ServerPlayer> fighters) {
        if (f.perch != null) { f.sylar.getNavigation().stop(); return; }
        ServerPlayer near = nearest(f);
        double best = near == null ? Double.MAX_VALUE : near.distanceTo(f.sylar);
        ServerPlayer holder = f.holder();
        // On the avenue he wants the holder: he presses toward them (up toward the breach, mostly) whenever nobody stands in
        // his way, to his ground's edge if they are off it.
        if (f.phase == 2 && holder != null && best > 10) {
            Vec3 to = holder.position();
            if (!within(2, to, 0)) { Vec3 edge = edgeToward(2, to); to = new Vec3(edge.x, to.y, edge.z); }
            f.sylar.getNavigation().moveTo(to.x, to.y, to.z, 1.15);
            return;
        }
        if (near == null) return;
        Vec3 v = f.sylar.getDeltaMovement();
        if (Math.hypot(v.x, v.z) > 0.32) return; // thrown: he rides it out
        if (best > RUNS || Math.abs(near.getY() - f.sylar.getY()) > 2.5 || !FrozenCityFight.seen(f.level, f.sylar.getEyePosition(), near.getEyePosition(), f.sylar)) {
            f.sylar.getNavigation().moveTo(near, 1.25);
            return;
        }
        f.sylar.getNavigation().stop();
        FrozenCityBlade.turn(f, near, 18);
        if (f.sylar.horizontalCollision && f.ticks - f.turnedAt > 8) {
            f.circling = -f.circling;
            f.turnedAt = f.ticks;
            if (f.sylar.onGround()) f.sylar.setDeltaMovement(v.x, 0.42, v.z);
        } else if (f.ticks - f.turnedAt > 50 && f.level.random.nextInt(40) == 0) {
            f.circling = -f.circling;
            f.turnedAt = f.ticks;
        }
        Vec3 to = SylarEntity.flat(near.position().subtract(f.sylar.position())), side = new Vec3(-to.z, 0, to.x).scale(f.circling);
        double want = f.stalking ? 3 : KEEPS - (f.phase - 1) * 0.6;
        double in = Math.clamp((best - want) * 0.1, -0.12, f.stalking ? 0.1 : 0.17), round = f.stalking ? 0.035 : 0.1 + 0.015 * f.phase;
        Vec3 step = to.scale(in).add(side.scale(round)), next = f.sylar.position().add(step.scale(8));
        // Off his ground, or into the dust: back toward its middle.
        if (!within(f.phase, next, 2) || WayBackDust.inside(next, 1.5)) {
            if (f.ticks - f.turnedAt > 8) { f.circling = -f.circling; f.turnedAt = f.ticks; }
            step = SylarEntity.flat(anchor(f.phase).subtract(f.sylar.position())).scale(0.14);
        }
        f.sylar.setDeltaMovement(step.x, f.sylar.getDeltaMovement().y, step.z);
        f.sylar.hasImpulse = true;
    }

    /**
     * Someone eating or drinking within his reach: he comes at once ({@link FrozenCityBlade#DRAWN} or
     * {@link FrozenCityBlade#ABOVE}), still telegraphed, and not again for {@link FrozenCityGeometry#GREED_EVERY}.
     */
    static void greed(Fight f, List<ServerPlayer> fighters) {
        if (f.greedy != null && (f.ticks - f.greedAt > 30 || !fighters.contains(f.greedy))) f.greedy = null;
        if (f.ticks - f.greedAt < GREED_EVERY) return;
        for (ServerPlayer p : fighters) {
            if (!p.isUsingItem() || p.getTicksUsingItem() < 6 || p.distanceTo(f.sylar) > LEAP_FAR) continue;
            UseAnim use = p.getUseItem().getUseAnimation();
            if (use != UseAnim.EAT && use != UseAnim.DRINK) continue;
            f.greedy = p;
            f.greedAt = f.ticks;
            f.rest = Math.min(f.rest, 2);
            return;
        }
    }
}
