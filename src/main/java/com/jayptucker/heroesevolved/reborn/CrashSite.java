package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.builds.BuildGround;
import com.jayptucker.heroesevolved.builds.BuildWork;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.hazard.Scorch;
import com.jayptucker.heroesevolved.hazard.Timber;
import com.jayptucker.heroesevolved.landfalls.Chart;
import com.jayptucker.heroesevolved.landfalls.LandSurvey;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Where the light of Chapter Two came down ({@link CrashGeometry} has its shape): finding the wood for it, and ploughing it up.
 *
 * <p>The place is looked for once Chapter One is over, on a thread of its own, from the world's seed, so a world always gets the same
 * one: a wood a few hundred blocks from the first town's bell, dry, not steep, away from every town, the barn, the ship and Noonday,
 * with nothing in it that a player built. She came down going away from the town, so whoever walks out from it comes to the start
 * of the furrow and follows it up. It is dug at a stroke while nobody is near, and once in a world: starting the story over finds
 * the same crater.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CrashSite {
    /** The flag of {@link RebornData}: it is dug. */
    static final String DUG = "crash:dug";
    /** How far from the bell, at first, and how much further each time there is no wood within that; how far a wood is worth walking to; how many places are looked at first. */
    private static final int LEAST = 270, MOST = 430, STEP = 330, FURTHEST = 1_090, LOOKS = 420;
    /** Nobody is to be this near when the ground opens, unless they won't move and it is wanted now. */
    private static final int UNSEEN = 128;
    /** How far from the ship, from Noonday, and from the town's last house. */
    private static final int CLEAR_SHIP = 120, CLEAR_NOONDAY = 170, CLEAR_TOWN = 70;
    /** The land it takes up: from past the crater to where the first treetop is off, and to both sides. */
    private static final int BEYOND = 20, REACH = CrashGeometry.LENGTH + CrashGeometry.SHEARED, ASIDE = 18;
    private static final String KEY = "reborn:crash";

    private static @Nullable Search search;
    /** The look round that is going on, away from the server's own thread; what it finds is the best places, best first. */
    private static @Nullable CompletableFuture<List<Search.Fit>> looking;
    /** Places found that are still to be had: if somebody has built on the first, the next. Null until it has been looked for. */
    private static @Nullable List<Search.Fit> fits;
    /** How many times it has been looked for all over again, because everywhere that was found has been built on since; how often it may be, and from which on it is enough not to be at anybody's door. */
    private static int again;
    private static final int AGAIN = 12, NEARER = 4;
    /** Whether the last of what was found was refused once its ground could be seen. */
    private static boolean refused;

    private CrashSite() {}

    /** Where it came down, or null if that isn't settled yet. */
    static CrashGeometry.@Nullable Place place(MinecraftServer server) { return RebornData.get(server).crash; }
    /** The same, for the tracker. */
    static @Nullable BlockPos crater(ServerLevel world) { CrashGeometry.Place place = place(world.getServer()); return place == null ? null : place.crater(); }
    /** Whether the ground there is open. */
    static boolean dug(MinecraftServer server) { return RebornData.get(server).flag(DUG); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!Reborn.from(server, Beat.DONE) || dug(server)) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || FirstTown.bell(world) == null) return;
        CrashGeometry.Place place = place(server);
        if (place == null) { look(world); return; }
        if (server.getTickCount() % 20 != 3) return;
        if (Reborn.at(server, Beat.DONE) && near(world, place, UNSEEN)) return;
        hold(world, place);
        if (loaded(world, place)) open(world, place);
    }
    /** What has been looked at is forgotten: a test moves the town. */
    static void forget() {
        if (search != null) search.stopping = true;
        search = null; looking = null; fits = null; again = 0; refused = false;
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { forget(); }

    /** The ground it takes up, dug yet or not (its heights mean nothing), or null before the light has chosen any. */
    public static @Nullable BoundingBox ground(ServerLevel world) {
        CrashGeometry.Place place = NewWorld.WORLD.equals(world.dimension()) ? place(world.getServer()) : null;
        return place == null ? null : box(place);
    }
    /** Whether the way the light came down, dug yet or not, is within {@code r} blocks of {@code at}: no build from the old world comes down on it. */
    public static boolean near(ServerLevel world, BlockPos at, int r) {
        BoundingBox box = ground(world);
        return box != null && Math.hypot(at.getX() - Mth.clamp(at.getX(), box.minX(), box.maxX()), at.getZ() - Mth.clamp(at.getZ(), box.minZ(), box.maxZ())) < r;
    }
    private static boolean near(ServerLevel world, CrashGeometry.Place place, double within) {
        for (ServerPlayer p : world.players()) {
            double[] at = place.of(p.getX(), p.getZ());
            if (Math.hypot(Math.max(0, Math.max(-BEYOND - at[0], at[0] - REACH)), Math.max(0, Math.abs(at[1]) - ASIDE)) < within) return true;
        }
        return false;
    }
    private static void hold(ServerLevel world, CrashGeometry.Place place) { hold(world, place, KEY); }
    /** Keeps all of it loaded, under {@code key}, however far everybody is. */
    static void hold(ServerLevel world, CrashGeometry.Place place, String key) {
        VillageTickets.hold(world, BlockPos.containing(place.at((REACH - BEYOND) / 2.0, 0)), key, 7);
    }
    private static List<ChunkPos> chunks(CrashGeometry.Place place) {
        BoundingBox box = box(place);
        return ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
    }
    private static boolean loaded(ServerLevel world, CrashGeometry.Place place) { return chunks(place).stream().allMatch(c -> VillageTickets.there(world, c.x, c.z)); }
    /** Everything it takes up, as far as anything of it is dug, burnt or cut. */
    static BoundingBox box(CrashGeometry.Place place) {
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
        for (int along : new int[] {-BEYOND, REACH}) for (int across : new int[] {-ASIDE, ASIDE}) {
            Vec3 at = place.at(along, across);
            x0 = Math.min(x0, at.x); x1 = Math.max(x1, at.x); z0 = Math.min(z0, at.z); z1 = Math.max(z1, at.z);
        }
        return new BoundingBox(Mth.floor(x0), 0, Mth.floor(z0), Mth.floor(x1), 0, Mth.floor(z1));
    }

    /** Dug if it is ready to be, or another place chosen if somebody has built there since; whichever it was, nothing is held any more. */
    private static void open(ServerLevel world, CrashGeometry.Place place) {
        if (chunks(place).stream().anyMatch(c -> PlayerBuilt.touched(world.getChunk(c.x, c.z))) || lived(PlayerHomes.round(world, box(place), PlayerHomes.FAR), place)) {
            HeroesEvolved.LOGGER.info("Somebody has built or lives where the light was to come down, at {}: looking for another place", place.crater().toShortString());
            RebornData.get(world.getServer()).crash = null;
            if (fits != null) { fits.removeIf(f -> f.place.crater().closerThan(place.crater(), 100)); refused = true; }
            // (It was chosen before the server was last stopped: looked for again, and not there.)
            else search = new Search(world, place.crater());
        } else {
            dig(world, place);
            RebornData.get(world.getServer()).flag(DUG, true);
        }
        RebornData.get(world.getServer()).setDirty();
        VillageTickets.release(KEY);
    }

    static String describe(MinecraftServer server) {
        CrashGeometry.Place place = place(server);
        return place == null ? "no wood is chosen for it yet" : (dug(server) ? "it is at " : "it is to be at ") + place.crater().toShortString();
    }

    /** All of it at once, chunks and all: for the console, tests and pictures. Null if there is no town to be near. */
    static CrashGeometry.@Nullable Place now(ServerLevel world) {
        MinecraftServer server = world.getServer();
        if (FirstTown.bell(world) == null) return null;
        for (int i = 0; i < 8 && !dug(server); i++) {
            while (place(server) == null) {
                if (!look(world) && looking == null) return null;
                if (looking != null) looking.join();
            }
            CrashGeometry.Place place = place(server);
            for (ChunkPos c : chunks(place)) world.getChunk(c.x, c.z);
            open(world, place);
        }
        return place(server);
    }

    // ------------------------------------------------------------------
    // Finding it
    // ------------------------------------------------------------------

    /**
     * Gets on with looking, away from the server's thread: the lie of the land is asked of the generator, and a thousand places take a
     * minute. True once one is chosen; false with nothing being looked for any more if there is nowhere.
     */
    private static boolean look(ServerLevel world) {
        if (fits == null) {
            if (looking == null) {
                if (search == null) search = new Search(world, null);
                looking = CompletableFuture.supplyAsync(search::run, BuildWork.AWAY);
            }
            if (!looking.isDone()) return false;
            try { fits = new ArrayList<>(looking.join()); }
            catch (RuntimeException e) { HeroesEvolved.LOGGER.error("Looking for where the light of Chapter Two comes down failed", e); fits = new ArrayList<>(); }
            looking = null;
            if (fits.isEmpty()) HeroesEvolved.LOGGER.warn("No ground for the light of Chapter Two anywhere round the first town");
        }
        // (A build has come down there meanwhile, or is about to.)
        boolean any = !fits.isEmpty();
        while (!fits.isEmpty() && (BuildGround.taken(new ChunkPos(fits.getFirst().place.crater())) || BuildFalls.near(world, box(fits.getFirst().place), 8)
                || lived(PlayerHomes.round(world, box(fits.getFirst().place), PlayerHomes.FAR), fits.getFirst().place))) fits.removeFirst();
        if (fits.isEmpty()) {
            // (Everywhere is somebody's, or by somebody's door: other places, nearer if it must be, and the story goes on.)
            if (again > 0 ? again >= AGAIN : !any && !refused && (search == null || search.homes.homes().isEmpty())) return false;
            again++;
            refused = false;
            fits = null;
            search = new Search(world, null);
            return look(world);
        }
        CrashGeometry.Place found = fits.getFirst().place;
        RebornData data = RebornData.get(world.getServer());
        data.crash = found;
        data.setDirty();
        HeroesEvolved.LOGGER.info("The light of Chapter Two comes down at {}, going {}", found.crater().toShortString(), Math.round(found.yaw()));
        return true;
    }

    /** Whether somebody's home is near what {@code place} takes up. */
    private static boolean lived(PlayerHomes.Near homes, CrashGeometry.Place place) {
        BoundingBox box = box(place);
        return homes.beside(box.minX(), box.minZ(), box.maxX(), box.maxZ(), again < NEARER ? PlayerHomes.FAR : PlayerHomes.BESIDE);
    }

    /** One look round a world's first town, on a thread of its own: all it needs of the world is taken down beforehand, or may be asked by any thread. */
    private static final class Search {
        /** {@code wood}: how much of the land it takes up is a wood, 0 to 1. */
        private record Fit(CrashGeometry.Place place, double wood, double worth) {}
        private final ServerLevel world;
        private final BlockPos bell;
        private final RandomSource random;
        private final List<AABB> dungeons;
        private final @Nullable Vec3 noonday;
        private final FirstTown.@Nullable Stands town;
        private final PlayerHomes.Near homes;
        private final @Nullable BlockPos but;
        private final int sea;
        private final List<Fit> fits = new ArrayList<>();
        private int wide = MOST;
        volatile boolean stopping;

        /** {@code but}: not within a hundred blocks of there. */
        Search(ServerLevel world, @Nullable BlockPos but) {
            this.world = world;
            this.but = but;
            bell = FirstTown.bell(world);
            random = RandomSource.create(world.getSeed() * 31 + 0xC1A12EL + again);
            dungeons = List.copyOf(Dungeons.places(world));
            town = FirstTown.stands(world);
            homes = PlayerHomes.round(world, new BoundingBox(bell).inflatedBy(FURTHEST * 4 + REACH), PlayerHomes.FAR);
            sea = world.getSeaLevel();
            var site = Noonday.site(world.getServer());
            noonday = site == null ? null : NoonGeometry.tower(site);
        }

        /** The best places, best first; none if there is nowhere. */
        List<Fit> run() {
            for (; wide <= FURTHEST * 4 && !stopping; wide += STEP) {
                // (As many to the acre each time.)
                int looks = Math.min(6, wide * wide / (MOST * MOST)) * LOOKS;
                for (int i = 0; i < looks && !stopping; i++) one();
                fits.sort(Comparator.comparingDouble(Fit::worth).reversed());
                // (She came down in a wood, if there is one anywhere near: a town on open grass has to look further for it. On an island,
                // or in a desert of cliffs, further still, and in the end anywhere that is dry.)
                if (!fits.isEmpty() && (fits.getFirst().wood >= .8 || wide >= FURTHEST)) break;
            }
            return fits;
        }

        /** The ground at a column, or the lowest there is if it is wet or no higher than the sea. (Asked once: it is what takes the time.) */
        private int dry(int x, int z) {
            var chunks = world.getChunkSource();
            int top = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, world, chunks.randomState());
            return top > sea + 1 ? top : Integer.MIN_VALUE;
        }

        private void one() {
            double a = random.nextDouble() * Math.PI * 2, d = Mth.lerp(Math.sqrt(random.nextDouble()), LEAST, wide);
            int x = Mth.floor(bell.getX() + Math.cos(a) * d), z = Mth.floor(bell.getZ() + Math.sin(a) * d);
            // Away from the town, a little to one side.
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a))) + (random.nextFloat() - .5F) * 70);
            CrashGeometry.Place at = new CrashGeometry.Place(new BlockPos(x, 0, z), yaw);
            // How much of a wood it is: asked first, being cheap.
            int wood = 0, asked = 0;
            for (int along = -12; along <= REACH; along += 18) for (int across = -12; across <= 12; across += 12) {
                Vec3 p = at.at(along, across);
                Chart.Land land = LandSurvey.at(world, Mth.floor(p.x), Mth.floor(p.z));
                if (land == Chart.Land.DEEP || land == Chart.Land.SEA || land == Chart.Land.SHORE) return;
                asked++;
                if (land == Chart.Land.WOOD) wood++;
            }
            // (The crater most of all: whoever is behind a tree has to have one.)
            double share = wood / (double) asked * (LandSurvey.at(world, x, z) == Chart.Land.WOOD ? 1 : .4), worth = 4 * share + (d < MOST ? 1 : 0);
            // (Nothing to be gained by looking closer at a place worse than several there are.)
            if (fits.stream().filter(f -> f.worth > worth).count() >= 6) return;
            BlockPos start = BlockPos.containing(at.at(REACH, 0));
            if (but != null && but.closerThan(at.crater().atY(but.getY()), 100) || lived(homes, at)) return;
            for (BlockPos p : new BlockPos[] {at.crater(), BlockPos.containing(at.at(REACH / 2.0, 0)), start}) {
                if (town != null && town.near(p.atY(bell.getY()), CLEAR_TOWN) || BuildGround.taken(new ChunkPos(p))) return;
                if (noonday != null && Math.hypot(p.getX() - noonday.x, p.getZ() - noonday.z) < CLEAR_NOONDAY) return;
                for (AABB box : dungeons) if (KeepOut.off(box, new Vec3(p.getX(), box.minY, p.getZ()), 1, 1) < CLEAR_SHIP) return;
            }
            // The lie of the land: no cliff along it, and level round the crater.
            int ground = dry(x, z), before = ground, rough = 0;
            if (ground == Integer.MIN_VALUE || !LandingSpots.land(world, x, ground, z)) return;
            for (int along = -14; along <= REACH; along += 11) {
                Vec3 p = at.at(along, 0);
                int px = Mth.floor(p.x), pz = Mth.floor(p.z), h = dry(px, pz);
                if (h == Integer.MIN_VALUE || along > -14 && Math.abs(h - before) > 4 || Math.abs(h - ground) > (along <= 12 ? 3 : 4 + along / 9)) return;
                rough += Math.abs(h - ground);
                before = h;
            }
            for (int across : new int[] {-13, 13}) for (int along : new int[] {-6, 20, 48}) {
                Vec3 p = at.at(along, across);
                int px = Mth.floor(p.x), pz = Mth.floor(p.z), h = dry(px, pz);
                if (h == Integer.MIN_VALUE || Math.abs(h - ground) > (along <= 12 ? 4 : 7)) return;
                rough += Math.abs(h - ground);
            }
            // (Last, being slow: no water under it that the first look took for ground, and no other town and none of the Bureau's places may be begun here.)
            if (LandingSpots.water(world, x, z) || LandingSpots.places(world, x, z, 2) || LandingSpots.places(world, start.getX(), start.getZ(), 1)) return;
            fits.add(new Fit(new CrashGeometry.Place(new BlockPos(x, ground - 1, z), yaw), share, worth - rough * .04));
        }
    }

    // ------------------------------------------------------------------
    // Ploughing it up
    // ------------------------------------------------------------------

    /** One column of the land it takes up: where it is in the drawing, and whether it may be changed. */
    private record Column(int x, int z, double along, double across) {
        double off() { return Math.hypot(along, across); }
    }

    /** The whole of it: the trees first, then the ground, then what burnt. Its chunks are loaded. */
    static void dig(ServerLevel world, CrashGeometry.Place place) {
        RandomSource random = RandomSource.create(place.crater().asLong());
        BoundingBox box = box(place);
        List<Column> columns = new ArrayList<>();
        for (int x = box.minX(); x <= box.maxX(); x++) for (int z = box.minZ(); z <= box.maxZ(); z++) {
            double[] at = place.of(x + .5, z + .5);
            if (at[0] >= -BEYOND && at[0] <= REACH && Math.abs(at[1]) <= ASIDE) columns.add(new Column(x, z, at[0], at[1]));
        }
        List<BlockPos> snags = new ArrayList<>();
        for (Column c : columns) if (c.off() < CrashGeometry.BARE + 3 || c.along >= -4 && c.along <= CrashGeometry.LENGTH + 2 && Math.abs(c.across) < CrashGeometry.BLACK + 1 || clear(new double[] {c.along, c.across})) cut(world, c.x, c.z);
        for (Column c : columns) tree(world, c, snags, random);
        for (Column c : columns) if (c.along > CrashGeometry.LENGTH - 4 && Math.abs(c.across) < 5 + random.nextFloat() * 1.6) shear(world, c);
        for (Column c : columns) ground(world, c);
        for (int pass = 0; pass < 2; pass++) for (Column c : columns) if (CrashGeometry.bank(c.along, c.across) > 0) settle(world, c);
        plant(world, place, snags, random);
        room(world, place);
    }

    /**
     * Takes what isn't a tree and stands as high as one off a column: bamboo, cane, and a giant mushroom, all of it. A jungle's bamboo was taken for
     * the ground, seventeen blocks up: whoever came for Claire stood on top of it, she never heard them, and the story stopped there (December 2026).
     */
    static void cut(ServerLevel world, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        for (int floor = floor(world, x, z); p.getY() >= floor; p.move(Direction.DOWN)) {
            BlockState s = world.getBlockState(p);
            if (!BuildGround.stalk(s) || PlayerBuilt.is(world, p)) continue;
            if (!(s.getBlock() instanceof HugeMushroomBlock)) { world.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); continue; }
            ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(p.immutable()));
            for (int taken = 0; !next.isEmpty() && taken < 400; ) {
                BlockPos at = next.poll();
                if (!(world.getBlockState(at).getBlock() instanceof HugeMushroomBlock) || PlayerBuilt.is(world, at)) continue;
                world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                taken++;
                for (BlockPos by : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) next.add(by.immutable());
            }
        }
    }

    /** Whether a tree there is in her way, black, singed, or none of it. */
    private static void tree(ServerLevel world, Column c, List<BlockPos> snags, RandomSource random) {
        BlockPos foot = Timber.foot(world, c.x, c.z, world.getMaxBuildHeight());
        if (foot == null || !(world.getBlockState(foot.above()).is(BlockTags.LOGS))) return;
        double off = c.off(), wide = CrashGeometry.wide(c.along), beside = Math.abs(c.across);
        boolean along = c.along >= 0 && c.along <= CrashGeometry.LENGTH;
        // (And none where the story stands somebody.)
        boolean gone = off < CrashGeometry.CRATER + 2.5 || clear(new double[] {c.along, c.across}) || along && beside < Math.max(2.8, wide + 1.2);
        boolean black = off < CrashGeometry.BARE || along && beside < CrashGeometry.BLACK;
        boolean singed = off < CrashGeometry.BARE + 5 || c.along >= -4 && c.along <= CrashGeometry.LENGTH + 6 && beside < CrashGeometry.SINGED;
        if (!singed && !gone) return;
        Timber.Tree tree = Timber.tree(world, foot);
        if (tree.crown().isEmpty() || tree.height() < 3) return;
        if (!gone && !black) {
            // Singed: thinned on the side it went by, some of it brown.
            for (BlockPos leaf : tree.crown()) if (random.nextFloat() < .55F) world.setBlock(leaf, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        List<BlockPos> all = tree.all();
        for (BlockPos leaf : tree.crown()) world.setBlock(leaf, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (BlockPos log : tree.wood()) world.setBlock(log, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Timber.loose(world, all, BoundingBox.encapsulatingPositions(all).orElseThrow().inflatedBy(Timber.LOOSE));
        // What stood closest went down flat with her; what stood further is a black pole.
        if (!gone && snags.stream().noneMatch(s -> s.closerThan(foot, 3))) snag(world, foot, Math.min(tree.height() - 1, 3 + random.nextInt(4)), snags, random);
    }

    /** The tops off everything over the way she came down. */
    private static void shear(ServerLevel world, Column c) {
        int top = world.getHeight(Heightmap.Types.MOTION_BLOCKING, c.x, c.z), floor = floor(world, c.x, c.z);
        int from = floor + Mth.ceil(CrashGeometry.over(c.along));
        List<BlockPos> cut = new ArrayList<>();
        for (int y = top; y >= from; y--) {
            BlockPos at = new BlockPos(c.x, y, c.z);
            BlockState s = world.getBlockState(at);
            if (!(s.is(BlockTags.LOGS) || Timber.grown(s) || BuildGround.stalk(s) || s.is(Blocks.VINE) || s.is(Blocks.SNOW)) || PlayerBuilt.is(world, at)) continue;
            world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            cut.add(at);
        }
        if (!cut.isEmpty()) Timber.loose(world, cut, BoundingBox.encapsulatingPositions(cut).orElseThrow().inflatedBy(Timber.LOOSE + 2));
    }

    /** The first free block over the ground at a column, whatever grows or lies there. */
    static int floor(ServerLevel world, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > world.getMinBuildHeight()) {
            BlockState s = world.getBlockState(p);
            if (!(s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.canBeReplaced() || s.is(Blocks.BLACKSTONE_WALL) || Scorch.burnable(s) || BuildGround.stalk(s))) break;
            p.move(Direction.DOWN);
        }
        return p.getY() + 1;
    }

    /** One column of the ground: dug, heaped, or burnt. */
    private static void ground(ServerLevel world, Column c) {
        double off = c.off(), depth = CrashGeometry.depth(c.along, c.across), bank = CrashGeometry.bank(c.along, c.across);
        // (What lies where goes by patches a few blocks across, never block by block: that is a chequered floor.)
        float patch = patch(c.x, c.z, 4.6, 1), fine = patch(c.x, c.z, 2.5, 2);
        boolean along = c.along >= -4 && c.along <= CrashGeometry.LENGTH + 2;
        double burnt = Math.min(off / (CrashGeometry.BARE + 3), along ? Math.abs(c.across) / (CrashGeometry.BLACK + 1) : 9) + (patch - .5) * .7;
        if (burnt > 1 && depth <= 0 && bank <= 0) return;
        int y = floor(world, c.x, c.z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(c.x, y, c.z);
        // What grew there.
        for (int up = 2; up >= 0; up--) { p.setY(y + up); if (!world.getBlockState(p).isAir() && !world.getBlockState(p).is(BlockTags.LOGS) && !world.getBlockState(p).is(Blocks.BLACKSTONE_WALL) && !PlayerBuilt.is(world, p)) world.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); }

        int down = (int) Math.round(depth + (fine - .5) * Math.min(1, depth));
        for (int i = 1; i <= down; i++) {
            p.setY(y - i);
            BlockState s = world.getBlockState(p);
            if (!s.getFluidState().isEmpty() || s.getDestroySpeed(world, p) < 0 || PlayerBuilt.is(world, p)) { down = i - 1; break; }
            world.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        p.setY(y - down - 1);
        BlockState under = world.getBlockState(p);
        if (!under.getFluidState().isEmpty() || under.getDestroySpeed(world, p) < 0 || PlayerBuilt.is(world, p) || under.isAir()) return;
        world.setBlock(p, depth > .3 ? hot(c, patch, fine) : bank > 0 ? heaped(patch, fine) : scorched(burnt, under, fine), Block.UPDATE_ALL);
        // Under what is dug nothing hangs: loose sand or a hole is filled with what fell in.
        if (down > 0 && world.getBlockState(p.below()).isAir()) world.setBlock(p.immutable().below(), Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_ALL);
        int up = down > 0 ? 0 : (int) Math.round(bank + (patch - .5) * 1.5 + (fine - .5) * .6);
        for (int i = 0; i < Math.min(3, up); i++) world.setBlock(p.setY(y + i), heaped(patch, fine), Block.UPDATE_ALL);
    }
    /** What was thrown up doesn't stand in pillars: no column of a heap is higher than everything beside it. */
    private static void settle(ServerLevel world, Column c) {
        int y = floor(world, c.x, c.z), beside = Integer.MIN_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) beside = Math.max(beside, floor(world, c.x + d.getStepX(), c.z + d.getStepZ()));
        for (int top = y - 1; top >= beside; top--) {
            BlockPos at = new BlockPos(c.x, top, c.z);
            if (PlayerBuilt.is(world, at) || !(world.getBlockState(at).is(BlockTags.DIRT) || world.getBlockState(at).is(Blocks.COBBLED_DEEPSLATE))) return;
            world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
    /** The floor of what she dug: baked black where it was hottest, glowing along a few cracks, raw earth up its sides. */
    private static BlockState hot(Column c, float patch, float fine) {
        double off = c.off(), near = Mth.clamp(1 - c.along / CrashGeometry.LENGTH, 0, 1), crack = Math.abs(patch(c.x, c.z, 3.3, 3) - .5);
        boolean crater = off < CrashGeometry.CRATER;
        double out = (crater ? off / CrashGeometry.CRATER : .25 + .75 * Math.abs(c.across) / Math.max(1, CrashGeometry.wide(c.along)) + .35 * (1 - near)) + (patch - .5) * .5;
        if (crack < (crater ? .03 : .014 * near) && out < .85) return Blocks.MAGMA_BLOCK.defaultBlockState();
        if (out < .38) return (fine < .5 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE).defaultBlockState();
        if (out < .62) return (fine < .62 ? Blocks.BLACKSTONE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
        return (fine < .66 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState();
    }
    private static BlockState heaped(float patch, float fine) {
        return (fine > .74 ? Blocks.COBBLED_DEEPSLATE : patch < .56 ? Blocks.COARSE_DIRT : patch < .72 ? Blocks.DIRT : Blocks.ROOTED_DIRT).defaultBlockState();
    }
    /** Burnt ground: {@code k} is 0 in the middle of it and 1 where it ends. */
    private static BlockState scorched(double k, BlockState was, float fine) {
        if (was.is(BlockTags.SAND)) return k < .6 ? Blocks.GRAVEL.defaultBlockState() : was;
        if (!was.is(BlockTags.DIRT) && !was.is(Blocks.SNOW_BLOCK)) return was;
        return (k < .5 && fine < .5 ? Blocks.BLACK_CONCRETE_POWDER : k < .78 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState();
    }
    /** Smooth patches about {@code wide} blocks across, 0 to 1 and mostly near a half; always the same at the same place. */
    private static float patch(int x, int z, double wide, int which) {
        double u = x / wide, v = z / wide;
        int i = Mth.floor(u), j = Mth.floor(v);
        return (float) Mth.lerp2(Mth.smoothstep(u - i), Mth.smoothstep(v - j), corner(i, j, which), corner(i + 1, j, which), corner(i, j + 1, which), corner(i + 1, j + 1, which));
    }
    @SuppressWarnings("deprecation")
    private static double corner(int i, int j, int which) { return (Mth.getSeed(i, which * 97, j) >> 8 & 0xFFFF) / 65_535.0; }

    // ------------------------------------------------------------------
    // Black trees
    // ------------------------------------------------------------------

    /** What is left of a tree: a black pole, thinner at the top. */
    private static void snag(ServerLevel world, BlockPos foot, int height, List<BlockPos> snags, RandomSource random) {
        for (int i = 0; i < height; i++) {
            BlockPos at = foot.above(i);
            if (!world.getBlockState(at).canBeReplaced()) break;
            world.setBlock(at, i == height - 1 && height > 2 ? Blocks.BLACKSTONE_WALL.defaultBlockState() : charred(random), Block.UPDATE_ALL);
        }
        snags.add(foot);
    }
    private static BlockState charred(RandomSource random) {
        return random.nextFloat() < .6F ? Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y) : Blocks.BLACKSTONE.defaultBlockState();
    }

    /** Black poles where no tree stood near enough to be one, so it reads as a burnt wood everywhere; and the trunk she is behind. */
    private static void plant(ServerLevel world, CrashGeometry.Place place, List<BlockPos> snags, RandomSource random) {
        List<double[]> spots = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) for (double along = 9; along < CrashGeometry.LENGTH; along += 5.5 + random.nextFloat() * 2.5) spots.add(new double[] {along, side * (5.4 + random.nextFloat() * 4.6)});
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * (.32 + 1.36 * i / 8), r = 10 + random.nextFloat() * 3.4;
            spots.add(new double[] {Math.cos(a) * r, Math.sin(a) * r});
        }
        for (double[] spot : spots) {
            if (clear(spot)) continue;
            Vec3 at = place.at(spot);
            int x = Mth.floor(at.x), z = Mth.floor(at.z);
            BlockPos foot = new BlockPos(x, floor(world, x, z), z);
            if (snags.stream().anyMatch(s -> Math.hypot(s.getX() - x, s.getZ() - z) < 4.5) || !world.getBlockState(foot.below()).isFaceSturdy(world, foot.below(), Direction.UP)) continue;
            snag(world, foot, 3 + random.nextInt(4), snags, random);
            // One in three brought its neighbour down: a trunk lying at its foot.
            if (random.nextInt(3) == 0) lie(world, place, foot, spot[1] > 0 ? 1 : -1, 3 + random.nextInt(3));
        }
        // Hers: two blocks thick, and taller than any of them.
        Vec3 hers = place.at(CrashGeometry.TREE);
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
            int x = Mth.floor(hers.x - .5) + dx, z = Mth.floor(hers.z - .5) + dz, y = floor(world, x, z), height = 7 + random.nextInt(3);
            for (int i = 0; i < height; i++) {
                BlockPos at = new BlockPos(x, y + i, z);
                if (world.getBlockState(at).canBeReplaced() || world.getBlockState(at).is(BlockTags.LOGS)) world.setBlock(at, charred(random), Block.UPDATE_ALL);
            }
        }
    }
    /** A burnt trunk on the ground, away from the furrow. */
    private static void lie(ServerLevel world, CrashGeometry.Place place, BlockPos foot, int side, int length) {
        Vec3 out = place.at(0, side).subtract(place.at(0, 0));
        Direction way = Direction.getNearest(out.x, 0, out.z);
        for (int i = 1; i <= length; i++) {
            BlockPos column = foot.relative(way, i), at = column.atY(floor(world, column.getX(), column.getZ()));
            double[] where = place.of(at.getX() + .5, at.getZ() + .5);
            if (Math.abs(at.getY() - foot.getY()) > 1 || clear(where) || !world.getBlockState(at).canBeReplaced()) return;
            world.setBlock(at, Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis()), Block.UPDATE_ALL);
        }
    }

    /** Whether somebody of the story stands so near to it that it is to be left open. */
    private static boolean clear(double[] spot) {
        for (double[][] all : new double[][][] {CrashGeometry.LISTEN, CrashGeometry.STAND, {CrashGeometry.BEHIND, CrashGeometry.OUT, CrashGeometry.SEAM}})
            for (double[] s : all) if (Math.hypot(s[0] - spot[0], s[1] - spot[1]) < 2.4) return true;
        return Math.hypot(CrashGeometry.TREE[0] - spot[0], CrashGeometry.TREE[1] - spot[1]) < 3;
    }
    /** Air to stand in, and no hot ground, wherever the story puts somebody. */
    private static void room(ServerLevel world, CrashGeometry.Place place) {
        for (double[][] all : new double[][][] {CrashGeometry.LISTEN, CrashGeometry.STAND, {CrashGeometry.BEHIND, CrashGeometry.OUT, CrashGeometry.SEAM}})
            for (double[] s : all) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                Vec3 at = place.at(s);
                int x = Mth.floor(at.x) + dx, z = Mth.floor(at.z) + dz, y = floor(world, x, z);
                BlockPos under = new BlockPos(x, y - 1, z);
                if (world.getBlockState(under).is(Blocks.MAGMA_BLOCK)) world.setBlock(under, Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_ALL);
                for (int i = 0; i < 4; i++) {
                    BlockPos p = new BlockPos(x, y + i, z);
                    BlockState there = world.getBlockState(p);
                    if ((Timber.grown(there) || there.is(BlockTags.LOGS) || Scorch.burnable(there)) && !PlayerBuilt.is(world, p)) world.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
    }
    /** The ground to stand on at a place of the drawing, as it lies now. */
    static Vec3 stand(ServerLevel world, CrashGeometry.Place place, double[] spot) {
        Vec3 at = place.at(spot);
        int x = Mth.floor(at.x), z = Mth.floor(at.z);
        // (Not on top of what is left of a tree.)
        return new Vec3(x + .5, floor(world, x, z), z + .5);
    }
}
