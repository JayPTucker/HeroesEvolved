package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.FootingPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * The server's half of {@link AirPath}: somebody who says they are on the ground, with none under them. It charges them a
 * stamina a second, tells their client to let go when they can't pay, tells their friends where they have trodden (In your
 * footsteps, Level 10), and vouches for both when the server wonders why anybody is floating.
 */
public final class AirWalk {
    public record Step(BlockPos cell, double y, long at) {}
    private static final class Walk { ServerPlayer p; final List<Step> steps = new ArrayList<>(); long since = -1000, last = -1000; }
    private static final Map<UUID, Walk> WALKS = new HashMap<>();

    private AirWalk() {}

    /** Whether they stand on nothing, and say it's ground. */
    static boolean on(ServerPlayer p) {
        return p.onGround() && !p.isPassenger() && !p.isInWaterOrBubble() && !AirPath.ground(p, 0, 0, .3) && !com.jayptucker.heroesevolved.overgrowth.GrowthSolids.holdsUp(p)
                && p.serverLevel().getEntityCollisions(p, p.getBoundingBox().move(0, -.2, 0)).isEmpty();
    }
    /** Whether a floating player is on a Mirage's way: their own, or a friend's. */
    static boolean held(ServerPlayer p) {
        if (WALKS.isEmpty()) return false;
        Walk own = WALKS.get(p.getUUID());
        if (own != null && own.p == p && p.level().getGameTime() - own.last < 20) return true;
        for (Walk w : WALKS.values()) if (w.p != p && w.p.level() == p.level() && Allies.allied(w.p, p)) for (Step s : w.steps)
            if (Math.abs(s.cell.getX() + .5 - p.getX()) < 1.4 && Math.abs(s.cell.getZ() + .5 - p.getZ()) < 1.4 && p.getY() > s.y - .7 && p.getY() < s.y + 1.6) return true;
        return false;
    }

    /** Whether the ground would go on for them now. */
    static boolean may(ServerPlayer p) { return !p.isSpectator() && !Shimmers.SHIMMERS.spent(p) && com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(p) > 1; }

    static void tick(MinecraftServer server) {
        for (var pool : Shimmers.SHIMMERS.pools()) {
            ServerPlayer p = pool.player;
            if (!p.isAlive() || !wields(p) || !on(p)) continue;
            Walk w = WALKS.computeIfAbsent(p.getUUID(), id -> new Walk());
            long now = p.level().getGameTime();
            if (w.p != p) { w.p = p; w.steps.clear(); }
            if (now - w.last > 10) { w.since = now; sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .35F, .7F); }
            w.last = now;
            Airborne.moved(p);
            flag(p, WALKING, true);
            if (!OverexertionService.drain(p, .05)) { send(p, FootingPayload.stop()); continue; }
            BlockPos cell = new BlockPos(Mth.floor(p.getX()), 0, Mth.floor(p.getZ()));
            Step last = w.steps.isEmpty() ? null : w.steps.getLast();
            if (last == null || !last.cell.equals(cell) || Math.abs(last.y - p.getY()) > .1) {
                w.steps.removeIf(s -> s.cell.equals(cell));
                w.steps.add(new Step(cell, p.getY(), now));
                if (level(p) >= FOOTSTEPS_LEVEL) tell(w);
            } else if (now - last.at >= 20) { w.steps.set(w.steps.size() - 1, new Step(cell, p.getY(), now)); if (level(p) >= FOOTSTEPS_LEVEL) tell(w); }
        }
        for (Walk w : List.copyOf(WALKS.values())) {
            long now = w.p.level().getGameTime();
            w.steps.removeIf(s -> now - s.at > FOOTSTEPS);
            if (now - w.last > 6) flag(w.p, WALKING, false);
            if (now - w.last > FOOTSTEPS + 40) WALKS.remove(w.p.getUUID());
        }
    }
    /** The way they have come, to every friend who can see it. */
    private static void tell(Walk w) {
        FootingPayload steps = new FootingPayload(w.p.getId(), w.steps.stream().map(s -> new Vec3(s.cell.getX(), s.y, s.cell.getZ())).toList(), w.steps.stream().map(s -> (int) (FOOTSTEPS - (w.p.level().getGameTime() - s.at))).toList());
        for (ServerPlayer f : w.p.serverLevel().players()) if (f != w.p && Allies.allied(w.p, f) && f.distanceToSqr(w.p) < 64 * 64) send(f, steps);
    }
    private static void send(ServerPlayer p, FootingPayload payload) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayer(p, payload); } catch (RuntimeException ignored) { /* a game test's player has nobody behind it */ }
    }

    static void forget(ServerPlayer p) { if (WALKS.remove(p.getUUID()) != null) flag(p, WALKING, false); }
    static void clear() { WALKS.clear(); }

    /** For the admin menu and tests: how long since they last stood on nothing. */
    static long since(ServerPlayer p) { Walk w = WALKS.get(p.getUUID()); return w == null ? 1000 : Reserve.now(p) - w.last; }
}
