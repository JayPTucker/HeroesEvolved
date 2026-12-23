package com.jayptucker.heroesevolved.endportal;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Dragged into the End (the user, December 22, 2026; docs/end-portal.md, "What takes you through"): the beats, paths and
 * places the server ({@link Plunge}), the film ({@code client/hole/PlungeFilm}) and the drawing
 * ({@code client/effects/setpiece/PlungeArt}) share. Four parts: something under the portal takes hold of everyone in the
 * room and hauls them in; they fall through space together; a breach tears open under them and spits them out over the
 * island, one after another; and the Dragon lands before them and speaks ({@code endgame/Greeting}).
 */
public final class PlungeGeometry {
    private PlungeGeometry() {}

    // ------------------------------------------------------------------ the pull (ticks since the portal opened)

    /** Everyone this near the portal's middle, across and up or down, is in it. */
    public static final double REACH = 16, HIGH = 9;
    /** What has hold of them rises out of the portal: loose arms of it, and one for each of them, which has them by here. */
    public static final int LOOSE = 5, HELD = 22;
    /** The first is taken off their feet; the next {@link #SWEEP_GAP} later, all of them begun within {@link #SWEEP_SPREAD}. */
    public static final int SWEEP_FROM = 48, SWEEP_GAP = 7, SWEEP_SPREAD = 42, SWEEP_TICKS = 20;
    /** While they fight it: a tug this often, this hard (blocks a tick), never nearer the frame than this. */
    public static final int JOLT_EVERY = 9;
    public static final double JOLT = .3, JOLT_NEAREST = 4.4;

    /** When the {@code slot}th of {@code count} leaves the ground. */
    public static int swept(int slot, int count) {
        float gap = count <= 1 ? 0 : Math.min(SWEEP_GAP, SWEEP_SPREAD / (float) (count - 1));
        return SWEEP_FROM + Math.round(slot * gap);
    }
    /** When they are gone through it. */
    public static int taken(int slot, int count) { return swept(slot, count) + SWEEP_TICKS; }
    /** The room is empty: the drawing dies down after this. */
    public static int pull(int count) { return taken(count - 1, count) + 14; }

    /** Where someone hauled from {@code from} is, {@code k} (0 to 1) of the way: up over the frame's edge, then down into it. */
    public static Vec3 hauled(Vec3 from, Vec3 heart, float k, int turn) {
        double e = k * k * (.35 + .65 * k), over = Math.sin(Math.PI * Math.min(1, Math.pow(k, 1.15)));
        Vec3 flat = heart.subtract(from).multiply(1, 0, 1), side = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-flat.z, 0, flat.x).normalize();
        return from.lerp(heart.add(0, -1.1, 0), e).add(side.scale(turn * .9 * over * (1 - k))).add(0, 1.9 * over, 0);
    }

    // ------------------------------------------------------------------ the fall through space (this client's own ticks)

    /** Out of the black; they look back up at what they fell through; they turn over; it all goes by. */
    public static final int FADE = 10, TURN = 34, TURNED = 66;
    /** Space tears ahead of them, stands open, has them, and there is nothing but its light. */
    public static final int TEAR = 112, OPEN = 122, PULL = 140, LIGHT = 172, LENGTH = 180;
    /** The way they fall, and the turn they fall it at (degrees): down and away. */
    public static final float FALL_YAW = 24, FALL_PITCH = 52;
    public static final Vec3 WAY = Vec3.directionFromRotation(FALL_PITCH, FALL_YAW);
    /** Across the way they fall: to their right, and up as they look along it. */
    public static final Vec3 RIGHT = WAY.cross(new Vec3(0, 1, 0)).normalize(), UP = RIGHT.cross(WAY).normalize();
    /** Sneak held this long skips it. */
    public static final int SKIP_HOLD = 20;

    /** How far behind them the portal they fell through is. */
    public static double mouth(float t) { return 1.6 + .1 * t + .035 * t * t; }
    /** How far ahead the breach is: it comes up slowly, then all at once. */
    public static double breach(float t) {
        float k = Mth.clamp((t - TEAR) / (LIGHT - TEAR), 0, 1);
        return Mth.lerp(k * k * (3 - 2 * k) * .35 + .65 * k * k * k, 118, 2);
    }
    /** How far the breach has torn open, 0 to 1. */
    public static float torn(float t) { return smooth(TEAR, OPEN + 6, t); }
    /** Half how wide and tall it stands. */
    public static final double WIDE = 17, TALL = 21;
    /** How fast they fall (blocks a tick, as it looks by what goes past). */
    public static float speed(float t) { return .8F + 1.6F * smooth(0, 60, t) + 2.4F * smooth(PULL - 6, LIGHT, t); }
    /** How far they have fallen: {@link #speed}, summed. */
    public static double fallen(float t) {
        double sum = 0;
        for (int i = 0; i < t; i++) sum += speed(i) * Math.min(1, t - i);
        return sum;
    }
    /** Where they look: {yaw, pitch, roll} in degrees. */
    public static float[] look(float t) {
        float over = smooth(TURN, TURNED, t), pull = smooth(PULL, LIGHT, t), loose = 1 - .75F * pull;
        // On their back, looking up at the way they came; then over and round, head first.
        float yaw = Mth.lerp(over, FALL_YAW + 180, FALL_YAW + 360) + loose * (5 * Mth.sin(t * .043F) + 3 * Mth.sin(t * .09F + 1));
        float pitch = Mth.lerp(over, -FALL_PITCH + 5, FALL_PITCH - 3) - 26 * Mth.sin(over * Mth.PI) + loose * 4 * Mth.sin(t * .057F + 2);
        float roll = Mth.lerp(over, 20 - t * .5F, 9 * Mth.sin(t * .036F)) + 38 * Mth.sin(over * Mth.PI) - 55 * pull * pull;
        return new float[]{yaw, pitch, roll};
    }
    /** Degrees from the top of what they see to the bottom. */
    public static float lens(float t) { return 74 + 6 * smooth(0, 60, t) + 16 * smooth(PULL, LIGHT, t); }

    /** Where the {@code i}th friend falls beside whoever is looking (blocks right, up and ahead of them), tumbling. */
    public static Vec3 friend(int i, float t) {
        float a = i * 2.39996F + .5F, side = (i & 1) == 0 ? 1 : -1;
        double out = 2.7 + .75 * (i % 4), ahead = 4.2 + 2.1 * (i % 3) + 1.1 * Mth.sin(t * .021F + i * 2);
        double x = side * out + .5 * Mth.sin(t * .031F + i), y = 1.25 * Mth.sin(a) + .55 * Mth.sin(t * .027F + i * 1.7F);
        // They fall by from above as they turn over: first behind the way they look, then beside.
        return RIGHT.scale(x).add(UP.scale(y - .4)).add(WAY.scale(ahead));
    }

    // ------------------------------------------------------------------ spat out over the island (server ticks)

    /** The breach over the island: how high over where they land, and how far back from it. */
    public static final double BREACH_UP = 9.5, BREACH_BACK = 7.5;
    public static final float BREACH_WIDE = 2.3F, BREACH_TALL = 3.1F;
    /** It tears open; the first is thrown out; the next {@link #OUT_GAP} after, all of them begun within {@link #OUT_SPREAD}. */
    public static final int BREACH_OPEN = 12, OUT_FROM = 24, OUT_GAP = 8, OUT_SPREAD = 44;
    /** Each is put in its mouth this long before they are seen, falls this long, and is down on a knee until all stand. */
    public static final int OUT_READY = 6, FLIGHT = 17, KNELT = 40;

    public static int out(int slot, int count) {
        float gap = count <= 1 ? 0 : Math.min(OUT_GAP, OUT_SPREAD / (float) (count - 1));
        return OUT_FROM + Math.round(slot * gap);
    }
    public static int arrive(int count) { return out(count - 1, count) + FLIGHT + KNELT; }
    /** The breach closes once the last is out. */
    public static int shuts(int count) { return out(count - 1, count) + 14; }

    /** How far to the side the {@code slot}th of {@code count} comes down (blocks): a line, never on one another. */
    public static double aside(int slot, int count) {
        double gap = Math.min(2.2, 12D / Math.max(1, count - 1));
        // From the middle out, one side then the other.
        int step = (slot + 1) / 2;
        return (slot % 2 == 0 ? 1 : -1) * step * gap - ((count & 1) == 0 && count > 1 ? -gap / 2 : 0);
    }
    /** Where they come down, and where they are held until then: on the line across {@code in} through {@code at}. */
    public static Vec3 lands(Vec3 at, Vec3 in, int slot, int count) { return at.add(across(in).scale(aside(slot, count))); }
    /** The way someone looking along {@code way} is turned (degrees). (A dragon's own yaw is the other way round.) */
    public static float faces(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }
    public static Vec3 across(Vec3 in) { return new Vec3(-in.z, 0, in.x); }
    public static Vec3 breachAt(Vec3 at, Vec3 in) { return at.add(in.scale(-BREACH_BACK)).add(0, BREACH_UP, 0); }
    /** The way it faces: over their heads, tipped down at the ground they fall to. */
    public static Vec3 breachFaces(Vec3 in) { return in.scale(.86).add(0, -.5, 0).normalize(); }
    /** Where in the breach the {@code slot}th waits to be thrown out: their feet, so that their middle is in its middle. */
    public static Vec3 waits(Vec3 at, Vec3 in, int slot, int count) { return breachAt(at, in).add(across(in).scale(aside(slot, count) * .1)).add(0, -.9, 0); }
    /** Where someone thrown out from {@code mouth} is, {@code k} (0 to 1) of the way to {@code land}: out hard, then dropping. */
    public static Vec3 flies(Vec3 mouth, Vec3 land, float k) {
        double along = 1 - Math.pow(1 - k, 1.25), down = k * k * (.8 + .2 * k) - .22 * Math.sin(Math.PI * Math.min(1, k * 1.6)) * (1 - k);
        return new Vec3(Mth.lerp(along, mouth.x, land.x), Mth.lerp(down, mouth.y, land.y), Mth.lerp(along, mouth.z, land.z));
    }

    // ------------------------------------------------------------------ the Dragon (server ticks since they are all down)

    /** The titles first ({@link ChapterGeometry}), and they get to their feet; it is seen coming. */
    public static final int COMES = 250, RISE = COMES - 14;
    /** It comes in over the middle and lands; its title hangs before it; its head comes down to them; and its first word. */
    public static final int LANDS = COMES + 58, BOWED = LANDS + 132, SPEAKS = BOWED + 6;
    /** From its last word: it rears and roars, leaves the ground, and the fight is on. */
    public static final int REARS = 6, ROARS = 16, LEAVES = 56, FIGHTS = 94;
    /** How far before them it lands. */
    public static final double BEFORE = 17;
    /** Where it comes from: out past the middle, high. */
    private static final double FROM = 104, FROM_UP = 52;

    public static Vec3 stands(Vec3 at, Vec3 in) { return at.add(in.scale(BEFORE)); }
    /** Where it is, {@code t} ticks in, on its way to {@code stand} on the ground: down in a long swoop, low over the island, then reared back onto its wings. */
    public static Vec3 comes(Vec3 stand, Vec3 in, float t) {
        double k = Mth.clamp((t - COMES) / (LANDS - COMES), 0, 1), e = 1 - Math.pow(1 - k, 1.55), u = 1 - e;
        Vec3 a = stand.add(in.scale(FROM - BEFORE)).add(0, FROM_UP, 0), b = stand.add(in.scale(46)).add(0, 6, 0), c = stand.add(in.scale(12)).add(0, 11, 0);
        return a.scale(u * u * u).add(b.scale(3 * u * u * e)).add(c.scale(3 * u * e * e)).add(stand.scale(e * e * e));
    }
    /** Up off the ground again, {@code t} ticks after it leaves: over the middle by the end. */
    public static Vec3 leaves(Vec3 stand, Vec3 in, float t) {
        double k = Mth.clamp(t / (FIGHTS - LEAVES), 0, 1), e = k * k * (3 - 2 * k);
        return stand.add(in.scale(16 * e)).add(0, 27 * (k * .35 + .65 * e), 0);
    }

    // ------------------------------------------------------------------ where on the island

    /**
     * The ways out from the island's middle (degrees) they may come down, between the towers and clear of the altars and the
     * refuges, and how far out: the breach is then still inside the ring of towers.
     */
    public static final int[] WAYS = {54, 126, 234, 306};
    public static final double OUT = 33;

    public static float smooth(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
