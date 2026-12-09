package com.jayptucker.heroesevolved.helix;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * A screenless machine of ours (the Meteor Radar, the Meteor Deflector): an RF battery any mod's cable fills, one Corona
 * Cell you seat by using it on the block (the old one comes back), {@link #ACTIVE} while it works (its live
 * animation), and a status line when used with an empty hand. Its cell drops when it is broken.
 */
public final class CellMachine {
    private CellMachine() {}

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    /** The block. */
    public abstract static class Block extends BaseEntityBlock {
        private final Supplier<? extends BlockEntityType<? extends Entity>> type;
        private final BiFunction<BlockPos, BlockState, ? extends Entity> make;

        protected Block(Properties properties, Supplier<? extends BlockEntityType<? extends Entity>> type,
                        BiFunction<BlockPos, BlockState, ? extends Entity> make) {
            super(properties);
            this.type = type;
            this.make = make;
            registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(ACTIVE); }

        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

        @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return make.apply(pos, state); }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
            if (level.isClientSide || t != type.get()) return null;
            return (lvl, pos, st, be) -> ((Entity) be).serverTick((ServerLevel) lvl, pos, st);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!CoronaCellItem.is(stack) || !(level.getBlockEntity(pos) instanceof Entity machine))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
            ItemStack old = machine.swapCell(stack.copyWithCount(1));
            stack.shrink(1);
            if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
            player.displayClientMessage(machine.status(), true);
            return ItemInteractionResult.CONSUME;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity machine)) return InteractionResult.PASS;
            if (!level.isClientSide) player.displayClientMessage(machine.status(), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
            if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof Entity machine && !machine.cell().isEmpty())
                Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, machine.swapCell(ItemStack.EMPTY));
            super.onRemove(state, level, pos, newState, moved);
        }

        @Override protected abstract MapCodec<? extends BaseEntityBlock> codec();
    }

    /** The block entity: battery, cell, and the job the subclass runs on the server tick. */
    public abstract static class Entity extends BlockEntity implements MachinePower.Stocked {
        protected final MachinePower.Spec spec;
        protected final MachinePower.Battery battery;
        private ItemStack cell = ItemStack.EMPTY;

        protected Entity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachinePower.Spec spec) {
            super(type, pos, state);
            this.spec = spec;
            this.battery = new MachinePower.Battery(spec).onChange(this::setChanged);
        }

        public MachinePower.Battery energy() { return battery; }

        public ItemStack cell() { return cell; }

        public ItemStack swapCell(ItemStack stack) {
            ItemStack old = cell;
            cell = stack;
            setChanged();
            return old;
        }

        @Override public void stock() {
            battery.set(battery.getMaxEnergyStored());
            if (!CoronaCellItem.is(cell)) cell = CoronaCellItem.full();
            setChanged();
        }

        /** Spends {@code corona} from the cell and {@code rf} from the battery if both are there; nothing otherwise. */
        protected boolean pay(int corona, int rf) {
            if (CoronaCellItem.charge(cell) < corona || battery.getEnergyStored() < rf) return false;
            CoronaCellItem.spend(cell, corona);
            battery.use(rf);
            setChanged();
            return true;
        }

        /** Why it can't work now, or null. */
        public String waiting(int rf) { return MachinePower.waiting(cell, spec, battery.getEnergyStored(), rf); }

        /** The server tick: run the job and say whether it is working (lights the block, plays its animation). */
        protected abstract boolean work(ServerLevel level, BlockPos pos);

        /** The machine's name line key, e.g. {@code block.heroesevolved.meteor_radar.status}. */
        protected abstract String statusKey();

        /** What it is doing, for the status line (one argument). */
        protected abstract Component doing();

        void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
            boolean active = work(level, pos);
            if (state.getValue(ACTIVE) != active) level.setBlock(pos, state.setValue(ACTIVE, active), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        /** "Meteor Radar: sweeping · 32,000 / 48,000 RF · Corona 80 / 100". */
        public Component status() {
            NumberFormat n = NumberFormat.getIntegerInstance(Locale.ROOT);
            Component corona = CoronaCellItem.is(cell)
                    ? Component.translatable("block.heroesevolved.ability_dampener.cell", CoronaCellItem.charge(cell), CoronaCellItem.MAX)
                    : Component.translatable("block.heroesevolved.ability_dampener.no_cell");
            return Component.translatable(statusKey(), doing(), n.format(battery.getEnergyStored()), n.format(battery.getMaxEnergyStored()))
                    .append(corona).withStyle(ChatFormatting.AQUA);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            battery.save(tag);
            if (!cell.isEmpty()) tag.put("Cell", cell.save(registries));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            battery.load(tag);
            cell = tag.contains("Cell") ? ItemStack.parseOptional(registries, tag.getCompound("Cell")) : ItemStack.EMPTY;
        }
    }
}
