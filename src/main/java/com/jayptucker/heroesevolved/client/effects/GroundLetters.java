package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.Warmup;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * A film's titles in the world ({@code tools/generate-volume-title.py} draws them): lettering that lies on the land as if
 * painted there, and a title that {@link #hang hangs} before the lens. The volumes' titles are these: the second's over your
 * crater in the new world ({@code client/newworld/VolumeTitle}), the first's on the End's island ({@code client/hole/ChapterTitle}).
 *
 * <p>The lettering is laid over the real tops of the blocks (and down the steps between them), each corner taking the part
 * of the picture the lens sees there from squarely over it ({@link VolumeGeometry#lettered}), so it follows the land and
 * still reads true as it passes under.</p>
 */
public final class GroundLetters {
    /** How often the land under it is looked at again, and how far over it it lies. */
    private static final int AGAIN = 10;
    private static final double OVER = .02;
    /** How far toward the lens it is drawn, so grass and flowers standing on that land don't cut into the letters. */
    private static final double CLEAR = 2.2;

    private final ResourceLocation picture;
    private final Vec3 middle, eye;
    private final float yaw;
    private final boolean even;
    /** Drawn this much nearer the lens than it lies ({@link #CLEAR}). */
    private final double clear;
    private long laid;
    /** The lettering on the land: x, y, z from {@link #middle}, u, v for each corner, four a face. */
    private float[] mesh = new float[0];

    /** @param middle where its middle lies, {@code yaw} the way up it, {@code eye} where the lens is squarely over it */
    public GroundLetters(ClientLevel level, ResourceLocation picture, Vec3 middle, float yaw, Vec3 eye) { this(level, picture, middle, yaw, eye, false); }

    /**
     * @param even laid level over the highest ground under it, not down over each step. On bare ground nothing gives that away
     *             from above, and a letter across a step is whole from the first sight of it, not only from squarely over it.
     */
    public GroundLetters(ClientLevel level, ResourceLocation picture, Vec3 middle, float yaw, Vec3 eye, boolean even) {
        this.even = even;
        this.picture = picture;
        this.middle = middle;
        this.yaw = yaw;
        this.eye = eye;
        Warmup.picture(picture);
        clear = CLEAR;
        lay(level);
    }

    /**
     * Lettering on a bare floor: one flat sheet at {@code middle}'s own height, {@code size} times as big. It asks nothing of the
     * land under it (indoors its highest block is the roof), and lies under whoever stands on it.
     */
    public static GroundLetters flat(ResourceLocation picture, Vec3 middle, float yaw, double size) { return new GroundLetters(picture, middle, yaw, size); }

    private GroundLetters(ResourceLocation picture, Vec3 middle, float yaw, double size) {
        this.picture = picture;
        this.middle = middle;
        this.yaw = yaw;
        eye = middle.add(0, VolumeGeometry.UP * size, 0);
        Warmup.picture(picture);
        even = true;
        clear = .12;
        laid = Long.MAX_VALUE;
        Vec3 up = VolumeGeometry.forward(yaw).scale(VolumeGeometry.HEIGHT * size), right = VolumeGeometry.forward(yaw + 90).scale(VolumeGeometry.WIDTH * size);
        mesh = new float[20];
        int n = 0;
        for (int[] c : new int[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
            Vec3 p = right.scale(c[0] - .5).add(up.scale(.5 - c[1]));
            mesh[n++] = (float) p.x; mesh[n++] = (float) OVER; mesh[n++] = (float) p.z; mesh[n++] = c[0]; mesh[n++] = c[1];
        }
    }

    /** The land under it, looked at again now and then: what lies there changes. */
    public void tick(ClientLevel level) { if (laid != Long.MAX_VALUE && level.getGameTime() - laid >= AGAIN) lay(level); }

    /** How high the top of what the lens sees at a column is: a block, a tree's leaves, water, or the snow on it. */
    public static double top(ClientLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos on = new BlockPos(x, y, z);
        BlockState over = level.getBlockState(on);
        if (over.getBlock() instanceof SnowLayerBlock) return y + over.getShape(level, on).max(net.minecraft.core.Direction.Axis.Y);
        BlockPos under = on.below();
        BlockState s = level.getBlockState(under);
        if (!s.getFluidState().isEmpty()) return y - 1 + Math.max(s.getFluidState().getHeight(level, under), 0);
        var shape = s.getShape(level, under);
        return shape.isEmpty() ? y : y - 1 + Math.min(1, shape.max(net.minecraft.core.Direction.Axis.Y));
    }

    /** Lays the lettering over the land: the top of every column it reaches, and the sides of the steps between them. */
    private void lay(ClientLevel level) {
        laid = level.getGameTime();
        int reach = Mth.ceil(Math.hypot(VolumeGeometry.WIDTH, VolumeGeometry.HEIGHT) / 2 * 1.6), side = reach * 2 + 3;
        int fromX = Mth.floor(middle.x) - reach - 1, fromZ = Mth.floor(middle.z) - reach - 1;
        double[] tops = new double[side * side];
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) tops[i * side + j] = top(level, fromX + i, fromZ + j);
        Sheet out = new Sheet(eye, tops, fromX, fromZ, side);
        if (even) {
            // (What stands well over it, a tower's foot, isn't its ground: it goes behind that.)
            double y = -1.0E9;
            for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
                float[] uv = VolumeGeometry.lettered(middle, yaw, eye, fromX + i + .5, middle.y, fromZ + j + .5);
                if (uv[0] > 0 && uv[0] < 1 && uv[1] > 0 && uv[1] < 1 && tops[i * side + j] < middle.y + 3) y = Math.max(y, tops[i * side + j]);
            }
            y = (y < middle.y - 8 ? middle.y : y) + OVER;
            for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
                double x = fromX + i, z = fromZ + j;
                out.face(new double[][]{{x, y, z}, {x, y, z + 1}, {x + 1, y, z + 1}, {x + 1, y, z}});
            }
            mesh = out.done();
            return;
        }
        for (int i = 1; i < side - 1; i++) for (int j = 1; j < side - 1; j++) {
            double x = fromX + i, z = fromZ + j, y = tops[i * side + j];
            out.lay(new double[][]{{x, y + OVER, z}, {x, y + OVER, z + 1}, {x + 1, y + OVER, z + 1}, {x + 1, y + OVER, z}});
            // Down each side that faces the lens to the next column, a block at a time (the picture bends along a line of sight).
            if (eye.x < x) down(out, y, tops[(i - 1) * side + j], x, z, x, z + 1, -OVER, 0);
            if (eye.x > x + 1) down(out, y, tops[(i + 1) * side + j], x + 1, z, x + 1, z + 1, OVER, 0);
            if (eye.z < z) down(out, y, tops[i * side + j - 1], x, z, x + 1, z, 0, -OVER);
            if (eye.z > z + 1) down(out, y, tops[i * side + j + 1], x, z + 1, x + 1, z + 1, 0, OVER);
        }
        mesh = out.done();
    }

    /** One side of a step, {@code dx, dz} out from it: from the very edge of its top, or a hairline of land showed through the letters there. */
    private static void down(Sheet out, double from, double to, double x0, double z0, double x1, double z1, double dx, double dz) {
        double ax = 0, az = 0;
        for (double y = from; y > to + .01; y -= 1, ax = dx, az = dz) {
            double low = Math.max(to, y - 1), lift = y == from ? OVER : 0;
            out.lay(new double[][]{{x0 + ax, y + lift, z0 + az}, {x1 + ax, y + lift, z1 + az}, {x1 + dx, low, z1 + dz}, {x0 + dx, low, z0 + dz}});
        }
    }

    /**
     * Faces being gathered; those the lettering doesn't reach are left out, and whatever the land hides from squarely over it:
     * a line of sight goes on through a step, and the ground behind it was lettered a second time, seen as the camera came up.
     */
    private final class Sheet {
        /**
         * A face half hidden is halved this many times along the edge of what is hidden (to a sixty-fourth of a block). An
         * eighth was too coarse: a strip that wide, hidden from over it, showed as a second line of white under the step.
         */
        private static final int FINE = 6;
        private final Vec3 eye;
        private final double[] tops;
        private final int fromX, fromZ, side;
        private double highest = -1.0E9;
        private float[] v = new float[20 * 256];
        private int n;

        Sheet(Vec3 eye, double[] tops, int fromX, int fromZ, int side) {
            this.eye = eye;
            this.tops = tops;
            this.fromX = fromX;
            this.fromZ = fromZ;
            this.side = side;
            for (double top : tops) highest = Math.max(highest, top);
        }

        /** One face, or the parts of it in sight. */
        void lay(double[][] p) { lay(p, FINE); }

        private void lay(double[][] p, int finer) {
            double[] middle = between(p, .5, .5);
            int seen = 0;
            for (double[] c : p) if (seen(c, middle)) seen++;
            boolean centre = seen(middle, middle);
            if (seen == 4 && centre) { face(p); return; }
            if (seen == 0 && !centre) return;
            if (finer == 0) { face(p); return; }   // whole, a hair over what is hidden: cut to the line, specks of land showed in the letters
            for (double a = 0; a < 1; a += .5) for (double b = 0; b < 1; b += .5)
                lay(new double[][]{between(p, a, b), between(p, a + .5, b), between(p, a + .5, b + .5), between(p, a, b + .5)}, finer - 1);
        }

        private static double[] between(double[][] p, double a, double b) {
            double[] out = new double[3];
            for (int q = 0; q < 3; q++) out[q] = Mth.lerp(b, Mth.lerp(a, p[0][q], p[1][q]), Mth.lerp(a, p[3][q], p[2][q]));
            return out;
        }

        /**
         * Whether nothing stands between {@code p} (a hair toward its face's {@code middle}) and the lens: column by column, each
         * where the line comes into it, which is where it is lowest there.
         */
        private boolean seen(double[] p, double[] middle) {
            double x = Mth.lerp(.01, p[0], middle[0]), y = Mth.lerp(.01, p[1], middle[1]), z = Mth.lerp(.01, p[2], middle[2]);
            double dx = eye.x - x, dy = eye.y - y, dz = eye.z - z;
            int i = Mth.floor(x), j = Mth.floor(z);
            double nextX = dx == 0 ? 2 : ((dx > 0 ? i + 1 : i) - x) / dx, nextZ = dz == 0 ? 2 : ((dz > 0 ? j + 1 : j) - z) / dz;
            for (double k = 0; k < 1; ) {
                double at = y + dy * k;
                if (at > highest) return true;
                int a = i - fromX, b = j - fromZ;
                if (a < 0 || b < 0 || a >= side || b >= side) return true;
                if (tops[a * side + b] > at + .005) return false;
                k = Math.min(nextX, nextZ);
                if (nextX <= nextZ) { i += dx > 0 ? 1 : -1; nextX += 1 / Math.abs(dx); }
                else { j += dz > 0 ? 1 : -1; nextZ += 1 / Math.abs(dz); }
            }
            return true;
        }

        private void face(double[][] p) {
            float[][] uv = new float[4][];
            float u0 = 9, u1 = -9, v0 = 9, v1 = -9;
            for (int i = 0; i < 4; i++) {
                if (p[i][1] > eye.y - 1) return;
                uv[i] = VolumeGeometry.lettered(middle, yaw, eye, p[i][0], p[i][1], p[i][2]);
                u0 = Math.min(u0, uv[i][0]); u1 = Math.max(u1, uv[i][0]);
                v0 = Math.min(v0, uv[i][1]); v1 = Math.max(v1, uv[i][1]);
            }
            if (u1 <= 0 || u0 >= 1 || v1 <= 0 || v0 >= 1) return;
            if (n + 20 > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
            for (int i = 0; i < 4; i++) {
                v[n++] = (float) (p[i][0] - middle.x); v[n++] = (float) (p[i][1] - middle.y); v[n++] = (float) (p[i][2] - middle.z);
                v[n++] = uv[i][0]; v[n++] = uv[i][1];
            }
        }

        float[] done() { return java.util.Arrays.copyOf(v, n); }
    }

    /**
     * After everything see-through is drawn (water it may lie on): call it at {@code AFTER_PARTICLES}, into the picture
     * everything else goes into.
     */
    public void draw(RenderLevelStageEvent event) {
        if (mesh.length == 0 || !Warmup.ready(picture)) return;
        Vec3 from = middle.subtract(event.getCamera().getPosition());
        // Drawn smaller and as much nearer: the same picture, over what stands on the land.
        float near = (float) (1 - clear / Math.max(clear * 2, eye.y - middle.y));
        var particles = event.getLevelRenderer().getParticlesTarget();
        if (particles != null) particles.bindWrite(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        float lift = EffectShaders.lift();
        RenderSystem.setShaderColor(lift, lift, lift, 1);
        // Not the coloured one, which drops whatever is fainter than a tenth: the soft shadow got a hard edge.
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, picture);
        try {
            var out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int i = 0; i < mesh.length; i += 5)
                out.addVertex((float) (from.x + mesh[i]) * near, (float) (from.y + mesh[i + 1]) * near, (float) (from.z + mesh[i + 2]) * near).setUv(mesh[i + 3], mesh[i + 4]);
            MeshData letters = out.build();
            if (letters != null) BufferUploader.drawWithShader(letters);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * A title hung in the air, its middle {@code at} from the lens, {@code right} and {@code up} half its width and height:
     * call it at {@code AFTER_LEVEL}, over the finished picture, so that nothing hides it and no cloud or shader pack dims it.
     * Name its picture as the film begins ({@link Warmup#picture}), or the first frame it shows on waits for it.
     */
    public static void hang(RenderLevelStageEvent event, ResourceLocation picture, Vec3 at, Vec3 right, Vec3 up, float alpha) {
        if (!Warmup.ready(picture)) return;
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, picture);
        try {
            var out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int[] c : new int[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                Vec3 p = at.add(right.scale(c[0] * 2 - 1)).add(up.scale(1 - c[1] * 2));
                out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(c[0], c[1]);
            }
            BufferUploader.drawWithShader(out.buildOrThrow());
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }
}
