package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A speedster or time traveller held in someone else's slowed or stopped time presses their own slow or stop to move in
 * it (December 2026): a field an empath holds through a borrowed Space-Time set, an empath channeling Space-Time joining
 * one, and two fields at once, overlapping or apart, one ending while the other holds. Every press is the real key path
 * ({@link AbilityUseService#activateAssignedAction}), which a frozen player reaches too.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeJoinGameTests {
    /** Players kept in the player list (the picture and the voice snapshot walk it), taken out again at the end. */
    static final class Scene implements AutoCloseable {
        final GameTestHelper h;
        final List<ServerPlayer> players = new ArrayList<>();
        Scene(GameTestHelper h) { this.h = h; }

        ServerPlayer player(String name, int x, int z, PlayerAbilityData powers) {
            var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
            // Listed players are sent the time every second: without a channel the server crashes (previews.md).
            try {
                var connection = player.connection.getConnection();
                var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
            h.getLevel().setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
            player.setPos(Vec3.atBottomCenterOf(at));
            player.setYRot(0);
            player.setXRot(0);
            player.setOnGround(true);
            player.setData(ModDataAttachments.PLAYER_ABILITIES, powers);
            PlayerProgressionService.setLevel(player, 5);
            PlayerEnergyService.restore(player, 999);
            PlayerList list = h.getLevel().getServer().getPlayerList();
            TimeJoinGameTests.<List<ServerPlayer>>field(list, "players").add(player);
            TimeJoinGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(player.getUUID(), player);
            players.add(player);
            return player;
        }

        ServerPlayer traveller(int x, int z) {
            return player("join-traveller", x, z, PlayerAbilityData.empty()
                    .assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        }

        /** An empath channeling a Space-Time set they carry at Set Level 5. */
        ServerPlayer empath(int x, int z) {
            var player = player("join-empath", x, z, PlayerAbilityData.empty()
                    .assignDormant(ModAbilities.MIMICRY_ID).unlock(ModAbilities.MIMICRY_ID));
            MimicryService.remember(player, ModAbilities.TIME_MANIPULATION_ID, 5);
            return player;
        }

        /** A speedster with Perception on their first key. */
        ServerPlayer speedster(int x, int z) {
            var player = player("join-runner", x, z, PlayerAbilityData.empty()
                    .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
            var learned = new HashSet<>(Set.of("superspeed_2_0", AdvancedTechniques.PERCEPTION_ID));
            player.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SUPERSPEED_ID.toString(),
                    new SkillTreeData.Build(5, learned, Map.of(), 6)));
            h.assertTrue(SkillTreeService.equip(player, AbilitySlot.PRIMARY, AdvancedTechniques.PERCEPTION_ID), "Perception equips");
            return player;
        }

        @Override public void close() {
            for (var player : players) {
                TemporalSharing.leave(player, false);
                TimeStopService.stop(player);
                TimeSlowService.stop(player);
                AdvancedTechniques.stopPerception(player);
                MimicryService.forget(player);
                TimeVeil.forget(player);
                PlayerTimeSlow.update(player);
            }
            PlayerList list = h.getLevel().getServer().getPlayerList();
            for (var player : players) {
                TimeJoinGameTests.<List<ServerPlayer>>field(list, "players").remove(player);
                TimeJoinGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(player.getUUID());
            }
            TimeFieldTestSupport.reset();
            TemporalVoiceState.publish(h.getLevel().getServer());
        }
    }

    private static AbilityUseResult press(ServerPlayer player, AbilitySlot slot) {
        return AbilityUseService.activateAssignedAction(player, slot, false);
    }

    /** What the player tick would work out: how slowed they are, and what their note says. */
    private static double rate(ServerPlayer player) {
        PlayerTimeSlow.update(player);
        return PlayerTimeSlow.rate(player);
    }

    /** The host whose clock the picture draws under {@code player}, or -1. */
    private static int clock(ServerPlayer player) {
        TimeFlowPayload.Mover mover = TimeFlow.mover(TimeFlow.fields(player.getServer()), player);
        return mover == null ? -1 : mover.host();
    }

    // ------------------------------------------------------------------
    // A field an empath holds, and an empath joining
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "time.join.empath_field")
    public static void aTravellerJoinsTheSlowedTimeAnEmpathBorrowedAndLetsGo(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var empath = scene.empath(1, 1);
            var traveller = scene.traveller(4, 1);
            var server = h.getLevel().getServer();
            h.assertTrue(press(empath, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TimeSlowService.hasActiveField(empath),
                    "The empath's Echo of Between Seconds slows time");
            h.assertTrue(rate(traveller) < 1, "It holds a traveller standing in it");
            h.assertTrue((TimeHeld.state(traveller) & TimeHeld.JOIN) != 0, "Their note says their own slow or stop would join it");
            var friend = scene.player("join-friend", 2, 2, PlayerAbilityData.empty());
            h.assertTrue(rate(friend) < 1 && TimeHeld.state(friend) == TimeHeld.SLOWED,
                    "Someone with no time power is held and never told to join");
            h.assertTrue(TemporalSharing.include(empath, friend) && rate(friend) == 1,
                    "The empath invites a player into their borrowed time with a touch, as its owner does");

            h.assertTrue(press(traveller, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(traveller),
                    "Their own Between Seconds joins the empath's time");
            h.assertTrue(!TimeSlowService.hasActiveField(traveller), "It starts no field of their own");
            h.assertTrue(rate(traveller) == 1 && TimeHeld.state(traveller) == TimeHeld.FREE, "They move at full speed in it");
            h.assertTrue(clock(traveller) == empath.getId(), "And wear the empath's clock under their feet");
            TemporalSharing.tick(server);
            h.assertTrue(TemporalSharing.joined(traveller) && rate(traveller) == 1, "The join holds past the sharing tick");

            h.assertTrue(press(traveller, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && !TemporalSharing.joined(traveller)
                    && rate(traveller) < 1, "Pressing it again lets the empath's time hold them again");
            h.assertTrue(press(traveller, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && rate(traveller) == 1,
                    "And again joins it");

            h.assertTrue(press(empath, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && !TimeSlowService.hasActiveField(empath),
                    "A second press of the Echo lets time run on");
            TemporalSharing.tick(server);
            h.assertTrue(!TemporalSharing.joined(traveller) && rate(traveller) == 1 && clock(traveller) == -1,
                    "With no other field left the join lapses, and with it the clock");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.join.stopped")
    public static void aFrozenEmpathAndAFrozenSpeedsterJoinStoppedTime(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var owner = scene.traveller(1, 1);
            var empath = scene.empath(4, 1);
            var runner = scene.speedster(7, 1);
            var server = h.getLevel().getServer();
            TimeStopService.start(owner, 5);
            h.assertTrue(TimeStopService.isStopped(empath) && TimeStopService.isStopped(runner), "Still World freezes them both");

            h.assertTrue(press(empath, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(empath),
                    "A frozen empath channeling Space-Time joins with their Echo of Between Seconds (H holds Freeze too)");
            h.assertTrue(!TimeStopService.isStopped(empath) && !TimeStopService.hasActiveField(empath),
                    "They move in the traveller's stopped time, holding none of their own");
            h.assertTrue(press(runner, AbilitySlot.PRIMARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(runner),
                    "A frozen speedster joins with Perception");
            h.assertTrue(!TimeStopService.isStopped(runner) && !AdvancedTechniques.perceiving(runner),
                    "They move in it too, without a Perception of their own");
            h.assertTrue(clock(runner) == owner.getId() && clock(empath) == owner.getId(), "Both wear the traveller's clock");
            h.assertTrue(TimeFlow.holding(runner) == null, "No field holds a joiner, so none drags at their run");

            h.assertTrue(press(runner, AbilitySlot.PRIMARY) == AbilityUseResult.SUCCESS && TimeStopService.isStopped(runner),
                    "The speedster's Perception again lets time take them");
            TimeStopService.stop(owner);
            TemporalSharing.tick(server);
            h.assertTrue(!TemporalSharing.joined(empath) && !TimeStopService.isStopped(empath), "When time runs again the join is over");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.join.empath_held")
    public static void anEmpathsBorrowedFieldLastsWhileAnotherTravellerStopsThem(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var empath = scene.empath(1, 1);
            var traveller = scene.traveller(4, 1);
            var server = h.getLevel().getServer();
            h.assertTrue(press(empath, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS, "The empath slows time");
            // The traveller presses Shift + H: their own Freeze (Still World), not a join.
            h.assertTrue(AbilityUseService.activateAssignedAction(traveller, AbilitySlot.SECONDARY, true) == AbilityUseResult.SUCCESS
                    && TimeStopService.hasActiveField(traveller) && !TemporalSharing.joined(traveller),
                    "Shift and Still World stop time as ever, even inside someone else's slowed time");
            h.assertTrue(TimeStopService.isStopped(empath), "It freezes the empath");
            TimeSlowService.tick(server);
            h.assertTrue(TimeSlowService.hasActiveField(empath), "Their borrowed field lasts while they are frozen, as its owner's would");
            h.succeed();
        }
    }

    // ------------------------------------------------------------------
    // Two fields at once
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "time.join.overlapping")
    public static void aJoinerInTwoOverlappingFieldsMovesInBothUntilTheLastEnds(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var slower = scene.traveller(1, 1);
            var stopper = scene.traveller(3, 1);
            var joiner = scene.traveller(6, 1);
            var server = h.getLevel().getServer();
            TimeSlowService.start(slower, 5);
            TimeStopService.start(stopper, 5);
            h.assertTrue(TimeStopService.isStopped(joiner), "Standing in both, stopped time holds them");
            TimeFlow.Field held = TimeFlow.holding(joiner);
            h.assertTrue(held != null && held.stopped() && held.owner().equals(stopper.getUUID()), "The stopped field is the one that holds them");

            h.assertTrue(press(joiner, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(joiner),
                    "Their Between Seconds joins");
            h.assertTrue(TemporalSharing.movesWith(slower.getUUID(), joiner) && TemporalSharing.movesWith(stopper.getUUID(), joiner),
                    "They join both fields they stand in");
            h.assertTrue(!TimeStopService.isStopped(joiner) && rate(joiner) == 1, "So neither holds them");

            TimeStopService.stop(stopper);
            TemporalSharing.tick(server);
            h.assertTrue(TemporalSharing.joined(joiner) && rate(joiner) == 1, "When the stop ends they still move freely in the slow");
            TimeSlowService.stop(slower);
            TemporalSharing.tick(server);
            h.assertTrue(!TemporalSharing.joined(joiner) && rate(joiner) == 1, "When the last field ends the join is over");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.join.apart")
    public static void aJoinerWalksFromOneFieldIntoAnotherAndKeepsMoving(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            TimeFieldTestSupport.radius(6);
            var slower = scene.traveller(1, 1);
            var stopper = scene.traveller(31, 1);
            var joiner = scene.traveller(3, 1);
            var server = h.getLevel().getServer();
            TimeSlowService.start(slower, 5);
            TimeStopService.start(stopper, 5);
            h.assertTrue(rate(joiner) < 1 && !TimeStopService.isStopped(joiner), "Apart, only the slow holds them");

            h.assertTrue(press(joiner, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(joiner)
                    && rate(joiner) == 1, "They join it");
            h.assertTrue(!TemporalSharing.movesWith(stopper.getUUID(), joiner), "Not yet the far stop");

            Vec3 inStop = stopper.position().add(2, 0, 0);
            joiner.setPos(inStop);
            TemporalSharing.tick(server);
            h.assertTrue(!TimeStopService.isStopped(joiner) && clock(joiner) == stopper.getId(),
                    "Walking into the other field they move in it too, wearing its clock");
            TimeSlowService.stop(slower);
            TemporalSharing.tick(server);
            h.assertTrue(TemporalSharing.joined(joiner) && !TimeStopService.isStopped(joiner),
                    "The first field ending doesn't end the join while they stand in the second");

            h.assertTrue(press(joiner, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && !TemporalSharing.joined(joiner)
                    && TimeStopService.isStopped(joiner), "The key they joined with lets the stop hold them");
            // Freeze is Shift + H since Trello #271, so the same key joins again.
            h.assertTrue(press(joiner, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TemporalSharing.joined(joiner)
                    && !TimeStopService.isStopped(joiner), "The key joins again");

            joiner.setPos(stopper.position().add(30, 0, 0));
            h.assertTrue(press(joiner, AbilitySlot.SECONDARY) == AbilityUseResult.SUCCESS && TimeSlowService.hasActiveField(joiner),
                    "Out of every field, their other key does its own move: Between Seconds of their own");
            h.succeed();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object owner, String name) {
        try {
            var field = PlayerList.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
