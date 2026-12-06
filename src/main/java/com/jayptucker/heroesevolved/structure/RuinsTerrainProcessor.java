package com.jayptucker.heroesevolved.structure;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lets a hill or a wood keep its ground where a ruin is placed (vanilla's {@code protected_blocks}: no cell of the
 * template replaces a block in the tag), except the ruin's loot chest: that is always placed, with room above it to
 * open, even inside a slope, a riverbed or a tree trunk. Ruins hold the story's books (Claire's days, the survivors'
 * tales), and a chest left out by the terrain lost them.
 */
public final class RuinsTerrainProcessor extends StructureProcessor {
    public static final MapCodec<RuinsTerrainProcessor> CODEC = TagKey.hashedCodec(Registries.BLOCK)
            .xmap(RuinsTerrainProcessor::new, processor -> processor.keep).fieldOf("value");

    private final TagKey<Block> keep;

    public RuinsTerrainProcessor(TagKey<Block> keep) { this.keep = keep; }

    @Override protected StructureProcessorType<?> getType() { return RuinsWorldgen.TERRAIN.get(); }

    /** A cell that holds the ruin's loot. */
    public static boolean loot(StructureTemplate.StructureBlockInfo cell) {
        return cell.nbt() != null && cell.nbt().contains("LootTable");
    }

    @Override public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pivot,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
        if (loot(placed)) return placed;
        return level.getBlockState(placed.pos()).is(keep) ? null : placed;
    }

    @Override public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pivot,
            List<StructureTemplate.StructureBlockInfo> originals, List<StructureTemplate.StructureBlockInfo> processed, StructurePlaceSettings settings) {
        Set<BlockPos> above = new HashSet<>();
        for (var cell : processed) if (loot(cell)) above.add(cell.pos().above());
        if (above.isEmpty()) return processed;
        // The lid needs air over it: clear the cell above a chest that the ground kept, as the template drew it.
        var result = new ArrayList<StructureTemplate.StructureBlockInfo>(processed.size() + above.size());
        for (var cell : processed) if (!above.contains(cell.pos()) || cell.state().isAir()) result.add(cell);
        var box = settings.getBoundingBox();
        for (BlockPos pos : above)
            if ((box == null || box.isInside(pos)) && result.stream().noneMatch(cell -> cell.pos().equals(pos)))
                result.add(new StructureTemplate.StructureBlockInfo(pos, (wet(level, pos) ? Blocks.WATER : Blocks.AIR).defaultBlockState(), null));
        return result;
    }

    /** Under the sea the gap is water, never an air pocket in the seabed. */
    private static boolean wet(LevelReader level, BlockPos pos) {
        if (RuinWater.water(level, pos.above())) return true;
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) if (RuinWater.water(level, pos.relative(side))) return true;
        return false;
    }
}
