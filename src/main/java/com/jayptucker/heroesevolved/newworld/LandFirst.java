package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The console's trips to places nobody has been to: the land there is made first, while the server goes on, and then they go. (Put down on land that
 * isn't made, one player held everybody up until it was: half a minute for the freighter, and all of them were timed out.)
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LandFirst {
    /** What a step that asks {@link #made} says until it is. */
    public static final String MAKING = "The land there is still being made";
    /** Longer than this and they go anyway; and how long land nobody asks after is kept, in ticks. */
    private static final int LONGEST = 2_400, KEPT = 200;

    /** @param since the server's tick they asked at */
    private record Trip(ServerPlayer p, BooleanSupplier made, Supplier<String> go, int since) {}
    private static final Map<UUID, Trip> TRIPS = new LinkedHashMap<>();
    /** Land being made, and when somebody last asked after it. */
    private static final Map<String, Integer> ASKED = new HashMap<>();

    private LandFirst() {}

    /** Whether all of the land from {@code a} to {@code b}, and the chunks next to it, is made. Asked again and again, it is being made from the first time on. */
    public static boolean made(ServerLevel level, BlockPos a, BlockPos b) {
        BlockPos least = new BlockPos(Math.min(a.getX(), b.getX()) - 16, 0, Math.min(a.getZ(), b.getZ()) - 16), most = new BlockPos(Math.max(a.getX(), b.getX()) + 16, 0, Math.max(a.getZ(), b.getZ()) + 16);
        String key = "land_first:" + level.dimension().location() + ":" + least.getX() + "," + least.getZ() + ":" + most.getX() + "," + most.getZ();
        int now = level.getServer().getTickCount();
        ASKED.computeIfPresent(key, (k, was) -> now);
        if (VillageTickets.there(level, least, most)) return true;
        int far = Math.max(most.getX() - least.getX(), most.getZ() - least.getZ()) / 2;
        VillageTickets.hold(level, new BlockPos((least.getX() + most.getX()) / 2, 0, (least.getZ() + most.getZ()) / 2), key, (far >> 4) + 2);
        ASKED.put(key, now);
        return false;
    }

    /** The same of everywhere within {@code r} blocks of all {@code spots}. */
    public static boolean made(ServerLevel level, Iterable<BlockPos> spots, int r) {
        int x = Integer.MAX_VALUE, z = Integer.MAX_VALUE, toX = Integer.MIN_VALUE, toZ = Integer.MIN_VALUE;
        for (BlockPos at : spots) { x = Math.min(x, at.getX() - r); z = Math.min(z, at.getZ() - r); toX = Math.max(toX, at.getX() + r); toZ = Math.max(toZ, at.getZ() + r); }
        return x > toX || made(level, new BlockPos(x, 0, z), new BlockPos(toX, 0, toZ));
    }

    /** Does {@code go} now if the land from {@code a} to {@code b} is made, and as soon as it is if not: what it says, or that {@code p} will go. */
    public static String go(ServerPlayer p, ServerLevel level, BlockPos a, BlockPos b, Supplier<String> go) { return go(p, level, a, b, p.getGameProfile().getName() + " goes", go); }
    public static String go(ServerPlayer p, ServerLevel level, BlockPos to, Supplier<String> go) { return go(p, level, to, to, go); }
    /** @param what what is done once it is made, as a sentence begins with it. One thing at a time is waited for per player: the last they asked for. */
    public static String go(ServerPlayer p, ServerLevel level, BlockPos a, BlockPos b, String what, Supplier<String> go) { return go(p, () -> made(level, a, b), what, go); }
    /** The same for more than one place at once: {@code made} asks after each of them, every time. */
    public static String go(ServerPlayer p, BooleanSupplier made, String what, Supplier<String> go) {
        TRIPS.remove(p.getUUID());
        if (made.getAsBoolean()) return go.get();
        TRIPS.put(p.getUUID(), new Trip(p, made, go, p.getServer().getTickCount()));
        return what + " as soon as the land there is made (up to a minute where nobody has been).";
    }
    /** Whether {@code p} is waiting to go somewhere (tests, previews). */
    public static boolean waiting(ServerPlayer p) { return TRIPS.containsKey(p.getUUID()); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        for (Trip t : List.copyOf(TRIPS.values())) {
            boolean here = !t.p.hasDisconnected() && !t.p.isRemoved();
            if (here && now - t.since < LONGEST && !t.made.getAsBoolean()) continue;
            TRIPS.remove(t.p.getUUID());
            if (here) HeroesEvolved.LOGGER.info("[Admin] {}", t.go.get());
        }
        if (now % 20 == 0) ASKED.entrySet().removeIf(e -> {
            if (now - e.getValue() < KEPT) return false;
            VillageTickets.release(e.getKey());
            return true;
        });
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { TRIPS.clear(); ASKED.clear(); }
}
