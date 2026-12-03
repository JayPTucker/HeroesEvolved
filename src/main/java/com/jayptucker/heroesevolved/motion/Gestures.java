package com.jayptucker.heroesevolved.motion;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.quake.QuakeMotion;
import com.jayptucker.heroesevolved.sonic.SonicMotion;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.flight.FlightMotion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.EnumSet;
import java.util.Set;

/**
 * What each gesture does besides moving the arms, in one place both sides read: the client draws it and the server asks
 * where the hands are. The arms themselves are drawn in {@code client/PowerArmPoses}. How to design one is in the
 * animation skill (.claude/skills/minecraft-animation/SKILL.md).
 */
public final class Gestures {
    /** Sent again while they last, so they keep their age instead of starting over each time. */
    private static final Set<ArmPose> HELD = EnumSet.of(
            ArmPose.KINETIC_GATHER, ArmPose.KINETIC_HOLD, ArmPose.FIRE_FORGE, ArmPose.FIRE_BREATH, ArmPose.FIRE_SUN,
            ArmPose.CRYO_WEAVE, ArmPose.CRYO_WHITEOUT, ArmPose.CRYO_SURF, ArmPose.CRYO_LANCE, ArmPose.CRYO_LOOM,
            ArmPose.CRYO_SHELTER, ArmPose.SONIC_SCREAM, ArmPose.SONIC_GATHER, ArmPose.SONIC_DIVE, ArmPose.SONIC_HUM,
            ArmPose.SONIC_HUSH, ArmPose.SONIC_SING, ArmPose.QUAKE_BEAM, ArmPose.QUAKE_FLY, ArmPose.QUAKE_RUMBLE, ArmPose.QUAKE_TUNE,
            ArmPose.QUAKE_BRACE, ArmPose.QUAKE_SHELL, ArmPose.TELE_READ, ArmPose.TELE_WEAVE, ArmPose.VIBE_GUARD,
            ArmPose.VIBE_CHANNEL, ArmPose.REGEN_STREAM, ArmPose.REGEN_EMBRACE, ArmPose.REGEN_BRACE,
            ArmPose.DENSITY_BRACE, ArmPose.EARTH_STANCE, ArmPose.EARTH_HEAVE, ArmPose.EARTH_SURF,
            ArmPose.EARTH_LISTEN, ArmPose.WATER_OCTOPUS, ArmPose.WATER_SURF, ArmPose.WATER_CALL, ArmPose.WATER_PUSH,
            ArmPose.AMP_CUP, ArmPose.AMP_RAISE, ArmPose.AMP_SHOW, ArmPose.PORTAL_CHANNEL, ArmPose.KINETIC_PIN,
            ArmPose.KINETIC_CATCH, ArmPose.KINETIC_STORM, ArmPose.KINETIC_LEVITATE, ArmPose.KINETIC_SKYFALL,
            ArmPose.KINETIC_JUGGLE);

    /** Tries a body on gestures that don't have one yet. */
    public interface Trial {
        BodyPose body(ArmPose pose, float age);
    }

    private static volatile Trial trial;

    private Gestures() {}

    public static boolean held(ArmPose pose) { return HELD.contains(pose); }

    /** For previews and tests of the rig itself: answers instead of {@link #body} until called with null. */
    public static void trial(Trial bodies) { trial = bodies; }

    /** The body for a gesture at an age in ticks. One that isn't listed here moves only its arms and legs. */
    public static BodyPose body(ArmPose pose, float age) {
        if (pose == null) return BodyPose.NONE;
        Trial bodies = trial;
        if (bodies != null) return bodies.body(pose, age);
        return switch (pose) {
            case QUAKE_PALM, QUAKE_PALM_OFF, QUAKE_TUNE, QUAKE_CLENCH, QUAKE_PUNCH_DOWN, QUAKE_PLUNGE, QUAKE_UPHEAVAL,
                    QUAKE_BEAM, QUAKE_FLY, QUAKE_RUMBLE, QUAKE_AFTERSHOCK, QUAKE_FEEL, QUAKE_FRACTURED, QUAKE_UPPERCUT,
                    QUAKE_TRACE, QUAKE_SHELL, QUAKE_BRACE, QUAKE_RELEASE, QUAKE_DASH, QUAKE_TOUCH, QUAKE_ROOT -> QuakeMotion.body(pose, age);
            case SONIC_CRY, SONIC_SCREAM, SONIC_PLUCK, SONIC_CLENCH, SONIC_WALL, SONIC_SHOVE, SONIC_VAULT, SONIC_DIVE,
                    SONIC_GATHER, SONIC_RELEASE, SONIC_CUP, SONIC_SNAP, SONIC_HOWL, SONIC_LISTEN, SONIC_HUM, SONIC_HUSH,
                    SONIC_CONDUCT, SONIC_SING -> SonicMotion.body(pose, age);
            case SPEED_GUARD, SPEED_LUNGE, SPEED_SPLIT, SPEED_THROW, SPEED_ESCORT, SPEED_STILL, WIND_ARMS -> SpeedMotion.body(pose, age);
            case FLIGHT_COIL, FLIGHT_BRACE, FLIGHT_ROLL, FLIGHT_CLAP, FLIGHT_CAST -> FlightMotion.body(pose, age);
            default -> BodyPose.NONE;
        };
    }

    /** The same for this body: less while it crouches, and none while a carry poses it, as its arms then ignore the gesture too. */
    public static BodyPose body(LivingEntity body, ArmPose pose, float age) {
        if (pose == null || carrying(body)) return BodyPose.NONE;
        BodyPose own = body(pose, age);
        return body.isCrouching() ? own.crouched() : own;
    }

    /**
     * The same as this body can hold it, with no blending: what the server uses, and the client for a body it isn't
     * drawing. Nobody here knows how fast the legs are walking, only whether the feet are free to stand at all.
     */
    public static BodyPose settled(LivingEntity body, ArmPose pose, float age) {
        BodyPose own = body(body, pose, age);
        return own.none() ? own : own.grounded(BodyRig.standing(body) ? 1 : 0);
    }

    /** Whether a carry poses this body: it is holding somebody, or is held in somebody's arms. */
    private static boolean carrying(LivingEntity body) {
        if (body.getVehicle() instanceof CarryAnchorEntity held && held.hold() == CarryGeometry.Hold.ARMS) return true;
        for (Entity passenger : body.getPassengers())
            if (passenger instanceof CarryAnchorEntity && !passenger.isRemoved() && !passenger.getPassengers().isEmpty()) return true;
        return false;
    }
}
