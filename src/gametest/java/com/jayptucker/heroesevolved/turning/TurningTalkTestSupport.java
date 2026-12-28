package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** For the tests of other packages: what Theresa says, and what Guynorman's own street says of him. */
public final class TurningTalkTestSupport {
    private TurningTalkTestSupport() {}

    public static Dialogue.Script theresa(ServerPlayer p) { return Theresa.script(p); }
    public static String nextDoor(MinecraftServer server) { return Neighbour.nextDoor(server); }
}
