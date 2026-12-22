package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.ring;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;

/**
 * Heavyweight's art on the {@link CompassTree} (its sketch is {@code tools/effect-sketches/heavyweight-tree.html}): a floor of
 * stone tiles that sinks under whatever is on it, with bruise showing in the cracks. A branch is a road of slate slabs, laid as
 * far as it is learned and only chalked out beyond; a skill is an iron weight that drops into place when it is learned; and in
 * the middle someone stands holding up as many slabs as you have places for. The whole floor tips toward the branch with the
 * most in it. Everything here is stone and chalk, so it is laid over, never added as light.
 */
final class SlateCompass {
    private static final int CHALK = 0xECE6D8, CHALK_D = 0xA8A296, SLATE = 0x585D67, SLATE_L = 0x80858E, SLATE_D = 0x26292F, BRUISE = 0x5C1254, IRON = 0x34363C;
    private static final int HANDS = 0, LEGS = 1, SHOULDERS = 2, ATLAS = 3;
    /** How long a learned weight takes to fall, and how long the one in the middle takes to put it all down. */
    private static final float FALL = .34F, SLAM = .62F;

    private static float before, tipX, tipY, tipVx, tipVy, mouseK, mouseX, mouseY, slam = -10;
    private static String slammed = "";

    private final CompassTree c;
    private final float now, t, r;
    private final Light l;
    private final Map<String, Float> ages = new HashMap<>();
    /** What presses the floor: where, how wide, how hard. */
    private final java.util.ArrayList<float[]> sinks = new java.util.ArrayList<>();

    private SlateCompass(CompassTree c, Light l, float now) {
        this.c = c; this.l = l; this.now = now; r = c.r;
        t = VisualComfort.reduceFlashing() ? now * .3F : now;
        for (CompassTree.Ripple one : CompassTree.RIPPLES) ages.put(one.node(), now - one.at());
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mx, float my) {
        SlateCompass s = new SlateCompass(c, new Light(g.pose().last().pose()), now);
        s.move(learned, mx, my);
        s.press(learned, level);
        s.floor();
        for (int b = 0; b < 4; b++) s.branch(b, learned, level);
        s.l.blob(c.cx, c.cy, r(c) * .21F, r(c) * .21F, 0x060709, .8F);
        for (Place p : c.places()) if (p.node().evolution()) s.bar(p, state);
        for (Place p : c.places()) s.node(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        s.dust();
        s.middle(level);
        s.l.finish(false);
    }
    private static float r(CompassTree c) { return c.r; }

    private float age(String node) { return ages.getOrDefault(node, 9F); }
    private boolean landed(Place p, Set<String> learned) { return learned.contains(p.node().id()) && age(p.node().id()) >= FALL; }
    private static float weighs(SkillCatalog.Node n) { return n.capstone() ? 2.4F : n.signature() ? 2 : n.active() || n.evolution() ? 1.2F : 1; }

    /** The floor swings toward what's on it and settles; the mouse leans on it a little. A great weight learned makes the one in the middle put it all down. */
    private void move(Set<String> learned, float mx, float my) {
        float dt = Math.clamp(now - before, 0, .05F), tx = 0, ty = 0;
        if (now < before) { slam = -10; slammed = ""; }
        before = now;
        for (Place p : c.places()) if (landed(p, learned)) { tx += (p.x() - c.cx) / c.rx * weighs(p.node()); ty += (p.y() - c.cy) / c.ry * weighs(p.node()); }
        boolean in = mx >= c.left && mx < c.left + c.width && my >= c.top && my < c.top + c.height;
        mouseK += ((in ? 1 : 0) - mouseK) * Math.min(1, dt * 6);
        if (in) { mouseX += (mx - mouseX) * Math.min(1, dt * 14); mouseY += (my - mouseY) * Math.min(1, dt * 14); tx += (mx - c.cx) / c.rx * .8F; ty += (my - c.cy) / c.ry * .8F; }
        tx = Math.clamp(tx * .12F, -1, 1); ty = Math.clamp(ty * .12F, -1, 1);
        tipVx += ((tx - tipX) * 30 - tipVx * 5) * dt; tipVy += ((ty - tipY) * 30 - tipVy * 5) * dt;
        tipX += tipVx * dt; tipY += tipVy * dt;
        for (Place p : c.places()) if ((p.node().capstone() || p.node().signature()) && age(p.node().id()) < .2F && !slammed.equals(p.node().id())) { slam = now; slammed = p.node().id(); }
        if (!slammed.isEmpty() && now - slam > 3) slammed = "";
    }
    /** The one wave the slam sends out along the floor. */
    private float wave(float d) {
        float e = now - slam - SLAM;
        if (e < 0 || e > 1.3F) return 0;
        float q = (d - e * r * 1.6F) / (r * .13F);
        return (float) Math.exp(-q * q) * (1 - e / 1.3F);
    }
    private void press(Set<String> learned, int level) {
        if (mouseK > .01F) sinks.add(new float[] {mouseX, mouseY, r * .3F, .75F * mouseK});
        for (Place p : c.places()) if (landed(p, learned)) {
            float e = age(p.node().id()) - FALL, w = weighs(p.node()), bounce = e < .5F ? 1 + .9F * (float) Math.exp(-e * 9) * (float) Math.cos(e * 20) : 1;
            sinks.add(new float[] {p.x(), p.y(), r * (.085F + .02F * w), (.3F + .18F * w) * bounce});
        }
        float e = now - slam - SLAM;
        sinks.add(new float[] {c.cx, c.cy + r * .05F, r * .22F, .3F + .05F * places(level) + (e > 0 && e < 1.2F ? .8F * (1 - e / 1.2F) : 0)});
    }
    private static int places(int level) { return level >= 30 ? 8 : level >= 20 ? 6 : level >= 10 ? 4 : 2; }

    // ---- shapes

    private static int mul(int rgb, float k) { return pack(((rgb >> 16) & 255) * k, ((rgb >> 8) & 255) * k, (rgb & 255) * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        return pack(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k, ((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k, (a & 255) + ((b & 255) - (a & 255)) * k);
    }
    private static int pack(float r, float g, float b) { return Math.clamp((int) r, 0, 255) << 16 | Math.clamp((int) g, 0, 255) << 8 | Math.clamp((int) b, 0, 255); }

    /** A box {@code w} by {@code h} about (x, y), turned by {@code rot}. */
    private void box(float x, float y, float w, float h, float rot, int rgb, float a) {
        if (a <= .01F) return;
        float cos = (float) Math.cos(rot) / 2, sin = sin(rot) / 2, ax = w * cos, ay = w * sin, bx = -h * sin, by = h * cos;
        l.color(rgb);
        l.tri(x - ax - bx, y - ay - by, a, x + ax - bx, y + ay - by, a, x + ax + bx, y + ay + by, a);
        l.tri(x - ax - bx, y - ay - by, a, x + ax + bx, y + ay + by, a, x - ax + bx, y - ay + by, a);
    }
    /** One rough stroke of chalk: two dry lines side by side, broken where the stick skipped. */
    private void chalk(float x0, float y0, float x1, float y1, float w, float a, float seed) {
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        if (a <= .01F || len < .5F) return;
        float ux = (x1 - x0) / len, uy = (y1 - y0) / len, rot = (float) Math.atan2(uy, ux);
        int n = Math.max(2, Math.round(len / Math.max(2.5F, r * .035F)));
        for (int j = 0; j < 2; j++) {
            float o = (j - .5F) * w * .6F, k = a * (.55F + .45F * hash(seed + j * 3.3F));
            for (int i = 0; i < n; i++) {
                if (hash(seed * 1.7F + i * 5.1F + j * 9.7F) < .2F) continue;
                float m = len * (i + .5F) / n;
                box(x0 + ux * m - uy * o, y0 + uy * m + ux * o, len / n * .96F, w * .55F, rot, CHALK, k);
            }
        }
    }
    /** A slab lying there: dark stone with a lit face, its lower edge, and chalk rubbed along the rim. */
    private void slab(float x, float y, float w, float h, float rot, float a, float lit, float seed, float thick) {
        if (a <= .01F) return;
        box(x, y + thick * 1.8F, w, h, rot, 0x000000, .4F * a);
        box(x, y + thick, w, h, rot, mul(SLATE_D, .75F), a);
        box(x, y, w, h, rot, mix(SLATE_D, SLATE, lit), a);
        for (int i = 0; i < 4; i++) {
            float q = (hash(seed * 2.1F + i * 4) - .5F) * w * .74F, z = (hash(seed * 3.7F + i * 2) - .5F) * h * .74F, cos = (float) Math.cos(rot), sin = sin(rot);
            box(x + q * cos - z * sin, y + q * sin + z * cos, w * .2F, Math.max(.5F, h * .06F), rot, hash(seed + i) > .5F ? SLATE_L : SLATE_D, .22F * a);
        }
        float cos = (float) Math.cos(rot) / 2, sin = sin(rot) / 2, ax = w * cos, ay = w * sin, bx = -h * sin, by = h * cos, line = Math.max(.6F, r * .008F), k = a * (.18F + .62F * lit);
        chalk(x - ax - bx, y - ay - by, x + ax - bx, y + ay - by, line, k, seed);
        chalk(x + ax - bx, y + ay - by, x + ax + bx, y + ay + by, line, k, seed + 11);
        chalk(x + ax + bx, y + ay + by, x - ax + bx, y - ay + by, line, k, seed + 22);
        chalk(x - ax + bx, y - ay + by, x - ax - bx, y - ay - by, line, k, seed + 33);
    }
    /** A palm in chalk: the pad, four fingers and a thumb, pointing along {@code rot}. */
    private void palm(float x, float y, float s, float rot, float a) {
        part(x, y, rot, -.06F, 0, .72F, .8F, s, CHALK, a);
        for (int i = 0; i < 4; i++) { float f = .42F + (i == 1 || i == 2 ? .12F : 0); part(x, y, rot, .36F + f / 2, -.32F + i * .21F, f, .16F, s, CHALK, a); }
        part(x, y, rot, -.02F, -.56F, .22F, .4F, s, CHALK, a);
        part(x, y, rot, -.05F, .02F, .5F, .05F, s, 0x1E2026, a * .4F);
    }
    private void boot(float x, float y, float s, float rot, float a) {
        part(x, y, rot, -.37F, 0, .36F, .48F, s, 0x08080A, .75F * a);
        part(x, y, rot, .24F, 0, .68F, .56F, s, 0x08080A, .75F * a);
        part(x, y, rot, -.37F, -.27F, .36F, .07F, s, CHALK, .5F * a);
        part(x, y, rot, .24F, -.31F, .68F, .07F, s, CHALK, .5F * a);
    }
    private void part(float x, float y, float rot, float px, float py, float w, float h, float s, int rgb, float a) {
        float cos = (float) Math.cos(rot), sin = sin(rot);
        box(x + (px * cos - py * sin) * s, y + (px * sin + py * cos) * s, w * s, h * s, rot, rgb, a);
    }
    private void arc(float x, float y, float in, float out, float a0, float a1, int rgb, float a) {
        l.color(rgb);
        int n = 12;
        for (int i = 0; i < n; i++) {
            float q0 = a0 + (a1 - a0) * i / n, q1 = a0 + (a1 - a0) * (i + 1) / n, c0 = (float) Math.cos(q0), s0 = sin(q0), c1 = (float) Math.cos(q1), s1 = sin(q1);
            l.tri(x + c0 * in, y + s0 * in, a, x + c1 * in, y + s1 * in, a, x + c1 * out, y + s1 * out, a);
            l.tri(x + c0 * in, y + s0 * in, a, x + c1 * out, y + s1 * out, a, x + c0 * out, y + s0 * out, a);
        }
    }

    // ---- the floor

    private void floor() {
        float s = Math.max(8, r * .094F);
        int nx = (int) Math.ceil((c.width / 2F + s) / s), ny = (int) Math.ceil((c.height / 2F + s) / s);
        for (int j = -ny; j <= ny; j++) for (int i = -nx; i <= nx; i++) {
            float x = c.cx + i * s, y = c.cy + j * s, d = 0, gx = 0, gy = 0;
            for (float[] k : sinks) {
                float dx = x - k[0], dy = y - k[1], q = (dx * dx + dy * dy) / (k[2] * k[2]);
                if (q > 5) continue;
                float v = k[3] * (float) Math.exp(-q * 1.5F);
                d += v; gx -= dx / k[2] * v; gy -= dy / k[2] * v;
            }
            float ex = (x - c.cx) / c.rx, ey = (y - c.cy) / c.ry, up = wave((float) Math.hypot(x - c.cx, y - c.cy)), far = Math.clamp(1.25F - (float) Math.hypot(ex, ey) / 1.6F, 0, 1), hs = hash(i * 7.3F + j * 13.7F), deep = Math.min(1.3F, d), low = ex * tipX + ey * tipY;
            float lit = .72F + .3F * hs - .42F * deep + .44F * (gx * .5F + gy * .8F) - .22F * low + .6F * up;
            float z = s * (1 - .05F * deep - .05F * low + .1F * up), gap = s * (.035F + .1F * Math.min(1, deep) + .1F * up), ox = gx * s * .1F + tipX * r * .012F, oy = gy * s * .1F - up * s * .35F + tipY * r * .012F;
            if (deep > .12F || up > .1F) box(x, y, s + .5F, s + .5F, 0, BRUISE, Math.min(1, deep * 1.3F + up));
            int stone = mul(0x363940, Math.max(.1F, lit) * (.42F + .58F * far));
            box(x + ox, y + oy, z - gap, z - gap, 0, stone, 1);
            box(x + ox, y + oy - (z - gap) / 2 + .25F, z - gap, .5F, 0, CHALK, (.06F + .1F * hs) * far + .1F * up);
        }
    }

    // ---- a branch is laid in slabs, one from each step to the next

    private void branch(int b, Set<String> learned, int level) {
        boolean open = c.opened(b, level);
        int top = -1, last = 0;
        for (Place p : c.places()) if (p.node().branch() == b) { last = Math.max(last, p.ring()); if (landed(p, learned)) top = Math.max(top, p.ring()); }
        float rot = CompassTree.BEARING[b], dx = (float) Math.cos(rot), dy = sin(rot), axis = Math.abs(dx) > .5F ? c.rx : c.ry;
        for (int k = 0; k <= last; k++) {
            float r0 = (k > 0 ? ring(k - 1) : .13F) * axis, r1 = ring(k) * axis, rm = (r0 + r1) / 2, len = (r1 - r0) * .86F, w = r * (b == ATLAS ? .08F + .017F * k : b == SHOULDERS ? .042F : .095F), hop = wave(rm) * r * .03F;
            float x = c.cx + dx * rm, y = c.cy + dy * rm;
            for (int q = b == SHOULDERS ? -1 : 0; q <= (b == SHOULDERS ? 1 : 0); q += 2) {
                float o = q * r * .038F, sx = x - dy * o, sy = y + dx * o;
                if (k <= top) slab(sx, sy - hop, len, w, rot + .02F * (hash(k * 3 + b * 5 + q) - .5F), 1, .95F, k * 7 + b * 3 + q, r * .018F);
                else for (int side = -1; side <= 1; side += 2) {
                    // Only planned: chalk down both sides.
                    float oo = o + side * w / 2, hx = dx * len / 2, hy = dy * len / 2;
                    chalk(c.cx + dx * rm - dy * oo - hx, c.cy + dy * rm + dx * oo - hy, c.cx + dx * rm - dy * oo + hx, c.cy + dy * rm + dx * oo + hy, Math.max(.7F, r * .01F), open ? .42F : .16F, k * 5 + side + b);
                }
            }
            if (k > top) continue;
            if (b == HANDS) palm(x, y - hop, r * .036F, rot + (k % 2 == 0 ? -.2F : .2F), .6F);
            if (b == LEGS) for (int side = -1; side <= 1; side += 2) boot(x + dx * side * r * .034F - dy * side * r * .018F, y + dy * side * r * .034F + dx * side * r * .018F - hop, r * .038F, rot, 1);
        }
    }

    // ---- a skill is a weight

    /** A pair of evolutions are the two ends of one bar. */
    private void bar(Place p, Function<SkillCatalog.Node, State> state) {
        for (Place o : c.places()) if (o.node().id().equals(p.node().rival()) && o.index() > p.index()) {
            boolean live = state.apply(p.node()) != State.LOCKED;
            float x = (p.x() + o.x()) / 2, y = (p.y() + o.y()) / 2, len = (float) Math.hypot(o.x() - p.x(), o.y() - p.y()), rot = (float) Math.atan2(o.y() - p.y(), o.x() - p.x()), w = Math.max(1.2F, r * .016F);
            box(x, y + w, len, w * 1.6F, rot, 0x000000, .5F);
            box(x, y, len, w, rot, live ? CHALK_D : SLATE, live ? .85F : .6F);
        }
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED, ready = is == State.READY;
        float size = c.unit() * (n.signature() ? .98F : n.capstone() ? .92F : .8F), age = age(n.id()), pulse = .55F + .45F * sin(t * 3 + p.radius() * 15), hop = wave((float) Math.hypot(p.x() - c.cx, p.y() - c.cy)) * r * .05F;
        if (picked) for (int i = 0; i < 14; i++) { float a = i / 14F * TAU + t * .4F, d = size * (n.signature() ? 2.2F : 1.9F); box(p.x() + (float) Math.cos(a) * d, p.y() - hop + sin(a) * d, d * .26F, Math.max(.7F, r * .009F), a + HALF_PI, CHALK, .95F); }
        if (has && age < FALL) {
            // It comes down from above: its shadow first, then the thing, smaller as it gets nearer the floor.
            float k = age / FALL; k *= k;
            l.disc(p.x(), p.y() + 1.5F, size * (2.6F - 1.4F * k), 0x000000, .5F * k);
            weight(p, p.y() - r * .34F * (1 - k), size * (1 + 1.6F * (1 - k)), Math.min(1, k * 3), is, pulse);
            return;
        }
        if (has) l.blob(p.x(), p.y() + 1.5F, size * 2.5F, size * 2.5F, BRUISE, .6F);
        weight(p, p.y() - hop, size, 1, is, pulse);
    }
    private void weight(Place p, float y, float s, float a, State is, float pulse) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED, ready = is == State.READY, shut = is == State.LOCKED;
        int face = has ? SLATE_L : shut ? 0x26282E : 0x3A3E46, rim = has ? CHALK : ready ? mix(CHALK_D, CHALK, pulse) : shut ? 0x606164 : 0x787878;
        float x = p.x();
        if (n.capstone()) { anvil(x, y + s * .35F, s, 0x000000, .5F * a); anvil(x, y, s * 1.14F, rim, a); anvil(x, y, s * .94F, has ? IRON : face, a); return; }
        if (n.signature()) { slab(x, y, s * 2.5F, s * 2.5F, 0, a, has ? 1 : ready ? .5F + .3F * pulse : .1F, p.ring(), s * .3F); palm(x - s * .02F, y + s * .22F, s * .95F, -HALF_PI, a * (has ? .95F : ready ? .4F + .3F * pulse : .16F)); return; }
        l.disc(x + s * .12F, y + s * .36F, s * 1.05F, 0x000000, .45F * a);
        if (n.active()) { arc(x, y - s * .85F, s * .4F, s * .84F, (float) Math.PI * .92F, (float) Math.PI * 2.08F, mul(face, .8F), a); arc(x, y - s * .85F, s * .72F, s * .86F, (float) Math.PI * .92F, (float) Math.PI * 2.08F, rim, a * .85F); }
        l.disc(x, y + s * .18F, s, mul(face, .62F), a);
        l.disc(x, y, s, rim, a);
        l.disc(x, y, s * .8F, face, a);
        if (n.active()) box(x, y, s * .8F, s * .2F, 0, rim, a * .7F); else l.disc(x, y, s * .3F, 0x060709, a);
    }
    private void anvil(float x, float y, float s, int rgb, float a) {
        box(x + s * .05F, y - s * .42F, s * 2.1F, s * .66F, 0, rgb, a);
        l.color(rgb); l.tri(x - s, y - s * .75F, a, x - s * 1.6F, y - s * .7F, a, x - s, y - s * .1F, a);
        box(x, y + s * .16F, s * .9F, s * .66F, 0, rgb, a);
        box(x, y + s * .68F, s * 1.9F, s * .44F, 0, rgb, a);
    }
    /** The dust a landing throws up: chalk, low and wide, in square puffs. */
    private void dust() {
        for (Place p : c.places()) {
            float e = age(p.node().id()) - FALL;
            if (e < 0 || e > .8F) continue;
            float f = 1 - e / .8F, u = 1 - f * f * f, k = weighs(p.node());
            for (int i = 0; i < 16; i++) {
                float a = i / 16F * TAU + hash(i * 3 + p.radius()) * .4F, d = r * (.03F + .06F * k * u * (.7F + .6F * hash(i + 4))), s = r * (.008F + .014F * k * u) * (.7F + .6F * hash(i * 5));
                box(p.x() + (float) Math.cos(a) * d, p.y() + sin(a) * d * .8F - r * .025F * sin((float) Math.PI * u), s, s, 0, CHALK, .62F * (1 - u));
            }
        }
    }

    // ---- the one in the middle, holding it all up

    private void middle(int level) {
        int n = places(level);
        float e = now - slam, h = r * .19F, x = c.cx, y = c.cy + r * .085F, load = n / 8F;
        boolean going = e >= 0 && e < 2;
        // Lifted, then all of it down in front, and back.
        float lift = !going ? 0 : e < SLAM * .72F ? out(e / (SLAM * .72F)) : e < SLAM ? 1 - in((e / SLAM - .72F) / .28F) : 0, down = !going || e < SLAM * .72F ? 0 : e < SLAM ? in((e / SLAM - .72F) / .28F) : e < 1.25F ? 1 : 1 - out((e - 1.25F) / .6F);
        float sink = .05F + .1F * load + .16F * down - .05F * lift + .012F * sin(t * 1.5F), hip = .38F - sink, sh = hip + .36F, head = sh + .24F;
        l.blob(x, y - h * .02F, h * .85F, h * .5F, BRUISE, .7F + .3F * load);
        for (int s = -1; s <= 1; s += 2) {
            float rot = -s * (.12F + .3F * load + .4F * down), px = x + s * .065F * h, py = y - hip * h, dx = -sin(rot), dy = (float) Math.cos(rot);
            box(px + dx * .2F * h, py + dy * .2F * h, .13F * h, .4F * h, rot, 0x5B4A38, 1);
            box(px + dx * .37F * h, py + dy * .37F * h, .15F * h, .08F * h, rot, 0x2C2621, 1);
        }
        man(x, y, h, 0, sh, .27F, .37F, 0x56616B); man(x, y, h, 0, hip + .05F, .28F, .05F, 0x3A2C20);
        man(x, y, h, 0, head, .25F, .25F, 0xB98A66); man(x, y, h, 0, head + .02F, .27F, .09F, 0x2E211A);
        man(x, y, h, -.06F, head - .12F, .05F, .03F, 0x20140F); man(x, y, h, .06F, head - .12F, .05F, .03F, 0x20140F);
        float th = h * .08F, base = y - (head + .17F + .1F * lift) * h * (1 - down) + down * h * .3F, tilt = tipX * .12F, w = h * (.78F + .05F * n);
        for (int s = -1; s <= 1; s += 2) {
            float ax = x + s * .18F * h, ay = y - (sh - .02F) * h, bx = x + s * .25F * h, by = base + th * .5F, len = (float) Math.hypot(bx - ax, by - ay), rot = (float) Math.atan2(by - ay, bx - ax), from = level >= 20 ? 0 : level >= 10 ? .45F : .72F;
            along(ax, ay, bx, by, 0, 1, .11F * h, rot, len, 0x56616B); along(ax, ay, bx, by, .35F, 1, .104F * h, rot, len, 0xB98A66); along(ax, ay, bx, by, from, 1, .112F * h, rot, len, CHALK);
        }
        for (int i = 0; i < n; i++) slab(x + tilt * i * h * .12F + sin(t * 1.5F - i * .35F) * .2F * i / n, base - i * (th + h * .012F) - (down > .98F ? 0 : lift * i * h * .02F), w * (1 - .03F * (i * 5 % 3)), th, tilt * .4F + .01F * (hash(i + 3) - .5F), 1, .7F, i * 3 + 1, h * .02F);
    }
    private void man(float x, float y, float h, float px, float top, float w, float tall, int rgb) { box(x + px * h, y - (top - tall / 2) * h, w * h, tall * h, 0, rgb, 1); }
    private void along(float ax, float ay, float bx, float by, float from, float to, float w, float rot, float len, int rgb) { float m = (from + to) / 2; box(ax + (bx - ax) * m, ay + (by - ay) * m, len * (to - from), w, rot, rgb, 1); }
    private static float out(float k) { k = 1 - Math.clamp(k, 0, 1); return 1 - k * k * k; }
    private static float in(float k) { k = Math.clamp(k, 0, 1); return k * k; }
}
