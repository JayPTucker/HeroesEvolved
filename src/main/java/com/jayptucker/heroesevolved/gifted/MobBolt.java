package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.network.ReserveStatePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.companion.PeterMoves;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Living Lightning for anyone who isn't a player ({@code electro/LivingBolt} is theirs): the body comes apart, crosses the
 * ground between as a bolt at {@link ElectroGeometry#BOLT_SPEED} blocks a tick, and is somebody again where it stops. It is
 * travel, not a teleport: it needs room for the body the whole way, over the top of a ledge if the straight line is blocked, so
 * a wall still keeps a gifted mob out.
 *
 * <p>The flag that hides the body and draws the bolt is the players' own, sent under the mob's id
 * ({@link ElectroMoves#RIDING}), so {@code setpiece/CircuitArt} draws both alike.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobBolt {
    /** It comes apart this long before it goes, long enough to be seen; and passes through anybody this near its way. */
    public static final int APART = 7;
    public static final double WIDE = 1.1;
    /** The farthest it goes in one, and how far over a ledge it climbs before coming down on it. */
    public static final double FARTHEST = 34, OVER = 1.3;

    private static final class Ride {
        final GiftedMob g;
        final Mob mob;
        final List<Vec3> way;
        final float damage;
        final Set<UUID> struck = new HashSet<>();
        int age;
        int leg = 1;
        Ride(GiftedMob g, Mob mob, List<Vec3> way, float damage) { this.g = g; this.mob = mob; this.way = way; this.damage = damage; }
    }

    private static final Map<UUID, Ride> RIDES = new HashMap<>();

    private MobBolt() {}

    public static boolean riding(Mob mob) { return RIDES.containsKey(mob.getUUID()); }

    /**
     * Sends {@code g} to {@code to} as lightning, striking any foe it goes through for {@code damage} and putting them on its line.
     * False, and nothing happens, if there is no way there for a body.
     */
    public static boolean go(GiftedMob g, Vec3 to, float damage) {
        Mob mob = g.mob;
        if (riding(mob) || mob.isPassenger() || mob.isSleeping() || Dampening.dampened(mob)) return false;
        List<Vec3> way = way(mob, to);
        if (way == null || !com.jayptucker.heroesevolved.dungeon.Dungeons.mayReach(g.level(), mob.position(), to)) return false;
        RIDES.put(mob.getUUID(), new Ride(g, mob, way, damage));
        mob.getNavigation().stop();
        apart(mob, way.get(1).subtract(way.get(0)));
        return true;
    }

    /** The way there: straight, or up and over the edge of what is in between; null if neither has room for it. */
    static List<Vec3> way(Mob mob, Vec3 to) {
        Vec3 from = mob.position();
        if (from.distanceTo(to) > FARTHEST || !MobMoves.free(mob, to)) return null;
        if (clear(mob, from, to)) return List.of(from, to);
        double top = Math.max(from.y, to.y) + OVER;
        for (double along : new double[]{.5, .15, .85, 0}) {
            Vec3 over = new Vec3(from.x + (to.x - from.x) * along, top, from.z + (to.z - from.z) * along);
            if (clear(mob, from, over) && clear(mob, over, to)) return List.of(from, over, to);
        }
        return null;
    }
    /** The nearest ground round {@code t}, {@code far} blocks from it and on its own level, that {@code mob} can get to as lightning; or null. */
    public static @org.jetbrains.annotations.Nullable Vec3 beside(Mob mob, LivingEntity t, double far) {
        Vec3 best = null;
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * i / 6;
            Vec3 at = Guards.stand(mob, t.position().add(Math.cos(a) * far, 0, Math.sin(a) * far));
            if (at == null || best != null && at.distanceToSqr(mob.position()) >= best.distanceToSqr(mob.position()) || way(mob, at) == null) continue;
            best = at;
        }
        return best;
    }
    private static boolean clear(Mob mob, Vec3 a, Vec3 b) {
        return SpeedService.sweptFrom(mob, a, b.subtract(a), p -> true, false).distanceToSqr(b) < .04;
    }

    // ---- What it looks and sounds like, for Sylar's own leaps too (story/sylar)

    /** It comes apart: {@link #APART} ticks of it, straining the way it will go. */
    public static void apart(Mob mob, Vec3 toward) {
        ServerLevel level = (ServerLevel) mob.level();
        ElectroGeometry.show(level, Piece.ELECTRO_BECOME, mob.position(), mob.position().add(toward.normalize()), 1, mob);
        PeterMoves.gesture(mob, ArmPose.ELECTRO_BECOME, APART + 2);
        MobMoves.sound(level, mob.position(), ModSounds.ELECTRO_POWER_UP.get(), .8F, 1.5F);
    }
    /** From here there is a bolt and no body, until {@link #whole}. */
    public static void bolt(Mob mob) {
        flag(mob, true);
        MobMoves.sound((ServerLevel) mob.level(), mob.position(), ModSounds.ELECTRO_BOLT.get(), 1, .8F);
        MobMoves.sound((ServerLevel) mob.level(), mob.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .7F, 1.6F);
    }
    /** Somebody again, with the last of it running in from the way they came. */
    public static void whole(Mob mob, Vec3 way) {
        ServerLevel level = (ServerLevel) mob.level();
        flag(mob, false);
        Vec3 back = way.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : way.normalize();
        ElectroGeometry.show(level, Piece.ELECTRO_REFORM, mob.position(), mob.position().subtract(back.scale(4)), 1, mob);
        PeterMoves.gesture(mob, ArmPose.ELECTRO_REFORM, 22);
        MobMoves.sound(level, mob.position(), ModSounds.ELECTRO_BOLT.get(), .9F, 1.15F);
        MobMoves.sound(level, mob.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, .5F, 1.5F);
    }
    private static void flag(Mob mob, boolean on) {
        PacketDistributor.sendToPlayersTrackingEntity(mob, new ReserveStatePayload(mob.getId(), "electrokinesis", 0, on ? 10 : 0, 0, 0, 0, 0, on ? 1 << ElectroMoves.RIDING : 0));
    }
    /** Moves a body this fast in the client's eyes as well: its place every tick, not every third. */
    public static void place(Mob mob, Vec3 at) {
        mob.teleportTo(at.x, at.y, at.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        ((ServerLevel) mob.level()).getChunkSource().broadcast(mob, new ClientboundTeleportEntityPacket(mob));
    }

    // ----

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (RIDES.isEmpty()) return;
        for (Ride r : List.copyOf(RIDES.values())) {
            if (!(r.mob.level() instanceof ServerLevel level) || level.getServer() != event.getServer()) continue;
            boolean off = !r.mob.isAlive() || r.mob.isRemoved() || r.g.staggered() || Dampening.dampened(r.mob) || GuardianDown.down(r.mob)
                    || com.jayptucker.heroesevolved.time.TimeStopService.isStopped(r.mob) || com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(r.mob);
            if (off || !on(r, level)) {
                RIDES.remove(r.mob.getUUID());
                if (r.age >= APART && !r.mob.isRemoved()) whole(r.mob, r.way.get(r.way.size() - 1).subtract(r.way.get(r.way.size() - 2)));
            }
        }
    }

    /** One tick of it; false once it is there. */
    private static boolean on(Ride r, ServerLevel level) {
        r.mob.getNavigation().stop();
        if (++r.age < APART) return true;
        if (r.age == APART) bolt(r.mob);
        Vec3 was = r.mob.position(), at = was;
        double left = ElectroGeometry.BOLT_SPEED;
        while (left > 1e-3 && r.leg < r.way.size()) {
            Vec3 next = r.way.get(r.leg), step = next.subtract(at);
            double far = step.length();
            if (far <= left) { at = next; left -= far; r.leg++; } else { at = at.add(step.scale(left / far)); left = 0; }
        }
        // Something was built in its way since: it stops there.
        Vec3 reached = SpeedService.sweptFrom(r.mob, was, at.subtract(was), p -> true, false);
        boolean blocked = r.way.size() == 2 && reached.distanceToSqr(at) > .04;
        place(r.mob, blocked ? reached : at);
        through(r, level, was, r.mob.position());
        if (r.age % 4 == 0) MobMoves.sound(level, at, ModSounds.ELECTRO_ZAP.get(), .5F, .9F + .1F * (r.age % 5));
        return !blocked && r.leg < r.way.size();
    }

    private static void through(Ride r, ServerLevel level, Vec3 from, Vec3 to) {
        if (r.damage <= 0) return;
        Vec3 up = new Vec3(0, r.mob.getBbHeight() * .5, 0), a = from.add(up), b = to.add(up);
        for (LivingEntity t : new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(WIDE + 1), t -> MobMoves.foe(r.g, t)))) {
            AABB box = t.getBoundingBox().inflate(WIDE * .5);
            if (!box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty() || !r.struck.add(t.getUUID())) continue;
            MobMoves.hurt(r.g, t, r.damage);
            MobCircuit.link(r.g, t);
            ElectroGeometry.show(level, Piece.ELECTRO_PULSE, MobMoves.chest(t), MobMoves.chest(t), .8, null);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { RIDES.clear(); }
}
