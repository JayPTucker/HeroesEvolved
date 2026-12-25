package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.dampener.Nullifier;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.text.NumberFormat;
import java.util.Locale;

/** The Nullifier's and the Longshot's battery, and an Ability Dampener's or a Force Field Generator's stored charge, under their names. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DampenerTooltips {
    private DampenerTooltips() {}

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        NumberFormat n = NumberFormat.getIntegerInstance(Locale.ROOT);
        if (stack.is(ModItems.ABILITY_DAMPENER.get())) {
            int stored = stack.getOrDefault(ModItems.STORED_ENERGY.get(), 0);
            int upgrades = DampenerGeometry.upgrades(stack.getOrDefault(ModItems.DAMPENER_UPGRADES.get(), 0));
            event.getToolTip().add(1, Component.translatable("block.heroesevolved.ability_dampener.stored",
                    n.format(stored), n.format(DampenerGeometry.capacity(upgrades))).withStyle(ChatFormatting.AQUA));
            int line = 2;
            if (upgrades > 0) event.getToolTip().add(line++, Component.translatable("block.heroesevolved.ability_dampener.fitted",
                    upgrades, DampenerGeometry.MAX_UPGRADES, DampenerGeometry.UPGRADE_RADII[upgrades - 1]).withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(line, Component.translatable("block.heroesevolved.ability_dampener.desc").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(ModItems.DAMPENER_RANGE_UPGRADE.get())) {
            int[] r = DampenerGeometry.UPGRADE_RADII;
            event.getToolTip().add(1, Component.translatable("item.heroesevolved.dampener_range_upgrade.desc", r[0], r[1], r[2],
                    DampenerGeometry.MAX_UPGRADES, n.format(DampenerGeometry.UPGRADE_BATTERY)).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(ModItems.FORCE_FIELD_GENERATOR.get())) {
            int level = FieldGeometry.level(stack.getOrDefault(ModItems.FIELD_LEVEL.get(), 1));
            event.getToolTip().add(1, Component.translatable("block.heroesevolved.force_field_generator.stored", level, FieldGeometry.LEVELS,
                    n.format(stack.getOrDefault(ModItems.STORED_ENERGY.get(), 0)), n.format(FieldGeometry.battery(level))).withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(2, Component.translatable("block.heroesevolved.force_field_generator.desc").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(ModItems.FIELD_COIL.get())) {
            event.getToolTip().add(1, Component.translatable("item.heroesevolved.field_coil.desc", FieldGeometry.coils(2), FieldGeometry.coils(3),
                    FieldGeometry.coils(4), FieldGeometry.coils(5)).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!Nullifier.is(stack)) return;
        int at = Math.min(1, event.getToolTip().size());
        event.getToolTip().add(at, Component.translatable("item.heroesevolved.nullifier.battery", Nullifier.rounds(stack),
                Nullifier.batteryRounds(stack), n.format(Nullifier.stored(stack))).withStyle(ChatFormatting.AQUA));
        event.getToolTip().add(at + 1, Component.translatable("item.heroesevolved.nullifier.how").withStyle(ChatFormatting.GRAY));
    }
}
