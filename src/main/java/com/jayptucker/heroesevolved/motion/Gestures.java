package com.jayptucker.heroesevolved.motion;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.phasing.QuakeMotion;
import com.jayptucker.heroesevolved.regeneration.RegenMotion;
import com.jayptucker.heroesevolved.mimicry.MimicMotion;
import com.jayptucker.heroesevolved.telekinesis.KineticMotion;
import com.jayptucker.heroesevolved.cryo.CryoMotion;
import com.jayptucker.heroesevolved.sonic.SonicMotion;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.flight.FlightMotion;
import com.jayptucker.heroesevolved.telepathy.TeleMotion;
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
            ArmPose.FIRE_FORGE, ArmPose.FIRE_BREATH, ArmPose.FIRE_SUN,
            ArmPose.CRYO_WEAVE, ArmPose.CRYO_WHITEOUT, ArmPose.CRYO_SURF, ArmPose.CRYO_LANCE, ArmPose.CRYO_LOOM,
            ArmPose.CRYO_SHELTER, ArmPose.SONIC_SCREAM, ArmPose.SONIC_GATHER, ArmPose.SONIC_DIVE, ArmPose.SONIC_HUM,
            ArmPose.SONIC_SING, ArmPose.SONIC_RIDE, ArmPose.SONIC_LISTENING, ArmPose.SONIC_HOARSE, ArmPose.QUAKE_BRACE, ArmPose.SPEED_AWAKEN, ArmPose.SPEED_WIND, ArmPose.SPEED_WEDGE, ArmPose.SPEED_CIRCLING, ArmPose.SPEED_TIGHT, ArmPose.SPEED_SKIDDING, ArmPose.SPEED_ESCORT, ArmPose.SPEED_STILL, ArmPose.FLIGHT_AWAKEN, ArmPose.SONIC_AWAKEN, ArmPose.REGEN_AWAKEN, ArmPose.REGEN_LEAP, ArmPose.KINETIC_AWAKEN, ArmPose.CRYO_AWAKEN, ArmPose.ELECTRO_AWAKEN, ArmPose.FORCE_AWAKEN, ArmPose.MIMIC_AWAKEN, ArmPose.VIBE_AWAKEN, ArmPose.TELE_AWAKEN, ArmPose.TELE_READ, ArmPose.TELE_WEAVE, ArmPose.VIBE_GUARD,
            ArmPose.VIBE_CHANNEL, ArmPose.VIBE_STREAM, ArmPose.VIBE_LISTEN, ArmPose.VIBE_SCOOP, ArmPose.VIBE_DIVE, ArmPose.REGEN_STREAM, ArmPose.REGEN_BRACE,
            ArmPose.DENSITY_BRACE, ArmPose.EARTH_AWAKEN, ArmPose.EARTH_STANCE, ArmPose.EARTH_HEAVE, ArmPose.EARTH_SURF,
            ArmPose.EARTH_LISTEN, ArmPose.WATER_OCTOPUS, ArmPose.WATER_SURF, ArmPose.WATER_CALL, ArmPose.WATER_AWAKEN, ArmPose.RAD_AWAKEN, ArmPose.WATER_PUSH, ArmPose.WATER_LEGS, ArmPose.WATER_TIDE, ArmPose.WATER_LOW,
            ArmPose.FIRE_AWAKEN, ArmPose.SHIFT_AWAKEN, ArmPose.MATTER_AWAKEN, ArmPose.PORTAL_CHANNEL,
            ArmPose.FAR_BOTH, ArmPose.FAR_LEAN, ArmPose.FAR_PLOUGH, ArmPose.FAR_CATCH, ArmPose.FAR_CATCH_RUN, ArmPose.FAR_JUGGLE, ArmPose.FAR_LEVITATE,
            ArmPose.FAR_HAUL, ArmPose.FAR_HANG, ArmPose.FAR_SIT, ArmPose.FAR_PIN, ArmPose.FAR_ROUND_UP, ArmPose.FAR_HANDS_UP, ArmPose.FAR_THROWN,
            ArmPose.FAR_WEIGHTLESS, ArmPose.FAR_STRETCH, ArmPose.FAR_SKYFALL, ArmPose.FAR_CLAP_OPEN, ArmPose.FAR_ARMS_LENGTH, ArmPose.FAR_LIMP, ArmPose.FAR_STOP,
            ArmPose.FAR_CRADLE,
            ArmPose.MIMIC_LISTEN, ArmPose.MIMIC_WITH, ArmPose.MIMIC_GUARD, ArmPose.MIMIC_BOTH_ARMS, ArmPose.MIMIC_QUIET, ArmPose.MIMIC_FOLDED, ArmPose.MIMIC_WORK, ArmPose.MIMIC_SPOT, ArmPose.MIMIC_SOUL,
            ArmPose.TIME_KNELT,
            ArmPose.TIME_GRIP, ArmPose.TIME_HANG, ArmPose.TIME_FAINT, ArmPose.TIME_REACH, ArmPose.TIME_FEED, ArmPose.TIME_RIDE, ArmPose.TIME_FACE_OFF,
            ArmPose.END_WOUNDED, ArmPose.END_RESIST, ArmPose.END_SWEPT, ArmPose.END_RUSH, ArmPose.END_TEND, ArmPose.END_STEADY, ArmPose.END_STAND_BY,
            ArmPose.END_LIMP, ArmPose.END_CLING, ArmPose.END_DIG_IN, ArmPose.END_SPENT, ArmPose.END_HUNG,
            ArmPose.END_ONSET, ArmPose.END_HURLED, ArmPose.END_BRACED, ArmPose.END_WITNESS, ArmPose.END_STAYS, ArmPose.END_BACKSTAB, ArmPose.END_PARTING,
            ArmPose.END_TELLS, ArmPose.END_HEARS, ArmPose.END_SITS, ArmPose.END_MARKS, ArmPose.END_RAGES, ArmPose.END_LAST,
            ArmPose.END_TALLY, ArmPose.END_HOPES, ArmPose.END_THINKS, ArmPose.END_BREAKS, ArmPose.END_OFFERS,
            ArmPose.AURORA_REEL, ArmPose.AURORA_AIM, ArmPose.AURORA_HOVER, ArmPose.AURORA_FIELD,
            ArmPose.AURORA_DOME, ArmPose.AURORA_GATHER, ArmPose.AURORA_SPIN, ArmPose.AURORA_GUARD,
            ArmPose.AURORA_SWING, ArmPose.AURORA_SLIDE, ArmPose.AURORA_AWAKEN, ArmPose.SUN_AIM,
            ArmPose.SUN_GATHER, ArmPose.SUN_BLAST_HOLD, ArmPose.SUN_BEAM, ArmPose.SUN_FLASH_HOLD,
            ArmPose.SUN_STEER, ArmPose.SUN_PRISM_HOLD, ArmPose.SUN_SHIELD, ArmPose.SUN_HOVER, ArmPose.SUN_DRINK,
            ArmPose.BLUE_OFFER, ArmPose.BLUE_CLASP, ArmPose.BLUE_CLASP_OFF, ArmPose.SUN_ARRAY, ArmPose.SUN_AWAKEN, ArmPose.WW_SHEATHE_HANG, ArmPose.WW_EXILE_HOLD, ArmPose.WW_DRAW_OUT,
            ArmPose.WW_CATCH, ArmPose.WW_CHOOSE, ArmPose.WW_GUARD, ArmPose.WW_AWAKEN, ArmPose.WW_KEY_HELD, ArmPose.RELIC_NEEDLE,
            ArmPose.RS_CARRY, ArmPose.RS_HANG, ArmPose.RS_AWAKEN, ArmPose.RS_LOOK_UP, ArmPose.RS_NO, ArmPose.RS_CRADLE, ArmPose.RB_TOUCH, ArmPose.RB_TOUCH_OFF, ArmPose.RB_TOUCH_BOTH,
            ArmPose.RB_GLASS, ArmPose.RB_CATCH, ArmPose.RB_SLOW, ArmPose.RB_TOO_LATE, ArmPose.RB_DRAG, ArmPose.RB_SHIELD, ArmPose.RB_LEND, ArmPose.RB_COVER, ArmPose.RB_SCARF, ArmPose.RB_HOLDS, ArmPose.RB_GIVES, ArmPose.RB_TAKE, ArmPose.RB_BESIDE, ArmPose.RB_FLOOR, ArmPose.RB_PASSES, ArmPose.RB_TO_RIGHT, ArmPose.RB_TO_LEFT, ArmPose.RB_QUAKE,
            ArmPose.HEAVY_CARRY_ONE, ArmPose.HEAVY_CARRY_BOTH, ArmPose.HEAVY_CARRY_OVER, ArmPose.HEAVY_SPIN, ArmPose.HEAVY_SINK, ArmPose.HEAVY_FALL,
            ArmPose.HEAVY_KNEES, ArmPose.HEAVY_PIN, ArmPose.HEAVY_BARGE, ArmPose.HEAVY_PUSH, ArmPose.HEAVY_READY, ArmPose.HEAVY_SHIELD, ArmPose.HEAVY_PLOUGH,
            ArmPose.HEAVY_ROOF, ArmPose.HEAVY_HOUSE, ArmPose.HEAVY_CLIMB, ArmPose.HEAVY_RIDE, ArmPose.HEAVY_BUCKLED, ArmPose.HEAVY_AWAKEN,
            ArmPose.SHADE_UNDER, ArmPose.SHADE_WAIT, ArmPose.SHADE_PULL, ArmPose.SHADE_DUSK, ArmPose.SHADE_JAWS, ArmPose.SHADE_OWL,
            ArmPose.SHADE_CURL, ArmPose.SHADE_AHEAD, ArmPose.SHADE_LOW_SUN, ArmPose.SHADE_AWAKEN,
            ArmPose.OG_FEED, ArmPose.OG_SPRING, ArmPose.OG_DRAW, ArmPose.OG_STOMP, ArmPose.OG_DRIFT, ArmPose.OG_WOODEN, ArmPose.OG_AWAKEN,
            ArmPose.ENT_KEEP, ArmPose.ENT_SHIELD, ArmPose.ENT_SHAKE, ArmPose.ENT_LEAN, ArmPose.ENT_WALK,
            ArmPose.ENT_KNEEL, ArmPose.ENT_WAIT, ArmPose.ENT_OPEN_HAND, ArmPose.ENT_STATUE, ArmPose.ENT_CLIMB, ArmPose.ENT_AWAKEN,
            ArmPose.DUP_POINT, ArmPose.DUP_UNDER_HELD, ArmPose.DUP_LIFT, ArmPose.DUP_LOOK, ArmPose.DUP_FOLDED, ArmPose.DUP_RING,
            ArmPose.DUP_WALKING, ArmPose.DUP_SIT, ArmPose.DUP_ASLEEP, ArmPose.DUP_KEEP, ArmPose.DUP_LADDER, ArmPose.DUP_WALL,
            ArmPose.DUP_TAKE, ArmPose.DUP_BESIDE, ArmPose.DUP_TALL, ArmPose.DUP_CHAIN, ArmPose.DUP_ARMS, ArmPose.DUP_AWAKEN,
            ArmPose.MIRAGE_DRIVE, ArmPose.MIRAGE_LEAD, ArmPose.MIRAGE_STIR, ArmPose.MIRAGE_HOUSE, ArmPose.MIRAGE_PRESS, ArmPose.MIRAGE_FACE, ArmPose.MIRAGE_AWAKEN,
            ArmPose.FLIGHT_OUT, ArmPose.FLIGHT_CLIMB, ArmPose.FLIGHT_FOLD, ArmPose.FLIGHT_HANG, ArmPose.FLIGHT_LIFT,
            ArmPose.RAD_PALMS, ArmPose.RAD_BEAM, ArmPose.FORCE_HOLD, ArmPose.FORCE_RUN, ArmPose.FORCE_PARASOL,
            ArmPose.FORCE_CURL, ArmPose.FORCE_WEAVE, ArmPose.FORCE_RIDE,
            ArmPose.REGEN_KNITTING, ArmPose.REGEN_LIMP, ArmPose.REGEN_CATCH, ArmPose.REGEN_CHARGE, ArmPose.REGEN_STAND, ArmPose.REGEN_SLAP,
            ArmPose.SHIFT_CAT, ArmPose.SHIFT_GALLOP, ArmPose.SHIFT_TUCK, ArmPose.SHIFT_ROLL, ArmPose.SHIFT_BALL, ArmPose.SHIFT_BRISTLE, ArmPose.SHIFT_DIVE, ArmPose.SHIFT_RAM,
            ArmPose.MIND_DEEP, ArmPose.MIND_OFFER, ArmPose.MIND_ARMS_LENGTH, ArmPose.TELE_PUPPET,
            ArmPose.MATTER_MEASURE, ArmPose.MATTER_POINTS, ArmPose.MATTER_LINE, ArmPose.MATTER_DRAWN, ArmPose.MATTER_WIND, ArmPose.MATTER_RIDE, ArmPose.MATTER_CART, ArmPose.MATTER_SKATES, ArmPose.MATTER_BIG_WALK);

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
            case CRYO_COAT, FIRE_COAT, ELECTRO_COAT, EARTH_COAT, CRYO_MAIL, EARTH_MAIL ->
                    com.jayptucker.heroesevolved.conjure.ConjureMotion.body(pose, age);
            case QUAKE_PUNCH_DOWN, QUAKE_UPHEAVAL, QUAKE_BRACE, QUAKE_ROOT -> QuakeMotion.body(pose, age);
            case SONIC_CRY, SONIC_SCREAM, SONIC_PLUCK, SONIC_WALL, SONIC_SHOVE, SONIC_VAULT, SONIC_DIVE,
                    SONIC_GATHER, SONIC_RELEASE, SONIC_CUP, SONIC_HOWL, SONIC_LISTEN, SONIC_HUM, SONIC_HUSH, SONIC_CONDUCT, SONIC_SING, SONIC_AWAKEN,
                    SONIC_BRACED, SONIC_AHEAD, SONIC_FACE, SONIC_SHOUT, SONIC_ENCORE, SONIC_HOARSE, SONIC_TURN, SONIC_TURN_UP, SONIC_HANG, SONIC_SHOULDER,
                    SONIC_CHORD, SONIC_ANSWER, SONIC_STAMP, SONIC_PRESS, SONIC_RIDE, SONIC_LANDED, SONIC_CLAP, SONIC_STOMP, SONIC_SLAP, SONIC_BACK,
                    SONIC_LATE, SONIC_LATE_RIGHT, SONIC_SOFT, SONIC_LISTENING, SONIC_OFFBEAT -> SonicMotion.body(pose, age);
            case WIND_ARMS, SPEED_GUARD, SPEED_SPLIT, SPEED_LUNGE, SPEED_THROW, SPEED_ESCORT, SPEED_STILL, SPEED_FLURRY, SPEED_SKID_BACK, SPEED_SKID_LEFT, SPEED_SKID_RIGHT, SPEED_SKID_STOP, SPEED_AWAKEN, SPEED_WALL_RUN, SPEED_WALL_VAULT, SPEED_WALL_FLIP, SPEED_WIND, SPEED_OFF, SPEED_KICK_OFF, SPEED_GONE, SPEED_HUSH, SPEED_WEDGE, SPEED_CANT_STOP, SPEED_THROUGH, SPEED_LINE, SPEED_DIVE, SPEED_SHOULDER, SPEED_SNATCH, SPEED_RESCUE, SPEED_PASS_ON, SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT, SPEED_HAIRPIN, SPEED_ROUND, SPEED_CIRCLING, SPEED_TIGHT, SPEED_UP_TOP, SPEED_SWEEP_IN, SPEED_STOP, SPEED_SKIDDING, SPEED_DROP, SPEED_EASE, SPEED_BEHIND, SPEED_CLAP, SPEED_BLOWBACK, SPEED_ALL_OF_IT, SPEED_TOUCH, SPEED_TUMBLE, SPEED_JABS, SPEED_PASS_LEFT, SPEED_PASS_RIGHT, SPEED_SKID_BLOW, SPEED_UNDER, SPEED_TOO_SLOW -> SpeedMotion.body(pose, age);
            case FLIGHT_COIL, FLIGHT_BRACE, FLIGHT_ROLL, FLIGHT_CLAP, FLIGHT_CAST,
                    FLIGHT_LAND, FLIGHT_CALL, FLIGHT_LIFT, FLIGHT_UPPERCUT, FLIGHT_AWAKEN,
                    FLIGHT_STALL, FLIGHT_OUT, FLIGHT_CLIMB, FLIGHT_FOLD, FLIGHT_HANG, FLIGHT_LAUNCH, FLIGHT_BEAT,
                    FLIGHT_PULL, FLIGHT_BRAKE, FLIGHT_SPEND, FLIGHT_SKIM, FLIGHT_FLIP, FLIGHT_TURN, FLIGHT_HEEL, FLIGHT_RAKE, FLIGHT_STOOP -> FlightMotion.body(pose, age);
            case REGEN_MEND, REGEN_OFFER, REGEN_STREAM, REGEN_BRACE, REGEN_LEAP, REGEN_LAND, REGEN_EMBRACE, REGEN_PAYBACK,
                    REGEN_INJECT, REGEN_FLING, REGEN_DRAW, REGEN_PUMP, REGEN_HARDEN, REGEN_RISE, REGEN_COMPRESS, REGEN_DEFY,
                    REGEN_HOOK, REGEN_HAYMAKER, REGEN_HEADBUTT, REGEN_TACKLE, REGEN_GUARD, REGEN_AWAKEN,
                    REGEN_STRIKE, REGEN_STRIKE_LEFT, REGEN_KICK, REGEN_BARGE, REGEN_CHARGE, REGEN_STAMP, REGEN_GUARD_LEFT, REGEN_GUARD_RIGHT, REGEN_GUARD_LEG, REGEN_STAND, REGEN_BURSTS, REGEN_LIMP,
                    REGEN_LOOSE, REGEN_DROP, REGEN_CATCH, REGEN_KNITTING, REGEN_KNIT_ARM, REGEN_PUSH_OUT, REGEN_BOTTLE, REGEN_THROW, REGEN_SLAP, REGEN_EYES, REGEN_LEAVE, REGEN_TOUCH ->
                    RegenMotion.body(pose, age);
            case FAR_NOTHING, FAR_TAKE, FAR_BOTH, FAR_USE, FAR_OFFER, FAR_PUT, FAR_ARM, FAR_PASSING, FAR_THROW, FAR_HEAVE, FAR_PALM, FAR_LEAN,
                    FAR_PLOUGH, FAR_SLAP_ASIDE, FAR_FINGER, FAR_CLUB, FAR_CLAP_OPEN, FAR_CLAP, FAR_ENCORE, FAR_OVERHEAD, FAR_SWEEP, FAR_PULL,
                    FAR_BLADE, FAR_CATCH, FAR_CATCH_RUN, FAR_SEND, FAR_SEND_BACK, FAR_DROP, FAR_JUGGLE, FAR_ALL_OF_IT, FAR_ROW, FAR_JUMP, FAR_STEP,
                    FAR_LEVITATE, FAR_HAUL, FAR_HANG, FAR_SIT, FAR_ONE_FINGER, FAR_PIN, FAR_ROUND_UP, FAR_SPIKE, FAR_SKYFALL, FAR_PICKPOCKET,
                    FAR_LEAVE, FAR_LEND, FAR_HANDS_UP_ALL, FAR_HANDS_UP, FAR_UP_YOU_GET, FAR_CATCH_ME, FAR_THROWN, FAR_WEIGHTLESS, FAR_SWING,
                    FAR_RABBIT, FAR_STRETCH, FAR_HIGH_FIVE, FAR_SLAP, FAR_SLAP_TWO, FAR_FLICK, FAR_FEET, FAR_SCRUFF, FAR_ARMS_LENGTH, FAR_EIGHT,
                    FAR_LIMP, FAR_WRECK_LIFT, FAR_WRECK_TEAR, FAR_WRECK_ACROSS, FAR_WRECK_BACK, FAR_WRECK_CRUSH, FAR_WRECK_DOWN, FAR_STOP, FAR_CRADLE, KINETIC_AWAKEN -> KineticMotion.body(pose, age);
            case CRYO_JAB, CRYO_CROSS, CRYO_GROUND, CRYO_SPIN, CRYO_SURF, CRYO_LANCE, CRYO_SCULPT, CRYO_LOOM, CRYO_WEAVE,
                    CRYO_WHITEOUT, CRYO_PRISON, CRYO_SNAP, CRYO_SHATTER, CRYO_GUARD, CRYO_SHELTER, CRYO_STARS, CRYO_AWAKEN,
                    CRYO_BREATH, CRYO_CRACK, CRYO_TURN, CRYO_TOEPICK -> CryoMotion.body(pose, age);
            case ELECTRO_JAB, ELECTRO_CROSS, ELECTRO_CLAP, ELECTRO_SLAM, ELECTRO_STEP, ELECTRO_FLASH, ELECTRO_POINT,
                    ELECTRO_DRAW, ELECTRO_CAST, ELECTRO_STREAM, ELECTRO_LANCE, ELECTRO_CALL, ELECTRO_CUP, ELECTRO_GROUND,
                    ELECTRO_COIL, ELECTRO_RELEASE, ELECTRO_RIDE, ELECTRO_OVERCHARGE, ELECTRO_HAUL,
                    ELECTRO_REEL, ELECTRO_SHORT, ELECTRO_KEEP, ELECTRO_DRINK, ELECTRO_FEED, ELECTRO_FLASH_ON, ELECTRO_JUMP,
                    ELECTRO_WIRE, ELECTRO_TRAIL, ELECTRO_BECOME, ELECTRO_REFORM, ELECTRO_AWAKEN -> com.jayptucker.heroesevolved.electro.ElectroMotion.body(pose, age);
            case FORCE_CROSS, FORCE_SIDESTEP, FORCE_FLIP, FORCE_SHIELD, FORCE_PUSH, FORCE_BUILD, FORCE_BUBBLE,
                    FORCE_CRUSH, FORCE_NOVA, FORCE_AWAKEN, OPTICAL_VEIL, OPTICAL_SPLIT, OPTICAL_DISPERSE,
                    FORCE_HOLD, FORCE_GIVE, FORCE_KNOCKED, FORCE_RUN, FORCE_SET, FORCE_SORE, FORCE_PARASOL, FORCE_DRAW, FORCE_THROW, FORCE_LIFT,
                    FORCE_STAMP, FORCE_SHOVE, FORCE_HANDBACK, FORCE_FOLD, FORCE_CURL, FORCE_GATHER, FORCE_CLOSE, FORCE_FIST, FORCE_CLEAR,
                    FORCE_QUIET, FORCE_STEPS, FORCE_RIDE, FORCE_WEAVE, FORCE_ROUND, FORCE_GOES, FORCE_FAN, FORCE_DOOR, FORCE_SHIN ->
                    com.jayptucker.heroesevolved.invisibility.ForceMotion.body(pose, age);
            case MIMIC_TOUCH, MIMIC_SHIFT, MIMIC_LASH, MIMIC_SURGE, MIMIC_CALM, MIMIC_ABSORB, MIMIC_SENSE, MIMIC_OPEN, MIMIC_AWAKEN, MIMIC_NOTHING, MIMIC_KEEP,
                    MIMIC_PUSH, MIMIC_BOW, MIMIC_LOB, MIMIC_THREE, MIMIC_SPIT, MIMIC_FANGS, MIMIC_BURST, MIMIC_ELSEWHERE, MIMIC_CLIMB, MIMIC_ROAR, MIMIC_RAM,
                    MIMIC_THREAD, MIMIC_LISTEN, MIMIC_BELOW, MIMIC_BRUSH, MIMIC_LEND, MIMIC_KNEW, MIMIC_PICK, MIMIC_WITH, MIMIC_COMES_DOWN, MIMIC_LANDED,
                    MIMIC_KEEPS_UP, MIMIC_ROUND, MIMIC_GUARD, MIMIC_BOTH_ARMS, MIMIC_RETURN, MIMIC_EACH, MIMIC_AT_ONCE, MIMIC_DOWN, MIMIC_AHEAD, MIMIC_EVERYONE,
                    MIMIC_QUIET, MIMIC_SIMON, MIMIC_PASS, MIMIC_REMEMBER, MIMIC_THEIRS, MIMIC_OWN, MIMIC_STEPS, MIMIC_MIRROR_STEP, MIMIC_AWAY, MIMIC_AFTER_YOU,
                    MIMIC_FOLDED, MIMIC_JINX, MIMIC_BELL, MIMIC_WORK, MIMIC_YAWN, MIMIC_SLAP, MIMIC_SPOT, MIMIC_PLAIT, MIMIC_DRIVE, MIMIC_SOUL -> MimicMotion.body(pose, age);
            case VIBE_PALM, VIBE_CROSS, VIBE_KICK, VIBE_GROUND, VIBE_SIDESTEP, VIBE_HOP, VIBE_STEP, VIBE_READ, VIBE_GUARD,
                    VIBE_CHANNEL, VIBE_OPEN, VIBE_LOCK, VIBE_RIFT, VIBE_AWAKEN, VIBE_BLAST, VIBE_REVERB,
                    VIBE_STREAM, VIBE_PUNCH, VIBE_RETURN,
                    VIBE_SLAM, VIBE_SHOULDER, VIBE_WIDE, VIBE_POINT, VIBE_LEAP, VIBE_FIST, VIBE_PLANT, VIBE_SCOOP, VIBE_STRIDE, VIBE_KNOCK,
                    VIBE_REACH, VIBE_DIVE, VIBE_LISTEN, VIBE_WIND, VIBE_BRUSH, VIBE_HANG, VIBE_UPTURN, VIBE_SCATTER, VIBE_FEEDBACK, VIBE_DEAF, VIBE_LAND,
                    VIBE_MARK -> com.jayptucker.heroesevolved.vibe.VibeMotion.body(pose, age);
            case TELE_READ, TELE_LISTEN, TELE_MEMORY, TELE_PERSUADE, TELE_COMMAND, TELE_HIVE, TELE_PUPPET, TELE_WEAVE, TELE_AWAKEN,
                    MIND_LOOK, MIND_DEEP, MIND_LOOK_DOWN, MIND_BRUSH, MIND_EYE, MIND_KNEW, MIND_LEAN_LEFT, MIND_LEAN_RIGHT, MIND_LEAN_BACK, MIND_WHAT,
                    MIND_PLUCK, MIND_PLUCK_TWO, MIND_SCOOP, MIND_LIFT, MIND_SOOTHE, MIND_CATCH,
                    MIND_GIVE, MIND_PRESS_IN, MIND_SPRINKLE, MIND_TOSS, MIND_BECKON, MIND_PASS_ON, MIND_OFFER, MIND_SELF, MIND_NOISE,
                    MIND_LINK, MIND_GATHER, MIND_BIRD, MIND_THIS_WAY, MIND_HUSH, MIND_DUCK,
                    MIND_STEP_IN, MIND_ARMS_LENGTH, MIND_STRING_BLOW, MIND_WINGS, MIND_ON_YOU_GO, MIND_LET_GO, MIND_ONE_SECOND, MIND_EVERYONE,
                    MIND_TAP, MIND_PALM, MIND_WRIST, MIND_WORD -> TeleMotion.body(pose, age);
            case TIME_HALT, TIME_SNAP, TIME_PLANT, TIME_RECALL, TIME_WIND, TIME_FRAME, TIME_THROW, TIME_DRAW, TIME_TURN,
                    TIME_CRUSH, TIME_BLINK, TIME_TAKE, TIME_PALM, TIME_LOW, TIME_SLIPPED, TIME_COUNTER, TIME_GIVE,
                    TIME_THIRTEENTH, TIME_ROUND_CUT, TIME_FAINT, TIME_GRIP, TIME_HANG, TIME_BACKFALL, TIME_BACKPEDAL,
                    TIME_SWAP, TIME_REACH, TIME_FEED, TIME_RIDE, TIME_FACE_OFF, TIME_THOUGHT,
                    TIME_STILL, TIME_SPLIT, TIME_KNEEL, TIME_KNELT, TIME_SLIP, TIME_EXECUTE -> com.jayptucker.heroesevolved.time.TimeMotion.body(pose, age);
            case EARTH_STANCE, EARTH_LIFT, EARTH_STRIKE, EARTH_STOMP, EARTH_RAISE, EARTH_WALL, EARTH_SHOVE, EARTH_HEAVE,
                    EARTH_SLAM, EARTH_CLAW, EARTH_GAUNTLET, EARTH_SURF, EARTH_LISTEN, EARTH_CRUSH, EARTH_TENT, EARTH_SLIDE_LEFT,
                    EARTH_SLIDE_RIGHT, EARTH_SINK, EARTH_AWAKEN, DENSITY_BRACE, DENSITY_BURST,
                    DENSITY_PRESS, DENSITY_CLOSE,
                    DENSITY_GRASP -> com.jayptucker.heroesevolved.phasing.GeoMotion.body(pose, age);
            case WATER_WHIP, WATER_HEAVE, WATER_OCTOPUS, WATER_BURST, WATER_SURF, WATER_LEAP, WATER_CALL,
                    WATER_LASH, WATER_BACKHAND, WATER_DAGGERS, WATER_WHEEL, WATER_FLOW, WATER_VAULT,
                    WATER_PUSH, WATER_RAISE, WATER_HEAL,
                    WATER_SEND, WATER_GATHER, WATER_CATCH, WATER_LIFT, WATER_LAY, WATER_FLUNG, WATER_TOWED, WATER_LEGS, WATER_TIDE, WATER_LOW,
                    WATER_AWAKEN -> com.jayptucker.heroesevolved.hydro.HydroMotion.body(pose, age);
            case RAD_CUP, RAD_PALMS, RAD_FLARE, RAD_GRIP, RAD_RAISE, RAD_POINT, RAD_LAUNCH, RAD_DIVE,
                    RAD_AWAKEN, RAD_OPEN, RAD_HOLD_IN, RAD_SAG, RAD_BEAM, RAD_DOWN, RAD_FINGER, RAD_COIL, RAD_BOUND, RAD_LET_DOWN, RAD_LAND,
                    RAD_THROW_OPEN, RAD_BELL, RAD_GIVE_HERE, RAD_SWEEP, RAD_JAB, RAD_REACH_IN, RAD_THROW, RAD_DROP, RAD_LEAVE, RAD_SWALLOW,
                    RAD_STEADY, RAD_KNEES, RAD_PUSH, RAD_SLAP, RAD_BOTH, RAD_SHIN, RAD_SIDE_LEFT, RAD_SIDE_RIGHT, RAD_TAKE -> com.jayptucker.heroesevolved.radiation.RadMotion.body(pose, age);
            case FIRE_JAB, FIRE_CROSS, FIRE_KICK, FIRE_SWEEP_KICK, FIRE_STEP, FIRE_FLIP, FIRE_PALM, FIRE_LASH, FIRE_FORGE,
                    FIRE_RELEASE, FIRE_BREATH, FIRE_SHEPHERD, FIRE_CAUTERIZE, FIRE_SUN, FIRE_SWEEP, FIRE_DIVE, FIRE_RISE,
                    PYRO_INHALE, PYRO_PUFF, PYRO_HOLD, PYRO_SNUFF, PYRO_LID, PYRO_WIDE, PYRO_SNATCH, PYRO_LOWRUN, PYRO_THROWN, PYRO_RUNAWAY, PYRO_PUFFED,
                    FIRE_AWAKEN -> com.jayptucker.heroesevolved.pyro.PyroMotion.body(pose, age);
            case SHIFT_STUDY, SHIFT_SWEEP, SHIFT_LUNGE, SHIFT_TOUCH, SHIFT_SHED, SHIFT_REFLECT, SHIFT_GUARD, SHIFT_SLAM,
                    SHIFT_NIGHTMARE, SHIFT_AWAKEN,
                    SHIFT_FIT, SHIFT_CLUB, SHIFT_CLUB_LEFT, SHIFT_CLAW, SHIFT_CLAW_LEFT, SHIFT_TENTACLE, SHIFT_TENTACLE_LEFT, SHIFT_REEL, SHIFT_BACKHAND, SHIFT_CLEVER, SHIFT_THROW, SHIFT_LEAP, SHIFT_LAND, SHIFT_CAT, SHIFT_GALLOP, SHIFT_KICK, SHIFT_FLAP, SHIFT_TUCK, SHIFT_ROLL,
                    SHIFT_BALL, SHIFT_BRISTLE, SHIFT_BITE, SHIFT_BUTT, SHIFT_SHRIEK, SHIFT_DIVE, SHIFT_RAM, SHIFT_CALL, SHIFT_LEND, SHIFT_MENAGERIE, SHIFT_APEX, SHIFT_PAW, SHIFT_RAKE, SHIFT_HOOF, SHIFT_TAIL, SHIFT_BEAR, SHIFT_SMALL, SHIFT_SMALL_LEFT, SHIFT_SMALL_RIGHT ->
                    com.jayptucker.heroesevolved.shapeshift.ShapeMotion.body(pose, age);
            case MATTER_AWAKEN, MATTER_FORM, MATTER_FLICK, MATTER_RAISE, MATTER_STRIDE, MATTER_CALL, MATTER_MEASURE, MATTER_POINTS,
                    MATTER_LINE, MATTER_SEEN, MATTER_LOOK_THERE, MATTER_TURN, MATTER_PLATE, MATTER_LAY, MATTER_PUT, MATTER_SET, MATTER_LOCK,
                    MATTER_HANG, MATTER_UNDERFOOT, MATTER_STEP, MATTER_SLAM, MATTER_UNDER, MATTER_SHOULDER, MATTER_DISC, MATTER_LONG, MATTER_THREE,
                    MATTER_PARRY, MATTER_FAN, MATTER_BIG_DISC, MATTER_DRAWN, MATTER_LET_GO, MATTER_BOWL, MATTER_TOES, MATTER_WIND, MATTER_BOUNCED,
                    MATTER_BOUND, MATTER_SHOVE, MATTER_RAISES, MATTER_UNFOLDS, MATTER_BALLISTA, MATTER_RIDE, MATTER_CART, MATTER_SKATES, MATTER_ROLLS_IN,
                    MATTER_HANDS_OVER, MATTER_POCKET, MATTER_DRAWINGS, MATTER_HUT, MATTER_CRADLE, MATTER_DOORWAY, MATTER_PLATES_ON, MATTER_KALEIDO,
                    MATTER_GATHERS, MATTER_FIST_RIGHT, MATTER_FIST_LEFT, MATTER_BIG_LEAP, MATTER_BIG_CHARGE, MATTER_BIG_VOLLEY, MATTER_BIG_WALK,
                    MATTER_FALLS_APART, MATTER_HAMMER, MATTER_SAW, MATTER_SPANNER, MATTER_CREEPER, MATTER_SLIDING_DOOR, MATTER_JACK, MATTER_NOTHING,
                    MATTER_FRAMES, MATTER_HOISTS, MATTER_BRINGS_DOWN, MATTER_SHELL, MATTER_ROOF -> com.jayptucker.heroesevolved.assembly.AssemblyMotion.body(pose, age);
            case END_SPENT, END_SPENT_UP, END_HUNG -> com.jayptucker.heroesevolved.endgame.SpentMotion.body(pose, age);
            case END_ONSET, END_HURLED, END_BRACED, END_WITNESS, END_STAYS, END_BACKSTAB, END_PARTING -> com.jayptucker.heroesevolved.endgame.UndoneMotion.body(pose, age);
            case END_COMES, END_GOES, END_TELLS, END_HEARS, END_SITS, END_MARKS, END_RAGES, END_LAST,
                    END_TALLY, END_HOPES, END_THINKS, END_BREAKS, END_OFFERS -> com.jayptucker.heroesevolved.endgame.TriesMotion.body(pose, age);
            case END_STAB, END_THROWN, END_WOUNDED, END_FLINCH, END_RESIST, END_RISE, END_RUSH, END_TEND, END_STEADY, END_STAND_BY,
                    END_LIMP, END_CLING, END_DIG_IN, END_HALT, END_SWEPT -> com.jayptucker.heroesevolved.endgame.LastCutMotion.body(pose, age);
            case KATANA_KESA, KATANA_KIRIAGE, KATANA_YOKO, KATANA_KARATAKE, KATANA_TSUKI, KATANA_DRAW,
                    KATANA_SHEATHE -> com.jayptucker.heroesevolved.sword.KatanaMotion.body(pose, age);
            case AURORA_PULL, AURORA_REEL, AURORA_FLING, AURORA_KNEE, AURORA_PUSH, AURORA_SLIDE, AURORA_SLIDE_LEFT,
                    AURORA_SLIDE_RIGHT, AURORA_AIM, AURORA_STORM, AURORA_RING, AURORA_GATHER, AURORA_LEAP, AURORA_HOVER,
                    AURORA_ANCHOR, AURORA_FIELD, AURORA_DOME, AURORA_WHIP, AURORA_WHIP_BACK, AURORA_CRACK, AURORA_CAST,
                    AURORA_SWING, AURORA_THROW, AURORA_SPIN, AURORA_GUARD, AURORA_SLAM, AURORA_CALL, AURORA_JAB,
                    AURORA_CROSS, AURORA_KICK, AURORA_SWEEP, AURORA_BACKFLIP, AURORA_AWAKEN -> com.jayptucker.heroesevolved.aurora.AuroraMotion.body(pose, age);
            case SUN_DRAW, SUN_DRAW_OFF, SUN_GATHER, SUN_AIM, SUN_BLAST, SUN_BLAST_HOLD, SUN_FAN, SUN_HOLSTER,
                    SUN_BEAM, SUN_SWEEP, SUN_SLASH, SUN_FLASH, SUN_FLASH_HOLD, SUN_COVER, SUN_THROW, SUN_CALL, SUN_STEER,
                    SUN_PRISM, SUN_PRISM_HOLD, SUN_SHIELD, SUN_GIVE, SUN_CRESCENT, SUN_STEP, SUN_HOVER, SUN_DRINK,
                    SUN_ARRAY, SUN_ZENITH, SUN_AWAKEN -> com.jayptucker.heroesevolved.sunborn.SunbornMotion.body(pose, age);
            case BLUE_OFFER, BLUE_CLASP, BLUE_CLASP_OFF, BLUE_PART, BLUE_PART_OFF -> com.jayptucker.heroesevolved.combo.TrueBlueMotion.body(pose, age);
            case WW_CUT_DOWN, WW_CUT_UP, WW_CUT_ACROSS, WW_CUT_UNDER, WW_CUT_LOW, WW_DASH, WW_ONE_CUT, WW_THROW,
                    WW_STEP, WW_COUNTER, WW_SHEATHE, WW_SHEATHE_ON, WW_SHEATHE_ONE, WW_SHEATHE_HANG, WW_LEAP,
                    WW_SHOVE, WW_EXILE_HOLD, WW_EXILE_OUT, WW_EXILE_DOWN, WW_CARRY, WW_CATCH, WW_RAISE, WW_DRAW_OUT,
                    WW_HEAVE, WW_CLAP, WW_WALK_IN, WW_WALK_OUT, WW_HAND, WW_SKIP, WW_SHATTERPOINT, WW_BROKEN,
                    WW_SWORD_OUT, WW_SWORD_BACK, WW_HEAVY, WW_REND, WW_WORLDCUT, WW_CHOOSE, WW_GUARD, WW_PLANT,
                    WW_CAGE, WW_SELF, WW_DOORS, WW_CIRCLE, WW_CROSSROADS, WW_POCKET, WW_AWAKEN, WW_KEY, WW_KEY_HELD, WW_KEY_PULL -> com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion.body(pose, age);
            case RELIC_HILT, RELIC_NEEDLE, RELIC_LENS, RELIC_LAMP -> com.jayptucker.heroesevolved.relic.RelicMotion.body(pose, age);
            case RS_FLYBY, RS_ELBOW, RS_UNDER, RS_OVER, RS_LINE, RS_SWING_RIGHT, RS_SWING_LEFT, RS_SWEEP, RS_FLING_RIGHT, RS_FLING_LEFT, RS_BRACE,
                    RS_STOP, RS_LEAN, RS_HANG, RS_MEET, RS_HOLD, RS_RESUME, RS_WAKE, RS_OPEN, RS_CURL, RS_LUNGE, RS_PUSH, RS_LET_GO, RS_THROW,
                    RS_CARRY, RS_SLAM, RS_STAND, RS_PALM, RS_SHOULDER, RS_LOW, RS_LATE, RS_COUNTER, RS_DOPPLER, RS_VANISH, RS_CARRYING, RS_TAKE,
                    RS_ESCAPE, RS_PAST_RED, RS_EXPOSE, RS_AWAY, RS_RING, RS_CLAP, RS_WAVE_ON, RS_AWAKEN, RS_LOOK_UP, RS_NO, RS_CRADLE -> com.jayptucker.heroesevolved.redshift.RedshiftMotion.body(pose, age);
            case RB_TOUCH, RB_TOUCH_OFF, RB_TOUCH_BOTH, RB_GLASS, RB_CATCH, RB_SLOW, RB_TOO_LATE, RB_DRAG, RB_SHIELD, RB_LEND, RB_COVER, RB_SCARF, RB_HOLDS, RB_GIVES, RB_TAKE, RB_BESIDE, RB_FLOOR, RB_PASSES, RB_TO_RIGHT, RB_TO_LEFT, RB_QUAKE -> com.jayptucker.heroesevolved.reborn.RebornMotion.body(pose, age);
            case HEAVY_GRAB, HEAVY_HEAVE, HEAVY_SNATCH, HEAVY_SCOOP, HEAVY_GENTLE, HEAVY_ARMLOCK, HEAVY_SLAB,
                    HEAVY_TWO, HEAVY_CARRY_ONE, HEAVY_CARRY_BOTH, HEAVY_CARRY_OVER, HEAVY_THROW, HEAVY_THROW_BIG,
                    HEAVY_SHOVE, HEAVY_SPIN, HEAVY_SPIN_OUT, HEAVY_SPIKE, HEAVY_ROLL_OUT, HEAVY_SET, HEAVY_HIP,
                    HEAVY_SINK, HEAVY_LEAP, HEAVY_FALL, HEAVY_LAND, HEAVY_KNEES, HEAVY_ELBOW, HEAVY_PIN,
                    HEAVY_BARGE, HEAVY_BARGE_END, HEAVY_PUSH, HEAVY_UNDER_ARM, HEAVY_READY, HEAVY_CAUGHT,
                    HEAVY_SHIELD, HEAVY_PLOUGH, HEAVY_ROOF, HEAVY_SQUEEZE, HEAVY_FOREARM, HEAVY_RIBS, HEAVY_OVER,
                    HEAVY_CLUB, HEAVY_CLUB_BACK, HEAVY_BOOT, HEAVY_SLIP, HEAVY_TUCK, HEAVY_LEAN, HEAVY_SUPLEX,
                    HEAVY_GIVE, HEAVY_PUNT, HEAVY_HAUL, HEAVY_RUG, HEAVY_CLAP, HEAVY_HOUSE, HEAVY_CLIMB, HEAVY_RIDE,
                    HEAVY_ONE_MORE, HEAVY_BUCKLED, HEAVY_SHRUG, HEAVY_HEAP, HEAVY_ULT_SWING, HEAVY_ULT_SKY,
                    HEAVY_ULT_HANDS, HEAVY_AWAKEN -> com.jayptucker.heroesevolved.heavyweight.HeavyweightMotion.body(pose, age);
            case SHADE_SIT_UP, SHADE_BLINK, SHADE_DIVE, SHADE_DROP, SHADE_UNDER, SHADE_COME_UP, SHADE_COME_UP_RUN, SHADE_BOTH,
                    SHADE_TAP, SHADE_TRIP, SHADE_REACH, SHADE_WAIT, SHADE_SNAP, SHADE_POUNCE, SHADE_LAND, SHADE_CATCH_ARM,
                    SHADE_GRAB, SHADE_PULL, SHADE_TREAD, SHADE_SET, SHADE_CATCH, SHADE_CLOSE, SHADE_DUSK, SHADE_LET_GO,
                    SHADE_CLOSE_RUN, SHADE_COVER_EYES, SHADE_TAKE, SHADE_SET_DOWN, SHADE_THROW, SHADE_JAWS, SHADE_JAWS_SHUT,
                    SHADE_ANTLERS, SHADE_OWL, SHADE_CURL, SHADE_HERON, SHADE_JAB, SHADE_CROSS, SHADE_LIFT, SHADE_SCYTHE,
                    SHADE_DUCK, SHADE_UPPERCUT, SHADE_TURNABOUT, SHADE_SHADOWLESS, SHADE_STAMP, SHADE_PICK, SHADE_AHEAD,
                    SHADE_BECKON, SHADE_COVER_FRIEND, SHADE_LOW_SUN, SHADE_LOW_SUN_SHUT, SHADE_CUT, SHADE_FALLS,
                    SHADE_WALKS_AWAY, SHADE_CUP, SHADE_OPEN_HANDS, SHADE_GOOD_NIGHT, SHADE_AWAKEN -> com.jayptucker.heroesevolved.shade.ShadeMotion.body(pose, age);
            case OG_SHAKE, OG_SLAP, OG_SOW, OG_FEED, OG_SOW_THROW, OG_SCATTER, OG_PRESS, OG_REACH, OG_COIL, OG_TRIP,
                    OG_BEND_DOWN, OG_WRAP, OG_HAUL, OG_KNOT, OG_GATHER, OG_SPRING, OG_PASS, OG_PLUCK, OG_PICK,
                    OG_STOMP, OG_LANDED, OG_RAISE, OG_TRAIL, OG_BOWER, OG_CANE, OG_DRAW, OG_HOLLOW, OG_HEAVE,
                    OG_RIDE_UP, OG_LEAP, OG_QUILLS, OG_MAST, OG_WILD, OG_BURST_OUT, OG_WOODEN, OG_STEP_OUT,
                    OG_STEP_ON, OG_DRIFT, OG_WHIP, OG_WHIP_BACK, OG_SNAP_BACK, OG_SWEEP, OG_SWAY, OG_SWAY_LEFT,
                    OG_SWAY_RIGHT, OG_BACKBEND, OG_PALMS, OG_ARISE, OG_TRAP, OG_CALL_UP, OG_AWAKEN -> com.jayptucker.heroesevolved.overgrowth.OvergrowthMotion.body(pose, age);
            case ENT_HEEL, ENT_BACKHAND, ENT_PALMS, ENT_LOW, ENT_CUT, ENT_INSIDE, ENT_ALONG, ENT_PRINT, ENT_KEEP, ENT_VAULT,
                    ENT_TRAIL, ENT_QUIET, ENT_BACK, ENT_CATCH, ENT_CAUGHT, ENT_SHIELD, ENT_SOFTEN, ENT_SNATCH, ENT_STAND_IN,
                    ENT_SHAKE, ENT_KNOCK, ENT_LEAN, ENT_STOMP, ENT_THROUGH, ENT_HOOK, ENT_THROW, ENT_KICK, ENT_SCRAPE,
                    ENT_WALK, ENT_SCATTER, ENT_SHOULDER, ENT_TAKE, ENT_TRIP, ENT_PALM_DOWN, ENT_KNEEL, ENT_CAVE, ENT_STRIDE,
                    ENT_WALL, ENT_POINT, ENT_HOLD_OUT, ENT_CRUMBLE, ENT_SHAKE_OUT, ENT_HEART, ENT_WAIT, ENT_ONE_FINGER,
                    ENT_OPEN_HAND, ENT_FIST, ENT_EVERYTHING, ENT_NOTHING, ENT_GOOD, ENT_GIVE, ENT_GREY, ENT_KNEES, ENT_STATUE,
                    ENT_CLIMB, ENT_AWAKEN -> com.jayptucker.heroesevolved.entropy.EntropyMotion.body(pose, age);
            case DUP_STEP_OUT, DUP_POINT, DUP_SEND, DUP_LEAVE, DUP_LET_GO, DUP_STEP_UP, DUP_UNDER, DUP_UNDER_HELD, DUP_CHARGE,
                    DUP_TOGETHER, DUP_TOGETHER_LATE, DUP_LIFT, DUP_THROW, DUP_HEAVE, DUP_HEELS, DUP_LINE, DUP_SWEEP, DUP_MEET,
                    DUP_CHANGE, DUP_LOOK, DUP_TWO_WAYS, DUP_SHUFFLE, DUP_HOME, DUP_FOLDING, DUP_FOLDED, DUP_STAIR, DUP_BENT,
                    DUP_PUSHED, DUP_SHOVE, DUP_RING, DUP_WALKING, DUP_NET, DUP_SIT, DUP_ASLEEP, DUP_KEEP, DUP_JAB, DUP_HOOK,
                    DUP_HAND_ON, DUP_HEEL, DUP_LOW, DUP_SIDE_LEFT, DUP_SIDE_RIGHT, DUP_LEG_UP, DUP_VAULT, DUP_LADDER, DUP_WALL,
                    DUP_SHARES, DUP_TAKE, DUP_CATCH, DUP_NOW, DUP_HOUSE, DUP_BESIDE, DUP_FIVE, DUP_TALL, DUP_CHAIN, DUP_PILE,
                    DUP_ARMS, DUP_PLUS, DUP_AWAKEN -> com.jayptucker.heroesevolved.duplication.DuplicationMotion.body(pose, age);
            case MIRAGE_SHOW, MIRAGE_DRIVE, MIRAGE_SKY, MIRAGE_HERD, MIRAGE_TALL, MIRAGE_LEAD, MIRAGE_HUSH, MIRAGE_POINT, MIRAGE_BOTH, MIRAGE_STIR,
                    MIRAGE_FRONT, MIRAGE_HOUSE, MIRAGE_PAINT, MIRAGE_PIT, MIRAGE_TAKE, MIRAGE_CLAP, MIRAGE_CLAP_RUN, MIRAGE_PRESS,
                    MIRAGE_JAB, MIRAGE_LOOK, MIRAGE_HAMMER, MIRAGE_LOW, MIRAGE_DODGE, MIRAGE_COUNTER, MIRAGE_IDLE,
                    MIRAGE_DARE, MIRAGE_FACE, MIRAGE_HEAT, MIRAGE_LIGHT, MIRAGE_LAVA, MIRAGE_FATA, MIRAGE_NOTHING, MIRAGE_SAFE, MIRAGE_FINE,
                    MIRAGE_AWAKEN -> com.jayptucker.heroesevolved.mirage.MirageMotion.body(pose, age);
            default -> BodyPose.NONE;
        };
    }

    /** The same for this body: less while it crouches, and none while a carry poses it, as its arms then ignore the gesture too. */
    public static BodyPose body(LivingEntity body, ArmPose pose, float age) {
        if (pose == null || carrying(body)) return BodyPose.NONE;
        BodyPose own = body(pose, age);
        // One that goes to the world's left or right, for somebody whose main hand's the other one.
        if ((TeleMotion.sided(pose) || com.jayptucker.heroesevolved.assembly.AssemblyMotion.sided(pose)) && body.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) own = own.mirrored();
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
