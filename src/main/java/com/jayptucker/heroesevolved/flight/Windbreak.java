package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Windbreak (Sky Guard, December 2026): you throw your hands up and a curved sheet of wind stands across your front for
 * {@link #TICKS} ticks, wrapped round you at {@link #RADIUS} and reaching {@link #SPAN} radians either side of where you
 * faced when you raised it. Hostile shots that reach it go back at whoever loosed them, yours now; a blow struck from in
 * front at you, or at a friend within {@link #COVER} blocks who isn't in front of you, is cancelled and the attacker
 * thrown back (never a boss) and slowed. The first thing it turns banks {@link #MOMENTUM} Momentum while you fly.
 *
 * <p>The sheet keeps its {@code ServerPlayer} and ticks on the server tick, so game-test players raise it too. It follows
 * you (its middle is {@link #middle}), facing the way it was raised; {@code FlightArt.windbreak} draws it from the same
 * numbers, opening from your hands over {@link #OPEN} ticks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Windbreak {
    public static final String NODE = "flight_windbreak";
    /** How long the sheet stands, and the ticks it takes to spread from your hands to its full width. */
    public static final int TICKS = 30, OPEN = 3;
    /** The sheet's radius round your middle, how far round it reaches either side of your facing (radians), its foot and top above your feet. */
    public static final double RADIUS = 1.4, SPAN = 1.25, LOW = -.3, HIGH = 2.6;
    /** How far beyond the sheet a shot is caught; how far a friend can stand from you and be covered; how far off a blow is turned. */
    public static final double CATCH = 3.2, COVER = 3.5, REACH = 6;
    public static final int MOMENTUM = 15;
    private static final int TURN_LIMIT = 32;

    private static final class Guard {
        final ServerPlayer owner; final ServerLevel level; final Vec3 facing;
        final Set<UUID> turned = new HashSet<>();
        int age; boolean banked;
        Guard(ServerPlayer owner, Vec3 facing) { this.owner = owner; this.level = owner.serverLevel(); this.facing = facing; }
    }
    private static final Map<UUID, Guard> GUARDS = new HashMap<>();

    private Windbreak() {}

    /** Where your middle is: the sheet wraps round it. */
    public static Vec3 axis(Vec3 feet) { return feet.add(0, FlightVisualGeometry.PIVOT_HEIGHT, 0); }

    /** The sheet's middle for a body at {@code feet} facing {@code facing} (level). */
    public static Vec3 middle(Vec3 feet, Vec3 facing) { return axis(feet).add(facing.scale(RADIUS)); }

    /** How far round from its middle the sheet has spread at {@code age} ticks (radians). */
    public static double spread(float age) { return SPAN * Mth.clamp(age / OPEN, 0, 1); }

    /** Whether a point is at or before the sheet: within its span and height, at most {@code out} blocks beyond it. */
    public static boolean ahead(Vec3 feet, Vec3 facing, Vec3 point, double out) {
        Vec3 d = point.subtract(feet), flat = new Vec3(d.x, 0, d.z);
        double r = flat.length();
        if (d.y < LOW || d.y > HIGH || r > RADIUS + out || r < .35) return false;
        return flat.scale(1 / r).dot(facing) >= Math.cos(SPAN + .15);
    }

    public static boolean canUse(ServerPlayer p) { return !GUARDS.containsKey(p.getUUID()); }

    /** Whether a sheet stands in front of this player now (tests, the HUD). */
    public static boolean raised(ServerPlayer p) { return GUARDS.containsKey(p.getUUID()); }

    static boolean start(ServerPlayer p) {
        if (!canUse(p)) return false;
        Vec3 facing = level(p.getLookAngle(), p.getYRot());
        GUARDS.put(p.getUUID(), new Guard(p, facing));
        // Both palms thrown up and out in front, held while the sheet stands.
        ArmPosePayload.show(p, ArmPose.FLIGHT_BRACE, TICKS);
        Vec3 at = p.position();
        SetPiecePayload.send(p.serverLevel(), Piece.FLIGHT_WINDBREAK, at, at.add(facing), (float) RADIUS, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, .9F, 1.5F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, .6F, .8F);
        return true;
    }

    /** Lowered early (Shift + key); free. */
    static boolean lower(ServerPlayer p) {
        Guard g = GUARDS.remove(p.getUUID());
        if (g == null) return false;
        ArmPosePayload.clearIf(p, ArmPose.FLIGHT_BRACE);
        return true;
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (GUARDS.isEmpty()) return;
        for (var entry : List.copyOf(GUARDS.entrySet())) {
            Guard g = entry.getValue();
            ServerPlayer p = g.owner;
            if (p.getServer() != server || GUARDS.get(entry.getKey()) != g) continue;
            if (!p.isAlive() || p.isRemoved() || p.serverLevel() != g.level || !PowerRules.canAct(p)
                    || !SkillTreeService.has(p, NODE) || ++g.age > TICKS) {
                GUARDS.remove(entry.getKey(), g);
                continue;
            }
            Vec3 feet = p.position(), axis = axis(feet);
            double reach = RADIUS + CATCH + 1;
            for (Projectile shot : g.level.getEntitiesOfClass(Projectile.class, new AABB(axis, axis).inflate(reach),
                    s -> s.isAlive() && hostileShot(p, s) && !g.turned.contains(s.getUUID())
                            && ahead(feet, g.facing, s.position(), CATCH) && coming(axis, s))) {
                if (g.turned.size() >= TURN_LIMIT) break;
                turn(g, shot);
            }
        }
    }

    /**
     * A blow that reaches someone the sheet covers, from in front: a shot is turned back as one caught in the air would
     * be, a hand-to-hand blow is cancelled and its striker thrown back. Blasts, armour-piercing harm and what ignores
     * invulnerability get through.
     */
    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (GUARDS.isEmpty() || event.getEntity().level().isClientSide()) return;
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        // Blows and shots only: a blast, a sonic boom or magic isn't something air can turn.
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)) return;
        Entity direct = source.getDirectEntity();
        if (direct == null) return;
        for (Guard g : List.copyOf(GUARDS.values())) {
            ServerPlayer p = g.owner;
            if (g.level != victim.level() || g.age > TICKS || !covers(g, victim)) continue;
            if (direct instanceof Projectile shot) {
                Vec3 v = shot.getDeltaMovement(), from = new Vec3(-v.x, 0, -v.z);
                if (!hostileShot(p, shot) || from.lengthSqr() < 1e-4 || from.normalize().dot(g.facing) < Math.cos(SPAN + .3)) continue;
                event.setCanceled(true);
                if (!g.turned.contains(shot.getUUID())) turn(g, shot);
                return;
            }
            if (direct instanceof LivingEntity striker && striker == source.getEntity() && striker != p
                    && FlightSkillService.hostile(p, striker) && inFront(g, striker)) {
                event.setCanceled(true);
                repel(g, striker);
                return;
            }
        }
    }

    /** You, or a friend near you who isn't in front of the sheet. */
    private static boolean covers(Guard g, LivingEntity victim) {
        ServerPlayer p = g.owner;
        if (victim == p) return true;
        if (!FlightSkillService.isFriend(p, victim)) return false;
        Vec3 d = victim.position().subtract(p.position());
        return d.lengthSqr() <= COVER * COVER && d.dot(g.facing) <= RADIUS * .5;
    }

    /** A striker in front of the sheet and close enough to reach over it. */
    private static boolean inFront(Guard g, LivingEntity striker) {
        Vec3 d = striker.position().subtract(g.owner.position()), flat = new Vec3(d.x, 0, d.z);
        double r = flat.length();
        return r > .3 && r <= RADIUS + REACH && flat.scale(1 / r).dot(g.facing) >= Math.cos(SPAN + .3);
    }

    /** Heading in at you, not away. */
    private static boolean coming(Vec3 axis, Projectile shot) {
        Vec3 out = shot.position().subtract(axis);
        out = new Vec3(out.x, 0, out.z);
        return out.lengthSqr() > 1e-4 && shot.getDeltaMovement().dot(out.normalize()) < -.05;
    }

    private static boolean hostileShot(ServerPlayer p, Projectile shot) {
        Entity shooter = shot.getOwner();
        return shooter != p && !(shooter instanceof LivingEntity living && com.jayptucker.heroesevolved.team.Allies.shielded(p, living));
    }

    /** The shot goes back at whoever loosed it (or off the sheet like a mirror, if they are gone), yours now. */
    private static void turn(Guard g, Projectile shot) {
        ServerPlayer p = g.owner;
        Vec3 at = shot.position(), v = shot.getDeltaMovement();
        double speed = Math.max(1.2, v.length() * 1.1);
        Vec3 heading;
        if (shot.getOwner() instanceof LivingEntity shooter && shooter.isAlive() && shooter.level() == g.level
                && shooter.distanceToSqr(at) < 64 * 64) {
            Vec3 to = shooter.getBoundingBox().getCenter().subtract(at);
            // A little above, so a falling arrow still arrives.
            heading = to.add(0, Math.min(1.5, to.length() * .04), 0).normalize();
        } else {
            Vec3 n = at.subtract(axis(p.position()));
            n = new Vec3(n.x, 0, n.z);
            n = n.lengthSqr() < 1e-4 ? g.facing : n.normalize();
            heading = v.subtract(n.scale(2 * v.dot(n)));
            heading = heading.lengthSqr() < 1e-4 ? n : heading.normalize();
        }
        g.turned.add(shot.getUUID());
        shot.setOwner(p);
        shot.setDeltaMovement(heading.scale(speed));
        shot.hurtMarked = true;
        answer(g, at, heading);
    }

    /** The striker is thrown back off the sheet and slowed; a boss keeps its footing and is only slowed. */
    private static void repel(Guard g, LivingEntity striker) {
        ServerPlayer p = g.owner;
        Vec3 d = striker.position().subtract(p.position());
        Vec3 away = new Vec3(d.x, 0, d.z);
        away = away.lengthSqr() < 1e-4 ? g.facing : away.normalize();
        Signatures.fling(striker, away.scale(1.1).add(0, .4, 0));
        striker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), p);
        Vec3 at = axis(p.position()).add(away.scale(RADIUS)).add(0, Mth.clamp(striker.getBoundingBox().getCenter().y - p.getY() - FlightVisualGeometry.PIVOT_HEIGHT, LOW, HIGH - 1), 0);
        answer(g, at, away);
    }

    /** Each thing turned answers on the sheet: a flash, a ring on its face, chips blown off along the way it was sent. */
    private static void answer(Guard g, Vec3 at, Vec3 heading) {
        ServerPlayer p = g.owner;
        SetPiecePayload.send(g.level, Piece.FLIGHT_STRUCK, at, at.add(heading), 1, null);
        g.level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, .9F, 1.2F);
        if (!g.banked && FlightService.hasActiveSession(p)) {
            g.banked = true;
            FlightDynamicsService.addMomentum(p, MOMENTUM);
        }
    }

    private static Vec3 level(Vec3 look, float yaw) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, yaw) : flat.normalize();
    }

    public static void forget(ServerPlayer p) { GUARDS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { GUARDS.clear(); }
}
