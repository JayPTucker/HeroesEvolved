package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildLook;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A build from the old world as this game draws it (builds/BuildLook), its middle at 0, 0, 0: put together from the slices the
 * server sends ({@link #slice}), then its blocks built into the game's own chunk layers a part at a time off the render thread,
 * a few parts ahead of what the graphics card has been given ({@link #upload}, a little each tick). So one of hundreds of
 * thousands of blocks neither holds a frame up nor takes all its memory twice.
 */
final class BuildModel {
    /** How wide a part is, and how many may be waiting for the graphics card. */
    private static final int PART = 32, AHEAD = 6;

    private record Built(Map<RenderType, MeshData> meshes, List<ByteBufferBuilder> memory) {
        void close() { meshes.values().forEach(MeshData::close); memory.forEach(ByteBufferBuilder::close); }
    }
    /** What it is once it has been read. */
    private record Read(BuildLook look, List<BlockState> chips) {}

    private final byte[][] slices;
    private int missing;
    private @Nullable CompletableFuture<Read> reading;
    private @Nullable Seen seen;
    private int parts, next;
    private final Deque<CompletableFuture<Built>> building = new ArrayDeque<>();
    private final List<Map<RenderType, VertexBuffer>> layers = new ArrayList<>();
    private List<BlockState> chips = List.of();
    private boolean closed;
    /** How big it is, and how far it reaches from its middle; 0 until it has been read. */
    int size;
    float reach;
    /** Ticks since it was last drawn, and since it first was (-1: not yet). */
    int unused, shown = -1;

    BuildModel(int of) { slices = new byte[Math.max(1, of)][]; missing = slices.length; }

    /** Another of its slices; once it has them all, it is read and built. */
    void slice(int i, int of, byte[] bytes) {
        if (of != slices.length || i < 0 || i >= of || slices[i] != null) return;
        slices[i] = bytes;
        if (--missing > 0) return;
        int n = 0;
        for (byte[] s : slices) n += s.length;
        byte[] all = new byte[n];
        n = 0;
        for (byte[] s : slices) { System.arraycopy(s, 0, all, n, s.length); n += s.length; }
        reading = CompletableFuture.supplyAsync(() -> { BuildLook look = BuildLook.read(all); return new Read(look, look.chips(40)); }, Util.backgroundExecutor());
    }

    boolean ready() { return seen != null && next == parts && building.isEmpty(); }
    @Nullable BlockState chip(int i) { return chips.isEmpty() ? null : chips.get(Math.floorMod(i * 7, chips.size())); }

    /** Goes on building it, and gives the graphics card what is built, until {@code until} (nanoseconds; at least one part). */
    void upload(ClientLevel level, long until) {
        if (reading != null && reading.isDone()) {
            Read read = null;
            try { read = reading.join(); } catch (RuntimeException failed) { HeroesEvolved.LOGGER.warn("A build can't be shown", failed); }
            reading = null;
            if (read == null) return;
            BuildLook look = read.look;
            chips = read.chips;
            size = Math.max(look.wide, Math.max(look.tall, look.deep));
            reach = Math.max(look.wide, look.deep) * .5F;
            seen = new Seen(look, level.getLightEngine(), look.biome < 0 ? null : level.registryAccess().registryOrThrow(Registries.BIOME).byId(look.biome));
            parts = across(look.cells.sx) * across(look.cells.sz);
        }
        if (seen == null) return;
        do {
            while (next < parts && building.size() < AHEAD) {
                Seen of = seen;
                int part = next++;
                building.add(CompletableFuture.supplyAsync(() -> build(of, part), Util.backgroundExecutor()));
            }
            if (building.isEmpty() || !building.peek().isDone()) return;
            give(building.poll());
        } while (System.nanoTime() < until);
    }

    private static int across(int cells) { return (cells + PART - 1) / PART; }

    private void give(CompletableFuture<Built> done) {
        Built built;
        try { built = done.join(); }
        catch (RuntimeException failed) { HeroesEvolved.LOGGER.warn("Part of a build can't be shown", failed); return; }
        Map<RenderType, VertexBuffer> part = new HashMap<>();
        for (var entry : built.meshes.entrySet()) {
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(entry.getValue());
            part.put(entry.getKey(), buffer);
        }
        VertexBuffer.unbind();
        built.memory.forEach(ByteBufferBuilder::close);
        if (!part.isEmpty()) layers.add(part);
    }

    /** Draws it under {@code pose} (from the eye), {@code tint} over it. */
    void draw(Minecraft mc, Matrix4f pose, float[] tint) { OldLandView.model(mc, layers, pose, tint); }

    void close() {
        if (closed) return;
        closed = true;
        layers.forEach(part -> part.values().forEach(VertexBuffer::close));
        layers.clear();
        building.forEach(b -> b.thenAccept(Built::close));
        building.clear();
        reading = null;
        seen = null;
    }

    /** One part of it, everything in it that can be seen. */
    private static Built build(Seen getter, int part) {
        BuildLook look = getter.look;
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create(42);
        List<ByteBufferBuilder> memory = new ArrayList<>();
        Map<RenderType, BufferBuilder> layers = new HashMap<>();
        PoseStack pose = new PoseStack();
        OldLandView.Lit lit = new OldLandView.Lit();
        lit.real = true;
        float mx = look.wide * .5F, my = look.tall * .5F, mz = look.deep * .5F;
        int x0 = part / across(look.cells.sz) * PART, z0 = part % across(look.cells.sz) * PART;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = x0; x < Math.min(x0 + PART, look.cells.sx); x++) for (int z = z0; z < Math.min(z0 + PART, look.cells.sz); z++) for (int y = 0; y < look.cells.sy; y++) {
            int id = look.cells.get(x, y, z);
            if (id <= BuildLook.HIDDEN) continue;
            BlockState state = look.states[id];
            pos.set(x, y, z);
            FluidState fluid = state.getFluidState();
            if (state.getRenderShape() == RenderShape.MODEL) {
                var model = blocks.getBlockModel(state);
                for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                    pose.setIdentity();
                    pose.translate(x * look.grain - mx, y * look.grain - my, z * look.grain - mz);
                    pose.scale(look.grain, look.grain, look.grain);
                    lit.to(OldLandView.builder(layers, type, memory), 0, 0, 0);
                    blocks.renderBatched(state, pos, getter, pose, lit, true, random, ModelData.EMPTY, type);
                }
            }
            if (!fluid.isEmpty()) {
                // The liquid renderer writes positions within the block's chunk section, a block each: moved back out, and made as big as the rest.
                Grown grown = new Grown(OldLandView.builder(layers, ItemBlockRenderTypes.getRenderLayer(fluid), memory), look.grain, (x & ~15) * look.grain - mx, (y & ~15) * look.grain - my, (z & ~15) * look.grain - mz);
                lit.to(grown, 0, 0, 0);
                blocks.renderLiquid(pos, getter, lit, state, fluid);
            }
        }
        Map<RenderType, MeshData> out = new HashMap<>();
        for (var entry : layers.entrySet()) { MeshData mesh = entry.getValue().build(); if (mesh != null) out.put(entry.getKey(), mesh); }
        return new Built(out, memory);
    }

    /** Writes everything {@code by} times as big, and moved. */
    private record Grown(VertexConsumer out, float by, float dx, float dy, float dz) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x * by + dx, y * by + dy, z * by + dz); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { out.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
    }

    /** It as a world the block renderers can read, in broad daylight all over. */
    private record Seen(BuildLook look, LevelLightEngine lightEngine, @Nullable Biome biome) implements BlockAndTintGetter {
        @Override public float getShade(Direction direction, boolean shade) { return 1; }
        @Override public LevelLightEngine getLightEngine() { return lightEngine; }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) { return layer == LightLayer.SKY ? 0 : 15; }
        @Override public int getRawBrightness(BlockPos pos, int darken) { return 15; }
        @Override public boolean canSeeSky(BlockPos pos) { return true; }
        @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            if (biome != null) return resolver.getColor(biome, pos.getX(), pos.getZ());
            if (resolver == BiomeColors.WATER_COLOR_RESOLVER) return look.water;
            return resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER ? FoliageColor.getDefaultColor() : GrassColor.getDefaultColor();
        }
        @Override public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return look.cells.in(pos.getX(), pos.getY(), pos.getZ()) ? look.states[look.cells.get(pos.getX(), pos.getY(), pos.getZ())] : Blocks.AIR.defaultBlockState(); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 4064; }
        @Override public int getMinBuildHeight() { return -2032; }
    }
}
