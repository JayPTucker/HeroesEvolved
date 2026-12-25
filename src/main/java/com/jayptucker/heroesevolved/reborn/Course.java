package com.jayptucker.heroesevolved.reborn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.function.DoubleFunction;

/**
 * Where people run in a film: along a line drawn beforehand, on the ground the whole way, and round whatever stands in it. A town
 * is never drawn twice the same, so a line straight down its street goes through a notice board in one world and a well in the next, and
 * "the top of what is there" had everyone climb over the board, and Peter drop off a neighbour's roof (Jay, December 25, 2026).
 * The ground is followed from a height that is known at its start: nobody can get higher than a step at a time. Read by the
 * server that moves them and by the film that draws them, which look at the same blocks and find the same way.
 */
public final class Course {
    /** How far apart the places it is worked out at are, along and across. */
    private static final double STEP = .5;
    /** How far up is still a step, how far down is still a jump, and how much room a head wants. */
    private static final double UP = 1.05, DOWN = 4, HEAD = 1.8;
    /** Half as wide as somebody running, with room to swing an elbow. */
    private static final double HALF = .55, FEET = .3;
    /** Where across somebody the ground is looked at. */
    private static final double[] WIDE = {-HALF, -.25, 0, .25, HALF};
    /** How far before a thing they are out of its way. */
    private static final double ROUND = .6;
    /** What it costs to go through something, for all of them to go up or down a block, to swerve half a block, and to be off the line. */
    private static final double BLOCKED = 200, CLIMB = .8, SWERVE = .35, OFF = .06;

    private final DoubleFunction<Vec3> line, across;
    private final double from;
    private final double[] side, height;
    private final boolean clear, whole;

    private Course(DoubleFunction<Vec3> line, DoubleFunction<Vec3> across, double from, double[] side, double[] height, boolean clear, boolean whole) {
        this.line = line;
        this.across = across;
        this.from = from;
        this.side = side;
        this.height = height;
        this.clear = clear;
        this.whole = whole;
    }

    /**
     * The way for people running abreast in {@code lanes} (blocks across the line), who swerve together, so that nobody runs into anybody.
     *
     * @param line   the middle of the way {@code s} blocks along it; its height is not looked at
     * @param across one block to the right of the line there
     * @param ground how high the ground is at {@code from}
     * @param left   how far to that side of the line (less than none) they may go, and {@code right} to the other
     */
    static Course of(Level world, DoubleFunction<Vec3> line, DoubleFunction<Vec3> across, double from, double to, double ground, double left, double right, double... lanes) {
        int n = Math.max(2, (int) Math.ceil((to - from) / STEP) + 1), lo = (int) Math.ceil(left / STEP), wide = (int) Math.floor(right / STEP) - lo + 1, on = lanes.length;
        double[][] cost = new double[n][wide];
        double[][][] high = new double[n][wide][on];
        int[][] came = new int[n][wide];
        boolean whole = true;
        for (int i = 0; i < n; i++) {
            Vec3 mid = line.apply(from + i * STEP), a = across.apply(from + i * STEP);
            whole &= world.hasChunkAt(BlockPos.containing(mid));
            for (int k = 0; k < wide; k++) {
                cost[i][k] = Double.POSITIVE_INFINITY;
                for (int b = i == 0 ? k : Math.max(0, k - 1); b <= (i == 0 ? k : Math.min(wide - 1, k + 1)); b++) {
                    // (They start on the line, or as near it as there is room.)
                    double c = (i == 0 ? Math.abs(k + lo) * SWERVE * 2 : cost[i - 1][b] + Math.abs(k - b) * SWERVE) + Math.abs(k + lo) * OFF;
                    if (c >= cost[i][k]) continue;
                    double[] now = new double[on];
                    for (int j = 0; j < on; j++) {
                        double was = i == 0 ? ground : high[i - 1][b][j];
                        double off = (k + lo) * STEP + lanes[j], stands = floor(world, mid, a, off, was);
                        if (Double.isNaN(stands) || !room(world, mid, a, off, stands)) { c += BLOCKED; now[j] = was; } else { c += Math.abs(stands - was) * CLIMB / on; now[j] = stands; }
                    }
                    if (c >= cost[i][k]) continue;
                    cost[i][k] = c;
                    came[i][k] = b;
                    high[i][k] = now;
                }
            }
        }
        int best = 0;
        for (int k = 1; k < wide; k++) if (cost[n - 1][k] < cost[n - 1][best]) best = k;
        boolean clear = cost[n - 1][best] < BLOCKED;
        double[] raw = new double[n], side = new double[n];
        for (int i = n - 1, k = best; i >= 0; k = came[i][k], i--) raw[i] = (k + lo) * STEP;
        // Rounded off: people don't run in half blocks.
        for (int i = 0; i < n; i++) side[i] = (raw[Math.max(0, i - 2)] + 2 * raw[Math.max(0, i - 1)] + 3 * raw[i] + 2 * raw[Math.min(n - 1, i + 1)] + raw[Math.min(n - 1, i + 2)]) / 9;
        double[] height = new double[n];
        Arrays.fill(height, ground);
        return new Course(line, across, from, side, height, clear, whole);
    }

    /** The same way for whoever runs in {@code lane} of it, with the ground under their own feet. */
    Course lane(Level world, double lane, double ground) {
        double[] own = new double[side.length], height = new double[side.length];
        double was = ground;
        for (int i = 0; i < own.length; i++) {
            own[i] = side[i] + lane;
            double s = from + i * STEP, stands = floor(world, line.apply(s), across.apply(s), own[i], was);
            height[i] = was = Double.isNaN(stands) ? was : stands;
        }
        return new Course(line, across, from, own, height, clear, whole);
    }

    /** Whether there is a way with nothing in it. */
    public boolean clear() { return clear; }
    /** Whether all of the ground was there to be looked at. */
    boolean whole() { return whole; }

    private double read(double[] of, double s) {
        double x = Mth.clamp((s - from) / STEP, 0, of.length - 1);
        int i = Math.min(of.length - 2, (int) x);
        return Mth.lerp(x - i, of[i], of[i + 1]);
    }
    /** How high they stand {@code s} blocks along: not half way up a step. */
    private double ground(double s) { return height[Mth.clamp((int) Math.round((s - from) / STEP), 0, height.length - 1)]; }

    /** Where they are {@code s} blocks along it, going on ({@code way} 1) or coming back along it (-1): up a step a little before it, as a runner's feet are. */
    public Vec3 at(double s, int way) {
        double here = Math.max(ground(s), Math.max(ground(s + .45 * way), ground(s - .3 * way))), next = ground(s + 1.1 * way);
        Vec3 on = line.apply(s).add(across.apply(s).scale(read(side, s)));
        return new Vec3(on.x, Math.max(here, Mth.clamp(next, here - .5, here + 1) * .5 + here * .5), on.z);
    }

    /** What somebody whose feet were at {@code was} stands on there, their whole width of it, or NaN if they can't. */
    private static double floor(Level world, Vec3 mid, Vec3 across, double side, double was) {
        double stands = Double.NEGATIVE_INFINITY;
        for (double wide : WIDE) {
            double off = side + wide, top = floor(world, mid.x + across.x * off, mid.z + across.z * off, was);
            if (Double.isNaN(top)) return Double.NaN;
            // (On the higher of what is under their two feet, and not on what only an elbow is over: Peter stood half a block up beside a kerb.)
            if (Math.abs(wide) < FEET) stands = Math.max(stands, top);
        }
        return stands;
    }

    /** Whether there is as much room before and behind them: they are clear of a thing before they get to it, and only then swing back. */
    private static boolean room(Level world, Vec3 mid, Vec3 across, double side, double stands) {
        for (double on : new double[] {ROUND, -ROUND}) if (Double.isNaN(floor(world, mid.add(across.z * on, 0, -across.x * on), across, side, stands))) return false;
        return true;
    }

    /** The highest there is to stand on at one spot that can be stepped to from {@code was}, with room over it; NaN with none. */
    static double floor(Level world, double x, double z, double was) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(was + UP + HEAD), Mth.floor(z));
        double under = p.getY() + 1;
        for (int last = Mth.floor(was - DOWN); p.getY() >= last; p.move(Direction.DOWN)) {
            BlockState state = world.getBlockState(p);
            // Through leaves, and through a door: somebody opens it.
            VoxelShape shape = state.is(BlockTags.LEAVES) || state.getBlock() instanceof DoorBlock ? net.minecraft.world.phys.shapes.Shapes.empty() : state.getCollisionShape(world, p);
            double top;
            if (!shape.isEmpty()) top = p.getY() + shape.max(Direction.Axis.Y);
            else if (!state.getFluidState().isEmpty()) top = p.getY() + .9;
            else continue;
            if (top <= was + UP) return under - top >= HEAD ? top : Double.NaN;
            under = p.getY() + shape.min(Direction.Axis.Y);
        }
        return Double.NaN;
    }
}
