package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Glacier Ride, six ways: {@link CryoRideService} is the ride itself, and this is everything a pair of blades does besides. */
final class Glides {
    private Glides() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> wall(p);
            case SPRINT -> { if (!CryoRideService.toggle(p, CryoMoves.level(p))) yield false; CryoRideService.full(p); yield true; }
            case SNEAK -> { Vec3 v = p.getKnownMovement().multiply(1, 0, 1); yield v.length() < .08 ? CryoMoves.refuse(p, "cryo.heroesevolved.no_speed") : leave(p, v, Math.max(.7, v.length() * 2)); }
            case DODGE -> lap(p);
            default -> glide(p);
        };
    }

    /** The key is up while they ride: they step off, or with Sneak they stop dead and leave it all behind. */
    static void letGo(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement().multiply(1, 0, 1);
        if (p.isShiftKeyDown() && v.length() > .2 && !CryoRideService.isLeaping(p)) { CryoRideService.stop(p, false); leave(p, v, Math.min(2, v.length() * 1.2)); }
        else CryoRideService.release(p);
    }

    private static boolean leave(ServerPlayer p, Vec3 v, double pace) {
        Stills.speed(p, v.normalize(), pace);
        StyleMotion.push(p, Vec3.ZERO);
        CryoMoves.pose(p, ArmPose.CRYO_TOEPICK, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_PLACE, 1.2F, 1.1F);
        CryoMoves.say(p, "cryo.heroesevolved.speed_left");
        return true;
    }

    /** One long push, then nothing. Still held when the push is through, it is the ride. */
    private static boolean glide(ServerPlayer p) {
        Vec3 way = CryoMoves.forward(p);
        CryoMoves.pose(p, ArmPose.CRYO_SURF, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_STEP, 1, 1.5F);
        CryoMoves.sound(p, p.position(), SoundEvents.POWDER_SNOW_STEP, 1, 1.2F);
        Vec3 from = p.position();
        CryoMoves.show(p, Piece.STYLE_ICE_STRIP, from, from.add(way.scale(CryoGeometry.GLIDE)), 1, null);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (age >= Press.HOLD && held(Move.RIDE) && p.onGround()) { CryoRideService.toggle(p, CryoMoves.level(p)); return false; }
                StyleMotion.push(p, way.scale(CryoGeometry.GLIDE / CryoGeometry.GLIDING).add(0, p.onGround() ? 0 : Math.max(-.3, p.getDeltaMovement().y - .04), 0));
                CryoNodes.trail(p, way);
                CryoService.rimeWalk(p);
                return age < CryoGeometry.GLIDING;
            }
        });
        return true;
    }

    /** Their blades find the nearest wall, and run along it for as long as the key is down. */
    private static boolean wall(ServerPlayer p) {
        Direction on = beside(p);
        if (on == null) return CryoMoves.refuse(p, "cryo.heroesevolved.no_wall");
        Vec3 along = Vec3.atLowerCornerOf(on.getClockWise().getNormal());
        if (along.dot(CryoMoves.forward(p)) < 0) along = along.scale(-1);
        Vec3 way = along, in = Vec3.atLowerCornerOf(on.getNormal());
        CryoMoves.pose(p, ArmPose.CRYO_SURF, CryoGeometry.WALL_TICKS);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (age > CryoGeometry.WALL_TICKS || age > 8 && !held(Move.RIDE) || beside(p) != on) return false;
                StyleMotion.push(p, way.scale(CryoGeometry.WALL_SPEED).add(in.scale(.12)).add(0, Math.max(-.05, .22 - age * .012), 0));
                p.resetFallDistance();
                if (age % 4 == 0) { CryoMoves.show(p, Piece.CRYO_FLOE, p.position().add(in.scale(.4)), p.position().add(in), .5, null); CryoMoves.sound(p, p.position(), SoundEvents.GLASS_STEP, .7F, 1.4F); }
                return true;
            }
            @Override protected void end() {
                // Off it, and on.
                StyleMotion.push(p, way.scale(.6).add(in.scale(-.35)).add(0, .42, 0));
                StyleMotion.cushion(p, 60);
                com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.CRYO_SURF);
            }
        });
        return true;
    }
    private static Direction beside(ServerPlayer p) {
        Direction best = null; double near = CryoGeometry.WALL;
        for (Direction d : Direction.Plane.HORIZONTAL) for (double r = .5; r <= CryoGeometry.WALL; r += .5) {
            BlockPos at = BlockPos.containing(p.position().add(0, 1, 0).add(Vec3.atLowerCornerOf(d.getNormal()).scale(r)));
            if (r < near && p.level().getBlockState(at).isFaceSturdy(p.level(), at, d.getOpposite())) { near = r; best = d; }
        }
        return best;
    }

    /** One lap round them, and they have been turned to face the other way. */
    private static boolean lap(ServerPlayer p) {
        LivingEntity foe = CryoMoves.attacker(p, 8);
        if (foe == null) return CryoMoves.refuse(p, "cryo.heroesevolved.no_foe");
        Vec3 out = p.position().subtract(foe.position()).multiply(1, 0, 1);
        double r = Math.clamp(out.length(), 1.6 + foe.getBbWidth() * .5, 3), start = Math.atan2(out.z, out.x);
        CryoMoves.pose(p, ArmPose.CRYO_SPIN, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_STEP, 1, 1.2F);
        StyleMotion.evade(p, 12);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (!foe.isAlive()) return false;
                double a = start + age / 12.0 * Math.PI * 2;
                Vec3 to = foe.position().add(Math.cos(a) * r, 0, Math.sin(a) * r).subtract(p.position());
                StyleMotion.push(p, new Vec3(to.x, p.onGround() ? 0 : -.2, to.z).scale(Math.min(1, 1.6 / Math.max(.01, to.horizontalDistance()))));
                CryoNodes.trail(p, CryoMoves.flat(to, 0));
                return age < 12;
            }
            @Override protected void end() {
                StyleMotion.push(p, Vec3.ZERO);
                if (!foe.isAlive() || age < 12) return;
                Still s = Stills.holding(foe);
                if (s != null) { Stills.turn(s, s.way().scale(-1)); return; }
                if (Casts.boss(foe)) return;
                float yaw = foe.getYRot() + 180;
                if (foe instanceof ServerPlayer other) other.connection.teleport(other.getX(), other.getY(), other.getZ(), yaw, other.getXRot());
                else {
                    foe.setYRot(yaw); foe.setYHeadRot(yaw); foe.setYBodyRot(yaw);
                    if (foe instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
                    CryoService.chill(foe, 40, p);
                }
                StyleHits.sound(p, foe.position(), SoundEvents.PLAYER_HURT_FREEZE, .6F, 1.4F);
            }
        });
        return true;
    }
}
