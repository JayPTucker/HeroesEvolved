package com.jayptucker.heroesevolved.compat.mca;

import net.conczin.mca.Config;
import net.conczin.mca.server.ServerInteractionManager;
import net.conczin.mca.server.SpawnQueue;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.conczin.mca.server.world.data.Village;
import net.conczin.mca.server.world.data.VillageManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;

/** MCA's own classes, for tests; only ever reached when MCA is loaded. */
final class McaTestCalls {
    private McaTestCalls() {}

    /** What MCA's {@code /mca-admin convertVanillaVillagers} does to a villager already in the world. */
    static void convert(Villager villager) {
        SpawnQueue.getInstance().convert(villager);
    }

    /** What MCA does over the next {@code ticks} ticks: one new villager each becomes its human. */
    static void arrive(int ticks) {
        for (int i = 0; i < ticks; i++) SpawnQueue.getInstance().tick();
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

    /** What MCA does when one of its people meets at the bell at {@code pos}: the name of the village it has there, or null. */
    static String meetAt(ServerLevel level, BlockPos pos) {
        VillageManager manager = VillageManager.get(level);
        manager.processBuilding(pos);
        return manager.findNearestVillage(pos, 0).map(Village::getName).orElse(null);
    }

    /** What MCA does when a player's blueprint adds the building round {@code inside}: how that went. */
    static String addBuilding(ServerLevel level, BlockPos inside) {
        VillageManager manager = VillageManager.get(level);
        return manager.commitRoomAddition(manager.analyzeBuildingAddition(inside), null).name();
    }

    static void rename(ServerLevel level, BlockPos pos, String name) {
        VillageManager.get(level).findNearestVillage(pos, 0).orElseThrow().setName(name);
    }

    static boolean hasVillage(ServerLevel level, BlockPos pos) {
        return VillageManager.get(level).findNearestVillage(pos, 64).isPresent();
    }

    static void forgetVillages(ServerLevel level, BlockPos pos) {
        VillageManager manager = VillageManager.get(level);
        manager.findNearestVillage(pos, 64).ifPresent(v -> manager.removeVillage(v.getId()));
    }

    /** Has MCA given this player a body of its own (through the destiny screen or its editor)? */
    static boolean customized(ServerPlayer player) {
        return PlayerSaveData.get(player).isEntityDataSet();
    }
}
