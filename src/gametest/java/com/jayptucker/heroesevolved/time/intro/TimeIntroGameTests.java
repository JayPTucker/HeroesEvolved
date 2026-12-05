package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.VisionReachPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeIntroGameTests {
    @SuppressWarnings("unchecked")
    private static <T> T field(PlayerList list, String name) {
        try {
            Field field = PlayerList.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(list);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 pos, String name) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch);
                // FakePlayer's no-op network handler does not apply server teleports to coordinates.
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        // Dimension transitions query negotiated channels even for the no-op fake connection.
        try {
            Connection connection = player.connection.getConnection();
            if (connection.channel() == null) {
                Field channel = Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                channel.set(connection, new EmbeddedChannel());
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        // Test players aren't ticked, so the spawn protection a real player loses in three seconds never wears off.
        try {
            Field spawnGuard = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            spawnGuard.setAccessible(true);
            spawnGuard.setInt(player, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        player.setPos(pos);
        player.setYRot(37);
        player.setXRot(-12);
        helper.getLevel().addNewPlayer(player);
        PlayerList list = helper.getLevel().getServer().getPlayerList();
        TimeIntroGameTests.<List<ServerPlayer>>field(list, "players").add(player);
        TimeIntroGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(player.getUUID(), player);
        return player;
    }

    private static void remove(ServerPlayer player) {
        com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(player);
        TimeIntroService.logout(player);
        PlayerList list = player.getServer().getPlayerList();
        TimeIntroGameTests.<List<ServerPlayer>>field(list, "players").remove(player);
        TimeIntroGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(player.getUUID());
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    /** Runners keep to the middle of a road: from a planter-lined sidewalk (where one stood stuck) and from any lot. */
    @GameTest(template = "rewind_empty", batch = "TimeIntroGameTests.runnerLanes")
    public static void runnersKeepToTheRoad(GameTestHelper helper) {
        for (double x : new double[] {-1.5, -3.0, 9.5, 12.0, 20.5, -18.5, 30.5, -30.5, 40.5})
            for (int i = 0; i < 12; i++) {
                double lane = VisionCrowd.lane(x, i);
                helper.assertTrue(com.jayptucker.heroesevolved.time.intro.city.CityGrid.lx((int) Math.floor(lane)) < com.jayptucker.heroesevolved.time.intro.city.CityGrid.ROAD,
                        "A runner from x " + x + " heads down a road, not a sidewalk: " + lane);
                helper.assertTrue(Math.abs(lane - x) <= com.jayptucker.heroesevolved.time.intro.city.CityGrid.BLOCK / 2.0 + 2.5,
                        "...the nearest one: " + x + " -> " + lane);
            }
        helper.assertTrue(VisionCrowd.STUCK < VisionCrowd.STUCK_HOP, "Sideways to the road first, then the hop");
        helper.succeed();
    }

    /** The first traveller folds to each player in turn, takes them along, and moves on with everyone gathered. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "TimeIntroGameTests.gatherEveryone")
    public static void gatherFetchesEachPlayerInTurn(GameTestHelper helper) {
        Vec3 origin = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
        // Without the power the finished group is dropped from the queue, so no vision starts under the other tests.
        ServerPlayer owner = player(helper, origin, "gather-owner");
        ServerPlayer first = player(helper, origin.add(4, 0, 0), "gather-first");
        ServerPlayer second = player(helper, origin.add(0, 0, 6), "gather-second");
        List<ServerPlayer> players = List.of(owner, first, second);
        try {
            TimeGather.begin(owner, List.of(first, second), List.of(owner.getUUID()));
            helper.assertTrue(TimeGather.gathering(owner) && TimeIntroService.isQueued(owner), "The traveller starts gathering");
        } catch (RuntimeException e) { players.forEach(TimeIntroGameTests::remove); throw e; }
        helper.runAfterDelay(10, () -> {
            try {
                helper.assertTrue(owner.distanceTo(first) < 2.5, "The first fold lands beside the nearest player");
                helper.assertTrue(TimeGather.gathering(first) && !TimeGather.gathering(second), "and takes only them");
            } catch (RuntimeException e) { players.forEach(TimeIntroGameTests::remove); throw e; }
        });
        helper.runAfterDelay(10 + TimeGather.HOP_TICKS, () -> {
            try {
                helper.assertTrue(owner.distanceTo(second) < 2.5 && first.distanceTo(second) < 3,
                        "The next fold brings everyone gathered so far to the next player");
                helper.assertTrue(TimeGather.gathering(second), "who is taken too");
            } catch (RuntimeException e) { players.forEach(TimeIntroGameTests::remove); throw e; }
        });
        helper.runAfterDelay(20 + TimeGather.HOP_TICKS * 2, () -> {
            try {
                helper.assertTrue(!TimeGather.gathering(owner), "With nobody left, the group goes to the vision");
                helper.succeed();
            } finally { players.forEach(TimeIntroGameTests::remove); }
        });
    }

    /**
     * The whole vision, driven as players would: the held moment, the reach for the sword (refused from up the avenue),
     * thrown back to Ted's side, Peter sent for the man under the slab, Ted's plea, the reach that burns, the wave, time
     * stopped and run back, the beginning, Sylar's push, and home.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 6000, batch = "TimeIntroGameTests.fullSceneAudienceReturnAndRecovery")
    public static void fullSceneAudienceReturnAndRecovery(GameTestHelper helper) {
        ServerLevel source = helper.getLevel();
        ServerLevel city = source.getServer().getLevel(TimeIntroService.DIMENSION);
        helper.assertTrue(city != null, "City dimension must load from the datapack");
        boolean originalMobRule = source.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        List<ServerPlayer> players = new ArrayList<>();
        float[] health = {0};
        Vec3[] origin = {null};
        // Let the real server tick build the city before acquiring the power.
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready()
                && !TimeIntroService.sceneRunning() && !com.jayptucker.heroesevolved.story.AvenueService.running(), "Waiting for the city")).thenExecute(() -> {
            helper.assertTrue(source.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) == originalMobRule,
                    "Scene must not change the overworld's game rules");
            origin[0] = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
            ServerPlayer owner = player(helper, origin[0], "intro-owner");
            ServerPlayer edge = player(helper, origin[0].add(10, 0, 0), "intro-edge");
            ServerPlayer outside = player(helper, origin[0].add(10.01, 0, 0), "intro-outside");
            ServerPlayer leaving = player(helper, origin[0].add(0, 0, 4), "intro-leaving");
            players.addAll(List.of(owner, edge, outside, leaving));
            PlayerAbilityService.grantAbility(owner, ModAbilities.TIME_MANIPULATION_ID);
        }).thenIdle(12).thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0), edge = players.get(1), outside = players.get(2), leaving = players.get(3);
            // Act one: the Last Day's ending held still, Sylar out of nowhere behind Peter.
            helper.assertTrue(TimeIntroService.isCity(owner.level()), "Newly granted power must start the vision");
            helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.SWORD, "It opens on the held moment: " + TimeIntroService.phase());
            helper.assertTrue(owner.position().distanceToSqr(VisionGeometry.swordArrival()) < 30,
                    "The group arrives up the avenue in sight of Peter and Sylar: " + owner.position());
            double far = Math.hypot(owner.getX() - VisionGeometry.sylar().x, owner.getZ() - VisionGeometry.sylar().z);
            helper.assertTrue(far > VisionGeometry.BLUR_FROM && far < 32, "...far enough to see clearly, near enough to see it all: " + far);
            helper.assertTrue(city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.STORY_ACTOR.get(), a -> true).isEmpty(),
                    "The held moment is drawn, not acted: nobody stands in the street yet");
            helper.assertTrue(TimeIntroService.isCity(edge.level()), "Player exactly ten blocks away must join");
            helper.assertTrue(outside.level() == source, "Player beyond ten blocks must stay home");
            helper.assertTrue(TimeIntroService.isVisiting(leaving), "Audience must have a durable return ticket");
            helper.assertTrue(owner.getData(ModDataAttachments.TIME_INTRO_SEEN), "Owner must be marked seen");
            helper.assertTrue(!edge.getData(ModDataAttachments.TIME_INTRO_SEEN), "Companion without Time keeps own intro eligibility");
            helper.assertTrue(AbilityUseService.activateAssignedAction(owner, AbilitySlot.PRIMARY, false)
                    == AbilityUseResult.CANNOT_USE, "Players must not spend powers or teleport out during scene");
            float before = owner.getHealth();
            owner.hurt(city.damageSources().generic(), 10);
            helper.assertTrue(owner.getHealth() == before, "Scene must protect its visitors from damage");
            TimeIntroVisit saved = leaving.getData(ModDataAttachments.TIME_INTRO_VISIT);
            var json = TimeIntroVisit.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
            helper.assertTrue(TimeIntroVisit.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(saved),
                    "Recovery ticket must survive player serialization");
            TimeIntroService.logout(leaving);
            helper.assertTrue(leaving.level() == source && leaving.position().distanceToSqr(origin[0].add(0, 0, 4)) < 0.001,
                    "Disconnect must immediately return the departing visitor");
            // Simulate a reconnect after a crash that left a persisted city position.
            leaving.setData(ModDataAttachments.TIME_INTRO_VISIT, saved);
            leaving.teleportTo(city, 4, 64, 70, 180, 0);
            TimeIntroService.login(leaving);
            helper.assertTrue(leaving.level() == source && !TimeIntroService.isVisiting(leaving),
                    "Reconnect must recover an interrupted visitor");
            // The sword can't be reached from up the avenue; at his elbow it can.
            TimeIntroService.reach(owner, VisionReachPayload.SWORD);
            helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.SWORD, "A reach from up the avenue is refused");
            Vec3 hand = VisionGeometry.swordHand();
            owner.teleportTo(city, hand.x, CityGrid.STREET_Y, hand.z + 1.5, 180, 20);
            helper.assertTrue(VisionGeometry.reachesSword(owner.getEyePosition()), "Beside him, the sword is in reach");
            TimeIntroService.reach(owner, VisionReachPayload.SWORD);
            helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.GRAB, "Pressing the key there takes hold of it");
            helper.assertTrue(edge.position().distanceTo(VisionGeometry.swordHand()) < VisionGeometry.SWORD_REACH + 1.5,
                    "...and everyone is gathered round the sword with them: " + edge.position());
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.TED, "Waiting for the throw back"))
        .thenIdle(12).thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            // Act two: minutes earlier, at Ted's side.
            helper.assertTrue(owner.position().distanceToSqr(TimeIntroService.ARRIVAL) < 30,
                    "Thrown back up the avenue north of Ted: " + owner.position());
            var actors = city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.STORY_ACTOR.get(), actor -> true);
            helper.assertTrue(actors.size() == 3, "Peter, Sylar and Ted must be at ground zero: " + actors.size());
            helper.assertTrue(actors.stream().filter(a -> a.role() != Role.TED).allMatch(a -> a.getY() > IntroBlast.CENTER.y + 20),
                    "...Peter and Sylar fighting high in the sky over the plaza");
            helper.assertTrue(actors.stream().noneMatch(a -> a.role() == Role.TRAVELER), "No double comes for Peter any more");
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.crowdSize() >= TimeIntroService.VISION_CROWD - 6
                && city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.CIVILIAN.get(), TimeIntroService::isCurrentCrowd).size() == TimeIntroService.crowdSize(),
                "Scene must load the whole crowd on the streets: " + TimeIntroService.crowdSize() + " placed, "
                        + city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.CIVILIAN.get(), TimeIntroService::isCurrentCrowd).size() + " there"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            // Down by the plaza, Peter lands beside Ted, and whoever is near him is spoken to.
            TimeIntroService.skipTo(SkyFight.VISION.landAt() + 2);
            owner.teleportTo(city, IntroBlast.CENTER.x, CityGrid.STREET_Y, IntroBlast.CENTER.z - 5, 180, 0);
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.PETER, "Waiting for Peter to speak"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            helper.assertTrue(Dialogue.of(owner) != null, "Peter talks face to face, in the dialogue box");
            Dialogue.finish(owner);
            helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.PETER_GOES, "Sent for the man under the slab, Peter goes: " + TimeIntroService.beat());
            TimeIntroService.reach(owner, VisionReachPayload.TED);
            helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.PETER_GOES, "Ted can't be reached for before he asks");
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.TED, "Waiting for Ted to speak"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            helper.assertTrue(TimeIntroService.actor(Role.PETER) == null, "Peter has flown off to the market");
            Dialogue.finish(owner);
            helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.REACH, "Ted asks to be taken away: " + TimeIntroService.beat());
            health[0] = owner.getHealth();
            TimeIntroService.reach(owner, VisionReachPayload.TED);
            helper.assertTrue(TimeIntroService.beat() == TimeIntroService.Beat.BURN && TimeIntroService.burning(owner),
                    "Reaching for him puts a hand into his light");
        })).thenIdle(TimeIntroService.BURN_TICKS - 4).thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            helper.assertTrue(owner.getHealth() < health[0], "The hand burns: " + owner.getHealth() + " of " + health[0]);
            helper.assertTrue(owner.getHealth() >= 6, "...never past a few hearts: " + owner.getHealth());
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.isFrozen(players.get(0)), "Waiting for the wave and the stop"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.STOPPED, "Time stops before the blast reaches them");
            helper.assertTrue(TimeIntroService.isCity(owner.level()), "Frozen visitors are still in the city");
            helper.assertTrue(IntroBlast.distance(owner.getX(), owner.getZ()) >= VisionGeometry.HEAT - 0.01, "Nobody was let into the heat");
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.BEGINNING, "Waiting for the rewind to finish"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0);
            StoryActorEntity sylar = TimeIntroService.actor(Role.SYLAR), ted = TimeIntroService.actor(Role.TED);
            helper.assertTrue(sylar != null && ted != null && sylar.distanceTo(ted) < 2, "At the beginning, Sylar stands with his hand on Ted");
            helper.assertTrue(!TimeIntroService.isFrozen(owner), "...and the visitors can move again");
            owner.teleportTo(city, sylar.getX(), CityGrid.STREET_Y, sylar.getZ() - 6, 180, 0);
        })).thenWaitUntil(() -> helper.assertTrue(TimeIntroService.phase() == TimeIntroService.Phase.PUSH || !TimeIntroService.sceneRunning(),
                "Walking up to him brings time back, and he throws them off"))
        .thenWaitUntil(() -> helper.assertTrue(!TimeIntroService.sceneRunning(), "Waiting for the way home"))
        .thenExecute(() -> guarded(players, () -> {
            ServerPlayer owner = players.get(0), edge = players.get(1);
            helper.assertTrue(owner.level() == source && edge.level() == source, "Everyone must return at the end");
            helper.assertTrue(owner.position().distanceToSqr(origin[0]) < 0.001, "Owner must return to original position");
            helper.assertTrue(edge.position().distanceToSqr(origin[0]) < 16 && edge.position().distanceToSqr(origin[0]) > 0.5,
                    "Companions must land together beside the one whose power it is: " + edge.position());
            helper.assertTrue(owner.getYRot() == 37 && owner.getXRot() == -12, "Return must restore orientation");
            helper.assertTrue(!TimeIntroService.isVisiting(owner), "Completed visit must clear its ticket");
            helper.assertTrue(city.getForcedChunks().isEmpty(), "Scene chunk tickets must be released");
            helper.assertTrue(city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.CIVILIAN.get(), civilian -> true).isEmpty(), "Crowd must be removed");
            helper.assertTrue(city.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.STORY_ACTOR.get(), actor -> true).isEmpty(),
                    "Peter, Sylar and Ted must be removed");
            PlayerAbilityService.removeAssignedAbility(owner);
            PlayerAbilityService.grantAbility(owner, ModAbilities.TIME_MANIPULATION_ID);
        })).thenIdle(3).thenExecute(() -> {
            try {
                helper.assertTrue(players.get(0).level() == source, "Regranting the power must not repeat a seen intro");
            } finally { players.forEach(TimeIntroGameTests::remove); }
        }).thenSucceed();
    }

    /** Runs {@code check}, removing the test's players if it fails. */
    private static void guarded(List<ServerPlayer> players, Runnable check) {
        try {
            check.run();
        } catch (Throwable error) {
            players.forEach(TimeIntroGameTests::remove);
            throw error;
        }
    }

    @GameTest(template = "rewind_empty", batch = "TimeIntroGameTests.cityDetailsAndEscapeTiming")
    public static void cityDetailsAndEscapeTiming(GameTestHelper helper) {
        ServerLevel city = helper.getLevel().getServer().getLevel(TimeIntroService.DIMENSION);
        CivilianEntity stale = CivilianEntity.create(city, 0);
        stale.addTag("heroesevolved_time_intro_crowd");
        stale.moveTo(4, 64, 70, 0, 0);
        helper.assertTrue(!city.addFreshEntity(stale), "Saved crowd from an interrupted scene must not respawn");
        for (Vec3 arrival : new Vec3[] {TimeIntroService.ARRIVAL, VisionGeometry.swordArrival()}) {
            int ax = (int) Math.floor(arrival.x), az = (int) Math.floor(arrival.z);
            FractureCity.buildColumn(city, ax, az);
            helper.assertTrue(city.getBlockState(new BlockPos(ax, 63, az)).getBlock().getDescriptionId().endsWith("_concrete"),
                    "Arrival must have a solid, painted road: " + arrival);
            helper.assertTrue(city.getBlockState(new BlockPos(ax, 64, az)).isAir() && city.getBlockState(new BlockPos(ax, 65, az)).isAir(),
                    "Arrival must be unobstructed: " + arrival);
        }
        // A downtown tower's north face: glass behind its piers, somewhere up its height.
        FractureCity.rebuild(city, 11, -21, 28, -20);
        boolean glass = false;
        for (int x = 11; x <= 28 && !glass; x++)
            for (int z = -21; z <= -20 && !glass; z++)
                for (int y = 70; y < 130 && !glass; y++)
                    glass = city.getBlockState(new BlockPos(x, y, z)).getSoundType() == net.minecraft.world.level.block.SoundType.GLASS;
        helper.assertTrue(glass, "Building facades must have actual windows");
        // Act one: clear sight at the arrival, swimming worst at arm's length; the walk allowed reaches the sword.
        helper.assertTrue(VisionGeometry.blur(VisionGeometry.BLUR_FROM) == 0 && VisionGeometry.blur(VisionGeometry.BLUR_FROM + 5) == 0,
                "The blur starts ten blocks from Sylar");
        helper.assertTrue(VisionGeometry.blur(1.5) == 1 && VisionGeometry.blur(4) > VisionGeometry.blur(8), "...and thickens the nearer you come");
        double[] box = VisionGeometry.swordBox();
        Vec3 arrive = VisionGeometry.swordArrival(), hand = VisionGeometry.swordHand();
        helper.assertTrue(arrive.x >= box[0] && arrive.x <= box[1] && arrive.z >= box[2] && arrive.z <= box[3], "The first act's arrival is inside its walk");
        Vec3 elbow = new Vec3(Math.clamp(hand.x, box[0], box[1]), CityGrid.STREET_Y + 1.62, Math.clamp(hand.z + 1.2, box[2], box[3]));
        helper.assertTrue(VisionGeometry.reachesSword(elbow), "Someone kept inside the walk can still reach the sword");
        for (double[] spot : VisionGeometry.GRAB_RING) {
            Vec3 eye = VisionGeometry.sylar().add(spot[0], 0, spot[1]).with(net.minecraft.core.Direction.Axis.Y, CityGrid.STREET_Y + 1.62);
            helper.assertTrue(eye.distanceTo(hand) <= VisionGeometry.SWORD_REACH, "Everyone in the grab has a hand on the sword: " + eye);
        }
        // Act two: arriving out of reach of Ted, in the streets allowed, and the reach can be made from inside them.
        Vec3 a2 = TimeIntroService.ARRIVAL;
        helper.assertTrue(a2.x >= VisionGeometry.TED_X0 && a2.x <= VisionGeometry.TED_X1 && a2.z >= VisionGeometry.TED_Z0 && a2.z <= VisionGeometry.TED_Z1,
                "Act two's arrival is inside its streets");
        helper.assertTrue(!VisionGeometry.reachesTed(a2) && IntroBlast.distance(a2.x, a2.z) > 30, "...well up the avenue from Ted");
        helper.assertTrue(VisionGeometry.TED_REACH > VisionGeometry.HEAT + 1, "Ted can be reached for from outside the heat");
        helper.assertTrue(IntroBlast.visionRewind(20 * 60 * 15) <= 220 && IntroBlast.visionRewind(0) >= 100,
                "However long the act ran, it runs back in five to eleven seconds");
        helper.assertTrue(FractureCity.WIDTH == 16 * 16, "City must occupy sixteen chunks across");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "TimeIntroGameTests.cityUpgradesAndMixedNeighbourhoods")
    public static void cityUpgradesAndMixedNeighbourhoods(GameTestHelper helper) {
        ServerLevel city = helper.getLevel().getServer().getLevel(TimeIntroService.DIMENSION);
        // An old building on the viewing avenue must disappear completely when rebuilt.
        city.setBlock(new BlockPos(4, 121, 70), Blocks.BRICKS.defaultBlockState(), 2);
        FractureCity.buildColumn(city, 4, 70);
        helper.assertTrue(city.getBlockState(new BlockPos(4, 121, 70)).isAir(), "Rebuild must remove old roof remnants");
        // The avenue is the way to Bennet's door: nothing stands or is parked on it, end to end.
        FractureCity.rebuild(city, 0, -120, 7, 88);
        for (int x = 0; x <= 7; x++)
            for (int z = -120; z <= 88; z++)
                for (int y = 64; y <= 65; y++)
                    helper.assertTrue(city.getBlockState(new BlockPos(x, y, z)).isAir(), "The avenue must be clear at " + x + ", " + y + ", " + z
                            + ": " + city.getBlockState(new BlockPos(x, y, z)));
        // City hall's colonnade faces the avenue under its name (block 3,5).
        FractureCity.buildColumn(city, -5, 51);
        var sign = city.getBlockEntity(new BlockPos(-5, 74, 51));
        helper.assertTrue(sign instanceof net.minecraft.world.level.block.entity.SignBlockEntity hall
                && hall.getFrontText().getMessage(1, false).getString().equals("CITY OF ODESSA"), "City hall must be labelled");
        // The Commons' mall (block 1,1): rows of shade trees and a fountain where the paths cross.
        FractureCity.buildColumn(city, -80, -82);
        helper.assertTrue(city.getBlockState(new BlockPos(-80, 65, -82)).is(net.minecraft.tags.BlockTags.LOGS), "The mall must have trees");
        FractureCity.buildColumn(city, -76, -76);
        helper.assertTrue(city.getBlockState(new BlockPos(-76, 67, -76)).is(Blocks.WATER_CAULDRON), "The mall's fountain must have a contained upper basin");
        // The Odessa State Building, in the middle of town, carries its mast high over the street.
        FractureCity.buildColumn(city, -12, -12);
        boolean mast = false;
        for (int y = 232; y < 252 && !mast; y++) mast = !city.getBlockState(new BlockPos(-12, y, -12)).isAir();
        helper.assertTrue(mast, "The tallest tower must rise past y 232");
        helper.succeed();
    }
}
