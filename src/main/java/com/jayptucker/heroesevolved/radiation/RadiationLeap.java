package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Fission Leap: out through the feet. A tap is eight blocks up; crouched on first, twice that. In the air it's the slam, and Stepping
 * Stones is another kick on the way up. Running, it's low and long with hot ground all the way behind; sneaking, it's let down into the
 * ground and nobody's hurt; after a dodge, it's straight back off a spot somebody else is now standing on. No fall from it hurts.
 */
public final class RadiationLeap {
    /** Blocks a tick, up: eight blocks, and sixteen. */
    static final double UP = 1.2, UP_MOST = 1.78, DIVE = 2.6;
    private static final int COILED = 24, SLAM_MOST = 60;
    private static final class Air { ServerPlayer p; long at; int steps; }
    private static final Map<UUID, Air> AIR = new HashMap<>();
    private RadiationLeap() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> Casts.start(new Coil(p));
            case AIR -> { if (!step(p)) Casts.start(new Slam(p)); }
            case SPRINT -> Casts.start(new Long(p));
            case SNEAK -> Casts.start(new LetDown(p));
            case DODGE -> back(p);
        }
        return true;
    }
    /** Free: another kick on the way up, with Stepping Stones. */
    static boolean again(ServerPlayer p) { return Press.of(p) == Press.AIR && mine(p) && !Core.kneeling(p) && Casts.running(p, Hands.class) == null && step(p); }

    /** Down onto it, and then up. */
    private static final class Coil extends Hands {
        Coil(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_COIL, COILED + 8); }
        @Override protected boolean tick() {
            if (age >= Press.HOLD) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, 3, false, false, false));
                if (age % 4 == 0) show(p, Piece.RAD_GATHER, p.position().add(0, .2, 0), p.position().add(0, .2, 0), .6 + age * .05, p);
            }
            if (age < 2 || held(Move.LEAP) && age < COILED) return true;
            launch(p, age < Press.HOLD ? 0 : Math.min(1, (age - Press.HOLD + 4) / (double) (COILED - Press.HOLD)));
            return false;
        }
    }
    static void launch(ServerPlayer p, double k) {
        boolean deep = p.isInWater();
        Vec3 from = p.position();
        kick(p, new Vents.Vent(p, k > 0 ? 20 : 10), from, RadiationGeometry.KICK + k, .6 + .3 * k, 2);
        // The bottom of deep water comes with them.
        double up = deep && RadiationHidden.geyser(p) ? UP_MOST : UP + (UP_MOST - UP) * k;
        away(p, forward(p).scale(.4).add(0, up, 0));
        pose(p, ArmPose.RAD_LAUNCH, 12);
        show(p, Piece.RAD_JET, from, from.add(0, 4 + 4 * k, 0), 1 + k, p);
        Air a = AIR.computeIfAbsent(p.getUUID(), id -> new Air());
        a.p = p; a.at = Reserve.now(p); a.steps = 0;
    }
    /** What it does to whoever's at their feet. */
    private static void kick(ServerPlayer p, Vents.Vent v, Vec3 at, double radius, double share, int depth) {
        Vents.land(v, Vents.round(p, at, radius), share, depth, Vents.outward(at, .8, .35));
        v.close();
        show(p, Piece.RAD_RING, at, at.add(0, 1, 0), radius, null);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1, 1.45F);
        sound(p, at, SoundEvents.FIRECHARGE_USE, 1, .6F);
    }
    private static void away(ServerPlayer p, Vec3 v) { StyleMotion.push(p, v); StyleMotion.cushion(p, 160); p.resetFallDistance(); }

    /** Stepping Stones: go again, up to three times, each a bit smaller. */
    private static boolean step(ServerPlayer p) {
        Air a = AIR.get(p.getUUID());
        if (a == null || a.p != p || !has(p, RadiationSkills.STEPPING) || a.steps >= 3) return false;
        long since = Reserve.now(p) - a.at;
        if (since < 4 || since > 16) return false;
        a.steps++; a.at += since;
        Vents.Vent v = new Vents.Vent(p, 5);
        Vec3 at = p.position();
        Vents.land(v, Vents.round(p, at, RadiationGeometry.KICK - .5), .4, 1, Vents.outward(at, .5, .2));
        away(p, forward(p).scale(.45).add(0, 1.05 - .15 * a.steps, 0));
        pose(p, ArmPose.RAD_LAUNCH, 10);
        show(p, Piece.RAD_JET, at, at.add(0, 2, 0), .8, p);
        show(p, Piece.RAD_RING, at, at.add(0, 1, 0), 1.6, null);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .8F, 1.4F + .15F * a.steps);
        return true;
    }

    /** Down, along the aim, and always steep. */
    private static final class Slam extends Hands {
        final Vec3 way;
        Slam(ServerPlayer p) {
            super(p);
            Vec3 look = p.getLookAngle();
            way = new Vec3(look.x, Math.min(look.y, -.55), look.z).normalize();
            pose(p, ArmPose.RAD_DIVE, SLAM_MOST);
            sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, .5F);
            StyleMotion.push(p, way.scale(DIVE));
        }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age % 2 == 1) show(p, Piece.RAD_JET, p.position(), p.position().subtract(way.scale(2.5)), .7, p);
            if (age > 1 && (p.onGround() || p.verticalCollision || p.isInWater() || p.isInLava()) || age > SLAM_MOST) { slam(p); return false; }
            StyleMotion.push(p, way.scale(DIVE));
            return true;
        }
        @Override protected void end() { StyleMotion.cushion(p, 40); }
    }
    static void slam(ServerPlayer p) {
        Vec3 at = p.position();
        Vents.Vent v = new Vents.Vent(p, 10);
        double r = RadiationGeometry.SLAM + level(p) * .05;
        Vents.land(v, Vents.round(p, at, r), 1, 3, Vents.outward(at, 1.05, .5));
        v.close();
        if (has(p, RadiationSkills.CATASTROPHE)) RadiationService.catastrophe(p, at, v.worth);
        boolean wide = has(p, RadiationSkills.HOT_LANDING);
        RadiationService.contaminate(p, at, RadiationGeometry.HOT_GROUND * (wide ? 2 : 1), RadiationSkills.zoneTicks(p, wide ? 200 : 120));
        StyleMotion.push(p, Vec3.ZERO);
        pose(p, ArmPose.RAD_LAND, 14);
        show(p, Piece.RAD_BURST, at.add(0, .3, 0), at.add(0, 1.3, 0), r * .8, null);
        show(p, Piece.RAD_RING, at, at.add(0, 1, 0), r, null);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, .75F);
        CameraShakePayload.sendAround(p.serverLevel(), at, 24, 1, 10);
    }

    /** Low and long, and it's hot all the way back. */
    private static final class Long extends Out {
        Vec3 last = p.position();
        final Vec3 way = forward(p);
        Long(ServerPlayer p) {
            super(p);
            kick(p, new Vents.Vent(p, 10), last, RadiationGeometry.KICK, .6, 2);
            away(p, way.scale(1.35).add(0, .46, 0));
            pose(p, ArmPose.RAD_BOUND, 16);
            show(p, Piece.RAD_JET, last, last.subtract(way.scale(2)).add(0, .3, 0), 1, p);
            hot(last);
        }
        private void hot(Vec3 at) { Vec3 g = ground(p, at, 5); if (g != null) RadiationService.contaminate(p, g, 1.5, RadiationSkills.zoneTicks(p, 80), 12); }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            if (at.subtract(last).horizontalDistance() >= 2) { hot(at); last = at; }
            return age < 18 && (age < 4 || !p.onGround());
        }
    }

    /** Into the ground, quietly. Nobody's hurt. */
    private static final class LetDown extends Hands {
        LetDown(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_LET_DOWN, 210); sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, .7F, 1.4F); }
        @Override protected boolean tick() {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, 4, false, false, false));
            if (age % 10 == 0) {
                int gone = Core.pay(p, 6);
                if (gone > 1 && has(p, RadiationSkills.SAFE_VENTING)) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, gone / 2);
                show(p, Piece.RAD_EARTHED, p.position(), p.position().add(0, 1, 0), 2.4, p);
                sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, .3F, .6F);
                if (age == 10) RadiationHidden.letDown(p);
            }
            return age < 10 || held(Move.LEAP) && age < 200 && Core.in(p) >= 1;
        }
        @Override protected void end() { ArmPosePayload.clearIf(p, ArmPose.RAD_LET_DOWN); }
    }

    /** Straight back off the spot. They were standing there. Now somebody else is. */
    private static void back(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        Vec3 at = p.position(), way = t == null ? forward(p) : flat(t.position().subtract(at), p.getYRot());
        kick(p, new Vents.Vent(p, 10), at, RadiationGeometry.KICK, .8, 2);
        RadiationService.contaminate(p, at, 2.6, RadiationSkills.zoneTicks(p, 100));
        away(p, way.scale(-.95).add(0, .48, 0));
        pose(p, ArmPose.RAD_LAUNCH, 12);
        show(p, Piece.RAD_JET, at, at.add(way.scale(1.6)), 1, p);
    }

    static void forget(ServerPlayer p) { AIR.remove(p.getUUID()); }
    static void clear() { AIR.clear(); }
}
