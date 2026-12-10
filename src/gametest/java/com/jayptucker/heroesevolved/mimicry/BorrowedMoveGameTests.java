package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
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
        h.assertTrue(action.canUse(context(p, modifier)) && action.activate(context(p, modifier)) == AbilityActivationResult.SUCCESS,
                "The Echo of " + slot + " activates");
        action.release(context(p, modifier));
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
            h.assertTrue(TimeStopService.hasActiveField(p), "A borrowed Still World holds past the time tick");
            h.assertTrue(stop.deactivateOnPress(context(p)) && stop.deactivate(context(p)) && !TimeStopService.hasActiveField(p),
                    "A second press of the Echo ends Still World, as it does for its owner");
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
            tap(h, p, AbilitySlot.SECONDARY);
            SonicService.tick(p.getServer());
            h.assertTrue(SonicService.hasNote(p), "A borrowed Note stays where it was set (it was dropped the next tick)");
            h.succeed();
        } finally { SonicService.forget(p); MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "borrowed.sonic_wall")
    public static void anEchoesWallOfSoundKeepsStandingPastTheSonicTick(GameTestHelper h) {
        ServerPlayer p = empath(h, ModAbilities.SONIC_RESONANCE_ID);
        try {
            tap(h, p, AbilitySlot.TERTIARY);
            SonicService.tick(p.getServer());
            h.assertTrue(SonicService.hasWall(p), "A borrowed Wall keeps standing (it was dropped the next tick)");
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
            h.assertTrue(jets.deactivateOnPress(context(p)), "A second press of the Echo lands, as it does for a pyrokinetic");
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
}
