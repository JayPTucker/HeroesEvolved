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
import com.jayptucker.heroesevolved.helix.MachinePower;
import org.jetbrains.annotations.Nullable;

/** Three vials on a manifold with the reagent over them ({@code client/screen/LabScreens} draws it). */
public final class SynthesisStationMenu extends MachineMenu {
    public static final int WINDOW = 84, REAGENT_X = 101, REAGENT_Y = 24, VIAL_Y = 76;
    public static final int[] VIAL_X = {65, 101, 137};
    private final Container container;
    private final ContainerData data;

    public SynthesisStationMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(5), new SimpleContainerData(5));
    }

    public SynthesisStationMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.SYNTHESIS_STATION.get(), id, 5, WINDOW);
        checkContainerSize(container, 5);
        this.container = container;
        this.data = data;
        for (int slot = 0; slot < 3; slot++) {
            addSlot(new Slot(container, slot, VIAL_X[slot], VIAL_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return SynthesisStationBlockEntity.isBottle(stack); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        addSlot(new Slot(container, SynthesisStationBlockEntity.INGREDIENT, REAGENT_X, REAGENT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return SynthesisStationBlockEntity.isIngredient(stack); }
        });
        addCell(container, SynthesisStationBlockEntity.CELL);
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    /** Ticks left of the brew, and how many it takes in all (an ore takes far longer than the rest). */
    public int brewTime() { return data.get(0); }
    public int total() { return Math.max(1, data.get(4)); }
    @Override public int energy() { return data.get(2); }
    @Override public String waiting() { return MachinePower.reason(data.get(3)); }

    /** What it is short of, as a lang key's last part ("load", "reagent", "nothing", or a reason of its power), or null when it runs. */
    public @Nullable String wants() {
        ItemStack with = container.getItem(SynthesisStationBlockEntity.INGREDIENT);
        boolean bottles = false, brews = false;
        for (int slot = 0; slot < 3; slot++) {
            bottles |= !container.getItem(slot).isEmpty();
            brews |= !SynthesisStationBlockEntity.result(container.getItem(slot), with).isEmpty();
        }
        return !bottles ? "load" : with.isEmpty() ? "reagent" : !brews ? "nothing" : waiting();
    }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
}
