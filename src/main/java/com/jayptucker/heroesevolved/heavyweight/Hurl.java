package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Hurl: letting go. The last thing picked up goes first, with its own weight and all of the thrower's in it. Held, it is
 * swung round and round until the key comes up. With empty hands it is a two-handed shove.
 */
final class Hurl {
    /** Ticks a throw waits to see whether it is a swing. */
    private static final int HOLD_AT = Press.HOLD;
    static final double DRAIN = 2;

    private Hurl() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Throw.class) != null || Casts.running(p, Whirl.class) != null) return false;
        if (GotIt.throwBack(p)) return true;
        Load.Held h = Load.last(p);
        if (h == null) return shove(p);
        if (h.kind == Load.Kind.FRIEND) { toss(p, h, how == Press.SNEAK); return true; }
        switch (how) {
            case AIR -> spike(p, h);
            case SPRINT -> roll(p, h);
            case SNEAK -> { return set(p, h); }
            case DODGE -> hip(p, h);
            case TAP -> Casts.start(new Throw(p, h));
        }
        return true;
    }

    /** What is left of a blow for each kind of letting go, and where the thing leaves from. */
    private static Vec3 from(Load.Held h) { return h.middle(); }

    /** The way to throw so that it comes down on what is looked at, {@code speed} blocks a tick. */
    static Vec3 aimed(ServerPlayer p, Vec3 from, double speed, boolean straight) {
        Vec3 to = aim(p, 40);
        LivingEntity foe = StyleHits.aimed(p, 36, 1.2);
        if (foe != null && !Load.holds(p, foe)) to = Casts.centre(foe);
        Vec3 way = to.subtract(from);
        double d = way.length();
        if (d < 1e-3) return p.getLookAngle().scale(speed);
        Vec3 v = way.scale(speed / d);
        return straight ? v : v.add(0, Math.min(.62, THROW_GRAVITY * (d / speed + 1) / 2), 0);
    }

    // ---- With empty hands

    private static boolean shove(ServerPlayer p) {
        pose(p, ArmPose.HEAVY_SHOVE, 14);
        Vec3 dir = StyleHits.level(p);
        show(p, Piece.HEAVY_GRIP, p.getEyePosition().add(p.getLookAngle().scale(2)), p.getEyePosition(), .9, null);
        StyleMotion.skid(p, dir.scale(.34), 4);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < SHOVES) return true;
                boolean any = false;
                for (LivingEntity t : foes(p, p.getEyePosition().add(dir.scale(SHOVE_REACH / 2)), SHOVE_REACH)) {
                    Vec3 to = t.position().subtract(p.position());
                    if (to.dot(dir) < -.2 || Math.abs(to.x * dir.z - to.z * dir.x) > 1.5 || to.horizontalDistance() > SHOVE_REACH + t.getBbWidth() / 2 || !StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))) continue;
                    any = true;
                    strike(p, t, damage(p, 3), dir, Load.weight(p));
                    // They leave at a run and don't stop for whoever is behind them.
                    Casts.hurl(p, t, dir.scale(1.25 * HeavyweightService.shove(Load.weight(p))).add(0, .3, 0), damage(p, 2));
                }
                sound(p, p.getEyePosition(), cue(any ? PowerCue.IMPACT : PowerCue.STRIKE), 1, any ? 1.1F : .9F);
                if (any) shake(p, p.position(), 6, .3F, 5);
                return false;
            }
        });
        return true;
    }

    // ---- The throw, and the swing it turns into

    static final class Throw extends Casts.Cast {
        private final Load.Held h;
        private final boolean big;
        private final Vec3 still;
        private final boolean ran;
        Throw(ServerPlayer p, Load.Held h) {
            super(p, NewPowers.HEAVYWEIGHT);
            this.h = h; big = h.heft.seat() == OVER;
            still = p.getDeltaMovement();
            ran = HeavyweightNodes.ranJustNow(p);
        }
        @Override protected boolean tick() {
            if (!Load.of(p).contains(h)) return false;
            if (age == 1) {
                pose(p, big ? ArmPose.HEAVY_THROW_BIG : ArmPose.HEAVY_THROW, big ? 22 : 18);
                sound(p, p.position(), cue(PowerCue.STRIKE), .9F, .75F);
            }
            boolean held = Press.held(p, Move.HURL.key);
            if (held && age >= HOLD_AT) { Casts.start(new Whirl(p, h)); return false; }
            if (held || age < (big ? THROWS_BIG : THROWS)) return true;
            // Run with a tree, stop dead, and let go: it turns over once and comes down on its other end.
            if (h.kind == Load.Kind.TREE && ran && still.horizontalDistance() < .06) { caber(p, h); return false; }
            release(p, h, 0);
            return false;
        }
    }

    /** Lets go of {@code h} after {@code turns} times round. */
    static void release(ServerPlayer p, Load.Held h, double turns) {
        double weight = Load.weight(p) - Weighing.light(p.level(), h.weight) * (Weights.WEIGHTS.surging(p) ? 2 : 1);
        boolean straight = has(p, "dead_straight");
        double speed = (straight ? STRAIGHT_SPEED : THROW_SPEED) * (1 + .16 * Math.min(TURNS, turns));
        Vec3 from = from(h), way = aimed(p, from, speed, straight);
        // The hand leads: the thing leaves from where it is on the body, and the whole back goes after it.
        show(p, Piece.HEAVY_PATH, from, from.add(way.scale(straight ? 12 : 7)), straight ? 1 : 0, null, Math.max(1, h.weight));
        sound(p, from, cue(PowerCue.CAST), 1.1F, .92F);
        shake(p, p.position(), 5, .28F, 5);
        let(p, h.weight);
        Throws.Flight f = Throws.fly(h, straight ? Throws.Way.STRAIGHT : Throws.Way.ARC, way, Math.max(0, weight) + h.weight, Throws.base(h) * (1 + .2 * Math.min(TURNS, turns)));
        if (f != null) HeavyweightNodes.threw(p, f);
    }
    /** Everything it was holding down springs up. */
    static void let(ServerPlayer p, int weight) { show(p, Piece.HEAVY_LETGO, p.position(), p.position().add(StyleHits.level(p)), 1, p, weight); }

    private static void caber(ServerPlayer p, Load.Held h) {
        Techniques.find(p, NewPowers.HEAVYWEIGHT, "toss_the_caber");
        Vec3 dir = StyleHits.level(p), to = Ground.floor(p.serverLevel(), p.position().add(dir.scale(11)).add(0, 4, 0), 14);
        double weight = Load.weight(p);
        let(p, h.weight);
        sound(p, p.position(), cue(PowerCue.HEAVY), 1, 1.1F);
        Throws.Flight f = Throws.fly(h, Throws.Way.PATH, dir.scale(1), weight + 1, Throws.base(h) * 1.25);
        if (f != null) f.path(to, 6, 24).caber();
    }

    /** Round and round at arm's length, faster every turn. */
    static final class Whirl extends Casts.Cast {
        private final Load.Held h;
        private final double reach;
        private final boolean round;
        private final Map<UUID, Integer> struck = new HashMap<>();
        Whirl(ServerPlayer p, Load.Held h) {
            super(p, NewPowers.HEAVYWEIGHT);
            this.h = h; round = has(p, "round_and_round"); reach = (round ? ROUND_REACH : WHIRL_REACH) + Math.min(1.4, h.reach() * .4);
        }
        @Override protected boolean tick() {
            if (!Load.of(p).contains(h)) return false;
            if (age == 1) { h.heft.mode(HeftEntity.SWUNG); flag(p, SPIN, true); pose(p, ArmPose.HEAVY_SPIN, 400); }
            boolean held = Press.held(p, Move.HURL.key);
            double turns = whirl(age) / (Math.PI * 2);
            // Without the evolution three turns are all there are in it.
            if (!held || !round && age > TURNS * (TURN_SLOW + TURN_FAST) / 2 + 10 || age > 240 || age % 5 == 0 && !OverexertionService.drain(p, DRAIN / 4)) { out(turns); return false; }
            double was = whirl(age - 1), now = whirl(age);
            float yaw = p.getYRot();
            for (LivingEntity t : foes(p, p.position().add(0, 1, 0), reach + 1)) {
                Vec3 to = t.position().subtract(p.position());
                double d = to.horizontalDistance();
                if (d > reach + t.getBbWidth() / 2 || Math.abs(to.y) > 2.2 || age - struck.getOrDefault(t.getUUID(), -20) < 8) continue;
                // Struck as it comes round to them, not all at once.
                double a = Math.toRadians(yaw) + was, at = Math.atan2(-to.x, to.z);
                double ahead = net.minecraft.util.Mth.positiveModulo(at - a, Math.PI * 2);
                if (ahead > now - was + .35 && d > 1.2) continue;
                struck.put(t.getUUID(), age);
                Vec3 round = new Vec3(-to.z, 0, to.x).normalize(), out = to.multiply(1, 0, 1).normalize();
                strike(p, t, damage(p, 3.2 * (1 + .12 * h.weight)), round, h.weight + 1);
                Casts.hurl(p, t, out.scale(.55).add(round.scale(.5)).scale(HeavyweightService.shove(Load.weight(p))).add(0, .3, 0), damage(p, 2));
            }
            if (Math.floor(now / (Math.PI * 2)) > Math.floor(was / (Math.PI * 2)) || age == 2) {
                show(p, Piece.HEAVY_WHIRL, p.position(), p.position().add(StyleHits.level(p)), reach, p, (int) Math.min(9, turns * 2 + 1));
                sound(p, p.position(), cue(PowerCue.STRIKE), 1.2F, (float) Math.min(1.35, .7 + turns * .16));
            }
            return true;
        }
        private void out(double turns) {
            h.heft.mode(HeftEntity.HELD);
            pose(p, ArmPose.HEAVY_SPIN_OUT, 18);
            release(p, h, turns);
        }
        @Override protected void end() {
            flag(p, SPIN, false);
            if (Load.of(p).contains(h) && h.heft.mode() == HeftEntity.SWUNG) h.heft.mode(HeftEntity.HELD);
            ArmPosePayload.clearIf(p, ArmPose.HEAVY_SPIN);
        }
    }

    // ---- The other ways of letting go

    /** Straight down. It goes down, and you go up. */
    private static void spike(ServerPlayer p, Load.Held h) {
        pose(p, ArmPose.HEAVY_SPIKE, 18);
        double weight = Load.weight(p);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 3) { p.setDeltaMovement(p.getDeltaMovement().multiply(.7, .4, .7)); return true; }
                if (!Load.of(p).contains(h)) return false;
                Vec3 look = p.getLookAngle();
                let(p, h.weight);
                sound(p, p.position(), cue(PowerCue.CAST), 1.2F, .85F);
                Throws.fly(h, Throws.Way.DOWN, new Vec3(look.x * .35, -1.9, look.z * .35), weight, Throws.base(h) * 1.15);
                Casts.launch(p, new Vec3(look.x * .25, .62 + .07 * Math.min(8, h.weight + weight), look.z * .25));
                return false;
            }
        });
    }
    /** Along the ground, through a whole line of them. */
    private static void roll(ServerPlayer p, Load.Held h) {
        pose(p, ArmPose.HEAVY_ROLL_OUT, 18);
        double weight = Load.weight(p);
        Vec3 dir = StyleHits.level(p);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 3) return true;
                if (!Load.of(p).contains(h)) return false;
                let(p, h.weight);
                sound(p, p.position(), cue(PowerCue.STRIKE), 1.2F, .7F);
                Throws.Flight f = Throws.fly(h, Throws.Way.ROLL, dir.scale(ROLL_SPEED), weight, Throws.base(h) * .85);
                if (f != null) {
                    // It starts at their feet, not at their shoulder.
                    Vec3 at = Ground.floor(level, p.position().add(dir.scale(.9)).add(0, .6, 0), 3).add(0, .05, 0);
                    f.start(at);
                    show(p, Piece.HEAVY_ROAD, at, at.add(dir.scale(ROLL_RANGE)), .45, null, 0);
                }
                return false;
            }
        });
    }
    /** Over the hip, into the ground behind. */
    private static void hip(ServerPlayer p, Load.Held h) {
        pose(p, ArmPose.HEAVY_HIP, 18);
        double weight = Load.weight(p);
        Vec3 behind = p.position().subtract(StyleHits.level(p).scale(1.7));
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 4) return true;
                if (!Load.of(p).contains(h)) return false;
                let(p, h.weight);
                Vec3 to = Ground.floor(level, behind.add(0, 1, 0), 4);
                Throws.Flight f = Throws.fly(h, Throws.Way.DOWN, to.subtract(h.middle()).normalize().scale(1.1), weight, Throws.base(h) * 1.2);
                return false;
            }
        });
    }

    /** A friend, high and easy; sneaking, higher still. */
    private static void toss(ServerPlayer p, Load.Held h, boolean high) {
        pose(p, ArmPose.HEAVY_THROW_BIG, 20);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < THROWS_BIG) return true;
                LivingEntity friend = h.living();
                if (friend == null || !Load.loose(h, false)) return false;
                Vec3 look = StyleHits.level(p);
                if (friend instanceof ServerPlayer other) { StyleMotion.cushion(other, 160); pose(other, ArmPose.HEAVY_LEAP, 20); }
                StyleMotion.push(friend, look.scale(high ? .55 : 1.15).add(0, high ? 1.15 : .72, 0));
                sound(p, p.position(), cue(PowerCue.DODGE), 1, 1.1F);
                show(p, Piece.HEAVY_LETGO, p.position(), p.position().add(look), 1, null, 1);
                return false;
            }
        });
    }

    /** Down where they look: a block built for good, a slab or a tree standing as cover, somebody put on their feet. */
    private static boolean set(ServerPlayer p, Load.Held h) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 there = hit.getType() == HitResult.Type.MISS ? Ground.floor(p.serverLevel(), p.position().add(StyleHits.level(p).scale(1.8)).add(0, 1, 0), 4) : hit.getLocation();
        BlockPos cell = hit.getType() == HitResult.Type.MISS ? BlockPos.containing(there.x, there.y + .1, there.z) : hit.getBlockPos().relative(hit.getDirection());
        pose(p, ArmPose.HEAVY_SET, 18);
        if (h.kind == Load.Kind.BLOCK) {
            if (p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(cell))) { say(p, "heavyweight.heroesevolved.no_room"); return false; }
            BlockState of = h.material();
            if (!Load.set(h, cell)) { say(p, "heavyweight.heroesevolved.no_room"); return false; }
            sound(p, Vec3.atCenterOf(cell), of.getSoundType().getPlaceSound(), 1, .75F);
            thud(p, Vec3.atCenterOf(cell), h.weight - 1);
            return true;
        }
        if (h.body == null) return stand(p, h, there);
        if (!Load.loose(h, true)) return false;
        Vec3 at = Vec3.atBottomCenterOf(cell);
        Load.place(h.body, p, at);
        if (h.body instanceof LivingEntity t) {
            StyleMotion.push(t, Vec3.ZERO);
            if (t instanceof ServerPlayer other) StyleMotion.cushion(other, 40);
            // Put down gently, a golem thinks well of you for a while.
            if (t instanceof IronGolem golem) HeavyweightNodes.befriend(p, golem);
        }
        thud(p, at, h.weight - 1);
        return true;
    }
    /** A slab on its edge, or a trunk laid across: cover for as long as the ground takes to fill in. */
    private static boolean stand(ServerPlayer p, Load.Held h, Vec3 at) {
        Direction facing = p.getDirection(), side = facing.getClockWise();
        java.util.List<BlockState> of = h.shape.cells().stream().map(HeftShape.Cell::state).filter(s -> h.kind == Load.Kind.SLAB || s.is(net.minecraft.tags.BlockTags.LOGS)).toList();
        BlockPos foot = BlockPos.containing(at.x, at.y + .1, at.z);
        if (h.kind == Load.Kind.SLAB && foot.closerToCenterThan(p.position(), 1.6)) foot = foot.relative(facing);
        if (!Load.loose(h, true)) return false;
        int wide = h.kind == Load.Kind.SLAB ? 1 : 2, high = h.kind == Load.Kind.SLAB ? 3 : 2, i = 0;
        for (int y = 0; y < high; y++) for (int x = -wide; x <= wide; x++) {
            if (of.isEmpty() || i >= of.size() && h.kind != Load.Kind.SLAB) break;
            BlockState state = of.get(i++ % of.size());
            if (state.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) state = state.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, side.getAxis());
            TemporaryBlocks.place(p.serverLevel(), foot.relative(side, x).above(y), state, GROUND_BACK, p);
        }
        if (h.hole != null) h.hole.close(GROUND_BACK);
        h.heft.discard();
        Vec3 mid = Vec3.atBottomCenterOf(foot);
        show(p, Piece.HEAVY_DENT, mid, mid, 1.8, null, h.weight);
        thud(p, mid, h.weight);
        return true;
    }
}
