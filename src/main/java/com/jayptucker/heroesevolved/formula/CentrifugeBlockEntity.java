package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Spins a Regenerative Blood Sample into an Isolated Catalyst. Each spin takes twenty seconds, pays its Corona from the
 * cell when it starts and RF every tick it runs ({@link MachinePower#CENTRIFUGE}); out of RF it waits where it is.
 * Hoppers feed samples from above and cells from the sides, and pull catalyst (and spent cells) from below.
 */
public final class CentrifugeBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INPUT = 0, CELL = 1, OUTPUT = 2, SPIN_TICKS = 400;
    private static final int[] TOP = {INPUT}, BOTTOM = {OUTPUT, CELL}, SIDES = {CELL};
    private NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    /** charge: 1 once this spin's Corona is paid. */
    private int progress, charge;
    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.CENTRIFUGE).onChange(this::setChanged);
    private String waiting;

    public MachinePower.Battery energy() { return battery; }

    @Override public void stock() {
        battery.set(battery.getMaxEnergyStored());
        if (!com.jayptucker.heroesevolved.helix.CoronaCellItem.is(getItem(CELL))) setItem(CELL, com.jayptucker.heroesevolved.helix.CoronaCellItem.full());
    }

    /** Why it stands idle (a lang key's last part), or null. */
    public String waiting() { return waiting; }

    /** Whether it is spinning right now (its rotor turns, its lamp is lit). */
    public boolean spinning() { return getBlockState().getValue(LabBlock.LIT); }

    /** How far the current spin has got, 0 to 1 (Jade's progress bar). */
    public float spun() { return Math.clamp(progress / (float) SPIN_TICKS, 0, 1); }

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> SPIN_TICKS;
                case 2 -> charge;
                case 3 -> battery.getEnergyStored() * 1000 / battery.getMaxEnergyStored();
                default -> MachinePower.code(waiting);
            };
        }
        @Override public void set(int index, int value) { if (index == 0) progress = value; else if (index == 2) charge = value; }
        @Override public int getCount() { return 5; }
    };

    public CentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CENTRIFUGE_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CentrifugeBlockEntity centrifuge) {
        MachinePower.Spec spec = MachinePower.CENTRIFUGE;
        ItemStack cell = centrifuge.items.get(CELL);
        boolean ready = centrifuge.items.get(INPUT).is(ModItems.BLOOD_SAMPLE.get()) && centrifuge.items.get(OUTPUT).isEmpty();
        centrifuge.waiting = !ready ? null : centrifuge.charge > 0
                ? (centrifuge.battery.getEnergyStored() < spec.perTick() ? "no_power" : null)
                : MachinePower.waiting(cell, spec, centrifuge.battery.getEnergyStored(), spec.perTick());
        if (ready && centrifuge.charge == 0 && centrifuge.waiting == null && MachinePower.pay(cell, spec)) {
            centrifuge.charge = 1;
            centrifuge.setChanged();
        }
        boolean spinning = ready && centrifuge.charge > 0 && centrifuge.battery.use(spec.perTick());
        if (spinning) {
            if (++centrifuge.progress >= SPIN_TICKS) {
                ItemStack sample = centrifuge.items.get(INPUT);
                ItemStack catalyst = new ItemStack(ModItems.ISOLATED_CATALYST.get());
                catalyst.set(ModItems.BLOOD_PURITY.get(), sample.get(ModItems.BLOOD_PURITY.get()));
                sample.shrink(1);
                centrifuge.items.set(OUTPUT, catalyst);
                centrifuge.progress = 0;
                centrifuge.charge = 0;
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 0.7F);
            } else if (centrifuge.progress % 40 == 1) {
                level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4F, 1.6F);
            }
            centrifuge.setChanged();
        } else if (!ready && centrifuge.progress != 0) {
            // The sample was taken out: the spin is lost (its Corona was spent when it started).
            centrifuge.progress = 0;
            centrifuge.charge = 0;
            centrifuge.setChanged();
        }
        LabBlock.setLit(level, pos, state, spinning);
    }

    @Override protected Component getDefaultName() { return Component.translatable("block.heroesevolved.centrifuge"); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new CentrifugeMenu(id, inventory, this, data); }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT ? stack.is(ModItems.BLOOD_SAMPLE.get()) : slot == CELL && CoronaCellItem.is(stack);
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return canPlaceItem(slot, stack); }
    /** Catalyst out from below, and a cell once it can't pay another spin. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT || slot == CELL && !MachinePower.canPay(stack, MachinePower.CENTRIFUGE);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        progress = tag.getInt("Progress");
        charge = tag.getInt("Charge");
        battery.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Progress", progress);
        tag.putInt("Charge", charge);
        battery.save(tag);
    }
}
