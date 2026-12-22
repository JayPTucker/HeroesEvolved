package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.RedshiftRunPose.Stride;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.on;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.RedshiftShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Redshift's moves (docs/redshift.md) on {@link RedshiftShapes}: what is pressed, thrown, turned and dragged. What stands
 * as long as the server says (the roads, their images and the light coming down them) is {@link RedshiftBody}. Every tick
 * and size here is {@link RedshiftGeometry}'s or the piece's own, which the server strikes by.
 */
final class RedshiftArt {
    /** Where something swung or dragged has been, for the smear it leaves. */
    private record Spot(Vec3 at, double when) {}
    private static final Map<Active, ArrayDeque<Spot>> TRAILS = new WeakHashMap<>();
    private static final float[] WIND = {.74F, .86F, .86F};

    private RedshiftArt() {}

    static void draw(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), way = norm(a.target().subtract(from));
        switch (a.piece()) {
            case RS_STRUCK -> land(c, from, way, t, a.scale(), a.seed());
            case RS_TURN -> turned(c, from, way, a.scale(), t);
            case RS_GUST -> gust(c, a, t);
            case RS_LINE -> line(c, a, t);
            case RS_ORBIT -> orbit(c, a, t);
            case RS_SWEEP -> sweep(c, a, t);
            case RS_FLING -> fling(c, a, t);
            case RS_AIM -> bunch(c, from, a.scale(), t / 12, new Vec3(1, 0, 0), 1 - smooth(9, 12, t));
            case RS_STOP -> stop(c, a, t);
            case RS_MEET -> meet(c, from, way, a.seed(), t);
            case RS_PULL -> pulled(c, a, t);
            case RS_LATE -> hole(c, from, way, a.scale(), t);
            case RS_CAUGHT -> caught(c, a, t);
            case RS_OPEN -> opened(c, a, t);
            case RS_GATHER -> gather(c, a, t);
            case RS_FRONT -> front(c, a, t);
            case RS_NEEDLE -> needle(c, a, t);
            case RS_STANDS -> stands(c, a, t);
            case RS_FLAT -> { land(c, from, way, t, .4F * a.scale() / .7F, 17); if (t < 12 && !c.solid()) c.ring(from.add(way.scale(.08 * t)), way, .15F + .09F * t, .08F, 0, TWO_PI, c.soft() ? TEAL : MINT, .9F * (1 - t / 12)); }
            case RS_BLAST -> blast(c, a, t);
            case RS_SLAM_WARN -> { float k = t / Math.max(1, a.seed()); bunch(c, from, a.scale(), k, new Vec3(1, 0, 0), .95F * (1 - smooth(1.1F, 1.5F, k))); if (!c.solid()) c.disc(from.add(0, .035, 0), UP, a.scale(), c.soft() ? RED_D : RED, (c.soft() ? .24F : .12F) * smooth(0, .7F, k) * (1 - smooth(1.1F, 1.4F, k)), 0); }
            case RS_SLAM -> slam(c, a, t);
            case RS_FELLED -> felled(c, a, t);
            case RS_BROKEN -> broken(c, a, t);
            case RS_TAKE -> take(c, a, t);
            case RS_SKIP -> skip(c, a, t);
            case RS_NOTE -> { for (int i = 0; i < 4; i++) { float e = t - i * 3; if (e > 0 && e < 14) { dring(c, from.add(way.scale(-.1 * e)), .3F + .2F * e, .1F, way, .75F * (1 - e / 14)); dring(c, from, .3F + .2F * e, .1F, way, .4F * (1 - e / 14), right(way)); } } }
            case RS_SHUTTER -> shutter(c, a, t);
            case RS_DOPPLER -> doppler(c, a, t);
            case RS_VANISH -> vanish(c, a, t);
            case RS_ESCAPE -> escape(c, a, t);
            case RS_LOADED -> loaded(c, a, t);
            case RS_SLOW -> slow(c, a, t);
            case RS_PAST_RED -> { if (t < 18) starbow(c, from, way, 1.15F + .16F * t, 1, 1 - t / 18, .3F); flash(c, from, 2.4F, HOT, .8F * Math.max(0, 1 - t / 7)); for (int i = 0; i < 3; i++) { float e = t - 2 * i; if (e > 0 && e < 18) dring(c, from.add(0, -.95, 0), .4F + .3F * e, .2F, way, .8F * (1 - e / 18)); } }
            case RS_EXPOSURE -> exposure(c, a, t);
            case RS_PHOTO -> photo(c, a, t);
            case RS_AWAY -> away(c, a, t);
            case RS_ROUND -> round(c, a, t);
            case RS_ULT_STAR -> star(c, a, t);
            case RS_ULT_LATE -> late(c, a, t);
            case RS_LATE_FRIEND -> lateFriend(c, a, t);
            case RS_ULT_RUN -> run(c, a, t);
            default -> {}
        }
    }

    // ---- Small tools

    private static LivingEntity body(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body ? body : null; }
    private static float[][] own(LivingEntity body) { return body == null ? plain() : RedshiftBody.bands(body); }
    private static float[][] plain() { float[][] out = new float[ROWS.length][]; java.util.Arrays.fill(out, new float[]{.6F, .58F, .56F}); return out; }

    /** Part of a circle on the ground, from {@code a0} round to {@code a1}. */
    private static Track arc(Vec3 centre, double r, double a0, double a1) {
        double sign = Math.signum(a1 - a0);
        return new Track() {
            @Override public Vec3 at(double s) { return RedshiftGeometry.round(centre, r, a0 + sign * s / r); }
            @Override public Vec3 way(double s) { double g = a0 + sign * s / r; return new Vec3(-Math.sin(g) * sign, 0, Math.cos(g) * sign); }
        };
    }
    /** Through points, one after another. */
    private static Track through(Vec3[] p, double[] far) {
        return new Track() {
            private int leg(double s) { int i = 1; while (i < p.length - 1 && far[i] < s) i++; return i; }
            @Override public Vec3 at(double s) { int i = leg(s); return p[i - 1].lerp(p[i], Math.clamp((s - far[i - 1]) / Math.max(1e-4, far[i] - far[i - 1]), 0, 1)); }
            @Override public Vec3 way(double s) { int i = leg(s); return norm(p[i].subtract(p[i - 1])); }
        };
    }
    /** The smear of a body that is moved rather than runs: where it has been these last {@code ticks}. */
    private static void smear(Canvas c, Active a, Vec3 feet, float t, double ticks, float[][] own, float strength, double tall) {
        ArrayDeque<Spot> trail = TRAILS.computeIfAbsent(a, k -> new ArrayDeque<>());
        if (c.solid() && (trail.isEmpty() || t - trail.getLast().when > .4 && trail.getLast().at.distanceToSqr(feet) > .02)) {
            trail.addLast(new Spot(feet, t));
            while (trail.size() > 40) trail.removeFirst();
        }
        while (!trail.isEmpty() && t - trail.getFirst().when > ticks) trail.removeFirst();
        if (c.solid() || trail.isEmpty()) return;
        java.util.List<Vec3> p = new java.util.ArrayList<>();
        for (Spot s : trail) if (p.isEmpty() || p.getLast().distanceToSqr(s.at) > .02) p.add(s.at);
        if (p.getLast().distanceToSqr(feet) > .01) p.add(feet);
        if (p.size() < 2) return;
        double[] far = new double[p.size()];
        for (int i = 1; i < far.length; i++) far[i] = far[i - 1] + p.get(i).distanceTo(p.get(i - 1));
        double len = far[far.length - 1];
        if (len < .3) return;
        if (tall >= 1.4) road(c, through(p.toArray(Vec3[]::new), far), 0, len, own, new Smear(strength, len, 0, 0, false));
        else {
            Vec3[] at = new Vec3[p.size()];
            float[] w = new float[at.length], al = new float[at.length];
            for (int i = 0; i < at.length; i++) { at[i] = p.get(i).add(0, tall * .5, 0); float k = i / (float) (at.length - 1); w[i] = (float) (.12 + .3 * tall * k); al[i] = strength * k * (c.soft() ? .6F : .5F) * (i == at.length - 1 ? .3F : 1); }
            c.ribbon(at, w, c.soft() ? RED_D : RED, al);
        }
    }
    /** Wind along a line, thrown forward in broad smears. */
    private static void wind(Canvas c, Vec3 at, Vec3 d, float e, float life, int n, float wide, float tall, float speed, float a, int seed) {
        if (c.solid() || e < 0 || e > life) return;
        Vec3 side = right(d);
        for (int i = 0; i < n; i++) {
            float x = speed * e * (.7F + .6F * hash(seed, i)) + 1.6F * hash(seed + 1, i) - .8F, z = (hash(seed + 2, i) - .5F) * wide, y = (hash(seed + 3, i) - .5F) * tall, len = 1 + 1.4F * hash(seed + 4, i), al = a * fade(e, life, 1.5F, life * .6F);
            Vec3 p = at.add(d.scale(x)).add(side.scale(z)).add(0, y, 0);
            c.ribbon(new Vec3[]{p.subtract(d.scale(len)), p, p.add(d.scale(len * .5))}, new float[]{.02F, .13F, .02F}, c.soft() ? WIND : MINT, new float[]{0, al * (c.soft() ? 1 : .55F), 0});
        }
    }

    // ---- Passes

    /** Something turned about, by a palm or by a road: its light pressed on the side it now goes to, red off the side it came from. */
    private static void turned(Canvas c, Vec3 at, Vec3 way, float size, float t) {
        flash(c, at, .55F * size + .25F, HOT, .8F * Math.max(0, 1 - t / 5));
        if (c.solid()) return;
        float out = easeOut(t / 8), gone = 1 - smooth(5, 16, t);
        for (int i = 0; i < 3; i++) { float e = t - i * 1.6F; if (e > 0 && e < 11) c.ring(at.add(way.scale(.16 * i + .05 * e)), way, (.18F + .09F * e) * (.7F + .5F * size), .1F, 0, TWO_PI, i == 0 ? c.soft() ? ROSE : HOT : TEAL, .85F * (1 - e / 11) * (1 - .25F * i)); }
        c.ribbon(new Vec3[]{at.subtract(way.scale((.4 + 1.6 * out) * size)), at.subtract(way.scale(.5 * size)), at}, new float[]{.02F, .16F * size, .1F * size}, c.soft() ? RED_D : RED, new float[]{0, .75F * gone, .5F * gone});
        c.ribbon(new Vec3[]{at, at.add(way.scale(.7 * out * size)), at.add(way.scale((.3 + 1.4 * out) * size))}, new float[]{.08F * size, .15F * size, .02F}, TEAL, new float[]{.5F * gone, .8F * gone, 0});
    }

    /** The wind a pass drags with it: it gets there after them. */
    private static void gust(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin()), way = norm(d);
        double far = d.length();
        int ticks = Math.max(1, a.seed()), n = Math.clamp((int) (far * .7), 2, 9);
        for (int i = 0; i < n; i++) {
            double s = far * (i + .5) / n;
            wind(c, a.origin().add(way.scale(s)), way, t - (float) (ticks * RedshiftGeometry.passed(s / far)) - 1, 10, 2, 1.5F, 1.4F, .42F, .3F * a.scale(), i * 7 + (int) (a.start() % 97));
        }
        if (c.solid()) chips(c, a.origin().add(0, -1, 0), way, t, 7, ground(c, a.origin().add(0, -1, 0)), (int) (a.start() % 311));
        Vec3 heel = a.origin().add(0, -.95, 0);
        for (int i = 0; i < 2; i++) { float e = t - i * 2; if (e > 0 && e < 11) dring(c, heel, .25F + .24F * e, .16F, way, .7F * (1 - e / 11)); }
    }

    /** Told where they mean to go: bends of light down the way, each gone as they go over it. */
    private static void line(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin().add(0, -1, 0), d = a.target().subtract(a.origin()), way = norm(d);
        double far = d.length();
        int ticks = Math.max(1, a.seed()), n = Math.clamp((int) (far / 1.5), 2, 18);
        for (int i = 0; i < n; i++) {
            double s = far * (i + .7) / n;
            float seen = smooth(0, 2, t - i * .12F), gone = t - (float) (ticks * RedshiftGeometry.passed(s / far));
            Vec3 at = from.add(way.scale(s));
            RedshiftBody.chevron(c, at, way, .75F * a.scale() + .1F, .8F * seen * (1 - smooth(-.5F, 2, gone)), i);
            if (gone > 0 && gone < 10 && i % 2 == 0) dring(c, at.add(0, .05, 0), .2F + .26F * gone, .13F, way, .6F * (1 - gone / 10));
        }
    }

    /** Going round somebody: rings tightening under them the way they are wound. */
    private static void orbit(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 o = a.at(c);
        int ticks = Math.max(1, Math.abs(a.seed()));
        float sign = Math.signum(a.seed()), k = Math.min(1, t / ticks), gone = 1 - smooth(ticks, ticks + 7, t), turn = sign * 2.6F * k * k * PI * 2;
        Vec3 way = new Vec3(Math.cos(turn), 0, Math.sin(turn));
        for (int i = 0; i < 3; i++) {
            float q = smooth(i * .16F, .5F + i * .16F, k);
            dring(c, o.add(0, .05 + .005 * i, 0), a.scale() * (1.12F - .28F * i * q - .1F * k), .12F + .05F * i, way, .7F * q * gone * (1 - .2F * i));
        }
        // Their own light is wound round them: three bands climbing, thrown out as they are let go.
        for (int j = 0; j < 3; j++) {
            Vec3[] p = new Vec3[13];
            float[] w = new float[13], al = new float[13];
            for (int i = 0; i < 13; i++) {
                float x = i / 12F, g = turn * 1.3F + j * TWO_PI / 3 - sign * x * 2.1F, r = a.scale() * (.62F + .1F * j) + 1.2F * smooth(ticks, ticks + 7, t);
                p[i] = o.add(Math.cos(g) * r, .35 + .5 * j + .2 * x, Math.sin(g) * r);
                w[i] = .02F + .13F * (1 - x); al[i] = (c.soft() ? .55F : .5F) * k * gone * (1 - x) * smooth(0, .12F, x);
            }
            c.ribbon(p, w, j == 1 ? c.soft() ? ROSE : HOT : c.soft() ? RED_D : RED, al);
        }
    }

    /** One hand down and once round, low: their leg as one smear. */
    private static void sweep(Canvas c, Active a, float t) {
        int in = RedshiftGeometry.SWEEP_HITS, end = RedshiftGeometry.SWEEP_TICKS;
        Vec3 o = a.origin(), f = a.facing();
        double from = Math.atan2(f.z, f.x), sign = a.seed() < 0 ? -1 : 1, k = Math.clamp((t - in + 1) / (end - in), 0, 1), r = a.scale();
        float gone = 1 - smooth(end, end + 10, t);
        if (c.solid()) { chips(c, o, f, t - in, 12, ground(c, o), (int) (a.start() % 401)); return; }
        double turn = k * TWO_PI;
        if (turn > .1) {
            float[][] own = own(body(c, a));
            for (int j = 0; j < 3; j++) {
                float y = .16F + .13F * j, rr = (float) r * (.97F - .1F * j), wide = .24F;
                int n = 40;
                Vec3 was = null, wasIn = null;
                float aWas = 0;
                float[] colWas = null;
                for (int i = 0; i <= n; i++) {
                    double back = i / (double) n * Math.min(turn, 4.6), g = from + sign * (turn - back);
                    float x = (float) (back / 4.6), al = gone * (1 - x) * smooth(0, .03F, x) * (c.soft() ? .62F : .42F) * (1 - .2F * j);
                    float[] col = mix(c.soft() ? own[2 + j] : TEAL, c.soft() ? RED_D : RED, smooth(.05F, .4F, x));
                    Vec3 p = o.add(Math.cos(g) * rr, y, Math.sin(g) * rr), q = o.add(Math.cos(g) * (rr - wide - .9 * (1 - x)), y - .05, Math.sin(g) * (rr - wide - .9 * (1 - x)));
                    if (was != null) vq(c, was, p, q, wasIn, colWas, col, col, colWas, aWas, al, 0, 0);
                    was = p; wasIn = q; aWas = al; colWas = col;
                }
            }
        }
        for (int i = 0; i < 3; i++) { float e = t - in - i * 2; if (e > 0 && e < 13) dring(c, o.add(0, .05, 0), (float) r * (.55F + .05F * e), .2F, new Vec3(Math.cos(from + sign * turn), 0, Math.sin(from + sign * turn)), .6F * (1 - e / 13) * (1 - .25F * i)); }
    }

    /** They keep their place and the foe goes round: a smear of it, and rings turning under the runner's heel. */
    private static void fling(Canvas c, Active a, float t) {
        LivingEntity foe = body(c, a);
        int round = Math.abs(a.seed());
        Vec3 o = a.origin();
        if (foe != null) {
            Vec3 at = foe.getPosition(c.partial), d = at.subtract(o).multiply(1, 0, 1);
            smear(c, a, at.add(0, Math.max(0, foe.getBbHeight() - 1.8) * .3, 0), t, t < round ? 7 : 6, plain(), .9F * (1 - smooth(round + 9, round + 15, t)), 1.8);
            if (!c.solid()) for (int i = 0; i < 3; i++) dring(c, o.add(0, .05, 0), .7F + .45F * i, .12F, level(d), .55F * smooth(1, 6, t) * (1 - smooth(round, round + 7, t)));
            float e = t - round;
            if (e > 0 && e < 9 && !c.solid()) { Vec3 v = foe.getDeltaMovement(); if (v.horizontalDistance() > .2) bow(c, at.add(level(v).scale(1.1)), level(v), .85F, 1.9F, .8F * (1 - e / 9)); }
        }
        if (t >= round && t < round + 12) { Vec3 v = foe == null ? a.facing() : level(foe.position().subtract(o)); wind(c, o.add(0, 1, 0), v, t - round, 11, 7, 1.8F, 1.4F, .6F, .32F, 41); if (c.solid()) chips(c, o, v, t - round, 10, ground(c, o), 43); }
    }

    // ---- Dead Stop

    /** The body has stopped; what it was pushing ahead of it hasn't. */
    private static void stop(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = a.facing();
        float k = a.scale();
        rush(c, at, way, t - 1, 5 + (int) (8 * k), ground(c, at), (int) (a.start() % 613));
        if (c.solid()) return;
        float go = 1.05F + .85F * t - .02F * t * t, f = 1 - smooth(2, 9 + 3 * k, t);
        bow(c, at.add(way.scale(go)), way, .9F + .07F * t, 2.1F, .75F * f * Math.min(1, k), 1 + .05F * t);
        for (int i = 0; i < 4; i++) { float e = t - 1 - i * 2; if (e > 0 && e < 14) dring(c, at.add(way.scale(.12 * e)).add(0, .05, 0), .3F + .24F * e * (.8F + .2F * k), .14F, way, .7F * (1 - e / 14) * (1 - .15F * i)); }
        // Where the heels dug in: two short marks, still hot.
        Vec3 side = right(way);
        for (int g = -1; g <= 1; g += 2) {
            Vec3 p = at.add(side.scale(.17 * g)).add(0, .03, 0), b = p.subtract(way.scale(.9 + .5 * k));
            vq(c, p.add(side.scale(.09)), b.add(side.scale(.05)), b.subtract(side.scale(.05)), p.subtract(side.scale(.09)), c.soft() ? ROSE : HOT, RED_D, RED_D, c.soft() ? ROSE : HOT, .7F * (1 - t / 22), 0, 0, .7F * (1 - t / 22));
        }
    }

    /** Going back for it: they and their light meet, and everything it was carrying is let go where they stand. */
    private static void meet(Canvas c, Vec3 at, Vec3 way, int images, float t) {
        float big = .75F + .06F * Math.min(9, Math.max(1, images));
        Vec3 feet = at.subtract(0, 1, 0);
        flash(c, at, (2 + .2F * t) * big, HOT, .85F * Math.max(0, 1 - t / 8), feet.y);
        flash(c, at, 4 * big, TEAL, .16F * Math.max(0, 1 - t / 14), feet.y);
        burst(c, feet, (.6F + 4.6F * easeOut(t / 13)) * big, 1.9F, Math.max(0, 1 - t / 14));
        for (int i = 0; i < 3; i++) { float e = t - i * 1.7F; if (e > 0 && e < 14) dring(c, feet.add(0, .06, 0), (.4F + .34F * e) * big, .24F, way, .85F * (1 - e / 14)); }
        if (c.solid()) chips(c, feet, way, t, 12, ground(c, feet), 91);
    }

    /** Drawn to a point by light that has gone round it. */
    private static void pulled(Canvas c, Active a, float t) {
        LivingEntity foe = body(c, a);
        Vec3 to = a.target().add(0, .06, 0), at = foe == null ? a.origin() : foe.getPosition(c.partial);
        if (foe != null) smear(c, a, at, t, 9, plain(), .5F * (1 - smooth(16, 24, t)), 1.8);
        if (c.solid()) return;
        for (int i = 0; i < 3; i++) { float k = Math.clamp((t - i * 3) / 13, 0, 1); if (k > 0 && k < 1) dring(c, to, lerp(easeIn(k) * .4F + .6F * k, 2.4F, .3F), .16F, level(to.subtract(at)), .6F * sin(PI * k)); }
    }

    /** A blow gone through light: the hole it left, closing. */
    private static void hole(Canvas c, Vec3 at, Vec3 way, float size, float t) {
        if (c.solid()) return;
        for (int i = 0; i < 2; i++) { float e = t - i * 2; if (e > 0 && e < 13) c.ring(at.add(way.scale(.1 * e)), way, (.16F + .055F * e) * size, .1F, 0, TWO_PI, c.soft() ? RED_D : i == 0 ? HOT : RED, .85F * (1 - e / 13)); }
        float a = Math.max(0, 1 - t / 9);
        for (int i = 0; i < 5; i++) {
            Vec3[] b = across(way);
            float g = i * TWO_PI / 5 + .4F;
            Vec3 o = on(at, b, g, .2 * size), out = on(at.add(way.scale((.5 + .16 * t) * size)), b, g, (.3 + .03 * t) * size);
            c.ribbon(new Vec3[]{o, o.lerp(out, .5), out}, new float[]{.05F, .1F, .02F}, c.soft() ? RED_D : RED, new float[]{.6F * a, .5F * a, 0});
        }
    }

    // ---- Wake

    /** Something caught in a wake: strung along behind on its own red smear. */
    private static void caught(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        Vec3 at = e.getPosition(c.partial);
        double speed = at.subtract(e.xo, e.yo, e.zo).length();
        smear(c, a, at, t, 9, plain(), .75F, e.getBbHeight() > 1.2 ? 1.8 : Math.max(.4, e.getBbHeight()));
        if (t < 9) { flash(c, at.add(0, e.getBbHeight() * .5, 0), .7F * a.scale() + .4F, HOT, .6F * Math.max(0, 1 - t / 5)); if (!c.solid()) dring(c, at.add(0, .05, 0), .3F + .16F * t, .14F, a.facing(), .8F * (1 - t / 9)); }
        // Light bent in round it while it is towed.
        if (!c.solid() && speed > .15) for (int i = 0; i < 2; i++) dring(c, at.add(0, .1 + i * .55 * e.getBbHeight(), 0), a.scale() * (.62F + .06F * sin(clock(c) * .7F + i)), .09F, level(at.subtract(e.xo, e.yo, e.zo)), .4F * (float) Math.min(1, speed));
    }

    /** A road left open: its two ends light up, and the light runs its length once to show the way it goes. */
    private static void opened(Canvas c, Active a, float t) {
        if (c.solid()) return;
        for (int end = 0; end < 2; end++) {
            Vec3 at = end == 0 ? a.origin() : a.target();
            float e = t - end * 8;
            if (e < 0) continue;
            for (int i = 0; i < 3; i++) { float q = e - i * 2.5F; if (q > 0 && q < 15) dring(c, at.add(0, .05, 0), end == 0 ? lerp(q / 15, 1.9F, .5F) : .5F + .11F * q, .16F, a.facing(), .8F * sin(PI * q / 15)); }
            flash(c, at.add(0, 1, 0), 1.3F, end == 0 ? HOT : TEAL, .4F * Math.max(0, 1 - e / 8));
        }
    }

    // ---- Bow Shock

    /** Light pressing up under the hands. */
    private static void gather(Canvas c, Active a, float t) {
        if (c.solid()) return;
        LivingEntity body = body(c, a);
        float k = smooth(0, Math.max(1, a.seed()), t), f = 1 - smooth(8, 10, t);
        Vec3 way = body == null ? a.facing() : level(body.getViewVector(c.partial)), feet = a.at(c).subtract(0, body == null ? 1 : 0, 0);
        boolean inside = body == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        bow(c, feet.add(way.scale(lerp(k, 2.6F, inside ? 1.9F : 1.15F))), way, Math.min(1.5F, a.scale() * .6F), 2.1F, (inside ? .5F : .95F) * k * f, lerp(k, 3.2F, .9F));
        for (int i = 0; i < 3; i++) dring(c, feet.add(way.scale(.9)).add(0, .05, 0), lerp(k, 1.8F - .3F * i, .6F), .1F, way, .5F * k * f);
    }

    /** Let go: it goes on without them, spreading, as wide as it takes foes off their feet. */
    private static void front(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin()), way = norm(d);
        double reach = d.length(), pace = Math.max(.2, a.seed() / 100.0), at = RedshiftGeometry.frontAt(t, pace, reach);
        float k = (float) (at / reach), half = a.scale(), f = smooth(0, 1, t) * (1 - smooth(.86F, 1, k));
        Vec3 p = a.origin().add(way.scale(at));
        if (c.solid()) { if (t < 20) for (int i = 0; i < 3; i++) chips(c, a.origin().add(way.scale(reach * (.2 + .3 * i))), way, t - (float) (reach * (.2 + .3 * i) / pace), 5, ground(c, a.origin().add(way.scale(reach * (.2 + .3 * i)))), 200 + i); return; }
        bow(c, p.add(way.scale(.35)), way, half * (.62F + .38F * smooth(0, .4F, k)), 2.2F + .7F * k, 1.05F * f * (.3F + .7F * smooth(1.5F, 6, (float) p.distanceTo(c.camera()))), 1 + 1.4F * k);
        for (int i = 0; i < 6; i++) {
            float e = t - i * 2;
            if (e <= 0 || e > 15) continue;
            dring(c, a.origin().add(way.scale(RedshiftGeometry.frontAt(i * 2, pace, reach))).add(0, .05, 0), half * (.45F + .05F * e), .16F, way, .55F * (1 - e / 15));
        }
        wind(c, a.origin().add(way.scale(at * .5)).add(0, 1.1, 0), way, t, 16, 6, half * 1.8F, 1.6F, (float) pace * .5F, .3F, 71);
    }

    /** The same squeezed to a point. */
    private static void needle(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 d = a.target().subtract(a.origin()), way = norm(d);
        double reach = d.length(), pace = Math.max(.2, a.seed() / 100.0), at = RedshiftGeometry.frontAt(t, pace, reach);
        float k = (float) (at / reach), f = 1 - smooth(.88F, 1, k);
        Vec3 p = a.origin().add(way.scale(at));
        for (int i = 0; i < 6; i++) c.ring(p.subtract(way.scale(.14 * i + .02 * i * i)), way, .12F + .11F * i, .07F + .02F * i, 0, TWO_PI, i == 0 ? c.soft() ? ROSE : HOT : i < 3 ? c.soft() ? TEAL : MINT : TEAL, (.95F - .13F * i) * f);
        Vec3 tail = a.origin().add(way.scale(Math.max(0, at - 7)));
        c.ribbon(new Vec3[]{tail, tail.lerp(p, .6), p}, new float[]{.02F, .2F, .06F}, c.soft() ? TEAL_D : TEAL, new float[]{0, .55F * f, .8F * f});
        c.ribbon(new Vec3[]{tail.lerp(p, .3), tail.lerp(p, .7), p}, new float[]{.01F, .07F, .03F}, c.soft() ? ROSE : HOT, new float[]{0, .7F * f, .8F * f});
        for (int i = 1; i < 6; i++) { double s = reach * i / 6; float e = t - (float) (s / pace); if (e > 0 && e < 12) c.ring(a.origin().add(way.scale(s)), way, .2F + .08F * e, .1F, 0, TWO_PI, c.soft() ? RED_D : RED, .6F * (1 - e / 12)); }
        flash(c, p, .7F, HOT, .6F * f);
    }

    /** Left standing: a wall of pressed light, both sides plain to see. */
    private static void stands(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 way = a.facing(), at = a.origin(), side = right(way);
        float life = a.seed(), f = smooth(0, 5, t) * (1 - smooth(life - 10, life, t)), half = a.scale();
        bow(c, at.add(way.scale(.3)), way, half, 2.7F, 1.05F * f, 1 + .12F * sin(clock(c) * .13F));
        for (int i = 0; i < 3; i++) dring(c, at.add(0, .05, 0), half * (.5F + .16F * i) + .04F * sin(clock(c) * .3F + i), .1F, way, .45F * f);
        // Rings lifting off its face, the way it sends a friend's shot.
        for (int i = 0; i < 2; i++) { float e = (clock(c) + i * 16) % 32; c.ring(at.add(way.scale(.4 + .035 * e)).add(side.scale(half * .4 * (i * 2 - 1))).add(0, 1.3, 0), way, .2F + .02F * e, .07F, 0, TWO_PI, TEAL, .5F * f * sin(PI * e / 32)); }
    }

    /** Point blank. */
    private static void blast(Canvas c, Active a, float t) {
        Vec3 way = a.facing(), from = a.origin(), feet = from.subtract(0, 1.1, 0);
        double at = RedshiftGeometry.frontAt(t * 1.6, 1.4, 4.2);
        float f = 1 - smooth(4, 12, t);
        flash(c, from, 1.6F, HOT, .85F * Math.max(0, 1 - t / 6), feet.y);
        if (c.solid()) { chips(c, feet, way, t, 12, ground(c, feet), 47); return; }
        bow(c, feet.add(way.scale(at + .4)), way, 1 + a.scale() * .45F * (float) (at / 4.2), 2.3F, 1.2F * f, 1.2F);
        for (int i = 0; i < 4; i++) { float e = t - i * 1.2F; if (e > 0 && e < 11) c.ring(from.add(way.scale(.3 + .34 * e)), way, .3F + .15F * e, .15F, 0, TWO_PI, i == 0 ? c.soft() ? ROSE : HOT : TEAL, .8F * (1 - e / 11) * (1 - .18F * i)); }
        wind(c, from, way, t, 12, 8, 1.8F, 1.6F, .5F, .35F, 57);
    }

    /** Everything carried, put down at once. */
    private static void slam(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float r = a.scale();
        flash(c, at.add(0, .9, 0), r * .62F, HOT, .85F * Math.max(0, 1 - t / 8), at.y);
        flash(c, at.add(0, .9, 0), r, TEAL, .14F * Math.max(0, 1 - t / 15), at.y);
        burst(c, at, .5F + (r + .3F) * easeOut(t / 13), 1.7F, Math.max(0, 1 - t / 15));
        for (int i = 0; i < 4; i++) { float e = t - i * 1.8F; if (e > 0 && e < 17) dring(c, at.add(0, .06, 0), .5F + r * .07F * e, .26F, a.facing(), .85F * (1 - e / 17) * (1 - .12F * i)); }
        if (c.solid()) for (int i = 0; i < 4; i++) { double g = i * PI / 2 + .4; chips(c, at.add(Math.cos(g) * .6, 0, Math.sin(g) * .6), new Vec3(Math.cos(g), 0, Math.sin(g)), t, 7, ground(c, at), 300 + i); }
    }

    // ---- Skills

    /** Off their feet: red light sliding round on the ground under them until they can stand. */
    private static void felled(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.at(c);
        float life = Math.max(8, a.seed()), f = smooth(0, 3, t) * (1 - smooth(life - 6, life, t)), g = clock(c) * .3F;
        for (int i = 0; i < 2; i++) c.ring(at.add(0, .05 + .01 * i, 0), UP, a.scale() * (.75F + .25F * i), .12F, g * (1 - 1.7F * i), g * (1 - 1.7F * i) + 3.9F, i == 0 ? c.soft() ? RED_D : RED : c.soft() ? ROSE : HOT, .6F * f);
        if (t < 10) dring(c, at.add(0, .06, 0), .4F + .16F * t, .18F, new Vec3(1, 0, 0), .8F * (1 - t / 10));
    }

    /** What they were about to do, broken before they did it: a ring over them, snapped in two. */
    private static void broken(Canvas c, Active a, float t) {
        LivingEntity foe = body(c, a);
        Vec3 at = foe == null ? a.origin() : foe.getPosition(c.partial).add(0, foe.getBbHeight() + .35, 0), eye = norm(c.camera().subtract(at));
        flash(c, at, .7F, HOT, .8F * Math.max(0, 1 - t / 5));
        if (c.solid()) return;
        float snap = easeOut((t - 3) / 9), f = 1 - smooth(9, 19, t), r = .24F + .12F * a.scale();
        Vec3[] b = across(eye);
        Vec3 side = eye.cross(UP).normalize();
        for (int g = -1; g <= 1; g += 2) {
            Vec3 o = at.add(side.scale(g * .3 * snap)).add(0, -.28 * snap * snap, 0);
            float turn = g * .9F * snap, from = (float) Math.atan2(side.scale(g).dot(b[1]), side.scale(g).dot(b[0]));
            c.ring(o, eye, r, .1F, from - 1.45F + turn, from + 1.45F + turn, g > 0 ? TEAL : c.soft() ? RED_D : RED, .95F * f);
        }
    }

    /** Its speed, taken: off the thing and into the hand. */
    private static void take(Canvas c, Active a, float t) {
        LivingEntity body = body(c, a);
        Vec3 from = a.origin(), to = a.target();
        if (body != null) to = AuroraShapes.hand(c, body, true);
        flash(c, from, .5F * a.scale() + .5F, RED, .6F * Math.max(0, 1 - t / 6));
        flash(c, to, .6F, HOT, .8F * fade(t - 5, 9, 1.5F, 6));
        if (c.solid()) return;
        Vec3 d = to.subtract(from), lift = right(d).scale(.35);
        for (int j = 0; j < 4; j++) {
            float k0 = Math.clamp((t - j * .7F - 4) / 6, 0, 1), k1 = easeOut(Math.clamp((t - j * .7F) / 6, 0, 1));
            if (k1 <= k0) continue;
            Vec3[] p = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            for (int i = 0; i < 9; i++) { float x = lerp(i / 8F, k0, k1); p[i] = from.add(d.scale(x)).add(lift.scale(sin(PI * x) * (j - 1.5))).add(0, .3 * sin(PI * x) * (j % 2), 0); w[i] = .03F + .1F * i / 8F; al[i] = .8F * (i / 8F); }
            c.ribbon(p, w, mix(c.soft() ? RED_D : RED, TEAL, k1), al);
        }
        for (int i = 0; i < 2; i++) { float e = t - i * 2; if (e > 0 && e < 11) c.ring(from, norm(d), (.7F - .05F * e) * a.scale() + .1F, .1F, 0, TWO_PI, c.soft() ? RED_D : RED, .8F * (1 - e / 11)); }
    }

    /** A foot on water. */
    private static void skip(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin().add(0, .03, 0), way = a.facing(), side = right(way);
        for (int i = 0; i < 3; i++) { float e = t - i * 2.4F; if (e > 0 && e < 13) dring(c, at, .25F + .19F * e, .1F, way, .7F * (1 - e / 13)); }
        float y = Math.max(.02F, .34F * t - .03F * t * t), f = Math.max(0, 1 - t / 12);
        for (int i = 0; i < 9; i++) { float g = (hash(5, i) - .5F) * 2.2F; Vec3 o = at.add(side.scale(g * (.2 + .06 * t))).add(way.scale(-.1 * t * hash(6, i))); c.ribbon(new Vec3[]{o, o.add(0, y * (.5 + .7 * hash(7, i)), 0)}, new float[]{.05F, .02F}, c.soft() ? new float[]{.86F, .94F, .97F} : MINT, new float[]{.6F * f * (c.soft() ? 1 : .3F), 0}); }
    }

    /** Someone's light caught mid-stride and shut in: an iris closing on them. */
    private static void shutter(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, a.bound(c) == null ? 0 : 1, 0), eye = norm(c.camera().subtract(at));
        flash(c, at, 1.3F * a.scale(), HOT, .8F * fade(t - 3, 8, .6F, 6));
        if (c.solid()) return;
        Vec3[] b = across(eye);
        float k = easeOut(t / 4), open = 1 - smooth(4, 13, t), r = a.scale() * lerp(k, 1.7F, .55F) + .1F * Math.max(0, t - 4);
        for (int i = 0; i < 6; i++) { float g = i * TWO_PI / 6 + 1.1F * k; c.ring(at, eye, r, .12F, g, g + .86F, i % 2 == 0 ? TEAL : c.soft() ? RED_D : RED, .85F * open); }
    }

    /** Who is coming and who is going, out to where they can be told: rings bunched and spread as far as it reaches. */
    private static void doppler(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin().subtract(0, .94, 0), look = level(c.camera().subtract(a.origin()));
        for (int i = 0; i < 5; i++) { float e = t - i * 2.4F; if (e > 0 && e < 20) dring(c, at, a.scale() * easeOut(e / 20) + .2F, .22F + .02F * e, look, .75F * (1 - e / 20) * (1 - .14F * i)); }
        // And back, with word of who is out there.
        for (int i = 0; i < 2; i++) { float e = t - 17 - i * 2; if (e > 0 && e < 11) dring(c, at, a.scale() * (1 - e / 11) + .3F, .3F, look, .6F * smooth(0, 3, e)); }
        for (int i = 0; i < 2; i++) { float e = t - i * 3; if (e > 0 && e < 9) dring(c, a.origin().add(0, .5, 0), .35F + .12F * e, .08F, look, .7F * (1 - e / 9)); }
    }

    /** Out of sight: their light goes on ahead red, and there is nobody under it. */
    private static void vanish(Canvas c, Active a, float t) {
        Vec3 way = a.facing(), feet = a.origin().subtract(0, 1, 0);
        LivingEntity body = body(c, a);
        if (body != null && t < 14) image(c, body, feet.add(way.scale(.09 * t)), yaw(way), new Stride(.3F, .8F, 0), -.35F - .05F * t, .9F * (1 - t / 14), true);
        if (c.solid()) return;
        for (int i = 0; i < 4; i++) { float e = t - i * 1.6F; if (e > 0 && e < 11) dring(c, feet.add(0, .1 + .5 * i, 0), lerp(e / 11, .85F, .2F), .1F, way, .7F * sin(PI * e / 11)); }
    }

    /** Round and round on the spot, then straight up out of it. */
    private static void escape(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        LivingEntity body = body(c, a);
        int laps = a.seed();
        float up = t - laps, gone = 1 - smooth(laps + 14, laps + 28, t), turn = .16F * t * t * .5F + .5F * t;
        if (c.solid()) {
            // So fast there are three of them on the ring at once.
            if (body != null && t < laps) for (int i = 0; i < 3; i++) { float g = turn + i * TWO_PI / 3; Vec3 p = RedshiftGeometry.round(at, .95, g), w = new Vec3(-Math.sin(g), 0, Math.cos(g)); image(c, body, p, yaw(w), new Stride(1, t + i, .7F), -.15F - .2F * i, .85F * smooth(1, 4, t), true); }
            if (up > 0) chips(c, at, a.facing(), up, 14, ground(c, at), 61);
            return;
        }
        if (t < laps + 4) road(c, arc(at, .95, turn - 5.4, turn), 0, .95 * 5.4, own(body), new Smear(.95F * smooth(0, 3, t) * (1 - smooth(laps, laps + 4, t)), 5.2, 0, 0, true));
        for (int i = 0; i < 3; i++) dring(c, at.add(0, .05, 0), 1 + .3F * i + .03F * t, .12F, RedshiftGeometry.round(Vec3.ZERO, 1, turn), .6F * smooth(0, 4, t) * (1 - smooth(laps, laps + 6, t)));
        if (up <= 0) return;
        double top = body == null ? a.target().y - at.y : Math.max(2, body.getPosition(c.partial).y - at.y);
        // The smear up the way they went: their own light turning red under them.
        road(c, Track.between(at, at.add(0, Math.max(top, .5), 0)), 0, Math.max(top, .5), own(body), new Smear(.85F * gone, top + 1, 0, 0, false));
        for (int i = 0; i < 9; i++) { double y = 2.3 * i + .6; if (y > top + .5) break; float e = up - (float) (9 * (1 - Math.sqrt(Math.max(0, 1 - Math.min(1, y / 20))))); if (e > 0 && e < 15) dring(c, at.add(0, y, 0), .4F + .13F * e, .16F, UP, .75F * (1 - e / 15), UP); }
        burst(c, at, .4F + 2.6F * easeOut(up / 11), 1.2F, Math.max(0, 1 - up / 12));
        flash(c, at.add(0, .8, 0), 1.8F, HOT, .7F * Math.max(0, 1 - up / 6), at.y);
    }

    /** Set running: light up the body from the ground. */
    private static void loaded(Canvas c, Active a, float t) {
        Vec3 at = a.at(c);
        flash(c, at.add(0, 1, 0), 1.2F, HOT, .5F * fade(t, 12, 1.5F, 9));
        if (c.solid()) return;
        for (int i = 0; i < 4; i++) { float e = t - i * 2.2F; if (e > 0 && e < 12) dring(c, at.add(0, .06 + .15 * e, 0), .85F - .025F * e, .11F, a.facing(), .8F * sin(PI * e / 12)); }
        for (int i = 0; i < 2; i++) { float e = t - i * 3; if (e > 0 && e < 14) dring(c, at.add(0, .05, 0), .3F + .2F * e, .16F, a.facing(), .6F * (1 - e / 14)); }
    }

    // ---- Slow Light

    /** Held back: the red goes out over the ground from where they stand, and stays on it. */
    private static void slow(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin().add(0, .06, 0), way = a.facing();
        float in = RedshiftGeometry.SLOW_IN;
        for (int i = 0; i < 4; i++) {
            float e = t - i * 1.6F;
            if (e <= 0 || e > in + 6) continue;
            float r = (float) RedshiftGeometry.SLOW * easeOut(e / in) + .3F, f = 1 - smooth(in * .5F, in + 6, e);
            c.ring(at, UP, r, .3F + .04F * r, 0, TWO_PI, c.soft() ? i == 0 ? RED_D : EMBER : RED, (c.soft() ? .75F : .5F) * f * (1 - .2F * i));
        }
        // And in round their own feet it is still their own light.
        for (int i = 0; i < 2; i++) { float e = t - i * 3; if (e > 0 && e < 16) dring(c, at, lerp(easeOut(e / 12), 2.6F, .75F), .16F, way, .8F * sin(PI * e / 16)); }
        flash(c, at.add(0, 1, 0), 1.6F, HOT, .4F * Math.max(0, 1 - t / 7), at.y);
    }

    // ---- Signatures

    /** The world dimmed inside a shutter: a dark dome behind everything and a dark floor. */
    private static void dim(Canvas c, Vec3 at, float r, float k) {
        if (!c.soft() || k <= .003F) return;
        c.disc(at.add(0, .02, 0), UP, r * 1.6F, DARK, .86F * k, .93F * k);
        int n = 40, rows = 10;
        Vec3 eye = c.camera().subtract(at);
        // Whoever is inside it has it all round them, overhead too.
        boolean inside = eye.lengthSqr() < r * r * .94;
        for (int i = 0; i < n; i++) for (int j = 0; j < rows; j++) {
            Vec3 p = dome(at, r, i, j, n, rows);
            // Only the far side: never between the eye and the picture.
            if (!inside && p.subtract(at).dot(eye) > .15 * r * eye.length()) continue;
            vq(c, p, dome(at, r, i + 1, j, n, rows), dome(at, r, i + 1, j + 1, n, rows), dome(at, r, i, j + 1, n, rows), DARK, DARK, DARK, DARK, .93F * k, .93F * k, .93F * k, .93F * k);
        }
    }
    private static Vec3 dome(Vec3 at, float r, int i, int j, int n, int rows) {
        double g = i * TWO_PI / n, e = j / (double) rows * PI / 2;
        return at.add(Math.cos(g) * Math.cos(e) * r, Math.sin(e) * r - .5, Math.sin(g) * Math.cos(e) * r);
    }

    /** The shutter: open, three seconds of dark, and shut. */
    private static void exposure(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = a.facing();
        float shut = RedshiftGeometry.SHUTTER, k = smooth(3, RedshiftGeometry.EXPOSE, t) * (1 - smooth(shut - 1, shut + .5F, t));
        dim(c, at, a.scale() * 1.75F, k);
        float click = Math.max(fade(t - 4, 5, .6F, 4), 1.2F * fade(t - shut, 7, .5F, 6));
        flash(c, at.add(0, 1.4, 0), a.scale() * .5F, HOT, .4F * click, at.y);
        if (!c.solid()) for (int i = 0; i < 3; i++) { float e = t - shut - i * 1.5F; if (e > 0 && e < 13) dring(c, at.add(0, .05, 0), 1.5F + a.scale() * .07F * e, .3F, way, .6F * (1 - e / 13)); }
        // Who it is has walked out of the edge of it, and stands with their back to it.
        LivingEntity body = body(c, a);
        if (body != null && c.solid() && t > shut * .62F && t < shut) image(c, body, body.getPosition(c.partial), body.getViewYRot(c.partial), 0, 0, 0, smooth(shut * .62F, shut * .8F, t), true, m -> {});
    }

    /** raise right, raise left, spread right, spread left, lean, leg right, leg left, roll: six blows, each caught in the middle. */
    private static final float[][] BLOWS = {{1.5F, -.5F, -.1F, 0, .35F, .7F, -.6F, 0}, {2.3F, .4F, 0, .5F, -.15F, .2F, -.4F, 0}, {.2F, 1.6F, 0, 0, .5F, -.6F, .6F, .25F},
            {-.6F, -.6F, .6F, .6F, -.35F, 1.55F, -.15F, 0}, {1.2F, 1.4F, .4F, .4F, .4F, .6F, -.8F, 0}, {1.7F, .2F, .35F, 0, .2F, .5F, -.5F, -.2F}};
    private static void blow(PlayerModel<?> m, int i) {
        float[] b = BLOWS[Math.floorMod(i, BLOWS.length)];
        m.rightArm.xRot = -b[0]; m.leftArm.xRot = -b[1];
        // Raised in front an arm opens by turning; hanging, by lifting out to the side.
        m.rightArm.yRot = b[0] > .8F ? b[2] : 0; m.rightArm.zRot = b[0] > .8F ? 0 : b[2] + .08F;
        m.leftArm.yRot = b[1] > .8F ? -b[3] : 0; m.leftArm.zRot = b[1] > .8F ? 0 : -b[3] - .08F;
        m.rightLeg.xRot = -b[5]; m.leftLeg.xRot = -b[6];
        m.head.xRot = -b[4] * .6F; m.head.yRot = 0;
        m.hat.copyFrom(m.head);
        BodyMotion.bend(m, BodyPose.torso(Math.toDegrees(b[4] * .85F), (i % 2 == 0 ? 1 : -1) * 16, 0));
    }

    /** One of the photographs: them, sharp and in their own colours, caught in the middle of a blow beside this foe. */
    private static void photo(Canvas c, Active a, float t) {
        LivingEntity body = body(c, a);
        int i = a.seed() & 15, taken = a.seed() >> 4 & 255, shut = a.seed() >> 12;
        Vec3 way = a.facing(), foe = a.origin(), at = foe.subtract(way.scale(.75 + .5 * a.scale())).add(right(way).scale(i % 2 == 0 ? .28 : -.24));
        float e = t - taken, open = smooth(taken - 2, taken, t);
        if (body == null) return;
        // Each snaps in out of a short smear, and is then perfectly still.
        if (e > -2 && t < shut) road(c, Track.between(at.subtract(way.scale(1.8)).subtract(right(way).scale(.5)), at), 0, 1.87, own(body), new Smear(.55F * open * (1 - .55F * smooth(4, 16, e)), 2, 0, 0, false));
        if (e >= 0 && t < shut + 1) image(c, body, at, yaw(way), 0, BLOWS[i % BLOWS.length][7], 0, 1, true, m -> blow(m, i));
        flash(c, chest(at), 1, HOT, .7F * fade(e, 5, .4F, 4), at.y);
        land(c, chest(foe).add(0, .1 * (i % 2), 0), way, t - shut, 1.1F, 200 + i * 11);
        // Then all of them are only light, and it goes home to them.
        float q = (t - shut) / 9;
        if (q > 0 && q < 1) { Vec3 to = body.getPosition(c.partial); image(c, body, at.lerp(to, easeIn(q)), yaw(to.subtract(at)), new Stride(1, q * 9 + i, 0), lerp(q, -.2F, 1), .8F * (1 - q), true); }
    }

    /** Off over the horizon, the other way. */
    private static void away(Canvas c, Active a, float t) {
        Vec3 way = a.facing(), from = a.origin();
        LivingEntity body = body(c, a);
        float k = Math.min(1, t / RedshiftGeometry.GONE);
        double far = 3.2 * RedshiftGeometry.GONE * k * k;
        if (far > .3) road(c, Track.between(from, from.add(way.scale(60))), Math.max(0, far - 34), far, own(body), Smear.of(1 - smooth(RedshiftGeometry.GONE - 2, RedshiftGeometry.GONE + 8, t), 22));
        if (c.solid()) { chips(c, from, way.scale(-1), t - 2, 12, ground(c, from), 67); return; }
        for (int i = 0; i < 5; i++) { float e = t - 2 - i * 2.4F; if (e > 0 && e < 13) dring(c, from.add(way.scale(3.2 * i * i * .5)).add(0, .05, 0), .3F + .3F * e, .18F, way, .75F * (1 - e / 13)); }
    }

    /** And in from the other side of the world: rings bunching on the line behind the foe, then the whole Starbow. */
    private static void round(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), home = a.target(), d = home.subtract(from), way = level(d);
        double len = d.length(), foe = len - Math.clamp(a.seed() / 10.0, 1, 24);
        int in = Math.max(4, (int) Math.ceil(len / 5.6));
        float arrive = RedshiftGeometry.ROUND - in, first = RedshiftGeometry.GONE + 4, e = t - arrive;
        Track track = Track.between(from, home);
        if (!c.solid()) {
            // The line itself, brighter the nearer it is to being run.
            float on = smooth(first, arrive, t) * (1 - smooth(arrive + in, arrive + in + 6, t));
            Vec3 side = right(way), p0 = track.at(foe).add(0, .035, 0), p1 = track.at(Math.max(0, foe - 24)).add(0, .035, 0);
            for (int j = 0; j < 2; j++) { double w = j == 0 ? a.scale() * .6 : a.scale() * .3; vq(c, p0.subtract(side.scale(w)), p1.subtract(side.scale(w)), p1.add(side.scale(w)), p0.add(side.scale(w)), TEAL, TEAL_D, TEAL_D, TEAL, .32F * on, 0, 0, .32F * on); }
            for (int i = 0; i < 9; i++) {
                float b = first + i * (arrive - first) * .09F, k = Math.clamp((t - b) / Math.max(1, arrive - b), 0, 1);
                if (k <= 0 || e > 2) continue;
                dring(c, track.at(Math.max(0, lerp(easeOut(k), foe - 20 + i * .6F, foe - .9F - .32F * i))).add(0, .055, 0), a.scale() * (.62F + .13F * (1 - k)), .15F, way, .85F * smooth(0, .15F, k));
            }
            flash(c, track.at(Math.max(0, foe - 24)).add(0, 1.1, 0), 1 + 5 * smooth(first + 8, arrive, t), MINT, .6F * smooth(first + 4, arrive, t) * (1 - smooth(arrive, arrive + 3, t)) * smooth(5, 14, (float) track.at(Math.max(0, foe - 24)).distanceTo(c.camera())));
        }
        if (e < 0) return;
        double s = len * Math.min(1, e / in);
        float f = 1 - smooth(in, in + 9, e);
        Vec3 at = track.at(s);
        // The road behind them is theirs already ({@code Road.step}); what is round them isn't.
        // Out of the runner's own eye it is a thin one, further off: at this speed a full one is a wall of teal.
        Minecraft mc = Minecraft.getInstance();
        boolean inside = mc.player != null && a.entity() == mc.player.getId() && mc.options.getCameraType().isFirstPerson();
        bow(c, at.add(way.scale(inside ? 3.4 : 1.2)), way, 1.6F, 2.8F, (inside ? .26F : 1.2F) * (1 - smooth(in, in + 3, e)));
        starbow(c, at.add(way.scale(.9 + .45 * Math.max(0, e - in))).add(0, 1.2, 0), way, 2.1F + .22F * Math.max(0, e - in), 1, 1.1F * f, .4F);
    }

    // ---- Supers

    /** A ring run so fast light can't get out of it. */
    private static void star(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        LivingEntity body = body(c, a);
        float r = a.scale(), in = RedshiftGeometry.STAR_IN, end = RedshiftGeometry.STAR_ENDS, out = t - end - 1, big = r * .9F, mid = 1.5F + r * .12F;
        float dark = smooth(in - 2, in + 14, t) * (1 - smooth(end + 1, end + 2.5F, t));
        double start = Math.atan2(a.target().z - o.z, a.target().x - o.x), turn = start + RedshiftGeometry.starTurn(t);
        Vec3 cc = o.add(0, mid, 0), eye = norm(c.camera().subtract(cc));
        boolean inside = c.camera().distanceTo(cc) < big * 1.05;
        if (t > 3 && t < in + 24) {
            double far = Math.min(r * 5.6, RedshiftGeometry.starTurn(t) * r);
            if (far > .3) road(c, arc(o, r, turn - far / r, turn), 0, far, own(body), Smear.of(1 - smooth(in + 8, in + 24, t), far));
            // Round and round so fast they are on it more than once.
            if (body != null && t > 6) for (int i = 0; i < 6; i++) { double g = turn - i * 1.02; if (RedshiftGeometry.starTurn(t) > i * 1.02 + .3) image(c, body, RedshiftGeometry.round(o, r, g), yaw(new Vec3(-Math.sin(g), 0, Math.cos(g))), new Stride(1, (float) (g * r * .72), .35F), -.12F * i, .95F * (1 - smooth(in + 4, in + 20, t)), true); }
        }
        if (c.soft() && dark > 0) {
            for (int j = 0; j < 3; j++) c.disc(o.add(0, .02 + .003 * j, 0), UP, r * .97F, DARK, .8F * dark, .4F * dark);
            int n = 40, m = 16;
            float[] black = {0, 0, .004F};
            if (!inside) for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
                Vec3 p = ball(cc, o.y, big, i, j, n, m);
                if (p.subtract(cc).dot(eye) < -.4 * big) continue;
                vq(c, p, ball(cc, o.y, big, i + 1, j, n, m), ball(cc, o.y, big, i + 1, j + 1, n, m), ball(cc, o.y, big, i, j + 1, n, m), black, black, black, black, .985F * dark, .985F * dark, .985F * dark, .985F * dark);
            }
        }
        // The ring of light: bright and teal where it comes toward the eye, red and dim where it goes away.
        if (!c.solid() && t > 3 && t < end + 4) {
            Vec3 face = level(c.camera().subtract(o));
            boolean soft = c.soft();
            float tall = 1.1F + 1.1F * smooth(4, 30, t), full = smooth(8, 24, t) * (1 - smooth(end, end + 3, t));
            int n = 96, rows = 9;
            Vec3[] was = new Vec3[rows + 1], now = new Vec3[rows + 1];
            float[] colWas = null, aWas = new float[rows + 1], aNow = new float[rows + 1];
            for (int i = 0; i <= n; i++) {
                double g = i * TWO_PI / n;
                float b = (float) (-Math.sin(g) * face.x + Math.cos(g) * face.z), near = (float) (Math.cos(g) * face.x + Math.sin(g) * face.z), w = smooth(0, .75F, Math.abs(b));
                float[] col = mix(soft ? new float[]{.82F, .3F, .56F} : HOT, b > 0 ? soft ? TEAL_D : TEAL : soft ? RED_D : RED, (b > 0 ? .85F : .95F) * w);
                float al = full * (.5F + .5F * Math.clamp(.5F + .8F * b, 0, 1)) * lerp(dark, 1, smooth(-.12F, .12F, near));
                for (int j = 0; j <= rows; j++) {
                    float st = .55F + .45F * sin(i % n / (float) n * TWO_PI * (3 + j % 4) + j * 2.1F + clock(c) * (.9F + .1F * (j % 3)));
                    double rr = r + .15 * Math.sin(j);
                    now[j] = o.add(Math.cos(g) * rr, .12 + tall * j / rows, Math.sin(g) * rr);
                    aNow[j] = .78F * al * sin(PI * j / rows) * st;
                }
                if (i > 0) for (int j = 0; j < rows; j++) vq(c, was[j], now[j], now[j + 1], was[j + 1], colWas, col, col, colWas, aWas[j], aNow[j], aNow[j + 1], aWas[j + 1]);
                Vec3[] p = was; was = now; now = p;
                float[] q = aWas; aWas = aNow; aNow = q;
                colWas = col;
            }
        }
        // The bright rim, always facing the eye.
        if (c.glow() && dark > 0 && !inside) {
            Vec3[] b = across(eye);
            Vec3 side = eye.cross(UP).normalize();
            int n = 96;
            Vec3 dWas = null;
            float[] colWas = null;
            float aWas = 0;
            for (int i = 0; i <= n; i++) {
                double g = i * TWO_PI / n;
                Vec3 d = on(Vec3.ZERO, b, g, 1);
                // The near side of the ring goes the way of the light coming round: teal to that side, red to the other.
                float q = -(float) d.dot(side), al = dark * (.62F + .38F * q) * smooth((float) (-mid / big) - .04F, (float) (-mid / big) + .12F, (float) d.y);
                float[] col = q > 0 ? mix(HOT, TEAL, .75F * q) : mix(HOT, RED, -.95F * q);
                if (i > 0) for (float[] k : new float[][]{{-.02F, .03F, .11F, 1}, {.02F, .14F, .4F, .42F}}) {
                    float r0 = big * (1 + k[0]), r1 = big * (1 + k[1]), r2 = big * (1 + k[2]);
                    vq(c, cc.add(dWas.scale(r0)), cc.add(dWas.scale(r1)), cc.add(d.scale(r1)), cc.add(d.scale(r0)), colWas, colWas, col, col, 0, k[3] * aWas, k[3] * al, 0);
                    vq(c, cc.add(dWas.scale(r1)), cc.add(dWas.scale(r2)), cc.add(d.scale(r2)), cc.add(d.scale(r1)), colWas, colWas, col, col, k[3] * aWas, 0, 0, k[3] * al);
                }
                dWas = d; colWas = col; aWas = al;
            }
        }
        if (out < 0) return;
        flash(c, o.add(0, 1.4, 0), r * 1.5F + .5F * out, HOT, Math.max(0, 1 - out / 8), o.y);
        flash(c, o.add(0, 1.4, 0), r * 2.4F, TEAL, .14F * Math.max(0, 1 - out / 15), o.y);
        for (int i = 0; i < 2; i++) { float e = out - i * 2.5F; if (e > 0) burst(c, o, 1 + (r * 1.9F) * easeOut(e / 18), 4.4F - i, 1.3F * Math.max(0, 1 - e / 18)); }
        if (out < 20) starbow(c, o.add(0, 1.6, 0), eye, 2 + .7F * out, 1, .9F * (1 - out / 20), .3F);
        for (int i = 0; i < 4; i++) { float e = out - i * 1.6F; if (e > 0 && e < 18) dring(c, o.add(0, .06, 0), .8F + r * .12F * e, .4F, new Vec3(1, 0, 0), .85F * (1 - e / 18)); }
    }
    private static Vec3 ball(Vec3 cc, double floor, float big, int i, int j, int n, int m) {
        double g = i * TWO_PI / n, p = j / (double) m * PI;
        return new Vec3(cc.x + Math.cos(g) * Math.sin(p) * big, Math.max(floor + .03, cc.y + Math.cos(p) * big), cc.z + Math.sin(g) * Math.sin(p) * big);
    }

    /** The team runs late: a ring to the edge of it. */
    private static void late(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        flash(c, o.add(0, 1.2, 0), 2.4F, HOT, .8F * Math.max(0, 1 - t / 8), o.y);
        burst(c, o, .6F + a.scale() * .95F * easeOut(t / 18), 1.4F, .8F * Math.max(0, 1 - t / 20));
        if (!c.solid()) for (int i = 0; i < 5; i++) { float e = t - i * 3; if (e > 0 && e < 24) dring(c, o.add(0, .055, 0), .4F + a.scale() * easeOut(e / 24), .26F, a.facing(), .8F * (1 - e / 24) * (1 - .12F * i)); }
    }

    /** One of them: their light is a step behind, and it is what gets hit. */
    private static void lateFriend(Canvas c, Active a, float t) {
        LivingEntity body = body(c, a);
        if (body == null || !body.isAlive()) return;
        float life = Math.max(10, a.seed()), on = smooth(0, 8, t) * (1 - smooth(life - 8, life, t));
        if (on <= 0) return;
        Vec3 feet = body.getPosition(c.partial), look = level(body.getViewVector(c.partial));
        ArrayDeque<Spot> been = TRAILS.computeIfAbsent(a, k -> new ArrayDeque<>());
        if (c.solid() && (been.isEmpty() || t - been.getLast().when >= .9)) { been.addLast(new Spot(feet, t)); while (been.size() > 12) been.removeFirst(); }
        Vec3 was = feet;
        for (Spot s : been) if (t - s.when >= 8) was = s.at;
        // Never under them: a step behind even when they stand.
        Vec3 back = feet.subtract(was).multiply(1, 0, 1), at = back.length() > .95 ? was : feet.subtract(look.scale(.95 * on)).add(0, was.y - feet.y, 0);
        float wob = 0;
        Vec3 struck = null, onward = look;
        for (Active hit : SetPieceClient.running(com.jayptucker.heroesevolved.styles.Piece.RS_LATE)) if (hit.entity() == a.entity()) { float w = fade(hit.age(c.partial), 9, .5F, 8); if (w > wob) { wob = w; struck = hit.origin(); onward = hit.facing(); } }
        Vec3 shaken = at.add(right(look).scale(.08 * wob * sin(clock(c) * 2.7F)));
        if (at.distanceToSqr(feet) > .05) road(c, Track.between(at, feet), 0, at.distanceTo(feet), own(body), new Smear(.85F * on, at.distanceTo(feet) + .4, 0, 0, true));
        float yaw = lerp(c.partial, body.yBodyRotO, body.yBodyRot);
        if (body instanceof net.minecraft.client.player.AbstractClientPlayer) image(c, body, shaken, yaw, 0, 0, -.32F, on, true, m -> {});
        if (!c.solid()) {
            float g = clock(c) * .2F;
            dring(c, at.add(0, .05, 0), .6F + .04F * sin(g + a.entity()), .12F, look, .55F * on);
            // Someone who isn't a player leaves only the shape of the light.
            if (!(body instanceof net.minecraft.client.player.AbstractClientPlayer)) for (int i = 0; i < 4; i++) dring(c, at.add(0, .25 + body.getBbHeight() * .24 * i, 0), body.getBbWidth() * .6F, .14F, look, .5F * on);
        }
    }

    /** Everybody: the bow gathers over the one who asks, and goes out to the edge of who hears it. */
    private static void run(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        flash(c, o.add(0, 1.2, 0), 3, HOT, .8F * Math.max(0, 1 - t / 9), o.y);
        burst(c, o, .6F + 6 * easeOut(t / 16), 2.2F, Math.max(0, 1 - t / 18));
        if (c.solid()) return;
        float k = smooth(0, 9, t);
        starbow(c, o.add(0, 1.2 + 1.6 * k, 0), norm(c.camera().subtract(o.add(0, 2, 0))), 1.2F + .5F * k + .12F * Math.max(0, t - 12), k, 1 - smooth(16, 32, t), .32F);
        for (int i = 0; i < 6; i++) { float e = t - i * 3; if (e > 0 && e < 30) dring(c, o.add(0, .055, 0), .4F + a.scale() * easeOut(e / 30), .3F, a.facing(), .8F * (1 - e / 30) * (1 - .1F * i)); }
    }
}
