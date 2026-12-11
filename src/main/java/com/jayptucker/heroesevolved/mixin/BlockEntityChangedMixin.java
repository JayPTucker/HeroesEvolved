package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.TimeRewindContainers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hears every block entity that says it changed: {@code BlockEntity.setChanged}, in both its forms, ends here, and so
 * does a chunk's own reason to save it. Rewind's captures ({@link TimeRewindContainers}) save again only what changed.
 * A static flag is read first, so this costs nothing while no one is recording.
 */
@Mixin(Level.class)
public abstract class BlockEntityChangedMixin {
    @Inject(method = "blockEntityChanged", at = @At("HEAD"))
    private void heroesevolved$noteChange(BlockPos pos, CallbackInfo ci) {
        if (TimeRewindContainers.watching && (Object) this instanceof ServerLevel level) TimeRewindContainers.changed(level, pos);
    }
}
