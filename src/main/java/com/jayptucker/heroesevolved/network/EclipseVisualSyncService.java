package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sends both skies' Eclipses ({@link EclipseSky}) to connected players. */
public final class EclipseVisualSyncService {
    private EclipseVisualSyncService() {
    }

    public static void syncToAll(MinecraftServer server) {
        for (EclipseSky sky : EclipseSky.values()) {
            EclipseStatePayload payload = payload(server, sky);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void syncToPlayer(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server != null) for (EclipseSky sky : EclipseSky.values()) PacketDistributor.sendToPlayer(player, payload(server, sky));
    }

    private static EclipseStatePayload payload(MinecraftServer server, EclipseSky sky) {
        EclipseSavedData data = EclipseSavedData.get(server, sky);
        return EclipseStatePayload.of(sky, data.timeline(), EclipseCalendar.intervalDays(), data.anchorDay());
    }
}
