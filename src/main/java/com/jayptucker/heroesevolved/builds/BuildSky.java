package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.BuildModelPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Everyone's builds adrift in space (docs/falling-builds.md): whoever is about to float there is sent each one, their own
 * first (it is the first they see), a couple a tick so a full server never sends them all at once.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildSky {
    /** The most builds seen at once. */
    public static final int MOST = 24;

    private record Order(List<String> names, int[] next) {}
    private static final Map<ServerPlayer, Order> SENDING = new WeakHashMap<>();

    private BuildSky() {}

    /** The builds {@code p} sees, in the order they are placed: their own, everyone's, then the biggest. */
    static List<String> seen(ServerPlayer p) {
        List<Builds.Build> all = new ArrayList<>(Builds.get(p.getServer()).all());
        all.removeIf(b -> b.copied() == 0);
        all.sort(Comparator.<Builds.Build>comparingInt(b -> b.owned(p.getUUID()) ? 0 : b.owners().isEmpty() ? 1 : 2).thenComparingInt(b -> -b.blocks()));
        return all.stream().limit(MOST).map(b -> b.name).toList();
    }

    /** {@code p} is about to float in space. */
    public static void send(ServerPlayer p) {
        List<String> names = seen(p);
        if (!names.isEmpty()) SENDING.put(p, new Order(names, new int[1]));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (SENDING.isEmpty()) return;
        for (Iterator<Map.Entry<ServerPlayer, Order>> i = SENDING.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<ServerPlayer, Order> e = i.next();
            ServerPlayer p = e.getKey();
            Order o = e.getValue();
            if (p == null || p.hasDisconnected()) { i.remove(); continue; }
            for (int k = 0; k < 2 && o.next[0] < o.names.size(); k++) {
                int place = o.next[0]++;
                BuildCopy copy = BuildKeeper.get(p.getServer(), o.names.get(place));
                if (copy != null) PacketDistributor.sendToPlayer(p, new BuildModelPayload(place, o.names.size(), copy.look(p.getServer().registryAccess())));
            }
            if (o.next[0] >= o.names.size()) i.remove();
        }
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { SENDING.clear(); }
}
