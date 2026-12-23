package com.jayptucker.heroesevolved.time.wayback;

import net.minecraft.server.level.ServerPlayer;

/** What previews need of the way back's saved data that only its own package can set. */
public final class WayBackPreviewLink {
    private WayBackPreviewLink() {}
    /** {@code p} held that night still, and came home. */
    public static void held(ServerPlayer p) {
        WayBackData.get(p.getServer()).owner(p.getUUID(), p.getGameProfile().getName());
        WayBackData.get(p.getServer()).win();
    }
}
