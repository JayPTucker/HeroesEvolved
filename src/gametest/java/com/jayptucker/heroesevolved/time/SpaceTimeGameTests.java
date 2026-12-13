package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpaceTimeGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "time-test")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        h.getLevel().setBlockAndUpdate(p.blockPosition().below(), Blocks.STONE.defaultBlockState());
        return p;
    }
    /**
     * A player who can change worlds: a real {@code ServerPlayer} on a connection that sends nothing, as
     * {@code VibeGameTests} uses (a {@code FakePlayer} has no channel and fails in {@code changeDimension}).
     */
    private static ServerPlayer travellingPlayer(GameTestHelper h) {
        var profile = new GameProfile(UUID.randomUUID(), "time-across");
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, net.minecraft.server.level.ClientInformation.createDefault());
        p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        p.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        h.getLevel().addNewPlayer(p);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        p.setOnGround(true);
        h.getLevel().setBlockAndUpdate(p.blockPosition().below(), Blocks.STONE.defaultBlockState());
        return p;
    }

    private static void clear(ServerPlayer p) { SpaceTimeService.forget(p); TimeStopService.stop(p); TimeSlowService.stop(p); }

    @GameTest(template="rewind_empty", batch="time.redesign.anchor")
    public static void anchorPersistsAndRejectsObstructedArrival(GameTestHelper h) {
        var p = player(h);
        try {
            Vec3 home = p.position();
            h.assertTrue(SpaceTimeService.remember(p), "Safe grounded destination should be remembered");
            var anchor = p.getData(ModDataAttachments.SPACE_TIME_ANCHOR);
            var decoded = SpaceTimeService.Anchors.CODEC.parse(JsonOps.INSTANCE, SpaceTimeService.Anchors.CODEC.encodeStart(JsonOps.INSTANCE, anchor).getOrThrow()).getOrThrow();
            h.assertTrue(anchor.equals(decoded) && SpaceTimeService.anchor(p).set(), "Anchor must survive serialization with dimension and orientation");
            p.setPos(home.add(3, 0, 0));
            h.getLevel().setBlockAndUpdate(BlockPos.containing(home), Blocks.STONE.defaultBlockState());
            h.assertTrue(!SpaceTimeService.recall(p) && p.position().distanceToSqr(home) > 1, "Must not teleport into a block");
            h.getLevel().setBlockAndUpdate(BlockPos.containing(home), Blocks.AIR.defaultBlockState());
            h.assertTrue(SpaceTimeService.recall(p) && p.position().distanceToSqr(home) < .01, "Clear anchor must teleport back");
            h.succeed();
        } finally { clear(p); }
    }
    /**
     * A tester's anchor was "removed when travelling between dimensions" (Discord, December 2026): there was one anchor,
     * so planting one in the Nether replaced the Overworld's. Each world keeps its own now, and a save holding the old
     * single anchor is read as that world's.
     */
    @GameTest(template="rewind_empty", batch="time.redesign.anchorworlds")
    public static void eachWorldKeepsItsOwnAnchor(GameTestHelper h) {
        var p = player(h);
        // Below Level 10, where each world's anchor calls only within it (fromLevelTenTheNewestAnchorCallsYouAcrossWorlds).
        PlayerProgressionService.setPowerLevel(p, 9);
        try {
            Vec3 home = p.position();
            String here = h.getLevel().dimension().location().toString();
            h.assertTrue(SpaceTimeService.remember(p), "An anchor is planted here");
            // Away through a portal, another is planted there.
            SpaceTimeService.keep(p, new SpaceTimeService.Anchor(true, "minecraft:the_nether", 8.5, 70, 8.5, 0, 0));
            var all = p.getData(ModDataAttachments.SPACE_TIME_ANCHOR);
            h.assertTrue(all.in("minecraft:the_nether").set() && all.in(here).set(), "Both worlds keep an anchor: " + all.worlds().keySet());
            h.assertTrue(SpaceTimeService.anchor(p).position().distanceToSqr(home) < .01, "The anchor here is the one planted here");
            p.setPos(home.add(3, 0, 0));
            h.assertTrue(SpaceTimeService.recall(p) && p.position().distanceToSqr(home) < .01, "Back in this world, it still calls you home");
            // Only the other world's: nothing here, and nothing lost there.
            p.setData(ModDataAttachments.SPACE_TIME_ANCHOR, SpaceTimeService.Anchors.empty());
            SpaceTimeService.keep(p, new SpaceTimeService.Anchor(true, "minecraft:the_nether", 8.5, 70, 8.5, 0, 0));
            p.setPos(home.add(3, 0, 0));
            h.assertTrue(!SpaceTimeService.recall(p) && p.position().distanceToSqr(home.add(3, 0, 0)) < .01, "No anchor here: you stay");
            h.assertTrue(p.getData(ModDataAttachments.SPACE_TIME_ANCHOR).in("minecraft:the_nether").set(), "The Nether's anchor is still there");
            // A save from before: one anchor on its own.
            var old = new SpaceTimeService.Anchor(true, here, home.x, home.y, home.z, 90, 0);
            var read = SpaceTimeService.Anchors.CODEC.parse(JsonOps.INSTANCE, SpaceTimeService.Anchor.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow()).getOrThrow();
            h.assertTrue(read.in(here).equals(old) && read.worlds().size() == 1, "An old single anchor is read as its world's: " + read);
            h.succeed();
        } finally { clear(p); }
    }
    /** "Teleporting (fold space) doesn't work underwater. Intentional?" (Discord, December 2026): it wasn't. */
    @GameTest(template="rewind_empty", batch="time.redesign.underwater")
    public static void foldSpaceWorksUnderwater(GameTestHelper h) {
        var p = player(h);
        var level = h.getLevel();
        try {
            // A flooded room with a low ledge ahead: the fold lands on top of it, under the water.
            for (int x = 1; x <= 5; x++) for (int y = 2; y <= 6; y++) for (int z = 1; z <= 8; z++)
                level.setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)), Blocks.WATER.defaultBlockState());
            for (int y = 2; y <= 3; y++) level.setBlockAndUpdate(h.absolutePos(new BlockPos(3, y, 7)), Blocks.STONE.defaultBlockState());
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
            p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
            Vec3 ledge = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 4, 7)));
            h.assertTrue(SpaceTimeService.safe(p, ledge), "Water is somewhere a traveller can arrive");
            var fold = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
            var result = fold.activate(new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 1, false));
            h.assertTrue(result == AbilityActivationResult.SUCCESS && p.position().distanceToSqr(ledge) < .01,
                    "Fold Space works under the water: " + result + " at " + p.position() + ", wanted " + ledge);
            // Lava is still refused.
            BlockPos hot = h.absolutePos(new BlockPos(1, 4, 1));
            level.setBlockAndUpdate(hot, Blocks.LAVA.defaultBlockState());
            h.assertTrue(!SpaceTimeService.safe(p, Vec3.atBottomCenterOf(hot)), "Lava is never somewhere to arrive");
            h.succeed();
        } finally {
            clear(p);
            for (int x = 1; x <= 5; x++) for (int y = 2; y <= 6; y++) for (int z = 1; z <= 8; z++)
                level.setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
        }
    }
    /** A tester's anchor 512 blocks off only worked when its chunk happened to be loaded (December 2026). */
    @GameTest(template="rewind_empty", batch="time.redesign.anchorfar", timeoutTicks = 220)
    public static void aFarAnchorWorksWhenItsChunkIsNotLoaded(GameTestHelper h) {
        var p = player(h);
        try {
            var level = h.getLevel();
            // 480 blocks off (within the anchor's 512), in open air above the ground: nobody keeps that chunk loaded.
            Vec3 far = new Vec3(p.getX() + 480.5, p.getY() + 20, p.getZ() + 0.5);
            var chunk = new net.minecraft.world.level.ChunkPos(BlockPos.containing(far));
            // The anchor's ground was stood on once, so its chunk exists on disk: make it, then let it unload.
            level.getChunk(chunk.x, chunk.z);
            SpaceTimeService.keep(p, new SpaceTimeService.Anchor(true,
                    level.dimension().location().toString(), far.x, far.y, far.z, 0, 0));
            int[] waited = {0};
            h.succeedWhen(() -> {
                // Wait for it to unload (as long as the chunk round a far anchor usually is), then go.
                if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null && waited[0]++ < 150)
                    throw new GameTestAssertException("Waiting for the anchor's chunk to unload");
                boolean loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
                h.assertTrue(SpaceTimeService.recall(p) && p.position().distanceToSqr(far) < .01,
                        "The anchor takes you home though its chunk was not loaded (loaded anyway: " + loaded + ")");
                clear(p);
            });
        } catch (RuntimeException e) { clear(p); throw e; }
    }
    /** Spatial Anchor reaches further as the Power Level grows: 512 blocks to start, 2,048 at Level 20 (December 2026). */
    @GameTest(template="rewind_empty", batch="time.redesign.anchorrange")
    public static void anAnchorReachesFurtherAtHigherLevels(GameTestHelper h) {
        h.assertTrue(TimeGeometry.anchorRange(1) == 512 && TimeGeometry.anchorRange(5) == 512 && TimeGeometry.anchorRange(6) == 768
                && TimeGeometry.anchorRange(10) == 1024 && TimeGeometry.anchorRange(15) == 1536 && TimeGeometry.anchorRange(20) == 2048,
                "512, then 768 from 6, 1,024 from 10, 1,536 from 15, 2,048 at 20");
        var p = player(h);
        try {
            var level = h.getLevel();
            Vec3 far = new Vec3(p.getX() + 900.5, p.getY() + 20, p.getZ() + 0.5);
            level.getChunk(BlockPos.containing(far).getX() >> 4, BlockPos.containing(far).getZ() >> 4);
            SpaceTimeService.keep(p, new SpaceTimeService.Anchor(true, level.dimension().location().toString(), far.x, far.y, far.z, 0, 0));
            com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, 1);
            h.assertTrue(!SpaceTimeService.recall(p), "At Level 1 an anchor 900 blocks off is out of reach");
            com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, 10);
            h.assertTrue(SpaceTimeService.recall(p) && p.position().distanceToSqr(far) < .01, "At Level 10 it takes you home");
            h.succeed();
        } finally { clear(p); }
    }
    /**
     * From Level 10 the anchor crosses worlds (December 2026, the user: "Nether to End", "nether to overworld"): the
     * recall goes to the newest anchor, wherever it is, and a pet beside you comes along. Below 10 it stays in its world.
     */
    @GameTest(template="rewind_empty", batch="time.redesign.anchoracross", timeoutTicks = 60)
    public static void fromLevelTenTheNewestAnchorCallsYouAcrossWorlds(GameTestHelper h) {
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "Test requires a Nether");
        BlockPos spot = new BlockPos(8, 128, 8);
        var chunk = new net.minecraft.world.level.ChunkPos(spot);
        boolean wasForced = nether.getForcedChunks().contains(chunk.toLong());
        nether.setChunkForced(chunk.x, chunk.z, true);
        // Full chunks round it, or a creature arriving there is kept hidden until they load (as the Vibe test does).
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) nether.getChunk(chunk.x + x, chunk.z + z);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                nether.setBlockAndUpdate(spot.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 3; y++) nether.setBlockAndUpdate(spot.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        var p = travellingPlayer(h);
        var wolf = EntityType.WOLF.create(h.getLevel());
        UUID wolfId = wolf.getUUID();
        try {
            Vec3 home = p.position();
            Vec3 there = Vec3.atBottomCenterOf(spot);
            h.assertTrue(SpaceTimeService.remember(p), "An anchor is planted here");
            SpaceTimeService.keep(p, new SpaceTimeService.Anchor(true, "minecraft:the_nether", there.x, there.y, there.z, 0, 0));
            var all = p.getData(ModDataAttachments.SPACE_TIME_ANCHOR);
            h.assertTrue("minecraft:the_nether".equals(all.newest()), "The Nether's is the newest: " + all.newest());
            var read = SpaceTimeService.Anchors.CODEC.parse(JsonOps.INSTANCE, SpaceTimeService.Anchors.CODEC.encodeStart(JsonOps.INSTANCE, all).getOrThrow()).getOrThrow();
            h.assertTrue(read.equals(all), "Which is newest is saved: " + read);
            // Below Level 10: this world's anchor, as before.
            PlayerProgressionService.setPowerLevel(p, 9);
            p.setPos(home.add(3, 0, 0));
            h.assertTrue(SpaceTimeService.recall(p) && p.level() == h.getLevel() && p.position().distanceToSqr(home) < .01,
                    "At Level 9 the recall stays in this world");
            // Level 10: the newest, in the Nether, with the pet beside you.
            PlayerProgressionService.setPowerLevel(p, 10);
            p.setPos(home.add(3, 0, 0));
            wolf.moveTo(home.add(4, 0, 0));
            wolf.tame(p);
            h.getLevel().addFreshEntity(wolf);
            h.assertTrue(SpaceTimeService.company(p).contains(wolf), "The pet beside you is company");
            h.assertTrue(SpaceTimeService.recall(p), "At Level 10 the recall goes");
            h.assertTrue(p.level() == nether && p.position().distanceToSqr(there) < .01, "into the Nether, to the newest anchor: " + p.level().dimension().location() + " " + p.position());
            Runnable cleanup = () -> {
                clear(p);
                for (var w : nether.getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(8))) w.discard();
                if (h.getLevel().getEntity(wolfId) != null) h.getLevel().getEntity(wolfId).discard();
                ((net.minecraft.server.level.ServerLevel) p.level()).removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                if (!wasForced) nether.setChunkForced(chunk.x, chunk.z, false);
            };
            h.runAfterDelay(5, () -> {
                try {
                    var came = nether.getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(6));
                    h.assertTrue(came.size() == 1 && came.getFirst().isOwnedBy(p), "and the pet beside you came too: " + came);
                    h.succeed();
                } finally { cleanup.run(); }
            });
        } catch (RuntimeException e) {
            clear(p);
            if (h.getLevel().getEntity(wolfId) != null) h.getLevel().getEntity(wolfId).discard();
            ((net.minecraft.server.level.ServerLevel) p.level()).removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            if (!wasForced) nether.setChunkForced(chunk.x, chunk.z, false);
            throw e;
        }
    }
    @GameTest(template="rewind_empty", batch="time.redesign.history")
    public static void secondChanceRestoresOnlyPersonalStateAndConsumesHistory(GameTestHelper h) {
        var p = player(h);
        try {
            long now = h.getLevel().getServer().overworld().getGameTime(); Vec3 before = p.position();
            p.setHealth(18); SpaceTimeService.record(p, now - 100);
            p.setPos(before.add(3, 0, 0)); p.setHealth(5); p.setRemainingFireTicks(120); SpaceTimeService.record(p, now);
            var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3); p.getInventory().setItem(0, item);
            h.assertTrue(SpaceTimeService.secondChance(p), "Complete five second history should rewind");
            h.assertTrue(p.position().distanceToSqr(before) < .01 && p.getHealth() == 18 && !p.isOnFire(), "Position, health and fire must rewind");
            h.assertTrue(p.getInventory().getItem(0).getCount() == 3, "Personal rewind must not duplicate inventory");
            h.assertTrue(!SpaceTimeService.secondChance(p), "Cannot reuse consumed history"); h.succeed();
        } finally { clear(p); }
    }
    @GameTest(template="rewind_empty", batch="time.redesign.stasis")
    public static void selectiveStasisActuallyPausesTicksAndReleasesPreviousTarget(GameTestHelper h) {
        var p = player(h); var first = EntityType.PILLAGER.create(h.getLevel()); var second = EntityType.PILLAGER.create(h.getLevel());
        first.setPos(p.position().add(0, 0, 3)); second.setPos(p.position().add(0, 0, 5));
        h.getLevel().addFreshEntity(first); h.getLevel().addFreshEntity(second);
        try {
            SpaceTimeService.suspend(p, first, 100);
            h.assertTrue(TimeStopService.shouldStopEntityTick(first) && !TimeStopService.shouldStopEntityTick(second), "Stasis must pause the actual entity only");
            SpaceTimeService.suspend(p, second, 100);
            h.assertTrue(!TimeStopService.isStopped(first) && TimeStopService.isStopped(second), "One target per traveller");
            SpaceTimeService.forget(p); h.assertTrue(!TimeStopService.isStopped(second), "Logout/revocation must release stasis"); h.succeed();
        } finally { first.discard(); second.discard(); clear(p); }
    }
    @GameTest(template="rewind_empty", batch="time.redesign.companion")
    public static void contactCompanionCanMoveInStoppedTimeAndProjectilesRecover(GameTestHelper h) {
        var p = player(h); var companion = EntityType.VILLAGER.create(h.getLevel()); var enemy = EntityType.PILLAGER.create(h.getLevel());
        companion.setPos(p.position().add(.7, 0, 0)); enemy.setPos(p.position().add(0, 0, 4));
        h.getLevel().addFreshEntity(companion); h.getLevel().addFreshEntity(enemy);
        var shot = new Arrow(EntityType.ARROW, h.getLevel()); shot.setPos(p.position().add(0, 1, 3)); shot.setDeltaMovement(0, 0, -1);
        h.getLevel().addFreshEntity(shot);
        try {
            TimeStopService.start(p, 5, true);
            h.assertTrue(!TimeStopService.isStopped(p) && !TimeStopService.isStopped(companion) && TimeStopService.isStopped(enemy), "Owner and contact companion must move outside stopped time");
            h.assertTrue(TimeStopService.shouldStopEntityTick(shot) && shot.getDeltaMovement().lengthSqr() == 0, "Arrow must hang in place");
            TimeStopService.stop(p);
            h.assertTrue(shot.getDeltaMovement().z == -1 && !shot.isNoGravity(), "Release must restore original velocity and gravity"); h.succeed();
        } finally { companion.discard(); enemy.discard(); shot.discard(); clear(p); }
    }

    @GameTest(template="rewind_empty", batch="time.projectile_catch")
    public static void aTravellerCanCatchOnlyAVisibleShotWhileControllingTime(GameTestHelper h) {
        var p = player(h);
        p.setYRot(0);
        p.setXRot(0);
        PlayerEnergyService.restore(p, 999);
        var arrow = new Arrow(EntityType.ARROW, h.getLevel());
        arrow.setPos(p.getEyePosition().add(0, 0, 4));
        arrow.setDeltaMovement(0, 0, -.1);
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED;
        BlockPos cover = BlockPos.containing(p.getEyePosition().add(0, 0, 2));
        try {
            h.assertTrue(!SpeedService.catchShot(p, arrow), "Ordinary time does not grant a catch");
            TimeSlowService.start(p, 5);
            h.assertTrue(!TimeStopService.shouldStopEntityTick(arrow) && arrow.getDeltaMovement().length() < .05,
                    "Slow arrows remain catchable even below the normal speed threshold");
            h.getLevel().setBlockAndUpdate(cover, Blocks.STONE.defaultBlockState());
            h.assertTrue(!SpeedService.catchShot(p, arrow), "Solid cover blocks the catch");
            h.getLevel().removeBlock(cover, false);
            h.assertTrue(SpeedService.catchShot(p, arrow) && arrow.isRemoved(), "A visible slowed arrow can be caught");
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.ARROW) == 1, "Pickupable arrows are recovered once");
            h.succeed();
        } finally { arrow.discard(); clear(p); }
    }

    @GameTest(template="rewind_empty", batch="time.player_slow")
    public static void slowTimeReachesOtherPlayersAndRestoresTheirSpeed(GameTestHelper h) {
        var traveler = player(h);
        var runner = player(h);
        runner.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        var target = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "slow-target"));
        var remote = new FakePlayer(h.getLevel().getServer().getLevel(Level.NETHER), new GameProfile(UUID.randomUUID(), "slow-remote"));
        target.setPos(traveler.position().add(0, 2, 200));
        var scoreboard = h.getLevel().getScoreboard();
        var team = scoreboard.addPlayerTeam("slow-time-test");
        scoreboard.addPlayerToTeam(traveler.getScoreboardName(), team);
        scoreboard.addPlayerToTeam(target.getScoreboardName(), team);
        double walk = target.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double attack = target.getAttributeValue(Attributes.ATTACK_SPEED);
        try {
            // This batch specifically checks server-wide player slowing; the suite defaults fields to local arenas.
            TimeFieldTestSupport.serverWide(true);
            TimeSlowService.start(traveler, 5);
            AdvancedTechniques.startPerception(runner);
            PlayerTimeSlow.update(traveler);
            PlayerTimeSlow.update(target);
            PlayerTimeSlow.update(remote);
            double slowest = PlayerTimeSlow.rate(target);
            h.assertTrue(Math.abs(PlayerTimeSlow.rate(traveler) - 1D / 3) < 1e-6,
                    "The traveler ignores their own field and still feels the speedster's field");
            h.assertTrue(slowest > 0 && slowest < 1D / 3 && !TimeSlowService.shouldSkipEntityTick(target),
                    "Distant teammates are slowed without skipping their input ticks");
            h.assertTrue(PlayerTimeSlow.rate(remote) == slowest, "Players in another dimension are slowed too");
            h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED) == walk
                    && Math.abs(target.getAttributeValue(Attributes.ATTACK_SPEED) - attack * slowest) < 1e-6,
                    "The stronger field slows their whole time and their hands without stacking; the stride isn't cut twice");
            target.getAbilities().flying = true;
            target.noPhysics = true;
            double altitude = target.getY();
            PlayerTimeSlow.travel(target, () -> target.move(MoverType.SELF, new Vec3(0, 1, 0)));
            h.assertTrue(Math.abs(target.getY() - altitude - slowest) < 1e-6, "Flight is slowed as well");
            TimeSlowService.stop(traveler);
            PlayerTimeSlow.update(target);
            h.assertTrue(Math.abs(PlayerTimeSlow.rate(target) - 1D / 3) < 1e-6,
                    "Perception remains active after Between Seconds ends");
            AdvancedTechniques.endPerception(runner);
            PlayerTimeSlow.update(target);
            h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED) == walk
                    && target.getAttributeValue(Attributes.ATTACK_SPEED) == attack, "Ending both fields restores normal attributes");
            h.succeed();
        } finally {
            AdvancedTechniques.endPerception(runner);
            scoreboard.removePlayerTeam(team);
            clear(traveler);
            TimeFieldTestSupport.serverWide(false);
        }
    }

    @GameTest(template="rewind_empty", batch="time.tacz_compat")
    public static void aTaczRoundSlowsBeforeItsCollisionTraceAndResumesAtFullSpeed(GameTestHelper h) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("tacz", "bullet"));
        if (type.isEmpty()) { h.succeed(); return; }
        var p = player(h);
        p.setYRot(0);
        p.setXRot(0);
        PlayerEnergyService.restore(p, 999);
        var bullet = (Projectile) type.get().create(h.getLevel());
        Vec3 fullSpeed = new Vec3(0, 0, -60);
        Vec3 near = p.getEyePosition().add(0, 0, 5);
        double radius = TimeFlow.radius();
        bullet.setPos(p.getEyePosition().add(0, 0, radius + 4));
        bullet.setDeltaMovement(fullSpeed);
        try {
            TimeSlowService.start(p, 1);
            h.assertTrue(!TimeStopService.shouldStopEntityTick(bullet) && bullet.getDeltaMovement().length() <= .401,
                    "A round that could cross the field in one tick is slowed before its trace");
            bullet.setPos(near);
            h.getLevel().addFreshEntity(bullet);
            TimeStopService.shouldStopEntityTick(bullet);
            bullet.tick();
            ProjectileTimeService.afterTick(bullet);
            int rate = TimeGeometry.interval(0);
            h.assertTrue(!bullet.isRemoved() && Math.abs(bullet.position().distanceTo(near) - ProjectileTimeService.slowedSpeed(60, rate)) < .01,
                    "The TACZ projectile itself travels its ceiling over the field's rate (Level 1: one tick in " + rate + ")");
            TimeStopService.start(p, 5);
            h.assertTrue(TimeStopService.shouldStopEntityTick(bullet) && bullet.getDeltaMovement().equals(Vec3.ZERO),
                    "Still World suspends an already slowed bullet");
            TimeStopService.stop(p);
            h.assertTrue(!TimeStopService.shouldStopEntityTick(bullet) && bullet.getDeltaMovement().length() <= .401,
                    "Releasing Still World must preserve the overlapping slow field");
            TimeSlowService.stop(p);
            h.assertTrue(bullet.getDeltaMovement().equals(fullSpeed) && !bullet.isNoGravity(),
                    "Leaving all fields restores full precision speed and original gravity");
            TimeSlowService.start(p, 1);
            TimeStopService.shouldStopEntityTick(bullet);
            h.assertTrue(SpeedService.catchShot(p, bullet) && bullet.isRemoved(), "The shared catch takes the TACZ round out of flight");
            h.succeed();
        } finally { bullet.discard(); clear(p); }
    }
    @GameTest(template="rewind_empty", batch="time.redesign.blink")
    public static void blinkWorksInOpenAirAndResetsFallMomentum(GameTestHelper h) {
        var p = player(h);
        try {
            p.setXRot(-70); p.setYRot(0); p.fallDistance = 30; p.setDeltaMovement(0, -2, 0); Vec3 from = p.position();
            var action = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
            h.assertTrue(action.activate(new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 5, false)) == AbilityActivationResult.SUCCESS, "Open-air Blink should succeed");
            h.assertTrue(p.position().distanceToSqr(from) > 4 && p.fallDistance == 0 && p.getDeltaMovement().lengthSqr() == 0, "Blink must move and safely cancel falling momentum"); h.succeed();
        } finally { clear(p); }
    }
    @GameTest(template="rewind_empty", batch="time.redesign.story")
    public static void storyFlagsAreIdempotentAndAvailableToFutureMissions(GameTestHelper h) {
        var p = player(h);
        TemporalStoryService.reach(p, TemporalStoryService.VISION); TemporalStoryService.reach(p, TemporalStoryService.VISION);
        TemporalStoryService.reach(p, TemporalStoryService.RESCUE);
        h.assertTrue(p.getData(ModDataAttachments.TEMPORAL_STORY) == 3, "Repeated triggers must not duplicate progress");
        h.assertTrue(TemporalStoryService.has(p, TemporalStoryService.RESCUE) && !TemporalStoryService.has(p, TemporalStoryService.TRAVEL), "Missions must query actual milestones");
        h.succeed(); clear(p);
    }
}
