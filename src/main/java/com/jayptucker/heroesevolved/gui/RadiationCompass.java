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
 * Induced Radioactivity's skill tree, drawn as {@code tools/effect-sketches/radioactivity-rework-tree.html} settled it: the lid of a
 * reactor from straight above, rows of square caps with three channels cut through them, lit as far out as you have been. Everything
 * learned is a rod of it standing in there. Its idea is the power's own: press the middle and all of it goes, and whoever's nearest gets
 * the worst of it, five and then one less and one less, in green; press again and it is all yours.
 */
final class RadiationCompass {
    private static final int WHITE = 0xFFF4DE, CORE = 0xFF8A2A, EMBER = 0xC44A14, SICK = 0xA9D63A, NIGHT = 0x0B0806, PLATE = 0x2C241F;
    /** How much of the tree a vent crosses in a second. */
    private static final float SPEED = 1.15F;

    /** Something flat on the lid: its corners, clipped to the page, and its colour. */
    private record Cap(float x0, float y0, float x1, float y1, int rgb) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Cap> GROUND = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean gone, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private RadiationCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { gone = false; struck = -99; }
        RadiationCompass p = new RadiationCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.track(b);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.wave();
        p.middle(level);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Let it out, and it is all theirs; press again, and it is all yours. */
    static void vent() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The lid: rows of square caps, a few of them with a ring cut in, and three circles right round it

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    /** How far a channel has bent off the straight, this far out. */
    private float bow(int b, float r) { return sin((r / c.r - .1F) * 5.2F + BEARING[b] * 3) * c.r * .014F * smooth(c.r * .1F, c.r * .28F, r); }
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

    private void cap(float x0, float y0, float x1, float y1, int rgb) {
        x0 = Math.max(x0, c.left); y0 = Math.max(y0, c.top); x1 = Math.min(x1, c.left + c.width); y1 = Math.min(y1, c.top + c.height);
        if (x1 > x0 && y1 > y0) GROUND.add(new Cap(x0, y0, x1, y1, rgb));
    }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear();
        float t = Math.max(8, c.r * .072F), g = Math.max(.4F, t * .05F);
        float ox = ((c.cx - c.left - t / 2) % t) - t, oy = ((c.cy - c.top - t / 2) % t) - t;
        for (int i = 0; ox + i * t < c.width; i++) for (int j = 0; oy + j * t < c.height; j++) {
            float x = c.left + ox + i * t, y = c.top + oy + j * t, d = (float) Math.hypot(x + t / 2 - c.cx, y + t / 2 - c.cy) / c.r, v = hash(i * 3.1F + j * 17.3F);
            // The nearer the middle, the more of it comes up between them.
            float near = Math.max(0, 1 - d / .42F);
            int rgb = mix(mix(mix(PLATE, NIGHT, .42F + .3F * v), EMBER, near * near * .3F), NIGHT, Math.min(.75F, d * .42F));
            cap(x + g, y + g, x + t - g, y + t - g, rgb);
            cap(x + g * 2, y + g * 1.5F, x + t - g * 2, y + g * 1.5F + Math.max(.4F, t * .05F), mix(rgb, WHITE, .07F));
            if (v > .72F) { float q = t * .28F; cap(x + q, y + q, x + t - q, y + t - q, mix(rgb, NIGHT, .5F)); q = t * .36F; cap(x + q, y + q, x + t - q, y + t - q, rgb); }
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private void ground() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        for (Cap p : GROUND) { solid.color(p.rgb); rect(p.x0, p.y0, p.x1, p.y1); }
        for (float q : new float[] {.32F, .55F}) arc(c.cx, c.cy, c.r * q, 0, TAU, Math.max(1.2F, c.r * .008F), NIGHT, .7F);
        for (int b = 0; b < 3; b++) { run(b, c.r * .1F, end(b), 0, Math.max(3, c.r * .036F), NIGHT, .95F); run(b, c.r * .1F, end(b), 0, Math.max(1, c.r * .012F), EMBER, .28F); }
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
    /** Since it got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .1F; }

    /** 0 while it's yours, 1 once it's theirs. */
    private float sick(float e) { return gone ? smooth(.12F, .55F, e) : struck < -50 ? 0 : 1 - smooth(0, .4F, e); }
    /** How much of it a node has got: the middle gives five, and everyone it's passed on to gets one less. */
    private static int dose(SkillCatalog.Node n) { int l = n.opensAt(); return n.capstone() ? 1 : l >= 14 ? 2 : l >= 10 ? 3 : l >= 6 ? 4 : 5; }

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
    /** The outline of a node, by its kind: a round rod, or half of one. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (!n.evolution()) return poly(24, s * (n.capstone() || n.signature() ? 1.15F : 1), 0);
        // The other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca;
        boolean side = CompassTree.side(n.branch());
        float from = side ? off * ca < 0 ? (float) Math.PI : 0 : -off * sa < 0 ? (float) Math.PI / 2 : -(float) Math.PI / 2;
        float[][] out = new float[14][];
        for (int i = 0; i < 14; i++) { float g = from + i / 13F * (float) Math.PI; out[i] = new float[] {cos(g) * s * 1.2F, sin(g) * s * 1.2F}; }
        return out;
    }
    /** Three blades: a node you do something with. */
    private void blades(float x, float y, float s, int in, int out, float a) {
        for (int i = 0; i < 3; i++) for (int k = 0; k < 5; k++) {
            float g = -(float) Math.PI / 2 + i / 3F * TAU, g0 = g - .56F + k * .224F, g1 = g0 + .23F, r0 = s * .42F, r1 = s * 1.35F;
            float ax = x + cos(g0) * r0, ay = y + sin(g0) * r0, bx = x + cos(g1) * r0, by = y + sin(g1) * r0, dx = x + cos(g0) * r1, dy = y + sin(g0) * r1, ex = x + cos(g1) * r1, ey = y + sin(g1) * r1;
            solid.color(mix(in, out, .3F)); solid.tri(ax, ay, a, bx, by, a, ex, ey, a);
            solid.color(mix(in, out, .75F)); solid.tri(ax, ay, a, ex, ey, a, dx, dy, a);
        }
    }
    private boolean bladed(SkillCatalog.Node n) { return n.active() && !n.signature() && !n.capstone(); }

    /** What ties a node to its channel: a small one off it. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float[] from = on(b, r - c.r * .055F, 0);
        float mx = from[0] + ca * c.r * .05F, my = from[1] + sa * c.r * .05F;
        int is = mix(CORE, SICK, sick(since(p.x(), p.y())));
        for (int pass = 0; pass < 3; pass++) {
            float far = pass == 0 ? 1 : l, x = from[0], y = from[1];
            for (int i = 1; i <= 12 && far > .02F; i++) {
                float v = i / 12F * far, u = 1 - v, nx = u * u * from[0] + 2 * v * u * mx + v * v * p.x(), ny = u * u * from[1] + 2 * v * u * my + v * v * p.y();
                line(x, y, nx, ny, (pass == 0 ? 4.6F : pass == 1 ? 2.2F : .8F) * z, pass == 0 ? NIGHT : pass == 1 ? is : WHITE, pass == 0 ? .95F : pass == 1 ? .9F : .7F);
                x = nx; y = ny;
            }
        }
    }
    /** A channel: orange while it's yours, green once it's theirs, and white where it's going by. */
    private void track(int b) {
        float far = FRONT[b], r0 = c.r * .1F;
        if (far < c.r * .13F) return;
        float e = now - struck, f = c.r * .1F + e * c.r * SPEED * (CompassTree.side(b) ? 1.2F : 1), cut = struck < -50 ? far : Math.clamp(f, r0, far);
        int is = gone ? SICK : CORE, was = gone ? CORE : SICK;
        for (int half = 0; half < 2; half++) {
            float a = half == 0 ? r0 : cut, to = half == 0 ? cut : far;
            int rgb = half == 0 ? is : was;
            run(b, a, to, 0, Math.max(2.4F, c.r * .032F), rgb, .22F);
            run(b, a, to, 0, Math.max(1.4F, c.r * .017F), rgb, .95F);
            run(b, a, to, 0, Math.max(.6F, c.r * .005F), mix(rgb, WHITE, .6F), .9F);
        }
        if (e < 1.6F && f < far) run(b, Math.max(r0, f - c.r * .14F), f, 0, Math.max(2, c.r * .02F), WHITE, calm ? .5F : .95F);
        // It never stops building: something bright creeps out along it all the time.
        if (!calm && !gone && e > 1.4F) for (int i = 0; i < 2; i++) {
            float u = (now * .09F + i / 2F + BEARING[b] + TAU) % 1;
            float[] p = on(b, r0 + u * (far - r0), 0);
            fill(p[0], p[1], poly(8, Math.max(1.1F, c.r * .008F), 0), 1, WHITE, .9F);
        }
    }

    // ---- What's standing in it

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, big = n.capstone() || n.signature();
        float l = lit(p), s = scale(p), e = since(p.x(), p.y()), k = sick(e), x = p.x(), y = p.y();
        if (picked) light.blob(x, y, s * 4, s * 4, CORE, .5F);
        if (l < .99F) {
            fill(x, y, poly(24, s * 1.5F, 0), 1, NIGHT, .9F);
            int in = far ? mix(PLATE, NIGHT, .2F) : mix(PLATE, EMBER, .28F), rim = far ? mix(PLATE, WHITE, .22F) : mix(EMBER, WHITE, .25F);
            if (bladed(n)) { blades(x, y, s * .86F, mix(in, rim, .35F), mix(in, rim, .2F), 1); arc(x, y, s * 1.24F, 0, TAU, z * .8F, rim, .7F); }
            else { float[][] at = shape(p, s * .88F); fill(x, y, at, 1, in, 1); edge(x, y, at, 1, 1.1F * z, rim, 1); }
        }
        if (l > .01F) {
            float flash = gone ? Math.max(0, 1 - Math.abs(e - .06F) / .28F) * (calm ? .4F : 1) : 0, beat = calm ? .5F : .5F + .5F * sin(now * 2.4F + x), q = s * (.5F + .5F * l) * (1 + .3F * flash);
            int rgb = mix(mix(CORE, SICK, k), WHITE, flash);
            light.blob(x, y, q * 3, q * 3, rgb, l * (.4F + .1F * beat + .25F * flash));
            fill(x, y, poly(24, q * 1.5F, 0), 1, NIGHT, l);
            if (bladed(n)) { blades(x, y, q, mix(rgb, WHITE, .7F), rgb, l); fill(x, y, poly(12, q * .25F, 0), 1, mix(rgb, WHITE, .5F), l); }
            else {
                // White in the middle, and it goes off toward the edge.
                float[][] at = shape(p, q);
                fill(x, y, at, 1, mix(rgb, NIGHT, .2F), l); fill(x, y, at, .82F, mix(rgb, WHITE, .12F), l); fill(x, y, at, .56F, mix(rgb, WHITE, .42F), l); fill(x, y, at, .3F, mix(rgb, WHITE, .8F), l);
                edge(x, y, at, 1, 1 * z, mix(rgb, WHITE, .45F), l);
            }
            if (n.capstone()) arc(x, y, q * 1.55F, 0, TAU, q * .17F, rgb, l);
            if (n.signature()) for (int a = 0; a < 3; a++) orbit(x, y, q * 1.75F, q * .62F, a * (float) Math.PI / 3 + (calm ? 0 : now * .7F), q * .1F, mix(rgb, WHITE, .35F), l);
            // What they've got: one light for each second left.
            if (k > .5F) for (int i = 0, m = dose(n); i < m; i++) {
                float g = -(float) Math.PI / 2 + (i - (m - 1) / 2F) * .36F, r = s * (big ? 2.15F : 1.95F);
                fill(x + cos(g) * r, y + sin(g) * r, poly(8, Math.max(.9F, s * .17F), 0), 1, mix(SICK, WHITE, .45F), (k - .5F) * 2 * l);
            }
        }
        // You could have this one now: a ring closes in on it.
        if (ready) {
            float u = calm ? .4F : (now * .55F + x * .01F) % 1;
            arc(x, y, s * 1.55F, 0, TAU, 1.3F * z, CORE, .95F);
            arc(x, y, s * (2.4F - .85F * u), 0, TAU, 1 * z, WHITE, .75F * u);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            for (int i = 0; i < 2; i++) { float u = (t - i * .1F) / .6F; if (u > 0 && u < 1) arc(x, y, s * (1 + 2.6F * u), 0, TAU, 1.3F * z, i == 0 ? WHITE : CORE, (calm ? .4F : .85F) * (1 - u)); }
        }
    }
    private void orbit(float x, float y, float rx, float ry, float turn, float w, int rgb, float a) {
        float ca = cos(turn), sa = sin(turn), px = x + ca * rx, py = y + sa * rx;
        for (int i = 1; i <= 28; i++) { float g = i / 28F * TAU, ex = cos(g) * rx, ey = sin(g) * ry, nx = x + ex * ca - ey * sa, ny = y + ex * sa + ey * ca; line(px, py, nx, ny, w, rgb, a); px = nx; py = ny; }
    }

    // ---- The middle: you from above with it in your chest, and one more ring round you at Levels 10 and 20

    /** It leaves from the middle, one ring after another; or it all comes back. */
    private void wave() {
        float e = now - struck;
        if (e < 1.5F) for (int i = 0; i < 3; i++) {
            float r = c.r * .12F + (gone ? e - i * .07F : 1.05F - e - i * .07F) * c.r * SPEED;
            // The page has an edge.
            if (r > c.r * .12F) for (int k = 0; k < 48; k++) {
                float g = k / 48F * TAU, h = g + TAU / 48, x = c.cx + cos(g) * r, y = c.cy + sin(g) * r, u = c.cx + cos(h) * r, v = c.cy + sin(h) * r;
                if (inside(x, y) && inside(u, v)) line(x, y, u, v, (2 - i * .5F) * z, i == 0 ? WHITE : CORE, (calm ? .35F : gone ? .75F : .4F) * (1 - e / 1.5F) * (1 - i * .25F));
            }
        }
    }
    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }
    private void middle(int level) {
        float r = c.r * .108F, x = c.cx, y = c.cy, e = now - struck, h = gone ? Math.max(.14F, 1 - e / .25F) : Math.min(1, .14F + e * .9F), beat = calm ? 0 : .5F + .5F * sin(now * (2 + 3 * h));
        light.blob(x, y, r * 2.2F, r * 2.2F, CORE, .25F + .4F * h);
        fill(x, y, poly(32, r * 1.05F, 0), 1, NIGHT, 1);
        arc(x, y, r * 1.05F, 0, TAU, Math.max(1, r * .05F), mix(EMBER, CORE, h), .95F);
        arc(x, y, r * 1.22F, -(float) Math.PI / 2, -(float) Math.PI / 2 + TAU * Math.max(.02F, h * .96F), Math.max(1.4F, r * .09F), mix(CORE, WHITE, .25F + .35F * beat * h), 1);
        for (int i = 0, n = level >= 20 ? 3 : level >= 10 ? 2 : 1; i < n; i++) {
            float a = i * (float) Math.PI / 3 + (calm ? .4F : now * .5F), g = (calm ? 1 : now * (2.2F + i * .4F)) + i, ex = cos(g) * r * .92F, ey = sin(g) * r * .36F;
            orbit(x, y, r * .92F, r * .36F, a, Math.max(.6F, r * .03F), CORE, .35F + .5F * h);
            fill(x + ex * cos(a) - ey * sin(a), y + ex * sin(a) + ey * cos(a), poly(8, r * .06F, 0), 1, WHITE, 1);
        }
        float open = gone && e < .8F ? 1.5F : .35F;
        for (int q = -1; q <= 1; q += 2) {
            box(x + q * r * .3F, y - r * .02F, q * open, 0, -r * .23F, r * .075F, r * .23F, 0x966C52, false);
            float ha = x + q * r * .3F + sin(q * open) * r * .44F, hb = y - r * .02F - cos(open) * r * .44F;
            fill(ha, hb, poly(10, r * .1F, 0), 1, mix(CORE, WHITE, .4F), .3F + .6F * h);
        }
        box(x, y, 0, 0, r * .01F, r * .38F, r * .14F, 0x221E22, false);
        box(x, y, 0, 0, 0, r * .17F, r * .17F, 0x4A3022, false);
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
