package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.network.LiePayload;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * A false piece of the world: which blocks a False Front shows and where. No block is ever placed. What believes in it finds
 * its cells in its way and can't see past it; whoever touches it finds out. Nothing false covers anything a player might
 * need to find ({@link #guarded}).
 */
final class Picture {
    static final LiePayload.Blocks NONE = LiePayload.NOTHING;

    final List<BlockPos> places = new ArrayList<>();
    final List<BlockState> states = new ArrayList<>();
    /** Where a believer can't walk; what they can't see through; what has to be touched. */
    final LongSet stops = new LongOpenHashSet();
    final List<AABB> hides = new ArrayList<>(), touch = new ArrayList<>();
    double wide = 5, high = 3;
    int refused;
    /** Whether whoever is standing in it is on its owner's business and touches nothing. */
    boolean painted;

    LiePayload.Blocks wire() {
        if (places.isEmpty()) return NONE;
        BlockPos corner = places.getFirst();
        return new LiePayload.Blocks(corner, places.stream().map(at -> at.subtract(corner)).toList(), states);
    }
    List<AABB> touch(Vec3 at) { return touch; }

    boolean blocks(int x, int y, int z) { return stops.contains(BlockPos.asLong(x, y, z)); }
    /** Whether a look from one place to another meets it. */
    boolean between(Vec3 from, Vec3 to) {
        for (AABB box : hides) if (!box.contains(from) && !box.contains(to) && box.clip(from, to).isPresent()) return true;
        return false;
    }

    /** What nothing false may be put over: doors, chests, beds, signs, bells, lava and fire. */
    static boolean guarded(Level level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof AbstractChestBlock<?> || s.getBlock() instanceof ShulkerBoxBlock
                || s.getBlock() instanceof BedBlock || s.getBlock() instanceof SignBlock || s.getBlock() instanceof BellBlock || s.is(BlockTags.FIRE) || s.is(BlockTags.ALL_SIGNS) || level.getFluidState(at).is(FluidTags.LAVA);
    }
    private static boolean near(Level level, BlockPos at) {
        if (guarded(level, at)) return true;
        for (Direction side : Direction.values()) if (guarded(level, at.relative(side))) return true;
        return false;
    }
    /** Whether something it may not cover has turned up under it. */
    boolean spoiled(Level level) { for (BlockPos at : places) if (level.isLoaded(at) && guarded(level, at)) return true; return false; }

    /** One block of it, where there is room for one. */
    private boolean put(Level level, BlockPos at, BlockState state) {
        if (!level.isLoaded(at) || !level.getBlockState(at).canBeReplaced()) return false;
        if (near(level, at)) { refused++; return false; }
        places.add(at.immutable()); states.add(state);
        return true;
    }
    private void solid(Level level, BlockPos at, BlockState state) { if (put(level, at, state)) stops.add(at.asLong()); }
    boolean refused() { return places.size() < 3 || refused > places.size(); }

    // ---- What it is made of

    /** What a wall is made of, from what was looked at: a bank of earth keeps its grass on top. */
    private static BlockState row(BlockState of, int up, int high) {
        if (of.is(Blocks.GRASS_BLOCK) || of.is(Blocks.PODZOL) || of.is(Blocks.MYCELIUM)) return up == high - 1 ? of : Blocks.DIRT.defaultBlockState();
        if (of.is(BlockTags.SAND)) return of.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState();
        return of;
    }

    /** The ground under {@code at}, or the lowest place a wall could stand near it. */
    static BlockPos footing(Level level, BlockPos at) {
        BlockPos p = at;
        for (int i = 0; i < 5 && !level.getBlockState(p).canBeReplaced(); i++) p = p.above();
        for (int i = 0; i < 6 && level.getBlockState(p.below()).canBeReplaced(); i++) p = p.below();
        return p;
    }

    /** A wall across the way {@code to} points, standing on the ground block by block. With Long Front its ends turn back round its owner. */
    static Picture wall(Level level, BlockPos middle, Direction to, BlockState of, boolean longer) {
        Picture w = new Picture();
        w.high = WALL_HIGH; w.wide = longer ? LONG_WIDE : WALL_WIDE;
        Direction side = to.getClockWise();
        w.run(level, middle, side, -2, 2, of);
        if (longer) {
            BlockPos right = middle.relative(side, 3), left = middle.relative(side, -3);
            w.run(level, right, to.getOpposite(), 0, 4, of);
            w.run(level, left, to.getOpposite(), 0, 4, of);
        }
        return w;
    }
    private void run(Level level, BlockPos middle, Direction side, int from, int to, BlockState of) {
        AABB all = null;
        for (int i = from; i <= to; i++) {
            BlockPos foot = footing(level, middle.relative(side, i));
            // It stays with the ground, and never leaves the rest of itself.
            if (Math.abs(foot.getY() - middle.getY()) > 2) foot = foot.atY(middle.getY());
            for (int up = 0; up < WALL_HIGH; up++) solid(level, foot.above(up), row(of, up, WALL_HIGH));
            AABB box = new AABB(foot).expandTowards(0, WALL_HIGH - 1, 0);
            all = all == null ? box : all.minmax(box);
        }
        if (all == null) return;
        hides.add(all);
        touch.add(side.getAxis() == Direction.Axis.X ? all.deflate(0, 0, .3) : all.deflate(.3, 0, 0));
    }

    private record Timber(BlockState post, BlockState base, BlockState wall, BlockState roof, BlockState ridge, BlockState pane, BlockState door) {}
    private static Timber timber(Level level, BlockPos under) {
        BlockState ground = level.getBlockState(under);
        if (ground.is(BlockTags.SAND)) return new Timber(Blocks.CHISELED_SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.SANDSTONE_STAIRS.defaultBlockState(), Blocks.SANDSTONE_SLAB.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.JUNGLE_PLANKS.defaultBlockState());
        if (level.dimension() == Level.NETHER) return new Timber(Blocks.POLISHED_BASALT.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.NETHER_BRICKS.defaultBlockState(), Blocks.NETHER_BRICK_STAIRS.defaultBlockState(), Blocks.NETHER_BRICK_SLAB.defaultBlockState(), Blocks.RED_STAINED_GLASS.defaultBlockState(), Blocks.CRIMSON_PLANKS.defaultBlockState());
        if (ground.is(BlockTags.SNOW) || level.getBiome(under).value().coldEnoughToSnow(under)) return new Timber(Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.DARK_OAK_STAIRS.defaultBlockState(), Blocks.DARK_OAK_SLAB.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        return new Timber(Blocks.OAK_LOG.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(), Blocks.SPRUCE_STAIRS.defaultBlockState(), Blocks.SPRUCE_SLAB.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
    }

    /** A small house round {@code middle}: {@code half} blocks from its middle to its walls, {@code high} up to the eaves, its front the way {@code front} looks. */
    static Picture house(Level level, BlockPos middle, int half, int high, Direction front) {
        Picture w = new Picture();
        w.wide = half * 2 + 1; w.high = high + half;
        Timber of = timber(level, middle.below());
        Direction side = front.getClockWise();
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            boolean ends = Math.abs(x) == half, faces = Math.abs(z) == half;
            if (!ends && !faces) continue;
            for (int up = 0; up < high; up++) {
                boolean post = ends && faces, door = z == half && x == 0 && up < 2, pane = !post && !door && up == Math.min(high - 2, 1) && (ends ? Math.abs(z) <= Math.max(0, half - 3) : Math.abs(x) == Math.max(1, half - 1) || half > 2 && Math.abs(x) == half - 2);
                BlockState state = post ? of.post : door ? of.door : pane ? of.pane : up == 0 ? of.base : of.wall;
                w.solid(level, middle.relative(side, x).relative(front, z).above(up), state);
            }
        }
        // A pitched roof, its ridge along the front, with the gables filled in under it.
        for (int k = 0; k <= half + 1; k++) {
            int z = half + 1 - k, y = high - 1 + k;
            for (int x = -half - 1; x <= half + 1; x++) {
                BlockPos at = middle.relative(side, x).above(y);
                if (z == 0) { w.put(level, at, of.ridge); continue; }
                w.put(level, at.relative(front, z), of.roof.setValue(StairBlock.FACING, front.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM));
                w.put(level, at.relative(front, -z), of.roof.setValue(StairBlock.FACING, front).setValue(StairBlock.HALF, Half.BOTTOM));
            }
            if (k > 0) for (int x : new int[]{-half, half}) for (int in = -z + 1; in < z; in++) w.put(level, middle.relative(side, x).relative(front, in).above(y), of.wall);
        }
        AABB all = new AABB(middle).inflate(half, 0, half).expandTowards(0, high + half, 0);
        w.hides.add(all);
        for (Direction to : Direction.Plane.HORIZONTAL) {
            Direction across = to.getClockWise();
            AABB face = new AABB(middle.relative(to, half).relative(across, -half)).minmax(new AABB(middle.relative(to, half).relative(across, half))).expandTowards(0, high - 1, 0);
            w.touch.add(to.getAxis() == Direction.Axis.X ? face.deflate(.3, 0, 0) : face.deflate(0, 0, .3));
        }
        return w;
    }

    /** A little hill over {@code middle}, made of the ground there. */
    static Picture hill(Level level, BlockPos middle) {
        Picture w = new Picture();
        w.wide = 6; w.high = 3;
        BlockState ground = level.getBlockState(middle.below());
        BlockState top = ground.isAir() || !ground.isSolidRender(level, middle.below()) ? Blocks.GRASS_BLOCK.defaultBlockState() : ground, under = row(top, 0, 2);
        int[] rings = {3, 3, 2, 1};
        for (int up = 0; up < rings.length; up++) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            double r = Math.hypot(x, z), here = rings[up] + .4, above = up + 1 < rings.length ? rings[up + 1] + .4 : -1;
            if (r > here || r < here - 1.5 && r <= above) continue;
            BlockState state = r > above ? top : under;
            if (up < 2) w.solid(level, middle.offset(x, up, z), state); else w.put(level, middle.offset(x, up, z), state);
        }
        AABB all = new AABB(middle).inflate(2.6, 0, 2.6).expandTowards(0, 2.4, 0);
        w.hides.add(all); w.touch.add(new AABB(middle).inflate(2.5, 0, 2.5).expandTowards(0, 1.6, 0));
        return w;
    }

    /** A hole where there's ground: the blocks whose tops are gone, and nobody who believes in it will set foot there. */
    static Picture pit(Level level, BlockPos middle, double r) {
        Picture w = new Picture();
        w.wide = r * 2; w.high = .2;
        int far = (int) Math.ceil(r);
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            if (x * x + z * z > r * r + .3) continue;
            BlockPos on = footing(level, middle.offset(x, 0, z)).below();
            if (Math.abs(on.getY() + 1 - middle.getY()) > 1 || !level.getBlockState(on).isSolidRender(level, on) || near(level, on.above()) || guarded(level, on)) { w.refused++; continue; }
            w.places.add(on); w.states.add(level.getBlockState(on));
            for (int up = 1; up <= 2; up++) w.stops.add(on.above(up).asLong());
        }
        return w;
    }

    /** Ground where there's a hole: level with the edge its owner stands behind. Null if the drop would kill, or there is lava in it. */
    static Picture ground(Level level, BlockPos over, int y, double r) {
        Picture w = new Picture();
        w.wide = r * 2; w.high = .2;
        int far = (int) Math.ceil(r);
        BlockState like = null;
        for (int d = 1; d <= far + 3 && like == null; d++) for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = over.atY(y - 1).relative(side, d);
            if (level.getBlockState(at).isSolidRender(level, at)) { like = level.getBlockState(at); break; }
        }
        if (like == null) like = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            if (x * x + z * z > r * r + .3) continue;
            BlockPos at = over.atY(y - 1).offset(x, 0, z);
            if (!level.getBlockState(at).canBeReplaced()) continue;
            int drop = 1;
            while (drop < 12 && level.getBlockState(at.below(drop)).canBeReplaced() && level.getFluidState(at.below(drop)).isEmpty()) drop++;
            if (drop >= 11 || level.getFluidState(at.below(drop)).is(FluidTags.LAVA) || guarded(level, at.below(drop))) return null;
            w.places.add(at.immutable()); w.states.add(like);
        }
        return w;
    }

    /** Water and palm trees, on hot sand. */
    static Picture oasis(Level level, BlockPos middle) {
        Picture w = new Picture();
        w.wide = 9; w.high = 5;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double r = Math.hypot(x, z) + .35 * Math.sin(x * 2.1 + z);
            BlockPos on = footing(level, middle.offset(x, 0, z)).below();
            if (r > 4.2 || Math.abs(on.getY() + 1 - middle.getY()) > 1 || guarded(level, on)) continue;
            w.places.add(on); w.states.add(r < 2.7 ? Blocks.WATER.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
            if (r >= 2.7 && r < 4 && (x * 7 + z * 13 & 3) == 0) w.put(level, on.above(), Blocks.SHORT_GRASS.defaultBlockState());
        }
        int[][] palms = {{3, 1, 4}, {-3, -1, 3}, {-1, 3, 4}};
        for (int[] palm : palms) {
            BlockPos foot = footing(level, middle.offset(palm[0], 0, palm[1]));
            for (int up = 0; up < palm[2]; up++) w.put(level, foot.above(up), Blocks.JUNGLE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            BlockPos crown = foot.above(palm[2]);
            BlockState leaf = Blocks.JUNGLE_LEAVES.defaultBlockState();
            w.put(level, crown, leaf);
            for (Direction side : Direction.Plane.HORIZONTAL) { w.put(level, crown.relative(side), leaf); w.put(level, crown.relative(side, 2).below(), leaf); }
        }
        w.touch.add(new AABB(middle).inflate(1.6, .2, 1.6));
        return w;
    }

    /** A whole building's picture, stood up with its lowest corner at {@code corner}. Nobody is stopped by it, only their eyes. */
    static Picture image(Level level, BlockPos corner, List<BlockPos> places, List<BlockState> states, BlockPos size) {
        Picture w = new Picture();
        w.wide = Math.max(size.getX(), size.getZ()) + 1; w.high = size.getY() + 1;
        for (int i = 0; i < places.size(); i++) w.put(level, corner.offset(places.get(i)), states.get(i));
        AABB all = new AABB(corner).minmax(new AABB(corner.offset(size)));
        if (all.getXsize() > 2 && all.getZsize() > 2) w.hides.add(all.deflate(.6, 0, .6));
        return w;
    }

    /** A doorway painted on a real wall, two blocks high: nothing of it stands anywhere. */
    static Picture door(BlockPos foot, Direction out) {
        Picture w = new Picture();
        w.wide = 1; w.high = 2; w.painted = true;
        AABB face = new AABB(foot).expandTowards(0, 1, 0);
        w.touch.add(face.inflate(.1).expandTowards(Vec3.atLowerCornerOf(out.getNormal()).scale(.2)));
        return w;
    }
}
