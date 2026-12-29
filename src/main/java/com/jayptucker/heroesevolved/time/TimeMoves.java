package com.jayptucker.heroesevolved.time;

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
import com.jayptucker.heroesevolved.progression.MasteryService;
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
 * The one door in for Space-Time's five core moves. Each reads how its key was pressed ({@link #how}) and starts the matching one in
 * {@link Folds}, {@link Holds}, {@link Rewrites}, {@link Trades} or {@link SecondSelf}; all of them take seconds or spend them
 * ({@link Seconds}, {@link Dial}). Between Seconds and Rewrite the Moment together, with a thirteenth second on the dial and Hiro's
 * sword in hand, are {@link ThirteenthHour}.
 */
public final class TimeMoves {
    /** What a wielder is doing for as long as it lasts, synced with their dial and drawn live. */
    public static final int FAINT = 0, GRIP = 1, HANG = 2, WITH_ME = 3, STOOD = 4, FEED = 5, RAIN = 6, LIFT = 7, FOOT = 8;

    public enum Move {
        FOLD("time_blink"), SLOW("time_slow"), REWIND("time_rewind"), TRADE("time_trade_places"), OTHER("time_second_self");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private TimeMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, TimeNodes.id(node)); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        if (now == 0) FLAGS.remove(p.getUUID()); else FLAGS.put(p.getUUID(), now);
        Dial.DIAL.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (flags(p) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0) | (ThirteenthHour.waiting(p) ? 1 << STOOD : 0); }

    /** Whether nothing else has hold of the body: standing somewhere faintly, a run of folds, somebody held by the throat of their day. */
    public static boolean free(ServerPlayer p) { return PowerRules.canAct(p) && !Dial.DIAL.spent(p) && Casts.running(p, Busy.class) == null; }

    // ---- The keys

    /** How a press was meant. Shift asks for the sneaking move wherever they are, as it always has; a dodge just made comes first. */
    public static Press how(AbilityUseContext c) {
        return Press.dodged(c.player()) ? Press.DODGE : c.modifierHeld() ? Press.SNEAK : Press.of(c.player());
    }

    /** Before anything is asked of a press: the key is down, and two of them together are the Thirteenth Hour. True if that was all of it. */
    public static boolean down(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        TimeNodes.seen(p);
        if (move != Move.SLOW && move != Move.REWIND) return false;
        if (Dial.DIAL.surging(p)) {
            // Too soon to be anything but the two keys that began it.
            if (Reserve.now(p) - Dial.DIAL.pool(p).surgeAt >= 12) Dial.DIAL.endSurge(p);
            return true;
        }
        if (!Press.held(p, (move == Move.SLOW ? Move.REWIND : Move.SLOW).key) || !ThirteenthHour.ready(p)) return false;
        TimeRewindDial.cancel(p);
        Casts.stop(p, Holds.Grip.class); Casts.stop(p, Holds.Waiting.class);
        return Dial.DIAL.surge(p, false);
    }

    public static void up(ServerPlayer p, Move move) { Press.up(p, move.key); }

    /** What every press that worked does. */
    static void used(ServerPlayer p, Press how) {
        if (how == Press.DODGE) Press.spend(p);
        MasteryService.markPowerUse(p, ModAbilities.TIME_MANIPULATION_ID);
    }

    // ---- Shared by the moves

    /** A cast of this power's; {@link Busy} ones have the whole body. */
    abstract static class Moment extends Casts.Cast { Moment(ServerPlayer p) { super(p, ModAbilities.TIME_MANIPULATION_ID); } }
    abstract static class Busy extends Moment { Busy(ServerPlayer p) { super(p); } }

    static final class Later extends Moment {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the wielder stops it. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }
    static void each(ServerPlayer p, int ticks, IntConsumer what) { Casts.start(new Later(p, ticks, true, what)); }

    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.TIME_MANIPULATION_ID); }
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p))); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void unpose(ServerPlayer p) { ArmPosePayload.clear(p); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        TimeVeil.aloud(() -> p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch));
    }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 hand(ServerPlayer p) { return TimeGeometry.hand(p, p.getLookAngle(), 1); }
    /** Whoever slipped past them just now, or the foe they look at. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        return foe != null && foe.distanceToSqr(p) <= reach * reach ? foe
                : com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, reach, t -> SpaceTimeSkills.hostileTo(p, t));
    }

    /** Puts a body somewhere at once, for everyone watching, and drops whatever speed it had. */
    static void put(LivingEntity t, Vec3 to, float yaw, float pitch) {
        if (t instanceof ServerPlayer other) {
            other.teleportTo(other.serverLevel(), to.x, to.y, to.z, yaw, pitch);
        } else t.teleportTo(to.x, to.y, to.z);
        // Another mod's fake player (or a test's) has a connection that ignores teleports: move it ourselves.
        if (t.position().distanceToSqr(to) > 1e-6) t.moveTo(to.x, to.y, to.z, yaw, pitch);
        t.setYRot(yaw); t.setXRot(pitch); t.setYHeadRot(yaw);
        t.setDeltaMovement(Vec3.ZERO);
        t.resetFallDistance();
        t.hurtMarked = true;
        if (t instanceof ServerPlayer other) other.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(other));
        else ((net.minecraft.server.level.ServerLevel) t.level()).getChunkSource().broadcast(t, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(t));
        com.jayptucker.heroesevolved.network.SnapBodyPayload.send(t);
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Dial.DIAL.tick(server);
        Seconds.tick(server);
        HangingCuts.tick(server);
        Holds.tick(server);
        Rewrites.tick(server);
        HangingShots.tick(server);
        TimeNodes.tick(server);
        TimeTricks.tick(server);
    }

    /** They went through to another world: whatever they were in the middle of ends, and the seconds on their back go with them. */
    public static void crossed(ServerPlayer p) {
        HangingCuts.forget(p); Holds.forget(p); Rewrites.forget(p); HangingShots.forget(p); TimeTricks.forget(p);
        if (Dial.DIAL.surging(p)) Dial.DIAL.endSurge(p);
        FLAGS.remove(p.getUUID());
    }

    public static void forget(ServerPlayer p) {
        HangingCuts.forget(p); Trades.forget(p); Holds.forget(p); Rewrites.forget(p); HangingShots.forget(p); TimeNodes.forget(p); TimeTricks.forget(p);
        Seconds.forget(p); ThirteenthHour.forget(p);
        FLAGS.remove(p.getUUID());
        Dial.DIAL.forget(p);
    }

    public static void clear() {
        FLAGS.clear(); Folds.clear(); Trades.clear(); HangingCuts.clear(); Holds.clear(); Rewrites.clear(); HangingShots.clear(); TimeNodes.clear(); TimeTricks.clear();
        Seconds.clear(); ThirteenthHour.clear();
        Dial.DIAL.clear();
    }
}
