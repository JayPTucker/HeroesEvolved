package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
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
 * The one door in for the five core moves: how the key was pressed ({@link Press}) picks which of its six it is, and starts it
 * in {@link Rings} (Vibe Blast), {@link VibeBreaches} and {@link Doors} (Breach), {@link Listening} (Read the Vibe),
 * {@link Guards} (Breach Guard) or {@link RiftFall}. All of them strike through {@link Beats}. Vibe Blast and Breach together,
 * with every band on and one more in time, are Feedback ({@link Bands}).
 *
 * <p>Breach's tap, hold and Shift are the user's own design and stay as they were: a tap marks, a hold opens, Shift is the wheel.
 */
public final class VibeMoves {
    /** What a viber is doing for as long as it lasts, synced with their bands and drawn live. */
    public static final int STREAMING = 0, LISTENING = 1, GUARDING = 2, HOLDING = 3, PASSING = 4;

    public enum Move {
        BLAST("vibe_blast"), BREACH("vibe_breach"), READ("vibe_read"), GUARD("vibe_breach_guard"), FALL("vibe_frequency_lock");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();
    /** Where each viber was last tick, and how far they went: a player's own running and falling never show in their server-side motion. */
    private record Pace(ServerPlayer p, Vec3 at, Vec3 step) {}
    private static final Map<UUID, Pace> PACES = new HashMap<>();

    private VibeMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "vibe_" + node); }
    public static boolean wields(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.VIBE_ID); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.VIBE_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.VIBE_ID)); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        if (now == 0) FLAGS.remove(p.getUUID()); else FLAGS.put(p.getUUID(), now);
        Bands.BANDS.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    /** How far they moved in the last tick, whatever moved them. */
    static Vec3 pace(ServerPlayer p) {
        Pace pace = PACES.get(p.getUUID());
        return pace == null || pace.p != p || pace.step.lengthSqr() < p.getDeltaMovement().lengthSqr() ? p.getDeltaMovement() : pace.step;
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (Bands.BANDS.spent(p) && move != Move.BLAST) return VibeBreaches.fail(p, "tuneless");
        if (Casts.running(p, Busy.class) != null) return false;
        return move == Move.BREACH ? VibeBreaches.canOpen(p) : VibeService.ready(p);
    }

    /** Free, before any cost: marks the key as down, and is where Vibe Blast and Breach together start or end Feedback. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        // A pick from the wheel presses the key itself: nobody's hand is on it.
        boolean hand = move != Move.BREACH || VibeFrequencies.picked(p, false) == null;
        if (hand) Press.down(p, move.key);
        if (hand && (move == Move.BLAST && Press.held(p, Move.BREACH.key) || move == Move.BREACH && Press.held(p, Move.BLAST.key))) {
            if (Bands.BANDS.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Bands.BANDS.pool(p).surgeAt >= 12) Bands.BANDS.endSurge(p);
                return true;
            }
            if (Bands.BANDS.ready(p)) {
                Casts.stop(p, Rings.Palm.class); VibeService.endStream(p); VibeBreaches.dropPress(p);
                return Bands.BANDS.surge(p, false);
            }
        }
        return switch (move) {
            case BLAST -> VibeService.endStream(p);
            case BREACH -> Doors.followUp(c);
            case GUARD -> !c.modifierHeld() && Guards.giveBack(c);
            default -> false;
        };
    }

    public static boolean press(AbilityUseContext c, Move move) {
        if (move == Move.BREACH && VibeFrequencies.picked(c.player(), false) != null) return worked(c.player(), VibeBreaches.breach(c));
        return press(c.player(), move, Press.of(c.player()), Math.max(1, c.abilityLevel()));
    }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) { return press(p, move, how, tier(p)); }
    private static boolean press(ServerPlayer p, Move move, Press how, int tier) {
        boolean cast = switch (move) {
            case BLAST -> Rings.press(p, how, tier);
            case BREACH -> Doors.press(p, how);
            case READ -> Listening.press(p, how);
            case GUARD -> Guards.press(p, how, tier);
            case FALL -> RiftFall.press(p, how, tier);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return worked(p, cast);
    }
    private static boolean worked(ServerPlayer p, boolean cast) { if (cast) MasteryService.markPowerUse(p, ModAbilities.VIBE_ID); return cast; }

    public static void release(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.up(p, move.key);
        if (move == Move.BLAST) VibeService.endStream(p);
        if (move == Move.BREACH) VibeBreaches.breachRelease(c);
    }

    // ---- Shared by the moves

    /** A cast of this power's; {@link Busy} ones have the whole body. */
    abstract static class Shake extends Casts.Cast { Shake(ServerPlayer p) { super(p, ModAbilities.VIBE_ID); } }
    abstract static class Busy extends Shake { Busy(ServerPlayer p) { super(p); } }

    private static final class Later extends Shake {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the viber stops it: it is already on its way. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }
    static void each(ServerPlayer p, int ticks, IntConsumer what) { Casts.start(new Later(p, ticks, true, what)); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void unpose(ServerPlayer p, ArmPose pose) { ArmPosePayload.clearIf(p, pose); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 hand(ServerPlayer p) { return VibeGeometry.hand(p, p.getLookAngle(), 1, false); }
    /** Whoever slipped past them just now, or the foe they look at. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        return foe != null && foe.distanceToSqr(p) <= reach * reach ? foe : StyleHits.aimed(p, reach, 1);
    }
    /** How hard a thing is thrown: further the more bands are on. */
    static double thrown(ServerPlayer p) { return 1 + .5 * Bands.BANDS.share(p); }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (wields(p)) walk(p); else PACES.remove(p.getUUID());
        for (Reserve.Pool pool : Bands.all()) if (!server.getPlayerList().getPlayers().contains(pool.player)) walk(pool.player);
        Bands.BANDS.tick(server);
        Beats.tick(server);
        Late.tick(server);
        Doors.tick(server);
        Guards.tick(server);
        Plates.tick(server);
        Tunes.tick(server);
    }
    private static void walk(ServerPlayer p) {
        Pace was = PACES.get(p.getUUID());
        Vec3 step = was == null || was.p != p || was.at.distanceToSqr(p.position()) > 16 ? Vec3.ZERO : p.position().subtract(was.at);
        PACES.put(p.getUUID(), new Pace(p, p.position(), step));
        Falls.walk(p);
    }

    static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.VIBE_ID);
        FLAGS.remove(p.getUUID()); PACES.remove(p.getUUID());
        Late.forget(p); Doors.forget(p); Guards.forget(p); Plates.forget(p); Tunes.forget(p); Falls.forget(p); Beats.forget(p); Listening.forget(p);
        Bands.BANDS.forget(p);
    }

    static void clear() {
        FLAGS.clear(); PACES.clear();
        Late.clear(); Doors.clear(); Guards.clear(); Plates.clear(); Tunes.clear(); Falls.clear(); Beats.clear(); Listening.clear();
        Bands.BANDS.clear();
    }
}
