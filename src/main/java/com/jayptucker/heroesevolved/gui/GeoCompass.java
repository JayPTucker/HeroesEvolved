package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.phasing.GeoGeometry;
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
 * Geokinesis's skill tree, drawn as {@code tools/effect-sketches/geokinesis-rework-tree.html} settled it: night turf in blocks with three
 * cracks scored across it. A crack stands open as far as it has been learned, and everything learned is a stone lifted clear of the hole
 * it left. Its idea is the power's own: press the middle and you stamp, and every stone drops back into its hole, the nearest first;
 * press again and they all come up.
 */
final class GeoCompass {
    private static final int TURF = 0x68964A, DIRT = 0x705036, ROCK = 0x8A837A, JADE = 0x58D69A, PIT = 0x0A0706, SOIL = 0x26241C, DUST = 0xBEA480, NIGHT = 0x090806;
    /** How much of the tree the stamp crosses in a second. */
    private static final float SPEED = 1.5F;

    /** A block of the ground: its corner, its turf, and the specks on it. */
    private record Turf(float x, float y, int rgb, int seed) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Turf> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99, block;
    private static boolean down, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private GeoCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { down = false; struck = -99; }
        GeoCompass p = new GeoCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.rift(b);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.middle(level, learned.size());
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Stamp: everything goes back in its hole, or comes up again. */
    static void stamp() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The ground: blocks of turf at night, and three cracks

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private float wide(float r) { return c.r * .024F * (1.15F + .35F * sin(r / c.r * 19)); }
    /** How far off its line a crack has jumped here: straight from one break to the next. */
    private float jag(int b, float r) {
        float q = r / (c.r * .043F), f = q - Mth.floor(q);
        int i = Mth.floor(q);
        return Mth.lerp(f, hash(i * 1.7F + b * 13), hash((i + 1) * 1.7F + b * 13)) * c.r * .036F * smooth(c.r * .1F, c.r * .2F, r) - c.r * .018F * smooth(c.r * .1F, c.r * .2F, r);
    }
    private float[] on(int b, float r, float o) {
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), q = jag(b, r) + o;
        return new float[] {c.cx + ca * r - sa * q, c.cy + sa * r + ca * q};
    }
    private interface Width { float at(float r, float u); }
    private void course(int b, float r0, float r1, int rgb, float a, float drop, Width w) {
        if (r1 <= r0 || a <= .01F) return;
        int n = Math.max(3, (int) Math.ceil((r1 - r0) / (c.r * .0215F)));
        float[] l = null, m = null;
        solid.color(rgb);
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, r = Mth.lerp(u, r0, r1), q = w.at(r, u) * (.75F + .5F * hash(i * 2.9F + b));
            float[] p = on(b, r, q), s = on(b, r, -q);
            p[1] += drop; s[1] += drop;
            if (i > 0) { solid.tri(l[0], l[1], a, m[0], m[1], a, p[0], p[1], a); solid.tri(m[0], m[1], a, s[0], s[1], a, p[0], p[1], a); }
            l = p; m = s;
        }
    }
    private float end(int b) { return (float) c.places().stream().filter(p -> p.node().branch() == b).mapToDouble(p -> p.radius() * along(b)).max().orElse(c.r); }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        block = Math.max(9, c.r * .086F);
        float ox = ((c.cx - c.left - block / 2) % block) - block, oy = ((c.cy - c.top - block / 2) % block) - block;
        for (int i = 0; ox + i * block < c.width; i++) for (int j = 0; oy + j * block < c.height; j++) {
            float x = c.left + ox + i * block, y = c.top + oy + j * block, v = hash(i * 3.1F + j * 17.3F), d = Math.min(1, (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * 1.5F));
            GROUND.add(new Turf(x, y, mix(mix(0x323E26, SOIL, .25F + .5F * v), NIGHT, .25F + .4F * d), i * 57 + j));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void rect(float x0, float y0, float x1, float y1, int rgb, float a) {
        x0 = Math.max(x0, c.left); y0 = Math.max(y0, c.top); x1 = Math.min(x1, c.left + c.width); y1 = Math.min(y1, c.top + c.height);
        if (x1 <= x0 || y1 <= y0) return;
        solid.color(rgb);
        solid.tri(x0, y0, a, x0, y1, a, x1, y1, a); solid.tri(x0, y0, a, x1, y1, a, x1, y0, a);
    }
    private void ground() {
        rect(c.left, c.top, c.left + c.width, c.top + c.height, NIGHT, 1);
        float g = Math.max(.4F, block * .025F), px = block / 8;
        for (Turf t : GROUND) {
            rect(t.x + g, t.y + g, t.x + block - g, t.y + block - g, t.rgb, 1);
            rect(t.x + g, t.y + g, t.x + block - g, t.y + g + Math.max(.5F, block * .05F), mix(t.rgb, 0xFFFFDC, .09F), 1);
            for (int k = 0; k < 5; k++) {
                float x = t.x + (int) (hash(t.seed * 7 + k) * 8) * px, y = t.y + (int) (hash(t.seed * 5 + k + .5F) * 8) * px;
                rect(x, y, x + px, y + px, mix(t.rgb, k % 2 == 0 ? NIGHT : 0x96AA64, .2F), 1);
            }
        }
        // The cracks, before anything has opened them.
        for (int b = 0; b < 3; b++) for (int pass = 0; pass < 2; pass++) { float w = c.r * (pass == 0 ? .01F : .0045F); course(b, c.r * .08F, end(b) + c.r * .02F, PIT, pass == 0 ? .7F : 1, 0, (r, u) -> w); }
    }

    // ---- What moves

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
        if (pressed) { pressed = false; if (!learned.isEmpty()) { down = !down; struck = now; } }
        if (learned.isEmpty()) down = false;
    }
    /** Since the stamp got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .12F; }
    /** How far up a stone is, 0 in its hole to 1. */
    private float height(Place p) {
        float e = since(p.x(), p.y());
        if (down) { float k = Math.clamp(e / .16F, 0F, 1F); return 1 - k * k; }
        float q = 1 - Math.clamp(e / .4F, 0F, 1F);
        return 1 - q * q * q + .1F * sin(Math.clamp(e / .7F, 0F, 1F) * (float) Math.PI);
    }

    // ---- Stones and holes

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
    private static float[][] poly(int n, float r, float from, float other) {
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) { float a = from + i / (float) n * TAU, q = i % 2 == 1 ? other : r; out[i] = new float[] {cos(a) * q, sin(a) * q}; }
        return out;
    }
    private static float[][] box(float w, float h) { return new float[][] {{-w, -h}, {w, -h}, {w, h}, {-w, h}}; }
    /** The outline of a node's stone, by its kind. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (n.signature()) return n.id().equals("phasing_epicenter") ? poly(16, s * 1.35F, 0, s * .72F) : poly(6, s * 1.25F, (float) Math.PI / 6, s * 1.25F);
        if (n.active()) return poly(4, s * 1.45F, 0, s * 1.45F);
        if (n.capstone()) return box(s * 1.15F, s * 1.15F);
        if (!n.evolution()) return box(s, s);
        // Half of something broken in two: its other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca, k = off < 0 == CompassTree.side(n.branch()) ? 1 : -1, w = s * .7F, h = s * 1.12F;
        float[][] out = {{-w, -h}, {w, -h * .75F}, {w * .55F, -h * .1F}, {w, h * .35F}, {w * .7F, h}, {-w, h}};
        for (int i = 0; i < out.length; i++) { float x = out[i][0] * k, y = out[i][1]; out[i] = CompassTree.side(n.branch()) ? new float[] {y, x} : new float[] {x, y}; }
        return out;
    }
    /** A pit of that shape: dark, with the cut earth showing on its far side. */
    private void pit(float x, float y, float[][] p, float s) {
        fill(x, y, p, 1, mix(TURF, NIGHT, .25F), 1); fill(x, y, p, .9F, mix(DIRT, NIGHT, .5F), 1); fill(x, y + s * .2F, p, .74F, PIT, 1);
    }
    /** A stone of that shape, its foot at y and lifted by h: rock, earth, then turf. */
    private void stone(float x, float y, float[][] p, float h, float thick, int top, float s) {
        float[] from = {0, .45F, .82F}, to = {.5F, .85F, 1};
        int[] rgb = {ROCK, DIRT, mix(TURF, NIGHT, .3F)};
        for (int k = 0; k < 3; k++) for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            // Only the sides that face down the page.
            if (b[0] >= a[0]) continue;
            float m = .72F + .28F * (a[0] - b[0]) / Math.max(.01F, (float) Math.hypot(a[0] - b[0], a[1] - b[1])), y0 = h + thick * from[k], y1 = h + thick * to[k];
            solid.color(mix(NIGHT, rgb[k], m));
            solid.tri(x + a[0], y + a[1] - y0, 1, x + b[0], y + b[1] - y0, 1, x + b[0], y + b[1] - y1, 1);
            solid.tri(x + a[0], y + a[1] - y0, 1, x + b[0], y + b[1] - y1, 1, x + a[0], y + a[1] - y1, 1);
        }
        fill(x, y - h - thick, p, 1, top, 1);
        edge(x, y - h - thick, p, 1, Math.max(.6F, s * .12F), mix(top, 0xFFFFEB, .45F), .8F);
    }
    /** Weight landing: a low skirt of dust, and chips. */
    private void thud(float x, float y, float s, float e, float seed) {
        if (e < 0 || e > .9F) return;
        float q = 1 - Math.min(1, e / .45F), k = 1 - q * q * q, a = (1 - smooth(.2F, .9F, e)) * (calm ? .5F : 1);
        for (int i = 0; i < 14; i++) { float g = (i + hash(seed + i)) / 14 * TAU, r = s * (1.1F + 1.6F * k), w = s * (.25F + .45F * k); solid.blob(x + cos(g) * r, y + sin(g) * r * .8F, w, w, DUST, .45F * a); }
        for (int i = 0; i < 10; i++) {
            float g = hash(seed + i + 20) * TAU, r = s * (1 + 3.4F * k * (.4F + .6F * hash(seed + i + 9))), w = s * .14F * a + .35F;
            float px = x + cos(g) * r, py = y + sin(g) * r - s * 1.4F * sin(Math.min(1, e / .7F) * (float) Math.PI);
            rect(px - w, py - w, px + w, py + w, i % 2 == 0 ? DIRT : ROCK, a);
        }
    }

    /** What ties a node off to one side to its crack: a smaller one. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float[][] at = new float[7][];
        at[0] = on(b, r - c.r * .03F, 0);
        for (int i = 1; i < 6; i++) { float u = i / 6F, k = (hash(i * 3.3F + o + r) - .5F) * c.r * .026F; at[i] = new float[] {Mth.lerp(u, at[0][0], p.x()) + k, Mth.lerp(u, at[0][1], p.y()) - k}; }
        at[6] = new float[] {p.x(), p.y()};
        float[] w = {1.6F, 4.6F, 3.6F}, a = {.85F, .55F, 1}, far = {1, l, l};
        int[] rgb = {PIT, JADE, PIT};
        for (int pass = 0; pass < 3; pass++) for (int i = 0; i < 6; i++) {
            float u = Math.clamp(far[pass] * 6 - i, 0F, 1F);
            if (u > 0) line(at[i][0], at[i][1], Mth.lerp(u, at[i][0], at[i + 1][0]), Mth.lerp(u, at[i][1], at[i + 1][1]), w[pass] * z, rgb[pass], a[pass]);
        }
    }
    /** A branch that has been opened: the crack stands wide, and its far end is always the bit that is about to go. */
    private void rift(int b) {
        float far = FRONT[b], r0 = c.r * .08F, lip = Math.max(.5F, c.r * .005F);
        if (far < c.r * .13F) return;
        Width w = (r, u) -> wide(r) * Math.min(1, (1 - u) * 7 + .1F);
        course(b, r0, far + lip, mix(JADE, PIT, .4F), 1, 0, (r, u) -> w.at(r, u) + lip);
        course(b, r0, far, mix(DIRT, NIGHT, .5F), 1, 0, w);
        course(b, r0, far, PIT, 1, c.r * .006F, (r, u) -> w.at(r, u) * .74F);
        // The stamp goes along it.
        float e = now - struck, f = c.r * .1F + e * c.r * SPEED * (CompassTree.side(b) ? 1.2F : 1);
        if (e < 1.2F && f < far) course(b, Math.max(r0, f - c.r * .1F), f, JADE, .85F, 0, (r, u) -> wide(r) * 1.1F * u);
        for (int i = 0; i < 9; i++) {
            float r = r0 + (far - r0) * hash(i * 1.9F + 4), k = calm ? .3F : (now * .35F + hash(i * 2.7F + 6)) % 1, q = c.r * .0065F * (1 - k);
            float[] at = on(b, r, (hash(i * 5.1F) < .5F ? -1 : 1) * wide(r) * (1 - .8F * k));
            rect(at[0] - q, at[1] - q, at[0] + q, at[1] + q, DIRT, 1 - k);
        }
    }

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        float x = p.x(), y = p.y(), l = lit(p), s = scale(p), up = l * height(p), seed = p.radius() * 60 + p.index() * 7;
        float[][] at = shape(p, s);
        boolean big = n.capstone() || n.signature();
        if (picked) light.blob(x, y, s * 4, s * 4, JADE, .4F);
        if (l < .02F) {
            fill(x, y, at, 1.22F, PIT, .9F); fill(x, y, at, 1, far ? 0x3A3830 : 0x565448, 1);
            edge(x, y, at, 1, 1.1F * z, far ? 0x686458 : 0xA8A492, 1);
        } else {
            float[][] hole = new float[at.length][];
            for (int i = 0; i < at.length; i++) hole[i] = new float[] {at[i][0] * 1.16F, at[i][1] * 1.16F};
            if (up > .08F) pit(x, y, hole, s); else fill(x, y, hole, 1, PIT, 1);
            edge(x, y, hole, 1, 1.4F * z, JADE, .45F + .55F * l);
            float h = up * s * (big ? 1.15F : .95F) + (down || calm ? 0 : sin(now * 1.3F + seed) * s * .07F * up), thick = s * (.08F + .72F * Math.min(1, up * 1.6F));
            stone(x, y, at, h, thick, mix(0x565448, TURF, l), s);
            float top = y - h - thick;
            if (n.capstone()) {
                float[][] small = new float[at.length][];
                for (int i = 0; i < at.length; i++) small[i] = new float[] {at[i][0] * .55F, at[i][1] * .55F};
                stone(x, top, small, 0, s * .45F * up, mix(ROCK, TURF, .5F), s);
            }
            if (n.id().equals("phasing_mountain_armor")) {
                solid.color(ROCK); solid.tri(x - s * .75F, top + s * .4F, 1, x - s * .05F, top - s * 1.1F * l, 1, x + s * .1F, top + s * .5F, 1);
                solid.color(mix(NIGHT, ROCK, .68F)); solid.tri(x + s * .1F, top + s * .5F, 1, x - s * .05F, top - s * 1.1F * l, 1, x + s * .8F, top + s * .35F, 1);
            }
        }
        // This one could be lifted now: jade runs round its edge.
        if (ready) {
            float run = calm ? 0 : now * .9F, a = calm ? .9F : .7F + .3F * sin(now * 3 + seed);
            for (int i = 0; i < at.length; i++) {
                float[] q = at[i], r = at[(i + 1) % at.length];
                int cuts = Math.max(1, Math.round((float) Math.hypot(r[0] - q[0], r[1] - q[1]) / (s * .7F)));
                for (int k = 0; k < cuts; k++) {
                    float u = (k + run % 1) / cuts, v = Math.min(1, u + .6F / cuts);
                    if (u < 1) line(x + Mth.lerp(u, q[0], r[0]) * 1.42F, y + Mth.lerp(u, q[1], r[1]) * 1.42F, x + Mth.lerp(v, q[0], r[0]) * 1.42F, y + Mth.lerp(v, q[1], r[1]) * 1.42F, 1.4F * z, JADE, a);
                }
            }
        }
        if (down && l > .5F) thud(x, y, s * 1.2F, since(x, y) - .16F, seed);
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) thud(x, y, s * 1.3F, now - r.at(), seed);
    }

    // ---- The middle: you from above on your own block, a plate on each arm for every hole you can keep

    private void middle(int level, int learned) {
        float r = c.r * .108F, x = c.cx, y = c.cy, e = now - struck, dip = e < .5F ? sin(e / .5F * (float) Math.PI) * .1F : 0, q = r * .86F;
        int n = GeoGeometry.allowed(level), open = down ? 0 : Math.min(n, learned);
        pit(x, y + r * .1F, box(q * 1.13F, q * 1.13F), r * .25F);
        stone(x, y + r * .12F, box(q, q), 0, r * (.24F - dip), mix(TURF, NIGHT, .25F), r * .2F);
        y -= r * (.12F - dip);
        rect(x - r * .4F, y - r * .17F, x + r * .4F, y + r * .17F, 0x1A222E, 1);
        for (int s = -1; s <= 1; s += 2) {
            float turn = s * (down ? .95F : -.18F), ca = cos(turn), sa = sin(turn), sx = x + s * r * .34F;
            arm(sx, y, ca, sa, s * r * .39F, 0, r * .39F, r * .1F, 0x966C52);
            for (int i = 0; i < n; i++) {
                float at = s * r * (.78F - i * .105F), w = r * .0375F;
                arm(sx, y, ca, sa, at, 0, w, r * .15F, mix(NIGHT, ROCK, .8F + .2F * hash(i * 3.1F + s + 2)));
                if (i < open) { arm(sx, y, ca, sa, at, -r * .155F, w, r * .025F, JADE); arm(sx, y, ca, sa, at, r * .155F, w, r * .025F, JADE); }
            }
        }
        rect(x - r * .2F, y - r * .2F, x + r * .2F, y + r * .2F, 0x4A3022, 1);
        if (down) thud(x, c.cy + r * .3F, r * .55F, e, 2);
    }
    /** A box along an arm turned by {@code ca}, {@code sa} about its shoulder. */
    private void arm(float x, float y, float ca, float sa, float mx, float my, float w, float h, int rgb) {
        float[][] p = box(w, h);
        for (float[] q : p) { float px = q[0] + mx, py = q[1] + my; q[0] = x + px * ca - py * sa; q[1] = y + px * sa + py * ca; }
        solid.color(rgb);
        solid.tri(p[0][0], p[0][1], 1, p[1][0], p[1][1], 1, p[2][0], p[2][1], 1); solid.tri(p[0][0], p[0][1], 1, p[2][0], p[2][1], 1, p[3][0], p[3][1], 1);
    }
}
