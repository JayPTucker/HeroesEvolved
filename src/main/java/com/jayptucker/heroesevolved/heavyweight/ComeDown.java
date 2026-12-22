package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SkyburstMotionPayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** Come Down: up, over, and then all of it at once. The heavier they are the shorter it goes, and the wider the dent. */
final class ComeDown {
    /** Straight Back Up: how long after a landing that hit somebody, and how many times. */
    static final int AGAIN = 14, TIMES = 3;
    private static final class Landed { long at = -1000; int times; }
    private static final Map<UUID, Landed> LANDED = new HashMap<>();

    private ComeDown() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Leap.class) != null || Casts.running(p, Drop.class) != null) return false;
        LANDED.remove(p.getUUID());
        switch (how) {
            case AIR -> Casts.start(new Drop(p));
            case SPRINT -> {
                Vec3 dir = StyleHits.level(p);
                Casts.start(new Leap(p, true, false));
            }
            case SNEAK -> { return pin(p); }
            case DODGE -> { return elbow(p); }
            case TAP -> Casts.start(new Leap(p, false, false));
        }
        return true;
    }
    /** Straight Back Up: a landing that hit somebody can be a leap again. Free. */
    static boolean again(ServerPlayer p) {
        Landed l = LANDED.get(p.getUUID());
        if (l == null || !has(p, "straight_back_up") || p.serverLevel().getGameTime() - l.at > AGAIN || l.times >= TIMES || Casts.running(p, Leap.class) != null) return false;
        l.times++; l.at = -1000;
        Casts.start(new Leap(p, false, true));
        return true;
    }

    // ---- Landing: what every way down ends in

    /**
     * They have come down at {@code at} with {@code weight} behind it after falling {@code fell} blocks: the ground gives,
     * and everyone near is thrown. True if it hit somebody.
     */
    static boolean land(ServerPlayer p, Vec3 at, double fell, double base, double radius, Set<UUID> already) {
        double weight = Load.weight(p) + (has(p, "downhill") ? Math.floor(Math.max(0, fell) / 4) : 0);
        // What they threw and have come down into goes into the same blow.
        Throws.Flight met = has(p, "meet_it_there") ? Throws.near(p, at.add(0, 1, 0), 4) : null;
        if (met != null) { weight += 2 * met.h.weight(); met.met(); say(p, "heavyweight.heroesevolved.met"); }
        double r = radius * (1 + DENT * weight) + Math.min(2, fell * .04);
        boolean jumps = has(p, "everything_jumps");
        Vec3 floor = Ground.floor(p.serverLevel(), at, 3);
        show(p, Piece.HEAVY_DENT, floor, floor, Math.min(9, r), null, (int) Math.min(31, Math.round(weight)) | (jumps ? 32 : 0));
        thud(p, floor, weight + 2);
        sound(p, floor, p.level().getBlockState(BlockPos.containing(floor.x, floor.y - .1, floor.z)).getSoundType().getBreakSound(), 1.2F, .6F);
        shake(p, floor, r + 16, (float) Math.clamp(.45 + weight * .07, .45, 1.2), 9);
        boolean any = false;
        for (LivingEntity t : foes(p, at.add(0, .5, 0), r + .6)) {
            if (Math.abs(t.getY() - at.y) > 3 || !already.add(t.getUUID())) continue;
            double near = 1 - .45 * Math.min(1, t.distanceTo(p) / r);
            any = true;
            strike(p, t, damage(p, base, weight) * near, new Vec3(0, -1, 0), weight + 1);
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            out = out.lengthSqr() < .01 ? StyleHits.level(p) : out.normalize();
            Casts.hurl(p, t, out.scale(.55 * shove(weight)).add(0, .42 + .02 * Math.min(10, weight), 0), damage(p, 2, weight));
        }
        if (jumps) jump(p, floor, already);
        bell(p, floor, fell);
        Landed l = LANDED.computeIfAbsent(p.getUUID(), id -> new Landed());
        l.at = any ? p.serverLevel().getGameTime() : -1000;
        return any;
    }
    /** Everything Jumps: all that stands or lies on the ground within ten blocks goes up a block. */
    private static void jump(ServerPlayer p, Vec3 at, Set<UUID> already) {
        for (Entity e : p.serverLevel().getEntities(p, new AABB(at, at).inflate(10, 2.5, 10), e -> e.onGround() && !Load.holds(p, e) && !(e instanceof com.jayptucker.heroesevolved.entity.HeftEntity))) {
            if (e.position().distanceTo(at) > 10 || already.contains(e.getUUID())) continue;
            if (e instanceof LivingEntity t) { if (Casts.foe(p, t)) Casts.move(t, new Vec3(0, .62, 0)); }
            else { e.setDeltaMovement(e.getDeltaMovement().add(0, .45, 0)); e.hurtMarked = true; }
        }
    }
    /** High Striker: right beside a hanging bell it rings, as far off as the leap was high, and everyone who hears looks round. */
    private static void bell(ServerPlayer p, Vec3 at, double fell) {
        if (fell < 1.5) return;
        for (BlockPos near : BlockPos.betweenClosed(BlockPos.containing(at).offset(-2, 0, -2), BlockPos.containing(at).offset(2, 4, 2))) {
            if (!(p.level().getBlockState(near).getBlock() instanceof BellBlock bell)) continue;
            BlockPos hang = near.immutable();
            bell.attemptToRing(p, p.level(), hang, null);
            double heard = Math.clamp(fell * 8, 16, 96);
            sound(p, Vec3.atCenterOf(hang), SoundEvents.BELL_BLOCK, (float) (heard / 16), 1);
            show(p, Piece.HEAVY_BELL, at, Vec3.atCenterOf(hang), 1, null, (int) Math.min(40, fell));
            Techniques.find(p, NewPowers.HEAVYWEIGHT, "high_striker");
            for (LivingEntity t : foes(p, at, Math.min(48, heard))) if (t instanceof Mob mob) {
                // They look up at it: for two seconds it is all there is.
                mob.getLookControl().setLookAt(hang.getX() + .5, hang.getY() + .5, hang.getZ() + .5, 60, 60);
                if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.BLIND, 40);
            }
            return;
        }
    }

    /** Pushes them {@code step} this tick, however far that is, and the fall is theirs to land. */
    static void carry(ServerPlayer p, Vec3 step) {
        if (step.length() > 3.6) { p.setDeltaMovement(step); PacketDistributor.sendToPlayer(p, new SkyburstMotionPayload(step)); }
        else StyleMotion.push(p, step);
        StyleMotion.cushion(p, 60);
        p.resetFallDistance();
        for (Load.Held h : Load.of(p)) if (h.body != null) h.body.resetFallDistance();
    }

    // ---- The leaps

    static final class Leap extends Casts.Cast {
        private final boolean low, free;
        private boolean sinking, up;
        private Vec3 from, to;
        private double high, top;
        private int air, left;
        private final Set<UUID> hit = new HashSet<>();
        private Load.Held first;

        Leap(ServerPlayer p, boolean low, boolean free) { super(p, NewPowers.HEAVYWEIGHT); this.low = low; this.free = free; }

        @Override protected boolean tick() {
            if (!up) return ready();
            int k = age - left;
            Vec3 now = flight(from, to, high, Math.min(1, k / (double) air)), next = flight(from, to, high, Math.min(1, (k + 1) / (double) air));
            top = Math.max(top, p.getY());
            if (low) knees();
            // What they hold lands first, and they land on it.
            if (first != null && k == Math.max(2, air - 5) && Load.of(p).contains(first)) {
                Vec3 way = to.add(0, .4, 0).subtract(first.middle());
                double weight = Load.weight(p);
                Throws.fly(first, Throws.Way.DOWN, way.scale(1 / 4.0), weight, Throws.base(first));
            }
            boolean down = k > 3 && p.onGround();
            // A roof in the way isn't a landing: they come off it, and straight down.
            if (k > 1 && k < air && !down && p.verticalCollision && !p.verticalCollisionBelow) {
                if (!low) { Casts.start(new Drop(p, top)); return false; }
                high = 0;
            }
            if (k >= air || down || k > 4 && p.isInWater()) {
                land(p, p.position(), Math.max(0, top - p.getY()), low ? 5 : 6, low ? 2.6 : LAND_RADIUS, hit);
                pose(p, low ? ArmPose.HEAVY_LAND : ArmPose.HEAVY_LAND, 16);
                p.setDeltaMovement(0, 0, 0); p.hurtMarked = true;
                return false;
            }
            if (k == air / 2 && !low) pose(p, ArmPose.HEAVY_FALL, 60);
            // Theirs is the position; the arc only bends it back.
            carry(p, next.subtract(now).add(now.subtract(p.position()).scale(.3)));
            return true;
        }
        private boolean ready() {
            boolean held = !low && !free && Press.held(p, Move.DOWN.key);
            if (age == 1 && !low) pose(p, ArmPose.HEAVY_SINK, 60);
            if (!low && !free && held && age < 200) {
                if (age == Press.HOLD) {
                    sinking = true;
                    // The chalk goes where they look, as far as they have sunk.
                    show(p, Piece.HEAVY_MARK, p.position(), p.position().add(0, 1, 0), LAND_RADIUS * (1 + DENT * Load.weight(p)), p, (int) Math.round(100 * leaps(Burden.slows(p))));
                    sound(p, p.position(), cue(PowerCue.CHARGE), .8F, .9F);
                }
                if (sinking) p.setDeltaMovement(p.getDeltaMovement().multiply(.3, 1, .3));
                return true;
            }
            if (!free && !low && age < LEAPS) return true;
            go();
            return true;
        }
        private void go() {
            double share = leaps(Burden.slows(p));
            double range = (low ? LOW_RANGE : LEAP_RANGE + (sinking ? sunk(age) * (LONG_RANGE - LEAP_RANGE) : 0)) * share;
            from = p.position();
            Vec3 look = p.getLookAngle();
            if (low) look = new Vec3(look.x, 0, look.z).normalize().add(0, -.02, 0);
            to = landing(level, p, p.getEyePosition(), look, range);
            // Looking at the sky or at their own feet is still a leap.
            if (!low && to.distanceTo(from) < 2) to = Ground.floor(level, from.add(StyleHits.level(p).scale(2)).add(0, 2, 0), 12);
            double d = to.distanceTo(from);
            high = low ? 1.1 : arc(d); air = low ? (int) Math.clamp(4 + d * .55, 6, 13) : airTime(d);
            left = age; up = true; top = from.y;
            first = has(p, "twice_down") && !low ? Load.tool(p) : null;
            pose(p, low ? ArmPose.HEAVY_KNEES : ArmPose.HEAVY_LEAP, low ? air + 4 : 60);
            show(p, Piece.HEAVY_LETGO, from, from.add(look), 1.1, null, 3);
            if (!low) show(p, Piece.HEAVY_MARK, to, to, LAND_RADIUS * (1 + DENT * Load.weight(p)), null, -air);
            sound(p, from, cue(PowerCue.CAST), 1.1F, .85F);
            shake(p, from, 6, .3F, 5);
            carry(p, flight(from, to, high, 1.0 / air).subtract(from));
        }
        /** Knees first, through whoever is in the way. */
        private void knees() {
            for (LivingEntity t : foes(p, p.position().add(0, .7, 0), 1.7)) if (hit.add(t.getUUID())) {
                Vec3 dir = to.subtract(from).multiply(1, 0, 1).normalize();
                strike(p, t, damage(p, 5), dir, Load.weight(p) + 1);
                Casts.hurl(p, t, dir.scale(1.05 * shove(Load.weight(p))).add(0, .25, 0), damage(p, 2.5));
                shake(p, p.position(), 5, .4F, 4);
            }
        }
        @Override protected void end() {
            ArmPosePayload.clearIf(p, ArmPose.HEAVY_SINK); ArmPosePayload.clearIf(p, ArmPose.HEAVY_FALL);
            StyleMotion.cushion(p, 40);
        }
    }

    /** Straight down, now. */
    static final class Drop extends Casts.Cast {
        private final double top;
        Drop(ServerPlayer p) { this(p, p.getY()); }
        Drop(ServerPlayer p, double top) { super(p, NewPowers.HEAVYWEIGHT); this.top = top; }
        @Override protected boolean tick() {
            if (age == 1) { pose(p, ArmPose.HEAVY_FALL, 120); sound(p, p.position(), cue(PowerCue.DODGE), .9F, .7F); }
            if (age > 2 && (p.onGround() || p.isInWater())) {
                double fell = top - p.getY();
                land(p, p.position(), fell, 5 + Math.min(7, fell * .28), LAND_RADIUS, new HashSet<>());
                pose(p, ArmPose.HEAVY_LAND, 16);
                return false;
            }
            // A tick's stop at the top, so the eye catches it, and then all of it.
            carry(p, age <= 2 ? new Vec3(0, .06, 0) : new Vec3(p.getDeltaMovement().x * .4, -2.6, p.getDeltaMovement().z * .4));
            return age < 140;
        }
        @Override protected void end() { ArmPosePayload.clearIf(p, ArmPose.HEAVY_FALL); }
    }

    // ---- On top of somebody

    private static boolean pin(ServerPlayer p) {
        LivingEntity at = null;
        for (LivingEntity t : foes(p, p.position().add(StyleHits.level(p).scale(.9)).add(0, .5, 0), 2.6)) if (at == null || t.distanceToSqr(p) < at.distanceToSqr(p)) at = t;
        if (at == null) { say(p, "heavyweight.heroesevolved.nobody"); return false; }
        LivingEntity foe = at;
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (!foe.isAlive() || foe.distanceTo(p) > 4.5) return false;
                if (age == 1) { pose(p, ArmPose.HEAVY_ELBOW, 9); carry(p, new Vec3((foe.getX() - p.getX()) * .22, .34, (foe.getZ() - p.getZ()) * .22)); }
                if (age < 6) return true;
                if (age == 6) {
                    pose(p, ArmPose.HEAVY_PIN, PIN_TICKS + 6);
                    strike(p, foe, damage(p, 5), new Vec3(0, -1, 0), Load.weight(p) + 1);
                    dent(p, foe.position(), 1.7, Load.weight(p) + 1);
                    if (Casts.boss(foe)) return false;
                    flag(p, PIN, true);
                }
                if (age > 24 && !Press.held(p, Move.DOWN.key) || age > 6 + PIN_TICKS * (foe instanceof ServerPlayer ? 2 : 3) / 3) return false;
                Captives.hold(p, foe, Captives.How.HELD, 8);
                foe.setDeltaMovement(0, -.1, 0);
                Vec3 on = foe.position().subtract(StyleHits.level(p).scale(.35)).subtract(p.position()).multiply(1, 0, 1);
                StyleMotion.push(p, on.scale(.4).add(0, -.08, 0));
                if (age % 10 == 0) { Casts.hurt(p, foe, damage(p, 1.1)); shake(p, foe.position(), 4, .2F, 4); sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_WEAK, .8F, .6F); }
                return true;
            }
            @Override protected void end() { flag(p, PIN, false); ArmPosePayload.clearIf(p, ArmPose.HEAVY_PIN); if (foe.isAlive() && !Casts.boss(foe)) OneMore.down(p, foe, 12); }
        });
        return true;
    }

    /** Straight up, and down again on whoever swung: elbow first. */
    private static boolean elbow(ServerPlayer p) {
        LivingEntity at = Press.evaded(p);
        if (at == null) at = StyleHits.aimed(p, 6, 1.8);
        if (at == null) { Casts.start(new Leap(p, false, false)); return true; }
        LivingEntity foe = at;
        double floor = p.getY();
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                Vec3 to = foe.position().subtract(p.position()).multiply(1, 0, 1);
                if (age == 1) { pose(p, ArmPose.HEAVY_ELBOW, 24); sound(p, p.position(), cue(PowerCue.CAST), 1, 1.05F); }
                if (age <= 6) { carry(p, to.scale(.16).add(0, .72 * (1 - age / 8.0), 0)); return true; }
                boolean on = p.getY() < foe.getY() + foe.getBbHeight() * .8 || p.onGround();
                if (on || age > 24) {
                    if (foe.isAlive() && foe.distanceTo(p) < 3.2) {
                        strike(p, foe, damage(p, 8), new Vec3(0, -1, 0), Load.weight(p) + 2);
                        OneMore.down(p, foe, 40);
                    }
                    dent(p, p.position(), 2.2, Load.weight(p) + 1);
                    return false;
                }
                carry(p, to.scale(.3).add(0, -1.3, 0));
                return true;
            }
        });
        return true;
    }

    static void forget(ServerPlayer p) { LANDED.remove(p.getUUID()); }
    static void clear() { LANDED.clear(); }
}
