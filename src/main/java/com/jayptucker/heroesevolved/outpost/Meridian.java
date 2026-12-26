package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who the Bureau of Meridian Survey's guards ({@link MeridianGuard}) are after. Coming within {@link #SEES} blocks of one
 * who can see you earns one warning, {@link #WARNING} ticks long; still being there after it, or hurting any of them, sets
 * off everyone within {@link #HEARS}. They give up once nobody has seen you for {@link #SEARCH} ticks, and forget you, so
 * that you are warned again, after {@link #FORGET}. Someone unseen (sneaking, invisible) is noticed only close to.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Meridian {
    public static final double SEES = 16, HEARS = 64;
    public static final int WARNING = 80, SEARCH = 300, FORGET = 2_400;

    private static final class Trespass { long warned, seen; boolean alarm; }
    private static final Map<UUID, Trespass> TRESPASSES = new HashMap<>();

    private Meridian() {}

    private static Trespass trespass(Player p) {
        Trespass t = TRESPASSES.get(p.getUUID());
        if (t != null && p.level().getGameTime() - t.seen > FORGET) { TRESPASSES.remove(p.getUUID()); return null; }
        return t;
    }

    /** Whether they are after {@code p} now. */
    public static boolean wanted(Player p) {
        Trespass t = trespass(p);
        return t != null && t.alarm && !quiet(p) && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.level().getGameTime() - t.seen <= SEARCH;
    }
    /** Whether {@code p} has been told to turn round of late. */
    public static boolean warned(Player p) { return trespass(p) != null; }

    /** A monster near them, not one that means nobody harm, not the man they work for or his mirrors, and not what Guynorman has become: they keep well away. */
    static boolean monster(LivingEntity e) { return e instanceof Enemy && !com.jayptucker.heroesevolved.dungeon.Dungeons.spared(e) && !(e instanceof NeutralMob calm && calm.getTarget() == null) && !own(e)
            && !(e instanceof com.jayptucker.heroesevolved.guynorman.GuyEntity) && !(e instanceof com.jayptucker.heroesevolved.guynorman.GuyPiece); }

    /** The Bureau's own: the guards, the Director and his mirrors. */
    private static boolean own(net.minecraft.world.entity.Entity e) {
        return e instanceof MeridianGuard || e instanceof com.jayptucker.heroesevolved.turning.DirectorEntity || e instanceof com.jayptucker.heroesevolved.turning.NoonMirror;
    }

    /** What {@code guard} sees now (a few times a second). */
    static void watch(MeridianGuard guard) {
        if (!(guard.level() instanceof ServerLevel level) || guard.isNoAi()) return;
        for (Player p : level.players()) see(level, guard, p);
    }

    /** {@code guard} sees {@code p}, if they do: the warning, or what comes after it. Public for tests, whose players the level doesn't list. */
    public static void see(ServerLevel level, MeridianGuard guard, Player p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator() || quiet(p)) return;
        Trespass t = trespass(p);
        double sees = (t != null && t.alarm ? 2.5 * SEES : SEES) * p.getVisibilityPercent(guard);
        if (guard.distanceToSqr(p) > sees * sees || !guard.getSensing().hasLineOfSight(p)) return;
        long now = level.getGameTime();
        if (t == null) {
            TRESPASSES.put(p.getUUID(), t = new Trespass());
            t.warned = t.seen = now;
            for (MeridianGuard g : guards(level, guard, SEES)) if (g.getTarget() == null) g.warn(p);
            Shouts.say(level, guard, "Survey land! That's close enough. Turn round!", WARNING);
            return;
        }
        t.seen = now;
        if (t.alarm || now - t.warned >= WARNING) alarm(level, guard, p, t);
    }

    private static void alarm(ServerLevel level, LivingEntity from, Player p, Trespass t) {
        List<MeridianGuard> near = guards(level, from, HEARS);
        if (!t.alarm && !near.isEmpty()) Shouts.say(level, near.stream().min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(p))).orElseThrow(),
                "Intruder! Nobody leaves with it!", 60);
        t.alarm = true;
        for (MeridianGuard g : near) if (g.getTarget() == null) g.setTarget(p);
    }

    /** Whether they leave {@code p} alone: the Director wants them to himself, he has been beaten in the story, or the flare is turned and there is nothing left to guard. */
    private static boolean quiet(Player p) {
        return com.jayptucker.heroesevolved.turning.NoonFight.truce(p) || com.jayptucker.heroesevolved.reborn.Yard.empty(p) || com.jayptucker.heroesevolved.flare.FlareWatch.turned(p.getServer());
    }

    /** {@code guards} are after {@code players}, with no warning and for as long as this is asked: the Director's, and whoever is sent to a mast ({@code turning}). */
    public static void rouse(ServerLevel level, List<MeridianGuard> guards, List<? extends Player> players) {
        List<? extends Player> after = players.stream().filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !quiet(p)).toList();
        for (Player p : after) {
            Trespass t = TRESPASSES.computeIfAbsent(p.getUUID(), k -> new Trespass());
            t.seen = level.getGameTime();
            t.alarm = true;
        }
        for (MeridianGuard g : guards) if (g.isAlive() && (g.getTarget() == null || !g.getTarget().isAlive()))
            after.stream().min(java.util.Comparator.comparingDouble(g::distanceToSqr)).ifPresent(g::setTarget);
    }

    private static List<MeridianGuard> guards(ServerLevel level, LivingEntity round, double reach) {
        return level.getEntitiesOfClass(MeridianGuard.class, round.getBoundingBox().inflate(reach), g -> g.isAlive() && !g.isNoAi());
    }

    /** Whether none of the others stands between {@code guard} and {@code target}. */
    static boolean clear(MeridianGuard guard, LivingEntity target) {
        Vec3 from = guard.getEyePosition(), to = target.getBoundingBox().getCenter();
        for (MeridianGuard g : guard.level().getEntitiesOfClass(MeridianGuard.class, new AABB(from, to).inflate(1)))
            if (g != guard && g.getBoundingBox().inflate(.3).clip(from, to).isPresent()) return false;
        return true;
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof MeridianGuard guard) || event.getNewDamage() <= 0 || !(guard.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof Player p) || p.isCreative() || p.isSpectator()) return;
        Trespass t = TRESPASSES.computeIfAbsent(p.getUUID(), k -> new Trespass());
        t.seen = level.getGameTime();
        alarm(level, guard, p, t);
    }

    /** Their bullets pass each other by, and the Director, who often stands between them and whoever they are after. */
    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof MeridianGuard && own(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide()) TRESPASSES.remove(p.getUUID());
    }

    /** The console: forgets everyone and holsters every gun. How many they were after or had warned. */
    public static int standDown(MinecraftServer server) {
        int n = TRESPASSES.size();
        TRESPASSES.clear();
        for (ServerLevel level : server.getAllLevels()) for (Entity e : level.getAllEntities()) if (e instanceof MeridianGuard g) g.standDown();
        return n;
    }

    public static boolean anyone() { return !TRESPASSES.isEmpty(); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { TRESPASSES.clear(); }
}
