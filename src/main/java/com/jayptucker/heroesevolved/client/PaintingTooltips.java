package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.foretold.Foretold;
import com.jayptucker.heroesevolved.foretold.Painting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Under one of Isaac's canvases ({@link Painting}): what it shows and when, read from the day the painting carries and the
 * world's clock, so the player knows to be there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PaintingTooltips {
    private PaintingTooltips() {}

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (Painting.id(stack) == null) return;
        CompoundTag t = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(Painting.TAG);
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long day = t.getLong("day"), now = level.getDayTime() / 24_000, time = level.getDayTime() % 24_000;
        int from = t.getInt("from"), to = t.getInt("to");
        String hours = switch (t.getString("kind")) {
            case "METEOR" -> "at night";
            case "FUGITIVE" -> "at dusk";
            default -> "by day";
        };
        String when;
        if (now < day) when = (day - now == 1 ? "Tomorrow, " : "In " + (day - now) + " days, ") + hours + ", by the look of the light.";
        else if (now == day && time < from) when = "Today, " + hours + ", by the look of the light.";
        else if (now <= day + Foretold.LAPSE_DAYS && (now > day || time <= to))
            when = "Its hour has come. It waits for someone to be there to see it.";
        else if (now <= day + Foretold.LAPSE_DAYS) when = "Not today after all. Tomorrow, " + hours + ", if someone is there.";
        else when = "The paint has dried. Whatever it showed came and went unseen.";
        var tip = event.getToolTip();
        int at = Math.min(1, tip.size());
        tip.add(at, Component.literal(t.getString("what")).withStyle(ChatFormatting.YELLOW));
        tip.add(at + 1, Component.literal(when).withStyle(ChatFormatting.AQUA));
        tip.add(at + 2, Component.literal("Be within " + (int) Foretold.WITNESS + " blocks of the place. Hold it as a map to look.")
                .withStyle(ChatFormatting.GRAY));
    }
}
