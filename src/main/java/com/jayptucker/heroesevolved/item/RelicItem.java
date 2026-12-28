package com.jayptucker.heroesevolved.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/**
 * A relic of the new world (docs/relics-and-dungeons.md): one in a world ({@link Relics}), and worn. Used, it is put on or taken off
 * ({@link RelicsWorn}), and it does on the body what it does in a hand.
 */
public abstract class RelicItem extends Item {
    protected RelicItem(Properties properties) { super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof net.minecraft.server.level.ServerPlayer p) RelicsWorn.toggle(p, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
    /** (It shines in the pack while it is on.) */
    @Override public boolean isFoil(ItemStack stack) { return RelicsWorn.put(stack); }

    // One of a kind (item/Relics): nothing destroys it on the ground, it never despawns, and the void gives it back.
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { RelicsWorn.fell(stack); Relics.keep(entity); return false; }
}
