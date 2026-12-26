package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.LeavingGeometry.*;

/**
 * Out of town (docs/volume-two-chapter-one.md): Lily turns to the street so that everybody looks at her, and behind her
 * everyone runs after Peter, past the last lamp and into the wheat. {@link LeavingGeometry} is its shape; this moves the people in it, brings
 * the evening on, and sets everyone down at his barn, where he has something to say ({@link BarnNight#arrived}). Whoever skips it is there at
 * once; so is everyone with it switched off.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Leaving {
    /** The hour they come to the barn: the sun is on the edge of the field. */
    static final int DUSK = 12_600;
    private static final String KEY = "reborn:leaving";

    private static @Nullable Run run;

    private Leaving() {}

    private static final class Run {
        final ServerLevel world;
        final PictureHouse.Spot spot;
        final Way way;
        final List<BlockPos> places;
        final @Nullable StoryActorEntity lily, peter;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        final Ground ground;
        int t = -1;

        Run(ServerLevel world, PictureHouse.Spot spot, Barn.Spot barn, @Nullable StoryActorEntity lily, @Nullable StoryActorEntity peter, List<ServerPlayer> everyone, boolean show) {
            this.world = world;
            this.spot = spot;
            places = List.of(barn.lamp(), barn.bend(), barn.door());
            way = Way.of(places);
            this.lily = lily;
            this.peter = peter;
            this.everyone = everyone;
            this.show = show;
            ground = new Ground(world, way, spot, everyone.size());
            for (ServerPlayer p : everyone) watching.put(p.getUUID(), p);
        }
        int out() { return LeavingGeometry.out(way, spot.at(1, 0, 0).subtract(spot.at(0, 0, 0))); }
        int looks() { return LeavingGeometry.looks(everyone.size()); }
        Vec3 at(Vec3 in) { return spot.at(in.x, in.y, in.z); }
        /** Where the {@code i}th is at {@code t}. */
        Vec3 place(int i, float t) { return ground.place(i, t); }
    }

    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return run != null && run.watching.containsKey(p.getUUID()); }
    static boolean playing() { return run != null; }
    /** Ticks into it, or -1. */
    public static int ticks() { return run == null ? -1 : run.t; }
    /** Whether they can get through the piece they are in without going through anything. */
    static boolean clear() { return run == null || run.ground.clear(piece(Math.max(0, run.t))); }

    /** The way there and the barn are loaded from now, so that nobody runs into the edge of the world. */
    static void ready(ServerLevel world, PictureHouse.Spot spot) {
        Barn.Spot barn = FirstTown.barn(world);
        if (barn == null) return;
        BlockPos door = barn.door(), bend = barn.bend();
        VillageTickets.hold(world, bend, KEY + ":town", 5);
        VillageTickets.hold(world, new BlockPos((bend.getX() + door.getX()) / 2, bend.getY(), (bend.getZ() + door.getZ()) / 2), KEY + ":way", 5);
        VillageTickets.hold(world, door.relative(barn.facing(), 16), KEY + ":barn", 6);
    }
    static void loose() { for (String part : new String[] {":town", ":way", ":barn"}) VillageTickets.release(KEY + part); }

    /** They go. */
    static void begin(ServerLevel world, PictureHouse.Spot spot, List<ServerPlayer> who) {
        MinecraftServer server = world.getServer();
        Barn.Spot barn = FirstTown.barn(world);
        if (run != null || who.isEmpty()) return;
        // A town whose land had no room for his barn: they lay low where they like, and he has his shop open again in the morning.
        if (barn == null) { Reborn.go(server, Beat.SHOP); return; }
        ready(world, spot);
        Lily.lend(true);
        OldPeter.lend(true);
        run = new Run(world, spot, barn, Lily.actor(), OldPeter.actor(), List.copyOf(who), false);
        for (ServerPlayer p : who) { com.jayptucker.heroesevolved.time.intro.TimeIntroService.suspendPowers(p); LastCut.down(p); p.closeContainer(); }
        if (!Cutscenes.on(Cutscene.LEAVING)) { over(run); return; }
        send(run);
    }

    private static void send(Run r) {
        List<Integer> people = new ArrayList<>(r.everyone.stream().map(ServerPlayer::getId).toList());
        GirdersPayload film = GirdersPayload.leaving(r.world.getGameTime() + 1, r.spot, r.lily == null ? -1 : r.lily.getId(), r.peter == null ? -1 : r.peter.getId(), people, r.places);
        for (ServerPlayer p : r.watching.values()) PacketDistributor.sendToPlayer(p, film);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (run != null) { if (step(run)) over(run); return; }
        // Whoever never ran it (they were away, or the server stopped in the middle of the street) has only to get there.
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 9 || Girders.playing() || !Reborn.at(server, Beat.GIRDERS)) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || FirstTown.plan(world) == null) return;
        Barn.Spot barn = FirstTown.barn(world);
        // (Nor is there anywhere to get to in a town whose land had no room for one.)
        if (barn == null) { Reborn.go(server, Beat.SHOP); return; }
        if (world.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && Reborn.cast(server).containsKey(p.getUUID()) && p.blockPosition().closerThan(barn.door(), 14))) Reborn.go(server, Beat.BARN);
    }

    /** One tick of it; true once it is over for everyone. */
    private static boolean step(Run r) {
        r.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != r.world);
        if (r.watching.isEmpty()) return true;
        int t = ++r.t, piece = piece(t);
        for (int i = 0; i < r.everyone.size(); i++) {
            ServerPlayer p = r.everyone.get(i);
            if (!r.watching.containsKey(p.getUUID())) continue;
            p.resetFallDistance();
            LastCut.down(p);
            Vec3 now = r.place(i, t);
            // In the dark they are moved to where the next piece starts.
            if (t == 0 || piece > 0 && t == TO[piece - 1] + 1) {
                Vec3 ahead = r.place(i, FROM[piece] + 4), from = r.place(i, FROM[piece]);
                Gathering.put(p, r.world, from, ahead);
            } else if (t >= FROM[piece] && t < END - 1) PowerCombos.glide(p, now, r.place(i, t + 1));
            if (t >= FROM[piece]) p.setSprinting(piece != LOOK || i != r.looks() || t < FROM[LOOK] + RUNS_ON);
        }
        if (!r.show && t == TO[LAMP] + 2) evening(r.world);
        two(r, t);
        return t >= END;
    }

    /** Lily before the street, and then small at the end of it; and Peter, who knows the way. */
    private static void two(Run r, int t) {
        int out = r.out();
        if (r.lily != null) {
            if (t == 0) {
                r.lily.place(r.at(LILY), 0);
                r.lily.face(r.at(LILY.add(-4 * out, 1.6, -3)));
                r.lily.pose(Pose.PLEAD);
            }
            if (t == 10) r.lily.say("I'm fine! It missed me! A rope went!", true, r.watching.values(), null);
            if (t >= TO[LAMP] + 2) {
                // She looks after them until there is nobody to see; and then goes home.
                int gone = t - FROM[LOOK] - SHE_TURNS;
                double s = SHE_STANDS - SHE_WALKS * Math.max(0, gone);
                Vec3 ahead = r.way.ahead(s).scale(gone < 0 ? 1 : -1);
                if (t == TO[LAMP] + 2) r.lily.pose(Pose.IDLE);
                r.lily.hang(stood(r.world, r.way.at(s, 0), ahead), Girders.yaw(ahead), 0);
            }
        }
        if (r.peter == null || t >= END - 1) return;
        if (t == 0) { r.peter.stopRiding(); r.peter.pose(Pose.RUN); }
        // (In the dark he is put where the next piece starts, like the rest of them.)
        int at = Math.max(t, FROM[piece(t)]);
        Vec3 now = r.ground.peter(at), next = r.ground.peter(at + 1);
        r.peter.hang(now, Girders.yaw(piece(at + 1) == piece(at) ? next.subtract(now) : now.subtract(r.ground.peter(at - 1))), 0);
    }

    /** The sun is going down as they come to the wheat: the evening is brought on for everybody, never the morning back. */
    private static void evening(ServerLevel world) {
        ServerLevel clock = world.getServer().overworld();
        long time = clock.getDayTime(), hour = Math.floorMod(time, 24_000L);
        if (hour >= DUSK) return;
        clock.setDayTime(time + DUSK - hour);
        // (Told at once: every screen is dark only for a moment, and hears the hour once a second.)
        world.getServer().forceTimeSynchronization();
    }

    private static void over(Run r) {
        run = null;
        if (r.show) return;
        MinecraftServer server = r.world.getServer();
        evening(r.world);
        for (ServerPlayer p : r.everyone) if (!p.hasDisconnected() && p.isAlive() && p.level() == r.world) arrive(r, p);
        loose();
        two(r);
        Lily.lend(false);
        OldPeter.lend(false);
        Reborn.go(server, Beat.BARN);
        BarnNight.arrived(r.world, r.everyone);
    }
    private static void two(Run r) {
        for (StoryActorEntity who : new StoryActorEntity[] {r.lily, r.peter}) if (who != null && who.isAlive()) { who.land(); who.pose(Pose.IDLE); }
    }

    /** {@code p} is at its door, with the way they came behind them. */
    private static void arrive(Run r, ServerPlayer p) {
        List<BlockPos> spots = FirstTown.marked(r.world, "barn_arrive");
        BlockPos door = r.places.getLast(), at = spots.isEmpty() ? door : spots.get(Math.max(0, r.everyone.indexOf(p)) % spots.size());
        if (p.position().distanceToSqr(Vec3.atBottomCenterOf(at)) < 2) return;
        PowerCombos.still(p);
        p.setSprinting(false);
        Barn.Spot barn = FirstTown.barn(r.world);
        Gathering.put(p, r.world, Vec3.atBottomCenterOf(at), Vec3.atBottomCenterOf(barn == null ? door : BarnNight.doors(barn)));
    }

    /** {@code p} skipped it on their screen: they are there. */
    public static void skipped(ServerPlayer p) {
        Run r = run;
        if (r == null || r.watching.remove(p.getUUID()) == null || r.show) return;
        arrive(r, p);
    }

    /** The console: it begins, or, begun, everyone is there. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot spot = world == null ? null : PictureHouse.spot(world);
        if (spot == null) return "This world has no first town.";
        if (run != null) {
            for (ServerPlayer p : run.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            over(run);
            return "They are at the barn.";
        }
        List<ServerPlayer> who = world.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
        if (who.isEmpty()) return "Nobody is in the new world.";
        begin(world, spot, who);
        return "They run for the barn.";
    }

    /** It is called off where it is (the console told the story something else). */
    static void stop() {
        Run r = run;
        if (r == null) return;
        run = null;
        for (ServerPlayer p : r.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        two(r);
        loose();
        Lily.lend(false);
        OldPeter.lend(false);
    }

    /** One player is shown it on their own ({@code cutscene/Cutscenes}): no hour is changed, and nobody else sees the two of them. */
    public static final class Showing implements Rehearsal {
        private @Nullable Run r;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || PictureHouse.spot(world) == null ? "this world has no first town" : FirstTown.barn(world) == null ? "this town has no barn" : playing() || Girders.playing() ? "it is happening now" : null;
        }
        @Override public BlockPos where(ServerPlayer p) { return BlockPos.containing(PictureHouse.spot(NewWorld.world(p.server)).at(8.5, 1, 1.5)); }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            PictureHouse.Spot spot = PictureHouse.spot(world);
            Leaving.ready(world, spot);
            Cutscenes.place(p, world, spot.at(8.5, 1, 1.5), 0, 0);
        }
        @Override public boolean ready(ServerPlayer p) { return PictureHouse.up(p.serverLevel()); }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot spot = PictureHouse.spot(world);
            Vec3 at = spot.at(15, 1, 2);
            String tag = HeroesEvolved.MOD_ID + "_shown";
            r = new Run(world, spot, FirstTown.barn(world), StoryActorEntity.spawn(world, Role.LILY, at, 0, tag), StoryActorEntity.spawn(world, Role.PETER_OLD, at, 0, tag), List.of(p), true);
            send(r);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return r == null || step(r); }
        @Override public void end(ServerPlayer p) {
            if (!playing()) loose();
            if (r == null) return;
            if (r.lily != null) r.lily.discard();
            if (r.peter != null) r.peter.discard();
            PowerCombos.still(p);
            p.setSprinting(false);
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            r = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (run != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { run = null; }
}
