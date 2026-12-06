package com.jayptucker.heroesevolved.guidance;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * <i>Activating Evolution</i>, Dr. Chandra Suresh's book: the player's guide. Right-click it to read the controls, the
 * rules and where to look next ({@code gui/screen/GuideScreen}, drawn as the open book). Copies wait in the bunker's
 * Records supply chest, one beside Pod 14 is Claire's own ({@link #claires}), and a copy can be made from a book and an
 * ink sac. The hero menu has no Guide tab any more: this book is the Guide. What the player sees: {@code docs/player-guidance.md}.
 */
public final class EvolutionBookItem extends Item {
    /** The custom-data flag on Claire's copy: her inscription inside the cover. */
    public static final String CLAIRE = "claire";

    public EvolutionBookItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // A static call with a plain argument: this common class never names a client type (docs/agents/servers.md).
        if (level.isClientSide) com.jayptucker.heroesevolved.client.EvolutionBookClient.open(claires(stack));
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.activating_evolution.author").withStyle(ChatFormatting.GRAY));
        if (claires(stack))
            tooltip.add(Component.translatable("item.heroesevolved.activating_evolution.claire").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("item.heroesevolved.activating_evolution.desc").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Whether {@code stack} is Claire's copy, with her inscription. */
    public static boolean claires(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(CLAIRE);
    }

    /** {@code count} ordinary copies. */
    public static ItemStack copies(int count) { return new ItemStack(ModItems.ACTIVATING_EVOLUTION.get(), count); }

    /** Claire's own copy: the same book, with a few lines of hers inside the cover. */
    public static ItemStack claires() {
        ItemStack book = copies(1);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(CLAIRE, true);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return book;
    }
}
