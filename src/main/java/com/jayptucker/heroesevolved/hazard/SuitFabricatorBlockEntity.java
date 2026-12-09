package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the Suit Fabricator keeps: its RF battery and its Corona Cell (its six material slots still empty on close, like
 * a crafting table). A piece costs {@link #PRESS_TICKS} ticks of {@link MachinePower#FABRICATOR}'s RF and its Corona,
 * paid when the piece is taken; then the press runs for those ticks, which is what its live animation shows.
 */
public class SuitFabricatorBlockEntity extends BlockEntity implements MachinePower.Stocked {
    /** Ticks a piece is pressed for (and RF a piece costs is this times the spec's per-tick draw). */
    public static final int PRESS_TICKS = 60;
    public static final int PIECE_RF = MachinePower.FABRICATOR.perJob(PRESS_TICKS);

    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.FABRICATOR).onChange(this::setChanged);
    /** The cell slot (one cell), shown in the menu. */
    final SimpleContainer cell = new SimpleContainer(1) {
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return CoronaCellItem.is(stack); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { super.setChanged(); SuitFabricatorBlockEntity.this.setChanged(); }
    };
    private int pressing;

    /** Energy as permille and the waiting reason, for the menu. */
    final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> (int) (1000L * battery.getEnergyStored() / battery.getMaxEnergyStored());
                case 1 -> MachinePower.code(waiting());
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 2; }
    };

    public SuitFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SUIT_FABRICATOR_ENTITY.get(), pos, state);
    }

    public MachinePower.Battery energy() { return battery; }

    public ItemStack cell() { return cell.getItem(0); }

    /** Why it can't press a piece now, or null. */
    public String waiting() { return MachinePower.waiting(cell(), MachinePower.FABRICATOR, battery.getEnergyStored(), PIECE_RF); }

    public boolean canPress() { return waiting() == null; }

    /** Pays for one piece and starts the press: false (nothing paid) if it can't. */
    public boolean press() {
        if (!canPress() || !battery.use(PIECE_RF) || !MachinePower.pay(cell(), MachinePower.FABRICATOR)) return false;
        cell.setChanged();
        pressing = PRESS_TICKS;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 0.7F);
        setChanged();
        return true;
    }

    public boolean pressing() { return pressing > 0; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SuitFabricatorBlockEntity self) {
        if (!(level instanceof ServerLevel server)) return;
        if (self.pressing > 0) {
            self.pressing--;
            if (self.pressing % 20 == 10) server.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4F, 1.3F);
        }
        boolean lit = self.pressing > 0;
        if (state.getValue(SuitFabricatorBlock.ACTIVE) != lit) level.setBlock(pos, state.setValue(SuitFabricatorBlock.ACTIVE, lit), Block.UPDATE_CLIENTS);
    }

    @Override public void stock() { charge(); }

    /** Fills the battery and seats a full cell (tests, previews, the bunker's own bench). */
    public void charge() {
        battery.set(battery.getMaxEnergyStored());
        if (!CoronaCellItem.is(cell())) cell.setItem(0, CoronaCellItem.full());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        battery.save(tag);
        if (!cell().isEmpty()) tag.put("Cell", cell().save(registries));
        tag.putInt("Pressing", pressing);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        battery.load(tag);
        cell.setItem(0, tag.contains("Cell") ? ItemStack.parseOptional(registries, tag.getCompound("Cell")) : ItemStack.EMPTY);
        pressing = tag.getInt("Pressing");
    }
}
