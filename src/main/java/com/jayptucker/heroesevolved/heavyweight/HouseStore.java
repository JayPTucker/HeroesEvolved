package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Homes that are in somebody's arms (The Whole House), written with the world so a crash while one is carried puts it back
 * where it stood, with everything in it; and where beds that were moved went, for whoever sleeps in one and was away.
 */
public final class HouseStore extends SavedData {
    private static final String NAME = HeroesEvolved.MOD_ID + "_heavyweight_houses";

    /** One block of it: where, from its lowest corner, and what it holds. */
    public record Cell(BlockPos at, BlockState state, CompoundTag tag) {}
    /** {@code corner}: where its lowest corner stood. {@code ground}: how many of its layers were under the ground. {@code bodies}: what stood or hung in it. */
    record House(UUID id, BlockPos corner, BlockPos size, int ground, List<Cell> cells, List<CompoundTag> bodies) {}

    final Map<UUID, House> houses = new HashMap<>();
    /** A bed's old place, and its new one. */
    final Map<Long, Long> beds = new HashMap<>();

    static HouseStore get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(new Factory<>(HouseStore::new, HouseStore::load), NAME); }

    private static HouseStore load(CompoundTag tag, HolderLookup.Provider registries) {
        HouseStore out = new HouseStore();
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag t : tag.getList("houses", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            List<BlockState> palette = new ArrayList<>();
            for (Tag s : one.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) s));
            int[] packed = one.getIntArray("cells");
            Map<Integer, CompoundTag> holds = new HashMap<>();
            for (Tag s : one.getList("holds", Tag.TAG_COMPOUND)) holds.put(((CompoundTag) s).getInt("cell"), ((CompoundTag) s).getCompound("tag"));
            List<Cell> cells = new ArrayList<>();
            for (int i = 0; i + 1 < packed.length; i += 2) if (packed[i + 1] < palette.size()) cells.add(new Cell(unpack(packed[i]), palette.get(packed[i + 1]), holds.get(i / 2)));
            List<CompoundTag> bodies = new ArrayList<>();
            for (Tag s : one.getList("bodies", Tag.TAG_COMPOUND)) bodies.add((CompoundTag) s);
            House h = new House(one.getUUID("id"), BlockPos.of(one.getLong("corner")), BlockPos.of(one.getLong("size")), one.getInt("ground"), cells, bodies);
            out.houses.put(h.id, h);
        }
        long[] beds = tag.getLongArray("beds");
        for (int i = 0; i + 1 < beds.length; i += 2) out.beds.put(beds[i], beds[i + 1]);
        return out;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (House h : houses.values()) {
            CompoundTag one = new CompoundTag();
            one.putUUID("id", h.id); one.putLong("corner", h.corner.asLong()); one.putLong("size", h.size.asLong()); one.putInt("ground", h.ground);
            Map<BlockState, Integer> palette = new HashMap<>();
            ListTag states = new ListTag(), holds = new ListTag();
            int[] packed = new int[h.cells.size() * 2];
            for (int i = 0; i < h.cells.size(); i++) {
                Cell c = h.cells.get(i);
                packed[i * 2] = pack(c.at);
                packed[i * 2 + 1] = palette.computeIfAbsent(c.state, s -> { states.add(NbtUtils.writeBlockState(s)); return states.size() - 1; });
                if (c.tag == null) continue;
                CompoundTag hold = new CompoundTag();
                hold.putInt("cell", i); hold.put("tag", c.tag);
                holds.add(hold);
            }
            ListTag bodies = new ListTag();
            bodies.addAll(h.bodies);
            one.put("palette", states); one.putIntArray("cells", packed); one.put("holds", holds); one.put("bodies", bodies);
            list.add(one);
        }
        tag.put("houses", list);
        long[] moved = new long[beds.size() * 2];
        int i = 0;
        for (Map.Entry<Long, Long> e : beds.entrySet()) { moved[i++] = e.getKey(); moved[i++] = e.getValue(); }
        tag.putLongArray("beds", moved);
        return tag;
    }

    /** A place inside a house, each way under 64. */
    public static int pack(BlockPos at) { return at.getX() << 12 | at.getY() << 6 | at.getZ(); }
    public static BlockPos unpack(int packed) { return new BlockPos(packed >> 12 & 63, packed >> 6 & 63, packed & 63); }
}
