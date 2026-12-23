package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.ability.data.AbilityProgress;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;
import java.util.Optional;

public final class PlayerAbilityService {
    private PlayerAbilityService() {
    }

    public static PlayerAbilityData getData(ServerPlayer player) {
        Objects.requireNonNull(player, "Player cannot be null.");

        return player.getData(ModDataAttachments.PLAYER_ABILITIES.get());
    }

    public static Optional<AbilityProgress> getAbility(
            ServerPlayer player,
            ResourceLocation abilityId
    ) {
        Objects.requireNonNull(abilityId, "Ability ID cannot be null.");

        return getData(player).ability(abilityId);
    }

    public static boolean assignDormantAbility(
            ServerPlayer player,
            ResourceLocation abilityId
    ) {
        validateRegisteredAbility(abilityId);

        PlayerAbilityData data = getData(player);

        if (data.hasAssignedPower()) {
            return false;
        }

        if (!claim(player, abilityId)) return false;
        saveData(player, data.assignDormant(abilityId));
        settleClaims(player);
        return true;
    }

    /**
     * The Formula's shared awakening: {@code abilityId} lies dormant in {@code player} although someone else owns it. It
     * is recorded beside the owner ({@link PowerOwnershipSavedData#share}), never in their place, and dropped when the
     * power leaves this player. An unowned power is simply claimed.
     */
    public static boolean assignShared(ServerPlayer player, ResourceLocation abilityId) {
        validateRegisteredAbility(abilityId);
        PlayerAbilityData data = getData(player);
        if (data.hasAssignedPower() || com.jayptucker.heroesevolved.newworld.NewWorld.barred(player, abilityId)) return false;
        var ownership = PowerOwnershipSavedData.get(player.getServer());
        if (!ownership.claim(abilityId, player.getUUID())) ownership.share(abilityId, player.getUUID());
        saveData(player, data.assignDormant(abilityId));
        settleClaims(player);
        return true;
    }

    public static boolean grantAbility(
            ServerPlayer player,
            ResourceLocation abilityId
    ) {
        validateRegisteredAbility(abilityId);

        PlayerAbilityData data = getData(player);

        if (data.hasAssignedPower()) {
            return false;
        }

        if (!claim(player, abilityId)) return false;
        saveData(
                player,
                data.assignDormant(abilityId).unlock(abilityId)
        );
        settleClaims(player);

        return true;
    }

    public static boolean unlockAbility(
            ServerPlayer player,
            ResourceLocation abilityId
    ) {
        validateRegisteredAbility(abilityId);

        PlayerAbilityData data = getData(player);
        Optional<AbilityProgress> progress = data.ability(abilityId);

        if (progress.isEmpty() || progress.get().isUnlocked()) {
            return false;
        }

        if (!claim(player, abilityId)) return false;
        saveData(player, data.unlock(abilityId));
        return true;
    }

    public static boolean replaceWithAbility(
            ServerPlayer player,
            ResourceLocation abilityId
    ) {
        validateRegisteredAbility(abilityId);

        PlayerAbilityData data = getData(player);

        if (data.hasAbility(abilityId)
                && data.ability(abilityId)
                .map(AbilityProgress::isUnlocked)
                .orElse(false)) {
            return false;
        }

        // Replacing a power must clean up its runtime state first. Flight,
        // for example, grants a temporary flying permission that must never
        // survive after the player receives a different power.
        if (!claim(player, abilityId)) return false;
        data.assignedPower().ifPresent(assignment -> {
            if (!assignment.getKey().equals(abilityId)) {
                revokeAbility(player, assignment);
            }
        });

        saveData(player, data.replaceWithUnlockedPower(abilityId));
        settleClaims(player);
        return true;
    }

    /** Replace an assignment without waking it; claim first so a refusal leaves the old power intact. */
    public static boolean replaceWithDormantAbility(ServerPlayer player, ResourceLocation abilityId) {
        validateRegisteredAbility(abilityId);
        PlayerAbilityData data = getData(player);
        if (data.ability(abilityId).filter(p -> !p.isUnlocked()).isPresent()) return false;
        if (!claim(player, abilityId)) return false;
        boolean shared = PowerOwnershipSavedData.get(player.getServer()).shares(abilityId, player.getUUID());
        data.assignedPower().ifPresent(assignment -> revokeAbility(player, assignment));
        // (Put back to sleep in someone who shares it: letting go of it awake let go of the share too.)
        if (shared) PowerOwnershipSavedData.get(player.getServer()).share(abilityId, player.getUUID());
        saveData(player, PlayerAbilityData.empty().assignDormant(abilityId));
        settleClaims(player);
        return true;
    }

    /**
     * An admin's: {@code player} has {@code abilityId}, awake or asleep, in place of what they had, whoever else has it. A
     * holder beside its owner is recorded as the Formula's are ({@link PowerOwnershipSavedData#share}). False if they have
     * it so already, or can't have it at all ({@code newworld/NewWorld.barred}).
     */
    public static boolean giveShared(ServerPlayer player, ResourceLocation abilityId, boolean awake) {
        validateRegisteredAbility(abilityId);
        if (com.jayptucker.heroesevolved.newworld.NewWorld.barred(player, abilityId)
                || getData(player).ability(abilityId).filter(p -> p.isUnlocked() == awake).isPresent()) return false;
        var ownership = PowerOwnershipSavedData.get(player.getServer());
        if (!ownership.reclaimForAdmin(player.getServer(), abilityId, player.getUUID())) ownership.share(abilityId, player.getUUID());
        return awake ? replaceWithAbility(player, abilityId) : replaceWithDormantAbility(player, abilityId);
    }

    public static boolean removeAssignedAbility(ServerPlayer player) {
        PlayerAbilityData data = getData(player);

        return data.assignedPower().map(assignment -> {
            revokeAbility(player, assignment);

            saveData(player, data.clearAssignedPower());
            return true;
        }).orElse(false);
    }

    private static void revokeAbility(
            ServerPlayer player,
            java.util.Map.Entry<ResourceLocation, AbilityProgress> assignment
    ) {
        Ability ability = AbilityRegistry.ABILITIES.get(assignment.getKey());

        com.jayptucker.heroesevolved.skills.SkillActionService.forget(player);
        com.jayptucker.heroesevolved.expansion.ExpansionSkills.forget(player);
        if (player.getServer() != null)
            PowerOwnershipSavedData.get(player.getServer()).unshare(assignment.getKey(), player.getUUID());

        if (ability != null) {
            ability.onRevoked(new AbilityUseContext(
                    player,
                    assignment.getKey(),
                    assignment.getValue().level(),
                    false
            ));
        }
    }

    private static void saveData(
            ServerPlayer player,
            PlayerAbilityData data
    ) {
        PlayerAbilityData previous = getData(player);
        player.setData(
                ModDataAttachments.PLAYER_ABILITIES.get(),
                data
        );
        com.jayptucker.heroesevolved.intro.PowerIntroService.assignmentChanged(player);
        com.jayptucker.heroesevolved.hydro.HydroService.powerChanged(player);

        PlayerPowerSyncService.sync(player);
        data.assignedPower().filter(entry -> entry.getValue().isUnlocked()
                && previous.ability(entry.getKey()).filter(AbilityProgress::isUnlocked).isEmpty())
                .ifPresent(entry -> com.jayptucker.heroesevolved.intro.PowerIntroService
                        .acquired(player, entry.getKey()));
    }

    private static void validateRegisteredAbility(ResourceLocation abilityId) {
        Objects.requireNonNull(abilityId, "Ability ID cannot be null.");

        if (!AbilityRegistry.ABILITIES.containsKey(abilityId)) {
            throw new IllegalArgumentException("Unknown ability: " + abilityId);
        }
    }

    /**
     * Before an admin gives {@code abilityId} to {@code player}: frees the power if its recorded owner no longer holds it.
     * Returns the name of the player who still holds it, or null when it is free for {@code player}, or theirs already beside
     * its owner.
     */
    public static String adminFree(ServerPlayer player, ResourceLocation abilityId) {
        var ownership = PowerOwnershipSavedData.get(player.getServer());
        if (ownership.shares(abilityId, player.getUUID()) || ownership.reclaimForAdmin(player.getServer(), abilityId, player.getUUID())) return null;
        UUID owner = ownership.owner(abilityId).orElse(null);
        if (owner == null) return null;
        var online = player.getServer().getPlayerList().getPlayer(owner);
        if (online != null) return online.getName().getString();
        var cache = player.getServer().getProfileCache();
        return cache == null ? "another player" : cache.get(owner).map(profile -> profile.getName()).orElse("another player");
    }

    public static boolean availableTo(ServerPlayer player, ResourceLocation abilityId) {
        if (com.jayptucker.heroesevolved.newworld.NewWorld.barred(player, abilityId)) return false;
        return PowerOwnershipSavedData.get(player.getServer()).available(abilityId, player.getUUID());
    }
    /**
     * One power to a player: once {@code player} has been given a power (an admin's give or swap, a command, the Formula,
     * an awakening), the claim on any power they had before and no longer hold is let go, so it can be given out again.
     * Removing a power on its own keeps its claim, so they can be given it back; the next power they're given frees it.
     * Also run at login, for claims left behind before this rule. Returns how many claims were freed.
     */
    public static int settleClaims(ServerPlayer player) {
        if (player.getServer() == null) return 0;
        PlayerAbilityData data = getData(player);
        if (!data.hasAssignedPower()) return 0;
        int freed = PowerOwnershipSavedData.get(player.getServer()).releaseFor(player.getUUID(), data::hasAbility);
        if (freed > 0) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("Freed {} power claim(s) {} no longer holds", freed, player.getName().getString());
        return freed;
    }

    /** Takes or keeps {@code abilityId} for {@code player}: theirs to own, or already theirs as a Formula share. */
    private static boolean claim(ServerPlayer player, ResourceLocation abilityId) {
        // Nobody who crossed into the new world gets one of the old powers back (newworld/NewWorld.barred).
        if (com.jayptucker.heroesevolved.newworld.NewWorld.barred(player, abilityId)) return false;
        var ownership = PowerOwnershipSavedData.get(player.getServer());
        return ownership.claim(abilityId, player.getUUID()) || ownership.shares(abilityId, player.getUUID());
    }
}
