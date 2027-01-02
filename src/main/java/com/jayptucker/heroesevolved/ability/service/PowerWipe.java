package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.progression.PlayerProgressionData;
import com.jayptucker.heroesevolved.progression.PowerJourney;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Taking a player's power away, in one place. {@link #strip} is the Shanti strain's loss (formula/ShantiService): the
 * power, its tree and class, Power Level and Mastery, and what that power learned. {@link #unmake} goes further (the return
 * from Volume One's Asylum, Trello #257): all of that, every saved tree, and the whole journey (every rank, story and boss point), so the
 * player stands where they did before their first awakening. Belongings are never touched.
 */
public final class PowerWipe {
    private PowerWipe() {}

    /** Takes the power {@code player} holds; returns it, or null if they held none. Frees their claim on it. */
    public static @Nullable ResourceLocation strip(ServerPlayer player) {
        ResourceLocation power = PlayerAbilityService.getData(player).assignedPower().map(Map.Entry::getKey).orElse(null);
        if (power == null) return null;
        MinecraftServer server = player.getServer();
        boolean owner = server != null && PowerOwnershipSavedData.get(server).owner(power).filter(player.getUUID()::equals).isPresent();
        SkillTreeService.reset(player, power, false);
        player.setData(ModDataAttachments.PLAYER_PROGRESSION, PlayerProgressionData.empty());
        player.setData(ModDataAttachments.POWER_JOURNEY, player.getData(ModDataAttachments.POWER_JOURNEY).forget(power.getPath()));
        PlayerAbilityService.removeAssignedAbility(player);
        if (owner) PowerOwnershipSavedData.get(server).release(power);
        SkillTreeService.sync(player);
        return power;
    }

    /** Everything {@link #strip} takes, plus every saved tree and the whole journey. Returns the power they held, or null. */
    public static @Nullable ResourceLocation unmake(ServerPlayer player) {
        ResourceLocation power = strip(player);
        SkillTreeService.resetAll(player, false);
        player.setData(ModDataAttachments.PLAYER_PROGRESSION, PlayerProgressionData.empty());
        player.setData(ModDataAttachments.POWER_JOURNEY, PowerJourney.empty());
        MinecraftServer server = player.getServer();
        if (server != null) PowerOwnershipSavedData.get(server).releaseFor(player.getUUID(), p -> false);
        SkillTreeService.sync(player);
        PlayerPowerSyncService.sync(player);
        return power;
    }
}
