package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** For other packages' tests: someone already on their feet in the new world. */
public final class NewWorldTestHelp {
    private NewWorldTestHelp() {}

    /** {@code p} has crossed and landed, and stands at {@code at} in the new world (its ground generated). */
    public static void land(ServerPlayer p, BlockPos at) {
        ServerLevel world = NewWorld.world(p.getServer());
        Crossing.cross(p, "admin", GameType.SURVIVAL, false);
        Landfall.end(p);
        world.getChunk(at);
        NewWorldData.get(p.getServer()).landed(p.getUUID(), at, world.getGameTime());
        var ground = NewWorld.ground(world, at);
        p.teleportTo(world, at.getX() + .5, ground.y, at.getZ() + .5, 0, 0);
        // (A fake player's connection never moves it.)
        p.setPos(at.getX() + .5, ground.y, at.getZ() + .5);
    }
}
