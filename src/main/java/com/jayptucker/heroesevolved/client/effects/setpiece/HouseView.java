package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.heavyweight.HouseStore;
import com.jayptucker.heroesevolved.network.HousePayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.HeavyweightShapes.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HOUSE_LIFTS;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HOUSE_RISES;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HOUSE_SETS;

/**
 * A home on its way: built once into the game's own chunk layers while it is still being lifted ({@link OldLandView} builds
 * the old land the same way), then drawn wherever it is, over whoever carries it. The chalk round its foot, and where it
 * would go down, are drawn with everything else a Heavyweight shows ({@link #marks}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HouseView {
    /** How far over the feet of whoever carries it its floor is, and how long the drawing stays once the real one stands. */
    private static final double OVER = 2.12;
    private static final int STAYS = 2, FURNITURE = 160;

    private record Built(Map<RenderType, MeshData> meshes, List<ByteBufferBuilder> memory) {}
    /** One straight run of its outline, from its lowest corner. */
    private record Run(Vec3 a, Vec3 b) {}

    private static final class House {
        final int carrier, ground;
        final BlockPos corner;
        final long since;
        final Map<BlockPos, BlockState> cells = new HashMap<>();
        final List<BlockEntity> furniture = new ArrayList<>();
        final List<Run> outline = new ArrayList<>();
        int sx = 1, sy = 1, sz = 1;
        long up = -1, down = -1, gone = -1;
        @Nullable BlockPos spot;
        boolean fits;
        /** Where it was when it began to go down. */
        Vec3 from = Vec3.ZERO;
        @Nullable CompletableFuture<Built> building;
        @Nullable Map<RenderType, VertexBuffer> layers;

        House(HousePayload p, ClientLevel level) {
            carrier = p.carrier(); ground = p.ground(); corner = p.at(); since = level.getGameTime();
            for (int i = 0; i + 1 < p.cells().length; i += 2) {
                BlockPos at = HouseStore.unpack(p.cells()[i]);
                BlockState state = Block.stateById(p.cells()[i + 1]);
                cells.put(at, state);
                sx = Math.max(sx, at.getX() + 1); sy = Math.max(sy, at.getY() + 1); sz = Math.max(sz, at.getZ() + 1);
                if (furniture.size() < FURNITURE && state.getBlock() instanceof EntityBlock holds) try {
                    BlockEntity e = holds.newBlockEntity(corner.offset(at), state);
                    if (e != null && Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(e) != null) { e.setLevel(level); furniture.add(e); }
                } catch (RuntimeException broken) { HeroesEvolved.LOGGER.debug("A carried block draws without its own part", broken); }
            }
            runs();
        }
        /** The outside of its foot, each straight side as one stroke. */
        private void runs() {
            Set<Long> foot = new HashSet<>();
            for (BlockPos at : cells.keySet()) foot.add(BlockPos.asLong(at.getX(), 0, at.getZ()));
            for (int side = 0; side < 4; side++) {
                boolean alongX = side < 2;
                int out = side % 2 == 0 ? -1 : 1, lines = alongX ? sz : sx, long_ = alongX ? sx : sz;
                for (int line = 0; line < lines; line++) for (int i = 0, from = -1; i <= long_; i++) {
                    boolean edge = i < long_ && foot.contains(key(alongX, i, line)) && !foot.contains(key(alongX, i, line + out));
                    if (edge && from < 0) from = i;
                    if (edge || from < 0) continue;
                    double o = line + (out > 0 ? 1.12 : -.12);
                    outline.add(alongX ? new Run(new Vec3(from - .1, ground, o), new Vec3(i + .1, ground, o)) : new Run(new Vec3(o, ground, from - .1), new Vec3(o, ground, i + .1)));
                    from = -1;
                }
            }
        }
        private static long key(boolean alongX, int i, int line) { return alongX ? BlockPos.asLong(i, 0, line) : BlockPos.asLong(line, 0, i); }

        void close() {
            if (layers != null) layers.values().forEach(VertexBuffer::close);
            layers = null;
            if (building != null) building.thenAccept(b -> { b.meshes.values().forEach(MeshData::close); b.memory.forEach(ByteBufferBuilder::close); });
            building = null;
        }
        /** Its lowest corner, this frame. */
        Vec3 at(ClientLevel level, float partial) {
            Vec3 stood = Vec3.atLowerCornerOf(corner);
            if (up < 0) return stood;
            long now = level.getGameTime();
            if (down >= 0 && spot != null) {
                // Out from over the head, up a little, and down all at once.
                float k = Math.clamp((now - down + partial) / HOUSE_SETS, 0, 1), go = k * k * (3 - 2 * k), fall = k * k * k;
                Vec3 to = Vec3.atLowerCornerOf(spot);
                return new Vec3(from.x + (to.x - from.x) * go, from.y + (to.y - from.y) * fall + .9 * Math.sin(Math.PI * k) * (1 - k), from.z + (to.z - from.z) * go);
            }
            Vec3 over = over(level, partial);
            float k = Math.clamp((now - up + partial) / HOUSE_RISES, 0, 1);
            if (k >= 1) return over;
            // Straight up out of the ground first, slow to start, then across onto the hands.
            float rise = k * k * (3 - 2 * k), across = Math.clamp((k - .3F) / .7F, 0, 1);
            across = across * across * (3 - 2 * across);
            return new Vec3(stood.x + (over.x - stood.x) * across, stood.y + (over.y - stood.y) * rise, stood.z + (over.z - stood.z) * across);
        }
        private Vec3 over(ClientLevel level, float partial) {
            Entity by = level.getEntity(carrier);
            if (by == null) return from;
            Vec3 feet = by.getPosition(partial);
            double t = level.getGameTime() % 24000 + partial, sway = Math.sin(t * .11) * .03;
            return from = feet.add(-sx / 2.0 + sway, OVER + Math.sin(t * .17) * .025, -sz / 2.0 + Math.cos(t * .09) * .03);
        }
    }

    private static final Map<Integer, House> HOUSES = new HashMap<>();
    private static @Nullable ClientLevel world;

    private HouseView() {}

    public static void accept(HousePayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (world != level) clear();
        world = level;
        if (p.kind() == HousePayload.READY) {
            House was = HOUSES.remove(p.carrier());
            if (was != null) was.close();
            House h = new House(p, level);
            HOUSES.put(p.carrier(), h);
            Inside getter = new Inside(h, level);
            h.building = CompletableFuture.supplyAsync(() -> build(h, getter), Util.backgroundExecutor());
            return;
        }
        House h = HOUSES.get(p.carrier());
        if (h == null) return;
        long now = level.getGameTime();
        switch (p.kind()) {
            case HousePayload.UP -> { if (h.up < 0) h.up = now; h.down = -1; }
            case HousePayload.SPOT -> { h.spot = p.at(); h.fits = p.fits(); }
            case HousePayload.DOWN -> { h.spot = p.at(); h.fits = true; h.down = now; }
            default -> { if (h.gone < 0) h.gone = now; }
        }
    }

    /** Whether anybody's home is being lifted or carried. */
    static boolean any() { return !HOUSES.isEmpty(); }
    private static void clear() { HOUSES.values().forEach(House::close); HOUSES.clear(); }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); world = null; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { clear(); world = level; }
        if (level == null || HOUSES.isEmpty()) return;
        long now = level.getGameTime();
        HOUSES.values().removeIf(h -> {
            // Its carrier can be too far off to know of, and it with them.
            boolean over = h.gone >= 0 && now - h.gone > STAYS || h.up >= 0 && h.down < 0 && level.getEntity(h.carrier) == null || h.up < 0 && now - h.since > HOUSE_LIFTS + 60;
            if (over) h.close(); else upload(h);
            return over;
        });
    }

    private static void upload(House h) {
        if (h.building == null || !h.building.isDone()) return;
        Built built;
        try { built = h.building.join(); }
        catch (RuntimeException failed) { HeroesEvolved.LOGGER.warn("A carried house failed to build", failed); h.building = null; return; }
        h.building = null;
        try {
            h.layers = new HashMap<>();
            for (var entry : built.meshes.entrySet()) {
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(entry.getValue());
                h.layers.put(entry.getKey(), buffer);
            }
            VertexBuffer.unbind();
        } finally { built.memory.forEach(ByteBufferBuilder::close); }
    }

    private static Built build(House h, Inside getter) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create(42);
        List<ByteBufferBuilder> memory = new ArrayList<>();
        Map<RenderType, BufferBuilder> layers = new HashMap<>();
        PoseStack pose = new PoseStack();
        for (Map.Entry<BlockPos, BlockState> cell : h.cells.entrySet()) {
            BlockState state = cell.getValue();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            BlockPos pos = h.corner.offset(cell.getKey());
            var model = blocks.getBlockModel(state);
            for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                pose.setIdentity();
                pose.translate(cell.getKey().getX(), cell.getKey().getY(), cell.getKey().getZ());
                BufferBuilder out = layers.computeIfAbsent(type, t -> {
                    ByteBufferBuilder bytes = new ByteBufferBuilder(Math.min(t.bufferSize(), 64 * 1024));
                    memory.add(bytes);
                    return new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                });
                blocks.renderBatched(state, pos, getter, pose, out, true, random, ModelData.EMPTY, type);
            }
        }
        Map<RenderType, MeshData> out = new HashMap<>();
        for (var entry : layers.entrySet()) { MeshData mesh = entry.getValue().build(); if (mesh != null) out.put(entry.getKey(), mesh); }
        return new Built(out, memory);
    }

    /** The house as a world of its own, open air all round it: daylight on its outside, less of it indoors, and its own lamps. */
    private static final class Inside implements BlockAndTintGetter {
        private final House h;
        private final ClientLevel level;
        private final int[][] top;
        private final List<BlockPos> lamps = new ArrayList<>();
        Inside(House h, ClientLevel level) {
            this.h = h; this.level = level;
            top = new int[h.sx][h.sz];
            h.cells.forEach((at, state) -> {
                if (state.getLightBlock(level, h.corner.offset(at)) > 0) top[at.getX()][at.getZ()] = Math.max(top[at.getX()][at.getZ()], at.getY() + 1);
                if (state.getLightEmission(level, h.corner.offset(at)) > 4 && lamps.size() < 48) lamps.add(at);
            });
        }
        @Override public float getShade(Direction direction, boolean shade) { return level.getShade(direction, shade); }
        @Override public LevelLightEngine getLightEngine() { return level.getLightEngine(); }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) {
            BlockPos at = pos.subtract(h.corner);
            if (layer == LightLayer.SKY) return at.getX() < 0 || at.getZ() < 0 || at.getX() >= h.sx || at.getZ() >= h.sz || at.getY() >= top[at.getX()][at.getZ()] ? 15 : 7;
            int best = 0;
            for (BlockPos lamp : lamps) best = Math.max(best, h.cells.get(lamp).getLightEmission() - lamp.distManhattan(at));
            return best;
        }
        @Override public int getRawBrightness(BlockPos pos, int darken) { return Math.max(getBrightness(LightLayer.BLOCK, pos), getBrightness(LightLayer.SKY, pos) - darken); }
        @Override public boolean canSeeSky(BlockPos pos) { return getBrightness(LightLayer.SKY, pos) == 15; }
        @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) { return level.getBlockTint(h.corner, resolver); }
        @Override public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return h.cells.getOrDefault(pos.subtract(h.corner), Blocks.AIR.defaultBlockState()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }

    // ---- Drawing it

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || HOUSES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != world) return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (House h : HOUSES.values()) {
            if (h.up < 0) continue;
            Vec3 at = h.at(mc.level, partial);
            if (!event.getFrustum().isVisible(new AABB(at, at.add(h.sx, h.sy, h.sz)))) continue;
            layers(mc, h, at.subtract(camera));
            furniture(mc, h, at, camera, partial, event.getPoseStack());
        }
    }

    private static void layers(Minecraft mc, House h, Vec3 at) {
        if (h.layers == null) return;
        for (RenderType type : RenderType.chunkBufferLayers()) {
            VertexBuffer buffer = h.layers.get(type);
            if (buffer == null) continue;
            type.setupRenderState();
            mc.getMainRenderTarget().bindWrite(false);
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, new Matrix4f(RenderSystem.getModelViewMatrix()), RenderSystem.getProjectionMatrix(), mc.getWindow());
                shader.apply();
                if (shader.CHUNK_OFFSET != null) { shader.CHUNK_OFFSET.set((float) at.x, (float) at.y, (float) at.z); shader.CHUNK_OFFSET.upload(); }
                buffer.bind();
                buffer.draw();
                if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);
                shader.clear();
            }
            type.clearRenderState();
        }
        mc.getMainRenderTarget().bindWrite(false);
        VertexBuffer.unbind();
    }

    /** Beds, chests and signs, which the game draws by themselves. */
    private static void furniture(Minecraft mc, House h, Vec3 at, Vec3 camera, float partial, PoseStack pose) {
        if (h.furniture.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.add(h.sx / 2.0, h.sy + 1, h.sz / 2.0)));
        for (BlockEntity e : h.furniture) {
            BlockPos cell = e.getBlockPos().subtract(h.corner);
            Vec3 to = at.add(Vec3.atLowerCornerOf(cell)).subtract(camera);
            if (to.lengthSqr() > 64 * 64) continue;
            pose.pushPose();
            pose.translate(to.x, to.y, to.z);
            draw(mc, e, partial, pose, buffers, light);
            pose.popPose();
        }
        buffers.endBatch();
    }
    private static <T extends BlockEntity> void draw(Minecraft mc, T e, float partial, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        BlockEntityRenderer<T> renderer = mc.getBlockEntityRenderDispatcher().getRenderer(e);
        if (renderer != null) renderer.render(e, partial, pose, buffers, light, OverlayTexture.NO_OVERLAY);
    }

    // ---- The chalk

    /** Chalked round its foot while it is lifted, a run at a time, dust coming out from under it; and round where it would stand, plum where it can't. */
    static void marks(Canvas c) {
        for (House h : HOUSES.values()) {
            float age = c.level.getGameTime() - h.since + c.partial;
            if (h.up < 0) {
                double drawn = Math.min(1, age / (HOUSE_LIFTS * .7)) * h.outline.size();
                Vec3 corner = Vec3.atLowerCornerOf(h.corner);
                for (int i = 0; i < h.outline.size() && i < drawn; i++) {
                    Run run = h.outline.get(i);
                    double k = Math.min(1, drawn - i);
                    line(c, corner.add(run.a).add(0, .04, 0), corner.add(run.a.lerp(run.b, k)).add(0, .04, 0), .12, .9F, i * 7 + 3);
                    // The nearer it is to coming up, the more comes out from under it.
                    float breath = (age * .05F + hash(i * 3.7F)) % 1;
                    if (hash(i * 5.3F + (int) (age * .05F + hash(i * 3.7F))) < age / HOUSE_LIFTS) puff(c, corner.add(run.a.lerp(run.b, hash(i * 9.1F + (int) (age * .05F)))).add(0, .12 + breath * .3, 0), .2F + breath * .7F, .5F * (1 - breath), i, CHALK_D);
                }
                continue;
            }
            Entity by = c.level.getEntity(h.carrier);
            // Under the middle of the house, not of whoever is under one end of it as it comes up.
            Vec3 low = h.at(c.level, c.partial);
            if (by != null && h.down < 0) shade(c, laid(c, low.x + h.sx / 2.0, by.getY(), low.z + h.sz / 2.0), Math.min(9, Math.max(h.sx, h.sz) * .6F), .8F * Math.clamp((c.level.getGameTime() - h.up + c.partial) / HOUSE_RISES, 0, 1));
            if (h.spot == null || h.gone >= 0) continue;
            Vec3 corner = Vec3.atLowerCornerOf(h.spot);
            for (int i = 0; i < h.outline.size(); i++) {
                Run run = h.outline.get(i);
                Vec3 a = corner.add(run.a), b = corner.add(run.b);
                if (h.fits) line(c, laid(c, a.x, a.y, a.z).add(0, .04, 0), laid(c, b.x, b.y, b.z).add(0, .04, 0), .12, .85F, i * 7 + 3);
                else if (c.soft()) c.line(laid(c, a.x, a.y, a.z).add(0, .06, 0), laid(c, b.x, b.y, b.z).add(0, .06, 0), .11F, BRUISE_L, .85F, .85F);
            }
        }
    }
    private static float hash(float x) { double v = Math.sin(x * 127.1) * 43758.5453; return (float) (v - Math.floor(v)); }
}
