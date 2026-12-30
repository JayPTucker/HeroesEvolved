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
 * Hydrokinesis's skill tree, drawn as {@code tools/effect-sketches/hydrokinesis-rework-tree.html} settled it: three dry river
 * beds at night that fill as they are learned, and you in the middle with your water round your waist, a rope of it for each size
 * it has grown to. Its idea is the power's own: pressing the middle sends the water to the end of a river, where it lies; pressing
 * it again calls it, the way home goes dark, and it comes through everything learned on the way.
 */
final class HydroCompass {
    private static final int WATER = 0x2E94BE, DEEP = 0x0C3E56, FOAM = 0xE2F5F6, PALE = 0x8ED4E6, STONE = 0x68767C, BED = 0x3E4240, NIGHT = 0x060C10, SHADE = 0x041A26;
    /** Seconds it takes to get out there, for the ground to go dark, and to come home. */
    private static final float OUT = .9F, WET = .5F, HOME = .75F;
    private static final String TWO = "hydro_endless_tide";

    private record Blade(float x, float y, float l, int rgb) {}
    /** A pebble of a bed. */
    private record Stone(float x, float y, float s, int rgb) {}
    private enum At { HOME, OUT, CALLED }
    /** One body of the water: which river it is in, and what it has been doing since when. */
    private static final class Tide { int branch; At state = At.HOME; float since = -99, was; }

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Blade> GRASS = new ArrayList<>();
    private static final List<Stone> STONES = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>(), HITS = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static final Tide[] TIDES = {new Tide(), new Tide()};
    private static String laid = "";
    private static float before, round = 1;
    private static int turn, shown;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private HydroCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { for (Tide t : TIDES) { t.state = At.HOME; t.since = -99; } HITS.clear(); }
        HydroCompass p = new HydroCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.bank();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.river(b);
        for (Tide t : TIDES) if (t.state == At.CALLED) p.dark(t);
        for (Place at : c.places()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        for (Tide t : TIDES) p.tide(t);
        for (Place at : c.places()) if (p.lit(at) > .5F) p.splash(at.x(), at.y(), p.scale(at) * 1.1F, now - HITS.getOrDefault(at.node().id(), -9F), at.radius() * 40 + at.index());
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Send it, or call it. */
    static void send() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The ground: a night bank with three dry beds in it

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private float wide(float r) { return c.r * .034F * (1 + .35F * sin(r / c.r * 9)); }
    /** A place {@code r} pixels out along a river, {@code o} to the side of its middle: none of them run straight. */
    private float[] on(int b, float r, float o) {
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), q = c.r * .018F * sin(r / c.r * 7 + BEARING[b] * 2) * smooth(c.r * .12F, c.r * .3F, r) + o;
        return new float[] {c.cx + ca * r - sa * q, c.cy + sa * r + ca * q};
    }
    private interface Width { float at(float r, float u); }
    /** A stretch of a river, {@code w} to either side. */
    private void course(int b, float r0, float r1, int rgb, float a, Width w) {
        if (r1 <= r0 || a <= .01F) return;
        int n = Math.max(3, (int) Math.ceil((r1 - r0) / (c.r * .03F)));
        float[] l = null, m = null;
        solid.color(rgb);
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, r = Mth.lerp(u, r0, r1), q = w.at(r, u);
            float[] p = on(b, r, q), s = on(b, r, -q);
            if (i > 0) { solid.tri(l[0], l[1], a, m[0], m[1], a, p[0], p[1], a); solid.tri(m[0], m[1], a, s[0], s[1], a, p[0], p[1], a); }
            l = p; m = s;
        }
    }
    private float end(int b) { return (float) c.places().stream().filter(p -> p.node().branch() == b).mapToDouble(p -> p.radius() * along(b)).max().orElse(c.r); }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GRASS.clear(); STONES.clear(); GLOW.clear();
        int blades = Math.min(700, c.width * c.height / 150);
        for (int i = 0; i < blades; i++) {
            float x = hash(i * 1.31F + 1), y = hash(i * 2.17F + 2), l = 2.5F + 3.5F * hash(i * 3.3F);
            GRASS.add(new Blade(c.left + x * c.width, c.top + y * c.height, l * z, (int) (50 + 30 * hash(i + .4F)) << 16 | (int) (92 + 30 * hash(i + .5F)) << 8 | (int) (84 + 20 * hash(i + .6F))));
        }
        for (int b = 0; b < 3; b++) {
            float far = end(b) + c.r * .02F;
            int i = 0;
            for (float r = c.r * .1F; r < far; r += c.r * .011F, i++) {
                float s = hash(i * 1.7F + b * 31);
                float[] at = on(b, r, (hash(i * 2.3F + b * 17) - .5F) * 2.5F * wide(r));
                int v = (int) (70 + 50 * hash(i * 4.1F + b));
                STONES.add(new Stone(at[0], at[1], Math.max(.5F, c.r * (.004F + .008F * s * s)), v << 16 | v + 8 << 8 | v + 8));
            }
            FRONT[b] = -1;
        }
    }
    private void bank() {
        float far = Math.max(c.width, c.height) * .62F;
        solid.blob(c.cx, c.cy, far, far, 0x16292D, .9F);
        for (Blade q : GRASS) line(solid, q.x, q.y, q.x + q.l * .4F, q.y - q.l, Math.max(.5F, .7F * z), q.rgb, .16F);
        for (int b = 0; b < 3; b++) {
            float to = end(b) + c.r * .03F;
            float[] by = {2.1F, 1.6F, 1.18F};
            int[] rgb = {NIGHT, mix(BED, NIGHT, .35F), mix(BED, NIGHT, .12F)};
            for (int i = 0; i < 3; i++) { float k = by[i]; course(b, c.r * .08F, to, rgb[i], i == 0 ? .75F : 1, (r, u) -> wide(r) * k * (u > .97F ? .6F : 1)); }
        }
        for (Stone q : STONES) { solid.disc(q.x, q.y + q.s * .35F, q.s * 1.15F, NIGHT, .5F); solid.disc(q.x, q.y, q.s, q.rgb, .8F); }
    }

    // ---- What moves

    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    private float scale(Place p) { return c.unit() * size(p.node()) * .86F; }
    private float inner() { return c.r * .11F; }
    private boolean live(int b) { return FRONT[b] > c.r * .16F; }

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
        shown = learned.contains(TWO) ? 2 : 1;
        if (pressed) { pressed = false; press(); }
        for (Tide t : TIDES) {
            if (t.state == At.HOME) continue;
            float r = where(t), lo = Math.min(r, t.was), hi = Math.max(r, t.was);
            // Everything learned on its way splashes as it goes through.
            if (way(t) != 0) for (Place p : c.places()) {
                float at = p.radius() * along(t.branch);
                if (p.node().branch() == t.branch && learned.contains(p.node().id()) && at >= lo - 1 && at <= hi + 1 && now - HITS.getOrDefault(p.node().id(), -9F) > .5F) HITS.put(p.node().id(), now);
            }
            t.was = r;
            if (t.state == At.CALLED && now - t.since > WET + HOME) { t.state = At.HOME; t.since = now; }
        }
        boolean bare = true;
        for (int i = 0; i < shown; i++) bare &= TIDES[i].state != At.HOME;
        round += ((bare ? 0 : 1) - round) * Math.min(1, dt * 9);
    }
    private void press() {
        boolean called = false;
        for (Tide t : TIDES) if (t.state == At.OUT && now - t.since > OUT) { t.state = At.CALLED; t.since = now; called = true; }
        if (called) return;
        for (Tide t : TIDES) if (t.state != At.HOME) return;
        List<Integer> rivers = new ArrayList<>();
        for (int b = 0; b < 3; b++) if (live(b)) rivers.add(b);
        if (rivers.isEmpty()) return;
        int first = turn++ % rivers.size();
        for (int i = 0; i < Math.min(shown, rivers.size()); i++) {
            Tide t = TIDES[i];
            t.branch = rivers.get((first + i) % rivers.size()); t.state = At.OUT; t.since = now; t.was = inner();
        }
    }
    /** How far out it is. */
    private float where(Tide t) {
        float far = Math.max(inner(), FRONT[t.branch]), e = now - t.since;
        if (t.state == At.OUT) return Mth.lerp(smooth(0, OUT, e), inner(), far);
        return Mth.lerp((float) Math.pow(Math.clamp((e - WET) / HOME, 0F, 1F), 1.6), far, inner());
    }
    /** Which way it is going: 1 out, -1 home, 0 lying there. */
    private int way(Tide t) { float e = now - t.since; return t.state == At.OUT ? e < OUT ? 1 : 0 : e > WET ? -1 : 0; }

    // ---- Water

    private void gleam(float x, float y, float r, float a, int rgb) { if (a > .01F) light.blob(x, y, r, r, rgb, a); }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        if (a <= .01F) return;
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F, ex = dx / l * w * .2F, ey = dy / l * w * .2F;
        x0 -= ex; y0 -= ey; x1 += ex; y1 += ey;
        on.color(rgb);
        on.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        on.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    /** Part of a round line. */
    private void arc(float x, float y, float r, float from, float to, float w, int rgb, float a) {
        int n = Math.max(4, (int) (Math.abs(to - from) / TAU * 28));
        for (int i = 0; i < n; i++) {
            float g = Mth.lerp(i / (float) n, from, to), h = Mth.lerp((i + 1F) / n, from, to);
            line(solid, x + cos(g) * r, y + sin(g) * r, x + cos(h) * r, y + sin(h) * r, w, rgb, a);
        }
    }
    private void ring(float x, float y, float r, float w, int rgb, float a) { arc(x, y, r, 0, TAU, w, rgb, a); }

    private void river(int b) {
        float far = FRONT[b], r0 = c.r * .09F;
        if (far < c.r * .13F) return;
        Width w = (r, u) -> wide(r) * 1.12F * Math.min(1, (1 - u) * 9 + .25F) * (1 + (calm ? 0 : .07F * sin(r / c.r * 40 - now * 3)));
        float lip = Math.max(.6F, c.r * .006F);
        course(b, r0, far + lip, mix(DEEP, PALE, .6F), 1, (r, u) -> w.at(r, u) + lip);
        course(b, r0, far, mix(DEEP, WATER, .35F), 1, w);
        // It runs outward, in long strokes of a lighter blue.
        for (int i = 0; i < 16; i++) {
            float f = ((calm ? .4F : now * .09F) + hash(i * 3.7F + b)) % 1, r = r0 + (far - r0) * f, l = Math.min(c.r * .07F, far - r), o = (hash(i * 5.3F + b) - .5F) * 1.5F * wide(r);
            if (l < 2) continue;
            float[] p = on(b, r, o), m = on(b, r + l * .5F, o * .8F), q = on(b, r + l, o);
            float a = .75F * sin(f * (float) Math.PI), t = Math.max(.6F, c.r * .006F);
            int rgb = i % 3 != 0 ? WATER : PALE;
            line(solid, p[0], p[1], m[0], m[1], t, rgb, a); line(solid, m[0], m[1], q[0], q[1], t, rgb, a);
        }
    }
    /** The way home, gone dark before it comes. */
    private void dark(Tide t) {
        float e = now - t.since;
        if (e > WET) return;
        float k = smooth(0, WET * .6F, e), r = where(t);
        course(t.branch, c.r * .09F, r, SHADE, .78F * k, (q, u) -> wide(q) * 1.5F);
        for (int side = -1; side <= 1; side += 2) for (float q = c.r * .1F; q < r; q += c.r * .04F) {
            float[] a = on(t.branch, q, side * wide(q) * 1.5F), b = on(t.branch, q + c.r * .02F, side * wide(q + c.r * .02F) * 1.5F);
            line(solid, a[0], a[1], b[0], b[1], z, FOAM, .75F * k);
        }
    }
    private void tide(Tide t) {
        if (t.state == At.HOME) return;
        float r = where(t), s = c.r * .062F;
        int b = t.branch, d = way(t);
        float[] at = on(b, r, 0);
        if (d == 0) {
            // It lies there and waits, breathing.
            float q = s * (1 + (t.state == At.CALLED ? .25F * sin((now - t.since) / WET * (float) Math.PI) : 0)), tilt = calm ? 0 : now * 2.4F;
            gleam(at[0], at[1], q * 2.2F, .3F, WATER);
            lump(at[0], at[1], q * 1.12F, FOAM, .9F, tilt); lump(at[0], at[1], q, mix(WATER, DEEP, .45F), 1, tilt); lump(at[0] - q * .12F, at[1] - q * .16F, q * .66F, mix(WATER, PALE, .2F), 1, tilt);
            arc(at[0], at[1], q * .5F, 3.5F, 4.7F, Math.max(.7F, q * .1F), FOAM, .8F);
            for (int i = 0; i < 2; i++) { float f = ((calm ? .4F : now * .5F) + i / 2F) % 1; ring(at[0], at[1], q * (1.1F + .7F * f), .9F * z, PALE, .6F * (1 - f)); }
            return;
        }
        // Moving, it is a wave: a body that swells toward the front, and a curved lip of foam on it.
        float tail = r - d * c.r * .2F, lo = Math.max(c.r * .09F, Math.min(r, tail)), hi = Math.max(Math.max(r, tail), lo + 1);
        course(b, lo, hi, WATER, .96F, (q, u) -> { float v = d > 0 ? u : 1 - u; return s * .95F * sin(Math.min(1, v * 1.02F) * 1.75F) * (.2F + .8F * v); });
        gleam(at[0], at[1], s * 2.4F, .35F, PALE);
        float[] back = {.6F, .32F, 0}, thick = {.18F, .2F, .34F};
        int[] rgb = {mix(WATER, DEEP, .4F), PALE, FOAM};
        for (int i = 0; i < 3; i++) {
            float[] was = null;
            for (int j = -5; j <= 5; j++) {
                float v = j / 5F, q = r + d * s * (.55F - back[i] - .75F * v * v + (calm ? 0 : .07F * sin(j * 3 + now * 14)));
                float[] p = on(b, q, v * s * (1.2F - back[i] * .4F));
                if (was != null) line(solid, was[0], was[1], p[0], p[1], s * thick[i] * (1 - .5F * Math.abs(v)), rgb[i], 1);
                was = p;
            }
        }
        for (int i = 0; i < 7; i++) {
            float f = ((calm ? .4F : now * 3) + hash(i * 1.9F)) % 1;
            float[] p = on(b, r + d * s * (.7F + .9F * f), (hash(i * 4.7F) - .5F) * 2.4F * s);
            solid.disc(p[0], p[1], s * .09F * (1 - f) + .35F, FOAM, 1 - f);
        }
    }
    /** A round of water, never quite still. */
    private void lump(float x, float y, float r, int rgb, float a, float tilt) {
        solid.color(rgb);
        float lx = 0, ly = 0;
        for (int i = 0; i <= 20; i++) {
            float g = i / 20F * TAU, q = r * (1 + .035F * sin(tilt + g * 3) + .025F * sin(-tilt * .8F + g * 5)), px = x + cos(g) * q, py = y + sin(g) * q;
            if (i > 0) solid.tri(x, y, a, lx, ly, a, px, py, a);
            lx = px; ly = py;
        }
    }
    /** What a hit throws up: a crown with rounded teeth, a ring running out, and drops. */
    private void splash(float x, float y, float s, float e, float seed) {
        if (e < 0 || e > .9F) return;
        float q = 1 - Math.min(1, e / .5F), k = 1 - q * q * q, a = (1 - smooth(.35F, .9F, e)) * (calm ? .6F : 1);
        ring(x, y, s * (1.2F + 3.4F * k), (1.6F * a + .3F) * z, FOAM, .7F * a);
        float[] rim = null;
        for (int i = 0; i <= 28; i++) {
            float g = i / 28F * TAU + seed, far = s * (1 + 1.5F * k) * (1 + .16F * sin(g * 7)), px = x + cos(g) * far, py = y + sin(g) * far;
            if (rim != null) {
                solid.color(mix(WATER, FOAM, .35F));
                float in = .55F, x0 = x + (rim[0] - x) * in, y0 = y + (rim[1] - y) * in, x1 = x + (px - x) * in, y1 = y + (py - y) * in;
                solid.tri(rim[0], rim[1], .7F * a, x0, y0, 0, px, py, .7F * a); solid.tri(x0, y0, 0, x1, y1, 0, px, py, .7F * a);
                line(solid, rim[0], rim[1], px, py, 1.3F * z, FOAM, a);
            }
            rim = new float[] {px, py};
        }
        for (int i = 0; i < 9; i++) {
            float g = hash(seed + i) * TAU, r = s * (1.5F + 3.6F * k * (.5F + .5F * hash(seed + i + 9)));
            solid.disc(x + cos(g) * r, y + sin(g) * r - s * 1.5F * sin(Math.min(1, e / .8F) * (float) Math.PI), s * .17F * a + .3F, FOAM, a);
        }
    }

    // ---- A node: a pool the river fills

    /** What ties a node off to one side to its river: a side stream. Two evolutions share a fork, and only one side ever runs. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca;
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float root = r - c.r * .075F, mx = c.cx + ca * root - sa * o * .9F, my = c.cy + sa * root + ca * o * .9F, l = lit(p);
        float[] from = on(b, root, 0), w = {5.4F, 3.9F, 3.4F, .8F}, a = {.8F, 1, l, .75F * l};
        int[] rgb = {NIGHT, mix(BED, NIGHT, .1F), mix(DEEP, WATER, .5F), PALE};
        for (int pass = 0; pass < 4; pass++) {
            if (a[pass] <= .02F) continue;
            float lx = from[0], ly = from[1];
            for (int i = 1; i <= 10; i++) {
                float k = i / 10F, u = 1 - k, px = u * u * from[0] + 2 * u * k * mx + k * k * p.x(), py = u * u * from[1] + 2 * u * k * my + k * k * p.y();
                // The light on it runs outward too.
                if (pass < 3 || ((calm ? 0 : now * 2.2F) - k * 2 + 90) % 1 < .55F) line(solid, lx, ly, px, py, w[pass] * z, rgb[pass], a[pass]);
                lx = px; ly = py;
            }
        }
    }
    private void shape(SkillCatalog.Node n, float x, float y, float s, int rgb, float a) {
        if (!n.active()) { solid.disc(x, y, s * (n.capstone() ? 1.35F : 1.05F), rgb, a); return; }
        float q = s * 1.42F;
        solid.color(rgb);
        solid.tri(x - q, y, a, x, y - q, a, x + q, y, a); solid.tri(x - q, y, a, x + q, y, a, x, y + q, a);
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY;
        float x = p.x(), y = p.y(), l = lit(p), s = scale(p), seed = p.radius() * 60 + p.index() * 7;
        int edge = mix(ready ? mix(STONE, FOAM, .55F) : is == State.WAITING ? STONE : mix(STONE, NIGHT, .3F), FOAM, l);
        if (picked) gleam(x, y, s * 4.2F, .5F, PALE);
        gleam(x, y, s * 3.2F, .22F * l, WATER);
        if (n.signature()) serpent(x, y, s * .74F, l, edge);
        else {
            shape(n, x, y, s * 1.42F, NIGHT, .92F);
            shape(n, x, y, s * 1.12F, edge, 1);
            shape(n, x, y, s * .88F, mix(0x2C363A, WATER, l), 1);
            float t = Math.max(.7F, s * .2F), turning = calm ? 0 : now * 1.5F + seed;
            if (n.capstone()) {
                // A whirlpool.
                if (l > .05F) for (int j = 0; j < 30; j++) {
                    float q = s * 1.05F * (1 - j / 32F), v = s * 1.05F * (1 - (j + 1) / 32F), g = turning + j * .32F, h = g + .32F;
                    line(solid, x + cos(g) * q, y + sin(g) * q, x + cos(h) * v, y + sin(h) * v, t, FOAM, .85F * l);
                }
                if (l < .95F) ring(x, y, s * .7F, t, edge, 1 - l);
            } else if (l > .05F) arc(x, y, s * .5F, turning, turning + 2.4F, t, FOAM, .85F * l);
        }
        // The water could be let in now: a ripple goes out from it.
        if (ready) for (int i = 0; i < 2; i++) { float f = calm ? .35F + i * .4F : (now * .55F + i / 2F) % 1; ring(x, y, s * (1.5F + 1.2F * f), 1.2F * z, PALE, .95F * (1 - f)); }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) splash(x, y, s * 1.3F, now - r.at(), seed);
    }
    /** Leviathan: a serpent's neck and head, looking out along the river. */
    private void serpent(float x, float y, float s, float l, int edge) {
        float k = s * 1.15F, sway = calm ? 0 : sin(now * 1.8F) * k * .12F * l;
        solid.disc(x, y, s * 1.95F, edge, 1); solid.disc(x, y, s * 1.7F, NIGHT, 1);
        int body = mix(0x54606A, WATER, l);
        for (int pass = 0; pass < 2; pass++) {
            float lx = 0, ly = 0;
            for (int i = 0; i <= 16; i++) {
                float t = i / 16F, u = 1 - t;
                float px = x + u * u * u * -.9F * k + 3 * u * u * t * 1.3F * k + 3 * u * t * t * (-1.5F * k + sway) + t * t * t * sway;
                float py = y + u * u * u * 1.2F * k + 3 * u * u * t * 1.1F * k + 3 * u * t * t * -.2F * k + t * t * t * -.75F * k;
                if (i > 0) line(solid, lx, ly, px, py, pass == 0 ? k * .52F : k * .11F, pass == 0 ? body : FOAM, pass == 0 ? 1 : .8F * l);
                lx = px; ly = py;
            }
        }
        float hx = x + sway, hy = y - k * .75F;
        solid.color(body);
        // The brow and upper jaw, and the lower one hanging open.
        solid.tri(hx - k * .45F, hy - k * .3F, 1, hx + k * .3F, hy - k * .46F, 1, hx + k * 1.1F, hy - k * .08F, 1);
        solid.tri(hx - k * .45F, hy - k * .3F, 1, hx + k * 1.1F, hy - k * .08F, 1, hx + k * .3F, hy + k * .1F, 1);
        solid.tri(hx - k * .45F, hy - k * .3F, 1, hx + k * .3F, hy + k * .1F, 1, hx - k * .35F, hy + k * .28F, 1);
        solid.tri(hx - k * .35F, hy + k * .28F, 1, hx + k * .3F, hy + k * .06F, 1, hx + k * .9F, hy + k * .38F, 1);
        solid.disc(hx + k * .22F, hy - k * .2F, k * .12F, l > .5F ? FOAM : NIGHT, 1);
    }

    // ---- The middle: you from above, and your water

    private void middle(int level) {
        float r = c.r * .108F, x = c.cx, y = c.cy;
        solid.disc(x, y, r * 1.1F, mix(STONE, PALE, .2F + .7F * round), 1); solid.disc(x, y, r * 1.01F, mix(DEEP, NIGHT, .45F), 1);
        for (Tide t : TIDES) if (t.state == At.HOME && t.since > 0) splash(x, y, r * .5F, now - t.since, 1);
        box(x, y, r * .46F, r * .19F, 0x202C38); box(x, y, r * .21F, r * .21F, 0x583C2C);
        if (round < .03F) return;
        int ropes = level >= 20 ? 3 : level >= 10 ? 2 : 1;
        for (int i = 0; i < ropes; i++) {
            float q = r * (.66F + .1F * i) * (1.35F - .35F * round), a = (calm ? 0 : now * (1.1F + .2F * i) * (i % 2 == 0 ? 1 : -1)) + i * 2;
            float[] w = {.17F, .125F, .035F};
            int[] rgb = {DEEP, WATER, FOAM};
            for (int pass = 0; pass < 3; pass++) {
                float lx = 0, ly = 0;
                for (int j = 0; j <= 36; j++) {
                    float g = a + j / 36F * 5.5F, far = q + r * .05F * sin(j * .6F + (calm ? 0 : now * 3)) - (pass == 2 ? r * .03F : 0), px = x + cos(g) * far, py = y + sin(g) * far * .86F;
                    if (j > 0) line(solid, lx, ly, px, py, r * w[pass], rgb[pass], round);
                    lx = px; ly = py;
                }
            }
        }
        // By Level 20 there are fish in it.
        if (level >= 20) for (int i = 0; i < 3; i++) {
            float g = (calm ? 0 : now * 1.3F) + i * 2.1F, fx = x + cos(g) * r * .78F, fy = y + sin(g) * r * .67F, dx = -sin(g) * r, dy = cos(g) * r * .86F, nx = cos(g) * r, ny = sin(g) * r;
            solid.color(FOAM);
            solid.tri(fx + dx * .12F, fy + dy * .12F, round, fx + nx * .05F, fy + ny * .05F, round, fx - nx * .05F, fy - ny * .05F, round);
            solid.tri(fx + nx * .05F, fy + ny * .05F, round, fx - dx * .08F, fy - dy * .08F, round, fx - nx * .05F, fy - ny * .05F, round);
            solid.tri(fx - dx * .06F, fy - dy * .06F, round, fx - dx * .15F + nx * .05F, fy - dy * .15F + ny * .05F, round, fx - dx * .15F - nx * .05F, fy - dy * .15F - ny * .05F, round);
        }
    }
    private void box(float x, float y, float w, float h, int rgb) {
        solid.color(rgb);
        solid.tri(x - w, y - h, 1, x + w, y - h, 1, x + w, y + h, 1); solid.tri(x - w, y - h, 1, x + w, y + h, 1, x - w, y + h, 1);
    }
}
