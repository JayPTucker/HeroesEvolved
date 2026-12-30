package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Where set pieces draw: soft-edged ribbons, rings, discs, glows, shells, columns, shards, rocks, lightning
 * and billowing cloud, all as triangles relative to the camera. Each frame is drawn in three passes:
 * {@link Pass#SOLID} (lit, opaque, writes depth), {@link Pass#SOFT} (ordinary transparency) and
 * {@link Pass#GLOW} (additive light). A piece draws each part in the pass it belongs to.
 */
public final class Canvas {
    public enum Pass { SOLID, SOFT, GLOW }

    Pass pass;
    BufferBuilder out;
    final Matrix4f m = new Matrix4f();
    double cx, cy, cz;
    /** 1 at noon, about 0.2 at midnight: how much the sun lights solid things. */
    float daylight = 1;
    float partial;
    double effectTime = Double.NaN;
    /** The piece being drawn is held back by bent time this far (ticks): its shimmer and crackle hold with it. */
    double lag;
    /** How long a shimmer's clock runs before it starts again: a day. */
    private static final int LAP = 24_000;
    /**
     * A clock for shimmer, sway and flicker, in ticks: the piece's own (its creature's, held back with it in bent time). It
     * starts again every day, because a float can't hold a part of a tick once a world is some millions of ticks old (at 26
     * million it moves two ticks at a time). For the ticks since something, use {@link #now} or subtract the longs first.
     */
    public float time() { return (float) (((Double.isNaN(effectTime) ? level.getGameTime() + (double) partial : effectTime) - lag) % LAP); }
    /** The world's time, exactly: {@link #tick} and {@link #tickPartial} together. */
    public double now() { return level.getGameTime() + (double) partial - lag; }
    /**
     * The world tick for a piece's flicker, crackle and spin: the world's, held back with the piece in stopped or
     * slowed time (Trello #292), so a hanging jolt stops crackling instead of re-rolling its sparks. Pair it with
     * {@link #tickPartial}, never {@code partial}. Logic that compares against start ticks keeps the real
     * {@code level.getGameTime()}.
     */
    public long tick() { return lag == 0 ? level.getGameTime() : (long) Math.floor(now()); }
    /** The part of {@link #tick} this frame is into. */
    public float tickPartial() {
        if (lag == 0) return partial;
        double v = now();
        return (float) (v - Math.floor(v));
    }
    ClientLevel level;

    public boolean solid() { return pass == Pass.SOLID; }
    public boolean soft() { return pass == Pass.SOFT; }
    public boolean glow() { return pass == Pass.GLOW; }
    public Vec3 camera() { return new Vec3(cx, cy, cz); }
    /** How far into the current tick this frame is. */
    public float partial() { return partial; }

    // ------------------------------------------------------------------
    // Colour
    // ------------------------------------------------------------------

    public static float[] rgb(int color) {
        return new float[] {(color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F};
    }

    public static float[] mix(float[] a, float[] b, float k) {
        return new float[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])};
    }

    /** A rainbow hue, 0 to 1 round the wheel. */
    public static float[] hue(float h) {
        h = h - (float) Math.floor(h);
        float r = Mth.clamp(Math.abs(h * 6 - 3) - 1, 0, 1), g = Mth.clamp(2 - Math.abs(h * 6 - 2), 0, 1), b = Mth.clamp(2 - Math.abs(h * 6 - 4), 0, 1);
        return new float[] {r, g, b};
    }

    private static final float LX = 0.36F, LY = 0.84F, LZ = 0.41F;

    /** {@code base} lit from above by the sun and the sky, for faces with this normal. */
    public float[] lit(float nx, float ny, float nz, float[] base, float[] into) {
        float sun = Math.max(0, nx * LX + ny * LY + nz * LZ);
        float k = 0.22F + 0.28F * daylight + 0.55F * daylight * sun + 0.08F * Math.max(0, -ny);
        into[0] = Mth.clamp(base[0] * k, 0, 1); into[1] = Mth.clamp(base[1] * k, 0, 1); into[2] = Mth.clamp(base[2] * k, 0, 1);
        return into;
    }

    // ------------------------------------------------------------------
    // Vertices
    // ------------------------------------------------------------------

    void v(double x, double y, double z, float r, float g, float b, float a) {
        if (recording != null) { recording.add(x, y, z, r, g, b, a); if (muted) return; }
        // Straight in: m is always the identity, and addVertex(Matrix4f, ...) allocates a Vector3f per vertex to multiply by it.
        out.addVertex((float) (x - cx), (float) (y - cy), (float) (z - cz)).setColor(r, g, b, Math.min(1, Math.max(0, a)));
    }

    /**
     * Draws what this pass has so far, so that something with a texture of its own ({@link ShadeFilm}) lands on top of it and
     * under whatever comes after. {@link #begin} must follow before anything else is drawn here.
     */
    void settle() {
        MeshData mesh = out.build();
        if (mesh == null) return;
        if (pass != Pass.SOLID) com.jayptucker.heroesevolved.client.effects.EffectDepth.keep(mesh);
        BufferUploader.drawWithShader(mesh);
    }
    void begin() { out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR); }

    /**
     * Vertices kept to draw again unchanged: world positions, colours and alphas exactly as {@link #v} received them, so
     * {@link #replay} sends the very same vertices from wherever the camera is now. For geometry that is the same frame to
     * frame ({@code CryoConstructArt}'s solid cells), drawn once and replayed after.
     */
    static final class Recording {
        private double[] at = new double[3 * 4096];
        private float[] tint = new float[4 * 4096];
        int size;

        void add(double x, double y, double z, float r, float g, float b, float a) {
            if ((size + 1) * 3 > at.length) {
                at = java.util.Arrays.copyOf(at, at.length * 2);
                tint = java.util.Arrays.copyOf(tint, tint.length * 2);
            }
            int i = size * 3, j = size * 4;
            at[i] = x; at[i + 1] = y; at[i + 2] = z;
            tint[j] = r; tint[j + 1] = g; tint[j + 2] = b; tint[j + 3] = a;
            size++;
        }

        void clear() { size = 0; }
    }

    /** While set, {@link #v} also writes every vertex here. */
    Recording recording;
    /** While set too, what is recorded is not drawn: it will be, when it is replayed. */
    boolean muted;

    /** Draws vertices {@code from} to {@code to} of {@code r} again, as they were first drawn. */
    void replay(Recording r, int from, int to) {
        double[] at = r.at;
        float[] tint = r.tint;
        for (int k = from; k < to; k++) {
            int i = k * 3, j = k * 4;
            v(at[i], at[i + 1], at[i + 2], tint[j], tint[j + 1], tint[j + 2], tint[j + 3]);
        }
    }

    /** Moves one vertex of a kept drawing: {@code p} is where it was, and is written over with where it is now. */
    interface Warp { void at(double[] p); }
    private final double[] warped = new double[3];
    /** All of {@code r} again, each vertex moved: a tree bent by the wind, or walking, without building it again. */
    void replay(Recording r, Warp warp) {
        for (int k = 0; k < r.size; k++) {
            int i = k * 3, j = k * 4;
            warped[0] = r.at[i]; warped[1] = r.at[i + 1]; warped[2] = r.at[i + 2];
            warp.at(warped);
            v(warped[0], warped[1], warped[2], r.tint[j], r.tint[j + 1], r.tint[j + 2], r.tint[j + 3]);
        }
    }

    void v(double x, double y, double z, float[] c, float a) { v(x, y, z, c[0], c[1], c[2], a); }

    public void tri(Vec3 a, Vec3 b, Vec3 c, float[] col, float aa, float ab, float ac) {
        v(a.x, a.y, a.z, col, aa); v(b.x, b.y, b.z, col, ab); v(c.x, c.y, c.z, col, ac);
    }

    private void quad(double[] p0, double[] p1, double[] p2, double[] p3, float[] c, float a0, float a1, float a2, float a3) {
        v(p0[0], p0[1], p0[2], c, a0); v(p1[0], p1[1], p1[2], c, a1); v(p2[0], p2[1], p2[2], c, a2);
        v(p0[0], p0[1], p0[2], c, a0); v(p2[0], p2[1], p2[2], c, a2); v(p3[0], p3[1], p3[2], c, a3);
    }

    private void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                      double x3, double y3, double z3, float[] c, float a0, float a1, float a2, float a3) {
        v(x0, y0, z0, c, a0); v(x1, y1, z1, c, a1); v(x2, y2, z2, c, a2);
        v(x0, y0, z0, c, a0); v(x2, y2, z2, c, a2); v(x3, y3, z3, c, a3);
    }

    // ------------------------------------------------------------------
    // Scratch
    // ------------------------------------------------------------------
    // Shapes are drawn one at a time on the render thread, and each family below fills only its own scratch, so what a
    // shape once built per point or per segment (thousands of small arrays a frame) is reused instead (December 2026
    // performance audit). No shape that fills scratch calls another that fills the same scratch.

    /** A band's edges ({@link #ribbon(double[], double[], double[], int, float[], float[], float[])} only). */
    private double[] leftX = new double[32], leftY = new double[32], leftZ = new double[32];
    private double[] rightX = new double[32], rightY = new double[32], rightZ = new double[32];
    /** Points, alphas and widths handed to that ribbon by the shapes built on it (never written by it). */
    private double[] pointX = new double[32], pointY = new double[32], pointZ = new double[32];
    private float[] bandAlpha = new float[32], bandWidth = new float[32];
    /** A shell's or revolved surface's grid of points and their alphas. */
    private double[][] grid = new double[0][];
    private float[] gridAlpha = new float[0];
    /** Corners of the flat and solid shapes: a ring's segment, a disc's wedge, a tube's panel, a shard's side, a box. */
    private final double[][] corner = {new double[3], new double[3], new double[3], new double[3],
            new double[3], new double[3], new double[3], new double[3]};

    private void fitPoints(int n) {
        if (pointX.length >= n) return;
        int size = Math.max(n, pointX.length * 2);
        pointX = new double[size]; pointY = new double[size]; pointZ = new double[size];
    }

    private void fitBand(int n) {
        if (bandAlpha.length >= n) return;
        int size = Math.max(n, bandAlpha.length * 2);
        bandAlpha = new float[size]; bandWidth = new float[size];
    }

    private double[][] grid(int size) {
        if (grid.length < size) {
            double[][] bigger = java.util.Arrays.copyOf(grid, size);
            for (int k = grid.length; k < size; k++) bigger[k] = new double[3];
            grid = bigger;
            gridAlpha = new float[size];
        }
        return grid;
    }

    // ------------------------------------------------------------------
    // Light
    // ------------------------------------------------------------------

    /** A disc of light facing the camera, bright in the middle and fading to nothing at its rim. */
    public void glow(Vec3 at, float radius, float[] c, float alpha) { glow(at, radius, c, alpha, -1e9); }

    /**
     * The same over a floor at height {@code floor}: the part below it is drawn in to end there, faded, where the ground
     * would otherwise slice the disc along a hard line.
     */
    public void glow(Vec3 at, float radius, float[] c, float alpha, double floor) {
        if (alpha <= 0.003F || radius <= 0) return;
        float dx = (float) (cx - at.x), dy = (float) (cy - at.y), dz = (float) (cz - at.z), l = Mth.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4F;
        dx /= l; dy /= l; dz /= l;
        float ux = 0, uy = 1, uz = 0;
        if (Math.abs(dy) > 0.95F) { ux = 1; uy = 0; }
        float ax = uy * dz - uz * dy, ay = uz * dx - ux * dz, az = ux * dy - uy * dx, al = Mth.sqrt(ax * ax + ay * ay + az * az);
        ax /= al; ay /= al; az /= al;
        float bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
        int sides = radius > 3 ? 24 : 12;
        for (int i = 0; i < sides; i++) {
            float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
            v(at.x, at.y, at.z, c, alpha);
            float down0 = ay * Mth.cos(a0) + by * Mth.sin(a0), down1 = ay * Mth.cos(a1) + by * Mth.sin(a1);
            float r0 = above(at.y - floor, down0, radius), r1 = above(at.y - floor, down1, radius);
            v(at.x + (ax * Mth.cos(a0) + bx * Mth.sin(a0)) * r0, at.y + down0 * r0, at.z + (az * Mth.cos(a0) + bz * Mth.sin(a0)) * r0, c, 0);
            v(at.x + (ax * Mth.cos(a1) + bx * Mth.sin(a1)) * r1, at.y + down1 * r1, at.z + (az * Mth.cos(a1) + bz * Mth.sin(a1)) * r1, c, 0);
        }
    }

    /** How far out along a line climbing {@code rise} a block, from {@code height} over a floor, before it meets it. */
    private static float above(double height, float rise, float radius) {
        return rise * radius >= -height ? radius : (float) Math.max(0, height / -rise);
    }

    // ------------------------------------------------------------------
    // Ribbons
    // ------------------------------------------------------------------

    /**
     * A soft band along a line through these world points, turned to face the camera: bright along the line,
     * fading to nothing at its edges. {@code alpha} and {@code width} are per point.
     */
    public void ribbon(double[] px, double[] py, double[] pz, float[] alpha, float[] width, float[] c) {
        ribbon(px, py, pz, px.length, alpha, width, c);
    }

    /**
     * As {@link #ribbon(double[], double[], double[], float[], float[], float[])}, through the first {@code n} points, so a
     * drawer can hand over scratch arrays longer than its line.
     */
    void ribbon(double[] px, double[] py, double[] pz, int n, float[] alpha, float[] width, float[] c) {
        if (n < 2) return;
        if (leftX.length < n) {
            int size = Math.max(n, leftX.length * 2);
            leftX = new double[size]; leftY = new double[size]; leftZ = new double[size];
            rightX = new double[size]; rightY = new double[size]; rightZ = new double[size];
        }
        double[] lx = leftX, ly = leftY, lz = leftZ, rx = rightX, ry = rightY, rz = rightZ;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            double tx = px[b] - px[a], ty = py[b] - py[a], tz = pz[b] - pz[a];
            double vx = px[i] - cx, vy = py[i] - cy, vz = pz[i] - cz;
            double sx = ty * vz - tz * vy, sy = tz * vx - tx * vz, sz = tx * vy - ty * vx;
            double l = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (l < 1e-6) { sx = 1; sy = 0; sz = 0; l = 1; }
            double w = width[i] / l;
            lx[i] = px[i] - sx * w; ly[i] = py[i] - sy * w; lz[i] = pz[i] - sz * w;
            rx[i] = px[i] + sx * w; ry[i] = py[i] + sy * w; rz[i] = pz[i] + sz * w;
        }
        for (int i = 0; i + 1 < n; i++) {
            if (alpha[i] <= 0.003F && alpha[i + 1] <= 0.003F) continue;
            int j = i + 1;
            quad(lx[i], ly[i], lz[i], px[i], py[i], pz[i], px[j], py[j], pz[j], lx[j], ly[j], lz[j], c, 0, alpha[i], alpha[j], 0);
            quad(px[i], py[i], pz[i], rx[i], ry[i], rz[i], rx[j], ry[j], rz[j], px[j], py[j], pz[j], c, alpha[i], 0, 0, alpha[j]);
        }
    }

    /** A ribbon of even width through points, its alpha from {@code from} at the start to {@code to} at the end. */
    public void ribbon(Vec3[] points, float width, float[] c, float from, float to) {
        int n = points.length;
        fitPoints(n);
        for (int i = 0; i < n; i++) {
            pointX[i] = points[i].x; pointY[i] = points[i].y; pointZ[i] = points[i].z;
        }
        even(pointX, pointY, pointZ, n, width, c, from, to);
    }

    /** An even-width ribbon through the first {@code n} points, its alpha from {@code from} to {@code to}. */
    private void even(double[] px, double[] py, double[] pz, int n, float width, float[] c, float from, float to) {
        fitBand(n);
        float[] a = bandAlpha, w = bandWidth;
        for (int i = 0; i < n; i++) {
            a[i] = Mth.lerp(n == 1 ? 0 : i / (float) (n - 1), from, to);
            w[i] = width;
        }
        ribbon(px, py, pz, n, a, w, c);
    }

    public void ribbon(Vec3[] points, float[] width, float[] c, float[] alpha) {
        int n = points.length;
        fitPoints(n);
        for (int i = 0; i < n; i++) {
            pointX[i] = points[i].x; pointY[i] = points[i].y; pointZ[i] = points[i].z;
        }
        ribbon(pointX, pointY, pointZ, n, alpha, width, c);
    }

    public void line(Vec3 a, Vec3 b, float width, float[] c, float alphaA, float alphaB) {
        ribbon(new Vec3[] {a, b}, width, c, alphaA, alphaB);
    }

    /** A jagged bolt from {@code a} to {@code b}; the same seed gives the same bolt. */
    public void bolt(Vec3 a, Vec3 b, int seed, float jitter, float width, float[] c, float alpha) {
        int segments = Math.max(4, (int) (a.distanceTo(b) * 2));
        Vec3 d = b.subtract(a);
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(d).normalize();
        int n = segments + 1;
        fitPoints(n);
        for (int i = 0; i <= segments; i++) {
            float k = i / (float) segments, taper = Mth.sin(k * Mth.PI);
            float ox = (hash(seed, i * 2) - 0.5F) * 2 * jitter * taper, oy = (hash(seed, i * 2 + 1) - 0.5F) * 2 * jitter * taper;
            // a + d k + side ox + up oy, summed in the order Vec3.add chained it.
            pointX[i] = a.x + d.x * k + side.x * ox + up.x * oy;
            pointY[i] = a.y + d.y * k + side.y * ox + up.y * oy;
            pointZ[i] = a.z + d.z * k + side.z * ox + up.z * oy;
        }
        even(pointX, pointY, pointZ, n, width * 3, c, alpha * 0.35F, alpha * 0.35F);
        even(pointX, pointY, pointZ, n, width, new float[] {Math.min(1, c[0] + 0.5F), Math.min(1, c[1] + 0.5F), Math.min(1, c[2] + 0.5F)}, alpha, alpha);
    }

    /** A spiral of {@code turns} round an upright axis from {@code base}, between two radii, as a ribbon. */
    public void helix(Vec3 base, float height, float r0, float r1, float turns, float phase, float width, float[] c, float alpha, int steps) {
        int n = steps + 1;
        fitPoints(n);
        fitBand(n);
        double[] x = pointX, y = pointY, z = pointZ;
        float[] a = bandAlpha, w = bandWidth;
        for (int i = 0; i <= steps; i++) {
            float k = i / (float) steps, ang = phase + k * turns * Mth.TWO_PI, r = Mth.lerp(k, r0, r1);
            x[i] = base.x + Mth.cos(ang) * r; y[i] = base.y + k * height; z[i] = base.z + Mth.sin(ang) * r;
            a[i] = alpha * Mth.sin(k * Mth.PI); w[i] = width;
        }
        ribbon(x, y, z, n, a, w, c);
    }

    // ------------------------------------------------------------------
    // Flat shapes
    // ------------------------------------------------------------------

    /** Two directions across the plane whose normal is {@code axis}. */
    private static Vec3[] basis(Vec3 axis) {
        Vec3 n = axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n) : new Vec3(0, 1, 0).cross(n);
        u = u.normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }

    public static final Vec3 UP = new Vec3(0, 1, 0);

    /** A soft band round a circle in the plane across {@code axis}, from one angle to another. */
    public void ring(Vec3 at, Vec3 axis, float radius, float width, float from, float to, float[] c, float alpha) {
        if (alpha <= 0.003F || radius <= 0) return;
        Vec3[] b = basis(axis);
        int n = Math.max(6, (int) Math.ceil(Math.abs(to - from) / Mth.TWO_PI * Math.min(96, 24 + radius * 6)));
        float in = Math.max(0, radius - width), outR = radius + width;
        for (int i = 0; i < n; i++) {
            float a0 = from + (to - from) * i / n, a1 = from + (to - from) * (i + 1) / n;
            double[] i0 = on(at, b, a0, in, corner[0]), m0 = on(at, b, a0, radius, corner[1]), o0 = on(at, b, a0, outR, corner[2]);
            double[] i1 = on(at, b, a1, in, corner[3]), m1 = on(at, b, a1, radius, corner[4]), o1 = on(at, b, a1, outR, corner[5]);
            quad(i0, m0, m1, i1, c, 0, alpha, alpha, 0);
            quad(m0, o0, o1, m1, c, alpha, 0, 0, alpha);
        }
    }

    public void ring(Vec3 at, float radius, float width, float[] c, float alpha) { ring(at, UP, radius, width, 0, Mth.TWO_PI, c, alpha); }

    private static double[] on(Vec3 at, Vec3[] b, float angle, float r) {
        return on(at, b, angle, r, new double[3]);
    }

    /** As {@link #on(Vec3, Vec3[], float, float)}, written into {@code into}. */
    private static double[] on(Vec3 at, Vec3[] b, float angle, float r, double[] into) {
        double cs = Mth.cos(angle) * r, sn = Mth.sin(angle) * r;
        into[0] = at.x + b[0].x * cs + b[1].x * sn; into[1] = at.y + b[0].y * cs + b[1].y * sn; into[2] = at.z + b[0].z * cs + b[1].z * sn;
        return into;
    }

    /** A filled disc across {@code axis}: {@code centre} alpha in the middle to {@code edge} at the rim. */
    public void disc(Vec3 at, Vec3 axis, float radius, float[] c, float centre, float edge) {
        if (Math.max(centre, edge) <= 0.003F || radius <= 0) return;
        Vec3[] b = basis(axis);
        int n = 32;
        for (int i = 0; i < n; i++) {
            double[] p0 = on(at, b, i * Mth.TWO_PI / n, radius, corner[0]), p1 = on(at, b, (i + 1) * Mth.TWO_PI / n, radius, corner[1]);
            v(at.x, at.y, at.z, c, centre); v(p0[0], p0[1], p0[2], c, edge); v(p1[0], p1[1], p1[2], c, edge);
        }
    }

    /** A soft radial bar on a plane: along {@code angle} from radius {@code r0} to {@code r1}. */
    public void spoke(Vec3 at, Vec3 axis, float angle, float r0, float r1, float width, float[] c, float alpha) {
        Vec3[] b = basis(axis);
        double[] p0 = on(at, b, angle, r0), p1 = on(at, b, angle, r1);
        line(new Vec3(p0[0], p0[1], p0[2]), new Vec3(p1[0], p1[1], p1[2]), width, c, alpha, alpha);
    }

    // ------------------------------------------------------------------
    // Shells and columns
    // ------------------------------------------------------------------

    /** Brightness over a shell, by its angles round (theta) and up (phi, 0 at the top). */
    public interface Pattern { float at(float theta, float phi); }
    public static final Pattern PLAIN = (theta, phi) -> 1;

    /** A hexagonal lattice over a shell: 1 on its seams, low inside the cells. */
    public static Pattern hexes(float cells, float seam, float inside) {
        return (theta, phi) -> {
            float u = theta * cells / Mth.TWO_PI * 2, w = phi * cells / Mth.PI * 1.15F;
            float qx = u - w * 0.5F, qy = w;
            float d = Math.min(edge(qx), Math.min(edge(qy), edge(qx + qy)));
            return d < seam ? 1 : inside;
        };
    }

    private static float edge(float v) { float f = v - (float) Math.floor(v); return Math.min(f, 1 - f); }

    /**
     * A see-through shell: brightest at its rim where you see it edge-on, faint where you look straight
     * through it. {@code top} to {@code bottom} are its angles from the top (PI for the full sphere, PI/2 for a dome).
     */
    public void shell(Vec3 at, float rx, float ry, float rz, float bottom, float[] c, float alpha, float face, Pattern pattern, float spin) {
        shell(at, rx, ry, rz, bottom, c, alpha, face, pattern, spin, 16, 36);
    }

    /** As above in {@code rows} by {@code cols} faces: more of them for one whose edge is seen whole against the sky. */
    public void shell(Vec3 at, float rx, float ry, float rz, float bottom, float[] c, float alpha, float face, Pattern pattern, float spin, int rows, int cols) {
        if (alpha <= 0.003F || rx <= 0) return;
        double[][] p = grid((rows + 1) * (cols + 1));
        float[] a = gridAlpha;
        for (int i = 0; i <= rows; i++) {
            float phi = bottom * i / rows;
            for (int j = 0; j <= cols; j++) {
                float theta = j * Mth.TWO_PI / cols + spin;
                float nx = Mth.sin(phi) * Mth.cos(theta), ny = Mth.cos(phi), nz = Mth.sin(phi) * Mth.sin(theta);
                double x = at.x + nx * rx, y = at.y + ny * ry, z = at.z + nz * rz;
                double vx = cx - x, vy = cy - y, vz = cz - z, l = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6;
                float facing = (float) Math.abs((nx * vx + ny * vy + nz * vz) / l);
                float rim = Mth.lerp(face, (1 - facing) * (1 - facing), 1);
                int k = i * (cols + 1) + j;
                p[k][0] = x; p[k][1] = y; p[k][2] = z;
                a[k] = alpha * Math.max(rim, 0.08F) * pattern.at(theta, phi);
            }
        }
        for (int i = 0; i < rows; i++)
            for (int j = 0; j < cols; j++) {
                int k0 = i * (cols + 1) + j, k1 = k0 + 1, k2 = k0 + cols + 2, k3 = k0 + cols + 1;
                quad(p[k0], p[k1], p[k2], p[k3], c, a[k0], a[k1], a[k2], a[k3]);
            }
    }

    public void sphere(Vec3 at, float radius, float[] c, float alpha) { shell(at, radius, radius, radius, Mth.PI, c, alpha, 0.1F, PLAIN, 0); }

    /** An open upright tube from {@code base}: alpha {@code low} at the foot to {@code high} at the top, twisted by {@code twist}. */
    public void tube(Vec3 base, float radius, float height, float[] c, float low, float high, Pattern pattern, float spin) {
        if (Math.max(low, high) <= 0.003F || radius <= 0) return;
        int rows = 8, cols = 32;
        for (int i = 0; i < rows; i++)
            for (int j = 0; j < cols; j++) {
                float t0 = j * Mth.TWO_PI / cols + spin, t1 = (j + 1) * Mth.TWO_PI / cols + spin;
                float h0 = i / (float) rows, h1 = (i + 1) / (float) rows;
                double[] p0 = corner[0], p1 = corner[1], p2 = corner[2], p3 = corner[3];
                p0[0] = base.x + Mth.cos(t0) * radius; p0[1] = base.y + h0 * height; p0[2] = base.z + Mth.sin(t0) * radius;
                p1[0] = base.x + Mth.cos(t1) * radius; p1[1] = base.y + h0 * height; p1[2] = base.z + Mth.sin(t1) * radius;
                p2[0] = base.x + Mth.cos(t1) * radius; p2[1] = base.y + h1 * height; p2[2] = base.z + Mth.sin(t1) * radius;
                p3[0] = base.x + Mth.cos(t0) * radius; p3[1] = base.y + h1 * height; p3[2] = base.z + Mth.sin(t0) * radius;
                float a0 = Mth.lerp(h0, low, high), a1 = Mth.lerp(h1, low, high);
                quad(p0, p1, p2, p3, c, a0 * pattern.at(t0, h0), a0 * pattern.at(t1, h0), a1 * pattern.at(t1, h1), a1 * pattern.at(t0, h1));
            }
    }

    /** A radius for each height, as a fraction (0 at the foot, 1 at the top). */
    public interface Profile { float at(float u); }

    /**
     * A see-through surface turned round an upright axis from {@code base}, {@code height} tall, its radius
     * from {@code profile}: brightest where you see it edge-on, like {@link #shell}, its alpha shaped by
     * {@code pattern} (theta round, and the height fraction for phi).
     */
    public void revolve(Vec3 base, float height, Profile profile, float[] c, float alpha, Pattern pattern) {
        if (alpha <= 0.003F || height <= 0) return;
        int rows = 22, cols = 40;
        double[][] p = grid((rows + 1) * (cols + 1));
        float[] a = gridAlpha;
        for (int i = 0; i <= rows; i++) {
            float u = i / (float) rows, r = profile.at(u);
            for (int j = 0; j <= cols; j++) {
                float theta = j * Mth.TWO_PI / cols, nx = Mth.cos(theta), nz = Mth.sin(theta);
                double x = base.x + nx * r, y = base.y + u * height, z = base.z + nz * r;
                double vx = cx - x, vy = cy - y, vz = cz - z, l = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6;
                float facing = (float) Math.abs((nx * vx + nz * vz) / l);
                int k = i * (cols + 1) + j;
                p[k][0] = x; p[k][1] = y; p[k][2] = z;
                a[k] = alpha * Math.max((1 - facing) * (1 - facing), 0.12F) * pattern.at(theta, u);
            }
        }
        for (int i = 0; i < rows; i++)
            for (int j = 0; j < cols; j++) {
                int k0 = i * (cols + 1) + j, k1 = k0 + 1, k2 = k0 + cols + 2, k3 = k0 + cols + 1;
                quad(p[k0], p[k1], p[k2], p[k3], c, a[k0], a[k1], a[k2], a[k3]);
            }
    }

    // ------------------------------------------------------------------
    // Solid things
    // ------------------------------------------------------------------

    private final float[] shadeOut = new float[3];

    private void litFace(double[] a, double[] b, double[] c, double[] d, float[] base, float alpha) {
        double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], wx = d[0] - a[0], wy = d[1] - a[1], wz = d[2] - a[2];
        double nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx, l = Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-9;
        float[] col = lit((float) (nx / l), (float) (ny / l), (float) (nz / l), base, shadeOut);
        quad(a, b, c, d, col, alpha, alpha, alpha, alpha);
    }

    /**
     * A shard: a {@code sides}-sided crystal from {@code base} to {@code tip}, widest a third of the way up, lit
     * by the sun. Drawn as a solid in the SOLID pass, or with {@code alpha} as glass in the others.
     */
    public void shard(Vec3 base, Vec3 tip, float radius, int sides, float twist, float[] c, float alpha) {
        Vec3 axis = tip.subtract(base);
        if (axis.lengthSqr() < 1e-6 || radius <= 0) return;
        Vec3[] b = basis(axis);
        Vec3 waist = base.add(axis.scale(0.3));
        double[] t = corner[2], s = corner[3];
        t[0] = tip.x; t[1] = tip.y; t[2] = tip.z;
        s[0] = base.x; s[1] = base.y; s[2] = base.z;
        for (int i = 0; i < sides; i++) {
            float a0 = twist + i * Mth.TWO_PI / sides, a1 = twist + (i + 1) * Mth.TWO_PI / sides;
            double[] w0 = on(waist, b, a0, radius, corner[0]), w1 = on(waist, b, a1, radius, corner[1]);
            litFace(w0, w1, t, t, c, alpha);
            litFace(w1, w0, s, s, c, alpha);
        }
    }

    /** A box turned by {@code yaw} about the vertical and tipped by {@code pitch}: a rock, a slab, a panel. */
    public void box(Vec3 at, float sx, float sy, float sz, float yaw, float pitch, float roll, float[] c, float alpha) {
        float cy0 = Mth.cos(yaw), sy0 = Mth.sin(yaw), cp = Mth.cos(pitch), sp = Mth.sin(pitch), cr = Mth.cos(roll), sr = Mth.sin(roll);
        double[][] corner = this.corner;
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? -sx : sx, y = (i & 2) == 0 ? -sy : sy, z = (i & 4) == 0 ? -sz : sz;
            float x1 = x * cr - y * sr, y1 = x * sr + y * cr;
            float y2 = y1 * cp - z * sp, z2 = y1 * sp + z * cp;
            float x3 = x1 * cy0 - z2 * sy0, z3 = x1 * sy0 + z2 * cy0;
            corner[i][0] = at.x + x3; corner[i][1] = at.y + y2; corner[i][2] = at.z + z3;
        }
        for (int[] f : BOX_FACES) litFace(corner[f[0]], corner[f[1]], corner[f[2]], corner[f[3]], c, alpha);
    }

    /** A box by its eight corners (x, then y, then z), for one that's been turned some way of its own. */
    public void hull(double[][] corners, float[] c, float alpha) { for (int[] f : BOX_FACES) litFace(corners[f[0]], corners[f[1]], corners[f[2]], corners[f[3]], c, alpha); }

    private static final int[][] BOX_FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};

    // ------------------------------------------------------------------
    // Sprites
    // ------------------------------------------------------------------

    /**
     * A textured card queued by {@link #sprite}: drawn right after the pass's own triangles, back to front, from its
     * sheet, full bright (Pyrokinesis's pixel flames, Trello #286). Corners are relative to the camera.
     */
    record Sprite(net.minecraft.resources.ResourceLocation sheet, float[] corners, float u0, float v0, float u1, float v1,
                  float alpha, double distance) {}
    final List<Sprite> sprites = new ArrayList<>();

    /**
     * An upright card from a sprite sheet: its foot at {@code base}, standing {@code height} along {@code axis} and
     * {@code width} across, turned about that axis to face the camera. Seen almost straight down its axis (a flame
     * thrown at the viewer), it turns to face the camera instead and stands up on screen, a little shorter. SOFT and GLOW
     * passes only; the blend is the pass's. UVs are fractions of the sheet, {@code v0} the top.
     */
    public void sprite(net.minecraft.resources.ResourceLocation sheet, Vec3 base, Vec3 axis, float width, float height,
                       float u0, float v0, float u1, float v1, float alpha) {
        if (pass == Pass.SOLID || alpha <= .003F || width <= .001F || height <= .001F) return;
        double ax = axis.x, ay = axis.y, az = axis.z, al = Math.sqrt(ax * ax + ay * ay + az * az);
        if (al < 1e-6) { ax = 0; ay = 1; az = 0; } else { ax /= al; ay /= al; az /= al; }
        double mx = base.x + ax * height * .5, my = base.y + ay * height * .5, mz = base.z + az * height * .5;
        double vx = cx - mx, vy = cy - my, vz = cz - mz, vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vl < 1e-4) return;
        vx /= vl; vy /= vl; vz /= vl;
        // Across: the axis crossed with the view.
        double rx = ay * vz - az * vy, ry = az * vx - ax * vz, rz = ax * vy - ay * vx, rl = Math.sqrt(rx * rx + ry * ry + rz * rz);
        // Facing the camera, upright on screen: world up (or north, looking straight down) taken across the view.
        double fux = 0, fuy = 1, fuz = 0;
        if (Math.abs(vy) > .95) { fuy = 0; fuz = 1; }
        double fx = fuy * vz - fuz * vy, fy = fuz * vx - fux * vz, fz = fux * vy - fuy * vx, fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= fl; fy /= fl; fz /= fl;
        double ux = vy * fz - vz * fy, uy = vz * fx - vx * fz, uz = vx * fy - vy * fx;
        double k = Mth.clamp((rl - .12) / .2, 0, 1);
        k = k * k * (3 - 2 * k);
        if (rl > 1e-6) { rx /= rl; ry /= rl; rz /= rl; } else { rx = fx; ry = fy; rz = fz; }
        // Blend across and up between the two ways of standing.
        double sx = fx + (rx - fx) * k, sy = fy + (ry - fy) * k, sz = fz + (rz - fz) * k, sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx /= sl; sy /= sl; sz /= sl;
        double tx = ux + (ax - ux) * k, ty = uy + (ay - uy) * k, tz = uz + (az - uz) * k, tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
        tx /= tl; ty /= tl; tz /= tl;
        double h = height * (.7 + .3 * k), w = width * .5;
        // Seen down its axis it stands up from the middle of where it would have been, not from its foot.
        double bx = base.x + (ax * height * .5 - tx * h * .5) * (1 - k) - cx;
        double by = base.y + (ay * height * .5 - ty * h * .5) * (1 - k) - cy;
        double bz = base.z + (az * height * .5 - tz * h * .5) * (1 - k) - cz;
        float[] corners = {
                (float) (bx - sx * w), (float) (by - sy * w), (float) (bz - sz * w),
                (float) (bx + sx * w), (float) (by + sy * w), (float) (bz + sz * w),
                (float) (bx + sx * w + tx * h), (float) (by + sy * w + ty * h), (float) (bz + sz * w + tz * h),
                (float) (bx - sx * w + tx * h), (float) (by - sy * w + ty * h), (float) (bz - sz * w + tz * h)};
        sprites.add(new Sprite(sheet, corners, u0, v0, u1, v1, Math.min(1, alpha), vl));
    }

    /** A real block queued by {@link #block}: drawn with its own model and texture once the SOLID pass is done. */
    record BlockPiece(BlockState state, double x, double y, double z, float sx, float sy, float sz, float yaw, float pitch, float roll) {}
    final List<BlockPiece> blocks = new ArrayList<>();

    /**
     * A real block, {@code 2 sx} by {@code 2 sy} by {@code 2 sz} (half sizes, like {@link #box}), centred on {@code at}
     * and turned the way {@link #box} turns: rock made of the ground it came from, wearing that ground's own texture.
     * SOLID pass only; it is drawn with the block's model right after the pass.
     */
    public void block(BlockState state, Vec3 at, float sx, float sy, float sz, float yaw, float pitch, float roll) {
        if (pass != Pass.SOLID || state == null || state.isAir() || sx <= .005F || sy <= .005F || sz <= .005F) return;
        blocks.add(new BlockPiece(state, at.x, at.y, at.z, sx, sy, sz, yaw, pitch, roll));
    }

    /**
     * An item drawn with its own model: {@code size} times its fixed (item frame) size, turned by {@code turn} about
     * {@code at}, after moving its model by {@code offset} (in its own units, after the size). Full bright if
     * {@code bright}, else lit where it is. SOLID pass only; drawn with the blocks, right after the pass.
     */
    public void item(net.minecraft.world.item.ItemStack stack, Vec3 at, org.joml.Quaternionf turn, float size, org.joml.Vector3f offset,
                     net.minecraft.world.item.ItemDisplayContext context, boolean bright) {
        if (pass != Pass.SOLID || stack == null || stack.isEmpty() || size <= .005F) return;
        items.add(new ItemPiece(stack, at.x, at.y, at.z, new org.joml.Quaternionf(turn), size, new org.joml.Vector3f(offset), context, bright));
    }

    record ItemPiece(net.minecraft.world.item.ItemStack stack, double x, double y, double z, org.joml.Quaternionf turn, float size,
                     org.joml.Vector3f offset, net.minecraft.world.item.ItemDisplayContext context, boolean bright) {}
    final List<ItemPiece> items = new ArrayList<>();

    // ------------------------------------------------------------------
    // Cloud
    // ------------------------------------------------------------------

    /** One lumpy billow of smoke, dust, fire or mist, shaded by {@code shade} (see {@link Shades}). */
    public void cloud(Vec3 at, float rx, float ry, float rz, int variant, float spin, float alpha, CloudMesh.Shade shade) {
        if (rx < 0.05F || alpha <= 0.003F) return;
        double distance = Math.sqrt((at.x - cx) * (at.x - cx) + (at.y - cy) * (at.y - cy) + (at.z - cz) * (at.z - cz));
        CloudMesh.puff(out, m, CloudMesh.detail(rx, distance), (float) (at.x - cx), (float) (at.y - cy), (float) (at.z - cz),
                rx, ry, rz, variant, spin, 1, alpha, (float) at.x, (float) at.y, (float) at.z, shade);
    }

    // ------------------------------------------------------------------

    /** A repeatable random number from 0 to 1. */
    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }

    public static float smooth(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** 0 to 1 over the first {@code in} ticks, 1 to 0 over the last {@code out} of {@code life}. */
    public static float fade(float age, float life, float in, float out) {
        return Mth.clamp(age / Math.max(in, 1e-3F), 0, 1) * Mth.clamp((life - age) / Math.max(out, 1e-3F), 0, 1);
    }
}
