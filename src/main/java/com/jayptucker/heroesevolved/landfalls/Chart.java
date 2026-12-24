package com.jayptucker.heroesevolved.landfalls;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The Navigator's wall in the Halcyon Drift (docs/relics-and-dungeons.md, "The chart room") as it stands now: the country round
 * everyone's landing, who came down where, and what she has pinned up beside them. The server works it out ({@link Landfalls});
 * the board ({@link ChartBlockEntity}) carries it to the clients, which paint it ({@code client/landfalls/ChartPainter}).
 *
 * @param midX  the block the middle of the sheet is over, and {@code midZ}
 * @param scale blocks to one of the sheet's own pixels ({@link ChartLayout#W} by {@link ChartLayout#H} of them)
 * @param land  what the country is ({@link Land}), {@link ChartLayout#COLS} by {@link ChartLayout#ROWS}, or empty until it has been asked
 * @param town  the first town's white dome, {@code ship} the ship herself, {@code noon} Noonday, {@code field} where Peter came down;
 *              each null where this world has none
 * @param lily  whether there is a Lily to have asked
 */
public record Chart(int midX, int midZ, int scale, byte[] land, List<Fallen> fallen, @Nullable BlockPos town, @Nullable BlockPos ship,
                    @Nullable BlockPos noon, @Nullable BlockPos field, boolean lily) {
    public static final Chart BLANK = new Chart(0, 0, 8, new byte[0], List.of(), null, null, null, null, false);
    /** As many as one sheet names. The book names everybody. */
    public static final int MOST = 24;

    /** What a square of the country is drawn as. */
    public enum Land { DEEP, SEA, SHORE, PLAIN, WOOD, DRY, SNOW, HIGH, MARSH }

    /** What is written across somebody's photograph. */
    public enum Note {
        NONE,
        /** They carry the shards of Hiro's sword, and one is missing. */
        STEEL,
        /** One of the two who must not stand together. */
        APART,
        /** Nobody has seen what they can do yet. */
        WHAT
    }

    /** Somebody who came down: their number in the book, their name and skin ("" while nobody has seen it), and where they struck. */
    public record Fallen(UUID id, int number, String name, String skin, int x, int z, Note note) {}

    public Chart {
        fallen = List.copyOf(fallen);
    }

    public Land land(int col, int row) {
        if (land.length != ChartLayout.COLS * ChartLayout.ROWS) return Land.PLAIN;
        int i = Math.clamp(row, 0, ChartLayout.ROWS - 1) * ChartLayout.COLS + Math.clamp(col, 0, ChartLayout.COLS - 1);
        return Land.values()[Math.clamp(land[i], 0, Land.values().length - 1)];
    }
    /** Where a block lies on the sheet, in its own pixels. */
    public float px(double x) { return (float) (ChartLayout.W / 2.0 + (x - midX) / scale); }
    public float pz(double z) { return (float) (ChartLayout.H / 2.0 + (z - midZ) / scale); }

    // ------------------------------------------------------------------ to the clients and back

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("x", midX);
        t.putInt("z", midZ);
        t.putInt("scale", scale);
        t.putByteArray("land", land);
        t.putBoolean("lily", lily);
        put(t, "town", town);
        put(t, "ship", ship);
        put(t, "noon", noon);
        put(t, "field", field);
        ListTag list = new ListTag();
        for (Fallen f : fallen) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", f.id);
            e.putInt("n", f.number);
            e.putString("name", f.name);
            e.putString("skin", f.skin);
            e.putInt("x", f.x);
            e.putInt("z", f.z);
            e.putByte("note", (byte) f.note.ordinal());
            list.add(e);
        }
        t.put("fallen", list);
        return t;
    }
    public static Chart load(CompoundTag t) {
        List<Fallen> fallen = new ArrayList<>();
        for (Tag raw : t.getList("fallen", Tag.TAG_COMPOUND))
            if (raw instanceof CompoundTag e && e.hasUUID("id"))
                fallen.add(new Fallen(e.getUUID("id"), e.getInt("n"), e.getString("name"), e.getString("skin"), e.getInt("x"), e.getInt("z"),
                        Note.values()[Math.clamp(e.getByte("note"), 0, Note.values().length - 1)]));
        return new Chart(t.getInt("x"), t.getInt("z"), Math.max(1, t.getInt("scale")), t.getByteArray("land"), fallen,
                at(t, "town"), at(t, "ship"), at(t, "noon"), at(t, "field"), t.getBoolean("lily"));
    }
    private static void put(CompoundTag t, String key, @Nullable BlockPos at) { if (at != null) t.putLong(key, at.asLong()); }
    private static @Nullable BlockPos at(CompoundTag t, String key) { return t.contains(key) ? BlockPos.of(t.getLong(key)) : null; }

    /** (A record compares its array by which array it is.) */
    @Override public boolean equals(Object o) {
        return o instanceof Chart c && midX == c.midX && midZ == c.midZ && scale == c.scale && lily == c.lily && Arrays.equals(land, c.land) && fallen.equals(c.fallen)
                && java.util.Objects.equals(town, c.town) && java.util.Objects.equals(ship, c.ship) && java.util.Objects.equals(noon, c.noon) && java.util.Objects.equals(field, c.field);
    }
    @Override public int hashCode() { return java.util.Objects.hash(midX, midZ, scale, lily, fallen, town, ship, noon, field) * 31 + Arrays.hashCode(land); }
}
