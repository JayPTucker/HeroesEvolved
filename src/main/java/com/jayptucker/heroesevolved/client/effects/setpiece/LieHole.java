package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Somewhere that isn't there, seen through a flat opening: a pit in whole ground, a doorway on a wall. Nothing is cut out of the
 * world. Each face of the place behind is laid on the surface where the eye would see it through the opening, and clipped to it,
 * so it has all the depth of a real one from anywhere, and no more than one flat sheet of triangles to pay for.
 */
final class LieHole {
    private final Canvas c;
    private final Vec3 at, u, v, out;
    private final double eu, ev, en;
    /** What of the surface is open: {@code u0, v0, u1, v1} each. */
    final List<double[]> open = new ArrayList<>();
    /** How far off the surface it lies, and how solid it is. */
    double lift = .012;
    float alpha = 1;
    private double[] poly = new double[32], next = new double[32];

    /** {@code at} on the surface; {@code u} and {@code v} along it; {@code out} off it, towards whoever may look in. */
    LieHole(Canvas c, Vec3 at, Vec3 u, Vec3 v, Vec3 out) {
        this.c = c; this.at = at; this.u = u; this.v = v; this.out = out;
        Vec3 eye = c.camera().subtract(at);
        eu = eye.dot(u); ev = eye.dot(v); en = eye.dot(out);
    }
    /** Whether the eye is on the open side of it. */
    boolean seen() { return en > .05; }
    /** Whether a face at {@code a} of the way across, looking along {@code towards}, can be seen by the eye at all. */
    boolean faces(boolean alongU, double a, int towards) { return ((alongU ? eu : ev) - a) * towards > 0; }

    /** Four corners, each {@code u, v} and how deep in it is. */
    void face(double u0, double v0, double d0, double u1, double v1, double d1, double u2, double v2, double d2, double u3, double v3, double d3, float[] col) {
        double[] p = {u0, v0, d0, u1, v1, d1, u2, v2, d2, u3, v3, d3};
        double lowU = 1e9, highU = -1e9, lowV = 1e9, highV = -1e9;
        double[] flat = new double[8];
        for (int i = 0; i < 4; i++) {
            double k = en / (en + Math.max(0, p[i * 3 + 2]));
            flat[i * 2] = eu + (p[i * 3] - eu) * k; flat[i * 2 + 1] = ev + (p[i * 3 + 1] - ev) * k;
            lowU = Math.min(lowU, flat[i * 2]); highU = Math.max(highU, flat[i * 2]); lowV = Math.min(lowV, flat[i * 2 + 1]); highV = Math.max(highV, flat[i * 2 + 1]);
        }
        for (double[] o : open) {
            if (highU <= o[0] || lowU >= o[2] || highV <= o[1] || lowV >= o[3]) continue;
            System.arraycopy(flat, 0, poly, 0, 8);
            int n = 4;
            if (lowU < o[0]) n = clip(n, 0, o[0], 1);
            if (highU > o[2]) n = clip(n, 0, o[2], -1);
            if (lowV < o[1]) n = clip(n, 1, o[1], 1);
            if (highV > o[3]) n = clip(n, 1, o[3], -1);
            for (int i = 1; i + 1 < n; i++) for (int j : new int[]{0, i, i + 1}) {
                double a = poly[j * 2], b = poly[j * 2 + 1];
                c.v(at.x + u.x * a + v.x * b + out.x * lift, at.y + u.y * a + v.y * b + out.y * lift, at.z + u.z * a + v.z * b + out.z * lift, col, alpha);
            }
        }
    }
    private int clip(int n, int axis, double at, int keep) {
        int m = 0;
        for (int i = 0; i < n; i++) {
            int a = i * 2, b = (i + 1) % n * 2;
            double da = keep * (poly[a + axis] - at), db = keep * (poly[b + axis] - at);
            if (da >= 0) { next[m * 2] = poly[a]; next[m++ * 2 + 1] = poly[a + 1]; }
            if (da >= 0 != db >= 0) { double k = da / (da - db); next[m * 2] = poly[a] + (poly[b] - poly[a]) * k; next[m++ * 2 + 1] = poly[a + 1] + (poly[b + 1] - poly[a + 1]) * k; }
        }
        double[] s = poly; poly = next; next = s;
        return m;
    }
}
