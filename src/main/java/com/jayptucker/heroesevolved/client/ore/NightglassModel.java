package com.jayptucker.heroesevolved.client.ore;

import com.jayptucker.heroesevolved.ore.Unlit;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Nightglass Ore: deepslate on every face that any light falls on, and the glass shining on the ones left in the dark. The
 * game builds a section again whenever light changes in it, so putting a torch out is all it takes. In the hand it shows.
 */
public final class NightglassModel extends BakedModelWrapper<BakedModel> {
    /** Which faces are lit, a bit each by {@link Direction#get3DDataValue}. */
    private static final ModelProperty<Integer> LIT = new ModelProperty<>();

    public NightglassModel(BakedModel plain) { super(plain); }

    /** Whether light falls on the {@code face} of the block at {@code pos}, as far as anyone can tell by looking. */
    public static boolean lit(BlockAndTintGetter level, BlockPos pos, Direction face) {
        BlockPos before = pos.relative(face);
        return Math.max(level.getBrightness(LightLayer.BLOCK, before), level.getBrightness(LightLayer.SKY, before)) > Unlit.DARK;
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        int lit = 0;
        for (Direction face : Direction.values()) if (lit(level, pos, face)) lit |= 1 << face.get3DDataValue();
        return super.getModelData(level, pos, state, data).derive().with(LIT, lit).build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        List<BakedQuad> all = super.getQuads(state, side, random, data, type);
        Integer lit = data.get(LIT);
        if (lit == null || lit == 0 || all.isEmpty()) return all;
        return all.stream().filter(q -> (lit & 1 << q.getDirection().get3DDataValue()) == 0 || !q.getSprite().contents().name().getPath().endsWith("_overlay")).toList();
    }
}
