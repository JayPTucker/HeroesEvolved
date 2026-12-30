package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Where an empath's gestures are, shared by the server (where a skill's piece starts) and {@code MimicArt} (where the
 * thread leaves the hand the player sees). The numbers are the player model's: shoulders 1.375 up (1.17 crouching) and
 * 0.3125 to each side of the body's centre, arms 0.72 long, hung from the body's yaw and aimed with the look.
 */
public final class MimicGeometry {
    /** How far in front of the chest the heart is drawn, and how high on the body. */
    public static final double HEART_FORWARD = .18, HEART_HEIGHT = .72;

    /** Any darker than this and they can't see what somebody's doing, unless they're right beside them. */
    public static final int DARK = 4;

    // ---- All Together
    /** How far off it finds somebody; what the lot of them come to, and what each step up adds; and an Encore's wait. */
    public static final double ALL_REACH = 24, ALL_DAMAGE = 8, ALL_TIER = 3;
    /** The tick the first one goes, how far apart they are, how long each takes to get there, and how long its drawing lasts. */
    public static final int ALL_FIRST = 2, ALL_APART = 7, ALL_GETS_THERE = 5, ALL_LASTS = 16, ENCORE = 40;
    /** Straight down: how far round, and how far it reaches. Straight ahead: how far, and how far apart they are. */
    public static final double DOWN_ROUND = 1.8, DOWN_REACH = 4.5, AHEAD = 11, AHEAD_APART = 1.3;

    // ---- Same as You
    /** How far a strike reaches and a palm does, the tick each lands, how far one step goes, and how long a dodge takes. */
    public static final double STRIKE_REACH = 3.6, PALM_REACH = 3.8, STEPS = 1.6;
    public static final int STRIKE_HIT = 3, PALM_HIT = 4, STEP_HIT = 4, MIRROR_TICKS = 6;

    // ---- The tree
    public static final double STRIKE_RANGE = 40, SURGE_RANGE = 8, CALM_RANGE = 9, ABSORB_RANGE = 12, SENSE_RANGE = 48, SIMON_RANGE = 16, PASS_RANGE = 20;
    /** The tick a whip of it lands, and how long each lasts: a foe that has to copy them (and a player who does), and a power passed along. */
    public static final int LASH_HIT = 3, SIMON = 60, SIMON_PLAYER = 20, PASSED = 300, SENSED = 160;

    private MimicGeometry() {}

    /**
     * The hand at the end of an arm: the lead (main) arm or the rear one, {@code reach} 0 hanging and 1 straight along the
     * look.
     */
    public static Vec3 hand(LivingEntity e, float partial, boolean lead, float reach) {
        Vec3 shoulder = BodyAnchors.mainShoulder(e, partial, lead);
        Vec3 down = new Vec3(0, -1, 0), look = e.getViewVector(partial);
        Vec3 dir = down.lerp(look, Mth.clamp(reach, 0, 1));
        return shoulder.add(dir.lengthSqr() < 1.0E-4 ? look.scale(.72) : dir.normalize().scale(.72));
    }

    /** The empath's heart: on the chest a little in front, where taken things bloom and threads end. */
    public static Vec3 heart(LivingEntity e, float partial) {
        float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        return e.getPosition(partial).add(0, e.getBbHeight() * HEART_HEIGHT, 0).add(forward.scale(HEART_FORWARD));
    }

    /** Anyone's chest (a friend, a foe), where a thread to them lands. */
    public static Vec3 chest(LivingEntity e, float partial) {
        return e.getPosition(partial).add(0, e.getBbHeight() * .62, 0);
    }

    /** How far out everybody stands in a Chorus, and how fast they go round (degrees a tick). */
    public static final double RING = 1.7, RING_TURNS = 1.5;
    /** Where the {@code i}th of {@code many} is standing. */
    public static net.minecraft.world.phys.Vec3 ring(net.minecraft.world.phys.Vec3 feet, int i, int many, double clock) {
        double a = Math.toRadians((clock % 24000) * RING_TURNS + 360.0 * i / many);
        return feet.add(Math.cos(a) * RING, 0, Math.sin(a) * RING);
    }
}
