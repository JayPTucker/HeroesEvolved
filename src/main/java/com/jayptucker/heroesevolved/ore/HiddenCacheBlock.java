package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.team.HeroTeams;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A chest behind a Nightglass Panel ({@link NightglassPanelItem}). To look at, to hear and to name it is a block of the wall it
 * stands in ({@link #wall}); only whoever hid it and their team can open it ({@link Entity#opens}), hoppers and pipes find
 * nothing there, and whoever breaks it gets the chest, the panel and everything inside.
 */
public final class HiddenCacheBlock extends BaseEntityBlock {
    public static final MapCodec<HiddenCacheBlock> CODEC = simpleCodec(HiddenCacheBlock::new);
    public static final int SIZE = 27;

    public HiddenCacheBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    /** What a wall round {@code pos} is made of: the solid block there is most of beside it, those level with it counting double; stone if there is none. */
    static BlockState wall(ServerLevel level, BlockPos pos) {
        Map<BlockState, Integer> seen = new HashMap<>();
        BlockState best = Blocks.STONE.defaultBlockState();
        int most = 0;
        for (Direction way : Direction.values()) {
            BlockPos at = pos.relative(way);
            BlockState beside = level.getBlockState(at);
            if (beside.getBlock() instanceof HiddenCacheBlock && level.getBlockEntity(at) instanceof Entity other) beside = other.mimic();
            else if (beside.hasBlockEntity() || !beside.isSolidRender(level, at)) continue;
            int n = seen.merge(beside, way.getAxis().isHorizontal() ? 2 : 1, Integer::sum);
            if (n > most) { most = n; best = beside; }
        }
        return best;
    }

    private static BlockState mimic(BlockGetter level, BlockPos pos) { return level.getBlockEntity(pos) instanceof Entity cache ? cache.mimic() : Blocks.STONE.defaultBlockState(); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof Entity cache) || !cache.opens(player)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            player.openMenu(cache);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, .5F, 1.4F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity cache) {
            Containers.dropContents(level, pos, cache);
            Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, new ItemStack(cache.chest));
            Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, new ItemStack(OreGear.NIGHTGLASS_PANEL.get()));
        }
        super.onRemove(state, level, pos, now, moved);
    }

    // ---- What it seems to be, to everything that asks.

    @Override public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, net.minecraft.world.entity.@Nullable Entity by) {
        BlockState as = mimic(level, pos);
        return as.getSoundType(level, pos, by);
    }
    @Override public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) { return new ItemStack(mimic(level, pos).getBlock()); }
    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) { return mimic(level, pos).getDestroyProgress(player, level, pos); }
    @Override public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) { return true; }
    @Override public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState asked, @Nullable BlockPos from) { return mimic(level, pos); }

    /** What is in it, whose it is and what it looks like. */
    public static final class Entity extends BaseContainerBlockEntity implements WorldlyContainer {
        /** The block it is drawn as ({@code client/ore/HiddenCacheModel}). */
        public static final ModelProperty<BlockState> AS = new ModelProperty<>();
        private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        private BlockState mimic = Blocks.STONE.defaultBlockState();
        private Block chest = Blocks.CHEST;
        private @Nullable UUID owner;

        public Entity(BlockPos pos, BlockState state) { super(OreGear.HIDDEN_CACHE_ENTITY.get(), pos, state); }

        public BlockState mimic() { return mimic; }
        public @Nullable UUID owner() { return owner; }

        void hide(Player by, Block chest, NonNullList<ItemStack> held, BlockState wall) {
            this.owner = by.getUUID();
            this.chest = chest;
            this.items = held;
            look(wall);
        }

        void look(BlockState wall) {
            mimic = wall;
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /** Whether it opens for {@code p}: whoever hid it, their team, and an admin in creative. */
        public boolean opens(Player p) {
            if (owner == null || owner.equals(p.getUUID()) || p.isCreative() && p.hasPermissions(2)) return true;
            if (p instanceof ServerPlayer s) return HeroTeams.sameTeam(s.getServer(), owner, p.getUUID());
            // (A team mate's client doesn't know: the server answers.)
            return false;
        }

        @Override public boolean canOpen(Player p) { return opens(p) && super.canOpen(p); }
        @Override protected Component getDefaultName() { return Component.translatable("container.heroesevolved.hidden_cache"); }
        @Override protected NonNullList<ItemStack> getItems() { return items; }
        @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
        @Override public int getContainerSize() { return SIZE; }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return ChestMenu.threeRows(id, inventory, this); }

        /** A hopper under a wall finds a wall: nothing goes in or out but by hand. */
        @Override public int[] getSlotsForFace(Direction side) { return new int[0]; }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return false; }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }

        @Override public ModelData getModelData() { return ModelData.of(AS, mimic); }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
            tag.put("Wall", NbtUtils.writeBlockState(mimic));
            tag.putString("Chest", BuiltInRegistries.BLOCK.getKey(chest).toString());
            if (owner != null) tag.putUUID("Owner", owner);
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, items, registries);
            wall(tag, registries);
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("Chest"));
            chest = id == null ? Blocks.CHEST : BuiltInRegistries.BLOCK.getOptional(id).filter(b -> b != Blocks.AIR).orElse(Blocks.CHEST);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        }

        private void wall(CompoundTag tag, HolderLookup.Provider registries) {
            if (!tag.contains("Wall")) return;
            BlockState as = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Wall"));
            mimic = as.isAir() ? Blocks.STONE.defaultBlockState() : as;
        }

        /** Each client is told what to draw and whose it is, so its own opens at once: never what is in it. */
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.put("Wall", NbtUtils.writeBlockState(mimic));
            if (owner != null) tag.putUUID("Owner", owner);
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { drawn(tag, registries); }
        @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) { drawn(packet.getTag(), registries); }

        private void drawn(CompoundTag tag, HolderLookup.Provider registries) {
            wall(tag, registries);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            requestModelDataUpdate();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }
}
