package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Breaking the sound barrier (Trello, November 2026). A flyer who goes faster than {@link #BARRIER} blocks a tick (the
 * two top cruise speeds and every Skyburst) sets off a sonic boom that shatters the glass round them, once each time
 * they cross it: they must slow below {@link #REARM} before the next. It hurts no one.
 */
public final class SoundBarrier {
    /** Blocks a tick, 46 a second. */
    public static final double BARRIER = 2.3;
    public static final double REARM = 1.5;
    public static final double RADIUS = 8;
    private static final int LIMIT = 96;
    /** Flyers above the barrier right now. */
    private static final Set<UUID> BROKEN = new HashSet<>();
    /** Ticks after a barrel roll during which the barrier stays quiet. */
    private static final int ROLL_GRACE = 20;
    /** The last tick each flyer was in a barrel roll. */
    private static final Map<UUID, Long> ROLLED = new HashMap<>();

    private SoundBarrier() {}

    /** Called each tick of a flight with where the flyer was last tick and is now. */
    public static void check(ServerPlayer player, Vec3 from, Vec3 to) {
        double speed = to.distanceTo(from);
        if (speed > 30) return; // a teleport, not a flight
        // A barrel roll (and the second after it) never breaks the barrier: crossing it then counts as already broken,
        // so neither the roll nor coming out of it sets off a boom.
        long now = player.serverLevel().getGameTime();
        if (FlightSkillService.isRolling(player)) ROLLED.put(player.getUUID(), now);
        // An Ultimate that flies the body (Stratosphere) plays its own booms where it means them.
        if (com.jayptucker.heroesevolved.combat.Ultimates.running(player)) ROLLED.put(player.getUUID(), now);
        Long rolled = ROLLED.get(player.getUUID());
        if (rolled != null && now - rolled <= ROLL_GRACE) {
            if (speed > BARRIER) BROKEN.add(player.getUUID());
            return;
        }
        ROLLED.remove(player.getUUID());
        if (speed < REARM) {
            BROKEN.remove(player.getUUID());
            return;
        }
        if (speed > BARRIER && BROKEN.add(player.getUUID())) boom(player, from, to);
    }

    private static void boom(ServerPlayer player, Vec3 from, Vec3 to) {
        var level = player.serverLevel();
        Vec3 center = FlightVisualGeometry.bodyCenter(to);
        level.playSound(null, center.x, center.y, center.z, ModSounds.SKYBURST_BOOM.get(), SoundSource.PLAYERS, 1.1F, .75F);
        FlightService.showRelease(level, center, to.subtract(from).normalize(), 2.4F);
        CameraShakePayload.sendAround(level, center, 48, .45F, 10);
        Elements.shatterGlass(player, level, center, RADIUS, LIMIT);
    }

    public static void forget(ServerPlayer player) {
        BROKEN.remove(player.getUUID());
        ROLLED.remove(player.getUUID());
    }
}
