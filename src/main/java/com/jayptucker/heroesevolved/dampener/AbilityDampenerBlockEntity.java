package com.jayptucker.heroesevolved.dampener;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.GuardMachine;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * An Ability Dampener's insides: a Forge Energy battery and the field it pays for. Every tick it stands switched on,
 * unpowered by redstone and with enough energy, it burns {@link DampenerGeometry#upkeep} FE and holds a sphere of
 * {@code radius} blocks round itself in which no power answers.
 *
 * <p>Like every machine of ours it also burns a Corona Cell ({@link MachinePower#DAMPENER}): one Corona for each minute
 * the field holds, paid as each minute starts (two to four at a Range Upgrade's radius: {@link DampenerGeometry#corona});
 * with no cell that can pay, the field won't rise. A Company raid's pylon needs none and holds none: it takes no cell or
 * Range Upgrade from a player, and it never gives a cell back (company/RaidPylons drains its charge as it breaks).
 *
 * <p>Up to three Range Upgrades (Trello #226) open 24, 32 and 48 blocks and grow the battery. They stay fitted, and go
 * with the projector's item when it is broken, as its charge does.
 *
 * <p>The field is only live while the block entity ticks: an EMP that stalls it (or drains it) drops the field that
 * same tick, because {@link #live()} asks when it last paid.
 */
public final class AbilityDampenerBlockEntity extends BlockEntity implements MachinePower.Stocked, GuardMachine, MenuProvider {
    private final Battery energy = new Battery();
    private int radius = DampenerGeometry.DEFAULT_RADIUS;
    private boolean enabled = true;
    /** Ticks the field has been spinning up, 0 when down, {@link DampenerGeometry#SPIN_UP} once full. */
    private int spin;
    /** The game tick it last paid for a full field; the field is live only while this is current. */
    private long paidAt = Long.MIN_VALUE / 2;
    /** A Company raid's pylon (company/FieldTech): it goes when no live raid owns it. */
    private boolean company;
    /** The seated Corona Cell, and ticks of field its last Corona still pays for. */
    private ItemStack cell = ItemStack.EMPTY;
    private int coronaLeft;
    /** Corona a minute the running minute was paid at: a step up to a dearer radius starts a fresh minute at its rate. */
    private int coronaRate;
    /** Range Upgrades fitted, 0 to {@link DampenerGeometry#MAX_UPGRADES}. */
    private int upgrades;

    public AbilityDampenerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ABILITY_DAMPENER_ENTITY.get(), pos, state);
    }

    // ------------------------------------------------------------------
    // What the rest of the mod asks
    // ------------------------------------------------------------------

    public IEnergyStorage energy() { return energy; }
    public int stored() { return energy.getEnergyStored(); }
    public int radius() { return radius; }
    public boolean enabled() { return enabled; }
    /** Range Upgrades fitted. */
    public int upgrades() { return upgrades; }
    /** The battery's size with its upgrades. */
    public int capacity() { return DampenerGeometry.capacity(upgrades); }

    /** Fits one Range Upgrade, if it has room: it opens the next radius and grows the battery. Returns whether it fitted. */
    public boolean fitUpgrade() {
        if (upgrades >= DampenerGeometry.MAX_UPGRADES) return false;
        setUpgrades(upgrades + 1);
        return true;
    }

    /** Sets how many upgrades are fitted, resizing the battery and keeping the radius one it offers. */
    @Override public void setUpgrades(int count) {
        upgrades = DampenerGeometry.upgrades(count);
        energy.resize(capacity());
        radius = DampenerGeometry.valid(radius, upgrades);
        setChanged();
    }

    /** True while the field is up: fully spun and paid for this tick or the last. */
    public boolean live() {
        return level != null && !isRemoved() && spin >= DampenerGeometry.SPIN_UP && level.getGameTime() - paidAt <= 1;
    }

    /** Whether {@code point} is inside the live field. */
    public boolean covers(Vec3 point) {
        Vec3 here = Vec3.atCenterOf(worldPosition);
        return live() && point.distanceToSqr(here) <= (double) radius * radius && !Fields.parts(level, here, point);
    }

    /** Set down by a raid's field tech: on, at {@code radius}, holding {@code fe}, and the raid's (it goes when the raid does). */
    public void deploy(int radius, int fe) {
        this.radius = DampenerGeometry.valid(radius, upgrades);
        enabled = true;
        company = true;
        fill(fe);
    }

    /** Whether a Company raid set it down. */
    public boolean company() { return company; }

    /**
     * Fills the battery directly (tests, the creative tab's full projector), seating a full cell if it has none. A raid's
     * pylon gets no cell: it needs none, and one in it would come out of the Company's kit as a free full cell.
     */
    public void fill(int fe) {
        energy.set(Math.clamp((long) stored() + fe, 0, capacity()));
        if (fe > 0 && cell.isEmpty() && !company) cell = CoronaCellItem.full();
        setChanged();
    }

    @Override public void stock() { fill(capacity()); }

    /** The seated Corona Cell (empty if none). */
    public ItemStack cell() { return cell; }

    /** Seats {@code stack} (one cell) and hands back whatever was seated before. */
    public ItemStack swapCell(ItemStack stack) {
        ItemStack old = cell;
        cell = stack;
        setChanged();
        return old;
    }

    /**
     * Whether the cell can keep the field up: a raid's pylon needs none. A minute is paid as it starts, at the radius's
     * rate; stepping up to a dearer radius mid-minute pays a fresh minute at the new rate, so a field can't be paid for
     * small and run big.
     */
    private boolean coronaPaid() {
        if (company) return true;
        int rate = DampenerGeometry.corona(radius);
        if (coronaLeft > 0 && rate <= coronaRate) return true;
        if (!com.jayptucker.heroesevolved.helix.CoronaCellItem.spend(cell, rate)) return false;
        coronaLeft = MachinePower.DAMPENER.coronaTicks();
        coronaRate = rate;
        setChanged();
        return true;
    }

    // ------------------------------------------------------------------
    // What a player changes
    // ------------------------------------------------------------------

    /** The next radius. Returns it. */
    public int cycleRadius() {
        radius = DampenerGeometry.next(radius, upgrades);
        setChanged();
        return radius;
    }

    /** Switches it on or off. Returns whether it is now on. */
    boolean toggle() {
        enabled = !enabled;
        setChanged();
        return enabled;
    }

    // ------------------------------------------------------------------
    // Its screen
    // ------------------------------------------------------------------

    /** On its screen: what a tick of the field costs in hundreds of RF, Corona a minute, whether redstone holds it off, and which ring its radius is. */
    @Override public ContainerData watched() {
        return (GuardMenu.Reading) i -> switch (i) {
            case GuardMenu.ENERGY -> (int) (1000L * stored() / capacity());
            case GuardMenu.WAITING -> MachinePower.code(!enabled || coronaLeft > 0 && stored() >= DampenerGeometry.upkeep(radius) ? null
                    : !CoronaCellItem.is(cell) ? "no_cell" : coronaLeft <= 0 && CoronaCellItem.charge(cell) < DampenerGeometry.corona(radius) ? "cell_spent"
                    : stored() < DampenerGeometry.upkeep(radius) ? "no_power" : null);
            case GuardMenu.WORKING -> live() ? 1 : 0;
            case GuardMenu.REACH -> radius;
            case GuardMenu.SWITCH -> enabled ? 1 : 0;
            case GuardMenu.OWN -> DampenerGeometry.upkeep(radius) / 100;
            case GuardMenu.OWN + 1 -> DampenerGeometry.corona(radius);
            case GuardMenu.OWN + 2 -> level != null && level.hasNeighborSignal(worldPosition) ? 1 : 0;
            case GuardMenu.OWN + 3 -> DampenerGeometry.step(radius);
            default -> 0;
        };
    }

    @Override public boolean pressed(Player player, int button) {
        if (company) return false;
        int[] radii = DampenerGeometry.radii(upgrades);
        int at = DampenerGeometry.step(radius);
        switch (button) {
            case GuardMenu.TOGGLE -> toggle();
            case GuardMenu.LESS -> radius = radii[Math.max(0, at - 1)];
            case GuardMenu.MORE -> radius = radii[Math.min(radii.length - 1, at + 1)];
            default -> { return false; }
        }
        setChanged();
        return true;
    }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new GuardMenu(ModMenus.ABILITY_DAMPENER, id, inventory, this); }

    // ------------------------------------------------------------------
    // Ticking (server only; an EMP's stall skips this)
    // ------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbilityDampenerBlockEntity self) {
        if (!(level instanceof ServerLevel server)) return;
        // A raid's pylon whose raid is over (or gone with a restart) goes too.
        if (self.company && !com.jayptucker.heroesevolved.company.RaidPylons.owned(level, pos)) {
            com.jayptucker.heroesevolved.company.RaidPylons.take(server, pos);
            return;
        }
        boolean wanted = self.enabled && !level.hasNeighborSignal(pos);
        int cost = self.company ? DampenerGeometry.raidUpkeep(self.radius) : DampenerGeometry.upkeep(self.radius);
        boolean paid = wanted && self.energy.getEnergyStored() >= cost && self.coronaPaid() && self.energy.burn(cost);
        if (paid && !self.company) self.coronaLeft--;
        boolean wasLive = self.live();
        if (paid) {
            if (self.spin == 0) server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
            self.spin = Math.min(DampenerGeometry.SPIN_UP, self.spin + 1);
            if (self.spin >= DampenerGeometry.SPIN_UP) self.paidAt = server.getGameTime();
            self.setChanged();
        } else if (self.spin > 0) {
            self.spin = 0;
            server.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
        boolean live = self.live();
        if (live != wasLive || live) Dampening.track(self, live);
        boolean lit = self.spin > 0;
        if (state.getValue(AbilityDampenerBlock.ACTIVE) != lit)
            level.setBlock(pos, state.setValue(AbilityDampenerBlock.ACTIVE, lit), Block.UPDATE_CLIENTS);
        // The first copy goes out the moment it starts, so the dome is seen growing from the pylon.
        if (self.spin == 1 || self.spin > 0 && server.getGameTime() % DampenerGeometry.FIELD_RESEND == 0) self.show(server);
        if (live && server.getGameTime() % 80 == 0)
            server.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6F, 0.55F);
    }

    /**
     * The dome: origin at the block's centre, target's x is how far it has spun (0 to 1), scale is its radius. Bound
     * to nothing, so an unbound successor at the same origin and target would stop it; the art fades it out itself.
     */
    private void show(ServerLevel level) {
        Vec3 center = Vec3.atCenterOf(worldPosition);
        float grown = spin / (float) DampenerGeometry.SPIN_UP;
        SetPiecePayload.send(level, Piece.DAMPENER_FIELD, center, center.add(grown, 0, 0), radius, null);
    }

    @Override public void setRemoved() {
        super.setRemoved();
        Dampening.track(this, false);
    }

    // ------------------------------------------------------------------
    // Saving, and carrying the charge in the item when it's broken
    // ------------------------------------------------------------------

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", stored());
        tag.putInt("radius", radius);
        tag.putBoolean("enabled", enabled);
        if (company) tag.putBoolean("company", true);
        if (!cell.isEmpty()) tag.put("cell", cell.save(registries));
        tag.putInt("corona_left", coronaLeft);
        tag.putInt("corona_rate", coronaRate);
        if (upgrades > 0) tag.putInt("upgrades", upgrades);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        upgrades = DampenerGeometry.upgrades(tag.getInt("upgrades"));
        energy.resize(capacity());
        energy.set(Math.clamp(tag.getInt("energy"), 0, capacity()));
        radius = DampenerGeometry.valid(tag.contains("radius") ? tag.getInt("radius") : DampenerGeometry.DEFAULT_RADIUS, upgrades);
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        company = tag.getBoolean("company");
        cell = tag.contains("cell") ? ItemStack.parseOptional(registries, tag.getCompound("cell")) : ItemStack.EMPTY;
        coronaLeft = tag.getInt("corona_left");
        coronaRate = tag.contains("corona_rate") ? tag.getInt("corona_rate") : 1;
    }

    @Override protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (stored() > 0) components.set(ModItems.STORED_ENERGY.get(), stored());
        if (upgrades > 0) components.set(ModItems.DAMPENER_UPGRADES.get(), upgrades);
    }

    @Override protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        upgrades = DampenerGeometry.upgrades(input.getOrDefault(ModItems.DAMPENER_UPGRADES.get(), 0));
        energy.resize(capacity());
        energy.set(Math.clamp(input.getOrDefault(ModItems.STORED_ENERGY.get(), 0), 0, capacity()));
    }

    @Override public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("energy");
        tag.remove("upgrades");
    }

    /** The projector's battery. Machines, cables and an Electrokinetic's lightning fill it; an EMP drains it. */
    private final class Battery extends EnergyStorage {
        Battery() { super(DampenerGeometry.CAPACITY, DampenerGeometry.MAX_RECEIVE, DampenerGeometry.MAX_EXTRACT); }

        void set(long fe) { energy = (int) Math.clamp(fe, 0, capacity); }

        /** A new size (a Range Upgrade fitted), keeping what it holds. */
        void resize(int size) {
            capacity = size;
            energy = Math.min(energy, capacity);
        }

        /** Pays {@code fe} if it has it. */
        boolean burn(int fe) {
            if (energy < fe) return false;
            energy -= fe;
            return true;
        }

        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            if (level instanceof ServerLevel server && GridDisruption.jammed(server, worldPosition)) return 0;
            int got = super.receiveEnergy(toReceive, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }

        @Override public int extractEnergy(int toExtract, boolean simulate) {
            int took = super.extractEnergy(toExtract, simulate);
            if (took > 0 && !simulate) setChanged();
            return took;
        }
    }
}
