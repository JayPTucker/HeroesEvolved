package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What is left of a build once it has come down out of the sky (docs/falling-builds.md), worked out from its copy alone:
 * it breaks into pieces, not into holes. One big piece holds together round the bed (or, without one, round the most of
 * it), its broken end sagging; a few small pieces lie round it, every sign, banner and head on one with the wall it hung
 * on; the rest that came is strewn over the ground, further the way it was going. Every chest comes, in a piece or on its
 * own, with what was in it burned ({@link Stores}). {@link BuildFalls} sets it down.
 * <p>
 * A great build ({@link BuildCopy.Shape#great}) comes down on its feet, with bites out of it all over ({@link Breaking#tear}):
 * of a town, some of every street is left. It is cracked along lines a street apart, each part sunk a little of its own, on
 * ground of the shape it stood on ({@link Land}), its cellars under it.
 */
public final class Wreck {
    /**
     * How much of a build comes, counted against every block of it, those that never can too: enough over the half that must
     * survive (the user, December 23, 2026) that half is still itself with the charred ones left out. And how much of that
     * is in the big piece.
     */
    public static final float SHARE = .6F, WHOLE = .75F;
    /** The most blocks round the big piece, and round a great build's: a bigger build keeps more of itself whole instead. */
    static final int MOST_ROUND = 3000, GREAT_ROUND = 12000;
    /** At most this many parts that never touched each other make up a small build's big piece; and a great one's have at least so many blocks, unless they stand on the ground. */
    static final int MOST_PARTS = 40, LEAST_PART = 9;
    /** At most this many small pieces are kept for the signs, banners, heads and chests that aren't in the big one (chests past it lie loose, and a great build's signs). */
    static final int MOST_KEEPSAKES = 24, GREAT_KEEPSAKES = 400;
    /** How far apart a great build's cracks are, about; how far round it the ground is made to meet it (and round a small one); and how wide a gap in it is still its own ground, a street or a yard. */
    static final int CRACKS = 30, GREAT_SKIRT = 32, SKIRT = 16, YARD = 26;
    /** A great one is torn about as much in each part this wide as in any other: this much of the difference is made up. */
    private static final int PART = 40;
    private static final double EVEN = .8;

    /** A block of a piece: where, from the piece's middle at its foot. */
    public record Cell(BlockPos at, BlockState state, @Nullable CompoundTag data) {}
    /** A small piece, its middle {@code at} (x and z) from the big one's. */
    public record Piece(List<Cell> cells, int x, int z) {}
    /** A loose block (x and z from the big piece's middle). */
    public record Loose(BlockState state, int x, int z, @Nullable CompoundTag data) {}

    public final List<Cell> big = new ArrayList<>();
    /** The air inside the big piece: its rooms, dug out of whatever it settled into. */
    public final List<BlockPos> rooms = new ArrayList<>();
    public final List<Piece> small = new ArrayList<>();
    public final List<Loose> loose = new ArrayList<>();
    /** Under a great build's big piece: the shape of the ground it stood on. Null for any other, which lies in its crater. */
    public @Nullable Land land;
    /** Under any other's: how high the ground must come to whatever of it rests on land, and round that. Null if nothing came. */
    public @Nullable Land bed;
    /** What props up anything that lost its wall: the build's commonest plain block. */
    public BlockState filler = Blocks.COBBLESTONE.defaultBlockState();
    /** How far the big piece reaches from its middle, across the ground. */
    public int reach = 1;
    /** How many of its blocks could have come. */
    public int could;
    /** What is left in its chests. */
    public Stores.Left inside = new Stores.Left(0, 0);

    /** How many of a build's {@code blocks} come, if {@code could} of them can: what can't is part of what is lost. */
    static int coming(int blocks, int could) { return Math.min(could, (int) Math.ceil(blocks * SHARE)); }

    /** How many blocks came. */
    public int came() { return big.size() + small.stream().mapToInt(p -> p.cells.size()).sum() + loose.size(); }

    /** @param heading which way it was going as it struck (radians, x then z) */
    public static Wreck of(BuildCopy copy, NewWorldGen.Rules rules, long seed, double heading) { return new Breaking(copy, rules, seed, heading).wreck; }

    /** How far from its middle a build's wreck may lie, and how far along x or z: a great one's corners are much further off than its sides. */
    static int round(BuildCopy copy) {
        BuildCopy.Shape s = copy.shape();
        return s.great() ? Math.max(side(copy), (int) Math.ceil(Math.hypot(s.x1() - s.x0() + 1, s.z1() - s.z0() + 1) / 2) + GREAT_SKIRT + 4) : side(copy);
    }
    static int side(BuildCopy copy) { return copy.across() / 2 + (copy.shape().great() ? Math.max(24 + Math.min(copy.across() / 10, 40), GREAT_SKIRT + 4) : 24); }
    /** The same for one that is only known by its size: the box of what stands in it. */
    static int round(Vec3i size) {
        int across = Math.max(size.getX(), size.getZ());
        return Math.max(across, size.getY()) <= BuildCopy.GREAT ? across / 2 + 24 : (int) Math.ceil(Math.hypot(size.getX(), size.getZ()) / 2) + GREAT_SKIRT + 8;
    }

    /**
     * The ground under a wreck, by column from {@code (x0, z0)} on, measured from the big piece's foot: the first free
     * height over it where the wreck stands, or where {@code away} is more than 0, that of the nearest column where it does and
     * how many steps off that is. {@code away} is -1 where the land stays as it is.
     */
    public record Land(int x0, int z0, int wide, int deep, int[] free, byte[] away, BuildCopy copy, int cx, int cy, int cz) {
        public int column(int x, int z) { return x < x0 || z < z0 || x >= x0 + wide || z >= z0 + deep ? -1 : (x - x0) * deep + z - z0; }
        /** What the ground at a place was made of in the old world, or null if there was none there (or only water). */
        public @Nullable BlockState was(int x, int y, int z) {
            if (!copy.in(x + cx, y + cy, z + cz)) return null;
            int i = copy.index(x + cx, y + cy, z + cz);
            BlockState s = copy.ground.get(i) ? copy.state(i) : null;
            return s == null || s.isAir() || !s.getFluidState().isEmpty() ? null : s;
        }
    }

    // ------------------------------------------------------------------

    private static final class Breaking {
        final Wreck wreck = new Wreck();
        final BuildCopy copy;
        final RandomSource random;
        final NewWorldGen.Rules rules;
        final Salvage.Fate[] fates;
        final double heading;
        final int seed;
        final boolean great;
        /** What could come and isn't placed yet, and what is in the big piece. */
        final BitSet left = new BitSet(), big = new BitSet();
        /** What is in every chest that came. */
        final List<CompoundTag> stores = new ArrayList<>();
        int hx, hy, hz;
        /** Of a great one: the highest of the ground it stands on in each column, or -1. */
        int[] tops;
        /** The big piece's middle, of a great build. */
        int mx, mz;

        Breaking(BuildCopy copy, NewWorldGen.Rules rules, long seed, double heading) {
            this.copy = copy;
            this.random = RandomSource.create(seed);
            this.seed = (int) (seed ^ seed >>> 32);
            this.heading = heading;
            this.rules = rules;
            this.fates = Salvage.fates(copy, rules);
            this.great = copy.shape().great();
            copy.cells.each((x, y, z, id) -> {
                int i = copy.index(x, y, z);
                if ((fates[id] == Salvage.Fate.MAY || fates[id] == Salvage.Fate.KEPT) && !copy.ground.get(i)) left.set(i);
            });
            wreck.could = left.cardinality();
            if (wreck.could == 0) return;
            filler();
            heart();
            int coming = coming(copy.blocks(), wreck.could);
            int most = Math.max(1, coming - Math.min(great ? GREAT_ROUND : MOST_ROUND, Math.round(coming * (1 - WHOLE))));
            if (great) { tops = tops(); tear(most); } else choose(most);
            if (great) stand(); else settle();
            int round = Math.max(0, coming - big.cardinality());
            keepsakes();
            pieces(round);
            // (A house full of beds and signs spends it all on those: some of it is always strewn.)
            strew(Math.max(Math.round(round * .3F), round - inPieces()));
            chests();
            wreck.inside = Stores.burn(stores, Stores.share(), rules, random);
        }

        int inPieces() { return wreck.small.stream().mapToInt(p -> p.cells.size()).sum(); }

        Salvage.Fate fate(int i) { return fates[copy.cells.get(i)]; }

        void filler() {
            int[] many = new int[copy.palette.size()];
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) many[copy.cells.get(i)]++;
            int most = 0;
            for (int id = 1; id < many.length; id++) {
                BlockState s = copy.palette.get(id);
                if (many[id] > most && whole(s) && !(s.getBlock() instanceof FallingBlock)) { most = many[id]; wreck.filler = s; }
            }
        }

        static boolean whole(BlockState s) { return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !s.hasBlockEntity(); }

        /** Where the big piece holds together: the bed with the most round it, or else the thickest of it, low down. */
        void heart() {
            int[] near = new int[((copy.sx >> 2) + 1) * ((copy.sy >> 2) + 1) * ((copy.sz >> 2) + 1)];
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) near[box(copy.x(i) >> 2, copy.y(i) >> 2, copy.z(i) >> 2)]++;
            double best = -1;
            boolean bed = false;
            boolean[] beds = new boolean[copy.palette.size()];
            for (int id = 1; id < beds.length; id++) beds[id] = copy.palette.get(id).getBlock() instanceof BedBlock;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                boolean is = beds[copy.cells.get(i)];
                if (bed && !is) continue;
                int x = copy.x(i), y = copy.y(i), z = copy.z(i);
                double score = 0;
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    int bx = (x >> 2) + dx, by = (y >> 2) + dy, bz = (z >> 2) + dz;
                    if (bx >= 0 && by >= 0 && bz >= 0 && bx <= copy.sx >> 2 && by <= copy.sy >> 2 && bz <= copy.sz >> 2) score += near[box(bx, by, bz)];
                }
                score *= 1 - .6 * y / copy.sy;
                if (is && !bed || score > best) { best = score; bed |= is; hx = x; hy = y; hz = z; }
            }
        }

        int box(int x, int y, int z) { return (x * ((copy.sz >> 2) + 1) + z) * ((copy.sy >> 2) + 1) + y; }

        /** How far {@code i} is from the heart, as it breaks: further up than along, ragged, so no edge is a ball's. */
        double far(int x, int y, int z) {
            if (great) return torn(x, y, z);
            double dx = x - hx, dy = (y - hy) * (y < hy ? .6 : 1.1), dz = z - hz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz) + 5 * Salvage.noise(x / 3.0, y / 3.0, z / 3.0, seed) + 1.2 * Salvage.noise(x, y, z, seed + 7);
        }

        /** How soon a great one loses what is there: bites as wide as a house and as deep as it is high, anywhere, a few more of them toward its edge; what stands high a little sooner (of a lone tower, the top first); and what is round the heart last. */
        double torn(int x, int y, int z) {
            BuildCopy.Shape s = copy.shape();
            double off = Math.hypot(x - hx, z - hz), up = Math.max(0, y - Math.max(s.floor(), tops[x * copy.sz + z] + 1)), lone = Mth.clamp((double) s.tall() / Math.max(1, copy.across()) - 1, 0, 1);
            return 50 * Salvage.noise(x / 19.0, y / 110.0, z / 19.0, seed) + 12 * Salvage.noise(x / 7.0, y / 18.0, z / 7.0, seed + 5) + 5 * Salvage.noise(x / 2.5, y / 2.5, z / 2.5, seed + 7)
                    + 6 * off / Math.max(16, copy.across() * .5) + Mth.lerp(lone, 10 * up / (12 + up), .6 * up) + 100 - 5 * Math.max(0, 20 - Math.hypot(off, y - hy));
        }

        /**
         * Everything that could come, what is torn first last. Left to chance alone one side of a town was all but gone and another
         * hardly touched: so what stands in one part of it is counted against what else stands there, more than against the rest.
         */
        long[] evenly() {
            long[] order = new long[wreck.could];
            int n = 0, wide = copy.sx / PART + 2;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) order[n++] = i;
            double[] soon = new double[n];
            Arrays.parallelSetAll(soon, k -> { int i = (int) order[k]; return torn(copy.x(i), copy.y(i), copy.z(i)); });
            // How soon on the whole round each corner of a grid; between them, a mean of the nearest four.
            double[] sum = new double[wide * (copy.sz / PART + 2)], many = new double[sum.length];
            double all = 0;
            for (int k = 0; k < n; k++) {
                all += soon[k];
                for (int c = 0; c < 4; c++) { double w = near((int) order[k], c); int at = corner((int) order[k], c, wide); sum[at] += w * soon[k]; many[at] += w; }
            }
            double mean = all / Math.max(1, n);
            for (int k = 0; k < sum.length; k++) sum[k] = many[k] > 0 ? sum[k] / many[k] - mean : 0;
            Arrays.parallelSetAll(order, k -> {
                int i = (int) order[k];
                double here = 0;
                for (int c = 0; c < 4; c++) here += near(i, c) * sum[corner(i, c, wide)];
                return Math.round((soon[k] - EVEN * here) * 1000) << 32 | i;
            });
            Arrays.parallelSort(order);
            return order;
        }

        /** One of the four corners round {@code i} of a grid {@link #PART} wide, and how near it is to it, 0 to 1. */
        int corner(int i, int c, int wide) { return copy.x(i) / PART + (c & 1) + wide * (copy.z(i) / PART + (c >> 1)); }
        double near(int i, int c) {
            double x = copy.x(i) % PART / (double) PART, z = copy.z(i) % PART / (double) PART;
            return ((c & 1) == 0 ? 1 - x : x) * (c >> 1 == 0 ? 1 - z : z);
        }

        /** The big piece of a great build: all of it but what is torn first, in however many parts that leaves. Crumbs in the air are no part of it. */
        void tear(int most) {
            long[] order = evenly();
            BitSet stays = new BitSet();
            for (int k = 0; k < most; k++) stays.set((int) order[k]);
            // (Things that stand on each other come together: both halves of a door or a bed.)
            for (int k = 0; k < most; k++) { int other = other((int) order[k]); if (other >= 0 && left.get(other)) stays.set(other); }
            for (int k = 0; k < most; k++) {
                int first = (int) order[k];
                if (!stays.get(first)) continue;
                IntArrayList part = new IntArrayList();
                stays.clear(first);
                part.add(first);
                boolean holds = false;
                for (int j = 0; j < part.size(); j++) {
                    int at = part.getInt(j), x = copy.x(at), y = copy.y(at), z = copy.z(at);
                    holds |= y <= tops[x * copy.sz + z] + 1 || fate(at) == Salvage.Fate.KEPT;
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        if (!copy.in(x + dx, y + dy, z + dz)) continue;
                        int by = copy.index(x + dx, y + dy, z + dz);
                        if (stays.get(by)) { stays.clear(by); part.add(by); }
                    }
                }
                if (part.size() < LEAST_PART && !holds && !parts.isEmpty()) continue;
                parts.add(part);
                for (int i : part) { big.set(i); if (parts.size() > 1) of.put(i, parts.size() - 1); edge = Math.max(edge, Math.hypot(copy.x(i) - hx, copy.z(i) - hz)); }
            }
            left.andNot(big);
        }

        /**
         * The big piece: what lies nearest the heart and hangs together with it. If that is all there is of it (a box with
         * several houses in it), the next nearest comes too, as a part of its own.
         */
        void choose(int most) {
            long[] order = new long[wreck.could];
            int n = 0;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                order[n++] = key(i);
            }
            Arrays.sort(order);
            BitSet seen = new BitSet();
            LongHeapPriorityQueue next = new LongHeapPriorityQueue();
            int furthest = 0;
            for (int count = 0, k = 0; count < most; count++) {
                if (next.isEmpty()) {
                    while (k < n && seen.get((int) order[k])) k++;
                    if (k == n || parts.size() == MOST_PARTS) break;
                    next.enqueue(order[k]);
                    seen.set((int) order[k]);
                    parts.add(new IntArrayList());
                }
                long nearest = next.dequeueLong();
                int at = (int) nearest, x = copy.x(at), y = copy.y(at), z = copy.z(at);
                put(at, parts.size() - 1);
                furthest = Math.max(furthest, (int) (nearest >> 32));
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    if (!copy.in(x + dx, y + dy, z + dz)) continue;
                    int by = copy.index(x + dx, y + dy, z + dz);
                    if (!left.get(by) || seen.get(by)) continue;
                    seen.set(by);
                    next.enqueue(key(by));
                }
            }
            // (Things that stand on each other come together: both halves of a door or a bed.)
            for (int k = 0; k < parts.size(); k++) for (int j = 0; j < parts.get(k).size(); j++) {
                int other = other(parts.get(k).getInt(j));
                if (other >= 0 && left.get(other) && !big.get(other)) put(other, k);
            }
            left.andNot(big);
            edge = furthest / 1000.0;
        }
        /** Sorts by how far it is from the heart, then by place. */
        long key(int i) { return (long) (int) Math.round(far(copy.x(i), copy.y(i), copy.z(i)) * 1000) << 32 | i; }
        void put(int i, int part) { parts.get(part).add(i); big.set(i); if (part > 0) of.put(i, part); }
        /** What the big piece is made of: one part, or several that never touched each other; and which one a block is of, if it isn't the first. */
        final List<IntArrayList> parts = new ArrayList<>();
        final Int2IntOpenHashMap of = new Int2IntOpenHashMap();
        double edge;

        /** What is written on {@code i} or kept in it, to come with it: a copy of its own. */
        @Nullable CompoundTag data(int i) {
            CompoundTag was = copy.data.get(i);
            if (was == null) return null;
            CompoundTag data = was.copy();
            if (Stores.is(copy.state(i))) stores.add(data);
            else Stores.sift(data, rules, new ArrayList<>());
            return data;
        }

        /** The other half of a door, a bed, a double chest or a tall thing, or -1. */
        int other(int i) {
            BlockState s = copy.state(i);
            int x = copy.x(i), y = copy.y(i), z = copy.z(i);
            Direction way = s.getBlock() instanceof BedBlock ? BedBlock.getConnectedDirection(s)
                    : s.getBlock() instanceof ChestBlock ? s.getValue(ChestBlock.TYPE) == ChestType.SINGLE ? null : ChestBlock.getConnectedDirection(s)
                    : s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN
                    : null;
            if (way == null || !copy.in(x + way.getStepX(), y + way.getStepY(), z + way.getStepZ())) return -1;
            int at = copy.index(x + way.getStepX(), y + way.getStepY(), z + way.getStepZ());
            return copy.state(at).is(s.getBlock()) ? at : -1;
        }

        /** The big piece as it lies: its foot on the ground (its cellar under it), and its far end broken off, dropped and slid out by a block or two. */
        void settle() {
            int x0 = copy.sx, x1 = 0, z0 = copy.sz, z1 = 0;
            boolean[] over = new boolean[copy.sx * copy.sz];
            for (int i = big.nextSetBit(0); i >= 0; i = big.nextSetBit(i + 1)) {
                x0 = Math.min(x0, copy.x(i)); x1 = Math.max(x1, copy.x(i)); z0 = Math.min(z0, copy.z(i)); z1 = Math.max(z1, copy.z(i));
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (copy.in(copy.x(i) + dx, 0, copy.z(i) + dz)) over[(copy.x(i) + dx) * copy.sz + copy.z(i) + dz] = true;
            }
            int[] outside = outside();
            int foot = foot(parts.getFirst()), level = level(parts.getFirst(), outside), fell[] = drop(level, outside);
            int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
            wreck.reach = Math.max(1, Math.max(x1 - x0, z1 - z0) / 2 + 1);
            // It breaks across its longer side, at the end the heart isn't at.
            boolean along = x1 - x0 >= z1 - z0;
            int length = along ? x1 - x0 + 1 : z1 - z0 + 1, start = along ? x0 : z0, heart = (along ? hx : hz) - start;
            boolean high = heart * 2 <= length;
            int cut = length < 6 ? length + 1 : Math.max(2, Math.round(length * .36F)), second = length < 14 ? 0 : Math.max(2, Math.round(length * .15F));
            Set<BlockPos> taken = new HashSet<>();
            // The lowest block in each column, and whether it stood on land there.
            Long2ObjectOpenHashMap<Lowest> lowest = new Long2ObjectOpenHashMap<>();
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                int k = (along ? x : z) - start, end = high ? length - 1 - k : k;
                // The break itself wanders by a block.
                end += Salvage.noise(x / 2.0, 0, z / 2.0, seed + 3) > .5 ? 1 : 0;
                int down = end < second ? 2 : end < cut && cut <= length ? 1 : 0, out = down == 2 ? 1 : 0;
                for (int y = 0; y < copy.sy; y++) {
                    int i = copy.index(x, y, z);
                    BlockPos at = new BlockPos(x - mx + (along ? high ? out : -out : 0), y - level - down, z - mz + (along ? 0 : high ? out : -out));
                    if (big.get(i)) {
                        at = at.below(fell[of.get(i)]);
                        if (!taken.add(at)) continue;
                        wreck.big.add(new Cell(at, charred(i, big), data(i)));
                        Lowest was = lowest.get(BlockPos.asLong(at.getX(), 0, at.getZ()));
                        if (was == null || was.y > at.getY()) lowest.put(BlockPos.asLong(at.getX(), 0, at.getZ()), new Lowest(at.getY(), y == 0 || copy.ground.get(i - 1)));
                    }
                    else if (y > foot && y < level + 12 && over[x * copy.sz + z] && !copy.built(i) && !copy.ground.get(i) && far(x, y, z) < edge) wreck.rooms.add(at);
                }
            }
            bed(lowest);
            crumbs(wreck.bed);
        }

        private record Lowest(int y, boolean stood) {}

        /**
         * The ground a small one needs under it: up to all of it that stood on land, on a slope however high, or that lies as low as
         * its foot. What stuck out over nothing before (a balcony, the eaves) does so still.
         */
        void bed(Long2ObjectOpenHashMap<Lowest> lowest) {
            int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = x0, z1 = x1;
            for (long c : lowest.keySet()) { int x = BlockPos.getX(c), z = BlockPos.getZ(c); x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z); }
            int wide = x1 - x0 + 1 + 2 * SKIRT, deep = z1 - z0 + 1 + 2 * SKIRT;
            Land bed = wreck.bed = new Land(x0 - SKIRT, z0 - SKIRT, wide, deep, new int[wide * deep], new byte[wide * deep], copy, 0, 0, 0);
            Arrays.fill(bed.away, (byte) -1);
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            lowest.forEach((c, low) -> {
                if (low.y > 2 && !low.stood) return;
                int at = bed.column(BlockPos.getX(c), BlockPos.getZ(c));
                bed.free[at] = low.y;
                bed.away[at] = 0;
                queue.enqueue(at);
            });
            spread(bed, queue, SKIRT);
            lowest.forEach((c, low) -> { int at = bed.column(BlockPos.getX(c), BlockPos.getZ(c)); bed.free[at] = Math.min(bed.free[at], low.y); });
        }

        /** From where the ground is set, how far off every other column is, up to {@code most}, and how high it is at the nearest. */
        static void spread(Land land, IntArrayFIFOQueue queue, int most) {
            while (!queue.isEmpty()) {
                int at = queue.dequeueInt(), x = at / land.deep, z = at % land.deep;
                if (land.away[at] == most) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ax = x + d.getStepX(), az = z + d.getStepZ(), to = ax * land.deep + az;
                    if (ax < 0 || az < 0 || ax >= land.wide || az >= land.deep || land.away[to] >= 0) continue;
                    land.away[to] = (byte) (land.away[at] + 1);
                    land.free[to] = land.free[at];
                    queue.enqueue(to);
                }
            }
        }

        /** How high the land outside is by each column of a small one's box: the top of it there if nothing is built on it, or at the nearest place where nothing is. -1 if there is none. */
        int[] outside() {
            int[] tops = tops(), near = new int[tops.length];
            boolean[] built = new boolean[tops.length];
            copy.cells.each((x, y, z, id) -> { if (!copy.ground.get(copy.index(x, y, z))) built[x * copy.sz + z] = true; });
            Arrays.fill(near, -1);
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            for (int c = 0; c < tops.length; c++) if (tops[c] >= 0 && !built[c]) { near[c] = tops[c]; queue.enqueue(c); }
            while (!queue.isEmpty()) {
                int c = queue.dequeueInt(), x = c / copy.sz, z = c % copy.sz;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ax = x + d.getStepX(), az = z + d.getStepZ(), to = ax * copy.sz + az;
                    if (ax < 0 || az < 0 || ax >= copy.sx || az >= copy.sz || near[to] >= 0) continue;
                    near[to] = near[c];
                    queue.enqueue(to);
                }
            }
            return near;
        }

        /** The height in {@code part} that comes to lie on the ground: its foot, or that of the land round its foot if that was dug into it, as a cellar is. (It stood on its cellar's floor once, and all that is wider than the cellar hung in the air.) */
        int level(IntArrayList part, int[] outside) {
            int foot = foot(part), n = 0;
            int[] round = new int[part.size()];
            for (int j = 0; j < part.size(); j++) { int i = part.getInt(j), c = copy.x(i) * copy.sz + copy.z(i); if (copy.y(i) <= foot + 1 && outside[c] >= 0) round[n++] = outside[c]; }
            if (n == 0) return foot;
            Arrays.sort(round, 0, n);
            return Math.max(foot, round[n / 2]);
        }

        /** How far down each part comes to rest beside the first, whose {@code level} is on the ground: to where it lies on the ground too, or onto whatever of the others is under it. (Up, if it stood lower down a slope.) */
        int[] drop(int level, int[] outside) {
            int[] fell = new int[parts.size()];
            if (fell.length == 1) return fell;
            BitSet lies = new BitSet();
            parts.getFirst().forEach(i -> lies.set(place(i, 0)));
            for (int k = 1; k < fell.length; k++) {
                IntArrayList part = parts.get(k);
                int d = level(part, outside) - level;
                while (d != 0 && !clear(part, d, lies)) d -= Integer.signum(d);
                fell[k] = d;
                for (int i : part) lies.set(place(i, d));
            }
            return fell;
        }
        /** Where {@code i} is, {@code d} lower (or higher), among everything between a box's height under it and one over it. */
        int place(int i, int d) { return ((copy.x(i) * copy.sz + copy.z(i)) * 3 + 1) * copy.sy + copy.y(i) - d; }
        boolean clear(IntArrayList part, int d, BitSet lies) {
            for (int i : part) if (lies.get(place(i, d))) return false;
            return true;
        }

        int foot(IntArrayList part) {
            int foot = copy.sy;
            for (int j = 0; j < part.size(); j++) foot = Math.min(foot, copy.y(part.getInt(j)));
            return foot;
        }

        /** The same of a great one's (only ever lower, and a cell's index goes up by one with its height). */
        boolean under(IntArrayList part, int d, BitSet lies) {
            for (int j = 0; j < part.size(); j++) if (lies.get(part.getInt(j) - d)) return false;
            return true;
        }

        /**
         * A great build as it lies: on its feet, on ground of the shape it stood on, and nothing left hanging in the air that
         * never touched the rest of it.
         */
        void stand() {
            BuildCopy.Shape shape = copy.shape();
            int sx = copy.sx, sz = copy.sz, x0 = shape.x0(), x1 = shape.x1(), z0 = shape.z0(), z1 = shape.z1();
            mx = (x0 + x1) / 2;
            mz = (z0 + z1) / 2;
            wreck.reach = Math.max(1, Math.max(x1 - x0, z1 - z0) / 2 + 1);
            int[] tops = shape.stands() ? this.tops : none(), hung = hang(tops);
            // Everything it stood on or walled in, whole, and a step round it; and the lowest block left of it in each column.
            int lx = Math.max(0, x0 - 1), lz = Math.max(0, z0 - 1), wide = Math.min(sx - 1, x1 + 1) - lx + 1, deep = Math.min(sz - 1, z1 + 1) - lz + 1;
            boolean[] in = new boolean[wide * deep];
            int[] low = new int[wide * deep], sank = new int[wide * deep];
            Arrays.fill(low, Integer.MAX_VALUE);
            copy.cells.each((cx, y, cz, id) -> {
                int i = copy.index(cx, y, cz);
                if (copy.ground.get(i)) return;
                int lies = big.get(i) ? y - hung[of.get(i)] : Integer.MAX_VALUE;
                for (int x = Math.max(0, cx - 1 - lx); x <= Math.min(wide - 1, cx + 1 - lx); x++) for (int z = Math.max(0, cz - 1 - lz); z <= Math.min(deep - 1, cz + 1 - lz); z++) {
                    in[x * deep + z] = true;
                    low[x * deep + z] = Math.min(low[x * deep + z], lies);
                }
            });
            yards(in, wide, deep);
            enclose(in, wide, deep);
            for (int x = 0; x < wide; x++) for (int z = 0; z < deep; z++) sank[x * deep + z] = sank(lx + x, lz + z);
            // The ground: under it as it was, and round it on its way to whatever is there.
            Land land = wreck.land = new Land(lx - mx - GREAT_SKIRT, lz - mz - GREAT_SKIRT, wide + 2 * GREAT_SKIRT, deep + 2 * GREAT_SKIRT, new int[(wide + 2 * GREAT_SKIRT) * (deep + 2 * GREAT_SKIRT)],
                    new byte[(wide + 2 * GREAT_SKIRT) * (deep + 2 * GREAT_SKIRT)], copy, mx, shape.floor(), mz);
            Arrays.fill(land.away, (byte) -1);
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            for (int x = 0; x < wide; x++) for (int z = 0; z < deep; z++) {
                int c = x * deep + z;
                if (!in[c]) continue;
                int top = tops[(lx + x) * sz + lz + z], at = (x + GREAT_SKIRT) * land.deep + z + GREAT_SKIRT;
                // (Over nothing, a bridge's end or a box marked without its ground, it is level.)
                land.free[at] = (top < 0 ? Math.min(shape.floor(), low[c]) : top + 1) - shape.floor() - sank[c];
                land.away[at] = 0;
                queue.enqueue(at);
                if (low[c] >= top) continue;
                for (int y = low[c]; y < top; y++) if (copy.cells.get(lx + x, y, lz + z) == 0) wreck.rooms.add(new BlockPos(lx + x - mx, y - shape.floor() - sank[c], lz + z - mz));
            }
            spread(land, queue, GREAT_SKIRT);
            LongOpenHashSet taken = new LongOpenHashSet(big.cardinality());
            for (int i = big.nextSetBit(0); i >= 0; i = big.nextSetBit(i + 1)) {
                // (Both halves of a bed or a chest go down with the one of them that comes first.)
                int by = other(i), with = by >= 0 && by < i && big.get(by) ? by : i;
                BlockPos at = new BlockPos(copy.x(i) - mx, copy.y(i) - hung[of.get(i)] - shape.floor() - sank[(copy.x(with) - lx) * deep + copy.z(with) - lz], copy.z(i) - mz);
                if (taken.add(at.asLong())) wreck.big.add(new Cell(at, charred(i, big), data(i)));
            }
            crumbs(land);
        }

        /**
         * Whatever came away as the big piece broke, sagged and cracked, and touches nothing that stands on the ground any more, falls
         * onto whatever is under it: a block or two were left hanging in the air. Then it is all in order, from the bottom up.
         */
        void crumbs(Land land) {
            wreck.big.sort(Comparator.comparingInt(c -> c.at.getY()));
            LongOpenHashSet lies = new LongOpenHashSet(wreck.big.size()), held = new LongOpenHashSet(wreck.big.size());
            LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
            for (Cell c : wreck.big) {
                lies.add(c.at.asLong());
                int at = land.column(c.at.getX(), c.at.getZ());
                if (at >= 0 && land.away[at] == 0 && c.at.getY() <= land.free[at] && held.add(c.at.asLong())) queue.enqueue(c.at.asLong());
            }
            reach(lies, held, queue);
            // (From the bottom up, so one can come to rest on another; each with all that hangs together with it.)
            Map<BlockPos, Integer> fell = new HashMap<>();
            for (Cell c : List.copyOf(wreck.big)) {
                if (held.contains(c.at.asLong())) continue;
                LongOpenHashSet part = new LongOpenHashSet();
                part.add(c.at.asLong());
                queue.enqueue(c.at.asLong());
                reach(lies, part, queue);
                int down = 0;
                while (down < 400 && falls(part, down + 1, lies, land)) down++;
                lies.removeAll(part);
                for (long p : part) { BlockPos at = BlockPos.of(p); fell.put(at, down); lies.add(at.below(down).asLong()); held.add(p); held.add(at.below(down).asLong()); }
            }
            if (!fell.isEmpty()) {
                wreck.big.replaceAll(c -> fell.containsKey(c.at) ? new Cell(c.at.below(fell.get(c.at)), c.state, c.data) : c);
                wreck.big.sort(Comparator.comparingInt(c -> c.at.getY()));
            }
            wreck.rooms.removeIf(p -> lies.contains(p.asLong()));
        }

        /** Everything in {@code lies} that hangs together with what is in {@code queue}, added to {@code held}. */
        static void reach(LongOpenHashSet lies, LongOpenHashSet held, LongArrayFIFOQueue queue) {
            while (!queue.isEmpty()) {
                long at = queue.dequeueLong();
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    long by = BlockPos.offset(at, dx, dy, dz);
                    if (lies.contains(by) && held.add(by)) queue.enqueue(by);
                }
            }
        }

        /** Whether all of {@code part} can be {@code down} lower: over the ground there, and in nothing else that lies there. */
        static boolean falls(LongOpenHashSet part, int down, LongOpenHashSet lies, Land land) {
            for (long p : part) {
                int at = land.column(BlockPos.getX(p), BlockPos.getZ(p)), y = BlockPos.getY(p) - down;
                long to = BlockPos.asLong(BlockPos.getX(p), y, BlockPos.getZ(p));
                if (at >= 0 && land.away[at] >= 0 && y < land.free[at] - land.away[at] || lies.contains(to) && !part.contains(to)) return false;
            }
            return true;
        }

        int[] none() { int[] tops = new int[copy.sx * copy.sz]; Arrays.fill(tops, -1); return tops; }

        /** How far down each part of a great build comes: onto the ground, or whatever of the others is under it, if it hung over them. */
        int[] hang(int[] tops) {
            int[] over = new int[parts.size()], fell = new int[parts.size()];
            for (int k = 0; k < over.length; k++) {
                over[k] = Integer.MAX_VALUE;
                for (int i : parts.get(k)) { int top = tops[copy.x(i) * copy.sz + copy.z(i)]; over[k] = Math.min(over[k], copy.y(i) - (top < 0 ? copy.shape().floor() : top + 1)); }
            }
            BitSet lies = new BitSet();
            for (int k : java.util.stream.IntStream.range(0, over.length).boxed().sorted(Comparator.comparingInt(k -> over[k])).mapToInt(k -> k).toArray()) {
                IntArrayList part = parts.get(k);
                int d = Math.max(0, over[k]);
                while (d > 0 && !under(part, d, lies)) d--;
                fell[k] = d;
                for (int j = 0; j < part.size(); j++) lies.set(part.getInt(j) - d);
            }
            return fell;
        }

        /** How high the dry land is in each column, or -1. */
        int[] tops() {
            int[] tops = new int[copy.sx * copy.sz];
            boolean[] wet = new boolean[copy.palette.size()];
            for (int id = 1; id < wet.length; id++) wet[id] = !copy.palette.get(id).getFluidState().isEmpty();
            Arrays.fill(tops, -1);
            copy.cells.each((x, y, z, id) -> { int c = x * copy.sz + z; if (y > tops[c] && !wet[id] && copy.ground.get(c * copy.sy + y)) tops[c] = y; });
            return tops;
        }

        /** So do its streets and yards: whatever lies between two of its parts no further than {@link #YARD} from each other. */
        static void yards(boolean[] in, int wide, int deep) {
            float[] far = new float[in.length];
            for (int c = 0; c < in.length; c++) far[c] = in[c] ? 0 : 1e6F;
            BuildLook.spread(far, wide, deep, false);
            for (int c = 0; c < in.length; c++) far[c] = far[c] <= YARD / 2F ? 1e6F : 0;
            BuildLook.spread(far, wide, deep, false);
            for (int c = 0; c < in.length; c++) in[c] |= far[c] > YARD / 2F;
        }

        /** Courtyards belong to it: whatever can't be reached from outside is in it too. */
        static void enclose(boolean[] in, int wide, int deep) {
            boolean[] out = new boolean[in.length];
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            for (int x = 0; x < wide; x++) for (int z = 0; z < deep; z++) {
                int c = x * deep + z;
                if ((x == 0 || z == 0 || x == wide - 1 || z == deep - 1) && !in[c]) { out[c] = true; queue.enqueue(c); }
            }
            while (!queue.isEmpty()) {
                int c = queue.dequeueInt(), x = c / deep, z = c % deep;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ax = x + d.getStepX(), az = z + d.getStepZ(), to = ax * deep + az;
                    if (ax < 0 || az < 0 || ax >= wide || az >= deep || in[to] || out[to]) continue;
                    out[to] = true;
                    queue.enqueue(to);
                }
            }
            for (int c = 0; c < in.length; c++) in[c] = !out[c];
        }

        /** How far the part of a great build that a column is in sank: none of it round the heart, more toward where it tore. */
        int sank(int x, int z) {
            double nearest = Double.MAX_VALUE;
            int px = 0, pz = 0;
            // (Each column goes with the nearest of a crooked grid of points.)
            for (int gx = Math.floorDiv(x, CRACKS) - 1; gx <= Math.floorDiv(x, CRACKS) + 1; gx++) for (int gz = Math.floorDiv(z, CRACKS) - 1; gz <= Math.floorDiv(z, CRACKS) + 1; gz++) {
                int ax = (int) ((gx + .15 + .7 * Salvage.noise(gx, 3, gz, seed)) * CRACKS), az = (int) ((gz + .15 + .7 * Salvage.noise(gx, 5, gz, seed)) * CRACKS);
                double d = Math.hypot(x - ax, z - az) + 1.5 * Salvage.noise(x / 3.0, 0, z / 3.0, seed + 11);
                if (d < nearest) { nearest = d; px = ax; pz = az; }
            }
            double out = Math.hypot(px - hx, pz - hz) / Math.max(1, edge);
            if (out < .25) return 0;
            double luck = Salvage.noise(px, 9, pz, seed + 13);
            return (luck < .5 ? 0 : luck < .82 ? 1 : 2) + (out > .75 ? luck > .35 ? 2 : 1 : 0);
        }

        /** Burnt black here and there where it tore. */
        BlockState charred(int i, BitSet piece) {
            BlockState s = copy.state(i);
            if (fate(i) == Salvage.Fate.KEPT) return dry(s);
            int x = copy.x(i), y = copy.y(i), z = copy.z(i);
            boolean torn = false;
            for (Direction d : Direction.values()) {
                int ax = x + d.getStepX(), ay = y + d.getStepY(), az = z + d.getStepZ();
                if (copy.in(ax, ay, az) && copy.built(copy.index(ax, ay, az)) && !piece.get(copy.index(ax, ay, az))) torn = true;
            }
            return torn && random.nextFloat() < .3F ? burnt(s) : dry(s);
        }

        static BlockState dry(BlockState s) {
            if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, false);
            return s;
        }

        static BlockState burnt(BlockState s) {
            if (s.getBlock() instanceof RotatedPillarBlock && s.is(BlockTags.LOGS)) return Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
            if (s.getBlock() instanceof StairBlock) return dry(Blocks.BLACKSTONE_STAIRS.withPropertiesOf(s));
            if (s.getBlock() instanceof SlabBlock) return dry(Blocks.BLACKSTONE_SLAB.withPropertiesOf(s));
            if (!whole(s)) return dry(s);
            return s.is(BlockTags.PLANKS) || s.is(BlockTags.WOOL) ? Blocks.BLACK_TERRACOTTA.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
        }

        /** Every sign, banner and head (and bed) that isn't in the big piece, each on a small piece with what it hung on; then the chests. */
        void keepsakes() {
            int most = great ? Math.clamp(MOST_KEEPSAKES + wreck.could / 1000, MOST_KEEPSAKES, GREAT_KEEPSAKES) : MOST_KEEPSAKES;
            for (boolean chests : new boolean[]{false, true})
                for (int i = left.nextSetBit(0); i >= 0 && wreck.small.size() < most; i = left.nextSetBit(i + 1))
                    if (fate(i) == Salvage.Fate.KEPT && Stores.is(copy.state(i)) == chests) piece(i, 1.5);
        }

        /** The chests there was no piece for, on their own, and of a great build whatever was written on. Last, so nothing lies on them. */
        void chests() {
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                BlockState s = copy.state(i);
                if (fate(i) != Salvage.Fate.KEPT || !Stores.is(s) && !(great && Salvage.written(s))) continue;
                if (s.getBlock() instanceof ChestBlock) s = s.setValue(ChestBlock.TYPE, ChestType.SINGLE);
                loose(dry(s).rotate(Rotation.getRandom(random)), data(i));
                left.clear(i);
            }
        }

        /** The furthest anything is thrown: no further than the ground {@link BuildFalls} looked over. */
        double most() { return round(copy) - 2; }
        int within(double at) { int most = side(copy) - 2; return (int) Math.round(Mth.clamp(at, -most, most)); }

        void loose(BlockState s, @Nullable CompoundTag data) {
            double a = thrown(1.9), near = wreck.reach * .85, d = near + Math.pow(random.nextDouble(), 1.7) * Math.min(wreck.reach * 1.2 + 14, most() - near);
            wreck.loose.add(new Loose(s, within(Math.cos(a) * d), within(Math.sin(a) * d), data));
        }

        /** One that lies near where it stood in a great build, a little on the way it was going. */
        void fell(BlockState s, int i) {
            double a = thrown(1.6), d = 1 + 7 * random.nextDouble() * random.nextDouble() + .12 * Math.max(0, copy.y(i) - copy.shape().floor());
            double x = copy.x(i) - mx + Math.cos(a) * d, z = copy.z(i) - mz + Math.sin(a) * d, in = Math.min(1, most() / Math.max(1, Math.hypot(x, z)));
            wreck.loose.add(new Loose(s, within(x * in), within(z * in), null));
        }

        void pieces(int most) {
            // A small house's pieces are small too, so there are still a few of them.
            int many = Math.clamp(wreck.could / 90, 3, 6) + random.nextInt(4), used = inPieces();
            double size = Mth.clamp(wreck.could / 2500.0, 0, 1);
            if (great) { many = Math.clamp(10 + wreck.could / 6000, 14, 60); size = 4; }
            for (int k = 0; k < (great ? 400 : 40) && many > 0 && (used < most * .65 || wreck.small.size() < 3) && !left.isEmpty(); k++) {
                int i = left.nextSetBit(random.nextInt(copy.size()));
                if (i < 0 || !whole(copy.state(i))) continue;
                int before = left.cardinality();
                if (piece(i, 1.05 + .5 * size + random.nextDouble() * (.4 + .6 * size))) many--;
                used += before - left.cardinality();
            }
        }

        /** A piece torn out round {@code i}, {@code r} blocks either way, turned how it fell; false if it is too little to be one. */
        boolean piece(int i, double r) {
            int x = copy.x(i), y = copy.y(i), z = copy.z(i), far = (int) Math.ceil(r), foot = copy.sy;
            BitSet about = new BitSet(), in = new BitSet();
            for (int dx = -far; dx <= far; dx++) for (int dy = -far; dy <= far; dy++) for (int dz = -far; dz <= far; dz++) {
                if (dx * dx + dy * dy + dz * dz > r * r + .3 || !copy.in(x + dx, y + dy, z + dz)) continue;
                int at = copy.index(x + dx, y + dy, z + dz);
                if (!left.get(at)) continue;
                about.set(at);
                int other = other(at);
                if (other >= 0 && left.get(other)) about.set(other);
            }
            // (Only what hangs together with it: the rest of what was near would hang in the air beside it.)
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            for (queue.enqueue(i), about.clear(i), in.set(i); !queue.isEmpty(); ) {
                int at = queue.dequeueInt();
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    if (!copy.in(copy.x(at) + dx, copy.y(at) + dy, copy.z(at) + dz)) continue;
                    int by = copy.index(copy.x(at) + dx, copy.y(at) + dy, copy.z(at) + dz);
                    if (about.get(by)) { about.clear(by); in.set(by); queue.enqueue(by); }
                }
            }
            boolean kept = fate(i) == Salvage.Fate.KEPT;
            if (!kept && in.cardinality() < 5) return false;
            for (int at = in.nextSetBit(0); at >= 0; at = in.nextSetBit(at + 1)) foot = Math.min(foot, copy.y(at));
            Rotation turn = Rotation.getRandom(random);
            List<Cell> cells = new ArrayList<>();
            for (int at = in.nextSetBit(0); at >= 0; at = in.nextSetBit(at + 1))
                cells.add(new Cell(new BlockPos(copy.x(at) - x, copy.y(at) - foot, copy.z(at) - z).rotate(turn), charred(at, in).rotate(turn), data(at)));
            cells.sort(Comparator.comparingInt(c -> c.at.getY()));
            left.andNot(in);
            // Clear of the big piece and of each other, as far as a few tries find.
            int px = 0, pz = 0, apart = great ? 5 + 2 * far : 6;
            for (int k = 0; k < 24; k++) {
                double a = thrown(1.6), near = Math.min((great ? wreck.reach + 4 : wreck.reach * 1.25) + 3 + far, most() - 8), d = near + random.nextDouble() * Math.min(wreck.reach + 9, most() - Math.min(far, 6) - near);
                px = Mth.clamp(within(Math.cos(a) * d), far + 2 - side(copy), side(copy) - far - 2); pz = Mth.clamp(within(Math.sin(a) * d), far + 2 - side(copy), side(copy) - far - 2);
                int fx = px, fz = pz;
                if (wreck.small.stream().noneMatch(p -> Math.abs(p.x - fx) < apart && Math.abs(p.z - fz) < apart)) break;
            }
            wreck.small.add(new Piece(cells, px, pz));
            return true;
        }

        /** Which way something is thrown: mostly on, the way it was going; {@code wide} radians either side, or now and then anywhere. */
        double thrown(double wide) { return random.nextFloat() < .25F ? random.nextDouble() * Math.PI * 2 : heading + (random.nextDouble() + random.nextDouble() - 1) * wide; }

        /** Loose blocks, thickest close by; most of a great build's lie about where they came off it. */
        void strew(int most) {
            IntArrayList from = new IntArrayList();
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                BlockState s = copy.state(i);
                if (whole(s) || s.getBlock() instanceof StairBlock || s.getBlock() instanceof SlabBlock) from.add(i);
            }
            for (int k = 0; k < most && !from.isEmpty(); k++) {
                int pick = random.nextInt(from.size()), i = from.getInt(pick), last = from.popInt();
                if (pick < from.size()) from.set(pick, last);
                BlockState s = random.nextFloat() < .22F ? burnt(copy.state(i)) : dry(copy.state(i));
                if (s.getBlock() instanceof SlabBlock) s = s.setValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM);
                else s = s.rotate(Rotation.getRandom(random));
                if (great && random.nextFloat() < .7F) fell(s, i); else loose(s, null);
            }
        }
    }
}
