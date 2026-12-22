package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.render.FlareSkyRenderer;
import com.jayptucker.heroesevolved.render.PoseBracket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The volume's title, once you have struck the new world (its clock is {@link LandfallClient}'s, its numbers {@link
 * VolumeGeometry}'s): the lens looks straight down on bare ground and goes slowly forward onto lettering that lies flat on it,
 * white with a soft shadow, as if painted there; it never stops, but goes on, up the screen, over you lying sprawled in
 * your crater and past you, and looks up at the flaring sun ({@code render/FlareSkyRenderer}, on a sky of the
 * film's own hour), the chapter's title hanging before it in the same letters.
 *
 * <p>The lettering is laid over the real tops of the blocks (and down the steps between them), each corner taking the part
 * of the picture the lens sees there from squarely over it ({@link VolumeGeometry#uv}), so it follows the land and still
 * reads true as it passes under. Which way is forward is chosen once, for the most level, open ground to letter that isn't far off the sun's way. Only
 * you see it.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class VolumeTitle {
    private static final ResourceLocation LETTERS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/volume_two.png"),
            CHAPTER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/chapter_one.png");
    /** How far off the chapter's title is drawn (nothing hides it, so only its size on screen counts). */
    private static final float SKY = 40;
    /** Ways round tried for the one to face, how often the land under the lettering is looked at again, and how far over it it lies. */
    private static final int WAYS = 16, AGAIN = 10;
    private static final double OVER = .02;
    /** How far toward the lens it is drawn, so grass and flowers standing on that land don't cut into the letters. */
    private static final double CLEAR = 2.2;

    /** The ground they struck, the way up the screen, and the height the lens keeps; null when there is no title. */
    private static @Nullable Vec3 at;
    private static float yaw;
    private static double high;
    /** Where the sun stands on the film's sky, and the hour that puts it there. */
    private static Vec3 sun = new Vec3(0, 1, 0);
    private static int hour;
    /** The world's own time of day (and when it was that) and rain, put back after. */
    private static long day, dayAt;
    private static float wet, thunder;
    private static long laid;
    /** The lettering on the land: x, y, z from {@link #at}, u, v for each corner, four a face. */
    private static float[] mesh = new float[0];

    private VolumeTitle() {}

    /** The title begins over the ground struck at {@code struck}. */
    static void begin(Vec3 struck) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        at = struck;
        double best = Double.MAX_VALUE;
        Vec3 east = FlareSkyRenderer.sunAt(VolumeGeometry.EAST), west = FlareSkyRenderer.sunAt(VolumeGeometry.WEST);
        for (int i = 0; i < WAYS; i++) {
            float way = i * 360F / WAYS;
            float turnEast = Math.abs(Mth.wrapDegrees(bearing(east) - way)), turnWest = Math.abs(Mth.wrapDegrees(bearing(west) - way)), turn = Math.min(turnEast, turnWest);
            // It turns to the sun as it looks up: a quarter turn at most, and less is better.
            double rough = rough(mc.level, struck, way) + turn * turn / 4000 + (turn > 60 ? 100 : 0);
            if (rough < best) {
                best = rough;
                yaw = way;
                hour = turnEast < turnWest ? VolumeGeometry.EAST : VolumeGeometry.WEST;
                sun = turnEast < turnWest ? east : west;
            }
        }
        day = mc.level.getDayTime();
        dayAt = mc.level.getGameTime();
        wet = mc.level.getRainLevel(1);
        thunder = mc.level.getThunderLevel(1);
        sky();
        // Over whatever stands in sight of it.
        high = struck.y + VolumeGeometry.UP;
        for (double along = -VolumeGeometry.START - 7; along <= 14; along++) for (double across = -9; across <= 9; across++) {
            Vec3 p = place(struck, yaw, along, across);
            high = Math.max(high, top(mc.level, Mth.floor(p.x), Mth.floor(p.z)) + 5);
        }
        laid = -1000;
        lay(mc.level);
        // No cloud before the sun: its light has torn them.
        Vec3 from = place(struck, yaw, -VolumeGeometry.TO, 0);
        from = new Vec3(from.x, high, from.z);
        com.jayptucker.heroesevolved.client.sky.ClientCloudHoles.local(from.add(sun.scale(20)), from.add(sun.scale(900)), 96, 100, 1, VolumeGeometry.TITLE * 3, false);
        HeroesEvolved.LOGGER.info("The volume's title at {} {} {}, facing {}, the sun at {} {} up (roughness {})", Mth.floor(struck.x), Mth.floor(struck.y), Mth.floor(struck.z), yaw, Math.round(bearing(sun)), Math.round(height()), Math.round(best * 10) / 10.0);
    }

    static void end() {
        if (at == null) return;
        at = null;
        mesh = new float[0];
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        level.getLevelData().setDayTime(day + level.getGameTime() - dayAt);
        level.setRainLevel(wet);
        level.setThunderLevel(thunder);
    }

    private static float bearing(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }

    /** How high the sun stands, in degrees. */
    private static float height() { return (float) Math.toDegrees(Math.asin(Mth.clamp(sun.y, -1, 1))); }

    /** The film's own sky: its hour, and dry. What the server says of either meanwhile is kept for after. */
    private static void sky() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getDayTime(), held = day - Math.floorMod(day, 24000L) + hour;
        // The clock runs on by itself a tick at a time; anything else is the server's word.
        if (Math.abs(now - held) > 40) { day = now; dayAt = level.getGameTime(); held = day - Math.floorMod(day, 24000L) + hour; }
        level.getLevelData().setDayTime(held);
        if (level.getRainLevel(1) > 0) { wet = level.getRainLevel(1); level.setRainLevel(0); }
        if (level.getThunderLevel(1) > 0) { thunder = level.getThunderLevel(1); level.setThunderLevel(0); }
    }

    /** Every frame, after the server's words are read and before anything is drawn. */
    @SubscribeEvent public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) { if (on()) sky(); }

    /** How far along the flare the title's sun shows is, or -1 with no title up ({@link LandfallClient#flare}, for the sky). */
    public static float flare(float partial) {
        float t = t(partial);
        return t < 0 ? -1 : VolumeGeometry.flare(t);
    }

    /** Ticks into the title, or -1 when it isn't up. */
    public static float t(float partial) { return at == null ? -1 : LandfallClient.title(partial); }

    /** Whether the title is on screen. */
    public static boolean on() { return t(0) >= 0; }

    /** The land under the lettering, looked at again now and then: rubble still coming down lands on it. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null || mc.player == null) return;
        if (mc.level.getGameTime() - laid >= AGAIN) lay(mc.level);
        lie(mc.player);
    }

    /** The face looking straight up from the body. */
    private static void lie(LocalPlayer p) {
        p.yRotO = p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = p.getYRot();
        p.setXRot(0);
        p.xRotO = 0;
    }

    /**
     * The body, turned to lie with its head up the screen and a little off true, its middle where they struck. A sleeping
     * player with no bed is drawn with the head to the west whatever way they face ({@code getBedOrientation} says UP,
     * which vanilla reads as no turn at all), so its own render is turned.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void turn(RenderPlayerEvent.Pre event) {
        if (!sprawled(event.getEntity())) return;
        var pose = event.getPoseStack();
        PoseBracket.open(pose, event.getEntity(), PoseBracket.Kind.PLAYER);
        pose.mulPose(Axis.YP.rotationDegrees(90 - yaw + 13));
        pose.translate(.95, 0, 0);
    }

    @SubscribeEvent public static void turned(RenderPlayerEvent.Post event) { PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER); }

    /** The ground they struck, while the title is on it; else null. */
    public static @Nullable Vec3 ground() { return on() ? at : null; }

    /** Whether this body is the one lying in the shot: {@code PowerArmPoses} throws its limbs out. */
    public static boolean sprawled(Player p) { return at != null && p == Minecraft.getInstance().player && on(); }

    /** The lens, or null when the title isn't up. */
    static @Nullable TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        if (t < 0) return null;
        Vec3 over = at.add(VolumeGeometry.forward(yaw).scale(-VolumeGeometry.away(t, Math.max(1, (high - at.y) / VolumeGeometry.UP))));
        // Looking up, it turns to the sun.
        float up = VolumeGeometry.up(t);
        return new TempestCamera.Shot(new Vec3(over.x, high, over.z), yaw + Mth.wrapDegrees(bearing(sun) - yaw) * up, Mth.lerp(up, 90, VolumeGeometry.SUN_OVER - height()));
    }

    /** One lens for everyone: the lettering must fit the screen whatever their own field of view. */
    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && on()) event.setFOV(VolumeGeometry.LENS);
    }

    // ------------------------------------------------------------------
    // The land it lies on
    // ------------------------------------------------------------------

    private static Vec3 place(Vec3 from, float way, double along, double across) {
        Vec3 f = VolumeGeometry.forward(way);
        return from.add(f.x * along - f.z * across, 0, f.z * along + f.x * across);
    }

    /** How badly the land {@code way} from {@code from} would take the lettering: steps, trees, snow, water. */
    private static double rough(ClientLevel level, Vec3 from, float way) {
        double rough = 0;
        int n = 0;
        for (double along = -VolumeGeometry.SHORT - VolumeGeometry.HEIGHT / 2 - 1; along <= -VolumeGeometry.SHORT + VolumeGeometry.HEIGHT / 2 + 1; along++)
            for (double across = -VolumeGeometry.WIDTH / 2 - 1; across <= VolumeGeometry.WIDTH / 2 + 1; across++, n++) {
                Vec3 p = place(from, way, along, across);
                int x = Mth.floor(p.x), z = Mth.floor(p.z);
                double top = top(level, x, z);
                rough += Math.min(8, Math.abs(top - from.y));
                BlockState s = level.getBlockState(BlockPos.containing(x, top - .01, z));
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) rough += 6;
                // White letters are lost on snow.
                else if (s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.getOptionalValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY).orElse(false)) rough += 3;
                else if (!s.getFluidState().isEmpty()) rough += 1.5;
            }
        // And the bare ground it opens on: nothing standing on it, whatever way it slopes.
        double bare = 0;
        int m = 0;
        for (double along = -VolumeGeometry.START - VolumeGeometry.seen(); along < -VolumeGeometry.SHORT - VolumeGeometry.HEIGHT / 2 - 1; along++)
            for (double across = -9; across <= 9; across += 1.5, m++) {
                Vec3 p = place(from, way, along, across);
                int x = Mth.floor(p.x), z = Mth.floor(p.z);
                double top = top(level, x, z);
                BlockState s = level.getBlockState(BlockPos.containing(x, top - .01, z));
                bare += Math.min(8, Math.abs(top - from.y)) * .3 + (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) ? 6 : s.getFluidState().isEmpty() ? 0 : 3);
            }
        return rough / n + bare / Math.max(1, m) * .7;
    }

    /** How high the top of what the lens sees at a column is: a block, a tree's leaves, water, or the snow on it. */
    private static double top(ClientLevel level, int x, int z) {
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
    private static void lay(ClientLevel level) {
        laid = level.getGameTime();
        Vec3 held = place(at, yaw, -VolumeGeometry.FROM, 0), eye = new Vec3(held.x, high, held.z), middle = place(at, yaw, -VolumeGeometry.SHORT, 0);
        int reach = Mth.ceil(Math.hypot(VolumeGeometry.WIDTH, VolumeGeometry.HEIGHT) / 2 * 1.6), side = reach * 2 + 3;
        int fromX = Mth.floor(middle.x) - reach - 1, fromZ = Mth.floor(middle.z) - reach - 1;
        double[] tops = new double[side * side];
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) tops[i * side + j] = top(level, fromX + i, fromZ + j);
        Sheet out = new Sheet(eye, tops, fromX, fromZ, side);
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
    private static final class Sheet {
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
                uv[i] = VolumeGeometry.uv(at, yaw, eye, p[i][0], p[i][1], p[i][2]);
                u0 = Math.min(u0, uv[i][0]); u1 = Math.max(u1, uv[i][0]);
                v0 = Math.min(v0, uv[i][1]); v1 = Math.max(v1, uv[i][1]);
            }
            if (u1 <= 0 || u0 >= 1 || v1 <= 0 || v0 >= 1) return;
            if (n + 20 > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
            for (int i = 0; i < 4; i++) {
                v[n++] = (float) (p[i][0] - at.x); v[n++] = (float) (p[i][1] - at.y); v[n++] = (float) (p[i][2] - at.z);
                v[n++] = uv[i][0]; v[n++] = uv[i][1];
            }
        }

        float[] done() { return java.util.Arrays.copyOf(v, n); }
    }

    /** The chapter's title, flat in the sky before the sun: over the finished picture, so no cloud or shader pack dims it. */
    @SubscribeEvent public static void chapter(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !on() || t(0) < VolumeGeometry.LOOK) return;
        float way = bearing(sun);
        Vec3 ahead = Vec3.directionFromRotation(VolumeGeometry.SUN_OVER + VolumeGeometry.LETTERS_UNDER - height(), way), f = VolumeGeometry.forward(way), right = new Vec3(-f.z, 0, f.x), up = right.cross(ahead);
        double wide = VolumeGeometry.WIDTH / VolumeGeometry.UP / 2, tall = VolumeGeometry.HEIGHT / VolumeGeometry.UP / 2;
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, CHAPTER);
        try {
            var out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int[] c : new int[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                Vec3 p = ahead.add(right.scale((c[0] * 2 - 1) * wide)).add(up.scale((1 - c[1] * 2) * tall)).scale(SKY);
                out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(c[0], c[1]);
            }
            BufferUploader.drawWithShader(out.buildOrThrow());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /** After everything see-through is drawn (water it may lie on), into the picture everything else goes into. */
    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mesh.length == 0 || !on()) return;
        Vec3 from = at.subtract(event.getCamera().getPosition());
        // Drawn smaller and as much nearer: the same picture, over what stands on the land.
        float near = (float) (1 - CLEAR / Math.max(CLEAR * 2, high - at.y));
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
        RenderSystem.setShaderTexture(0, LETTERS);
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
}
