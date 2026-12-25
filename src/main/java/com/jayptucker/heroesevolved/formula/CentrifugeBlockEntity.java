package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Spins a Regenerative Blood Sample into an Isolated Catalyst, and any raw metal into twice what a furnace would get out of it
 * ({@link #spin}, {@link #spins}). A spin pays its Corona from the cell when it starts and RF every tick it runs (a
 * {@link MachinePower.Spec} each); out of RF it waits where it is. Hoppers feed it from above and cells from the sides, and pull
 * what it made (and spent cells) from below.
 */
public final class CentrifugeBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INPUT = 0, CELL = 1, OUTPUT = 2, SPIN_TICKS = 400, METAL_TICKS = 100, METAL = 2;
    private static final int[] TOP = {INPUT}, BOTTOM = {OUTPUT, CELL}, SIDES = {CELL};
    private NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    /** charge: 1 once this spin's Corona is paid. */
    private int progress, charge;
    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.CENTRIFUGE).onChange(this::setChanged);
    private String waiting;
    private int total = SPIN_TICKS;
    private Item sought = Items.AIR;
    private Spin found;

    /** One thing it spins: what goes in, what comes out of it and how many, what it costs and how long it takes. */
    public record Spin(ItemStack in, ItemStack makes, int count, MachinePower.Spec cost, int ticks) {
        ItemStack of(ItemStack in) {
            ItemStack out = makes.copyWithCount(count);
            if (out.is(ModItems.ISOLATED_CATALYST.get())) out.set(ModItems.BLOOD_PURITY.get(), in.get(ModItems.BLOOD_PURITY.get()));
            return out;
        }
    }

    /** What {@code in} spins into, or null. A raw metal is anything tagged as one that a furnace makes something of, whatever mod it is from. */
    public static @Nullable Spin spin(Level level, ItemStack in) {
        if (in.is(ModItems.BLOOD_SAMPLE.get())) return new Spin(new ItemStack(ModItems.BLOOD_SAMPLE.get()), new ItemStack(ModItems.ISOLATED_CATALYST.get()), 1, MachinePower.CENTRIFUGE, SPIN_TICKS);
        if (!in.is(Tags.Items.RAW_MATERIALS)) return null;
        ItemStack one = in.copyWithCount(1);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(one), level)
                .map(r -> r.value().getResultItem(level.registryAccess())).filter(r -> !r.isEmpty())
                .map(r -> new Spin(one, r.copyWithCount(1), r.getCount() * METAL, MachinePower.METALS, METAL_TICKS)).orElse(null);
    }

    /** Everything it spins in this world, for its screen and JEI. */
    public static List<Spin> spins(Level level) {
        List<Spin> all = new ArrayList<>();
        all.add(spin(level, new ItemStack(ModItems.BLOOD_SAMPLE.get())));
        for (Holder<Item> raw : BuiltInRegistries.ITEM.getTagOrEmpty(Tags.Items.RAW_MATERIALS)) {
            Spin spin = spin(level, new ItemStack(raw));
            if (spin != null) all.add(spin);
        }
        return all;
    }

    /** {@link #spin} of what is in it, looked up when that changes. */
    private @Nullable Spin spin(Level level) {
        ItemStack in = items.get(INPUT);
        if (in.isEmpty()) return null;
        if (!in.is(sought)) { sought = in.getItem(); found = spin(level, in); }
        return found;
    }

    /** Whether what it would make still fits beside what it has made. */
    private boolean room(ItemStack made) {
        ItemStack out = items.get(OUTPUT);
        return out.isEmpty() || ItemStack.isSameItemSameComponents(out, made) && out.getCount() + made.getCount() <= out.getMaxStackSize();
    }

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
    public float spun() { return Math.clamp(progress / (float) total, 0, 1); }

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> total;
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
        Spin spin = centrifuge.spin(level);
        MachinePower.Spec spec = spin == null ? MachinePower.CENTRIFUGE : spin.cost();
        ItemStack cell = centrifuge.items.get(CELL);
        boolean ready = spin != null && centrifuge.room(spin.of(centrifuge.items.get(INPUT)));
        centrifuge.waiting = !ready ? null : centrifuge.charge > 0
                ? (centrifuge.battery.getEnergyStored() < spec.perTick() ? "no_power" : null)
                : MachinePower.waiting(cell, spec, centrifuge.battery.getEnergyStored(), spec.perTick());
        if (ready && centrifuge.charge == 0 && centrifuge.waiting == null && MachinePower.pay(cell, spec)) {
            centrifuge.charge = 1;
            centrifuge.total = spin.ticks();
            centrifuge.setChanged();
        }
        boolean spinning = ready && centrifuge.charge > 0 && centrifuge.battery.use(spec.perTick());
        if (spinning) {
            if (++centrifuge.progress >= spin.ticks()) {
                ItemStack in = centrifuge.items.get(INPUT), made = spin.of(in), out = centrifuge.items.get(OUTPUT);
                in.shrink(1);
                if (out.isEmpty()) centrifuge.items.set(OUTPUT, made); else out.grow(made.getCount());
                centrifuge.progress = 0;
                centrifuge.charge = 0;
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 0.7F);
            } else if (centrifuge.progress % 40 == 1) {
                level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4F, 1.6F);
            }
            centrifuge.setChanged();
        } else if (!ready && centrifuge.progress != 0) {
            // What was in it was taken out: the spin is lost (its Corona was spent when it started).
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
        return slot == INPUT ? level != null && spin(level, stack) != null : slot == CELL && CoronaCellItem.is(stack);
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return canPlaceItem(slot, stack); }
    /** What it made out from below, and a cell once it can't pay another spin of a sample. */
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
        total = tag.contains("Total") ? tag.getInt("Total") : SPIN_TICKS;
        battery.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Progress", progress);
        tag.putInt("Charge", charge);
        tag.putInt("Total", total);
        battery.save(tag);
    }
}
