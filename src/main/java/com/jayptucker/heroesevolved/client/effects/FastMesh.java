package com.jayptucker.heroesevolved.client.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A big mesh of coloured triangles worked out anew every frame: hundreds of thousands of corners, which one thread handing them
 * to a {@code BufferBuilder} one at a time takes 15 ms over (the nuclear blast, in a modpack, where other mods look at each).
 * Here every {@link Part} says how much room it needs, then all of them are written straight into place at once by whatever
 * cores are free, each vertex once, with the triangles naming it by number. Drawn with the shader and state set for
 * {@code position_color}, exactly as a {@code BufferUploader} would. Render thread only; the parts must touch nothing shared.
 */
public final class FastMesh {
    /** One piece of the mesh. {@link #fill} runs on any thread. */
    public interface Part {
        int vertices();
        /** Three for each triangle. */
        int corners();
        void fill(Room room);
    }

    /** Where one part writes: its vertices in order, and its triangles by its own vertices' numbers, from 0. */
    public static final class Room {
        private static final int VERTEX = 16, CORNER = 4;
        private long vertex, corner;
        private final int first;
        private Room(long vertex, long corner, int first) { this.vertex = vertex; this.corner = corner; this.first = first; }

        public void vertex(float x, float y, float z, float r, float g, float b, float a) {
            MemoryUtil.memPutFloat(vertex, x);
            MemoryUtil.memPutFloat(vertex + 4, y);
            MemoryUtil.memPutFloat(vertex + 8, z);
            MemoryUtil.memPutByte(vertex + 12, (byte) (int) (r * 255));
            MemoryUtil.memPutByte(vertex + 13, (byte) (int) (g * 255));
            MemoryUtil.memPutByte(vertex + 14, (byte) (int) (b * 255));
            MemoryUtil.memPutByte(vertex + 15, (byte) (int) (a * 255));
            vertex += VERTEX;
        }

        public void corner(int number) {
            MemoryUtil.memPutInt(corner, first + number);
            corner += CORNER;
        }
    }

    private final ByteBufferBuilder vertices = new ByteBufferBuilder(1 << 20), corners = new ByteBufferBuilder(1 << 20);
    private final List<Part> parts = new ArrayList<>();
    private VertexBuffer buffer;

    public void add(Part part) { parts.add(part); }

    /** Works out everything added since the last time, and draws it. */
    public void draw() {
        RenderSystem.assertOnRenderThread();
        int n = parts.size();
        int[] firstVertex = new int[n + 1], firstCorner = new int[n + 1];
        for (int i = 0; i < n; i++) {
            firstVertex[i + 1] = firstVertex[i] + parts.get(i).vertices();
            firstCorner[i + 1] = firstCorner[i] + parts.get(i).corners();
        }
        if (firstCorner[n] == 0) { parts.clear(); return; }
        try {
            long v = vertices.reserve(firstVertex[n] * Room.VERTEX), c = corners.reserve(firstCorner[n] * Room.CORNER);
            // This thread works too, so it waits on nobody when the others are busy.
            IntStream.range(0, n).parallel().forEach(i -> parts.get(i).fill(new Room(v + (long) firstVertex[i] * Room.VERTEX, c + (long) firstCorner[i] * Room.CORNER, firstVertex[i])));
        } finally {
            parts.clear();
        }
        if (buffer == null) buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        buffer.bind();
        MeshData mesh = new MeshData(vertices.build(), new MeshData.DrawState(DefaultVertexFormat.POSITION_COLOR, firstVertex[n], firstCorner[n],
                VertexFormat.Mode.TRIANGLES, VertexFormat.IndexType.INT));
        if (EffectShaders.asks(mesh)) EffectShaders.whole(mesh, false, this::send);
        else send(mesh);
        VertexBuffer.unbind();
    }
    private void send(MeshData mesh) {
        buffer.upload(mesh);
        buffer.uploadIndexBuffer(corners.build());
        buffer.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
    }
}
