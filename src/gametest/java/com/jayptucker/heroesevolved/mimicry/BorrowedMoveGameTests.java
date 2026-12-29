package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroFlightService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import com.jayptucker.heroesevolved.sonic.SonicService;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.time.TimeRewindService;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Copied moves that an empath's Echo started and the copied power's own upkeep then ended, because it asked "is this
 * player the owner?" (December 2026, a tester's server). Each test runs the real Echo and then the power's real tick.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BorrowedMoveGameTests {
    private static ServerPlayer empath(GameTestHelper h, ResourceLocation copied) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "borrower"));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setYRot(0); p.setXRot(0); p.setOnGround(true);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.MIMICRY_ID).unlock(ModAbilities.MIMICRY_ID));
        PlayerProgressionService.setLevel(p, 5); PlayerEnergyService.restore(p, 999);
        MimicryService.remember(p, copied, 5);
        return p;
    }
    private static AbilityUseContext context(ServerPlayer p, boolean modifier) { return new AbilityUseContext(p, ModAbilities.MIMICRY_ID, 5, modifier); }
    private static AbilityUseContext context(ServerPlayer p) { return context(p, false); }
    private static AbilityAction echo(AbilitySlot slot) { return AbilityRegistry.ABILITIES.get(ModAbilities.MIMICRY_ID).actions().get(slot); }
    /** Presses and lets go of an Echo key, as a tap does. */
    private static AbilityAction tap(GameTestHelper h, ServerPlayer p, AbilitySlot slot, boolean modifier) {
        AbilityAction action = echo(slot);
        // The key's modifier is Sneak, and the newer powers ask the player.
        p.setShiftKeyDown(modifier);
        h.assertTrue(action.canUse(context(p, modifier)) && action.activate(context(p, modifier)) == AbilityActivationResult.SUCCESS,
                "The Echo of " + slot + " activates");
        action.release(context(p, modifier));
        p.setShiftKeyDown(false);
        return action;
    }
    private static AbilityAction tap(GameTestHelper h, ServerPlayer p, AbilitySlot slot) { return tap(h, p, slot, false); }
    @SuppressWarnings("unchecked") private static <T> T field(Object object, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(object); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    /** Time fields find their owner in the player list, as a real player is. */
    private static void register(ServerPlayer p) {
        PlayerList list = p.getServer().getPlayerList();
        BorrowedMoveGameTests.<List<ServerPlayer>>field(list, "players").add(p);
        BorrowedMoveGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(p.getUUID(), p);
    }
    private static void unregister(ServerPlayer p) {
        PlayerList list = p.getServer().getPlayerList();
        BorrowedMoveGameTests.<List<ServerPlayer>>field(list, "players").remove(p);
        BorrowedMoveGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.speed_run")
    public static void anEchoOfAccelerateKeepsRunningUntilTheSetChanges(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SUPERSPEED_ID);
        try {
            tap(h, p, AbilitySlot.PRIMARY);
            p.setSprinting(true);
            for (int i = 0; i < 5; i++) SpeedService.tickRunner(p);
            h.assertTrue(SpeedService.active(p) && SpeedMovement.accelerating(p) && SpeedService.runs(p),
                    "A borrowed Accelerate is still running after the speed tick (it stopped the tick after it began)");
            h.assertTrue(!SpeedService.awakened(p), "Running never makes the empath a speedster");
            h.assertTrue(PowerResources.holds(p, PowerResources.Resource.MOMENTUM), "Its Momentum ring shows for the empath carrying Superspeed");
            MimicryService.remember(p, ModAbilities.PYROKINESIS_ID, 5);
            SpeedService.tickRunner(p);
            h.assertTrue(!SpeedService.active(p), "Channeling another set ends the borrowed run");
            h.succeed();
        } finally { SpeedService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.time_stop")
    public static void anEchoOfStillWorldHoldsAndASecondPressLetsTimeRunOn(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.TIME_MANIPULATION_ID);
        register(p);
        try {
            // Freeze is Shift + H since Trello #271: the Echo of H with Shift.
            AbilityAction stop = tap(h, p, AbilitySlot.SECONDARY, true);
            TimeStopService.tick(p.getServer());
            h.assertTrue(TimeStopService.hasActiveField(p), "A borrowed Freeze holds past the time tick");
            h.assertTrue(stop.deactivateOnPress(context(p)) && stop.deactivate(context(p)) && !TimeStopService.hasActiveField(p),
                    "A second press of the Echo ends Freeze, as it does for its owner");
            h.succeed();
        } finally { TimeStopService.stop(p); MimicryService.forget(p); unregister(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.time_slow")
    public static void anEchoOfBetweenSecondsHoldsPastTheTimeTick(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.TIME_MANIPULATION_ID);
        register(p);
        try {
            AbilityAction slow = tap(h, p, AbilitySlot.SECONDARY);
            TimeSlowService.tick(p.getServer());
            h.assertTrue(TimeSlowService.hasActiveField(p), "A borrowed Between Seconds holds past the time tick");
            h.assertTrue(slow.deactivateOnPress(context(p)), "And a second press ends it");
            h.succeed();
        } finally { TimeSlowService.stop(p); MimicryService.forget(p); unregister(p); }
    }

    /**
     * What a borrowed Between Seconds opens follows the set's Set Level, as its Echo keys do (a tester at Level 8 couldn't
     * turn the wheel or Freeze): Slower from Set Level 3, Slowest from 5, Freeze (Shift) from 6. It used to read the
     * borrowed tier, a whole tier late. {Power Level, Set Level, speeds, Freeze open}.
     */
    @GameTest(template = "rewind_empty", batch = "borrowed.time_speeds")
    public static void aBorrowedBetweenSecondsOpensItsSpeedsAndFreezeBySetLevel(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.TIME_MANIPULATION_ID);
        register(p);
        try {
            int[][] cases = {{8, 2, 1, 0}, {8, 3, 2, 0}, {8, 5, 3, 0}, {8, 6, 3, 1}, {12, 8, 3, 1}};
            for (int[] c : cases) {
                PlayerProgressionService.setPowerLevel(p, c[0]); PlayerEnergyService.restore(p, 999);
                MimicSets.setLevel(p, ModAbilities.TIME_MANIPULATION_ID, c[1]);
                String at = "Power Level " + c[0] + ", Set Level " + c[1] + ": ";
                AbilityAction slow = tap(h, p, AbilitySlot.SECONDARY);
                h.assertTrue(TimeSlowService.speeds(p) == c[2], at + "the borrowed field has " + c[2] + " speeds, not " + TimeSlowService.speeds(p));
                h.assertTrue(TimeSlowService.speed(p) == c[2] - 1, at + "it starts at the slowest speed open");
                h.assertTrue(TimeSlowService.shift(p, -1) == (c[2] > 1), at + "the wheel turns only with two speeds or more");
                h.assertTrue(slow.deactivateOnPress(context(p)) && slow.deactivate(context(p)), at + "a second press ends it");
                com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                PlayerEnergyService.restore(p, 999);
                AbilityAction echo = echo(AbilitySlot.SECONDARY);
                boolean froze = echo.canUse(context(p, true)) && echo.activate(context(p, true)) == AbilityActivationResult.SUCCESS
                        && TimeStopService.hasActiveField(p);
                h.assertTrue(froze == (c[3] == 1), at + (c[3] == 1 ? "Shift freezes time" : "Shift doesn't freeze yet, it slows"));
                TimeStopService.stop(p); TimeSlowService.stop(p); MimicryService.forget(p);
                com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
            }
            h.succeed();
        } finally { TimeSlowService.stop(p); TimeStopService.stop(p); MimicryService.forget(p); unregister(p); }
    }

    /** A borrowed move runs one tier below the set, whatever the empath's own Level: a run's top speed follows the copy. */
    @GameTest(template = "rewind_empty", batch = "borrowed.working_tier")
    public static void aBorrowedRunsTopSpeedFollowsTheSetNotTheEmpath(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SUPERSPEED_ID);
        try {
            PlayerProgressionService.setPowerLevel(p, 15);
            MimicSets.setLevel(p, ModAbilities.SUPERSPEED_ID, 3);
            h.assertTrue(MimicryService.workingTier(p, ModAbilities.SUPERSPEED_ID) == 1,
                    "A Set Level 3 copy (tier 2) runs one tier below it, at tier 1, though the empath is Level 15");
            h.assertTrue(SpeedService.maximumSpeedStep(p) == 2,
                    "Its top speed is tier 1's (step 2), not the empath's own tier 5's (step 6)");
            h.assertTrue(MimicryService.unlockLevel(p, ModAbilities.SUPERSPEED_ID) == 3, "What it opens follows the Set Level");
            MimicryService.overcharge(p);
            h.assertTrue(MimicryService.workingTier(p, ModAbilities.SUPERSPEED_ID) == 2, "Overcharged, it runs at the set's own tier");
            h.succeed();
        } finally { SpeedService.forget(p); MimicryService.forget(p); }
    }

    /** An empath carrying Hydrokinesis has a body of water of their own, round their waist until they send it somewhere. */
    @GameTest(template = "rewind_empty", batch = "borrowed.water")
    public static void aBorrowedTideIsRoundTheirWaist(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.HYDROKINESIS_ID);
        try {
            h.assertTrue(PowerResources.borrowed(p, PowerResources.Resource.WATER), "Their water is a borrowed one");
            h.assertTrue(com.jayptucker.heroesevolved.hydro.Waters.home(p), "It starts round their waist");
            h.assertTrue(com.jayptucker.heroesevolved.hydro.HydroMoves.press(p, com.jayptucker.heroesevolved.hydro.HydroMoves.Move.WAVE, com.jayptucker.heroesevolved.newpower.Press.SNEAK)
                    && com.jayptucker.heroesevolved.hydro.Waters.away(p), "And a wall of it stands where they put it");
            h.succeed();
        } finally { com.jayptucker.heroesevolved.hydro.HydroService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.rewind", timeoutTicks = 80)
    public static void anEmpathCarryingSpaceTimeKeepsAHistoryToRewind(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.TIME_MANIPULATION_ID);
        register(p);
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(TimeRewindService.reach(p) >= 1,
                        "The empath's history is recorded while they carry Space-Time, so a borrowed Rewind can fold it back");
                h.succeed();
            } finally { TimeRewindService.forget(p); MimicryService.forget(p); unregister(p); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.sonic_note")
    public static void anEchoesNoteKeepsHummingPastTheSonicTick(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SONIC_RESONANCE_ID);
        try {
            tap(h, p, AbilitySlot.TERTIARY);
            for (int i = 0; i < 3; i++) com.jayptucker.heroesevolved.sonic.Notes.NOTES.tick(p.getServer());
            h.assertTrue(com.jayptucker.heroesevolved.sonic.Notes.left(p).size() == 1, "A borrowed Note stays where it was set (it was dropped the next tick)");
            h.succeed();
        } finally { SonicService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.sonic_wall")
    public static void anEchoesWallOfSoundKeepsStandingPastTheSonicTick(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SONIC_RESONANCE_ID);
        try {
            tap(h, p, AbilitySlot.QUATERNARY);
            SonicService.tick(p.getServer());
            h.assertTrue(com.jayptucker.heroesevolved.sonic.Walls.standing().stream().anyMatch(w -> w.owner == p), "A borrowed Wall keeps standing (it was dropped the next tick)");
            h.succeed();
        } finally { SonicService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.backdraft")
    public static void anEchoOfBackdraftTakesOffAndLandsOnASecondPress(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.PYROKINESIS_ID);
        try {
            AbilityAction jets = tap(h, p, AbilitySlot.QUATERNARY);
            PyroFlightService.tick(p);
            h.assertTrue(PyroFlightService.isFlying(p), "A borrowed Backdraft flies on its jets (it was refused: the owner alone could take off)");
            h.assertTrue(jets.followUp(context(p)) && !PyroFlightService.isFlying(p), "A second press of the Echo lands, as it does for a pyrokinetic");
            h.succeed();
        } finally { PyroFlightService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.form_wheel")
    public static void anEmpathPicksAFormFromTheWheelTheirEchoOpened(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SHAPESHIFTING_ID);
        try {
            ShapeshiftForm pig = ShapeshiftForm.of(EntityType.PIG);
            ShapeshiftService.learn(p, pig);
            tap(h, p, AbilitySlot.PRIMARY, true);
            h.assertTrue(ShapeshiftService.choose(p, pig.key()) && pig.equals(ShapeshiftService.worn(p)),
                    "A pick from the form wheel an Echo opened takes the form (it was refused: the owner alone could pick)");
            h.succeed();
        } finally { ShapeshiftService.forget(p); MimicryService.forget(p); }
    }

    /**
     * How many shapes an empath remembers goes by their own Level, not the copy's Set Level, and the shapes are still
     * there after channeling another set, after the copy is let go, and on the wheel when Shapeshifting is channeled again.
     */
    @GameTest(template = "rewind_empty", batch = "borrowed.form_library")
    public static void anEmpathsShapesStayThroughSwitchingSets(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SHAPESHIFTING_ID);
        try {
            PlayerProgressionService.setPowerLevel(p, 10);
            MimicSets.setLevel(p, ModAbilities.SHAPESHIFTING_ID, 1);
            List<EntityType<?>> mobs = List.of(EntityType.PIG, EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT,
                    EntityType.FOX, EntityType.CAT, EntityType.WOLF, EntityType.BAT, EntityType.PARROT, EntityType.SQUID);
            int own = com.jayptucker.heroesevolved.shapeshift.ShapeshiftForms.capacity(PlayerProgressionService.getLevel(p), false);
            h.assertTrue(own == mobs.size() && ShapeshiftService.capacity(p) == own,
                    "A Level 10 empath with a Set Level 1 copy remembers " + own + " shapes, not " + ShapeshiftService.capacity(p));
            for (EntityType<?> mob : mobs) ShapeshiftService.learn(p, mob);
            h.assertTrue(ShapeshiftService.library(p).equals(mobs), "None is forgotten to fit the Set Level: " + ShapeshiftService.library(p));

            ShapeshiftForm pig = ShapeshiftForm.of(EntityType.PIG);
            tap(h, p, AbilitySlot.PRIMARY, true);
            h.assertTrue(ShapeshiftService.choose(p, pig.key()), "The pig is worn before the switch");
            MimicryService.remember(p, ModAbilities.SUPERSPEED_ID, 1);
            h.assertTrue(!ModAbilities.SHAPESHIFTING_ID.equals(channeled(p)), "Another set is channeled");
            h.assertTrue(ShapeshiftService.library(p).equals(mobs), "Channeling another set forgets no shape");

            for (int i = 0; i < 4 && !ModAbilities.SHAPESHIFTING_ID.equals(channeled(p)); i++) MimicryService.recall(p, 1);
            h.assertTrue(ModAbilities.SHAPESHIFTING_ID.equals(channeled(p)), "Shapeshifting is channeled again");
            h.assertTrue(ShapeshiftService.capacity(p) == own && ShapeshiftService.library(p).equals(mobs), "Every shape is still there");
            ShapeshiftService.forget(p);
            tap(h, p, AbilitySlot.PRIMARY, true);
            h.runAfterDelay(12, () -> {
                try {
                    h.assertTrue(ShapeshiftService.choose(p, pig.key()) && pig.equals(ShapeshiftService.worn(p)),
                            "The wheel still gives the oldest shape after the switch");
                    MimicryService.forgetSlot(p, MimicryService.memory(p).selectedSlot());
                    h.assertTrue(ShapeshiftService.library(p).equals(mobs), "Letting the copy go forgets no shape either");
                    h.succeed();
                } finally { ShapeshiftService.forget(p); MimicryService.forget(p); }
            });
        } catch (RuntimeException e) { ShapeshiftService.forget(p); MimicryService.forget(p); throw e; }
    }

    /**
     * Barrel Roll comes with Flight for free, so a copy of Flight has it too (the user's report, December 2026: an
     * empath's roll did nothing). Left, right and a backflip, one straight after the other, at the copy's price.
     */
    @GameTest(template = "rewind_empty", batch = "borrowed.barrel_roll")
    public static void aCopyOfFlightBarrelRolls(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.FLIGHT_ID);
        p.setPos(p.position().add(0, 30, 0)); p.setOnGround(false);
        try {
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.CANNOT_USE, "No roll before taking off");
            tap(h, p, AbilitySlot.PRIMARY);
            h.assertTrue(FlightService.hasActiveSession(p), "The Echo of Free Flight takes off");
            var hud = PlayerPowerSyncService.innate(p, ModAbilities.MIMICRY_ID);
            h.assertTrue(hud.size() == 1 && hud.get(0).actionKey().equals(FlightSkillService.ROLL),
                    "The client is told a borrowed flight can roll (it shows the ring and reads the keys): " + hud);
            for (int side : new int[] {-1, 1, 0}) {
                double before = PlayerEnergyService.getStamina(p);
                h.assertTrue(FlightSkillService.requestRoll(p, side) == AbilityUseResult.SUCCESS && FlightSkillService.isRolling(p),
                        "A borrowed flight rolls (side " + side + ")");
                h.assertTrue(FlightSkillService.isFlipping(p) == (side == 0), "Back is the backflip");
                double paid = before - PlayerEnergyService.getStamina(p);
                h.assertTrue(paid > 0 && Math.abs(paid - hud.get(0).energy()) <= 1.01, "It pays what the ring says: " + paid + " of " + hud.get(0).energy());
                for (int i = 0; i < 3; i++) FlightSkillService.tick(p);
                h.assertTrue(FlightSkillService.isRolling(p) && p.getDeltaMovement().length() > .3, "It is still rolling three ticks on");
                for (int i = 0; i < 25; i++) FlightSkillService.tick(p);
                h.assertTrue(!FlightSkillService.isRolling(p), "The roll ends");
            }
            MimicryService.remember(p, ModAbilities.PYROKINESIS_ID, 5);
            h.assertTrue(PlayerPowerSyncService.innate(p, ModAbilities.MIMICRY_ID).isEmpty(), "Channeling another set takes the roll away");
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.CANNOT_USE && !FlightSkillService.isRolling(p),
                    "And no roll goes without Flight channeled");
            h.succeed();
        } finally {
            FlightSkillService.forget(p); FlightService.stopForPowerRemoval(p); FlightService.forgetCruise(p);
            com.jayptucker.heroesevolved.flight.FlightDynamicsService.forget(p); MimicryService.forget(p);
        }
    }
    private static ResourceLocation channeled(ServerPlayer p) {
        return MimicryService.memory(p).current();
    }
}
