package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * What every machine's screen has in common: its own slots first, then the player's inventory at the foot, and beside that the
 * power bay with the Corona Cell. A screen is as tall as its machine's {@link #window}. {@code client/screen/MachineScreen} and
 * {@code tools/generate-machine-screens.py} draw the same places.
 */
public abstract class MachineMenu extends AbstractContainerMenu {
    public static final int WIDTH = 248, WINDOW_Y = 17, INVENTORY_X = 9, CELL_X = 217, CELL_Y = 30, STRIP = 14;

    private final int machineSlots;
    /** How tall the machine's own part of the screen is. */
    public final int window;

    protected MachineMenu(MenuType<?> type, int id, int machineSlots, int window) {
        super(type, id);
        this.machineSlots = machineSlots;
        this.window = window;
    }

    /** The top of the strip that says what it is doing, of the inventory under it, and of nothing: the foot of the screen. */
    public final int strip() { return WINDOW_Y + window + 3; }
    public final int inventory() { return strip() + STRIP + 5; }
    public final int height() { return inventory() + 76 + 6; }

    /** Its battery, 0 to 1000. */
    public abstract int energy();
    /** Why it stands idle ("no_cell", "cell_spent", "no_power", "useless": the Formula in the new world), or null. */
    public abstract String waiting();
    /** The seated cell's charge, 0 to {@link CoronaCellItem#MAX}. */
    public final int cell() { return CoronaCellItem.charge(cellSlot().getItem()); }
    public final Slot cellSlot() { return slots.get(cellAt); }

    private int cellAt;

    protected final void addCell(Container container, int slot) {
        cellAt = slots.size();
        addSlot(new Slot(container, slot, CELL_X, inventory() + CELL_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return CoronaCellItem.is(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
    }

    protected final void addPlayerInventory(Inventory inventory) {
        int top = inventory() + 1;
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * 18, top + row * 18));
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, top + 57));
    }

    /** Shift-click from the inventory: into the first of its slots that takes it. */
    protected boolean moveIn(ItemStack stack) {
        boolean moved = false;
        for (int target = 0; target < machineSlots && !stack.isEmpty(); target++)
            if (slots.get(target).mayPlace(stack) && moveItemStackTo(stack, target, target + 1, false)) moved = true;
        return moved;
    }

    /** Shift-click moves into the machine, or back to the player. */
    @Override
    public final ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveIn(stack)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, original);
        return original;
    }
}
