package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Vanilla draws no section more than a render distance below the camera, so from the top of the fall into the new world
 * ({@link LandfallClient}) there was only sky under you, and the land then came in from its hilltops down though the
 * client had held all of it for seconds. While you fall, up and down has no such limit; the sides keep theirs. Sodium has
 * its own section graph and never asks this one ({@link LandBelowSodiumMixin}).
 * <p>And while the volume's title goes to the town, how far out is counted from further on that way ({@link VolumeTitle#drawn}).
 */
@Mixin(SectionOcclusionGraph.class)
public abstract class LandBelowMixin {
    @ModifyExpressionValue(method = "getRelativeFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ViewArea;getViewDistance()I"))
    private int heroesEvolved$landBelow(int chunks) { return LandfallClient.falling() ? Math.max(chunks, 64) : chunks; }

    @ModifyVariable(method = "isInViewDistance", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private BlockPos heroesEvolved$landAhead(BlockPos from) { return VolumeTitle.town() ? BlockPos.containing(VolumeTitle.drawn(Vec3.atCenterOf(from))) : from; }
}
