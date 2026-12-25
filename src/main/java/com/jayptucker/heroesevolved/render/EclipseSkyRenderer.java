package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.data.EclipsePass;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.network.ClientEclipseState;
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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.io.IOException;

import static org.lwjgl.opengl.GL11.GL_LEQUAL;

/**
 * The Eclipse in the sky, as a real one looks (the user, December 25, 2026: until then a black square or disc slid up to the
 * sun and over it).
 * <ul>
 *   <li><b>The moon can't be seen until it is in front of the sun.</b> Its dark side faces us and the lit day sky is in
 *   front of it, so nothing slides across the sky: a bite is missing from the sun, and grows. Nothing of the world's clock
 *   or its night moon moves for it. The night before, and the night after, the moon is new (the calendar's month), which
 *   is where it has been.</li>
 *   <li><b>The last light</b> breaks into beads in the valleys along the moon's edge; one blazes, and goes out.</li>
 *   <li><b>Totality</b>: the sun's red skin and the flames on it, the corona, and in the middle the moon's own face, by the
 *   light of the ground. The brightest planets come out with the stars, and there is a sunset all the way round the
 *   horizon, where the shadow ends: darkest to the west as it comes, and lit there first as it goes.</li>
 * </ul>
 * All of it but the horizon and the planets is one shader of ours ({@code shaders/core/heroes_eclipse}), read from one
 * {@link EclipsePass}. Without a shader pack it draws the sun too, from the game's own picture of it, so a bite out of it shows
 * the very sky behind ({@link #drawsSun}: vanilla's is left out by {@code StruckSunMixin}). Under one it goes by way of a
 * picture ({@link SkyPicture}), the moon laid over the pack's sun in the colour of the sky round it ({@link SkyRing}).
 * {@link EclipseDusk} takes the daylight away.
 *
 * <p>Everything is placed in the sun's own frame (the rotation vanilla uses), so it goes with the sun across the sky. In that
 * frame +x is level (north-south) and +z is ahead, along the sun's path. Vanilla's own moon is not drawn meanwhile ({@code
 * EclipseOneMoonMixin}).
 *
 * <p>Over the new world the moon crosses the struck, flaring sun ({@link StruckSun}, drawn first, which leaves out what the
 * moon hides): as much bigger as that sun is, its corona that sun's own ember and gold.
 *
 * <p>In a ring Eclipse the moon is smaller than the sun ({@link EclipsePass#moon}): as its far edge comes inside the sun's, the sun
 * catches all the way round it ({@link EclipsePass#fire}), and it goes out again as that edge leaves.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EclipseSkyRenderer {
    private static final float SKY_DISTANCE = FlareSkyRenderer.SKY_DISTANCE;
    private static final float FOG_AT_TOTALITY = 0.12F, SKY_AT_TOTALITY = .15F;
    /** How far out the drawing goes, in halves of the sun, and how far its middle part does, which gets most of the picture. */
    private static final float REACH = 5F;
    private static final SkyPicture PICTURE = new SkyPicture(1024, REACH, 1.9F, .72F, true);
    /** The colours of the sky round the sun, for the moon to be the colour of: under a pack, and in front of the flare's wave. */
    private static final SkyRing RING = new SkyRing();
    private static final ResourceLocation SUN = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
    private static final ResourceLocation MOONS = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");
    /** The planets that come out beside the sun: how far ahead of it (degrees), how far aside, half their size, and how white (Venus, Jupiter). */
    private static final float[][] PLANETS = {{27, -5, .40F, 1}, {-41, 9, .31F, .84F}};
    /** Round the horizon: how high each band of the sunset stands (degrees), and its colour and strength. */
    private static final float[][] SUNSET = {{-7, 1, .47F, .16F, .30F}, {1.5F, 1, .52F, .20F, .62F}, {6, .95F, .40F, .27F, .34F}, {12, .62F, .31F, .42F, .13F}, {21, .30F, .26F, .48F, 0}};

    /** What is drawn of one frame. {@code own}: the sun's face is ours to draw. {@code ember}: over the struck sun. */
    private record Look(EclipsePass pass, boolean round, boolean own, boolean ember, float seen, float seconds, float[] behind) {}

    private static ShaderInstance shader;
    private static boolean broken;
    private static Look wanted;
    /** How much open sky is over the camera, 0 to 1, eased, so walking under a tree doesn't make the light jump. */
    private static float outside;
    private static long outsideAt;

    private EclipseSkyRenderer() {
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_eclipse"),
                    DefaultVertexFormat.POSITION_TEX), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("The Eclipse is drawn plainly: its shader did not load", failed);
        }
    }

    /** Where the moon is over this client's sun now; {@link EclipsePass#NONE} with no Eclipse on, or in a sky of a film's own. */
    static EclipsePass pass(float partialTick, boolean round) {
        // The fall into the new world and its title have a sky of their own.
        if (LandfallClient.filming()) return EclipsePass.NONE;
        double now = ClientEclipseState.now(partialTick);
        return now < 0 ? EclipsePass.NONE : EclipsePass.at(ClientEclipseState.timeline(), now, round);
    }

    /**
     * Whether the sun itself is drawn here now, with the bite out of it, so vanilla's is not: not under a shader pack, which
     * has a sun of its own, nor over the struck sun, nor from under water.
     */
    public static boolean drawsSun() {
        return !broken && shader != null && !EffectShaders.pack() && pass(0, false) != EclipsePass.NONE && FlareClient.shown(0) < 0
                && Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() == FogType.NONE;
    }

    /** How much open sky is over the camera, 0 to 1. */
    public static float outside() { return outside; }

    /**
     * The daylight going ({@link EclipseDusk}), and under a shader pack the colours of its sky: before the flare's sky is drawn,
     * whose sun would go down with it and get into the moon's colour. Without a pack last of all, so the clouds go dark too.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void dusk(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean pack = EffectShaders.pack();
        if (minecraft.level == null || event.getStage() != (pack ? RenderLevelStageEvent.Stage.AFTER_PARTICLES : RenderLevelStageEvent.Stage.AFTER_WEATHER)) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        EclipsePass pass = pass(partialTick, false);
        if (pass == EclipsePass.NONE) {
            outsideAt = 0;
            RING.forget();
            return;
        }
        look(minecraft, event);
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        if (pass.dark() > 0) EclipseDusk.fall(pass.dark(), outside, pack);
        if (pack) {
            PoseStack poseStack = new PoseStack();
            outAtTheSky(poseStack, minecraft, true);
            toTheSun(poseStack, minecraft, partialTick, true);
            RING.take(poseStack.last().pose(), half(partialTick, true), FlareClient.shown(partialTick) >= 0);
        }
    }

    /** In front of the struck sun the moon hides the flare's wave too, so without a pack the sky's colours are taken before that is drawn. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforeTheWave(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || minecraft.level == null || EffectShaders.pack() || FlareClient.shown(partialTick) < 0
                || pass(partialTick, false) == EclipsePass.NONE || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        PoseStack poseStack = new PoseStack();
        poseStack.mulPose(event.getModelViewMatrix());
        toTheSun(poseStack, minecraft, partialTick, false);
        RING.take(poseStack.last().pose(), half(partialTick, false), true);
    }

    /** Round the camera, as far out as the sky is drawn. */
    private static void outAtTheSky(PoseStack poseStack, Minecraft minecraft, boolean pack) {
        float scale = pack ? beyondTerrain(minecraft) / SKY_DISTANCE : 1;
        poseStack.scale(scale, scale, scale);
    }

    /** To the frame the sun stands in: straight ahead along +y, wherever that is in the sky. */
    private static void toTheSun(PoseStack poseStack, Minecraft minecraft, float partialTick, boolean pack) {
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        if (pack) poseStack.mulPose(Axis.ZP.rotationDegrees(IrisLink.sunPathRotation()));
        poseStack.mulPose(Axis.XP.rotationDegrees(minecraft.level.getTimeOfDay(partialTick) * 360.0F));
    }

    /** Half the sun's width. The flaring one is bigger than the plain one, and so is what covers it. */
    private static float half(float partialTick, boolean pack) {
        float flare = FlareClient.shown(partialTick);
        return FlareSkyRenderer.SUN_HALF * (flare >= 0 ? FlareGeometry.sunScale(Math.min(flare, .999F)) : pack ? IrisLink.sunSize() : 1);
    }

    /** After the flare's sky, whose sun it covers. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();

        // Under a shader pack, what is drawn at AFTER_SKY is repainted by the pack's sky programs (washed grey, behind
        // its clouds), and the pack draws its own sun on a tilted path. So the Eclipse is drawn after the scene instead,
        // on the pack's path, with full-bright shaders (EffectShaders), and pushed out past every block (beyondTerrain)
        // so the depth test lets everything in front of it cover it.
        boolean pack = EffectShaders.pack();
        RenderLevelStageEvent.Stage stage = pack ? RenderLevelStageEvent.Stage.AFTER_PARTICLES : RenderLevelStageEvent.Stage.AFTER_SKY;
        if (event.getStage() != stage || minecraft.level == null) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        // A pack that draws a round sun (Complementary Unbound) gets a round moon and corona.
        boolean round = pack && IrisLink.roundSun();
        EclipsePass pass = pass(partialTick, round);
        if (pass == EclipsePass.NONE || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableDepthTest();
        // How far totality itself has come, past the dimming of the last crescent.
        float total = smooth((pass.dark() - .45F) / .55F);

        // Under a pack it is drawn over a finished scene: only the depth test keeps it behind the hills and walls.
        RenderSystem.depthFunc(GL_LEQUAL);
        // Rain hides the sun in vanilla; it hides the moon in front of it too. So do eyes that can't see.
        float sight = Sight.ofTheSky(minecraft, partialTick), visibility = (1.0F - minecraft.level.getRainLevel(partialTick)) * sight;
        PoseStack poseStack = new PoseStack();
        // The sky is drawn before vanilla turns the render system's model-view to the camera; after the sky it already
        // is, so the camera's turn is added here only at AFTER_SKY.
        if (!pack) poseStack.mulPose(event.getModelViewMatrix());
        outAtTheSky(poseStack, minecraft, pack);
        // (Under a ring of fire it is day everywhere, only thinner: no sunset stands round it.)
        if (total > 0 && pass.fire() <= 0) {
            additive();
            sunset(poseStack.last().pose(), total * (1 - .6F * minecraft.level.getRainLevel(partialTick)) * sight, Mth.clamp(ClientEclipseState.through(partialTick), 0, 1), pack);
        }

        if (visibility > 0.0F) {
            toTheSun(poseStack, minecraft, partialTick, pack);
            if (total > 0) {
                additive();
                planets(poseStack.last().pose(), total * visibility);
            }
            boolean ember = FlareClient.shown(partialTick) >= 0;
            // Round again every hour: past that a float no longer holds a frame's share of a second.
            float seconds = (minecraft.level.getGameTime() % 72000 + partialTick) / 20F;
            draw(poseStack.last().pose(), half(partialTick, pack), new Look(pass, round, !pack && !ember, ember, visibility, seconds,
                    behind(minecraft, partialTick, pack, pass)), pack);
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthFunc(GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Eases {@link #outside} toward the sky's light where the camera is. */
    private static void look(Minecraft minecraft, RenderLevelStageEvent event) {
        BlockPos eyes = BlockPos.containing(event.getCamera().getPosition());
        float sky = minecraft.level.getBrightness(LightLayer.SKY, eyes) / 15.0F;
        long now = net.minecraft.Util.getMillis();
        // (A third of a second to go most of the way.)
        outside = outsideAt == 0 ? sky : Mth.lerp(1 - (float) Math.exp(-Math.min(1000, now - outsideAt) / 330.0), outside, sky);
        outsideAt = now;
    }

    /**
     * How far out the sky's drawing sits when it is drawn after the scene (under a pack). At vanilla's 100 blocks,
     * every block further away than that (a hillside across a valley, the far horizon) was behind it, so the moon
     * showed through them (December 2026). Scaled out together, it keeps its size on screen; twice the render distance
     * is past the farthest corner of the loaded world and well inside the far plane (four times it). It writes no
     * depth, so the pack still reads the sky there and lays no fog on it.
     */
    static float beyondTerrain(Minecraft minecraft) {
        return Math.max(SKY_DISTANCE, minecraft.gameRenderer.getRenderDistance() * 2.0F);
    }

    // ------------------------------------------------------------------
    // The sun and the moon
    // ------------------------------------------------------------------

    private static void draw(Matrix4f m, float half, Look look, boolean pack) {
        // Light laid on what is behind it, and the moon over it: both already multiplied by how much they cover.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        if (broken || shader == null) {
            RenderSystem.defaultBlendFunc();
            plain(m, half, look);
        } else if (pack) {
            wanted = look;
            PICTURE.lay(m, half, 1, 1, 1);
        } else {
            uniforms(look, false);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int i = 0; i < 4; i++) {
                float x = i == 0 || i == 3 ? -REACH : REACH, z = i < 2 ? -REACH : REACH;
                out.addVertex(m, x * half, SKY_DISTANCE, z * half).setUv(x, z);
            }
            BufferUploader.drawWithShader(out.buildOrThrow());
        }
    }

    /** Sets our shader, its numbers and its textures. */
    private static void uniforms(Look look, boolean pack) {
        EclipsePass p = look.pass;
        shader.safeGetUniform("Moon").set(p.x(), p.z(), p.moon(), look.round ? 1F : 0F);
        shader.safeGetUniform("Stage").set(p.shows(), p.dark(), p.corona(), p.blaze());
        shader.safeGetUniform("Fire").set(p.fire());
        shader.safeGetUniform("Kind").set(look.own ? 1F : 0F, pack ? 1F : 0F, look.ember ? 1F : 0F, look.seen);
        shader.safeGetUniform("Behind").set(look.behind[0], look.behind[1], look.behind[2]);
        int ring = pack || look.ember ? RING.taken() : 0;
        shader.safeGetUniform("Ring").set((float) ring);
        shader.safeGetUniform("Clock").set(look.seconds);
        Radiance.patterns();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, Radiance.PATTERNS);
        RenderSystem.setShaderTexture(1, SUN);
        RenderSystem.setShaderTexture(2, MOONS);
        if (ring != 0) {
            RenderSystem.setShaderTexture(3, RING.colours());
            RenderSystem.setShaderTexture(4, RING.depths());
        }
    }

    /** Under a pack: its picture, while an Eclipse is on, before anything of the world is drawn. */
    @SubscribeEvent
    public static void picture(RenderFrameEvent.Pre event) {
        if (wanted == null || broken || shader == null || !PICTURE.wanted()) return;
        broken = !PICTURE.paint("The Eclipse", () -> uniforms(wanted, true));
    }

    /** With no shader of ours to draw it: the moon alone, in the colour of the sky. */
    private static void plain(Matrix4f m, float half, Look look) {
        RenderSystem.setShader(EffectShaders::positionColor);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float size = look.pass.moon() * half, x = look.pass.x() * half, z = look.pass.z() * half;
        int steps = look.round ? 64 : 8;
        for (int i = 0; i < steps; i++) for (int k = 0; k < 3; k++) {
            float a = Mth.TWO_PI * (i + k - 1) / steps, c = Mth.cos(a), s = Mth.sin(a), far = k == 0 ? 0 : look.round ? 1 : 1 / Math.max(Math.abs(c), Math.abs(s));
            out.addVertex(m, x + c * far * size, SKY_DISTANCE, z + s * far * size).setColor(look.behind[0], look.behind[1], look.behind[2], look.seen);
        }
        BufferUploader.drawWithShader(out.buildOrThrow());
    }

    /** The sky's colour behind the moon, for the moon to be seen against (or not to be). Under a pack a guess, till {@link SkyRing} knows. */
    private static float[] behind(Minecraft minecraft, float partialTick, boolean pack, EclipsePass pass) {
        ClientLevel level = minecraft.level;
        Vec3 sky = level.getSkyColor(minecraft.gameRenderer.getMainCamera().getPosition(), partialTick);
        float[] out = {(float) sky.x, (float) sky.y, (float) sky.z};
        // A pack makes a deeper sky of vanilla's colour, in light rather than in paint.
        if (pack) for (int i = 0; i < 3; i++) out[i] = .62F * (float) Math.pow(out[i], 1.45) * Mth.lerp(pass.dark(), 1, SKY_AT_TOTALITY);
        return out;
    }

    // ------------------------------------------------------------------
    // The rest of the sky
    // ------------------------------------------------------------------

    /**
     * The sunset all the way round: the moon's shadow is only so wide, and past its edge it is still day. {@code through}: how
     * far through totality it is, 0 to 1. The shadow comes out of the west and goes off to the east, so the light is lowest in
     * the west as it comes, and comes back there first.
     */
    private static void sunset(Matrix4f m, float strength, float through, boolean pack) {
        RenderSystem.setShader(EffectShaders::positionColor);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int steps = 48;
        for (int i = 0; i < steps; i++) for (int band = 0; band + 1 < SUNSET.length; band++) {
            sunset(out, m, i, steps, band, strength, through, pack);
            sunset(out, m, i + 1, steps, band, strength, through, pack);
            sunset(out, m, i + 1, steps, band + 1, strength, through, pack);
            sunset(out, m, i, steps, band + 1, strength, through, pack);
        }
        BufferUploader.drawWithShader(out.buildOrThrow());
    }

    private static void sunset(BufferBuilder out, Matrix4f m, int at, int steps, int band, float strength, float through, boolean pack) {
        float turn = Mth.TWO_PI * at / steps, east = Mth.cos(turn), up = SUNSET[band][0] * Mth.DEG_TO_RAD;
        // Uneven, as any sky is, and the same each time round.
        float lit = .84F + .16F * Mth.sin(turn * 3 + 1) * Mth.sin(turn * 5 + 2.4F) + .42F * east * (1 - 2 * through);
        out.addVertex(m, east * Mth.cos(up) * SKY_DISTANCE, Mth.sin(up) * SKY_DISTANCE, Mth.sin(turn) * Mth.cos(up) * SKY_DISTANCE)
                .setColor(SUNSET[band][1], SUNSET[band][2], SUNSET[band][3], Mth.clamp(SUNSET[band][4] * lit * strength * 1.05F, 0, 1));
    }

    /** The two brightest planets, out in the day beside the sun: seen at no other time by day. */
    private static void planets(Matrix4f m, float strength) {
        RenderSystem.setShader(EffectShaders::positionColor);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] planet : PLANETS) {
            float ahead = planet[0] * Mth.DEG_TO_RAD, y = Mth.cos(ahead) * SKY_DISTANCE, z = Mth.sin(ahead) * SKY_DISTANCE, x = planet[1];
            for (int i = 0; i < 4; i++) {
                float a = i == 0 || i == 3 ? -planet[2] : planet[2], b = i < 2 ? -planet[2] : planet[2];
                out.addVertex(m, x + a, y - b * Mth.sin(ahead), z + b * Mth.cos(ahead)).setColor(1, .55F + .45F * planet[3], .15F + .85F * planet[3], strength);
            }
        }
        BufferUploader.drawWithShader(out.buildOrThrow());
    }

    /** Fog fades with the sky so the horizon does not glow while the stars are out. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float darkness = ClientEclipseState.darkness((float) event.getPartialTick());

        if (darkness <= 0.0F) {
            return;
        }

        float scale = Mth.lerp(darkness, 1.0F, FOG_AT_TOTALITY);
        event.setRed(event.getRed() * scale);
        event.setGreen(event.getGreen() * scale);
        event.setBlue(event.getBlue() * scale);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientEclipseState.clear();
    }

    private static void additive() {
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }
}
