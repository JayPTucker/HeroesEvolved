package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Free Flight: up you go, or down you come; held, straight up. Folded in a dive, off the end of a run, hanging still, or a beat of air. */
public final class Wings {
    static final double CLIMB = .9, FOLD_MOST = 3.7;
    private Wings() {}

    public static boolean flying(ServerPlayer p) { return p.getData(ModDataAttachments.PLAYER_FLIGHT.get()).flightEnabled(); }
    static boolean hanging(ServerPlayer p) { return Casts.running(p, Hang.class) != null; }

    static boolean press(ServerPlayer p, Press how) {
        boolean flying = flying(p);
        switch (how) {
            case DODGE -> { return beat(p); }
            case SNEAK -> { if (!p.onGround()) { Casts.start(new Hang(p)); return true; } }
            case AIR -> { if (flying) { Casts.start(new Fold(p)); return true; } }
            case SPRINT -> { if (p.onGround()) return runOff(p); }
            default -> { }
        }
        if (!flying) FlightService.toggleFlight(p);
        Casts.start(new Climb(p, flying));
        return true;
    }

    /** The key's down: let go of soon, it's a landing (or only the take-off); kept down, straight up. */
    static final class Climb extends FlightMoves.Body {
        final boolean lands;
        Climb(ServerPlayer p, boolean lands) { super(p); this.lands = lands; }
        @Override boolean drives() { return age >= Press.HOLD; }
        @Override protected boolean tick() {
            boolean held = held(Move.FLY);
            if (age < Press.HOLD) {
                if (held) return true;
                if (lands) FlightService.toggleFlight(p);
                return false;
            }
            if (age == Press.HOLD) {
                FlightMoves.pose(p, ArmPose.FLIGHT_CLIMB, 100);
                FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_JUMP, .7F, 1.2F);
            }
            return held && age < 100 && go(new Vec3(0, Math.min(CLIMB, .3 + .1 * (age - Press.HOLD)) * Height.pace(p), 0));
        }
        @Override protected void end() { super.end(); if (age >= Press.HOLD) com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.FLIGHT_CLIMB); }
    }

    /** Arms in: half as fast again, and no steering it. */
    static final class Fold extends FlightMoves.Body {
        final Vec3 way = Height.heading(p);
        double speed = Math.max(1.4, Height.speed(p));
        final double most = Math.min(FOLD_MOST, speed * 1.5);
        Fold(ServerPlayer p) {
            super(p);
            FlightMoves.pose(p, ArmPose.FLIGHT_FOLD, 80);
            FlightMoves.sound(p, p.position(), SoundEvents.ELYTRA_FLYING, .5F, 1.8F);
        }
        @Override boolean folded() { return true; }
        @Override protected boolean tick() {
            speed = Math.min(most, speed + .15);
            Vec3 at = p.position(), v = way.scale(speed);
            FlightMoves.ram(p, at, at.add(v), struck);
            return go(v) && age < 80 && FlightMoves.above(p, 8) > speed + 1;
        }
        @Override protected void end() {
            super.end();
            FlightService.setPlayerVelocity(p, way.scale(speed * .6));
            com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.FLIGHT_FOLD);
        }
    }

    /** Nothing moves, nothing trails, and nothing that wasn't already looking notices. */
    static final class Hang extends FlightMoves.Body {
        Hang(ServerPlayer p) { super(p); FlightMoves.pose(p, ArmPose.FLIGHT_HANG, 200); }
        @Override protected boolean tick() {
            FlightService.setPlayerVelocity(p, Vec3.ZERO);
            for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p && !Casts.boss(m) && !m.hasLineOfSight(p))) mob.setTarget(null);
            return age < 200 && !p.onGround() && p.hurtTime == 0 && !p.getData(ModDataAttachments.PLAYER_FLIGHT.get()).movingForward();
        }
        @Override protected void end() { super.end(); com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.FLIGHT_HANG); }
    }

    private static boolean runOff(ServerPlayer p) {
        Vec3 way = FlightMoves.forward(p);
        double run = Math.max(.7, Height.speed(p) * 1.4);
        Casts.start(new FlightMoves.Hop(p, way.scale(run * 12).add(0, 3, 0), 12, .9));
        Height.atLeast(p, 3);
        FlightMoves.pose(p, ArmPose.FLIGHT_LAUNCH, 12);
        FlightService.showRelease(p.serverLevel(), FlightMoves.centre(p), way.add(0, .2, 0).normalize(), 1.4F);
        FlightMoves.sound(p, p.position(), com.jayptucker.heroesevolved.sounds.ModSounds.FLIGHT_LAUNCH.get(), .8F, 1.2F);
        return true;
    }

    /** One beat of air under them: they're up, and whoever swung isn't where they were. */
    private static boolean beat(ServerPlayer p) {
        Vec3 at = p.position();
        for (LivingEntity t : FlightMoves.foes(p, at.add(0, .8, 0), FlightGeometry.BEAT)) {
            Vec3 out = FlightMoves.flat(t.position().subtract(at), p.getYRot());
            FlightMoves.strike(p, t, FlightMoves.damage(p, 1.5), out.scale(1.15).add(0, .3, 0));
        }
        FlightMoves.show(p, Piece.FLIGHT_GUST, at.add(0, .1, 0), at.add(0, 1.1, 0), FlightGeometry.BEAT, null);
        FlightMoves.hop(p, 4, 8);
        FlightMoves.pose(p, ArmPose.FLIGHT_BEAT, 12);
        FlightMoves.sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, 1.2F);
        return true;
    }
}
