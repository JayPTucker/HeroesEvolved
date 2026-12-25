package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rewrite the Moment. Tapped or held it is everybody's time ({@link TimeRewindDial}, {@link TimeRewindService}), as it always has been.
 * The other presses take back less, and cost less: in the air only the fall, at a sprint only the road, sneaking only you
 * ({@link SpaceTimeService#secondChance}), and right after a dodge only them ({@link TakeItBack}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Rewrites {
    /** The tier this opens at (Power Level 3, as every power's third move). */
    public static final int OPENS = 2;
    /** How much road, and how near it somebody has to be to lose a second as they come back down it. */
    static final int ROAD = 100, ROAD_TRAVEL = 18, FALL_TRAVEL = 14;
    static final double ROAD_SIDE = 2.4;
    /** How far below the edge they have to be for it to have been a fall, and how many at once can be sent back. */
    static final double FALLEN = 2;
    static final int THEM = 4;
    static final double THEM_REACH = 9;
    /** Forewarned: how long whoever hurt the team is remembered for, and what is remembered. */
    static final int WARNED = 200, KEEPS = 640;

    /** What a press takes back. */
    public enum Way { WORLD, FALL, ROAD, SELF, THEM, LOOPHOLE }
    private record Asked(ServerPlayer p, long at, Way way) {}
    private record Edge(ServerPlayer p, ResourceKey<Level> in, Vec3 at, float yaw, float pitch, long time) {}
    private record Blow(UUID by, long at) {}
    private record Warning(ServerPlayer p, long until) {}

    private static final Map<UUID, Asked> ASKED = new HashMap<>();
    private static final Map<UUID, Edge> EDGES = new HashMap<>();
    private static final Map<UUID, UUID> EXCEPT = new HashMap<>();
    private static final Map<UUID, Deque<Blow>> BLOWS = new HashMap<>();
    private static final Map<UUID, Warning> WARNED_OF = new HashMap<>();

    private Rewrites() {}

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    // ---- What this press is

    /** What a press now would take back. Worked out once a tick, so what it costs is what it does. */
    public static Way way(AbilityUseContext c) {
        ServerPlayer p = c.player();
        Asked asked = ASKED.get(p.getUUID());
        if (asked != null && asked.p == p && asked.at == now(p)) return asked.way;
        Way way = way(p, TimeMoves.how(c));
        ASKED.put(p.getUUID(), new Asked(p, now(p), way));
        return way;
    }
    private static Way way(ServerPlayer p, Press how) {
        if (SecondSelf.justFolded(p)) return Way.LOOPHOLE;
        return switch (how) {
            case DODGE -> them(p).isEmpty() ? Way.WORLD : Way.THEM;
            case SNEAK -> Way.SELF;
            case AIR -> edge(p) != null ? Way.FALL : Way.WORLD;
            case SPRINT -> road(p).size() > 1 ? Way.ROAD : Way.WORLD;
            default -> Way.WORLD;
        };
    }

    public static boolean canUse(AbilityUseContext c) {
        ServerPlayer p = c.player();
        if (p.isPassenger() || RewindTravel.travelling(p) || TimeRewindDial.dialing(p) || !TimeMoves.free(p)) return false;
        return switch (way(c)) {
            case WORLD -> TimeRewindService.canRewind(p, TimeRewindService.SHORTEST_SECONDS);
            case SELF -> SpaceTimeService.remembers(p) || none(p);
            default -> true;
        };
    }
    private static boolean none(ServerPlayer p) { TimeMoves.say(p, "time.heroesevolved.history"); return false; }

    /** Everything but the whole world's time, which {@code TimeManipulationAbility} starts on the dial. */
    public static boolean press(AbilityUseContext c) { return press(c.player(), way(c)); }
    /** By name (tests and previews). */
    public static boolean press(ServerPlayer p, Way way) {
        boolean done = switch (way) {
            case FALL -> fall(p);
            case ROAD -> road(p, road(p));
            case SELF -> SpaceTimeService.secondChance(p);
            case THEM -> them(p, them(p));
            case LOOPHOLE -> Techniques.find(p, ModAbilities.TIME_MANIPULATION_ID, "loophole") && SecondSelf.again(p);
            case WORLD -> false;
        };
        if (done) TimeMoves.used(p, way == Way.THEM ? Press.DODGE : Press.TAP);
        return done;
    }

    // ---- Only the fall

    /** The edge they came off, if they have fallen from it; or null. */
    private static Edge edge(ServerPlayer p) {
        Edge edge = EDGES.get(p.getUUID());
        return edge != null && edge.p == p && edge.in.equals(p.level().dimension()) && now(p) - edge.time <= TimeRewindBlocks.LONGEST_RETENTION_TICKS
                && edge.at.y - p.getY() >= FALLEN && !p.isFallFlying() && !p.getAbilities().flying && SpaceTimeService.safe(p, edge.at) ? edge : null;
    }

    private static boolean fall(ServerPlayer p) {
        Edge edge = edge(p);
        if (edge == null) return false;
        TimeMoves.pose(p, ArmPose.TIME_BACKFALL, FALL_TRAVEL);
        RewindTravel.send(p, edge.time - 1, FALL_TRAVEL, back -> {
            if (back == null) return;
            TimeMoves.put(back, edge.at, edge.yaw, edge.pitch);
            RewindTravel.arrive(back);
        });
        return true;
    }

    // ---- Only the road

    /** The way they came these last five seconds, newest first, while it was all in one place; empty when they have hardly moved. */
    private static List<TimeRewindPlayers.Point> road(ServerPlayer p) {
        List<TimeRewindPlayers.Point> road = new ArrayList<>();
        double way = 0;
        Vec3 last = p.position();
        for (TimeRewindPlayers.Point at : TimeRewindPlayers.path(p.getUUID(), now(p) - ROAD)) {
            if (!at.dimension().equals(p.level().dimension()) || at.at().distanceToSqr(last) > 24 * 24) break;
            way += at.at().distanceTo(last);
            last = at.at();
            road.add(at);
        }
        while (!road.isEmpty() && !SpaceTimeService.safe(p, road.getLast().at())) road.removeLast();
        return way < 3 ? List.of() : road;
    }

    /** Backwards down it, through whoever was behind them. */
    private static boolean road(ServerPlayer p, List<TimeRewindPlayers.Point> road) {
        if (road.size() < 2) return false;
        TimeMoves.pose(p, ArmPose.TIME_BACKPEDAL, ROAD_TRAVEL + 4);
        Set<LivingEntity> met = new HashSet<>();
        AABB all = p.getBoundingBox();
        for (TimeRewindPlayers.Point at : road) all = all.minmax(new AABB(at.at(), at.at()));
        List<LivingEntity> near = p.serverLevel().getEntitiesOfClass(LivingEntity.class, all.inflate(ROAD_SIDE), t -> SpaceTimeSkills.hostileTo(p, t));
        for (int i = 0; i < road.size(); i++) {
            Vec3 at = road.get(i).at();
            for (LivingEntity t : near) if (t.position().distanceToSqr(at) <= ROAD_SIDE * ROAD_SIDE && met.add(t))
                TimeMoves.after(p, 1 + i * ROAD_TRAVEL / road.size(), () -> { if (t.isAlive()) Seconds.take(p, t); });
        }
        TimeRewindPlayers.Point end = road.getLast();
        RewindTravel.send(p, road, ROAD_TRAVEL, back -> {
            if (back == null) return;
            TimeMoves.put(back, end.at(), end.yaw(), end.pitch());
            RewindTravel.arrive(back);
        });
        return true;
    }

    // ---- Only them

    /** Whoever just missed them, and up to three more who are after them. */
    private static List<LivingEntity> them(ServerPlayer p) {
        List<LivingEntity> them = new ArrayList<>();
        LivingEntity by = Press.evaded(p);
        if (by != null && by.level() == p.level() && by.distanceToSqr(p) < 24 * 24) them.add(by);
        StyleHits.foes(p, p.position(), THEM_REACH).stream().filter(t -> t != by && (t instanceof ServerPlayer || t instanceof Mob m && m.getTarget() == p))
                .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(THEM - them.size()).forEach(them::add);
        return them;
    }
    private static boolean them(ServerPlayer p, List<LivingEntity> them) {
        if (them.isEmpty()) return false;
        TimeMoves.pose(p, ArmPose.TIME_WIND, 16);
        them.forEach(t -> TakeItBack.back(p, t));
        return true;
    }

    // ---- Except You, Forewarned, and what the sword keeps

    /** The key went down on everyone's time: whoever they are looking at now can be left out of it. */
    public static void looking(ServerPlayer p) {
        EXCEPT.remove(p.getUUID());
        if (!TimeMoves.has(p, "except_you")) return;
        LivingEntity t = Targeting.livingEntityInSight(p, 32, e -> e != p && e.isAlive());
        if (t == null) return;
        EXCEPT.put(p.getUUID(), t.getUUID());
        TimeMoves.say(p, "time.heroesevolved.except", t.getDisplayName());
    }
    static UUID except(ServerPlayer p) { return EXCEPT.remove(p.getUUID()); }

    /** {@code ticks} of the world have just been taken back. */
    static void rewound(ServerPlayer p, int ticks) {
        HangingCuts.again(p, ticks);
        Deque<Blow> blows = BLOWS.remove(p.getUUID());
        if (blows == null || !TimeMoves.has(p, "forewarned")) return;
        int n = 0;
        for (Blow b : blows) if (b.at >= now(p) - ticks - 5 && !b.by.equals(p.getUUID()) && WARNED_OF.put(b.by, new Warning(p, now(p) + WARNED)) == null) n++;
        if (n > 0) TimeMoves.say(p, "time.heroesevolved.forewarned", n);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide() || !(event.getSource().getEntity() instanceof LivingEntity by) || by == t) return;
        Warning w = WARNED_OF.isEmpty() ? null : WARNED_OF.get(by.getUUID());
        if (w != null && now(w.p) < w.until && t.level() == w.p.level() && (t == w.p || Allies.allied(w.p, t))) {
            WARNED_OF.remove(by.getUUID());
            if (Seconds.take(w.p, by, true)) { event.setCanceled(true); return; }
        }
        for (ServerPlayer p : TimeNodes.holders("forewarned")) if (p.level() == t.level() && (t == p || Allies.allied(p, t)) && t.distanceToSqr(p) < 48 * 48) {
            Deque<Blow> blows = BLOWS.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>());
            blows.addLast(new Blow(by.getUUID(), now(p)));
            while (blows.size() > 64 || blows.getFirst().at < now(p) - KEEPS) blows.removeFirst();
        }
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) stood(p);
        if (server.overworld().getGameTime() % 40 == 0) {
            ASKED.values().removeIf(a -> a.at < now(a.p) - 40);
            WARNED_OF.values().removeIf(w -> now(w.p) >= w.until);
        }
    }
    /** Where they last stood on something, so a fall has an edge to go back to (tests call it for players nobody lists). */
    public static void stood(ServerPlayer p) {
        if (p.onGround() && !p.isPassenger() && !RewindTravel.travelling(p) && SpaceTimeService.wields(p))
            EDGES.put(p.getUUID(), new Edge(p, p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), now(p)));
    }

    static void forget(ServerPlayer p) {
        UUID id = p.getUUID();
        ASKED.remove(id); EDGES.remove(id); EXCEPT.remove(id); BLOWS.remove(id);
        WARNED_OF.values().removeIf(w -> w.p == p);
    }
    static void clear() { ASKED.clear(); EDGES.clear(); EXCEPT.clear(); BLOWS.clear(); WARNED_OF.clear(); }
}
