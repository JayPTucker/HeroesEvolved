package com.jayptucker.heroesevolved.client.landfalls;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.landfalls.Chart;
import com.jayptucker.heroesevolved.landfalls.ChartLayout;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The finished picture of a {@link Chart}, as a texture: painted once ({@link ChartPainter}, on a worker thread), and again when the chart
 * or somebody's skin on it changes. There is one chart to a world, so one picture is kept.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ChartPictures {
    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "landfalls/chart"),
            LILY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/lily.png");
    /** Skins still on their way are looked for again this often. */
    private static final long AGAIN = 1000;

    private static @Nullable Chart of;
    private static @Nullable CompletableFuture<int[]> painting;
    private static boolean ready;
    private static long looked;
    /** The skins the picture was painted with. */
    private static Map<UUID, ResourceLocation> worn = Map.of();
    private static final Map<ResourceLocation, Portrait.Skin> READ = new HashMap<>();

    private ChartPictures() {}

    /** The picture of {@code chart}, or null while the first is still being painted. (The last one stands while a new one is.) */
    static @Nullable ResourceLocation of(Chart chart) {
        RenderSystem.assertOnRenderThread();
        if (painting != null) { if (painting.isDone()) hang(); }
        else if (!chart.equals(of) || Util.getMillis() - looked > AGAIN) {
            looked = Util.getMillis();
            Map<UUID, ResourceLocation> wear = new HashMap<>();
            Map<UUID, Portrait.Skin> skins = new HashMap<>();
            for (Chart.Fallen f : chart.fallen()) {
                PlayerSkin skin = skin(f);
                Portrait.Skin read = read(skin);
                if (read == null) continue;
                wear.put(f.id(), skin.texture());
                skins.put(f.id(), read);
            }
            if (!chart.equals(of) || !wear.equals(worn)) {
                of = chart;
                worn = wear;
                Portrait.Skin lily = chart.lily() ? read(new PlayerSkin(LILY, null, null, null, PlayerSkin.Model.SLIM, true)) : null;
                painting = CompletableFuture.supplyAsync(() -> ChartPainter.paint(chart, skins::get, lily), Util.backgroundExecutor());
            }
        }
        return ready ? PICTURE : null;
    }

    private static void hang() {
        CompletableFuture<int[]> done = painting;
        painting = null;
        int[] px;
        try { px = done.join(); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.warn("The Navigator's chart could not be painted", broken); return; }
        // Smaller copies of itself as well, or its threads crawl from across the room.
        NativeImage[] levels = new NativeImage[4];
        int w = ChartLayout.W, h = ChartLayout.H;
        for (int l = 0; l < levels.length; l++) {
            if (l > 0) { px = half(px, w, h); w /= 2; h /= 2; }
            levels[l] = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = px[y * w + x];
                levels[l].setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
            }
        }
        Minecraft.getInstance().getTextureManager().register(PICTURE, new Picture(levels));
        ready = true;
    }
    private static int[] half(int[] px, int w, int h) {
        int[] out = new int[w * h / 4];
        for (int y = 0; y < h / 2; y++) for (int x = 0; x < w / 2; x++) {
            int a = px[2 * y * w + 2 * x], b = px[2 * y * w + 2 * x + 1], c = px[(2 * y + 1) * w + 2 * x], d = px[(2 * y + 1) * w + 2 * x + 1], v = 0xFF000000;
            for (int s = 0; s <= 16; s += 8) v |= ((a >> s & 255) + (b >> s & 255) + (c >> s & 255) + (d >> s & 255) + 2) / 4 << s;
            out[y * (w / 2) + x] = v;
        }
        return out;
    }

    /** One picture with its smaller copies, smooth between pixels. */
    private static final class Picture extends DynamicTexture {
        Picture(NativeImage[] levels) {
            super(levels[0]);
            // (Its own constructor made room for the one size only.)
            com.mojang.blaze3d.platform.TextureUtil.prepareImage(getId(), levels.length - 1, ChartLayout.W, ChartLayout.H);
            bind();
            for (int l = 0; l < levels.length; l++) levels[l].upload(l, 0, 0, 0, 0, levels[l].getWidth(), levels[l].getHeight(), false, l > 0);
            smooth();
        }
        private void smooth() { bind(); super.setFilter(true, true); }
        /** (A render type sets this as it likes; this picture stays smooth.) */
        @Override public void setFilter(boolean blur, boolean mipmap) { super.setFilter(true, true); }
    }

    // ------------------------------------------------------------------ skins

    /** What somebody wears now if they are here, else what they wore when last seen, else what the game gives a stranger. */
    private static PlayerSkin skin(Chart.Fallen f) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(f.id());
        if (info != null) return info.getSkin();
        if (f.skin().isEmpty()) return DefaultPlayerSkin.get(f.id());
        GameProfile profile = new GameProfile(f.id(), f.name());
        profile.getProperties().put("textures", new Property("textures", f.skin()));
        PlayerSkin skin = mc.getSkinManager().getInsecureSkin(profile);
        return skin == null ? DefaultPlayerSkin.get(f.id()) : skin;
    }
    /** A skin's pixels, read back from the graphics card once; null while it isn't there yet. */
    private static Portrait.@Nullable Skin read(PlayerSkin skin) {
        Portrait.Skin have = READ.get(skin.texture());
        if (have != null) return have;
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(skin.texture());
            GlStateManager._bindTexture(texture.getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || h < 32 || w > 1024 || h > 1024) return null;
            int[] px = new int[w * h];
            try (NativeImage image = new NativeImage(w, h, false)) {
                image.downloadTexture(0, false);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int c = image.getPixelRGBA(x, y); px[y * w + x] = c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16; }
            }
            Portrait.Skin read = Portrait.of(w, h, px, skin.model() == PlayerSkin.Model.SLIM);
            if (read != null) READ.put(skin.texture(), read);
            return read;
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.debug("Could not read the skin {}", skin.texture(), broken);
            return null;
        } finally { GlStateManager._bindTexture(bound); }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        READ.clear();
        worn = Map.of();
        of = null;
        painting = null;
        if (ready) Minecraft.getInstance().getTextureManager().release(PICTURE);
        ready = false;
    }
}
