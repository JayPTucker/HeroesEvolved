package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.network.BladeWoundsPayload;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Whose body the burst blade's pieces are standing out of, with the blood (drawn by {@code client/hole/WoundLayer}): from
 * the burst in Sylar's last cut, through the hole, space, the fall, the strike and the volume's title, until they are on
 * their feet in the new world, or, where there is a first town, until Guynorman's kitchen table (Volume Two, Chapter One). The user, December 22, 2026: "Make sure space-time users still have the sword shards and
 * blood on them during the cutscenes" (the wounds were the End film's own, and went as it ended). Everything that asks who
 * is wounded asks here. Not {@link Bearer}, who carries the steel for good, unseen: that is Hiro's blade only, and one
 * person a world.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BladeWounds {
    /** Someone wounded and in none of those scenes for this many ticks is out of them (stopped, skipped, sent home). */
    private static final int LEFT = 200;
    /** A showing begins with the blood already run. */
    private static final int DRIED = 400;
    /** The console's showings: never saved. By player, since when (game time). */
    private static final Map<UUID, Long> SHOWN = new HashMap<>();
    private static int idle;

    private BladeWounds() {}

    /** Since when (game time) {@code p} has had them in them, or -1. */
    public static long from(ServerPlayer p) {
        if (SHOWN.containsKey(p.getUUID())) return SHOWN.get(p.getUUID());
        if (p.getServer() == null) return -1;
        NewWorldData data = NewWorldData.get(p.getServer());
        return p.getUUID().equals(data.wounded()) ? data.woundedAt() : -1;
    }

    public static boolean on(ServerPlayer p) { return from(p) >= 0; }

    /** The blade bursts into {@code p}; {@code show}: only in the console's showing. */
    static void burst(ServerPlayer p, boolean show) { give(p, now(p.getServer()), show); }

    /**
     * The console sends {@code p} into the hole or across with no last cut before it: wounded if the blade went into them,
     * or would have (nobody has it, and they have Space-Time): then it is in them for good from here, as after a last cut.
     */
    public static void sent(ServerPlayer p) {
        if (SpaceTimeService.awakened(p)) Bearer.sent(p);
        if (!on(p) && Bearer.is(p)) give(p, dried(p), false);
    }

    /** {@code p} comes into a world that begins with the fall, with the blade in them already. */
    public static void began(ServerPlayer p) { if (!on(p) && Bearer.is(p)) give(p, dried(p), false); }

    /** The console is about to show {@code p} a scene that comes after the last cut: so is anyone with Space-Time, or who bears the blade. */
    public static void showing(ServerPlayer p) { if (!on(p) && (Bearer.is(p) || SpaceTimeService.awakened(p))) give(p, dried(p), true); }

    /**
     * They are on their feet in the new world. The pieces stay in them until Guynorman has had a look (reborn/KitchenTable), where
     * the story of the first town is still on its way there with them; anywhere else they sink out of sight now.
     */
    public static void up(ServerPlayer p) { if (!toTheTable(p)) over(p); }
    private static boolean toTheTable(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        return server != null && !SHOWN.containsKey(p.getUUID()) && Reborn.running(server) && Reborn.at(server, Beat.TOWN) && Reborn.waitsFor(server, p.getUUID());
    }

    /** Out of it all: they sink out of sight. */
    public static void over(ServerPlayer p) {
        if (!on(p)) return;
        SHOWN.remove(p.getUUID());
        NewWorldData data = NewWorldData.get(p.getServer());
        if (p.getUUID().equals(data.wounded())) data.wounded(null, -1);
        PacketDistributor.sendToAllPlayers(new BladeWoundsPayload(p.getUUID(), -1));
    }

    private static void give(ServerPlayer p, long from, boolean show) {
        if (show) SHOWN.put(p.getUUID(), from);
        else NewWorldData.get(p.getServer()).wounded(p.getUUID(), from);
        idle = 0;
        PacketDistributor.sendToAllPlayers(new BladeWoundsPayload(p.getUUID(), from));
    }

    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    private static long dried(ServerPlayer p) { return Math.max(0, now(p.getServer()) - DRIED); }

    /** Whether {@code p} is in any of the scenes they are worn through. */
    private static boolean inThem(ServerPlayer p) { return LastCut.watching(p) || BlackHole.held(p) || Landfall.falling(p) || Cutscenes.showing(p) || toTheTable(p); }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        UUID id = NewWorldData.get(event.getServer()).wounded();
        // (Offline, they keep them: they come back to where they were.)
        ServerPlayer p = id == null ? null : event.getServer().getPlayerList().getPlayer(id);
        if (p == null || inThem(p)) idle = 0;
        else if (++idle >= LEFT) over(p);
    }

    /** Before the hole or the fall takes them up again: this client knows nothing yet. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        SHOWN.forEach((id, from) -> PacketDistributor.sendToPlayer(p, new BladeWoundsPayload(id, from)));
        NewWorldData data = NewWorldData.get(p.getServer());
        if (data.wounded() != null) PacketDistributor.sendToPlayer(p, new BladeWoundsPayload(data.wounded(), data.woundedAt()));
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { SHOWN.clear(); idle = 0; }
}
