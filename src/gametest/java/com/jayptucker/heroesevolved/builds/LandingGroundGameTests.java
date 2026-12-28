package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.SitingGameTests;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.meteor.Impact;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.PlayerHomesTestSupport;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where builds from the old world lie in the new one (docs/falling-builds.md; the user, December 27, 2026: "make sure when the
 * builds fall out of the sky that they don't land on the town that's regenerated or don't land floating. None of our builds
 * need to be floating off the side of a cliff or anything"): on level ground, well clear of the first town, and if one is made
 * to come down on the very edge of a cliff, with ground under it all the way down.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class LandingGroundGameTests {
    private LandingGroundGameTests() {}

    // ------------------------------------------------------------------
    // Nothing hangs
    // ------------------------------------------------------------------

    /**
     * What of a build that has come down has nothing under it. {@code hangs}: columns of it, as low as its foot or lower, over more
     * air than one of its pieces leaves under itself where it lies, and {@code deepest}, how much; {@code loose}: blocks in parts
     * that touch no ground anywhere; {@code rests}: the share of all its columns with something right under them (the rest are
     * eaves, shutters, and what is over a hole torn in a wall).
     */
    record Hang(int columns, int hangs, int deepest, int loose, double rests) {
        static Hang of(ServerLevel level, BuildFalls.Fall f) {
            int foot = BlockPos.containing(f.land).getY() - 2, low = 0, deepest = 0, loose = 0, rests = 0;
            LongOpenHashSet set = new LongOpenHashSet();
            Map<Long, Integer> lowest = new HashMap<>();
            for (BlockPos p : f.set) if (!level.getBlockState(p).isAir()) { set.add(p.asLong()); lowest.merge(BlockPos.asLong(p.getX(), 0, p.getZ()), p.getY(), Math::min); }
            for (Map.Entry<Long, Integer> c : lowest.entrySet()) {
                int gap = 0, x = BlockPos.getX(c.getKey()), z = BlockPos.getZ(c.getKey());
                while (gap < 200 && open(level, new BlockPos(x, c.getValue() - 1 - gap, z))) gap++;
                if (gap == 0) rests++;
                if (gap <= (f.great() ? 8 : 5) || c.getValue() > foot + 2) continue;
                low++;
                deepest = Math.max(deepest, gap);
            }
            LongOpenHashSet left = new LongOpenHashSet(set);
            while (!left.isEmpty()) {
                ArrayDeque<Long> next = new ArrayDeque<>(List.of(left.iterator().nextLong()));
                left.remove(next.peek().longValue());
                int size = 0;
                BlockPos first = BlockPos.of(next.peek());
                boolean stands = false;
                while (!next.isEmpty()) {
                    BlockPos p = BlockPos.of(next.poll());
                    size++;
                    stands |= !set.contains(p.below().asLong()) && !open(level, p.below());
                    for (BlockPos by : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) if (left.remove(by.asLong())) next.add(by.asLong());
                }
                if (!stands) loose += size;
                if (!stands) HeroesEvolved.LOGGER.info("BUILDS LOOSE {} blocks at {}, {} from its middle", size, first.toShortString(), first.subtract(BlockPos.containing(f.land)).toShortString());
            }
            return new Hang(lowest.size(), low, deepest, loose, rests / (double) Math.max(1, lowest.size()));
        }
        static boolean open(ServerLevel level, BlockPos p) { BlockState s = level.getBlockState(p); return s.isAir() || s.canBeReplaced(); }
        @Override public String toString() { return hangs + " of " + columns + " columns hang, " + deepest + " deep at most; " + loose + " blocks touch no ground; " + Math.round(rests * 100) + "% rest on something"; }
    }

    /** The share of a build's columns that stood on land where it was built. */
    private static double stood(BuildCopy copy) {
        Map<Integer, Integer> lowest = new HashMap<>();
        copy.cells.each((x, y, z, id) -> { if (copy.built(copy.index(x, y, z))) lowest.merge(x * copy.sz + z, y, Math::min); });
        return lowest.entrySet().stream().filter(c -> c.getValue() == 0 || copy.ground.get(c.getKey() * copy.sy + c.getValue() - 1)).count() / (double) Math.max(1, lowest.size());
    }

    /** Land {@code wide} by {@code wide} from {@code at} on, as high as {@code height} says, and nothing over it. */
    interface Height { int at(int x, int z); }
    private static void land(ServerLevel level, BlockPos at, int wide, int low, int high, Height height) {
        for (int x = at.getX() >> 4; x <= at.getX() + wide >> 4; x++) for (int z = at.getZ() >> 4; z <= at.getZ() + wide >> 4; z++) level.getChunk(x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < wide; x++) for (int z = 0; z < wide; z++) {
            int top = height.at(x, z);
            for (int y = low; y < high; y++) {
                BlockState s = (y >= top ? Blocks.AIR : y == top - 1 ? Blocks.GRASS_BLOCK : y > top - 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState();
                if (level.getBlockState(p.set(at.getX() + x, at.getY() + y, at.getZ() + z)) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static final int WEST = 40_000, DROP = 70;

    /** A house on a slope of one in two, its uphill rooms standing on the hill. */
    private static BuildCopy hillside(ServerLevel level, BlockPos at) {
        Height slope = (x, z) -> Math.clamp(x - 4 >> 1, 0, 10);
        land(level, at, 32, -4, 24, slope);
        for (int x = 4; x < 26; x++) for (int z = 5; z < 20; z++) for (int y = slope.at(x, z); y < 16; y++) {
            boolean wall = x == 4 || x == 25 || z == 5 || z == 19 || x == 15, floor = y == slope.at(x, z) || y == 11 || y == 15;
            if (wall || floor) level.setBlock(at.offset(x, y, z), (floor ? Blocks.SPRUCE_PLANKS : Blocks.BRICKS).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return BuildCopy.take(level, at.offset(0, -4, 0), at.offset(31, 23, 31));
    }

    /** A wide low house with a cellar six deep under a corner of it. */
    private static BuildCopy cellar(ServerLevel level, BlockPos at) {
        land(level, at, 32, -12, 16, (x, z) -> 0);
        for (int x = 3; x < 28; x++) for (int z = 3; z < 24; z++) for (int y = -7; y < 7; y++) {
            boolean down = y < 0;
            if (down && (x < 10 || x > 18 || z < 8 || z > 16)) continue;
            boolean wall = down ? x == 10 || x == 18 || z == 8 || z == 16 : x == 3 || x == 27 || z == 3 || z == 23 || x == 14, floor = y == -7 || y == 0 || y == 6;
            level.setBlock(at.offset(x, y, z), (floor ? Blocks.OAK_PLANKS : wall ? down ? Blocks.STONE_BRICKS : Blocks.WHITE_CONCRETE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return BuildCopy.take(level, at.offset(0, -12, 0), at.offset(31, 12, 31));
    }

    /** Whatever is made to come down on the very edge of a cliff, seventy blocks high, has ground under it: a slope of it, all the way down. */
    @GameTest(template = "rewind_empty", batch = "builds_cliff", timeoutTicks = 40000)
    public static void nothingHangsOffACliff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BuildFalls.cancel();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        Map<String, BuildCopy> builds = new LinkedHashMap<>();
        BlockPos plot = new BlockPos(WEST, 100, 0);
        Blueprint print = Blueprint.load("town/houses/porch_house_blue");
        land(level, plot, 32, -5, 24, (x, z) -> 0);
        print.place(level, plot.offset(4, 0, 4), Rotation.NONE);
        builds.put("a house", BuildCopy.take(level, plot.offset(0, -5, 0), plot.offset(31, 23, 31)));
        builds.put("a house on a hillside", hillside(level, plot.offset(64, 0, 0)));
        builds.put("a house with a cellar", cellar(level, plot.offset(128, 0, 0)));
        BlockPos town = plot.offset(0, 0, 200);
        land(level, town, 90, -30, 60, (x, z) -> 0);
        GreatBuildGameTests.town(level, town, 88, 30);
        builds.put("a walled town", BuildCopy.take(level, town.offset(0, -8, 0), town.offset(87, 58, 87)));
        ArrayDeque<String> todo = new ArrayDeque<>(builds.keySet());
        List<String> wrong = new ArrayList<>();
        BuildFalls.Fall[] now = new BuildFalls.Fall[1];
        String[] name = new String[1];
        int[] n = new int[1];
        h.startSequence().thenWaitUntil(() -> {
            if (now[0] == null) {
                name[0] = todo.poll();
                BuildCopy copy = builds.get(name[0]);
                int wide = 2 * Wreck.side(copy) + 8;
                BlockPos at = new BlockPos(WEST + 400 * ++n[0], 110, 1000);
                // (The edge runs under its middle: half of it is over the drop.)
                land(level, at, wide, -DROP - 5, 40, (x, z) -> z < wide / 2 + 1 ? 0 : -DROP);
                p.teleportTo(level, at.getX(), at.getY() + 1, at.getZ(), 0, 0);
                p.setPos(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
                now[0] = BuildFalls.dropAt(p, copy, Vec3.atBottomCenterOf(at.offset(wide / 2, 0, wide / 2)));
            }
            h.assertTrue(BuildFalls.down(now[0]), name[0] + " is coming down");
            Hang hang = Hang.of(level, now[0]);
            double stood = stood(now[0].copy);
            HeroesEvolved.LOGGER.info("BUILDS CLIFF {} at {}: {}; {}% of it stood on land. {} changes, {} ms at most", name[0], BlockPos.containing(now[0].land).toShortString(), hang, Math.round(stood * 100), now[0].setting.changed, now[0].setting.slowest / 1_000_000);
            if (hang.hangs > hang.columns / 100) wrong.add(name[0] + " hangs over the drop: " + hang);
            // And whatever its big piece was to rest on is there.
            Wreck.Land bed = now[0].great() ? now[0].wreck.land : now[0].wreck.bed;
            BlockPos foot = BlockPos.containing(now[0].land).below(2);
            int on = 0, off = 0;
            Map<Long, BlockPos> lowest = new HashMap<>();
            for (Wreck.Cell c : now[0].wreck.big) lowest.merge(BlockPos.asLong(c.at().getX(), 0, c.at().getZ()), c.at(), (a, b) -> b.getY() < a.getY() ? b : a);
            java.util.Set<BlockPos> rooms = new java.util.HashSet<>(now[0].wreck.rooms);
            for (BlockPos c : lowest.values()) if (!rooms.contains(c.below())) { int at = bed.column(c.getX(), c.getZ()); if (bed.away()[at] == 0 && c.getY() <= bed.free()[at]) { if (Hang.open(level, foot.offset(c).below())) off++; else on++; } }
            // (How much of it touches its own ground is chance: a bite low down leaves what is over it hanging on to the rest. Over 400 falls a house kept 71 columns
            // in a hundred half of the time and 48 at least, so all that is asked is that there was something to look at, and that as much of it rests as should.)
            double should = (on + off) / (double) lowest.size();
            if (off > 0 || should < .25) wrong.add(name[0] + " rests on " + on + " of the " + (on + off) + " places it should, of " + lowest.size() + " columns");
            if (hang.loose > 0) wrong.add("Parts of " + name[0] + " hang in the air: " + hang);
            if (hang.rests < Math.min(stood, should) - .1) wrong.add(name[0] + " stands on less than it should: " + hang + ", and " + Math.round(should * 100) + "% of its big piece touches its own ground, of " + Math.round(stood * 100) + "% that stood on land");
            now[0] = null;
            h.assertTrue(todo.isEmpty(), "More to come");
        }).thenExecute(() -> {
            BuildFalls.cancel();
            EndBattleGameTests.clean(h);
            h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * What a loose block came to lie on stays there: the crash's own ring broke the build's glass from under what lay on it, and gravel over a cellar
     * that was dug came down into it (one fall in eight left a block in the air, December 2026). Here the whole land is gravel, and most of one build is glass.
     */
    @GameTest(template = "rewind_empty", batch = "builds_under", timeoutTicks = 40000)
    public static void nothingIsTakenFromUnderWhatLiesThere(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BuildFalls.cancel();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        BuildCopy[] builds = {BuildGameTests.glassy(level), cellar(level, new BlockPos(WEST, 100, 3000))};
        List<String> wrong = new ArrayList<>();
        BuildFalls.Fall[] now = new BuildFalls.Fall[1];
        int[] n = new int[1];
        h.startSequence().thenWaitUntil(() -> {
            if (now[0] == null) {
                BuildCopy copy = builds[n[0]++ % 2];
                int wide = 2 * Wreck.side(copy) + 8;
                BlockPos at = new BlockPos(WEST + 400 * n[0], 110, 3000);
                land(level, at, wide, -20, 40, (x, z) -> 0);
                for (BlockPos g : BlockPos.betweenClosed(at.offset(0, -2, 0), at.offset(wide - 1, -1, wide - 1))) level.setBlock(g, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                p.teleportTo(level, at.getX(), at.getY() + 1, at.getZ(), 0, 0);
                p.setPos(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
                now[0] = BuildFalls.dropAt(p, copy, Vec3.atBottomCenterOf(at.offset(wide / 2, 0, wide / 2)));
            }
            h.assertTrue(BuildFalls.down(now[0]) && Impact.running().isEmpty(), "Coming down, and its ring running out");
            long gone = now[0].set.stream().filter(q -> level.getBlockState(q).isAir()).count();
            Hang hang = Hang.of(level, now[0]);
            HeroesEvolved.LOGGER.info("BUILDS UNDER {} of {} gone again; {}", gone, now[0].set.size(), hang);
            if (gone > 0 || hang.loose > 0) wrong.add("Number " + n[0] + ": " + gone + " blocks of it gone again; " + hang);
            now[0] = null;
            h.assertTrue(n[0] >= 6, "More to come");
        }).thenExecute(() -> {
            BuildFalls.cancel();
            EndBattleGameTests.clean(h);
            h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    // ------------------------------------------------------------------
    // Where they come down
    // ------------------------------------------------------------------

    /** How much the land under a build rises and falls, column by column nearly, and how much of it is no higher than the sea. */
    private static int[] lay(ServerLevel world, BlockPos at, int across) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, wet = 0, n = 0, step = Math.max(3, across / 12);
        for (int x = -across / 2; x <= across / 2; x += step) for (int z = -across / 2; z <= across / 2; z += step) {
            int y = LandingSpots.height(world, at.getX() + x, at.getZ() + z);
            low = Math.min(low, y); high = Math.max(high, y); n++;
            if (y <= world.getSeaLevel()) wet++;
        }
        return new int[] {high - low, wet * 100 / n};
    }

    /** However rough the country, a house or a small castle finds ground that is no cliff: asked for from the roughest places there are for a long way round. */
    @GameTest(template = "rewind_empty", batch = "builds_level", timeoutTicks = 40000)
    public static void everyBuildFindsLevelGround(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        RandomSource random = RandomSource.create(5);
        record From(BlockPos at, int rough) {}
        List<From> from = new ArrayList<>();
        for (int i = 0; i < 160; i++) {
            BlockPos at = new BlockPos(random.nextInt(16000) - 8000, 0, random.nextInt(16000) - 8000);
            from.add(new From(at, lay(world, at, 60)[0]));
        }
        from.sort((a, b) -> b.rough - a.rough);
        List<String> wrong = new ArrayList<>();
        // (And from fourteen that are like any other.)
        for (int across : new int[] {14, 30, 64}) for (int first : new int[] {0, 80}) {
            int worst = 0, sum = 0, furthest = 0, off = 0, nowhere = 0, sea = 0;
            long took = 0, longest = 0;
            for (int i = 0; i < 14; i++) {
                BlockPos at = from.get(first + i).at;
                long began = System.nanoTime();
                BuildGround.Found found = BuildGround.find(world, Vec3.atCenterOf(at), BuildFalls.NEAR, BuildFalls.FAR, across, across / 2 + 24, List.of(), null, NOBODY, 77 + i, 0);
                long ns = System.nanoTime() - began;
                took += ns; longest = Math.max(longest, ns);
                if (found == null) { nowhere++; continue; }
                int[] lay = lay(world, found.at(), across);
                worst = Math.max(worst, lay[0]); sum += lay[0];
                int away = (int) Math.hypot(found.at().getX() - at.getX(), found.at().getZ() - at.getZ());
                furthest = Math.max(furthest, away); off += away;
                if (lay[1] > 20) sea++;
                if (lay[0] > (5 + across / 16) * 2 + 7) wrong.add("one " + across + " wide came down on " + lay[0] + " blocks of slope at " + found.at().toShortString());
            }
            HeroesEvolved.LOGGER.info("BUILDS LEVEL {} wide, from 14 places where the land rises {} to {} in 60 blocks: it rises {} under them on the whole and {} at most; {} in water, {} found nowhere; {} blocks off, {} at most; {} ms each, {} at most", across, from.get(first + 13).rough, from.get(first).rough,
                    sum / 14F, worst, sea, nowhere, off / 14, furthest, took / 14_000_000, longest / 1_000_000);
            if (nowhere > 1) wrong.add(nowhere + " of 14 found nowhere for one " + across + " wide");
        }
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    static final PlayerHomes.Near NOBODY = new PlayerHomes.Near(List.of());

    /** Nor on or by anything somebody has built in the new world since (the user, December 27, 2026). */
    @GameTest(template = "rewind_empty", batch = "builds_homes", timeoutTicks = 40000)
    public static void noBuildComesDownAtAnybodysDoor(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        BlockPos at = new BlockPos(6_000, 250, -6_000);
        BoundingBox house = PlayerHomesTestSupport.house(world, at);
        try {
            int found = 0;
            for (int across : new int[] {8, 20, 64}) {
                int round = across / 2 + 4;
                PlayerHomes.Near homes = PlayerHomes.round(world, new BoundingBox(at).inflatedBy(400), PlayerHomes.BESIDE);
                h.assertTrue(!homes.homes().isEmpty(), "Somebody lives there");
                for (int seed = 0; seed < 25; seed++) {
                    BuildGround.Found f = BuildGround.find(world, Vec3.atCenterOf(at), 0, 60, across, round, List.of(), null, homes, seed, 0);
                    if (f == null) continue;
                    found++;
                    h.assertTrue(!homes.beside(f.at().getX() - round, f.at().getZ() - round, f.at().getX() + round, f.at().getZ() + round, PlayerHomes.BESIDE - 1), "One " + across + " wide at " + f.at().toShortString() + ", and they live at " + at.toShortString());
                }
            }
            h.assertTrue(found > 60, "There is ground for nearly all of them: " + found + " of 75");
        } finally { PlayerHomesTestSupport.clear(world, house); }
        h.succeed();
    }

    /** A floor {@code side} blocks wide, cut up by walls: as much ground as a town takes. */
    private static BuildCopy slab(ServerLevel level, BlockPos plot, int side) {
        for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) {
            level.setBlock(plot.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (x % 20 == 0 || z % 20 == 0) for (int y = 1; y < 5; y++) level.setBlock(plot.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return BuildCopy.take(level, plot, plot.offset(side - 1, 8, side - 1));
    }

    /**
     * By the first town, where everybody lands, most ground is taken: by the town, the freighter, the towns and relay stations beyond. One as big as a town
     * itself finds some there all the same, from either side, though the freighter is to stand on the very ground it would like best. (It chose the same ground
     * beside the freighter or a relay station again and again, until it gave up: one time in three, December 2026.)
     */
    @GameTest(template = "rewind_empty", batch = "builds_crowded", timeoutTicks = 400000)
    public static void aGreatBuildFindsGroundByTheTown(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        FirstTownTestSupport chosen = new FirstTownTestSupport(h);
        BlockPos bell = FirstTown.bell(world);
        BuildFalls.cancel();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        BuildCopy copy = slab(h.getLevel(), new BlockPos(WEST, 100, 5000), 140);
        h.assertTrue(copy.shape().great(), "It is a great one");
        int[] n = new int[1];
        BuildFalls.Fall[] now = new BuildFalls.Fall[1];
        Runnable[] freighter = new Runnable[1];
        List<String> wrong = new ArrayList<>();
        h.startSequence().thenWaitUntil(() -> {
            if (now[0] == null) {
                double a = Math.PI / 4 + n[0] * Math.PI, d = (NewWorldGeometry.TOWN_LEAST + NewWorldGeometry.TOWN_MOST) / 2.0;
                p.teleportTo(world, bell.getX() + Math.cos(a) * d, 200, bell.getZ() + Math.sin(a) * d, 0, 0);
                p.setPos(bell.getX() + Math.cos(a) * d, 200, bell.getZ() + Math.sin(a) * d);
                BuildGround.Found best = BuildGround.find(world, p.position(), Wreck.round(copy) + 40, Wreck.round(copy) + 180, copy.across(), Wreck.round(copy), List.of(), FirstTown.stands(world), NOBODY, n[0], 0);
                if (best != null) freighter[0] = SitingGameTests.given(world.getServer(), best.at());
                now[0] = BuildFalls.drop(p, copy);
            }
            BuildFalls.Fall f = now[0];
            h.assertTrue(f.stage.compareTo(BuildFalls.Stage.LOOK) > 0, "Looking");
            HeroesEvolved.LOGGER.info("BUILDS CROWDED {}: {} after {} tries", n[0], f.land == null ? "nowhere" : BlockPos.containing(f.land).toShortString(), f.tries);
            if (f.land == null) wrong.add("From side " + n[0] + " it found nowhere to come down");
            else if (!BuildFalls.free(f, BlockPos.containing(f.land))) wrong.add("From side " + n[0] + " it chose ground that is taken: " + BlockPos.containing(f.land).toShortString());
            BuildFalls.cancel();
            if (freighter[0] != null) freighter[0].run();
            freighter[0] = null;
            now[0] = null;
            h.assertTrue(++n[0] >= 2, "More to come");
        }).thenExecute(() -> {
            BuildFalls.cancel();
            chosen.close();
            EndBattleGameTests.clean(h);
            h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * Whether a town or a relay station really stands on the ground a great build chose is known only once it is asked. If one does, the build remembers it,
     * and what it took to find that out isn't taken off its tries: forgetting both, it chose the same ground until it had none left.
     */
    @GameTest(template = "rewind_empty", batch = "builds_refused", timeoutTicks = 400000)
    public static void aBuildRemembersWhatStoodInItsWay(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        FirstTownTestSupport chosen = new FirstTownTestSupport(h);
        BuildFalls.cancel();
        List<BoundingBox> stand = Starts.now(world, new BoundingBox(FirstTown.bell(world)), 1000);
        h.assertTrue(!stand.isEmpty(), "A town, a relay station or a Noonday stands there");
        BlockPos at = stand.getFirst().getCenter();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        p.teleportTo(world, at.getX() + 400, 200, at.getZ(), 0, 0);
        p.setPos(at.getX() + 400, 200, at.getZ());
        BuildCopy copy = slab(h.getLevel(), new BlockPos(WEST, 100, 5400), 100);
        BuildFalls.Fall f = BuildFalls.drop(p, copy);
        f.read(copy);
        h.assertTrue(f.great(), "It is a great one");
        f.before = 30;
        f.tries = BuildGround.TRIES;
        f.claim = new BuildGround.Claim(world, at, f.round());
        f.waited = Util.getMillis();
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.claim == null, "Asked")).thenExecute(() -> {
            boolean known = f.spoilt.stream().anyMatch(t -> t.beside(at.getX(), at.getZ(), f.round()));
            int tries = f.tries;
            BuildFalls.Stage stage = f.stage;
            BuildFalls.cancel();
            chosen.close();
            EndBattleGameTests.clean(h);
            h.assertTrue(stage == BuildFalls.Stage.LOOK, "It is still looking: " + stage);
            h.assertTrue(known, "It remembers what stands there");
            h.assertTrue(tries == 30, "and has the tries it had before it: " + tries);
        }).thenSucceed();
    }

    /**
     * What it found may be taken by the time it is found: it looks for seconds, and the lighthouse chooses its place as soon as somebody is in the world.
     * The build then has its tries back. (Without them it had none left, and came down nowhere.)
     */
    @GameTest(template = "rewind_empty", batch = "builds_refused_late", timeoutTicks = 4000)
    public static void aBuildLooksOnWhenItsGroundIsTakenMeanwhile(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        BuildFalls.cancel();
        BlockPos at = new BlockPos(9_000, 80, -9_000);
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        p.teleportTo(world, at.getX() + 400, 200, at.getZ(), 0, 0);
        p.setPos(at.getX() + 400, 200, at.getZ());
        Runnable ship = SitingGameTests.given(world.getServer(), at);
        BuildCopy copy = slab(h.getLevel(), new BlockPos(WEST, 100, 5800), 100);
        BuildFalls.Fall f = BuildFalls.drop(p, copy);
        f.read(copy);
        h.assertTrue(f.great(), "It is a great one");
        h.assertTrue(!BuildFalls.free(f, at), "Something is to stand there");
        f.before = 30;
        f.looking = java.util.concurrent.CompletableFuture.completedFuture(new BuildGround.Found(at, BuildGround.TRIES, true));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.looking == null || !f.spoilt.isEmpty() || f.stage != BuildFalls.Stage.LOOK, "Asked")).thenExecute(() -> {
            boolean known = f.spoilt.stream().anyMatch(t -> t.beside(at.getX(), at.getZ(), f.round()));
            int tries = f.tries;
            BuildFalls.Stage stage = f.stage;
            BuildFalls.cancel();
            ship.run();
            EndBattleGameTests.clean(h);
            h.assertTrue(stage == BuildFalls.Stage.LOOK, "It is still looking: " + stage);
            h.assertTrue(known, "It doesn't look there again");
            h.assertTrue(tries == 30, "and has the tries it had before: " + tries);
        }).thenSucceed();
    }

    /** Asked for from the middle of the first town itself, none comes down in it, nor at anybody's door. */
    @GameTest(template = "rewind_empty", batch = "builds_town", timeoutTicks = 40000)
    public static void noBuildComesDownOnTheTown(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        FirstTownTestSupport chosen = new FirstTownTestSupport(h);
        FirstTown.Stands town = FirstTown.stands(world);
        BlockPos bell = FirstTown.bell(world);
        h.assertTrue(town != null && bell != null, "There is a first town");
        double nearest = Double.MAX_VALUE;
        for (int across : new int[] {8, 20, 64}) for (int seed = 0; seed < 25; seed++) {
            int round = across / 2 + 24;
            BuildGround.Found found = BuildGround.find(world, Vec3.atCenterOf(bell), 0, 60, across, round, List.of(), town, NOBODY, seed, 0);
            // (In steep country one look finds nothing now and then: it looks again, somewhere else, as the game does.)
            for (int again = 1; found == null && again < 5; again++) found = BuildGround.find(world, Vec3.atCenterOf(bell), 0, 60, across, round, List.of(), town, NOBODY, seed + 1000 * again, 0);
            h.assertTrue(found != null, "There is ground near the town for one " + across + " wide");
            h.assertTrue(!town.near(found.at(), round + 23), "None of it lies on the town, or by it: one " + across + " wide at " + found.at().toShortString() + ", the bell at " + bell.toShortString());
            nearest = Math.min(nearest, Math.hypot(found.at().getX() - bell.getX(), found.at().getZ() - bell.getZ()) - round);
        }
        // And whoever's it is, it isn't let down there though its ground was found before the town was.
        BuildFalls.cancel();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        p.teleportTo(world, bell.getX() + 900, 200, bell.getZ(), 0, 0);
        p.setPos(bell.getX() + 900, 200, bell.getZ());
        BlockPos plot = new BlockPos(WEST, 100, 600);
        land(h.getLevel(), plot, 32, -5, 24, (x, z) -> 0);
        Blueprint.load("town/houses/bungalow_brick").place(h.getLevel(), plot.offset(4, 0, 4), Rotation.NONE);
        BuildCopy house = BuildCopy.take(h.getLevel(), plot.offset(0, -5, 0), plot.offset(31, 23, 31));
        BuildFalls.Fall f = BuildFalls.drop(p, house);
        f.read(house);
        for (BlockPos at : BlockPos.betweenClosed(bell.offset(-40, 0, -40), bell.offset(40, 0, 40))) if ((at.getX() + at.getZ()) % 8 == 0) h.assertTrue(!BuildFalls.free(f, at), "Not in the town, at " + at.toShortString());
        HeroesEvolved.LOGGER.info("BUILDS TOWN the nearest of 75 lies {} blocks from the bell", Math.round(nearest));
        BuildFalls.cancel();
        EndBattleGameTests.clean(h);
        chosen.close();
        h.succeed();
    }
}
