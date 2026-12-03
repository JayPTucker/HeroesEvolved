package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.SkyFight;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Last Day's ending, as numbers the server and every client share: Peter freeing Guynorman and opening the breach
 * ({@link Rescue}), and the cinematic once the last of them is through it ({@link Finale}). Timed in ticks from each one's
 * start (light ticks, as {@link LastDayFight} is). What the player sees is in {@code docs/the-last-day.md}.
 */
public final class LastDayFinale {
    /**
     * The breach Peter opens: half its width and half its height. A viber's own size, so it looks and opens like every
     * other breach, and shows the far side through it the same way ({@code BreachViewClient}).
     */
    public static final double BREACH_W = VibeGeometry.PORTAL_WIDTH, BREACH_H = VibeGeometry.PORTAL_HEIGHT;
    /**
     * The breach views' ids (the street mouth shows the hall, the hall mouth the street): negative, so they never meet a
     * viber's, which count up from 1.
     */
    public static final int STREET_VIEW = -1001, HALL_VIEW = -1002;

    private LastDayFinale() {}

    private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static float easeOut(float x) { x = Mth.clamp(x, 0, 1); return 1 - (1 - x) * (1 - x) * (1 - x); }
    private static float easeIn(float x) { x = Mth.clamp(x, 0, 1); return x * x * x; }
    static float span(float t, float from, float to) { return Mth.clamp((t - from) / (to - from), 0, 1); }
    private static Vec3 lerp(Vec3 a, Vec3 b, float k) { return a.add(b.subtract(a).scale(k)); }

    /** The point {@code k} of the way along a path through {@code points}, by distance. */
    static Vec3 along(float k, Vec3... points) {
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

    /** Where a breach mouth's middle is, over its feet. */
    public static Vec3 mouth(Vec3 feet) { return feet.add(0, BREACH_H, 0); }

    private static List<Integer> tenths(Vec3... points) {
        List<Integer> out = new ArrayList<>();
        for (Vec3 v : points) { out.add((int) Math.round(v.x * 10)); out.add((int) Math.round(v.y * 10)); out.add((int) Math.round(v.z * 10)); }
        return out;
    }

    private static Vec3 point(List<Integer> ints, int at) {
        return new Vec3(ints.get(at) / 10.0, ints.get(at + 1) / 10.0, ints.get(at + 2) / 10.0);
    }

    // ------------------------------------------------------------------
    // Peter frees Guynorman and opens the breach
    // ------------------------------------------------------------------

    /**
     * Once the fight is over and Theresa has been found, Peter comes down the avenue from Ted, soot-black and bleeding,
     * takes the stone off Guynorman with his power, lands, and tears a breach open into the stasis hall below Primatech.
     * It stays open until the last of them is through.
     *
     * @param start the light tick it began, or -1
     * @param from  where Peter was (beside Ted)
     * @param slab  the middle of the stone on Guynorman
     * @param entry the street mouth's feet (on the avenue, the slab's side of the road)
     * @param exit  the hall mouth's feet
     */
    public record Rescue(int start, Vec3 from, Vec3 slab, Vec3 entry, Vec3 exit) {
        /** He arrives over the stone; his grip takes it; it's thrown aside; Guynorman is free; he lands. */
        public static final int FLY = 44, LIFT = 100, THROW = 112, FREE = 114, LAND = 138;
        /** The breach tears open from his palm, and is open. */
        public static final int OPEN_FROM = 144, OPEN = 176;
        /**
         * Hanging over the stone he turns to them and talks, face to face in the dialogue box (everyone turned to him):
         * from {@code TALK}, the stone off him for {@code FIRST} ticks, then the way out until the box closes itself.
         * His grip takes the stone ({@link #LIFT}) as he says the second line.
         */
        public static final int TALK = FLY - 4, FIRST = 56, SECOND = 70;
        /** His face in the box: the client's stand-in for the Peter it draws ({@code DialogueScreen.STAND_INS}). */
        public static final int PORTRAIT = -101;
        /** Whose eyes he meets while he talks: set by each client to its own camera (null on the server). */
        public static Vec3 listener;
        public static final Rescue NONE = new Rescue(-1, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO);

        public boolean on() { return start >= 0; }

        /** Where he hangs over the stone to lift it: a little out over the road from it. */
        Vec3 over() { return slab.add(-2.2, 3.6, 0); }

        /** Where he stands guard, just north of the street mouth, facing up the avenue. */
        public Vec3 guard() { return entry.add(0, 0, -2.2); }

        /** Peter at light tick {@code t}. */
        public Vec3 peter(float t) {
            float u = t - start;
            Vec3 over = over();
            if (u < FLY) {
                Vec3 high = new Vec3(4.5, Math.max(from.y, over.y) + 14, (from.z + over.z) / 2);
                return along(ease(u / FLY), from, from.add(0, 10, 0), high, over.add(0, 4, 0), over);
            }
            if (u < THROW + 8) return over.add(0, Math.sin(u * 0.2) * 0.1, 0);
            if (u < LAND) return lerp(over, guard(), ease(span(u, THROW + 8, LAND)));
            return guard();
        }

        public Pose peterPose(float t) {
            float u = t - start;
            if (u < FLY - 4) return Pose.FLY;
            if (u < LIFT - 6) return Pose.HOVER;
            if (u < LIFT) return Pose.WIND;
            if (u < THROW) return Pose.GRIP;
            if (u < THROW + 8) return Pose.THROW;
            if (u < LAND - 4) return Pose.FLY;
            if (u < OPEN_FROM) return Pose.IDLE;
            if (u < OPEN + 6) return Pose.AIM;
            return Pose.IDLE;
        }

        /** What he looks at: the stone, then the breach he opens, then up the avenue at the light. */
        public Vec3 peterLook(float t) {
            float u = t - start;
            if (u >= TALK && u < LIFT - 6 && listener != null) return listener;
            if (u < THROW + 8) return slab;
            if (u < OPEN + 10) return mouth(entry);
            return new Vec3(4.5, CityGrid.STREET_Y + 3, -60);
        }

        /** How open both mouths are at {@code t}, 0 to 1. */
        public float open(float t) { return start < 0 ? 0 : ease(span(t - start, OPEN_FROM, OPEN)); }

        /** Whether the breach can be crossed at {@code t}. */
        public boolean crossable(float t) { return start >= 0 && t - start >= OPEN - 4; }

        /**
         * Stone {@code i} of the slab at {@code t} (each lifted out of its cell, turning, then flung out over the road and
         * down), or null while it's still in place or once it's gone. {@code cell} is its block's centre.
         */
        public Vec3 stone(float t, Vec3 cell, int i) {
            float u = t - start;
            if (u < LIFT || u > THROW + 18) return null;
            Vec3 up = cell.add(0, 2.2 + i * 0.35, 0);
            if (u < THROW) return lerp(cell, up, easeOut(span(u, LIFT, THROW - 2)));
            float k = span(u, THROW, THROW + 18);
            Vec3 land = cell.add(-6 - i * 1.3, -0.3, (i - 1.5) * 1.6);
            Vec3 at = lerp(up, land, k);
            return at.add(0, Math.sin(k * Math.PI) * 2.5, 0);
        }

        public List<Integer> encode() {
            List<Integer> out = new ArrayList<>(List.of(start));
            out.addAll(tenths(from, slab, entry, exit));
            return out;
        }

        public static Rescue decode(List<Integer> ints, int at) {
            if (ints.size() < at + 13 || ints.get(at) < 0) return NONE;
            return new Rescue(ints.get(at), point(ints, at + 1), point(ints, at + 4), point(ints, at + 7), point(ints, at + 10));
        }
    }

    // ------------------------------------------------------------------
    // The cinematic
    // ------------------------------------------------------------------

    /**
     * The last of them is through the breach: about a minute, most of it in slowed time. In the hall Claire runs at the
     * breach and Noah holds her back; Ted goes off; Peter, on one knee in the street, holds the blast back with both hands
     * while time crawls round him; the front takes people in the street, and a parent and child behind a shop window; Peter
     * gets up and tries for the breach, and Sylar steps out of nowhere and runs him through with Hiro Nakamura's sword and
     * lifts him on it; time comes back, and the blast bursts through the closing breach into the hall. The last of it is
     * seen through everyone's own eyes: it comes down the hall at them, throws them back into the walls, and they go
     * under. Then nothing, until the pods open 103 years later.
     *
     * @param start     the light tick it began, or -1
     * @param entry     the street mouth's feet
     * @param exit      the hall mouth's feet
     * @param window    a shop window up the avenue (the glass cell's centre), with the parent and child just inside it
     * @param windowOut which way the window faces (out of the building), flat
     */
    public record Finale(int start, Vec3 entry, Vec3 exit, Vec3 window, Vec3 windowOut) {
        /** The whole of it, about a minute. */
        public static final int LENGTH = 1120;
        /** Claire running at it; Ted goes off; Peter holds it; time slows round him. */
        public static final int CLAIRE_RUNS = 6, DETONATE = 60, HOLD = 110, SLOWED = 150;
        /** The front takes the runner, then the two by the curb, then the window (its dust at the glass at GLASS). */
        public static final int RUNNER = 260, PAIR = 340, WINDOW = 420, GLASS = 530, CLOSE = 580;
        /** Peter gets up, turns, and goes for the breach. */
        public static final int RISES = 700, TURNS = 728, STAGGER = 748, REACHES = 836;
        /** Sylar out of nowhere, the thrust, the lift, held up. */
        public static final int APPEARS = 820, THRUST = 852, LIFTS = 872, LIFTED = 930;
        /**
         * How long Sylar's thrust takes to drive home (his stab starts this long before THRUST, so the blade goes in on it),
         * and how long his arm takes to lift Peter on the sword (ActorMotion's STAB and SWORD_LIFT are timed on these).
         */
        public static final int DRIVE = 3, LIFT_TICKS = 22;
        /**
         * Time comes back and the blast fills the breach; it starts to shut; the blast bursts through it into the hall
         * (SHOCK); the view goes to everyone's own eyes as it comes down the hall at them (POV); it reaches them and throws
         * them back into the walls (THROWN), the breach shut behind it (SHUT); out cold (BLACK).
         */
        public static final int RESUMES = 980, SHUT_FROM = 996, SHOCK = 1008, POV = 1022, THROWN = 1030, SHUT = 1034, BLACK = 1092;
        /** How far the blast has burst out of the hall's mouth by the cut to their own eyes, in blocks. */
        public static final float BURST = 4.5F;
        public static final Finale NONE = new Finale(-1, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, new Vec3(1, 0, 0));

        public boolean on() { return start >= 0; }

        /** Ticks into it at light tick {@code t}. */
        public float c(float t) { return t - start; }

        public boolean playing(float t) { return start >= 0 && t >= start && t - start < LENGTH; }

        /** Where Peter kneels: just north of the street mouth, facing up the avenue. */
        public Vec3 kneel() { return entry.add(0, 0, -2.2); }

        /** The runner, on the avenue up toward the plaza, and the two holding each other by the curb a little nearer. */
        public static final Vec3 RUNNER_AT = new Vec3(2.5, CityGrid.STREET_Y + 1, 19.5), PAIR_AT = new Vec3(7.2, CityGrid.STREET_Y + 1, 27.5),
                PAIR_B = PAIR_AT.add(-0.7, 0, 0.6);

        /**
         * Where the parent and child stand: just inside the window, on the shop's floor (the glass is the block above the
         * one at the feet, with air under it inside; the client puts their feet on whatever floor is really there).
         */
        public Vec3 parent() { return window.subtract(windowOut.scale(1.3)).add(0, -1.5, 0).add(windowOut.cross(new Vec3(0, 1, 0)).scale(0.45)); }
        public Vec3 child() { return window.subtract(windowOut.scale(1.1)).add(0, -1.5, 0).add(windowOut.cross(new Vec3(0, 1, 0)).scale(-0.4)); }

        /** How far from Ted something at {@code at} is. */
        static double far(Vec3 at) { return IntroBlast.distance(at.x, at.z); }

        /**
         * How far ahead of the blast's radius its dust is drawn: where the eye sees the front. Measured from BlastRenderer,
         * at the wall heights the film reaches: the face's small billows stand 7.5 to 9.5 blocks out and the dust rolling
         * along the ground 6 to 10, so the dust's leading edge is about 8 out and nowhere more than 10.5. Everything here
         * is timed on that edge, not on the radius behind it, or people are swallowed by the dust before they start to
         * burn (at 6, the runner vanished into it two blocks before he caught).
         */
        public static final float LEAD = 9;
        /** How far short of Peter the edge is held while he holds it back. */
        public static final float HELD_SHORT = 3;

        /**
         * How far the blast's visible edge has come from Ted at {@code c}, in blocks (-1 before he goes off), slowed round
         * Peter. Each shot's people are reached a little way into it and gone (BURN blocks past them) before it ends; the
         * parent at the window gets to the door and back first; and it is held a few blocks short of Peter until time comes
         * back. Never backward, wherever the window is.
         */
        public float edge(float c) {
            if (c < DETONATE) return -1;
            float runner0 = (float) far(RUNNER_AT), runnerAt = (float) far(runner(RUNNER)), runnerGone = (float) far(runner(PAIR));
            float pairA = (float) far(PAIR_AT), pairB = (float) far(PAIR_B);
            float nearer = (float) Math.min(far(parent()), far(child())), further = (float) Math.max(far(parent()), far(child()));
            float held = (float) far(kneel()) - HELD_SHORT;
            float hold = runner0 - 22, atRunner = Math.max(hold, runnerAt - 3);
            float byPair = Math.max(atRunner, Math.max(runnerGone + BURN + 1.5F, Math.min(pairA, pairB) - 2.5F));
            float pastPair = Math.max(byPair, Math.max(pairA, pairB) + BURN + 1.5F);
            float atGlass = Math.max(pastPair, nearer - 0.3F), pastWindow = Math.max(atGlass, further + BURN + 1);
            float held0 = Math.max(pastWindow, held - 1.5F), held1 = Math.max(held0, held);
            if (c < HOLD) return Mth.lerp(span(c, DETONATE, HOLD), LEAD, hold);
            if (c < RUNNER) return Mth.lerp(span(c, HOLD, RUNNER), hold, atRunner);
            if (c < PAIR) return Mth.lerp(span(c, RUNNER, PAIR), atRunner, byPair);
            if (c < WINDOW) return Mth.lerp(span(c, PAIR, WINDOW), byPair, pastPair);
            if (c < GLASS) return Mth.lerp(span(c, WINDOW, GLASS), pastPair, atGlass);
            if (c < CLOSE) return Mth.lerp(span(c, GLASS, CLOSE), atGlass, pastWindow);
            if (c < RISES) return Mth.lerp(span(c, CLOSE, RISES), pastWindow, held0);
            if (c < RESUMES) return Mth.lerp(span(c, RISES, RESUMES), held0, held1);
            // Time comes back: the front goes on at its full speed, over him and the breach and on.
            return held1 + IntroBlast.SPEED * 1.6F * (c - RESUMES);
        }

        /** The blast's radius at {@code c} (what the 3D blast is drawn at): {@link #LEAD} behind its visible edge. */
        public float front(float c) {
            float edge = edge(c);
            return edge < 0 ? -1 : Math.max(0, edge - LEAD);
        }

        /** How many blocks the front takes to pass through someone in slowed time (they're gone once it has). */
        public static final float BURN = 3.5F;

        /** The blast's own clock at {@code c}: the tick at which its front is {@link #front} (for the 3D blast's drawing). */
        public float blastTime(float c) {
            float want = front(c);
            if (want < 0) return Float.NEGATIVE_INFINITY;
            float lo = 0, hi = 400;
            for (int i = 0; i < 30; i++) {
                float mid = (lo + hi) / 2;
                if (IntroBlast.front(mid) < want) lo = mid; else hi = mid;
            }
            return hi;
        }

        /** How strongly time is slowed round Peter at {@code c}, 0 to 1. */
        public float slowed(float c) {
            return ease(span(c, HOLD, SLOWED)) * (1 - ease(span(c, RESUMES, RESUMES + 8)));
        }

        /** How far the visible edge has burned past a point at {@code at} by {@code c}, in blocks (negative before it gets there). */
        public float past(Vec3 at, float c) {
            float edge = edge(c);
            return edge < 0 ? -999 : edge - (float) far(at);
        }

        /** How open the breach is, 0 to 1 (it shuts as time comes back). */
        public float open(float c) { return 1 - ease(span(c, SHUT_FROM, SHUT)); }

        /**
         * How far the blast has come out of the hall's mouth at {@code c}, in blocks, as seen by someone {@code reach}
         * blocks from the mouth (-1 before it comes through): out to {@link #BURST} in the shot from the hall, then down
         * the hall at them in their own eyes, reaching them as they're thrown ({@link #THROWN}), and on past them.
         */
        public static float burst(float c, double reach) {
            if (c < SHOCK) return -1;
            float far = (float) Math.max(reach, BURST + 0.5);
            if (c < POV) { float k = span(c, SHOCK, POV); return BURST * (1 - (1 - k) * (1 - k)); }
            if (c < THROWN) return Mth.lerp(span(c, POV, THROWN), BURST, far);
            return far + 1.2F * (c - THROWN);
        }

        // The people ------------------------------------------------------------------------------

        /** Peter: on one knee holding it back; up, turned, stumbling for the breach; run through and lifted on the sword. */
        public Vec3 peter(float c) {
            Vec3 k = kneel();
            if (c < RISES) return k;
            Vec3 near = entry.add(0, 0, -0.95);
            if (c < STAGGER) return k;
            if (c < THRUST) return lerp(k, near, easeOut(span(c, STAGGER, THRUST)) * 0.85F);
            Vec3 stabbed = lerp(k, near, 0.85F);
            if (c < LIFTS) return stabbed;
            // About where the sword holds him up (the client fits him to the blade where Sylar's hand really is).
            Vec3 lifted = sylarAt().add(0, 1.05, 0).add(0, 0, 1.15);
            return lerp(stabbed, lifted, ease(span(c, LIFTS, LIFTS + LIFT_TICKS)));
        }

        public Pose peterPose(float c) {
            if (c < HOLD) return Pose.KNEEL;
            if (c < RISES) return Pose.HOLD_BACK;
            if (c < STAGGER) return Pose.STAND_UP;
            if (c < THRUST) return Pose.STAGGER;
            if (c < LIFTS) return Pose.IMPALED;
            return Pose.LIMP;
        }

        /** Peter faces up the avenue holding it, and the breach once he goes for it. */
        public Vec3 peterLook(float c) {
            if (c < TURNS) return kneel().add(0, 1.4, -20);
            return mouth(entry);
        }

        /** Where Sylar steps out of nowhere: right behind Peter, between him and the light. */
        Vec3 sylarAt() { return lerp(kneel(), entry.add(0, 0, -0.95), 0.85F).add(0, 0, -1.25); }

        /** Sylar, from {@link #APPEARS} until the blast's edge reaches him once time is back (null otherwise). */
        public Vec3 sylar(float c) {
            if (c < APPEARS) return null;
            if (c >= RESUMES && past(sylarAt(), c) >= 0) return null;
            return sylarAt();
        }

        /** Whether Peter is still to be seen: until the blast's edge reaches him once time is back. */
        public boolean peterShown(float c) { return c < RESUMES || past(peter(c), c) < 0; }

        public Pose sylarPose(float c) {
            if (c < THRUST - DRIVE) return Pose.WIND;
            if (c < LIFTS) return Pose.STAB;
            return Pose.SWORD_LIFT;
        }

        /** Sylar faces Peter's back (the breach beyond him). */
        public Vec3 sylarLook() { return mouth(entry); }

        /** Claire: runs from Pod 14 toward the breach and is caught a few steps short. */
        public Vec3 claire(float c) {
            Vec3 from = exit.add(5, 0, 10), stop = exit.add(1.2, 0, 2.4);
            return lerp(from, stop, easeOut(span(c, CLAIRE_RUNS, CLAIRE_RUNS + 34)));
        }

        public Pose clairePose(float c) {
            if (c < CLAIRE_RUNS + 34) return Pose.RUN;
            if (c >= THRUST && c < RESUMES + 40) return Pose.SCREAM;
            return Pose.PULLED_BACK;
        }

        /** Noah: right behind her, and his arms round her as she gets there. */
        public Vec3 noah(float c) {
            Vec3 from = exit.add(4, 0, 9.5), stop = exit.add(1.5, 0, 3.3);
            return lerp(from, stop, easeOut(span(c, CLAIRE_RUNS + 6, CLAIRE_RUNS + 40)));
        }

        public Pose noahPose(float c) { return c < CLAIRE_RUNS + 36 ? Pose.RUN : Pose.RESTRAIN; }

        /** Claire and Noah look at the breach. */
        public Vec3 hallLook() { return mouth(exit); }

        /** The runner: running south down the avenue, toward the market, glancing back. */
        public Vec3 runner(float c) {
            // In slowed time: a step or two over the whole shot.
            return RUNNER_AT.add(0, 0, span(c, HOLD, RUNNER + 80) * 1.2);
        }

        // The camera -----------------------------------------------------------------------------

        /**
         * Where the camera is and what it looks at at {@code c}, or null for the player's own eyes. Two of the shots look
         * through the breach: past Peter into the hall (Claire held back), and from the hall past Claire at Peter on
         * Sylar's sword in the street, the blast coming through behind them.
         */
        public Vec3[] camera(float c) {
            Vec3 x = exit, p = kneel();
            Vec3 in = windowOut.scale(-1);
            Vec3[] shot;
            if (c < 60) shot = shot(x.add(5.5, 2.6, -5.5), x.add(0.5, 1.4, 2), c, 0, 60, 0.6);
            else if (c < HOLD) shot = shot(x.add(-3.4, 1.8, 3.0), claire(c).add(0, 1.5, 0), c, 60, HOLD, 0.3);
            else if (c < 180) shot = shot(p.add(3.2, 0.7, 3.4), p.add(0, 1.6, -7), c, HOLD, 180, 0.8);
            else if (c < RUNNER) shot = shot(p.add(-1.6, 1.5, -4.6), p.add(0, 1.3, 0), c, 180, RUNNER, 0.4);
            else if (c < PAIR) shot = shot(runner(c).add(-4.5, 1.6, 8.5), runner(c).add(0, 1.2, 0), c, RUNNER, PAIR, 0.5);
            else if (c < WINDOW) shot = shot(PAIR_AT.add(4.5, 1.4, 8), PAIR_AT.add(-0.4, 1.1, 0.3), c, PAIR, WINDOW, 0.5);
            else if (c < CLOSE) shot = shot(window.add(windowOut.scale(4.5)).add(0, -0.2, 6), window.add(in.scale(1.2)).add(0, -0.5, -0.2),
                    c, WINDOW, CLOSE, 0.6);
            else if (c < APPEARS) shot = shot(p.add(4.6, 1.2, 1.4), p.add(0, 1.2, -0.8), c, CLOSE, APPEARS, 0.5);
            else if (c < 900) shot = shot(peter(THRUST).add(3.2, 1.4, 0.6), peter(THRUST).add(0, 1.3, -0.6), c, APPEARS, 900, 0.3);
            else if (c < 950) shot = shot(x.add(-2.6, 1.7, 5.2), claire(c).add(0, 1.55, 0), c, 900, 950, 0.25);
            // From the hall, low, Claire at the edge of the frame: through the mouth, Peter on the sword in the street.
            else if (c < RESUMES) shot = shot(x.add(-1.0, 1.0, 4.4), mouth(x).add(0, 0.45, 0), c, 950, RESUMES, 0.3);
            // Time back: the blast fills the breach, white, as it starts to shut. From their left, so the mouth is clear of
            // them: it a little left of the middle, Claire and Noah to the right of it.
            else if (c < SHOCK) shot = shot(x.add(-2.4, 1.3, 4.4), mouth(x).add(0.45, -0.1, 0.9), c, RESUMES, SHOCK, 0.4);
            // It bursts through: from beside the mouth, fire pouring out of it down the hall, Claire and Noah thrown back.
            else if (c < POV) shot = shot(x.add(-3.5, 1.7, 0.5), x.add(0.8, 1.1, 5.5), c, SHOCK, POV, 0.15);
            // Then everyone's own eyes, as it comes at them.
            else return null;
            return clear(shot, c);
        }

        /**
         * A street camera kept out of the dust: wherever the visible edge would reach it (or come within a few blocks of
         * it), it's drawn back ahead of the edge, along the way the blast is going, still looking where it was. The hall is
         * underground, out of it.
         */
        private Vec3[] clear(Vec3[] shot, float c) {
            if (c < DETONATE || shot[0].y < CityGrid.STREET_Y - 2) return shot;
            double want = edge(c) + CLEAR, at = far(shot[0]);
            if (at >= want) return shot;
            Vec3 out = new Vec3(shot[0].x - IntroBlast.CENTER.x, 0, shot[0].z - IntroBlast.CENTER.z).normalize();
            return new Vec3[] {shot[0].add(out.scale(want - at)), shot[1]};
        }

        /** How far ahead of the visible edge a street camera stays: clear of the furthest billow by four blocks or more. */
        public static final float CLEAR = 6;

        /** A held shot that eases a little closer over its length. */
        private static Vec3[] shot(Vec3 cam, Vec3 look, float c, float from, float to, double push) {
            float k = ease(span(c, from, to));
            return new Vec3[] {lerp(cam, look, (float) (push * 0.12 * k)), look};
        }

        // What's said -----------------------------------------------------------------------------

        /** Who says what at {@code c}, as {the speaker's role, the line's lang key}, or null. Little is said. */
        public String[] line(float c) {
            if (c >= 14 && c < 70) return new String[] {"CLAIRE", "prologue.heroesevolved.finale_peter"};
            if (c >= 862 && c < 960) return new String[] {"CLAIRE", "prologue.heroesevolved.finale_noo"};
            return null;
        }

        public List<Integer> encode() {
            List<Integer> out = new ArrayList<>(List.of(start));
            out.addAll(tenths(entry, exit, window, windowOut));
            return out;
        }

        public static Finale decode(List<Integer> ints, int at) {
            if (ints.size() < at + 13 || ints.get(at) < 0) return NONE;
            return new Finale(ints.get(at), point(ints, at + 1), point(ints, at + 4), point(ints, at + 7), point(ints, at + 10));
        }
    }

    /** Where Peter stands beside Ted once the fight is over (the rescue starts from here). */
    public static Vec3 peterAfterFight() { return SkyFight.LANDING; }
}
