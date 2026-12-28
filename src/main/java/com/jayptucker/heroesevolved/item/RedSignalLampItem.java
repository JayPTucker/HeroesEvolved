package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sunborn.SunbornNodes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Red Signal Lamp (docs/the-nine-fourteen.md): what Hugh ran down the line with, too late, and what held the 9:14; Redshift's relic, one in a world ({@link Relics}).
 * On red nothing arrives, so a runner's own speed waits for them while they stand, and they are a quarter faster with it ({@code redshift/Run}); on anybody else it does it
 * to whoever comes near them ({@code relic/OnRed}). It never goes out, and while it is holding something it burns all the way up.
 */
public final class RedSignalLampItem extends RelicItem {
    /** How much faster a runner is with it on them; and how long it keeps what they had for them once they stop (ticks). */
    public static final double FASTER = 1.25;
    public static final int KEEPS = 60;
    /** Under these in its custom data, the game time it is up until, and how long that was from when it went up. */
    private static final String UP = "up_until", FOR = "up_for";

    public RedSignalLampItem() { super(new Item.Properties()); }

    /** The one on {@code player}, in either hand or worn, or {@link ItemStack#EMPTY}. */
    public static ItemStack on(Player player) { return RelicsWorn.on(player, ModItems.RED_SIGNAL_LAMP.get()); }
    /** Whether it answers {@code player}: it is on the owner of Redshift. */
    public static boolean answers(ServerPlayer player) { return !on(player).isEmpty() && NewPowers.wields(player, NewPowers.REDSHIFT); }

    /** It is holding something, for so long (0: it has let go). */
    public static void burns(ItemStack stack, Level level, int ticks) {
        if (stack.isEmpty() || ticks <= 0 && left(stack, level) <= 0) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (ticks <= 0) { tag.remove(UP); tag.remove(FOR); return; }
            tag.putLong(UP, level.getGameTime() + ticks);
            tag.putInt(FOR, ticks);
        });
    }
    private static long left(ItemStack stack, Level level) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (level == null || data == null || !data.contains(UP)) return 0;
        var tag = data.copyTag();
        long left = tag.getLong(UP) - level.getGameTime();
        // (A world's clock set back must not leave it burning.)
        return left > tag.getInt(FOR) ? 0 : Math.max(0, left);
    }
    /** How much of what it is holding is left to it, 1 down to 0. */
    public static float holds(ItemStack stack, Level level) {
        long left = left(stack, level);
        return left <= 0 ? 0 : left / (float) Math.max(1, stack.get(DataComponents.CUSTOM_DATA).copyTag().getInt(FOR));
    }
    public static int seconds(ItemStack stack, Level level) { return (int) (left(stack, level) + 19) / 20; }

    /** How often it is looked at, how bright it is to see by, how much brighter while it holds something, and only where it is darker than this (ticks and light levels). */
    private static final int EVERY = 5, SMALL = 8, UP_BRIGHT = 14, DARK = 7;
    /** It is only ever a small light, and it goes where they go. Holding something it lights whatever it holds. */
    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || on(p) != stack || p.isSpectator()) return;
        boolean up = left(stack, level) > 0;
        BlockPos at = BlockPos.containing(p.position().add(0, 1.1, 0));
        ServerLevel world = p.serverLevel();
        // (It has let go: what is lit brighter than this goes out by itself, and then it is a small light again.)
        if (!up && world.isLoaded(at) && world.getBlockState(at).is(Blocks.LIGHT) && world.getBlockState(at).getValue(LightBlock.LEVEL) > SMALL) return;
        if (world.isLoaded(at) && (world.getMaxLocalRawBrightness(at) < DARK || SunbornNodes.lights(world, at))) SunbornNodes.lightBlock(world, Vec3.atCenterOf(at), EVERY * 2 + 2, up ? UP_BRIGHT : SMALL);
    }

    /** (It burns up and down in the hand without the hand going down for it.) */
    @Override public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slot) { return slot || !ItemStack.isSameItem(was, now); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String key = "item.heroesevolved.red_signal_lamp.";
        lines.add(Component.translatable(key + "lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.one").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(key + "runner", Math.round((FASTER - 1) * 100), KEEPS / 20).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key + "light").withStyle(ChatFormatting.GRAY));
        lines.add(com.jayptucker.heroesevolved.relic.RelicMoves.Move.LAMP.help().copy().withStyle(ChatFormatting.GREEN));
        lines.add(RelicsWorn.how(stack));
    }
}
