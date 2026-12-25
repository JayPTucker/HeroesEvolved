package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Who has an ore's {@link Gift}: the one place that says so. A whole set of its armour gives it, and so does its core in
 * an Eclipse Chestplate, for as long as the chestplate holds any Corona. A core is swapped in the inventory, the way a
 * bundle is filled: hold it on the cursor and right-click the chestplate, and the one that was in it comes back
 * ({@link #swap}).
 */
public final class Gifts {
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Gifts() {}

    public static boolean has(LivingEntity body, Gift gift) { return set(body) == gift || core(body) == gift; }

    /** The gift of the whole set {@code body} wears, or null. */
    public static @Nullable Gift set(LivingEntity body) {
        Gift one = null;
        for (EquipmentSlot slot : WORN) {
            if (!(body.getItemBySlot(slot).getItem() instanceof OreArmorItem piece) || one != null && one != piece.gift) return null;
            one = piece.gift;
        }
        return one;
    }

    /** The gift of the core at work in the chestplate {@code body} wears, or null: a dormant chestplate's core sleeps. */
    public static @Nullable Gift core(LivingEntity body) {
        ItemStack chest = body.getItemBySlot(EquipmentSlot.CHEST);
        return EclipseArmour.charge(chest) > 0 ? chest.get(OreItems.CORE.get()) : null;
    }

    public static boolean holdsCore(ItemStack chestplate) { return chestplate.is(HelixItems.ECLIPSE_CUIRASS.get()); }

    /**
     * {@code core} on the cursor, right-clicked on {@code chestplate}: it goes in and the old one comes out. An empty
     * cursor takes out the one that is in. True if either happened.
     */
    public static boolean swap(ItemStack chestplate, ItemStack core, Player player, SlotAccess cursor) {
        if (!holdsCore(chestplate)) return false;
        Gift old = chestplate.get(OreItems.CORE.get()), gift = Gift.of(core);
        if (gift == null && (!core.isEmpty() || old == null) || gift != null && gift == old) return false;
        if (gift == null) chestplate.remove(OreItems.CORE.get());
        else {
            chestplate.set(OreItems.CORE.get(), gift);
            core.shrink(1);
        }
        if (old != null) {
            if (core.isEmpty()) cursor.set(old.core());
            else player.getInventory().placeItemBackInInventory(old.core());
        }
        player.playSound(gift == null ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, gift == null ? 1.2F : .8F);
        return true;
    }
}
