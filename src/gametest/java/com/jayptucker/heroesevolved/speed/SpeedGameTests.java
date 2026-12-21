package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "speed-test")) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, 5); return p;
    }
    @GameTest(template="rewind_empty", batch="speed.stride")
    public static void sprintBoostIsControlledAndNeverStacksOrSurvivesRevocation(GameTestHelper h) {
        var p = player(h);
        try {
            var movement = p.getAttribute(Attributes.MOVEMENT_SPEED);
            double normal = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SpeedService.toggle(p); SpeedService.tickRunner(p);
            h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) == normal, "Walking should keep normal precision");
            SpeedService.changeSpeed(p, -1);
            p.setSprinting(true); SpeedService.tickRunner(p);
            double fast = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            h.assertTrue(movement.getModifier(SpeedService.STRIDE).amount() == 7,
                    "A new tier-five run starts at 8x, and scrolling while walking cannot change it");
            SpeedService.tickRunner(p); h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) == fast, "Modifier must not stack every tick");

            SpeedService.changeSpeed(p, Integer.MIN_VALUE);
            SpeedService.tickRunner(p);
            h.assertTrue(movement.getModifier(SpeedService.STRIDE).amount() == 6,
                    "A large scroll amount lowers the sprint by exactly one setting");
            for (int i = 0; i < 6; i++) SpeedService.changeSpeed(p, -1);
            SpeedService.tickRunner(p);
            h.assertTrue(movement.getModifier(SpeedService.STRIDE).amount() == 1,
                    "The slowest setting stays at 2x even when scrolling below it");

            int[] unlockLevels = {1, 3, 6, 10, 15};
            for (int i = 0; i < unlockLevels.length; i++) {
                PlayerProgressionService.setPowerLevel(p, unlockLevels[i]);
                for (int notch = 0; notch < 6; notch++) SpeedService.changeSpeed(p, 1);
                SpeedService.tickRunner(p);
                h.assertTrue(movement.getModifier(SpeedService.STRIDE).amount() == 3 + i,
                        "Scrolling cannot exceed the speed unlocked at Power Level " + unlockLevels[i]);
            }
            PlayerProgressionService.setPowerLevel(p, 1);
            SpeedService.tickRunner(p);
            h.assertTrue(movement.getModifier(SpeedService.STRIDE).amount() == 3,
                    "Losing levels clamps the selected running speed without a new scroll");

            p.setShiftKeyDown(true); SpeedService.tickRunner(p);
            h.assertTrue(!p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SpeedService.STRIDE), "Crouching must restore precision");
            p.setShiftKeyDown(false); p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()); SpeedService.tickRunner(p);
            h.assertTrue(!SpeedService.active(p) && !p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SpeedService.STRIDE), "Power removal must clear speed");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.collision")
    public static void quickstepCannotTunnelThroughAWallOrResetAFall(GameTestHelper h) {
        var p = player(h);
        try {
            Vec3 from = p.position(); BlockPos wall = p.blockPosition().south(3);
            for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x++) h.getLevel().setBlockAndUpdate(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState());
            p.fallDistance = 18; p.setDeltaMovement(0, -1, 0);
            h.assertTrue(SpeedService.dash(p, 5), "Partial clear path should dash");
            h.assertTrue(p.getZ() < wall.getZ() && p.position().distanceToSqr(from) > 1, "Dash must stop before wall even with empty space beyond");
            h.assertTrue(p.fallDistance >= 18 && p.getDeltaMovement().y == -1, "Horizontal dash cannot erase a fall");
            h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.energy")
    public static void runningConsumesEnergyAndStopsWhenEmpty(GameTestHelper h) {
        var p = player(h);
        try {
            PlayerEnergyService.consumeUpTo(p, 10000); PlayerEnergyService.restore(p, 20); p.setSprinting(true); SpeedService.toggle(p);
            for (int i = 0; i < 20; i++) SpeedService.tickRunner(p);
            h.assertTrue(PlayerEnergyService.getEnergy(p) == 17, "Running must spend three stamina per second");
            PlayerEnergyService.consumeUpTo(p, 10000);
            for (int i = 0; i < 20; i++) SpeedService.tickRunner(p);
            h.assertTrue(SpeedService.active(p) && com.jayptucker.heroesevolved.energy.OverexertionService.straining(p),
                    "Past an empty bar the run over-exerts rather than ending");
            com.jayptucker.heroesevolved.energy.OverexertionService.collapse(p);
            for (int i = 0; i < 20; i++) SpeedService.tickRunner(p);
            h.assertTrue(!SpeedService.active(p) && !p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SpeedService.STRIDE), "A body that gives out ends the boost"); h.succeed();
        } finally { com.jayptucker.heroesevolved.energy.OverexertionService.forget(p); SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.toggle_budget")
    public static void rapidlyTogglingCannotAvoidRunningCost(GameTestHelper h) {
        var p = player(h);
        try {
            PlayerEnergyService.consumeUpTo(p, 10000); PlayerEnergyService.restore(p, 40); p.setSprinting(true);
            SpeedService.toggle(p); SpeedService.tickRunner(p); SpeedService.stop(p);
            SpeedService.toggle(p); SpeedService.tickRunner(p);
            h.assertTrue(PlayerEnergyService.getEnergy(p) == 34, "Every fresh running interval must be paid upfront"); h.succeed();
        } finally { SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.time")
    public static void movingRunnerOutrunsTimeButStandingAndColdDoNot(GameTestHelper h) {
        var p = player(h); var clock = player(h);
        clock.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        try {
            SpeedService.toggle(p); p.setSprinting(true); p.setPos(p.position().add(0, 0, .5)); SpeedService.tickRunner(p);
            TimeStopService.start(clock, 5);
            h.assertTrue(SpeedService.outrunsTime(p) && !TimeStopService.isStopped(p), "Moving speedster must outrun stopped time");
            p.setSprinting(false); h.assertTrue(TimeStopService.isStopped(p), "Standing speedster must still be vulnerable to time stop");
            TimeStopService.stop(clock); p.setSprinting(true); CryoService.freezeSolid(p, 80, clock);
            h.assertTrue(!SpeedService.outrunsTime(p), "Cold must defeat temporal speed resistance");
            SpeedService.tickRunner(p); h.assertTrue(!SpeedService.active(p), "Freezing must interrupt sprint boost"); h.succeed();
        } finally { CryoService.releaseEntity(p); TimeStopService.stop(clock); SpeedService.forget(p); SpeedService.forget(clock); }
    }
    @GameTest(template="rewind_empty", batch="speed.reflex")
    public static void reflexDodgeNeedsSpaceEnergyAndAProjectile(GameTestHelper h) {
        var p = player(h); var arrow = new Arrow(EntityType.ARROW, h.getLevel());
        try {
            var c = new AbilityUseContext(p, ModAbilities.SUPERSPEED_ID, 5, false);
            SpeedService.skill(c, 0); PlayerEnergyService.consumeUpTo(p, 10000); PlayerEnergyService.restore(p, 20);
            h.assertTrue(!SpeedService.dodge(p, p.damageSources().fall()), "Reflex must not provide generic invulnerability");
            Vec3 before = p.position(); var source = p.damageSources().arrow(arrow, null);
            h.assertTrue(SpeedService.dodge(p, source) && p.position().distanceToSqr(before) >= 2.25, "Projectile dodge must actually relocate the player");
            h.assertTrue(PlayerEnergyService.getEnergy(p) == 17 && !SpeedService.dodge(p, source), "Dodge spends energy and has a one-second interval"); h.succeed();
        } finally { arrow.discard(); SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.rescue")
    public static void rescueMovesBothBodiesAndMomentumStrikeDamagesItsTarget(GameTestHelper h) {
        var p = player(h); var villager = EntityType.VILLAGER.create(h.getLevel());
        villager.setPos(p.position().add(.9, 0, 0)); h.getLevel().addFreshEntity(villager);
        try {
            Vec3 from = p.position(), companion = villager.position();
            var c = new AbilityUseContext(p, ModAbilities.SUPERSPEED_ID, 5, false);
            h.assertTrue(SpeedService.skill(c, 2), "Contact rescue should activate");
            h.assertTrue(p.position().distanceToSqr(from) > 4 && villager.position().subtract(companion).distanceToSqr(p.position().subtract(from)) < .01, "Both travellers must move by the same safe displacement");
            villager.discard(); p.setPos(from);
            var enemy = EntityType.PILLAGER.create(h.getLevel()); enemy.setNoAi(true); enemy.setPos(from.add(0, 0, 5)); h.getLevel().addFreshEntity(enemy);
            try {
                float health = enemy.getHealth();
                h.assertTrue(SpeedService.skill(c, 1) && enemy.getHealth() < health && p.distanceToSqr(enemy) <= 9, "Momentum strike must close distance and damage a real mob");
            } finally { enemy.discard(); }
            h.succeed();
        } finally { villager.discard(); SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.flurry", timeoutTicks=30)
    public static void flurryDealsRepeatedHitsAndStopsOnIncapacitation(GameTestHelper h) {
        var p = player(h); var enemy = EntityType.PILLAGER.create(h.getLevel()); enemy.setNoAi(true); enemy.setPos(p.position().add(0, 0, 3)); h.getLevel().addFreshEntity(enemy);
        h.assertTrue(SpeedService.flurry(p, 2), "Aimed target should start a flurry");
        h.runAfterDelay(5, () -> {
            h.assertTrue(enemy.getHealth() <= enemy.getMaxHealth() - 6, "Several real hits should land over time");
            CryoService.freezeSolid(p, 80, null); float health = enemy.getHealth();
            h.runAfterDelay(5, () -> {
                try { h.assertTrue(enemy.getHealth() == health, "Frozen caster must stop attacking"); h.succeed(); }
                finally { CryoService.releaseEntity(p); enemy.discard(); SpeedService.forget(p); }
            });
        });
    }
    @GameTest(template="rewind_empty", batch="speed.momentum")
    public static void runningBuildsMomentumAndImpactConsumesIt(GameTestHelper h) {
        var p = player(h);
        try {
            SpeedService.toggle(p); p.setSprinting(true);
            for (int i = 0; i < 35; i++) { p.setPos(p.position().add(.2, 0, 0)); SpeedService.tickRunner(p); }
            h.assertTrue(SpeedService.momentum(p) == 100, "Real movement must build full momentum");
            h.assertTrue(SpeedService.consumeImpact(p, true) == 4 && SpeedService.momentum(p) == 0, "PvP bonus is capped and consumes charge");
            h.assertTrue(SpeedService.consumeImpact(p, true) == 0, "Cannot repeat free charged hits");
            SpeedService.redline(p);
            h.assertTrue(SpeedService.momentum(p) == 100 && SpeedService.consumeImpact(p, false) == 12, "Redline immediately primes a stronger PvE impact"); h.succeed();
        } finally { SpeedService.forget(p); }
    }
    private static net.minecraft.world.entity.monster.Pillager dummy(GameTestHelper h, Vec3 at) {
        var enemy = EntityType.PILLAGER.create(h.getLevel()); enemy.setNoAi(true); enemy.setPos(at); h.getLevel().addFreshEntity(enemy); return enemy;
    }
    @GameTest(template="rewind_empty", batch="speed.impact")
    public static void aPunchAtSpeedHitsHarderAndBlastsTheTargetAlongTheRun(GameTestHelper h) {
        var p = player(h); var still = dummy(h, p.position().add(-2, 0, 0));
        try {
            SpeedService.toggle(p);
            still.hurt(p.damageSources().playerAttack(p), 1);
            h.assertTrue(still.getMaxHealth() - still.getHealth() == 1, "A standing punch gets no impact");
            p.setSprinting(true);
            for (int i = 0; i < 4; i++) { p.setPos(p.position().add(0, 0, 1.5)); SpeedService.tickRunner(p); }
            h.assertTrue(SpeedService.momentum(p) < SpeedService.AURA_MOMENTUM, "Only the running speed is under test");
            var enemy = dummy(h, p.position().add(0, 0, 1.5));
            enemy.hurt(p.damageSources().playerAttack(p), 1);
            float dealt = enemy.getMaxHealth() - enemy.getHealth();
            h.assertTrue(dealt > 5, "A running punch must land far harder, dealt " + dealt);
            SpeedService.applyImpacts(h.getLevel().getGameTime());
            h.assertTrue(enemy.getDeltaMovement().z > 1 && enemy.getDeltaMovement().y > 0, "The target is blasted along the run");
            enemy.invulnerableTime = 0; float before = enemy.getHealth();
            enemy.hurt(p.damageSources().playerAttack(p), 1);
            h.assertTrue(before - enemy.getHealth() <= 1, "The same body cannot be impacted twice in a breath");
            enemy.discard(); h.succeed();
        } finally { still.discard(); SpeedService.forget(p); }
    }
    @GameTest(template="rewind_empty", batch="speed.punches")
    public static void rapidPunchesSkipFlinchingButEachFollowUpIsLighter(GameTestHelper h) {
        var p = player(h); var enemy = dummy(h, p.position().add(0, 0, 1.5));
        SpeedService.toggle(p);
        SpeedService.beforePunch(p, enemy); enemy.hurt(p.damageSources().playerAttack(p), 4);
        float first = enemy.getMaxHealth() - enemy.getHealth();
        SpeedService.beforePunch(p, enemy);
        h.assertTrue(enemy.invulnerableTime > 0, "Punches are rate-limited within the same tick");
        h.runAfterDelay(SpeedService.PUNCH_INTERVAL + 1, () -> {
            try {
                float health = enemy.getHealth();
                SpeedService.beforePunch(p, enemy); enemy.hurt(p.damageSources().playerAttack(p), 4);
                float second = health - enemy.getHealth();
                h.assertTrue(first == 4 && second == 2, "Follow-up punches land at half damage: " + first + ", " + second);
                SpeedService.stop(p);
                h.assertTrue(!p.getAttribute(Attributes.ATTACK_SPEED).hasModifier(SpeedService.QUICK_HANDS), "Quick hands end with Accelerate");
                h.succeed();
            } finally { enemy.discard(); SpeedService.forget(p); }
        });
    }
    @GameTest(template="rewind_empty", batch="speed.catch")
    public static void aSpeedsterCatchesAnArrowOutOfTheAir(GameTestHelper h) {
        var p = player(h);
        var arrow = new Arrow(EntityType.ARROW, h.getLevel());
        arrow.setPos(p.getEyePosition().add(0, 0, 3)); arrow.setDeltaMovement(0, 0, -2);
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED;
        h.getLevel().addFreshEntity(arrow);
        try {
            h.assertTrue(!SpeedService.catchShot(p, arrow), "Catching needs Accelerate");
            SpeedService.toggle(p);
            h.assertTrue(SpeedService.catchShot(p, arrow) && arrow.isRemoved(), "The arrow is plucked out of the air");
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.ARROW) == 1, "A caught arrow goes in your pocket");
            var behind = new Arrow(EntityType.ARROW, h.getLevel());
            behind.setPos(p.getEyePosition().add(0, 0, -3)); behind.setDeltaMovement(0, 0, -.08); behind.setNoGravity(true); h.getLevel().addFreshEntity(behind);
            h.runAfterDelay(5, () -> {
                try { h.assertTrue(!SpeedService.catchShot(p, behind), "You cannot catch what you are not looking at"); h.succeed(); }
                finally { behind.discard(); SpeedService.forget(p); }
            });
        } catch (RuntimeException e) { SpeedService.forget(p); throw e; }
    }
    @GameTest(template="rewind_empty", batch="speed.perception")
    public static void perceptionRunsTheWorldAroundTheRunnerAtAThird(GameTestHelper h) {
        var p = player(h);
        var near = dummy(h, p.position().add(0, 0, 4));
        var far = dummy(h, p.position().add(0, 0, com.jayptucker.heroesevolved.time.TimeFlow.perceptionRadius() + 10));
        var villager = EntityType.VILLAGER.create(h.getLevel()); villager.setPos(p.position().add(2, 0, 0));
        // No gift: one villager in twenty is born with a power, and a speedster (or a time traveller) keeps up with the runner.
        com.jayptucker.heroesevolved.mimicry.GiftedVillagers.give(villager, null);
        h.getLevel().addFreshEntity(villager);
        int[] ran = {0}, villagerRan = {0};
        com.jayptucker.heroesevolved.expansion.AdvancedTechniques.startPerception(p);
        for (int tick = 0; tick < 3; tick++) h.runAfterDelay(tick, () -> {
            if (!com.jayptucker.heroesevolved.expansion.AdvancedTechniques.perceptionSkips(near)) ran[0]++;
            if (!com.jayptucker.heroesevolved.expansion.AdvancedTechniques.perceptionSkips(villager)) villagerRan[0]++;
            h.assertTrue(!com.jayptucker.heroesevolved.expansion.AdvancedTechniques.perceptionSkips(far), "Far entities are unaffected");
            h.assertTrue(!com.jayptucker.heroesevolved.expansion.AdvancedTechniques.perceptionSkips(p), "Players are never tick-skipped");
        });
        h.runAfterDelay(4, () -> {
            try {
                h.assertTrue(ran[0] == 1 && villagerRan[0] == 1, "Everything nearby runs one tick in three: " + ran[0] + ", " + villagerRan[0]);
                com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
                h.assertTrue(!com.jayptucker.heroesevolved.expansion.AdvancedTechniques.perceptionSkips(near), "Ending Perception restores time");
                h.succeed();
            } finally { near.discard(); far.discard(); villager.discard(); com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p); }
        });
    }

    @GameTest(template="rewind_empty", batch="speed.perception_catch")
    public static void perceptionLetsTheRunnerCatchASlowedShotWithoutAccelerating(GameTestHelper h) {
        var p = player(h);
        var shot = new Arrow(EntityType.ARROW, h.getLevel());
        shot.setPos(p.getEyePosition().add(0, 0, 4));
        shot.setDeltaMovement(0, 0, -3);
        try {
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.startPerception(p);
            h.assertTrue(!com.jayptucker.heroesevolved.time.TimeStopService.shouldStopEntityTick(shot)
                    && shot.getDeltaMovement().length() <= .401, "Perception slows the shot before it moves");
            h.assertTrue(SpeedService.catchShot(p, shot), "Perception itself enables the right-click catch");
            h.succeed();
        } finally {
            shot.discard();
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
            SpeedService.forget(p);
        }
    }

    @GameTest(template="rewind_empty", batch="speed.flash_time_projectiles")
    public static void flashTimeSlowsProjectilesWithoutFreezingThem(GameTestHelper h) {
        var p = player(h);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SUPERSPEED_ID.toString(),
                new SkillTreeData.Build(15, Set.of("superspeed_flash_time"), Map.of())));
        var shot = new Arrow(EntityType.ARROW, h.getLevel());
        shot.setPos(p.getEyePosition().add(0, 0, 4));
        shot.setDeltaMovement(0, 0, -1.2);
        try {
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.startPerception(p);
            h.assertTrue(!TimeStopService.shouldStopEntityTick(shot) && Math.abs(shot.getDeltaMovement().z + .2) < 1e-6,
                    "Flash Time moves incoming shots at a sixth of their original speed");
            h.succeed();
        } finally {
            shot.discard();
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
        }
    }
    /** Flash Time (Trello, November 2026): starting Perception leaves Accelerate on and the run at its full pace. */
    @GameTest(template="rewind_empty", batch="speed.flash_time_run")
    public static void flashTimeKeepsAccelerateOnAtFullPace(GameTestHelper h) {
        var p = player(h);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SUPERSPEED_ID.toString(),
                new SkillTreeData.Build(15, Set.of("superspeed_flash_time"), Map.of())));
        try {
            h.assertTrue(SpeedService.toggle(p) && SpeedService.active(p), "Accelerate is on");
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(
                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(SpeedService.STRIDE, 4,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.startPerception(p);
            com.jayptucker.heroesevolved.time.PlayerTimeSlow.update(p);
            h.assertTrue(SpeedService.active(p), "Starting Flash Time leaves Accelerate on");
            h.assertTrue(Math.abs(com.jayptucker.heroesevolved.time.PlayerTimeSlow.movementScale(p) - 1) < 1e-6,
                    "and the runner keeps their whole pace inside their own Perception");
            h.runAfterDelay(3, () -> {
                try {
                    h.assertTrue(SpeedService.active(p), "Accelerate is still on a moment later");
                    h.succeed();
                } finally {
                    com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
                    SpeedService.forget(p);
                }
            });
        } catch (RuntimeException e) {
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
            SpeedService.forget(p);
            throw e;
        }
    }
    @GameTest(template="rewind_empty", batch="speed.ownership")
    public static void superspeedUsesTheUniqueOwnershipRule(GameTestHelper h) {
        var data = new PowerOwnershipSavedData(); UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        h.assertTrue(data.claim(ModAbilities.SUPERSPEED_ID, first) && !data.claim(ModAbilities.SUPERSPEED_ID, second), "Only one owner can claim Superspeed"); h.succeed();
    }
}
