package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.speed.WakeGeometry;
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
 * Superspeed's skill tree, drawn as {@code tools/effect-sketches/superspeed-rework-tree.html} settled it: a field at dusk, from above,
 * with three lanes worn into it and something leaning into the wind for every skill. Its idea is the power's own: press yourself, in the
 * middle, and you run all three, and whatever you've learned falls in behind you. Then you stop, and it goes on past you, and walks home.
 */
final class SpeedCompass {
    private static final int WHITE = 0xFFFFFF, GOLD = 0xFACE52, AIR = 0xD6E0E6, SKID = 0xE2683E, NIGHT = 0x0B0B08, GRASS = 0x2A361A, WORN = 0x5C5434, IDLE = 0x807E68, DARK = 0x14160D;
    /** Seconds the run takes, and seconds after it for what went past you to find its way home. */
    private static final float RUN = 3.4F, BACK = 1.5F;

    /** A blade of grass, lying over the way somebody went; and where the run goes, point by point, with how far along each one is. */
    private record Blade(float x0, float y0, float x1, float y1, float w, int rgb, float a) {}
    private record Met(float at, float lag, float side) {}
    private record At(float x, float y, float way, float k) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Blade> FIELD = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final Map<String, Met> MET = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static float[][] path = new float[0][];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private SpeedCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        SpeedCompass p = new SpeedCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.field();
        for (int b = 0; b < 3; b++) p.lane(b);
        for (Place at : c.places()) p.spur(at);
        p.wake();
        for (Place at : c.places()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Run: whatever you've learned falls in behind you. */
    static void run() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The field

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private float end(int b) {
        float end = c.r * .13F;
        for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]));
        return end;
    }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        FIELD.clear(); GLOW.clear(); struck = -99;
        for (int i = 0; i < 900; i++) {
            float x = c.left + hash(i + .1F) * c.width, y = c.top + hash(i + 700.2F) * c.height, dx = x - c.cx, dy = y - c.cy, q = (float) Math.hypot(dx, dy) / c.r;
            float a = .6F * (1 - smooth(.55F, 1.4F, q)) * (.3F + .7F * hash(i * 5.3F));
            if (a < .03F) continue;
            // It lies over along a lane, the way whoever wore it was going.
            float near = 0, way = -1.35F + .5F * (hash(i * 3.1F) - .5F);
            for (int b = 0; b < 3; b++) {
                float al = dx * cos(BEARING[b]) + dy * sin(BEARING[b]), off = Math.abs(-dx * sin(BEARING[b]) + dy * cos(BEARING[b])), k = al > 0 && al < end(b) * 1.05F ? 1 - smooth(.02F, .13F, off / c.r) : 0;
                if (k > near) { near = k; way = Mth.lerp(k, way, BEARING[b] + .25F * (hash(i * 7.7F) - .5F)); }
            }
            float l = c.r * (.02F + .022F * hash(i * 9.1F)) * (1 + .4F * near);
            FIELD.add(new Blade(x, y, x + cos(way) * l, y + sin(way) * l, .8F + .7F * hash(i * 4.3F), mix(mix(GRASS, WORN, .3F + .5F * hash(i * 2.7F)), 0x8C8A4E, .35F * hash(i * 6.1F)), a));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void field() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        float r = c.r * 1.3F;
        solid.blob(c.cx, c.cy, r * 1.35F, r, mix(GRASS, NIGHT, .3F), 1);
        solid.blob(c.cx, c.cy, r * .7F, r * .55F, mix(GRASS, WORN, .35F), .7F);
        for (int b = 0; b < 3; b++) {
            float to = end(b) + c.r * .05F;
            for (float w : new float[] {.1F, .065F, .035F}) line(c.cx, c.cy, px(b, to, 0), py(b, to, 0), c.r * w, WORN, .17F);
        }
        for (Blade q : FIELD) if (inside(q.x0, q.y0) && inside(q.x1, q.y1)) line(q.x0, q.y0, q.x1, q.y1, q.w * z, q.rgb, q.a);
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }

    /** A lane for each branch. The air moves in it as far out as you've learned, and takes a leaf or two with it. */
    private void lane(int b) {
        float r0 = c.r * .13F, end = end(b) + c.r * .03F, far = FRONT[b];
        for (int q = -1; q <= 1; q += 2) line(px(b, r0, q * c.r * .026F), py(b, r0, q * c.r * .026F), px(b, end, q * c.r * .026F), py(b, end, q * c.r * .026F), 1.2F * z, IDLE, .35F);
        if (far < r0 + 4) return;
        for (int q = -1; q <= 1; q += 2) {
            float hx = 0, hy = 0;
            for (int i = 0; i <= 40; i++) {
                float r = Mth.lerp(i / 40F, r0, far), o = q * c.r * (.026F + (calm ? 0 : .0035F * sin(r / c.r * 26 - now * 6 % TAU + q))), x = px(b, r, o), y = py(b, r, o);
                if (i > 0) { line(hx, hy, x, y, 5 * z, AIR, .2F); line(hx, hy, x, y, 1.9F * z, AIR, .9F); }
                hx = x; hy = y;
            }
        }
        for (int i = 0; i < 9; i++) {
            float u = (hash(i + b * 31.7F) + (calm ? 0 : now * (.16F + .1F * hash(i * 8.3F)))) % 1, r = Mth.lerp(u, r0, far), l = c.r * .045F, o = (hash(i * 12.9F) - .5F) * c.r * .036F;
            line(px(b, r, o), py(b, r, o), px(b, Math.max(r0, r - l), o), py(b, Math.max(r0, r - l), o), 1.4F * z, mix(AIR, NIGHT, .25F), .7F * Math.min(1, 6 * Math.min(u, 1 - u)));
        }
    }
    /** What ties a node to its lane: a footpath off it. */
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
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 1.8F * z, AIR, .85F);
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
        if (pressed) { pressed = false; struck = now; lap(); }
    }

    // ---- The run: down every lane and round between them, and home

    private void lap() {
        List<float[]> through = new ArrayList<>();
        float[] home = {c.cx, c.cy};
        through.add(home); out(through, 1, .5F); out(through, 1, 1); between(through, 1, 0, .85F); out(through, 0, 1); out(through, 0, .5F);
        through.add(home); out(through, 2, .5F); out(through, 2, 1); between(through, 2, 1, .6F); through.add(home);
        List<float[]> all = new ArrayList<>();
        int m = 22, n = through.size();
        float gone = 0;
        for (int i = 0; i < n - 1; i++) for (int j = 0; j < m; j++) {
            float[] a = through.get(Math.max(0, i - 1)), b = through.get(i), d = through.get(i + 1), e = through.get(Math.min(n - 1, i + 2));
            float u = j / (float) m;
            float[] q = {Mth.catmullrom(u, a[0], b[0], d[0], e[0]), Mth.catmullrom(u, a[1], b[1], d[1], e[1]), 0};
            q[0] = Math.clamp(q[0], c.left + 3, c.left + c.width - 3); q[1] = Math.clamp(q[1], c.top + 3, c.top + c.height - 3);
            if (!all.isEmpty()) { float[] h = all.getLast(); gone += (float) Math.hypot(q[0] - h[0], q[1] - h[1]); }
            q[2] = gone;
            all.add(q);
        }
        all.add(new float[] {c.cx, c.cy, gone + (float) Math.hypot(c.cx - all.getLast()[0], c.cy - all.getLast()[1])});
        path = all.toArray(float[][]::new);
        MET.clear();
        // Each falls in where you go by it, the last one nearest to you.
        List<Place> mine = new ArrayList<>(c.places().stream().filter(p -> lit(p) > .5F).toList());
        Map<Place, Float> at = new HashMap<>();
        for (Place p : mine) {
            float best = 1e9F, s = 0;
            for (float[] q : path) { float d = (float) Math.hypot(q[0] - p.x(), q[1] - p.y()); if (d < best) { best = d; s = q[2]; } }
            at.put(p, s);
        }
        mine.sort(Comparator.comparing((Place p) -> -at.get(p)));
        for (int i = 0; i < mine.size(); i++) MET.put(mine.get(i).node().id(), new Met(at.get(mine.get(i)), c.r * (.12F + .045F * i), (i % 2 == 1 ? 1 : -1) * c.r * .028F));
    }
    private void out(List<float[]> to, int b, float k) { float r = end(b) * k; to.add(new float[] {px(b, r, 0), py(b, r, 0)}); }
    private void between(List<float[]> to, int a, int b, float k) {
        float x = (px(a, end(a), 0) + px(b, end(b), 0)) / 2 - c.cx, y = (py(a, end(a), 0) + py(b, end(b), 0)) / 2 - c.cy, l = Math.max(1, (float) Math.hypot(x, y)), r = (end(a) + end(b)) / 2 * k;
        // The two at the sides are opposite each other: round by whichever way there's room.
        if (l < c.r * .2F) { x = 0; y = -1; l = 1; r = Math.min(r, c.cy - c.top - 12); }
        to.add(new float[] {c.cx + x / l * r, c.cy + y / l * r});
    }
    private float e() { return now - struck; }
    private boolean on() { return !calm && path.length > 1 && e() >= 0 && e() < RUN + BACK; }
    private boolean running() { return on() && e() < RUN; }
    private float length() { return path[path.length - 1][2]; }
    /** How much of it they've run. */
    private float gone() { float u = Math.clamp(e() / RUN, 0, 1); return length() * (u < .12F ? u * u / .24F : u - .06F) / .94F; }
    private At along(float d) {
        d = Math.clamp(d, 0, length());
        int a = 0, b = path.length - 1;
        while (b - a > 1) { int m = a + b >> 1; if (path[m][2] <= d) a = m; else b = m; }
        float[] p = path[a], q = path[b];
        float u = q[2] - p[2] < 1e-4F ? 0 : (d - p[2]) / (q[2] - p[2]);
        return new At(Mth.lerp(u, p[0], q[0]), Mth.lerp(u, p[1], q[1]), (float) Math.atan2(q[1] - p[1], q[0] - p[0]), 1);
    }
    /** Where a skill is now: at home, in the wake, or on its way past you and back. */
    private At where(Place p) {
        At home = new At(p.x(), p.y(), BEARING[p.node().branch()], 0);
        Met m = MET.get(p.node().id());
        if (!on() || m == null) return home;
        float d = gone(), late = d - m.at;
        if (late <= 0) return home;
        At w = along(d - Math.min(m.lag, late));
        float k = smooth(0, c.r * .35F, late), x = Mth.lerp(k, p.x(), w.x - sin(w.way) * m.side), y = Mth.lerp(k, p.y(), w.y + cos(w.way) * m.side);
        if (e() < RUN) return new At(x, y, w.way, k);
        float f = e() - RUN, a = along(length()).way + m.side / c.r * 9, far = c.r * .55F * (1 - (float) Math.exp(-5 * f)), h = smooth(.45F, BACK, f);
        return new At(Mth.lerp(h, x + cos(a) * far, p.x()), Mth.lerp(h, y + sin(a) * far, p.y()), h > .5F ? home.way : a, 1 - h);
    }
    /** The wake itself, and the mark you leave when you stop. */
    private void wake() {
        if (!on()) return;
        float d = gone(), a = 1 - smooth(RUN, RUN + .5F, e());
        float[][] strands = {{.055F, 2.4F, .9F, 1.5F}, {-.055F, 2.4F, .9F, 1.5F}, {.02F, 1.2F, .5F, 1.1F}, {-.025F, 1.2F, .5F, 1.1F}};
        for (float[] s : strands) for (int i = 0; i < 30; i++) {
            float u0 = d - c.r * s[3] * i / 30, u1 = d - c.r * s[3] * (i + 1) / 30;
            if (u1 < 0) break;
            At p = along(u0), q = along(u1);
            float o = c.r * s[0] * (.35F + .65F * Math.min(1, i / 6F));
            line(p.x - sin(p.way) * o, p.y + cos(p.way) * o, q.x - sin(q.way) * o, q.y + cos(q.way) * o, s[1] * z, AIR, s[2] * a * (1 - i / 30F));
        }
        if (e() <= RUN) return;
        float g = along(length()).way, l = c.r * .14F * smooth(RUN, RUN + .12F, e()), b = 1 - smooth(RUN + .6F, RUN + BACK, e());
        for (int q = -1; q <= 1; q += 2) {
            float x = c.cx - sin(g) * q * c.r * .028F, y = c.cy + cos(g) * q * c.r * .028F;
            line(x - cos(g) * l * 1.6F, y - sin(g) * l * 1.6F, x + cos(g) * l * .4F, y + sin(g) * l * .4F, c.r * .02F, SKID, b);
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
    /** An arrowhead: {@code u} along the way it's going and {@code v} across it, in lengths of itself. */
    private void stroke(float x, float y, float s, float way, float w, int rgb, float a, float... uv) {
        float ca = cos(way), sa = sin(way);
        for (int i = 0; i + 3 < uv.length; i += 2) line(x + (ca * uv[i] - sa * uv[i + 1]) * s, y + (sa * uv[i] + ca * uv[i + 1]) * s, x + (ca * uv[i + 2] - sa * uv[i + 3]) * s, y + (sa * uv[i + 2] + ca * uv[i + 3]) * s, w * s, rgb, a);
        for (int i = 2; i + 3 < uv.length; i += 2) disc(x + (ca * uv[i] - sa * uv[i + 1]) * s, y + (sa * uv[i] + ca * uv[i + 1]) * s, w * s * .5F, rgb, a);
    }

    // ---- A skill: something on its way. One you press has another right behind it

    private void mark(SkillCatalog.Node n, float x, float y, float s, float way, int half, int rgb, float a, boolean wind) {
        if (n.evolution()) {
            stroke(x, y, s, way, .36F, rgb, a, .85F, half * .16F, -.35F, half * 1.1F);
            stroke(x, y, s, way, .2F, rgb, a * .8F, .1F, half * .16F, -.8F, half * .8F);
            if (wind) tail(x, y, s, way, half * .2F, .6F, rgb, a);
            return;
        }
        stroke(x, y, s, way, .36F, rgb, a, -.35F, -.95F, .75F, 0, -.35F, .95F);
        if (n.active()) stroke(x, y, s, way, .24F, rgb, a * .85F, -1, -.95F, .1F, 0, -1, .95F);
        if (wind) { tail(x, y, s, way, .5F, .5F, rgb, a); tail(x, y, s, way, -.5F, .5F, rgb, a); tail(x, y, s, way, 0, .9F, rgb, a); }
        if (n.signature()) for (int i = 0; i < 6; i++) { float g = i / 6F * TAU + way; stroke(x + cos(g) * s * 1.55F, y + sin(g) * s * 1.55F, s * .26F, g + TAU / 2, .5F, rgb, a, -.5F, -1, .5F, 0, -.5F, 1); }
        if (n.capstone()) for (int i = 0; i < 3; i++) { float g = i / 3F * TAU + (calm ? 0 : now * 1.4F % TAU); arc(x, y, s * 1.65F, s * 1.65F, 0, .13F * s, rgb, a * .9F, g, g + 1.6F); }
    }
    private void tail(float x, float y, float s, float way, float v, float l, int rgb, float a) {
        float wob = calm ? 0 : .12F * sin(now * 9 % TAU + v * 5 + x);
        stroke(x, y, s, way, .13F, rgb, a * .75F, -.75F - .2F * Math.abs(v), v, -.75F - l - wob, v * 1.05F);
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        int b = n.branch();
        // The other half is the other choice, so each lies away from it.
        int half = !n.evolution() ? 0 : -(p.x() - c.cx) * sin(BEARING[b]) + (p.y() - c.cy) * cos(BEARING[b]) > 0 ? 1 : -1;
        float l = lit(p), s = scale(p), x = p.x(), y = p.y(), home = BEARING[b];
        At at = where(p);
        if (picked) light.blob(x, y, s * 4, s * 4, GOLD, .4F);
        disc(x, y, s * 1.45F, DARK, .92F);
        if (l < .99F) mark(n, x, y, s * .72F, home, half, mix(IDLE, WHITE, far ? 0 : .2F), far ? .55F : .95F, false);
        if (l > .01F) {
            // It's learned in your own gold, and then it's part of the air.
            boolean big = n.signature() || n.capstone();
            float t = Math.max(at.k, 1 - smooth(.3F, 1, l)), q = s * (.55F + .35F * l);
            int rgb = on() && e() > RUN && at.k > 0 ? mix(AIR, SKID, at.k) : mix(big ? GOLD : AIR, big ? WHITE : GOLD, t * .8F);
            light.blob(at.x, at.y, q * 2.6F, q * 2.6F, rgb, .2F + .3F * t);
            mark(n, at.x, at.y, q, at.way, half, rgb, 1, true);
        }
        // You could have this one now: it's straining at the line.
        if (ready) {
            for (int k = 0; k < 2; k++) {
                float u = calm ? .4F : (now * .8F + k * .5F + x * .01F) % 1, o = s * (1.2F + .9F * u);
                stroke(x + cos(home) * o, y + sin(home) * o, s * .5F, home, .3F, GOLD, .95F * (1 - u), -.5F, -1, .5F, 0, -.5F, 1);
            }
            ring(x, y, s * 1.3F, 1.4F * z, GOLD, .6F);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 6; i++) { float u = t / .7F, g = home + TAU / 2 + (i - 2.5F) * .3F; if (u > 0 && u < 1) line(x + cos(g) * s * (1 + 2 * u), y + sin(g) * s * (1 + 2 * u), x + cos(g) * s * (1.4F + 3.4F * u), y + sin(g) * s * (1.4F + 3.4F * u), 1.6F * z, i % 2 == 0 ? GOLD : AIR, (calm ? .4F : .85F) * (1 - u)); }
        }
    }

    // ---- The middle: you from above, with a spark at your heels for each one you can drag without noticing

    private float mx, my, turn, unit;
    private void middle(int level) {
        float r = unit = c.r * .105F;
        boolean go = running();
        At at = go ? along(gone()) : new At(c.cx, c.cy, on() && e() < RUN + .8F ? along(length()).way : -TAU / 4, 1);
        disc(c.cx, c.cy, r * 1.05F, mix(GRASS, WORN, .5F), .9F);
        light.blob(c.cx, c.cy, r * 1.9F, r * 1.9F, mix(GRASS, GOLD, .25F), .45F);
        mx = at.x; my = at.y; turn = at.way + TAU / 4 + (go || calm ? 0 : .05F * sin(now * .7F));
        float s = go ? sin(now * 34 % TAU) : 0;
        for (int q = -1; q <= 1; q += 2) { part(q * .17F, .22F + (go ? .3F * q * s : 0), .2F, .42F, 0, 0x181A22); part(q * .5F, -.02F - (go ? .34F * q * s : 0), .18F, .56F, q * .12F, 0xAA7A5E); }
        int k = WakeGeometry.sparks(level);
        for (int i = 0; i < k; i++) {
            float u = (i - (k - 1) / 2F) / 3, x0 = u * .75F, y0 = .62F + .14F * Math.abs(u), st = calm ? 0 : (int) (now * 14) % 997;
            for (int j = 1; j < 4; j++) {
                float x1 = x0 + .16F * (hash(i * 5 + j + st * 3.7F) - .5F), y1 = y0 + (go ? .3F : .13F);
                line(gx(x0, y0), gy(x0, y0), gx(x1, y1), gy(x1, y1), r * .055F, GOLD, 1);
                x0 = x1; y0 = y1;
            }
        }
        part(0, go ? -.12F : 0, .82F, .32F, 0, 0x1E2230);
        part(0, go ? -.3F : -.02F, .38F, .38F, 0, 0x4A3022);
    }
    private float gx(float x, float y) { return mx + (x * cos(turn) - y * sin(turn)) * unit; }
    private float gy(float x, float y) { return my + (x * sin(turn) + y * cos(turn)) * unit; }
    /** One box of you, in lengths of the middle's own size, with a dark edge. */
    private void part(float x, float y, float w, float h, float turned, int rgb) {
        float u = w * unit / 2, v = h * unit / 2;
        box(gx(x, y), gy(x, y), u + .8F * z, v + .8F * z, turned + turn, NIGHT, .55F);
        box(gx(x, y), gy(x, y), u, v, turned + turn, rgb, 1);
    }
    private void box(float x, float y, float w, float h, float turn, int rgb, float a) {
        float ca = cos(turn), sa = sin(turn), x0 = x - w * ca + h * sa, y0 = y - w * sa - h * ca, x1 = x + w * ca + h * sa, y1 = y + w * sa - h * ca, x2 = x + w * ca - h * sa, y2 = y + w * sa + h * ca, x3 = x - w * ca - h * sa, y3 = y - w * sa + h * ca;
        solid.color(rgb);
        solid.tri(x0, y0, a, x3, y3, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x1, y1, a);
    }
}
