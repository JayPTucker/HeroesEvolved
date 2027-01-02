package com.jayptucker.heroesevolved.client.effects;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectSortedMaps;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * A buffer source of ours that changes what is drawn on its way to another (fades it, burns it, leaves it out). It is a
 * {@link MultiBufferSource.BufferSource} because the game's own almost always is, and some mods' armour and items cast it
 * without asking. Whatever draws through one is another mod's work in a place it was never meant for, so
 * {@code mixin/BurntLayerMixin} draws each layer of a body that is handed one with {@link Careful}.
 */
public abstract class Through extends MultiBufferSource.BufferSource {
    /** Never written to: every buffer is the other source's. */
    private static final ByteBufferBuilder NONE = new ByteBufferBuilder(16);
    public final MultiBufferSource inner;

    protected Through(MultiBufferSource inner) {
        super(NONE, Object2ObjectSortedMaps.emptyMap());
        this.inner = inner;
    }

    @Override public abstract VertexConsumer getBuffer(RenderType type);

    @Override public void endLastBatch() { if (inner instanceof BufferSource source) source.endLastBatch(); }
    @Override public void endBatch() { if (inner instanceof BufferSource source) source.endBatch(); }
    @Override public void endBatch(RenderType type) { if (inner instanceof BufferSource source) source.endBatch(type); }
}
