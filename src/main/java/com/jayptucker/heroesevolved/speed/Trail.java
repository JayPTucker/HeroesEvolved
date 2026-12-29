package com.jayptucker.heroesevolved.speed;

import net.minecraft.world.phys.Vec3;

/**
 * Where somebody has just been, a point a tick, and how far back along it each one is. The server puts what they're pulling
 * along on it, and every client draws on its own copy of it, so what follows a runner goes round the corners they went round.
 */
public final class Trail {
    private static final int KEPT = 48;
    private final Vec3[] at = new Vec3[KEPT];
    /** How far they'd run altogether by each point. */
    private final double[] ran = new double[KEPT];
    private int head = -1, size;

    /** They're here now. Standing still adds nothing. */
    public void add(Vec3 p) {
        if (size > 0) {
            double step = p.distanceTo(at[head]);
            if (step < .02) return;
            head = (head + 1) % KEPT;
            ran[head] = ran[(head + KEPT - 1) % KEPT] + step;
        } else { head = 0; ran[0] = 0; }
        at[head] = p;
        size = Math.min(KEPT, size + 1);
    }
    /** A burst from one place to another in no time at all: the way between is part of it. */
    public void burst(Vec3 to) {
        if (size == 0) { add(to); return; }
        Vec3 from = at[head];
        int n = (int) Math.clamp(Math.ceil(from.distanceTo(to) / 2), 1, 16);
        for (int i = 1; i <= n; i++) add(from.lerp(to, i / (double) n));
    }
    public void clear() { size = 0; head = -1; }
    public boolean empty() { return size == 0; }
    public Vec3 last() { return size == 0 ? null : at[head]; }
    /** How much of it there is. */
    public double length() { return size < 2 ? 0 : ran[head] - ran[(head + KEPT - size + 1) % KEPT]; }

    /** How far they've run altogether, to the end of it: a mark on the ground is always the same number of these. */
    public double ran() { return size == 0 ? 0 : ran[head]; }

    /** The place {@code back} blocks behind them, as they ran it; past the end of it, the end of it. */
    public Vec3 at(double back) {
        if (size == 0) return null;
        double want = ran[head] - Math.max(0, back);
        for (int i = 0; i < size - 1; i++) {
            int b = (head + KEPT - i) % KEPT, a = (b + KEPT - 1) % KEPT;
            if (ran[a] <= want) return at[a].lerp(at[b], ran[b] - ran[a] < 1e-6 ? 1 : Math.clamp((want - ran[a]) / (ran[b] - ran[a]), 0, 1));
        }
        return at[(head + KEPT - size + 1) % KEPT];
    }
    /** Which way they were going there, level and one long; {@code or} if it can't be told. */
    public Vec3 way(double back, Vec3 or) {
        Vec3 a = at(back + 1.2), b = at(Math.max(0, back - .3));
        if (a == null || b == null) return or;
        Vec3 d = b.subtract(a).multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? or : d.normalize();
    }
    /** Where a thing {@code back} blocks behind them is: on the way they came, and swung wide of it on the outside of a turn. */
    public Vec3 towed(double back, Vec3 now) {
        Vec3 on = at(back);
        if (on == null) return null;
        Vec3 way = way(back, now);
        // How far they've turned since they were there, and which way.
        double turn = Math.atan2(way.x * now.z - way.z * now.x, way.x * now.x + way.z * now.z);
        double out = Math.clamp(-turn * back * WakeGeometry.SWING, -WakeGeometry.WIDEST, WakeGeometry.WIDEST);
        return on.add(-way.z * out, 0, way.x * out);
    }
}
