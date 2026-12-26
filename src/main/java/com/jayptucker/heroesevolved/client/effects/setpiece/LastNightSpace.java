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
 * The last night's shield from out there (docs/guynorman.md, "The last night"): it runs round the Earth from where Noonday is, hers over the top in
 * green and theirs underneath in gold, and closes on the far side; the flare comes in from the right in long streams, and goes round it.
 * And between the two halves, all the way round, <b>there is a line that neither of them reaches</b>. The fire finds it: a thread of it runs along
 * there toward us while Peter is still saying that it holds. Nobody has to say what comes next.
 * <p>
 * A stage of its own in space ({@link SpaceStage}), the Earth in its middle; {@link LastNightFilm} turns the lens the way {@link #look} says.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastNightSpace {
    private static final float PI = Mth.PI, TAU = Mth.TWO_PI;
    private static final float[] GREEN = rgb(0x4FE39A), TEAL = rgb(0x37CDBE), PALE = rgb(0xE4FFEE), GOLD = rgb(0xFFC85E), SUN = rgb(0xFFA834), CREAM = rgb(0xFFEFC4), WHITE = rgb(0xFFFBEF),
            RED = rgb(0xC23A0E), ORANGE = rgb(0xF0661A), HOT = rgb(0xFFC04E), AIR = rgb(0x6FAEFF);
    /** Half of the Earth, a block of the game's; and the ball the shield is round it. */
    private static final double EARTH = 100, SHIELD = 188;
    /** Where the flare comes from; what lies on Aurora's side of the line between them; and Noonday, which is on that line. */
    private static final Vec3 FROM = new Vec3(.985, .1, .14).normalize(), HERS = side(), NOONDAY = across(new Vec3(-.36, .1, .93)), ON = HERS.cross(NOONDAY);
    /** How the Earth is turned. */
    private static final Vec3[] AXES = turned(24, 17);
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

    /** From just over where Noonday is, back and round until all of it is in sight. */
    private static Vec3 eye(float t) {
        double out = smooth(Holds.ROUND, Holds.CLOSED + 10, t), on = (t - Holds.CLOSED) / (Holds.HANDS - Holds.CLOSED), far = Mth.lerp(Math.pow(out, .8), 292, 610) - (on > 0 ? 34 * on : 0);
        Vec3 last = new Vec3(.12, .2, .97);
        return NOONDAY.scale(1 - out).add(last.scale(out)).normalize().scale(far).add(shaken(t));
    }
    private static Vec3 shaken(float t) {
        float since = t - Holds.BREAKS;
        if (since < 0) return Vec3.ZERO;
        double k = 5 * Math.exp(-since * .09) + .7;
        return new Vec3(Math.sin(since * 1.9) * k, Math.sin(since * 2.6 + 1) * k, 0);
    }
    /** The way the lens looks at {@code t}. */
    public static Vec3 look(float t) {
        double out = smooth(Holds.ROUND + 20, Holds.BREAKS, t);
        return new Vec3(70 * out, 0, 0).subtract(eye(t)).normalize();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = LastNightFilm.space(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t >= 0) SpaceStage.stage(event, eye(t), LENS, t, LightTexture.FULL_BRIGHT, c -> draw(c, t));
    }

    private static void draw(Canvas c, float t) {
        DriftArt.sky(c, t, 0, new Vec3(0, 0, -1));
        // How far off the front of it still is, or by how much it is past.
        double front = SHIELD + 6 + (Holds.BREAKS - t) * 46;
        float near = smooth(5200, 500, (float) front), hit = smooth(Holds.BREAKS - 1, Holds.BREAKS + 9, t);
        Vec3 light = FROM.add(eye(t).normalize().scale(.75)).normalize();
        if (c.solid()) {
            if (DriftSunArt.round()) SpaceStage.globe(c, Vec3.ZERO, (float) EARTH * 1.24F, Vec3.ZERO, 40, 80, (x, y, z, into) -> DriftSunArt.paint(x, y, z, Math.abs(y) > .87F + .05F * noise(x * 5, 3, z * 5), Mth.clamp((float) (x * light.x + y * light.y + z * light.z) * 1.6F + .12F, 0, 1), into));
            else DriftSunArt.block(c, Vec3.ZERO, (float) EARTH, AXES, eye(t).normalize().reverse(), Vec3.ZERO, light);
            return;
        }
        if (c.glow()) {
            c.glow(Vec3.ZERO, 178, AIR, .3F);
            // What is coming lights that side of everything first.
            c.glow(FROM.scale(Math.min(5000, front + 500)), (float) Math.min(1500, 260 + front * .3), ORANGE, .75F * near);
            c.glow(FROM.scale(120), 150, ORANGE, .3F * near * (1 - .4F * hit));
        }
        flare(c, t, front);
        shield(c, t, hit);
        if (c.glow() && hit > 0) {
            float first = (float) Math.exp(-(t - Holds.BREAKS) * .12F);
            c.glow(FROM.scale(SHIELD), 90 + 200 * first, HOT, .45F + .5F * first);
            c.glow(FROM.scale(SHIELD), 40 + 60 * first, WHITE, .5F + .5F * first);
        }
        leaks(c, t);
    }

    // ------------------------------------------------------------------ the shield

    private static final int ROWS = 46, COLS = 72;

    /** How far round it is: 0 at Noonday, 1 when it has met itself on the far side. */
    private static void shield(Canvas c, float t, float hit) {
        float run = (float) Holds.round(t), edge = Math.max(.02F, run) * PI, closing = smooth(Holds.CLOSED - 6, Holds.CLOSED + 2, t) * (1 - smooth(Holds.CLOSED + 2, Holds.CLOSED + 26, t));
        Vec3 eye = c.camera();
        Vec3[][] at = new Vec3[ROWS + 1][COLS + 1];
        float[][] a = new float[ROWS + 1][COLS + 1];
        for (int i = 0; i <= ROWS; i++) for (int j = 0; j <= COLS; j++) {
            // (j runs round Noonday from the line between them, so no strip of it is in both halves.)
            float th = edge * i / ROWS, g = TAU * j / COLS;
            Vec3 n = NOONDAY.scale(Mth.cos(th)).add(ON.scale(Mth.sin(th) * Mth.cos(g))).add(HERS.scale(Mth.sin(th) * Mth.sin(g)));
            double off = n.dot(HERS);
            boolean hers = j <= COLS / 2;
            float fold = hers ? (float) Math.sin(g * 11 + th * 2 + t * .05) * 1.6F * Mth.sin(th) : 0;
            at[i][j] = n.scale(SHIELD + fold);
            float in = smooth(.012F, .05F, (float) Math.abs(off)), face = (float) Math.abs(n.dot(eye.subtract(at[i][j]).normalize()));
            float rim = 1 - face;
            float drawn = hers ? .4F + .6F * fbm(g * 3.2F, th * 1.3F - t * .012F, 3, 2) + .35F * Mth.sin(g * 24 + 3 * Mth.sin(th * 2 + t * .03F)) : .5F + .42F * Mth.sin(g * 30) + .25F * Mth.sin(th * 15 - t * .22F);
            float lead = run < .995F ? smooth(.8F, 1, i / (float) ROWS) : 0, struck = hit * smooth(-.1F, 1, (float) n.dot(FROM));
            a[i][j] = in * Mth.clamp((.13F + .85F * rim * rim * rim) * Mth.clamp(drawn, .15F, 1.3F) + .75F * lead + .35F * closing + .22F * struck, 0, 1) * (c.soft() ? .62F : .5F);
        }
        for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) {
            boolean hers = j < COLS / 2;
            float[] col = hers ? c.soft() ? TEAL : GREEN : c.soft() ? SUN : GOLD;
            quad(c, at[i][j], at[i + 1][j], at[i + 1][j + 1], at[i][j + 1], col, a[i][j], a[i + 1][j], a[i + 1][j + 1], a[i][j + 1]);
        }
        // The two edges along the line, bright; and the front of it as it runs.
        for (int half = 0; half < 2; half++) for (int way = 0; way < 2; way++) {
            int n = 70;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float th = edge * i / n;
                Vec3 v = NOONDAY.scale(Mth.cos(th)).add(ON.scale(Mth.sin(th) * (way == 0 ? 1 : -1))).add(HERS.scale(half == 0 ? .02 : -.02)).normalize();
                p[i] = v.scale(SHIELD + .5);
                w[i] = c.soft() ? 1.5F : 2.6F;
                al[i] = (.55F + .35F * Mth.sin(i * .8F + t * .3F * (half == 0 ? 1 : -1))) * (v.dot(eye.subtract(p[i])) > 0 ? 1 : .35F);
            }
            c.ribbon(p, w, half == 0 ? c.soft() ? PALE : GREEN : c.soft() ? CREAM : GOLD, al);
        }
        if (run < .995F) for (int half = 0; half < 2; half++) {
            int n = 48;
            Vec3[] p = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) { float g = PI * i / n + half * PI; p[i] = NOONDAY.scale(Mth.cos(edge)).add(ON.scale(Mth.sin(edge) * Mth.cos(g))).add(HERS.scale(Mth.sin(edge) * Mth.sin(g))).scale(SHIELD + .6); }
            c.ribbon(p, c.soft() ? 2.2F : 6, half == 0 ? c.soft() ? PALE : GREEN : c.soft() ? CREAM : GOLD, .9F, .9F);
        }
        // Up from Noonday to it, as long as it is still near enough to see.
        float thin = 1 - smooth(.1F, .8F, run);
        if (thin > .01F) c.ribbon(new Vec3[] {NOONDAY.scale(EARTH), NOONDAY.scale(SHIELD)}, c.soft() ? 1.2F : 3.2F, c.soft() ? WHITE : GREEN, .9F * thin, .5F * thin);
        if (c.glow() && closing > 0) c.glow(NOONDAY.scale(-SHIELD), 150, WHITE, .8F * closing);
    }
    private static void quad(Canvas c, Vec3 p, Vec3 q, Vec3 r, Vec3 s, float[] col, float ap, float aq, float ar, float as) {
        if (ap + aq + ar + as < .006F) return;
        c.tri(p, q, r, col, ap, aq, ar);
        c.tri(p, r, s, col, ap, ar, as);
    }

    // ------------------------------------------------------------------ the flare

    private static final int STREAMS = 120, POINTS = 34;

    /** It comes in streams, each its own way off the middle; and round the shield as water goes round a stone. */
    private static void flare(Canvas c, float t, double front) {
        Vec3 u = FROM.cross(HERS).normalize(), v = u.cross(FROM);
        for (int k = 0; k < STREAMS; k++) {
            float g = hash(4101, k) * TAU, seed = hash(4103, k);
            double b = 8 + 720 * Math.sqrt(hash(4105, k)) * (k % 3 == 0 ? .4 : 1), head = front + 500 * hash(4107, k) * (b / 720) + 60 * seed;
            if (head > 5000) continue;
            double tail = Math.min(5400, Math.max(head + 1500, 1300 + 900 * seed));
            Vec3 way = u.scale(Mth.cos(g)).add(v.scale(Mth.sin(g)));
            // Past it, it thins out.
            double from = Math.max(head, -900 - 500 * seed);
            Vec3[] p = new Vec3[POINTS];
            float[] w = new float[POINTS], a = new float[POINTS];
            float broad = (k % 4 == 0 ? 34 : 13) * (.6F + .8F * seed) * (c.soft() ? 1 : .42F);
            for (int i = 0; i < POINTS; i++) {
                double q = i / (POINTS - 1D), x = Mth.lerp(q * q * .7 + q * .3, from, tail);
                double r = round(x, b), wave = 1 + .05 * Math.sin(x * .011 + t * .34 + k) * Math.min(1, r / 260);
                p[i] = FROM.scale(x).add(way.scale(r * wave));
                w[i] = broad * (float) (.35 + .65 * Math.min(1, i / 4D)) * (1 + (float) Math.max(0, x) * .0006F);
                float run = .62F + .38F * Mth.sin((float) x * .02F + t * .55F + k * 2);
                a[i] = Math.min(1, i / 2F) * smooth(1, .72F, (float) q) * run * smooth(-1300, -100, (float) x) * (c.soft() ? .62F : .55F);
            }
            c.ribbon(p, w, c.soft() ? k % 3 == 0 ? RED : ORANGE : k % 3 == 0 ? ORANGE : HOT, a);
        }
    }
    /** How far off its middle line a stream is at {@code x} that was {@code b} off it a long way back: the flow round a ball. */
    private static double round(double x, double b) {
        double stone = SHIELD * 1.03, lo = 0, hi = b + stone * 1.3;
        for (int i = 0; i < 14; i++) {
            double r = (lo + hi) / 2, d = Math.sqrt(x * x + r * r);
            if (d < stone || r * r * (1 - stone * stone * stone / (d * d * d)) < b * b) lo = r; else hi = r;
        }
        return hi;
    }

    /** A thread of it, in the line between the two halves, coming round toward us from where it struck. */
    private static void leaks(Canvas c, float t) {
        float in = smooth(Holds.BREAKS + 14, Holds.HANDS + 6, t);
        if (in <= 0) return;
        Vec3 start = across(FROM), way = HERS.cross(start).normalize();
        if (way.z < 0) way = way.reverse();
        int n = 60;
        Vec3[] p = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n, th = q * in * 1.9F;
            p[i] = start.scale(Mth.cos(th)).add(way.scale(Mth.sin(th))).add(HERS.scale(.004 * Math.sin(q * 60 + t * .8))).normalize().scale(SHIELD - 1);
            w[i] = (c.soft() ? 2.4F : 5.5F) * (1 - .75F * q);
            a[i] = (.75F + .25F * Mth.sin(q * 40 - t * .9F)) * (1 - .3F * q);
        }
        c.ribbon(p, w, c.soft() ? HOT : ORANGE, a);
        if (c.glow()) c.glow(p[n], 9, HOT, .8F);
    }
}
