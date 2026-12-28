package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongPredicate;

/**
 * The ground a build comes down on in the new world (docs/falling-builds.md): where there is enough of it, open, dry and level,
 * no cliff's edge and no island in the sky, clear of towns, relay stations, Noonday and other builds ({@link #find}: asked of
 * the generator, off the server's thread, for a castle takes a hundred heights to look over); whether anybody has touched it
 * since ({@link #untouched}) and it is as level as it was said to be ({@link #lie}); and brought up to whatever rests on it,
 * however deep it lies there ({@link #hold}), or, under a great build, into the shape of the land that stood on ({@link #shape}).
 * So nothing that comes down hangs in the air (the user, December 27, 2026: "None of our builds need to be floating off the side
 * of a cliff or anything").
 * <p>
 * A town or a relay station may stand every few hundred blocks, so there is no ground for a great build that none ever could:
 * it goes where none does yet, and none is made there after it ({@link Claim}).
 */
public final class BuildGround {
    /** How many places are looked at before it waits and tries again; from which one on it needn't be dry land, if there was none (an island has little); and from which one on it may be steeper. */
    static final int TRIES = 200, ANYWHERE = 120, STEEPER = 150;
    /** How many are looked at for a great one before the best of them is taken, unless one is as good as anybody could want; if none is better than {@code POOR} (a cliff runs through it), it goes on looking. */
    private static final int LOOKS = 40;
    /** How many places are drawn for each look for a great one, until one is clear of whatever has its ground already: that costs next to nothing to ask, and by the first town most aren't. */
    private static final int DRAWS = 24;
    private static final double GOOD = .7, POOR = 2.6;
    /** How far there is at least between it and what it must keep clear of; and between it and the first town, so nothing of it lies at anybody's door. */
    static final int BESIDE = 8, TOWN_BESIDE = 24;
    /** How much further off than it was asked for a place may be, at most. */
    static final int FURTHER = TRIES * TRIES / 40;
    /** Ground that rises and falls this little under a small one is taken at once. */
    private static final int LEVEL = 3;

    /** Somewhere to come down, its height the generator's, which try it was, and whether it is dry. */
    record Found(BlockPos at, int tries, boolean dry) {}
    /** Ground something else has, or is to have: {@code round} blocks round a place, or round a stretch of ground {@code wide} and {@code deep} each way from it. */
    record Taken(double x, double z, double wide, double deep, int round) {
        Taken(double x, double z, int round) { this(x, z, 0, 0, round); }
        static Taken of(BoundingBox b) { return new Taken((b.minX() + b.maxX()) / 2.0, (b.minZ() + b.maxZ()) / 2.0, (b.maxX() - b.minX()) / 2.0, (b.maxZ() - b.minZ()) / 2.0, 0); }
        /** Whether what lies {@code r} blocks round {@code px, pz} would come within {@link #BESIDE} of it. */
        boolean beside(double px, double pz, int r) { return Math.hypot(Math.max(0, Math.abs(px - x) - wide), Math.max(0, Math.abs(pz - z) - deep)) < r + round + BESIDE; }
    }

    private BuildGround() {}

    /**
     * The next place for a build {@code across} blocks wide whose wreck lies up to {@code round} from its middle, {@code near} to
     * {@code far} from {@code from} (further the longer it looks), after {@code tries} that were no good; null if none is left.
     */
    static @Nullable Found find(ServerLevel level, Vec3 from, int near, int far, int across, int round, List<Taken> taken, FirstTown.@Nullable Stands town, PlayerHomes.Near homes, long seed, int tries) {
        RandomSource random = RandomSource.create(seed + tries);
        if (across > BuildCopy.GREAT) return wide(level, from, near, far, across, round, taken, town, homes, random, tries);
        // The most level of those it looks at: the first that is as good as level, and less is asked of one the longer it looks.
        Found best = null;
        int rough = Integer.MAX_VALUE;
        while (++tries <= TRIES && !(best != null && best.dry && rough <= LEVEL + across / 32 + tries / 16)) {
            double a = random.nextDouble() * Math.PI * 2, d = near + random.nextDouble() * (far - near + tries * tries / 40);
            int x = Mth.floor(from.x + Math.cos(a) * d), z = Mth.floor(from.z + Math.sin(a) * d);
            if (takes(taken, town, homes, x, z, round)) continue;
            int y = LandingSpots.height(level, x, z);
            boolean dry = LandingSpots.land(level, x, y, z);
            if (!dry && (tries < ANYWHERE || best != null)) continue;
            int most = Math.min(steepest(across, tries), best != null && best.dry ? rough - 1 : Integer.MAX_VALUE), is = rough(level, x, y, z, across, most, dry);
            if (is > most) continue;
            // (One that reaches no further than what a meteor throws about is clear when a person would be.)
            if (LandingSpots.places(level, x, z, Math.max(0, round - 40 + 15 >> 4)) || hollow(level, x, z, across / 2)) continue;
            best = new Found(new BlockPos(x, y, z), tries, dry);
            rough = is;
        }
        return best;
    }

    private static boolean takes(List<Taken> taken, FirstTown.@Nullable Stands town, PlayerHomes.Near homes, int x, int z, int round) {
        return taken.stream().anyMatch(t -> t.beside(x, z, round)) || town != null && town.near(new BlockPos(x, 0, z), round + TOWN_BESIDE)
                || homes.beside(x - round, z - round, x + round, z + round, PlayerHomes.BESIDE);
    }

    /** How much the ground under a small one {@code across} blocks wide, and a few steps round it, may rise and fall: a slope, never a cliff. */
    static int steepest(int across, int tries) { return (5 + across / 16) * (tries < STEEPER ? 1 : 2); }

    /** How much it does there, or anything more than {@code most} if it is more, or if a good part of what is to be {@code dry} is under the sea (its corners are looked at first, for most places are given up on there). */
    private static int rough(ServerLevel level, int x, int y, int z, int across, int most, boolean dry) {
        int r = across / 2 + 3, n = Math.ceilDiv(r, Math.clamp(across / 4, 4, 10)), low = y, high = y, sunk = 0;
        for (int ring = n; ring > 0; ring--) for (int i = -ring; i < ring; i++) for (int[] o : new int[][]{{i, -ring}, {ring, i}, {-i, ring}, {-ring, -i}}) {
            int h = LandingSpots.height(level, x + o[0] * r / n, z + o[1] * r / n);
            low = Math.min(low, h);
            high = Math.max(high, h);
            if (dry && h < level.getSeaLevel() && ++sunk * 6 > (2 * n + 1) * (2 * n + 1)) return Integer.MAX_VALUE;
            if (high - low > most) return high - low;
        }
        return high - low;
    }

    /**
     * Whether the land within {@code r} of a place hangs in the air itself: an island in the sky, as some terrain mods make, or
     * the lip of a cliff that is hollow under it. A cave deep down is neither.
     */
    static boolean hollow(ServerLevel level, int x, int z, int r) {
        int bottom = level.getSeaLevel() - 24, over = 0;
        for (int[] o : new int[][]{{0, 0}, {r, 0}, {-r, 0}, {0, r}, {0, -r}}) {
            NoiseColumn column = level.getChunkSource().getGenerator().getBaseColumn(x + o[0], z + o[1], level, level.getChunkSource().randomState());
            int y = level.getMaxBuildHeight() - 1;
            while (y > bottom && !column.getBlock(y).blocksMotion()) y--;
            for (int top = y, gap = 0; y > bottom; y--) {
                gap = column.getBlock(y).blocksMotion() ? 0 : gap + 1;
                if (gap == 12 && top - y < 24) return true;
                if (gap == 24) { over++; break; }
            }
        }
        return over > 2;
    }

    /**
     * For something as wide as a street or more there is seldom ground that is level all over, and a height is dear to ask of the
     * generator (over a millisecond): the best of {@link #LOOKS} places, dry before level before near, their heights shared.
     * What isn't level is made to fit ({@link #shape}); but what falls away further than the slope round it reaches counts for a
     * lot, or a town stood on a wall of its own at the edge of a cliff.
     */
    private static @Nullable Found wide(ServerLevel level, Vec3 from, int near, int far, int across, int round, List<Taken> taken, FirstTown.@Nullable Stands town, PlayerHomes.Near homes, RandomSource random, int tries) {
        int step = Math.clamp(across / 8, 14, 32), n = Math.max(2, across / 2 / step), sea = level.getSeaLevel() + 1;
        Long2IntOpenHashMap known = new Long2IntOpenHashMap();
        int[] heights = new int[(2 * n + 1) * (2 * n + 1)];
        Found best = null;
        double worst = Double.MAX_VALUE;
        for (int look = 0; tries < TRIES && (look < LOOKS || worst > POOR); look++) {
            tries++;
            double bad;
            int gx, gz, x, z, draws = 0;
            do {
                double a = random.nextDouble() * Math.PI * 2, off = random.nextDouble() * (far - near + tries * 4);
                gx = Math.round((float) (from.x + Math.cos(a) * (near + off)) / step); gz = Math.round((float) (from.z + Math.sin(a) * (near + off)) / step);
                x = gx * step; z = gz * step;
                bad = off / (across + 250);
                // (And clear of where everybody lands, round the first town.)
            } while ((Math.hypot(x - from.x, z - from.z) < near || takes(taken, town, homes, x, z, round) || town != null && town.near(new BlockPos(x, 0, z), round + NewWorldGeometry.TOWN_MOST)) && ++draws < DRAWS);
            if (draws == DRAWS || bad >= worst) continue;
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
            bad += (heights[k * 9 / 10] - heights[k / 10]) / (8 + across * .04) + 5.0 * sunk / k
                    + Math.max(0, heights[k / 2] - heights[k / 50] - Wreck.GREAT_SKIRT * .7) / 12 + Math.max(0, heights[k - 1 - k / 50] - heights[k / 2] - Wreck.GREAT_SKIRT) / 24;
            // (Rather where nothing would have to give way to it.)
            if (bad < worst) bad += .3 * Starts.places(level, new BoundingBox(new BlockPos(x, 0, z)), round).size();
            if (bad >= worst || hollow(level, x, z, across / 3)) continue;
            worst = bad;
            best = new Found(new BlockPos(x, heights[k / 2], z), tries, true);
            if (bad < GOOD) break;
        }
        // (If somebody turns out to have been there, the next look is at other places.)
        return best == null ? null : new Found(best.at, tries, true);
    }

    private static int height(ServerLevel level, Long2IntOpenHashMap known, int gx, int gz, int step) {
        return known.computeIfAbsent(BlockPos.asLong(gx, 0, gz), c -> LandingSpots.height(level, gx * step, gz * step));
    }

    /** Where nothing is to be begun just now, for the threads that make the world. */
    private static final Set<Taken> CLAIMED = ConcurrentHashMap.newKeySet();
    /** Whether {@code chunk} is where a great build is about to come down: no town, relay station or Noonday is begun there. */
    public static boolean taken(ChunkPos chunk) {
        if (CLAIMED.isEmpty()) return false;
        for (Taken t : CLAIMED) if (Starts.reaches(chunk.getMiddleBlockX() - t.x, chunk.getMiddleBlockZ() - t.z, Starts.TOWN + 16, t.round)) return true;
        return false;
    }

    /**
     * Makes sure no town or place of the Bureau's ever stands within {@code round} of {@code at}: whichever might be begun there
     * and hasn't been yet is asked for now, and refused, and a chunk is asked only once. (Nobody waits for the answers: with the
     * world being made all round, they took a second.)
     */
    static final class Claim {
        final BlockPos at;
        private final int round;
        private final Taken around;
        private final Starts starts;
        private boolean let;

        Claim(ServerLevel level, BlockPos at, int round) {
            this.at = at; this.round = round;
            CLAIMED.add(around = new Taken(at.getX(), at.getZ(), round));
            starts = new Starts(level, new BoundingBox(at), round);
        }

        /** Whether every one of them has answered. */
        boolean done() { return starts.done(); }

        /** The ground of those that stand there already. */
        List<Taken> stand() { return starts.boxes().stream().map(Taken::of).toList(); }
        /** False if one of them is in its way. */
        boolean free() { return stand().stream().noneMatch(t -> t.beside(at.getX(), at.getZ(), round)); }

        void let() {
            if (let) return;
            let = true;
            CLAIMED.remove(around);
            starts.let();
        }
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
        for (StructureStart start : level.structureManager().startsForStructure(chunk.getPos(), s -> !great || Starts.ours(level, s)))
            if (start.isValid()) for (StructurePiece piece : start.getPieces()) if (piece.getBoundingBox().intersects(here)) return false;
        return true;
    }

    /** The first free block over the ground at a column, whatever grows there, and under any ice on the water. */
    static int surface(ServerLevel level, int x, int z) { return surface(level, x, z, p -> false); }
    /** The same, or over whatever {@code lies} there already (a wall of logs is no tree). */
    static int surface(ServerLevel level, int x, int z, LongPredicate lies) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight() && grows(level.getBlockState(p)) && !lies.test(p.asLong())) p.move(0, -1, 0);
        return p.getY() + 1;
    }
    private static boolean grows(BlockState s) { return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.canBeReplaced() || stalk(s) || s.is(Blocks.ICE); }
    /** What stands as high as a tree and isn't one: taken for the ground, it had things standing on top of a bamboo thicket or a giant mushroom. */
    public static boolean stalk(BlockState s) { return s.is(Blocks.BAMBOO) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS) || s.getBlock() instanceof HugeMushroomBlock; }

    /** The land under a build as it really is: the middle one of its heights, how much it rises and falls (but for a few holes and boulders), and whether water stands on a good part of it. */
    record Lie(int middle, int rough, boolean wet) {}

    /** The lie of the land under something {@code across} blocks wide (it is loaded). The generator doesn't know of its ravines, its ponds or its spikes of ice. */
    static Lie lie(ServerLevel level, int x, int z, int across) {
        boolean great = across > BuildCopy.GREAT;
        int step = great ? 8 : 2, r = great ? across / 2 : across / 2 + 2, n = 0, wet = 0;
        int[] heights = new int[(2 * r / step + 1) * (2 * r / step + 1)];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx += step) for (int dz = -r; dz <= r; dz += step) {
            int y = heights[n++] = surface(level, x + dx, z + dz);
            if (!level.getFluidState(p.set(x + dx, y, z + dz)).isEmpty()) wet++;
        }
        Arrays.sort(heights, 0, n);
        return new Lie(heights[n / 2], heights[n - 1 - n / 40] - heights[n / 40], wet * 5 > n);
    }

    /** How far the ground has come down {@code away} steps from what rests on it. (It wanders, so its edge is nobody's line.) */
    private static int slope(int away, int x, int z) { return away == 0 ? 0 : (int) Math.round(away * (.75 + .5 * Salvage.noise(x / 6.0, 0, z / 6.0, 23))); }

    /**
     * The column at {@code x, z} as a small wreck whose foot is at {@code foot} needs it: filled up to what rests there, or beside
     * it to a slope down from there, from wherever the ground is, however deep. How many blocks that took.
     */
    static int hold(ServerLevel level, Wreck.Land bed, BlockPos foot, int x, int z, RandomSource random) {
        int c = bed.column(x - foot.getX(), z - foot.getZ()), away = c < 0 ? -1 : bed.away()[c];
        if (away < 0) return 0;
        int want = foot.getY() + bed.free()[c] - slope(away, x, z), now = surface(level, x, z);
        if (away == 0) now = under(level, x, Math.min(now, want), z);
        if (now >= want) return 0;
        BlockState turf = turf(level, x, now - 1, z);
        int changed = fill(level, x, z, now, want, random);
        if (turf != null && away > 2 + random.nextInt(4) && put(level, new BlockPos(x, want - 1, z), turf)) changed++;
        return changed;
    }

    /** The first free block over whatever is solid under {@code y}: {@code y} itself, unless what was to stand there took the roof off a cave. */
    private static int under(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y - 1, z);
        while (p.getY() > level.getMinBuildHeight() && level.getBlockState(p).canBeReplaced()) p.move(0, -1, 0);
        return p.getY() + 1;
    }

    private static int fill(ServerLevel level, int x, int z, int now, int want, RandomSource random) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int changed = 0;
        for (int y = now; y < want; y++) if (put(level, p.set(x, y, z), rubble(random, want - y))) changed++;
        return changed;
    }

    /** What the land wears there, to lie on top of what is heaped on it or cut out of it; null if that is nothing to lay anywhere. */
    private static @Nullable BlockState turf(ServerLevel level, int x, int y, int z) {
        BlockPos p = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(p);
        return s.isCollisionShapeFullBlock(level, p) && s.getFluidState().isEmpty() && !s.hasBlockEntity() && !(s.getBlock() instanceof FallingBlock) && !PlayerBuilt.is(level, p) ? s : null;
    }

    /**
     * The column at {@code x, z} as a great wreck whose foot is at {@code foot} has it: dug down or filled up to where its own
     * ground was, burnt; and round it, a slope up or down to the land as it is. How many blocks that took.
     */
    static int shape(ServerLevel level, Wreck.Land land, BlockPos foot, int x, int z, RandomSource random) {
        int c = land.column(x - foot.getX(), z - foot.getZ()), away = c < 0 ? -1 : land.away()[c];
        if (away < 0) return 0;
        int now = surface(level, x, z), free = foot.getY() + land.free()[c], changed = 0, slope = slope(away, x, z);
        int want = away == 0 ? free : Mth.clamp(now, free - slope, free + slope);
        BlockState turf = away > 0 && want != now ? turf(level, x, now - 1, z) : null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // Everything over it goes, the trees too: under it, and as far off as it would have broken them.
        if (away <= 7 || want < now) {
            int flags = away == 0 ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_CLIENTS;
            for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; y >= want; y--) if (clear(level, p.set(x, y, z), flags)) changed++;
        }
        // (However deep: it stopped at fifty-six blocks once, and what stood over a deeper drop hung there.)
        if (away > 0) changed += fill(level, x, z, now, want, random);
        else for (int y = under(level, x, Math.min(now, want), z); y < want; y++) {
            BlockState s = land.was(x - foot.getX(), y - foot.getY(), z - foot.getZ());
            if (put(level, p.set(x, y, z), s != null ? s : rubble(random, want - y))) changed++;
        }
        // What is left on top is burnt and torn up, less and less the further out; and past that, what grew there before.
        if (away <= SCORCHED && random.nextInt(SCORCHED + 1) >= away - 2) {
            p.set(x, want - 1, z);
            BlockState was = level.getBlockState(p), old = null;
            // (In places the streets and lawns that came with it are still to be seen, though it sank.)
            if (away == 0 && Salvage.noise(x / 9.0, 0, z / 9.0, 37) < .52) for (int up = 4; up >= 0 && old == null; up--) old = land.was(x - foot.getX(), want - 1 + up - foot.getY(), z - foot.getZ());
            BlockState burnt = old != null ? old : burnt(random, Salvage.noise(x / 5.0, 0, z / 5.0, 31));
            if (was.isCollisionShapeFullBlock(level, p) && was.getFluidState().isEmpty() && !was.is(BlockTags.LEAVES) && put(level, p, burnt)) changed++;
        } else if (turf != null && put(level, p.set(x, want - 1, z), turf)) changed++;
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
