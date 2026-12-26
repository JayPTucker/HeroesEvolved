package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterTestSupport;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.jayptucker.heroesevolved.reborn.GirdersGeometry.*;

/** "NO!" and the run out of town: what falls misses everyone it should, the drawing and the numbers agree, and the whole of it, played. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GirdersGameTests {
    private static final String STANDING = "town/outside/picture_house", FALLEN = "town/outside/picture_house_fallen";

    @GameTest(template = "rewind_empty", batch = "reborn.girders.geometry", timeoutTicks = 40)
    public static void whatFallsMissesEveryoneItShould(GameTestHelper h) {
        // Under it from its ends in: a head is 1.8 up, and hers is lower.
        double near = LOAD.x - LONG / 2.0, far = LOAD.x + LONG / 2.0;
        for (int i = 0; i < 9; i++) h.assertTrue(mark(i).x < near - .6 && mark(i).x > .3, "Nobody waits under it: " + i + " at " + mark(i));
        h.assertTrue(STARTS.x < near + .1 && UNDER.x > near + 1 && SAFE.x > far + 1.5, "She walks in under it and is set down clear of it");
        Vec3 from = mark(0), was = runner(RUN, from), her = lily(0);
        for (int t = 0; t <= END; t++) {
            float under = (float) (LOAD.y - HIGH / 2.0 - drop(t) - 1), low = under - LONG / 2F * (float) Math.sin(Math.toRadians(Math.abs(tilt(t))));
            Vec3 at = t < grab(from) ? lily(t) : carried(t, from), run = runner(t, from);
            if (at.x > near - .5 && at.x < far + .5) h.assertTrue(low > 2.05, "It never touches her: " + low + " over the ground at " + t);
            if (run.x > near - .5 && run.x < far + .5) h.assertTrue(low > 2.05, "nor them: " + low + " at " + t);
            h.assertTrue(run.distanceTo(was) < .35, "They run, they don't jump: " + run.distanceTo(was) + " at " + t);
            h.assertTrue(at.distanceTo(her) < .55, "nor does she: " + at.distanceTo(her) + " at " + t);
            if (t > 0) h.assertTrue(drop(t) >= drop(t - 1) - .15, "It only comes down: " + drop(t) + " at " + t);
            was = run;
            her = at;
        }
        h.assertTrue(Math.abs(drop(IRON) - FALLS) < 1e-6 && drop(SLOW) > .5 && drop(BACK) < 5.5 && Math.abs(tilt(IRON)) < 1.5, "It hangs over her while time does, and lies flat in the street: " + drop(BACK) + ", " + tilt(IRON));
        // The sky comes first, all of it, and she has the time to say something about it before the ground shakes; the load stirs with the ground.
        h.assertTrue(BANG > WALKED && STRUCK > SKY + 20 && GOD > STRUCK + 20 && SAYS < QUAKE - 20 && ROPE > QUAKE && drop(QUAKE) == 0, "The bang, the sun, her face, the ground, and only then the rope: " + BANG + " " + SKY + " " + STRUCK + " " + GOD + " " + QUAKE + " " + ROPE);
        // Then he comes, out of his own door and down the footpath: into nobody, never where the iron lies, and in plain sight the whole way.
        Vec3 stood = SAFE.add(AHEAD, 0, 0).add(reels(END)), him = peter(COMES);
        h.assertTrue(HOW < COMES && LEAVE > COMES && END > HERE + 30 && peter(HERE).distanceTo(PETER_AT) < 1e-6, "She speaks, he comes, he speaks");
        for (int t = COMES; t <= END; t++) {
            Vec3 at = peter(t);
            h.assertTrue(at.distanceTo(him) < .5 && at.distanceTo(stood) > 1.4 && at.distanceTo(SAFE) > 1.4 && (at.z < -.3 || at.x > far + 1.5 || at.x < -1), "He runs, into nobody, and not over the iron: " + at + " at " + t);
            for (int i = 0; i < 9; i++) h.assertTrue(at.distanceTo(mark(i)) > 1.2, "nor into the rest of them: " + at + " at " + t);
            him = at;
        }
        h.assertTrue(gone(BACK) - gone(SLOW) < 12 && gone(IRON) > gone(BACK), "What is in the air all but stops too: " + (gone(BACK) - gone(SLOW)));
        h.succeed();
    }

    /** The drawings have the load where the numbers do, and only what the iron did is different between them. */
    @GameTest(template = "rewind_empty", batch = "reborn.girders.drawing", timeoutTicks = 40)
    public static void theDrawingAndTheNumbersAgree(GameTestHelper h) {
        Blueprint up = Blueprint.load(STANDING), down = Blueprint.load(FALLEN);
        h.assertTrue(up.width() == down.width() && up.height() == down.height() && up.depth() == down.depth(), "The same building");
        Set<BlockPos> hangs = up.cells().stream().filter(c -> c.state() != null && c.state().is(ModBlocks.GIRDER.get()) && c.offset().getY() >= 9 && c.offset().getY() <= 10 && c.offset().getZ() <= 2).map(c -> c.offset().immutable()).collect(Collectors.toSet());
        for (int x = 0; x < LONG; x++) for (int y = 0; y < HIGH; y++) for (int z = 0; z < WIDE; z++)
            h.assertTrue(hangs.remove(BlockPos.containing(LOAD.x - LONG / 2.0 + x + .5, LOAD.y - HIGH / 2.0 + y + .5, LOAD.z - WIDE / 2.0 + z + .5)), "A girder hangs at " + x + " " + y + " " + z);
        h.assertTrue(down.cells().stream().noneMatch(c -> c.state() != null && c.state().is(ModBlocks.GIRDER.get()) && c.offset().getY() >= 9 && c.offset().getY() <= 10 && c.offset().getZ() >= 1 && c.offset().getZ() <= 2 && c.offset().getX() >= 5 && c.offset().getX() <= 11), "and is gone once it has fallen");
        long lies = down.cells().stream().filter(c -> c.state() != null && c.state().is(ModBlocks.GIRDER.get()) && c.offset().getY() <= 3 && c.offset().getZ() <= 3).count();
        h.assertTrue(lies >= 8, "It lies in the street: " + lies);
        h.assertTrue(up.markerOffsets("girders_player").size() == 7 && up.markerOffsets("girders_lily").size() == 1, "and there is room for seven");
        for (Rotation turn : Rotation.values()) {
            PictureHouse.Spot s = new PictureHouse.Spot(new BlockPos(100, 64, -40), turn);
            for (Vec3 in : List.of(SAFE, UNDER, mark(1))) h.assertTrue(BlockPos.containing(s.at(in.x, in.y, in.z)).equals(s.cell((int) in.x, (int) in.y, (int) in.z)), "Turned " + turn + ", a place in the drawing is still in its block");
        }
        h.succeed();
    }

    /**
     * Whoever hasn't the room to stand is put on all fours by the game itself. Until the iron lies in the street everyone in it has
     * that room, the runner the whole way, whatever the world had there when it began; and one drawing leaves nothing in the other.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.girders.room", timeoutTicks = 40)
    public static void nobodyGoesToSaveHerOnAllFours(GameTestHelper h) {
        List<Vec3> bodies = new ArrayList<>();
        for (int i = 0; i < 9; i++) bodies.add(mark(i));
        for (float t = RUN; t <= OUT; t += .25F) bodies.add(runner(t, mark(0)));
        for (String world : List.of(STANDING, FALLEN)) for (String seen : List.of("STANDING", "FALLING")) {
            var blocks = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
            for (Blueprint.Cell c : Blueprint.load(world).cells()) blocks.put(c.offset().immutable(), c.state());
            blocks.putAll(FirstTownTestSupport.looks(seen));
            for (Vec3 at : bodies) {
                var room = net.minecraft.world.entity.EntityType.PLAYER.getDimensions().makeBoundingBox(at).deflate(1e-7);
                blocks.forEach((cell, state) -> {
                    if (state != null) for (var box : state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, cell).toAabbs())
                        h.assertTrue(!box.move(cell).intersects(room), "Room to stand at " + at + " with it " + seen + " over " + world + ": " + state + " at " + cell.toShortString());
                });
            }
            for (Blueprint.Cell c : Blueprint.load(STANDING).cells()) if (seen.equals("STANDING")) h.assertTrue(blocks.getOrDefault(c.offset(), Blocks.AIR.defaultBlockState()).equals(c.state()), "As it was drawn at " + c.offset() + ": " + blocks.get(c.offset()));
        }
        h.succeed();
    }

    /** The way out of town: one pace, the lamp and the bend where they are, dark at every cut, and whoever looks back has stopped. */
    @GameTest(template = "rewind_empty", batch = "reborn.girders.way", timeoutTicks = 40)
    public static void theWayOutOfTownIsRunAtOnePace(GameTestHelper h) {
        var way = LeavingGeometry.Way.of(List.of(new BlockPos(0, 70, 0), new BlockPos(18, 70, 0), new BlockPos(90, 74, 160)));
        h.assertTrue(way.at(0, 0).distanceTo(new Vec3(.5, 0, .5)) < .01 && way.at(18, 0).distanceTo(new Vec3(18.5, 0, .5)) < .01 && way.at(way.length(), 0).distanceTo(new Vec3(90.5, 0, 160.5)) < .01, "Lamp, bend and door");
        for (int i = 0; i < 6; i++) for (int t = 0; t < LeavingGeometry.END; t++) {
            int piece = LeavingGeometry.piece(t);
            if (t == LeavingGeometry.TO[piece] - 1 || t < LeavingGeometry.FROM[piece]) h.assertTrue(LeavingGeometry.black(t) > .8, "Dark where it cuts: " + t);
            if (piece == 0 || t < LeavingGeometry.FROM[piece] || LeavingGeometry.piece(t + 1) != piece) continue;
            double step = LeavingGeometry.along(way, i, t + 1, i == 1) - LeavingGeometry.along(way, i, t, i == 1);
            h.assertTrue(step >= -1e-6 && step <= LeavingGeometry.PACE + 1e-6, "Nobody goes back, or faster than they can run: " + step + " at " + t);
            if (i != 1 || piece != LeavingGeometry.LOOK) h.assertTrue(Math.abs(step - LeavingGeometry.PACE) < 1e-6, "One pace: " + step);
            else if (t > LeavingGeometry.FROM[piece] + LeavingGeometry.RUNS_ON) h.assertTrue(step == 0, "Whoever looks back stands");
        }
        h.succeed();
    }

    /** Whatever a town has put in their way they go round, all of them together: nobody climbs it, nobody runs through it, and nobody lands on a roof (Jay, December 25, 2026). */
    @GameTest(template = "rewind_empty", batch = "reborn.leaving.round", timeoutTicks = 200)
    public static void theyRunRoundANoticeBoard(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(0, 2, 0));
        java.util.function.BiConsumer<BlockPos, net.minecraft.world.level.block.state.BlockState> put = (at, state) -> world.setBlock(floor.offset(at), state, 2);
        for (int x = 0; x <= 24; x++) for (int z = 0; z <= 12; z++) for (int y = 0; y <= 6; y++) put.accept(new BlockPos(x, y, z), y == 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        // A board three wide and three high across the middle of the way; an awning over it, wider than it; and past it a fence to one side.
        for (int z = 5; z <= 7; z++) for (int y = 1; y <= 3; y++) put.accept(new BlockPos(9, y, z), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x = 8; x <= 10; x++) for (int z = 4; z <= 8; z++) put.accept(new BlockPos(x, 4, z), Blocks.DARK_OAK_SLAB.defaultBlockState());
        for (int z = 8; z <= 11; z++) put.accept(new BlockPos(16, 1, z), Blocks.OAK_FENCE.defaultBlockState());
        double ground = floor.getY() + 1;
        double[] lanes = {.2, -1.15, 1.35, -.45};
        Vec3 start = new Vec3(floor.getX() + 1, 0, floor.getZ() + 6.5);
        Course all = Course.of(world, s -> start.add(s, 0, 0), s -> new Vec3(0, 0, 1), 0, 21, ground, -5, 5, lanes);
        h.assertTrue(all.clear() && all.whole(), "There is a way round it");
        List<Course> each = java.util.Arrays.stream(lanes).mapToObj(l -> all.lane(world, l, ground)).toList();
        for (double s = 0; s <= 21; s += .15) {
            for (int i = 0; i < lanes.length; i++) {
                Vec3 at = each.get(i).at(s, 1), next = each.get(i).at(s + .3, 1);
                h.assertTrue(at.y == ground, "On the ground, not up on it: " + (at.y - ground) + " at " + s);
                h.assertTrue(world.noCollision(net.minecraft.world.phys.AABB.ofSize(at.add(0, .95, 0), .6, 1.8, .6)), "Nobody runs through anything: lane " + lanes[i] + " at " + s + ", " + at.subtract(floor.getX(), ground, floor.getZ()));
                h.assertTrue(at.distanceTo(next) < .5, "They don't jump aside: " + at.distanceTo(next) + " at " + s);
                for (int j = 0; j < i; j++) h.assertTrue(at.distanceTo(each.get(j).at(s, 1)) > .6, "nor into each other at " + s);
            }
        }
        // Up a step and no higher, down off it, and under the awning rather than on it, whichever way they come.
        for (int z = 0; z <= 12; z++) put.accept(new BlockPos(20, 1, z), Blocks.STONE.defaultBlockState());
        Course over = Course.of(world, s -> start.add(s, 0, -4.3), s -> new Vec3(0, 0, 1), 0, 22, ground, -1, 1, 0).lane(world, 0, ground);
        h.assertTrue(over.clear() && over.at(19.5, 1).y == ground + 1 && over.at(22, 1).y == ground && over.at(8.5, -1).y == ground, "Up the step at the end, and nowhere else: " + (over.at(19.5, 1).y - ground) + ", " + (over.at(8.5, -1).y - ground));
        // With a wall right across there is no way round: it says so, and they stay on the ground all the same.
        for (int z = 0; z <= 12; z++) for (int y = 1; y <= 3; y++) put.accept(new BlockPos(9, y, z), Blocks.STONE.defaultBlockState());
        Course shut = Course.of(world, s -> start.add(s, 0, 0), s -> new Vec3(0, 0, 1), 0, 15, ground, -5, 5, 0);
        h.assertTrue(!shut.clear() && shut.lane(world, 0, ground).at(8.5, 1).y == ground, "Nobody goes over a wall");
        h.succeed();
    }

    /** Between a lamp and a wall there isn't room for them side by side: they draw in, all of them, rather than run through either. (Two of the first five towns had such a place.) */
    @GameTest(template = "rewind_empty", batch = "reborn.leaving.narrow", timeoutTicks = 200)
    public static void theyDrawInWhereItIsNarrow(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(0, 2, 0));
        for (int x = -4; x <= 30; x++) for (int z = 0; z <= 14; z++) for (int y = 0; y <= 6; y++)
            world.setBlock(floor.offset(x, y, z), (y == 0 || y <= 3 && (x == 10 && z == 5 || x == 12 && z >= 9) ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        BlockPos lamp = floor.offset(11, 0, 8);
        var way = LeavingGeometry.Way.of(List.of(lamp, lamp.offset(18, 0, 0), lamp.offset(90, 0, 160)));
        var ground = new LeavingGeometry.Ground(world, way, null, 5);
        h.assertTrue(ground.clear(LeavingGeometry.LAMP), "There is a way between them");
        for (int t = LeavingGeometry.FROM[LeavingGeometry.LAMP]; t < LeavingGeometry.TO[LeavingGeometry.LAMP] - LeavingGeometry.EASE; t++) {
            List<Vec3> all = new ArrayList<>(List.of(ground.peter(t)));
            for (int i = 0; i < 5; i++) all.add(ground.place(i, t));
            for (int i = 0; i < all.size(); i++) {
                h.assertTrue(world.noCollision(net.minecraft.world.phys.AABB.ofSize(all.get(i).add(0, .95, 0), .6, 1.8, .6)), "Nobody runs through anything: " + i + " at " + t + ", " + all.get(i).subtract(floor.getX(), floor.getY(), floor.getZ()));
                for (int j = 0; j < i; j++) h.assertTrue(all.get(i).distanceTo(all.get(j)) > .6, "nor into each other: " + i + " and " + j + " at " + t + ", " + all.get(i).distanceTo(all.get(j)));
            }
        }
        h.succeed();
    }

    /** Under a shelter they run on its floor, not over its roof; leaves are nobody's ground; and with no roof it is simply the top. */
    @GameTest(template = "rewind_empty", batch = "reborn.leaving.ground", timeoutTicks = 200)
    public static void nobodyRunsOverARoof(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(3, 2, 3));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            world.setBlockAndUpdate(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState());
            if (Math.abs(x) < 2 && Math.abs(z) < 2) world.setBlockAndUpdate(floor.offset(x, 4, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        world.setBlockAndUpdate(floor.offset(2, 5, 2), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        h.runAfterDelay(40, () -> {
            for (int[] at : new int[][] {{0, 0}, {1, 1}, {2, 0}, {2, 2}}) {
                double top = LeavingGeometry.top(world, Vec3.atBottomCenterOf(floor.offset(at[0], 0, at[1])));
                h.assertTrue(top == floor.getY() + 1, "The floor at " + at[0] + ", " + at[1] + " is at " + (floor.getY() + 1) + ", not " + top);
            }
            h.succeed();
        });
    }

    private static ServerPlayer hero(GameTestHelper h, boolean redshift) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        if (redshift) PlayerAbilityService.assignDormantAbility(p, NewPowers.REDSHIFT);
        return p;
    }

    /** From the last word of her tour to the barn's door, in a real first town: who runs, what wakes, what falls, who is saved, and where they are after. */
    @GameTest(template = "rewind_empty", batch = "reborn.girders.played", timeoutTicks = 12000)
    public static void theRopeTheRunAndTheWayToTheBarn(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel world = NewWorld.world(server);
        RebornData data = RebornData.get(server);
        CompoundTag before = data.save(new CompoundTag(), server.registryAccess());
        long clock = server.overworld().getDayTime();
        ServerPlayer friend = hero(h, false), runner = hero(h, true);
        FirstTownTestSupport town = new FirstTownTestSupport(h);
        PeterTestSupport peter = new PeterTestSupport(server, true);
        List<ChunkPos> held = new ArrayList<>();
        PictureHouse.Spot spot = PictureHouse.spot(world);
        Barn.Spot barn = FirstTown.barn(world);
        Runnable clean = () -> {
            Girders.over();
            Leaving.stop();
            held.forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 0, c));
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            server.overworld().setDayTime(clock);
            StoryActorEntity her = Lily.actor(), him = OldPeter.actor();
            if (her != null) her.discard();
            if (him != null) him.discard();
            for (ServerPlayer p : List.of(runner, friend)) { Dialogue.quit(p); PowerCombos.still(p); com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p); NewWorldTestSupport.forget(server, p.getUUID()); p.discard(); }
            peter.close();
            town.close();
            EndBattleGameTests.clean(h);
        };
        try {
            h.assertTrue(spot != null && barn != null, "A lot for the picture house, and a barn");
            data.restart();
            // (Whatever another test left in the sky.)
            com.jayptucker.heroesevolved.flare.FlareWatch.clear(server);
            com.jayptucker.heroesevolved.flare.SunStrike.undo(server);
            server.overworld().setDayTime(3_000);
            // The street, the way out, and the barn.
            hold(world, held, spot.cell(8, 0, 8), 3);
            for (double k = 0; k <= 1; k += .12) hold(world, held, BlockPos.containing(Vec3.atCenterOf(barn.bend()).lerp(Vec3.atCenterOf(barn.door()), k)), 2);
            hold(world, held, barn.lamp().relative(FirstTown.barn(world).facing(), 0), 4);
            for (ServerPlayer p : List.of(friend, runner)) { NewWorldTestHelp.land(p, spot.cell(3, 1, -4)); if (!world.players().contains(p)) world.addNewPlayer(p); town.arrive(p.getUUID()); }
            // (Crossing took whatever they had: it lies down in them afterwards, as it does in the game.)
            h.assertTrue(PlayerAbilityService.assignDormantAbility(runner, NewPowers.REDSHIFT), "Redshift sleeps in them (they have " + PlayerAbilityService.getData(runner).assignedPower()
                    + "; it belongs to " + com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(server).owner(NewPowers.REDSHIFT) + ")");
            data.closed = true;
            data.cast.put(runner.getUUID(), "Runner");
            data.cast.put(friend.getUUID(), "Friend");
            data.beat = Beat.TOUR;
            for (Tour.Stop s : Tour.Stop.values()) Tour.done(server, s);
            Tour.rest(server);
        } catch (RuntimeException | Error broken) { clean.run(); throw broken; }
        int[] most = {0, 0};
        boolean[] seen = new boolean[4], sun = new boolean[2];
        h.onEachTick(() -> {
            try {
                if (seen[3] || most[1]++ < 0) return;
                if (Girders.ticks() >= 0) {
                    int t = Girders.ticks();
                    if (t == STRUCK - 1) sun[0] = !com.jayptucker.heroesevolved.flare.FlareWatch.struck(server);
                    if (t == STRUCK + 1) sun[1] = com.jayptucker.heroesevolved.flare.FlareWatch.struck(server) && !Reborn.from(server, Beat.GIRDERS);
                    if (t > SLOW + 6 && !seen[0]) {
                        seen[0] = true;
                        h.assertTrue(NewPowers.wields(runner, NewPowers.REDSHIFT) && !NewPowers.wields(friend, NewPowers.REDSHIFT), "It wakes in the one it slept in");
                        h.assertTrue(world.getBlockState(spot.cell(8, 9, 1)).isAir() && !PictureHouse.fallen(world), "What hung there is falling");
                    }
                    if (t >= RUN + 2 && t <= RUN + 4 && runner.position().distanceTo(spot.at(mark(0).x, mark(0).y, mark(0).z)) < .1) {
                        // (Once in many runs they never set off: whatever stops them is worth knowing.)
                        StringBuilder why = new StringBuilder("Nobody has moved at " + t + ": " + com.jayptucker.heroesevolved.newpower.Casts.all(com.jayptucker.heroesevolved.newpower.Casts.Cast.class) + ", wields " + NewPowers.wields(runner, NewPowers.REDSHIFT)
                                + ", rate " + com.jayptucker.heroesevolved.time.PlayerTimeSlow.rate(runner) + ", step clear " + com.jayptucker.heroesevolved.speed.SpeedService.safe(runner, runner.position().add(spot.at(1, 0, 0).subtract(spot.at(0, 0, 0)).scale(.25))));
                        for (int x = 3; x <= 5; x++) for (int y = 0; y <= 3; y++) why.append(' ').append(x).append(',').append(y).append(' ').append(world.getBlockState(spot.cell(x, y, 2)));
                        for (net.minecraft.world.entity.Entity e : world.getEntities(runner, runner.getBoundingBox().inflate(2))) why.append(" / ").append(e);
                        com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("{}", why);
                    }
                    if (t > COMES && t <= HERE && OldPeter.actor() != null) {
                        // Out of his own shop and along the ground: a step up at the most, never off anybody's roof, and with the ground under him.
                        // (A street isn't always whole: where the land has eaten some of it he goes down into the hole and up again.)
                        Vec3 him = OldPeter.actor().position(), drawn = spot.at(peter(t).x, 1, peter(t).z);
                        boolean stands = !world.noCollision(OldPeter.actor(), OldPeter.actor().getBoundingBox().expandTowards(0, -1.01, 0));
                        h.assertTrue(stands && him.y - drawn.y <= 1.01 && him.y - drawn.y >= -3 && him.subtract(drawn).horizontalDistance() < 2.6,
                                "Peter runs down the street: " + him + ", drawn at " + drawn + " at " + t + ", on " + world.getBlockState(OldPeter.actor().blockPosition().below()));
                        if (him.y - drawn.y < -1.01) {
                            StringBuilder hole = new StringBuilder("A hole in the street at " + him + ":");
                            for (int y = 2; y >= -4; y--) hole.append(' ').append(world.getBlockState(net.minecraft.core.BlockPos.containing(drawn).above(y)).getBlock());
                            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("{}", hole);
                        }
                        if (t == COMES + 6) h.assertTrue(world.getBlockState(spot.cell(DOOR.getX(), DOOR.getY(), DOOR.getZ())).getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).orElse(true), "through his door, which is open");
                    }
                    if (t > IRON + 2 && !seen[1]) {
                        seen[1] = true;
                        h.assertTrue(PictureHouse.fallen(world) && Reborn.at(server, Beat.GIRDERS) && data.did(Deed.GIRDERS, runner.getUUID()), "It is in the street, and it counts");
                        h.assertTrue(sun[0] && sun[1] && com.jayptucker.heroesevolved.flare.FlareWatch.struck(server), "The sun was whole until the light went into it, and is struck from then on: " + sun[0] + ", " + sun[1]);
                        Vec3 safe = spot.at(SAFE.x, SAFE.y, SAFE.z);
                        h.assertTrue(Lily.actor().position().distanceTo(safe.add(spot.at(1, 0, 0).subtract(spot.at(0, 0, 0)).scale(AHEAD))) < .4, "She is clear of it: " + Lily.actor().position() + ", " + safe);
                        h.assertTrue(runner.position().distanceTo(safe) < 1.6, "and so is whoever ran: " + runner.position().distanceTo(safe));
                    }
                }
                if (seen[1] && Dialogue.of(runner) != null) {
                    Dialogue.Talk talk = Dialogue.of(runner);
                    most[0]++;
                    // (They stand where the film left them, eleven blocks from her: it is said to all of them.)
                    if (!talk.passing()) h.assertTrue(talk.viewers.contains(friend), "Whoever stood back from it hears it too: " + friend.position() + ", " + talk.speaker.position());
                    String speaking = DialogueTestSupport.speaking(talk);
                    if (speaking.startsWith("Peter/")) h.assertTrue(OldPeter.actor() != null && speaking.startsWith("Peter/" + OldPeter.actor().getId() + "/"), "It is Peter's own face over Peter's name: " + speaking);
                    if (talk.asking()) Dialogue.choose(runner, 0); else Dialogue.advance(runner);
                }
                if (Leaving.ticks() >= 0 && !seen[2]) {
                    seen[2] = true;
                    h.assertTrue(most[0] >= 4 && OldPeter.actor() != null, "They talked, and Peter is there: " + most[0]);
                }
                if (Leaving.ticks() == LeavingGeometry.TO[0] - 2) {
                    // Past everything that stands on that street, and on top of none of it.
                    h.assertTrue(Leaving.clear(), "There is a way round whatever stands in the street");
                    // (A street may go up a block or two on its way to the last lamp; the board is three high.)
                    double street = Math.max(spot.at(0, 1, 0).y, barn.lamp().getY() + 1);
                    for (net.minecraft.world.entity.Entity who : List.of(OldPeter.actor(), runner, friend)) h.assertTrue(who.getY() < street + 1.1, "Nobody has climbed anything: " + who.position() + ", the street at " + street);
                }
                if (seen[2] && Leaving.ticks() < 0) {
                    seen[3] = true;
                    long hour = server.overworld().getDayTime() % 24_000;
                    h.assertTrue(Reborn.at(server, Beat.BARN) && hour >= Leaving.DUSK && hour < Leaving.DUSK + 400, "They are at the barn, and it is dusk: " + Reborn.beat(server) + " at " + hour);
                    for (ServerPlayer p : List.of(runner, friend)) h.assertTrue(p.blockPosition().closerThan(barn.door(), 8), "at its door: " + p.position() + ", " + barn.door());
                    h.assertTrue(BarnNight.playing() && OldPeter.actor() != null && OldPeter.actor().blockPosition().closerThan(BarnNight.doors(barn), 3), "with Peter, who has something to say about it");
                    BarnNight.stop();
                    clean.run();
                    h.succeed();
                }
            } catch (RuntimeException | Error broken) { if (!seen[3] || !broken.getMessage().isEmpty()) { seen[3] = true; clean.run(); } throw broken; }
        });
        // Once the house is up and she is there, it begins by itself.
        h.startSequence().thenWaitUntil(() -> h.assertTrue(PictureHouse.up(world), "The picture house goes up")).thenExecute(() -> {
            if (seen[3]) return;
            StoryActorEntity her = StoryActorEntity.spawn(world, Role.LILY, spot.at(STARTS.x, STARTS.y, STARTS.z), 0, "reborn_test");
            Lily.lend(her);
            String says = Girders.skip(server);
            if (Girders.ticks() < -1 || !Girders.playing()) { String who = " " + world.players().stream().map(p -> p + " " + p.isAlive() + p.isSpectator() + p.position()).toList() + ", " + Lily.actor() + ", " + her; clean.run(); h.fail("It begins: " + says + who); }
        });
    }
    private static void hold(ServerLevel world, List<ChunkPos> held, BlockPos round, int reach) {
        ChunkPos.rangeClosed(new ChunkPos(round), reach).filter(c -> !held.contains(c)).toList().forEach(c -> {
            held.add(c);
            world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 0, c);
            world.getChunk(c.x, c.z);
        });
    }

    /** What is said over the iron: every line written, nobody naming what they can't, and in a world without Peter, no Peter. */
    @GameTest(template = "rewind_empty", batch = "reborn.girders.words", timeoutTicks = 40)
    public static void whatIsSaidOverTheIron(GameTestHelper h) {
        ServerPlayer p = hero(h, true);
        StoryActorEntity lily = StoryActorEntity.spawn(h.getLevel(), Role.LILY, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))), 0, "reborn_test");
        PictureHouse.Spot spot = new PictureHouse.Spot(h.absolutePos(BlockPos.ZERO), Rotation.NONE);
        MinecraftServer server = h.getLevel().getServer();
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            for (boolean here : new boolean[] {true, false}) try (PeterTestSupport peter = new PeterTestSupport(server, here)) {
                List<String> said = DialogueTestSupport.lines(Girders.script(h.getLevel(), spot, lily, p, p));
                h.assertTrue(said.size() >= 6, "They talk: " + said.size());
                for (String l : said) {
                    String low = l.toLowerCase(java.util.Locale.ROOT);
                    h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= 330, l);
                    for (String no : List.of("flare", "endborn", "noonday", "sylar", "redshift")) h.assertTrue(!low.contains(no), "Not in the street: " + l);
                }
                h.assertTrue(said.contains(Girders.HOW_LINE) && said.contains(Girders.LEAVE_LINE) == here, "Whoever skipped the film still hears what she says, and him: " + said);
                h.assertTrue(said.stream().anyMatch(l -> l.contains(here ? "I've got a place. Stay behind me" : "past the last lamp, in the wheat")), "They are taken there, or with nobody to take them told where to go");
                for (String l : said) for (String no : List.of("your light", "you did", "you hit", "you brought")) h.assertTrue(!l.toLowerCase(java.util.Locale.ROOT).contains(no), "Nobody says that it was theirs: " + l);
                h.assertTrue(said.stream().anyMatch(l -> l.contains("Peter")) == here, "Peter is only where he fell");
            }
        } finally {
            lily.discard();
            // (There is one Redshift in the world, and the next test wants it.)
            com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
}
