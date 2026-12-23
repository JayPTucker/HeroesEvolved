package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.town.Downstairs;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashMap;
import java.util.Map;

/** The ground over the rooms under the first town's lab goes to the players' games as if nobody had dug there ({@link Downstairs}). */
@Mixin(ClientboundLevelChunkPacketData.class)
public abstract class VeiledChunkMixin {
    @ModifyExpressionValue(method = {"calculateChunkSize", "extractChunkData"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;"))
    private static LevelChunkSection[] heroesevolved$veiled(LevelChunkSection[] sections, @Local(argsOnly = true) LevelChunk chunk) {
        return Downstairs.sent(chunk, sections);
    }

    @ModifyExpressionValue(method = "<init>(Lnet/minecraft/world/level/chunk/LevelChunk;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;getBlockEntities()Ljava/util/Map;"))
    private Map<BlockPos, BlockEntity> heroesevolved$veiledChests(Map<BlockPos, BlockEntity> all, @Local(argsOnly = true) LevelChunk chunk) {
        boolean any = false;
        for (BlockPos at : all.keySet()) if (Downstairs.secret(chunk, at)) { any = true; break; }
        if (!any) return all;
        Map<BlockPos, BlockEntity> out = new HashMap<>(all);
        out.keySet().removeIf(at -> Downstairs.secret(chunk, at));
        return out;
    }
}
