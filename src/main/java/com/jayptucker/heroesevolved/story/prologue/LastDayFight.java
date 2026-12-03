package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.SkyFight;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Peter Petrelli and Sylar on the Last Day, as one script the server and every client read, timed in ticks from the
 * light appearing. It begins after Ted's first wave ({@link PrologueTimeline#WAVE}) has thrown everyone flat: Peter
 * streaks in over the city from the south as people come to, Sylar meets him over Kirby Plaza, and they make three passes
 * there. Then Sylar grips Peter from across the sky and hurls him down the avenue, through the air over the people searching
 * the street, into a building's face ({@link #HURLED}, the crash). The fight comes down to the City Market: Peter's lightning;
 * Sylar tears two chunks out of the facades and throws them, Peter dodges both and each smashes into the building across
 * the street, bringing stone and glass down on the sidewalk (on whoever is standing there, {@link LastDayRescue}); Peter
 * hammers Sylar down into the avenue ({@link #SMASH}), leaving a crater in the road ({@link #CRATER}); Sylar lifts himself
 * out of it and throws Peter back; Peter tackles him and hurls him up the avenue into the dark tower by the plaza, then
 * flies back and dives into the light beside Ted.
 * <p>
 * The client draws all of it from this class ({@code client/effects/intro/LastDayArt}), so it reads from the far end of
 * the avenue as well as from under it; the server does what it does to the street on the same ticks. Every blow has its
 * wind-up as a pose of its own a few ticks before it lands ({@code Pose.WIND}, {@code story/actor/ActorMotion}).
 */
public final class LastDayFight {
    /** Where the script starts: a little after the wave, so Peter's boom is what people hear as they come to. */
    static final int FROM = PrologueTimeline.WAVE + 190;
    /** Peter streaks in from the south; Sylar shows himself over the plaza; they meet: the fight and the music begin. */
    public static final int PETER_IN = FROM, SYLAR_IN = FROM + 28, ACTION = FROM + 60;
    /** Three passes over the plaza, from ACTION. */
    public static final SkyFight.Script PLAZA = new SkyFight.Script(ACTION, 80, 3, new Vec3(8, 97, -78), 6.5, 4.55,
            new Vec3(-1, 85, -90), new Vec3(18, 108, -62), new Vec3(-3, 98, -84.5));
    /** Sylar's grip on Peter across the sky, the hurl down the avenue, and Peter smashing into a building's face. */
    public static final int GRIP = ACTION + 250, HURL = GRIP + 10, HURLED = HURL + 40, FREED = HURLED + 22;
    /** Sylar arrives over the cross street; they fly at each other; the clash (Peter's lightning). */
    public static final int SYLAR_HERE = HURLED + 30, CHARGE = SYLAR_HERE + 8, CLASH = CHARGE + 18, RECOILED = CLASH + 20;
    /** The first chunk: torn from the west facade, flung at Peter, into the market's front. Then the second, the other way. */
    public static final int TEAR_1 = RECOILED + 6, FLING_1 = TEAR_1 + 14, RUBBLE_EAST = FLING_1 + 6;
    public static final int TEAR_2 = RUBBLE_EAST + 14, FLING_2 = TEAR_2 + 14, RUBBLE_WEST = FLING_2 + 6;
    /** Peter sees each throw coming: his dodge starts a moment before it leaves Sylar's grip. */
    public static final int DODGE_LEAD = 3, DODGE_TICKS = 10;
    /** Peter climbs over Sylar and hammers him down: the blow, and Sylar into the road. */
    public static final int CLIMB = RUBBLE_WEST + 6, SMASH = CLIMB + 26, CRATER = SMASH + 12;
    /** Sylar lifts himself out of the crater, and throws Peter back down the avenue with his power. */
    public static final int RISE = CRATER + 38, RISEN = RISE + 20, BLAST = RISEN + 4;
    /** Peter's tackle, the throw, and Sylar into the tower by the plaza. */
    public static final int TACKLE = BLAST + 24, GRAB = TACKLE + 18, THROW = GRAB + 10, TOWER = THROW + 45;
    /** Peter turns back for Ted: up the avenue, the dive, and down beside him in the light. */
    public static final int RETURN = TOWER + 15, DIVE = RETURN + 70, LAND = DIVE + 26;
    /** How long the stone and glass take to come down from a facade onto the sidewalk. */
    public static final int FALL = 9;
    /** A blow's wind-up: the striker's pose turns to it this many ticks before the blow lands. */
    public static final int WIND_UP = 6;

    /** Where Peter comes in from, high over the outskirts south of Primatech. */
    static final Vec3 ENTRY = new Vec3(4.5, 118, 150);
    /**
     * Over the avenue at the south edge of the plaza's open sky: every long flight between the plaza and the market goes
     * by way of the avenue's own open air (the road is open to the sky its whole length), never across the towers.
     */
    static final Vec3 PLAZA_GATE = new Vec3(4.5, 104, -62), SYLAR_GATE = new Vec3(3.5, 101, -62);
    /** Where Sylar comes to (over the cross street). */
    static final Vec3 SYLAR_CLOSE = new Vec3(3.5, 88, 22);
    /** Where they meet, a step apart, and where each is knocked back to. */
    static final Vec3 MEET_PETER = new Vec3(4.3, 83, 31.6), MEET_SYLAR = new Vec3(3.8, 83.6, 30.2);
    static final Vec3 PETER_BACK = new Vec3(4.5, 77, 46), SYLAR_BACK = new Vec3(3.5, 90, 16);
    /** Peter's two dodges: up over the first chunk, then down and back from the second. */
    static final Vec3 DODGE_1 = new Vec3(4.5, 83, 48), DODGE_2 = new Vec3(4.5, 78, 41);
    /** Over Sylar for the blow. */
    static final Vec3 OVER_SYLAR = SYLAR_BACK.add(0.4, 5, 1.2);
    /**
     * The crater Peter drives Sylar into: in the middle of the avenue, between the market and where Theresa lies,
     * {@link #CRATER_RADIUS} across and clear of both sidewalks.
     */
    public static final Vec3 CRATER_AT = new Vec3(4, com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y, 26.5);
    public static final double CRATER_RADIUS = 2.6;
    /** Where Peter hovers over the crater, where Sylar rises to, and where Sylar's power throws Peter. */
    static final Vec3 OVER_CRATER = CRATER_AT.add(0.6, 7, -2.2), SYLAR_RISEN = CRATER_AT.add(0, 7.5, 0.6),
            PETER_FLUNG = new Vec3(4.5, 79, 42);
    /** High over the avenue on the way back, before the dive. */
    static final Vec3 OVER_TED = new Vec3(4.5, 96, -64);

    private LastDayFight() {}

    // ------------------------------------------------------------------
    // The facades: where the chunks come from and where they land
    // ------------------------------------------------------------------

    /**
     * The five facade points of the fight, found once when the light appears (before anything is broken) and sent to
     * every client with the light: where Sylar tears the first chunk from the west side, where it hits the market's front,
     * where he tears the second from above the market, where that one hits the west side, and where Peter is smashed into
     * the east side when Sylar hurls him down the avenue.
     */
    public record Facades(Vec3 grabWest, Vec3 hitEast, Vec3 grabEast, Vec3 hitWest, Vec3 crash) {
        /** The fallback when the city isn't there to look at (and the guess the game test checks against). */
        public static final Facades GUESS = new Facades(new Vec3(-3.3, 78.5, 47.5), new Vec3(10.7, 74.5, 47.5),
                new Vec3(10.7, 80.5, 55.5), new Vec3(-3.3, 72.5, 55.5), new Vec3(10.7, 76.5, 19.5));
        static final int POINTS = 5;

        public Vec3 get(int i) {
            return switch (i) { case 0 -> grabWest; case 1 -> hitEast; case 2 -> grabEast; case 3 -> hitWest; default -> crash; };
        }

        /** As whole tenths of a block, for the light's cue. */
        public List<Integer> encode() {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < POINTS; i++) {
                Vec3 v = get(i);
                out.add((int) Math.round(v.x * 10)); out.add((int) Math.round(v.y * 10)); out.add((int) Math.round(v.z * 10));
            }
            return out;
        }

        public static Facades decode(List<Integer> ints, int from) {
            if (ints.size() < from + POINTS * 3) return GUESS;
            Vec3[] v = new Vec3[POINTS];
            for (int i = 0; i < POINTS; i++)
                v[i] = new Vec3(ints.get(from + i * 3) / 10.0, ints.get(from + i * 3 + 1) / 10.0, ints.get(from + i * 3 + 2) / 10.0);
            return new Facades(v[0], v[1], v[2], v[3], v[4]);
        }
    }

    /** Looks across the avenue for each facade's real face, a little lower each try if a building is short there. */
    public static Facades find(Level level) {
        return new Facades(face(level, new Vec3(2, 78.5, 47.5), -1, Facades.GUESS.grabWest),
                face(level, new Vec3(6, 74.5, 47.5), 1, Facades.GUESS.hitEast),
                face(level, new Vec3(6, 80.5, 55.5), 1, Facades.GUESS.grabEast),
                face(level, new Vec3(2, 72.5, 55.5), -1, Facades.GUESS.hitWest),
                face(level, new Vec3(6, 76.5, 19.5), 1, Facades.GUESS.crash));
    }

    private static Vec3 face(Level level, Vec3 from, int dx, Vec3 guess) {
        for (int drop = 0; drop <= 8; drop += 2) {
            Vec3 a = from.add(0, -drop, 0), b = a.add(dx * 14, 0, 0);
            BlockHitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.BLOCK) return hit.getLocation().add(-dx * 0.3, 0, 0);
        }
        return guess;
    }

    // ------------------------------------------------------------------
    // Where they are
    // ------------------------------------------------------------------

    private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static float easeOut(float x) { x = Mth.clamp(x, 0, 1); return 1 - (1 - x) * (1 - x) * (1 - x); }
    private static float easeIn(float x) { x = Mth.clamp(x, 0, 1); return x * x * x; }
    private static float span(float t, int from, int to) { return (t - from) / (float) (to - from); }
    private static Vec3 lerp(Vec3 a, Vec3 b, float k) { return a.add(b.subtract(a).scale(k)); }

    /** The point {@code k} of the way along a path through {@code points}, by distance, so the pace is even across its legs. */
    private static Vec3 along(float k, Vec3... points) {
        double total = 0;
        for (int i = 1; i < points.length; i++) total += points[i].distanceTo(points[i - 1]);
        double want = Mth.clamp(k, 0, 1) * total;
        for (int i = 1; i < points.length; i++) {
            double leg = points[i].distanceTo(points[i - 1]);
            if (want <= leg || i == points.length - 1) return lerp(points[i - 1], points[i], (float) Math.min(1, want / Math.max(leg, 1e-6)));
            want -= leg;
        }
        return points[points.length - 1];
    }

    static Vec3 peterAfterPlaza() { return SkyFight.peterStart(PLAZA, PLAZA.passes()); }
    static Vec3 sylarAfterPlaza() { return SkyFight.sylarStart(PLAZA, PLAZA.passes()); }

    /** Where Peter is embedded in the wall he was hurled into (his feet), and where he comes to a stop out of it. */
    static Vec3 inWall(Facades f) { return f.crash().add(-0.7, -0.9, 0); }
    static Vec3 outOfWall(Facades f) { return f.crash().add(-3.6, -0.4, 0.4); }

    /** Peter at {@code t}, or null before he arrives. */
    public static Vec3 peter(float t, Facades f) {
        if (t < PETER_IN) return null;
        if (t < ACTION) return along(ease(span(t, PETER_IN, ACTION)), ENTRY, PLAZA_GATE, SkyFight.peterStart(PLAZA, 0));
        if (t < GRIP) return SkyFight.at(PLAZA, t, PLAZA.impactGuess())[0];
        Vec3 p4 = peterAfterPlaza();
        if (t < HURL) return p4.add(Math.sin(t * 1.9) * 0.08, Math.sin(t * 2.4) * 0.12, 0);
        // Hurled: slow off Sylar's grip, then faster and faster, down the avenue's open air and into the wall.
        if (t < HURLED) return along(easeIn(span(t, HURL, HURLED)) * 0.7F + span(t, HURL, HURLED) * 0.3F, p4, PLAZA_GATE,
                new Vec3(4.5, f.crash().y + 3, f.crash().z - 6), inWall(f));
        if (t < FREED) return inWall(f).add(Math.sin(t * 3.1) * 0.03, 0, 0);
        if (t < CHARGE) return lerp(inWall(f), outOfWall(f), easeOut(span(t, FREED, CHARGE)));
        if (t < CLASH) return lerp(outOfWall(f), MEET_PETER, ease(span(t, CHARGE, CLASH)));
        if (t < RECOILED) return lerp(MEET_PETER, PETER_BACK, easeOut(span(t, CLASH, RECOILED)));
        int d1 = FLING_1 - DODGE_LEAD, d2 = FLING_2 - DODGE_LEAD;
        if (t < d1) return PETER_BACK.add(0, Math.sin(t * 0.25) * 0.15, 0);
        if (t < d1 + DODGE_TICKS) return lerp(PETER_BACK, DODGE_1, easeOut(span(t, d1, d1 + DODGE_TICKS)));
        if (t < d2) return DODGE_1.add(0, Math.sin(t * 0.25) * 0.15, 0);
        if (t < d2 + DODGE_TICKS) return lerp(DODGE_1, DODGE_2, easeOut(span(t, d2, d2 + DODGE_TICKS)));
        if (t < CLIMB) return DODGE_2;
        // Up and over Sylar, then the blow and down after him.
        if (t < SMASH - 8) return lerp(DODGE_2, OVER_SYLAR, ease(span(t, CLIMB, SMASH - 8)));
        if (t < SMASH) return OVER_SYLAR.add(0, ease(span(t, SMASH - 8, SMASH)) * 1.2, 0);
        if (t < CRATER + 10) return lerp(OVER_SYLAR.add(0, 1.2, 0), OVER_CRATER, easeOut(span(t, SMASH, CRATER + 10)));
        if (t < BLAST) return OVER_CRATER.add(0, Math.sin(t * 0.2) * 0.15, 0);
        // Thrown back down the avenue by Sylar's power.
        if (t < BLAST + 16) return lerp(OVER_CRATER, PETER_FLUNG, easeOut(span(t, BLAST, BLAST + 16)));
        if (t < TACKLE) return PETER_FLUNG.add(0, Math.sin(t * 0.25) * 0.15, 0);
        if (t < GRAB) return lerp(PETER_FLUNG, grabSpot(), ease(span(t, TACKLE, GRAB)));
        if (t < RETURN) return grabSpot().add(0, Math.sin(t * 0.15) * 0.15, 0);
        if (t < DIVE) return lerp(grabSpot(), OVER_TED, ease(span(t, RETURN, DIVE)));
        if (t < LAND) return lerp(OVER_TED, SkyFight.LANDING, easeIn(span(t, DIVE, LAND)));
        return SkyFight.LANDING;
    }

    /** Where Peter takes hold of Sylar for the throw: just south of him, a little below. */
    private static Vec3 grabSpot() { return SYLAR_RISEN.add(0, -0.4, 1.0); }

    /** Where Sylar lies in the crater (his feet; the renderer lays him on his back). */
    static Vec3 inCrater() { return CRATER_AT.add(0, -0.55, 0.8); }

    /** Sylar at {@code t}, or null before he shows himself and once he's in the tower. */
    public static Vec3 sylar(float t, Facades f) {
        if (t < SYLAR_IN || t >= TOWER) return null;
        if (t < GRIP) return t < ACTION ? SkyFight.sylarStart(PLAZA, 0) : SkyFight.at(PLAZA, t, PLAZA.impactGuess())[1];
        Vec3 s4 = sylarAfterPlaza();
        if (t < HURL + 10) return s4;
        if (t < SYLAR_HERE) return along(ease(span(t, HURL + 10, SYLAR_HERE)), s4, SYLAR_GATE, SYLAR_CLOSE);
        if (t < CHARGE) return SYLAR_CLOSE;
        if (t < CLASH) return lerp(SYLAR_CLOSE, MEET_SYLAR, ease(span(t, CHARGE, CLASH)));
        if (t < RECOILED) return lerp(MEET_SYLAR, SYLAR_BACK, easeOut(span(t, CLASH, RECOILED)));
        if (t < SMASH) return SYLAR_BACK.add(0, Math.sin(t * 0.21) * 0.15, 0);
        // Hammered down: off the blow and faster and faster into the road.
        if (t < CRATER) return lerp(SYLAR_BACK, inCrater(), easeIn(span(t, SMASH, CRATER)) * 0.8F + span(t, SMASH, CRATER) * 0.2F);
        if (t < RISE) return inCrater();
        if (t < RISEN) return lerp(inCrater(), SYLAR_RISEN, ease(span(t, RISE, RISEN)));
        if (t < THROW) return SYLAR_RISEN.add(0, Math.sin(t * 0.21) * 0.15, 0);
        // Thrown: up out of the street, then on up the avenue into the wall, faster and faster.
        float k = span(t, THROW, TOWER);
        return along(easeIn(k) * 0.8F + k * 0.2F, SYLAR_RISEN, SYLAR_BACK, PLAZA.impactGuess());
    }

    /** Ted, down on his knees in the middle of the avenue at ground zero. */
    public static final Vec3 TED = IntroBlast.CENTER;

    /** How Peter holds himself at {@code t}. */
    public static Pose peterPose(float t) {
        if (t < ACTION) return Pose.FLY;
        if (t < GRIP) return plaza(t, true);
        if (t < HURL) return Pose.HIT;
        if (t < HURLED) return Pose.TUMBLE;
        if (t < FREED) return Pose.HIT;
        if (t < CHARGE) return Pose.HOVER;
        if (t < CLASH - WIND_UP) return Pose.FLY;
        if (t < CLASH) return Pose.WIND;
        if (t < CLASH + 10) return Pose.BOLT;
        int d1 = FLING_1 - DODGE_LEAD, d2 = FLING_2 - DODGE_LEAD;
        if (t < d1) return Pose.HOVER;
        if (t < d1 + 8) return Pose.FLY;
        if (t < d2) return Pose.HOVER;
        if (t < d2 + 8) return Pose.FLY;
        if (t < CLIMB) return Pose.HOVER;
        if (t < SMASH - 8) return Pose.FLY;
        // The hammer blow: SLAM's fists come down on its eighth tick, which is the blow.
        if (t < CRATER + 10) return Pose.SLAM;
        if (t < BLAST) return Pose.HOVER;
        if (t < BLAST + 12) return Pose.HIT;
        if (t < TACKLE) return Pose.HOVER;
        if (t < GRAB) return Pose.FLY;
        if (t < THROW - 3) return Pose.REACH;
        if (t < THROW + 10) return Pose.THROW;
        if (t < RETURN) return Pose.HOVER;
        if (t < LAND) return Pose.FLY;
        return Pose.REACH;
    }

    /** How Sylar holds himself at {@code t}. */
    public static Pose sylarPose(float t) {
        if (t < ACTION) return Pose.HOVER;
        if (t < GRIP - WIND_UP) return plaza(t, false);
        if (t < GRIP) return Pose.WIND;
        if (t < HURL) return Pose.GRIP;
        if (t < HURL + 10) return Pose.THROW;
        if (t < SYLAR_HERE) return Pose.FLY;
        if (t < CHARGE) return Pose.HOVER;
        if (t < CLASH) return Pose.FLY;
        if (t < CLASH + 12) return Pose.HIT;
        if (t >= TEAR_1 - 4 && t < FLING_1) return Pose.GRIP;
        if (t >= FLING_1 && t < FLING_1 + 8) return Pose.THROW;
        if (t >= TEAR_2 - 4 && t < FLING_2) return Pose.GRIP;
        if (t >= FLING_2 && t < FLING_2 + 8) return Pose.THROW;
        if (t < SMASH) return Pose.HOVER;
        if (t < CRATER) return Pose.TUMBLE;
        if (t < RISE) return Pose.CRATER;
        if (t < RISEN) return Pose.RISE;
        if (t < BLAST - WIND_UP) return Pose.HOVER;
        if (t < BLAST) return Pose.GRIP;
        if (t < BLAST + 10) return Pose.THROW;
        if (t < GRAB) return Pose.HOVER;
        if (t < THROW) return Pose.HIT;
        return Pose.TUMBLE;
    }

    /**
     * In the plaza's passes: flying to meet, the winner's wind-up just before the clash and his blow on it, the loser
     * knocked back, and wheeling round for the next.
     */
    private static Pose plaza(float t, boolean isPeter) {
        float rel = t - PLAZA.start();
        int k = (int) (rel / PLAZA.pass());
        if (k >= PLAZA.passes()) return isPeter ? Pose.HOVER : Pose.HIT;
        float u = (rel - k * PLAZA.pass()) / PLAZA.pass();
        boolean wins = SkyFight.peterWins(k) == isPeter;
        float clash = 0.38F, wind = clash - WIND_UP / (float) PLAZA.pass();
        if (u < wind) return Pose.FLY;
        if (u < clash) return wins ? Pose.WIND : Pose.FLY;
        if (u < 0.5F) return wins ? (isPeter ? Pose.BOLT : Pose.GRIP) : Pose.HIT;
        if (u < 0.65F) return wins ? Pose.HOVER : Pose.TUMBLE;
        return Pose.FLY;
    }

    /** What each is looking at, when hovering: the other, or Ted once Peter has come down. */
    public static Vec3 peterLook(float t, Facades f) {
        if (t >= LAND) return TED.add(0, 1.2, 0);
        Vec3 s = sylar(t, f);
        return s != null ? s : TED.add(0, 1, 0);
    }

    // ------------------------------------------------------------------
    // The two chunks
    // ------------------------------------------------------------------

    /** Chunk {@code which} (0 the first, 1 the second) at {@code t}, or null while it's still in the wall or once it has hit. */
    public static Vec3 chunk(int which, float t, Facades f) {
        int tear = which == 0 ? TEAR_1 : TEAR_2, fling = which == 0 ? FLING_1 : FLING_2, hit = which == 0 ? RUBBLE_EAST : RUBBLE_WEST;
        if (t < tear || t >= hit) return null;
        Vec3 from = which == 0 ? f.grabWest() : f.grabEast(), to = which == 0 ? f.hitEast() : f.hitWest();
        Vec3 out = pulled(which, f);
        if (t < fling) return lerp(from, out, easeOut(span(t, tear, fling)));
        // Flung straight through where Peter was hovering, and on into the building across the street.
        Vec3 aim = which == 0 ? PETER_BACK.add(0, 0.9, 0) : DODGE_1.add(0, 0.9, 0);
        double first = out.distanceTo(aim), second = aim.distanceTo(to), d = span(t, fling, hit) * (first + second);
        return d < first ? lerp(out, aim, (float) (d / first)) : lerp(aim, to, (float) ((d - first) / Math.max(second, 1e-3)));
    }

    /** Where a chunk is held, torn out and turning in Sylar's grip, before he throws it. */
    static Vec3 pulled(int which, Facades f) {
        Vec3 from = which == 0 ? f.grabWest() : f.grabEast();
        return from.add(which == 0 ? 2.6 : -2.6, 1.4, 0);
    }

    /** Where a chunk hits, the sidewalk below it (x on the sidewalk, z at the hit) and the side it's on. */
    public static Vec3 impact(int which, Facades f) { return which == 0 ? f.hitEast() : f.hitWest(); }

    // ------------------------------------------------------------------
    // The people on the sidewalks
    // ------------------------------------------------------------------

    /**
     * Where the people the rubble catches stand, {@code count} of them, alternating sides of the avenue: under the first
     * chunk's hit on the market's sidewalk, then under the second's across the street, then a few steps either side of each.
     */
    public static List<Vec3> victims(Facades f, int count) {
        List<Vec3> out = new ArrayList<>();
        double[] along = {0, -4, 4};
        for (int i = 0; i < count; i++) {
            boolean east = i % 2 == 0;
            Vec3 hit = east ? f.hitEast() : f.hitWest();
            double z = Math.floor(hit.z) + 0.5 + along[Math.min(i / 2, along.length - 1)];
            out.add(new Vec3(east ? 9.5 : -1.5, com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y + 1, z));
        }
        return out;
    }

    /** Which chunk's rubble comes down on victim {@code i}: the first (east) or the second (west). */
    public static int chunkFor(int i) { return i % 2; }

    /** The tick victim {@code i}'s rubble lands on them. */
    public static int pinnedAt(int i) { return (chunkFor(i) == 0 ? RUBBLE_EAST : RUBBLE_WEST) + FALL; }

    // ------------------------------------------------------------------
    // The snatch: Sylar breaks off to take someone, and Peter takes him off them
    // ------------------------------------------------------------------

    /**
     * Whether the fight can be held at {@code ft} (its own clock) for the snatch: while nothing is in flight that would
     * hang in the air. During the plaza passes, once Peter has pulled free of the wall until the first chunk is torn, and
     * once the fight is over (Sylar comes back out of the tower).
     */
    public static boolean holdable(float ft) {
        return ft >= ACTION + 20 && ft < HURL - 2 || ft >= FREED + 4 && ft < TEAR_1 - 2 || ft >= LAND + 10;
    }

    /**
     * Sylar breaking off from the fight, after the wave, to take one of the players on their way back to Guynorman: he
     * comes down to them, lifts them off their feet by the throat with his power and says "You...", like he knows them.
     * They can answer (the dialogue box); the moment they do, or if they take too long, he begins to answer, and Peter
     * slams into him before he can finish and carries him back into the fight. The fight's own clock is held from
     * {@link #start} until {@link #AFTER} ticks past {@link #rescue}, so everything in the script (the chunks, the rubble,
     * the crater) picks up where it stopped.
     *
     * @param start  the light tick it began, or -1 for none
     * @param victim the entity id of the player taken (for clients)
     * @param from   where they stood when he came for them
     * @param hold   where he hovers to hold them (found clear by the server, {@link #findHold})
     * @param rescue the light tick Peter hits him, or -1 while that isn't known yet
     */
    public record Snatch(int start, int victim, Vec3 from, Vec3 hold, int rescue) {
        /** He arrives over them; his grip closes (they're lifted); "You..." (the box opens). */
        public static final int ARRIVE = 40, GRIP = 46, YOU = 60;
        /** How long Peter's flight in takes, and how long after his hit until the fight goes on. */
        public static final int PETER_RUN = 24, AFTER = 38;
        /** How long they have to answer before Peter comes anyway. */
        public static final int REPLY_WAIT = 140;
        /** How high they're lifted (their feet off the ground) and how long the lift takes. */
        static final double LIFT = 2.4;
        static final int LIFT_TICKS = 22;
        /** How high he's knocked straight up off them before he's carried away: into the avenue's open sky. */
        static final double KNOCK = 8;
        public static final Snatch NONE = new Snatch(-1, -1, Vec3.ZERO, Vec3.ZERO, -1);
        /** The id the box's portrait asks the client for: the fight's drawn Sylar. */
        public static final int PORTRAIT = -100;

        /** The same snatch with Peter's hit at {@code at}. */
        public Snatch rescued(int at) { return new Snatch(start, victim, from, hold, at); }

        /** How tight his grip is on them at {@code t}, 0 to 1: it closes over a couple of seconds and lets go at the hit. */
        public float choke(float t) {
            if (start < 0) return 0;
            float u = t - start;
            float on = ease(span(u, GRIP, GRIP + 50));
            if (rescue >= 0 && t >= rescue) on *= 1 - ease(span(t, rescue, rescue + 40));
            return on;
        }

        public boolean on() { return start >= 0; }

        /** Ticks the fight is held for: open until Peter's hit is known. */
        public int held() { return rescue < 0 ? Integer.MAX_VALUE : rescue + AFTER - start; }

        /** Whether it's playing at light tick {@code t}. */
        public boolean playing(float t) { return start >= 0 && t >= start && t - start < held(); }

        /** The fight's own clock at light tick {@code t}: held while the snatch plays. */
        public float fight(float t) {
            if (start < 0 || t < start) return t;
            return t - start < held() ? start : t - held();
        }

        /** The light tick at which fight tick {@code ft} plays (the inverse of {@link #fight}). */
        public float light(float ft) { return start < 0 || ft < start ? ft : ft + (rescue < 0 ? 100000 : held()); }

        /** Where Sylar was in the fight at {@code start} (the tower's hole once he's in it), and where Peter was. */
        public static Vec3 sylarAt(int start, Facades f) { Vec3 s = LastDayFight.sylar(start, f); return s != null ? s : PLAZA.impactGuess(); }
        public Vec3 sylarFrom(Facades f) { return sylarAt(start, f); }
        public Vec3 peterFrom(Facades f) { Vec3 p = LastDayFight.peter(start, f); return p != null ? p : SkyFight.LANDING; }

        /** From them toward him, flat. */
        private Vec3 side() {
            Vec3 d = hold.subtract(from);
            Vec3 flat = new Vec3(d.x, 0, d.z);
            return flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : flat.normalize();
        }

        /** Where he hovers to hold them. */
        public Vec3 hold(Facades f) { return hold; }

        /**
         * A clear place for him to hold someone standing at {@code from}: three and a half blocks off and a little above
         * their head, on the side he comes from if he can, turning round them until his body, the line to their throat
         * and the open sky over him (where Peter knocks him) are all clear. Read from the world by the server, sent to
         * clients.
         */
        public static Vec3 findHold(Level level, Vec3 from, Vec3 comingFrom) {
            Vec3 d = comingFrom.subtract(from);
            double base = Math.atan2(d.z, d.x);
            if (d.x * d.x + d.z * d.z < 1e-4) base = -Math.PI / 2;
            int[] turns = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
            for (double up : new double[] {2.6, 3.2, 2.0})
                for (double reach : new double[] {3.5, 2.8})
                    for (int turn : turns) {
                        double a = base + Math.toRadians(turn);
                        Vec3 at = from.add(Math.cos(a) * reach, up, Math.sin(a) * reach);
                        if (clear(level, at, from)) return at;
                    }
            return from.add(0, 3.2, -2.8);
        }

        private static boolean clear(Level level, Vec3 at, Vec3 from) {
            // His body, and the sky over him that he's knocked up into.
            for (double dy = -0.2; dy <= KNOCK + 2; dy += 0.5)
                for (double dx : new double[] {-0.4, 0.4})
                    for (double dz : new double[] {-0.4, 0.4}) {
                        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(at.x + dx, at.y + dy, at.z + dz);
                        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return false;
                    }
            // The line from his hand to their throat, and the air they're lifted into.
            Vec3 throat = from.add(0, LIFT + 1.5, 0);
            for (int k = 0; k <= 8; k++) {
                Vec3 v = at.add(0, 1.3, 0).lerp(throat, k / 8.0);
                net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(v);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return false;
            }
            for (double dy = 0; dy <= LIFT + 2; dy += 0.5) {
                net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(from.x, from.y + dy, from.z);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && dy > 0.6) return false;
            }
            return true;
        }

        /** Where the player is held (their feet) at light tick {@code t}: off the ground and drawn a step toward him. */
        public Vec3 held(float t, Facades f) {
            float u = t - start;
            float k = ease(span(u, GRIP, GRIP + LIFT_TICKS));
            Vec3 up = from.add(side().scale(0.6 * k)).add(0, LIFT * k, 0);
            // Kicking against it.
            return up.add(Math.sin(u * 0.9) * 0.04 * k, Math.sin(u * 0.53) * 0.06 * k, 0);
        }

        /** Whether the player is in his grip at {@code t}. */
        public boolean gripping(float t) {
            float u = t - start;
            return start >= 0 && u >= GRIP && (rescue < 0 || t < rescue);
        }

        /**
         * The way between {@code a} and {@code b}: straight up into the open sky over the avenue and along it high up (by
         * the plaza's gate when one end is up at the plaza), then down. Never across a facade.
         */
        private static Vec3[] route(Vec3 a, Vec3 b) {
            boolean far = Math.min(a.z, b.z) < -40 && Math.abs(a.z - b.z) > 30;
            if (far) return new Vec3[] {a, up(a), SYLAR_GATE, up(b), b};
            return new Vec3[] {a, high(a, b), high(b, a), b};
        }

        /** High over the avenue above a point down at the market's end of it (the plaza's end stays as it is). */
        private static Vec3 up(Vec3 v) { return v.z < -40 ? v : new Vec3(4, Math.max(v.y, 82), v.z); }

        /** Over {@code v}, as high as the higher of the two ends (and at least well over the street). */
        private static Vec3 high(Vec3 v, Vec3 other) { return new Vec3(v.x, Math.max(Math.max(v.y, other.y), 76), v.z); }

        private static Vec3 on(Vec3[] path, float k) { return along(k, path); }

        /** Sylar at light tick {@code t} while it plays (null once he's back in the tower). */
        public Vec3 sylar(float t, Facades f) {
            float u = t - start;
            Vec3 from0 = sylarFrom(f);
            if (u < ARRIVE) return on(route(from0, hold), ease(u / ARRIVE));
            if (rescue < 0 || t < rescue) return hold.add(0, Math.sin(u * 0.21) * 0.1, 0);
            // Knocked straight up off them into the open sky, then carried back into the fight.
            float k = span(t, rescue, rescue + AFTER);
            Vec3 knocked = hold.add(0, KNOCK, 0);
            Vec3 at = k < 0.3F ? lerp(hold, knocked, easeOut(k / 0.3F)) : on(route(knocked, from0), ease((k - 0.3F) / 0.7F));
            if (LastDayFight.sylar(start, f) == null && k >= 0.98F) return null;
            return at;
        }

        /** Peter at light tick {@code t} while it plays: holding where he was, then the streak in, then carrying Sylar off. */
        public Vec3 peter(float t, Facades f) {
            Vec3 p0 = peterFrom(f);
            // Waiting where he was: hovering, or on his feet by Ted once the fight is over.
            if (rescue < 0 || t < rescue - PETER_RUN) return start >= LAND ? p0 : p0.add(0, Math.sin(t * 0.2) * 0.12, 0);
            // He comes down on Sylar from above and behind, driving him up and off them.
            Vec3 hit = hold.add(side().scale(0.8)).add(0, -0.6, 0);
            float run = span(t, rescue - PETER_RUN, rescue);
            if (t < rescue) return on(new Vec3[] {p0, high(p0, hit).add(0, 6, 0), hold.add(0, 4, 0), hit}, easeIn(run) * 0.6F + run * 0.4F);
            float k = span(t, rescue, rescue + AFTER);
            Vec3 s = sylar(t, f);
            Vec3 pushing = (s == null ? sylarFrom(f) : s).add(0, -1.3, 0);
            return k < 0.55F ? pushing : lerp(pushing, p0, ease((k - 0.55F) / 0.45F));
        }

        public Pose sylarPose(float t) {
            float u = t - start;
            if (u < ARRIVE - WIND_UP) return Pose.FLY;
            if (u < GRIP) return Pose.WIND;
            if (rescue < 0 || t < rescue) return Pose.GRIP;
            if (t < rescue + 12) return Pose.HIT;
            if (t < rescue + AFTER - 8) return Pose.TUMBLE;
            return Pose.HOVER;
        }

        public Pose peterPose(float t) {
            if (rescue < 0 || t < rescue - PETER_RUN) return start >= LAND ? Pose.REACH : Pose.HOVER;
            if (t < rescue - 4) return Pose.FLY;
            if (t < rescue + AFTER * 0.55F) return Pose.REACH;
            if (t < rescue + AFTER - 6) return Pose.FLY;
            return start >= LAND ? Pose.REACH : Pose.HOVER;
        }

        /** For the cue: start, victim, where they stood and where he holds them (tenths), and the rescue tick. */
        public List<Integer> encode() {
            return List.of(start, victim, (int) Math.round(from.x * 10), (int) Math.round(from.y * 10), (int) Math.round(from.z * 10),
                    (int) Math.round(hold.x * 10), (int) Math.round(hold.y * 10), (int) Math.round(hold.z * 10), rescue);
        }

        public static Snatch decode(List<Integer> ints, int at) {
            if (ints.size() < at + 9 || ints.get(at) < 0) return NONE;
            return new Snatch(ints.get(at), ints.get(at + 1), new Vec3(ints.get(at + 2) / 10.0, ints.get(at + 3) / 10.0, ints.get(at + 4) / 10.0),
                    new Vec3(ints.get(at + 5) / 10.0, ints.get(at + 6) / 10.0, ints.get(at + 7) / 10.0), ints.get(at + 8));
        }
    }

    // ------------------------------------------------------------------
    // The beats, for the drawing and the sound
    // ------------------------------------------------------------------

    /** Every moment something happens that the client draws or plays once. */
    public enum Beat {
        ENTRY_BOOM(PETER_IN + 34), SYLAR_SHOWS(SYLAR_IN), MEET(ACTION),
        PASS_0(-1), PASS_1(-1), PASS_2(-1),
        GRIPPED(GRIP), HURLED_DOWN(HURL), CRASH(HURLED), PULLS_FREE(FREED), ARRIVES(SYLAR_HERE), BOLT(CLASH),
        TORN_1(TEAR_1), FLUNG_1(FLING_1), HIT_1(RUBBLE_EAST), TORN_2(TEAR_2), FLUNG_2(FLING_2), HIT_2(RUBBLE_WEST),
        HAMMER(SMASH), INTO_ROAD(CRATER), LIFTS(RISE), FORCE(BLAST),
        TACKLED(GRAB), THROWN_NORTH(THROW), INTO_TOWER(TOWER), LANDS(LAND);

        private final int tick;
        Beat(int tick) { this.tick = tick; }

        public int tick() {
            return switch (this) {
                case PASS_0 -> PLAZA.clashAt(0);
                case PASS_1 -> PLAZA.clashAt(1);
                case PASS_2 -> PLAZA.clashAt(2);
                default -> tick;
            };
        }

        /** Where it happens. */
        public Vec3 where(Facades f) {
            return switch (this) {
                case ENTRY_BOOM -> peter(tick(), f);
                case SYLAR_SHOWS -> SkyFight.sylarStart(PLAZA, 0);
                case MEET, PASS_0, PASS_1, PASS_2 -> {
                    Vec3 p = peter(tick(), f), s = sylar(tick(), f);
                    yield s == null ? p : p.add(s).scale(0.5);
                }
                case GRIPPED, HURLED_DOWN -> peterAfterPlaza();
                case CRASH, PULLS_FREE -> f.crash();
                case ARRIVES -> SYLAR_CLOSE;
                case BOLT -> MEET_PETER.add(MEET_SYLAR).scale(0.5);
                case TORN_1 -> f.grabWest();
                case FLUNG_1 -> pulled(0, f);
                case HIT_1 -> f.hitEast();
                case TORN_2 -> f.grabEast();
                case FLUNG_2 -> pulled(1, f);
                case HIT_2 -> f.hitWest();
                case HAMMER -> SYLAR_BACK.add(0, 1, 0);
                case INTO_ROAD, LIFTS -> CRATER_AT;
                case FORCE -> SYLAR_RISEN.add(0, 1, 0);
                case TACKLED, THROWN_NORTH -> SYLAR_RISEN;
                case INTO_TOWER -> PLAZA.impactGuess();
                case LANDS -> SkyFight.LANDING;
            };
        }

        /** Whether Peter came off better in this plaza pass. */
        public boolean peterWins() {
            return switch (this) { case PASS_0 -> SkyFight.peterWins(0); case PASS_1 -> SkyFight.peterWins(1);
                case PASS_2 -> SkyFight.peterWins(2); default -> true; };
        }
    }
}
