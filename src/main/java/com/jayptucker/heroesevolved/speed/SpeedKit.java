package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SpeedCyclonePayload;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import net.minecraft.ChatFormatting;
import com.jayptucker.heroesevolved.network.CycloneStatusPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Superspeed's Cyclone: run rings round where they stand, and the wind drags foes in and up, then throws them. A tap is one lap, and
 * everybody inside is pulled to the middle. Held, the ring rises into a tornado that draws in everything for 24 blocks, carries it up
 * its funnel and leaves it no air; held three seconds more, it stands on its own for thirty. Run backwards, it's a vacuum: the air goes
 * out of it, and fires and other people's whirlwinds go with it. The key's six presses are in {@link Laps}.
 */
public final class SpeedKit {
    /** How long a ring runs on once it's been let go of after its first lap. */
    public static final int CYCLONE_TICKS = 60;
    public static final double CYCLONE_RADIUS = 6.5;
    /**
     * Hold Cyclone this long and the ring rises into a tornado. Keep holding while it stands for {@code TORNADO_ANCHOR}
     * ticks and it is anchored: let go and it stands without you, until {@code TORNADO_STAND} ticks after it rose.
     * The owned vortex pays upkeep every tick, including after anchoring. Let go before anchoring and it comes down.
     */
    public static final int TORNADO_HOLD = 190, TORNADO_ANCHOR = 60, TORNADO_STAND = 600, TORNADO_ENERGY = 4;
    /** How far the tornado draws things in, in blocks. */
    public static final double TORNADO_PULL = 24;
    /**
     * A Cyclone's speed is set with the scroll wheel while it runs, from 1 to the runner's fastest run setting, starting
     * at their current one. Run backwards it is a vacuum: the air is dragged out of the ring, so whatever is
     * caught can't breathe, burns out and is held where it is, and it never rises; held, it lasts up to
     * {@link #VACUUM_TICKS} ticks (upkeep from its first tick). Forwards, it is the wind that drags them round
     * and up and, held, rises into a tornado, unless a radioactive player or a villager in meltdown is inside the ring:
     * nobody lifts a reactor into the wind. Laps at {@link #COOL} or slower make no heat.
     */
    public static final int COOL = 2, VACUUM_TICKS = 200;
    /**
     * How a vacuum takes the breath of whatever it holds: {@code VACUUM_AIR} air dragged out a tick (vanilla gives back
     * four out of water, so a full breath is gone in a second), and how long something that doesn't breathe (the
     * undead, a fish, a guardian) holds out before the falling pressure tears at it instead: the same second. From
     * then it chokes every half second until it leaves the ring, so even a tapped three-second vacuum bites.
     */
    public static final int VACUUM_AIR = 20, VACUUM_GASP = 20;

    private static final class Cyclone {
        final ServerPlayer player; final ServerLevel level; final Vec3 center; long start; final int tier;
        /** When the run began (never reset, unlike {@code start}), and the laps the body is carried round from then. */
        final long born; CycloneGeometry.Laps laps;
        final Set<UUID> caught = new HashSet<>();
        /** How many ticks each creature has been held in the vacuum without a breath; out of the ring, it breathes again. */
        final Map<UUID, Integer> airless = new HashMap<>();
        /** The key is still down; the tick its tornado began to rise, or -1; the runner has left it standing alone. */
        boolean held, free; long tornado = -1;
        /** How fast it runs (the scroll wheel), and whether a reactor in the ring has kept it from rising. */
        int speed = 1, sentMode = -1; boolean reactor;
        /** The other way round, with the air going out of it; and let go of before its first lap was over. */
        boolean backwards, once;
        Cyclone(ServerPlayer player, ServerLevel level, Vec3 center, long start, int tier) {
            this.player = player; this.level = level; this.center = center; this.start = start; this.tier = tier;
            born = start;
        }
        /** Ticks since the run began, on the laps' clock. */
        float lapAge(long now) { return now - born; }
    }

    private static final Map<UUID, Cyclone> CYCLONES = new HashMap<>();

    private SpeedKit() {}

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    private static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
    }

    // ------------------------------------------------------------------
    // Cyclone
    // ------------------------------------------------------------------

    public static boolean cycloning(ServerPlayer p) { return CYCLONES.containsKey(p.getUUID()); }

    /** True once the key has been held long enough for the ring to rise into a tornado. */
    public static boolean tornado(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && c.tornado >= 0; }

    /** Run rings around where you stand for three seconds (it never rises into a tornado). */
    public static boolean cyclone(ServerPlayer p, int tier) { return cyclone(p, tier, false); }
    public static boolean cyclone(ServerPlayer p, int tier, boolean held) { return cyclone(p, tier, held, false); }

    /**
     * Run rings around where you stand. While {@code held}, keeping the key down for {@link #TORNADO_HOLD} ticks
     * raises the ring into a tornado that stands as long as the key is held. {@code backwards}, it is a vacuum.
     */
    public static boolean cyclone(ServerPlayer p, int tier, boolean held, boolean backwards) {
        if (cycloning(p)) return false;
        Cyclone c = new Cyclone(p, p.serverLevel(), p.position(), now(p), tier);
        c.held = held;
        c.backwards = backwards;
        c.speed = SpeedService.speedStep(p);
        // The runner sets off from where they faced, as fast as the setting they start at.
        c.laps = CycloneGeometry.Laps.start((p.getYRot() + 90) * (float) Math.PI / 180, backwards ? -c.speed : c.speed);
        CYCLONES.put(p.getUUID(), c);
        Laps.over(p);
        if (held) com.jayptucker.heroesevolved.energy.StaminaDrain.start(p, "speed_cyclone",
                com.jayptucker.heroesevolved.ability.PowerBalance.drain("speed_cyclone", TORNADO_ENERGY), false,
                () -> { Cyclone ended = CYCLONES.remove(p.getUUID()); if (ended != null) release(ended, now(p)); });
        status(c);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        sync(c, now(p), false);
        return true;
    }

    /**
     * Where the runner's body goes this tick: along the ring's schedule, on the floor {@link CycloneGeometry#floor}
     * finds (up or down a block or two from where the ring began), walked in half-block steps so a wall between two
     * ticks still stops it. Null when the way is blocked: a wall, a climb of more than two blocks, fire or lava.
     */
    private static Vec3 lap(Cyclone c, ServerPlayer p, long now) {
        float age = c.lapAge(now);
        Vec3 to = CycloneGeometry.runner(c.center, CYCLONE_RADIUS, c.laps, age), at = p.position();
        int steps = Math.max(1, (int) Math.ceil(at.subtract(to).horizontalDistance() / .5));
        for (int i = 1; i <= steps; i++) {
            Vec3 flat = i == steps ? to : CycloneGeometry.runner(c.center, CYCLONE_RADIUS, c.laps, age - 1 + i / (float) steps);
            double floor = CycloneGeometry.floor(c.level, flat.x, flat.z, c.center.y);
            if (Double.isNaN(floor) || floor - at.y > CycloneGeometry.STEP + 1e-6) return null;
            Vec3 step = new Vec3(flat.x, floor, flat.z);
            // Fire on the path is blown out by the laps' wind rather than ending them.
            if (!SpeedService.safe(p, step) && (com.jayptucker.heroesevolved.ability.service.Elements.blowOut(p, c.level,
                    p.getBoundingBox().move(step.subtract(p.position())), 4) == 0 || !SpeedService.safe(p, step))) return null;
            at = step;
        }
        return at;
    }

    /** Is this Cyclone run backwards, so a vacuum? */
    private static boolean vacuum(Cyclone c) { return c.tornado < 0 && c.backwards; }

    /** A Cyclone's speed setting, or 0 if they aren't running one (for tests and the HUD). */
    public static int cycloneSpeed(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c == null || c.free ? 0 : c.speed; }

    /** Is this runner's Cyclone a vacuum right now? */
    public static boolean vacuum(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && !c.free && vacuum(c); }

    /** The scroll wheel while a Cyclone runs: one setting faster or slower, from 1 to the runner's fastest. */
    public static void cycloneSpeed(ServerPlayer p, int direction) {
        Cyclone c = CYCLONES.get(p.getUUID());
        if (c == null || c.free || direction == 0) return;
        int before = c.speed;
        c.speed = Math.clamp(c.speed + Integer.signum(direction), 1, SpeedService.maximumSpeedStep(p));
        if (c.speed == before) return;
        long now = now(p);
        // The runner speeds up or eases off from wherever they are on the ring; everyone is told the new laps at once.
        c.laps = c.laps.toward(c.lapAge(now), CycloneGeometry.lapSpeed(c.speed) * (c.backwards ? -1 : 1));
        sync(c, now, false);
        Vec3 at = p.position();
        p.serverLevel().playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS,
                1.0F, 0.6F + 0.2F * c.speed);
        // Faster: the air cracks round the runner as they break into the next pace. Slower: their feet skid.
        if (c.speed > before) p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, 0.5F + 0.1F * c.speed, 1.1F + 0.12F * c.speed);
        else p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.SAND_STEP, SoundSource.PLAYERS, 0.9F, 0.7F);
        status(c);
    }

    private static int mode(Cyclone c) {
        return c.tornado >= 0 ? CycloneStatusPayload.TORNADO : c.reactor ? CycloneStatusPayload.REACTOR
                : vacuum(c) ? CycloneStatusPayload.VACUUM : CycloneStatusPayload.RING;
    }

    /** Tells the runner how their Cyclone runs (or that it's over), for the HUD and the scroll wheel. */
    private static void status(Cyclone c) {
        c.sentMode = mode(c);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(c.player,
                new CycloneStatusPayload(c.speed, SpeedService.maximumSpeedStep(c.player), c.sentMode));
    }

    private static void statusOver(ServerPlayer p) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new CycloneStatusPayload(0, 0, 0));
    }

    /** A radioactive player or a villager in meltdown inside the ring: it won't rise round them. */
    private static boolean reactorInside(Cyclone c) {
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e != c.player && e.isAlive() && e.position().subtract(c.center).horizontalDistanceSqr() <= (CYCLONE_RADIUS + 1) * (CYCLONE_RADIUS + 1)))
            if (com.jayptucker.heroesevolved.hazard.Suits.radioactive(e) || com.jayptucker.heroesevolved.village.VillagerMeltdown.critical(e)) return true;
        return false;
    }

    /** True once the tornado stands on its own and its runner has gone. */
    public static boolean standing(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && c.free; }

    /**
     * The key was let go: a ring runs out its three seconds; a tornado not yet anchored breaks now; an anchored
     * one stands on without its runner.
     */
    public static void releaseCyclone(ServerPlayer p) {
        Cyclone c = CYCLONES.get(p.getUUID());
        if (c == null) return;
        c.held = false;
        if (now(p) - c.start < WakeGeometry.LAPS) c.once = true;
        if (c.tornado < 0 || c.free) return;
        long now = now(p);
        if (now - c.tornado >= TORNADO_ANCHOR) letGo(c, now);
        else { CYCLONES.remove(p.getUUID()); release(c, now); }
    }

    /** The runner steps out of their tornado; it keeps turning where it stands. */
    private static void letGo(Cyclone c, long now) {
        c.free = true;
        statusOver(c.player);
        c.player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        sync(c, now, false);
    }

    private static void sync(Cyclone c, long now, boolean ended) {
        // Its age is the laps' clock, which a tornado falling back into a vacuum does not restart.
        SpeedCyclonePayload.send(c.level, c.player, c.center, (float) CYCLONE_RADIUS, (int) (now - c.born),
                c.tornado < 0 ? -1 : (int) (now - c.tornado), ended, c.free, SpeedCyclonePayload.SPEED, c.laps);
    }

    private static void tickCyclones(long now) {
        for (var entry : List.copyOf(CYCLONES.entrySet())) {
            Cyclone c = entry.getValue();
            ServerPlayer p = c.player;
            long age = now - c.start;
            long built = c.tornado < 0 ? -1 : now - c.tornado;
            if (!c.free && (!PowerRules.canAct(p) || p.level() != c.level || p.isRemoved() || !p.isAlive())) {
                // An anchored tornado outlasts its runner; anything else ends with them.
                if (built >= TORNADO_ANCHOR && !p.isRemoved()) letGo(c, now);
                else { CYCLONES.remove(entry.getKey()); com.jayptucker.heroesevolved.energy.StaminaDrain.stop(p, "speed_cyclone"); statusOver(p); sync(c, now, true); continue; }
            }
            if (c.tornado < 0 && c.held && age >= TORNADO_HOLD && !vacuum(c)) {
                if (reactorInside(c)) {
                    if (!c.reactor) p.displayClientMessage(Component.literal("You can't lift a reactor into the wind. It stays a ring.")
                            .withStyle(ChatFormatting.GOLD), true);
                    c.reactor = true;
                } else { c.reactor = false; rise(c, now); built = 0; }
            }
            // A ring lasts three seconds; held, a vacuum (or a ring a reactor keeps down) lasts as long as it is paid for.
            boolean lingers = c.held;
            // One lap, if that's all they pressed for: everybody in it to the middle.
            if (c.once && c.tornado < 0 && age >= WakeGeometry.LAPS) { CYCLONES.remove(entry.getKey()); middle(c, now); continue; }
            int ringTicks = vacuum(c) || c.reactor ? VACUUM_TICKS : TORNADO_HOLD + 1;
            if (c.tornado < 0 && age >= (lingers ? ringTicks : CYCLONE_TICKS)) { CYCLONES.remove(entry.getKey()); release(c, now); continue; }
            if (built >= TORNADO_STAND) { CYCLONES.remove(entry.getKey()); release(c, now); continue; }
            if (built == TORNADO_ANCHOR) anchor(c);
            if (!c.free) {
                // The visible runner is also the body enemies can hit.
                Vec3 next = lap(c, p, now);
                if (next == null) {
                    CYCLONES.remove(entry.getKey()); release(c, now); continue;
                }
                p.teleportTo(c.level, next.x, next.y, next.z, p.getYRot(), p.getXRot());
                p.setPos(next);
                push(p, Vec3.ZERO);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, 6, false, false, false));
                p.fallDistance = 0;
            }
            if (c.tornado >= 0) twister(c, now); else if (vacuum(c)) vacuumRing(c, age); else ring(c, age);
            if (!vacuum(c)) Laps.beside(p, c.level, c.center, c.tornado >= 0, c.tier, now - c.born);
            else if (age % 5 == 0) calm(c);
            // The wind of the laps (or the airless vacuum) puts out fire inside the ring; a risen tornado does its own.
            if (c.tornado < 0 && age % 5 == 0)
                com.jayptucker.heroesevolved.ability.service.Elements.blowOut(p, c.level,
                        com.jayptucker.heroesevolved.ability.service.Elements.groundRing(c.center, CYCLONE_RADIUS + 1), 24);
            if (mode(c) != c.sentMode) status(c);
            if (age % 20 == 0 && age > 0) sync(c, now, false);
            // The rush of the laps: quicker, louder and higher the faster they run.
            int beat = Math.max(4, 10 - c.speed);
            if (age % beat == 0) c.level.playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS,
                    c.tornado >= 0 ? 1.6F : 0.7F + 0.08F * c.speed, c.tornado >= 0 ? 0.7F : 1.0F + 0.13F * c.speed);
        }
    }

    /** The ring: three seconds of wind dragging enemies round and up, flinging their shots away. */
    private static void ring(Cyclone c, long age) {
        ServerPlayer p = c.player;
        for (Entity e : c.level.getEntities(p, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e instanceof Projectile || e instanceof LivingEntity l && SpeedService.canHit(p, l))) {
            Vec3 radial = e.position().subtract(c.center).multiply(1, 0, 1);
            double distance = radial.length();
            if (distance > CYCLONE_RADIUS + 1) continue;
            Vec3 out = distance < 1.0E-3 ? new Vec3(1, 0, 0) : radial.scale(1 / distance);
            if (e instanceof Projectile shot) { fling(p, shot, out); continue; }
            LivingEntity living = (LivingEntity) e;
            c.caught.add(living.getUUID());
            Vec3 around = new Vec3(-out.z, 0, out.x);
            // Faster settings drag harder: speed 3 is the old wind, 6 half again as strong.
            double drag = 0.75 + 0.08 * c.speed;
            // With an eye in it, nothing's let into the middle.
            double pull = distance > (SpeedMoves.has(p, SpeedSkills.EYE) ? 4.2 : 2.5) ? -0.14 : 0.1;
            double lift = Math.min(0.12, 0.04 + age * 0.0015);
            push(living, around.scale(0.6 * drag).add(out.scale(pull)).add(0, living.getY() - c.center.y < 3.5 ? lift : 0, 0));
            living.fallDistance = 0;
            // Balanced to its stamina (tools/balance.py): 1.2 + 0.3 a tier every half second, about 12 a target at Level 6,
            // a little more at the top speeds.
            if (age % 10 == 0 && (!c.held || age >= TORNADO_HOLD - 30)) SpeedService.hit(p, living, (1.2F + c.tier * 0.3F) * (0.85F + 0.05F * c.speed) * (living instanceof ServerPlayer ? 0.6F : 1));
        }
    }

    /**
     * A slow Cyclone: the air is dragged out of the ring. Whatever is caught is held where it is (no lift), can't
     * breathe (see {@link #suffocate}), and burns out; shots are still flung away.
     */
    private static void vacuumRing(Cyclone c, long age) {
        ServerPlayer p = c.player;
        if (age % 10 == 0) SetPiecePayload.send(c.level, Piece.SPEED_VACUUM, c.center, c.center.add(0, 1, 0), (float) CYCLONE_RADIUS, p);
        Set<UUID> inside = new HashSet<>();
        for (Entity e : c.level.getEntities(p, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e instanceof Projectile || e instanceof LivingEntity l && SpeedService.canHit(p, l))) {
            Vec3 radial = e.position().subtract(c.center).multiply(1, 0, 1);
            double distance = radial.length();
            if (distance > CYCLONE_RADIUS + 1) continue;
            Vec3 out = distance < 1.0E-3 ? new Vec3(1, 0, 0) : radial.scale(1 / distance);
            if (e instanceof Projectile shot) { fling(p, shot, out); continue; }
            LivingEntity living = (LivingEntity) e;
            c.caught.add(living.getUUID());
            // Held: their motion bleeds away, and the low pressure draws them a little toward the eye.
            Vec3 held = living.getDeltaMovement().multiply(0.2, 1, 0.2);
            if (distance > 2.5) held = held.add(out.scale(-0.05));
            living.setDeltaMovement(held);
            living.hurtMarked = true;
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 2, false, false));
            living.fallDistance = 0;
            if (living.isOnFire()) living.clearFire();
            inside.add(living.getUUID());
            suffocate(c, living, c.airless.merge(living.getUUID(), 1, Integer::sum));
        }
        c.airless.keySet().retainAll(inside);
    }

    /**
     * Held in the vacuum for {@code held} ticks. Anything that breathes has its air dragged out ({@link #VACUUM_AIR} a
     * tick, so a player watches their bubbles go); once it's gone, or after {@link #VACUUM_GASP} ticks for something
     * that doesn't breathe (the undead once shrugged the vacuum off: Trello, December 2026), it chokes every half
     * second, and its breath is drawn out of it toward the eye. Choking is drowning in the air: it ignores armour,
     * throws nobody back, and the runner is credited with the death.
     */
    private static void suffocate(Cyclone c, LivingEntity living, int held) {
        if (living instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().invulnerable) return;
        boolean breathes = !living.canBreatheUnderwater();
        if (breathes) living.setAirSupply(Math.max(-20, living.getAirSupply() - VACUUM_AIR));
        boolean out = breathes ? living.getAirSupply() <= -20 : held >= VACUUM_GASP;
        if (!out || held % 10 != 0) return;
        float harm = (1.0F + c.tier * 0.25F) * (living instanceof ServerPlayer ? 0.6F : 1);
        living.hurt(c.player.damageSources().source(net.minecraft.world.damagesource.DamageTypes.DROWN, c.player), harm);
        SetPiecePayload.send(c.level, Piece.SPEED_GASP, living.getEyePosition(), c.center.add(0, 1, 0), living.getBbWidth(), living);
    }

    /** How many ticks this creature has been held without a breath in a runner's vacuum, or 0 (for tests). */
    public static int airless(ServerPlayer runner, LivingEntity caught) {
        Cyclone c = CYCLONES.get(runner.getUUID());
        return c == null ? 0 : c.airless.getOrDefault(caught.getUUID(), 0);
    }

    /** Nobody else's wind lasts with the air going out of it. */
    private static void calm(Cyclone c) {
        for (Cyclone o : List.copyOf(CYCLONES.values()))
            if (o != c && o.level == c.level && o.center.distanceToSqr(c.center) < 18 * 18 && SpeedService.canHit(c.player, o.player)) { CYCLONES.remove(o.player.getUUID()); release(o, now(c.player)); }
        for (ServerPlayer q : c.level.players())
            if (q != c.player && q.distanceToSqr(c.center) < 24 * 24 && SpeedService.canHit(c.player, q)) com.jayptucker.heroesevolved.flight.FlightService.cancelCyclone(q);
    }
    /** Whether {@code e} is standing in the calm of somebody's Cyclone (Eye of It), and {@code by} isn't. */
    static boolean calm(Entity e, Entity by) {
        for (Cyclone c : CYCLONES.values()) {
            if (vacuum(c) || c.level != e.level() || !SpeedMoves.has(c.player, SpeedSkills.EYE) || e != c.player && !com.jayptucker.heroesevolved.team.Allies.allied(c.player, e)) continue;
            if (e != c.player && e.position().subtract(c.center).horizontalDistanceSqr() > 9) continue;
            if (by == null || by.position().subtract(c.center).horizontalDistanceSqr() > 9) return true;
        }
        return false;
    }

    private static void fling(ServerPlayer p, Projectile shot, Vec3 out) {
        if (shot.getOwner() == p || shot.getOwner() != null && p.isAlliedTo(shot.getOwner())) return;
        push(shot, out.scale(1.2).add(0, 0.15, 0));
    }

    /** Held long enough, the ring rises: the wind climbs into a funnel over the runner. */
    private static void rise(Cyclone c, long now) {
        c.tornado = now;
        sync(c, now, false);
        Vec3 o = c.center;
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.6F, 0.45F);
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 1.4F, 0.6F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, o, 24, 0.35F, 30);
    }

    /** Held long enough, the tornado is anchored: it can stand without its runner, while its upkeep is paid. */
    private static void anchor(Cyclone c) {
        Vec3 o = c.center;
        c.level.playSound(null, o.x, o.y + 6, o.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9F, 0.7F);
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.4F, 0.5F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, o, 28, 0.3F, 16);
    }

    /**
     * The tornado: it draws in everything for {@link #TORNADO_PULL} blocks, whirls what reaches it round the
     * funnel's wall and carries it up, hurts it every half second and leaves it no air (see {@link TornadoWind}).
     */
    private static void twister(Cyclone c, long now) {
        ServerPlayer p = c.player;
        float built = now - c.tornado, height = TornadoShape.height(built);
        TornadoWind.blow(p, c.level, c.center, built, (float) CYCLONE_RADIUS, TORNADO_PULL, 2.5F + c.tier * 0.5F, true, c.caught, now);
        if ((now - c.tornado) % 37 == 11) {
            Vec3 o = c.center;
            c.level.playSound(null, o.x, o.y + height * 0.6, o.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.45F, 1.5F);
        }
    }

    /** One lap's over: everybody inside goes to the middle, into each other, and the runner's back where they began. */
    private static void middle(Cyclone c, long now) {
        ServerPlayer p = c.player;
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(p, "speed_cyclone");
        statusOver(p);
        sync(c, now, true);
        Vec3 home = SpeedService.safe(p, c.center) ? c.center : p.position();
        p.teleportTo(c.level, home.x, home.y, home.z, p.getYRot(), p.getXRot()); p.setPos(home);
        push(p, Vec3.ZERO);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (!c.backwards) for (LivingEntity t : SpeedMoves.foes(p, c.center.add(0, 1, 0), CYCLONE_RADIUS + 1)) {
            Vec3 in = c.center.subtract(t.position()).multiply(1, 0, 1);
            com.jayptucker.heroesevolved.combat.StyleHits.hurt(p, t, 3 + c.tier * .5F);
            com.jayptucker.heroesevolved.combat.StyleHits.shove(t, in.scale(.16).add(0, .26, 0));
        }
        SpeedMoves.show(p, c.backwards ? Piece.WAKE_TIDY : Piece.WAKE_LAP, c.center, c.center.add(0, 1, 0), CYCLONE_RADIUS, null);
        SpeedMoves.sound(p, c.center, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, c.backwards ? .6F : 1);
    }

    /** The ring breaks (or the tornado comes down): everything it carried is thrown up and out. */
    private static void release(Cyclone c, long now) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(c.player, "speed_cyclone");
        boolean tornado = c.tornado >= 0;
        if (!c.free) statusOver(c.player);
        for (UUID id : c.caught) {
            if (!(c.level.getEntity(id) instanceof LivingEntity living) || !living.isAlive()
                    || living.distanceToSqr(c.center) > (tornado ? 40 * 40 : 12 * 12)) continue;
            Vec3 out = living.position().subtract(c.center).multiply(1, 0, 1);
            out = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
            push(living, tornado ? out.scale(1.4).add(0, 0.5, 0) : out.scale(1.1).add(0, 0.9, 0));
        }
        sync(c, now, true);
        AbilityEffects.send(c.level, Kind.SPEED_BOOM, c.center.add(0, 1, 0), c.center.add(0, 2, 0), tornado ? 3 : 2);
        c.level.playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS,
                tornado ? 1.8F : 1.3F, tornado ? 0.45F : 0.6F);
        if (tornado) com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, c.center, 32, 0.6F, 14);
    }

    static void tick(MinecraftServer server, long now) {
        tickCyclones(now);
        SpeedWindArms.tick(now);
        SpeedContainment.tick(now);
        SpeedFriction.tick(server, now);
    }

    static void forget(ServerPlayer p) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(p, "speed_cyclone");
        SpeedWindArms.forget(p); SpeedContainment.forget(p); SpeedFriction.forget(p);
        Cyclone c = CYCLONES.remove(p.getUUID());
        if (c != null) { statusOver(p); sync(c, now(p), true); }
    }

    static void clear() { for (Cyclone c : List.copyOf(CYCLONES.values())) com.jayptucker.heroesevolved.energy.StaminaDrain.stop(c.player, "speed_cyclone"); CYCLONES.clear(); SpeedWindArms.clear(); SpeedContainment.clear(); SpeedFriction.clear(); }
}
