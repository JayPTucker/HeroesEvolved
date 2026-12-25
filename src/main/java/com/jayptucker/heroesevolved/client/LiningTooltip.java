package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hazard.Suits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** "Lined with lead", under the name of any armour that is (hazard/SuitPatterns). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LiningTooltip {
    private LiningTooltip() {}

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        if (!Suits.lined(event.getItemStack())) return;
        event.getToolTip().add(Math.min(1, event.getToolTip().size()), Component.translatable("item.heroesevolved.lead_lined").withStyle(ChatFormatting.GREEN));
    }
}
