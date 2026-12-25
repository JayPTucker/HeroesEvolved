package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * The scene after the volume's title, while whoever fell lies in the crater (docs/the-new-world.md; the user, December 2026: "the
 * camera opening at an Endborn running into the throne room area of the leader ... Sir! They... they've landed. They're here
 * ... Find them. Every single one of them, before they find out what they are"): its beats, where everyone in it is, and the lens.
 * Every place is in the Halcyon Drift's own drawing ({@code tools/draft-freighter.py}, "the throne room"; {@code dungeon/FreighterGeometry}): x
 * down her length from the bow, so the runner comes in from the first hold at low x and the seat faces them from the far end.
 * The server's clock ({@link Landfall}), the film ({@code client/newworld/ThroneFilm}) and the bodies in it
 * ({@code entity/client/EndbornModel}) all read it.
 */
public final class ThroneGeometry {
    private ThroneGeometry() {}

    // ------------------------------------------------------------------ the beats, in ticks from the title's last black

    /** Nothing to see yet, only feet on iron plate and coming nearer; then up from it. */
    public static final int BLACK = 18, IN = 10;
    /** The runner comes round into the doorway off the hold's gantry, begins to stop, has stopped, and is down on one knee. */
    public static final int RUNS = 30, BRAKES = 63, STOPS = 75, KNEELS = 85;
    /** Cut: over the shoulder of the one in the seat, down at the runner; and the runner gets the words out. */
    public static final int SHOT_B = 82, SAYS = 96;
    /** Cut: up at the one in the seat. Nothing for a moment. Then the answer, and then black, at once. */
    public static final int SHOT_C = 170, ANSWERS = 190, CUT = 272;
    public static final int END = 282;
    /** All of it, as the server waits for it: the last of it is black, for the shut eyes to take over. */
    public static final int LENGTH = END + 6;
    /** How long after somebody skips it they begin to come round. */
    public static final int SKIPPED = 8;

    /**
     * What they say (the user's words; the First's as the user chose it on December 25, 2026: it sends them to look, so the first
     * nights are quiet, and what it doesn't want found out is {@link FeltGeometry}'s).
     */
    public static final String RUNNER_LINE = "Sir! They... they've landed. They're here.", KING_LINE = "Find them. Every single one of them, before they find out what they are.";
    /** Their voices in the box: the First's is the one it has under Noonday ({@code reborn/DeepHall}). */
    public static final int RUNNER_VOICE = 66, KING_VOICE = 34;

    // ------------------------------------------------------------------ the places, in the ship's cells

    /** The floor people walk on, the gantry outside the doors, and what the seat is raised on. */
    public static final double FLOOR = 9, GANTRY = 10, DAIS = 11, MIDDLE = 11.5;
    /** How much of her drawing is put up: the whole width of the hall, and enough of the hold outside its doors to run in from. */
    public static final BoundingBox SHOWN = new BoundingBox(40, 8, 0, 73, 16, 22);
    /** The doors (barred by the time anybody else comes aboard), and the bar across them: open here. */
    public static final BoundingBox DOORS = new BoundingBox(45, 10, 10, 46, 13, 12), BAR = new BoundingBox(47, 11, 10, 47, 11, 12);
    /** Light the film brings with it, where nothing is seen to give it: {x, y, z, how much}. */
    public static final int[][] LIGHTS = {{42, 13, 11, 12}, {46, 13, 11, 15}, {48, 13, 13, 15}, {52, 13, 14, 15}, {56, 13, 13, 15}, {61, 13, 11, 14}, {66, 13, 11, 12}};
    /** Her cell that is put over where they lie. */
    private static final int OVER_X = 57, OVER_Z = 11;

    /** Whose hips are where on the seat: its feet are on the dais. */
    public static final Vec3 KING = new Vec3(69.75, DAIS, MIDDLE);
    /** Those who stand along the way: {x, z}, facing across it. The first {@link #HAULERS} are Haulers, at the foot of the dais. */
    public static final double[][] GUARDS = {{62.6, 5.4}, {62.6, 17.4}, {53.5, 7.4}, {58.5, 7.4}, {53.5, 17.2}};
    public static final int HAULERS = 2;

    /** Blocks a tick, flat out, and how far a whole stride (a step with each foot) carries. */
    public static final double SPEED = .48, STRIDE = 4.6;
    /**
     * The way they come: along the gantry's far end, which is only two blocks wide, from the side the lens can't see; round into
     * the doorway, {@link #TURN} wide; and straight up the middle. {@link #FROM} is how far up the middle they would be as
     * {@link #RUNS} begins, had it all been straight.
     */
    private static final double ALONG = 43.9, TURN = 1.3, ROUND = TURN * Math.PI / 2, FROM = 42.5, OUT_OF_SIGHT = 3.5;

    /** How far the runner has come since {@link #RUNS} at {@code t} (less than nothing before it): flat out, then sliding to a stop. */
    public static double run(double t) {
        double flat = Math.min(t, BRAKES) - RUNS, slide = Mth.clamp(t - BRAKES, 0, STOPS - BRAKES);
        return SPEED * (flat + slide - slide * slide / (2 * (STOPS - BRAKES)));
    }
    /** Where the runner's feet are at {@code t}: off the gantry's height and down to the floor inside the doors. */
    public static Vec3 runner(double t) {
        double x = FROM + run(t), left = ALONG + TURN - x;
        if (left > ROUND) return new Vec3(ALONG, GANTRY, Math.max(OUT_OF_SIGHT, MIDDLE - TURN - (left - ROUND)));
        if (left > 0) return new Vec3(ALONG + TURN - TURN * Math.sin(left / TURN), GANTRY, MIDDLE - TURN + TURN * Math.cos(left / TURN));
        double down = Mth.clamp((x - 47.1) / 2.2, 0, 1);
        return new Vec3(x, Mth.lerp(down * down, GANTRY, FLOOR), MIDDLE);
    }
    /** Which way the runner faces at {@code t}: across her, then round, then up the middle. */
    public static float heads(double t) {
        return -90 * (1 - (float) Mth.clamp((ALONG + TURN - FROM - run(t)) / ROUND, 0, 1));
    }

    /** Where the ship's cell 0,0,0 goes so that the hall hangs over {@code struck}, as high as this world goes. */
    public static BlockPos corner(Vec3 struck, int top) {
        return new BlockPos(Mth.floor(struck.x) - OVER_X, top - 1 - SHOWN.maxY(), Mth.floor(struck.z) - OVER_Z);
    }

    // ------------------------------------------------------------------ the lens

    /** Where it is, what it looks at and how wide, at {@code t}: {x, y, z, x, y, z, degrees}. */
    public static double[] lens(float t) {
        if (t < SHOT_B) {
            // Beside the way in, going along with them as they come past, and round after them to who they are running to.
            double x = Mth.lerp(ease(t, BLACK - 6, STOPS + 8), 51.5, 58.2), y = Mth.lerp(ease(t, BLACK, STOPS), 10.9, 10.55);
            Vec3 runner = runner(t).add(0, 1.9, 0), doors = new Vec3(46.5, 11.6, MIDDLE), end = new Vec3(65.4, 11.7, 11.6);
            Vec3 at = doors.lerp(runner, ease(t, RUNS + 2, RUNS + 14)).lerp(end, ease(t, BRAKES - 9, STOPS + 4));
            return new double[] {x, y, 14.4, at.x, at.y, at.z, 62 - 14 * ease(t, BRAKES - 12, SHOT_B + 8)};
        }
        if (t < SHOT_C) {
            float in = ease(t, SHOT_B - 20, SHOT_C + 10);
            return new double[] {71.4 - .2 * in, 14.4, 10.45, 61.2, 9.4, 13 - .55 * in, 42 - 6 * in};
        }
        // Square to it, from below: the seat, its horns and the light are all the one shape round it. Nearer all the while.
        float in = ease(t, SHOT_C - 24, CUT + 24);
        return new double[] {63.9 + 2.4 * in, 11.95 + .25 * in, 12.2 - .5 * in, 69.5, 13.05 + .1 * in, 11.5, 42 - 4 * in};
    }

    /** From 0 at {@code from} to 1 at {@code to}, gathering way and slowing again. */
    public static float ease(double t, double from, double to) {
        float k = (float) Mth.clamp((t - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** How far open a mouth saying {@code line} is, {@code ticks} after it began, as the box types it: 0 to 1. */
    public static float mouth(String line, float ticks) {
        if (ticks < 0) return 0;
        float open = 0;
        for (int i = -1; i <= 1; i++) open += shape(line, ticks + i * .8F);
        return open / 3;
    }
    private static float shape(String line, float ticks) {
        int typed = DialogueTiming.shown(line, ticks);
        // Between sentences, and once it is all said, it is shut.
        if (typed <= 0 || typed >= line.length() || DialogueTiming.shown(line, ticks - 2) == typed) return 0;
        char c = Character.toLowerCase(line.charAt(typed - 1));
        return "aeiouy".indexOf(c) >= 0 ? 1 : Character.isLetter(c) ? .45F : .1F;
    }
}
