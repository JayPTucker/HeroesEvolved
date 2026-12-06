package com.jayptucker.heroesevolved.mixin;

import com.createsky.client.gl.GlProgram;
import com.jayptucker.heroesevolved.compat.createsky.CreateSkyHoles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create: Sky's shader programs: its cloud march gets our holes as it compiles, the program is remembered once it links,
 * and the holes go in each time it is bound ({@code compat/createsky/CreateSkyHoles}). Applied only when Create: Sky is
 * installed ({@code HeroesMixinPlugin}); a WrapOperation, so another mod wrapping the same call still runs.
 */
@Mixin(value = GlProgram.class, remap = false)
public abstract class CreateSkyShaderMixin {
    @Shadow @Final public int id;

    @WrapOperation(method = "build", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/createsky/client/gl/GlProgram;compile(ILjava/lang/String;Ljava/lang/String;)I"))
    private static int heroes$holes(int type, String source, String name, Operation<Integer> original) {
        return original.call(type, CreateSkyHoles.patch(name, source), name);
    }

    @Inject(method = "build", at = @At("RETURN"), require = 0)
    private static void heroes$built(CallbackInfoReturnable<GlProgram> cir) {
        GlProgram program = cir.getReturnValue();
        CreateSkyHoles.built(program == null ? -1 : program.id);
    }

    @Inject(method = "use", at = @At("TAIL"), require = 0)
    private void heroes$use(CallbackInfo ci) {
        CreateSkyHoles.use(id);
    }
}
