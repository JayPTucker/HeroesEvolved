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
 *   <li><b>The wave</b>: the flare itself coming at Earth as a tidal wave of fire, spreading sideways out of the sun
 *   along the horizon, its crest rolling over and its ends curling like breakers. It grows as one over the distance left
 *   ({@link FlareGeometry#front}): a ripple by the sun at the start, towering over the sky in its last hours, gone as it
 *   hits (it has reached us).</li>
 *   <li><b>Auroras</b> at night: curtains of green, violet and gold hung round the whole sky, waving slowly, far from the
 *   poles as a great storm's are.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlareSkyRenderer {
    private static final float SKY_DISTANCE = 100.0F, SUN_HALF = 7.5F;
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
        if (event.getStage() != stage || mc.level == null || !FlareClient.overhead()
                || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float progress = FlareClient.progress(partial);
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
        float aurora = night * FlareClient.auroras(partial) * (1 - rain * .6F);
        if (aurora > .01F) {
            PoseStack sky = new PoseStack();
            if (!pack) sky.mulPose(event.getModelViewMatrix());
            if (pack) sky.scale(scale, scale, scale);
            auroras(sky.last().pose(), seconds, aurora);
        }

        // The sun, in its own frame (the rotation vanilla uses).
        float visible = 1 - rain;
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
            // Before anyone knows (the new world's signs), no flare is seen coming: only a sun that looks wrong.
            // Thrown back from Noonday (client/TurningClient), both go out of the sky as they are hit.
            float thrown = com.jayptucker.heroesevolved.client.TurningClient.thrown(partial);
            if (!FlareClient.signs()) {
            float[] level = level(pack ? com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation() : 0, mc.level.getTimeOfDay(partial));
            sun.pushPose();
            sun.mulPose(Axis.YP.rotation(-level[0]));
            wave(sun.last().pose(), progress, seconds, visible * (1 - thrown), level[1]);
            sun.popPose();
            }
            sun(sun.last().pose(), progress, seconds, visible, FlareClient.flash(partial), round, pack);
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

    private static void sun(Matrix4f m, float progress, float seconds, float visible, float flash, boolean round, boolean pack) {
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
        glow(m, size * .9F, size * 4.4F, r, g * .92F, b * .75F, (.5F + .3F * heat) * visible, round);
        rays(m, size, seconds, r, g, b, (.35F + .3F * heat) * pulse * visible, round);
        if (round) {
            sprite(m, CORONA, size * 3.1F, seconds * -.03F, r, g, b, (.55F + .3F * heat) * pulse * visible);
            sprite(m, CORONA, size * 2.2F, Mth.PI + seconds * .05F, r, g, b, .6F * visible);
        } else {
            // The corona texture is round: a square sun gets a second square glow, breathing, in its place.
            glow(m, size, size * 2.6F, r, g, b * .9F, (.45F + .3F * heat) * pulse * visible, false);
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
        int rings = 6;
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
                float f0 = alpha * (1 - t0) * (1 - t0), f1 = alpha * (1 - t1) * (1 - t1);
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

    /** Columns across the wave, streaks rushing along it, flecks of spray off its crest, and steps round each end's curl. */
    private static final int WAVE_COLUMNS = 120, STREAKS = 56, SPRAY = 60, CURL_STEPS = 56;
    /**
     * The farthest either end reaches round the sky from the sun, in degrees. A wall in front of us can't reach 90, and
     * past about 60 it is so foreshortened that its curls flattened into thin ellipses.
     */
    private static final float WAVE_REACH = 58;
    /** Bands up the wave's face, from its foot (below the sun) to its crest, as a share of the way. */
    private static final float[] FACE = {0, .3F, .62F, .8F, .88F, 1};
    /**
     * Their colours and how solid each is: a solid face of fire brightening up its height, a dark hollow under the lip,
     * and the lip a thick hot cream band over it, which is what makes a crest read as curling over. Solid, because thin
     * orange over a blue sky came out mauve and a thin wall read as a line (the flare preview, December 19, 2026).
     */
    private static final float[][] FACE_COLOUR = {{1, .78F, .42F}, {1, .7F, .3F}, {1, .58F, .18F}, {.9F, .33F, .08F}, {1, .9F, .6F}, {1, .97F, .78F}};
    private static final float[] FACE_ALPHA = {0, .45F, .7F, .85F, .92F, .97F};

    /**
     * The flare coming at us, as a tidal wave (the user, December 19, 2026): a wall of fire spreading sideways out of the sun
     * along the horizon, its crest rolling over at the top and each end curling like a breaker, streaks rushing outward
     * through it and spray thrown off its lip. Its size is {@link FlareGeometry#front}, which grows as one over the
     * distance left: a ripple by the sun at the storm's start, towering over the sky in its last hours, gone as it hits
     * (it has reached us). The same with a round or a square sun. {@code up} says which way the top of the sky lies
     * ({@link #level}); round the zenith the two ways are crossfaded, so the crest always stands toward it.
     */
    private static void wave(Matrix4f m, float progress, float seconds, float visible, float up) {
        if (progress < 0 || progress >= 1) return;
        float strength = (.55F + .45F * progress) * visible * Mth.clamp((1 - progress) / .012F, 0, 1);
        if (strength <= .01F) return;
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float plus = (1 + up) / 2;
        if (plus > .01F) wave(buf, m, FlareGeometry.front(progress), seconds, strength * plus, 1);
        if (plus < .99F) wave(buf, m, FlareGeometry.front(progress), seconds, strength * (1 - plus), -1);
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

    /** One wave, {@code size} degrees ({@link FlareGeometry#front}), its top toward {@code side}. */
    private static void wave(BufferBuilder buf, Matrix4f m, float size, float seconds, float strength, float side) {
        float reach = Math.min(WAVE_REACH, 1.9F * size), curl = Math.min(.2F * size, .25F * reach), end = reach - curl;
        // Its face: columns across, bands up, each column's brightness in lumps that run outward from the sun. Under
        // each end's curl the face below the lip fades, while the hollow and the lip run on unbroken into the curl.
        for (int i = 0; i < WAVE_COLUMNS; i++) {
            float a0 = Mth.lerp(i / (float) WAVE_COLUMNS, -end, end), a1 = Mth.lerp((i + 1) / (float) WAVE_COLUMNS, -end, end);
            float f0 = strength * lump(a0, size, seconds), f1 = strength * lump(a1, size, seconds);
            float fade0 = Mth.clamp((end - Math.abs(a0)) / curl, 0, 1), fade1 = Mth.clamp((end - Math.abs(a1)) / curl, 0, 1);
            for (int b = 0; b < FACE.length; b++) {
                float[] p00, p01, p10, p11, c0, c1;
                float q00, q01, q10, q11;
                if (b < FACE.length - 1) {
                    p00 = face(a0, FACE[b], size, seconds, side); p01 = face(a0, FACE[b + 1], size, seconds, side);
                    p10 = face(a1, FACE[b], size, seconds, side); p11 = face(a1, FACE[b + 1], size, seconds, side);
                    c0 = FACE_COLOUR[b]; c1 = FACE_COLOUR[b + 1];
                    q00 = f0 * FACE_ALPHA[b] * below(b, fade0); q01 = f0 * FACE_ALPHA[b + 1] * below(b + 1, fade0);
                    q10 = f1 * FACE_ALPHA[b] * below(b, fade1); q11 = f1 * FACE_ALPHA[b + 1] * below(b + 1, fade1);
                } else {
                    // The glow just over the crest, falling away.
                    float lift = .05F * size;
                    p00 = face(a0, 1, size, seconds, side); p10 = face(a1, 1, size, seconds, side);
                    p01 = point(a0, crest(a0, size, seconds) + lift, side); p11 = point(a1, crest(a1, size, seconds) + lift, side);
                    c0 = FACE_COLOUR[b]; c1 = new float[] {1, .85F, .5F};
                    q00 = f0 * .6F; q10 = f1 * .6F; q01 = 0; q11 = 0;
                }
                vertex(buf, m, p00, c0, q00); vertex(buf, m, p01, c1, q01); vertex(buf, m, p11, c1, q11);
                vertex(buf, m, p00, c0, q00); vertex(buf, m, p11, c1, q11); vertex(buf, m, p10, c0, q10);
            }
        }
        // Streaks of fire drawn up the face toward the crest, leaning outward, the whole set drifting outward.
        float[] gold = {1, .9F, .58F}, ember = {1, .55F, .16F};
        for (int k = 0; k < STREAKS; k++) {
            float out = k % 2 == 0 ? 1 : -1;
            float run = frac(k * .618034F + seconds * .02F * (1 + (k % 5) * .15F));
            float x = out * run * end * .97F, lean = out * size * .07F;
            float low = .12F + .2F * frac(k * .3771F), high = .78F + .08F * frac(k * .7713F);
            float bright = strength * .32F * Mth.sin(Mth.PI * run), half = .3F + size * .006F;
            int steps = 5;
            for (int s = 0; s < steps; s++) {
                float t0 = s / (float) steps, t1 = (s + 1) / (float) steps;
                float x0 = x + lean * t0 * t0, x1 = x + lean * t1 * t1;
                float y0 = height(x0, Mth.lerp(t0, low, high), size, seconds), y1 = height(x1, Mth.lerp(t1, low, high), size, seconds);
                float g0 = bright * t0, g1 = bright * t1;
                float[] l0 = point(x0 - half, y0, side), r0 = point(x0 + half, y0, side), l1 = point(x1 - half, y1, side), r1 = point(x1 + half, y1, side);
                vertex(buf, m, l0, ember, g0 * .6F); vertex(buf, m, r0, gold, g0); vertex(buf, m, r1, gold, g1);
                vertex(buf, m, l0, ember, g0 * .6F); vertex(buf, m, r1, gold, g1); vertex(buf, m, l1, ember, g1 * .6F);
            }
        }
        // Spray blown off the lip, up and back outward in soft plumes, each on its own breath.
        float[] foam = {1, .96F, .8F}, mist = {1, .82F, .5F};
        for (int j = 0; j < SPRAY; j++) {
            float out = j % 2 == 0 ? 1 : -1;
            float x = out * end * (frac(j * .4142F) * .94F + .03F);
            float breath = .5F + .5F * Mth.sin(seconds * 1.3F + j * 2.17F);
            if (breath < .2F) continue;
            float y = crest(x, size, seconds), half = .5F + size * .018F;
            float[] l = point(x - half, y - half * .3F, side), r = point(x + half, y - half * .3F, side);
            float[] tl = point(x + out * size * .12F * breath - half * .3F, y + size * .09F * breath, side);
            float[] tr = point(x + out * size * .12F * breath + half * .3F, y + size * .09F * breath, side);
            float bright = strength * .4F * breath;
            vertex(buf, m, l, foam, bright); vertex(buf, m, r, foam, bright); vertex(buf, m, tr, mist, 0);
            vertex(buf, m, l, foam, bright); vertex(buf, m, tr, mist, 0); vertex(buf, m, tl, mist, 0);
        }
        // Each end rolls over like a breaker: the top of the wave, from partway up its face to the lip, carries on past
        // the end and rolls out, down and back under itself, lip outermost and the hollow inside. A separate curl drawn
        // on top read as a pair of ram's horns (the flare preview, December 19, 2026).
        for (float out : new float[] {-1, 1}) {
            float cx = out * end, base = height(cx, FACE[2], size, seconds), f = strength * lump(cx, size, seconds);
            // Heights there are foreshortened by the cosine of how far round it is: the roll's sideways reach is shrunk
            // by the same, so it is round as you look at it.
            float tall = 1 / Mth.cos(end * Mth.DEG_TO_RAD);
            // The hollow: a glow inside the roll with no edge of its own, so the roll's axis, where the face fades away
            // beneath it, never shows a seam.
            float hollow = (crest(cx, size, seconds) - base) * .62F;
            float[] core = {1, .66F, .25F}, mid = {1, .45F, .12F}, rim = {.9F, .3F, .08F};
            for (int i = 0; i < 32; i++) {
                float t0 = Mth.TWO_PI * i / 32, t1 = Mth.TWO_PI * (i + 1) / 32;
                float[] o = point(cx, base, side);
                float[] m0 = ring(cx, base, hollow * .55F, t0, tall, side), m1 = ring(cx, base, hollow * .55F, t1, tall, side);
                float[] e0 = ring(cx, base, hollow, t0, tall, side), e1 = ring(cx, base, hollow, t1, tall, side);
                vertex(buf, m, o, core, f * .9F); vertex(buf, m, m0, mid, f * .8F); vertex(buf, m, m1, mid, f * .8F);
                vertex(buf, m, m0, mid, f * .8F); vertex(buf, m, e0, rim, 0); vertex(buf, m, e1, rim, 0);
                vertex(buf, m, m0, mid, f * .8F); vertex(buf, m, e1, rim, 0); vertex(buf, m, m1, mid, f * .8F);
            }
            for (int k = 0; k < CURL_STEPS; k++) {
                float u0 = k / (float) CURL_STEPS, u1 = (k + 1) / (float) CURL_STEPS;
                // Dimming as it rolls under, and the very end of the lip melting away instead of stopping in a cut.
                float g0 = f * (1 - .45F * u0) * Mth.clamp((1 - u0) / .25F, 0, 1), g1 = f * (1 - .45F * u1) * Mth.clamp((1 - u1) / .25F, 0, 1);
                for (int b = 2; b < FACE.length; b++) {
                    boolean glow = b == FACE.length - 1;
                    float lo = height(cx, FACE[b], size, seconds) - base;
                    float hi = glow ? crest(cx, size, seconds) + .05F * size - base : height(cx, FACE[b + 1], size, seconds) - base;
                    float[] p00 = roll(cx, base, lo, u0, out, tall, side), p01 = roll(cx, base, hi, u0, out, tall, side);
                    float[] p10 = roll(cx, base, lo, u1, out, tall, side), p11 = roll(cx, base, hi, u1, out, tall, side);
                    float[] c0 = FACE_COLOUR[b], c1 = glow ? new float[] {1, .85F, .5F} : FACE_COLOUR[b + 1];
                    // The innermost band starts clear at the axis, as the face below it fades there.
                    float a0 = glow ? .6F : b == 2 ? 0 : FACE_ALPHA[b], a1 = glow ? 0 : FACE_ALPHA[b + 1];
                    vertex(buf, m, p00, c0, g0 * a0); vertex(buf, m, p01, c1, g0 * a1); vertex(buf, m, p11, c1, g1 * a1);
                    vertex(buf, m, p00, c0, g0 * a0); vertex(buf, m, p11, c1, g1 * a1); vertex(buf, m, p10, c0, g1 * a0);
                }
            }
        }
    }

    /**
     * A point of an end's roll: {@code radius} (in heights) up from its axis at the start, carried {@code u} of the way
     * round, out over the top, down and back under, tightening as it goes.
     */
    private static float[] roll(float cx, float base, float radius, float u, float out, float tall, float side) {
        float phi = Mth.HALF_PI - u * 1.7F * Mth.PI, r = radius * (1 - .5F * u);
        return point(cx + out * r / tall * Mth.cos(phi), base + r * Mth.sin(phi), side);
    }

    /**
     * How much of the face's row {@code row} shows where the face fades by {@code fade}: the rows that roll over show
     * whole; the roll's axis row and everything below it fade, as the roll starts clear there too.
     */
    private static float below(int row, float fade) { return row >= 3 ? 1 : fade; }

    /** A point {@code radius} (in heights) from an end's roll axis at angle {@code t}, as round as the roll. */
    private static float[] ring(float cx, float base, float radius, float t, float tall, float side) {
        return point(cx + radius / tall * Mth.cos(t), base + radius * Mth.sin(t), side);
    }

    /** How high the wave's crest stands at {@code along} degrees from the sun: a level wall, with swells running
     *  outward along it, rising faster than it widens as it nears until it towers toward the top of the sky. */
    private static float crest(float along, float size, float seconds) {
        float x = Math.abs(along), towers = .35F + .35F * size / 84;
        return size * (towers + .04F * rise(x, size) + .05F * Mth.sin(x / size * 7 - seconds * .6F) + .025F * Mth.sin(x / size * 17 - seconds * 1.1F));
    }

    /** How far below the sun its foot reaches. */
    private static float foot(float along, float size) { return size * (.3F + .03F * rise(Math.abs(along), size)); }

    private static float rise(float x, float size) {
        float t = Mth.clamp(x / Math.min(WAVE_REACH, 1.9F * size), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The height {@code share} of the way up the face, from its foot to its crest. */
    private static float height(float along, float share, float size, float seconds) {
        return Mth.lerp(share, -foot(along, size), crest(along, size, seconds));
    }

    private static float[] face(float along, float share, float size, float seconds, float side) {
        return point(along, height(along, share, size, seconds), side);
    }

    /** How bright the wave is at {@code along}: lumps running outward from the sun. */
    private static float lump(float along, float size, float seconds) {
        return .75F + .25F * Mth.sin(Math.abs(along) / size * 6 - seconds * .8F);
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

    private static void vertex(BufferBuilder buf, Matrix4f m, float[] p, float[] c, float a) {
        buf.addVertex(m, p[0], p[1], p[2]).setColor(c[0], c[1], c[2], Math.clamp(a, 0, 1));
    }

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
        RenderSystem.setShaderColor(r, g, b, Math.min(1, alpha));
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] c : corners) {
            float dx = c[0] * half, dz = c[1] * half;
            buf.addVertex(m, dx * cos - dz * sin, SKY_DISTANCE, dx * sin + dz * cos).setUv((c[0] + 1) / 2, (1 - c[1]) / 2);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
