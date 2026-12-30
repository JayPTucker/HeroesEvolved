package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.BEARING;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Sonic Resonance's skill tree, drawn as {@code tools/effect-sketches/sonic-resonance-rework-tree.html} settled it: still water at night,
 * from above, with a string stretched over it for each branch. Its idea is the power's own: press yourself, in the middle, and you sing.
 * A ring goes out from you in rose, every skill you've learned answers it with one of its own as it gets there, and wherever two of those
 * cross there's a light.
 */
final class SonicCompass {
    private static final int WHITE = 0xFFFFFF, ROSE = 0xE9899B, BLUE = 0x5F9EC2, BELL = 0xF7ECC9, NIGHT = 0x070B10, WATER = 0x122634, SHEEN = 0x2C5468, IDLE = 0x608090;
    /** How much of the tree a ring crosses in a second, and how many seconds an answer lasts. */
    private static final float SPEED = .62F, LIFE = 2.1F;

    /** A glint on the water: where, how long, how it's bowed, how wide, and what colour. */
    private record Glint(float x, float y, float l, float bow, float w, int rgb, float alpha) {}
    private record Answer(float x, float y, float r, float a) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Glint> SHINE = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private SonicCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        SonicCompass p = new SonicCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.water();
        for (int b = 0; b < 3; b++) p.string(b);
        for (Place at : c.places()) p.spur(at);
        p.answers();
        for (Place at : c.places()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Sing: everything you've learned answers. */
    static void sing() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The water

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        SHINE.clear(); GLOW.clear();
        for (int i = 0; i < 420; i++) {
            float x = c.left + hash(i + .1F) * c.width, y = c.top + hash(i + 700.2F) * c.height, q = (float) Math.hypot(x - c.cx, y - c.cy) / c.r;
            float l = c.r * (.012F + .035F * hash(i * 3.1F)), a = .34F * (1 - smooth(.5F, 1.6F, q)) * hash(i * 5.3F);
            if (a > .02F) SHINE.add(new Glint(x, y, l, l * .22F * (hash(i * 7.7F) - .5F), .7F + hash(i * 9.1F), hash(i * 4.3F) > .85F ? BELL : SHEEN, a));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void water() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        float r = c.r * 1.25F;
        solid.blob(c.cx, c.cy, r * 1.35F, r, WATER, 1);
        solid.blob(c.cx, c.cy, r * .8F, r * .6F, mix(WATER, SHEEN, .5F), .8F);
        for (Glint q : SHINE) {
            // They drift, a very little, as the light on water does.
            float x = q.x + (calm ? 0 : sin(now * .35F + q.y * .13F) * 1.6F);
            if (!inside(x - q.l, q.y - 2) || !inside(x + q.l, q.y + 2)) continue;
            line(x - q.l, q.y, x, q.y + q.bow, q.w * z, q.rgb, q.alpha);
            line(x, q.y + q.bow, x + q.l, q.y, q.w * z, q.rgb, q.alpha);
        }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }

    /** A string for each branch, stretched over the water. It only sounds as far out as you've learned. */
    private void string(int b) {
        float r0 = c.r * .13F, end = r0, far = FRONT[b];
        for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]));
        line(px(b, r0, 0), py(b, r0, 0), px(b, end, 0), py(b, end, 0), 1.4F * z, IDLE, .4F);
        if (far < r0 + 4) return;
        float p = pluck(now - struck - .25F), swing = c.r * (.006F + .022F * p), hum = calm ? .7F : sin(now * (9 + BEARING[b]));
        sounding(b, r0, far, swing, 1.1F * z, BLUE, .4F);
        sounding(b, r0, far, -swing, 1.1F * z, BLUE, .4F);
        sounding(b, r0, far, swing * hum, 5 * z, BLUE, .28F);
        sounding(b, r0, far, swing * hum, 2 * z, mix(mix(BLUE, WHITE, .35F), ROSE, p), 1);
    }
    private void sounding(int b, float from, float to, float swing, float w, int rgb, float a) {
        int n = 48;
        float hx = px(b, from, 0), hy = py(b, from, 0);
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n, r = Mth.lerp(u, from, to), o = swing * sin(u * TAU * 1.5F) * Math.min(1, u * 8), x = px(b, r, o), y = py(b, r, o);
            line(hx, hy, x, y, w, rgb, a);
            hx = x; hy = y;
        }
    }
    /** What ties a node to its string: a thinner one. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(6, (int) (Math.abs(o) / 3));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            line(x0, y0, x1, y1, 1.2F * z, IDLE, .4F);
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 1.9F * z, mix(BLUE, WHITE, .25F), .95F);
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    // ---- What's going on

    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    private float scale(Place p) { return c.unit() * size(p.node()) * .82F; }
    private void step(float dt, Set<String> learned) {
        for (Place p : c.places()) {
            String id = p.node().id();
            boolean has = learned.contains(id), fresh = CompassTree.RIPPLES.stream().anyMatch(r -> r.node().equals(id));
            Float was = GLOW.get(id);
            if (was == null) GLOW.put(id, has && !fresh ? 1F : 0F);
            else GLOW.put(id, Math.clamp(was + dt * (has ? 2 : -1.7F), 0, 1));
        }
        for (int b = 0; b < 3; b++) {
            float want = Math.max(c.r * .12F, c.reach(b, learned) * along(b));
            FRONT[b] = FRONT[b] < 0 ? want : FRONT[b] + (want - FRONT[b]) * Math.min(1, dt * (want > FRONT[b] ? 7 : 5));
        }
        if (pressed) { pressed = false; struck = now; }
    }
    /** Since your ring got to it. */
    private float since(Place p) { return now - struck - (float) Math.hypot(p.x() - c.cx, p.y() - c.cy) / (c.r * SPEED); }
    private static float pluck(float e) { return struck < -50 || e < 0 ? 0 : (float) Math.exp(-2.2F * e); }

    /** The rings that answer you, and a light wherever two of them meet. */
    private void answers() {
        float e0 = now - struck, r0 = e0 * c.r * SPEED;
        if (struck < -50 || e0 > 6) return;
        if (r0 < c.r * 1.35F) {
            float a = 1 - r0 / (c.r * 1.4F);
            ring(c.cx, c.cy, r0, 2.6F * z, ROSE, .9F * a);
            ring(c.cx, c.cy, Math.max(0, r0 - c.r * .03F), 1.2F * z, ROSE, .35F * a);
        }
        List<Answer> all = new ArrayList<>();
        for (Place p : c.places()) {
            float e = since(p);
            if (lit(p) > .5F && e > 0 && e < LIFE) all.add(new Answer(p.x(), p.y(), c.r * (.03F + .17F * e), 1 - e / LIFE));
        }
        for (Answer q : all) { ring(q.x, q.y, q.r, 1.7F * z, BLUE, .8F * q.a); ring(q.x, q.y, q.r * .82F, .9F * z, BLUE, .3F * q.a); }
        for (int i = 0; i < all.size(); i++) for (int j = i + 1; j < all.size(); j++) {
            Answer a = all.get(i), b = all.get(j);
            float dx = b.x - a.x, dy = b.y - a.y, d = (float) Math.hypot(dx, dy);
            if (d < 1 || d > a.r + b.r || d < Math.abs(a.r - b.r)) continue;
            float x = (d * d + a.r * a.r - b.r * b.r) / (2 * d), h = (float) Math.sqrt(Math.max(0, a.r * a.r - x * x)), k = Math.min(a.a, b.a);
            for (int s = -1; s <= 1; s += 2) star(a.x + dx / d * x - s * dy / d * h, a.y + dy / d * x + s * dx / d * h, c.r * .024F * (.5F + k), (calm ? .5F : .95F) * k);
        }
    }

    // ---- Shapes

    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }
    private void line(float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        if (a <= .01F) return;
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F;
        solid.color(rgb);
        solid.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        solid.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    private void disc(float x, float y, float r, int rgb, float a) {
        solid.color(rgb);
        int n = Math.max(12, (int) (r * 1.6F));
        for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + 1F) / n * TAU; solid.tri(x, y, a, x + cos(p) * r, y + sin(p) * r, a, x + cos(q) * r, y + sin(q) * r, a); }
    }
    private void ring(float x, float y, float r, float w, int rgb, float a) { arc(x, y, r, r, 0, w, rgb, a, 0, TAU); }
    /** Part of a ring that needn't be round. The page has an edge, and nothing's drawn past it. */
    private void arc(float x, float y, float rx, float ry, float turn, float w, int rgb, float a, float from, float to) {
        if (a <= .01F || rx < .5F) return;
        int n = Math.max(10, (int) (rx * 1.4F * (to - from) / TAU) + 8);
        float ct = cos(turn), st = sin(turn);
        solid.color(rgb);
        for (int i = 0; i < n; i++) {
            float p = Mth.lerp(i / (float) n, from, to), q = Mth.lerp((i + 1F) / n, from, to);
            float[] v = new float[8];
            boolean in = true;
            for (int k = 0; k < 4; k++) {
                float g = k < 2 ? p : q, o = k % 2 == 0 ? -w / 2 : w / 2, ex = cos(g) * (rx + o), ey = sin(g) * (ry + o);
                v[2 * k] = x + ex * ct - ey * st; v[2 * k + 1] = y + ex * st + ey * ct;
                in &= inside(v[2 * k], v[2 * k + 1]);
            }
            if (!in) continue;
            solid.tri(v[0], v[1], a, v[2], v[3], a, v[6], v[7], a);
            solid.tri(v[0], v[1], a, v[6], v[7], a, v[4], v[5], a);
        }
    }
    private void star(float x, float y, float s, float a) {
        if (!inside(x - s, y - s) || !inside(x + s, y + s)) return;
        light.blob(x, y, s * 2.2F, s * 2.2F, BELL, .5F * a);
        solid.color(BELL);
        for (int i = 0; i < 8; i++) {
            float g = i / 8F * TAU, h = (i + 1) / 8F * TAU, r = i % 2 == 0 ? s : s * .22F, q = i % 2 == 0 ? s * .22F : s;
            solid.tri(x, y, a, x + cos(g) * r, y + sin(g) * r, a, x + cos(h) * q, y + sin(h) * q, a);
        }
    }

    // ---- A skill: a ring on the water with another in it. One you press has a string standing through it

    private void mark(SkillCatalog.Node n, float x, float y, float s, float wob, int rgb, float a, float from, float to) {
        arc(x, y, s, s, 0, .22F * s, rgb, a, from, to);
        arc(x, y, s * (.62F + wob), s * (.62F + wob), 0, .13F * s, rgb, .75F * a, from, to);
        if (!n.active()) {
            solid.color(rgb);
            int m = 14;
            for (int i = 0; i < m; i++) { float p = Mth.lerp(i / (float) m, from, to), q = Mth.lerp((i + 1F) / m, from, to); solid.tri(x, y, a, x + cos(p) * s * .26F, y + sin(p) * s * .26F, a, x + cos(q) * s * .26F, y + sin(q) * s * .26F, a); }
            return;
        }
        for (int side = -1; side <= 1; side += 2) {
            float hx = x, hy = y - s * 1.35F;
            for (int i = 1; i <= 14; i++) {
                float u = i / 14F, gx = x + side * sin(u * TAU / 2) * s * (.24F + wob), gy = y - s * 1.35F + 2.7F * s * u;
                line(hx, hy, gx, gy, .14F * s, rgb, a);
                hx = gx; hy = gy;
            }
        }
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        int b = n.branch();
        float l = lit(p), s = scale(p), x = p.x(), y = p.y(), hit = pluck(since(p)), hx = x, hy = y, from = 0, to = TAU;
        if (n.evolution()) {
            // The other half is the other choice, so each lies away from it.
            float turn = BEARING[b];
            boolean second = -(x - c.cx) * sin(turn) + (y - c.cy) * cos(turn) > 0;
            from = turn + (second ? 0 : TAU / 2); to = from + TAU / 2;
            float o = (second ? -.36F : .36F) * s;
            hx = x - sin(turn) * o; hy = y + cos(turn) * o;
        }
        if (picked) light.blob(x, y, s * 4, s * 4, ROSE, .4F);
        disc(x, y, s * 1.45F, mix(WATER, NIGHT, .55F), .92F);
        if (l < .99F) mark(n, hx, hy, s * .86F, 0, mix(IDLE, WHITE, far ? 0 : .3F), far ? .5F : .95F, from, to);
        if (l > .01F) {
            // It's learned in your own voice, and then it's a note like any other.
            float t = Math.max(hit, 1 - smooth(.3F, 1, l)), q = s * (.6F + .4F * l) * (1 + .16F * hit);
            int rgb = n.signature() || n.capstone() ? mix(BELL, ROSE, t) : mix(mix(BLUE, WHITE, .3F), ROSE, t);
            light.blob(x, y, q * 2.7F, q * 2.7F, rgb, .2F + .35F * t);
            mark(n, hx, hy, q, calm ? 0 : (.03F + .1F * hit) * sin(now * 14 + x), rgb, 1, from, to);
            if (n.signature()) for (int i = 0; i < 4; i++) {
                float a = (i + .5F) / 4 * TAU, u = x + cos(a) * q * 1.62F, v = y + sin(a) * q * 1.62F;
                disc(u, v, q * .4F, mix(WATER, NIGHT, .5F), 1); ring(u, v, q * .38F, 1.1F * z, rgb, .9F); disc(u, v, q * .13F, rgb, 1);
            }
            if (n.capstone()) for (int i = 0; i < 9; i++) {
                float a = i / 9F * TAU + (calm ? 0 : now * .15F % TAU);
                ring(x + cos(a) * q * 1.62F, y + sin(a) * q * 1.62F, q * .2F, .12F * q, rgb, 1);
            }
        }
        // You could have this one now: rings are coming off it.
        if (ready) for (int k = 0; k < 2; k++) {
            float u = calm ? .4F : (now * .5F + k * .5F + x * .01F) % 1;
            ring(x, y, s * (1.25F + .95F * u), 1.6F * z, ROSE, .95F * (1 - u));
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 3; i++) { float u = (t - i * .14F) / .9F; if (u > 0 && u < 1) ring(x, y, s * (1 + 3.4F * u), 1.5F * z, i == 0 ? ROSE : BLUE, (calm ? .4F : .85F) * (1 - u)); }
        }
    }

    // ---- The middle: you from above, with your head back, and a ring at your throat for each note you can leave

    private float lean, unit;
    private void middle(int level) {
        float r = unit = c.r * .108F, sung = pluck(now - struck);
        int notes = level >= 20 ? 4 : level >= 10 ? 3 : 2;
        lean = calm ? 0 : .05F * sin(now * .7F);
        disc(c.cx, c.cy, r * 1.05F, WATER, 1);
        light.blob(c.cx, c.cy, r * 1.9F, r * 1.9F, mix(SHEEN, ROSE, .25F + .5F * sung), .5F + .3F * sung);
        for (int q = -1; q <= 1; q += 2) part(q * .17F, .24F, .2F, .36F, 0, 0x181A22);
        for (int q = -1; q <= 1; q += 2) part(q * .5F, .02F + .06F * sung, .18F, .46F, -q * (.25F + .35F * sung), 0xAA7A5E);
        part(0, 0, .82F, .32F, 0, 0x1E2230);
        for (int i = 0; i < notes; i++) {
            float g = calm ? i * 2 : now * (.8F + .2F * i) % (TAU * 10) + i * 2, x = c.cx + .03F * r * cos(g), y = c.cy - .02F * r + .03F * r * sin(g), k = 1 + .06F * sung;
            arc(x, y, r * (.36F + .13F * i) * k, r * (.32F + .13F * i) * k, g * .3F, r * .05F, i % 2 == 1 ? BLUE : ROSE, .95F, 0, TAU);
        }
        part(0, -.02F, .38F, .38F, 0, 0x4A3022);
        if (sung > .02F) part(0, -.18F, .3F, .12F * sung, 0, 0xC49276);
    }
    /** One box of you, in lengths of the middle's own size, with a dark edge. */
    private void part(float x, float y, float w, float h, float turn, int rgb) {
        float gx = c.cx + (x * cos(lean) - y * sin(lean)) * unit, gy = c.cy + (x * sin(lean) + y * cos(lean)) * unit, u = w * unit / 2, v = h * unit / 2;
        box(gx, gy, u + .8F * z, v + .8F * z, turn + lean, NIGHT, .55F);
        box(gx, gy, u, v, turn + lean, rgb, 1);
    }
    private void box(float x, float y, float w, float h, float turn, int rgb, float a) {
        float ca = cos(turn), sa = sin(turn), x0 = x - w * ca + h * sa, y0 = y - w * sa - h * ca, x1 = x + w * ca + h * sa, y1 = y + w * sa - h * ca, x2 = x + w * ca - h * sa, y2 = y + w * sa + h * ca, x3 = x - w * ca - h * sa, y3 = y - w * sa + h * ca;
        solid.color(rgb);
        solid.tri(x0, y0, a, x3, y3, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x1, y1, a);
    }
}
