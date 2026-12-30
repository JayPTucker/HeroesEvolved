package com.jayptucker.heroesevolved.telekinesis;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Telekinesis's shared numbers and places: the far hand's reaches, the schedules it keeps, and where held things hang.
 * The server ({@code KineticMoves}, {@code KineticSkills}) and the drawing ({@code KineticArt}) both
 * read these, so a palm is drawn reaching a body at the tick the server shoves it, a held body hangs where the hand is
 * drawn, and a Skyfall's ring fills exactly as the body comes down.
 */
public final class KineticGeometry {
    private KineticGeometry() {}

    // ---- Shove: a palm of bent air driven along the aim
    /** The Shove's reach in base power range (doubled by {@code AbilityRanges.ranged}: sixteen blocks). */
    public static final double SHOVE_BASE_RANGE = 8;
    /** Half the Shove's cone, in degrees. */
    public static final double SHOVE_HALF_ANGLE = 35;
    /** Ticks the palm takes to reach the end of the cone; a body is shoved as the palm reaches it. */
    public static final int SHOVE_TRAVEL = 4;

    /** The tick (after the cast) the palm reaches something {@code distance} blocks out of a {@code reach}-block cone. */
    public static int shoveArrival(double distance, double reach) {
        return Mth.clamp((int) Math.ceil(SHOVE_TRAVEL * distance / Math.max(1, reach)), 0, SHOVE_TRAVEL);
    }

    /** Where the palm is {@code t} ticks into a shove of {@code reach} blocks, as a share of the reach (0 at the hand). */
    public static float shoveTravel(float t) { return Mth.clamp(t / SHOVE_TRAVEL, 0, 1); }

    // ---- The two of them (and eight, for eight seconds)
    public static final int HANDS = 2, EIGHT = 8;
    /** How big a hand is with nothing in it, and how much of one you can see: to the knuckles, to the wrist, to the elbow. */
    public static final float SIZE = .34F;
    /** Whose side a hand's on: 1 for the casting arm's, -1 for the other. Every pair after the first is behind the one before. */
    public static int side(int slot) { return slot % 2 == 0 ? 1 : -1; }
    public static int pair(int slot) { return slot / 2; }
    private static int right(Player p) { return p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; }
    public static Vec3 ahead(float yaw) { return Vec3.directionFromRotation(0, yaw); }
    public static Vec3 across(Vec3 ahead) { return new Vec3(-ahead.z, 0, ahead.x); }

    /** By their shoulder, with nothing to do. */
    public static Vec3 rest(Player p, Vec3 feet, float yaw, int slot) {
        int n = pair(slot);
        Vec3 f = ahead(yaw), r = across(f).scale(side(slot) * right(p));
        return feet.add(r.scale(.58 + .2 * n)).add(f.scale(-.2 - .16 * n)).add(0, p.getBbHeight() * .8 + .3 * n, 0);
    }
    /** Beside them, with something small in it: out where they can see it and it can swing. */
    public static Vec3 carry(Player p, Vec3 feet, float yaw, float pitch, int slot) {
        int n = pair(slot);
        Vec3 f = ahead(yaw), r = across(f).scale(side(slot) * right(p));
        return feet.add(f.scale(1.45 - .3 * n)).add(r.scale(1.05 + .5 * n)).add(0, p.getBbHeight() * .7 + .45 * n - Mth.clamp(pitch / 90, -1, 1) * .5, 0);
    }
    /** Between somebody and whatever's coming at them. */
    public static Vec3 guard(Vec3 middle, Vec3 way, int slot) { return middle.add(way.scale(1.05)).add(across(way).scale(.25 * side(slot))).add(0, .1, 0); }

    // ---- Grip: the far hand closes on something and holds it beside the view
    /** Grip's reach in base power range (thirty-two blocks), and in blocks; Long Arm's. */
    public static final double GRIP_RANGE = 32, LONG_RANGE = 48;
    /** How long Long Arm knows where something is after they've seen it. */
    public static final int REMEMBERS = 100;
    /** How much of a body one hand can take, two can, and two can with both on it (its box, in cubic blocks). */
    public static final double ONE_HAND = 2.2, TWO_HANDS = 9, BOTH = 18;
    /** How long a foe, a player and anything that doesn't mind are held, and how long before the hands can have them again. */
    public static final int HOLDS = 100, HOLDS_PLAYER = 40, HOLDS_BOTH = 160, HOLDS_THING = 600, WRIGGLED = 120;
    /** White Knuckles: this much a second. The blow that makes a hand let go of what it's got. */
    public static final float SQUEEZE = 2, LETS_GO = 6;
    /** How fast a held body may follow the hand, in blocks a tick: fast enough to swing it like a club. */
    public static final double GRIP_MAX_SPEED = 2.2;
    /** A held body moving at least this fast (blocks a tick) bats aside whatever it sweeps through. */
    public static final double SWING_HIT_SPEED = .55;
    /** A thrown body's speed, and how much a whip of the view (swing speed, blocks a tick) adds to it. */
    public static final double THROW_SPEED = 2.7, WHIP_BONUS = .8, MAX_WHIP = 2;
    /** A hand gets to what it's taking by here, and shuts. */
    public static final int REACHES = 3;

    /** Where a held body hangs: ahead and to its hand's side, by yaw only, so looking up never swings it into the eye. */
    public static Vec3 hold(Player p, Entity held, int slot, boolean both) {
        Vec3 f = ahead(p.getYRot()), r = across(f).scale(side(slot) * right(p));
        double width = Mth.clamp(held.getBbWidth(), .3, 4), pitch = Mth.clamp(-p.getXRot() / 90.0, -1, 1);
        if (both) return p.position().add(f.scale(3 + width * .6)).add(0, 1.1 + pitch * 2.2, 0);
        return p.position().add(f.scale(2.6 - .2 * pair(slot) + width * .25)).add(r.scale(1.35 + .9 * pair(slot) + width * .5))
                .add(0, Math.max(.7, 1.6 - held.getBbHeight() * .35) + .5 * pair(slot) + pitch * 1.4, 0);
    }
    /** The far hand's size round something of this width and height: a hand a little bigger than what it holds. */
    public static float handScale(double width, double height) {
        return (float) Mth.clamp(Math.max(width * 1.35, height * .62), .5, 3.5);
    }
    public static double bulk(Entity e) { return e.getBbWidth() * e.getBbWidth() * e.getBbHeight(); }

    // ---- What a hand does with what it's got
    /** How far off a hand can use a thing, and one swing a second: out, in, and home again. */
    public static final double USES = 16, CLUB = 7, GOES_AHEAD = 20, POURS = 24;
    public static final int SWING_HIT = 5, SWING = 14, SWING_EVERY = 20, DRAW = 20, CLUB_HIT = 6, CLUB_EVERY = 24;
    /** A shield's put back up after a blow by here. What gets past a shield that's up of its own accord, and one they're holding up. */
    public static final int SHIELD_AGAIN = 30;
    /** How far through a swing the hand is on its way out (1 at the hit), and how far it's still out after. */
    public static float swingOut(float t) { return t < SWING_HIT ? smooth(t / SWING_HIT) : 1 - smooth((t - SWING_HIT) / (SWING - SWING_HIT)); }
    private static float smooth(float u) { u = Mth.clamp(u, 0, 1); return u * u * (3 - 2 * u); }

    // ---- Shove
    /** The last thing they took, thrown; one finger's reach, and a lean's. */
    public static final double FINGER = 48, LEANS = 9;
    public static final int PLOUGHS = 30, LEAN_EVERY = 5;

    // ---- Clap: two things, and where they meet
    public static final double CLAP_RANGE = 24, THUNDER = 5, OVERHEAD = 14, SWEEP_WIDE = 4, SWEEP_FAR = 8;
    public static final int CLAP_HIT = 5, CLAP = 12, APPLAUSE = 30, SWEEPS = 14;
    /** How far together the hands are {@code t} ticks into a clap: wide, then nothing, and then a little of the way back. */
    public static float clapOpen(float t) { return t < CLAP_HIT ? 1 - (t / CLAP_HIT) * (t / CLAP_HIT) : .35F * smooth((t - CLAP_HIT) / 6F); }

    // ---- Juggle: two hands, and more than two things
    public static final double JUGGLE_REACH = 8, JUGGLE_WIDE = 1.9, JUGGLE_TALL = 3.6;
    public static final int JUGGLES = 6, ROUND = 40, JUGGLE_TAP = 46, JUGGLE_MOST = 200, JUGGLE_RISE = 8, JUGGLE_THROWS = 3, GATHERS = 8;
    /**
     * Where the {@code i}th of {@code n} is, {@code t} ticks in. They're thrown from one hand across to the other, over the top, and
     * carried back low: up, over, and down again, the way you'd do it with three oranges.
     */
    public static Vec3 juggled(Vec3 middle, float yaw, int i, int n, float t) {
        float u = Mth.frac(t / ROUND + i / (float) n);
        Vec3 r = across(ahead(yaw));
        // Two thirds of it in the air, and the rest of it going back through the hands.
        double k = u < .72 ? u / .72 : 0, x, y;
        if (u < .72) { x = 1 - 2 * k; y = 4 * k * (1 - k) * JUGGLE_TALL; }
        else { double b = (u - .72) / .28; x = -1 + 2 * b; y = -.5 * Math.sin(b * Math.PI); }
        return middle.add(r.scale(x * JUGGLE_WIDE)).add(0, 1.5 + y, 0);
    }

    // ---- Bullet Catch: a cupped hand ahead; shots hang in a fan before it
    /** Six to a hand; two hands' worth; what Still Air has room for. */
    public static final int A_HAND = 6, MAX_CAUGHT = 12, STILL_AIR_CAUGHT = 6;
    /** How long a hand stays up after a tap, the longest one can be held up, and how long what's been caught hangs there. */
    public static final int CATCH_TAP = 60, CATCH_MOST = 200, HANGS = 60;
    public static final double CATCH_WIDE = 12;
    /** How close a shot must come (blocks) to be caught; Still Air catches anything that reaches this round a hover. */
    public static final double CATCH_RADIUS = 6, STILL_AIR_RADIUS = 3.5;

    /**
     * Where the {@code index}th caught shot hangs: two arcs ahead, one each side of the view, held in the cupped hands
     * and climbing outward, so the middle of the view (and first person's sight) stays clear.
     */
    public static Vec3 shotSlot(Player player, int index) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        double sign = index % 2 == 0 ? 1 : -1;
        int step = index / 2;
        double angle = sign * (.62 + .16 * step), radius = 1.8 + .06 * step;
        Vec3 out = forward.scale(Math.cos(angle) * radius).add(side.scale(Math.sin(angle) * radius));
        return player.position().add(out).add(0, 1.0 + .14 * step, 0);
    }


    // ---- Pin (Sylar's): the palm drives a body back along the aim and holds it against what it meets
    public static final double PIN_BASE_RANGE = 12, PIN_DRIVE = 10, PIN_SPEED = 1.6;
    public static final int PIN_HOLD = 60, PIN_HOLD_AIR = 30, PIN_TOGETHER = 2;
    public static final float PIN_DAMAGE = 6;

    // ---- Round Up, and Spike
    public static final double ROUND_UP_RADIUS = 4.5, SPIKE_RADIUS = 16;
    public static final int ROUND_UP_TICKS = 100;
    public static final float SPIKE_DAMAGE = 5;

    // ---- Levitate
    public static final double LEVITATE_HEIGHT = 6;
    public static final float LEVITATE_SPEED = .018F;

    // ---- Up You Get, Catch Me, Weightless, Hands Up, Hold That
    public static final double UP = 6, UP_REACH = 6, CATCH_ME = 32, CATCH_ME_NEAR = 10, WEIGHTLESS = 8, HANDS_UP = 10, HOLD_THAT = 24;
    public static final int UP_FOR = 160, WEIGHTLESS_FOR = 100, HANDS_UP_FOR = 60, HOLD_THAT_FOR = 400, LENT_FOR = 600;
    /** The arc a friend's thrown in: how long it takes, and how high over the line it goes. */
    public static int throwTicks(double far) { return Mth.clamp((int) (far * .9) + 8, 10, 36); }
    public static double throwTall(double far) { return 1.5 + far * .16; }

    // ---- Skyfall (the signature): haul a foe into the sky, hold it, drive it down where it stood
    public static final int SKYFALL_HAUL = 24, SKYFALL_HANG = 10, SKYFALL_DROP = 6;
    public static final int SKYFALL_IMPACT = SKYFALL_HAUL + SKYFALL_HANG + SKYFALL_DROP;
    public static final double SKYFALL_HEIGHT = 16, SKYFALL_RADIUS = 5, SKYFALL_BASE_RANGE = 12;

    /** How high the hauled body is {@code t} ticks into a Skyfall, from 0 (where it stood) to 1 (the top). */
    public static double skyfallLift(float t) {
        if (t < SKYFALL_HAUL) { float u = t / SKYFALL_HAUL; return u * u * (3 - 2 * u); }
        if (t < SKYFALL_HAUL + SKYFALL_HANG) return 1;
        float u = Mth.clamp((t - SKYFALL_HAUL - SKYFALL_HANG) / SKYFALL_DROP, 0, 1);
        return 1 - u * u;
    }

    /** How full the warning ring on the ground is: it fills over the haul and the hang and is full as the drop starts. */
    public static float skyfallWarning(float t) { return Mth.clamp(t / (SKYFALL_HAUL + SKYFALL_HANG), 0, 1); }

    // ---- Soft Landing's catch
    public static final double CATCH_FALL = 5, CATCH_REACH = 16;
    public static final int CATCH_COOLDOWN = 400;

    // ---- Flick (Fine Hands, December 2026): a fingertip of bent air flicked at one foe far off
    /** Flick's reach in base power range (thirty-two blocks). */
    public static final double FLICK_BASE_RANGE = 16;
    /** How fast the flick crosses the gap (blocks a tick), and the most ticks it may take on the way. */
    public static final double FLICK_SPEED = 6;
    public static final int FLICK_MAX_TRAVEL = 6;
    /** 5 + tier to the body; a flick whose aim crossed the top quarter of the body is a head flick, half again as hard. */
    public static final float FLICK_DAMAGE = 5, FLICK_HEAD = 1.5F;
    public static final double FLICK_HEAD_SHARE = .75, FLICK_PUSH = 1.3;
    /** How long a flick to the head leaves the foe reeling. */
    public static final int FLICK_DAZE = 30;

    /** The tick (after the cast) a flick reaches a foe {@code distance} blocks away; the drawn ripple arrives on it. */
    public static int flickTravel(double distance) {
        return Mth.clamp((int) Math.ceil(distance / FLICK_SPEED), 1, FLICK_MAX_TRAVEL);
    }

    // ---- Hand over Hand (Levitation, December 2026): the far hand grips a far point and hauls you to it
    /** How far the hand reaches for a block (real blocks; a foe is found at half this in base range), and the nearest grip worth a haul. */
    public static final double HAUL_RANGE = 24, HAUL_MIN = 3;
    /** Your speed on the haul (blocks a tick, well under a motion payload's 3.9), reached over {@link #HAUL_EASE} ticks. */
    public static final double HAUL_SPEED = 1.3, HAUL_ARRIVE = 1.1, HAUL_STRIKE_REACH = 1.6;
    public static final int HAUL_EASE = 3, HANGS_FOR = 200;
    /** 2 + tier to a foe you are hauled to, as you arrive. */
    public static final float HAUL_DAMAGE = 2;

    /** The haul's speed {@code age} ticks in: it takes up the slack before it pulls at full speed. */
    public static double haulSpeed(int age) { return HAUL_SPEED * Mth.clamp((age + 1) / (double) HAUL_EASE, .34, 1); }

    /** The longest a haul of {@code distance} blocks may take before the hand lets go wherever you are. */
    public static int haulTicks(double distance) { return (int) Math.ceil(distance / HAUL_SPEED) + HAUL_EASE + 6; }

    // ---- Hands in Pockets (the style)
    public static final double SLAP_REACH = 4;
    public static final int SLAP_HIT = 2, FLICK_COCK = 4, FEET_HIT = 3, SCRUFF_TICKS = 7, ARMS_LENGTH = 26;
}
