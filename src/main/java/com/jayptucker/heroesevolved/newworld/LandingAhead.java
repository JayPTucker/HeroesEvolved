package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
        return true;
    }

    /** {@code p}'s landing: the one made ready, or one picked now. Its land stays held until {@link #done}. */
    static BlockPos take(ServerPlayer p, ServerLevel world) {
        BlockPos at = SPOTS.remove(p.getUUID());
        if (at != null) return at;
        FirstTown.await(world);
        return pick(world);
    }

    /** They are down, let go or gone: their land is held by whoever stands on it from here. */
    public static void done(UUID id) {
        SPOTS.remove(id);
        VillageTickets.release(key(id));
    }

    /** Away from everyone who has come down and everyone about to. */
    private static BlockPos pick(ServerLevel world) {
        MinecraftServer server = world.getServer();
        List<BlockPos> taken = new ArrayList<>(NewWorldData.get(server).landings());
        taken.addAll(SPOTS.values());
        BlockPos bell = FirstTown.bell(world);
        return bell == null ? LandingSpots.pick(world, taken, world.random) : LandingSpots.round(world, bell, taken, world.random);
    }

    static String key(UUID id) { return "landing:" + id; }

    /** The landing made ready for them, or null (tests). */
    public static BlockPos spot(UUID id) { return SPOTS.get(id); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { SPOTS.clear(); }
}
