package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The frozen moment the way back lands in ({@code docs/volume-one/way-back-plan.md}, "The moment, beat by beat"): its beats and
 * its places, shared by the server ({@link WayBackPast}, which moves the earlier visit and sends the stab) and the
 * client (the held film's tick, the blur near your own past self), so what is drawn and what is placed agree.
 * <p>
 * Every time is in ticks since the party arrived ({@code m}). The party lands at a corner east of the avenue and walks
 * up to watch; their earlier visit (the awakening vision's first act) appears up the avenue where that vision arrived,
 * walks up the road's edge round the breach to Sylar and closes round his sword hand; at the touch it is gone, thrown
 * back to Ted's side. Then the frame lurches and the film runs on from the awakening's still to just past the thrust:
 * Peter run through, Claire screaming.
 */
public final class WayBackMoment {
    private WayBackMoment() {}

    /** The party looks round the held frame; then their earlier visit appears up the avenue. */
    public static final int APPEAR = 60;
    /** How long the earlier visit takes to walk up to Sylar (a careful walk through a stopped world). */
    public static final int WALK = 150;
    /** Each one after the first sets off a few ticks behind the one before. */
    public static final int STAGGER = 5;
    /** At his elbow, their hands close round his sword hand; at the touch they are gone. */
    public static final int REACH = APPEAR + WALK, TOUCH = REACH + 24;
    /** The frame lurches and the film runs on: the sword goes in anyway. */
    public static final int LURCH = TOUCH + 56;
    /** The film tick held after the stab: Peter run through, Claire screaming in Noah's arms (THRUST is 852). */
    public static final float STAB_HELD = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.TAKEN;
    /** When the film has run to {@link #STAB_HELD} and holds again. */
    public static final int STABBED = LURCH + Math.round(STAB_HELD - VisionGeometry.STILL);

    /** The film tick drawn {@code m} ticks after arrival: the awakening's still, then run on through the thrust. */
    public static float filmTick(float m) {
        if (m < LURCH) return VisionGeometry.STILL;
        return Math.min(STAB_HELD, VisionGeometry.STILL + (m - LURCH));
    }

    // ------------------------------------------------------------------
    // The party
    // ------------------------------------------------------------------

    /**
     * Where the party lands: on the street a block east of the avenue, at the corner south of the City Market, with the
     * breach, the hall through it and the held blast in view up the cross street and nobody's earlier self in the way
     * (they come up the avenue). Chosen in play, December 2026.
     */
    public static final Vec3 LANDING = new Vec3(36.5, CityGrid.STREET_Y, 74.1);
    /** How far apart the party stands: five side by side, then the next line a step behind. */
    private static final double[] ACROSS = {0, -1.3, 1.3, -2.6, 2.6};

    /**
     * Where the {@code i}th of the party lands: round {@link #LANDING}, the first on it, side by side across the way they
     * face (toward Sylar), so nobody lands in front of anyone else.
     */
    public static Vec3 landing(int i) {
        Vec3 ahead = VisionGeometry.sylar().subtract(LANDING).multiply(1, 0, 1).normalize(), side = new Vec3(-ahead.z, 0, ahead.x);
        return LANDING.add(side.scale(ACROSS[i % ACROSS.length])).add(ahead.scale(-(i / ACROSS.length % 3) * 1.4));
    }

    // ------------------------------------------------------------------
    // The frozen dust
    // ------------------------------------------------------------------

    /**
     * How far the frozen blast's dust reaches from ground zero at {@code m}, with the grip's {@code creep}: the film's
     * visible edge ({@link LastDayFinale.Finale#edge}, where its billows stand), brought nearer by every slip. The
     * drawing holds the blast there ({@code IntroScene.t}) and the server burns anyone past it ({@link WayBackDust}).
     */
    public static double dustEdge(float m, double creep) {
        return VisionGeometry.finale().edge(filmTick(m)) + creep;
    }

    /** How deep in the dust {@code at} is at {@code m} (negative outside it), in blocks across the ground. */
    public static double dustDepth(Vec3 at, float m, double creep) {
        return dustEdge(m, creep) - com.jayptucker.heroesevolved.time.intro.IntroBlast.distance(at.x, at.z);
    }

    // ------------------------------------------------------------------
    // The earlier visit
    // ------------------------------------------------------------------

    /** Where the {@code i}th of {@code n} in the earlier visit appears: in a line across the avenue, where the awakening arrived. */
    public static Vec3 visitFrom(int i, int n) {
        Vec3 arrival = VisionGeometry.swordArrival();
        return new Vec3(arrival.x + (i - (n - 1) / 2.0) * 1.3, CityGrid.STREET_Y, arrival.z);
    }

    /** Where the {@code i}th stands at his elbow, reaching: the awakening's grab ring ({@link VisionGeometry#GRAB_RING}). */
    public static Vec3 ring(int i) {
        double[] r = VisionGeometry.GRAB_RING[i % VisionGeometry.GRAB_RING.length];
        Vec3 sylar = VisionGeometry.sylar();
        return new Vec3(sylar.x + r[0], CityGrid.STREET_Y, sylar.z + r[1]);
    }

    /**
     * The turn at the breach: up the road beside it, wide of the mouth (it is under two blocks across) and of Peter, on
     * the side of Sylar they will stand.
     */
    static Vec3 aside(int i) {
        Vec3 sylar = VisionGeometry.sylar(), entry = VisionGeometry.finale().entry();
        double[] r = VisionGeometry.GRAB_RING[i % VisionGeometry.GRAB_RING.length];
        return new Vec3(r[0] > 0 ? sylar.x + 3.0 : sylar.x - 3.2, CityGrid.STREET_Y, entry.z + 1.0);
    }

    /** When the {@code i}th sets off. */
    static int setsOff(int i) { return APPEAR + 10 + Math.min(i, 6) * STAGGER; }

    /** How far along their walk the {@code i}th is at {@code m}, 0 to 1, easing into it and to a stop at his elbow. */
    public static float walked(int i, float m) {
        float k = Mth.clamp((m - setsOff(i)) / (REACH - 4 - setsOff(i)), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Where the {@code i}th of {@code n} in the earlier visit stands at {@code m} (feet). */
    public static Vec3 visitAt(int i, int n, float m) {
        Vec3 from = visitFrom(i, n), turn = aside(i), to = ring(i);
        double first = from.distanceTo(turn), whole = first + turn.distanceTo(to);
        double along = walked(i, m) * whole;
        if (along <= first) return from.lerp(turn, first < 1e-6 ? 1 : along / first);
        return turn.lerp(to, (along - first) / Math.max(1e-6, whole - first));
    }

    /** Whether the earlier visit is in the frame at {@code m}: from its appearing to the touch that throws it back. */
    public static boolean visiting(float m) { return m >= APPEAR && m < TOUCH; }

    // ------------------------------------------------------------------
    // Your past self
    // ------------------------------------------------------------------

    /** How far from your own past self the world starts to swim, and how much at most: a faint echo of the awakening's. */
    public static final double ECHO_FROM = 8;
    public static final float ECHO = 0.35F;

    /** How much the world swims at {@code distance} blocks from your own past self. */
    public static float echo(double distance) {
        return (float) Math.clamp((ECHO_FROM - distance) / (ECHO_FROM - 1.5), 0, 1) * ECHO;
    }

    /** The beat at {@code m}, for the console. */
    public static String beat(int m) {
        if (m < APPEAR) return "arrived in the held frame";
        if (m < REACH) return "the earlier visit walking up";
        if (m < TOUCH) return "the earlier visit reaching for the sword";
        if (m < LURCH) return "the earlier visit thrown back";
        if (m < STABBED) return "the stab";
        return "held after the stab";
    }

    /** The next beat's tick after {@code m} (for the console's Next beat), or -1 after the last. */
    public static int next(int m) {
        for (int at : new int[] {APPEAR, REACH, TOUCH, LURCH, STABBED}) if (m < at) return at;
        return -1;
    }

    /** The hall's mouth ({@link LastDayFinale.Finale#exit()}) and the street's, as the film has them. */
    static Vec3 hallMouth() { return LastDayFinale.mouth(VisionGeometry.finale().exit()); }
    static Vec3 streetMouth() { return LastDayFinale.mouth(VisionGeometry.finale().entry()); }
}
