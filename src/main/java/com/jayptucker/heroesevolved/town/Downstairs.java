package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The rooms under Guynorman's lab (docs/agents/new-world.md, "The downstairs"), built with the first town and found only in
 * Chapter Two. Until then:
 * <ul>
 *   <li>it is sealed ground, as a dungeon is ({@link Sealed}): nothing breaks into it and nothing is placed in it;</li>
 *   <li>whoever gets inside some other way (a fold, a breach, a walk through the ground) is put back where they were;</li>
 *   <li><b>no player's game is told it is there</b>: the ground it stands in is sent to them as the earth and stone that
 *   would be there ({@link #sent}), so no map, no x-ray and no power that looks through walls can show it.</li>
 * </ul>
 * {@link FirstTown#found} ends all three.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Downstairs {
    /** Its drawing, on the lab's own grid. */
    public static final String DRAWING = "town/below/lab";
    /** What it is called among the sealed places. */
    public static final String NAME = "downstairs";
    /** How far under the lab's ground its floor is; the shaft to it comes up to the block under the map room's boards. */
    public static final int DEEP = 9;
    /** This much of the ground under the lab is earth, and what is under that is stone ({@code TownGround.lay}). */
    private static final int EARTH = 3;

    /** Where it stands: its first cell, and which way it is turned (as the lab over it). */
    public record Rooms(BlockPos origin, Rotation turn) {
        public BlockPos cell(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(turn)); }
        BoundingBox box() {
            Blueprint plan = Blueprint.load(DRAWING);
            return BoundingBox.fromCorners(cell(0, 0, 0), cell(plan.width() - 1, plan.height() - 1, plan.depth() - 1));
        }
        /** Its sealed ground. */
        public Sealed.Area area() { return new Sealed.Area(NAME, NewWorld.WORLD, DRAWING, origin, turn); }
    }

    private Downstairs() {}

    /** Where the rooms under {@code plan}'s lab are, or null in a town that has none. */
    static @Nullable Rooms under(TownPlan plan) {
        TownPlan.Lot lab = plan.lot(TownPlan.LAB);
        return lab == null ? null : new Rooms(plan.origin(lab).below(DEEP), plan.turn(lab));
    }

    /** Where they are, or would be dug, under {@code dome}. */
    public static Rooms under(Observatory.Dome dome) { return new Rooms(dome.origin().below(DEEP), dome.turn()); }

    // ------------------------------------------------------------------
    // Digging it
    // ------------------------------------------------------------------

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static StructureTemplate template(ServerLevel level) {
        return level.getServer().getStructureManager().getOrCreate(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, DRAWING));
    }
    private static StructurePlaceSettings settings(Rooms rooms) {
        return new StructurePlaceSettings().setRotation(rooms.turn).setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
    }

    /** As the world is made: what of it is in {@code box}, the chunk being made. */
    static void dig(WorldGenLevel level, Rooms rooms, BoundingBox box, ChunkPos chunk, RandomSource random) {
        template(level.getLevel()).placeInWorld(level, rooms.origin, rooms.origin, settings(rooms).setBoundingBox(box), random, QUIET);
        // A chunk is finished with its ores, geodes and springs before its neighbours grow theirs, which can reach into it:
        // whatever this chunk's have put in one done before it is taken out again.
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Blueprint.Cell cell : Blueprint.load(DRAWING).cells()) {
            at.set(rooms.origin.offset(cell.offset().rotate(rooms.turn)));
            int dx = Math.abs(SectionPos.blockToSectionCoord(at.getX()) - chunk.x), dz = Math.abs(SectionPos.blockToSectionCoord(at.getZ()) - chunk.z);
            if (dx == 0 && dz == 0 || dx > 1 || dz > 1 || level.getBlockState(at).is(cell.state().getBlock())) continue;
            if (level.getChunk(at).getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)) level.setBlock(at, cell.state().rotate(rooms.turn), QUIET);
        }
    }

    /** Digs it whole under {@code dome}, in a world that is already made: for a town that stands without one. */
    public static Rooms dig(ServerLevel level, Observatory.Dome dome) {
        Rooms rooms = under(dome);
        BoundingBox box = rooms.box();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
        Sealed.working(() -> template(level).placeInWorld(level, rooms.origin, rooms.origin, settings(rooms), level.random, QUIET));
        return rooms;
    }

    // ------------------------------------------------------------------
    // What the players' games are told
    // ------------------------------------------------------------------

    /** The rooms no game is told about, or null once they are found. Read on whatever thread writes a chunk. */
    private static volatile @Nullable Hidden hidden;
    private record Hidden(Sealed.Area area, BoundingBox box, int ground) {
        boolean holds(int x, int y, int z) { return box.isInside(x, y, z) && area.covers(x, y, z); }
        /** What would be at height {@code y} if nobody had dug. */
        BlockState earth(int y) { return (y >= ground - EARTH ? Blocks.DIRT : y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState(); }
    }

    static void hide(@Nullable Rooms rooms) { hidden = rooms == null ? null : new Hidden(rooms.area(), rooms.box(), rooms.origin.getY() + DEEP); }

    private static @Nullable Hidden hidden(Level level) {
        Hidden h = hidden;
        return h != null && !level.isClientSide && level.dimension() == NewWorld.WORLD ? h : null;
    }

    /** What stands at {@code pos} as a player's game is to be told: what would be there if nobody had dug, where these rooms are. */
    public static BlockState sent(Level level, BlockPos pos, BlockState real) {
        Hidden h = hidden(level);
        return h == null || !h.holds(pos.getX(), pos.getY(), pos.getZ()) ? real : h.earth(pos.getY());
    }

    /** Whether something at {@code pos} (a chest, a sign) is left out of what a game is told. */
    public static boolean secret(LevelChunk chunk, BlockPos pos) {
        Hidden h = hidden(chunk.getLevel());
        return h != null && h.holds(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Whether {@code e} (a drawing on their wall, a frame) is left out of what a game is told. */
    public static boolean secret(net.minecraft.world.entity.Entity e) {
        Hidden h = hidden(e.level());
        return h != null && !(e instanceof net.minecraft.world.entity.player.Player) && h.holds(e.getBlockX(), e.getBlockY(), e.getBlockZ());
    }

    /** {@code sections} of {@code chunk} as they are to be sent: copies, with earth where these rooms are. */
    public static LevelChunkSection[] sent(LevelChunk chunk, LevelChunkSection[] sections) {
        Hidden h = hidden(chunk.getLevel());
        ChunkPos c = chunk.getPos();
        if (h == null || h.box.maxX() < c.getMinBlockX() || h.box.minX() > c.getMaxBlockX() || h.box.maxZ() < c.getMinBlockZ() || h.box.minZ() > c.getMaxBlockZ()) return sections;
        LevelChunkSection[] out = sections.clone();
        for (int i = chunk.getSectionIndex(h.box.minY()); i <= chunk.getSectionIndex(h.box.maxY()); i++) {
            if (i < 0 || i >= out.length) continue;
            LevelChunkSection section = new LevelChunkSection(sections[i].getStates().copy(), sections[i].getBiomes());
            int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = Math.max(y0, h.box.minY()); y <= Math.min(y0 + 15, h.box.maxY()); y++)
                for (int x = Math.max(c.getMinBlockX(), h.box.minX()); x <= Math.min(c.getMaxBlockX(), h.box.maxX()); x++)
                    for (int z = Math.max(c.getMinBlockZ(), h.box.minZ()); z <= Math.min(c.getMaxBlockZ(), h.box.maxZ()); z++)
                        if (h.area.covers(x, y, z)) section.setBlockState(x & 15, y & 15, z & 15, h.earth(y), false);
            out[i] = section;
        }
        return out;
    }

    /** Everyone who has the ground over these rooms is sent it again, as it is to look now. */
    static void resend(ServerLevel level, Rooms rooms) {
        BoundingBox b = rooms.box();
        for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            var packet = new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);
            for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false)) p.connection.send(packet);
        }
    }

    // ------------------------------------------------------------------
    // Whoever gets in
    // ------------------------------------------------------------------

    /** Where each player near it last stood outside it. */
    private static final Map<UUID, Vec3> OUTSIDE = new HashMap<>();
    private static final double NEAR = 48;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = NewWorld.world(event.getServer());
        if (level == null || level.players().isEmpty()) return;
        Rooms rooms = FirstTown.sealed(level);
        if (rooms == null) { OUTSIDE.clear(); return; }
        for (ServerPlayer p : List.copyOf(level.players())) keepOut(level, rooms, p);
    }

    static void keepOut(ServerLevel level, Rooms rooms, ServerPlayer p) {
        BoundingBox b = rooms.box();
        if (p.isCreative() || p.isSpectator() || !p.position().closerThan(Vec3.atCenterOf(b.getCenter()), NEAR)) { OUTSIDE.remove(p.getUUID()); return; }
        Sealed.Area area = rooms.area();
        BlockPos feet = p.blockPosition(), head = BlockPos.containing(p.getEyePosition());
        if (!area.covers(feet.getX(), feet.getY(), feet.getZ()) && !area.covers(head.getX(), head.getY(), head.getZ())) { OUTSIDE.put(p.getUUID(), p.position()); return; }
        int[] hall = LabGeometry.HALL;
        Vec3 was = OUTSIDE.get(p.getUUID()), to = was != null ? was : Vec3.atBottomCenterOf(rooms.cell(hall[0], hall[1] + DEEP, hall[2]));
        p.stopRiding();
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        if (p.position().distanceToSqr(to) > 1) p.absMoveTo(to.x, to.y, to.z);   // a fake player's connection ignores the teleport
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) { OUTSIDE.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { OUTSIDE.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void woke(PlayerEvent.PlayerRespawnEvent event) { OUTSIDE.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { OUTSIDE.clear(); hidden = null; }
}
