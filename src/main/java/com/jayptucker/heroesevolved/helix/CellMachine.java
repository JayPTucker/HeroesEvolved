package com.jayptucker.heroesevolved.helix;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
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
 * A machine of ours that guards a place (the Fallfinder, {@link MeteorRadar}; the Sky Shield, {@link MeteorDeflector}): an RF battery any
 * mod's cable fills, one Corona Cell you seat by using it on the block (the old one comes back), up to {@link #UPGRADES}
 * Range Upgrades fitted the same way, {@link #ACTIVE} while it works (its live animation), and a screen ({@link GuardMenu}) when
 * used with an empty hand. Its cell and its upgrades drop when it is broken.
 */
public final class CellMachine {
    private CellMachine() {}

    /** The most Range Upgrades one takes. */
    public static final int UPGRADES = GuardMachine.UPGRADES;
    /** How often one left showing what it covers shows it again, in ticks: a little before the last one has faded. */
    private static final int PREVIEWS = 170;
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
            return (lvl, pos, st, be) -> {
                Entity machine = (Entity) be;
                machine.serverTick((ServerLevel) lvl, pos, st);
                if (machine.previewing && lvl.getGameTime() - machine.shown >= PREVIEWS) {
                    machine.shown = lvl.getGameTime();
                    machine.show((ServerLevel) lvl, pos);
                }
            };
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (stack.is(ModItems.DAMPENER_RANGE_UPGRADE.get()) && level.getBlockEntity(pos) instanceof Entity machine) {
                if (level.isClientSide) return ItemInteractionResult.SUCCESS;
                if (!level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
                if (!machine.fitUpgrade()) {
                    player.displayClientMessage(Component.translatable("block.heroesevolved.machine.upgrades_full", UPGRADES).withStyle(ChatFormatting.GRAY), true);
                    return ItemInteractionResult.CONSUME;
                }
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
                player.displayClientMessage(Component.translatable("block.heroesevolved.machine.upgraded", machine.upgrades(), UPGRADES, machine.reach())
                        .withStyle(ChatFormatting.AQUA), true);
                machine.show((ServerLevel) level, pos);
                return ItemInteractionResult.CONSUME;
            }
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
            if (!level.isClientSide) player.openMenu(machine);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
            if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof Entity machine) {
                if (!machine.cell().isEmpty()) Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, machine.swapCell(ItemStack.EMPTY));
                if (machine.upgrades() > 0) Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                        new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get(), machine.upgrades()));
            }
            super.onRemove(state, level, pos, newState, moved);
        }

        @Override protected abstract MapCodec<? extends BaseEntityBlock> codec();
    }

    /** The block entity: battery, cell, and the job the subclass runs on the server tick. */
    public abstract static class Entity extends BlockEntity implements MachinePower.Stocked, GuardMachine, MenuProvider {
        protected final MachinePower.Spec spec;
        protected final MachinePower.Battery battery;
        private ItemStack cell = ItemStack.EMPTY;
        private int upgrades;
        private boolean previewing;
        private long shown = -1000;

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

        /** Range Upgrades fitted, 0 to {@link #UPGRADES}. */
        public int upgrades() { return upgrades; }

        /** Fits one more Range Upgrade; false if it holds all it can. */
        public boolean fitUpgrade() {
            if (upgrades >= UPGRADES) return false;
            setUpgrades(upgrades + 1);
            return true;
        }

        /** Whether it is left showing what it covers, for everyone near. */
        public boolean previewing() { return previewing; }

        public void setPreviewing(boolean on) {
            previewing = on;
            shown = -1000;
            setChanged();
        }

        public void setUpgrades(int fitted) {
            upgrades = Math.clamp(fitted, 0, UPGRADES);
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        /** How far it reaches, in blocks, with the upgrades it has. */
        public abstract int reach();

        /** Shows everyone near how far that is, if it is a distance worth drawing. */
        protected void show(ServerLevel level, BlockPos pos) {}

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

        /** Its menu's type. */
        protected abstract Supplier<MenuType<GuardMenu>> menu();

        /** The numbers of its own on its screen, after {@link GuardMenu#OWN}. */
        protected int own(int index) { return 0; }

        /** What stops it now, for its screen, or null. */
        protected abstract String stopped();

        @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

        @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new GuardMenu(menu(), id, inventory, this); }

        @Override public ContainerData watched() {
            return (GuardMenu.Reading) i -> switch (i) {
                case GuardMenu.ENERGY -> (int) (1000L * battery.getEnergyStored() / battery.getMaxEnergyStored());
                case GuardMenu.WAITING -> MachinePower.code(stopped());
                case GuardMenu.WORKING -> getBlockState().getValue(ACTIVE) ? 1 : 0;
                case GuardMenu.REACH -> reach();
                case GuardMenu.SWITCH -> previewing ? 1 : 0;
                default -> own(i - GuardMenu.OWN);
            };
        }

        @Override public boolean pressed(Player player, int button) {
            if (button != GuardMenu.TOGGLE) return false;
            setPreviewing(!previewing);
            return true;
        }

        /** The machine's name line key, e.g. {@code block.heroesevolved.meteor_radar.status}. */
        protected abstract String statusKey();

        /** What it is doing, for the status line (one argument). */
        protected abstract Component doing();

        void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
            boolean active = work(level, pos);
            if (state.getValue(ACTIVE) != active) level.setBlock(pos, state.setValue(ACTIVE, active), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        /** "Fallfinder: sweeping 160 blocks · 32,000 / 48,000 RF · Corona 80 / 100". */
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
            if (upgrades > 0) tag.putInt("Upgrades", upgrades);
            tag.putBoolean("Previewing", previewing);
        }

        /** Each client knows how far it reaches ({@link MeteorDeflector#over}). */
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Upgrades", upgrades);
            return tag;
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            battery.load(tag);
            cell = tag.contains("Cell") ? ItemStack.parseOptional(registries, tag.getCompound("Cell")) : ItemStack.EMPTY;
            upgrades = Math.clamp(tag.getInt("Upgrades"), 0, UPGRADES);
            previewing = tag.getBoolean("Previewing");
        }
    }
}
