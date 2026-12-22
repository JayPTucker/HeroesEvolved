package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * A Runner that stays: it thickens, sends down roots and grows a rail along each side, in real blocks, only into empty
 * places and only where its planter may build. It is remembered, so its planter can always pick it, and taking it apart
 * gives no wood. One at a time, two from Level 30.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LivingBridge {
    /** One of them: every block that grew, as it was put there. */
    static final class Bridge {
        final UUID owner; final ResourceKey<Level> level; final Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        Bridge(UUID owner, ResourceKey<Level> level) { this.owner = owner; this.level = level; }
    }
    /** Blocks on their way, a few a tick: put there, or taken away again. */
    private record Job(ServerPlayer p, Bridge bridge, Deque<Map.Entry<BlockPos, BlockState>> left, boolean grows) {}
    private static final List<Job> JOBS = new ArrayList<>();

    private LivingBridge() {}

    static void grow(ServerPlayer p, Runner.Stem stem) {
        ServerLevel level = p.serverLevel();
        Bridge bridge = new Bridge(p.getUUID(), level.dimension());
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        List<Vec3> path = GrowthGeometry.fine(stem.path, .5);
        BlockState floor = Blocks.OAK_WOOD.defaultBlockState(), rail = Blocks.OAK_FENCE.defaultBlockState(), leaf = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), root = Blocks.MANGROVE_ROOTS.defaultBlockState();
        for (int i = 0; i < path.size(); i++) {
            Vec3 at = path.get(i), way = path.get(Math.min(path.size() - 1, i + 1)).subtract(path.get(Math.max(0, i - 1))).multiply(1, 0, 1);
            Vec3 across = way.lengthSqr() < 1e-4 ? StyleHits.right(stem.dir) : StyleHits.right(way.normalize());
            for (int s = -1; s <= 1; s++) cells.putIfAbsent(BlockPos.containing(at.add(across.scale(s)).add(0, -.4, 0)), floor);
            if (i % 9 == 4) for (int d = 1; d <= 3; d++) cells.putIfAbsent(BlockPos.containing(at.add(across.scale(i % 2 * 2 - 1)).add(0, -.4 - d, 0)), root);
        }
        for (int i = 0; i < path.size(); i++) {
            Vec3 at = path.get(i), way = path.get(Math.min(path.size() - 1, i + 1)).subtract(path.get(Math.max(0, i - 1))).multiply(1, 0, 1);
            Vec3 across = way.lengthSqr() < 1e-4 ? StyleHits.right(stem.dir) : StyleHits.right(way.normalize());
            for (int s = -1; s <= 1; s += 2) {
                BlockPos side = BlockPos.containing(at.add(across.scale(s * 1.9)).add(0, -.4, 0));
                if (cells.get(side) == floor) continue;
                cells.putIfAbsent(side, floor);
                cells.putIfAbsent(side.above(), (side.getX() + side.getZ()) % 4 == 0 ? leaf : rail);
            }
        }
        // Only what hangs over nothing: the ground it runs along needs no bridge.
        Deque<Map.Entry<BlockPos, BlockState>> job = new ArrayDeque<>();
        for (var cell : cells.entrySet()) {
            BlockState was = level.getBlockState(cell.getKey());
            if (!was.isAir() && !was.canBeReplaced()) continue;
            if (cell.getValue() != root && !level.getBlockState(cell.getKey().below()).isAir() && level.getBlockState(cell.getKey().below()).isSolid() && !cells.containsKey(cell.getKey().below())) continue;
            if (!WorldMutationPolicy.mayAffect(p, level, cell.getKey())) continue;
            job.add(Map.entry(cell.getKey(), cell.getValue()));
        }
        if (job.size() < 8) { say(p, "overgrowth.heroesevolved.no_bridge"); return; }
        Data data = Data.get(level.getServer());
        List<Bridge> mine = data.bridges.stream().filter(b -> b.owner.equals(p.getUUID())).toList();
        int keep = NewPowers.level(p, NewPowers.OVERGROWTH) >= 30 ? 2 : 1;
        for (int i = 0; i <= mine.size() - keep; i++) pick(p, mine.get(i));
        data.bridges.add(bridge);
        JOBS.add(new Job(p, bridge, job, true));
        say(p, "overgrowth.heroesevolved.bridge");
        sound(p, p.position(), SoundEvents.WOOD_PLACE, 1.6F, .5F);
    }

    /** Whether what they look at is a bridge of theirs; if so it is picked. */
    static boolean pickLooked(ServerPlayer p) {
        Bridge b = looked(p);
        if (b != null) pick(p, b);
        return b != null;
    }
    static boolean looking(ServerPlayer p) { return looked(p) != null; }
    private static Bridge looked(ServerPlayer p) {
        List<Bridge> all = Data.get(p.getServer()).bridges;
        if (all.isEmpty() || !(p.pick(32, 1, false) instanceof net.minecraft.world.phys.BlockHitResult block)) return null;
        for (Bridge b : all) if (b.owner.equals(p.getUUID()) && b.level.equals(p.level().dimension()) && b.cells.containsKey(block.getBlockPos())) return b;
        return null;
    }
    private static void pick(ServerPlayer p, Bridge b) {
        Data data = Data.get(p.getServer());
        if (!data.bridges.remove(b)) return;
        data.setDirty();
        JOBS.removeIf(j -> j.bridge == b);
        List<Map.Entry<BlockPos, BlockState>> cells = new ArrayList<>(b.cells.entrySet());
        JOBS.add(new Job(p, b, new ArrayDeque<>(cells.reversed()), false));
    }

    static void tick(MinecraftServer server) {
        JOBS.removeIf(j -> {
            ServerLevel level = server.getLevel(j.bridge.level);
            if (level == null) return true;
            for (int n = 0; n < 4 && !j.left.isEmpty(); n++) {
                var cell = j.left.poll();
                BlockPos at = cell.getKey();
                if (!level.hasChunkAt(at)) continue;
                BlockState now = level.getBlockState(at);
                if (j.grows) {
                    if (j.p.serverLevel() != level || !now.isAir() && !now.canBeReplaced()) continue;
                    BlockState state = Block.updateFromNeighbourShapes(cell.getValue(), level, at);
                    if (!WorldMutationPolicy.place(j.p, level, at, state)) continue;
                    j.bridge.cells.put(at.immutable(), state);
                    if (n == 0) { show(j.p, Piece.OG_CHIPS, Vec3.atCenterOf(at), Vec3.atCenterOf(at).add(0, 1, 0), .7, null, 1); sound(j.p, Vec3.atCenterOf(at), SoundEvents.WOOD_PLACE, .7F, .8F); }
                } else if (now.is(cell.getValue().getBlock())) {
                    level.setBlock(at, now.getFluidState().createLegacyBlock(), 3);
                    if (n == 0) { level.levelEvent(2001, at, Block.getId(now)); }
                }
            }
            if (j.grows) Data.get(server).setDirty();
            return j.left.isEmpty();
        });
    }
    static void clear() { JOBS.clear(); }

    /** It is grown, not built: nobody gets wood out of it. */
    @SubscribeEvent public static void drops(BlockDropsEvent event) {
        for (Bridge b : Data.get(event.getLevel().getServer()).bridges) if (b.level.equals(event.getLevel().dimension()) && b.cells.containsKey(event.getPos())) { event.setCanceled(true); return; }
    }

    /** For the console: how many stand. */
    public static int count(MinecraftServer server) { return Data.get(server).bridges.size(); }

    static final class Data extends SavedData {
        final List<Bridge> bridges = new ArrayList<>();
        static Data get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Data::new, Data::load), "heroesevolved_living_bridges"); }
        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (Tag raw : tag.getList("bridges", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) raw;
                ResourceLocation level = ResourceLocation.tryParse(c.getString("level"));
                if (level == null || !c.hasUUID("owner")) continue;
                Bridge b = new Bridge(c.getUUID("owner"), ResourceKey.create(Registries.DIMENSION, level));
                long[] at = c.getLongArray("at");
                int[] state = c.getIntArray("state");
                for (int i = 0; i < Math.min(at.length, state.length); i++) b.cells.put(BlockPos.of(at[i]), KINDS.get(Math.clamp(state[i], 0, KINDS.size() - 1)));
                data.bridges.add(b);
            }
            return data;
        }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Bridge b : bridges) {
                CompoundTag c = new CompoundTag();
                c.putUUID("owner", b.owner);
                c.putString("level", b.level.location().toString());
                c.putLongArray("at", b.cells.keySet().stream().mapToLong(BlockPos::asLong).toArray());
                c.putIntArray("state", b.cells.values().stream().mapToInt(s -> Math.max(0, KINDS.stream().map(BlockState::getBlock).toList().indexOf(s.getBlock()))).toArray());
                list.add(c);
            }
            tag.put("bridges", list);
            return tag;
        }
        /** What it is made of; only the block matters when it is picked. */
        private static final List<BlockState> KINDS = List.of(Blocks.OAK_WOOD.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), Blocks.MANGROVE_ROOTS.defaultBlockState());
    }
}
