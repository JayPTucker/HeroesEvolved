package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.RedshiftRunPose;
import com.jayptucker.heroesevolved.client.RedshiftRunPose.Stride;
import com.jayptucker.heroesevolved.client.SelfFigure;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Redshift's shapes, one palette. Everything it draws keeps six rules, so it reads as one power (docs/redshift.md):
 *
 * <ol>
 *   <li><b>Teal is coming, ember red is leaving, magenta is here.</b> No other colours but the runner's own; never blue, and
 *       the three never run together into white.</li>
 *   <li><b>A smear, never a line:</b> broad bands of the runner's own colours, as in a long photograph ({@link #road}).</li>
 *   <li><b>Rings bunch ahead and spread behind</b> ({@link #dring}); an area is told by rings bunching up on the spot.</li>
 *   <li><b>What the light strikes answers</b> ({@link #land}): pressed teal on the near side, a magenta flash, then a red
 *       smear out of the far side, along the road.</li>
 *   <li><b>The body stops first.</b> Dust, wind, rings and light all get there after it ({@link #rush}).</li>
 *   <li><b>Red runs slow.</b> In Slow Light everything is ember red but the runner and their friends.</li>
 * </ol>
 */
final class RedshiftShapes {
    static final float[] TEAL_D = {0, .32F, .36F}, TEAL = {.04F, .82F, .74F}, MINT = {.5F, 1, .9F}, HOT = {1, .2F, .66F}, RED = {.97F, .09F, .09F},
            RED_D = {.55F, .02F, .05F}, EMBER = {.24F, .01F, .03F}, DUSK = {.4F, .14F, .62F}, DARK = {.008F, .008F, .016F}, ROSE = {.7F, .24F, .48F}, STONE = {.49F, .49F, .5F};
    private static final float[] WHITE = {1, 1, 1};

    private RedshiftShapes() {}

    // ---- Small tools

    static float[] mul(float[] c, float k) { return new float[]{c[0] * k, c[1] * k, c[2] * k}; }
    /** Smooth noise along x, 0 to 1. */
    static float vn(int seed, double x) {
        int i = (int) Math.floor(x);
        float f = (float) (x - i), k = f * f * (3 - 2 * f);
        return hash(seed, i) * (1 - k) + hash(seed, i + 1) * k;
    }
    /** A quad with a colour and an alpha at each corner. */
    static void vq(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] c0, float[] c1, float[] c2, float[] c3, float a0, float a1, float a2, float a3) {
        if (a0 <= .003F && a1 <= .003F && a2 <= .003F && a3 <= .003F) return;
        c.v(p0.x, p0.y, p0.z, c0, a0); c.v(p1.x, p1.y, p1.z, c1, a1); c.v(p2.x, p2.y, p2.z, c2, a2);
        c.v(p0.x, p0.y, p0.z, c0, a0); c.v(p2.x, p2.y, p2.z, c2, a2); c.v(p3.x, p3.y, p3.z, c3, a3);
    }
    static Vec3 level(Vec3 d) { Vec3 f = d.multiply(1, 0, 1); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }
    /** To the right of the way {@code d} goes, level. */
    static Vec3 right(Vec3 d) { Vec3 f = level(d); return new Vec3(-f.z, 0, f.x); }
    static Vec3 chest(Vec3 feet) { return feet.add(0, 1.15, 0); }

    // ---- The road

    /** A line light can lie along: a runner's road, or straight from here to there. */
    interface Track {
        Vec3 at(double s);
        Vec3 way(double s);
        default boolean broken(double a, double b) { return false; }
        static Track between(Vec3 a, Vec3 b) {
            Vec3 d = b.subtract(a), way = norm(d);
            double far = Math.max(1e-6, d.length());
            return new Track() {
                @Override public Vec3 at(double s) { return a.lerp(b, s / far); }
                @Override public Vec3 way(double s) { return way; }
            };
        }
    }

    /** Heights up a body, in blocks, the smear has a band at. */
    static final float[] ROWS = {.04F, .13F, .15F, .3F, .46F, .62F, .72F, .9F, 1.06F, 1.17F, 1.29F, 1.42F, 1.56F, 1.7F, 1.86F};
    /** How a stretch of road is drawn: how strong, over how many blocks it reddens, light on its way in (0 to 1), already cold, and with its band on the ground or not. */
    record Smear(float a, double len, float coming, float cold, boolean flat) {
        static Smear of(float a, double len) { return new Smear(a, len, 0, 0, true); }
    }

    /**
     * A stretch of road from {@code a} to {@code b} along: one long photograph of the runner, a sheet as tall as they are in
     * bands of their own colours streaked the way they went, reddening from its new end to its old, over a broad band on the
     * ground (what you step off to let the light go by).
     */
    static void road(Canvas c, Track p, double a, double b, float[][] own, Smear o) {
        if (c.solid() || b - a < .08 || o.a <= .004F) return;
        double near = Math.sqrt(Math.min(p.at(b).distanceToSqr(c.camera()), p.at((a + b) / 2).distanceToSqr(c.camera())));
        double each = near > 70 ? 1.5 : near > 36 ? .85 : .45;
        int n = Math.clamp((int) Math.ceil((b - a) / each), 2, 300);
        boolean soft = c.soft(), day = c.daylight > .7F;
        int rows = ROWS.length;
        Vec3[] at = new Vec3[n + 1], up = new Vec3[n + 1];
        float[] ends = new float[n + 1], k = new float[n + 1], thin = new float[n + 1];
        double[] s = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            s[i] = a + (b - a) * i / n;
            at[i] = p.at(s[i]);
            Vec3 way = p.way(s[i]);
            // Straight up a wall or out of a leap it stands out from its own line instead of along it.
            up[i] = Math.abs(way.y) < .72 ? UP : norm(UP.subtract(way.scale(way.y)).add(level(way).scale(way.y > 0 ? -.02 : .02)));
            k[i] = (float) Math.clamp((b - s[i]) / o.len, 0, 1);
            ends[i] = smooth(0, (float) Math.min(2.2, (b - a) * .4), (float) (s[i] - a)) * smooth(.1F, 1.15F, (float) (b - s[i]));
            // Right up against the eye it is only a wall of colour: nobody sees their own light until it is out of arm's reach.
            Vec3 from = at[i].add(up[i].scale(.9)).subtract(c.camera());
            ends[i] *= smooth(.9F, 3.4F, (float) from.length());
            // Edge on, a sheet is one bright line drawn through whoever is in front of it: it thins out as it turns its edge.
            Vec3 face = way.cross(up[i]);
            thin[i] = face.lengthSqr() < 1e-6 ? 1 : smooth(.03F, .22F, (float) Math.abs(norm(face).dot(norm(from))));
        }
        // Where it breaks off (a leap through a seam, a place they were put) it thins out to nothing on both sides, never a cut edge.
        // So does a hairpin: there and back again, the turn is no edge either.
        for (int i = 1; i <= n; i++) if (p.broken(s[i - 1], s[i]) || p.way(s[i - 1]).dot(p.way(s[i])) < .1) {
            for (int j = i; j <= n && s[j] - s[i] < 2.4; j++) ends[j] *= smooth(0, 2.4F, (float) (s[j] - s[i]));
            for (int j = i - 1; j >= 0 && s[i - 1] - s[j] < 1.4; j--) ends[j] *= smooth(0, 1.4F, (float) (s[i - 1] - s[j]));
        }
        float[][][] col = new float[2][rows][];
        float[][] al = new float[2][rows];
        for (int i = 0; i <= n; i++) {
            int me = i & 1, was = 1 - me;
            for (int r = 0; r < rows; r++) {
                float st = .3F + .7F * vn(r * 13 + 5, s[i] * .3 + r * 3.1), edge = r == 0 || r == rows - 1 ? 0 : 1;
                if (o.coming > 0) {
                    float w = Math.clamp(1 - k[i] * 1.3F, 0, 1);
                    col[me][r] = mix(mix(TEAL_D, TEAL, w), mix(MINT, own[r], .25F), w * w);
                    al[me][r] = o.a * o.coming * edge * ends[i] * thin[i] * st * (soft ? .55F : .42F);
                    continue;
                }
                float red = Math.max(o.cold, smooth(.06F, .72F, k[i])), old = Math.max(o.cold, smooth(.5F, 1, k[i]));
                if (soft) {
                    col[me][r] = mix(mix(mul(own[r], day ? 1.35F : 1.1F), RED_D, .12F + .72F * red), EMBER, .7F * old);
                    al[me][r] = o.a * edge * ends[i] * thin[i] * st * (day ? .85F : .72F) * (1 - .45F * old);
                } else {
                    col[me][r] = mix(mix(mul(own[r], 1.1F), RED, .3F + .62F * red), RED_D, .6F * old);
                    al[me][r] = o.a * edge * ends[i] * thin[i] * st * (day ? .3F : .4F) * (1 - .55F * old);
                }
            }
            if (i == 0 || p.broken(s[i - 1], s[i])) continue;
            for (int r = 0; r + 1 < rows; r++)
                vq(c, at[i - 1].add(up[i - 1].scale(ROWS[r])), at[i].add(up[i].scale(ROWS[r])), at[i].add(up[i].scale(ROWS[r + 1])), at[i - 1].add(up[i - 1].scale(ROWS[r + 1])),
                        col[was][r], col[me][r], col[me][r + 1], col[was][r + 1], al[was][r], al[me][r], al[me][r + 1], al[was][r + 1]);
        }
        if (!o.flat) return;
        Vec3 mWas = null, sWas = null;
        float[] cWas = null;
        float aWas = 0, lies = 1;
        for (int i = 0; i <= n; i++) {
            Vec3 way = p.way(s[i]), side = way.cross(up[i]).normalize().scale(.62), m = at[i].add(up[i].scale(.035));
            float st = (.6F + .4F * vn(91, s[i] * .5)) * (1 - .55F * o.cold), aa;
            float[] cc;
            // It is light lying on the ground: along a wall or over a drop there is none for it to lie on.
            if (i % 2 == 0 || i == n) { BlockPos under = BlockPos.containing(m.x, m.y - .3, m.z); lies = c.level.getBlockState(under).getCollisionShape(c.level, under).isEmpty() && c.level.getFluidState(under).isEmpty() ? 0 : 1; }
            st *= lies;
            if (o.coming > 0) { cc = soft ? TEAL : mix(TEAL, MINT, .4F); aa = o.a * o.coming * ends[i] * lies * .5F * (1 - k[i]); }
            else { cc = soft ? mix(RED_D, EMBER, k[i] * .8F) : mix(RED, RED_D, k[i]); aa = o.a * ends[i] * st * (soft ? .62F : .4F) * (1 - .5F * k[i]); }
            if (i > 0 && !p.broken(s[i - 1], s[i])) for (int g = -1; g <= 1; g += 2)
                vq(c, mWas, m, m.add(side.scale(g)), mWas.add(sWas.scale(g)), cWas, cc, cc, cWas, aWas, aa, 0, 0);
            mWas = m; sWas = side; cWas = cc; aWas = aa;
        }
    }

    // ---- Late images

    /** How hot light {@code h} is: -1 long gone, an ember; 0 its own colour; 1 almost here, pale teal. */
    static float[] heat(float h) { return h < 0 ? mix(RED, mix(RED_D, EMBER, Math.clamp(-h * 2 - 1, 0, 1)), Math.clamp(-h * 1.5F, 0, 1)) : mix(TEAL, MINT, h); }

    /**
     * One of {@code body} left behind or on its way: their own skin, armour and held items in the stride they had there,
     * reddening as it is left and turning teal as it comes. Asked for in the solid pass, drawn with the figures.
     */
    static void image(Canvas c, LivingEntity body, Vec3 feet, float yaw, Stride stride, float h, float a, boolean gear) {
        image(c, body, feet, yaw, stride.tumble(), stride.roll(), h, a, gear, m -> { RedshiftRunPose.limbs(m, stride, true); RedshiftRunPose.fold(m, stride); });
    }
    static void image(Canvas c, LivingEntity body, Vec3 feet, float yaw, float tumble, float roll, float h, float a, boolean gear, java.util.function.Consumer<net.minecraft.client.model.PlayerModel<?>> posing) {
        image(c, body, feet, yaw, tumble, roll, h, a, gear, posing, 1);
    }
    /** {@code big}: how much bigger than they are, from the feet up. */
    static void image(Canvas c, LivingEntity body, Vec3 feet, float yaw, float tumble, float roll, float h, float a, boolean gear, java.util.function.Consumer<net.minecraft.client.model.PlayerModel<?>> posing, float big) {
        BodyCopies.Drawing d = drawn(c, body, feet, yaw, tumble, roll, h, a, gear, posing, big, false);
        if (d != null) BodyCopies.figure(d);
    }
    /** An image to be drawn among others: a frame takes only so many drawings, so a crowd of them goes in as one ({@link SignalmanArt}). */
    static @Nullable BodyCopies.Drawing drawn(Canvas c, LivingEntity body, Vec3 feet, float yaw, Stride stride, float h, float a, boolean gear) {
        return drawn(c, body, feet, yaw, stride.tumble(), stride.roll(), h, a, gear, m -> { RedshiftRunPose.limbs(m, stride, true); RedshiftRunPose.fold(m, stride); }, 1, false);
    }
    /** One left behind in a place that is all red already ({@code TunnelRed}): a red one would be lost in it, so it is pale, and the red of the place makes it bright. */
    static @Nullable BodyCopies.Drawing pale(Canvas c, LivingEntity body, Vec3 feet, float yaw, Stride stride, float a, boolean gear) {
        return drawn(c, body, feet, yaw, stride.tumble(), stride.roll(), 0, a, gear, m -> { RedshiftRunPose.limbs(m, stride, true); RedshiftRunPose.fold(m, stride); }, 1, true);
    }
    private static @Nullable BodyCopies.Drawing drawn(Canvas c, LivingEntity body, Vec3 feet, float yaw, float tumble, float roll, float h, float a, boolean gear, java.util.function.Consumer<net.minecraft.client.model.PlayerModel<?>> posing, float big, boolean pale) {
        if (!c.solid() || a <= .02F || !(body instanceof AbstractClientPlayer player)) return null;
        Vec3 at = feet.subtract(c.camera());
        double far = at.lengthSqr();
        if (far > 110 * 110) return null;
        // Never round the eye of whoever is looking.
        a *= smooth(1, 3.2F, (float) Math.sqrt(at.x * at.x + at.z * at.z) + Math.max(0, (float) Math.abs(at.y + 1) - 1.4F));
        if (a <= .02F) return null;
        float left = Math.clamp(-h, 0, 1), near = Math.clamp(h, 0, 1), day = c.daylight;
        float[] tint = h < 0 ? mix(WHITE, new float[]{1, .36F, .33F}, Math.min(.9F, .25F + left * .8F)) : mix(WHITE, new float[]{.46F, 1, .94F}, .75F * near);
        SelfFigure.Light how = pale ? new SelfFigure.Light(Math.min(1, .92F * a), WHITE, WHITE, .46F, HOT, .2F * a) : new SelfFigure.Light(Math.min(1, .92F * a), tint, h < 0 ? mul(heat(h), .45F + .5F * day) : heat(h), h < 0 ? .1F + .42F * left : .42F * near,
                h < 0 ? RED : TEAL, (.1F + .16F * Math.abs(h)) * a);
        int lit = LevelRenderer.getLightColor(c.level, BlockPos.containing(feet.x, feet.y + 1, feet.z)), light = LightTexture.pack(Math.max(9, LightTexture.block(lit)), LightTexture.sky(lit));
        boolean dressed = gear && far < 60 * 60;
        return (pose, buffers) -> {
            pose.pushPose();
            if (big != 1) { pose.translate(at.x, at.y, at.z); pose.scale(big, big, big); pose.translate(-at.x, -at.y, -at.z); }
            SelfFigure.light(player, at, yaw, tumble, roll, pose, buffers, light, posing, how, dressed);
            pose.popPose();
        };
    }

    /** A late image used up for a second of slow: it burns red and goes into the place around it. {@code e}: ticks since, to 14. */
    static void spend(Canvas c, LivingEntity body, Vec3 feet, float yaw, Vec3 way, Stride stride, float e) {
        float k = Math.clamp(e / 14, 0, 1);
        if (k >= 1) return;
        image(c, body, feet, yaw, stride.tumble(), stride.roll(), -1, (float) Math.pow(1 - k, 1.2), false, m -> { RedshiftRunPose.limbs(m, stride, true); RedshiftRunPose.fold(m, stride); }, 1 + .35F * k);
        dring(c, feet.add(0, .05, 0), .3F + 2.6F * easeOut(k), .3F, way, .7F * (1 - k));
        flash(c, feet.add(0, 1, 0), 1.5F, RED, .45F * Math.max(0, 1 - e / 7));
    }

    // ---- Light on things

    /** A flash that lights the ground under it, so the ground never cuts it off in a straight line. {@code floor}: how high the ground is. */
    static void flash(Canvas c, Vec3 at, float r, float[] col, float a, double floor) {
        if (!c.glow() || a <= .003F || r <= 0) return;
        c.glow(at, r, col, a, floor);
        double up = at.y - floor;
        if (up <= 0 || up >= r) return;
        float wide = (float) Math.sqrt(r * r - up * up);
        c.disc(new Vec3(at.x, floor + .03, at.z), UP, wide, col, a * (float) (1 - up / r) * .7F, 0);
    }
    static void flash(Canvas c, Vec3 at, float r, float[] col, float a) { if (c.glow()) c.glow(at, r, col, a); }

    /** A ring, teal on the side the runner is going to and red on the side they left, magenta between. */
    static void dring(Canvas c, Vec3 at, float r, float w, Vec3 dir, float a) { dring(c, at, r, w, dir, a, UP); }
    static void dring(Canvas c, Vec3 at, float r, float w, Vec3 dir, float a, Vec3 axis) {
        if (c.solid() || a <= .003F || r <= .02F) return;
        Vec3[] b = across(axis);
        int n = Math.min(96, Math.max(20, (int) Math.ceil(r * 12)));
        boolean soft = c.soft();
        float[] mid = soft ? ROSE : HOT, colWas = null;
        Vec3 dWas = null;
        float aWas = 0, in = Math.max(0, r - w);
        for (int i = 0; i <= n; i++) {
            double g = i * TWO_PI / n;
            Vec3 d = b[0].scale(Math.cos(g)).add(b[1].scale(Math.sin(g)));
            float q = (float) d.dot(dir);
            float[] col = q > 0 ? mix(mid, soft ? TEAL_D : TEAL, smooth(0, .55F, q)) : mix(mid, soft ? RED_D : RED, smooth(0, .55F, -q));
            float al = a * (soft ? .7F : 1) * (.45F + .55F * Math.abs(q));
            if (i > 0) {
                vq(c, at.add(dWas.scale(in)), at.add(dWas.scale(r)), at.add(d.scale(r)), at.add(d.scale(in)), colWas, colWas, col, col, 0, aWas, al, 0);
                vq(c, at.add(dWas.scale(r)), at.add(dWas.scale(r + w)), at.add(d.scale(r + w)), at.add(d.scale(r)), colWas, colWas, col, col, aWas, 0, 0, al);
            }
            dWas = d; colWas = col; aWas = al;
        }
    }

    private static final float[] SHEETS = {0, .13F, .31F, .58F, .95F}, SHEET_A = {1, .8F, .6F, .42F, .26F};
    /** The bow: light squeezed up ahead of a runner, sheets of it pressed closer together the nearer the front. */
    static void bow(Canvas c, Vec3 at, Vec3 dir, float radius, float height, float a) { bow(c, at, dir, radius, height, a, 1); }
    /** {@code spread}: how far apart the sheets are, for a front that has been thrown. */
    static void bow(Canvas c, Vec3 at, Vec3 dir, float radius, float height, float a, float spread) {
        if (c.solid() || a <= .003F) return;
        Vec3 f = level(dir), side = f.cross(UP).normalize();
        int n = radius > 2 ? 22 : 14, y = 7;
        boolean soft = c.soft();
        float t = clock(c) * .35F;
        Vec3[] was = new Vec3[y + 1], now = new Vec3[y + 1];
        float[] aWas = new float[y + 1], aNow = new float[y + 1];
        for (int j = 0; j < SHEETS.length; j++) {
            float[] col = soft ? (j == 0 ? mix(TEAL, MINT, .25F) : j < 3 ? TEAL : TEAL_D) : (j == 0 ? mix(TEAL, MINT, .5F) : j < 4 ? TEAL : TEAL_D);
            float m = (soft ? .5F : lerp(c.daylight, .4F, .17F)) * a * SHEET_A[j];
            for (int i = 0; i <= n; i++) {
                float g = i / (float) n, ph = (g - .5F) * 2.5F, cs = cos(ph), sn = sin(ph), rim = (float) Math.pow(Math.max(0, 1 - Math.abs(g - .5F) * 2), .7), sh = .72F + .28F * sin(ph * 3 + j * 2 + t);
                for (int k = 0; k <= y; k++) {
                    float v = k / (float) y * 2 - 1, up = .04F + height * k / y * (.5F + .5F * Math.max(0, cs));
                    double fwd = (cs - 1) * radius * .95 - SHEETS[j] * spread - .3 * Math.min(1.2, radius) * v * v;
                    now[k] = at.add(side.scale(sn * radius * (1 + .1 * j))).add(f.scale(fwd)).add(0, up, 0);
                    aNow[k] = m * rim * sh * Math.max(0, 1 - (float) Math.pow(Math.abs(v), 2.4));
                }
                if (i > 0) for (int k = 0; k < y; k++) vq(c, was[k], now[k], now[k + 1], was[k + 1], col, col, col, col, aWas[k], aNow[k], aNow[k + 1], aWas[k + 1]);
                Vec3[] p = was; was = now; now = p;
                float[] q = aWas; aWas = aNow; aNow = q;
            }
        }
    }

    private static final float[] BOW_AT = {-1, -.45F, -.28F, -.02F, .34F, 1}, BOW_GLOW = {-1, -.55F, -.3F, -.02F, .36F, 1}, BOW_A = {0, .5F, .55F, .72F, .6F, 0}, BOW_GA = {0, .62F, .5F, .95F, .7F, 0};
    private static final float[][] BOW_C = {TEAL_D, TEAL_D, mul(DUSK, .8F), {.82F, .12F, .5F}, RED_D, EMBER}, BOW_GC = {TEAL_D, TEAL, DUSK, HOT, RED, RED_D};
    /** The Starbow: light gathered into a ring ahead at top speed, teal inside, magenta, red outside. {@code k}: how far it has closed. */
    static void starbow(Canvas c, Vec3 at, Vec3 axis, float r, float k, float a, float wide) {
        if (c.solid() || k <= .01F || a <= .003F) return;
        Vec3 f = norm(axis), u = UP.subtract(f.scale(f.y));
        u = u.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = f.cross(u).normalize();
        int n = 64;
        float w = wide * r, t = clock(c) * .4F;
        float[] bands = c.soft() ? BOW_AT : BOW_GLOW, al = c.soft() ? BOW_A : BOW_GA;
        float[][] cols = c.soft() ? BOW_C : BOW_GC;
        Vec3 dWas = null;
        float eWas = 0;
        for (int i = 0; i <= n; i++) {
            float g = i / (float) n * 2 - 1, ang = g * k * PI, e = a * (k > .985F ? 1 : smooth(0, .22F, 1 - Math.abs(g))) * (.8F + .2F * sin(g * 21 + t));
            Vec3 d = u.scale(cos(ang)).add(v.scale(sin(ang)));
            if (i > 0) for (int j = 0; j + 1 < bands.length; j++) {
                float r0 = r + w * bands[j], r1 = r + w * bands[j + 1];
                vq(c, at.add(dWas.scale(r0)), at.add(dWas.scale(r1)), at.add(d.scale(r1)), at.add(d.scale(r0)), cols[j], cols[j + 1], cols[j + 1], cols[j],
                        eWas * al[j], eWas * al[j + 1], e * al[j + 1], e * al[j]);
            }
            dWas = d; eWas = e;
        }
    }

    /** Rule 4: {@code at} a struck body's middle, {@code dir} the way the light was going, {@code e} ticks since. */
    static void land(Canvas c, Vec3 at, Vec3 dir, float e, float size, int seed) {
        if (c.solid() || e < -.5F || e > 16) return;
        Vec3 d = norm(dir);
        float press = fade(e + .5F, 4, .5F, 3);
        if (press > 0) {
            Vec3 near = at.subtract(d.scale(.3 * size));
            c.disc(near, d, .62F * size, TEAL, (c.soft() ? .6F : .5F) * press, 0);
            c.ring(near, d, .5F * size + .06F * e, .13F * size, 0, TWO_PI, TEAL, .8F * press);
        }
        if (e < 0) return;
        if (c.glow()) { c.glow(at, .6F * size * (1 + .05F * e), HOT, .8F * Math.max(0, 1 - e / 4)); c.glow(at, 1.05F * size, RED, .26F * Math.max(0, 1 - e / 12)); }
        float out = easeOut(e / 9), gone = smooth(4, 16, e);
        Vec3[] b = across(d);
        float[] col = c.soft() ? mix(RED_D, EMBER, gone) : mix(mix(HOT, RED, smooth(0, 3, e)), RED_D, gone);
        float al = (c.soft() ? .7F : .75F) * (1 - gone);
        for (int i = 0; i < 9; i++) {
            float ang = hash(seed, i) * TWO_PI, sp = .12F + .3F * hash(seed, i + 20), len = (1 + 1.5F * hash(seed, i + 40)) * size, w = (.12F + .12F * hash(seed, i + 60)) * size;
            Vec3 g = norm(d.add(on(Vec3.ZERO, b, ang, sp))), o = on(at, b, ang, .2 * size), p0 = o.add(g.scale(.1 + len * gone * .8)), p1 = o.add(g.scale(.15 + len * out));
            c.ribbon(new Vec3[]{p0, p0.lerp(p1, .4), p1}, new float[]{w, w * .75F, .02F}, col, new float[]{al * .9F, al, 0});
        }
    }

    /** Rule 5: what gets there after the body has stopped, {@code e} ticks since: wind going on past in broad smears, then the dust. */
    static void rush(Canvas c, Vec3 at, Vec3 dir, float e, int n, BlockState ground, int seed) {
        if (e < 0 || e > 26) return;
        Vec3 d = level(dir), side = d.cross(UP).normalize();
        if (!c.solid()) {
            for (int i = 0; i < n; i++) {
                float z = (hash(seed + 61, i) - .5F) * 2.6F, y = .25F + 1.8F * hash(seed + 62, i), x = -2.5F + .75F * e * (.7F + .6F * hash(seed + 63, i)) + 2 * hash(seed + 64, i), len = 1.3F + 1.6F * hash(seed + 65, i), a = fade(e, 15, 2, 10) * .34F;
                Vec3 p = at.add(d.scale(x)).add(side.scale(z)).add(0, y, 0);
                c.ribbon(new Vec3[]{p.subtract(d.scale(len)), p, p.add(d.scale(len * .5))}, new float[]{.02F, .14F, .02F}, c.soft() ? new float[]{.74F, .86F, .86F} : MINT, new float[]{0, a * (c.soft() ? 1 : .6F), 0});
            }
            return;
        }
        chips(c, at, d, e - 3, 16, ground, seed);
    }
    /** Bits of the ground itself, thrown on the way they were going. */
    static void chips(Canvas c, Vec3 at, Vec3 dir, float e, int n, BlockState ground, int seed) {
        if (!c.solid() || ground == null || ground.isAir()) return;
        Vec3 d = level(dir), side = d.cross(UP).normalize();
        for (int i = 0; i < n; i++) {
            float q = e - 3 * hash(seed + 71, i);
            if (q < 0 || q > 20) continue;
            float sp = .1F + .16F * hash(seed + 72, i), z = (hash(seed + 73, i) - .5F) * 1.2F, y = Math.max(.04F, .05F + (.09F + .06F * hash(seed + 74, i)) * q - .009F * q * q), s = .055F * (1 - q / 24);
            c.block(ground, at.add(d.scale(-.5 + sp * q)).add(side.scale(z * (1 + .04 * q))).add(0, y, 0), s, s, s, i + q * .2F, q * .25F, i);
        }
    }

    /** Light let go all round: a low front racing out, teal where it comes toward the eye, red where it leaves. */
    static void burst(Canvas c, Vec3 at, float r, float h, float a) {
        if (c.solid() || a <= .003F || r <= .05F) return;
        Vec3 eye = level(c.camera().subtract(at));
        int n = Math.clamp((int) Math.ceil(r * 9), 28, 120), m = 6;
        boolean soft = c.soft();
        float[] mid = soft ? new float[]{.82F, .3F, .56F} : HOT;
        for (int sh = 0; sh < 3; sh++) {
            float big = Math.max(.05F, r - sh * (.16F + .07F * r)), al = a * (sh == 0 ? 1 : sh == 1 ? .5F : .25F) * (soft ? .34F : .5F) * (.35F + .65F * smooth(.6F, 3, r));
            Vec3 dWas = null;
            float[] colWas = null;
            float stWas = 0;
            for (int i = 0; i <= n; i++) {
                double g = i * TWO_PI / n;
                Vec3 d = new Vec3(Math.cos(g), 0, Math.sin(g));
                float q = (float) d.dot(eye), st = .7F + .3F * vn(33 + sh, (i % n) * .55);
                float[] col = mix(mid, q > 0 ? soft ? TEAL_D : TEAL : soft ? RED_D : RED, smooth(0, .65F, Math.abs(q)));
                if (i > 0) for (int j = 0; j < m; j++) {
                    float e0 = j / (float) m, e1 = (j + 1F) / m, a0 = al * (float) Math.pow(1 - e0, 1.3), a1 = al * (float) Math.pow(1 - e1, 1.3);
                    double r0 = big * (1 - .1 * e0 * e0), r1 = big * (1 - .1 * e1 * e1);
                    vq(c, at.add(dWas.x * r0, .03 + h * e0, dWas.z * r0), at.add(d.x * r0, .03 + h * e0, d.z * r0), at.add(d.x * r1, .03 + h * e1, d.z * r1), at.add(dWas.x * r1, .03 + h * e1, dWas.z * r1),
                            colWas, col, col, colWas, a0 * stWas, a0 * st, a1 * st, a1 * stWas);
                }
                dWas = d; colWas = col; stWas = st;
            }
        }
    }

    /** Rings bunching up on a spot: where something will land, {@code k} from 0 (told) to 1 (now), out to {@code r}. */
    static void bunch(Canvas c, Vec3 at, float r, float k, Vec3 dir, float a) {
        for (int i = 0; i < 4; i++) {
            float q = Math.clamp((k - i * .16F) / (1 - i * .16F), 0, 1);
            if (q > 0) dring(c, at.add(0, .055 + .004 * i, 0), lerp(easeOut(q), r * 1.5F, r * (1 - .13F * i)), .1F + .03F * r * .3F, dir, a * q);
        }
    }

    /** The ground {@code at} stands on, for what is thrown off it. */
    static BlockState ground(Canvas c, Vec3 at) { return c.level.getBlockState(BlockPos.containing(at.x, at.y - .3, at.z)); }
    static float yaw(Vec3 way) { return RedshiftGeometry.yaw(way); }
}
