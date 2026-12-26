package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Peter and Claire in Sylar's death (docs/the-living-seal.md, "His death and the black hole"), when either came to the
 * End with the party: they walk up to him (on his knee, or held up off his feet by Peter: {@link GripGeometry}, which also
 * has the wave that throws them) and tell him to his face what he did, before his last words; then the hole takes them first. The user, December 21, 2026: "We will first see Peter holding onto claire's arm as she's in
 * the air and she's the first to fly into the black hole, peter jumps in after her screaming 'NO!' then all the other
 * players go in." And, December 23, 2026: "Peter would shout to the space-time user after his powers are taken, saying to
 * stop time as claire begins to fly away, which may pan to the space-time user trying to stop it, then their powers get
 * taken, then back to peter diving in, then the space time user gets sucked in and everyone else" ({@link HaltGeometry}).
 * And: "Make sure it's visible of Claire's powers being sucked away and then Peter's as he loses
 * the strength to hold on ... the camera should zoom in on their arms, too. Different camera angles of the other players
 * then maybe a slow-mo scene of Peter losing grip of Claire and her going into the black hole."
 *
 * <p>Who says what and when, where they stand, and where the hole has them at every tick, read by the server
 * ({@link Reckoning}) and by the film ({@code client/hole/LastCutFilm}), so the lens is on whoever speaks and finds them
 * where the server put them. With neither of them there every length here is 0 and the scene is as it was.</p>
 *
 * <p>Three clocks: the last cut's own ({@link LastCutGeometry#cut}, from his last hit); {@code u} for what they say, from
 * {@link LastCutGeometry#CUT_TICKS}; and {@code h} for the hole's hold on them, from {@link HoleGeometry#INRUSH_FROM}
 * after it opens (a little below zero as it first lifts her). Part of {@code h} is in slow motion: {@link #moved} is how
 * much of it bodies, light and dust have moved through, and everything seen in it goes by that.</p>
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
            line(685, Who.CLAIRE, "people", View.PAST_HIM), line(819, Who.PETER, "stops", View.FROM_HIM), line(935, Who.CLAIRE, "suffer", View.CLOSE)};
    private static final Line[] PETER = {
            line(12, Who.PETER, "face", View.WIDE), line(99, Who.PETER, "light", View.CLOSE), line(217, Who.SYLAR, "light_answer", View.HIM),
            line(300, Who.PETER, "claire", View.PAST_HIM), line(452, Who.SYLAR, "list", View.HIM_CLOSE), line(560, Who.PETER, "end", View.FROM_HIM)};
    private static final Line[] CLAIRE = {
            line(12, Who.CLAIRE, "look", View.WIDE), line(102, Who.CLAIRE, "cage", View.CLOSE), line(244, Who.SYLAR, "cage_answer", View.HIM),
            line(350, Who.CLAIRE, "lived", View.PAST_HIM), line(481, Who.SYLAR, "list", View.HIM_CLOSE), line(589, Who.CLAIRE, "end", View.FROM_HIM), line(752, Who.CLAIRE, "suffer", View.CLOSE)};

    public static Line[] lines(Cast cast) {
        return switch (cast) { case BOTH -> BOTH; case PETER -> PETER; case CLAIRE -> CLAIRE; case NONE -> new Line[0]; };
    }

    /** How long they face him, between the last cut and his last words. */
    public static int talk(Cast cast) { return switch (cast) { case BOTH -> 1069; case PETER -> 723; case CLAIRE -> 886; case NONE -> 0; }; }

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
     * Whether line {@code i} is thrown at him with the whole arm (StoryActorEntity.Pose.ACCUSE, or for Peter, whose hand
     * is out holding him, CLENCH: it shuts on him harder); never the first (she only
     * makes him look at her) and never two of one speaker's in a row, so the arm comes down and goes out again.
     */
    public static boolean thrown(Cast cast, int i) {
        Line[] lines = lines(cast);
        return i > 0 && lines[i].who != Who.SYLAR && !(lines[i - 1].who == lines[i].who && thrown(cast, i - 1));
    }

    // ------------------------------------------------------------------
    // Where they stand (the cut's clock, then u)
    // ------------------------------------------------------------------

    /** They come forward as he cracks (once Peter has him up off his feet, if he came), and are before him by the second (the cut's own clock). */
    public static int walks(Cast cast) { return cast.peter() ? GripGeometry.UP + 3 : LastCutGeometry.CRACK + 6; }
    public static final int ARRIVED = LastCutGeometry.CUT_TICKS + 10;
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

    /** Where {@code who} is at {@code t} on the last cut's own clock ({@link LastCutGeometry#cut}), walking up to him. */
    public static Vec3 coming(Cast cast, Who who, Vec3 sylar, Vec3 facing, Vec3 to, float t) {
        float k = Mth.clamp((t - walks(cast)) / (ARRIVED - walks(cast)), 0, 1);
        return watch(cast, who, sylar, facing, to).lerp(mark(cast, who, sylar, facing, to), k);
    }

    // ------------------------------------------------------------------
    // The hole's hold on them (h; the victory's clock before it)
    // ------------------------------------------------------------------

    /** How far across from under the hole it catches them, tried in this order. */
    public static final double[] ACROSS = {12, 10, 14, 8, 6};

    /** Her feet leave the ground, and she is stretched out in the air by the second. */
    public static final int LIFT = -14, LIFTED = -2;
    /** Claire's hands go to her mouth at what he has turned into; and she has the first word of what she thinks of it out when it lifts her off the ground at {@link #LIFT}. */
    public static final int GASPS = LIFT - 28, HOLY = LIFT - 10;
    /** Her power is torn out of her, then his out of him: from here, for this long. */
    public static final int HERS = 84, HERS_FOR = 48, HIS = 140, HIS_FOR = 56;
    /** His strength goes with it: down on one knee, still holding on (2 past a heave: ActorMotion keeps the heaves in step). */
    public static final int LOSES = 178, KNELT = 14;
    /** Her arm begins to slide through his hands, a jerk at a time. */
    public static final int SLIDE = 208;
    /** The players, this many looks at them of this long each (two of the hole's jolts). */
    public static final int LOOKS = 3, LOOK = 2 * HoleGeometry.JOLT_EVERY, PLAYERS = 252;
    /** The slow motion: into it, held, and out of it again; and the least of its pace things move at meanwhile. */
    public static final int SLOW_FROM = PLAYERS + LOOKS * LOOK, SLOW_IN = 10, SLOW_HOLD = 40, SLOW_OUT = 20;
    public static final float SLOWEST = .2F;
    /** Her hand is gone from his: she flies in. */
    public static final int SLIP = SLOW_FROM + 22;
    /**
     * She is going, and he turns to whoever here can stop time and shouts for it; from the second it is them
     * ({@link HaltGeometry}: with nobody here who can, the players, who can't get to her either); and back to him.
     */
    public static final int STOP = SLOW_FROM + SLOW_IN + SLOW_HOLD + SLOW_OUT + 8, TRY = STOP + 40, GOES = TRY + HaltGeometry.TICKS;
    /** The hole has the last of her as he screams it ("NO!"): then he runs after her, and leaps. */
    public static final int CRY = GOES + 13, CHASE = CRY + 18, LEAP = CHASE + 12;
    /** How long the hole takes to fly either of them into its heart (at the world's own pace). */
    public static final int FLIGHT = 30;
    /**
     * With only one of them: their power torn out from here, for this long; the players; their shout to whoever can stop
     * time, and the try; and off their feet.
     */
    public static final int ONE_TORN = 34, ONE_TORN_FOR = 44, ONE_PLAYERS = 88, ONE_STOP = ONE_PLAYERS + 2 * LOOK, ONE_TRY = ONE_STOP + 40,
            TORN = ONE_TRY + HaltGeometry.TICKS + 4;

    /**
     * How long the hole's scene with them lasts before it turns on the players: whole jolts of it
     * ({@link HoleGeometry#JOLT_EVERY}), so the players' own fight against it (one gesture, begun with this scene) stays
     * in step.
     */
    public static int pair(Cast cast) { return switch (cast) { case BOTH -> 605; case PETER, CLAIRE -> 297; case NONE -> 0; }; }

    /** When whichever of them is here shouts to the one who can stop time. */
    public static int shouts(Cast cast) { return cast == Cast.BOTH ? STOP : ONE_STOP; }
    /** Whether {@code who} is turned to them, shouting it, at {@code h}: until the film has seen what comes of it. */
    public static boolean shouting(Cast cast, Who who, float h) {
        return who == (cast.peter() ? Who.PETER : Who.CLAIRE) && h >= shouts(cast) && h < (cast == Cast.BOTH ? GOES : TORN);
    }

    /** When {@code who}'s power begins to be torn out of them, and for how long. */
    public static int tearFrom(Cast cast, Who who) { return cast != Cast.BOTH ? ONE_TORN : who == Who.CLAIRE ? HERS : HIS; }
    public static int tearFor(Cast cast, Who who) { return cast != Cast.BOTH ? ONE_TORN_FOR : who == Who.CLAIRE ? HERS_FOR : HIS_FOR; }

    /**
     * How many ticks the slow motion has held everything back by at {@code h}: 0 before it, and the same whole number of
     * the hole's jolts ever after, so the players' fight against it comes out of it in step with the server's pull.
     */
    public static float lost(Cast cast, float h) {
        float x = h - SLOW_FROM;
        if (cast != Cast.BOTH || x <= 0) return 0;
        float in = Math.min(x, SLOW_IN), held = Mth.clamp(x - SLOW_IN, 0, SLOW_HOLD), out = Mth.clamp(x - SLOW_IN - SLOW_HOLD, 0, SLOW_OUT);
        return (1 - SLOWEST) * (in * in / (2 * SLOW_IN) + held + out - out * out / (2 * SLOW_OUT));
    }

    /** How much of its time everything has moved through at {@code h}. */
    public static float moved(Cast cast, float h) { return h - lost(cast, h); }

    /** Moved through since she slipped. */
    private static float slipped(float h) { return moved(Cast.BOTH, h) - moved(Cast.BOTH, SLIP); }

    /** When {@code who} leaves the ground (or his hands) for its heart. */
    public static int flies(Cast cast, Who who) { return cast != Cast.BOTH ? TORN : who == Who.CLAIRE ? SLIP : LEAP; }

    /** When {@code who} is gone into it. */
    public static int gone(Cast cast, Who who) { return cast == Cast.BOTH && who == Who.CLAIRE ? CRY : flies(cast, who) + FLIGHT; }

    /**
     * Their clasped hands from his feet: this far toward the hole and this high, his weight thrown back against her; then
     * on his knee, his strength gone (measured from the drawn palms: RECKONING_PALMS in ReckoningPreview's log).
     */
    public static final double CLASP_OUT = .2, CLASP_UP = 1.58, KNEE_OUT = .65, KNEE_UP = 1.29;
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

    /** How far it has dragged him, a jerk at a time: his heels dug in, then farther each time once his strength is gone. */
    private static double dragged(float h) {
        double way = 0;
        for (int at = 11; at < SLOW_FROM; at += 22) way += (at < LOSES ? .05 : .14) * smooth((h - at) / 6);
        return way;
    }

    /**
     * How far her arm has slid through his hands: from her forearm, a jerk at a time to her wrist, and in the slow motion
     * to the ends of their fingers. Below 0 his hands are up her arm.
     */
    public static double slid(float h) {
        double fingers = Mth.clamp((moved(Cast.BOTH, h) - SLOW_FROM) / (moved(Cast.BOTH, SLIP) - SLOW_FROM), 0, 1);
        return -.2 + .16 * smooth((h - SLIDE - 1) / 6) + .12 * smooth((h - SLIDE - 23) / 6) + .24 * fingers;
    }

    /** Where Peter's feet are at {@code h} (at the height of the ground where it caught him until he leaves it). */
    public static Vec3 peter(Cast cast, Vec3 hold, Vec3 core, float h) {
        Vec3 flat = across(hold, core);
        if (cast != Cast.BOTH) return h < TORN ? hold : in(hold, core, (h - TORN) / FLIGHT, -1);
        if (h < SLIP) return hold.add(flat.scale(dragged(h)));
        // Thrown forward after her as her hand goes, then the run at it.
        double way = dragged(SLIP) + .55 * smooth((slipped(h) - 4) / 6) + .3 * Mth.clamp(h - CHASE, 0, LEAP - CHASE);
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
        return h < SLIP ? held : wrenched(held, core, away(h));
    }

    /** Their clasped hands at {@code h} (his, once she is gone from them). */
    public static Vec3 clasp(Vec3 hold, Vec3 core, float h) {
        double knee = smooth((h - LOSES) / KNELT);
        return peter(Cast.BOTH, hold, core, Math.min(h, SLIP - .01F)).add(across(hold, core).scale(Mth.lerp(knee, CLASP_OUT, KNEE_OUT)))
                .add(0, Mth.lerp(knee, CLASP_UP, KNEE_UP), 0);
    }

    /** Her hand (the one he has) at {@code h}, in the air. */
    public static Vec3 hand(Vec3 hold, Vec3 core, float h) {
        Vec3 stream = stream(hold, core);
        return claire(Cast.BOTH, hold, core, h).add(0, MIDDLE, 0).subtract(stream.scale(REACHED)).add(over(hold, core, stream).scale(RAISED));
    }

    private static Vec3 over(Vec3 hold, Vec3 core, Vec3 stream) { return across(hold, core).cross(new Vec3(0, 1, 0)).cross(stream).normalize(); }

    private static Vec3 held(Vec3 hold, Vec3 core, float h) {
        // Out to the ends of their fingers as her arm slides through his hands; tugged as he is.
        Vec3 stream = stream(hold, core);
        return clasp(hold, core, h).add(stream.scale(REACHED + slid(h))).subtract(over(hold, core, stream).scale(RAISED)).subtract(0, MIDDLE, 0);
    }

    /** Out of his hands she goes this much of the way a tick (of what is moved through), then slower, caught turning in it, by the second. */
    private static final double TORN_AWAY = .0117, CAUGHT_IN_IT = .0018, FAST = 8, SLOWED = 24;
    /** The hole has her for good from here until {@link #CRY}. */
    private static final int HAULED = GOES + 1;

    /**
     * How much of her way into its heart she has gone at {@code h}: out of his hands at once, drawing off slower and slower
     * while he shouts and time won't stop (somebody could still have her back), and then all the rest of it. (A block's
     * flight hangs where it tore loose before it moves: in slow motion she hovered at his fingertips.)
     */
    public static double away(float h) {
        if (h >= HAULED) {
            double k = Mth.clamp((h - HAULED) / (CRY - HAULED), 0, 1), from = drifted(slipped(HAULED)), on = CAUGHT_IN_IT * (CRY - HAULED);
            return from + on * k + (1 - from - on) * k * k;
        }
        return drifted(slipped(h));
    }

    private static double drifted(double m) {
        double slowing = Mth.clamp(m - FAST, 0, SLOWED - FAST);
        return TORN_AWAY * Mth.clamp(m, 0, FAST) + TORN_AWAY * slowing - (TORN_AWAY - CAUGHT_IN_IT) * slowing * slowing / (2 * (SLOWED - FAST))
                + CAUGHT_IN_IT * Math.max(0, m - SLOWED);
    }

    private static Vec3 wrenched(Vec3 from, Vec3 core, double way) {
        Vec3 to = core.subtract(0, MIDDLE, 0), rel = from.subtract(to);
        double swing = 1.9 * way * way, cos = Math.cos(swing), sin = Math.sin(swing);
        return to.add(new Vec3(rel.x * cos - rel.z * sin, rel.y, rel.x * sin + rel.z * cos).scale(1 - way));
    }

    /** Off into its heart, {@code k} of the way, as the players are swept ({@link HoleGeometry#sweep}). */
    private static Vec3 in(Vec3 from, Vec3 core, float k, int turn) { return HoleGeometry.sweep(from, core.subtract(0, MIDDLE, 0), Mth.clamp(k, 0, 1), turn); }

    private static double smooth(double k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
}
