package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rank rewards (December 2026, the user: passives should be "upgrades from leveling up an ability from use"). A passive
 * that only made one move bigger left the tree and became that move's Rank III reward; its tree slot became a new
 * active. The reward keeps the passive's id, so the power's own code still asks {@link SkillTreeService#has} and needs
 * no change: that question answers a reward here, from the move's uses ({@link AbilityRanks}).
 */
public final class RankPerks {
    private RankPerks() {}

    /**
     * Whether this player has earned {@code perk}: the power is theirs and awake (or an empath channels its set), the
     * move is theirs to cast (a tree active learned) and it has reached the reward's Rank.
     */
    public static boolean earned(ServerPlayer player, SkillCatalog.Perk perk) {
        var own = PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked()).orElse(null);
        if (own != null && own.getKey().getPath().equals(perk.power())) {
            // The saved build as it is (has() is asked many times a tick; tidying it can't change whether a move is learned).
            if (!moveHeld(perk, player.getData(ModDataAttachments.SKILL_TREES).build(own.getKey().toString()).learned())) return false;
            return AbilityRanks.rank(uses(player, perk.power(), perk.move())) >= perk.rank();
        }
        // An empath's channeled set: its move may have been cast as the set's or as Mimicry's.
        if (MimicryService.isMimic(player)) {
            ResourceLocation set = MimicryService.memory(player).current();
            if (set == null || !set.getPath().equals(perk.power())) return false;
            if (!moveHeld(perk, com.jayptucker.heroesevolved.mimicry.MimicSets.build(player, set).learned())) return false;
            int uses = Math.max(uses(player, perk.power(), perk.move()), uses(player, own == null ? "" : own.getKey().getPath(), perk.move()));
            return AbilityRanks.rank(uses) >= perk.rank();
        }
        return false;
    }

    /** A core move is always held; a tree active only while it is learned. */
    private static boolean moveHeld(SkillCatalog.Perk perk, java.util.Set<String> learned) {
        return SkillCatalog.find(perk.power(), perk.move()).isEmpty() || learned.contains(perk.move());
    }

    private static int uses(ServerPlayer player, String power, String move) {
        return power.isEmpty() ? 0 : player.getData(ModDataAttachments.POWER_JOURNEY).uses(power, move);
    }
}
