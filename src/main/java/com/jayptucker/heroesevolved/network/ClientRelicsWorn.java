package com.jayptucker.heroesevolved.network;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Which relics each body this client can see has on, from {@link RelicsWornPayload}. */
public final class ClientRelicsWorn {
    private static final Map<Integer, RelicsWornPayload> WORN = new ConcurrentHashMap<>();

    private ClientRelicsWorn() {}

    static void set(RelicsWornPayload payload) {
        if (payload.what() == 0) WORN.remove(payload.entity()); else WORN.put(payload.entity(), payload);
    }

    /** What {@code entity} has on: null for nothing. */
    public static RelicsWornPayload of(int entity) { return WORN.get(entity); }
    public static void forget(int entity) { WORN.remove(entity); }
    public static void clear() { WORN.clear(); }

    /** The relic {@code me}'s key is for: one they hold or have on that isn't their own power's ({@code relic/RelicMoves}). */
    public static net.minecraft.world.item.ItemStack forKey(net.minecraft.world.entity.player.Player me) {
        return com.jayptucker.heroesevolved.relic.RelicMoves.at(me, move -> com.jayptucker.heroesevolved.client.ClientReserves.get(me.getId(), move.power.getPath()) != null);
    }
}
