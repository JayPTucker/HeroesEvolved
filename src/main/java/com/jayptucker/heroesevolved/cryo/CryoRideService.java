package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CryoRideStatePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Glacier Ride: skating over an actual, reversible ribbon of ice that grows ahead of you, with bounded half-block climbs
 * and short unsupported gaps. Reworked after "it's so bad, redo it and make it ten times cooler" (Trello, November 2026):
 * <ul>
 *   <li><b>Momentum.</b> Holding a line builds {@code glide} (faster downhill, slower uphill); hard carves and braking
 *   bleed it, and letting go of the keys coasts on it instead of stopping dead. A full glide runs {@link #GLIDE_BONUS}
 *   faster than the selected speed step.</li>
 *   <li><b>The leap.</b> Double-tap Space ({@link #leap}): the ribbon flicks up and throws you into an arc, and the
 *   glacier rises to catch you where you come down: at your take-off height, on the ground if that is higher, or on the
 *   ground below if you hold Shift. The landing chills whatever threatens you nearby. Its landing ring is drawn as you
 *   take off, so the landing is telegraphed.</li>
 *   <li><b>Ramming.</b> At {@link #RAM_SPEED} or faster, whatever is threatening you and stands in your lane is struck
 *   aside and chilled, harder with momentum. Each ram is paid for like any hit.</li>
 *   <li><b>The launch.</b> Let go at speed ({@link #release}) and the ribbon's end curls into a lip that throws you on;
 *   you sail down under Slow Falling.</li>
 * </ul>
 * The ride keeps its {@link ServerPlayer} and ticks on the server tick ({@link #tickAll}), so it also runs for game-test
 * and other mods' fake players.
 */
public final class CryoRideService {
    private static final int TAIL_TICKS = 120, MAXIMUM_CELLS = 128;
    private static final int SLOPE_TICKS = 3, HEIGHT_LIMIT = 12;
    /** A speed step runs at {@code BASE + STEP * step} blocks a tick; Sprint adds {@link #SPRINT}. */
    static final double BASE = .35, STEP = .25, SPRINT = 1.18;
    /** Momentum each tick: gained holding a line (more downhill), lost climbing, carving (per radian), coasting and braking. */
    static final double GLIDE_GAIN = .012, GLIDE_DOWNHILL = .018, GLIDE_CLIMB = .018, GLIDE_CARVE = .1,
            GLIDE_COAST = .04, GLIDE_BRAKE = .09;
    /** How much faster than the selected step a full glide runs. */
    static final double GLIDE_BONUS = .55;
    /** The leap's lift (blocks a tick), the pull down each tick, and how far above the ribbon's ceiling its arc may go. */
    static final double LEAP_LIFT = .72, GRAVITY = .08, LEAP_HEADROOM = 3.5;
    static final int LEAP_COST = 6;
    /** At this speed (blocks a tick) or more you ram threats in your lane, and letting go launches you. */
    static final double RAM_SPEED = .8, LAUNCH_SPEED = .8, LAUNCH_LIFT = .6;
    /** A ram's damage (plus more with momentum), its stamina for each point, and the rest before the same foe is rammed again. */
    static final float RAM_DAMAGE = 2, RAM_GLIDE_DAMAGE = 3, RAM_COST = 2;
    static final int RAM_REST = 20;
    /** Stamina a second, moving and standing. */
    static final int DRAIN_MOVING = 8, DRAIN_STILL = 4;
    /** How far round a landing frost spreads, and how much Frost it leaves. */
    static final double LANDING_RADIUS = 2.5;
    static final int LANDING_CHILL = 30;

    private static final Map<UUID, Ride> RIDES = new HashMap<>();
    private CryoRideService() {}
    private static final class Ride {
        final ServerPlayer player;
        final ServerLevel level;
        final boolean priorNoGravity;
        final LinkedHashSet<BlockPos> cells = new LinkedHashSet<>();
        final Set<BlockPos> foundations = new java.util.HashSet<>();
        final LinkedHashMap<BlockPos, Integer> treads = new LinkedHashMap<>();
        final Map<Integer, Long> rammed = new HashMap<>();
        Vec3 direction, previous, freshIce, air = Vec3.ZERO;
        float forward, strafe;
        boolean rise, descend, sprint, leaping, leapQueued;
        int age, speedStep = 1, surface, groundTop, lastSlope, leapAge, takeoff;
        double unsupported, glide, apex;
        long inputAt;
        long tickedAt = -1000;
        Ride(ServerPlayer p, int supportHeight) {
            player = p; level = p.serverLevel(); priorNoGravity = p.isNoGravity();
            direction = horizontal(p); previous = p.position();
            surface = groundTop = supportHeight;
            inputAt = level.getGameTime();
        }
    }
    public static boolean isRiding(ServerPlayer p) { return RIDES.containsKey(p.getUUID()); }
    public static int speedStep(ServerPlayer p) { Ride r = RIDES.get(p.getUUID()); return r == null ? 0 : r.speedStep; }
    public static double rideSpeed(ServerPlayer p) { return isRiding(p) ? p.getDeltaMovement().horizontalDistance() : 0; }
    public static int ribbonCells(ServerPlayer p) { Ride r = RIDES.get(p.getUUID()); return r == null ? 0 : r.cells.size(); }
    /** The rider's momentum, 0 to 1. */
    public static double glide(ServerPlayer p) { Ride r = RIDES.get(p.getUUID()); return r == null ? 0 : r.glide; }
    public static boolean isLeaping(ServerPlayer p) { Ride r = RIDES.get(p.getUUID()); return r != null && r.leaping; }
    private static boolean authorized(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.CRYOKINESIS_ID) && e.getValue().isUnlocked()).isPresent()
                || MimicryService.isBorrowingCryokinesis(p);
    }
    public static boolean canStart(ServerPlayer p) {
        return authorized(p) && com.jayptucker.heroesevolved.mimicry.MimicryService.unlockTier(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID) >= 3 && PowerRules.canAct(p)
                && !p.isPassenger() && !p.isFallFlying() && !p.isInLava();
    }
    public static boolean toggle(ServerPlayer p, int level) {
        if (isRiding(p)) { release(p); return true; }
        if (!canStart(p)) return false;
        BlockPos foot = BlockPos.containing(p.position().add(0,-.06,0));
        var atFoot = p.level().getBlockState(foot);
        int supportHeight;
        if (FrostConstructBlock.isFrost(atFoot)) {
            supportHeight = foot.getY()*2 + (int)(atFoot.getValue(FrostConstructBlock.FORM).top*2);
        } else {
            BlockPos support = ground(p.serverLevel(), p.position(), 2, Set.of());
            if (support == null || p.getY() - support.getY() - 1 > 1.25) return false;
            supportHeight = (support.getY()+1)*2;
        }
        Ride ride = new Ride(p, supportHeight);
        if (!platform(ride, BlockPos.containing(p.position()).atY(0), ride.surface)) return false;
        RIDES.put(p.getUUID(), ride);
        CryoCastEffects.spray(p, p.position().add(ride.direction.scale(.85)).add(0, -.06, 0), .62F);
        // The kick-off: a ring of frost under the skates and the ribbon's first plan running ahead.
        AbilityEffects.send(ride.level, Kind.CRYO_RIDE_LAND, p.position(), p.position().add(ride.direction), .6F);
        p.setNoGravity(true); p.resetFallDistance();
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, .8F, 1.1F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .7F, 1.6F);
        sync(p);
        return true;
    }
    public static void input(ServerPlayer p, float forward, float strafe, boolean rise, boolean descend, boolean sprint) {
        Ride r = RIDES.get(p.getUUID());
        if (r == null || !Float.isFinite(forward) || !Float.isFinite(strafe)) return;
        r.forward = Math.clamp(forward, -1, 1); r.strafe = Math.clamp(strafe, -1, 1);
        r.rise = rise; r.descend = descend; r.sprint = sprint; r.inputAt = p.serverLevel().getGameTime();
    }
    /** Double-tapped Space: leap on the next tick, if the rider can pay for it and isn't already in the air. */
    public static void leap(ServerPlayer p) {
        Ride r = RIDES.get(p.getUUID());
        if (r != null && !r.leaping) r.leapQueued = true;
    }
    public static void changeSpeed(ServerPlayer p, int direction) {
        Ride r = RIDES.get(p.getUUID());
        if (r == null || !canStart(p) || direction == 0) return;
        r.speedStep = Math.clamp(r.speedStep + Integer.signum(direction), 1,
                Math.clamp(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID) - 2, 1, 3));
        sync(p);
    }
    /** The selected step's speed, plus what momentum adds, in blocks a tick. */
    static double speed(int step, double glide) {
        return (BASE + STEP * step) * (1 + GLIDE_BONUS * Math.clamp(glide, 0, 1));
    }
    /** Next tick's momentum. */
    static double glide(double glide, double throttle, boolean braking, boolean climbing, boolean descending, double carve) {
        if (braking) return Math.max(0, glide - GLIDE_BRAKE);
        if (throttle <= 0) return Math.max(0, glide - GLIDE_COAST);
        double next = glide + GLIDE_GAIN + (descending ? GLIDE_DOWNHILL : 0) - (climbing ? GLIDE_CLIMB : 0) - carve * GLIDE_CARVE;
        return Math.clamp(next, 0, 1);
    }
    static float ramDamage(double glide) { return (float) (RAM_DAMAGE + RAM_GLIDE_DAMAGE * Math.clamp(glide, 0, 1)); }
    private static Vec3 horizontal(ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < .001 ? Vec3.directionFromRotation(0, p.getYRot()) : look.normalize();
    }
    /** Ignore grown air steps, retaining only terrain that existed before this ride frosted it. */
    private static BlockPos ground(ServerLevel level, Vec3 near, int depth, Set<BlockPos> foundations) {
        BlockPos start = BlockPos.containing(near.add(0, -.05, 0));
        for (int dy = 0; dy <= depth; dy++) {
            BlockPos pos = start.below(dy);
            if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) return null;
            var state = level.getBlockState(pos);
            if (TemporaryBlocks.isTemporary(level, pos)) {
                if (foundations.contains(pos)) return pos;
                continue;
            }
            if (state.is(Blocks.WATER) || state.isFaceSturdy(level, pos, Direction.UP)) return pos;
        }
        return null;
    }
    private static boolean cell(Ride r, BlockPos pos, int surface) {
        if (!r.level.hasChunkAt(pos) || r.level.isOutsideBuildHeight(pos)) return false;
        boolean wasTemporary = TemporaryBlocks.isTemporary(r.level, pos);
        var original = r.level.getBlockState(pos);
        boolean foundation = !wasTemporary && (original.is(Blocks.WATER) || original.isFaceSturdy(r.level, pos, Direction.UP));
        if (!CryoBridge.lay(r.player, pos, surface, TAIL_TICKS, r.cells.contains(pos))) return false;
        BlockPos flat = pos.atY(0);
        r.treads.putLast(flat, surface);
        if (r.treads.size() > MAXIMUM_CELLS) r.treads.pollFirstEntry();
        // Riding existing ice never takes ownership of it.
        if (!TemporaryBlocks.isTemporary(r.level, pos) || wasTemporary && !r.cells.contains(pos)) return true;
        if (!original.equals(r.level.getBlockState(pos)))
            r.freshIce = new Vec3(pos.getX()+.5, surface*.5+.05, pos.getZ()+.5);
        r.cells.remove(pos); r.cells.add(pos.immutable());
        if (foundation) r.foundations.add(pos.immutable());
        else if (!wasTemporary) r.foundations.remove(pos);
        while (r.cells.size() > MAXIMUM_CELLS) {
            BlockPos old = r.cells.iterator().next();
            r.cells.remove(old); r.foundations.remove(old); TemporaryBlocks.restore(r.level, old, r.player);
        }
        return true;
    }
    private static boolean platform(Ride r, BlockPos flat, int surface) {
        BlockPos center = CryoBridge.atHeight(flat, surface);
        if (!cell(r, center, surface)) return false;
        if (SkillTreeService.has(r.player, "cryokinesis_double_weave")) {
            Vec3 centerSpray = r.freshIce;
            Direction side = CryoBridge.side(r.direction);
            widen(r, center.relative(side), surface);
            widen(r, center.relative(side.getOpposite()), surface);
            if (centerSpray != null) r.freshIce = centerSpray;
        }
        return true;
    }

    private static void widen(Ride r, BlockPos pos, int surface) {
        if (r.treads.getOrDefault(pos.atY(0), surface) == surface) cell(r, pos, surface);
    }

    private static boolean ribbon(Ride r, Vec3 from, Vec3 to, int slope) {
        int height = r.surface;
        for (BlockPos flat : CryoBridge.route(from, to)) {
            Integer laid = r.treads.get(flat);
            // The ribbon retains its steps when the rider changes slope or carves back over it.
            if (laid != null && Math.abs(laid - height) <= 2) height = laid;
            else height = nextTread(r, flat, height, slope);
            if (!platform(r, flat, height)) return false;
        }
        r.surface = height;
        return true;
    }

    private static int nextTread(Ride r, BlockPos flat, int height, int slope) {
        double y = r.player.getY();
        BlockPos terrain = ground(r.level, Vec3.atCenterOf(flat).with(Direction.Axis.Y, y), 8, r.foundations);
        int floor = terrain != null ? (terrain.getY() + 1) * 2
                : Math.max(r.level.getMinBuildHeight() * 2 + 1, r.groundTop - HEIGHT_LIMIT);
        boolean supported = slope > 0 ? y >= height * .5 - .05 : y <= height * .5 + .55;
        if (slope == 0 || !supported || r.age - r.lastSlope < SLOPE_TICKS) return Math.max(floor, height);
        int next = Math.clamp(height + slope, floor, Math.max(floor, r.groundTop + HEIGHT_LIMIT));
        // Leave the tread under the rider intact. The next rise starts beyond their leading edge.
        if (next > height && new AABB(flat).move(0, y, 0).intersects(r.player.getBoundingBox())) return height;
        if (next != height) r.lastSlope = r.age;
        return next;
    }

    private static Vec3 followTread(ServerPlayer p, Vec3 forward, double top) {
        Vec3 start = p.position();
        double lift = top + .015 - start.y;
        double vertical = Math.clamp(lift * .65, -.32, .28);
        if (vertical < 0) {
            // Land flush on the old tread when the rider is still crossing its edge.
            AABB body = p.getBoundingBox();
            vertical = Shapes.collide(Direction.Axis.Y, body,
                    p.level().getBlockCollisions(p, body.expandTowards(0, vertical, 0)), vertical);
        }
        Vec3 elevated = SpeedService.swept(p, new Vec3(0, vertical, 0));
        Vec3 end = SpeedService.sweptFrom(p, elevated, forward, point -> true, true);
        double covered = end.subtract(elevated).horizontalDistanceSqr();
        if (lift > vertical && covered + 1e-5 < forward.horizontalDistanceSqr()) {
            // Clear the face of the new half step before crossing it, matching vanilla's Y-first movement.
            Vec3 raised = SpeedService.swept(p, new Vec3(0, Math.min(.55, lift), 0));
            Vec3 further = SpeedService.sweptFrom(p, raised, forward, point -> true, true);
            if (further.subtract(raised).horizontalDistanceSqr() > covered) end = further;
        }
        return end.subtract(start);
    }
    public static void tick(ServerPlayer p) {
        Ride r = RIDES.get(p.getUUID());
        if (r == null) return;
        if (r.tickedAt == r.level.getGameTime()) return;
        r.tickedAt = r.level.getGameTime();
        if (r.level != p.level() || !canStart(p)) { stop(p, true); return; }
        r.age++;
        if (r.level.getGameTime() - r.inputAt > 10) { r.forward = r.strafe = 0; r.rise = r.descend = r.sprint = false; }
        int level = com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID);
        r.speedStep = Math.min(r.speedStep, Math.clamp(level - 2, 1, 3));
        boolean steady = SkillTreeService.has(p, "cryokinesis_1_0");
        Vec3 desiredDirection = horizontal(p).add(Vec3.directionFromRotation(0, p.getYRot() - 90).scale(r.strafe * .65));
        Vec3 was = r.direction;
        if (desiredDirection.lengthSqr() > .001) r.direction = r.direction.lerp(desiredDirection.normalize(), steady ? .24 : .16).normalize();
        double throttle = Math.clamp(r.forward, 0, 1);
        if (r.forward == 0 && (r.rise || r.descend)) throttle = 1;
        boolean braking = r.forward < 0;
        // Sure Footing holds the line: half the momentum is lost in a carve.
        double carve = Math.acos(Math.clamp(was.dot(r.direction), -1, 1)) * (steady ? .5 : 1);
        // In the air the momentum you took off with is kept as it is.
        if (!r.leaping) r.glide = glide(r.glide, throttle, braking, r.rise, r.descend, carve);
        // Let go of the keys and you coast on your momentum; S brakes.
        boolean coasting = !braking && throttle == 0 && r.glide > .02;
        double pace = speed(r.speedStep, r.glide) * (r.sprint ? SPRINT : 1);
        double speed = braking ? 0 : coasting ? pace * r.glide : pace * throttle;
        double travel = p.position().distanceTo(r.previous);
        r.previous = p.position();
        if (r.age % 20 == 0) {
            int drain = speed > .05 ? DRAIN_MOVING : DRAIN_STILL;
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(p, drain)) { stop(p, true); return; }
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.straining(p)) MasteryService.awardEnergySpent(p, drain);
        }
        BlockPos actual = ground(r.level, p.position(), 8, r.foundations);
        if (actual != null) { r.groundTop = (actual.getY() + 1) * 2; r.unsupported = 0; }
        else if (travel > .04 && !r.leaping) r.unsupported += Math.min(2, travel);
        double ceiling = (r.groundTop + HEIGHT_LIMIT) * .5 + (r.leaping ? LEAP_HEADROOM : .25);
        if (r.unsupported > 6 || p.getY() > ceiling) { stop(p, true); return; }
        if (r.leapQueued) {
            r.leapQueued = false;
            if (!r.leaping) startLeap(r, speed);
        }
        Vec3 velocity;
        if (r.leaping) {
            velocity = flyLeap(r);
        } else {
            int slope = speed > .05 ? Boolean.compare(r.rise, r.descend) : 0;
            Vec3 desired = r.direction.scale(speed);
            double grip = braking || speed == 0 ? steady ? .56 : .45 : coasting ? .1 : .36;
            Vec3 forward = p.getDeltaMovement().multiply(1,0,1).lerp(desired, grip);
            Vec3 travelDirection = forward.horizontalDistanceSqr() > .01 ? forward.normalize() : r.direction;
            Vec3 ahead = p.position().add(travelDirection.scale(Math.max(.9, forward.horizontalDistance() + .4)));
            if (!ribbon(r, p.position(), ahead, slope)) { stop(p, true); return; }
            velocity = followTread(p, forward, r.surface * .5);
            if (velocity.lengthSqr() < 1e-5 && forward.horizontalDistanceSqr() >= .01) { stop(p, true); return; }
        }
        p.setDeltaMovement(velocity); p.hurtMarked = true; p.resetFallDistance();
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        // Every tick a short stretch of the carve: the blades' grooves, the plan of the ribbon ahead, the spray at speed.
        if (!r.leaping && velocity.horizontalDistanceSqr() > 1e-4)
            AbilityEffects.send(r.level, Kind.CRYO_RIDE, p.position(), p.position().add(velocity), (float) (1.05 + r.glide));
        if (r.age % 4 == 0 && r.freshIce != null) {
            CryoCastEffects.spray(p, r.freshIce, .72F);
            r.freshIce = null;
        }
        ram(r, velocity);
        if (r.age % 10 == 0 && travel > .08 && SkillTreeService.has(p, "cryokinesis_1_2")) {
            for (LivingEntity enemy : r.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(2.5),
                    e -> ExpansionSkills.hostile(p, e) && Targeting.reachSqr(e, p) < 6.25 && p.hasLineOfSight(e)).stream().limit(12).toList())
                CryoService.chill(enemy, 20, p);
        }
        if (r.age % 5 == 0) sync(p);
    }

    // ------------------------------------------------------------------ the leap

    private static void startLeap(Ride r, double speed) {
        ServerPlayer p = r.player;
        if (!PlayerEnergyService.drain(p, LEAP_COST)) { PlayerEnergyService.refused(p); return; }
        MasteryService.awardEnergySpent(p, LEAP_COST);
        double pace = Math.max(p.getDeltaMovement().horizontalDistance(), Math.max(speed, .3));
        r.air = r.direction.scale(pace).add(0, LEAP_LIFT, 0);
        r.leaping = true;
        r.leapAge = 0;
        r.takeoff = r.surface;
        Vec3 landing = landing(r, p.position(), r.air);
        // The ribbon flicks up under the skates, the arc's plan runs ahead and a ring marks where you'll come down.
        AbilityEffects.send(r.level, Kind.CRYO_RIDE_LEAP, p.position(), landing, (float) Math.max(.5, r.apex));
        r.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 1.8F);
        r.level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .7F, 1.5F);
        sync(p);
    }

    /** Where the glacier catches you: your take-off height, the ground if it is higher, or the ground if you hold Shift. */
    private static int catchSurface(Ride r, Vec3 at) {
        BlockPos terrain = ground(r.level, at, 8, r.foundations);
        if (terrain == null) return r.takeoff;
        int ground = (terrain.getY() + 1) * 2;
        return r.descend ? ground : Math.max(r.takeoff, ground);
    }

    /** Where the arc comes down if nothing is in its way (for the landing ring), noting its height on the way. */
    private static Vec3 landing(Ride r, Vec3 from, Vec3 air) {
        Vec3 pos = from;
        double vy = air.y;
        r.apex = 0;
        for (int i = 0; i < 80; i++) {
            vy = (vy - GRAVITY) * .98;
            int at = catchSurface(r, pos);
            if (vy < 0 && pos.y + vy <= at * .5 + .02) return new Vec3(pos.x + air.x, at * .5, pos.z + air.z);
            pos = pos.add(air.x, vy, air.z);
            r.apex = Math.max(r.apex, pos.y - from.y);
        }
        return pos;
    }

    private static Vec3 flyLeap(Ride r) {
        ServerPlayer p = r.player;
        r.leapAge++;
        Vec3 flat = new Vec3(r.air.x, 0, r.air.z);
        double pace = flat.length();
        // A little air control: the arc bends toward where you look and keeps its pace.
        Vec3 heading = pace < 1e-3 ? r.direction : flat.scale(1 / pace).lerp(r.direction, .1).normalize();
        flat = heading.scale(pace);
        double vy = (r.air.y - GRAVITY) * .98;
        int catchAt = catchSurface(r, p.position());
        // Caught a tick early: a real client moves the body a tick before the server hears of it, so a catch on the
        // last tick of the fall left the feet a frame below the tread (or on the grass under it) before snapping up.
        boolean caught = vy < 0 && p.getY() + vy * 2 <= catchAt * .5 + .02;
        if (caught) {
            // The glacier rises to meet you: the tread is there before your feet are.
            vy = Math.max(vy, catchAt * .5 + .015 - p.getY());
            r.surface = catchAt;
            platform(r, BlockPos.containing(p.position()).atY(0), catchAt);
            platform(r, BlockPos.containing(p.position().add(flat)).atY(0), catchAt);
        }
        Vec3 want = new Vec3(flat.x, vy, flat.z);
        Vec3 end = SpeedService.swept(p, want);
        Vec3 moved = end.subtract(p.position());
        if (vy > 0 && moved.y < vy - 1e-3) vy = 0;
        // Something solid came up under you first (a roof, a hill, the ribbon): you've landed on it.
        boolean onSomething = !caught && vy < 0 && moved.y > vy + 1e-3;
        r.air = new Vec3(flat.x, vy, flat.z);
        if (caught || onSomething || r.leapAge > 80) land(r, end, onSomething);
        return moved;
    }

    private static void land(Ride r, Vec3 at, boolean onSomething) {
        ServerPlayer p = r.player;
        if (onSomething) {
            r.surface = (int) Math.round(at.y * 2);
            platform(r, BlockPos.containing(at).atY(0), r.surface);
        }
        r.leaping = false;
        r.air = Vec3.ZERO;
        r.lastSlope = r.age;
        AbilityEffects.send(r.level, Kind.CRYO_RIDE_LAND, at, at.add(r.direction), (float) (1 + r.glide));
        r.level.playSound(null, BlockPos.containing(at), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1F, 1.2F);
        r.level.playSound(null, BlockPos.containing(at), SoundEvents.POWDER_SNOW_FALL, SoundSource.PLAYERS, 1F, .8F);
        // Frost runs out from the landing over whatever is threatening you.
        for (LivingEntity foe : Danger.threats(p, p, LANDING_RADIUS + 1)) {
            if (!ExpansionSkills.hostile(p, foe) || foe.position().distanceToSqr(at) > LANDING_RADIUS * LANDING_RADIUS) continue;
            CryoService.chill(foe, LANDING_CHILL, p);
            Vec3 away = foe.position().subtract(at).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? r.direction : away.normalize();
            foe.setDeltaMovement(foe.getDeltaMovement().add(away.scale(.5)).add(0, .2, 0));
            foe.hurtMarked = true;
        }
        sync(p);
    }

    // ------------------------------------------------------------------ ramming

    /** At speed, whatever is threatening you in your lane is struck aside and chilled, once a second at most. */
    private static void ram(Ride r, Vec3 velocity) {
        double pace = velocity.horizontalDistance();
        if (pace < RAM_SPEED) return;
        ServerPlayer p = r.player;
        long now = r.level.getGameTime();
        r.rammed.values().removeIf(at -> now - at > RAM_REST);
        Vec3 dir = velocity.multiply(1, 0, 1).normalize(), side = new Vec3(-dir.z, 0, dir.x);
        AABB lane = p.getBoundingBox().expandTowards(velocity).inflate(.45, .1, .45);
        for (LivingEntity foe : Danger.threats(p, p, 3 + pace * 2)) {
            if (r.rammed.containsKey(foe.getId()) || !foe.getBoundingBox().intersects(lane) || !ExpansionSkills.hostile(p, foe)) continue;
            float damage = ramDamage(r.glide);
            if (!PlayerEnergyService.drain(p, damage * RAM_COST)) { PlayerEnergyService.refused(p); return; }
            MasteryService.awardEnergySpent(p, (int) (damage * RAM_COST));
            r.rammed.put(foe.getId(), now);
            CryoService.coldHit(p, foe, damage);
            CryoService.chill(foe, 40, p);
            double s = foe.position().subtract(p.position()).dot(side) >= 0 ? 1 : -1;
            foe.setDeltaMovement(foe.getDeltaMovement().add(side.scale(s * .8)).add(dir.scale(.45)).add(0, .35, 0));
            foe.hurtMarked = true;
            Vec3 hit = foe.getBoundingBox().getCenter();
            AbilityEffects.send(r.level, Kind.CRYO_RIDE_RAM, hit, hit.add(dir), damage);
            r.level.playSound(null, foe.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .8F, 1.3F);
            r.level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, .9F, 1F);
        }
    }

    // ------------------------------------------------------------------ ending

    /** Held rides also run for fake players, which have no level-driven player tick. */
    public static void tickAll() {
        for (Ride ride : List.copyOf(RIDES.values())) tick(ride.player);
    }

    /**
     * The player let go (or pressed the key again): at speed the ribbon's end curls into a lip that throws them on, and
     * they sail down under Slow Falling; slower, they simply step off.
     */
    public static void release(ServerPlayer p) {
        Ride r = RIDES.get(p.getUUID());
        if (r == null) return;
        Vec3 flat = p.getDeltaMovement().multiply(1, 0, 1);
        boolean launch = !r.leaping && p.isAlive() && flat.horizontalDistance() >= LAUNCH_SPEED;
        stop(p, true);
        if (!launch) return;
        double lift = p.level().noCollision(p, p.getBoundingBox().move(0, 1.2, 0)) ? LAUNCH_LIFT : 0;
        p.setDeltaMovement(flat.x, lift, flat.z);
        p.hurtMarked = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        AbilityEffects.send(p.serverLevel(), Kind.CRYO_RIDE_LAUNCH, p.position(), p.position().add(flat.normalize()),
                (float) flat.horizontalDistance());
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 1.3F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .8F, .9F);
    }

    public static void stop(ServerPlayer p, boolean safe) {
        Ride r = RIDES.remove(p.getUUID());
        if (r == null) return;
        p.setNoGravity(r.priorNoGravity);
        p.setDeltaMovement(p.getDeltaMovement().multiply(.4, r.leaping ? .4 : 1, .4));
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.resetFallDistance();
        if (safe && p.isAlive()) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
        sync(p);
    }
    public static void forget(ServerPlayer p) { stop(p, false); }
    public static void clear() { for (Ride r : List.copyOf(RIDES.values())) stop(r.player, false); }
    public static void sync(ServerPlayer p) {
        CryoRideStatePayload.send(p, isRiding(p), speedStep(p), (float) rideSpeed(p), (float) glide(p), isLeaping(p));
    }
}
