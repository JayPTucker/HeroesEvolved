package com.jayptucker.heroesevolved.cryo;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.cryo.CryoReworkGameTests.clean;
import static com.jayptucker.heroesevolved.cryo.CryoReworkGameTests.player;

/**
 * Glacier Ride, reworked (Trello, November 2026: "make it ten times cooler"): momentum that builds and coasts, the
 * double-tap leap the glacier catches, ramming threats at speed, and the launch on letting go. Fake players are not
 * ticked by the level, so each test ticks the ride and moves the body itself, as the client would.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GlacierRideGameTests {
    private GlacierRideGameTests() {}

    /** A long stone floor down the arena, so a fast ride stays on ground it can freeze. */
    private static void floor(GameTestHelper h) {
        for (BlockPos pos : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(11, 1, 79))))
            h.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
    }

    private static void ride(ServerPlayer p, float forward) {
        if (!CryoRideService.isRiding(p)) return;
        CryoRideService.input(p, forward, 0, false, false, false);
        CryoRideService.tick(p);
        p.move(MoverType.SELF, p.getDeltaMovement());
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 120, batch = "cryo.ride_momentum")
    public static void momentumBuildsCoastsAndBrakes(GameTestHelper h) {
        floor(h);
        ServerPlayer p = player(h, 3, true);
        h.assertTrue(CryoRideService.glide(.5, 1, false, false, true, 0) > CryoRideService.glide(.5, 1, false, false, false, 0)
                        && CryoRideService.glide(.5, 1, false, true, false, 0) < .5
                        && CryoRideService.glide(.5, 1, true, false, false, 0) < .45,
                "Downhill builds momentum faster, climbing and braking spend it");
        h.assertTrue(CryoRideService.toggle(p, 5), "The ride starts on stone");
        double[] early = {0};
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            if (tick[0] <= 60) ride(p, 1);
            else if (tick[0] <= 66) ride(p, 0);
            else ride(p, -1);
            if (tick[0] == 10) early[0] = p.getDeltaMovement().horizontalDistance();
            try {
                if (tick[0] == 60) {
                    double late = p.getDeltaMovement().horizontalDistance();
                    h.assertTrue(CryoRideService.glide(p) > .5 && late > early[0] * 1.2,
                            "Holding a line builds momentum: glide=" + CryoRideService.glide(p) + " speed " + early[0] + " -> " + late);
                }
                if (tick[0] == 66) h.assertTrue(CryoRideService.isRiding(p) && p.getDeltaMovement().horizontalDistance() > .3,
                        "Letting go of the keys coasts on the momentum (" + p.getDeltaMovement().horizontalDistance() + ")");
                if (tick[0] == 78) {
                    h.assertTrue(CryoRideService.isRiding(p) && p.getDeltaMovement().horizontalDistance() < .08 && CryoRideService.glide(p) == 0,
                            "Back brakes to a stop and spends the momentum (" + p.getDeltaMovement().horizontalDistance() + ")");
                    clean(p);
                    h.succeed();
                }
            } catch (RuntimeException failure) { clean(p); throw failure; }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 100, batch = "cryo.ride_leap")
    public static void doubleTapLeapArcsAndTheGlacierCatchesIt(GameTestHelper h) {
        floor(h);
        ServerPlayer p = player(h, 3, true);
        h.assertTrue(CryoRideService.toggle(p, 5), "The ride starts on stone");
        double takeoff = p.getY();
        double[] peak = {takeoff};
        int[] tick = {0}, landed = {-1};
        h.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 10) {
                CryoRideService.leap(p);
                ride(p, 1);
                h.assertTrue(CryoRideService.isLeaping(p), "A double-tapped Space leaps");
                return;
            }
            ride(p, 1);
            peak[0] = Math.max(peak[0], p.getY());
            if (tick[0] > 10 && landed[0] < 0 && !CryoRideService.isLeaping(p)) landed[0] = tick[0];
            if (landed[0] > 0 && tick[0] == landed[0] + 3) {
                try {
                    h.assertTrue(peak[0] >= takeoff + 2, "The leap arcs well above the ribbon (peak " + (peak[0] - takeoff) + ")");
                    h.assertTrue(landed[0] - 10 >= 10 && landed[0] - 10 <= 40, "It is a real arc, not a hop: " + (landed[0] - 10) + " ticks");
                    h.assertTrue(CryoRideService.isRiding(p) && Math.abs(p.getY() - takeoff) < .6,
                            "The glacier catches the rider at take-off height and the ride goes on (" + (p.getY() - takeoff) + ")");
                    BlockPos under = BlockPos.containing(p.position().add(0, -.08, 0));
                    h.assertTrue(FrostConstructBlock.isFrost(h.getLevel().getBlockState(under))
                                    || FrostConstructBlock.isFrost(h.getLevel().getBlockState(under.below())),
                            "Real ice is under the landing");
                    h.succeed();
                } finally { clean(p); }
            }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 60, batch = "cryo.ride_ram")
    public static void atSpeedTheRiderRamsAThreatInTheLane(GameTestHelper h) {
        floor(h);
        ServerPlayer p = player(h, 3, true);
        var foe = EntityType.PILLAGER.create(h.getLevel());
        foe.setNoAi(true); foe.setPersistenceRequired();
        foe.setPos(p.position().add(0, 0, 14));
        h.getLevel().addFreshEntity(foe);
        float health = foe.getHealth();
        h.assertTrue(CryoRideService.toggle(p, 5), "The ride starts on stone");
        CryoRideService.changeSpeed(p, 1);
        CryoRideService.changeSpeed(p, 1);
        h.assertTrue(CryoRideService.speedStep(p) == 3, "Level 5 reaches the third speed step");
        h.onEachTick(() -> ride(p, 1));
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(foe.getHealth() <= health - CryoRideService.RAM_DAMAGE + .01F,
                        "The pillager in the lane is struck (" + health + " -> " + foe.getHealth() + ")");
                h.assertTrue(CryoService.frostAmount(foe) > 0, "A ram chills what it strikes");
                h.succeed();
            } finally { foe.discard(); clean(p); }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 40, batch = "cryo.ride_launch")
    public static void lettingGoAtSpeedLaunchesTheRider(GameTestHelper h) {
        floor(h);
        ServerPlayer p = player(h, 3, true);
        p.setNoGravity(false); p.setOnGround(true);
        h.assertTrue(CryoRideService.toggle(p, 5), "The ride starts on stone");
        CryoRideService.changeSpeed(p, 1);
        CryoRideService.changeSpeed(p, 1);
        h.onEachTick(() -> ride(p, 1));
        h.runAfterDelay(12, () -> {
            try {
                double speed = p.getDeltaMovement().horizontalDistance();
                h.assertTrue(speed >= CryoRideService.LAUNCH_SPEED, "Fast enough to launch (" + speed + ")");
                CryoRideService.release(p);
                h.assertTrue(!CryoRideService.isRiding(p) && !p.isNoGravity(), "Letting go ends the ride and gives gravity back");
                h.assertTrue(p.getDeltaMovement().y >= CryoRideService.LAUNCH_LIFT - .01
                                && p.getDeltaMovement().horizontalDistance() >= CryoRideService.LAUNCH_SPEED,
                        "The lip throws the rider on and up: " + p.getDeltaMovement());
                h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "They sail down under Slow Falling");
                h.succeed();
            } finally { clean(p); }
        });
    }
}
