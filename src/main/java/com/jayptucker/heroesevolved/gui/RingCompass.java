package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.ring;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;
import static com.jayptucker.heroesevolved.gui.CompassTree.wrap;

/**
 * Redshift's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/redshift-tree.html}): a sky seen
 * from the run. The mouse is where they are running to, so the stars crowd together and turn teal on that side, and thin
 * out, stretch and redden on the other. In the middle runs the player, in their own skin, with as many late images and
 * rings as their Level gives them; each branch is a long photograph of something quick going past, lit as far out as the
 * furthest thing learned; a node is a star. Learning one is a run: out to it, and the late images come home to it. Put the
 * mouse on the runner and there is nowhere to run to: the sky stops dead, every branch's light runs in, and the ring goes
 * out. Teal is coming, ember red is leaving, magenta is here; there are no other colours.
 */
final class RingCompass {
    private static final float[] STAR = {236, 226, 226}, HOT = {255, 70, 172}, MINT = {150, 255, 236}, TEAL = {20, 214, 192}, TEAL_D = {0, 92, 98},
            RED = {246, 36, 34}, RED_D = {140, 8, 20}, ROSE = {255, 122, 132}, DUSK = {110, 50, 170};
    private static final int STARS = 230, ACROSS = 9;
    /** The dead stop: every branch's light is home by here (seconds). */
    private static final float HOME = .6F;
    /** A run out to a learned node, and its light home to it. */
    private static final float OUT = .42F, BACK = .34F;

    // The run: which way, how fast, how far so far, which side they face; one compass at a time.
    private static float a = -.12F, v, ox, oy, step, trail, stopped = -100, before, clock;
    private static int face = 1;
    private static boolean onThem;

    private final CompassTree c;
    private final Matrix4f pose;
    private final float now, t, r, cx, cy, since;
    private final Set<String> learned;
    private final int level;

    private RingCompass(CompassTree c, Matrix4f pose, float now, Set<String> learned, int level, float mouseX, float mouseY) {
        this.c = c; this.pose = pose; this.now = now; this.learned = learned; this.level = level;
        r = c.r; cx = c.cx; cy = c.cy;
        float dt = Mth.clamp(now - before, 0, .05F), slow = VisualComfort.reduceFlashing() ? .3F : 1;
        if (now < before) stopped = -100;
        before = now;
        clock += dt * slow;
        t = clock;
        float dx = mouseX - cx, dy = mouseY - cy, d = (float) Math.hypot(dx, dy);
        boolean in = mouseX >= c.left && mouseX < c.left + c.width && mouseY >= c.top && mouseY < c.top + c.height, far = in && d > r * .14F, on = in && d < r * .1F;
        if (on && !onThem && now - stopped > 1.6F) stopped = now;
        onThem = on;
        since = now - stopped;
        // With no mouse they idle along to the right.
        float want = far ? .25F + .7F * Mth.clamp((d - r * .14F) / (r * .8F), 0, 1) : .3F, to = far ? (float) Math.atan2(dy, dx) : -.12F + .1F * sin(t * .4F);
        if (since < HOME + .7F || on) v = 0;
        else { v += (want - v) * Math.min(1, dt * 2.4F); a += wrap(to - a) * Math.min(1, dt * 5); }
        trail = since >= HOME && since < HOME + .3F ? 0 : since < HOME ? trail : trail + (Math.min(1, v * 1.5F) - trail) * Math.min(1, dt * 3);
        if (Math.abs(Math.cos(a)) > .18) face = Math.cos(a) < 0 ? -1 : 1;
        ox += (float) Math.cos(a) * v * r * 1.6F * dt * slow; oy += sin(a) * v * r * 1.6F * dt * slow;
        step += (v > .02F ? 5 + 13 * v : 0) * dt * slow;
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        RingCompass s = new RingCompass(c, g.pose().last().pose(), now, learned, level, mouseX, mouseY);
        Light sky = new Light(s.pose);
        s.sky(sky);
        for (int b = 0; b < 4; b++) s.branch(sky, b);
        sky.finish(true);

        Light dark = new Light(s.pose);
        dark.blob(s.cx, s.cy, s.r * .17F, s.r * .17F, 0x04050A, .9F);
        dark.finish(false);
        Light rings = new Light(s.pose);
        s.rings(rings);
        rings.finish(true);
        s.runner();
        Light home = new Light(s.pose);
        s.burst(home);
        for (Place p : c.places()) s.under(home, p, state, p == over || p.node().id().equals(selected));
        home.finish(true);

        Light solid = new Light(s.pose);
        for (Place p : c.places()) s.star(solid, p, state);
        solid.finish(false);
        s.runs();
    }

    // ---- Colours

    private static float[] mix(float[] x, float[] y, float k) {
        k = Mth.clamp(k, 0, 1);
        return new float[]{x[0] + (y[0] - x[0]) * k, x[1] + (y[1] - x[1]) * k, x[2] + (y[2] - x[2]) * k};
    }
    /** The colour light has when it comes from here: teal ahead of the run, red behind it. */
    private static float[] shift(float[] col, float d) { return d > 0 ? mix(col, TEAL, d) : mix(col, RED, -d); }
    private static int rgb(float[] c) { return (int) c[0] << 16 | (int) c[1] << 8 | (int) c[2]; }
    private static float clamp01(float x) { return Mth.clamp(x, 0, 1); }
    private static float easeOut(float x) { x = 1 - clamp01(x); return 1 - x * x * x; }

    // ---- Shapes

    /** A ring round (x, y): teal on the side {@code ang} points to and red on the other. */
    private void dring(Light light, float x, float y, float radius, float w, float ang, float alpha) {
        if (alpha <= .003F || radius <= 0) return;
        int n = 30;
        for (int i = 0; i < n; i++) {
            float a0 = i / (float) n * TAU, a1 = (i + 1) / (float) n * TAU;
            arc(light, x, y, radius, w, a0, a1, side(a0 - ang), alpha * weight(a0 - ang), side(a1 - ang), alpha * weight(a1 - ang));
        }
    }
    private static float[] side(float off) {
        float k = (1 - (float) Math.cos(off)) / 2;
        return k < .25F ? mix(MINT, TEAL, k * 4) : k < .55F ? mix(TEAL, HOT, (k - .25F) / .3F) : k < .85F ? mix(HOT, RED, (k - .55F) / .3F) : mix(RED, RED_D, (k - .85F) / .15F);
    }
    private static float weight(float off) { float k = (1 - (float) Math.cos(off)) / 2; return 1 - .6F * CompassTree.bell(k - .55F, .2F); }

    /** A slice of a soft-edged ring. */
    private static void arc(Light light, float x, float y, float radius, float w, float a0, float a1, float[] c0, float o0, float[] c1, float o1) {
        float x0 = (float) Math.cos(a0), y0 = sin(a0), x1 = (float) Math.cos(a1), y1 = sin(a1), in = Math.max(0, radius - w), out = radius + w;
        light.quad(x + x0 * in, y + y0 * in, c0, 0, x + x0 * radius, y + y0 * radius, c0, o0, x + x1 * radius, y + y1 * radius, c1, o1, x + x1 * in, y + y1 * in, c1, 0);
        light.quad(x + x0 * radius, y + y0 * radius, c0, o0, x + x0 * out, y + y0 * out, c0, 0, x + x1 * out, y + y1 * out, c1, 0, x + x1 * radius, y + y1 * radius, c1, o1);
    }
    /** A piece of the Starbow: teal inside, dusk, magenta, red outside. */
    private static void bow(Light light, float x, float y, float radius, float w, float from, float to, float alpha) {
        if (alpha <= .003F) return;
        float[][] cols = {TEAL, DUSK, HOT, RED};
        int n = Math.max(6, (int) (Math.abs(to - from) * 5));
        for (int k = 0; k < 4; k++) for (int i = 0; i < n; i++) {
            float a0 = from + (to - from) * i / n, a1 = from + (to - from) * (i + 1) / n;
            arc(light, x, y, radius + (k - 1.5F) * w * .5F, w * .5F, a0, a1, cols[k], alpha * (k == 1 ? .7F : 1), cols[k], alpha * (k == 1 ? .7F : 1));
        }
    }

    // ---- The sky

    /** Every star streams past, crowded and teal toward where they run, thin, long and red behind. */
    private void sky(Light light) {
        float beta = v * .62F, ca = (float) Math.cos(a), sa = sin(a), w = c.width * 1.3F, h = c.height * 1.3F;
        for (int i = 0; i < STARS; i++) {
            float z = .25F + .75F * hash(i * 1.3F) * hash(i * 1.3F), m = hash(i * 5.9F + 3), x = hash(i * 3.1F + 1) * w - ox * z, y = hash(i * 7.7F + 2) * h - oy * z;
            x = (x % w + w) % w - w / 2; y = (y % h + h) % h - h / 2;
            float far = Math.max(1, (float) Math.hypot(x, y)), q = (x * ca + y * sa) / far, c2 = (q + beta) / (1 + beta * q), s2 = (y * ca - x * sa < 0 ? -1 : 1) * (float) Math.sqrt(Math.max(0, 1 - c2 * c2));
            x = cx + far * (c2 * ca - s2 * sa); y = cy + far * (c2 * sa + s2 * ca);
            float d = c2 * v, thick = (.35F + .6F * m * z) * .7F, len = thick + v * (3 + 10 * z) * (d < 0 ? 1.25F : .7F);
            float alpha = (.16F + .5F * m) * (.8F + .2F * sin(t * 2 + hash(i * 2.3F) * TAU)) * (1 + .5F * d) * clamp01((far - r * .12F) / (r * .2F));
            float[] col = shift(STAR, d * 1.25F);
            dash(light, x, y, ca, sa, len, thick, col, alpha * .45F);
            dash(light, x, y, ca, sa, len * .45F, thick, col, alpha);
        }
        light.blob(cx + ca * c.rx * .9F, cy + sa * c.ry * .9F, r * .8F, r * .8F, rgb(TEAL_D), .32F * v);
        light.blob(cx - ca * c.rx * .9F, cy - sa * c.ry * .9F, r * .8F, r * .8F, rgb(RED_D), .26F * v);
    }
    private static void dash(Light light, float x, float y, float dx, float dy, float half, float w, float[] col, float alpha) {
        float ax = dx * half, ay = dy * half, sx = -dy * w, sy = dx * w;
        light.quad(x - ax + sx, y - ay + sy, col, alpha, x + ax + sx, y + ay + sy, col, alpha, x + ax - sx, y + ay - sy, col, alpha, x - ax - sx, y - ay - sy, col, alpha);
    }

    // ---- A branch: a long photograph of something going past (0 Curve, 1 Ahead, 2 Behind, 3 Starbow)

    /** How much of a branch hangs in the air: from the middle out to here. */
    private float hanging() { return since < HOME ? 1 - (since / HOME) * (since / HOME) : easeOut((since - HOME - .25F) / .9F); }
    /** The bright front of the light coming home, as a share of the way out; under 0 when there is none. */
    private float front() { return since < HOME ? 1 - (since / HOME) * (since / HOME) : -1; }
    private float top(int b) { float out = c.reach(b, learned); return out > 0 ? out + .075F : 0; }
    private float x(int b, float at, float across) { float d = CompassTree.BEARING[b]; return cx + (float) Math.cos(d) * at * c.rx - sin(d) * across; }
    private float y(int b, float at, float across) { float d = CompassTree.BEARING[b]; return cy + sin(d) * at * c.ry + (float) Math.cos(d) * across; }
    /** Curve swings from one node to the next, always round the outside of it. */
    private float swing(int b, float at) { return b == 0 ? r * .052F * (float) Math.cos(Math.PI * (at - ring(0)) / (ring(1) - ring(0))) * clamp01((at - .1F) / .1F) : 0; }

    private void streak(Light light, int b, float r0, float r1, float off, float w, float[] col, float alpha, float gleam) {
        if (alpha <= .003F || r1 - r0 < .012F) return;
        int n = b == 0 ? 26 : 12;
        float px = 0, py = 0, qx = 0, qy = 0, before = 0;
        float[] was = col;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, at = r0 + (r1 - r0) * u, o = off * (.35F + .65F * clamp01((at - .08F) / .2F)) + swing(b, at), h = w * (.5F + .5F * sin((float) Math.PI * Math.min(1, u * 1.15F + .1F)));
            float glint = gleam > .1F && gleam < .9F ? CompassTree.bell(u - gleam, .07F) : 0, k = alpha * clamp01(u / .14F) * clamp01((1 - u) / .1F) * (.75F + .9F * glint);
            float[] tint = mix(col, HOT, .45F * glint);
            float lx = x(b, at, o + h), ly = y(b, at, o + h), rx = x(b, at, o - h), ry = y(b, at, o - h);
            if (i > 0) light.quad(px, py, was, before, lx, ly, tint, k, rx, ry, tint, k, qx, qy, was, before);
            px = lx; py = ly; qx = rx; qy = ry; before = k; was = tint;
        }
    }
    private static float[] across(int b, float k, int j) {
        if (b == 1) return j % 4 == 1 ? MINT : j % 3 == 2 ? TEAL_D : TEAL;
        if (b == 2) return j % 4 == 1 ? ROSE : j % 3 == 2 ? RED_D : RED;
        if (b == 0) return k < -.3F ? TEAL : k > .3F ? RED : HOT;
        return Math.abs(k) < .3F ? TEAL : Math.abs(k) < .6F ? HOT : RED;
    }
    private void branch(Light light, int b) {
        boolean open = c.opened(b, level);
        float bearing = CompassTree.BEARING[b], seed = 1.3F + b * 1.7F, from = .09F, full = ring(5) + .09F, d = (float) Math.cos(bearing - a) * v, top = top(b), hang = hanging();
        float half = r * (b == 0 ? .05F : .066F) * (1 + .2F * Math.max(0, d));
        // Not run yet: a dim smear the whole way out.
        for (int j = 0; j < ACROSS; j += 2) { float k = j / (ACROSS - 1F) * 2 - 1; streak(light, b, from, full * (.94F + .06F * hash(j + seed)), half * k, r * .009F, shift(across(b, k, j), .5F * d), open ? .09F : .05F, -1); }
        if (!open) return;
        float lit = from + (Math.max(top, .2F) - from) * hang, strength = top > 0 ? 1 : .45F;
        for (int j = 0; j < ACROSS; j++) {
            float k = j / (ACROSS - 1F) * 2 - 1, u = hash(j * 3.7F + seed), q = hash(j * 8.9F + seed), beat = (t * (.22F + .2F * q) + u) % 1;
            streak(light, b, from, lit * (.9F + .1F * u), half * k + r * .004F * sin(t * 1.7F + j), r * (.007F + .011F * q), shift(across(b, k, j), .4F * d), strength * (.32F + .24F * u), b == 2 ? 1 - beat : beat);
        }
        if (top > 0 && hang > .96F) {
            // Ahead ends in a front, its arcs bunched; Behind in ripples, spread out.
            float curve = r * .15F;
            if (b == 1) for (int i = 0; i < 4; i++) {
                float tip = lit - i * .013F * r / c.rx, spread = .55F - i * .05F;
                for (int q = 0; q < 8; q++) arc(light, x(b, tip, 0) - curve, cy, curve, r * .007F, -spread + spread * q / 4, -spread + spread * (q + 1) / 4, i > 0 ? TEAL : MINT, .7F - .15F * i, i > 0 ? TEAL : MINT, .7F - .15F * i);
            }
            if (b == 2) for (int i = 0; i < 3; i++) {
                float f = (i + (t * .5F) % 1) / 3, radius = r * (.03F + .16F * f), alpha = .55F * sin((float) Math.PI * f);
                for (int q = 0; q < 10; q++) arc(light, x(b, lit, 0) + r * .03F, cy, radius, r * .009F, (float) Math.PI - .7F + .14F * q, (float) Math.PI - .7F + .14F * (q + 1), RED, alpha, RED, alpha);
            }
        }
        if (b == 3) for (int k = 0; k < 6; k++) {
            float at = ring(k) + .055F, wide = .17F * .9F / (.4F + at);
            if (at < lit) bow(light, cx, cy, at * c.ry, r * .012F, bearing - wide, bearing + wide, .42F + .12F * sin(t * 2 - k));
        }
        float f = front();
        if (f >= 0 && top > 0) {
            float at = from + (top - from) * f, o = swing(b, at);
            light.blob(x(b, at, o), y(b, at, o), r * .16F, r * .16F, rgb(TEAL), .5F);
            light.blob(x(b, at, o), y(b, at, o), r * .075F, r * .075F, rgb(HOT), .95F);
            streak(light, b, at, at + .22F, 0, half * .7F, RED, .35F, -1);
        }
    }

    // ---- The runner

    private int count() { return level >= 30 ? 9 : level >= 20 ? 7 : level >= 10 ? 5 : 3; }
    private float tall() { return r * .15F; }

    private void rings(Light light) {
        int n = count();
        float ca = (float) Math.cos(a), sa = sin(a);
        for (int i = 0; i < n; i++) {
            float u = (i + (t * .55F) % 1) / n, q = r * .155F * u;
            dring(light, cx - ca * q * .62F * v, cy - sa * q * .62F * v, q, r * .0075F, a, .62F * sin((float) Math.PI * Math.min(1, u * 1.1F)) * (since < HOME ? .25F : 1));
        }
        if (level >= 20) bow(light, cx, cy, r * .128F, r * .01F, level >= 30 ? 0 : a - 1.1F, level >= 30 ? TAU : a + 1.1F, .5F + .12F * sin(t * 2));
        float h = tall();
        light.blob(cx + ca * h * .3F, cy + sa * h * .3F, h * .62F, h * .62F, rgb(TEAL), .5F * v + .12F);
        light.blob(cx - ca * h * .35F, cy - sa * h * .35F, h * .6F, h * .6F, rgb(RED), .35F * v + .08F);
    }

    /** The late images, then the one who left them. */
    private void runner() {
        int n = count();
        float h = tall(), feet = cy + h * .52F, back = since < HOME ? clamp01(since / HOME) * clamp01(since / HOME) : since < HOME + .3F ? 1 : 0, gap = r * .024F * (.35F + .65F * trail), ca = (float) Math.cos(a), sa = sin(a);
        Figures f = new Figures(pose);
        if (back < 1) for (int i = n; i >= 1; i--) {
            float s = i * gap * (1 - back);
            f.draw(cx - ca * s, feet - sa * s * .8F, h, face, step - i * .75F, Math.max(v, trail * .8F), back > .15F ? MINT : mix(ROSE, RED, i / (float) n), (.6F - .42F * i / (n + 1)) * trail);
        }
        f.draw(cx, feet, h, face, step, v, null, 1);
        float home = clamp01((since - HOME) / .4F);
        if (since >= HOME - .1F && home < 1) f.draw(cx, feet, h, face, step, v, HOT, .95F * (1 - home));
        f.finish();
    }

    private void burst(Light light) {
        float out = (since - HOME) / .5F;
        if (out < 0 || out >= 1) return;
        light.blob(cx, cy, r * (.2F + .3F * out), r * (.2F + .3F * out), rgb(HOT), .8F * (1 - out) * (1 - out));
        for (int i = 0; i < 4; i++) bow(light, cx, cy, r * 1.15F * easeOut(out) * (1 - i * .1F), r * .014F * (1 - out) + .4F, 0, TAU, (.75F - .17F * i) * (1 - out));
    }

    // ---- Stars

    private boolean arrived(String node) {
        for (CompassTree.Ripple one : CompassTree.RIPPLES) if (one.node().equals(node) && now - one.at() < OUT + BACK) return false;
        return true;
    }
    private float glow(Place p) {
        float f = front(), top = top(p.node().branch());
        return f >= 0 ? CompassTree.bell(.09F + (top - .09F) * f - p.radius(), .06F) : 0;
    }
    private static float[] colour(int branch) { return branch == 1 ? TEAL : branch == 2 ? RED : HOT; }

    private void under(Light light, Place p, Function<SkillCatalog.Node, State> state, boolean picked) {
        SkillCatalog.Node n = p.node();
        State is = state.apply(n);
        boolean has = is == State.LEARNED && arrived(n.id()), ready = is == State.READY;
        float s = c.unit() * .72F * size(n), pulse = .55F + .45F * sin(t * 3 + p.radius() * 15), k = has ? 1 : ready ? .35F + .35F * pulse : .16F, bearing = CompassTree.BEARING[n.branch()];
        float dx = (float) Math.cos(a), dy = sin(a);
        if (n.evolution()) for (Place o : c.places()) if (o.node().id().equals(n.rival()) && o.index() > p.index() && is != State.LOCKED) {
            // An evolution's pair goes round one orbit.
            float mx = (p.x() + o.x()) / 2, my = (p.y() + o.y()) / 2, half = (float) Math.hypot(o.x() - p.x(), o.y() - p.y()) / 2, ang = (float) Math.atan2(o.y() - p.y(), o.x() - p.x()), flat = Math.min(half * .42F, s * 1.7F);
            for (int i = 0; i < 24; i++) {
                float a0 = i / 24F * TAU, a1 = (i + 1) / 24F * TAU;
                orbit(light, mx, my, half, flat, ang, a0, a1, s * .22F, .55F);
            }
        }
        if (n.active() && !n.signature()) for (float q : new float[]{1.75F, 2.7F}) dring(light, p.x() - (float) Math.cos(bearing) * s * q * .3F, p.y() - sin(bearing) * s * q * .3F, s * q, s * .22F, bearing, k * (q < 2 ? .9F : .6F));
        if (n.signature()) bow(light, p.x(), p.y() + s * .4F, s * 1.7F, s * .4F, -(float) Math.PI * .92F, -(float) Math.PI * .08F, k);
        if (n.capstone()) bow(light, p.x(), p.y(), s * 1.95F, s * .42F, 0, TAU, k);
        if (picked) light.blob(p.x(), p.y(), s * 4.2F, s * 4.2F, rgb(HOT), .5F);
        if (has) {
            float lit = glow(p), off = s * (.35F + .5F * v);
            light.blob(p.x(), p.y(), s * (3.6F + 3 * lit), s * (3.6F + 3 * lit), rgb(mix(colour(n.branch()), HOT, .3F + lit)), .6F + .4F * lit);
            light.blob(p.x() - dx * off, p.y() - dy * off, s * 1.9F, s * 1.9F, rgb(RED), .85F);
            light.blob(p.x() + dx * off, p.y() + dy * off, s * 1.9F, s * 1.9F, rgb(TEAL), .95F);
        } else if (ready) light.blob(p.x(), p.y(), s * 2.8F, s * 2.8F, rgb(colour(n.branch())), .45F * pulse);
    }
    private static void orbit(Light light, float mx, float my, float half, float flat, float ang, float a0, float a1, float w, float alpha) {
        float ca = (float) Math.cos(ang), sa = sin(ang), u0 = (float) Math.cos(a0) * half, v0 = sin(a0) * flat, u1 = (float) Math.cos(a1) * half, v1 = sin(a1) * flat;
        float x0 = mx + u0 * ca - v0 * sa, y0 = my + u0 * sa + v0 * ca, x1 = mx + u1 * ca - v1 * sa, y1 = my + u1 * sa + v1 * ca, len = Math.max(.01F, (float) Math.hypot(x1 - x0, y1 - y0)), nx = -(y1 - y0) / len * w, ny = (x1 - x0) / len * w;
        float[] c0 = u0 < 0 ? mix(HOT, TEAL, -u0 / half) : mix(HOT, RED, u0 / half), c1 = u1 < 0 ? mix(HOT, TEAL, -u1 / half) : mix(HOT, RED, u1 / half);
        light.quad(x0 + nx, y0 + ny, c0, 0, x0, y0, c0, alpha, x1, y1, c1, alpha, x1 + nx, y1 + ny, c1, 0);
        light.quad(x0, y0, c0, alpha, x0 - nx, y0 - ny, c0, 0, x1 - nx, y1 - ny, c1, 0, x1, y1, c1, alpha);
    }

    private void star(Light solid, Place p, Function<SkillCatalog.Node, State> state) {
        SkillCatalog.Node n = p.node();
        State is = state.apply(n);
        float s = c.unit() * .72F * size(n), pulse = .55F + .45F * sin(t * 3 + p.radius() * 15);
        if (is == State.LEARNED && arrived(n.id())) solid.disc(p.x(), p.y(), s * .74F, 0xFFD6EE, 1);
        else if (is == State.READY || is == State.LEARNED) solid.disc(p.x(), p.y(), s * .72F, rgb(mix(colour(n.branch()), HOT, .35F)), .5F + .4F * pulse);
        else solid.disc(p.x(), p.y(), s * .62F, is == State.WAITING ? 0x6A6478 : 0x464152, .95F);
    }

    /** Learning is a run: out to the node, then the late images come home to it. */
    private void runs() {
        Figures f = new Figures(pose);
        Light light = new Light(pose);
        for (CompassTree.Ripple one : CompassTree.RIPPLES) for (Place p : c.places()) {
            if (!p.node().id().equals(one.node())) continue;
            float e = now - one.at(), h = r * .075F, from = r * .16F, ang = (float) Math.atan2(p.y() - cy, p.x() - cx), len = (float) Math.hypot(p.x() - cx, p.y() - cy) - from, ux = (float) Math.cos(ang), uy = sin(ang);
            if (e > OUT + BACK + .6F || len <= 0) continue;
            int way = ux < -.2F ? -1 : 1, m = Math.max(2, Math.round(len / (r * .075F)));
            float s = len * clamp01(e / OUT), home = clamp01((e - OUT) / BACK) * clamp01((e - OUT) / BACK) * len;
            for (int k = 0; k < m; k++) {
                float at = Math.max(len * k / m, home);
                if (at < s - .5F && home < len) f.draw(cx + ux * (from + at), cy + uy * (from + at) + h * .5F, h, way, at * .35F, 1, home > len * k / m ? MINT : mix(ROSE, RED, 1 - k / (float) m), .25F + .4F * k / m);
            }
            if (e < OUT) {
                f.draw(cx + ux * (from + s), cy + uy * (from + s) + h * .5F, h, way, s * .35F, 1, null, 1);
                light.blob(cx + ux * (from + s + h * .4F), cy + uy * (from + s), h, h, rgb(TEAL), .6F);
            } else if (home < len) light.blob(cx + ux * (from + home), cy + uy * (from + home), h * 1.1F, h * 1.1F, rgb(HOT), .8F);
            float pop = (e - OUT - BACK) / .6F;
            if (pop > 0 && pop < 1) {
                light.blob(p.x(), p.y(), r * .1F, r * .1F, rgb(HOT), .9F * (1 - pop));
                dring(light, p.x(), p.y(), r * (.02F + .1F * easeOut(pop)), r * .014F * (1 - pop) + .4F, ang, .9F * (1 - pop));
            }
        }
        f.finish();
        light.finish(true);
    }

    /** The player seen from the side, in their own skin: head, chest, arm and legs, leaning and striding by how fast. */
    private static final class Figures {
        private final BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        private final Matrix4f pose;
        Figures(Matrix4f pose) { this.pose = pose; }

        /** {@code h} tall with their feet at (x, y). A late image wears one colour over its own. */
        void draw(float x, float y, float h, int face, float phase, float fast, float[] tint, float alpha) {
            if (alpha <= .01F) return;
            float swing = (.12F + .95F * fast) * sin(phase), lean = .34F * fast;
            part(x, y, h, face, lean, 0, .375F, .125F, .375F, swing + .07F * fast, 0, 20, 4, 12, tint, alpha, .72F);
            part(x, y, h, face, lean, 0, .375F, .125F, .375F, -swing, 0, 20, 4, 12, tint, alpha, 1);
            part(x, y, h, face, lean, 0, .75F, .125F, .375F, 0, 16, 20, 4, 12, tint, alpha, 1);
            part(x, y, h, face, lean, 0, .74F, .11F, .36F, .25F * fast + swing * .7F, 40, 20, 4, 12, tint, alpha, .9F);
            part(x, y, h, face, lean, .01F, 1, .25F, .25F, -lean * .6F, 0, 8, 8, 8, tint, alpha, 1);
        }
        /** A part hung from {@code top} (heights in body heights), turned about its top. */
        private void part(float x, float y, float h, int face, float lean, float ahead, float top, float w, float l, float turn, int u, int v, int uw, int vh, float[] tint, float alpha, float light) {
            float cl = (float) Math.cos(lean), sl = sin(lean), ct = (float) Math.cos(turn), st = sin(turn);
            float[][] at = new float[4][];
            for (int i = 0; i < 4; i++) {
                float px = (i == 1 || i == 2 ? .5F : -.5F) * w, py = i < 2 ? 0 : l, qx = px * ct - py * st + ahead, qy = -top + px * st + py * ct;
                at[i] = new float[]{x + face * (qx * cl - qy * sl) * h, y + (qx * sl + qy * cl) * h};
            }
            float[] c = tint == null ? new float[]{255 * light, 255 * light, 255 * light} : mix(tint, new float[]{255, 255, 255}, .12F);
            float[] us = {u, u + uw, u + uw, u}, vs = {v, v, v + vh, v + vh};
            for (int i = 0; i < 4; i++) out.addVertex(pose, at[i][0], at[i][1], 0).setUv(us[i] / 64, vs[i] / 64).setColor(c[0] / 255, c[1] / 255, c[2] / 255, alpha);
        }
        void finish() {
            MeshData mesh = out.build();
            var player = Minecraft.getInstance().player;
            if (mesh == null || player == null) { if (mesh != null) mesh.close(); return; }
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, player.getSkin().texture());
            RenderSystem.setShaderColor(1, 1, 1, 1);
            BufferUploader.drawWithShader(mesh);
            RenderSystem.enableCull();
        }
    }
}
