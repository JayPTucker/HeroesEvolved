package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Dead Stop: still in one step from any speed, and the light comes down the road. Held, it holds the light back instead
 * ({@link SlowLight}); in the air it hangs them there; at a sprint it lets them run on and be caught; crouched, they turn
 * and run to meet it; after a dodge the image that was struck comes first.
 */
final class DeadStop {
    private DeadStop() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Run.out(p) == 0) { say(p, "redshift.heroesevolved.no_light"); return false; }
        LivingEntity aimed = has(p, "all_on_one") ? StyleHits.aimed(p, 32, 1.4) : null;
        if (aimed != null && how != Press.SNEAK) { still(p); return Arrival.start(p, Arrival.Kind.ALL, 1, 8, aimed) != null; }
        return switch (how) {
            case AIR -> { hang(p); yield true; }
            case SPRINT -> {
                boolean whole = has(p, "no_brakes");
                pose(p, ArmPose.RS_LEAN, 12);
                // No Brakes: at its whole weight, and the new road has already begun.
                yield Arrival.start(p, Arrival.Kind.RUN, whole ? 1 : .5, whole ? 6 : 10, null) != null;
            }
            case SNEAK -> Casts.start(new Meet(p)) != null;
            case DODGE -> { struck(p); yield true; }
            case TAP -> { Casts.start(new Stop(p)); yield true; }
        };
    }

    /** The body stops first; the dust, the wind and the light all get there after it. */
    static void still(ServerPlayer p) {
        double speed = Run.speed(p);
        Vec3 way = Run.way(p);
        Run.halt(p);
        pose(p, ArmPose.RS_STOP, 18);
        show(p, Piece.RS_STOP, p.position(), p.position().add(way), Math.clamp(.6 + speed * .5, .6, 2), p);
        sound(p, p.position(), RedshiftSounds.STOP, .9F, 1);
    }

    /** From a standing stop: the light sets off a second later, or, with the key still down, is held back. */
    private static final class Stop extends Casts.Cast {
        Stop(ServerPlayer p) { super(p, NewPowers.REDSHIFT); still(p); }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return true;
            if (Press.held(p, Move.STOP.key) && SlowLight.can(p)) { SlowLight.begin(p); return false; }
            Arrival.start(p, Arrival.Kind.STOP, 1, BEHIND - Press.HOLD, null);
            return false;
        }
    }

    private static void hang(ServerPlayer p) {
        still(p);
        pose(p, ArmPose.RS_HANG, 40);
        Arrival.start(p, Arrival.Kind.STOP, 1, 10, null);
        Casts.start(new Hang(p));
    }
    /** Nothing falls until its light says so. */
    private static final class Hang extends Casts.Cast {
        private final Vec3 at;
        Hang(ServerPlayer p) { super(p, NewPowers.REDSHIFT); at = p.position(); PowerCombos.hover(p, true); flag(p, HANGING, true); }
        @Override protected boolean tick() {
            if (age % 4 == 1) PowerCombos.still(p);
            p.resetFallDistance();
            return age < 70 && Arrival.coming(p) > 0 && !p.isShiftKeyDown() && !p.onGround() && p.position().distanceToSqr(at) < 9;
        }
        @Override protected void end() { PowerCombos.hover(p, false); flag(p, HANGING, false); com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 80); }
    }

    /** The image they struck comes first, straight through them; the others follow by the road. */
    private static void struck(ServerPlayer p) {
        Road road = Run.road(p);
        LivingEntity foe = Press.evaded(p);
        still(p);
        Road.Image first = road.images.stream().filter(i -> i.struck).findFirst().orElse(null);
        if (first == null && foe != null) first = road.images.stream().min(java.util.Comparator.comparingDouble(i -> road.at(i.s).distanceToSqr(foe.position()))).orElse(null);
        if (first != null && foe != null && road.at(first.s).distanceToSqr(foe.position()) < 144) {
            road.images.remove(first);
            Arrival.counter(p, road.at(first.s), first.force, foe, 2, 3);
        }
        Arrival.start(p, Arrival.Kind.STOP, 1, BEHIND, null);
    }

    /** Turned round, and back along their own road: they and their light run into each other. */
    private static final class Meet extends Pass {
        private static final double RADIUS = 4.5;
        private final Road road;
        private final int images;
        Meet(ServerPlayer p) {
            super(p);
            images = Run.out(p);
            pose(p, ArmPose.RS_MEET, 20);
            road = Run.take(p);
            Run.halt(p);
            Arrival.start(p, road, Arrival.Kind.MEET, 1, 6, LIGHT, null);
            List<Vec3> back = new ArrayList<>();
            for (double s = road.length() - .8; s > Math.max(road.tail(), road.length() - 14); s -= .8) back.add(road.at(s));
            Paths.Path path = Paths.walk(p, back.isEmpty() ? List.of(p.position().subtract(Run.way(p).scale(1.2))) : back, true, .8);
            if (path.length() < .5) path = Paths.walk(p, List.of(p.position().add(0, .01, 0)), true, .8);
            run(path, 1.3, true);
        }
        @Override protected void went(int t, double a, double b) {
            double lead = -1;
            for (Road.Image i : road.images) lead = Math.max(lead, i.s + go(t - 6, LIGHT));
            if (t > 6 && lead >= road.length() - b - 1.2) flash();
        }
        @Override protected boolean arrived() { flash(); return false; }
        private void flash() {
            if (over()) return;
            for (Arrival a : Casts.all(Arrival.class)) if (a.road == road) a.stop();
            Vec3 at = p.position().add(0, 1, 0);
            show(p, Piece.RS_MEET, at, at.add(Run.way(p)), RADIUS, p, images);
            sound(p, at, RedshiftSounds.HOME, 1.6F, .6F);
            sound(p, at, RedshiftSounds.FRONT, 1, 1.2F);
            shake(p, at, 16, .4F, 8);
            for (LivingEntity t : StyleHits.foes(p, at, RADIUS)) {
                strike(p, t, damage(p, 1.4 + .95 * images), at);
                Casts.move(t, Casts.centre(t).subtract(at).multiply(1, 0, 1).normalize().scale(1.05).add(0, .42, 0));
            }
            pose(p, ArmPose.RS_STOP, 14);
            Run.halt(p);
            stop();
        }
    }
}
