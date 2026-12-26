package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.CountedGeometry.Line;
import com.jayptucker.heroesevolved.reborn.CountedGeometry.Who;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The nine who were under the lighthouse come home, and are counted in outside Peter's shop (docs/volume-two-chapter-two.md, "The lighthouse with
 * no sea"). Lily drew every one of them for the board in the town hall. {@link CountedGeometry} has its beats and
 * {@code client/reborn/CountedFilm} is the film; the nine in it are each screen's own, and the server has none of them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CountedIn {
    private static @Nullable Scene scene;

    private static final class Scene {
        final ServerLevel world;
        final NightGeometry.Stage stage;
        final boolean show;
        final @Nullable StoryActorEntity peter, claire;
        final @Nullable ServerPlayer sun;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final List<ServerPlayer> everyone;
        /** Ticks since it began, and the last of its beats that has been played. */
        int t = -1, at = -1;

        Scene(ServerLevel world, NightGeometry.Stage stage, @Nullable StoryActorEntity peter, @Nullable StoryActorEntity claire, List<ServerPlayer> everyone, @Nullable ServerPlayer sun, boolean show) {
            this.world = world;
            this.stage = stage;
            this.peter = peter;
            this.claire = claire;
            this.everyone = List.copyOf(everyone);
            this.sun = sun;
            this.show = show;
        }
        Vec3 on(double[] at) { return Supper.ground(world, CountedGeometry.at(stage, at[0], at[1], .1)); }
    }

    private CountedIn() {}

    public static boolean playing() { return scene != null; }
    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static int ticks() { return scene == null ? -1 : scene.t; }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (scene != null) {
            if (!scene.show && step(scene)) played(server);
            return;
        }
        if (server.getTickCount() % 20 != 14 || !Reborn.running(server) || !Reborn.at(server, Beat.MORNING) || Morning.playing()) return;
        ServerLevel world = NewWorld.world(server);
        OldPeter.Shop shop = world == null ? null : OldPeter.there(world);
        if (shop == null || !OldPeter.here(server)) return;
        Vec3 door = Vec3.atBottomCenterOf(shop.doorway());
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 6; i++) spots.add(BlockPos.containing(NightCall.porch(world, shop, i)));
        if (!Gathering.here(world, "counted", door, NightCall.REACH, spots, NightCall.name(Role.PETER_OLD), NightCall.voice(Role.PETER_OLD), "They're coming up the street. All of them. They've walked it. Come and stand with us, somebody ought to count them in.")) return;
        NightTown town = NightTown.of(world);
        if (town == null) return;
        List<ServerPlayer> round = Gathering.round(world, door, NightCall.REACH + 4);
        Gathering.stop();
        if (!Cutscenes.on(Cutscene.COUNTED)) { over(server, round); return; }
        begin(town, round);
    }
    static void begin(NightTown town, List<ServerPlayer> round) { begin(new Scene(town.world, town.stage, NightCall.peter(town), NightCall.claire(town), round, tenth(round), false)); }
    /** Whoever had been down there with them: it only ever took the one kind. */
    private static @Nullable ServerPlayer tenth(List<ServerPlayer> round) { return round.stream().filter(p -> NewPowers.wields(p, NewPowers.SUNBORN)).findFirst().orElse(null); }

    // ------------------------------------------------------------------
    // It plays
    // ------------------------------------------------------------------

    private static void begin(Scene s) {
        scene = s;
        Vec3 look = CountedGeometry.at(s.stage, 8, 0, 0);
        for (int i = 0; i < s.everyone.size(); i++) {
            ServerPlayer p = s.everyone.get(i);
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!s.show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            Gathering.put(p, s.world, s.on(CountedGeometry.round(i)), look);
            s.watching.put(p.getUUID(), p);
        }
        stands(s, s.peter, CountedGeometry.PETERS, look);
        stands(s, s.claire, CountedGeometry.CLAIRES, look);
        LighthousePayload told = new LighthousePayload(LighthousePayload.COUNTED, s.world.getGameTime() + 1, s.stage.shop(), Optional.of(s.stage), s.peter == null ? -1 : s.peter.getId(), s.claire == null ? -1 : s.claire.getId(),
                s.sun == null ? -1 : s.sun.getId(), s.everyone.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, told);
    }
    private static void stands(Scene s, @Nullable StoryActorEntity who, double[] on, Vec3 look) {
        if (who == null) return;
        who.place(s.on(on), 0);
        who.meet(look);
        who.pose(Pose.IDLE);
    }

    /** True once it is over. */
    private static boolean step(Scene s) {
        s.t++;
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        int to = (int) CountedGeometry.shows(s.t, s.sun != null);
        while (s.at < to) {
            s.at++;
            if (CountedGeometry.has(s.at, s.sun != null)) beat(s, s.at);
        }
        return s.watching.isEmpty() || s.t >= CountedGeometry.end(s.sun != null);
    }
    private static void beat(Scene s, int t) {
        for (Line l : CountedGeometry.lines()) if (l.at() == t) says(s, l);
        Vec3 her = CountedGeometry.at(s.stage, CountedGeometry.MARK, 0, 0);
        if (t == CountedGeometry.NOBODY - 10) { if (s.peter != null) s.peter.meet(her); if (s.claire != null) s.claire.meet(her); }
        // Neither of them says it. She looks at what she has in her hands; and then at him, and he doesn't look at her.
        if (t == CountedGeometry.NOBODY + 22 && s.claire != null) s.claire.face(CountedGeometry.at(s.stage, CountedGeometry.CLAIRES[0] + .7, CountedGeometry.CLAIRES[1], .55));
        if (t == CountedGeometry.NOBODY + 34 && s.peter != null) s.peter.face(CountedGeometry.at(s.stage, 1.2, CountedGeometry.PETERS[1] + .4, 0));
        if (t == CountedGeometry.NOBODY + 48 && s.claire != null && s.peter != null) s.claire.face(s.peter.getEyePosition());
        if (t == CountedGeometry.STILL + 10) for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) who.meet(CountedGeometry.at(s.stage, 8, 0, 0));
        // Whoever was the tenth goes and stands where the others did, behind their own page.
        if (s.sun != null && s.watching.containsKey(s.sun.getUUID())) {
            if (t == CountedGeometry.TENTH + CountedGeometry.IN + 2) Gathering.put(s.sun, s.world, s.on(new double[] {CountedGeometry.MARK, 0}), CountedGeometry.at(s.stage, 0, 0, 0));
            if (t == CountedGeometry.LAST + CountedGeometry.IN + 6) Gathering.put(s.sun, s.world, s.on(CountedGeometry.round(s.everyone.indexOf(s.sun))), CountedGeometry.at(s.stage, 8, 0, 0));
        }
    }
    private static void says(Scene s, Line l) {
        Speech.cut(s.watching.values());
        StoryActorEntity who = l.who() == Who.PETER ? s.peter : l.who() == Who.CLAIRE ? s.claire : null;
        if (who != null) { Speech.say(who, who.speakerName(), who.voice(), l.text(), false, s.watching.values()); return; }
        if (l.who() == Who.PETER || l.who() == Who.CLAIRE) return;
        Undercroft.Sleeper one = Undercroft.Sleeper.values()[CountedGeometry.nine(l.who())];
        for (ServerPlayer p : s.watching.values()) Speech.voice(p, one.said(), one.voice, Component.literal(l.text()), false);
    }

    // ------------------------------------------------------------------
    // It is over
    // ------------------------------------------------------------------

    private static void played(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return;
        List<ServerPlayer> all = s.everyone;
        stop();
        over(server, all);
    }
    private static void over(MinecraftServer server, List<ServerPlayer> all) {
        for (ServerPlayer p : all) if (!p.hasDisconnected()) Reborn.credit(p, Deed.COUNTED);
        Reborn.go(server, Beat.COUNTED);
        // (Whoever got here after dark has seen them come home in the morning, and it is.)
        ServerLevel clock = server.overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, Days.DAY);
        if (hour > 12_800 && hour < 23_600) { clock.setDayTime(now - hour + Days.DAY + 400); server.forceTimeSynchronization(); }
    }
    /** Whatever plays of it stops, and Peter and Claire have their own feet back. */
    private static void stop() {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        for (ServerPlayer p : s.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, LighthousePayload.STOP);
        Speech.cut(s.watching.values());
        if (s.show) return;
        OldPeter.lend(false);
        ClaireBack.lend(false);
        for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) who.pose(Pose.IDLE);
    }
    /** {@code p} has skipped it: it goes on for the others, and is over once everybody has. */
    public static void skipped(ServerPlayer p) { if (scene != null && scene.watching.remove(p.getUUID()) != null) Speech.cut(List.of(p)); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; }

    /** For the console: they are counted, whether anybody saw it or not. */
    static String skip(MinecraftServer server) {
        if (scene != null && scene.show) return "Somebody is being shown it.";
        if (scene != null) { scene.watching.clear(); return "They are counted."; }
        ServerLevel world = NewWorld.world(server);
        OldPeter.Shop shop = world == null || !Reborn.at(server, Beat.MORNING) ? null : OldPeter.shop(world);
        if (shop == null) return "There is nobody to count yet: go to \"" + Beat.MORNING.says + "\" first.";
        over(server, Gathering.round(world, Vec3.atBottomCenterOf(shop.doorway()), NightCall.REACH + 4));
        return "They are counted.";
    }

    /** Shown to one player, for its own sake: in the street, if there is one. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;

        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || OldPeter.shop(world) == null ? "this world has no first town" : playing() || NightCall.playing() ? "it is happening now" : null;
        }
        @Override public @Nullable BlockPos where(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            OldPeter.Shop shop = world == null ? null : OldPeter.shop(world);
            return shop == null ? null : shop.doorway();
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            OldPeter.Shop shop = world == null ? null : OldPeter.shop(world);
            if (shop != null) Cutscenes.place(p, world, NightCall.porch(world, shop, 0), shop.out().toYRot(), 0);
        }
        @Override public boolean ready(ServerPlayer p) { return NightTown.of(p.serverLevel()) != null; }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            NightTown town = NightTown.of(world);
            if (town == null) return;
            OldPeter.away(true);
            ClaireBack.lend(true);
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(true);
            Vec3 at = town.stage.peters(1, 0, .1);
            s = new Scene(world, town.stage, StoryActorEntity.spawn(world, Role.PETER_OLD, at, 0, HeroesEvolved.MOD_ID + "_shown"), StoryActorEntity.spawn(world, Role.CLAIRE_FALLEN, at, 0, HeroesEvolved.MOD_ID + "_shown"), List.of(p), p, true);
            CountedIn.begin(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s == null) return;
            if (scene == s) stop();
            for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) who.discard();
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(false);
            ClaireBack.lend(false);
            OldPeter.away(false);
            s = null;
        }
    }
}
