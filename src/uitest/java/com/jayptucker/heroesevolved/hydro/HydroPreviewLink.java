package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the previews need of Hydrokinesis's own package: the water already lying somewhere, a whale of it, and High Tide in and out. */
public final class HydroPreviewLink {
    private HydroPreviewLink() {}

    /** A pool under the turf fifteen blocks off, so their water is its usual size and no shot shows why. */
    public static void reset(ServerPlayer p) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            p.serverLevel().setBlockAndUpdate(net.minecraft.core.BlockPos.containing(p.getX() + 15 + x, -62, p.getZ() - 14 + z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        HydroService.forget(p); HydroNodes.resetSpirit(p);
    }
    public static void ready(ServerPlayer p) { Tides.TIDES.glow(p, 1); }
    /** Lying there, since a while ago. */
    public static void lay(ServerPlayer p, Vec3 at) { Waters.Body b = Waters.pick(p); Waters.set(b, Waters.Shape.LYING, at, at, 0, List.of()); }
    public static void lay(ServerPlayer p, int which, Vec3 at) { Waters.set(Waters.of(p).get(which), Waters.Shape.LYING, at, at, 0, List.of()); }
    public static void tide(ServerPlayer p) { if (!Tides.TIDES.surging(p)) Tides.TIDES.surge(p, true); }
    public static void ebb(ServerPlayer p) { tide(p); Tides.TIDES.endSurge(p); }
    public static void freeze(ServerPlayer p) { for (Waters.Body b : Waters.of(p)) Waters.freeze(b, HydroGeometry.HOLD_THAT); }
    public static void shocked(ServerPlayer p) { Undertows.shocked(p, Waters.pick(p).at, 4); }
    public static boolean press(ServerPlayer p, HydroMoves.Move move, Press how) { Press.down(p, move.key); return HydroMoves.press(p, move, how); }
    public static void release(ServerPlayer p, HydroMoves.Move move) { HydroMoves.release(p, move); }
}
