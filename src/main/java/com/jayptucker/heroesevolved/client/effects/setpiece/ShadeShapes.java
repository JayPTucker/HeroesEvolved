package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.shade.Shadows;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * What everything Shade draws on the ground is made of: flat shapes laid on whatever is there. The rules (docs/shade.md): ink
 * is the shadow, its edge as soft as a real one's; midnight blue is the half light round it, and wherever it is deep enough to
 * go into; moonlight is a thin line inside the side that faces the light, when it is up to something; flat where it lies, and
 * a body ({@link ShadeFlesh}) where it stands; hands and people, never blobs.
 *
 * <p>A shape is a list of polygons in (u, v), {@code {u, v, u, v, ...}}, which may overlap: {@link #rows} joins them, so a
 * see-through shadow never darkens twice where an arm crosses a body. {@link #ink} lays it on anything a {@link Lay}
 * describes: the ground ({@link Ground}), a wall, a sheet that is peeling up ({@link #sheet}). It goes by way of a small
 * picture ({@link ShadeFilm}). {@link #fill} is for what is not a shadow: an eye, a mark, rust.
 */
final class ShadeShapes {
    static final float[] INK = {.012F, .014F, .034F}, DEEP = rgb(0x1D2C70), MOON = rgb(0xF4EBCF);
    /** The world's own: an ordinary shadow. */
    static final float[] PLAIN = {.012F, .026F, .05F};
    static final double TAU = Math.PI * 2;

    /** Where (u, v) of a shape is in the world. */
    interface Lay { void at(double u, double v, double[] out); }
    /** Something that changes over a shape. */
    interface Field { double at(double u, double v); }

    private ShadeShapes() {}

    static double smooth(double a, double b, double x) { double k = Math.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    /** Up between a and b, down between c and d. */
    static double bump(double t, double a, double b, double c, double d) { return smooth(a, b, t) * (1 - smooth(c, d, t)); }
    static double mixN(double a, double b, double k) { return a + (b - a) * k; }
    static double easeOut(double k) { k = Math.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }

    // ---- Rows

    /** A shape: its polygons, whatever is cut out of them, and the box it fits in. As rows only once it is asked for ({@link #cut}). */
    static final class Rows {
        final List<double[]> polys, dark;
        /** How far apart it is worth bending it over the ground. */
        final double step;
        private final int most;
        double u0 = 1e9, u1 = -1e9, v0 = 1e9, v1 = -1e9;
        /** Which kept shape this is, or null. */
        Object key;
        /** Six numbers a row: v0, v1, then the span at v0 and the span at v1. */
        double[] r;
        int n;
        Rows(List<double[]> polys, List<double[]> dark, double step, int most) {
            this.polys = polys; this.dark = dark; this.step = step; this.most = most;
            for (double[] q : polys) for (int i = 0; i < q.length; i += 2) { u0 = Math.min(u0, q[i]); u1 = Math.max(u1, q[i]); v0 = Math.min(v0, q[i + 1]); v1 = Math.max(v1, q[i + 1]); }
        }
        boolean empty() { return u1 <= u0 || v1 <= v0; }
        Rows cut() { if (r == null) { r = new double[6 * 64]; cutUp(this, step, most); } return this; }
        void add(double v0, double v1, double a0, double a1, double b0, double b1) {
            if ((n + 1) * 6 > r.length) r = Arrays.copyOf(r, r.length * 2);
            int i = n++ * 6;
            r[i] = v0; r[i + 1] = v1; r[i + 2] = a0; r[i + 3] = a1; r[i + 4] = b0; r[i + 5] = b1;
        }
    }
    /** Spans across one line of a shape. Two of them, kept, so that a frame's thousands of lines make no garbage. */
    static final class Spans {
        double[] s = new double[64];
        private double[] x = new double[32];
        int n;
        void add(double a, double b) { if (n * 2 + 2 > s.length) s = Arrays.copyOf(s, s.length * 2); s[n * 2] = a; s[n++ * 2 + 1] = b; }
        /** Sorted and joined. */
        void join() {
            for (int i = 1; i < n; i++) {
                double a = s[i * 2], b = s[i * 2 + 1];
                int j = i - 1;
                while (j >= 0 && s[j * 2] > a) { s[j * 2 + 2] = s[j * 2]; s[j * 2 + 3] = s[j * 2 + 1]; j--; }
                s[j * 2 + 2] = a; s[j * 2 + 3] = b;
            }
            int m = 0;
            for (int i = 0; i < n; i++) {
                double a = s[i * 2], b = s[i * 2 + 1];
                if (m > 0 && a <= s[m * 2 - 1] + .001) s[m * 2 - 1] = Math.max(s[m * 2 - 1], b);
                else { s[m * 2] = a; s[m++ * 2 + 1] = b; }
            }
            n = m;
        }
        void across(List<double[]> polys, double v) {
            n = 0;
            for (double[] q : polys) {
                int k = 0;
                for (int i = 0, l = q.length; i < l; i += 2) {
                    int j = i + 2 == l ? 0 : i + 2;
                    if (q[i + 1] <= v != q[j + 1] <= v) {
                        if (k == x.length) x = Arrays.copyOf(x, k * 2);
                        double at = q[i] + (q[j] - q[i]) * (v - q[i + 1]) / (q[j + 1] - q[i + 1]);
                        int m = k++;
                        while (m > 0 && x[m - 1] > at) { x[m] = x[m - 1]; m--; }
                        x[m] = at;
                    }
                }
                for (int i = 0; i + 1 < k; i += 2) add(x[i], x[i + 1]);
            }
            join();
        }
        /** Takes the spans of {@code o} out of these. */
        void less(Spans o) {
            if (o.n == 0 || n == 0) return;
            double[] was = Arrays.copyOf(s, n * 2);
            n = 0;
            for (int i = 0; i < was.length; i += 2) {
                double a = was[i], b = was[i + 1];
                for (int j = 0; j < o.n && a < b; j++) {
                    double x = o.s[j * 2], y = o.s[j * 2 + 1];
                    if (y <= a || x >= b) continue;
                    if (x - a > .0005) add(a, x);
                    a = y;
                }
                if (b - a > .0005) add(a, b);
            }
        }
        boolean fits(Spans o) {
            if (n != o.n) return false;
            for (int i = 0; i < n; i++) if (Math.max(s[i * 2], o.s[i * 2]) >= Math.min(s[i * 2 + 1], o.s[i * 2 + 1])) return false;
            return true;
        }
    }
    private static final Spans A = new Spans(), B = new Spans(), C = new Spans();

    static Rows rows(List<double[]> polys, double step, int most) { return new Rows(polys, null, step, most); }
    static Rows rows(List<double[]> polys, double step) { return new Rows(polys, null, step, 110); }
    /** {@code polys} with {@code dark} cut out of them. */
    static Rows less(List<double[]> polys, List<double[]> dark, double step, int most) { return new Rows(polys, dark, step, most); }

    /**
     * Cuts a shape into rows: at every corner and wherever two edges cross, so an edge
     * is as straight as it was given: even cuts made stairs of every slope, and combs of a shadow's fingers. {@code step} only
     * says how tall a row may be, for the ground it bends over.
     */
    private static void cutUp(Rows out, double step, int most) {
        List<double[]> polys = out.polys, dark = out.dark;
        int e = edges(dark, edges(polys, 0));
        double lo = out.v0, hi = out.v1;
        if (hi <= lo) return;
        cuts = 0;
        cut(lo); cut(hi);
        boolean exact = e <= 260;
        for (int i = 0; i < e; i++) { double v = E[i * 5 + 1]; if (v > lo && v < hi) cut(v); }
        if (exact) for (int i = 0; i < e; i++) for (int j = i + 1; j < e; j++) {
            int a = i * 5, b = j * 5;
            if (E[a + 4] == E[b + 4]) continue;
            double v0 = Math.max(E[a + 1], E[b + 1]), v1 = Math.min(E[a + 3], E[b + 3]);
            if (v1 <= v0) continue;
            double d0 = at(a, v0) - at(b, v0), d1 = at(a, v1) - at(b, v1);
            if (d0 * d1 < 0) cut(v0 + (v1 - v0) * d0 / (d0 - d1));
        }
        Arrays.sort(V, 0, cuts);
        double tall = Math.max(step * 2, (hi - lo) / Math.max(4, most - Math.min(most, cuts)));
        double from = lo;
        for (int i = 1; i < cuts; i++) {
            double to = V[i];
            if (to - from < .003 && i < cuts - 1) continue;
            int n = Math.max(1, (int) Math.ceil((to - from) / tall));
            for (int k = 0; k < n; k++) row(out, polys, dark, from + (to - from) * k / n, from + (to - from) * (k + 1) / n, exact);
            from = to;
        }
    }
    /** Every edge that is not level, lower end first: {@code u, v, u, v} and whose it is. And the heights to cut at. */
    private static double[] E = new double[640], V = new double[256];
    private static int cuts;
    private static int edges(List<double[]> polys, int n) {
        if (polys == null) return n;
        for (double[] q : polys) {
            for (int i = 0, l = q.length; i < l; i += 2) {
                int j = i + 2 == l ? 0 : i + 2;
                if (Math.abs(q[i + 1] - q[j + 1]) < 1e-6) continue;
                int a = q[i + 1] < q[j + 1] ? i : j, b = a == i ? j : i, o = n++ * 5;
                if (o + 5 > E.length) E = Arrays.copyOf(E, E.length * 2);
                E[o] = q[a]; E[o + 1] = q[a + 1]; E[o + 2] = q[b]; E[o + 3] = q[b + 1]; E[o + 4] = System.identityHashCode(q);
            }
        }
        return n;
    }
    private static double at(int o, double v) { return E[o] + (E[o + 2] - E[o]) * (v - E[o + 1]) / (E[o + 3] - E[o + 1]); }
    private static void cut(double v) { if (cuts == V.length) V = Arrays.copyOf(V, cuts * 2); V[cuts++] = v; }
    private static void row(Rows out, List<double[]> polys, List<double[]> dark, double v0, double v1, boolean exact) {
        double e = (v1 - v0) * .004;
        line(polys, dark, v0 + e, A); line(polys, dark, v1 - e, B);
        if (exact ? A.n == B.n : A.fits(B)) for (int j = 0; j < A.n; j++) out.add(v0, v1, A.s[j * 2], A.s[j * 2 + 1], B.s[j * 2], B.s[j * 2 + 1]);
        else { line(polys, dark, (v0 + v1) / 2, A); for (int j = 0; j < A.n; j++) out.add(v0, v1, A.s[j * 2], A.s[j * 2 + 1], A.s[j * 2], A.s[j * 2 + 1]); }
    }
    private static void line(List<double[]> polys, List<double[]> dark, double v, Spans into) {
        into.across(polys, v);
        if (dark != null) { C.across(dark, v); into.less(C); }
    }

    static double[] hull(double[] p, int points) {
        Integer[] by = new Integer[points];
        for (int i = 0; i < points; i++) by[i] = i;
        Arrays.sort(by, Comparator.<Integer>comparingDouble(i -> p[i * 2]).thenComparingDouble(i -> p[i * 2 + 1]));
        double[] h = new double[points * 4 + 4];
        int n = 0;
        for (int i : by) { while (n > 1 && turn(h, n, p[i * 2], p[i * 2 + 1]) <= 1e-9) n--; h[n * 2] = p[i * 2]; h[n++ * 2 + 1] = p[i * 2 + 1]; }
        int low = n + 1;
        for (int k = points - 2; k >= 0; k--) { int i = by[k]; while (n >= low && turn(h, n, p[i * 2], p[i * 2 + 1]) <= 1e-9) n--; h[n * 2] = p[i * 2]; h[n++ * 2 + 1] = p[i * 2 + 1]; }
        return Arrays.copyOf(h, Math.max(1, n - 1) * 2);
    }
    static double[] hull(double... p) { return hull(p, p.length / 2); }
    private static double turn(double[] h, int n, double x, double y) {
        double ox = h[n * 2 - 4], oy = h[n * 2 - 3], ax = h[n * 2 - 2], ay = h[n * 2 - 1];
        return (ax - ox) * (y - oy) - (ay - oy) * (x - ox);
    }

    // ---- Filling

    private static final double[][] Q = {new double[3], new double[3], new double[3], new double[3]};

    /** Lays the rows down in one colour, or between two where {@code deep} says so. {@code wide}: cut across, for a map that bends sideways. */
    static void fill(Canvas c, Rows rows, Lay map, float[] col, float[] into, Field deep, Field alpha, double a, double du, double dv, double wide) {
        if (a <= .003) return;
        double[] r = rows.cut().r;
        float[] tint = new float[4], al = new float[4];
        for (int i = 0; i < rows.n; i++) {
            int o = i * 6;
            // Rows with different ends leave cracks as fine as a hair between them, where the moonlight under the ink shows: they overlap.
            double v0 = r[o], v1 = r[o + 1] + (a > .97 ? .006 : 0), a0 = r[o + 2], a1 = r[o + 3], b0 = r[o + 4], b1 = r[o + 5];
            int n = Math.clamp((int) Math.ceil(Math.max(a1 - a0, b1 - b0) / wide), 1, 64);
            for (int j = 0; j < n; j++) {
                double k0 = j / (double) n, k1 = (j + 1) / (double) n;
                for (int m = 0; m < 4; m++) {
                    double k = m == 0 || m == 3 ? k0 : k1, u = m < 2 ? mixN(a0, a1, k) : mixN(b0, b1, k), v = m < 2 ? v0 : v1;
                    map.at(u + du, v + dv, Q[m]);
                    tint[m] = deep == null ? 0 : (float) Math.clamp(deep.at(u, v), 0, 1);
                    al[m] = (float) (alpha == null ? a : a * alpha.at(u, v));
                }
                if (al[0] + al[1] + al[2] + al[3] <= .004) continue;
                corner(c, 0, col, into, tint, al); corner(c, 1, col, into, tint, al); corner(c, 2, col, into, tint, al);
                corner(c, 0, col, into, tint, al); corner(c, 2, col, into, tint, al); corner(c, 3, col, into, tint, al);
            }
        }
    }
    private static void corner(Canvas c, int m, float[] col, float[] into, float[] tint, float[] al) {
        double[] p = Q[m];
        float k = tint[m];
        if (into == null || k <= 0) c.v(p[0], p[1], p[2], col[0], col[1], col[2], al[m]);
        else c.v(p[0], p[1], p[2], Mth.lerp(k, col[0], into[0]), Mth.lerp(k, col[1], into[1]), Mth.lerp(k, col[2], into[2]), al[m]);
    }
    static void fill(Canvas c, Rows rows, Lay map, float[] col, double a) { fill(c, rows, map, col, null, null, null, a, 0, 0, 9); }

    /** How one piece of ink is laid: see {@link #ink}. All sizes are in the shape's own blocks. */
    static final class Ink {
        /** How much of it there is; how much moonlight is on its edge, and how wide that is; which way the light is, in (u, v); how much light it takes. */
        double a = 1, rim = .68, w = .07, du = .8, dv = -.6, body = .88;
        /** How far apart it is cut to bend over whatever it lies on, sideways and along (0: as the shape says); the dark it leaves in the air round it, standing; the finest a texel may be; how blue its edge is. */
        double wide = .3, tall, halo, fine = .012, blue = .55;
        int most = ShadeFilm.EACH, look;
        /** How blue it is inside, 0 to 1; how much of it there is; where the moonlight may be. */
        Field deep = (u, v) -> .1, alpha, rimAt, lit;
        /** How wide its edge is, by v. */
        DoubleUnaryOperator soft = v -> .03;
        float[] ink = INK;
        Ink a(double v) { a = v; return this; }
        Ink rim(double v) { rim = v * .8; return this; }
        Ink rimAt(Field f) { rimAt = f; return this; }
        /** Light lying on it, 0 to 1: for what is no shadow on the ground but the hide of something. */
        Ink lit(Field f) { lit = f; return this; }
        Ink w(double v) { w = v; return this; }
        Ink light(double u, double v) { du = u; dv = v; return this; }
        Ink body(double v) { body = v; return this; }
        Ink wide(double v) { wide = v; return this; }
        Ink tall(double v) { tall = v; return this; }
        Ink deep(Field f) { deep = f; return this; }
        Ink deep(double v) { deep = (x, y) -> v; return this; }
        Ink alpha(Field f) { alpha = f; return this; }
        Ink soft(double v) { soft = x -> v; return this; }
        Ink soft(DoubleUnaryOperator f) { soft = f; return this; }
        Ink halo(double v) { halo = v; return this; }
        Ink fine(double v) { fine = v; return this; }
        Ink blue(double v) { blue = v; return this; }
        Ink ink(float[] v) { ink = v; return this; }
        /** Large and looked at closely: more texels. */
        Ink most(int v) { most = v; return this; }
        /** The shape has a key and always looks like this ({@code look}: which way of looking, not 0), so it is painted once. */
        Ink kept(int look) { this.look = look; return this; }

        /** The shadow of a body, falling: sharp at the feet, softer the further out. */
        static Ink fallen() { return new Ink().soft(softer(.02, .06, .2)).rim(.3).w(.06).light(.75, -.65).fine(.016).deep((u, v) -> .1 + .4 * smooth(.4, 3, v)); }
        /** A place in the ground deep enough to go into, {@code r} across: black, and blue a long way down in the middle. */
        static Ink depth(double r) { return new Ink().soft(.2 * Math.min(1.4, r)).rim(.3).w(.12).light(.7, .6).fine(.018).deep((u, v) -> 1.15 - 1.5 * Math.hypot(u, v) / r); }
    }
    /** How wide the edge of a shadow is {@code v} blocks out from the feet that throw it. */
    static DoubleUnaryOperator softer(double near, double per, double most) { return v -> Math.min(most, near + per * Math.max(0, v)); }

    /**
     * A flat piece of Shade's own shadow: more light gone than any shadow should take, and its edge as soft as the light makes
     * it. Its moonlight, where it has any, is a thin line inside the side that faces the light, never an outline round it.
     */
    static void ink(Canvas c, Rows rows, Lay map, Ink o) {
        if (o.tall == 0) o.tall = Math.max(.04, rows.step);
        ShadeFilm.lay(c, rows, map, o);
    }

    // ---- The ground

    /** Heights of the ground by half block, kept for a few ticks: a shadow asks for hundreds of them a frame. */
    private static final Long2DoubleOpenHashMap HEIGHTS = new Long2DoubleOpenHashMap();
    private static long heightsAt = -1000;
    private static Level heightsOf;
    static double height(Level level, double x, double y, double z) {
        long now = level.getGameTime();
        if (heightsOf != level || now - heightsAt > 8 || now < heightsAt) { HEIGHTS.clear(); heightsAt = now; heightsOf = level; }
        long key = BlockPos.asLong(Mth.floor(x * 2), Mth.floor(y * 2 + .02), Mth.floor(z * 2));
        double known = HEIGHTS.getOrDefault(key, Double.POSITIVE_INFINITY);
        if (known != Double.POSITIVE_INFINITY) return known;
        double g = Shadows.ground(level, (Mth.floor(x * 2) + .5) / 2, y, (Mth.floor(z * 2) + .5) / 2, 1.05, 2.2);
        HEIGHTS.put(key, g);
        return g;
    }
    /** How far off the ground a drawing at this distance has to lie not to flicker. */
    private static double lift(Canvas c, double x, double y, double z) { double d = Math.abs(x - c.cx) + Math.abs(y - c.cy) + Math.abs(z - c.cz); return .014 + d * .0016; }

    /** Plain ground: u and v are along two level ways from a point, and each corner lies on whatever ground is there. */
    static Lay ground(Canvas c, Vec3 at, Vec3 across, Vec3 along) {
        return (u, v, out) -> {
            double x = at.x + across.x * u + along.x * v, z = at.z + across.z * u + along.z * v, g = c.level == null ? at.y : height(c.level, x, at.y + .05, z);
            out[0] = x; out[1] = (Double.isNaN(g) ? at.y : g) + lift(c, x, at.y, z); out[2] = z;
        };
    }
    static Lay ground(Canvas c, Vec3 at) { return ground(c, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1)); }

    /**
     * The surface a shadow falls on: out from {@code foot} along {@code along}, over the ground, up the wall it meets and on
     * over the top of it, as the light would lay it. {@code slope}: how steeply the light comes down (height over distance).
     */
    static final class Fallen implements Lay {
        private static final double STEP = .25, WIDE = .4;
        private final Canvas c;
        final Vec3 foot, along, across;
        private final double slope, most;
        private final java.util.Map<Integer, double[]> columns = new java.util.HashMap<>();
        Fallen(Canvas c, Vec3 foot, Vec3 along, double slope) { this(c, foot, along, slope, 17); }
        /** {@code most}: no part of it lies further out than this. */
        Fallen(Canvas c, Vec3 foot, Vec3 along, double slope, double most) { this.c = c; this.most = most; this.foot = foot; this.along = along; across = new Vec3(-along.z, 0, along.x); this.slope = Math.max(.05, slope); }

        /** Pieces of this column, five numbers each: from v, to v, distance out, height, and whether it climbs (1) or lies (0). */
        private double[] column(int i) {
            double[] out = new double[5 * 12];
            int n = 0;
            double u = i * WIDE, y = 0, from = 0, d = 0;
            double x0 = foot.x + across.x * u, z0 = foot.z + across.z * u;
            double lay = 0;
            for (; d < most && n < 11; d += STEP) {
                double x = x0 + along.x * (d + STEP * .5), z = z0 + along.z * (d + STEP * .5), g = height(c.level, x, foot.y + y + .05, z);
                if (Double.isNaN(g)) {
                    BlockPos at = BlockPos.containing(x, foot.y + y + .5, z);
                    if (c.level.getBlockState(at).getCollisionShape(c.level, at).isEmpty()) break;
                    // A wall: up it, as far as there is any shadow left.
                    double v = d + y / slope;
                    n = put(out, n, lay, v, from, y, 0);
                    n = put(out, n, v, v + 24 / slope, d, y, 1);
                    return Arrays.copyOf(out, n * 5);
                }
                double h = g - foot.y;
                if (Math.abs(h - y) > .04) {
                    double v = d + y / slope;
                    n = put(out, n, lay, v, from, y, 0);
                    if (h > y) { double top = d + h / slope; n = put(out, n, v, top, d, y, 1); lay = top; }
                    else lay = v;
                    from = d; y = h;
                }
            }
            n = put(out, n, lay, 99, from, y, 0);
            return Arrays.copyOf(out, n * 5);
        }
        private static int put(double[] o, int n, double a, double b, double d, double y, double up) { int i = n * 5; o[i] = a; o[i + 1] = b; o[i + 2] = d; o[i + 3] = y; o[i + 4] = up; return n + 1; }

        @Override public void at(double u, double v, double[] out) {
            double d = v, y = 0, off = 0;
            if (c.level != null && v > .1) {
                double[] col = columns.computeIfAbsent((int) Math.round(u / WIDE), this::column);
                for (int i = 0; i < col.length; i += 5) if (v < col[i + 1] || i + 5 >= col.length) {
                    if (col[i + 4] > 0) { d = col[i + 2]; y = col[i + 3] + Math.max(0, v - col[i]) * slope; off = 1; }
                    // On lower or higher ground the light has come down further, or not as far.
                    else { y = col[i + 3]; d = Math.max(col[i + 2], v - y / slope); }
                    break;
                }
            }
            double x = foot.x + across.x * u + along.x * d, z = foot.z + across.z * u + along.z * d, l = lift(c, x, foot.y + y, z);
            out[0] = x - along.x * l * off; out[1] = foot.y + y + (off > 0 ? 0 : l); out[2] = z - along.z * l * off;
        }
    }

    // ---- Flat things that get up

    /** A flat thing standing upright in the plane of {@code dir}: u along it, v up. */
    static Lay upright(Vec3 at, Vec3 dir, double k) {
        return (u, v, out) -> { out[0] = at.x + dir.x * u * k; out[1] = at.y + Math.max(.02, v * k); out[2] = at.z + dir.z * u * k; };
    }
    /** A flat thing anywhere: u along one way, v along another. */
    static Lay plane(Vec3 at, Vec3 u, Vec3 v) {
        return (a, b, out) -> { out[0] = at.x + u.x * a + v.x * b; out[1] = at.y + u.y * a + v.y * b; out[2] = at.z + u.z * a + v.z * b; };
    }
    interface Bend { double at(double s); }
    /**
     * A sheet lying on the ground at its foot and standing up from it: {@code dir} is the way it leans, {@code bend} its angle
     * to the ground that far along (0 lying, a half turn folded right over).
     */
    static Lay sheet(Vec3 at, Vec3 dir, Bend bend, double length, int n) {
        double[] h = new double[n + 1], y = new double[n + 1];
        for (int i = 0; i < n; i++) { double a = bend.at((i + .5) / n * length); h[i + 1] = h[i] + Math.cos(a) * length / n; y[i + 1] = y[i] + Math.sin(a) * length / n; }
        return (u, v, out) -> {
            double x = Math.clamp(v / length, 0, 1) * n, low = Math.min(0, v);
            int i = Math.min(n - 1, (int) x);
            double f = x - i, a = mixN(h[i], h[i + 1], f), b = mixN(y[i], y[i + 1], f);
            out[0] = at.x + dir.x * (a + low) - dir.z * u; out[1] = at.y + Math.max(.025, b); out[2] = at.z + dir.z * (a + low) + dir.x * u;
        };
    }

    // ---- Hands

    static double[] finger(double u, double v, double angle, double length, double w0, double w1) {
        double dx = Math.sin(angle), dy = Math.cos(angle), sx = dy, sy = -dx, mid = mixN(w0, w1, .35) * 1.02;
        double[] out = new double[18];
        int n = 0;
        n = point(out, n, u, v, dx, dy, sx, sy, 0, -w0); n = point(out, n, u, v, dx, dy, sx, sy, length * .45, -mid);
        for (int i = 0; i <= 4; i++) { double a = Math.PI * i / 4; n = point(out, n, u, v, dx, dy, sx, sy, length + Math.sin(a) * w1, -Math.cos(a) * w1); }
        n = point(out, n, u, v, dx, dy, sx, sy, length * .45, mid); point(out, n, u, v, dx, dy, sx, sy, 0, w0);
        return out;
    }
    private static int point(double[] o, int n, double u, double v, double dx, double dy, double sx, double sy, double on, double w) { o[n * 2] = u + dx * on + sx * w; o[n * 2 + 1] = v + dy * on + sy * w; return n + 1; }

    /** A finger with bones in it: three of them, each turned a little further than the last ({@code curl}), thicker at the joints and running out to a point. */
    private static double[] boned(double u, double v, double angle, double length, double w, double curl) {
        int n = 14;
        double[] out = new double[(n + 1) * 4];
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, a = angle + curl * (.75 * smooth(.34, .5, k) + .6 * smooth(.64, .8, k)), end = Math.max(0, (k - .8) / .2);
            double q = w * (1 - .3 * k) * (1 + .13 * bell(k, .42, .07) + .1 * bell(k, .72, .06) - .1 * bell(k, .22, .12)) * Math.sqrt(Math.max(0, 1 - Math.pow(end, 1.7)));
            int j = (2 * n + 1 - i) * 2;
            out[i * 2] = u - Math.cos(a) * q; out[i * 2 + 1] = v + Math.sin(a) * q; out[j] = u + Math.cos(a) * q; out[j + 1] = v - Math.sin(a) * q;
            u += Math.sin(a) * length / n; v += Math.cos(a) * length / n;
        }
        return out;
    }
    static double bell(double x, double at, double wide) { double k = (x - at) / wide; return Math.exp(-k * k); }
    /** An open hand, wrist at v = 0, fingers along v, about 1.2 long. {@code open}: how far the fingers spread; {@code length}: how long they are. */
    static List<double[]> hand(double open, double length, int side) {
        double f = .58 + .45 * length, curl = .16 + .12 * open;
        double[] palm = {-.092, -.04, -.1, .04, -.15, .12, -.2, .24, -.208, .38, -.2, .5, -.12, .545, 0, .555, .11, .535, .19, .47, .2, .34, .172, .18, .112, .05, .092, -.04};
        for (int i = 0; i < palm.length; i += 2) palm[i] *= side;
        List<double[]> out = new ArrayList<>();
        out.add(palm);
        out.add(boned(side * -.15, .45, side * (-.26 * open - .03), .43 * f, .056, side * curl)); out.add(boned(side * -.052, .49, side * -.085 * open, .53 * f, .058, side * curl * .5));
        out.add(boned(side * .055, .485, side * (.1 * open + .01), .49 * f, .056, side * -curl * .5)); out.add(boned(side * .15, .42, side * (.32 * open + .03), .37 * f, .049, side * -curl));
        out.add(boned(side * -.13, .16, side * (-.72 - .36 * open), .45 * f, .068, side * .42));
        return out;
    }
    /** What a hand is on the end of, back to v = {@code -wrist}: narrow at the wrist, fuller below it, and wide where it comes out of the ground. */
    private static double[] forearm(double wrist) {
        int n = 10;
        double[] out = new double[(n + 1) * 4];
        for (int i = 0; i <= n; i++) {
            double x = i / (double) n * wrist, root = smooth(.55, 1, i / (double) n), w = .093 + .035 * smooth(0, .5, x) + .03 * smooth(.45, 1.1, x) + .16 * root * root;
            int j = (2 * n + 1 - i) * 2;
            out[i * 2] = -w; out[i * 2 + 1] = .01 - x; out[j] = w; out[j + 1] = .01 - x;
        }
        return out;
    }
    static List<double[]> move(List<double[]> polys, double du, double dv, double k, double turn) {
        double cs = Math.cos(turn), sn = Math.sin(turn);
        List<double[]> out = new ArrayList<>(polys.size());
        for (double[] q : polys) {
            double[] p = new double[q.length];
            for (int i = 0; i < q.length; i += 2) { p[i] = (q[i] * cs + q[i + 1] * sn) * k + du; p[i + 1] = (-q[i] * sn + q[i + 1] * cs) * k + dv; }
            out.add(p);
        }
        return out;
    }
    static List<double[]> spin(List<double[]> polys, double ou, double ov, double a) {
        double cs = Math.cos(a), sn = Math.sin(a);
        List<double[]> out = new ArrayList<>(polys.size());
        for (double[] q : polys) {
            double[] p = new double[q.length];
            for (int i = 0; i < q.length; i += 2) { double x = q[i] - ou, y = q[i + 1] - ov; p[i] = ou + x * cs - y * sn; p[i + 1] = ov + x * sn + y * cs; }
            out.add(p);
        }
        return out;
    }
    private static final java.util.Map<Integer, Rows> HANDS = new java.util.HashMap<>();
    /** A hand's rows, kept: rounded, so that a hand opening uses a few dozen shapes and not one a frame. */
    static Rows handRows(double open, double length, int side, double wrist) {
        int o = (int) Math.round(Math.clamp(open, 0, 1.4) * 12), l = (int) Math.round(length * 12), w = (int) Math.round(wrist * 12);
        return HANDS.computeIfAbsent((o * 64 + l) * 128 + w * 2 + (side > 0 ? 1 : 0), k -> {
            List<double[]> p = hand(o / 12.0, l / 12.0, side);
            if (w > 0) p.add(forearm(w / 12.0));
            Rows rows = rows(p, .045);
            rows.key = k;
            return rows;
        });
    }

    /** What a {@link #riser} is like beyond where it is and how far up. */
    static final class Riser {
        double wrist = 1.1, stand = 1.5, open = -1, length = 1, a = 1, rim = 1, du = .9;
        int side = 1;
        Riser wrist(double v) { wrist = v; return this; }
        Riser open(double v) { open = v; return this; }
        Riser length(double v) { length = v; return this; }
        Riser a(double v) { a = v; return this; }
        Riser side(int v) { side = v; return this; }
        Riser stand(double v) { stand = v; return this; }
    }
    /**
     * A hand peeling up out of the ground at {@code at} and closing over what is along {@code dir}. {@code up}: 0 lying, away from
     * them, to 1 standing (lying toward them it came up right through them); {@code shut}: 0 open to 1 closed, its fingertips
     * pointing down again (between, they point at whoever is in front, and it looks like a crown); {@code size}: blocks a hand's length.
     */
    static void riser(Canvas c, Vec3 at, Vec3 dir, double up, double shut, double size, Riser o) {
        if (!c.soft() || up <= .01) return;
        double length = (o.wrist + 1.2) * size, k = smooth(0, 1, up);
        double lies = Math.PI - (Math.PI - o.stand) * k;
        // Two joints, the knuckles and halfway along the fingers, and both of them fold toward dir. Its root is under their feet: it goes out behind them, then up.
        Lay m = sheet(at.add(dir.scale(.4 * size)), dir, s -> { double x = s / size; return mixN(Math.PI, lies, smooth(-.1, .4, x)) - (smooth(o.wrist + .38, o.wrist + .6, x) * (.2 + 1.05 * shut) + smooth(o.wrist + .68, o.wrist + .86, x) * (.1 + 1.15 * shut)) * k; }, length, 48);
        // The arm, up along its bend; then a palm, and fingers that carry the bend on, each joint its own share.
        int n = 8;
        double[] p = new double[n * 3], r = new double[n], s = new double[n], q = new double[3], w = new double[3];
        for (int i = 0; i < n; i++) {
            double x = i / (n - 1.0);
            m.at(0, o.wrist * x * size, q);
            System.arraycopy(q, 0, p, i * 3, 3);
            r[i] = size * (.075 + .05 * Math.sin(Math.PI * Math.clamp(x * .85 + .25, 0, 1)) + .2 * Math.pow(1 - x, 5)); s[i] = mixN(.75, .16, smooth(0, .8, x));
        }
        m.at(0, (o.wrist + .05) * size, q); m.at(0, (o.wrist - .05) * size, w);
        double on = (q[0] - w[0]) * dir.x + (q[2] - w[2]) * dir.z, high = q[1] - w[1], far = Math.max(1e-6, Math.hypot(on, high));
        Vec3 way = new Vec3(dir.x * on / far, high / far, dir.z * on / far), face = new Vec3(dir.x * high / far, -on / far, dir.z * high / far);
        ShadeFlesh.Bones b = new ShadeFlesh.Bones().chain(0, 1, p, r, s);
        ShadeFlesh.grasp(b, new Vec3(p[n * 3 - 3], p[n * 3 - 2], p[n * 3 - 1]), new Vec3(-dir.z * o.side, 0, dir.x * o.side), way, face, size, o.open < 0 ? .85 - .2 * shut : o.open, (.3 + 2.2 * shut) * k, o.length);
        double a = o.a * smooth(0, .25, up);
        ShadeFlesh.seated(c, b, new Vec3(p[0], at.y, p[2]), .34 * size * k, a, 1);
        ShadeFlesh.dark(c, b, new ShadeFlesh.Look().a(a).ground(at.y).melt(.32 * size * Math.min(1, o.wrist)).rim(o.rim));
    }
    static void riser(Canvas c, Vec3 at, Vec3 dir, double up, double shut, double size) { riser(c, at, dir, up, shut, size, new Riser()); }

    /**
     * An arm of shadow reaching along the ground from one point to another, {@code k} of the way, with an open hand at its end:
     * this is what everyone sees coming. {@code w}: its width at the shoulder; {@code bow}: how far it swings out.
     */
    static void reach(Canvas c, Vec3 a, Vec3 b, double k, double size, double w, double bow, double open, double alpha) {
        if (!c.soft() || k <= .01 || alpha <= .01) return;
        double full = Math.hypot(b.x - a.x, b.z - a.z);
        if (full < .05) return;
        double length = Math.max(.25, full * k), hand = Math.min(size, length * .8), arm = Math.max(.05, length - hand);
        Vec3 d = new Vec3((b.x - a.x) / full, 0, (b.z - a.z) / full), s = new Vec3(-d.z, 0, d.x);
        int n = 18;
        double[] edge = new double[(n + 1) * 4];
        for (int i = 0; i <= n; i++) {
            // An arm and not a ribbon: full at the shoulder, thinner to the elbow, fuller again below it, and narrow at the wrist.
            double x = i / (double) n, q = mixN(w * .8, .093 * hand, smooth(0, 1, x)) + .07 * hand * bell(x, .62, .16) * Math.min(1, arm / 2.5) + .018 * Math.sin(x * 7 + c.time() * .22) * (1 - x);
            edge[i * 2] = -q; edge[i * 2 + 1] = arm * x;
            int j = (2 * n + 1 - i) * 2;
            edge[j] = q; edge[j + 1] = arm * x;
        }
        List<double[]> polys = new ArrayList<>(move(hand(open, 1.15, 1), 0, arm - .02, hand, 0));
        polys.add(edge);
        double top = a.y;
        double drop = b.y - a.y;
        ink(c, rows(polys, Math.max(.06, length / 150), 150), (u, v, out) -> {
            double x = Math.clamp(v / full, 0, 1), sw = bow * Math.sin(Math.PI * x), px = a.x + d.x * v + s.x * (u + sw), pz = a.z + d.z * v + s.z * (u + sw), py = top + drop * x;
            double g = c.level == null ? py : height(c.level, px, py + .05, pz);
            out[0] = px; out[1] = (Double.isNaN(g) ? py : g) + lift(c, px, py, pz) + .004; out[2] = pz;
        }, new Ink().a(alpha).soft(v -> mixN(.2, .016, smooth(0, Math.max(.6, arm), v))).rim(.42).rimAt((u, v) -> smooth(arm * .7, arm + .3, v)).w(.05).light(.85, .3).wide(.5).fine(.014).deep((u, v) -> .1 + .4 * smooth(0, length, v)));
    }

    // ---- Marks

    /** One that stands on edge to the eye is a wire down the view, as every blow is to whoever strikes it: turned toward them, as far as it takes to be a crescent. */
    private static Vec3 faced(Canvas c, Vec3 at, Vec3 n) {
        if (Math.abs(n.y) > .8) return n;
        Vec3 view = c.camera().subtract(at);
        if (view.lengthSqr() < 1e-4) return n;
        view = view.normalize();
        double f = n.dot(view), want = f < -.2 ? -.5 : .5;
        Vec3 flat = n.subtract(view.scale(f));
        return Math.abs(f) >= .5 || flat.lengthSqr() < 1e-4 ? n : view.scale(want).add(flat.normalize().scale(Math.sqrt(1 - want * want)));
    }

    /** A crescent of moonlight across {@code axis}: thick in the middle, gone at its ends (the mark of a touch, and of every blow). */
    static void crescent(Canvas c, Vec3 at, Vec3 axis, double r, double mid, double span, double w, double a, float[] col) {
        if (c.solid() || a <= .003 || r <= 0) return;
        Vec3 n = faced(c, at, axis.normalize()), u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(n).normalize(), v = n.cross(u);
        int of = 26;
        float al = (float) (a * (c.soft() ? .62 : .5));
        double[] was = null, now = new double[12];
        float old = 0;
        for (int i = 0; i <= of; i++) {
            double x = i / (double) of * 2 - 1, th = mid + x * span / 2, q = Math.sqrt(Math.max(0, 1 - x * x)), cs = Math.cos(th), sn = Math.sin(th);
            // Four lines along it: nothing at the inner one, faint, bright, and nothing again at the outer. No edge anywhere.
            for (int k = 0; k < 4; k++) { double out = r + w * q * BAND[k]; now[k * 3] = at.x + (u.x * cs + v.x * sn) * out; now[k * 3 + 1] = at.y + (u.y * cs + v.y * sn) * out; now[k * 3 + 2] = at.z + (u.z * cs + v.z * sn) * out; }
            // The end that sweeps past the eye would fill half the view: it is gone before it gets there.
            float here = al * (float) (Math.pow(1 - x * x, .7) * smooth(.9, 2.1, c.camera().distanceTo(new Vec3(now[6], now[7], now[8]))));
            if (was != null) for (int k = 0; k < 3; k++) four(c, was, k * 3, was, k * 3 + 3, now, k * 3 + 3, now, k * 3, col, old * BRIGHT[k], old * BRIGHT[k + 1], here * BRIGHT[k + 1], here * BRIGHT[k]);
            double[] next = was == null ? new double[12] : was;
            was = now; now = next;
            old = here;
        }
    }
    private static final double[] BAND = {-.95, -.42, -.06, .32};
    private static final float[] BRIGHT = {0, .3F, 1, 0};
    static void crescent(Canvas c, Vec3 at, Vec3 axis, double r, double mid, double span, double w, double a) { crescent(c, at, axis, r, mid, span, w, a, MOON); }
    private static void four(Canvas c, double[] p, int i, double[] q, int j, double[] r, int k, double[] s, int l, float[] col, float a, float b, float d, float e) {
        c.v(p[i], p[i + 1], p[i + 2], col, a); c.v(q[j], q[j + 1], q[j + 2], col, b); c.v(r[k], r[k + 1], r[k + 2], col, d);
        c.v(p[i], p[i + 1], p[i + 2], col, a); c.v(r[k], r[k + 1], r[k + 2], col, d); c.v(s[l], s[l + 1], s[l + 2], col, e);
    }
    static void quad(Canvas c, Vec3 p, Vec3 q, Vec3 r, Vec3 s, float[] col, float a, float b, float d, float e) { c.tri(p, q, r, col, a, b, d); c.tri(p, r, s, col, a, d, e); }

    /** Every hit answers: a crescent sweeps through on the shadow's side, and bits of shadow come away from it. */
    static void answer(Canvas c, Vec3 at, Vec3 dir, double e, double size, int seed) {
        if (e < 0 || e > 34 || c.solid()) return;
        Vec3 side = dir.cross(Canvas.UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        if (e < 8) crescent(c, at, side, (.6 + .05 * e) * size, mixN(-1.2, 1.5, easeOut(e / 6)), 2.5, .3 * size, Math.pow(1 - e / 8, 1.4));
        if (c.glow() && e < 5) c.glow(at, (float) (.5 * size), MOON, (float) (.3 * (1 - e / 5)));
        if (c.soft()) scraps(c, at, dir, e, size, seed, 13);
    }
    /** Bits of the shadow that was hit, torn long the way they fly, curling, and gone before they come down. */
    static void scraps(Canvas c, Vec3 at, Vec3 dir, double e, double size, int seed, int n) {
        ShadeFlesh.Bones b = new ShadeFlesh.Bones();
        double[] p = new double[18], r = new double[6];
        for (int i = 0; i < n; i++) {
            double out = .03 + .1 * hash(seed, i), vx = dir.x * out + .09 * (hash(seed, i + 20) - .5), vy = dir.y * out + .05 + .07 * hash(seed, i + 40), vz = dir.z * out + .09 * (hash(seed, i + 60) - .5);
            double q = 1 - Math.exp(-e / 6), on = Math.exp(-e / 6) / 6 * 1.2, dx = vx * 7 * on, dy = vy * 9 * on - .0053 * e, dz = vz * 7 * on, far = Math.sqrt(dx * dx + dy * dy + dz * dz), g = (i + e * .09) * 2.1;
            if (far < 1e-4) { dy = far = 1e-4; }
            double w = (.03 + .055 * hash(seed, i + 80)) * size * (1 - .6 * e / 34), l = w * (2.2 + 26 * Math.min(.12, far)) / far;
            for (int j = 0; j < 6; j++) {
                double x = SCRAP[j], side = w * 1.1 * Math.cos(x * 1.5);
                p[j * 3] = at.x + vx * 7 * q + dx * l * x + Math.cos(g) * side; p[j * 3 + 1] = at.y + vy * 9 * q - .0022 * e * e + dy * l * x; p[j * 3 + 2] = at.z + vz * 7 * q + dz * l * x + Math.sin(g) * side;
                r[j] = w * SCRAP[j + 6];
            }
            b.chain(i, .9 * bump(e, -1, 0, 16, 30), p, r, .7);
        }
        ShadeFlesh.dark(c, b, new ShadeFlesh.Look().rim(.7).most(240));
    }
    private static final double[] SCRAP = {-1, -.6, -.2, .2, .55, .8, .08, .4, .75, .9, .65, .15};
    /** One scrap of shadow going the way of {@code v}: long, thin, and with no edge anywhere. */
    static void wisp(Canvas c, Vec3 p, Vec3 v, double s, double a, float[] col) {
        // One of these against the eye is a sheet across the whole view.
        float al = (float) (a * smooth(.5, 1.3, c.camera().distanceTo(p)));
        if (al <= .01F) return;
        double far = v.length();
        Vec3 d = far < 1e-4 ? Canvas.UP : v.scale(1 / far), w = d.cross(c.camera().subtract(p)), x = w.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : w.normalize();
        Vec3 along = d.scale(s * 1.3 + Math.min(.3, far * 1.1)), wide = x.scale(s), last = null;
        int n = 10;
        for (int i = 0; i <= n; i++) {
            double g = i * TAU / n;
            Vec3 now = along.scale(Math.cos(g)).add(wide.scale(Math.sin(g)));
            if (last != null) { c.tri(p, p.add(last.scale(.45)), p.add(now.scale(.45)), col, al, al * .75F, al * .75F); quad(c, p.add(last.scale(.45)), p.add(last), p.add(now), p.add(now.scale(.45)), col, al * .75F, 0, 0, al * .75F); }
            last = now;
        }
    }
    /** Rings running out over the ground from where someone went in or came up. */
    static void ripple(Canvas c, Vec3 at, double yaw, double e) {
        if (c.solid() || e < 0 || e > 14) return;
        for (int i = 0; i < 2; i++) {
            double q = e - i * 3;
            if (q > 0) for (int s = 0; s < 2; s++) crescent(c, at.add(0, .04, 0), Canvas.UP, .45 + .13 * q, yaw + s * Math.PI + .3, 2.5, .16, (i == 0 ? 1 : .6) * (1 - e / 14) * (c.soft() ? 1 : .7));
        }
    }

    // ---- A beast on a wall, cut out of the dark, in profile (one that stands has a body: ShadeFlesh)

    /** A thick line through points as one outline: {@code w} is its half width at each point. */
    static double[] limb(double[] p, double... w) {
        int n = p.length / 2;
        double[] out = new double[n * 4];
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            double dx = p[b * 2] - p[a * 2], dy = p[b * 2 + 1] - p[a * 2 + 1], d = Math.max(1e-6, Math.hypot(dx, dy)), nx = -dy / d, ny = dx / d, q = w[Math.min(i, w.length - 1)];
            out[i * 2] = p[i * 2] + nx * q; out[i * 2 + 1] = p[i * 2 + 1] + ny * q;
            int j = (2 * n - 1 - i) * 2;
            out[j] = p[i * 2] - nx * q; out[j + 1] = p[i * 2 + 1] - ny * q;
        }
        return out;
    }
    /** A smooth line through a few points, for necks and antlers. */
    static double[] curve(int n, double... p) {
        int m = p.length / 2;
        double[] out = new double[((m - 1) * n + 1) * 2];
        int o = 0;
        for (int i = 0; i + 1 < m; i++) for (int j = 0; j < n; j++) {
            double k = j / (double) n;
            for (int x = 0; x < 2; x++) {
                double a = p[Math.max(0, i - 1) * 2 + x], b = p[i * 2 + x], d = p[(i + 1) * 2 + x], e = p[Math.min(m - 1, i + 2) * 2 + x];
                out[o++] = .5 * (2 * b + (d - a) * k + (2 * a - 5 * b + 4 * d - e) * k * k + (3 * b - a - 3 * d + e) * k * k * k);
            }
        }
        out[o++] = p[m * 2 - 2]; out[o] = p[m * 2 - 1];
        return out;
    }
    static double[] taper(int n, double from, double to) { double[] w = new double[n]; for (int i = 0; i < n; i++) w[i] = mixN(from, to, i / (double) Math.max(1, n - 1)); return w; }
    static double[] round(double u, double v, double r, int n) { double[] out = new double[n * 2]; for (int i = 0; i < n; i++) { out[i * 2] = u + r * Math.cos(i * TAU / n); out[i * 2 + 1] = v + r * Math.sin(i * TAU / n); } return out; }
    private static double[] tooth(double u, double v, double w, double h) { return new double[]{u - w, v, u + w, v, u + w * .2, v + h}; }

    /** A shape and the eye in it, which is moonlight. */
    record Beast(List<double[]> polys, List<double[]> eye) {}

    /** A running stag. {@code gait}: where in its stride; {@code toss}: how far the head is down (-) or thrown up (+). */
    static Beast stag(double gait, double toss) {
        List<double[]> out = new ArrayList<>(), head = new ArrayList<>();
        head.add(limb(curve(5, .55, 1.35, .85, 1.75, 1.08, 2.12), taper(11, .3, .15)));
        head.add(new double[]{.95, 2.08, 1.05, 2.34, 1.25, 2.3, 1.62, 2.06, 1.68, 1.95, 1.55, 1.88, 1.2, 1.94});
        head.add(new double[]{.98, 2.25, .7, 2.38, .95, 2.36});
        for (int i = 0; i < 2; i++) {
            double s = i * .24, k = i == 0 ? 1 : .94;
            double[] m = curve(5, 1.1 + s * .4, 2.28, .78 + s, 2.6, .82 + s, 3.02, 1.2 + s, 3.35 * k);
            head.add(limb(m, taper(m.length / 2, .075, .03)));
            head.add(limb(new double[]{.9 + s, 2.45, 1.25 + s, 2.62, 1.4 + s, 2.85}, .05, .045, .015));
            head.add(limb(new double[]{.78 + s, 2.75, 1.12 + s, 2.86, 1.24 + s, 3.08}, .045, .04, .012));
            head.add(limb(new double[]{.84 + s, 3.02, .62 + s, 3.22, .6 + s, 3.42}, .04, .035, .012));
        }
        out.add(hull(-.95, 1.15, -1, 1.5, -.6, 1.62, .3, 1.55, .75, 1.62, .85, 1.25, .55, 1.02, -.5, 1.08));
        out.add(new double[]{-.95, 1.5, -1.2, 1.62, -1.12, 1.35});
        out.add(leg(.55, gait)); out.add(leg(.42, gait + .9)); out.add(leg(-.72, gait + 2.6)); out.add(leg(-.6, gait + 3.5));
        out.addAll(spin(head, .55, 1.35, toss));
        return new Beast(out, spin(List.of(round(1.24, 2.14, .045, 14)), .55, 1.35, toss));
    }
    private static double[] leg(double x, double ph) {
        double a = .75 * Math.sin(ph), kx = x + .55 * Math.sin(a), ky = 1.15 - .55 * Math.cos(a), b = a - (.35 + .45 * Math.max(0, Math.cos(ph)));
        return limb(new double[]{x, 1.25, kx, ky, kx + .6 * Math.sin(b), ky - .6 * Math.cos(b)}, .15, .075, .05);
    }
    // ---- People

    /** Somebody from the front, feet at v = 0: arms and legs as angles out from hanging down. For a shadow with no body to take it from. */
    static List<double[]> person(double armR, double armL, double legR, double legL) {
        List<double[]> out = new ArrayList<>();
        out.add(new double[]{-.25, 1.42, .25, 1.42, .25, 1.92, -.25, 1.92});
        out.add(new double[]{-.25, .7, .25, .7, .25, 1.45, -.25, 1.45});
        for (int s = -1; s <= 1; s += 2) {
            double a = s > 0 ? armR : armL, l = s > 0 ? legR : legL, sx = s * .33, dx = s * Math.sin(a), dy = -Math.cos(a);
            out.add(limb(new double[]{sx, 1.34, sx + dx * .62, 1.34 + dy * .62}, .115));
            out.addAll(move(hand(.7, 1.15, s), sx + dx * .55, 1.34 + dy * .55, .5, Math.atan2(dx, dy)));
            out.add(limb(new double[]{s * .125, .75, s * .125 + s * Math.sin(l) * .75, .75 - Math.cos(l) * .75}, .12));
        }
        return out;
    }
}
