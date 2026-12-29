package com.jayptucker.heroesevolved.mirage;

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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mirage: it's only real if they believe it. The one door in for the five core moves; each reads how its key was pressed
 * ({@link Press}) and starts the matching lie in {@link CryWolf}, {@link FalseFront}, {@link Turncoat} or {@link
 * TallTale}, and {@link ComeTrue} claps them true. Cry Wolf and Come True together with every shimmer out and believed
 * brings on the heat ({@link Heatstroke}). Who believes what is asked of {@link Belief}; every lie that is out is in
 * {@link Lies}.
 */
public final class MirageService {
    /** What a wielder is doing for as long as it lasts, synced with their shimmers and drawn live. */
    public static final int DRIVING = 0, CLAPPING = 1, HOUSED = 2, WALKING = 3, CLOSER = 4, STRAIGHT = 5, BRAWLING = 6, LEADING = 7, PAINTED = 8;
    /** Not something they do: they may walk on nothing, and it goes up for them if they look up (their own client asks). */
    public static final int WALKS_ON = 9, STAIRS = 10;

    public enum Move {
        CRY_WOLF("cry_wolf"), COME_TRUE("come_true"), FALSE_FRONT("false_front"), TURNCOAT("turncoat"), TALL_TALE("tall_tale");
        public final String key;
        Move(String key) { this.key = "mirage_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private MirageService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "mirage_" + node); }
    public static boolean wields(ServerPlayer p) { return NewPowers.wields(p, NewPowers.MIRAGE); }
    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.MIRAGE); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Shimmers.SHIMMERS.sync(p, true);
    }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }
    static boolean flagged(ServerPlayer p, int bit) { return (flags(p) >> bit & 1) != 0; }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!wields(p) || p.isSpectator()) return false;
        if (Shimmers.SHIMMERS.spent(p)) { say(p, "mirage.heroesevolved.only_light"); return false; }
        if (move == Move.COME_TRUE && Press.of(p) != Press.DODGE) {
            if (Lies.of(p).stream().allMatch(Lie::isTrue)) { say(p, "mirage.heroesevolved.nothing_told"); return false; }
            return true;
        }
        if (Shimmers.SHIMMERS.home(p) <= 0 && !Shimmers.SHIMMERS.surging(p)) { say(p, "mirage.heroesevolved.none_left"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Cry Wolf and Come True together bring on the heat. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (Shimmers.SHIMMERS.spent(p)) return false;
        if (move == Move.CRY_WOLF && Press.held(p, Move.COME_TRUE.key) || move == Move.COME_TRUE && Press.held(p, Move.CRY_WOLF.key)) {
            if (Shimmers.SHIMMERS.surging(p)) { Shimmers.SHIMMERS.endSurge(p); return true; }
            if (Shimmers.SHIMMERS.ready(p)) return Shimmers.SHIMMERS.surge(p, false);
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    static boolean press(ServerPlayer p, Move move, Press how) {
        MirageNodes.pressed(p, move);
        boolean cast = MirageFinds.instead(p, move, how) || switch (move) {
            case CRY_WOLF -> CryWolf.press(p, how);
            case COME_TRUE -> ComeTrue.press(p, how);
            case FALSE_FRONT -> FalseFront.press(p, how);
            case TURNCOAT -> Turncoat.press(p, how);
            case TALL_TALE -> TallTale.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- What a blow is worth

    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)) * Shimmers.SHIMMERS.strength(p); }

    /** One of theirs has had its blow. */
    static void cameTrue(Lie l) { MirageNodes.cameTrue(l); }

    // ---- Where it goes

    /** The foe looked at. */
    static @Nullable LivingEntity aimed(ServerPlayer p, double range) { return StyleHits.aimed(p, range, 1.1); }

    /** The block looked at, or null past {@code range}. */
    static @Nullable BlockHitResult looked(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }
    /** The ground looked at, or under the end of the look; at a foe, the ground just in front of them. */
    static Vec3 spot(ServerPlayer p, double range) {
        Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range).subtract(p.getLookAngle().scale(.35));
        Vec3 to = at.subtract(p.position()).multiply(1, 0, 1);
        // Never on their own toes.
        if (to.length() < 2) at = new Vec3(p.getX(), at.y, p.getZ()).add(StyleHits.level(p).scale(2));
        return ground(p.level(), at, 1.2, 24, p.getY());
    }
    /** The floor under a point, looked for {@code down} blocks; {@code or} if there is none. */
    static Vec3 ground(Level level, Vec3 at, double up, double down, double or) {
        double y = floor(level, at, up, down);
        return new Vec3(at.x, Double.isNaN(y) ? or : y, at.z);
    }
    static double floor(Level level, Vec3 at, double up, double down) {
        if (!level.isLoaded(BlockPos.containing(at))) return Double.NaN;
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, up, 0), at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? Double.NaN : hit.getLocation().y;
    }
    /** How high the room is over a place, {@code most} at most. */
    static double ceiling(Level level, Vec3 at, double most) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, .4, 0), at.add(0, most, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? most : hit.getLocation().y - at.y;
    }

    // ---- Shared by the moves

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }

    /** Something of theirs that happens in {@code ticks}. */
    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return Casts.start(new Casts.Cast(p, NewPowers.MIRAGE) {
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
            @Override protected boolean loose() { return true; }
        });
    }

    /** The key's question, asked once its plan is drawn: {@code held} starts what holding it does, and lasts while it returns true. */
    abstract static class Telling extends Casts.Cast {
        final Move move;
        final Lie lie;
        private boolean holds;
        Telling(ServerPlayer p, Move move, Lie lie) { super(p, NewPowers.MIRAGE); this.move = move; this.lie = lie; }
        @Override protected final boolean tick() {
            if (age < Press.HOLD) return plan();
            if (age == Press.HOLD) {
                holds = Press.held(p, move.key) && begin();
                if (!holds) { let(); return false; }
            }
            return Press.held(p, move.key) && hold(age - Press.HOLD);
        }
        /** Each tick until it's known; false if it is all over already. */
        boolean plan() { return lie == null || !lie.ended(); }
        /** Still down: it becomes its held version, if it can. */
        abstract boolean begin();
        /** Let go before that: it stays the tap it already is. */
        void let() {}
        /** Each tick it is held. */
        abstract boolean hold(int held);
        /** The key came up, or it could go on no longer. */
        void released() {}
        @Override protected final void end() { if (holds) released(); }
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Shimmers.SHIMMERS.tick(server);
        for (var pool : Shimmers.SHIMMERS.pools()) if (pool.player.isAlive() && wields(pool.player)) {
            Shimmers.SHIMMERS.homeward(pool.player);
            if (pool.player.tickCount % 10 == 0) { flag(pool.player, WALKS_ON, AirWalk.may(pool.player)); flag(pool.player, STAIRS, level(pool.player) >= MirageGeometry.STAIRS_LEVEL); }
            MirageNodes.tick(pool.player);
            Heatstroke.tick(pool.player);
        }
        Lies.tick(server);
        Quarrel.tick(server);
        AirWalk.tick(server);
        MirageNodes.tick(server);
        if (server.overworld().getGameTime() % 40 == 0) Balance.sweep(server.overworld().getGameTime());
    }

    /** Held up by nothing at all. */
    public static boolean aloft(ServerPlayer p) { return AirWalk.held(p); }

    public static void forget(ServerPlayer p) {
        Lies.forget(p);
        FLAGS.remove(p.getUUID());
        AirWalk.forget(p);
        MirageNodes.forget(p);
        MirageFinds.forget(p);
        MisdirectionStyle.STYLE.forget(p);
        Shimmers.SHIMMERS.forget(p);
    }
    /** The power is gone from them for good. */
    public static void lost(ServerPlayer p) { Belief.forget(p); }

    public static void clear() { FLAGS.clear(); Lies.clear(); Belief.clear(); Balance.clear(); Quarrel.clear(); AirWalk.clear(); HereAllAlong.clear(); MirageNodes.clear(); MirageFinds.clear(); Shimmers.SHIMMERS.clear(); }
}
