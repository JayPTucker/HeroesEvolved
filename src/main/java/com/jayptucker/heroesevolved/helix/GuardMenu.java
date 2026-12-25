package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.formula.MachineMenu;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** The screen of a {@link GuardMachine}: its cell, its Range Upgrades, and the numbers of what it covers ({@code client/screen/GuardScreens} draws it). */
public final class GuardMenu extends MachineMenu {
    public static final int WINDOW = 90, UPGRADE_X = 119, UPGRADE_Y = 86, SLOTS = 1 + GuardMachine.UPGRADES;
    /** The numbers every one has, and how many there are in all: five of its own things, five numbers each. */
    public static final int ENERGY = 0, WAITING = 1, WORKING = 2, REACH = 3, SWITCH = 4, OWN = 5, NUMBERS = OWN + 26;
    /** Its buttons: the switch, and a step down or up. */
    public static final int TOGGLE = 0, LESS = 1, MORE = 2;

    private final Container seats;
    private final ContainerData data;
    private final @Nullable GuardMachine machine;

    public GuardMenu(Supplier<MenuType<GuardMenu>> type, int id, Inventory inventory) {
        this(type, id, inventory, new SimpleContainer(SLOTS), new SimpleContainerData(NUMBERS), null);
    }

    public GuardMenu(Supplier<MenuType<GuardMenu>> type, int id, Inventory inventory, GuardMachine machine) {
        this(type, id, inventory, new GuardMachine.Seats(machine), machine.watched(), machine);
    }

    private GuardMenu(Supplier<MenuType<GuardMenu>> type, int id, Inventory inventory, Container seats, ContainerData data, @Nullable GuardMachine machine) {
        super(type.get(), id, SLOTS, WINDOW);
        checkContainerDataCount(data, NUMBERS);
        this.seats = seats;
        this.data = data;
        this.machine = machine;
        addCell(seats, 0);
        for (int i = 0; i < GuardMachine.UPGRADES; i++) addSlot(new Slot(seats, 1 + i, UPGRADE_X + i * 18, UPGRADE_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(ModItems.DAMPENER_RANGE_UPGRADE.get()); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    @Override public int energy() { return data.get(ENERGY); }
    @Override public String waiting() { return MachinePower.reason(data.get(WAITING)); }
    /** Whether it is doing its work now. */
    public boolean working() { return data.get(WORKING) != 0; }
    /** How far it reaches, in blocks. */
    public int reach() { return data.get(REACH); }
    /** Whether its switch is on. */
    public boolean on() { return data.get(SWITCH) != 0; }
    /** One of its own numbers. */
    public int own(int i) { return data.get(OWN + i); }

    /** Range Upgrades fitted. */
    public int upgrades() {
        int n = 0;
        for (int i = 1; i < SLOTS; i++) if (slots.get(i).hasItem()) n++;
        return n;
    }

    @Override public boolean clickMenuButton(Player player, int button) { return machine != null && machine.pressed(player, button); }

    @Override public boolean stillValid(Player player) { return seats.stillValid(player); }

    /** What a machine tells its screen, from one reading of all of it. */
    public interface Reading extends ContainerData {
        int read(int index);
        @Override default int get(int index) { return read(index); }
        @Override default void set(int index, int value) {}
        @Override default int getCount() { return NUMBERS; }
    }
}
