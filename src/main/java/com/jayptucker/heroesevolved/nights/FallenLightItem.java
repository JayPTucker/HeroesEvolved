package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.aurora.Lodes;
import com.jayptucker.heroesevolved.entropy.Grey;
import com.jayptucker.heroesevolved.heavyweight.Weights;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.overgrowth.Bark;
import com.jayptucker.heroesevolved.redshift.LateImages;
import com.jayptucker.heroesevolved.shade.Umbra;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.worldwalking.Shards;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A piece of fallen light: what was in a monster an old power woke in ({@link FallenLight}), and the Navigator's. Used, it
 * fills the holder's new power to the brim at once. Three carried by one group bring the Endborn on any dry night
 * ({@link Nights#PIECES}): their pods run on it. What a kept one is worth later is Chapter Two's.
 */
public final class FallenLightItem extends Item {
    public FallenLightItem() { super(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()); }

    /** What {@code p}'s new power runs on, or null while none is awake in them. */
    static @Nullable Reserve reserve(ServerPlayer p) {
        for (Reserve r : List.of(Lodes.LODES, Daylight.DAYLIGHT, Shards.SHARDS, LateImages.IMAGES, Weights.WEIGHTS, Umbra.UMBRA, Bark.BARK, Grey.GREY)) if (r.authorized(p)) return r;
        return null;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        Reserve r = reserve(p);
        if (r == null || r.pool(p).amount >= r.capacity(p) - 1e-6) {
            p.displayClientMessage(Component.translatable("item.heroesevolved.fallen_light." + (r == null ? "asleep" : "full")).withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        r.fill(p);
        stack.consume(1, p);
        p.getCooldowns().addCooldown(this, 20);
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.FALLEN_LIGHT_TAKEN, p.position(), p.position().add(0, 1, 0), 1, p, 0, MimicColors.index(r.power().getPath()) << 1 | (hand == InteractionHand.MAIN_HAND ? 0 : 1));
        level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.3F);
        level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .5F, 1.7F);
        return InteractionResultHolder.consume(stack);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.fallen_light.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.fallen_light.how").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.fallen_light.catch", Nights.PIECES).withStyle(ChatFormatting.DARK_PURPLE));
    }
}
