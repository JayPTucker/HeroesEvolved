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
import java.util.Comparator;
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
 * Shapeshifting's skill tree, drawn as {@code tools/effect-sketches/shapeshifting-rework-tree.html} settled it: a clearing in the leaves
 * with a trail trodden out of it for each branch, and an animal's print for every skill. Its idea is the power's own: press yourself, in
 * the middle, and you change shape. It goes out from you in clay, and every print you've left turns into some other animal's.
 */
final class ShapeCompass {
    private static final int WHITE = 0xFFFFFF, CLAY = 0xD98F73, HORN = 0xE7D9A0, SEAM = 0x5A2F2A, NIGHT = 0x0B0B08, EARTH = 0x3A2D1E, TRODDEN = 0x5C4830, SHADE = 0x8C7850;
    private static final int[] LEAVES = {0x463A1A, 0x2C341C, 0x58361A, 0x242816};
    /** How much of the tree a change gets through in a second. */
    private static final float SPEED = 1;
    /** Whose they are, in the order they turn: a bear's, a person's, a bird's, a hare's; and the two halves of a hoof. */
    private static final int BEAR = 0, FOOT = 1, BIRD = 2, HARE = 3, HALF = 4;
    /** Each print one unit big with its toes towards +x: rounds and flat pieces, each its middle and then its edge. The last is the claws. */
    private static final float[][][][] PRINTS = new float[6][][][], CLAWS = new float[4][][][];
    static {
        List<float[][]> to = new ArrayList<>();
        round(to, -.32F, 0, .5F, .62F, 0);
        for (int i = 0; i < 4; i++) { float a = (i - 1.5F) * .5F; round(to, cos(a) * .72F - .08F, sin(a) * .72F, .25F, .19F, a); }
        PRINTS[BEAR] = done(to);
        for (int i = 0; i < 4; i++) {
            float a = (i - 1.5F) * .46F, x = cos(a) * 1.02F, y = sin(a) * 1.02F, w = .085F;
            flat(to, x - sin(a) * w, y + cos(a) * w, x + cos(a) * .42F, y + sin(a) * .42F, x + sin(a) * w, y - cos(a) * w);
        }
        CLAWS[BEAR] = done(to);
        flat(to, -.66F, .3F, .2F, .37F, .3F, 0, .1F, -.2F, -.6F, -.14F);
        round(to, -.66F, .02F, .32F, .29F, 0); round(to, .16F, -.02F, .42F, .4F, .1F);
        for (int i = 0; i < 5; i++) round(to, .78F - .07F * i - .02F * i * i, -.32F + .19F * i, .17F - .018F * i, .13F - .012F * i, 0);
        PRINTS[FOOT] = done(to);
        for (float[] toe : new float[][] {{0, 1.15F}, {.62F, .95F}, {-.62F, .95F}, {(float) Math.PI, .7F}}) {
            float c = cos(toe[0]), q = sin(toe[0]), w = .14F, l = toe[1], x = -.28F;
            flat(to, x - q * w, c * w, x + c * l - q * w * .75F, q * l + c * w * .75F, x + c * (l + .24F), q * (l + .24F), x + c * l + q * w * .75F, q * l - c * w * .75F, x + q * w, -c * w);
        }
        PRINTS[BIRD] = done(to);
        for (int q = -1; q <= 1; q += 2) { round(to, .35F, q * .4F, .6F, .24F, q * .1F); round(to, -.68F, q * .17F, .24F, .15F, 0); }
        PRINTS[HARE] = done(to);
        // A heel that's dug in, behind the other three.
        for (int who = FOOT; who <= HARE; who++) {
            float x = who == HARE ? -1.15F : who == BIRD ? -1.35F : -1.2F;
            for (int q = -1; q <= 1; q += 2) flat(to, x, q * .42F, x - .2F, q * .2F, x - .21F, 0, x - .08F, 0, x - .08F, q * .2F);
            CLAWS[who] = done(to);
        }
        for (int q = -1; q <= 1; q += 2) {
            flat(to, -.9F, q * .12F, -.82F, q * .45F, -.5F, q * .7F, .05F, q * .7F, .5F, q * .6F, .84F, q * .4F, 1, q * .14F, .5F, q * .17F, .1F, q * .18F, -.4F, q * .16F);
            PRINTS[q < 0 ? HALF : HALF + 1] = done(to);
        }
    }
    private static void round(List<float[][]> to, float x, float y, float a, float b, float turn) {
        int n = Math.max(8, (int) (22 * Math.max(a, b)));
        float[][] out = new float[n + 1][];
        out[0] = new float[] {x, y};
        for (int i = 0; i < n; i++) { float g = i / (float) n * TAU, u = cos(g) * a, v = sin(g) * b; out[i + 1] = new float[] {x + u * cos(turn) - v * sin(turn), y + u * sin(turn) + v * cos(turn)}; }
        to.add(out);
    }
    private static void flat(List<float[][]> to, float... p) {
        float[][] out = new float[p.length / 2 + 1][];
        out[0] = new float[2];
        for (int i = 0; i < p.length / 2; i++) { out[i + 1] = new float[] {p[2 * i], p[2 * i + 1]}; out[0][0] += p[2 * i] * 2 / p.length; out[0][1] += p[2 * i + 1] * 2 / p.length; }
        to.add(out);
    }
    private static float[][][] done(List<float[][]> from) { float[][][] out = from.toArray(float[][][]::new); from.clear(); return out; }

    /** Something lying on the ground: where, how big, which way, and its colour. */
    private record Bit(float x, float y, float s, float turn, int rgb, float alpha, boolean leaf) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Bit> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static int shape;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private ShapeCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        ShapeCompass p = new ShapeCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (int b = 0; b < 3; b++) p.trail(b);
        for (Place at : c.places()) p.spur(at);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.wave();
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Change shape: every print turns into the next animal's. */
    static void change() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The clearing: earth in the middle, leaves round it, and the wood beyond

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        for (int i = 0; i < 240; i++) {
            float x = c.left + hash(i + .1F) * c.width, y = c.top + hash(i + 700.2F) * c.height, q = (float) Math.hypot(x - c.cx, y - c.cy) / c.r;
            GROUND.add(new Bit(x, y, (1 + 2.4F * hash(i * 3.1F)) * z, hash(i * 5.3F) * 3, mix(EARTH, hash(i * 7.7F) > .5F ? TRODDEN : NIGHT, .6F), .5F * (1 - smooth(.7F, 1.3F, q)), false));
        }
        for (int i = 0; i < 1100; i++) {
            float a = hash(i * 1.9F + 3) * TAU, r = c.r * (.4F + 1.6F * (float) Math.sqrt(hash(i * 2.7F + 11))), x = c.cx + cos(a) * r * 1.25F, y = c.cy + sin(a) * r, near = 999;
            for (int b = 0; b < 3; b++) {
                float d = (x - c.cx) * cos(BEARING[b]) + (y - c.cy) * sin(BEARING[b]);
                if (d > 0) near = Math.min(near, Math.abs(-(x - c.cx) * sin(BEARING[b]) + (y - c.cy) * cos(BEARING[b])));
            }
            // Further out it's darker: that's the wood.
            float far = r / c.r, k = smooth(.4F, 1.1F, far) * smooth(c.r * .05F, c.r * .16F, near) * (1 - .55F * smooth(1, 2, far));
            if (k > .05F) GROUND.add(new Bit(x, y, c.r * (.014F + .016F * hash(i * 4.3F)), hash(i * 6.1F) * TAU, mix(LEAVES[i % 4], NIGHT, .3F + .4F * hash(i * 8.9F)), .75F * k, true));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void ground() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        float r = c.r * 1.25F;
        solid.blob(c.cx, c.cy, r * 1.3F, r, mix(EARTH, NIGHT, .12F), .8F);
        for (Bit q : GROUND) {
            if (!inside(q.x - q.s, q.y - q.s) || !inside(q.x + q.s, q.y + q.s)) continue;
            float ca = cos(q.turn) * q.s, sa = sin(q.turn) * q.s;
            solid.color(q.rgb);
            if (!q.leaf) { solid.tri(q.x - ca, q.y - sa, q.alpha, q.x + sa * .7F, q.y - ca * .7F, q.alpha, q.x + ca, q.y + sa, q.alpha); solid.tri(q.x - ca, q.y - sa, q.alpha, q.x + ca, q.y + sa, q.alpha, q.x - sa * .7F, q.y + ca * .7F, q.alpha); continue; }
            for (int side = -1; side <= 1; side += 2) {
                float ox = -sa * .42F * side, oy = ca * .42F * side, x0 = q.x - ca, y0 = q.y - sa, x1 = q.x - ca * .35F + ox, y1 = q.y - sa * .35F + oy, x2 = q.x + ca * .35F + ox, y2 = q.y + sa * .35F + oy, x3 = q.x + ca, y3 = q.y + sa;
                solid.tri(x0, y0, q.alpha, x1, y1, q.alpha, x3, y3, q.alpha); solid.tri(x1, y1, q.alpha, x2, y2, q.alpha, x3, y3, q.alpha);
            }
            line(q.x - ca, q.y - sa, q.x + ca, q.y + sa, .7F, NIGHT, .4F * q.alpha);
        }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }
    private float wander(int b, float r) { return c.r * .007F * sin(r / c.r * 19 + BEARING[b] * 3); }
    private void run(int b, float from, float to, float w, int rgb, float a) {
        int n = 24;
        for (int i = 0; i < n; i++) {
            float r = Mth.lerp(i / (float) n, from, to), q = Mth.lerp((i + 1F) / n, from, to), u = wander(b, r), v = wander(b, q);
            solid.color(rgb);
            float x0 = px(b, r, u - w), y0 = py(b, r, u - w), x1 = px(b, q, v - w), y1 = py(b, q, v - w), x2 = px(b, q, v + w), y2 = py(b, q, v + w), x3 = px(b, r, u + w), y3 = py(b, r, u + w);
            solid.tri(x0, y0, a, x1, y1, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x3, y3, a);
        }
    }
    /** A trail for each branch: trodden as far out as you've been, with whoever-you-are's prints along it. */
    private void trail(int b) {
        float r0 = c.r * .14F, end = r0, w = c.r * .017F, front = FRONT[b];
        for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]));
        run(b, r0, end, w * 1.5F, mix(EARTH, NIGHT, .35F), .75F);
        if (front < r0 + 4) return;
        run(b, r0, front, w * 1.9F, TRODDEN, .35F);
        run(b, r0, front, w * 1.15F, TRODDEN, .75F);
        float step = c.r * .04F;
        int k = 0;
        for (float r = r0 + step * .4F; r < front - step * .3F; r += step, k++) {
            float o = wander(b, r) + (k % 2 == 0 ? -1 : 1) * w * .4F, x = px(b, r, o), y = py(b, r, o), e = since(x, y), t = turning(e);
            print(who(b, e), x, y, c.r * .016F * (1 + .5F * t), BEARING[b], false, 0, t > .02F ? mix(SEAM, CLAY, t) : SEAM, .6F + .4F * t);
        }
    }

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
        // Nobody who hasn't left a print has anything to change.
        if (pressed) { pressed = false; if (!learned.isEmpty()) { shape++; struck = now; } }
    }
    /** Since it got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .06F; }
    private static float turning(float e) { return struck < -50 || e < 0 ? 0 : smooth(0, .16F, e) * (1 - smooth(.4F, 1, e)); }
    private static int now(float e) { return shape - (struck > -50 && e < .22F ? 1 : 0); }
    private static int who(int b, float e) { return Math.floorMod(b + now(e), 4); }

    // ---- Shapes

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
    private void ring(float x, float y, float r, float w, int rgb, float a) {
        int n = Math.max(16, (int) (r * 1.4F));
        solid.color(rgb);
        for (int i = 0; i < n; i++) {
            float p = i / (float) n * TAU, q = (i + 1F) / n * TAU, u = r - w / 2, v = r + w / 2;
            solid.tri(x + cos(p) * u, y + sin(p) * u, a, x + cos(p) * v, y + sin(p) * v, a, x + cos(q) * v, y + sin(q) * v, a);
            solid.tri(x + cos(p) * u, y + sin(p) * u, a, x + cos(q) * v, y + sin(q) * v, a, x + cos(q) * u, y + sin(q) * u, a);
        }
    }
    /** One print, {@code s} big, its toes along {@code turn}; {@code wide} pixels more all round. */
    private void print(int who, float x, float y, float s, float turn, boolean claws, float wide, int rgb, float a) {
        solid.color(rgb);
        pieces(PRINTS[who], x, y, s, turn, wide, 1, a);
        if (claws && who < HALF) pieces(CLAWS[who], x, y, s, turn, wide, 1, a);
    }
    private void pieces(float[][][] of, float x, float y, float s, float turn, float wide, float shrunk, float a) {
        float ca = cos(turn), sa = sin(turn);
        for (float[][] p : of) {
            float mx = p[0][0], my = p[0][1], hx = 0, hy = 0;
            for (int i = 1; i <= p.length; i++) {
                float[] q = p[i == p.length ? 1 : i];
                float dx = q[0] - mx, dy = q[1] - my, l = Math.max(.001F, (float) Math.hypot(dx, dy)), k = shrunk + wide / (s * l), u = (mx + dx * k) * s, v = (my + dy * k) * s, gx = x + u * ca - v * sa, gy = y + u * sa + v * ca;
                if (i > 1) solid.tri(x + (mx * ca - my * sa) * s, y + (mx * sa + my * ca) * s, a, hx, hy, a, gx, gy, a);
                hx = gx; hy = gy;
            }
        }
    }

    /** What ties a node to its trail: a few steps off to one side. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r, d = Math.abs(o), turn = (float) Math.atan2(p.y() - y, p.x() - x);
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(6, (int) (d / 3));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            line(x0, y0, x1, y1, 5 * z, mix(EARTH, NIGHT, .35F), .75F);
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 5 * z, TRODDEN, .75F);
        }
        if (l < .5F) return;
        int m = (int) (d / (c.r * .036F));
        for (int i = 1; i < m; i++) {
            float u = i / (float) m, gx = Mth.lerp(u, x, p.x()), gy = Mth.lerp(u, y, p.y()), side = (i % 2 == 0 ? -1 : 1) * 1.1F * z;
            if (!named(gx, gy)) print(who(b, since(gx, gy)), gx - sin(turn) * side, gy + cos(turn) * side, c.r * .012F, turn, false, 0, SEAM, .75F);
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, claws = n.active() || n.signature();
        int b = n.branch();
        float l = lit(p), s = scale(p), e = since(p.x(), p.y()), x = p.x(), y = p.y(), turn = BEARING[b], hx = x, hy = y;
        int who = n.signature() ? BEAR : who(b, e);
        if (n.evolution()) {
            // The other half is the other choice, so each lies away from it.
            boolean second = -(x - c.cx) * sin(turn) + (y - c.cy) * cos(turn) > 0;
            who = second ? HALF + 1 : HALF;
            float o = (second ? -.42F : .42F) * s;
            hx = x - sin(turn) * o; hy = y + cos(turn) * o;
        }
        if (picked) light.blob(x, y, s * 4, s * 4, CLAY, .4F);
        disc(x, y, s * 1.5F, mix(EARTH, NIGHT, .55F), .92F);
        if (l < .99F) {
            print(who, hx, hy, s * .86F, turn, claws, 1.1F * z, mix(TRODDEN, HORN, far ? 0 : .3F), far ? .7F : 1);
            print(who, hx, hy, s * .86F, turn, claws, 0, mix(EARTH, NIGHT, far ? .72F : .6F), 1);
        }
        if (l > .01F) {
            // It's learned the way you'd wear it: clay first, then horn.
            float t = Math.max(turning(e), 1 - smooth(.3F, 1, l)), q = s * (.6F + .4F * l) * (1 + .22F * turning(e));
            int rgb = mix(HORN, CLAY, t);
            light.blob(x, y, q * 2.7F, q * 2.7F, rgb, .16F + .35F * t);
            if (n.signature()) { disc(x, y, q * 1.35F, mix(SEAM, NIGHT, .35F), 1); ring(x, y, q * 1.35F, 1.6F * z, rgb, .9F); }
            print(who, hx + 1.2F * z, hy + 1.6F * z, q, turn, claws, 1.4F * z, NIGHT, .7F);
            print(who, hx, hy, q, turn, claws, 1.4F * z, SEAM, 1);
            print(who, hx, hy, q, turn, claws, 0, mix(rgb, SHADE, .3F * (1 - t)), 1);
            solid.color(mix(rgb, WHITE, .35F));
            pieces(PRINTS[who], hx - q * .05F, hy - q * .06F, q, turn, 0, .68F, 1);
            if (n.signature()) for (int i = 0; i < 4; i++) {
                float a = turn + (i + .5F) / 4 * TAU, u = x + cos(a) * q * 1.62F, v = y + sin(a) * q * 1.62F;
                disc(u, v, q * .46F, mix(SEAM, NIGHT, .3F), 1); ring(u, v, q * .46F, 1.1F * z, rgb, .85F);
                print(Math.floorMod(i + now(e), 4), u, v, q * .28F, turn, false, 0, rgb, 1);
            }
            if (n.capstone()) for (int i = 0; i < 9; i++) {
                float a = i / 9F * TAU + (calm ? 0 : now * .12F % TAU), u = x + cos(a) * q * 1.7F, v = y + sin(a) * q * 1.7F;
                print(who(b, e), u, v, q * .27F, a + TAU / 4, false, 0, rgb, .95F);
            }
            // The bits that go round it while it changes.
            if (t > .02F) for (int i = 0; i < 7; i++) {
                float a = i / 7F * TAU + s + 2 * Math.clamp(e, 0, 1), d = q * (1.2F + .5F * (1 - t));
                box(x + cos(a) * d, y + sin(a) * d, q * .2F * t, q * .26F * t, a, i % 3 != 0 ? CLAY : HORN, t);
            }
        }
        // You could have this one now: a ring goes round it, and another comes off that.
        if (ready) {
            float u = calm ? .4F : (now * .5F + x * .01F) % 1;
            ring(x, y, s * 1.55F, 1.5F * z, CLAY, .95F);
            ring(x, y, s * (1.55F + .75F * u), 1.1F * z, HORN, .85F * (1 - u));
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 2; i++) { float u = (t - i * .1F) / .6F; if (u > 0 && u < 1) ring(x, y, s * (1 + 2.6F * u), 1.3F * z, i == 0 ? CLAY : HORN, (calm ? .4F : .85F) * (1 - u)); }
        }
    }

    // ---- The middle: you from above, and what you're wearing. One part, two from Level 10, three at 20

    private void wave() {
        float e = now - struck;
        if (e > 1.5F) return;
        for (int i = 0; i < 2; i++) {
            float r = c.r * .1F + (e - i * .07F) * c.r * SPEED;
            if (r < c.r * .12F) continue;
            float px = c.cx + r, py = c.cy;
            for (int k = 1; k <= 60; k++) {
                float a = k / 60F * TAU, x = c.cx + cos(a) * r, y = c.cy + sin(a) * r;
                // The page has an edge.
                if (inside(px, py) && inside(x, y)) line(px, py, x, y, (3 - i * 1.4F) * z, i == 0 ? CLAY : HORN, (calm ? .35F : .75F) * (1 - e / 1.5F) * (1 - i * .4F));
                px = x; py = y;
            }
        }
    }
    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }

    /** How the middle is turned, and how far on in changing. */
    private float lean, change, unit;
    private int skin(int rgb) { return mix(rgb, CLAY, change * .8F); }
    private void middle(int level) {
        float r = unit = c.r * .108F, e = now - struck;
        change = turning(e); lean = calm ? 0 : .05F * sin(now * .7F);
        int k = Math.floorMod(now(e), 3), n = level >= 20 ? 3 : level >= 10 ? 2 : 1;
        disc(c.cx, c.cy, r * 1.12F, TRODDEN, 1); disc(c.cx, c.cy, r * .98F, mix(TRODDEN, HORN, .22F), 1);
        light.blob(c.cx, c.cy, r * 2, r * 2, mix(HORN, CLAY, change), .2F + .3F * change);
        for (int q = -1; q <= 1; q += 2) part(q * .17F, .24F, .2F, .36F, 0, 0x181A22);
        part(-.46F, -.22F, .18F, .6F, -.15F, 0xAA7A5E);
        // The arm: an iron one, a bear's, or something with suckers on.
        if (k == 0) { part(.52F, -.3F, .32F, .62F, .12F, skin(0xCEC8BE)); part(.56F, -.68F, .46F, .36F, .12F, skin(0xBCB6AC)); part(.45F, -.24F, .07F, .2F, .12F, skin(0x5C803E)); }
        if (k == 1) {
            part(.5F, -.28F, .28F, .62F, .12F, skin(0x66422A)); part(.53F, -.62F, .38F, .28F, .12F, skin(0x744C32));
            for (int i = 0; i < 4; i++) { float x = .4F + i * .095F; tri(skin(HORN), x - .035F, -.74F, x + .035F, -.74F, x + .03F, -.98F); }
        }
        if (k == 2) {
            float x = .46F, y = -.05F, a = -1.45F;
            for (int i = 0; i < 12; i++) { a += .055F * i * .55F + (calm ? 0 : .03F * sin(now * 2 + i * .6F)); x += cos(a) * .115F; y += sin(a) * .115F; part(x, y, .15F, .25F - .016F * i, a, skin(i % 2 == 0 ? 0x58728C : 0x4A627A)); }
        }
        part(0, 0, .82F, .32F, 0, 0x1E2230);
        // A hide: a shell, spines, or slime.
        if (n >= 3) {
            if (k == 0) { shell(.44F, 0x968054); shell(.37F, 0x4A7442); for (int i = 0; i < 6; i++) { float a = i / 6F * TAU; seam(cos(a) * .15F, .12F + sin(a) * .14F, cos(a) * .36F, .12F + sin(a) * .34F); } }
            if (k == 1) for (int i = 0; i < 18; i++) {
                float x = -.4F + .8F * hash(i * 3.1F), y = -.12F + .34F * hash(i * 4.7F), a = (float) Math.atan2(y - .02F, x);
                tri(skin(i % 2 == 0 ? 0xD6A03E : HORN), x - .035F * sin(a), y + .035F * cos(a), x + .035F * sin(a), y - .035F * cos(a), x + .24F * cos(a), y + .24F * sin(a));
            }
            if (k == 2) { alpha = .5F; part(0, .09F, 1, .74F, 0, skin(0x78D66E)); alpha = 1; }
        }
        // A head: a goat's, a bat's ears, or a wolf's.
        if (n < 2) part(0, -.02F, .38F, .38F, 0, 0x4A3022);
        else if (k == 0) {
            part(0, -.06F, .32F, .42F, 0, skin(0xDED8CC)); part(0, -.32F, .2F, .16F, 0, skin(0xE8E2D6));
            for (int q = -1; q <= 1; q += 2) {
                float x = q * .1F, y = -.02F, a = TAU / 4 - q * .35F;
                for (int i = 0; i < 6; i++) { x += cos(a) * .085F; y += sin(a) * .085F; a -= q * .16F; part(x, y, .11F, .105F - .012F * i, a, skin(mix(HORN, SHADE, .12F * (i % 2)))); }
            }
        } else if (k == 1) {
            part(0, -.02F, .38F, .38F, 0, 0x4A3022);
            for (int q = -1; q <= 1; q += 2) { part(q * .22F, .02F, .2F, .34F, q * .5F, skin(0x5C483C)); part(q * .22F, .03F, .09F, .22F, q * .5F, skin(0xCE8C88)); }
        } else {
            part(0, -.06F, .36F, .4F, 0, skin(0xB0ACA6)); part(0, -.36F, .2F, .28F, 0, skin(0xC0BCB6)); part(0, -.49F, .08F, .05F, 0, NIGHT);
            for (int q = -1; q <= 1; q += 2) part(q * .14F, .08F, .1F, .1F, 0, skin(0x787470));
        }
        if (change > .01F) for (int i = 0; i < 16; i++) {
            float a = i / 16F * TAU + .3F, q = .55F + 1.1F * Math.clamp(e, 0, 1) + .15F * hash(i * 2.3F);
            part(cos(a) * q, sin(a) * q, .13F * change, .1F * change, a + e * 2, i % 3 != 0 ? CLAY : HORN);
        }
    }
    private float alpha = 1;
    private float atX(float x, float y) { return c.cx + (x * cos(lean) - y * sin(lean)) * unit; }
    private float atY(float x, float y) { return c.cy + (x * sin(lean) + y * cos(lean)) * unit; }
    /** One box of you, in lengths of the middle's own size, with a dark edge. */
    private void part(float x, float y, float w, float h, float turn, int rgb) {
        float gx = atX(x, y), gy = atY(x, y), u = w * unit / 2, v = h * unit / 2;
        box(gx, gy, u + .8F * z, v + .8F * z, turn + lean, NIGHT, .55F * alpha);
        box(gx, gy, u, v, turn + lean, rgb, alpha);
    }
    private void tri(int rgb, float x0, float y0, float x1, float y1, float x2, float y2) { solid.color(rgb); solid.tri(atX(x0, y0), atY(x0, y0), 1, atX(x1, y1), atY(x1, y1), 1, atX(x2, y2), atY(x2, y2), 1); }
    private void shell(float r, int rgb) { disc(atX(0, .12F), atY(0, .12F), r * unit, skin(rgb), 1); }
    private void seam(float x0, float y0, float x1, float y1) { line(atX(x0, y0), atY(x0, y0), atX(x1, y1), atY(x1, y1), .8F * z, NIGHT, .5F); }
    private void box(float x, float y, float w, float h, float turn, int rgb, float a) {
        float ca = cos(turn), sa = sin(turn), x0 = x - w * ca + h * sa, y0 = y - w * sa - h * ca, x1 = x - w * ca - h * sa, y1 = y - w * sa + h * ca, x2 = x + w * ca - h * sa, y2 = y + w * sa + h * ca, x3 = x + w * ca + h * sa, y3 = y + w * sa - h * ca;
        solid.color(rgb);
        solid.tri(x0, y0, a, x1, y1, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x3, y3, a);
    }
}
