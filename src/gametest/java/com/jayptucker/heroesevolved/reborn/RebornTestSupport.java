package com.jayptucker.heroesevolved.reborn;

import net.minecraft.server.MinecraftServer;

/** For the tests of other packages: Volume Two's story switched off, as in a world without its first town. */
public final class RebornTestSupport {
    private RebornTestSupport() {}
    /** Whether it was off before. */
    public static boolean off(MinecraftServer server, boolean off) {
        RebornData data = RebornData.get(server);
        boolean was = data.off;
        data.off = off;
        return was;
    }
}
