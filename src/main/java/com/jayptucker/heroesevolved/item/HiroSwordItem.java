package com.jayptucker.heroesevolved.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;

import java.util.List;

/**
 * Hiro Nakamura's sword: the katana Sylar carries out of nowhere at the end of the Last Day and runs Peter through with
 * (story/prologue/LastDayFinale). One of a kind: there is one in a world ({@link Relics}: the first duel against Sylar won
 * gives it), and it is never worn down. Our own design (a
 * black lacquered katana, a black wrap, a small gold mark of our own on the grip), drawn by its own model.
 */
public final class HiroSwordItem extends SwordItem {
    public HiroSwordItem() {
        super(Tiers.NETHERITE, new Item.Properties()
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.2F))
                .stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true)));
    }

    // One of a kind (item/Relics): nothing destroys it on the ground, it never despawns, and the void gives it back.
    @Override public boolean canBeHurtBy(ItemStack stack, net.minecraft.world.damagesource.DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, net.minecraft.world.level.Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        Relics.keep(entity);
        // Lying somewhere unloaded when time cracked (time/TimeCrack): it shatters as soon as it is here again.
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel level && com.jayptucker.heroesevolved.time.TimeCrack.cracked(level.getServer()))
            com.jayptucker.heroesevolved.time.TimeCrack.shatter(entity);
        return false;
    }

    /** Carried somehow past the crack (time/TimeCrack): it shatters in the pack it is in. */
    @Override public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && com.jayptucker.heroesevolved.time.TimeCrack.cracked(player.getServer()))
            com.jayptucker.heroesevolved.time.TimeCrack.shatter(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.one").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.wayback").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
