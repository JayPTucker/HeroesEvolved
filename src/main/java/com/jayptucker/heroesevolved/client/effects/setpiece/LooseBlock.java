package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A block drawn out of its place, in the colour it has where it is. The game's own way of drawing a single block gives
 * grass and leaves one fixed green, so a piece of a meadow lifted out of it never matched the meadow.
 */
public final class LooseBlock {
    private LooseBlock() {}

    public static void draw(BlockRenderDispatcher blocks, BlockState state, PoseStack pose, MultiBufferSource buffers, int light, BlockAndTintGetter level, BlockPos at) {
        int tint = state.getRenderShape() == RenderShape.MODEL ? Minecraft.getInstance().getBlockColors().getColor(state, level, at, 0) : -1;
        if (tint == -1) { blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null); return; }
        var model = blocks.getBlockModel(state);
        float red = (tint >> 16 & 255) / 255F, green = (tint >> 8 & 255) / 255F, blue = (tint & 255) / 255F;
        for (var type : model.getRenderTypes(state, RandomSource.create(42), ModelData.EMPTY))
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type, false)), state, model, red, green, blue, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
    }
}
