package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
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
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import static org.lwjgl.opengl.GL11.GL_LEQUAL;

/**
 * Draws the new moon crossing the vanilla Overworld sun, in the title screen's look: a square of deep blue-black with a
 * thin pale rim that warms towards the last light, the title's own soft corona and aurora halo around it, and the
 * title's first-light glare (a warm bead with a long level streak) on the corner where the sun vanishes and returns.
 * Everything is placed in the sun's own frame (the rotation vanilla uses), so the moon tracks the sun across the sky.
 * In that frame +x is level (north-south) and +z points along the sun's path, so the moon's diagonal crossing puts the
 * last light on its upper corner, where the title shows it. Vanilla's own moon is not drawn meanwhile
 * ({@code EclipseOneMoonMixin}).
 *
 * <p>Over the new world it crosses the struck, flaring sun ({@code FlareSkyRenderer}, drawn first): the moon and all its
 * light are as much bigger as that sun is, its light is that sun's own ember and gold instead of the title's teal, and the
 * fire looping off the sun's edge shows all round it, as it does in a real totality.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EclipseSkyRenderer {
    /** Vanilla's sun quad sits 100 blocks out with a bright core 7.5 units from centre to edge. */
    private static final float SKY_DISTANCE = 100.0F;
    private static final float SUN_CORE_HALF_SIZE = 7.5F;
    /** A little larger than the sun's square core, so it hides all of it: a total, not annular, eclipse. */
    private static final float MOON_HALF_SIZE = 9.0F;
    /** The moon's path across the sun, a shallow diagonal. */
    private static final float PATH_X = 0.8F;
    private static final float PATH_Z = 0.6F;
    /** Centre-to-centre distance at first and last contact, when the leading edges of the two squares meet. */
    private static final float CONTACT_DISTANCE = (MOON_HALF_SIZE + SUN_CORE_HALF_SIZE) / Math.max(PATH_X, PATH_Z);
    /** How far the moon drifts either side of the sun during totality. */
    private static final float TOTALITY_SWING = EclipseTimeline.TOTALITY_DRIFT * CONTACT_DISTANCE * PATH_X;
    /**
     * The title's light textures are 224 units across with the eclipse square 36 from centre to edge
     * ({@code create-title-assets.py}), so this many sky units from centre to edge puts their square on the moon.
     */
    private static final float TITLE_LIGHT_HALF = MOON_HALF_SIZE * 112.0F / 36.0F;
    /** The title's sun-side warmth on its rim falls off over sqrt(850) of its 36 units; scaled to the moon. */
    private static final float RIM_HEAT_SPREAD = 850.0F * (MOON_HALF_SIZE / 36.0F) * (MOON_HALF_SIZE / 36.0F);
    /** The title's deep blue-black (2, 6, 11). */
    private static final float NIGHT_RED = 2 / 255.0F, NIGHT_GREEN = 6 / 255.0F, NIGHT_BLUE = 11 / 255.0F;
    private static final float FOG_AT_TOTALITY = 0.12F;
    private static final ResourceLocation CORONA = titleTexture("corona");
    /** The same light round a disc, for a round moon ({@code tools/generate-eclipse-corona-round.py}). */
    private static final ResourceLocation CORONA_ROUND = titleTexture("corona_round");
    private static final ResourceLocation HALO = titleTexture("eclipse_halo");
    private static final ResourceLocation FIRST_LIGHT = titleTexture("first_light");
    /** Corners of a square of half-size 1, counter-clockwise from the lower left. */
    private static final float[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private EclipseSkyRenderer() {
    }

    private static ResourceLocation titleTexture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/" + name + ".png");
    }

    /** After the flare's sky, whose sun it covers. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();

        // Under a shader pack, what is drawn at AFTER_SKY is repainted by the pack's sky programs (washed grey, behind
        // its clouds), and the pack draws its own sun on a tilted path. So the Eclipse is drawn after the scene instead,
        // on the pack's path, with full-bright shaders (EffectShaders), and pushed out past every block (beyondTerrain)
        // so the depth test lets everything in front of it cover it.
        boolean pack = com.jayptucker.heroesevolved.client.effects.EffectShaders.pack();
        RenderLevelStageEvent.Stage stage = pack ? RenderLevelStageEvent.Stage.AFTER_PARTICLES : RenderLevelStageEvent.Stage.AFTER_SKY;
        if (event.getStage() != stage || minecraft.level == null) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        // The fall into the new world and its title have a sky of their own.
        double now = com.jayptucker.heroesevolved.client.newworld.LandfallClient.flare(partialTick) >= 0 ? -1 : ClientEclipseState.now(partialTick);
        EclipseTimeline timeline = ClientEclipseState.timeline();
        Phase phase = now < 0 ? Phase.NONE : timeline.phaseAt(now);
        // Rain hides the sun in vanilla; it hides the moon in front of it too.
        float visibility = 1.0F - minecraft.level.getRainLevel(partialTick);

        if (phase == Phase.NONE || visibility <= 0.0F
                || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }

        PoseStack poseStack = new PoseStack();
        // The sky is drawn before vanilla turns the render system's model-view to the camera; after the sky it already
        // is, so the camera's turn is added here only at AFTER_SKY.
        if (!pack) poseStack.mulPose(event.getModelViewMatrix());
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        if (pack) poseStack.mulPose(Axis.ZP.rotationDegrees(com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation()));
        poseStack.mulPose(Axis.XP.rotationDegrees(minecraft.level.getTimeOfDay(partialTick) * 360.0F));
        if (pack) {
            float scale = beyondTerrain(minecraft) / SKY_DISTANCE;
            poseStack.scale(scale, scale, scale);
        }
        // The flaring sun is bigger than the plain one, and so is what covers it.
        float flare = com.jayptucker.heroesevolved.client.FlareClient.shown(partialTick);
        ember = flare >= 0;
        if (ember) {
            float bigger = com.jayptucker.heroesevolved.flare.FlareGeometry.sunScale(Math.min(flare, .999F));
            poseStack.scale(bigger, 1, bigger);
        }
        Matrix4f matrix = poseStack.last().pose();

        float travel = timeline.moonTravel(now) * CONTACT_DISTANCE;
        float moonX = PATH_X * travel;
        float moonZ = PATH_Z * travel;
        float coverage = timeline.coverage(now);
        boolean totality = phase == Phase.TOTALITY;
        float seconds = (float) (now / 20.0);
        // The light belongs to the side the sun is leaving through, then to the side it returns on.
        float leaving = Mth.clamp(0.5F - moonX / (2.0F * TOTALITY_SWING), 0.0F, 1.0F);

        // A pack that draws a round sun (Complementary Unbound) gets a round moon, rim and corona to cover it.
        boolean round = pack && com.jayptucker.heroesevolved.compat.iris.IrisLink.roundSun();
        ResourceLocation coronaTexture = round ? CORONA_ROUND : CORONA;

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        // Under a pack it is drawn over a finished scene: only the depth test keeps it behind the hills and walls.
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);

        // The corona only shows once the sun is nearly gone, as on the title once the sun slips behind the square.
        float corona = (totality ? 1.0F : (float) Math.pow(coverage, 16) * 0.5F) * visibility;
        if (corona > 0.01F) {
            additive();
            float halo = (0.59F + 0.14F * Mth.cos(seconds * 0.45F)) * 0.75F * corona;
            // It is a swirl of green and violet, and no tint of it makes fire: the flaring sun has its own glow.
            if (!ember) sprite(matrix, HALO, moonX, moonZ, TITLE_LIGHT_HALF * 1.35F, TITLE_LIGHT_HALF * 1.35F,
                    0.16F * Mth.sin(seconds * 0.34F), 1, 1, 1, halo);
            // The corona's hot corner is baked at the texture's upper right; turned half a turn for the far side.
            sprite(matrix, coronaTexture, moonX, moonZ, TITLE_LIGHT_HALF, TITLE_LIGHT_HALF, 0, 1, ember ? .74F : 1, ember ? .42F : 1, corona * leaving);
            sprite(matrix, coronaTexture, moonX, moonZ, TITLE_LIGHT_HALF, TITLE_LIGHT_HALF, Mth.PI, 1, ember ? .74F : 1, ember ? .42F : 1,
                    corona * (1 - leaving));
        }

        // Its beads sit on the round edge where the moon's path leaves and meets it.
        float leavingBeadX = moonX + MOON_HALF_SIZE, returningBeadX = moonX - MOON_HALF_SIZE;
        float leavingBeadZ = Mth.clamp(SUN_CORE_HALF_SIZE, moonZ - MOON_HALF_SIZE, moonZ + MOON_HALF_SIZE);
        float returningBeadZ = Mth.clamp(-SUN_CORE_HALF_SIZE, moonZ - MOON_HALF_SIZE, moonZ + MOON_HALF_SIZE);
        if (round) {
            leavingBeadX = moonX + MOON_HALF_SIZE * PATH_X;
            leavingBeadZ = moonZ + MOON_HALF_SIZE * PATH_Z;
            returningBeadX = moonX - MOON_HALF_SIZE * PATH_X;
            returningBeadZ = moonZ - MOON_HALF_SIZE * PATH_Z;
        }
        // The first light: a held glow on the hot corner all through totality, blazing as the sun goes and returns.
        // It shines from behind the moon, so its streak and haze go down before the moon's face covers them.
        float near = totality ? timeline.diamondRing(now) : smooth((coverage - 0.9F) / 0.1F);
        float glare = Math.max(near, 0.35F * corona) * visibility;
        float pulse = 0.80F + 0.17F * Mth.cos(seconds * 0.89F) + 0.03F * Mth.sin(seconds * 1.41F);
        if (glare > 0.01F) {
            additive();
            firstLight(matrix, leavingBeadX, leavingBeadZ, seconds, pulse, glare * leaving);
            firstLight(matrix, returningBeadX, returningBeadZ, seconds, pulse, glare * (1 - leaving));
        }

        // The moon itself, solid so no sun shows through it: slate while far off, the title's blue-black at totality.
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        float shade = 1.0F - coverage;
        Face face = round ? EclipseSkyRenderer::disc : EclipseSkyRenderer::square;
        face.draw(matrix, moonX, moonZ, MOON_HALF_SIZE,
                Mth.lerp(shade, NIGHT_RED, 0.1F), Mth.lerp(shade, NIGHT_GREEN, 0.12F),
                Mth.lerp(shade, NIGHT_BLUE, 0.16F), visibility);

        if (corona > 0.01F) {
            additive();
            rim(matrix, round, moonX, moonZ, leavingBeadX, leavingBeadZ, returningBeadX, returningBeadZ, leaving,
                    corona * (0.2F + 0.8F * (totality ? 1.0F : coverage)));
        }

        if (glare > 0.01F) {
            // The bead itself sits on the rim, in front of the moon's edge.
            additive();
            bead(matrix, leavingBeadX, leavingBeadZ, pulse, glare * leaving);
            bead(matrix, returningBeadX, returningBeadZ, pulse, glare * (1 - leaving));
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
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

    /** Fog fades with the sky so the horizon does not glow while the stars are out. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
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

    /** The moon's face: a square, or a disc under a pack with a round sun. */
    private interface Face {
        void draw(Matrix4f matrix, float x, float z, float halfSize, float red, float green, float blue, float alpha);
    }

    /** Whether the sun being covered now is a flaring one, so its light is fire (set for each draw). */
    private static boolean ember;

    /** Points round a round moon's edge: enough that its outline reads as a circle even close up. */
    private static final int ROUND_STEPS = 64;

    /** A flat disc of radius {@code radius}, as triangles from its centre. */
    private static void disc(Matrix4f matrix, float x, float z, float radius,
                             float red, float green, float blue, float alpha) {
        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < ROUND_STEPS; i++) {
            float a = Mth.TWO_PI * i / ROUND_STEPS, b = Mth.TWO_PI * (i + 1) / ROUND_STEPS;
            buffer.addVertex(matrix, x, SKY_DISTANCE, z).setColor(red, green, blue, alpha);
            buffer.addVertex(matrix, x + Mth.cos(a) * radius, SKY_DISTANCE, z + Mth.sin(a) * radius).setColor(red, green, blue, alpha);
            buffer.addVertex(matrix, x + Mth.cos(b) * radius, SKY_DISTANCE, z + Mth.sin(b) * radius).setColor(red, green, blue, alpha);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    /** A flat square, axis-aligned with the sun's own square. */
    private static void square(Matrix4f matrix, float x, float z, float halfSize,
                               float red, float green, float blue, float alpha) {
        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] corner : CORNERS) {
            buffer.addVertex(matrix, x + corner[0] * halfSize, SKY_DISTANCE, z + corner[1] * halfSize)
                    .setColor(red, green, blue, alpha);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    /**
     * One of the title's light textures laid on the sky, turned by {@code angle}. The image's right is +x and its top
     * is +z, so a texture reads as it does on the title when the sun rises in front of you. Drawn with the title's own
     * shader (position and texture, tinted by the shader colour): vanilla's position-texture-colour shader throws away
     * every pixel under a tenth opaque, which cut these soft glows into hard-edged blobs.
     */
    private static void sprite(Matrix4f matrix, ResourceLocation texture, float x, float z, float halfX, float halfZ,
                               float angle, float red, float green, float blue, float alpha) {
        if (alpha <= 0.002F) return;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor(red, green, blue, Math.min(1.0F, alpha));
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (float[] corner : CORNERS) {
            float dx = corner[0] * halfX, dz = corner[1] * halfZ;
            buffer.addVertex(matrix, x + dx * cos - dz * sin, SKY_DISTANCE, z + dx * sin + dz * cos)
                    .setUv((corner[0] + 1) / 2, (1 - corner[1]) / 2);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * The title's rim (TitleEclipse.drawRim): a thin pale band hugging the square's edge in three steps, cool teal
     * away from the light and warm cream beside it.
     */
    private static void rim(Matrix4f matrix, boolean round, float x, float z, float leavingX, float leavingZ,
                            float returningX, float returningZ, float leaving, float strength) {
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float[][] bands = {{1.19F, 0.0F}, {1.04F, 0.30F}, {1.04F, 0.30F}, {0.995F, 1.0F}};
        // A square's rim runs corner to corner; a round one steps round the circle (points on it, not corners).
        float[][] edge = CORNERS;
        if (round) {
            edge = new float[ROUND_STEPS][];
            for (int i = 0; i < ROUND_STEPS; i++) {
                float a = Mth.TWO_PI * i / ROUND_STEPS;
                edge[i] = new float[] {Mth.cos(a), Mth.sin(a)};
            }
        }
        for (int side = 0; side < edge.length; side++) {
            float[] first = edge[side];
            float[] next = edge[(side + 1) % edge.length];
            for (int band = 0; band < bands.length; band += 2) {
                float[] outer = bands[band], inner = bands[band + 1];
                rimVertex(buffer, matrix, x, z, first, outer, leavingX, leavingZ, returningX, returningZ, leaving, strength);
                rimVertex(buffer, matrix, x, z, next, outer, leavingX, leavingZ, returningX, returningZ, leaving, strength);
                rimVertex(buffer, matrix, x, z, next, inner, leavingX, leavingZ, returningX, returningZ, leaving, strength);
                rimVertex(buffer, matrix, x, z, first, inner, leavingX, leavingZ, returningX, returningZ, leaving, strength);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static void rimVertex(BufferBuilder buffer, Matrix4f matrix, float x, float z, float[] corner, float[] band,
                                  float leavingX, float leavingZ, float returningX, float returningZ,
                                  float leaving, float strength) {
        float px = x + corner[0] * MOON_HALF_SIZE, pz = z + corner[1] * MOON_HALF_SIZE;
        float heat = leaving * heat(px - leavingX, pz - leavingZ)
                + (1 - leaving) * heat(px - returningX, pz - returningZ);
        buffer.addVertex(matrix, x + corner[0] * MOON_HALF_SIZE * band[0], SKY_DISTANCE,
                        z + corner[1] * MOON_HALF_SIZE * band[0])
                .setColor(ember ? 1 : 0.43F + 0.56F * heat, ember ? 0.46F + 0.47F * heat : 0.69F + 0.24F * heat, ember ? 0.14F + 0.6F * heat : 0.81F,
                        strength * band[1] * (0.55F + 0.45F * heat));
    }

    private static float heat(float dx, float dz) {
        return 1 / (1 + (dx * dx + dz * dz) / RIM_HEAT_SPREAD);
    }

    /** A small, hot copy of the first light: the bead on the moon's edge. */
    private static void bead(Matrix4f matrix, float x, float z, float pulse, float strength) {
        sprite(matrix, FIRST_LIGHT, x, z, TITLE_LIGHT_HALF * 0.3F, TITLE_LIGHT_HALF * 0.3F, 0, 1, 1, 1,
                Math.min(1, pulse * strength));
    }

    /** The title's glare (TitleEclipse.logoGlare): a wide, flattened copy for the level streak, then its glow. */
    private static void firstLight(Matrix4f matrix, float x, float z, float seconds, float pulse, float strength) {
        if (strength <= 0.002F) return;
        float stretch = 2.45F + 0.28F * Mth.sin(seconds * 0.58F);
        sprite(matrix, FIRST_LIGHT, x, z, TITLE_LIGHT_HALF * stretch, TITLE_LIGHT_HALF * 1.65F, 0, 1, 1, 1,
                (0.22F + 0.36F * pulse) * strength);
        sprite(matrix, FIRST_LIGHT, x, z, TITLE_LIGHT_HALF, TITLE_LIGHT_HALF, 0, 1, 1, 1, Math.min(1, pulse * strength));
    }
}
