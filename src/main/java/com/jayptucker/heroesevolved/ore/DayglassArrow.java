package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** An arrow headed with Dayglass. Where it lands it breaks, and lets its sunlight go ({@link Sunglass#burst}); so there is no picking it up again. */
public final class DayglassArrow extends AbstractArrow {
    public DayglassArrow(EntityType<? extends DayglassArrow> type, Level level) { super(type, level); }

    DayglassArrow(Level level, LivingEntity owner, ItemStack stack, @Nullable ItemStack weapon) { super(OreGear.DAYGLASS_ARROW_ENTITY.get(), owner, level, stack, weapon); }
    DayglassArrow(Level level, double x, double y, double z, ItemStack stack) { super(OreGear.DAYGLASS_ARROW_ENTITY.get(), x, y, z, level, stack, null); }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(OreGear.DAYGLASS_ARROW.get()); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && !inGround && random.nextInt(2) == 0) level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
    }

    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level) || hit.getType() == HitResult.Type.MISS || isRemoved() && hit.getType() == HitResult.Type.BLOCK) return;
        Sunglass.burst(level, hit.getLocation(), getOwner(), this);
        discard();
    }

    /** The arrow in a quiver. */
    public static final class Ammo extends ArrowItem {
        public Ammo(Properties properties) { super(properties); }

        @Override public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
            return new DayglassArrow(level, shooter, ammo.copyWithCount(1), weapon);
        }

        @Override public Projectile asProjectile(Level level, Position at, ItemStack stack, Direction way) {
            DayglassArrow arrow = new DayglassArrow(level, at.x(), at.y(), at.z(), stack.copyWithCount(1));
            arrow.pickup = Pickup.ALLOWED;
            return arrow;
        }

        /** It is made of glass, not of whatever a bow remembers: Infinity doesn't make more. */
        @Override public boolean isInfinite(ItemStack ammo, ItemStack bow, LivingEntity shooter) { return false; }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.heroesevolved.dayglass_arrow.does", (int) Sunglass.BURST).withStyle(ChatFormatting.GRAY));
        }
    }
}
