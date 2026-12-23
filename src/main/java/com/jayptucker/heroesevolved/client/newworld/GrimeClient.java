package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.Grime;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Whom the server says the fall's dirt and blood is on (newworld/Grime), and since when. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class GrimeClient {
    private static final Map<UUID, Long> ON = new HashMap<>();

    private GrimeClient() {}

    public static void set(UUID who, boolean on, long from) { if (on) ON.put(who, from); else ON.remove(who); }

    /** Ticks since {@code body} got it on them, or -1 if they are clean. */
    public static float age(Entity body, float partial) {
        Long from = ON.get(body.getUUID());
        if (from == null) return -1;
        float age = body.level().getGameTime() - from + partial;
        return age >= Grime.DAY ? -1 : Math.max(0, age);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { ON.clear(); }
}
