package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/** Lead sewn into any armour ({@link SuitPatterns}) weighs what the radiation suit's does. What it keeps off is {@link Suits#radiation}. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LeadLining {
    private LeadLining() {}

    @SubscribeEvent
    public static void weighs(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof ArmorItem armor) || !Suits.lined(event.getItemStack())) return;
        event.addModifier(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "lead_sewn_" + armor.getType().getName()),
                -SuitArmorItem.LEAD_DRAG, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.bySlot(armor.getEquipmentSlot()));
    }
}
