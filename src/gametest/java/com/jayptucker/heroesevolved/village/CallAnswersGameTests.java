package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Guardians answer calls (December 2026): a guardian of another village within reach sets out for a village calling
 * for help against something its gift can fight, and goes home when the call ends. A village's own guardian is already
 * there, and nobody answers a trouble a gift can't fight.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CallAnswersGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static Villager guardian(GameTestHelper h, int x, int z, BlockPos home) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        if (v == null) throw new AssertionError("No villager");
        v.setPos(Vec3.atBottomCenterOf(at(h, x, z)));
        h.getLevel().addFreshEntity(v);
        Renegades.guard(v, ModAbilities.HYDROKINESIS_ID, home);
        return v;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "village.answers")
    public static void aGuardianOfAnotherVillageAnswersACallAndGoesHomeAfter(GameTestHelper h) {
        BlockPos bell = at(h, 8, 8);
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        Villager neighbour = guardian(h, 2, 2, bell.offset(80, 0, 0)), own = guardian(h, 3, 3, bell);
        EmergencyBand.Call meltdown = EmergencyBand.call(h.getLevel(), bell, EmergencyBand.Trouble.MELTDOWN, Component.literal("Mayday!"), 400);
        EmergencyBand.Call call = EmergencyBand.call(h.getLevel(), bell, EmergencyBand.Trouble.RENEGADE, Component.literal("Help!"), 400);
        try {
            h.assertTrue(GiftedMobs.isGood(neighbour) && GiftedMobs.isGood(own), "Two guardians");
            h.assertTrue(CallAnswers.recruit(meltdown, v -> v == neighbour || v == own) == 0, "Nobody answers a trouble their gift can't fight");
            h.assertTrue(CallAnswers.recruit(call, v -> v == neighbour || v == own) == 1, "One sets out");
            h.assertTrue(CallAnswers.answering(neighbour) && !CallAnswers.answering(own),
                    "The other village's guardian answers; this village's own is already here");
        } catch (RuntimeException | AssertionError e) {
            CallAnswers.clear(); EmergencyBand.end(call); EmergencyBand.end(meltdown); neighbour.discard(); own.discard();
            throw e;
        }
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(CallAnswers.arrived(neighbour), "Close enough, they have come to help");
                EmergencyBand.end(call);
            } catch (RuntimeException | AssertionError e) {
                CallAnswers.clear(); EmergencyBand.end(call); EmergencyBand.end(meltdown); neighbour.discard(); own.discard();
                throw e;
            }
        });
        h.runAfterDelay(50, () -> {
            try {
                h.assertTrue(!CallAnswers.answering(neighbour), "The call over, they go home");
                h.succeed();
            } finally {
                CallAnswers.clear(); EmergencyBand.end(meltdown); neighbour.discard(); own.discard();
                VillageMemory.forget(h.getLevel(), bell);
            }
        });
    }
}
