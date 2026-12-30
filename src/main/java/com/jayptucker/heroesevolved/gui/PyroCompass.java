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
 * Pyrokinesis's skill tree, drawn as {@code tools/effect-sketches/pyrokinesis-rework-tree.html} settled it: a bed of coal with a
 * trail along each branch that catches as it is learned, and you in the middle as a grate with a bar for each breath you could
 * hold. Its idea is the power's own: pressing the middle breathes in, and every flame on the page goes dark, nearest first, with
 * red cracks that turn blue if it is held; pressing it again breathes out, and they open one after the next.
 */
final class PyroCompass {
    private static final int FIRE = 0xFF7A1E, RED = 0xBE3010, GOLD = 0xFFD682, SOOT = 0x181213, ASH = 0x685C58, CRACK = 0xFF4A1C, BLUE = 0x4F9DFF, AIR = 0xCFE6FF, NIGHT = 0x0A0708, WHITE = 0xFFF6DC;
    /** Seconds for the air to run from the middle to the rim, going in and coming out, and until a held breath turns blue. */
    private static final float IN = .8F, OUT = 1, HELD = 3, REST = 1.6F;

    /** A coal of the bed, or of a branch's trail ({@code along} is how far out it lies). */
    private record Coal(int branch, float along, float x, float y, float s, float h) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Coal> BED = new ArrayList<>(), TRAIL = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, inAt = -10, outAt = -10;
    private static boolean dark, blue;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private PyroCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { dark = blue = false; inAt = outAt = -10; }
        PyroCompass p = new PyroCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.bed();
        p.trail();
        for (Place at : c.places()) p.poker(at, learned);
        // Farthest up the page first, so a flame stands in front of the coal behind it.
        for (Place at : c.places().stream().sorted(java.util.Comparator.comparingDouble(Place::y)).toList()) p.coal(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.chest(level);
        for (Place at : c.places()) p.burst(at);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onChest(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** One breath in, or the one that is held let out. */
    static void breathe() {
        if (dark) { dark = false; outAt = before; }
        else if (before - outAt > REST) { dark = true; blue = false; inAt = before; }
    }

    // ---- The breath

    /** How far out something is, 0 at the middle and 1 at the rim. */
    private float out(float x, float y) { return (float) Math.min(1.2, Math.hypot((x - c.cx) / c.rx, (y - c.cy) / c.ry)); }
    /** How starved something that far out is, 0 to 1. */
    private float starved(float out) { return dark ? smooth(0, .35F, now - inAt - out * IN) : now - outAt < out * OUT ? 1 : 0; }
    /** Seconds since the air got back to it. */
    private float since(float out) { return dark ? 99 : now - outAt - out * OUT; }
    private float held() { return dark ? smooth(HELD, HELD + .6F, now - inAt) : 0; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float[] rgb(int c) { return new float[] {c >> 16 & 255, c >> 8 & 255, c & 255}; }

    // ---- The bed of coal

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        BED.clear(); TRAIL.clear(); GLOW.clear();
        float step = Math.max(12, c.r * .095F);
        for (float y = c.top - step; y < c.top + c.height + step; y += step * .8F) for (float x = c.left - step; x < c.left + c.width + step; x += step) {
            float i = x * 1.7F + y * 3.1F;
            BED.add(new Coal(-1, 0, x + (hash(i + 1) - .5F) * step, y + (hash(i + 2) - .5F) * step, step * (.45F + .3F * hash(i + 3)), hash(i + 4)));
        }
        for (int b = 0; b < 3; b++) {
            int branch = b;
            float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]);
            float far = (float) c.places().stream().filter(p -> p.node().branch() == branch).mapToDouble(p -> p.radius() * along(branch)).max().orElse(c.r);
            int i = 0;
            for (float r = c.r * .13F; r < far; r += c.r * .021F, i++) for (int j = 0; j < 2; j++) {
                float seed = b * 97 + i * 3.7F + j * 11.3F, o = (hash(seed + 3) - .5F) * c.r * .07F, q = r + (hash(seed + 9) - .5F) * c.r * .02F;
                TRAIL.add(new Coal(b, q, c.cx + ca * q - sa * o, c.cy + sa * q + ca * o, c.r * (.011F + .011F * hash(seed + 5)), hash(seed + 7)));
            }
            FRONT[b] = -1;
        }
    }
    private void bed() {
        float far = Math.max(c.width, c.height) * .6F;
        solid.blob(c.cx, c.cy, far, far, 0x2E1A16, .8F);
        for (Coal q : BED) lump(q.x, q.y, q.s, q.h * 60, mix(0x16100F, 0x261C1B, q.h), .6F);
    }
    /** A coal: six uneven corners. */
    private void lump(float x, float y, float s, float seed, int rgb, float a) {
        solid.color(rgb);
        float lx = 0, ly = 0, turn = hash(seed) * TAU;
        for (int j = 0; j <= 6; j++) {
            float t = turn + j % 6 / 6F * TAU, q = s * (.75F + .4F * hash(seed + j % 6 + 6)), px = x + (float) Math.cos(t) * q, py = y + sin(t) * q;
            if (j > 0) solid.tri(x, y, a, lx, ly, a, px, py, a);
            lx = px; ly = py;
        }
    }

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
            float want = c.reach(b, learned) * along(b);
            FRONT[b] = FRONT[b] < 0 ? want : FRONT[b] + (want - FRONT[b]) * Math.min(1, dt * (want > FRONT[b] ? 7 : 5));
        }
        if (dark) blue = held() > .5F;
    }
    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }

    private void gleam(float x, float y, float r, float a, int rgb) { if (a > .01F) light.blob(x, y, r, r, rgb, a); }

    /** Tongues of flame standing at a point: {@code w} across, {@code h} high, and blue where there is much air at the root. */
    private void flame(float x, float y, float w, float h, float a, float seed, float air) {
        if (a <= .02F) return;
        float t = calm ? 0 : now;
        for (int layer = 0; layer < 2; layer++) {
            float q = layer == 0 ? 1 : .62F;
            float[] tip = rgb(layer == 0 ? mix(RED, 0x1E46BE, air) : mix(FIRE, BLUE, air)), root = rgb(layer == 0 ? mix(FIRE, BLUE, air) : mix(GOLD, AIR, air));
            for (int i = 0; i < 3; i++) {
                float ox = x + (i - 1) * w * .55F * q, high = h * q * (i == 1 ? 1 : .68F) * (.84F + .2F * sin(t * 7 + i * 2.1F + seed)), sway = calm ? 0 : sin(t * 4.3F + i * 1.7F + seed) * w * .35F;
                tongue(ox, y + w * .25F, w * .5F * q, high + w * .25F, sway, root, tip, a);
            }
        }
    }
    private static final float[] RISE = {0, .16F, .4F, .7F, 1}, WIDE = {.25F, 1, .82F, .36F, 0}, STRONG = {1, 1, .95F, .7F, 0};
    private void tongue(float x, float y, float w, float h, float sway, float[] root, float[] tip, float a) {
        for (int i = 0; i < 4; i++) {
            float y0 = y - h * RISE[i], y1 = y - h * RISE[i + 1], x0 = x + sway * RISE[i] * RISE[i], x1 = x + sway * RISE[i + 1] * RISE[i + 1];
            float[] c0 = blend(root, tip, RISE[i]), c1 = blend(root, tip, RISE[i + 1]);
            solid.quad(x0 - w * WIDE[i], y0, c0, a * STRONG[i], x0 + w * WIDE[i], y0, c0, a * STRONG[i], x1 + w * WIDE[i + 1], y1, c1, a * STRONG[i + 1], x1 - w * WIDE[i + 1], y1, c1, a * STRONG[i + 1]);
        }
    }
    private static float[] blend(float[] a, float[] b, float k) { return new float[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])}; }

    private void smoke(float x, float y, float s, float a, float seed) {
        if (a <= .02F) return;
        for (int i = 0; i < 4; i++) {
            float f = ((calm ? .3F : now * .35F) + i / 4F + hash(seed + i) * .2F) % 1;
            lump(x + sin(f * 5 + i + seed) * s * .5F, y - f * s * 4.4F, s * (.4F + .7F * f), seed + i, 0x3E3636, .5F * a * Math.min(1, f * 5) * (1 - f));
        }
    }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F, ex = dx / l * w * .2F, ey = dy / l * w * .2F;
        x0 -= ex; y0 -= ey; x1 += ex; y1 += ey;
        on.color(rgb);
        on.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        on.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    /** Cracks across a dark coal. */
    private void cracks(float x, float y, float s, float a, int rgb, float seed) {
        if (a <= .02F) return;
        float k = a * (calm ? .9F : .75F + .25F * sin(now * 5 + seed)), w = Math.max(.7F, s * .17F);
        for (int i = 0; i < 3; i++) {
            float g = i * 2.1F + seed, x0 = x + (float) Math.cos(g) * s * .15F, y0 = y + sin(g) * s * .15F, x1 = x + (float) Math.cos(g + .35F) * s * .55F, y1 = y + sin(g + .35F) * s * .55F;
            line(solid, x0, y0, x1, y1, w, rgb, k);
            line(solid, x1, y1, x + (float) Math.cos(g) * s * .95F, y + sin(g) * s * .95F, w * .8F, rgb, k);
        }
        gleam(x, y, s * 1.8F, .3F * k, rgb);
    }

    // ---- The three trails

    private void trail() {
        for (Coal q : TRAIL) {
            float front = FRONT[q.branch], live = front > c.r * .125F ? Math.clamp((front - q.along) / (c.r * .05F) + 1, 0F, 1F) : 0, out = out(q.x, q.y), d = starved(out), e = since(out);
            float pulse = calm ? .8F : .72F + .28F * sin(now * 2.2F + q.h * 20), flare = e > 0 && e < .6F ? 1 - e / .6F : 0;
            lump(q.x, q.y, q.s * 1.35F, q.h * 90, NIGHT, .75F);
            lump(q.x, q.y, q.s, q.h * 90, mix(mix(0x2E2626, FIRE, live * pulse * (1 - d * .86F)), AIR, flare * live), 1);
            if (live > .5F && q.h > .62F && d < .5F) flame(q.x, q.y, q.s * 1.1F, q.s * 4.2F, .75F * live * (1 - d), q.h * 40, flare);
            if (live > .5F && d > .5F && q.h > .8F) smoke(q.x, q.y, q.s * 1.2F, d, q.h * 30);
        }
    }
    /** What ties a node off to one side to its trail: a bent poker, so two evolutions are a pair of tongs with one hot jaw. */
    private void poker(Place p, Set<String> learned) {
        int b = p.node().branch();
        float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca;
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float root = r - c.r * .075F, x = c.cx + ca * root, y = c.cy + sa * root, mx = x - sa * o * .9F, my = y + ca * o * .9F, l = lit(p), hot = l * (1 - starved(out(p.x(), p.y())) * .8F);
        for (int pass = 0; pass < 3; pass++) {
            int rgb = pass == 0 ? NIGHT : pass == 1 ? mix(ASH, FIRE, hot) : GOLD;
            float w = (pass == 0 ? 4.6F : pass == 1 ? 2.1F : .8F) * z, a = pass == 0 ? .9F : pass == 1 ? .65F + .35F * l : .8F * hot, lx = x, ly = y;
            if (a <= .02F) continue;
            for (int i = 1; i <= 8; i++) {
                float k = i / 8F, u = 1 - k, px = u * u * x + 2 * u * k * mx + k * k * p.x(), py = u * u * y + 2 * u * k * my + k * k * p.y();
                line(solid, lx, ly, px, py, w, rgb, a);
                lx = px; ly = py;
            }
        }
    }

    // ---- A node is a coal

    private void shape(SkillCatalog.Node n, float x, float y, float s, float seed, int rgb, float a) {
        if (n.signature()) {
            // Two wings, and the coal they rise from.
            solid.color(rgb);
            for (int side = -1; side <= 1; side += 2) {
                solid.tri(x, y + s * 1.05F, a, x + side * s * .75F, y - s * .1F, a, x, y - s * .3F, a);
                solid.tri(x + side * s * .75F, y - s * .1F, a, x + side * s * 1.85F, y - s * .95F, a, x + side * s * .5F, y - s * .55F, a);
                solid.tri(x, y - s * .3F, a, x + side * s * .75F, y - s * .1F, a, x + side * s * .5F, y - s * .55F, a);
            }
        } else if (n.active()) {
            solid.color(rgb);
            float q = s * 1.4F;
            solid.tri(x - q, y, a, x, y - q, a, x + q, y, a); solid.tri(x - q, y, a, x + q, y, a, x, y + q, a);
        } else if (n.capstone()) solid.disc(x, y, s * 1.3F, rgb, a);
        else lump(x, y, s * 1.12F, seed, rgb, a);
    }
    private void coal(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY;
        float x = p.x(), y = p.y(), l = lit(p), d = l * starved(out(x, y)), burn = l * (1 - d), seed = p.radius() * 60 + p.index() * 7 + n.branch() * 19;
        float s = c.unit() * size(n) * (n.signature() ? .74F : n.capstone() ? .86F : .84F), e = since(out(x, y)), flare = e > 0 && e < .6F ? 1 - e / .6F : 0;
        int edge = mix(ready ? mix(ASH, GOLD, .6F) : is == State.WAITING ? ASH : 0x453C3A, FIRE, burn);
        if (picked) gleam(x, y, s * 4.2F, .55F, ready ? BLUE : FIRE);
        gleam(x, y, s * 3.6F, .32F * burn, FIRE);
        if (burn > .05F && !n.signature()) flame(x, y - s * .4F, s * .95F, s * (n.capstone() ? 4.2F : 3.1F), burn, seed, flare);
        shape(n, x, y + .5F, s * 1.36F, seed, 0x060304, .88F);
        shape(n, x, y, s * 1.12F, seed, edge, 1);
        shape(n, x, y, s * .86F, seed, mix(mix(0x261E1E, mix(FIRE, GOLD, .35F), burn), SOOT, d), 1);
        if (n.capstone()) { solid.disc(x, y, s * .74F, mix(edge, WHITE, .3F * burn), 1); solid.disc(x, y, s * .58F, mix(mix(0x261E1E, FIRE, burn), SOOT, d), 1); }
        if (burn > .3F && !n.signature()) solid.disc(x, y, s * .42F, WHITE, burn);
        if (n.signature() && burn > .1F) {
            for (int side = -1; side <= 1; side += 2) flame(x + side * s * 1.1F, y - s * .5F, s * .5F, s * 1.7F, burn, side * 3, flare);
            solid.disc(x, y + s * .25F, s * .3F, WHITE, burn);
        }
        if (d > .05F) { cracks(x, y, s, d, mix(CRACK, BLUE, held()), seed); smoke(x, y - s, s * .9F, d, seed); }
        // It could be lit now: a little air moves round it.
        if (ready) for (int o = 0; o < 2; o++) for (int i = 0; i < 6; i++) {
            float a0 = (calm ? 0 : now * 1.4F) + o * TAU / 2 + i * .28F, a1 = a0 + .28F, at = s * 1.8F;
            line(solid, x + (float) Math.cos(a0) * at, y + sin(a0) * at, x + (float) Math.cos(a1) * at, y + sin(a1) * at, Math.max(.7F, s * .22F) * (.4F + i / 8F), BLUE, .3F + i * .12F);
        }
        // The flare as it catches.
        float lit = 9;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) lit = Math.min(lit, now - r.at());
        if (lit < .7F) { gleam(x, y, s * 5 * (1 - lit), .7F * (1 - lit / .7F), GOLD); flame(x, y, s * 1.6F, s * 6 * (1 - lit / .8F), 1 - lit / .7F, seed + 3, 0); }
    }
    /** The backdraft on a learned node: air drawn in, then tongues running out from it, blue first, and its soot torn off. */
    private void burst(Place p) {
        float e = since(out(p.x(), p.y())), l = lit(p), s = c.unit() * size(p.node()) * .9F, x = p.x(), y = p.y(), seed = p.radius() * 60 + p.index() * 3;
        if (l < .5F || e < -.25F || e > .9F || now - outAt > 3) return;
        if (e < 0) {
            float k = 1 + e / .25F;
            for (int i = 0; i < 7; i++) { float a = i / 7F * TAU + seed, r0 = s * (3.4F - 2.4F * k), r1 = r0 + s * 1.1F * (1 - k) + 1; line(solid, x + (float) Math.cos(a) * r0, y + sin(a) * r0, x + (float) Math.cos(a + .2F) * r1, y + sin(a + .2F) * r1, z, AIR, .7F * k); }
            return;
        }
        float q = 1 - Math.min(1, e / .45F), k = 1 - q * q * q, a = (1 - smooth(.3F, .9F, e)) * (calm ? .5F : 1), b = Math.max(blue ? 1 : 0, 1 - smooth(.05F, .22F, e));
        gleam(x, y, s * 4 * k, .5F * a, b > .5F ? BLUE : FIRE);
        for (int i = 0; i < 9; i++) { float g = i / 9F * TAU + seed, r = s * 2.4F * k * (.8F + .3F * hash(seed + i)); flame(x + (float) Math.cos(g) * r, y + sin(g) * r * .9F + s * .5F, s * .6F, s * (2.2F - 1.2F * k), a, i, b); }
        for (int i = 0; i < 7; i++) {
            float g = hash(seed + i) * TAU, r = s * (1 + 3.4F * k * hash(seed + i + 9)), h = s * .34F * (1.4F - k * .6F), w = g + e * 6, px = x + (float) Math.cos(g) * r, py = y + sin(g) * r - s * k;
            solid.color(SOOT);
            solid.tri(px + (float) Math.cos(w) * h, py + sin(w) * h, a, px + (float) Math.cos(w + 2.1F) * h, py + sin(w + 2.1F) * h, a, px + (float) Math.cos(w + 4.2F) * h, py + sin(w + 4.2F) * h, a);
        }
    }

    // ---- The chest in the middle: you

    private void chest(int level) {
        float r = c.r * .108F, k = dark ? smooth(0, .9F, now - inAt) : 1 - smooth(0, .5F, now - outAt), swell = r * (1 + .07F * k + (calm ? 0 : .02F * sin(now * 1.6F)));
        int hot = held() > .5F || !dark && blue ? BLUE : FIRE, n = level >= 20 ? 7 : level >= 10 ? 5 : 3;
        gleam(c.cx, c.cy, r * 2.6F, .2F + .35F * k, hot);
        solid.disc(c.cx, c.cy, swell * 1.06F, mix(ASH, hot, .35F + .65F * k), 1);
        solid.disc(c.cx, c.cy, swell * .97F, NIGHT, 1);
        for (int i = 0; i < n; i++) {
            float v = (i - (n - 1) / 2F) / Math.max(3, n) * 1.5F, y = c.cy + v * r, w = r * (float) Math.sqrt(Math.max(.05F, 1 - v * v)) * .68F, on = Math.clamp(k * n - i, 0F, 1F);
            for (int side = -1; side <= 1; side += 2) {
                float x0 = c.cx + side * r * .08F, y0 = y - r * .04F, x1 = c.cx + side * w * .6F, y1 = y - r * .05F, x2 = c.cx + side * w, y2 = y + r * .08F;
                line(solid, x0, y0, x1, y1, r * .115F, mix(RED, hot, on), .55F + .45F * on); line(solid, x1, y1, x2, y2, r * .115F, mix(RED, hot, on), .55F + .45F * on);
                if (on > .05F) { int core = hot == BLUE ? AIR : GOLD; line(solid, x0, y0, x1, y1, r * .05F, core, on); line(solid, x1, y1, x2, y2, r * .05F, core, on); }
            }
        }
        // Air going in from the rim, and the edge of it going out.
        float e = now - inAt, o = now - outAt;
        if (dark && e < 1.3F) for (int i = 0; i < 18; i++) {
            float g = i / 18F * TAU + hash(i) * .3F, f = Math.clamp(e / 1.1F - hash(i + 40) * .25F, 0F, 1F);
            if (f <= 0 || f >= 1) continue;
            float q = .95F - .84F * f * f, far = q + .14F * (1 - f) + .01F, a = .65F * sin(f * (float) Math.PI), w = (2.4F * (1 - f) + .7F) * z;
            line(solid, c.px(g, q), c.py(g, q), c.px(g + .06F, (q + far) / 2), c.py(g + .06F, (q + far) / 2), w, FIRE, a);
            line(solid, c.px(g + .06F, (q + far) / 2), c.py(g + .06F, (q + far) / 2), c.px(g + .16F, far), c.py(g + .16F, far), w * .6F, FIRE, a);
        }
        if (!dark && o < OUT * 1.2F && o >= 0) { float q = r / c.r + o / OUT; light.hoop(c.cx, c.cy, q * c.rx, q * c.ry, .03F, AIR, .55F * (1 - o / (OUT * 1.2F))); }
    }
}
