package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.world.item.ItemStack;

/** Honeycomb rubbed on a thing: it shrugs off {@link #TOUCHES} of an Entropy's touches ({@code EntropyEvents} puts it on). */
public final class Wax {
    public static final int TOUCHES = 10;

    private Wax() {}

    /** How many touches it will still shrug off. */
    public static int on(ItemStack stack) { return stack.isEmpty() ? 0 : stack.getOrDefault(ModItems.WAXED.get(), 0); }

    /** One touch shrugged off; false if there was no wax. */
    static boolean shrug(ItemStack stack) {
        int left = on(stack);
        if (left <= 0) return false;
        if (left == 1) stack.remove(ModItems.WAXED.get()); else stack.set(ModItems.WAXED.get(), left - 1);
        return true;
    }

    static void rub(ItemStack stack) { stack.set(ModItems.WAXED.get(), TOUCHES); }
}
