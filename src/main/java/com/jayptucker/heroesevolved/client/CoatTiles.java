package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.opengl.GL11;

/**
 * A piece of a creature's own coat, cut out of its own texture and made to repeat, so an arm that's come off a wolf is a wolf's: whatever
 * the wolf, whatever the texture pack, whoever's mod it's from. And the same for a block, as a skin somebody can wear ({@link #skin}).
 */
public final class CoatTiles {
    /** The tile, sixteen pixels across, and the colour it comes to on the whole. */
    public record Coat(ResourceLocation tile, float[] mean) {}
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final Coat PLAIN = new Coat(WHITE, new float[] {.62F, .52F, .44F});
    /** Nobody's that anybody's met. */
    static final Coat RED = new Coat(WHITE, new float[] {.56F, .22F, .17F});
    private static final int CUT = 8;
    private static final Map<String, Coat> COATS = new HashMap<>();
    private static final Map<Integer, ResourceLocation> SKINS = new HashMap<>();
    private CoatTiles() {}

    public static Coat of(ShapeshiftForm form) {
        Coat had = COATS.get(form.key());
        if (had != null) return had;
        Coat made = PLAIN;
        var level = Minecraft.getInstance().level;
        if (level == null) return PLAIN;
        try {
            LivingEntity e = MorphClient.creature(level, form);
            if (e != null) made = cut(texture(e), COATS.size());
        } catch (RuntimeException odd) { HeroesEvolved.LOGGER.debug("No coat for {}", form.key(), odd); }
        COATS.put(form.key(), made);
        return made;
    }
    private static <T extends LivingEntity> ResourceLocation texture(T e) { return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e).getTextureLocation(e); }

    /** The squarest bit of it that's all coat, and most like the rest of it: not an eye, and not a saddle. */
    private static Coat cut(ResourceLocation from, int n) {
        try (NativeImage image = read(from)) {
            if (image == null) return PLAIN;
            int w = image.getWidth(), h = image.getHeight();
            double r = 0, g = 0, b = 0; int all = 0;
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) { int c = image.getPixelRGBA(x, y); if (c >>> 24 < 200) continue; r += c & 255; g += c >> 8 & 255; b += c >> 16 & 255; all++; }
            if (all < CUT * CUT) return PLAIN;
            r /= all; g /= all; b /= all;
            int bx = -1, by = -1; double best = 1e9;
            int step = Math.max(1, w / 64);
            for (int x = 0; x + CUT <= w; x += step) for (int y = 0; y + CUT <= h; y += step) {
                double far = 0, mr = 0, mg = 0, mb = 0; boolean whole = true;
                for (int i = 0; i < CUT && whole; i++) for (int j = 0; j < CUT; j++) {
                    int c = image.getPixelRGBA(x + i, y + j);
                    if (c >>> 24 < 200) { whole = false; break; }
                    double dr = (c & 255) - r, dg = (c >> 8 & 255) - g, db = (c >> 16 & 255) - b;
                    far += Math.sqrt(dr * dr + dg * dg + db * db); mr += dr; mg += dg; mb += db;
                }
                if (!whole) continue;
                // Near the whole of it in colour, with a bit of a pattern left in.
                double score = Math.sqrt(mr * mr + mg * mg + mb * mb) / (CUT * CUT) + .35 * far / (CUT * CUT);
                if (score < best) { best = score; bx = x; by = y; }
            }
            if (bx < 0) return new Coat(WHITE, new float[] {(float) r / 255, (float) g / 255, (float) b / 255});
            NativeImage tile = new NativeImage(CUT * 2, CUT * 2, false);
            double tr = 0, tg = 0, tb = 0;
            for (int i = 0; i < CUT * 2; i++) for (int j = 0; j < CUT * 2; j++) {
                int c = image.getPixelRGBA(bx + (i < CUT ? i : CUT * 2 - 1 - i), by + (j < CUT ? j : CUT * 2 - 1 - j)) | 0xFF000000;
                tile.setPixelRGBA(i, j, c);
                tr += c & 255; tg += c >> 8 & 255; tb += c >> 16 & 255;
            }
            double of = 255.0 * CUT * CUT * 4;
            return new Coat(register("coat/" + n, tile), new float[] {(float) (tr / of), (float) (tg / of), (float) (tb / of)});
        }
    }
    private static ResourceLocation register(String path, NativeImage image) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return id;
    }
    /** Out of the resource packs; or, if it was only ever made in the game, back off the graphics card. */
    private static NativeImage read(ResourceLocation from) {
        try (var in = Minecraft.getInstance().getResourceManager().open(from)) { return NativeImage.read(in); } catch (java.io.IOException notAFile) { /* Below. */ }
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(from).getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < CUT || h < CUT || w > 1024 || h > 1024) return null;
            NativeImage image = new NativeImage(w, h, false);
            image.downloadTexture(0, false);
            return image;
        } finally { GlStateManager._bindTexture(bound); }
    }

    /** The top of a block, over and over, laid out as a player's skin is: every pixel of it the size of one of theirs. */
    public static ResourceLocation skin(int block, BlockAndTintGetter level, BlockPos at) {
        BlockState state = Block.stateById(block);
        int tint = Minecraft.getInstance().getBlockColors().getColor(state, level, at, 0);
        return SKINS.computeIfAbsent(block * 31 + (tint == -1 ? 0 : tint), id -> {
            var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
            var quads = model.getQuads(state, Direction.UP, RandomSource.create(1));
            BakedQuad top = quads.isEmpty() ? null : quads.getFirst();
            TextureAtlasSprite sprite = top == null ? model.getParticleIcon() : top.getSprite();
            boolean tinted = top != null && top.isTinted() && tint != -1;
            int w = sprite.contents().width(), h = sprite.contents().height();
            NativeImage skin = new NativeImage(64, 64, false);
            for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
                int c = sprite.getPixelRGBA(0, x % 16 * w / 16, y % 16 * h / 16);
                if (tinted) c = c & 0xFF000000 | (c >> 16 & 255) * (tint & 255) / 255 << 16 | (c >> 8 & 255) * (tint >> 8 & 255) / 255 << 8 | (c & 255) * (tint >> 16 & 255) / 255;
                skin.setPixelRGBA(x, y, c | 0xFF000000);
            }
            return register("ground/" + SKINS.size(), skin);
        });
    }
    /** Another resource pack, and everything's a different colour. */
    static void clear() {
        var textures = Minecraft.getInstance().getTextureManager();
        for (Coat c : COATS.values()) if (c.tile != WHITE) textures.release(c.tile);
        SKINS.values().forEach(textures::release);
        COATS.clear(); SKINS.clear();
    }
}
