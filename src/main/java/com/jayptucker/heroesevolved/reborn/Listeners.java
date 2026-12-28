package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who got to the crash site first (docs/volume-two-chapter-two.md, "The crash site and the reunion"): Endborn, standing quite still
 * among the burnt trees, listening. Somebody who comes near, or strikes one, is what they were listening for, and they all turn at
 * once. A seam stands open in the crater behind them ({@link SeamEntity}), and while it does, another of them steps out of it now
 * and then: shut it, then see to the ones who are here.
 * <ul>
 *   <li>It takes Worldwalking ({@link Team.Quest#CRASH}), and nobody gets nearer than {@link CrashGeometry#KEEP} without.</li>
 *   <li>With nobody left standing there it is as if it hadn't begun, and they are listening again.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Listeners {
    /** The flag of {@link RebornData}: nothing is left there but whoever is behind the tree. */
    static final String WON = "crash:won";
    /** They are there to be seen from this near, and gone past that. */
    private static final double SEEN = 100, GONE = 130;
    /** Whoever comes this near to one of them, or to the crater, is heard. */
    private static final double HEARS = 13, CRATER = 16;
    /** The most of them at once; how long until the first steps out of the seam and between that and the next, in ticks; how long the seam swells first. */
    static final int MOST = 6, FIRST = 110, EVERY = 240, SWELLS = 24;
    /** Nobody has stood there for this long: it is over for now. */
    private static final int LEFT = 20 * 12;
    static final String HELD = "reborn:listeners";
    /** One of them that strays further than this from the crater comes back to it. */
    private static final double STRAYS = 58;

    private enum Doing { NOTHING, LISTENING, FIGHT }
    private static Doing doing = Doing.NOTHING;
    private static final List<EndbornEntity> PACK = new ArrayList<>();
    private static @Nullable SeamEntity seam;
    private static int age, next, alone, came;
    /** Whoever has stood in it: they are remembered for it even if they are down when the last of them falls. */
    private static final Map<UUID, ServerPlayer> FOUGHT = new LinkedHashMap<>();

    private Listeners() {}

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    public static boolean fighting() { return doing == Doing.FIGHT; }
    static boolean won(MinecraftServer server) { return Reborn.from(server, Beat.CLAIRE) || RebornData.get(server).flag(WON); }
    static @Nullable SeamEntity seam() { return seam != null && seam.isAlive() && !seam.isRemoved() ? seam : null; }
    /** Those of them still on their feet. */
    static List<EndbornEntity> alive() { return PACK.stream().filter(e -> e.isAlive() && !e.isRemoved()).toList(); }

    static AABB box(CrashGeometry.Place place) { return AABB.ofSize(Vec3.atCenterOf(place.crater()), CrashGeometry.CRATER * 2, 1, CrashGeometry.CRATER * 2); }
    private static double off(CrashGeometry.Place place, Vec3 at) { return KeepOut.off(box(place), at, 24, 80); }
    /** Everybody near enough to it to be there together. */
    static List<ServerPlayer> round(ServerLevel world, CrashGeometry.Place place) { return KeepOut.round(world, box(place), 24, 80, CrashGeometry.ROUND); }

    /** Whether {@code p} is in the middle of it ({@code mission/Missions}): from the moment they turn round until the last is down. */
    public static boolean in(ServerPlayer p) {
        CrashGeometry.Place place = doing == Doing.FIGHT ? CrashSite.place(p.server) : null;
        return place != null && p.level() == NewWorld.world(p.server) && off(place, p.position()) <= CrashGeometry.ROUND;
    }

    /** What the tracker says while they are after the smoke. */
    static String track(MinecraftServer server) {
        if (won(server)) return "Somebody is behind that tree";
        if (doing != Doing.FIGHT) return Beat.FALL.track;
        SeamEntity open = seam();
        return open != null && open.open() ? "Shut the seam in the crater" : "Bring down the rest of them";
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        CrashGeometry.Place place = world == null || !Reborn.at(server, Beat.FALL) || !CrashSite.dug(server) || won(server) ? null : CrashSite.place(server);
        if (place == null) { if (doing != Doing.NOTHING) stop(); return; }
        step(world, place);
    }

    static void step(ServerLevel world, CrashGeometry.Place place) {
        MinecraftServer server = world.getServer();
        int now = server.getTickCount();
        if (now % 5 == 0) bars(world, place);
        if (doing == Doing.NOTHING) {
            if (now % 10 == 0 && world.isPositionEntityTicking(place.crater()) && nearest(world, place, SEEN) != null) listen(world, place);
            return;
        }
        if (doing == Doing.LISTENING) {
            if (now % 5 != 0) return;
            ServerPlayer near = nearest(world, place, GONE);
            if (near == null) { stop(); return; }
            heard(world, place);
            return;
        }
        fight(world, place);
    }

    private static boolean counts(ServerPlayer p) { return p.isAlive() && !p.isSpectator() && !p.isCreative() && !CutsceneGuard.watching(p); }
    private static @Nullable ServerPlayer nearest(ServerLevel world, CrashGeometry.Place place, double within) {
        ServerPlayer best = null;
        for (ServerPlayer p : world.players()) if (p.isAlive() && !p.isSpectator() && off(place, p.position()) <= within && (best == null || off(place, p.position()) < off(place, best.position()))) best = p;
        return best;
    }

    /** Nobody comes near without the people it takes, until it has begun: then whoever is in it stays in it. */
    private static void bars(ServerLevel world, CrashGeometry.Place place) {
        if (doing == Doing.FIGHT) return;
        List<ServerPlayer> round = round(world, place);
        if (Team.enough(world.getServer(), round, Team.Quest.CRASH)) return;
        for (ServerPlayer p : round) {
            if (p.isCreative() || off(place, p.position()) > CrashGeometry.KEEP) continue;
            Vec3 to = KeepOut.outside(world, box(place), p.position(), place.at(CrashGeometry.CRATER + 1, 0), CrashGeometry.KEEP + 2);
            KeepOut.put(world, p, to, p.getYRot() + 180, Vec3.ZERO);
            Team.refuse(p, Team.Quest.CRASH);
        }
    }

    // ------------------------------------------------------------------
    // Listening
    // ------------------------------------------------------------------

    /** They stand there, bent to it, and the seam is open behind them. */
    private static void listen(ServerLevel world, CrashGeometry.Place place) {
        PACK.clear();
        FOUGHT.clear();
        int people = Math.max(1, (int) world.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && off(place, p.position()) <= SEEN).count());
        for (int i = 0; i < Math.min(CrashGeometry.LISTEN.length, 2 + people); i++) {
            EndbornEntity e = one(world, CrashSite.stand(world, place, CrashGeometry.LISTEN[i]), i % 3 == 2 ? Kind.HAULER : Kind.STRIDER);
            if (e == null) continue;
            // All of them the same way: at the trees where something breathes.
            face(e, place.at(CrashGeometry.TREE));
            e.act(Act.LURK);
        }
        seam = SeamEntity.stand(world, CrashSite.stand(world, place, CrashGeometry.SEAM), (1 + .5F * (people - 1)) * MobScaling.scaleFor(MobScaling.average(world.players().stream().filter(p -> off(place, p.position()) <= SEEN).toList())).health());
        doing = Doing.LISTENING;
        age = 0;
    }
    private static @Nullable EndbornEntity one(ServerLevel world, Vec3 at, Kind kind) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(world);
        if (e == null) return null;
        e.kind(kind).ofScene();
        e.moveTo(at.x, at.y, at.z, 0, 0);
        MobScaling.keepPace(e);
        if (!world.addFreshEntity(e)) return null;
        PACK.add(e);
        return e;
    }
    private static void face(EndbornEntity e, Vec3 to) {
        Vec3 d = to.subtract(e.position());
        e.turned((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
    }

    /** Whether somebody has been heard: near one of them or near the crater; or one of them was struck, or looked at too long. */
    private static void heard(ServerLevel world, CrashGeometry.Place place) {
        ServerPlayer by = null;
        for (ServerPlayer p : world.players()) {
            if (!counts(p)) continue;
            if (off(place, p.position()) < CRATER - CrashGeometry.CRATER || alive().stream().anyMatch(e -> e.distanceToSqr(p) < HEARS * HEARS)) { by = p; break; }
        }
        SeamEntity open = seam();
        if (by == null && (alive().stream().anyMatch(e -> e.act() != Act.LURK) || open == null || open.getHealth() < open.getMaxHealth())) by = nearest(world, place, GONE);
        if (by != null && Team.enough(world.getServer(), round(world, place), Team.Quest.CRASH)) turn(world, place, by);
    }

    /** Every one of them turns round at once. */
    static void turn(ServerLevel world, CrashGeometry.Place place, ServerPlayer by) {
        doing = Doing.FIGHT;
        // (With all of them dead and home again the wood was let go of before they had been given up, and everybody in it with it: it was won.)
        CrashSite.hold(world, place, HELD);
        age = alone = came = 0;
        next = FIRST;
        for (EndbornEntity e : alive()) { face(e, by.position()); e.wake(by); if (e.getTarget() == null) e.setTarget(by); }
        Vec3 at = Vec3.atCenterOf(place.crater());
        world.playSound(null, at.x, at.y + 2, at.z, SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 3, .55F);
        CameraShakePayload.sendAround(world, at, 40, .25F, 14);
        Nights.tell(round(world, place), Component.translatable("reborn.heroesevolved.crash.turn"));
        told(world.getServer());
    }
    private static void told(MinecraftServer server) { server.getPlayerList().getPlayers().forEach(Reborn::tell); }

    // ------------------------------------------------------------------
    // The fight
    // ------------------------------------------------------------------

    private static void fight(ServerLevel world, CrashGeometry.Place place) {
        MinecraftServer server = world.getServer();
        age++;
        List<EndbornEntity> alive = alive();
        SeamEntity open = seam();
        boolean shut = open == null || !open.open();
        if (age % 10 == 0) {
            List<ServerPlayer> standing = round(world, place).stream().filter(Listeners::counts).toList();
            standing.forEach(p -> FOUGHT.put(p.getUUID(), p));
            alone = standing.isEmpty() ? alone + 10 : 0;
            if (alone >= LEFT) { stop(); return; }
            for (EndbornEntity e : alive) {
                if (off(place, e.position()) > STRAYS) e.setPos(CrashSite.stand(world, place, CrashGeometry.LISTEN[Math.floorMod(e.getId(), CrashGeometry.LISTEN.length)]));
                if (e.getTarget() == null || !e.getTarget().isAlive()) standing.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(e))).ifPresent(e::setTarget);
            }
        }
        if (!shut) {
            if (age == next - SWELLS && alive.size() < MOST) open.swell();
            if (age >= next) {
                if (alive.size() < MOST) out(world, open);
                next = age + EVERY;
            }
        } else if (next > 0) {
            // It has shut: nobody else is coming.
            next = -1;
            Nights.tell(round(world, place), Component.translatable("reborn.heroesevolved.crash.shut"));
            told(server);
        }
        if (shut && alive.isEmpty()) win(world, place);
    }

    /** Another of them steps out of it. */
    private static void out(ServerLevel world, SeamEntity from) {
        EndbornEntity e = one(world, from.position(), ++came % 3 == 0 ? Kind.HAULER : Kind.STRIDER);
        if (e == null) return;
        ServerPlayer near = world.getNearestPlayer(from, 60) instanceof ServerPlayer p ? p : null;
        if (near != null) face(e, near.position());
        e.act(Act.WATCH);
        e.setTarget(near);
        world.playSound(null, from.getX(), from.getY(), from.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.4F, .6F);
        if (came == 1) Nights.tell(round(world, CrashSite.place(world.getServer())), Component.translatable("reborn.heroesevolved.crash.more"));
    }

    static void win(ServerLevel world, CrashGeometry.Place place) {
        MinecraftServer server = world.getServer();
        round(world, place).forEach(p -> FOUGHT.put(p.getUUID(), p));
        // (Whoever died in it and came back is somebody new by now.)
        FOUGHT.forEach((id, p) -> { ServerPlayer now = server.getPlayerList().getPlayer(id); Reborn.credit(now == null ? p : now, Deed.CRASH); });
        RebornData.get(server).flag(WON, true);
        for (ServerPlayer p : round(world, place)) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.crash.quiet").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        clear();
        told(server);
    }

    /** Everything of it is gone, as if nobody had come. */
    static void stop() {
        alive().forEach(EndbornEntity::discard);
        if (seam != null) seam.discard();
        clear();
    }
    private static void clear() {
        VillageTickets.release(HELD);
        doing = Doing.NOTHING;
        PACK.clear();
        FOUGHT.clear();
        // (One that is drawing shut sees itself out.)
        seam = null;
        age = next = alone = came = 0;
    }

    static String describe(MinecraftServer server) {
        if (won(server)) return "won";
        SeamEntity open = seam();
        return switch (doing) {
            case NOTHING -> "nobody is near";
            case LISTENING -> alive().size() + " listening";
            case FIGHT -> alive().size() + " Endborn, the seam is " + (open != null && open.open() ? Math.round(100 * open.getHealth() / open.getMaxHealth()) + "% open" : "shut");
        };
    }
    static final String QUIET = "Nothing is left at the crash site but whoever is behind the tree.";
    /** The console: it is as if they had been beaten. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        CrashGeometry.Place place = CrashSite.place(server);
        if (world == null || place == null || !Reborn.at(server, Beat.FALL) || won(server)) return "There is nobody to beat at the crash site.";
        alive().forEach(EndbornEntity::discard);
        if (seam() != null) seam().shut();
        win(world, place);
        return QUIET;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { clear(); }
}
