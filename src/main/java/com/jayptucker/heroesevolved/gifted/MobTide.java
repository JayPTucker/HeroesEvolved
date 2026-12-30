package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.WaterPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hydrokinesis's rule for anyone who isn't a player: a gifted mob, a renegade, Peter. Their water is always somewhere. The whip
 * leaves it lying at whoever it cracked; {@link #LIES} ticks later it is called home, and everyone in between is on its way.
 * Sent and drawn as a player's is ({@link WaterPayload}), so a strip of ground gone dark means the same thing here.
 *
 * <p>Getting out of it: step off the strip, or put the two of you anywhere but in a line. Make it reel, or freeze the mob, and
 * the water sinks into the ground instead.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobTide {
    /** How long it lies there before it is called. */
    public static final int LIES = 35;

    private static final class Tide {
        final GiftedMob owner; final ServerLevel level; final float damage; final Vec3 at;
        List<Vec3> road; double length; Vec3 was; int age, came;
        final Set<UUID> met = new HashSet<>();
        Tide(GiftedMob owner, Vec3 at, float damage) { this.owner = owner; this.at = at; this.damage = damage; level = owner.level(); }
    }
    private static final Map<UUID, Tide> OUT = new LinkedHashMap<>();

    private MobTide() {}

    /** Whether its water is away from it: it has none to throw until that is back. */
    public static boolean away(GiftedMob g) { return OUT.containsKey(g.mob.getUUID()); }
    public static int count() { return OUT.size(); }

    /** The water stays here, and will be back for whoever is between. */
    static void leave(GiftedMob g, Vec3 at, float damage) {
        Vec3 floor = HydroGeometry.ground(g.level(), at.add(0, .3, 0), 2, 12);
        Tide t = new Tide(g, floor != null ? floor : at, damage);
        if (OUT.putIfAbsent(g.mob.getUUID(), t) == null) tell(t, Waters.Shape.LYING, t.at, t.at, 0, List.of());
    }

    private static void tell(Tide t, Waters.Shape shape, Vec3 at, Vec3 to, int life, List<Vec3> road) {
        PacketDistributor.sendToPlayersTrackingEntity(t.owner.mob, new WaterPayload(t.owner.mob.getId(), 0, shape.ordinal(), at, to, life, HydroGeometry.COW, -1, road));
    }
    private static void gone(Tide t) {
        OUT.remove(t.owner.mob.getUUID(), t);
        tell(t, Waters.Shape.GONE, t.at, t.at, 0, List.of());
    }
    /** All of it into the ground, for the console. */
    public static int dropAll() { int n = OUT.size(); for (Tide t : List.copyOf(OUT.values())) gone(t); return n; }

    private static boolean holds(Tide t) {
        var mob = t.owner.mob;
        return mob.isAlive() && !mob.isRemoved() && mob.level() == t.level && !t.owner.staggered() && !Dampening.dampened(mob) && !GuardianDown.down(mob)
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(mob) && mob.distanceToSqr(t.at) <= HydroGeometry.LEASH * HydroGeometry.LEASH;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Tide t : List.copyOf(OUT.values())) {
            if (t.level.getServer() != event.getServer()) continue;
            if (TimeStopService.isStopped(t.owner.mob)) continue;
            if (!holds(t)) {
                if (t.age > 0) SetPiecePayload.send(t.level, Piece.HYDRO_SPLASH, t.was != null ? t.was : t.at, t.at.add(0, 1, 0), 1, null);
                gone(t);
                continue;
            }
            t.age++;
            if (t.age < LIES) continue;
            if (t.age == LIES) {
                Vec3 home = HydroGeometry.ground(t.level, t.owner.mob.position().add(0, .2, 0), 1, 12);
                t.road = HydroGeometry.road(t.level, t.at, home != null ? home : t.owner.mob.position(), 72);
                if (t.road == null || t.road.size() < 2) { gone(t); continue; }
                t.length = HydroGeometry.length(t.road);
                t.was = t.at;
                tell(t, Waters.Shape.COMING, t.at, t.road.getLast(), (int) Math.ceil(t.length / HydroGeometry.RUN) + HydroGeometry.WARNING, t.road);
                MobMoves.sound(t.level, t.at, SoundEvents.CONDUIT_AMBIENT_SHORT, 1, 1.4F);
                continue;
            }
            t.came = t.age - LIES;
            if (t.came <= HydroGeometry.WARNING) continue;
            if (t.came == HydroGeometry.WARNING + 1) MobMoves.sound(t.level, t.at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .9F, 1);
            double front = Math.min(t.length, HydroGeometry.front(t.came, false));
            Vec3 now = HydroGeometry.along(t.road, front), on = now.subtract(t.was).multiply(1, 0, 1);
            Vec3 dir = on.lengthSqr() < 1e-6 ? MobMoves.flat(t.owner.mob.position().subtract(t.at)) : on.normalize();
            for (LivingEntity foe : MobMoves.foes(t.owner, t.was.lerp(now, .5), t.was.distanceTo(now) * .5 + HydroGeometry.RUN_WIDTH + 1.5)) {
                Vec3 near = HydroGeometry.nearest(t.was, now, foe.position());
                if (foe.position().subtract(near).horizontalDistance() > HydroGeometry.RUN_WIDTH + foe.getBbWidth() * .5 || Math.abs(foe.getY() - near.y) > 1.8 || !t.met.add(foe.getUUID())) continue;
                MobMoves.hurt(t.owner, foe, t.damage);
                HydroService.soak(foe, 120);
                MobMoves.push(foe, dir.scale(.5).add(0, .36, 0));
                SetPiecePayload.send(t.level, Piece.HYDRO_DASHED, MobMoves.chest(foe), MobMoves.chest(foe).add(dir), foe.getBbHeight(), foe);
                MobMoves.sound(t.level, foe.position(), SoundEvents.GENERIC_SPLASH, .7F, 1.2F);
            }
            if (t.came % 4 == 0) MobMoves.sound(t.level, now, SoundEvents.PLAYER_SPLASH, .5F, 1.1F);
            t.was = now;
            if (front >= t.length) gone(t);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { OUT.clear(); }
}
