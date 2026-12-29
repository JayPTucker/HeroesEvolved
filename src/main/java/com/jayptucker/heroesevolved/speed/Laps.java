package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Cyclone, six ways. The ring itself, the tornado it stands up into and the vacuum it makes run backwards are {@link SpeedKit}'s; the
 * way out through the top, the ring that comes along and the tight one round somebody are here.
 */
final class Laps {
    private Laps() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> top(p);
            case SPRINT -> { Casts.stop(p, Along.class); SpeedMoves.go(new Along(p)); yield true; }
            case DODGE -> tight(p);
            // The other way round, and the air goes out of it.
            case SNEAK -> SpeedKit.cyclone(p, SpeedMoves.tier(p), true, true);
            default -> SpeedKit.cyclone(p, SpeedMoves.tier(p), true, false);
        };
    }
    /** Round and round and out through the top, and it throws them up after. */
    private static boolean top(ServerPlayer p) {
        Vec3 at = p.position();
        for (LivingEntity t : SpeedMoves.foes(p, at.subtract(0, 1.5, 0), WakeGeometry.LAP)) {
            if (Wake.heavy(t)) continue;
            StyleHits.hurt(p, t, 3 + SpeedMoves.tier(p) * .5F);
            Vec3 in = at.subtract(t.position()).multiply(1, 0, 1).scale(.08);
            Stops.fling(p, t, Stops.blow(p) * .6F, in.add(0, 1.15, 0));
        }
        Casts.launch(p, new Vec3(p.getDeltaMovement().x, up(WakeGeometry.UP), p.getDeltaMovement().z));
        StyleMotion.cushion(p, 200);
        SpeedMoves.pose(p, ArmPose.SPEED_UP_TOP, 24);
        SpeedMoves.show(p, Piece.WAKE_TOP, at, at.add(0, WakeGeometry.UP, 0), WakeGeometry.LAP, null);
        SpeedMoves.sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .8F);
        SpeedMoves.sound(p, at, SoundEvents.BREEZE_JUMP, 1, 1);
        return true;
    }
    /** What it takes to get this high, against vanilla's own fall. */
    private static double up(double high) {
        double v = 0;
        for (double got = 0; got < high; v += .04) { got = 0; for (double s = v; s > 0; s = (s - .08) * .98) got += s; }
        return v;
    }

    /** A ring of wind that goes where they go, for four seconds. */
    static final class Along extends SpeedMoves.Out {
        Along(ServerPlayer p) { super(p); }
        @Override protected void open() {
            SpeedMoves.pose(p, ArmPose.SPEED_CIRCLING, 16);
            SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .9F, 1.2F);
        }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            if (age % 5 == 1) SpeedMoves.show(p, Piece.WAKE_RING, at, at.add(SpeedMoves.forward(p)), 4, p);
            if (age % 12 == 0) SpeedMoves.sound(p, at, SoundEvents.BREEZE_IDLE_AIR, .7F, 1.3F);
            for (LivingEntity t : SpeedMoves.foes(p, at.add(0, 1, 0), 4.2)) {
                if (Wake.heavy(t) || Wake.carries(p, t)) continue;
                Vec3 r = t.position().subtract(at).multiply(1, 0, 1), out = r.lengthSqr() < 1e-3 ? SpeedMoves.forward(p) : r.normalize();
                Vec3 round = new Vec3(-out.z, 0, out.x);
                StyleHits.shove(t, round.scale(.62).add(out.scale(r.length() > 3 ? -.2 : .12)).add(p.getDeltaMovement().multiply(1, 0, 1).scale(.8)).add(0, t.onGround() ? .16 : .02, 0));
                if (age % 10 == 0) StyleHits.hurt(p, t, 1 + SpeedMoves.tier(p) * .25F);
            }
            for (Projectile shot : Shots.near(p, at.add(0, 1, 0), 4.2)) Shots.turn(shot, shot.position().subtract(at).multiply(1, 0, 1).normalize().add(0, .3, 0), p);
            return age < WakeGeometry.ALONG;
        }
    }
    /** Round whoever swung, close, for a second and a half: they can't turn that fast. */
    private static boolean tight(ServerPlayer p) {
        LivingEntity t = SpeedMoves.attacker(p, 10);
        if (t == null) return false;
        SpeedMoves.go(new Tight(p, t));
        return true;
    }
    static final class Tight extends SpeedMoves.Hands {
        final LivingEntity t; final Vec3 at; double angle; int misses;
        Tight(ServerPlayer p, LivingEntity t) {
            super(p);
            this.t = t; at = t.position();
            Vec3 d = p.position().subtract(at);
            angle = Math.atan2(d.z, d.x);
        }
        @Override protected void open() {
            Captives.hold(p, t, Captives.How.HELD, WakeGeometry.TIGHTS + 4);
            SpeedMoves.pose(p, ArmPose.SPEED_TIGHT, WakeGeometry.TIGHTS);
            SpeedMoves.show(p, Piece.WAKE_TIGHT, at, at.add(0, 1, 0), WakeGeometry.TIGHT, t);
        }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || misses > 6) return false;
            angle += .78;
            Vec3 to = SpeedMoves.ground(p, new Vec3(t.getX() + Math.cos(angle) * WakeGeometry.TIGHT, t.getY() + .6, t.getZ() + Math.sin(angle) * WakeGeometry.TIGHT));
            if (SpeedService.safe(p, to)) {
                float yaw = (float) Math.toDegrees(angle);
                p.teleportTo(level, to.x, to.y, to.z, yaw, p.getXRot());
                StyleMotion.push(p, Vec3.ZERO);
                p.resetFallDistance();
                Wake.of(p).trail.add(to);
            } else misses++;
            if (age % 6 == 0) {
                StyleHits.hurt(p, t, 1 + SpeedMoves.tier(p) * .35F);
                SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.4F);
            }
            if (!Casts.boss(t)) { t.setYRot(t.getYRot() + 47); t.setYBodyRot(t.getYRot()); t.setYHeadRot(t.getYRot()); }
            return age < WakeGeometry.TIGHTS;
        }
        @Override protected void end() {
            Captives.free(t, p);
            SpeedService.dashed(p);
            if (t.isAlive() && t.level() == level) { SpeedMoves.face(p, t); Wake.of(p).seize(t, false); }
        }
    }

    /** Two of Them: a second ring beside the first, turning the other way. Whoever comes to the edge of one is thrown to the other. */
    static void beside(ServerPlayer p, ServerLevel level, Vec3 center, boolean tornado, int tier, long age) {
        if (!SpeedMoves.has(p, SpeedSkills.TWO)) return;
        Vec3 off = StyleHits.right(SpeedMoves.forward(p));
        Vec3 other = center.add(new Vec3(side(p).x, 0, side(p).z).scale(WakeGeometry.LAP * 2 + 1.5));
        if (age % 5 == 0) SpeedMoves.show(p, Piece.WAKE_SECOND, other, center, tornado ? 2 : 1, null);
        for (LivingEntity t : SpeedMoves.foes(p, other.add(0, 1, 0), WakeGeometry.LAP + .5)) {
            if (Wake.heavy(t)) continue;
            Vec3 r = t.position().subtract(other).multiply(1, 0, 1), out = r.lengthSqr() < 1e-3 ? off : r.normalize(), round = new Vec3(out.z, 0, -out.x);
            StyleHits.shove(t, round.scale(.8).add(out.scale(r.length() > 2.5 ? -.14 : .06)).add(0, t.getY() - other.y < 3.5 ? .09 : 0, 0));
            if (age % 10 == 0) SpeedService.hit(p, t, 1 + tier * .25F);
        }
        if (age % 24 != 12) return;
        toss(p, center, other); toss(p, other, center);
    }
    /** The second one stands on the runner's right as they set off, and stays there. */
    private static final java.util.Map<java.util.UUID, Vec3> SIDES = new java.util.HashMap<>();
    private static Vec3 side(ServerPlayer p) { return SIDES.computeIfAbsent(p.getUUID(), id -> StyleHits.right(SpeedMoves.forward(p))); }
    static void over(ServerPlayer p) { SIDES.remove(p.getUUID()); }
    private static void toss(ServerPlayer p, Vec3 from, Vec3 to) {
        SpeedMoves.foes(p, from.add(0, 1, 0), WakeGeometry.LAP).stream().filter(t -> !Wake.heavy(t)).findFirst().ifPresent(t -> {
            Vec3 d = to.subtract(t.position()).multiply(1, 0, 1);
            StyleHits.hurt(p, t, 2);
            StyleHits.shove(t, d.scale(.11).add(0, .62, 0));
            SpeedMoves.show(p, Piece.WAKE_THROWN, SpeedMoves.middle(t), SpeedMoves.middle(t).add(d.scale(.11)), t.getBbWidth() + .4, t);
        });
    }
}
