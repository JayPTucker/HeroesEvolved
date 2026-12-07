package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * A vial of the Shanti strain, brewed at the Synthesis Station. Thrown like a splash potion, it bursts and everyone
 * close enough catches it ({@link ShantiService#splash}); other players only where PvP lets the thrower hurt them.
 */
public final class ShantiVialItem extends Item {
    public ShantiVialItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.5F, 0.4F);
        if (!level.isClientSide) {
            Thrown vial = new Thrown(level, player);
            vial.setItem(stack.copyWithCount(1));
            vial.shootFromRotation(player, player.getXRot(), player.getYRot(), -20, 0.5F, 1F);
            level.addFreshEntity(vial);
        }
        player.getCooldowns().addCooldown(this, 20);
        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.shanti_strain.tooltip").withStyle(ChatFormatting.GRAY));
    }

    /** The vial in flight: it bursts on whatever it meets. */
    public static final class Thrown extends ThrowableItemProjectile {
        public Thrown(EntityType<? extends Thrown> type, Level level) { super(type, level); }

        public Thrown(Level level, LivingEntity owner) { super(ModEntities.SHANTI_STRAIN.get(), owner, level); }

        @Override protected Item getDefaultItem() { return ModItems.SHANTI_STRAIN.get(); }

        @Override protected double getDefaultGravity() { return 0.05; }

        @Override protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (level() instanceof ServerLevel level) {
                ShantiService.splash(level, hit.getLocation(), getOwner());
                discard();
            }
        }
    }
}
