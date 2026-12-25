package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;

/** Three vials on a manifold, the reagent on top, the Corona Cell on the left (client/screen/LabScreens draws it). */
public final class SynthesisStationMenu extends LabMenu {
    private final Container container;
    private final ContainerData data;

    public SynthesisStationMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(5), new SimpleContainerData(5));
    }

    public SynthesisStationMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.SYNTHESIS_STATION.get(), id, 5);
        checkContainerSize(container, 5);
        this.container = container;
        this.data = data;
        // The same places as tools/generate-lab-screens.py draws them.
        int[][] bottles = {{56, 50}, {80, 50}, {104, 50}};
        for (int slot = 0; slot < 3; slot++) {
            addSlot(new Slot(container, slot, bottles[slot][0], bottles[slot][1]) {
                @Override public boolean mayPlace(ItemStack stack) { return SynthesisStationBlockEntity.isBottle(stack); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        addSlot(new Slot(container, SynthesisStationBlockEntity.INGREDIENT, 80, 19) {
            @Override public boolean mayPlace(ItemStack stack) { return SynthesisStationBlockEntity.isIngredient(stack); }
        });
        addSlot(new Slot(container, SynthesisStationBlockEntity.CELL, 20, 22) {
            @Override public boolean mayPlace(ItemStack stack) { return CoronaCellItem.is(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    /** Ticks left of the brew, and how many it takes in all (an ore takes far longer than the rest). */
    public int brewTime() { return data.get(0); }
    public int total() { return Math.max(1, data.get(4)); }
    /** The cell's charge, 0 to {@link CoronaCellItem#MAX}. */
    public int cell() { return data.get(1); }
    /** The battery, 0 to 1000. */
    public int energy() { return data.get(2); }
    /** Why it stands idle, or null. */
    public String waiting() { return MachinePower.reason(data.get(3)); }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }

}
