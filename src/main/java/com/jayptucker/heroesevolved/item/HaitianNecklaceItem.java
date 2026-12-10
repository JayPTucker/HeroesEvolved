package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Haitian's necklace (December 2026): an off-white S of a pendant on a silver ring and a suede cord, the only one in
 * the world ({@link Relics}). Use it to put it on or take it off; worn, it hangs on your chest ({@code client/NecklaceLayer}).
 * Worn (anywhere in your inventory), every power within sixteen blocks is quiet, yours too, as in a dampener's field
 * ({@link #worn} and {@code dampener/NecklaceField}, which {@code Dampening.dampened} asks), so nothing can copy or take
 * yours either; no telepath can reach
 * your mind; the Company loses track of you (no attention, no new operation against you); and Sylar can't find you.
 */
public final class HaitianNecklaceItem extends Item {
    private static final String WORN = "worn";

    public HaitianNecklaceItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    /** Whether {@code stack} is the necklace and is being worn. */
    public static boolean isWorn(ItemStack stack) {
        if (!stack.is(ModItems.HAITIAN_NECKLACE.get())) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(WORN);
    }

    /** The one question: does {@code entity} wear the necklace now? */
    public static boolean worn(Entity entity) {
        return entity instanceof Player player && !player.isSpectator() && player.getInventory().contains(HaitianNecklaceItem::isWorn);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer server)) return InteractionResultHolder.success(stack);
        boolean on = !isWorn(stack);
        // One around the neck at a time: putting this one on takes off any other (there should be no other).
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(WORN, on);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        server.sendSystemMessage(Component.translatable(on ? "relic.heroesevolved.necklace_on" : "relic.heroesevolved.necklace_off")
                .withStyle(on ? ChatFormatting.GRAY : ChatFormatting.AQUA));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.ARMOR_EQUIP_CHAIN.value() : SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS, .8F, on ? .7F : 1F);
        if (on) com.jayptucker.heroesevolved.dampener.NecklaceField.wear(server);
        com.jayptucker.heroesevolved.dampener.NecklaceField.tell(server);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(server);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override public boolean isFoil(ItemStack stack) { return isWorn(stack); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.haitian_necklace.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable(isWorn(stack) ? "item.heroesevolved.haitian_necklace.worn" : "item.heroesevolved.haitian_necklace.off")
                .withStyle(isWorn(stack) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("item.heroesevolved.haitian_necklace.one").withStyle(ChatFormatting.DARK_GRAY));
    }

    // One of a kind: nothing destroys it on the ground, it never despawns, and the void gives it back.
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Relics.keep(entity);
        return false;
    }
}
