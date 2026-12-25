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
 * Electrokinesis's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/electrokinesis-rework-tree.html}):
 * three strikes burnt into a block of dark glass, as real lightning leaves them, round a globe with a ladder of arcs in it,
 * one for every rung the bearer has. What is learned makes a strike live again, as far out as the last thing learned on it.
 * Skills are brass terminals; a pair of evolutions is a knife switch, thrown to the one that was chosen. An arc reaches from
 * the globe to a finger on the glass, and pressing the globe closes the circuit: everything live is struck at once, and the
 * current goes from the end of one strike to the end of the next and home again.
 */
final class ElectroCompass {
    private static final int SHADOW = 0x10172D, INDIGO = 0x3D52B8, BLUE = 0x5588FF, ION = 0x84D5FF, CORE = 0xEAF5FF, BRASS = 0xD6AC60, IRON = 0x5C6476, COLD = 0x464C5C;
    private static final float CLOSE = .3F, OVER = 1;

    /** One straight piece of a figure in the glass. */
    private record Crack(float x0, float y0, float x1, float y1, float w, float a) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Crack> CRACKS = new ArrayList<>();
    /** Each branch's strike as a run of points: x, y and how far out along the branch, a row for each. */
    private static final float[][][] TRUNK = new float[3][][];
    private static final Map<String, float[][]> FEED = new HashMap<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, closed = -10;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z, hot;
    private final int tick;
    private final boolean calm;

    private ElectroCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        tick = calm ? 1 : Mth.floor(now * 12);
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        float e = since();
        hot = (e < CLOSE ? 1 : Math.max(0, 1 - (e - CLOSE) / .7F)) * (calm ? .4F : 1);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) closed = -10;
        ElectroCompass e = new ElectroCompass(c, g.pose().last().pose(), now);
        e.layout();
        e.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        e.glass();
        for (int b = 0; b < 3; b++) e.strike(b);
        e.home();
        if (over == null) e.finger(mouseX, mouseY);
        for (Place p : c.places()) e.knife(p, state, learned);
        for (Place p : c.places()) e.terminal(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        e.globe(level);
        e.solid.finish(false);
        e.light.finish(true);
    }

    static boolean onGlobe(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    static void close() { if (before - closed > OVER || before < closed) closed = before; }
    private float since() { return now < closed ? 99 : now - closed; }

    // ---- The one path a current takes

    /** From one point to another by halving, as a real one wanders: the same seed is always the same path. */
    private float[][] channel(float ax, float ay, float bx, float by, float seed, float wander) {
        float dx = bx - ax, dy = by - ay, l = Math.max(.01F, (float) Math.hypot(dx, dy));
        int n = 1 << Math.clamp(Math.round(Math.log(l / 3) / Math.log(2)), 2, 6), q = 0;
        float[] off = new float[n + 1];
        for (int s = n; s > 1; s >>= 1) { float k = (float) Math.pow(.55, Math.log(n / (double) s) / Math.log(2)); for (int i = s >> 1; i < n; i += s) off[i] = (off[i - (s >> 1)] + off[i + (s >> 1)]) / 2 + (hash(seed * 1.37F + q++ * 3.11F) - .5F) * k; }
        float[][] out = new float[n + 1][];
        for (int i = 0; i <= n; i++) { float o = off[i] * wander * Math.min(l, c.r * .9F), k = i / (float) n; out[i] = new float[] {ax + dx * k - dy / l * o, ay + dy * k + dx / l * o, 0}; }
        return out;
    }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F, ex = dx / l * w * .2F, ey = dy / l * w * .2F;
        x0 -= ex; y0 -= ey; x1 += ex; y1 += ey;
        on.color(rgb);
        on.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        on.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    /** A live channel: indigo while it only waits ({@code heat} 0), the white stroke at 1. It trembles by {@code shake}. */
    private void stroke(float[][] p, float w, float a, float heat, int to, float shake, float seed) {
        if (a <= .01F) return;
        float px = p[0][0], py = p[0][1];
        for (int i = 1; i <= to && i < p.length; i++) {
            boolean end = i == p.length - 1;
            float x = p[i][0] + (end ? 0 : (hash(seed + i * 2.7F + tick * .73F) - .5F) * shake), y = p[i][1] + (end ? 0 : (hash(seed + i * 5.1F + tick * .91F) - .5F) * shake);
            line(light, px, py, x, y, w * (5 + 5 * heat), INDIGO, (.2F + .16F * heat) * a);
            line(light, px, py, x, y, w * (2.2F + heat), mix(BLUE, ION, heat), (.42F + .2F * heat) * a);
            line(light, px, py, x, y, Math.max(.6F, w * .95F), mix(ION, CORE, .4F + .6F * heat), (.45F + .55F * heat) * a);
            px = x; py = y;
        }
    }
    private void gleam(float x, float y, float r, float a, int rgb) { if (a > .01F) light.blob(x, y, r, r, rgb, a); }

    // ---- The block of glass, with the three figures burnt into it

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        CRACKS.clear(); FEED.clear(); GLOW.clear();
        for (int b = 0; b < 3; b++) {
            int branch = b;
            float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), at = c.r * .115F;
            List<Place> mine = c.places().stream().filter(p -> p.node().branch() == branch).toList();
            List<Float> steps = new ArrayList<>(mine.stream().map(p -> p.radius() * along(branch)).distinct().sorted().toList());
            float last = steps.isEmpty() ? c.r : steps.getLast();
            steps.add(Math.min(last + c.r * .06F, along(b) + 6));
            List<float[]> run = new ArrayList<>();
            for (float next : steps) {
                float[][] leg = channel(c.cx + ca * at, c.cy + sa * at, c.cx + ca * next, c.cy + sa * next, b * 31 + Math.round(next), .2F);
                for (int i = run.isEmpty() ? 0 : 1; i < leg.length; i++) run.add(new float[] {leg[i][0], leg[i][1], (leg[i][0] - c.cx) * ca + (leg[i][1] - c.cy) * sa});
                at = next;
            }
            TRUNK[b] = run.toArray(float[][]::new);
            for (int i = 0; i < 24; i++) {
                float[] p = run.get((int) ((.05F + .93F * hash(b * 7.1F + i + 7)) * (run.size() - 1)));
                burn(p[0], p[1], BEARING[b] + (i % 2 == 0 ? 1 : -1) * (.45F + .75F * hash(b * 3.3F + i + 90)), c.r * (.09F + .15F * hash(b * 5.7F + i + 120)), .8F, b * 100 + i, 2);
            }
            for (Place p : mine) {
                float r = p.radius() * along(b), root = r - c.r * .075F;
                if (Math.hypot(p.x() - (c.cx + ca * r), p.y() - (c.cy + sa * r)) < c.unit() * 1.5F) continue;
                FEED.put(p.node().id(), channel(c.cx + ca * root, c.cy + sa * root, p.x(), p.y(), Math.round(r + p.index() * 41), .2F));
            }
            FRONT[b] = -1;
        }
    }
    /** A figure in glass: each channel splits, thinner and shorter, until nothing is left of it. */
    private void burn(float x, float y, float a, float l, float w, float seed, int deep) {
        float[][] p = channel(x, y, x + (float) Math.cos(a) * l, y + sin(a) * l, seed, .3F);
        for (int i = 1; i < p.length; i++) CRACKS.add(new Crack(p[i - 1][0], p[i - 1][1], p[i][0], p[i][1], w, .3F + .11F * deep));
        if (deep > 0) for (int i = 0; i < 3; i++) {
            float[] q = p[(int) ((.35F + .6F * hash(seed * 1.9F + i + 40)) * (p.length - 1))];
            burn(q[0], q[1], a + (hash(seed * 2.3F + i + 50) - .5F) * 1.9F, l * (.42F + .25F * hash(seed * 2.9F + i + 60)), w * .8F, seed * 3 + i + 1, deep - 1);
        }
    }

    private void glass() {
        float far = Math.max(c.width, c.height) * .62F;
        light.blob(c.cx, c.cy, far, far, 0x18264E, .55F);
        for (Crack q : CRACKS) line(solid, q.x0, q.y0, q.x1, q.y1, q.w, 0x43579F, q.a);
        // The block has an edge.
        for (int i = 0; i < 2; i++) {
            float in = 3 + i * 3, x0 = c.left + in, y0 = c.top + in, x1 = c.left + c.width - in, y1 = c.top + c.height - in, a = i == 0 ? .13F : .07F;
            line(solid, x0, y0, x1, y0, .7F, ION, a); line(solid, x0, y1, x1, y1, .7F, ION, a); line(solid, x0, y0, x0, y1, .7F, ION, a); line(solid, x1, y0, x1, y1, .7F, ION, a);
        }
    }

    // ---- What moves

    private void step(float dt, Set<String> learned) {
        for (Place p : c.places()) {
            String id = p.node().id();
            boolean has = learned.contains(id), fresh = CompassTree.RIPPLES.stream().anyMatch(r -> r.node().equals(id));
            Float was = GLOW.get(id);
            if (was == null) GLOW.put(id, has && !fresh ? 1F : 0F);
            else GLOW.put(id, Math.clamp(was + dt * (has ? 3 : -2), 0, 1));
        }
        for (int b = 0; b < 3; b++) {
            float want = c.reach(b, learned) * along(b);
            FRONT[b] = FRONT[b] < 0 ? want : FRONT[b] + (want - FRONT[b]) * Math.min(1, dt * (want > FRONT[b] ? 7 : 5));
        }
    }
    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    /** The last point of a strike that is live, or 0 when none of it is. */
    private int live(int b) {
        if (FRONT[b] < c.r * .13F) return 0;
        int to = 0;
        while (to < TRUNK[b].length - 1 && TRUNK[b][to][2] < FRONT[b]) to++;
        return to;
    }

    private void strike(int b) {
        float[][] t = TRUNK[b];
        dead(t);
        for (Place p : c.places()) if (p.node().branch() == b && FEED.get(p.node().id()) instanceof float[][] f) dead(f);
        int to = live(b);
        float heat = .34F + .66F * hot;
        if (to > 0) {
            stroke(t, (.9F + 1.1F * hot) * z, .95F, heat, to, 1.6F * z, b * 17);
            if (!calm) for (int j = 0; j < 2; j++) {
                float k = ((now * .42F + j * .5F + b * .37F) % 1 + 1) % 1;
                float[] q = t[(int) (k * to)];
                gleam(q[0], q[1], 7 * z, .8F * sin(k * (float) Math.PI), ION);
            }
        }
        for (Place p : c.places()) {
            float l = lit(p);
            if (p.node().branch() == b && l > 0 && FEED.get(p.node().id()) instanceof float[][] f) stroke(f, (.8F + hot) * z, .95F * l, heat, Math.max(1, Math.round(l * (f.length - 1))), 1.3F * z, p.radius() * 60 + p.index());
        }
    }
    /** A channel with nothing in it: only what the lightning left. */
    private void dead(float[][] p) {
        for (int i = 1; i < p.length; i++) line(solid, p[i - 1][0], p[i - 1][1], p[i][0], p[i][1], 3.4F * z, SHADOW, .9F);
        for (int i = 1; i < p.length; i++) line(solid, p[i - 1][0], p[i - 1][1], p[i][0], p[i][1], 1.1F * z, 0x33448E, .9F);
    }
    /** When it closes, the way home: from the end of each strike to the end of the next. */
    private void home() {
        if (since() > .9F || hot <= 0) return;
        List<float[]> ends = new ArrayList<>();
        for (int b : new int[] {0, 1, 2}) if (live(b) > 0) ends.add(TRUNK[b][live(b)]);
        if (ends.size() > 1) for (int i = 0; i < ends.size(); i++) {
            float[] p = ends.get(i), q = ends.get((i + 1) % ends.size());
            float[][] way = channel(p[0], p[1], q[0], q[1], (calm ? 1 : Mth.floor(now * 20)) + i * 9, .2F);
            stroke(way, 1.2F * z, hot, 1, way.length - 1, 0, i);
        }
    }
    private void finger(float x, float y) {
        double off = Math.hypot(x - c.cx, y - c.cy);
        if (off < c.r * .14F || x < c.left || y < c.top || x >= c.left + c.width || y >= c.top + c.height) return;
        float d = (float) Math.atan2(y - c.cy, x - c.cx), sx = c.cx + (float) Math.cos(d) * c.r * .09F, sy = c.cy + sin(d) * c.r * .09F;
        for (int i = 0; i < 2; i++) { float[][] p = channel(sx, sy, x, y, tick * 2 + i, .24F); stroke(p, (.8F - .3F * i) * z, .7F - .3F * i, .55F, p.length - 1, 0, i); }
        gleam(x, y, 16 * z, .45F, BLUE);
        for (int i = 0; i < 5; i++) { float a = i / 5F * TAU + hash(tick + i * 7); float[][] p = channel(x, y, x + (float) Math.cos(a) * 10 * z, y + sin(a) * 10 * z, tick * 7 + i, .4F); stroke(p, .5F * z, .6F, .5F, p.length - 1, 0, i); }
    }

    // ---- The globe in the middle: you, with your rungs in it

    private void globe(int level) {
        float r = c.r * .108F;
        gleam(c.cx, c.cy, r * 2.6F, .32F + .4F * hot, BLUE);
        solid.disc(c.cx, c.cy, r * 1.05F, mix(ION, SHADOW, .45F - .4F * hot), 1);
        solid.disc(c.cx, c.cy, r * .97F, 0x090D1E, 1);
        for (int s = -1; s <= 1; s += 2) line(solid, c.cx + s * r * .24F, c.cy + r * .8F, c.cx + s * r * .66F, c.cy - r * .62F, 1.3F * z, BRASS, 1);
        int n = level >= 20 ? 7 : level >= 10 ? 5 : 3;
        for (int i = 0; i < n; i++) {
            float k = i / (float) (n - 1), y = c.cy + r * .66F - k * r * 1.32F, w = r * (.28F + .34F * k), m = y - r * .12F;
            float[][] left = channel(c.cx - w, y, c.cx, m, tick * 5 + i, .3F), right = channel(c.cx, m, c.cx + w, y, tick * 5 + i + 60, .3F);
            stroke(left, .55F * z, .95F, .5F + .5F * hot, left.length - 1, 0, i); stroke(right, .55F * z, .95F, .5F + .5F * hot, right.length - 1, 0, i);
        }
    }

    // ---- A node is a brass terminal

    /** The switch between two evolutions: thrown to one of them, or standing open. */
    private void knife(Place p, Function<SkillCatalog.Node, State> state, Set<String> learned) {
        if (!p.node().evolution()) return;
        for (Place o : c.places()) {
            if (!o.node().id().equals(p.node().rival()) || o.index() <= p.index()) continue;
            boolean shut = state.apply(p.node()) == State.LOCKED && state.apply(o.node()) == State.LOCKED;
            int b = p.node().branch();
            float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), mx = (p.x() + o.x()) / 2 - ca * c.r * .045F, my = (p.y() + o.y()) / 2 - sa * c.r * .045F;
            Place to = learned.contains(p.node().id()) ? p : learned.contains(o.node().id()) ? o : null;
            float ex = to != null ? to.x() : mx + ca * c.r * .085F, ey = to != null ? to.y() : my + sa * c.r * .085F;
            int body = shut && to == null ? COLD : BRASS;
            line(solid, mx, my, ex, ey, 4.4F * z, 0x050812, .9F);
            line(solid, mx, my, ex, ey, 2.2F * z, body, 1);
            solid.disc(mx, my, 2.7F * z, body, 1);
            solid.disc(mx, my, 1.1F * z, mix(body, SHADOW, .6F), 1);
        }
    }
    private void poly(float x, float y, float r, int n, float turn, int rgb) {
        solid.color(rgb);
        for (int i = 0; i < n; i++) { float a0 = turn + i * TAU / n, a1 = turn + (i + 1) * TAU / n; solid.tri(x, y, 1, x + (float) Math.cos(a0) * r, y + sin(a0) * r, 1, x + (float) Math.cos(a1) * r, y + sin(a1) * r, 1); }
    }

    private void terminal(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY;
        float x = p.x(), y = p.y(), l = lit(p), s = c.unit() * size(n) * (n.signature() ? .74F : n.capstone() ? .86F : .82F), pulse = .5F + .5F * sin(now * 3 + p.radius() * 15);
        int body = mix(ready ? BRASS : is == State.WAITING ? IRON : COLD, BRASS, l), dark = mix(body, SHADOW, .62F), face = mix(body, CORE, .75F * l);
        if (picked) gleam(x, y, s * 4.2F, .6F, ION);
        if (l > 0) gleam(x, y, s * (3.4F + 1.6F * hot), (.26F + .5F * hot) * l, BLUE);
        solid.disc(x, y + .7F, s * 1.55F, 0x04060F, .85F);
        if (n.signature()) {
            // A spark behind glass.
            solid.disc(x, y, s * 1.45F, body, 1); solid.disc(x, y, s * 1.22F, 0x0C1126, 1);
            for (int i = 0; i < 6; i++) {
                float a = i / 6F * TAU + .3F;
                float[][] q = channel(x, y, x + (float) Math.cos(a) * s * 1.05F, y + sin(a) * s * 1.05F, (l > .5F ? tick : 1) * 3 + i, .42F);
                if (l > .05F || ready) stroke(q, .55F * z, .35F + .65F * l, .3F + .7F * l, q.length - 1, 0, i);
                else for (int j = 1; j < q.length; j++) line(solid, q[j - 1][0], q[j - 1][1], q[j][0], q[j][1], .8F * z, body, .9F);
            }
        } else if (n.capstone()) {
            // A stacked insulator, from above.
            float[] of = {1.55F, 1.38F, 1.14F, .98F, .7F};
            for (int i = 0; i < of.length; i++) solid.disc(x, y, s * of[i], i % 2 == 0 ? dark : body, 1);
            solid.disc(x, y, s * .5F, face, 1);
        } else if (n.active()) {
            poly(x, y, s * 1.5F, 6, .26F, dark); poly(x, y, s * 1.3F, 6, .26F, body);
            solid.disc(x, y, s * .78F, dark, 1); solid.disc(x, y, s * .6F, face, 1);
        } else {
            // A screw, turned home when it is learned.
            solid.disc(x, y, s * 1.18F, dark, 1); solid.disc(x, y, s, body, 1);
            float a = Mth.lerp(l, -.5F, .78F);
            line(solid, x - (float) Math.cos(a) * s * .68F, y - sin(a) * s * .68F, x + (float) Math.cos(a) * s * .68F, y + sin(a) * s * .68F, Math.max(.8F, s * .28F), dark, 1);
            if (l > 0) solid.disc(x, y, s * .42F * l, CORE, 1);
        }
        if (ready) for (int i = 0; i < 9; i++) {
            float a0 = now * (calm ? .1F : .4F) + i * TAU / 9, a1 = a0 + TAU / 17, at = s * 1.7F;
            line(solid, x + (float) Math.cos(a0) * at, y + sin(a0) * at, x + (float) Math.cos(a1) * at, y + sin(a1) * at, Math.max(.7F, s * .2F), ION, .45F + .5F * pulse);
        }
        // The stroke that lands on it as it is learned.
        float since = 9;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) since = Math.min(since, now - r.at());
        if (since < .5F) for (int i = 0; i < 9; i++) {
            float a = i / 9F * TAU + hash(p.radius() * 60 + i), far = c.r * .12F * (.6F + .6F * hash(p.index() * 5 + i));
            float[][] q = channel(x, y, x + (float) Math.cos(a) * far, y + sin(a) * far, tick * 9 + i, .4F);
            stroke(q, .7F * z, 1 - since / .5F, .9F, q.length - 1, 0, i);
        }
        // And now and then a spark off a live one.
        if (l > .6F && !calm && hash(tick * 3.7F + p.radius() * 90 + p.index()) > .9F) {
            float a = hash(tick * 1.3F + p.index() * 5 + p.radius()) * TAU;
            float[][] q = channel(x + (float) Math.cos(a) * s, y + sin(a) * s, x + (float) Math.cos(a) * s * 2.8F, y + sin(a) * s * 2.8F, tick, .5F);
            stroke(q, .5F * z, .9F, .7F, q.length - 1, 0, 0);
        }
    }
}
