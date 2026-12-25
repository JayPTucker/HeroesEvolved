package com.jayptucker.heroesevolved.reborn;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The run out of town after the girders, in ticks and blocks: Lily in front of the street with her arms out, and behind her Peter
 * and everyone after him; down the main street; past the last lamp; one look back; into the wheat. Read by the server that moves everyone
 * ({@link Leaving}) and by the film ({@code client/reborn/LeavingFilm}). Each of its five pieces starts in the dark, and that is
 * when they are moved to where it starts.
 */
public final class LeavingGeometry {
    /** Each piece's first tick (its dark is over by {@link #EASE} later) and its last. */
    public static final int[] FROM = {0, 86, 162, 238, 356}, TO = {78, 152, 228, 326, 426};
    public static final int STREET = 1, LAMP = 2, LOOK = 3, WHEAT = 4;
    /** How long each piece takes to go dark, and to come out of it. */
    public static final int EASE = 7;
    public static final int END = 440;
    /** Blocks a tick at a run. */
    public static final double PACE = .3;
    /** How far from the last lamp each piece starts, along the way (in town: less than none), and the last from the barn's door. */
    private static final double[] STARTS = {0, -44, -8, 37, 0};
    private static final double SHORT = 46;
    /** Whoever looks back runs this many ticks first, and turns round in this many. */
    public static final int RUNS_ON = 24, TURNS = 12;
    /** Where Lily is on the street as somebody looks back; how long into that she stands looking after them, and how fast she walks home then. */
    public static final double SHE_STANDS = -9, SHE_WALKS = .055;
    public static final int SHE_TURNS = 56;
    /** How far in front of the first of them Peter runs, and how far across the way. */
    public static final double LEADS = 2.5, HIS_LANE = -.45;

    private LeavingGeometry() {}

    /** The way out: down the main street to the last lamp, straight on to the bend, and across to the barn's door. */
    public record Way(Vec3 lamp, Vec3 bend, Vec3 door) {
        public static Way of(List<BlockPos> places) { return new Way(flat(places.get(0)), flat(places.get(1)), flat(places.get(2))); }
        private static Vec3 flat(BlockPos at) { return new Vec3(at.getX() + .5, 0, at.getZ() + .5); }
        double first() { return lamp.distanceTo(bend); }
        public double length() { return first() + bend.distanceTo(door); }
        /** Which way it goes at {@code s} blocks past the lamp. */
        public Vec3 ahead(double s) {
            Vec3 a = bend.subtract(lamp).normalize(), b = door.subtract(bend).normalize();
            // Round the bend, not on a point.
            return a.lerp(b, Mth.clamp((s - first() + 4) / 8, 0, 1)).normalize();
        }
        /** {@code s} blocks past the lamp and {@code lane} to the right of its middle; its height is {@link #stood}'s. */
        public Vec3 at(double s, double lane) {
            Vec3 on = s < first() ? lamp.add(bend.subtract(lamp).normalize().scale(s)) : bend.add(door.subtract(bend).normalize().scale(s - first()));
            Vec3 a = ahead(s);
            return on.add(-a.z * lane, 0, a.x * lane);
        }
    }

    /** Which piece {@code t} is in (the dark after a piece belongs to the next). */
    public static int piece(float t) {
        int i = 0;
        while (i + 1 < FROM.length && t >= TO[i]) i++;
        return i;
    }

    /** How black it is. */
    public static float black(float t) {
        int i = piece(t);
        if (t < FROM[i]) return 1;
        return Math.max(1 - Mth.clamp((t - FROM[i]) / EASE, 0, 1), Mth.clamp((t - (TO[i] - EASE)) / EASE, 0, 1));
    }

    /** The {@code i}th of them: how far across the way, and how far behind the first. */
    public static double lane(int i) { return new double[] {.2, -1.15, 1.35}[i % 3]; }
    /** The same in one piece: past the lamp the lens stands to the right of the way, so nobody runs there. */
    public static double lane(int i, int piece) { return piece == LAMP || piece == LOOK ? new double[] {.2, -1.15, -2.4}[i % 3] : lane(i); }
    public static double behind(int i) { return i / 3 * 1.8 + new double[] {0, .7, 1.1}[i % 3]; }

    /** How far past the lamp the {@code i}th is at {@code t}, in the pieces on the way. */
    public static double along(Way way, int i, float t, boolean looks) {
        int piece = piece(t);
        float gone = Math.max(0, t - FROM[piece]);
        double from = piece == WHEAT ? way.length() - SHORT : STARTS[piece];
        // Whoever looks back slows, and stands.
        if (piece == LOOK && looks) { float k = Math.min(gone, RUNS_ON); return from + PACE * (k - k * k / (3.2F * RUNS_ON)); }
        return from + PACE * gone - behind(i);
    }

    /** How far from the ground's bottom somebody stands at {@code at}: up a step a little before it, as a runner's feet are. */
    public static Vec3 stood(Level world, Vec3 at, Vec3 ahead) {
        double here = Math.max(top(world, at), Math.max(top(world, at.add(ahead.scale(.45))), top(world, at.subtract(ahead.scale(.3)))));
        double next = top(world, at.add(ahead.scale(1.1)));
        return new Vec3(at.x, Math.max(here, Mth.clamp(next, here - .5, here + 1) * .5 + here * .5), at.z);
    }
    /** How thick a roof may be for somebody to run in under it, and how far down its floor may lie. */
    private static final int ROOF = 2, UNDER = 9;

    /**
     * The top of what there is to stand on at {@code at}, whichever side asks: under a shelter or a lamp's arm, not on it. (From
     * {@code MOTION_BLOCKING}, one of the two maps a client is sent: any other reads as the bottom of the world there.)
     */
    public static double top(Level world, Vec3 at) {
        int x = Mth.floor(at.x), z = Mth.floor(at.z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        double found = Double.NaN;
        int open = 0, solid = 0;
        for (int i = 0, last = 24; i < last; i++, p.move(0, -1, 0)) {
            BlockState state = world.getBlockState(p);
            VoxelShape shape = state.is(BlockTags.LEAVES) ? Shapes.empty() : state.getCollisionShape(world, p);
            if (shape.isEmpty() && !state.getFluidState().isEmpty()) return Double.isNaN(found) ? p.getY() + .9 : found;
            if (shape.isEmpty()) { open++; solid = 0; continue; }
            // The first there is; and then whatever has room to run on under that, if daylight gets in there.
            if (Double.isNaN(found) || open >= 2 && world.getBrightness(LightLayer.SKY, p.above()) >= 9) {
                if (Double.isNaN(found)) last = i + UNDER;
                found = p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                solid = 0;
            }
            open = 0;
            if (++solid > ROOF) break;
        }
        return Double.isNaN(found) ? at.y : found;
    }

    // ------------------------------------------------------------------ before the picture house

    /** Which way along its front is out of town: 1 the way its drawing's x goes, -1 the other. */
    public static int out(Way way, Vec3 east) { return way.bend.subtract(way.lamp).dot(east) >= 0 ? 1 : -1; }
    /** In its drawing: where Lily stands with the street before her, and whoever is {@code behind} the first, in {@code lane}, at {@code t}. */
    public static final Vec3 LILY = new Vec3(15.1, 1, .9);
    private static Vec3 runs(int out, double behind, double lane, float t) { return new Vec3(15.1 + out * (3.2 + PACE * Math.max(0, t) - behind * .8), 1, -1.6 - lane); }

    // ------------------------------------------------------------------ where each of them is

    /** Which of {@code n} looks back: the one who ran is looked at enough. */
    public static int looks(int n) { return n > 1 ? 1 : 0; }
    /** Where the {@code i}th of {@code n} is at {@code t}: before the picture house at {@code spot}, and then along the way. */
    public static Vec3 place(Level world, Way way, com.jayptucker.heroesevolved.town.PictureHouse.Spot spot, int i, int n, float t) {
        if (piece(t) == 0) return before(world, way, spot, behind(i), lane(i), t);
        double s = along(way, i, t, i == looks(n));
        return stood(world, way.at(s, lane(i, piece(t))), way.ahead(s));
    }
    /** Where Peter is at {@code t}: in front of all of them, the whole way. */
    public static Vec3 peter(Level world, Way way, com.jayptucker.heroesevolved.town.PictureHouse.Spot spot, float t) {
        if (piece(t) == 0) return before(world, way, spot, -LEADS, HIS_LANE, t);
        double s = along(way, 0, t, false) + LEADS;
        return stood(world, way.at(s, HIS_LANE), way.ahead(s));
    }
    private static Vec3 before(Level world, Way way, com.jayptucker.heroesevolved.town.PictureHouse.Spot spot, double behind, double lane, float t) {
        Vec3 in = runs(out(way, spot.at(1, 0, 0).subtract(spot.at(0, 0, 0))), behind, lane, t), at = spot.at(in.x, in.y, in.z);
        return new Vec3(at.x, top(world, at), at.z);
    }
}
