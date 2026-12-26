package com.jayptucker.heroesevolved.keeper;

import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.Collection;

/**
 * The keeper of the lighthouse in numbers (docs/relics-and-dungeons.md): his lamp, what stands in its light, and where and when each of his
 * blows lands. The server that fights him ({@link KeeperFight}), the drawing ({@code KeeperArt}, {@code KeeperRenderer}) and the tests read
 * them here, so a shadow somebody can see is a shadow they are safe in. Lengths are blocks, times ticks, angles radians from east round
 * by south, all from the middle of the lamp room unless it says otherwise.
 */
public final class KeeperGeometry {
    private KeeperGeometry() {}

    // ---- him
    public static final float HEALTH = 480, PART_TWO = .6F, PART_THREE = .25F;
    /** The power level he is tuned for (combat/BossScaling). */
    public static final int BASELINE = 14;
    public static final float WIDE = 1.2F, TALL = 3.6F;
    public static final float HIT_CAP = .06F, SECOND_CAP = .045F, HIT_FLOOR = 12, NON_PLAYER_CAP = 3, PLAIN = .7F, PIERCE = .3F, HEAVY_SHARE = .05F;
    /** What a blow does to him while his arm is in the light, and while he has nothing in his hand or is looking at himself. */
    public static final float OPEN = 1.5F, DOUBLE = 2;
    /** Left alone this long he mends, no further than his part began. */
    public static final int IDLE = 200;
    public static final float IDLE_HEAL = .05F;
    /** Blocks a tick as he feels his way, with the lens in his arm, and after the only light in the room. */
    public static final double[] WALKS = {.055, .1, .15};
    /** A power used this long before a blow lands is an answer to it. */
    public static final int DODGE = 8;

    // ---- the lamp
    /** How high the middle of the lens is, how high its light is judged at (a person's chest), and how far to the glass. */
    public static final double LENS = 2.75, SIGHT = 1.25, WALL = 11;
    /** How big the lens is once it is in his arm, how far ahead of him he holds it and to his left, and how high. */
    public static final double HELD = .46, HELD_AHEAD = .82, HELD_LEFT = .3, HELD_HIGH = 2.2;
    /** How long it takes to go round once, and half of how wide its light is: on its foot, in his arm, and shut down on somebody. */
    public static final int TURN = 240;
    public static final double HALF = Math.toRadians(14), HALF_HELD = Math.toRadians(20), CLOSED = Math.toRadians(5);
    /** How long it takes to stop, to turn, to widen or to come on. */
    public static final int EASES = 8;
    /** Somebody has to have been in it this long before he knows; and how wide a shadow a person throws. */
    public static final int SEES = 6;
    public static final double PERSON = .36;
    /** How long ago the light that shows him somebody who bends it left them (Redshift). */
    public static final int LATE = 16;

    // ---- the four posts and the three mirrors
    public static final double POST = 4;

    // ---- he can reach whatever it touches
    public static final int RING = 10, REACH_LANDS = 40, CAUGHT = 26, MISSED = 40, BREAKS = 4;
    public static final double REACH = 1.5;
    public static final float REACH_HURT = 11;

    // ---- round with the lamp
    public static final int SETS = 26, OUT = 68, CLUNK = 10, BACK = 48, ROUND_ENDS = 186;
    public static final double ROUND = Math.PI * 2 * .92, BEHIND = .27, POLE_IN = 1.3, POLE_OUT = 10.6, POLE_HIGH = .62, JUMPED = .75;
    public static final float ROUND_HURT = 8;

    // ---- they find their way home by it
    public static final int[] COMES = {64, 108, 152};
    public static final int HOME_ENDS = 176, MOST = 5;

    // ---- the long hook
    public static final int HOOK = 34, THROUGH = 14, STAMPS = 36;
    public static final double SLIPS = .9, FROM = 5.5;
    public static final float STAMP_HURT = 10;

    // ---- his own face
    public static final int LOOKS_AT_HIMSELF = 118, POWER_AGAIN = 800, STAYS_TURNED = 70;

    // ---- he takes it out
    public static final int GRIPS = 44, LIFTS = 66, TAKEN = 104;

    // ---- burning glass
    public static final int BURN_STARTS = 26, BURN_STOPS = 150, BURN_ENDS = 176, BURNS_ON = 120, DRINKS = 60;
    public static final double POINT = .9, POINT_SPEED = .245;
    public static final float POINT_HURT = 4, TRAIL_HURT = 2;

    // ---- the pole right round himself, and straight down
    public static final int SWING_LANDS = 16, STRIKE_LANDS = 22;
    public static final double SWING = 4.1, STRIKE = 1.9, STRIKE_FAR = 3.2;
    public static final float SWING_HURT = 7, STRIKE_HURT = 12;

    // ---- the lamp is out
    /** How long he takes to put it out, and how far somebody with no light left in them shines, and how much further with all of it. */
    public static final int SNUFFS = 28, BLIND = 120, HOLDS_IN = 30;
    public static final double DIM = 3.4, BRIGHT = 4.8, BLINDS = 9.5;
    /** What of their Daylight it takes, at the least, to blind him. */
    public static final double ALL = .3;
    /** How far off he hears somebody who doesn't creep, where nobody shines. */
    public static final double HEARS = 9;

    // ---- what other powers do to the lamp
    public static final int COVERED = 200, STUCK = 160, LAMP_AGAIN = 600;

    /** The light, wherever it is just now: where it begins (at the floor's height), which way, half of how wide, and how much of it there is. */
    public record Light(Vec3 from, double angle, double half, double power) {
        public double off(Vec3 at) { return Math.abs(wrap(Math.atan2(at.z - from.z, at.x - from.x) - angle)); }
    }

    public static double wrap(double a) { a = (a + Math.PI) % (Math.PI * 2); return (a < 0 ? a + Math.PI * 2 : a) - Math.PI; }
    public static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    public static Vec3 polar(double angle, double r) { return new Vec3(Math.cos(angle) * r, 0, Math.sin(angle) * r); }
    public static double angle(Vec3 from, Vec3 to) { return Math.atan2(to.z - from.z, to.x - from.x); }
    /** The same way as a body's yaw, in degrees. */
    public static float yaw(double angle) { return (float) Math.toDegrees(angle) - 90; }
    public static double angle(float yaw) { return Math.toRadians(yaw + 90); }
    public static double smooth(double a, double b, double x) { double k = Mth.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }

    /**
     * How far light goes from {@code from} (at the floor's height) that way before something stands in it: a post, a wall, whatever anybody has
     * put there, or one of {@code people}.
     */
    public static double far(BlockGetter level, Vec3 from, double angle, double most, Collection<Vec3> people) {
        Vec3 eye = from.add(0, SIGHT, 0), way = polar(angle, 1), end = eye.add(way.scale(most));
        HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        double r = hit.getType() == HitResult.Type.MISS ? most : hit.getLocation().distanceTo(eye);
        for (Vec3 p : people) {
            double x = p.x - from.x, z = p.z - from.z, on = x * way.x + z * way.z, off = Math.abs(-x * way.z + z * way.x);
            if (on > .5 && off < PERSON && on < r + 1 && Math.abs(p.y - from.y) < 1.6) r = Math.min(r, on - Math.sqrt(PERSON * PERSON - off * off) * .7);
        }
        return Math.max(.4, r);
    }
    /** Whether anything stands between {@code from} and somebody at {@code at}. {@code others} are the people who aren't them. */
    public static boolean clear(BlockGetter level, Vec3 from, Vec3 at, Collection<Vec3> others) {
        double r = flat(from, at);
        return r < .8 || far(level, from, angle(from, at), r, others) >= r - PERSON - .3;
    }
    /** Whether {@code light} is on somebody at {@code at}. */
    public static boolean lit(BlockGetter level, Light light, Vec3 at, Collection<Vec3> others) {
        if (light.power < .3 || Math.abs(at.y - light.from.y) > 4) return false;
        double r = flat(light.from, at), wide = light.half + Math.atan2(PERSON * .6, Math.max(.5, r));
        return light.off(at) <= wide && clear(level, light.from, at, others);
    }

    // ---- round with the lamp: how far the light has gone since he set his hook, and where the pole is behind it
    public static double round(double age) {
        double there = Mth.clamp((age - SETS) / OUT, 0, 1), back = Mth.clamp((age - SETS - OUT - CLUNK) / BACK, 0, 1);
        return ROUND * soft(there) - ROUND * soft(back);
    }
    /** Whether the pole can hit anybody at {@code age}: not as it is set, not on the clunk, and not once it is spent. */
    public static boolean sweeps(double age) { return age > SETS + 3 && age < SETS + OUT - 1 || age > SETS + OUT + CLUNK + 2 && age < SETS + OUT + CLUNK + BACK - 1; }
    private static double soft(double k) { return k * k * (3 - 2 * k); }
}
