package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The numbers of "Nine-fifteen", the film the red lamp's tunnel ends in (docs/the-nine-fourteen.md): what the server ({@link NineFifteen}), the lens
 * ({@code client/reborn/NineFifteenFilm}) and its music read. Places are {out of the mouth, off the middle of it, toward the north}: Hugh stands outside and
 * looks in, and the lens keeps to the north of the line between him and the dark.
 */
public final class NineFifteenGeometry {
    private NineFifteenGeometry() {}

    /** It arrives. He gets his cap off. There are feet in the dust. Nell. He puts his hand up too; and hers comes down. He is on his knee, and she runs. */
    public static final int BOOM = 70, FACE = 96, UNCAPS = 98, DUST = 150, COMES = 200, HER = 250, WAVES = 266, ANSWERS = 286, DOWN = 306, KNEELS = 318, REACHES = 346;
    /** The bricks; and the arm in them, which drops to clear. */
    public static final int BRICKS = 422, DROPS = 442, ENDS = 474;
    /** How long somebody takes from the dark to where they stop. */
    public static final int WALK = 70;
    public record Line(int at, boolean hers, String text) {}
    public static final Line LATE = new Line(REACHES + 4, true, "You're late."), KNOW = new Line(REACHES + 34, false, "I know, love.");

    public static final double HUGH = 6.4, INSIDE = -4.5, WAITS = 2.6, HELD = 5.72;
    /** Where his cap lies. */
    public static final double[] CAP = {5.95, .74};

    /** One who comes out: when, and to where. */
    public record Comes(int at, double out, double aside) {
        /** Where they are at {@code t}, or null while nobody can see them. */
        public double @Nullable [] walks(float t) {
            if (t < at) return null;
            double k = stops((t - at) / WALK);
            return new double[] {Mth.lerp(k, INSIDE, out), Mth.lerp(k, aside * .6, aside)};
        }
    }
    /** At one pace, and slower over the last of it. */
    private static double stops(double k) { k = Mth.clamp(k, 0, 1); return k < .7 ? k / .85 : 1 - (1 - k) * (1 - k) / (.3 * .85 * 2); }
    /** The six, in the order they are carried off the train in ({@link TunnelGeometry#ABOARD}). */
    public static final List<Comes> SIX = List.of(new Comes(156, 3, 2.3), new Comes(168, 3.1, -2), new Comes(178, 1.4, 2.9), new Comes(184, 1.2, -1.7), new Comes(190, 1.7, -3.2), new Comes(196, .5, 1.9));
    /** Whoever was in there, and first of them the one with Redshift: just behind her. */
    private static final List<Comes> ROUND = List.of(new Comes(206, 1.5, .95), new Comes(200, .1, -2.7), new Comes(204, -.1, 3.4), new Comes(210, -.4, -.8), new Comes(212, -.9, 1.6), new Comes(214, -1, -2), new Comes(216, -1.5, .4), new Comes(218, -1.6, 2.9));
    public static Comes round(int i) { return ROUND.get(Math.floorMod(i, ROUND.size())); }

    /** Nell: out of the dust with her hand up; and at him. */
    public static double @Nullable [] nell(float t) {
        if (t < COMES) return null;
        if (t < KNEELS) return new double[] {Mth.lerp(stops((t - COMES) / WALK), INSIDE, WAITS), 0};
        double k = Mth.clamp((t - KNEELS) / (REACHES - KNEELS), 0, 1);
        return new double[] {Mth.lerp(k * k * (1.6 - .6 * k), WAITS, HELD), 0};
    }

    /** That far out of the mouth, that high over the ground and that far to the north of the middle, in the world: {@code corner} is the tunnel's cell 0,0,0. */
    public static Vec3 at(Vec3 corner, double out, double high, double aside) { return corner.add(TunnelGeometry.MOUTH - out, TunnelGeometry.FEET + high, TunnelGeometry.MZ - aside); }
    public static Vec3 at(Vec3 corner, double[] place, double high) { return at(corner, place[0], high, place[1]); }

    /** Where the arm's pin is, in what came out with it; and how far it has dropped from level at {@code t}, in radians: past clear, and back to it. */
    public static final double[] PIN = {-1.1, 1.78, 4.6};
    public static final double CLEAR = .6;
    public static double drops(float t) {
        double k = Mth.clamp((t - DROPS) / 5, 0, 1), back = t - DROPS - 5;
        return CLEAR * k * k + (back > 0 ? .1 * Math.exp(-back * .28) * Math.sin(back * 1.1) : 0);
    }
}
