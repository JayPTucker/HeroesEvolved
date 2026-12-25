package com.jayptucker.heroesevolved.client.landfalls;

import com.jayptucker.heroesevolved.landfalls.ChartBlock;
import com.jayptucker.heroesevolved.landfalls.ChartBlockEntity;
import com.jayptucker.heroesevolved.landfalls.ChartLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;

/**
 * Draws the Navigator's wall ({@link ChartBlock}) from its middle: a dark timber frame, and the painted sheet in it ({@link ChartPictures}),
 * each block of it in that block's own light, so a lamp in one corner lights that corner.
 */
public final class ChartRenderer implements BlockEntityRenderer<ChartBlockEntity> {
    private static final float W = ChartLayout.WIDE, H = ChartLayout.TALL, EDGE = .11F, DEEP = 2 / 16F, SHEET = 1.1F / 16F;
    private static final ResourceLocation TIMBER = ResourceLocation.withDefaultNamespace("block/dark_oak_planks");

    public ChartRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public AABB getRenderBoundingBox(ChartBlockEntity board) {
        boolean along = board.getBlockState().getValue(ChartBlock.FACING).getAxis() == Direction.Axis.Z;
        return new AABB(board.getBlockPos()).inflate(along ? 2 : 0, 1, along ? 0 : 2);
    }
    @Override public int getViewDistance() { return 48; }

    @Override public void render(ChartBlockEntity board, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (board.getLevel() == null) return;
        Direction facing = board.getBlockState().getValue(ChartBlock.FACING);
        pose.pushPose();
        // The board's own space: it faces +z, x to the reader's right, its bottom left corner at the origin, the wall at z 0.
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-W / 2, -1, -.5);
        PoseStack.Pose p = pose.last();
        // How light it is at each corner of the blocks it is made of.
        int[][] lit = new int[ChartLayout.WIDE + 1][ChartLayout.TALL + 1];
        for (int x = 0; x <= ChartLayout.WIDE; x++) for (int y = 0; y <= ChartLayout.TALL; y++) {
            int block = 0, sky = 0;
            for (int k = 0; k < 4; k++) {
                int cx = Math.clamp(x - (k & 1), 0, ChartLayout.WIDE - 1), cy = Math.clamp(y - (k >> 1), 0, ChartLayout.TALL - 1);
                BlockPos at = board.getBlockPos().relative(facing.getCounterClockWise(), cx - ChartLayout.WIDE / 2).above(cy - ChartLayout.TALL / 2);
                int l = LevelRenderer.getLightColor(board.getLevel(), at);
                block += l & 0xFFFF;
                sky += l >>> 16;
            }
            lit[x][y] = block / 4 | sky / 4 << 16;
        }
        ResourceLocation picture = ChartPictures.of(board.chart());
        if (picture != null) {
            VertexConsumer out = buffers.getBuffer(RenderType.entitySolid(picture));
            // (As if it faced up: a wall drawn as an entity is shaded by the way it faces, and paper with a lamp on it isn't that dark.)
            for (int x = 0; x < ChartLayout.WIDE; x++) for (int y = 0; y < ChartLayout.TALL; y++) for (int[] c : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
                float u = (x + c[0]) / W, v = (y + c[1]) / H;
                out.addVertex(p, EDGE + u * (W - 2 * EDGE), EDGE + v * (H - 2 * EDGE), SHEET).setColor(255, 255, 255, 255).setUv(u, 1 - v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit[x + c[0]][y + c[1]]).setNormal(p, 0, 1, 0);
            }
        }
        TextureAtlasSprite wood = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TIMBER);
        VertexConsumer out = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        int all = lit[ChartLayout.WIDE / 2][ChartLayout.TALL / 2];
        bar(out, p, wood, 0, 0, W, EDGE, light(lit[1][0], lit[4][0]));
        bar(out, p, wood, 0, H - EDGE, W, H, light(lit[1][3], lit[4][3]));
        bar(out, p, wood, 0, EDGE, EDGE, H - EDGE, light(lit[0][1], lit[0][2]));
        bar(out, p, wood, W - EDGE, EDGE, W, H - EDGE, light(lit[5][1], lit[5][2]));
        // Nobody has painted it yet: bare boards.
        if (picture == null) face(out, p, wood, new float[]{EDGE, EDGE, SHEET, W - EDGE, EDGE, SHEET, W - EDGE, H - EDGE, SHEET, EDGE, H - EDGE, SHEET}, 0, 0, 1, .55F, all);
        pose.popPose();
    }
    private static int light(int a, int b) { return ((a & 0xFFFF) + (b & 0xFFFF)) / 2 | ((a >>> 16) + (b >>> 16)) / 2 << 16; }

    /** One timber of the frame: its front, and the four sides that can be seen. */
    private static void bar(VertexConsumer out, PoseStack.Pose p, TextureAtlasSprite wood, float x0, float y0, float x1, float y1, int light) {
        face(out, p, wood, new float[]{x0, y0, DEEP, x1, y0, DEEP, x1, y1, DEEP, x0, y1, DEEP}, 0, 0, 1, .8F, light);
        face(out, p, wood, new float[]{x0, y1, DEEP, x1, y1, DEEP, x1, y1, 0, x0, y1, 0}, 0, 1, 0, .9F, light);
        face(out, p, wood, new float[]{x0, y0, 0, x1, y0, 0, x1, y0, DEEP, x0, y0, DEEP}, 0, -1, 0, .5F, light);
        face(out, p, wood, new float[]{x1, y0, DEEP, x1, y0, 0, x1, y1, 0, x1, y1, DEEP}, 1, 0, 0, .65F, light);
        face(out, p, wood, new float[]{x0, y0, 0, x0, y0, DEEP, x0, y1, DEEP, x0, y1, 0}, -1, 0, 0, .65F, light);
    }
    private static void face(VertexConsumer out, PoseStack.Pose p, TextureAtlasSprite wood, float[] c, float nx, float ny, float nz, float shade, int light) {
        // The grain runs along it: a plank's strip of the sprite, stretched no more than it has to be.
        boolean upright = Math.abs(c[7] - c[1]) > Math.abs(c[3] - c[0]);
        int tone = (int) (255 * shade);
        float[][] uv = upright ? new float[][]{{0, 0}, {0, .24F}, {1, .24F}, {1, 0}} : new float[][]{{0, .24F}, {1, .24F}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++)
            out.addVertex(p, c[i * 3], c[i * 3 + 1], c[i * 3 + 2]).setColor(tone, tone, tone, 255).setUv(wood.getU(uv[i][0]), wood.getV(uv[i][1]))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
