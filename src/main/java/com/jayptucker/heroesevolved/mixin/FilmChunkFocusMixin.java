package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.story.prologue.FilmChunks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * While the Last Day's film plays, the chunks a watcher in the stasis hall is sent are centred toward ground zero, so its
 * far shots have a city round Ted ({@link FilmChunks}). Only the centre changes; vanilla still decides the rest.
 */
@Mixin(ChunkMap.class)
public abstract class FilmChunkFocusMixin {
    @Shadow abstract int getPlayerViewDistance(ServerPlayer player);

    @ModifyExpressionValue(method = "updateChunkTracking", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
    private ChunkPos heroesEvolved$filmCenter(ChunkPos own, @Local(argsOnly = true) ServerPlayer player) {
        return FilmChunks.center(player, own, getPlayerViewDistance(player));
    }
}
