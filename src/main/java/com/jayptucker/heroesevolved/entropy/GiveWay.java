package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** Give Way: one knock, and everything old on it breaks at once. */
final class GiveWay {
    private GiveWay() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> { pose(p, ArmPose.ENT_KNOCK, 12); Casts.start(new Knock(p)); }
            case AIR -> { pose(p, ArmPose.ENT_STOMP, STOMP_MOST); StyleMotion.push(p, new Vec3(0, -1.1, 0)); StyleMotion.cushion(p, STOMP_MOST + 10); Casts.start(new Stomp(p)); }
            case SPRINT -> { pose(p, ArmPose.ENT_THROUGH, THROUGH + 4); Casts.start(new Through(p)); }
            case SNEAK -> { return hook(p); }
            case DODGE -> { return kick(p); }
        }
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, .9F, .7F);
        return true;
    }

    /** One knock on one body: everything old goes (One Good Knock: one place, old or not). */
    static int knock(ServerPlayer p, LivingEntity t, Place at) {
        Vec3 c = Casts.centre(t);
        show(p, Piece.ENT_KNOCK, c.add(p.getEyePosition().subtract(c).normalize().scale(t.getBbWidth() * .5)), c, 1, t);
        int n;
        if (has(p, "one_good_knock") && !Places.ready(t)) { Places.ripen(p, t, at); n = Places.breaks(p, t, at.bit(), 1); }
        else n = Places.breaks(p, t, 15, 1);
        if (n == 0) {
            // Nothing old to break: a palm, and not much of one.
            StyleHits.hurt(p, t, (float) damage(p, 3));
            Casts.move(t, StyleHits.level(p).scale(.45).add(0, .18, 0));
            sound(p, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, .8F);
        } else {
            Casts.move(t, StyleHits.level(p).scale(.25 + .08 * n).add(0, .12, 0));
            shake(p, c, 7, .12F + .08F * n, 7);
            sound(p, c, SoundEvents.PLAYER_ATTACK_STRONG, 1, .6F);
        }
        return n;
    }

    static final class Knock extends Casts.Cast {
        private LivingEntity foe;
        Knock(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            if (age == KNOCK_LANDS) {
                Look at = look(p, REACH + .4);
                if (at != null) { foe = at.body(); knock(p, foe, at.place()); }
                else if (Remains.knock(p)) return false;
                else wall();
                if (has(p, "the_whole_lot")) whole();
            }
            if (age == Press.HOLD) {
                if (Press.held(p, Move.GIVE.key)) Casts.start(new Lean(p, foe));
                return false;
            }
            return true;
        }
        private void wall() {
            BlockHitResult on = Handprint.wall(p);
            if (on == null) return;
            List<BlockPos> old = Surfaces.oldNear(p, on.getLocation(), 2.2);
            show(p, Piece.ENT_KNOCK, on.getLocation(), on.getLocation().add(p.getLookAngle()), 1.4, null);
            if (old.isEmpty()) { sound(p, on.getLocation(), SoundEvents.STONE_HIT, 1, .7F); return; }
            Surfaces.crumble(p, on.getLocation(), old, 3, WALL_BACK, Kind.FALL);
            Grey.GREY.home(p, on.getLocation(), 1);
            shake(p, on.getLocation(), 8, .3F, 8);
        }
        /** The Whole Lot: it carries, to everything old within ten blocks. */
        private void whole() {
            Vec3 c = p.position().add(0, 1, 0);
            show(p, Piece.ENT_KNOCK, c, c.add(0, -1, 0), 6, null);
            for (Places.Body b : Places.by(p)) if (b.body != foe && b.body.distanceToSqr(p) < WHOLE_LOT * WHOLE_LOT) Places.breaks(p, b.body, 15, 1);
            List<BlockPos> old = Surfaces.oldNear(p, c, WHOLE_LOT);
            if (!old.isEmpty()) Surfaces.crumble(p, c, old.subList(0, Math.min(90, old.size())), 8, WALL_BACK, Kind.FALL);
        }
    }

    /** Leaning: the push goes through it into whatever it is touching, and breaks that too, one after another. */
    static final class Lean extends Casts.Cast {
        private final List<LivingEntity> line = new ArrayList<>(); private int next;
        Lean(ServerPlayer p, LivingEntity first) { super(p, NewPowers.ENTROPY); if (first != null) line.add(first); flag(p, LEANING, true); }
        @Override protected boolean tick() {
            if (age % 10 == 1) pose(p, ArmPose.ENT_LEAN, 14);
            Vec3 way = StyleHits.level(p);
            if (line.isEmpty()) { Look at = look(p, REACH); if (at != null) line.add(at.body()); }
            if (age % LEAN_STEP == 0 && !line.isEmpty()) {
                LivingEntity from = line.get(Math.min(next, line.size() - 1));
                LivingEntity to = null; double least = 9;
                for (LivingEntity t : StyleHits.foes(p, Casts.centre(from), 2 + from.getBbWidth())) {
                    if (line.contains(t) || !t.getBoundingBox().inflate(.55).intersects(from.getBoundingBox())) continue;
                    double d = t.distanceToSqr(from) - t.position().subtract(from.position()).normalize().dot(way);
                    if (d < least) { least = d; to = t; }
                }
                if (to != null) {
                    line.add(to); next = line.size() - 1;
                    show(p, Piece.ENT_KNOCK, Casts.centre(from), Casts.centre(to), 1, to);
                    if (Places.breaks(p, to, 15, 1) == 0) { StyleHits.hurt(p, to, (float) damage(p, 2)); Places.print(p, to, Place.CHEST, Places.How.QUIET); }
                    sound(p, Casts.centre(to), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .6F);
                } else if (Places.ready(from)) Places.breaks(p, from, 15, 1);
            }
            // Whoever the shoulder meets is part of it now: they go ahead of the bearer, never through.
            boolean against = false;
            for (LivingEntity t : StyleHits.foes(p, p.position(), 2.5)) if (t.getBoundingBox().inflate(.12).intersects(p.getBoundingBox().move(way.scale(.35)))) { against = true; if (!line.contains(t)) line.add(t); }
            for (LivingEntity t : line) if (t.isAlive() && !Casts.boss(t)) { Vec3 v = t.getDeltaMovement(); StyleMotion.push(t, new Vec3(way.x * .15, v.y, way.z * .15)); }
            if (p.onGround() && !line.isEmpty()) StyleMotion.push(p, way.scale(against ? .06 : .09).add(0, -.08, 0));
            return Press.held(p, Move.GIVE.key) && age < LEAN_MOST && OverexertionService.drain(p, .3);
        }
        @Override protected void end() { flag(p, LEANING, false); }
    }

    /** Heels down: old ground caves in under everyone standing on it; ground that isn't old yet goes soft, and in a little. */
    static final class Stomp extends Casts.Cast {
        Stomp(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            if (!p.onGround() && !p.isInWater()) { if (p.getDeltaMovement().y > -1) StyleMotion.push(p, new Vec3(p.getDeltaMovement().x, -1.1, p.getDeltaMovement().z)); return age < STOMP_MOST; }
            Vec3 at = p.position();
            pose(p, ArmPose.ENT_CAVE, 14);
            show(p, Piece.ENT_KNOCK, at.add(0, .1, 0), at, 3, null);
            shake(p, at, 12, .5F, 10);
            sound(p, at, SoundEvents.GRAVEL_FALL, 1.4F, .5F);
            sound(p, at, SoundEvents.MACE_SMASH_GROUND, .7F, .6F);
            boolean any = false;
            Set<BlockPos> under = new LinkedHashSet<>();
            for (LivingEntity t : StyleHits.foes(p, at, 8)) {
                BlockPos on = Surfaces.under(t);
                boolean old = Surfaces.old(level, on, p);
                if (!old && t.distanceTo(p) > 3) continue;
                any = true;
                if (old) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 2; y++) if (y == 0 || x == 0 && z == 0) under.add(on.offset(x, -y, z));
                Places.ripen(p, t, Place.LEGS);
                LivingEntity foe = t;
                after(p, 3, () -> { Places.breaks(p, foe, 15, 1); if (!old) StyleHits.hurt(p, foe, (float) damage(p, 3)); });
            }
            if (!under.isEmpty()) Surfaces.crumble(p, at, under, 4, WALL_BACK, Kind.FALL);
            if (!any) BareHand.powder(p, at);
            return false;
        }
    }

    /** Straight through an old door, wall or guard, without slowing. */
    static final class Through extends Casts.Cast {
        private static final double PACE = .78;
        private final Set<UUID> done = new HashSet<>(); private final Vec3 way = StyleHits.level(p);
        private int opened = -100;
        Through(ServerPlayer p) { super(p, NewPowers.ENTROPY); StyleMotion.dash(p, way.scale(PACE), 0, THROUGH, THROUGH + 2, false, false); StyleMotion.evade(p, 6); }
        @Override protected boolean tick() {
            if (age - opened > 3) {
                // Seen five blocks off, so it is down before they are there. Any door or anything old, however thick the wall is allowed to be at their Level.
                List<BlockPos> hole = Surfaces.hole(p, p.position(), way, 4.6, level(p) >= 14 ? 2 : 1, s -> true);
                boolean goes = !hole.isEmpty();
                for (BlockPos c : hole) goes &= Surfaces.old(level, c, null) || Surfaces.made(level.getBlockState(c));
                if (goes) { opened = age; boolean close = Vec3.atCenterOf(hole.getFirst()).distanceTo(p.getEyePosition()) < 3; Surfaces.crumble(p, p.getEyePosition(), hole, close ? 0 : 1, WALL_BACK, Kind.FALL); Grey.GREY.home(p, Vec3.atCenterOf(hole.getFirst()), 1); shake(p, p.position(), 6, .3F, 6); }
            }
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way.scale(.7)).add(0, 1, 0), 1.7)) if (done.add(t.getUUID())) {
                int n = Places.breaks(p, t, 15, 1);
                if (n == 0) StyleHits.hurt(p, t, (float) damage(p, 2.5));
                Vec3 aside = t.position().subtract(p.position()).multiply(1, 0, 1);
                Vec3 side = StyleHits.right(way).scale(aside.dot(StyleHits.right(way)) < 0 ? -1 : 1);
                Casts.move(t, side.scale(.7).add(way.scale(.3)).add(0, .25, 0));
                show(p, Piece.ENT_KNOCK, Casts.centre(t), Casts.centre(t).add(side), 1, t);
            }
            // Their own client meets the wall a moment before it hears that it's gone, and a dash ends at a wall. Not at this one.
            if (!StyleMotion.dashing(p) && age - opened < 6 && age < THROUGH - 1) StyleMotion.dash(p, way.scale(PACE), 0, THROUGH - age, THROUGH + 2 - age, false, false);
            return age < THROUGH;
        }
    }

    /** Fingers in, and a piece off whole: it is yours for one blow or one throw. */
    private static boolean hook(ServerPlayer p) {
        Look at = look(p, REACH);
        if (at == null) { say(p, "entropy.heroesevolved.nothing_old"); return false; }
        Places.Body b = Places.of(at.body());
        Place place = at.place();
        if (b == null || b.state[place.ordinal()] != Places.OLD) { place = null; if (b != null) for (Place q : Place.ALL) if (b.state[q.ordinal()] == Places.OLD) { place = q; break; } }
        if (place == null) { say(p, "entropy.heroesevolved.nothing_old"); return false; }
        LivingEntity t = at.body(); Place off = place;
        pose(p, ArmPose.ENT_HOOK, 16);
        later(p, HOOK_LANDS, () -> {
            if (!t.isAlive() || t.distanceTo(p) > REACH + 2.5) return;
            var look = t.getItemBySlot(Stuff.slots(off)[0]).copy();
            Stuff stuff = b.stuff[off.ordinal()];
            if (Places.breaks(p, t, off.bit(), .6) == 0) return;
            Spoils.take(p, look, stuff);
            Casts.move(t, p.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(.35).add(0, .1, 0));
            sound(p, Casts.centre(t), SoundEvents.ARMOR_EQUIP_IRON.value(), 1, .5F);
        });
        return true;
    }

    /** A kick to the side of the knee, old or not. */
    private static boolean kick(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null || foe.distanceTo(p) > REACH + 1.5) { Look at = look(p, REACH + .4); foe = at == null ? null : at.body(); }
        if (foe == null) { pose(p, ArmPose.ENT_KNOCK, 12); Casts.start(new Knock(p)); return true; }
        LivingEntity t = foe;
        pose(p, ArmPose.ENT_KICK, 14);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .7F, .8F);
        later(p, KICK_LANDS, () -> {
            if (!t.isAlive() || t.distanceTo(p) > REACH + 2) return;
            Vec3 at = t.position().add(0, t.getBbHeight() * .25, 0);
            show(p, Piece.ENT_KNOCK, at, at.add(StyleHits.right(StyleHits.level(p))), .9, t);
            if (Places.ages(p, t)) { Places.ripen(p, t, Place.LEGS); Places.breaks(p, t, Place.LEGS.bit(), 1); }
            StyleHits.hurt(p, t, (float) damage(p, 2));
            if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.ROOTED, 30);
            sound(p, at, SoundEvents.PLAYER_ATTACK_CRIT, 1, .6F);
        });
        return true;
    }
}
