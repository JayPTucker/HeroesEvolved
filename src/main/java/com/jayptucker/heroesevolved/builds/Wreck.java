package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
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
 */
public final class Wreck {
    /**
     * How much of a build comes, counted against every block of it, those that never can too: enough over the half that must
     * survive (the user, December 23, 2026) that half is still itself with the charred ones left out. And how much of that
     * is in the big piece.
     */
    public static final float SHARE = .6F, WHOLE = .75F;
    /** The most blocks round the big piece: a bigger build keeps more of itself whole instead. */
    static final int MOST_ROUND = 3000;
    /** At most this many parts that never touched each other make up the big piece. */
    static final int MOST_PARTS = 40;
    /** At most this many small pieces are kept for the signs, banners, heads and chests that aren't in the big one (chests past it lie loose). */
    static final int MOST_KEEPSAKES = 24;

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

    /** How far from its middle a build's wreck may lie. */
    static int round(BuildCopy copy) { return Math.max(copy.sx, copy.sz) / 2 + 24; }

    // ------------------------------------------------------------------

    private static final class Breaking {
        final Wreck wreck = new Wreck();
        final BuildCopy copy;
        final RandomSource random;
        final NewWorldGen.Rules rules;
        final Salvage.Fate[] fates;
        final double heading;
        final int seed;
        /** What could come and isn't placed yet, and what is in the big piece. */
        final BitSet left = new BitSet(), big = new BitSet();
        /** What is in every chest that came. */
        final List<CompoundTag> stores = new ArrayList<>();
        int hx, hy, hz;

        Breaking(BuildCopy copy, NewWorldGen.Rules rules, long seed, double heading) {
            this.copy = copy;
            this.random = RandomSource.create(seed);
            this.seed = (int) (seed ^ seed >>> 32);
            this.heading = heading;
            this.rules = rules;
            this.fates = Salvage.fates(copy, rules);
            for (int i = 0; i < copy.size(); i++) if (copy.built(i) && comes(i)) left.set(i);
            wreck.could = left.cardinality();
            if (wreck.could == 0) return;
            filler();
            heart();
            int coming = coming(copy.blocks(), wreck.could);
            choose(Math.max(1, coming - Math.min(MOST_ROUND, Math.round(coming * (1 - WHOLE)))));
            settle();
            int round = Math.max(0, coming - big.cardinality());
            keepsakes();
            pieces(round);
            // (A house full of beds and signs spends it all on those: some of it is always strewn.)
            strew(Math.max(Math.round(round * .3F), round - inPieces()));
            chests();
            wreck.inside = Stores.burn(stores, Stores.share(), rules, random);
        }

        int inPieces() { return wreck.small.stream().mapToInt(p -> p.cells.size()).sum(); }

        Salvage.Fate fate(int i) { return fates[copy.cells[i] & 0xFFFF]; }
        boolean comes(int i) { Salvage.Fate f = fate(i); return f == Salvage.Fate.MAY || f == Salvage.Fate.KEPT; }

        void filler() {
            Map<BlockState, Integer> many = new HashMap<>();
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) many.merge(copy.state(i), 1, Integer::sum);
            many.entrySet().stream().filter(e -> whole(e.getKey()) && !(e.getKey().getBlock() instanceof net.minecraft.world.level.block.FallingBlock))
                    .max(Map.Entry.comparingByValue()).ifPresent(e -> wreck.filler = e.getKey());
        }

        static boolean whole(BlockState s) { return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !s.hasBlockEntity(); }

        /** Where the big piece holds together: the bed with the most round it, or else the thickest of it, low down. */
        void heart() {
            int[] near = new int[((copy.sx >> 2) + 1) * ((copy.sy >> 2) + 1) * ((copy.sz >> 2) + 1)];
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) near[box(copy.x(i) >> 2, copy.y(i) >> 2, copy.z(i) >> 2)]++;
            double best = -1;
            boolean bed = false;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                boolean is = copy.state(i).getBlock() instanceof BedBlock;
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
            double dx = x - hx, dy = (y - hy) * (y < hy ? .6 : 1.1), dz = z - hz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz) + 5 * Salvage.noise(x / 3.0, y / 3.0, z / 3.0, seed) + 1.2 * Salvage.noise(x, y, z, seed + 7);
        }

        /**
         * The big piece: what lies nearest the heart and hangs together with it. If that is all there is of it (a box with
         * several houses in it), the next nearest comes too, as a part of its own.
         */
        void choose(int most) {
            int[] far = new int[copy.size()];
            long[] order = new long[wreck.could];
            int n = 0;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                far[i] = (int) Math.round(far(copy.x(i), copy.y(i), copy.z(i)) * 1000);
                order[n++] = (long) far[i] << 32 | i;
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
                    parts.add(new BitSet());
                }
                int at = (int) next.dequeueLong(), x = copy.x(at), y = copy.y(at), z = copy.z(at);
                parts.getLast().set(at);
                furthest = Math.max(furthest, far[at]);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    if (!copy.in(x + dx, y + dy, z + dz)) continue;
                    int by = copy.index(x + dx, y + dy, z + dz);
                    if (!left.get(by) || seen.get(by)) continue;
                    seen.set(by);
                    next.enqueue((long) far[by] << 32 | by);
                }
            }
            // (Things that stand on each other come together: both halves of a door or a bed.)
            for (BitSet part : parts) for (int i = part.nextSetBit(0); i >= 0; i = part.nextSetBit(i + 1)) { int other = other(i); if (other >= 0 && left.get(other)) part.set(other); }
            for (BitSet part : parts) big.or(part);
            left.andNot(big);
            edge = furthest / 1000.0;
        }
        /** What the big piece is made of: one part, or several that never touched each other. */
        final List<BitSet> parts = new ArrayList<>();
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

        /** The big piece as it lies: its foot on the ground, and its far end broken off, dropped and slid out by a block or two. */
        void settle() {
            int x0 = 64, x1 = 0, z0 = 64, z1 = 0, foot = 64;
            BitSet over = new BitSet();
            for (int i = big.nextSetBit(0); i >= 0; i = big.nextSetBit(i + 1)) {
                x0 = Math.min(x0, copy.x(i)); x1 = Math.max(x1, copy.x(i)); z0 = Math.min(z0, copy.z(i)); z1 = Math.max(z1, copy.z(i));
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (copy.in(copy.x(i) + dx, 0, copy.z(i) + dz)) over.set(copy.index(copy.x(i) + dx, 0, copy.z(i) + dz));
            }
            int[] fell = drop();
            for (int i = parts.getFirst().nextSetBit(0); i >= 0; i = parts.getFirst().nextSetBit(i + 1)) foot = Math.min(foot, copy.y(i));
            int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
            wreck.reach = Math.max(1, Math.max(x1 - x0, z1 - z0) / 2 + 1);
            // It breaks across its longer side, at the end the heart isn't at.
            boolean along = x1 - x0 >= z1 - z0;
            int length = along ? x1 - x0 + 1 : z1 - z0 + 1, start = along ? x0 : z0, heart = (along ? hx : hz) - start;
            boolean high = heart * 2 <= length;
            int cut = length < 6 ? length + 1 : Math.max(2, Math.round(length * .36F)), second = length < 14 ? 0 : Math.max(2, Math.round(length * .15F));
            Set<BlockPos> taken = new HashSet<>();
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                int k = (along ? x : z) - start, end = high ? length - 1 - k : k;
                // The break itself wanders by a block.
                end += Salvage.noise(x / 2.0, 0, z / 2.0, seed + 3) > .5 ? 1 : 0;
                int down = end < second ? 2 : end < cut && cut <= length ? 1 : 0, out = down == 2 ? 1 : 0;
                for (int y = 0; y < copy.sy; y++) {
                    int i = copy.index(x, y, z);
                    BlockPos at = new BlockPos(x - mx + (along ? high ? out : -out : 0), y - foot - down, z - mz + (along ? 0 : high ? out : -out));
                    if (big.get(i)) { at = at.below(fell[part(i)]); if (taken.add(at)) wreck.big.add(new Cell(at, charred(i, big), data(i))); }
                    else if (y > foot && y < foot + 12 && over.get(copy.index(x, 0, z)) && !copy.built(i) && !copy.ground.get(i) && far(x, y, z) < edge) wreck.rooms.add(at);
                }
            }
            wreck.rooms.removeIf(taken::contains);
            wreck.big.sort(Comparator.comparingInt(c -> c.at.getY()));
        }

        int part(int i) { for (int k = 0; k < parts.size(); k++) if (parts.get(k).get(i)) return k; return 0; }

        /** How far down each part comes to rest beside the first: to its foot, or onto whatever of the others is under it. */
        int[] drop() {
            int[] fell = new int[parts.size()];
            if (fell.length == 1) return fell;
            int foot = foot(parts.getFirst());
            BitSet lies = new BitSet();
            lies.or(parts.getFirst());
            for (int k = 1; k < fell.length; k++) {
                BitSet part = parts.get(k);
                int d = Math.max(0, foot(part) - foot);
                while (d > 0 && !clear(part, d, lies)) d--;
                fell[k] = d;
                for (int i = part.nextSetBit(0); i >= 0; i = part.nextSetBit(i + 1)) if (copy.y(i) >= d) lies.set(i - d);
            }
            return fell;
        }

        int foot(BitSet part) {
            int foot = 64;
            for (int i = part.nextSetBit(0); i >= 0; i = part.nextSetBit(i + 1)) foot = Math.min(foot, copy.y(i));
            return foot;
        }

        /** Whether {@code part}, {@code d} lower, is clear of what lies there (a cell's index goes up by one with its height). */
        boolean clear(BitSet part, int d, BitSet lies) {
            for (int i = part.nextSetBit(0); i >= 0; i = part.nextSetBit(i + 1)) if (lies.get(i - d)) return false;
            return true;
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
            for (boolean chests : new boolean[]{false, true})
                for (int i = left.nextSetBit(0); i >= 0 && wreck.small.size() < MOST_KEEPSAKES; i = left.nextSetBit(i + 1))
                    if (fate(i) == Salvage.Fate.KEPT && Stores.is(copy.state(i)) == chests) piece(i, 1.5);
        }

        /** The chests there was no piece for, on their own. Last, so nothing lies on them. */
        void chests() {
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                BlockState s = copy.state(i);
                if (fate(i) != Salvage.Fate.KEPT || !Stores.is(s)) continue;
                if (s.getBlock() instanceof ChestBlock) s = s.setValue(ChestBlock.TYPE, ChestType.SINGLE);
                loose(dry(s).rotate(Rotation.getRandom(random)), data(i));
                left.clear(i);
            }
        }

        /** The furthest anything is thrown: no further than the ground {@link BuildFalls} looked over. */
        double most() { return round(copy) - 2; }

        void loose(BlockState s, @Nullable CompoundTag data) {
            double a = thrown(1.9), near = wreck.reach * .85, d = near + Math.pow(random.nextDouble(), 1.7) * Math.min(wreck.reach * 1.2 + 14, most() - near);
            wreck.loose.add(new Loose(s, (int) Math.round(Math.cos(a) * d), (int) Math.round(Math.sin(a) * d), data));
        }

        void pieces(int most) {
            // A small house's pieces are small too, so there are still a few of them.
            int many = Math.clamp(wreck.could / 90, 3, 6) + random.nextInt(4), used = inPieces();
            double size = Mth.clamp(wreck.could / 2500.0, 0, 1);
            for (int k = 0; k < 40 && many > 0 && (used < most * .65 || wreck.small.size() < 3) && !left.isEmpty(); k++) {
                int i = left.nextSetBit(random.nextInt(copy.size()));
                if (i < 0 || !whole(copy.state(i))) continue;
                int before = left.cardinality();
                if (piece(i, 1.05 + .5 * size + random.nextDouble() * (.4 + .6 * size))) many--;
                used += before - left.cardinality();
            }
        }

        /** A piece torn out round {@code i}, {@code r} blocks either way, turned how it fell; false if it is too little to be one. */
        boolean piece(int i, double r) {
            int x = copy.x(i), y = copy.y(i), z = copy.z(i), far = (int) Math.ceil(r), foot = 64;
            BitSet in = new BitSet();
            for (int dx = -far; dx <= far; dx++) for (int dy = -far; dy <= far; dy++) for (int dz = -far; dz <= far; dz++) {
                if (dx * dx + dy * dy + dz * dz > r * r + .3 || !copy.in(x + dx, y + dy, z + dz)) continue;
                int at = copy.index(x + dx, y + dy, z + dz);
                if (!left.get(at)) continue;
                in.set(at);
                int other = other(at);
                if (other >= 0 && left.get(other)) in.set(other);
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
            int px = 0, pz = 0;
            for (int k = 0; k < 24; k++) {
                double a = thrown(1.6), near = Math.min(wreck.reach * 1.25 + 3 + far, most() - 8), d = near + random.nextDouble() * Math.min(wreck.reach + 9, most() - near);
                px = (int) Math.round(Math.cos(a) * d); pz = (int) Math.round(Math.sin(a) * d);
                int fx = px, fz = pz;
                if (wreck.small.stream().noneMatch(p -> Math.abs(p.x - fx) < 6 && Math.abs(p.z - fz) < 6)) break;
            }
            wreck.small.add(new Piece(cells, px, pz));
            return true;
        }

        /** Which way something is thrown: mostly on, the way it was going; {@code wide} radians either side, or now and then anywhere. */
        double thrown(double wide) { return random.nextFloat() < .25F ? random.nextDouble() * Math.PI * 2 : heading + (random.nextDouble() + random.nextDouble() - 1) * wide; }

        /** Loose blocks, thickest close by. */
        void strew(int most) {
            List<Integer> from = new ArrayList<>();
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                BlockState s = copy.state(i);
                if (whole(s) || s.getBlock() instanceof StairBlock || s.getBlock() instanceof SlabBlock) from.add(i);
            }
            for (int k = 0; k < most && !from.isEmpty(); k++) {
                int pick = random.nextInt(from.size()), i = from.get(pick);
                from.set(pick, from.getLast());
                from.removeLast();
                BlockState s = random.nextFloat() < .22F ? burnt(copy.state(i)) : dry(copy.state(i));
                if (s.getBlock() instanceof SlabBlock) s = s.setValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM);
                else s = s.rotate(Rotation.getRandom(random));
                loose(s, null);
            }
        }
    }
}
