package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;


import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.HeavyweightShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Heavyweight's moves (docs/heavyweight.md) on {@link HeavyweightShapes}. A blow is the slabs that were behind it; a
 * landing is the ground tipped in round it; a plan is chalk. What lasts as long as the server says it does (the chalk on
 * the skin, the shoved air under a load, holds in a wall) is {@link HeavyweightBody}'s and {@code client/ChalkArms}'s.
 * Every tick and size is {@link HeavyweightGeometry}'s or the piece's own, which the server strikes by.
 */
final class HeavyweightArt {
    private static final Vec3 DOWN = new Vec3(0, -1, 0);
    private HeavyweightArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case HEAVY_GRIP -> grip(c, a, t);
            case HEAVY_STACK -> taken(c, a, t);
            case HEAVY_DENT -> landed(c, a, t);
            case HEAVY_SMACK -> struck(c, a, t);
            case HEAVY_MARK -> mark(c, a, t);
            case HEAVY_PATH -> path(c, a, t);
            case HEAVY_TEAR -> tear(c, a, t);
            case HEAVY_LETGO, HEAVY_LIGHT -> light(c, a, t);
            case HEAVY_WHIRL -> whirl(c, a, t);
            case HEAVY_BREACH -> breach(c, a, t);
            case HEAVY_PALMS -> palms(c, a, t);
            case HEAVY_CATCH -> caught(c, a, t);
            case HEAVY_SLIP -> slip(c, a, t);
            case HEAVY_KNOCK -> knock(c, a, t);
            case HEAVY_ROAD -> road(c, a, t);
            case HEAVY_CLAP -> clap(c, a, t);
            case HEAVY_BELL -> bell(c, a, t);
            case HEAVY_FOOTING -> footfall(c, a.origin(), .5F + .28F * a.seed(), t);
            case HEAVY_CABER -> caber(c, a, t);
            default -> HeavyweightGreatArt.draw(c, a, t);
        }
    }

    // ---- Small helpers

    static Vec3 way(Active a) { return norm(a.target().subtract(a.origin())); }
    static Vec3 feet(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : e.getPosition(c.partial); }
    static boolean mine(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body && ConjureArt.self(body); }
    /** The palms of a body as it was drawn, or in your own view just under the edge of it. */
    static Vec3[] hands(Canvas c, Active a) {
        if (a.bound(c) instanceof LivingEntity body) return new Vec3[]{AuroraShapes.hand(c, body, true), AuroraShapes.hand(c, body, false)};
        Vec3 side = norm(way(a).cross(UP)).scale(.3);
        return new Vec3[]{a.origin().add(side), a.origin().subtract(side)};
    }
    /** What is right before the camera is not drawn across the whole of it. */
    static float clear(Canvas c, Vec3 at, float near) { return smooth(near, near + 1, (float) at.distanceTo(c.camera())); }

    // ---- Having hold of something

    /** Two palms land on it, chalk jumps off them, and the prints stay while it comes up. */
    private static void grip(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 mid = e == null ? a.origin() : e.getPosition(c.partial).add(0, e.getBbHeight() * .55, 0), to = norm(a.target().subtract(a.origin()));
        boolean ground = e == null && Math.abs(to.y) < .35 && a.scale() > 1.2F;
        Vec3 n = ground ? UP : norm(to.multiply(1, .25, 1)), side = norm(to.cross(UP));
        double half = e == null ? (ground ? .02 : .5) : e.getBbWidth() * .5 + .06, wide = ground ? .7 : Math.min(.5, .2 + .16 * a.scale());
        float in = smooth(1, 3, t), out = 1 - smooth(9, 16, t);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 at = mid.add(side.scale(s * wide)).add(ground ? to.scale(.3) : n.scale(half));
            palm(c, at, n, ground ? to.scale(-1) : UP, .3 + .06 * a.scale(), .95F * in * out);
            if (t > 2) puff(c, at.add(n.scale(.05)), .2F + .035F * (t - 2), .42F * (1 - smooth(2, 13, t)), 11 + s, CHALK);
        }
    }
    /** What has just been taken, felt: one slab for each weight comes down through them into the ground. */
    private static void taken(Canvas c, Active a, float t) {
        Vec3 feet = feet(c, a);
        int n = Math.clamp(a.seed(), 1, 8);
        if (a.scale() < .5F || a.scale() > 1.5F) return;
        boolean me = mine(c, a);
        float hit = 6;
        // Your own come down round your feet: you feel them, you don't look through them.
        stack(c, feet.add(0, .07, 0), DOWN, n, hit, t, new Pile(me ? .62 : .5, .055, me ? .5 : 1.5, 1.5F, 3));
        for (int i = 0; i < Math.min(3, n); i++) crown(c, feet, .7F + .22F * n, .16F + .05F * n, t - hit - i * 1.5F, 15, .36F, 4 + i);
        dent(c, a, feet, 1.1 + .12 * n, t - hit, Math.min(4, n), 1.5F, smooth(18, 30, t), false, false);
    }

    // ---- Blows and landings

    /** A blow: the slabs that were behind it run up and land, one after another, and the bruise shows where. */
    private static void struck(Canvas c, Active a, float t) {
        Vec3 d = way(a);
        int n = Math.clamp(a.seed(), 0, 9);
        float s = a.scale(), near = clear(c, a.origin(), .8F);
        smack(c, a.origin(), d, t, 1.05F * s, salt(a));
        double size = (.4 + .02 * n) * s;
        stack(c, a.origin().subtract(d.scale(.28 * s)), d, n, 1, t, new Pile(size * near, .06 + .012 * Math.min(4, n) / Math.max(1, n), .9, Math.min(1.4F, 6F / Math.max(1, n)), 2.5F));
        if (d.y < -.8) crown(c, laid(c, a.origin().x, a.origin().y - .8, a.origin().z), .7F * s + .07F * n, .25F, t - 1, 14, .35F, salt(a));
    }
    private static void landed(Canvas c, Active a, float t) {
        int n = a.seed() & 31;
        boolean jumps = (a.seed() & 32) != 0, hot = (a.seed() & 64) != 0;
        float r = Math.clamp(a.scale(), .8F, 9), every = n > 6 ? .9F : 1.5F;
        Vec3 at = a.origin();
        BlockState of = under(c, at);
        int steps = Math.clamp(1 + n, 1, 8);
        dent(c, a, at, r, t, steps, every, smooth(46, 70, t), hot, jumps);
        // The slabs, coming down on the middle of it.
        if (n > 0 && (a.seed() & com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.BARE) == 0) stack(c, laid(c, at.x, at.y, at.z).add(0, .09, 0), DOWN, n, 0, t, new Pile(Math.min(1.7, .42 + .24 * r) * clear(c, at.add(0, .6, 0), .7F), .06, 2.2, every, 3));
        crown(c, at, r * .95F, .35F + .16F * r, t, 22 + r * 2, .55F, hot ? .05F : .35F, salt(a), null);
        if (n > 3) crown(c, at, r * 1.25F, .22F + .08F * r, t - steps * every, 20, .4F, .3F, salt(a) + 3, null);
        clods(c, at.add(0, .15, 0), Math.min(26, 5 + n + (int) (r * 2)), t, of, .12 + .03 * r, .26 + .03 * r, .1F + .012F * r, salt(a), null);
    }
    /** Something thin that stopped dead on them: a flat clack of chalk and one slab's edge. */
    private static void knock(Canvas c, Active a, float t) {
        Vec3 d = norm(a.origin().subtract(a.target()));
        float s = a.scale();
        slab(c, a.origin().add(d.scale(.1)), d, null, .34 * s, .05, fade(t, 9, .6F, 6) * clear(c, a.origin(), .5F));
        puff(c, a.origin(), .28F * s + .04F * t, .6F * (1 - smooth(1, 13, t)), salt(a), CHALK);
        if (!c.soft()) return;
        Vec3[] b = across(d);
        for (int i = 0; i < 7; i++) {
            Vec3 way = AuroraShapes.on(Vec3.ZERO, b, i * .9 + hash(salt(a), i), 1).add(d.scale(.35));
            c.line(a.origin().add(way.scale(.12 + .1 * t * s)), a.origin().add(way.scale(.2 + .18 * t * s)), .035F, dim(c, CHALK), .8F * (1 - t / 9), 0);
        }
    }

    // ---- Come Down

    /** Where a leap will land. While they sink it moves with their eyes; once they are gone it waits for them. */
    private static void mark(Canvas c, Active a, float t) {
        float r = a.scale();
        if (a.seed() > 0) {
            if (!(a.bound(c) instanceof LivingEntity body)) return;
            Vec3 feet = body.getPosition(c.partial);
            double far = lerp(HeavyweightGeometry.sunk(t), HeavyweightGeometry.LEAP_RANGE, HeavyweightGeometry.LONG_RANGE) * a.seed() / 100;
            Vec3 to = HeavyweightGeometry.landing(c.level, body, body.getEyePosition(c.partial), body.getViewVector(c.partial), far);
            float k = smooth(HeavyweightGeometry.SINKS - 4, HeavyweightGeometry.SINKS + 8, t), out = 1 - smooth(76, 80, t);
            ring(c, to, r, k, .1 + .012 * r, .85F * out, .6F, 5); cross(c, to, .3 + .08 * r, k, .85F * out);
            // And their own feet, pressed in as the legs bend.
            if (t > 6) crown(c, feet, .8F, .13F, t % 9, 9, .22F * smooth(8, 20, t), 7);
            return;
        }
        // Under -100 it is only a shadow, for whoever has never seen one of these come down.
        boolean only = a.seed() < -100;
        float air = only ? -a.seed() - 100 : -a.seed(), k = unit(t / Math.max(1, air));
        if (t > air + 3) return;
        if (only) { shade(c, a.origin(), r * (.35F + .65F * k), (.25F + .75F * k) * (1 - smooth(air, air + 3, t))); return; }
        float out = 1 - smooth(air, air + 3, t);
        ring(c, a.origin(), r, 1, .1 + .012 * r, .85F * out, .6F, 5);
        ticks(c, a.origin(), r * .9 * (1 - k) + .15, .3 + .09 * r, .1, .8F * out, .3F, 12);
        cross(c, a.origin(), .3 + .08 * r, 1, .85F * out);
        shade(c, a.origin(), (.5F + .14F * r) * (.6F + .6F * k), k * out);
    }

    // ---- Letting go

    /** Something on its way: the slabs that ride behind it, by the same flight the server gives it. */
    private static void path(Canvas c, Active a, float t) {
        Vec3 d = way(a);
        boolean straight = a.scale() > .5F;
        double v = straight ? HeavyweightGeometry.STRAIGHT_SPEED : HeavyweightGeometry.THROW_SPEED, g = straight ? 0 : HeavyweightGeometry.THROW_GRAVITY;
        Vec3 at = a.origin().add(d.scale(v * t)).add(0, -.5 * g * t * t, 0), along = d.scale(v).add(0, -g * t, 0);
        float k = smooth(0, 1.5F, t) * (1 - smooth(6, 11, t));
        if (k > .02F) riders(c, at, along, Math.clamp(a.seed(), 1, 6), k * clear(c, at, 1.2F), .3 + .035 * a.seed());
        if (straight) for (int s = -1; s <= 1; s += 2) {
            // Dead Straight: two chalk lines, as if ruled.
            Vec3 side = norm(d.cross(UP)).scale(s * .34);
            Vec3 from = a.origin().add(side).add(d.scale(Math.max(1.2, v * (t - 7)))), to = a.origin().add(side).add(d.scale(Math.min(34, v * t)));
            if (c.soft() && t < 18) c.line(from, to, .045F, dim(c, CHALK), 0, .75F * (1 - smooth(8, 18, t)));
        }
        crown(c, laid(c, a.origin().x, a.origin().y - 1.6, a.origin().z), .8F, .2F, t, 14, .35F, salt(a));
    }
    /** All of it gone at once: what was on them slides off their arms as chalk, and they come up off their heels. */
    private static void light(Canvas c, Active a, float t) {
        Vec3 feet = feet(c, a);
        int n = Math.max(1, a.seed());
        crown(c, a.origin(), .55F + .09F * n, .16F + .03F * n, t, 15, .38F, salt(a));
        if (a.bound(c) == null || !c.soft()) return;
        BodyTrace.Limbs l = mine(c, a) ? null : BodyTrace.of(a.bound(c));
        if (l != null) for (int s = 0; s < 2; s++) for (int j = 0; j < 3; j++) {
            Vec3 at = l.shoulder[s].lerp(l.hand[s], .3 + .35 * j).add(0, -.05 * t * (.4 + .3 * j), 0);
            puff(c, at, .14F + .03F * t, .5F * (1 - smooth(2, 17, t)), s * 7 + j, CHALK);
        }
        // Chalk drops straight, and they don't.
        for (int i = 0; i < 10; i++) {
            double g = i * 2.4 + hash(salt(a), i), r = .35 + .3 * hash(salt(a), i + 9), y = .5 + 1.1 * hash(salt(a), i + 19);
            Vec3 at = feet.add(Math.cos(g) * r, y - .035 * t, Math.sin(g) * r);
            c.line(at, at.add(0, .1 + .22 * smooth(0, 5, t), 0), .03F, dim(c, CHALK), .6F * (1 - smooth(4, 15, t)), 0);
        }
    }
    /** Round and round: slabs strung out behind the arc of it, and the circle it is wearing into the ground. */
    private static void whirl(Canvas c, Active a, float t) {
        Vec3 feet = feet(c, a);
        float reach = a.scale();
        boolean me = mine(c, a);
        if (a.seed() < 0) {
            // A club: half a turn, flat, with what is held.
            Vec3 d = way(a);
            double yaw = Math.atan2(d.z, d.x), dir = a.seed() == -1 ? -1 : 1, k = smooth(0, 5, t);
            float out = 1 - smooth(5, 11, t);
            for (int i = 1; i <= 4; i++) {
                double ang = yaw + dir * (-1.15 + 2.3 * Math.max(0, k - i * .11));
                Vec3 way = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                slab(c, feet.add(0, 1.05, 0).add(way.scale(reach * .78)), new Vec3(-way.z * dir, 0, way.x * dir), UP, .32, .05, out * (1 - i / 5.5F) * unit((float) k * 5 - i));
            }
            return;
        }
        float yaw = a.bound(c) instanceof LivingEntity body ? rotLerp(c.partial, body.yBodyRotO, body.yBodyRot) : 0;
        if (a.bound(c) instanceof net.minecraft.client.player.AbstractClientPlayer body) {
            var pose = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(body.getId());
            if (pose != com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_SPIN) return;
            float age = com.jayptucker.heroesevolved.network.ClientArmPoseState.ageTicks(body.getId());
            for (int i = 1; i <= 3 + Math.min(3, a.seed()); i++) {
                Vec3 at = HeavyweightGeometry.swung(feet, yaw, Math.max(0, age - i * .9), reach), was = HeavyweightGeometry.swung(feet, yaw, Math.max(0, age - i * .9 - .3), reach);
                slab(c, at, at.subtract(was), UP, me ? .26 : .34, .05, .9F * (1 - i / 7.5F) * smooth(8, 16, age) * (me ? clear(c, at, 1) : 1));
            }
        }
        ring(c, feet, reach, 1, .1, .55F * fade(t, 16, 3, 6), t * .2F, 3 + a.seed());
        crown(c, feet, .7F + .05F * a.seed(), .12F, t, 14, .3F, a.seed());
    }
    /** Dropped on its end and going over: the line it will come down on, and all of its length landing at once. */
    private static void caber(Canvas c, Active a, float t) {
        float lands = HeavyweightGeometry.TOPPLES, k = smooth(0, 8, t);
        Vec3 d = way(a), side = norm(d.cross(UP)).scale(.75);
        double len = a.origin().distanceTo(a.target());
        for (int s = -1; s <= 1; s += 2) line(c, a.origin().add(side.scale(s)), a.origin().add(side.scale(s)).add(d.scale(len * k)), .11, .85F * (1 - smooth(lands - 1, lands + 3, t)), 6 + s);
        for (int i = 0; i < Math.min(7, (int) (len / 1.4)); i++) {
            Vec3 at = a.origin().add(d.scale(.8 + i * 1.4));
            stack(c, laid(c, at.x, at.y, at.z).add(0, .5, 0), DOWN, 2, lands + i * .3F, t, new Pile(.55, .06, 1.6, 1.2F, 2));
            crown(c, at, 1.2F, .7F, t - lands - i * .3F, 16, .4F, i);
        }
        clods(c, a.origin().add(d.scale(len / 2)).add(0, .2, 0), 14, t - lands, under(c, a.origin()), .24, .3, .12F, salt(a), null);
    }

    // ---- What comes out of the world

    /** A block, or a slab of ground, coming loose: what it was is thrown out of the hole, and a chalk square was round it. */
    private static void tear(Canvas c, Active a, float t) {
        float s = a.scale();
        BlockState of = state(a.seed());
        if (s > 1) {
            float fa = .9F * (1 - smooth(5, 10, t));
            Vec3[] q = {a.origin().add(-s, 0, -s), a.origin().add(s, 0, -s), a.origin().add(s, 0, s), a.origin().add(-s, 0, s)};
            for (int i = 0; i < 4; i++) line(c, q[i], q[(i + 1) % 4], .1, fa, i + 2);
        }
        crown(c, a.origin(), .6F + .8F * s, .25F + .35F * s, t, 18 + 4 * s, .5F, .6F, salt(a), null);
        clods(c, a.origin().add(0, .1, 0), (int) (5 + 7 * s), t, of, .1 + .05 * s, .24 + .06 * s, .08F + .03F * s, salt(a), null);
        if (c.soft()) c.disc(a.origin().add(0, .03, 0), UP, .75F * s + .2F, dim(c, BRUISE), .6F * fade(t, 26, 2, 16), 0);
    }
    /** A wall gone through: its own blocks, burst out the far side, and the dust of it. */
    private static void breach(Canvas c, Active a, float t) {
        Vec3 d = way(a);
        BlockState of = state(a.seed());
        float s = a.scale();
        int salt = salt(a), n = (int) (12 + 6 * s);
        if (AuroraShapes.minimal()) n /= 2;
        Vec3[] b = across(d);
        if (c.solid()) for (int i = 0; i < n; i++) {
            Vec3 from = AuroraShapes.on(a.origin(), b, hash(salt, i) * TWO_PI, s * .8 * Math.sqrt(hash(salt, i + 40)));
            Vec3 v = d.scale(.16 + .3 * hash(salt, i + 80)).add(0, .1 + .22 * hash(salt, i + 120), 0).add(AuroraShapes.on(Vec3.ZERO, b, hash(salt, i) * TWO_PI, .09));
            float size = (.1F + .17F * hash(salt, i + 160)) * (1 - smooth(20, 30, t));
            Vec3 p = from.add(v.x * t, v.y * t - .032 * t * t, v.z * t);
            double floor = groundY(c, p.x, a.origin().y - s, p.z) + size * .9;
            if (p.y < floor) p = new Vec3(p.x, floor, p.z);
            c.block(of, p, size, size, size, i + t * .2F, t * .24F * (i % 2 == 0 ? 1 : -1), 0);
        }
        Vec3 foot = a.origin().add(0, -s * .8, 0);
        crown(c, foot, 1.2F * s + .4F, .9F * s, t, 26, .6F, .1F, salt, new Vec3(d.x, 0, d.z).lengthSqr() < .01 ? null : norm(new Vec3(d.x, 0, d.z)));
        for (int i = 0; i < 4; i++) puff(c, a.origin().add(d.scale(.2 + .11 * t * (.6 + .3 * i))).add(0, .3 * i - .4, 0), .5F * s + .06F * t, .42F * (1 - smooth(4, 24, t)), salt + i, CHALK_D);
    }
    /** Both hands on a wall: the prints, and slabs climbing the back of whoever leans on it, into it. */
    private static void palms(Canvas c, Active a, float t) {
        Vec3 n = way(a), side = norm(n.cross(UP));
        float k = smooth(0, 2, t) * (1 - smooth(18, 26, t));
        for (int s = -1; s <= 1; s += 2) {
            palm(c, a.origin().add(side.scale(.34 * s)).add(n.scale(.01)), n, UP, .36, .95F * k);
            puff(c, a.origin().add(side.scale(.34 * s)).add(n.scale(.08)), .2F + .02F * t, .4F * (1 - smooth(2, 12, t)), 5 + s, CHALK);
        }
        for (int i = 0; i < 4; i++) {
            float o = (t * .07F + i / 4F) % 1;
            Vec3 at = a.origin().add(n.scale(lerp(o, 1.75F, .6F))).add(0, -.25 + .2 * o, 0);
            slab(c, at, n.scale(-1), UP, .4 + .08 * o, .045, .8F * k * sin(PI * o) * clear(c, at, 1.1F));
        }
    }

    // ---- Got It, and the style

    private static void caught(Canvas c, Active a, float t) {
        Vec3[] h = hands(c, a);
        if (a.seed() == 0) {
            // Hands open: chalk shaken off the palms, waiting.
            for (int s = 0; s < 2; s++) puff(c, h[s], .13F + .02F * t, .4F * (1 - smooth(0, 9, t)), 3 + s, CHALK);
            return;
        }
        if (a.seed() == 2) {
            // A share of it, on somebody else's back: slabs go across, one after another.
            for (int i = 0; i < 3; i++) {
                float k = unit((t - i * 2) / 8);
                if (k <= 0 || k >= 1) continue;
                Vec3 at = a.target().lerp(a.origin(), k).add(0, .5 * sin(PI * k), 0);
                slab(c, at, a.origin().subtract(a.target()), UP, .3, .06, sin(PI * k) * .5F + .5F);
            }
            puff(c, a.origin(), .35F, .5F * fade(t, 18, 8, 8), 4, CHALK);
            return;
        }
        // Caught: it stops dead between the palms, and the weight of it goes down through them into the ground.
        Vec3 at = h[0].lerp(h[1], .5), from = norm(a.target().subtract(a.origin()));
        for (int s = 0; s < 2; s++) puff(c, h[s], .2F + .03F * t, .6F * (1 - smooth(1, 13, t)), 13 + s, CHALK);
        slab(c, at.add(from.scale(.25)), from.scale(-1), UP, .32, .05, fade(t, 9, .6F, 5) * clear(c, at, .9F));
        Vec3 feet = feet(c, a);
        crown(c, feet, .9F, .22F, t - 1, 15, .4F, .3F, salt(a), norm(from.multiply(-1, 0, -1)));
        for (int s = -1; s <= 1; s += 2) {
            // Two short furrows where the feet slid.
            Vec3 side = norm(from.cross(UP)).scale(.17 * s), back = from.multiply(-1, 0, -1);
            if (back.lengthSqr() > .01) line(c, feet.add(side), feet.add(side).add(norm(back).scale(.9 * smooth(0, 4, t))), .07, .7F * (1 - smooth(8, 18, t)), 4 + s);
        }
    }
    private static void slip(Canvas c, Active a, float t) {
        Vec3 d = way(a).multiply(1, 0, 1), feet = feet(c, a);
        d = norm(d);
        if (a.seed() == 1) { crown(c, feet, .8F, .15F, t, 12, .35F, 3); slab(c, feet.add(0, 1.1, 0).add(d.scale(.55)), d.scale(-1), UP, .42, .06, fade(t, 12, 2, 6) * clear(c, feet.add(0, 1.5, 0), .8F)); return; }
        // Knees first and under: two skids of chalk on the ground, and dust thrown up the way they went.
        for (int s = -1; s <= 1; s += 2) {
            Vec3 side = norm(d.cross(UP)).scale(.2 * s);
            line(c, a.origin().add(side), a.origin().add(side).add(d.scale(3.4 * smooth(0, 6, t))), .08, .75F * (1 - smooth(6, 14, t)), 8 + s);
        }
        for (int i = 0; i < 3; i++) crown(c, a.origin().add(d.scale(.8 * i)), .5F, .22F, t - i * 1.5F, 11, .35F, .3F, i, d);
    }

    // ---- The rest

    /** Pressed flat: what rolled over it, or both feet of somebody who doesn't stop. */
    private static void road(Canvas c, Active a, float t) {
        Vec3 d = norm(way(a).multiply(1, 0, 1));
        double len = a.origin().distanceTo(a.target());
        boolean wide = a.scale() > 1;
        if (!wide) {
            // One smooth furrow as far as it has rolled.
            double far = Math.min(len, HeavyweightGeometry.ROLL_SPEED * t);
            Vec3 side = norm(d.cross(UP)).scale(a.scale());
            float fa = 1 - smooth(26, 60, t);
            if (fa <= 0) return;
            for (int s = -1; s <= 1; s += 2) line(c, a.origin().add(side.scale(s)), a.origin().add(side.scale(s)).add(d.scale(far)), .07, .6F * fa, 5 + s);
            if (t < 18) crown(c, laid(c, a.origin().x + d.x * far, a.origin().y, a.origin().z + d.z * far), .6F, .25F, 3, 9, .4F * (1 - smooth(12, 18, t)), 3);
            return;
        }
        float fa = 1 - smooth(160, HeavyweightGeometry.ROAD_STAYS, t);
        Vec3 mid = a.origin().lerp(a.target(), .5), side = norm(d.cross(UP));
        if (t < 24) { crown(c, mid, 1.6F, .6F, t, 22, .4F, .5F, salt(a), null); clods(c, mid, 8, t, under(c, mid), .16, .26, .1F, salt(a), null); }
        // Its edges are chalked, so everybody sees where it runs.
        for (int s = -1; s <= 1; s += 2) line(c, a.origin().add(side.scale(1.35 * s)), a.target().add(side.scale(1.35 * s)), .1, .75F * fa * smooth(2, 10, t), 4 + s);
        for (int i = 0; i < 2; i++) { Vec3 at = a.origin().lerp(a.target(), .25 + .5 * i).add(side.scale(i == 0 ? .5 : -.5)); slab(c, laid(c, at.x, at.y, at.z).add(0, .02, 0), UP, d, .42, .018, .9F * fa * smooth(0, 3, t)); }
    }
    /** Both palms together: a wall of chalk out of the clap, and it hangs there. */
    private static void clap(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 d = norm(way(a).multiply(1, 0, 1)), side = norm(d.cross(UP));
        float r = a.scale(), out = 1 - smooth(10, 26, t);
        for (int i = 0; i < 18; i++) {
            double ang = (hash(3, i) - .5) * 1.5, far = r * (.15 + .75 * hash(4, i)) * easeOut(t / 11);
            Vec3 way = d.scale(Math.cos(ang)).add(side.scale(Math.sin(ang)));
            Vec3 at = a.origin().add(way.scale(far)).add(0, (hash(5, i) - .55) * .5 * far * .5 + .006 * t, 0);
            puff(c, at, .22F + .09F * (float) far + .03F * t, .5F * out * clear(c, at, .7F), i, i % 3 == 0 ? CHALK : CHALK_D);
        }
    }
    /** Ringing the bell: chalk climbs a line from the ground to it, and the bell answers. */
    private static void bell(Canvas c, Active a, float t) {
        float k = easeOut(t / 9), out = 1 - smooth(16, 34, t);
        Vec3 top = a.origin().lerp(a.target(), k);
        if (c.soft()) for (int s = -1; s <= 1; s += 2) c.line(a.origin().add(.09 * s, .05, 0), top.add(.09 * s, 0, 0), .05F, dim(c, CHALK), .7F * out, .7F * out);
        if (t < 10) slab(c, top, UP, null, .3, .07, 1 - smooth(8, 10, t));
        // Rungs, one for each few blocks they fell.
        double high = a.target().y - a.origin().y;
        for (int i = 1; i <= Math.min(10, a.seed() / 3); i++) {
            double y = high * i / (Math.min(10, a.seed() / 3) + 1);
            if (c.soft() && top.y > a.origin().y + y) c.line(a.origin().add(-.22, y, 0), a.origin().add(.22, y, 0), .05F, dim(c, CHALK), .8F * out, .8F * out);
        }
        if (t > 9) { puff(c, a.target(), .4F + .05F * (t - 9), .6F * (1 - smooth(10, 26, t)), 8, CHALK); smack(c, a.target(), UP, t - 9, 1.2F, 6); }
        crown(c, a.origin(), 2.2F, .7F, t, 24, .5F, 9);
    }

}
