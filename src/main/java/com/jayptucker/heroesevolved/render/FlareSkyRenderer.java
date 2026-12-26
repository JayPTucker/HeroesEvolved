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
 *   <li><b>The sun</b> ({@link StruckSun}) swells, boiling, with rays and loops of fire off its edge, white-hot in the
 *   heat; over the new world a corner of it is blown out and its face is cracking. At the start it flares: a bloom
 *   over everything for a few seconds. It keeps vanilla's square, glow and all, unless a shader pack draws a round sun
 *   ({@code IrisLink.roundSun()}, as the Eclipse asks): then it is round (the user, December 19, 2026).</li>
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
    private static final int ROUND = 48;
    /** The aurora's curtains: their middle bearing (degrees from north), width (degrees), and colour lean. */
    private static final float[][] CURTAINS = {{0, 150, 0}, {70, 110, .4F}, {200, 140, .15F}, {290, 100, .7F}};

    private FlareSkyRenderer() {}

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { FlareClient.clear(); com.jayptucker.heroesevolved.client.FlareWatchClient.clear(); com.jayptucker.heroesevolved.client.TurningClient.clear(); }

    /** The horizon's fog warms with the sky (client/FlareClient.sky). */
    @SubscribeEvent
    public static void fog(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        if (!FlareClient.overhead() && !com.jayptucker.heroesevolved.client.StrikeClient.on() || event.getCamera().getFluidInCamera() != FogType.NONE) return;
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
        // The new world is under the struck sun from the day it is struck, countdown or none; and that day the light that does it is here too.
        float progress = FlareClient.shown(partial), strike = com.jayptucker.heroesevolved.client.StrikeClient.t(partial);
        if (event.getStage() != stage || mc.level == null || progress < 0 && !com.jayptucker.heroesevolved.flare.StrikeGeometry.flies(strike)
                || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        // Round again every hour: past that a float no longer holds a frame's share of a second.
        float seconds = (mc.level.getGameTime() % 72000 + partial) / 20F;
        float rain = mc.level.getRainLevel(partial);
        float scale = pack ? EclipseSkyRenderer.beyondTerrain(mc) / SKY_DISTANCE : 1;

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);
        additive();

        // Auroras, in the sky's own frame (round the viewer), at night.
        // (What its own light takes of the stars, it leaves of them.)
        float lit = FlareClient.night(partial), night = Mth.clamp(mc.level.getStarBrightness(partial) * 2 / (1 - FlareClient.STARS_GONE * lit), 0, 1);
        // The storm's, not the light's.
        float aurora = FlareClient.overhead() ? night * FlareClient.auroras(partial) * (1 - rain * .6F) : 0;
        if (aurora > .01F) {
            PoseStack sky = new PoseStack();
            if (!pack) sky.mulPose(event.getModelViewMatrix());
            if (pack) sky.scale(scale, scale, scale);
            auroras(sky.last().pose(), seconds, aurora);
        }
        // And on its last day, what goes by the edge of the world.
        float past = lit * night * (1 - rain * .7F);
        if (past > .01F) {
            PoseStack sky = new PoseStack();
            if (!pack) sky.mulPose(event.getModelViewMatrix());
            if (pack) sky.scale(scale, scale, scale);
            rim(sky.last().pose(), seconds, past, sunAt(mc.level.getDayTime()));
        }

        // The sun, in its own frame (the rotation vanilla uses).
        float visible = (1 - rain) * Sight.ofTheSky(mc, partial) * com.jayptucker.heroesevolved.client.newworld.VolumeTitle.sun(partial);
        boolean round = pack && com.jayptucker.heroesevolved.compat.iris.IrisLink.roundSun();
        // The Eclipse's moon in front of it: its glare and rays go with its face, the fire looping off its edge stays.
        var moon = EclipseSkyRenderer.pass(partial, round);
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
            wave(sun.last().pose(), progress, com.jayptucker.heroesevolved.client.StrikeClient.wave(partial), seconds, visible * (1 - thrown), level[1]);
            sun.popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            boolean struck = FlareClient.scarred() || com.jayptucker.heroesevolved.client.StrikeClient.on();
            // (Still whole, it is the game's own that is up there.)
            if (progress >= 0) sun(sun.last().pose(), progress, seconds, visible, FlareClient.flash(partial), round, pack, moon, struck ? (1 - thrown) * com.jayptucker.heroesevolved.client.StrikeClient.open(partial) : 0);
            if (com.jayptucker.heroesevolved.flare.StrikeGeometry.flies(strike)) {
                float[] in = StruckSun.wound(round);
                float half = SUN_HALF * FlareGeometry.sunScale(progress);
                sun.pushPose();
                sun.mulPose(Axis.YP.rotation(-level[0]));
                float c = Mth.cos(level[0]), s = Mth.sin(level[0]), x = in[0] * half, z = in[1] * half;
                if (pack) RenderSystem.setShaderColor(PACK_LIGHT[2], PACK_LIGHT[2], PACK_LIGHT[2], 1);
                StrikeSky.draw(sun.last().pose(), strike, x * c + z * s, z * c - x * s, level[1], visible, pack);
                sun.popPose();
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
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

    /** {@code open}: how far the wound Sylar's light left stands open (0: the old world's sun, or it has closed). */
    private static void sun(Matrix4f m, float progress, float seconds, float visible, float flash, boolean round, boolean pack, com.jayptucker.heroesevolved.data.EclipsePass moon, float open) {
        // A deep gold in the storm, whitening as its heat builds on its last day; as it hits it swells over the flash.
        float heat = FlareClient.hit(progress, flash), glare = .16F + .84F * (float) Math.pow(moon.shows(), .8);
        float size = SUN_HALF * Mth.lerp(FlareClient.swell(progress, flash), FlareGeometry.sunScale(Math.min(progress, .999F)), FlareGeometry.sunScale(progress));
        if (!StruckSun.draw(m, size, visible, new StruckSun.Look(heat, Mth.clamp(progress, 0, 1), open, round, glare, seconds, moon), pack, PACK_SUN))
            plain(m, size, heat, visible, round, pack, glare);
        // Its start and its hit: a bloom over the whole sun.
        if (flash > .01F) {
            additive();
            // A bloom round the sun, not over the whole sky: drawn as wide as the old swirl it blew the day out white. Round
            // even for the square sun, as light is: a square one showed its corners' seams as a cross over the sky.
            glow(m, size, size * (3.5F + 6 * flash), 1, .95F, .8F, .8F * flash * flash * visible, true);
        }
    }

    /** The sun with no shader of ours to draw it: a gold disc or square with a glow round it. */
    private static void plain(Matrix4f m, float size, float heat, float visible, boolean round, boolean pack, float glare) {
        // A shader pack lays its own blue haze over what the sky draws: gold survives it, but a white-hot disc came out
        // grey-blue under Complementary (the flare preview, December 19, 2026). Under a pack it whitens only to cream.
        float r = 1, g = Mth.lerp(heat, .66F, pack ? .86F : .95F), b = Mth.lerp(heat, .26F, pack ? .5F : .8F);
        float coreB = Mth.lerp(heat, .85F, pack ? .7F : 1), coreG = pack ? Mth.lerp(heat, 1, .95F) : 1;
        glow(m, size * .9F, size * 4.4F, r, g * .92F, b * .75F, (.5F + .3F * heat) * visible * glare, round);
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

    // ------------------------------------------------------------------
    // The wave: the flare itself, coming
    // ------------------------------------------------------------------

    /** How many times brighter than its plain colours the flare is drawn under a shader pack: red most, or its gold goes lemon. */
    private static final float[] PACK_LIGHT = {2.4F, 1.65F, 1.4F};
    /** The same for the sun ({@link StruckSun}), whose dark crust must stay dark. */
    private static final float[] PACK_SUN = {2.2F, 1.75F, 1.9F};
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
    private static void wave(Matrix4f m, float progress, float grown, float seconds, float visible, float up) {
        if (progress < 0 || progress >= 1 || grown <= .02F) return;
        float strength = (.55F + .45F * progress) * visible * Mth.clamp((1 - progress) / .012F, 0, 1);
        if (strength <= .01F) return;
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        Ink ink = (x, y, z, r, g, b, a) -> buf.addVertex(m, x, y, z).setColor(r, g, b, a);
        float plus = (1 + up) / 2;
        float size = FlareGeometry.front(progress) * grown;
        if (plus > .01F) wave(ink, size, seconds, strength * plus, 1);
        if (plus < .99F) wave(ink, size, seconds, strength * (1 - plus), -1);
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
    // Its nights
    // ------------------------------------------------------------------

    /** Sheets of it one behind another round the horizon, and how many steps round. */
    private static final int RIM = 5, RIM_STEPS = 144;

    /**
     * Its light by night, on its last day: it is wider than the world by then, so what goes past stands round the whole horizon, highest over where
     * the sun is under it, in the same sheets of light as the wave by day ({@link FlareGeometry#night}).
     */
    private static void rim(Matrix4f m, float seconds, float strength, net.minecraft.world.phys.Vec3 sun) {
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // The body of it, brightest at the edge of the world.
        for (int s = 0; s < RIM_STEPS; s++) {
            float a = Mth.TWO_PI * s / RIM_STEPS, b = Mth.TWO_PI * (s + 1) / RIM_STEPS, ha = .8F * rimmed(a, RIM - 1, seconds, strength, sun), hb = .8F * rimmed(b, RIM - 1, seconds, strength, sun);
            band(buf, m, a, b, -6, -6, 0, 0, WAVE_DEEP, WAVE_GOLD, .3F * strength, .3F * strength, .55F * strength, .55F * strength);
            band(buf, m, a, b, 0, 0, ha, hb, WAVE_GOLD, WAVE_DEEP, .55F * strength, .55F * strength, 0, 0);
        }
        for (int j = RIM - 1; j >= 0; j--) {
            float up = j / (RIM - 1F), alpha = strength * Mth.lerp(up, .5F, .2F);
            float[] crest = {Mth.lerp(up, WAVE_GOLD[0], WAVE_DEEP[0]), Mth.lerp(up, WAVE_GOLD[1], WAVE_DEEP[1]), Mth.lerp(up, WAVE_GOLD[2], WAVE_DEEP[2])};
            for (int s = 0; s < RIM_STEPS; s++) {
                float a = Mth.TWO_PI * s / RIM_STEPS, b = Mth.TWO_PI * (s + 1) / RIM_STEPS;
                float ha = rimmed(a, j, seconds, strength, sun), hb = rimmed(b, j, seconds, strength, sun), deep = 5 + 15 * up * strength;
                float la = alpha * (.7F + .3F * Mth.sin(5 * a - seconds * .7F + j * 2)), lb = alpha * (.7F + .3F * Mth.sin(5 * b - seconds * .7F + j * 2));
                // Hanging from its crest, a soft edge over it, and the line of the crest itself.
                band(buf, m, a, b, ha - deep, hb - deep, ha, hb, WAVE_DEEP, crest, 0, 0, la, lb);
                band(buf, m, a, b, ha, hb, ha + 2 + 7 * up, hb + 2 + 7 * up, crest, WAVE_DEEP, la, lb, 0, 0);
                band(buf, m, a, b, ha - .5F, hb - .5F, ha, hb, crest, WAVE_LIGHT, 0, 0, la, lb);
                band(buf, m, a, b, ha, hb, ha + .3F, hb + .3F, WAVE_LIGHT, crest, la, lb, 0, 0);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }
    /** How high sheet {@code j}'s crest stands at {@code bearing}, in degrees. */
    private static float rimmed(float bearing, int j, float seconds, float strength, net.minecraft.world.phys.Vec3 sun) {
        float toward = (float) (Mth.sin(bearing) * sun.x - Mth.cos(bearing) * sun.z);
        float swell = .16F * Mth.sin(3 * bearing + seconds * .16F + j * 1.9F) + .08F * Mth.sin(7 * bearing - seconds * .27F + j * 2.7F);
        return (3 + (3 + 6.5F * j) * strength) * (1 + swell + .45F * toward);
    }
    private static void band(BufferBuilder buf, Matrix4f m, float a, float b, float lowA, float lowB, float highA, float highB, float[] low, float[] high, float la, float lb, float ua, float ub) {
        colour(buf, m, round(a, lowA), low[0], low[1], low[2], la);
        colour(buf, m, round(b, lowB), low[0], low[1], low[2], lb);
        colour(buf, m, round(b, highB), high[0], high[1], high[2], ub);
        colour(buf, m, round(a, highA), high[0], high[1], high[2], ua);
    }
    private static float[] round(float bearing, float elevation) {
        float e = elevation * Mth.DEG_TO_RAD, flat = Mth.cos(e) * SKY_DISTANCE;
        return new float[] {Mth.sin(bearing) * flat, Mth.sin(e) * SKY_DISTANCE, -Mth.cos(bearing) * flat};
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

    static void additive() {
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }
}
