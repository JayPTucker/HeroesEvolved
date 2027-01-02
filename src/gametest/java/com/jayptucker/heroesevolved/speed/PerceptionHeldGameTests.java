package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.expansion.AdvancedTechniques.PERCEPTION_ID;


/**
 * Perception (with Flash Time) is held on stamina, not a fixed six seconds: it lasts while it is paid for, and the key
 * pressed again, Shift and the key, or an empty bar ends it (Trello, December 2026: a speedster sharing their pace with
 * friends ran out of Perception too soon).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PerceptionHeldGameTests {
    private static ServerPlayer runner(GameTestHelper h, String... upgrades) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "perceiver"));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, 5);
        var learned = new HashSet<>(Set.of("superspeed_2_0", PERCEPTION_ID, "superspeed_flash_time"));
        learned.addAll(Set.of(upgrades));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SUPERSPEED_ID.toString(),
                new SkillTreeData.Build(5, learned, Map.of(), 6)));
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static AbilityUseResult press(ServerPlayer p, boolean shift) {
        return AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, shift);
    }

    private static boolean held(ServerPlayer p) {
        return AdvancedTechniques.perceiving(p) && StaminaDrain.active(p, PERCEPTION_ID);
    }

    private static boolean over(ServerPlayer p) {
        return !AdvancedTechniques.perceiving(p) && !StaminaDrain.active(p, PERCEPTION_ID);
    }

    @GameTest(template = "rewind_empty", batch = "speed.perception_held", timeoutTicks = 320)
    public static void perceptionLastsWhilePaidAndEndsOnASecondPressShiftOrAnEmptyBar(GameTestHelper h) {
        ServerPlayer p = runner(h);
        h.assertTrue(SkillTreeService.equip(p, AbilitySlot.PRIMARY, PERCEPTION_ID), "Perception equips");
        h.assertTrue(AdvancedTechniques.perceptionDrain(p) == AdvancedTechniques.PERCEPTION_DRAIN, "Perception costs 3 a second to hold");
        double full = PlayerEnergyService.getStamina(p);
        h.assertTrue(press(p, false) == AbilityUseResult.SUCCESS && held(p), "The key starts Perception on a drain");
        double opened = PlayerEnergyService.getStamina(p);
        h.assertTrue(opened < full, "Starting it costs stamina");
        // Past the old six seconds (and Long Perception's ten would have been 200), it still runs while paid for.
        h.runAfterDelay(130, () -> {
            try {
                h.assertTrue(held(p), "Perception outlasts its old six seconds while it is paid for");
                double now = PlayerEnergyService.getStamina(p);
                h.assertTrue(now < opened - 4 * AdvancedTechniques.PERCEPTION_DRAIN,
                        "Each second costs stamina, and recovery waits meanwhile: " + opened + " -> " + now);
                h.assertTrue(press(p, false) == AbilityUseResult.SUCCESS && over(p), "Pressing the key again ends it, and its drain");
                h.assertTrue(press(p, false) == AbilityUseResult.SUCCESS && held(p), "It starts again once its short cooldown is over");
                h.assertTrue(press(p, true) == AbilityUseResult.SUCCESS && over(p), "Shift and the key end it too");
            } catch (RuntimeException e) { AdvancedTechniques.endPerception(p); throw e; }
        });
        // Cooldown from the restart at 130 runs out at 190.
        h.runAfterDelay(200, () -> {
            try {
                h.assertTrue(press(p, false) == AbilityUseResult.SUCCESS && held(p), "Started a third time");
                p.setData(ModDataAttachments.PLAYER_ENERGY.get(), new PlayerEnergyData(1));
            } catch (RuntimeException e) { AdvancedTechniques.endPerception(p); throw e; }
        });
        h.runAfterDelay(240, () -> {
            try {
                h.assertTrue(!over(p) && com.jayptucker.heroesevolved.energy.OverexertionService.straining(p), "Past an empty bar it over-exerts rather than ending");
                com.jayptucker.heroesevolved.energy.OverexertionService.collapse(p);
            } catch (RuntimeException e) { AdvancedTechniques.endPerception(p); com.jayptucker.heroesevolved.energy.OverexertionService.forget(p); throw e; }
        });
        h.runAfterDelay(243, () -> {
            try {
                h.assertTrue(over(p), "A body that gives out ends it");
                h.succeed();
            } finally {
                AdvancedTechniques.endPerception(p);
                StaminaDrain.forget(p);
                com.jayptucker.heroesevolved.energy.OverexertionService.forget(p);
                SpeedService.forget(p);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "speed.perception_held_long")
    public static void longPerceptionCostsLessToHold(GameTestHelper h) {
        ServerPlayer p = runner(h);
        // Long Perception is Perception's Rank III reward now (December 2026): earned at 75 uses, not bought.
        h.assertTrue(AdvancedTechniques.perceptionDrain(p) == AdvancedTechniques.PERCEPTION_DRAIN, "Before Rank III, Perception costs 3 a second");
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY)
                .withUses("superspeed", PERCEPTION_ID, AbilityRanks.RANK_THREE));
        try {
            h.assertTrue(AdvancedTechniques.perceptionDrain(p) == AdvancedTechniques.LONG_PERCEPTION_DRAIN, "Long Perception costs 2 a second");
            AdvancedTechniques.startPerception(p);
            h.assertTrue(held(p), "Perception started directly is held on its drain too");
            h.assertTrue(AdvancedTechniques.stopPerception(p) && over(p) && !AdvancedTechniques.stopPerception(p),
                    "Stopping ends it once; a second stop finds nothing");
            h.succeed();
        } finally {
            AdvancedTechniques.endPerception(p);
            StaminaDrain.forget(p);
        }
    }
}
