package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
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
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Spins heavy things out of light ones ({@link #spin}, {@link #spins}): a Regenerative Blood Sample into an Isolated Catalyst, any
 * raw metal into twice what a furnace would get out of it, sand, gravel or ash into whatever was lost in it ({@link #SIFTS}), and
 * an enchanted thing's enchantments off it and onto a book beside it, leaving the thing itself where it lay. A spin pays its Corona
 * from the cell when it starts and RF every tick it runs (a {@link MachinePower.Spec} each); out of RF it waits where it is. Hoppers
 * feed it from above, books and cells from the sides, and pull what it made (spent cells and plain things too) from below.
 */
public final class CentrifugeBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INPUT = 0, CELL = 1, OUTPUT = 2, BOOK = 3, SIZE = 7, SPIN_TICKS = 400, METAL_TICKS = 100, METAL = 2;
    /** Where what it made goes: the first with room. */
    public static final int[] OUTPUTS = {OUTPUT, 4, 5, 6};
    private static final int[] TOP = {INPUT}, BOTTOM = {OUTPUT, 4, 5, 6, CELL, INPUT}, SIDES = {CELL, BOOK};
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    /** charge: 1 once this spin's Corona is paid. */
    private int progress, charge;
    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.CENTRIFUGE).onChange(this::setChanged);
    private String waiting;
    private int total = SPIN_TICKS;
    private ItemStack sought = ItemStack.EMPTY;
    private Spin found;

    /** Something it may make, and how often out of a hundred. */
    public record Find(ItemStack makes, int chance) {}

    /**
     * One thing it spins: what goes in and how many, what has to lie beside it ({@code with}, empty for most), what may come out of
     * it (one of {@code finds} a spin), what it costs and how long it takes. {@code keeps}: what went in isn't used up, only emptied.
     */
    public record Spin(ItemStack in, ItemStack with, List<Find> finds, MachinePower.Spec cost, int ticks, boolean keeps) {
        static Spin of(ItemStack in, ItemStack makes, MachinePower.Spec cost, int ticks) {
            return new Spin(in, ItemStack.EMPTY, List.of(new Find(makes, 100)), cost, ticks, false);
        }

        /** What comes out of {@code in} this time. */
        ItemStack roll(RandomSource random) {
            int at = random.nextInt(100);
            for (Find find : finds) if ((at -= find.chance) < 0) return find.makes.copy();
            return finds.getLast().makes.copy();
        }

        /** Whether there is enough of everything. */
        boolean fed(ItemStack in, ItemStack with) {
            return in.getCount() >= this.in.getCount() && (this.with.isEmpty() || ItemStack.isSameItem(with, this.with) && with.getCount() >= this.with.getCount());
        }
    }

    /** How much of a loose thing goes in at once. */
    private static final int SIFTED = 8;

    /** What sand, gravel and ash have in them: iron and gold too fine to see and, now and then, a shard or a lump of ore. Four kinds of thing at most, one for each place it can go. */
    private static List<Find> sifts(ItemStack in) {
        if (in.is(ItemTags.SAND)) return List.of(find(Items.GOLD_NUGGET, 6, 52), find(Items.IRON_NUGGET, 9, 30), find(Items.QUARTZ, 3, 12), find(OreItems.DAYGLASS_SHARD.get(), 1, 6));
        if (in.is(Tags.Items.GRAVELS)) return List.of(find(Items.IRON_NUGGET, 9, 50), find(Items.RAW_COPPER, 3, 28), find(OreItems.RAW_POLARITE.get(), 1, 17), find(OreItems.NIGHTGLASS_SHARD.get(), 1, 5));
        if (in.is(ModItems.ASH.get())) return List.of(find(Items.GOLD_NUGGET, 9, 40), find(SuitItems.RAW_LEAD.get(), 2, 34), find(OreItems.RAW_POLARITE.get(), 2, 20), find(ModItems.HELIXITE_SHARD.get(), 1, 6));
        return List.of();
    }

    private static Find find(ItemLike makes, int count, int chance) { return new Find(new ItemStack(makes, count), chance); }

    /** Whether {@code in} has an enchantment a book could take (curses hold on). */
    public static boolean enchanted(ItemStack in) { return !in.is(Items.ENCHANTED_BOOK) && !pulled(in).isEmpty(); }

    private static ItemEnchantments pulled(ItemStack in) {
        ItemEnchantments.Mutable off = new ItemEnchantments.Mutable(in.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        off.removeIf(e -> e.is(EnchantmentTags.CURSE));
        return off.toImmutable();
    }

    /** {@code in} with nothing left on it but its curses. */
    public static ItemStack plain(ItemStack in) {
        ItemStack out = in.copy();
        EnchantmentHelper.updateEnchantments(out, all -> all.removeIf(e -> !e.is(EnchantmentTags.CURSE)));
        return out;
    }

    private static Spin pull(ItemStack in) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, pulled(in));
        return new Spin(in.copyWithCount(1), new ItemStack(Items.BOOK), List.of(new Find(book, 100)), MachinePower.CENTRIFUGE, SPIN_TICKS, true);
    }

    /** What {@code in} spins into, or null. A raw metal is anything tagged as one that a furnace makes something of, whatever mod it is from. */
    public static @Nullable Spin spin(Level level, ItemStack in) {
        if (in.isEmpty()) return null;
        if (in.is(ModItems.BLOOD_SAMPLE.get())) {
            ItemStack catalyst = new ItemStack(ModItems.ISOLATED_CATALYST.get());
            // It is as pure as the blood was.
            catalyst.set(ModItems.BLOOD_PURITY.get(), in.get(ModItems.BLOOD_PURITY.get()));
            return Spin.of(in.copyWithCount(1), catalyst, MachinePower.CENTRIFUGE, SPIN_TICKS);
        }
        if (enchanted(in)) return pull(in);
        List<Find> sifts = sifts(in);
        if (!sifts.isEmpty()) return new Spin(in.copyWithCount(SIFTED), ItemStack.EMPTY, sifts, MachinePower.METALS, METAL_TICKS, false);
        if (!in.is(Tags.Items.RAW_MATERIALS)) return null;
        ItemStack one = in.copyWithCount(1);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(one), level)
                .map(r -> r.value().getResultItem(level.registryAccess())).filter(r -> !r.isEmpty())
                .map(r -> Spin.of(one, r.copyWithCount(r.getCount() * METAL), MachinePower.METALS, METAL_TICKS)).orElse(null);
    }

    /** Everything it spins in this world, for its screen and JEI. */
    public static List<Spin> spins(Level level) {
        List<Spin> all = new ArrayList<>();
        all.add(spin(level, new ItemStack(ModItems.BLOOD_SAMPLE.get())));
        for (Holder<Item> raw : BuiltInRegistries.ITEM.getTagOrEmpty(Tags.Items.RAW_MATERIALS)) {
            Spin spin = spin(level, new ItemStack(raw));
            if (spin != null) all.add(spin);
        }
        for (ItemLike loose : List.of(Items.SAND, Items.GRAVEL, ModItems.ASH.get())) all.add(spin(level, new ItemStack(loose)));
        // One to show for every enchanted thing there is.
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.SHARPNESS).ifPresent(e -> sword.enchant(e, 4));
        if (enchanted(sword)) all.add(spin(level, sword));
        return all;
    }

    /** The highest of every enchantment there is, spun off the first thing that can have it (JEI's page for them). */
    public static List<Spin> pulls(Level level) {
        List<Spin> all = new ArrayList<>();
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(e -> e.value().getSupportedItems().stream().findFirst().ifPresent(item -> {
            ItemStack on = new ItemStack(item);
            on.enchant(e, e.value().getMaxLevel());
            if (enchanted(on)) all.add(pull(on));
        }));
        return all;
    }

    /** {@link #spin} of what is in it, looked up when that changes. */
    private @Nullable Spin spin(Level level) {
        ItemStack in = items.get(INPUT);
        if (in.isEmpty()) return null;
        if (!ItemStack.isSameItemSameComponents(in, sought)) {
            // (Something else put in its place is a spin of its own, to be paid for and waited for: not the end of the last one's.)
            if (!sought.isEmpty()) progress = charge = 0;
            sought = in.copy();
            found = spin(level, in);
        }
        return found;
    }

    /** Whether everything it might make still has somewhere to go. */
    static boolean room(Container in, Spin spin) {
        for (Find find : spin.finds) if (place(in, find.makes) < 0) return false;
        return true;
    }

    /** The place {@code made} would go, or -1: beside its like, or the first that is empty. */
    private static int place(Container in, ItemStack made) {
        for (int slot : OUTPUTS) {
            ItemStack out = in.getItem(slot);
            if (ItemStack.isSameItemSameComponents(out, made) && out.getCount() + made.getCount() <= out.getMaxStackSize()) return slot;
        }
        for (int slot : OUTPUTS) if (in.getItem(slot).isEmpty()) return slot;
        return -1;
    }

    private void finish(Level level, Spin spin) {
        ItemStack made = spin.roll(level.random);
        int slot = place(this, made);
        if (items.get(slot).isEmpty()) items.set(slot, made); else items.get(slot).grow(made.getCount());
        if (spin.keeps) items.set(INPUT, plain(items.get(INPUT))); else items.get(INPUT).shrink(spin.in.getCount());
        if (!spin.with.isEmpty()) items.get(BOOK).shrink(spin.with.getCount());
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
        boolean ready = spin != null && spin.fed(centrifuge.items.get(INPUT), centrifuge.items.get(BOOK)) && room(centrifuge, spin);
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
                centrifuge.finish(level, spin);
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
        return slot == INPUT ? level != null && spin(level, stack) != null : slot == CELL ? CoronaCellItem.is(stack) && items.get(CELL).isEmpty()
                : slot == BOOK && stack.is(Items.BOOK);
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return canPlaceItem(slot, stack); }
    /** What it made out from below, a cell once it can't pay another spin of a sample, and a thing there is no more to spin off. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == CELL) return !MachinePower.canPay(stack, MachinePower.CENTRIFUGE);
        return slot != INPUT || level != null && spin(level) == null;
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
