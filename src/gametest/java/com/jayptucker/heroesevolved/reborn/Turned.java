package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/**
 * The masts as a story test finds them. The console, sent past the night at the third mast, turns all three, and going back
 * to an earlier beat doesn't undo that: a test that leaves them so has the next one's Noonday under a dome.
 */
record Turned(List<BlockPos> masts, boolean plan) {
    static Turned now(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        return new Turned(List.copyOf(data.masts), data.plan);
    }

    void back(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        data.masts.clear();
        data.masts.addAll(masts);
        data.plan = plan;
    }
}
