package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.reborn.BeamFilm;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.SUN;
import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;

/**
 * Aurora and Sunborn going off together at Guynorman's table ({@code reborn/TrackerScene}): green and violet down one arm and
 * gold down the other, blue where the two hands meet, one straight beam out through his wall and across the sky, the pieces of
 * the wall, and the two of them after it: one standing in an aurora, the other lit up like noon. All of it is on
 * {@link com.jayptucker.heroesevolved.reborn.BeamGeometry}'s beats, by the level's clock, for everyone in the town.
 */
final class BeamArt {
    /** What the two make together. */
    static final float[] BLUE_LIGHT = {.16F, .5F, 1}, PALE_BLUE = {.45F, .78F, 1};
    private static final float[] MORNING = {1, .93F, .78F}, PLASTER = rgb(0xCFC8BA);

    private BeamArt() {}

    static boolean live() { return BeamFilm.shines(0) != null; }

    static void drawLive(Canvas c) {
        PictureHouse.Spot lab = BeamFilm.shines(c.partial());
        if (lab == null) return;
        float t = BeamFilm.clock(c.partial());
        Entity left = BeamFilm.hand(0), right = BeamFilm.hand(1);
        for (Entity e : new Entity[] {left, right}) if (e != null) BodyTrace.follow(e);
        Vec3 hands = meet(c, lab, left, right, t);
        if (t < SPENT) {
            // Whoever stands on the left reaches with their right arm, the other with their left (reborn/TrackerScene.reach).
            arm(c, left, 0, false, t);
            arm(c, right, 1, true, t);
            knot(c, hands, t);
        }
        if (t >= OFF && t < SPENT) beam(c, lab, hands, t);
        if (t >= OFF) { wall(c, lab, t - OFF); after(c, lab, left, right, t); }
    }

    private static Vec3 at(PictureHouse.Spot lab, Vec3 in) { return lab.at(in.x, in.y, in.z); }

    /** Where their hands really are, as drawn; where they should be, if either isn't. */
    private static Vec3 meet(Canvas c, PictureHouse.Spot lab, @Nullable Entity left, @Nullable Entity right, float t) {
        Vec3 told = at(lab, HANDS);
        Vec3 a = palm(c, left, 0), b = palm(c, right, 1);
        if (a == null || b == null || t >= SPENT - 6) return told;
        Vec3 mid = a.lerp(b, .5);
        return mid.distanceToSqr(told) > .36 ? told : mid;
    }
    private static @Nullable Vec3 palm(Canvas c, @Nullable Entity body, int side) {
        BodyTrace.Limbs l = BodyTrace.of(body);
        return l == null ? null : l.hand[side];
    }

    // =====================================================================================================
    // Down their arms
    // =====================================================================================================

    /** The colour runs from the shoulder to the hand, and on into the light where they meet. */
    private static void arm(Canvas c, @Nullable Entity body, int side, boolean gold, float t) {
        if (!(body instanceof LivingEntity one) || t < RUNS) return;
        BodyTrace.Limbs l = BodyTrace.of(body);
        float runs = runs(t), out = 1 - smooth(SPENT - 14, SPENT, t), k = (.75F + .5F * smooth(BLUE - 10, OFF, t)) * out;
        Vec3 shoulder, elbow, hand;
        if (l != null) { shoulder = l.shoulder[side]; elbow = l.elbow[side]; hand = l.hand[side]; }
        else if (ConjureArt.self(one)) {
            hand = AuroraShapes.hand(c, one, (one.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) == (side == 0));
            Vec3 look = one.getViewVector(c.partial());
            elbow = hand.subtract(look.scale(.3)).subtract(0, .24, 0);
            shoulder = elbow.subtract(look.scale(.2)).subtract(0, .2, 0);
        } else return;
        float seed = body.getId() % 13 * .37F + side;
        Vec3 heart = l != null ? l.chest : shoulder;
        if (gold) {
            Vec3[] whole = StirArt.fine(heart, shoulder, elbow, hand), reach = StirArt.fine(shoulder, elbow, hand);
            StirArt.gold(c, l == null ? whole : StirArt.skin(c, whole), 1.15F * runs, l == null ? .1F : .15F, k, seed);
            StirArt.gold(c, l == null ? reach : StirArt.skin(c, reach), 1.15F * runs, l == null ? .17F : .24F, .45F * k, seed + 4);
        } else {
            StirArt.wind(c, shoulder, hand.add(hand.subtract(shoulder).scale(.12)), .2, 0, runs, 2.2F, clock(c) * .16F, .17F, k, seed);
            StirArt.wind(c, shoulder, hand, .13, 0, runs, 2.6F, clock(c) * -.13F + 2, .1F, .8F * k, seed + 3);
            cord(c, StirArt.fine(shoulder, elbow, hand), .07F, .5F * k, runs, .4F, seed);
        }
        Radiance.lamp(c, shoulder.lerp(hand, runs), 3, gold ? SUN : GREEN, .75F * k, true, 0, seed);
    }

    /** Where the hands meet the two run together, round and round each other, and it turns blue. */
    private static void knot(Canvas c, Vec3 at, float t) {
        float in = smooth(RUNS + 10, HELD + 6, t), blue = blue(t), on = power(t), out = 1 - smooth(SPENT - 12, SPENT, t);
        if (in <= 0 || out <= 0) return;
        float clock = clock(c), swell = 1 + .5F * smooth(BLUE, OFF, t) * (1 + .12F * Mth.sin(clock * 2.1F));
        // Green and gold winding into the same knot, tighter as it goes blue.
        double r = Mth.lerp(blue, .3F, .15F);
        for (int i = 0; i < 4; i++) {
            Vec3[] line = new Vec3[15];
            float[] w = new float[15], a = new float[15];
            float tip = i * Mth.HALF_PI;
            Vec3 lean = norm(new Vec3(Math.cos(tip + .7) * .7, 1, Math.sin(tip + .7) * .7));
            Vec3[] b = across(lean);
            for (int j = 0; j < line.length; j++) {
                float u = j / 14F, turn = clock * (.22F + .3F * blue) + tip + u * 3.6F;
                line[j] = on(at, b, turn, r * (1 - .35 * u)).add(lean.scale(.06 * Mth.sin(turn * 2)));
                w[j] = .055F * (1.2F - u * .6F);
                a[j] = in * out * (.8F - .25F * on) * Mth.sin(Mth.PI * Math.min(1, u * 1.1F + .05F));
            }
            Radiance.plasma(c, line, w, a, Canvas.mix(i % 2 == 0 ? CAST : SUN, BLUE_LIGHT, blue), .5F, .35F + .4F * blue, i * 1.7F);
        }
        float[] tint = Canvas.mix(Canvas.mix(CAST, SUN, .5F), BLUE_LIGHT, blue);
        Radiance.glow(c, at, (.34F + .5F * blue) * swell, tint, in * out * (.55F + .45F * blue), .2F + .35F * blue, .45F, .3F);
        if (blue > .05F) {
            // (No corona: streamers of it burn to torn white paper against a pale wall by day.)
            Radiance.glow(c, at, (.75F + .8F * on) * swell, BLUE_LIGHT, .4F * blue * out, .05F, .7F, 1.3F);
            Radiance.lamp(c, at, 5 + 7 * on, BLUE_LIGHT, out * (.7F * blue + 1.3F * on), true, 0, .2F);
        }
    }

    // =====================================================================================================
    // The beam
    // =====================================================================================================

    private static void beam(Canvas c, PictureHouse.Spot lab, Vec3 hands, float t) {
        float power = power(t), clock = clock(c), thin = .35F + .65F * power;
        double front = front(t);
        if (power <= .01F || front < .5) return;
        Vec3 way = at(lab, along(10)).subtract(at(lab, along(9))).normalize();
        // Short pieces near the hands and long ones far off, so it is smooth from wherever it is seen.
        int n = 26;
        Vec3[] line = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1], wide = new float[n + 1], haze = new float[n + 1];
        Vec3 told = at(lab, HANDS);
        for (int i = 0; i <= n; i++) {
            double d = front * Math.pow(i / (double) n, 2.2);
            // From the hands as they are drawn, onto its own straight line within a block or two.
            line[i] = told.add(way.scale(d)).add(hands.subtract(told).scale(Math.max(0, 1 - d / 2)));
            float swell = 1 + .13F * Mth.sin((float) d * .55F - clock * 2.6F) + .07F * Mth.sin((float) d * 1.7F - clock * 4.1F), ends = unit((float) d * 1.6F + .3F);
            float far = 1 - smooth((float) front * .86F, (float) front, (float) d) * (front >= FAR - 1 ? 1 : .2F);
            w[i] = WIDE * 1.15F * thin * swell * ends * (1 + (float) d * .006F);
            wide[i] = w[i] * 2.6F;
            a[i] = power * far;
            haze[i] = .42F * power * far;
        }
        Radiance.column(c, line, wide, haze, BLUE_LIGHT, .9F, .7F);
        Radiance.column(c, line, w, a, BLUE_LIGHT, 1, .2F);
        float[] heart = new float[n + 1];
        for (int i = 0; i <= n; i++) heart[i] = w[i] * .42F;
        Radiance.column(c, line, heart, a, PALE_BLUE, .6F, .5F);
        // Green and gold still wind round it for the first stretch, before it is one thing.
        double close = Math.min(front, 11);
        Vec3[] basis = across(way);
        for (int s = 0; s < 2; s++) {
            int m = 34;
            Vec3[] coil = new Vec3[m + 1];
            float[] cw = new float[m + 1], ca = new float[m + 1];
            for (int i = 0; i <= m; i++) {
                float u = i / (float) m;
                double d = close * u;
                Vec3 mid = told.add(way.scale(d)).add(hands.subtract(told).scale(Math.max(0, 1 - d / 2)));
                coil[i] = on(mid, basis, d * 1.35 - clock * .95F + s * Math.PI, (WIDE * .95 + .1 * u) * thin * unit((float) d * 1.4F));
                cw[i] = .1F * (1 - .5F * u);
                ca[i] = .95F * power * (1 - u) * unit((float) d * 2);
            }
            Radiance.plasma(c, coil, cw, ca, s == 0 ? CAST : SUN, .45F, .5F, s * 2.3F);
        }
        Vec3 hole = at(lab, WALL);
        Radiance.lamp(c, hole.add(way.scale(1.5)), 11, BLUE_LIGHT, 1.3F * power, false, 0, .9F);
        Radiance.glow(c, hole, 1.5F * thin, BLUE_LIGHT, .7F * power, .25F, .4F, .8F);
    }

    // =====================================================================================================
    // The wall
    // =====================================================================================================

    /** What the wall was, thrown out over the grass, and the plaster dust of it on both sides. */
    private static void wall(Canvas c, PictureHouse.Spot lab, float age) {
        List<BlockState> was = BeamFilm.wall();
        if (c.solid() && !was.isEmpty() && age < 46) for (int i = 0; i < 54; i++) {
            double x = 5.2 + 4.6 * hash(i, 1), y = 2.1 + 2.7 * hash(i, 2), side = (x - WALL.x) * .05, speed = .34 + .5 * hash(i, 3);
            // Air slows them, and the ground is where they stop.
            double far = speed * 14 * (1 - Math.exp(-age / 14)), up = (.12 + .22 * hash(i, 4)) * age - .036 * age * age;
            double h = Math.max(1.06, y + up);
            boolean lies = y + up <= 1.06;
            float s = .07F + .17F * hash(i, 5) * hash(i, 6), spin = lies ? i : age * (.12F + .3F * hash(i, 7)) + i, gone = 1 - smooth(34, 46, age);
            c.block(was.get(i % was.size()), lab.at(x + side * far * 2, h, 31.6 + far), s * gone, s * gone, s * (.5F + .5F * hash(i, 8)) * gone, spin, lies ? 0 : spin * .8F, lies ? 0 : i);
        }
        if (!c.soft() || age > 110) return;
        for (int i = 0; i < 26; i++) {
            boolean in = i % 4 == 0;
            float burst = 1 - (float) Math.exp(-age / (5 + 5 * hash(i, 11))), r = .4F + (.9F + .8F * hash(i, 12)) * burst * (in ? .6F : 1);
            float alpha = (in ? .3F : .55F) * unit(age / 2) * (1 - smooth(in ? 40 : 55, in ? 80 : 110, age + 16 * hash(i, 13)));
            if (alpha <= .01F) continue;
            double a = Mth.TWO_PI * hash(i, 14), x = WALL.x + Math.cos(a) * (.6 + 1.7 * burst), y = WALL.y - .4 + Math.sin(a) * (.4 + 1.1 * burst) - .006 * age, z = in ? 30.6 - 2.2 * burst * hash(i, 15) : 32 + (2 + 6.5 * hash(i, 16)) * burst;
            c.cloud(lab.at(x, Math.max(y, 1.2), z), r, r * .85F, r, i, i * 1.1F + age * .008F, alpha, Shades.smoke(c, PLASTER, 0));
        }
    }

    // =====================================================================================================
    // After it
    // =====================================================================================================

    /** One of them stands in an aurora; the other is lit up like noon; and the morning comes in through the hole. */
    private static void after(Canvas c, PictureHouse.Spot lab, @Nullable Entity left, @Nullable Entity right, float t) {
        float in = smooth(OFF + 6, SPENT + 2, t), k = in * (1 - .55F * smooth(CLOCK, LOOKS, t)) * (1 - smooth(END - 4, END + 26, t));
        if (k > .01F) {
            if (left != null && !(left instanceof LivingEntity own && ConjureArt.self(own))) aurora(c, left, k);
            if (right != null && !(right instanceof LivingEntity own && ConjureArt.self(own))) noon(c, right, left == right ? .55F * k : k);
        }
        // What the hole lets in, on the dust: only by day.
        float day = smooth(.35F, .8F, c.daylight) * smooth(8, 34, t - OFF) * (1 - smooth(END, END + 28, t));
        if (day <= .01F) return;
        for (int i = 0; i < 3; i++) {
            double x = 6 + 1.5 * i;
            Radiance.shaft(c, lab.at(x, 4.6 - .3 * (i % 2), 31.4), lab.at(x + .5, 1.05, 24.6 + .7 * i), .5F, .95F, MORNING, .3F * day, 3, .65F, i * 1.9F);
        }
    }

    /** Curtains of it stand round them, open to the front, and what they light. */
    private static void aurora(Canvas c, Entity body, float k) {
        Vec3 feet = body.getPosition(c.partial());
        float clock = clock(c), back = (body.getViewYRot(c.partial()) - 90) * Mth.DEG_TO_RAD;
        for (int i = 0; i < 3; i++) {
            int n = steps(c, feet, 26);
            double r = .62 + .2 * i, half = 2.05 - .35 * i, high = 2.5 + .35 * i;
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int j = 0; j <= n; j++) {
                double u = 2.0 * j / n - 1, a = back + u * half + .16 * Math.sin(clock * .03 + i), fold = 1 + .1 * Math.sin(u * 7 + clock * .08 + i * 2);
                hem[j] = feet.add(Math.cos(a) * r * fold, .04 + .1 * i, Math.sin(a) * r * fold);
                top[j] = hem[j].add(Math.cos(a) * .22, high * (.8 + .2 * Math.sin(u * 5 - clock * .06 + i)), Math.sin(a) * .22);
            }
            curtain(c, hem, top, clock, look().rows(7).open(Math.max(3, n / 4)).rayMin(.25F).alpha((.8F - .14F * i) * k).seed(i * 2.7F + .4F).rise(1.05F * k + .1F));
        }
        Radiance.lamp(c, feet.add(0, 1.2, 0), 5, GREEN, .8F * k, true, 0, .4F);
    }

    /** The light comes out of them. */
    private static void noon(Canvas c, Entity body, float k) {
        BodyTrace.Limbs l = BodyTrace.of(body);
        Vec3 feet = body.getPosition(c.partial()), crown = l == null ? feet.add(0, body.getBbHeight(), 0) : l.crown, heart = l == null ? feet.add(0, 1.2, 0) : l.chest;
        SunbornShapes.aura(c, feet, crown, .12F, .85F * k, SunbornShapes.GOLD);
        if (l != null) for (int side = 0; side < 2; side++) StirArt.gold(c, StirArt.skin(c, StirArt.fine(l.chest, l.shoulder[side], l.elbow[side], l.hand[side])), 1.2F, .15F, .85F * k, side + 5);
        Radiance.glow(c, heart, 1.3F, SUN, .38F * k, .06F, .5F, .7F);
        Radiance.lamp(c, heart, 7, SUN, 1.25F * k, true, 0, .5F);
    }
}
