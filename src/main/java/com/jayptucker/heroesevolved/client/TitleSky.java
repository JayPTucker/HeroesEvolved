package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

import java.io.IOException;

/**
 * The Earth behind the title screen and the other menus, a world of blocks with an aurora standing round it: one shader over the whole screen
 * ({@code shaders/core/heroes_title}), which steps a ray through the blocks and the curtains for every pixel. Its blocks are
 * two pictures ({@code tools/generate-title.py}).
 *
 * <p>It is drawn into a picture of its own and that is laid over the stars and the sun, so that how fine it is can follow
 * the graphics card: {@link #pace} times it on the card, and takes a coarser or a finer picture until it fits. Where that
 * can't be trusted, {@link #watch} counts slow frames.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TitleSky {
    private static final ResourceLocation LAND = TitleMenu.texture("earth_land"), FORM = TitleMenu.texture("earth_form");
    /** How many pixels of the picture there are to one of the screen, each way. */
    private static final float[] FINE = {0.4F, 0.55F, 0.75F, 1, 1.5F};
    /** The most the picture ever holds: a 4K screen's pixels. */
    private static final float MOST = 3840 * 2160;
    /** How long it may take on the card, in ms: a coarser picture over the first, a finer one if that would stay under the second. */
    private static final float SLOW = 7, QUICK = 4.5F;

    private static ShaderInstance shader;
    private static RenderTarget picture;
    private static int fine = 3;
    /** Set by previews, whose computer has no graphics card to time: this fine, whatever it costs. 0 to follow the card. */
    private static float held;
    /** So long a frame, in ms, is a slow menu whatever the card's own clock says; so many of them in a row, and the picture is made coarser for good. */
    private static final float LATE = 45;
    private static final int ENOUGH = 8;
    private static final int[] times = new int[2];
    private static int finest = FINE.length - 1, late;
    private static long drawn;
    private static boolean timing, broken;
    private static int wait;

    private TitleSky() {}

    @SubscribeEvent public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_title"), DefaultVertexFormat.POSITION_TEX), s -> shader = s);
        } catch (IOException | RuntimeException failed) {
            HeroesEvolved.LOGGER.warn("The title screen has no Earth: its shader did not load", failed);
        }
    }

    /** Keeps the picture this fine (1: a pixel for a pixel), or follows the graphics card again at 0. */
    public static void hold(float fineness) {
        held = fineness;
    }

    /** Whether there is an Earth to look at: its shader loaded, and has drawn whenever it was asked. */
    static boolean ready() {
        return shader != null && !broken;
    }

    static void draw(GuiGraphics graphics, TitleScene scene) {
        if (!ready()) return;
        try {
            watch();
            paint(scene);
            lay(graphics, scene);
        } catch (RuntimeException failed) {
            // The name, the eclipse and the buttons still stand on the stars.
            broken = true;
            HeroesEvolved.LOGGER.warn("The title screen's Earth could not be drawn", failed);
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }

    private static void paint(TitleScene scene) {
        var window = Minecraft.getInstance().getWindow();
        int across = Math.max(1, window.getWidth()), down = Math.max(1, window.getHeight());
        float detail = Math.min(held > 0 ? held : FINE[fine], Mth.sqrt(MOST / ((float) across * down)));
        int wide = Math.max(1, Math.round(across * detail)), high = Math.max(1, Math.round(down * detail));
        if (picture == null) {
            picture = new TextureTarget(wide, high, false, Minecraft.ON_OSX);
            picture.setFilterMode(GL11.GL_LINEAR);
        } else if (picture.width != wide || picture.height != high) {
            picture.resize(wide, high, Minecraft.ON_OSX);
            picture.setFilterMode(GL11.GL_LINEAR);
        }
        picture.bindWrite(true);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, LAND);
        RenderSystem.setShaderTexture(1, FORM);
        shader.safeGetUniform("Eye").set(scene.eye());
        TitleView view = scene.view();
        shader.safeGetUniform("Look").set(view.x(), view.y(), view.z(), high);
        shader.safeGetUniform("Sun").set(scene.sun());
        shader.safeGetUniform("Glow").set(scene.glow());
        shader.safeGetUniform("Rim").set(scene.rim());
        // Every pixel is told how far it is from the place the camera looks at, in screen heights.
        float side = 0.5F * scene.width() / scene.height(), bottom = view.middle() - 1, top = view.middle();
        BufferBuilder sheet = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        sheet.addVertex(-1, -1, 0).setUv(-side, bottom);
        sheet.addVertex(1, -1, 0).setUv(side, bottom);
        sheet.addVertex(1, 1, 0).setUv(side, top);
        sheet.addVertex(-1, 1, 0).setUv(-side, top);
        boolean timed = begin();
        BufferUploader.drawWithShader(sheet.buildOrThrow());
        if (timed) GL33.glQueryCounter(times[1], GL33.GL_TIMESTAMP);
        RenderSystem.enableCull();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        pace();
    }

    /** Over what is there already: the land covers it, the light only adds to it. */
    private static void lay(GuiGraphics graphics, TitleScene scene) {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        var matrix = graphics.pose().last().pose();
        BufferBuilder sheet = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        sheet.addVertex(matrix, 0, scene.height(), 0).setUv(0, 0);
        sheet.addVertex(matrix, scene.width(), scene.height(), 0).setUv(1, 0);
        sheet.addVertex(matrix, scene.width(), 0, 0).setUv(1, 1);
        sheet.addVertex(matrix, 0, 0, 0).setUv(0, 1);
        BufferUploader.drawWithShader(sheet.buildOrThrow());
        RenderSystem.defaultBlendFunc();
    }

    /** Not every driver times the card truly (some answer nothing, some what the processor did), so the frames are counted as well. */
    private static void watch() {
        long now = System.nanoTime();
        float took = (now - drawn) / 1e6F;
        drawn = now;
        // (Behind other windows a menu may be slowed on purpose. A second or more is no frame: it was loading, or another screen was up.)
        boolean slow = held <= 0 && took > LATE && took < 1000 && Minecraft.getInstance().isWindowActive();
        late = slow ? late + 1 : 0;
        if (late < ENOUGH || fine == 0) return;
        finest = --fine;
        late = 0;
        HeroesEvolved.LOGGER.debug("The title screen's Earth is slow ({} ms a frame): drawn {} fine from now on", took, FINE[fine]);
    }

    /** Has the card note the time, unless it still owes the last answer. Two notes, not a stopwatch: F3's own would clash with one. */
    private static boolean begin() {
        if (held > 0 || timing || wait-- > 0) return false;
        if (times[0] == 0) GL15.glGenQueries(times);
        GL33.glQueryCounter(times[0], GL33.GL_TIMESTAMP);
        return timing = true;
    }

    /** Takes the card's answer once it has one, a few frames on, and never waits for it. */
    private static void pace() {
        if (!timing || GL15.glGetQueryObjecti(times[1], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
        timing = false;
        float took = (GL33.glGetQueryObjectui64(times[1], GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjectui64(times[0], GL15.GL_QUERY_RESULT)) / 1e6F;
        if (took <= 0) return;
        int before = fine;
        if (took > SLOW && fine > 0) fine--;
        else if (fine < finest && took * Mth.square(FINE[fine + 1] / FINE[fine]) < QUICK) fine++;
        // A new picture has to settle before it is judged; one that fits is looked at again now and then.
        wait = fine != before ? 6 : 90;
        if (fine != before) HeroesEvolved.LOGGER.debug("The title screen's Earth took the card {} ms: drawn {} fine now", took, FINE[fine]);
    }
}
