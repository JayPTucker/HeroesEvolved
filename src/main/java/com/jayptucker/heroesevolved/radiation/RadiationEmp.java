package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.grid.GridDisruption;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What a pulse does to anything with a wire in it. Redstone goes dead for as long as it lasts; through {@link GridDisruption} the same
 * field drains and stops Forge Energy machines and seizes Create's shafts. Nothing is replaced and no block entity loses data.
 */
public final class RadiationEmp {
    private RadiationEmp() {}
    public static boolean jammed(ServerLevel level, BlockPos pos) { return GridDisruption.jammed(level, pos); }
    static GridDisruption.Pulse pulse(ServerPlayer player, Vec3 at, int radius, int ticks) { return GridDisruption.emp(player, player.serverLevel(), BlockPos.containing(at), radius, ticks); }
    public static void clear() { GridDisruption.clear(); }
}
