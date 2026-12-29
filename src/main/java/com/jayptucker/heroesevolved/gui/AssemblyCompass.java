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
 * Matter Assembly's skill tree, drawn as {@code tools/effect-sketches/matter-assembly-rework-tree.html} settled it: a drawing pinned out on a
 * workbench, seen from above, with a cog on it for every skill. Along one branch there's a girder, along another a rack with teeth, along the
 * last a chain. Its idea is the power's own: press the big cog in the middle, and it sets off the first thing you've learned, which sets off
 * the next, right to the end of every branch and back again. Each does what it does as it goes.
 */
final class AssemblyCompass {
    /** Amber is a piece, resin is where two have locked, and spark is the moment something goes off: the power's own colours. */
    private static final int WHITE = 0xFFFFFF, AMBER = 0xF2A63A, HONEY = 0xFFD58A, SPARK = 0xFFF4D6, RESIN = 0x5A3414, DARK = 0x26180E, NIGHT = 0x0F0B08, IDLE = 0x967A58, PAPER = 0x1E140D;
    /** Seconds it takes to get from the middle to the edge, and when it's all over. */
    private static final float OUT = 2.6F, DONE = 6.2F, PI = (float) Math.PI;

    /** What each skill does, small. */
    private enum Pic { FAN, DISC, APART, BOUNCE, SPLIT, COIL, TWICE, BOW, KEY, FAR, HEX, FALL, BEAM, STEPS, FELL, DOOR, GROW, SPAN, MEND, FOLD, DRAW, BURST, HUT, SHIELD, SECRET, CRADLE, CLIMB, TOW, HAND, HEART }
    private static final Map<String, Pic> DOES = Map.ofEntries(Map.entry("scattershot", Pic.FAN), Map.entry("round_trip", Pic.DISC), Map.entry("unstable_lattice", Pic.APART), Map.entry("bank_shot", Pic.BOUNCE),
            Map.entry("splinter_storm", Pic.SPLIT), Map.entry("overwound", Pic.COIL), Map.entry("second_bounce", Pic.TWICE), Map.entry("ballista", Pic.BOW), Map.entry("keyhole", Pic.KEY), Map.entry("long_look", Pic.FAR),
            Map.entry("faultline", Pic.HEX), Map.entry("one_thing_leads_to_another", Pic.FALL), Map.entry("load_bearing", Pic.BEAM), Map.entry("switchback", Pic.STEPS), Map.entry("felled_span", Pic.FELL),
            Map.entry("hinge", Pic.DOOR), Map.entry("trellis", Pic.GROW), Map.entry("drawbridge", Pic.SPAN), Map.entry("blueprint", Pic.MEND), Map.entry("flat_pack", Pic.FOLD), Map.entry("from_the_drawings", Pic.DRAW),
            Map.entry("pressure_valve", Pic.BURST), Map.entry("shelter", Pic.HUT), Map.entry("breakaway", Pic.SHIELD), Map.entry("threshold", Pic.SECRET), Map.entry("cradle", Pic.CRADLE), Map.entry("up_the_wall", Pic.CLIMB),
            Map.entry("tow_bar", Pic.TOW), Map.entry("anyone_can_work_it", Pic.HAND), Map.entry("second_foundation", Pic.HEART));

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

    private AssemblyCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        AssemblyCompass p = new AssemblyCompass(c, g.pose().last().pose(), now);
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.bench();
        for (int b = 0; b < 3; b++) p.trail(b);
        for (Place at : c.places()) p.spur(at);
        p.middle(level);
        int i = 0;
        for (Place at : c.places()) p.node(at, i++, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Set it off. */
    static void turn() { pressed = true; }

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
    /** How far round everything is: always a little, and a lot while it's going. */
    private float turned() {
        if (calm) return .2F;
        float slow = now * .12F % (TAU * 8);
        return on() ? slow + 5 * smooth(0, 1.4F, e()) + 4 * smooth(1, DONE, e()) : slow;
    }

    // ---- The bench, and the drawing pinned out on it

    private void bench() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        float plank = Math.max(16, c.r * .2F), right = c.left + c.width, under = c.top + c.height;
        for (int j = 0; c.top + j * plank < under; j++) {
            float y = c.top + j * plank, to = Math.min(under, y + plank - 1);
            solid.color(mix(0x2C1D12, 0x3A2617, hash(j + 1.3F))); rect(c.left, y, right, to);
            for (int i = 0; i < 4; i++) { float at = y + plank * (.12F + .76F * hash(i * 7.1F + j)); if (at < to - 1) line(c.left, at, right, at + 2 * (hash(i + j * 3.7F) - .5F), .6F * z, 0x180F09, .4F); }
        }
        float m = Math.min(c.width, c.height) * .035F, x0 = c.left + m, y0 = c.top + m, x1 = right - m, y1 = under - m;
        solid.color(0x080503); rect(x0 + 3, y0 + 4, Math.min(right, x1 + 3), Math.min(under, y1 + 4));
        solid.color(PAPER); rect(x0, y0, x1, y1);
        float q = Math.max(6, c.r * .075F);
        for (int i = -60; i <= 60; i++) {
            float x = c.cx + i * q, y = c.cy + i * q, a = i % 5 == 0 ? .085F : .04F;
            if (x > x0 && x < x1) line(x, y0, x, y1, .7F, HONEY, a);
            if (y > y0 && y < y1) line(x0, y, x1, y, .7F, HONEY, a);
        }
        float s = 5 * z;
        line(x0 + s, y0 + s, x1 - s, y0 + s, z, HONEY, .32F); line(x1 - s, y0 + s, x1 - s, y1 - s, z, HONEY, .32F); line(x1 - s, y1 - s, x0 + s, y1 - s, z, HONEY, .32F); line(x0 + s, y1 - s, x0 + s, y0 + s, z, HONEY, .32F);
        for (float[] pin : new float[][] {{x0 + 2, y0 + 2}, {x1 - 2, y0 + 2}, {x0 + 2, y1 - 2}, {x1 - 2, y1 - 2}}) { disc(pin[0] + 1, pin[1] + 1.5F, 3.4F * z, 0x080503, .6F); disc(pin[0], pin[1], 3 * z, AMBER, 1); disc(pin[0] - .7F * z, pin[1] - .7F * z, 1.2F * z, HONEY, 1); }
        solid.blob(c.cx, c.cy, c.r * 1.25F, c.r * .95F, 0x3A2814, .55F);
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    // ---- What each branch runs along: a girder, a rack with teeth, or a chain

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }
    private void bar(int b, float r0, float o0, float r1, float o1, float w, int rgb, float a) { line(px(b, r0, o0), py(b, r0, o0), px(b, r1, o1), py(b, r1, o1), w, rgb, a); }
    private void trail(int b) {
        run(b, end(b), false);
        run(b, FRONT[b], true);
        if (!on()) return;
        // What's going along it.
        float r0 = c.r * .15F, e = e(), end = end(b);
        for (float r : new float[] {(e - .35F) / OUT * end, e > DONE - 2.6F ? (DONE - .7F - e) / 1.7F * end : -1}) if (r > r0 && r < FRONT[b]) { light.blob(px(b, r, 0), py(b, r, 0), c.r * .07F, c.r * .07F, HONEY, .8F); disc(px(b, r, 0), py(b, r, 0), c.r * .014F, SPARK, 1); }
    }
    private void run(int b, float to, boolean real) {
        float r0 = c.r * .15F, w = (real ? 1.7F : .8F) * z, a = real ? .95F : .4F, moved = turned() * c.r * .012F;
        if (to < r0 + 4) return;
        int one = real ? AMBER : IDLE, two = real ? HONEY : IDLE;
        if (b == 0) {
            float g = c.r * .045F, h = c.r * .017F;
            bar(b, r0, -h, to, -h, w, two, a); bar(b, r0, h, to, h, w, two, a);
            float r = r0; int i = 0;
            for (; r + g / 2 <= to; r += g / 2, i++) { bar(b, r, i % 2 == 1 ? h : -h, r + g / 2, i % 2 == 1 ? -h : h, w * .7F, one, a * .9F); if (real) disc(px(b, r, i % 2 == 1 ? h : -h), py(b, r, i % 2 == 1 ? h : -h), c.r * .006F, RESIN, 1); }
        } else if (b == 1) {
            float g = c.r * .03F, h = c.r * .012F, s = real ? moved % g : 0, hr = 0, ho = 0; boolean had = false;
            float[][] tooth = {{0, -h}, {.28F, h}, {.5F, h}, {.78F, -h}};
            for (float r = r0 + s - g; r < to; r += g) for (float[] k : tooth) { float at = r + k[0] * g; if (at < r0 || at > to) continue; if (had) bar(b, hr, ho, at, k[1], w, one, a); hr = at; ho = k[1]; had = true; }
            bar(b, r0, h * 2, to, h * 2, w * .7F, two, a * .8F);
        } else {
            float g = c.r * .034F, s = real ? moved % (g * 2) : 0; int i = 0;
            for (float r = r0 + s - g * 2; r < to - g * .4F; r += g, i++) { if (r < r0) continue; link(b, r + g / 2, g * .66F, i % 2 == 1 ? c.r * .004F : c.r * .013F, w * .9F, i % 2 == 1 ? one : two, a); }
        }
    }
    private void link(int b, float r, float l, float h, float w, int rgb, float a) {
        for (int i = 0; i < 12; i++) { float p = i / 12F * TAU, q = (i + 1) / 12F * TAU; bar(b, r + cos(p) * l, sin(p) * h, r + cos(q) * l, sin(q) * h, w, rgb, a); }
    }
    /** The bar that ties one to its branch, with a pin where it locks. */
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
            if (i % 2 == 0) line(x0, y0, x1, y1, .9F * z, IDLE, .5F);
            if (l >= k1 - .001F) { line(x0, y0, x1, y1, 2.6F * z, AMBER, .95F); line(x0, y0, x1, y1, .9F * z, HONEY, .95F); }
        }
        if (l > .1F) pin(x, y, 2.5F * z);
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }
    private void pin(float x, float y, float s) { disc(x, y, s, RESIN, 1); disc(x, y, s * .5F, HONEY, 1); }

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
    private static List<Line> lines(Pic pic, float k) {
        List<Line> l = new ArrayList<>();
        switch (pic) {
            case FAN -> { for (float a : new float[] {-.7F, -.35F, 0, .35F, .7F}) { float r = .2F + .18F * k; l.add(new Line(.09F, -.45F + r * cos(a), r * sin(a), -.45F + (r + .6F) * cos(a), (r + .6F) * sin(a))); } }
            case DISC -> { for (int i = 0; i < 3; i++) l.add(new Line(.12F, rot(i * PI / 3 + k * 3, 0, 0, -.5F, 0, .5F, 0))); }
            case APART -> { l.add(new Line(.09F, box(-.24F - .2F * k, .24F, .18F, .18F))); l.add(new Line(.09F, box(.26F + .2F * k, .2F + .1F * k, .16F, .16F))); l.add(new Line(.09F, box(.02F, -.28F - .2F * k, .2F, .16F))); }
            case BOUNCE -> { l.add(new Line(.1F, -.58F, -.4F, -.2F, .36F, .16F, -.36F, .52F, .3F + .2F * k)); l.add(new Line(.07F, -.42F, .44F, .02F, .44F)); l.add(new Line(.07F, -.06F, -.46F, .4F, -.46F)); }
            case SPLIT -> { l.add(new Line(.12F, -.6F, 0, 0, 0)); l.add(new Line(.09F, 0, 0, .5F, .24F + .2F * k)); l.add(new Line(.09F, 0, 0, .5F, -.24F - .2F * k)); }
            case COIL -> { l.add(new Line(.1F, zig(-.5F, .06F + .4F * k, .28F, 7))); l.add(new Line(.12F, -.4F, .18F + .4F * k, .4F, .18F + .4F * k)); }
            case TWICE -> { l.add(new Line(.08F, arc(-.32F, -.3F, .28F, 0, PI, 8, 1.6F + .5F * k))); l.add(new Line(.08F, arc(.3F, -.3F, .28F, 0, PI, 8, 1.1F + .5F * k))); l.add(new Line(.1F, -.6F, -.42F, .62F, -.42F)); }
            case BOW -> { l.add(new Line(.12F, arc(-.18F, 0, .56F, -1.2F, 1.2F, 12, 1))); l.add(new Line(.05F, .02F, .52F, -.4F + .4F * k, 0, .02F, -.52F)); l.add(new Line(.1F, -.4F + .6F * k, 0, .5F + .6F * k, 0)); }
            case KEY -> { l.add(new Line(.12F, arc(0, .18F, .2F, 0, TAU, 14, 1))); l.add(new Line(.1F, -.1F, 0, -.2F, -.48F, .2F, -.48F, .1F, 0)); }
            case FAR -> { l.add(new Line(.1F, box(-.1F, 0, .4F, .13F))); l.add(new Line(.1F, box(.4F + .1F * k, 0, .12F, .2F))); l.add(new Line(.07F, -.2F, -.16F, -.36F, -.56F)); l.add(new Line(.07F, .05F, -.16F, .22F, -.56F)); }
            case HEX -> { l.add(new Line(.1F, arc(0, 0, .52F, 0, TAU, 6, 1))); l.add(new Line(.06F, rot(k * 2.2F, 0, 0, -.36F, -.2F, .3F, .1F, -.1F, .32F, .1F, -.3F))); }
            case FALL -> { for (int i = 0; i < 3; i++) { float x = -.42F + i * .4F; l.add(new Line(.14F, rot(-k01(k * 2.2F - i * .5F) * .95F - .12F, x, -.42F, x, -.42F, x, .4F))); } }
            case BEAM -> { l.add(new Line(.15F, -.52F, .2F - .16F * k, .52F, .2F - .16F * k)); for (int q = -1; q <= 1; q += 2) l.add(new Line(.1F, q * .38F, .1F - .14F * k, q * .38F, -.45F)); }
            case STEPS -> { float u = .06F * k; l.add(new Line(.12F, -.55F, -.42F + u, -.25F, -.42F + u, -.25F, -.12F + u, .05F, -.12F + u, .05F, .18F + u, .35F, .18F + u, .35F, .48F + u, .6F, .48F + u)); }
            case FELL -> { l.add(new Line(.15F, rot(-.25F - 1.2F * k, -.4F, -.38F, -.4F, -.38F, -.4F, .62F))); l.add(new Line(.06F, -.6F, -.42F, .62F, -.42F)); }
            case DOOR -> { l.add(new Line(.13F, -.4F, -.5F, -.4F, .5F)); l.add(new Line(.09F, -.34F, .42F, .42F - .5F * k, .42F + .12F * k, .42F - .5F * k, -.42F - .12F * k, -.34F, -.42F, -.34F, .42F)); }
            case GROW -> { l.add(new Line(.09F, box(-.36F, 0, .15F, .34F))); l.add(new Line(.09F, box(0, 0, .15F, .34F))); l.add(new Line(.06F, box(.36F, 0, .15F, .34F * (.4F + .6F * k)))); }
            case SPAN -> { for (int q = -1; q <= 1; q += 2) { l.add(new Line(.13F, rot(-q * .55F * (1 - k), q * .55F, -.1F, q * .55F, -.1F, 0, -.1F))); l.add(new Line(.1F, q * .55F, -.1F, q * .55F, -.5F)); } }
            case MEND -> { l.add(new Line(.11F, arc(0, 0, .44F, .7F, TAU - .2F + .5F * k, 16, 1))); l.add(new Line(.1F, .18F, .18F, .36F, .34F, .56F, .16F)); }
            case FOLD -> { float s = .44F - .2F * k; l.add(new Line(.1F, box(0, 0, s, s))); l.add(new Line(.07F, -s, 0, s, 0)); l.add(new Line(.07F, 0, -s, 0, s)); }
            case DRAW -> { l.add(new Line(.07F, box(0, 0, .54F, .4F))); l.add(new Line(.08F, -.36F, -.2F, -.12F, .2F, .12F, -.2F)); l.add(new Line(.08F, .22F, -.2F, .22F, .2F * (.3F + .7F * k))); }
            case BURST -> { l.add(new Line(.14F, -.42F, -.5F, -.42F, .5F)); for (float y : new float[] {-.3F, 0, .3F}) l.add(new Line(.09F, -.2F + .18F * k, y, .28F + .24F * k, y * 1.5F)); }
            case HUT -> { l.add(new Line(.11F, -.42F, -.45F, -.42F, .08F, 0, .48F + .08F * k, .42F, .08F, .42F, -.45F, -.42F, -.45F)); l.add(new Line(.16F, 0, -.42F, 0, -.12F)); }
            case SHIELD -> { float o = .42F + .14F * k; for (int i = 0; i < 4; i++) l.add(new Line(.12F, rot(i * HALF_PI, 0, 0, o, -.28F, o, .28F))); l.add(new Line(.12F, arc(0, 0, .13F, 0, TAU, 10, 1))); }
            case SECRET -> { l.add(new Line(.08F, box(0, 0, .5F, .46F))); l.add(new Line(.09F, box(.02F, -.08F, .2F - .12F * k, .36F))); }
            case CRADLE -> { l.add(new Line(.12F, arc(0, .2F - .2F * k, .5F, PI + .3F, TAU - .3F, 10, 1))); l.add(new Line(.14F, arc(0, .22F + .24F * k, .12F, 0, TAU, 10, 1))); }
            case CLIMB -> { l.add(new Line(.14F, .44F, -.55F, .44F, .55F)); l.add(new Line(.1F, arc(.1F, -.2F + .4F * k, .26F, 0, TAU, 14, 1))); }
            case TOW -> { l.add(new Line(.1F, arc(-.4F, 0, .19F, 0, TAU, 12, 1))); l.add(new Line(.1F, arc(.4F + .08F * k, 0, .19F, 0, TAU, 12, 1))); l.add(new Line(.08F, -.2F, 0, .2F + .08F * k, 0)); }
            case HAND -> { l.add(new Line(.13F, 0, .52F, 0, .02F - .1F * k)); l.add(new Line(.1F, box(0, -.3F, .42F, .1F))); l.add(new Line(.1F, -.2F, .2F - .1F * k, 0, -.1F * k, .2F, .2F - .1F * k)); }
            case HEART -> {
                float s = .031F * (1 + .15F * k); float[] out = new float[42];
                for (int i = 0; i <= 20; i++) { float a = i / 20F * TAU; out[2 * i] = 16 * sin(a) * sin(a) * sin(a) * s; out[2 * i + 1] = (13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a)) * s; }
                l.add(new Line(.12F, out));
            }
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

    // ---- A skill: a cog

    /** Round its edge, {@code teeth} of them, turned by {@code a}. {@code cut}: a side it's flat on, towards the one you'd have to give up. */
    private static float[] cog(float x, float y, float s, int teeth, float a, float cut) {
        int n = teeth * 8;
        float[] out = new float[2 * n];
        for (int i = 0; i < n; i++) {
            float g = i / (float) n * TAU; int q = i % 8;
            float r = s * (q < 1 || q > 6 ? .9F : q == 1 || q == 6 ? .95F : 1.13F), px = cos(g + a) * r, py = sin(g + a) * r;
            if (cut > -9) { float d = px * cos(cut) + py * sin(cut), l = s * .72F; if (d > l) { px -= (d - l) * cos(cut); py -= (d - l) * sin(cut); } }
            out[2 * i] = x + px; out[2 * i + 1] = y + py;
        }
        return out;
    }
    private void fill(float x, float y, float[] e, float ox, float oy, int rgb, float a) {
        solid.color(rgb);
        for (int i = 0; i < e.length; i += 2) { int j = (i + 2) % e.length; solid.tri(x + ox, y + oy, a, e[j] + ox, e[j + 1] + oy, a, e[i] + ox, e[i + 1] + oy, a); }
    }
    private void outline(float[] e, float w, int rgb, float a, boolean dashed) { for (int i = 0; i < e.length; i += 2) { int j = (i + 2) % e.length; if (!dashed || i / 2 % 4 != 3) line(e[i], e[i + 1], e[j], e[j + 1], w, rgb, a); } }
    /** Which way the other one of the two is; -99 if it isn't one of two. */
    private float cut(Place p) {
        if (!p.node().evolution()) return -99;
        for (Place o : c.places()) if (o.node().id().equals(p.node().rival())) return (float) Math.atan2(o.y() - p.y(), o.x() - p.x());
        return -99;
    }
    private void node(Place p, int i, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, big = n.signature() || n.capstone();
        float l = lit(p), go = l > .5F ? off(p) : 0, since = l > .5F ? since(p) : 99, x = p.x(), y = p.y(), s0 = scale(p);
        boolean got = l > .02F;
        float s = s0 * (got ? (l < 1 ? .4F + .6F * k01(l * 1.6F) + .18F * sin(l * PI) : 1) + .14F * go : 1), cut = cut(p);
        int teeth = big ? 14 : 10, own = mix(AMBER, SPARK, .65F * go);
        float a = got ? turned() * .6F * c.r * .1F / s0 * (i % 2 == 1 ? 1 : -1) : .1F;
        if (picked) light.blob(x, y, s * 3.2F, s * 3.2F, own, .42F);
        else if (got) light.blob(x, y, s * (2.1F + go), s * (2.1F + go), own, (.22F + .4F * go) * l);
        // The last of a branch turns three little ones; the signature has arms.
        if (n.capstone()) for (int j = 0; j < 3; j++) {
            float g = j / 3F * TAU + .5F, r = s * 1.5F, qx = x + cos(g) * r, qy = y + sin(g) * r;
            float[] e = cog(qx, qy, s * .36F, 7, -a * 2.6F, -99);
            fill(qx, qy, e, 0, 0, got ? AMBER : DARK, 1); outline(e, .8F * z, got ? HONEY : IDLE, far ? .5F : .9F, false);
            if (got) pin(qx, qy, s * .13F);
        }
        if (n.signature()) {
            float tip = s * (2.05F - .2F * go), low = y + s * (.15F + .4F * go);
            for (int q = -1; q <= 1; q += 2) {
                float hx = x + q * s * .9F, hy = y - s * .55F;
                for (int j = 1; j <= 8; j++) { float u = j / 8F, v = 1 - u, bx = x + q * (v * v * s * .9F + 2 * u * v * s * 1.75F + u * u * tip), by = v * v * (y - s * .55F) + 2 * u * v * (y - s * .7F) + u * u * low; line(hx, hy, bx, by, got ? s * .2F : .9F * z, got ? AMBER : IDLE, got ? 1 : .6F); hx = bx; hy = by; }
                line(x + q * tip, low, x, y + s * (1.65F - .4F * go), .8F * z, got ? SPARK : IDLE, got ? .95F : .5F);
            }
        }
        float[] e = cog(x, y, s, teeth, a, cut);
        if (got) {
            fill(x, y, e, 1.2F, 2 * z, 0x080503, .5F); fill(x, y, e, 0, 0, own, 1); outline(e, .9F * z, HONEY, 1, false);
            face(x, y, s * .77F, cut, mix(DARK, RESIN, .35F + .5F * go));
        } else { fill(x, y, e, 0, 0, DARK, .96F); outline(e, .9F * z, IDLE, far ? .5F : .95F, true); }
        picture(lines(DOES.getOrDefault(n.id().substring("matter_assembly_".length()), Pic.FOLD), go), x, y, s * .72F, got ? mix(HONEY, WHITE, .25F + .5F * go) : IDLE, got ? 1 : far ? .4F : .75F);
        if (n.active()) ring(x, y, s * 1.32F, .9F * z, got ? HONEY : IDLE, got ? .95F : .55F);
        // The moment it goes: lines flying off it.
        if (since < .5F) for (int j = 0; j < 9; j++) { float k = since / .5F, g = j / 9F * TAU + .3F, r = s * (1.4F + 1.1F * k), q = r + s * .55F * (1 - k); line(x + cos(g) * r, y + sin(g) * r, x + cos(g) * q, y + sin(g) * q, 1.4F * z, SPARK, 1 - k); }
        // You could have this one now: it's in thin lines, waiting.
        if (ready) {
            float u = calm ? .5F : .5F + .5F * sin(now * 3 % TAU + x * .01F), r = s * (1.42F + .1F * u);
            for (int j = 0; j < 4; j++) for (int q = 0; q < 4; q++) { float g = j * HALF_PI + PI / 4 - .32F + q * .16F; line(x + cos(g) * r, y + sin(g) * r, x + cos(g + .16F) * r, y + sin(g + .16F) * r, 1.2F * z, HONEY, .35F + .6F * u); }
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) { float u = (now - r.at()) / .8F; if (u > 0 && u < 1) { ring(x, y, s * (1 + 2.2F * u), 1.6F * z, SPARK, 1 - u); } }
    }
    /** The dark middle of one, flat where the cog is. */
    private void face(float x, float y, float r, float cut, int rgb) {
        solid.color(rgb);
        int n = 24;
        float from = cut > -9 ? cut + .62F : 0, to = cut > -9 ? cut - .62F + TAU : TAU;
        for (int i = 0; i < n; i++) { float p = Mth.lerp(i / (float) n, from, to), q = Mth.lerp((i + 1F) / n, from, to); solid.tri(x, y, 1, x + cos(q) * r, y + sin(q) * r, 1, x + cos(p) * r, y + sin(p) * r, 1); }
        if (cut > -9) solid.tri(x, y, 1, x + cos(from) * r, y + sin(from) * r, 1, x + cos(to) * r, y + sin(to) * r, 1);
    }

    // ---- The middle: the big cog, and the pieces you've got keys for by now

    private void middle(int level) {
        float r = c.r * .1F, a = turned(), b = on() ? smooth(0, .2F, e()) * (1 - smooth(1.2F, 2.4F, e())) : 0;
        light.blob(c.cx, c.cy, r * 2.4F, r * 2.4F, mix(AMBER, SPARK, b), .28F + .35F * b);
        float[] e = cog(c.cx, c.cy, r * 1.2F, 16, a, -99);
        fill(c.cx, c.cy, e, 1.6F, 3 * z, 0x080503, .5F); fill(c.cx, c.cy, e, 0, 0, AMBER, 1); outline(e, z, HONEY, 1, false);
        disc(c.cx, c.cy, r * .93F, DARK, 1);
        int[] at = {1, 1, 3, 6, 10};
        for (int i = 0; i < 5; i++) {
            float g = -HALF_PI + i / 5F * TAU;
            boolean got = level >= at[i];
            picture(key(i, a), c.cx + cos(g) * r * .58F, c.cy + sin(g) * r * .58F, r * .25F, got ? HONEY : IDLE, got ? 1 : .4F);
        }
        pin(c.cx, c.cy, r * .17F);
    }
    private static List<Line> key(int i, float a) {
        return switch (i) {
            case 0 -> List.of(new Line(.13F, box(0, 0, .42F, .42F)), new Line(.08F, 0, -.4F, 0, .4F), new Line(.08F, -.4F, 0, .4F, 0));
            case 1 -> List.of(new Line(.2F, -.5F, -.3F, .5F, .3F), new Line(.12F, -.45F, -.02F, -.22F, -.36F));
            case 2 -> List.of(new Line(.13F, zig(-.5F, .5F, .3F, 7)));
            case 3 -> List.of(new Line(.15F, arc(0, 0, .46F, 0, TAU, 14, 1)), new Line(.08F, rot(a, 0, 0, -.4F, 0, .4F, 0)), new Line(.08F, rot(PI / 3 + a, 0, 0, -.4F, 0, .4F, 0)), new Line(.08F, rot(2 * PI / 3 + a, 0, 0, -.4F, 0, .4F, 0)));
            default -> List.of(new Line(.11F, arc(0, -.24F, .6F, .62F, PI - .62F, 10, 1)), new Line(.11F, arc(0, .24F, .6F, PI + .62F, TAU - .62F, 10, 1)), new Line(.2F, arc(0, 0, .12F, 0, TAU, 10, 1)));
        };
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
}
