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
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Space-Time's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/space-time-rework-tree.html}): the
 * three branches are three hands of one clock, hollow until something is learned on them and gold as far out as the last thing
 * that was, over gears that tick once a second. A passive is a jewel, as in a watch; an active a mark off the dial; the
 * Signature a black ball; a capstone a whole clock at ten past ten; and where two evolutions share a ring the hand forks.
 * Pressing the clock in the middle takes a second: the whole page stops for it, gold goes violet, and it joins the dial. One
 * more than the dial holds and the thirteenth lights: for eight seconds nothing here moves unless the pointer does.
 */
final class TimeCompass {
    private static final int GOLD = 0xFFC865, PALE = 0xFFF1D6, AMBER = 0xE08A24, BRONZE = 0x7A5428, VIOLET = 0x9A7CFF, ICE = 0xD6CCFF, DUSK = 0x342A60, NIGHT = 0x0A0915, WHITE = 0xFFFFFF;
    /** How long the clock stands still for a second that's taken, and how long the thirteenth lasts here. */
    private static final float SECOND = 1, HOUR = 8;
    /** The gears: which corner they stand in (0 to 1 of the page), how big (of the shorter side), teeth, spokes, and which way they turn. */
    private static final float[][] GEARS = {{.13F, .12F, .2F, 28, 5, 1}, {.3F, .02F, .1F, 14, 4, -2}, {.88F, .14F, .17F, 24, 5, -1}, {.73F, .03F, .08F, 12, 3, 2}, {.07F, .98F, .17F, 24, 5, -1}, {.95F, .99F, .2F, 28, 6, 1}};

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = {-1, -1, -1};
    /** The page's own clock, which stops; and how stopped it looks. */
    private static float clock, stopped, before, taken = -99, hour = -99, moved = -99, lastX, lastY;
    private static int seconds = 3, room = 4;

    private final CompassTree c;
    private Light solid, light;
    private final float now, z, t;
    private final int run;

    private TimeCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        t = ticks(clock);
        run = mix(GOLD, VIOLET, stopped);
        solid = new Light(pose);
        light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) taken = hour = moved = -99;
        if (mouseX != lastX || mouseY != lastY) { moved = now; lastX = mouseX; lastY = mouseY; }
        room = level >= 20 ? 12 : level >= 10 ? 8 : 4;
        seconds = Math.min(seconds, room);
        float dt = Math.clamp(now - before, 0, .05F);
        before = now;
        boolean still = now - taken < SECOND || now - hour < HOUR && now - moved > .12F;
        stopped += ((still ? 1 : 0) - stopped) * Math.min(1, dt * 14);
        if (!still) clock = (clock + dt) % 7200;
        TimeCompass e = new TimeCompass(c, g.pose().last().pose(), now);
        e.step(dt, learned);
        e.works();
        e.solid.finish(false);
        e.solid = new Light(g.pose().last().pose());
        for (int b = 0; b < 3; b++) e.hand(b);
        for (Place p : c.places()) if (p.of() > 1) e.fork(p);
        for (Place p : c.places()) e.skill(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        // The glow lies behind what glows, so gold stays gold and isn't bleached by its own light; only the clock's is on top.
        e.light.finish(true);
        e.solid.finish(false);
        e.solid = new Light(g.pose().last().pose());
        e.light = Light.beside(g.pose().last().pose());
        e.middle();
        e.solid.finish(false);
        e.light.finish(true);
    }

    static boolean onClock(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .15F; }
    /** Takes a second; or, with no room for another, lights the thirteenth. */
    static void take() {
        if (before - hour < HOUR) return;
        if (seconds >= room) { hour = before; seconds = 0; taken = -99; }
        else { seconds++; taken = before; }
    }

    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static float smooth(float a, float b, float x) { float k = Math.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    /** A tick: the hand jumps, and rings a little as it lands. */
    private static float ticks(float t) {
        float s = Mth.floor(t), f = t - s;
        return f < .16F ? s - 1 + smooth(0, .1F, f) * (1 + .25F * sin(f * 40) * (1 - f / .16F)) : s;
    }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w0, float w1, int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * .5F, sy = dx / l * .5F;
        on.color(rgb);
        on.tri(x0 + sx * w0, y0 + sy * w0, a, x0 - sx * w0, y0 - sy * w0, a, x1 - sx * w1, y1 - sy * w1, a);
        on.tri(x0 + sx * w0, y0 + sy * w0, a, x1 - sx * w1, y1 - sy * w1, a, x1 + sx * w1, y1 + sy * w1, a);
    }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w, int rgb, float a) { line(on, x0, y0, x1, y1, w, w, rgb, a); }
    /** Part of a ring, {@code w} thick inward from {@code r}. */
    private static void arc(Light on, float x, float y, float r, float w, float from, float to, int rgb, float a) {
        int n = Math.max(1, Mth.ceil(Math.abs(to - from) / TAU * 30));
        on.color(rgb);
        for (int i = 0; i < n; i++) {
            float a0 = Mth.lerp(i / (float) n, from, to), a1 = Mth.lerp((i + 1) / (float) n, from, to), c0 = cos(a0), s0 = sin(a0), c1 = cos(a1), s1 = sin(a1), in = r - w;
            on.tri(x + c0 * in, y + s0 * in, a, x + c0 * r, y + s0 * r, a, x + c1 * r, y + s1 * r, a);
            on.tri(x + c0 * in, y + s0 * in, a, x + c1 * r, y + s1 * r, a, x + c1 * in, y + s1 * in, a);
        }
    }
    private void gleam(float x, float y, float r, float a, int rgb) { if (a > .01F) light.blob(x, y, r, r, rgb, a); }

    // ---- What moves

    private void step(float dt, Set<String> learned) {
        for (Place p : c.places()) {
            String id = p.node().id();
            boolean has = learned.contains(id), fresh = CompassTree.RIPPLES.stream().anyMatch(r -> r.node().equals(id));
            Float was = GLOW.get(id);
            if (was == null) GLOW.put(id, has && !fresh ? 1F : 0F);
            else GLOW.put(id, Math.clamp(was + dt * (has ? 3 : -2), 0, 1));
        }
        for (int b = 0; b < 3; b++) {
            float want = c.reach(b, learned);
            FRONT[b] = FRONT[b] < 0 ? want : FRONT[b] + (want - FRONT[b]) * Math.min(1, dt * 7);
        }
    }
    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }

    // ---- The works behind it: gears that tick, in the corners no name uses

    private void works() {
        float far = Math.max(c.width, c.height) * .62F, m = Math.min(c.width, c.height);
        solid.blob(c.cx, c.cy, far, far, mix(0x241D46, 0x30245E, stopped), .75F);
        for (float[] g : GEARS) gear(c.left + g[0] * c.width, c.top + g[1] * c.height, g[2] * m, (int) g[3], (int) g[4], t * g[5] * TAU / g[3] * .5F);
    }
    private void gear(float x, float y, float r, int teeth, int spokes, float turn) {
        int metal = mix(BRONZE, VIOLET, stopped * .5F);
        arc(solid, x, y, r * .93F, r * .15F, 0, TAU, metal, .2F);
        arc(solid, x, y, r * .79F, Math.max(.7F, r * .012F), 0, TAU, metal, .5F);
        solid.color(metal);
        float w = TAU / teeth;
        for (int i = 0; i < teeth; i++) {
            float a = turn + i * w, a0 = a + .08F * w, a1 = a + .2F * w, a2 = a + .46F * w, a3 = a + .58F * w, in = r * .93F;
            solid.color(metal);
            solid.tri(x + cos(a0) * in, y + sin(a0) * in, .3F, x + cos(a1) * r, y + sin(a1) * r, .42F, x + cos(a2) * r, y + sin(a2) * r, .42F);
            solid.tri(x + cos(a0) * in, y + sin(a0) * in, .3F, x + cos(a2) * r, y + sin(a2) * r, .42F, x + cos(a3) * in, y + sin(a3) * in, .3F);
        }
        for (int i = 0; i < spokes; i++) {
            float a = turn + i * TAU / spokes;
            line(solid, x + cos(a) * r * .14F, y + sin(a) * r * .14F, x + cos(a) * r * .78F, y + sin(a) * r * .78F, r * .11F, r * .055F, metal, .22F);
        }
        arc(solid, x, y, r * .14F, r * .07F, 0, TAU, metal, .4F);
    }

    // ---- A branch is a hand of the clock

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    /** The hand from {@code from} to {@code to}, as wide as it is there, {@code more} added all round. */
    private void blade(Light on, int b, float from, float to, float end, float more, int rgb, float a) {
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]);
        int n = 12;
        for (int i = 0; i < n; i++) {
            float r0 = Mth.lerp(i / (float) n, from, to), r1 = Mth.lerp((i + 1) / (float) n, from, to);
            line(on, c.cx + ca * r0, c.cy + sa * r0, c.cx + ca * r1, c.cy + sa * r1, width(r0, end) + more, width(r1, end) + more, rgb, a);
        }
    }
    /** A hand is narrow at the pin, fullest a little way out, and comes to a point. */
    private float width(float r, float end) {
        float k = Math.clamp((r - c.r * .15F) / (end - c.r * .15F), 0, 1);
        return c.r * .034F * (k < .06F ? .45F + .55F * k / .06F : k > .96F ? Math.max(0, (1 - k) / .04F) * .4F : 1 - .6F * (k - .06F) / .9F);
    }
    private float end(int b) { return along(b) - 2; }

    private void hand(int b) {
        float end = end(b), from = c.r * .15F, to = Math.min(end, FRONT[b] * along(b) + c.r * .02F), edge = Math.max(.9F, 1.1F * z);
        blade(solid, b, from, end, end, edge * 3.4F, NIGHT, .8F);
        blade(solid, b, from, end, end, edge * 1.6F, mix(DUSK, ICE, .26F), .95F);
        blade(solid, b, from, end - c.r * .02F, end, 0, 0x141026, 1);
        if (FRONT[b] * along(b) < from) return;
        blade(light, b, from, to, end, 7 * z, run, .16F);
        blade(solid, b, from, to, end, edge * 1.6F, mix(run, WHITE, .5F), 1);
        blade(solid, b, from, to, end, -edge * .2F, run, 1);
        gleam(c.cx + cos(BEARING[b]) * to, c.cy + sin(BEARING[b]) * to, 13 * z, .5F, run);
    }
    /** How far back along the hand a fork leaves it. */
    private static float fork(CompassTree c) { return c.r * .07F; }
    /** What a name had better not be written over: the hand itself, and each fork off it. */
    static List<CompassLabels.Box> lines(CompassTree c, List<Place> places) {
        List<CompassLabels.Box> out = new ArrayList<>();
        float w = c.r * .02F, e = fork(c);
        out.add(new CompassLabels.Box(c.cx - c.rx, c.cy - w, 2 * c.rx, 2 * w));
        out.add(new CompassLabels.Box(c.cx - w, c.cy, 2 * w, c.ry));
        for (Place p : places) {
            int b = p.node().branch();
            boolean side = CompassTree.side(b);
            if (Math.abs(side ? p.y() - c.cy : p.x() - c.cx) < 1) continue;
            float x = p.x() - cos(BEARING[b]) * e, y = p.y() - sin(BEARING[b]) * e;
            out.add(side ? new CompassLabels.Box(x - 1, Math.min(y, c.cy), 2, Math.abs(y - c.cy)) : new CompassLabels.Box(Math.min(x, c.cx), y - 1, Math.abs(x - c.cx), 2));
        }
        return out;
    }
    /** Where two evolutions share a ring, the hand forks to them. */
    private void fork(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), r = p.radius() * along(b), e = fork(c), l = lit(p);
        // One that stands on the hand itself needs no fork.
        if (Math.abs(CompassTree.side(b) ? p.y() - c.cy : p.x() - c.cx) < 1) return;
        float x0 = c.cx + ca * (r - e), y0 = c.cy + sa * (r - e), mx = p.x() - ca * e, my = p.y() - sa * e, px = x0, py = y0;
        int n = 8;
        for (int i = 1; i <= n; i++) {
            float k = i / (float) n, q = 1 - k, x = q * q * x0 + 2 * q * k * mx + k * k * p.x(), y = q * q * y0 + 2 * q * k * my + k * k * p.y();
            line(solid, px, py, x, y, 4.6F * z, NIGHT, .8F);
            line(solid, px, py, x, y, (1.3F + 1.3F * l) * z, mix(mix(DUSK, ICE, .3F), run, l), 1);
            px = x; py = y;
        }
    }

    // ---- The skills

    /** How big each is drawn, in lengths of the node: {@link CompassTree#extent} knows how far that reaches. */
    private static float scale(SkillCatalog.Node n) { return n.signature() ? .84F : n.capstone() ? 1.1F : n.active() ? .98F : .92F; }

    private void skill(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        float x = p.x(), y = p.y(), l = lit(p), s = c.unit() * size(n) * scale(n), edgeW = Math.max(.8F, s * .2F);
        boolean ready = is == State.READY;
        int edge = mix(ready ? mix(GOLD, WHITE, .2F) : is == State.WAITING ? 0x9688C4 : 0x60548A, run, l), body = mix(0x1E1836, run, l);
        if (l > 0) gleam(x, y, s * 3.4F, .55F * l, run);
        if (picked) { gleam(x, y, s * 3.4F, .4F, PALE); arc(solid, x, y, s * 1.42F, Math.max(.7F, s * .12F), 0, TAU, PALE, .9F); }
        solid.disc(x, y, s * 1.3F, NIGHT, .95F);
        if (n.signature()) {
            // A black ball with a bright edge, and two arms of what's going into it.
            for (int i = 0; i < 2; i++) { float a = clock * .5F + i * TAU / 2; arc(solid, x, y, s * 1.26F, Math.max(.7F, s * .14F), a, a + 1.9F, edge, .95F); }
            solid.disc(x, y, s * .96F, l > .1F ? mix(VIOLET, WHITE, .45F) : edge, 1);
            solid.disc(x, y, s * .8F, 0x020106, 1);
        } else if (n.capstone()) {
            solid.disc(x, y, s, edge, 1);
            solid.disc(x, y, s * .86F, mix(0x18132C, AMBER, .42F * l), 1);
            int face = l > .4F ? mix(PALE, ICE, stopped) : edge;
            for (int i = 0; i < 12; i++) { float a = i * TAU / 12, in = i % 3 == 0 ? .58F : .7F; line(solid, x + cos(a) * s * in, y + sin(a) * s * in, x + cos(a) * s * .82F, y + sin(a) * s * .82F, Math.max(.5F, s * .08F), face, i % 3 == 0 ? 1 : .7F); }
            for (int i = 0; i < 2; i++) { float a = (i == 0 ? 10.17F / 12 : 10 / 60F) * TAU - HALF_PI, far = i == 0 ? .42F : .62F; line(solid, x, y, x + cos(a) * s * far, y + sin(a) * s * far, Math.max(.7F, s * (i == 0 ? .19F : .13F)), face, 1); }
        } else if (n.active()) {
            // A mark off the dial.
            float w = s * .6F, h = s * 1.2F;
            line(solid, x, y - h, x, y + h, w * 2, edge, 1);
            line(solid, x, y - h + edgeW, x, y + h - edgeW, w * 2 - edgeW * 2, body, 1);
            if (l > 0) line(solid, x, y - h * .62F, x, y + h * .62F, w * .5F, mix(run, WHITE, .7F), l);
        } else {
            // A jewel in its setting.
            solid.disc(x, y, s, edge, 1);
            solid.disc(x, y, s - edgeW, body, 1);
            if (l > .3F) solid.disc(x - s * .26F, y - s * .28F, s * .22F, WHITE, .85F * l);
        }
        if (ready) {
            // It could be yours now: a second hand goes round it.
            float at = (VisualComfort.reduceFlashing() ? .2F : t / 12) * TAU - HALF_PI, w = Math.max(.7F, s * .13F);
            arc(solid, x, y, s * 1.38F, w, 0, TAU, GOLD, .35F);
            arc(solid, x, y, s * 1.41F, w * 1.5F, at - .8F, at, PALE, .95F);
        }
        float since = 9;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) since = Math.min(since, now - r.at());
        if (since < .55F) for (int i = 0; i < 12; i++) {
            float k = since / .55F, a = i * TAU / 12, r = s * 1.6F + 17 * z * (1 - (1 - k) * (1 - k)), far = r + (i % 3 == 0 ? 7 : 3.5F) * z;
            line(solid, x + cos(a) * r, y + sin(a) * r, x + cos(a) * far, y + sin(a) * far, 1.6F * z, PALE, 1 - k);
        }
    }

    // ---- The clock in the middle, with the seconds on it

    private void middle() {
        float r = c.r * .125F, x = c.cx, y = c.cy, e = now - taken, k = (now - hour) / HOUR;
        boolean striking = k >= 0 && k < 1;
        gleam(x, y, r * 2.1F, .3F, run);
        solid.disc(x, y, r * 1.14F, NIGHT, 1);
        arc(solid, x, y, r * 1.1F, Math.max(1, r * .075F), 0, TAU, mix(BRONZE, run, .5F), 1);
        arc(solid, x, y, r * .99F, Math.max(.5F, r * .025F), 0, TAU, run, .55F);
        for (int i = 0; i < room; i++) {
            float a = i / (float) room * TAU - HALF_PI, on = striking ? 1 : i < seconds - 1 ? 1 : i < seconds ? smooth(.35F, .5F, e) : 0, in = r * .7F, far = r * .9F;
            line(solid, x + cos(a) * in, y + sin(a) * in, x + cos(a) * far, y + sin(a) * far, r * .1F, DUSK, 1);
            if (on > .02F) { line(solid, x + cos(a) * in, y + sin(a) * in, x + cos(a) * far, y + sin(a) * far, r * .1F, GOLD, on); gleam(x + cos(a) * r * .8F, y + sin(a) * r * .8F, r * .26F, .5F * on, GOLD); }
        }
        float[][] hands = {{t / 720 + 10.17F / 12, .4F, .1F}, {t / 60 + 10 / 60F, .62F, .065F}, {t / 12, .66F, .03F}};
        for (int i = 0; i < 3; i++) {
            float a = hands[i][0] * TAU - HALF_PI;
            line(solid, x - cos(a) * r * .14F, y - sin(a) * r * .14F, x + cos(a) * r * hands[i][1], y + sin(a) * r * hands[i][1], Math.max(.6F, r * hands[i][2]), i == 2 ? mix(AMBER, VIOLET, stopped) : mix(run, WHITE, .45F), 1);
        }
        solid.disc(x, y, r * .085F, mix(run, WHITE, .4F), 1);
        if (striking) {
            // The thirteenth: where a clock has nothing.
            gleam(x, y, r * 1.2F, .8F * (1 - k * .5F), PALE);
            line(solid, x, y - r * .3F, x, y + r * .3F, r * .14F, PALE, 1);
            arc(solid, x, y, r * 1.1F, Math.max(1, r * .075F), -HALF_PI, -HALF_PI + TAU * (1 - k), PALE, 1);
        }
        if (e >= 0 && e < .5F) {
            // The second, on its way from where the pointer took it, and time stopping outward from the clock.
            float a = (seconds - 1) / (float) room * TAU - HALF_PI, q = smooth(0, .45F, e), sx = lastX, sy = lastY - r * 1.2F;
            float tx = x + cos(a) * r * .8F, ty = y + sin(a) * r * .8F, px = Mth.lerp(q, sx, tx), py = Mth.lerp(q, sy, ty) - r * q * (1 - q) * 2;
            gleam(px, py, r * .4F, .9F, GOLD);
            solid.disc(px, py, r * .07F, PALE, 1);
            arc(solid, x, y, r * (1.2F + 1.4F * smooth(0, .5F, e)), Math.max(.8F, r * .05F), 0, TAU, VIOLET, .8F * (1 - e / .5F));
        }
    }
}
