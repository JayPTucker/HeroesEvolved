package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Slowed time as a whole ({@link TimeFlow}): the speedster's drag, who is hidden, fuses, and the picture sent to clients. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeFlowGameTests {
    private static final class Scene implements AutoCloseable {
        final GameTestHelper h;
        final List<ServerPlayer> players = new ArrayList<>();
        Scene(GameTestHelper h) { this.h = h; }
        ServerPlayer player(ResourceLocation power, int tier, double x) {
            var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "time-flow"));
            player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))).add(x, 0, 0));
            if (power != null) player.setData(ModDataAttachments.PLAYER_ABILITIES,
                    PlayerAbilityData.empty().assignDormant(power).unlock(power));
            PlayerProgressionService.setLevel(player, tier);
            PlayerList list = h.getLevel().getServer().getPlayerList();
            TimeFlowGameTests.<List<ServerPlayer>>field(list, "players").add(player);
            TimeFlowGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(player.getUUID(), player);
            players.add(player);
            return player;
        }
        @Override public void close() {
            for (var player : players) {
                TimeStopService.stop(player); TimeSlowService.stop(player); AdvancedTechniques.endPerception(player);
                TimeVeil.forget(player);
                player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SpeedService.STRIDE);
                PlayerTimeSlow.update(player);
            }
            PlayerList list = h.getLevel().getServer().getPlayerList();
            for (var player : players) {
                TimeFlowGameTests.<List<ServerPlayer>>field(list, "players").remove(player);
                TimeFlowGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(player.getUUID());
            }
            TemporalVoiceState.publish(h.getLevel().getServer());
        }
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-6; }

    private static void run(ServerPlayer speedster) {
        speedster.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(
                new AttributeModifier(SpeedService.STRIDE, 4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @GameTest(template = "rewind_empty", batch = "time.flow_drag")
    public static void aSpeedsterAtSpeedIsDraggedNotSlowed(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var traveller = scene.player(ModAbilities.TIME_MANIPULATION_ID, 5, 0);
            var speedster = scene.player(ModAbilities.SUPERSPEED_ID, 3, 2);
            var walker = scene.player(null, 1, -2);
            var friend = scene.player(null, -1, -2);
            TimeSlowService.start(traveller, 5);
            double slowed = PlayerTimeSlow.rate(update(walker));
            h.assertTrue(slowed < 0.2 && near(PlayerTimeSlow.movementScale(walker), 1),
                    "An ordinary player crawls in Between Seconds, slowed whole by the rate, not in the stride (" + slowed + ")");
            h.assertTrue(near(PlayerTimeSlow.rate(update(speedster)), slowed), "So does a speedster standing about");
            run(speedster);
            h.assertTrue(near(PlayerTimeSlow.movementScale(update(speedster)), TimeFlow.DRAG_SLOW),
                    "At speed, a speedster is dragged as if running in water: still fast, not as fast");
            h.assertTrue(near(PlayerTimeSlow.rate(speedster), 1), "and the drag replaces the slowing: their time runs whole");
            h.assertTrue(speedster.getAttribute(Attributes.ATTACK_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_slow")) == null,
                    "and their hands stay quick");
            h.assertTrue(TimeFlow.style(traveller) == TimeFlow.TIME && TimeFlow.style(speedster) == TimeFlow.SPEED
                    && TimeFlow.style(walker) == TimeFlow.NONE, "The traveller and the runner move through it; the walker is caught in it");
            // Voices: seeing the caster as a blur and dragging the runner change nothing about who can be heard.
            update(friend);
            TemporalVoiceState.publish(h.getLevel().getServer());
            h.assertTrue(!TemporalVoiceState.frozen(walker.getUUID()) && !TemporalVoiceState.frozen(traveller.getUUID())
                    && !TemporalVoiceState.frozen(speedster.getUUID()), "In slowed time nobody's voice stops: the walker speaks on, slowly");
            h.assertTrue(TemporalVoiceState.dragged(walker.getUUID(), traveller.getUUID())
                    && TemporalVoiceState.dragged(walker.getUUID(), speedster.getUUID())
                    && TemporalVoiceState.dragSpeed(walker.getUUID()) == TemporalVoice.Drag.FLOOR,
                    "Those outside the slowed time hear the walker dragged out, as slow as a voice still carries words");
            h.assertTrue(!TemporalVoiceState.blocks(walker.getUUID(), friend.getUUID())
                    && !TemporalVoiceState.dragged(walker.getUUID(), friend.getUUID()),
                    "Two caught in the same slowed time hear each other plainly");
            h.assertTrue(!TemporalVoiceState.dragged(traveller.getUUID(), walker.getUUID())
                    && TemporalVoiceState.dragSpeed(traveller.getUUID()) == 1, "The traveller's voice isn't dragged: they move whole");
            h.assertTrue(!TemporalVoiceState.blocks(traveller.getUUID(), speedster.getUUID())
                    && !TemporalVoiceState.blocks(speedster.getUUID(), traveller.getUUID()), "The traveller and the runner hear each other");
            h.assertTrue(TemporalVoiceState.blocks(walker.getUUID(), traveller.getUUID())
                    && TemporalVoiceState.blocks(traveller.getUUID(), walker.getUUID()), "Neither way leaks between them and the walker");
            TimeSlowService.stop(traveller);
            h.assertTrue(near(PlayerTimeSlow.movementScale(update(speedster)), 1), "Out of slowed time the run is whole again");
            TemporalVoiceState.publish(h.getLevel().getServer());
            h.assertTrue(!TemporalVoiceState.blocks(walker.getUUID(), traveller.getUUID()) && !TemporalVoiceState.frozen(walker.getUUID()),
                    "and ordinary voice resumes");

            AdvancedTechniques.startPerception(speedster);
            h.assertTrue(near(PlayerTimeSlow.movementScale(update(speedster)), 1),
                    "Their own Perception never drags at them: Accelerate keeps its full pace");
            speedster.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SpeedService.STRIDE);
            h.assertTrue(near(PlayerTimeSlow.movementScale(update(speedster)), 1), "but walking in it, they are never slowed");
            // A speedster's slowmo slows the walker as Between Seconds does, so their voice drags too, for as long as it
            // lasts; it was silenced after a three-second fall until December 2026 (Discord).
            h.assertTrue(PlayerTimeSlow.rate(update(walker)) < 1, "Perception slows the walker");
            TemporalVoiceState.publish(h.getLevel().getServer());
            h.assertTrue(!TemporalVoiceState.frozen(walker.getUUID()) && TemporalVoiceState.slowed(walker.getUUID())
                    && TemporalVoiceState.dragged(walker.getUUID(), speedster.getUUID()),
                    "In Perception the walker speaks on, heard dragged out by the speedster");
            AdvancedTechniques.endPerception(speedster);
            update(walker);

            TimeStopService.start(traveller, 5);
            run(speedster);
            h.assertTrue(near(PlayerTimeSlow.movementScale(update(speedster)), TimeFlow.DRAG_STOP), "Stopped time drags harder");
            TemporalVoiceState.publish(h.getLevel().getServer());
            h.assertTrue(TemporalVoiceState.frozen(walker.getUUID()) && !TemporalVoiceState.blocks(traveller.getUUID(), speedster.getUUID()),
                    "Stopped, the walker is silent and the two who move in time still hear each other");
            h.succeed();
        }
    }

    private static ServerPlayer update(ServerPlayer player) { PlayerTimeSlow.update(player); return player; }

    @GameTest(template = "rewind_empty", batch = "time.flow_veil")
    public static void onlyStoppedTimeHidesTheCaster(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var traveller = scene.player(ModAbilities.TIME_MANIPULATION_ID, 5, 0);
            var bystander = scene.player(null, 1, 3);
            Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
            zombie.setPos(traveller.position().add(0, 0, 3));
            // Real fields: who is fooled by the stand-in depends on who a field holds.
            TimeSlowService.start(traveller, 5);
            h.assertTrue(TimeVeil.veiled(traveller) && !TimeVeil.hiding(traveller), "Slowed time hides nobody: they are seen as a blur");
            h.assertTrue(!TimeVeil.masks(bystander, traveller.position()), "so nothing drawn beside them is hidden either");
            Vec3 started = traveller.position();
            traveller.setPos(started.add(4, 0, 0));
            h.assertTrue(TimeVeil.perceivedTarget(zombie, traveller).position().distanceTo(started) < 1e-6,
                    "A slowed zombie still swings at where it last saw them");
            TimeStopService.start(traveller, 5);
            h.assertTrue(TimeVeil.hiding(traveller) && TimeVeil.masks(bystander, traveller.position()), "Stopping time hides them");
            h.assertTrue(TimeVeil.perceivedTarget(zombie, traveller).position().distanceTo(traveller.position()) < 1e-6,
                    "The stand-in stands where time stopped, not where the slow began");
            TimeStopService.stop(traveller);
            h.assertTrue(TimeVeil.veiled(traveller) && !TimeVeil.hiding(traveller), "Time starts again but stays slowed: seen again");
            TimeSlowService.stop(traveller);
            h.assertTrue(!TimeVeil.veiled(traveller), "and with every reason gone, the veil is gone");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.flow_fuse")
    public static void fusesBurnSlowlyEnoughToAnswer(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var speedster = scene.player(ModAbilities.SUPERSPEED_ID, 3, 0);
            Creeper creeper = EntityType.CREEPER.create(h.getLevel());
            creeper.setPos(speedster.position().add(3, 0, 0));
            AdvancedTechniques.startPerception(speedster);
            h.assertTrue(TemporalMobTime.interval(creeper) == 3, "Perception slows a creeper to a third");
            creeper.setSwellDir(1);
            h.assertTrue(TemporalMobTime.interval(creeper) == TimeFlow.FUSE_INTERVAL, "but a lit one burns six times slower");
            h.assertTrue(TimeFlow.fuse(20) == 20 && TimeFlow.fuse(1) == 1, "Slower fields keep their own rate; normal time is untouched");
            AdvancedTechniques.endPerception(speedster);
            h.assertTrue(TemporalMobTime.interval(creeper) == 1, "Out of slowed time the fuse runs as normal");
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.flow_payload")
    public static void thePictureIsResentOnlyWhenItChanges(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        var slow = new TimeFlow.Field(owner, 7, Level.OVERWORLD, Vec3.ZERO, 32, 9);
        var same = new TimeFlow.Field(owner, 7, Level.OVERWORLD, Vec3.ZERO, 32, 9);
        var stop = new TimeFlow.Field(owner, 7, Level.OVERWORLD, Vec3.ZERO, 32, 0);
        var shifted = new TimeFlow.Field(owner, 7, Level.OVERWORLD, new Vec3(5, 0, 0), 32, 0);
        var runner = List.of(new TimeFlowPayload.Mover(7, TimeFlow.TIME, -1));
        h.assertTrue(TimeFlowPayload.of(true, List.of(slow), runner).sameAs(TimeFlowPayload.of(true, List.of(same), runner)),
                "An unchanged field isn't re-sent (fields stay where they began, so the owner walking changes nothing)");
        h.assertTrue(!TimeFlowPayload.of(true, List.of(stop), runner).sameAs(TimeFlowPayload.of(true, List.of(shifted), runner)),
                "A field somewhere else is");
        h.assertTrue(!TimeFlowPayload.of(true, List.of(slow), runner).sameAs(TimeFlowPayload.of(true, List.of(slow), List.of())),
                "So is a change in who moves through it");
        h.succeed();
    }

    /**
     * A ragdoll is a set of Sable rigid bodies that Sable steps itself, so slowed time never reached it (Discord,
     * December 2026). {@code RagdollTime.Pace} keeps a body at a field's pace before each substep; here a body is stepped
     * the way Sable steps it (gravity, then motion) and must follow the same throw in its own, slower time, hang where
     * it is while time stops, and pick up the motion it had when time runs again.
     */
    @GameTest(template = "rewind_empty", batch = "time.flow_ragdoll")
    public static void aRagdollKeepsTheFieldsPace(GameTestHelper h) {
        var pace = new com.jayptucker.heroesevolved.compat.ragdoll.RagdollTime.Pace("minecraft:overworld");
        var g = new org.joml.Vector3d(0, -9.81, 0);
        var x = new org.joml.Vector3d(10, 70, 10);
        var v = new org.joml.Vector3d(2, 4, 0);
        var w = new org.joml.Vector3d(0, 3, 0);
        var dv = new org.joml.Vector3d();
        var dw = new org.joml.Vector3d();
        var turn = new org.joml.Quaterniond();
        double dt = 0.05 / 4, r = com.jayptucker.heroesevolved.compat.ragdoll.RagdollTime.Pace.rate(4);
        // Thrown in Between Seconds (one tick in four) for twenty ticks of four substeps.
        for (int i = 0; i < 80; i++) {
            h.assertFalse(pace.step(r, v, w, g, dt, x, turn, dv, dw), "Slowed time never holds a body");
            v.add(dv);
            w.add(dw);
            v.fma(dt, g);
            x.fma(dt, v);
        }
        // The same throw in its own time: five ticks' worth.
        var tx = new org.joml.Vector3d(10, 70, 10);
        var tv = new org.joml.Vector3d(2, 4, 0);
        for (int i = 0; i < 80; i++) {
            tv.fma(dt * r, g);
            tx.fma(dt * r, tv);
        }
        h.assertTrue(x.distance(tx) < 1e-6, "Twenty slowed ticks carry it as far as five free ones: " + x + " against " + tx);
        h.assertTrue(v.distance(new org.joml.Vector3d(tv).mul(r)) < 1e-6 && Math.abs(w.y - 3 * r) < 1e-9,
                "It moves and spins at a quarter of its own speed: " + v + ", " + w.y);
        // Time stops: it is held where it is, whatever it was doing.
        var held = new org.joml.Vector3d(x);
        for (int i = 0; i < 40; i++) {
            h.assertTrue(pace.step(0, v, w, g, dt, x, turn, dv, dw), "Stopped time holds the body");
            x.set(held);
            v.zero();
            w.zero();
        }
        h.assertTrue(pace.pace() == 0 && !pace.free(), "...and keeps it");
        // Time runs again: it picks up the motion it had, at full speed.
        h.assertFalse(pace.step(1, v, w, g, dt, x, turn, dv, dw), "Free time lets it go");
        v.add(dv);
        w.add(dw);
        h.assertTrue(v.distance(tv) < 1e-6 && Math.abs(w.y - 3) < 1e-9, "It flies on as it was flying when time stopped: " + v);
        h.assertTrue(pace.free(), "...and is no longer kept");
        h.succeed();
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { var field = PlayerList.class.getDeclaredField(name); field.setAccessible(true); return (T) field.get(list); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
}
