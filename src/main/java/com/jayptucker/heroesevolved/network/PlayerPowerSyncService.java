package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.AbilityProgress;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.ProgressionCalculator;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.ability.types.TimeManipulationAbility;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public final class PlayerPowerSyncService {
    private PlayerPowerSyncService() {
    }

    /**
     * While above zero (on the server thread), syncs wait in {@link #HELD} and go out once, with the final state, when the
     * outermost hold ends. An ability press synced twice, the first time (Mastery earned) before its cooldown had
     * even started, and each sync builds the whole loadout (December 2026 performance audit).
     */
    private static int holds;
    /** Players waiting for a sync while held, latest object per player (a respawn makes a new one), in order. */
    private static final Map<java.util.UUID, ServerPlayer> HELD = new java.util.LinkedHashMap<>();

    /** Holds every sync until the matching {@link #release()}: call both on the server thread, release in a finally. */
    public static void hold() { holds++; }

    /** Ends a hold; the outermost one sends each waiting player one sync. */
    public static void release() {
        if (--holds > 0 || HELD.isEmpty()) return;
        List<ServerPlayer> waiting = List.copyOf(HELD.values());
        HELD.clear();
        for (ServerPlayer player : waiting) send(player);
    }

    public static void sync(ServerPlayer player) {
        if (holds > 0 && player.server.isSameThread()) {
            HELD.remove(player.getUUID());
            HELD.put(player.getUUID(), player);
            return;
        }
        send(player);
    }

    private static void send(ServerPlayer player) {
        long mastery = PlayerProgressionService.getData(player).mastery();
        int level = PlayerProgressionService.getLevel(player);
        int maximumLevel = HeroesEvolvedConfig.COMMON.maximumLevel.get();
        long masteryRequiredForCurrentLevel =
                ProgressionCalculator.masteryRequiredForLevel(level);
        long masteryRequiredForNextLevel = level >= maximumLevel
                ? mastery
                : ProgressionCalculator.masteryRequiredForLevel(level + 1);
        Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment =
                PlayerAbilityService.getData(player).assignedPower();

        List<AbilitySnapshot> abilities = assignment
                .map(entry -> List.of(new AbilitySnapshot(
                        entry.getKey(),
                        entry.getValue().isUnlocked(),
                        level,
                        mastery,
                        masteryRequiredForCurrentLevel,
                        masteryRequiredForNextLevel,
                        maximumLevel
                )))
                .orElseGet(List::of);

        List<AbilityActionSnapshot> actions = assignment
                .map(entry -> createActionSnapshots(
                        player,
                        entry.getKey()
                ))
                .orElseGet(List::of);

        sendLoadout(player);
        PacketDistributor.sendToPlayer(
                player,
                new PlayerPowerSyncPayload(
                        PlayerEnergyService.getEnergy(player),
                        PlayerEnergyService.getMaximumEnergy(player),
                        (int) Math.round(PlayerEnergyService.regenerationPerSecond(player)),
                        abilities,
                        actions
                )
        );
    }

    private static final java.util.Map<java.util.UUID, LoadoutPayload> SENT_LOADOUTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The key bindings and Power Level, sent only when something in them changed. */
    private static void sendLoadout(ServerPlayer player) {
        var assignment = PlayerAbilityService.getData(player).assignedPower();
        LoadoutPayload payload = assignment.filter(e -> e.getValue().isUnlocked()).map(e -> loadout(player, e.getKey()))
                .orElse(LoadoutPayload.EMPTY);
        if (payload.equals(SENT_LOADOUTS.get(player.getUUID()))) return;
        SENT_LOADOUTS.put(player.getUUID(), payload);
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void forget(ServerPlayer player) { SENT_LOADOUTS.remove(player.getUUID()); }

    private static LoadoutPayload loadout(ServerPlayer player, ResourceLocation power) {
        int level = PlayerProgressionService.getPowerLevel(player), tier = PlayerProgressionService.getLevel(player);
        long mastery = PlayerProgressionService.getData(player).mastery();
        boolean evolved = PlayerProgressionService.evolved(player);
        long here = com.jayptucker.heroesevolved.progression.PowerLevels.masteryFor(level);
        long next = level >= com.jayptucker.heroesevolved.progression.PowerLevels.top(power.getPath()) ? here
                : com.jayptucker.heroesevolved.progression.PowerLevels.masteryFor(level + 1);
        var trial = com.jayptucker.heroesevolved.progression.EvolutionTrials.trial(power.getPath());
        AbilityUseContext preview = previewContext(player, false);
        List<LoadoutPayload.Entry> entries = new java.util.ArrayList<>();
        for (var entry : com.jayptucker.heroesevolved.skills.Loadout.available(player, power))
            entries.add(entry(player, power, tier, preview, entry));
        var build = com.jayptucker.heroesevolved.skills.SkillTreeService.build(player, power);
        List<String> keys = new java.util.ArrayList<>();
        for (int key = 1; key <= com.jayptucker.heroesevolved.skills.Loadout.KEYS; key++)
            keys.add(com.jayptucker.heroesevolved.skills.Loadout.binding(build, key));
        return new LoadoutPayload(level, Math.max(0, Math.min(mastery, next) - here), Math.max(0, next - here), evolved, trial.description(),
                Math.min(trial.goal(), com.jayptucker.heroesevolved.progression.EvolutionTrials.progress(player, power.getPath())), trial.goal(),
                com.jayptucker.heroesevolved.skills.SkillTreeService.storyPoints(player), List.copyOf(entries), List.copyOf(keys),
                power.getPath(), innate(player, power), com.jayptucker.heroesevolved.progression.MasteryService.fullLeftToday(player));
    }

    /**
     * Skills this power has with no key (Flight's Barrel Roll), with their live cost and cooldown for the HUD. A borrower
     * gets those of the power they channel, at what the copy charges.
     */
    public static List<LoadoutPayload.Entry> innate(ServerPlayer player, ResourceLocation power) {
        if (PlayerAbilityService.getData(player).assignedPower().isEmpty()) return List.of();
        int tier = PlayerProgressionService.getLevel(player);
        AbilityUseContext preview = previewContext(player, false);
        ResourceLocation borrowed = com.jayptucker.heroesevolved.mimicry.MimicryService.channel(player);
        List<LoadoutPayload.Entry> entries = new java.util.ArrayList<>();
        for (var entry : com.jayptucker.heroesevolved.skills.Loadout.innate(power)) entries.add(entry(player, power, tier, preview, entry));
        if (borrowed != null && !borrowed.equals(power)) for (var entry : com.jayptucker.heroesevolved.skills.Loadout.innate(borrowed))
            if (com.jayptucker.heroesevolved.mimicry.MimicryService.hasInnate(player, entry.key()))
                entries.add(entry(player, power, tier, preview, new com.jayptucker.heroesevolved.skills.Loadout.Entry(entry.key(),
                        com.jayptucker.heroesevolved.mimicry.MimicryService.innate(player, entry.node(), entry.action()), null, entry.node())));
        return List.copyOf(entries);
    }

    private static LoadoutPayload.Entry entry(ServerPlayer player, ResourceLocation power, int tier, AbilityUseContext preview,
                                              com.jayptucker.heroesevolved.skills.Loadout.Entry entry) {
        AbilityAction action = entry.action();
        ResourceLocation id = action.definition().id();
        int unlockTier = entry.node() != null ? entry.node().level() : action.definition().unlockLevel();
        int energy = com.jayptucker.heroesevolved.ability.service.AbilityRanks.energy(player, power, action,
                com.jayptucker.heroesevolved.skills.SkillTreeService.activationCost(player, power,
                        com.jayptucker.heroesevolved.ability.PowerBalance.energy(id, action.energyCost(preview))));
        int cooldown = com.jayptucker.heroesevolved.ability.service.AbilityRanks.cooldown(player, power, action,
                com.jayptucker.heroesevolved.skills.SkillTreeService.cooldown(player, power,
                        com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(id, action.cooldownTicks(preview))));
        int uses = com.jayptucker.heroesevolved.ability.service.AbilityRanks.uses(player, power, action);
        var recovery = action.recovery(preview, cooldown);
        // An Echo shows the copied ability it would perform (its name and its icon).
        var shown = com.jayptucker.heroesevolved.mimicry.MimicryService.shown(player, action);
        // An Echo whose copied move the channeled set hasn't reached: locked, at the Set Level it opens at.
        int setLock = com.jayptucker.heroesevolved.mimicry.MimicryService.echoLock(player, action);
        int alternateCooldown = 0;
        long alternateCooldownEnd = 0;
        return new LoadoutPayload.Entry(entry.key(), shown == null ? id.getPath() : shown.id().getPath(),
                shown == null ? action.definition().displayNameKey() : shown.displayNameKey(), tier >= unlockTier && setLock == 0,
                // A learned node is usable from its tier; the Level shown is the one it can be learned from (18 for a capstone).
                setLock > 0 && tier >= unlockTier ? setLock
                        : entry.node() != null ? entry.node().opensAt() : com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(unlockTier),
                energy, recovery.ticks(),
                recovery.until(),
                com.jayptucker.heroesevolved.ability.service.AbilityRanks.rank(uses), uses, alternateCooldown, alternateCooldownEnd);
    }

    private static List<AbilityActionSnapshot> createActionSnapshots(
            ServerPlayer player,
            ResourceLocation powerId
    ) {
        Ability power = AbilityRegistry.ABILITIES.get(powerId);

        if (power == null) {
            return List.of();
        }

        return com.jayptucker.heroesevolved.skills.SkillTreeService.actions(player, powerId)
                .entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .flatMap(entry -> toSnapshots(
                        player,
                        entry.getKey(),
                        entry.getValue()
                ))
                .toList();
    }

    private static Stream<AbilityActionSnapshot> toSnapshots(
            ServerPlayer player,
            com.jayptucker.heroesevolved.ability.AbilitySlot slot,
            AbilityAction action
    ) {
        ResourceLocation actionId = action.definition().id();
        int level = PlayerProgressionService.getLevel(player);
        int unlockLevel = action.definition().unlockLevel();
        boolean unlocked = action.definition().isUnlockedAt(level + com.jayptucker.heroesevolved.amplify.Amplification.tierBonus(player))
                && com.jayptucker.heroesevolved.mimicry.MimicryService.echoLock(player, action) == 0;

        AbilityUseContext preview = previewContext(player, false);
        var shown = com.jayptucker.heroesevolved.mimicry.MimicryService.shown(player, action);
        return Stream.of(new AbilityActionSnapshot(
                slot,
                shown == null ? action.definition().displayNameKey() : shown.displayNameKey(),
                unlocked,
                action.recovery(preview, 0).until(),
                unlockLevel,
                com.jayptucker.heroesevolved.ability.service.AbilityRanks.energy(player, preview.abilityId(), action, com.jayptucker.heroesevolved.skills.SkillTreeService.activationCost(player, preview.abilityId(), com.jayptucker.heroesevolved.ability.PowerBalance.energy(actionId, action.energyCost(preview)))),
                com.jayptucker.heroesevolved.skills.SkillTreeService.cooldown(player, preview.abilityId(), com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(actionId, action.cooldownTicks(preview)))
        ));
    }

    /**
     * Costs and cooldowns can depend on the player's level and state, so
     * the skills menu shows the values that would apply right now.
     */
    private static AbilityUseContext previewContext(
            ServerPlayer player,
            boolean modifierHeld
    ) {
        return new AbilityUseContext(
                player,
                PlayerAbilityService.getData(player).assignedPower()
                        .map(Map.Entry::getKey)
                        .orElseThrow(),
                PlayerProgressionService.getLevel(player),
                modifierHeld
        );
    }
}
