package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Sealed ground: a dungeon's blocks, which nothing breaks and nothing is placed among (docs/relics-and-dungeons.md,
 * "Sealed ground"; docs/agents/dungeons.md). The one question every changer of blocks meets, asked in the places all
 * of them go through, so another mod's drill or a new power needs no branch of its own:
 * <ul>
 *   <li>{@code mixin/SealedLevelMixin}: {@code Level.setBlock} and {@code destroyBlock} refuse a change ({@link #refuses});</li>
 *   <li>{@code mixin/SealedHardnessMixin}: a sealed block's hardness reads -1, as bedrock's does ({@link #hard}), so
 *       mining makes no progress, a piston won't push it and every power that asks first leaves it alone;</li>
 *   <li>{@code mixin/ForceFieldSectionMixin}: nor does it change for a bomb that writes straight into the chunk.</li>
 * </ul>
 * What is sealed is exactly the cells the dungeon's blueprint draws (not its {@code _} cells): the ground round it is
 * ordinary. Both sides know it ({@link SealedPayload}), so nothing flickers on the client.
 */
public final class Sealed {
    /** One sealed place in a world: its blueprint with the anchor at {@code origin}. A dungeon is never turned; what is under a town's building turns with it. */
    public record Area(String name, ResourceKey<Level> dimension, String blueprint, BlockPos origin, Rotation turn) {
        public Area(String name, ResourceKey<Level> dimension, String blueprint, BlockPos origin) { this(name, dimension, blueprint, origin, Rotation.NONE); }

        public Blueprint plan() { return Blueprint.load(blueprint); }

        /** Whether the blueprint draws the cell at {@code pos}, air or block. */
        public boolean covers(int x, int y, int z) {
            Blueprint plan = plan();
            int dx = x - origin.getX(), dz = z - origin.getZ();
            // Back to how it is drawn.
            int ax = switch (turn) { case NONE -> dx; case CLOCKWISE_90 -> dz; case CLOCKWISE_180 -> -dx; case COUNTERCLOCKWISE_90 -> -dz; };
            int az = switch (turn) { case NONE -> dz; case CLOCKWISE_90 -> -dx; case CLOCKWISE_180 -> -dz; case COUNTERCLOCKWISE_90 -> dx; };
            return plan.draws(ax + plan.anchorX, y - origin.getY() + plan.anchorY, az + plan.anchorZ);
        }

        public void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(name); buf.writeResourceKey(dimension); buf.writeUtf(blueprint); buf.writeBlockPos(origin); buf.writeEnum(turn);
        }
        public static Area read(RegistryFriendlyByteBuf buf) {
            return new Area(buf.readUtf(), buf.readResourceKey(Registries.DIMENSION), buf.readUtf(), buf.readBlockPos(), buf.readEnum(Rotation.class));
        }
    }

    /** Each side keeps its own list: in single-player both run in one game. Replaced whole, never changed. */
    private static volatile List<Area> server = List.of(), client = List.of();
    /** How deep the dungeon's own building is on this thread: its hands may change what nobody else's can. */
    private static final ThreadLocal<Integer> WORKING = ThreadLocal.withInitial(() -> 0);

    private Sealed() {}

    static void server(List<Area> areas) { server = List.copyOf(areas); }
    static void client(List<Area> areas) { client = List.copyOf(areas); }
    static List<Area> server() { return server; }

    /** Whether the server has no sealed ground at all. */
    public static boolean none() { return server.isEmpty(); }

    /** The dungeon whose sealed ground {@code pos} is, or null. */
    public static Area at(Level level, BlockPos pos) { return at(level, pos.getX(), pos.getY(), pos.getZ()); }

    public static Area at(Level level, int x, int y, int z) {
        List<Area> areas = level.isClientSide ? client : server;
        if (areas.isEmpty()) return null;
        for (Area area : areas) if (area.dimension == level.dimension() && area.covers(x, y, z)) return area;
        return null;
    }

    /** Where the anchor of the one called {@code name} stands, as this side knows it, or null. */
    public static BlockPos origin(Level level, String name) {
        for (Area area : level.isClientSide ? client : server) if (area.dimension == level.dimension() && area.name.equals(name)) return area.origin;
        return null;
    }

    /** Whether anything sealed in {@code level} is within {@code r} blocks across the ground of {@code pos}: nothing big may come down there. */
    public static boolean near(ServerLevel level, BlockPos pos, int r) {
        for (Area area : server) if (area.dimension == level.dimension() && Math.hypot(area.origin.getX() - pos.getX(), area.origin.getZ() - pos.getZ()) < r + Math.hypot(area.plan().width(), area.plan().depth())) return true;
        return false;
    }

    /** Runs {@code work} as the dungeon's own hands: building it, opening a gate, putting a room back. */
    public static void working(Runnable work) {
        WORKING.set(WORKING.get() + 1);
        try { work.run(); } finally { WORKING.set(WORKING.get() - 1); }
    }

    /**
     * Whether the change from what is at {@code pos} to {@code next} must not happen. What still may: a door, lever or
     * bulb changing its own state; a power's temporary wall in open air, and its melting; an Ability Dampener set down in
     * open air, and taken up again.
     */
    public static boolean refuses(Level level, BlockPos pos, BlockState next) {
        if ((level.isClientSide ? client : server).isEmpty() || WORKING.get() > 0 || at(level, pos) == null) return false;
        BlockState now = level.getBlockState(pos);
        if (now.is(next.getBlock())) return false;
        // Only air is ever covered here, so a temporary block's own going down and coming up are both to or from air.
        if (!level.isClientSide && TemporaryBlocks.placing()) return !now.isAir() && !next.isAir();
        return now.isAir() ? !dampener(next) : !(dampener(now) || temporary(level, pos));
    }

    /** Whether the block at {@code pos} can't be broken because it is sealed. */
    public static boolean hard(BlockGetter getter, BlockPos pos, BlockState state) {
        if (server.isEmpty() && client.isEmpty() || !(getter instanceof Level level) || state.isAir() || WORKING.get() > 0) return false;
        return at(level, pos) != null && !dampener(state) && !temporary(level, pos);
    }

    private static boolean dampener(BlockState state) {
        return state.getBlock() instanceof com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock;
    }

    /** A power's own wall or ice, standing where there was air: it breaks and melts as it does anywhere. */
    private static boolean temporary(Level level, BlockPos pos) {
        // A client can't ask what is temporary; frost and earthwork blocks are told by their kind there.
        if (level instanceof ServerLevel world) return TemporaryBlocks.isTemporary(world, pos);
        return com.jayptucker.heroesevolved.cryo.FrostConstructBlock.isFrost(level.getBlockState(pos));
    }
}
