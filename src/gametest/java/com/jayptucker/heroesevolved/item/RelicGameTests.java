package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.telepathy.TelepathyService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The world's one-of-a-kind things: the Haitian's necklace and Hiro's sword ({@link Relics}). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RelicGameTests {
    private static void resetAll(MinecraftServer server) {
        for (Relics.Relic relic : Relics.Relic.values()) Relics.reset(server, relic);
    }

    private static void putOnOrTakeOff(GameTestHelper h, ServerPlayer p) {
        ModItems.HAITIAN_NECKLACE.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "rewind_empty", batch = "relics.necklace", timeoutTicks = 100)
    public static void wearingTheNecklaceQuietsYourPowerAndHidesYourMindAndYourFile(GameTestHelper h) {
        ServerPlayer wearer = AbsorptionGameTests.hero(h, "necklace-wearer", ModAbilities.PYROKINESIS_ID, 6, 3);
        ServerPlayer telepath = AbsorptionGameTests.player(h, "necklace-telepath");
        telepath.setYRot(-90);
        telepath.setYHeadRot(-90);
        telepath.setXRot(0);
        // In the level, so a look can find the wearer (a fake player isn't, on its own).
        h.getLevel().addNewPlayer(wearer);
        try {
            h.assertTrue(CompanyAttention.enabled(), "The Company notices players in this world (the default)");
            wearer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAITIAN_NECKLACE.get()));
            h.assertFalse(HaitianNecklaceItem.worn(wearer), "Carried, not worn: the necklace does nothing yet");
            h.assertFalse(Dampening.dampened(wearer), "Without it on, the power works");
            h.assertTrue(TelepathyService.mindInSight(telepath, 24) == wearer, "A telepath finds the mind in front of him");
            h.assertTrue(CompanyAttention.raise(wearer, 5, null, "test") > 0, "Without it on, the Company takes notice");

            putOnOrTakeOff(h, wearer);
            h.assertTrue(HaitianNecklaceItem.isWorn(wearer.getMainHandItem()) && HaitianNecklaceItem.worn(wearer), "Used, it goes on");
            h.assertTrue(Dampening.dampened(wearer), "Worn, it quiets the wearer's own power, as a dampener's field does");
            h.assertTrue(TelepathyService.mindInSight(telepath, 24) == null, "Worn, no telepath can find that mind");
            h.assertTrue(CompanyAttention.raise(wearer, 5, null, "test") == 0, "Worn, the Company loses track of the wearer");

            // Worn anywhere in the inventory, not only in hand.
            ItemStack necklace = wearer.getMainHandItem().copy();
            wearer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            wearer.getInventory().setItem(20, necklace);
            h.assertTrue(HaitianNecklaceItem.worn(wearer), "Worn from any slot of the inventory");
            wearer.getInventory().setItem(20, ItemStack.EMPTY);
            wearer.setItemInHand(InteractionHand.MAIN_HAND, necklace);

            putOnOrTakeOff(h, wearer);
            h.assertFalse(HaitianNecklaceItem.worn(wearer), "Used again, it comes off");
            h.assertFalse(Dampening.dampened(wearer), "Taken off, the power comes back");
            h.assertTrue(TelepathyService.mindInSight(telepath, 24) == wearer, "Taken off, the mind can be found again");
            h.succeed();
        } finally {
            CompanyAttention.set(wearer, 0);
            PowerOwnershipTestSupport.release(wearer);
            wearer.serverLevel().removePlayerImmediately(wearer, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    /** Trello #274: worn, the necklace quiets every power within sixteen blocks, friend, foe and creature alike. */
    @GameTest(template = "rewind_empty", batch = "relics.necklace.field", timeoutTicks = 60)
    public static void theNecklaceQuietsEveryPowerWithinSixteenBlocks(GameTestHelper h) {
        ServerPlayer wearer = AbsorptionGameTests.hero(h, "field-wearer", ModAbilities.PYROKINESIS_ID, 6, 3);
        ServerPlayer near = AbsorptionGameTests.hero(h, "field-near", ModAbilities.CRYOKINESIS_ID, 6, 3);
        ServerPlayer far = AbsorptionGameTests.hero(h, "field-far", ModAbilities.HYDROKINESIS_ID, 6, 3);
        var pillager = net.minecraft.world.entity.EntityType.PILLAGER.create(h.getLevel());
        try {
            near.setPos(wearer.position().add(10, 0, 0));
            far.setPos(wearer.position().add(0, 0, 20));
            pillager.setNoAi(true);
            pillager.moveTo(wearer.getX() - 8, wearer.getY(), wearer.getZ());
            h.getLevel().addFreshEntity(pillager);
            wearer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAITIAN_NECKLACE.get()));
            h.assertFalse(Dampening.dampened(near) || Dampening.dampened(pillager), "Carried, it quiets nobody");

            putOnOrTakeOff(h, wearer);
            h.assertTrue(Dampening.dampened(wearer), "Worn, the wearer's own power is quiet");
            h.assertTrue(Dampening.dampened(near), "A player ten blocks off is quiet too, friend or foe");
            h.assertTrue(Dampening.dampened(pillager), "So is a creature eight blocks off");
            h.assertFalse(Dampening.dampened(far), "Twenty blocks off is out of its reach");
            com.jayptucker.heroesevolved.dampener.NecklaceField.tell(near);
            var told = com.jayptucker.heroesevolved.dampener.NecklaceField.told(near);
            h.assertTrue(told != null && told.quiet() && told.wearers().contains(wearer.getId()),
                    "The near player is told their keys are quiet and who wears it, got " + told);

            putOnOrTakeOff(h, wearer);
            h.assertFalse(Dampening.dampened(near) || Dampening.dampened(pillager), "Taken off, the quiet lifts at once");
            h.succeed();
        } finally {
            pillager.discard();
            for (ServerPlayer p : new ServerPlayer[]{wearer, near, far}) PowerOwnershipTestSupport.release(p);
        }
    }

    @GameTest(template = "rewind_empty", batch = "relics.mint", timeoutTicks = 60)
    public static void eachRelicComesOutOnceUntilAnAdminLetsItBeFoundAgain(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        resetAll(server);
        try {
            for (Relics.Relic relic : Relics.Relic.values()) {
                h.assertTrue(Relics.available(server, relic), relic.id + " is still to be found in a new world");
                ItemStack first = Relics.mint(server, relic, "a test");
                h.assertTrue(first != null && first.is(relic.item()), "The first " + relic.id + " comes out");
                h.assertTrue(Relics.mint(server, relic, "a test") == null, "There is never a second " + relic.id);
                h.assertFalse(Relics.available(server, relic), relic.id + " is out");
                h.assertTrue(Relics.describe(server).contains(relic.id + " out (a test"), "The admin console says how it came out: " + Relics.describe(server));
                h.assertTrue(Relics.reset(server, relic) && Relics.available(server, relic), "An admin's reset lets " + relic.id + " be found again");
            }
            h.succeed();
        } finally {
            resetAll(server);
        }
    }

    private static List<ItemEntity> drops(GameTestHelper h, CompanyAgentEntity.Role role, boolean nonLethal) {
        CompanyAgentEntity agent = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), h.getLevel(), role,
                Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3))), 0, nonLethal);
        h.assertTrue(agent != null, "An agent can be made");
        List<ItemEntity> drops = new ArrayList<>();
        NeoForge.EVENT_BUS.post(new LivingDropsEvent(agent, h.getLevel().damageSources().generic(), drops, true));
        agent.discard();
        return drops;
    }

    private static boolean hasNecklace(List<ItemEntity> drops) {
        return drops.stream().anyMatch(e -> e.getItem().is(ModItems.HAITIAN_NECKLACE.get()));
    }

    @GameTest(template = "rewind_empty", batch = "relics.drop", timeoutTicks = 60)
    public static void theFirstSuppressorKilledDropsTheNecklaceAndNoOtherEverDoes(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        resetAll(server);
        try {
            h.assertFalse(hasNecklace(drops(h, CompanyAgentEntity.Role.GUARD, false)), "A guard never carries it");
            h.assertFalse(hasNecklace(drops(h, CompanyAgentEntity.Role.SUPPRESSOR, true)), "A Suppressor only knocked down (the past) keeps it");
            h.assertTrue(Relics.available(server, Relics.Relic.HAITIAN_NECKLACE), "Still to be found");
            h.assertTrue(hasNecklace(drops(h, CompanyAgentEntity.Role.SUPPRESSOR, false)), "The first Suppressor killed drops it");
            h.assertFalse(Relics.available(server, Relics.Relic.HAITIAN_NECKLACE), "It is out now");
            h.assertFalse(hasNecklace(drops(h, CompanyAgentEntity.Role.SUPPRESSOR, false)), "The next Suppressor has none");
            h.succeed();
        } finally {
            resetAll(server);
        }
    }

    @GameTest(template = "rewind_empty", batch = "relics.keep", timeoutTicks = 60)
    public static void nothingDestroysARelicOnTheGroundAndTheVoidGivesItBack(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (Relics.Relic relic : Relics.Relic.values()) {
            Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3)));
            ItemEntity dropped = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(relic.item()));
            h.assertFalse(dropped.hurt(level.damageSources().explosion(null, null), 1000), relic.id + ": a blast does nothing to it");
            h.assertFalse(dropped.hurt(level.damageSources().lava(), 1000), relic.id + ": lava does nothing to it");
            h.assertFalse(dropped.hurt(level.damageSources().cactus(), 1000), relic.id + ": a cactus does nothing to it");
            h.assertFalse(dropped.isRemoved(), relic.id + " is still there");
            h.assertTrue(dropped.lifespan == Integer.MAX_VALUE, relic.id + " never despawns");
            h.assertTrue(relic.item().getDefaultInstance().has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT),
                    relic.id + " doesn't burn");

            dropped.setPos(at.x, level.getMinBuildHeight() - 20, at.z);
            Relics.keep(dropped);
            h.assertTrue(dropped.getY() >= level.getMinBuildHeight(), relic.id + " fallen out of the world comes back up: y=" + dropped.getY());
            dropped.discard();
        }
        h.succeed();
    }
}
