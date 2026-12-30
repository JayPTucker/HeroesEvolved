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
import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Empathic Mimicry's skill tree, drawn as {@code tools/effect-sketches/empathic-mimicry-rework-tree.html} settled it: a dark floor with somebody
 * standing on it for every skill. The ones you haven't got are only dotted in. You're in the middle, with a thread round you for every core
 * move your Level has given you. Its idea is the power's own: press yourself, and strike a pose. Whoever's nearest does it a moment later,
 * and whoever's nearest them after that. Then there's one that everybody does at once.
 */
final class MimicCompass {
    /** Gold is you, watching. Ivory's in step. Everybody else is in the colours of whoever they are. */
    private static final int WHITE = 0xFFFFFF, GOLD = 0xF2C14E, IVORY = 0xFFF6E2, UMBER = 0x5A3D22, DARK = 0x1E160D, NIGHT = 0x0E0B07, IDLE = 0x927C5C;
    private static final int[] THEIRS = {0xFF8A3C, 0x8CD6F6, 0xFAE460, 0xC4B096, 0x60A0F0, 0xD6A8FA, 0x82D680, 0xF496AA};
    /** Seconds a pose takes to get to the edge, when each of the four starts, and when it's all over. */
    private static final float OUT = .9F, DONE = 6.6F, PI = (float) Math.PI;
    private static final float[] BEAT = {.15F, 1.6F, 3.05F, 4.7F};
    /** How somebody's standing: their right arm and their left, their right leg and their left (how far out from hanging down), how far they lean, and how high they are. */
    private static final float[][] REST = {{.25F, .25F, .12F, .12F, 0, 0}, {.9F, .2F, .12F, .2F, .05F, 0}, {.2F, 1.1F, .2F, .1F, -.06F, 0}, {.5F, .5F, .22F, .22F, 0, 0}, {1.6F, .25F, .1F, .16F, .04F, 0}},
            POSES = {{2.6F, 2.6F, .35F, .35F, 0, 0}, {2.7F, .7F, .15F, .75F, .2F, 0}, {1.57F, 1.57F, 1.15F, .05F, -.12F, 0}, {2.3F, 2.3F, .55F, .55F, 0, .12F}};

    /** What each skill does, small, on the front of whoever it is. */
    private enum Pic { WHIP, FRESH, FOOL, CAMERA, TWICE, DANCE, SHADOW, CHORUS, MEDLEY, ENCORE, SIMON, BETTER, EYE, LIGHT, OVER, OPEN, TRADE, SENSE, TWO, GHOST, BURDEN, CALM, ECHO, SURGE, BREATH, PAIN, ROOM, BACK, PASS, ALL }
    private static final Map<String, Pic> DOES = Map.ofEntries(Map.entry("0_1", Pic.WHIP), Map.entry("while_its_fresh", Pic.FRESH), Map.entry("fool_me_once", Pic.FOOL), Map.entry("photographic", Pic.CAMERA), Map.entry("double_take", Pic.TWICE),
            Map.entry("dance_partner", Pic.DANCE), Map.entry("shadow", Pic.SHADOW), Map.entry("chorus", Pic.CHORUS), Map.entry("medley", Pic.MEDLEY), Map.entry("encore", Pic.ENCORE),
            Map.entry("simon_says", Pic.SIMON), Map.entry("better_than_you", Pic.BETTER), Map.entry("0_0", Pic.EYE), Map.entry("1_0", Pic.LIGHT), Map.entry("overcharge", Pic.OVER),
            Map.entry("open_book", Pic.OPEN), Map.entry("give_and_take", Pic.TRADE), Map.entry("sense_powers", Pic.SENSE), Map.entry("two_at_once", Pic.TWO), Map.entry("i_remember_you", Pic.GHOST),
            Map.entry("peters_burden", Pic.BURDEN), Map.entry("2_1", Pic.CALM), Map.entry("1_2", Pic.ECHO), Map.entry("1_1", Pic.SURGE), Map.entry("2_2", Pic.BREATH), Map.entry("absorb_pain", Pic.PAIN),
            Map.entry("room_for_two", Pic.ROOM), Map.entry("right_back", Pic.BACK), Map.entry("pass_it_along", Pic.PASS), Map.entry("all_of_us", Pic.ALL));

    /** One line of a picture: points across it, -1 to 1 and up, and how thick. */
    private record Line(float w, float... xy) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private MimicCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        MimicCompass p = new MimicCompass(c, g.pose().last().pose(), now);
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.floor();
        for (int b = 0; b < 3; b++) p.trail(b);
        for (Place at : c.places()) p.spur(at);
        p.rings();
        p.middle(level);
        int i = 0;
        for (Place at : c.places()) p.node(at, i++, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Strike a pose. */
    static void pose() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static float k01(float v) { return Math.clamp(v, 0F, 1F); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }

    // ---- What's going on

    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    private float scale(Place p) { return c.unit() * size(p.node()) * 1.05F; }
    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    /** How far along its own branch a skill is, and how far off to one side of it. */
    private float far(Place p) { int b = p.node().branch(); return (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]); }
    private float end(int b) { float end = c.r * .13F; for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, far(p)); return end; }
    private void step(float dt, Set<String> learned) {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (!key.equals(laid)) { laid = key; GLOW.clear(); struck = -99; java.util.Arrays.fill(FRONT, -1); }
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
        if (pressed) { pressed = false; if (!learned.isEmpty()) struck = now; }
    }
    private float e() { return now - struck; }
    private boolean on() { return !calm && e() >= 0 && e() < DONE; }
    private float slide() { return calm ? 0 : now % (TAU * 8) * c.r * .02F; }
    /** How somebody's standing, how lately they changed (0 to 1), and how in step they are. */
    private record Stand(float[] p, float go, float step) {}
    /** {@code late}: how far behind you they are, in seconds. Nobody's late for the last one. */
    private Stand stand(int i, float late) {
        float[] rest = REST[i % REST.length], p = rest.clone();
        if (calm) return new Stand(p, 0, 0);
        for (int j = 0; j < 2; j++) p[j] += .06F * sin((now * 1.3F + i) % TAU);
        if (!on()) return new Stand(p, 0, 0);
        float go = 0, step = 0;
        for (int j = 0; j < BEAT.length; j++) {
            float q = e() - BEAT[j] - (j < 3 ? late : 0), k = smooth(0, .16F, q);
            if (k <= 0) continue;
            for (int m = 0; m < 6; m++) p[m] = Mth.lerp(k, p[m], POSES[j][m]);
            go = Math.max(go * (1 - k), 1 - smooth(.1F, .7F, q));
            if (j == 3) step = 1 - smooth(.5F, 1.4F, q);
        }
        float b = smooth(DONE - .6F, DONE, e());
        for (int m = 0; m < 6; m++) p[m] = Mth.lerp(b, p[m], rest[m]);
        return new Stand(p, go, step);
    }
    private float late(Place p) { return .12F + OUT * (float) Math.hypot(p.x() - c.cx, p.y() - c.cy) / c.r * .8F; }

    // ---- The floor

    private void floor() {
        float right = c.left + c.width, under = c.top + c.height, q = Math.max(12, c.r * .12F);
        solid.color(NIGHT); rect(c.left, c.top, right, under);
        int i0 = (int) Math.floor((c.left - c.cx) / q), j0 = (int) Math.floor((c.top - c.cy) / q);
        for (int i = i0; c.cx + i * q < right; i++) for (int j = j0; c.cy + j * q < under; j++) {
            float x0 = Math.max(c.left, c.cx + i * q + .5F), y0 = Math.max(c.top, c.cy + j * q + .5F), x1 = Math.min(right, c.cx + (i + 1) * q - .5F), y1 = Math.min(under, c.cy + (j + 1) * q - .5F);
            if (x1 <= x0 || y1 <= y0) continue;
            solid.color(mix(0x18120B, 0x241B10, hash(i * 3.7F + j * 11.3F + 40))); rect(x0, y0, x1, y1);
        }
        oval(c.r * .8F, c.r * .8F, GOLD, .05F); oval(c.r * .45F, c.r * .45F, GOLD, .06F);
        for (float k : new float[] {.3F, .55F, .8F, 1.05F, 1.28F}) {
            float rx = Math.min(c.r * k * 1.15F, c.width * .485F * k / 1.28F), ry = Math.min(c.r * k, c.height * .485F * k / 1.28F);
            int n = 64;
            for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, t = (i + 1F) / n * TAU; line(c.cx + cos(p) * rx, c.cy + sin(p) * ry, c.cx + cos(t) * rx, c.cy + sin(t) * ry, .8F * z, GOLD, .13F); }
        }
    }
    private void oval(float rx, float ry, int rgb, float a) {
        solid.color(rgb);
        int n = 48;
        for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + 1F) / n * TAU; solid.tri(c.cx, c.cy, a, c.cx + cos(q) * rx, c.cy + sin(q) * ry, a, c.cx + cos(p) * rx, c.cy + sin(p) * ry, a); }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    // ---- What each branch runs along: a line and its reflection, a string of beads, or a heartbeat

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }
    private void bar(int b, float r0, float o0, float r1, float o1, float w, int rgb, float a) { line(px(b, r0, o0), py(b, r0, o0), px(b, r1, o1), py(b, r1, o1), w, rgb, a); }
    private void trail(int b) { run(b, end(b), false); run(b, FRONT[b], true); }
    private void run(int b, float to, boolean real) {
        float r0 = c.r * .16F, w = (real ? 1.5F : .8F) * z, a = real ? .95F : .4F, s = real ? slide() : 0;
        if (to < r0 + 4) return;
        int one = real ? GOLD : IDLE, two = real ? IVORY : IDLE;
        if (b == 0) {
            float d = 2.5F, m = s * .1F;
            for (float r = r0; r + d <= to; r += d) {
                float o = c.r * (.009F + .005F * sin(r / c.r * 24 - m)), n = c.r * (.009F + .005F * sin((r + d) / c.r * 24 - m));
                bar(b, r, o, r + d, n, w, one, a); bar(b, r, -o, r + d, -n, w * .7F, two, a * .8F);
            }
        } else if (b == 1) {
            float g = c.r * .034F;
            bar(b, r0, 0, to, 0, w * .9F, real ? UMBER : IDLE, a * .8F);
            for (float r = r0 + s % g; r < to; r += g) disc(px(b, r, 0), py(b, r, 0), c.r * (real ? .0085F : .006F), one, a);
        } else {
            float g = c.r * .13F, d = 1.6F, h = c.r * .022F;
            for (float r = r0; r + d <= to; r += d) bar(b, r, h * beat((r - s) / g), r + d, h * beat((r + d - s) / g), w, one, a);
        }
    }
    private static float beat(float at) {
        float u = at - (float) Math.floor(at);
        return u < .4F ? 0 : u < .48F ? (u - .4F) / .08F : u < .6F ? 1 - (u - .48F) / .06F : u < .66F ? -1 + (u - .6F) / .06F : 0;
    }
    /** The thread that ties somebody to their branch. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r, hang = 5 * z;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(8, (int) (Math.abs(o) / 3));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()) + hang * 4 * k0 * (1 - k0), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y()) + hang * 4 * k1 * (1 - k1);
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            if (i % 2 == 0) line(x0, y0, x1, y1, .9F * z, IDLE, .45F);
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 1.5F * z, GOLD, .95F);
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }


    /** Your pose going out across the floor, and at the end everybody's at once. */
    private void rings() {
        if (!on()) return;
        for (int j = 0; j < BEAT.length; j++) {
            float u = (e() - BEAT[j]) / (OUT * 1.15F);
            if (u > 0 && u < 1) ring(c.cx, c.cy, c.r * (j == 3 ? 1.25F * (1 - (1 - u) * (1 - u) * (1 - u)) : u), (j == 3 ? 3.2F : 1.6F) * z, j == 3 ? IVORY : GOLD, .5F * (1 - u));
        }
    }

    // ---- The pictures: each does what it does as {@code k} goes to 1

    private static float[] at(float... xy) { return xy; }
    private static float[] arc(float x, float y, float r, float from, float to, int m, float flat) {
        float[] out = new float[2 * m + 2];
        for (int i = 0; i <= m; i++) { float g = Mth.lerp(i / (float) m, from, to); out[2 * i] = x + cos(g) * r; out[2 * i + 1] = y + sin(g) * r * flat; }
        return out;
    }
    private static float[] box(float x, float y, float w, float h) { return at(x - w, y - h, x + w, y - h, x + w, y + h, x - w, y + h, x - w, y - h); }
    private static float[] rot(float a, float ox, float oy, float... p) {
        float[] out = new float[p.length];
        for (int i = 0; i + 1 < p.length; i += 2) { float u = p[i] - ox, v = p[i + 1] - oy; out[i] = ox + u * cos(a) - v * sin(a); out[i + 1] = oy + u * sin(a) + v * cos(a); }
        return out;
    }
    private static float[] ringOf(float x, float y, float r) { return arc(x, y, r, 0, TAU, 14, 1); }
    private static void arrow(List<Line> l, float x0, float y0, float x1, float y1, float h, float w) {
        float a = (float) Math.atan2(y1 - y0, x1 - x0);
        l.add(new Line(w, x0, y0, x1, y1));
        l.add(new Line(w, x1 - h * cos(a - .6F), y1 - h * sin(a - .6F), x1, y1, x1 - h * cos(a + .6F), y1 - h * sin(a + .6F)));
    }
    private static void pip(List<Line> l, float x, float y, float up) {
        l.add(new Line(.1F, ringOf(x, y + .26F, .13F)));
        l.add(new Line(.1F, x, y + .12F, x, y - .14F));
        l.add(new Line(.08F, x - .18F, y + .02F + up * .3F, x, y + .06F, x + .18F, y + .02F + up * .3F));
        l.add(new Line(.08F, x - .13F, y - .42F, x, y - .14F, x + .13F, y - .42F));
    }
    private static float[] put(float x, float y, float s, float... p) { float[] out = new float[p.length]; for (int i = 0; i + 1 < p.length; i += 2) { out[i] = x + p[i] * s; out[i + 1] = y + p[i + 1] * s; } return out; }
    private static float[] heart(float x, float y, float s) { return put(x, y, s, 0, -.5F, -.52F, .08F, -.46F, .36F, -.22F, .44F, 0, .24F, .22F, .44F, .46F, .36F, .52F, .08F, 0, -.5F); }
    private static float[] flame(float x, float y, float s) { return put(x, y, s, 0, .6F, .34F, .06F, .28F, -.34F, 0, -.5F, -.28F, -.34F, -.3F, .02F, -.1F, .16F, 0, .6F); }
    private static float[] shield(float x, float y, float s) { return put(x, y, s, -.42F, .42F, .42F, .42F, .42F, -.02F, 0, -.56F, -.42F, -.02F, -.42F, .42F); }
    private static List<Line> lines(Pic pic, float k) {
        List<Line> l = new ArrayList<>();
        switch (pic) {
            case WHIP -> { float[] w = new float[28]; for (int i = 0; i < 14; i++) { w[2 * i] = -.6F + i * .09F; w[2 * i + 1] = .26F * sin(i * .75F + k * 5) * (1 - i / 18F); } l.add(new Line(.11F, w)); l.add(new Line(.14F, ringOf(.6F, .1F * k, .07F))); }
            case FRESH -> { l.add(new Line(.1F, ringOf(0, 0, .52F))); l.add(new Line(.1F, 0, 0, 0, .36F)); l.add(new Line(.1F, rot(-k * 3, 0, 0, 0, 0, .26F, 0))); }
            case FOOL -> { l.add(new Line(.12F, shield(0, 0, 1 + .12F * k))); l.add(new Line(.12F, -.18F, 0, -.04F, -.16F, .22F, .2F)); }
            case CAMERA -> { l.add(new Line(.11F, box(0, -.06F, .52F, .34F))); l.add(new Line(.1F, ringOf(0, -.06F, .19F + .05F * k))); l.add(new Line(.1F, -.24F, .3F, -.14F, .44F, .14F, .44F, .24F, .3F)); }
            case TWICE -> { l.add(new Line(.11F, flame(-.18F - .06F * k, 0, .85F))); l.add(new Line(.09F, flame(.3F + .06F * k, -.08F, .6F))); }
            case DANCE -> { pip(l, -.26F, .04F, k); pip(l, .26F, .04F, k); l.add(new Line(.07F, -.1F, .1F, .1F, .1F)); }
            case SHADOW -> { pip(l, .2F, .06F, 0); l.add(new Line(.16F, arc(-.24F + .1F * k, -.1F, .3F, .4F, TAU - .4F, 12, 1))); }
            case CHORUS -> { for (int i = 0; i < 5; i++) { float a = HALF_PI + i * TAU / 5 + k * .6F; l.add(new Line(.12F, ringOf(.42F * cos(a), .42F * sin(a), .12F))); } l.add(new Line(.14F, ringOf(0, 0, .1F))); }
            case MEDLEY -> { float[] w = at(-.6F, -.36F, -.24F, .06F, .06F, -.12F, .5F + .1F * k, .42F); l.add(new Line(.1F, w)); for (int i = 0; i < 4; i++) l.add(new Line(.14F, ringOf(w[2 * i], w[2 * i + 1], .06F))); }
            case ENCORE -> { l.add(new Line(.12F, rot(-k * 2, 0, 0, arc(0, 0, .44F, .7F, TAU - .4F, 16, 1)))); l.add(new Line(.11F, rot(-k * 2, 0, 0, .24F, -.2F, .42F, -.14F, .52F, -.36F))); }
            case SIMON -> { l.add(new Line(.2F, -.02F, -.52F, -.02F, .18F + .1F * k)); l.add(new Line(.1F, .2F, -.5F, .2F, -.06F, -.24F, -.06F, -.24F, -.5F)); l.add(new Line(.07F, -.4F, .48F, .36F, .48F)); }
            case BETTER -> { arrow(l, -.3F, -.5F, -.3F, .02F, .18F, .09F); arrow(l, .18F, -.5F, .18F, .5F + .1F * k, .3F, .16F); }
            case EYE -> { l.add(new Line(.1F, arc(0, -.28F, .62F, .55F, PI - .55F, 10, 1))); l.add(new Line(.1F, arc(0, .28F, .62F, PI + .55F, TAU - .55F, 10, 1))); l.add(new Line(.14F, ringOf(.12F * sin(k * 6), 0, .14F))); }
            case LIGHT -> { l.add(new Line(.1F, rot(.3F * k, 0, 0, arc(-.08F, 0, .62F, -.6F, .9F, 10, 1)))); l.add(new Line(.09F, rot(.3F * k, 0, 0, -.4F, -.52F, .4F, .4F))); l.add(new Line(.1F, rot(.3F * k, 0, 0, arc(.3F, -.24F, .6F, PI * .62F, PI * 1.1F, 10, 1)))); }
            case OVER -> { l.add(new Line(.13F, flame(0, 0, 1 + .2F * k))); l.add(new Line(.1F, flame(0, -.16F, .42F))); }
            case OPEN -> l.add(new Line(.1F, 0, -.36F, -.2F, -.26F, -.6F, -.34F, -.6F, .32F, -.2F, .4F, 0, .3F, .2F, .4F, .6F, .32F, .6F, -.34F, .2F, -.26F, 0, -.36F, 0, .3F));
            case TRADE -> { arrow(l, -.42F - .1F * k, .2F, .44F + .1F * k, .2F, .22F, .11F); arrow(l, .42F + .1F * k, -.22F, -.44F - .1F * k, -.22F, .22F, .11F); }
            case SENSE -> { l.add(new Line(.14F, ringOf(0, 0, .1F))); for (float r : new float[] {.32F, .56F}) { l.add(new Line(.1F, arc(0, 0, r + .08F * k, -.7F, .7F, 8, 1))); l.add(new Line(.1F, arc(0, 0, r + .08F * k, PI - .7F, PI + .7F, 8, 1))); } }
            case TWO -> { l.add(new Line(.1F, flame(-.3F, 0, .72F))); l.add(new Line(.1F, rot(.3F * k, .06F, -.3F, .06F, -.3F, .62F, .36F, .62F, 0, .4F, -.04F, .42F, -.26F, .06F, -.3F))); }
            case GHOST -> { pip(l, 0, .04F, k); l.add(new Line(.05F, -.6F, .62F, -.4F, .54F, -.2F, .62F, 0, .54F, .2F, .62F, .4F, .54F, .6F, .62F)); }
            case BURDEN -> { l.add(new Line(.1F, 0, -.5F, 0, .34F)); l.add(new Line(.1F, rot(.25F * sin(k * 6), 0, .34F, -.5F, .34F, .5F, .34F))); l.add(new Line(.1F, arc(-.46F, .1F, .2F, PI, TAU, 8, 1))); l.add(new Line(.1F, arc(.46F, .1F, .2F, PI, TAU, 8, 1))); l.add(new Line(.1F, -.24F, -.52F, .24F, -.52F)); }
            case CALM -> { for (int i = 0; i < 3; i++) { float[] w = new float[26]; for (int j = 0; j < 13; j++) { w[2 * j] = -.54F + j * .09F; w[2 * j + 1] = .26F - .26F * i + .09F * sin(j * .9F + i + k * 5); } l.add(new Line(.1F, w)); } }
            case ECHO -> { l.add(new Line(.11F, heart(-.2F - .05F * k, .05F, .8F))); l.add(new Line(.09F, heart(.32F + .05F * k, -.1F, .5F))); }
            case SURGE -> l.add(new Line(.12F, -.64F, 0, -.34F, 0, -.2F, .4F + .15F * k, 0, -.44F - .1F * k, .16F, .2F, .28F, 0, .64F, 0));
            case BREATH -> { l.add(new Line(.1F, ringOf(-.3F, .06F, .24F + .06F * k))); l.add(new Line(.1F, ringOf(.3F, .06F, .24F + .06F * k))); l.add(new Line(.07F, 0, .5F, 0, -.44F)); }
            case PAIN -> { l.add(new Line(.11F, heart(0, 0, 1.05F))); arrow(l, .7F, .62F, .12F - .05F * k, .04F - .05F * k, .22F, .1F); }
            case ROOM -> { l.add(new Line(.1F, shield(0, .02F, 1.15F + .1F * k))); l.add(new Line(.1F, ringOf(-.16F, .12F, .09F))); l.add(new Line(.1F, ringOf(.16F, .12F, .09F))); }
            case BACK -> { l.add(new Line(.12F, arc(.14F, 0, .32F, -HALF_PI, HALF_PI, 10, 1))); arrow(l, .14F, .32F, -.42F - .12F * k, .32F, .24F, .13F); l.add(new Line(.07F, .14F, -.32F, -.3F, -.32F)); }
            case PASS -> { l.add(new Line(.11F, ringOf(0, 0, .17F))); arrow(l, -.66F, 0, -.26F, 0, .16F, .09F); arrow(l, .26F, 0, .66F + .06F * k, 0, .16F, .09F); }
            case ALL -> { for (int i = 0; i < 4; i++) { float x = -.42F + .28F * i, y = i % 3 != 0 ? .12F : 0; l.add(new Line(.1F, ringOf(x, .24F + y + .06F * k, .1F))); l.add(new Line(.12F, x, .12F + y, x, -.3F)); } l.add(new Line(.09F, -.6F, -.46F, .6F, -.46F)); }
        }
        return l;
    }
    private void picture(List<Line> lines, float x, float y, float s, int rgb, float a) {
        if (a <= .01F) return;
        for (Line l : lines) {
            float w = Math.max(.8F, l.w * s * 1.25F);
            for (int i = 0; i + 3 < l.xy.length; i += 2) line(x + l.xy[i] * s, y - l.xy[i + 1] * s, x + l.xy[i + 2] * s, y - l.xy[i + 3] * s, w, rgb, a);
            // Where one stretch meets the next, only if it's thick enough to show a corner.
            if (w > 1.6F) for (int i = 0; i + 1 < l.xy.length; i += 2) disc(x + l.xy[i] * s, y - l.xy[i + 1] * s, w * .5F, rgb, a);
        }
    }

    // ---- A skill: somebody, seen from the front, with room for a picture on them

    /** How they're drawn: what their body, their arms and legs, and their head are filled with, their edge, and whether that's in dashes. */
    private record Ink(int fill, int limb, int head, float full, int edge, float line, float w, boolean dashed) {}

    /** {@code s}: half as wide as their body. */
    private void body(float x, float y, float s, float[] p, Ink ink) {
        for (int i = 1; i >= -1; i -= 2) limb(x, y, s, p, ink, i * .42F, .72F, i * p[i > 0 ? 2 : 3], 1.05F, .3F);
        for (int i = 1; i >= -1; i -= 2) limb(x, y, s, p, ink, i * .98F, -.62F, i * p[i > 0 ? 0 : 1], 1.15F, .24F);
        shape(x, y, s, p, ink, ink.fill, -.78F, -.86F, .78F, -.86F, .78F, .86F, -.78F, .86F);
        shape(x, y, s, p, ink, ink.head, -.48F, -1.84F, .48F, -1.84F, .48F, -.9F, -.48F, -.9F);
    }
    private void limb(float x, float y, float s, float[] p, Ink ink, float u, float v, float a, float l, float w) {
        float ca = cos(a), sa = sin(a);
        shape(x, y, s, p, ink, ink.limb, u - w * ca, v + w * sa, u + w * ca, v - w * sa, u + w * ca + l * sa, v - w * sa + l * ca, u - w * ca + l * sa, v + w * sa + l * ca);
    }
    private static float bx(float x, float s, float[] p, float u, float v) { return x + (u * cos(p[4]) - v * sin(p[4])) * s; }
    private static float by(float y, float s, float[] p, float u, float v) { return y + (u * sin(p[4]) + v * cos(p[4]) - p[5]) * s; }
    private void shape(float x, float y, float s, float[] pose, Ink ink, int fill, float... uv) {
        int n = uv.length / 2;
        float[] p = new float[uv.length];
        for (int i = 0; i < n; i++) { p[2 * i] = bx(x, s, pose, uv[2 * i], uv[2 * i + 1]); p[2 * i + 1] = by(y, s, pose, uv[2 * i], uv[2 * i + 1]); }
        solid.color(fill);
        // Either way round, whichever arm it is.
        for (int i = 1; i + 1 < n; i++) { solid.tri(p[0], p[1], ink.full, p[2 * i], p[2 * i + 1], ink.full, p[2 * i + 2], p[2 * i + 3], ink.full); solid.tri(p[0], p[1], ink.full, p[2 * i + 2], p[2 * i + 3], ink.full, p[2 * i], p[2 * i + 1], ink.full); }
        if (ink.line <= .01F) return;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float x0 = p[2 * i], y0 = p[2 * i + 1], x1 = p[2 * j], y1 = p[2 * j + 1];
            int bits = ink.dashed ? Math.max(1, Math.round((float) Math.hypot(x1 - x0, y1 - y0) / Math.max(2.5F, s * .5F))) : 1;
            for (int q = 0; q < bits; q++) { float k0 = (float) q / bits, k1 = (q + (ink.dashed ? .62F : 1)) / bits; line(Mth.lerp(k0, x0, x1), Mth.lerp(k0, y0, y1), Mth.lerp(k1, x0, x1), Mth.lerp(k1, y0, y1), ink.w, ink.edge, ink.line); }
        }
    }
    /** Round their feet: a shadow, or the ring an active stands in. */
    private void under(float x, float y, float rx, float ry, int rgb, float a) {
        solid.color(rgb);
        for (int i = 0; i < 18; i++) { float p = i / 18F * TAU, q = (i + 1) / 18F * TAU; solid.tri(x, y, a, x + cos(q) * rx, y + sin(q) * ry, a, x + cos(p) * rx, y + sin(p) * ry, a); }
    }

    private void node(Place p, int i, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        float l = lit(p), x = p.x(), y = p.y();
        boolean got = l > .02F;
        Stand st = got ? stand(i, late(p)) : new Stand(REST[0], 0, 0);
        float go = st.go, s = scale(p) * .68F * (got && l < 1 ? .7F + .3F * k01(l * 1.6F) + .18F * sin(l * PI) : 1) * (1 + .08F * go);
        int col = THEIRS[(i * 3 + n.branch()) % THEIRS.length], glow = mix(GOLD, IVORY, st.step);
        if (picked) light.blob(x, y, s * 3.8F, s * 3.8F, glow, .42F);
        else if (got) light.blob(x, y, s * (2.8F + go), s * (2.8F + go), glow, (.18F + .32F * go) * l);
        // The signature's got a ring of people round it.
        if (n.signature()) for (int j = 0; j < 10; j++) {
            float a = j * TAU / 10 + (calm || !got ? 0 : now % (TAU * 4) * .25F);
            int theirs = THEIRS[j % THEIRS.length], in = got ? mix(DARK, theirs, .35F) : DARK;
            body(x + s * 2.75F * cos(a), y + s * 2.53F * sin(a), s * .24F, st.p, new Ink(in, in, in, 1, got ? mix(theirs, IVORY, st.step) : IDLE, got ? 1 : .55F, .7F * z, false));
        }
        Ink ink = got ? new Ink(mix(DARK, col, .26F + .25F * go), mix(DARK, col, .58F + .25F * go), mix(DARK, col, .74F + .2F * go), 1, mix(GOLD, IVORY, Math.max(st.step, .2F * go)), 1, z, false)
                : new Ink(DARK, DARK, DARK, .96F, IDLE, far ? .5F : .95F, .8F * z, true);
        if (got) under(x, y + s * 1.85F, s * 1.2F, s * .28F, 0x000000, .38F);
        // The last of a branch is two of them, in step.
        if (n.capstone()) body(x + s * 1.1F, y - s * .3F, s * .92F, st.p, got ? new Ink(ink.fill, ink.limb, ink.head, 1, IVORY, 1, z, false) : ink);
        if (n.active()) {
            float a = got ? .95F : .55F;
            for (int j = 0; j < 22; j++) { float u = j / 22F * TAU, v = (j + 1) / 22F * TAU; line(x + cos(u) * s * 1.5F, y + s * 1.85F + sin(u) * s * .42F, x + cos(v) * s * 1.5F, y + s * 1.85F + sin(v) * s * .42F, z, got ? GOLD : IDLE, a); }
        }
        body(x, y, s, st.p, ink);
        picture(lines(DOES.getOrDefault(n.id().substring("empathic_mimicry_".length()), Pic.ALL), go), x, y - st.p[5] * s, s * .74F, got ? mix(IVORY, WHITE, .4F * go) : IDLE, got ? 1 : far ? .45F : .8F);
        // You could have this one now: it's looking at you.
        if (ready) {
            float u = calm ? .5F : .5F + .5F * sin((now * 3 + x * .01F) % TAU), r = s * (2 + .1F * u) * (n.signature() ? 1.6F : 1);
            for (int j = 0; j < 4; j++) bow(x, y, r, j * HALF_PI + PI / 4 - .32F, j * HALF_PI + PI / 4 + .32F, 1.2F * z, IVORY, .35F + .6F * u);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) { float u = (now - r.at()) / .8F; if (u > 0 && u < 1) ring(x, y, s * (1 + 2.2F * u), 1.6F * z, IVORY, 1 - u); }
    }

    // ---- The middle: you. There's a thread round you for every core move you've got by now

    private void middle(int level) {
        float r = c.r * .056F, x = c.cx, y = c.cy;
        Stand st = stand(3, 0);
        int gold = mix(GOLD, IVORY, st.step);
        light.blob(x, y, r * 4, r * 4, gold, .34F + .3F * st.go);
        under(x, y + r * 1.85F, r * 1.3F, r * .3F, 0x000000, .4F);
        body(x, y, r, st.p, new Ink(0x161C2C, 0x161C2C, 0xCE9E76, 1, gold, 1, 1.3F * z, false));
        shape(x, y, r, st.p, new Ink(0, 0, 0, 1, 0, 0, 0, false), 0x3A261A, -.52F, -1.9F, .52F, -1.9F, .52F, -1.6F, -.52F, -1.6F);
        for (int i = -1; i < 2; i += 2) shape(x, y, r, st.p, new Ink(0, 0, 0, 1, 0, 0, 0, false), DARK, i * .2F - .08F, -1.4F, i * .2F + .08F, -1.4F, i * .2F + .08F, -1.24F, i * .2F - .08F, -1.24F);
        int[] at = {1, 1, 3, 6, 10}, of = {0, 1, 2, 5, 6};
        for (int i = 0; i < 5; i++) {
            boolean got = level >= at[i];
            float v = -.6F + .3F * i, a = got ? .8F + .2F * (calm ? 1 : sin((now * 2 - i) % TAU)) : .7F, w = r * (got ? .15F : .07F);
            for (int j = 0; j < 6; j++) {
                float k0 = j / 6F, k1 = (j + 1) / 6F, v0 = v + .06F * k0 + .4F * k0 * (1 - k0), v1 = v + .06F * k1 + .4F * k1 * (1 - k1), u0 = -.62F + 1.24F * k0, u1 = -.62F + 1.24F * k1;
                line(bx(x, r, st.p, u0, v0), by(y, r, st.p, u0, v0), bx(x, r, st.p, u1, v1), by(y, r, st.p, u1, v1), w, got ? THEIRS[of[i]] : UMBER, a);
            }
        }
    }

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
        int n = Math.max(8, (int) (r * 1.6F));
        for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + 1F) / n * TAU; solid.tri(x, y, a, x + cos(p) * r, y + sin(p) * r, a, x + cos(q) * r, y + sin(q) * r, a); }
    }
    private void ring(float x, float y, float r, float w, int rgb, float a) {
        if (a <= .01F || r < .5F) return;
        int n = Math.max(14, (int) (r * 1.6F) + 8);
        for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + 1F) / n * TAU; line(x + cos(p) * r, y + sin(p) * r, x + cos(q) * r, y + sin(q) * r, w, rgb, a); }
    }
    private void bow(float x, float y, float r, float from, float to, float w, int rgb, float a) {
        int n = Math.max(6, (int) (r * (to - from) * .5F) + 4);
        for (int i = 0; i < n; i++) { float p = Mth.lerp(i / (float) n, from, to), q = Mth.lerp((i + 1F) / n, from, to); line(x + cos(p) * r, y + sin(p) * r, x + cos(q) * r, y + sin(q) * r, w, rgb, a); }
    }
}
