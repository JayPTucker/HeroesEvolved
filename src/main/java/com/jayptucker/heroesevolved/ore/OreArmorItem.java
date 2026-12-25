package com.jayptucker.heroesevolved.ore;

import com.google.common.base.Suppliers;
import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;
import java.util.function.Supplier;

/**
 * A piece of the four ores' armour. All four worn give the ore's {@link Gift}. Ballast is heavy as well: each piece adds
 * {@link #HEAVINESS} to the wearer's gravity (four still jump a whole block).
 */
public final class OreArmorItem extends ArmorItem {
    public static final double HEAVINESS = .04;

    final Gift gift;
    private final Supplier<ItemAttributeModifiers> modifiers;

    public OreArmorItem(Holder<ArmorMaterial> material, Type type, Gift gift, Properties properties) {
        super(material, type, properties);
        this.gift = gift;
        this.modifiers = Suppliers.memoize(() -> {
            ItemAttributeModifiers plain = super.getDefaultAttributeModifiers();
            return gift != Gift.WEIGHT ? plain : plain.withModifierAdded(Attributes.GRAVITY, new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ballast_weight." + type.getName()), HEAVINESS,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.bySlot(type.getSlot()));
        });
    }

    public Gift gift() { return gift; }

    @Override @SuppressWarnings("deprecation") public ItemAttributeModifiers getDefaultAttributeModifiers() { return modifiers.get(); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("ore.heroesevolved.full_set").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal(" ").append(Component.translatable(gift.key())).withStyle(s -> s.withColor(gift.color)));
    }
}
