package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.newworld.KeptLand;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The new world's land follows its config file ({@code config/heroesevolved-new-world.toml}, {@link NewWorldGen}): as the
 * server makes each of its three levels, the generator from its data file is swapped for one with the terrain and biomes
 * the file names, less the biomes it leaves out. The old world's is swapped only when the file asks for its land to be kept
 * from a terrain mod ({@link KeptLand}); every other level keeps its own.
 */
@Mixin(ServerLevel.class)
public abstract class NewWorldTerrainMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/dimension/LevelStem;generator()Lnet/minecraft/world/level/chunk/ChunkGenerator;"))
    private ChunkGenerator heroesEvolved$newWorldTerrain(LevelStem stem, Operation<ChunkGenerator> original) {
        ServerLevel self = (ServerLevel) (Object) this;
        return KeptLand.generator(self.dimension(), NewWorldGen.generator(self.dimension(), original.call(stem), self.registryAccess()));
    }
}
