package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.network.WaymarkPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/** The points of the blade left standing in the ground ({@link WalkerData}): who sees them, and where each bearer last stood in each dimension. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Waymarks {
    private static final double BESIDE = 4, VIEW = 112;
    /** Which viewers have been sent each mark. */
    private static final Map<Integer, Set<UUID>> SEEN = new HashMap<>();

    private Waymarks() {}

    /** How many a Level leaves standing. */
    public static int most(int level) { return level >= 30 ? 3 : level >= 25 ? 2 : 1; }

    static void plant(ServerPlayer p, BlockPos at) {
        WalkerData data = WalkerData.get(p.getServer());
        WalkerData.Walker w = data.of(p.getUUID());
        for (WalkerData.Mark m : w.marks) if (m.level().equals(p.level().dimension()) && m.at().distSqr(at) < BESIDE * BESIDE) {
            data.unmark(p.getUUID(), m);
            gone(p.getServer(), m.id());
            flag(p, PLANTED, !w.marks.isEmpty());
            say(p, "worldwalking.heroesevolved.mark_taken");
            sound(p, at.getCenter(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.3F);
            return;
        }
        List<WalkerData.Mark> were = List.copyOf(w.marks);
        ResourceLocation biome = biome(p, at);
        WalkerData.Mark mark = data.mark(p.getUUID(), p.level().dimension(), at, biome, most(level(p)));
        for (WalkerData.Mark m : were) if (!w.marks.contains(m)) { gone(p.getServer(), m.id()); say(p, "worldwalking.heroesevolved.mark_moved"); }
        if (were.size() < w.marks.size()) say(p, "worldwalking.heroesevolved.mark_left");
        flag(p, PLANTED, true);
        for (ServerPlayer viewer : p.serverLevel().players()) show(viewer, mark, true);
    }

    private static ResourceLocation biome(ServerPlayer p, BlockPos at) { return p.level().getBiome(at).unwrapKey().map(k -> k.location()).orElse(ResourceLocation.withDefaultNamespace("plains")); }

    private static void show(ServerPlayer viewer, WalkerData.Mark mark, boolean fresh) {
        if (viewer.connection == null || viewer.distanceToSqr(mark.at().getCenter()) > VIEW * VIEW || !SEEN.computeIfAbsent(mark.id(), id -> new HashSet<>()).add(viewer.getUUID())) return;
        PacketDistributor.sendToPlayer(viewer, new WaymarkPayload(mark.id(), mark.at(), fresh, false));
    }
    static void gone(MinecraftServer server, int id) {
        Set<UUID> seen = SEEN.remove(id);
        if (seen != null) for (ServerPlayer viewer : server.getPlayerList().getPlayers()) if (seen.contains(viewer.getUUID()) && viewer.connection != null)
            PacketDistributor.sendToPlayer(viewer, new WaymarkPayload(id, BlockPos.ZERO, false, true));
    }
    /**
     * Whether {@code bearer}'s points stand: as long as the power is theirs, here ({@code p}) or not. Once it has gone from them nobody could pull them up
     * again, so nobody sees them; they are kept, for if it comes back.
     */
    static boolean stand(MinecraftServer server, UUID bearer, @Nullable ServerPlayer p) {
        if (p != null) return NewPowers.wields(p, NewPowers.WORLDWALKING) || p.getData(ModDataAttachments.PLAYER_ABILITIES).hasAbility(NewPowers.WORLDWALKING);
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        return owners.owner(NewPowers.WORLDWALKING).filter(bearer::equals).isPresent() || owners.shares(NewPowers.WORLDWALKING, bearer);
    }
    /** A client forgets its marks when it changes level: they are sent again. */
    private static void unseen(net.minecraft.world.entity.player.Player viewer) { for (Set<UUID> seen : SEEN.values()) seen.remove(viewer.getUUID()); Doors.unseen(viewer.getUUID()); }
    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent event) { unseen(event.getEntity()); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { unseen(event.getEntity()); }
    @SubscribeEvent public static void respawned(PlayerEvent.PlayerRespawnEvent event) { unseen(event.getEntity()); }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 10 == 0) {
            WalkerData data = WalkerData.get(server);
            data.all().forEach((id, w) -> {
                boolean stand = w.marks.isEmpty() || stand(server, id, server.getPlayerList().getPlayer(id));
                for (WalkerData.Mark m : w.marks) {
                    ServerLevel level = server.getLevel(m.level());
                    if (!stand) gone(server, m.id());
                    else if (level != null) for (ServerPlayer viewer : level.players()) show(viewer, m, false);
                }
            });
        }
        if (now % 40 == 0) for (Reserve.Pool pool : Shards.SHARDS.pools()) {
            ServerPlayer p = pool.player;
            if (!p.onGround() || p.isSpectator() || Walk.walking(p) || !NewPowers.wields(p, NewPowers.WORLDWALKING) || !Doors.family(p.level().dimension()).contains(p.level().dimension())) continue;
            WalkerData data = WalkerData.get(server);
            WalkerData.Walker w = data.of(p.getUUID());
            BlockPos was = w.places.get(p.level().dimension()), at = p.blockPosition();
            data.stand(w, p.level().dimension(), at, () -> biome(p, at), now);
            if (was == null || was.distSqr(at) > 16) { w.places.put(p.level().dimension(), at.immutable()); data.setDirty(); }
            flag(p, PLANTED, !w.marks.isEmpty());
        }
    }

    static void clear() { SEEN.clear(); }
}
