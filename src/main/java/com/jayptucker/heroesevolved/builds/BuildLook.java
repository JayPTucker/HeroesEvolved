package com.jayptucker.heroesevolved.builds;

import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A build as it is seen in space and coming down out of the sky (docs/falling-builds.md): on its own piece of land, torn out
 * of the ground and rounded underneath. Only what can be seen from outside is in it (what is walled in is {@link #HIDDEN}).
 * Where that is more blocks than can be sent and drawn, its rooms are dark behind its windows; and where even that is, each
 * block of it stands for a cube of them, {@link #grain} on a side: a castle has a house's cost, and at the distance it is seen from nobody can tell. Worked out from a {@link BuildCopy}
 * alone, off the server's thread; sent as {@link #pack bytes}; drawn by {@code client/effects/setpiece/BuildModel}.
 */
public final class BuildLook {
    /** Something solid that nobody can see. */
    public static final int HIDDEN = 1;
    /** What every build adrift may come to together, the least and most for one, and the most along a side (in blocks as drawn). */
    static final int SKY_ALL = 900_000, SKY_LEAST = 40_000, SKY_MOST = 160_000, SKY_SIDE = 320;
    /** The same for the one coming down, which is seen from near by. */
    static final int FALL_MOST = 400_000, FALL_SIDE = 512;

    /** How far it reaches along each side, in real blocks. */
    public final int wide, tall, deep;
    /** How many real blocks along a side one of its own stands for. */
    public final int grain;
    /** Its blocks, as an index into {@link #states}: 0 is air, 1 {@link #HIDDEN}. */
    public final Cells cells;
    public final BlockState[] states;
    /** How many blocks of it are drawn. */
    public final int seen;
    /** The biome its grass and leaves are coloured by (its id, or -1), and its water. */
    public final int biome, water;
    /** How far its lowest block hangs below the ground it stood on, in real blocks (known only where it is made). */
    int hung;

    private BuildLook(int wide, int tall, int deep, int grain, Cells cells, BlockState[] states, int seen, int biome, int water) {
        this.wide = wide; this.tall = tall; this.deep = deep; this.grain = grain; this.cells = cells; this.states = states; this.seen = seen; this.biome = biome; this.water = water;
    }

    /** The land that comes with {@code copy} (x0, z0, x1, z1): its box's, or in a great box what lies round what is built. */
    private static int[] land(BuildCopy copy) {
        if (Math.max(copy.sx, copy.sz) <= BuildCopy.GREAT) return new int[]{0, 0, copy.sx - 1, copy.sz - 1};
        BuildCopy.Shape s = copy.shape();
        int more = Math.clamp(s.wide() / 10, 3, 14);
        return new int[]{Math.max(0, s.x0() - more), Math.max(0, s.z0() - more), Math.min(copy.sx - 1, s.x1() + more), Math.min(copy.sz - 1, s.z1() + more)};
    }

    /** How far {@code copy} reaches along each side as it is seen, its land with it. */
    static Vec3i extent(BuildCopy copy) {
        int[] land = land(copy);
        BuildCopy.Shape s = copy.shape();
        int wide = land[2] - land[0] + 1, deep = land[3] - land[1] + 1, low = s.land() < 0 ? s.y0() : Math.min(s.y0(), Math.max(s.land() - hangs(wide, deep), s.great() ? -under(copy, wide, deep) : 0));
        return new Vec3i(wide, Math.max(s.y1(), s.land() - 1) - low + 1, deep);
    }

    /** How deep the land hangs under the middle of a build whose land is so wide. */
    static int hangs(int sx, int sz) {
        int least = Math.min(sx, sz);
        return Math.round(least <= BuildCopy.GREAT ? Math.clamp(least * .3F, 3, 14) : Math.min(14 + (least - BuildCopy.GREAT) * .12F, 44));
    }

    /** How far below its box the land of a great one hangs: nobody marks the rock under a town, and its bottom would be as flat as a plate. */
    private static int under(BuildCopy copy, int wide, int deep) {
        BuildCopy.Shape s = copy.shape();
        if (!s.great() || s.land() < 0) return 0;
        return Math.max(0, Math.min(hangs(wide, deep) + 2 - s.land(), (Integer.MAX_VALUE - 64) / copy.sx / copy.sz - copy.sy - 1));
    }

    /** As it is seen adrift, one of {@code among}. */
    static BuildLook adrift(BuildCopy copy, RegistryAccess registries, int among) { return of(copy, registries, Math.clamp(SKY_ALL / Math.max(1, among), SKY_LEAST, SKY_MOST), SKY_SIDE); }
    /** As it is seen coming down. */
    static BuildLook falling(BuildCopy copy, RegistryAccess registries) { return of(copy, registries, FALL_MOST, FALL_SIDE); }

    /** {@code copy} in at most {@code most} blocks that can be seen, and at most {@code side} along a side. */
    static BuildLook of(BuildCopy copy, RegistryAccess registries, int most, int side) {
        var biomes = registries.registryOrThrow(Registries.BIOME);
        Biome here = copy.biome == null ? null : biomes.get(copy.biome);
        int biome = here == null ? -1 : biomes.getId(here), water = here == null ? 0x3F76E4 : here.getWaterColor();
        int under = under(copy, land(copy)[2] - land(copy)[0] + 1, land(copy)[3] - land(copy)[1] + 1);
        Cells whole = under > 0 ? hung(copy, under) : torn(copy);
        int[] b = {whole.sx, whole.sy, whole.sz, 0, 0, 0};
        whole.each((x, y, z, id) -> {
            b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
            b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
        });
        if (b[3] < b[0]) { b[0] = b[1] = b[2] = 0; }
        int wide = b[3] - b[0] + 1, tall = b[4] - b[1] + 1, deep = b[5] - b[2] + 1;
        BlockState[] states = new BlockState[copy.palette.size() + 1 + MADE];
        states[0] = Blocks.AIR.defaultBlockState();
        states[HIDDEN] = Blocks.STONE.defaultBlockState();
        // (The copy's first is air: the others move up by one, for the hidden one.)
        for (int i = 1; i < copy.palette.size(); i++) states[i + 1] = copy.palette.get(i);
        int dark = states.length - 1, rock = copy.palette.size() + 1;
        states[dark] = Blocks.BLACK_CONCRETE.defaultBlockState();
        boolean nether = copy.palette.stream().anyMatch(q -> q.is(Blocks.NETHERRACK)), end = copy.palette.stream().anyMatch(q -> q.is(Blocks.END_STONE));
        states[rock] = (nether ? Blocks.NETHERRACK : end ? Blocks.END_STONE : Blocks.STONE).defaultBlockState();
        states[rock + 1] = (nether ? Blocks.BLACKSTONE : end ? Blocks.END_STONE : Blocks.ANDESITE).defaultBlockState();
        states[rock + 2] = (nether ? Blocks.NETHERRACK : end ? Blocks.END_STONE : Blocks.DIRT).defaultBlockState();
        boolean[] solid = new boolean[states.length], full = new boolean[states.length];
        for (int i = 1; i < states.length; i++) { solid[i] = solid(states[i]); full[i] = solid[i] || full(states[i]); }
        for (int grain = Math.max(1, (Math.max(wide, Math.max(tall, deep)) + side - 1) / side); ; grain++) {
            Cells cells = grained(whole, b, wide, tall, deep, grain, full);
            BitSet open = open(cells, solid);
            int seen = seen(cells, open);
            if (seen > most) {
                open = open(cells, null);
                seen = darken(cells, open, solid, dark);
            }
            if (seen <= most || grain >= 64) {
                hide(cells, open);
                BuildLook look = new BuildLook(wide, tall, deep, grain, cells.pack(), states, seen, biome, water);
                look.hung = copy.shape().floor() + under - b[1];
                return look;
            }
        }
    }

    private static boolean solid(BlockState s) {
        try { return s.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); } catch (RuntimeException broken) { return false; }
    }
    private static boolean full(BlockState s) {
        try { return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); } catch (RuntimeException broken) { return false; }
    }

    /** Kinds of block that may be in it and weren't in the copy: rock, another rock, soil, and the dark behind windows. */
    private static final int MADE = 4;

    /**
     * A great build and the land under it, {@code under} blocks lower than its box: its edge follows what stands there and is
     * ragged, and from there in it hangs ever deeper, in crags, with rock made up below what was copied.
     */
    private static Cells hung(BuildCopy copy, int under) {
        int[] land = land(copy);
        int wide = land[2] - land[0] + 1, broad = land[3] - land[1] + 1, more = Math.clamp(copy.shape().wide() / 10, 3, 14), level = copy.shape().land(), rock = copy.palette.size() + 1;
        Cells out = new Cells(copy.sx, copy.sy + under, copy.sz);
        // How far each column is from anything built; then those that come, and how far in each of them is.
        float[] far = new float[wide * broad];
        for (int x = 0; x < wide; x++) for (int z = 0; z < broad; z++) far[x * broad + z] = stands(copy, land[0] + x, land[1] + z) ? 0 : 1e6F;
        spread(far, wide, broad, false);
        for (int x = 0; x < wide; x++) for (int z = 0; z < broad; z++) {
            double u = Math.abs((x + .5) / wide * 2 - 1), w = Math.abs((z + .5) / broad * 2 - 1), rough = Salvage.noise(x / 6.0, 0, z / 6.0, 17);
            int i = x * broad + z;
            far[i] = far[i] <= 1.5 || far[i] < more * (.35 + .65 * rough) || Math.pow(u, 3) + Math.pow(w, 3) < .8 + .2 * rough ? 1e6F : 0;
        }
        fill(far, wide, broad);
        spread(far, wide, broad, true);
        float deep = hangs(wide, broad), slope = Math.min(wide, broad) * .42F;
        for (int x = 0; x < wide; x++) for (int z = 0; z < broad; z++) {
            float in = far[x * broad + z];
            if (in <= 0) continue;
            int cx = land[0] + x, cz = land[1] + z, column = (cx * copy.sz + cz) * copy.sy, top = -1;
            for (int y = copy.sy - 1; y >= 0; y--) {
                int id = copy.cells.get(cx, y, cz);
                if (id == 0) continue;
                if (!copy.ground.get(column + y)) out.set(cx, y + under, cz, id + 1); else if (top < 0) top = y;
            }
            double q = Math.min(1, in / slope), crag = .5 * Salvage.noise(cx / 13.0, 0, cz / 13.0, 7) + .35 * Salvage.noise(cx / 5.0, 0, cz / 5.0, 9) + .15 * Salvage.noise(cx / 2.0, 0, cz / 2.0, 11);
            if (top < 0) top = level - 1;
            int low = Math.max(-under, Math.min(top - 1, (int) Math.round(level - 1 - deep * (1 - (1 - q) * (1 - q)) * (.45 + .75 * crag) - 3 * crag)));
            for (int y = top; y >= low; y--) {
                if (y >= 0) { if (copy.ground.get(column + y)) out.set(cx, y + under, cz, copy.cells.get(cx, y, cz) + 1); continue; }
                out.set(cx, y + under, cz, top - y < 4 ? rock + 2 : Salvage.noise(cx / 7.0, y / 4.0, cz / 7.0, 13) > .64 ? rock + 1 : rock);
            }
        }
        return out;
    }

    /** What of the land left out (0) lies inside of what comes, a square in a town, comes too. */
    private static void fill(float[] far, int wide, int broad) {
        BitSet out = new BitSet(wide * broad);
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        for (int i = 0; i < wide * broad; i++) if (far[i] == 0 && (i < broad || i >= (wide - 1) * broad || i % broad == 0 || i % broad == broad - 1)) { out.set(i); queue.enqueue(i); }
        while (!queue.isEmpty()) {
            int i = queue.dequeueInt(), z = i % broad;
            for (int k = 0; k < 4; k++) {
                int to = i + (k == 0 ? 1 : k == 1 ? -1 : k == 2 ? broad : -broad);
                if (k == 0 && z == broad - 1 || k == 1 && z == 0 || to < 0 || to >= wide * broad || far[to] != 0 || out.get(to)) continue;
                out.set(to);
                queue.enqueue(to);
            }
        }
        for (int i = 0; i < wide * broad; i++) if (far[i] == 0 && !out.get(i)) far[i] = 1e6F;
    }

    private static boolean stands(BuildCopy copy, int x, int z) {
        int column = (x * copy.sz + z) * copy.sy;
        for (int y = copy.sy - 1; y >= 0; y--) if (copy.cells.get(x, y, z) != 0) return !copy.ground.get(column + y);
        return false;
    }

    /** Each of {@code far}, by columns, becomes no further than its neighbours are and the way from them; and, if so asked, than the edge is. */
    static void spread(float[] far, int wide, int broad, boolean edge) {
        for (int pass = 0; pass < 2; pass++) for (int a = 0; a < wide; a++) for (int b = 0; b < broad; b++) {
            int by = pass == 0 ? -1 : 1, x = pass == 0 ? a : wide - 1 - a, z = pass == 0 ? b : broad - 1 - b, i = x * broad + z;
            float d = far[i];
            boolean before = x + by >= 0 && x + by < wide;
            if (before) d = Math.min(d, far[i + by * broad] + 1); else if (edge) d = Math.min(d, 1);
            if (z + by >= 0 && z + by < broad) d = Math.min(d, far[i + by] + 1); else if (edge) d = Math.min(d, 1);
            for (int k = -1; k <= 1; k += 2) if (before && z + k >= 0 && z + k < broad) d = Math.min(d, far[i + by * broad + k] + 1.414F);
            far[i] = d;
        }
    }

    /** The build and what of the land is torn out with it (indexes as in the copy's palette, one up). */
    private static Cells torn(BuildCopy copy) {
        int[] land = land(copy);
        int sy = copy.sy, wide = land[2] - land[0] + 1, broad = land[3] - land[1] + 1;
        Cells out = new Cells(copy.sx, sy, copy.sz);
        float deep = hangs(wide, broad);
        for (int x = land[0]; x <= land[2]; x++) for (int z = land[1]; z <= land[3]; z++) {
            double u = Math.abs((x - land[0] + .5) / wide * 2 - 1), w = Math.abs((z - land[1] + .5) / broad * 2 - 1), r = Math.pow(Math.pow(u, 2.6) + Math.pow(w, 2.6), 1 / 2.6);
            double left = deep * (1 - r * r) + 1.6 * (Salvage.noise(x / 2.5, 0, z / 2.5, 5) - .5);
            int top = -1, column = (x * copy.sz + z) * sy;
            boolean stands = false;
            for (int y = sy - 1; y >= 0; y--) {
                int id = copy.cells.get(x, y, z);
                if (id == 0) continue;
                if (!copy.ground.get(column + y)) { stands = true; out.set(x, y, z, id + 1); continue; }
                if (top < 0) top = y;
                if (top - y < Math.max(left, stands ? 1 : 0)) out.set(x, y, z, id + 1);
            }
        }
        return out;
    }

    /** What lies from {@code b} on, each cube of {@code grain} blocks a side as one: what there is most of in it, if there is enough of anything for a wall. */
    private static Cells grained(Cells whole, int[] b, int wide, int tall, int deep, int grain, boolean[] full) {
        int gx = (wide + grain - 1) / grain, gy = (tall + grain - 1) / grain, gz = (deep + grain - 1) / grain;
        Cells out = new Cells(gx, gy, gz);
        if (grain == 1) {
            whole.each((x, y, z, id) -> out.set(x - b[0], y - b[1], z - b[2], id));
            return out;
        }
        Int2IntOpenHashMap many = new Int2IntOpenHashMap();
        double enough = .45 * grain * grain;
        for (int x = 0; x < gx; x++) for (int z = 0; z < gz; z++) for (int y = 0; y < gy; y++) {
            many.clear();
            int n = 0, best = 0, weighs = 0;
            for (int dx = 0; dx < grain; dx++) for (int dz = 0; dz < grain; dz++) for (int dy = 0; dy < grain; dy++) {
                int id = whole.or0(b[0] + x * grain + dx, b[1] + y * grain + dy, b[2] + z * grain + dz);
                if (id == 0) continue;
                n++;
                int weight = full[id] ? 2 : 1, now = many.addTo(id, weight) + weight;
                if (now > weighs) { weighs = now; best = id; }
            }
            if (n >= enough) out.set(x, y, z, best);
        }
        return out;
    }

    /** Where the open air reaches (a layer of it lies all round the cells): on through whatever isn't {@code solid}, or no further than the first block of any kind if that is null. What stops it is in it. */
    private static BitSet open(Cells cells, boolean @Nullable [] solid) {
        int sx = cells.sx, sy = cells.sy, sz = cells.sz, py = sy + 2, pz = sz + 2;
        BitSet open = new BitSet();
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        open.set(0);
        queue.enqueue(0);
        int[] step = {1, -1, py, -py, py * pz, -py * pz};
        while (!queue.isEmpty()) {
            int i = queue.dequeueInt(), column = i / py, y = i - column * py, z = column % pz, x = column / pz;
            for (int k = 0; k < 6; k++) {
                int ax = x + (k == 4 ? 1 : k == 5 ? -1 : 0), ay = y + (k == 0 ? 1 : k == 1 ? -1 : 0), az = z + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (ax < 0 || ay < 0 || az < 0 || ax > sx + 1 || ay > sy + 1 || az > sz + 1) continue;
                int to = i + step[k];
                if (open.get(to)) continue;
                open.set(to);
                int id = cells.or0(ax - 1, ay - 1, az - 1);
                if (solid == null ? id == 0 : !solid[id]) queue.enqueue(to);
            }
        }
        return open;
    }

    private static boolean reached(Cells cells, BitSet open, int x, int y, int z) { return open.get(((x + 1) * (cells.sz + 2) + z + 1) * (cells.sy + 2) + y + 1); }

    /** How many blocks the open air reaches. */
    private static int seen(Cells cells, BitSet open) {
        int[] seen = new int[1];
        cells.each((x, y, z, id) -> { if (reached(cells, open, x, y, z)) seen[0]++; });
        return seen[0];
    }

    /** Whatever is behind a window or a door it doesn't reach past is made dark; how many blocks can be seen then. */
    private static int darken(Cells cells, BitSet open, boolean[] solid, int dark) {
        IntArrayList behind = new IntArrayList();
        int[] seen = new int[1];
        cells.each((x, y, z, id) -> {
            if (!reached(cells, open, x, y, z)) return;
            seen[0]++;
            if (solid[id]) return;
            for (Direction d : Direction.values()) {
                int ax = x + d.getStepX(), ay = y + d.getStepY(), az = z + d.getStepZ();
                if (cells.in(ax, ay, az) && !reached(cells, open, ax, ay, az)) behind.add(cells.index(ax, ay, az));
            }
        });
        for (int i : behind) {
            int x = cells.x(i), y = cells.y(i), z = cells.z(i);
            open.set(((x + 1) * (cells.sz + 2) + z + 1) * (cells.sy + 2) + y + 1);
            if (cells.get(i) != dark) seen[0]++;
            cells.set(x, y, z, dark);
        }
        return seen[0];
    }

    /** Whatever it doesn't reach is {@link #HIDDEN}, rooms and all. */
    private static void hide(Cells cells, BitSet open) {
        for (int x = 0; x < cells.sx; x++) for (int z = 0; z < cells.sz; z++) for (int y = 0; y < cells.sy; y++) if (!reached(cells, open, x, y, z)) cells.set(x, y, z, HIDDEN);
    }

    // ------------------------------------------------------------------
    // Sending it
    // ------------------------------------------------------------------

    public byte[] pack() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        for (int n : new int[]{wide, tall, deep, grain, cells.sx, cells.sy, cells.sz, seen, biome + 1, water, states.length}) buf.writeVarInt(n);
        for (BlockState s : states) buf.writeVarInt(Block.getId(s));
        int last = -1, run = 0;
        for (int x = 0; x < cells.sx; x++) for (int z = 0; z < cells.sz; z++) for (int y = 0; y < cells.sy; y++) {
            int id = cells.get(x, y, z);
            if (id == last) { run++; continue; }
            if (run > 0) { buf.writeVarInt(run); buf.writeVarInt(last); }
            last = id;
            run = 1;
        }
        buf.writeVarInt(run);
        buf.writeVarInt(last);
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try {
            deflater.setInput(buf.array(), buf.arrayOffset(), buf.readableBytes());
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(buf.readableBytes() / 3 + 64);
            byte[] some = new byte[1 << 14];
            while (!deflater.finished()) out.write(some, 0, deflater.deflate(some));
            return out.toByteArray();
        } finally { deflater.end(); }
    }

    /** What {@link #pack} made. Throws if it isn't that. */
    public static BuildLook read(byte[] bytes) {
        Inflater inflater = new Inflater();
        ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length * 4);
        try {
            inflater.setInput(bytes);
            byte[] some = new byte[1 << 14];
            while (!inflater.finished()) {
                int n = inflater.inflate(some);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary()) || out.size() > 1 << 28) throw new IllegalArgumentException("Bad build");
                out.write(some, 0, n);
            }
        } catch (DataFormatException broken) {
            throw new IllegalArgumentException("Bad build", broken);
        } finally { inflater.end(); }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(out.toByteArray()));
        int wide = buf.readVarInt(), tall = buf.readVarInt(), deep = buf.readVarInt(), grain = Math.max(1, buf.readVarInt()), sx = buf.readVarInt(), sy = buf.readVarInt(), sz = buf.readVarInt();
        if (sx > 1024 || sy > 1024 || sz > 1024 || !Cells.fits(sx, sy, sz)) throw new IllegalArgumentException("Bad build");
        int seen = buf.readVarInt(), biome = buf.readVarInt() - 1, water = buf.readVarInt();
        BlockState[] states = new BlockState[Math.clamp(buf.readVarInt(), 2, 0x10000)];
        for (int i = 0; i < states.length; i++) states[i] = Block.stateById(buf.readVarInt());
        Cells cells = new Cells(sx, sy, sz);
        for (int at = 0, all = cells.size(); at < all; ) {
            int run = buf.readVarInt(), id = buf.readVarInt();
            if (run <= 0 || run > all - at || id < 0 || id >= states.length) throw new IllegalArgumentException("Bad build");
            cells.fill(at, run, id);
            at += run;
        }
        return new BuildLook(wide, tall, deep, grain, cells.pack(), states, seen, biome, water);
    }

    /** Some of the whole blocks that can be seen of it, to come off it: at most {@code most}, always the same ones. */
    public List<BlockState> chips(int most) {
        IntArrayList from = new IntArrayList();
        cells.each((x, y, z, id) -> { if (id != HIDDEN && (from.size() < 4096 || (x * 31 + y * 17 + z * 7) % 97 == 0) && from.size() < 20_000) from.add(id); });
        List<BlockState> out = new ArrayList<>();
        Random random = new Random(17);
        for (int i = 0; i < 2000 && out.size() < most && !from.isEmpty(); i++) {
            BlockState s = states[from.getInt(random.nextInt(from.size()))];
            if (full(s)) out.add(s);
        }
        return out;
    }
}
