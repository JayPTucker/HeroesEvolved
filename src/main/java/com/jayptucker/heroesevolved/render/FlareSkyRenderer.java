package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static org.lwjgl.opengl.GL11.GL_LEQUAL;

/**
 * The solar flare's sky (flare/SolarFlare), drawn the way the Eclipse's is ({@link EclipseSkyRenderer}): after the sky,
 * or after the scene under a shader pack, pushed out past every block.
 * <ul>
 *   <li><b>The sun</b> swells, ringed with its own gold glow and rays and the Eclipse's corona turned hot, with prominences looping off
 *   its edge; white-hot in the heat. At the start it flares: a bloom over everything for a few seconds. It keeps
 *   vanilla's square, glow and all, unless a shader pack draws a round sun ({@code IrisLink.roundSun()}, as the
 *   Eclipse asks): then it is round, with the round corona (the user, December 19, 2026).</li>
 *   <li><b>The wave</b>: the flare itself coming at Earth as a tidal wave of energy, spreading sideways out of the sun
 *   along the horizon, sheets of light with bright flowing crests, highest by it and fading away at each end. It grows as one over the distance left
 *   ({@link FlareGeometry#front}): a ripple by the sun at the start, towering over the sky in its last hours, gone as it
 *   hits (it has reached us).</li>
 *   <li><b>Auroras</b> at night: curtains of green, violet and gold hung round the whole sky, waving slowly, far from the
 *   poles as a great storm's are.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlareSkyRenderer {
    public static final float SKY_DISTANCE = 100.0F, SUN_HALF = 7.5F;
    private static final ResourceLocation CORONA = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/corona_round.png");
    private static final int ROUND = 48;
    /** The aurora's curtains: their middle bearing (degrees from north), width (degrees), and colour lean. */
    private static final float[][] CURTAINS = {{0, 150, 0}, {70, 110, .4F}, {200, 140, .15F}, {290, 100, .7F}};

    private FlareSkyRenderer() {}

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { FlareClient.clear(); com.jayptucker.heroesevolved.client.FlareWatchClient.clear(); com.jayptucker.heroesevolved.client.TurningClient.clear(); }

    /** The horizon's fog warms with the sky (client/FlareClient.sky). */
    @SubscribeEvent
    public static void fog(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        if (!FlareClient.overhead() || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float[] c = FlareClient.fog(event.getRed(), event.getGreen(), event.getBlue(), (float) event.getPartialTick());
        event.setRed(c[0]);
        event.setGreen(c[1]);
        event.setBlue(c[2]);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        boolean pack = com.jayptucker.heroesevolved.client.effects.EffectShaders.pack();
        RenderLevelStageEvent.Stage stage = pack ? RenderLevelStageEvent.Stage.AFTER_PARTICLES : RenderLevelStageEvent.Stage.AFTER_SKY;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        // The new world is under the struck sun, countdown or none, and so are the fall into it and its title.
        float progress = FlareClient.shown(partial);
        if (event.getStage() != stage || mc.level == null || progress < 0
                || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float seconds = (mc.level.getGameTime() + partial) / 20F;
        float rain = mc.level.getRainLevel(partial);
        float scale = pack ? EclipseSkyRenderer.beyondTerrain(mc) / SKY_DISTANCE : 1;

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);
        additive();

        // Auroras, in the sky's own frame (round the viewer), at night.
        float night = Mth.clamp(mc.level.getStarBrightness(partial) * 2, 0, 1);
        // The storm's, not the light's.
        float aurora = FlareClient.overhead() ? night * FlareClient.auroras(partial) * (1 - rain * .6F) : 0;
        if (aurora > .01F) {
            PoseStack sky = new PoseStack();
            if (!pack) sky.mulPose(event.getModelViewMatrix());
            if (pack) sky.scale(scale, scale, scale);
            auroras(sky.last().pose(), seconds, aurora);
        }

        // The sun, in its own frame (the rotation vanilla uses).
        float visible = 1 - rain;
        // With the moon in front of it only its edge is left: the glare and rays go, the fire looping off it stays.
        float dark = com.jayptucker.heroesevolved.network.ClientEclipseState.darkness(partial);
        boolean round = pack && com.jayptucker.heroesevolved.compat.iris.IrisLink.roundSun();
        if (visible > .01F) {
            PoseStack sun = new PoseStack();
            if (!pack) sun.mulPose(event.getModelViewMatrix());
            sun.mulPose(Axis.YP.rotationDegrees(-90.0F));
            if (pack) sun.mulPose(Axis.ZP.rotationDegrees(com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation()));
            sun.mulPose(Axis.XP.rotationDegrees(mc.level.getTimeOfDay(partial) * 360.0F));
            if (pack) sun.scale(scale, scale, scale);
            // Laid over the sky, not added to it: gold added to a blue sky comes out cyan (the multiplayer check's
            // photographs, December 2026). Only the start's bloom is added light.
            RenderSystem.defaultBlendFunc();
            // The wave lies level with the horizon, as a tidal wave does, even where a pack tilts the sun's path (under
            // Complementary it ran corner to corner, the flare preview, December 19, 2026), its crest toward the zenith.
            // Thrown back from Noonday (client/TurningClient), it goes out of the sky as it is hit, and the scar closes.
            float thrown = com.jayptucker.heroesevolved.client.TurningClient.thrown(partial);
            float[] level = level(pack ? com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation() : 0, mc.level.getTimeOfDay(partial));
            sun.pushPose();
            sun.mulPose(Axis.YP.rotation(-level[0]));
            // Under a pack, light brighter than white: laid on at its plain colours it came out duller than the sky behind
            // it, a mustard cloth; brighter, the pack's own glow and grade make light of it.
            if (pack) RenderSystem.setShaderColor(PACK_LIGHT[0], PACK_LIGHT[1], PACK_LIGHT[2], 1);
            wave(sun.last().pose(), progress, seconds, visible * (1 - thrown), level[1]);
            sun.popPose();
            sun(sun.last().pose(), progress, seconds, visible, FlareClient.flash(partial), round, pack, 1 - .82F * dark);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (FlareClient.scarred()) scar(sun.last().pose(), progress, seconds, visible * (1 - thrown), FlareClient.flash(partial));
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------
    // The sun
    // ------------------------------------------------------------------

    /** Which way the sun stands at {@code dayTime}, on the path the shader pack gives it if one is on. */
    public static net.minecraft.world.phys.Vec3 sunAt(long dayTime) {
        var level = Minecraft.getInstance().level;
        if (level == null) return new net.minecraft.world.phys.Vec3(0, 1, 0);
        float tilt = com.jayptucker.heroesevolved.client.effects.EffectShaders.pack() ? com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation() : 0;
        Vector3f d = Axis.YP.rotationDegrees(-90.0F).mul(Axis.ZP.rotationDegrees(tilt)).mul(Axis.XP.rotationDegrees(level.dimensionType().timeOfDay(dayTime) * 360.0F)).transform(new Vector3f(0, 1, 0));
        return new net.minecraft.world.phys.Vec3(d.x, d.y, d.z);
    }

    private static void sun(Matrix4f m, float progress, float seconds, float visible, float flash, boolean round, boolean pack, float glare) {
        // A deep gold in the storm, whitening as its heat builds on its last day; as it hits it swells over the flash.
        float heat = FlareClient.hit(progress, flash);
        float size = SUN_HALF * Mth.lerp(FlareClient.swell(progress, flash), FlareGeometry.sunScale(Math.min(progress, .999F)), FlareGeometry.sunScale(progress));
        // A shader pack lays its own blue haze over what the sky draws: gold survives it, but a white-hot disc came out
        // grey-blue under Complementary (the flare preview, December 19, 2026). Under a pack it whitens only to cream.
        float whiteG = pack ? .86F : .95F, whiteB = pack ? .5F : .8F;
        float r = 1, g = Mth.lerp(heat, .66F, whiteG), b = Mth.lerp(heat, .26F, whiteB);
        float coreB = Mth.lerp(heat, .85F, pack ? .7F : 1), coreG = pack ? Mth.lerp(heat, 1, .95F) : 1;
        float pulse = .85F + .15F * Mth.sin(seconds * 1.7F);
        // Its own glow and rays, in its own gold: the Eclipse's halo texture is a green and violet swirl, and any tint
        // of it came out teal by day and olive and mauve in the heat (the multiplayer check's photographs).
        glow(m, size * .9F, size * 4.4F, r, g * .92F, b * .75F, (.5F + .3F * heat) * visible * glare, round);
        rays(m, size, seconds, r, g, b, (.35F + .3F * heat) * pulse * visible * glare, round);
        if (round) {
            sprite(m, CORONA, size * 3.1F, seconds * -.03F, r, g, b, (.55F + .3F * heat) * pulse * visible * glare);
            sprite(m, CORONA, size * 2.2F, Mth.PI + seconds * .05F, r, g, b, .6F * visible * glare);
        } else {
            // The corona texture is round: a square sun gets a second square glow, breathing, in its place.
            glow(m, size, size * 2.6F, r, g, b * .9F, (.45F + .3F * heat) * pulse * visible * glare, false);
        }
        // The swollen disc, a hot core over vanilla's square sun.
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < ROUND; i++) {
            float a0 = Mth.TWO_PI * i / ROUND, a1 = Mth.TWO_PI * (i + 1) / ROUND;
            float e0 = size * edge(a0, round), e1 = size * edge(a1, round);
            buf.addVertex(m, 0, SKY_DISTANCE, 0).setColor(1, coreG, coreB, .95F * visible);
            // Nearly opaque to its edge, so vanilla's square sun behind it doesn't show through.
            buf.addVertex(m, Mth.cos(a0) * e0, SKY_DISTANCE, Mth.sin(a0) * e0).setColor(r, g, b, .88F * visible);
            buf.addVertex(m, Mth.cos(a1) * e1, SKY_DISTANCE, Mth.sin(a1) * e1).setColor(r, g, b, .88F * visible);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        // Prominences: loops of fire off the edge, rising and falling.
        buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int loops = 5 + Math.round(4 * heat);
        for (int k = 0; k < loops; k++) {
            float at = k * 2.39996F + seconds * .015F * (k % 2 == 0 ? 1 : -1);
            float rise = (.25F + .2F * Mth.sin(seconds * .4F + k * 1.3F)) * size * (1 + heat);
            float span = .22F + .06F * (k % 3);
            int steps = 14;
            for (int s = 0; s < steps; s++) {
                float t0 = s / (float) steps, t1 = (s + 1) / (float) steps;
                float[] p0 = loop(at, span, rise, size, t0, round), p1 = loop(at, span, rise, size, t1, round);
                float w = size * .05F;
                float alpha = .7F * visible * Mth.sin(Mth.PI * (t0 + t1) / 2);
                buf.addVertex(m, p0[0] - p0[2] * w, SKY_DISTANCE, p0[1] - p0[3] * w).setColor(1, .55F + .3F * heat, .2F + .5F * heat, alpha);
                buf.addVertex(m, p1[0] - p1[2] * w, SKY_DISTANCE, p1[1] - p1[3] * w).setColor(1, .55F + .3F * heat, .2F + .5F * heat, alpha);
                buf.addVertex(m, p1[0] + p1[2] * w, SKY_DISTANCE, p1[1] + p1[3] * w).setColor(1, .35F, .1F, 0);
                buf.addVertex(m, p0[0] + p0[2] * w, SKY_DISTANCE, p0[1] + p0[3] * w).setColor(1, .35F, .1F, 0);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        // Its start and its hit: a bloom over the whole sun.
        if (flash > .01F) {
            additive();
            // A bloom round the sun, not over the whole sky: drawn as wide as the old swirl it blew the day out white.
            glow(m, size, size * (3.5F + 6 * flash), 1, .95F, .8F, .8F * flash * flash * visible, round);
        }
    }

    /**
     * The scar's spine across the disc, from one end to the other, in halves of the sun's size: a jagged cut, not a line
     * (x, y, half its width there). The same cut the Bureau painted ({@code tools/generate-outpost-art.py}).
     */
    private static final float[][] SCAR = {{-.74F, .46F, 0}, {-.56F, .30F, .045F}, {-.40F, .33F, .075F}, {-.20F, .10F, .12F}, {-.04F, .13F, .105F}, {.14F, -.10F, .135F}, {.32F, -.08F, .09F},
            {.48F, -.32F, .07F}, {.62F, -.30F, .04F}, {.78F, -.52F, 0}};

    /**
     * Where Sylar's light struck the new world's sun: a dark cut with a hot rim, a little wider each day the flare comes on,
     * white-hot inside once its heat reaches the ground. It is there from the first landfall (the first sign anyone sees),
     * and gone when the flare is turned.
     */
    private static void scar(Matrix4f m, float progress, float seconds, float visible, float flash) {
        float heat = FlareGeometry.heat(progress), size = SUN_HALF * Mth.lerp(FlareClient.swell(progress, flash), FlareGeometry.sunScale(Math.min(progress, .999F)), FlareGeometry.sunScale(progress));
        float wide = 1 + .9F * Math.max(0, progress), breathe = 1 + .08F * Mth.sin(seconds * 1.1F);
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // From the outside in: a glow, a burning rim, and the cut.
        cut(buf, m, size, wide * 2.6F * breathe, 1, .42F, .08F, .5F * visible, 0);
        cut(buf, m, size, wide * 1.45F, 1, Mth.lerp(heat, .5F, .85F), Mth.lerp(heat, .12F, .5F), .95F * visible, .95F * visible);
        cut(buf, m, size, wide, Mth.lerp(heat, .13F, 1), Mth.lerp(heat, .04F, .96F), Mth.lerp(heat, .03F, .86F), .97F * visible, .97F * visible);
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    /** One layer of the scar, {@code wide} times as wide as its spine says; its edges {@code edge} strong. */
    private static void cut(BufferBuilder buf, Matrix4f m, float size, float wide, float r, float g, float b, float middle, float edge) {
        for (int i = 0; i + 1 < SCAR.length; i++) {
            float[] p = SCAR[i], q = SCAR[i + 1];
            float w0 = (p[2] + (wide > 1.2F ? .02F : 0)) * wide * size, w1 = (q[2] + (wide > 1.2F ? .02F : 0)) * wide * size;
            for (int side = -1; side <= 1; side += 2) {
                buf.addVertex(m, p[0] * size, SKY_DISTANCE, p[1] * size).setColor(r, g, b, middle);
                buf.addVertex(m, q[0] * size, SKY_DISTANCE, q[1] * size).setColor(r, g, b, middle);
                buf.addVertex(m, q[0] * size + side * w1 * .55F, SKY_DISTANCE, q[1] * size + side * w1).setColor(r, g, b, edge);
                buf.addVertex(m, p[0] * size + side * w0 * .55F, SKY_DISTANCE, p[1] * size + side * w0).setColor(r, g, b, edge);
            }
        }
    }

    /**
     * How far the sun's outline reaches at {@code angle}, as a multiple of its half-size: 1 all round for a round sun,
     * out to the corners for a square one. The fans sample every 7.5 degrees, so a square's corners (every 45) are
     * points of them and its edges come out straight.
     */
    private static float edge(float angle, boolean round) {
        return round ? 1 : 1 / Math.max(Math.abs(Mth.cos(angle)), Math.abs(Mth.sin(angle)));
    }

    /** A soft glow on the sun, round or square: {@code alpha} out to {@code inner}, falling off to nothing at {@code outer}. */
    private static void glow(Matrix4f m, float inner, float outer, float r, float g, float b, float alpha, boolean round) {
        if (alpha <= .002F) return;
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        // Enough rings, falling away to nothing gently, that no edge of it shows.
        int rings = 14;
        for (int i = 0; i < ROUND; i++) {
            float a0 = Mth.TWO_PI * i / ROUND, a1 = Mth.TWO_PI * (i + 1) / ROUND;
            float e0 = edge(a0, round), e1 = edge(a1, round);
            float c0 = Mth.cos(a0) * e0, s0 = Mth.sin(a0) * e0, c1 = Mth.cos(a1) * e1, s1 = Mth.sin(a1) * e1;
            buf.addVertex(m, 0, SKY_DISTANCE, 0).setColor(r, g, b, alpha);
            buf.addVertex(m, c0 * inner, SKY_DISTANCE, s0 * inner).setColor(r, g, b, alpha);
            buf.addVertex(m, c1 * inner, SKY_DISTANCE, s1 * inner).setColor(r, g, b, alpha);
            for (int k = 0; k < rings; k++) {
                float t0 = k / (float) rings, t1 = (k + 1) / (float) rings;
                float q0 = Mth.lerp(t0, inner, outer), q1 = Mth.lerp(t1, inner, outer);
                float f0 = alpha * (float) Math.pow(1 - t0, 2.5), f1 = alpha * (float) Math.pow(1 - t1, 2.5);
                buf.addVertex(m, c0 * q0, SKY_DISTANCE, s0 * q0).setColor(r, g, b, f0);
                buf.addVertex(m, c0 * q1, SKY_DISTANCE, s0 * q1).setColor(r, g, b, f1);
                buf.addVertex(m, c1 * q1, SKY_DISTANCE, s1 * q1).setColor(r, g, b, f1);
                buf.addVertex(m, c0 * q0, SKY_DISTANCE, s0 * q0).setColor(r, g, b, f0);
                buf.addVertex(m, c1 * q1, SKY_DISTANCE, s1 * q1).setColor(r, g, b, f1);
                buf.addVertex(m, c1 * q0, SKY_DISTANCE, s1 * q0).setColor(r, g, b, f0);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    /** Twelve tapered rays off the sun's edge, slowly turning, each breathing in length on its own. */
    private static void rays(Matrix4f m, float size, float seconds, float r, float g, float b, float alpha, boolean round) {
        if (alpha <= .002F) return;
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        int count = 12;
        for (int k = 0; k < count; k++) {
            float at = Mth.TWO_PI * k / count + seconds * .01F + (k % 2) * .13F;
            float reach = size * (2.1F + .8F * (k % 3) / 2F + .35F * Mth.sin(seconds * .6F + k * 1.9F));
            float half = .07F + .03F * (k % 2);
            float base = size * .92F, b0 = base * edge(at - half, round), b1 = base * edge(at + half, round);
            reach *= edge(at, round);
            buf.addVertex(m, Mth.cos(at - half) * b0, SKY_DISTANCE, Mth.sin(at - half) * b0).setColor(r, g, b, alpha);
            buf.addVertex(m, Mth.cos(at + half) * b1, SKY_DISTANCE, Mth.sin(at + half) * b1).setColor(r, g, b, alpha);
            buf.addVertex(m, Mth.cos(at) * reach, SKY_DISTANCE, Mth.sin(at) * reach).setColor(r, g * .9F, b * .7F, 0);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    /** A point on one prominence's arch, and the side it is thickened toward: {x, z, sideX, sideZ}. */
    private static float[] loop(float at, float span, float rise, float size, float t, boolean round) {
        float a = at + (t - .5F) * span;
        float out = size * .97F * edge(a, round) + rise * Mth.sin(Mth.PI * t);
        float x = Mth.cos(a) * out, z = Mth.sin(a) * out;
        return new float[] {x, z, Mth.cos(a), Mth.sin(a)};
    }

    // ------------------------------------------------------------------
    // The wave: the flare itself, coming
    // ------------------------------------------------------------------

    /** How many times brighter than its plain colours the flare is drawn under a shader pack: red most, or its gold goes lemon. */
    private static final float[] PACK_LIGHT = {2.4F, 1.65F, 1.4F};
    /** Columns across the wave, and the sheets of light it is made of, the farthest back first and its front last. */
    private static final int WAVE_COLUMNS = 128, SHEETS = 10;
    /** How many times farther either end reaches than the wave is big, and the farthest, in degrees: far wider than it is high, or it stands over the sun like a hat. */
    private static final float WAVE_WIDE = 2.7F, WAVE_REACH = 80;
    private static final float[] WAVE_LIGHT = {1, .97F, .82F}, WAVE_GOLD = {1, .8F, .34F}, WAVE_DEEP = {1, .53F, .13F};

    /**
     * The flare coming at us, as a tidal wave of energy (the user, December 19 and 21, 2026): sheets of light, one behind
     * another, sweeping out of the sun both ways along the horizon, each with a smooth bright crest that swells and flows
     * outward, all drawing together and fading to nothing at either end. Never flames, and never a curl or a pale lip at its
     * ends: the user turned both down (they read as spikes, circles and cloud). Its size is {@link FlareGeometry#front}, which
     * grows as one over the distance left: a ripple by the sun at the storm's start, towering over the sky in its last hours,
     * gone as it hits (it has reached us). The same with a round or a square sun. {@code up} says which way the top of the sky
     * lies ({@link #level}); round the zenith the two ways are crossfaded, so the crest always stands toward it.
     */
    private static void wave(Matrix4f m, float progress, float seconds, float visible, float up) {
        if (progress < 0 || progress >= 1) return;
        float strength = (.55F + .45F * progress) * visible * Mth.clamp((1 - progress) / .012F, 0, 1);
        if (strength <= .01F) return;
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        Ink ink = (x, y, z, r, g, b, a) -> buf.addVertex(m, x, y, z).setColor(r, g, b, a);
        float plus = (1 + up) / 2;
        if (plus > .01F) wave(ink, FlareGeometry.front(progress), seconds, strength * plus, 1);
        if (plus < .99F) wave(ink, FlareGeometry.front(progress), seconds, strength * (1 - plus), -1);
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    /**
     * How to lay the wave level: {@code [turn, up]}, the turn (radians) about the sun that brings its length along the
     * horizon, and which way the top of the sky then lies from the sun (+1 along the wave's local z, -1 against;
     * between, round the zenith, the two are crossfaded). With no tilt the turn is nought and {@code up} is
     * {@code -sin(timeOfDay * 2 pi)}, as vanilla's sun path runs over the zenith; with one, {@code up} stays +1 unless
     * the tilt is a few degrees.
     */
    static float[] level(float tilt, float timeOfDay) {
        Quaternionf q = Axis.YP.rotationDegrees(-90.0F).mul(Axis.ZP.rotationDegrees(tilt)).mul(Axis.XP.rotationDegrees(timeOfDay * 360.0F));
        Vector3f d = q.transform(new Vector3f(0, 1, 0)), x = q.transform(new Vector3f(1, 0, 0)), z = q.transform(new Vector3f(0, 0, 1));
        Vector3f across = new Vector3f(d).cross(0, 1, 0);
        float turn = 0;
        // A tilted path never passes overhead, so the turn is always defined; it is taken with the crest up, so it
        // swings smoothly through noon rather than flipping the wave over. An untilted path keeps its own way across
        // (level already) and crossfades at the zenith.
        if (tilt != 0 && across.length() > 1.0E-4F) {
            across.normalize();
            turn = (float) Math.atan2(across.dot(z), across.dot(x));
            if (-Mth.sin(turn) * x.y + Mth.cos(turn) * z.y < 0) turn += Mth.PI;
        }
        float top = -Mth.sin(turn) * x.y + Mth.cos(turn) * z.y;
        return new float[] {turn, Mth.clamp(top * 6, -1, 1)};
    }

    /** One wave, {@code size} degrees ({@link FlareGeometry#front}), its top toward {@code side}; also what tears out of the sun as it is struck (DriftSunArt). */
    public static void wave(Ink ink, float size, float seconds, float strength, float side) {
        float reach = Math.min(WAVE_REACH, WAVE_WIDE * size);
        // Never so thin that a crest breaks up into pixels.
        float line = Math.max(.1F, .011F * size);
        // The body of it behind them all, or it is only a few lines on an empty sky.
        for (int i = 0; i < WAVE_COLUMNS; i++) {
            float x0 = Mth.lerp(i / (float) WAVE_COLUMNS, -reach, reach), x1 = Mth.lerp((i + 1) / (float) WAVE_COLUMNS, -reach, reach);
            float t0 = thin(x0, reach), t1 = thin(x1, reach), a0 = strength * flow(x0, size, reach, seconds, 3), a1 = strength * flow(x1, size, reach, seconds, 3);
            float y0 = sheet(x0, 1, size, seconds, SHEETS - 1), y1 = sheet(x1, 1, size, seconds, SHEETS - 1), m0 = .4F * y0, m1 = .4F * y1, f = -.16F * size;
            strip(ink, x0, f * t0, m0, x1, f * t1, m1, WAVE_DEEP, WAVE_DEEP, 0, .5F, a0, a1, side);
            strip(ink, x0, m0, y0, x1, m1, y1, WAVE_DEEP, WAVE_GOLD, .5F, .62F, a0, a1, side);
        }
        for (int j = 0; j < SHEETS; j++) {
            float up = j / (SHEETS - 1F), front = j == SHEETS - 1 ? 1 : 0, deep = size * (.2F + .2F * up);
            float[] crest = {Mth.lerp(up, WAVE_DEEP[0], WAVE_GOLD[0]), Mth.lerp(up, WAVE_DEEP[1], WAVE_GOLD[1]), Mth.lerp(up, WAVE_DEEP[2], WAVE_GOLD[2])};
            float wide = line * (.75F + .4F * up + 1.1F * front);
            float x0 = -reach, y0 = 0, a0 = 0;
            for (int i = 0; i <= WAVE_COLUMNS; i++) {
                // Closer together by the sun, where it bends most.
                float k = 2F * i / WAVE_COLUMNS - 1, x1 = reach * k * (.55F + .45F * Math.abs(k));
                float y1 = sheet(x1, up, size, seconds, j), a1 = strength * flow(x1, size, reach, seconds, j);
                if (i > 0) {
                    float t0 = thin(x0, reach), t1 = thin(x1, reach);
                    // The sheet hanging from its crest, brightest at it.
                    strip(ink, x0, y0 - deep * t0, y0, x1, y1 - deep * t1, y1, WAVE_DEEP, crest, 0, .5F, a0, a1, side);
                    // Light ahead of the front.
                    if (front > 0) strip(ink, x0, y0 + .16F * size * t0, y0, x1, y1 + .16F * size * t1, y1, WAVE_DEEP, WAVE_GOLD, 0, .5F, a0, a1, side);
                    // The crest: a glow each side of a clean bright line.
                    float g = 3.4F * wide;
                    strip(ink, x0, y0 - g * t0, y0, x1, y1 - g * t1, y1, crest, WAVE_GOLD, 0, .75F, a0, a1, side);
                    strip(ink, x0, y0 + g * t0, y0, x1, y1 + g * t1, y1, crest, WAVE_GOLD, 0, .75F, a0, a1, side);
                    strip(ink, x0, y0 - wide * t0, y0, x1, y1 - wide * t1, y1, WAVE_GOLD, WAVE_LIGHT, 0, 1, a0, a1, side);
                    strip(ink, x0, y0 + wide * t0, y0, x1, y1 + wide * t1, y1, WAVE_GOLD, WAVE_LIGHT, 0, 1, a0, a1, side);
                }
                x0 = x1; y0 = y1; a0 = a1;
            }
        }
    }

    /**
     * How high sheet {@code j}'s crest stands {@code along} degrees from the sun, {@code up} of the way to the front: a long
     * swell running outward over it, every sheet's its own, so they cross and part; drawn down to the horizon at each end.
     */
    private static float sheet(float along, float up, float size, float seconds, int j) {
        // Rounded over the sun: measured straight from it, the two sides met there in a notch.
        float reach = Math.min(WAVE_REACH, WAVE_WIDE * size), t = Mth.clamp(Math.abs(along) / reach, 0, 1);
        float x = Mth.sqrt(along * along + .06F * reach * reach);
        // Nearly level most of the way, then sweeping down: rounded from the sun out, it stood up like a tent.
        float stands = (.68F - .16F * size / 84) * (.14F + .86F * up), keeps = (float) Math.pow(1 - t * t * t, 1.5);
        // The two sides never mirror each other.
        float own = 1.2F * (float) Math.tanh(along / (.35F * reach));
        float swell = .085F * Mth.sin(x / size * (2.7F + .25F * j) - seconds * (.8F + .07F * j) + j * 1.7F + own) + .03F * Mth.sin(x / size * (6.3F - .3F * j) - seconds * 1.5F + j * 2.9F - 1.6F * own);
        return size * keeps * (stands + swell * (.7F + .5F * t));
    }

    /** How thick what is drawn at {@code along} is: thinning to a point at each end. */
    private static float thin(float along, float reach) { return .12F + .88F * Mth.clamp((1 - Math.abs(along) / reach) / .55F, 0, 1); }

    /** How bright sheet {@code j} is at {@code along}: light running outward along it, a surge now and then, gone before its ends. */
    private static float flow(float along, float size, float reach, float seconds, int j) {
        float x = Math.abs(along), t = x / reach, end = Mth.clamp((1 - t) / .45F, 0, 1), surge = t - 1.25F * frac(seconds * .16F + j * .035F);
        return end * end * (3 - 2 * end) * Math.min(1, .62F + .2F * Mth.sin(x / size * 4.5F - seconds * 1.7F + j * 1.1F) + .55F * (float) Math.exp(-surge * surge / .012F));
    }

    /** One column of a band between two heights at each side of it. */
    private static void strip(Ink ink, float x0, float lo0, float hi0, float x1, float lo1, float hi1, float[] low, float[] high, float lowAlpha, float highAlpha, float a0, float a1, float side) {
        if (a0 <= .002F && a1 <= .002F) return;
        float[] p00 = point(x0, lo0, side), p01 = point(x0, hi0, side), p10 = point(x1, lo1, side), p11 = point(x1, hi1, side);
        vertex(ink, p00, low, a0 * lowAlpha); vertex(ink, p01, high, a0 * highAlpha); vertex(ink, p11, high, a1 * highAlpha);
        vertex(ink, p00, low, a0 * lowAlpha); vertex(ink, p11, high, a1 * highAlpha); vertex(ink, p10, low, a1 * lowAlpha);
    }

    /**
     * A point on the sky {@code along} degrees round from the sun parallel to the horizon, and {@code high} degrees up
     * toward {@code side} as a wall facing us would stand there: on the great circle through the point straight up from
     * the sun, so a level crest is a straight line on screen. Measured as plain angles round the sun, a level crest bowed
     * up at the ends and read as wings (the flare preview, December 19, 2026).
     */
    private static float[] point(float along, float high, float side) {
        float a = Mth.clamp(along, -88, 88) * Mth.DEG_TO_RAD, h = Mth.clamp(high, -85, 85) * Mth.DEG_TO_RAD;
        float x = Mth.sin(a), y = Mth.cos(a), z = (float) Math.tan(h) * y * side;
        float scale = SKY_DISTANCE / Mth.sqrt(x * x + y * y + z * z);
        return new float[] {x * scale, y * scale, z * scale};
    }

    private static float frac(float x) { return x - Mth.floor(x); }

    private static void vertex(Ink ink, float[] p, float[] c, float a) { ink.at(p[0], p[1], p[2], c[0], c[1], c[2], Math.clamp(a, 0, 1)); }

    /** Where the wave is drawn: a corner of it, on a sky {@link #SKY_DISTANCE} off along y, the sun in its middle. */
    public interface Ink { void at(float x, float y, float z, float r, float g, float b, float a); }

    // ------------------------------------------------------------------
    // The auroras
    // ------------------------------------------------------------------

    private static void auroras(Matrix4f m, float seconds, float strength) {
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int steps = 56;
        for (float[] curtain : CURTAINS) {
            float middle = curtain[0] * Mth.DEG_TO_RAD, width = curtain[1] * Mth.DEG_TO_RAD, lean = curtain[2];
            for (int s = 0; s < steps; s++) {
                float t0 = s / (float) steps, t1 = (s + 1) / (float) steps;
                for (int band = 0; band < 2; band++) {
                    // Two bands: green below, violet and gold above.
                    float lo = band == 0 ? 12 : 26, hi = band == 0 ? 26 : 52;
                    float[] a = curtainPoint(middle, width, t0, lo, seconds, curtain), b = curtainPoint(middle, width, t1, lo, seconds, curtain);
                    float[] c = curtainPoint(middle, width, t1, hi, seconds, curtain), d = curtainPoint(middle, width, t0, hi, seconds, curtain);
                    float edge = Mth.sin(Mth.PI * t0) * Mth.sin(Mth.PI * t1);
                    float shimmer = .65F + .35F * Mth.sin(seconds * 1.3F + t0 * 40 + curtain[0]);
                    float alpha = strength * edge * shimmer;
                    if (band == 0) {
                        colour(buf, m, a, .25F, 1, .55F, alpha * .15F);
                        colour(buf, m, b, .25F, 1, .55F, alpha * .15F);
                        colour(buf, m, c, .35F + .3F * lean, 1 - .3F * lean, .6F + .3F * lean, alpha * .55F);
                        colour(buf, m, d, .35F + .3F * lean, 1 - .3F * lean, .6F + .3F * lean, alpha * .55F);
                    } else {
                        colour(buf, m, a, .35F + .3F * lean, 1 - .3F * lean, .6F + .3F * lean, alpha * .55F);
                        colour(buf, m, b, .35F + .3F * lean, 1 - .3F * lean, .6F + .3F * lean, alpha * .55F);
                        float gold = lean > .5F ? 1 : 0;
                        colour(buf, m, c, .7F + .3F * gold, .35F + .45F * gold, 1 - .7F * gold, 0);
                        colour(buf, m, d, .7F + .3F * gold, .35F + .45F * gold, 1 - .7F * gold, 0);
                    }
                }
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    /** A point on a curtain: {@code t} along it, at {@code elevation} degrees, waving with time. */
    private static float[] curtainPoint(float middle, float width, float t, float elevation, float seconds, float[] curtain) {
        float bearing = middle + (t - .5F) * width + .05F * Mth.sin(seconds * .21F + t * 9 + curtain[0]);
        float wave = 3 * Mth.sin(t * 13 + seconds * .5F + curtain[1]) + 1.5F * Mth.sin(t * 31 - seconds * .8F);
        float e = (elevation + wave * (elevation / 40)) * Mth.DEG_TO_RAD;
        float flat = Mth.cos(e) * SKY_DISTANCE;
        return new float[] {Mth.sin(bearing) * flat, Mth.sin(e) * SKY_DISTANCE, -Mth.cos(bearing) * flat};
    }

    private static void colour(BufferBuilder buf, Matrix4f m, float[] p, float r, float g, float b, float a) {
        buf.addVertex(m, p[0], p[1], p[2]).setColor(r, g, b, Math.clamp(a, 0, 1));
    }

    // ------------------------------------------------------------------

    private static void additive() {
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }

    /** A light texture laid on the sun, turned by {@code angle}, as the Eclipse lays its own. */
    private static void sprite(Matrix4f m, ResourceLocation texture, float half, float angle, float r, float g, float b, float alpha) {
        if (alpha <= .002F) return;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        float[] was = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderColor(r * was[0], g * was[1], b * was[2], Math.min(1, alpha));
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] c : corners) {
            float dx = c[0] * half, dz = c[1] * half;
            buf.addVertex(m, dx * cos - dz * sin, SKY_DISTANCE, dx * sin + dz * cos).setUv((c[0] + 1) / 2, (1 - c[1]) / 2);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.setShaderColor(was[0], was[1], was[2], was[3]);
    }
}
