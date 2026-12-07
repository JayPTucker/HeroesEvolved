package com.jayptucker.heroesevolved.compat.mca;

import net.conczin.mca.Config;
import net.conczin.mca.server.ServerInteractionManager;
import net.conczin.mca.server.SpawnQueue;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;

/** MCA's own classes, for tests; only ever reached when MCA is loaded. */
final class McaTestCalls {
    private McaTestCalls() {}

    /** What MCA's {@code /mca-admin convertVanillaVillagers} does to a villager already in the world. */
    static void convert(Villager villager) {
        SpawnQueue.getInstance().convert(villager);
    }

    /** Every way MCA has to open its destiny screen, move a player's start or nag them to customize: null when all are off. */
    static String startLeftOn() {
        Config config = Config.getInstance();
        if (config.launchIntoDestiny) return "launchIntoDestiny";
        if (config.allowDestinyCommandOnce) return "allowDestinyCommandOnce";
        if (config.allowDestinyCommandMoreThanOnce) return "allowDestinyCommandMoreThanOnce";
        if (config.allowDestinyTeleportation) return "allowDestinyTeleportation";
        if (config.allowFullPlayerEditor) return "allowFullPlayerEditor";
        return null;
    }

    /** Switches MCA's start back on, as a pack's config may have it. */
    static void switchStartOn() {
        Config config = Config.getInstance();
        config.launchIntoDestiny = true;
        config.allowDestinyCommandOnce = true;
        config.allowDestinyTeleportation = true;
        config.allowFullPlayerEditor = true;
    }

    /** What MCA does when a player logs in. */
    static void join(ServerPlayer player) {
        ServerInteractionManager.getInstance().onPlayerJoin(player);
    }

    /** Has MCA given this player a body of its own (through the destiny screen or its editor)? */
    static boolean customized(ServerPlayer player) {
        return PlayerSaveData.get(player).isEntityDataSet();
    }
}
