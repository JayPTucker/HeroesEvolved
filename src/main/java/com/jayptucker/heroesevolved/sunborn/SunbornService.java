package com.jayptucker.heroesevolved.sunborn;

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
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sunborn: sunlight drunk and given back as light, never fire. The one door in for the five core moves; each reads how
 * its key was pressed ({@link Press}) and starts the matching cast in {@link Sunshot}, {@link BurningGlass},
 * {@link Flash}, {@link Sunspot} or {@link Prisms}. Sunshot and Flash together with the halo full start Zenith.
 */
public final class SunbornService {
    /** What a wielder is doing for as long as it lasts, sent with their Daylight and drawn live. */
    public static final int BEAM = 0, WIDE = 1, FOCUS_BEAM = 2, PRISM = 3, DOGS = 4, SHIELD = 5, DRINKING = 6, CHARGING = 7, AIMING = 8, LANTERN = 9,
            FLYING = 10, STREAK = 11, HANGING = 12, FLASHING = 13;

    public enum Move {
        SUNSHOT("sunshot", 2.5), GLASS("burning_glass", 4), FLASH("flash", 5), SUNSPOT("sunspot", 9), PRISM("prism", 7);
        public final String key;
        /** Daylight a press takes. */
        public final double light;
        Move(String key, double light) { this.key = "sunborn_" + key; this.light = light; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();
    /** The last move each player made, for Quick Draw. */
    private static final Map<UUID, Move> LAST = new HashMap<>();

    private SunbornService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "sunborn_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Daylight.DAYLIGHT.sync(p, true);
    }

    static int flags(ServerPlayer p) {
        int flags = FLAGS.getOrDefault(p.getUUID(), 0);
        var ride = com.jayptucker.heroesevolved.newpower.Soaring.ride(p);
        if (ride != null && ride.kind == com.jayptucker.heroesevolved.newpower.Soaring.Kind.SUN) flags |= 1 << FLYING | (ride.boost > 0 ? 1 << STREAK : 0);
        return flags;
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.SUNBORN) || p.isSpectator()) return false;
        if (Daylight.DAYLIGHT.spent(p) && (move == Move.SUNSHOT || move == Move.GLASS)) { say(p, "sunborn.heroesevolved.dark"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Sunshot and Flash together start or end Zenith. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.SUNSHOT && Press.held(p, Move.FLASH.key) || move == Move.FLASH && Press.held(p, Move.SUNSHOT.key)) {
            if (Daylight.DAYLIGHT.surging(p)) { Daylight.DAYLIGHT.endSurge(p); return true; }
            boolean free = has(p, "daystar") && Reserve.now(p) - Daylight.DAYLIGHT.pool(p).freeAt >= 1200;
            if (Daylight.DAYLIGHT.ready(p) || free) {
                Casts.stop(p, Flash.Build.class); Casts.stop(p, Sunshot.Gather.class);
                boolean started = Daylight.DAYLIGHT.surge(p, !Daylight.DAYLIGHT.ready(p));
                if (started) pose(p, ArmPose.SUN_ZENITH, 24);
                return started;
            }
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        double power = Daylight.DAYLIGHT.pay(p, move.light);
        boolean cast = switch (move) {
            case SUNSHOT -> Sunshot.press(p, how, power);
            case GLASS -> BurningGlass.press(p, how, power);
            case FLASH -> Flash.press(p, how, power);
            case SUNSPOT -> Sunspot.press(p, how, power);
            case PRISM -> Prisms.press(p, how, power);
        };
        if (!cast) Daylight.DAYLIGHT.give(p, move.light, false);
        else { if (how == Press.DODGE) Press.spend(p); LAST.put(p.getUUID(), move); }
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    /** Quick Draw: the first Sunshot after another move, or after a flash step. */
    static boolean drawn(ServerPlayer p, Press how) { return has(p, "quick_draw") && (how == Press.DODGE || LAST.get(p.getUUID()) != Move.SUNSHOT); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.SUNBORN); }
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)) * Daylight.DAYLIGHT.strength(p); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 hand(ServerPlayer p, boolean main) { return StyleHits.hand(p, 1, main); }
    static Vec3 aim(ServerPlayer p, double range) { return StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range); }

    static boolean undead(LivingEntity t) { return t.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Daylight.DAYLIGHT.tick(server);
        SunbornNodes.tick(server);
    }

    /** The eclipse of their awakening begins (the whole scene is one piece, on the pose's own ticks), or is cut short. */
    public static void waking(ServerPlayer p, boolean begins) { show(p, Piece.SUN_WAKE, p.position(), p.position().add(0, 1, 0), 1, p, begins ? 0 : -1); }

    public static void awaken(ServerPlayer p) {
        Daylight.DAYLIGHT.fill(p);
        Flash.burst(p, p.getEyePosition(), p.getLookAngle(), 9, -1, 80);
        for (LivingEntity t : StyleHits.foes(p, p.position(), 6)) Casts.move(t, t.position().subtract(p.position()).normalize().scale(1.1).add(0, .35, 0));
    }

    public static void forget(ServerPlayer p) {
        FLAGS.remove(p.getUUID()); LAST.remove(p.getUUID());
        SunbornNodes.forget(p);
        SunshotStyle.STYLE.forget(p);
        Daylight.DAYLIGHT.forget(p);
    }

    public static void clear() { FLAGS.clear(); LAST.clear(); SunbornNodes.clear(); Daylight.DAYLIGHT.clear(); }
}
