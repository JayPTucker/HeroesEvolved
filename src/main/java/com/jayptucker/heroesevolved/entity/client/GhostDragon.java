package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.endgame.DragonPose;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry.Ghost;
import com.jayptucker.heroesevolved.endgame.InheritanceView;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/**
 * The Dragon behind Sylar in the last part of the End (endgame/Inheritance): the game's own Dragon, all of it, drawn as dark
 * with burning edges that comes apart into smoke where it nears the ground. It stands over his shoulder with its head down at
 * whoever he faces, and on its blows it is where the server's hit is ({@link InheritanceGeometry.Ghost}): a claw brought down
 * on the mark, its whole body flung round, its jaws run down the lane.
 *
 * <p>It is no entity: a Dragon of our own that never joins the level, posed by {@link DragonPose#ghost} and drawn by the
 * game's renderer through our shader ({@code shaders/core/heroes_spectre}), or see-through and full bright under a shader pack.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class GhostDragon {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/seal_dragon.png"),
            LIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/seal_dragon_glow.png");
    private static ShaderInstance shader;
    private static EnderDragon body;
    /** Where it stood last frame, and which way: it goes from one place to the next, it is never just somewhere else. */
    private static Vec3 stood;
    private static float faced, there, last = -1, struck;
    private static int blow = -1;
    /** The middle of its mouth as last drawn, for the light in it. */
    private static Vec3 mouth = Vec3.ZERO;

    private GhostDragon() {}

    @SubscribeEvent public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_spectre"), DefaultVertexFormat.NEW_ENTITY), s -> shader = s);
        } catch (IOException | RuntimeException failed) {
            HeroesEvolved.LOGGER.warn("The Dragon behind Sylar is drawn plainly: its shader did not load", failed);
        }
    }

    private static final class Types extends RenderType {
        static final RenderType SPECTRE = create(HeroesEvolved.MOD_ID + "_spectre", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65536, false, false,
                CompositeState.builder().setShaderState(new ShaderStateShard(() -> shader)).setTextureState(MultiTextureStateShard.builder().add(SKIN, false, false).add(LIGHT, false, false).build())
                        .setTransparencyState(new TransparencyStateShard("heroes_premultiplied", () -> {
                            RenderSystem.enableBlend();
                            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                        }, () -> { RenderSystem.disableBlend(); RenderSystem.defaultBlendFunc(); }))
                        .setCullState(CULL).setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));
        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }

    /** Whether it is there at all this frame. */
    static boolean here(InheritanceView view) { return view.has(InheritanceView.GHOSTED); }
    public static Vec3 mouth() { return mouth; }

    /** Draws it, from inside his own drawing: {@code pose} is at his feet. */
    static void draw(SylarEntity sylar, InheritanceView view, float partial, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (body == null || body.level() != mc.level) {
            body = EntityType.ENDER_DRAGON.create(mc.level);
            stood = null;
            there = 0;
            if (body == null) return;
        }
        float now = sylar.tickCount + partial, dt = last < 0 || now < last ? 1 : Math.min(now - last, 5);
        last = now;
        Vec3 him = sylar.getPosition(partial), way = Vec3.directionFromRotation(0, sylar.getViewYRot(partial));
        if (stood == null) { stood = him.subtract(way.scale(7)); faced = yaw(way); }
        // Late enough into the change, it comes up out of him; and it goes the way it came.
        there = Mth.clamp(there + dt / InheritanceGeometry.GHOST_COMES, 0, 1);
        Ghost kind = view.blow();
        float t = kind == null ? 0 : view.ghostAge() + EndClientState.since(partial);
        Vec3 at;
        float turned, spun = 0;
        Vec3 to = kind == null ? Vec3.ZERO : flat(view.ghostTo().subtract(view.ghostAt()));
        // At rest: behind his shoulder, high, breathing, its head hung down over him.
        Vec3 rest = him.subtract(way.scale(8.5)).add(0, 2.2 + Math.sin(now * .045) * .5, 0);
        if (kind == null) { at = rest; turned = yaw(way); }
        else {
            float rear = Beats.move(t, 0, kind.windup * .6F, Beats.Ease.SMOOTH), hit = Beats.move(t, kind.windup - 6, kind.windup, Beats.Ease.DRIVE);
            Vec3 mark = view.ghostAt();
            switch (kind) {
                // Up over the mark on its hind legs, and down on it with the claw.
                case CLAW -> at = rest.lerp(mark.subtract(to.scale(8.5)).add(0, 5.5, 0), rear).lerp(mark.subtract(to.scale(5.2)).add(0, -.4, 0), hit);
                // Round him, low, tail out.
                case TAIL -> { at = rest.lerp(mark.add(0, 1.6, 0), rear).lerp(mark.add(0, .4, 0), hit); spun = -150 * rear + 330 * Beats.move(t, kind.windup - 7, kind.windup + 5, Beats.Ease.SMOOTH); }
                // Drawn back to the start of the lane, then all of it down the lane behind its teeth.
                default -> at = rest.lerp(mark.subtract(to.scale(9)).add(0, 3.4, 0), rear).lerp(mark.add(to.scale(InheritanceGeometry.JAWS_LONG - 9)).add(0, -.6, 0), hit);
            }
            turned = yaw(to);
        }
        // It has weight: it gets anywhere a little late, except where a blow has to land.
        float held = kind == null ? 1 - (float) Math.pow(.86, dt) : 1 - (float) Math.pow(t < kind.windup - 6 ? .72 : .2, dt);
        stood = stood.lerp(at, held);
        faced += Mth.wrapDegrees(turned - faced) * held;
        if (kind != null && t >= kind.windup && blow != kind.ordinal()) { struck = 1; blow = kind.ordinal(); }
        if (kind == null) blow = -1;
        struck = Math.max(0, struck - dt / 12);

        float yaw = faced + spun, size = InheritanceGeometry.GHOST_SIZE * (.6F + .4F * Beats.ease(Beats.Ease.SMOOTH, there));
        for (double[] p : body.positions) { p[0] = yaw; p[1] = 0; p[2] = 0; }
        body.posPointer = 0;
        body.tickCount = sylar.tickCount;
        float beat = kind == Ghost.TAIL ? .02F : .011F;
        body.oFlapTime = body.flapTime = Mth.positiveModulo(now * beat, 1);
        DragonPose.ghost(body, kind, t, now, view.ending() >= 0 ? view.ending() + EndClientState.since(partial) : -1);

        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 ahead = new Vec3(Math.sin(Math.toRadians(yaw)), 0, -Math.cos(Math.toRadians(yaw)));
        mouth = stood.add(ahead.scale(8.4 * size)).add(0, 1.6 * size, 0);
        float burn = Mth.clamp(kind == null ? 0 : .55F * Beats.between(t, 0, kind.windup) + struck, 0, 1);
        if (view.ending() >= 0) burn = Math.max(burn, Mth.clamp(view.ending() / (float) InheritanceGeometry.ENDINGS, 0, 1) * .8F);
        int colour = 0xFF000000 | (int) (255 * there) << 16 | (int) (255 * burn) << 8;
        int glow = (int) (255 * there * (plainly() ? .8F : 0));
        boolean plain = shader == null || EffectShaders.pack();
        if (!plain) {
            shader.safeGetUniform("Clock").set(now);
            shader.safeGetUniform("Foot").set((float) (Math.min(him.y, stood.y) - camera.y + .2), kind == null || t < kind.windup - 6 ? 5.5F : 2.2F);
        }
        MultiBufferSource faded = plain ? Likeness.faded(buffers, .5F * there, 0x9A6BFF) : null;
        MultiBufferSource out = type -> type.toString().contains("eyes") ? new Tinted(buffers.getBuffer(RenderType.eyes(LIGHT)), 0xFF000000 | glow << 16 | glow << 8 | glow) : plain ? faded.getBuffer(type) : new Tinted(buffers.getBuffer(Types.SPECTRE), colour);
        pose.pushPose();
        Vec3 off = stood.subtract(him);
        pose.translate(off.x, off.y, off.z);
        pose.scale(size, size, size);
        mc.getEntityRenderDispatcher().getRenderer(body).render(body, 0, partial, pose, out, LightTexture.FULL_BRIGHT);
        pose.popPose();
        // Its own batch, now, while the shader has this frame's numbers.
        if (!plain && buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(Types.SPECTRE);
    }

    private static boolean plainly() { return shader == null || EffectShaders.pack(); }

    /** The heading at which the game's Dragon faces {@code way}. */
    private static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(way.x, -way.z)); }
    private static Vec3 flat(Vec3 v) { Vec3 f = new Vec3(v.x, 0, v.z); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }

    static void gone() { stood = null; there = 0; last = -1; struck = 0; blow = -1; }

    /** The same corners in one colour, which our shader reads as numbers. */
    private record Tinted(com.mojang.blaze3d.vertex.VertexConsumer out, int colour) implements com.mojang.blaze3d.vertex.VertexConsumer {
        @Override public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x, y, z); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) { out.setColor(colour); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
    }
}
