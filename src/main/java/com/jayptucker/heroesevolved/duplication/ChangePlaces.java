package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** Change Places: nothing moves. They have only changed which one they are in. */
final class ChangePlaces {
    /** With nobody out: how far ahead one of them steps to be changed with. */
    private static final double AHEAD = 7;
    private static final int LONGEST_LOOK = 600, LOSES = 40;

    private ChangePlaces() {}

    static boolean press(ServerPlayer p, Press how) {
        Selves s = Selves.of(p);
        return switch (how) {
            case TAP -> { Casts.start(new Through(p)); yield true; }
            case AIR -> landed(p, s);
            case SPRINT -> { Casts.start(new BothWays(p, s)); yield true; }
            case SNEAK -> { Casts.start(new Shuffle(p)); yield true; }
            case DODGE -> behind(p, s);
        };
    }

    /** The one they mean: whoever is in the middle of the view, or near it, or else simply the nearest. */
    static One meant(ServerPlayer p, Selves s) {
        One o = s.looked(.12);
        if (o == null) o = s.looked(.8);
        return o != null ? o : s.nearest(p.position(), false);
    }

    /** The view shuts like a paper screen, and opens on the other pair of eyes. */
    static void go(ServerPlayer p, Selves s, One o) {
        Told.screen(p);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, .7F, 1.7F);
        after(p, 2, () -> {
            if (!o.here()) return;
            Vec3 was = p.position();
            s.change(o);
            sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, .7F, 1.4F);
            show(p, Piece.DUP_CHANGE, was, p.position(), 1, p, o.body.getId());
            mine(p, ArmPose.DUP_CHANGE, 10);
        });
    }

    /** Let go: they are that one. Held: they look out through its eyes, and are back when they let go. */
    static final class Through extends Casts.Cast {
        private One at;
        Through(ServerPlayer p) { super(p, NewPowers.DUPLICATION); }
        @Override protected boolean tick() {
            Selves s = Selves.of(p);
            boolean down = Press.held(p, Move.CHANGE.key);
            if (at == null) {
                if (!down) {
                    One o = meant(p, s);
                    if (o != null) go(p, s, o); else ahead(p);
                    return false;
                }
                if (age < Press.HOLD) return true;
                at = meant(p, s);
                if (at == null) { ahead(p); return false; }
                flag(p, LOOKING, true);
                Told.look(p, at);
                sound(p, p.position(), SoundEvents.SPYGLASS_USE, .8F, 1);
            }
            if (age % 20 == 8) mine(p, ArmPose.DUP_LOOK, 26);
            return down && at.here() && age < LONGEST_LOOK;
        }
        @Override protected void end() { if (at != null) { flag(p, LOOKING, false); Told.back(p); com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.DUP_LOOK); } }
    }

    /** Nobody out there: one steps out up to seven blocks ahead, they are that one, and the one they were folds in. */
    private static void ahead(ServerPlayer p) {
        Vec3 from = p.position(), to = SpeedService.swept(p, StyleHits.level(p).scale(AHEAD));
        if (to.distanceToSqr(from) < 1) { say(p, "duplication.heroesevolved.no_room"); return; }
        Told.screen(p);
        show(p, Piece.DUP_SPLIT, from, to, 1, p, -1);
        sound(p, from, SoundEvents.BOOK_PAGE_TURN, 1, 1.5F);
        after(p, 2, () -> { Selves.move(p, to, p.getYRot()); show(p, Piece.DUP_HOME, from, to, .6, p, 0); mine(p, ArmPose.DUP_CHANGE, 10); });
    }

    /** They are the one on the ground. The one who was falling folds in, and never lands. */
    private static boolean landed(ServerPlayer p, Selves s) {
        One best = null;
        for (One o : s.ones()) if (o.here() && (best == null || o.at().distanceToSqr(p.position()) < best.at().distanceToSqr(p.position()))) best = o;
        if (best == null) {
            Vec3 down = StepOut.ground(p, p.position()), at = p.position().y - down.y > 24 ? null : s.room(down);
            if (at == null || at.y > p.getY() - .6) { say(p, "duplication.heroesevolved.nobody_down_there"); return false; }
            Vec3 from = p.position();
            Told.screen(p);
            show(p, Piece.DUP_FEET, at, at.add(StyleHits.level(p)), 1, null, 0);
            after(p, 2, () -> { Selves.move(p, at, p.getYRot()); show(p, Piece.DUP_HOME, from, at, 1, p, 0); mine(p, ArmPose.DUP_CHANGE, 10); });
            return true;
        }
        One o = best;
        Told.screen(p);
        after(p, 2, () -> { if (!o.here()) return; s.change(o); s.fold(o); p.resetFallDistance(); mine(p, ArmPose.DUP_CHANGE, 10); });
        return true;
    }

    /** Two ways at once, for three seconds. A second press is which of them they want to have been. */
    static final class BothWays extends Casts.Cast {
        static final int TICKS = 60;
        private final Selves s;
        private final One other;
        private final Vec3 from, mirror;
        private boolean chosen;
        BothWays(ServerPlayer p, Selves s) {
            super(p, NewPowers.DUPLICATION); this.s = s;
            from = p.position(); mirror = StyleHits.level(p).scale(-1);
            One o = s.wont() == null ? s.stepOut(from.add(mirror), Job.WALK, false) : s.nearest(from, true);
            other = o;
            if (o != null) { o.told(Job.WALK, null, o.at()); o.pose(ArmPose.DUP_TWO_WAYS, 16); }
            mine(p, ArmPose.DUP_TWO_WAYS, 16);
            sound(p, from, SoundEvents.BOOK_PAGE_TURN, 1.2F, 1.2F);
            s.lost(p, 20);
        }
        @Override protected boolean tick() {
            if (other == null || !other.here() || chosen) return false;
            // Back to back, whichever way they turn.
            Vec3 went = p.position().subtract(p.xo, p.yo, p.zo).multiply(1, 0, 1);
            double pace = Math.clamp(went.length(), .29, .5);
            other.body.runToward(mirror.scale(pace));
            if (age < TICKS) return true;
            over(false);
            return false;
        }
        /** Whichever they are facing is the one they were. */
        void choose() { over(other != null && other.here() && StyleHits.level(p).dot(other.at().subtract(p.position()).multiply(1, 0, 1).normalize()) > 0); }
        private void over(boolean them) {
            if (chosen) return;
            chosen = true;
            if (other == null || !other.here()) return;
            if (them) { Told.screen(p); s.change(other); }
            s.fold(other);
            mine(p, ArmPose.DUP_CHANGE, 10);
        }
        @Override protected void end() { if (!chosen && other != null && other.here()) other.told(Job.FOLLOW, null, null); }
    }

    /** Let go: they all cross over. Held, with someone at home: they are that one. */
    static final class Shuffle extends Casts.Cast {
        Shuffle(ServerPlayer p) { super(p, NewPowers.DUPLICATION); }
        @Override protected boolean tick() {
            boolean home = Homebody.has(p);
            if (Press.held(p, Move.CHANGE.key) && home) { if (age < StepOut.FOR_GOOD) return true; Homebody.go(p); return false; }
            shuffle(p, Selves.of(p));
            return false;
        }
    }

    /** They all cross over, quick, and every foe loses track of which it was after. */
    static boolean shuffle(ServerPlayer p, Selves s) {
        List<One> with = new ArrayList<>();
        for (One o : s.ones()) if (o.here() && o.job.copies() && o.at().distanceToSqr(p.position()) < NEAR * NEAR) with.add(o);
        mine(p, ArmPose.DUP_SHUFFLE, 14);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.2F, 1.8F);
        Vec3 way = StyleHits.level(p), right = StyleHits.right(way);
        if (with.isEmpty()) {
            // Two of them for a moment, one across the other.
            int side = p.getRandom().nextBoolean() ? 1 : -1;
            guest(p, p.position().add(right.scale(1.5 * side)), p.position().add(right.scale(-1.5 * side)), .2, ArmPose.DUP_SHUFFLE, 12, 0);
            StyleMotion.dash(p, right.scale(.42 * side), 0, 4, 6, false, false);
        } else {
            List<Vec3> places = new ArrayList<>();
            places.add(p.position());
            for (One o : with) places.add(o.at());
            // Round by one, so nobody is left where they were; and then they are in one or another of them.
            for (int i = 0; i < with.size(); i++) { One o = with.get(i); o.pose(ArmPose.DUP_SHUFFLE, 12); o.carry(places.get(i), 7, .25); }
            One into = with.getLast();
            Vec3 there = places.getLast();
            Told.screen(p);
            after(p, 2, () -> { if (into.here() && SpeedService.safe(p, there)) Selves.move(p, there, p.getYRot()); });
            s.crossed = s.now();
        }
        s.lost(p, LOSES);
        StyleMotion.evade(p, 8);
        return true;
    }

    /** They were the other one all along, and they are behind it. */
    private static boolean behind(ServerPlayer p, Selves s) {
        LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 9, 1);
        if (foe == null) { Casts.start(new Through(p)); return true; }
        Vec3 from = p.position(), way = foe.position().subtract(from).multiply(1, 0, 1).normalize(), at = s.room(foe.position().add(way.scale(foe.getBbWidth() * .5 + 1.3)));
        if (at == null) return false;
        Told.screen(p);
        show(p, Piece.DUP_FEET, at, foe.position(), 1, null, 0);
        after(p, 2, () -> {
            show(p, Piece.DUP_HOME, from, at, 1, p, 0);
            Selves.move(p, at, yaw(foe.position().subtract(at)));
            StyleMotion.evade(p, 8);
            mine(p, ArmPose.DUP_CHANGE, 10);
            s.freshUntil = Math.max(s.freshUntil, s.now() + 40);
            s.lost(p, 16);
            sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1, 1.4F);
        });
        return true;
    }
}
