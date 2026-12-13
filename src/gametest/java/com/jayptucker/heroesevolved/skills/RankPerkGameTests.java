package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rank rewards (December 2026): a passive that only made one move bigger is earned by using that move to its Rank, not
 * bought; its tree slot holds a new active. Held Volley (Stasis Seal's reward) stands in for every one.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RankPerkGameTests {
    private static final String POWER = "time_manipulation", REWARD = "time_manipulation_wider_seal",
            MOVE = "time_manipulation_stasis_seal", ABOVE = "time_manipulation_0_0";

    private static ServerPlayer traveller(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "rank-rewards"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 5);
        learn(p, nodes);
        return p;
    }

    private static void learn(ServerPlayer p, String... nodes) {
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.TIME_MANIPULATION_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
    }

    private static void uses(ServerPlayer p, int count) {
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).withUses(POWER, MOVE, count));
    }

    @GameTest(template = "rewind_empty", batch = "skills.rank_perks")
    public static void aRankRewardIsEarnedByUsingItsMoveNotBought(GameTestHelper h) {
        var p = traveller(h, ABOVE, MOVE);
        var reward = SkillCatalog.perk(REWARD);
        h.assertTrue(reward != null && reward.move().equals(MOVE) && reward.rank() == 3 && reward.power().equals(POWER),
                "Held Volley is Stasis Seal's Rank III reward: " + reward);
        h.assertTrue(SkillCatalog.find(POWER, REWARD).isEmpty(), "It is no longer a tree node");
        h.assertTrue(!SkillTreeService.purchase(p, POWER, REWARD), "It can't be bought with points");
        h.assertTrue(!SkillTreeService.has(p, REWARD), "A fresh Stasis Seal hasn't earned it");
        uses(p, AbilityRanks.RANK_THREE - 1);
        h.assertTrue(!SkillTreeService.has(p, REWARD), "Nor one a use short of Rank III");
        uses(p, AbilityRanks.RANK_THREE);
        h.assertTrue(SkillTreeService.has(p, REWARD), "At Rank III it is earned, and the power's own has() sees it");
        learn(p, ABOVE);
        h.assertTrue(!SkillTreeService.has(p, REWARD), "A tree move that isn't learned earns nothing, whatever its uses");
        h.assertTrue(SkillCatalog.perkText(POWER, MOVE, 1).contains("Held Volley"),
                "The move's card says what its Rank III brings");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "skills.rank_perks")
    public static void anOldPurchaseOfARewardComesOffAndItsPointsComeBack(GameTestHelper h) {
        var p = traveller(h, ABOVE, MOVE, REWARD);
        var build = SkillTreeService.build(p, ModAbilities.TIME_MANIPULATION_ID);
        h.assertTrue(!build.learned().contains(REWARD), "A save that bought Held Volley no longer holds it as a node");
        h.assertTrue(build.learned().containsAll(Set.of(ABOVE, MOVE)), "and keeps everything else it learned");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "skills.rank_perks")
    public static void theAdminRankCommandSetsAMovesRankAndShowsItsReward(GameTestHelper h) {
        var p = traveller(h, ABOVE, MOVE);
        h.assertTrue(RankCommands.moves(p).contains(MOVE) && RankCommands.moves(p).contains("time_blink"),
                "It offers the power's key moves and tree actives");
        h.assertTrue(RankCommands.set(p, MOVE, 3).contains("Held Volley is earned"), "Rank 3 earns the reward at once");
        h.assertTrue(SkillTreeService.has(p, REWARD), "and the power's code sees it");
        h.assertTrue(RankCommands.list(p).contains("Held Volley (" + MOVE + ", Rank 3): earned"), "The list says so");
        RankCommands.set(p, MOVE, 1);
        h.assertTrue(!SkillTreeService.has(p, REWARD), "Rank 1 takes it back");
        h.assertTrue(RankCommands.set(p, "not_a_move", 3).contains("not a move"), "A move the power hasn't is refused");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "skills.rank_perks")
    public static void everyRewardNamesAMoveOfItsOwnPower(GameTestHelper h) {
        int checked = 0;
        for (String power : SkillCatalog.powers()) {
            var ability = AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath("heroesevolved", power));
            for (var perk : SkillCatalog.perks(power)) {
                var node = SkillCatalog.find(power, perk.move());
                boolean core = ability != null && ability.actions().values().stream().map(AbilityAction::definition)
                        .anyMatch(d -> d.id().getPath().equals(perk.move()));
                h.assertTrue(node.map(n -> n.active() && !n.innate()).orElse(core),
                        perk.id() + " rewards " + perk.move() + ", which is neither a tree active nor a key move of " + power);
                h.assertTrue(SkillCatalog.find(power, perk.id()).isEmpty(), perk.id() + " is still a tree node too");
                checked++;
            }
        }
        h.assertTrue(checked >= 3, "Rank rewards are loaded: " + checked);
        h.succeed();
    }
}
