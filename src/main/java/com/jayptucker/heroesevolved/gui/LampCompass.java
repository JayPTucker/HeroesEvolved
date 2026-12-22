package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Shade's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/shade-tree.html}): a moonlit floor
 * seen from above, and the mouse is a lamp on it. You stand in the middle, throwing as many shadows as your Level gives you;
 * each branch is one of your shadow's arms, laid along the floor as far as it is learned; each skill is a stone, and a
 * learned one's shadow is a hand. Everything falls away from the lamp. Learning one is Underhand: a hand runs out to it and
 * goes home.
 */
final class LampCompass {
    private static final int MOON = 0xF4EBCF, DEEP = 0x26388C, INK = 0x070914;
    private static final float OUT = .42F, BACK = .4F;
    private static float lampX = Float.NaN, lampY, clock, before, casts;
    private static final float[] LENGTH = new float[4];

    private final CompassTree c;
    private final Light g;
    private final float t, now, r, dt;
    /** While a shape is drawn: how far it is moved for its moonlit edge. */
    private float ox, oy;

    private LampCompass(CompassTree c, Matrix4f pose, float now, float mouseX, float mouseY) {
        this.c = c; this.now = now; r = c.r; g = new Light(pose);
        dt = Math.clamp(now - before, 0, .05F);
        before = now;
        clock += dt * (VisualComfort.reduceFlashing() ? .25F : 1);
        t = clock;
        boolean in = mouseX >= c.left && mouseX < c.left + c.width && mouseY >= c.top && mouseY < c.top + c.height;
        // With no mouse on it, the lamp goes slowly round by itself.
        float wx = in ? mouseX : c.cx + (float) Math.cos(t * .22F - 2.3F) * c.rx * .62F, wy = in ? mouseY : c.cy + sin(t * .22F - 2.3F) * c.ry * .62F;
        if (Float.isNaN(lampX) || lampX < c.left || lampX > c.left + c.width || lampY < c.top || lampY > c.top + c.height) { lampX = wx; lampY = wy; }
        float k = Math.min(1, dt * (in ? 14 : 2.4F));
        lampX += (wx - lampX) * k; lampY += (wy - lampY) * k;
    }

    static void draw(CompassTree c, GuiGraphics gui, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        LampCompass s = new LampCompass(c, gui.pose().last().pose(), now, mouseX, mouseY);
        s.floor();
        for (int b = 0; b < 4; b++) s.arm(b, learned, level);
        for (Place p : c.places()) s.shadow(p, state.apply(p.node()));
        s.middle(level);
        s.reaching();
        for (Place p : c.places()) s.stone(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        s.g.finish(false);
        Light lamp = new Light(gui.pose().last().pose());
        float fl = 1 + .05F * sin(s.t * 11) + .04F * sin(s.t * 17.3F), size = s.r * .03F;
        lamp.blob(lampX, lampY, size * 6 * fl, size * 6 * fl, MOON, .45F);
        lamp.blob(lampX, lampY, size * 1.8F * fl, size * 1.8F * fl, 0xFFFAE8, 1);
        lamp.finish(true);
    }

    // ---- Small things

    private static float clamp(float x, float a, float b) { return Math.max(a, Math.min(b, x)); }
    private static float ease(float x) { x = clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static float easeOut(float x) { float q = 1 - clamp(x, 0, 1); return 1 - q * q * q; }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static int mix(int a, int b, float k) {
        k = clamp(k, 0, 1);
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; out |= Math.round(x + (y - x) * k) << s; }
        return out;
    }
    private static float awayAngle(float x, float y) { return (float) Math.atan2(y - lampY, x - lampX); }
    private static float far(float x, float y) { return (float) Math.hypot(x - lampX, y - lampY); }

    private void tri(float x1, float y1, float x2, float y2, float x3, float y3, float a) { g.tri(x1 + ox, y1 + oy, a, x2 + ox, y2 + oy, a, x3 + ox, y3 + oy, a); }
    private void slab(float x0, float y0, float x1, float y1, float w0, float w1, float a) {
        float an = (float) Math.atan2(y1 - y0, x1 - x0) + HALF_PI, dx = cos(an), dy = sin(an);
        tri(x0 + dx * w0, y0 + dy * w0, x0 - dx * w0, y0 - dy * w0, x1 - dx * w1, y1 - dy * w1, a);
        tri(x0 + dx * w0, y0 + dy * w0, x1 - dx * w1, y1 - dy * w1, x1 + dx * w1, y1 + dy * w1, a);
    }
    private void cap(float x, float y, float rad, float from, float a) {
        for (int i = 0; i < 6; i++) { float a0 = from + (float) Math.PI * i / 6, a1 = from + (float) Math.PI * (i + 1) / 6; tri(x, y, x + cos(a0) * rad, y + sin(a0) * rad, x + cos(a1) * rad, y + sin(a1) * rad, a); }
    }
    private void capsule(float x0, float y0, float x1, float y1, float w0, float w1, float a) {
        float an = (float) Math.atan2(y1 - y0, x1 - x0);
        slab(x0, y0, x1, y1, w0, w1, a); cap(x0, y0, w0, an + HALF_PI, a); cap(x1, y1, w1, an - HALF_PI, a);
    }
    /** Something flat, drawn twice: its edge on the side that faces the lamp, then itself in ink over it. It is solid, so its parts may overlap. */
    private void lay(float x, float y, int ink, float rim, Runnable shape) {
        float a = awayAngle(x, y), e = Math.max(.55F, r * .0058F);
        ox = -cos(a) * e; oy = -sin(a) * e; g.color(mix(DEEP, MOON, .3F + .55F * rim)); shape.run();
        ox = oy = 0; g.color(ink); shape.run();
    }

    /** A hand at the wrist x,y pointing along {@code a}: how far its fingers spread, and how far they curl in. */
    private void hand(float x, float y, float a, float s, float open, float bend, int side, float al) {
        float ca = cos(a), sa = sin(a);
        java.util.function.BiFunction<Float, Float, float[]> at = (u, v) -> new float[]{x + (ca * u - sa * v * side) * s, y + (sa * u + ca * v * side) * s};
        float[] p = at.apply(.02F, 0F), q = at.apply(.42F, 0F);
        capsule(p[0], p[1], q[0], q[1], .17F * s, .27F * s, al);
        float[] length = {.86F, 1, .94F, .72F};
        for (int i = 0; i < 4; i++) {
            float v = -.21F + .14F * i, d = (i - 1.5F) * .2F * open + .02F, k = length[i] * .48F, d2 = d - bend * (i - 1.2F) * .5F, qu = .42F + cos(d) * k, qv = v + sin(d) * k, in = 1 - .45F * bend;
            p = at.apply(.42F, v); q = at.apply(qu, qv); float[] e = at.apply(qu + cos(d2) * k * in, qv + sin(d2) * k * in);
            capsule(p[0], p[1], q[0], q[1], .085F * s, .07F * s, al); capsule(q[0], q[1], e[0], e[1], .07F * s, .035F * s, al);
        }
        float d = -.95F * (.35F + .65F * open), mu = .14F + cos(d) * .36F, mv = -.14F + sin(d) * .36F;
        p = at.apply(.14F, -.14F); q = at.apply(mu, mv); float[] e = at.apply(mu + .24F, mv - .05F);
        capsule(p[0], p[1], q[0], q[1], .085F * s, .07F * s, al); capsule(q[0], q[1], e[0], e[1], .07F * s, .04F * s, al);
    }
    /** Somebody, laid out from their feet at x,y along {@code a}, {@code l} long and {@code w} wide. */
    private void person(float x, float y, float a, float l, float w, float reach, float sway) {
        float ca = cos(a), sa = sin(a);
        bar(x, y, ca, sa, l, w, 0, -.13F, .42F, -.12F, .12F, .13F); bar(x, y, ca, sa, l, w, 0, .13F, .42F, .12F, .12F, .13F);
        bar(x, y, ca, sa, l, w, .36F, 0, .76F, sway * .1F, .26F, .28F); bar(x, y, ca, sa, l, w, .74F, sway * .12F, 1, sway * .2F, .25F, .25F);
        for (int s = -1; s <= 1; s += 2) {
            float u = .36F - reach * .14F, v = s * (.42F + .12F * reach);
            bar(x, y, ca, sa, l, w, .75F, s * .33F, u, v, .11F, .1F);
            if (reach > 0) for (int i = -1; i <= 1; i++) bar(x, y, ca, sa, l, w, u, v, u - .1F * reach, v + i * .12F, .045F, .02F);
        }
    }
    private void bar(float x, float y, float ca, float sa, float l, float w, float u0, float v0, float u1, float v1, float w0, float w1) {
        slab(x + ca * u0 * l - sa * v0 * w, y + sa * u0 * l + ca * v0 * w, x + ca * u1 * l - sa * v1 * w, y + sa * u1 * l + ca * v1 * w, w0 * w, w1 * w, 1);
    }

    // ---- The floor

    private static final float[] STOPS = {0, .07F, .2F, .45F, .8F, 1.2F};
    private static final int[] LIT = {0xA8A396, 0x7B7E8D, 0x4A5480, 0x303B6C, 0x1B2350, 0x12183A};
    private static int lit(float d) {
        for (int i = 1; i < STOPS.length; i++) if (d < STOPS[i]) return mix(LIT[i - 1], LIT[i], (d - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]));
        return LIT[LIT.length - 1];
    }
    private void floor() {
        // Flagstones, each as bright as the lamp makes it; finer near it, so its pool of light is round.
        float s = clamp(r * .12F, 9, 26), reach = Math.max(c.width, c.height) * .86F;
        int nx = (int) Math.ceil(c.width / s) + 1, ny = (int) Math.ceil(c.height / s) + 1, fine = 3;
        float x0 = c.cx % s - s / 2, y0 = c.cy % s - s / 2;
        while (x0 > c.left) x0 -= s; while (x0 < c.left - s) x0 += s;
        while (y0 > c.top) y0 -= s; while (y0 < c.top - s) y0 += s;
        for (int j = 0; j <= ny; j++) for (int i = 0; i <= nx; i++) {
            float x = x0 + i * s, y = y0 + j * s, v = hash(i * 3.3F + j * 17.7F) - .5F, q = s / fine;
            for (int a = 0; a < fine * fine; a++) {
                float qx = x + a % fine * q, qy = y + a / fine * q;
                int col = lit(far(qx + q / 2, qy + q / 2) / reach);
                g.square(qx, qy, q, v < 0 ? mix(col, INK, -v * .4F) : mix(col, MOON, v * .1F), 1);
            }
            g.color(0x060812);
            g.tri(x, y, .4F, x + s, y, .4F, x + s, y + .5F, .4F); g.tri(x, y, .4F, x + s, y + .5F, .4F, x, y + .5F, .4F);
            g.tri(x, y, .4F, x + .5F, y, .4F, x + .5F, y + s, .4F); g.tri(x, y, .4F, x + .5F, y + s, .4F, x, y + s, .4F);
        }
    }

    // ---- A branch: one of your shadow's arms, as far as it has been learned

    private void arm(int b, Set<String> learned, int level) {
        float a = CompassTree.BEARING[b], out = 0;
        boolean open = c.opened(b, level);
        for (Place p : c.places()) if (p.node().branch() == b && learned.contains(p.node().id()) && arrived(p)) out = Math.max(out, p.radius());
        float want = out > 0 ? out + .03F : 0;
        LENGTH[b] += (want - LENGTH[b]) * Math.min(1, dt * 6);
        // The shade it could reach over, not taken yet.
        float half = r * .07F;
        for (int i = 0; i < 10; i++) {
            float r0 = .1F + .098F * i, r1 = r0 + .098F, k0 = (open ? .5F : .22F) * (1 - ease((r0 - .7F) / .4F)), k1 = (open ? .5F : .22F) * (1 - ease((r1 - .7F) / .4F));
            strip(c.px(a, r0), c.py(a, r0), c.px(a, r1), c.py(a, r1), half * (.6F + .4F * r0), k0, k1);
        }
        float length = LENGTH[b];
        if (length < .14F) return;
        float full = (float) Math.hypot(c.px(a, length) - c.cx, c.py(a, length) - c.cy), s = r * .098F, ux = cos(a), uy = sin(a), vx = -uy, vy = ux;
        boolean body = b == 3;
        float wrist = Math.max(r * .1F, full - (body ? r * .16F : s * .35F)), seed = b * 2.1F;
        java.util.function.Function<Float, float[]> at = q -> { float w = r * .007F * sin(q / r * 9 - t * 1.6F + seed) * clamp((q / r - .15F) * 4, 0, 1); return new float[]{c.cx + ux * q + vx * w, c.cy + uy * q + vy * w}; };
        float[] end = at.apply(wrist);
        float x = end[0], y = end[1], an = a + .05F * sin(t * 1.1F + seed);
        lay((c.cx + x) / 2, (c.cy + y) / 2, mix(INK, DEEP, .55F), 1, () -> {
            int n = 14;
            for (int i = 0; i < n; i++) {
                float q0 = r * .03F + (wrist - r * .03F) * i / n, q1 = r * .03F + (wrist - r * .03F) * (i + 1) / n;
                float[] p = at.apply(q0), q = at.apply(q1);
                capsule(p[0], p[1], q[0], q[1], r * (.034F - .016F * q0 / wrist), r * (.034F - .016F * q1 / wrist), 1);
            }
            switch (b) {
                case 0 -> hand(x, y, an, s * 1.15F, .06F, 0, 1, 1);
                case 1 -> {
                    // Two fingers, walking.
                    float st = sin(t * 2.2F) * .16F;
                    capsule(x, y, x + ux * s * .34F, y + uy * s * .34F, s * .2F, s * .27F, 1);
                    for (int i = -1; i <= 1; i += 2) {
                        float d = an + i * (.24F + st * i), mx = x + ux * s * .4F + cos(d) * s * .45F, my = y + uy * s * .4F + sin(d) * s * .45F;
                        capsule(x + ux * s * .4F + vx * i * s * .1F, y + uy * s * .4F + vy * i * s * .1F, mx, my, s * .1F, s * .08F, 1);
                        capsule(mx, my, mx + cos(d - i * .2F) * s * .5F, my + sin(d - i * .2F) * s * .5F, s * .08F, s * .04F, 1);
                    }
                }
                case 2 -> hand(x, y, an, s * 1.15F, .75F + .15F * sin(t * 1.3F), .9F, 1, 1);
                default -> person(x - ux * r * .02F, y - uy * r * .02F, an, r * .25F, r * .115F, 1, sin(t * 1.4F));
            }
        });
        // The light that hand is closed round.
        if (b == 2) g.blob(x + ux * s * .66F, y + uy * s * .66F, s * .42F, s * .42F, MOON, .95F);
    }
    private void strip(float x0, float y0, float x1, float y1, float w, float a0, float a1) {
        float an = (float) Math.atan2(y1 - y0, x1 - x0) + HALF_PI, dx = cos(an) * w, dy = sin(an) * w;
        g.color(INK);
        for (int s = -1; s <= 1; s += 2) {
            g.tri(x0, y0, a0, x1, y1, a1, x1 + dx * s, y1 + dy * s, 0);
            g.tri(x0, y0, a0, x1 + dx * s, y1 + dy * s, 0, x0 + dx * s, y0 + dy * s, 0);
        }
    }

    private boolean arrived(Place p) {
        for (CompassTree.Ripple one : CompassTree.RIPPLES) if (one.node().equals(p.node().id()) && now - one.at() < OUT) return false;
        return true;
    }
    /** A hand runs out from you, closes on the stone, and goes home. */
    private void reaching() {
        for (CompassTree.Ripple one : CompassTree.RIPPLES) for (Place p : c.places()) {
            float e = now - one.at();
            if (!p.node().id().equals(one.node()) || e < 0 || e > OUT + BACK + .1F) continue;
            float out = e < OUT ? easeOut(e / OUT) : 1 - ease((e - OUT - .08F) / BACK), shut = clamp((e - OUT * .75F) / (OUT * .3F), 0, 1), s = r * .085F;
            if (out <= .02F) continue;
            float a = (float) Math.atan2(p.y() - c.cy, p.x() - c.cx), end = Math.max(r * .05F, ((float) Math.hypot(p.x() - c.cx, p.y() - c.cy) - s * .5F) * out), x = c.cx + cos(a) * end, y = c.cy + sin(a) * end;
            lay(c.cx, c.cy, mix(INK, DEEP, .4F), 1, () -> { capsule(c.cx + cos(a) * r * .02F, c.cy + sin(a) * r * .02F, x, y, r * .024F, r * .013F, 1); hand(x, y, a, s, 1.1F - .9F * shut, shut, 1, 1); });
        }
    }

    // ---- A skill: a stone on the floor

    private float radius(Place p) { return c.unit() * .6F * size(p.node()); }
    private void shadow(Place p, State is) {
        boolean has = is == State.LEARNED && arrived(p);
        if (!has && is != State.READY) return;
        float s = radius(p), a = awayAngle(p.x(), p.y()), len = clamp(far(p.x(), p.y()) * .17F, s * .9F, r * .125F);
        if (has) {
            float b = a + .07F * sin(t * 1.7F + p.x()), x = p.x() + cos(b) * len, y = p.y() + sin(b) * len;
            lay(p.x(), p.y(), INK, .6F, () -> { capsule(p.x(), p.y(), x, y, s * .72F, s * .34F, 1); hand(x, y, b, s * 1.75F, .85F + .25F * sin(t * 1.3F + p.y() * .3F), 0, p.index() % 2 == 0 ? 1 : -1, 1); });
        } else {
            float dx = -sin(a) * s * .85F, dy = cos(a) * s * .85F, x = p.x() + cos(a) * (len + s), y = p.y() + sin(a) * (len + s);
            g.color(INK);
            g.tri(p.x() + dx, p.y() + dy, .75F, p.x() - dx, p.y() - dy, .75F, x - dx, y - dy, 0); g.tri(p.x() + dx, p.y() + dy, .75F, x - dx, y - dy, 0, x + dx, y + dy, 0);
        }
    }
    private void hoop(float x, float y, float rad, float w, int col, float a) {
        g.color(col);
        for (int i = 0; i < 28; i++) {
            float a0 = i / 28F * TAU, a1 = (i + 1) / 28F * TAU, in = rad - w, c0 = cos(a0), s0 = sin(a0), c1 = cos(a1), s1 = sin(a1);
            tri(x + c0 * in, y + s0 * in, x + c1 * in, y + s1 * in, x + c1 * rad, y + s1 * rad, a); tri(x + c0 * in, y + s0 * in, x + c1 * rad, y + s1 * rad, x + c0 * rad, y + s0 * rad, a);
        }
    }
    private void stone(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED && arrived(p), ready = is == State.READY;
        float s = radius(p), x = p.x(), y = p.y(), a = awayAngle(x, y), beat = .5F + .5F * sin(t * 3 + p.radius() * 15);
        int pale = has ? MOON : ready ? mix(0x969EBE, MOON, .35F + .5F * beat) : is == State.WAITING ? 0x6A749E : 0x464E70, dark = has ? mix(INK, DEEP, .75F) : 0x12162A;
        if (picked) g.blob(x, y, s * 3.6F, s * 3.6F, MOON, .5F);
        if (n.active() && !n.signature()) hoop(x, y, s * 1.8F, Math.max(.6F, s * .3F), pale, has || ready ? 1 : .8F);
        if (n.capstone()) {
            // An eclipse: the dark disc, and light all the way round it.
            g.blob(x, y, s * 2.4F, s * 2.4F, MOON, has ? .7F : ready ? .35F + .2F * beat : .1F);
            g.disc(x, y, s * 1.2F, pale, 1); g.disc(x, y, s * .92F, dark, 1);
        } else if (n.signature()) {
            // A crescent, its back to the lamp, as the moon's is to the sun.
            g.disc(x, y, s, dark, 1);
            g.color(pale);
            float back = a + (float) Math.PI;
            for (int i = 0; i < 18; i++) {
                float a0 = -1.75F + 3.5F * i / 18, a1 = -1.75F + 3.5F * (i + 1) / 18, w0 = .62F * cos(a0 * .9F), w1 = .62F * cos(a1 * .9F);
                tri(x + cos(back + a0) * s, y + sin(back + a0) * s, x + cos(back + a1) * s, y + sin(back + a1) * s, x + cos(back + a1) * s * (1 - w1), y + sin(back + a1) * s * (1 - w1), 1);
                tri(x + cos(back + a0) * s, y + sin(back + a0) * s, x + cos(back + a1) * s * (1 - w1), y + sin(back + a1) * s * (1 - w1), x + cos(back + a0) * s * (1 - w0), y + sin(back + a0) * s * (1 - w0), 1);
            }
        } else if (n.evolution() && rival(p) instanceof Place o) {
            // One stone, cut in two: its cut side is toward the other half.
            float to = (float) Math.atan2(o.y() - y, o.x() - x) + HALF_PI;
            if (has) g.disc(x, y, s * 1.16F, dark, 1);
            g.color(pale); cap(x, y, s * 1.16F, to, 1);
        } else if (has) { g.disc(x - cos(a) * s * .16F, y - sin(a) * s * .16F, s * 1.12F, pale, 1); g.disc(x + cos(a) * s * .2F, y + sin(a) * s * .2F, s * .96F, dark, 1); }
        else g.disc(x, y, s * (ready ? .98F : .82F), pale, 1);
    }
    private Place rival(Place p) { for (Place o : c.places()) if (o.node().id().equals(p.node().rival())) return o; return null; }

    // ---- You, and every shadow you cast

    private void middle(int level) {
        int n = level >= 30 ? 8 : level >= 20 ? 6 : level >= 10 ? 4 : 2;
        float h = r * .19F, x = c.cx, feet = c.cy + h * .44F, a = awayAngle(x, feet), lon = clamp(far(x, feet) / r, .25F, 1.1F);
        casts += (n - casts) * Math.min(1, dt * 4);
        g.blob(x, feet, r * .17F, r * .14F, lit(far(x, feet) / Math.max(c.width, c.height) / .86F), 1);
        for (int i = (int) Math.ceil(casts) - 1; i >= 0; i--) {
            // The first falls straight away from the lamp; the rest fall where no light can explain them.
            float k = clamp(casts - i, 0, 1), b = a + (i % 2 == 1 ? 1 : -1) * (float) Math.ceil(i / 2F) * TAU / Math.max(2, casts) + .06F * sin(t * 1.3F + i * 2.1F), l = h * (.5F + (i > 0 ? .16F : .5F) * lon) * k;
            int q = i;
            lay(x, feet, mix(INK, DEEP, i > 0 ? .6F : .1F), .5F, () -> person(x, feet, b, l, h * (n > 4 ? .23F : .3F), level >= 20 ? 1 : 0, sin(t * 1.1F + q)));
        }
        // At 30 two of them won't lie down.
        float up = clamp((casts - 6) / 2, 0, 1);
        if (up > .02F) for (int s = -1; s <= 1; s += 2) { int q = s; lay(x, feet, mix(INK, DEEP, .1F), 1, () -> person(x + q * h * .42F, feet - h * .1F, -HALF_PI + q * .13F + .03F * sin(t + q), h * 1.5F * up, h * .5F, 1, sin(t * .9F + q))); }
        figure(x, feet, h, cos(a) < 0 ? -1 : 1);
    }
    /** They look at where their shadow falls, not at the light. */
    private void figure(float x, float y, float h, int dir) {
        float br = .03F * sin(t * 1.6F);
        part(x, y, h, dir, .02F, -.39F, .13F, .39F, .22F, 0x2A3152); part(x, y, h, dir, -.02F, -.39F, .13F, .39F, -.2F, 0x39426A);
        part(x, y, h, dir, .02F, -.72F, .12F, .34F, -.3F + br, 0x8D6446); part(x, y, h, dir, 0, -.76F, .18F, .39F, .03F, 0x323B63); part(x, y, h, dir, 0, -.45F, .172F, .05F, .03F, 0x7F8FC4);
        part(x, y, h, dir, 0, -.73F, .12F, .2F, .12F - br, 0x414C7C); part(x, y, h, dir, -.024F, -.54F, .11F, .16F, .12F - br, 0xB98A66);
        part(x, y, h, dir, .03F, -1, .25F, .25F, .08F, 0xB98A66); part(x, y, h, dir, .02F, -1.02F, .27F, .1F, .08F, 0x241A16);
    }
    private void part(float x, float y, float h, int dir, float px, float py, float w, float l, float rot, int col) {
        float ca = cos(rot), sa = sin(rot), half = w * h / 2, length = l * h;
        float[] u = {-half, half, half, -half}, v = {0, 0, length, length}, q = new float[8];
        for (int i = 0; i < 4; i++) { float bx = px * h + u[i] * ca - v[i] * sa, by = py * h + u[i] * sa + v[i] * ca, lean = .05F; q[i * 2] = x + dir * (bx * cos(lean) - by * sin(lean)); q[i * 2 + 1] = y + bx * sin(lean) + by * cos(lean); }
        g.color(col); tri(q[0], q[1], q[2], q[3], q[4], q[5], 1); tri(q[0], q[1], q[4], q[5], q[6], q[7], 1);
    }
}
