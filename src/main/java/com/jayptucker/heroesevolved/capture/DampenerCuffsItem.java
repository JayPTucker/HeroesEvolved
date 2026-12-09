package com.jayptucker.heroesevolved.capture;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Dampener Cuffs. Used on a player who can't stop you (downed, asleep, already dampened) or who lets you (crouching):
 * their hands are bound and their power is off until someone unlocks them or they struggle free ({@link Cuffs}).
 */
public class DampenerCuffsItem extends Item {
    public DampenerCuffsItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) return InteractionResult.PASS;
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer by) || !(target instanceof ServerPlayer wearer)) return InteractionResult.PASS;
        if (!Cuffs.mayCuff(by, wearer)) {
            by.displayClientMessage(Component.translatable(Cuffs.cuffed(wearer) ? "cuffs.heroesevolved.already" : "cuffs.heroesevolved.refused")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        Cuffs.cuff(wearer, false);
        by.sendSystemMessage(Component.translatable("cuffs.heroesevolved.you_cuffed", wearer.getDisplayName()).withStyle(ChatFormatting.GOLD));
        if (!by.isCreative()) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.dampener_cuffs.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.dampener_cuffs.desc2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
