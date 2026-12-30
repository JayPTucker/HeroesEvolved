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
 * Invisibility's skill tree, drawn as {@code tools/effect-sketches/invisibility-rework-tree.html} settled it: a dark floor of six-sided
 * tiles from straight above, and the three branches are outlines on it, lit as far out as you have been. A node learned is a clear pane.
 * Its idea is the power's own: press the middle and all of it is found, one tile after the next, blue, and then it cracks; press again
 * and it is forgotten.
 */
final class InvisibilityCompass {
    private static final int WHITE = 0xFFFFFF, CLEAR = 0xDFEAF0, EDGE = 0x5692F0, CORAL = 0xF28C6A, NIGHT = 0x080A0E, SLATE = 0x1E252F, READY = 0x8FB4E8;
    /** How much of the tree gets found in a second. */
    private static final float SPEED = .95F;

    /** One of the floor's tiles: its middle, its colour, and the branch it is under (-1: none), how far along that. */
    private record Tile(float x, float y, int rgb, int branch, float far) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Tile> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99, tile = 9;
    private static boolean gone, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private InvisibilityCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { gone = false; struck = -99; }
        InvisibilityCompass p = new InvisibilityCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.wave();
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** They find all of it; press again, and it is forgotten. */
    static void find() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The floor

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        float t = tile = Math.max(6.5F, c.r * .045F), dx = t * 1.5F, dy = t * (float) Math.sqrt(3);
        for (int i = -(int) Math.ceil((c.cx - c.left) / dx) - 1; c.cx + i * dx < c.left + c.width + t; i++) for (int j = -(int) Math.ceil((c.cy - c.top) / dy) - 1; c.cy + j * dy < c.top + c.height + t; j++) {
            float x = c.cx + i * dx, y = c.cy + (j + (i & 1) / 2F) * dy, d = (float) Math.hypot(x - c.cx, y - c.cy) / c.r, v = hash(i * 3.1F + j * 17.3F);
            if (d < .1F) continue;
            int branch = -1; float far = 0;
            for (int b = 0; b < 3; b++) {
                float ca = cos(BEARING[b]), sa = sin(BEARING[b]), a = ca * (x - c.cx) + sa * (y - c.cy), o = -sa * (x - c.cx) + ca * (y - c.cy);
                if (a > 0 && Math.abs(o) < t * .88F) { branch = b; far = a; }
            }
            GROUND.add(new Tile(x, y, mix(NIGHT, SLATE, (.35F + .4F * v) * Math.max(.22F, 1 - d * .55F)), branch, far));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void ground() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        float[][] hex = poly(6, tile * .93F, 0);
        for (Tile q : GROUND) {
            if (!inside(q.x - tile, q.y - tile) || !inside(q.x + tile, q.y + tile)) { clipped(q); continue; }
            fill(q.x, q.y, hex, 1, q.rgb, 1);
            if (q.branch < 0) continue;
            boolean on = q.far < FRONT[q.branch] + tile * .6F;
            if (!on) { edge(q.x, q.y, hex, .94F, .8F * z, CLEAR, .1F); continue; }
            // Outlines while they're yours, filled once they've been found.
            float e = since(q.x, q.y), f = found(e), hit = gone ? Math.max(0, 1 - Math.abs(e - .05F) / .16F) * (calm ? .4F : 1) : 0;
            float glint = calm || f > .05F ? 0 : Math.max(0, 1 - Math.abs(((now * .16F + q.branch / 3F) % 1) * 1.5F - q.far / c.r) / .07F);
            fill(q.x, q.y, hex, .94F, mix(CLEAR, mix(EDGE, WHITE, hit), f), .05F + .1F * glint + .3F * f + .4F * hit);
            edge(q.x, q.y, hex, .94F, 1.1F * z, mix(CLEAR, mix(EDGE, WHITE, .2F + .8F * hit), f), Math.min(1, .42F + .35F * glint + .45F * f));
        }
    }
    /** One that runs off the page: only as much of it as there's page for. */
    private void clipped(Tile q) {
        solid.color(mix(NIGHT, q.rgb, .8F));
        float x0 = Math.max(c.left, q.x - tile * .55F), x1 = Math.min(c.left + c.width, q.x + tile * .55F), y0 = Math.max(c.top, q.y - tile * .8F), y1 = Math.min(c.top + c.height, q.y + tile * .8F);
        if (x1 > x0 && y1 > y0) rect(x0, y0, x1, y1);
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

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
    /** 0 while nobody can see it, 1 once they've found it. */
    private float found(float e) { return struck < -50 ? 0 : gone ? smooth(0, .3F, e) : 1 - smooth(0, .9F, e); }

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
    private void arc(float x, float y, float r, float g0, float g1, float w, int rgb, float a) {
        int n = Math.max(4, (int) Math.ceil((g1 - g0) * 6));
        float px = x + cos(g0) * r, py = y + sin(g0) * r;
        for (int i = 1; i <= n; i++) { float g = Mth.lerp(i / (float) n, g0, g1), nx = x + cos(g) * r, ny = y + sin(g) * r; line(px, py, nx, ny, w, rgb, a); px = nx; py = ny; }
    }
    /** The outline of a node, by its kind: a pane, one stood on its point, or half of one. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (!n.evolution()) return poly(6, s * 1.12F, turned(n));
        // The other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca;
        boolean side = CompassTree.side(n.branch());
        float from = side ? off * ca < 0 ? (float) Math.PI : 0 : -off * sa < 0 ? (float) Math.PI / 2 : -(float) Math.PI / 2;
        float[][] out = new float[4][];
        for (int i = 0; i < 4; i++) { float g = from + i / 3F * (float) Math.PI; out[i] = new float[] {cos(g) * s * 1.25F, sin(g) * s * 1.25F}; }
        return out;
    }
    private static float turned(SkillCatalog.Node n) { return n.active() && !n.signature() && !n.capstone() ? (float) Math.PI / 6 : 0; }

    /** What ties a node to its branch: a straight edge. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(6, (int) (Math.hypot(p.x() - x, p.y() - y) / 3));
        int found = mix(CLEAR, EDGE, found(since(p.x(), p.y())));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            line(x0, y0, x1, y1, 1 * z, CLEAR, .16F);
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 1.7F * z, found, .85F);
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        float l = lit(p), s = scale(p), e = since(p.x(), p.y()), f = found(e), x = p.x(), y = p.y(), turn = turned(n);
        if (picked) light.blob(x, y, s * 4, s * 4, CLEAR, .35F);
        if (l < .99F) {
            fill(x, y, poly(6, s * 1.5F, turn), 1, NIGHT, .92F);
            float[][] at = shape(p, s * .86F);
            fill(x, y, at, 1, SLATE, far ? .6F : 1);
            edge(x, y, at, 1, 1.1F * z, mix(SLATE, CLEAR, far ? .28F : .5F), 1);
        }
        if (l > .01F) {
            float hit = gone ? Math.max(0, 1 - Math.abs(e - .05F) / .22F) * (calm ? .4F : 1) : 0, q = s * (.55F + .45F * l) * (1 + .3F * hit);
            int rgb = mix(mix(CLEAR, EDGE, f), WHITE, hit);
            fill(x, y, poly(6, q * 1.55F, turn), 1, NIGHT, .95F * l);
            light.blob(x, y, q * 2.8F, q * 2.8F, rgb, l * (.16F + .24F * f + .4F * hit));
            // Nearly nothing inside a bright edge, until it's been found.
            float[][] at = shape(p, q);
            fill(x, y, at, 1, mix(CLEAR, EDGE, f), l * (.2F + .5F * f + .2F * hit));
            if (f > .02F) { edge(x, y, at, .7F, .7F * z, mix(EDGE, WHITE, .6F), .7F * f * l); edge(x, y, at, .4F, .7F * z, mix(EDGE, WHITE, .6F), .7F * f * l); }
            else if (!n.evolution()) line(x - q * .5F, y + q * .28F, x + q * .12F, y - q * .62F, q * .16F, WHITE, .4F * l);
            edge(x, y, at, 1, 1.7F * z, mix(rgb, WHITE, .35F), l);
            if (turn != 0) fill(x, y, poly(6, q * .3F, turn), 1, mix(rgb, WHITE, .5F), l);
            if (n.capstone()) edge(x, y, poly(6, q * 1.52F, 0), 1, q * .13F, rgb, l);
            if (n.signature()) for (int i = 0; i < 6; i++) { float a = i / 6F * TAU + (float) Math.PI / 6 + (calm ? 0 : now * .2F); edge(x + cos(a) * q * 1.62F, y + sin(a) * q * 1.62F, poly(6, q * .42F, a), 1, q * .09F, mix(rgb, WHITE, .25F), l); }
            // A crack, once all of it's been found.
            float k = f * smooth(.5F, 1.1F, gone ? e : 0) * l;
            if (k > .02F) for (int i = 0; i < 3; i++) {
                float a = hash(x + i) * TAU + i * 2.1F, mx = x + cos(a) * q * .5F, my = y + sin(a) * q * .5F;
                line(x, y, mx, my, 1.4F * z, CORAL, k); line(mx, my, x + cos(a + .4F) * q * 1.02F, y + sin(a + .4F) * q * 1.02F, 1.4F * z, CORAL, k);
            }
        }
        // You could have this one now: a ring closes in on it.
        if (ready) {
            float u = calm ? .4F : (now * .55F + x * .01F) % 1;
            edge(x, y, poly(6, s * 1.55F, turn), 1, 1.4F * z, READY, .95F);
            edge(x, y, poly(6, s * (2.4F - .85F * u), turn), 1, 1 * z, WHITE, .75F * u);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 2; i++) { float u = (t - i * .1F) / .6F; if (u > 0 && u < 1) edge(x, y, poly(6, s * (1 + 2.6F * u), turn), 1, 1.3F * z, i == 0 ? WHITE : CLEAR, (calm ? .4F : .85F) * (1 - u)); }
        }
    }

    // ---- The middle: you from above, and round you the panes you haven't used: three, four from Level 10, six at 20

    private void wave() {
        float e = now - struck;
        if (!gone || e > 1.5F) return;
        for (int i = 0; i < 2; i++) {
            float r = c.r * .1F + (e - i * .07F) * c.r * SPEED;
            if (r < c.r * .12F) continue;
            float[][] at = poly(6, r, 0);
            for (int k = 0; k < 6; k++) for (int m = 0; m < 10; m++) {
                float[] a = at[k], b = at[(k + 1) % 6];
                float x = c.cx + Mth.lerp(m / 10F, a[0], b[0]), y = c.cy + Mth.lerp(m / 10F, a[1], b[1]), u = c.cx + Mth.lerp((m + 1) / 10F, a[0], b[0]), v = c.cy + Mth.lerp((m + 1) / 10F, a[1], b[1]);
                // The page has an edge.
                if (inside(x, y) && inside(u, v)) line(x, y, u, v, (2 - i * .7F) * z, i == 0 ? WHITE : EDGE, (calm ? .35F : .7F) * (1 - e / 1.5F));
            }
        }
    }
    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }
    private void middle(int level) {
        float r = c.r * .108F, x = c.cx, y = c.cy, f = found(now - struck - .02F);
        int rgb = mix(CLEAR, EDGE, f), n = level >= 20 ? 6 : level >= 10 ? 4 : 3;
        light.blob(x, y, r * 2, r * 2, rgb, .1F + .25F * f);
        fill(x, y, poly(6, r * 1.02F, 0), 1, NIGHT, 1);
        edge(x, y, poly(6, r * 1.02F, 0), 1, Math.max(1, r * .035F), rgb, .5F + .5F * f);
        for (int i = 0; i < n; i++) {
            float a = i / (float) n * TAU + (calm ? .3F : now * .35F), px = x + cos(a) * r * 1.3F, py = y + sin(a) * r * 1.3F, w = r * (n == 6 ? .6F : .42F);
            line(px - sin(a) * w, py + cos(a) * w, px + sin(a) * w, py - cos(a) * w, Math.max(1.4F, r * .07F), f > .5F ? CORAL : CLEAR, .95F);
        }
        // You: an outline, until you're found.
        for (int q = -1; q <= 1; q += 2) you(x + q * r * .3F, y - r * .25F, r * .075F, r * .23F, 0x966C52, f, r);
        you(x, y + r * .01F, r * .38F, r * .14F, 0x1E222C, f, r);
        you(x, y, r * .17F, r * .17F, 0x4A3022, f, r);
    }
    private void you(float x, float y, float w, float h, int rgb, float f, float r) {
        float[][] at = {{-w, -h}, {-w, h}, {w, h}, {w, -h}};
        fill(x, y, at, 1, NIGHT, 1);
        if (f > .01F) fill(x, y, at, 1, rgb, f);
        edge(x, y, at, 1, Math.max(.8F, r * .028F), CLEAR, .9F * (1 - f) + .1F);
    }
}
