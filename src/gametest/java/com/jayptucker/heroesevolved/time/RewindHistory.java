package com.jayptucker.heroesevolved.time;

import net.minecraft.server.level.ServerPlayer;

/** For tests of other packages: fifteen seconds of a time user's history, as Rewind keeps it. */
public final class RewindHistory {
    private RewindHistory() {}

    /** A sample fifteen seconds ago, then {@code between}, then a sample a moment ago. */
    public static void record(ServerPlayer p, Runnable between) {
        long now = p.getServer().overworld().getGameTime();
        TimeRewindService.record(p, now - 300);
        between.run();
        TimeRewindService.record(p, now - 5);
    }
}
