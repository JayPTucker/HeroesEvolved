package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Peter and Claire in Sylar's death (docs/the-living-seal.md, "His death and the black hole"), when either came to the
 * End with the party: they walk up to him as he kneels and tell him to his face what he did, before his last words; then
 * the hole takes them first. The user, December 21, 2026: "We will first see Peter holding onto claire's arm as she's in
 * the air and she's the first to fly into the black hole, peter jumps in after her screaming 'NO!' then all the other
 * players go in."
 *
 * <p>Who says what and when, where they stand, and where the hole has them at every tick, read by the server
 * ({@link Reckoning}) and by the film ({@code client/hole/LastCutFilm}), so the lens is on whoever speaks and finds them
 * where the server put them. With neither of them there every length here is 0 and the scene is as it was.</p>
 *
 * <p>Three clocks: the last cut's ({@link LastCutGeometry}, from his last hit); {@code u} for what they say, from
 * {@link LastCutGeometry#CUT_TICKS}; and {@code h} for the hole's hold on them, from {@link HoleGeometry#INRUSH_FROM}
 * after it opens (a little below zero as it first lifts her).</p>
 */
public final class ReckoningGeometry {
    private ReckoningGeometry() {}

    /** Which of the two came. */
    public enum Cast {
        NONE, CLAIRE, PETER, BOTH;

        public boolean claire() { return this == CLAIRE || this == BOTH; }
        public boolean peter() { return this == PETER || this == BOTH; }
        public static Cast of(boolean peter, boolean claire) { return peter ? claire ? BOTH : PETER : claire ? CLAIRE : NONE; }
        public static Cast of(int ordinal) { return values()[Mth.clamp(ordinal, 0, values().length - 1)]; }
    }

    public enum Who { CLAIRE, PETER, SYLAR }

    /**
     * How the film sees a line: all of them from the side; the speaker close; past his shoulder at the speaker; him past
     * the shoulder of whoever he answers; him close; both of them over him, from his eyes.
     */
    public enum View { WIDE, CLOSE, PAST_HIM, HIM, HIM_CLOSE, FROM_HIM }

    /** One line: when it is said (on {@code u}), by whom, its text's key, and how it is seen. */
    public record Line(int at, Who who, String key, View view) {
        public String text() { return "endgame.heroesevolved.reckoning." + key; }
    }

    // ------------------------------------------------------------------
    // What they say
    // ------------------------------------------------------------------

    private static Line line(int at, Who who, String key, View view) { return new Line(at, who, key, view); }

    /**
     * Each line has its whole time in the dialogue box (Speech.ticks) before the next is said: ReckoningGameTests reads
     * the words themselves and fails if one is cut short, so after changing a line, move the ones after it.
     */
    private static final Line[] BOTH = {
            line(12, Who.CLAIRE, "look", View.WIDE), line(102, Who.CLAIRE, "cage", View.CLOSE), line(244, Who.SYLAR, "cage_answer", View.HIM),
            line(350, Who.PETER, "light", View.PAST_HIM), line(468, Who.PETER, "how_many", View.CLOSE), line(577, Who.SYLAR, "list", View.HIM_CLOSE),
            line(685, Who.CLAIRE, "people", View.PAST_HIM), line(819, Who.PETER, "stops", View.FROM_HIM)};
    private static final Line[] PETER = {
            line(12, Who.PETER, "face", View.WIDE), line(99, Who.PETER, "light", View.CLOSE), line(217, Who.SYLAR, "light_answer", View.HIM),
            line(300, Who.PETER, "claire", View.PAST_HIM), line(452, Who.SYLAR, "list", View.HIM_CLOSE), line(560, Who.PETER, "end", View.FROM_HIM)};
    private static final Line[] CLAIRE = {
            line(12, Who.CLAIRE, "look", View.WIDE), line(102, Who.CLAIRE, "cage", View.CLOSE), line(244, Who.SYLAR, "cage_answer", View.HIM),
            line(350, Who.CLAIRE, "lived", View.PAST_HIM), line(481, Who.SYLAR, "list", View.HIM_CLOSE), line(589, Who.CLAIRE, "end", View.FROM_HIM)};

    public static Line[] lines(Cast cast) {
        return switch (cast) { case BOTH -> BOTH; case PETER -> PETER; case CLAIRE -> CLAIRE; case NONE -> new Line[0]; };
    }

    /** How long they face him, between the last cut and his last words. */
    public static int talk(Cast cast) { return switch (cast) { case BOTH -> 935; case PETER -> 723; case CLAIRE -> 752; case NONE -> 0; }; }

    /** The line being said {@code u} ticks in (before the first, the first), or -1 with nobody there. */
    public static int current(Cast cast, float u) {
        Line[] lines = lines(cast);
        int now = lines.length == 0 ? -1 : 0;
        for (int i = 0; i < lines.length; i++) if (u >= lines[i].at) now = i;
        return now;
    }

    /** Who he looks at through line {@code i}: whoever speaks, or whoever he is answering. */
    public static Who heard(Cast cast, int i) {
        Line[] lines = lines(cast);
        for (int k = i; k >= 0; k--) if (lines[k].who != Who.SYLAR) return lines[k].who;
        return cast.claire() ? Who.CLAIRE : Who.PETER;
    }

    /**
     * Whether line {@code i} is thrown at him with the whole arm (StoryActorEntity.Pose.ACCUSE); never the first (she only
     * makes him look at her) and never two of one speaker's in a row, so the arm comes down and goes out again.
     */
    public static boolean thrown(Cast cast, int i) {
        Line[] lines = lines(cast);
        return i > 0 && lines[i].who != Who.SYLAR && !(lines[i - 1].who == lines[i].who && thrown(cast, i - 1));
    }

    // ------------------------------------------------------------------
    // Where they stand (the cut's clock, then u)
    // ------------------------------------------------------------------

    /** They come forward as he cracks, and stand over him just after he is down. */
    public static final int WALK_FROM = 126, ARRIVED = LastCutGeometry.CUT_TICKS + 10;
    /** He lifts his face to them as she tells him to: by this long after the first line. */
    public static final int LOOKS_UP = 16;

    /** Where each stands over him, out along the stabber's way and to the side; the nearer of the two leads. */
    private static final double[] NEAR = {2.0, 1.2}, BESIDE = {.75, 2.25};
    /** Where they watch the last cut from, the same way. */
    private static final double[] WATCH_NEAR = {3.0, 6.6}, WATCH_BESIDE = {.9, 7.2};

    private static double[] mark(Cast cast, Who who, boolean watching) {
        boolean near = cast != Cast.BOTH || who == Who.CLAIRE;
        return watching ? near ? WATCH_NEAR : WATCH_BESIDE : near ? NEAR : BESIDE;
    }

    private static Vec3 beside(Vec3 sylar, Vec3 facing, Vec3 to, double[] at) { return sylar.add(facing.scale(at[0])).add(to.scale(at[1])); }

    /** Where {@code who} stands over him (at his height); {@code to} is the side they stand on, flat. */
    public static Vec3 mark(Cast cast, Who who, Vec3 sylar, Vec3 facing, Vec3 to) { return beside(sylar, facing, to, mark(cast, who, false)); }

    /** Where {@code who} watches the last cut from. */
    public static Vec3 watch(Cast cast, Who who, Vec3 sylar, Vec3 facing, Vec3 to) { return beside(sylar, facing, to, mark(cast, who, true)); }

    /** Where {@code who} is {@code t} ticks after his last hit (the last cut's clock), walking up to him. */
    public static Vec3 coming(Cast cast, Who who, Vec3 sylar, Vec3 facing, Vec3 to, float t) {
        float k = Mth.clamp((t - WALK_FROM) / (ARRIVED - WALK_FROM), 0, 1);
        return watch(cast, who, sylar, facing, to).lerp(mark(cast, who, sylar, facing, to), k);
    }

    // ------------------------------------------------------------------
    // The hole's hold on them (h; the victory's clock before it)
    // ------------------------------------------------------------------

    /** They run for it as he raises his hands (the victory's clock), and are braced where it catches them by the second. */
    public static final int RUN_FROM = EndGeometry.HOLE_LINE + 14, CAUGHT = EndGeometry.HOLE_OPEN + HoleGeometry.INRUSH_FROM - 20;
    /** How far across from under the hole it catches them, tried in this order. */
    public static final double[] ACROSS = {12, 10, 14, 8, 6};

    /** Her feet leave the ground, and she is stretched out in the air by the second. */
    public static final int LIFT = -14, LIFTED = -2;
    /** Her wrist begins to slide through his hands, and is gone from them: she flies in. */
    public static final int SLIDE = 74, SLIP = 100;
    /** "NO!": then he runs after her, and leaps. */
    public static final int CRY = 107, CHASE = 124, LEAP = 136;
    /** How long the hole takes to fly either of them into its heart. */
    public static final int FLIGHT = 30;
    /** Alone, it tears them off their feet here. */
    public static final int TORN = 44;

    /**
     * How long the hole's scene with them lasts before it turns on the players: whole jolts of it
     * ({@link HoleGeometry#JOLT_EVERY}), so the players' own fight against it (one gesture, begun with this scene) stays
     * in step.
     */
    public static int pair(Cast cast) { return switch (cast) { case BOTH -> 176; case PETER, CLAIRE -> 88; case NONE -> 0; }; }

    /** When {@code who} leaves the ground (or his hands) for its heart. */
    public static int flies(Cast cast, Who who) { return cast != Cast.BOTH ? TORN : who == Who.CLAIRE ? SLIP : LEAP; }

    /** When {@code who} is gone into it. */
    public static int gone(Cast cast, Who who) { return flies(cast, who) + FLIGHT; }

    /**
     * Their clasped hands from his feet: this far toward the hole and this high, his weight thrown back against her
     * (measured from the drawn palms: RECKONING_PALMS in ReckoningPreview's log).
     */
    public static final double CLASP_OUT = .2, CLASP_UP = 1.58;
    /** From her palm to the middle of her body, her arm stretched out past her head, and how far off that line it lies. */
    static final double REACHED = .9, RAISED = .19;
    /** Half a body: actors turn about their middle in the air. */
    static final double MIDDLE = .9;
    /** The steepest and flattest she streams toward it. */
    private static final double FLATTEST = 22, STEEPEST = 38;

    /** The way across from {@code hold} to under the hole, flat. */
    public static Vec3 across(Vec3 hold, Vec3 core) { return LastCutGeometry.facing(hold, core, new Vec3(0, 0, 1)); }

    /** The way she streams from his hands toward the hole. */
    public static Vec3 stream(Vec3 hold, Vec3 core) {
        Vec3 flat = across(hold, core);
        double far = Math.hypot(core.x - hold.x, core.z - hold.z);
        double up = Math.toRadians(Mth.clamp(Math.toDegrees(Math.atan2(core.y - hold.y - CLASP_UP, far)), FLATTEST, STEEPEST));
        return flat.scale(Math.cos(up)).add(0, Math.sin(up), 0);
    }

    /** How far it has dragged him, a jerk at a time, his heels dug in. */
    private static double dragged(float h) {
        double way = 0;
        for (int at = 11; at < SLIP; at += 22) way += .26 * smooth((h - at) / 6);
        return way;
    }

    /** Where Peter's feet are at {@code h} (at the height of the ground where it caught him until he leaves it). */
    public static Vec3 peter(Cast cast, Vec3 hold, Vec3 core, float h) {
        Vec3 flat = across(hold, core);
        if (cast != Cast.BOTH) return h < TORN ? hold : in(hold, core, (h - TORN) / FLIGHT, -1);
        if (h < SLIP) return hold.add(flat.scale(dragged(h)));
        // Thrown forward after her as her hand goes, then the run at it.
        double way = dragged(SLIP) + .55 * smooth((h - CRY + 3) / 6) + .3 * Mth.clamp(h - CHASE, 0, LEAP - CHASE);
        Vec3 at = hold.add(flat.scale(way));
        return h < LEAP ? at : in(at, core, (h - LEAP) / FLIGHT, -1);
    }

    /** Where Claire's feet are at {@code h}: by him, then out in the air at the end of his arms, then in. */
    public static Vec3 claire(Cast cast, Vec3 hold, Vec3 core, float h) {
        if (cast != Cast.BOTH) return h < TORN ? hold : in(hold, core, (h - TORN) / FLIGHT, 1);
        Vec3 beside = hold.add(across(hold, core).scale(.95));
        if (h <= LIFT) return beside;
        Vec3 held = held(hold, core, Math.min(h, SLIP));
        if (h < LIFTED) return beside.lerp(held, smooth((h - LIFT) / (LIFTED - LIFT)));
        return h < SLIP ? held : in(held, core, (h - SLIP) / FLIGHT, 1);
    }

    /** Their clasped hands at {@code h}. */
    public static Vec3 clasp(Vec3 hold, Vec3 core, float h) {
        return peter(Cast.BOTH, hold, core, Math.min(h, SLIP - .01F)).add(across(hold, core).scale(CLASP_OUT)).add(0, CLASP_UP, 0);
    }

    private static Vec3 held(Vec3 hold, Vec3 core, float h) {
        // Out to the ends of their fingers as her wrist slides through his hands; tugged as he is.
        double slid = .3 * Mth.square(Mth.clamp((h - SLIDE) / (SLIP - SLIDE), 0, 1));
        Vec3 stream = stream(hold, core), over = across(hold, core).cross(new Vec3(0, 1, 0)).cross(stream).normalize();
        return clasp(hold, core, h).add(stream.scale(REACHED + slid)).subtract(over.scale(RAISED)).subtract(0, MIDDLE, 0);
    }

    /** Off into its heart, {@code k} of the way, as the players are swept ({@link HoleGeometry#sweep}). */
    private static Vec3 in(Vec3 from, Vec3 core, float k, int turn) { return HoleGeometry.sweep(from, core.subtract(0, MIDDLE, 0), Mth.clamp(k, 0, 1), turn); }

    private static double smooth(double k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
}
