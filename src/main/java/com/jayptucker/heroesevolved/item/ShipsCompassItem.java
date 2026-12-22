package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.dungeon.NeedlePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * The Ship's Compass (docs/relics-and-dungeons.md): the freighter's own, which the fallen light struck; Aurora's relic, one
 * in a world ({@link Relics}). In either hand of whoever owns Aurora it lends stamina and calls thrown Lodes home twice as
 * fast ({@code aurora/LodeVolley}); in anyone's, its needle finds their nearest teammate ({@link NeedlePayload}).
 */
public final class ShipsCompassItem extends Item {
    /** How much longer the stamina bar of the owner of Aurora is while this is in either of their hands. */
    public static final int STAMINA = 100;
    /** How often the needle is told where to point. */
    private static final int EVERY = 20;

    public ShipsCompassItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }

    /** Whether {@code player} has it in either hand. */
    public static boolean held(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.SHIPS_COMPASS.get()) || player.getItemInHand(InteractionHand.OFF_HAND).is(ModItems.SHIPS_COMPASS.get());
    }
    /** Whether it answers {@code player}: held by the owner of Aurora. */
    public static boolean answers(ServerPlayer player) { return held(player) && NewPowers.wields(player, NewPowers.AURORA); }
    /** What it adds to {@code player}'s longest stamina now. */
    public static int stamina(ServerPlayer player) { return answers(player) ? STAMINA : 0; }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || !held(player)) return;
        PacketDistributor.sendToPlayer(player, new NeedlePayload(nearest(player)));
    }
    /** Where the nearest of {@code player}'s team stands in this dimension. */
    public static Optional<GlobalPos> nearest(ServerPlayer player) {
        ServerPlayer best = null;
        for (ServerPlayer p : player.serverLevel().players())
            if (p != player && p.isAlive() && !p.isSpectator() && Allies.allied(player, p) && (best == null || p.distanceToSqr(player) < best.distanceToSqr(player))) best = p;
        return best == null ? Optional.empty() : Optional.of(GlobalPos.of(best.level().dimension(), best.blockPosition()));
    }

    // One of a kind (item/Relics): nothing destroys it on the ground, it never despawns, and the void gives it back.
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { Relics.keep(entity); return false; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.ships_compass.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.one").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.stamina", STAMINA).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.lodes").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.needle").withStyle(ChatFormatting.GRAY));
    }
}
