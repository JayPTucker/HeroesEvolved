package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * The shadow that ran off after Turnabout. It makes for the nearest dark and stays there: it won't cross light, so friends
 * with torches can pen it in. Step on it and it is yours again; leave it, and it slinks back when it has had enough.
 */
public final class Runaway extends Casts.Cast {
    private Vec3 at, goal;
    private int left, still;
    private boolean lost;
    private Vec3 stood;

    Runaway(ServerPlayer p, int ticks) {
        super(p, NewPowers.SHADE);
        at = Shadows.fall(p).foot(); left = ticks; stood = p.position();
        pose(p, ArmPose.SHADE_SHADOWLESS, 30);
        show(p, Piece.SHADE_RUNS, at, at.add(0, 1, 0), 1, p);
        say(p, "shade.heroesevolved.ran");
        sound(p, at, SoundEvents.FOX_SCREECH, .3F, .5F);
        Marks.PARTED.on(p, 1, 40);
    }

    @Override protected boolean loose() { return true; }
    public Vec3 at() { return at; }

    @Override protected boolean tick() {
        if (!Umbra.UMBRA.spent(p)) return false;
        if (--left <= 0) { caught(false); return false; }
        still = p.position().distanceToSqr(stood) < .002 ? still + 1 : 0;
        stood = p.position();
        if (still >= 60 && has(p, "heel")) { caught(true); return false; }
        if (age > 10 && Math.hypot(at.x - p.getX(), at.z - p.getZ()) < ShadeGeometry.TREAD && Math.abs(at.y - p.getY()) < 1.6) { caught(true); return false; }
        run();
        if (age % 2 == 0) Marks.RUNAWAY.on(p, 1, 8, at);
        if (age % 20 == 0) Marks.PARTED.on(p, 1, 40);
        if (age % 8 == 0) sound(p, at, SoundEvents.WOOL_STEP, .3F, 1.6F);
        return true;
    }

    private void run() {
        boolean lit = Shadows.lit(level, at);
        if (lit) {
            if (goal == null || age % 10 == 0) { goal = Shadows.dark(level, at, 24); lost = goal == null; }
            if (goal == null) {
                // No dark to be had: away from them, and from under their feet (where it starts) the way it lay.
                Vec3 off = at.subtract(p.position()).multiply(1, 0, 1);
                goal = at.add((off.lengthSqr() < .04 ? Shadows.fall(p).along() : off.normalize()).scale(6));
            }
            // With nowhere to go it only dithers, and anyone running can catch it.
            step(goal.subtract(at).multiply(1, 0, 1), lost ? ShadeGeometry.RUNS * .6 : ShadeGeometry.RUNS);
            return;
        }
        // In the dark it keeps out of reach, and it won't cross light to do it.
        double near = Math.hypot(at.x - p.getX(), at.z - p.getZ());
        if (near > 7) return;
        Vec3 best = null;
        double most = near - .05;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a)), there = at.add(way.scale(1.2));
            double g = Shadows.ground(level, there.x, at.y, there.z, 1.05, 1.6);
            if (Double.isNaN(g) || Shadows.lit(level, new Vec3(there.x, g, there.z))) continue;
            double d = Math.hypot(there.x - p.getX(), there.z - p.getZ());
            if (d > most) { most = d; best = way; }
        }
        if (best != null) step(best, ShadeGeometry.RUNS * .85);
    }

    private void step(Vec3 way, double far) {
        if (way.lengthSqr() < .01) return;
        Vec3 next = at.add(way.normalize().scale(Math.min(far, way.length())));
        double g = Shadows.ground(level, next.x, at.y, next.z, 1.05, 3);
        if (!Double.isNaN(g)) at = new Vec3(next.x, g, next.z);
        else goal = null;
    }

    private void caught(boolean stepped) {
        Umbra.UMBRA.caught(p);
        Marks.RUNAWAY.off(p); Marks.PARTED.off(p);
        show(p, Piece.SHADE_CAUGHT, at, p.position(), 1, p);
        pose(p, stepped ? ArmPose.SHADE_STAMP : ArmPose.SHADE_LET_GO, 14);
        sound(p, at, SoundEvents.WOOL_PLACE, 1.2F, .5F);
        say(p, stepped ? "shade.heroesevolved.caught" : "shade.heroesevolved.slunk_back");
        if (stepped) Umbra.UMBRA.glow(p, .2);
    }
    @Override protected void end() { Marks.RUNAWAY.off(p); Marks.PARTED.off(p); }
}
