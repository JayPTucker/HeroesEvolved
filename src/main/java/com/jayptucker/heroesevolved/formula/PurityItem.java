package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A Formula ingredient that remembers whose blood it carries. */
public class PurityItem extends Item {
    public PurityItem(Properties properties) {
        super(properties);
    }

    /** Whether whoever reads this stands in the new world, where the Formula has no odds to tell: it does nothing ({@link FormulaService#inertIn}). */
    static boolean nowhere(TooltipContext context) {
        return context.level() != null && com.jayptucker.heroesevolved.newworld.NewWorld.is(context.level());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BloodPurity purity = stack.get(ModItems.BLOOD_PURITY.get());
        if (purity != null) tooltip.add(purity.describe());
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
