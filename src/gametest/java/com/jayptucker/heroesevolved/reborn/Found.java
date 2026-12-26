package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/**
 * What a story test finds in the world, and puts back when it is over, because the story itself never does. The console, sent
 * past the night at the third mast, turns all three masts, and going back to an earlier beat doesn't undo that: the next test's
 * Noonday had a dome over it. And past his quiet nights Guynorman's lab is broken up as soon as it is loaded: the next test's
 * story has forgotten that, and four of his lamps are gone.
 */
record Found(List<BlockPos> masts, boolean plan) {
    static Found now(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        return new Found(List.copyOf(data.masts), data.plan);
    }

    /** Call it while the test's land is still held, and before its story is forgotten. */
    void back(ServerLevel world) {
        TurningData turning = TurningData.get(world.getServer());
        turning.masts.clear();
        turning.masts.addAll(masts);
        turning.plan = plan;
        RebornData data = RebornData.get(world.getServer());
        if (data.flag(Hammering.GROUND)) LabWreck.set(world, LabWreck.Part.GROUND, false);
        if (data.flag(Hammering.BELOW)) LabWreck.set(world, LabWreck.Part.BELOW, false);
    }
}
