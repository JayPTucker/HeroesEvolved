package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.EndBattle;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCrystal.class)
public abstract class EndCrystalBattleMixin {
    @Inject(method="hurt",at=@At("HEAD"),cancellable=true)
    private void heroes$focus(DamageSource source,float amount,CallbackInfoReturnable<Boolean> ci){
        Boolean result=EndBattle.crystalHit((EndCrystal)(Object)this,source,amount);if(result!=null)ci.setReturnValue(result);
    }
}
