package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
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
        /** What he tells them from over the stone, a line at a time in the box. */
        public static final String[] LINES = {
                "I'm going to get this debris off him!",
                "Once I do, jump through the portal I open, and bring him with you, if you want to live!"};
        /*
         * One thing at a time, each given its own time. The user (December 2026) found this beat "too fast paced" and
         * "broken": he crossed 130 blocks from Ted in 2.2 seconds, the box opened before he got there, the second line shut
         * as its last letter was typed, and the stone came up, he landed and the breach opened all while the box still
         * held the player's view. Now he comes in over four seconds and settles over the stone; he talks, each line left up
         * long enough to read once it's typed; he turns to the stone only once the box has shut, grips it, it strains and
         * comes up slowly; then he throws it, lands and opens the way.
         */
        /** He comes down the avenue from Ted and eases to a stop over the stone; a moment later he turns to them and talks. */
        public static final int FLY = 80, TALK = FLY + 12;
        /** How long each line stays up: as long as it takes to type, then time to read it (clicking on moves on sooner). */
        public static final int FIRST = DialogueTiming.ticks(LINES[0]) + 30, SECOND = DialogueTiming.ticks(LINES[1]) + 50;
        /**
         * The box shuts by itself. If everyone he spoke to has read on sooner, the server moves the clock on to here
         * ({@code LastDayBreach.tick}): he's hanging still over the stone, so the jump can't be seen, and nobody waits on
         * him in silence.
         */
        public static final int TALKED = TALK + FIRST + SECOND;
        /**
         * He looks down from them to the stone (BEAT) and winds up (WIND); his grip takes it (LIFT, when it leaves the
         * world and Guynorman is free); it strains in its bed (STRAIN) and comes up slowly (RISEN), hangs a moment, and is
         * thrown aside (THROW); he glides down to stand guard (LAND).
         */
        public static final int BEAT = 8, WIND = 12, LIFT = TALKED + BEAT + WIND, STRAIN = 12, RISEN = LIFT + 36,
                THROW = RISEN + 8, LAND = THROW + 36;
        /** A breath on the ground ("Pick him up!"), then the breach tears open from his palm, and is open. */
        public static final int OPEN_FROM = LAND + 24, OPEN = OPEN_FROM + 36;
        /** His face in the box: the client's stand-in for the Peter it draws ({@code DialogueScreen.STAND_INS}). */
        public static final int PORTRAIT = -101;
        /** Whose eyes he meets while he talks: set by each client to its own camera (null on the server). */
        public static Vec3 listener;
        public static final Rescue NONE = new Rescue(-1, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO);

        public boolean on() { return start >= 0; }

        /** The same rescue on a clock that began at {@code start} (moved on when everyone has read on early). */
        public Rescue startingAt(int start) { return new Rescue(start, from, slab, entry, exit); }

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
            if (u < THROW + 8) return over.add(0, Math.sin((u - FLY) * 0.2) * 0.1, 0);
            if (u < LAND) return lerp(over, guard(), ease(span(u, THROW + 8, LAND)));
            return guard();
        }

        public Pose peterPose(float t) {
            float u = t - start;
            if (u < FLY - 4) return Pose.FLY;
            if (u < LIFT - WIND) return Pose.HOVER;
            if (u < LIFT) return Pose.WIND;
            if (u < THROW) return Pose.GRIP;
            if (u < THROW + 8) return Pose.THROW;
            if (u < LAND - 4) return Pose.FLY;
            if (u < OPEN_FROM) return Pose.IDLE;
            if (u < OPEN + 6) return Pose.AIM;
            return Pose.IDLE;
        }

        /**
         * What he looks at: down at Guynorman as he arrives, at them while he talks, back down at the stone as the box
         * shuts, then the breach he opens, then up the avenue at the light.
         */
        public Vec3 peterLook(float t) {
            float u = t - start;
            if (u >= TALK - 4 && u < TALKED && listener != null) return listener;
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
            if (u < LIFT + STRAIN) {
                // Gripped, it strains in its bed before it gives: a shudder that grows.
                double s = 0.07 * span(u, LIFT, LIFT + STRAIN);
                return cell.add(Math.sin(u * 2.3 + i * 1.9) * s, Math.abs(Math.sin(u * 1.7 + i)) * s, Math.cos(u * 2.9 + i * 2.6) * s);
            }
            Vec3 up = cell.add(0, 2.2 + i * 0.35, 0);
            // It comes up slowly, and hangs a moment in his grip before he throws it.
            if (u < THROW) return lerp(cell, up, ease(span(u, LIFT + STRAIN, RISEN))).add(0, Math.sin(span(u, RISEN, THROW) * Math.PI) * 0.06, 0);
            float k = span(u, THROW, THROW + 18);
            Vec3 land = cell.add(-6 - i * 1.3, -0.3, (i - 1.5) * 1.6);
            Vec3 at = lerp(up, land, k);
            return at.add(0, Math.sin(k * Math.PI) * 2.5, 0);
        }

        /** How far stone {@code i} has turned at {@code t}, in radians: still while it strains, turning as it rises and flies. */
        public float stoneTurn(float t, int i) { return Math.max(0, t - start - LIFT - STRAIN) * (0.05F + 0.03F * i); }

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
     * breach and Noah holds her back; Ted, on his knees at ground zero, swells with light until it whites everything out,
     * and goes off; from high over the city the blast pours out through the streets; Peter, on one knee in the street,
     * holds the blast back with both hands while time crawls round him; the front takes people in the street; back in the
     * hall everyone watches through the breach, slowed with it; Peter gets up and tries for the breach, and Sylar steps
     * out of nowhere and runs him through with Hiro Nakamura's sword and lifts him on it; time comes back, and the blast bursts through the closing breach into the hall. The last of it is
     * seen through everyone's own eyes: it comes down the hall at them, throws them back into the walls, and they go
     * under. Then nothing, until the pods open 103 years later.
     *
     * @param start the light tick it began, or -1
     * @param entry the street mouth's feet
     * @param exit  the hall mouth's feet
     * @param takers who took Peter, in a world where the way back did ({@link #taken})
     * @param stolen whether Sylar took Claire out of this night, in a world where he did ({@link #claireShown})
     */
    public record Finale(int start, Vec3 entry, Vec3 exit, List<java.util.UUID> takers, boolean stolen) {
        public Finale(int start, Vec3 entry, Vec3 exit) { this(start, entry, exit, List.of(), false); }
        public Finale(int start, Vec3 entry, Vec3 exit, List<java.util.UUID> takers) { this(start, entry, exit, takers, false); }

        /** The whole of it, about a minute. */
        public static final int LENGTH = 1120;
        /**
         * Claire running at it; Ted on his knees, his light swelling until it whites everything out (TED); he goes off
         * (DETONATE); the city from high above as the blast pours out over it (ABOVE); Peter holds it; time slows round him
         * (SLOWED, Space-Time's cue).
         */
        public static final int CLAIRE_RUNS = 6, TED = 60, DETONATE = 180, ABOVE = 186, HOLD = 260, SLOWED = 300;
        /**
         * Ted's last six seconds, in ticks from {@link #TED} (his pose, {@code ActorMotion}'s SURGE, the camera and the art
         * all read these): on his knees, shaking; forced up onto his feet (RISE to TALL), open and arched, staggering;
         * folding down round the light (FOLD to CROUCHED); thrown open as he goes (OPEN, four ticks before he does).
         */
        public static final int TED_RISE = 20, TED_TALL = 36, TED_FOLD = 84, TED_CROUCHED = 100, TED_OPEN = DETONATE - TED - 4;
        /**
         * The cuts inside his shot, each under a white surge of his light: from high overhead, turning, to TED_CLOSE; close
         * on his head with the heat streaming past, to TED_LOW; low overhead as he folds, to the flash.
         */
        public static final int TED_CLOSE = TED + 44, TED_LOW = TED + 80;
        /** How long a surge's white takes to build before its cut, and to clear after it. */
        public static final float SURGE_IN = 3, SURGE_OUT = 7;
        /**
         * The front takes the runner, then the two by the curb; then back in the hall, everyone watching through the breach
         * in slowed time (HALL to HALL_END). Shortened when Ted's shot and the city from above came in, so everything from
         * {@link #RISES} on keeps its place in the song.
         */
        public static final int RUNNER = 350, PAIR = 410, HALL = 470, HALL_END = 600;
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
        public static final Finale NONE = new Finale(-1, Vec3.ZERO, Vec3.ZERO);

        /**
         * A world where the way back took Peter home remembers the Last Day so (the butterfly effect, PeterData.taken), and
         * its film shows it to anyone who plays it after: at TAKEN, the moment the way back holds
         * (WayBackMoment.STAB_HELD), Sylar folds away in violet and the ones who took Peter ({@link #takers}, their own
         * skins) stand round him, hands on him; at GONE they and he are gone in a flash, and the dust finds nobody there.
         * 1.2 s: at 0.7 s (photographed December 19, 2026) they were gone before a shot could find them. GONE stays inside
         * the close shot on Peter, which ends at 900.
         */
        public static final int TAKEN = 864, GONE = TAKEN + 24;
        /** At most this many of the ones who took him stand round him. */
        public static final int TAKERS = 5;

        /** Whether this film is the one where strangers take Peter. */
        public boolean taken() { return !takers.isEmpty(); }

        /**
         * Where the {@code i}th of the ones who took him stands at {@link #TAKEN}: round where Sylar ran him through, on the
         * side away from the close shot's camera (east of him), the first where Sylar stood behind him.
         */
        public Vec3 taker(int i) {
            Vec3 at = peter(TAKEN);
            double[][] round = {{0, -0.95}, {-0.95, 0}, {-0.72, -0.7}, {-0.7, 0.62}, {0.62, -0.78}};
            double[] o = round[Math.floorMod(i, round.length)];
            return at.add(o[0], 0, o[1]);
        }

        public boolean on() { return start >= 0; }

        /** Ticks into it at light tick {@code t}. */
        public float c(float t) { return t - start; }

        public boolean playing(float t) { return start >= 0 && t >= start && t - start < LENGTH; }

        /** Where Peter kneels: just north of the street mouth, facing up the avenue. */
        public Vec3 kneel() { return entry.add(0, 0, -2.2); }

        /** The runner, on the avenue up toward the plaza, and the two holding each other by the curb a little nearer. */
        public static final Vec3 RUNNER_AT = new Vec3(2.5, CityGrid.STREET_Y + 1, 19.5), PAIR_AT = new Vec3(7.2, CityGrid.STREET_Y + 1, 27.5),
                PAIR_B = PAIR_AT.add(-0.7, 0, 0.6);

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
         * Peter. Each shot's people are reached a little way into it and gone (BURN blocks past them) before it ends, and it
         * is held a few blocks short of Peter until time comes back. Never backward.
         */
        public float edge(float c) {
            if (c < DETONATE) return -1;
            float runner0 = (float) far(RUNNER_AT), runnerAt = (float) far(runner(RUNNER)), runnerGone = (float) far(runner(PAIR));
            float pairA = (float) far(PAIR_AT), pairB = (float) far(PAIR_B);
            float held = (float) far(kneel()) - HELD_SHORT;
            float hold = runner0 - 22, atRunner = Math.max(hold, runnerAt - 3);
            float byPair = Math.max(atRunner, Math.max(runnerGone + BURN + 1.5F, Math.min(pairA, pairB) - 2.5F));
            float pastPair = Math.max(byPair, Math.max(pairA, pairB) + BURN + 1.5F);
            float held0 = Math.max(pastPair, held - 1.5F), held1 = Math.max(held0, held);
            if (c < HOLD) {
                // He goes off at the blast's own speed (its fireball bursting out, then the front racing over the city), and
                // it slows as it nears where Peter takes hold of it: still running when the shot from above cuts to him.
                float k = rush(c - DETONATE) / rush(HOLD - DETONATE);
                return Mth.lerp(k, LEAD, hold);
            }
            if (c < RUNNER) return Mth.lerp(span(c, HOLD, RUNNER), hold, atRunner);
            if (c < PAIR) return Mth.lerp(span(c, RUNNER, PAIR), atRunner, byPair);
            if (c < HALL) return Mth.lerp(span(c, PAIR, HALL), byPair, pastPair);
            if (c < RISES) return Mth.lerp(span(c, HALL, RISES), pastPair, held0);
            if (c < RESUMES) return Mth.lerp(span(c, RISES, RESUMES), held0, held1);
            // Time comes back: the front goes on at its full speed, over him and the breach and on.
            return held1 + IntroBlast.SPEED * 1.6F * (c - RESUMES);
        }

        /** How far the blast has rushed out {@code u} ticks after the flash, easing off over about {@link #RUSH} blocks. */
        private static float rush(float u) { return 1 - (float) Math.exp(-IntroBlast.front(u) / RUSH); }

        /** Blocks over which the blast's rush eases off before Peter takes hold of it. */
        static final float RUSH = 70;

        /** The blast's radius at {@code c} (what the 3D blast is drawn at): {@link #LEAD} behind its visible edge. */
        public float front(float c) {
            float edge = edge(c);
            return edge < 0 ? -1 : Math.max(0, edge - LEAD);
        }

        /** How many blocks the front takes to pass through someone in slowed time (they're gone once it has). */
        public static final float BURN = 3.5F;

        /** The blast's own clock at {@code c}: the tick at which its front is {@link #front} (for the 3D blast's drawing). */
        public float blastTime(float c) { return blastTime(c, 0); }

        /** As {@link #blastTime(float)}, with the front {@code ahead} blocks further on (the way back's slipping grip). */
        public float blastTime(float c, float ahead) {
            float want = front(c);
            if (want < 0) return Float.NEGATIVE_INFINITY;
            want += ahead;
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
            // Taken, nobody lifts him: he stands run through until they take him (GONE).
            if (c < LIFTS || taken()) return stabbed;
            // About where the sword holds him up (the client fits him to the blade where Sylar's hand really is).
            Vec3 lifted = sylarAt().add(0, 1.05, 0).add(0, 0, 1.15);
            return lerp(stabbed, lifted, ease(span(c, LIFTS, LIFTS + LIFT_TICKS)));
        }

        public Pose peterPose(float c) {
            if (c < HOLD) return Pose.KNEEL;
            if (c < RISES) return Pose.HOLD_BACK;
            if (c < STAGGER) return Pose.STAND_UP;
            if (c < THRUST) return Pose.STAGGER;
            if (c < LIFTS || taken()) return Pose.IMPALED;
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
            // Taken, he has already gone through time: he learned how from the holder's later self (WayBackButterfly).
            if (taken() && c >= TAKEN) return null;
            if (c >= RESUMES && past(sylarAt(), c) >= 0) return null;
            return sylarAt();
        }

        /** Whether Peter is still to be seen: until the blast's edge reaches him once time is back. */
        public boolean peterShown(float c) {
            if (taken()) return c < GONE;
            return c < RESUMES || past(peter(c), c) < 0;
        }

        /** Whether the ones who took him are to be seen at {@code c}: from {@link #TAKEN} until {@link #GONE}. */
        public boolean takersShown(float c) { return taken() && c >= TAKEN && c < GONE; }

        /**
         * A world where Sylar took Claire out of this night (the way back's theft, ClaireStory.stolen) remembers it so,
         * and its film shows it to anyone who plays it after: at {@link #TAKEN}, the moment the way back holds, he stands
         * at her shoulder with his hand on it ({@link #thief}); at {@link #GONE} they are both gone in a fold,
         * and Noah's arms hold nobody.
         */
        public boolean claireShown(float c) { return !stolen || c < GONE; }

        /** Whether Sylar is to be seen with his hand on her at {@code c} (a world where he took her). */
        public boolean thiefShown(float c) { return stolen && c >= TAKEN && c < GONE; }

        /** How far to her left Sylar stands, and how far ahead of her: his right palm, held out level, lands on her shoulder. */
        public static final double THIEF_SIDE = 1.15, THIEF_AHEAD = 0.3;

        /**
         * Where Sylar stands with his hand on her shoulder: at her left, a little ahead of her, side-on to her, so his
         * right palm lands on her left shoulder clear of her arms, which reach for the breach in front of her (a hand
         * put on her from in front went through them). The way back's theft (time/wayback/TheftGeometry) puts him here too.
         */
        public Vec3 thief() {
            Vec3 c = claire(TAKEN), f = exit.subtract(c).multiply(1, 0, 1).normalize();
            return c.add(f.z * THIEF_SIDE, 0, -f.x * THIEF_SIDE).add(f.scale(THIEF_AHEAD));
        }

        /** What he looks at there, a head high: straight across her, square to the way she faces. */
        public Vec3 thiefLook() {
            Vec3 c = claire(TAKEN), f = exit.subtract(c).multiply(1, 0, 1).normalize();
            return thief().add(-f.z * 3, 1.45, f.x * 3);
        }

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
            Vec3[] shot;
            if (c < TED) shot = shot(x.add(5.5, 2.6, -5.5), x.add(0.5, 1.4, 2), c, 0, TED, 0.6);
            // Ted's last six seconds at ground zero, three shots cut under his surges (tedShot): overhead, close on his
            // head, low overhead as he folds; the fireball takes the lens and the cut to the sky is under the flash.
            else if (c < ABOVE) return tedShot(c);
            // From high over the city: the fireball rising at ground zero and the blast pouring out through the streets.
            else if (c < HOLD) return aerial(c);
            else if (c < HOLD + 45) shot = shot(p.add(3.2, 0.7, 3.4), p.add(0, 1.6, -7), c, HOLD, HOLD + 45, 0.8);
            else if (c < RUNNER) shot = shot(p.add(-1.6, 1.5, -4.6), p.add(0, 1.3, 0), c, HOLD + 45, RUNNER, 0.4);
            else if (c < PAIR) shot = shot(runner(c).add(-4.5, 1.6, 8.5), runner(c).add(0, 1.2, 0), c, RUNNER, PAIR, 0.5);
            else if (c < HALL) shot = shot(PAIR_AT.add(4.5, 1.4, 8), PAIR_AT.add(-0.4, 1.1, 0.3), c, PAIR, HALL, 0.5);
            // Back in the hall, through the eyes of someone at the back of it: everyone watching through the breach, Claire
            // in Noah's arms, Peter holding the light back beyond it, all of it slowed. A slow walk in down the aisle.
            else if (c < HALL_END) shot = shot(hallEye(), mouth(x).add(0, -0.25, 0), c, HALL, HALL_END, HALL_PUSH);
            else if (c < APPEARS) shot = shot(p.add(4.6, 1.2, 1.4), p.add(0, 1.2, -0.8), c, HALL_END, APPEARS, 0.5);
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

        /**
         * The eye of the hall shot: at the back of the aisle, behind every row of watchers (they stand five to nine and a
         * half blocks down the hall, either side; {@code LastDayBreach.watching}), at a standing eye's height.
         */
        public Vec3 hallEye() { return exit.add(0.4, 1.62, 12.5); }

        /** How far the hall shot walks in toward the breach over its length: a share of the way, times 0.12 ({@link #shot}). */
        static final double HALL_PUSH = 2.0;

        /**
         * Where the hall's own slowed time is centred and how far it reaches: the whole hall from the mouth back past the
         * last watcher, so Claire, Noah, the watchers and Odessa's people along the walls all crawl with the street.
         */
        public Vec3 hallSlowCenter() { return exit.add(0, 1, 8); }
        public static final float HALL_SLOW_REACH = 16;

        /** How far ahead of the visible edge a street camera stays: clear of the furthest billow by four blocks or more. */
        public static final float CLEAR = 6;

        /**
         * Ted's shot, three cuts under his light's surges: from high straight overhead, turning slowly and sinking, as he
         * is forced up off his knees in a ring of burning road; close on his head from his side, the heat streaming past
         * it; then low overhead again, turning faster, as he folds round the light and is thrown open.
         */
        static Vec3[] tedShot(float c) {
            Vec3 ted = IntroBlast.CENTER;
            if (c < TED_CLOSE) {
                float k = ease(span(c, TED, TED_CLOSE));
                return overhead(ted, Mth.lerp(k, 15, 10.5F), 25 + 55 * k);
            }
            if (c < TED_LOW) {
                float k = ease(span(c, TED_CLOSE, TED_LOW));
                Vec3 cam = lerp(ted.add(2.4, 1.75, 1.3), ted.add(1.75, 1.7, 0.95), k);
                return new Vec3[] {cam, ted.add(0, tedChest(c) + 0.38, 0)};
            }
            float k = ease(span(c, TED_LOW, DETONATE));
            return overhead(ted, Mth.lerp(k, 7.5F, 5), 150 + 110 * k);
        }

        /** Straight down from {@code high} over {@code at}, its top edge turned {@code turn} degrees. */
        private static Vec3[] overhead(Vec3 at, float high, float turn) {
            float a = turn * Mth.DEG_TO_RAD;
            return new Vec3[] {at.add(0, high, 0), at.add(Mth.sin(a) * 0.35, 0, Mth.cos(a) * 0.35)};
        }

        /** How far up Ted's chest is over the road at {@code c}: on his knees, up on his feet, folded down, thrown open. */
        public static float tedChest(float c) {
            float u = c - TED;
            float up = ease(span(u, TED_RISE, TED_TALL)), down = ease(span(u, TED_FOLD, TED_CROUCHED)), open = ease(span(u, TED_OPEN, TED_OPEN + 3));
            return 0.85F + 0.45F * up - 0.45F * down + 0.15F * open;
        }

        /** How white a surge of Ted's light has the screen at {@code c} (0 to 1): the cuts inside his shot hide under them. */
        public static float surge(float c) {
            float most = 0;
            for (int cut : new int[] {TED_CLOSE, TED_LOW}) {
                float k = c < cut ? 1 - (cut - c) / SURGE_IN : 1 - (c - cut) / SURGE_OUT;
                most = Math.max(most, Mth.clamp(k, 0, 1));
            }
            return most;
        }

        /**
         * The shot from above: nearly straight down from high over ground zero, a little south of it, turning slowly as
         * it sinks. Far over the towers (Odessa's tallest stand well over a hundred blocks) and the fireball's crown, so
         * the whole spread of the blast through the streets is in the frame.
         */
        public static Vec3[] aerial(float c) { return aerial(c, AERIAL_HIGH); }

        /**
         * The shot from above at {@code high} blocks over the street (each client keeps it inside its own render distance,
         * or the ground under it isn't drawn). Over the city south of ground zero, looking down and north at the fireball:
         * the players stand in the stasis hall at the south end, so only the city within their view distance of it is
         * on their clients (about 30 blocks south of ground zero, at 12 chunks). The dust ring rolls out over those streets
         * toward the lens; what lies beyond, round Ted, is lost in the blast's haze.
         */
        public static Vec3[] aerial(float c, float high) {
            float k = ease(span(c, ABOVE, HOLD));
            Vec3 cam = lerp(new Vec3(-4, CityGrid.STREET_Y + high, 26), new Vec3(12, CityGrid.STREET_Y + high * 0.92, 16), k);
            return new Vec3[] {cam, new Vec3(IntroBlast.CENTER.x, CityGrid.STREET_Y, IntroBlast.CENTER.z + 34)};
        }

        /** How high over the street the shot from above is, at most. */
        public static final float AERIAL_HIGH = 260;

        /** Whether the camera is in the shot from above at {@code c} (the city's haze is thinned for it). */
        public static boolean overhead(float c) { return c >= ABOVE && c < HOLD; }

        /** A held shot that eases a little closer over its length. */
        private static Vec3[] shot(Vec3 cam, Vec3 look, float c, float from, float to, double push) {
            float k = ease(span(c, from, to));
            return new Vec3[] {lerp(cam, look, (float) (push * 0.12 * k)), look};
        }

        // What's said -----------------------------------------------------------------------------

        /** Who says what at {@code c}, as {the speaker's role, the line's lang key}, or null. Little is said. */
        public String[] line(float c) {
            if (c >= 14 && c < TED) return new String[] {"CLAIRE", "prologue.heroesevolved.finale_peter"};
            if (c >= 862 && c < 960) return new String[] {"CLAIRE", "prologue.heroesevolved.finale_noo"};
            return null;
        }

        public List<Integer> encode() {
            List<Integer> out = new ArrayList<>(List.of(start));
            out.addAll(tenths(entry, exit));
            return out;
        }

        public static Finale decode(List<Integer> ints, int at) {
            if (ints.size() < at + 7 || ints.get(at) < 0) return NONE;
            return new Finale(ints.get(at), point(ints, at + 1), point(ints, at + 4));
        }

        /**
         * Who took Peter, after {@link #encode}: a count, then each UUID as four ints. Only the prologue's own cues carry it
         * (the film's cue, the light's), where the film comes last; the vision's and the way back's never do.
         */
        public List<Integer> encodeTakers() {
            List<Integer> out = new ArrayList<>(List.of(takers.size()));
            for (java.util.UUID id : takers) {
                long m = id.getMostSignificantBits(), l = id.getLeastSignificantBits();
                out.addAll(List.of((int) (m >>> 32), (int) m, (int) (l >>> 32), (int) l));
            }
            // Then whether Sylar took Claire (a world where he did).
            out.add(stolen ? 1 : 0);
            return out;
        }

        /** As {@link #decode}, with the takers {@link #encodeTakers} put after it (none if they aren't there). */
        public static Finale decodeTaken(List<Integer> ints, int at) {
            Finale f = decode(ints, at);
            int n = at + 7;
            if (!f.on() || ints.size() <= n) return f;
            int count = Math.clamp(ints.get(n), 0, TAKERS);
            List<java.util.UUID> takers = new ArrayList<>();
            for (int i = 0; i < count && ints.size() >= n + 5 + i * 4; i++) {
                int b = n + 1 + i * 4;
                takers.add(new java.util.UUID((long) ints.get(b) << 32 | ints.get(b + 1) & 0xFFFFFFFFL,
                        (long) ints.get(b + 2) << 32 | ints.get(b + 3) & 0xFFFFFFFFL));
            }
            int flag = n + 1 + takers.size() * 4;
            return new Finale(f.start, f.entry, f.exit, List.copyOf(takers), ints.size() > flag && ints.get(flag) == 1);
        }
    }

    /**
     * Who the film shows taking Peter: in a world where the way back took him home (PeterData.taken), the first
     * {@link Finale#TAKERS} of the ones who did; otherwise nobody, and the dust takes him.
     */
    public static List<java.util.UUID> takers(@org.jetbrains.annotations.Nullable net.minecraft.server.MinecraftServer server) {
        if (!com.jayptucker.heroesevolved.story.companion.PeterData.taken(server)) return List.of();
        List<java.util.UUID> all = com.jayptucker.heroesevolved.story.companion.PeterData.get(server).savers();
        return List.copyOf(all.subList(0, Math.min(all.size(), Finale.TAKERS)));
    }

    /** Whether the film shows Sylar taking Claire: in a world where the way back's theft happened (ClaireStory.stolen). */
    public static boolean stolen(@org.jetbrains.annotations.Nullable net.minecraft.server.MinecraftServer server) {
        return com.jayptucker.heroesevolved.story.claire.ClaireStory.stolen(server);
    }

    /** Where Peter stands beside Ted once the fight is over (the rescue starts from here). */
    public static Vec3 peterAfterFight() { return SkyFight.LANDING; }

    /**
     * The Space-Time vision's first act (TimeIntroService): the film's own places as the Last Day would have them,
     * Guynorman's slab two steps south of the market's door, the hall's mouth in the safe house under Primatech. Never
     * started: it is only ever drawn held still, at {@link #VISION_STILL}.
     */
    public static Finale visionFinale() {
        Vec3 pinned = new Vec3(9.5, CityGrid.STREET_Y + 1, Math.floor(com.jayptucker.heroesevolved.time.intro.city.Market.front().z) + 2.5);
        return new Finale(0, LastDayBreach.entry(pinned), LastDayBreach.exit(PrologueService.LastDayData.origin()));
    }

    /**
     * The vision's frozen moment, in the film's ticks: Sylar just out of nowhere behind Peter, his sword drawn back for
     * the thrust, his smoke still unrolling round him, Peter a stumble from the breach, the blast held three blocks off.
     */
    public static final float VISION_STILL = 840;
}
