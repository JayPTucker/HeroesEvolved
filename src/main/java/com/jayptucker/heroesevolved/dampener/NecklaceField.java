package com.jayptucker.heroesevolved.dampener;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.item.HaitianNecklaceItem;
import com.jayptucker.heroesevolved.network.QuietPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Haitian's necklace, worn, is a field of quiet {@link #RADIUS} blocks around the wearer (Trello #274): every power
 * in it goes still, the wearer's own, friends' and foes' alike, players and gifted creatures. {@link Dampening#dampened}
 * asks {@link #covers}.
 *
 * <p>It also tells each player what the quiet means for them ({@link QuietPayload}): whether their own powers are
 * dampened by anything at all (the keys at the top left grey out), and who in their world wears the necklace (it is
 * drawn on that body's chest).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NecklaceField {
    public static final double RADIUS = 16;
    /** Who wears it, keeping the {@code ServerPlayer}: game-test players are not ticked by the level. */
    private static final Set<ServerPlayer> WEARERS = new LinkedHashSet<>();
    /** What each player was last told. */
    private static final Map<UUID, QuietPayload> SENT = new HashMap<>();

    private NecklaceField() {}

    /** The necklace went on (or was found on someone): they are a wearer until it comes off. */
    public static void wear(ServerPlayer player) {
        if (HaitianNecklaceItem.worn(player)) WEARERS.add(player);
    }

    /** True if {@code entity} stands within {@link #RADIUS} of someone wearing the necklace, the wearer included. */
    public static boolean covers(Entity entity) {
        if (WEARERS.isEmpty() || entity == null || entity.level().isClientSide()) return false;
        for (ServerPlayer wearer : WEARERS)
            if (wearer.level() == entity.level() && wearer.isAlive() && !wearer.isRemoved()
                    && wearer.distanceToSqr(entity) <= RADIUS * RADIUS && HaitianNecklaceItem.worn(wearer)
                    && !Fields.parts(wearer.level(), wearer.position(), entity.position())) return true;
        return false;
    }

    /** The wearers, for tests and the admin console. */
    public static List<ServerPlayer> wearers() { return List.copyOf(WEARERS); }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) wear(player);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        WEARERS.removeIf(p -> p.isRemoved() || !HaitianNecklaceItem.worn(p));
        if (event.getServer().getTickCount() % 5 != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) tell(player);
    }

    /** Sends {@code player} their quiet and the wearers in their world, if either changed. */
    public static void tell(ServerPlayer player) {
        List<Integer> ids = new ArrayList<>();
        for (ServerPlayer wearer : WEARERS) if (wearer.level() == player.level() && !wearer.isRemoved()) ids.add(wearer.getId());
        QuietPayload now = new QuietPayload(quiet(player), List.copyOf(ids.subList(0, Math.min(16, ids.size()))));
        if (now.equals(SENT.get(player.getUUID()))) return;
        SENT.put(player.getUUID(), now);
        try {
            PacketDistributor.sendToPlayer(player, now);
        } catch (RuntimeException ignored) {
            // A game-test fake player has no connection to send on; what it would be told is still recorded.
        }
    }

    /** Whether {@code player}'s powers are quiet now, by any means: a dampener, the necklace, cuffs, the Eclipse. */
    public static boolean quiet(ServerPlayer player) {
        return Dampening.dampened(player) || com.jayptucker.heroesevolved.events.EclipseService.arePowersSuppressed(player);
    }

    /** What {@code player} was last told, for tests. */
    public static QuietPayload told(ServerPlayer player) { return SENT.get(player.getUUID()); }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { SENT.remove(player.getUUID()); wear(player); }
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SENT.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        WEARERS.remove(event.getEntity());
        SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { WEARERS.clear(); SENT.clear(); }
}
