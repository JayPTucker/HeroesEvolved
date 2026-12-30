package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Superspeed's five keys, six presses each: run, go through somebody, stop, push the air, and go round. Whatever they run past comes
 * with them ({@link Wake}), and when they stop it goes on ({@link Stops}).
 */
public final class SpeedMoves {
    public enum Move {
        RUN("speed_accelerate"), BLITZ("speed_blitz"), STOP("speed_snatch"), ARMS("speed_lightspeed"), CYCLONE("speed_cyclone");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private SpeedMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath is carrying it. */
    static boolean mine(ServerPlayer p) {
        return !p.isSpectator() && PowerRules.canAct(p) && (NewPowers.wields(p, ModAbilities.SUPERSPEED_ID) || MimicryService.isBorrowing(p, ModAbilities.SUPERSPEED_ID));
    }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.SUPERSPEED_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.SUPERSPEED_ID)); }
    /** Whether anything comes along behind them now. */
    static boolean pulls(ServerPlayer p) { return SpeedService.active(p) && !Runs.hushed(p) && (p.isSprinting() || SpeedService.onWall(p) || Sparks.SPARKS.surging(p)) && !p.isPassenger(); }
    public static boolean hushed(ServerPlayer p) { return Runs.hushed(p) && SpeedService.active(p); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || p.isPassenger()) return false;
        if (Sparks.SPARKS.spent(p)) return refuse(p, "speed.heroesevolved.on_the_floor");
        if (SpeedContainment.running(p) || SpeedKit.cycloning(p) && !SpeedKit.standing(p)) return false;
        if (Casts.running(p, Hands.class) != null) return false;
        Press how = Press.of(p);
        return switch (move) {
            case RUN -> how != Press.AIR || !Runs.kicked(p);
            case BLITZ -> switch (how) {
                case SNEAK -> Blitzes.holding(p) != null || refuse(p, "speed.heroesevolved.nothing_in_its_hand");
                case DODGE -> attacker(p, 10) != null || refuse(p, "speed.heroesevolved.nobody_swung");
                default -> true;
            };
            case STOP -> how != Press.DODGE || attacker(p, 12) != null || refuse(p, "speed.heroesevolved.nobody_swung");
            case ARMS -> !SpeedWindArms.active(p) && (how != Press.DODGE || attacker(p, WakeGeometry.BLOWN_BACK) != null || refuse(p, "speed.heroesevolved.nobody_swung"));
            case CYCLONE -> how != Press.DODGE || attacker(p, 10) != null || refuse(p, "speed.heroesevolved.nobody_swung");
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cooldown: marks the key as down, and starts and ends Can't Stop. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.RUN && Press.held(p, Move.BLITZ.key) || move == Move.BLITZ && Press.held(p, Move.RUN.key)) {
            if (Sparks.SPARKS.surging(p)) {
                if (Wake.now(p) - Sparks.SPARKS.pool(p).surgeAt >= 12) Sparks.SPARKS.endSurge(p);
                return true;
            }
            if (Sparks.SPARKS.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Sparks.SPARKS.surge(p, false); }
        }
        return false;
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        // Somebody radioactive in reach: run the heat out of them instead.
        if (move == Move.CYCLONE && how != Press.DODGE && how != Press.SPRINT && SpeedContainment.start(p, tier(p))) return true;
        boolean cast = switch (move) {
            case RUN -> Runs.press(p, how);
            case BLITZ -> Blitzes.press(p, how);
            case STOP -> Stops.press(p, how);
            case ARMS -> Arms.press(p, how);
            case CYCLONE -> Laps.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.SUPERSPEED_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) {
        Press.up(p, move.key);
        if (move == Move.ARMS) SpeedWindArms.stop(p);
        if (move == Move.CYCLONE) { if (SpeedContainment.running(p)) SpeedContainment.release(p); else SpeedKit.releaseCyclone(p); }
    }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever else they do. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.SUPERSPEED_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        /** What it does the moment it begins. */
        protected void open() {}
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has their whole body, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    static <T extends Out> T go(T cast) { Casts.start(cast); cast.open(); return cast; }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { if (ticks <= 0) what.run(); else Casts.start(new Later(p, ticks, what)); }

    /** On their own feet and too quick to see, along a clear way: {@code pace} is what a stop straight after it is worth. */
    static void dash(ServerPlayer p, Vec3 to, double pace) {
        Vec3 from = p.position();
        p.teleportTo(p.serverLevel(), to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.setPos(to);
        StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
        p.resetFallDistance();
        Wake.burst(p, to, pace);
        SpeedService.dashed(p);
        show(p, Piece.WAKE_DASH, from, to, 1, null);
        SpeedService.cue(p);
    }
    /** Along the line to {@code t} and out the other side, as far as there's room. Null if there's something in the way. */
    static Vec3 through(ServerPlayer p, LivingEntity t, double past) {
        Vec3 from = p.position(), d = t.position().subtract(from), flat = d.multiply(1, 0, 1);
        Vec3 dir = flat.lengthSqr() < .01 ? forward(p) : flat.normalize();
        Vec3 beside = SpeedService.swept(p, d);
        if (beside.distanceTo(t.position()) > 2.2 + t.getBbWidth()) {
            Vec3 over = SpeedService.sweptFrom(p, from.add(0, 1.05, 0), d, at -> true, true);
            if (!SpeedService.safe(p, from.add(0, 1.05, 0)) || over.distanceTo(t.position()) > 2.4 + t.getBbWidth()) return null;
            beside = over;
        }
        Vec3 end = SpeedService.sweptFrom(p, beside, dir.scale(past + t.getBbWidth() / 2), at -> true, true);
        return ground(p, end);
    }
    /** Down onto whatever's just under it. */
    static Vec3 ground(ServerPlayer p, Vec3 at) { return SpeedService.sweptFrom(p, at, new Vec3(0, -1.3, 0), x -> true, true); }
    /** The other side of {@code t} from them, or as near as there's room for. */
    static Vec3 behind(ServerPlayer p, LivingEntity t, double far) {
        Vec3 back = Vec3.directionFromRotation(0, t.getYRot()).scale(-1);
        for (double turn : new double[]{0, .6, -.6, 1.3, -1.3, Math.PI}) {
            Vec3 want = t.position().add(back.yRot((float) turn).scale(far + t.getBbWidth() / 2));
            for (double up : new double[]{0, .5, 1}) if (SpeedService.safe(p, want.add(0, up, 0))) return ground(p, want.add(0, up, 0));
        }
        return p.position();
    }
    static void face(ServerPlayer p, LivingEntity t) {
        Vec3 d = t.getEyePosition().subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }

    // ---- Small things
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1),
                t -> t != p && t.isAlive() && Casts.foe(p, t) && middle(t).distanceTo(at) <= radius + t.getBbWidth() / 2);
    }
    static List<LivingEntity> along(ServerPlayer p, Vec3 a, Vec3 b, double wide) {
        Vec3 d = b.subtract(a);
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(wide + 1, 1.5, wide + 1), t -> {
            if (t == p || !t.isAlive() || !Casts.foe(p, t)) return false;
            Vec3 r = t.position().subtract(a);
            double k = d.lengthSqr() < 1e-6 ? 0 : Math.clamp(r.dot(d) / d.lengthSqr(), 0, 1);
            return r.subtract(d.scale(k)).multiply(1, .5, 1).length() <= wide + t.getBbWidth() / 2;
        });
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, on); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
    /** Whoever swung at them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
}
