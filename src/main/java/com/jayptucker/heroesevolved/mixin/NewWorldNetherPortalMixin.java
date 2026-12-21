package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.portal.DimensionTransition;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Nether portal in the new world leads to its own Nether, and back ({@link NewWorld#netherPortalTo}); everywhere else
 * vanilla's own rule. The way there is vanilla's (the same scale, search and portal making), only the pair differs.
 */
@Mixin(NetherPortalBlock.class)
public abstract class NewWorldNetherPortalMixin {
    @Shadow @Nullable
    protected abstract DimensionTransition getExitPortal(ServerLevel level, Entity entity, BlockPos pos, BlockPos exitPos, boolean isNether, WorldBorder worldBorder);

    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void heroesEvolved$newWorldPair(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<DimensionTransition> result) {
        ResourceKey<Level> to = NewWorld.netherPortalTo(level.dimension());
        if (to == null) return;
        ServerLevel target = level.getServer().getLevel(to);
        if (target == null) { result.setReturnValue(null); return; }
        WorldBorder border = target.getWorldBorder();
        double scale = DimensionType.getTeleportationScale(level.dimensionType(), target.dimensionType());
        BlockPos exit = border.clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);
        result.setReturnValue(getExitPortal(target, entity, pos, exit, NewWorld.NETHER.equals(to), border));
    }
}
