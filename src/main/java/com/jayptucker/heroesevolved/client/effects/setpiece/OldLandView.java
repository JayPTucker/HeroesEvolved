package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientSeams;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.network.OldLandPayload;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SignBlock;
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
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;

/**
 * The one place behind every seam, in depth. The ground the server took round a Worldwalker ({@link OldLandPayload}) is
 * built once into the game's own chunk layers, in the light of one evening (low gold sun from the west, whatever hour it is
 * here), and drawn through every seam's own opening: marked in the stencil, filled with the evening's sky at the far plane,
 * then the land with its near plane laid along the seam ({@link #beyond}), so nothing this side of it shows. Each seam looks
 * on the same land from where you stand, and the others are seen hanging in it from behind.
 *
 * <p>Copied from {@code client/effects/BreachViewClient}, whose notes on the depth, the chunk layers' render state and shader packs hold here.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class OldLandView {
    /** The evening they left: the sky overhead, at the horizon, and the light on everything. */
    static final float[] SKY_TOP = {.4F, .42F, .78F}, SKY_LOW = {1, .74F, .48F}, HAZE = {.99F, .8F, .6F}, SUN = {1, .95F, .76F};
    static final Vec3 SUN_AT = new Vec3(-1, .17, .32).normalize();
    /** The most seams that show the land in one frame; the rest show its light alone. */
    private static final int WINDOWS = 18;
    private static final double RANGE = 96, DEPTH_BACK = .12;

    /** What else is behind the glass of a land: drawn through every seam onto {@code land}, in this world's own places. */
    @FunctionalInterface public interface Behind { void draw(int land, Canvas c, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers, float partial); }
    private static final List<Behind> BEHIND = new ArrayList<>();
    static void behind(Behind drawing) { BEHIND.add(drawing); }

    private record Built(Map<RenderType, MeshData> meshes, List<ByteBufferBuilder> memory, List<BlockPos> furniture) {
        void close() { meshes.values().forEach(MeshData::close); memory.forEach(ByteBufferBuilder::close); }
    }

    static final class Piece {
        final BlockPos centre, offset;
        final BreachSnapshot snapshot;
        /** Another place as it is now (a door's far side), not the old land's evening. */
        boolean real;
        @Nullable CompletableFuture<Built> building;
        @Nullable Map<RenderType, VertexBuffer> layers;
        /** What the game draws as things and not as blocks: beds, chests, signs and the like, as they stand there. */
        List<BlockEntity> furniture = List.of();
        /** The one it takes over from, shown until this one is built. */
        @Nullable Piece before;
        Piece(OldLandPayload p) { centre = p.centre(); offset = p.offset(); snapshot = p.snapshot(); }
        void close() {
            if (layers != null) layers.values().forEach(VertexBuffer::close);
            layers = null;
            if (building != null) building.thenAccept(Built::close);
            building = null;
            if (before != null) before.close();
            before = null;
        }
        /** What of it can be drawn now. */
        @Nullable Piece shown() { return layers != null ? this : before == null ? null : before.shown(); }
        Vec3 middle() { return Vec3.atCenterOf(centre); }
        int light(BlockPos pos) { int light = snapshot.light(pos); return Math.max(6, Math.max(light & 15, real ? 0 : light >> 4)); }
    }

    private static final Map<Integer, Map<Integer, Piece>> LANDS = new HashMap<>();
    private static @Nullable ClientLevel world;
    private static net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers;

    private OldLandView() {}

    public static void accept(OldLandPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (world != mc.level) clear();
        world = mc.level;
        if (p.snapshot() == null) { Map<Integer, Piece> gone = LANDS.remove(p.land()); if (gone != null) gone.values().forEach(Piece::close); return; }
        Map<Integer, Piece> land = LANDS.computeIfAbsent(p.land(), id -> new HashMap<>());
        Piece piece = new Piece(p), old = land.put(p.piece(), piece);
        if (old != null) { piece.before = old.shown(); if (piece.before != old) old.close(); else old.before = null; }
        Biome biome = world.registryAccess().registryOrThrow(Registries.BIOME).byId(p.snapshot().biome());
        // A door's far side is no old land: it is lit as it is there now.
        float day = p.land() >= 0 ? -1 : Math.clamp((float) Math.cos(world.getTimeOfDay(1) * Math.PI * 2) * 2 + .5F, .3F, 1);
        piece.real = day >= 0;
        Evening getter = new Evening(p.snapshot(), world.getLightEngine(), biome, day);
        piece.building = CompletableFuture.supplyAsync(() -> build(piece, getter), Util.backgroundExecutor());
    }

    /** Which block of this land's stands at {@code at} in this world, or null where it isn't known. */
    public static @Nullable BlockState state(int land, BlockPos at) {
        Piece piece = nearest(land, Vec3.atCenterOf(at), false);
        return piece == null || piece.centre.distSqr(at) > 26 * 26 ? null : piece.snapshot.state(at.offset(piece.offset));
    }
    public static boolean known(int land) { return LANDS.containsKey(land); }
    public static boolean ready(int land) { var pieces = LANDS.get(land); return pieces != null && pieces.values().stream().anyMatch(x -> x.shown() != null); }

    static @Nullable Piece nearest(int land, Vec3 at, boolean drawn) {
        Map<Integer, Piece> pieces = LANDS.get(land);
        if (pieces == null) return null;
        Piece best = null;
        for (Piece piece : pieces.values()) {
            Piece shown = drawn ? piece.shown() : piece;
            if (shown != null && (best == null || shown.middle().distanceToSqr(at) < best.middle().distanceToSqr(at))) best = shown;
        }
        return best;
    }

    private static void clear() { LANDS.values().forEach(land -> land.values().forEach(Piece::close)); LANDS.clear(); }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); world = null; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { clear(); world = mc.level; }
        if (mc.level == null || LANDS.isEmpty() && !ClientSeams.any()) return;
        RenderTarget target = mc.getMainRenderTarget();
        target.enableStencil();
        if (Minecraft.useShaderTransparency()) for (RenderTarget other : new RenderTarget[]{mc.levelRenderer.getItemEntityTarget(), mc.levelRenderer.getTranslucentTarget(), mc.levelRenderer.getParticlesTarget()})
            if (other != null) other.enableStencil();
        for (Map<Integer, Piece> land : LANDS.values()) for (Piece piece : land.values()) upload(piece);
    }

    /** Any blocks as the game draws a chunk's, lit as by day, their origin at 0, 0, 0 ({@link MirageBody}): being built, then {@link #upload}ed. */
    static Piece model(BreachSnapshot blocks, ClientLevel level) {
        Piece piece = new Piece(new OldLandPayload(0, 0, BlockPos.ZERO, BlockPos.ZERO, blocks));
        piece.real = true;
        Evening getter = new Evening(blocks, level.getLightEngine(), blocks.biome() < 0 ? null : level.registryAccess().registryOrThrow(Registries.BIOME).byId(blocks.biome()), 1);
        piece.building = CompletableFuture.supplyAsync(() -> build(piece, getter), Util.backgroundExecutor());
        return piece;
    }

    /** Puts a piece that has been built on the graphics card (the render thread's). */
    static void upload(Piece piece) {
        if (piece.building == null || !piece.building.isDone()) return;
        Built built;
        try { built = piece.building.join(); }
        catch (RuntimeException failed) { HeroesEvolved.LOGGER.warn("The old land failed to build", failed); piece.building = null; return; }
        piece.building = null;
        try {
            Map<RenderType, VertexBuffer> layers = new HashMap<>();
            for (var entry : built.meshes.entrySet()) {
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(entry.getValue());
                layers.put(entry.getKey(), buffer);
            }
            VertexBuffer.unbind();
            piece.layers = layers;
            piece.furniture = furniture(piece, built.furniture);
            if (piece.before != null) { piece.before.close(); piece.before = null; }
        } finally { built.memory.forEach(ByteBufferBuilder::close); }
    }

    // ---- Building it, in the evening's light

    private static Built build(Piece piece, Evening getter) {
        BreachSnapshot snapshot = piece.snapshot;
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create(42);
        BlockPos origin = piece.centre.offset(piece.offset);
        List<ByteBufferBuilder> memory = new ArrayList<>();
        Map<RenderType, BufferBuilder> layers = new HashMap<>();
        PoseStack pose = new PoseStack();
        Lit lit = new Lit();
        lit.real = piece.real;
        int[] states = snapshot.states();
        List<BlockPos> furniture = new ArrayList<>();
        for (int i = 0; i < states.length; i++) {
            BlockState state = Block.stateById(states[i]);
            if (state.isAir()) continue;
            BlockPos pos = snapshot.at(i);
            if (furnishes(state) && furniture.size() < FURNITURE) furniture.add(pos.immutable());
            FluidState fluid = state.getFluidState();
            if (fluid.isEmpty() && buried(getter, pos, state)) continue;
            if (state.getRenderShape() == RenderShape.MODEL) {
                var model = blocks.getBlockModel(state);
                for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                    pose.setIdentity();
                    pose.translate(pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ());
                    lit.to(builder(layers, type, memory), 0, 0, 0);
                    blocks.renderBatched(state, pos, getter, pose, lit, true, random, ModelData.EMPTY, type);
                }
            }
            if (!fluid.isEmpty()) {
                // The liquid renderer writes positions within the block's chunk section; move them back out.
                lit.to(builder(layers, ItemBlockRenderTypes.getRenderLayer(fluid), memory), (pos.getX() & ~15) - origin.getX(), (pos.getY() & ~15) - origin.getY(), (pos.getZ() & ~15) - origin.getZ());
                blocks.renderLiquid(pos, getter, lit, state, fluid);
            }
        }
        Map<RenderType, MeshData> out = new HashMap<>();
        for (var entry : layers.entrySet()) { MeshData mesh = entry.getValue().build(); if (mesh != null) out.put(entry.getKey(), mesh); }
        return new Built(out, memory, furniture);
    }

    private static final int FURNITURE = 160;
    /** Blocks whose own drawing is a renderer's: only the game's kinds, which ask nothing of the place they stand in. */
    private static boolean furnishes(BlockState state) {
        Block b = state.getBlock();
        return b instanceof BedBlock || b instanceof AbstractChestBlock<?> || b instanceof ShulkerBoxBlock || b instanceof SignBlock
                || b instanceof AbstractBannerBlock || b instanceof AbstractSkullBlock || b instanceof DecoratedPotBlock || b instanceof BellBlock;
    }
    private static List<BlockEntity> furniture(Piece piece, List<BlockPos> places) {
        List<BlockEntity> out = new ArrayList<>();
        for (BlockPos pos : places) {
            BlockState state = piece.snapshot.state(pos);
            BlockEntity made = state.getBlock() instanceof EntityBlock with ? with.newBlockEntity(pos, state) : null;
            if (made == null || world == null) continue;
            made.setLevel(world);
            out.add(made);
        }
        return out;
    }
    /** The beds, chests and signs of a piece of the land, where they stand in this world. */
    private static void furniture(Minecraft mc, Piece piece, Vec3 camera, float partial) {
        if (piece.furniture.isEmpty()) return;
        PoseStack pose = new PoseStack();
        net.minecraft.client.renderer.MultiBufferSource source = type -> { Lit each = new Lit(); each.real = piece.real; each.to(buffers().getBuffer(type), 0, 0, 0); return each; };
        for (var each = piece.furniture.iterator(); each.hasNext(); ) {
            BlockEntity thing = each.next();
            Vec3 at = Vec3.atLowerCornerOf(thing.getBlockPos().subtract(piece.offset)).subtract(camera);
            if (at.lengthSqr() > FURNISHED * FURNISHED) continue;
            var renderer = mc.getBlockEntityRenderDispatcher().getRenderer(thing);
            if (renderer == null) continue;
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            int light = piece.light(thing.getBlockPos());
            try { renderer.render(thing, partial, pose, source, net.minecraft.client.renderer.LightTexture.pack(light, 0), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY); }
            // One of another mod's that can't be drawn away from its world is left out from now on.
            catch (RuntimeException failed) { HeroesEvolved.LOGGER.warn("{} can't be shown through a seam", thing.getBlockState(), failed); each.remove(); pose = new PoseStack(); continue; }
            pose.popPose();
        }
        buffers().endBatch();
        mc.getMainRenderTarget().bindWrite(false);
    }
    private static final double FURNISHED = 48;
    private static net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers() {
        if (buffers == null) buffers = net.minecraft.client.renderer.MultiBufferSource.immediate(new ByteBufferBuilder(64 * 1024));
        return buffers;
    }

    private static boolean buried(Evening getter, BlockPos pos, BlockState state) {
        if (!state.isSolidRender(getter, pos)) return false;
        for (Direction face : Direction.values()) {
            BlockPos by = pos.relative(face);
            if (!getter.getBlockState(by).isSolidRender(getter, by)) return false;
        }
        return true;
    }

    static BufferBuilder builder(Map<RenderType, BufferBuilder> layers, RenderType type, List<ByteBufferBuilder> memory) {
        return layers.computeIfAbsent(type, t -> {
            ByteBufferBuilder bytes = new ByteBufferBuilder(Math.min(t.bufferSize(), 64 * 1024));
            memory.add(bytes);
            return new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        });
    }

    /** How the low sun from the west lights a face turned this way: gold on the side it reaches, violet-blue in the shade. */
    static int evening(int argb, float nx, float ny, float nz) {
        float sun = (float) Math.max(0, nx * SUN_AT.x + ny * (SUN_AT.y + .45) + nz * SUN_AT.z), up = .5F + .5F * ny;
        float r = .5F + .1F * up + .55F * sun, g = .47F + .1F * up + .4F * sun, b = .56F + .1F * up + .12F * sun;
        int R = Math.min(255, (int) ((argb >> 16 & 255) * r)), G = Math.min(255, (int) ((argb >> 8 & 255) * g)), B = Math.min(255, (int) ((argb & 255) * b));
        return argb & 0xFF000000 | R << 16 | G << 8 | B;
    }

    /** The game's own shade for a face turned this way. */
    static int shaded(int argb, float nx, float ny, float nz) {
        float k = ny > .5F ? 1 : ny < -.5F ? .5F : Math.abs(nz) > Math.abs(nx) ? .8F : .6F;
        return argb & 0xFF000000 | (int) ((argb >> 16 & 255) * k) << 16 | (int) ((argb >> 8 & 255) * k) << 8 | (int) ((argb & 255) * k);
    }

    /** Lights every face by the evening's sun as it is written, and moves what a renderer without a pose writes. */
    static final class Lit implements VertexConsumer {
        VertexConsumer out;
        boolean real;
        float dx, dy, dz;
        private int shade(int argb, float nx, float ny, float nz) { return real ? shaded(argb, nx, ny, nz) : evening(argb, nx, ny, nz); }
        void to(VertexConsumer out, float dx, float dy, float dz) { this.out = out; this.dx = dx; this.dy = dy; this.dz = dz; }
        @Override public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            out.addVertex(x + dx, y + dy, z + dz, shade(color, nx, ny, nz), u, v, overlay, light, nx, ny, nz);
        }
        @Override public VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x + dx, y + dy, z + dz); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { int c = shade(a << 24 | r << 16 | g << 8 | b, 0, 1, 0); out.setColor(c >> 16 & 255, c >> 8 & 255, c & 255, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
    }

    /** The old land as a world the block renderers can read. Its sky's light is given as a lamp's, so night here never darkens evening there. */
    private record Evening(BreachSnapshot snapshot, LevelLightEngine lightEngine, @Nullable Biome biome, float day) implements BlockAndTintGetter {
        @Override public float getShade(Direction direction, boolean shade) { return 1; }
        @Override public LevelLightEngine getLightEngine() { return lightEngine; }
        private int light(BlockPos pos) { int light = snapshot.light(pos); return day < 0 ? Math.max(light & 15, light >> 4) : Math.max(6, Math.max(light & 15, Math.round((light >> 4) * day))); }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) { return layer == LightLayer.SKY ? 0 : light(pos); }
        @Override public int getRawBrightness(BlockPos pos, int darken) { return light(pos); }
        @Override public boolean canSeeSky(BlockPos pos) { return snapshot.light(pos) >> 4 == 15; }
        @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            if (biome != null) return resolver.getColor(biome, pos.getX(), pos.getZ());
            if (resolver == net.minecraft.client.renderer.BiomeColors.WATER_COLOR_RESOLVER) return snapshot.water();
            return resolver == net.minecraft.client.renderer.BiomeColors.FOLIAGE_COLOR_RESOLVER ? FoliageColor.getDefaultColor() : GrassColor.getDefaultColor();
        }
        @Override public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return snapshot.state(pos); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 4064; }
        @Override public int getMinBuildHeight() { return -2032; }
    }

    // ---- Drawing it through the seams

    /** A seam as it is drawn this frame. */
    record Window(ClientSeams.Seam seam, WorldwalkingShapes.Eye eye, float open, Vec3 at) {}

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !ClientSeams.any()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != world || !mc.getMainRenderTarget().isStencilEnabled()) return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        List<Window> all = new ArrayList<>(), order = new ArrayList<>();
        for (ClientSeams.Seam s : ClientSeams.all()) {
            float open = s.open(partial);
            if (open < .04F) continue;
            Vec3 at = s.at(partial);
            all.add(new Window(s, WorldwalkingShapes.eye(camera, at, s.along, s.flat() ? Canvas.UP : null, s.length, s.width, open, s.seed), open, at));
        }
        for (Window w : all) if (w.at.distanceToSqr(camera) < RANGE * RANGE && event.getFrustum().isVisible(new AABB(w.at, w.at).inflate(w.seam.length * .5 + .2))) order.add(w);
        if (order.isEmpty()) return;
        order.sort(Comparator.comparingDouble(w -> w.at.distanceToSqr(camera)));
        List<Window> near = new ArrayList<>(order.subList(0, Math.min(WINDOWS, order.size())));
        // The farthest first, so a nearer one is drawn over it.
        java.util.Collections.reverse(order);
        draw(mc, () -> {
            Canvas c = canvas(mc, camera, partial);
            for (Window w : order) window(mc, c, w, all, near.contains(w), partial);
        });
    }

    static Canvas canvas(Minecraft mc, Vec3 camera, float partial) {
        Canvas c = new Canvas();
        c.cx = camera.x; c.cy = camera.y; c.cz = camera.z; c.partial = partial; c.level = mc.level;
        // Evening: the land's own light, whatever the hour here.
        c.daylight = .8F;
        return c;
    }

    /** Runs {@code drawing} with the state it may disturb put back after it. */
    static void draw(Minecraft mc, Runnable drawing) {
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        float[] fog = RenderSystem.getShaderFogColor().clone();
        FogShape shape = RenderSystem.getShaderFogShape();
        RenderSystem.backupProjectionMatrix();
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        try { drawing.run(); }
        finally {
            RenderSystem.restoreProjectionMatrix();
            mc.getMainRenderTarget().bindWrite(false);
            GL11.glDepthRange(0, 1);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.stencilMask(0xFF);
            RenderSystem.stencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
            RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderFogStart(fogStart); RenderSystem.setShaderFogEnd(fogEnd); RenderSystem.setShaderFogShape(shape);
            RenderSystem.setShaderFogColor(fog[0], fog[1], fog[2], fog[3]);
        }
    }

    private static void window(Minecraft mc, Canvas c, Window w, List<Window> all, boolean land, float partial) {
        Vec3 camera = c.camera(), normal = w.eye.normal();
        if (Math.abs(normal.dot(camera.subtract(w.at))) < .02) return;
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clearStencil(0);
        RenderSystem.clear(GL11.GL_STENCIL_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull(); RenderSystem.disableBlend(); RenderSystem.enableDepthTest();
        Piece piece = w.seam.door() ? nearest(-1 - w.seam.id, w.at, true) : land ? nearest(w.seam.land, w.at, true) : null;
        float[][] far = w.seam.door() ? sky(piece == null ? 0x3A2A66 : piece.snapshot.sky()) : null;
        // 1. Mark the opening where nothing nearer hides it.
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        RenderSystem.colorMask(false, false, false, false); RenderSystem.depthMask(false); RenderSystem.depthFunc(GL11.GL_LEQUAL);
        fill(w.eye, camera, Vec3.ZERO, false, null);
        // 2. Inside it: the evening's sky at the far plane, and the sun low in it.
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        RenderSystem.colorMask(true, true, true, true); RenderSystem.depthMask(true); RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(1, 1);
        fill(w.eye, camera, Vec3.ZERO, true, far);
        RenderSystem.depthMask(false);
        if (far == null) sun(c, 1);
        RenderSystem.depthMask(true);
        GL11.glDepthRange(0, 1);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        // 3. The land past the seam's own plane.
        if (piece != null) {
            RenderSystem.setProjectionMatrix(beyond(RenderSystem.getProjectionMatrix(), normal, w.at.subtract(camera)), VertexSorting.DISTANCE_TO_ORIGIN);
            double reach = Math.min(BreachSnapshot.REACH - 1, 64);
            fog(edge(camera, w.at, piece.middle(), reach));
            if (far != null) RenderSystem.setShaderFogColor(far[0][0], far[0][1], far[0][2], 1);
            land(mc, piece, camera, null);
            furniture(mc, piece, camera, partial);
            // And whatever hangs in it: the other seams from behind, and those who fell in.
            RenderSystem.disableCull(); RenderSystem.enableDepthTest();
            if (far == null) backs(c, w, all, piece);
            if (!BEHIND.isEmpty() && !w.seam.door()) {
                for (Behind b : BEHIND) b.draw(w.seam.land, c, new PoseStack(), buffers(), partial);
                buffers().endBatch();
                mc.getMainRenderTarget().bindWrite(false);
            }
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.backupProjectionMatrix();
        }
        // 4. The opening's own depth back, a hair behind it, so what is drawn later stays behind the seam.
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.enableDepthTest(); RenderSystem.depthMask(true); RenderSystem.depthFunc(GL11.GL_ALWAYS); RenderSystem.disableCull();
        fill(w.eye, camera, w.at.subtract(camera).normalize().scale(DEPTH_BACK), false, null);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);
    }

    /** Fogged into the haze where what is known of the land ends, so it goes on for ever. */
    static void fog(float end) {
        RenderSystem.setShaderFogColor(HAZE[0], HAZE[1], HAZE[2], 1);
        RenderSystem.setShaderFogStart(Math.max(0, end * .45F));
        RenderSystem.setShaderFogEnd(end);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }

    /** How far from the eye the known land ends, looking through {@code at}. */
    static float edge(Vec3 eye, Vec3 at, Vec3 middle, double reach) {
        Vec3 d = at.subtract(eye).normalize(), o = eye.subtract(middle);
        double b = o.dot(d), disc = b * b - o.lengthSqr() + reach * reach;
        return (float) Math.max(8, disc <= 0 ? reach : -b + Math.sqrt(disc));
    }

    /** Draws a piece of the land where it lies in this world. {@code each}, if given, sets the state for a layer after the layer's own. */
    static void land(Minecraft mc, Piece piece, Vec3 camera, @Nullable java.util.function.Consumer<RenderType> each) {
        Vec3 offset = Vec3.atLowerCornerOf(piece.centre).subtract(camera);
        for (RenderType type : RenderType.chunkBufferLayers()) {
            VertexBuffer buffer = piece.layers == null ? null : piece.layers.get(type);
            if (buffer == null) continue;
            type.setupRenderState();
            // Fabulous normally sends translucent chunks to a target without this stencil.
            mc.getMainRenderTarget().bindWrite(false);
            if (each != null) each.accept(type);
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), mc.getWindow());
                shader.apply();
                if (shader.CHUNK_OFFSET != null) { shader.CHUNK_OFFSET.set((float) offset.x, (float) offset.y, (float) offset.z); shader.CHUNK_OFFSET.upload(); }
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

    /** Draws a {@link #model} under {@code pose} (from the eye), {@code tint} over it, on the main target. */
    static void model(Minecraft mc, Piece piece, Matrix4f pose, float[] tint) { if (piece.layers != null) model(mc, List.of(piece.layers), pose, tint); }

    /** Draws a model cut into parts, each with its own layers ({@link BuildModel}), under {@code pose} (from the eye), {@code tint} over it, on the main target. */
    static void model(Minecraft mc, List<Map<RenderType, VertexBuffer>> parts, Matrix4f pose, float[] tint) {
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose);
        for (RenderType type : RenderType.chunkBufferLayers()) {
            if (parts.stream().noneMatch(p -> p.containsKey(type))) continue;
            type.setupRenderState();
            mc.getMainRenderTarget().bindWrite(false);
            RenderSystem.setShaderColor(tint[0], tint[1], tint[2], 1);
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, view, RenderSystem.getProjectionMatrix(), mc.getWindow());
                if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);
                shader.apply();
                for (Map<RenderType, VertexBuffer> part : parts) {
                    VertexBuffer buffer = part.get(type);
                    if (buffer == null) continue;
                    buffer.bind();
                    buffer.draw();
                }
                shader.clear();
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
            type.clearRenderState();
        }
        mc.getMainRenderTarget().bindWrite(false);
        VertexBuffer.unbind();
    }

    /**
     * {@code projection} with its near plane laid through {@code at} (from the eye) across {@code normal}, so only what is
     * past it is drawn (Lengyel's oblique near plane, by the matrix's inverse, since the view's bob is in it too).
     */
    static Matrix4f beyond(Matrix4f projection, Vec3 normal, Vec3 at) {
        double side = normal.dot(at);
        // The plane faces away from the eye: what is kept is on its positive side.
        Vec3 n = side >= 0 ? normal : normal.scale(-1);
        Vector4f plane = new Vector4f((float) n.x, (float) n.y, (float) n.z, (float) -(Math.abs(side) + .01));
        // From this world's turn to the eye's.
        new Matrix4f(RenderSystem.getModelViewMatrix()).invert().transpose().transform(plane);
        Vector4f clip = new Matrix4f(projection).invert().transpose().transform(new Vector4f(plane));
        Vector4f corner = new Matrix4f(projection).invert().transform(new Vector4f(Math.signum(clip.x), Math.signum(clip.y), 1, 1));
        float k = 2 / plane.dot(corner);
        Matrix4f out = new Matrix4f(projection);
        out.m02(plane.x * k - projection.m03()); out.m12(plane.y * k - projection.m13());
        out.m22(plane.z * k - projection.m23()); out.m32(plane.w * k - projection.m33());
        return out;
    }

    /** The other seams from inside the land: this world's cool light through each, and its rim. */
    private static void backs(Canvas c, Window w, List<Window> all, Piece piece) {
        for (Canvas.Pass pass : new Canvas.Pass[]{Canvas.Pass.SOFT, Canvas.Pass.GLOW}) {
            begin(c, pass);
            for (Window o : all) if (o != w && o.seam.land == w.seam.land && !o.seam.door() && !o.seam.flat() && !w.seam.flat()) WorldwalkingShapes.back(c, o.eye, o.open);
            end(c);
        }
    }

    static void begin(Canvas c, Canvas.Pass pass) {
        c.pass = pass;
        c.out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.enableDepthTest(); RenderSystem.disableCull();
        if (pass == Canvas.Pass.SOLID) { RenderSystem.disableBlend(); RenderSystem.depthMask(true); return; }
        RenderSystem.enableBlend(); RenderSystem.depthMask(false);
        if (pass == Canvas.Pass.SOFT) RenderSystem.defaultBlendFunc(); else RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }
    static void end(Canvas c) {
        MeshData mesh = c.out.build();
        c.out = null;
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.defaultBlendFunc(); RenderSystem.disableBlend(); RenderSystem.depthMask(true);
    }

    /** Another place's sky from its own colour: at the horizon, and overhead. */
    private static float[][] sky(int rgb) {
        float[] top = Canvas.rgb(rgb);
        return new float[][]{mix(top, new float[]{1, 1, 1}, .22F * Math.max(top[0], Math.max(top[1], top[2]))), top};
    }

    /** The evening sky's colour looking along {@code d}. */
    static float[] sky(Vec3 d) {
        double up = Math.max(0, d.normalize().y);
        return mix(SKY_LOW, SKY_TOP, (float) Math.clamp(1 - Math.pow(1 - up, 2.1), 0, 1));
    }

    /** The low sun and its glow, on the sky. */
    static void sun(Canvas c, float a) {
        begin(c, Canvas.Pass.GLOW);
        Vec3 at = c.camera().add(SUN_AT.scale(60));
        c.glow(at, 26, SUN, .5F * a); c.glow(at, 11, SUN, .6F * a);
        Vec3 side = SUN_AT.cross(Canvas.UP).normalize().scale(3.1), up = side.cross(SUN_AT).normalize().scale(3.1);
        c.tri(at.add(side).add(up), at.subtract(side).add(up), at.subtract(side).subtract(up), SUN, a, a, a);
        c.tri(at.add(side).add(up), at.subtract(side).subtract(up), at.add(side).subtract(up), SUN, a, a, a);
        end(c);
    }

    /** The opening filled: with the sky where each part of it looks, or position only for the stencil and depth. */
    private static void fill(WorldwalkingShapes.Eye eye, Vec3 camera, Vec3 shift, boolean coloured, @Nullable float[][] other) {
        RenderSystem.setShader(coloured ? EffectShaders::positionColor : GameRenderer::getPositionShader);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, coloured ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.POSITION);
        Vec3[] up = eye.up(), dn = eye.down();
        for (int i = 0; i + 1 < up.length; i++) {
            Vec3 m0 = up[i].lerp(dn[i], .5), m1 = up[i + 1].lerp(dn[i + 1], .5);
            for (Vec3 p : new Vec3[]{up[i], m0, m1, up[i], m1, up[i + 1], m0, dn[i], dn[i + 1], m0, dn[i + 1], m1}) {
                Vec3 q = p.subtract(camera);
                var v = out.addVertex((float) (q.x + shift.x), (float) (q.y + shift.y), (float) (q.z + shift.z));
                if (coloured) { float[] s = other == null ? sky(q) : mix(other[0], other[1], (float) Math.clamp(q.normalize().y * 1.6, 0, 1)); v.setColor(s[0], s[1], s[2], 1); }
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
}
