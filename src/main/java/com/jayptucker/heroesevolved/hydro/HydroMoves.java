package com.jayptucker.heroesevolved.hydro;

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

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The one door in for the five core moves. Each reads how its key was pressed ({@link Press}), takes hold of the water wherever it
 * is ({@link Waters#take}) and starts the matching move in {@link Whips}, {@link Homeward}, {@link Swells}, {@link Arms} or
 * {@link Whirls}. Water Whip and Call the Tide together, with the glow full, are High Tide ({@link Tides}).
 */
public final class HydroMoves {
    /** What they are doing for as long as it lasts, synced with the size of their water and drawn live. */
    public static final int OCTOPUS = 0, RIDING = 1, LEAPING = 2, SPOUT = 3, LEGS = 4, HOME = 5, TWIN = 6, SKIN = 7;

    public enum Move {
        WHIP("hydro_water_whip"), CALL("hydro_wave_rider"), WAVE("hydro_crashing_wave"), OCTOPUS("hydro_octopus_form"), WHIRL("hydro_maelstrom");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private HydroMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or lent them for a while. */
    static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.HYDROKINESIS_ID) && !p.isSpectator(); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        if (now == 0) FLAGS.remove(p.getUUID()); else FLAGS.put(p.getUUID(), now);
        Tides.TIDES.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (flags(p) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    /** Whether nothing else has hold of the body. */
    public static boolean free(ServerPlayer p) { return PowerRules.canAct(p) && Casts.running(p, Busy.class) == null; }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || !free(p)) return false;
        if (Waters.gone(p)) { say(p, "hydro.heroesevolved.none_left"); return false; }
        Waters.Body b = Waters.pick(p);
        Press how = Press.of(p);
        // Called, ice lets go of it: nothing else can have it until then.
        if (b == null) return move == Move.CALL && (how == Press.TAP || how == Press.AIR) || refuse(p, "hydro.heroesevolved.frozen");
        if (move == Move.CALL) return switch (how) {
            case SPRINT -> !p.isPassenger();
            case SNEAK -> Homeward.friend(p) != null || refuse(p, "hydro.heroesevolved.no_friend");
            case AIR -> true;
            default -> Waters.lying(p) != null || refuse(p, "hydro.heroesevolved.already_home");
        };
        return true;
    }
    private static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cost: marks the key as down, starts and ends High Tide, and answers a press while its move is running. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.WHIP && Press.held(p, Move.CALL.key) || move == Move.CALL && Press.held(p, Move.WHIP.key)) {
            if (Tides.TIDES.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Tides.TIDES.pool(p).surgeAt >= 12) Tides.TIDES.endSurge(p);
                return true;
            }
            if (Tides.TIDES.ready(p)) { for (Waters.Body b : Waters.of(p)) Waters.stopWork(b); return Tides.TIDES.surge(p, false); }
        }
        return switch (move) {
            case CALL -> Riding.leap(p) || Leviathan.callHome(p);
            case OCTOPUS -> !c.modifierHeld() && Arms.burst(p);
            case WHIRL -> Whirls.bringDown(p);
            default -> false;
        };
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        if (Waters.size(p) == HydroGeometry.DOG && move != Move.CALL) Waters.pour(p);
        boolean cast = switch (move) {
            case WHIP -> Whips.press(p, how);
            case CALL -> Homeward.press(p, how);
            case WAVE -> Swells.press(p, how);
            case OCTOPUS -> Arms.press(p, how);
            case WHIRL -> Whirls.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.HYDROKINESIS_ID);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    /**
     * A cast of this power's that has hold of some of the water. When it ends by itself the water lies down where it got to
     * ({@link #settle}); when another move takes the water off it, that move starts from there.
     */
    abstract static class Flow extends Casts.Cast {
        final Waters.Body b;
        Flow(ServerPlayer p, Waters.Body b) { super(p, ModAbilities.HYDROKINESIS_ID); this.b = b; if (b != null) b.worker = this; }
        final boolean holds() { return b != null && b.worker == this; }
        /** Where the water ends up. */
        void settle() { Waters.lie(b, b.at); }
        /** Whatever else there is to let go of. */
        void letGo() {}
        @Override protected final void end() { letGo(); if (holds()) { b.worker = null; settle(); } }
        /** The water does what it was told with nobody holding its owner to it. */
        @Override protected boolean loose() { return true; }
    }
    /** Has the whole body. */
    abstract static class Busy extends Flow { Busy(ServerPlayer p, Waters.Body b) { super(p, b); } @Override protected boolean loose() { return false; } }

    private static final class Later extends Flow {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p, null); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    /** What a blow of the water's does: by their Level, by how much water there is, and by the sea at their feet. */
    static float damage(ServerPlayer p, double base) {
        return (float) (base * NewPowers.grown(Waters.level(p)) * HydroGeometry.force(Waters.size(p)) * (Tides.TIDES.surging(p) ? 1.35 : 1));
    }
    static double wide(ServerPlayer p) { return HydroGeometry.wide(Waters.size(p)); }
    /** How a piece's water looks: a dog of it is thin. */
    static double look(ServerPlayer p, double scale) { return scale + (Waters.size(p) == HydroGeometry.DOG ? HydroGeometry.THIN : 0); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void unpose(ServerPlayer p) { ArmPosePayload.clear(p); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }

    /** The foe they look at, however far: the water may be nearer to it than they are. */
    static LivingEntity aimed(ServerPlayer p) { return StyleHits.aimed(p, HydroGeometry.LEASH, .9); }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().filter(t -> HydroService.exposed(p, p.getEyePosition(), Casts.centre(t)))
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
    /** The ground they are looking at, no further than {@code reach}. */
    static Vec3 ground(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        Vec3 at = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(aim.scale(reach)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.ANY, p)).getLocation().subtract(aim.scale(.2));
        Vec3 floor = HydroGeometry.ground(p.serverLevel(), at.add(0, .3, 0), 2, 24);
        return floor != null ? floor : p.position();
    }
    static Vec3 level(ServerPlayer p) { return HydroGeometry.level(p.getLookAngle(), p.getYRot()); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Tides.TIDES.tick(server);
        Waters.tick(server);
        Undertows.tick(server);
        Fishing.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.HYDROKINESIS_ID);
        FLAGS.remove(p.getUUID());
        Riding.stand(p); Undertows.forget(p); HydroNodes.forget(p); Fishing.forget(p);
        Waters.forget(p);
        Tides.TIDES.forget(p);
    }

    public static void clear() {
        FLAGS.clear(); Undertows.clear(); HydroNodes.clear(); Fishing.clear(); Waters.clear(); Tides.TIDES.clear();
    }
}
