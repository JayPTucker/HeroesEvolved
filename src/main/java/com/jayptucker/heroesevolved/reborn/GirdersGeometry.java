package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.flare.StrikeGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * "NO!" (docs/volume-two-chapter-one.md): on Lily's tour, under the half-built picture house, there is a bang, everyone looks up, and the
 * light they saw from space goes into the sun ({@link StrikeGeometry}); the ground shakes, the load of girders over the footpath
 * comes down, and one of them runs. Its beats in ticks and its places in the picture house's own drawing (x along the front, y up from the
 * footpath's paving at 1, z in from the street; {@code town/PictureHouse.Spot.at} puts them in the world), read by the server
 * that moves everyone ({@link Girders}), the film ({@code client/reborn/GirdersFilm}) and what falls
 * ({@code client/effects/setpiece/GirdersArt}). The drawing has the same cells ({@code tools/generate-town-buildings.py},
 * {@code picture_house}): change both.
 */
public final class GirdersGeometry {
    /** She walks backwards under the load between these, talking. */
    public static final int WALKS = 22, WALKED = 136;
    /** What she says there, and what she never gets to the end of: there is time to read the one before the other is up. */
    public static final int CRY = 6, ONES = 122;
    /** The bang, before the last word of it: everything of the strike is counted from it ({@link StrikeGeometry}). */
    public static final int BANG = 146;
    /** The lens goes up to the sky with them; the light goes into the sun; it comes down again to her face, and she has something to say. */
    public static final int SKY = BANG + 16, STRUCK = BANG + StrikeGeometry.HIT, GOD = BANG + 106, SAYS = GOD + 7;
    /** The ground shakes. */
    public static final int QUAKE = BANG + StrikeGeometry.QUAKE;
    /** The rope goes, and the load drops half a block and hangs by one strand. */
    public static final int ROPE = QUAKE + 28;
    /** Everyone has looked up. */
    public static final int LOOK = ROPE + 14;
    /** The lens starts along their faces. */
    public static final int FACES = ROPE + 34;
    /** The last strand. */
    public static final int GOES = ROPE + 78;
    /** The lens has stopped on one of them. */
    public static final int NO = ROPE + 84;
    /** Time all but stops. */
    public static final int SLOW = ROPE + 88;
    /** They run; they have her; they are out the other side. */
    public static final int RUN = ROPE + 110, OUT = ROPE + 168;
    /** How far from her their arms go out for her, and have her; and the tick the lens goes round to see it. */
    public static final float REACHES = 1.15F, HAS = .3F;
    public static final int HELD = ROPE + 145;
    /** Time comes back, and the iron is in the street. */
    public static final int BACK = ROPE + 178, IRON = ROPE + 185;
    /** The dust has cleared, and she is on her own feet, or nearly; what she has to say about it. */
    public static final int CLEAR = ROPE + 230, REELS = CLEAR - 10, HOW = CLEAR - 2;
    /** An old man comes out of his shop at a run, down the footpath past all of them, and is with the two of them; what he says; and the film is over. */
    public static final int COMES = CLEAR + 44, HERE = COMES + 68, LEAVE = HERE - 4, END = HERE + 46;
    /** The lens is on his door before it opens, and back with the two of them as he gets to them. */
    public static final int SEEN = COMES - 7, JOINS = COMES + 31;
    /** He is behind his door by now, where no lens looks: a screen may take a moment to hear of him. */
    public static final int THERE = COMES - 16;

    /** Where she starts talking, where she is when it falls, and where she is set down. */
    public static final Vec3 STARTS = new Vec3(4.9, 1, 2.5), UNDER = new Vec3(8.5, 1, 2.5), SAFE = new Vec3(14.5, 1, 2.6);
    /** The middle of the load as it hangs, and how many blocks of girder it is along, up and across. */
    public static final Vec3 LOAD = new Vec3(8.5, 10, 2);
    public static final int LONG = 7, HIGH = 2, WIDE = 2;
    /** How far it falls to lie on the paving. */
    public static final double FALLS = 8;
    /** The wheel it hangs from. */
    public static final Vec3 WHEEL = new Vec3(8.5, 12.1, 2.5);
    /** The lower half of Peter's shop door: the shop is always the same few steps from here ({@code town/TownPlan}), a block higher or lower at most. */
    public static final BlockPos DOOR = new BlockPos(-5, 1, 2);
    /** Where Peter stops: on the footpath before the two of them, between the scaffold's posts. */
    public static final Vec3 PETER_AT = new Vec3(14.4, 1, -.35);
    /** Where he comes running from, corner by corner: from behind his door, down the footpath outside the posts, and in to them. */
    private static final Vec3[] PETER = {new Vec3(-4.5, 1, 3.4), new Vec3(-4.5, 1, .8), new Vec3(-2.6, 1, -1.2), new Vec3(12.6, 1, -1.2), PETER_AT};
    /** How many blocks that is. */
    public static final double PETER_RUNS = runs();
    /** How far ahead of whoever has her she is carried, and how high off the ground. */
    static final double AHEAD = .6, LIFTED = .2;

    private GirdersGeometry() {}

    /** How far the load has come down at {@code t}, in blocks. */
    public static double drop(float t) {
        if (t < ROPE) return 0;
        double slipped = .5 * (1 - Math.exp(-(Math.min(t, GOES) - ROPE) / 3.0) * Math.cos((Math.min(t, GOES) - ROPE) * .9));
        if (t < GOES) return slipped;
        double x = Math.min(t, SLOW) - GOES, at = slipped + .011 * x * x;
        if (t < SLOW) return at;
        x = Math.min(t, BACK) - SLOW;
        at += .5 * (1 - Math.exp(-x / 5)) + .027 * x;
        if (t < BACK) return at;
        return at + (FALLS - at) * Math.pow(Mth.clamp((t - BACK) / (IRON - BACK), 0, 1), 1.6);
    }

    /** How far over it hangs at {@code t}, in degrees: its end over the way they are standing lower. */
    public static float tilt(float t) {
        if (t < ROPE) return 0;
        float slip = 5 * (1 - (float) Math.exp(-(t - ROPE) / 4) * Mth.cos((t - ROPE) * .7F));
        return slip + 9 * Mth.clamp((t - GOES) / (BACK - GOES), 0, 1) - (t > BACK ? 14 * Mth.clamp((t - BACK) / (IRON - BACK), 0, 1) : 0);
    }

    /** How fast time goes by at {@code t}, 1 for as it should: the dust and the sound keep to it. */
    public static float time(float t) {
        if (t < SLOW || t >= BACK + 4) return 1;
        return t < BACK ? Mth.lerp(Mth.clamp((t - SLOW) / 6, 0, 1), 1, .06F) : Mth.lerp((t - BACK) / 4, .06F, 1);
    }
    /** How many ticks have gone by for the falling things at {@code t}. */
    public static float gone(float t) {
        float g = Math.min(t, SLOW);
        for (float x = SLOW; x < t; x += 1) g += time(x) * Math.min(1, t - x);
        return g;
    }

    /** The middle of where they stand. */
    static final Vec3 ROUND = new Vec3(2.7, 1, 2.2);
    /** Where the {@code i}th stands: the runner first, nearest her, and nobody straight in front of anybody else. */
    public static Vec3 mark(int i) {
        double[][] all = {{3.6, 2.4}, {3.1, 1.25}, {3.0, 3.45}, {1.75, .45}, {2.1, 2.1}, {1.6, 1.2}, {1.5, 3.1}, {1.0, .4}, {.8, 2.2}};
        double[] m = all[i < all.length ? i : 1 + i % (all.length - 1)];
        return new Vec3(m[0], 1, m[1]);
    }

    /** Where she is at {@code t} until somebody has hold of her: backwards along the footpath, then stopped. */
    public static Vec3 lily(float t) {
        float k = Mth.clamp((t - WALKS) / (WALKED - WALKS), 0, 1);
        return STARTS.lerp(UNDER, k * (1 + .5F * k * (1 - k)));
    }

    /** How far she has reeled back from whoever put her down, by {@code t}: two steps and a half, none of them straight. */
    public static Vec3 reels(float t) {
        float k = Mth.clamp((t - REELS) / 34, 0, 1), on = (float) Math.sin(Math.PI * k);
        return new Vec3(.95 * k * (2 - k) + .05 * Math.sin(k * 19), 0, on * (.26 * Math.sin(k * 11) + .1));
    }
    private static double runs() {
        double all = 0;
        for (int i = 1; i < PETER.length; i++) all += PETER[i].distanceTo(PETER[i - 1]);
        return all;
    }
    /** How far he has run at {@code t}, in blocks: faster than anybody his age should be able to. */
    public static double peterRan(float t) {
        double k = Mth.clamp((t - COMES) / (HERE - COMES), 0, 1);
        return PETER_RUNS * (k - .035 * Math.sin(k * Math.PI * 2));
    }
    /** The spot {@code s} blocks along his way, its corners rounded off. */
    public static Vec3 peterAt(double s) {
        double round = Math.min(1, Math.min(s, PETER_RUNS - s));
        return round <= 0 ? corner(s) : corner(s - round).add(corner(s - round / 2)).add(corner(s)).add(corner(s + round / 2)).add(corner(s + round)).scale(.2);
    }
    private static Vec3 corner(double s) {
        for (int i = 1; i < PETER.length; i++) {
            double part = PETER[i].distanceTo(PETER[i - 1]);
            if (s <= part) return PETER[i - 1].lerp(PETER[i], Math.max(0, s / part));
            s -= part;
        }
        return PETER_AT;
    }
    /** Where Peter is at {@code t}, with nothing in his way. */
    public static Vec3 peter(float t) { return peterAt(peterRan(t)); }

    /** The way the run goes: from {@code from} to her, and through to the other side. */
    public static double length(Vec3 from) { return from.distanceTo(UNDER) + UNDER.distanceTo(SAFE); }
    /** Where the runner is at {@code t}: one pace the whole way. */
    public static Vec3 runner(float t, Vec3 from) {
        double s = length(from) * Mth.clamp((t - RUN) / (OUT - RUN), 0, 1), first = from.distanceTo(UNDER);
        return s < first ? from.lerp(UNDER, s / first) : UNDER.lerp(SAFE, (s - first) / UNDER.distanceTo(SAFE));
    }
    /** The tick they reach her on. */
    public static int grab(Vec3 from) { return RUN + (int) Math.ceil((OUT - RUN) * Math.max(0, from.distanceTo(UNDER) - AHEAD) / length(from)); }
    /** Where she is at {@code t} once they have her. */
    public static Vec3 carried(float t, Vec3 from) {
        float k = Mth.clamp((t - grab(from)) / 4, 0, 1), down = Mth.clamp((t - OUT + 5) / 5, 0, 1);
        return runner(t, from).add(AHEAD, LIFTED * k * (1 - down), 0);
    }
}
