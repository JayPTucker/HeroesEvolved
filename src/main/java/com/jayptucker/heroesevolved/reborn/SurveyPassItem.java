package com.jayptucker.heroesevolved.reborn;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Wendell's pass to Noonday ({@link ColdRoom}): the sun arrays' own card, on a lanyard. It is there to be held and shown: no door
 * needs this very one, because a lost pass must never shut anybody out of the story.
 */
public final class SurveyPassItem extends Item {
    public SurveyPassItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.survey_pass.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.survey_pass.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
