package com.jayptucker.heroesevolved.story.claire;

import net.minecraft.server.MinecraftServer;

/** For the tests of other packages: Claire's story put at a stage, without its scenes. */
public final class ClaireTestSupport {
    private ClaireTestSupport() {}

    public static void at(MinecraftServer server, ClaireData.Stage stage) {
        ClaireData d = ClaireData.get(server);
        d.reset();
        switch (stage) {
            case NONE -> {}
            case CALLING -> d.schedule(Long.MAX_VALUE / 2, null, "");
            case CAGED -> d.caged(null, null);
            case FREED -> d.freedOffstage();
        }
    }
}
