package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.radiation.MeltdownFieldGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Cyclone's speed, set with the scroll wheel; a vacuum when it's run backwards, a tornado when it's held, never round a reactor. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CycloneSpeedGameTests {
    private static ServerPlayer runner(GameTestHelper h) {
        ServerPlayer p = MeltdownFieldGameTests.player(h, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(16, 2, 16))), ModAbilities.SUPERSPEED_ID);
        PlayerProgressionService.setLevel(p, 5);
        com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, 999);
        return p;
    }

    private static Pillager target(GameTestHelper h) {
        Pillager t = EntityType.PILLAGER.create(h.getLevel());
        t.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(19, 2, 16))));
        h.getLevel().addFreshEntity(t);
        return t;
    }

    private static void slowTo(ServerPlayer p, int speed) {
        for (int i = 0; i < 8 && SpeedKit.cycloneSpeed(p) > speed; i++) SpeedKit.cycloneSpeed(p, -1);
    }

    private static void done(ServerPlayer p, Entity... others) {
        SpeedKit.forget(p);
        for (Entity e : others) {
            if (e instanceof ServerPlayer other) other.serverLevel().removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
            else if (e != null) e.discard();
        }
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 240, batch = "speed.cyclone.vacuum")
    public static void aCycloneRunBackwardsIsAVacuum(GameTestHelper h) {
        ServerPlayer p = runner(h);
        Pillager t = target(h);
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true, true), "The Cyclone starts");
            h.assertTrue(SpeedKit.cycloneSpeed(p) == SpeedService.maximumSpeedStep(p), "It starts at their run setting (their fastest, with Accelerate off)");
            SpeedKit.cycloneSpeed(p, 1);
            h.assertTrue(SpeedKit.cycloneSpeed(p) == SpeedService.maximumSpeedStep(p), "Never faster than their fastest run setting");
            slowTo(p, 1);
            h.assertTrue(SpeedKit.cycloneSpeed(p) == 1 && SpeedKit.vacuum(p), "Run backwards, it's a vacuum, whatever its speed");
        } catch (RuntimeException e) { done(p, t); throw e; }
        double y = t.getY();
        h.runAfterDelay(SpeedKit.VACUUM_GASP / 2, () -> {
            try {
                h.assertTrue(t.getAirSupply() < t.getMaxAirSupply() / 2, "Whatever is caught can't breathe: air " + t.getAirSupply());
            } catch (RuntimeException e) { done(p, t); throw e; }
        });
        h.runAfterDelay(SpeedKit.VACUUM_TICKS - 5, () -> {
            try {
                h.assertTrue(!SpeedKit.tornado(p), "Held past the moment a fast one rises, a vacuum never does");
                h.assertTrue(t.isDeadOrDying(), "Held, the vacuum suffocates what it holds: the pillager has " + t.getHealth());
                h.assertTrue(t.getY() - y < 0.5, "And it isn't lifted");
                h.succeed();
            } finally { done(p, t); }
        });
    }

    /** The vacuum's choking: drowning in the air, credited to the runner. */
    private static boolean choked(LivingEntity t, ServerPlayer by) {
        DamageSource last = t.getLastDamageSource();
        return last != null && last.is(DamageTypes.DROWN) && last.getEntity() == by;
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 160, batch = "speed.cyclone.vacuum_tap")
    public static void aTappedVacuumChokesTheLivingAndTheUndeadAlike(GameTestHelper h) {
        ServerPlayer p = runner(h);
        Pillager t = target(h);
        // A husk doesn't breathe (it never drowns) and doesn't burn in daylight, so any harm it takes is the vacuum's.
        Husk husk = EntityType.HUSK.create(h.getLevel());
        husk.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(16, 2, 19))));
        husk.setNoAi(true);
        h.getLevel().addFreshEntity(husk);
        try {
            h.assertTrue(husk.canBreatheUnderwater(), "The undead don't breathe");
            h.assertTrue(SpeedKit.cyclone(p, 5, false, true), "The Cyclone starts, tapped");
            slowTo(p, 1);
            h.assertTrue(SpeedKit.vacuum(p), "Run backwards: a vacuum");
        } catch (RuntimeException e) { done(p, t, husk); throw e; }
        float harm = 1.0F + 5 * 0.25F;
        h.runAfterDelay(SpeedKit.CYCLONE_TICKS - 4, () -> {
            try {
                h.assertTrue(SpeedKit.vacuum(p), "A tapped vacuum still runs out its three seconds");
                h.assertTrue(t.getAirSupply() <= 0, "The pillager's breath is gone: air " + t.getAirSupply());
                h.assertTrue(SpeedKit.airless(p, husk) >= SpeedKit.VACUUM_GASP, "The husk has been held without air: "
                        + SpeedKit.airless(p, husk) + " ticks");
                for (LivingEntity e : new LivingEntity[] {t, husk}) {
                    float lost = e.getMaxHealth() - e.getHealth();
                    h.assertTrue(lost >= 2 * harm - 0.01F, "Even tapped, the vacuum chokes " + e.getName().getString()
                            + " every half second once its air is gone: lost " + lost);
                    h.assertTrue(choked(e, p), "It chokes " + e.getName().getString() + " (drowning in the air, credited to the runner), not "
                            + (e.getLastDamageSource() == null ? "nothing" : e.getLastDamageSource().getMsgId()));
                }
                h.succeed();
            } finally { done(p, t, husk); }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 240, batch = "speed.cyclone.tornado")
    public static void aHeldCycloneRisesAndLettingGoBringsItDown(GameTestHelper h) {
        ServerPlayer p = runner(h);
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts, fast");
        } catch (RuntimeException e) { done(p); throw e; }
        h.runAfterDelay(SpeedKit.TORNADO_HOLD + 5, () -> {
            try {
                h.assertTrue(SpeedKit.tornado(p), "Fast and held: it rises into a tornado");
                SpeedKit.releaseCyclone(p);
                h.assertTrue(!SpeedKit.tornado(p) && !SpeedKit.cycloning(p), "Let go of before it's anchored, it breaks");
                h.succeed();
            } finally { done(p); }
        });
    }

    /** The shared lap schedule: faster settings lap faster, and a change of setting carries on from where the runner is. */
    @GameTest(template = "cryo_rework_arena", timeoutTicks = 40, batch = "speed.cyclone.laps")
    public static void theLapScheduleFollowsTheSetting(GameTestHelper h) {
        var slow = CycloneGeometry.Laps.start(0, 1);
        var fast = CycloneGeometry.Laps.start(0, 6);
        h.assertTrue(CycloneGeometry.lapSpeed(1) < CycloneGeometry.LAP_SPEED && CycloneGeometry.lapSpeed(3) == CycloneGeometry.LAP_SPEED
                && CycloneGeometry.lapSpeed(6) > 2 * CycloneGeometry.LAP_SPEED, "Setting 3 keeps the old pace; 1 is slower, 6 more than twice as fast");
        h.assertTrue(fast.angle(60) - fast.angle(40) > 3 * (slow.angle(60) - slow.angle(40)), "Flat out, the top setting laps over three times as fast");
        var changed = slow.toward(20, CycloneGeometry.lapSpeed(6));
        h.assertTrue(Math.abs(changed.angle(20) - slow.angle(20)) < 1e-4 && Math.abs(changed.omega(20) - slow.omega(20)) < 1e-4,
                "A change of setting starts from where the runner is and how fast they are going");
        h.assertTrue(changed.omega(21) - changed.omega(20) <= CycloneGeometry.ACCEL + 1e-4, "And speeds up at the shared rate, not at once");
        h.assertTrue(Math.abs(changed.omega(40) - CycloneGeometry.lapSpeed(6)) < 1e-4, "Until it reaches the new pace");
        h.succeed();
    }

    /** In play: the body really laps faster once the setting is scrolled up, on the schedule, without a jump. */
    @GameTest(template = "cryo_rework_arena", timeoutTicks = 120, batch = "speed.cyclone.laps")
    public static void scrollingUpRunsTheBodyFaster(GameTestHelper h) {
        ServerPlayer p = runner(h);
        Vec3 center = p.position();
        double[] last = {Double.NaN}, slowRun = {0}, fastRun = {0}, biggest = {0};
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts");
            slowTo(p, 1);
        } catch (RuntimeException e) { done(p); throw e; }
        long[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            double angle = Math.atan2(p.getZ() - center.z, p.getX() - center.x);
            if (!Double.isNaN(last[0]) && tick[0] > 8) {
                double step = ((angle - last[0]) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
                biggest[0] = Math.max(biggest[0], step);
                if (tick[0] > 10 && tick[0] <= 20) slowRun[0] += step;
                if (tick[0] > 45 && tick[0] <= 55) fastRun[0] += step;
            }
            last[0] = angle;
            if (tick[0] == 22) for (int i = 0; i < 8; i++) SpeedKit.cycloneSpeed(p, 1);
        });
        h.runAfterDelay(60, () -> {
            try {
                h.assertTrue(SpeedKit.cycloneSpeed(p) == SpeedService.maximumSpeedStep(p), "Scrolled up to their fastest");
                h.assertTrue(SpeedKit.cycloneSpeed(p) > 0, "The laps were never blocked");
                h.assertTrue(slowRun[0] > 2.0 && slowRun[0] < 3.2, "At setting 1 the body laps slowly: " + slowRun[0] + " radians in ten ticks");
                h.assertTrue(fastRun[0] > 2.5 * slowRun[0], "Scrolled up, the body laps far faster: " + fastRun[0] + " against " + slowRun[0]);
                h.assertTrue(biggest[0] < 1.0, "Never more than the top pace in a tick, so it never jumps: " + biggest[0]);
                h.assertTrue(Math.abs(p.position().subtract(center).horizontalDistance() - SpeedKit.CYCLONE_RADIUS) < 0.05,
                        "And the body is on the ring, where it is drawn");
                h.succeed();
            } finally { done(p); }
        });
    }

    /** Any step at all ended the laps (Trello, December 2026). A rise of one or two blocks is run over now. */
    @GameTest(template = "cryo_rework_arena", timeoutTicks = 80, batch = "speed.cyclone.ground")
    public static void theLapsRunOverStepsOfOneOrTwoBlocks(GameTestHelper h) {
        // A two-block shelf across the ring's east side and a one-block step across its west.
        for (int x = 21; x <= 24; x++) for (int z = 12; z <= 20; z++) for (int y = 2; y <= 3; y++)
            h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        for (int x = 8; x <= 11; x++) for (int z = 12; z <= 20; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        ServerPlayer p = runner(h);
        double base = p.getY();
        double[] high = {base};
        boolean[] stepped = {false};
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts");
        } catch (RuntimeException e) { done(p); throw e; }
        h.onEachTick(() -> {
            high[0] = Math.max(high[0], p.getY());
            if (p.getX() < h.absolutePos(new BlockPos(12, 0, 0)).getX() && Math.abs(p.getY() - (base + 1)) < .05) stepped[0] = true;
        });
        h.runAfterDelay(40, () -> {
            try {
                h.assertTrue(SpeedKit.cycloning(p), "Steps of one and two blocks don't stop the laps");
                h.assertTrue(Math.abs(high[0] - (base + 2)) < .05, "The runner climbs onto the two-block shelf: " + (high[0] - base));
                h.assertTrue(stepped[0], "And runs over the one-block step on the far side");
                h.succeed();
            } finally { done(p); }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 60, batch = "speed.cyclone.wall")
    public static void aWallTallerThanTwoBlocksStillEndsTheLaps(GameTestHelper h) {
        for (int z = 12; z <= 20; z++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(22, y, z), Blocks.STONE);
        ServerPlayer p = runner(h);
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts");
        } catch (RuntimeException e) { done(p); throw e; }
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(!SpeedKit.cycloning(p), "A three-block wall across the ring ends the laps safely");
                h.succeed();
            } finally { done(p); }
        });
    }

    /** Wind puts fire out (Trello, November 2026): a speedster rushing through it, and a Cyclone's ring. */
    @GameTest(template = "cryo_rework_arena", timeoutTicks = 20, batch = "speed.fire.rush")
    public static void rushingThroughFireBlowsItOut(GameTestHelper h) {
        ServerPlayer p = runner(h);
        BlockPos path = new BlockPos(18, 2, 16), walked = new BlockPos(16, 2, 20);
        try {
            h.setBlock(path, Blocks.FIRE);
            h.setBlock(walked, Blocks.FIRE);
            Vec3 start = p.position();
            com.jayptucker.heroesevolved.ability.service.Elements.rush(p, start, start.add(3, 0, 0));
            h.assertTrue(!h.getBlockState(path).is(Blocks.FIRE), "Fire on a speedster's path is blown out");
            com.jayptucker.heroesevolved.ability.service.Elements.rush(p, start.add(0, 0, 3.8), start.add(0, 0, 4));
            h.assertTrue(h.getBlockState(walked).is(Blocks.FIRE), "A walking pace doesn't put it out");
            h.succeed();
        } finally { done(p); }
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 40, batch = "speed.fire.cyclone")
    public static void aCycloneBlowsOutFireInItsRing(GameTestHelper h) {
        // One fire inside the ring and one right on the runner's path.
        BlockPos inside = new BlockPos(19, 2, 16), onPath = new BlockPos(16, 2, 9);
        h.setBlock(inside, Blocks.FIRE);
        h.setBlock(onPath, Blocks.FIRE);
        ServerPlayer p = runner(h);
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts");
        } catch (RuntimeException e) { done(p); throw e; }
        h.runAfterDelay(15, () -> {
            try {
                h.assertTrue(!h.getBlockState(inside).is(Blocks.FIRE), "Fire inside the ring is blown out");
                h.assertTrue(!h.getBlockState(onPath).is(Blocks.FIRE), "Fire on the path is blown out too");
                h.assertTrue(SpeedKit.cycloning(p), "And the laps carry on through where it was");
                h.succeed();
            } finally { done(p); }
        });
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 240, batch = "speed.cyclone.reactor")
    public static void noTornadoRoundAReactor(GameTestHelper h) {
        ServerPlayer p = runner(h);
        ServerPlayer reactor = MeltdownFieldGameTests.player(h, p.position().add(3, 0, 0), ModAbilities.RADIATION_ID);
        try {
            h.assertTrue(SpeedKit.cyclone(p, 5, true), "The Cyclone starts, fast");
        } catch (RuntimeException e) { done(p, reactor); throw e; }
        h.runAfterDelay(SpeedKit.TORNADO_HOLD + 5, () -> {
            try {
                h.assertTrue(!SpeedKit.tornado(p) && SpeedKit.cycloneSpeed(p) > 0, "A radioactive player in the ring keeps it a ring");
                h.succeed();
            } finally { done(p, reactor); }
        });
    }
}
