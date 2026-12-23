package com.jayptucker.heroesevolved.story.companion;

import net.minecraft.server.MinecraftServer;

/** For previews: a world whose Peter went into the black hole, without playing the End. */
public final class PeterStage {
    private PeterStage() {}
    public static void crossed(MinecraftServer server) { PeterData.get(server).cross(); }
}
