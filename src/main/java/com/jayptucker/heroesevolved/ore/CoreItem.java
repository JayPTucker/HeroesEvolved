package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** An ore's core for the Eclipse Chestplate: worn in it, while it is charged, it gives the ore's {@link Gift}. */
public final class CoreItem extends Item {
    final Gift gift;

    public CoreItem(Gift gift, Properties properties) { super(properties); this.gift = gift; }

    public Gift gift() { return gift; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) { tell(gift, lines); }

    /** What a core does and how it goes in (the Inheritance Core's tooltip too). */
    public static void tell(Gift gift, List<Component> lines) {
        lines.add(Component.translatable(gift.key()).withStyle(s -> s.withColor(gift.color)));
        if (gift == Gift.DAYLIGHT) lines.add(Component.translatable("ore.heroesevolved.gift.daylight.core").withStyle(s -> s.withColor(gift.color)));
        lines.add(Component.translatable("ore.heroesevolved.core.how").withStyle(ChatFormatting.GRAY));
    }
}
