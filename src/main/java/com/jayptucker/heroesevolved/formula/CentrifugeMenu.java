package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.registry.ModItems;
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

/** What goes in above, the Corona Cell below it, what comes out on the right (client/screen/LabScreens draws it). */
public final class CentrifugeMenu extends LabMenu {
    private final Container container;
    private final ContainerData data;

    public CentrifugeMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(3), new SimpleContainerData(5));
    }

    public CentrifugeMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.CENTRIFUGE.get(), id, 3);
        checkContainerSize(container, 3);
        this.container = container;
        this.data = data;
        addSlot(new Slot(container, CentrifugeBlockEntity.INPUT, 26, 20) {
            @Override public boolean mayPlace(ItemStack stack) { return CentrifugeBlockEntity.spin(inventory.player.level(), stack) != null; }
        });
        addSlot(new Slot(container, CentrifugeBlockEntity.CELL, 26, 48) {
            @Override public boolean mayPlace(ItemStack stack) { return CoronaCellItem.is(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(container, CentrifugeBlockEntity.OUTPUT, 134, 34) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    public int progress() { return data.get(0); }
    public int total() { return Math.max(1, data.get(1)); }
    /** Whether this spin's Corona is paid (the lamp is lit). */
    public boolean charged() { return data.get(2) > 0; }
    /** The battery, 0 to 1000. */
    public int energy() { return data.get(3); }
    /** Why it stands idle, or null. */
    public String waiting() { return MachinePower.reason(data.get(4)); }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }

}
