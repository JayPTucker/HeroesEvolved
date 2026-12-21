package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Chests, barrels and other containers filled in the new world lose the items of mods its config file leaves out, after
 * every loot modifier has had its say ({@link NewWorldGen#filterLoot}). Loot anywhere else is untouched.
 */
@Mixin(LootTable.class)
public abstract class NewWorldLootMixin {
    @WrapOperation(method = "fill", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<ItemStack> heroesEvolved$leaveOutLoot(LootTable table, LootContext context, Operation<ObjectArrayList<ItemStack>> original) {
        ObjectArrayList<ItemStack> loot = original.call(table, context);
        NewWorldGen.filterLoot(context.getLevel(), loot);
        return loot;
    }
}
