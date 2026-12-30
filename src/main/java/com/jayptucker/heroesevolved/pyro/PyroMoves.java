package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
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
 * The one door in for the five core moves. Each reads how its key was pressed ({@link Press}) and starts the matching cast in
 * {@link Spears}, {@link Dragon}, {@link Storms}, {@link Jets} or {@link Suns}. Standing, they are a breath out: fire, that lights
 * a foe or opens a dark one. Sneaking, every one of them is a breath in ({@link Embers#starve}). Cinder Spear and Dragon's Breath
 * together, with every bar lit, are Runaway ({@link Breaths}).
 */
public final class PyroMoves {
    /** What they are doing for as long as it lasts, synced with their ribs and drawn live. */
    public static final int INHALING = 0, DARK_JETS = 1, SNATCHED = 2, LOW_RUN = 3, BLACK_SUN = 4;

    public enum Move {
        SPEAR("pyro_flare"), BREATH("pyro_flame_palm"), STORM("pyro_ring_of_fire"), FLIGHT("pyro_backdraft"), SUN("pyro_inferno");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private PyroMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "pyrokinesis_" + node); }
    /** The power is awake in them, or lent them for a while. */
    static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.PYROKINESIS_ID) && !p.isSpectator(); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        if (now == 0) FLAGS.remove(p.getUUID()); else FLAGS.put(p.getUUID(), now);
        Breaths.BREATHS.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (flags(p) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    /** Whether nothing else has hold of the body, and there is air to do it with. */
    public static boolean free(ServerPlayer p) {
        return PowerRules.canAct(p) && !p.isInWaterOrBubble() && !Breaths.BREATHS.spent(p) && !PyroFlightService.isDiving(p) && Casts.running(p, Busy.class) == null;
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (Breaths.BREATHS.spent(p)) { say(p, "pyro.heroesevolved.no_puff"); return false; }
        if (p.isInWaterOrBubble()) { say(p, "pyro.heroesevolved.under_water"); return false; }
        if (!free(p)) return false;
        Press how = Press.of(p);
        return switch (move) {
            case SPEAR -> how != Press.SNEAK || PyroMoves.flagged(p, SNATCHED) || refuse(p, Spears.burning(p) != null || Snuffed.aimed(p) != null, "pyro.heroesevolved.nothing_alight");
            case STORM -> how != Press.SNEAK || refuse(p, Storms.standing(p) != null, "pyro.heroesevolved.no_ring");
            case FLIGHT -> !p.isPassenger();
            default -> true;
        };
    }
    private static boolean refuse(ServerPlayer p, boolean can, String why) { if (!can) say(p, why); return can; }

    /** Free, before any cost: marks the key as down, and is where Cinder Spear and Dragon's Breath together start or end Runaway. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.SPEAR && Press.held(p, Move.BREATH.key) || move == Move.BREATH && Press.held(p, Move.SPEAR.key)) {
            if (Breaths.BREATHS.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Breaths.BREATHS.pool(p).surgeAt < 12) return true;
                Breaths.BREATHS.endSurge(p);
                return true;
            }
            if (Breaths.BREATHS.ready(p)) {
                Casts.stop(p, Spears.Draw.class); Casts.stop(p, Dragon.Breath.class);
                return Breaths.BREATHS.surge(p, false);
            }
        }
        // Whoever has a spear stuck in them gives up their air for nothing, and a black sun is let go.
        if (move == Move.SPEAR && Spears.callBack(p)) return true;
        if (move == Move.FLIGHT && PyroFlightService.isFlying(p)) return Jets.flying(p, c.modifierHeld() ? Press.SNEAK : Press.of(p));
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case SPEAR -> Spears.press(p, how);
            case BREATH -> Dragon.press(p, how);
            case STORM -> Storms.press(p, how);
            case FLIGHT -> Jets.press(p, how);
            case SUN -> Suns.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.PYROKINESIS_ID);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    /** A cast of this power's; {@link Busy} ones have the whole body, and nothing throws whoever is {@link Held} still by one. */
    abstract static class Fire extends Casts.Cast { Fire(ServerPlayer p) { super(p, ModAbilities.PYROKINESIS_ID); } }
    abstract static class Busy extends Fire { Busy(ServerPlayer p) { super(p); } }
    abstract static class Held extends Busy { Held(ServerPlayer p) { super(p); } }

    static final class Later extends Fire {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the wielder stops it: it is already on its way. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }

    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.PYROKINESIS_ID); }
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p)) * (Breaths.BREATHS.surging(p) ? 1.35 : 1)); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void unpose(ServerPlayer p) { ArmPosePayload.clear(p); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    /** How big a piece's fire is, with its blue in it: everything of theirs is blue in Runaway. */
    static double hue(ServerPlayer p, double size) { return size + (PyroService.isBlue(p) ? PyroGeometry.BLUE_SCALE : 0); }
    static Vec3 hand(ServerPlayer p) { return PyroGeometry.castingHand(p, 1); }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        // A step to one side takes your eye off them: then it is whoever is nearest.
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().filter(t -> PyroService.exposed(p, p.getEyePosition(), Casts.centre(t)))
                .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Breaths.BREATHS.tick(server);
        for (var pool : Breaths.BREATHS.pools()) { Breaths.BREATHS.puffed(pool.player); if (!Breaths.BREATHS.spent(pool.player)) Soot.watch(pool.player); }
        Embers.tick(server);
        Mines.tick(server);
        Jets.tick(server);
        Snuffed.tick(server);
        Soot.tick(server);
        PyroNodes.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Embers.forget(p); FLAGS.remove(p.getUUID());
        Spears.forget(p); Mines.forget(p); Jets.forget(p); Snuffed.forget(p); Soot.forget(p); PyroNodes.forget(p);
        Breaths.BREATHS.forget(p);
    }

    public static void clear() {
        Embers.clear(); FLAGS.clear(); Spears.clear(); Mines.clear(); Jets.clear(); Snuffed.clear(); Soot.clear(); PyroNodes.clear();
        Breaths.BREATHS.clear();
    }
}
