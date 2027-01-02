package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminStory;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.network.LandfallPayload;
import com.jayptucker.heroesevolved.story.VolumeOne;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where a world begins (docs/the-new-world.md; the user, January 1, 2027: "for where players start, they technically will start from 2.0,
 * falling out of the sky with the loading screen when they start a new world, and everything happens from there").
 * <p>
 * A world made since then is marked as it is made ({@link #made}), and never has an old world: nothing of that is made ready, Volume One is
 * over in it with nobody having seen it ({@link #over}), and everyone who joins falls into the new one. What a fall needs isn't there yet in
 * the first minute of such a world (the first town is chosen, then the ground at each landing made), and the loading screen is the fall. So
 * they hang in an empty sky of its own meanwhile ({@link #SKY}), in which they see what they see as they fall: {@code client/newworld/LoadingFall}
 * goes on through the change of world.
 * <p>
 * A world from before is left as it is, until somebody has it begin again with the fall ({@link #begin}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Beginning {
    /** Nothing but sky, the new world's: where whoever is about to fall hangs until there is somewhere to fall to. */
    public static final ResourceKey<Level> SKY = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sky"));
    /** How high they hang there, and how far from each other. */
    private static final int HIGH = 280, APART = 400;
    /** The longest anybody hangs there: then they fall, whatever is ready (ticks). Choosing a town takes 90 s at most. */
    private static final int LONGEST = 20 * 180;

    /** Whether a world made now begins so by itself: not a test's or a preview's, which set their own stage. */
    private static boolean byItself = true;
    /** A world that begins so is being made in this game now: read by its client ({@code client/newworld/LoadingFall}), whose loading screen it is from the first. */
    private static volatile boolean making;
    /** Who hangs there, and for how many ticks. Kept as they are: a fake player is in no list. */
    private static final Map<ServerPlayer, Integer> HELD = new LinkedHashMap<>();

    private Beginning() {}

    /** Tests and previews. */
    public static void byItself(boolean now) { byItself = now; }

    /** Whether this world begins with the fall: everyone in it has come down out of the sky, or is about to. */
    public static boolean here(MinecraftServer server) { return NewWorldData.get(server).begins(); }

    /** Whether such a world is being made in this game, and its player doesn't see themselves fall yet (any thread); and now they do. */
    public static boolean making() { return making; }
    public static void seen() { making = false; }

    /** Whether {@code p} hangs in the sky, and there is nowhere for them to fall yet. */
    public static boolean held(ServerPlayer p) { return HELD.containsKey(p); }

    // ------------------------------------------------------------------
    // The world
    // ------------------------------------------------------------------

    /** A world is being made, and asks where its middle is. It is one of these: nobody will ever stand in its Overworld, so nothing is looked for or made there. */
    @SubscribeEvent
    public static void made(LevelEvent.CreateSpawnPosition event) {
        if (!byItself || VolumeOne.told() || !(event.getLevel() instanceof ServerLevel overworld) || overworld.dimension() != Level.OVERWORLD) return;
        MinecraftServer server = overworld.getServer();
        // (Its other levels aren't there yet.)
        if (!server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).containsKey(NewWorld.WORLD.location())) return;
        NewWorldData.get(server).begins(true);
        making = !server.isDedicatedServer();
        server.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, null);
        event.getSettings().setSpawn(new BlockPos(8, overworld.getSeaLevel() + 17, 8), 0);
        event.setCanceled(true);
        HeroesEvolved.LOGGER.info("This world begins with the fall");
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) { if (here(event.getServer())) over(event.getServer()); }

    /** Whether Volume One's story is at its end here. */
    public static boolean past(MinecraftServer server) { return EndData.get(server).completed && PeterData.get(server).crossed() && ClaireData.get(server).crossed(); }

    /**
     * Volume One is over, unseen and unpaid, and the world is as Volume Two's story finds it: Peter was brought home and Claire freed, and the black
     * hole has them since; Sylar is beaten, and time cracked. Nothing where somebody lived it.
     */
    public static void over(MinecraftServer server) {
        if (past(server)) return;
        EclipseSavedData.get(server.overworld()).passOver();
        WayBackData.get(server).win();
        if (!PeterData.taken(server)) PeterHome.remember(server, List.of());
        if (!ClaireData.get(server).freed()) ClaireData.get(server).freedOffstage();
        EndData end = EndData.get(server);
        end.stage = EndBattle.COMPLETE;
        end.checkpoint = 0;
        end.completed = true;
        end.changed();
        AdminStory.noDragon(server);
        TimeCrack.crack(server);
        PeterHome.crossed(server);
        ClaireHome.crossed(server);
    }

    /** The console: this world begins with the fall from now on, for whoever hasn't crossed yet, here or not. */
    public static String begin(MinecraftServer server) {
        if (NewWorld.world(server) == null) return "This server has no new world.";
        if (here(server)) return "This world begins with the fall already.";
        over(server);
        NewWorldData.get(server).begins(true);
        return "This world begins with the fall now. Everyone who hasn't crossed falls into the new world, those online at once: their old power and ender chest stay behind, and what they carry comes with them.";
    }

    // ------------------------------------------------------------------
    // Whoever comes into it
    // ------------------------------------------------------------------

    /** Whether {@code p} is still to come down. */
    private static boolean due(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        return here(server) && NewWorld.world(server) != null && !NewWorld.crossed(p) && !HoleData.get(server).holds(p.getUUID());
    }

    /** {@code p} joins: if they are still to come down they do, and nothing else begins for them. */
    static boolean join(ServerPlayer p) {
        if (!due(p)) return false;
        hold(p);
        return true;
    }

    /** {@code p} falls as soon as there is somewhere to; until then they hang in the sky. */
    static void hold(ServerPlayer p) {
        // The old world's waking never comes for them.
        p.setData(ModDataAttachments.BUNKER_AWOKEN, true);
        HELD.put(p, 0);
        // (Nobody is kept up there who needn't be.)
        if (LandingAhead.made(p)) { fall(p); return; }
        NewWorld.sunny(p);
        hang(p);
    }

    private static void hang(ServerPlayer p) {
        ServerLevel sky = p.getServer().getLevel(SKY);
        if (sky == null) return;
        double x = (p.getUUID().hashCode() & 255) * APART + .5;
        p.stopRiding();
        p.ejectPassengers();
        NewWorld.moving(p, () -> { p.teleportTo(sky, x, HIGH, .5, p.getYRot(), 0); if (p.level() == sky) p.absMoveTo(x, HIGH, .5, p.getYRot(), 0); });
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        LandfallPayload.send(p, LandfallPayload.WAITING, new Vec3(x, HIGH - 2 * NewWorldGeometry.EYES_LEAST, .5));
    }

    private static void fall(ServerPlayer p) {
        HELD.remove(p);
        // (With the fall switched off they are on the ground next, and there is nothing to go on from.)
        if (!Cutscenes.on(Cutscene.FALL) || !Cutscenes.on(Cutscene.LOADING)) LandfallPayload.send(p, LandfallPayload.DONE, p.position());
        if (!Crossing.began(p)) HeroesEvolved.LOGGER.error("{} couldn't fall into the new world", p.getGameProfile().getName());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer(), event.getServer().getPlayerList().getPlayers()); }

    static void tick(MinecraftServer server, List<ServerPlayer> online) {
        if (!here(server)) return;
        ServerLevel world = NewWorld.world(server);
        // The first town is chosen from the moment there is a world to put it in, whether anybody has come yet or not.
        if (world != null && !NewWorldData.get(server).any()) FirstTown.ready(world);
        // Whoever isn't in the new world yet by any other way (a death up there, a crossing undone) falls too.
        if (server.getTickCount() % 20 == 0) for (ServerPlayer p : online) if (p.isAlive() && p.tickCount > 20 && !held(p) && due(p)) hold(p);
        for (ServerPlayer p : List.copyOf(HELD.keySet())) {
            if (p.getServer() != server) continue;
            if (p.hasDisconnected() || p.isRemoved() || !p.isAlive() || !due(p)) { HELD.remove(p); if (!NewWorld.crossed(p)) LandingAhead.done(p.getUUID()); continue; }
            p.fallDistance = 0;
            if (HELD.merge(p, 1, Integer::sum) >= LONGEST || LandingAhead.made(p)) fall(p);
            // (Their own game holds them where they hang: should it not.)
            else if (p.level().dimension() == SKY && p.getY() < HIGH / 2.0) hang(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && held(p) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p && HELD.remove(p) != null) LandingAhead.done(p.getUUID()); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { HELD.clear(); making = false; }

    /** For the console. */
    static String status(MinecraftServer server) {
        if (!here(server)) return null;
        return "this world began with the fall" + (HELD.isEmpty() ? "" : "; about to fall: " + String.join(", ", HELD.keySet().stream().map(p -> p.getGameProfile().getName()).toList()));
    }
}
