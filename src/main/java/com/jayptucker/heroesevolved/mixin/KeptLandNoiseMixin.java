package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.KeptLand;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The old world's own land is shaped by Minecraft's own noises, not a terrain mod's under the same names ({@link KeptLand}). */
@Mixin(RandomState.class)
public abstract class KeptLandNoiseMixin {
    @ModifyVariable(method = "create(Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/core/HolderGetter;J)Lnet/minecraft/world/level/levelgen/RandomState;",
            at = @At("HEAD"), argsOnly = true)
    private static HolderGetter<NormalNoise.NoiseParameters> heroesEvolved$ownNoises(HolderGetter<NormalNoise.NoiseParameters> noises, NoiseGeneratorSettings settings) {
        return KeptLand.noises(settings, noises);
    }
}
