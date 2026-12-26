package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * A scene that leaves the world: black space over everything the world drew, with its own lens, the camera never leaving
 * the player (the drift in space, {@link DriftArt}); and what its bodies are made of: globes coloured point by point, and
 * noise that doesn't alias on them.
 */
final class SpaceStage {
    private static final Canvas CANVAS = new Canvas();

    private SpaceStage() {}

    /**
     * {@code set} drawn as a stage of its own over the whole frame, on black, from {@code eye} on it with a lens
     * {@code lens} degrees high, turned as the game's camera is (so the scene gives its turn as a
     * {@code TempestCamera.Shot}). Any real blocks on it are lit by {@code light} (packed). Call it at AFTER_LEVEL.
     */
    static void stage(RenderLevelStageEvent event, Vec3 eye, float lens, float t, int light, java.util.function.Consumer<Canvas> set) { stage(event, eye, lens, 0, t, light, set, null); }

    /** The same, with real bodies on it: {@code bodies} draws them once its solid shapes and blocks are down, from an eye at zero. */
    static void stage(RenderLevelStageEvent event, Vec3 eye, float lens, float t, int light, java.util.function.Consumer<Canvas> set, @org.jetbrains.annotations.Nullable java.util.function.IntConsumer bodies) { stage(event, eye, lens, 0, t, light, set, bodies); }

    /** The same, with the lens turned about the way it looks by {@code roll}, in radians: there is no up in space but what a shot says is. */
    static void stage(RenderLevelStageEvent event, Vec3 eye, float lens, float roll, float t, int light, java.util.function.Consumer<Canvas> set, @org.jetbrains.annotations.Nullable java.util.function.IntConsumer bodies) {
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Canvas c = CANVAS;
        c.cx = eye.x; c.cy = eye.y; c.cz = eye.z;
        c.partial = partial;
        c.level = mc.level;
        c.daylight = 1;
        c.effectTime = t;
        c.lag = 0;
        // Its own lens: the world's is as deep as the render distance (two chunks see 128 blocks), the stage reaches
        // thousands, and no bobbing or hurt tilt belongs in a film.
        Matrix4f world = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        Matrix4f proj = event.getProjectionMatrix();
        float fovy = (float) Math.toRadians(lens), aspect = proj.m11() / proj.m00();
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective(fovy, aspect, .5F, 6000F), VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.set(new Matrix4f().rotateZ(roll).mul(event.getModelViewMatrix()));
        RenderSystem.applyModelViewMatrix();
        // No fog in space. A shader pack has finished its picture by now, so the shader it has us use is vanilla's own
        // lightning again, which fades with the world's fog.
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
        try {
            // Space over everything the world drew. A shader pack's last pass leaves depth writing off, and a clear obeys
            // that: the world's depth stayed, and hid all of the scene but the dust before your eyes.
            RenderSystem.depthMask(true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            pass(c, Canvas.Pass.SOLID, set);
            if (!c.blocks.isEmpty()) {
                SetPieceClient.blocks(c, new com.mojang.blaze3d.vertex.PoseStack(), light);
            }
            if (bodies != null) bodies.accept(light);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            pass(c, Canvas.Pass.SOFT, set);
            // Light worked out pixel by pixel, as in the world. Its looks are made for things a few blocks across, so a stage that wants them is built that small.
            Radiance.flush(c);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            pass(c, Canvas.Pass.GLOW, set);
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("A stage in space failed to draw", broken);
        } finally {
            c.effectTime = Double.NaN;
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(world, sorting);
        }
    }

    private static void pass(Canvas c, Canvas.Pass pass, java.util.function.Consumer<Canvas> set) {
        c.pass = pass;
        c.out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            set.accept(c);
        } finally {
            MeshData mesh = c.out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
            c.out = null;
        }
    }

    /** A colour (and alpha) for each point of a globe, from its outward normal. */
    interface Skin { void at(float nx, float ny, float nz, float[] into); }

    private static final float[] SA = new float[4], SB = new float[4], SC = new float[4], SD = new float[4];

    /**
     * A sphere whose every point takes its own colour from {@code skin}. {@code thin} is how much is taken off it along each
     * axis of the world (each point moves {@code -thin * (point . thin)}), for one far off the middle of a wide lens, which
     * would stretch it into an egg: the way to the side, as long as the root of the share taken; {@link Vec3#ZERO} for none.
     */
    static void globe(Canvas c, Vec3 at, float radius, Vec3 thin, int rows, int cols, Skin skin) {
        for (int i = 0; i < rows; i++) {
            float p0 = PI * i / rows, p1 = PI * (i + 1) / rows;
            for (int j = 0; j < cols; j++) {
                float t0 = TWO_PI * j / cols, t1 = TWO_PI * (j + 1) / cols;
                float ax = sin(p0) * cos(t0), ay = cos(p0), az = sin(p0) * sin(t0);
                float bx = sin(p0) * cos(t1), by = ay, bz = sin(p0) * sin(t1);
                float cx = sin(p1) * cos(t1), cy = cos(p1), cz = sin(p1) * sin(t1);
                float dx = sin(p1) * cos(t0), dy = cy, dz = sin(p1) * sin(t0);
                skin.at(ax, ay, az, SA); skin.at(bx, by, bz, SB); skin.at(cx, cy, cz, SC); skin.at(dx, dy, dz, SD);
                vertex(c, at, radius, thin, ax, ay, az, SA); vertex(c, at, radius, thin, bx, by, bz, SB); vertex(c, at, radius, thin, cx, cy, cz, SC);
                vertex(c, at, radius, thin, ax, ay, az, SA); vertex(c, at, radius, thin, cx, cy, cz, SC); vertex(c, at, radius, thin, dx, dy, dz, SD);
            }
        }
    }

    private static void vertex(Canvas c, Vec3 at, float r, Vec3 thin, float nx, float ny, float nz, float[] col) {
        double off = nx * thin.x + ny * thin.y + nz * thin.z;
        c.v(at.x + (nx - thin.x * off) * r, at.y + (ny - thin.y * off) * r, at.z + (nz - thin.z * off) * r, col[0], col[1], col[2], col[3]);
    }

    /** Smooth value noise in 0..1: the sun's cells, Earth's land, clouds and cities. */
    static float noise(float x, float y, float z) {
        int ix = Mth.floor(x), iy = Mth.floor(y), iz = Mth.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
        float x00 = Mth.lerp(fx, lattice(ix, iy, iz), lattice(ix + 1, iy, iz)), x10 = Mth.lerp(fx, lattice(ix, iy + 1, iz), lattice(ix + 1, iy + 1, iz));
        float x01 = Mth.lerp(fx, lattice(ix, iy, iz + 1), lattice(ix + 1, iy, iz + 1)), x11 = Mth.lerp(fx, lattice(ix, iy + 1, iz + 1), lattice(ix + 1, iy + 1, iz + 1));
        return Mth.lerp(fz, Mth.lerp(fy, x00, x10), Mth.lerp(fy, x01, x11));
    }

    /** {@link #noise} in octaves, each twice as fine and half as strong. */
    static float fbm(float x, float y, float z, int octaves) {
        float sum = 0, amp = 1, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y, z);
            norm += amp;
            x = x * 2.03F + 17; y = y * 2.03F - 5; z = z * 2.03F + 9;
            amp *= .5F;
        }
        return sum / norm;
    }

    private static float lattice(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }
}
