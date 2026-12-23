package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * The Halcyon Drift in Volume Two, Chapter One (docs/volume-two-chapter-one.md, "The ship"): the folded dark across her bow and
 * how Tomas draws it aside, where he sits, the glass down both walls of the Navigator's hold, and the film of Lily being taken,
 * tick by tick. Read by the scenes ({@link Ship}, {@link ColdRoom}), the lens ({@code client/reborn/ColdFilm}) and the drawing
 * ({@code client/effects/setpiece/ShipArt}). Every place is in the ship's own cells ({@code dungeon/FreighterGeometry}): x from her
 * torn bow to the stern, z across her, feet at 3.
 */
public final class ShipGeometry {
    private ShipGeometry() {}

    /** The ship as a drawing to stand things in: she is never turned. */
    public static PictureHouse.Spot spot(BlockPos corner) { return new PictureHouse.Spot(corner, Rotation.NONE); }

    // ---------------------------------------------------------------- the dark across her bow

    /** Where it hangs: in the throat of the tear, as wide and as high as the way in is there. */
    public static final double DARK_X = 8.45, DARK_Z0 = 6, DARK_Z1 = 17, DARK_Y0 = 3, DARK_Y1 = 9;
    /** Tomas at it: his hands go in, it begins to part, it is open, and he has had enough of being near it. */
    public static final int HANDS_IN = 16, PARTS = 30, OPEN = 66, STEPS_BACK = 92;
    /** Where he stands to do it, and where he sits: on the ground beside the way in, in the light (or the first of these with room for him). */
    public static final Vec3 OPENS = new Vec3(7.1, 3, 11.5);
    public static final double[][] SEATS = {{-3.5, 6.5}, {-3.5, 16.5}, {-4.5, 7.5}, {-4.5, 15.5}, {-5.5, 8.5}, {-5.5, 14.5}, {-3.5, 11.5}};

    /** How far apart it is {@code t} ticks after he put his hands up to it, 0 to 1. */
    public static float parted(float t) { return smooth(t, PARTS, OPEN); }

    // ---------------------------------------------------------------- the glass

    /** How many stand along each wall, and how far apart; the first of them is this far from the bow, and these are the two walls. */
    public static final int A_SIDE = 6, PODS = A_SIDE * 2;
    private static final int POD_FIRST = 105, POD_EVERY = 3, LEFT = 2, RIGHT = 20;
    /** The furthest one on the left as they come in: hers. */
    public static final int HERS = A_SIDE - 1;
    /** Ticks with a pair of hands on the glass, and how many come out of it. */
    public static final int HANDS_ON = 70, FREED = 3;
    /** Once the Navigator is beaten: the first goes after this long, and then one each so many ticks, down both walls. */
    public static final int GOES_FIRST = 70, GOES_EVERY = 56;

    /** Pod {@code i}'s lower block: the first {@link #A_SIDE} along the left wall as they come in, the rest along the right. */
    public static BlockPos podCell(int i) { return new BlockPos(POD_FIRST + POD_EVERY * (i % A_SIDE), 3, i < A_SIDE ? LEFT : RIGHT); }
    public static Vec3 pod(int i) { return Vec3.atBottomCenterOf(podCell(i)); }
    /** Which way its glass looks: across the hold. */
    public static Direction podFacing(int i) { return i < A_SIDE ? Direction.SOUTH : Direction.NORTH; }
    public static float podYaw(int i) { return podFacing(i).toYRot(); }
    /** {@code out} blocks in front of pod {@code i}'s glass. */
    public static Vec3 before(int i, double out) { return pod(i).add(0, 0, i < A_SIDE ? out : -out); }

    // ---------------------------------------------------------------- the film

    /** She sees them, and her hand comes up; the names; the lifted hand; the tall one at the glass, Lily in its arms, and gone; the wheel let go. */
    public static final int FACES = 46, SEES = 104, HAND = 124, NAMES = 164, LIFTS_HAND = 262, WORDS = 270, OPENS_GLASS = 340, TAKES = 356, CALLS = 378, FOLDS = 398, GONE = 410,
            LAMP_STOPS = 462, LETS_GO = 480, TURNED = 508, END = 524;
    /** The tall one waits here, in the dark of the far corner, and stands there to take her; the Navigator at her wheel; the lamp falls, and comes to rest at their feet. */
    public static final Vec3 TALL = new Vec3(124.3, 3, 4.2), TAKER = new Vec3(120.5, 3, 4.25), WHEEL = new Vec3(116.5, 3, 11.5), LAMP_FROM = new Vec3(119.3, 3, 5.1), LAMP_TO = new Vec3(105.6, 3, 9.9);

    /** Where player {@code i} stands: just inside the last door, in rows of four. */
    public static Vec3 mark(int i) {
        int row = i / 4, n = i % 4;
        return new Vec3(102.6 - row * 1.3, 3, 11.5 + (n % 2 == 0 ? 1 : -1) * (.75 + 1.5 * (n / 2)) + (row % 2) * .5);
    }

    /** The lamp, {@code t} ticks into the film: out of her hand, down, and along the deck to them, slower and slower. */
    public static Vec3 lamp(float t) {
        if (t <= GONE - 6) return LAMP_FROM.add(0, 1.3, 0);
        float drop = Mth.clamp((t - (GONE - 6)) / 7, 0, 1), roll = Mth.clamp((t - (GONE + 1)) / (LAMP_STOPS - GONE - 1), 0, 1);
        double along = 1 - Math.pow(1 - roll, 2.4), hop = t < GONE + 9 ? Math.abs(Mth.sin((t - GONE - 1) * .39F)) * .22 * Math.max(0, 1 - (t - GONE - 1) / 8) : 0;
        Vec3 at = LAMP_FROM.lerp(LAMP_TO, along);
        // (It doesn't run straight: a lamp has a handle.)
        return new Vec3(at.x, 3.19 + (1 - drop * drop) * 1.11 + (drop < 1 ? 0 : hop), at.z + Math.sin(along * 7) * .35 * (1 - along));
    }
    /** How far round it has rolled by then, in radians. */
    public static float rolled(float t) { return (float) (LAMP_FROM.distanceTo(LAMP_TO) * (1 - Math.pow(1 - Mth.clamp((t - (GONE + 1)) / (LAMP_STOPS - GONE - 1), 0, 1), 2.4)) / .19); }
    /** How a lantern lies there after, about its own middle: as {@code ShipArt} left it. */
    public static org.joml.Quaternionf lies() { float spin = rolled(LAMP_STOPS); return new org.joml.Quaternionf().rotationY(-(Mth.HALF_PI + .25F * Mth.sin(spin * .4F))).rotateX(spin).rotateZ(Mth.HALF_PI); }

    public static float smooth(float t, float from, float to) { float k = Mth.clamp((t - from) / (to - from), 0, 1); return k * k * (3 - 2 * k); }
}
