package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.capture.Capture;
import com.jayptucker.heroesevolved.capture.CaptureCommands;
import com.jayptucker.heroesevolved.capture.CaptureGameTests;
import com.jayptucker.heroesevolved.capture.Cuffs;
import com.jayptucker.heroesevolved.formula.ShantiService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * A captured player's camp (capture/Capture): held in the cell with their gear locked in the field office; out by the
 * loose bar and back into their gear with the code from the desk; seen struggling through the bars; and at five minutes
 * the doctor's injection, the cuffs off and the gate open.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CaptiveCampGameTests {
    private static ServerPlayer captive(GameTestHelper h, String name) {
        ServerPlayer p = CaptureGameTests.player(h, new BlockPos(2, 2, 2), name);
        p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.getInventory().setItem(5, new ItemStack(Items.BREAD, 7));
        Cuffs.cuff(p, true);
        return p;
    }

    private static void cleanup(GameTestHelper h, Camp camp, BlockPos ground, ServerPlayer p) {
        if (camp != null && !camp.over()) camp.callOff();
        if (p != null) {
            p.getPersistentData().remove(Cuffs.KEY);
            Capture.giveBack(p, null);
            CompanyAttention.forget(p);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(ground).inflate(Camp.FREE + 8)).forEach(Entity::discard);
        CampGameTests.platform(h, ground, false);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.captive.held")
    public static void aCapturedPlayerIsHeldWithTheirGearLockedAwayAndCanGetItAllBack(GameTestHelper h) {
        BlockPos ground = CampGameTests.ground(h);
        CampGameTests.platform(h, ground, true);
        ServerPlayer p = captive(h, "Tamsin");
        Camp camp = Camp.hold(h.getLevel(), p, ground, null);
        try {
            var level = h.getLevel();
            h.assertTrue(camp != null, "A camp is pitched for them");
            h.assertTrue(Camp.holding(p) == camp && camp.captive() == p && camp.prisoner() == null, "holding the player, no villager");
            h.assertTrue(camp.inCell(p), "They wake in the cell: " + p.position() + " cell " + camp.cell());
            h.assertTrue(p.getInventory().isEmpty() && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "with nothing on them");
            h.assertTrue(Capture.holdsGear(p), "Their gear is held");
            h.assertTrue(camp.doctor() != null && camp.doctor().getCustomName().getString().startsWith("Dr. "), "A doctor waits in the office");
            h.assertTrue(camp.agents().size() == 4, "Two guards, a Suppressor and the doctor: " + camp.agents().size());
            h.assertTrue(camp.locker() != null && level.getBlockState(camp.locker()).is(Blocks.BARREL), "The locker is in the office");
            h.assertTrue(level.getBlockEntity(camp.codeSign()) instanceof SignBlockEntity sign
                    && sign.getFrontText().getMessage(1, false).getString().replace(" ", "").equals(camp.code()), "Its code is on the desk note");
            // Cuffed, the gate and the locker stay shut.
            h.assertTrue(camp.use(p, camp.gate()) && !level.getBlockState(camp.gate()).getValue(FenceGateBlock.OPEN), "The gate is padlocked");
            // Hands free (struggled out), the loose bar at the back comes out after its knocks.
            p.getPersistentData().remove(Cuffs.KEY);
            BlockPos bar = camp.looseBar();
            h.assertTrue(bar != null && bar.getZ() < camp.cell().getZ(), "One bar at the back is loose: " + bar);
            for (int i = 0; i < Camp.BAR_KNOCKS; i++) { camp.lastKnock = -1000; camp.hit(p, bar); }
            h.assertTrue(level.getBlockState(bar).isAir() && level.getBlockState(bar.above()).isAir(), "and comes out, leaving a gap to crawl through");
            camp.use(p, camp.locker());
            h.assertTrue(Capture.holdsGear(p), "Without the code, the locker stays shut");
            camp.use(p, camp.codeSign());
            camp.use(p, camp.locker());
            h.assertFalse(Capture.holdsGear(p), "With the code from the desk, it opens");
            h.assertTrue(p.getInventory().getItem(0).is(Items.DIAMOND_SWORD) && p.getInventory().getItem(5).getCount() == 7
                    && p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "and everything goes back where it was");
            h.succeed();
        } finally { cleanup(h, camp, ground, p); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.captive.seen")
    public static void struggleWhereAGuardIsLookingAndHeSeesItThroughTheBars(GameTestHelper h) {
        BlockPos ground = CampGameTests.ground(h);
        CampGameTests.platform(h, ground, true);
        ServerPlayer p = captive(h, "Ivo");
        Camp camp = Camp.hold(h.getLevel(), p, ground, null);
        try {
            h.assertTrue(camp != null, "A camp");
            for (CompanyDrone d : camp.drones()) d.discard();
            CompanyAgentEntity sup = camp.suppressor;
            h.assertTrue(sup != null, "with its Suppressor");
            Vec3 front = Vec3.atBottomCenterOf(camp.gate().south(2));
            sup.moveTo(front.x, front.y, front.z, 180, 0);
            sup.setYHeadRot(180);
            h.assertTrue(camp.seesIntoCell(p, List.of(sup)) == sup, "Facing the cell, he sees into it through the bars");
            sup.setYHeadRot(0);
            h.assertTrue(camp.seesIntoCell(p, List.of(sup)) == null, "Facing the road, he doesn't");
            h.assertFalse(camp.stops(sup, p), "Unseen, nobody comes for them");
            h.succeed();
        } finally { cleanup(h, camp, ground, p); }
    }

    /** Freed by an operator while hooded on the road: the camp still to be pitched for them is called off with the rest. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "company.captive.release")
    public static void releasingACaptiveOnTheRoadCallsOffTheCampComingForThem(GameTestHelper h) {
        ServerPlayer p = captive(h, "Wynn");
        try {
            Camp.queue(h.getLevel(), p, p.position());
            h.assertTrue(Camp.pendingFor(p), "A camp is coming for them");
            String said = CaptureCommands.releaseFor(p);
            h.assertFalse(Camp.pendingFor(p), "Freed, it is called off, or it would take them back from wherever they stand: " + said);
            h.assertFalse(Cuffs.cuffed(p), "and the cuffs are off");
            h.succeed();
        } finally {
            Camp.dropPending(p);
            p.getPersistentData().remove(Cuffs.KEY);
            Capture.giveBack(p, null);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "company.captive.treated")
    public static void heldFiveMinutesTheDoctorInjectsTheStrainAndLetsThemGo(GameTestHelper h) {
        BlockPos ground = CampGameTests.ground(h);
        CampGameTests.platform(h, ground, true);
        ServerPlayer p = captive(h, "Odile");
        Camp camp = Camp.hold(h.getLevel(), p, ground, null);
        h.assertTrue(camp != null, "A camp");
        h.assertTrue(Camp.INJECT_AT == 5 * 60 * 20, "Treatment comes at five minutes");
        camp.hurry(Camp.INJECT_AT + 700);
        h.runAfterDelay(5, () -> {
            try {
                h.assertTrue(camp.released(), "The doctor has been: " + camp.heldFor());
                h.assertFalse(Cuffs.cuffed(p), "The cuffs are off");
                h.assertTrue(ShantiService.infected(p), "and the Shanti strain is in them");
                h.assertTrue(h.getLevel().getBlockState(camp.gate()).getValue(FenceGateBlock.OPEN), "The gate stands open");
                h.assertFalse(camp.stops(camp.agents().getFirst(), p), "Nobody stops them leaving");
                camp.use(p, camp.locker());
                h.assertFalse(Capture.holdsGear(p), "and the locker opens for them");
                h.succeed();
            } finally {
                ShantiService.cure(p);
                cleanup(h, camp, ground, p);
            }
        });
    }
}
