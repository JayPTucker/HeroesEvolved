package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A brewing-stand-style lab bench with three bottle slots, an ingredient, and a Corona Cell. It runs on RF beside the
 * cell ({@link MachinePower#SYNTHESIS}): a brew pays its Corona when it starts and RF every tick; out of RF it waits.
 * <ol>
 *   <li>Water Bottle + Bone Meal = Buffered Saline</li>
 *   <li>Buffered Saline + Helixite Shard = Unstable Compound</li>
 *   <li>Unstable Compound + Isolated Catalyst = Formula Vial (keeps the blood's purity)</li>
 * </ol>
 * Each stage takes twenty seconds and uses one ingredient for up to three bottles.
 */
public final class SynthesisStationBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INGREDIENT = 3, CELL = 4, BREW_TICKS = 400;
    private static final int[] TOP = {INGREDIENT}, BOTTOM = {0, 1, 2, CELL}, SIDES = {0, 1, 2, CELL};
    private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
    private int brewTime;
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

    /** How far the current brew has got, 0 to 1 (Jade's progress bar); brewTime counts down from BREW_TICKS. */
    public float brewed() { return brewTime > 0 ? Math.clamp(1 - brewTime / (float) BREW_TICKS, 0, 1) : 0; }
    private Item brewing = Items.AIR;

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> brewTime;
                case 1 -> CoronaCellItem.charge(items.get(CELL));
                case 2 -> battery.getEnergyStored() * 1000 / battery.getMaxEnergyStored();
                default -> MachinePower.code(waiting);
            };
        }
        @Override public void set(int index, int value) { if (index == 0) brewTime = value; }
        @Override public int getCount() { return 4; }
    };

    public SynthesisStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SYNTHESIS_STATION_ENTITY.get(), pos, state);
    }

    public static boolean isWater(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
    }

    public static boolean isBottle(ItemStack stack) {
        return isWater(stack) || stack.is(ModItems.BUFFERED_SALINE.get()) || stack.is(ModItems.UNSTABLE_COMPOUND.get())
                || stack.is(ModItems.FORMULA_VIAL.get());
    }

    public static boolean isIngredient(ItemStack stack) {
        return stack.is(Items.BONE_MEAL) || stack.is(ModItems.HELIXITE_SHARD.get()) || stack.is(ModItems.ISOLATED_CATALYST.get())
                || stack.is(Items.FERMENTED_SPIDER_EYE);
    }

    /** The product of one bottle and one ingredient, or empty when they do not react. */
    public static ItemStack result(ItemStack bottle, ItemStack ingredient) {
        if (isWater(bottle) && ingredient.is(Items.BONE_MEAL)) return new ItemStack(ModItems.BUFFERED_SALINE.get());
        if (bottle.is(ModItems.BUFFERED_SALINE.get()) && ingredient.is(ModItems.HELIXITE_SHARD.get()))
            return new ItemStack(ModItems.UNSTABLE_COMPOUND.get());
        // The Shanti strain: the compound turned against the body. Its cure is regenerating blood in saline.
        if (bottle.is(ModItems.UNSTABLE_COMPOUND.get()) && ingredient.is(Items.FERMENTED_SPIDER_EYE))
            return new ItemStack(ModItems.SHANTI_STRAIN.get());
        if (bottle.is(ModItems.BUFFERED_SALINE.get()) && ingredient.is(ModItems.ISOLATED_CATALYST.get()))
            return new ItemStack(ModItems.SHANTI_CURE.get());
        if (bottle.is(ModItems.UNSTABLE_COMPOUND.get()) && ingredient.is(ModItems.ISOLATED_CATALYST.get())) {
            ItemStack vial = new ItemStack(ModItems.FORMULA_VIAL.get());
            vial.set(ModItems.BLOOD_PURITY.get(), ingredient.get(ModItems.BLOOD_PURITY.get()));
            return vial;
        }
        return ItemStack.EMPTY;
    }

    private boolean brewable() {
        ItemStack ingredient = items.get(INGREDIENT);
        if (ingredient.isEmpty()) return false;
        for (int slot = 0; slot < 3; slot++) if (!result(items.get(slot), ingredient).isEmpty()) return true;
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SynthesisStationBlockEntity station) {
        MachinePower.Spec spec = MachinePower.SYNTHESIS;
        boolean brewable = station.brewable();
        boolean working = false;
        if (station.brewTime > 0) {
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
            station.waiting = brewable ? MachinePower.waiting(station.items.get(CELL), spec,
                    station.battery.getEnergyStored(), spec.perTick()) : null;
            if (brewable && station.waiting == null && MachinePower.pay(station.items.get(CELL), spec)) {
                station.brewTime = BREW_TICKS;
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
        battery.load(tag);
        brewing = items.get(INGREDIENT).getItem();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("BrewTime", brewTime);
        battery.save(tag);
    }
}
