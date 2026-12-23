package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Every number the server and the drawing share: when a hand closes, when a load is up, how far a blow goes with what is
 * on your back, and where each thing sits on a body. The server hurts on the tick the last slab lands.
 */
public final class HeavyweightGeometry {
    private HeavyweightGeometry() {}

    // ---- Weights

    /** How much a body can hold at each stage of growth ({@code NewPowers.growth}). */
    private static final int[] HOLDS = {2, 4, 6, 8};
    public static int capacity(int growth) { return HOLDS[Math.clamp(growth, 0, 3)]; }
    /** What one weight adds to a blow, and to the width of a dent; what it takes from a leap. */
    public static final double BLOW = .15, DENT = .1, LEAP = .1;
    /** What a weight takes from a walk, from a jump's height, and from a turn; at {@link #ROOTED} nothing knocks you back. */
    public static final double WALK = .045, JUMP = .1, TURN = .045;
    public static final int ROOTED = 4;
    /** On a dent's seed: only the ground, no slabs. */
    public static final int BARE = 128;
    /** How wide a patch of dark {@code weight} held up throws round whoever holds it, at noon too ({@code shade/Shadows}). */
    public static double throwsDark(int weight) { return weight <= 0 ? 0 : .8 + .32 * Math.min(6, weight); }
    /** How many ticks a loaded body takes to get up to speed, for each weight. */
    public static final int START = 3;
    /** Light on Your Feet: how long, how much faster, and how much harder the push off the ground (twice as high). */
    public static final int LIGHT_TICKS = 40;
    public static final double LIGHT_SPEED = .5, LIGHT_JUMP = .42;

    // ---- Take Hold: hands on it, then up

    public static final double GRAB_REACH = 4, SNATCH_REACH = 5, SCOOP_REACH = 3.2;
    /** Ticks from the press until the hands close, until it leaves the ground, and until it is home on the shoulder. */
    public static final int GRIPS = 3, LIFTS = 5, RISES = 8;
    /** The held pull: until something big comes loose, and until it is overhead. */
    public static final int STRAINS = 15, HEAVES = 11;
    /** The biggest thing a quick pull brings up. */
    public static final int QUICK_WEIGHT = 2;
    /** A foe who is a player: the longest you hold them, what a press of Jump takes off, and how long they are left alone after. */
    public static final int PLAYER_HELD = 40, PLAYER_KICK = 10, PLAYER_FREE = 200;
    /** A creature that isn't let go of wriggles out after this long. */
    public static final int FOE_HELD = 400;
    /** The slab out from under a boss, at most this often. */
    public static final int BOSS_AGAIN = 200;

    // ---- Hurl

    /** The throw leaves the hands on this tick; from overhead, on this one; the shove lands on this one. */
    public static final int THROWS = 3, THROWS_BIG = 5, SHOVES = 2;
    public static final double THROW_SPEED = 1.35, STRAIGHT_SPEED = 2.4, STRAIGHT_RANGE = 48, SHOVE_REACH = 3.6;
    public static final double THROW_GRAVITY = .05;
    /** A swing: ticks a turn takes at first and at its fastest, how many turns until then, and how far out it reaches. */
    public static final int TURN_SLOW = 18, TURN_FAST = 9, TURNS = 3;
    public static final double WHIRL_REACH = 3, ROUND_REACH = 4;
    /** How far round a swing has gone, in radians, {@code age} ticks in: slow at first, quicker for {@link #TURNS} turns, then steady. */
    public static double whirl(double age) {
        double slow = Math.PI * 2 / TURN_SLOW, fast = Math.PI * 2 / TURN_FAST, until = TURNS * (TURN_SLOW + TURN_FAST) / 2.0;
        double k = Math.min(age, until);
        return slow * k + (fast - slow) * k * k / (2 * until) + Math.max(0, age - until) * fast;
    }
    /** Where what is swung round is, from {@code feet}: at arm's length, a little low, dipping as it comes round the front. */
    public static Vec3 swung(Vec3 feet, float yaw, double age, double reach) {
        double a = whirl(age), out = Math.min(1, age / 6) * (reach - .9) + .5;
        return feet.add(CarryGeometry.rotate(new Vec3(-Math.sin(a) * out, 1.02 - .16 * Math.cos(a), Math.cos(a) * out), yaw));
    }
    public static final double ROLL_SPEED = 1.05, ROLL_RANGE = 18;

    // ---- Come Down

    public static final double LEAP_RANGE = 12, LONG_RANGE = 40, LOW_RANGE = 14, LAND_RADIUS = 3.5;
    public static final int LEAPS = 3, SINKS = 10, SINK_FULL = 26, PIN_TICKS = 60;
    /** How long a leap is in the air: longer the farther, never a float. */
    public static int airTime(double distance) { return (int) Math.clamp(8 + distance * .55, 9, 30); }
    /** How high its arc goes over the straight line. */
    public static double arc(double distance) { return Math.clamp(2 + distance * .22, 2.5, 10); }

    // ---- Barge

    public static final double BARGE_RANGE = 8, BARGE_SPEED = .95, BARGE_WIDTH = 1.35;
    public static final int BARGE_STEPS = 9, BARGE_LONGEST = 100, PUSHES = 14;

    // ---- Got It

    public static final int CATCH_TICKS = 20, SQUEEZES = 4;
    public static final double ROOF_RADIUS = 3;

    // ---- Grappler style

    public static final double STRIKE_REACH = 3.2, SLIP_RANGE = 4;
    /** Past this many weights a dodge is a lean. */
    public static final int LEANS = 4;

    // ---- One More

    /** Buckled for this long, and this much more for each second held past the end. */
    public static final int BUCKLED = 60, BUCKLED_MORE = 20;
    public static final double BUCKLE_RADIUS = 4;

    // ---- Getting around and the tree

    public static final int HOLDS_STAY = 600, GO_WITH_IT = 40, ABOARD_RANGE = 120;
    public static final double WAVE_HEIGHT = 1.8;
    public static final int GROUND_BACK = 400;
    public static final int ROAD_STAYS = 200, ROAD_HEIGHT = 2;
    public static final double PUNT_RANGE = 24;
    /** Carry This: how long it stands there holding it. */
    public static final int GIVEN_TICKS = 80;

    // ---- Pull the Rug: fingers under it, the pull, the whip, and the wave out along it

    public static final int RUG_PULLS = 9, RUG_WHIPS = 20, RUG_TICKS = 44;
    public static final double RUG_LENGTH = 20, RUG_HALF = 3;
    /** How far along the rug the wave's crest is, {@code age} ticks in; negative before it is whipped. */
    public static double wave(double age) { return (age - RUG_WHIPS) * RUG_LENGTH / (RUG_TICKS - RUG_WHIPS); }

    // ---- Is That All?: the ground sags, closes over, and is thrown

    public static final int HEAP_CLOSES = 44, HEAP_STANDS = 66, HEAP_THROWS = 74;
    public static final double HEAP_RADIUS = 7;
    /** How deep the bowl has sunk, 0 to 1. */
    public static double sag(double age) { double k = Math.clamp(age / 26, 0, 1); return k * k * (3 - 2 * k) * (1 - Math.clamp((age - HEAP_STANDS) / 6, 0, 1)); }

    // ---- The three Supers

    public static final int SWING_LIFTS = 22, SWING_ROUND = 20, SWING_LANDS = 66;
    public static final double SWING_REACH = 9, SWING_LINE = 12;
    /** Where the swung thing points round the body, in radians from straight ahead, {@code age} ticks in. */
    public static double swing(double age) { double k = Math.clamp((age - SWING_LIFTS) / SWING_ROUND, 0, 1); return -Math.PI * 2 * k * k * (3 - 2 * k); }
    public static final int SKY_LIFTS = 16, SKY_TICKS = 160;
    public static final double SKY_RADIUS = 4.5;
    public static final int HANDS_CLAP = 10, HANDS_TICKS = 240;
    public static final double HANDS_RADIUS = 24;

    // ---- The Whole House

    public static final int HOUSE_LIFTS = 200, HOUSE_MOST = 9000, HOUSE_SIDE = 48;
    /** Coming up onto the hands, and going down. */
    public static final int HOUSE_RISES = 30, HOUSE_SETS = 16;

    // ---- Where a leap comes down

    /** How far one weight's worth of slowing shortens a leap: a tenth each, never to nothing. */
    public static double leaps(double slows) { return Math.max(.3, 1 - LEAP * slows); }
    public static double sunk(double age) { return Math.clamp((age - SINKS) / (double) (SINK_FULL - SINKS), 0, 1); }
    /** The spot on the ground a body looking {@code look} would come down on, no farther than {@code range}: what the chalk marks and where they land. */
    public static Vec3 landing(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity by, Vec3 eye, Vec3 look, double range) {
        Vec3 end = eye.add(look.scale(range));
        var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, by));
        Vec3 at = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? end : hit.getLocation();
        // A wall's face: the ground in front of it, unless its top is close enough to pull up onto.
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS && hit.getDirection().getAxis().isHorizontal()) at = at.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.45));
        var down = level.clip(new net.minecraft.world.level.ClipContext(at.add(0, .1, 0), at.add(0, -28, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, by));
        return down.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? at : down.getLocation();
    }

    // ---- Something tall going over from its foot

    public static final int TOPPLES = 14;
    /** How far over it is, 0 upright to 1 flat, {@code age} ticks in: slow to start, all at once at the end. */
    public static double topple(double age) { double k = Math.clamp(age / TOPPLES, 0, 1); return k * k * k; }

    // ---- Where a load sits

    /** The seats, in the order they fill: the free hand's shoulder, the weapon hand's, then overhead, one on another. */
    public static final int OFF = 0, MAIN = 1, OVER = 2, RIDER = 3, FRONT = 4, UNDER = 5, ARM = 6;

    /** The middle of what sits at {@code seat} on {@code body} standing at {@code feet}: {@code half} its height each way, {@code stacked} how high the pile under it is. */
    public static Vec3 seat(LivingEntity body, Vec3 feet, float partial, int seat, double half, double stacked) {
        float yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
        boolean right = body.getMainArm() == HumanoidArm.RIGHT;
        return switch (seat) {
            case OFF, MAIN -> {
                boolean onRight = (seat == MAIN) == right;
                Vec3 shoulder = BodyAnchors.shoulder(body, feet, partial, onRight);
                yield shoulder.add(CarryGeometry.rotate(new Vec3(onRight ? -.12 : .12, .13 + Math.min(.55, half), -.04), yaw));
            }
            case RIDER -> middle(body, feet, partial).add(CarryGeometry.rotate(new Vec3(0, half - .5, -.06), yaw));
            case FRONT -> middle(body, feet, partial).add(CarryGeometry.rotate(new Vec3(0, -.42, .62 + Math.min(.6, half)), yaw));
            case UNDER -> feet.add(0, -half, 0);
            // An arm caught as it swung: whoever it belongs to is still on their feet, beside you.
            case ARM -> feet.add(CarryGeometry.rotate(new Vec3(right ? -.45 : .45, .9, .72), yaw));
            default -> middle(body, feet, partial).add(0, .47 + half + stacked, 0);
        };
    }
    private static Vec3 middle(LivingEntity body, Vec3 feet, float partial) {
        return BodyAnchors.shoulder(body, feet, partial, true).add(BodyAnchors.shoulder(body, feet, partial, false)).scale(.5);
    }

    /** From where it lay to its seat, {@code k} of the way: up the front of the body first, then over onto the back. */
    public static Vec3 rise(Vec3 from, Vec3 seat, Vec3 ahead, double k) {
        double q = k * k * (3 - 2 * k), u = 1 - q;
        Vec3 via = from.add(seat).scale(.5).add(ahead.scale(.45)).add(0, .55, 0);
        return from.scale(u * u).add(via.scale(2 * u * q)).add(seat.scale(q * q));
    }

    /** Where a leap from {@code from} to {@code to} is, {@code k} of the way: up fast, over, and down harder. */
    public static Vec3 flight(Vec3 from, Vec3 to, double high, double k) {
        double along = k < .5 ? k * 1.06 : .53 + (k - .5) * .94;
        double up = 4 * k * (1 - k);
        return from.lerp(to, Math.clamp(along, 0, 1)).add(0, up * high, 0);
    }
}
