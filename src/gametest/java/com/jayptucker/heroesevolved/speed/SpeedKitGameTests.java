package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Blitz chains, Snatch, Cyclone, Lightspeed, and what running fast does on its own. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedKitGameTests {
    private static ServerPlayer runner(GameTestHelper h, int tier) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "speedkit-test")) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, tier);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired();
        mob.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** Runs {@code ticks} ticks of real movement, {@code step} blocks along +x each. */
    private static void run(ServerPlayer p, int ticks, double step) {
        SpeedService.toggle(p); p.setSprinting(true);
        for (int i = 0; i < ticks; i++) { p.setPos(p.position().add(step, 0, 0)); SpeedService.tickRunner(p); }
    }

    @GameTest(template = "rewind_empty", batch = "speedkit.cyclone", timeoutTicks = 90)
    public static void cycloneCarriesEnemiesThenLetsGo(GameTestHelper h) {
        var p = runner(h, 4);
        var caught = mob(h, EntityType.PILLAGER, p, 3, 0);
        h.assertTrue(SpeedKit.cyclone(p, 4) && SpeedKit.cycloning(p) && SpeedService.hasWhirlwind(p), "The cyclone starts");
        h.assertTrue(!SpeedKit.cyclone(p, 4), "One at a time");
        h.runAfterDelay(25, () -> {
            h.assertTrue(caught.getHealth() < 100, "Caught enemies are hurt as the wind carries them");
            h.runAfterDelay(SpeedKit.CYCLONE_TICKS - 25 + 3, () -> {
                try {
                    h.assertTrue(!SpeedKit.cycloning(p), "After three seconds it breaks");
                    h.succeed();
                } finally { caught.discard(); SpeedService.forget(p); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "speedkit.running")
    public static void runningFastTakesWhatYouPassAndCountsTowardTheTrial(GameTestHelper h) {
        var p = runner(h, 5);
        try {
            // Run back and forth over the same ground, so the runner never leaves this test's space
            // (a time stop in a neighbouring test would otherwise freeze it).
            SpeedService.toggle(p); p.setSprinting(true);
            for (int i = 0; i < 40; i++) { p.setPos(p.position().add(i % 2 == 0 ? 1.0 : -1.0, 0, 0)); SpeedService.tickRunner(p); }
            h.assertTrue(SpeedService.momentum(p) == 100, "Real movement builds Momentum to 100");
            h.assertTrue(EvolutionTrials.progress(p, "superspeed") >= 20, "Distance run counts toward the Evolved trial");
            var bystander = mob(h, EntityType.PILLAGER, p, 1.5, 0);
            // Run on past it over a few ticks, the way a runner actually passes someone.
            Wake.of(p);
            for (int i = 0; i < 4 && bystander.getHealth() >= 100; i++) {
                p.setPos(p.position().add(0.5, 0, 0));
                SpeedService.tickRunner(p);
                Wake.tickAll(h.getLevel().getServer().overworld().getGameTime());
            }
            h.assertTrue(bystander.getHealth() < 100, "Whatever you run past is brushed, and falls in: momentum=" + SpeedService.momentum(p)
                    + " active=" + SpeedService.active(p) + " dist=" + p.distanceTo(bystander) + " health=" + bystander.getHealth()
                    + " alive=" + bystander.isAlive() + " stopped=" + com.jayptucker.heroesevolved.time.TimeStopService.isStopped(bystander)
                    + " frozen=" + com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(bystander) + " invuln=" + bystander.invulnerableTime);
            bystander.discard();
            h.succeed();
        } finally { SpeedService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "speedkit.trial")
    public static void superspeedHasItsOwnEvolvedTrial(GameTestHelper h) {
        h.assertTrue(EvolutionTrials.special("superspeed") && EvolutionTrials.trial("superspeed").goal() == 20000,
                "Superspeed evolves by running 20 km");
        h.succeed();
    }

    /** {@code ticks} moves of a runner's stride along +x, on the ground and sprinting; returns where they end up. */
    private static Vec3 stride(ServerPlayer p, int ticks, double step) {
        for (int i = 0; i < ticks; i++) {
            p.setSprinting(true);
            p.setOnGround(true);
            p.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(step, -.0784, 0));
        }
        return p.position();
    }

    /**
     * Trello, December 2026: a speedster running up stairs crawled up them at half a block a tick (a block on full-block
     * steps), whatever their pace, because a step-up climbs one tread a tick. With Accelerate on they climb at their
     * running pace; a wall is still a wall.
     */
    @GameTest(template = "cryo_rework_arena", batch = "speedkit.stairs")
    public static void aRunnerClimbsStairsAtTheirRunningPace(GameTestHelper h) {
        var p = runner(h, 5);
        var level = h.getLevel();
        BlockPos foot = p.blockPosition();
        for (int x = -2; x <= 16; x++) {
            level.setBlockAndUpdate(foot.offset(x, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            for (int y = 0; y < 14; y++) level.setBlockAndUpdate(foot.offset(x, y, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        for (int i = 0; i < 10; i++) {
            for (int y = 0; y < i; y++) level.setBlockAndUpdate(foot.offset(3 + i, y, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(foot.offset(3 + i, i, 0), net.minecraft.world.level.block.Blocks.OAK_STAIRS.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST));
        }
        Vec3 start = p.position();
        try {
            p.setSprinting(true);
            Vec3 walked = stride(p, 5, 1.6);
            h.assertTrue(walked.x - start.x < 4.5, "Without Accelerate the step-up climbs a tread a tick (" + (walked.x - start.x) + " blocks)");
            p.setPos(start);
            SpeedService.toggle(p); p.setSprinting(true);
            Vec3 ran = stride(p, 5, 1.6);
            h.assertTrue(ran.x - start.x > 7.5, "A runner covers the stairs at their pace (" + (ran.x - start.x) + " blocks in five strides)");
            h.assertTrue(ran.y - start.y >= 4.5, "and climbs them as they go (" + (ran.y - start.y) + " blocks up)");
            h.assertTrue(level.noCollision(p, p.getBoundingBox().deflate(.01)), "never inside the steps");
            // A wall is not a staircase: three blocks high, a runner stops at it.
            p.setPos(start);
            for (int y = 0; y < 3; y++) level.setBlockAndUpdate(foot.offset(2, y, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            Vec3 stopped = stride(p, 2, 1.6);
            h.assertTrue(stopped.x - start.x < 1.5 && Math.abs(stopped.y - start.y) < .01, "A wall still stops the run (" + (stopped.x - start.x) + ")");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "speedkit.vibrate")
    public static void aWallStopsEvenAFullMomentumRun(GameTestHelper h) {
        var p = runner(h, 4);
        for (int y = 2; y <= 4; y++) for (int z = 2; z <= 4; z++)
            h.getLevel().setBlock(h.absolutePos(new BlockPos(5, y, z)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        try {
            p.setYRot(-90);
            SpeedService.redline(p); p.setSprinting(true);
            // One stride east at full Momentum, then straight into a wall one block thick: no phasing through it.
            p.setPos(p.position().add(1, 0, 0)); SpeedService.tickRunner(p);
            double before = p.getX();
            SpeedService.tickRunner(p);
            h.assertTrue(p.getX() < h.absolutePos(new BlockPos(5, 2, 3)).getX(), "Still this side of the stone: " + before + " -> " + p.getX());
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
}
