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
 * Regeneration's skill tree, drawn as {@code tools/effect-sketches/regeneration-rework-tree.html} settled it: what's under your skin, seen
 * close. A long bone grows out for each branch as you learn, with a knuckle on it for every skill. Its idea is the power's own: press the
 * middle and a blow breaks all of it, red; it shuts, pink; and it grows back with ridges on. Press again and they shed.
 */
final class RegenCompass {
    private static final int WHITE = 0xFFFFFF, BLOOD = 0xD4303E, NEWSKIN = 0xF5B5A4, BONE = 0xECE5D2, NIGHT = 0x0D0909, FLESH = 0x341B1D, SHADE = 0x968A76, READY = 0xF07880;
    /** How much of the tree a blow gets through in a second. */
    private static final float SPEED = 1;

    /** One strand of what's under the skin: where it runs, how thick, how light. */
    private record Strand(float[] x, float[] y, float wide, int rgb, float alpha) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Strand> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean gone, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private RegenCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { gone = false; struck = -99; }
        RegenCompass p = new RegenCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.limb(b);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.wave();
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Break all of it; press again, and what grew back sheds. */
    static void hurt() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- What's under your skin

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        float far = (float) Math.hypot(c.width, c.height) * .56F;
        for (int i = 0; i < 150; i++) {
            float a = i / 150F * TAU + hash(i * 1.7F) * .04F, r0 = c.r * (.12F + .5F * hash(i * 3.1F)), v = hash(i * 5.3F), sway = .14F * sin(a * 3 + 1);
            float[] x = new float[10], y = new float[10];
            for (int j = 0; j < 10; j++) { float r = Mth.lerp(j / 9F, r0, far), q = a + sway * (r / far) + .012F * sin(j * 1.9F + i); x[j] = c.cx + cos(q) * r; y[j] = c.cy + sin(q) * r; }
            // Darker the further out: the page's own shade.
            GROUND.add(new Strand(x, y, c.r * (.014F + .024F * v), mix(NIGHT, FLESH, .3F + .6F * v), .62F));
        }
        for (int i = 0; i < 26; i++) {
            float a = hash(i * 2.3F) * TAU, r = c.r * (.3F + .9F * hash(i * 4.1F));
            float[] x = new float[9], y = new float[9];
            for (int j = 0; j < 9; j++) { x[j] = c.cx + cos(a) * r * 1.25F; y[j] = c.cy + sin(a) * r; r += c.r * .06F; a += (hash(i * 9.1F + j) - .5F) * .14F; }
            GROUND.add(new Strand(x, y, (.8F + hash(i * 6.7F)) * z, BLOOD, .1F + .1F * hash(i * 7.9F)));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void ground() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        for (Strand q : GROUND) for (int j = 0; j + 1 < q.x.length; j++) {
            if (!inside(q.x[j], q.y[j]) || !inside(q.x[j + 1], q.y[j + 1])) continue;
            float d = (float) Math.hypot(q.x[j] - c.cx, q.y[j] - c.cy) / c.r;
            line(q.x[j], q.y[j], q.x[j + 1], q.y[j + 1], q.wide, q.rgb, q.alpha * Math.clamp(1.25F - d * .5F, .25F, 1));
        }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }
    /** One long bone for each branch, as far out as you've been, and a groove where the rest will be. */
    private void limb(int b) {
        float r0 = c.r * .13F, end = r0, w = c.r * .019F, front = FRONT[b];
        for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]));
        line(px(b, r0, 0), py(b, r0, 0), px(b, end, 0), py(b, end, 0), w * 2.6F, NIGHT, .75F);
        for (float r = r0; r < end - 2; r += 7 * z) line(px(b, r, 0), py(b, r, 0), px(b, r + 2 * z, 0), py(b, r + 2 * z, 0), 1.2F * z, BONE, .26F);
        if (front < r0 + 4) return;
        int n = 30;
        float[] at = new float[n + 1], wide = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float r = at[i] = Mth.lerp(i / (float) n, r0, front), k = w * w * 3;
            wide[i] = w * (1 + .75F * (float) (Math.exp(-(front - r) * (front - r) / k) + Math.exp(-(r - r0) * (r - r0) / k)) + .55F * grown(since(px(b, r, 0), py(b, r, 0))));
        }
        for (int layer = 0; layer < 3; layer++) for (int i = 0; i < n; i++) {
            float m = (at[i] + at[i + 1]) / 2, k = layer == 0 ? 1.32F : layer == 1 ? 1 : .62F, o = layer == 2 ? -.22F : 0;
            int skin = skin(since(px(b, m, 0), py(b, m, 0)));
            solid.color(layer == 0 ? NIGHT : layer == 1 ? mix(skin, SHADE, .35F) : mix(skin, WHITE, .2F));
            float a = layer == 0 ? .8F : 1, r = at[i], q = at[i + 1], u = wide[i], v = wide[i + 1];
            float x0 = px(b, r, u * (o - k)), y0 = py(b, r, u * (o - k)), x1 = px(b, q, v * (o - k)), y1 = py(b, q, v * (o - k)), x2 = px(b, q, v * (o + k)), y2 = py(b, q, v * (o + k)), x3 = px(b, r, u * (o + k)), y3 = py(b, r, u * (o + k));
            solid.tri(x0, y0, a, x1, y1, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x3, y3, a);
        }
        // Ridges on it, once it's grown back.
        for (int i = 0; i < n; i++) {
            float g = grown(since(px(b, at[i], 0), py(b, at[i], 0))), u = wide[i];
            if (g < .05F) continue;
            solid.color(mix(BONE, SHADE, .2F));
            for (int q = -1; q <= 1; q += 2) {
                float l = u * (1.5F + .9F * hash(i * 2.7F + q + 5)) * g;
                solid.tri(px(b, at[i] - u * .5F, q * u * .8F), py(b, at[i] - u * .5F, q * u * .8F), 1, px(b, at[i] + u * .9F, q * (u * .8F + l)), py(b, at[i] + u * .9F, q * (u * .8F + l)), 1,
                        px(b, at[i] + u * .6F, q * u * .8F), py(b, at[i] + u * .6F, q * u * .8F), 1);
            }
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
        if (pressed) { pressed = false; if (!learned.isEmpty()) { gone = !gone; struck = now; } }
        if (learned.isEmpty()) gone = false;
    }
    /** Since they got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .06F; }
    /** How red it is, how pink, and how much has grown on it. */
    private float open(float e) { return struck < -50 || !gone || e < 0 ? 0 : smooth(0, .06F, e) * (1 - smooth(.45F, .85F, e)); }
    private float pink(float e) { return struck < -50 || !gone ? 0 : smooth(.45F, .85F, e) * (1 - smooth(1.2F, 1.9F, e)); }
    private float grown(float e) { return struck < -50 ? 0 : gone ? smooth(1, 1.7F, e) : 1 - smooth(0, .12F, e); }
    private int skin(float e) { return mix(mix(BONE, NEWSKIN, pink(e)), BLOOD, open(e)); }

    // ---- Curves

    private void line(float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        if (a <= .01F) return;
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F, ex = dx / l * w * .25F, ey = dy / l * w * .25F;
        x0 -= ex; y0 -= ey; x1 += ex; y1 += ey;
        solid.color(rgb);
        solid.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        solid.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    private void fill(float x, float y, float[][] p, float k, int rgb, float a) {
        solid.color(rgb);
        for (int i = 0; i < p.length; i++) { float[] q = p[i], r = p[(i + 1) % p.length]; solid.tri(x, y, a, x + q[0] * k, y + q[1] * k, a, x + r[0] * k, y + r[1] * k, a); }
    }
    private void edge(float x, float y, float[][] p, float k, float w, int rgb, float a) {
        for (int i = 0; i < p.length; i++) { float[] q = p[i], r = p[(i + 1) % p.length]; line(x + q[0] * k, y + q[1] * k, x + r[0] * k, y + r[1] * k, w, rgb, a); }
    }
    private static float[][] poly(int n, float r, float from) {
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) { float a = from + i / (float) n * TAU; out[i] = new float[] {cos(a) * r, sin(a) * r}; }
        return out;
    }
    private void ring(float x, float y, float r, float w, int rgb, float a) { edge(x, y, poly(Math.max(14, (int) (r * 1.2F)), r, 0), 1, w, rgb, a); }
    /** A knobbly round of bone. */
    private static float[][] knob(int k, float s, float seed) {
        float[][] out = poly(k * 2, s, seed);
        for (int i = 0; i < out.length; i++) { float q = (i & 1) == 0 ? .9F + .16F * hash(seed + i) : 1.06F; out[i][0] *= q; out[i][1] *= q; }
        return out;
    }
    private static float seed(SkillCatalog.Node n) { return (n.id().hashCode() & 0xFF) * .37F; }
    /** The outline of a node, by its kind: a knuckle, one with a point on it, half of one, or a big one. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (n.capstone() || n.signature()) return knob(9, s * 1.05F, seed(n));
        if (n.active()) {
            float a = BEARING[n.branch()];
            float[][] out = new float[14][];
            for (int i = 0; i < 13; i++) { float g = a + .75F + i / 12F * (TAU - 1.5F); out[i] = new float[] {cos(g) * s, sin(g) * s}; }
            out[13] = new float[] {cos(a) * s * 1.75F, sin(a) * s * 1.75F};
            return out;
        }
        if (!n.evolution()) return knob(6, s * 1.02F, seed(n));
        // The other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca;
        boolean side = CompassTree.side(n.branch());
        float from = side ? off * ca < 0 ? (float) Math.PI : 0 : -off * sa < 0 ? (float) Math.PI / 2 : -(float) Math.PI / 2;
        float[][] out = new float[9][];
        for (int i = 0; i < 9; i++) { float g = from + i / 8F * (float) Math.PI; out[i] = new float[] {cos(g) * s * 1.25F, sin(g) * s * 1.25F}; }
        return out;
    }

    /** What ties a node to its branch: a strand, until it's learned, and then a small bone. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(6, (int) (Math.hypot(p.x() - x, p.y() - y) / 3));
        float e = since(p.x(), p.y()), wide = (4.2F + 1.6F * grown(e)) * z * .8F;
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            line(x0, y0, x1, y1, 1 * z, BONE, .2F);
            if (l >= k1 - .001F) { line(x0, y0, x1, y1, wide + 1.8F * z, NIGHT, .9F); line(x0, y0, x1, y1, wide, mix(skin(e), SHADE, .3F), 1); }
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        float l = lit(p), s = scale(p), e = since(p.x(), p.y()), x = p.x(), y = p.y();
        if (picked) light.blob(x, y, s * 4, s * 4, NEWSKIN, .35F);
        if (l < .99F) {
            fill(x, y, poly(18, s * 1.5F, 0), 1, NIGHT, .9F);
            float[][] at = shape(p, s * .86F);
            fill(x, y, at, 1, FLESH, far ? .6F : 1);
            edge(x, y, at, 1, 1.1F * z, mix(FLESH, BONE, far ? .32F : .55F), 1);
        }
        if (l > .01F) {
            // It's learned the way it'd be grown: red, then pink, then bone.
            float fresh = 1 - l, open = Math.max(open(e), smooth(.55F, 1, fresh)), pink = Math.max(pink(e), smooth(.05F, .5F, fresh) * (1 - open)), g = grown(e);
            float hit = gone && struck > -50 ? Math.max(0, 1 - Math.abs(e - .05F) / .2F) * (calm ? .4F : 1) : 0, q = s * (.55F + .45F * l) * (1 + .25F * hit + .1F * g);
            int rgb = mix(mix(BONE, NEWSKIN, pink), BLOOD, open);
            light.blob(x, y, q * 2.8F, q * 2.8F, rgb, .14F + .4F * open);
            fill(x, y, poly(18, q * 1.34F, 0), 1, NIGHT, .85F);
            if (g > .03F) spikes(n, x, y, q, g);
            if (n.capstone()) ring(x, y, q * 1.45F, q * .17F, mix(rgb, SHADE, .2F), 1);
            if (n.signature()) for (int i = 0; i < 5; i++) {
                float a = i / 5F * TAU - (float) Math.PI / 2;
                fill(x + cos(a) * q * 1.5F, y + sin(a) * q * 1.5F, knob(6, q * .42F, i), 1, NIGHT, 1);
                fill(x + cos(a) * q * 1.5F, y + sin(a) * q * 1.5F, knob(6, q * .34F, i), 1, mix(rgb, SHADE, .12F), 1);
            }
            float[][] at = shape(p, q);
            fill(x, y, at, 1, mix(rgb, SHADE, .38F * (1 - open)), 1);
            fill(x - q * .1F, y - q * .12F, at, .76F, rgb, 1);
            fill(x - q * .22F, y - q * .26F, at, .4F, mix(rgb, WHITE, .4F), .8F);
            edge(x, y, at, 1, 1.2F * z, mix(rgb, NIGHT, .55F), 1);
            if (n.active() && !n.signature() && !n.capstone()) fill(x, y, poly(12, q * .33F, 0), 1, mix(BLOOD, NIGHT, .1F), 1);
            // The break: a crack right through it, that shuts.
            if (open > .02F) for (int i = 0; i < 3; i++) {
                float a = hash(seed(n) + i) * TAU + i * 2.1F, mx = x + cos(a) * q * .5F, my = y + sin(a) * q * .5F, w = 2 * z * open;
                int dark = mix(BLOOD, NIGHT, .62F);
                line(x, y, mx, my, w, dark, open); line(mx, my, x + cos(a + .4F) * q, y + sin(a + .4F) * q, w, dark, open);
            }
            // The bits that come off it when it's shed.
            if (!gone && struck > -50 && e > 0 && e < .9F) for (int i = 0; i < 6; i++) {
                float a = i / 6F * TAU + seed(n), d = q * (1.3F + 3.2F * e), u = x + cos(a) * d, v = y + sin(a) * d + 30 * z * e * e;
                if (inside(u, v)) fill(u, v, knob(4, q * .26F * (1 - e / .9F), i), 1, BONE, 1 - e / .9F);
            }
        }
        // You could have this one now: a ring closes in on it, the way a wound does.
        if (ready) {
            float u = calm ? .4F : (now * .55F + x * .01F) % 1;
            ring(x, y, s * 1.55F, 1.4F * z, READY, .95F);
            ring(x, y, s * (2.4F - .85F * u), 1.1F * z, NEWSKIN, .8F * u);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 2; i++) { float u = (t - i * .1F) / .6F; if (u > 0 && u < 1) ring(x, y, s * (1 + 2.6F * u), 1.3F * z, i == 0 ? NEWSKIN : BLOOD, (calm ? .4F : .85F) * (1 - u)); }
        }
    }
    /** What bursts out round a node when it's grown back: spikes all round, more of them the bigger it is. */
    private void spikes(SkillCatalog.Node n, float x, float y, float q, float g) {
        int k = n.capstone() || n.signature() ? 13 : n.active() ? 9 : n.evolution() ? 8 : 7;
        for (int i = 0; i < k; i++) {
            float a = i / (float) k * TAU + seed(n), l = (q * (1.35F + .45F * hash(seed(n) + i + 9)) * g + q * .6F * (1 - g)) * 1.1F;
            solid.color(i % 2 == 0 ? BONE : mix(BONE, SHADE, .35F));
            solid.tri(x + cos(a - .2F) * q * .85F, y + sin(a - .2F) * q * .85F, 1, x + cos(a) * l, y + sin(a) * l, 1, x + cos(a + .2F) * q * .85F, y + sin(a + .2F) * q * .85F, 1);
        }
    }

    // ---- The middle: you from above, and what's grown on you. Two parts, four from Level 10, all five at 20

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
                if (inside(px, py) && inside(x, y)) line(px, py, x, y, (3 - i * 1.4F) * z, gone ? i == 0 ? BLOOD : WHITE : BONE, (calm ? .35F : .75F) * (1 - e / 1.5F) * (1 - i * .4F));
                px = x; py = y;
            }
        }
    }
    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }
    private static float beat(float t, float at) { return (float) Math.exp(-(t - at) * (t - at) / .004F); }
    private void middle(int level) {
        float r = c.r * .108F, x = c.cx, y = c.cy, e = now - struck, g = Math.max(.55F, grown(e)), t = now % 1.3F, beat = calm ? .3F : Math.max(beat(t, .1F), .7F * beat(t, .34F));
        int n = level >= 20 ? 5 : level >= 10 ? 4 : 2, skin = skin(e);
        light.blob(x, y, r * 2.2F, r * 2.2F, BLOOD, .3F + .35F * beat);
        fill(x, y, poly(28, r * 1.05F, 0), 1, NIGHT, 1);
        ring(x, y, r * 1.05F, Math.max(1.4F, r * (.04F + .05F * beat)), mix(BLOOD, BONE, .15F), .6F + .4F * beat);
        for (int q = -1; q <= 1; q += 2) {
            box(x + q * r * .17F, y + r * .23F, r * .1F, r * .21F, 0, 0x181A22);
            if (n >= 4) plate(x + q * r * .17F, y + r * .3F, r * .135F, r * .15F, 0, q, skin, g, r);
            float lean = q * .2F, ax = x + q * r * .42F, ay = y - r * .02F;
            box(ax + sin(lean) * r * .22F, ay - cos(lean) * r * .22F, r * .085F, r * .28F, lean, 0xAA7A5E);
            plate(ax + sin(lean) * r * .33F, ay - cos(lean) * r * .33F, r * .135F, r * .18F, lean, q, skin, g, r);
        }
        box(x, y, r * .4F, r * .145F, 0, 0x1E2230);
        if (n >= 5) for (int q = -1; q <= 1; q += 2) plate(x + q * r * .29F, y, r * .1F, r * .18F, 0, q, skin, g, r);
        box(x, y, r * .18F, r * .18F, 0, 0x4A3022);
    }
    private void box(float x, float y, float w, float h, float turn, int rgb) {
        float ca = cos(turn), sa = sin(turn);
        float[][] at = {{-w, -h}, {-w, h}, {w, h}, {w, -h}};
        for (float[] q : at) { float u = q[0], v = q[1]; q[0] = u * ca - v * sa; q[1] = u * sa + v * ca; }
        fill(x, y, at, 1, rgb, 1);
        edge(x, y, at, 1, .7F * z, NIGHT, .5F);
    }
    /** What's grown on one part of you: a plate, and three spikes off the outside of it. */
    private void plate(float x, float y, float w, float h, float turn, int q, int skin, float g, float r) {
        box(x, y, w, h, turn, mix(skin, SHADE, .3F));
        float ca = cos(turn), sa = sin(turn);
        solid.color(mix(skin, WHITE, .15F));
        for (int i = 0; i < 3; i++) {
            float v = -h + h * 2 * (i + .15F) / 3, u = q * w * .8F, o = q * (w * .8F + r * .17F * g), m = v + h * .08F, d = v + h * .52F;
            solid.tri(x + u * ca - v * sa, y + u * sa + v * ca, 1, x + o * ca - m * sa, y + o * sa + m * ca, 1, x + u * ca - d * sa, y + u * sa + d * ca, 1);
        }
    }
}
