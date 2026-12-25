package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.FeltGeometry;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * An awakening gives them away (the user, December 25, 2026: the Endborn mustn't let them "find out that they have powers and awaken
 * them"). The first new power that wakes in anybody is felt on the <i>Halcyon Drift</i>, and that night, just before Tomas, everybody
 * in the new world sees it: "Too late. One of them knows." Then they come ({@link Nights}).
 * <ul>
 *   <li><b>Once for the world,</b> whoever woke, and however many have since ({@link NightsData#felt}).</li>
 *   <li>Nobody is moved: their own eyes go dark, and come back ({@code client/newworld/FeltFilm}, on {@link FeltGeometry}'s beats).
 *   Nothing hurts them meanwhile. It is over once it has played out, or everyone has skipped it.</li>
 *   <li>It waits a little for whoever is in the middle of something (a talk, an awakening, a bed), and for no more than {@link #PATIENCE}.</li>
 *   <li>Everybody left in the middle of it: it plays again when somebody is back. Switched off, they come all the same.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Felt {
    /** How long it waits for somebody who is busy, and how long after it Tomas is out there (ticks). */
    static final int PATIENCE = 1_200, AFTER = 60;

    /** One playing of it: the story's, or the console's showing to one player ({@code show}), which counts for nothing. */
    private static final class Scene {
        final ServerLevel world;
        final boolean show;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        /** Somebody has seen all they are going to see of it. */
        boolean seen;
        int t = -1;
        Scene(ServerLevel world, boolean show) { this.world = world; this.show = show; }
    }
    private static @Nullable Scene scene;
    /** Since when it has been waiting for somebody, or -1; and when the last one was over. */
    private static long waits = -1, over = -1000;

    private Felt() {}

    // ------------------------------------------------------------------ questions

    static boolean playing() { return scene != null; }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into it, or -1 (tests, previews). */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    /** Whether it is still to come before the first visit: something has woken, and they haven't felt it yet. */
    static boolean due(NightsData data) { return data.felt < 0 && data.first < 0; }

    // ------------------------------------------------------------------ when

    /** Before the first visit, each time the night is looked at: plays it when it can. True once it is behind them, and Tomas may come. */
    static boolean told(ServerLevel world, NightsData data) {
        if (scene != null) return false;
        long now = world.getGameTime();
        // (He is out there already, or has been, or they have: its moment has gone by.)
        if (!due(data) || Tomas.here() || data.warned == Days.today(world)) return now - over >= AFTER;
        // (Nothing has woken in anybody, and they are coming all the same: there is nothing to feel.)
        if (!Sleepers.anyWoke(world.getServer()) || !Cutscenes.on(Cutscene.FELT)) return true;
        List<ServerPlayer> all = world.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList(), free = all.stream().filter(Felt::free).toList();
        if (free.size() < all.size()) {
            if (waits < 0) waits = now;
            if (now - waits < PATIENCE) return false;
        }
        waits = -1;
        if (!free.isEmpty()) play(world, free, false);
        return false;
    }
    /** Whether {@code p} can be shown it now. */
    private static boolean free(ServerPlayer p) {
        return !p.isSleeping() && Dialogue.of(p) == null && !CutsceneGuard.watching(p) && !PowerIntroService.isActive(p) && Dungeons.at(p.serverLevel(), p.position()) == null;
    }

    // ------------------------------------------------------------------ playing it

    private static void play(ServerLevel world, List<ServerPlayer> who, boolean show) {
        Scene s = scene = new Scene(world, show);
        long start = world.getGameTime() + 1 + FeltGeometry.CLOSES;
        for (ServerPlayer p : who) {
            TimeIntroService.suspendPowers(p);
            p.closeContainer();
            p.stopUsingItem();
            s.watching.put(p.getUUID(), p);
            PacketDistributor.sendToPlayer(p, GirdersPayload.felt(start, p.blockPosition()));
        }
        HeroesEvolved.LOGGER.info("The First feels one of them wake: {}", who.stream().map(p -> p.getGameProfile().getName()).toList());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { if (scene != null && !scene.show && step(scene)) played(scene); }

    /** One tick of it. True once it has played out, or nobody is left watching. */
    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world || !(p instanceof FakePlayer) && p.isRemoved());
        if (s.watching.isEmpty()) return true;
        for (ServerPlayer p : s.watching.values()) p.fallDistance = 0;
        return ++s.t >= FeltGeometry.LENGTH;
    }
    private static void played(Scene s) {
        scene = null;
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        if (s.show || s.watching.isEmpty() && !s.seen) return;
        over = s.world.getGameTime();
        NightsData data = NightsData.get(s.world.getServer());
        data.felt = Days.today(s.world);
        data.setDirty();
    }
    /** {@code p} has skipped it: they needn't wait for it, but Tomas still waits for the others. */
    public static void skipped(ServerPlayer p) { if (scene != null && scene.watching.remove(p.getUUID()) != null) scene.seen = true; }

    /** Whatever plays of it stops, and nobody has seen it (the console). */
    static boolean stop() {
        if (scene == null || scene.show) return false;
        for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        forget();
        return true;
    }
    static void forget() { scene = null; waits = -1; over = -1000; }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    /** It for one player, over wherever they stand. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) { return scene != null ? "it is playing for somebody now" : null; }
        @Override public void begin(ServerPlayer p) {
            if (scene != null) return;
            play(p.serverLevel(), List.of(p), true);
            s = scene;
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || scene != s || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s != null && scene == s) played(s);
            s = null;
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        }
    }
}
