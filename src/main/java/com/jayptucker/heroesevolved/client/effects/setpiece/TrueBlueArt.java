package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientTrueBlue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.PALE;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.SUN;
import static com.jayptucker.heroesevolved.combo.TrueBlueGeometry.*;

/**
 * True Blue ({@code combo/TrueBlue}), drawn live from where the server says the two are with it
 * ({@link ClientTrueBlue}): a light in the palm of a hand held out; green down one arm and gold down the other, winding
 * together where the hands meet and turning blue; a thin line of where it will go; then the beam, as wide as what it burns
 * ({@link com.jayptucker.heroesevolved.combo.TrueBlueGeometry#wide}), green and gold still wound round its first stretch,
 * and the light of it on whatever stops it.
 */
final class TrueBlueArt {
    /** What the two make together. */
    static final float[] BLUE_LIGHT = {.16F, .5F, 1}, PALE_BLUE = {.45F, .78F, 1}, DEEP_BLUE = {.07F, .34F, 1};

    private TrueBlueArt() {}

    static boolean live() {
        if (!ClientTrueBlue.live().isEmpty()) return true;
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return false;
        for (AbstractClientPlayer p : level.players()) if (ClientArmPoseState.get(p.getId()) == ArmPose.BLUE_OFFER) return true;
        return false;
    }

    static void drawLive(Canvas c) {
        if (c.solid() || c.level == null) return;
        for (var p : c.level.players()) if (p instanceof AbstractClientPlayer body && ClientArmPoseState.get(p.getId()) == ArmPose.BLUE_OFFER) offered(c, body);
        for (ClientTrueBlue.Live live : ClientTrueBlue.live()) one(c, live);
    }

    /** A hand held out has its own power's light in it. */
    private static void offered(Canvas c, AbstractClientPlayer body) {
        float in = smooth(2, 9, ClientArmPoseState.ageTicks(body.getId())), clock = clock(c);
        boolean gold = ClientReserves.get(body.getId(), "sunborn") != null && ClientReserves.get(body.getId(), "aurora") == null;
        float[] tint = gold ? SUN : CAST;
        Vec3 at = hand(c, body, true).add(0, .1, 0);
        float beat = 1 + .1F * Mth.sin(clock * .3F);
        Radiance.glow(c, at, .3F * beat, tint, .75F * in, .35F, .5F, body.getId() % 7);
        Vec3[] b = across(Canvas.UP);
        for (int i = 0; i < 2; i++) {
            Vec3[] line = new Vec3[11];
            float[] w = new float[11], a = new float[11];
            for (int j = 0; j <= 10; j++) {
                float u = j / 10F;
                line[j] = on(at.add(0, .04 + .26 * u, 0), b, clock * .16 + i * Math.PI + u * 3.2, .13 * (1 - .6 * u));
                w[j] = .035F * (1 - .6F * u);
                a[j] = .8F * in * Mth.sin(Mth.PI * Math.min(1, u + .06F));
            }
            Radiance.plasma(c, line, w, a, tint, .4F, .4F, i * 2.1F);
        }
        Radiance.lamp(c, at, 3.2F, tint, .8F * in * beat, true, 0, .3F);
    }

    private static void one(Canvas c, ClientTrueBlue.Live live) {
        float k = c.partial(), t = live.age(k), spent = live.spent();
        Entity aurora = c.level.getEntity(live.aurora()), sunborn = c.level.getEntity(live.sunborn());
        Vec3 told = live.hands(k), way = live.way(k);
        // Whoever is on the right has their left hand in it.
        int side = live.side(live.aurora()) > 0 ? 1 : 0;
        Vec3 hands = meet(aurora, sunborn, side, told, t);
        Entity me = net.minecraft.client.Minecraft.getInstance().player;
        boolean mine = me != null && live.has(me.getId()) && me instanceof LivingEntity body && ConjureArt.self(body);
        if (mine) hands = mine(c, me, live.side(me.getId()), told, way);
        float out = 1 - smooth(spent, spent + 7, t);
        arm(c, aurora, side, hands, false, t, out);
        arm(c, sunborn, 1 - side, hands, true, t, out);
        knot(c, hands, t, spent, out);
        if (t < FIRE) line(c, hands, told, way, live.reach(k), t);
        else beam(c, live, hands, told, way, live.reach(k), t, mine);
    }

    /** Where their hands are, as drawn; where they should be if either isn't, or they are not there yet. */
    private static Vec3 meet(@Nullable Entity aurora, @Nullable Entity sunborn, int side, Vec3 told, float t) {
        BodyTrace.Limbs a = BodyTrace.of(aurora), b = BodyTrace.of(sunborn);
        if (a == null || b == null || t < JOIN - 2) return told;
        Vec3 mid = a.hand[side].lerp(b.hand[1 - side], .5);
        return mid.distanceToSqr(told) > .36 ? told : mid;
    }

    /** In your own view the hands are where you see your own, low to the side the other stands on, while you look along it. */
    private static Vec3 mine(Canvas c, Entity me, int side, Vec3 told, Vec3 way) {
        Vec3 look = me.getViewVector(c.partial()), right = right(me.getViewYRot(c.partial())), up = right.cross(look);
        Vec3 seen = c.camera().add(look.scale(1.05)).add(right.scale(-.44 * side)).subtract(up.scale(.42));
        if (me instanceof LivingEntity body) seen = OwnHand.at(c, body, (body.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) == side > 0, seen);
        return told.lerp(seen, smooth(.35F, .75F, (float) look.dot(way)));
    }

    // =====================================================================================================
    // Down their arms
    // =====================================================================================================

    /** The colour runs from the shoulder to the hand, and on into the light where they meet. */
    private static void arm(Canvas c, @Nullable Entity body, int side, Vec3 hands, boolean gold, float t, float out) {
        float runs = runs(t), k = (.75F + .5F * smooth(BLUE - 6, FIRE, t)) * out;
        if (runs <= 0 || k <= .01F || !(body instanceof LivingEntity one)) return;
        BodyTrace.Limbs l = ConjureArt.self(one) ? null : BodyTrace.of(body);
        Vec3 shoulder, elbow;
        if (l != null) { shoulder = l.shoulder[side]; elbow = l.elbow[side]; }
        else if (ConjureArt.self(one)) {
            // Your own arm: up from under the view to where the hands are.
            Vec3 look = one.getViewVector(c.partial());
            shoulder = hands.lerp(c.camera().subtract(look.scale(.1)).subtract(0, .55, 0), .72);
            elbow = shoulder.lerp(hands, .5).subtract(0, .07, 0);
        } else return;
        float seed = body.getId() % 13 * .37F + side, clock = clock(c);
        Vec3 along = hands.subtract(shoulder);
        Vec3[] b = across(norm(along));
        int turns = 3;
        for (int s = 0; s < turns; s++) {
            int n = 22;
            Vec3[] coil = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                Vec3 mid = u < .5F ? shoulder.lerp(elbow, u * 2) : elbow.lerp(hands, u * 2 - 1);
                // Green winds loose and wide like a curtain; gold keeps close, like veins.
                double r = (gold ? .11 : .17) * (1 - .45 * u) + .02 * Mth.sin(clock * .3F + u * 9 + s);
                coil[i] = on(mid, b, clock * (gold ? .1 : .17) + s * Mth.TWO_PI / turns + u * (gold ? 3.1 : 5.4), r);
                w[i] = (gold ? .05F : .065F) * (.7F + .3F * Mth.sin(Mth.PI * u));
                a[i] = .85F * k * unit((runs * 1.2F - u) * 7) * smooth(0, .08F, u);
            }
            Radiance.plasma(c, coil, w, a, gold ? (s == 0 ? PALE : SUN) : s == 2 ? VIOLET : CAST, gold ? .3F : .5F, gold ? .55F : .35F, seed + s * 1.9F);
        }
        Radiance.lamp(c, shoulder.lerp(hands, runs), 3, gold ? SUN : GREEN, .75F * k, true, 0, seed);
    }

    /** Where the hands meet the two run together, round and round each other, and it turns blue. */
    private static void knot(Canvas c, Vec3 at, float t, float spent, float out) {
        float in = smooth(RUNS + 6, RUNS + 20, t), blue = blue(t), on = power(t, spent), full = smooth(BLUE, FIRE, t);
        if (in <= 0 || out <= 0) return;
        float clock = clock(c), swell = 1 + .7F * full * (1 + .14F * Mth.sin(clock * 2.1F));
        double r = Mth.lerp(blue, .32F, .19F) * (1 + .5 * on);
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
        Radiance.glow(c, at, (.36F + .55F * blue) * swell, tint, in * out * (.55F + .45F * blue), .2F + .35F * blue, .45F, .3F);
        if (blue <= .05F) return;
        Radiance.glow(c, at, (.8F + 1.1F * on) * swell, BLUE_LIGHT, .4F * blue * out, .05F, .7F, 1.3F);
        Radiance.lamp(c, at, 5 + 8 * on, BLUE_LIGHT, out * (.8F * blue + 1.4F * on), true, 0, .2F);
        // The last of the light round them drawn in to it, faster and faster.
        float draws = smooth(BLUE - 4, BLUE + 6, t) * (1 - smooth(FIRE - 2, FIRE, t));
        if (draws > .01F) for (int i = 0; i < 9; i++) {
            float u = Mth.frac(clock * (.05F + .05F * full) + hash(i, 3)), from = 1 - u * u;
            Vec3 d = norm(new Vec3(hash(i, 5) - .5, hash(i, 6) - .45, hash(i, 7) - .5)), a = at.add(d.scale(.25 + 2.1 * from)), b = at.add(d.scale(.2 + 1.6 * from * from));
            Radiance.plasma(c, AuroraShapes.line(a, b, 4), new float[] {.01F, .025F, .03F, .025F, .01F}, new float[] {0, .7F * draws * u, draws * u, draws * u, 0},
                    i % 3 == 0 ? SUN : i % 3 == 1 ? CAST : PALE_BLUE, .2F, .6F, i);
        }
    }

    // =====================================================================================================
    // The beam
    // =====================================================================================================

    /** Where it will go: a hair of light down the middle of it, and as it nears a ring where it lands as wide as it will be. */
    private static void line(Canvas c, Vec3 hands, Vec3 told, Vec3 way, float reach, float t) {
        float k = smooth(BLUE - 8, BLUE + 4, t);
        if (k <= .01F || reach < 1) return;
        float near = smooth(BLUE, FIRE, t), flicker = .8F + .2F * Mth.sin(clock(c) * 1.7F);
        Vec3 end = told.add(way.scale(reach));
        Radiance.column(c, hands, end, .05F + .05F * near, .06F + .06F * near, .55F * k * flicker, .3F * k * flicker, PALE_BLUE, .8F, .4F);
        float r = (float) wide(reach);
        Radiance.halo(c, end.subtract(way.scale(.08)), way, r * (1.5F - .5F * near), .3F, BLUE_LIGHT, .6F * k * flicker, 0, .3F, .8F);
        Radiance.halo(c, end.subtract(way.scale(.08)), way, r, .12F, -Mth.HALF_PI, -Mth.HALF_PI + Mth.TWO_PI * near, PALE_BLUE, .9F * k, 0, .2F, 1.8F);
    }

    private static void beam(Canvas c, ClientTrueBlue.Live live, Vec3 hands, Vec3 told, Vec3 way, float reach, float t, boolean mine) {
        float power = power(t, live.spent()), clock = clock(c), thin = .3F + .7F * power, since = t - FIRE;
        if (power <= .01F || reach < .4F) return;
        // It is out to its end within three ticks.
        double front = reach * unit(.35F + since / 3);
        int n = 28;
        Vec3[] line = new Vec3[n + 1];
        float[] body = new float[n + 1], a = new float[n + 1], heart = new float[n + 1], ha = new float[n + 1], haze = new float[n + 1], za = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            // Short pieces near the hands and long ones far off, so it is smooth from wherever it is seen.
            double d = front * Math.pow(i / (double) n, 1.9);
            line[i] = told.add(way.scale(d)).add(hands.subtract(told).scale(joins(d)));
            float swell = 1 + .1F * Mth.sin((float) d * .5F - clock * 2.6F) + .06F * Mth.sin((float) d * 1.6F - clock * 4.3F), w = (float) wide(d) * thin * swell * unit((float) d * 1.2F + .35F);
            float far = live.stopped() || reach < RANGE - 1 ? 1 : 1 - smooth((float) front * .8F, (float) front, (float) d);
            // A column fades toward its edge, so one that looks as wide as the hole it makes is drawn wider than that. In
            // your own view, which is inside it, it is held to a shaft beside you that you can see past.
            if (mine) w *= Mth.lerp(smooth(3, 20, (float) d), .42F, 1);
            body[i] = w * 1.5F; a[i] = .72F * power * far;
            heart[i] = w * .6F; ha[i] = .62F * power * far;
            haze[i] = w * 2.7F; za[i] = .4F * power * far;
        }
        Radiance.column(c, line, haze, za, BLUE_LIGHT, .9F, .7F);
        Radiance.column(c, line, body, a, DEEP_BLUE, 1, .2F);
        Radiance.column(c, line, heart, ha, PALE_BLUE, .6F, .5F);
        winds(c, hands, told, way, front, power, thin, clock);
        // Rings of it run out along it.
        for (int i = 0; i < 6; i++) {
            double d = Mth.positiveModulo(since * 2.6 + i * 8.5, 51);
            if (d > front || d < 1.5) continue;
            float r = (float) wide(d) * (1.12F + .012F * (float) d) * thin;
            Radiance.halo(c, told.add(way.scale(d)), way, r, r * .28F, i % 2 == 0 ? PALE_BLUE : BLUE_LIGHT, .55F * power * (1 - (float) d / 54) * smooth(1.5F, 5, (float) d), 0, .35F, i * 1.3F);
        }
        for (int i = 0; i < 5; i++) {
            double d = 3 + i * 7.5;
            if (d < front) Radiance.lamp(c, told.add(way.scale(d)), 9, BLUE_LIGHT, 1.15F * power, false, 0, i * .9F);
        }
        if (since < 9) {
            // It goes: one ring off the hands, thrown wide.
            float u = since / 9, k = (1 - u) * (1 - u);
            Radiance.halo(c, hands.add(way.scale(.3 + 1.2 * u)), way, .4F + 3.4F * easeOut(u), .5F, PALE_BLUE, k, .2F, .3F, .6F);
            Radiance.glow(c, hands, 1.6F + 1.8F * u, PALE_BLUE, .8F * k, .5F, .4F, 2.2F);
        }
        struck(c, told, way, front, power, clock);
        if (live.stopped() && since > 1.5F) splash(c, told.add(way.scale(front)), way, (float) wide(front), power, clock);
    }

    /** How much of the way from where it truly runs to the hands as seen, {@code d} blocks out. */
    private static double joins(double d) { double k = Math.max(0, 1 - d / 3.5); return k * k * (3 - 2 * k); }

    /** Green and gold still wind round it for the first stretch, before it is one thing. */
    private static void winds(Canvas c, Vec3 hands, Vec3 told, Vec3 way, double front, float power, float thin, float clock) {
        double close = Math.min(front, 14);
        Vec3[] basis = across(way);
        for (int s = 0; s < 4; s++) {
            int m = 64;
            Vec3[] coil = new Vec3[m + 1];
            float[] cw = new float[m + 1], ca = new float[m + 1];
            for (int i = 0; i <= m; i++) {
                float u = i / (float) m;
                double d = close * u;
                Vec3 mid = told.add(way.scale(d)).add(hands.subtract(told).scale(joins(d)));
                coil[i] = on(mid, basis, d * .95 - clock * .95F + s * Math.PI / 2, wide(d) * .96 * thin * unit((float) d * .9F + .1F));
                cw[i] = (s < 2 ? .26F : .15F) * (1 - .4F * u) * unit((float) d * .5F + .3F);
                ca[i] = .85F * power * (1 - u) * unit((float) d * 2);
            }
            Radiance.plasma(c, coil, cw, ca, s % 2 == 0 ? GREEN : SUN, .45F, .22F, s * 2.3F);
        }
    }

    /** Whoever is in it is lit through. */
    private static void struck(Canvas c, Vec3 from, Vec3 way, double front, float power, float clock) {
        int most = 10;
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(way.scale(front))).inflate(WIDE + .5))) {
            Vec3 at = e.getBoundingBox().getCenter().subtract(e.position()).add(e.getPosition(c.partial()));
            double d = at.subtract(from).dot(way);
            if (d < 1.2 || d > front + .5 || at.distanceTo(from.add(way.scale(d))) > wide(d) + e.getBbWidth() * .5 || e.hurtTime <= 0) continue;
            float r = Math.max(e.getBbWidth(), e.getBbHeight() * .6F);
            Radiance.glow(c, at.subtract(way.scale(r * .5)), r * 1.15F, PALE_BLUE, .7F * power, .4F, .6F, e.getId() % 9);
            Radiance.halo(c, at.subtract(way.scale(r * .6)), way, r * (.6F + .5F * Mth.frac(clock * .25F)), r * .3F, PALE_BLUE, .8F * power * (1 - Mth.frac(clock * .25F)), 0, .4F, e.getId() % 5);
            if (--most <= 0) return;
        }
    }

    /** What it does to whatever stops it: white-hot in the middle, thrown back off the face of it in streaks. */
    private static void splash(Canvas c, Vec3 at, Vec3 way, float r, float power, float clock) {
        Vec3 off = at.subtract(way.scale(.25));
        Radiance.glow(c, off, r * 1.7F, PALE_BLUE, .85F * power, .6F, .6F, .9F);
        Radiance.glow(c, off, r * 3.1F, BLUE_LIGHT, .4F * power, .05F, .7F, 2.4F);
        Radiance.lamp(c, off.subtract(way.scale(.6)), 13, BLUE_LIGHT, 1.7F * power, true, 0, .5F);
        Vec3[] b = across(way);
        for (int i = 0; i < 16; i++) {
            float life = 5 + 4 * hash(i, 1), n = clock / life + hash(i, 2), u = Mth.frac(n);
            int turn = Mth.floor(n) * 31 + i;
            double a = Mth.TWO_PI * hash(turn, 4), out = 1.2 + 2.6 * hash(turn, 5), back = .5 + 2.2 * hash(turn, 6);
            Vec3 d = b[0].scale(Math.cos(a) * out).add(b[1].scale(Math.sin(a) * out)).subtract(way.scale(back));
            Vec3 head = off.add(d.scale(easeOut(u))).add(0, -.9 * u * u, 0), tail = off.add(d.scale(easeOut(Math.max(0, u - .2F)))).add(0, -.9 * Math.max(0, u - .2) * Math.max(0, u - .2), 0);
            float k = power * (1 - u) * Math.min(1, u * 6);
            Radiance.plasma(c, AuroraShapes.line(tail, head, 3), new float[] {.01F, .04F, .055F, .02F}, new float[] {0, .7F * k, k, .4F * k}, i % 4 == 0 ? SUN : i % 4 == 1 ? CAST : PALE_BLUE, .15F, .7F, i * .7F);
        }
        float ring = Mth.frac(clock * .16F);
        Radiance.halo(c, off, way, r * (1 + 1.5F * ring), .5F, PALE_BLUE, .8F * power * (1 - ring), 0, .5F, 3.1F);
    }
}
