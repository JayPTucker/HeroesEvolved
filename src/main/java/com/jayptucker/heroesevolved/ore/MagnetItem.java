package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A horseshoe of Polarite: used, it switches on and off; carried and on, it brings dropped things to you ({@link Polarity#pull}). */
public final class MagnetItem extends Item {
    public MagnetItem(Properties properties) { super(properties); }

    public static boolean on(ItemStack stack) { return stack.getItem() instanceof MagnetItem && stack.getOrDefault(OreItems.ON.get(), false); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean now = !on(stack);
        if (now) stack.set(OreItems.ON.get(), true); else stack.remove(OreItems.ON.get());
        if (!level.isClientSide) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, .4F, now ? 1.7F : 1.2F);
            player.displayClientMessage(Component.translatable("item.heroesevolved.polarite_magnet." + (now ? "on" : "off")), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer p && on(stack)) Polarity.pull(p, Polarity.MAGNET);
    }

    @Override public boolean isFoil(ItemStack stack) { return on(stack) || super.isFoil(stack); }

    @Override public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slotChanged) { return slotChanged; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.polarite_magnet.does", (int) Polarity.MAGNET).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.polarite_magnet." + (on(stack) ? "on" : "off")).withStyle(on(stack) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }
}
