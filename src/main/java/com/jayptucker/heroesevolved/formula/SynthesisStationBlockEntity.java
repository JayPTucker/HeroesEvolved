package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.ore.Brews;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A brewing-stand-style lab bench with three bottle slots, an ingredient, and a Corona Cell. It runs on RF beside the
 * cell ({@link MachinePower#SYNTHESIS}): a brew pays its Corona when it starts and RF every tick; out of RF it waits.
 * What it brews is {@link Brews}: the Formula in three stages, flasks, syringes, and ore that grows. One ingredient does up to
 * three bottles; a brew takes twenty seconds, and an ore five minutes.
 */
public final class SynthesisStationBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INGREDIENT = 3, CELL = 4, BREW_TICKS = Brews.BREWING;
    private static final int[] TOP = {INGREDIENT}, BOTTOM = {0, 1, 2, CELL}, SIDES = {0, 1, 2, CELL};
    private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
    private int brewTime, total = BREW_TICKS;
    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.SYNTHESIS).onChange(this::setChanged);
    private String waiting;

    public MachinePower.Battery energy() { return battery; }

    @Override public void stock() {
        battery.set(battery.getMaxEnergyStored());
        if (!com.jayptucker.heroesevolved.helix.CoronaCellItem.is(getItem(CELL))) setItem(CELL, com.jayptucker.heroesevolved.helix.CoronaCellItem.full());
    }

    /** Why it stands idle (a lang key's last part), or null. */
    public String waiting() { return waiting; }

    /** Whether a brew is going right now (its column bubbles). */
    public boolean brewing() { return getBlockState().getValue(LabBlock.LIT); }

    /** How far the current brew has got, 0 to 1 (Jade's progress bar); brewTime counts down from its whole length. */
    public float brewed() { return brewTime > 0 ? Math.clamp(1 - brewTime / (float) total, 0, 1) : 0; }
    private Item brewing = Items.AIR;

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> brewTime;
                case 1 -> CoronaCellItem.charge(items.get(CELL));
                case 2 -> battery.getEnergyStored() * 1000 / battery.getMaxEnergyStored();
                case 3 -> MachinePower.code(waiting);
                default -> total;
            };
        }
        @Override public void set(int index, int value) { if (index == 0) brewTime = value; }
        @Override public int getCount() { return 5; }
    };

    public SynthesisStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SYNTHESIS_STATION_ENTITY.get(), pos, state);
    }

    public static boolean isBottle(ItemStack stack) { return Brews.bottle(stack); }

    public static boolean isIngredient(ItemStack stack) { return Brews.ingredient(stack); }

    /** The product of one bottle and one ingredient, or empty when they do not react. */
    public static ItemStack result(ItemStack bottle, ItemStack ingredient) {
        Brews.Brew brew = Brews.of(bottle, ingredient);
        return brew == null ? ItemStack.EMPTY : brew.of(bottle, ingredient);
    }

    /** How long what is in it takes, in ticks: the longest of the three. */
    private int length() {
        int ticks = 0;
        for (int slot = 0; slot < 3; slot++) {
            Brews.Brew brew = Brews.of(items.get(slot), items.get(INGREDIENT));
            if (brew != null) ticks = Math.max(ticks, brew.ticks());
        }
        return ticks;
    }

    private boolean brewable() {
        ItemStack ingredient = items.get(INGREDIENT);
        if (ingredient.isEmpty()) return false;
        for (int slot = 0; slot < 3; slot++) if (!result(items.get(slot), ingredient).isEmpty()) return true;
        return false;
    }
    /** Whether what is in it would be the Formula, where that does nothing ({@link FormulaService#inertIn}): a sample of blood that came through the fall made one nobody could use. */
    private boolean useless(Level level) {
        if (!items.get(INGREDIENT).is(ModItems.ISOLATED_CATALYST.get()) || !FormulaService.inertIn(level)) return false;
        for (int slot = 0; slot < 3; slot++) if (result(items.get(slot), items.get(INGREDIENT)).is(ModItems.FORMULA_VIAL.get())) return true;
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SynthesisStationBlockEntity station) {
        MachinePower.Spec spec = MachinePower.SYNTHESIS;
        boolean brewable = station.brewable();
        boolean working = false;
        if (station.brewTime > 0) {
            // (A bottle put in or taken out may take longer than what was there, or not as long: an ore beside a syringe nearly full waits its five minutes.)
            int length = station.length();
            if (length > 0 && length != station.total) {
                station.brewTime = Math.max(1, length - (station.total - station.brewTime));
                station.total = length;
            }
            station.waiting = station.battery.getEnergyStored() < spec.perTick() ? "no_power" : null;
            if (!brewable || !station.items.get(INGREDIENT).is(station.brewing)) {
                station.brewTime = 0;
                station.waiting = null;
            } else if (station.battery.use(spec.perTick())) {
                working = true;
                if (--station.brewTime == 0) station.finish(level, pos);
            }
            station.setChanged();
        } else {
            station.waiting = brewable && station.useless(level) ? "useless" : brewable ? MachinePower.waiting(station.items.get(CELL), spec,
                    station.battery.getEnergyStored(), spec.perTick()) : null;
            if (brewable && station.waiting == null && MachinePower.pay(station.items.get(CELL), spec)) {
                station.brewTime = station.total = station.length();
                station.brewing = station.items.get(INGREDIENT).getItem();
                working = true;
                station.setChanged();
            }
        }
        LabBlock.setLit(level, pos, state, working);
    }

    private void finish(Level level, BlockPos pos) {
        ItemStack ingredient = items.get(INGREDIENT);
        boolean formula = ingredient.is(ModItems.ISOLATED_CATALYST.get());
        for (int slot = 0; slot < 3; slot++) {
            ItemStack product = result(items.get(slot), ingredient);
            if (!product.isEmpty()) items.set(slot, product);
        }
        ingredient.shrink(1);
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, formula ? 0.6F : 1.2F);
    }

    @Override protected Component getDefaultName() { return Component.translatable("block.heroesevolved.synthesis_station"); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new SynthesisStationMenu(id, inventory, this, data); }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == INGREDIENT) return isIngredient(stack);
        if (slot == CELL) return CoronaCellItem.is(stack);
        return isBottle(stack) && items.get(slot).isEmpty();
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return canPlaceItem(slot, stack); }

    /** Hoppers only pull bottles that are finished with the current ingredient, and a cell that can't pay a brew. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == CELL) return !MachinePower.canPay(stack, MachinePower.SYNTHESIS);
        return slot < 3 && brewTime == 0 && result(stack, items.get(INGREDIENT)).isEmpty();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        brewTime = tag.getInt("BrewTime");
        total = Math.max(brewTime, tag.contains("BrewTotal") ? tag.getInt("BrewTotal") : BREW_TICKS);
        battery.load(tag);
        brewing = items.get(INGREDIENT).getItem();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("BrewTime", brewTime);
        tag.putInt("BrewTotal", total);
        battery.save(tag);
    }
}
