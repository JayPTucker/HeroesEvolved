package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.LongPredicate;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Putting a chunk's creatures away can load another chunk (one of them is asked something about the ground as it goes), and
 * that changes the very set the game is walking: "Exception ticking world", and the world is down (December 23, 2026, leaving
 * Noonday). Here the set is walked as it was, each chunk once, if it is still waiting.
 */
@Mixin(PersistentEntitySectionManager.class)
public abstract class EntityUnloadMixin {
    @Unique private boolean heroesevolved$putsAway, heroesevolved$told;

    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/LongSet;removeIf(Lit/unimi/dsi/fastutil/longs/LongPredicate;)Z"))
    private boolean heroesevolved$each(LongSet waiting, LongPredicate gone, Operation<Boolean> all) {
        if (waiting.isEmpty()) return false;
        boolean any = false;
        heroesevolved$putsAway = true;
        try {
            for (long chunk : waiting.toLongArray()) if (waiting.contains(chunk) && gone.test(chunk)) any |= waiting.remove(chunk);
        } finally { heroesevolved$putsAway = false; }
        return any;
    }
    /** Whoever does that is named in the log, once. */
    @Inject(method = "updateChunkStatus(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/entity/Visibility;)V", at = @At("HEAD"))
    private void heroesevolved$changes(ChunkPos chunk, Visibility now, CallbackInfo ci) {
        if (!heroesevolved$putsAway || heroesevolved$told) return;
        heroesevolved$told = true;
        HeroesEvolved.LOGGER.warn("Chunk {} became {} while creatures of another were being put away", chunk, now, new Throwable("by"));
    }
}
