package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.List;

/**
 * Dayglass Rounds, for any gun: hold them in one hand and the gun in the other, and use them. The gun's next
 * {@link #EACH} shots break into sunlight where they land ({@link Sunglass#spark}), on top of whatever its own bullets do. They are
 * counted on the gun ({@link OreGear#ROUNDS}), one for each pull of the trigger, a shotgun's whole blast too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DayglassRounds extends Item {
    /** How many shots one box is, and the most a gun holds. */
    public static final int EACH = 30, MOST = 120;
    private static final String LIT = HeroesEvolved.MOD_ID + "_dayglass", SHOT = HeroesEvolved.MOD_ID + "_dayglass_shot";

    public DayglassRounds(Properties properties) { super(properties); }

    /** How many are left in {@code gun}. */
    public static int left(ItemStack gun) { return gun.getOrDefault(OreGear.ROUNDS.get(), 0); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemStack gun = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (PowerWeapons.gunId(gun) == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("item.heroesevolved.dayglass_rounds.no_gun").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        if (left(gun) + EACH > MOST) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("item.heroesevolved.dayglass_rounds.full", left(gun)).withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide) {
            gun.set(OreGear.ROUNDS.get(), left(gun) + EACH);
            stack.consume(1, player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, .8F, 1.6F);
            player.displayClientMessage(Component.translatable("item.heroesevolved.dayglass_rounds.loaded", left(gun)).withStyle(s -> s.withColor(Gift.DAYLIGHT.color)), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** A bullet leaves a gun that holds some: it is one of them. */
    @SubscribeEvent
    public static void fired(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Projectile round)
                || !(round.getOwner() instanceof LivingEntity shooter)) return;
        ItemStack gun = shooter.getMainHandItem();
        int left = left(gun);
        long last = shooter.getPersistentData().getLong(SHOT), now = level.getGameTime();
        if (left <= 0 && now != last || !PowerWeapons.isBullet(round)) return;
        round.getPersistentData().putBoolean(LIT, true);
        // One blast of a shotgun, or a burst in one tick, is one shot.
        if (now == last && now > 0) return;
        shooter.getPersistentData().putLong(SHOT, now);
        if (left > 1) gun.set(OreGear.ROUNDS.get(), left - 1); else gun.remove(OreGear.ROUNDS.get());
    }

    /** One of a gun's bullets landed at {@code at}, on {@code struck} if it was anybody ({@code weapons/TaczLink}). */
    public static void landed(Entity round, Vec3 at, LivingEntity struck) {
        if (!(round.level() instanceof ServerLevel level) || !round.getPersistentData().getBoolean(LIT)) return;
        round.getPersistentData().remove(LIT);
        Sunglass.spark(level, at, round instanceof Projectile p ? p.getOwner() : null, round, struck);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.dayglass_rounds.does", EACH).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.dayglass_rounds.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
