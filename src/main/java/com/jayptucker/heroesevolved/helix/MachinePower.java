package com.jayptucker.heroesevolved.helix;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * What our machines run on (December 2026): Forge Energy (RF) from another mod's cables or an electrokinetic's
 * lightning, <em>and</em> a charged {@link CoronaCellItem} in their cell slot. The mod makes no RF of its own (the user's
 * choice). One place holds every machine's numbers, read by the machines, their screens, JEI and the docs.
 *
 * <p>A job pays its Corona when it starts (so a cell pulled half way never strands it) and its RF every tick it runs;
 * out of RF it waits where it is. A machine's battery takes RF from any side and gives none back.
 */
public final class MachinePower {
    private MachinePower() {}

    /**
     * One machine's appetite.
     *
     * @param capacity    RF its battery holds
     * @param maxReceive  RF a tick it takes in
     * @param perTick     RF a tick while it works (or holds its field)
     * @param corona      Corona a job takes from the cell (a spin, a brew, a piece, a push, or a stretch of running)
     * @param coronaTicks for a machine that runs rather than does jobs: ticks of running one {@code corona} pays for
     */
    public record Spec(int capacity, int maxReceive, int perTick, int corona, int coronaTicks) {
        /** RF one job of {@code ticks} ticks costs in all. */
        public int perJob(int ticks) { return perTick * ticks; }
    }

    /** A spin: 20 s at 40 RF/t (16,000 RF) and 5 Corona, so a full cell spins 20 samples. */
    public static final Spec CENTRIFUGE = new Spec(64_000, 2_000, 40, 5, 0);
    /** A raw metal spun into two ingots: 5 s at the same 40 RF/t (4,000 RF) and 1 Corona, so a full cell does 100. */
    public static final Spec METALS = new Spec(64_000, 2_000, 40, 1, 0);
    /** A brew: 20 s at 30 RF/t (12,000 RF) and 5 Corona. An ore growing: 5 minutes of the same (180,000 RF). */
    public static final Spec SYNTHESIS = new Spec(48_000, 2_000, 30, 5, 0);
    /** A powered or protective suit's piece: 3 s of pressing at 200 RF/t (12,000 RF) and 3 Corona. */
    public static final Spec FABRICATOR = new Spec(48_000, 4_000, 200, 3, 0);
    /** Any other piece, a lining or a repair: the same RF and no Corona, so armour can be made before the first Eclipse. */
    public static final Spec PRESS = new Spec(48_000, 4_000, 200, 0, 0);
    /** A healing in a Cryochamber: 5 s at 100 RF/t (10,000 RF) and 2 Corona, so a full cell heals 50 times. */
    public static final Spec CRYOCHAMBER = new Spec(48_000, 4_000, 100, 2, 0);
    /**
     * The dampener field keeps its own RF upkeep (DampenerGeometry); its cell pays 1 Corona a minute it holds, or 2 to 4
     * at a Range Upgrade's radius ({@code DampenerGeometry.corona}).
     */
    public static final Spec DAMPENER = new Spec(0, 0, 0, 1, 1_200);
    /** The radar sweeps at 20 RF/t and burns 1 Corona every ten minutes it sweeps. */
    public static final Spec RADAR = new Spec(48_000, 2_000, 20, 1, 12_000);
    /** A shot at a great meteor: 40,000 RF and 10 Corona (a falling star's is cheaper: MeteorDeflector). */
    public static final Spec DEFLECTOR = new Spec(240_000, 10_000, 0, 10, 0);

    /**
     * A relay station's mast in the new world, before it can be turned ({@code turning/MastSocket}): no Corona. Eight minutes on a
     * 40 FE/t generator, 40 seconds of an electrokinetic's Live Current, no time from a good battery. One blow of lightning goes in whole.
     */
    public static final Spec MAST = new Spec(400_000, 40_000, 0, 0, 0);

    /**
     * A machine that comes stocked (a full battery and a full Corona Cell) when a structure builds it, so the bunker's
     * lab works the first time the player reaches it. {@code structure/Blueprint} stocks every one it places.
     */
    public interface Stocked {
        void stock();
    }

    /** A battery that fills from any mod and hands nothing back (extraction would let a cable drain one machine into the next). */
    public static class Battery extends EnergyStorage {
        private Runnable changed = () -> {};

        public Battery(Spec spec) { super(spec.capacity(), spec.maxReceive(), 0); }

        public Battery onChange(Runnable changed) { this.changed = changed; return this; }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int got = super.receiveEnergy(toReceive, simulate);
            if (got > 0 && !simulate) changed.run();
            return got;
        }

        /** Takes {@code amount} RF if it is all there; false (and nothing taken) otherwise. */
        public boolean use(int amount) {
            if (energy < amount) return false;
            energy -= amount;
            if (amount > 0) changed.run();
            return true;
        }

        public void set(int value) { energy = Math.clamp(value, 0, capacity); changed.run(); }

        public void save(CompoundTag tag) { tag.putInt("Energy", energy); }

        public void load(CompoundTag tag) {
            if (tag.contains("Energy", Tag.TAG_INT)) energy = Math.clamp(tag.getInt("Energy"), 0, capacity);
        }
    }

    /** Whether {@code cell} can pay a job's Corona. */
    public static boolean canPay(ItemStack cell, Spec spec) {
        return CoronaCellItem.charge(cell) >= spec.corona();
    }

    /** Pays a job's Corona from {@code cell}: true if it was there. */
    public static boolean pay(ItemStack cell, Spec spec) {
        return CoronaCellItem.spend(cell, spec.corona());
    }

    /** The idle reasons in the order a menu's data slot carries them (0 is "working or nothing to do"). */
    private static final String[] REASONS = {null, "no_cell", "cell_spent", "no_power", "useless"};

    /** A reason as a menu data slot carries it. */
    public static int code(String reason) {
        for (int i = 1; i < REASONS.length; i++) if (REASONS[i].equals(reason)) return i;
        return 0;
    }

    /** A data slot's code back to its reason, or null. */
    public static String reason(int code) { return code > 0 && code < REASONS.length ? REASONS[code] : null; }

    /** Why a machine stands idle, for its screen and Jade: null when it can work. */
    public static String waiting(ItemStack cell, Spec spec, int energy, int needEnergy) {
        if (spec.corona() > 0 && !CoronaCellItem.is(cell)) return "no_cell";
        if (!canPay(cell, spec)) return "cell_spent";
        if (energy < needEnergy) return "no_power";
        return null;
    }

}
