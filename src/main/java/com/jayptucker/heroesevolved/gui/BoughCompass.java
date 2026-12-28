package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.ring;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;
import static com.jayptucker.heroesevolved.gui.CompassTree.wrap;

/**
 * Overgrowth's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/overgrowth-tree.html}): a real
 * tree seen from above. A trunk stands in the middle with a ring for every five Levels, and four boughs grow out of it only
 * as far as has been learned, each its own way: thorns, curling vine, blossom, old wood. A node is a bud; learned, it
 * opens and petals come off it. Leaves turn toward the sun, which is where the mouse is. Green is growing, bark is holding
 * and pink is ready, here as everywhere else in the power.
 */
final class BoughCompass {
    private static final int LEAF_L = 0x92BC54, LEAF = 0x3A8A44, LEAF_D = 0x1A502E, BARK_L = 0xBA9264, BARK = 0x744E34, BARK_D = 0x3E291D,
            PINK_L = 0xFFCED5, PINK = 0xF97F98, PINK_D = 0xB03350, CREAM = 0xFFF6E0;
    private static final int THORN = 0, VINE = 1, BLOSSOM = 2, OLD = 3;
    /** By branch: how thick its wood is, and how far it wanders from side to side. */
    private static final float[] WOOD = {.95F, .72F, 1.05F, 1.55F}, SWAY = {.014F, .034F, .014F, .01F}, SEED = {2.9F, 4.1F, 5.7F, 1.3F};
    private static final int[] SPRIGS = {22, 18, 20, 24};

    // What moves, kept between frames: how open each blossom is, how far each bough has grown, and the petals in the air.
    private static final Map<String, Float> OPEN = new HashMap<>();
    private static final float[] GROWN = new float[4];
    private static final class Petal { float x, y, vx, vy, turn, spin, size, born, life; int col; }
    private static final List<Petal> PETALS = new ArrayList<>();
    private static float before, clock;

    private final CompassTree c;
    private Light pen;
    private final float t, now, dt, r, sunX, sunY;

    private BoughCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now; r = c.r;
        pen = new Light(pose);
        dt = Math.clamp(now - before, 0, .05F);
        if (now < before) PETALS.clear();
        before = now;
        clock += dt * (VisualComfort.reduceFlashing() ? .4F : 1);
        t = clock;
        sunX = c.cx + (float) Math.cos(CompassTree.pointer) * c.rx * .72F;
        sunY = c.cy + sin(CompassTree.pointer) * c.ry * .72F;
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now) {
        Matrix4f pose = g.pose().last().pose();
        // One of these a frame: a second would find no time gone by since the first, and nothing on the page would ever grow.
        BoughCompass d = new BoughCompass(c, pose, now);
        d.ground();
        d.pen.finish(false);
        Light warm = new Light(pose);
        warm.blob(d.sunX, d.sunY, c.rx * .6F, c.ry * .8F, 0x8A8240, .2F);
        warm.finish(true);

        d.pen = new Light(pose);
        for (int i = 0; i < 4; i++) d.bough(i, state, learned, level);
        d.trunk(level);
        for (Place p : c.places()) d.node(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        d.petals();
        d.pen.finish(false);
        Light glint = new Light(pose);
        for (CompassTree.Ripple one : CompassTree.RIPPLES) d.sap(glint, one);
        glint.finish(true);
    }

    // ---- Small sums

    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k), g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k), l = Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return r << 16 | g << 8 | l;
    }
    private static float smooth(float a, float b, float x) { float k = Math.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    private static float cos(float a) { return (float) Math.cos(a); }
    /** How strongly the sun falls on a point. */
    private float sun(float x, float y) { float dx = (x - sunX) / c.rx, dy = (y - sunY) / c.ry; return (float) Math.exp(-(dx * dx + dy * dy) / .45F); }

    /** A place out along a bough: {@code rho} of the way out, {@code off} pixels to its side. */
    private float x(int b, float rho, float off) { float a = CompassTree.BEARING[b]; return c.cx + cos(a) * rho * c.rx - sin(a) * (off + swing(b, rho)); }
    private float y(int b, float rho, float off) { float a = CompassTree.BEARING[b]; return c.cy + sin(a) * rho * c.ry + cos(a) * (off + swing(b, rho)); }
    /** It wanders between the rings and never at one, so a single bud sits on the wood. */
    private float swing(int b, float rho) { return r * SWAY[b] * 1.6F * sin((float) Math.PI * (rho - ring(0)) / (ring(1) - ring(0))) * Math.clamp((rho - .1F) / .08F, 0, 1); }
    private float girth(int b, float rho) { return r * .024F * WOOD[b] * (.3F + .7F * Math.clamp((GROWN[b] - rho) / .55F, 0, 1)) * (1.25F - .5F * rho) + .35F; }

    private void tri(int col, float a, float x1, float y1, float x2, float y2, float x3, float y3) { pen.color(col); pen.tri(x1, y1, a, x2, y2, a, x3, y3, a); }
    private void line(float x0, float y0, float x1, float y1, float w0, float w1, int col, float a) {
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(1e-3F, (float) Math.hypot(dx, dy)), nx = -dy / l, ny = dx / l;
        pen.color(col);
        pen.tri(x0 + nx * w0, y0 + ny * w0, a, x0 - nx * w0, y0 - ny * w0, a, x1 - nx * w1, y1 - ny * w1, a);
        pen.tri(x0 + nx * w0, y0 + ny * w0, a, x1 - nx * w1, y1 - ny * w1, a, x1 + nx * w1, y1 + ny * w1, a);
    }

    // ---- Leaves and flowers

    /** A leaf, {@code k} unfolded, one half darker than the other; it turns some of the way to the sun. */
    private void leaf(float x, float y, float angle, float len, float k, int col, float turns) {
        if (k <= .03F) return;
        float a = angle + wrap((float) Math.atan2(sunY - y, sunX - x) - angle) * turns, l = len * k, w = l * .3F, dx = cos(a), dy = sin(a);
        int lit = mix(col, LEAF_L, .55F * sun(x, y)), dark = mix(lit, 0x08180C, .28F);
        float mx = x + dx * l * .45F, my = y + dy * l * .45F, tx = x + dx * l, ty = y + dy * l;
        tri(0x000000, .28F, x + .6F, y + 1, mx - dy * w + .6F, my + dx * w + 1, tx + .6F, ty + 1);
        tri(lit, 1, x, y, mx + dy * w, my - dx * w, tx, ty);
        tri(dark, 1, x, y, mx - dy * w, my + dx * w, tx, ty);
    }
    /** A five-petalled blossom, from a bud (0) to open (1). */
    private void flower(float x, float y, float size, float open, float turn, int col, float a) {
        if (open <= .03F) return;
        float q = size * (.35F + .65F * open), w = q * .5F * (.5F + .5F * open), lit = sun(x, y);
        int main = mix(col, PINK_L, .1F + .35F * lit), pale = mix(col, PINK_L, .75F);
        for (int i = 0; i < 5; i++) {
            float g = turn + i * TAU / 5, dx = cos(g), dy = sin(g);
            float ax = x + dx * q * .55F + dy * w, ay = y + dy * q * .55F - dx * w, bx = x + dx * q * .55F - dy * w, by = y + dy * q * .55F + dx * w;
            float ex = x + dx * q * .95F + dy * w * .55F, ey = y + dy * q * .95F - dx * w * .55F, fx = x + dx * q * .95F - dy * w * .55F, fy = y + dy * q * .95F + dx * w * .55F;
            tri(main, a, x, y, ax, ay, bx, by);
            tri(main, a, ax, ay, bx, by, fx, fy); tri(main, a, ax, ay, fx, fy, ex, ey);
            // The rim is paler, and each petal overlaps the next a little.
            tri(pale, a * .8F, x + dx * q * .62F, y + dy * q * .62F, ex, ey, fx, fy);
            tri(mix(col, PINK_D, .35F), a * .7F, x, y, x + dx * q * .5F + dy * w * .2F, y + dy * q * .5F - dx * w * .2F, x + dx * q * .5F - dy * w * .2F, y + dy * q * .5F + dx * w * .2F);
        }
        pen.disc(x, y, q * .2F, PINK_D, a);
        for (int i = 0; i < 5; i++) { float g = turn + (i + .5F) * TAU / 5; pen.square(x + cos(g) * q * .3F - q * .05F, y + sin(g) * q * .3F - q * .05F, q * .1F, CREAM, a); }
    }
    private void curl(float x, float y, float angle, float step, float turn, float k, int col) {
        if (k <= .05F) return;
        int m = 20;
        float h = angle, w = Math.max(.4F, r * .0045F);
        for (int i = 0; i < m * k; i++) { h += turn * (.06F + .03F * i); float s = step * (1 - i / (m + 4F)), nx = x + cos(h) * s, ny = y + sin(h) * s; line(x, y, nx, ny, w, w, col, 1); x = nx; y = ny; }
    }
    private void shed(float x, float y, int n) {
        for (int i = 0; i < n && PETALS.size() < 260; i++) {
            Petal p = new Petal();
            float a = (float) (Math.random() * TAU), v = r * (.1F + .3F * (float) Math.random());
            p.x = x; p.y = y; p.vx = cos(a) * v; p.vy = sin(a) * v; p.turn = a; p.spin = (float) (Math.random() - .5) * 5; p.size = r * (.012F + .01F * (float) Math.random());
            p.born = now; p.life = 2.4F + 2.4F * (float) Math.random(); p.col = Math.random() < .6 ? PINK_L : PINK;
            PETALS.add(p);
        }
    }
    private void petals() {
        PETALS.removeIf(p -> now - p.born > p.life);
        for (Petal p : PETALS) {
            float f = (float) Math.exp(-dt * 1.7F), a = 1 - smooth(p.life * .7F, p.life, now - p.born), dx = cos(p.turn), dy = sin(p.turn), s = p.size;
            p.vx *= f; p.vy *= f; p.x += (p.vx + 3 * sin(now * 1.3F + p.born * 9)) * dt; p.y += (p.vy + 3 * cos(now * 1.1F + p.born * 7)) * dt; p.turn += p.spin * dt;
            tri(p.col, a, p.x - dx * s * 1.4F, p.y - dy * s * 1.4F, p.x + dy * s * .8F, p.y - dx * s * .8F, p.x + dx * s * 1.4F, p.y + dy * s * 1.4F);
            tri(mix(p.col, PINK, .3F), a, p.x - dx * s * 1.4F, p.y - dy * s * 1.4F, p.x - dy * s * .8F, p.y + dx * s * .8F, p.x + dx * s * 1.4F, p.y + dy * s * 1.4F);
        }
    }

    // ---- The ground, the trunk, the boughs

    private void ground() {
        int n = Math.min(1100, c.width * c.height / 80);
        for (int i = 0; i < n; i++) {
            float x = c.left + hash(i * 1.7F) * c.width, y = c.top + hash(i * 3.3F + 1) * c.height, a = hash(i * 5.1F) * TAU, l = r * (.03F + .05F * hash(i * 7.7F)), k = hash(i * 9.1F);
            float dx = (x - c.cx) / c.rx, dy = (y - c.cy) / c.ry, mid = (float) Math.exp(-(dx * dx + dy * dy) * 1.4F);
            line(x, y, x + cos(a) * l, y + sin(a) * l, .4F, .1F, k < .12F ? BARK : mix(LEAF_D, LEAF, k * .6F), (.14F + .3F * k) * (.35F + .65F * mid) + .22F * sun(x, y) * k);
        }
    }

    private void bough(int b, Function<SkillCatalog.Node, State> state, Set<String> learned, int level) {
        float out = c.reach(b, learned), want = !c.opened(b, level) ? 0 : out > 0 ? out + .05F : ring(0) - .035F, a = CompassTree.BEARING[b];
        GROWN[b] += (want - GROWN[b]) * Math.min(1, dt * 3.2F);
        float g = GROWN[b], full = ring(5) + .03F;
        // Not grown yet: a faint line in the earth, where it could go.
        for (float rho = Math.max(.16F, g + .02F); rho < full; rho += .028F) pen.square(x(b, rho, 0) - .5F, y(b, rho, 0) - .5F, 1, want <= 0 ? BARK_D : BARK, .55F);
        if (g < .09F) return;

        // Twigs, to the buds that stand beside the wood.
        for (Place p : c.places()) {
            if (p.node().branch() != b || p.of() < 2) continue;
            float k = smooth(p.radius() - .095F, p.radius() + .01F, g);
            if (k <= 0) continue;
            boolean got = learned.contains(p.node().id());
            float sx = x(b, p.radius() - .09F, 0), sy = y(b, p.radius() - .09F, 0), mx = x(b, p.radius() - .025F, 0), my = y(b, p.radius() - .025F, 0), qx = mx + (p.x() - mx) * .45F, qy = my + (p.y() - my) * .45F, px = sx, py = sy, w = r * (got ? .008F : .005F) * (float) Math.sqrt(WOOD[b]) + .25F;
            for (int i = 1; i <= 10 * k; i++) {
                float u = i / 10F, nx = (1 - u) * (1 - u) * sx + 2 * u * (1 - u) * qx + u * u * p.x(), ny = (1 - u) * (1 - u) * sy + 2 * u * (1 - u) * qy + u * u * p.y();
                line(px, py, nx, ny, w, w, BARK_D, 1); line(px, py - .15F * w, nx, ny - .15F * w, w * .5F, w * .5F, got ? BARK_L : mix(BARK, LEAF, .4F), 1);
                if (got && i % 3 == 2) leaf(nx, ny, (float) Math.atan2(ny - py, nx - px) + (i % 2 == 0 ? 1.1F : -1.1F), r * .06F, open(p), i % 2 == 0 ? LEAF : LEAF_D, .4F);
                px = nx; py = ny;
            }
        }

        // The wood: dark at its edges, lit down one side, green where it is still growing.
        float step = .02F;
        for (float rho = .045F; rho < g; rho += step) {
            float next = Math.min(g, rho + step), w0 = girth(b, rho) * (1 + .12F * sin(rho * 60 + SEED[b])), w1 = next >= g ? .2F : girth(b, next) * (1 + .12F * sin(next * 60 + SEED[b]));
            line(x(b, rho, 0) + .8F, y(b, rho, 0) + 1.4F, x(b, next, 0) + .8F, y(b, next, 0) + 1.4F, w0, w1, 0x000000, .3F);
        }
        for (float rho = .045F; rho < g; rho += step) {
            float next = Math.min(g, rho + step), w0 = girth(b, rho) * (1 + .12F * sin(rho * 60 + SEED[b])), w1 = next >= g ? .2F : girth(b, next) * (1 + .12F * sin(next * 60 + SEED[b])), green = smooth(g - .17F, g, rho);
            line(x(b, rho, 0), y(b, rho, 0), x(b, next, 0), y(b, next, 0), w0, w1, mix(BARK_D, LEAF, green), 1);
            line(x(b, rho, w0 * .18F), y(b, rho, w0 * .18F), x(b, next, w1 * .18F), y(b, next, w1 * .18F), w0 * .5F, w1 * .5F, mix(mix(BARK, BARK_L, .15F), LEAF_L, green), 1);
        }
        for (float rho = .13F; rho < g - .06F; rho += .03F) {
            int i = Math.round(rho * 100);
            float w = girth(b, rho);
            line(x(b, rho, -w * .5F), y(b, rho, -w * .5F), x(b, rho + .02F, w * (hash(i + SEED[b]) - .3F) * .7F), y(b, rho + .02F, w * (hash(i + SEED[b]) - .3F) * .7F), .3F, .2F, BARK_D, .8F);
        }

        // Each grows its own way.
        int n = SPRIGS[b];
        for (int i = 0; i < n; i++) {
            float rho = .17F + (full - .17F) * (i + .5F) / n, k = smooth(rho, rho + .09F, g);
            if (k <= 0) continue;
            float sd = i % 2 == 0 ? -1 : 1, w = girth(b, rho), x = x(b, rho, sd * w * .8F), y = y(b, rho, sd * w * .8F), way = a + sd * (.95F + .4F * hash(i * 3.1F + SEED[b])) + .05F * sin(t * 1.1F + i);
            boolean near = c.places().stream().anyMatch(p -> Math.hypot(p.x() - x, p.y() - y) < r * .07F);
            switch (b) {
                case THORN -> {
                    tri(BARK_L, 1, x(b, rho - .01F, sd * w * .6F), y(b, rho - .01F, sd * w * .6F), x(b, rho + .014F, sd * (w + r * .038F * k)), y(b, rho + .014F, sd * (w + r * .038F * k)), x(b, rho + .014F, sd * w * .6F), y(b, rho + .014F, sd * w * .6F));
                    if (i % 3 == 0) leaf(x, y, way, r * .068F, k, i % 2 == 0 ? LEAF_D : LEAF, .45F);
                }
                case VINE -> { if (i % 4 == 1) curl(x, y, way, r * .016F, -sd, k, mix(LEAF, LEAF_L, .45F)); else leaf(x, y, way, r * .08F, k, i % 3 == 0 ? LEAF_D : LEAF, .45F); }
                case BLOSSOM -> {
                    leaf(x, y, way, r * .066F, k, i % 3 == 0 ? LEAF_D : LEAF, .45F);
                    if (i % 3 == 0 && !near) { float ex = x + cos(way) * r * .07F, ey = y + sin(way) * r * .07F; line(x, y, ex, ey, .4F, .3F, BARK, k); flower(ex, ey, r * .026F, k, i, PINK, 1); }
                }
                default -> leaf(x, y, way, r * (.082F + .025F * hash(i)), k, i % 3 == 0 ? LEAF_D : LEAF, .45F);
            }
        }
        float tx = x(b, g, 0), ty = y(b, g, 0);
        curl(tx, ty, a, r * .014F, b == VINE || b == OLD ? 1 : -1, 1, LEAF_L);
        // Now and then something of what has opened lets a petal go.
        if (Math.random() < dt * .25F) for (Place p : c.places()) if (p.node().branch() == b && open(p) > .95F && Math.random() < .3) { shed(p.x(), p.y(), 1); break; }
    }

    /** The middle, cut across: roots, bark, and a ring for every five Levels. */
    private void trunk(int level) {
        float girth = r * (.07F + .045F * Math.min(30, level) / 30F);
        for (int i = 0; i < 8; i++) {
            float a = (i + .5F) * TAU / 8, px = c.cx, py = c.cy, far = girth + r * .09F * (.5F + .5F * level / 30F);
            for (int j = 1; j <= 7; j++) { float d = girth * .7F + (far - girth * .7F) * j / 7F, g = a + .18F * sin(j * .8F + i * 2), nx = c.cx + cos(g) * d, ny = c.cy + sin(g) * d; line(px, py, nx, ny, girth * .2F * (1 - (j - 1) / 7.5F), girth * .2F * (1 - j / 7.5F), mix(BARK_D, BARK, .35F), 1); px = nx; py = ny; }
        }
        round(girth * 1.18F, 0x000000, .4F, 1, 2); round(girth * 1.16F, BARK_D, 1, 0, 0);
        for (int i = 0; i < 26; i++) {
            float a = i * TAU / 26, d = girth * 1.07F * wobble(a), dx = cos(a), dy = sin(a);
            line(c.cx + dx * d * .96F, c.cy + dy * d * .96F, c.cx + dx * d * 1.09F, c.cy + dy * d * 1.09F, girth * .085F, girth * .07F, mix(BARK_D, BARK, .4F + .6F * hash(i)), 1);
        }
        round(girth, mix(BARK_L, BARK, .25F), 1, 0, 0); round(girth * .66F, BARK_L, 1, 0, 0); round(girth * .3F, mix(BARK_L, CREAM, .35F), 1, 0, 0);
        int rings = Math.max(1, level / 5);
        for (int i = 1; i <= rings; i++) {
            float q = girth * i / (rings + .6F), w = i % 2 == 0 ? .45F : .25F;
            for (int j = 0; j < 30; j++) { float a = j * TAU / 30, b = (j + 1) * TAU / 30; line(c.cx + cos(a) * q * wobble(a), c.cy + sin(a) * q * wobble(a), c.cx + cos(b) * q * wobble(b), c.cy + sin(b) * q * wobble(b), w, w, i % 2 == 0 ? BARK_D : BARK, i % 2 == 0 ? .9F : .7F); }
        }
        // At Level 30 it wears a wreath.
        if (level >= 30) for (int i = 0; i < 16; i++) { float a = i * TAU / 16, x = c.cx + cos(a) * girth * 1.22F, y = c.cy + sin(a) * girth * 1.22F; leaf(x, y, a + (i % 2 == 0 ? .7F : -.7F), r * .055F, 1, i % 2 == 0 ? LEAF_D : LEAF, .25F); if (i % 4 == 1) flower(x, y, r * .024F, 1, i, PINK, 1); }
    }
    private static float wobble(float a) { return 1 + .035F * sin(a * 3 + 1) + .022F * sin(a * 5 + 2.2F) + .012F * sin(a * 11); }
    private void round(float q, int col, float alpha, float ox, float oy) {
        for (int i = 0; i < 30; i++) { float a = i * TAU / 30, b = (i + 1) * TAU / 30; tri(col, alpha, c.cx + ox, c.cy + oy, c.cx + ox + cos(a) * q * wobble(a), c.cy + oy + sin(a) * q * wobble(a), c.cx + ox + cos(b) * q * wobble(b), c.cy + oy + sin(b) * q * wobble(b)); }
    }

    // ---- A node is a bud, and then a blossom

    private float open(Place p) { return OPEN.getOrDefault(p.node().id(), 0F); }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED, can = is == State.READY;
        float o = open(p), was = o;
        o = Math.clamp(o + (has ? dt * 1.6F : -dt * 3), 0, 1);
        OPEN.put(n.id(), o);
        if (has && was < .3F && o >= .3F) shed(p.x(), p.y(), 8);
        float e = smooth(0, 1, o), s = c.unit() * size(n) * .95F, beat = .5F + .5F * sin(t * 2.6F + p.radius() * 9), a = (float) Math.atan2(p.y() - c.cy, p.x() - c.cx), turn = a + .12F * sin(t * .5F + p.radius() * 7), x = p.x(), y = p.y();
        if (picked) pen.hoop(x, y, s * 1.75F, s * 1.75F, .09F, CREAM, .95F);
        pen.disc(x + .7F, y + 1.2F, s * (.6F + .5F * e), 0x000000, .35F);
        float shows = Math.max(e, can ? .55F : .2F);
        // What kind it is shows before it opens: a collar of thorns, a second whorl, a wreath.
        if (n.active() && !n.signature()) for (int i = 0; i < 10; i++) {
            float g = i * TAU / 10 + a, r0 = s * (.65F + .3F * e), r1 = s * (1.15F + .42F * e);
            tri(mix(BARK_D, BARK_L, has ? 1 : shows), 1, x + cos(g - .15F) * r0, y + sin(g - .15F) * r0, x + cos(g) * r1, y + sin(g) * r1, x + cos(g + .15F) * r0, y + sin(g + .15F) * r0);
        }
        if (n.capstone()) {
            pen.hoop(x, y, s * 1.3F, s * 1.3F, .1F, has ? BARK : BARK_D, 1);
            for (int i = 0; i < 11; i++) { float g = i * TAU / 11; leaf(x + cos(g) * s * 1.3F, y + sin(g) * s * 1.3F, g + 1.2F, s * .75F, .55F + .45F * shows, has ? i % 2 == 0 ? LEAF_L : LEAF : can ? LEAF : mix(LEAF_D, BARK_D, .45F), .1F); }
        }
        if (n.evolution()) for (int i = -1; i <= 1; i += 2) leaf(x, y, a + i * 1.9F, s * 1.7F, .5F + .5F * shows, has || can ? LEAF : mix(LEAF_D, BARK_D, .4F), .15F);
        if (e < .98F) {
            // Shut: scales folded over each other, green and swelling when it can be learned.
            float q = s * (can ? .78F + .12F * beat : .62F);
            int col = has || can ? mix(LEAF, LEAF_L, .35F + .4F * beat) : is == State.LOCKED ? mix(BARK_D, BARK, .75F) : mix(LEAF_D, BARK, .45F);
            float bx = x - cos(a) * q * .55F, by = y - sin(a) * q * .55F;
            for (int i = 0; i < 3; i++) {
                float g = a + (i == 0 ? -.6F : i == 1 ? .6F : 0), l = q * (i == 2 ? 1.7F : 1.5F), w = q * .52F, dx = cos(g), dy = sin(g), mx = bx + dx * l * .42F, my = by + dy * l * .42F;
                int one = i == 2 ? col : mix(col, 0x060E06, .25F);
                tri(one, 1 - .8F * e, bx, by, mx + dy * w, my - dx * w, bx + dx * l, by + dy * l);
                tri(mix(one, 0x060E06, .22F), 1 - .8F * e, bx, by, mx - dy * w, my + dx * w, bx + dx * l, by + dy * l);
            }
            if (can || has) pen.disc(bx + cos(a) * q * 1.45F, by + sin(a) * q * 1.45F, q * .24F, PINK, .75F + .25F * beat);
        }
        if (e > .03F) {
            if (n.signature()) { flower(x, y, s * 1.4F, e, turn + TAU / 10, mix(PINK, PINK_D, .4F), 1); flower(x, y, s * .98F, e, turn, PINK, 1); }
            else flower(x, y, s * 1.25F, e, turn, PINK, 1);
        }
    }

    /** Sap: a bright bead that runs out along the wood to what was just learned. */
    private void sap(Light light, CompassTree.Ripple one) {
        for (Place p : c.places()) {
            float e = (now - one.at()) / .8F;
            if (!p.node().id().equals(one.node()) || e < 0 || e > 1) continue;
            int b = p.node().branch();
            float rho = Math.min(GROWN[b], .1F + (p.radius() - .1F) * e * (2 - e));
            for (int j = 0; j < 7; j++) { float q = Math.max(.1F, rho - j * .018F); light.blob(x(b, q, 0), y(b, q, 0), r * .05F * (1 - j / 9F), r * .05F * (1 - j / 9F), LEAF_L, .6F * (1 - j / 7F)); }
            light.blob(x(b, rho, 0), y(b, rho, 0), r * .03F, r * .03F, CREAM, .9F);
        }
    }
}
