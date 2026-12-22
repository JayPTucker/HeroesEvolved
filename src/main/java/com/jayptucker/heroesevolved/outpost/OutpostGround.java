package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityCanvas;
import com.jayptucker.heroesevolved.town.TownGround;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The land an {@link OutpostStructure} stands on: level where the drawing lies, eased into the country round it, and cleared
 * of what the chunks planted after it lean in over it (the trees and columns are a town's: {@link TownGround}). A lonely
 * place has no streets to hide its edges, and a town's straight banks made a step pyramid of each, so these run round the
 * corners, no two sides alike.
 */
public final class OutpostGround extends StructurePiece {
    /** How far round it the land is cut or banked, and how far a tree, a vein or a lake can reach out of its own chunk. */
    static final int BANK = 20, LEANS = 8;
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState();
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ResourceLocation id;
    /** The drawing's footprint, at the height of its ground. */
    private final BoundingBox lot;
    private final BlockPos origin;
    private final Rotation turn;

    OutpostGround(ResourceLocation id, BoundingBox lot, BlockPos origin, Rotation turn) {
        // Its foot is the first air over the ground: world generation draws the land in to there before any of this is laid.
        super(OutpostStructure.GROUND.get(), 0, new BoundingBox(lot.minX() - BANK, lot.minY() + 1, lot.minZ() - BANK, lot.maxX() + BANK, lot.minY() + 40, lot.maxZ() + BANK));
        this.id = id;
        this.lot = lot;
        this.origin = origin;
        this.turn = turn;
    }

    OutpostGround(CompoundTag tag) {
        super(OutpostStructure.GROUND.get(), tag);
        id = ResourceLocation.parse(tag.getString("template"));
        int[] b = tag.getIntArray("lot");
        lot = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
        origin = BlockPos.of(tag.getLong("origin"));
        turn = Rotation.values()[tag.getInt("turn")];
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("template", id.toString());
        tag.putIntArray("lot", new int[] {lot.minX(), lot.minY(), lot.minZ(), lot.maxX(), lot.maxY(), lot.maxZ()});
        tag.putLong("origin", origin.asLong());
        tag.putInt("turn", turn.ordinal());
    }

    /** How far outside the lot a column is, round its corners. */
    private int away(int x, int z) { return (int) Math.ceil(Mth.length(outside(x, lot.minX(), lot.maxX()), outside(z, lot.minZ(), lot.maxZ()))); }
    private static int outside(int at, int from, int to) { return Math.max(0, Math.max(from - at, at - to)); }

    /** How far the land in this column may stand above or below the lot: level for two blocks, then a slope that wanders. */
    private int bank(int x, int z) {
        double d = Mth.length(outside(x, lot.minX(), lot.maxX()), outside(z, lot.minZ(), lot.maxZ())) - 2;
        if (d <= 0) return 0;
        d = Math.max(0, d + (3.2 * drift(x / 9.0, z / 9.0) + 1.4 * drift(x / 4.0 + 50, z / 4.0)) * Math.min(1, d / 3));
        return (int) Math.round(.62 * d + .7 * Math.max(0, d - 9));
    }
    /** Smooth chance from -1 to 1, the same for a place whichever chunk asks. */
    private static double drift(double x, double z) {
        int x0 = Mth.floor(x), z0 = Mth.floor(z);
        double u = Mth.smoothstep(x - x0), v = Mth.smoothstep(z - z0);
        return Mth.lerp2(u, v, chance(x0, z0), chance(x0 + 1, z0), chance(x0, z0 + 1), chance(x0 + 1, z0 + 1));
    }
    private static double chance(int x, int z) { return (Mth.getSeed(x, 0, z) >> 16 & 1023) / 511.5 - 1; }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        BoundingBox mine = getBoundingBox();
        int x0 = Math.max(box.minX(), mine.minX()), z0 = Math.max(box.minZ(), mine.minZ()), x1 = Math.min(box.maxX(), mine.maxX()), z1 = Math.min(box.maxZ(), mine.maxZ());
        if (x0 > x1 || z0 > z1) return;
        CityCanvas c = new CityCanvas(level, x0, z0, x1, z1);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) column(level, c, x, z);
        // What this chunk's own trees, veins and lakes reached into a neighbour that was finished before it.
        for (int x = x0 - LEANS; x <= x1 + LEANS; x++) for (int z = z0 - LEANS; z <= z1 + LEANS; z++)
            if (!c.in(x, z) && away(x, z) <= BANK && level.getChunk(x >> 4, z >> 4).getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)) tidy(level, x, z);
        c.finish();
        shed(level, x0 - LEANS, z0 - LEANS, x1 + LEANS, z1 + LEANS);
    }

    /** Leaves whose trunk stood near enough to be felled go with it: left to fall by themselves, they hung in the air for minutes. */
    private void shed(WorldGenLevel level, int x0, int z0, int x1, int z1) {
        List<BlockPos> trunks = new ArrayList<>(), leaves = new ArrayList<>();
        for (int x = x0 - 6; x <= x1 + 6; x++) for (int z = z0 - 6; z <= z1 + 6; z++) {
            int off = away(x, z);
            if (off <= TownGround.TREES || off > TownGround.TREES + 13 || !level.hasChunk(x >> 4, z >> 4)) continue;
            for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, foot = lot.minY() - BANK; y > foot; y--) {
                BlockPos at = new BlockPos(x, y, z);
                BlockState s = level.getBlockState(at);
                if (s.is(BlockTags.LOGS)) trunks.add(at);
                else if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT) && x >= x0 && x <= x1 && z >= z0 && z <= z1) leaves.add(at);
                else if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD)) break;
            }
        }
        for (BlockPos leaf : leaves) if (trunks.stream().noneMatch(t -> t.distManhattan(leaf) <= 6)) level.setBlock(leaf, Blocks.AIR.defaultBlockState(), QUIET);
    }

    private void column(WorldGenLevel level, CityCanvas c, int x, int z) {
        int off = away(x, z), ground = lot.minY(), natural = TownGround.surface(level, x, z), bank = bank(x, z);
        if (off > BANK) return;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, natural, z);
        BlockState skin = level.getBlockState(at);
        int water = natural;
        while (!level.getFluidState(at.setY(water + 1)).isEmpty()) water++;
        if (water > natural && off > 2) {
            // Water higher than the lot is held back by a dam, or it would run in; below that, the bank goes on down under it.
            int to = water > ground + bank ? off <= 4 ? water : natural : Math.max(natural, ground - bank);
            if (to <= water) {
                for (int y = natural + 1; y <= to; y++) c.set(x, y, z, y == water && !skin.is(BlockTags.SAND) ? GRASS : skin.is(BlockTags.SAND) ? skin : DIRT);
                return;
            }
        }
        int top = Mth.clamp(natural, ground - bank, ground + bank);
        if (off > 2) {
            TownGround.trees(level, x, z, natural, off, tree -> c.set(tree.getX(), tree.getY(), tree.getZ(), Blocks.AIR));
            if (top == natural) return;
        }
        if (!skin.is(BlockTags.DIRT) && !skin.is(BlockTags.SAND) && !skin.is(BlockTags.TERRACOTTA)) skin = GRASS;
        TownGround.lay(level, c, x, z, top, skin, skin.is(BlockTags.SAND) || skin.is(BlockTags.TERRACOTTA) ? skin : DIRT);
    }

    /** Puts one column that was already finished back as it was drawn, where something wild has grown into it. */
    private void tidy(WorldGenLevel level, int x, int z) {
        int off = away(x, z);
        if (off > 0) {
            TownGround.trees(level, x, z, TownGround.surface(level, x, z), off, tree -> level.setBlock(tree, Blocks.AIR.defaultBlockState(), QUIET));
            return;
        }
        Map<BlockPos, BlockState> drawn = drawing(id);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        // Its cellars: a vein of dirt or a lava lake runs through walls as through rock.
        for (int y = origin.getY(); y <= lot.minY(); y++) {
            BlockState want = drawn.get(at.set(x, y, z).subtract(origin).rotate(back(turn))), is = level.getBlockState(at);
            if (want != null && !is.is(want.getBlock()) && !(is.isAir() && want.isAir())) level.setBlock(at, want.rotate(turn), QUIET);
        }
        for (int y = lot.minY(), top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y < top; y++) {
            if (!TownGround.wild(level.getBlockState(at.set(x, y, z)))) continue;
            BlockState want = drawn.get(at.subtract(origin).rotate(back(turn)));
            level.setBlock(at, want != null ? want.rotate(turn) : y == lot.minY() ? GRASS : Blocks.AIR.defaultBlockState(), QUIET);
        }
    }

    private static Rotation back(Rotation r) {
        return r == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : r == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : r;
    }

    /** Each drawing's blocks by their place on it, from its lowest corner (air where it is to be air). */
    private static final Map<ResourceLocation, Map<BlockPos, BlockState>> DRAWN = new ConcurrentHashMap<>();
    private static Map<BlockPos, BlockState> drawing(ResourceLocation id) {
        return DRAWN.computeIfAbsent(id, k -> {
            Blueprint drawing = Blueprint.load(k.getPath());
            BlockPos anchor = new BlockPos(drawing.anchorX, drawing.anchorY, drawing.anchorZ);
            Map<BlockPos, BlockState> out = new HashMap<>();
            for (Blueprint.Cell cell : drawing.cells()) out.put(cell.offset().offset(anchor), cell.state());
            return out;
        });
    }
}
