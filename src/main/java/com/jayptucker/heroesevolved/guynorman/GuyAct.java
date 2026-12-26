package com.jayptucker.heroesevolved.guynorman;

import org.jetbrains.annotations.Nullable;

/**
 * Everything Guynorman can be in the middle of: his blows, what is done to him, and nothing at all. {@link GuyMotion} is how each looks
 * and {@link GuyFight} what it does.
 */
public enum GuyAct {
    STAND(0, 0, null),
    /** An overhand blow, which stays hanging where it landed. */
    SLAM(30, 56, GuyBlade.TIME),
    /** His hand closes, and everything that hangs lands again. */
    CLOSE(GuyGeometry.CLOSES, 42, GuyBlade.TIME),
    SWEEP(GuyGeometry.SWEEP_STARTS, 62, GuyBlade.TIME),
    /** The yard over your head. */
    YARD(GuyGeometry.SLAB_LIFTS, 186, GuyBlade.LIFT),
    /** Blades in the ground. */
    RODS(GuyGeometry.CIRCUIT, 138, GuyBlade.VOLT),
    /** The stairs freeze. */
    COLD(GuyGeometry.COLD_STARTS, 146, GuyBlade.COLD),
    /** The floor stops, and the arm comes down on it. */
    STILL(GuyGeometry.PATCH_FILLS, 112, GuyBlade.TIME),
    /** The arm's elbow, for whoever stands too close. */
    SHOVE(GuyGeometry.SHOVE_LANDS, 28, null),
    /** A fist of stopped time, thrown at whoever climbed out of his reach. */
    HURL(GuyGeometry.HURL_LANDS, 50, GuyBlade.TIME),
    /** The arm takes hold of the ground and pulls him after it. */
    HAUL(GuyGeometry.HAUL_HOLDS, 80, null),
    /** The arm comes open. */
    SPLIT(GuyGeometry.SPLIT_OPENS, GuyGeometry.SPLIT_CLOSES, null),
    /** Nobody stopped it: it closes, bigger. */
    GROW(GuyGeometry.SPLIT_SHUT - GuyGeometry.SPLIT_CLOSES, 66, GuyBlade.HEAL),
    /** Something in it holds it open. */
    WEDGED(0, GuyGeometry.WEDGED, null),
    /** A lit blade was broken, and what it was for goes off in his own arm. */
    BROKEN(0, 94, null),
    /** He lost his grip on the yard. */
    DROPPED(0, 88, null),
    /** The circuit had a gap in it. */
    SHOCKED(0, 72, null),
    /** The cold came back down the steps to his hand. */
    FROZEN(0, 76, null),
    /** His arm lies on the ground. */
    SPENT(0, 45, null),
    /** The shield grew, and there is no light in the arm. */
    DARK(0, 118, null),
    /** Beaten. */
    DOWN(0, 0, null),
    // ---- the night he comes to town (reborn/NightCall): he is out looking for her, and he has manners.
    /** Three knocks with the hand he was born with. */
    KNOCK(GuyGeometry.KNOCKS[0], 46, null),
    /** All the way down to somebody's door, his face sideways in the gap of it. */
    ASK(GuyGeometry.BENDS, 0, null),
    /** Nobody is in: he comes up out of it, and shuts the door after him. */
    SORRY(GuyGeometry.SHUTS, 44, null),
    /** Somebody is: the arm goes in after them. */
    REACH(GuyGeometry.REACHES, 74, null),
    /** A bell. He counts. */
    HEARS(GuyGeometry.COUNTS, 26, null),
    /** It is six o'clock: the arm hangs over whoever it was meant for, and he puts it down beside them. */
    SIX(0, 0, null),
    /** He holds a door he broke to its frame, and knocks on it twice. */
    MENDS(0, 0, null),
    // ---- the third mast (reborn/ThirdMast): he has come for the light.
    /** He has the light in his hand like the string of a kite, and winds it in. */
    WINDS(GuyGeometry.TAKES, 0, null),
    /** He has all of it, and nobody is on the end; and then he sees who is standing there. */
    NOBODY(0, 0, null),
    /** It has gone out between his fingers, and he looks where it goes. */
    WATCHES(0, 0, null),
    // ---- the last night's films (reborn/LastNightGeometry), each on its film's own ticks.
    /** Asleep on his knees with his arm round her light; and he pulls; and somebody is there. */
    HUGS(0, 0, null),
    /** The arm gets up without him, walks on its fingers, and takes him up a tower by the shoulder. */
    CLIMBS(0, 0, null),
    /** At her door: the arm wants it open, and his own hand has hold of the arm. Then the shard is out of it. */
    BEGS(0, 0, null),
    /** Asleep on the hay in Peter's barn, the arm out along the straw (reborn/Bedside). Now and then the hand with the scarf moves. */
    SLEEPS(0, 0, null);

    /** When its blow lands (or it begins), and how long all of it takes, before a fight's own pace. */
    public final int lands, length;
    /** The blade it needs, which can be broken until it lands. */
    public final @Nullable GuyBlade blade;

    GuyAct(int lands, int length, @Nullable GuyBlade blade) { this.lands = lands; this.length = length; this.blade = blade; }

    /** Whether it is his to choose; the rest happens to him. */
    public boolean his() { return ordinal() >= SLAM.ordinal() && ordinal() <= HAUL.ordinal(); }
    /** Whether he is open while it lasts. */
    public boolean open() { return this == WEDGED || this == BROKEN || this == DROPPED || this == SHOCKED || this == FROZEN || this == SPENT || this == DARK || this == SPLIT || this == WINDS; }
    /** The one whose blade is broken while it does this loses its hold on everything it had up. */
    public boolean held() { return this == YARD || this == RODS || this == COLD || this == STILL; }

    /** {@code age} ticks in, with its blow stretched to land at {@code windup}: how far in that is as it was designed. */
    public double drawn(double age, int windup) {
        if (windup <= 0 || windup == lands || lands == 0) return age;
        return age < windup ? age * lands / windup : age - windup + lands;
    }
    /** How long all of it takes with its blow at {@code windup}. */
    public int length(int windup) { return windup <= 0 ? length : length + windup - lands; }
}
