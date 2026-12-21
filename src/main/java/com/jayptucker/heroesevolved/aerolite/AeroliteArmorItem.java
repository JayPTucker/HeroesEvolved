package com.jayptucker.heroesevolved.aerolite;

import com.google.common.base.Suppliers;
import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/**
 * A piece of Aerolite armour: a tier past netherite, and light. Each piece takes {@link #LIGHTNESS} off the wearer's
 * gravity (vanilla's {@code generic.gravity}, so jumps go higher and falls are slower, on both sides with no code of
 * ours in the loop), the boots end fall damage ({@code generic.fall_damage_multiplier}), and the full set lets a
 * falling wearer hold Jump to drift down ({@link #glide}, run by the wearer's own client). It has no knockback
 * resistance: it is light.
 */
public class AeroliteArmorItem extends ArmorItem {
    /** The share of gravity each piece takes away (ADD_MULTIPLIED_TOTAL, so four pieces leave 0.9^4, about 66%). */
    public static final double LIGHTNESS = 0.1;
    /** The full set's drift: the fastest a wearer holding Jump falls, in blocks a tick, and how quickly it eases there. */
    public static final double GLIDE = 0.1, GLIDE_EASE = 0.5;

    private final Supplier<ItemAttributeModifiers> modifiers;

    public AeroliteArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
        this.modifiers = Suppliers.memoize(() -> {
            ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
            for (ItemAttributeModifiers.Entry entry : super.getDefaultAttributeModifiers().modifiers())
                builder.add(entry.attribute(), entry.modifier(), entry.slot());
            EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(type.getSlot());
            builder.add(Attributes.GRAVITY, new AttributeModifier(id("aerolite_lightness." + type.getName()), -LIGHTNESS,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), slot);
            if (type == Type.BOOTS)
                builder.add(Attributes.FALL_DAMAGE_MULTIPLIER, new AttributeModifier(id("aerolite_soft_landing"), -1,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), slot);
            return builder.build();
        });
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return modifiers.get();
    }

    /** Whether all four armour slots hold Aerolite. */
    public static boolean fullSet(LivingEntity wearer) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (!(wearer.getItemBySlot(slot).getItem() instanceof AeroliteArmorItem)) return false;
        return true;
    }

    /**
     * The full set's drift, one tick: a wearer falling faster than {@link #GLIDE} while holding Jump is eased to it.
     * Their own client calls this ({@code client/aerolite/AeroliteClient}); returns whether it slowed them.
     */
    public static boolean glide(Player player, boolean jumpHeld) {
        if (!jumpHeld || player.onGround() || player.isFallFlying() || player.getAbilities().flying || player.isPassenger()
                || player.isInWater() || player.isInLava() || !fullSet(player)) return false;
        Vec3 v = player.getDeltaMovement();
        if (v.y >= -GLIDE) return false;
        player.setDeltaMovement(v.x, Math.min(-GLIDE, v.y + (-GLIDE - v.y) * GLIDE_EASE), v.z);
        player.resetFallDistance();
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.aerolite_armor.light").withStyle(ChatFormatting.GRAY));
        if (getType() == Type.BOOTS)
            tooltip.add(Component.translatable("item.heroesevolved.aerolite_armor.boots").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.aerolite_armor.set").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
