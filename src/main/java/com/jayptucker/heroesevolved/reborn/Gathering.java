package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.admin.AdminJump;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Getting everyone to a scene of Volume Two, Chapter One (docs/volume-two-chapter-one.md, "Everyone has to be there"): a
 * scene that is ready asks {@link #here} each second until it says yes. Whoever the story waits for ({@link Reborn#cast}) and
 * is somewhere else in the new world gets one question in the box, "be there?", and <b>nobody is moved without saying yes</b>.
 * They aren't asked again about the same scene until {@link #due}, however often they come and go: the Journal and the tracker say where to be.
 * Somebody who is away altogether holds the scene up, as the Journal says, until an admin takes them off the list.
 *
 * <p><b>A scene that takes particular powers ({@link Team.Quest}) waits only for the people who have them</b> (decided,
 * 2026-12-23). The others are asked too, and it holds on {@link #GRACE} ticks for whoever could still come, no longer.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Gathering {
    /** Somebody this near is on their way in: they are asked only if they still aren't there after {@link #WALK_IN} ticks. */
    private static final double NEARLY = 48;
    private static final int WALK_IN = 20 * 15;
    /** How long a scene whose own people are there waits for the rest of them. */
    static final int GRACE = 20 * 25;
    /** How long those there are left to wait before they are told whom it takes. */
    private static final int TELLS = 20 * 5;
    /** Someone hurt this lately is busy: they are asked once it is over. */
    private static final int FIGHTING = 100;

    /** A yes is good for this long: whoever is taken there is still expecting it. */
    private static final int GOOD = 20 * 15;

    /** When each was last asked to the scene that asks now (never forgotten because they looked in on it), and when they said yes. */
    static final Map<UUID, Long> ASKED = new HashMap<>();
    private static final Map<UUID, Long> COMING = new HashMap<>();
    private static final Set<UUID> LATER = new HashSet<>();
    /** The questions still open. */
    private static final Map<UUID, Dialogue.Talk> OPEN = new HashMap<>();
    /** Since when a scene has had its own people, or has had somebody there and not them; or -1. */
    private static long ready = -1, lacking = -1;
    /** When each of those nearly there was first seen. */
    private static final Map<UUID, Long> NEAR = new HashMap<>();
    private static String scene = "";

    private Gathering() {}

    /** Whether the story may call somebody again now whom it last called at {@code last} (server ticks; null for never): the server sets how long that is. */
    static boolean due(@Nullable Long last, long now) {
        if (last == null) return true;
        int minutes = HeroesEvolvedConfig.COMMON.newWorldStoryCallMinutes.get();
        return minutes > 0 && now - last >= minutes * 60L * 20;
    }

    /**
     * Whether everyone the story waits for is within {@code reach} of {@code at}. Asks those who aren't {@code question}, in
     * {@code name}'s words, and brings whoever says yes to one of {@code spots}, facing {@code at}. {@code id} names the scene.
     */
    static boolean here(ServerLevel world, String id, Vec3 at, double reach, List<BlockPos> spots, Component name, int voice, String question) {
        return here(world, id, null, at, reach, spots, name, voice, question);
    }
    /** The same, for a scene that takes the people of {@code quest} and nobody else: it is ready when they are there. */
    static boolean here(ServerLevel world, String id, @Nullable Team.Quest quest, Vec3 at, double reach, List<BlockPos> spots, Component name, int voice, String question) {
        // (The console is taking them somewhere else, and has only just called this off.)
        if (AdminJump.leaving()) return false;
        if (!scene.equals(id)) { stop(); scene = id; }
        MinecraftServer server = world.getServer();
        boolean all = true, coming = false;
        for (UUID who : Reborn.cast(server).keySet()) {
            ServerPlayer p = Bearer.online(server, who);
            if (p != null && near(p, world, at, reach)) { COMING.remove(who); NEAR.remove(who); LATER.remove(who); shut(who); continue; }
            all = false;
            if (p == null || !p.isAlive() || p.isSpectator() || p.level() != world || CutsceneGuard.watching(p)) { missed(who); continue; }
            if (!LATER.contains(who)) coming = true;
            long now = server.getTickCount();
            Long yes = COMING.get(who);
            if (yes != null && now - yes < GOOD) { COMING.remove(who); bring(p, world, at, reach, spots); continue; }
            missed(who);
            if (Dialogue.of(p) != null || !due(ASKED.get(who), now) || p.tickCount - p.getLastHurtByMobTimestamp() < FIGHTING && p.getLastHurtByMob() != null) continue;
            if (p.position().distanceToSqr(at) > NEARLY * NEARLY) NEAR.remove(who);
            else if (now - NEAR.computeIfAbsent(who, k -> now) < WALK_IN) continue;
            ASKED.put(who, now);
            LATER.remove(who);
            // (An answer is for the scene that asked: by the time they give it, another may be asking.)
            OPEN.put(who, Dialogue.start(p, p, Speech.NO_FACE, name, voice, new Dialogue.Script().ask(question, null,
                    Dialogue.option("Yes. Take me there.", then -> then.then(() -> { if (scene.equals(id)) COMING.put(who, (long) server.getTickCount()); })),
                    Dialogue.option("Not yet.", then -> then.then(() -> { if (scene.equals(id)) LATER.add(who); }))), null));
        }
        if (quest == null) return all && !Reborn.cast(server).isEmpty();
        List<ServerPlayer> there = round(world, at, reach);
        long now = server.getTickCount();
        if (!Team.enough(server, there, quest)) {
            ready = -1;
            if (there.isEmpty()) lacking = -1;
            else if (lacking < 0) lacking = now;
            else if (now - lacking > TELLS) Team.may(server, there, quest);
            return false;
        }
        lacking = -1;
        if (ready < 0) ready = now;
        return all || !coming || now - ready > GRACE;
    }
    /** A yes nobody could act on in time doesn't count as an answer: they are asked again as soon as they can come. */
    private static void missed(UUID who) { if (COMING.remove(who) != null) ASKED.remove(who); }
    private static void shut(UUID who) { Dialogue.Talk open = OPEN.remove(who); if (open != null) Dialogue.end(open); }
    /** Nobody is being asked to anything any more, and a question still open is taken back. */
    static void stop() { List.copyOf(OPEN.keySet()).forEach(Gathering::shut); clear(); }
    private static void clear() { ASKED.clear(); COMING.clear(); OPEN.clear(); NEAR.clear(); LATER.clear(); ready = lacking = -1; scene = ""; }

    static boolean near(ServerPlayer p, ServerLevel world, Vec3 at, double reach) {
        // (Somebody an admin is showing a scene to is only there for that.)
        return p.isAlive() && !p.isSpectator() && p.level() == world && !Cutscenes.showing(p) && Math.abs(p.getY() - at.y) < 5 && p.position().distanceToSqr(at) <= reach * reach;
    }

    /** Everyone within {@code reach} who is in the new world, whether or not the story waits for them: they see the scene too. */
    static List<ServerPlayer> round(ServerLevel world, Vec3 at, double reach) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (near(p, world, at, reach)) out.add(p);
        out.sort(java.util.Comparator.comparingDouble(p -> p.position().distanceToSqr(at)));
        return out;
    }

    /** Puts {@code p} on the first of {@code spots} nobody stands on, or by the first of them. */
    private static void bring(ServerPlayer p, ServerLevel world, Vec3 at, double reach, List<BlockPos> spots) {
        BlockPos spot = spots.stream().filter(s -> world.players().stream().noneMatch(q -> q != p && q.position().distanceToSqr(Vec3.atBottomCenterOf(s)) < .6)).findFirst()
                .orElse(spots.isEmpty() ? BlockPos.containing(at) : spots.getFirst());
        put(p, world, Vec3.atBottomCenterOf(spot), at);
    }

    static void put(ServerPlayer p, ServerLevel world, Vec3 to, Vec3 look) {
        p.stopRiding();
        p.stopFallFlying();
        Vec3 d = look.subtract(to);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        p.teleportTo(world, to.x, to.y, to.z, yaw, 0);
        p.setPos(to);
        // (Head and body at once: the others' screens are told of them apart, and saw the one turn before the other.)
        p.setYRot(yaw);
        p.setXRot(0);
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        // (A scene may put somebody past a door the dungeon hasn't seen them come through, or past the line round Noonday.)
        com.jayptucker.heroesevolved.dungeon.Dungeons.rightly(p, to);
        NoonTower.rightly(p, to);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { clear(); }
}
