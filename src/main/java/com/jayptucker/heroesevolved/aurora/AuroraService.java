package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Aurora: the planet's magnetic field. The five core moves' one door in: a key's press reads how it was pressed
 * ({@link Press}) and starts the matching cast in {@link Pull}, {@link Ribbons}, {@link LodeVolley}, {@link Repulse} or
 * {@link Fields}. Pressing Pull and Repulse together with the glow full starts a Geomagnetic Storm, and pressing them
 * together again ends it.
 */
public final class AuroraService {
    /** What a wielder is doing for as long as it lasts, sent with the Lodes ({@code Reserve.flags}) and drawn live. */
    public static final int DOME = 0, WIDE = 1, BOARD = 2, FLYING = 3, HOVER = 4, GRINDING = 5, SAWRING = 6, LODESTAR = 7, CHARGING = 8,
            REELING = 9, FRONT = 10, GATHERING = 11, MAIL = 13, ANCHORED = 14, SOLAR_WIND = 15, TRAIL = 17, SWING = 18;

    public enum Move {
        PULL("pull"), RIBBONS("ribbons"), VOLLEY("volley"), REPULSE("repulse"), FIELD("field");
        public final String key;
        Move(String key) { this.key = "aurora_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private AuroraService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "aurora_" + node); }

    public static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Lodes.LODES.sync(p, true);
    }

    static int flags(ServerPlayer p) {
        int flags = FLAGS.getOrDefault(p.getUUID(), 0);
        Soaring.Ride ride = Soaring.ride(p);
        if (ride != null && ride.kind == Soaring.Kind.SURF) flags |= 1 << BOARD | (ride.flying ? 1 << FLYING : 0) | (ride.boost > 0 ? 1 << SOLAR_WIND : 0);
        return flags;
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.AURORA) || p.isSpectator()) return false;
        // Demagnetised: Pull only picks your own Lodes back up, and there is nothing to throw.
        if (move == Move.VOLLEY && Lodes.LODES.spent(p)) { say(p, "aurora.heroesevolved.dark"); return false; }
        if (move == Move.VOLLEY && Lodes.LODES.count(p) < 1) { say(p, "aurora.heroesevolved.no_lodes"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where two keys together start or end a Storm. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.RIBBONS && Ribbons.Lash.again(c)) return true;
        if (move == Move.PULL && Press.held(p, Move.REPULSE.key) || move == Move.REPULSE && Press.held(p, Move.PULL.key)) {
            if (Lodes.LODES.surging(p)) { Lodes.LODES.endSurge(p); return true; }
            boolean free = has(p, "magnetar") && Reserve.now(p) - Lodes.LODES.pool(p).freeAt >= 1200;
            if (Lodes.LODES.ready(p) || free) {
                Casts.stop(p, Repulse.Charge.class); Casts.stop(p, Pull.class);
                boolean started = Lodes.LODES.surge(p, !Lodes.LODES.ready(p));
                if (started) pose(p, ArmPose.AURORA_STORM, 24);
                return started;
            }
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        AuroraNodes.needles(p);
        boolean cast = switch (move) {
            case PULL -> Pull.press(p, how);
            case RIBBONS -> Ribbons.press(p, how);
            case VOLLEY -> LodeVolley.press(p, how);
            case REPULSE -> Repulse.press(p, how);
            case FIELD -> Fields.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.AURORA); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }

    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }

    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) {
        SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound);
    }

    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) {
        SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed);
    }

    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) {
        CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks);
    }

    static Vec3 hand(ServerPlayer p) { return StyleHits.hand(p, 1, true); }

    /** The foe a move takes: right after a dodge, whoever was dodged; else the one aimed at. */
    static LivingEntity target(ServerPlayer p, double range, Press how) {
        if (how == Press.DODGE) {
            LivingEntity evaded = Press.evaded(p);
            if (evaded != null && evaded.distanceToSqr(p) < range * range) return evaded;
        }
        LivingEntity seen = Targeting.livingEntityInSight(p, range, t -> Casts.foe(p, t));
        if (seen != null) return seen;
        seen = StyleHits.aimed(p, range, .9);
        if (seen != null || how != Press.DODGE) return seen;
        return StyleHits.foes(p, p.position(), 6).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    static void impact(ServerPlayer p, Vec3 at, Vec3 along, double size) { show(p, Piece.AURORA_HIT, at, at.add(along), size, null); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        Lodes.LODES.tick(server);
        AuroraField.tick(now);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Lodes.LODES.authorized(p)) AuroraNodes.passive(p, now);
    }

    /** The awakening: the field answers all at once. */
    /** The aurora of their awakening begins (the whole scene is one piece, on the pose's own ticks), or is cut short. */
    public static void waking(ServerPlayer p, boolean begins) { show(p, Piece.AURORA_WAKE, p.position(), p.position().add(0, 1, 0), 1, p, begins ? 0 : -1); }

    public static void awaken(ServerPlayer p) {
        Repulse.wave(p, p.position().add(0, .1, 0), 7, 2, 1.5, null, 0);
        show(p, Piece.AURORA_STORM, p.position(), p.position().add(0, 1, 0), 1, p);
        Lodes.LODES.fill(p);
    }

    public static void forget(ServerPlayer p) {
        FLAGS.remove(p.getUUID());
        AuroraField.forget(p);
        AuroraNodes.forget(p);
        LodestoneStyle.STYLE.forget(p);
        Lodes.LODES.forget(p);
    }

    public static void clear() { FLAGS.clear(); AuroraField.clear(); AuroraNodes.clear(); Lodes.LODES.clear(); }

    /** Room for {@code p} to stand at a point (never into a wall). */
    static void haul(ServerPlayer p, Vec3 velocity) { StyleMotion.push(p, velocity); p.resetFallDistance(); StyleMotion.cushion(p, 60); }
}
