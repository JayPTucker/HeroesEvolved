package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.DragonPose;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.Riftwing;
import com.jayptucker.heroesevolved.endgame.SealGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Living Seal's brood ({@link Riftwing}) are what it is, small: the game's own Dragon in the Seal's hide, a sixth of its
 * size, posed by {@link DragonPose#wing}. One Dragon of our own that never joins the level is drawn once for each of them;
 * each keeps only which way it has been turning, so its neck and tail follow it round a bend. What is light and air on them
 * (the breath in a throat, the air torn in a dive) is client/effects/setpiece/RiftwingArt.
 */
public final class RiftwingRenderer extends EntityRenderer<Riftwing> {
    private static final ResourceLocation HIDE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/seal_dragon.png"),
            SEAMS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/seal_dragon_glow.png");
    /** Its size beside the Dragon's, and how far in front of its middle its mouth is, in blocks. */
    public static final float SIZE = .19F, MOUTH = 1.25F;
    /** Which way one has been turning, tick by tick, and where its wings are in their beat. */
    private static final class Air {
        final double[] yaw = new double[64];
        float flap, last = -1;
        int tick = -1, at;
    }
    private static final Map<Riftwing, Air> AIR = new WeakHashMap<>();
    private static EnderDragon body;

    public RiftwingRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .5F;
    }

    @Override public ResourceLocation getTextureLocation(Riftwing wing) { return HIDE; }
    /** Its wings reach far past the body that can be hit. */
    @Override public boolean shouldRender(Riftwing wing, Frustum view, double x, double y, double z) {
        return super.shouldRender(wing, view, x, y, z) || wing.shouldRender(x, y, z) && view.isVisible(wing.getBoundingBox().inflate(1.5));
    }

    /** Where its mouth is, for the light in it. */
    public static Vec3 mouth(Riftwing wing, float partial) {
        return wing.getPosition(partial).add(0, .32, 0).add(Vec3.directionFromRotation(wing.getViewXRot(partial), wing.getViewYRot(partial)).scale(MOUTH));
    }
    /** How full of breath it is before it spits, 0 to 1. */
    public static float charge(Riftwing wing, float partial) {
        if (wing.state() == Riftwing.State.STALL) return .3F * (1 - Mth.clamp(wing.stateTicks(partial) / 8, 0, 1));
        if (wing.state() != Riftwing.State.DIVE) return 0;
        return Mth.clamp(wing.stateTicks(partial) / Math.max(1, SealGeometry.spitWindup(Math.max(1, EndClientState.view().phase())) - SealGeometry.GLOB_FLIGHT), 0, 1);
    }

    @Override public void render(Riftwing wing, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (body == null || body.level() != mc.level) body = EntityType.ENDER_DRAGON.create(mc.level);
        if (body == null) return;
        float dying = wing.deathTime > 0 || !wing.isAlive() ? Mth.clamp((wing.deathTime + partial) / Riftwing.DEATH_TICKS, 0, 1) : 0;
        if (dying >= .6F) return;
        Air air = AIR.computeIfAbsent(wing, w -> new Air());
        // A body faces the other way from the game's Dragon.
        double turned = wing.getYRot() + 180;
        if (air.tick < 0) { java.util.Arrays.fill(air.yaw, turned); air.tick = wing.tickCount - 1; }
        for (int n = Math.min(8, wing.tickCount - air.tick); n > 0; n--) air.yaw[air.at = air.at + 1 & 63] = turned;
        air.tick = wing.tickCount;
        float now = wing.tickCount + partial, dt = air.last < 0 ? 0 : Mth.clamp(now - air.last, 0, 5), since = wing.stateTicks(partial);
        air.last = now;
        air.flap = Mth.positiveModulo(air.flap + dt * switch (wing.state()) { case STALL -> .13F; case HOME, CLIMB -> .085F; case DIVE -> .02F; default -> .055F; }, 1);
        for (int i = 0; i < 64; i++) {
            double[] was = body.positions[64 - i & 63];
            was[0] = air.yaw[air.at - i & 63]; was[1] = 0; was[2] = 0;
        }
        body.posPointer = 0;
        body.tickCount = wing.tickCount;
        body.hurtTime = wing.hurtTime;
        body.oFlapTime = body.flapTime = air.flap;
        float charge = charge(wing, partial);
        DragonPose.wing(body, wing.state(), since, now + wing.getId() * 7, -wing.getViewXRot(partial), charge, dying);

        // It comes out of the Dragon's throat folded small, and opens in the air.
        float size = SIZE * (wing.state() == Riftwing.State.LAUNCH ? .45F + .55F * Mth.clamp(since / 12, 0, 1) : 1);
        float lit = Mth.clamp(.45F + .12F * Mth.sin(now * .16F + wing.getId()) + .5F * charge, 0, 1) * (1 - dying);
        int glow = (int) (255 * lit), seams = 0xFF000000 | glow << 16 | glow << 8 | glow;
        MultiBufferSource ours = type -> type.toString().contains("eyes") ? new SealBody.Lit(buffers.getBuffer(RenderType.eyes(SEAMS)), seams) : buffers.getBuffer(RenderType.entityCutoutNoCull(HIDE));
        pose.pushPose();
        pose.translate(0, .22, 0);
        pose.scale(size, size, size);
        mc.getEntityRenderDispatcher().getRenderer(body).render(body, 0, partial, pose, ours, light);
        pose.popPose();
        super.render(wing, yaw, partial, pose, buffers, light);
    }
}
