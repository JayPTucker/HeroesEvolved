package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Something of Guynorman's that stands in the world for a while: a blow that hangs where it landed, a piece of the yard, a blade in the
 * ground. {@link GuyFight} makes and ends them, and his entity carries the lot to every screen ({@link GuyEntity#things}), so
 * whoever walks in late sees what is hanging over them. All times are the world's own ticks; 0 is not yet.
 *
 * @param at    where it is
 * @param yaw   which way he stood
 * @param born  when it began to show
 * @param lands when it lands (or closes, or stops)
 * @param again when it lands again
 * @param over  when it was undone
 * @param seed  which one of its kind it is, or what has become of its parts
 * @param spots what else it needs to know of the ground
 */
public record GuyThing(Kind kind, int id, Vec3 at, float yaw, long born, long lands, long again, long over, int seed, List<Vec3> spots) {
    public enum Kind {
        /** A slam's place, and his fist hanging over it until it lands again. */
        BLOW,
        /** The sweep's cut, standing round him. */
        SWEEP,
        /** A piece of the yard: {@code spots} is where it came up. */
        SLAB,
        /** Four blades round {@code at}: {@code seed} has a bit for each that is down, {@code again} is when the last one went. */
        RODS,
        /** The cold, row by row: {@code spots} are the rows. */
        FROST,
        /** A patch of the floor that stops. */
        PATCH,
        /** A fist thrown from {@code spots}. */
        FIST,
        /** Somebody who can't move: {@code seed} is their entity's number times four, and what has them. */
        HELD;
        private static final Kind[] ALL = values();
    }

    public GuyThing at(Vec3 to) { return new GuyThing(kind, id, to, yaw, born, lands, again, over, seed, spots); }
    public GuyThing lands(long tick) { return new GuyThing(kind, id, at, yaw, born, tick, again, over, seed, spots); }
    public GuyThing again(long tick) { return new GuyThing(kind, id, at, yaw, born, lands, tick, over, seed, spots); }
    public GuyThing over(long tick) { return new GuyThing(kind, id, at, yaw, born, lands, again, tick, seed, spots); }
    public GuyThing seed(int now) { return new GuyThing(kind, id, at, yaw, born, lands, again, over, now, spots); }
    /** All of it {@code ticks} later: time stood still where he is. */
    GuyThing later(int ticks) { return new GuyThing(kind, id, at, yaw, born + ticks, lands == 0 ? 0 : lands + ticks, again == 0 ? 0 : again + ticks, over == 0 ? 0 : over + ticks, seed, spots); }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putByte("kind", (byte) kind.ordinal());
        t.putInt("id", id);
        t.put("at", place(at));
        t.putFloat("yaw", yaw);
        t.putLongArray("times", new long[] {born, lands, again, over});
        t.putInt("seed", seed);
        ListTag all = new ListTag();
        for (Vec3 spot : spots) all.add(place(spot));
        if (!all.isEmpty()) t.put("spots", all);
        return t;
    }
    private static CompoundTag place(Vec3 at) {
        CompoundTag t = new CompoundTag();
        t.putDouble("x", at.x);
        t.putDouble("y", at.y);
        t.putDouble("z", at.z);
        return t;
    }
    private static Vec3 place(CompoundTag t) { return new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")); }

    static CompoundTag save(List<GuyThing> things) {
        CompoundTag t = new CompoundTag();
        ListTag all = new ListTag();
        for (GuyThing thing : things) all.add(thing.save());
        t.put("things", all);
        return t;
    }
    static List<GuyThing> load(CompoundTag tag) {
        List<GuyThing> out = new ArrayList<>();
        for (Tag each : tag.getList("things", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            long[] times = t.getLongArray("times");
            int kind = t.getByte("kind");
            if (times.length < 4 || kind < 0 || kind >= Kind.ALL.length) continue;
            List<Vec3> spots = new ArrayList<>();
            for (Tag spot : t.getList("spots", Tag.TAG_COMPOUND)) spots.add(place((CompoundTag) spot));
            out.add(new GuyThing(Kind.ALL[kind], t.getInt("id"), place(t.getCompound("at")), t.getFloat("yaw"), times[0], times[1], times[2], times[3], t.getInt("seed"), List.copyOf(spots)));
        }
        return List.copyOf(out);
    }
}
