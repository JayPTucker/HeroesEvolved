package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.network.FieldScreenPayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What holds somebody's force field up: a Forge Energy battery, a level (1 to 5), how far out its wall stands, and whose it is.
 * Every number is {@link FieldGeometry}'s. It works from {@link GeneratorField#tick}, not from the level's block entity list, so
 * nothing that stalls a machine stalls it, and its battery gives nothing back, so nothing drains it.
 */
public final class ForceFieldGeneratorBlockEntity extends BlockEntity {
    /** What it is doing, in the order the screen and Jade know them. */
    public enum Doing { UP, SHUTTING, OFF, SIGNAL, UNPOWERED, BROKEN, REFUSED }

    private final Battery energy = new Battery();
    private int level_ = 1;
    /** The level whose distance its wall stands at: its own, or a lower one. */
    private int reach = 1;
    private boolean on = true, anyone;
    private @Nullable UUID owner;
    private String ownerName = "";
    /** When it may stand again after it was broken, by the world's clock; and what that is saved as, in the block and in its item. */
    private static final String DOWN = "down_until";
    private long downUntil;
    /** Whether its wall stood when this was saved. */
    private boolean stood;
    private Doing doing = Doing.OFF;
    /** Why it may not stand here ({@link FieldGround#refuses}), or null; and whether that has been asked yet. */
    private @Nullable String refused;
    private boolean asked;
    private @Nullable GeneratorField field;

    public ForceFieldGeneratorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.FORCE_FIELD_GENERATOR_ENTITY.get(), pos, state); }

    // ------------------------------------------------------------------
    // What the rest of the mod asks
    // ------------------------------------------------------------------

    public IEnergyStorage energy() { return energy; }
    public int stored() { return energy.getEnergyStored(); }
    public int capacity() { return FieldGeometry.battery(level_); }
    public int fieldLevel() { return level_; }
    public int reach() { return reach; }
    public boolean anyone() { return anyone; }
    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public Doing doing() { return doing; }
    public @Nullable GeneratorField field() { return field; }
    /** Ticks until it may stand again, 0 if it isn't broken. */
    public long down() { return level == null ? 0 : Math.max(0, downUntil - level.getGameTime()); }
    /** Its wall: a ball round the middle of the block. */
    public Shape shape() { return Shape.ball(Vec3.atCenterOf(worldPosition), FieldGeometry.radius(reach)); }

    /** Whether {@code p} may change how it is set, or take it away. */
    public boolean mayChange(Player p) { return p.isCreative() || field == null || field.owns(p); }

    public void owned(UUID id, String name) { owner = id; ownerName = name; setChanged(); }
    /** Filled by hand: the console, the tests. */
    public void fill(int fe) { energy.set(Math.clamp((long) stored() + fe, 0, capacity())); setChanged(); }
    /** Straight to {@code to}, with nothing paid: the console, the tests. */
    public void setLevel(int to) {
        boolean widest = reach == level_;
        level_ = FieldGeometry.level(to);
        if (widest || reach > level_) reach = level_;
        energy.resize(capacity());
        changed();
    }

    // ------------------------------------------------------------------
    // What its people change
    // ------------------------------------------------------------------

    /** Fits the coils the next level takes out of {@code p}'s pockets. Says how it went, as the end of a language key. */
    public String upgrade(Player p) {
        if (level_ >= FieldGeometry.LEVELS) return "highest";
        int takes = p.isCreative() ? 0 : FieldGeometry.coils(level_ + 1), has = 0;
        for (var stack : p.getInventory().items) if (stack.is(ModItems.FIELD_COIL.get())) has += stack.getCount();
        for (var stack : p.getInventory().offhand) if (stack.is(ModItems.FIELD_COIL.get())) has += stack.getCount();
        if (has < takes) return "coils";
        if (takes > 0) p.getInventory().clearOrCountMatchingItems(s -> s.is(ModItems.FIELD_COIL.get()), takes, p.inventoryMenu.getCraftSlots());
        setLevel(level_ + 1);
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, .9F, .9F + .08F * level_);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, .6F + .15F * level_);
        }
        return "done";
    }
    public void reach(int to) { reach = Math.clamp(to, 1, level_); changed(); }
    public void on(boolean now) { on = now; changed(); }
    public void anyone(boolean now) { anyone = now; changed(); }
    private void changed() { asked = false; setChanged(); }

    /** The beam has been through every skin of it. */
    void broken() {
        if (level == null) return;
        downUntil = level.getGameTime() + FieldGeometry.downTicks(level_);
        setChanged();
    }
    /** It may stand again now (the console). */
    public void mended() { downUntil = 0; setChanged(); }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    /** Its chunk isn't running. The wall is let be, and stands where it stood when it runs again. */
    void sleeps() {
        if (field == null) return;
        stood = field.shut();
        Fields.remove(field);
        field = null;
    }

    void work(ServerLevel world) {
        if (field == null) {
            field = new GeneratorField(world, this);
            Fields.add(field);
            if (stood) field.stood();
        }
        field.reshape(shape());
        long now = world.getGameTime();
        boolean signal = world.hasNeighborSignal(worldPosition);
        // (What stands round it hardly ever changes: asked before it shuts, and now and then while it stands.)
        if (on && !signal && now >= downUntil && (!asked || (now + worldPosition.hashCode()) % 200 == 0)) {
            refused = FieldGround.refuses(world, field.shape(), owner, field);
            asked = true;
        }
        Doing is = !on ? Doing.OFF : signal ? Doing.SIGNAL : now < downUntil ? Doing.BROKEN : refused != null ? Doing.REFUSED
                : !energy.burn(FieldGeometry.upkeep(reach)) ? Doing.UNPOWERED : field.shut() ? Doing.UP : Doing.SHUTTING;
        boolean stands = is == Doing.UP || is == Doing.SHUTTING;
        if (is == Doing.REFUSED && !asked) return;
        if (stands || is != doing) setChanged();
        doing = is;
        stood = stands;
        field.stands(stands);
        BlockState state = getBlockState(), shown = state.setValue(ForceFieldGeneratorBlock.ACTIVE, stands).setValue(ForceFieldGeneratorBlock.LEVEL, level_);
        if (state != shown) world.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
        if (is == Doing.UP && now % 80 == 0) world.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, .7F, .45F);
    }

    /** What its screen shows {@code p}. */
    public FieldScreenPayload screen(ServerPlayer p, String said) {
        return new FieldScreenPayload(worldPosition, level_, reach, stored(), on, anyone, mayChange(p), doing.ordinal(), (int) (down() / 20), refused == null ? "" : refused, ownerName, said);
    }

    // ------------------------------------------------------------------
    // Coming and going
    // ------------------------------------------------------------------

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) GeneratorField.loaded(this);
    }
    @Override public void setRemoved() {
        super.setRemoved();
        GeneratorField.gone(this);
        if (field != null) { Fields.remove(field); field = null; }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", stored());
        tag.putInt("level", level_);
        tag.putInt("reach", reach);
        tag.putBoolean("on", on);
        tag.putBoolean("anyone", anyone);
        if (owner != null) tag.putUUID("owner", owner);
        if (!ownerName.isEmpty()) tag.putString("owner_name", ownerName);
        tag.putLong(DOWN, downUntil);
        tag.putBoolean("stood", stood);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        level_ = FieldGeometry.level(tag.contains("level") ? tag.getInt("level") : 1);
        reach = Math.clamp(tag.contains("reach") ? tag.getInt("reach") : level_, 1, level_);
        energy.resize(capacity());
        energy.set(tag.getInt("energy"));
        on = !tag.contains("on") || tag.getBoolean("on");
        anyone = tag.getBoolean("anyone");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("owner_name");
        downUntil = tag.getLong(DOWN);
        stood = tag.getBoolean("stood");
    }

    /**
     * Broken, its item keeps its level, its charge and how long its wall is still down, or picking it up and setting it down again
     * would put a wall the beam had just been through straight back. (Not whose it was: whoever sets it down again owns it.)
     */
    @Override protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (stored() > 0) components.set(ModItems.STORED_ENERGY.get(), stored());
        if (level_ > 1) components.set(ModItems.FIELD_LEVEL.get(), level_);
        if (down() > 0) components.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY.update(tag -> tag.putLong(DOWN, downUntil)));
    }
    @Override protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        level_ = reach = FieldGeometry.level(input.getOrDefault(ModItems.FIELD_LEVEL.get(), 1));
        energy.resize(capacity());
        energy.set(input.getOrDefault(ModItems.STORED_ENERGY.get(), 0));
        downUntil = input.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLong(DOWN);
    }
    @Override public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("energy");
        tag.remove("level");
        tag.remove(DOWN);
    }

    /** Fills from any side, and gives nothing back. */
    private final class Battery extends EnergyStorage {
        Battery() { super(FieldGeometry.BATTERY, FieldGeometry.RECEIVES, 0); }
        void set(long fe) { energy = (int) Math.clamp(fe, 0, capacity); }
        void resize(int size) { capacity = size; energy = Math.min(energy, capacity); }
        boolean burn(int fe) {
            if (energy < fe) return false;
            energy -= fe;
            return true;
        }
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            int got = super.receiveEnergy(toReceive, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }
    }
}
