package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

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
 * Vibe's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/vibe-rework-tree.html}): a steel plate
 * with sand on it, which walks away from whatever shakes and lies down along the lines that are still, and three strings
 * that swing between still points once something on them is learned. The still points are the skills; a pair of evolutions
 * is the two prongs of one tuning fork, and only the chosen one hums. In the middle a ring closes on a drum once a second:
 * pressed three times, each time as it lands, the drum opens as a foe would, and the blow throws the sand into its next
 * figure. A finger on the plate holds it still, so the sand comes to it.
 */
final class VibeCompass {
    /** The three colours mean what they mean in a fight: a beat that is found, a thing that is shaking, and now. */
    private static final int COBALT = 0x3A72FF, AQUA = 0x9FF2EE, APRICOT = 0xFFA552, DEEP = 0x0A1C4E, SAND = 0xB0BACE, STEEL = 0x4A5870, NIGHT = 0x060B18, WHITE = 0xFFFFFF;
    /** The figures the sand lies down in, one after another: how many times the plate folds each way. */
    private static final int[][] FIGURES = {{1, 2}, {2, 3}, {1, 4}, {3, 4}, {2, 5}, {1, 3}, {3, 5}};
    private static final int GRAINS = 3000, HARDEST = 40;
    /** Seconds the blow takes to leave the plate, the drum stays open, and either side of the beat a press counts for. */
    private static final float BLOW = 1.4F, OPEN = 4, WINDOW = .25F;

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    /** Every grain: across and down (-1 to 1 of half the plate), its way, and how lively it still is. */
    private static final float[] X = new float[GRAINS], Y = new float[GRAINS], WAY_X = new float[GRAINS], WAY_Y = new float[GRAINS], LIVELY = new float[GRAINS];
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = {-1, -1, -1};
    private static String laid = "";
    private static boolean sanded;
    private static int figure = 1, beats;
    private static float before, struck = -20, lastBeat = -9, pressed = -9;
    private static boolean caught;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z, half;
    private final boolean calm;

    private VibeCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        half = Math.max(c.width, c.height) / 2F;
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { struck = -20; lastBeat = pressed = -9; }
        VibeCompass v = new VibeCompass(c, g.pose().last().pose(), now);
        float dt = Math.clamp(now - before, 0, .05F);
        v.layout();
        v.step(dt, learned);
        before = now;
        v.plate();
        v.sand(dt, over == null, mouseX, mouseY);
        v.blow();
        for (int b = 0; b < 3; b++) v.string(b, c.opened(b, level));
        for (Place p : c.places()) v.spur(p);
        for (Place p : c.places()) v.fork(p, state, learned);
        v.quiet();
        for (Place p : c.places()) v.node(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        v.drum();
        v.solid.finish(false);
        v.light.finish(true);
    }

    // ---- The drum in the middle, which keeps the power's own time

    static boolean onDrum(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .13F; }

    /** A blow on the drum: in time it counts, and the third opens it. Early or late costs nothing. */
    static void tap() {
        float at = (Util.getMillis() % 3_600_000L) / 1000F, beat = Math.round(at);
        caught = Math.abs(at - beat) <= WINDOW;
        pressed = at;
        if (caught && beat != lastBeat) {
            beats = beat - lastBeat < 7 && beat > lastBeat && beats < 3 ? beats + 1 : 1;
            lastBeat = beat;
            if (beats >= 3) { struck = at; figure = (figure + 1) % FIGURES.length; }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.VIBE_ECHO.get(), caught ? 1 + .25F * beats : .6F, caught ? .5F : .2F));
    }
    /** Seconds from the nearest beat, less than nothing before it. */
    private float off() { float k = now % 1; return k > .5F ? k - 1 : k; }
    private float since() { return now < struck ? 99 : now - struck; }

    private void drum() {
        float r = c.r * .108F, e = since(), open = e < OPEN ? smooth(0, .25F, e) * (1 - smooth(OPEN - .5F, OPEN, e)) : 0;
        float near = calm ? 0 : Math.max(0, 1 - Math.abs(off()) / WINDOW), said = Math.max(0, 1 - (now - pressed) / .5F);
        int have = now >= lastBeat && now - lastBeat < 7 && open <= 0 ? beats % 3 : 0;
        gleam(c.cx, c.cy, r * 2.5F, .26F + .3F * near + .2F * open, open > .3F || near > .4F ? APRICOT : COBALT);
        solid.disc(c.cx, c.cy, r, NIGHT, 1);
        // The figure in the skin: two lobes more for every blow in time.
        int lobes = 3 + have * 2, tint = mix(COBALT, AQUA, have / 2F);
        for (float q : new float[] {.62F, .34F}) {
            float turn = .1F + .1F * have, swing = calm ? 1 : (float) Math.cos(now * 9 + q * 9);
            loop(solid, 56, 1.4F * z, tint, .95F, a -> r * q * (1 + turn * (float) Math.cos(lobes * a) * swing), c.cx, c.cy);
        }
        if (open > .02F) door(c.cx, c.cy, r * .5F, r * .86F, open);
        ring(solid, c.cx, c.cy, r, mix(caught || said <= 0 ? STEEL : SAND, APRICOT, Math.max(Math.max(near, open), caught ? said : 0)), .95F, 1.5F * z);
        if (calm) return;
        float far = 1 - now % 1;
        ring(light, c.cx, c.cy, r * (1 + 1.1F * far), mix(APRICOT, AQUA, Math.min(1, far * 2.4F)), .15F + .75F * (1 - far) * (1 - far), (.8F + 1.1F * (1 - far)) * z);
    }

    /** Another sky, through a tear with a frayed apricot lip. */
    private void door(float x, float y, float w, float h, float open) {
        int n = 36;
        for (int i = 0; i < n; i++) {
            float a0 = i * TAU / n, a1 = (i + 1) * TAU / n, w0 = frayed(a0) * open * w, w1 = frayed(a1) * open * w, h0 = frayed(a0) * (.75F + .25F * open) * h, h1 = frayed(a1) * (.75F + .25F * open) * h;
            float x0 = x + (float) Math.cos(a0) * w0, y0 = y + sin(a0) * h0, x1 = x + (float) Math.cos(a1) * w1, y1 = y + sin(a1) * h1;
            float low = (sin(a0) + sin(a1)) / 2;
            solid.color(low < 0 ? mix(0x8FD8F2, 0x1B4FB0, -low) : low < .25F ? 0xFFD9A8 : mix(0x274A5E, 0x0D2233, low));
            solid.tri(x, y, 1, x0, y0, 1, x1, y1, 1);
            line(solid, x0, y0, x1, y1, 1.4F * z, mix(APRICOT, WHITE, .35F), 1);
            line(light, x0, y0, x1, y1, 4.5F * z, APRICOT, .35F);
        }
    }
    private float frayed(float a) { float t = calm ? 0 : now; return 1 + .07F * sin(a * 5 + t * 5) + .05F * sin(a * 9 - t * 7); }

    // ---- The plate and the sand on it

    private static float shake(float u, float v, int n, int m) {
        float pi = (float) Math.PI;
        return Mth.cos(n * pi * u) * Mth.cos(m * pi * v) - Mth.cos(m * pi * u) * Mth.cos(n * pi * v);
    }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (!key.equals(laid)) { laid = key; GLOW.clear(); FRONT[0] = FRONT[1] = FRONT[2] = -1; }
        if (sanded) return;
        // The first figure has already settled.
        sanded = true;
        int[] f = FIGURES[figure];
        for (int i = 0, q = 0; i < GRAINS; q++) {
            float u = hash(q * 1.31F + 11) * 2 - 1, v = hash(q * 2.17F + 12) * 2 - 1, loose = hash(q * 3.71F + 13);
            if (Math.abs(shake(u, v, f[0], f[1])) < .03F + .12F * loose * loose * loose || q > GRAINS * HARDEST) { X[i] = u; Y[i] = v; i++; }
        }
    }

    private void plate() {
        light.blob(c.cx, c.cy, half * 1.1F, half * .9F, 0x16305C, .5F);
        // Brushed steel, and the plate's edge.
        for (int i = 0; i < 60; i++) {
            float x0 = c.left + c.width * hash(i * 1.7F + 2) - 20, y = c.top + c.height * hash(i * 2.9F + 3), x1 = Math.min(c.left + c.width, x0 + 40 + 90 * hash(i * 4.3F + 4));
            line(solid, Math.max(c.left, x0), y, x1, y, .7F, 0xA0BEE6, .012F + .03F * hash(i * .9F + 1));
        }
        float x0 = c.left + 3, y0 = c.top + 3, x1 = c.left + c.width - 3, y1 = c.top + c.height - 3;
        line(solid, x0, y0, x1, y0, .7F, AQUA, .12F); line(solid, x0, y1, x1, y1, .7F, AQUA, .12F); line(solid, x0, y0, x0, y1, .7F, AQUA, .12F); line(solid, x1, y0, x1, y1, .7F, AQUA, .12F);
    }

    /** Sand can't lie where a plate shakes, so each grain walks down the slope of the figure until it finds a line that is still. */
    private void sand(float dt, boolean free, float mouseX, float mouseY) {
        int[] f = FIGURES[figure];
        float pi = (float) Math.PI, n = f[0] * pi, m = f[1] * pi, e = since(), front = e * 1.5F, mx = (mouseX - c.cx) / half, my = (mouseY - c.cy) / half, reach = 34 / half, wide = Math.clamp(half / 420, .7F, 1);
        boolean finger = free && mouseX >= c.left && mouseY >= c.top && mouseX < c.left + c.width && mouseY < c.top + c.height;
        for (int i = 0; i < GRAINS; i++) {
            float x = X[i], y = Y[i], wild = hash(i * 1.93F + Mth.floor(now * 20) * .37F), other = hash(i * 2.71F + Mth.floor(now * 20) * .53F);
            // The blow goes out through the plate and throws the sand up.
            if (e < BLOW && LIVELY[i] < .5F) {
                float d = (float) Math.hypot(x, y);
                if (d < front && d > front - 1.5F * dt - .02F) { float a = wild * TAU, k = .25F + .55F * other; WAY_X[i] = Mth.cos(a) * k; WAY_Y[i] = Mth.sin(a) * k; LIVELY[i] = 1; }
            }
            float cnx = Mth.cos(n * x), cmy = Mth.cos(m * y), cmx = Mth.cos(m * x), cny = Mth.cos(n * y), h = cnx * cmy - cmx * cny;
            float fx = -n * Mth.sin(n * x) * cmy + m * Mth.sin(m * x) * cny, fy = -m * cnx * Mth.sin(m * y) + n * cmx * Mth.sin(n * y);
            float loud = Math.min(1, Math.abs(h)), go = .32F * dt * Math.min(1, loud * 3) * Math.signum(h) / ((float) Math.hypot(fx, fy) + 1.5F);
            x -= fx * go; y -= fy * go;
            if (loud > .05F && !calm) { x += (wild - .5F) * .6F * loud * dt; y += (other - .5F) * .6F * loud * dt; }
            if (LIVELY[i] > .01F) {
                x += WAY_X[i] * dt; y += WAY_Y[i] * dt;
                WAY_X[i] *= 1 - 3.2F * dt; WAY_Y[i] *= 1 - 3.2F * dt; LIVELY[i] *= 1 - 1.7F * dt;
            }
            if (finger) {
                float dx = mx - x, dy = my - y, d = (float) Math.hypot(dx, dy);
                if (d < reach * 2.2F && d > .001F) { float k = (d > reach * .42F ? .5F : -.3F) * dt * (1 - d / (reach * 2.2F)); x += dx / d * k; y += dy / d * k; LIVELY[i] = Math.max(LIVELY[i], .25F * (1 - d / (reach * 2.2F))); }
            }
            if (x < -1 || x > 1) x = Math.clamp(-x * .98F, -1, 1);
            if (y < -1 || y > 1) y = Math.clamp(-y * .98F, -1, 1);
            X[i] = x; Y[i] = y;
            float px = c.cx + x * half, py = c.cy + y * half, up = LIVELY[i];
            if (px < c.left + 5 || py < c.top + 5 || px > c.left + c.width - 6 || py > c.top + c.height - 6) continue;
            if (up > .08F) solid.square(px, Math.max(c.top + 4, py - (up > .3F ? 13 * up : 0)), wide * (1 + .5F * up), mix(SAND, AQUA, up * 1.6F), .34F + .5F * up);
            else solid.square(px, py, wide, SAND, .34F);
        }
    }
    private void blow() {
        float e = since(), r = e * 1.5F * half;
        if (e >= BLOW) return;
        for (int i = 0; i < 3; i++) ring(light, c.cx, c.cy, r - i * 8, mix(APRICOT, AQUA, smooth(0, .35F, e)), (.8F - .3F * i) * (1 - e / BLOW) * (calm ? .4F : 1), 1.8F - i * .5F);
    }
    /** How hard the blow is shaking whatever stands this far from the middle, as it passes and rings on. */
    private float hit(float r) { float d = since() * 1.5F * half - r; return d > 0 && since() < 9 ? (float) Math.exp(-d / (half * .55F)) : 0; }

    // ---- What moves

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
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
    }
    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }

    // ---- A branch is a string: it swings between still points, and the still points are what you know

    private void string(int b, boolean open) {
        float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), from = c.r * .13F;
        List<Float> steps = c.places().stream().filter(p -> p.node().branch() == b).map(p -> p.radius() * along(b)).distinct().sorted().toList();
        for (int i = 0; i < steps.size(); i++) {
            float to = steps.get(i), live = Math.clamp((FRONT[b] - from) / (to - from), 0, 1), h = hit((from + to) / 2);
            swing(c.cx + ca * from, c.cy + sa * from, c.cx + ca * to, c.cy + sa * to, c.r * (.024F + .03F * h) * (.4F + .6F * live), live, h, i, open);
            from = to;
        }
    }
    /** One length of it, {@code far} either side: straight while nothing is known there, and the blur of its swing once something is. */
    private void swing(float ax, float ay, float bx, float by, float far, float live, float h, int turn, boolean open) {
        float l = Math.max(.01F, (float) Math.hypot(bx - ax, by - ay)), nx = -(by - ay) / l, ny = (bx - ax) / l;
        int n = 14;
        if (live < .99F) line(solid, ax, ay, bx, by, .9F * z, open ? COBALT : STEEL, (open ? .6F : .5F) * (1 - live));
        if (live <= .01F) return;
        float w = calm ? .8F : (float) Math.cos(now * 7 + turn * Math.PI);
        float[] ways = {1, .62F, .2F, -.2F, -.62F, -1};
        for (int j = 0; j < n; j++) {
            float k0 = j / (float) n, k1 = (j + 1F) / n, s0 = sin(k0 * (float) Math.PI) * far, s1 = sin(k1 * (float) Math.PI) * far;
            float x0 = ax + (bx - ax) * k0, y0 = ay + (by - ay) * k0, x1 = ax + (bx - ax) * k1, y1 = ay + (by - ay) * k1;
            solid.color(mix(COBALT, AQUA, .3F));
            float a = (.16F + .14F * h) * live;
            solid.tri(x0 + nx * s0, y0 + ny * s0, a, x0 - nx * s0, y0 - ny * s0, a, x1 - nx * s1, y1 - ny * s1, a);
            solid.tri(x0 + nx * s0, y0 + ny * s0, a, x1 - nx * s1, y1 - ny * s1, a, x1 + nx * s1, y1 + ny * s1, a);
            for (float q : ways) line(solid, x0 + nx * s0 * q, y0 + ny * s0 * q, x1 + nx * s1 * q, y1 + ny * s1 * q, .6F * z, mix(COBALT, AQUA, .25F + .6F * Math.abs(q)), (Math.abs(q) > .9F ? .5F : .24F) * live);
            float o0 = s0 * w, o1 = s1 * w;
            line(light, x0 + nx * o0, y0 + ny * o0, x1 + nx * o1, y1 + ny * o1, 3 * z, AQUA, .22F * live);
            line(solid, x0 + nx * o0, y0 + ny * o0, x1 + nx * o1, y1 + ny * o1, 1.1F * z, mix(AQUA, WHITE, .4F), .95F * live);
        }
    }
    /** A skill that stands off its string has a short string of its own, from the still point behind it. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), r = p.radius() * along(b);
        if (p.node().evolution() || Math.hypot(p.x() - (c.cx + ca * r), p.y() - (c.cy + sa * r)) < c.unit() * 1.5F) return;
        float root = r - c.r * .05F;
        swing(c.cx + ca * root, c.cy + sa * root, p.x(), p.y(), c.r * .014F * lit(p), lit(p), 0, 1, true);
    }

    /** Every name gets a dark place to be read on, and one that has to lie over a string a darker one. */
    private void quiet() {
        for (CompassLabels.Label one : c.names()) {
            CompassLabels.Box b = one.box();
            boolean side = CompassTree.side(one.place().node().branch());
            boolean clear = side ? b.y() > c.cy || b.y() + b.h() < c.cy : b.x() > c.cx || b.x() + b.w() < c.cx;
            line(solid, b.x() - 1, b.y() + b.h() / 2, b.x() + b.w() + 1, b.y() + b.h() / 2, b.h() + 2, NIGHT, clear ? .5F : .78F);
        }
    }

    /** Two evolutions are one tuning fork: only one prong of it hums. */
    private void fork(Place p, Function<SkillCatalog.Node, State> state, Set<String> learned) {
        if (!p.node().evolution()) return;
        for (Place o : c.places()) {
            if (!o.node().id().equals(p.node().rival()) || o.index() <= p.index()) continue;
            int b = p.node().branch();
            boolean on = learned.contains(p.node().id()) || learned.contains(o.node().id()), can = on || state.apply(p.node()) != State.LOCKED || state.apply(o.node()) != State.LOCKED;
            float ca = (float) Math.cos(BEARING[b]), sa = sin(BEARING[b]), back = c.r * (CompassTree.side(b) ? .048F : .07F), mx = (p.x() + o.x()) / 2, my = (p.y() + o.y()) / 2, sx = mx - ca * back, sy = my - sa * back;
            int body = on ? mix(STEEL, AQUA, .55F) : can ? mix(STEEL, WHITE, .35F) : STEEL;
            // Its foot stands on the string, wherever between the two of them that is.
            float r = p.radius() * along(b) - back, fx = c.cx + ca * r, fy = c.cy + sa * r;
            if (Math.hypot(sx - fx, sy - fy) > 1.5F) line(solid, fx, fy, sx, sy, z, body, .55F);
            for (Place m : List.of(p, o)) {
                float l = lit(m), hx = m.x() - mx, hy = m.y() - my, d = Math.max(.01F, (float) Math.hypot(hx, hy)), hum = l * 1.6F * z;
                float[] sways = l > .05F ? new float[] {-hum, hum, calm ? 0 : sin(now * 60) * hum} : new float[] {0};
                for (int s = 0; s < sways.length; s++) {
                    float off = sways[s], ox = hx / d * off, oy = hy / d * off, px = sx, py = sy, a = s == sways.length - 1 ? 1 : .35F, w = (s == sways.length - 1 ? 1.9F : 1) * z;
                    for (int j = 1; j <= 9; j++) {
                        float k = j / 9F, q0 = (1 - k) * (1 - k), q1 = 2 * k * (1 - k), q2 = k * k;
                        float x = q0 * sx + q1 * (sx + hx * .92F) + q2 * (m.x() + ox), y = q0 * sy + q1 * (sy + hy * .92F) + q2 * (m.y() + oy);
                        if (s == 0) line(solid, px, py, x, y, 3.8F * z, NIGHT, .8F);
                        line(solid, px, py, x, y, w, l > .05F ? mix(AQUA, WHITE, .3F) : body, a);
                        px = x; py = y;
                    }
                }
            }
            solid.disc(sx, sy, 1.9F * z, body, 1);
        }
    }

    // ---- A node is a still point

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is == State.LOCKED;
        float x = p.x(), y = p.y(), l = lit(p), h = hit((float) Math.hypot(x - c.cx, y - c.cy)), s = c.unit() * size(n) * (n.signature() ? .84F : n.capstone() ? .92F : .9F) * (1 + .2F * h * l), w = 1.5F * z, dim = far && l < .1F ? .8F : 1;
        int body = mix(ready ? mix(COBALT, AQUA, .35F) : far ? STEEL : mix(STEEL, COBALT, .5F), AQUA, l), core = mix(DEEP, mix(APRICOT, WHITE, .55F * h), l);
        if (picked) gleam(x, y, s * 4, .5F, AQUA);
        if (l > 0) gleam(x, y, s * 3, (.3F + .4F * h) * l, mix(AQUA, APRICOT, .35F));
        solid.disc(x, y, s * 1.6F, NIGHT, .88F);
        if (n.signature()) {
            // A figure of its own, with six lobes, slowly turning once it is known.
            float turn = calm ? 0 : now * .5F * l, deep = .36F * (l > .05F && !calm ? .75F + .25F * (float) Math.cos(now * 6) : 1);
            int m = 60;
            float px = 0, py = 0;
            for (int i = 0; i <= m; i++) {
                float a = i * TAU / m, q = s * (1.08F + deep * (float) Math.cos(6 * a)), qx = x + (float) Math.cos(a + turn) * q, qy = y + sin(a + turn) * q;
                if (i > 0) { solid.color(core); solid.tri(x, y, .95F, px, py, .95F, qx, qy, .95F); }
                px = qx; py = qy;
            }
            loop(solid, m, w, body, dim, a -> s * (1.08F + deep * (float) Math.cos(6 * (a - turn))), x, y);
            ring(solid, x, y, s * .42F, l > .3F ? WHITE : body, dim, w * .8F);
        } else if (n.capstone()) {
            // Rings, one in another.
            for (float q : new float[] {1.5F, 1.05F, .6F}) ring(solid, x, y, s * q, body, (q == 1.05F ? .8F : .95F) * dim, w);
            solid.disc(x, y, s * .34F, l > 0 ? core : body, dim);
        } else if (n.active()) {
            // A door on its feet.
            int m = 28;
            for (int i = 0; i < m; i++) {
                float a0 = i * TAU / m, a1 = (i + 1) * TAU / m, x0 = x + (float) Math.cos(a0) * s * .86F, y0 = y + sin(a0) * s * 1.36F, x1 = x + (float) Math.cos(a1) * s * .86F, y1 = y + sin(a1) * s * 1.36F;
                solid.color(core); solid.tri(x, y, 1, x0, y0, 1, x1, y1, 1);
                line(solid, x0, y0, x1, y1, w, body, dim);
            }
            if (l > 0) line(solid, x, y - s * .8F, x, y + s * .8F, .7F * z, WHITE, .6F * l);
        } else {
            solid.disc(x, y, s * 1.04F, core, 1);
            ring(solid, x, y, s * 1.04F, body, dim, w);
            if (l < .5F) solid.disc(x, y, s * .28F, body, dim);
        }
        // It could be learned now: its beat is closing on it, as a foe's would.
        if (ready) {
            float k = calm ? .3F : 1 - (now + p.radius() * 1.3F) % 1;
            ring(solid, x, y, s * (1.55F + .75F * k), mix(APRICOT, AQUA, Math.min(1, k * 2)), .2F + .75F * (1 - k), .9F * z);
        }
        float since = 9;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) since = Math.min(since, now - r.at());
        if (since < .7F) for (int i = 0; i < 3; i++) ring(light, x, y, c.r * (.03F + .16F * Math.max(0, since - i * .08F)), i > 0 ? AQUA : APRICOT, (1 - since / .7F) * .9F, 1.3F - i * .3F);
    }

    // ---- Shapes

    private interface Far { float at(float angle); }
    private static void loop(Light on, int n, float w, int rgb, float a, Far far, float x, float y) {
        float r = far.at(0), px = x + r, py = y;
        for (int i = 1; i <= n; i++) {
            float q = i * TAU / n, s = far.at(q), qx = x + (float) Math.cos(q) * s, qy = y + sin(q) * s;
            line(on, px, py, qx, qy, w, rgb, a);
            px = qx; py = qy;
        }
    }
    private static void ring(Light on, float x, float y, float r, int rgb, float a, float w) { if (r > 0 && a > .01F) loop(on, Math.clamp(Math.round(r * 2.4F), 20, 72), w, rgb, a, q -> r, x, y); }
    private static void line(Light on, float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        if (a <= .004F) return;
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F;
        on.color(rgb);
        on.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        on.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    private void gleam(float x, float y, float r, float a, int rgb) { if (a > .01F) light.blob(x, y, r, r, rgb, a); }
    private static float smooth(float a, float b, float x) { float k = Math.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
}
