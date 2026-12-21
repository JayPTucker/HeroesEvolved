package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A Nether portal can be lit in the new world and its Nether, as in the old world and its own ({@link NewWorld#litPortals}). */
@Mixin(BaseFireBlock.class)
public abstract class NewWorldPortalFireMixin {
    @ModifyReturnValue(method = "inPortalDimension", at = @At("RETURN"))
    private static boolean heroesEvolved$newWorldPortals(boolean lit, Level level) {
        return lit || NewWorld.litPortals(level);
    }
}
