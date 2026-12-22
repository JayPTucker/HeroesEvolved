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

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * What everything Shade draws is made of: flat shapes, filled in rows, laid on whatever is there. The rules (docs/shade.md):
 * ink is the shadow, midnight blue is deep enough to go into, moonlight is the edge that faces the light; flat always; hands
 * and people, never blobs.
 *
 * <p>A shape is a list of polygons in (u, v), {@code {u, v, u, v, ...}}, which may overlap: {@link #rows} joins them, so a
 * see-through shadow never darkens twice where an arm crosses a body. {@link #fill} lays the rows on anything a {@link Lay}
 * describes: the ground ({@link Ground}), a wall, a sheet that is peeling up ({@link #sheet}).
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

    /** Six numbers a row: v0, v1, then the span at v0 and the span at v1. */
    static final class Rows {
        double[] r = new double[6 * 64];
        int n;
        void add(double v0, double v1, double a0, double a1, double b0, double b1) {
            if ((n + 1) * 6 > r.length) r = Arrays.copyOf(r, r.length * 2);
            int i = n++ * 6;
            r[i] = v0; r[i + 1] = v1; r[i + 2] = a0; r[i + 3] = a1; r[i + 4] = b0; r[i + 5] = b1;
        }
    }
    /** Spans across one line of a shape. Two of them, kept, so that a frame's thousands of lines make no garbage. */
    private static final class Spans {
        double[] s = new double[64], x = new double[32];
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

    static Rows rows(List<double[]> polys, double step, int most) { return less(polys, null, step, most); }
    static Rows rows(List<double[]> polys, double step) { return less(polys, null, step, 110); }

    /**
     * The rows of {@code polys} with {@code dark} cut out of them. Cut at every corner and wherever two edges cross, so an edge
     * is as straight as it was given: even cuts made stairs of every slope, and combs of a shadow's fingers. {@code step} only
     * says how tall a row may be, for the ground it bends over.
     */
    static Rows less(List<double[]> polys, List<double[]> dark, double step, int most) {
        int e = edges(dark, edges(polys, 0));
        double lo = 1e9, hi = -1e9;
        for (double[] q : polys) for (int i = 1; i < q.length; i += 2) { lo = Math.min(lo, q[i]); hi = Math.max(hi, q[i]); }
        Rows out = new Rows();
        if (hi <= lo) return out;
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
        return out;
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
        double[] r = rows.r;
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

    /** How one piece of ink is laid: see {@link #ink}. */
    static final class Ink {
        double a = 1, rim = .85, w = .055, du = .8, dv = -.6, body = .985, wide = 9;
        Field deep, alpha;
        boolean cheap;
        Ink a(double v) { a = v; return this; }
        Ink rim(double v) { rim = v; return this; }
        Ink w(double v) { w = v; return this; }
        Ink light(double u, double v) { du = u; dv = v; return this; }
        Ink body(double v) { body = v; return this; }
        Ink wide(double v) { wide = v; return this; }
        Ink deep(Field f) { deep = f; return this; }
        Ink deep(double v) { deep = (x, y) -> v; return this; }
        Ink alpha(Field f) { alpha = f; return this; }
        /** One edge instead of two: for the many, and the far off. */
        Ink cheap() { cheap = true; return this; }
    }

    /**
     * A flat piece of Shade's own shadow. The same shape in moonlight goes down first, a little toward the light, and the ink
     * over it: what is left showing is a crescent, wide on the side that faces the light and gone on the other.
     */
    static void ink(Canvas c, Rows rows, Lay map, Ink o) {
        if (!c.soft() || o.a <= .01) return;
        boolean day = c.daylight > .7;
        // A piece that fades loses its edge first, or it goes grey.
        double edge = o.rim * o.a * o.a;
        if (edge > .01) {
            if (!o.cheap) fill(c, rows, map, MOON, null, null, o.alpha, edge * (day ? .5 : .34), o.du * o.w * 1.7, o.dv * o.w * 1.7, o.wide);
            fill(c, rows, map, MOON, null, null, o.alpha, edge * (day ? .95 : .8), o.du * o.w * .8, o.dv * o.w * .8, o.wide);
        }
        fill(c, rows, map, o.deep == null ? NIGHT : INK, DEEP, o.deep, o.alpha, o.a * o.body, 0, 0, o.wide);
    }
    private static final float[] NIGHT = mix(INK, DEEP, .1F);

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

    /** A flat thing hinged on the ground at its foot line: {@code angle} is how far it has stood up, {@code k} its size. */
    static Lay hinge(Vec3 at, Vec3 dir, double angle, double k) {
        double cs = Math.cos(angle) * k, sn = Math.sin(angle) * k;
        return (u, v, out) -> { out[0] = at.x - dir.z * u * k + dir.x * v * cs; out[1] = at.y + Math.max(.025, .025 + v * sn); out[2] = at.z + dir.x * u * k + dir.z * v * cs; };
    }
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

    /** An open hand, wrist at v = 0, fingers along v, about 1.15 long. {@code open}: how far the fingers spread; {@code length}: how long they are. */
    static List<double[]> hand(double open, double length, int side) {
        double f = .55 + .45 * length;
        List<double[]> out = new ArrayList<>();
        out.add(new double[]{-.115, -.02, -.2, .18, -.235, .4, -.225, .56, .225, .56, .235, .36, .19, .14, .115, -.02});
        out.add(finger(side * -.172, .5, side * (-.3 * open - .02), .4 * f, .064, .042)); out.add(finger(side * -.06, .52, side * -.09 * open, .54 * f, .066, .043));
        out.add(finger(side * .058, .52, side * .1 * open, .5 * f, .066, .043)); out.add(finger(side * .17, .48, side * (.32 * open + .02), .36 * f, .06, .04));
        out.add(finger(side * -.17, .17, side * (-.75 - .35 * open), .42 * f, .08, .048));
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
            double wr = w / 12.0;
            if (w > 0) p.add(new double[]{-.115 - .07 * wr, -wr, -.115, 0, .115, 0, .115 + .07 * wr, -wr});
            return rows(p, .045);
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
        double wrist = o.wrist;
        ink(c, handRows(o.open < 0 ? .85 - .2 * shut : o.open, o.length, o.side, wrist), (u, v, out) -> m.at(u * size, (v + wrist) * size, out),
                new Ink().a(o.a * smooth(0, .25, up)).rim(o.rim).w(.05).light(o.du, .35).deep((u, v) -> .7 * smooth(.2, -wrist, v)));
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
        int n = 14;
        double[] edge = new double[(n + 1) * 4];
        for (int i = 0; i <= n; i++) {
            double x = i / (double) n, q = mixN(w, .115 * hand, 1 - Math.pow(1 - x, 1.6)) + .02 * Math.sin(x * 9 + c.time() * .3) * (1 - x);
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
        }, new Ink().a(alpha).rim(.9).light(.85, .3).wide(.6).deep((u, v) -> .6 * smooth(0, length, v)));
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
        int of = 22;
        float al = (float) (a * (c.soft() ? .75 : .55));
        double[] was = null;
        float old = 0;
        for (int i = 0; i <= of; i++) {
            double x = i / (double) of * 2 - 1, th = mid + x * span / 2, q = Math.sqrt(Math.max(0, 1 - x * x)), cs = Math.cos(th), sn = Math.sin(th);
            double[] now = {at.x + (u.x * cs + v.x * sn) * r, at.y + (u.y * cs + v.y * sn) * r, at.z + (u.z * cs + v.z * sn) * r,
                    at.x + (u.x * cs + v.x * sn) * (r - w * q), at.y + (u.y * cs + v.y * sn) * (r - w * q), at.z + (u.z * cs + v.z * sn) * (r - w * q),
                    at.x + (u.x * cs + v.x * sn) * (r + w * .3 * q), at.y + (u.y * cs + v.y * sn) * (r + w * .3 * q), at.z + (u.z * cs + v.z * sn) * (r + w * .3 * q)};
            // The end that sweeps past the eye would fill half the view: it is gone before it gets there.
            float here = al * (float) smooth(.9, 2.1, c.camera().distanceTo(new Vec3(now[0], now[1], now[2])));
            if (was != null) {
                four(c, was, 3, was, 0, now, 0, now, 3, col, old * .15F, old, here, here * .15F);
                four(c, was, 0, was, 6, now, 6, now, 0, col, old, 0, 0, here);
            }
            was = now;
            old = here;
        }
    }
    static void crescent(Canvas c, Vec3 at, Vec3 axis, double r, double mid, double span, double w, double a) { crescent(c, at, axis, r, mid, span, w, a, MOON); }
    private static void four(Canvas c, double[] p, int i, double[] q, int j, double[] r, int k, double[] s, int l, float[] col, float a, float b, float d, float e) {
        c.v(p[i], p[i + 1], p[i + 2], col, a); c.v(q[j], q[j + 1], q[j + 2], col, b); c.v(r[k], r[k + 1], r[k + 2], col, d);
        c.v(p[i], p[i + 1], p[i + 2], col, a); c.v(r[k], r[k + 1], r[k + 2], col, d); c.v(s[l], s[l + 1], s[l + 2], col, e);
    }
    static void quad(Canvas c, Vec3 p, Vec3 q, Vec3 r, Vec3 s, float[] col, float a, float b, float d, float e) { c.tri(p, q, r, col, a, b, d); c.tri(p, r, s, col, a, d, e); }

    /** Every hit answers: a crescent sweeps through on the shadow's side, and scraps of ink come away and drift down like burnt paper. */
    static void answer(Canvas c, Vec3 at, Vec3 dir, double e, double size, int seed) {
        if (e < 0 || e > 34 || c.solid()) return;
        Vec3 side = dir.cross(Canvas.UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        if (e < 8) crescent(c, at, side, (.6 + .05 * e) * size, mixN(-1.2, 1.5, easeOut(e / 6)), 2.5, .3 * size, Math.pow(1 - e / 8, 1.4));
        if (c.glow() && e < 5) c.glow(at, (float) (.75 * size), MOON, (float) (.42 * (1 - e / 5)));
        if (c.soft()) scraps(c, at, dir, e, size, seed, 9);
    }
    static void scraps(Canvas c, Vec3 at, Vec3 dir, double e, double size, int seed, int n) {
        double q = 1 - Math.exp(-e / 6);
        for (int i = 0; i < n; i++) {
            double out = .03 + .1 * hash(seed, i), vx = dir.x * out + .09 * (hash(seed, i + 20) - .5), vy = dir.y * out + .05 + .07 * hash(seed, i + 40), vz = dir.z * out + .09 * (hash(seed, i + 60) - .5);
            Vec3 p = at.add(vx * 7 * q, vy * 9 * q - .0022 * e * e, vz * 7 * q);
            scrap(c, p, (.05 + .07 * hash(seed, i + 80)) * size, e * .16 * (1 + hash(seed, i + 90)) + i, i % 4 == 0 ? DEEP : INK, .95 * bump(e, -1, 0, 22, 34));
        }
    }
    static void scrap(Canvas c, Vec3 p, double s, double th, float[] col, double a) {
        Vec3 u = new Vec3(Math.cos(th) * s, Math.sin(th * .7) * s * .5, Math.sin(th) * s), w = new Vec3(-Math.sin(th) * s * .7, s * .6 * Math.cos(th * 1.3), Math.cos(th) * s * .7);
        // One of these against the eye is a sheet across the whole view.
        float al = (float) (a * smooth(.5, 1.3, c.camera().distanceTo(p)));
        if (al > .01F) quad(c, p.add(u), p.add(w), p.subtract(u), p.subtract(w), col, al, al, al, al);
    }
    /** Rings running out over the ground from where someone went in or came up. */
    static void ripple(Canvas c, Vec3 at, double yaw, double e) {
        if (c.solid() || e < 0 || e > 14) return;
        for (int i = 0; i < 2; i++) {
            double q = e - i * 3;
            if (q > 0) for (int s = 0; s < 2; s++) crescent(c, at.add(0, .04, 0), Canvas.UP, .45 + .13 * q, yaw + s * Math.PI + .3, 2.5, .16, (i == 0 ? 1 : .6) * (1 - e / 14) * (c.soft() ? 1 : .7));
        }
    }

    // ---- Beasts, cut out of the dark, in profile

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

    /** Jaws hinged low on the left, looking along +u. {@code open}: 0 shut to 1. */
    static Beast crocodile(double open) {
        List<double[]> up = new ArrayList<>(), low = new ArrayList<>();
        up.add(new double[]{-.55, .42, -.45, .95, -.05, 1.12, .3, 1, .42, 1.14, .68, 1.12, .82, .92, 1.6, .72, 2.3, .7, 2.5, .82, 2.72, .76, 2.78, .55, 2.7, .42});
        for (int i = 0; i < 7; i++) up.add(tooth(.75 + .3 * i, .45, .1, -.2 - .07 * (i % 2)));
        low.add(new double[]{-.6, .45, 2.62, .42, 2.66, .28, 1.8, .1, .5, 0, -.6, 0});
        for (int i = 0; i < 6; i++) low.add(tooth(.9 + .3 * i, .4, .09, .17 + .06 * (i % 2)));
        List<double[]> out = new ArrayList<>(spin(up, 0, .42, .02 + .95 * open));
        out.addAll(spin(low, 0, .42, -.03 * open));
        out.add(new double[]{-.45, 1.05, -.3, 0, -1.6, 0, -2.6, .02, -1.5, .45});
        return new Beast(out, spin(List.of(round(.5, 1, .075, 14)), 0, .42, .02 + .95 * open));
    }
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
    /** A heron on its legs; {@code jab}: 0 drawn back, 1 beak out as far as it goes. */
    static Beast heron(double jab) {
        double[] neck = curve(6, mixN(.18, .3, jab), mixN(1.72, 1.75, jab), mixN(.62, .85, jab), mixN(2.1, 1.85, jab), mixN(.22, 1.35, jab), mixN(2.55, 1.72, jab), mixN(.5, 1.95, jab), mixN(2.98, 1.5, jab));
        int n = neck.length / 2;
        double hx = neck[n * 2 - 2], hy = neck[n * 2 - 1], a = mixN(-.12, -.3, jab);
        double[] w = new double[n];
        for (int i = 0; i < n; i++) w[i] = .15 - .07 * Math.sin(Math.PI * i / n);
        List<double[]> out = new ArrayList<>();
        out.add(hull(-1.15, 1.2, -.7, 1.62, 0, 1.95, .4, 1.85, .42, 1.6, 0, 1.35, -.5, 1.28));
        out.add(limb(new double[]{-.12, 1.45, -.02, .75, -.12, .05, .18, .02}, .06, .045, .045, .035));
        out.add(limb(new double[]{-.35, 1.4, .1, 1, -.12, .72}, .055, .045, .035));
        out.add(limb(neck, w)); out.add(round(hx, hy, .17, 14));
        out.addAll(spin(List.of(new double[]{hx + .08, hy + .12, hx + 1.15, hy - .03, hx + .08, hy - .1}), hx, hy, a));
        out.addAll(spin(List.of(new double[]{hx - .05, hy + .14, hx - .75, hy + .06, hx - .1, hy + .02}), hx, hy, a - .2));
        return new Beast(out, List.of(round(hx + .05, hy + .04, .04, 10)));
    }
    /** One of those shapes, standing on the ground in the plane of {@code dir}, unrolling from its feet as {@code k} goes 0 to 1. */
    static void beast(Canvas c, Beast s, Vec3 at, Vec3 dir, double size, double k, double a) {
        if (!c.soft() || k <= .01) return;
        double g = smooth(0, 1, k), lay = (1 - g) * 1.45, grow = mixN(.6, 1, g), sn = Math.sin(lay) * .8, cs = Math.cos(lay);
        Lay map = (u, v, out) -> {
            double y = v * size;
            out[0] = at.x + dir.x * u * size * grow - dir.z * y * sn; out[1] = at.y + Math.max(.025, y * cs); out[2] = at.z + dir.z * u * size * grow + dir.x * y * sn;
        };
        ink(c, rows(s.polys, .05, 90), map, new Ink().a(a * smooth(0, .2, k)).rim(1).w(.045).light(-.75, .6).deep((u, v) -> .85 * (1 - smooth(0, 1.6, v))));
        if (k > .6) fill(c, rows(s.eye, .02), map, MOON, a * smooth(.6, .9, k));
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
    /** The way someone gets longer in the leg when it is their shadow that stands up. */
    static List<double[]> tall(List<double[]> polys) {
        List<double[]> out = new ArrayList<>(polys.size());
        for (double[] q : polys) { double[] p = q.clone(); for (int i = 1; i < p.length; i += 2) p[i] = p[i] < .75 ? p[i] * 1.35 : p[i] + .26; out.add(p); }
        return out;
    }
}
