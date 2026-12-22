package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.aged.Ageing;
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

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Entropy's art on the {@link CompassTree} (the sketch the user approved is {@code tools/effect-sketches/entropy-tree.html}):
 * four real things bolted to a plate, each worn out as far as its branch is learned, a square at a time. Brick runs south
 * (Ruin), an iron girder east (Rust), a wooden beam west (Rot) and a bar of gold north (Dust); each skill is a rivet in
 * them, and in the middle is a copper plate with the bearer's own handprint, greener with every Level. Rust blooms in the
 * backing wherever the mouse rests. Press the plate, and everything old falls off at once, and then it is as it was.
 */
final class EntropyCompass {
    private static final int CREAM = 0xFFF0DA;
    /** Seconds: how long the knocked pieces take to fall, and when all of it is back. */
    private static final float FALL = 1.15F, BACK = 2.1F;
    private static final String[] HAND = {"...#.#....", "...#.#.#..", ".#.#.#.#..", ".#.#.#.#..", ".#.#.#.#..", ".#.#.#.#.#", ".#.#.#.#.#", ".#######.#", ".#########", ".########.", ".#######..", "..#####...", "..#####..."};

    /** One square of a branch: where it is, how far out, what it is new and old ({@code old} -1 is a hole), and the rivets near it. */
    private record Cell(int branch, float x, float y, float out, float wander, float h, float h2, int fresh, int old, boolean trunk, int[] near, float[] off) {}
    private record Spot(float x, float y, float d, float n, float h) {}
    private static final class Bloom { final float x, y, seed; float t, stay; Bloom(float x, float y, float seed) { this.x = x; this.y = y; this.seed = seed; } }

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static List<Cell> cells = List.of();
    private static List<Spot> plate = List.of();
    private static boolean[] fell = {};
    private static String laid = "";
    private static float s = 2;
    private static final Map<String, Float> EDGE = new HashMap<>();
    private static final float[] FRONT = {-1, -1, -1, -1};
    private static final List<Bloom> BLOOMS = new ArrayList<>();
    private static float before, knocked = -10;

    private final CompassTree c;
    private final Light out;
    private final float now, t;

    private EntropyCompass(CompassTree c, Matrix4f pose, float now) { this.c = c; this.now = now; t = VisualComfort.reduceFlashing() ? now * .3F : now; out = new Light(pose); }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        EntropyCompass e = new EntropyCompass(c, g.pose().last().pose(), now);
        float dt = Math.clamp(now - before, 0, .05F);
        if (now < before) { knocked = -10; BLOOMS.clear(); }
        before = now;
        e.layout();
        e.step(dt, learned, mouseX, mouseY, over);
        e.sheet();
        e.branches(level);
        e.middle(level);
        for (Place p : c.places()) e.hinge(p, state);
        for (Place p : c.places()) e.rivet(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        e.out.finish(false);
    }
    /** The plate in the middle, struck: true if that is where the mouse is. */
    static boolean onPlate(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    static void knock() { if (before - knocked > BACK || before < knocked) knocked = before; }
    private float struck() { return now < knocked ? 99 : now - knocked; }

    // ---- What they are made of

    private static float smooth(float a, float b, float x) { float k = Math.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    private static float h(float a, float b) { return hash(a + b * 2.449F + .37F); }
    private static float noise(float x, float y) {
        int i = Mth.floor(x), j = Mth.floor(y);
        float u = x - i, v = y - j;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return Mth.lerp(v, Mth.lerp(u, h(i, j), h(i + 1, j)), Mth.lerp(u, h(i, j + 1), h(i + 1, j + 1)));
    }
    private static int mix(int a, int b, float k) { return Ageing.mix(a, b, Math.clamp(k, 0, 1)); }
    private static int mul(int rgb, float k) { return Math.min(255, (int) ((rgb >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((rgb >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((rgb & 255) * k)); }

    /** A square of a branch when it is new, {@code a} along it and {@code o} across. */
    private static int made(int branch, int a, int o, int half) {
        float h = h(a + 91, o + 17);
        boolean rim = Math.abs(o) >= half;
        return switch (branch) {
            case 1 -> mul(rim ? 0xB0B4BA : Math.abs(o) >= half - 1 ? 0x62666E : 0x868A92, .94F + .1F * h);
            case 2 -> { int along = a + (o > 0 ? 9 : 0); yield mul(along % 18 == 0 || o == 0 ? 0x543A21 : 0xA87C4A, (.9F + .12F * h(along / 18, o)) * (.92F + .12F * h(a / 4, o * 3))); }
            case 0 -> { int row = a / 4, across = o + 40 + row % 2 * 4; yield mul(a % 4 == 0 || across % 8 == 0 ? 0x424042 : 0x7A7778, (.88F + .16F * h(row, across / 8)) * (.95F + .08F * h)); }
            default -> mul(rim ? 0xFFE282 : a % 14 == 0 ? 0xB07A24 : 0xE2B042, .94F + .1F * h);
        };
    }
    /** The same square, old, or -1 for a hole. */
    private static int gone(int branch, int a, int o, int half) {
        float h = h(a + 13, o + 5), n = noise(a * .21F + 7, o * .21F + branch * 9 + 9);
        if (h > (Math.abs(o) >= half ? .8F : branch == 3 ? .72F : .95F)) return -1;
        return switch (branch) {
            case 1 -> mix(0x462A1B, 0xB27046, n * 1.1F - .12F + .25F * (h - .5F));
            case 2 -> n > .68F ? 0x262018 : mix(0x3A2F21, 0x766244, n * 1.3F + .3F * (h - .5F));
            case 0 -> n > .7F ? 0x3A342E : mix(0x5C544B, 0x92887A, n * 1.2F + .3F * (h - .5F));
            default -> mix(0x544E47, 0xBCB4A8, n + .35F * (h - .5F));
        };
    }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        s = Math.max(1.5F, Math.round(c.r / 58 * 2) / 2F);
        int half = Math.max(3, Math.round(c.r * .05F / s)), arm = Math.max(1, Math.round(c.r * .014F / s));
        float pad = c.r * .075F;
        List<Cell> all = new ArrayList<>();
        for (int b = 0; b < 4; b++) {
            float ca = (float) Math.cos(CompassTree.BEARING[b]), sa = sin(CompassTree.BEARING[b]), long_ = b == 1 || b == 2 ? c.rx : c.ry, wide = half * s;
            int branch = b;
            List<Place> mine = c.places().stream().filter(p -> p.node().branch() == branch).toList();
            float[] along = new float[mine.size()], across = new float[mine.size()];
            float last = 0;
            for (int i = 0; i < mine.size(); i++) {
                Place p = mine.get(i);
                float dx = p.x() - c.cx, dy = p.y() - c.cy;
                along[i] = dx * ca + dy * sa; across[i] = -dx * sa + dy * ca;
                wide = Math.max(wide, Math.abs(across[i]) + pad); last = Math.max(last, along[i]);
            }
            int from = Math.round(c.r * .115F / s), to = Math.round(Math.min(long_ + 6, last + c.r * .1F) / s), side = (int) Math.ceil(wide / s);
            for (int a = from; a <= to; a++) for (int o = -side; o <= side; o++) {
                float r = a * s, off = o * s;
                boolean trunk = Math.abs(o) <= half;
                int edge = trunk ? o : 99;
                for (int i = 0; i < mine.size() && edge == 99; i++) {
                    if (Math.abs(across[i]) <= half * s) continue;
                    float da = Math.abs(along[i] - r), dn = Math.abs(across[i] - off);
                    // A plate at the end of an arm, with its own rim, and the arm out to it.
                    if (Math.max(da, dn) <= pad - s * .6F) edge = Math.max(da, dn) > pad - s * 1.7F ? half : half - 2;
                    else if (da <= arm * s && Math.signum(off) == Math.signum(across[i]) && Math.abs(off) < Math.abs(across[i])) edge = half - 2;
                }
                if (edge == 99) continue;
                List<Integer> near = new ArrayList<>();
                for (int i = 0; i < mine.size(); i++) if (Math.hypot(along[i] - r, across[i] - off) < c.r * .24F) near.add(i);
                int[] of = new int[near.size()]; float[] d = new float[near.size()];
                for (int i = 0; i < of.length; i++) { of[i] = c.places().indexOf(mine.get(near.get(i))); d[i] = (float) Math.hypot(along[near.get(i)] - r, across[near.get(i)] - off); }
                all.add(new Cell(b, c.cx + ca * r - sa * off, c.cy + sa * r + ca * off, r, (noise(a * .3F + b * 31, o * .3F + 40) - .5F) * c.r * .09F + (h(a, o + b * 77) - .5F) * s * 1.2F,
                        h(a * 3 + b, o * 7), h(a * 5, o * 11 + b), made(b, a, edge, half), gone(b, a, edge, half), trunk, of, d));
            }
        }
        cells = all;
        fell = new boolean[all.size()];
        List<Spot> spots = new ArrayList<>();
        float pr = c.r * .118F;
        for (int i = -(int) Math.ceil(pr / s); i <= pr / s; i++) for (int j = -(int) Math.ceil(pr / s); j <= pr / s; j++) {
            float d = (float) Math.hypot(i, j) * s;
            if (d <= pr) spots.add(new Spot(c.cx + i * s, c.cy + j * s, d / pr, noise(i * .33F + 40, j * .33F + 9), h(i + 60, j + 90)));
        }
        plate = spots;
        EDGE.clear();
        java.util.Arrays.fill(FRONT, -1);
    }

    // ---- What moves

    private void step(float dt, Set<String> learned, float mouseX, float mouseY, Place over) {
        for (Place p : c.places()) {
            String id = p.node().id();
            boolean has = learned.contains(id);
            float far = c.r * .15F;
            Float was = EDGE.get(id);
            // What was already learned when the page opened is simply old; what is learned now creeps out from its rivet.
            if (was == null) EDGE.put(id, has && CompassTree.RIPPLES.stream().noneMatch(r -> r.node().equals(id)) ? far : 0F);
            else EDGE.put(id, was + ((has ? far : 0) - was) * Math.min(1, dt * (has ? 2.4F : 5)));
        }
        for (int b = 0; b < 4; b++) {
            float want = 0;
            for (Place p : c.places()) if (p.node().branch() == b && learned.contains(p.node().id())) want = Math.max(want, (float) Math.hypot(p.x() - c.cx, 0) * (b == 1 || b == 2 ? 1 : 0) + (b == 1 || b == 2 ? 0 : Math.abs(p.y() - c.cy)) + c.r * .03F);
            FRONT[b] = struck() < BACK ? 0 : FRONT[b] < 0 ? want : FRONT[b] + (want - FRONT[b]) * Math.min(1, dt * (want > FRONT[b] ? 2.6F : 5));
        }
        boolean in = mouseX >= c.left && mouseX < c.left + c.width && mouseY >= c.top && mouseY < c.top + c.height;
        Bloom last = BLOOMS.isEmpty() ? null : BLOOMS.getLast();
        boolean resting = in && last != null && Math.hypot(last.x - mouseX, last.y - mouseY) < 9;
        if (in && over == null && !resting) { BLOOMS.add(last = new Bloom(mouseX, mouseY, (now * 37) % 90)); if (BLOOMS.size() > 22) BLOOMS.removeFirst(); }
        for (Bloom b : BLOOMS) { b.t += dt; if (b == last && resting) { b.stay += dt; b.t = Math.min(b.t, 1.2F); } }
        BLOOMS.removeIf(b -> b.t > 5);
    }

    private void cell(float x, float y, float size, int rgb, float a) { out.square(x - size / 2, y - size / 2, size + .06F, rgb, a); }

    // ---- The sheet behind it, and the rust the mouse leaves in it

    private void sheet() {
        float big = Math.max(44, c.r * .46F);
        for (int i = Mth.floor(-c.width / 2F / big) - 1; i * big < c.width / 2F + big; i++) for (int j = Mth.floor(-c.height / 2F / big) - 1; j * big < c.height / 2F + big; j++) {
            float x = c.cx + (i - .5F) * big, y = c.cy + (j - .5F) * big + ((i & 1) != 0 ? big / 2 : 0), k = .9F + .35F * h(i + 50, j + 80);
            box(x + .5F, y + .5F, big - 1, big - 1, mul(0x191613, k), 1);
            box(x + .5F, y + .5F, big - 1, .5F, CREAM, .035F);
            for (int q = 0; q < 4; q++) box(x + (q % 2 == 0 ? 4 : big - 5), y + (q < 2 ? 4 : big - 5), 1, 1, CREAM, .09F);
        }
        for (Bloom b : BLOOMS) {
            float grow = (.12F + .28F * (1 - (float) Math.exp(-b.stay * .7F))) * c.r, r = grow * (1 - (float) Math.exp(-(b.t + b.stay) * 2.4F)), fade = 1 - smooth(2.6F, 5, b.t);
            int m = (int) Math.ceil(r / s) + 1, gx = Math.round(b.x / s), gy = Math.round(b.y / s);
            for (int i = -m; i <= m; i++) for (int j = -m; j <= m; j++) {
                float x = (gx + i) * s, y = (gy + j) * s, e = r - (float) Math.hypot(x - b.x, y - b.y) + (noise((gx + i) * .4F + b.seed, (gy + j) * .4F) - .5F) * r * .75F;
                if (e < 0) continue;
                float q = h(gx + i, gy + j);
                cell(x, y, s, e < s * .8F ? b.t < 1.3F ? 0x3A7A64 : 0x544E47 : mix(0x462A1B, 0x7C482A, q), (e < s * .8F ? .5F : .62F) * fade);
            }
        }
    }
    private void box(float x, float y, float w, float h, int rgb, float a) { out.color(rgb); out.tri(x, y, a, x, y + h, a, x + w, y + h, a); out.tri(x, y, a, x + w, y + h, a, x + w, y, a); }

    // ---- The four things

    private void branches(int level) {
        float e = struck(), band = c.r * .03F;
        boolean falling = e < BACK;
        List<Place> places = c.places();
        for (int i = 0; i < cells.size(); i++) {
            Cell q = cells.get(i);
            if (falling && fell[i]) {
                // It sags, then all of it at once, and then it is as it was.
                float share = q.out / Math.max(c.rx, c.ry), at = .12F + .22F * (1 - share) + .3F * q.h, f = e - at, back = e - FALL - .5F * share;
                if (back > 0) { cell(q.x, q.y, s, mix(0xCDF0DE, q.fresh, smooth(0, .18F, back)), 1); continue; }
                if (q.old < 0) continue;
                float y = f < 0 ? smooth(0, at, e) : 1 + 270 * f * f, a = 1 - smooth(.35F, .8F, f);
                if (a > 0) cell(q.x + (q.h2 - .5F) * 24 * Math.max(0, f), q.y + y, s * (1 - .35F * Math.clamp(f * 2, 0, 1)), mix(q.old, 0x867E74, smooth(.1F, .6F, f)), a);
                continue;
            }
            float v = q.trunk ? FRONT[q.branch] - q.out + q.wander : -99;
            if (!falling) for (int k = 0; k < q.near.length; k++) { float r = EDGE.getOrDefault(places.get(q.near[k]).node().id(), 0F); if (r > .5F) v = Math.max(v, r - q.off[k] + q.wander); }
            fell[i] = !falling && v > band;
            if (v > band) { if (q.old >= 0) cell(q.x, q.y, s, q.old, 1); else cell(q.x, q.y, s, 0x060504, .8F); }
            else if (v > 0) cell(q.x, q.y, s, q.h2 < .22F ? 0xCDF0DE : q.h2 < .75F ? mix(0x80CEAC, 0xCDF0DE, .25F * (.5F + .5F * sin(t * 2.2F + q.h * 6 + q.out * .1F))) : 0x3A7A64, 1);
            else cell(q.x, q.y, s, mul(q.fresh, c.opened(q.branch, level) ? .62F : .36F), 1);
        }
        // Now and then a flake lets go of what is old.
        for (int i = 0; i < 26 && !cells.isEmpty() && !falling; i++) {
            float life = 2.6F, clock = t + i * .37F, f = clock % life;
            int q = Math.floorMod((int) (hash(i * 7.3F + Mth.floor(clock / life) * 1.9F) * 99991), cells.size());
            if (!fell[q] || cells.get(q).old < 0) continue;
            Cell from = cells.get(q);
            cell(from.x + 2 * f * (from.h2 - .5F) + 2 * sin(f * 5 + i), from.y + 5 * f + 9 * f * f, s * .7F, mix(from.old, 0x867E74, f), 1 - smooth(1.4F, 2.6F, f));
        }
    }

    // ---- The plate in the middle

    private void middle(int level) {
        float e = struck(), hit = e < .35F ? 1 - e / .35F : 0, green = .1F + .62F * (Math.min(30, level) - 1) / 29F;
        out.disc(c.cx, c.cy + 1, c.r * .13F, 0x060403, .6F);
        for (Spot p : plate) {
            float k = p.n * .7F + p.d * .45F - (1 - green) + .06F * sin(t * .7F + p.n * 9);
            int rgb = k > .06F ? mix(0x4A8A72, 0x70B094, p.h) : k > 0 ? 0xCDF0DE : p.d > .9F ? 0x7A422A : mix(0xC4704A, 0xA05638, p.h);
            cell(p.x, p.y, s, mix(rgb, CREAM, .5F * hit), 1);
        }
        float tall = c.r * .17F * (1 - .12F * hit);
        hand(c.cx + tall / 26, c.cy + tall / 26, tall, 0x462F26, 1);
        hand(c.cx, c.cy, tall, 0xCEC6BA, 1);
    }
    /** A handprint in squares, {@code tall} high. */
    private void hand(float x, float y, float tall, int rgb, float a) {
        float q = tall / HAND.length, x0 = x - q * 5.2F, y0 = y - tall / 2;
        for (int j = 0; j < HAND.length; j++) for (int i = 0; i < HAND[j].length(); i++) if (HAND[j].charAt(i) == '#') out.square(x0 + i * q, y0 + j * q, q + .05F, rgb, a);
    }

    // ---- Rivets

    /** A pair of evolutions is two rivets on one hinge: a build has one of them. */
    private void hinge(Place p, Function<SkillCatalog.Node, State> state) {
        if (!p.node().evolution()) return;
        for (Place o : c.places()) {
            if (!o.node().id().equals(p.node().rival()) || o.index() <= p.index()) continue;
            boolean live = state.apply(p.node()) != State.LOCKED || state.apply(o.node()) != State.LOCKED;
            float dx = o.x() - p.x(), dy = o.y() - p.y(), l = (float) Math.hypot(dx, dy), nx = -dy / l, ny = dx / l, h = c.unit() * .42F;
            strip(p, o, nx, ny, h + .8F, 0x060403, .6F);
            strip(p, o, nx, ny, h, live ? 0x8D7862 : 0x4B4239, 1);
        }
    }
    private void strip(Place p, Place o, float nx, float ny, float h, int rgb, float a) {
        out.color(rgb);
        out.tri(p.x() + nx * h, p.y() + ny * h, a, p.x() - nx * h, p.y() - ny * h, a, o.x() - nx * h, o.y() - ny * h, a);
        out.tri(p.x() + nx * h, p.y() + ny * h, a, o.x() - nx * h, o.y() - ny * h, a, o.x() + nx * h, o.y() + ny * h, a);
    }
    private void poly(float x, float y, float r, int n, float turn, int rgb, float a) {
        out.color(rgb);
        for (int i = 0; i < n; i++) { float a0 = turn + i * TAU / n, a1 = turn + (i + 1) * TAU / n; out.tri(x, y, a, x + (float) Math.cos(a0) * r, y + sin(a0) * r, a, x + (float) Math.cos(a1) * r, y + sin(a1) * r, a); }
    }
    private void cog(float x, float y, float r, float turn, int rgb) {
        out.color(rgb);
        for (int i = 0; i < 36; i++) {
            float a0 = turn + i * TAU / 36, a1 = turn + (i + 1) * TAU / 36, k = i % 4 < 2 ? r : r * .78F;
            out.tri(x, y, 1, x + (float) Math.cos(a0) * k, y + sin(a0) * k, 1, x + (float) Math.cos(a1) * k, y + sin(a1) * k, 1);
        }
    }

    private void rivet(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED, ready = is == State.READY;
        float since = 9;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) since = Math.min(since, now - r.at());
        float z = c.unit() * size(n) * (n.signature() ? .95F : n.capstone() ? .95F : .82F), press = since < .3F ? 1 - .18F * sin(since / .3F * (float) Math.PI) : 1, r = z * press, pulse = .5F + .5F * sin(t * 3 + p.radius() * 15);
        int body = has ? 0xCE8652 : ready ? 0xCEC8BE : is == State.WAITING ? 0x7C756C : 0x5C564F, dark = mul(body, .5F), light = has ? CREAM : mul(body, 1.18F);
        boolean bolt = n.active() && !n.signature();
        if (picked) out.disc(p.x(), p.y(), z * 2.15F, ready ? 0x80CEAC : 0xBCB4A8, .32F);
        out.disc(p.x(), p.y() + .7F, r * (bolt ? 1.8F : 1.5F), 0x080604, .72F);
        if (ready) {
            // Green, and creeping round it: it can be touched.
            float at = r * (bolt ? 2 : 1.75F);
            out.color(0xCDF0DE);
            for (int i = 0; i < 9; i++) {
                float a0 = t * .15F + i * TAU / 9, a1 = a0 + TAU / 14, w = Math.max(.6F, z * .22F), k = .55F + .45F * pulse, c0 = (float) Math.cos(a0), s0 = sin(a0), c1 = (float) Math.cos(a1), s1 = sin(a1);
                out.tri(p.x() + c0 * at, p.y() + s0 * at, k, p.x() + c0 * (at + w), p.y() + s0 * (at + w), k, p.x() + c1 * (at + w), p.y() + s1 * (at + w), k);
                out.tri(p.x() + c0 * at, p.y() + s0 * at, k, p.x() + c1 * (at + w), p.y() + s1 * (at + w), k, p.x() + c1 * at, p.y() + s1 * at, k);
            }
        }
        if (bolt) poly(p.x(), p.y(), r * 1.65F, 6, .2F, dark, 1);
        if (n.signature()) {
            out.disc(p.x(), p.y(), r * 1.35F, dark, 1); out.disc(p.x(), p.y(), r * 1.2F, mul(body, has ? .72F : .62F), 1);
            hand(p.x(), p.y(), r * 1.85F, has ? CREAM : ready ? 0xCDF0DE : mul(body, 1.35F), 1);
        } else if (n.capstone()) {
            float turn = is == State.LOCKED || is == State.WAITING ? 0 : t * (has ? .05F : .3F);
            cog(p.x(), p.y(), r * 1.55F, turn, dark); cog(p.x(), p.y(), r * 1.38F, turn, mul(body, .86F));
            out.disc(p.x(), p.y(), r * .62F, dark, 1); out.disc(p.x(), p.y(), r * .42F, light, 1);
        } else {
            out.disc(p.x(), p.y(), r, dark, 1); out.disc(p.x(), p.y(), r * .86F, body, 1);
            out.disc(p.x() - r * .24F, p.y() - r * .26F, r * .34F, light, has ? 1 : .85F);
        }
        // The touch itself: a print stays on it for a moment.
        if (since < 1.4F) hand(p.x(), p.y(), c.r * .13F, 0xCDF0DE, 1 - smooth(.6F, 1.4F, since));
    }
}
