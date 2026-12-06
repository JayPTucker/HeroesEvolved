package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SpeedCyclonePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.speed.TornadoWind;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What flying fast does to whatever is in the way (December 2026: the user found Flight had little to fight with, and
 * picked four of five ideas). None of them has a key or a stamina cost; they come from flying itself and are paid in
 * speed and Momentum:
 * <ul>
 *   <li><b>The barrier's shockwave.</b> A boom ({@link SoundBarrier}) throws every foe within {@link #SHOCK_RADIUS} out
 *   from the flight path and staggers them. No damage. While the barrier is ready to break, a collar of condensation
 *   tightens ahead of the flyer as they near it: the warning.</li>
 *   <li><b>Ram.</b> Flying through a foe at {@link #RAM_MIN_SPEED} or more hits it by the speed ({@link #ramDamage}) and
 *   throws it along the path; the flyer keeps {@link #RAM_KEEP} of their speed.</li>
 *   <li><b>Dive strike.</b> A steep dive ({@link #diving}) that reaches the ground lands in a pressure wave
 *   ({@link PressureWave}) set by the speed and the Momentum it spends, always smaller than Meteor Drop's weakest. A ring
 *   on the ground shows where it will land, the reach it will have.</li>
 *   <li><b>Wingtip vortices.</b> A tight turn at speed low over the ground leaves small twisters behind on the outside
 *   of the turn: a style of the shared tornado ({@link SpeedCyclonePayload#WAKE}, {@link TornadoWind#storm}) drawn at
 *   {@link #WAKE_SCALE} of its size. Each forms for {@link #WAKE_FORM} ticks (nothing is pulled), then draws foes in and
 *   throws each of them once.</li>
 * </ul>
 * They touch only {@link #foe foes}. The numbers here are read by the server and by {@code FlightArt}, so a warning shows
 * the reach that will land.
 */
public final class CruiseStrikes {
    private CruiseStrikes() {}

    // ------------------------------------------------------------------ the barrier's shockwave
    /** Foes this far from where the barrier broke are thrown. */
    public static final double SHOCK_RADIUS = 6;
    /** Ticks of the stagger (Slowness III) the shockwave leaves. */
    public static final int SHOCK_STAGGER = 30;
    /**
     * From this speed (blocks a tick) up to the barrier, the collar of a boom to come tightens ahead of a ready flyer:
     * not there at the second cruise speed (1.6), closing as the flyer speeds up to the third (2.5).
     */
    public static final double SHOCK_WARN = 1.8;

    // ------------------------------------------------------------------ ram
    /** Slowest travel (blocks a tick) that rams. The first cruise speed (1.1) does not; the second (1.6) does. */
    public static final double RAM_MIN_SPEED = 1.5;
    /** Ticks before the same foe can be rammed again. */
    public static final int RAM_REHIT = 20;
    /** The share of their speed a flyer keeps after each foe they ram. */
    public static final double RAM_KEEP = .55;

    /** 2.15 at the second cruise speed (1.6 blocks a tick), 3.5 at the third, 4.55 at the top (3.2). */
    public static float ramDamage(double speed) {
        return (float) (2 + 1.5 * Math.max(0, speed - RAM_MIN_SPEED));
    }

    // ------------------------------------------------------------------ dive strike
    /** Slowest dive (blocks a tick) that strikes the ground. */
    public static final double DIVE_MIN_SPEED = 2.0;
    /** How steep a dive must be: its downward share of the speed (0.6 is about 37 degrees below level). */
    public static final double DIVE_STEEP = .6;
    /** The strike's ceiling, under Meteor Drop's weakest ({@code DiveBombService.impactRadius(1, 0)}: 4.9 blocks and 7). */
    public static final double DIVE_MAX_RADIUS = 4.5;
    public static final float DIVE_MAX_DAMAGE = 6;

    /** Is this velocity a dive steep and fast enough to strike the ground? */
    public static boolean diving(Vec3 velocity) {
        double speed = velocity.length();
        return speed >= DIVE_MIN_SPEED && velocity.y <= -DIVE_STEEP * speed;
    }

    /** 2 + 0.6 a block a tick + 0.012 a point of Momentum, to {@link #DIVE_MAX_RADIUS}. */
    public static double diveRadius(double speed, double momentum) {
        return Math.min(DIVE_MAX_RADIUS, 2 + .6 * speed + .012 * momentum);
    }

    /** 1.4 a block a tick + 0.025 a point of Momentum, to {@link #DIVE_MAX_DAMAGE}: 4.5 at the top cruise, 6 with 60 or more. */
    public static float diveDamage(double speed, double momentum) {
        return (float) Math.min(DIVE_MAX_DAMAGE, 1.4 * speed + .025 * momentum);
    }

    // ------------------------------------------------------------------ wingtip vortices
    /** Slowest travel (blocks a tick) that leaves vortices. */
    public static final double WAKE_MIN_SPEED = 1.5;
    /** How fast the heading must swing, in radians a tick (6 degrees: a half turn in a second and a half). */
    public static final double WAKE_TURN = Math.toRadians(6);
    /** The most the heading may swing in one sample and still be part of a turn: more is a jolt (a step sent backwards). */
    public static final double WAKE_JOLT = Math.toRadians(45);
    /** Ticks between two vortices, the most one flyer has standing, the ticks one forms, and its whole life. */
    public static final int WAKE_EVERY = 8, WAKE_ALIVE = 3, WAKE_FORM = 10, WAKE_LIFE = 60;
    /** The shared tornado's ring and the share of its size a vortex is drawn and blows at (7 blocks tall). */
    public static final float WAKE_RING = 6, WAKE_SCALE = .28F;
    /** How far out it draws foes in; how far below the flyer the ground may be; how far outside the turn it stands. */
    public static final double WAKE_PULL = 4.5, WAKE_GROUND = 10, WAKE_OUTSIDE = 1.5;
    /** Ticks a vortex whirls a foe before it throws them out: it trips, it does not hold. */
    public static final int WAKE_HOLD = 12;
    /** Ticks of travel averaged into the speed the ram and the vortices read (packets bunch, as for the barrier). */
    static final int WINDOW = 3;

    // ------------------------------------------------------------------ state

    /** One flyer's recent headings, last vortex and the foes they have just rammed. */
    private static final class Flyer {
        final ArrayDeque<Vec3> headings = new ArrayDeque<>();
        final double[] window = new double[WINDOW];
        int samples;
        long lastWake = -1000;
        final Map<UUID, Long> rammed = new HashMap<>();
        /** The last steep dive cruise set, and when: a flyer who touches down just after it lands in a strike. */
        Vec3 dive;
        long diveTick = -1000;
    }

    /** A vortex standing where a flyer turned. It keeps its flyer: it is ticked by the server, not by them. */
    private static final class Vortex {
        final ServerPlayer owner;
        final ServerLevel level;
        final Vec3 center;
        final int key;
        int age;
        final Set<UUID> caught = new HashSet<>(), thrown = new HashSet<>();
        final Map<UUID, Integer> heldSince = new HashMap<>();

        Vortex(ServerPlayer owner, Vec3 center, int key) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.center = center;
            this.key = key;
        }
    }

    private static final Map<UUID, Flyer> FLYERS = new HashMap<>();
    private static final List<Vortex> VORTICES = new ArrayList<>();
    /** Keys for the vortices' drawings: below every entity id, so they never meet one. */
    private static int nextKey = -1000;

    /**
     * Who flying fast may knock about: only someone in a fight with the flyer ({@code SuperMeter.foe}: a monster, a
     * villain, a mob that has turned on them, a player they may fight) whom Flight may hurt. These come from flying
     * itself, so a flight low over a village or a pasture never bowls over the villagers or the cows.
     */
    static boolean foe(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.hostile(player, target) && com.jayptucker.heroesevolved.combat.SuperMeter.foe(player, target);
    }

    // ------------------------------------------------------------------ the barrier's shockwave

    /** The barrier broke at {@code center} with the flyer going {@code direction}: foes round it are thrown and staggered. */
    static void shockwave(ServerPlayer player, Vec3 center, Vec3 direction) {
        ServerLevel level = player.serverLevel();
        Vec3 path = direction.lengthSqr() < 1e-6 ? Vec3.ZERO : direction.normalize();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(SHOCK_RADIUS),
                t -> t != player && foe(player, t) && player.hasLineOfSight(t)
                        && t.getBoundingBox().getCenter().distanceToSqr(center) <= SHOCK_RADIUS * SHOCK_RADIUS)
                .stream().limit(24).toList()) {
            Vec3 body = target.getBoundingBox().getCenter();
            // Out from the path, not from the point: a flyer going past throws what is beside them aside.
            Vec3 off = body.subtract(center);
            Vec3 away = off.subtract(path.scale(off.dot(path) * .6)).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = new Vec3(-path.z, 0, path.x);
            double near = 1 - .5 * Math.sqrt(body.distanceToSqr(center)) / SHOCK_RADIUS;
            double resist = Math.max(.3, 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * .6);
            // Photographed at 1.15 the husks only rocked on their heels: thrown, they must clearly leave their spot.
            Vec3 throwVelocity = away.normalize().scale(1.5 * near * resist).add(0, (.35 + .2 * near) * resist, 0);
            Signatures.fling(target, throwVelocity);
            if (target instanceof ServerPlayer other && !Signatures.boss(target))
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHOCK_STAGGER, 2), player);
            // The struck side answers: a small front of pressed air on the face the boom reached.
            SetPiecePayload.send(level, Piece.FLIGHT_IMPACT, body, body.subtract(away.normalize()),
                    (float) (.7 + .4 * near), null);
        }
    }

    // ------------------------------------------------------------------ each tick of a flight

    /**
     * A tick of flight from {@code from} to {@code to} (the real travel, as the server saw it): a ram for each foe the
     * body passed through, and a vortex if the flyer is carving a tight turn low over the ground. Only cruise rams and
     * leaves vortices ({@code cruising}): a dash, a roll or a dive has its own hits.
     */
    public static void travel(ServerPlayer player, Vec3 from, Vec3 to, boolean cruising) {
        Vec3 step = to.subtract(from);
        double travelled = step.length();
        if (travelled > 30) return; // a teleport, not a flight
        Flyer flyer = FLYERS.computeIfAbsent(player.getUUID(), id -> new Flyer());
        flyer.window[flyer.samples++ % WINDOW] = travelled;
        double speed = 0;
        for (int i = 0, n = Math.min(flyer.samples, WINDOW); i < n; i++) speed += flyer.window[i] / n;
        Vec3 flat = step.multiply(1, 0, 1);
        // Packets bunch (a tick of no travel, then twice as much), so a still tick says nothing of the heading.
        if (flat.length() >= .5) {
            flyer.headings.addLast(flat.normalize());
            while (flyer.headings.size() > 5) flyer.headings.removeFirst();
        }
        if (!cruising) return;
        long now = player.serverLevel().getGameTime();
        flyer.rammed.values().removeIf(at -> now - at >= RAM_REHIT);
        // A steep dive saves its blow for the ground: a ram on the way down took 45% of the speed a tick before landing
        // and set the flyer down two blocks past its mark (photographed December 2026), and the strike hits that foe anyway.
        if (speed >= RAM_MIN_SPEED && travelled > .05 && !diving(player.getDeltaMovement())) ram(player, flyer, from, to, speed, now);
        if (speed >= WAKE_MIN_SPEED && flyer.headings.size() >= 4 && now - flyer.lastWake >= WAKE_EVERY
                && turning(flyer.headings) && alive(player) < WAKE_ALIVE
                && wake(player, to, flyer.headings.peekFirst(), flyer.headings.peekLast())) flyer.lastWake = now;
    }

    /**
     * Is the flyer carving a turn: does the heading swing one way, at least {@link #WAKE_TURN} a sample on average? A
     * jolt is not a turn (photographed December 2026: a single step the client sent backwards, right after a ram, read
     * as 60 degrees a tick averaged from the first heading to the last and stood a vortex on a straight flight), nor is
     * a weave from side to side, so every swing must be under {@link #WAKE_JOLT} and the same way as the whole.
     */
    static boolean turning(java.util.Collection<Vec3> headings) {
        Vec3 previous = null;
        double total = 0;
        int swings = 0, left = 0, right = 0;
        for (Vec3 heading : headings) {
            if (previous != null) {
                double swing = Math.atan2(previous.x * heading.z - previous.z * heading.x, previous.dot(heading));
                if (Math.abs(swing) > WAKE_JOLT) return false;
                total += swing;
                swings++;
                if (swing > 1e-3) left++;
                else if (swing < -1e-3) right++;
            }
            previous = heading;
        }
        return swings > 0 && Math.abs(total) / swings >= WAKE_TURN && (left == 0 || right == 0);
    }

    private static void ram(ServerPlayer player, Flyer flyer, Vec3 from, Vec3 to, double speed, long now) {
        ServerLevel level = player.serverLevel();
        Vec3 a = FlightVisualGeometry.bodyCenter(from), b = FlightVisualGeometry.bodyCenter(to);
        Vec3 path = b.subtract(a).normalize();
        double half = player.getBbWidth() / 2;
        AABB swept = player.getBoundingBox().move(from.subtract(player.position())).expandTowards(to.subtract(from)).inflate(.4);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, swept,
                t -> t != player && !flyer.rammed.containsKey(t.getUUID()) && foe(player, t))) {
            // The middle of the body really passed through it, give or take half the flyer's width.
            AABB box = target.getBoundingBox().inflate(half + .1, .45, half + .1);
            if (!box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty()) continue;
            flyer.rammed.put(target.getUUID(), now);
            target.hurt(player.damageSources().mobAttack(player), ramDamage(speed));
            double resist = Math.max(.3, 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * .6);
            Signatures.fling(target, path.multiply(1, .4, 1).scale((.6 + .3 * speed) * resist).add(0, .35 * resist, 0));
            if (target instanceof ServerPlayer other && !Signatures.boss(target))
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
            Vec3 contact = box.clip(a, b).orElse(target.getBoundingBox().getCenter());
            SetPiecePayload.send(level, Piece.FLIGHT_IMPACT, contact, contact.subtract(path), (float) (1 + .35 * speed), null);
            level.playSound(null, contact.x, contact.y, contact.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, .7F);
            level.playSound(null, contact.x, contact.y, contact.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, .6F, 1.3F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, contact, 16, .3F, 6);
            // It costs the flyer their speed.
            FlightService.setPlayerVelocity(player, player.getDeltaMovement().scale(RAM_KEEP));
        }
    }

    // ------------------------------------------------------------------ dive strike

    /**
     * A cruise tick about to set {@code next}: if it is a dive and the body would reach the ground this tick, the flyer
     * lands there in a dive strike. True if it struck (the flight is over).
     */
    static boolean diveInto(ServerPlayer player, Vec3 next) {
        if (!diving(next)) return false;
        Flyer flyer = FLYERS.computeIfAbsent(player.getUUID(), id -> new Flyer());
        flyer.dive = next;
        flyer.diveTick = player.serverLevel().getGameTime();
        Vec3 start = player.position();
        Vec3 reach = SpeedService.swept(player, next, point -> EntityCarryService.canTravelTo(player, point));
        Vec3 safe = reach.subtract(start);
        if (safe.lengthSqr() >= next.lengthSqr() * .98 || !groundedAt(player, safe)) return false;
        if (safe.lengthSqr() > 1e-4) player.move(MoverType.SELF, safe);
        player.move(MoverType.SELF, new Vec3(0, -.3, 0)); // settle onto the face the sweep stopped short of
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        flyer.dive = null;
        strike(player, next.length());
        return true;
    }

    /**
     * The flyer touched down before the server saw the ground coming (a client moves itself, a tick ahead): if cruise
     * was diving steeply a moment ago, the dive strikes where they landed.
     */
    static boolean landed(ServerPlayer player) {
        Flyer flyer = FLYERS.get(player.getUUID());
        if (flyer == null || flyer.dive == null || player.serverLevel().getGameTime() - flyer.diveTick > 3) return false;
        Vec3 dive = flyer.dive;
        flyer.dive = null;
        strike(player, dive.length());
        return true;
    }

    private static boolean groundedAt(ServerPlayer player, Vec3 offset) {
        return !player.level().noCollision(player, player.getBoundingBox().move(offset).move(0, -.3, 0));
    }

    private static void strike(ServerPlayer player, double speed) {
        ServerLevel level = player.serverLevel();
        double momentum = FlightDynamicsService.consumeMomentum(player);
        double radius = diveRadius(speed, momentum);
        double power = Math.clamp((speed - DIVE_MIN_SPEED) / 1.2 + momentum / 200, 0, 1);
        FlightService.setPlayerVelocity(player, Vec3.ZERO);
        player.resetFallDistance();
        Vec3 center = player.position();
        PressureWave.blast(player, player.damageSources().explosion(player, player), center, center.add(0, .09, 0),
                new Vec3(0, 1, 0), radius, diveDamage(speed, momentum), .7 + .6 * power, .45 + .25 * power,
                (float) (.6 + .5 * power), t -> t != player && foe(player, t));
        level.playSound(null, center.x, center.y, center.z, ModSounds.SKYBURST_BOOM.get(), SoundSource.PLAYERS,
                (float) (.8 + .3 * power), 1F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2F, .8F);
        ArmPosePayload.show(player, ArmPose.FLIGHT_LAND, 14);
    }

    // ------------------------------------------------------------------ wingtip vortices

    /** A vortex where the flyer at {@code at} is turning from {@code first} to {@code last}, on the ground outside it. */
    private static boolean wake(ServerPlayer player, Vec3 at, Vec3 first, Vec3 last) {
        Vec3 outside = first.subtract(last);
        if (outside.lengthSqr() < 1e-4) return false;
        Vec3 spot = at.add(outside.normalize().scale(WAKE_OUTSIDE));
        Vec3 ground = FlightService.ground(player.serverLevel(), spot, 1, (int) WAKE_GROUND);
        if (ground == null) return false;
        Vortex vortex = new Vortex(player, ground, nextKey--);
        if (nextKey < -2_000_000) nextKey = -1000;
        VORTICES.add(vortex);
        player.serverLevel().playSound(null, ground.x, ground.y, ground.z, SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, .8F, 1.35F);
        sync(vortex, false);
        return true;
    }

    /** How many vortices this flyer has standing. */
    public static int alive(ServerPlayer player) {
        int n = 0;
        for (Vortex v : VORTICES) if (v.owner == player) n++;
        return n;
    }

    /** Where this flyer's vortices stand (for tests and the console). */
    public static List<Vec3> vortices(ServerPlayer player) {
        List<Vec3> at = new ArrayList<>();
        for (Vortex v : VORTICES) if (v.owner == player) at.add(v.center);
        return at;
    }

    /** One server tick of every vortex. */
    public static void serverTick(MinecraftServer server) {
        if (VORTICES.isEmpty()) return;
        for (Vortex v : List.copyOf(VORTICES)) {
            if (!VORTICES.contains(v)) continue;
            v.age++;
            boolean over = v.age >= WAKE_LIFE || v.owner.isRemoved() || v.owner.serverLevel() != v.level
                    || !v.level.hasChunkAt(net.minecraft.core.BlockPos.containing(v.center));
            if (over) {
                VORTICES.remove(v);
                sync(v, true);
                continue;
            }
            if (v.age > WAKE_FORM) blow(v);
            if (v.age % 10 == 0) sync(v, false);
        }
    }

    private static void blow(Vortex v) {
        Set<UUID> before = new HashSet<>(v.caught);
        // Each foe is drawn in and thrown once: a vortex trips, it does not juggle.
        TornadoWind.storm(v.level, v.center, v.age, WAKE_RING, WAKE_SCALE, WAKE_PULL, 0, 0,
                e -> !(e instanceof LivingEntity living) || v.thrown.contains(e.getUUID()) || Signatures.boss(living)
                        || !foe(v.owner, living) || !TornadoWind.exposed(v.owner, v.center, living),
                v.level.damageSources().generic(), v.caught, v.level.getGameTime());
        for (UUID id : before) if (!v.caught.contains(id)) { v.thrown.add(id); v.heldSince.remove(id); }
        for (UUID id : List.copyOf(v.caught)) {
            int since = v.heldSince.computeIfAbsent(id, k -> v.age);
            if (v.age - since < WAKE_HOLD) continue;
            // Whirled long enough: thrown out of the side it was carried round to, and left to fall.
            v.caught.remove(id);
            v.heldSince.remove(id);
            v.thrown.add(id);
            if (v.level.getEntity(id) instanceof LivingEntity living) {
                Vec3 out = living.position().subtract(v.center).multiply(1, 0, 1);
                out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
                double resist = Math.max(.3, 1 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * .6);
                Signatures.fling(living, out.scale(.8 * resist).add(0, .3 * resist, 0));
                if (living instanceof ServerPlayer other && !Signatures.boss(living))
                    other.connection.send(new ClientboundSetEntityMotionPacket(other));
                SetPiecePayload.send(v.level, Piece.FLIGHT_IMPACT, living.getBoundingBox().getCenter(),
                        living.getBoundingBox().getCenter().subtract(out), .6F, null);
            }
        }
    }

    private static void sync(Vortex v, boolean ended) {
        SpeedCyclonePayload.sendWake(v.level, v.key, v.center, WAKE_RING * WAKE_SCALE, v.age, ended);
    }

    /** Ends a flyer's vortices and forgets their turns (logout, death, a new dimension, the power lost). */
    public static void forget(ServerPlayer player) {
        FLYERS.remove(player.getUUID());
        for (Vortex v : List.copyOf(VORTICES))
            if (v.owner == player || v.owner.getUUID().equals(player.getUUID())) {
                VORTICES.remove(v);
                sync(v, true);
            }
    }

    /** The server is stopping: nothing may keep its level. */
    public static void clear() {
        FLYERS.clear();
        VORTICES.clear();
    }
}
