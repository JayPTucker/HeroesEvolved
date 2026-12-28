package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.newworld.LandingAhead;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds as big as anybody likes (docs/falling-builds.md): where they all hang in space, and a walled town on a hill copied,
 * kept, drawn, brought down and set down, with how long and how much memory each part took. How wide it is, and how tall, can
 * be set to find out more: {@code -Dheroesevolved.build=512x200} in {@code _JAVA_OPTIONS}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GreatBuildGameTests {
    private GreatBuildGameTests() {}

    // ------------------------------------------------------------------
    // Adrift
    // ------------------------------------------------------------------

    /** A shed, a house, a castle and a city: however many hang there, none touches another, the sun, Earth or the rift, and a bigger one looks bigger. */
    @GameTest(template = "rewind_empty", batch = "builds_spread", timeoutTicks = 200)
    public static void noTwoBuildsTouchInSpaceHoweverBig(GameTestHelper h) {
        List<List<Vec3i>> skies = new ArrayList<>(List.of(
                List.of(new Vec3i(5, 4, 5)), List.of(new Vec3i(1200, 300, 1200)),
                List.of(new Vec3i(5, 4, 5), new Vec3i(1200, 300, 1200)), List.of(new Vec3i(1200, 300, 1200), new Vec3i(5, 4, 5)),
                List.of(new Vec3i(20, 14, 20), new Vec3i(64, 60, 64), new Vec3i(300, 160, 260), new Vec3i(7, 5, 7), new Vec3i(40, 200, 40), new Vec3i(600, 30, 90))));
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 40; i++) {
            List<Vec3i> sky = new ArrayList<>();
            // (Many of them all huge, all small, or anything between.)
            double least = i % 4 == 0 ? 200 : 3, most = i % 4 == 1 ? 12 : 900;
            for (int n = 1 + i * 23 / 39; n > 0; n--) sky.add(new Vec3i(side(random, least, most), side(random, 3, Math.min(320, most)), side(random, least, most)));
            skies.add(sky);
        }
        List<String> wrong = new ArrayList<>();
        double nearest = 180, smallest = 90, took = 0;
        for (List<Vec3i> sky : skies) {
            long from = System.nanoTime();
            List<BuildSpread.Spot> spots = BuildSpread.spread(sky);
            took = Math.max(took, (System.nanoTime() - from) / 1e6);
            if (spots.size() != sky.size()) wrong.add("a place for each of " + sky.size() + ": " + spots.size());
            for (int i = 0; i < spots.size(); i++) {
                BuildSpread.Spot a = spots.get(i);
                double off = a.at().length(), reach = BuildSpread.reach(sky.get(i)) * a.scale();
                String what = "one " + sky.get(i).toShortString() + " among " + sky.size();
                // All of it lies inside the circle it was given, whichever way it is turned.
                if (Math.toDegrees(Math.asin(Math.min(1, reach / off))) > a.round() + .05) wrong.add(what + " reaches past its place");
                if (off - reach < 9) wrong.add(what + " is on top of them: " + (off - reach));
                if (off + reach > DriftGeometry.EARTH_FAR) wrong.add(what + " is behind Earth");
                if (!BuildSpread.clear(a.at().normalize(), a.round())) wrong.add(what + " is before the sun, Earth or the rift");
                smallest = Math.min(smallest, a.round());
                for (int j = 0; j < i; j++) {
                    BuildSpread.Spot b = spots.get(j);
                    double gap = BuildSpread.apart(a.at().normalize(), b.at().normalize()) - a.round() - b.round();
                    nearest = Math.min(nearest, gap);
                    if (gap < BuildSpread.GAP - .01) wrong.add(what + " touches one " + sky.get(j).toShortString() + ": " + gap);
                    // (The first is the one in front of them, looked at closest.)
                    if (j > 0 && BuildSpread.reach(sky.get(i)) > BuildSpread.reach(sky.get(j)) * 1.5 && a.round() < b.round()) wrong.add(what + " looks smaller than one " + sky.get(j).toShortString());
                }
            }
        }
        HeroesEvolved.LOGGER.info("BUILDS SPREAD {} skies: at least {} degrees between any two, the smallest looks {} degrees across; {} ms at most", skies.size(), Math.round(nearest * 10) / 10F, Math.round(smallest * 20) / 10F, Math.round(took));
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        h.assertTrue(smallest > 2, "Even among many the smallest is something to see: " + smallest);
        h.succeed();
    }

    private static int side(RandomSource random, double least, double most) { return (int) Math.round(least * Math.pow(most / least, random.nextDouble())); }

    // ------------------------------------------------------------------
    // A town of walls and towers
    // ------------------------------------------------------------------

    private static final int SIDE, TALL;
    static {
        String[] size = System.getProperty("heroesevolved.build", "144x90").split("x");
        SIDE = Integer.parseInt(size[0]);
        TALL = Integer.parseInt(size[1]);
    }

    /** How high the ground is there: a hill with its top cut by nobody. */
    private static int hill(int x, int z) { return (int) Math.round(9 * Math.sin(x / 41.0) * Math.cos(z / 53.0) + 4 * Math.sin((x + z) / 19.0)); }

    /** A walled town {@code side} wide on a hill at {@code at}: walls and towers round it, streets of houses, a keep {@code tall} high in the middle, chests in the keep and a sign on every house. How many of each. */
    static int[] town(ServerLevel level, BlockPos at, int side, int tall) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[] had = new int[2];
        int edge = 6, inner = side - 2 * edge, keep = Math.max(24, side / 4), k0 = (side - keep) / 2, k1 = k0 + keep - 1, base = hill(side / 2, side / 2);
        for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) {
            int g = hill(x, z);
            for (int y = -24; y < g; y++) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), y == g - 1 ? Blocks.GRASS_BLOCK : y > g - 5 ? Blocks.DIRT : Blocks.STONE);
            int ring = Math.min(Math.min(x, z), Math.min(side - 1 - x, side - 1 - z)) - edge;
            // The wall, its walk and its teeth.
            if (ring >= 0 && ring < 3) for (int y = g; y < g + 14 + (ring == 0 && (x + z) % 4 < 2 ? 2 : 0); y++) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), ring == 1 && y < g + 12 ? Blocks.COBBLESTONE : (x * 3 + y * 7 + z) % 11 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
            // The keep: a floor every six, walls a room apart.
            if (x >= k0 && x <= k1 && z >= k0 && z <= k1) {
                int kx = x - k0, kz = z - k0;
                boolean wall = kx < 2 || kz < 2 || kx > keep - 3 || kz > keep - 3 || kx % 12 == 6 || kz % 12 == 6;
                for (int y = Math.min(g, base); y < base + tall; y++) {
                    int f = Math.floorMod(y - base, 6);
                    boolean door = f > 0 && f < 4 && (kx % 12 == 0 || kz % 12 == 0), window = f > 1 && f < 5 && (kx < 2 || kz < 2 || kx > keep - 3 || kz > keep - 3) && (kx + kz) % 6 == 3;
                    if (f == 0) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), Blocks.DARK_OAK_PLANKS);
                    else if (wall && !door) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), window ? Blocks.YELLOW_STAINED_GLASS : Blocks.DEEPSLATE_BRICKS);
                    else if (f == 1 && kx % 12 == 9 && kz % 12 == 9) {
                        put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), Blocks.BARREL);
                        for (int s = 0; s < 4; s++) { ItemStack iron = new ItemStack(Items.IRON_INGOT, 1 + s); ((Container) level.getBlockEntity(p)).setItem(s, iron); }
                        had[0]++;
                    }
                }
            }
        }
        // Houses along streets, each on the ground as it is there, with its door sign.
        for (int hx = edge + 6; hx + 10 < side - edge - 4; hx += 14) for (int hz = edge + 6; hz + 10 < side - edge - 4; hz += 14) {
            if (hx + 11 >= k0 - 3 && hx <= k1 + 3 && hz + 11 >= k0 - 3 && hz <= k1 + 3) continue;
            int floor = hill(hx + 5, hz + 5), high = 5 + (hx * 7 + hz * 3) % 9;
            Block wall = List.of(Blocks.WHITE_TERRACOTTA, Blocks.BRICKS, Blocks.OAK_PLANKS, Blocks.MUD_BRICKS).get(Math.floorMod(hx + hz * 5, 4));
            for (int x = 0; x < 10; x++) for (int z = 0; z < 10; z++) {
                boolean side0 = x == 0 || z == 0 || x == 9 || z == 9;
                for (int y = Math.min(hill(hx + x, hz + z), floor); y <= floor + high; y++) if (side0 && !(x == 4 && z == 0 && y > floor && y < floor + 3) || y == floor || y == floor + high) put(level, p.set(at.getX() + hx + x, at.getY() + y, at.getZ() + hz + z), y == floor ? Blocks.SPRUCE_PLANKS : wall);
                int roof = floor + high + 1 + Math.min(x, 9 - x);
                put(level, p.set(at.getX() + hx + x, at.getY() + roof, at.getZ() + hz + z), Blocks.RED_TERRACOTTA);
            }
            put(level, p.set(at.getX() + hx + 6, at.getY() + floor + 1, at.getZ() + hz + 6), Blocks.OAK_SIGN);
            SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(p);
            sign.setText(sign.getFrontText().setMessage(0, Component.literal("House " + had[1]++)), true);
        }
        // Towers on the wall.
        int[] along = {edge + 1, side / 2, side - edge - 2};
        for (int tx : along) for (int tz : along) {
            if (tx == side / 2 && tz == side / 2) continue;
            int g = hill(tx, tz), top = g + 22 + tall / 5;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = g - 3; y < top; y++) {
                double r = Math.hypot(x, z);
                if (r <= 6.3 && (r > 4.4 || (y - g) % 7 == 0)) put(level, p.set(at.getX() + tx + x, at.getY() + y, at.getZ() + tz + z), r > 4.4 ? Blocks.STONE_BRICKS : Blocks.OAK_PLANKS);
            }
        }
        return had;
    }

    private static void put(ServerLevel level, BlockPos p, Block b) { level.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

    /** What one part of it took: ticks, the longest of them, and how long in all. */
    private static final class Watch {
        private long began = System.nanoTime(), last = began, longest;
        private int ticks;
        void tick() { long now = System.nanoTime(); longest = Math.max(longest, now - last); last = now; ticks++; }
        String over() {
            // (The server makes land and answers other tests in the same ticks: what the build itself took of them is told apart.)
            long own = Math.max(BuildFalls.slowest, BuildKeeper.slowest);
            BuildFalls.slowest = BuildKeeper.slowest = 0;
            String said = ticks + " ticks, " + (System.nanoTime() - began) / 1_000_000 + " ms in all; the longest tick " + longest / 1_000_000 + " ms, " + own / 100_000 / 10F + " of them the build's";
            began = last = System.nanoTime(); longest = 0; ticks = 0;
            return said;
        }
    }

    private static long used() { Runtime r = Runtime.getRuntime(); return (r.totalMemory() - r.freeMemory()) >> 20; }
    private static long held() { System.gc(); return used(); }

    /**
     * A town no box could hold before: marked, copied a little each tick, kept and read back, drawn up to be seen in space and
     * in the sky, brought down clear of everything, and over half of it standing with what was in its chests, half of it ash.
     */
    @GameTest(template = "rewind_empty", batch = "builds_great", timeoutTicks = 400000)
    public static void aWholeTownIsCopiedAndComesDown(GameTestHelper h) {
        SetDown.clock = java.lang.management.ManagementFactory.getThreadMXBean()::getCurrentThreadCpuTime;
        BuildFalls.cancel();
        NewWorldGameTests.clean(h);
        var server = h.getLevel().getServer();
        for (Builds.Build b : Builds.get(server).all()) BuildAdmin.remove(server, b.name);
        ServerLevel old = h.getLevel(), world = NewWorld.world(server);
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        BlockPos at = new BlockPos(20000, 90, 20000), min = at.offset(0, -24, 0), max = at.offset(SIDE - 1, TALL + 24, SIDE - 1);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) old.getChunk(x, z);
        int[] had = town(old, at, SIDE, TALL);
        p.teleportTo(old, min.getX() + .5, max.getY(), min.getZ() + .5, 0, 0);
        p.setPos(min.getX() + .5, max.getY(), min.getZ() + .5);
        long before = held();
        BuildMarking.corner(p, min, false);
        String said = BuildMarking.corner(p, max, true);
        h.assertTrue(said.contains(SIDE + " by " + SIDE) && !said.contains("at most"), "A box of any size is a box: " + said);
        said = BuildAdmin.save(p, "town", List.of(p.getGameProfile()), false);
        h.assertTrue(said.contains("Copying town") && Builds.get(server).get("town") == null, "It is copied over the next seconds: " + said);
        Watch watch = new Watch();
        BuildCopy[] copy = new BuildCopy[1];
        BuildFalls.Fall[] fall = new BuildFalls.Fall[1];
        BuildGround.Claim[] claim = new BuildGround.Claim[1];
        BuildFalls.Stage[] stage = new BuildFalls.Stage[1];
        long[] most = new long[1];
        int[] ticks = new int[1];
        h.startSequence().thenWaitUntil(() -> {
            watch.tick();
            most[0] = Math.max(most[0], used());
            h.assertTrue(Builds.get(server).get("town") != null, "Copying");
        }).thenExecute(() -> {
            Builds.Build b = Builds.get(server).get("town");
            copy[0] = BuildKeeper.get(server, "town");
            HeroesEvolved.LOGGER.info("BUILDS GREAT {} by {}, {} tall: {} blocks, {} barrels, {} signs. Copied in {}; {} MB at most, {} MB held now", SIDE, SIDE, copy[0].shape().tall(), copy[0].blocks(), had[0], had[1], watch.over(), most[0] - before, held() - before);
            h.assertTrue(copy[0].shape().great() && b.blocks() == copy[0].blocks() && b.size().getX() >= SIDE - 14, "All of it: " + b.line() + ", seen " + b.size());
            h.assertTrue(copy[0].blocks() > SIDE * SIDE * 2, "It is a town: " + copy[0].blocks());
            int same = 0, off = 0;
            // (Its rock may have been cut off below: found again by the keep's floor.)
            int low = lowered(copy[0], old, min);
            StringBuilder first = new StringBuilder();
            for (int x = 0; x < SIDE; x += 3) for (int z = 0; z < SIDE; z += 3) for (int y = 0; y < copy[0].sy; y++) {
                BlockState is = old.getBlockState(min.offset(x, y + low, z)), was = copy[0].state(x, y, z);
                if (is == was || is.isAir() && was.isAir()) { same++; continue; }
                if (off++ < 4) first.append("; ").append(was).append(" where ").append(is).append(" stands at ").append(x).append(", ").append(y + low).append(", ").append(z);
            }
            h.assertTrue(off == 0 && same > 10_000, "The copy is what stands there: " + off + " blocks aren't (from " + low + " up)" + first);
            // Its file, read back.
            long from = System.nanoTime();
            BuildKeeper.unload();
            BuildCopy back = BuildKeeper.get(server, "town");
            long read = System.nanoTime() - from;
            h.assertTrue(back != null && back != copy[0] && back.blocks() == copy[0].blocks() && back.shape().equals(copy[0].shape()) && back.data.keySet().equals(copy[0].data.keySet()), "It reads back the same");
            // As it is seen adrift, and coming down.
            for (boolean sky : new boolean[]{true, false}) {
                from = System.nanoTime();
                BuildLook look = sky ? BuildLook.adrift(copy[0], server.registryAccess(), 6) : BuildLook.falling(copy[0], server.registryAccess());
                long drawn = System.nanoTime() - from;
                BuildSky.Picture picture = BuildSky.Picture.of(look);
                BuildLook got = BuildLook.read(look.pack());
                HeroesEvolved.LOGGER.info("BUILDS GREAT {}: {} blocks seen, each {} a side, {} KB in {} slices, drawn up in {} ms; read from its file in {} ms", sky ? "adrift" : "coming down", look.seen, look.grain, picture.bytes() / 1024, picture.slices().length, drawn / 1_000_000, read / 1_000_000);
                h.assertTrue(got.seen == look.seen && got.wide == look.wide && got.cells.sx == look.cells.sx && alike(got, look), "What is sent is what is seen");
                h.assertTrue(look.seen <= (sky ? BuildLook.SKY_MOST : BuildLook.FALL_MOST) && look.seen > 5_000, "Not more than can be drawn, and something to see: " + look.seen);
                h.assertTrue(Math.abs(look.wide - b.size().getX()) <= 2 && Math.abs(look.tall - b.size().getY()) <= 4, "As big as was said: " + b.size() + " and " + look.wide + ", " + look.tall);
            }
            NewWorldTestHelp.land(p, new BlockPos(300, 0, 300));
            watch.over();
            most[0] = 0;
            h.assertTrue(BuildAdmin.drop(p, "town").contains("coming down"), "Dropped");
            fall[0] = BuildFalls.newest();
            stage[0] = fall[0].stage;
        }).thenWaitUntil(() -> {
            watch.tick();
            most[0] = Math.max(most[0], used());
            ticks[0]++;
            BuildFalls.Fall f = fall[0];
            h.assertTrue(f != null, "Not dropped");
            if (f.stage != stage[0]) { HeroesEvolved.LOGGER.info("BUILDS GREAT {}: {}; {} tries; {} MB held", stage[0], watch.over(), f.tries, held() - before); watch.over(); stage[0] = f.stage; }
            h.assertTrue(BuildFalls.down(f), "Coming down");
            h.assertTrue(f.wreck != null, "It found nowhere to come down");
            // Its ground is lit again, and nothing else that might be begun there stands there.
            h.assertTrue(f.stage == BuildFalls.Stage.DONE && BuildFalls.falling() == 0, "Its light");
            if (claim[0] == null) claim[0] = new BuildGround.Claim(world, BlockPos.containing(f.land), f.round());
            h.assertTrue(claim[0].done(), "Asked");
        }).thenExecute(() -> {
            BuildFalls.Fall f = fall[0];
            Wreck w = f.wreck;
            BlockPos land = BlockPos.containing(f.land);
            int stands = 0, burnt = 0, signs = 0, iron = 0, ash = 0, held = 0, rests = 0;
            Set<Block> its = new HashSet<>();
            for (BlockState s : copy[0].palette) its.add(s.getBlock());
            double furthest = 0;
            for (BlockPos q : f.set) {
                BlockState is = world.getBlockState(q);
                furthest = Math.max(furthest, Math.hypot(q.getX() - land.getX(), q.getZ() - land.getZ()));
                if (is.isAir()) continue;
                stands++;
                if (!its.contains(is.getBlock())) burnt++;
                if (is.is(Blocks.OAK_SIGN)) signs++;
                if (is.is(Blocks.BARREL) && world.getBlockEntity(q) instanceof Container c) { held++; for (int k = 0; k < c.getContainerSize(); k++) if (c.getItem(k).is(ModItems.ASH.get())) ash++; else if (!c.getItem(k).isEmpty()) iron++; }
            }
            List<BlockPos> feet = feet(w), stood = feet.stream().filter(foot -> onItsGround(w, foot)).toList();
            for (BlockPos foot : stood) if (!world.getBlockState(land.below(2).offset(foot).below()).isAir()) rests++;
            HeroesEvolved.LOGGER.info("BUILDS GREAT down at {}, {} blocks off, {} tries: {} of {} blocks stand ({}%), {} charred; {} signs of {}; {} barrels of {}, {} stacks whole and {} ash; {} of {} columns stand on its own ground, and {} of those on something; reaches {} (looked over {}); set down with {} changes, {} ms at most in a tick; {} MB at most", land.toShortString(),
                    Math.round(f.land.subtract(p.position()).horizontalDistance()), f.tries, stands, copy[0].blocks(), Math.round(stands * 1000F / copy[0].blocks()) / 10F, burnt, signs, had[1], held, had[0], iron, ash, stood.size(), feet.size(), rests, Math.round(furthest), f.round(),
                    f.setting.changed, f.setting.slowest / 1_000_000, most[0] - before);
            h.assertTrue(stands - burnt >= copy[0].blocks() * .5, "At least half of it stands as it was: " + (stands - burnt) + " of " + copy[0].blocks());
            h.assertTrue(held == had[0] && iron + ash == had[0] * 4 && Math.abs(ash - iron) <= 1, "Every barrel, with half of what was in them: " + held + ", " + iron + " whole and " + ash + " ash");
            h.assertTrue(signs == had[1], "Every sign: " + signs + " of " + had[1]);
            h.assertTrue(furthest <= f.round() + 2, "None of it past the ground that was looked over: " + furthest + " of " + f.round());
            HeroesEvolved.LOGGER.info("BUILDS GREAT of each ninth of it is left: {}", left(copy[0], w));
            tornAllOver(h, copy[0]);
            claim[0].let();
            // The ground it stood on came with it: whatever reached that has it under it here too, but for where a cave of the new land's opens.
            h.assertTrue(rests >= stood.size() * .85, "It stands on the ground: " + rests + " of " + stood.size());
            // Clear of the first town, of every other town, mast and Noonday, and of who it belongs to.
            h.assertTrue(!FirstTown.near(world, land, f.round() + NewWorldGeometry.TOWN_MOST) && claim[0].free(), "Nowhere near anything that stands there, or where people land round the first town");
            h.assertTrue(LandingAhead.taken(world).stream().noneMatch(down -> Math.hypot(down.getX() - land.getX(), down.getZ() - land.getZ()) < f.nobody()), "Nor on where anybody came down, or will");
            h.assertTrue(BuildFalls.near(world, land.offset(f.round() + 30, 0, 0), 40) && !BuildFalls.near(world, land.offset(0, 0, 100000), 40), "And nobody will come down on it");
            h.assertTrue(f.land.subtract(p.position()).horizontalDistance() > f.round() + 20, "Nor on top of them");
            h.assertTrue(f.setting.slowest < 60_000_000 || SIDE > 200, "The server is never held up: " + f.setting.slowest / 1_000_000 + " ms");
            SetDown.clock = System::nanoTime;
            BuildFalls.cancel();
            BuildAdmin.remove(server, "town");
            NewWorldGameTests.clean(h);
            EndBattleGameTests.clean(h);
        }).thenSucceed();
    }

    /**
     * Torn all over, and nowhere gone: some of every ninth of it is left. Where the bites fall is chance, and about one fall in
     * twenty leaves less than a fifth of one ninth. So it is asked of twenty falls, always the same ones, and not of the one
     * that has just come down. And most of what is left stands on its own ground: a bite low down leaves what is over it hanging
     * on to the rest, an eighth to a quarter of it, by the same chance.
     */
    private static void tornAllOver(GameTestHelper h, BuildCopy copy) {
        int falls = 20, bare = 0;
        double[] mean = new double[9];
        double stands = 0;
        for (int seed = 1; seed <= falls; seed++) {
            Wreck w = Wreck.of(copy, NewWorldGen.rules(), seed, 1);
            List<BlockPos> feet = feet(w);
            double on = feet.stream().filter(at -> onItsGround(w, at)).count() / (double) feet.size();
            stands += on / falls;
            h.assertTrue(on > .7, "Fall " + seed + " leaves most of it on its feet: " + Math.round(on * 100) + "%");
            List<Integer> left = left(copy, w);
            for (int k = 0; k < 9; k++) mean[k] += (double) left.get(k) / falls;
            if (left.stream().anyMatch(n -> n < 20)) bare++;
            h.assertTrue(left.stream().allMatch(n -> n > 0 && n < 97), "Fall " + seed + " takes some of every part of it, and all of none: " + left);
        }
        String said = bare + " of " + falls + " falls leave a ninth of it nearly bare; what is left of each on the whole: " + java.util.Arrays.stream(mean).mapToObj(m -> Math.round(m) + "%").toList()
                + "; " + Math.round(stands * 100) + "% of its columns on its own ground";
        HeroesEvolved.LOGGER.info("BUILDS GREAT {}", said);
        h.assertTrue(bare <= 3 && java.util.Arrays.stream(mean).allMatch(m -> m > 35 && m < 75), "Some of every street is left: " + said);
        h.assertTrue(stands > .78, "It stands, and doesn't hang: " + said);
    }

    /** The lowest block of each column of {@code w}, from its foot. */
    private static List<BlockPos> feet(Wreck w) {
        Map<Long, BlockPos> lowest = new HashMap<>();
        for (Wreck.Cell c : w.big) lowest.merge(BlockPos.asLong(c.at().getX(), 0, c.at().getZ()), c.at(), (a, b) -> b.getY() < a.getY() ? b : a);
        return List.copyOf(lowest.values());
    }
    /** Whether the column whose lowest block is {@code at} came down to the ground it stood on, and isn't over a bite. */
    private static boolean onItsGround(Wreck w, BlockPos at) { return at.getY() <= w.land.free()[w.land.column(at.getX(), at.getZ())]; }

    /** How much of each ninth of {@code copy} is left standing in {@code w}, in percent. */
    private static List<Integer> left(BuildCopy copy, Wreck w) {
        int[] stood = new int[9], left = new int[9];
        BuildCopy.Shape shape = copy.shape();
        copy.cells.each((x, y, z, id) -> { if (copy.built(copy.index(x, y, z))) stood[ninth(shape, x - shape.x0(), z - shape.z0())]++; });
        for (Wreck.Cell c : w.big) left[ninth(shape, c.at().getX() + (shape.x1() - shape.x0()) / 2, c.at().getZ() + (shape.z1() - shape.z0()) / 2)]++;
        return java.util.stream.IntStream.range(0, 9).mapToObj(k -> left[k] * 100 / Math.max(1, stood[k])).toList();
    }

    private static int ninth(BuildCopy.Shape s, int x, int z) { return Math.clamp(x * 3L / (s.x1() - s.x0() + 1), 0, 2) * 3 + Math.clamp(z * 3L / (s.z1() - s.z0() + 1), 0, 2); }

    /** How many of the box's lowest layers the copy left out. */
    private static int lowered(BuildCopy copy, ServerLevel level, BlockPos min) {
        level.getChunk(min.offset(SIDE / 2, 0, SIDE / 2));
        int x = SIDE / 2, z = SIDE / 2, top = copy.sy - 1, up = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, min.getX() + x, min.getZ() + z) - 1 - min.getY();
        while (top > 0 && copy.state(x, top, z).isAir()) top--;
        return up - top;
    }

    private static boolean alike(BuildLook a, BuildLook b) {
        for (int i = 0; i < a.cells.size(); i++) if (a.cells.get(i) != b.cells.get(i)) return false;
        return java.util.Arrays.equals(a.states, b.states);
    }

    /** How high the ground is all over it, from the lowest to the highest. */
    private static String lay(ServerLevel world, BlockPos at, int across) {
        List<Integer> heights = new ArrayList<>();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) heights.add(LandingSpots.height(world, at.getX() + x * across / 8, at.getZ() + z * across / 8));
        heights.sort(null);
        return "heights " + heights.getFirst() + ", " + heights.get(8) + ", " + heights.get(40) + ", " + heights.get(72) + ", " + heights.getLast() + " (sea " + world.getSeaLevel() + ")";
    }

    /** Two of them on their way at once come down well clear of each other. */
    @GameTest(template = "rewind_empty", batch = "builds_two", timeoutTicks = 40000)
    public static void twoGreatBuildsNeverLandOnEachOther(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        List<BuildGround.Taken> taken = new ArrayList<>();
        int[][] sizes = {{220, 154}, {400, 264}, {30, 39}, {120, 96}, {30, 39}, {64, 56}, {90, 78}};
        for (int[] size : sizes) {
            boolean great = size[0] > BuildCopy.GREAT;
            int near = great ? size[1] + 40 : BuildFalls.NEAR, far = great ? near + 140 : BuildFalls.FAR;
            long from = System.nanoTime();
            BuildGround.Found found = BuildGround.find(world, new Vec3(300, 80, 300), near, far, size[0], size[1], taken, FirstTown.stands(world), LandingGroundGameTests.NOBODY, 11, 0);
            h.assertTrue(found != null, "There is ground for one " + size[0] + " wide");
            HeroesEvolved.LOGGER.info("BUILDS GROUND for one {} wide: {}, {} blocks off, {} tries, {} ms, {}", size[0], found.at().toShortString(), Math.round(Math.hypot(found.at().getX() - 300, found.at().getZ() - 300)), found.tries(), (System.nanoTime() - from) / 1_000_000, lay(world, found.at(), size[0]));
            for (BuildGround.Taken t : taken) h.assertTrue(Math.hypot(t.x() - found.at().getX(), t.z() - found.at().getZ()) >= t.round() + size[1], "Clear of the others");
            taken.add(new BuildGround.Taken(found.at().getX(), found.at().getZ(), size[1]));
        }
        h.succeed();
    }
}
