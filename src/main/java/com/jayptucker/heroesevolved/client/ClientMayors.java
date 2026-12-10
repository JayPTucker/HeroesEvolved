package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashSet;
import java.util.Set;

/** Who wears a mayor's sash, as the server said ({@code network/MayorPayload}): the sash layer asks it. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientMayors {
    private static final Set<Integer> MAYORS = new HashSet<>();

    private ClientMayors() {}

    public static void set(int entity, boolean mayor) {
        if (mayor) MAYORS.add(entity);
        else MAYORS.remove(entity);
    }

    public static boolean is(Entity entity) { return MAYORS.contains(entity.getId()); }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { MAYORS.clear(); }
}
