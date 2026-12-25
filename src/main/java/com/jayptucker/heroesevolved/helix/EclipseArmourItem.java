package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.ore.Gift;
import com.jayptucker.heroesevolved.ore.Gifts;
import com.jayptucker.heroesevolved.ore.OreItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * One piece of the Eclipse armour (Trello #247): a netherite piece under Helix Plates, stronger than the
 * netherite it was; charged it holds Corona in its seams ({@link EclipseArmour}), which soaks blows before health does.
 */
public class EclipseArmourItem extends ArmorItem {
    public EclipseArmourItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    /** The most Corona this piece holds: a set holds a Corona Cell's worth. */
    public int capacity() {
        return switch (getType()) {
            case HELMET -> EclipseArmour.HELM;
            case CHESTPLATE -> EclipseArmour.CUIRASS;
            case LEGGINGS -> EclipseArmour.GREAVES;
            default -> EclipseArmour.SABATONS;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int charge = EclipseArmour.charge(stack);
        tooltip.add(charge > 0
                ? Component.translatable("item.heroesevolved.eclipse_armour.charge", charge, capacity()).withStyle(ChatFormatting.GOLD)
                : Component.translatable("item.heroesevolved.eclipse_armour.dormant").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.line1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.line2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.gifts", percent(EclipseArmour.STAMINA_BONUS),
                percent(EclipseArmour.POWER_BONUS)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.totality", Component.keybind("key.heroesevolved.totality"),
                Math.round(Totality.REACH)).withStyle(ChatFormatting.GRAY));
        if (getType() == Type.CHESTPLATE)
            tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.star").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (!Gifts.holdsCore(stack)) return;
        Gift core = stack.get(OreItems.CORE.get());
        if (core == null) tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.no_core").withStyle(ChatFormatting.DARK_GRAY));
        else {
            tooltip.add(Component.translatable("item.heroesevolved.eclipse_armour.core", core.core().getHoverName()).withStyle(s -> s.withColor(core.color)));
            tooltip.add(Component.literal(" ").append(Component.translatable(core.key())).withStyle(charge > 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        }
    }

    /** A core on the cursor, right-clicked on the chestplate, goes in ({@link Gifts#swap}); an empty cursor takes it out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess cursor) {
        return click == ClickAction.SECONDARY && slot.allowModification(player) && Gifts.swap(stack, held, player, cursor);
    }

    private static String percent(float share) { return Math.round(share * 100) + "%"; }
}
