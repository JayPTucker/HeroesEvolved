package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.reborn.LastNightFilm;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Holds;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.fbm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.noise;

/**
 * The last night's shield from out there (docs/guynorman.md, "The last night"). Two beams come up out of the air over Noonday, hers green and theirs gold,
 * winding toward each other; <b>where they meet they are one light, and it is blue</b>, and that bends over and runs once round the Earth. Out of it, as it passes,
 * the shield opens: her curtain up over the top of the world, their rays down under it. It has just closed when the flare breaks on it. And where it is struck the one light comes
 * apart into two again: <b>between the green and the gold there is a line that neither of them reaches</b>, and the fire finds it, while Peter is still
 * saying that it holds.
 * <p>
 * Once more at the end of it: what is left of the shield goes out, and the flare has been pushed off. It stands there. It is still a third of the sky.
 * <p>
 * A stage of its own in space ({@link SpaceStage}), the Earth in its middle and a few blocks across, for that is what {@link Radiance}'s looks are made for;
 * {@link LastNightFilm} turns the lens the way {@link #look} says.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastNightSpace {
    private static final float PI = Mth.PI, TAU = Mth.TWO_PI;
    private static final float[] GREEN = rgb(0x4FE39A), TEAL = rgb(0x37CDBE), PALE = rgb(0xE4FFEE), GOLD = rgb(0xFFC85E), SUN = rgb(0xFFA834), CREAM = rgb(0xFFEFC4), WHITE = rgb(0xFFFBEF),
            RED = rgb(0xC23A0E), ORANGE = rgb(0xF0661A), HOT = rgb(0xFFC04E), AIR = rgb(0x6FAEFF), CLOUD = rgb(0xF2F7FF), BLUE = {.16F, .5F, 1}, PALE_BLUE = {.55F, .82F, 1};
    /** Half of the Earth, a block of the game's; and the ball the shield is round it. */
    private static final double EARTH = 4, SHIELD = 7.5;
    /** Where the flare comes from; what lies on Aurora's side of the line between them; and Noonday, which is on that line; and which way round it goes from there. */
    private static final Vec3 FROM = new Vec3(.985, .1, .14).normalize(), HERS = side(), NOONDAY = across(new Vec3(-.36, .1, .93)), ON = HERS.cross(NOONDAY);
    /** How the Earth is turned; and how far off its middle Noonday is. */
    private static final Vec3[] AXES = turned(24, 17);
    private static final double GROUND = EARTH / Math.max(Math.abs(NOONDAY.dot(AXES[0])), Math.max(Math.abs(NOONDAY.dot(AXES[1])), Math.abs(NOONDAY.dot(AXES[2]))));
    /** As big as a ball, for whoever has a round sun, and how high its clouds are; and how far from its middle Noonday is on either. */
    private static final double BALL = EARTH * 1.24, CLOUDS = BALL * 1.025;
    private static double ground() { return DriftSunArt.round() ? BALL : GROUND; }
    /** How far round they are by the time they are up. */
    private static final double BEND = .42;
    private static final float LENS = 60;

    private LastNightSpace() {}

    private static Vec3 side() { Vec3 up = new Vec3(-.2, .96, -.16); return up.subtract(FROM.scale(up.dot(FROM))).normalize(); }
    private static Vec3 across(Vec3 v) { return v.subtract(HERS.scale(v.dot(HERS))).normalize(); }
    private static Vec3[] turned(double yaw, double pitch) {
        double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
        Vec3 x = new Vec3(Math.cos(a), 0, Math.sin(a)), z = new Vec3(-Math.sin(a), 0, Math.cos(a)), up = new Vec3(0, 1, 0);
        Vec3 y = up.scale(Math.cos(b)).add(z.scale(Math.sin(b)));
        return new Vec3[] {x, y, x.cross(y)};
    }

    // ------------------------------------------------------------------ the lens

    private static boolean far(float t) { return t >= Holds.FAR; }

    /** Over Noonday as they come up past it, and with them; then back, until all of it is in sight. */
    private static Vec3 eye(float t) {
        if (far(t)) { float in = (t - Holds.FAR) / (Holds.NIGHT - Holds.FAR); return new Vec3(-.24, .17, .97).normalize().scale(25.5 - 1.6 * in); }
        Vec3 low = NOONDAY.scale(ground() + .6).add(HERS.scale(-3.4)).add(ON.scale(-.7)), up = NOONDAY.scale(ground() + 2.2).add(HERS.scale(-4.8)).add(ON.scale(-.9));
        Vec3 last = new Vec3(.12, .2, .97).normalize().scale(24.4 - 1.4 * Math.max(0, (t - Holds.CLOSED) / (Holds.HANDS - Holds.CLOSED)));
        return low.lerp(up, smooth(Holds.ROUND - 16, Holds.MEET + 12, t)).lerp(last, smooth(Holds.MEET - 8, Holds.CLOSED + 8, t)).add(shaken(t));
    }
    private static Vec3 shaken(float t) {
        float since = t - Holds.BREAKS;
        if (since < 0) return Vec3.ZERO;
        double k = .2 * Math.exp(-since * .09) + .028;
        return new Vec3(Math.sin(since * 1.9) * k, Math.sin(since * 2.6 + 1) * k, 0);
    }
    /** The way the lens looks at {@code t}. */
    public static Vec3 look(float t) {
        if (far(t)) return new Vec3(7, .2, 0).subtract(eye(t)).normalize();
        Vec3 at = way(Mth.lerp(smooth(Holds.ROUND - 6, Holds.MEET, t), .4, .85)).lerp(Vec3.ZERO, smooth(Holds.MEET - 6, Holds.MEET + 46, t)).add(2.8 * smooth(Holds.CLOSED - 40, Holds.BREAKS, t), 0, 0);
        return at.subtract(eye(t)).normalize();
    }
    /** How the lens is turned: up is away from the ground while they come up off it, and north by the time all of it is in sight. */
    private static float roll(float t) {
        if (far(t)) return 0;
        Vec3 look = look(t), right = look.cross(new Vec3(0, 1, 0)).normalize(), over = right.cross(look), up = NOONDAY.lerp(new Vec3(0, 1, 0), smooth(Holds.MEET - 4, Holds.CLOSED - 30, t));
        return (float) Math.atan2(up.dot(right), up.dot(over));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = LastNightFilm.space(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t >= 0) SpaceStage.stage(event, eye(t), LENS, roll(t), t, LightTexture.FULL_BRIGHT, c -> draw(c, t), null);
    }

    private static void draw(Canvas c, float t) {
        // (There is no day out here for light to be lost in.)
        c.daylight = 0;
        DriftArt.sky(c, t, 0, new Vec3(0, 0, -1));
        boolean far = far(t);
        // How far off the front of it still is, or by how much it is past.
        double front = far ? Mth.lerp(1 - Math.pow(1 - Mth.clamp((t - Holds.FAR + 4) / 88, 0, 1), 2.2), -16, 16) + .25 * Math.sin(t * .07) : SHIELD + .24 + (Holds.BREAKS - t) * 1.84;
        float near = far ? .55F : smooth(210, 20, (float) front), hit = far ? 0 : smooth(Holds.BREAKS - 1, Holds.BREAKS + 9, t), left = far ? 1 - smooth(Holds.FAR + 4, Holds.FAR + 74, t) : 1;
        if (c.solid()) { earth(c, t, near * (1 - .5F * hit), left); return; }
        if (c.glow()) {
            // What is coming lights that side of everything first.
            c.glow(FROM.scale(Math.min(200, front + 20)), (float) Math.min(60, 10.4 + front * .3), ORANGE, .75F * near);
            c.glow(FROM.scale(4.8), 6, ORANGE, .3F * near * (1 - .4F * hit));
        }
        else air(c, t);
        flare(c, t, front, far);
        if (left > .01F) {
            curtain(c, t, hit, left);
            rays(c, t, hit, left);
            one(c, t, left);
        }
        if (!far) { limb(c, t); struck(c, t, hit); leaks(c, t); }
        else masts(c, t, front);
    }

    // ------------------------------------------------------------------ the Earth

    private static final int PIXELS = 32;
    /** Every pixel of its six sides by day and by night, once: seas, land and ice, and the lights of what stood on it. */
    private static float[][] days, nights;
    private static void paint() {
        days = new float[6 * PIXELS * PIXELS][];
        nights = new float[6 * PIXELS * PIXELS][];
        float[] p = new float[3];
        for (int face = 0; face < 6; face++) {
            int n = face / 2, u = (n + 1) % 3, v = (n + 2) % 3, side = face % 2 == 0 ? 1 : -1;
            for (int i = 0; i < PIXELS; i++) for (int j = 0; j < PIXELS; j++) {
                p[n] = side; p[u] = (2 * i + 1F) / PIXELS - 1; p[v] = (2 * j + 1F) / PIXELS - 1;
                float ragged = noise(p[0] * 4 + 9, p[1] * 2, p[2] * 4 + 5), off = Mth.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                boolean ice = n == 1 ? Math.max(Math.abs(p[0]), Math.abs(p[2])) < .62F + .5F * ragged : Math.abs(p[1]) > .74F + .3F * ragged;
                float[] day = new float[4], night = new float[4];
                DriftSunArt.paint(p[0] / off, p[1] / off, p[2] / off, ice, 1, day);
                DriftSunArt.paint(p[0] / off, p[1] / off, p[2] / off, ice, 0, night);
                // (Each pixel its own, as on a block.)
                float grain = .92F + .16F * hash(4201 + face, i * PIXELS + j);
                for (int q = 0; q < 3; q++) day[q] = Math.min(1, day[q] * grain);
                int k = (face * PIXELS + i) * PIXELS + j;
                days[k] = day; nights[k] = night;
            }
        }
    }

    /** A block of the game's (and a ball of the same squares where the sun is round), lit by the sun it has, by what is coming, and by each light of theirs that goes over it. */
    private static void earth(Canvas c, float t, float near, float left) {
        if (days == null) paint();
        Vec3 sun = FROM.add(new Vec3(-.1, .55, .8)).normalize(), eye = c.camera();
        boolean ball = DriftSunArt.round();
        float[] col = new float[4];
        for (int face = 0; face < 6; face++) {
            int n = face / 2, u = (n + 1) % 3, v = (n + 2) % 3, side = face % 2 == 0 ? 1 : -1;
            Vec3 out = AXES[n].scale(side), mid = out.scale(EARTH);
            if (!ball && out.dot(eye.subtract(mid)) <= 0) continue;
            float day = Mth.clamp((float) out.dot(sun) * .95F + .16F, .05F, .9F);
            Vec3 du = AXES[u].scale(2 * EARTH / PIXELS), dv = AXES[v].scale(2 * EARTH / PIXELS), from = mid.subtract(AXES[u].scale(EARTH)).subtract(AXES[v].scale(EARTH));
            for (int i = 0; i < PIXELS; i++) for (int j = 0; j < PIXELS; j++) {
                int k = (face * PIXELS + i) * PIXELS + j;
                Vec3 p00 = from.add(du.scale(i)).add(dv.scale(j)), p10 = p00.add(du), p01 = p00.add(dv), p11 = p10.add(dv), up = p00.add(p11).scale(.5).normalize();
                if (ball) {
                    if (up.dot(eye.subtract(up.scale(BALL))) <= -.2) continue;
                    p00 = p00.normalize().scale(BALL); p10 = p10.normalize().scale(BALL); p01 = p01.normalize().scale(BALL); p11 = p11.normalize().scale(BALL);
                    day = Mth.clamp((float) up.dot(sun) * 1.1F + .12F, 0, .88F);
                }
                for (int q = 0; q < 3; q++) col[q] = Mth.lerp(day, nights[k][q], days[k][q]);
                lit(up, t, near, left, col);
                c.v(p00.x, p00.y, p00.z, col, 1); c.v(p10.x, p10.y, p10.z, col, 1); c.v(p11.x, p11.y, p11.z, col, 1);
                c.v(p00.x, p00.y, p00.z, col, 1); c.v(p11.x, p11.y, p11.z, col, 1); c.v(p01.x, p01.y, p01.z, col, 1);
            }
        }
    }
    /** What falls on the ground that way off its middle: blue under where the one light has gone, green and gold under the two halves, and red from the flare. */
    private static void lit(Vec3 n, float t, float near, float left, float[] col) {
        float off = (float) n.dot(HERS), f = round(n);
        float under = (float) Holds.round(t) > 0 ? smooth(-.02F, .03F, (float) Holds.round(t) - f) * (float) Math.exp(-off * off * 9) * left : 0;
        float open = open(f, t) * left, here = far(t) ? 0 : (float) (Holds.rises(t) * Math.exp(-n.distanceToSqr(NOONDAY) * 9)), hot = near * (float) Math.max(0, n.dot(FROM));
        float[] half = off > 0 ? TEAL : SUN;
        for (int q = 0; q < 3; q++) col[q] = Math.min(1, col[q] + BLUE[q] * .42F * under + half[q] * .13F * open + (GREEN[q] + GOLD[q]) * .3F * here + ORANGE[q] * .75F * hot);
    }

    /** Clouds that stand off it, as the game's do: flat, square and white; and the thin air. */
    private static void air(Canvas c, float t) {
        Vec3 eye = c.camera();
        Radiance.glow(c, Vec3.ZERO, 7.4F, AIR, .3F, 0, .2F, 2.1F);
        boolean ball = DriftSunArt.round();
        int cells = 20;
        double at = EARTH * 1.035, step = 2 * at / cells;
        Vec3 sun = FROM.add(new Vec3(-.1, .55, .8)).normalize();
        for (int face = 0; face < 6; face++) {
            int n = face / 2, u = (n + 1) % 3, v = (n + 2) % 3;
            Vec3 out = AXES[n].scale(face % 2 == 0 ? 1 : -1), mid = out.scale(at);
            if (!ball && out.dot(eye.subtract(mid)) <= 0) continue;
            float day = .3F + .6F * Mth.clamp((float) out.dot(sun) + .2F, 0, 1);
            float[] col = {CLOUD[0] * day, CLOUD[1] * day, CLOUD[2] * day};
            Vec3 du = AXES[u].scale(step), dv = AXES[v].scale(step), from = mid.subtract(AXES[u].scale(at)).subtract(AXES[v].scale(at));
            for (int i = 0; i < cells; i++) for (int j = 0; j < cells; j++) {
                float much = fbm(i * .31F + face * 7.7F, j * .16F + 3, face * 2.3F + 11, 3);
                if (much < .56F) continue;
                Vec3 p00 = from.add(du.scale(i)).add(dv.scale(j)), p10 = p00.add(du), p01 = p00.add(dv), p11 = p10.add(dv);
                float a = much > .62F ? .72F : .4F;
                if (ball) {
                    Vec3 up = p00.add(p11).scale(.5).normalize();
                    if (up.dot(eye.subtract(up.scale(CLOUDS))) <= 0) continue;
                    p00 = p00.normalize().scale(CLOUDS); p10 = p10.normalize().scale(CLOUDS); p01 = p01.normalize().scale(CLOUDS); p11 = p11.normalize().scale(CLOUDS);
                    day = .3F + .6F * Mth.clamp((float) up.dot(sun) + .2F, 0, 1);
                    for (int q = 0; q < 3; q++) col[q] = CLOUD[q] * day;
                }
                c.tri(p00, p10, p11, col, a, a, a);
                c.tri(p00, p11, p01, col, a, a, a);
            }
        }
    }

    // ------------------------------------------------------------------ the light of the two of them

    private static Vec3 ring(double th) { return NOONDAY.scale(Math.cos(th)).add(ON.scale(Math.sin(th))); }
    /** Where the light goes: up from Noonday as {@code s} goes from 0 to 1, bending over as whatever goes round the Earth has to; and once round it as that goes on to 2. */
    private static Vec3 way(double s) {
        if (s > 1) return ring(BEND + (s - 1) * TAU).scale(SHIELD);
        s = Math.max(0, s);
        return ring(BEND * s * s * s).scale(Mth.lerp(1 - Math.pow(1 - s, 2), ground(), SHIELD));
    }
    /** How far round from where they met what is that way off the middle lies, 0 to 1. */
    private static float round(Vec3 n) { return (float) (Mth.positiveModulo(Math.atan2(n.dot(ON), n.dot(NOONDAY)) - BEND, TAU) / TAU); }
    /** How far the shield has opened out of the light that far round, 0 to 1: it follows it, and is all there just before the flare is. */
    private static float open(float f, float t) {
        float gone = far(t) ? 2 : (float) Holds.round(t) + .52F * Mth.clamp((t - Holds.CLOSED) / (Holds.BREAKS - 2F - Holds.CLOSED), 0, 1);
        return smooth(0, .5F, gone - f);
    }
    /** How far from the line either of the two is again, at that far round: most where it is struck. */
    private static double apart(double th, float t) {
        float k = far(t) ? 1.5F : smooth(Holds.BREAKS + 8, Holds.HANDS + 10, t);
        if (k <= 0) return 0;
        double struck = Math.cos(th - Math.atan2(FROM.dot(ON), FROM.dot(NOONDAY)));
        return 1.4 * k * smooth(-.25F, .9F, (float) struck) * (.75 + .5 * noise((float) th * 5, t * .03F, 7));
    }

    /** One of the two: wide apart where they leave the ground, wound round each other by the time they are up, and round each other from there on. */
    private static Vec3 strand(double s, float t, boolean hers) {
        Vec3 at = way(s), along = way(s + .004).subtract(way(s - .004)).normalize(), over = along.cross(HERS).normalize();
        double up = Math.min(1, Math.max(0, s)), turn = (hers ? PI / 2 : -PI / 2) + (3.6 - .04 * Math.min(Holds.BREAKS - Holds.ROUND, t - Holds.ROUND)) * up * up + Math.max(0, s - 1) * TAU * 11, wide = Mth.lerp(smooth(0, .95F, (float) up), .52, .13);
        Vec3 off = HERS.scale(Math.cos(turn) * wide).add(over.scale(Math.sin(turn) * wide));
        return s <= 1 ? at.add(off) : at.add(off).add(HERS.scale((hers ? 1 : -1) * apart(BEND + (s - 1) * TAU, t)));
    }

    private static void one(Canvas c, float t, float left) {
        float up = far(t) ? 1 : (float) Holds.rises(t), run = far(t) ? 1 : (float) Holds.round(t), beat = .92F + .08F * Mth.sin(t * .7F);
        // The two of them on their way up. They thin once what they are for is there, and never quite go: it hangs on them.
        float still = far(t) ? 0 : 1 - .45F * smooth(Holds.CLOSED, Holds.BREAKS, t);
        if (still > 0) for (int k = 0; k < 2; k++) {
            boolean hers = k == 0;
            int n = 44;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], haze = new float[n + 1], a = new float[n + 1], heart = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float s = up * i / n;
                p[i] = strand(s, t, hers);
                w[i] = .17F * (1 + .1F * Mth.sin(i * .9F - t * .8F)); haze[i] = .46F; heart[i] = .075F;
                // (It comes up out of a light on the ground, and has no end there to be seen.)
                a[i] = still * beat * Math.min(1, (n - i) / 3F + (up >= 1 ? 1 : .25F)) * smooth(-1, 5, i / Math.max(.2F, up) * .5F);
            }
            float[] tint = hers ? GREEN : SUN;
            Radiance.column(c, p, haze, scaled(a, .5F), tint, 1, k * 1.7F);
            Radiance.plasma(c, p, w, scaled(a, .8F), tint, .35F, .3F, 3 + k * 2.3F);
            Radiance.column(c, p, heart, scaled(a, .6F), hers ? PALE : CREAM, .6F, k * 2.9F);
            if (up < 1) Radiance.glow(c, p[n], .6F, hers ? PALE : CREAM, .9F, .5F, .3F, k);
            // (Towards the lens, or the ground cuts it in half.)
            Radiance.glow(c, p[0].add(c.camera().subtract(p[0]).normalize().scale(.7)), .65F, tint, .85F * still, .35F, .35F, 5 + k);
        }
        // Where they meet.
        float met = t - Holds.MEET;
        if (!far(t) && met > -4 && met < 40) {
            float in = smooth(-4, 1, met) * (1 - smooth(2, 38, met));
            Vec3 at = way(1);
            Radiance.glow(c, at, 1.1F + 1.9F * in, PALE_BLUE, in, .6F, .4F, 1.4F);
            if (met > 0) Radiance.halo(c, at, way(1.004).subtract(way(.996)), .25F + met * .11F, .3F, PALE_BLUE, (1 - met / 40) * .8F, .15F, .3F, 2.2F);
        }
        if (run <= 0) return;
        // The one light, round it.
        int n = Math.max(6, (int) (150 * run));
        Vec3[] p = new Vec3[n + 1], green = new Vec3[n + 1], gold = new Vec3[n + 1];
        float[] haze = new float[n + 1], body = new float[n + 1], core = new float[n + 1], thread = new float[n + 1], a = new float[n + 1], own = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = run * i / n, behind = run - s;
            double th = BEND + s * TAU, off = apart(th, t);
            p[i] = way(1 + s); green[i] = strand(1 + s, t, true); gold[i] = strand(1 + s, t, false);
            float swell = 1 + .12F * Mth.sin(s * 60 - t * 1.1F) + .5F * (run < 1 ? smooth(.08F, 0, behind) : 0);
            haze[i] = .72F * swell; body[i] = .3F * swell; core[i] = .12F * swell; thread[i] = .15F;
            float whole = (float) Math.max(0, 1 - off * 2.4), torn = left >= 1 ? 1 : smooth(1 - left - .25F, 1 - left + .1F, noise((float) th * 4, 3, t * .01F));
            a[i] = whole * torn * beat * (run < 1 ? (.74F + .26F * smooth(.3F, 0, behind)) * Math.min(1, (n - i) / 3F) : .8F);
            // As they come apart each of them is itself again.
            own[i] = torn * (.6F + .4F * Math.min(1, (float) off * 2)) * (.8F + .2F * Mth.sin((float) off * 20 + t));
        }
        Radiance.column(c, p, haze, scaled(a, .6F), BLUE, 1, .7F);
        Radiance.column(c, p, body, scaled(a, .8F), BLUE, .9F, .2F);
        Radiance.plasma(c, green, thread, own, GREEN, .3F, .25F, 1.1F);
        Radiance.plasma(c, gold, thread, own, SUN, .3F, .25F, 4.3F);
        Radiance.column(c, p, core, scaled(a, .75F), PALE_BLUE, .6F, .5F);
        if (run < 1) {
            // The head of it.
            Radiance.glow(c, p[n - 1], 1.5F, BLUE, .9F, .2F, .4F, 3.3F);
            Radiance.glow(c, p[n - 1], .8F, PALE_BLUE, 1, .75F, .3F, .6F);
        }
        // Round, and back to where it came from: it is whole, and a light goes all the way round it.
        float closed = t - Holds.CLOSED;
        if (!far(t) && closed > -3 && closed < 30) {
            float in = smooth(-3, 1, closed) * (1 - smooth(1, 28, closed));
            Vec3 at = way(1);
            Radiance.glow(c, at, 1.2F + 2.4F * in, PALE_BLUE, in, .65F, .4F, 6.1F);
            if (closed > 0) for (int d = -1; d <= 1; d += 2) Radiance.glow(c, ring(BEND + d * PI * Math.min(1, closed / 14)).scale(SHIELD), 1, PALE_BLUE, .9F * (1 - closed / 30), .5F, .3F, d);
        }
    }
    private static float[] scaled(float[] a, float by) { float[] out = new float[a.length]; for (int i = 0; i < a.length; i++) out[i] = a[i] * by; return out; }

    // ------------------------------------------------------------------ the shield

    /** Hers: a curtain hung upward, out of the light and over the top of the world. */
    private static void curtain(Canvas c, float t, float hit, float left) {
        if (!c.soft() || (float) Holds.round(t) <= 0 && !far(t)) return;
        int cols = 120, rows = 16;
        Vec3[][] at = new Vec3[cols + 1][rows + 1];
        float[][] a = new float[cols + 1][rows + 1], lit = new float[cols + 1][rows + 1];
        Vec3 eye = c.camera();
        for (int j = 0; j <= cols; j++) {
            float f = j / (float) cols, open = open(f, t);
            double th = BEND + f * TAU, low = .02 + apart(th, t) / SHIELD;
            for (int i = 0; i <= rows; i++) {
                float u = i / (float) rows;
                double el = Mth.lerp(u, low, Math.max(low + .01, open * PI / 2)), folds = 1 + .016 * Math.sin(th * 13 + t * .045 + u * 2) * Math.cos(el);
                Vec3 n = ring(th).scale(Math.cos(el)).add(HERS.scale(Math.sin(el)));
                at[j][i] = n.scale(SHIELD * folds);
                float rim = 1 - (float) Math.abs(n.dot(eye.subtract(at[j][i]).normalize())), struck = hit * smooth(.1F, 1, (float) n.dot(FROM));
                a[j][i] = Mth.clamp(open * 6, 0, 1) * left * (.26F + .6F * rim * rim + .3F * struck);
                lit[j][i] = .25F + 1.4F * struck + 1.2F * (1 - open) * u;
            }
        }
        if (Radiance.weaves()) Radiance.veil(c, at, a, lit, 9, 0, .45F, .55F, 1.2F, 2.4F);
        else for (int j = 0; j < cols; j++) for (int i = 0; i < rows; i++) quad(c, at[j][i], at[j + 1][i], at[j + 1][i + 1], at[j][i + 1], TEAL, a[j][i] * .5F, a[j + 1][i] * .5F, a[j + 1][i + 1] * .5F, a[j][i + 1] * .5F);
    }

    /** Theirs: rays, straight down out of it, to where they meet under the world. */
    private static void rays(Canvas c, float t, float hit, float left) {
        if ((float) Holds.round(t) <= 0 && !far(t)) return;
        int cols = 180, rows = 9;
        Vec3 eye = c.camera();
        float body = left * (c.soft() ? .5F : .42F);
        Vec3[][] at = new Vec3[2][rows + 1];
        float[][] a = new float[2][rows + 1];
        for (int j = 0; j <= cols; j++) {
            float f = j / (float) cols, open = open(f, t);
            double th = BEND + f * TAU, low = .02 + apart(th, t) / SHIELD;
            float ray = .5F + .5F * Mth.sin((float) th * 30 + 2 * Mth.sin((float) th * 7));
            ray *= ray * ray;
            for (int i = 0; i <= rows; i++) {
                float u = i / (float) rows;
                double el = Mth.lerp(u, low, Math.max(low + .01, open * PI / 2));
                Vec3 n = ring(th).scale(Math.cos(el)).subtract(HERS.scale(Math.sin(el)));
                at[j & 1][i] = n.scale(SHIELD);
                float rim = 1 - (float) Math.abs(n.dot(eye.subtract(at[j & 1][i]).normalize())), struck = hit * smooth(.1F, 1, (float) n.dot(FROM));
                a[j & 1][i] = body * Mth.clamp(open * 6, 0, 1) * Math.min(1, .1F + .5F * rim * rim + .5F * ray * (1 - .55F * u) * (.45F + .55F * rim) + .5F * struck + .5F * (1 - open) * u);
            }
            if (j > 0) for (int i = 0; i < rows; i++) {
                int x = (j - 1) & 1, y = j & 1;
                quad(c, at[x][i], at[y][i], at[y][i + 1], at[x][i + 1], i < 2 ? CREAM : c.soft() ? SUN : GOLD, a[x][i], a[y][i], a[y][i + 1], a[x][i + 1]);
            }
        }
        // The strongest of them, each a thing of its own.
        if (c.soft()) for (int k = 0; k < 26; k++) {
            float f = (k + .5F) / 26 + .012F * (hash(4301, k) - .5F), open = open(f, t);
            if (open < .05F) continue;
            double th = BEND + f * TAU, low = .02 + apart(th, t) / SHIELD;
            int n = 12;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                double el = Mth.lerp(u, low, Math.max(low + .01, open * 1.5));
                p[i] = ring(th).scale(Math.cos(el)).subtract(HERS.scale(Math.sin(el))).scale(SHIELD + .02);
                float rim = 1 - (float) Math.abs(p[i].normalize().dot(eye.subtract(p[i]).normalize()));
                w[i] = .16F * (1 - .6F * u);
                al[i] = left * (.25F + .5F * rim) * (1 - .75F * u) * (.6F + .4F * hash(4303, k)) * Math.min(1, i / 1.5F + .3F);
            }
            Radiance.column(c, p, w, al, GOLD, .9F, k * .61F);
        }
    }

    /** The edge of it against the dark, once it is all there: green over the top, gold under. */
    private static void limb(Canvas c, float t) {
        float in = smooth(Holds.CLOSED - 22, Holds.BREAKS, t);
        if (in <= 0) return;
        Vec3 eye = c.camera(), e = eye.normalize(), up = HERS.subtract(e.scale(HERS.dot(e))).normalize(), right = up.cross(e);
        double off = eye.length(), wide = SHIELD * Math.sqrt(1 - SHIELD * SHIELD / (off * off));
        Vec3 mid = e.scale(SHIELD * SHIELD / off);
        for (int half = 0; half < 2; half++) {
            int n = 48;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, g = PI * u + half * PI;
                p[i] = mid.add(right.scale(Mth.cos(g) * wide)).add(up.scale(Mth.sin(g) * wide));
                w[i] = .5F; a[i] = .5F * in * smooth(0, .12F, Math.min(u, 1 - u));
            }
            Radiance.column(c, p, w, a, half == 0 ? GREEN : SUN, 1, half * 1.3F);
        }
    }
    private static void quad(Canvas c, Vec3 p, Vec3 q, Vec3 r, Vec3 s, float[] col, float ap, float aq, float ar, float as) {
        if (ap + aq + ar + as < .006F) return;
        c.tri(p, q, r, col, ap, aq, ar);
        c.tri(p, r, s, col, ap, ar, as);
    }

    // ------------------------------------------------------------------ the flare

    private static final int STREAMS = 120, POINTS = 34;

    /** It comes in streams, each its own way off the middle; and round the shield as water goes round a stone. With no shield there it stands, and licks at what is before it. */
    private static void flare(Canvas c, float t, double front, boolean far) {
        Vec3 u = FROM.cross(HERS).normalize(), v = u.cross(FROM), eye = c.camera(), mid = eye.scale(-1).normalize();
        double ball = Math.asin(SHIELD / eye.length());
        for (int k = 0; k < STREAMS; k++) {
            float g = hash(4101, k) * TAU, seed = hash(4103, k);
            double b = .32 + 28.8 * Math.sqrt(hash(4105, k)) * (k % 3 == 0 ? .4 : 1), head = front + (far ? 9 * seed + 1.2 * Math.sin(t * .06 + k * 2.1) : 20 * hash(4107, k) * (b / 28.8) + 2.4 * seed);
            if (head > 200) continue;
            double tail = Math.min(216, Math.max(head + 60, 52 + 36 * seed));
            Vec3 way = u.scale(Mth.cos(g)).add(v.scale(Mth.sin(g)));
            // Past it, it thins out.
            double from = Math.max(head, -36 - 20 * seed);
            Vec3[] p = new Vec3[POINTS];
            float[] w = new float[POINTS], a = new float[POINTS];
            float broad = (k % 4 == 0 ? 1.36F : .52F) * (.6F + .8F * seed) * (c.soft() ? 1 : .42F);
            for (int i = 0; i < POINTS; i++) {
                double q = i / (POINTS - 1D), x = Mth.lerp(q * q * .7 + q * .3, from, tail);
                double r = past(x, b), wave = 1 + .05 * Math.sin(x * .275 + t * (far ? .12 : .34) + k) * Math.min(1, r / 10.4);
                p[i] = FROM.scale(x).add(way.scale(r * wave));
                w[i] = broad * (float) (.35 + .65 * Math.min(1, i / 4D)) * (1 + (float) Math.max(0, x) * .015F);
                float run = .62F + .38F * Mth.sin((float) x * .5F + t * (far ? .2F : .55F) + k * 2);
                a[i] = Math.min(1, i / 2F) * smooth(1, .72F, (float) q) * run * smooth(-52, -4, (float) x) * (c.soft() ? .6F : .5F);
                // What goes by before and behind the shield would be all there was to see of it.
                a[i] *= .1F + .9F * smooth(.8F, 1.08F, (float) (Math.acos(Mth.clamp(p[i].subtract(eye).normalize().dot(mid), -1, 1)) / ball));
            }
            c.ribbon(p, w, c.soft() ? k % 3 == 0 ? RED : ORANGE : k % 3 == 0 ? ORANGE : HOT, a);
            // One in five is fire to the last thread of it.
            if (c.soft() && k % 5 == 0) Radiance.plasma(c, p, scaled(w, 1.5F), scaled(a, 1.1F), k % 2 == 0 ? HOT : ORANGE, .9F, .5F, k * .37F);
        }
    }
    /** How far off its middle line a stream is at {@code x} that was {@code b} off it a long way back: the flow round a ball. */
    private static double past(double x, double b) {
        double stone = SHIELD * 1.03, lo = 0, hi = b + stone * 1.3;
        for (int i = 0; i < 14; i++) {
            double r = (lo + hi) / 2, d = Math.sqrt(x * x + r * r);
            if (d < stone || r * r * (1 - stone * stone * stone / (d * d * d)) < b * b) lo = r; else hi = r;
        }
        return hi;
    }

    /** Where it breaks on them: white, and rings of it going out over the shield. */
    private static void struck(Canvas c, float t, float hit) {
        if (hit <= 0) return;
        float since = t - Holds.BREAKS, first = (float) Math.exp(-since * .12F);
        Vec3 at = FROM.scale(SHIELD);
        Radiance.glow(c, at, 2.2F + 5 * first, HOT, .3F + .6F * first, .3F, .6F, 1.9F);
        Radiance.glow(c, at, 1 + 2.4F * first, WHITE, .25F + .75F * first, .8F, .4F, .4F);
        for (int k = 0; k < 4; k++) {
            float age = (since - k * 7) * .055F;
            if (age <= 0 || age > 2.2F) continue;
            Radiance.halo(c, FROM.scale(SHIELD * 1.01 * Math.cos(age)), FROM, (float) (SHIELD * 1.01 * Math.sin(age)), .7F, k % 2 == 0 ? PALE : CREAM, .7F * (1 - age / 2.2F), 0, .4F, k * 1.3F);
        }
    }

    /** Fire in the line between the two, coming round toward us from where it struck. */
    private static void leaks(Canvas c, float t) {
        float in = smooth(Holds.BREAKS + 14, Holds.HANDS + 6, t);
        if (in <= 0 || !c.soft()) return;
        double at = Math.atan2(FROM.dot(ON), FROM.dot(NOONDAY));
        for (int d = -1; d <= 1; d += 2) for (int k = 0; k < 3; k++) {
            int n = 40;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n;
                double th = at + d * q * in * (1.7 - .25 * k), wide = apart(th, t);
                p[i] = ring(th).scale(SHIELD - .1 - .5 * k * wide).add(HERS.scale(wide * .5 * (noise(q * 9, t * .05F, k * 5 + d) - .5)));
                w[i] = (.1F + .45F * (float) wide) * (1 - .7F * q);
                a[i] = (.9F - .2F * k) * (1 - .5F * q) * Math.min(1, (n - i) / 4F);
            }
            Radiance.plasma(c, p, w, a, k == 0 ? HOT : ORANGE, .8F, .8F, 7 + k * 1.9F + d);
            if (k == 0) Radiance.glow(c, p[n - 3], .5F, HOT, .8F, .5F, .4F, 8 + d);
        }
    }

    /** What the masts gave, going after it. */
    private static void masts(Canvas c, float t, double front) {
        float in = 1 - smooth(Holds.FAR + 8, Holds.FAR + 52, t);
        if (in <= 0) return;
        for (int k = -1; k <= 1; k++) {
            Vec3 from = NOONDAY.add(HERS.scale(.16 * k)).normalize().scale(ground()), to = FROM.scale(Math.max(front, SHIELD) + 1.5).add(HERS.scale(2.6 * k)).add(0, 0, 1.5);
            Radiance.column(c, from, to, .1F, .34F, .85F * in, .7F * in, k == 0 ? PALE : GREEN, .9F, k * 1.1F);
            Radiance.glow(c, to, 1.5F, PALE, .8F * in, .4F, .5F, k);
        }
    }
}
