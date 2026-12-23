package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The socket at the foot of a relay station's mast (the bottom of its riser, {@link Masts#foot}): where a cable, a generator
 * or a battery of any mod plugs in. A mast wants its Forge Energy ({@link MachinePower#MAST}) before anybody's power will fill
 * its coil. It gives none back, nothing breaks it, and its gauge shows what is in it; the light that climbs the mast is
 * {@code client/effects/setpiece/NoonArt}, from what the block entity tells every client near.
 */
public final class MastSocket {
    public static final int STEPS = 8;
    /** What the gauge shows, in eighths, and whether the mast is turned (all of it green). */
    public static final IntegerProperty GAUGE = IntegerProperty.create("gauge", 0, STEPS);
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    /** How often it tells the clients near, in ticks, and the least share that is worth telling. */
    private static final int TELL = 5;
    private static final float WORTH = .004F;

    private MastSocket() {}

    /** "120,000". */
    static String fe(int amount) { return NumberFormat.getIntegerInstance(Locale.ROOT).format(amount); }

    public static final class Block extends BaseEntityBlock {
        private static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(GAUGE, 0).setValue(TURNED, false));
        }

        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(GAUGE, TURNED); }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return createTickerHelper(type, ModBlocks.MAST_SOCKET_ENTITY.get(), level.isClientSide ? (l, at, s, e) -> e.ease() : (l, at, s, e) -> e.tick((ServerLevel) l));
        }

        /** Something that holds Forge Energy, used on it: it pours in what it will give. */
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            IEnergyStorage from = stack.getCount() == 1 ? stack.getCapability(Capabilities.EnergyStorage.ITEM) : null;
            if (from == null || !from.canExtract() || from.getEnergyStored() <= 0 || !(level.getBlockEntity(pos) instanceof Entity socket) || socket.turned() || socket.powered())
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
            if (socket.pour(from) > 0) level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, .7F, .5F + socket.power());
            player.displayClientMessage(socket.status(), true);
            return ItemInteractionResult.CONSUME;
        }

        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity socket)) return InteractionResult.PASS;
            if (!level.isClientSide) player.displayClientMessage(socket.status(), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static final class Entity extends BlockEntity {
        /** Those a client has loaded, for the light that climbs their masts. */
        private static final Set<Entity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

        /** Once the mast is turned it wants no more. */
        private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.MAST) {
            @Override public boolean canReceive() { return !turned && super.canReceive(); }
            @Override public int receiveEnergy(int most, boolean simulate) { return turned ? 0 : super.receiveEnergy(most, simulate); }
        }.onChange(this::changed);
        private boolean turned, full;
        /** How far its coil has come ({@link TurningData#charge}), and both as the clients were last told, or as one is drawing them now. */
        private float coil, toldPower = -1, toldCoil = -1, drawnPower, drawnCoil, lastPower, lastCoil;

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.MAST_SOCKET_ENTITY.get(), pos, state); }

        public MachinePower.Battery energy() { return battery; }
        public boolean turned() { return turned; }
        /** Whether it has all the Forge Energy it wants: powers fill the coil from here on. */
        public boolean powered() { return turned || battery.getEnergyStored() >= battery.getMaxEnergyStored(); }
        public float power() { return battery.getEnergyStored() / (float) battery.getMaxEnergyStored(); }
        public float coil() { return turned ? 1 : coil; }

        /** Takes what {@code from} will give, up to all that is wanted. */
        int pour(IEnergyStorage from) {
            int all = 0;
            for (int i = 0; i < 400; i++) {
                int fits = battery.receiveEnergy(Integer.MAX_VALUE, true), got = fits <= 0 ? 0 : from.extractEnergy(fits, false);
                if (got <= 0) break;
                all += battery.receiveEnergy(got, false);
            }
            return all;
        }

        /** Turning the mast takes all of it. */
        void spend() { full = false; battery.set(0); }

        private void changed() {
            setChanged();
            boolean now = battery.getEnergyStored() >= battery.getMaxEnergyStored();
            if (now && !full && level instanceof ServerLevel world) Masts.awake(world, worldPosition);
            full = now;
        }

        private void tick(ServerLevel world) {
            if (world.getGameTime() % TELL != 0) return;
            TurningData data = TurningData.get(world.getServer());
            boolean was = turned;
            turned = data.masts.contains(worldPosition);
            coil = data.charge.getOrDefault(worldPosition, 0F);
            BlockState state = getBlockState(), next = state.setValue(TURNED, turned).setValue(GAUGE, turned ? STEPS : Mth.floor(power() * STEPS));
            if (next != state) world.setBlock(worldPosition, next, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            float power = power();
            if (was == turned && Math.abs(power - toldPower) < WORTH && Math.abs(coil - toldCoil) < WORTH && (power < 1 || toldPower >= 1)) return;
            toldPower = power;
            toldCoil = coil;
            world.sendBlockUpdated(worldPosition, next, next, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        /** What somebody who puts a hand on it is told. */
        public Component status() {
            if (turned) return Component.translatable("turning.heroesevolved.socket.turned");
            String now = fe(battery.getEnergyStored()), most = fe(battery.getMaxEnergyStored());
            boolean plan = level != null && level.getServer() != null && TurningData.get(level.getServer()).plan;
            if (!plan) return Component.translatable("turning.heroesevolved.socket.idle", now, most);
            return powered() ? Component.translatable("turning.heroesevolved.socket.powered", Mth.floor(coil * 100)) : Component.translatable("turning.heroesevolved.socket.dead", now, most);
        }

        // --- on a client: what is drawn, a step behind what is so

        private void ease() {
            lastPower = drawnPower;
            lastCoil = drawnCoil;
            drawnPower += (power() - drawnPower) * .18F;
            drawnCoil += (coil() - drawnCoil) * .12F;
        }
        public float drawnPower(float partial) { return Mth.lerp(partial, lastPower, drawnPower); }
        public float drawnCoil(float partial) { return Mth.lerp(partial, lastCoil, drawnCoil); }
        public static List<Entity> loaded() { LOADED.removeIf(BlockEntity::isRemoved); return LOADED.isEmpty() ? List.of() : List.copyOf(LOADED); }
        @Override public void onLoad() {
            super.onLoad();
            if (level == null || !level.isClientSide) return;
            drawnPower = lastPower = power();
            drawnCoil = lastCoil = coil();
            LOADED.add(this);
        }
        @Override public void onChunkUnloaded() { super.onChunkUnloaded(); LOADED.remove(this); }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            battery.save(tag);
            tag.putFloat("Coil", coil);
            tag.putBoolean("Turned", turned);
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            battery.load(tag);
            coil = tag.getFloat("Coil");
            turned = tag.getBoolean("Turned");
            full = battery.getEnergyStored() >= battery.getMaxEnergyStored();
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }
}
