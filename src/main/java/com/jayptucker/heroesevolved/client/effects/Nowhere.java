package com.jayptucker.heroesevolved.client.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Where whatever isn't to be seen is drawn. <b>A new one each time a buffer is asked for, never one kept in a field:</b>
 * an enchanted thing is drawn into its glint's buffer and its own at once, and the game throws "Duplicate delegates" when
 * the two are the same object. One shared by every type crashed the game for everybody whose armour or sword was enchanted
 * as the blast burned them (December 29, 2026). {@code tools/shared-buffers.py} looks for it.
 */
public class Nowhere implements VertexConsumer {
    @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
    @Override public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {}
    @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
