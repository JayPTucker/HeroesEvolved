package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.village.HeroStatue;
import com.jayptucker.heroesevolved.village.Statues;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Draws a hero's golden statue (Trello #269): a stand-in of the hero (their own body and skin, the way the player
 * renderer draws them, so every gesture of the rig bends it) frozen at the height of their power's signature gesture,
 * at {@link Statues#SCALE} times life size, with the skin recast in gold. Only the skin is drawn: capes, armour and
 * everything else the player renderer would add is let fall. While it is being unveiled a white cloth lifts off it.
 *
 * <p>Gold is the skin's own pixels mapped by brightness onto a gold ramp (read back from the skin's texture once and kept
 * as a texture of our own), so a statue keeps the hero's face, hair and clothes in relief.</p>
 *
 * <p>The stand-ins are made in the level they are drawn in, so they are let go when it goes (a dimension change, leaving)
 * and the gold casts when the player leaves; otherwise a stand-in kept the whole old level in memory.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HeroStatueRenderer extends EntityRenderer<HeroStatue> {
    private static final ResourceLocation CLOTH = ResourceLocation.withDefaultNamespace("textures/block/white_wool.png");
    /** Stand-in bodies, one a statue (by its id). */
    private static final Map<Integer, Body> BODIES = new HashMap<>();
    /** Each skin's gold cast. */
    private static final Map<ResourceLocation, ResourceLocation> GOLD = new HashMap<>();
    /** Gold, darkest to brightest. */
    private static final int[][] RAMP = {{58, 34, 6}, {122, 78, 14}, {186, 132, 30}, {232, 184, 64}, {255, 226, 128}, {255, 247, 212}};

    public HeroStatueRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public ResourceLocation getTextureLocation(HeroStatue statue) { return CLOTH; }

    @Override
    public void render(HeroStatue statue, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || statue.hero().isEmpty()) return;
        Body body = BODIES.get(statue.getId());
        if (body == null || body.level() != mc.level || !body.of(statue)) BODIES.put(statue.getId(), body = new Body(mc.level, statue));
        body.place(statue);
        ArmPose gesture = statue.gesture();
        if (gesture != null) ClientArmPoseState.still(body.getId(), gesture, Statues.peak(gesture));
        else ClientArmPoseState.set(body.getId(), null, 0);
        ResourceLocation skin = body.getSkin().texture(), gold = gold(skin);
        if (gold != null) {
            // The player model draws its skin translucent (PlayerModel's render type); other paths cut it out.
            RenderType translucent = RenderType.entityTranslucent(skin), cutout = RenderType.entityCutoutNoCull(skin),
                    goldType = RenderType.entityCutoutNoCull(gold);
            MultiBufferSource only = type -> type == translucent || type == cutout ? buffers.getBuffer(goldType) : NOTHING;
            pose.pushPose();
            pose.scale(Statues.SCALE, Statues.SCALE, Statues.SCALE);
            try {
                mc.getEntityRenderDispatcher().getRenderer(body).render(body, statue.getYRot(), 0, pose, only, light);
            } catch (RuntimeException broken) {
                HeroesEvolved.LOGGER.warn("A statue of {} failed to draw", statue.heroName(), broken);
            }
            pose.popPose();
        }
        if (statue.veil() > 0) cloth(statue, partial, pose, buffers, light);
        super.render(statue, yaw, partial, pose, buffers, light);
    }

    @Override
    protected boolean shouldShowName(HeroStatue statue) { return false; }

    /** Whether {@code entity} is a statue's stand-in figure (rules that hide other players' bodies leave it). */
    public static boolean figure(net.minecraft.world.entity.Entity entity) { return entity instanceof Body; }

    /** A client level going away (a dimension change, leaving): the stand-ins made in it go too. */
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BODIES.clear();
    }

    /** Leaving a world or server: the stand-ins, and the gold casts handed back to the texture manager (it closes them). */
    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        BODIES.clear();
        var textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation gold : GOLD.values()) textures.release(gold);
        GOLD.clear();
    }

    /** The cloth over a statue being unveiled: it holds, then lifts away, narrowing and fading, as gold glitters out. */
    private static void cloth(HeroStatue statue, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = Mth.clamp((HeroStatue.UNVEIL - statue.veil() + partial) / HeroStatue.UNVEIL, 0, 1);
        float lift = smooth(.18F, 1, t), fade = 1 - smooth(.6F, 1, t);
        if (fade <= .01F) return;
        float half = .62F * (1 - .45F * lift), tall = 2.95F * (1 - .25F * lift), up = lift * 3.2F;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(CLOTH));
        PoseStack.Pose p = pose.last();
        int a = (int) (fade * 255), overlay = OverlayTexture.NO_OVERLAY;
        float y0 = up - .02F, y1 = up + tall;
        // A cloth draped over a tall figure: narrow at the shoulders, wider at the hem, each side in folds (three panels
        // pleated in and out) so it reads as hanging cloth rather than a box. Turned with the statue.
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-statue.getYRot()));
        p = pose.last();
        float hem = half * 1.18F, top = half * .9F, shoulder = y1 - .3F;
        for (int side = 0; side < 4; side++) {
            pose.pushPose();
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90 * side));
            PoseStack.Pose q = pose.last();
            for (int k = 0; k < 3; k++) {
                float u0 = -1 + k * 2 / 3F, u1 = u0 + 2 / 3F;
                float fold = k == 1 ? .07F : -.03F;   // the middle panel stands out, the sides fall in
                quad(out, q, u0 * hem, y0, -hem - fold, u1 * hem, y0, -hem - fold, u1 * half, shoulder, -half - fold * .5F,
                        u0 * half, shoulder, -half - fold * .5F, 0, 0, -1, a, shade(light, k == 1 ? 1 : .9F), overlay);
                quad(out, q, u0 * half, shoulder, -half - fold * .5F, u1 * half, shoulder, -half - fold * .5F, u1 * top, y1, -top,
                        u0 * top, y1, -top, 0, .5F, -1, a, shade(light, k == 1 ? .97F : .88F), overlay);
            }
            pose.popPose();
        }
        quad(out, p, -top, y1, -top, top, y1, -top, top, y1, top, -top, y1, top, 0, 1, 0, a, light, overlay);
        pose.popPose();
        var level = Minecraft.getInstance().level;
        if (level != null && t > .35F && t < .85F && level.random.nextInt(3) == 0)
            level.addParticle(level.random.nextBoolean() ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD,
                    statue.getX() + (level.random.nextDouble() - .5) * 1.4, statue.getY() + level.random.nextDouble() * 2.6,
                    statue.getZ() + (level.random.nextDouble() - .5) * 1.4, 0, .03, 0);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float nx, float ny, float nz, int a, int light, int overlay) {
        float[][] corners = {{x0, y0, z0, 0, 1}, {x1, y1, z1, 1, 1}, {x2, y2, z2, 1, 0}, {x3, y3, z3, 0, 0}};
        for (float[] c : corners)
            out.addVertex(p, c[0], c[1], c[2]).setColor(255, 255, 255, a).setUv(c[3], c[4] * 3).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
    }

    /** {@code light} dimmed by {@code k}, for a fold turned from the light. */
    private static int shade(int light, float k) {
        int block = light & 0xFFFF, sky = light >>> 16;
        return (int) (block * k) & 0xFFF0 | ((int) (sky * k) & 0xFFF0) << 16;
    }

    private static float smooth(float from, float to, float t) {
        float k = Mth.clamp((t - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    // ------------------------------------------------------------------
    // Gold
    // ------------------------------------------------------------------

    /** {@code skin} cast in gold, made the first time it is asked for; null if the skin can't be read yet. */
    static ResourceLocation gold(ResourceLocation skin) {
        ResourceLocation have = GOLD.get(skin);
        if (have != null) return have;
        RenderSystem.assertOnRenderThread();
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(skin);
        texture.bind();
        int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (w < 16 || h < 16 || w > 1024 || h > 1024) return null;
        NativeImage image = new NativeImage(w, h, false);
        image.downloadTexture(0, false);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, cast(image.getPixelRGBA(x, y)));
        ResourceLocation gold = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,
                "statue/" + Integer.toHexString(skin.toString().hashCode()));
        Minecraft.getInstance().getTextureManager().register(gold, new DynamicTexture(image));
        GOLD.put(skin, gold);
        return gold;
    }

    /** One pixel (ABGR, as {@link NativeImage} keeps them) recast in gold by its brightness, keeping its alpha. */
    static int cast(int abgr) {
        int alpha = abgr >>> 24;
        if (alpha == 0) return 0;
        int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
        float lum = (.3F * r + .59F * g + .11F * b) / 255F;
        // Lift the darks a little and spread the middle, so dark skins and clothes still read as metal.
        float k = Mth.clamp((lum - .04F) / .86F, 0, 1);
        k = (float) Math.pow(k, .8) * (RAMP.length - 1);
        int i = Math.min(RAMP.length - 2, (int) k);
        float f = k - i;
        int[] lo = RAMP[i], hi = RAMP[i + 1];
        int rr = (int) (lo[0] + (hi[0] - lo[0]) * f), gg = (int) (lo[1] + (hi[1] - lo[1]) * f), bb = (int) (lo[2] + (hi[2] - lo[2]) * f);
        return alpha << 24 | bb << 16 | gg << 8 | rr;
    }

    /** Draws nothing: what the player renderer adds besides the skin. */
    private static final VertexConsumer NOTHING = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };

    // ------------------------------------------------------------------
    // The stand-in
    // ------------------------------------------------------------------

    /**
     * The hero as the player renderer needs them, never added to the world: their profile and skin, standing still on
     * the plinth. Its id is negative, so a pose kept for it never lands on a real entity.
     */
    static final class Body extends RemotePlayer {
        private final UUID hero;
        private final String skinValue;
        private PlayerSkin skin;

        Body(ClientLevel level, HeroStatue statue) {
            super(level, profile(statue));
            this.hero = statue.hero().orElseThrow();
            this.skinValue = statue.skin();
            setId(-1_000_000 - statue.getId());
        }

        private static GameProfile profile(HeroStatue statue) {
            GameProfile profile = new GameProfile(statue.hero().orElseThrow(), statue.heroName().isEmpty() ? "Hero" : statue.heroName());
            if (!statue.skin().isEmpty()) profile.getProperties().put("textures", new Property("textures", statue.skin()));
            return profile;
        }

        boolean of(HeroStatue statue) { return statue.hero().map(hero::equals).orElse(false) && statue.skin().equals(skinValue); }

        void place(HeroStatue statue) {
            setPos(statue.getX(), statue.getY(), statue.getZ());
            setOldPosAndRot();
            float yaw = statue.getYRot();
            setYRot(yaw);
            yRotO = yaw;
            yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
            setXRot(0);
            xRotO = 0;
            setOnGround(true);
            tickCount = 200;
        }

        @Override
        public PlayerSkin getSkin() {
            Minecraft mc = Minecraft.getInstance();
            if (!skinValue.isEmpty()) {
                PlayerSkin loaded = mc.getSkinManager().getInsecureSkin(getGameProfile());
                if (loaded != null) skin = loaded;
            } else {
                PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(hero);
                if (info != null) skin = info.getSkin();
            }
            return skin != null ? skin : DefaultPlayerSkin.get(hero);
        }

        @Override public boolean isModelPartShown(PlayerModelPart part) { return part != PlayerModelPart.CAPE; }
        // No name tag over the figure: the plaque names them.
        @Override public boolean isInvisibleTo(Player player) { return true; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }
}
