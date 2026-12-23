package com.jayptucker.heroesevolved.endportal;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** For tests elsewhere: as if {@code p} had given one of the offerings that opened the End. */
public final class PortalPactLink {
    private PortalPactLink() {}
    public static void opened(MinecraftServer server, ServerPlayer p) { PortalPact.get(server).opened(Map.of(p.getUUID(), p.getGameProfile().getName())); }
}
