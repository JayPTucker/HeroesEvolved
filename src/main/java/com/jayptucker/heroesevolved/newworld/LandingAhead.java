package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where those the black hole holds will come down, picked while its films play and the land round it made meanwhile: they
 * look down at it from high up seconds after they arrive, and land made only then came in under them in patches, with the
 * moon showing through the gaps. Whoever crosses another way has theirs picked as they do ({@link Crossing}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LandingAhead {
    /** How much land is made round it, in chunks each way. */
    static final int REACH = 10;
    /** How far from an old build's wreck they come down at least: a strike throws the ground forty blocks. */
    private static final int BY_A_WRECK = 40;
    private static final Map<UUID, BlockPos> SPOTS = new HashMap<>();

    private LandingAhead() {}

    /** Picks {@code p}'s landing and starts making the land round it; false if that was done already. */
    public static boolean ready(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null || SPOTS.containsKey(p.getUUID())) return false;
        if (!FirstTown.ready(world)) return false;   // everyone lands round it, so it is chosen first
        BlockPos at = pick(world);
        SPOTS.put(p.getUUID(), at);
        VillageTickets.hold(world, at, key(p.getUUID()), REACH);
        TitleLand.hold(world, p.getUUID());
        return true;
    }

    /**
     * {@link #ready}, asked again and again until crossing would hold nobody up: true once {@code p}'s landing is picked and the ground at it is
     * there. (Made in the tick somebody crosses, the town chosen first, it stopped a server for most of a minute, and everyone on it was timed out.)
     */
    public static boolean made(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null) return true;
        ready(p);
        BlockPos at = SPOTS.get(p.getUUID());
        return at != null && there(world, at);
    }

    /** Whether the ground at {@code at} is there, and as much round it as whoever falls on it may touch: they are never far from the next chunk. */
    static boolean there(ServerLevel world, BlockPos at) { return VillageTickets.there(world, new ChunkPos(at), 1); }

    /** {@code p}'s landing: the one made ready, or one picked now. Its land stays held until {@link #done}. */
    static BlockPos take(ServerPlayer p, ServerLevel world) {
        BlockPos at = SPOTS.remove(p.getUUID());
        if (at != null) return at;
        FirstTown.await(world);
        return pick(world);
    }

    /** They are let go or gone: nothing is held for them. */
    public static void done(UUID id) {
        down(id);
        TitleLand.done(id);
    }

    /** They are down: their land is held by whoever stands on it from here. The town's is kept until its film is over ({@link TitleLand}). */
    static void down(UUID id) {
        SPOTS.remove(id);
        VillageTickets.release(key(id));
    }

    /** Whether anybody has come down, or is about to, within {@code r} blocks of {@code at}. */
    static boolean near(ServerLevel world, BlockPos at, int r) {
        return taken(world).stream().anyMatch(p -> Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < r);
    }
    /** Everywhere somebody has come down, or is about to. */
    public static List<BlockPos> taken(ServerLevel world) {
        List<BlockPos> taken = new ArrayList<>(NewWorldData.get(world.getServer()).landings());
        taken.addAll(SPOTS.values());
        return taken;
    }

    /** Away from everyone who has come down and everyone about to, and by the town from every build that has. */
    private static BlockPos pick(ServerLevel world) {
        List<BlockPos> taken = taken(world);
        BlockPos bell = FirstTown.bell(world);
        return bell == null ? LandingSpots.pick(world, taken, world.random) : LandingSpots.round(world, bell, at -> FirstTown.near(world, at, NewWorldGeometry.TOWN_CLEAR) || BuildFalls.near(world, at, BY_A_WRECK), taken, world.random);
    }

    static String key(UUID id) { return "landing:" + id; }

    /** The landing made ready for them, or null (tests). */
    public static BlockPos spot(UUID id) { return SPOTS.get(id); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { SPOTS.clear(); }
}
