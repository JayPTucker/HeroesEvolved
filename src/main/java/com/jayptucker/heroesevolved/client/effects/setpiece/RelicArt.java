package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.RelicPoses;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * What a relic does in hands that aren't its own ({@code relic/RelicMoves}), on {@link com.jayptucker.heroesevolved.relic.RelicGeometry}'s clock.
 * Each is the thing itself, writ large, and nothing of the power it belongs to but its colour: the hilt breaks them as its blade was broken, a
 * hair at a time; the compass's own card turns under their feet, and its needle goes on ahead of them, a cord to it from the hand; the lens
 * throws the beam it was cut to throw, once round; the lamp throws its cage, eight bars of dark in red light, out over the ground.
 */
final class RelicArt {
    private static final float[] BRASS = rgb(0xD8A552), NORTH = rgb(0xD8402F), NORTH_DARK = rgb(0x8E241B), SOUTH = rgb(0xE8E4D8), SOUTH_DARK = rgb(0x9A968C),
            CORD = rgb(0x5B3A22), SEA = rgb(0x7FE3C4), LIGHT = rgb(0xFFF0CC), WARM = rgb(0xFFC77E), RED = rgb(0xFF3418), HOT = rgb(0xFFB08A), CLEAR = rgb(0x1FE0CC);

    private RelicArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body) || body.isRemoved()) return;
        BodyTrace.follow(body);
        switch (a.piece()) {
            case RELIC_APART -> loose(c, a, body, t);
            case RELIC_THROUGH -> through(c, a, body, t);
            case RELIC_NEEDLE -> needle(c, a, body, t);
            case RELIC_LENS -> round(c, a, body, t);
            case RELIC_LAMP -> red(c, a, body, t);
            default -> { }
        }
    }

    private static float yaw(Canvas c, LivingEntity body) { return body.yBodyRotO + wrapDegrees(body.yBodyRot - body.yBodyRotO) * c.partial; }

    // ---- Hiro's hilt

    /** Flakes of them, and of the blade, stood off them by a finger or a hand's breadth: out from the hilt as it turns over, and in again if nothing came. */
    private static void loose(Canvas c, Active a, LivingEntity body, float t) {
        if (SetPieceClient.superseded(a, Piece.RELIC_THROUGH, c.level.getGameTime())) return;
        float life = a.piece().ticks, home = smooth(life - 14, life - 1, t), now = clock(c), yaw = yaw(c, body);
        double tall = body.getBbHeight();
        Vec3 feet = a.at(c), back = Vec3.directionFromRotation(0, yaw + 180), hilt = feet.add(back.scale(.2)).add(0, tall * .53, 0);
        boolean own = ConjureArt.self(body);
        if (!own && c.glow()) c.glow(hilt.add(back.scale(.12)), .75F, WorldwalkingShapes.VIOLET, .8F * (1 - unit(t / 9)));
        for (int i = 0; i < SkinColours.COUNT; i += 2) {
            Vec3 on = SkinColours.at(feet, yaw, tall, i), from = feet.add(0, on.y - feet.y, 0), out = norm(on.subtract(from).add(0, .3 * (hash(601, i) - .5), 0));
            // The crack runs from the hilt: what is near it goes first.
            float k = easeOut((t - (float) on.distanceTo(hilt) * 5) / 6) * (1 - easeIn(home));
            if (k <= .02F) continue;
            float drift = sin(now * (.05F + .05F * hash(602, i)) + i) * .5F + .5F;
            Vec3 at = on.add(out.scale(k * (.05 + .17 * hash(603, i) + .07 * drift)));
            // Your own are only seen at the edges of the view.
            if (at.distanceToSqr(c.camera()) < (own ? .42 : .3)) continue;
            Vec3[] b = across(out);
            double turn = hash(604, i) * TWO_PI + now * .03 * (hash(605, i) - .5), s = .07 + .08 * hash(606, i);
            Vec3 along = b[0].scale(Math.cos(turn)).add(b[1].scale(Math.sin(turn))).add(out.scale(.35 * drift)).normalize();
            boolean steel = i % 6 == 0;
            WorldwalkingShapes.sliver(c, at.subtract(along.scale(s * .8)), at.add(along.scale(s)), s * .55, b[0], (steel ? .9F : .3F) * k, steel ? WorldwalkingShapes.STEEL : SkinColours.of(body, i));
        }
    }

    /** A blow goes through: for as long as it takes there is nobody there, only the pieces, thrown wide and coming back. */
    private static void through(Canvas c, Active a, LivingEntity body, float t) {
        float yaw = yaw(c, body);
        Vec3 feet = a.at(c), chest = feet.add(0, body.getBbHeight() * .6, 0);
        // (Half apart as it begins: they were loose already.)
        WorldwalkingArt.scatter(c, body, feet, yaw, feet, yaw, .25F + .75F * unit(t / APART_PASSES), clock(c), 1.15F, .2F);
        if (!ConjureArt.self(body)) WorldwalkingShapes.shatter(c, chest, WorldwalkingArt.toEye(c, chest), .7F, t, (int) (a.start() & 1023), WorldwalkingShapes.BREAKING);
        WorldwalkingArt.form(c, chest, t - APART_PASSES + 1, 1);
    }

    // ---- The Ship's Compass

    /** The card spins under their feet and settles as the needle does; then the needle itself is out ahead, as long as an arm, and they are on the end of its cord. */
    private static void needle(Canvas c, Active a, LivingEntity body, float t) {
        float life = a.piece().ticks, there = 1 - smooth(life - 12, life, t);
        Vec3 feet = a.at(c), to = RelicPoses.toFriend(a, body, c.partial);
        double way = Math.atan2(to.z, to.x);
        float wild = 1 - easeOut(t / NEEDLE_SETTLES);
        Entity friend = c.level.getEntity(a.seed());
        card(c, a.origin(), way + wild * 7, smooth(0, 5, t) * (1 - smooth(NEEDLE_SETTLES + 2, NEEDLE_SETTLES + 14, t)) * there, 1.5F);
        // And under whoever it points at, for as long as it does.
        if (friend != null && friend != body) card(c, friend.getPosition(c.partial), way + Math.PI, smooth(NEEDLE_SETTLES - 2, NEEDLE_SETTLES + 4, t) * there, .95F);
        float goes = easeOut((t - NEEDLE_SETTLES + 1) / 4);
        if (goes <= 0 || there <= .02F) return;
        Vec3 hand = ConjureArt.self(body) ? held(c, body) : AuroraShapes.hand(c, body, true), at = hand.add(to.scale(.35 + 1.15 * goes));
        float s = .85F * goes * there, beat = 1 + .05F * sin(t * 2.3F);
        Vec3 side = to.cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(to).normalize();
        if (c.solid()) {
            // Two flat kites, tail to tail on a brass boss, as in the glass of it.
            blade(c, at, to, side, up, .62F * s * beat, .15F * s, NORTH, NORTH_DARK);
            blade(c, at, to.scale(-1), side, up, .5F * s, .15F * s, SOUTH, SOUTH_DARK);
            c.box(at, .055F * s * 2, .055F * s * 2, .055F * s * 2, (float) way, .6F, .6F, BRASS, 1);
            Vec3 was = hand, end = at.subtract(to.scale(.5 * s));
            for (int i = 1; i <= 6; i++) {
                double k = i / 6.0;
                Vec3 p = hand.lerp(end, k).add(up.scale(-.06 * Math.sin(Math.PI * k) * (1 - goes * .6)));
                Vec3 along = p.subtract(was), w = side.scale(.012), h = up.scale(.012);
                WorldwalkingShapes.face(c, was.add(w), p.add(w), p.subtract(w), was.subtract(w), CORD);
                WorldwalkingShapes.face(c, was.add(h), p.add(h), p.subtract(h), was.subtract(h), CORD);
                if (along.lengthSqr() > 0) was = p;
            }
            return;
        }
        if (c.glow()) { c.glow(at.add(to.scale(.5 * s)), .4F * s * 2, NORTH, .4F * there); c.glow(at, .3F, BRASS, .3F * there); }
        // What is left behind them of how fast they went.
        Vec3 v = new Vec3(body.getX() - body.xo, body.getY() - body.yo, body.getZ() - body.zo);
        double fast = v.length();
        if (!c.soft() || fast < .25) return;
        float gone = (float) Math.min(1, fast / NEEDLE_SPEED) * there;
        boolean own = ConjureArt.self(body);
        for (int i = 0; i < 5; i++) {
            double q = i * TWO_PI / 5 + t * .16, r = .5 + .12 * (i % 2);
            Vec3 from = feet.add(0, body.getBbHeight() * .5, 0).add(side.scale(Math.cos(q) * r)).add(up.scale(Math.sin(q) * r * 1.25)).add(own ? to.scale(1.6) : Vec3.ZERO);
            Vec3[] line = new Vec3[7];
            float[] w = new float[7], al = new float[7];
            for (int j = 0; j < 7; j++) { double k = j / 6.0; line[j] = from.subtract(to.scale(k * fast * 2.6)).add(up.scale(.06 * Math.sin(k * 5 + i + t))); w[j] = .035F + .05F * (float) k; al[j] = gone * .5F * (float) Math.sin(Math.PI * Math.min(1, k * 1.1 + .06)) * (own ? .5F : 1); }
            Radiance.column(c, line, w, al, i % 2 == 0 ? SEA : BRASS, .5F, i);
        }
    }

    /** Where your own hand holds it in your own view ({@code client/RelicPoses}' last spot for it, over the knuckles). */
    private static Vec3 held(Canvas c, LivingEntity body) {
        Vec3 look = body.getViewVector(c.partial), right = look.cross(UP);
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        return c.camera().add(look.scale(.95)).add(right.scale(.17)).add(right.cross(look).scale(-.16));
    }

    /** One half of the needle: a kite with a ridge down its middle. */
    private static void blade(Canvas c, Vec3 at, Vec3 to, Vec3 side, Vec3 up, float longer, float wide, float[] lit, float[] dark) {
        Vec3 tip = at.add(to.scale(longer)), l = at.add(to.scale(longer * .22)).add(side.scale(wide)), r = at.add(to.scale(longer * .22)).subtract(side.scale(wide));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 ridge = at.add(to.scale(longer * .22)).add(up.scale(wide * .4 * s));
            WorldwalkingShapes.face(c, at, l, tip, ridge, lit); WorldwalkingShapes.face(c, ridge, tip, l, at, lit);
            WorldwalkingShapes.face(c, at, ridge, tip, r, dark); WorldwalkingShapes.face(c, r, tip, ridge, at, dark);
        }
    }

    /** The compass's own card on the ground, its north along {@code way}: two rings, their marks, and the long point. */
    private static void card(Canvas c, Vec3 at, double way, float k, float r) {
        if (!c.soft() || k <= .01F) return;
        Vec3 on = at.add(0, .06, 0);
        r *= .6F + .4F * k;
        c.ring(on, r, .055F, BRASS, .85F * k); c.ring(on, r * .8F, .025F, BRASS, .6F * k);
        for (int i = 0; i < 32; i++) {
            float q = (float) (way + i * Math.PI / 16);
            boolean main = i % 8 == 0;
            c.spoke(on, UP, spoke(q), r * (main ? .8F : i % 4 == 0 ? .72F : .87F), r * .97F, main ? .05F : .025F, i == 0 ? NORTH : BRASS, (main ? .9F : .55F) * k);
        }
        Vec3 f = new Vec3(Math.cos(way), 0, Math.sin(way)), s = new Vec3(-f.z, 0, f.x);
        Vec3 up = on.add(0, .02, 0);
        // The rose: north and south long, east and west short of them.
        for (int h = 0; h < 4; h++) {
            Vec3 d = (h < 2 ? f : s).scale(h % 2 == 0 ? 1 : -1), over = (h < 2 ? s : f).scale(.13 * r);
            c.tri(up.add(over), up.add(d.scale(r * (h < 2 ? .78 : .5))), up.subtract(over), h == 0 ? NORTH : SOUTH, .85F * k, .95F * k, .85F * k);
        }
        Radiance.lamp(c, at.add(0, .5, 0), r * 2.2F, WARM, .7F * k, false, 0, 3);
    }
    /** {@link Canvas#spoke}'s own angle for one in the world, about the vertical. */
    private static float spoke(float world) {
        Vec3[] b = across(UP);
        Vec3 d = new Vec3(Math.cos(world), 0, Math.sin(world));
        return (float) Math.atan2(d.dot(b[1]), d.dot(b[0]));
    }

    // ---- The Lighthouse Lens

    /** The lens gathers what light there is; then the beam, once round, and what it passed over still lit a moment after it. */
    private static void round(Canvas c, Active a, LivingEntity body, float t) {
        if (!c.soft()) return;
        Vec3 first = a.target().subtract(a.origin()), lamp = lamp(c, a, body);
        double from = Math.atan2(first.z, first.x), at = from + turned(t);
        float calm = VisualComfort.reduceFlashing() ? .45F : 1, reach = a.scale(), wakes = easeIn(t / LAMP_RAISED), out = 1 - smooth(LAMP_RAISED + LAMP_ROUND - 1, LAMP_RAISED + LAMP_ROUND + 6, t);
        float lit = t < LAMP_RAISED ? wakes * .55F : out;
        if (lit <= .01F) return;
        Radiance.glow(c, lamp, .55F + .75F * lit, LIGHT, lit * (.45F + .55F * calm), .9F, .12F, 5);
        Radiance.corona(c, lamp, null, .1F, 1.2F + lit, WARM, .55F * lit * calm, 1, lit, .37F);
        if (t < LAMP_RAISED) {
            // Threads of day drawn in out of the air round it.
            for (int i = 0; i < 7; i++) {
                double q = i * TWO_PI / 7 + i, k = unit(t / LAMP_RAISED * 1.3F - .3F * hash(611, i)), r = 1.7 * (1 - k) + .2;
                Vec3 p = lamp.add(Math.cos(q) * r, .7 * (hash(612, i) - .4) * (1 - k), Math.sin(q) * r);
                Radiance.column(c, p, lamp.lerp(p, .45), .01F, .05F, 0, .55F * (float) Math.sin(Math.PI * k), LIGHT, .4F, i);
            }
            return;
        }
        boolean own = ConjureArt.self(body);
        float open = smooth(LAMP_RAISED - 1, LAMP_RAISED + 1.5F, t), thin = Radiance.weaves() ? 1 : .6F;
        // The beam, and four more behind it, each fainter: the light that is still in the eye.
        for (int i = own ? 2 : 5; i >= 0; i--) {
            double b = from + turned(t - i * .55), gone = at - b;
            if (i > 0 && gone < .02) continue;
            beam(c, lamp, b, reach, lit * open * thin * (i == 0 ? 1 : .3F * (1 - i / 6F)) * (i == 0 ? 1 : calm), i, own);
        }
        // Where it falls: a pool of it on the ground, and real light on whoever is in it.
        Vec3 way = new Vec3(Math.cos(at), 0, Math.sin(at));
        for (int i = 0; i < 2; i++) {
            Vec3 p = SunbornArt.ground(c, a.at(c).add(way.scale(reach * (i == 0 ? .42 : .78))).add(0, .6, 0));
            Radiance.lamp(c, p.add(0, 1.3, 0), 3.2F + i, LIGHT, 2.6F * lit * open * calm, i == 0, .2F, i);
            Radiance.caustic(c, p, 1.9F + i * .8F, 2, .2F, LIGHT, .8F * lit * open * calm, .3F, i);
        }
    }

    /** The beam one way: as far as {@code reach}, or whatever stands in it. */
    private static void beam(Canvas c, Vec3 lamp, double at, float reach, float k, int seed, boolean own) {
        if (k <= .01F) return;
        Vec3 way = new Vec3(Math.cos(at), -.1, Math.sin(at)).normalize(), end = lamp.add(way.scale(reach));
        var hit = c.level.clip(new net.minecraft.world.level.ClipContext(lamp, end, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        double far = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? reach : hit.getLocation().distanceTo(lamp);
        int n = 20;
        // Your own goes out over your head: only seen once it is well ahead, or it would be a bar down the whole view.
        double first = own ? 2.2 : .15;
        if (far < first + .5) return;
        Vec3[] line = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n;
            double d = first + (far - first) * q;
            line[i] = lamp.add(way.scale(d));
            w[i] = .1F + 1.05F * (float) (d / reach);
            al[i] = k * .8F * (1 - .75F * (float) (d / reach)) * (1 - smooth(.92F, 1, (float) (d / reach))) * (own ? smooth(2.2F, 5.5F, (float) d) : 1);
        }
        Radiance.column(c, line, w, al, LIGHT, .3F, seed);
        if (seed > 0) return;
        for (int i = 0; i <= n; i++) { w[i] *= .38F; al[i] *= .9F; }
        Radiance.column(c, line, w, al, SOUTH, .2F, 9);
        if (!own) Radiance.rays(c, lamp, way, .1F, (float) far, .11F, LIGHT, .55F * k, 4, .8F, .3F);
    }

    /** Between the two hands that hold it up, as {@code client/RelicLayer} draws it; over your own head, out of your own view. */
    private static Vec3 lamp(Canvas c, Active a, LivingEntity body) {
        BodyTrace.Limbs limbs = ConjureArt.self(body) ? null : BodyTrace.of(body);
        return limbs == null ? a.at(c).add(0, LAMP_HIGH, 0) : limbs.hand[0].add(limbs.hand[1]).scale(.5).add(0, .16, 0);
    }

    // ---- The Red Signal Lamp

    /**
     * A rap, and it burns up: red goes out from it over the ground as far as it holds, and between the wires of its cage it throws eight long rays that swing as it does.
     * The light over everything is {@code client/effects/RedshiftView}'s. As it lets go, the edge goes to clear and comes in again.
     */
    private static void red(Canvas c, Active a, LivingEntity body, float t) {
        if (c.solid()) return;
        Vec3 lamp = hung(c, a, body), at = SunbornArt.ground(c, a.at(c).add(0, .6, 0)).add(0, .05, 0);
        boolean own = ConjureArt.self(body);
        float calm = VisualComfort.reduceFlashing() ? .5F : 1, e = t - RED_TAPPED, shuts = smooth(RED_TICKS - RED_CLOSES, RED_TICKS - 1, t);
        if (e < 0) { if (c.glow()) c.glow(lamp, .3F, RED, .5F * easeIn(t / RED_TAPPED)); return; }
        float up = easeOut(e / 5) * (1 - shuts), wide = (float) (a.scale() * easeOut(unit(e / 9)) * (1 - easeIn(shuts)));
        float[] col = shuts > 0 ? CLEAR : RED;
        if (c.glow()) {
            if (!own) { c.glow(lamp, .5F + .3F * up, RED, .75F * up); c.glow(lamp, .2F, HOT, .8F * up); }
            c.glow(lamp, 2.2F, RED, .55F * calm * Math.max(0, 1 - e / 8));
        }
        // The edge: a bright one going out, a thin one that stands, a clear one coming home.
        if (wide > .4F) {
            float edge = Math.max(1 - unit(e / 16), shuts > 0 ? .9F * (1 - shuts * .4F) : .28F);
            c.ring(at, UP, wide, .1F + .3F * edge, 0, TWO_PI, col, (c.soft() ? .8F : .5F) * edge);
            if (e < 14) c.ring(at, UP, wide * .72F, .5F, 0, TWO_PI, RED, .4F * (1 - e / 14));
        }
        if (!c.soft()) return;
        Radiance.lamp(c, lamp, 4.2F, RED, 2.2F * up, true, .3F, 0);
        double swing = clock(c) * .11, yaw = -yaw(c, body) * DEG_TO_RAD;
        float far = Math.min(wide, 6.5F);
        for (int i = 0; i < 8; i++) {
            double q = yaw + i * TWO_PI / 8 + .16 * Math.sin(swing) + .2, on = .78 + .22 * Math.sin(swing * 1.7 + i * 2.1);
            Vec3 way = new Vec3(Math.cos(q), 0, Math.sin(q)), from = at.add(way.scale(.5)), to = at.add(way.scale(far));
            if (far > 1) fan(c, from, to, way, (float) (.42 * up * on));
        }
    }
    /** Light between two wires, lying on the ground: narrow at the lamp, wide where it gives out. */
    private static void fan(Canvas c, Vec3 from, Vec3 to, Vec3 way, float k) {
        Vec3 side = new Vec3(-way.z, 0, way.x);
        double far = to.subtract(from).length();
        int n = 6;
        for (int i = 0; i < n; i++) {
            float q0 = i / (float) n, q1 = (i + 1) / (float) n;
            Vec3 p0 = SunbornArt.ground(c, from.lerp(to, q0).add(0, .9, 0)).add(0, .04, 0), p1 = SunbornArt.ground(c, from.lerp(to, q1).add(0, .9, 0)).add(0, .04, 0);
            if (Math.abs(p1.y - p0.y) > 1.2) return;
            double w0 = .06 + .26 * far * q0 * .5, w1 = .06 + .26 * far * q1 * .5;
            float a0 = k * (1 - q0) * (1 - q0), a1 = k * (1 - q1) * (1 - q1);
            Vec3 l0 = p0.add(side.scale(w0)), l1 = p1.add(side.scale(w1)), r0 = p0.subtract(side.scale(w0)), r1 = p1.subtract(side.scale(w1));
            c.tri(l0, l1, r1, RED, a0, a1, a1);
            c.tri(l0, r1, r0, RED, a0, a1, a0);
        }
    }
    /** Where the lamp hangs on them, as {@code client/RelicLayer} has it: behind the hip on the other hand's side. */
    private static Vec3 hung(Canvas c, Active a, LivingEntity body) {
        double q = yaw(c, body) * DEG_TO_RAD, side = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1, tall = body.getBbHeight() / 1.8;
        Vec3 ahead = new Vec3(-Math.sin(q), 0, Math.cos(q)), left = new Vec3(ahead.z, 0, -ahead.x);
        return a.at(c).add(left.scale(.22 * side * tall)).add(ahead.scale(-.27 * tall)).add(0, .6 * tall, 0);
    }
}
