package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.NineFifteenGeometry.*;

/**
 * The end of the red lamp's tunnel (docs/the-nine-fourteen.md, "Nine-fifteen"): the 9:14 has arrived with nobody in it, and everybody who was in it comes out of the
 * dust to where Hugh is standing. {@code client/reborn/NineFifteenFilm} is the film and {@link NineFifteenGeometry} has its beats. Whoever was in there comes out with
 * them, and stands there once it is over ({@code dungeon/Tunnel.beaten}).
 */
public final class NineFifteen {
    private static @Nullable Scene scene;

    private static final class Scene {
        final Run run;
        final boolean show;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        @Nullable LighthousePayload told;
        int t = -1;
        Scene(Run run, boolean show) { this.run = run; this.show = show; }
    }

    private NineFifteen() {}

    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static boolean playing() { return scene != null; }
    public static int ticks() { return scene == null ? -1 : scene.t; }

    private static Vec3 corner(Run run) { return Vec3.atLowerCornerOf(run.corner); }
    /** Where the {@code i}th of them ends up. */
    public static Vec3 stands(Vec3 corner, int i) { Comes c = round(i); return at(corner, c.out(), 0, c.aside()); }

    /** It has arrived: {@code round} are the ones who were in there with him. */
    public static void begin(Run run, List<ServerPlayer> round) { begin(run, round, false); }
    private static void begin(Run run, List<ServerPlayer> winners, boolean show) {
        if (scene != null || winners.isEmpty() || !show && !Cutscenes.on(Cutscene.NINE_FIFTEEN)) return;
        // (Whoever has Redshift is first: they carried her, and they are the ones right behind her.)
        List<ServerPlayer> round = new ArrayList<>(winners);
        ServerPlayer runs = round.stream().filter(p -> BossLocks.has(p, NewPowers.REDSHIFT)).findFirst().orElse(null);
        if (runs != null) { round.remove(runs); round.addFirst(runs); }
        Scene s = scene = new Scene(run, show);
        // (The one who has been stood there waiting is in it.)
        RedLamp.leave();
        // (He may still be asking somebody how fast they are.)
        Speech.cut(round);
        Vec3 corner = corner(run);
        for (int i = 0; i < round.size(); i++) {
            ServerPlayer p = round.get(i);
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, run.level, stands(corner, i), at(corner, HUGH, 0, 0));
            s.watching.put(p.getUUID(), p);
        }
        s.told = new LighthousePayload(LighthousePayload.NINE_FIFTEEN, run.level.getGameTime() + 1, run.corner, Optional.empty(), -1, -1, runs == null ? -1 : runs.getId(), round.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : round) PacketDistributor.sendToPlayer(p, s.told);
    }
    /** {@code p} sees it too, though they aren't in it: a preview's lens. */
    public static void shows(ServerPlayer p) { if (scene != null && scene.told != null) PacketDistributor.sendToPlayer(p, scene.told); }
    /** Each tick of it (his fight's own clock, or the console's); true once it is over, or if there is no film. */
    public static boolean tick() {
        Scene s = scene;
        if (s == null) return true;
        s.t++;
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.run.level);
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        for (Line l : List.of(LATE, KNOW)) if (s.t == l.at()) {
            Role who = l.hers() ? Role.NELL : Role.HUGH;
            // (He answers her as she says it, and not when a box would have done with her.)
            Speech.cut(s.watching.values());
            for (ServerPlayer p : s.watching.values()) Speech.voice(p, Component.literal(who.display).withStyle(who.color), StoryActorEntity.voice(who), Component.literal(l.text()), false);
        }
        // (Nobody is saying anything over the arm.)
        if (s.t == BRICKS) Speech.cut(s.watching.values());
        if (s.t < ENDS && !s.watching.isEmpty()) return false;
        stop();
        return true;
    }
    /** Whatever plays of it stops. */
    public static void stop() {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        for (ServerPlayer p : s.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, LighthousePayload.STOP);
        Speech.cut(s.watching.values());
    }
    /** {@code p} has skipped it: it goes on for the others, and is over once everybody has. */
    public static void skipped(ServerPlayer p) { if (scene != null && scene.watching.remove(p.getUUID()) != null) Speech.cut(List.of(p)); }

    /** Shown to one player, for its own sake: at the tunnel, if there is one. */
    public static final class Showing implements Rehearsal {
        @Override public @Nullable String refuses(ServerPlayer p) {
            Run run = Dungeons.run(Tunnel.NAME);
            return run == null ? "no tunnel stands in this world yet" : playing() || run.fight() != null ? "somebody is fighting in it" : null;
        }
        @Override public @Nullable BlockPos where(ServerPlayer p) { Run run = Dungeons.run(Tunnel.NAME); return run == null ? null : BlockPos.containing(run.world(TunnelGeometry.DOORSTEP.x, TunnelGeometry.DOORSTEP.y, TunnelGeometry.DOORSTEP.z)); }
        @Override public void set(ServerPlayer p) { Run run = Dungeons.run(Tunnel.NAME); if (run != null) Cutscenes.place(p, run.level, stands(corner(run), 0), 90, 0); }
        @Override public void begin(ServerPlayer p) { Run run = Dungeons.run(Tunnel.NAME); if (run != null) NineFifteen.begin(run, List.of(p), true); }
        @Override public boolean tick(ServerPlayer p, int t) { return NineFifteen.tick(); }
        @Override public void end(ServerPlayer p) { if (scene != null && scene.show) stop(); }
    }
}
