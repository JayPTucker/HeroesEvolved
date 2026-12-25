package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.town.TownStructure;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ground a build comes down on in the new world (docs/falling-builds.md): where there is enough of it, open, dry and level,
 * clear of towns, relay stations, Noonday and other builds ({@link #find}: asked of the generator, off the server's thread, for
 * a castle takes a hundred heights to look over); whether anybody has touched it since ({@link #untouched}); and, under a great
 * build, brought into the shape of the land it stood on ({@link #shape}).
 * <p>
 * A town or a relay station may stand every few hundred blocks, so there is no ground for a great build that none ever could:
 * it goes where none does yet, and none is made there after it ({@link Claim}).
 */
public final class BuildGround {
    /** How many places are looked at before it waits and tries again, and from which one on it needn't be dry land (an island has little). */
    static final int TRIES = 160, ANYWHERE = 100;
    /** How many are looked at for a great one before the best of them is taken, unless one is as good as anybody could want. */
    private static final int LOOKS = 40;
    private static final double GOOD = .7;
    /** How far there is at least between it and what it must keep clear of. */
    static final int BESIDE = 8;
    /** The furthest the ground is filled up under one column. */
    private static final int DEEPEST = 56;

    /** Somewhere to come down, its height the generator's, and which try it was. */
    record Found(BlockPos at, int tries) {}
    /** Ground another one is to come down on. */
    record Taken(double x, double z, int round) {}

    private BuildGround() {}

    /**
     * The next place for a build {@code across} blocks wide whose wreck lies up to {@code round} from its middle, {@code near} to
     * {@code far} from {@code from} (further the longer it looks), after {@code tries} that were no good; null if none is left.
     */
    static @Nullable Found find(ServerLevel level, Vec3 from, int near, int far, int across, int round, List<Taken> taken, FirstTown.@Nullable Stands town, long seed, int tries) {
        RandomSource random = RandomSource.create(seed + tries);
        if (across > BuildCopy.GREAT) return wide(level, from, near, far, across, round, taken, town, random, tries);
        while (++tries <= TRIES) {
            double a = random.nextDouble() * Math.PI * 2, d = near + random.nextDouble() * (far - near + tries * 2);
            int x = Mth.floor(from.x + Math.cos(a) * d), z = Mth.floor(from.z + Math.sin(a) * d);
            if (takes(taken, town, x, z, round)) continue;
            int y = LandingSpots.height(level, x, z);
            if (tries < ANYWHERE && !LandingSpots.land(level, x, y, z)) continue;
            if (!level(level, x, y, z, across, tries)) continue;
            // (One that reaches no further than what a meteor throws about is clear when a person would be.)
            if (LandingSpots.places(level, x, z, Math.max(0, round - 40 + 15 >> 4))) continue;
            return new Found(new BlockPos(x, y, z), tries);
        }
        return null;
    }

    private static boolean takes(List<Taken> taken, FirstTown.@Nullable Stands town, int x, int z, int round) {
        return taken.stream().anyMatch(t -> Math.hypot(x - t.x, z - t.z) < round + t.round + BESIDE) || town != null && town.near(new BlockPos(x, 0, z), round);
    }

    /** Level enough for a house. */
    private static boolean level(ServerLevel level, int x, int y, int z, int across, int tries) {
        int r = Math.max(6, across / 3), low = y, high = y;
        for (int[] o : new int[][]{{r, 0}, {-r, 0}, {0, r}, {0, -r}}) { int h = LandingSpots.height(level, x + o[0], z + o[1]); low = Math.min(low, h); high = Math.max(high, h); }
        return high - low <= 3 + tries / 12;
    }

    /**
     * For something as wide as a street or more there is seldom ground that is level all over, and a height is dear to ask of the
     * generator (over a millisecond): the best of {@link #LOOKS} places, dry before level before near, their heights shared.
     * What isn't level is made to fit ({@link #shape}).
     */
    private static @Nullable Found wide(ServerLevel level, Vec3 from, int near, int far, int across, int round, List<Taken> taken, FirstTown.@Nullable Stands town, RandomSource random, int tries) {
        int step = Math.clamp(across / 8, 14, 32), n = Math.max(2, across / 2 / step), sea = level.getSeaLevel() + 1;
        Long2IntOpenHashMap known = new Long2IntOpenHashMap();
        int[] heights = new int[(2 * n + 1) * (2 * n + 1)];
        Found best = null;
        double worst = Double.MAX_VALUE;
        for (int look = 0; tries < TRIES && (look < LOOKS || best == null); look++) {
            tries++;
            double a = random.nextDouble() * Math.PI * 2, off = random.nextDouble() * (far - near + tries * 4), bad = off / (across + 250);
            int gx = Math.round((float) (from.x + Math.cos(a) * (near + off)) / step), gz = Math.round((float) (from.z + Math.sin(a) * (near + off)) / step), x = gx * step, z = gz * step;
            // (And clear of where everybody lands, round the first town.)
            if (bad >= worst || Math.hypot(x - from.x, z - from.z) < near || takes(taken, town, x, z, round) || town != null && town.near(new BlockPos(x, 0, z), round + NewWorldGeometry.TOWN_MOST)) continue;
            // (Its corners and edges first: most places are given up on there.)
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, k = 0, sunk = 0;
            for (int dx = -n; dx <= n; dx += n) for (int dz = -n; dz <= n; dz += n) {
                int h = height(level, known, gx + dx, gz + dz, step);
                low = Math.min(low, h);
                high = Math.max(high, h);
                if (h <= sea) sunk++;
            }
            if (bad + Math.max(0, high - low - 40) / 40.0 + (sunk > 5 ? 2 : 0) >= worst) continue;
            sunk = 0;
            for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) if ((heights[k++] = height(level, known, gx + dx, gz + dz, step)) <= sea) sunk++;
            Arrays.sort(heights);
            bad += (heights[k * 9 / 10] - heights[k / 10]) / (8 + across * .04) + 5.0 * sunk / k;
            // (Rather where nothing would have to give way to it.)
            if (bad < worst) bad += .3 * places(level, x, z, round).size();
            if (bad >= worst) continue;
            worst = bad;
            best = new Found(new BlockPos(x, heights[k / 2], z), tries);
            if (bad < GOOD) break;
        }
        // (If somebody turns out to have been there, the next look is at other places.)
        return best == null ? null : new Found(best.at, tries);
    }

    private static int height(ServerLevel level, Long2IntOpenHashMap known, int gx, int gz, int step) {
        return known.computeIfAbsent(BlockPos.asLong(gx, 0, gz), c -> LandingSpots.height(level, gx * step, gz * step));
    }

    /** How far a town, or a relay station or Noonday, reaches from the middle of the chunk it is begun in, at most. */
    private static final int TOWN = 132, OUTPOST = 72;

    /** Where a town or one of the Bureau's places would be begun that could reach within {@code round} of {@code x, z}. */
    private static List<ChunkPos> places(ServerLevel level, int x, int z, int round) {
        List<ChunkPos> out = new ArrayList<>();
        var state = level.getChunkSource().getGeneratorState();
        for (Holder<StructureSet> set : only(level)) {
            int reach = round + (set.value().structures().stream().anyMatch(e -> e.structure().value() instanceof TownStructure) ? TOWN : OUTPOST);
            for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++) for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++)
                if (Math.hypot(cx * 16 + 8 - x, cz * 16 + 8 - z) < reach && set.value().placement().isStructureChunk(state, cx, cz)) out.add(new ChunkPos(cx, cz));
        }
        return out;
    }

    private static Iterable<Holder<StructureSet>> only(ServerLevel level) { return level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getTagOrEmpty(NewWorld.ONLY_HERE); }

    /** Where nothing is to be begun just now, for the threads that make the world. */
    private static final Set<Taken> CLAIMED = ConcurrentHashMap.newKeySet();
    /** Whether {@code chunk} is where a great build is about to come down: no town, relay station or Noonday is begun there. */
    public static boolean taken(ChunkPos chunk) {
        if (CLAIMED.isEmpty()) return false;
        for (Taken t : CLAIMED) if (Math.hypot(chunk.getMiddleBlockX() - t.x, chunk.getMiddleBlockZ() - t.z) < t.round) return true;
        return false;
    }

    /**
     * Makes sure no town or place of the Bureau's ever stands within {@code round} of {@code at}: whichever might be begun there
     * and hasn't been yet is asked for now, and refused, and a chunk is asked only once. (Nobody waits for the answers: with the
     * world being made all round, they took a second.)
     */
    static final class Claim {
        private static final TicketType<ChunkPos> CLAIM = TicketType.create(HeroesEvolved.MOD_ID + ":build_claim", Comparator.comparingLong(ChunkPos::toLong));
        private static final int LEVEL = ChunkLevel.byStatus(FullChunkStatus.FULL) - ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS);

        final BlockPos at;
        private final ServerLevel level;
        private final int round;
        private final Taken around;
        private final List<ChunkPos> places;
        private final List<CompletableFuture<ChunkResult<ChunkAccess>>> asked = new ArrayList<>();
        private boolean let;

        Claim(ServerLevel level, BlockPos at, int round) {
            this.level = level; this.at = at; this.round = round;
            CLAIMED.add(around = new Taken(at.getX(), at.getZ(), round + TOWN + 16));
            places = places(level, at.getX(), at.getZ(), round);
            for (ChunkPos c : places) { level.getChunkSource().addRegionTicket(CLAIM, c, LEVEL, c); asked.add(ask(c)); }
        }

        /** (Asked on this thread, it would wait.) */
        private CompletableFuture<ChunkResult<ChunkAccess>> ask(ChunkPos c) {
            return CompletableFuture.supplyAsync(() -> level.getChunkSource().getChunkFuture(c.x, c.z, ChunkStatus.STRUCTURE_STARTS, true), Util.backgroundExecutor()).thenCompose(f -> f);
        }

        /** Whether every one of them has answered. */
        boolean done() {
            boolean all = true;
            for (int i = 0; i < asked.size(); i++) {
                if (!asked.get(i).isDone()) all = false;
                else if (asked.get(i).isCompletedExceptionally() || !asked.get(i).join().isSuccess()) { asked.set(i, ask(places.get(i))); all = false; }
            }
            return all;
        }

        /** False if one of them stands there already. */
        boolean free() {
            for (var one : asked) for (StructureStart start : one.join().orElseThrow(IllegalStateException::new).getAllStarts().values()) {
                if (!start.isValid() || !ours(level, start.getStructure())) continue;
                BoundingBox b = start.getBoundingBox();
                if (Math.hypot(at.getX() - Mth.clamp(at.getX(), b.minX(), b.maxX()), at.getZ() - Mth.clamp(at.getZ(), b.minZ(), b.maxZ())) < round + 8) return false;
            }
            return true;
        }

        void let() {
            if (let) return;
            let = true;
            CLAIMED.remove(around);
            for (ChunkPos c : places) level.getChunkSource().removeRegionTicket(CLAIM, c, LEVEL, c);
        }
    }

    private static boolean ours(ServerLevel level, Structure structure) {
        for (Holder<StructureSet> set : only(level)) if (set.value().structures().stream().anyMatch(e -> e.structure().value() == structure)) return true;
        return false;
    }

    /**
     * Whether nobody has put anything down in {@code chunk}, and nothing stands in it (what lies deep under it doesn't matter).
     * What a {@code great} one flattens may have been a ruin nobody has seen, but never a town, a relay station or Noonday.
     */
    static boolean untouched(ServerLevel level, LevelChunk chunk, boolean great) {
        if (PlayerBuilt.touched(chunk)) return false;
        int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ(), ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + 8, z + 8);
        if (chunk.getAllReferences().values().stream().allMatch(l -> l.isEmpty())) return true;
        BoundingBox here = new BoundingBox(x, ground - 8, z, x + 15, level.getMaxBuildHeight(), z + 15);
        for (StructureStart start : level.structureManager().startsForStructure(chunk.getPos(), s -> !great || ours(level, s)))
            if (start.isValid()) for (StructurePiece piece : start.getPieces()) if (piece.getBoundingBox().intersects(here)) return false;
        return true;
    }

    /** The first free block over the ground at a column, whatever grows there. */
    static int surface(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight() && (level.getBlockState(p).is(BlockTags.LOGS) || level.getBlockState(p).is(BlockTags.LEAVES) || level.getBlockState(p).canBeReplaced())) p.move(0, -1, 0);
        return p.getY() + 1;
    }

    /** The middle one of the ground's heights under something {@code across} blocks wide (it is loaded). */
    static int middle(ServerLevel level, int x, int z, int across) {
        if (across <= BuildCopy.GREAT) return surface(level, x, z);
        int r = across / 2, n = 0;
        int[] heights = new int[(across / 8 + 2) * (across / 8 + 2)];
        for (int dx = -r; dx <= r; dx += 8) for (int dz = -r; dz <= r; dz += 8) heights[n++] = surface(level, x + dx, z + dz);
        Arrays.sort(heights, 0, n);
        return heights[n / 2];
    }

    /**
     * The column at {@code x, z} as a great wreck whose foot is at {@code foot} has it: dug down or filled up to where its own
     * ground was, burnt; and round it, a slope up or down to the land as it is. How many blocks that took.
     */
    static int shape(ServerLevel level, Wreck.Land land, BlockPos foot, int x, int z, RandomSource random) {
        int c = land.column(x - foot.getX(), z - foot.getZ()), away = c < 0 ? -1 : land.away()[c];
        if (away < 0) return 0;
        int now = surface(level, x, z), free = foot.getY() + land.free()[c], changed = 0;
        // (The slope wanders, so its edge is nobody's line.)
        int slope = away == 0 ? 0 : (int) Math.round(away * (.75 + .5 * Salvage.noise(x / 6.0, 0, z / 6.0, 23)));
        int want = away == 0 ? free : Mth.clamp(now, free - slope, free + slope);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // Everything over it goes, the trees too: under it, and as far off as it would have broken them.
        if (away <= 7 || want < now) {
            int flags = away == 0 ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_CLIENTS;
            for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; y >= want; y--) if (clear(level, p.set(x, y, z), flags)) changed++;
        }
        for (int y = Math.max(now, want - DEEPEST); y < want; y++) {
            BlockState s = away > 0 ? null : land.was(x - foot.getX(), y - foot.getY(), z - foot.getZ());
            if (s == null) s = rubble(random, want - y);
            if (put(level, p.set(x, y, z), s)) changed++;
        }
        // What is left on top is burnt and torn up, less and less the further out.
        if (away <= SCORCHED && random.nextInt(SCORCHED + 1) >= away - 2) {
            p.set(x, want - 1, z);
            BlockState was = level.getBlockState(p), old = null;
            // (In places the streets and lawns that came with it are still to be seen, though it sank.)
            if (away == 0 && Salvage.noise(x / 9.0, 0, z / 9.0, 37) < .52) for (int up = 4; up >= 0 && old == null; up--) old = land.was(x - foot.getX(), want - 1 + up - foot.getY(), z - foot.getZ());
            BlockState burnt = old != null ? old : burnt(random, Salvage.noise(x / 5.0, 0, z / 5.0, 31));
            if (was.isCollisionShapeFullBlock(level, p) && was.getFluidState().isEmpty() && !was.is(BlockTags.LEAVES) && put(level, p, burnt)) changed++;
        }
        return changed;
    }

    private static final int SCORCHED = 11;

    private static BlockState burnt(RandomSource random, double n) {
        float luck = random.nextFloat();
        return (n > .66 ? luck < .6F ? Blocks.BLACKSTONE : luck < .66F ? Blocks.MAGMA_BLOCK : Blocks.BASALT : n > .4 ? luck < .8F ? Blocks.COARSE_DIRT : Blocks.GRAVEL : luck < .5F ? Blocks.DIRT : Blocks.COARSE_DIRT).defaultBlockState();
    }

    private static BlockState rubble(RandomSource random, int deep) {
        float luck = random.nextFloat();
        return (deep > 5 ? luck < .7F ? Blocks.STONE : Blocks.COBBLESTONE : luck < .55F ? Blocks.COARSE_DIRT : luck < .85F ? Blocks.DIRT : Blocks.GRAVEL).defaultBlockState();
    }

    private static boolean clear(ServerLevel level, BlockPos p, int flags) {
        BlockState was = level.getBlockState(p);
        return !was.isAir() && was.getDestroySpeed(level, p) >= 0 && !PlayerBuilt.is(level, p) && level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
    }

    private static boolean put(ServerLevel level, BlockPos p, BlockState s) {
        return level.isInWorldBounds(p) && level.getBlockState(p).getDestroySpeed(level, p) >= 0 && !PlayerBuilt.is(level, p) && level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
