package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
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

    private SoundBarrier() {}

    /** Called each tick of a flight with where the flyer was last tick and is now. */
    public static void check(ServerPlayer player, Vec3 from, Vec3 to) {
        double speed = to.distanceTo(from);
        if (speed > 30) return; // a teleport, not a flight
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

    public static void forget(ServerPlayer player) { BROKEN.remove(player.getUUID()); }
}
