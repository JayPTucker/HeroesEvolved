package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.bell;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.ring;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;
import static com.jayptucker.heroesevolved.gui.CompassTree.wrap;

/**
 * Worldwalking's art on the {@link CompassTree} (the sketch the user approved is {@code tools/effect-sketches/
 * worldwalking-tree.html}): each branch is a seam torn open as far as it is learned, all four onto one painting of the old
 * land; each skill is a shard; and in the middle lies the hilt, which turns the pieces of its blade to the mouse and cuts a
 * small seam there. They hang apart at every Level: the sword is never whole again. Now and then its heart skips, and the
 * whole chart stops for half a second.
 */
final class SeamCompass {
    private static final int VIOLET = 0xA878FF, DEEP = 0x5C38C4, FRACTURE = 0xFF78DC, WHITE = 0xF6F2FF, PALE = 0xD2C8FF, STEEL = 0xE4EAF2, STEEL_D = 0x98A2B6, HAZE = 0xFFC890;
    private static final float WARN = 1, HOLD = .5F;
    /** The order the blade's nine places fill with steel as the bearer grows. */
    private static final int[] ORDER = {0, 1, 2, 4, 5, 7, 8, 3, 6};
    private static final int MARGIN = 12;

    private static float clock, before, skipped = -10, next = 6;

    private final CompassTree c;
    private final Matrix4f pose;
    private final float t, now;
    private final float point, focus;
    private BufferBuilder land;

    private SeamCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.pose = pose; this.now = now;
        float dt = Math.clamp(now - before, 0, .05F);
        if (now < before) { skipped = -10; next = now + 6; }
        before = now;
        boolean calm = VisualComfort.reduceFlashing();
        if (!calm && now > next) { skipped = now; next = now + 11 + 7 * hash(now); }
        if (!stopped()) clock += dt * (calm ? .3F : 1);
        t = clock;
        point = (float) Math.atan2(Math.sin(CompassTree.pointer) * c.ry, Math.cos(CompassTree.pointer) * c.rx);
        focus = CompassTree.focus;
    }
    private boolean stopped() { return now >= skipped + WARN && now < skipped + WARN + HOLD; }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        SeamCompass s = new SeamCompass(c, g.pose().last().pose(), now);
        s.paint();
        Light back = new Light(s.pose);
        s.motes(back);
        back.blob(c.cx, c.cy, c.rx * 1.1F, c.ry * 1.1F, 0x221640, .8F);
        back.finish(true);

        // The old land through every opening first, then their light, so a rim is never covered by another seam's inside.
        s.land = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
        Seam[] seams = new Seam[4];
        for (int b = 0; b < 4; b++) seams[b] = s.branch(b, learned, level);
        java.util.Map<String, Seam> own = new java.util.HashMap<>();
        for (Place p : c.places()) if (p.node().signature()) own.put(p.node().id(), s.own(p, state.apply(p.node())));
        Seam cut = s.cut(mouseX, mouseY);
        for (Seam x : seams) if (x != null) s.inside(x);
        for (Seam x : own.values()) s.inside(x);
        if (cut != null) s.inside(cut);
        s.window();

        Light light = new Light(s.pose);
        for (int b = 0; b < 4; b++) s.rims(light, b, seams[b], learned, level);
        for (Place p : c.places()) if (own.get(p.node().id()) instanceof Seam x) s.rim(light, x, p.node().branch() == 3 ? FRACTURE : VIOLET, state.apply(p.node()) == State.LEARNED ? 1 : .6F);
        for (Place p : c.places()) s.halo(light, p, state, p == over || p.node().id().equals(selected));
        if (cut != null) { s.path(light, mouseX, mouseY); s.rim(light, cut, VIOLET, focus()); }
        s.hiltGlow(light, level);
        light.finish(true);

        Light solid = new Light(s.pose);
        for (Place p : c.places()) s.shard(solid, p, state.apply(p.node()));
        s.hilt(solid, level);
        solid.finish(false);

        Light glint = new Light(s.pose);
        for (Place p : c.places()) if (state.apply(p.node()) == State.LEARNED) {
            float size = s.unit() * size(p.node()), a = s.angle(p);
            glint.blob(p.x() + (float) Math.cos(a) * size * .9F, p.y() + sin(a) * size * .9F, size * .55F, size * .55F, WHITE, .75F + .25F * sin(s.t * 2 + p.radius() * 40));
        }
        s.seams(glint, level);
        s.skip(glint);
        glint.finish(true);
    }
    private static float focus() { return CompassTree.focus; }

    /** Motes of violet and evening light drifting up through the dark. */
    private void motes(Light light) {
        for (int i = 0; i < 90; i++) {
            float z = .35F + .5F * hash(i * 1.3F), phase = hash(i * 5.9F) * TAU, y = ((hash(i * 7.7F + 2) - t * .005F * (z + .4F)) % 1 + 1) % 1, x = hash(i * 3.1F + 1) + .01F * sin(t * .5F + phase);
            light.square(c.left + x * c.width, c.top + y * c.height, z, hash(i * 2.3F) < .7F ? 0xC8B4FF : 0xFFDCB4, .06F + .28F * (.5F + .5F * sin(t * 1.3F + phase)));
        }
    }

    // ---- Seams

    /** An opening from (x, y) along (dx, dy) for {@code length}, {@code half} wide either side of its middle. */
    private record Seam(float x, float y, float dx, float dy, float length, float half, float seed, float alpha) {
        static final int STEPS = 22;
        float wide(int i, int side) {
            float u = i / (float) STEPS;
            return half * (float) Math.pow(Math.max(0, Math.sin(Math.PI * u)), .85) * (1 + .35F * (hash(seed + i * (side > 0 ? 1.7F : 2.9F) + (side > 0 ? 0 : 5)) - .5F));
        }
        float px(int i, int side, float more) { return x + dx * length * i / STEPS - dy * side * (wide(i, side) + more); }
        float py(int i, int side, float more) { return y + dy * length * i / STEPS + dx * side * (wide(i, side) + more); }
    }

    private Seam branch(int b, Set<String> learned, int level) {
        if (!c.opened(b, level)) return null;
        float out = c.reach(b, learned), a = CompassTree.BEARING[b], from = root(), to = out > 0 ? out + .09F : from + .06F, lift = 0;
        for (CompassTree.Ripple one : CompassTree.RIPPLES) for (Place p : c.places()) if (p.node().branch() == b && p.node().id().equals(one.node())) lift += Math.max(0, 1 - (now - one.at()) / .9F);
        float half = c.r * (out > 0 ? .098F : .04F) * (1 + .06F * sin(t * 1.3F + b * 1.9F) + .3F * focus * bell(wrap(a - CompassTree.pointer), .45F) + .25F * Math.min(1, lift));
        return between(b, from, to, half, 3 + b * 7.1F, 1);
    }
    private static float root() { return ring(0) - .082F; }
    private Seam between(int b, float from, float to, float half, float seed, float alpha) {
        float a = CompassTree.BEARING[b], x0 = c.px(a, from), y0 = c.py(a, from), x1 = c.px(a, to), y1 = c.py(a, to), length = Math.max(.1F, (float) Math.hypot(x1 - x0, y1 - y0));
        return new Seam(x0, y0, (x1 - x0) / length, (y1 - y0) / length, length, half, seed, alpha);
    }
    /** A Signature's own small seam, standing behind its shard. */
    private Seam own(Place p, State is) {
        float size = unit() * size(p.node()), k = is == State.LEARNED ? 1 : is == State.READY ? .55F + .15F * sin(t * 3) : .12F;
        return new Seam(p.x(), p.y() + size * 1.7F, 0, -1, size * 3.4F, size * .62F * k, 11 + p.radius() * 9, is == State.LEARNED ? 1 : .55F);
    }
    /** Where the blade points, a small seam opens at the mouse. */
    private Seam cut(float x, float y) {
        if (focus < .03F) return null;
        float length = c.r * .28F, a = point + HALF_PI + .25F, dx = (float) Math.cos(a), dy = sin(a);
        return new Seam(x - dx * length / 2, y - dy * length / 2, dx, dy, length, c.r * .076F * focus * (1 + .05F * sin(t * 3)), 77, focus);
    }

    private void inside(Seam s) {
        for (int i = 0; i < Seam.STEPS; i++) {
            float ax = s.px(i, 1, 0), ay = s.py(i, 1, 0), bx = s.px(i, -1, 0), by = s.py(i, -1, 0), dx = s.px(i + 1, 1, 0), dy = s.py(i + 1, 1, 0), ex = s.px(i + 1, -1, 0), ey = s.py(i + 1, -1, 0);
            see(ax, ay, s.alpha); see(bx, by, s.alpha); see(ex, ey, s.alpha);
            see(ax, ay, s.alpha); see(ex, ey, s.alpha); see(dx, dy, s.alpha);
        }
    }
    /** One corner of an opening, showing the part of the painting that lies there. It slides a little against the blade, so it reads as behind the chart. */
    private void see(float x, float y, float alpha) {
        float sx = MARGIN * .7F * (float) Math.cos(point) * focus, sy = MARGIN * .7F * sin(point) * focus;
        land.addVertex(pose, x, y, 0).setUv((x - c.left + MARGIN + sx) / (c.width + 2F * MARGIN), (y - c.top + MARGIN + sy) / (c.height + 2F * MARGIN)).setColor(1, 1, 1, alpha);
    }
    private void window() {
        MeshData mesh = land.build();
        if (mesh == null) return;
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, PAINTING);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
    }

    /** The lips of a seam: violet outside, white at the edge, bright at both tips. */
    private void rim(Light light, Seam s, int rgb, float a) {
        float glow = c.r * .03F, core = Math.max(.5F, c.r * .009F);
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < Seam.STEPS; i++) {
            band(light, s, side, i, 0, glow, rgb, .55F * a, 0);
            band(light, s, side, i, -core, 0, rgb, 0, .8F * a);
            band(light, s, side, i, -core * .4F, core * .5F, WHITE, .75F * a, .75F * a);
        }
        for (int end = 0; end <= Seam.STEPS; end += Seam.STEPS) {
            float x = s.px(end, 1, 0), y = s.py(end, 1, 0);
            light.blob(x, y, c.r * .032F, c.r * .032F, rgb, .6F * a);
            light.blob(x, y, c.r * .013F, c.r * .013F, WHITE, .9F * a);
        }
        if (s.half > c.r * .02F) light.blob(s.x + s.dx * s.length / 2, s.y + s.dy * s.length / 2, s.half * 2.2F, s.half * 2.2F, HAZE, .06F * a);
    }
    private static void band(Light light, Seam s, int side, int i, float in, float out, int rgb, float a, float b) {
        light.color(rgb);
        float ax = s.px(i, side, in), ay = s.py(i, side, in), bx = s.px(i + 1, side, in), by = s.py(i + 1, side, in), dx = s.px(i + 1, side, out), dy = s.py(i + 1, side, out), ex = s.px(i, side, out), ey = s.py(i, side, out);
        light.tri(ax, ay, a, bx, by, a, dx, dy, b); light.tri(ax, ay, a, dx, dy, b, ex, ey, b);
    }

    /** A branch's light: still shut, a hair of a seam its whole way; open, its lips, the sheen of something learned, and splinters off its edges. */
    private void rims(Light light, int b, Seam open, Set<String> learned, int level) {
        int rgb = b == 3 ? FRACTURE : VIOLET;
        boolean can = c.opened(b, level);
        Seam shut = between(b, root(), 1.06F, c.r * .006F, 13 + b * 3.7F, 1);
        rim(light, shut, rgb, can ? .34F : .2F);
        if (open == null) return;
        rim(light, open, rgb, 1);
        for (CompassTree.Ripple one : CompassTree.RIPPLES) for (Place p : c.places()) {
            if (p.node().branch() != b || !p.node().id().equals(one.node())) continue;
            float f = (now - one.at()) / .7F;
            if (f < 0 || f > 1) continue;
            float k = 1 - (float) Math.pow(1 - f, 3), rr = root() + (p.radius() - root()) * k, x = c.px(CompassTree.BEARING[b], rr), y = c.py(CompassTree.BEARING[b], rr);
            light.blob(x, y, c.r * .09F, c.r * .09F, WHITE, .8F * (1 - f)); light.blob(x, y, c.r * .17F, c.r * .17F, rgb, .35F * (1 - f));
        }
        for (int j = 0; j < (b == 3 ? 12 : 8); j++) {
            float u = .12F + .8F * hash(b * 3 + j), life = (t * .08F + hash(j * 4.4F + b)) % 1, off = open.half * (float) Math.pow(Math.sin(Math.PI * u), .85) + c.r * (.015F + .08F * life);
            int side = j % 2 == 0 ? -1 : 1;
            float x = open.x + open.dx * open.length * u - open.dy * off * side, y = open.y + open.dy * open.length * u + open.dx * off * side, s = c.r * (.01F + .013F * hash(j + b * 9)), turn = t * (.6F + hash(j)) + j, a = .5F * sin((float) Math.PI * life);
            light.color(PALE);
            light.tri(x + (float) Math.cos(turn) * s, y + sin(turn) * s, a * .7F, x + (float) Math.cos(turn + 2.3F) * s * .7F, y + sin(turn + 2.3F) * s * .7F, a * .5F, x + (float) Math.cos(turn + 4.1F) * s * .9F, y + sin(turn + 4.1F) * s * .9F, a * .6F);
            light.blob(x, y, s * 1.8F, s * 1.8F, rgb, a * .3F);
        }
    }

    // ---- Shards

    private float unit() { return c.unit() * .86F; }
    private float angle(Place p) { return (float) Math.atan2(p.y() - c.cy, p.x() - c.cx) - .35F + .5F * (hash(p.radius() * 9 + p.index() * 3.1F + p.node().branch()) - .5F); }

    /** What glows round a shard: violet if it is learned, a ring of glass round an Active, a pane holding a pair of evolutions. */
    private void halo(Light light, Place p, Function<SkillCatalog.Node, State> state, boolean picked) {
        SkillCatalog.Node n = p.node();
        State is = state.apply(n);
        boolean has = is == State.LEARNED, ready = is == State.READY;
        int rgb = n.branch() == 3 ? FRACTURE : VIOLET;
        float size = unit() * size(n), pulse = .55F + .45F * sin(t * 3 + p.radius() * 15);
        if (n.evolution() && is != State.LOCKED) for (Place o : c.places()) if (o.node().id().equals(n.rival()) && o.index() > p.index()) pane(light, p, o, size);
        if (has) light.blob(p.x(), p.y(), size * 2.6F, size * 2.6F, rgb, .5F);
        if (ready) light.blob(p.x(), p.y(), size * 2.2F, size * 2.2F, rgb, .26F * pulse);
        if (n.active() && !n.signature() && is != State.LOCKED) glass(light, p.x(), p.y(), size * 1.75F, 7, size * .42F, PALE, has ? .5F : ready ? .28F * pulse : .1F, p.radius() * 31, t * .15F);
        if (picked) light.donut(p.x(), p.y(), size * 2.1F, WHITE, .5F);
        if (n.capstone() && (has || ready)) for (int i = 0; i < 8; i++)
            light.ray(p.x(), p.y(), .4F + .1F * sin(t * .7F) + i * HALF_PI / 2, size * .4F, size * (has ? 3.2F : 2.4F) * (i % 2 == 1 ? .4F : i % 4 == 0 ? 1 : .65F), size * .28F, i % 2 == 1 ? rgb : WHITE, has ? .95F : .4F * pulse);
        // The violet edge behind the steel.
        if (has || ready) kite(light, p.x(), p.y(), angle(p), size * 1.55F, size * .66F, rgb, rgb, has ? .8F : .4F * pulse);
    }
    private void pane(Light light, Place p, Place o, float size) {
        float mx = (p.x() + o.x()) / 2, my = (p.y() + o.y()) / 2, a = (float) Math.atan2(o.y() - p.y(), o.x() - p.x()), half = (float) Math.hypot(o.x() - p.x(), o.y() - p.y()) / 2 + size * 1.9F, high = size * 1.7F, ca = (float) Math.cos(a), sa = sin(a);
        float[][] at = {{-half, 0}, {-half * .72F, -high}, {half * .78F, -high * .9F}, {half, 0}, {half * .7F, high}, {-half * .76F, high * .92F}};
        light.color(PALE);
        for (int i = 0; i < 6; i++) {
            float[] u = at[i], v = at[(i + 1) % 6];
            float ux = mx + u[0] * ca - u[1] * sa, uy = my + u[0] * sa + u[1] * ca, vx = mx + v[0] * ca - v[1] * sa, vy = my + v[0] * sa + v[1] * ca, k = .86F;
            light.tri(mx, my, .04F, ux, uy, .15F, vx, vy, .15F);
            // Its cut edge: a bright band, not a line.
            float ix = mx + (ux - mx) * k, iy = my + (uy - my) * k, jx = mx + (vx - mx) * k, jy = my + (vy - my) * k;
            light.tri(ix, iy, 0, ux, uy, .28F, vx, vy, .28F); light.tri(ix, iy, 0, vx, vy, .28F, jx, jy, 0);
        }
    }
    private static void kite(Light light, float x, float y, float angle, float length, float wide, int lit, int dark, float a) {
        float dx = (float) Math.cos(angle), dy = sin(angle), sx = -dy * wide, sy = dx * wide, tx = x + dx * length, ty = y + dy * length, bx = x - dx * length * .6F, by = y - dy * length * .6F, mx = x + dx * length * .12F, my = y + dy * length * .12F;
        light.color(lit); light.tri(tx, ty, a, mx + sx, my + sy, a, bx, by, a);
        light.color(dark); light.tri(tx, ty, a, mx - sx, my - sy, a, bx, by, a);
    }
    private void shard(Light solid, Place p, State is) {
        float size = unit() * size(p.node()) * 1.3F, pulse = .55F + .45F * sin(t * 3 + p.radius() * 15);
        // A dark edge round it, so steel is told from the white of the seam it lies in.
        kite(solid, p.x(), p.y(), angle(p), size * 1.62F, size * .82F, 0x140E22, 0x140E22, is == State.LEARNED || is == State.READY ? .85F : .5F);
        switch (is) {
            case LEARNED -> kite(solid, p.x(), p.y(), angle(p), size * 1.25F, size * .5F, STEEL, STEEL_D, 1);
            case READY -> kite(solid, p.x(), p.y(), angle(p), size * 1.15F, size * .46F, 0xC8BAFF, 0x7860BE, .6F + .35F * pulse);
            case WAITING -> kite(solid, p.x(), p.y(), angle(p), size * 1.05F, size * .42F, 0x7C769E, 0x524C70, .9F);
            case LOCKED -> kite(solid, p.x(), p.y(), angle(p), size * 1.05F, size * .42F, 0x56516E, 0x3A3650, .75F);
        }
    }
    /** A ring of broken panes round a point. */
    private static void glass(Light light, float x, float y, float r, int n, float thick, int rgb, float a, float seed, float spin) {
        if (a <= .003F) return;
        light.color(rgb);
        for (int i = 0; i < n; i++) {
            float at = spin + (i + .3F * hash(seed + i)) / n * TAU, h = .42F * TAU / n * (.7F + .5F * hash(seed + i * 3.3F)), r0 = r - thick * (.5F + .4F * hash(seed + i * 5.1F)), r1 = r + thick * (.5F + .4F * hash(seed + i * 7.7F)), k = a * (.55F + .45F * hash(seed + i * 9.1F));
            float ax = x + (float) Math.cos(at - h) * r0, ay = y + sin(at - h) * r0, bx = x + (float) Math.cos(at + h * .8F) * r0 * 1.02F, by = y + sin(at + h * .8F) * r0 * 1.02F, dx = x + (float) Math.cos(at + h) * r1, dy = y + sin(at + h) * r1, ex = x + (float) Math.cos(at - h * .7F) * r1 * .98F, ey = y + sin(at - h * .7F) * r1 * .98F;
            light.tri(ax, ay, k * .5F, bx, by, k * .5F, dx, dy, k); light.tri(ax, ay, k * .5F, dx, dy, k, ex, ey, k);
        }
    }

    // ---- The hilt

    private float hx(float along, float across) { return c.cx + (float) Math.cos(point) * along - sin(point) * across; }
    private float hy(float along, float across) { return c.cy + sin(point) * along + (float) Math.cos(point) * across; }
    private void quad(Light light, float f0, float s0, float f1, float s1, float f2, float s2, float f3, float s3, int rgb, float a) {
        light.color(rgb);
        light.tri(hx(f0, s0), hy(f0, s0), a, hx(f1, s1), hy(f1, s1), a, hx(f2, s2), hy(f2, s2), a);
        light.tri(hx(f0, s0), hy(f0, s0), a, hx(f2, s2), hy(f2, s2), a, hx(f3, s3), hy(f3, s3), a);
    }
    private static boolean steel(int place, int level) {
        int have = level >= 30 ? 9 : level >= 20 ? 7 : level >= 10 ? 5 : 3;
        for (int i = 0; i < have; i++) if (ORDER[i] == place) return true;
        return false;
    }
    private float along(float s) { return c.r * (.018F + .195F * s); }
    private float across(float s) { return c.r * .026F * (1 - .5F * s); }
    /** Where piece {@code i} begins and ends: near two thirds of its place, so a third of the blade is air. */
    private static float from(int i) { return (i + .18F) / 9; }
    private static float to(int i) { return (i + .82F) / 9; }
    private void hilt(Light solid, int level) {
        float r = c.r;
        for (int i = 0; i < 9; i++) {
            if (!steel(i, level)) continue;
            // Out of true with the ones beside it, never quite still, and broken off at a slant.
            float s0 = from(i), s1 = to(i), f0 = along(s0), f1 = along(s1), w0 = across(s0), w1 = i == 8 ? 0 : across(s1);
            float off = r * (.011F * (hash(i * 3.7F + 1) - .5F) + .0022F * sin(t * .9F + i * 2.1F)), twist = r * .014F * (hash(i * 5.3F) - .5F), low = r * .011F * (hash(i * 7.1F) - .5F), high = r * .011F * (hash(i * 7.1F + 7.1F) - .5F), tip = i == 8 ? r * .008F : 0;
            quad(solid, f0 + low, w0 + off + twist, f1 + (i == 8 ? 0 : high), w1 + off - twist, f1 + tip, off, f0, off, STEEL, 1);
            quad(solid, f0, off, f1 + tip, off, f1 - (i == 8 ? 0 : high), -w1 + off + twist, f0 - low, -w0 + off - twist, STEEL_D, 1);
        }
        // The guard, the grip and the pommel.
        float gw = r * .062F, gt = r * .016F, gl = r * .075F, gr = r * .0125F;
        quad(solid, -gt * .4F, gr, -gl, gr * .9F, -gl, -gr * .9F, -gt * .4F, -gr, 0x3A3052, 1);
        for (int k = 1; k < 5; k++) quad(solid, -gl * k / 5 + gr * .4F, gr, -gl * k / 5 - gr * .4F, gr, -gl * k / 5 + gr * .2F, -gr, -gl * k / 5 + gr, -gr, 0x6A5E90, 1);
        quad(solid, r * .014F, gw, -gt * .4F, gw * 1.05F, -gt * .4F, -gw * 1.05F, r * .014F, -gw, STEEL_D, 1);
        quad(solid, r * .014F, gw, r * .0056F, gw * 1.12F, r * .0056F, -gw * 1.12F, r * .014F, -gw, STEEL, 1);
        solid.disc(hx(-gl - r * .013F, 0), hy(-gl - r * .013F, 0), r * .019F, STEEL, 1);
    }
    /** The light behind the hilt, and a point of it in each place no piece has been found for, once the hilt can call them (from Level 20). */
    private void hiltGlow(Light light, int level) {
        light.blob(c.cx, c.cy, c.r * .2F, c.r * .2F, DEEP, .55F);
        if (level < 20) return;
        for (int i = 0; i < 9; i++) if (!steel(i, level)) {
            float f = along((from(i) + to(i)) / 2), a = .5F + .14F * sin(t * 2 + i);
            light.blob(hx(f, 0), hy(f, 0), c.r * .03F, c.r * .03F, VIOLET, .8F * a); light.blob(hx(f, 0), hy(f, 0), c.r * .009F, c.r * .009F, WHITE, a);
        }
    }
    /** The gaps between its pieces: more light in them the more of it there is, and never less gap. */
    private void seams(Light light, int level) {
        float r = c.r, more = level >= 30 ? 1.35F : level >= 20 ? 1.15F : 1;
        for (int i = 0; i < 8; i++) if (steel(i, level) || level >= 20) {
            float f = along((i + 1) / 9F), a = .8F + .2F * sin(t * 1.7F + i * 1.3F);
            light.blob(hx(f, 0), hy(f, 0), r * .025F * more, r * .025F * more, VIOLET, .55F * a); light.blob(hx(f, 0), hy(f, 0), r * .0085F * more, r * .0085F * more, WHITE, .65F * a);
        }
        float tip = along(1.03F);
        light.blob(hx(tip, 0), hy(tip, 0), r * .03F, r * .03F, WHITE, .55F + .35F * sin(t * 2.6F));
        light.blob(hx(-r * .088F, 0), hy(-r * .088F, 0), r * .013F, r * .013F, VIOLET, .9F);
    }
    /** The faint way the blade would cut, from its tip to the mouse. */
    private void path(Light light, float mouseX, float mouseY) {
        float tx = hx(c.r * .2F, 0), ty = hy(c.r * .2F, 0);
        light.ray(mouseX, mouseY, (float) Math.atan2(ty - mouseY, tx - mouseX), 0, (float) Math.hypot(mouseX - tx, mouseY - ty), c.r * .018F * focus, VIOLET, .16F * focus);
    }

    /** The heart skips: two beats, glass gathers round the hilt for a second, then everything stops for a moment. */
    private void skip(Light light) {
        float e = now - skipped, seed = (int) (skipped * 10) % 900, r = c.r;
        if (e < 0 || e > WARN + HOLD + .6F) return;
        for (int beat = 0; beat < 2; beat++) {
            float k = (e - beat * .38F) / .34F;
            if (k > 0 && k < 1) { light.blob(c.cx, c.cy, r * (.1F + .26F * k), r * (.1F + .26F * k), FRACTURE, .4F * (1 - k)); light.blob(c.cx, c.cy, r * .08F, r * .08F, WHITE, .6F * (1 - k)); }
        }
        if (e < WARN) {
            float k = 1 - (float) Math.pow(1 - e / WARN, 3), rr = r * (.95F - .45F * k);
            glass(light, c.cx, c.cy, rr, 20, r * .05F, PALE, .4F * k, seed, skipped + .5F * (1 - k)); glass(light, c.cx, c.cy, rr * .86F, 14, r * .04F, VIOLET, .32F * k, seed + 3, skipped - .4F * (1 - k));
            return;
        }
        float out = Math.max(0, (e - WARN - HOLD) / .6F), a = 1 - out, rr = r * (.5F + .55F * out);
        glass(light, c.cx, c.cy, rr, 20, r * .06F, PALE, a * .55F, seed, skipped); glass(light, c.cx, c.cy, rr * .86F, 14, r * .045F, VIOLET, a * .45F, seed + 3, skipped);
    }

    // ---- The old land, painted once for the size of the chart

    private static final ResourceLocation PAINTING = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dynamic/old_land_chart");
    private static long painted;

    /** An evening sky with its sun, hills behind hills, a small town with lit windows to the east, a meadow with a stream and trees to the south. */
    private void paint() {
        long size = (long) c.width << 32 | c.height;
        if (size == painted && Minecraft.getInstance().getTextureManager().getTexture(PAINTING, null) != null) return;
        painted = size;
        Canvas g = new Canvas((c.width + 2 * MARGIN) * 2, (c.height + 2 * MARGIN) * 2, c.cx - c.left + MARGIN, c.cy - c.top + MARGIN);
        float w = c.rx, h = c.ry, hz = h * .02F, sunX = w * .04F, sunY = -h * .56F;
        int[] sky = {0x5A6AA8, 0xC98F9C, 0xF7B483, 0xFFE6B4};
        float[] at = {0, .35F, .7F, 1};
        for (int y = 0; y < g.image.getHeight(); y++) for (int x = 0; x < g.image.getWidth(); x++) {
            float gx = x / 2F - g.cx, gy = y / 2F - g.cy, k = Math.clamp((gy + h * 1.1F) / (hz + h * 1.1F), 0, 1);
            int col = sky[3];
            for (int i = 0; i < 3; i++) if (k >= at[i] && k <= at[i + 1]) col = mix(sky[i], sky[i + 1], (k - at[i]) / (at[i + 1] - at[i]));
            float d = (float) Math.hypot(gx - sunX, gy - sunY) / h;
            col = d < .055F ? 0xFFF6D6 : mix(col, 0xFFD898, Math.max(0, .75F - d * 1.7F));
            if (gy > hz) { float v = Math.clamp((gy - hz) / (h * 1.1F), 0, 1); col = v < .5F ? mix(0x7FA257, 0x55803D, v * 2) : mix(0x55803D, 0x335A2B, v * 2 - 1); }
            g.image.setPixelRGBA(x, y, 0xFF000000 | (col & 255) << 16 | col & 0xFF00 | col >> 16 & 255);
        }
        for (int i = 0; i < 26; i++) {
            float x = (hash(i * 3.3F) - .5F) * w * 2.4F, y = -h * (.16F + .85F * hash(i * 5.1F)), cw = w * (.07F + .13F * hash(i * 7.9F)), ch = h * .026F;
            g.rect(x, y, cw, ch, 0xFFECD6, .5F); g.rect(x + cw * .2F, y - ch, cw * .55F, ch, 0xFFECD6, .5F); g.rect(x, y + ch * .7F, cw, ch * .3F, 0xD68C82, .35F);
        }
        float step = Math.max(1.5F, h * .022F);
        float[][] hills = {{.2F, 1.7F}, {.13F, 4.3F}, {.06F, 8.1F}};
        int[] of = {0xA98F94, 0x7F8A72, 0x5F7F4C};
        for (int i = 0; i < 3; i++) for (float x = -g.cx; x < g.image.getWidth() / 2F - g.cx; x += step) {
            float u = x / w * 1.4F, y = hills[i][0] * (.55F + .45F * sin(u * 2.3F + hills[i][1]) + .35F * sin(u * 5.1F + hills[i][1] * 2)) * h, up = Math.round(Math.max(0, y) / step) * step;
            g.rect(x, hz - up, step, up, of[i], 1);
        }
        for (int i = 0; i < 700; i++) { float k = hash(i * 4.7F), y = hz + k * k * h * 1.1F, z = .5F + 2 * (y - hz) / h; g.rect((hash(i * 1.9F) - .5F) * w * 2.2F, y, z * 1.6F, z, hash(i * 8.3F) < .5F ? 0xA0C864 : 0x1E3C18, .22F); }
        for (float y = hz + step; y < h * 1.15F; y += step * .7F) { float u = (y - hz) / h, x = w * (.03F + .09F * sin(u * 5)), z = w * (.014F + .055F * u); g.rect(x - z, y, z * 2, step * .75F, 0xFAC496, .85F); g.rect(x - z * .3F, y, z * .5F, step * .3F, 0xFFF0D2, .7F); }
        for (int i = 0; i < 46; i++) {
            float k = hash(i * 6.1F), y = hz + 1 + k * k * h * 1.05F, x = (hash(i * 9.7F) - .5F) * w * 2, z = h * (.03F + .11F * (y - hz) / h);
            g.rect(x - z * .12F, y - z * .6F, z * .24F, z * .6F, 0x4B3524, 1); g.rect(x - z * .55F, y - z * 1.2F, z * 1.1F, z * .66F, 0x39602C, 1); g.rect(x - z * .34F, y - z * 1.5F, z * .68F, z * .34F, 0x39602C, 1); g.rect(x - z * .55F, y - z * 1.2F, z * 1.1F, z * .12F, 0xFFDC96, .35F);
        }
        for (int i = 0; i < 13; i++) {
            float z = h * (.05F + .035F * hash(i * 2.7F)), x = w * (.14F + .068F * i), y = hz + h * (.012F + .05F * hash(i * 3.9F)), high = z * (.8F + .7F * hash(i * 4.3F));
            g.rect(x, y - high, z, high, i % 3 == 0 ? 0x8D8A86 : 0x8A6A48, 1);
            for (int r = 0; r < 4; r++) g.rect(x - z * .12F + r * z * .15F, y - high - (r + 1) * z * .13F, z * 1.24F - r * z * .3F, z * .14F, 0x5D3A2A, 1);
            for (int q = 0; q < 2; q++) g.rect(x + z * (.2F + .4F * q), y - high * .62F, z * .2F, z * .22F, 0xFFD98A, 1);
        }
        DynamicTexture texture = new DynamicTexture(g.image);
        Minecraft.getInstance().getTextureManager().register(PAINTING, texture);
    }
    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) out |= Math.round((a >> shift & 255) + ((b >> shift & 255) - (a >> shift & 255)) * k) << shift;
        return out;
    }
    /** Two pixels to a menu pixel, measured from the chart's middle. */
    private static final class Canvas {
        final NativeImage image;
        final float cx, cy;
        Canvas(int w, int h, float cx, float cy) { image = new NativeImage(w, h, false); this.cx = cx; this.cy = cy; }
        void rect(float x, float y, float w, float h, int rgb, float a) {
            int x0 = Math.max(0, Math.round((x + cx) * 2)), y0 = Math.max(0, Math.round((y + cy) * 2)), x1 = Math.min(image.getWidth(), Math.max(x0 + 1, Math.round((x + w + cx) * 2))), y1 = Math.min(image.getHeight(), Math.max(y0 + 1, Math.round((y + h + cy) * 2)));
            for (int j = y0; j < y1; j++) for (int i = x0; i < x1; i++) {
                int was = image.getPixelRGBA(i, j), old = (was & 255) << 16 | was & 0xFF00 | was >> 16 & 255, col = mix(old, rgb, a);
                image.setPixelRGBA(i, j, 0xFF000000 | (col & 255) << 16 | col & 0xFF00 | col >> 16 & 255);
            }
        }
    }
}
