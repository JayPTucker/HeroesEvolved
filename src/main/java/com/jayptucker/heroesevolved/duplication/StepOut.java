package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** Step Out: one more of them, beside them or sent somewhere, under their feet, ahead of them or behind whoever swung. */
final class StepOut {
    /** How long a key held as they leave one here is until that one is staying for good. */
    static final int FOR_GOOD = 30;
    private static final double CHARGE = 9;

    private StepOut() {}

    static boolean press(ServerPlayer p, Press how) {
        Selves s = Selves.of(p);
        return switch (how) {
            case TAP -> { if (FullHouse.HOUSE.spent(p)) { s.refuse("beside"); yield false; } Casts.start(new Out(p)); yield true; }
            case AIR -> up(p, s);
            case SPRINT -> charge(p, s);
            case SNEAK -> leave(p, s);
            case DODGE -> behind(p, s);
        };
    }

    /** The shoulder leads while the question is open: let go and another is standing there; held, and it is for sending one. */
    static final class Out extends Casts.Cast {
        private boolean pointing;
        Out(ServerPlayer p) { super(p, NewPowers.DUPLICATION); }
        @Override protected boolean tick() {
            boolean down = Press.held(p, Move.STEP.key);
            Selves s = Selves.of(p);
            if (!pointing) {
                if (!down) { tap(s); return false; }
                if (age < Press.HOLD) return true;
                // Nobody to send and nobody who can step out: say so now, not when they let go.
                if (s.ones().isEmpty() && s.wont() != null) { s.refuse(s.wont()); return false; }
                pointing = true;
                flag(p, POINTING, true);
                sound(p, p.position(), SoundEvents.BOOK_PUT, .6F, 1.6F);
            }
            if (age % 20 == 8) mine(p, ArmPose.DUP_POINT, 26);
            if (down && age < 400) return true;
            send(s);
            return false;
        }
        private void tap(Selves s) {
            Vec3 way = StyleHits.level(p);
            int side = s.ones().size() % 2 == 0 ? 1 : -1;
            if (s.stepOut(p.position().add(StyleHits.right(way).scale(LINK * side)), Job.FOLLOW, true) != null) mine(p, ArmPose.DUP_STEP_OUT, 16);
        }
        private void send(Selves s) {
            com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.DUP_POINT);
            // One of them is what they are looking at: it comes back, or (until Fold In) it comes home.
            One seen = s.looked(.1);
            if (seen != null) {
                if (seen.job == Job.FOLLOW || level(p) < 6) { if (level(p) < 6 || seen.at().distanceToSqr(p.position()) < 9) homeward(p, s, seen); }
                else { Feet.letGo(seen); seen.told(Job.FOLLOW, null, null); say(p, "duplication.heroesevolved.comes_back"); }
                mine(p, ArmPose.DUP_SEND, 12);
                return;
            }
            Look at = look(p);
            One one = s.nearest(at.spot, true);
            // (At their side, as ever: out in front it would be all they could see.)
            if (one == null) one = s.stepOut(p.position().add(StyleHits.right(StyleHits.level(p)).scale(LINK * (s.ones().size() % 2 == 0 ? 1 : -1))), Job.FOLLOW, s.ones().isEmpty());
            if (one == null) one = s.nearest(at.spot, false);
            if (one == null) return;
            Feet.letGo(one);
            mine(p, ArmPose.DUP_SEND, 12);
            show(p, Piece.DUP_FEET, at.spot, at.spot.add(StyleHits.level(p)), 1, null, 0);
            sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, .9F, 1.5F);
            if (at.body != null) { one.told(Casts.foe(p, at.body) ? Job.FOE : Job.FRIEND, at.body, at.spot); say(p, Casts.foe(p, at.body) ? "duplication.heroesevolved.on_it" : "duplication.heroesevolved.with_them"); return; }
            one.told(at.block != null ? Job.HOLD : Job.SPOT, null, at.spot);
            one.block = at.block;
            say(p, at.block != null ? "duplication.heroesevolved.holds_it" : "duplication.heroesevolved.stands_there");
        }
        @Override protected void end() { if (pointing) flag(p, POINTING, false); }
    }

    record Look(LivingEntity body, BlockPos block, Vec3 spot) {}
    /** What they are pointing at, up to as far as one of them can go. */
    static Look look(ServerPlayer p) {
        double far = Feet.leash(p) - 2;
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        LivingEntity foe = StyleHits.aimed(p, far, .7);
        LivingEntity friend = com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, far, t -> t != p && Selves.whose(t) == null && Allies.allied(p, t));
        if (friend != null && (foe == null || friend.distanceToSqr(p) < foe.distanceToSqr(p))) return new Look(friend, null, friend.position());
        if (foe != null) return new Look(foe, null, foe.position());
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(aim.scale(far)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getLocation();
        if (hit.getType() != HitResult.Type.MISS) {
            BlockState state = p.level().getBlockState(hit.getBlockPos());
            if (Hands.holds(state)) return new Look(null, hit.getBlockPos().immutable(), state.getBlock() instanceof BasePressurePlateBlock ? Vec3.atBottomCenterOf(hit.getBlockPos()) : stand(p, hit));
            at = at.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.4));
        }
        return new Look(null, null, ground(p, at));
    }
    /** Somewhere to stand with a hand on that. */
    private static Vec3 stand(ServerPlayer p, BlockHitResult hit) {
        Vec3 c = Vec3.atCenterOf(hit.getBlockPos()), best = null;
        double least = 1e9;
        for (int i = 0; i < 8; i++) for (int down = 0; down < 3; down++) {
            Vec3 at = c.add(turned(new Vec3(0, 0, 1), i * Math.PI / 4).scale(.95)).add(0, -.5 - down, 0);
            if (!SpeedService.safe(p, at) || p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())).move(0, -.3, 0))) continue;
            double d = at.distanceToSqr(p.position()) + down * 4;
            if (d < least) { least = d; best = at; }
        }
        return best == null ? c : best;
    }
    static Vec3 ground(ServerPlayer p, Vec3 at) {
        BlockHitResult down = p.level().clip(new ClipContext(at.add(0, .3, 0), at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return down.getType() == HitResult.Type.MISS ? at : down.getLocation();
    }

    /** It walks up to them, and folds in. */
    private static void homeward(ServerPlayer p, Selves s, One o) {
        Feet.letGo(o);
        o.told(Job.FOLLOW, null, null);
        after(p, 1, () -> Casts.start(new Casts.Cast(p, NewPowers.DUPLICATION) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (!o.here() || !s.ones().contains(o)) return false;
                if (o.at().distanceToSqr(p.position()) > 1.7 * 1.7 && age < 120) { o.told(Job.WALK, p, p.position()); return true; }
                s.fold(o);
                return false;
            }
        }));
    }

    /** Up off their own shoulders: they go five blocks higher, and the other lands on its feet. */
    private static boolean up(ServerPlayer p, Selves s) {
        Vec3 at = p.position(), way = p.getDeltaMovement().multiply(1, 0, 1);
        One other = s.wont() == null ? s.stepOut(at, Job.FOLLOW, false) : null;
        if (other == null) {
            other = s.nearest(at, true);
            // Nobody left folded in: whoever is nearest is there already, or there is nobody and it is only for the step.
            if (other != null && other.at().distanceToSqr(at) > 25) other = null;
            if (other == null) guest(p, at, StepOut.ground(p, at), .1, ArmPose.DUP_UNDER, 16, 0); else other.put(at);
        }
        if (other != null) other.pose(ArmPose.DUP_UNDER, 14);
        mine(p, ArmPose.DUP_STEP_UP, 14);
        Casts.launch(p, new Vec3(way.x * 1.1, STEP_UP, way.z * 1.1));
        show(p, Piece.DUP_FAN, at.add(0, .1, 0), at.add(0, 1.1, 0), .7, null, fan(1, 1, 3));
        sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.3F);
        if (other != null) HiddenSelves.stepped(p, other);
        return true;
    }

    /** It keeps on running, shoulder first, into whoever they were running at. */
    private static boolean charge(ServerPlayer p, Selves s) {
        Vec3 way = StyleHits.level(p), from = p.position();
        One runner = s.wont() == null ? s.stepOut(from.add(way.scale(.5)), Job.FOLLOW, false) : null;
        if (runner == null) runner = s.nearest(from, true);
        if (runner != null && runner.at().distanceToSqr(from) > 16) runner = null;
        LivingEntity foe = StyleHits.aimed(p, CHARGE + 2, 1);
        if (foe != null) way = foe.position().subtract(from).multiply(1, 0, 1).normalize();
        double far = foe == null ? CHARGE : Math.clamp(foe.position().subtract(from).horizontalDistance() - foe.getBbWidth() * .5 - .3, 1, CHARGE);
        int ticks = Math.max(4, (int) Math.round(far));
        if (runner != null) { runner.carry(from.add(way.scale(far)), ticks, 0); runner.pose(ArmPose.DUP_CHARGE, ticks + 6); }
        else guest(p, from, from.add(way.scale(far)), 0, ArmPose.DUP_CHARGE, ticks + 4, 0);
        mine(p, ArmPose.DUP_LET_GO, 12);
        sound(p, from, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
        One body = runner;
        Vec3 to = way;
        Set<UUID> hit = new HashSet<>();
        Casts.start(new Casts.Cast(p, NewPowers.DUPLICATION) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                Vec3 at = body != null && body.here() ? body.at() : from.add(to.scale(far * ease(age / (double) ticks)));
                for (LivingEntity t : StyleHits.foes(p, at.add(to.scale(.5)).add(0, 1, 0), 1.7)) {
                    if (!hit.add(t.getUUID())) continue;
                    Casts.hurt(p, t, damage(p, 6));
                    Hands.fan(p, t, 1, 2, .9, at);
                    Casts.hurl(p, t, to.scale(1.05).add(0, .3, 0), damage(p, 3));
                    sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .7F);
                }
                return age < ticks + 2;
            }
        });
        return true;
    }

    /** One left here, sitting quite still. Held, somewhere they can always come back to. */
    private static boolean leave(ServerPlayer p, Selves s) {
        boolean good = level(p) >= Homebody.LEVEL;
        One one = s.stepOut(p.position().add(StyleHits.level(p).scale(.9)), Job.SIT, !good || s.wont() == null);
        if (one == null && !good) return false;
        if (one != null) { one.face(p.position()); mine(p, ArmPose.DUP_LEAVE, 16); HiddenSelves.sits(p, one); say(p, "duplication.heroesevolved.waits_here"); }
        if (good) Casts.start(new Casts.Cast(p, NewPowers.DUPLICATION) {
            @Override protected boolean tick() {
                if (!Press.held(p, Move.STEP.key) || !p.isShiftKeyDown()) return false;
                if (age < FOR_GOOD) return true;
                Homebody.leave(p, one);
                return false;
            }
        });
        return true;
    }

    /** Behind whoever has just missed them. */
    private static boolean behind(ServerPlayer p, Selves s) {
        LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 8, 1);
        if (foe == null) { Casts.start(new Out(p)); return true; }
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize(), at = foe.position().add(way.scale(foe.getBbWidth() * .5 + 1));
        One one = s.wont() == null ? s.stepOut(at, Job.FOE, false) : s.nearest(foe.position(), true);
        if (one != null) { if (one.at().distanceToSqr(at) > 1) { Vec3 to = s.room(at); if (to != null) { show(p, Piece.DUP_HOME, one.at(), to, .6, p, 0); one.put(to); } } one.told(Job.FOE, foe, at); one.face(foe.position()); }
        else guest(p, p.position().add(way.scale(.4)), at, 1.2, ArmPose.DUP_HOOK, 14, 0);
        mine(p, ArmPose.DUP_STEP_OUT, 12);
        One from = one;
        after(p, 8, () -> {
            if (!foe.isAlive()) return;
            if (from != null) from.pose(ArmPose.DUP_HOOK, 10);
            Casts.hurt(p, foe, damage(p, 5));
            Hands.fan(p, foe, 1, Math.max(2, s.count()), .9, at);
            sound(p, at, SoundEvents.PLAYER_ATTACK_STRONG, 1, 1);
        });
        return true;
    }
}
