package com.jayptucker.heroesevolved.keeper;

import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/** Everything the keeper can be in the middle of. {@link KeeperMotion} is how each looks and {@link KeeperFight} what it does. */
public enum KeeperAct {
    /** He goes round by feel, a tap to the left and a tap to the right; with nothing left to see by, he stands and feels about. */
    WALK(0, 0, 1), FEEL(0, 0, 1),
    /** The light has shut on somebody: he reaches into it where he stands, and it comes out over their head. */
    REACH(REACH_LANDS, REACH_LANDS, 1),
    /** It has them, and his arm is still in there. */
    CAUGHT(0, KeeperGeometry.CAUGHT, OPEN),
    /** It came down on nothing, and his arm is in there up to the shoulder. */
    MISSED(0, KeeperGeometry.MISSED, DOUBLE),
    /** Whoever it was isn't in the light any more: his hand comes back empty, and he feels about for them. */
    GROPE(0, 40, DOUBLE),
    /** His hook in the lamp's foot, and round. */
    ROUND(SETS, ROUND_ENDS, 1),
    /** He holds the lamp out over the land, and they come up the light. */
    HOME(COMES[0], HOME_ENDS, 1),
    /** The hook comes out of the light behind somebody. */
    PULL(HOOK, HOOK, 1),
    /** He has them at his feet. */
    STAMP(STAMPS, STAMPS + 30, OPEN),
    /** The light has been sent back, and he sees what the lamp sees. */
    FACE(24, LOOKS_AT_HIMSELF, DOUBLE),
    /** He lifts the lens out of the lamp. */
    TAKES(LIFTS, TAKEN, 1),
    /** All of it drawn in to one white point. */
    BURN(BURN_STARTS, BURN_ENDS, 1),
    /** He can't see behind him, and he knows it. */
    TURNS(0, 26, 1),
    /** The pole, right round himself. */
    SWING(SWING_LANDS, 44, 1),
    /** He closes his hand on the flame. */
    SNUFF(SNUFFS, 60, 1),
    /** Straight down with it, where somebody is lit. */
    STRIKE(STRIKE_LANDS, 54, 1),
    /** All that light at once. */
    BLIND(0, KeeperGeometry.BLIND, DOUBLE),
    /** It is morning. */
    DOWN(0, 0, 1);

    /** When its blow lands (or it begins), how long all of it takes, and what a blow does to him meanwhile. */
    public final int lands, length;
    public final float open;

    KeeperAct(int lands, int length, float open) { this.lands = lands; this.length = length; this.open = open; }

    /** Whether he can be drawn off what he does by a blow out of the dark. */
    public boolean idle() { return this == WALK || this == FEEL; }
    /** Whether his arm is in the light, and the hook over {@link KeeperEntity#aim}. */
    public boolean reaches() { return this == REACH || this == CAUGHT || this == MISSED; }
    /** {@code age} ticks in, with its blow stretched to land at {@code windup}: how far in that is as it was designed. */
    public double drawn(double age, int windup) {
        if (windup <= 0 || windup == lands || lands == 0) return age;
        return age < windup ? age * lands / windup : age - windup + lands;
    }
    public int length(int windup) { return windup <= 0 ? length : length + windup - lands; }
}
