package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * One of a Duplicator, whole or as flat as paper: their own skin, their armour and what they hold, on a model of ours, with
 * a cream edge all round them where they were cut out, and a line of colour outside that while they are on their way out
 * (citron) or home (coral). Never tinted and never see-through: everyone is really them.
 */
public final class PaperFigure {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation SHADOW = ResourceLocation.withDefaultNamespace("textures/misc/shadow.png");
    private static final int CREAM = 0xFFFFF1D6;
    /** How far under somebody the ground still has their shadow on it, in blocks. */
    private static final double SHADOWS = 2.5;

    /** What is asked for: every number has a plain meaning, and one left alone is somebody standing there. */
    public static final class Of {
        public final AbstractClientPlayer who;
        public final Vec3 at;
        public final float yaw;
        public final Consumer<PlayerModel<?>> posing;
        /** How thick they are, front to back: 1 a person, .05 a sheet of paper. {@code wide}, side to side, is how the last sheet shuts. */
        public float whole = 1, wide = 1;
        /** The cut edge (0 none, 1 as wide as a flat one's), and the colour outside it, by day and by night. */
        public float edge, lit;
        public float[] halo, deep;
        /** Tipped forward and to the right about their feet, in radians. */
        public float tumble, roll;
        public int light = LightTexture.FULL_BRIGHT;
        /** Only the colour round them: they are there already, drawn by their own renderer. */
        public boolean ghost;
        /** Far off, or one of very many: no gear on them. */
        public boolean bare;

        public Of(AbstractClientPlayer who, Vec3 at, double yaw, Consumer<PlayerModel<?>> posing) { this.who = who; this.at = at; this.yaw = (float) yaw; this.posing = posing; }
        public Of whole(double k) { whole = (float) k; return this; }
        public Of wide(double k) { wide = (float) k; return this; }
        public Of edge(double k) { edge = (float) k; return this; }
        public Of tipped(double tumble, double roll) { this.tumble = (float) tumble; this.roll = (float) roll; return this; }
        public Of halo(float[] colour, float[] deep, double k) { halo = colour; this.deep = deep; lit = (float) k; return this; }
        public Of ghost() { ghost = true; return this; }
    }

    private PaperFigure() {}

    /** Draws one from {@code camera}. {@code day} is 1 at noon: the colour round them is darker then, or a bright sky takes it. */
    public static void draw(Of o, Vec3 camera, float day, PoseStack pose, MultiBufferSource buffers) {
        double near = Math.abs(o.at.y + .9 - camera.y) < 1.4 ? Math.hypot(o.at.x - camera.x, o.at.z - camera.z) : 9;
        // One of your own coming home to your own eyes is shut before it reaches them: a face that near is all you would see.
        float room = o.who == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson() ? (float) Mth.clamp((near - .75) / .9, 0, 1) : 1;
        if (o.wide * room <= .02F || o.whole <= .01F) return;
        boolean narrow = o.who.getSkin().model() == PlayerSkin.Model.SLIM;
        PlayerModel<AbstractClientPlayer> m = SelfFigure.ready(o.who);
        ((LeaningModel) m).heroes$lean(null);
        o.posing.accept(m);
        pose.pushPose();
        pose.translate(o.at.x - camera.x, o.at.y - camera.y, o.at.z - camera.z);
        if (o.tumble != 0 || o.roll != 0) RedshiftRunPose.lean(pose, o.tumble, o.roll, o.yaw);
        pose.mulPose(Axis.YP.rotationDegrees(180 - o.yaw));
        pose.scale(-.9375F * o.wide * room, -.9375F, .9375F * o.whole);
        pose.translate(0, -1.501F, 0);
        if (!o.ghost) {
            if (!o.bare) Likeness.drawIn(m, narrow, Likeness.gear(o.who), pose, buffers, o.light);
            ResourceLocation skin = o.who.getSkin().texture();
            m.renderToBuffer(pose, buffers.getBuffer(o.bare ? RenderType.entityCutoutNoCull(skin) : RenderType.entityTranslucent(skin)), o.light, OverlayTexture.NO_OVERLAY, -1);
        }
        SelfFigure.bare(m);
        float cut = .6F * o.edge;
        if (o.edge > .02F && !o.ghost) {
            SelfFigure.grow(m, cut);
            m.renderToBuffer(pose, new Cut(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE))), o.light, OverlayTexture.NO_OVERLAY, CREAM);
        }
        // Right beside your eyes the light round them would be all you saw: only the cut edge goes by.
        float lit = Math.min(1, o.lit) * (float) Mth.clamp((near - .8) / .8, 0, 1);
        if (o.halo != null && lit > .01F) {
            // (Its body, then its light: light alone is nothing at noon.)
            SelfFigure.grow(m, cut + .55F);
            m.renderToBuffer(pose, new Cut(buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, packed(o.halo, o.deep, .35F * day, .8F * lit));
            SelfFigure.grow(m, cut + 1.1F);
            m.renderToBuffer(pose, new Cut(buffers.getBuffer(RenderType.eyes(WHITE))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, dim(o.halo, .32F * lit));
        }
        SelfFigure.grow(m, 0);
        pose.popPose();
        if (!o.ghost && o.whole > .2F) {
            BlockHitResult under = o.who.level().clip(new ClipContext(o.at.add(0, .3, 0), o.at.add(0, -SHADOWS, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, o.who));
            if (under.getType() != HitResult.Type.MISS) shadow(o.who.level(), under.getLocation(), new Vec3(0, 0, .5), .5, .5F * Math.min(1, o.whole * o.wide) * (float) (1 - Math.max(0, o.at.y - under.getLocation().y) / SHADOWS), camera, pose, buffers);
        }
    }
    /** A soft shadow on the ground, {@code along} from its middle to its end and {@code across} to its side: the game draws one for a body, and these have none. */
    public static void shadow(Level level, Vec3 at, Vec3 along, double across, float strength, Vec3 camera, PoseStack pose, MultiBufferSource buffers) {
        float a = strength * LightTexture.getBrightness(level.dimensionType(), level.getMaxLocalRawBrightness(BlockPos.containing(at.add(0, .2, 0))));
        if (a <= .01F || !Minecraft.getInstance().options.entityShadows().get()) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityShadow(SHADOW));
        Vec3 side = new Vec3(along.z, 0, -along.x).normalize().scale(across), mid = at.subtract(camera).add(0, .016, 0);
        for (int i = 0; i < 4; i++) {
            int u = i == 0 || i == 1 ? -1 : 1, v = i == 1 || i == 2 ? 1 : -1;
            Vec3 p = mid.add(side.scale(u)).add(along.scale(v));
            out.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z).setColor(1, 1, 1, Math.min(1, a)).setUv(.5F + u * .5F, .5F + v * .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
        }
    }

    private static int packed(float[] c, float[] d, float k, float alpha) {
        return (int) (255 * Mth.clamp(alpha, 0, 1)) << 24 | (int) (255 * Mth.lerp(k, c[0], d[0])) << 16 | (int) (255 * Mth.lerp(k, c[1], d[1])) << 8 | (int) (255 * Mth.lerp(k, c[2], d[2]));
    }
    private static int dim(float[] c, float k) { return 0xFF000000 | (int) (255 * c[0] * k) << 16 | (int) (255 * c[1] * k) << 8 | (int) (255 * c[2] * k); }

    /**
     * Of a body a little larger than the one it goes round, keeps only the faces turned away from the eye, the other way
     * round: hidden behind that body everywhere but at its outline, where they are the edge it was cut out with. It works on
     * the corners as they come, so it needs no render state of its own and any type can be drawn through it.
     */
    private static final class Cut implements VertexConsumer {
        private final VertexConsumer into;
        private final float[] x = new float[4], y = new float[4], z = new float[4], u = new float[4], v = new float[4];
        private int n;
        private int colour, overlay, light;

        Cut(VertexConsumer into) { this.into = into; }

        @Override public void addVertex(float px, float py, float pz, int colour, float pu, float pv, int overlay, int light, float nx, float ny, float nz) {
            x[n] = px; y[n] = py; z[n] = pz; u[n] = pu; v[n] = pv;
            this.colour = colour; this.overlay = overlay; this.light = light;
            if (++n < 4) return;
            n = 0;
            float ax = x[1] - x[0], ay = y[1] - y[0], az = z[1] - z[0], bx = x[2] - x[0], by = y[2] - y[0], bz = z[2] - z[0];
            float ox = ay * bz - az * by, oy = az * bx - ax * bz, oz = ax * by - ay * bx;
            if (ox * x[0] + oy * y[0] + oz * z[0] <= 0) return;
            for (int i = 3; i >= 0; i--) into.addVertex(x[i], y[i], z[i], colour, u[i], v[i], overlay, light, 0, 1, 0);
        }
        // Models only ever send whole vertices, above.
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
