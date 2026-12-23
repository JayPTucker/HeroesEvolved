package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.GrimePayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The dirt and blood on whoever fell into the new world (docs/the-new-world.md; the user, December 22, 2026: "similar
 * dust/debris on them for 1 Minecraft day after they land ... the same dirt and blood on them that everyone has during the
 * intro story"): from the moment they strike, for {@link #DAY} ticks, whatever they do meanwhile (die, leave, change
 * world). A night slept through counts. Everything that asks who is dirty, and how dirty still, asks here. Kept in
 * {@link NewWorldData}, told to everyone, drawn by {@code render/LastDayGrimeLayer}, the Last Day's own.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Grime {
    /** How long it stays (ticks): one Minecraft day. Over the last {@link #GOING} of it what is left goes. */
    public static final int DAY = 24_000, GOING = 1_200;
    /** How long the blood takes to dry, from red to brown. */
    public static final int DRIES = 6_000;
    /** The console's showings of a landing: never saved. By player, since when (game time). */
    private static final Map<UUID, Long> SHOWN = new HashMap<>();

    private Grime() {}

    // ------------------------------------------------------------------
    // How much of it is left (the drawing's own sums, by its age in ticks)
    // ------------------------------------------------------------------

    /** How much of the dirt is on them still, 1 to 0: half of it falls off through the day, then the rest. */
    public static float dirt(float age) { return (1 - .5F * Mth.clamp(age / (DAY - GOING), 0, 1)) * left(age); }

    /** How much of the blood is on them still, 1 to 0. */
    public static float blood(float age) { return (1 - .25F * Mth.clamp(age / (DAY - GOING), 0, 1)) * left(age); }

    /** How dry the blood is, 0 to 1. */
    public static float dry(float age) { return Mth.clamp(age / DRIES, 0, 1); }

    private static float left(float age) { return Mth.clamp((DAY - age) / GOING, 0, 1); }

    // ------------------------------------------------------------------
    // Who has it on them
    // ------------------------------------------------------------------

    /** Ticks since {@code p} got it on them, or -1 if they are clean. */
    public static long age(ServerPlayer p) {
        Long from = from(p.getServer(), p.getUUID());
        return from == null || now(p.getServer()) - from >= DAY ? -1 : now(p.getServer()) - from;
    }

    /** {@code p} has just struck the ground: they are covered in it. {@code show}: only in the console's showing. */
    static void struck(ServerPlayer p, boolean show) {
        if (show) SHOWN.put(p.getUUID(), now(p.getServer()));
        else NewWorldData.get(p.getServer()).grimy(p.getUUID(), now(p.getServer()));
        tell(p.getServer(), p.getUUID());
    }

    /** The console's showing is over: what it put on them is gone, and what they really had is back. */
    static void shown(ServerPlayer p) { if (SHOWN.remove(p.getUUID()) != null) tell(p.getServer(), p.getUUID()); }

    /** The console washes it off {@code p}, or covers them in it as if they had just landed. */
    public static String toggle(ServerPlayer p) {
        String name = p.getGameProfile().getName();
        if (age(p) >= 0) { clean(p); return name + " is clean again."; }
        struck(p, false);
        return name + " is covered in dirt and blood, as after the fall. It wears off in a day.";
    }

    static void clean(ServerPlayer p) {
        NewWorldData.get(p.getServer()).clean(p.getUUID());
        tell(p.getServer(), p.getUUID());
    }

    /** How many have it on them, for the console, or null if nobody has. */
    static String status(MinecraftServer server) {
        int n = NewWorldData.get(server).grimy().size();
        return n == 0 ? null : n + " still in the dirt and blood of the fall";
    }

    private static Long from(MinecraftServer server, UUID id) {
        Long shown = SHOWN.get(id);
        return shown != null ? shown : NewWorldData.get(server).grimy().get(id);
    }

    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    private static GrimePayload of(MinecraftServer server, UUID id) {
        Long from = from(server, id);
        return new GrimePayload(id, from != null, from == null ? 0 : from);
    }

    private static void tell(MinecraftServer server, UUID id) { PacketDistributor.sendToAllPlayers(of(server, id)); }

    /** Once a second: whoever's day is over is clean. */
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        NewWorldData data = NewWorldData.get(server);
        for (Map.Entry<UUID, Long> e : Map.copyOf(data.grimy()).entrySet()) {
            if (now(server) - e.getValue() < DAY) continue;
            data.clean(e.getKey());
            tell(server, e.getKey());
        }
    }

    /** A night slept through is that much of their day gone. Before anyone moves the clock ({@link NewWorld#slept}). */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void slept(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        passed(level.getServer(), event.getNewTime() - level.getDayTime());
    }

    /** {@code ticks} of the day went by at once, for everyone. */
    static void passed(MinecraftServer server, long ticks) {
        NewWorldData data = NewWorldData.get(server);
        if (ticks <= 0) return;
        for (Map.Entry<UUID, Long> e : Map.copyOf(data.grimy()).entrySet()) {
            data.grimy(e.getKey(), e.getValue() - ticks);
            tell(server, e.getKey());
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        MinecraftServer server = p.getServer();
        for (UUID id : NewWorldData.get(server).grimy().keySet()) PacketDistributor.sendToPlayer(p, of(server, id));
        for (UUID id : SHOWN.keySet()) PacketDistributor.sendToPlayer(p, of(server, id));
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { SHOWN.clear(); }
}
