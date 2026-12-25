package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.mirage.MirageGeometry;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Mirage's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/mirage-tree.html}): a desert at
 * first light, and none of it quite there. All of it wavers in level strips, but for the part the mouse is looking at;
 * what has been learned is true, so it stands still anywhere and throws the only shadows here, and the rest are pools of
 * sky. Along the horizon Alarms fills up with things to run from and Places with buildings, each over its own reflection;
 * Doubt slides about below, Truth stacks up straight above, and in the middle somebody stands in slices that don't line
 * up. Press them and they clap: for a moment everything is true.
 *
 * <p>There is no picture to slide here as the sketch does, so every shape is cut into strips a pixel or two high as it is
 * drawn, and each strip is moved by the {@link #heat} at its height.</p>
 */
final class MirageCompass {
    private static final int SAND = 0xF2AD54, ROSE = 0xED4D70, DAWN = 0xCCC2F2, TRUE = 0xFFF6EC, INK = 0x06030A;
    /** Seconds: how long the hands take to meet, and how long all of it stays true; the slices going out to a node, and its shadow coming down. */
    private static final float CLOSE = .2F, HELD = 1.5F, OUT = .5F, LAND = .24F;
    private static float clapped = -10, before, clock;
    private static final Map<String, Float> GAZE = new HashMap<>();

    private final CompassTree c;
    private final Light g;
    private final float now, t, r, still, mouseX, mouseY, step;
    private final boolean in;

    private MirageCompass(CompassTree c, Matrix4f pose, float now, float mouseX, float mouseY) {
        this.c = c; this.now = now; this.mouseX = mouseX; this.mouseY = mouseY; r = c.r; g = new Light(pose);
        if (now < before) clapped = -10;
        float e = now - clapped, dt = clamp(now - before, 0, .05F);
        still = ease((e - CLOSE) / .08F) * (1 - ease((e - CLOSE - HELD) / .9F));
        clock += dt * (VisualComfort.reduceFlashing() ? .3F : 1) * (1 - .95F * still);
        t = clock; before = now;
        in = mouseX >= c.left && mouseX < c.left + c.width && mouseY >= c.top && mouseY < c.top + c.height;
        step = 1.5F;
    }

    static void draw(CompassTree c, GuiGraphics gui, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        float dt = clamp(now - before, 0, .05F);
        MirageCompass s = new MirageCompass(c, gui.pose().last().pose(), now, mouseX, mouseY);
        for (Place p : c.places()) GAZE.merge(p.node().id(), 0F, (was, zero) -> clamp(was + dt * (p == over ? 1.4F : -2), 0, 1));
        s.desert();
        for (int b = 0; b < 4; b++) if (CompassTree.side(b)) s.road(b, learned); else s.stack(b, learned, level);
        s.middle(level);
        for (Place p : c.places()) s.pair(p, state);
        for (Place p : c.places()) if (!s.solid(p, state)) s.node(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        for (Place p : c.places()) if (s.solid(p, state)) s.node(p, State.LEARNED, p == over || p.node().id().equals(selected));
        s.told();
        s.g.finish(false);
    }
    /** Whoever is in the middle: true if that is where the mouse is. */
    static boolean onThem(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .14F; }
    static void clap() { if (before - clapped > CLOSE + HELD + .6F || before < clapped) clapped = before; }

    // ---- Small things

    private static float clamp(float x, float a, float b) { return Math.max(a, Math.min(b, x)); }
    private static float ease(float x) { x = clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static float easeOut(float x) { float q = 1 - clamp(x, 0, 1); return 1 - q * q * q; }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static int mix(int a, int b, float k) {
        k = clamp(k, 0, 1);
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; out |= Math.round(x + (y - x) * k) << s; }
        return out;
    }

    /** How far the hot air moves what is at x,y: most along the horizon, and not at all where the mouse is. */
    private float heat(float x, float y) {
        float near = (y - c.cy) / (r * .4F), calm = 1 - still;
        if (in) { float d = ((x - mouseX) * (x - mouseX) + (y - mouseY) * (y - mouseY)) / (r * r * .055F); calm *= 1 - (float) Math.exp(-d * d); }
        return r * .0045F * (1 + 2.6F * (float) Math.exp(-near * near)) * calm * (.55F * sin((y - c.cy) * .24F + t * 2.1F) + .45F * sin((y - c.cy) * .094F - t * 1.4F) + .5F * sin(t * .9F + (float) Math.floor((y - c.cy) / (r * .05F)) * 2.7F));
    }
    /** An upright box between two heights, in strips the air moves one by one; {@code slip} moves each a little more by its height. */
    private void box(float x0, float x1, float y0, float y1, int rgb, float a) {
        if (a <= .004F || x1 <= x0 || y1 <= y0) return;
        g.color(rgb);
        int n = Math.max(1, Math.round((y1 - y0) / step));
        float h = (y1 - y0) / n, x = (x0 + x1) / 2;
        for (int i = 0; i < n; i++) {
            float y = y0 + h * i, o = held ? 0 : heat(x, y + h / 2) + slip(y + h / 2);
            g.tri(x0 + o, y, a, x0 + o, y + h, a, x1 + o, y + h, a); g.tri(x0 + o, y, a, x1 + o, y + h, a, x1 + o, y, a);
        }
    }
    /** What is being drawn is true: no air moves it. */
    private boolean held;
    /** The slices of what is being drawn that don't line up: how many of {@link #CUTS}, how far they go, and where its foot and its top are. */
    private int loose; private float apart, foot, tall, seed;
    private static final int CUTS = 13;
    private void slicing(float foot, float tall, int loose, float apart, float seed) { this.foot = foot; this.tall = tall; this.loose = loose; this.apart = apart; this.seed = seed; }
    private void whole() { loose = 0; }
    private float slip(float y) {
        if (loose <= 0) return 0;
        int i = (int) Math.floor((foot - y) / tall * CUTS);
        return i < 0 || i >= CUTS || (i * 5 + 2) % CUTS >= loose ? 0 : apart * sin(t * (.9F + .13F * (i % 4)) + i * 2.4F + seed);
    }
    /** One level slice of light: a long flat lens, thin at both ends. */
    private void slab(float x, float y, float w, float h, int rgb, float a) {
        if (a <= .004F || w <= 0) return;
        x += held ? 0 : heat(x, y);
        g.color(rgb);
        g.tri(x - w, y, 0, x - w * .4F, y - h * .5F, a, x - w * .4F, y + h * .5F, a); g.tri(x + w, y, 0, x + w * .4F, y - h * .5F, a, x + w * .4F, y + h * .5F, a);
        g.tri(x - w * .4F, y - h * .5F, a, x + w * .4F, y - h * .5F, a, x + w * .4F, y + h * .5F, a); g.tri(x - w * .4F, y - h * .5F, a, x + w * .4F, y + h * .5F, a, x - w * .4F, y + h * .5F, a);
    }
    private void oval(float x, float y, float rx, float ry, int rgb, float a) {
        if (a <= .004F) return;
        int n = Math.max(2, Math.round(2 * ry / step));
        g.color(rgb);
        for (int i = 0; i < n; i++) {
            float y0 = -1 + 2F * i / n, y1 = -1 + 2F * (i + 1) / n, w0 = rx * (float) Math.sqrt(Math.max(0, 1 - y0 * y0)), w1 = rx * (float) Math.sqrt(Math.max(0, 1 - y1 * y1)), o = held ? 0 : heat(x, y + (y0 + y1) / 2 * ry);
            g.tri(x - w0 + o, y + y0 * ry, a, x + w0 + o, y + y0 * ry, a, x + w1 + o, y + y1 * ry, a); g.tri(x - w0 + o, y + y0 * ry, a, x + w1 + o, y + y1 * ry, a, x - w1 + o, y + y1 * ry, a);
        }
    }
    private void rim(float x, float y, float rx, float ry, float w, int rgb, float a) {
        if (a <= .004F || rx <= 0) return;
        g.color(rgb);
        for (int i = 0; i < 28; i++) {
            float a0 = i / 28F * TAU, a1 = (i + 1) / 28F * TAU, c0 = cos(a0), s0 = sin(a0), c1 = cos(a1), s1 = sin(a1), o0 = held ? 0 : heat(x, y + s0 * ry), o1 = held ? 0 : heat(x, y + s1 * ry), in = w / 2;
            float x0 = x + o0 + c0 * (rx - in), y0 = y + s0 * (ry - in), x1 = x + o1 + c1 * (rx - in), y1 = y + s1 * (ry - in), x2 = x + o1 + c1 * (rx + in), y2 = y + s1 * (ry + in), x3 = x + o0 + c0 * (rx + in), y3 = y + s0 * (ry + in);
            g.tri(x0, y0, a, x1, y1, a, x2, y2, a); g.tri(x0, y0, a, x2, y2, a, x3, y3, a);
        }
    }
    /** Sky lying on the ground, with a rim that says how far it is believed: 0 sand, 1 rose. */
    private void pool(float x, float y, float rx, float believed, float a) {
        float ry = rx * .44F;
        oval(x, y, rx, ry, mix(0x5C5088, DAWN, .55F), a * .92F);
        // Paler across the middle, where the sky is brightest.
        slab(x, y + ry * .12F, rx * .82F, ry * .55F, 0xE6E0FF, a * .5F);
        rim(x, y, rx, ry, Math.max(.7F, r * .0062F), mix(SAND, ROSE, believed), Math.min(1, a * 1.4F));
    }
    private void shadow(float x, float y, float rx, float a, float flat) { oval(x, y, rx, rx * flat, INK, a); }

    // ---- The desert

    private float dune(float x, int k) { float u = (x - c.cx) / r; return r * (.026F + .02F * sin(u * 2.3F + k * 1.9F) + .012F * sin(u * 5.1F + k * 4.3F)) * (k == 0 ? 1.7F : 1); }
    /** The sky at first light, and the same sky lying on the ground. */
    private void desert() {
        float x0 = c.left, x1 = c.left + c.width, top = c.top, end = c.top + c.height, y = c.cy;
        float[][] stops = {{top, 0x0F0A1C}, {top + (y - top) * .55F, 0x22152F}, {top + (y - top) * .88F, 0x432339}, {y, 0x7D4447}, {y + (end - y) * .12F, 0x432339}, {y + (end - y) * .45F, 0x20142D}, {end, 0x0E0919}};
        for (int i = 0; i + 1 < stops.length; i++) {
            float[] a = rgb((int) stops[i][1]), b = rgb((int) stops[i + 1][1]);
            g.quad(x0, stops[i][0], a, 1, x1, stops[i][0], a, 1, x1, stops[i + 1][0], b, 1, x0, stops[i + 1][0], b, 1);
        }
        for (int i = 0; i < 110; i++) {
            float sx = x0 + hash(i * 3.1F + 1) * c.width, v = hash(i * 7.7F + 2), m = hash(i * 5.9F + 3), a = (.12F + .5F * m) * clamp(1.15F - v * 1.35F, 0, 1) * (.8F + .2F * sin(t * 2 + i * 2.3F)), z = .5F + .5F * m, sy = v * (y - top) * .8F;
            g.square(sx, top + sy, z, DAWN, a);
            slab(sx, 2 * y - (top + sy), z * 2.6F, z * .8F, DAWN, a * .6F);
        }
        g.blob(c.cx, y, Math.min(c.rx, r * 1.7F), r * .36F, SAND, .2F); g.blob(c.cx, y, r * .6F, r * .24F, ROSE, .2F);
        for (int k = 0; k < 2; k++) for (int up = 1; up >= -1; up -= 2) {
            g.color(k == 0 ? up > 0 ? 0x3A2136 : 0x2F1B31 : up > 0 ? 0x2A1729 : 0x231427);
            for (float x = x0; x < x1; x += 5) {
                float a = y - up * dune(x, k) * (up > 0 ? 1 : .8F), b = y - up * dune(x + 5, k) * (up > 0 ? 1 : .8F), x2 = Math.min(x1, x + 5);
                g.tri(x, y, 1, x, a, 1, x2, b, 1); g.tri(x, y, 1, x2, b, 1, x2, y, 1);
            }
        }
        // The road that looks wet.
        for (int i = 0; i < 16; i++) {
            float w = r * (.14F + .3F * hash(i * 2.2F)), x = x0 - c.width * .2F + (hash(i * 4.4F) * c.width * 1.4F + t * (3 + 4 * hash(i))) % (c.width * 1.4F);
            slab(x, y + r * (.012F + .085F * (float) Math.pow(hash(i * 7.1F), 1.6)), w, 1 + 1.2F * hash(i * 3.3F), DAWN, .15F);
        }
    }
    private static float[] rgb(int c) { return new float[]{c >> 16 & 255, c >> 8 & 255, c & 255}; }

    // ---- The four branches

    /** How far out a branch is lit, on the screen. */
    private float lit(int b, Set<String> learned) {
        float far = 0;
        for (Place p : c.places()) if (p.node().branch() == b && learned.contains(p.node().id()) && since(p) >= OUT + LAND) far = Math.max(far, p.radius());
        return far <= 0 ? 0 : (far + .06F) * (CompassTree.side(b) ? c.rx : c.ry);
    }
    /** Truth and Doubt: level slices, one over the other. Truth's line up. Doubt's never do. */
    private void stack(int b, Set<String> learned, int level) {
        boolean truth = b == 3, shut = !c.opened(b, level);
        float top = lit(b, learned), r0 = c.ry * .17F, r1 = c.ry * (CompassTree.ring(5) + .04F);
        int n = Math.round((r1 - r0) / Math.max(3, r * .024F));
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, out = r0 + (r1 - r0) * u, near = clamp((top - out) / (r * .3F), 0, 1), beat = .82F + .18F * sin(t * 2 - i * .5F);
            boolean on = out < top;
            float sway = (truth ? on ? .003F : .012F : .034F) * (1 - still), w = r * (truth ? .066F - .028F * u : .05F + .03F * hash(i * 3.1F + b));
            float x = c.cx + r * sway * sin(t * (truth ? .7F : 1.1F) + i * (truth ? .9F : 1.9F));
            slab(x, c.cy + (truth ? -out : out), w, r * (on ? .019F : .012F), on ? mix(SAND, ROSE, near + still * .3F) : truth ? DAWN : SAND, shut ? .1F : on ? .7F * beat : .24F);
        }
    }
    /** Alarms and Places: the horizon fills up with things to run from one way, and buildings the other. */
    private void road(int b, Set<String> learned) {
        boolean alarms = b == 1;
        int side = alarms ? 1 : -1;
        float y = c.cy, top = lit(b, learned), r0 = r * .14F, r1 = c.rx * (CompassTree.ring(5) + .03F);
        for (int i = 0; i < 26; i++) {
            float h1 = hash(i * 5.3F + b), h2 = hash(i * 8.9F + b), w = r * (.06F + .08F * h1), out = r0 + w * .6F + (r1 - r0 - w) * ((h2 + t * .006F * (h1 - .5F) * (1 - still) + 1) % 1);
            boolean on = out < top;
            int d = i % 7 - 3;
            slab(c.cx + side * out, y + d * r * .0125F + (1 - still) * sin(t + i) * .6F, w, r * (on ? .016F : .01F), on ? mix(ROSE, SAND, Math.abs(d) / 3F) : SAND, on ? .55F - .07F * Math.abs(d) : .2F);
        }
        for (int k = 0; k < 5; k++) {
            // Between one ring and the next, standing on the line itself with its own reflection under it.
            float out = c.rx * (CompassTree.ring(k) + .0725F), x = c.cx + side * out, h = r * (alarms ? .088F : .064F);
            boolean on = out < top;
            float a = on ? .95F : .2F;
            slab(x, y, h * 1.2F, r * .013F, on ? DAWN : SAND, on ? .6F * (1 - still) : .2F);
            if (still > .02F && on) shadow(x + side * h * .5F, y + h * .1F, h * .75F, .75F * still, .2F);
            slicing(y, h * 1.25F, on ? Math.round(3 * (1 - still)) : 9, h * .09F * (1 - still), k * 2.1F + b);
            if (alarms) beast(k, x, y, h, 1, side, a, -1); else place(k, x, y, h, 1, a);
            slicing(y, -h * 1.25F, 9, h * .12F * (1 - still), k * 3.3F);
            float under = a * .4F * (1 - still * .8F);
            if (alarms) beast(k, x, y, h, -1, side, under, -1); else place(k, x, y, h, -1, under);
            whole();
        }
    }

    /** Part of something {@code h} high standing at x,y: its middle and width in its own lengths, its foot and height. */
    private void bit(float x, float y, float h, int up, int side, double px, double w, double y0, double l, int rgb, float a) {
        float m = x + (float) px * h * side, half = (float) w * h / 2, lo = y - up * (float) y0 * h, hi = lo - up * (float) l * h;
        box(m - half, m + half, Math.min(lo, hi), Math.max(lo, hi), rgb, a);
    }
    /** Things to run from, facing away from the middle: a wolf, a snake, a bull, a bird, a giant's boot. {@code flat} (0 or more): all in one colour. */
    private void beast(int kind, float x, float y, float h, int up, int side, float a, int flat) {
        double[][] of = switch (kind) {
            case 0 -> new double[][]{{-.42, .12, 0, .36, 0x6F6866}, {-.26, .12, 0, .36, 0x8F8783}, {.2, .12, 0, .36, 0x6F6866}, {.36, .12, 0, .36, 0x8F8783}, {-.08, .86, .32, .3, 0x6F6866}, {.28, .4, .3, .4, 0x8F8783}, {-.6, .24, .5, .13, 0x6F6866},
                    {-.74, .2, .6, .13, 0x6F6866}, {.62, .32, .52, .32, 0xB3AAA4}, {.86, .24, .53, .15, 0x8F8783}, {.54, .09, .82, .14, 0x6F6866}, {.7, .09, .82, .14, 0x6F6866}, {.7, .06, .7, .06, 0xE8455E}};
            case 1 -> new double[][]{{0, 1, 0, .15, 0x55652F}, {-.06, .8, .15, .14, 0x6D7D45}, {.02, .56, .29, .13, 0x55652F}, {.14, .16, .4, .3, 0x6D7D45}, {.2, .15, .62, .3, 0xD2B94E}, {.26, .44, .88, .13, 0x6D7D45}, {.2, .26, .8, .08, 0xD2B94E}, {.55, .2, .9, .03, 0xE8455E}, {.34, .05, .94, .05, 0x241410}};
            case 2 -> new double[][]{{-.46, .14, 0, .36, 0x4A342C}, {-.28, .14, 0, .36, 0x4A342C}, {.22, .14, 0, .36, 0x4A342C}, {.4, .14, 0, .36, 0x4A342C}, {-.04, 1.06, .34, .46, 0x5D4236}, {.3, .42, .42, .46, 0x4A342C}, {-.6, .05, .34, .4, 0x4A342C}, {.72, .34, .34, .38, 0x5D4236},
                    {.88, .12, .32, .2, 0xD9CBB8}, {.78, .09, .74, .22, 0xD9CBB8}, {.58, .09, .74, .2, 0xD9CBB8}, {.78, .05, .56, .05, 0xE8455E}};
            case 3 -> new double[][]{{0, .44, .62, .18, 0x4B3A3C}, {-.3, .3, .66, .08, 0x64504E}, {.27, .15, .7, .2, 0xC98472}, {.4, .17, .72, .08, 0xD8B060}, {-.12, .4, .8, .12, 0x64504E}, {-.36, .4, .92, .12, 0x64504E}, {-.62, .4, 1.04, .1, 0x4B3A3C}, {.14, .3, .8, .12, 0x4B3A3C}, {.3, .3, .92, .12, 0x4B3A3C}, {.46, .3, 1.04, .1, 0x4B3A3C}};
            default -> new double[][]{{-.06, .52, .48, .76, 0x7A3A2E}, {-.06, .62, .42, .12, 0xC9B48C}, {-.04, .5, .1, .34, 0x54301F}, {.16, .9, .08, .24, 0x54301F}, {.16, .96, 0, .09, 0x2F1B14}, {.5, .2, .1, .2, 0x8F8783}};
        };
        for (double[] b : of) bit(x, y, h, up, side, b[0], b[1], b[2], b[3], flat < 0 ? mix((int) b[4], TRUE, .2F) : flat, a);
    }
    /** The false places: a wall, a house, a palm, a tower, a town. */
    private void place(int kind, float x, float y, float h, int up, float a) {
        int w1 = 0xA97F58, w2 = 0x8A6446, roof = 0x6F4238, dark = 0x2B1C28, leaf = 0x5C6B4A;
        double[][] of = switch (kind) {
            case 0 -> new double[][]{{0, 1.5, 0, .62, w1}, {-.6, .22, .62, .16, w1}, {-.2, .22, .62, .16, w1}, {.2, .22, .62, .16, w1}, {.6, .22, .62, .16, w1}, {0, 1.5, .26, .05, w2}};
            case 1 -> new double[][]{{0, .95, 0, .5, w1}, {0, 1.15, .5, .13, roof}, {0, .8, .63, .13, roof}, {0, .4, .76, .12, roof}, {-.18, .18, 0, .32, dark}, {.22, .16, .2, .15, dark}};
            case 2 -> new double[][]{{0, .11, 0, .8, w2}, {0, .85, .8, .1, leaf}, {0, .5, .9, .1, 0x6D7D55}, {-.42, .13, .66, .16, leaf}, {.42, .13, .66, .16, leaf}};
            case 3 -> new double[][]{{0, .42, 0, 1.05, w1}, {0, .58, 1.05, .12, w2}, {-.2, .14, 1.17, .12, w2}, {.2, .14, 1.17, .12, w2}, {0, .12, .62, .2, dark}};
            default -> new double[][]{{-.55, .42, 0, .45, w2}, {-.55, .52, .45, .1, roof}, {0, .5, 0, .72, w1}, {0, .6, .72, .12, roof}, {0, .12, .84, .32, w2}, {.58, .44, 0, .36, w2}, {.58, .54, .36, .1, roof}, {.02, .13, .3, .16, dark}};
        };
        for (double[] b : of) bit(x, y, h, up, 1, b[0], b[1], b[2], b[3], mix((int) b[4], TRUE, .16F), a);
    }

    // ---- Whoever is in the middle

    /** Somebody from the front, their feet at x,y: {@code up} -1 is the reflection. {@code arms}: 0 hanging, 1 wide, 2 together. */
    private void figure(float x, float y, float h, int up, float arms, float a) {
        bit(x, y, h, up, 1, -.065, .124, 0, .375, 0x232B45, a); bit(x, y, h, up, 1, .065, .124, 0, .375, 0x2A3352, a);
        bit(x, y, h, up, 1, 0, .25, .37, .38, 0x2F3A5C, a); bit(x, y, h, up, 1, 0, .252, .4, .05, 0x8A5A34, a);
        float wide = clamp(arms > 1 ? 2 - arms : arms, 0, 1), front = clamp(arms - 1, 0, 1);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) {
            // An arm is four short pieces, so it can go out to the side or in to the middle.
            double u = i / 3.0, px = s * (.18 + u * (.3 * wide - .15 * front)), y0 = .63 - u * .27 * (1 - wide * .92) + (front > 0 ? .1 * front * u : 0);
            bit(x, y, h, up, 1, px, .11 + .05 * wide, y0, .11, i < 2 ? 0x2F3A5C : 0xB98A66, a);
        }
        bit(x, y, h, up, 1, 0, .25, .75, .25, 0xB98A66, a); bit(x, y, h, up, 1, 0, .262, .915, .09, 0x38241A, a);
        bit(x, y, h, up, 1, -.055, .04, .845, .03, 0x2B2F45, a); bit(x, y, h, up, 1, .055, .04, .845, .03, 0x2B2F45, a);
    }
    private void middle(int level) {
        int n = MirageGeometry.shimmers(level);
        float h = r * (level >= 30 ? .126F : .15F), y = c.cy + r * .012F, x = c.cx, e = now - clapped, arms = e < CLOSE ? 1 + ease(e / CLOSE) : e < CLOSE + HELD ? 2 : 2 * (1 - ease((e - CLOSE - HELD) / .4F));
        g.blob(x, c.cy, r * .2F, r * .2F, 0x120A18, .8F);
        pool(x, y + h * .06F, h * (.42F + .05F * n), .35F + .65F * still, .7F);
        slicing(y, -h * 1.02F, Math.min(CUTS, n + 3), h * .12F * (1 - still), 1.7F); figure(x, y, h, -1, arms, .5F * (1 - still));
        whole();
        if (still > .02F) shadow(x, y + h * .34F * still, h * .24F, .75F * still, 1.3F * still);
        if (level >= 30) {
            // A town no bigger than a crown, hanging the wrong way up.
            float ty = y - r * .193F, th = r * .05F;
            slab(x, ty, th * 1.5F, r * .012F, ROSE, .7F * (1 - still));
            slicing(ty, -th * 1.2F, 6, th * .07F, 4.4F); place(4, x, ty, th, -1, .95F * (1 - still)); whole();
        }
        slicing(y, h * 1.02F, Math.round(n * (1 - still)), h * .1F * (1 - still), .4F); figure(x, y, h, 1, arms, 1);
        for (int i = 0; i < CUTS; i++) { float at = y - (i + .5F) * h * 1.02F / CUTS, o = slip(at); if (Math.abs(o) > apart * .3F) slab(x + o, at + h * .04F, h * .22F, r * .006F, ROSE, .6F * Math.abs(o) / apart); }
        whole();
        if (level >= 20 && still < .9F) for (int i = 0; i < 12; i++) {
            float u = (t * .45F + hash(i * 3.7F)) % 1;
            slab(x + (i % 2 == 0 ? -1 : 1) * h * (.15F + .12F * hash(i)) + sin(t * 3 + i) * 1.4F, y - h * (.76F + .55F * u), h * .11F, r * .009F, mix(DAWN, SAND, u), .6F * sin((float) Math.PI * u) * (1 - still));
        }
        float f = (e - CLOSE) / .75F;
        if (f > 0 && f < 1) {
            g.blob(x, y - h * .62F, h * (.3F + .7F * f), h * (.3F + .7F * f), ROSE, .95F * (1 - f) * (1 - f));
            for (int i = 0; i < 3; i++) rim(x, y, r * 1.25F * easeOut(f) * (1 - .08F * i), r * .42F * easeOut(f) * (1 - .08F * i), 2 * (1 - f) + .3F, i > 0 ? SAND : ROSE, (.85F - .25F * i) * (1 - f));
        }
    }

    // ---- Learning: slices leave them, slide out to the node and stack up. Then its shadow lands

    private float since(Place p) { float e = 9; for (CompassTree.Ripple q : CompassTree.RIPPLES) if (q.node().equals(p.node().id())) e = Math.min(e, now - q.at()); return e; }
    private boolean solid(Place p, Function<SkillCatalog.Node, State> state) { return state.apply(p.node()) == State.LEARNED && since(p) >= OUT + LAND; }
    private void told() {
        for (Place p : c.places()) {
            float e = since(p), s = r * .024F, pop = (e - OUT - LAND) / .7F;
            if (e > 1.6F) continue;
            for (int i = 0; i < 7; i++) {
                float k = ease((e - i * .03F) / (OUT - .2F)), gone = clamp((e - OUT) / LAND, 0, 1);
                if (k <= 0 || gone >= 1) continue;
                slab(c.cx + (p.x() - c.cx) * k + sin(e * 20 + i * 2) * s * .8F * (1 - k), c.cy - r * .02F + (p.y() + (3 - i) * s * .42F - c.cy + r * .02F) * k, s * (1.5F + 2 * sin((float) Math.PI * k)), s * .6F, mix(SAND, ROSE, k), .95F * (1 - gone));
            }
            if (pop > 0 && pop < 1) { rim(p.x(), p.y() + c.unit(), r * .12F * easeOut(pop), r * .045F * easeOut(pop), 1.6F * (1 - pop) + .3F, ROSE, .9F * (1 - pop)); g.blob(p.x(), p.y(), r * .075F, r * .075F, ROSE, .8F * (1 - pop) * (1 - pop)); }
        }
    }

    // ---- A node: a pool of sky until it is learned. Then something real, with a shadow

    /** Two versions of one move, joined by a slice or two: a build has one of them. */
    private void pair(Place p, Function<SkillCatalog.Node, State> state) {
        if (!p.node().evolution()) return;
        for (Place o : c.places()) {
            if (!o.node().id().equals(p.node().rival()) || o.index() <= p.index()) continue;
            float a = state.apply(p.node()) != State.LOCKED || state.apply(o.node()) != State.LOCKED ? .55F : .2F, s = c.unit();
            if (Math.abs(o.y() - p.y()) < Math.abs(o.x() - p.x())) slab((p.x() + o.x()) / 2, (p.y() + o.y()) / 2 + s * 1.1F, Math.abs(o.x() - p.x()) / 2, s * .55F, ROSE, a);
            else for (int i = 1; i < 6; i++) slab((p.x() + o.x()) / 2 + (1 - still) * sin(t * 1.4F + i * 2) * s * .3F, p.y() + (o.y() - p.y()) * i / 6F, s * 1.1F, s * .3F, ROSE, a);
        }
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean learned = is == State.LEARNED, solid = learned && since(p) >= OUT + LAND, open = is == State.READY;
        held = solid;
        float s = c.unit() * size(n) * (n.signature() ? .82F : n.capstone() ? .86F : .94F), pulse = .5F + .5F * sin(t * 2.6F + p.radius() * 9), bel = solid ? 1 : GAZE.getOrDefault(n.id(), 0F), a = solid ? 1 : open ? .85F + .15F * pulse : is == State.WAITING ? .5F : .4F;
        float x = p.x(), y = p.y(), gy = y + s * 1.05F;
        int edge = mix(SAND, ROSE, bel), ink = solid ? TRUE : open ? 0xFFD08A : 0xA58A92;
        if (picked) g.blob(x, y, s * 3.6F, s * 3.6F, edge, .5F);
        if (solid) g.blob(x, y, s * 2.6F, s * 2.6F, ROSE, .5F);
        if (learned) {
            // Its shadow comes down before it is solid: big and faint, then small and black.
            float land = clamp((since(p) - OUT + .12F) / (LAND + .12F), 0, 1);
            if (land > 0) shadow(x + s * .5F, gy + s * .2F, s * 1.6F * (1 + 2.4F * (1 - land)), .85F * land, .36F);
        }
        if (still > .02F) shadow(x + Math.signum(x - c.cx) * s * 1.6F * still, gy + s * .3F, s * 2.4F * still, (solid ? .6F : .35F) * still, .2F);
        pool(x, gy, s * 1.65F, bel, solid ? .6F : a * .85F);
        if (n.active() && !n.signature()) for (int q = 0; q < 2; q++) { float w = s * (2.2F + .6F * q) + s * .2F * sin(t * 2 - q); rim(x, gy, w, w * .42F, Math.max(.6F, s * .14F), edge, a * (q == 0 ? .85F : .5F)); }
        float ia = solid ? 1 : open ? .97F : .6F;
        if (n.evolution()) {
            int side = n.branch() == 2 ? -1 : 1;
            // A wolf, and the same one the wrong way up.
            boolean down = false;
            for (Place o : c.places()) if (o.node().id().equals(n.rival()) && o.index() < p.index()) down = true;
            float h = s * 2.3F;
            beast(0, x, down ? gy - h : gy, h, down ? -1 : 1, side, ia, solid ? -1 : ink);
            if (solid) beast(0, x, down ? gy - h : gy, h, down ? -1 : 1, side, .28F, ROSE);
        } else if (n.signature()) {
            float gap = s * .3F, mid = gy - s * 1.8F;
            for (float[] b : new float[][]{{1.1F, 0, .75F}, {.72F, .75F, .55F}, {.34F, 1.3F, .4F}}) {
                box(x - b[0] * s * .5F, x + b[0] * s * .5F, gy - (b[1] + b[2]) * s, gy - b[1] * s, ink, ia);
                float roof = gy - s * 3.5F - gap;
                box(x - b[0] * s * .5F, x + b[0] * s * .5F, roof + b[1] * s, roof + (b[1] + b[2]) * s, ink, ia * (solid ? .85F : .7F));
            }
            slab(x, mid - gap / 2, s * 1.7F, s * .4F, ROSE, solid ? .95F : .55F);
        } else if (n.capstone()) {
            slab(x, y, s * 3, s * .4F, SAND, ia * .7F);
            for (int d = -1; d <= 1; d += 2) { g.blob(x + d * s * 1.9F, y, s, s, SAND, ia * .8F); oval(x + d * s * 1.9F, y, s * .32F, s * .32F, ink, ia * .85F); }
            oval(x, y, s * .9F, s * .9F, ink, ia);
        } else if (solid) { oval(x, y, s * .9F, s * .9F, ROSE, 1); oval(x, y, s * .7F, s * .7F, TRUE, 1); }
        else for (int i = 0; i < 3; i++) slab(x + (1 - still) * sin(t * 1.5F + i * 2.2F + p.radius() * 20) * s * .4F * (1 - bel), y + (i - 1) * s * .52F, s * (1.05F - .12F * Math.abs(i - 1)), s * .42F, open ? edge : mix(edge, 0xA58A92, .5F), ia);
        held = false;
    }
}
