package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A machine that stands and watches over a place (the Ability Dampener, the Fallfinder, the Sky Shield): one Corona Cell and up to
 * three Range Upgrades seated in it, and a screen ({@link GuardMenu}) that shows what it covers. Both can still be fitted by using
 * them on the block.
 */
public interface GuardMachine {
    int UPGRADES = 3;

    ItemStack cell();
    ItemStack swapCell(ItemStack stack);
    int upgrades();
    void setUpgrades(int fitted);

    /** What its screen is told: energy as permille, {@link MachinePower#code} of what it waits for, whether it is working, how far it reaches, whether its switch is on, and then its own. */
    ContainerData watched();
    /** One of its screen's buttons. */
    boolean pressed(Player player, int button);

    /** Its cell (slot 0) and its Range Upgrades (1 to 3), as a menu's slots see them. */
    final class Seats implements Container {
        private final GuardMachine machine;
        private final ItemStack[] upgrades = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

        public Seats(GuardMachine machine) { this.machine = machine; }

        @Override public int getContainerSize() { return 1 + UPGRADES; }
        @Override public boolean isEmpty() { return machine.cell().isEmpty() && machine.upgrades() == 0; }

        @Override public ItemStack getItem(int slot) {
            if (slot == 0) return machine.cell();
            boolean fitted = slot <= machine.upgrades();
            if (fitted == upgrades[slot - 1].isEmpty()) upgrades[slot - 1] = fitted ? new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get()) : ItemStack.EMPTY;
            return upgrades[slot - 1];
        }

        @Override public ItemStack removeItem(int slot, int amount) { return amount <= 0 ? ItemStack.EMPTY : removeItemNoUpdate(slot); }

        @Override public ItemStack removeItemNoUpdate(int slot) {
            if (slot == 0) return machine.swapCell(ItemStack.EMPTY);
            if (slot > machine.upgrades()) return ItemStack.EMPTY;
            machine.setUpgrades(machine.upgrades() - 1);
            return new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get());
        }

        @Override public void setItem(int slot, ItemStack stack) {
            if (slot == 0) { if (stack != machine.cell()) machine.swapCell(stack); return; }
            boolean had = slot <= machine.upgrades(), has = !stack.isEmpty();
            if (had != has) machine.setUpgrades(machine.upgrades() + (has ? 1 : -1));
        }

        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { ((BlockEntity) machine).setChanged(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity((BlockEntity) machine, player); }
        @Override public void clearContent() { machine.swapCell(ItemStack.EMPTY); machine.setUpgrades(0); }
    }
}
