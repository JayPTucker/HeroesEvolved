package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import net.minecraft.util.Tuple;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The same ({@link ForceFieldLaterMixin}) for the queue every mod made with MCreator carries, a list of pairs of what to do and in
 * how many ticks: half their weapons strike a moment after they are used, when nothing says any more who used them.
 */
@Mixin(Tuple.class)
public abstract class ForceFieldQueueMixin<A> {
    @Shadow private A a;

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void heroesevolved$whose(CallbackInfo ci) { if (a instanceof Runnable work) a = (A) Act.kept(work); }
}
