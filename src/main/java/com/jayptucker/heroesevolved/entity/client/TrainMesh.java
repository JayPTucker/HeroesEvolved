package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry.Car;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.reborn.NineFifteenGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/**
 * The 9:14 and the rails it runs on (tools/generate-nine-fourteen.py writes the shape): iron and wood, lit by the tunnel's own lamps a corner at a time,
 * hanging where {@link TunnelGeometry#CARS} says and as far on as {@link TrainPayload} says. The light of it, still running, is the same shape in
 * nothing but light: whoever draws an effect asks for one each frame ({@link #ghost}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TrainMesh {
    private static final ResourceLocation SHAPE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "models/nine_fourteen.json"),
            SHEET = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/nine_fourteen.png");
    private static final int CORNER = 8, FULL = LightTexture.FULL_BRIGHT;
    /** How long a rail is in one piece, and how often the light on things that stand still is looked at again. */
    private static final int PIECE = 8, LOOK = 30;
    private static Map<String, float[]> parts;

    private TrainMesh() {}

    /** Where something of it is: its middle, and which way its own forward, up and right are. */
    public record Stand(Vec3 at, Vec3 forward, Vec3 up, Vec3 right) {
        /** A vehicle standing straight up on its wheels, heading {@code way} (level, a block long). */
        public static Stand level(Vec3 at, Vec3 way) { return new Stand(at, way, new Vec3(0, 1, 0), new Vec3(-way.z, 0, way.x)); }
        static Stand of(Vec3 corner, Car car, double on) {
            Vec3 o = car.point(0, 0, 0, on);
            return new Stand(corner.add(o), car.point(1, 0, 0, on).subtract(o), car.point(0, 1, 0, on).subtract(o), car.point(0, 0, 1, on).subtract(o));
        }
        public Vec3 point(double x, double y, double z) { return at.add(forward.scale(x)).add(up.scale(y)).add(right.scale(z)); }
    }
    private record Ghost(Stand stand, boolean engine, float r, float g, float b) {}
    /** Those asked for since the last frame. */
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    /** What light falls on each corner of what stands still, by what it is, and when that was looked at. */
    private static final Map<Integer, int[]> LIGHT = new HashMap<>();
    private static final Map<Integer, Long> LOOKED = new HashMap<>();
    /** How brightly each line's rails sing, and in what colour: {@link #sing}. */
    private static final float[][] SUNG = new float[2][4];

    private static float[] part(String name) {
        if (parts == null) parts = BoneMesh.load(Minecraft.getInstance().getResourceManager(), SHAPE);
        return parts.get(name);
    }

    /** One vehicle of light, this frame: {@code colour} at {@code k}. */
    public static void ghost(Stand stand, boolean engine, float[] colour, float k) { if (k > .01F && GHOSTS.size() < 32) GHOSTS.add(new Ghost(stand, engine, colour[0] * k, colour[1] * k, colour[2] * k)); }
    /** The rails of line {@code n} (0 north, 1 south) shine this frame. */
    public static void sing(int n, float[] colour, float k) { SUNG[n][0] = colour[0]; SUNG[n][1] = colour[1]; SUNG[n][2] = colour[2]; SUNG[n][3] = k; }

    /** A whole vehicle, wherever it is asked for (a film's): in the light of where it is. */
    public static void draw(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, Stand stand, boolean engine, int light, boolean lamps) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        put(pose, out, camera, stand, part(engine ? "engine" : "carriage"), null, light, 1, 1, 1);
        put(pose, out, camera, stand, part(engine ? "engine_lit" : "carriage_lit"), null, lamps ? FULL : light, lamps ? 1 : .3F, lamps ? 1 : .3F, lamps ? 1 : .32F);
    }

    private static void put(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Stand s, float[] part, int[] lights, int light, float r, float g, float b) {
        if (part == null) return;
        double ox = s.at.x - camera.x, oy = s.at.y - camera.y, oz = s.at.z - camera.z;
        float fx = (float) s.forward.x, fy = (float) s.forward.y, fz = (float) s.forward.z, ux = (float) s.up.x, uy = (float) s.up.y, uz = (float) s.up.z, rx = (float) s.right.x, ry = (float) s.right.y, rz = (float) s.right.z;
        for (int i = 0, n = 0; i < part.length; i += CORNER, n++) {
            float x = part[i] / 16, y = part[i + 1] / 16, z = part[i + 2] / 16, nx = part[i + 5], ny = part[i + 6], nz = part[i + 7];
            out.addVertex(pose, (float) (ox + x * fx + y * ux + z * rx), (float) (oy + x * fy + y * uy + z * ry), (float) (oz + x * fz + y * uz + z * rz)).setColor(r, g, b, 1).setUv(part[i + 3], part[i + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lights == null ? light : lights[n]).setNormal(pose, nx * fx + ny * ux + nz * rx, nx * fy + ny * uy + nz * ry, nx * fz + ny * uz + nz * rz);
        }
    }

    /** The light on every corner of {@code part}, a little off its face: looked at now and then, not each frame. */
    private static int[] light(ClientLevel level, int key, Stand s, float[] part) {
        long now = level.getGameTime();
        Long looked = LOOKED.get(key);
        int[] out = LIGHT.get(key);
        if (out != null && out.length == part.length / CORNER && looked != null && now - looked >= 0 && now - looked < LOOK + key % 7) return out;
        out = new int[part.length / CORNER];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Map<Long, Integer> seen = new HashMap<>();
        for (int i = 0, n = 0; i < part.length; i += CORNER, n++) {
            Vec3 p = s.point(part[i] / 16 + part[i + 5] * .45, part[i + 1] / 16 + part[i + 6] * .45, part[i + 2] / 16 + part[i + 7] * .45);
            at.set(p.x, p.y, p.z);
            out[n] = seen.computeIfAbsent(at.asLong(), k -> {
                // (Inside a wall it is dark, whatever is on the face of it: the brightest of what is round it.)
                int l = LevelRenderer.getLightColor(level, at);
                if (l != 0) return l;
                int block = 0, sky = 0;
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    int o = LevelRenderer.getLightColor(level, at.relative(d));
                    block = Math.max(block, LightTexture.block(o)); sky = Math.max(sky, LightTexture.sky(o));
                }
                return LightTexture.pack(block, sky);
            });
        }
        LIGHT.put(key, out);
        LOOKED.put(key, now);
        return out;
    }

    @SubscribeEvent static void render(RenderLevelStageEvent event) {
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (!solid && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) { GHOSTS.clear(); return; }
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack.Pose pose = event.getPoseStack().last();
        if (!solid) {
            if (GHOSTS.isEmpty()) return;
            RenderType light = RenderType.eyes(SHEET);
            VertexConsumer out = buffers.getBuffer(light);
            for (Ghost g : GHOSTS) {
                put(pose, out, camera, g.stand, part(g.engine ? "engine" : "carriage"), null, FULL, g.r, g.g, g.b);
                put(pose, out, camera, g.stand, part(g.engine ? "engine_lit" : "carriage_lit"), null, FULL, 1, 1, 1);
            }
            buffers.endBatch(light);
            GHOSTS.clear();
            return;
        }
        BlockPos origin = Sealed.origin(level, Tunnel.NAME);
        if (origin == null) { LIGHT.clear(); LOOKED.clear(); return; }
        Vec3 corner = Vec3.atLowerCornerOf(origin).subtract(MOUTH, GROUND, CZ);
        double cx = camera.x - corner.x, cy = camera.y - corner.y, cz = camera.z - corner.z;
        // From out on the land there is nothing of it to be seen but what is in the mouth.
        if (cx < MOUTH - 48 || cx > LONG + 8 || cy < -4 || cy > HIGH + 8 || Math.abs(cz - MZ) > 40) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        rails(level, event, pose, out, camera, corner, cx);
        if (cx > LINE_END - 8) wreck(level, event, pose, out, camera, corner);
        buffers.endBatch(RenderType.entityCutoutNoCull(SHEET));
        for (float[] s : SUNG) s[3] = 0;
        if (cx < MOUTH + 34) { remains(level, pose, buffers, camera, corner, event.getPartialTick().getGameTimeDeltaPartialTick(false)); buffers.endBatch(); }
        if (cx > LINE_END && TrainPayload.now().hang() == TrainPayload.Hang.HELD) {
            for (int i = 1; i < CARS.size(); i++) TrainRiders.aboard(event.getPoseStack(), buffers, camera, level, car(level, corner, i, event.getPartialTick().getGameTimeDeltaPartialTick(false)), i, TrainPayload.now().off(), true);
            buffers.endBatch();
        }
    }

    /** What is left of him: his arm, in what came out of the mouth with it, down at clear ({@code reborn/NineFifteen}). */
    private static void remains(ClientLevel level, PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, Vec3 corner, float partial) {
        float t = NineFifteenFilm.t(partial);
        if (t >= 0 ? t < NineFifteenGeometry.BOOM + 20 : TrainPayload.now().hang() != TrainPayload.Hang.ARRIVED) return;
        double[] pin = NineFifteenGeometry.PIN;
        Vec3 at = NineFifteenGeometry.at(corner, pin[0], pin[1], pin[2]);
        double down = t >= 0 ? NineFifteenGeometry.drops(t) : NineFifteenGeometry.CLEAR;
        // (It hangs from its pin along its own -y, which goes across the way in, to the south, and down; and its face is to whoever comes from outside.)
        double up = Math.cos(down), over = Math.sin(down);
        Matrix3d turn = new Matrix3d().rotateY(.14).mul(new Matrix3d(0, up, over, 0, over, -up, -1, 0, 0));
        SignalMesh.alone(pose, buffers, "board", new GuyRig.Placed(turn, at.subtract(camera).scale(16)), 1, 1, 1, 1, LevelRenderer.getLightColor(level, BlockPos.containing(at.add(-1.2, .3, .6))));
    }

    private static void rails(ClientLevel level, RenderLevelStageEvent event, PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Vec3 corner, double cx) {
        float[] rail = part("rail");
        if (rail == null) return;
        for (int[] run : RAILS) for (int x = run[0]; x < run[1]; x += PIECE) {
            double middle = Math.min(x + PIECE / 2.0, run[1] - PIECE / 2.0);
            if (Math.abs(middle - cx) > 76) continue;
            for (int line = 0; line < 2; line++) for (int side = -1; side <= 1; side += 2) {
                Vec3 at = corner.add(middle, FEET, MZ + (line == 0 ? -LINE : LINE) + side * RAIL);
                if (!event.getFrustum().isVisible(new AABB(at.x - PIECE / 2.0, at.y, at.z - .3, at.x + PIECE / 2.0, at.y + .2, at.z + .3))) continue;
                Stand stand = Stand.level(at, new Vec3(1, 0, 0));
                float k = SUNG[line][3], dull = 1 - .75F * k;
                int[] lights = light(level, 100 + x * 4 + line * 2 + (side + 1) / 2, stand, rail);
                put(pose, out, camera, stand, rail, lights, 0, dull + SUNG[line][0] * k, dull + SUNG[line][1] * k, dull + SUNG[line][2] * k);
            }
        }
    }

    private static void wreck(ClientLevel level, RenderLevelStageEvent event, PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Vec3 corner) {
        TrainPayload train = TrainPayload.now();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double on = TrainPayload.on(level.getGameTime(), partial);
        for (int i = 0; i < CARS.size(); i++) {
            Stand stand = Stand.of(corner, TunnelGeometry.car(i, train.hang(), level.getGameTime() % 24000 + partial), on);
            if (!event.getFrustum().isVisible(new AABB(stand.at, stand.at).inflate(5.5).move(0, 2, 0))) continue;
            float[] body = part(i == 0 ? "engine" : "carriage"), lit = part(i == 0 ? "engine_lit" : "carriage_lit");
            if (body == null || lit == null) return;
            boolean lamps = train.hang() == TrainPayload.Hang.HELD;
            put(pose, out, camera, stand, body, light(level, i, stand, body), 0, 1, 1, 1);
            put(pose, out, camera, stand, lit, lamps ? null : light(level, 10 + i, stand, lit), FULL, lamps ? 1 : .3F, lamps ? 1 : .3F, lamps ? 1 : .32F);
        }
    }
    /** Where vehicle {@code i} of the train is drawn now, with {@code corner} the tunnel's own. */
    public static Stand car(ClientLevel level, Vec3 corner, int i, float partial) {
        return Stand.of(corner, TunnelGeometry.car(i, TrainPayload.now().hang(), level.getGameTime() % 24000 + partial), TrainPayload.on(level.getGameTime(), partial));
    }
}
