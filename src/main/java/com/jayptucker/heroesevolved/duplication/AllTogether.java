package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** All Together: one blow, from everyone at once, each from their own side of it. */
final class AllTogether {
    /** What the plain blow is worth from one of them. */
    static final double BLOW = 7;
    private static final double REACH = 6, CALL = 14;

    private AllTogether() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> { Casts.start(new Blow(p, StyleHits.aimed(p, REACH, .9))); yield true; }
            case AIR -> { Casts.start(new Heels(p, StyleHits.aimed(p, 14, 1.4))); yield true; }
            case SPRINT -> { Casts.start(new Line(p)); yield true; }
            case SNEAK -> low(p);
            case DODGE -> meet(p);
        };
    }

    /** Everyone within call, near enough to be in it. */
    static List<One> call(ServerPlayer p, Vec3 at) {
        List<One> out = new ArrayList<>();
        for (One o : Selves.of(p).ones()) if (o.job.copies() && o.open() && o.here() && o.at().distanceToSqr(at) < CALL * CALL) out.add(o);
        return out;
    }

    /**
     * Footprints first, on every side of it but theirs; then they are standing in them; and on one count, everyone. With
     * nobody out, one of them steps out for it. Still held by then, they pile in and pick it up instead.
     */
    static final class Blow extends Casts.Cast {
        private final LivingEntity foe;
        private final List<One> with;
        private final int guests;
        private boolean held = true;
        Blow(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.DUPLICATION);
            this.foe = foe;
            with = foe == null ? call(p, p.position()) : call(p, foe.position());
            guests = with.isEmpty() ? 1 : 0;
            Selves s = Selves.of(p);
            int n = 1 + with.size() + guests;
            mine(p, ArmPose.DUP_TOGETHER, STRIKE + 8);
            sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 1.2F);
            if (foe == null) {
                Vec3 way = StyleHits.level(p);
                for (One o : with) { o.body.face(p.getYRot()); after(p, 2, () -> o.pose(ArmPose.DUP_TOGETHER, STRIKE + 8)); }
                if (guests > 0) guest(p, p.position(), p.position().add(StyleHits.right(way).scale(LINK)), 0, ArmPose.DUP_TOGETHER, STRIKE + 8, 0);
                return;
            }
            s.foe = foe; s.foeAt = s.now();
            double far = foe.getBbWidth() * .5 + 1.2;
            int k = 0;
            for (One o : with) {
                Vec3 at = round(foe.position(), p.position(), ++k, n, far);
                show(p, Piece.DUP_FEET, at, foe.position(), 1, null, k);
                o.carry(at, 7, o.at().distanceTo(at) > 5 ? .5 : 0);
                after(p, 7, () -> { o.face(foe.position()); o.pose(ArmPose.DUP_TOGETHER_LATE, 10); });
            }
            if (guests > 0) {
                Vec3 at = round(foe.position(), p.position(), 1, 2, far);
                show(p, Piece.DUP_FEET, at, foe.position(), 1, null, 1);
                guest(p, p.position(), at, 1.1, ArmPose.DUP_TOGETHER, STRIKE + 9, 0);
            }
            // They step in as well, if it is a step.
            double gap = foe.position().subtract(p.position()).horizontalDistance() - foe.getBbWidth() * .5;
            if (gap > 2 && p.onGround()) StyleMotion.dash(p, StyleHits.level(p).scale(Math.min(.55, (gap - 1.6) / 6)), 0, 4, 7, false, false);
        }
        @Override protected boolean tick() {
            held &= Press.held(p, Move.ALL.key);
            if (age == Press.HOLD + 1 && held && foe != null && foe.isAlive() && foe.distanceToSqr(p) < 36) { Casts.start(new Lift(p, foe, with)); return false; }
            if (age < STRIKE) return true;
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .8F);
            if (foe == null || !foe.isAlive() || foe.distanceToSqr(p) > 49) return false;
            if (has(p, "one_by_one")) { Casts.start(new Wave(p, foe, 1 + with.size() + guests)); return false; }
            if (has(p, "heave") && !Casts.boss(foe)) { Casts.start(new Heave(p, foe, guests)); return false; }
            boolean beat = HiddenSelves.beat(p);
            int n = Hands.land(p, foe, BLOW * (beat ? 1.5 : 1), guests + (beat ? 4 : 0), beat ? 1.7 : 1.2);
            sound(p, foe.position(), n > 2 ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, .8F);
            sound(p, foe.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, .7F);
            shake(p, foe.position(), 8, .1F + .06F * Math.min(6, n), 5);
            Captives.hold(p, foe, Captives.How.HELD, 8);
            return false;
        }
    }

    /** One by One: round and round, and it can't get a blow in for as long as that lasts. */
    static final class Wave extends Casts.Cast {
        private final LivingEntity foe; private final int n;
        Wave(ServerPlayer p, LivingEntity foe, int n) { super(p, NewPowers.DUPLICATION); this.foe = foe; this.n = n; }
        private int blows() { return n * 3; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.distanceToSqr(p) > 100) return false;
            if (age % 4 != 1) return true;
            int k = (age - 1) / 4;
            if (k >= blows()) return false;
            Captives.hold(p, foe, Captives.How.HELD, 10);
            List<One> with = call(p, foe.position());
            int who = k % n;
            ArmPose blow = k % 2 == 0 ? ArmPose.DUP_JAB : ArmPose.DUP_HOOK;
            Vec3 from = p.position();
            if (who == 0) mine(p, blow, 8);
            else if (who - 1 < with.size()) { One o = with.get(who - 1); o.face(foe.position()); o.pose(blow, 8); from = o.at(); }
            else { from = round(foe.position(), p.position(), who, n, foe.getBbWidth() * .5 + 1.1); guest(p, from.add(from.subtract(foe.position()).normalize().scale(.6)), from, 0, blow, 9, 0); }
            Casts.hurt(p, foe, damage(p, BLOW * .45));
            Hands.fan(p, foe, k + 1, blows(), 1.05, from);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_STRONG, .9F, .8F + .04F * k);
            if (k == blows() - 1) FullHouse.HOUSE.gather(p, .085);
            return true;
        }
    }

    /** Heave: twenty blocks up. They are all standing under it when it comes down. */
    static final class Heave extends Casts.Cast {
        private final LivingEntity foe; private final int guests; private final double from;
        private boolean falling;
        Heave(ServerPlayer p, LivingEntity foe, int guests) {
            super(p, NewPowers.DUPLICATION); this.foe = foe; this.guests = guests; from = foe.getY();
            Hands.land(p, foe, BLOW * .5, guests, 1);
            StyleMotion.push(foe, new Vec3(0, 1.9, 0));
            pose(p, ArmPose.DUP_HEAVE, 16);
            show(p, Piece.DUP_FAN, foe.position().add(0, .2, 0), foe.position().add(0, 1.2, 0), 1.3, null, fan(1, 1, 3));
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4F, .5F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || age > 100) return false;
            foe.resetFallDistance();
            falling |= age > 5 && foe.getDeltaMovement().y < 0;
            // (Looked for from where it was lifted: from the top of its flight the ground is further than {@code ground} looks.)
            Vec3 under = StepOut.ground(p, new Vec3(foe.getX(), Math.min(foe.getY(), from + 2), foe.getZ()));
            if (age % 10 == 5) { int k = 0; List<One> with = call(p, under); for (One o : with) o.carry(round(under, p.position(), k++, with.size(), 1.2), 8, 0); show(p, Piece.DUP_FEET, under, p.position(), 1.2, null, 0); }
            if (!falling || !foe.onGround() && foe.getY() - under.y > 2.6) return true;
            pose(p, ArmPose.DUP_TOGETHER_LATE, 10);
            Hands.land(p, foe, BLOW * 1.35, guests, 1.5);
            Casts.move(foe, StyleHits.level(p).scale(.9).add(0, .35, 0));
            shake(p, foe.position(), 12, .5F, 8);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, .6F);
            return false;
        }
    }

    /** Up over their heads, off its feet, for as long as they can hold on; and then thrown. */
    static final class Lift extends Casts.Cast {
        private final LivingEntity foe; private final List<One> with; private final boolean boss;
        Lift(ServerPlayer p, LivingEntity foe, List<One> with) {
            super(p, NewPowers.DUPLICATION); this.foe = foe; this.with = with; boss = Casts.boss(foe);
            flag(p, LIFTING, true);
            sound(p, foe.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.4F, .6F);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level || foe.distanceToSqr(p) > 64) return false;
            Vec3 way = StyleHits.level(p), at = p.position().add(way.scale(.75));
            if (age % 10 == 1) { mine(p, ArmPose.DUP_LIFT, 16); for (One o : with) if (o.here()) o.pose(ArmPose.DUP_LIFT, 16); if (with.isEmpty()) guest(p, at.add(way.scale(.8)), at.add(way.scale(.8)), 0, ArmPose.DUP_LIFT, 11, 0); }
            int k = 0;
            for (One o : with) if (o.here() && !o.carried() && o.job.copies()) { o.walk(round(at, p.position(), ++k, with.size() + 1, .8), .4, .15); o.face(at); }
            if (boss) { if (age % 20 == 1) Captives.hold(p, foe, Captives.How.HELD, 24); }
            else { Captives.Captive held = Captives.hold(p, foe, Captives.How.HUNG, 6); if (held != null) held.at = at.add(0, HELD_UP - .2, 0); }
            if (age % 20 == 10) Casts.hurt(p, foe, damage(p, 1.5));
            if (Press.held(p, Move.ALL.key) && age < 70) return true;
            pose(p, ArmPose.DUP_THROW, 14);
            Captives.free(foe);
            Hands.land(p, foe, BLOW * .7, with.isEmpty() ? 1 : 0, 1.1);
            Vec3 aim = p.getLookAngle();
            if (!boss) Casts.hurl(p, foe, new Vec3(aim.x, Math.max(.1, aim.y + .18), aim.z).normalize().scale(1.35 + .12 * Math.min(5, with.size())), damage(p, 5 + with.size()));
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .5F);
            return false;
        }
        @Override protected void end() { flag(p, LIFTING, false); if (foe.isAlive()) Captives.free(foe, p); }
    }

    /** One of them throws the other down on it, heels first. */
    static final class Heels extends Casts.Cast {
        private final LivingEntity foe;
        Heels(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.DUPLICATION); this.foe = foe;
            Vec3 at = p.position();
            guest(p, at.add(0, 1.2, 0), at.add(0, 1.1, 0), 0, ArmPose.DUP_THROW, 12, 0);
            mine(p, ArmPose.DUP_HEELS, 24);
            sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.4F);
        }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age < 4) { StyleMotion.push(p, new Vec3(0, .12, 0)); return true; }
            Vec3 to = foe != null && foe.isAlive() ? foe.position().add(0, foe.getBbHeight() * .7, 0).subtract(p.position()) : p.getLookAngle().scale(4).add(0, -2.4, 0);
            Vec3 v = to.normalize().scale(1.35);
            if (v.y > -.5) v = new Vec3(v.x, -.5, v.z);
            boolean there = foe != null && to.length() < 1.9 || p.onGround() || p.verticalCollisionBelow;
            if (!there && age < 34) { StyleMotion.push(p, v); return true; }
            land();
            return false;
        }
        private void land() {
            Vec3 at = p.position();
            int bodies = call(p, at).size();
            for (LivingEntity t : StyleHits.foes(p, at, 2.6)) {
                if (t == foe) Hands.land(p, t, BLOW * 1.15, 1, 1.4); else { Casts.hurt(p, t, damage(p, BLOW * .6)); }
                Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.5).add(0, .28, 0));
            }
            show(p, Piece.DUP_FAN, at.add(0, .08, 0), at.add(0, 1.08, 0), 1.7, null, fan(1, 1, 3));
            StyleMotion.push(p, new Vec3(0, .32, 0));
            StyleMotion.cushion(p, 40);
            shake(p, at, 10, .35F + .05F * bodies, 7);
            sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4F, .6F);
        }
        @Override protected void end() { StyleMotion.cushion(p, 60); }
    }

    /** Shoulder to shoulder, and whatever is in front goes with them: a block wider for each of them. */
    static final class Line extends Casts.Cast {
        private static final int TICKS = 11;
        private final Vec3 way = StyleHits.level(p), right = StyleHits.right(way);
        private final List<One> with = call(p, p.position());
        private final Set<UUID> hit = new HashSet<>();
        private final int n = 1 + Math.max(1, with.size());
        Line(ServerPlayer p) {
            super(p, NewPowers.DUPLICATION);
            pose(p, ArmPose.DUP_LINE, TICKS + 6);
            if (with.isEmpty()) guest(p, p.position().add(right.scale(LINK * .8)), p.position().add(right.scale(LINK * .8)).add(way.scale(7)), 0, ArmPose.DUP_LINE, TICKS + 3, 0);
            StyleMotion.dash(p, way.scale(.68), 0, TICKS - 2, TICKS, false, false);
            show(p, Piece.DUP_SWATH, p.position(), p.position().add(way.scale(7)), (n + 1) * .55, p, n);
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .6F);
        }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            int k = 0;
            for (One o : with) if (o.here()) {
                double side = (k % 2 == 0 ? 1 : -1) * (k / 2 + 1) * LINK * .8;
                k++;
                Vec3 to = at.add(right.scale(side)).add(way.scale(.4)).subtract(o.at());
                o.body.runToward(to.lengthSqr() > 1 ? to.normalize() : to);
                o.body.face(yaw(way));
            }
            double half = (n + 1) * .55;
            for (LivingEntity t : StyleHits.foes(p, at.add(way).add(0, 1, 0), half + 2)) {
                Vec3 to = t.position().subtract(at);
                double ahead = to.dot(way), side = Math.abs(to.dot(right));
                if (ahead < -.6 || ahead > 2.2 + t.getBbWidth() * .5 || side > half + t.getBbWidth() * .5) continue;
                if (hit.add(t.getUUID())) { Hands.land(p, t, BLOW * .75, with.isEmpty() ? 1 : 0, .9); sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .9F); }
                Casts.move(t, way.scale(.85).add(0, .1, 0));
            }
            return age < TICKS;
        }
    }

    /** Everyone low, and it is off its feet. */
    private static boolean low(ServerPlayer p) {
        List<One> with = call(p, p.position());
        int n = 1 + Math.max(1, with.size());
        double wide = 3 + .45 * n;
        mine(p, ArmPose.DUP_SWEEP, 14);
        for (One o : with) after(p, 2, () -> o.pose(ArmPose.DUP_SWEEP, 14));
        if (with.isEmpty()) guest(p, p.position(), p.position().add(StyleHits.level(p).scale(1.4)), 0, ArmPose.DUP_SWEEP, 14, 0);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
        after(p, 6, () -> {
            show(p, Piece.DUP_FAN, p.position().add(0, .16, 0), p.position().add(0, 1.16, 0), wide * .8, null, fan(n, n, 3));
            for (LivingEntity t : StyleHits.foes(p, p.position(), wide)) {
                if (t.getY() - p.getY() > 1.4) continue;
                Hands.land(p, t, BLOW * .6, with.isEmpty() ? 1 : 0, .8);
                Casts.move(t, new Vec3(0, .36, 0));
                Captives.hold(p, t, Captives.How.HELD, 26);
            }
        });
        return true;
    }

    /** The two halves of them come back together, with it in between. */
    private static boolean meet(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 7, 1);
        if (foe == null || foe.distanceTo(p) > 9) { Casts.start(new Blow(p, null)); return true; }
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize(), far = foe.position().add(way.scale(foe.getBbWidth() * .5 + 2.4));
        mine(p, ArmPose.DUP_MEET, 14);
        guest(p, far.add(way), foe.position().add(way.scale(foe.getBbWidth() * .5 + .5)), 0, ArmPose.DUP_MEET, 14, 0);
        StyleMotion.dash(p, way.scale(Math.clamp((foe.distanceTo(p) - foe.getBbWidth() * .5 - .5) / 5, 0, .9)), 0, 5, 7, false, false);
        StyleMotion.evade(p, 8);
        after(p, 6, () -> {
            if (!foe.isAlive()) return;
            Hands.land(p, foe, BLOW * 1.2, 1, 1.4);
            Captives.hold(p, foe, Captives.How.HELD, 20);
            show(p, Piece.DUP_HOME, Casts.centre(foe).subtract(0, 1, 0).add(way.scale(.6)), p.position(), .6, p, 0);
            shake(p, foe.position(), 8, .35F, 6);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.3F, .7F);
        });
        return true;
    }
}
