package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.dungeon.NeedlePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * The Ship's Compass (docs/relics-and-dungeons.md): the freighter's own, which the fallen light struck; Aurora's relic, one
 * in a world ({@link Relics}). On whoever owns Aurora, in a hand or at the hip ({@link RelicsWorn}), it calls thrown Lodes home twice as
 * fast ({@code aurora/LodeVolley}); on anyone, its needle finds their nearest teammate ({@link NeedlePayload}).
 */
public final class ShipsCompassItem extends RelicItem {
    /** How often the needle is told where to point. */
    private static final int EVERY = 20;
    /** How many more Lodes an Aurora has room for with it on ({@code aurora/Lodes}). */
    public static final int LODES = 4;

    public ShipsCompassItem() { super(new Item.Properties()); }

    /** Whether {@code player} has it in either hand, or on. */
    public static boolean on(Player player) { return !RelicsWorn.on(player, ModItems.SHIPS_COMPASS.get()).isEmpty(); }
    /** Whether it answers {@code player}: it is on the owner of Aurora. */
    public static boolean answers(ServerPlayer player) { return on(player) && NewPowers.wields(player, NewPowers.AURORA); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || !on(player)) return;
        PacketDistributor.sendToPlayer(player, new NeedlePayload(nearest(player)));
    }
    /** Where the nearest of {@code player}'s team stands in this dimension. */
    public static Optional<GlobalPos> nearest(ServerPlayer player) {
        ServerPlayer friend = friend(player);
        return friend == null ? Optional.empty() : Optional.of(GlobalPos.of(friend.level().dimension(), friend.blockPosition()));
    }
    /** Who that is: the needle points at them, and {@code relic/FollowTheNeedle} goes to them. */
    public static @Nullable ServerPlayer friend(ServerPlayer player) {
        ServerPlayer best = null;
        for (ServerPlayer p : player.serverLevel().players())
            if (p != player && p.isAlive() && !p.isSpectator() && Allies.allied(player, p) && (best == null || p.distanceToSqr(player) < best.distanceToSqr(player))) best = p;
        return best;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.ships_compass.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.one").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.lodes", LODES).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.needle").withStyle(ChatFormatting.GRAY));
        lines.add(com.jayptucker.heroesevolved.relic.RelicMoves.Move.COMPASS.help().copy().withStyle(ChatFormatting.GREEN));
        lines.add(RelicsWorn.how(stack));
    }
}
