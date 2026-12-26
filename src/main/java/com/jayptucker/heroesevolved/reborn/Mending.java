package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.MendPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.MendGeometry.Line;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.VillageTickets;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Supper in Peter's barn, and that night in his shop: the end of Volume Two, Chapter Two (docs/volume-two-chapter-two.md, "Supper"). {@link MendGeometry} has
 * its beats and {@code client/reborn/MendFilm} is the film. It is in two halves, because it is in two places: while it is dark between them everybody is taken
 * to the second, and it goes on once that is there on every screen. Whoever of the story is in it is each screen's own; the players are really there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Mending {
    private static final String HELD = "mending";
    /** How near the barn's door is near enough. */
    static final double REACH = 14;
    /** It is supper from here, and until here it is still that night. */
    static final int EVENING = 12_600, LATE = 22_800;
    private static @Nullable Scene scene;

    private static final class Scene {
        final ServerLevel world;
        final Site barn, shop;
        final boolean show;
        /** By their seats: whoever has Aurora's, whoever has Sunborn's (or nobody), and everybody else. */
        final List<ServerPlayer> seats = new ArrayList<>();
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final Set<UUID> ready = new HashSet<>();
        int half = MendPayload.BARN, t = -1;

        Scene(ServerLevel world, Site barn, Site shop, List<ServerPlayer> everyone, boolean show) {
            this.world = world;
            this.barn = barn;
            this.shop = shop;
            this.show = show;
            List<ServerPlayer> left = new ArrayList<>(everyone);
            for (var power : List.of(NewPowers.AURORA, NewPowers.SUNBORN)) {
                ServerPlayer has = left.stream().filter(p -> NewPowers.wields(p, power)).findFirst().orElse(null);
                left.remove(has);
                seats.add(has);
            }
            seats.addAll(left);
        }
        int others() { return seats.size() - 2; }
        /** Where the {@code i}th of them sits. */
        Vec3 seat(int i) {
            int n = Math.min(MendGeometry.SEATS, others());
            return i == 0 ? MendGeometry.seat(MendGeometry.AURORAS) : i == 1 ? MendGeometry.seat(MendGeometry.SUNBORNS) : i - 2 < n ? MendGeometry.seat(MendGeometry.other(i - 2, n)) : MendGeometry.behind(i - 2 - n);
        }
        float round(int i) { return i == 0 ? MendGeometry.AURORAS : i == 1 ? MendGeometry.SUNBORNS : i - 2 < MendGeometry.SEATS ? MendGeometry.other(i - 2, Math.min(MendGeometry.SEATS, others())) : -1; }
        MendPayload payload() {
            return new MendPayload(half, world.getGameTime() + 1, MendPayload.Place.of(barn), MendPayload.Place.of(shop), seats.stream().map(p -> p == null ? -1 : p.getId()).toList());
        }
    }

    private Mending() {}

    public static boolean playing() { return scene != null; }
    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Which half of it plays, and how far into that it is; or -1. */
    public static int ticks() { return scene == null ? -1 : scene.t; }
    public static boolean inShop() { return scene != null && scene.half == MendPayload.SHOP; }

    static @Nullable Site barn(ServerLevel world) { Barn.Spot at = FirstTown.barn(world); return at == null ? null : new Site(at.origin(), at.turn()); }
    static @Nullable Site shop(ServerLevel world) { PictureHouse.Spot at = Reunion.spot(world); return at == null ? null : new Site(at.origin(), at.turn()); }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    static boolean evening(ServerLevel world) { long hour = Math.floorMod(world.getDayTime(), Days.DAY); return hour >= EVENING && hour < LATE; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (scene != null) {
            if (!scene.show && step(scene)) played(server);
            return;
        }
        if (server.getTickCount() % 20 != 9 || !Reborn.running(server) || !Reborn.at(server, Beat.WORN)) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || !evening(world)) return;
        Site barn = barn(world), shop = shop(world);
        if (barn == null || shop == null) return;
        Vec3 door = barn.point(7.5, 1, 2.5);
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 6; i++) spots.add(barn.cell(5 + i % 3 * 2, 1, 6 + i / 3 * 2));
        if (!Gathering.here(world, "supper", door, REACH, spots, NightCall.name(Role.PETER_OLD), NightCall.voice(Role.PETER_OLD),
                "Theresa's made supper. We're having it in the barn, so he isn't on his own. Will you come?")) return;
        List<ServerPlayer> round = Gathering.round(world, door, REACH + 4);
        Gathering.stop();
        if (!Cutscenes.on(Cutscene.MENDS)) { over(server, round); return; }
        begin(new Scene(world, barn, shop, round, false));
    }

    // ------------------------------------------------------------------
    // It plays
    // ------------------------------------------------------------------

    private static void begin(Scene s) {
        scene = s;
        VillageTickets.hold(s.world, s.shop.cell(6, 6, 6), HELD);
        // (Shown before its time, there is nothing of his in the barn yet, and it is put there on nobody's screen but theirs.)
        if (!s.show) Bedside.lay(s.world, s.barn);
        for (int i = 0; i < s.seats.size(); i++) {
            ServerPlayer p = s.seats.get(i);
            if (p == null) continue;
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!s.show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            Gathering.put(p, s.world, MendGeometry.at(s.barn, s.seat(i)), MendGeometry.at(s.barn, MendGeometry.MIDDLE));
            s.watching.put(p.getUUID(), p);
        }
        tell(s);
    }
    private static void tell(Scene s) { MendPayload told = s.payload(); for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, told); }

    /** True once it is over. */
    private static boolean step(Scene s) {
        s.t++;
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        if (s.watching.isEmpty()) return true;
        if (s.half == MendPayload.SHOP) return s.t >= MendGeometry.SHOP_END;
        poses(s);
        for (Line l : MendGeometry.LINES) if (l.at() == s.t) says(s, l);
        if (s.t == MendGeometry.BARN_END) for (int i = 0; i < s.seats.size(); i++) {
            // It is dark. They are upstairs in his shop, where the lens doesn't look.
            ServerPlayer p = s.seats.get(i);
            if (p == null || !s.watching.containsKey(p.getUUID())) continue;
            ArmPosePayload.clear(p);
            Gathering.put(p, s.world, MendGeometry.at(s.shop, MendGeometry.watches(i)), MendGeometry.at(s.shop, MendGeometry.EYES));
        }
        if (s.t > MendGeometry.BARN_END + 4 && (s.ready.containsAll(s.watching.keySet()) || s.t >= MendGeometry.BARN_END + MendGeometry.WAITS - 10)) {
            s.half = MendPayload.SHOP;
            s.t = -1;
            tell(s);
        }
        return false;
    }
    /** {@code p}'s screen has the shop on it. */
    public static void ready(ServerPlayer p) { if (scene != null && scene.half == MendPayload.BARN && scene.t >= MendGeometry.BARN_END) scene.ready.add(p.getUUID()); }

    private static void poses(Scene s) {
        List<Float> passes = MendGeometry.passes(s.others(), s.seats.get(0) != null, s.seats.get(1) != null);
        for (int i = 0; i < s.seats.size(); i++) {
            ServerPlayer p = s.seats.get(i);
            float round = s.round(i);
            if (p == null || round < 0 || !s.watching.containsKey(p.getUUID())) continue;
            ArmPose now = pose(i, passes.indexOf(round), passes.size(), s.t);
            if (s.t == 0 || now != pose(i, passes.indexOf(round), passes.size(), s.t - 1)) ArmPosePayload.show(p, now, MendGeometry.BARN_END + 20);
        }
    }
    /** What whoever sits {@code i}th does at {@code t}, the plate being with them as the {@code nth} of {@code of}. */
    static ArmPose pose(int i, int nth, int of, int t) {
        int comes = MendGeometry.reaches(nth, of) - 4;
        if (nth > 0 && t >= comes && t < comes + 36) return ArmPose.RB_PASSES;
        if (t >= MendGeometry.BETWEEN + 4 && i < 2) return i == 0 ? ArmPose.RB_TO_RIGHT : ArmPose.RB_TO_LEFT;
        return ArmPose.RB_FLOOR;
    }
    private static void says(Scene s, Line l) {
        Speech.cut(s.watching.values());
        Role who = switch (l.who()) { case PETER -> Role.PETER_OLD; case CLAIRE -> Role.CLAIRE_FALLEN; case THERESA -> Role.THERESA; };
        for (ServerPlayer p : s.watching.values()) Speech.voice(p, NightCall.name(who), who == Role.THERESA ? 108 : who == Role.CLAIRE_FALLEN ? 112 : NightCall.voice(who), Component.literal(l.text()), false);
    }

    // ------------------------------------------------------------------
    // It is over
    // ------------------------------------------------------------------

    private static void played(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return;
        List<ServerPlayer> all = s.seats.stream().filter(java.util.Objects::nonNull).toList();
        List<ServerPlayer> there = List.copyOf(s.watching.values());
        stop();
        for (int i = 0; i < there.size(); i++) out(there.get(i), i);
        over(server, all);
    }
    /** Outside his shop, on the porch. */
    private static void out(ServerPlayer p, int i) {
        ServerLevel world = NewWorld.world(p.server);
        OldPeter.Shop shop = world == null || p.level() != world ? null : OldPeter.shop(world);
        if (shop != null) Gathering.put(p, world, NightCall.porch(world, shop, i), Vec3.atBottomCenterOf(shop.doorway()).add(Vec3.atLowerCornerOf(shop.out().getNormal()).scale(9)));
    }
    private static void over(MinecraftServer server, List<ServerPlayer> all) {
        for (ServerPlayer p : all) if (!p.hasDisconnected()) Reborn.credit(p, Deed.SUPPED);
        Reborn.go(server, Beat.MENDING);
        // It is the morning after.
        ServerLevel clock = server.overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, Days.DAY);
        if (hour > 11_000 && hour < 23_600) { clock.setDayTime(now - hour + Days.DAY + 400); server.forceTimeSynchronization(); }
    }
    static void stop() {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        VillageTickets.release(HELD);
        for (ServerPlayer p : s.watching.values()) if (!p.hasDisconnected()) { ArmPosePayload.clear(p); PacketDistributor.sendToPlayer(p, MendPayload.STOP); }
        Speech.cut(s.watching.values());
    }
    /** {@code p} has skipped it: it goes on for the others, and is over once everybody has. */
    public static void skipped(ServerPlayer p) {
        if (scene == null || scene.watching.remove(p.getUUID()) == null) return;
        ArmPosePayload.clear(p);
        Speech.cut(List.of(p));
        // (Nobody is left standing in his bedroom.)
        if (!scene.show && (scene.half == MendPayload.SHOP || scene.t >= MendGeometry.BARN_END)) out(p, scene.seats.indexOf(p));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; }

    /** What supper waits for, for the console; or "". */
    static String describe(MinecraftServer server) {
        if (scene != null) return scene.show ? "" : scene.half == MendPayload.SHOP ? "Peter has the page" : "they are at it";
        ServerLevel world = NewWorld.world(server);
        return world == null || !Reborn.at(server, Beat.WORN) ? "" : evening(world) ? "waits for everybody at his barn's door" : "waits for the evening";
    }
    /** For the console: supper is over, whether anybody was at it or not. */
    static String skip(MinecraftServer server) {
        if (scene != null && scene.show) return "Somebody is being shown it.";
        if (scene != null) { scene.watching.clear(); return "Supper is over."; }
        ServerLevel world = NewWorld.world(server);
        Site barn = world == null || !Reborn.at(server, Beat.WORN) ? null : barn(world);
        if (barn == null) return "There is no supper yet: go to \"" + Beat.WORN.says + "\" first.";
        over(server, Gathering.round(world, barn.point(7.5, 1, 2.5), REACH + 4));
        return "Supper is over.";
    }

    /** Shown to one player, for its own sake: in his barn, if there is one. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;

        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || barn(world) == null || shop(world) == null ? "this world has no first town" : playing() ? "it is happening now" : null;
        }
        @Override public @Nullable BlockPos where(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            Site barn = world == null ? null : barn(world);
            return barn == null ? null : barn.cell(7, 1, 6);
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            Site barn = world == null ? null : barn(world);
            if (barn != null) Cutscenes.place(p, world, barn.point(7.5, 1, 6.5), 0, 0);
        }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            Site barn = barn(world), shop = shop(world);
            if (barn == null || shop == null) return;
            s = new Scene(world, barn, shop, List.of(p), true);
            Mending.begin(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) { if (scene == s) stop(); s = null; }
    }
}
