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
 * black lacquered katana, a black wrap) but for the gold mark on the grip, which is the user's ({@code tools/hiro_mark.py}), drawn by its own model.
 */
public final class HiroSwordItem extends SwordItem {
    /** How much longer the stamina bar of the owner of Space-Time is while this is in either of their hands. */
    public static final int STAMINA = 100;

    public HiroSwordItem() {
        super(Tiers.NETHERITE, new Item.Properties()
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.2F))
                .stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true)));
    }

    /** What the sword adds to {@code player}'s longest stamina now: {@link #STAMINA} for the owner of Space-Time holding it, else 0. */
    public static int stamina(net.minecraft.server.level.ServerPlayer player) {
        return com.jayptucker.heroesevolved.time.wayback.WayBack.holdsSword(player)
                && com.jayptucker.heroesevolved.time.SpaceTimeService.awakened(player) ? STAMINA : 0;
    }

    /** Its own cuts in place of vanilla's swing ({@code sword/KatanaMotion}); mining, and using a block, still swing as vanilla has it. */
    @Override public boolean onEntitySwing(ItemStack stack, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand) {
        // The server's own swing goes on (the way back reads it, and it is what tells other clients' vanilla).
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND && entity.level().isClientSide
                && com.jayptucker.heroesevolved.client.KatanaClient.swing(entity);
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
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.stamina", STAMINA).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (String line : new String[] {"hang", "moves", "needs", "wayback"})
            lines.add(Component.translatable("item.heroesevolved.hiro_sword." + line).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
