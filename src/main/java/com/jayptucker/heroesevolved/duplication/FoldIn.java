package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** Fold In: everyone comes home, straight through whatever is between. */
final class FoldIn {
    private static final double THROUGH = 5;
    /** The most of what they took that one blow gives back. */
    static final double OWED = 14;
    private static final int SEEN = 200;

    private FoldIn() {}

    static boolean press(ServerPlayer p, Press how) {
        Selves s = Selves.of(p);
        return switch (how) {
            case TAP -> { Casts.start(new Home(p)); yield true; }
            case AIR -> { Casts.start(new Stair(p, s)); yield true; }
            case SPRINT -> push(p, s);
            case SNEAK -> one(p, s);
            case DODGE -> through(p, s);
        };
    }

    static final class Home extends Casts.Cast {
        Home(ServerPlayer p) { super(p, NewPowers.DUPLICATION); mine(p, ArmPose.DUP_HOME, 16); }
        @Override protected boolean tick() {
            Selves s = Selves.of(p);
            if (Press.held(p, Move.FOLD.key)) { if (age < Press.HOLD) return true; other(p, s); return false; }
            if (has(p, "clap") && s.count() > 1 && clap(p, s)) return false;
            all(p, s);
            return false;
        }
    }

    /** Whoever stands on the line from {@code from} to {@code to} is folded through, once. */
    private static int line(ServerPlayer p, Vec3 from, Vec3 to, Set<UUID> hit, double damage) {
        int n = 0;
        for (LivingEntity t : StyleHits.foes(p, from.lerp(to, .5), from.distanceTo(to) * .5 + 2)) {
            if (Selves.off(Casts.centre(t), from.add(0, 1, 0), to.add(0, 1, 0)) > .9 + t.getBbWidth() * .5 || !hit.add(t.getUUID())) continue;
            Casts.hurt(p, t, damage(p, damage));
            Hands.fan(p, t, 1, Math.max(2, Selves.of(p).count()), .9, from);
            Casts.move(t, to.subtract(from).multiply(1, 0, 1).normalize().scale(.45).add(0, .15, 0));
            n++;
        }
        return n;
    }

    /** All of them, and the blows they took with them: the next one they throw gives those back. */
    static void all(ServerPlayer p, Selves s) {
        List<One> ones = s.ones();
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, .9F);
        if (ones.isEmpty()) {
            Vec3 from = p.position().add(StyleHits.level(p).scale(7));
            show(p, Piece.DUP_SPLIT, p.position(), from, 1, p, -1);
            after(p, 6, () -> { show(p, Piece.DUP_HOME, from, p.position(), 1, p, 0); line(p, from, p.position(), new HashSet<>(), THROUGH); });
            return;
        }
        int i = 0;
        for (One o : ones) {
            o.pose(ArmPose.DUP_FOLDING, 8);
            // One after another, so each is seen; one already a long way off is folded where it is.
            after(p, 1 + i++, () -> {
                if (!o.here()) return;
                s.owed = Math.min(OWED, s.owed + o.took * .6);
                if (o.at().distanceToSqr(p.position()) < 40 * 40) line(p, o.at(), p.position(), new HashSet<>(), THROUGH);
                s.fold(o);
            });
        }
    }

    /** The other way: all of them into the one they are looking at. */
    private static void other(ServerPlayer p, Selves s) {
        One to = ChangePlaces.meant(p, s);
        if (to == null) {
            Vec3 from = p.position(), at = SpeedService.swept(p, StyleHits.level(p).scale(9));
            Told.screen(p);
            show(p, Piece.DUP_SPLIT, from, at, 1, p, -1);
            after(p, 2, () -> { Selves.move(p, at, p.getYRot()); show(p, Piece.DUP_HOME, from, at, 1, p, 0); line(p, from, at, new HashSet<>(), THROUGH); });
            return;
        }
        Told.screen(p);
        after(p, 2, () -> { if (!to.here()) return; s.change(to); all(p, s); });
    }

    /** Clap: they fold into each other and not into them, with every foe that was between. */
    private static boolean clap(ServerPlayer p, Selves s) {
        List<One> ones = s.ones();
        Vec3 mid = p.position();
        LivingEntity foe = s.foe != null && s.foe.distanceToSqr(p) < 400 ? s.foe : StyleHits.aimed(p, 16, 1.5);
        if (foe != null) mid = foe.position(); else { for (One o : ones) mid = mid.add(o.at()); mid = mid.scale(1D / (ones.size() + 1)); }
        Vec3 at = mid;
        Set<UUID> hit = new HashSet<>();
        for (One o : ones) { o.pose(ArmPose.DUP_FOLDING, 10); o.carry(at, 5, 0); }
        after(p, 5, () -> {
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 3.4)) if (hit.add(t.getUUID())) {
                StyleHits.hurt(p, t, (float) damage(p, THROUGH * sum(ones.size())));
                Hands.fan(p, t, ones.size(), ones.size(), 1.4, p.position());
                Captives.hold(p, t, Captives.How.HELD, 24);
                Casts.move(t, at.subtract(t.position()).scale(.3));
            }
            sound(p, at, SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, .6F);
            shake(p, at, 12, .4F, 7);
            for (One o : ones) if (o.here()) { s.owed = Math.min(OWED, s.owed + o.took * .6); s.fold(o); }
        });
        return true;
    }

    /** In under their feet, a step each: a stair of themselves. */
    static final class Stair extends Casts.Cast {
        private static final int EACH = 6;
        private final Selves s;
        private final int steps;
        Stair(ServerPlayer p, Selves s) { super(p, NewPowers.DUPLICATION); this.s = s; steps = Math.max(1, s.ones().size()) + 1; }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if ((age - 1) % EACH != 0) return true;
            int k = (age - 1) / EACH;
            if (k >= steps) return false;
            List<One> ones = s.ones();
            Vec3 at = p.position(), way = StyleHits.level(p);
            if (!ones.isEmpty()) { One o = ones.getLast(); show(p, Piece.DUP_HOME, o.at(), at, .6, p, 0); s.fold(o); }
            show(p, Piece.DUP_STAIR, at, at.add(way), 1, p, k);
            guest(p, at.add(0, -.9, 0), at.add(0, -1.1, 0), 0, ArmPose.DUP_BENT, 9, 0);
            mine(p, ArmPose.DUP_STAIR, 8);
            StyleMotion.push(p, way.scale(.34).add(0, .62, 0));
            StyleMotion.cushion(p, 60);
            sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1, 1.1F + .12F * k);
            return true;
        }
    }

    /** From behind, and each of them gives a push. */
    private static boolean push(ServerPlayer p, Selves s) {
        List<One> ones = s.ones();
        int n = Math.max(1, ones.size());
        Vec3 way = StyleHits.level(p);
        mine(p, ArmPose.DUP_PUSHED, 12 + n * 3);
        for (int i = 0; i < n; i++) {
            One o = i < ones.size() ? ones.get(i) : null;
            after(p, 1 + i * 4, () -> {
                Vec3 behind = p.position().subtract(way.scale(1.2));
                if (o != null && o.here()) { show(p, Piece.DUP_HOME, o.at(), behind, .6, p, 0); s.fold(o); }
                guest(p, behind.subtract(way), behind, 0, ArmPose.DUP_SHOVE, 8, 0);
                // Four times a sprint, for as long as there are hands behind them.
                StyleMotion.dash(p, StyleHits.level(p).scale(1.12), p.onGround() ? 0 : .06, 4, 7, true, false);
                sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .9F, 1.5F);
            });
        }
        return true;
    }

    /** Only the one they are looking at, and everything it saw. */
    private static boolean one(ServerPlayer p, Selves s) {
        One o = ChangePlaces.meant(p, s);
        if (o == null) { say(p, "duplication.heroesevolved.nobody_out"); return false; }
        mine(p, ArmPose.DUP_HOME, 14);
        int n = 0;
        for (UUID id : o.saw) if (level(p, id) instanceof LivingEntity t && t.isAlive()) { t.addEffect(new MobEffectInstance(MobEffects.GLOWING, SEEN, 0, false, false, true), p); n++; }
        s.owed = Math.min(OWED, s.owed + o.took * .6);
        s.fold(o);
        if (n > 0) say(p, "duplication.heroesevolved.it_saw");
        return true;
    }
    private static net.minecraft.world.entity.Entity level(ServerPlayer p, UUID id) { return p.serverLevel().getEntity(id); }

    /** In through whoever swung at them. */
    private static boolean through(ServerPlayer p, Selves s) {
        LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 9, 1);
        if (foe == null) { all(p, s); return true; }
        One o = s.nearest(foe.position(), false);
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize(), far = foe.position().add(way.scale(3));
        mine(p, ArmPose.DUP_HOME, 14);
        if (o != null) { show(p, Piece.DUP_HOME, o.at(), far, .5, p, 0); o.put(far); }
        else show(p, Piece.DUP_SPLIT, p.position(), far, 1, p, -1);
        after(p, 5, () -> {
            if (o != null && o.here()) { s.owed = Math.min(OWED, s.owed + o.took * .6); s.fold(o); } else show(p, Piece.DUP_HOME, far, p.position(), 1, p, 0);
            if (!foe.isAlive()) return;
            StyleHits.hurt(p, foe, (float) damage(p, THROUGH * 1.8));
            Hands.fan(p, foe, 1, 2, 1.2, far);
            Casts.hurl(p, foe, p.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(.7).add(0, .3, 0), damage(p, 3));
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .8F);
        });
        return true;
    }
}
