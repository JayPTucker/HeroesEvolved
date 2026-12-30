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
 * Telekinesis's skill tree, drawn as {@code tools/effect-sketches/telekinesis-rework-tree.html} settled it: a dark floor with a rug on it, seen
 * from above, and a hand for every skill. The ones you haven't got are only half open, in dashes. Yours is in the middle, and it has a finger
 * for every core move your Level has given you. Its idea is the power's own: press the coin in your palm, and it's thrown out along every branch, from one
 * hand to the next, and back. Whichever hand it lands in closes on it, and its picture does what the skill does.
 */
final class KineticCompass {
    /** Orchid is the hand, plum is its grip, bone is what's in it: the power's own colours. */
    private static final int WHITE = 0xFFFFFF, ORCHID = 0xC98BD6, PALE = 0xF3D6FA, BONE = 0xF6ECD8, PLUM = 0x5C2662, DARK = 0x221328, NIGHT = 0x0D0910, IDLE = 0x8C7494;
    /** Seconds it takes the coin to get from the middle to the edge, and when it's all over. */
    private static final float OUT = 2.6F, DONE = 6.2F, PI = (float) Math.PI;

    /** What each skill does, small. */
    private enum Pic { FLICK, CAROM, HUG, BOWL, STRING, THUNDER, CLAPS, DROP, FIRE, PLATE, SPIKE, HAMMER, CHEST, PIN, BOTH, CORNER, SQUEEZE, TORCH, PICK, HANDS_UP, LEND, SOFT, STEP, STILL, LIFT, TOSS, GLOVE, BACK, HOVER, BOAT }
    private static final Map<String, Pic> DOES = Map.ofEntries(Map.entry("flick", Pic.FLICK), Map.entry("1_2", Pic.CAROM), Map.entry("1_1", Pic.HUG), Map.entry("1_0", Pic.BOWL), Map.entry("on_a_string", Pic.STRING),
            Map.entry("thunderclap", Pic.THUNDER), Map.entry("round_of_applause", Pic.CLAPS), Map.entry("skyfall", Pic.DROP), Map.entry("hot_potato", Pic.FIRE), Map.entry("plate_spinner", Pic.PLATE),
            Map.entry("iron_rain", Pic.SPIKE), Map.entry("anythings_a_hammer", Pic.HAMMER), Map.entry("retrieve", Pic.CHEST), Map.entry("0_1", Pic.PIN), Map.entry("pickpocket", Pic.BOTH),
            Map.entry("long_reach", Pic.CORNER), Map.entry("white_knuckles", Pic.SQUEEZE), Map.entry("hold_that", Pic.TORCH), Map.entry("busy_hands", Pic.PICK), Map.entry("hands_up", Pic.HANDS_UP),
            Map.entry("lend_a_hand", Pic.LEND), Map.entry("0_0", Pic.SOFT), Map.entry("2_1", Pic.STEP), Map.entry("bastion", Pic.STILL), Map.entry("up_you_get", Pic.LIFT), Map.entry("catch_me", Pic.TOSS),
            Map.entry("butterfingers", Pic.GLOVE), Map.entry("with_interest", Pic.BACK), Map.entry("weightless", Pic.HOVER), Map.entry("look_no_hands", Pic.BOAT));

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

    private KineticCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        KineticCompass p = new KineticCompass(c, g.pose().last().pose(), now);
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.floor();
        for (int b = 0; b < 3; b++) p.trail(b);
        for (Place at : c.places()) p.spur(at);
        p.middle(level);
        int i = 0;
        for (Place at : c.places()) p.node(at, i++, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.coins(learned);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Throw it. */
    static void toss() { pressed = true; }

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
    private float share(Place p) { int b = p.node().branch(); return far(p) / Math.max(1, end(b)); }
    /** When it gets to this one on the way out, and on the way back. */
    private float goes(Place p) { return .35F + OUT * share(p) + (p.index() % 2 == 1 ? .1F : 0); }
    private float back(Place p) { return DONE - .7F - 1.7F * share(p); }
    /** How far off this one's gone. */
    private float off(Place p) { return on() ? Math.max(jump(goes(p)), .7F * jump(back(p))) : 0; }
    private float jump(float s) { float e = e(); return e < s ? 0 : e < s + .12F ? (e - s) / .12F : 1 - smooth(s + .35F, s + 1, e); }
    /** Seconds since it last went off, or lots. */
    private float since(Place p) { if (!on()) return 99; float a = goes(p), b = back(p); return e() < a ? 99 : e() < b ? e() - a : e() - b; }
    private float slide() { return calm ? 0 : now % (TAU * 8) * c.r * .02F; }

    // ---- The floor, and the rug on it

    private void floor() {
        float right = c.left + c.width, under = c.top + c.height, pw = Math.max(20, c.r * .16F), ph = pw * 4;
        solid.color(NIGHT); rect(c.left, c.top, right, under);
        for (int j = 0; c.left + j * pw < right; j++) for (int i = 0; ; i++) {
            float x = c.left + j * pw, y0 = c.top - ph * hash(j * 3.1F + 2) + i * ph, y1 = Math.min(under, y0 + ph - 1);
            if (y0 >= under) break;
            if (y1 <= c.top) continue;
            solid.color(mix(0x1A111B, 0x241824, hash(j * 5.3F + i + 3))); rect(x, Math.max(c.top, y0), Math.min(right, x + pw - 1), y1);
        }
        int[] rgb = {PLUM, NIGHT, PLUM, ORCHID, ORCHID, ORCHID};
        float[] at = {1.3F, 1.24F, 1.2F, .9F, .62F, .36F}, a = {.34F, .35F, .42F, .05F, .05F, .07F};
        for (int i = 0; i < at.length; i++) oval(rugX(at[i]), rugY(at[i]), rgb[i], a[i]);
        for (float k : new float[] {1.27F, 1.06F}) {
            int n = k > 1.2F ? 150 : 72;
            for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + (k > 1.2F ? .4F : .56F)) / n * TAU; line(c.cx + cos(p) * rugX(k), c.cy + sin(p) * rugY(k), c.cx + cos(q) * rugX(k), c.cy + sin(q) * rugY(k), z, PALE, k > 1.2F ? .3F : .12F); }
        }
    }
    private float rugX(float k) { return Math.min(c.r * k * 1.15F, c.width * .485F * k / 1.3F); }
    private float rugY(float k) { return Math.min(c.r * k, c.height * .485F * k / 1.3F); }
    private void oval(float rx, float ry, int rgb, float a) {
        solid.color(rgb);
        int n = 48;
        for (int i = 0; i < n; i++) { float p = i / (float) n * TAU, q = (i + 1F) / n * TAU; solid.tri(c.cx, c.cy, a, c.cx + cos(q) * rx, c.cy + sin(q) * ry, a, c.cx + cos(p) * rx, c.cy + sin(p) * ry, a); }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    // ---- What each branch runs along: a row of knocks, a thread, or a row of rings going up

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }
    private void bar(int b, float r0, float o0, float r1, float o1, float w, int rgb, float a) { line(px(b, r0, o0), py(b, r0, o0), px(b, r1, o1), py(b, r1, o1), w, rgb, a); }
    private void trail(int b) { run(b, end(b), false); run(b, FRONT[b], true); }
    private void run(int b, float to, boolean real) {
        float r0 = c.r * .16F, w = (real ? 1.6F : .8F) * z, a = real ? .95F : .4F, s = real ? slide() : 0;
        if (to < r0 + 4) return;
        int one = real ? ORCHID : IDLE, two = real ? PLUM : IDLE;
        if (b == 0) {
            float g = c.r * .036F, h = c.r * .014F;
            bar(b, r0, 0, to, 0, w * (real ? 2 : 1), two, a * .8F);
            for (float r = r0 + s % g; r < to; r += g) { bar(b, r, -h, r + g * .4F, 0, w, one, a); bar(b, r + g * .4F, 0, r, h, w, one, a); }
        } else if (b == 1) {
            float h = c.r * .011F, d = 2.5F, hold = s * .08F;
            for (float r = r0; r + d <= to; r += d) { float p = r / c.r * 26 - hold, q = (r + d) / c.r * 26 - hold; bar(b, r, -h * sin(p), r + d, -h * sin(q), w * 1.3F, two, a); }
            for (float r = r0; r + d <= to; r += d) { float p = r / c.r * 26 - hold, q = (r + d) / c.r * 26 - hold; bar(b, r, h * sin(p), r + d, h * sin(q), w * .8F, real ? PALE : IDLE, a); }
        } else {
            float g = c.r * .042F;
            for (float r = r0 + s % g; r < to; r += g) {
                float x = px(b, r, 0), y = py(b, r, 0), l = a * (real && !calm ? .6F + .4F * sin((r / c.r * 20 - now * 2) % TAU) : 1);
                for (int i = 0; i < 10; i++) { float p = i / 10F * TAU, q = (i + 1) / 10F * TAU; line(x + cos(p) * c.r * .016F, y + sin(p) * c.r * .007F, x + cos(q) * c.r * .016F, y + sin(q) * c.r * .007F, w * .8F, one, l); }
            }
        }
    }
    /** The bit of thread that ties a hand to its branch. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(8, (int) (Math.abs(o) / 3));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            if (i % 2 == 0) line(x0, y0, x1, y1, .9F * z, IDLE, .45F);
            if (l >= k1 - .001F) { line(x0, y0, x1, y1, 2.8F * z, PLUM, .95F); line(x0, y0, x1, y1, .9F * z, PALE, .9F); }
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    /** The coin, wherever it's got to: up in the air between two hands, with its shadow on the rug. */
    private void coins(Set<String> learned) {
        if (!on()) return;
        float e = e();
        for (int b = 0; b < 3; b++) {
            float end = end(b);
            List<Place> has = new ArrayList<>();
            for (Place p : c.places()) if (p.node().branch() == b && learned.contains(p.node().id())) has.add(p);
            has.sort(java.util.Comparator.comparingDouble(this::far));
            for (float r : new float[] {(e - .35F) / OUT * end, e > DONE - 2.6F ? (DONE - .7F - e) / 1.7F * end : -1}) {
                if (r < c.r * .05F || r > FRONT[b]) continue;
                float ar = 0, ax = c.cx, ay = c.cy, br = 0, bx = c.cx, by = c.cy;
                for (Place p : has) { if (far(p) <= r) { ar = br = far(p); ax = bx = p.x(); ay = by = p.y(); } else { br = far(p); bx = p.x(); by = p.y(); break; } }
                float u = br > ar ? k01((r - ar) / (br - ar)) : 0, h = sin(PI * u), x = Mth.lerp(u, ax, bx), y = Mth.lerp(u, ay, by), s = 4.6F * z * (1 + .9F * h), w = .25F + .75F * Math.abs(cos(e * 11));
                disc(x + 4 * h, y + 10 * h * z, s, 0x000000, .35F);
                light.blob(x, y, s * 3, s * 3, BONE, .6F);
                coin(x, y, s * w, s);
            }
        }
    }
    private void coin(float x, float y, float rx, float ry) {
        solid.color(BONE);
        for (int i = 0; i < 14; i++) { float p = i / 14F * TAU, q = (i + 1) / 14F * TAU; solid.tri(x, y, 1, x + cos(q) * rx, y + sin(q) * ry, 1, x + cos(p) * rx, y + sin(p) * ry, 1); }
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
    private static float[] zig(float y0, float y1, float w, int n) { float[] out = new float[2 * n + 2]; for (int i = 0; i <= n; i++) { out[2 * i] = i % 2 == 1 ? w : -w; out[2 * i + 1] = Mth.lerp(i / (float) n, y0, y1); } return out; }
    private static float[] ringOf(float x, float y, float r) { return arc(x, y, r, 0, TAU, 14, 1); }
    private static void arrow(List<Line> l, float x0, float y0, float x1, float y1, float h, float w) {
        float a = (float) Math.atan2(y1 - y0, x1 - x0);
        l.add(new Line(w, x0, y0, x1, y1));
        l.add(new Line(w, x1 - h * cos(a - .6F), y1 - h * sin(a - .6F), x1, y1, x1 - h * cos(a + .6F), y1 - h * sin(a + .6F)));
    }
    private static void man(List<Line> l, float x, float y, boolean up) {
        float h = up ? .4F : -.08F;
        l.add(new Line(.1F, ringOf(x, y + .3F, .12F)));
        l.add(new Line(.1F, x, y + .16F, x, y - .14F));
        l.add(new Line(.08F, x - .24F, y + h, x, y + .08F, x + .24F, y + h));
        l.add(new Line(.08F, x - .16F, y - .46F, x, y - .14F, x + .16F, y - .46F));
    }
    private static List<Line> lines(Pic pic, float k) {
        List<Line> l = new ArrayList<>();
        switch (pic) {
            case FLICK -> { l.add(new Line(.15F, -.6F, -.3F, -.2F, -.3F, .05F + .2F * k, .02F + .2F * k)); l.add(new Line(.12F, ringOf(.36F + .2F * k, .2F + .2F * k, .17F))); }
            case CAROM -> { l.add(new Line(.13F, .5F, -.55F, .5F, .55F)); l.add(new Line(.09F, -.5F, .4F, .38F, .06F, -.2F - .3F * k, -.3F - .1F * k)); }
            case HUG -> {
                l.add(new Line(.13F, arc(-.1F + .1F * k, 0, .52F - .12F * k, PI * .62F, PI * 1.38F, 10, 1))); l.add(new Line(.13F, arc(.1F - .1F * k, 0, .52F - .12F * k, -PI * .38F, PI * .38F, 10, 1)));
                l.add(new Line(.1F, ringOf(-.09F, .07F, .08F))); l.add(new Line(.1F, ringOf(.1F, .02F, .08F))); l.add(new Line(.1F, ringOf(-.02F, -.14F, .08F)));
            }
            case BOWL -> { l.add(new Line(.13F, ringOf(-.32F + .3F * k, -.18F, .24F))); for (int i = 0; i < 3; i++) { float x = .2F + .2F * i; l.add(new Line(.12F, rot(-k * (.5F + .2F * i), x, -.42F, x, -.42F, x, .3F))); } }
            case STRING -> { l.add(new Line(.12F, ringOf(.38F - .4F * k, .24F, .18F))); l.add(new Line(.06F, -.55F, -.4F, -.35F, -.05F, -.1F, -.2F, .22F - .4F * k, .14F)); }
            case THUNDER -> {
                l.add(new Line(.13F, -.1F + .05F * k, -.4F, -.1F + .05F * k, .4F)); l.add(new Line(.13F, .1F - .05F * k, -.4F, .1F - .05F * k, .4F));
                l.add(new Line(.08F, arc(0, 0, .5F + .15F * k, -.7F, .7F, 8, 1))); l.add(new Line(.08F, arc(0, 0, .5F + .15F * k, PI - .7F, PI + .7F, 8, 1)));
            }
            case CLAPS -> { for (int i = 0; i < 3; i++) { float x = -.42F + .34F * i, h = .2F + .12F * i; l.add(new Line(.1F + .05F * i, x, -h, x, h + .1F * k)); } }
            case DROP -> { arrow(l, 0, .58F - .3F * k, 0, -.16F - .14F * k, .26F, .14F); l.add(new Line(.08F, arc(0, -.42F, .52F, 0, TAU, 18, .32F))); }
            case FIRE -> { l.add(new Line(.11F, 0, .58F + .1F * k, .34F, .08F, .3F, -.34F, 0, -.52F, -.3F, -.34F, -.3F, .02F, -.12F, .16F, 0, .58F + .1F * k)); l.add(new Line(.08F, 0, -.42F, .08F, -.1F, 0, .08F)); }
            case PLATE -> { l.add(new Line(.09F, 0, -.6F, 0, .2F)); l.add(new Line(.14F, rot(.25F * sin(k * 9), 0, .24F, -.5F, .26F, .5F, .26F))); l.add(new Line(.07F, arc(0, .42F, .22F, .4F, PI - .4F, 8, .5F))); }
            case SPIKE -> { for (float x : new float[] {-.4F, 0, .4F}) arrow(l, x, .5F - .2F * k, x, -.24F - .14F * k, .17F, .1F); l.add(new Line(.1F, -.6F, -.5F, .6F, -.5F)); }
            case HAMMER -> { l.add(new Line(.12F, rot(-.9F * k, 0, -.6F, 0, -.6F, 0, .3F))); l.add(new Line(.3F, rot(-.9F * k, 0, -.6F, -.34F, .3F, .34F, .3F))); }
            case CHEST -> { l.add(new Line(.1F, box(0, -.2F, .46F, .24F))); l.add(new Line(.1F, rot(.6F * k, -.46F, .08F, -.46F, .08F, -.46F, .34F, .46F, .34F, .46F, .08F))); l.add(new Line(.1F, 0, .02F, 0, -.12F)); }
            case PIN -> { l.add(new Line(.07F, 0, .02F, 0, -.58F - .05F * k)); l.add(new Line(.12F, -.3F, .02F, .3F, .02F)); l.add(new Line(.12F, box(0, .32F, .17F, .2F))); }
            case BOTH -> {
                float o = .1F * k;
                l.add(new Line(.1F, -.5F - o, -.5F, -.06F - o, .5F)); l.add(new Line(.1F, -.52F - o, -.18F, -.24F - o, -.32F));
                l.add(new Line(.1F, .1F + o, .4F, .54F + o, .4F, .54F + o, -.1F, .32F + o, -.46F, .1F + o, -.1F, .1F + o, .4F));
            }
            case CORNER -> { l.add(new Line(.08F, box(-.12F, .02F, .2F, .46F))); l.add(new Line(.12F, -.62F, -.62F, .3F, -.62F, .3F, .1F + .25F * k, .52F, .3F + .2F * k)); }
            case SQUEEZE -> { l.add(new Line(.12F, ringOf(0, 0, .26F - .08F * k))); for (int i = 0; i < 4; i++) { float a = i * HALF_PI + PI / 4, q = .62F - .14F * k; l.add(new Line(.13F, q * cos(a), q * sin(a), (q - .22F) * cos(a), (q - .22F) * sin(a))); } }
            case TORCH -> { l.add(new Line(.15F, 0, -.55F, 0, .1F)); l.add(new Line(.09F, 0, .62F + .1F * k, .2F, .3F, 0, .14F, -.2F, .3F, 0, .62F + .1F * k)); l.add(new Line(.07F, -.4F, -.55F, .4F, -.55F)); }
            case PICK -> { float a = -.5F + .8F * k; l.add(new Line(.11F, rot(a, 0, -.5F, 0, -.6F, 0, .42F))); l.add(new Line(.13F, rot(a, 0, -.5F, arc(0, -.1F, .56F, PI * .24F, PI * .76F, 10, 1)))); }
            case HANDS_UP -> man(l, 0, .02F + .06F * k, true);
            case LEND -> { l.add(new Line(.11F, ringOf(-.2F - .08F * k, 0, .28F))); l.add(new Line(.11F, ringOf(.2F + .08F * k, 0, .28F))); }
            case SOFT -> { l.add(new Line(.13F, arc(0, .2F - .16F * k, .52F, PI + .3F, TAU - .3F, 10, 1))); arrow(l, 0, .62F, 0, .04F - .1F * k, .2F, .09F); }
            case STEP -> { for (int i = 0; i < 3; i++) { float x = -.5F + .34F * i + .1F * k; l.add(new Line(.12F, x, -.4F, x + .3F, 0, x, .4F)); } }
            case STILL -> { l.add(new Line(.07F, ringOf(0, 0, .5F))); arrow(l, -.3F, .1F * k, .3F, -.1F * k, .18F, .1F); }
            case LIFT -> { man(l, -.18F, .08F + .14F * k, false); arrow(l, .36F, -.42F, .36F, .34F + .2F * k, .2F, .1F); l.add(new Line(.1F, -.48F, -.52F + .14F * k, .12F, -.52F + .14F * k)); }
            case TOSS -> { float a = PI - .4F - 2.3F * k; l.add(new Line(.07F, arc(0, -.34F, .5F, .2F, PI - .2F, 12, 1.4F))); l.add(new Line(.14F, ringOf(.5F * cos(a), -.34F + .7F * sin(a), .13F))); l.add(new Line(.1F, arc(.46F, -.3F, .2F, PI, TAU, 8, 1))); }
            case GLOVE -> { l.add(new Line(.13F, ringOf(0, .2F - .16F * k, .26F))); l.add(new Line(.12F, arc(0, .04F, .56F, PI + .35F, TAU - .35F, 12, 1))); }
            case BACK -> { l.add(new Line(.13F, arc(.1F, 0, .34F, -HALF_PI, HALF_PI, 10, 1))); arrow(l, .1F, .34F, -.42F - .12F * k, .34F, .24F, .14F); l.add(new Line(.07F, .1F, -.34F, -.3F, -.34F)); }
            case HOVER -> { man(l, 0, .16F + .08F * k, false); l.add(new Line(.07F, -.5F, -.56F, -.16F, -.56F)); l.add(new Line(.07F, .16F, -.56F, .5F, -.56F)); }
            case BOAT -> { float u = .12F * k; l.add(new Line(.12F, -.55F, .05F + u, -.34F, -.28F + u, .34F, -.28F + u, .55F, .05F + u, -.55F, .05F + u)); l.add(new Line(.1F, ringOf(0, .34F + u, .12F))); l.add(new Line(.05F, -.3F, -.56F, .3F, -.56F)); }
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

    // ---- A skill: a hand, palm up, seen from above

    /** How it's drawn: what it's filled with (a colour for each finger and the thumb, if they differ), its edge, and whether that's in dashes. */
    private record Ink(int fill, float full, int edge, float line, float w, boolean dashed, boolean over, int[] each) {}
    private static final float[][] FINGER = {{-.69F, .74F}, {-.23F, .92F}, {.23F, .88F}, {.69F, .62F}};

    /** {@code s}: half its palm. {@code a}: the way its fingers point. {@code side}: which hand it is. {@code open}: how open each finger is, and the thumb last. */
    private void hand(float x, float y, float s, float a, int side, Ink ink, float... open) {
        for (int i = 0; i < 4; i++) { float e = open[i], v = FINGER[i][0] * side, l = FINGER[i][1]; if (e > .3F) slab(x, y, s, a, .92F, v, .92F + l * e, v * (1 + .14F * e), ink, i); }
        if (open[4] > .3F) { float e = open[4]; slab(x, y, s, a, -.25F, -.86F * side, -.25F + .75F * e, (-.86F - .62F * e) * side, ink, 4); }
        shape(x, y, s, a, ink, ink.fill, -.86F, -.8F * side, .8F, -.94F * side, .95F, 0, .8F, .94F * side, -.86F, .8F * side);
        // Shut, the fingers are over the palm.
        if (ink.over) for (int i = 0; i < 4; i++) { float v = FINGER[i][0] * side; if (open[i] <= .3F) slab(x, y, s, a, .98F, v, .3F, v * .92F, ink, i); }
    }
    private void hand(float x, float y, float s, float a, int side, Ink ink, float open) { hand(x, y, s, a, side, ink, open, open, open, open, open); }
    private void slab(float x, float y, float s, float a, float u0, float v0, float u1, float v1, Ink ink, int i) {
        float l = Math.max(.001F, (float) Math.hypot(u1 - u0, v1 - v0)), nx = -(v1 - v0) / l * .2F, ny = (u1 - u0) / l * .2F;
        shape(x, y, s, a, ink, ink.each == null ? ink.fill : ink.each[i], u0 + nx, v0 + ny, u1 + nx, v1 + ny, u1 - nx, v1 - ny, u0 - nx, v0 - ny);
    }
    private void shape(float x, float y, float s, float a, Ink ink, int fill, float... uv) {
        int n = uv.length / 2;
        float ca = cos(a) * s, sa = sin(a) * s;
        float[] p = new float[uv.length];
        for (int i = 0; i < n; i++) { p[2 * i] = x + uv[2 * i] * ca - uv[2 * i + 1] * sa; p[2 * i + 1] = y + uv[2 * i] * sa + uv[2 * i + 1] * ca; }
        solid.color(fill);
        // Either way round, whichever hand it is.
        for (int i = 1; i + 1 < n; i++) { solid.tri(p[0], p[1], ink.full, p[2 * i], p[2 * i + 1], ink.full, p[2 * i + 2], p[2 * i + 3], ink.full); solid.tri(p[0], p[1], ink.full, p[2 * i + 2], p[2 * i + 3], ink.full, p[2 * i], p[2 * i + 1], ink.full); }
        if (ink.line <= .01F) return;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float x0 = p[2 * i], y0 = p[2 * i + 1], x1 = p[2 * j], y1 = p[2 * j + 1];
            int bits = ink.dashed ? Math.max(1, Math.round((float) Math.hypot(x1 - x0, y1 - y0) / Math.max(2.5F, s * .5F))) : 1;
            for (int q = 0; q < bits; q++) { float k0 = (float) q / bits, k1 = (q + (ink.dashed ? .62F : 1)) / bits; line(Mth.lerp(k0, x0, x1), Mth.lerp(k0, y0, y1), Mth.lerp(k1, x0, x1), Mth.lerp(k1, y0, y1), ink.w, ink.edge, ink.line); }
        }
    }
    private static Ink shadow(float a) { return new Ink(0x000000, a, 0, 0, 0, false, false, null); }

    private void node(Place p, int i, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING;
        float l = lit(p), go = l > .5F ? off(p) : 0, x = p.x(), y = p.y(), s0 = scale(p) * .88F, ang = BEARING[n.branch()];
        boolean got = l > .02F;
        float s = s0 * (got && l < 1 ? .7F + .3F * k01(l * 1.6F) + .18F * sin(l * PI) : 1) * (1 + .1F * go);
        float o = -(x - c.cx) * sin(ang) + (y - c.cy) * cos(ang);
        int side = Math.abs(o) > 1 ? (o > 0 ? 1 : -1) : i % 2 == 1 ? 1 : -1;
        if (picked) light.blob(x, y, s * 3.6F, s * 3.6F, mix(ORCHID, BONE, go * .6F), .42F);
        else if (got) light.blob(x, y, s * (2.6F + go), s * (2.6F + go), mix(ORCHID, BONE, go * .6F), (.22F + .35F * go) * l);
        // The signature's got a ring round it, where it's going to land.
        if (n.signature()) {
            ring(x, y, s * (1.9F - .25F * go), got ? 1.4F * z : .9F * z, got ? BONE : IDLE, got ? .95F : .5F);
            for (int j = 0; j < 16; j++) bow(x, y, s * 2.25F, j / 16F * TAU, (j + .55F) / 16F * TAU, got ? 1.2F * z : .8F * z, got ? BONE : IDLE, got ? .48F : .25F);
        }
        float k = got ? k01(l * 1.4F) * (1 - .75F * go) : .35F, turn = ang + (calm || !got ? 0 : .05F * sin((now * 1.1F + i) % TAU));
        Ink ink = got ? new Ink(mix(PLUM, ORCHID, .12F + .3F * go), 1, PALE, 1, z, false, go > .8F, null) : new Ink(DARK, .96F, IDLE, far ? .5F : .95F, .8F * z, true, false, null);
        // The last of a branch is a pair of them.
        if (n.capstone()) hand(x - sin(ang) * s * .42F, y + cos(ang) * s * .42F + s * .2F, s, ang + .35F, -side, ink, got ? 1 : .35F);
        if (got) hand(x + 1.3F * z, y + 2.6F * z, s, turn, side, shadow(.35F), k);
        hand(x, y, s, turn, side, ink, k);
        picture(lines(DOES.getOrDefault(n.id().substring("telekinesis_".length()), Pic.LEND), go), x, y, s * .92F, got ? mix(BONE, WHITE, .4F * go) : IDLE, got ? 1 : far ? .4F : .75F);
        if (n.active()) bow(x, y, s * 1.42F, ang + .75F, ang - .75F + TAU, .9F * z, got ? ORCHID : IDLE, got ? .95F : .55F);
        // You could have this one now: something's tapping at it.
        if (ready) {
            float u = calm ? .5F : .5F + .5F * sin((now * 3 + x * .01F) % TAU), r = s * (1.62F + .1F * u);
            for (int j = 0; j < 4; j++) bow(x, y, r, j * HALF_PI + PI / 4 - .32F, j * HALF_PI + PI / 4 + .32F, 1.2F * z, PALE, .35F + .6F * u);
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) { float u = (now - r.at()) / .8F; if (u > 0 && u < 1) ring(x, y, s * (1 + 2.2F * u), 1.6F * z, BONE, 1 - u); }
    }

    // ---- The middle: yours. It has a finger for every core move you've got by now

    private void middle(int level) {
        float r = c.r * .078F, e = e(), y = c.cy + r * .45F, b = on() ? Math.max(smooth(0, .15F, e) * (1 - smooth(.3F, .7F, e)), smooth(DONE - .8F, DONE - .6F, e) * (1 - smooth(DONE - .4F, DONE, e))) : 0;
        light.blob(c.cx, c.cy, r * 3.4F, r * 3.4F, ORCHID, .34F + .3F * b);
        int[] at = {1, 3, 6, 10, 1}, each = new int[5];
        float[] open = new float[5];
        for (int i = 0; i < 5; i++) { boolean got = level >= at[i]; each[i] = got ? ORCHID : DARK; open[i] = (got ? 1 : .55F) * (calm ? 1 : .92F + .08F * sin((now * 1.4F - i * .7F) % TAU)); }
        hand(c.cx + 2 * z, y + 4 * z, r, -HALF_PI, 1, shadow(.35F), open);
        hand(c.cx, y, r, -HALF_PI, 1, new Ink(mix(PLUM, ORCHID, .35F + .3F * b), 1, PALE, 1, 1.2F * z, false, false, each), open);
        if (on() && e > .35F && e < DONE - .7F) return;
        coin(c.cx, y, r * .3F, r * .3F);
        ring(c.cx, y, r * .19F, .9F * z, PLUM, .6F);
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
