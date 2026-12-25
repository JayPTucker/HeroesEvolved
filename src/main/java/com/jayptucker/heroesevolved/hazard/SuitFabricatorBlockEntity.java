package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Suit Fabricator: six slots of materials, the piece it is set to make ({@link SuitPatterns}), a press, and the tray the piece
 * comes out on. {@link #press} (its button, or a redstone signal) pays the pattern's Corona, if it takes any, and brings the press
 * down over {@link #PRESS_TICKS} ticks of RF; the materials are used as it lands, so taking them out before then stops it. Out of
 * RF it waits where it is. Hoppers feed materials from above and cells from the sides, and take pieces (and spent cells) from below.
 */
public final class SuitFabricatorBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, MachinePower.Stocked {
    public static final int INPUTS = 6, OUTPUT = 6, CELL = 7, SIZE = 8;
    /** Ticks a piece is pressed for (and RF a piece costs is this times the spec's per-tick draw). */
    public static final int PRESS_TICKS = 60;
    public static final int PIECE_RF = MachinePower.FABRICATOR.perJob(PRESS_TICKS);
    private static final int[] TOP = {0, 1, 2, 3, 4, 5}, BOTTOM = {OUTPUT, CELL}, SIDES = {CELL, 0, 1, 2, 3, 4, 5};

    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.FABRICATOR).onChange(this::setChanged);
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    /** What it is set to make, and how far the press has come (0 when up). */
    private @Nullable SuitPatterns.Pattern pattern;
    private int progress;

    /** Progress, energy as permille, the waiting reason and the pattern's number, for the menu. */
    final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> (int) (1000L * battery.getEnergyStored() / battery.getMaxEnergyStored());
                case 2 -> MachinePower.code(waiting());
                default -> SuitPatterns.index(pattern);
            };
        }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 4; }
    };

    public SuitFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SUIT_FABRICATOR_ENTITY.get(), pos, state);
    }

    public MachinePower.Battery energy() { return battery; }

    public ItemStack cell() { return items.get(CELL); }

    /** Why it has no power for a piece now, or null. While it presses, only running dry stops it. */
    public String waiting() {
        if (progress > 0) return battery.getEnergyStored() < MachinePower.FABRICATOR.perTick() ? "no_power" : null;
        return MachinePower.waiting(cell(), pattern == null ? MachinePower.PRESS : pattern.cost(), battery.getEnergyStored(), PIECE_RF);
    }

    public @Nullable SuitPatterns.Pattern pattern() { return pattern; }

    /** Sets what it makes; not while it is making something. */
    public boolean choose(@Nullable SuitPatterns.Pattern chosen) {
        if (progress > 0) return false;
        pattern = chosen;
        setChanged();
        return true;
    }

    /** Whether everything is there but a push of the button: a pattern, its materials, an empty tray, RF and Corona. */
    public boolean canPress() {
        return progress == 0 && pattern != null && items.get(OUTPUT).isEmpty() && waiting() == null && pattern.matches(this);
    }

    /** Pays the Corona and starts the press: false (nothing paid) if it can't. */
    public boolean press() {
        if (!canPress() || !MachinePower.pay(cell(), pattern.cost())) return false;
        progress = 1;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 0.7F);
        setChanged();
        return true;
    }

    public boolean pressing() { return progress > 0; }

    /** How far the press has come, 0 to 1 (Jade's bar). */
    public float pressed() { return Math.clamp(progress / (float) PRESS_TICKS, 0, 1); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SuitFabricatorBlockEntity self) {
        if (!(level instanceof ServerLevel server)) return;
        if (self.progress == 0 && server.hasNeighborSignal(pos)) self.press();
        boolean working = false;
        if (self.progress > 0) {
            if (self.pattern == null || !self.pattern.matches(self)) {
                // Its materials were taken from under it.
                self.progress = 0;
                server.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.5F, 0.7F);
                self.setChanged();
            } else if (self.battery.use(MachinePower.FABRICATOR.perTick())) {
                working = true;
                self.setChanged();
                if (++self.progress > PRESS_TICKS) self.finish(server, pos);
                else if (self.progress % 20 == 10) server.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4F, 1.3F);
            }
        }
        if (state.getValue(SuitFabricatorBlock.ACTIVE) != working) level.setBlock(pos, state.setValue(SuitFabricatorBlock.ACTIVE, working), Block.UPDATE_CLIENTS);
    }

    private void finish(ServerLevel level, BlockPos pos) {
        ItemStack made = pattern.make(this);
        pattern.consume(this);
        items.set(OUTPUT, made);
        progress = 0;
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35F, 1.5F);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 1, 0.8F);
    }

    @Override public void stock() { charge(); }

    /** Fills the battery and seats a full cell (tests, previews, the bunker's own bench). */
    public void charge() {
        battery.set(battery.getMaxEnergyStored());
        if (!CoronaCellItem.is(cell())) setItem(CELL, CoronaCellItem.full());
    }

    // ------------------------------------------------------------------ what is in it

    @Override protected Component getDefaultName() { return Component.translatable("container.heroesevolved.suit_fabricator"); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override public int getContainerSize() { return SIZE; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new SuitFabricatorMenu(id, inventory, this, data); }

    /** What a hopper may put where: a cell, or a material the pattern still wants, beside what there is of it. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == CELL) return CoronaCellItem.is(stack) && cell().isEmpty();
        if (slot >= INPUTS || pattern == null) return false;
        for (SuitPatterns.Need need : pattern.needs(this)) {
            if (!need.test().test(stack) || need.in(this) >= need.count()) continue;
            for (int i = 0; i < INPUTS; i++) if (ItemStack.isSameItemSameComponents(items.get(i), stack) && items.get(i).getCount() < items.get(i).getMaxStackSize()) return i == slot;
            return items.get(slot).isEmpty();
        }
        return false;
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return canPlaceItem(slot, stack); }
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT || slot == CELL && !MachinePower.canPay(stack, MachinePower.FABRICATOR);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        battery.save(tag);
        if (pattern != null) tag.putString("Pattern", pattern.id);
        tag.putInt("Pressing", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        // One saved before it kept its materials had only its cell.
        if (tag.contains("Cell")) items.set(CELL, ItemStack.parseOptional(registries, tag.getCompound("Cell")));
        battery.load(tag);
        pattern = SuitPatterns.byId(tag.getString("Pattern"));
        progress = pattern == null ? 0 : Math.clamp(tag.getInt("Pressing"), 0, PRESS_TICKS);
    }
}
