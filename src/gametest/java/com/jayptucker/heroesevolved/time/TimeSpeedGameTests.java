package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Trello #271: Space-Time's slowed and stopped time are one key. H starts the slowest speed you have (Slow 1/5 from Level
 * 1, Slower 1/10 from 3, Slowest 1/20 from 5) and drains 3, 4 or 5 a second; the wheel moves between the speeds you have
 * and no further; Shift + H from Level 6 is Freeze (Still World), at its own price and recovery, always taking one
 * companion touching you; Shift + H while slowed stops time outright; H again lets time run. Z is the new Trade Places.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeSpeedGameTests {
    private static ServerPlayer traveller(TimeJoinGameTests.Scene scene, int x, int z, int powerLevel) {
        ServerPlayer p = scene.traveller(x, z);
        PlayerProgressionService.setPowerLevel(p, powerLevel);
        PlayerEnergyService.restore(p, 999);
        return p;
    }

    private static AbilityUseResult press(ServerPlayer p, AbilitySlot slot, boolean shift) {
        return AbilityUseService.activateAssignedAction(p, slot, shift);
    }

    /** Pressed and let go at once: the move that waits to see whether a key is being held happens now. */
    private static AbilityUseResult tap(ServerPlayer p, AbilitySlot slot) {
        AbilityUseResult result = press(p, slot, false);
        AbilityUseService.releaseAssignedAction(p, slot);
        com.jayptucker.heroesevolved.newpower.Casts.tick(p.getServer());
        return result;
    }

    private static int interval(ServerPlayer owner) {
        for (TimeFlow.Field field : TimeFlow.fields(owner.getServer()))
            if (field.owner().equals(owner.getUUID())) return field.interval();
        return 1;
    }

    private static double drain(ServerPlayer p) {
        return StaminaDrain.rate(p) / com.jayptucker.heroesevolved.ability.PowerBalance.costScale();
    }

    @GameTest(template = "rewind_empty", batch = "time.speed.start")
    public static void hStartsAtTheSlowestSpeedYouHave(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            int[][] cases = {{1, 0, 5, 3, 1}, {3, 1, 10, 4, 2}, {5, 2, 20, 5, 3}, {12, 2, 20, 5, 3}};
            int x = 1;
            for (int[] c : cases) {
                ServerPlayer p = traveller(scene, x, 1, c[0]);
                x += 3;
                h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS, "H slows time at Level " + c[0]);
                h.assertTrue(TimeSlowService.speed(p) == c[1] && interval(p) == c[2] && TimeSlowService.speeds(p) == c[4],
                        "Level " + c[0] + " starts at speed " + c[1] + " (1 tick in " + c[2] + "), with " + c[4] + " to choose from: got "
                                + TimeSlowService.speed(p) + ", 1 in " + interval(p) + ", " + TimeSlowService.speeds(p));
                h.assertTrue(Math.abs(drain(p) - c[3]) < 1e-6, "and drains " + c[3] + " a second: " + drain(p));
                h.assertTrue(!TimeStopService.hasActiveField(p), "A plain press never stops time");
                h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS && !TimeSlowService.hasActiveField(p),
                        "H again lets time run on");
            }
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.speed.wheel")
    public static void theWheelMovesBetweenTheSpeedsYouHaveAndNoFurther(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer p = traveller(scene, 1, 1, 5);
            Mob husk = h.spawn(EntityType.HUSK, new BlockPos(8, 2, 8));
            husk.setNoAi(true);
            h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS && TimeSlowService.mobInterval(husk) == 20,
                    "Slowest holds the husk to one tick in 20");
            h.assertTrue(!TimeSlowService.shift(p, 1), "There is nothing slower than Slowest");
            h.assertTrue(TimeSlowService.shift(p, -1) && TimeSlowService.speed(p) == 1 && interval(p) == 10
                    && TimeSlowService.mobInterval(husk) == 10 && Math.abs(drain(p) - 4) < 1e-6,
                    "Up a notch: Slower, the husk at one in 10 at once, and the drain 4: " + interval(p) + ", " + drain(p));
            h.assertTrue(TimeSlowService.shift(p, -1) && TimeSlowService.speed(p) == 0 && TimeSlowService.mobInterval(husk) == 5
                    && Math.abs(drain(p) - 3) < 1e-6, "Up again: Slow, one in 5, 3 a second");
            h.assertTrue(!TimeSlowService.shift(p, -1) && TimeSlowService.speed(p) == 0, "and no faster than Slow");
            h.assertTrue(TimeSlowService.shift(p, 1) && TimeSlowService.speed(p) == 1, "Down a notch slows it again");
            press(p, AbilitySlot.SECONDARY, false);
            h.assertTrue(!TimeSlowService.shift(p, 1), "With no field held the wheel does nothing");

            ServerPlayer novice = traveller(scene, 4, 1, 3);
            press(novice, AbilitySlot.SECONDARY, false);
            h.assertTrue(TimeSlowService.speed(novice) == 1 && !TimeSlowService.shift(novice, 1),
                    "At Level 3, Slower is as slow as it goes: Slowest isn't theirs yet");
            h.assertTrue(TimeSlowService.shift(novice, -1) && TimeSlowService.speed(novice) == 0, "but Slow is");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.speed.freeze")
    public static void shiftHFreezesFromLevelSixTakingOneCompanionAtStillWorldsPrice(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer early = traveller(scene, 1, 1, 5);
            h.assertTrue(press(early, AbilitySlot.SECONDARY, true) == AbilityUseResult.SUCCESS
                    && TimeSlowService.hasActiveField(early) && !TimeStopService.hasActiveField(early),
                    "Before Level 6, Shift + H only slows time (Shift is the usual consent to over-exert)");
            press(early, AbilitySlot.SECONDARY, false);

            ServerPlayer p = traveller(scene, 1, 6, 6);
            Vec3 at = p.position();
            var villager = h.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 6));
            villager.setNoAi(true);
            villager.moveTo(at.x + .7, at.y, at.z);
            Mob husk = h.spawn(EntityType.HUSK, new BlockPos(9, 2, 9));
            husk.setNoAi(true);
            var power = AbilityRegistry.ABILITIES.get(ModAbilities.TIME_MANIPULATION_ID);
            var key = power.actions().get(AbilitySlot.SECONDARY);
            AbilityUseContext shifted = new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, PlayerProgressionService.getLevel(p), true);
            int price = AbilityUseService.chargedEnergy(p, ModAbilities.TIME_MANIPULATION_ID, key, shifted);
            var stopTuning = com.jayptucker.heroesevolved.ability.PowerBalance.tuning("time_stop");
            h.assertTrue(price == Math.round(stopTuning.energy() * com.jayptucker.heroesevolved.ability.PowerBalance.costScale()),
                    "Freeze costs what Still World cost: " + price + " against " + stopTuning.energy());
            // Its recovery and rank are Still World's too, decided before the press: once the field is up the press no
            // longer looks like a Freeze, and once took Between Seconds' two-second recovery and ranked it up instead.
            var still = key.priced(shifted);
            AbilityUseContext plain = new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, PlayerProgressionService.getLevel(p), false);
            int recovery = AbilityUseService.chargedCooldown(p, ModAbilities.TIME_MANIPULATION_ID, key, shifted);
            int slowRecovery = AbilityUseService.chargedCooldown(p, ModAbilities.TIME_MANIPULATION_ID, key, plain);
            int stillUses = com.jayptucker.heroesevolved.ability.service.AbilityRanks.uses(p, ModAbilities.TIME_MANIPULATION_ID, still);
            int slowUses = com.jayptucker.heroesevolved.ability.service.AbilityRanks.uses(p, ModAbilities.TIME_MANIPULATION_ID, key);
            h.assertTrue(still != key && recovery > slowRecovery, "Still World recovers longer than Between Seconds: "
                    + recovery + " against " + slowRecovery);
            double before = PlayerEnergyService.getStamina(p);
            h.assertTrue(press(p, AbilitySlot.SECONDARY, true) == AbilityUseResult.SUCCESS && TimeStopService.hasActiveField(p)
                    && !TimeSlowService.hasActiveField(p), "Shift + H at Level 6 stops time");
            h.assertTrue(Math.abs(before - PlayerEnergyService.getStamina(p) - price) < 1e-6, "and pays Freeze's price");
            long left = CooldownService.getRemainingTicks(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_stop"));
            h.assertTrue(left > slowRecovery && Math.abs(left - recovery) <= 2,
                    "and waits Still World's recovery, " + recovery + " ticks, got " + left);
            h.assertTrue(com.jayptucker.heroesevolved.ability.service.AbilityRanks.uses(p, ModAbilities.TIME_MANIPULATION_ID, still) == stillUses + 1
                    && com.jayptucker.heroesevolved.ability.service.AbilityRanks.uses(p, ModAbilities.TIME_MANIPULATION_ID, key) == slowUses,
                    "and ranks up Still World, not Between Seconds");
            h.assertTrue(!TimeStopService.isStopped(villager) && TimeStopService.isStopped(husk),
                    "It always takes the one companion touching you; the husk across the room is still");
            ResourceLocation stop = ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_stop");
            ResourceLocation slow = ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_slow");
            h.assertTrue(CooldownService.isOnCooldown(p, stop) && !CooldownService.isOnCooldown(p, slow),
                    "Freeze waits on Still World's recovery, not Between Seconds'");
            h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS && !TimeStopService.hasActiveField(p),
                    "H again lets time run on");
            h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS && TimeSlowService.hasActiveField(p),
                    "A plain press can still slow time while Freeze recovers");
            press(p, AbilitySlot.SECONDARY, false);
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.speed.escalate")
    public static void shiftHWhileSlowedStopsTimeOutright(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer p = traveller(scene, 1, 1, 10);
            h.assertTrue(press(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS && TimeSlowService.hasActiveField(p), "H slows");
            double before = PlayerEnergyService.getStamina(p);
            h.assertTrue(press(p, AbilitySlot.SECONDARY, true) == AbilityUseResult.SUCCESS
                    && TimeStopService.hasActiveField(p) && !TimeSlowService.hasActiveField(p), "Shift + H while slowed stops time outright");
            h.assertTrue(before - PlayerEnergyService.getStamina(p) >= 10, "and pays for the Freeze: " + (before - PlayerEnergyService.getStamina(p)));
            h.assertTrue(StaminaDrain.active(p, TimeStopService.DRAIN) && !StaminaDrain.active(p, TimeSlowService.DRAIN),
                    "Still World's drain replaces the slow's");
            h.assertTrue(press(p, AbilitySlot.SECONDARY, true) == AbilityUseResult.SUCCESS && !TimeStopService.hasActiveField(p),
                    "Shift + H while still lets time run on too");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.speed.trade")
    public static void tradePlacesSwapsYouWithWhatYouLookAtButNeverABoss(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer p = traveller(scene, 1, 1, 6);
            Mob husk = h.spawn(EntityType.HUSK, new BlockPos(1, 2, 9));
            husk.setNoAi(true);
            husk.setTarget(p);
            p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
            Vec3 mine = p.position(), theirs = husk.position();
            h.assertTrue(tap(p, AbilitySlot.TERTIARY) == AbilityUseResult.SUCCESS, "Z trades places with the husk you look at");
            h.assertTrue(p.position().distanceTo(theirs) < 1e-6 && husk.position().distanceTo(mine) < 1e-6,
                    "You stand where it stood and it where you stood: " + p.position() + " / " + husk.position());
            h.assertTrue(husk.getTarget() == null && husk.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "A foe arrives lost and staggering");

            ServerPlayer q = traveller(scene, 5, 1, 6);
            var warden = h.spawn(EntityType.WARDEN, new BlockPos(5, 2, 9));
            warden.setNoAi(true);
            q.setYRot(0); q.setXRot(0); q.setYHeadRot(0);
            Vec3 stood = q.position();
            h.assertTrue(tap(q, AbilitySlot.TERTIARY) != AbilityUseResult.SUCCESS && q.position().distanceTo(stood) < 1e-6,
                    "A boss is too heavy in time to move");

            // Someone who is no foe (a villager here: game-test players are not in the level for a look to find) is
            // traded too, out of danger, and arrives steady; never into fire, which a foe can be.
            ServerPlayer r = traveller(scene, 9, 1, 6);
            var villager = h.spawn(EntityType.VILLAGER, new BlockPos(9, 2, 9));
            villager.setNoAi(true);
            r.setYRot(0); r.setXRot(0); r.setYHeadRot(0);
            Vec3 villagerAt = villager.position(), rAt = r.position();
            h.assertTrue(tap(r, AbilitySlot.TERTIARY) == AbilityUseResult.SUCCESS
                    && villager.position().distanceTo(rAt) < 1e-6 && r.position().distanceTo(villagerAt) < 1e-6,
                    "A villager is traded out of danger");
            h.assertTrue(!villager.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and arrives steady");

            ServerPlayer s = traveller(scene, 3, 4, 6);
            h.getLevel().setBlockAndUpdate(s.blockPosition(), net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
            Mob zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 10));
            zombie.setNoAi(true);
            s.setYRot(0); s.setXRot(0); s.setYHeadRot(0);
            Vec3 burning = s.position();
            h.assertTrue(tap(s, AbilitySlot.TERTIARY) == AbilityUseResult.SUCCESS && zombie.position().distanceTo(burning) < 1e-6,
                    "A foe can be put in the fire you stood in");
            h.succeed();
        }
    }
}
