package com.jayptucker.heroesevolved.nights;

import net.minecraft.server.level.ServerLevel;

/** For the tests of other packages: whether the Endborn's first visit may come. */
public final class NightsTestSupport {
    private NightsTestSupport() {}
    public static boolean due(ServerLevel world) { return Nights.due(world); }
}
