package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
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
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * The one door in for the five core moves. Each reads how its key was pressed ({@link Press}) and starts the matching cast in
 * {@link Bolts}, {@link Knots}, {@link DeadShort}, {@link Riding} or {@link SkyStrike}; all of them do something to the one
 * line ({@link Circuit}): lay it, stretch it, close it, ride it, or let the sky in. Chain Lightning and Ball Lightning together,
 * with the arc between the palms full, are Arc Flash ({@link Rungs}).
 */
public final class ElectroMoves {
    /** What a wielder is doing for as long as it lasts, synced with their rungs and drawn live. */
    public static final int LINE = 0, KEEPING = 1, STREAMING = 2, FEEDING = 3, WIRE = 4, RIDING = 5, CALLING = 6, SPEAR = 7;

    public enum Move {
        CHAIN("electro_chain_lightning"), BALL("electro_ball_lightning"), SHORT("electro_storm_surge"), RIDE("electro_ride_the_lightning"), STRIKE("electro_thunderstrike");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private ElectroMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "electrokinesis_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        if (now == 0) FLAGS.remove(p.getUUID()); else FLAGS.put(p.getUUID(), now);
        Rungs.RUNGS.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    /** Whether nothing else has hold of the body: a stream, a palm on the floor, the line it is riding, a Blackout being drunk. */
    public static boolean free(ServerPlayer p) {
        return PowerRules.canAct(p) && !Rungs.RUNGS.spent(p) && !BlackoutService.winding(p) && Casts.running(p, Busy.class) == null;
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, ModAbilities.ELECTROKINESIS_ID) || p.isSpectator()) return false;
        if (Rungs.RUNGS.spent(p)) { say(p, "electro.heroesevolved.dark"); return false; }
        if (!free(p)) return false;
        Press how = Press.of(p);
        if (move == Move.RIDE && p.isPassenger()) return false;
        // A palm on the floor with nothing joined to it does nothing: say so before it costs anything.
        if (move == Move.SHORT && how != Press.AIR && how != Press.DODGE && !Circuit.open(p)) { say(p, "electro.heroesevolved.no_line"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Chain and Ball Lightning together start or end Arc Flash. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        // Hanging at the top of the jet, the same key is the dive, for nothing.
        if (move == Move.RIDE && BlueJet.dive(p)) return true;
        if (move == Move.CHAIN && Press.held(p, Move.BALL.key) || move == Move.BALL && Press.held(p, Move.CHAIN.key)) {
            if (Rungs.RUNGS.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Rungs.RUNGS.pool(p).surgeAt < 12) return true;
                Rungs.RUNGS.endSurge(p);
                return true;
            }
            if (Rungs.RUNGS.ready(p)) {
                Casts.stop(p, Bolts.Draw.class); Casts.stop(p, Knots.Palm.class);
                return Rungs.RUNGS.surge(p, false);
            }
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case CHAIN -> Bolts.press(p, how);
            case BALL -> Knots.press(p, how);
            case SHORT -> DeadShort.press(p, how);
            case RIDE -> Riding.press(p, how);
            case STRIKE -> SkyStrike.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) {
            ElectroService.backfireIfWet(p, Math.max(1, com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, ModAbilities.ELECTROKINESIS_ID)));
            com.jayptucker.heroesevolved.progression.MasteryService.markPowerUse(p, ModAbilities.ELECTROKINESIS_ID);
        }
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    /** A cast of this power's; {@link Busy} ones have the whole body. */
    abstract static class Current extends Casts.Cast { Current(ServerPlayer p) { super(p, ModAbilities.ELECTROKINESIS_ID); } }
    abstract static class Busy extends Current { Busy(ServerPlayer p) { super(p); } }

    static final class Later extends Current {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the wielder stops it: it is already on its way. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }
    static void each(ServerPlayer p, int ticks, IntConsumer what) { Casts.start(new Later(p, ticks, true, what)); }

    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.ELECTROKINESIS_ID); }
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p)) * (Rungs.RUNGS.surging(p) ? 1.35 : 1)); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void unpose(ServerPlayer p) { ArmPosePayload.clear(p); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 hand(ServerPlayer p) { return ElectroGeometry.hand(p, 1, .68); }
    /** Whoever slipped past them just now, or the foe they look at. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        return foe != null && foe.distanceToSqr(p) <= reach * reach ? foe : com.jayptucker.heroesevolved.combat.StyleHits.aimed(p, reach, 1);
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Rungs.RUNGS.tick(server);
        Circuit.tick(server);
        ElectroNodes.tick(server);
        HighWire.tick(server);
        Sparks.tick(server);
        ElectroService.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Circuit.forget(p);
        FLAGS.remove(p.getUUID());
        ElectroNodes.forget(p); HighWire.forget(p); Sparks.forget(p);
        ElectroService.forget(p);
        Rungs.RUNGS.forget(p);
    }

    public static void clear() {
        Circuit.clear(); FLAGS.clear(); ElectroNodes.clear(); HighWire.clear(); Sparks.clear(); ElectroService.clear();
        Rungs.RUNGS.clear();
    }
}
