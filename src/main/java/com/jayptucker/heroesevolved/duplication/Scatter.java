package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * Scatter: one of them opens out in a ring, sixteen hand in hand, and that one is spent. Everyone the ring knocks down
 * gives a heart of it back, so a full ring costs nothing and an empty one costs a lot.
 */
final class Scatter {
    private static final double RING_HURTS = 7, ROW_HURTS = 7;
    /** How long it can go on walking at them, getting wider. */
    private static final int WALKS = 60;

    private Scatter() {}

    static boolean press(ServerPlayer p, Press how) {
        Selves s = Selves.of(p);
        return switch (how) {
            case TAP -> walk(p, s);
            case AIR -> { Casts.start(new Net(p)); yield true; }
            case SPRINT -> { Casts.start(new Row(p)); yield true; }
            case SNEAK -> {
                One o = s.stepOut(p.position().add(StyleHits.level(p).scale(1.2)), Job.FOLDED, false);
                if (o == null) { o = s.nearest(p.position(), true); if (o == null) { s.refuse(s.wont() == null ? "no_room" : s.wont()); yield false; } o.told(Job.FOLDED, null, o.at()); }
                o.pose(ArmPose.DUP_FOLDED, 26);
                mine(p, ArmPose.DUP_LEAVE, 14);
                say(p, "duplication.heroesevolved.arms_folded");
                yield true;
            }
            case DODGE -> face(p, s);
        };
    }

    /** Whoever they look at, whoever is nearest, or one that steps out for it. */
    private static One spare(ServerPlayer p, Selves s) {
        One o = s.looked(.35);
        if (o == null) o = s.nearest(p.position(), true);
        if (o == null && !s.ones().isEmpty()) o = s.nearest(p.position(), false);
        return o != null ? o : s.stepOut(p.position().add(StyleHits.level(p).scale(3)), Job.FOLLOW, true);
    }
    private static boolean walk(ServerPlayer p, Selves s) {
        One o = spare(p, s);
        if (o == null) return false;
        Casts.start(new Opens(p, o));
        return true;
    }

    /** Arms out. Still held, it goes on walking at them, and opens when they let go: the longer, the wider. */
    static final class Opens extends Casts.Cast {
        private final One o;
        private boolean walks;
        Opens(ServerPlayer p, One o) { super(p, NewPowers.DUPLICATION); this.o = o; mine(p, ArmPose.DUP_RING, 22); }
        @Override protected boolean tick() {
            if (!o.here()) return false;
            boolean down = Press.held(p, Move.SCATTER.key);
            if (down && age < WALKS + Press.HOLD) {
                if (age == Press.HOLD) { walks = true; LivingEntity foe = StyleHits.aimed(p, 24, 2); o.told(Job.WALK, foe, foe == null ? StepOut.look(p).spot() : foe.position()); }
                if (walks && age % 20 == 8) { o.pose(ArmPose.DUP_WALKING, 26); mine(p, ArmPose.DUP_RING, 26); }
                return true;
            }
            // Footprints in a ring first: that is how wide it will be.
            double wide = RING + (WIDE_RING - RING) * Math.clamp((age - Press.HOLD) / (double) WALKS, 0, 1);
            open(p, o, wide, true);
            return false;
        }
    }

    /** {@code o} opens out, {@code wide} blocks across the half. {@code paid}: its hearts are the price. */
    static void open(ServerPlayer p, One o, double wide, boolean paid) {
        Selves s = Selves.of(p);
        Vec3 at = o.at();
        boolean harmless = has(p, "nobody_hurt");
        double price = 0;
        // A Full House has bodies to spare.
        if (harmless || FullHouse.HOUSE.surging(p) || !paid) s.fold(o); else price = s.spend(o);
        ring(p, at, wide, price, harmless, new HashSet<>());
    }
    static void ring(ServerPlayer p, Vec3 at, double wide, double price, boolean harmless, Set<One> set) {
        show(p, Piece.DUP_RING, at, at.add(StyleHits.level(p)), wide, p, harmless ? 1 : 0);
        sound(p, at, SoundEvents.BOOK_PAGE_TURN, 2, .6F);
        sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .5F);
        shake(p, at, wide + 6, .4F, 7);
        double[] left = {price};
        Set<UUID> hit = new HashSet<>();
        each(p, RING_OPENS + 2, age -> {
            double r = DupGeometry.ring(age, wide);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), r + 1)) {
                if (Math.abs(t.getY() - at.y) > 3 || !hit.add(t.getUUID())) continue;
                Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
                out = out.lengthSqr() < .01 ? StyleHits.level(p) : out.normalize();
                if (!harmless) { Casts.hurt(p, t, damage(p, RING_HURTS)); Captives.hold(p, t, Captives.How.ROOTED, 16); }
                Casts.hurl(p, t, out.scale(harmless ? 1.7 : .85).add(0, harmless ? .5 : .34, 0), harmless ? 0 : damage(p, 3));
                Hands.fan(p, t, 1, 2, .8, at);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, 1);
                // Each one it knocks down gives a heart of it back.
                if (left[0] > 0) { float back = (float) Math.min(2, left[0]); left[0] -= back; p.heal(back); show(p, Piece.DUP_HEARTS, Casts.centre(t), Casts.centre(p), 1, p, 1); }
                if (has(p, "knock_on")) knocks(p, t, set);
            }
            if (harmless) for (LivingEntity f : Casts.friends(p, at, r + 1, true)) if (hit.add(f.getUUID())) {
                Vec3 out = f.position().subtract(at).multiply(1, 0, 1);
                Vec3 v = (out.lengthSqr() < .01 ? StyleHits.level(p) : out.normalize()).scale(1.15).add(0, .5, 0);
                StyleMotion.push(f, v);
                if (f instanceof ServerPlayer friend) StyleMotion.cushion(friend, 80); else f.resetFallDistance();
            }
        });
    }
    /** Knock-On: whoever is thrown into another of them sets that one off too, and only the first was spent. */
    private static void knocks(ServerPlayer p, LivingEntity t, Set<One> set) {
        each(p, 16, age -> {
            if (!t.isAlive() || age < 2) return;
            for (One o : Selves.of(p).ones()) if (o.here() && !set.contains(o) && o.at().distanceToSqr(t.position()) < Math.pow(1.2 + t.getBbWidth() * .5, 2)) { set.add(o); ring(p, o.at(), RING * .8, 0, false, set); }
        });
    }

    /** One with its arms folded: it opens when a foe touches it. */
    static void waits(One o) {
        for (LivingEntity t : StyleHits.foes(o.p, o.at().add(0, 1, 0), 2.2)) if (Feet.near(o.p, o.at(), 1.3 + t.getBbWidth() * .5) != null) { open(o.p, o, RING, true); return; }
    }

    /** Open in their face, whoever has just swung. */
    private static boolean face(ServerPlayer p, Selves s) {
        LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 9, 1);
        One o = spare(p, s);
        if (o == null) return false;
        if (foe != null) { Vec3 at = s.room(foe.position().add(p.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(foe.getBbWidth() * .5 + .7))); if (at != null) { show(p, Piece.DUP_HOME, o.at(), at, .5, p, 0); o.put(at); } }
        mine(p, ArmPose.DUP_RING, 18);
        after(p, 3, () -> { if (o.here()) open(p, o, RING * .8, true); });
        return true;
    }

    /** Opened flat underneath them: a net of joined hands that catches them and any friend. */
    static final class Net extends Casts.Cast {
        private final Vec3 at;
        /** How often each has come down on it: thrown up once, let down gently, then stood on their feet. */
        private final java.util.Map<UUID, Integer> caught = new java.util.HashMap<>();
        Net(ServerPlayer p) {
            super(p, NewPowers.DUPLICATION);
            Vec3 down = StepOut.ground(p, p.position());
            double fall = p.getY() - down.y;
            // Near enough to the ground to be stood on it, and far enough under them to open.
            at = fall > 14 ? p.position().add(p.getDeltaMovement().multiply(4, 0, 4)).add(0, -7, 0) : down.add(0, Math.min(1.1, fall * .4), 0);
            mine(p, ArmPose.DUP_NET, 16);
            show(p, Piece.DUP_NET, at, at.add(StyleHits.level(p)), NET, p, 0);
            sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1.6F, .8F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (LivingEntity f : Casts.friends(p, at, NET + 3, true)) {
                if (f.position().subtract(at).horizontalDistance() > NET + .4 || f.getDeltaMovement().y > -.08) continue;
                double over = f.getY() - at.y, next = over + f.getDeltaMovement().y * 1.6;
                if (over < -1 || next > .5) continue;
                int times = caught.merge(f.getUUID(), 1, Integer::sum);
                double fell = Math.min(1, f.fallDistance / 14);
                f.resetFallDistance();
                if (times > 2) continue;
                StyleMotion.push(f, new Vec3(f.getDeltaMovement().x * .6, times == 1 ? .32 + .45 * fell : .24, f.getDeltaMovement().z * .6));
                if (f instanceof ServerPlayer friend) StyleMotion.cushion(friend, 60);
                show(p, Piece.DUP_FAN, at.add(0, .1, 0), at.add(0, 1.1, 0), 1.2, null, fan(1, 1, 3));
                sound(p, at, SoundEvents.WOOL_FALL, 1.4F, 1.2F);
            }
            return age < NET_LASTS;
        }
    }

    /** Five in a row, hand in hand, straight on ahead; and shut. */
    static final class Row extends Casts.Cast {
        private final Vec3 from = p.position(), way = StyleHits.level(p), right = StyleHits.right(way);
        private final Set<UUID> hit = new HashSet<>();
        Row(ServerPlayer p) {
            super(p, NewPowers.DUPLICATION);
            mine(p, ArmPose.DUP_LET_GO, 14);
            show(p, Piece.DUP_ROW, from, from.add(way.scale(ROW_FAR)), 1, p, 0);
            sound(p, from, SoundEvents.BOOK_PAGE_TURN, 1.6F, .9F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            double far = row(age), half = LINK * (ROW_COUNT - 1) * .5 + .6;
            Vec3 at = from.add(way.scale(far));
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), half + 1.5)) {
                Vec3 to = t.position().subtract(at);
                if (Math.abs(to.dot(way)) > 1.1 + t.getBbWidth() * .5 || Math.abs(to.dot(right)) > half + t.getBbWidth() * .5 || Math.abs(to.y) > 3) continue;
                if (hit.add(t.getUUID())) { Casts.hurt(p, t, damage(p, ROW_HURTS)); Hands.fan(p, t, 1, 2, .8, at); sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, 1); }
                Casts.move(t, way.scale(.95).add(0, .08, 0));
            }
            if (age % 4 == 1) sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.4F);
            return age < ROW_RUNS;
        }
    }
}
