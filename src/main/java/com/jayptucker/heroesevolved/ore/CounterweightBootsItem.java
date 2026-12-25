package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.aerolite.AeroliteArmorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Aerolite and Ballast in one pair of boots. They are Aerolite boots in every way (light, no fall damage, a piece of its
 * full set) until their wearer holds Sneak: then they are Ballast, and drop, stand and land like it ({@link Weight}).
 */
public final class CounterweightBootsItem extends AeroliteArmorItem {
    public CounterweightBootsItem(Holder<ArmorMaterial> material, Properties properties) { super(material, Type.BOOTS, properties); }

    /** Whether {@code body} is leaning its weight on a pair of them now. */
    public static boolean heavy(LivingEntity body) {
        return body.isShiftKeyDown() && body.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof CounterweightBootsItem;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("item.heroesevolved.counterweight_boots.does").withStyle(s -> s.withColor(Gift.WEIGHT.color)));
        lines.add(Component.translatable("item.heroesevolved.counterweight_boots.slam").withStyle(ChatFormatting.GRAY));
    }
}
