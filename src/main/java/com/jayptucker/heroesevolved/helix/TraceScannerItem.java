package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.trace.Traces;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The Trace Scanner (December 2026): a Company-style wand that hears what a power left behind ({@link Traces}). Anyone
 * can use it, but it hears much less than a Vibe user sees: the nearest mark within {@link #RANGE} blocks, what kind, how
 * far and which way, and roughly how old; never whose it was, never a trail's way. Each sweep burns {@link #CORONA}
 * Corona from a cell in the inventory, and it rests {@link #COOLDOWN} ticks between sweeps.
 */
public final class TraceScannerItem extends Item {
    public static final int RANGE = 24, CORONA = 1, COOLDOWN = 40;

    public TraceScannerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer scanner) || !(level instanceof ServerLevel server)) return InteractionResultHolder.sidedSuccess(stack, true);
        ItemStack cell = cell(scanner);
        if (cell.isEmpty() && !scanner.getAbilities().instabuild) {
            scanner.displayClientMessage(Component.translatable("item.heroesevolved.trace_scanner.no_cell").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!scanner.getAbilities().instabuild) CoronaCellItem.spend(cell, CORONA);
        scanner.getCooldowns().addCooldown(this, COOLDOWN);
        scanner.displayClientMessage(sweep(server, scanner.blockPosition()), true);
        level.playSound(null, scanner.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 1.5F);
        return InteractionResultHolder.consume(stack);
    }

    /** What a sweep from {@code at} tells (the line the action bar shows). */
    public static Component sweep(ServerLevel level, BlockPos at) {
        long now = Days.clock(level);
        Optional<Traces.Trace> nearest = Traces.all(level).stream()
                .filter(t -> !t.trail() && t.strength(now) > 0 && t.at().distSqr(at) <= RANGE * RANGE)
                .min(Comparator.comparingDouble(t -> t.at().distSqr(at)));
        if (nearest.isEmpty()) return Component.translatable("item.heroesevolved.trace_scanner.nothing", RANGE).withStyle(ChatFormatting.GRAY);
        Traces.Trace t = nearest.get();
        int distance = (int) Math.round(Math.sqrt(t.at().distSqr(at)));
        double dx = t.at().getX() - at.getX(), dz = t.at().getZ() - at.getZ();
        // Compass degrees: north is -Z, east is +X.
        float heading = (float) Math.toDegrees(Math.atan2(dx, -dz));
        String way = distance < 2 ? "here" : compass(heading);
        return Component.translatable("item.heroesevolved.trace_scanner.found", t.kind().noun, distance, way,
                Traces.describe(t, false, now)).withStyle(ChatFormatting.AQUA);
    }

    private static String compass(float degrees) {
        String[] points = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return points[Math.floorMod(Math.round(degrees / 45), 8)];
    }

    /** The first Corona Cell in {@code player}'s inventory that can pay a sweep, or empty. */
    static ItemStack cell(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items)
            if (CoronaCellItem.is(stack) && CoronaCellItem.charge(stack) >= CORONA) return stack;
        ItemStack off = player.getOffhandItem();
        return CoronaCellItem.is(off) && CoronaCellItem.charge(off) >= CORONA ? off : ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.trace_scanner.desc", RANGE).withStyle(ChatFormatting.GRAY));
    }
}
