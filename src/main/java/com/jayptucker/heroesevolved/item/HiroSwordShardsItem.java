package com.jayptucker.heroesevolved.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * What is left of Hiro's sword once Sylar's dying strike shatters it (time/TimeCrack; docs/2.0-plan.md, "Hiro's
 * sword"): the hilt and the broken blade, in the holder's hands or wherever the sword lay. Kept like a relic (nothing
 * destroys it, it never despawns, the void gives it back), and it does nothing: the way back is closed. Drawn from the
 * sword's own parts (tools/generate-hiro-sword.py).
 */
public final class HiroSwordShardsItem extends Item {
    public HiroSwordShardsItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override public boolean canBeHurtBy(ItemStack stack, net.minecraft.world.damagesource.DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, net.minecraft.world.level.Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        Relics.keep(entity);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.closed").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
