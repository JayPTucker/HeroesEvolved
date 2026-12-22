package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientAgedBlocks;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Block faces painted again: one big texture cut into sixteen-pixel tiles, one to a face, so however much ground is old it is
 * drawn as one flat quad a face, on the same pixels as the block under it, in the light of where it is. A tile is only
 * painted while something on it is changing ({@link ClientAgedBlocks}).
 */
public final class AgedTiles {
    public static final int TILE = 16, ACROSS = 64, MOST = ACROSS * ACROSS;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aged_blocks");
    private static final BitSet USED = new BitSet(MOST);
    private static final Map<TextureAtlasSprite, int[]> SPRITES = new HashMap<>();
    private static @Nullable DynamicTexture texture;

    /** One face of one block: its corners (x, y, z in the block, u, v over its sprite), what it looks like new, and its tile. */
    public static final class Face {
        public final @Nullable Direction side;
        public final int[] base;
        final float[] at;
        public ClientAgedBlocks.Cell cell;
        public int tile = -1;
        public float next, settled;
        public boolean painted;
        /** What never changes about its pixels (mottling, raggedness, how far from the hand), kept while the edge is on it: three to a pixel. */
        public float @Nullable [] keep;
        /** The pixel last asked for ({@link #at(int)}), in the block. */
        public float x, y, z;
        int light;
        private final float shade, ox, oy, oz, ux, uy, uz, vx, vy, vz;

        Face(@Nullable Direction side, int[] base, float[] at, float shade) {
            this.side = side; this.base = base; this.at = at; this.shade = shade;
            float du1 = at[8] - at[3], dv1 = at[9] - at[4], du3 = at[18] - at[3], dv3 = at[19] - at[4], det = du1 * dv3 - du3 * dv1;
            if (Math.abs(det) < 1e-6F) { ox = oy = oz = ux = uy = uz = vx = vy = vz = 0; return; }
            // How the spot moves with u and with v, from the three corners that give it.
            float ax = at[5] - at[0], ay = at[6] - at[1], az = at[7] - at[2], bx = at[15] - at[0], by = at[16] - at[1], bz = at[17] - at[2];
            ux = (ax * dv3 - bx * dv1) / det; uy = (ay * dv3 - by * dv1) / det; uz = (az * dv3 - bz * dv1) / det;
            vx = (bx * du1 - ax * du3) / det; vy = (by * du1 - ay * du3) / det; vz = (bz * du1 - az * du3) / det;
            ox = at[0] - ux * at[3] - vx * at[4]; oy = at[1] - uy * at[3] - vy * at[4]; oz = at[2] - uz * at[3] - vz * at[4];
        }
        public void at(int i) {
            float u = (i % TILE + .5F) / TILE, v = (i / TILE + .5F) / TILE;
            x = ox + ux * u + vx * v; y = oy + uy * u + vy * v; z = oz + uz * u + vz * v;
        }
        /** Sets a pixel (argb; 0 leaves the block showing). */
        public void put(int i, int argb) {
            if (tile < 0 || texture == null || texture.getPixels() == null) return;
            texture.getPixels().setPixelRGBA(tile % ACROSS * TILE + i % TILE, tile / ACROSS * TILE + i / TILE, argb >>> 24 == 0 ? 0 : argb & 0xFF00FF00 | (argb & 255) << 16 | argb >> 16 & 255);
        }
    }

    private AgedTiles() {}

    /** A resource pack changed: every sprite is read again. (This one event comes on the mod's own bus.) */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Packs {
        private Packs() {}
        @SubscribeEvent public static void stitched(net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent e) { SPRITES.clear(); }
    }

    /** The visible faces of a block as it stands (as if {@code gone} weren't there: a wall seen through), each with a tile of its own while there are any. */
    public static List<Face> faces(ClientLevel level, BlockPos pos, BlockState state, @Nullable Map<BlockPos, ?> gone) {
        List<Face> out = new ArrayList<>();
        if (state.isAir() || state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return out;
        Minecraft mc = Minecraft.getInstance();
        var model = mc.getBlockRenderer().getBlockModel(state);
        RandomSource random = RandomSource.create();
        for (int d = 0; d <= 6; d++) {
            Direction side = d == 6 ? null : Direction.from3DDataValue(d);
            if (side != null) {
                BlockPos next = pos.relative(side);
                if (gone != null ? gone.containsKey(next) : !Block.shouldRenderFace(state, level, pos, side, next)) continue;
            }
            random.setSeed(state.getSeed(pos));
            int n = 0;
            for (BakedQuad quad : model.getQuads(state, side, random)) {
                if (++n > 14) break;
                TextureAtlasSprite sprite = quad.getSprite();
                if (sprite.contents().name().getPath().contains("overlay")) continue;
                int tint = quad.isTinted() ? mc.getBlockColors().getColor(state, level, pos, quad.getTintIndex()) & 0xFFFFFF : 0xFFFFFF;
                Face face = new Face(quad.getDirection(), tinted(read(sprite), tint), corners(quad, sprite), level.getShade(quad.getDirection(), quad.isShade()));
                face.tile = USED.nextClearBit(0);
                if (face.tile >= MOST) return out;
                USED.set(face.tile);
                relight(level, face, pos);
                out.add(face);
            }
        }
        return out;
    }
    private static float[] corners(BakedQuad quad, TextureAtlasSprite s) {
        int[] v = quad.getVertices();
        int stride = v.length / 4;
        float[] out = new float[20];
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 3; k++) out[i * 5 + k] = Float.intBitsToFloat(v[i * stride + k]);
            out[i * 5 + 3] = (Float.intBitsToFloat(v[i * stride + 4]) - s.getU0()) / (s.getU1() - s.getU0());
            out[i * 5 + 4] = (Float.intBitsToFloat(v[i * stride + 5]) - s.getV0()) / (s.getV1() - s.getV0());
        }
        return out;
    }
    private static int[] tinted(int[] base, int tint) {
        if (tint == 0xFFFFFF) return base;
        int[] out = new int[base.length];
        for (int i = 0; i < out.length; i++) {
            int c = base[i];
            out[i] = c & 0xFF000000 | (c >> 16 & 255) * (tint >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (tint >> 8 & 255) / 255 << 8 | (c & 255) * (tint & 255) / 255;
        }
        return out;
    }
    /** A sprite's first frame, sixteen by sixteen, argb. */
    static int[] read(TextureAtlasSprite sprite) {
        return SPRITES.computeIfAbsent(sprite, s -> {
            int[] out = new int[TILE * TILE];
            NativeImage image = s.contents().getOriginalImage();
            int w = s.contents().width(), h = s.contents().height();
            for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                int c = image.getPixelRGBA(Math.min(w - 1, x * w / TILE), Math.min(h - 1, y * h / TILE));
                out[y * TILE + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
            }
            return out;
        });
    }
    /** The middling colour of a block's side, for what falls off it. */
    public static int colour(BlockState state, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (state.isAir()) return Ageing.EARTH;
        int[] px = read(mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(state));
        long r = 0, g = 0, b = 0; int n = 0;
        for (int c : px) if (c >>> 24 > 25) { r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; n++; }
        return n == 0 ? Ageing.EARTH : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    public static void relight(ClientLevel level, Face f) { relight(level, f, f.cell.pos); }
    private static void relight(ClientLevel level, Face f, BlockPos pos) { f.light = LevelRenderer.getLightColor(level, f.side == null ? pos : pos.relative(f.side)); if (f.light == 0) f.light = LevelRenderer.getLightColor(level, pos.above()); }

    public static void free(Face f) { if (f.tile >= 0) USED.clear(f.tile); f.tile = -1; }

    public static void upload(Face f) {
        if (texture == null || texture.getPixels() == null || f.tile < 0) return;
        texture.bind();
        int x = f.tile % ACROSS * TILE, y = f.tile / ACROSS * TILE;
        texture.getPixels().upload(0, x, y, x, y, TILE, TILE, false, false);
    }

    private static ResourceLocation id() {
        if (texture == null) { texture = new DynamicTexture(new NativeImage(ACROSS * TILE, ACROSS * TILE, true)); Minecraft.getInstance().getTextureManager().register(ID, texture); }
        return ID;
    }
    /** Has to be there before the first tile is painted. */
    public static void ready() { id(); }
    public static RenderType solid() { return RenderType.entityCutoutNoCullZOffset(id()); }
    public static RenderType clear() { return RenderType.entityTranslucent(id()); }

    public static void draw(VertexConsumer out, PoseStack.Pose pose, Face f, BlockPos at, Vec3 camera) {
        float x = (float) (at.getX() - camera.x), y = (float) (at.getY() - camera.y), z = (float) (at.getZ() - camera.z), lift = .0015F;
        int shade = Math.round(255 * f.shade);
        float nx = f.side == null ? 0 : f.side.getStepX() * lift, ny = f.side == null ? 0 : f.side.getStepY() * lift, nz = f.side == null ? 0 : f.side.getStepZ() * lift;
        float u = f.tile % ACROSS / (float) ACROSS, v = f.tile / ACROSS / (float) ACROSS, inset = .01F;
        for (int i = 0; i < 4; i++)
            out.addVertex(pose, x + f.at[i * 5] + nx, y + f.at[i * 5 + 1] + ny, z + f.at[i * 5 + 2] + nz).setColor(shade, shade, shade, 255)
                    .setUv(u + Math.clamp(f.at[i * 5 + 3], inset / TILE, 1 - inset / TILE) / ACROSS, v + Math.clamp(f.at[i * 5 + 4], inset / TILE, 1 - inset / TILE) / ACROSS)
                    // Lit by its own shade above, as blocks are: every face is given the light that falls straight down.
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(f.light).setNormal(pose, 0, 1, 0);
    }
}
