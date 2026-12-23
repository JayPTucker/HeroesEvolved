package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.newworld.CloudGeometry;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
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
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;

/**
 * Between the rift's light and your eyes opening on the sky: you fall through clouds for as long as your own game takes to
 * load the new world ({@link CloudGeometry}), the hole's violet light still streaming off your hands. Through a gap in them
 * you see the land, a long way down in the sun, and the white dome of the first town on it, on the side it really is. It is
 * a picture of its own ({@code heroes_cloudfall.fsh}), so it needs nothing of the world it hides; that world is drawn under
 * it all the while, and the clouds don't break until the land below is there and drawn, or {@link CloudGeometry#MOST} has
 * gone by. {@link LandfallClient} keeps its place in the fall, and waits for it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CloudFall {
    /** The clouds are worked out at no more than this many dots high, and laid over the whole picture. */
    private static final int FINE = 400;
    private static @Nullable ShaderInstance shader;
    private static @Nullable TextureTarget small;
    private static boolean broken;
    private static int frames;
    /** Ticks since it began, or -1; since the clouds were told to break, or -1; and how white it began. */
    private static int age = -1, leaving = -1;
    private static float light, drawn;

    private CloudFall() {}

    @SubscribeEvent public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_cloudfall"),
                    DefaultVertexFormat.POSITION_TEX), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("The clouds of the fall are off: their shader did not load", failed);
        }
    }

    public static boolean on() { return age >= 0; }
    /** Whether there is a picture of them: if not, the rift's light stays over the screen for as long. */
    static boolean seen() { return on() && shader != null && !broken; }
    /** Frames drawn, and how much of the land asked for was there at last look (previews). */
    public static int frames() { return frames; }
    public static float drawn() { return drawn; }
    /** Ticks since it began. */
    public static float age(float partial) { return age + (Minecraft.getInstance().isPaused() ? 0 : partial); }

    static void begin(float white) { age = 0; leaving = -1; light = white; drawn = 0; }
    static void stop() { age = leaving = -1; }

    /** One tick of it, falling toward {@code aim}. True once they are through, in white. */
    static boolean tick(Minecraft mc, Vec3 aim) {
        age++;
        if (leaving >= 0) {
            if (++leaving <= CloudGeometry.OUT) return false;
            HeroesEvolved.LOGGER.info("Through the clouds after {} ticks, {}% of the land in sight drawn", age, Math.round(drawn * 100));
            stop();
            return true;
        }
        if (age % 2 == 0 || age >= CloudGeometry.MOST) {
            drawn = land(mc, aim, CloudGeometry.round(age));
            if (CloudGeometry.over(age, drawn)) leaving = 0;
        }
        return false;
    }

    /** How much of the land within {@code round} chunks of {@code aim}, of what can be seen from here, is there and drawn. */
    private static float land(Minecraft mc, Vec3 aim, int round) {
        double high = Math.max(16, mc.gameRenderer.getMainCamera().getPosition().y - aim.y), half = Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        // What is out of sight is never drawn, so it is never waited for.
        int up = Mth.clamp((int) (high * half / 16) - 1, 1, round), across = Mth.clamp((int) (high * half * mc.getWindow().getWidth() / mc.getWindow().getHeight() / 16) - 1, 1, round);
        int most = Math.max(1, mc.options.getEffectiveRenderDistance() - 1), cx = Mth.floor(aim.x) >> 4, cz = Mth.floor(aim.z) >> 4, all = 0, there = 0;
        // Straight down, facing south (LandfallClient.look): across is east to west.
        for (int x = -Math.min(across, most); x <= Math.min(across, most); x++) for (int z = -Math.min(up, most); z <= Math.min(up, most); z++) {
            if (x * x + z * z > most * most) continue;
            all++;
            if (!(mc.level.getChunkSource().getChunk(cx + x, cz + z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
            int bx = chunk.getPos().getMiddleBlockX(), bz = chunk.getPos().getMiddleBlockZ();
            if (mc.levelRenderer.isSectionCompiled(new BlockPos(bx, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz), bz))) there++;
        }
        return there / (float) all;
    }

    /** How far into the white it ends in, 0 to 1. */
    static float leaving() { return leaving < 0 ? 0 : Math.min(1, leaving / (float) CloudGeometry.OUT); }

    /** How much light is over everything, hands and all: the rift's as it begins, the last cloud's as it ends. */
    static float white(float partial) {
        if (!on()) return 0;
        float t = age(partial), in = 1 - CloudGeometry.smooth(0, CloudGeometry.IN, t), out = leaving < 0 ? 0 : CloudGeometry.smooth(0, CloudGeometry.OUT, leaving + partial);
        return Math.max(in, out);
    }
    /** And its colour: out of the dark for someone who comes from nowhere (0xRRGGBB). */
    static int whiteness() {
        float k = leaving >= 0 ? 1 : light;
        int c = com.jayptucker.heroesevolved.client.hole.HeldClient.LIGHT;
        return Math.round((c >> 16 & 255) * k) << 16 | Math.round((c >> 8 & 255) * k) << 8 | Math.round((c & 255) * k);
    }

    /** The game's own loading screen, which is up for the first of it, gives way. */
    @SubscribeEvent public static void loading(ScreenEvent.Render.Pre event) {
        if (seen() && event.getScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) event.setCanceled(true);
    }

    /** Over all the world has drawn, and under your own hands ({@code client/hole/FloatingArms}). */
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !seen()) return;
        Minecraft mc = Minecraft.getInstance();
        float t = age(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        RenderTarget main = mc.getMainRenderTarget();
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        float k = Math.min(1, FINE / (float) main.height);
        int w = Math.max(1, Math.round(main.width * k)), h = Math.max(1, Math.round(main.height * k));
        try {
            if (small == null) small = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            else if (small.width != w || small.height != h) small.resize(w, h, Minecraft.ON_OSX);
            small.setFilterMode(GL11.GL_LINEAR);
            float sway = VisualComfort.shakeScale(), high = .7F;
            shader.safeGetUniform("Fallen").set(t * .17F);
            shader.safeGetUniform("Turn").set(sway * .12F * Mth.sin(t * .021F) + t * .0012F);
            shader.safeGetUniform("Lens").set(high * main.width / main.height, high);
            TownAheadPayload.Place town = FirstTownClient.town();
            float x = 0, y = 0;
            if (town != null && mc.player != null) {
                // Looking down with south at the top, east is on the left.
                Vec3 way = Vec3.atCenterOf(town.bell()).subtract(mc.player.position()).multiply(1, 0, 1).normalize();
                x = (float) -way.x; y = (float) way.z;
            }
            shader.safeGetUniform("Gap").set(x * .16F, y * .12F, .60F * CloudGeometry.gap(t), CloudGeometry.smooth(CloudGeometry.GAP, CloudGeometry.SHUTS, t));
            shader.safeGetUniform("Town").set(x * .22F, y * .17F, town == null ? 0F : .5F + (town.bell().getX() * 31 + town.bell().getZ() & 7) * .3F, town == null ? 0F : 1F);
            shader.safeGetUniform("Glint").set(CloudGeometry.glint(t) * (VisualComfort.reduceFlashing() ? .3F : 1));
            shader.safeGetUniform("Trail").set(.3F + .7F * (1 - CloudGeometry.smooth(10, 70, t)));
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.disableCull(); RenderSystem.depthMask(false);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, small.getColorTextureId());
            shader.safeGetUniform("Part").set(0F);
            RenderSystem.setShaderTexture(0, 0);
            small.bindWrite(true);
            quad();
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            RenderSystem.viewport(0, 0, main.width, main.height);
            shader.safeGetUniform("Part").set(1F);
            RenderSystem.setShaderTexture(0, small.getColorTextureId());
            quad();
            frames++;
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("The clouds of the fall failed to draw and are now off", failure);
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            RenderSystem.viewport(0, 0, main.width, main.height);
            RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableCull(); RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        }
    }

    private static void quad() {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(-1, -1, 0).setUv(0, 0);
        b.addVertex(1, -1, 0).setUv(1, 0);
        b.addVertex(1, 1, 0).setUv(1, 1);
        b.addVertex(-1, 1, 0).setUv(0, 1);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }
}
