package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.SpeedEvents;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedWaterFoodGameTests {
    private static class Runner extends FakePlayer {
        Runner(GameTestHelper h) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), "water-food-test")); }
        void foodTick() { updateUsingItem(getUseItem()); }
        void charge() { attackStrengthTicker = 100; }
    }
    private static Runner player(GameTestHelper h, int level) {
        var p = new Runner(h);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, level);
        SpeedService.toggle(p); p.setSprinting(true); SpeedService.tickRunner(p);
        return p;
    }
    @GameTest(template="rewind_empty", batch="speed.water_surface")
    public static void runningCrossesWaterWithoutBobbingOrSwimmingAndStopsWhenReleased(GameTestHelper h) {
        var p = player(h, 3); BlockPos water = p.blockPosition().below();
        try {
            for (int x = -1; x <= 6; x++) for (int z = -1; z <= 1; z++)
                h.getLevel().setBlock(water.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
            double surface = water.getY() + 8 / 9.0 + .001;
            for (int i = 0; i < 16; i++) {
                p.setDeltaMovement(.25, -.16, 0);
                p.move(MoverType.SELF, p.getDeltaMovement());
                p.baseTick();
                h.assertTrue(Math.abs(p.getY() - surface) < .0001 && p.onGround(), "Repeated movement must stay supported at the water surface");
                h.assertTrue(!p.isInWater(), "Surface running must not enter swimming drag");
            }
            p.setSprinting(false); p.move(MoverType.SELF, new Vec3(0, -.2, 0));
            h.assertTrue(p.getY() < surface - .15, "Releasing sprint must let the runner sink immediately");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.water_variants")
    public static void flowingWaterAndWaterPlantsSupportFeetButNotSubmergedSwimmers(GameTestHelper h) {
        var p = player(h, 3); BlockPos water = p.blockPosition().below();
        try {
            for (var state : new net.minecraft.world.level.block.state.BlockState[]{
                    Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), Blocks.SEAGRASS.defaultBlockState()}) {
                h.getLevel().setBlock(water, state, 2);
                p.setPos(water.getX() + .5, water.getY() + 1, water.getZ() + .5); p.fallDistance = 0;
                p.setDeltaMovement(0, -.2, 0);
                double height = state.getFluidState().getHeight(h.getLevel(), water);
                p.move(MoverType.SELF, new Vec3(0, -.49, 0));
                h.assertTrue(Math.abs(p.getY() - water.getY() - height - .001) < .0001, "Use the actual water height, including water plants");
                p.setPos(water.getX() + .5, water.getY() + .1, water.getZ() + .5);
                h.assertTrue(state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "No solid water around a submerged swimmer");
            }
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.water_dodge")
    public static void aDodgeOrAStrafeOrABlowOnTheWaterKeepsTheRunGoing(GameTestHelper h) {
        var p = player(h, 3); BlockPos water = p.blockPosition().below();
        try {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
                h.getLevel().setBlock(water.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
            p.setPos(water.getX() + .5, water.getY() + 1, water.getZ() + .5); p.fallDistance = 0;
            p.move(MoverType.SELF, new Vec3(0, -.3, 0));
            h.assertTrue(SpeedMovement.onWaterRun(p), "Standing on the water at a run");
            // Vanilla drops the sprint when only A, S or D is held (a dodge, a strafe): the run on the water keeps it.
            p.setDeltaMovement(Vec3.ZERO);
            h.assertTrue(SpeedMovement.keepsWaterRun(p, true), "Steering on the water keeps the sprint");
            p.setDeltaMovement(.6, 0, 0);
            h.assertTrue(SpeedMovement.keepsWaterRun(p, false), "A dodge's slide keeps the sprint with no key held");
            p.setDeltaMovement(.05, 0, 0);
            h.assertTrue(!SpeedMovement.keepsWaterRun(p, false), "Stopped with no key held, the runner may sink");
            p.setShiftKeyDown(true);
            h.assertTrue(!SpeedMovement.keepsWaterRun(p, true), "Crouching still dives");
            p.setShiftKeyDown(false);
            // A sprinting blow ends the sprint on land; on the water it would drop the runner in mid-fight.
            var dummy = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
            dummy.setPos(p.getX() + 1.2, p.getY(), p.getZ()); dummy.setNoAi(true); h.getLevel().addFreshEntity(dummy);
            p.setSprinting(true); p.charge(); p.attack(dummy);
            h.assertTrue(p.isSprinting(), "A punch on the water keeps the sprint");
            dummy.discard();
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.water_skid")
    public static void aSkidsVeryFirstPushKeepsTheRunnersFeetOnTheWater(GameTestHelper h) {
        var p = player(h, 3); BlockPos water = p.blockPosition().below();
        try {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
                h.getLevel().setBlock(water.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
            p.setPos(water.getX() + .5, water.getY() + 1, water.getZ() + .5); p.fallDistance = 0;
            p.move(MoverType.SELF, new Vec3(0, -.3, 0));
            h.assertTrue(SpeedMovement.onWaterRun(p), "Standing on the water at a run");
            // A client often moves on the first push alone, before the second arrives: level, it left them "in the air" for
            // a tick, vanilla dropped the sprint and the water let go.
            StyleMotion.skid(p, new Vec3(1.8, 0, 0), SpeedStyle.SIDE_TICKS);
            p.move(MoverType.SELF, p.getDeltaMovement());
            h.assertTrue(p.onGround(), "The first push presses down, so the feet stay on the water");
            h.assertTrue(SpeedMovement.keepsWaterRun(p, false), "So the run on the water is kept");
            h.succeed();
        } finally { StyleMotion.forget(p); SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.water_surfacing")
    public static void aSwimmerClimbsBackOntoTheWaterOnlyFromNearTheTopUnderOpenSky(GameTestHelper h) {
        var p = player(h, 3); BlockPos top = p.blockPosition();
        try {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 0; y++)
                h.getLevel().setBlock(top.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
            double surface = top.getY() + 8 / 9.0 + .001;
            p.setPos(top.getX() + .5, top.getY() + .1, top.getZ() + .5); p.baseTick();
            h.assertTrue(p.isInWater(), "The swimmer is in the water");
            h.assertTrue(Math.abs(SpeedMovement.surfacing(p) - surface) < .0001, "From just under the top, the surface is where the feet go");
            p.setPos(p.getX(), surface, p.getZ()); p.setDeltaMovement(0, .2, 0); p.setSprinting(true);
            for (int i = 0; i < 8; i++) { p.setDeltaMovement(p.getDeltaMovement().x, p.getDeltaMovement().y - .08, 0); p.move(MoverType.SELF, p.getDeltaMovement()); }
            h.assertTrue(Math.abs(p.getY() - surface) < .0001 && p.onGround(), "Once out, the bound lands back on the surface and holds");
            p.setPos(top.getX() + .5, top.getY() - .9, top.getZ() + .5); p.baseTick();
            h.assertTrue(Double.isNaN(SpeedMovement.surfacing(p)), "Too deep: swim up first");
            p.setPos(top.getX() + .5, top.getY() + .1, top.getZ() + .5); p.baseTick();
            h.getLevel().setBlock(top.above(), Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(Double.isNaN(SpeedMovement.surfacing(p)), "No climbing out under a ceiling");
            h.getLevel().setBlock(top.above(), Blocks.AIR.defaultBlockState(), 2);
            p.setShiftKeyDown(true);
            h.assertTrue(Double.isNaN(SpeedMovement.surfacing(p)), "Crouching stays under");
            p.setShiftKeyDown(false);
            PlayerProgressionService.setLevel(p, 2); SpeedService.tickRunner(p);
            h.assertTrue(Double.isNaN(SpeedMovement.surfacing(p)), "Level two cannot run on water");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.water_limits")
    public static void waterRunningRespectsLevelCrouchingLongFallsLavaAndPowerRemoval(GameTestHelper h) {
        var p = player(h, 2); BlockPos water = p.blockPosition().below();
        var state = Blocks.WATER.defaultBlockState(); h.getLevel().setBlock(water, state, 2);
        try {
            h.assertTrue(state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "Level two cannot run on water");
            PlayerProgressionService.setLevel(p, 3); SpeedService.tickRunner(p);
            h.assertTrue(!state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "Level three gains surface support");
            p.setShiftKeyDown(true);
            h.assertTrue(state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "Crouching lets the player dive");
            p.setShiftKeyDown(false); p.fallDistance = 10;
            h.assertTrue(state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "Long falls still enter water normally");
            p.fallDistance = 0;
            h.assertTrue(Blocks.LAVA.defaultBlockState().getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "No lava running");
            SpeedService.stop(p);
            h.assertTrue(state.getCollisionShape(h.getLevel(), water, CollisionContext.of(p)).isEmpty(), "Disabling Accelerate removes support");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.fast_food")
    public static void acceleratedFoodFinishesInEightTicksAndConsumesExactlyOneItem(GameTestHelper h) {
        var p = player(h, 1);
        try {
            p.setSprinting(false); p.getFoodData().setFoodLevel(10);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
            p.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i < 7; i++) p.foodTick();
            h.assertTrue(p.getMainHandItem().getCount() == 2 && p.isUsingItem(), "Meal must not finish early");
            p.foodTick();
            h.assertTrue(p.getMainHandItem().getCount() == 1 && !p.isUsingItem() && p.getFoodData().getFoodLevel() == 14,
                    "Eight accelerated ticks consume one apple and apply normal hunger exactly once");
            for (Item item : new Item[]{Items.BOW, Items.POTION, Items.MILK_BUCKET}) {
                var event = new LivingEntityUseItemEvent.Tick(p, new ItemStack(item), 20); SpeedEvents.eat(event);
                h.assertTrue(event.getDuration() == 20, "Non-food items keep their normal use duration");
            }
            p.startUsingItem(InteractionHand.MAIN_HAND); p.foodTick();
            SpeedService.stop(p); int remaining = p.getUseItemRemainingTicks(); p.foodTick();
            h.assertTrue(p.getUseItemRemainingTicks() == remaining - 1, "Stopping Accelerate restores normal eating speed mid-meal");
            h.succeed();
        } finally { p.stopUsingItem(); SpeedService.forget(p); }
    }
}
