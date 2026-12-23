package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityCanvas;
import com.jayptucker.heroesevolved.time.intro.city.Streets;
import com.jayptucker.heroesevolved.town.TownPlan.Lot;
import com.jayptucker.heroesevolved.town.TownPlan.Rect;
import com.jayptucker.heroesevolved.town.TownPlan.Street;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A town's ground, in four kinds of piece. The shelves come first and place nothing: each is a level stretch the land is
 * shaped to while it is still noise, as a village's houses shape it. The land lays the streets and lots over that and
 * slopes the last few blocks round them to whatever the shaping missed. The furniture, once the buildings stand, is what
 * is on the sidewalks and parked at the curb, drawn with the Odessa city's own lamps, trees and cars. Below is only the
 * first town's: the rooms under Guynorman's lab ({@link Downstairs}), a piece of ours because a template's own would shape
 * the land round itself as if it stood on it.
 */
public final class TownGround extends StructurePiece implements PieceBeardifierModifier {
    private enum Kind { SHELF, LAND, FURNITURE, BELOW }   // saved by number: add at the end

    /** How far round a street or lot the ground is cut or banked to meet it: level for two blocks, a block a block to {@link #GENTLE}, then two. */
    static final int BANK = 12;
    private static final int GENTLE = 7;
    /** How near a street or lot no wild tree is left standing. */
    public static final int TREES = 5;
    private static final BlockState ROAD = Blocks.GRAY_CONCRETE.defaultBlockState(), ROAD_HALF = CityCanvas.slab(Blocks.DEEPSLATE_TILE_SLAB, false),
            LINE = Blocks.YELLOW_CONCRETE.defaultBlockState(), STRIPE = Blocks.WHITE_CONCRETE.defaultBlockState(),
            GRASS = Blocks.GRASS_BLOCK.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState();

    private final Kind kind;
    private final @org.jetbrains.annotations.Nullable TownPlan plan;

    private TownGround(Kind kind, @org.jetbrains.annotations.Nullable TownPlan plan, BoundingBox box) {
        super(TownStructure.GROUND.get(), 0, box);
        this.kind = kind;
        this.plan = plan;
    }

    TownGround(CompoundTag tag) {
        super(TownStructure.GROUND.get(), tag);
        kind = Kind.values()[tag.getInt("kind")];
        plan = tag.contains("plan") ? TownPlan.load(tag.getCompound("plan")) : null;
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("kind", kind.ordinal());
        if (plan != null) tag.put("plan", plan.save());
    }

    /** The level stretches of {@code plan} no building shapes the land for: its streets, eight blocks at a time, and its empty lots. */
    static List<TownGround> shelves(TownPlan plan) {
        List<TownGround> out = new ArrayList<>();
        for (Street s : plan.streets()) {
            for (int a = s.from(); a <= s.to(); a += TownPlan.NODE) {
                int b = Math.min(a + TownPlan.NODE - 1, s.to()), y = Math.floorDiv(s.height((a + b) >> 1), 2) - 1;
                out.add(new TownGround(Kind.SHELF, null, plan.box(s.stretch(a, b, s.half() + TownPlan.WALK), y, y + 10)));
            }
        }
        for (Lot l : plan.lots()) if (l.design() == null) out.add(new TownGround(Kind.SHELF, null, plan.box(l.rect(), l.ground(), l.ground() + 10)));
        return out;
    }

    static TownGround land(TownPlan plan) { return new TownGround(Kind.LAND, plan, over(plan)); }
    static TownGround furniture(TownPlan plan) { return new TownGround(Kind.FURNITURE, plan, over(plan)); }
    /** The rooms under the lab, or null in a town without one. */
    static @org.jetbrains.annotations.Nullable TownGround below(TownPlan plan) {
        Downstairs.Rooms rooms = Downstairs.under(plan);
        return rooms == null ? null : new TownGround(Kind.BELOW, plan, rooms.box());
    }

    private static BoundingBox over(TownPlan plan) {
        int u0 = 0, v0 = 0, u1 = 0, v1 = 0, y0 = Integer.MAX_VALUE, y1 = Integer.MIN_VALUE;
        List<Rect> all = new ArrayList<>();
        for (Street s : plan.streets()) { all.add(s.rect()); for (int h : s.heights) { y0 = Math.min(y0, h / 2); y1 = Math.max(y1, h / 2); } }
        for (Lot l : plan.lots()) all.add(l.rect());
        for (Rect r : all) { u0 = Math.min(u0, r.u0()); v0 = Math.min(v0, r.v0()); u1 = Math.max(u1, r.u1()); v1 = Math.max(v1, r.v1()); }
        return plan.box(new Rect(u0 - BANK, v0 - BANK, u1 + BANK, v1 + BANK), y0 - 2, y1 + 10);
    }

    /** The plan the town {@code start} was built to, or null if it isn't one. */
    static @org.jetbrains.annotations.Nullable TownPlan plan(StructureStart start) {
        for (StructurePiece p : start.getPieces()) if (p instanceof TownGround g && g.plan != null) return g.plan;
        return null;
    }

    @Override public BoundingBox getBeardifierBox() { return getBoundingBox(); }
    @Override public TerrainAdjustment getTerrainAdjustment() { return kind == Kind.SHELF ? TerrainAdjustment.BEARD_THIN : TerrainAdjustment.NONE; }
    @Override public int getGroundLevelDelta() { return 1; }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        if (plan == null) return;
        if (kind == Kind.BELOW) {
            Downstairs.Rooms rooms = Downstairs.under(plan);
            if (rooms != null) Downstairs.dig(level, rooms, box, chunk, random);
            return;
        }
        BoundingBox mine = getBoundingBox();
        int x0 = Math.max(box.minX(), mine.minX()), z0 = Math.max(box.minZ(), mine.minZ()), x1 = Math.min(box.maxX(), mine.maxX()), z1 = Math.min(box.maxZ(), mine.maxZ());
        if (x0 > x1 || z0 > z1) return;
        CityCanvas c = new CityCanvas(level, x0, z0, x1, z1);
        if (kind == Kind.LAND) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) column(level, c, x, z);
            prune(level, c);
        } else furnish(c, plan.streets, true);
        c.finish();
    }

    /**
     * Every block that lays {@code street} and the empty lots along it, new in {@code after}, into the land of {@code level}
     * as it is now, with what stands on its sidewalks: for a town's own people to lay ({@link TownLanes}). Nothing changes on
     * the town's older streets and lots but the sidewalk it opens through, nor where anything built stands beside it.
     */
    static Map<BlockPos, BlockState> lane(net.minecraft.server.level.ServerLevel level, TownPlan before, TownPlan after, Street street, TownPlan.Land land) {
        TownGround g = new TownGround(Kind.LAND, after, over(after));
        List<Rect> fresh = new ArrayList<>(List.of(street.rect()));
        for (Lot l : after.lots.subList(before.lots.size(), after.lots.size())) fresh.add(l.rect());
        Rect all = fresh.getFirst();
        for (Rect r : fresh) all = new Rect(Math.min(all.u0(), r.u0()), Math.min(all.v0(), r.v0()), Math.max(all.u1(), r.u1()), Math.max(all.v1(), r.v1()));
        BoundingBox b = after.box(all.grown(BANK), 0, 0);
        CityCanvas c = CityCanvas.plan(level, b.minX(), b.minZ(), b.maxX(), b.maxZ());
        for (int x = b.minX(); x <= b.maxX(); x++)
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                BlockPos in = after.in(x, z);
                int u = in.getX(), v = in.getZ();
                Street old = before.streets.stream().filter(s -> s.rect().holds(u, v)).findFirst().orElse(null);
                if (old != null) { if (g.mouth(old, old.along(u, v), old.across(u, v)) == street) g.street(level, c, old, x, z, u, v); continue; }
                if (before.lots.stream().anyMatch(l -> l.rect().holds(u, v))) continue;
                int near = fresh.stream().mapToInt(r -> r.away(u, v)).min().orElseThrow();
                if (near <= BANK && (near == 0 || land.open(new BoundingBox(x, 0, z, x, 0, z)))) g.column(level, c, x, z);
            }
        g.furnish(c, List.of(street), false);
        Map<BlockPos, BlockState> out = c.planned();
        out.entrySet().removeIf(e -> level.getBlockState(e.getKey()) == e.getValue());
        return out;
    }

    /** Puts up the post with both names where {@code street}, just laid, opens off its own. */
    static void name(WorldGenLevel level, TownPlan plan, Street street) {
        BoundingBox b = plan.box(street.rect().grown(8), 0, 0);
        CityCanvas c = new CityCanvas(level, b.minX(), b.minZ(), b.maxX(), b.maxZ());
        new TownGround(Kind.FURNITURE, plan, over(plan)).post(c, street);
        c.finish();
    }

    // ------------------------------------------------------------------
    // The land, a column at a time
    // ------------------------------------------------------------------

    private void column(WorldGenLevel level, CityCanvas c, int x, int z) {
        BlockPos in = plan.in(x, z);
        int u = in.getX(), v = in.getZ();
        for (Street s : plan.streets) if (s.rect().holds(u, v)) { street(level, c, s, x, z, u, v); return; }
        // Every street and lot near enough has its say: the ground may stand no further off each one's own level than its
        // bank allows, and where two can't both have their way it goes halfway. (The nearest alone once decided, which left
        // a cliff along the line where the next one's say began.)
        int near = BANK + 1, low = Integer.MIN_VALUE, high = Integer.MAX_VALUE;
        int[] beside = {low, low, low, low};   // the ground of what stands three blocks off on each side
        Lot on = null;
        for (Lot l : plan.lots) {
            int d = l.rect().away(u, v);
            if (d == 0) { on = l; near = 0; low = high = l.ground(); break; }
            if (d > BANK) continue;
            near = Math.min(near, d);
            low = Math.max(low, l.ground() - bank(d));
            high = Math.min(high, l.ground() + bank(d));
            if (d == 3) beside(beside, l.rect(), u, v, l.ground());
        }
        if (on == null) for (Street s : plan.streets) {
            int d = s.rect().away(u, v), ground = TownPlan.ground(s.height(s.along(u, v)));
            if (d > BANK) continue;
            near = Math.min(near, d);
            low = Math.max(low, ground - bank(d));
            high = Math.min(high, ground + bank(d));
            if (d == 3) beside(beside, s.rect(), u, v, ground);
        }
        // The one column in the middle of five between two level places: left to the land, it was a ditch a block wide.
        for (int i = 0; i < 4; i += 2) if (near == 3 && beside[i] != Integer.MIN_VALUE && beside[i] == beside[i + 1]) low = high = beside[i];
        if (near > BANK) return;
        int natural = surface(level, x, z);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, natural, z);
        BlockState skin = level.getBlockState(at);
        // Beside water the bank goes down to its surface and no further; a flooded ravine lower than that is filled.
        int water = natural;
        boolean lava = false;
        for (FluidState f; !(f = level.getFluidState(at.setY(water + 1))).isEmpty(); water++) lava |= f.is(FluidTags.LAVA);
        if (!lava && water > natural && bank(near) > 0 && water >= Math.min(low, high)) return;
        // Lava is no shore: its pool is filled in, level with where it stood.
        if (lava) natural = water;
        int top = low > high ? Math.floorDiv(low + high, 2) : Mth.clamp(natural, low, high);
        // Two blocks round it are cleared all the same: a tree against a back door shut it.
        if (near > 2) trees(level, x, z, natural, near, tree -> c.set(tree.getX(), tree.getY(), tree.getZ(), Blocks.AIR));
        if (near > 2 && top == natural && !lava) return;
        if (near == 0 || !skin.is(BlockTags.DIRT) && !skin.is(BlockTags.SAND) && !skin.is(BlockTags.TERRACOTTA)) skin = GRASS;
        lay(level, c, x, z, top, skin, DIRT);
        // Grass and dandelions, where the building's drawing leaves the ground bare.
        if (on != null && hash(x, z) % 9 == 0 && (on.design() == null || bare(on, new BlockPos(x, on.ground(), z))))
            c.set(x, top + 1, z, hash(z, x) % 5 == 0 ? Blocks.DANDELION : Blocks.SHORT_GRASS);
    }

    /**
     * Fells what is over {@code ground} of a tree {@code near} blocks from the town, if that is within {@link #TREES}: one between
     * two lots, trimmed by both, was left as a slab of leaves a block thick. The leaves of a tree cut further out have
     * themselves looked at once the world runs, as when a player fells one, so those with no trunk left fall.
     */
    public static void trees(WorldGenLevel level, int x, int z, int ground, int near, java.util.function.Consumer<BlockPos> fell) {
        for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; y > ground; y--) {
            BlockPos at = new BlockPos(x, y, z);
            BlockState s = level.getBlockState(at);
            if (!tree(s)) continue;
            if (near <= TREES) fell.accept(at);
            else if (s.is(BlockTags.LEAVES)) level.scheduleTick(at, s.getBlock(), 1);
        }
    }

    /** How far the ground {@code d} blocks from a street or lot may stand above or below it. */
    public static int bank(int d) { return Math.max(0, d - 2) + Math.max(0, d - GENTLE); }

    /** Each building's blocks by their place on its drawing (air where it is to be air), by design. */
    private static final Map<String, Map<BlockPos, BlockState>> DRAWN = new ConcurrentHashMap<>();
    private static Map<BlockPos, BlockState> drawing(Lot lot) {
        return DRAWN.computeIfAbsent(lot.design().id(), id -> {
            Map<BlockPos, BlockState> out = new java.util.HashMap<>();
            for (Blueprint.Cell cell : Blueprint.load("town/" + id).cells()) out.put(cell.offset(), cell.state());
            return out;
        });
    }
    /** Whether {@code lot}'s drawing leaves the ground at {@code at} to the land, with nothing over it. */
    private boolean bare(Lot lot, BlockPos at) {
        var drawn = drawing(lot);
        BlockState ground = drawn.get(plan.drawn(lot, at));
        return (ground == null || ground.is(Blocks.GRASS_BLOCK)) && !drawn.containsKey(plan.drawn(lot, at.above()));
    }

    /** Notes {@code ground} as what stands beside the town's column {@code u, v} on the side {@code r} is on (within two blocks past its corners, where it is level too). */
    private static void beside(int[] sides, Rect r, int u, int v, int ground) {
        if (v >= r.v0() - 2 && v <= r.v1() + 2) sides[u > r.u1() ? 0 : 1] = ground;
        else if (u >= r.u0() - 2 && u <= r.u1() + 2) sides[v > r.v1() ? 2 : 3] = ground;
    }

    /** How far a tree can lean out of the chunk it was planted in. */
    private static final int LEANS = 6;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /**
     * Chunks are planted one after another, so what grows in this one may have reached into a neighbour finished before it:
     * a dark oak's trunk in the middle of main street, a mossy boulder sunk in the road or a church's floor, a mushroom on
     * the sidewalk, half of a bed gone because a tree touched it. Puts the neighbour's edge back as it was laid and drawn.
     */
    private void prune(WorldGenLevel level, CityCanvas c) {
        for (int x = c.x0() - LEANS; x <= c.x1() + LEANS; x++)
            for (int z = c.z0() - LEANS; z <= c.z1() + LEANS; z++) {
                if (c.in(x, z)) continue;
                BlockPos in = plan.in(x, z);
                int u = in.getX(), v = in.getZ();
                Street street = plan.streets.stream().filter(s -> s.rect().holds(u, v)).findFirst().orElse(null);
                Lot lot = street != null ? null : plan.lots.stream().filter(l -> l.rect().holds(u, v)).findFirst().orElse(null);
                // A neighbour not planted yet will be laid out in its own turn.
                if (!level.getChunk(x >> 4, z >> 4).getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES)) continue;
                if (street == null && lot == null) {
                    int near = plan.away(u, v);
                    if (near <= BANK) trees(level, x, z, surface(level, x, z), near, tree -> level.setBlock(tree, Blocks.AIR.defaultBlockState(), QUIET));
                } else if (street != null) tidy(level, street, x, z, u, v); else tidy(level, lot, x, z);
            }
    }

    private void tidy(WorldGenLevel level, Street s, int x, int z, int u, int v) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Paving p = paving(s, u, v);
        if (!level.getBlockState(at.set(x, p.top, z)).is(p.full.getBlock())) level.setBlock(at, p.full, QUIET);
        boolean trunk = trunk(s, u, v);
        for (int y = p.top + 1, top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y < top; y++) {
            BlockState now = level.getBlockState(at.set(x, y, z));
            if (wild(now) && !(trunk && now.is(BlockTags.LOGS))) level.setBlock(at, y == p.top + 1 && p.half != null ? p.half : Blocks.AIR.defaultBlockState(), QUIET);
        }
    }

    private void tidy(WorldGenLevel level, Lot lot, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Map<BlockPos, BlockState> drawn = lot.design() == null ? Map.of() : drawing(lot);
        for (int y = lot.ground(), top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y < Math.max(top, lot.ground() + (drawn.isEmpty() ? 1 : 24)); y++) {
            BlockState now = level.getBlockState(at.set(x, y, z)), want = drawn.isEmpty() ? null : drawn.get(plan.drawn(lot, at));
            if (want == null) {
                if (y == lot.ground()) { if (!now.isSolidRender(level, at) || now.is(Blocks.MOSSY_COBBLESTONE)) level.setBlock(at, GRASS, QUIET); }
                else if (wild(now) && !now.is(Blocks.SHORT_GRASS) && !now.is(Blocks.DANDELION)) level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIET);
            } else if (!now.is(want.getBlock()) && !(want.isAir() && (now.isAir() || now.is(Blocks.SNOW)))) {
                want = want.rotate(plan.turn(lot));
                level.setBlock(at, want, QUIET);
                if (com.jayptucker.heroesevolved.village.Rebuild.settles(want)) level.setBlock(at, Block.updateFromNeighbourShapes(want, level, at), QUIET);
            }
        }
    }

    /** A wild tree or giant mushroom, and what grows on one. */
    private static boolean tree(BlockState s) {
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) && !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)) || s.is(Blocks.VINE) || s.is(Blocks.BEE_NEST) || s.is(Blocks.COCOA)
                || s.getBlock() instanceof HugeMushroomBlock;
    }

    /** What the land grows and drops on it, that no street has of its own but its trees' trunks (their leaves are persistent). */
    public static boolean wild(BlockState s) {
        return tree(s) || s.getBlock() instanceof BushBlock || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON)
                || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS);
    }

    /** Whether one of the town's own street trees stands in the town's column {@code u, v}. */
    private static boolean trunk(Street s, int u, int v) {
        int along = s.along(u, v), across = s.across(u, v);
        return Math.abs(across) == s.half() + 1 && beat(along, across) == TREE;
    }

    /** Puts {@code skin} at {@code top}, clears what stood over it, and fills down to the land under it. */
    public static void lay(WorldGenLevel level, CityCanvas c, int x, int z, int top, BlockState skin, BlockState fill) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > top; y--) if (!level.getBlockState(at.set(x, y, z)).isAir()) c.set(x, y, z, Blocks.AIR);
        c.set(x, top, z, skin);
        for (int y = top - 1; y > top - 24; y--) {
            BlockState there = level.getBlockState(at.set(x, y, z));
            boolean sound = there.isSolidRender(level, at) && !there.is(BlockTags.LOGS);
            if (sound && y < top - 2) return;
            if (!sound || there.is(Blocks.GRASS_BLOCK)) c.set(x, y, z, y < top - 3 ? STONE : fill);
        }
    }

    /** The land's own top block in a column, under whatever grows on it. */
    public static int surface(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (at.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(at);
            if (s.isSolidRender(level, at) && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !(s.getBlock() instanceof HugeMushroomBlock) && !s.is(Blocks.MOSSY_COBBLESTONE)) break;
            at.move(Direction.DOWN);
        }
        return at.getY();
    }

    /** A street's surface in one column: its top whole block, and the slab over that where it stands half a block higher. */
    private record Paving(int top, BlockState full, @org.jetbrains.annotations.Nullable BlockState half, BlockState fill) {}

    private void street(WorldGenLevel level, CityCanvas c, Street s, int x, int z, int u, int v) {
        Paving p = paving(s, u, v);
        lay(level, c, x, z, p.top, p.full, p.fill);
        if (p.half != null) c.set(x, p.top + 1, z, p.half);
    }

    private Paving paving(Street s, int u, int v) {
        int along = s.along(u, v), across = s.across(u, v), off = Math.abs(across), h = s.height(along);
        boolean road = off <= s.half() || mouth(s, along, across) != null;
        int end = s.main() ? Math.min(along - s.from(), s.to() - along) : s.way() > 0 ? s.to() - along : along - s.from();
        // A street that stops goes to gravel, then to a track.
        if (road && end < 5) {
            BlockState track = (Math.floorMod(hash(u, v), 5) < end ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
            // On the way out of the first town its last row is half a step up to the grass, so nobody trips on it.
            boolean lip = end == 0 && s.main() && plan.wayOut(s, along);
            return new Paving(Math.floorDiv(h, 2) - 1, track, lip ? (hash(u, v) % 3 == 0 ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB).defaultBlockState() : null, DIRT);
        }
        int walked = road ? h : h + 1, full = Math.floorDiv(walked, 2) - 1;
        BlockState under, half;
        if (road) {
            boolean stripes = s.main() && crosswalk(along) && off <= s.half();
            boolean line = s.main() && off == 0 && Math.floorMod(along, 5) < 3 && Math.abs(along) > 12 && crossing(s, along, 3) == null;
            under = stripes && (across & 1) != 0 ? STRIPE : line ? LINE : hash(u, v) % 23 == 0 ? Blocks.CYAN_TERRACOTTA.defaultBlockState() : ROAD;
            half = ROAD_HALF;
        } else {
            boolean curb = off == s.half() + 1;
            under = (curb ? Blocks.STONE : Math.floorMod(along, 4) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState();
            half = CityCanvas.slab(curb ? Blocks.STONE_SLAB : Math.floorMod(along, 4) == 0 ? Blocks.POLISHED_ANDESITE_SLAB : Blocks.SMOOTH_STONE_SLAB, false);
        }
        boolean step = (walked & 1) != 0;
        return new Paving(full, step ? road ? ROAD : Blocks.SMOOTH_STONE.defaultBlockState() : under, step ? half : null, STONE);
    }

    /** The street that opens through {@code s}'s sidewalk at {@code along, across}, or null. */
    private Street mouth(Street s, int along, int across) {
        for (Street arm : plan.streets)
            if (Math.abs(along - arm.line()) <= arm.half() && arm.way() > 0 == across > 0 && arm.opensOff(s)) return arm;
        return null;
    }
    /** The street opening off {@code s} within {@code room} blocks of its own edge at {@code along}, or null. */
    private Street crossing(Street s, int along, int room) {
        for (Street arm : plan.streets) if (Math.abs(along - arm.line()) <= arm.half() + room && arm.opensOff(s)) return arm;
        return null;
    }
    /** Painted over main street either side of a crossing, and from the hotel's door to the green. */
    private boolean crosswalk(int along) {
        Street arm = crossing(plan.streets.getFirst(), along, TownPlan.WALK);
        return arm != null ? Math.abs(along - arm.line()) > arm.half() : Math.abs(along) <= 1;
    }

    private int hash(int a, int b) {
        int h = a * 73428767 ^ b * 912931 ^ plan.centre.getX() * 31 + plan.centre.getZ();
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    // ------------------------------------------------------------------
    // On the sidewalks and at the curb
    // ------------------------------------------------------------------

    private static final String[] NAMES = {"ELM ST", "MILL ST", "CEDAR ST", "RIVER RD", "PEARL ST", "UNION ST", "ORCHARD LN", "DEPOT ST", "CHURCH ST", "QUARRY RD"};

    /** Where a sidewalk's lamps and trees stand: every sixteen blocks, the street's two sides out of step. */
    private static int beat(int along, int side) { return Math.floorMod(along + (side > 0 ? 8 : 0), 16); }
    private static final int LAMP = 0, TREE = 5, BOX = 9;

    /** Where the lanterns of {@code plan}'s street lamps hang, for a drawing of them from far off. */
    static List<BlockPos> lamps(TownPlan plan) {
        TownGround g = furniture(plan);
        List<BlockPos> out = new ArrayList<>();
        for (Street s : plan.streets) for (int along = s.from() + 6; along <= s.to() - 6; along++) for (int side : new int[] {-1, 1}) {
            if (beat(along, side) != LAMP || g.clear(s, along) || plan.stage(s, along) && side == plan.stageSide()) continue;
            int across = s.line() + side * (s.half() + 1);
            out.add((s.east() ? plan.at(along, across) : plan.at(across, along)).atY(Math.ceilDiv(s.height(along), 2) + 6).relative(g.toRoad(s, side)));
        }
        return out;
    }

    /** Whether {@code s} must keep its sidewalks and curbs clear at {@code along}: a street opens there, or a lane will one day. */
    private boolean clear(Street s, int along) {
        return crossing(s, along, TownPlan.WALK + 2) != null || !s.east() && Math.abs(Math.abs(along) - TownPlan.LANE_AT) <= TownPlan.SIDE + TownPlan.WALK + 2;
    }

    /** What stands on the sidewalks of {@code streets} and at their curbs, and, for a {@code whole} town, its signs. */
    private void furnish(CityCanvas c, List<Street> streets, boolean whole) {
        for (Street s : streets) {
            // A lamp every sixteen blocks on each side, the two sides out of step; a tree between each two.
            for (int along = s.from() + 6; along <= s.to() - 6; along++) {
                if (clear(s, along)) continue;
                for (int side : new int[] {-1, 1}) {
                    int beat = beat(along, side), seed = hash(along * 2 + side, s.line() + (s.east() ? 1000 : 0));
                    int across = s.line() + side * (s.half() + 1);
                    // In front of the story's lot the sidewalk is kept clear; across the street only the lamps stay.
                    if (plan.stage(s, along) && (beat != LAMP || side == plan.stageSide())) continue;
                    if (beat == TREE && plan.wayOut(s, along)) continue;   // nor does a branch hang over the way out
                    if (beat == LAMP) prop(c, s, along, across, 3, (x, y, z) -> Streets.lamp(c, x, y, z, toRoad(s, side)));
                    else if (beat == TREE) prop(c, s, along, across, 4, (x, y, z) -> Streets.tree(c, x, y, z, toRoad(s, side), seed % 3));
                    else if (beat == BOX && s.main() && seed % 3 != 0) prop(c, s, along, across, 1, (x, y, z) -> {
                        // A mailbox, or a hydrant.
                        if (seed % 2 == 0) { c.set(x, y, z, Blocks.POLISHED_BLACKSTONE_WALL); c.set(x, y + 1, z, Blocks.BLUE_TERRACOTTA); }
                        else c.set(x, y, z, Blocks.RED_NETHER_BRICK_WALL);
                    });
                }
                // Cars, on one side at a time, only where the road is level for their length.
                if (Math.floorMod(along, 7) == 0 && hash(along, s.line() + 77) % (s.main() ? 2 : 4) == 0) park(c, s, along, hash(s.line(), along));
            }
        }
        if (!whole) return;
        // The last lamp, where the way out leaves the first town: across the road from the town's sign.
        int way = plan.stageSide();
        if (way != 0) {
            Street main = plan.streets.getFirst();
            prop(c, main, (way > 0 ? main.to() : main.from()) - way, -way * (main.half() + 1), 3, (x, y, z) -> Streets.lamp(c, x, y, z, toRoad(main, -way)));
        }
        // The town's own sign at each end of main street; the town writes its name and people on it (village/Projects).
        for (TownPlan.Welcome w : plan.welcomes()) {
            BlockPos foot = w.foot();
            if (!c.touches(foot.getX() - 3, foot.getZ() - 3, foot.getX() + 3, foot.getZ() + 3)) continue;
            Direction across = w.facing().getClockWise();
            for (int i = -2; i <= 2; i++) {
                int x = foot.getX() + across.getStepX() * i, y = foot.getY(), z = foot.getZ() + across.getStepZ() * i;
                boolean post = Math.abs(i) == 2;
                c.fill(x, post ? y - 1 : y + 1, z, x, y + 2, z, post ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS);
                c.set(x, y + 3, z, CityCanvas.slab(Blocks.DARK_OAK_SLAB, false));
                if (!post) c.sign(x + w.facing().getStepX(), y + 2, z + w.facing().getStepZ(), w.facing(), Blocks.DARK_OAK_WALL_SIGN, DyeColor.WHITE, false, i == 0 ? "WELCOME" : "");
                // Nothing grows in front of it.
                for (int out = 1; out <= TownPlan.SIGN_READ; out++) for (int up = 0; up <= 3; up++) c.cut(x + w.facing().getStepX() * out, y + up, z + w.facing().getStepZ() * out);
            }
        }
        for (Street arm : streets) if (!arm.main()) post(c, arm);
    }

    /** What the street {@code s} is called on its signs. */
    private String name(Street s) {
        if (s.main()) return "MAIN ST";
        int salt = hash(3, 5);
        return NAMES[Math.floorMod(s.east() ? salt + 4 + (s.way() > 0 ? 1 : 0) + (s.line() > 0 ? 2 : 0) : salt + (s.line() > 0 ? 3 : 0), NAMES.length)];
    }

    /** Both names on a post at the corner where {@code arm} opens off another street. */
    private void post(CityCanvas c, Street arm) {
        Street s = plan.streets.stream().filter(arm::opensOff).findFirst().orElse(null);
        if (s == null) return;
        int side = arm.way();
        prop(c, s, arm.line() + arm.half() + 2, s.line() + side * (s.half() + 1), 1, (x, y, z) -> {
            c.fill(x, y, z, x, y + 3, z, Blocks.DARK_OAK_FENCE);
            Direction road = toRoad(s, side), cross = plan.turn.rotate(s.east() ? Direction.WEST : Direction.NORTH);
            c.sign(x + road.getStepX(), y + 3, z + road.getStepZ(), road, Blocks.DARK_OAK_WALL_SIGN, DyeColor.WHITE, false, name(arm));
            c.sign(x + cross.getStepX(), y + 3, z + cross.getStepZ(), cross, Blocks.DARK_OAK_WALL_SIGN, DyeColor.WHITE, false, name(s));
        });
    }

    private interface Draw { void at(int x, int y, int z); }

    /** Draws something standing on a sidewalk, where any of it (within {@code reach}) is on this canvas. */
    private void prop(CityCanvas c, Street s, int along, int across, int reach, Draw draw) {
        BlockPos at = s.east() ? plan.at(along, across) : plan.at(across, along);
        if (c.touches(at.getX() - reach, at.getZ() - reach, at.getX() + reach, at.getZ() + reach))
            draw.at(at.getX(), Math.ceilDiv(s.height(along), 2), at.getZ());
    }

    /** From the sidewalk on {@code side} of {@code s} toward its road. */
    private Direction toRoad(Street s, int side) {
        return plan.turn.rotate(s.east() ? side > 0 ? Direction.NORTH : Direction.SOUTH : side > 0 ? Direction.WEST : Direction.EAST);
    }

    private void park(CityCanvas c, Street s, int along, int seed) {
        int h = s.height(along);
        if ((h & 1) != 0) return;
        for (int i = -1; i < 6; i++) if (plan.stage(s, along + i) || plan.wayOut(s, along + i)) return;
        for (int i = 0; i < 5; i++) if (s.height(along + i) != h || clear(s, along + i) || s.main() && Math.abs(along + i) < 4) return;
        int side = seed % 2 == 0 ? 1 : -1, across = s.line() + side * s.half();
        BlockPos at = s.east() ? plan.at(along, across) : plan.at(across, along);
        if (!c.touches(at.getX() - 6, at.getZ() - 6, at.getX() + 6, at.getZ() + 6)) return;
        Block[] paint = Streets.PAINT[seed / 2 % Streets.PAINT.length];
        Direction way = plan.turn.rotate(s.east() ? Direction.EAST : Direction.SOUTH);
        Streets.car(c, at.getX(), h / 2, at.getZ(), way, toRoad(s, side), paint, (x, z) -> {
            BlockPos in = plan.in(x, z);
            return Math.abs(s.across(in.getX(), in.getZ())) <= s.half();
        });
    }
}
