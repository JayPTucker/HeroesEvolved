package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.worldwalking.Waking;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * How Worldwalking wakes, drawn on the ticks of {@link Waking}: everything stops; the plan of the blade hangs before the
 * bearer; its nine pieces leave the heart one at a time and take their places in it, hilt to point; whole for the first
 * time since it broke, it comes down before them and goes once round; then its pieces hang about the seam it made, as
 * still as everything else. As the bearer gets to it the seam shuts and drags them together, and they split on each other:
 * one splinter for every monster in reach ({@link Waking#falls}), through it and stopped there, and the rest of them out
 * to where they hang all round, till the heart goes on and calls all of it home. The edge leads every stroke, and the blade
 * bows toward its edge, as Hiro's does.
 */
final class WorldwalkingWakeArt {
    private static final int PIECES = 9;
    /** How long it stands, and how broad; how much it bows; and how long it is as it goes round. */
    private static final double LONG = 2.15, BROAD = .15, BOWS = .05, SWUNG = 2.9;
    /** From the cut: it is raised before it, down after it, and has been round. */
    private static final float RAISED = -5, FALLS = -1, DOWN = 2, ROUND = 11;
    private static final float[] SHADE = {.42F, .47F, .58F};
    /** How many splinters each piece makes that are meant for nobody, how far they get, and how long the way home is. */
    private static final int EACH = 6;
    private static final double SPREAD = 8.5;
    private static final float BACK = 6;

    private WorldwalkingWakeArt() {}

    static void draw(Canvas c, Active a, float t) { if (a.seed() == Waking.STIR) stir(c, a, t); else waking(c, a, t); }

    /** A beat of what sleeps in them: a light under the skin, and the points of it pressing at the way out. */
    private static void stir(Canvas c, Active a, float t) {
        if (t > 15 || a.bound(c) instanceof LivingEntity body && ConjureArt.self(body)) return;
        Vec3 heart = WorldwalkingGreatArt.heart(c, a), ahead = ahead(c, a);
        float push = Math.max(sin(PI * unit(t, 0, 7)), .7F * sin(PI * unit(t, 6, 15)));
        if (c.glow()) { c.glow(heart, .5F, VIOLET, .75F * push); c.glow(heart, .2F, WHITE, .6F * push); }
        Vec3 side = ahead.cross(UP).normalize();
        for (int i = 0; i < 5; i++) {
            double turn = i * 1.26 + .5;
            Vec3 out = side.scale(Math.cos(turn)).add(0, Math.sin(turn), 0), way = norm(ahead.add(out.scale(.7)));
            sliver(c, heart.add(out.scale(.07)).subtract(way.scale(.08)), heart.add(out.scale(.07)).add(way.scale(.02 + .13 * push)), .026, null, push, STEEL);
        }
    }

    private static void waking(Canvas c, Active a, float t) {
        float cut = t - WAKE_CUT, on = cut - WAKE_ON;
        Entity body = a.bound(c);
        Vec3 way = way(a), heart = WorldwalkingGreatArt.heart(c, a), feet = body == null ? a.origin().add(0, -1.25, 0) : body.getPosition(c.partial);
        // (What is stopped stays where it is as they go through it.)
        still(c, a.origin().add(0, -1.25, 0), t, on);
        // The way out of them, open for as long as there is more of it to come.
        float wound = smooth(WAKE_OUT - 4, WAKE_OUT, t) * (1 - smooth(WAKE_OUT + 8 * WAKE_EACH + 2, WAKE_OUT + 8 * WAKE_EACH + 8, t));
        float tug = 0;
        for (int i = 0; i < PIECES; i++) { float s = t - WAKE_OUT - i * WAKE_EACH; if (s >= 0) tug = Math.max(tug, 1 - s / 4); }
        WorldwalkingGreatArt.wound(c, a, wound * (.62F + .38F * tug), clock(c));
        if (on >= 8.5F) { goesOn(c, heart, feet, on); return; }

        Pose at = pose(a.origin().add(0, -1.25, 0), way, cut);
        if (cut < ROUND) {
            plan(c, at, t);
            for (int i = 0; i < PIECES; i++) {
                float s = t - WAKE_OUT - i * WAKE_EACH;
                if (s < -3) continue;
                if (s < WAKE_FLY) { leaves(c, heart, ahead(c, a), at.on((i + .5) / PIECES), i, s); continue; }
                piece(c, at, i, s - WAKE_FLY);
            }
            whole(c, at, t);
            stroke(c, a, way, cut);
        }
        if (cut >= ROUND) {
            // Where Waking opens it: its target is that far ahead. It leans to their right.
            Vec3 mid = a.origin().add(way.scale(a.target().distanceTo(a.origin()))).add(0, .17, 0), side = way.cross(UP).normalize();
            if (cut < WAKE_SHUTS + WAKE_SPLITS) apart(c, a, way, mid, side, cut);
            if (cut >= WAKE_SHUTS) shuts(c, a, way, mid, side, cut - WAKE_SHUTS);
            if (cut >= WAKE_SHUTS + WAKE_SPLITS) { splinters(c, mid, side, heart, cut - WAKE_SHUTS - WAKE_SPLITS, on); struck(c, mid, side, heart, cut - WAKE_SHUTS, on); }
        }
        if (cut >= 0 && c.glow()) {
            // Round everything it reaches, on the ground.
            float k = cut / 13;
            if (k < 1) { c.ring(feet.add(0, .06, 0), UP, .8F + easeOut(k) * (float) (WAKE_CUTS - .8), .5F * (1 - .5F * k), 0, TWO_PI, VIOLET, .75F * (1 - k)); c.ring(feet.add(0, .07, 0), UP, .8F + easeOut(k) * (float) (WAKE_CUTS - .8), .12F, 0, TWO_PI, WHITE, .85F * (1 - k)); }
        }
        if (on >= 0) goesOn(c, heart, feet, on);
    }

    /** The last beat goes out over the ground, and past it nothing moves: time hangs broken in the air. */
    private static void still(Canvas c, Vec3 feet, float t, float on) {
        float k = t / 11;
        if (k < 1) {
            float r = .5F + (float) WAKE_REACH * k * (2 - k) * .6F, fa = 1 - k * k;
            if (c.soft()) c.ring(feet.add(0, .05, 0), UP, r, .7F, 0, TWO_PI, VIOLET_D, .4F * fa);
            else if (c.glow()) { c.ring(feet.add(0, .06, 0), UP, r, .6F, 0, TWO_PI, PALE, .5F * fa); c.ring(feet.add(0, .07, 0), UP, r, .1F, 0, TWO_PI, WHITE, .8F * fa); }
        }
        // Hung, so nothing in it turns: the same light on it all the while.
        float there = smooth(3, 9, t) * (1 - smooth(0, 5, on));
        stutter(c, feet, 5.4, .55F * there, 40, 23, 15, 3.4);
    }

    /** Where the blade is: its foot, the way it points and the way its edge faces, and its length. */
    private record Pose(Vec3 foot, Vec3 point, Vec3 edge, double length) {
        Vec3 on(double s) { return foot.add(point.scale(s * length)).add(edge.scale(BOWS * length * 4 * s * (1 - s))); }
    }
    private static Pose pose(Vec3 feet, Vec3 way, float cut) {
        Vec3 stands = feet.add(way.scale(1.15)).add(0, .55, 0), chest = feet.add(0, 1.3, 0);
        if (cut < RAISED) return new Pose(stands, UP, way, LONG);
        // Up over them, and down in front with the edge first.
        double up = Math.toRadians(90), high = Math.toRadians(128), low = Math.toRadians(-18);
        if (cut < DOWN) {
            float rise = smooth(RAISED, FALLS, cut), fall = unit(cut, FALLS, DOWN);
            double ang = lerp(fall * fall * (3 - 2 * fall), lerp(rise, up, high), low), length = lerp(rise, LONG, SWUNG);
            Vec3 d = way.scale(Math.cos(ang)).add(0, Math.sin(ang), 0), e = way.scale(Math.sin(ang)).add(0, -Math.cos(ang), 0);
            return new Pose(stands.lerp(chest.add(d.scale(.75)), rise), d, e, length);
        }
        float k = easeOut(unit(cut, DOWN, ROUND));
        double turn = k * Math.PI * 2, slope = lerp(k, low, .06) + .12 * Math.sin(turn);
        Vec3 side = UP.cross(way).normalize(), flat = way.scale(Math.cos(turn)).add(side.scale(Math.sin(turn))), d = flat.scale(Math.cos(slope)).add(0, Math.sin(slope), 0);
        return new Pose(chest.add(d.scale(.75)), d, way.scale(-Math.sin(turn)).add(side.scale(Math.cos(turn))), SWUNG);
    }

    /** The light a stroke leaves behind it. */
    private static void stroke(Canvas c, Active a, Vec3 way, float cut) {
        Vec3 chest = a.origin().add(0, .05, 0);
        float fade = 1 - smooth(ROUND - 3, ROUND + 2, cut);
        if (cut > FALLS && cut < DOWN + 4) {
            float k = unit(cut, FALLS, DOWN);
            WorldwalkingGreatArt.sheet(c, chest, way, UP, Math.toRadians(128), lerp(k * k * (3 - 2 * k), Math.toRadians(128), Math.toRadians(-18)), .9, .75 + SWUNG, 1 - smooth(DOWN, DOWN + 4, cut));
        }
        if (cut > DOWN && fade > 0) {
            double to = easeOut(unit(cut, DOWN, ROUND)) * Math.PI * 2;
            WorldwalkingGreatArt.sheet(c, chest.add(0, .05, 0), way, UP.cross(way).normalize(), Math.max(0, to - 4.4), to, .9, .75 + SWUNG, fade);
        }
    }

    /** The plan of it, in thin light: its outline, growing from the hilt, and where each piece of it goes. */
    private static void plan(Canvas c, Pose at, float t) {
        float grown = smooth(5, WAKE_OUT + 2, t), gone = 1 - smooth(WAKE_OUT + 8 * WAKE_EACH + WAKE_FLY, WAKE_OUT + 8 * WAKE_EACH + WAKE_FLY + 6, t);
        if (c.solid() || grown <= .01F || gone <= .01F) return;
        int n = 12;
        for (int side = -1; side <= 1; side += 2) {
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n * grown;
                line[i] = at.on(s).add(at.edge.scale(side * broad(s)));
                w[i] = c.soft() ? .02F : .035F; al[i] = (c.soft() ? .5F : .6F) * gone * (.8F + .2F * sin(i * 1.3F));
            }
            c.ribbon(line, w, c.soft() ? VIOLET_D : PALE, al);
        }
        for (int i = 1; i < PIECES; i++) {
            double s = i / (double) PIECES;
            if (s > grown || t > WAKE_OUT + i * WAKE_EACH + WAKE_FLY) continue;
            c.ribbon(new Vec3[]{at.on(s).add(at.edge.scale(broad(s))), at.on(s + .02).subtract(at.edge.scale(broad(s)))}, c.soft() ? .016F : .025F, c.soft() ? VIOLET_D : PALE, .35F * gone, .35F * gone);
        }
        if (c.glow()) c.glow(at.on(.5 * grown), 1.1F, VIOLET, .16F * grown * gone);
    }
    /** Half its breadth at {@code s} of its length: even, and drawn in to the point over its last piece. */
    private static double broad(double s) { double end = 1 - 1.0 / PIECES; return BROAD * .5 * (s < end ? 1 - .15 * s : (1 - .15 * s) * Math.sqrt(Math.max(0, (1 - s) / (1 - end)))); }

    /** One of them comes out of the heart and goes to its place. */
    private static void leaves(Canvas c, Vec3 heart, Vec3 ahead, Vec3 to, int i, float s) {
        Vec3 side = ahead.cross(UP).normalize().scale(i % 2 == 0 ? 1 : -1);
        if (s < 0) {
            // Pressing out first, slowly.
            float k = (s + 3) / 3;
            sliver(c, heart.subtract(ahead.scale(.12)), heart.add(ahead.scale(.02 + .26 * k * k)), .05, side, k, STEEL);
            return;
        }
        Vec3 from = heart.add(ahead.scale(.2)), via = heart.add(ahead.scale(.55)).add(side.scale(.75 + .06 * i)).add(0, .35 + .05 * i, 0);
        float k = s / WAKE_FLY, e = k * k * (3 - 2 * k);
        fly(c, q -> bez(from, via, to, q), Math.clamp(.04F + .96F * e, .001F, .999F), 1.9F);
        if (c.glow()) { c.glow(heart, .6F, WHITE, .7F * (1 - s / 3)); c.glow(heart, .9F, VIOLET, .55F * (1 - s / 5)); }
    }

    /** One piece in its place, {@code s} ticks after it got there: steel, dark at the back and white at the edge, and the light in the crack below it. */
    private static void piece(Canvas c, Pose at, int i, float s) {
        double from = i / (double) PIECES, to = (i + 1.0) / PIECES;
        Vec3 flat = at.point.cross(at.edge).normalize();
        int parts = i == PIECES - 1 ? 4 : 1;
        // It overshoots a hair, and settles.
        double jar = s < 4 ? .035 * Math.cos(s * 1.6) * (1 - s / 4) : 0;
        Vec3 off = at.edge.scale(jar);
        if (c.solid()) for (int j = 0; j < parts; j++) {
            double s0 = from + (to - from) * j / parts + (j == 0 && i > 0 ? .004 : 0), s1 = from + (to - from) * (j + 1) / parts;
            Vec3 p0 = at.on(s0).add(off), p1 = at.on(s1).add(off);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 th = flat.scale(side * .02);
                Vec3 back0 = p0.subtract(at.edge.scale(broad(s0))), back1 = p1.subtract(at.edge.scale(broad(s1))), edge0 = p0.add(at.edge.scale(broad(s0))), edge1 = p1.add(at.edge.scale(broad(s1)));
                Vec3 r0 = p0.subtract(at.edge.scale(broad(s0) * .35)).add(th), r1 = p1.subtract(at.edge.scale(broad(s1) * .35)).add(th), h0 = p0.add(at.edge.scale(broad(s0) * .45)).add(th.scale(.55)), h1 = p1.add(at.edge.scale(broad(s1) * .45)).add(th.scale(.55));
                facet(c, side, back0, back1, r1, r0, SHADE); facet(c, side, r0, r1, h1, h0, STEEL); facet(c, side, h0, h1, edge1, edge0, WHITE);
            }
        }
        Vec3 joint = at.on(from).add(off), mid = at.on((from + to) / 2).add(off);
        float flash = Math.max(0, 1 - s / 5);
        if (c.soft()) c.ribbon(new Vec3[]{joint.add(at.edge.scale(broad(from))), joint.subtract(at.edge.scale(broad(from)))}, .018F + .03F * flash, VIOLET, .8F, .8F);
        if (!c.glow()) return;
        c.ribbon(new Vec3[]{joint.add(at.edge.scale(broad(from) * 1.15)), joint.subtract(at.edge.scale(broad(from) * 1.15))}, .035F + .09F * flash, flash > .3F ? WHITE : VIOLET, .7F, .7F);
        c.glow(mid, .3F + .35F * flash, VIOLET, .16F + .5F * flash); c.glow(mid, .3F, WHITE, .6F * flash);
        shatterless(c, joint, at.edge, s);
    }
    private static void facet(Canvas c, int side, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] col) { if (side > 0) face(c, p0, p1, p2, p3, col); else face(c, p3, p2, p1, p0, col); }
    /** Sparks off the seam as it shuts. */
    private static void shatterless(Canvas c, Vec3 at, Vec3 edge, float s) {
        if (s > 6) return;
        for (int i = 0; i < 5; i++) {
            Vec3 out = new Vec3(hash(i, 3) - .5, .7 * hash(i, 5) - .1, hash(i, 7) - .5).add(edge.scale(.4 * (hash(i, 9) - .5))).normalize();
            Vec3 p = at.add(out.scale(.08 + .11 * s)).add(0, -.008 * s * s, 0);
            c.ribbon(new Vec3[]{p, p.subtract(out.scale(.1))}, .014F, WHITE, .8F * (1 - s / 6), 0);
        }
    }

    /** All of it there: a sheen runs up it from the hilt, and it is drawn by its own light as it swings. */
    private static void whole(Canvas c, Pose at, float t) {
        float run = t - (WAKE_OUT + 8 * WAKE_EACH + WAKE_FLY);
        if (run < 0 || !c.glow()) return;
        float s = run / 4;
        if (s < 1.1F) { Vec3 p = at.on(Math.min(1, s)); c.glow(p, .5F, WHITE, .9F * (1 - .5F * s)); c.ribbon(new Vec3[]{p.add(at.edge.scale(.2)), p.subtract(at.edge.scale(.2))}, .1F, WHITE, .8F, .8F); }
        int n = 9;
        Vec3[] edge = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        float k = smooth(0, 5, run);
        for (int i = 0; i <= n; i++) { double q = i / (double) n; edge[i] = at.on(q).add(at.edge.scale(broad(q))); w[i] = .05F; al[i] = .75F * k; }
        c.ribbon(edge, w, PALE, al); c.ribbon(edge, scaled(w, .35F), WHITE, al);
        c.glow(at.on(.95), .35F, WHITE, .5F * k);
    }

    /** It comes apart again: its pieces hang round the seam they cut, points out, dead still; they shiver as it begins to draw in, and it drags them together as it shuts. */
    private static void apart(Canvas c, Active a, Vec3 way, Vec3 mid, Vec3 side, float cut) {
        Pose last = pose(a.origin().add(0, -1.25, 0), way, ROUND);
        float shiver = smooth(WAKE_SHUTS - 6, WAKE_SHUTS, cut), shut = unit(cut, WAKE_SHUTS, WAKE_SHUTS + WAKE_SPLITS);
        shut *= shut;
        for (int i = 0; i < PIECES; i++) {
            double turn = (i + .5) / PIECES * Math.PI * 2;
            Vec3 out = side.scale(Math.cos(turn) * .62).add(0, Math.sin(turn), 0), place = mid.add(side.scale(Math.cos(turn) * 1.55)).add(0, Math.sin(turn) * 2.35, 0).add(way.scale(-.12 * (i % 3)));
            Vec3 from = last.on((i + .5) / PIECES);
            float k = unit(cut, ROUND + i * .35F, ROUND + 6 + i * .35F), e = 1 - (1 - k) * (1 - k);
            if (k < 1) { fly(c, q -> arc(from, place, .5, q), Math.clamp(e, .001F, .999F), 1.9F); continue; }
            Vec3 at = place.lerp(meets(mid, side, i), shut).add(new Vec3(sin(cut * 5.1F + i), cos(cut * 6.3F + 2 * i), sin(cut * 4.7F + 3 * i)).scale(.045 * shiver)), d = norm(out.lerp(lean(side), shut));
            sliver(c, at.subtract(d.scale(.2)), at.add(d.scale(.3)), .085, d.cross(way), 1, STEEL);
            if (!c.glow()) continue;
            c.glow(at, .4F, VIOLET, .5F * shiver);
            // Held to it by the light between them, which tightens.
            if (shiver > .02F) c.ribbon(new Vec3[]{at, meets(mid, side, i)}, .03F + .03F * shut, VIOLET, .7F * shiver, .2F * shiver);
        }
    }
    /** The way the seam runs, and where on it each piece is dragged to. */
    private static Vec3 lean(Vec3 side) { return UP.add(side.scale(.35)).normalize(); }
    private static Vec3 meets(Vec3 mid, Vec3 side, int i) { return mid.add(lean(side).scale(Math.sin((i + .5) / PIECES * Math.PI * 2) * 1.9)); }

    /** Shut: a line of light where it was, thin as an edge, that everything breaks on; and what is left of the glass. */
    private static void shuts(Canvas c, Active a, Vec3 way, Vec3 mid, Vec3 side, float s) {
        float split = s - WAKE_SPLITS;
        Vec3 up = lean(side), floor = a.origin().add(way.scale(a.target().distanceTo(a.origin()))).add(0, -1.18, 0);
        if (c.glow()) {
            float in = unit(s, 0, WAKE_SPLITS), out = 1 - smooth(0, 7, split);
            double half = 2.5 * (1 - .25 * in) * (.35 + .65 * out);
            Vec3[] line = {mid.subtract(up.scale(half)), mid.subtract(up.scale(half * .5)), mid, mid.add(up.scale(half * .5)), mid.add(up.scale(half))};
            float w = split < 0 ? .1F + .18F * in : .28F * out;
            c.ribbon(line, new float[]{.02F, w, w * 1.3F, w, .02F}, VIOLET, new float[]{0, .8F * out, out, .8F * out, 0});
            c.ribbon(line, new float[]{.01F, w * .35F, w * .45F, w * .35F, .01F}, WHITE, new float[]{0, out, out, out, 0});
            if (split >= 0) {
                c.glow(mid, 1.7F, WHITE, .8F * (1 - split / 4)); c.glow(mid, 3, VIOLET, .55F * (1 - split / 9));
                // Out from it across the ground, and in the plane it was in.
                float k = split / 9;
                if (k < 1) {
                    float r = .6F + 13 * easeOut(k), fa = 1 - k * k;
                    c.ring(floor, UP, r, .8F, 0, TWO_PI, VIOLET, .6F * fa); c.ring(floor.add(0, .01, 0), UP, r, .14F, 0, TWO_PI, WHITE, .85F * fa);
                    c.ring(mid, way, .3F + 4.2F * easeOut(k), .3F * (1 - k), 0, TWO_PI, PALE, .7F * fa);
                }
            }
        } else if (c.soft() && split >= 0 && split < 9) c.ring(floor.add(0, -.01, 0), UP, .6F + 13 * easeOut(split / 9), .9F, 0, TWO_PI, VIOLET_D, .4F * (1 - split / 9));
        for (int i = -1; i <= 1; i++) shatter(c, mid.add(up.scale(i * 1.25)), way.scale(-1).add(side.scale(.3 * i)), .85F, split, 31 + i * 7, BREAKING);
    }

    /** Every piece splits into {@link #EACH}: out in all directions, slower and slower, to hang where time holds them; and home. */
    private static void splinters(Canvas c, Vec3 mid, Vec3 side, Vec3 heart, float s, float on) {
        for (int i = 0; i < PIECES; i++) {
            Vec3 from = meets(mid, side, i);
            for (int j = 0; j < EACH; j++) {
                int n = i * EACH + j;
                double turn = (n * .618034 % 1) * Math.PI * 2, rise = -.12 + .72 * hash(61, n);
                Vec3 d = new Vec3(Math.cos(turn), rise, Math.sin(turn)).normalize(), to = from.add(d.scale(SPREAD * (.35 + .65 * hash(62, n))));
                float size = 1 + .8F * hash(63, n), k = unit(s, 0, 8);
                if (on < 0) {
                    float e = 1 - (1 - k) * (1 - k) * (1 - k);
                    Vec3 at = from.lerp(to, e);
                    if (at.distanceToSqr(c.camera()) < 1.2) continue;
                    if (k < .92F) fly(c, q -> from.lerp(to, q), Math.clamp(e, .001F, .999F), size);
                    else hung(c, at, d, size);
                } else homeward(c, to, d, heart, on - 2 * hash(64, n), size);
            }
        }
    }
    private static void hung(Canvas c, Vec3 at, Vec3 d, float size) { sliver(c, at.subtract(d.scale(.17 * size)), at.add(d.scale(.17 * size)), .055 * size, null, 1, STEEL); }
    private static void homeward(Canvas c, Vec3 from, Vec3 d, Vec3 heart, float s, float size) {
        if (s >= BACK) return;
        if (s <= 0) { hung(c, from, d, size); return; }
        float h = s / BACK;
        Vec3 bend = from.lerp(heart, .35).add(d.scale(.9)), at = bez(from, bend, heart, h * h);
        if (at.distanceToSqr(c.camera()) > .8) fly(c, q -> bez(from, bend, heart, q), Math.clamp(h * h, .001F, .999F), size);
    }

    /** One for each of them that is to fall, aimed: through it and stopped there with its point out of the far side, till it goes home. */
    private static void struck(Canvas c, Vec3 mid, Vec3 side, Vec3 heart, float s, float on) {
        for (Active held : SetPieceClient.running(Piece.WW_FROZEN)) {
            if (!(held.bound(c) instanceof LivingEntity body) || !Waking.falls(body)) continue;
            Vec3 at = held.origin(), off = at.subtract(mid);
            double far = off.length();
            if (far > WAKE_REACH + 4) continue;
            int n = body.getId();
            float lands = wakeStrikes(far) - WAKE_SPLITS, t = s - WAKE_SPLITS;
            double wide = body.getBbWidth(), tall = body.getBbHeight();
            for (int j = 0; j < 3; j++) {
                Vec3 from = meets(mid, side, Math.floorMod(n + j * 4, PIECES)), to = at.add(side.scale(wide * .3 * (hash(71, n + j) - .5))).add(0, tall * .28 * (j - 1), 0), d = norm(to.subtract(from));
                float size = 1.7F + .5F * hash(72, n + j);
                Vec3 stops = to.add(d.scale(wide * .5));
                if (t < lands) { fly(c, q -> from.lerp(to, q), Math.clamp(t / lands, .001F, .999F), size); continue; }
                if (on < 0) hung(c, stops, d, size); else homeward(c, stops, d, heart, on - hash(73, n + j), size);
                shatter(c, to.subtract(d.scale(wide * .5)), d.scale(-1), (float) Math.clamp(wide * .55, .35, 1.2), t - lands, n + j * 13 & 511, STRUCK);
                if (c.glow() && on < 0) {
                    // The line it came in on, and the light of it in them.
                    float line = 1 - (t - lands) / 5;
                    if (line > 0) c.ribbon(new Vec3[]{from.lerp(to, .5), to}, .05F, VIOLET, 0, .7F * line);
                    c.glow(to, (float) (.35 + .3 * wide), VIOLET, .4F);
                }
            }
        }
    }

    /** Half a beat behind, and in time again. */
    private static void goesOn(Canvas c, Vec3 heart, Vec3 feet, float on) {
        if (!c.glow()) return;
        c.glow(heart, .7F + .06F * on, WHITE, .75F * (1 - on / 6)); c.glow(heart, 1.5F + .1F * on, VIOLET, .6F * (1 - on / 11));
        for (int i = 0; i < 2; i++) {
            float s = on - i * 5;
            if (s >= 0 && s < 13) { float r = .5F + 9 * easeOut(s / 13); c.ring(feet.add(0, .06, 0), UP, r, .45F, 0, TWO_PI, VIOLET, .6F * (1 - s / 13)); c.ring(feet.add(0, .07, 0), UP, r, .1F, 0, TWO_PI, WHITE, .7F * (1 - s / 13)); }
        }
    }

    private static Vec3 ahead(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body ? Vec3.directionFromRotation(0, lerp(c.partial, body.yBodyRotO, body.yBodyRot)) : way(a); }
    private static float unit(float t, float from, float to) { return Math.clamp((t - from) / (to - from), 0, 1); }
    private static double lerp(double k, double from, double to) { return from + (to - from) * k; }
    private static float lerp(float k, float from, float to) { return from + (to - from) * k; }
}
