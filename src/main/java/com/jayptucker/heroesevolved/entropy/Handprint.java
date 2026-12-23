package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.entropy.Places.How;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** Handprint: a hand laid on the place you are looking at, and taken away. */
final class Handprint {
    private Handprint() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> Stripped.press(p) || TreadLightly.press(p) || look(p, REACH) == null && (plant(p) || MothEaten.press(p)) || lay(p, false);
            case SNEAK -> HiddenHands.touch(p) || lay(p, true);
            case AIR -> vault(p) || lay(p, false);
            case SPRINT -> { pose(p, ArmPose.ENT_TRAIL, TRAIL + 4); Casts.start(new Trail(p)); sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, .6F, .7F); yield true; }
            case DODGE -> back(p);
        };
    }

    /** A foe's plant: rot takes it through ripe, and over. */
    private static boolean plant(ServerPlayer p) {
        if (!com.jayptucker.heroesevolved.overgrowth.ComeUpRoses.rot(p, REACH)) return false;
        pose(p, ArmPose.ENT_PRINT, 12);
        pay(p, 1);
        return true;
    }

    private static boolean lay(ServerPlayer p, boolean quiet) {
        Look at = look(p, REACH);
        BlockHitResult wall = at == null ? wall(p) : null;
        if (!quiet && at == null && wall != null && HiddenHands.touch(p)) return true;
        if (at != null && !Places.ages(p, at.body())) { say(p, "entropy.heroesevolved.wont_age"); return false; }
        pose(p, quiet ? ArmPose.ENT_QUIET : ArmPose.ENT_PRINT, 12);
        Casts.start(new Lay(p, at == null ? null : at.body(), wall, quiet));
        return true;
    }

    /** The wall or floor a hand would come down on. */
    static BlockHitResult wall(ServerPlayer p) {
        BlockHitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(REACH + .8)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** A print on whoever it was meant for, with everything a print does. */
    static boolean print(ServerPlayer p, LivingEntity t, Place place, Vec3 at, How how) {
        boolean took = Places.print(p, t, place, how);
        Vec3 out = p.getEyePosition().subtract(at).normalize();
        show(p, Piece.ENT_PRINT, at, at.add(out), took ? 1 : .5, t);
        if (!took) return false;
        if (!how.silent()) sound(p, at, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .6F);
        sound(p, at, SoundEvents.COPPER_BULB_TURN_OFF, how.silent() ? .25F : .7F, .7F);
        return true;
    }

    /** One hand laid and lifted; still down at {@link Press#HOLD}, it stays there and the edge runs three times as fast. */
    static final class Lay extends Casts.Cast {
        private LivingEntity foe; private final BlockHitResult wall; private final boolean quiet; private boolean kept, laid;
        Lay(ServerPlayer p, LivingEntity foe, BlockHitResult wall, boolean quiet) { super(p, NewPowers.ENTROPY); this.foe = foe; this.wall = wall; this.quiet = quiet; }
        @Override protected boolean tick() {
            if (age == PRINT_LANDS) {
                Look at = foe != null && foe.isAlive() && Casts.centre(foe).distanceTo(p.getEyePosition()) < REACH + 1.4 + foe.getBbWidth() * .5 ? on(foe, p.getEyePosition(), p.getLookAngle()) : look(p, REACH);
                if (at != null) {
                    foe = at.body();
                    if (!pay(p, 1)) return false;
                    boolean one = has(p, "fingertip");
                    How how = one ? How.FINGERTIP : quiet ? How.QUIET : How.TOUCH;
                    laid = print(p, foe, at.place(), at.at(), how);
                    if (!laid) Grey.GREY.give(p, 1, false);
                    else if (has(p, "left_and_right")) other(at);
                } else {
                    BlockHitResult on = wall != null ? wall : wall(p);
                    if (on == null) return false;
                    if (!pay(p, 1)) return false;
                    if (!ground(p, on)) Grey.GREY.give(p, 1, false);
                    return false;
                }
            }
            if (age < Press.HOLD) return true;
            if (!laid || foe == null || !foe.isAlive() || has(p, "fingertip")) return false;
            if (age == Press.HOLD && !Press.held(p, Move.PRINT.key)) return false;
            // Keep your hand there.
            if (!Press.held(p, Move.PRINT.key) || age > Press.HOLD + KEEP_MOST || Casts.centre(foe).distanceTo(p.getEyePosition()) > REACH + 1.6 + foe.getBbWidth() * .5) return false;
            if (!kept) { kept = true; flag(p, KEEPING, true); }
            if (age % 10 == Press.HOLD) { pose(p, ArmPose.ENT_KEEP, 14); sound(p, Casts.centre(foe), SoundEvents.MOSS_CARPET_STEP, .5F, .5F); }
            Places.keep(foe);
            return OverexertionService.drain(p, .35);
        }
        /** Left and Right: the other hand, on another foe or the other side of this one, for the same streak. */
        private void other(Look first) {
            LivingEntity second = null; double least = (REACH + 1) * (REACH + 1);
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), REACH + 1)) {
                double d = t.distanceToSqr(p);
                if (t != first.body() && d < least && Places.ages(p, t) && StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))) { least = d; second = t; }
            }
            if (second != null) { print(p, second, Place.CHEST, Casts.centre(second), quiet ? How.QUIET : How.TOUCH); return; }
            Places.Body b = Places.of(first.body());
            if (b == null) return;
            for (Place next : Place.NEXT[first.place().ordinal()]) if (b.state[next.ordinal()] == Places.FRESH) { Places.print(p, first.body(), next, How.TOUCH); return; }
        }
        @Override protected void end() { if (kept) flag(p, KEEPING, false); }
    }

    /** On a wall, a floor, a door: that patch of it goes old, and waits for a knock. */
    static boolean ground(ServerPlayer p, BlockHitResult on) {
        BlockPos pos = on.getBlockPos();
        if (!Surfaces.ages(p, p.serverLevel(), pos)) { say(p, "entropy.heroesevolved.wont_age"); return false; }
        Map<BlockPos, Integer> cells = new HashMap<>();
        Direction face = on.getDirection();
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            BlockPos at = switch (face.getAxis()) { case X -> pos.offset(0, a, b); case Y -> pos.offset(a, 0, b); case Z -> pos.offset(a, b, 0); };
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty()) cells.put(at, 4 + 6 * (Math.abs(a) + Math.abs(b)));
        }
        Vec3 at = on.getLocation();
        show(p, Piece.ENT_PRINT, at, at.add(Vec3.atLowerCornerOf(face.getNormal())), 1.2, null);
        sound(p, at, SoundEvents.ROOTED_DIRT_HIT, 1, .6F);
        if (has(p, "hand_me_down") && EntropyNodes.leave(p, pos)) say(p, "entropy.heroesevolved.left_there");
        return Surfaces.lay(p, at, cells, GROUND) != null;
    }

    // ---- In the air: over its head, and down behind it

    private static boolean vault(ServerPlayer p) {
        Vec3 way = StyleHits.level(p);
        LivingEntity foe = null; double least = 4.2 * 4.2;
        for (LivingEntity t : StyleHits.foes(p, p.position(), 4.4)) {
            Vec3 to = t.position().subtract(p.position());
            double d = to.horizontalDistanceSqr();
            if (d < least && to.multiply(1, 0, 1).normalize().dot(way) > .3 && Places.ages(p, t)) { least = d; foe = t; }
        }
        if (foe == null) return false;
        Vec3 over = foe.position().subtract(p.position()).multiply(1, 0, 1), dir = over.lengthSqr() < 1e-3 ? way : over.normalize();
        double far = over.horizontalDistance() + foe.getBbWidth() * .5 + 1.4, high = foe.getY() + foe.getBbHeight() + .3 - p.getY();
        // Up over its head at the middle of the way, by the client's own fall: v t - .04 t^2.
        double up = Mth(high / (VAULT * .5) + .04 * VAULT * .5, .34, .95);
        Casts.launch(p, dir.scale(far / 6.4).add(0, up, 0));
        pose(p, ArmPose.ENT_VAULT, VAULT + 7);
        LivingEntity t = foe;
        later(p, VAULT / 2, () -> { if (t.isAlive() && t.distanceTo(p) < 4 && pay(p, 1)) { print(p, t, Place.HEAD, t.position().add(0, t.getBbHeight() * .86, 0), How.TOUCH); if (has(p, "left_and_right")) Places.print(p, t, Place.HOLDS, How.TOUCH); } });
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, .8F, .8F);
        return true;
    }
    private static double Mth(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    /** Sprinting: a hand trailed along a line of them, up to four, for one streak. */
    static final class Trail extends Casts.Cast {
        private final Set<UUID> done = new HashSet<>();
        Trail(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            Vec3 hand = p.position().add(0, 1.15, 0).add(StyleHits.level(p).scale(.6));
            for (LivingEntity t : StyleHits.foes(p, hand, 2.3)) {
                if (done.size() >= 4 || !Places.ages(p, t) || !done.add(t.getUUID())) continue;
                if (done.size() == 1 && !pay(p, 1)) return false;
                Vec3 at = Casts.centre(t).add(0, t.getBbHeight() * .1, 0);
                print(p, t, Place.HOLDS, at.add(p.getEyePosition().subtract(at).normalize().scale(t.getBbWidth() * .5)), How.TOUCH);
            }
            return age < TRAIL;
        }
    }

    /** Right after a dodge: on its back, where it can't reach, and it goes twice as far. */
    private static boolean back(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null || foe.distanceTo(p) > REACH + 1.5) { Look at = look(p, REACH); foe = at == null ? null : at.body(); }
        if (foe == null || !Places.ages(p, foe)) return lay(p, false);
        LivingEntity t = foe;
        pose(p, ArmPose.ENT_BACK, 14);
        later(p, PRINT_LANDS, () -> { if (t.isAlive() && t.distanceTo(p) < REACH + 2 && pay(p, 1)) { Vec3 at = Casts.centre(t).add(0, t.getBbHeight() * .15, 0); print(p, t, Place.CHEST, at.add(p.getEyePosition().subtract(at).normalize().scale(t.getBbWidth() * .5)), How.BACK); } });
        return true;
    }
}
