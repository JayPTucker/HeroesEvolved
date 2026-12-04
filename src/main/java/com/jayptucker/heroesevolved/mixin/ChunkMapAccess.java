package com.jayptucker.heroesevolved.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Re-centres what a player is sent ({@code story/prologue/FilmChunks}); returns at once when nothing changed. */
@Mixin(ChunkMap.class)
public interface ChunkMapAccess {
    @Invoker("updateChunkTracking") void heroesEvolved$updateChunkTracking(ServerPlayer player);
}
