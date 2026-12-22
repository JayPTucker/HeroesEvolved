package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shade: what your shadow touches, you touch. The one door in for the five core moves; each reads how its key was pressed
 * ({@link Press}) and starts the matching cast in {@link Underhand}, {@link GoUnder}, {@link StayPut}, {@link LightsOut} or
 * {@link HandShadows}. Underhand and Go Under together with the gauge full change places with the shadow
 * ({@link Turnabout}). Everything about light is asked of {@link Shadows}.
 */
public final class ShadeService {
    /** What a wielder is doing for as long as it lasts, synced with their shadows and drawn live. */
    public static final int REACHING = 0, WAITING = 1, SNEAKING = 2, STILL = 3, GLIDING = 4, JAWS = 5, DUSK = 6, CARRYING = 7, SHELL = 8, SINKING = 9,
            DOUBLED = 10, NIGHT_EYES = 11, LONG_ARMS = 12;

    public enum Move {
        UNDERHAND("underhand"), GO_UNDER("go_under"), STAY_PUT("stay_put"), LIGHTS_OUT("lights_out"), HAND_SHADOWS("hand_shadows");
        public final String key;
        Move(String key) { this.key = "shade_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private ShadeService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "shade_" + node); }
    public static boolean wields(ServerPlayer p) { return NewPowers.wields(p, NewPowers.SHADE); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Umbra.UMBRA.sync(p, true);
    }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0) | (has(p, "night_eyes") ? 1 << NIGHT_EYES : 0); }
    static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) >> bit & 1) != 0; }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!wields(p) || p.isSpectator()) return false;
        if (Umbra.UMBRA.spent(p)) { say(p, "shade.heroesevolved.shadowless"); return false; }
        if (Under.is(p) && Under.host(p) != null && Under.carried(p)) return false;
        if (move == Move.GO_UNDER && Umbra.UMBRA.home(p) <= 0 && !Umbra.UMBRA.surging(p) && !Under.is(p)) { say(p, "shade.heroesevolved.none_home"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Underhand and Go Under together change places. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (Umbra.UMBRA.spent(p)) return false;
        if (move == Move.UNDERHAND && Press.held(p, Move.GO_UNDER.key) || move == Move.GO_UNDER && Press.held(p, Move.UNDERHAND.key)) {
            if (Umbra.UMBRA.surging(p)) { Umbra.UMBRA.endSurge(p); return true; }
            if (Umbra.UMBRA.ready(p)) {
                Casts.stop(p, GoUnder.Go.class); Casts.stop(p, Underhand.Hand.class);
                Under.up(p, null);
                return Umbra.UMBRA.surge(p, false);
            }
        }
        if (Under.is(p)) return GoUnder.again(p, move);
        return switch (move) {
            case LIGHTS_OUT -> LightsOut.again(p);
            case HAND_SHADOWS -> HandShadows.again(p);
            default -> false;
        };
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        boolean cast = switch (move) {
            case UNDERHAND -> Underhand.press(p, how);
            case GO_UNDER -> GoUnder.press(p, how);
            case STAY_PUT -> StayPut.press(p, how);
            case LIGHTS_OUT -> LightsOut.press(p, how);
            case HAND_SHADOWS -> HandShadows.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- How far

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.SHADE); }
    /** Lit ground the shadow can cross; twice that when it has changed places with them. */
    static double stretch(ServerPlayer p) { return ShadeGeometry.lit(level(p)) * (Umbra.UMBRA.surging(p) ? 2 : 1); }
    static double weight(ServerPlayer p) { return Shadows.weight(p.level(), ShadeNodes.newMoon(p)); }

    /** The way to {@code to}'s shadow, or null: too much light, or something in the way. Tag Along: from the friend they ride in too. */
    static @Nullable Shadows.Way reach(ServerPlayer p, Entity to) {
        Shadows.Way way = Shadows.reach(p, ShadeNodes.own(p), Shadows.fall(to), level(p), stretch(p), weight(p), ShadeGeometry.DARK);
        return way != null || !(to instanceof LivingEntity body) ? way : ShadeNodes.byOwnLight(p, body);
    }

    /** The foe looked at: along the aim, or whoever's body or shadow lies where the aim meets the ground. */
    static @Nullable LivingEntity aimed(ServerPlayer p, double range) {
        LivingEntity foe = StyleHits.aimed(p, range, 1.1);
        if (foe != null) return foe;
        Vec3 at = aim(p, range);
        return StyleHits.foes(p, at, ShadeGeometry.LONGEST * .5).stream().filter(t -> Shadows.fall(t).off(at) < 1 || t.position().distanceToSqr(at) < 4)
                .min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
    }

    /** Aimed at somebody too far off over the light: the hand goes as far as it can and stops at the edge, to show why. */
    static void short_(ServerPlayer p, Vec3 to) {
        Shadows.Way way = Shadows.toward(p, to, level(p), stretch(p), weight(p), ShadeGeometry.DARK);
        Vec3 from = Shadows.fall(p).foot();
        show(p, Piece.SHADE_SHORT, from, way.end(), 1, p);
        sound(p, way.end(), SoundEvents.WOOL_STEP, .4F, 1.6F);
        say(p, way.got() || way.lit() >= stretch(p) - 1 ? "shade.heroesevolved.too_bright" : "shade.heroesevolved.in_the_way");
    }

    // ---- Blows

    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)) * Umbra.UMBRA.strength(p); }

    /** Whether {@code t} had no idea: it isn't hunting them, and it can't see them. */
    static boolean unseen(ServerPlayer p, LivingEntity t) {
        if (ShadeNodes.fresh(p)) return true;
        if (t instanceof Mob mob && mob.getTarget() == p) return false;
        return Under.is(p) || ShadeNodes.still(p) || !Shadows.sees(t, p);
    }

    /** A blow of the shadow's: it comes from {@code from}, on whichever side the foe isn't looking. */
    static void blow(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        boolean unseen = unseen(p, t);
        ShadeNodes.before(p, t, unseen);
        strike(p, t, damage, from);
        answer(p, Casts.centre(t).add(from.subtract(t.position()).multiply(1, 0, 1).normalize().scale(t.getBbWidth() * .5)), from.subtract(t.position()), Math.min(1.4, .5 + damage * .05));
        if (unseen) Umbra.UMBRA.glow(p, .13);
        ShadeNodes.after(p, t, unseen);
    }

    /** Harm that comes from {@code from} and not from where the owner stands: a shield raised at them faces the wrong way. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        StyleHits.hurt(t, new DamageSource(p.damageSources().playerAttack(p).typeHolder(), p, p) {
            @Override public Vec3 getSourcePosition() { return from; }
        }, (float) damage);
    }

    /** The mark of a touch: a pale crescent on the face that was struck, facing {@code out}. */
    static void answer(ServerPlayer p, Vec3 at, Vec3 out, double scale) {
        Vec3 way = out.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : out.normalize();
        show(p, Piece.SHADE_TOUCH, at, at.add(way), scale, null);
        sound(p, at, SoundEvents.PLAYER_ATTACK_WEAK, .7F, .8F);
        sound(p, at, SoundEvents.WOOL_BREAK, .8F, .7F);
    }

    // ---- Shared by the moves

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 aim(ServerPlayer p, double range) { return StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range); }
    /** The ground looked at, or below the end of the look. */
    static Vec3 aimedGround(ServerPlayer p, double range) {
        Vec3 at = aim(p, range).subtract(p.getLookAngle().scale(.1));
        double g = Shadows.ground(p.level(), at.x, at.y, at.z, 1.2, 12);
        return Double.isNaN(g) ? at : new Vec3(at.x, g, at.z);
    }

    /** Something of theirs that happens in {@code ticks}. */
    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return new Casts.Cast(p, NewPowers.SHADE) {
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
            @Override protected boolean loose() { return true; }
        };
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Lights.tick(server);
        Dusk.tick(server);
        Umbra.UMBRA.tick(server);
        Under.tick(server);
        for (var pool : Umbra.UMBRA.pools()) if (pool.player.isAlive() && wields(pool.player)) {
            Umbra.UMBRA.homeward(pool.player);
            ShadeNodes.tick(pool.player);
        }
        StayPut.tick(server);
        ShadeNodes.tick(server);
        CutLoose.sweep();
    }

    /** Held up by nothing but a shadow: a long fall is not theirs to count. */
    public static boolean aloft(ServerPlayer p) { return Under.is(p) || flagged(p, GLIDING); }

    /** The first time: a hole in the shape of themselves, and the attackers' own shadows round their ankles. */
    public static void awaken(ServerPlayer p) {
        Umbra.UMBRA.fill(p);
        show(p, Piece.SHADE_HOLE, p.position(), p.position().add(0, 1, 0), 1.6, p);
        int n = 0;
        for (LivingEntity t : StyleHits.foes(p, p.position(), 9)) if (n++ < 6) StayPut.hold(p, t, 80, null);
        sound(p, p.position(), SoundEvents.WARDEN_DIG, .8F, 1.4F);
    }

    public static void forget(ServerPlayer p) {
        Under.forget(p);
        FLAGS.remove(p.getUUID());
        ShadeNodes.forget(p);
        StayPut.forget(p);
        Turnabout.ended(p);
        ShadowboxingStyle.STYLE.forget(p);
        Umbra.UMBRA.forget(p);
    }

    /** The power is gone from them for good: every light of theirs opens. */
    public static void lost(ServerPlayer p) { Lights.openAll(p); Dusk.forget(p); }

    public static void clear() { FLAGS.clear(); Under.clear(); StayPut.clear(); ShadeNodes.clear(); Turnabout.clear(); Dusk.clear(); Shadows.clear(); Umbra.UMBRA.clear(); }
}
