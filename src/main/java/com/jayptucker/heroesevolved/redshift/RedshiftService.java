package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;

/**
 * Redshift: they run faster than their own light, so the world always sees them a moment ago. There is one road, the path
 * they really ran, and every move does something to it: {@link Flyby} and {@link Orbit} lay and bend it, {@link DeadStop}
 * brings the light down it (or holds it back, {@link SlowLight}), {@link Wake} makes things ride along it, and
 * {@link BowShock} lets go of what they were pushing ahead of it. This is the one door in for the five; each reads how its
 * key was pressed ({@link Press}). Flyby and Orbit together through a closed Starbow is {@link PastRed}.
 */
public final class RedshiftService {
    /** What a runner is doing for as long as it lasts (PRINTED: an Entropy's hand is on them and on every image; STAINED: a foe's, on the images alone), sent with their images and drawn live ({@code setpiece/RedshiftBody}). */
    public static final int RUNNING = 0, FLAT = 1, CARRYING = 2, HANGING = 3, SLOW_LIGHT = 4, LETTING_GO = 5, UNSEEN = 6, BANK_RIGHT = 7, BANK_LEFT = 8,
            WAKING = 9, LOADED = 10, CURLED = 11, LATE = 12, EXPOSED = 13, SEEING = 14, PRINTED = 15, STAINED = 16;

    public enum Move {
        FLYBY("flyby"), ORBIT("orbit"), STOP("dead_stop"), WAKE("wake"), BOW("bow_shock");
        public final String key;
        Move(String key) { this.key = "redshift_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private RedshiftService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "redshift_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        IMAGES.sync(p, true);
    }
    static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) >> bit & 1) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0) | (IMAGES.surging(p) ? 1 << UNSEEN : 0); }

    // ---- What others ask

    /** Whether {@code p} is somebody whose light runs late at all. */
    static boolean lit(ServerPlayer p) { return Run.road(p) != null || LateLight.Late.is(p); }
    /** No eye can see them: past red, stepped out of sight, or gone the long way round. */
    public static boolean unseen(ServerPlayer p) { return IMAGES.surging(p) || flagged(p, UNSEEN); }
    /** Whether {@code player} is a Redshift at a run, on either side: the run's own speed is on them. */
    public static boolean running(Player player) {
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(Run.RUNNER);
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.REDSHIFT) || p.isSpectator()) return false;
        if (IMAGES.spent(p)) { say(p, "redshift.heroesevolved.still_behind"); return false; }
        return Casts.running(p, Horizon.class) == null;
    }

    /** Free, before any cost: marks the key as down, lets go of what a second press ends, and runs through a closed Starbow. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.STOP && IMAGES.surging(p)) { IMAGES.endSurge(p); return true; }
        if (move == Move.STOP && SlowLight.held(p)) return SlowLight.end(p);
        if (move == Move.WAKE && Wake.letGo(p)) return true;
        if (move == Move.FLYBY && Press.held(p, Move.ORBIT.key) || move == Move.ORBIT && Press.held(p, Move.FLYBY.key))
            if (IMAGES.ready(p)) { Casts.stop(p, Pass.class); return IMAGES.surge(p, false); }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        // A skid of a step or two off a kerb is still a run, not a leap.
        Press how = Press.of(p);
        if (how == Press.AIR && Run.flatOut(p) && !p.level().noCollision(p, p.getBoundingBox().move(0, -1.4, 0))) how = Press.SPRINT;
        else if (how == Press.TAP && Run.running(p)) how = Press.SPRINT;
        boolean cast = switch (move) {
            case FLYBY -> Flyby.press(p, how);
            case ORBIT -> Orbit.press(p, how);
            case STOP -> DeadStop.press(p, how);
            case WAKE -> Wake.press(p, how);
            case BOW -> BowShock.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.REDSHIFT); }
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    /** Swung round something to their right ({@code side} over 0) or left: by their main hand or the other one. */
    static ArmPose swing(ServerPlayer p, double side) { return side > 0 == (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? ArmPose.RS_SWING_RIGHT : ArmPose.RS_SWING_LEFT; }
    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 hand(ServerPlayer p, boolean main) { return StyleHits.hand(p, 1, main); }
    static Vec3 aim(ServerPlayer p, double range) { return StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range); }

    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return new Casts.Cast(p, NewPowers.REDSHIFT) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
        };
    }

    /** A pass's own touch: hurt, the light of it pressed on the struck face, and what a run's worth of speed adds. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        Vec3 at = Casts.centre(t), way = at.subtract(from);
        way = way.lengthSqr() < 1e-4 ? Run.way(p) : way.normalize();
        Casts.hurt(p, t, damage);
        show(p, Piece.RS_STRUCK, at, at.add(way), Math.clamp(t.getBbWidth() * .7, .4, 1.5), t, p.getRandom().nextInt(900));
        RedshiftNodes.touched(p, t, way);
        if (!t.isAlive()) counted(p);
    }

    /** Turned to face {@code to}: a creature's whole body, a player's by a quarter turn at most. */
    static void face(LivingEntity t, Vec3 to) {
        Vec3 d = to.subtract(t.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        if (t instanceof ServerPlayer other) {
            float by = Math.clamp(net.minecraft.util.Mth.wrapDegrees(yaw - other.getYRot()), -90, 90);
            if (other.connection != null) other.connection.teleport(other.getX(), other.getY(), other.getZ(), other.getYRot() + by, other.getXRot(),
                    java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X, net.minecraft.world.entity.RelativeMovement.Y, net.minecraft.world.entity.RelativeMovement.Z));
            return;
        }
        t.setYRot(yaw); t.yRotO = yaw; t.setYBodyRot(yaw); t.setYHeadRot(yaw);
        if (t instanceof Mob mob) { mob.getNavigation().stop(); mob.getLookControl().setLookAt(to.x, t.getEyeY(), to.z, 180, 60); }
    }

    /** A blow or shot met only light: teal where it went in, and the runner a step off. */
    static void missed(ServerPlayer p, LivingEntity body, Vec3 from) {
        Vec3 at = Casts.centre(body);
        show(p, Piece.RS_LATE, at, at.add(at.subtract(from).multiply(1, 0, 1).normalize()), 1, body);
    }

    /** One more beaten by their light: the Evolved trial. */
    static void counted(ServerPlayer p) { com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, NewPowers.REDSHIFT); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        IMAGES.tick(server);
        for (Reserve.Pool pool : IMAGES.pools()) {
            ServerPlayer p = pool.player;
            if (!p.isAlive() || p.isRemoved()) continue;
            Run.tick(p);
            RedshiftNodes.tick(p);
            if (p.tickCount % 8 == 0) LateLight.turn(p);
        }
        LateLight.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Run.forget(p);
        RedshiftNodes.forget(p);
        LateLight.Late.end(p);
        FLAGS.remove(p.getUUID());
        IMAGES.forget(p);
    }
    public static void clear() {
        Run.clear(); SlowLight.clear(); RedshiftNodes.clear(); LateLight.clear(); OpenRoads.clear();
        FLAGS.clear();
        IMAGES.clear();
    }

    /** They flinched. They're forty blocks off, looking back at themselves as the blow goes through; then their light catches up. */
    public static void awaken(ServerPlayer p) {
        IMAGES.fill(p);
        Vec3 away = StyleHits.level(p).scale(-1);
        Paths.Path best = null;
        for (int i = 0; i < 8; i++) {
            Paths.Path path = Paths.walk(p, java.util.List.of(p.position().add(away.yRot((i % 2 * 2 - 1) * (i + 1) / 2 * .45F).scale(40))), false, .7);
            if (best == null || path.length() > best.length() + 3) best = path;
            if (best.length() > 32) break;
        }
        Casts.start(new Flinch(p, best));
    }
    private static final class Flinch extends Pass {
        Flinch(ServerPlayer p, Paths.Path path) {
            super(p);
            if (path.length() < 1) path = Paths.walk(p, java.util.List.of(p.position().add(0, .01, 0)), true, .7);
            run(path, 3.4, false);
            pose(p, ArmPose.RS_LATE, 12);
            sound(p, p.position(), RedshiftSounds.PASS, 1.2F, .8F);
        }
        /** The awakening is what is moving them: nothing they may or may not do now stops it. */
        @Override protected boolean loose() { return true; }
        @Override protected boolean arrived() {
            DeadStop.still(p);
            Road road = Run.road(p);
            if (road != null) Arrival.start(p, Arrival.Kind.STOP, 1.4, 26, null);
            return false;
        }
    }

    /** A friend's road that passes within {@code r} of a place, for what can be set running on it ({@code mirage/MirageReactions}). */
    public static Road roadNear(ServerPlayer by, net.minecraft.world.phys.Vec3 at, double r) {
        for (Road road : Run.roads()) if (road.level == by.serverLevel() && !road.empty() && (road.runner == by || com.jayptucker.heroesevolved.team.Allies.allied(by, road.runner))) {
            double[] off = {0};
            if (road.at(road.near(at, road.tail(), off)).distanceToSqr(at) < r * r) return road;
        }
        return null;
    }
}
