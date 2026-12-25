package com.jayptucker.heroesevolved.forcefield;

import net.minecraft.world.level.chunk.LevelChunk;

/** A section of a chunk that knows which chunk it is in, and how high: {@code mixin/ForceFieldSectionMixin} makes every one of a server's so. */
public interface Placed {
    /** @param bottom the height of its lowest layer */
    void heroesevolved$in(LevelChunk chunk, int bottom);
}
