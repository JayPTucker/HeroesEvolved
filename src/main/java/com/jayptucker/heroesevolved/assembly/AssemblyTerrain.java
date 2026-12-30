package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.BlockTags;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import java.util.*;

/**
 * Per-dimension durable leases. Only air is replaced, or the grass and flowers a plate is stood in, which are there again when it's gone.
 */
public final class AssemblyTerrain extends SavedData {
    public static final int MAX_CELLS = 2048, OWNER_LIMIT = 256, CLEANUP_BUDGET = 96;
    public record Cell(BlockPos pos, UUID owner, long until, BlockState was) {}
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private final Map<BlockPos, Cell> cells = new LinkedHashMap<>();
    private final ArrayDeque<BlockPos> inspection = new ArrayDeque<>();
    private final Map<UUID, Integer> ownerCounts = new HashMap<>();
    public static AssemblyTerrain get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(AssemblyTerrain::new, AssemblyTerrain::load), "heroesevolved_assembly_leases");
    }
    public static AssemblyTerrain load(CompoundTag tag, HolderLookup.Provider registries) {
        AssemblyTerrain data = new AssemblyTerrain();
        for (Tag value : tag.getList("cells", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            if (!entry.hasUUID("owner") || data.cells.size() >= MAX_CELLS) continue;
            BlockPos pos = BlockPos.of(entry.getLong("pos"));
            UUID owner = entry.getUUID("owner");
            if (data.cells.putIfAbsent(pos, new Cell(pos, owner, entry.getLong("until"), entry.contains("was") ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), entry.getCompound("was")) : AIR)) == null)
                data.ownerCounts.merge(owner, 1, Integer::sum);
        }
        data.inspection.addAll(data.cells.keySet());
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Cell cell : cells.values()) {
            CompoundTag entry = new CompoundTag(); entry.putLong("pos", cell.pos.asLong());
            entry.putUUID("owner", cell.owner); entry.putLong("until", cell.until);
            if (!cell.was.isAir()) entry.put("was", NbtUtils.writeBlockState(cell.was));
            list.add(entry);
        }
        tag.put("cells", list); return tag;
    }
    public boolean valid(ServerLevel level, BlockPos pos) {
        Cell cell = cells.get(pos);
        return cell != null && cell.until > level.getGameTime();
    }
    public boolean owned(ServerLevel level, BlockPos pos, UUID owner) {
        Cell cell = cells.get(pos);
        return cell != null && cell.owner.equals(owner) && valid(level, pos)
                && level.hasChunkAt(pos) && level.getBlockState(pos).is(AssemblyBlocks.MATTER.get());
    }
    public List<BlockPos> owned(ServerPlayer player) {
        return cells.values().stream().filter(c -> c.owner.equals(player.getUUID()))
                .map(Cell::pos).filter(p -> owned(player.serverLevel(), p, player.getUUID())).toList();
    }
    public int count(UUID owner) { return ownerCounts.getOrDefault(owner, 0); }
    public boolean available(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        return cells.size() < MAX_CELLS && count(player.getUUID()) < OWNER_LIMIT && level.hasChunkAt(pos)
                && !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
                && stands(level.getBlockState(pos), level, pos) && level.getBlockEntity(pos) == null
                && level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(pos), e -> !e.isSpectator() && e.isAlive()).isEmpty();
    }
    /** Nothing there, or something so small a plate can stand in it. */
    private static boolean stands(BlockState s, ServerLevel level, BlockPos pos) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty() && !(s.getBlock() instanceof DoublePlantBlock) && s.getCollisionShape(level, pos).isEmpty() && !s.is(BlockTags.FIRE);
    }
    /** What was there is there again, if it can be. */
    private static void clear(ServerLevel level, Cell cell) {
        if (cell.was.isAir() || !cell.was.canSurvive(level, cell.pos)) level.removeBlock(cell.pos, false); else level.setBlock(cell.pos, cell.was, 3);
    }
    /** It's good till then after all. */
    public void keep(BlockPos pos, long until) { Cell c = cells.get(pos); if (c != null && c.until < until) { cells.put(pos, new Cell(pos, c.owner, until, c.was)); setDirty(); } }
    /**
     * Assembles one cell of matter drawn from the world (the power is paid for in stamina, never in the player's
     * blocks). Permission callbacks and claims still apply to every cell.
     */
    public boolean place(ServerPlayer player, BlockPos position, int duration) {
        BlockPos pos = position.immutable(); ServerLevel level = player.serverLevel();
        if (!available(player, pos)) return false;
        BlockState was = level.getBlockState(pos);
        if (!WorldMutationPolicy.place(player, level, pos, AssemblyBlocks.MATTER.get().defaultBlockState())) return false;
        Cell previous = cells.put(pos, new Cell(pos, player.getUUID(), level.getGameTime() + Math.max(1, duration), was));
        if (previous != null) ownerCounts.computeIfPresent(previous.owner, (id, count) -> count <= 1 ? null : count - 1);
        ownerCounts.merge(player.getUUID(), 1, Integer::sum);
        // Removing stale queue entries keeps repeated mine/rebuild use bounded too.
        inspection.remove(pos);
        inspection.addLast(pos); setDirty(); return true;
    }
    public boolean remove(ServerLevel level, BlockPos pos, UUID owner) {
        Cell cell = cells.get(pos);
        if (cell == null || !cell.owner.equals(owner) || !level.hasChunkAt(pos)) return false;
        cells.remove(pos); inspection.remove(pos);
        ownerCounts.computeIfPresent(cell.owner, (id, count) -> count <= 1 ? null : count - 1); setDirty();
        if (level.getBlockState(pos).is(AssemblyBlocks.MATTER.get())) clear(level, cell);
        return true;
    }
    public void tick(ServerLevel level) {
        int checks = Math.min(CLEANUP_BUDGET, inspection.size());
        while (checks-- > 0) {
            BlockPos pos = inspection.removeFirst(); Cell cell = cells.get(pos);
            if (cell == null) continue;
            boolean loaded = level.hasChunkAt(pos);
            if (!loaded && cell.until > level.getGameTime()) { inspection.addLast(pos); continue; }
            boolean construct = loaded && level.getBlockState(pos).is(AssemblyBlocks.MATTER.get());
            if (!construct || cell.until <= level.getGameTime()) {
                cells.remove(pos); ownerCounts.computeIfPresent(cell.owner, (id, count) -> count <= 1 ? null : count - 1);
                setDirty();
                // A cell that ran its time out sends its Matter home; one someone else knocked out is lost.
                if (construct) { clear(level, cell); Builds.expired(cell.owner, pos); }
            } else inspection.addLast(pos);
        }
    }
    public void clearOwner(ServerPlayer player) {
        clearOwner(player.serverLevel(), player.getUUID());
    }
    public void clearOwner(ServerLevel level, UUID owner) {
        for (Cell cell : List.copyOf(cells.values())) if (cell.owner.equals(owner)) {
            // Orphan validation on chunk load means cancelled unloaded cells need no live reservation.
            if (level.hasChunkAt(cell.pos)) remove(level, cell.pos, owner);
            else {
                cells.remove(cell.pos); inspection.remove(cell.pos);
                ownerCounts.computeIfPresent(cell.owner, (id, count) -> count <= 1 ? null : count - 1); setDirty();
            }
        }
    }
    /** Palette filtering skips every ordinary section; only sections containing our block are scanned. */
    public static void recoverChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk) {
        var sections = chunk.getSections();
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            var section = sections[sectionIndex];
            if (!section.maybeHas(state -> state.is(AssemblyBlocks.MATTER.get()))) continue;
            int yBase = chunk.getSectionYFromSectionIndex(sectionIndex) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (section.getBlockState(x, y, z).is(AssemblyBlocks.MATTER.get()))
                    level.scheduleTick(new BlockPos(chunk.getPos().getMinBlockX() + x, yBase + y,
                            chunk.getPos().getMinBlockZ() + z), AssemblyBlocks.MATTER.get(), 1);
        }
    }
}
