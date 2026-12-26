package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wind Shear (Stormbreaker, December 2026): an open hand slashed across your aim throws a crescent of wind skimming out
 * along it, {@link #SPEED} blocks a tick, up to {@link #RANGE} blocks; a wall stops it. Every foe it passes through is cut
 * once for {@link #damage} and thrown aside (never a boss). The faster its caster is, the wider it is ({@link #half}).
 *
 * <p>The way it goes is fixed at the press, and a thin line shows it (the plan) while the hand sweeps; the crescent leaves
 * the hand at the sweep's peak, {@link #RELEASE} ticks later, from {@link #hand} then. The server cuts along the same
 * {@link #front} the drawing flies, so a foe is hit as the crescent reaches it, and stepping off the line beats it. The
 * piece is sent twice: seed 0 at the press (the plan, bound to the caster), seed 1 at the release (the flight).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WindShear {
    public static final String NODE = "flight_wind_shear";
    /** Ticks from the press to the crescent leaving the hand: the peak of the cast's sweep. */
    public static final int RELEASE = 4;
    /** How far it flies, how fast (blocks a tick), and how far either side of its line it cuts, standing still and flat out. */
    public static final double RANGE = 22, SPEED = 2.5, HALF_WIDTH = 1.6, WIDEST = 4.5;
    /** Half as wide as it cuts, for somebody that much of the way to their best speed. */
    public static double half(double swift) { return HALF_WIDTH + (WIDEST - HALF_WIDTH) * Math.clamp(swift, 0, 1); }

    public static float damage(int tier) { return 5 + Mth.clamp(tier, 1, 5); }

    /** How far the crescent has flown {@code age} ticks after it left the hand. */
    public static double front(float age) { return Math.max(0, age) * SPEED; }

    /** Where it leaves: the casting hand, reached out along the aim from the shoulder. */
    public static Vec3 hand(LivingEntity body, Vec3 aim, float partial) {
        return BodyAnchors.mainShoulder(body, partial, true).add(aim.scale(.72));
    }

    private static final class Shear {
        final ServerPlayer owner; final ServerLevel level; final int tier; final Vec3 dir; final double half;
        final Set<UUID> cut = new HashSet<>();
        Vec3 origin; double length; int age;
        Shear(ServerPlayer owner, int tier, Vec3 dir) {
            this.owner = owner; this.level = owner.serverLevel(); this.tier = Mth.clamp(tier, 1, 5); this.dir = dir; this.half = half(Height.swift(owner));
        }
        boolean released() { return origin != null; }
        /** Ticks since it left the hand. */
        int flying() { return age - RELEASE; }
    }
    private static final Map<UUID, Shear> SHEARS = new HashMap<>();

    private WindShear() {}

    public static boolean canUse(ServerPlayer p) { return !SHEARS.containsKey(p.getUUID()); }

    /** Whether a crescent of this player's is winding up or in the air. */
    public static boolean flying(ServerPlayer p) { return SHEARS.containsKey(p.getUUID()); }

    static boolean start(ServerPlayer p, int tier) {
        if (!canUse(p)) return false;
        Vec3 dir = p.getLookAngle().normalize();
        Shear shear = new Shear(p, tier, dir);
        SHEARS.put(p.getUUID(), shear);
        ArmPosePayload.show(p, ArmPose.FLIGHT_CAST, 10);
        Vec3 from = hand(p, dir, 1);
        SetPiecePayload.sendSeeded(shear.level, Piece.FLIGHT_SHEAR, from, path(p, from, dir), (float) (shear.half / HALF_WIDTH), p, 0, 0);
        shear.level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_INHALE, SoundSource.PLAYERS, .7F, 1.6F);
        return true;
    }

    /** Shift + key before it leaves the hand: the sweep stops and nothing is thrown. */
    static boolean cancel(ServerPlayer p) {
        Shear shear = SHEARS.get(p.getUUID());
        if (shear == null || shear.released()) return false;
        SHEARS.remove(p.getUUID());
        ArmPosePayload.clearIf(p, ArmPose.FLIGHT_CAST);
        return true;
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (SHEARS.isEmpty()) return;
        for (var entry : List.copyOf(SHEARS.entrySet())) {
            Shear shear = entry.getValue();
            ServerPlayer p = shear.owner;
            if (p.getServer() != server || SHEARS.get(entry.getKey()) != shear) continue;
            // Before it leaves the hand it needs its caster; once thrown, it flies on whatever becomes of them.
            if (!shear.released() && (!p.isAlive() || p.isRemoved() || p.serverLevel() != shear.level
                    || !PowerRules.canAct(p) || !SkillTreeService.has(p, NODE))) {
                SHEARS.remove(entry.getKey(), shear);
                continue;
            }
            if (!step(shear)) SHEARS.remove(entry.getKey(), shear);
        }
    }

    /** One tick; false once it has spent itself. */
    private static boolean step(Shear shear) {
        ServerPlayer p = shear.owner;
        shear.age++;
        if (shear.age < RELEASE) return true;
        if (!shear.released()) release(shear);
        double before = Math.min(shear.length, front(shear.flying())), after = Math.min(shear.length, front(shear.flying() + 1));
        Vec3 a = shear.origin.add(shear.dir.scale(before)), b = shear.origin.add(shear.dir.scale(after));
        for (LivingEntity foe : shear.level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(shear.half + 1),
                t -> t != p && !shear.cut.contains(t.getUUID()) && FlightSkillService.hostile(p, t))) {
            Vec3 body = foe.getBoundingBox().getCenter(), nearest = nearest(a, b, body);
            if (nearest.distanceTo(body) > shear.half + foe.getBbWidth() * .5 || !Signatures.clear(shear.level, nearest, body)) continue;
            if (shear.cut.size() >= 24) break;
            shear.cut.add(foe.getUUID());
            cut(shear, foe, nearest);
        }
        if (after < shear.length - 1e-3) return true;
        // Spent: against a wall it breaks on the face it struck.
        if (shear.length < RANGE - .5) {
            Vec3 end = shear.origin.add(shear.dir.scale(shear.length));
            SetPiecePayload.send(shear.level, Piece.FLIGHT_STRUCK, end, end.subtract(shear.dir), 1, null);
            shear.level.playSound(null, end.x, end.y, end.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, .6F, 1.5F);
        }
        return false;
    }

    /** It leaves the hand: from where the hand is now, along the way fixed at the press. */
    private static void release(Shear shear) {
        ServerPlayer p = shear.owner;
        Vec3 eye = p.getEyePosition(), from = hand(p, shear.dir, 1);
        // A hand pressed through cover can't throw it from the far side.
        BlockHitResult blocked = shear.level.clip(new ClipContext(eye, from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (blocked.getType() == HitResult.Type.BLOCK) from = blocked.getLocation().subtract(shear.dir.scale(.1));
        shear.origin = from;
        Vec3 end = path(p, from, shear.dir);
        shear.length = from.distanceTo(end);
        SetPiecePayload.sendSeeded(shear.level, Piece.FLIGHT_SHEAR, from, end, (float) (shear.half / HALF_WIDTH), p, 0, 1);
        shear.level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, .9F, 1.4F);
    }

    /** Where its way ends: {@link #RANGE} blocks out, or the first wall. */
    private static Vec3 path(ServerPlayer p, Vec3 from, Vec3 dir) {
        Vec3 end = from.add(dir.scale(RANGE));
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : end;
    }

    /** A foe cut: hurt, and thrown off the side of the line it was nearer (a boss only hurt). */
    private static void cut(Shear shear, LivingEntity foe, Vec3 nearest) {
        ServerPlayer p = shear.owner;
        Vec3 body = foe.getBoundingBox().getCenter(), off = body.subtract(nearest);
        off = off.subtract(shear.dir.scale(off.dot(shear.dir)));
        off = new Vec3(off.x, 0, off.z);
        if (off.lengthSqr() < 1e-3) off = new Vec3(-shear.dir.z, 0, shear.dir.x);
        off = off.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : off.normalize();
        Signatures.hit(foe, p.damageSources().playerAttack(p), damage(shear.tier));
        Height.fought(p);
        Signatures.fling(foe, off.scale(.8).add(shear.dir.multiply(1, 0, 1).scale(.35)).add(0, .3, 0));
        SetPiecePayload.send(shear.level, Piece.FLIGHT_STRUCK, body, body.add(shear.dir), 1, null);
        shear.level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .8F, 1.5F);
    }

    private static Vec3 nearest(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 ab = b.subtract(a);
        double along = ab.lengthSqr() < 1e-6 ? 0 : Mth.clamp(point.subtract(a).dot(ab) / ab.lengthSqr(), 0, 1);
        return a.add(ab.scale(along));
    }

    /** Death, logout, a respec or the power taken: a crescent still in the hand is never thrown. */
    public static void forget(ServerPlayer p) {
        Shear shear = SHEARS.get(p.getUUID());
        if (shear != null && !shear.released()) SHEARS.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { SHEARS.clear(); }
}
