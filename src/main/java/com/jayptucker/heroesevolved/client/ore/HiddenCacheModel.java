package com.jayptucker.heroesevolved.client.ore;

import com.jayptucker.heroesevolved.ore.HiddenCacheBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A hidden chest, drawn as the block of wall it seems to be ({@link HiddenCacheBlock.Entity#mimic}): its own model, its own colours, its own chips when it is hit. */
public final class HiddenCacheModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<BlockState> AS = new ModelProperty<>();

    public HiddenCacheModel(BakedModel plain) { super(plain); }

    private static @Nullable BlockState as(ModelData data) { return data.get(AS); }
    private static BakedModel of(BlockState as) { return Minecraft.getInstance().getBlockRenderer().getBlockModel(as); }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return level.getBlockEntity(pos) instanceof HiddenCacheBlock.Entity cache ? ModelData.of(AS, cache.mimic()) : data;
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        BlockState as = as(data);
        return as == null ? super.getQuads(state, side, random, data, type) : of(as).getQuads(as, side, random, ModelData.EMPTY, type);
    }

    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        BlockState as = as(data);
        return as == null ? super.getRenderTypes(state, random, data) : of(as).getRenderTypes(as, random, ModelData.EMPTY);
    }

    @Override public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState as = as(data);
        return as == null ? super.getParticleIcon(data) : of(as).getParticleIcon(ModelData.EMPTY);
    }
}
