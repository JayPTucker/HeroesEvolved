package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Wall running (speed/WallRun): a speedster who hits a wall at 25 blocks a second or more runs up it, as high as the
 * pace carries them, vaults over the top or kicks off in a backflip; the server counts the climb as running. The
 * runner's client steers the climb with {@link WallRun#steer} after every move; these tests do the same, moving the
 * body as the client would.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WallRunGameTests {
    private static final Vec3 EAST = new Vec3(1, 0, 0);

    private static ServerPlayer runner(GameTestHelper h, int tier) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "wallrun-test")) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        // Facing the wall, which always stands to the east.
        p.setYRot(-90); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, tier);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    /** Every block a test set, put back to air when it ends (the walls reach above the template). */
    private static final class Site {
        final ServerLevel level;
        final List<BlockPos> set = new ArrayList<>();
        Site(ServerLevel level) { this.level = level; }
        void put(BlockPos pos, BlockState state) { level.setBlockAndUpdate(pos, state); set.add(pos.immutable()); }
        void clear() { for (BlockPos pos : set) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); }
    }

    /** A clear lane east of the runner with a stone floor, and a wall {@code height} high and four thick {@code ahead}
     *  blocks on. Returns the wall's foot on the runner's line. */
    private static BlockPos wall(Site site, ServerPlayer p, int ahead, int height, int thick) {
        BlockPos foot = p.blockPosition();
        for (int x = -2; x <= ahead + thick + 2; x++)
            for (int z = -2; z <= 2; z++) {
                site.put(foot.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < height + 4; y++) site.put(foot.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        for (int x = ahead; x < ahead + thick; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = 0; y < height; y++) site.put(foot.offset(x, y, z), Blocks.STONE.defaultBlockState());
        return foot.offset(ahead, 0, 0);
    }

    /** Stands the runner with their face to the wall at {@code wall} (the box just touching it). */
    private static void against(ServerPlayer p, BlockPos wall) {
        // In doubles: the test world lies over a million blocks out, where a float is only good to an eighth of a block.
        p.setPos(wall.getX() - p.getBbWidth() / 2.0, wall.getY(), p.getZ());
        p.setDeltaMovement(Vec3.ZERO);
        p.setOnGround(true);
    }

    /** Climbs as the runner's client does (steer, then the move it set) until the climb ends or {@code limit} ticks. */
    private static WallRun.End climb(ServerPlayer p, WallRun.Climb c, int limit) {
        for (int i = 0; i < limit; i++) {
            WallRun.End end = WallRun.steer(p, c, true, true, false, false);
            if (end != WallRun.End.NONE) return end;
            p.move(MoverType.SELF, p.getDeltaMovement());
        }
        return WallRun.End.NONE;
    }

    /** Falls as any body does (the move, then gravity and drag) until it lands or {@code limit} ticks. */
    private static void fall(ServerPlayer p, int limit) {
        for (int i = 0; i < limit && !p.onGround(); i++) {
            p.move(MoverType.SELF, p.getDeltaMovement());
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * .91, (v.y - .08) * .98, v.z * .91);
        }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.climb")
    public static void aFastRunnerRunsUpAWallAndVaultsOntoIt(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        try {
            BlockPos wall = wall(site, p, 3, 6, 4);
            against(p, wall);
            Direction face = WallRun.wall(h.getLevel(), p, EAST);
            h.assertTrue(face == Direction.EAST, "A wall six blocks high straight ahead is one to run up (" + face + ")");
            double start = p.getY();
            WallRun.End end = climb(p, new WallRun.Climb(face, 1.6, start), 40);
            h.assertTrue(end == WallRun.End.VAULT, "Run at 32 blocks a second, the climb goes over the top: " + end + ", "
                    + (p.getY() - start) + " blocks up");
            h.assertTrue(p.getDeltaMovement().x > .3 && p.getDeltaMovement().y > 0, "and vaults on over the lip: " + p.getDeltaMovement());
            fall(p, 30);
            h.assertTrue(p.onGround() && Math.abs(p.getY() - (wall.getY() + 6)) < 1.0E-3,
                    "landing on top of the wall (" + (p.getY() - wall.getY()) + ")");
            h.assertTrue(p.getX() > wall.getX() && h.getLevel().noCollision(p, p.getBoundingBox().deflate(.01)),
                    "on it, never inside it (" + (p.getX() - wall.getX()) + ")");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.climb")
    public static void theFasterTheRunTheHigherItClimbs(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        try {
            h.assertTrue(WallRun.reach(WallRun.MIN_PACE - .01) == 0, "Slower than 25 blocks a second climbs nothing");
            h.assertTrue(Math.abs(WallRun.reach(WallRun.MIN_PACE) - WallRun.LOW_REACH) < 1.0E-6, "25 a second climbs 8 blocks");
            h.assertTrue(WallRun.reach(2) > 19 && WallRun.reach(2) < 20, "40 a second climbs about 19 (" + WallRun.reach(2) + ")");
            h.assertTrue(WallRun.reach(5) == WallRun.MAX_REACH, "and nothing climbs more than 32");
            BlockPos wall = wall(site, p, 3, 14, 2);
            against(p, wall);
            double start = p.getY();
            WallRun.End end = climb(p, new WallRun.Climb(Direction.EAST, WallRun.MIN_PACE, start), 60);
            double up = p.getY() - start;
            h.assertTrue(end == WallRun.End.KICK, "At 25 a second a fourteen-block wall is too tall: the run gives out (" + end + ")");
            h.assertTrue(up > WallRun.LOW_REACH - .1 && up < WallRun.LOW_REACH + .1, "eight blocks up (" + up + ")");
            Vec3 kick = p.getDeltaMovement();
            h.assertTrue(kick.x < -.3 && kick.y > .2, "and kicks off it, away and up: " + kick);
            h.assertTrue(WallRun.longest(WallRun.MIN_PACE) >= 12, "The server waits long enough for the slowest climb ("
                    + WallRun.longest(WallRun.MIN_PACE) + " ticks)");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.climb")
    public static void aJumpKicksOffAndLettingGoDrops(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        try {
            BlockPos wall = wall(site, p, 3, 12, 2);
            against(p, wall);
            var c = new WallRun.Climb(Direction.EAST, 2, p.getY());
            for (int i = 0; i < 3; i++) { WallRun.steer(p, c, true, true, false, false); p.move(MoverType.SELF, p.getDeltaMovement()); }
            WallRun.End end = WallRun.steer(p, c, true, true, true, false);
            h.assertTrue(end == WallRun.End.JUMP && p.getDeltaMovement().x < -.5 && p.getDeltaMovement().y > .4,
                    "A jump on the wall kicks off it, away and up: " + end + " " + p.getDeltaMovement());
            against(p, wall);
            c = new WallRun.Climb(Direction.EAST, 2, p.getY());
            for (int i = 0; i < 3; i++) { WallRun.steer(p, c, true, true, false, false); p.move(MoverType.SELF, p.getDeltaMovement()); }
            h.assertTrue(WallRun.steer(p, c, true, false, false, false) == WallRun.End.DROP, "Letting go of Forward drops off the wall");
            h.assertTrue(p.getDeltaMovement().y <= 0, "and climbs no further: " + p.getDeltaMovement());
            c = new WallRun.Climb(Direction.EAST, 2, p.getY());
            h.assertTrue(WallRun.steer(p, c, true, true, false, true) == WallRun.End.DROP, "So does crouching");
            h.assertTrue(WallRun.steer(p, c, false, true, false, false) == WallRun.End.DROP, "and losing Accelerate");
            p.setYRot(90);
            h.assertTrue(WallRun.steer(p, c, true, true, false, false) == WallRun.End.DROP, "and turning to look away from the wall");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.climb")
    public static void onlyAWallTallerThanAStepWithRoomOverheadIsRunUp(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        var level = h.getLevel();
        try {
            BlockPos wall = wall(site, p, 3, 1, 1);
            site.put(wall.above(), Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
            against(p, wall);
            h.assertTrue(WallRun.wall(level, p, EAST) == null, "A block and a slab is stepped onto, not run up");
            site.put(wall.above(), Blocks.STONE.defaultBlockState());
            h.assertTrue(WallRun.wall(level, p, EAST) == Direction.EAST, "Two blocks is a wall");
            h.assertTrue(WallRun.wall(level, p, new Vec3(0, 0, 1)) == null, "but not one beside the run");
            h.assertTrue(WallRun.wall(level, p, new Vec3(1, 0, 1.6)) == null, "nor one met at a glance (58 degrees off)");
            site.put(p.blockPosition().above(2), Blocks.STONE.defaultBlockState());
            h.assertTrue(WallRun.wall(level, p, EAST) == null, "nor one in a tunnel with no room overhead to climb");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.server")
    public static void aWallRunIsStillARun(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        try {
            BlockPos wall = wall(site, p, 3, 14, 2);
            against(p, wall);
            SpeedService.toggle(p); p.setSprinting(true);
            SpeedService.wallRun(p, WallRun.End.NONE, 1.6, Direction.EAST);
            h.assertFalse(SpeedService.onWall(p), "The server has seen no run, so it doesn't believe the climb");
            SpeedService.paceForTest(p, 1.6);
            SpeedService.wallRun(p, WallRun.End.NONE, 1.1, Direction.EAST);
            h.assertFalse(SpeedService.onWall(p), "A run slower than 25 blocks a second doesn't climb");
            SpeedService.wallRun(p, WallRun.End.NONE, 1.6, Direction.EAST);
            h.assertTrue(SpeedService.onWall(p), "A run fast enough does");
            ArmPosePayload.Playing shown = ArmPosePayload.gesture(p);
            h.assertTrue(shown != null && shown.pose() == ArmPose.SPEED_WALL_RUN, "and everyone sees the body on the wall");
            // Against the wall the client drops the sprint; the climb is still the run.
            p.setSprinting(false);
            SpeedService.atLeastMomentum(p, 60);
            double stamina = PlayerEnergyService.getStamina(p);
            for (int i = 0; i < 21; i++) { p.setPos(p.position().add(0, .8, 0)); SpeedService.tickRunner(p); }
            h.assertTrue(SpeedService.active(p) && SpeedService.onWall(p), "Still running, still on the wall");
            h.assertTrue(SpeedService.momentum(p) >= 60, "Momentum held all the way up (" + SpeedService.momentum(p) + ")");
            h.assertTrue(PlayerEnergyService.getStamina(p) < stamina, "and the run's stamina still paid ("
                    + stamina + " -> " + PlayerEnergyService.getStamina(p) + ")");
            SpeedService.wallRun(p, WallRun.End.VAULT, 0, Direction.EAST);
            h.assertFalse(SpeedService.onWall(p), "Over the top it's a run on the ground again");
            shown = ArmPosePayload.gesture(p);
            h.assertTrue(shown != null && shown.pose() == ArmPose.SPEED_WALL_VAULT, "vaulting over the lip");
            // Straight after a vault, the same climb carries on up a face the cliff steps back to, without a new run-up
            // (here the same face, the runner put back against it), but never up a face that isn't there.
            SpeedService.wallRun(p, WallRun.End.NONE, 1.6, Direction.WEST);
            h.assertFalse(SpeedService.onWall(p), "A climb claimed up a wall that isn't beside the runner is refused");
            against(p, wall);
            SpeedService.wallRun(p, WallRun.End.NONE, 1.6, Direction.EAST);
            h.assertTrue(SpeedService.onWall(p), "A vault onto a ledge carries on up the next face");
            SpeedService.wallRun(p, WallRun.End.KICK, 0, Direction.EAST);
            shown = ArmPosePayload.gesture(p);
            h.assertTrue(!SpeedService.onWall(p) && shown != null && shown.pose() == ArmPose.SPEED_WALL_FLIP, "Out of height: the backflip off");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }

    /** A climb the server hears no end of (a lost packet, a client that crashed) is forgotten once it would have to be over. */
    @GameTest(template = "cryo_rework_arena", batch = "wallrun.server", timeoutTicks = 200)
    public static void aClimbNeverEndedIsForgotten(GameTestHelper h) {
        var p = runner(h, 5);
        Site site = new Site(h.getLevel());
        against(p, wall(site, p, 3, 14, 2));
        SpeedService.toggle(p); p.setSprinting(true);
        SpeedService.paceForTest(p, 1.6);
        SpeedService.wallRun(p, WallRun.End.NONE, 1.6, Direction.EAST);
        h.assertTrue(SpeedService.onWall(p), "The climb starts");
        h.runAfterDelay(WallRun.longest(1.6) + 12, () -> {
            SpeedService.tickRunner(p);
            boolean still = SpeedService.onWall(p);
            ArmPosePayload.Playing shown = ArmPosePayload.gesture(p);
            SpeedService.forget(p);
            site.clear();
            h.assertFalse(still, "and is forgotten once it would have to be over");
            h.assertTrue(shown == null || shown.pose() != ArmPose.SPEED_WALL_RUN, "with the body off the wall");
            h.succeed();
        });
    }

    /** Single-player never encodes a packet, so the wall run's start and every end are put through the codec here. */
    @GameTest(template = "rewind_empty", batch = "wallrun.codec")
    public static void theWallRunPayloadSurvivesTheWire(GameTestHelper h) {
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            var sent = new java.util.ArrayList<com.jayptucker.heroesevolved.network.SpeedWallRunPayload>();
            sent.add(com.jayptucker.heroesevolved.network.SpeedWallRunPayload.start(1.37, Direction.SOUTH));
            for (WallRun.End end : WallRun.End.values())
                if (end != WallRun.End.NONE) sent.add(com.jayptucker.heroesevolved.network.SpeedWallRunPayload.end(end, Direction.WEST));
            for (var payload : sent) com.jayptucker.heroesevolved.network.SpeedWallRunPayload.STREAM_CODEC.encode(buffer, payload);
            for (var payload : sent) {
                var back = com.jayptucker.heroesevolved.network.SpeedWallRunPayload.STREAM_CODEC.decode(buffer);
                h.assertTrue(payload.equals(back), "The payload comes back as sent: " + payload + " -> " + back);
            }
            h.assertTrue(WallRun.End.of(sent.getFirst().end()) == WallRun.End.NONE
                    && Direction.from2DDataValue(sent.getFirst().face()) == Direction.SOUTH, "A start says which wall");
            h.assertTrue(buffer.readableBytes() == 0, "and nothing is left over");
            h.succeed();
        } finally { buffer.release(); }
    }

    @GameTest(template = "cryo_rework_arena", batch = "wallrun.server")
    public static void lookingUpRunsUpAThinWallInsteadOfVibratingThroughIt(GameTestHelper h) {
        var p = runner(h, 4);
        Site site = new Site(h.getLevel());
        try {
            BlockPos wall = wall(site, p, 2, 3, 2);
            h.assertTrue(WallRun.thin(h.getLevel(), p, EAST), "Two blocks of stone is thin enough to vibrate through");
            SpeedService.redline(p); p.setSprinting(true);
            p.setXRot(-30);
            // One stride (from where Redline found the runner) into the wall at full Momentum, looking up at it.
            against(p, wall);
            SpeedService.tickRunner(p);
            double before = p.getX();
            SpeedService.tickRunner(p);
            h.assertTrue(p.getX() == before, "Looking up at it at full Momentum, the runner stays on this side to run up it ("
                    + before + " -> " + p.getX() + ")");
            p.setXRot(0);
            SpeedService.tickRunner(p);
            h.assertTrue(p.getX() > wall.getX() + 2, "Looking level, Vibrate still shakes through it (" + (p.getX() - wall.getX()) + ")");
            site.clear();
            site.set.clear();
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
            BlockPos thick = wall(site, p, 2, 3, 6);
            against(p, thick);
            h.assertFalse(WallRun.thin(h.getLevel(), p, EAST), "Six blocks is too thick to vibrate through: it's run up whichever way you look");
            h.succeed();
        } finally { site.clear(); SpeedService.forget(p); }
    }
}
