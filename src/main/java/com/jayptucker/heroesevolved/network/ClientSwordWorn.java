package com.jayptucker.heroesevolved.network;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Which bodies this client can see have Hiro's sword, from {@link SwordWornPayload}. */
public final class ClientSwordWorn {
    private static final Set<Integer> WORN = ConcurrentHashMap.newKeySet();

    private ClientSwordWorn() {}

    public static void set(int entity, boolean worn) {
        if (worn) WORN.add(entity); else WORN.remove(entity);
    }

    public static boolean is(int entity) { return WORN.contains(entity); }

    public static void clear() { WORN.clear(); }
}
