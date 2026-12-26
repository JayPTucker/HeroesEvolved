package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.flight.FlightGeometry;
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
 * Flight's skill tree, drawn as {@code tools/effect-sketches/flight-rework-tree.html} settled it: fields and a river seen from a long way
 * up at last light, with two long lines off your boots along every branch you have opened. Everything learned is up there with you, over
 * its own shadow. Its idea is the power's own: press the middle and you all fold, and come down, the nearest first, and slate turns to
 * gold; press again and you all climb.
 */
final class FlightCompass {
    private static final int CLOUD = 0xF4F1EA, SLATE = 0x7F93AD, SUN = 0xF2B84B, HOT = 0xFFE2A0, NIGHT = 0x090C12, LAND = 0x1E282E;
    private static final int[] FIELDS = {0x22302A, 0x2C3226, 0x1C2A2C, 0x343026, 0x1E2C24};
    /** How much of the tree a fold crosses in a second. */
    private static final float SPEED = 1.5F;

    /** A stretch of the land: its corners, clipped to the page, and its colour. */
    private record Patch(float x0, float y0, float x1, float y1, int rgb) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Patch> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean gone, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private FlightCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { gone = false; struck = -99; }
        FlightCompass p = new FlightCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.track(b);
        for (Place at : c.places()) p.shadow(at);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Fold, and all of it comes down; press again, and it climbs. */
    static void fold() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The land, a long way down: fields, woods, a road and a river

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    /** How far a branch has bent off the straight, this far out. */
    private float bow(int b, float r) { return sin((r / c.r - .1F) * 6.4F + BEARING[b] * 2) * c.r * .026F * smooth(c.r * .1F, c.r * .28F, r); }
    private float[] on(int b, float r, float o) {
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), q = bow(b, r) + o;
        return new float[] {c.cx + ca * r - sa * q, c.cy + sa * r + ca * q};
    }
    /** A line along a branch, {@code o} off its middle. */
    private void run(int b, float r0, float r1, float o, float w, int rgb, float a) {
        if (r1 <= r0 || a <= .01F) return;
        int n = Math.max(2, (int) Math.ceil((r1 - r0) / (c.r * .025F)));
        float[] l = on(b, r0, o);
        for (int i = 1; i <= n; i++) { float[] p = on(b, Mth.lerp(i / (float) n, r0, r1), o); line(l[0], l[1], p[0], p[1], w, rgb, a); l = p; }
    }
    private float end(int b) { return (float) c.places().stream().filter(p -> p.node().branch() == b).mapToDouble(p -> p.radius() * along(b)).max().orElse(c.r); }

    private void patch(float x0, float y0, float x1, float y1, int rgb) {
        x0 = Math.max(x0, c.left); y0 = Math.max(y0, c.top); x1 = Math.min(x1, c.left + c.width); y1 = Math.min(y1, c.top + c.height);
        if (x1 > x0 && y1 > y0) GROUND.add(new Patch(x0, y0, x1, y1, rgb));
    }
    /** Darker the further out it is. */
    private int dusk(int rgb, float x, float y) { return mix(rgb, NIGHT, .1F + .6F * Math.min(1, (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * 1.7F))); }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        float w = Math.max(20, c.r * .15F), h = w * .72F;
        for (int i = -1; i * w < c.width + w; i++) for (int j = 0; j * h < c.height + h; j++) {
            float x = c.left + i * w + (j % 2 == 0 ? 0 : w * .4F), y = c.top + j * h, v = hash(i * 3.7F + j * 17.1F);
            int rgb = dusk(mix(FIELDS[(int) (v * 4.99F)], NIGHT, .2F * hash(j * 5.3F + i)), x + w / 2, y + h / 2);
            patch(x, y, x + w - .7F, y + h - .7F, rgb);
            boolean across = hash(i * 9.1F + j * 2.3F) > .5F;
            if (v > .35F) for (int k = 1; k < 6; k++) {
                if (across) patch(x + 1, y + h * k / 6, x + w - 2, y + h * k / 6 + .5F, mix(rgb, CLOUD, .06F));
                else patch(x + w * k / 6, y + 1, x + w * k / 6 + .5F, y + h - 2, mix(rgb, CLOUD, .06F));
            } else if (v < .13F) for (int k = 0; k < 12; k++) {
                float tx = x + hash(k * 3.1F + i + j) * w * .9F, ty = y + hash(k * 7.7F + i * 2 + j) * h * .85F, s = w * .1F;
                patch(tx, ty, tx + s, ty + s, mix(dusk(0x18281E, x, y), NIGHT, .4F * hash(k + i * 5F)));
            }
        }
        wind(1, .66F, c.r * .03F, 0x2C4256); wind(4, .3F, Math.max(1, c.r * .008F), 0x544E42);
        java.util.Arrays.fill(FRONT, -1);
    }
    /** A river or a road, right across the page. */
    private void wind(float seed, float from, float w, int rgb) {
        for (int pass = 0; pass < 2; pass++) for (float x = c.left; x < c.left + c.width; x += 2) {
            float i = 60 * (x - c.left) / c.width, y = c.top + from * c.height + sin(i * .17F + seed) * c.height * .09F + sin(i * .41F + seed * 2) * c.height * .03F, q = pass == 0 ? w * .85F : w * .5F;
            int at = dusk(rgb, x, y);
            patch(x, y - q, x + 2, y + q, pass == 0 ? mix(at, NIGHT, .55F) : at);
        }
    }
    private void ground() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        for (Patch p : GROUND) { solid.color(p.rgb); rect(p.x0, p.y0, p.x1, p.y1); }
        // Where each branch would go, before anybody has flown it.
        for (int b = 0; b < 3; b++) for (float r = c.r * .1F, far = end(b); r < far; r += c.r * .028F) run(b, r, Math.min(far, r + c.r * .012F), 0, .8F * z, SLATE, .4F);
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
    /** Since the crack got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .1F; }

    /** How high something is flying, this long since the fold got to it: 1 all the way up, 0 on the ground. */
    private float height(float e) { return gone ? e < 0 ? 1 : 1 - Math.min(1, e / .32F * (e / .32F)) : e < 0 ? 0 : smooth(0, .8F, e); }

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
    /** A pair of wings from above: each corner of it is bent between three points. */
    private static float[][] wings(float s) {
        float[][] by = {{-1.5F, .5F}, {-.55F, -1.35F}, {0, -.75F}, {.55F, -1.35F}, {1.5F, .5F}, {.6F, .05F}, {0, 1.05F}, {-.6F, .05F}, {-1.5F, .5F}}, out = new float[24][];
        for (int i = 0; i < 24; i++) {
            float v = i % 6 / 6F, u = 1 - v; int q = i / 6 * 2;
            out[i] = new float[] {s * (u * u * by[q][0] + 2 * u * v * by[q + 1][0] + v * v * by[q + 2][0]), s * (u * u * by[q][1] + 2 * u * v * by[q + 1][1] + v * v * by[q + 2][1])};
        }
        return out;
    }
    /** The outline of a node, by its kind. Nothing here has a corner but where two curves meet. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (n.active() && !n.signature()) return wings(s * 1.05F);
        if (!n.evolution()) return poly(24, s * (n.capstone() || n.signature() ? 1.2F : 1), 0);
        // Half a round one: its other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca;
        boolean side = CompassTree.side(n.branch());
        float from = side ? off * ca < 0 ? (float) Math.PI : 0 : -off * sa < 0 ? (float) Math.PI / 2 : -(float) Math.PI / 2;
        float[][] out = new float[14][];
        for (int i = 0; i < 14; i++) { float g = from + i / 13F * (float) Math.PI; out[i] = new float[] {cos(g) * s * 1.2F, sin(g) * s * 1.2F}; }
        return out;
    }

    /** What ties a node to its branch: one long line, peeling off it. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float[] from = on(b, r - c.r * .055F, 0);
        float mx = from[0] + ca * c.r * .05F, my = from[1] + sa * c.r * .05F;
        for (int pass = 0; pass < 3; pass++) {
            float far = pass == 0 ? 1 : l, x = from[0], y = from[1];
            for (int i = 1; i <= 12 && far > .02F; i++) {
                float v = i / 12F * far, u = 1 - v, nx = u * u * from[0] + 2 * v * u * mx + v * v * p.x(), ny = u * u * from[1] + 2 * v * u * my + v * v * p.y();
                line(x, y, nx, ny, (pass == 0 ? .8F : pass == 1 ? 3.2F : 1.5F) * z, pass == 1 ? NIGHT : pass == 2 && gone && since(p.x(), p.y()) > 0 ? SUN : SLATE, pass == 0 ? .35F : pass == 1 ? .6F : .95F);
                x = nx; y = ny;
            }
        }
    }
    /** Two lines off your boots, as far out as you've been. Slate while you're up, gold when it's spent. */
    private void track(int b) {
        float far = FRONT[b], r0 = c.r * .1F, w = c.r * .012F + (calm ? 0 : sin(now * 1.6F + BEARING[b]) * c.r * .0025F);
        if (far < c.r * .13F) return;
        float e = now - struck, f = c.r * .1F + e * c.r * SPEED * (CompassTree.side(b) ? 1.2F : 1), cut = Math.clamp(f, r0, far);
        for (int s = -1; s <= 1; s += 2) {
            run(b, r0, far, s * w, Math.max(2.2F, c.r * .014F), NIGHT, .6F);
            run(b, r0, cut, s * w, Math.max(1.1F, c.r * .0068F), gone ? SUN : SLATE, .95F);
            run(b, cut, far, s * w, Math.max(1.1F, c.r * .0068F), gone ? SLATE : SUN, .95F);
        }
        if (e < 1.4F && f < far) run(b, Math.max(r0, f - c.r * .13F), f, 0, Math.max(1.6F, c.r * .012F), gone ? HOT : CLOUD, calm ? .5F : .95F);
    }

    // ---- What's up there with you

    private float tall(Place p) { return scale(p) * (p.node().capstone() || p.node().signature() ? 1.9F : 1.5F); }
    private void shadow(Place p) {
        float l = lit(p);
        if (l < .01F) return;
        float d = tall(p) * height(since(p.x(), p.y())) * l;
        fill(p.x() + d * .85F, p.y() + d, shape(p, scale(p) * .8F), 1, NIGHT, .6F);
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, big = n.capstone() || n.signature();
        float l = lit(p), s = scale(p), e = since(p.x(), p.y()), h = height(e), x = p.x(), y = p.y() + (calm ? 0 : sin(now * 1.1F + x) * .8F * h * l);
        if (picked) light.blob(x, y, s * 4, s * 4, SLATE, .5F);
        if (l < .99F) {
            float[][] at = shape(p, s * .85F);
            fill(x, y, at, 1, far ? mix(LAND, NIGHT, .4F) : mix(LAND, SLATE, .18F), 1);
            edge(x, y, at, 1, 1 * z, far ? mix(SLATE, NIGHT, .45F) : mix(SLATE, CLOUD, .1F), 1);
        }
        if (l > .01F) {
            float q = s * (.45F + .55F * l) * (.78F + .22F * h);
            int body = mix(SUN, SLATE, h), top = mix(mix(SUN, CLOUD, .35F), CLOUD, h);
            // A little cloud caught round it while it's up.
            if (h > .4F && !n.evolution()) for (int i = 0, many = big ? 9 : 6; i < many; i++) {
                float g = i / (float) many * TAU + x, r = q * (n.active() ? 1.15F : 1);
                fill(x + cos(g) * r, y + sin(g) * r * .85F, poly(10, q * .62F, 0), 1, CLOUD, .13F * h * l);
            }
            float[][] at = shape(p, q);
            // Lit from above.
            for (int i = 0; i < at.length; i++) {
                float[] m = at[i], k = at[(i + 1) % at.length];
                solid.color(mix(top, mix(body, NIGHT, .12F), Math.clamp(.5F + (m[1] + k[1]) / (3.4F * q), 0, 1)));
                solid.tri(x, y, l, x + m[0], y + m[1], l, x + k[0], y + k[1], l);
            }
            edge(x, y, at, 1, 1 * z, mix(body, CLOUD, .55F), l);
            if (n.capstone()) for (float r : new float[] {1.55F, .6F}) arc(x, y, q * r, 0, TAU, q * .17F, mix(SUN, SLATE, h * .4F), l);
            if (n.signature()) for (int a = 0; a < 3; a++) {
                float px = x, py = y;
                for (int i = 1; i <= 12; i++) { float u = i / 12F, g = a / 3F * TAU + u * 2.6F + (calm ? 0 : now * 1.6F), r = q * .95F * u, nx = x + cos(g) * r, ny = y + sin(g) * r; line(px, py, nx, ny, q * .15F, mix(body, NIGHT, .35F), l); px = nx; py = ny; }
            }
            if (gone && e > .3F && e < 1.1F) {
                float u = (e - .3F) / .8F, r = s * (.8F + 3.2F * (1 - (1 - u) * (1 - u) * (1 - u)));
                arc(p.x(), p.y(), r, 0, TAU, 1.6F * z, SUN, (calm ? .5F : 1) * (1 - u));
                for (int i = 0; i < 6; i++) { float g = i / 6F * TAU + p.y(); arc(p.x(), p.y(), r * .8F, g, g + .6F, z, CLOUD, .8F * (1 - u)); }
            }
            if (gone && e > 0 && e < .34F) { float u = e / .34F, d = tall(p); line(p.x(), p.y(), p.x() - d * 1.5F * u, p.y() - d * 1.8F * u, s * .5F * (1 - .5F * u), SUN, .9F); }
        }
        // You could have this one now: warm air goes round it.
        if (ready) for (int i = 0; i < 3; i++) { float g = i / 3F * TAU + (calm ? 0 : now * 1.4F); arc(x, y, s * 1.7F, g, g + 1.35F, 1.2F * z, CLOUD, calm ? .9F : .7F + .3F * sin(now * 3 + x)); }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            if (t >= 0 && t < .6F) arc(x, y, s * (1 + 2.6F * t / .6F), 0, TAU, 1.3F * z, CLOUD, (calm ? .4F : .8F) * (1 - t / .6F));
        }
    }

    // ---- The middle: you from above, a long way up, with your shadow on the fields, and a pair of ribbons for every ten Levels

    private void middle(int level) {
        float r = c.r * .108F, h = height(now - struck), k = .72F + .28F * h, bob = calm ? 0 : sin(now * 1.3F) * r * .03F * h, e = now - struck;
        int rgb = gone ? SUN : SLATE;
        light.blob(c.cx, c.cy, r * 1.5F, r * 1.5F, rgb, .42F);
        arc(c.cx, c.cy, r * 1.05F, 0, TAU, Math.max(1, r * .05F), rgb, .95F);
        you(c.cx + r * .55F * h, c.cy + r * .62F * h, r * .62F, h, true);
        for (int i = 0, n = FlightGeometry.ribbons(level) / 2; i < n; i++) for (int q = -1; q <= 1; q += 2) {
            float x = c.cx + k * q * r * (i == 0 ? .1F : i == 1 ? .62F * (.3F + .7F * h) : .2F), y = c.cy + bob + k * r * (i == 0 ? .76F : i == 1 ? .1F : -.1F), px = x, py = y;
            for (int j = 1; j <= 8; j++) { float nx = x + (calm ? 0 : sin(j * .7F - now * 4 + i) * r * .005F * j), ny = y + j * r * .085F; line(px, py, nx, ny, Math.max(.7F, r * .035F), gone ? SUN : CLOUD, .8F); px = nx; py = ny; }
        }
        you(c.cx, c.cy + bob, r * k, h, false);
        if (e < 1.5F) arc(c.cx, c.cy, c.r * .1F + e * c.r * SPEED * .6F, 0, TAU, 1.4F * z, gone ? SUN : CLOUD, (calm ? .2F : .5F) * (1 - e / 1.5F));
    }
    private void you(float x, float y, float r, float h, boolean dark) {
        float arm = .35F + 1.05F * h;
        for (int q = -1; q <= 1; q += 2) {
            box(x + q * r * .17F, y - r * .2F, -q * arm, 0, r * .3F, r * .075F, r * .3F, dark ? NIGHT : 0x966C52, dark);
            box(x, y, 0, q * r * .1F, r * .5F, r * .075F, r * .28F, dark ? NIGHT : 0x161920, dark);
        }
        box(x, y, 0, 0, r * .01F, r * .19F, r * .28F, dark ? NIGHT : 0x242A3A, dark);
        box(x, y, 0, 0, -r * .39F, r * .16F, r * .16F, dark ? NIGHT : 0x4A3022, dark);
    }
    /** A box {@code mx}, {@code my} from a joint, turned about it. */
    private void box(float x, float y, float turn, float mx, float my, float w, float h, int rgb, boolean dark) {
        float ca = cos(turn), sa = sin(turn), a = dark ? .55F : 1;
        float[][] p = {{mx - w, my - h}, {mx + w, my - h}, {mx + w, my + h}, {mx - w, my + h}};
        for (float[] q : p) { float px = q[0], py = q[1]; q[0] = x + px * ca - py * sa; q[1] = y + px * sa + py * ca; }
        solid.color(rgb);
        solid.tri(p[0][0], p[0][1], a, p[1][0], p[1][1], a, p[2][0], p[2][1], a); solid.tri(p[0][0], p[0][1], a, p[2][0], p[2][1], a, p[3][0], p[3][1], a);
    }
}
