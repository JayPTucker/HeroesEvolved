package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.keeper.KeeperMotion;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

/**
 * The end of the lighthouse's keeper (docs/relics-and-dungeons.md): nobody finishes him. He finds the glass by feel and sits down at it, and it is
 * morning, and he sees it. Nobody says a word in it. {@code client/reborn/MorningFilm} is the film; {@link KeeperMotion} has its beats. Whoever
 * was in his lamp room stands behind him, and the tower is theirs once it is over ({@code dungeon/Lighthouse.beaten}).
 */
public final class Morning {
    /** Night, for whoever it has been one for: the film ends it. */
    private static final int DUSK = 12_800, DAWN = 23_600;
    /** Where he sits down, from the middle of his floor: at the glass in the east, on this side of the stair. */
    public static final Vec3 SEAT = new Vec3(8.8, 0, -5.4);
    /** Where they stand for it: behind him, to both sides of where the lens looks past them. The first is the one the light finds. */
    private static final double[][] STAND = {{5.2, -7.4}, {5.4, -4.2}, {3.4, -7.9}, {2.7, -4.8}, {7, -8}, {1.6, -8.3}, {5.8, -8.8}, {1.2, -4.2}};

    private static @Nullable Scene scene;

    private static final class Scene {
        final Run run;
        final boolean show;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        @Nullable LighthousePayload told;
        int t = -1;
        Scene(Run run, boolean show) { this.run = run; this.show = show; }
    }

    private Morning() {}

    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static boolean playing() { return scene != null; }
    public static int ticks() { return scene == null ? -1 : scene.t; }

    /** The middle of his floor. */
    private static Vec3 middle(Run run) { return run.world(LighthouseGeometry.MX, LighthouseGeometry.LAMP + 1., LighthouseGeometry.MZ); }
    /** Where the {@code i}th of them stands. */
    public static Vec3 stands(Vec3 middle, int i) { double[] at = STAND[i % STAND.length]; return middle.add(at[0], 0, at[1]); }

    /** He is done: {@code round} are the ones up there with him. */
    public static void begin(Run run, List<ServerPlayer> round) { begin(run, round, false); }
    private static void begin(Run run, List<ServerPlayer> winners, boolean show) {
        if (scene != null || !show && !Cutscenes.on(Cutscene.MORNING)) return;
        // (Whoever has Sunborn is first: that is where the light goes at the end of it.)
        List<ServerPlayer> round = new ArrayList<>(winners);
        ServerPlayer sun = round.stream().filter(p -> BossLocks.has(p, NewPowers.SUNBORN)).findFirst().orElse(null);
        if (sun != null) { round.remove(sun); round.addFirst(sun); }
        Scene s = scene = new Scene(run, show);
        Vec3 middle = middle(run);
        for (int i = 0; i < round.size(); i++) {
            ServerPlayer p = round.get(i);
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, run.level, stands(middle, i), middle.add(SEAT));
            s.watching.put(p.getUUID(), p);
        }
        LighthousePayload told = s.told = new LighthousePayload(LighthousePayload.MORNING, run.level.getGameTime() + 1, BlockPos.containing(middle), Optional.empty(), -1, -1, sun == null ? -1 : sun.getId(), round.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : round) PacketDistributor.sendToPlayer(p, told);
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
        // (Behind the black at its end, and only if it was night: whoever climbed by day has had their morning.)
        if (!s.show && s.t == KeeperMotion.ENDS - 6) dawn(s.run.level);
        if (s.t < KeeperMotion.ENDS && !s.watching.isEmpty()) return false;
        stop();
        return true;
    }
    private static void dawn(ServerLevel level) {
        ServerLevel clock = level.getServer().overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, Days.DAY);
        if (hour > DUSK && hour < DAWN) clock.setDayTime(now - hour + DAWN);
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

    /** Shown to one player, for its own sake: in the lighthouse, if there is one. */
    public static final class Showing implements Rehearsal {
        @Override public @Nullable String refuses(ServerPlayer p) {
            Run run = Dungeons.run(Lighthouse.NAME);
            return run == null ? "no lighthouse stands in this world yet" : playing() || run.fight() != null ? "somebody is fighting in it" : null;
        }
        @Override public @Nullable BlockPos where(ServerPlayer p) { Run run = Dungeons.run(Lighthouse.NAME); return run == null ? null : BlockPos.containing(middle(run)); }
        @Override public void set(ServerPlayer p) { Run run = Dungeons.run(Lighthouse.NAME); if (run != null) Cutscenes.place(p, run.level, stands(middle(run), 0), -90, 0); }
        @Override public void begin(ServerPlayer p) { Run run = Dungeons.run(Lighthouse.NAME); if (run != null) Morning.begin(run, List.of(p), true); }
        @Override public boolean tick(ServerPlayer p, int t) { return Morning.tick(); }
        @Override public void end(ServerPlayer p) { if (scene != null && scene.show) stop(); }
    }
}
