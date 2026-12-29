package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What the previews need of Superspeed's own package: a run at full pace, somebody in the wake, and the keys by how they were pressed. */
public final class SpeedPreviewLink {
    private SpeedPreviewLink() {}

    public static void reset(ServerPlayer p) {
        SpeedKit.forget(p); SpeedContainment.forget(p); SpeedService.stop(p); Wake.forget(p); Sparks.SPARKS.endSurge(p); Sparks.SPARKS.forget(p);
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        if (Sparks.SPARKS.authorized(p)) Sparks.SPARKS.sync(p, true);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return SpeedMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { SpeedMoves.release(p, move); }
    /** Off at a run; {@code gear} of six, flat out at 0. */
    public static void go(ServerPlayer p, int gear) {
        SpeedService.begin(p);
        if (gear == 0) SpeedService.flat(p, 400);
        else { for (int i = 0; i < 6; i++) SpeedService.changeSpeed(p, -1); for (int i = 1; i < gear; i++) SpeedService.changeSpeed(p, 1); }
    }
    /** In the wake, wherever it is. */
    public static void take(ServerPlayer p, LivingEntity t) { Wake w = Wake.of(p); w.pace = Math.max(w.pace, .9); w.seize(t, false); }
    public static void surge(ServerPlayer p) { Sparks.SPARKS.fill(p); Sparks.SPARKS.surge(p, true); }
    public static int size(ServerPlayer p) { return Wake.size(p); }
}
