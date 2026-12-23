package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Abilities rank up by being used: Rank I to start, Rank II after 25 uses (10% shorter cooldown) and
 * Rank III after 75 (20% shorter cooldown and 10% less stamina). Uses are counted per power, so a power
 * you get back keeps what you trained, and they survive death. Separately, every move gets cheaper with the
 * Power Levels gained since it unlocked ({@link #levelDiscount}).
 */
public final class AbilityRanks {
    public static final int RANK_TWO = 25, RANK_THREE = 75;

    private AbilityRanks() {}

    public static int rank(int uses) { return uses >= RANK_THREE ? 3 : uses >= RANK_TWO ? 2 : 1; }

    public static int uses(ServerPlayer player, ResourceLocation power, AbilityAction action) {
        return player.getData(ModDataAttachments.POWER_JOURNEY).uses(power.getPath(), action.definition().id().getPath());
    }

    public static int rank(ServerPlayer player, ResourceLocation power, AbilityAction action) {
        return rank(uses(player, power, action));
    }

    /** Stamina off per Power Level since an action unlocked, and the most it can come to. */
    public static final double DISCOUNT_PER_LEVEL = 0.04, DISCOUNT_CAP = 0.30;

    /**
     * Practice makes a move cheaper: 4% off for every Power Level since it unlocked, up to 30% (reached eight levels
     * later). A Level 1 move is at the cap by Level 9; a move that opened at Level 15 is still nearly full price at
     * Level 19, so new and big moves stay a commitment.
     */
    public static double levelDiscount(ServerPlayer player, AbilityAction action) {
        int since = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(player) - opensAt(player, action);
        return Math.clamp(since * DISCOUNT_PER_LEVEL, 0, DISCOUNT_CAP);
    }

    /** The Power Level an action opened at: a skill node's own (a capstone's 18), else the start of its tier. */
    private static int opensAt(ServerPlayer player, AbilityAction action) {
        int tierStart = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(action.definition().unlockLevel());
        return com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower()
                .map(e -> com.jayptucker.heroesevolved.skills.SkillCatalog.opensAt(e.getKey().getPath(), action.definition().id().getPath())
                        .orElse(tierStart))
                .orElse(tierStart);
    }

    /** An action's stamina after its level discount and Rank III's 10%, rounded up (never below 1). */
    public static int energy(ServerPlayer player, ResourceLocation power, AbilityAction action, int cost) {
        if (cost <= 0) return cost;
        // A supercharge (Power Amplification) takes a quarter off.
        double amplified = com.jayptucker.heroesevolved.amplify.Amplification.cost(player, power, action.definition().id());
        if (amplified <= 0) return 0;
        double discounted = cost * (1 - levelDiscount(player, action)) * (rank(player, power, action) >= 3 ? 0.9 : 1) * amplified;
        return Math.max(1, (int) Math.ceil(discounted - 1e-9));
    }

    public static int cooldown(ServerPlayer player, ResourceLocation power, AbilityAction action, int ticks) {
        int rank = rank(player, power, action);
        double amplified = com.jayptucker.heroesevolved.amplify.Amplification.cooldown(player, power, action.definition().id());
        if (ticks <= 0 || rank == 1 && amplified == 1) return ticks;
        double scaled = ticks * (rank == 3 ? 0.8 : rank == 2 ? 0.9 : 1) * amplified;
        if (scaled <= 0) return 0;
        return Math.max(1, (int) Math.ceil(scaled));
    }

    /** Counts one successful use, and announces a new rank. */
    public static void used(ServerPlayer player, ResourceLocation power, AbilityAction action) {
        com.jayptucker.heroesevolved.reborn.ColdRoom.power(player);
        com.jayptucker.heroesevolved.reborn.DeepHall.power(player);
        int before = uses(player, power, action);
        player.setData(ModDataAttachments.POWER_JOURNEY,
                player.getData(ModDataAttachments.POWER_JOURNEY).used(power.getPath(), action.definition().id().getPath()));
        int now = rank(before + 1);
        // A Super has no stamina or cooldown for a rank to cut: its casts count toward its Super Level instead, which
        // SuperMeter announces (they used to announce "Rank II: 10% faster recovery", which did nothing).
        if (now > rank(before) && com.jayptucker.heroesevolved.skills.SkillCatalog.find(power.getPath(), action.definition().id().getPath())
                .filter(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::style).isEmpty()) {
            player.displayClientMessage(Component.translatable(action.definition().displayNameKey())
                    .append(Component.literal(now == 3 ? " reached Rank III: 20% faster recovery, 10% less stamina."
                            : " reached Rank II: 10% faster recovery."))
                    .withStyle(ChatFormatting.GOLD), false);
            // Its rank rewards (passives that came out of the tree, December 2026), one line each.
            for (var perk : com.jayptucker.heroesevolved.skills.SkillCatalog.perksOf(power.getPath(), action.definition().id().getPath()))
                if (perk.rank() == now) player.displayClientMessage(Component.literal("Rank reward: " + perk.name() + ". ")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal(perk.description()).withStyle(ChatFormatting.YELLOW)), false);
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.6F);
        }
    }
}
