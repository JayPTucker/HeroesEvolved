package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Worldwalking's shared numbers: the tick each move does its thing, how far it reaches and the shape of a seam. The art
 * ({@code client/effects/setpiece/WorldwalkingArt}) reads the same ones, so a foe is cut on the tick the blade is drawn
 * passing through it, and a shot goes into a seam exactly where the seam is open.
 */
public final class WorldwalkingGeometry {
    private WorldwalkingGeometry() {}

    // A seam: opens, stands, and slams shut.
    public static final int OPENS = 4, SLAMS = 3, SEAM_TICKS = 240, LONG_SEAM_TICKS = 1200;
    /** Its half height is this share of its length, and never more than {@link #WIDEST}. */
    public static final double SLENDER = .3, WIDEST = .9, HAND_WIDE = .46;

    // Drawing Cut: the blade passes, the plan glows, and the shard stays or (still held) flies on.
    public static final int CUT_AT = 2, CUT_OPENS = 5;
    public static final double CUT_REACH = 3.6, CUT_STANDS = 1.55, CUT_LENGTH = 2.1, THROW_REACH = 24, THROW_SPEED = 2.4, THROWN_LENGTH = 2.3,
            DASH = 7, FLAT_LENGTH = 3, FLAT_WIDTH = 1.15;
    public static final int DASH_TICKS = 4;
    // One Cut and Thousand Cuts.
    public static final int ONE_CUT_AT = 12;
    public static final double ONE_CUT_REACH = 20;

    // Step Aside.
    public static final int SCATTER = 5, WALK_OPENS = 6, WALK_TICKS = 100, LONG_WALK_TICKS = 200, WALK_END_MORE = 60;
    public static final double STEP = 4, STREAM = 8, STEP_SEAM = 48, BEHIND = 10;

    // Sheathe: the shards leave and are home by here; held, they hang and then strike.
    public static final int HOME_TICKS = 7, HANG_TICKS = 9;
    public static final double HOME_WIDTH = 1.15, SLAM_REACH = 1.5, UNDERTOW = 4.5;

    // Exile: the shove, how long behind the glass, held at the most.
    public static final int SHOVE_AT = 3, FALL_IN = 5, EXILE_TICKS = 80, EXILE_MOST = 160;
    public static final double EXILE_REACH = 4.5;
    // Return to Sender.
    public static final int SENDER_TICKS = 60;

    // Borrowed Ground.
    public static final int RISES = 6, GROUND_TICKS = 400, STONE_TICKS = 1200;
    public static final double GROUND_REACH = 12;

    // The heart: heard first, then the beat.
    public static final int BEAT_WARNING = 20, BEAT_HOLDS = 10;
    public static final double BEAT_REACH = 6;

    // How it wakes ({@link Waking}), in ticks from the last beat: the first of the nine pieces comes out of the chest, one
    // after another, each this long on its way to its place; with all nine there they pull together, and can't join; they
    // are thrown apart again, and go round.
    public static final int WAKE_OUT = 12, WAKE_EACH = 4, WAKE_FLY = 6, WAKE_PULLS = 46, WAKE_PARTS = 53, WAKE_CUT = 58;
    // Then, in ticks from that cut: they start toward what they see in it; it slams shut in front of their hand, and the
    // shards that held it split on it this long after; the heart goes on; and it is over.
    public static final int WAKE_GOES = 17, WAKE_SHUTS = 42, WAKE_SPLITS = SLAMS, WAKE_ON = 54, WAKE_SETTLES = 18, WAKE_REELS = 8;
    /** How far everything stops (and the splinters go), how far the cut goes, and the seam it leaves: how far ahead (nearer in a tight place), how long and how wide. */
    public static final double WAKE_REACH = 24, WAKE_CUTS = 6, WAKE_STANDS = 3.4, WAKE_LENGTH = 5, WAKE_WIDE = 1.5;
    /** Where it stands when there is nothing to walk on toward it; how far from it they are when it shuts, their hand a little short of it; how far it throws them back; and how fast a splinter goes, in blocks a tick. */
    public static final double WAKE_NEAR = 2, WAKE_SHORT = 1.15, WAKE_THROWN = .45, WAKE_SPEED = 4.5;

    /** How far they have gone toward the seam, of the way they will, {@code cut} ticks after it was cut: slowly at first, and faster the nearer it is. (Never at a run: a body moved quicker than this swings its legs into the splits.) */
    public static double wakeGone(double cut) { return Math.pow(Math.clamp((cut - WAKE_GOES) / (WAKE_SHUTS - WAKE_GOES), 0, 1), 1.25); }
    /** How far it has thrown them back by then, 0 to 1. */
    public static double wakeThrown(double cut) { double k = 1 - Math.clamp((cut - WAKE_SHUTS) / WAKE_REELS, 0, 1); return 1 - k * k; }
    /** When a splinter gets to something this far from the seam, in ticks from the slam. */
    public static int wakeStrikes(double far) { return WAKE_SPLITS + 1 + (int) (Math.min(far, WAKE_REACH + 4) / WAKE_SPEED); }

    /** The places a blade of Hiro's had: nine, hilt to point. Nothing ever closes the gaps between what stands in them. */
    public static final int PLACES = 9;
    /** Whether {@code place} is empty with this many shards: nobody has found that piece yet, and the gap there is wider for it. */
    public static boolean missing(int place, int shards) { return shards < 9 && (place == 2 || place == 5) || shards < 7 && place > 5; }

    // The broken blade on its hilt.
    public static final int DRAW_OUT = 24, PUT_BACK = 18, HEAVY_AT = 7, REND_AT = 8, WORLDCUT_AT = 14, DOOR_TICKS = 200, PLANT_AT = 9;
    public static final double HEAVY_REACH = 7, HEAVY_LENGTH = 4.2, REND_REACH = 7, DOOR_LENGTH = 3.3, DOOR_WIDTH = 1;

    /** When each piece gets to its place over the hilt as they are drawn out, from the hand up. */
    public static float pieceIn(int i) { return 9 + i * 1.35F; }
    public static final double GUARD_LENGTH = 2, GUARD_WIDTH = .34, HEAVY_STANDS = 3.1, HEAVY_SLANT = 62;
    public static final int LONG_SEAMS = 4, MARK_CHOICES = 6;

    /** The middle of a blade held across the body, and the way it runs: level, its point a little high on the off side. */
    public static Vec3 guardAt(Vec3 eye, Vec3 look) { return eye.add(look.scale(1.15)).add(0, -.42, 0); }
    public static Vec3 guardAlong(Vec3 look, boolean right) { return slant(look, right ? -14 : 14); }

    /** Rend: how far off the look the blade points at {@code age}, in degrees toward the sword arm. The body turns once under it. */
    public static float rend(float age) {
        float arm = age < 3 ? 140 : age < 4.5F ? Mth.lerp((age - 3) / 1.5F, 140, 64) : Mth.lerp(Math.min(1, (age - 4.5F) / 6.5F), 64, 50);
        return arm - rendTurn(age);
    }
    /** How far the body itself has turned in it. */
    public static float rendTurn(float age) { float k = Mth.clamp((age - 3.4F) / 7.6F, 0, 1); return 360 * (1 - (float) Math.pow(1 - k, 1.7)); }

    /** Where the {@code i}th of {@code n} places hangs while one is being chosen: in an arc before the eyes, the way they faced as it began. */
    public static Vec3 choice(Vec3 eye, float yaw, int i, int n) {
        double a = Math.toRadians(yaw + choiceTurn(i, n));
        return eye.add(-Math.sin(a) * 2.7, .12 + (i % 2 == 0 ? 0 : .16), Math.cos(a) * 2.7);
    }
    public static float choiceTurn(int i, int n) { return (i - (n - 1) / 2F) * Math.min(27, 130F / Math.max(1, n)); }

    // The door of Peter's shop ({@link ShopDoor}). The hilt held out this long is turned like a handle; a shorter use of it is the
    // broken blade's. Then, in ticks from there: the shards leave the chest and the arm and draw the door in the air; one of
    // them goes from the hand into the lock; the hand turns it; and the door stands, as soon as the shop can be seen.
    public static final int KEY_HOLD = 6, KEY_DRAWS = 10, KEY_IN = 11, KEY_TURNS = 14, KEY_TURNED = 18, KEY_WAITS = 100, KEY_TICKS = KEY_TURNED + 4, KEY_PULLS = 14;
    /** How long it stands: at Level 1, for each Level after it, and the most; how long it takes to be gone, and before another. */
    public static final int DOOR_STANDS = 300, DOOR_GROWS = 10, DOOR_MOST = 600, DOOR_GOES = 14, DOOR_AGAIN = 60;
    /** What it costs a tick; and how near the real one it is the real one they should use. */
    public static final double DOOR_DRAIN = 3 / 20.0, DOOR_BY = 10;
    /** How long it stands for somebody of {@code level}. */
    public static int doorStands(int level) { return Math.min(DOOR_MOST, DOOR_STANDS + DOOR_GROWS * (level - 1)); }
    /** How far open its leaf is, 0 to 1, {@code age} ticks after it stands: it swings on past square and comes back a little. */
    public static double leaf(double age) {
        double k = Math.clamp((age - com.jayptucker.heroesevolved.vibe.Doorway.SWINGS) / 9.0, 0, 1);
        return k * k * (3 - 2 * k) + .06 * Math.sin(Math.PI * Math.clamp((age - com.jayptucker.heroesevolved.vibe.Doorway.SWINGS - 6) / 9.0, 0, 1));
    }

    // Signatures and Supers.
    public static final int CAGE_CUTS = 22, CAGE_SLAMS = 34, OLD_SELF_TICKS = 200, SELF_EVERY = 18, SELF_HITS = 10;
    public static final double CAGE_LENGTH = 3.3, CAGE_WIDTH = .85, CAGE_LEAN = 27, CAGE_MID = 1.5, CAGE_BETWEEN = 1.2;

    /** How far across, from its middle, the cage of so many shards is. */
    public static double cage(int shards) { return 1.5 + .5 * shards; }
    /** How many of its seams each shard cuts: enough that the few cut more. */
    public static int cageEach(int shards) { return shards <= 3 ? 3 : 2; }
    /** The middle of the {@code j}th of its {@code m} seams. */
    public static Vec3 cageAt(Vec3 centre, double r, int j, int m) { double a = Math.PI * 2 * j / m; return centre.add(Math.cos(a) * r, CAGE_MID, Math.sin(a) * r); }
    /** The way it is cut: rising and falling in turn, each shard's last one falling, so its foot is where the shard stays. */
    public static Vec3 cageAlong(int j, int m, int each) {
        double a = Math.PI * 2 * j / m, lean = Math.toRadians(CAGE_LEAN);
        boolean down = (each - 1 - j % each) % 2 == 0;
        return new Vec3(-Math.sin(a) * Math.sin(lean), (down ? -1 : 1) * Math.cos(lean), Math.cos(a) * Math.sin(lean));
    }
    /** When shard {@code i} of {@code n} begins the {@code k}th of its cuts, three ticks each. */
    public static double cageCut(int i, int n, int k) {
        int each = cageEach(n);
        double takes = each * 3 + (each - 1) * CAGE_BETWEEN;
        return 6 + i * (CAGE_CUTS - 6 - takes) / Math.max(1, n - 1) + k * (3 + CAGE_BETWEEN);
    }
    public static final int DOORS_OPEN = 14, DOORS_STEP = 4, DOORS_COUNT = 10, DOORS_END = 76, OTHER_SIDE_TICKS = 160, CROSSROADS_TICKS = 300;
    /** The other selves' nine ticks from seam to seam, their cut on the fourth. */
    public static final int SELF_TAKES = 9, SELF_CUTS = 4, DOORS_COME = 62;
    /** Round from the way the bearer faces: the bearer's own lane, and one side for the camera, left clear. */
    private static final double[] DOORS_ROUND = {150, 212, 248, 284, 320, 356, 32};
    public static final int DOORS_SEAMS = DOORS_ROUND.length;
    public static double doorsRing(double width) { return Math.max(2.7, width / 2 + 2.3); }
    /** The {@code i}th seam round the one held at {@code foot}; {@code toward} is the way to them from the bearer. */
    public static Vec3 doorsAt(Vec3 foot, Vec3 toward, double r, int i) {
        double a = Math.toRadians(DOORS_ROUND[i]);
        return foot.add(toward.scale(Math.cos(a) * r)).add(new Vec3(-toward.z, 0, toward.x).scale(Math.sin(a) * r)).add(0, 1.35, 0);
    }
    public static Vec3 doorsAlong(Vec3 toward, int i) { return new Vec3(0, 1, 0).add(toward.scale(((i * 5) % 7 - 3) * .07)).add(new Vec3(-toward.z, 0, toward.x).scale(((i * 3) % 7 - 3) * .07)).normalize(); }
    public static int doorsOpen(int i) { return 3 + (i * 3 % 7) * 3 / 2; }
    /** Which seams the {@code k}th self comes from and goes into. */
    public static int doorsFrom(int k) { return k * 3 % 7; }
    public static int doorsTo(int k) { return (doorsFrom(k) + 3 + k % 2) % 7; }
    public static int doorsStep(int k) { return DOORS_OPEN + k * DOORS_STEP; }
    /** Where they are at {@code age} of their nine ticks, at the feet: out of one seam, close by whoever is held, and into the other. */
    public static Vec3 doorsSelf(Vec3 foot, Vec3 toward, double r, double width, int k, double age) {
        Vec3 a = doorsAt(foot, toward, r, doorsFrom(k)).add(0, -1.35, 0), b = doorsAt(foot, toward, r, doorsTo(k)).add(0, -1.35, 0);
        Vec3 off = a.add(b).scale(.5).subtract(foot);
        off = off.lengthSqr() < .04 ? new Vec3(-toward.z, 0, toward.x) : off.normalize();
        Vec3 mid = foot.add(off.scale(width / 2 + .62)), bend = mid.scale(2).subtract(a.add(b).scale(.5));
        double u = age < SELF_CUTS ? .5 * Math.pow(Math.max(0, age) / SELF_CUTS, 1.25) : Math.min(1, .5 + .5 * Math.pow((age - SELF_CUTS) / (SELF_TAKES - SELF_CUTS), 1.15));
        return a.scale((1 - u) * (1 - u)).add(bend.scale(2 * u * (1 - u))).add(b.scale(u * u));
    }

    public static final double OTHER_SIDE_RADIUS = 5, RING_LENGTH = 2.9, RING_WIDTH = .84, RING_TURNS = .012;
    public static final int RING_SEAMS = 9, RING_OPENS = 6;
    /** Where one that began at {@code from}, from the feet it goes round, has got to at {@code age}. */
    public static Vec3 ring(Vec3 from, double age) {
        double a = RING_TURNS * age, cos = Math.cos(a), sin = Math.sin(a);
        return new Vec3(from.x * cos - from.z * sin, from.y, from.x * sin + from.z * cos);
    }

    /** Crossroads: how long they may look for the way, then the stroke, and the door it leaves. */
    public static final int ROADS_CHOOSE = 40, ROADS_CUT = 14;
    public static final double ROADS_LENGTH = 4.4, ROADS_WIDTH = 1.7, ROADS_MENDS = 8;

    /** How far the old land is known round each place it was looked at. */
    public static final double LAND = BreachSnapshot.REACH;

    public static double width(double length, double widest) { return Math.min(length * SLENDER, widest); }

    /** Half the opening's height at {@code s}, from -1 at one tip to 1 at the other. */
    public static double half(double width, double s) { return Math.abs(s) >= 1 ? 0 : width * Math.pow(1 - s * s, .7); }

    /** How many shards a Level carries, and how long the blade they make is in the hand. */
    public static int shards(int level) { return level >= 30 ? 9 : level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    /**
     * Where the way from {@code from} to {@code to} goes through a seam, or null. One hanging in the air turns its face to
     * whoever looks, so anything that passes within its opening goes in; one lying flat is entered from above or below.
     */
    public static Vec3 crossing(Vec3 from, Vec3 to, Vec3 at, Vec3 along, double length, double width, boolean flat) {
        Vec3 d = to.subtract(from);
        if (flat) {
            double a = from.y - at.y, b = to.y - at.y;
            if (a * b > 0 || Math.abs(a - b) < 1e-7) return null;
            Vec3 hit = from.add(d.scale(a / (a - b))), off = hit.subtract(at);
            Vec3 across = new Vec3(-along.z, 0, along.x);
            double s = off.dot(along) / (length / 2), v = Math.abs(off.dot(across));
            return Math.abs(s) < 1 && v <= half(width, s) ? hit : null;
        }
        // The nearest the two lines come to each other.
        Vec3 w = from.subtract(at);
        double aa = d.dot(d), b = d.dot(along), dw = d.dot(w), ew = along.dot(w), den = aa - b * b;
        double t = aa < 1e-9 ? 0 : den < 1e-7 ? 0 : (b * ew - dw) / den;
        t = Mth.clamp(t, 0, 1);
        double s = Mth.clamp(from.add(d.scale(t)).subtract(at).dot(along), -length / 2, length / 2);
        if (aa > 1e-9) t = Mth.clamp(at.add(along.scale(s)).subtract(from).dot(d) / aa, 0, 1);
        Vec3 on = from.add(d.scale(t)), near = at.add(along.scale(s));
        return on.distanceTo(near) <= Math.max(.12, half(width, s / (length / 2))) ? near : null;
    }

    /** The line a cut leaves, across the look: {@code tilt} in degrees, 0 level, positive falling from the right shoulder. */
    public static Vec3 slant(Vec3 look, double tilt) {
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        double a = Math.toRadians(tilt);
        return right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
    }
}
