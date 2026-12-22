package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A runner carried along a path planned for them ({@link Paths}): every Flyby, swing and way back. It gathers its speed
 * over the first of it and never slows, lays the road from the path itself, and leaves by running on.
 */
abstract class Pass extends Casts.Cast {
    protected Paths.Path path;
    protected int ticks;
    /** Where on the path this leg of it began, and the tick it began on. */
    private double from;
    private int began;
    /** Gathers its speed (a pass from standing) or has it already. */
    private boolean gathers;
    private int stuck;
    /** Where the pass has been these last ticks: the server hears of the body a few ticks late, so it is somewhere on this. */
    private final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>();
    private static final int TRAIL = 14;
    /** The way the last path ended. */
    private Vec3 out = Vec3.ZERO, ended;

    protected Pass(ServerPlayer p) { super(p, NewPowers.REDSHIFT); }

    /** Runs {@code path} at {@code pace} blocks a tick, from its beginning. */
    protected final void run(Paths.Path path, double pace, boolean gathers) {
        this.path = path; from = 0; began = age; this.gathers = gathers;
        ticks = Math.max(2, (int) Math.ceil(path.length() / pace));
    }

    protected final double along(double t) {
        double k = Math.clamp(t / ticks, 0, 1);
        return from + (path.length() - from) * (gathers ? RedshiftGeometry.pass(k) : k);
    }
    /** The tick (counted from this path's start) on which the pass has come {@code s} along it. */
    protected final int when(double s) {
        double k = (s - from) / Math.max(1e-6, path.length() - from);
        return (int) Math.round(ticks * (gathers ? RedshiftGeometry.passed(k) : k));
    }
    protected final int since() { return age - began; }

    @Override protected final boolean tick() {
        if (path == null) return waiting();
        int t = since();
        double a = along(t - 1), b = along(t);
        Vec3 now = path.at(a), next = path.at(b);
        // Something has hold of them, or put them somewhere else: a pass never drags a body back.
        trail.addLast(now);
        if (trail.size() > TRAIL) trail.removeFirst();
        boolean on = false;
        for (Vec3 was : trail) if (p.position().distanceToSqr(was) < 9) { on = true; break; }
        stuck = on ? 0 : stuck + 1;
        if (stuck > 3) return false;
        PowerCombos.glide(p, now, next);
        StyleMotion.cushion(p, 30);
        Run.feed(this, a, b);
        went(t, a, b);
        if (over()) return false;
        if (t < ticks) return true;
        out = path.way(path.length());
        ended = path.at(path.length());
        path = null;
        boolean more = arrived();
        ended = null;
        return more;
    }

    /** Before a path is set (a move finding out whether it was held). */
    protected boolean waiting() { return false; }
    /** It went from {@code a} to {@code b} along its path this tick. */
    protected void went(int t, double a, double b) {}
    /** The way they came out of it: the body itself is always a moment behind the path. */
    protected final Vec3 out() { return out.horizontalDistanceSqr() < .01 ? Run.way(p) : out.multiply(1, 0, 1).normalize(); }
    /** Where the next leg starts from: where the last one ended, when it just has, for the server's sight of the body is a step or two behind that. */
    protected final Vec3 here() { return ended == null ? p.position() : ended; }
    /** At the end of its path: true if it has set another. */
    protected boolean arrived() { return false; }

    /** Leaves at a run: {@code speed} blocks a tick {@code way}. */
    protected final void leave(Vec3 way, double speed) {
        Vec3 flat = way.multiply(1, 0, 1);
        if (flat.lengthSqr() < 1e-6) return;
        StyleMotion.push(p, flat.normalize().scale(speed).add(0, p.onGround() ? 0 : .08, 0));
    }
}
