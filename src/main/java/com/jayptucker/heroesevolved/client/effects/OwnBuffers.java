package com.jayptucker.heroesevolved.client.effects;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Buffers for bodies and things drawn outside the level's own. {@link MultiBufferSource#immediate} has room for one kind at
 * a time and ends it when another is asked for, but an enchanted thing holds two at once (its glint's and its own) and
 * another mod's layer as many as it likes: the next corner written to the first is "Not building!", and the game stops.
 * Here every kind has room of its own, and they are drawn in the order they were first asked for. Call {@link #endBatch()}
 * after each body that can be seen through, so that the ones behind it are down before it is.
 */
public final class OwnBuffers extends MultiBufferSource.BufferSource {
    private final ArrayDeque<ByteBufferBuilder> room = new ArrayDeque<>();

    public OwnBuffers() { super(new ByteBufferBuilder(16), new Object2ObjectLinkedOpenHashMap<>()); }

    @Override public VertexConsumer getBuffer(RenderType type) {
        if (!fixedBuffers.containsKey(type)) fixedBuffers.put(type, room.isEmpty() ? new ByteBufferBuilder(32 * 1024) : room.pop());
        return super.getBuffer(type);
    }

    @Override public void endBatch() { for (RenderType type : List.copyOf(fixedBuffers.keySet())) endBatch(type); }

    @Override public void endBatch(RenderType type) {
        // (Kinds made for one frame, like a field whose texture runs, are many: their room is used again, and nothing is kept by kind.)
        ByteBufferBuilder used = fixedBuffers.get(type);
        try {
            super.endBatch(type);
            if (used != null) room.push(used);
        } catch (RuntimeException broken) {
            // Half a corner in it, or a kind whose state can't be set up: this much isn't drawn.
            Careful.failed("What is drawn with " + type, broken);
            if (used != null) used.close();
        } finally { fixedBuffers.remove(type); }
    }
}
