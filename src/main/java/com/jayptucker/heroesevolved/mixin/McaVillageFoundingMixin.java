package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.mca.McaLink;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft Comes Alive founds a village of its own round any bell one of its people meets at, and round the first
 * building a player's blueprint reports: a family brought home became a village. Villages are only generated with the
 * world ({@code Villages.townBell}), so where there is none it founds none. These are the only two places it makes one.
 * Applied only with MCA installed ({@link HeroesMixinPlugin}); the full descriptors and {@code require = 0} mean a changed
 * MCA is left as it is rather than stopping the game.
 */
@Pseudo
@Mixin(targets = "net.conczin.mca.server.world.data.VillageManager", remap = false)
public abstract class McaVillageFoundingMixin {
    @Inject(method = "processExternalBuilding(Lnet/minecraft/core/BlockPos;Lnet/conczin/mca/resources/data/BuildingType;)Lnet/conczin/mca/server/world/data/Building$validationResult;",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void heroesevolved$noVillageRoundABell(BlockPos pos, @Coerce Object type, CallbackInfoReturnable<Object> result) {
        Object refused = McaLink.refuseVillage(this, pos);
        if (refused != null) result.setReturnValue(refused);
    }

    @Inject(method = "commitInitialRoom(Lnet/conczin/mca/server/world/data/BuildingScanResult;Ljava/lang/String;)Lnet/conczin/mca/server/world/data/Building$validationResult;",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void heroesevolved$noVillageRoundAHouse(@Coerce Object scan, String forced, CallbackInfoReturnable<Object> result) {
        Object refused = McaLink.refuseVillageForRoom(this, scan);
        if (refused != null) result.setReturnValue(refused);
    }
}
