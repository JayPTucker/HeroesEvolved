package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** What goes in on the left with a book's place under it, the rotor, and the four places what comes out can go ({@code client/screen/LabScreens} draws it). */
public final class CentrifugeMenu extends MachineMenu {
    public static final int WINDOW = 76, INPUT_X = 36, INPUT_Y = 33, BOOK_Y = 61, OUTPUT_X = 187, OUTPUT_Y = 38;
    private final Container container;
    private final ContainerData data;
    private final Player player;

    public CentrifugeMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(CentrifugeBlockEntity.SIZE), new SimpleContainerData(5));
    }

    public CentrifugeMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.CENTRIFUGE.get(), id, CentrifugeBlockEntity.SIZE, WINDOW);
        checkContainerSize(container, CentrifugeBlockEntity.SIZE);
        this.container = container;
        this.data = data;
        this.player = inventory.player;
        addSlot(new Slot(container, CentrifugeBlockEntity.INPUT, INPUT_X, INPUT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return CentrifugeBlockEntity.spin(player.level(), stack) != null; }
        });
        addCell(container, CentrifugeBlockEntity.CELL);
        addSlot(made(CentrifugeBlockEntity.OUTPUT, 0));
        addSlot(new Slot(container, CentrifugeBlockEntity.BOOK, INPUT_X, BOOK_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(Items.BOOK); }
        });
        for (int i = 1; i < CentrifugeBlockEntity.OUTPUTS.length; i++) addSlot(made(CentrifugeBlockEntity.OUTPUTS[i], i));
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    private Slot made(int slot, int place) {
        return new Slot(container, slot, OUTPUT_X + place % 2 * 18, OUTPUT_Y + place / 2 * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        };
    }

    public int progress() { return data.get(0); }
    public int total() { return Math.max(1, data.get(1)); }
    /** Whether this spin's Corona is paid (the lamp is lit). */
    public boolean charged() { return data.get(2) > 0; }
    @Override public int energy() { return data.get(3); }
    @Override public String waiting() { return MachinePower.reason(data.get(4)); }

    /** What it is short of, as a lang key's last part ("load", "book", "more", "tray", or a reason of its power), or null when it runs. */
    public @Nullable String wants() {
        ItemStack in = container.getItem(CentrifugeBlockEntity.INPUT);
        CentrifugeBlockEntity.Spin spin = CentrifugeBlockEntity.spin(player.level(), in);
        if (in.isEmpty()) return "load";
        if (spin == null) return "done";
        if (!spin.with().isEmpty() && container.getItem(CentrifugeBlockEntity.BOOK).isEmpty()) return "book";
        if (in.getCount() < spin.in().getCount()) return "more";
        return !CentrifugeBlockEntity.room(container, spin) ? "tray" : waiting();
    }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
}
