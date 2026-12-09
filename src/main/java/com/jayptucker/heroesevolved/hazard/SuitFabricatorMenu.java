package com.jayptucker.heroesevolved.hazard;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;

/**
 * The Suit Fabricator's screen, worked like a stonecutter: pick a piece from the patterns along the top, put its
 * materials in the six slots in any order, and take the piece from the result slot. The piece shows only while the
 * bench has the RF and the Corona Cell to press it ({@link SuitFabricatorBlockEntity}); taking it pays.
 */
public class SuitFabricatorMenu extends AbstractContainerMenu {
    public static final int INPUTS = 6, RESULT = INPUTS, CELL = RESULT + 1, INVENTORY = CELL + 1;
    /** Layout, shared with the screen. */
    public static final int WIDTH = 176, HEIGHT = 224, BUTTON_X = 16, BUTTON_Y = 18, BUTTON_STEP = 18, BUTTONS_A_ROW = 8,
            INPUT_X = 26, INPUT_Y = 66, RESULT_X = 134, RESULT_Y = 75, NEEDS_Y = 108, INVENTORY_Y = 142,
            CELL_X = 152, CELL_Y = 108, RF_X = 10, RF_Y = 66, RF_W = 5, RF_H = 34;

    /** Where pattern {@code i}'s button sits: the two suits along the first row, the Eclipse armour on the second. */
    public static int buttonX(int i) { return BUTTON_X + (i % BUTTONS_A_ROW) * BUTTON_STEP; }
    public static int buttonY(int i) { return BUTTON_Y + (i / BUTTONS_A_ROW) * (BUTTON_STEP + 2); }

    private final ContainerLevelAccess access;
    private final Player player;
    final SimpleContainer input = new SimpleContainer(INPUTS) {
        @Override public void setChanged() { super.setChanged(); slotsChanged(this); }
    };
    private final ResultContainer result = new ResultContainer();
    private final DataSlot selected = DataSlot.standalone();
    /** The bench itself (null on the client, or with no bench behind the menu: then nothing can be pressed). */
    private final SuitFabricatorBlockEntity bench;
    private final ContainerData data;
    private boolean couldPress;

    public SuitFabricatorMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL); }

    public SuitFabricatorMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(SuitItems.FABRICATOR_MENU.get(), id);
        this.access = access;
        this.player = inventory.player;
        // evaluate wraps its answer in Optional.of: a null (no bench there) must not reach it.
        this.bench = access.evaluate((level, pos) -> java.util.Optional.ofNullable(level.getBlockEntity(pos) instanceof SuitFabricatorBlockEntity b ? b : null))
                .flatMap(b -> b).orElse(null);
        this.data = bench != null ? bench.data : new SimpleContainerData(2);
        Container cells = bench != null ? bench.cell : new SimpleContainer(1);
        selected.set(-1);
        addDataSlot(selected);
        addDataSlots(data);
        for (int i = 0; i < INPUTS; i++) addSlot(new Slot(input, i, INPUT_X + (i % 3) * 18, INPUT_Y + (i / 3) * 18));
        addSlot(new Slot(result, 0, RESULT_X, RESULT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player taker) { return bench != null ? bench.canPress() : waiting() == null; }
            @Override public void onTake(Player taker, ItemStack stack) {
                SuitPatterns.Pattern pattern = pattern();
                if (pattern != null && bench != null && bench.press()) pattern.consume(input);
                stack.onCraftedBy(taker.level(), taker, stack.getCount());
                access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1, 0.8F));
                setupResult();
                super.onTake(taker, stack);
            }
        });
        addSlot(new Slot(cells, 0, CELL_X, CELL_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return CoronaCellItem.is(stack); }
            @Override public int getMaxStackSize() { return 1; }
            @Override public void setChanged() { super.setChanged(); setupResult(); }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
    }

    public int selected() { return selected.get(); }

    /** The bench's RF as a share of full (0..1). */
    public float energy() { return data.get(0) / 1000F; }

    /** Why the bench can't press now ("no_cell", "cell_spent", "no_power"), or null. */
    public String waiting() { return MachinePower.reason(data.get(1)); }

    /** The seated cell's charge (0 with none), for the screen. */
    public int cellCharge() { return CoronaCellItem.charge(slots.get(CELL).getItem()); }

    /** RF arriving while the screen is open can let a waiting piece appear. */
    @Override
    public void broadcastChanges() {
        boolean can = bench != null && bench.canPress();
        if (can != couldPress) { couldPress = can; SuitPatterns.Pattern p = pattern(); if (p != null) result.setItem(0, can && p.matches(input) ? p.make(input) : ItemStack.EMPTY); }
        super.broadcastChanges();
    }

    public SuitPatterns.Pattern pattern() {
        int i = selected.get();
        return i >= 0 && i < SuitPatterns.all().size() ? SuitPatterns.all().get(i) : null;
    }

    /** True if this pattern's materials are all in the slots (for the screen's highlight). */
    public boolean ready(int index) { return SuitPatterns.all().get(index).matches(input); }

    @Override
    public boolean clickMenuButton(Player who, int id) {
        if (id < 0 || id >= SuitPatterns.all().size()) return false;
        selected.set(id);
        setupResult();
        return true;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == input) setupResult();
    }

    private void setupResult() {
        SuitPatterns.Pattern pattern = pattern();
        couldPress = bench != null && bench.canPress();
        result.setItem(0, couldPress && pattern != null && pattern.matches(input) ? pattern.make(input) : ItemStack.EMPTY);
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player who, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        int end = slots.size();
        if (index == RESULT) {
            if (!moveItemStackTo(stack, INVENTORY, end, true)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, copy);
        } else if (index < INPUTS || index == CELL) {
            if (!moveItemStackTo(stack, INVENTORY, end, false)) return ItemStack.EMPTY;
        } else if (CoronaCellItem.is(stack) && !slots.get(CELL).hasItem()) {
            if (!moveItemStackTo(stack, CELL, CELL + 1, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, INPUTS, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(who, stack);
        return copy;
    }

    @Override
    public void removed(Player who) {
        super.removed(who);
        result.removeItemNoUpdate(0);
        access.execute((level, pos) -> clearContainer(who, input));
    }

    @Override
    public boolean stillValid(Player who) { return stillValid(access, who, SuitItems.SUIT_FABRICATOR.get()); }

    /** For tests: the input slots. */
    public SimpleContainer input() { return input; }
    public ItemStack result() { return result.getItem(0); }
}
