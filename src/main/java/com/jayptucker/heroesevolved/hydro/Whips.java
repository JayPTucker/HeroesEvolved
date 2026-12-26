package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Water Whip. It cracks from the water, not from the hand, at whatever they look at, and that is where the water lies now. Held,
 * it takes hold and hauls them back to where it was. Lying it down flat for somebody to step in is the same key, sneaking.
 */
final class Whips {
    static final double REACH = 10, DRY_REACH = 6, ROUND = 5, LAY = 18, FORKS = 6;
    /** Every foe between here and there the drag brings with it ends within this of where the water was. */
    static final int DRAG = 16;

    private Whips() {}

    static boolean press(ServerPlayer p, Press how) {
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        return switch (how) {
            case SNEAK -> lay(p, b);
            case SPRINT -> { Casts.start(new Round(p, b, ROUND, 4)); yield true; }
            case AIR -> over(p, b);
            case DODGE -> crack(p, b, HydroMoves.attacker(p, HydroGeometry.LEASH), true);
            default -> crack(p, b, HydroMoves.aimed(p), false);
        };
    }

    static double reach(ServerPlayer p) { return Waters.size(p) == HydroGeometry.DOG ? DRY_REACH : REACH; }

    /** From the water to the foe, or as far toward where they look as it goes. */
    private static boolean crack(ServerPlayer p, Waters.Body b, LivingEntity foe, boolean behind) {
        double reach = reach(p);
        Vec3 look = p.getEyePosition().add(p.getLookAngle().scale(HydroGeometry.LEASH));
        Vec3 mark = foe != null ? Casts.centre(foe) : p.serverLevel().clip(new ClipContext(p.getEyePosition(), look, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        Vec3 from = Waters.from(b, mark);
        // After a dodge it is behind whoever swung, wherever it was a moment ago.
        if (behind && foe != null) {
            Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1);
            Vec3 back = HydroGeometry.ground(p.serverLevel(), foe.position().add((out.lengthSqr() < 1e-4 ? HydroMoves.level(p) : out.normalize()).scale(2.6)), 2, 4);
            if (back != null) from = back.add(0, .3, 0);
        }
        Vec3 way = mark.subtract(from);
        if (foe != null && (way.length() > reach + foe.getBbWidth() || !HydroService.exposed(p, from, mark))) foe = null;
        Vec3 end = mark;
        if (foe == null) {
            Vec3 far = way.length() > reach ? from.add(way.normalize().scale(reach)) : mark;
            var hit = p.serverLevel().clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            end = hit.getLocation();
            if (hit.getType() == HitResult.Type.BLOCK) end = end.subtract(way.normalize().scale(.25));
        }
        HydroMoves.pose(p, ArmPose.WATER_WHIP, 11);
        HydroMoves.sound(p, from, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .55F, 1.5F);
        HydroMoves.sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .7F, 1.35F);
        Casts.start(new Crack(p, b, from, end, foe, behind));
        return true;
    }

    static final class Crack extends HydroMoves.Flow {
        private final Vec3 from, home; private final boolean carried, behind; private Vec3 end; private LivingEntity foe; private boolean dragging;
        Crack(ServerPlayer p, Waters.Body b, Vec3 from, Vec3 end, LivingEntity foe, boolean behind) {
            super(p, b);
            this.from = from; this.end = end; this.foe = foe; this.behind = behind;
            carried = !b.away(); home = b.away() ? b.at : p.position();
            HydroMoves.show(p, Piece.HYDRO_CRACK, from, end, HydroMoves.look(p, HydroMoves.wide(p) * (foe != null ? 1 : .8)), carried ? p : null);
            Waters.set(b, Waters.Shape.HELD, from, end, 0, List.of());
        }
        @Override protected boolean tick() {
            if (age < HydroGeometry.WHIP_FLIGHT) return true;
            if (age == HydroGeometry.WHIP_FLIGHT) {
                b.at = end;
                if (foe == null || !foe.isAlive()) { HydroService.douse(p, end, 1); Doors.under(p, from, end); Fishing.skips(p, b, from, end); return false; }
                strike(p, foe, behind ? 6.5 : 5, from);
                fork();
                HydroMoves.sound(p, end, SoundEvents.TRIDENT_HIT, .8F, 1.3F);
                if (HydroMoves.has(p, "hydro_knot")) Undertows.knot(p, foe, end);
            }
            if (!foe.isAlive()) return false;
            if (age < Press.HOLD) return true;
            if (age == Press.HOLD) {
                if (!Press.held(p, HydroMoves.Move.WHIP.key)) {
                    // Cracked, they rock back a step from where it came from.
                    Vec3 on = foe.position().subtract(from).multiply(1, 0, 1);
                    Casts.move(foe, (on.lengthSqr() < 1e-4 ? HydroMoves.level(p) : on.normalize()).scale(.42).add(0, .18, 0));
                    return false;
                }
                dragging = true;
                HydroMoves.pose(p, ArmPose.WATER_GATHER, DRAG + 4);
                HydroMoves.show(p, Piece.HYDRO_HAUL, home.add(0, .4, 0), Casts.centre(foe), HydroMoves.look(p, 1), foe);
                HydroMoves.sound(p, end, SoundEvents.FISHING_BOBBER_RETRIEVE, 1, .6F);
            }
            // It has hold of them, and it is going back to where it was.
            Vec3 to = carried ? p.position().add(HydroMoves.level(p).scale(1.6)) : home, way = to.subtract(foe.position());
            b.at = foe.position();
            if (way.horizontalDistance() < 1.3 || age > Press.HOLD + DRAG || Casts.boss(foe)) { if (!Casts.boss(foe)) Casts.move(foe, Vec3.ZERO); return false; }
            Casts.move(foe, way.multiply(1, 0, 1).normalize().scale(Math.min(1.1, .3 + way.horizontalDistance() * .14)).add(0, way.y > .5 ? .4 : .06, 0));
            return true;
        }
        private void fork() {
            if (!HydroMoves.has(p, "hydro_fork")) return;
            Vec3 at = end;
            for (LivingEntity t : StyleHits.foes(p, end, FORKS).stream().filter(t -> t != foe && HydroService.exposed(p, at, Casts.centre(t))).sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).limit(2).toList()) {
                HydroMoves.show(p, Piece.HYDRO_CRACK, end, Casts.centre(t), HydroMoves.look(p, .6), null);
                HydroMoves.after(p, 3, () -> { if (t.isAlive()) strike(p, t, 3, at); });
            }
        }
        @Override void settle() {
            if (!dragging) { Waters.lie(b, foe != null && foe.isAlive() ? foe.position() : end); return; }
            if (carried) Waters.home(b); else Waters.lie(b, home);
        }
    }

    /** One crack of it. */
    static void strike(ServerPlayer p, LivingEntity t, double base, Vec3 from) { HydroService.hit(p, t, HydroMoves.damage(p, base)); }

    /** It lies down flat where they look, and waits for a foot. */
    private static boolean lay(ServerPlayer p, Waters.Body b) {
        Vec3 spot = HydroMoves.ground(p, LAY);
        HydroMoves.pose(p, ArmPose.WATER_LAY, 14);
        HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), spot, HydroMoves.look(p, .7), b.away() ? null : p);
        HydroMoves.sound(p, spot, SoundEvents.PLAYER_SPLASH, .6F, .7F);
        Casts.start(new HydroMoves.Flow(p, b) {
            { Waters.set(b, Waters.Shape.HELD, Waters.from(b), spot, 0, List.of()); }
            @Override protected boolean tick() { return age < 5; }
            @Override void settle() {
                Vec3 floor = HydroGeometry.ground(level, spot.add(0, .3, 0), 2, 24);
                Vec3 at = floor != null ? floor : spot;
                Waters.set(b, Waters.Shape.LYING, at, at, 1, List.of());
                b.trap = true;
            }
        });
        return true;
    }

    /** All the way round them, wide and low, and in at the waist. */
    static final class Round extends HydroMoves.Flow {
        static final int TURN = 9;
        private final Set<UUID> hit = new HashSet<>(); private final double reach, blow; private final Vec3 at;
        Round(ServerPlayer p, Waters.Body b, double wide, double blow) {
            super(p, b);
            at = Waters.from(b); this.blow = blow; reach = wide * Math.max(.8, HydroMoves.wide(p));
            if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, at, HydroGeometry.waist(p, 1), HydroMoves.look(p, 1), null);
            HydroMoves.pose(p, ArmPose.WATER_WHEEL, 14);
            HydroMoves.show(p, Piece.HYDRO_ROUND, p.position(), p.position().add(HydroMoves.level(p)), HydroMoves.look(p, reach), p);
            HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
            HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .8F, 1);
            Waters.set(b, Waters.Shape.HELD, at, at, 0, List.of());
        }
        @Override protected boolean tick() {
            b.at = p.position();
            // It comes round from the right: whoever it has reached by now.
            Vec3 ahead = HydroMoves.level(p), right = StyleHits.right(ahead);
            double swept = Math.PI * 2 * age / TURN;
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .7, 0), reach)) {
                Vec3 to = t.position().subtract(p.position());
                if (Math.abs(to.y) > 2 || hit.contains(t.getUUID())) continue;
                double angle = Math.atan2(to.dot(ahead), to.dot(right));
                if ((angle < 0 ? angle + Math.PI * 2 : angle) > swept || !HydroService.exposed(p, HydroGeometry.waist(p, 1), Casts.centre(t))) continue;
                hit.add(t.getUUID());
                strike(p, t, blow, p.position());
                StyleHits.away(t, p.position(), ahead, Casts.boss(t) ? 0 : .7, Casts.boss(t) ? 0 : .3);
            }
            return age < TURN;
        }
        @Override void settle() { Waters.home(b); }
    }

    /** It loops round them and flings them over to where it is; from the waist, to where they look. */
    private static boolean over(ServerPlayer p, Waters.Body b) {
        boolean away = b.away();
        Vec3 to = away ? b.at : HydroMoves.ground(p, reach(p) + 2);
        fling(p, to);
        HydroMoves.pose(p, ArmPose.WATER_FLUNG, 18);
        HydroMoves.show(p, Piece.HYDRO_CRACK, to.add(0, .4, 0), HydroGeometry.waist(p, 1), HydroMoves.look(p, .8), p);
        HydroMoves.sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .8F, 1.3F);
        Casts.start(new HydroMoves.Flow(p, b) {
            { if (!away) Waters.set(b, Waters.Shape.HELD, HydroGeometry.waist(p, 1), to, 0, List.of()); }
            @Override protected boolean tick() { b.at = to; return age < 6; }
            @Override void settle() { Waters.lie(b, to); }
        });
        return true;
    }
    /** Thrown in an arc that comes down at a place. */
    static void fling(ServerPlayer p, Vec3 to) {
        Vec3 way = to.subtract(p.position());
        double flat = way.horizontalDistance(), ticks = Math.clamp(7 + flat * .7, 9, 26);
        // Drag takes a tenth off the level speed every tick, so it starts that much faster.
        double run = flat * .09 / (1 - Math.pow(.91, ticks));
        Vec3 out = flat < .2 ? Vec3.ZERO : way.multiply(1, 0, 1).normalize().scale(Math.min(3.6, run));
        Casts.launch(p, out.add(0, Math.clamp(way.y / ticks + .04 * ticks, .32, 1.5), 0));
    }
}
