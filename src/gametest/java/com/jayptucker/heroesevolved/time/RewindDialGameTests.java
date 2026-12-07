package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rewind's dial (Trello #200): a tap folds back fifteen seconds at the old price; a hold winds from 5 to 30 seconds,
 * and the price and the recovery scale with the seconds; calling it off gives everything back.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RewindDialGameTests {
    /** Each recorded second back stands a fifth of a block further south, so where a rewind lands says how far it went. */
    private static final double STEP = 0.2;

    /**
     * {@code seconds} of history sampled every 5 ticks as a player's is (a rewind takes no sample further than that
     * from its moment), the oldest furthest south; the player ends at {@code base}.
     */
    private static void seed(ServerPlayer p, Vec3 base, long now, int seconds) {
        for (int t = seconds * 20; t >= 0; t -= 5) {
            p.setPos(base.add(0, 0, t / 20.0 * STEP));
            TimeRewindService.record(p, now - t);
        }
        p.setPos(base);
    }

    private static AbilityAction rewind() {
        return ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.QUATERNARY);
    }

    private static AbilityUseContext context(ServerPlayer p) {
        return new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, PlayerProgressionService.getLevel(p), false);
    }

    private static void landsBack(GameTestHelper h, ServerPlayer p, Vec3 base, double fromSeconds, double toSeconds) {
        double back = (p.position().z - base.z) / STEP;
        h.assertTrue(back >= fromSeconds - .01 && back <= toSeconds + .01 && Math.abs(p.position().x - base.x) < .01,
                "Landed " + back + " seconds back, wanted " + fromSeconds + " to " + toSeconds);
    }

    @GameTest(template = "rewind_empty", batch = "rewind_dial.factor")
    public static void theDialPricesBySeconds(GameTestHelper h) {
        h.assertTrue(Math.abs(TimeRewindDial.factor(5) - 0.7333F) < .001, "5 s: about three quarters");
        h.assertTrue(TimeRewindDial.factor(15) == 1, "15 s: the tap's price");
        h.assertTrue(Math.abs(TimeRewindDial.factor(30) - 1.4F) < .001, "30 s: 1.4 times");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "rewind_dial.tap", timeoutTicks = 200)
    public static void aTapFoldsBackFifteenSecondsAtTheTapsPrice(GameTestHelper h) {
        ServerPlayer p = SecondSelfGameTests.traveller(h, new BlockPos(4, 2, 1));
        Vec3 base = p.position();
        seed(p, base, h.getLevel().getGameTime(), 31);
        int charged = AbilityUseService.chargedEnergy(p, ModAbilities.TIME_MANIPULATION_ID, rewind(), context(p));
        int cooldown = AbilityUseService.chargedCooldown(p, ModAbilities.TIME_MANIPULATION_ID, rewind(), context(p));
        double before = PlayerEnergyService.getStamina(p);
        var pressed = AbilityUseService.activateAssignedAction(p, AbilitySlot.QUATERNARY, false);
        h.assertTrue(pressed == AbilityUseResult.SUCCESS, "X presses: " + pressed + ", reach " + TimeRewindService.reach(p) + ", can " + TimeRewindService.canRewind(p, 5));
        h.assertTrue(TimeRewindDial.dialing(p), "The press starts the dial");
        AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUATERNARY);
        h.assertTrue(!TimeRewindDial.dialing(p), "Letting go at once is a tap");
        h.assertTrue(Math.abs(before - charged - PlayerEnergyService.getStamina(p)) < .01,
                "A tap costs the tap's price, " + charged + ": " + (before - PlayerEnergyService.getStamina(p)));
        h.assertTrue(Math.abs(CooldownService.getRemainingTicks(p, TimeRewindService.REWIND_ID) - cooldown) <= 1,
                "and waits the tap's recovery");
        h.startSequence()
                .thenWaitUntil(() -> landsBack(h, p, base, 15, 15))
                .thenExecute(() -> SecondSelfGameTests.remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "rewind_dial.short", timeoutTicks = 200)
    public static void aTapWithLessRecordedGoesBackWhatThereIsForLess(GameTestHelper h) {
        ServerPlayer p = SecondSelfGameTests.traveller(h, new BlockPos(4, 2, 1));
        Vec3 base = p.position();
        seed(p, base, h.getLevel().getGameTime(), 8);
        int charged = AbilityUseService.chargedEnergy(p, ModAbilities.TIME_MANIPULATION_ID, rewind(), context(p));
        double before = PlayerEnergyService.getStamina(p);
        h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.QUATERNARY, false) == AbilityUseResult.SUCCESS,
                "Eight seconds recorded is enough to press");
        AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUATERNARY);
        int owed = Math.round(charged * TimeRewindDial.factor(8));
        h.assertTrue(Math.abs(before - owed - PlayerEnergyService.getStamina(p)) < .01,
                "Eight seconds cost " + owed + ": " + (before - PlayerEnergyService.getStamina(p)));
        h.startSequence()
                .thenWaitUntil(() -> landsBack(h, p, base, 8, 8))
                .thenExecute(() -> SecondSelfGameTests.remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "rewind_dial.hold", timeoutTicks = 300)
    public static void holdingWindsToThirtySecondsAndCostsMore(GameTestHelper h) {
        ServerPlayer p = SecondSelfGameTests.traveller(h, new BlockPos(4, 2, 1));
        Vec3 base = p.position();
        long start = h.getLevel().getGameTime();
        seed(p, base, start, 31);
        h.onEachTick(() -> {
            if (!p.isRemoved()) TimeRewindService.record(p, h.getLevel().getGameTime());
        });
        int charged = AbilityUseService.chargedEnergy(p, ModAbilities.TIME_MANIPULATION_ID, rewind(), context(p));
        int cooldown = AbilityUseService.chargedCooldown(p, ModAbilities.TIME_MANIPULATION_ID, rewind(), context(p));
        double before = PlayerEnergyService.getStamina(p);
        int owed = Math.round(charged * TimeRewindDial.factor(30));
        h.assertTrue(before >= owed, "A full bar (" + before + ") pays for thirty seconds (" + owed + ")");
        var pressed = AbilityUseService.activateAssignedAction(p, AbilitySlot.QUATERNARY, false);
        h.assertTrue(pressed == AbilityUseResult.SUCCESS, "X presses: " + pressed + ", reach " + TimeRewindService.reach(p) + ", can " + TimeRewindService.canRewind(p, 5));
        h.startSequence()
                .thenExecuteAfter(TimeRewindDial.TAP_TICKS + 2, () -> {
                    int read = TimeRewindDial.seconds(p);
                    h.assertTrue(read >= 5 && read < 10, "Held past a tap, the dial starts low: " + read);
                })
                .thenExecuteAfter(60, () -> {
                    h.assertTrue(TimeRewindDial.dialing(p) && TimeRewindDial.seconds(p) == 30, "and winds to thirty: " + TimeRewindDial.seconds(p));
                    AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUATERNARY);
                    h.assertTrue(!TimeRewindDial.dialing(p), "Letting go folds back");
                    h.assertTrue(Math.abs(before - owed - PlayerEnergyService.getStamina(p)) < .01,
                            "Thirty seconds cost " + owed + ": " + (before - PlayerEnergyService.getStamina(p)) + ", at " + p.position() + " from " + base
                                    + ", can " + TimeRewindService.canRewind(p, 30));
                    long waits = CooldownService.getRemainingTicks(p, TimeRewindService.REWIND_ID);
                    h.assertTrue(Math.abs(waits - Math.round(cooldown * TimeRewindDial.factor(30))) <= 1,
                            "and take 1.4 times as long to recover: " + waits + " for " + cooldown);
                })
                // Thirty seconds before the release: a little over 26 of the seeded seconds before the press.
                .thenWaitUntil(() -> landsBack(h, p, base, 25, 28))
                .thenExecute(() -> SecondSelfGameTests.remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "rewind_dial.cancel", timeoutTicks = 200)
    public static void shiftCallsTheDialOffAndGivesItAllBack(GameTestHelper h) {
        ServerPlayer p = SecondSelfGameTests.traveller(h, new BlockPos(4, 2, 1));
        Vec3 base = p.position();
        seed(p, base, h.getLevel().getGameTime(), 31);
        h.onEachTick(() -> {
            if (!p.isRemoved()) TimeRewindService.record(p, h.getLevel().getGameTime());
        });
        double before = PlayerEnergyService.getStamina(p);
        var pressed = AbilityUseService.activateAssignedAction(p, AbilitySlot.QUATERNARY, false);
        h.assertTrue(pressed == AbilityUseResult.SUCCESS, "X presses: " + pressed + ", reach " + TimeRewindService.reach(p) + ", can " + TimeRewindService.canRewind(p, 5));
        h.assertTrue(PlayerEnergyService.getStamina(p) < before && CooldownService.isOnCooldown(p, TimeRewindService.REWIND_ID),
                "The press pays the tap's price up front");
        h.startSequence()
                .thenExecuteAfter(20, () -> p.setShiftKeyDown(true))
                .thenExecuteAfter(2, () -> {
                    p.setShiftKeyDown(false);
                    h.assertTrue(!TimeRewindDial.dialing(p), "Shift calls it off");
                    h.assertTrue(Math.abs(PlayerEnergyService.getStamina(p) - before) < .01, "and gives the stamina back");
                    h.assertTrue(!CooldownService.isOnCooldown(p, TimeRewindService.REWIND_ID), "and the wait");
                    h.assertTrue(p.position().distanceTo(base) < .01, "and nothing folds back");
                    AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUATERNARY);
                    h.assertTrue(p.position().distanceTo(base) < .01, "A late release does nothing");
                })
                .thenExecute(() -> SecondSelfGameTests.remove(p))
                .thenSucceed();
    }
}
