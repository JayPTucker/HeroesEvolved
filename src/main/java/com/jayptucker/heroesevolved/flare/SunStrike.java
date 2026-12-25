package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SunStrikePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.Girders;
import com.jayptucker.heroesevolved.reborn.Reborn;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The day the new world's sun is struck ({@link StrikeGeometry}). The black hole put everyone down a little before the wave that hit the
 * sun as they crossed ({@code endgame/hole/DriftGeometry}) got there, so they fall under a whole sun, and see it struck from the ground:
 * <ul>
 *   <li><b>In the story</b> it is part of Lily's tour ({@link Girders}): that scene says when, and it has happened once the scene has.</li>
 *   <li><b>In a world without it</b> (no first town, or the story switched off) it comes by itself, by day, {@link #ALONE} ticks after
 *   somebody first lands.</li>
 * </ul>
 * Everyone in the new world hears it and sees it in their own sky, wherever they are. Whether it has happened is {@link FlareWatch#struck}.
 * Nobody says whose light it was.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SunStrike {
    /** With no story to bring it, it comes once somebody has been in the new world for this long: a day of it. */
    static final int ALONE = 24_000;
    /** The hours it may come in by itself: a high sun, and daylight left to look at it. */
    private static final int FROM = 2_000, TO = 9_000;

    /** The new world's tick of the bang, or -1 with none on; and whether the sun is struck by it for good, or by the scene it is part of. */
    private static long bang = -1;
    private static boolean lasts;

    private SunStrike() {}

    /** Whether it is on, or about to be. */
    public static boolean on() { return bang >= 0; }

    /** The bang is at the new world's tick {@code at}: everyone there is told. {@code byItself}: nothing else will say that it has happened. */
    public static void begin(ServerLevel world, long at, boolean byItself) {
        bang = Math.max(0, at);
        lasts = byItself;
        for (ServerPlayer p : world.players()) show(p, bang);
    }

    /** One player sees it by themselves, from {@code at} (a showing: it hasn't happened for anyone). */
    public static void show(ServerPlayer p, long at) { PacketDistributor.sendToPlayer(p, new SunStrikePayload(true, at)); }
    /** And no longer does. */
    public static void hide(ServerPlayer p) { PacketDistributor.sendToPlayer(p, SunStrikePayload.OFF); }

    /** It is called off, and hasn't happened: the scene it was part of broke off. */
    public static void stop(MinecraftServer server) {
        bang = -1;
        ServerLevel world = NewWorld.world(server);
        if (world != null) world.players().forEach(SunStrike::hide);
        SolarFlare.syncAll(server);
    }

    /** The scene it was part of is past it, for good: what is left of it to see goes on. */
    public static void done(MinecraftServer server) { SolarFlare.syncAll(server); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        if (on()) {
            long t = world.getGameTime() - bang;
            if (t == StrikeGeometry.HIT + 1) {
                if (lasts) FlareWatch.strike(server);
                SolarFlare.syncAll(server);
                HeroesEvolved.LOGGER.info("The new world's sun has been struck");
            }
            // (Counted from the world's own clock: a server that stalled may have gone past the tick itself.)
            else if (t > StrikeGeometry.HIT + 1 && lasts && !FlareWatch.struck(server)) { FlareWatch.strike(server); SolarFlare.syncAll(server); }
            if (t > StrikeGeometry.LENGTH) bang = -1;
            return;
        }
        if (server.getTickCount() % 20 != 3 || Reborn.on(server) || FlareWatch.struck(server) || FlareWatch.turned(server) || world.players().isEmpty()) return;
        if (!FlareWatch.get(server).waited(20)) return;
        long hour = world.getDayTime() % 24_000;
        if (hour >= FROM && hour < TO && !world.isRaining()) begin(world, world.getGameTime() + 20, true);
    }

    /** Whoever comes in while it is on sees the rest of it. */
    private static void late(ServerPlayer p) { if (on() && p.level().dimension() == NewWorld.WORLD) show(p, bang); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) late(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) late(p); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { bang = -1; lasts = false; }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** The console: it comes now, for everyone in the new world; again, if it has. */
    public static String now(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) return "Nobody is in the new world.";
        if (Girders.ticks() >= 0) return "Lily's tour is showing it now.";
        if (FlareWatch.turned(server)) return "The flare is turned: the sun has healed. Reset it first.";
        boolean again = FlareWatch.struck(server);
        begin(world, world.getGameTime() + 10, true);
        return again ? "It happens again: a whole sun, then the blow. The sun was struck already." : "The bang is in half a second, and the sun is struck for good.";
    }

    /** The console: it hasn't happened. */
    public static String undo(MinecraftServer server) {
        if (on()) stop(server);
        FlareWatch.whole(server);
        SolarFlare.syncAll(server);
        return FlareWatch.struck(server) ? "It is still struck: " + (FlareWatch.counting(server) ? "the flare's countdown runs. Reset that first." : "the story is past it. Take the story back to Lily's tour first.")
                : "The sun is whole. It is struck on Lily's tour" + (Reborn.on(server) ? "." : ", or here, where there is no story, by itself in a day.");
    }
}
