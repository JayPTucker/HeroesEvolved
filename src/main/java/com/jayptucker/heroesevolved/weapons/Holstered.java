package com.jayptucker.heroesevolved.weapons;

import net.minecraft.world.item.ItemStack;

/** Someone who wears a gun on their hip while their hands are empty (a Company agent, a town's police): drawn by {@code entity/client/HolsterLayer}. */
public interface Holstered {
    /** The gun on their hip, or empty. */
    ItemStack holstered();
    /** Whether to draw it (not on a body lying on the floor). */
    default boolean showsHolster() { return true; }
}
