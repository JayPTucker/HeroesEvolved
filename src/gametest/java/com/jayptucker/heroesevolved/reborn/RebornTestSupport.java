package com.jayptucker.heroesevolved.reborn;

import net.minecraft.server.MinecraftServer;

/** For the tests of other packages: Volume Two's story switched off, as in a world without its first town, or put somewhere in it. */
public final class RebornTestSupport {
    private RebornTestSupport() {}
    /** Whether it was off before. */
    public static boolean off(MinecraftServer server, boolean off) {
        RebornData data = RebornData.get(server);
        boolean was = data.off;
        data.off = off;
        return was;
    }
    /** The story stands at {@code beat}, and nothing it does on the way there is done. */
    public static Beat beat(MinecraftServer server, Beat beat) {
        RebornData data = RebornData.get(server);
        Beat was = data.beat;
        data.beat = beat;
        return was;
    }
}
