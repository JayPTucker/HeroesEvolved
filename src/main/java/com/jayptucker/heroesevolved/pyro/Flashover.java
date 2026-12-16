package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Flashover (Kindler, December 2026; it took Long Fuse's place, now Ember Mine's Rank III reward): every burning foe you
 * can see within {@link PyroGeometry#FLASHOVER_RANGE} flares. Where each stands is fixed and marked at once (an ember
 * thrown from the hand, then a ring of flame), and {@link PyroGeometry#FLASHOVER_WARNING} ticks later each ring bursts:
 * {@link PyroGeometry#flashoverDamage} to everything within {@link PyroGeometry#FLASHOVER_RADIUS} of it, the more the
 * longer that foe had left to burn, and three seconds of burning. A foe caught by two rings takes the larger once. Your
 * armed Ember Mines in sight go off too (their own warning), the Kindler's payoff for everything it set alight.
 *
 * <p>The spots are fixed when the windup starts, so stepping out of a ring beats it. The run keeps its
 * {@code ServerPlayer} and ticks from {@code PyroService.tick}.
 */
public final class Flashover {
    private record Spot(Vec3 at, float damage) {}
    private record Run(ServerPlayer owner, ServerLevel level, List<Spot> spots, boolean blue, long at) {}
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Flashover() {}

    /** The burning foes it would mark now: hostile, alight, in sight within range, nearest first. */
    public static List<LivingEntity> fuel(ServerPlayer p) {
        Vec3 o = p.position();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(o, o).inflate(PyroGeometry.FLASHOVER_RANGE),
                        t -> t.isOnFire() && PyroService.hostile(p, t)
                                && Targeting.reachSqr(t, o) <= PyroGeometry.FLASHOVER_RANGE * PyroGeometry.FLASHOVER_RANGE
                                && p.hasLineOfSight(t))
                .stream().sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(PyroGeometry.FLASHOVER_SPOTS).toList();
    }

    /** One Flashover at a time: the last must burst before the next is marked. */
    public static boolean canUse(ServerPlayer p) { return !RUNS.containsKey(p.getUUID()); }

    static boolean cast(ServerPlayer p, int tier) {
        List<LivingEntity> burning = fuel(p);
        ServerLevel level = p.serverLevel();
        Vec3 hand = PyroGeometry.castingHand(p, 1);
        boolean blue = PyroService.isBlue(p);
        // Touching off a mine is the only thing done before the check, and only when there is one to touch off.
        int mines = PyroService.touchOffMines(p, p.getEyePosition(), PyroGeometry.FLASHOVER_RANGE);
        // Nothing of yours is burning: refused with a word, and nothing is spent.
        if (burning.isEmpty() && mines == 0) {
            p.displayClientMessage(Component.translatable("pyro.heroesevolved.flashover_nothing"), true);
            return false;
        }
        List<Spot> spots = new ArrayList<>();
        for (LivingEntity t : burning) {
            Vec3 at = t.position();
            spots.add(new Spot(at, PyroService.scaled(p, PyroGeometry.flashoverDamage(tier, t.getRemainingFireTicks()))));
            // An ember thrown from the hand to where it stands, and a ring of flame that fills until it bursts.
            // Bound to the caster so the drawing throws it from the hand they see (camera space in first person).
            PyroGeometry.show(level, Piece.PYRO_FLASHOVER, hand, at, PyroGeometry.FLASHOVER_RADIUS, blue, p);
        }
        if (!spots.isEmpty()) {
            spots.sort(Comparator.comparingDouble(s -> -s.damage));
            RUNS.put(p.getUUID(), new Run(p, level, List.copyOf(spots), blue, now(p) + PyroGeometry.FLASHOVER_WARNING));
        }
        ArmPosePayload.show(p, ArmPose.FIRE_SWEEP, (int) PyroMotion.SWEPT + 6);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, .55F);
        PyroService.addHeat(p, Math.min(20, 4 * spots.size() + 2 * mines));
        return true;
    }

    static void tick(long now) {
        if (RUNS.isEmpty()) return;
        for (Run run : List.copyOf(RUNS.values())) {
            if (RUNS.get(run.owner.getUUID()) != run) continue;
            if (!PyroService.canMaintain(run.owner, run.level)) { RUNS.remove(run.owner.getUUID(), run); continue; }
            if (now < run.at) continue;
            RUNS.remove(run.owner.getUUID(), run);
            burst(run);
        }
    }

    private static void burst(Run run) {
        ServerPlayer p = run.owner;
        Set<UUID> struck = new HashSet<>();
        double radius = PyroGeometry.FLASHOVER_RADIUS;
        for (Spot spot : run.spots) {
            if (!run.level.hasChunkAt(net.minecraft.core.BlockPos.containing(spot.at))) continue;
            for (LivingEntity t : PyroService.enemies(p, spot.at, radius + .5)) {
                if (t.position().distanceToSqr(spot.at) > radius * radius && t.getBoundingBox().getCenter().distanceToSqr(spot.at.add(0, .9, 0)) > radius * radius) continue;
                if (!PyroService.visibleFrom(run.level, spot.at, t) || !struck.add(t.getUUID())) continue;
                PyroService.burn(p, t, spot.damage, PyroGeometry.FLASHOVER_BURN);
            }
            PyroGeometry.show(run.level, Piece.PYRO_BURST, spot.at, spot.at, radius, run.blue, null);
            run.level.playSound(null, spot.at.x, spot.at.y, spot.at.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, .9F, .6F);
        }
        CameraShakePayload.sendAround(run.level, run.spots.getFirst().at, 10, .22F, 6);
    }

    /** Whether a Flashover is marked and waiting to burst (tests and the HUD). */
    public static boolean pending(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    static void clear() { RUNS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
