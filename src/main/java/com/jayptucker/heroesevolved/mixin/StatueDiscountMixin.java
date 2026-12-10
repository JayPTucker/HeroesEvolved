package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.village.Statues;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A hero whose golden statue stands in a village pays a fifth less there (Trello #269). Vanilla prices a trade for the
 * player in {@code updateSpecialPrices} as trading starts, from a right-click or from MCA's Trade button (both call
 * {@code startTrading}), and resets the prices when trading stops, so the discount added here never reaches anyone else.
 */
@Mixin(Villager.class)
public abstract class StatueDiscountMixin {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void heroes$statueDiscount(Player player, CallbackInfo ci) {
        Statues.priced((Villager) (Object) this, player);
    }
}
