package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.network.BuildModelPayload;
import com.jayptucker.heroesevolved.network.BuildSkyPayload;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/**
 * Everyone's builds adrift in space (docs/falling-builds.md): whoever is about to float there is sent how big each one is,
 * which says where they all hang ({@link BuildSpread}), then each of them, their own first (it is the first they see), a few
 * slices a tick so a full server never sends them all at once. The black hole opening is warning enough to start
 * ({@link #ahead}): by the time it takes them, great builds are there already.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildSky {
    /** The most builds seen at once. */
    public static final int MOST = 24;
    /** Slices sent to one player in a tick, while they still have their feet on the ground and once they float. */
    private static final int AHEAD = 1, NOW = 3;

    /** A build drawn up to be seen ({@link BuildLook}), packed and cut into slices small enough for a packet each; {@code middle}, how far over the ground it stood on its middle is. */
    record Picture(byte[][] slices, int blocks, int grain, float middle) {
        static Picture of(BuildLook look) {
            byte[] all = look.pack();
            int size = BuildModelPayload.SLICE;
            byte[][] slices = new byte[(all.length + size - 1) / size][];
            for (int i = 0; i < slices.length; i++) slices[i] = Arrays.copyOfRange(all, i * size, Math.min(all.length, (i + 1) * size));
            return new Picture(slices, look.seen, look.grain, look.tall * .5F - look.hung);
        }

        int bytes() { int n = 0; for (byte[] slice : slices) n += slice.length; return n; }
        BuildModelPayload slice(int place, int i) { return new BuildModelPayload(place, i, slices.length, slices[i]); }
    }

    private static final class Order {
        final List<Builds.Build> builds;
        /** When each was last copied: the same again needn't be sent twice. */
        final List<Long> copied;
        final List<CompletableFuture<@Nullable Picture>> pictures;
        int place, slice;
        /** When they began to float there; 0 before. */
        long floating;

        Order(ServerPlayer p, List<Builds.Build> builds) {
            this.builds = builds;
            copied = builds.stream().map(Builds.Build::copied).toList();
            pictures = builds.stream().map(b -> BuildKeeper.picture(p.getServer(), b.name, builds.size())).toList();
        }

        boolean over() { return place >= builds.size(); }
        boolean same(List<Builds.Build> now) { return builds.equals(now) && copied.equals(now.stream().map(Builds.Build::copied).toList()); }
    }
    private static final Map<ServerPlayer, Order> SENDING = new WeakHashMap<>();

    private BuildSky() {}

    /** The builds {@code p} sees, in the order they are placed: their own, everyone's, then the biggest. */
    static List<Builds.Build> seen(ServerPlayer p) {
        List<Builds.Build> all = new ArrayList<>(Builds.get(p.getServer()).all());
        all.removeIf(b -> b.copied() == 0);
        all.sort(Comparator.<Builds.Build>comparingInt(b -> b.owned(p.getUUID()) ? 0 : b.owners().isEmpty() ? 1 : 2).thenComparingInt(b -> -b.blocks()));
        return all.stream().limit(MOST).toList();
    }

    /** {@code p} will soon float in space: what they will see there starts on its way, slowly. */
    public static void ahead(ServerPlayer p) { order(p); }

    /** {@code p} is about to float in space. */
    public static void send(ServerPlayer p) {
        Order order = order(p);
        if (order != null) order.floating = p.getServer().overworld().getGameTime();
    }

    private static @Nullable Order order(ServerPlayer p) {
        List<Builds.Build> builds = seen(p);
        Order order = SENDING.get(p);
        if (order != null && order.same(builds)) return order;
        List<Vec3i> sizes = builds.stream().map(Builds.Build::size).toList();
        PacketDistributor.sendToPlayer(p, new BuildSkyPayload(sizes));
        if (builds.isEmpty()) { SENDING.remove(p); return null; }
        SENDING.put(p, order = new Order(p, builds));
        return order;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (SENDING.isEmpty()) return;
        // (Once they have floated, the next time it is all sent again: their game lets go of it.)
        long now = event.getServer().overworld().getGameTime();
        SENDING.entrySet().removeIf(e -> e.getKey().hasDisconnected() || e.getValue().floating > 0 && now - e.getValue().floating > DriftGeometry.LENGTH + 100);
        SENDING.forEach((p, o) -> {
            for (int left = o.floating > 0 ? NOW : AHEAD; left > 0 && !o.over(); ) {
                CompletableFuture<Picture> next = o.pictures.get(o.place);
                if (!next.isDone()) return;
                Picture picture = next.isCompletedExceptionally() ? null : next.join();
                if (picture == null || o.slice >= picture.slices.length) { o.place++; o.slice = 0; continue; }
                PacketDistributor.sendToPlayer(p, picture.slice(o.place, o.slice++));
                left--;
            }
        });
    }

    /** Whether {@code p} has been sent everything they will see (tests). */
    static boolean sent(ServerPlayer p) { Order o = SENDING.get(p); return o != null && o.over(); }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { SENDING.clear(); }
}
