package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.Builds;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import com.jayptucker.heroesevolved.story.bunker.OdessaRuins;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where players live, so that nothing of ours is built in anybody's home or at their door (the user, December 27, 2026: "make sure any
 * towns or anything from 1.0 or 2.0 don't build into player homes or near them"). <b>Whatever picks ground to build on asks this</b>:
 * {@link #near} for one place, {@link #round} once for a search that looks at many. {@link PlayerBuilt} answers for one block; this for
 * a whole house, and it can be asked of land that isn't loaded.
 * <p>
 * A home is any of these, wherever it stands:
 * <ul>
 *   <li>walls somebody put up ({@link #WALLS} blocks or more) with a bed in them, or with a door and something to keep things in;</li>
 *   <li>outside a village, anything else somebody built of {@link #BUILD} blocks or more (in one, a wall round it isn't a home);</li>
 *   <li>a bed or a respawn anchor somebody wakes at;</li>
 *   <li>a build an admin has marked to fall ({@link Builds});</li>
 *   <li>in the old world, a bed or a furnace and a chest that neither the world nor this mod put there: a house from before
 *   {@link PlayerBuilt} was there to mark it. (Seen only where it is loaded.)</li>
 * </ul>
 * A home a village built for somebody ({@link Homes}) stays one of its houses: its neighbours still go up beside it, never in it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PlayerHomes extends SavedData {
    /** How far from a home anything a village or a town builds keeps, and whatever falls out of the sky; how far a whole place of its own does (a camp, a dungeon, a crash); and what is no bigger than a stall, which has to stand by a bell. */
    public static final int BESIDE = 24, FAR = 64, STEP = 6;
    /** How many whole blocks make walls, and a build. */
    static final int WALLS = 20, BUILD = 200;
    /** The same, for a home looked for in another world ({@code builds/OldHomes}). */
    public static final int LIVED_IN = WALLS;
    /** A part of one smaller than this in a chunk of its own is a fence or a lamp that belongs to it. */
    private static final int BIT = 4;
    /** How far round a bed, or an old house's things, its walls are taken to be. */
    private static final int ROOM = 6;
    private static final String NAME = HeroesEvolved.MOD_ID + "_player_homes";
    private static final Factory<PlayerHomes> FACTORY = new Factory<>(PlayerHomes::new, PlayerHomes::load);

    /** What players have built in each chunk, by world: kept apart from the chunks, so it is known of land nobody has loaded. */
    private final Map<ResourceKey<Level>, Long2LongOpenHashMap> built = new HashMap<>();
    /** Where everybody wakes, as they last had it. */
    private final Map<UUID, GlobalPos> beds = new HashMap<>();

    /** Chunks whose marks have changed since they were counted. */
    private static final Map<ResourceKey<Level>, LongOpenHashSet> STALE = new HashMap<>();
    /** How many of those are counted in a tick. */
    private static final int COUNTED = 8;

    static PlayerHomes get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME); }

    // ------------------------------------------------------------------ the question

    /** The homes in and round a stretch of land, gathered once. It never changes: any thread may ask it. */
    public record Near(List<BoundingBox> homes) {
        /** Whether any of them is within {@code r} blocks of {@code ground}, up and down too. */
        public boolean within(BoundingBox ground, int r) {
            if (homes.isEmpty()) return false;
            BoundingBox wide = ground.inflatedBy(r);
            for (BoundingBox home : homes) if (home.intersects(wide)) return true;
            return false;
        }
        public boolean within(BlockPos at, int r) { return within(new BoundingBox(at), r); }
        /** The same, whatever its height. */
        public boolean beside(int x0, int z0, int x1, int z1, int r) {
            for (BoundingBox home : homes) if (home.intersects(x0 - r, z0 - r, x1 + r, z1 + r)) return true;
            return false;
        }
    }

    /** Whether somebody's home is within {@code r} blocks of {@code ground}, whatever its height. */
    public static boolean near(ServerLevel level, BoundingBox ground, int r) { return round(level, ground, r).beside(ground.minX(), ground.minZ(), ground.maxX(), ground.maxZ(), r); }

    /** Every home within {@code r} blocks of {@code land}, whatever its height. */
    public static Near round(ServerLevel level, BoundingBox land, int r) {
        PlayerHomes data = get(level.getServer());
        BoundingBox wide = land.inflatedBy(r);
        List<BoundingBox> given = given(level);
        data.count(level, wide, given);
        List<BoundingBox> homes = new ArrayList<>();
        data.marked(level, wide, homes);
        data.woken(level, wide, given, homes);
        for (Builds.Build b : Builds.get(level.getServer()).all()) if (b.dimension.equals(level.dimension()) && !b.imported()) homes.add(BoundingBox.fromCorners(b.min, b.max));
        if (level.dimension() == Level.OVERWORLD) old(level, wide, homes);
        homes.removeIf(h -> !h.intersects(wide.minX(), wide.minZ(), wide.maxX(), wide.maxZ()));
        return new Near(List.copyOf(homes));
    }

    // ------------------------------------------------------------------ what is marked

    /** What players have built in one chunk, in one number: how many whole blocks, what there is to live with, and the box round it. */
    private record Part(int blocks, boolean bed, boolean door, boolean store, int x0, int y0, int z0, int x1, int y1, int z1) {
        long pack() {
            return Math.min(blocks, 1023) | (bed ? 1L : 0) << 10 | (door ? 1L : 0) << 11 | (store ? 1L : 0) << 12 | (long) x0 << 13 | (long) z0 << 17 | (long) x1 << 21 | (long) z1 << 25
                    | (long) (y0 + 2048 & 4095) << 29 | (long) (y1 + 2048 & 4095) << 41;
        }
        static Part of(long p) {
            return new Part((int) p & 1023, (p >> 10 & 1) == 1, (p >> 11 & 1) == 1, (p >> 12 & 1) == 1, (int) (p >> 13) & 15, ((int) (p >> 29) & 4095) - 2048, (int) (p >> 17) & 15,
                    (int) (p >> 21) & 15, ((int) (p >> 41) & 4095) - 2048, (int) (p >> 25) & 15);
        }
        BoundingBox box(long chunk) {
            int x = ChunkPos.getX(chunk) << 4, z = ChunkPos.getZ(chunk) << 4;
            return new BoundingBox(x + x0, y0, z + z0, x + x1, y1, z + z1);
        }
    }

    private static boolean keeps(BlockState s) {
        var b = s.getBlock();
        return b instanceof ChestBlock || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock || b instanceof AbstractFurnaceBlock || b instanceof CraftingTableBlock;
    }

    /** Counts what stands of what players put down in {@code chunk}, but for the homes villages gave them: 0 if there is nothing. */
    private static long part(LevelChunk chunk, List<BoundingBox> given) {
        int[] n = {0, 15, Integer.MAX_VALUE, 15, 0, Integer.MIN_VALUE, 0};
        boolean[] has = new boolean[3];
        PlayerBuilt.each(chunk, cell -> {
            BlockPos at = BlockPos.of(cell);
            BlockState s = chunk.getBlockState(at);
            boolean bed = s.getBlock() instanceof BedBlock, door = s.getBlock() instanceof DoorBlock, store = keeps(s);
            // (Not crops, torches, rails or a sapling: nobody lives in those.)
            if (!bed && !door && !store && !s.isSolid()) return;
            for (BoundingBox home : given) if (home.isInside(at)) return;
            has[0] |= bed; has[1] |= door; has[2] |= store;
            n[0]++;
            int x = at.getX() & 15, y = at.getY(), z = at.getZ() & 15;
            n[1] = Math.min(n[1], x); n[2] = Math.min(n[2], y); n[3] = Math.min(n[3], z);
            n[4] = Math.max(n[4], x); n[5] = Math.max(n[5], y); n[6] = Math.max(n[6], z);
        });
        return n[0] == 0 ? 0 : new Part(n[0], has[0], has[1], has[2], n[1], n[2], n[3], n[4], n[5], n[6]).pack();
    }

    /** Something a player put down in {@code chunk} came or went ({@link PlayerBuilt}): it is counted again soon. */
    static void changed(Level level, ChunkPos chunk) {
        if (level instanceof ServerLevel) STALE.computeIfAbsent(level.dimension(), d -> new LongOpenHashSet()).add(chunk.toLong());
    }

    private void count(ServerLevel level, LevelChunk chunk, List<BoundingBox> given) {
        long part = part(chunk, given), at = chunk.getPos().toLong();
        Long2LongOpenHashMap world = built.computeIfAbsent(level.dimension(), d -> new Long2LongOpenHashMap());
        if ((part == 0 ? world.remove(at) : world.put(at, part)) != part) setDirty();
    }
    /** Counts what is stale in {@code land}, so an answer is never about yesterday's houses. */
    private void count(ServerLevel level, BoundingBox land, List<BoundingBox> given) {
        LongOpenHashSet stale = STALE.get(level.dimension());
        if (stale == null || stale.isEmpty()) return;
        for (long c : stale.toLongArray()) {
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            // (A house at the edge of it may go on into the next chunk.)
            if (x < (land.minX() >> 4) - 1 || x > (land.maxX() >> 4) + 1 || z < (land.minZ() >> 4) - 1 || z > (land.maxZ() >> 4) + 1) continue;
            stale.remove(c);
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk != null) count(level, chunk, given);
        }
    }

    private void marked(ServerLevel level, BoundingBox land, List<BoundingBox> homes) {
        Long2LongOpenHashMap world = built.get(level.dimension());
        if (world == null || world.isEmpty()) return;
        int x0 = land.minX() >> 4, x1 = land.maxX() >> 4, z0 = land.minZ() >> 4, z1 = land.maxZ() >> 4;
        // (Whichever is less: every chunk of the land, or every chunk anybody has built in.)
        if ((x1 - x0 + 1L) * (z1 - z0 + 1L) > world.size()) {
            for (long c : world.keySet().toLongArray()) if (ChunkPos.getX(c) >= x0 && ChunkPos.getX(c) <= x1 && ChunkPos.getZ(c) >= z0 && ChunkPos.getZ(c) <= z1) home(level, world, c, homes);
        } else for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) home(level, world, ChunkPos.asLong(x, z), homes);
    }

    /** What stands in {@code chunk}, if it is a home or a piece of one: what stands in the chunks round it tells, for a house seldom keeps to one. */
    private static void home(ServerLevel level, Long2LongOpenHashMap world, long chunk, List<BoundingBox> homes) {
        long packed = world.get(chunk);
        if (packed == 0) return;
        Part here = Part.of(packed);
        if (here.blocks < BIT && !here.bed) return;
        int blocks = 0;
        boolean bed = false, door = false, store = false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            long by = world.get(ChunkPos.asLong(ChunkPos.getX(chunk) + dx, ChunkPos.getZ(chunk) + dz));
            if (by == 0) continue;
            Part p = Part.of(by);
            blocks += p.blocks;
            bed |= p.bed; door |= p.door; store |= p.store;
        }
        BoundingBox box = here.box(chunk);
        if (blocks >= WALLS && (bed || door && store) || blocks >= BUILD && !Villages.hasBell(level, box.getCenter())) homes.add(box);
    }

    // ------------------------------------------------------------------ where people wake

    private void woken(ServerLevel level, BoundingBox land, List<BoundingBox> given, List<BoundingBox> homes) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) wakes(p);
        for (GlobalPos bed : beds.values()) {
            BlockPos at = bed.pos();
            if (bed.dimension() != level.dimension() || !land.intersects(at.getX() - ROOM, at.getZ() - ROOM, at.getX() + ROOM, at.getZ() + ROOM)) continue;
            if (given.stream().anyMatch(h -> h.isInside(at))) continue;
            // (A night in a villager's bed, in Peter's barn or in a ruin makes it nobody's home.)
            boolean theirs;
            if (level.hasChunkAt(at)) {
                var b = level.getBlockState(at).getBlock();
                theirs = (b instanceof BedBlock || b instanceof RespawnAnchorBlock) && (PlayerBuilt.is(level, at) || level.dimension() == Level.OVERWORLD && !ours(level, at));
            } else theirs = level.dimension() == Level.OVERWORLD && !Villages.hasBell(level, at) && !underSpawn(level, at);
            if (theirs) homes.add(new BoundingBox(at).inflatedBy(ROOM));
        }
    }
    /** Keeps where {@code p} wakes: not where a story or a command has put it. */
    private void wakes(ServerPlayer p) {
        GlobalPos at = p.getRespawnPosition() == null || p.isRespawnForced() ? null : GlobalPos.of(p.getRespawnDimension(), p.getRespawnPosition());
        if (java.util.Objects.equals(at, at == null ? beds.remove(p.getUUID()) : beds.put(p.getUUID(), at))) return;
        setDirty();
    }

    // ------------------------------------------------------------------ houses from before anything was marked

    private static void old(ServerLevel level, BoundingBox land, List<BoundingBox> homes) {
        List<BlockPos> beds = new ArrayList<>(), fires = new ArrayList<>(), chests = new ArrayList<>();
        for (int x = land.minX() >> 4; x <= land.maxX() >> 4; x++) for (int z = land.minZ() >> 4; z <= land.maxZ() >> 4; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
                var b = e.getValue().getBlockState().getBlock();
                List<BlockPos> to = b instanceof BedBlock ? beds : b instanceof AbstractFurnaceBlock ? fires
                        : (b instanceof ChestBlock || b instanceof BarrelBlock) && !(e.getValue() instanceof RandomizableContainerBlockEntity box && box.getLootTable() != null) ? chests : null;
                if (to != null && !PlayerBuilt.is(level, e.getKey())) to.add(e.getKey());
            }
        }
        if (beds.isEmpty() && fires.isEmpty()) return;
        for (BlockPos bed : beds) if (!ours(level, bed)) homes.add(new BoundingBox(bed).inflatedBy(ROOM));
        for (BlockPos fire : fires) if (chests.stream().anyMatch(c -> c.closerThan(fire, 2 * ROOM) && !ours(level, c)) && !ours(level, fire)) homes.add(new BoundingBox(fire).inflatedBy(ROOM));
    }

    /** Whether what stands at {@code at}, in a loaded chunk of the old world, came with the world or was built by this mod. */
    private static boolean ours(ServerLevel level, BlockPos at) {
        if (underSpawn(level, at) || Camp.at(level, at) != null) return true;
        for (var start : level.structureManager().startsForStructure(new ChunkPos(at), s -> true))
            if (start.isValid() && start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().inflatedBy(2).isInside(at))) return true;
        VillageMemory.Village v = VillageMemory.near(level, at);
        return v != null && v.homes.stream().map(h -> box(level, h)).anyMatch(b -> b != null && b.inflatedBy(2).isInside(at));
    }

    /** Whether {@code at} is in the bunker or among Odessa's ruins over it. */
    private static boolean underSpawn(ServerLevel level, BlockPos at) {
        BunkerData bunker = BunkerData.get(level.getServer());
        return bunker.built && (com.jayptucker.heroesevolved.story.bunker.BunkerBuilder.inside(bunker, at) || OdessaRuins.get(level).covers(at));
    }

    // ------------------------------------------------------------------ homes villages have given away

    /** The boxes of all of them in {@code level}. */
    private static List<BoundingBox> given(ServerLevel level) {
        List<BoundingBox> out = new ArrayList<>();
        for (VillageMemory.Village v : VillageMemory.all(level)) for (Homes.Owned o : v.owned.values()) if (box(level, o.home()) instanceof BoundingBox b) out.add(b);
        return out;
    }
    private static BoundingBox box(ServerLevel level, Projects.Home home) {
        return level.getStructureManager().get(home.template()).map(t -> t.getBoundingBox(new StructurePlaceSettings().setRotation(home.rotation()), home.origin())).orElse(null);
    }

    // ------------------------------------------------------------------ keeping it

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 200 == 7) { PlayerHomes data = get(server); for (ServerPlayer p : server.getPlayerList().getPlayers()) data.wakes(p); }
        int left = COUNTED;
        for (ServerLevel level : server.getAllLevels()) {
            LongOpenHashSet stale = STALE.get(level.dimension());
            if (stale == null || stale.isEmpty()) continue;
            List<BoundingBox> given = given(level);
            LongArrayList now = new LongArrayList();
            for (var it = stale.iterator(); it.hasNext() && left > 0; left--) { now.add(it.nextLong()); it.remove(); }
            for (long c : now) if (level.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c)) instanceof LevelChunk chunk) get(server).count(level, chunk, given);
            if (left <= 0) return;
        }
    }

    /** Builds from before this was kept are counted as their chunks come up. */
    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk && PlayerBuilt.touched(chunk) && !get(level.getServer()).knows(level, chunk.getPos())) changed(level, chunk.getPos());
    }
    boolean knows(ServerLevel level, ChunkPos chunk) {
        Long2LongOpenHashMap world = built.get(level.dimension());
        return world != null && world.containsKey(chunk.toLong());
    }

    /** What is still to be counted is counted before it goes out of sight. */
    @SubscribeEvent
    public static void unloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        LongOpenHashSet stale = STALE.get(level.dimension());
        if (stale != null && stale.remove(chunk.getPos().toLong())) get(level.getServer()).count(level, chunk, given(level));
    }
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            LongOpenHashSet stale = STALE.remove(level.dimension());
            if (stale == null) continue;
            List<BoundingBox> given = given(level);
            for (long c : stale.toLongArray()) if (level.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c)) instanceof LevelChunk chunk) get(event.getServer()).count(level, chunk, given);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STALE.clear(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag worlds = new CompoundTag();
        built.forEach((dimension, chunks) -> {
            long[] all = new long[chunks.size() * 2];
            int i = 0;
            for (Long2LongMap.Entry e : chunks.long2LongEntrySet()) { all[i++] = e.getLongKey(); all[i++] = e.getLongValue(); }
            if (all.length > 0) worlds.putLongArray(dimension.location().toString(), all);
        });
        tag.put("built", worlds);
        ListTag list = new ListTag();
        beds.forEach((id, bed) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("dimension", bed.dimension().location().toString());
            t.putLong("at", bed.pos().asLong());
            list.add(t);
        });
        tag.put("beds", list);
        return tag;
    }

    static PlayerHomes load(CompoundTag tag, HolderLookup.Provider registries) {
        PlayerHomes out = new PlayerHomes();
        CompoundTag worlds = tag.getCompound("built");
        for (String name : worlds.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id == null) continue;
            long[] all = worlds.getLongArray(name);
            Long2LongOpenHashMap chunks = new Long2LongOpenHashMap(all.length / 2);
            for (int i = 0; i + 1 < all.length; i += 2) chunks.put(all[i], all[i + 1]);
            out.built.put(ResourceKey.create(Registries.DIMENSION, id), chunks);
        }
        for (Tag raw : tag.getList("beds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation id = ResourceLocation.tryParse(t.getString("dimension"));
            if (id != null) out.beds.put(t.getUUID("id"), GlobalPos.of(ResourceKey.create(Registries.DIMENSION, id), BlockPos.of(t.getLong("at"))));
        }
        return out;
    }
}
