package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * What a creature does about a lie it believes: it keeps away from anything with teeth, backing off with its eyes on it, by
 * its own feet and its own path finder. Two lies leave it only the ground between them. With nowhere left to go it is
 * cornered: at an edge it steps back once too often, and against a wall it gets brave after a second and a half and strikes
 * the nearest lie, and finds out. It also goes where a lie calls it (a painted door, an oasis, a voice).
 *
 * <p>Added to a creature the first time it sees a lie, above everything else it does, and taken away again when there is
 * nothing left to fear.
 */
final class GiveGround extends Goal {
    private static final Map<UUID, GiveGround> ALL = new HashMap<>();
    /** Above floating, and everything vanilla or another mod gave it. */
    private static final int PRIORITY = -3;

    private final PathfinderMob mob;
    private Lie worst, calls;
    private Vec3 to;
    private int cornered, think, idle;
    private long brave = -1, settled = -1;
    private boolean edge;

    private GiveGround(PathfinderMob mob) { this.mob = mob; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }

    /** {@code t} has seen a lie: from now on it minds them. */
    static void minds(LivingEntity t) {
        if (!(t instanceof PathfinderMob mob) || Casts.boss(t)) return;
        GiveGround g = ALL.get(t.getUUID());
        if (g != null && g.mob == mob) { g.idle = 0; return; }
        g = new GiveGround(mob);
        ALL.put(t.getUUID(), g);
        mob.goalSelector.addGoal(PRIORITY, g);
    }
    static GiveGround of(LivingEntity t) { GiveGround g = ALL.get(t.getUUID()); return g != null && g.mob == t ? g : null; }
    static boolean brave(LivingEntity t) { GiveGround g = of(t); return g != null && t.level().getGameTime() < g.brave; }
    static boolean cornered(LivingEntity t) { GiveGround g = of(t); return g != null && g.cornered > 0; }
    /** It has found one out: it stands there a moment before it thinks of anything else. */
    static void settle(LivingEntity t) { GiveGround g = of(t); if (g != null) { g.cornered = 0; g.brave = -1; g.settled = t.level().getGameTime() + BALANCE; } }
    /** Something has gone up or come down near it: whatever it was walking to may be another way now. */
    static void repath(Lie l) { for (GiveGround g : ALL.values()) if (g.mob.level() == l.level && l.watchers.contains(g.mob) && l.picture != null) g.mob.getNavigation().recomputePath(); }

    static void tick(MinecraftServer server) {
        for (Iterator<GiveGround> it = ALL.values().iterator(); it.hasNext(); ) {
            GiveGround g = it.next();
            if (!g.mob.isAlive() || g.mob.isRemoved() || g.idle++ > 60) { g.mob.goalSelector.removeGoal(g); it.remove(); }
        }
    }
    static void clear() { ALL.clear(); }

    // ---- The goal

    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public boolean canUse() { return look(); }
    @Override public boolean canContinueToUse() { return look(); }
    @Override public void stop() { to = null; cornered = 0; mob.getNavigation().stop(); }

    /** What there is to be afraid of from here, or to go to. */
    private boolean look() {
        long now = mob.level().getGameTime();
        if (now < settled || now < brave || Captives.bound(mob)) return now < brave && worst != null && !worst.ended();
        Lie was = worst;
        worst = null; calls = null;
        double least = 1e9;
        for (Lie l : Lies.in(mob.level())) {
            if (l.isTrue() && l.shape.keep <= 0 || !Belief.believes(mob, l)) continue;
            double far = flat(l.at, mob.position());
            if (l.shape == Shape.DOOR || l.shape == Shape.OASIS) { if (calls == null) calls = l; continue; }
            if (l.shape == Shape.LAVA) { calls = l; continue; }
            double in = far - Lies.keep(l);
            // A little further than it needs, so it doesn't step in and out.
            if (l.shape.keep > 0 && in < (was == l ? 1.2 : 0) && in < least) { least = in; worst = l; }
        }
        return worst != null || calls != null;
    }

    @Override public void tick() {
        long now = mob.level().getGameTime();
        idle = 0;
        if (now < brave) { strike(); return; }
        if (worst == null) { call(); return; }
        mob.getLookControl().setLookAt(worst.at.x, worst.at.y + Math.min(3, worst.high() * .7), worst.at.z);
        if (mob.isUsingItem()) mob.stopUsingItem();
        if (--think <= 0 || to == null || mob.getNavigation().isDone()) {
            think = 8;
            to = away();
            MirageNodes.backs(worst, mob, to);
        }
        if (to != null) {
            cornered = Math.max(0, cornered - 2);
            go(to, 1.15 + (worst.shape == Shape.GIANT ? .25 : 0));
            return;
        }
        // Nowhere left.
        mob.getNavigation().stop();
        cornered++;
        if (edge && cornered >= OVER_THE_EDGE) {
            // It never looks behind it.
            Vec3 back = back();
            mob.getMoveControl().setWantedPosition(mob.getX() + back.x * 2, mob.getY(), mob.getZ() + back.z * 2, 1.1);
            return;
        }
        if (cornered >= CORNERED) { brave = now + 40; cornered = 0; }
    }

    /** It strikes the nearest thing that frightens it, and there is nothing there. */
    private void strike() {
        Lie l = worst;
        if (l == null || l.ended()) { brave = -1; return; }
        mob.getLookControl().setLookAt(l.at.x, l.at.y + 1, l.at.z);
        if (l.distance(mob.position().add(0, .8, 0)) > 1.8 + mob.getBbWidth() * .5) { go(l.at, 1.3); return; }
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        brave = -1;
        l.hand(mob);
    }

    private void go(Vec3 at, double speed) {
        mob.getNavigation().moveTo(at.x, at.y, at.z, speed);
        // One with a mind of its own (a piglin, a hoglin) is told the same thing its own way.
        if (mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED)) mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, (float) speed, 0));
    }

    /** The way straight back from everything it believes, near things counting for more. */
    private Vec3 back() {
        Vec3 sum = Vec3.ZERO;
        for (Lie l : Lies.in(mob.level())) {
            if (l.shape.keep <= 0 || !Belief.believes(mob, l)) continue;
            Vec3 d = mob.position().subtract(l.at).multiply(1, 0, 1);
            double far = Math.max(.4, d.length()), keep = Lies.keep(l) + 2;
            if (far < keep) sum = sum.add(d.scale(1 / far / far));
        }
        return sum.lengthSqr() < 1e-4 ? mob.getLookAngle().multiply(-1, 0, -1).normalize() : sum.normalize();
    }

    /** Somewhere further from all of them that it can walk to, or null: cornered, and {@link #edge} says whether by a drop. */
    private Vec3 away() {
        Vec3 back = back();
        double here = room(mob.position());
        edge = false;
        Vec3 best = null; double most = here + .8;
        for (int turn : new int[]{0, 30, -30, 60, -60, 95, -95}) {
            double a = Math.toRadians(turn), x = back.x * Math.cos(a) - back.z * Math.sin(a), z = back.x * Math.sin(a) + back.z * Math.cos(a);
            for (double far : new double[]{5, 3, 1.8}) {
                Vec3 at = stand(mob.getX() + x * far, mob.getY(), mob.getZ() + z * far);
                if (at == null) { if (Math.abs(turn) <= 30 && far < 2 && drop(mob.getX() + x * 1.4, mob.getZ() + z * 1.4)) edge = true; continue; }
                double room = room(at) - Math.abs(turn) * .008;
                if (room <= most) continue;
                Path path = mob.getNavigation().createPath(BlockPos.containing(at), 0);
                if (path == null || !path.canReach() || path.getNodeCount() > far * 3 + 6) continue;
                most = room; best = at;
                break;
            }
        }
        return best;
    }
    /** How far a place is inside, or outside, what they would keep from. */
    private double room(Vec3 at) {
        double least = 1e9;
        for (Lie l : Lies.in(mob.level())) if (l.shape.keep > 0 && Belief.believes(mob, l)) least = Math.min(least, flat(l.at, at) - Lies.keep(l));
        return least;
    }
    /** Ground to stand on within a step or two of a height, or null. */
    private Vec3 stand(double x, double y, double z) {
        Level level = mob.level();
        for (int d : new int[]{0, -1, 1, -2}) {
            BlockPos at = BlockPos.containing(x, y + d + .2, z);
            if (!level.isLoaded(at)) return null;
            if (!level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty() && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
                return new Vec3(x, at.getY(), z);
        }
        return null;
    }
    private boolean drop(double x, double z) {
        for (int d = 0; d < 3; d++) { BlockPos at = BlockPos.containing(x, mob.getY() - d - .1, z); if (!mob.level().getBlockState(at).getCollisionShape(mob.level(), at).isEmpty()) return false; }
        return mob.level().getBlockState(BlockPos.containing(x, mob.getY() + .5, z)).getCollisionShape(mob.level(), BlockPos.containing(x, mob.getY() + .5, z)).isEmpty();
    }

    // ---- Where it is called

    private void call() {
        if (calls == null || calls.ended()) return;
        switch (calls.shape) {
            case DOOR -> {
                if (mob.getTarget() != calls.p && !(calls.watchers.contains(mob))) return;
                mob.getLookControl().setLookAt(calls.at.x, calls.at.y + 1, calls.at.z);
                go(calls.at, 1.35);
                if (flat(mob.position(), calls.at) < .9 + mob.getBbWidth() * .5) { mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND); Lie door = calls; calls = null; Truths.bumps(door, mob); }
            }
            case OASIS -> {
                mob.setTarget(null);
                mob.getLookControl().setLookAt(calls.at.x, calls.at.y, calls.at.z);
                Vec3 out = mob.position().subtract(calls.at).multiply(1, 0, 1);
                if (out.length() > 3.6) go(calls.at.add(out.normalize().scale(3)), 1); else mob.getNavigation().stop();
            }
            case LAVA -> FloorIsLava.scramble(calls, mob);
            default -> {}
        }
    }
    static ServerPlayer owner(LivingEntity t) { GiveGround g = of(t); return g == null || g.worst == null ? null : g.worst.p; }
}
