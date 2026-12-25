package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.TickTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** What is put off till later on the server is still the doing of whoever's turn it was ({@link Act#kept}). */
@Mixin(TickTask.class)
public abstract class ForceFieldLaterMixin {
    @Unique private Runnable heroesevolved$theirs;

    @org.spongepowered.asm.mixin.injection.Inject(method = "<init>", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
    private void heroesevolved$whose(int tick, Runnable work, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        Runnable kept = Act.kept(work);
        if (kept != work) heroesevolved$theirs = kept;
    }
    @WrapMethod(method = "run")
    private void heroesevolved$theirTurn(Operation<Void> original) {
        if (heroesevolved$theirs == null) original.call(); else heroesevolved$theirs.run();
    }
}
