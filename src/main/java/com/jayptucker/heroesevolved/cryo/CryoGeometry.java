package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the ice's server side and its drawing both read: how far a breath reaches, how long a still keeps, how fast what was in one
 * goes on, and when in each gesture the thing happens.
 */
public final class CryoGeometry {
    private CryoGeometry() {}

    // ---- Stills
    /** How long a foe is held, how long a thing or a blow is, and a block with their own speed in it. */
    public static final int FOE = 80, THING = 160, SPEED = 1200;
    /** Two of a boss's blows can't be caught closer together than this. */
    public static final int BOSS_REST = 160;
    /** A player whose swing was caught can't swing again for this long, or until they have tugged at it this often. */
    public static final int NUMB = 40, TUGS = 5;
    /** The most that is kept of any one blow. */
    public static final float CAP = 20;
    /** What breaking ice with nothing in it does. */
    public static final float CLEAR = 3;
    /** Broken in the last half second: half as hard again. */
    public static final int LAST_MOMENT = 10;
    /** A blow that is let go carries on this far, this wide. */
    public static final double SWING = 3.2, SWING_WIDTH = 1.5;
    /** Ticks a let-go blow takes to cross {@link #SWING}, and the longest a let-go body runs. */
    public static final int SWINGING = 4, RUNS = 16;

    public static int allowed(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    // ---- The five moves
    /** Ice Blast: how far one breath catches things, how long it waits for a blow, and the fan at a run. */
    public static final double BREATH = 8, FAN = 9, FAN_ANGLE = .35;
    public static final int BREATHES = 16;
    /** Crystal Prison: how far off one can be broken, and the ticks from the knuckle landing to the ice going. */
    public static final double CRACKS = 12;
    public static final int CRACK = 3;
    /** Glacial Sculpt. */
    public static final double SCULPTS = 14;
    /** Glacier Ride's one long glide, and running along a wall. */
    public static final double GLIDE = 8, WALL = 2.2, WALL_SPEED = .72;
    public static final int GLIDING = 9, WALL_TICKS = 40;
    /** Whiteout: how far the snow reaches, how long somebody stands in it before it sticks, and the front's length and pace. */
    public static final double SNOW = 5, LANDING = 4, FRONT = 16, FRONT_SPEED = 1, FRONT_WIDTH = 3, TURNS = 24;
    public static final int STICKS = 30, SNOWS = 160;
    // ---- Dead Calm
    public static final double CALM = 6;
    public static final int CALM_TICKS = 160, CALM_MOST = 240, NUMB_HANDS = 40;

    /** The hand a breath leaves: the right one, out along the look. */
    public static Vec3 hand(Player p, float partial) { return CryoBlastGeometry.palm(p, partial, 1); }

    /** 0 to 1: how far a let-go blow is across its reach, {@code t} ticks after the ice went. */
    public static float swung(float t) { return Mth.clamp(t / SWINGING, 0, 1); }

    /** How long the coral streak is for something moving {@code speed} blocks a tick. */
    public static float streak(double speed) { return (float) Math.clamp(.5 + speed * 1.1, .5, 3); }

    static Vec3 shoulder(Player p) { return BodyAnchors.shoulder(p, 1, true); }
}
