package com.jayptucker.heroesevolved.mixin;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** What an enchanting table's three choices would really give (Duplication's Second Opinion). */
@Mixin(EnchantmentMenu.class)
public interface EnchantmentMenuAccessor {
    @Invoker("getEnchantmentList") List<EnchantmentInstance> heroes$list(RegistryAccess access, ItemStack stack, int slot, int cost);
    @Accessor("access") net.minecraft.world.inventory.ContainerLevelAccess heroes$access();
}
