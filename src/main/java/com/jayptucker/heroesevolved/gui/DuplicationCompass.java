package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.gui.CompassTree.HALF_PI;
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;

/**
 * Duplication's art on the {@link CompassTree} (the sketch is {@code tools/effect-sketches/duplication-tree.html}): the
 * whole page is you. The four branches are rows of paper people, unfolded as far as each is learned: In Step kicks its
 * legs on one beat (east), Elsewhere hangs down by the ankles (south), Homeward never stops walking home (west), and Crowd
 * stands on its own shoulders (north). A skill not learned yet is a blank paper person; learning it sends one of you running
 * out there, who opens out into you, in your own skin. A crowd in the dark behind it all points wherever your mouse does,
 * the far ones a moment later. In the middle are you and the pages still folded in behind you. Press yourself, and every row
 * shuts and comes home, and then steps out again.
 */
final class DuplicationCompass {
    // Citron goes out, coral comes home, cream is the join: the only colours here but your own.
    private static final int CITRON = 0xE4F23A, CITRON_DARK = 0x96A016, CORAL = 0xFF7A5C, CORAL_DARK = 0xBA422A, CREAM = 0xFFF1D6, CREAM_DARK = 0xBEAA84, DARK = 0x0A0906;
    private static final int ELSEWHERE = 0, IN_STEP = 1, HOMEWARD = 2, CROWD = 3;
    private static final int[] FACE = {CREAM, CITRON, CORAL, CREAM}, BACK = {CREAM_DARK, CITRON_DARK, CORAL_DARK, CREAM_DARK};
    /** Seconds: every row home, out again, and the whole of it; and how long one takes to run out to a skill just learned. */
    private static final float HOME = .55F, OPENS = .85F, WHOLE = 1.7F, OUT = .5F;
    /** A player's parts as a flat figure 32 high, feet at 0: the top middle of each, its size, and where its front is on a skin (and the layer over it). */
    private static final float[][] PARTS = {
            {-2, -12, 4, 12, 4, 20, 4, 36}, {2, -12, 4, 12, 20, 52, 4, 52}, {0, -24, 8, 12, 20, 20, 20, 36},
            {-6, -23.4F, 4, 12, 44, 20, 44, 36}, {6, -23.4F, 4, 12, 36, 52, 52, 52}, {0, -32, 8, 8, 8, 8, 40, 8}};

    /** One of them: a flat colour or (-1) your own skin, the cut edge, how far unfolded, how the arms and legs are turned, the lean, how solid. */
    private static final class Doll {
        int paper = -1, edge = -1;
        float wide = 1.2F, open = 1, right, left, legs, lean, alpha = 1;
        Doll paper(int rgb) { paper = rgb; return this; }
        Doll edge(int rgb, float w) { edge = rgb; wide = w; return this; }
        Doll open(float k) { open = k; return this; }
        Doll arms(float r, float l) { right = r; left = l; return this; }
        Doll legs(float a) { legs = a; return this; }
        Doll lean(float a) { lean = a; return this; }
        Doll alpha(float a) { alpha = a; return this; }
    }
    /** One of the crowd in the dark: where, how far out, and how tall. */
    private record Dim(float x, float y, float far, float size) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static List<Dim> crowd = List.of();
    private static String laid = "";
    private static final float[] REACH = new float[4];
    /** Where the mouse has been: when, and where. */
    private static final List<float[]> PAST = new ArrayList<>();
    private static float before, folded = -10;

    private final CompassTree c;
    private final Matrix4f pose;
    private final float now, t;
    private final PlayerSkin skin;
    private final boolean slim;
    private Light out;
    private final List<float[]> own = new ArrayList<>();

    private DuplicationCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.pose = pose; this.now = now;
        t = VisualComfort.reduceFlashing() ? now * .3F : now;
        out = new Light(pose);
        Minecraft mc = Minecraft.getInstance();
        skin = mc.player == null ? mc.getSkinManager().getInsecureSkin(mc.getGameProfile()) : mc.player.getSkin();
        slim = skin.model() == PlayerSkin.Model.SLIM;
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        DuplicationCompass d = new DuplicationCompass(c, g.pose().last().pose(), now);
        float dt = Math.clamp(now - before, 0, .05F);
        // A page just opened unfolds from the middle.
        if (now < before || now - before > .5F) { folded = -10; Arrays.fill(REACH, 0); PAST.clear(); }
        before = now;
        d.layout();
        d.step(dt, learned, mouseX, mouseY);
        d.dark();
        for (int b = 0; b < 4; b++) d.branch(b, c.opened(b, level));
        d.flush();
        d.middle(level);
        for (Place p : c.places()) d.node(p, state.apply(p.node()), p == over || p.node().id().equals(selected));
        d.flush();
        for (Place p : c.places()) d.run(p, d.since(p));
        d.flush();
    }
    /** You in the middle, pressed: true if that is where the mouse is. */
    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .11F; }
    static void foldIn() { if (before - folded > WHOLE || before < folded) folded = before; }

    // ---- What moves

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        // Rows of you in the dark, standing a little unevenly.
        List<Dim> all = new ArrayList<>();
        float across = Math.max(15, c.r * .15F), down = Math.max(20, c.r * .2F);
        for (int j = 0; j * down < c.height + down; j++) for (int i = 0; i * across < c.width + across; i++) {
            float x = c.left + (i + j % 2 / 2F) * across + c.r * .03F * (hash(i * 7 + j) - .5F), y = c.top + (j + .9F) * down + c.r * .026F * (hash(i + j * 13) - .5F);
            all.add(new Dim(x, y, (float) Math.hypot((x - c.cx) / c.rx, (y - c.cy) / c.ry), .92F + .16F * hash(i * 3 + j * 5)));
        }
        crowd = all;
    }
    private void step(float dt, Set<String> learned, float mouseX, float mouseY) {
        boolean in = mouseX >= c.left && mouseX < c.left + c.width && mouseY >= c.top && mouseY < c.top + c.height;
        // With no mouse, you look slowly round.
        float turn = t * .6F - .5F;
        PAST.add(in ? new float[]{now, mouseX, mouseY} : new float[]{now, c.cx + (float) Math.cos(turn) * c.r * .8F, c.cy - c.r * .25F + sin(turn) * c.r * .5F});
        PAST.removeIf(p -> now - p[0] > 1.2F);
        for (int b = 0; b < 4; b++) {
            float want = 0;
            for (Place p : c.places()) if (p.node().branch() == b && learned.contains(p.node().id()) && since(p) > OUT) want = Math.max(want, along(p) + c.r * .05F);
            REACH[b] += (want - REACH[b]) * Math.min(1, dt * 5);
        }
    }
    /** How far along its own branch a place is. */
    private float along(Place p) { return CompassTree.side(p.node().branch()) ? Math.abs(p.x() - c.cx) : Math.abs(p.y() - c.cy); }
    /** Seconds since a skill was learned, or a long time. */
    private float since(Place p) {
        float since = 99;
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(p.node().id())) since = Math.min(since, now - r.at());
        return since;
    }
    private float sinceFold() { return now < folded ? 99 : now - folded; }
    /** How much of every row is unfolded, 0 to 1. */
    private float unfolded() { float e = sinceFold(); return e < HOME ? 1 - e / HOME * (e / HOME) : easeOut((e - HOME - .3F) / OPENS); }

    // ---- Where you are pointing, and where the others think you are: each a little later the further out it stands

    private float[] aim(float late) {
        for (int i = PAST.size() - 1; i >= 0; i--) if (now - PAST.get(i)[0] >= late) return PAST.get(i);
        return PAST.getFirst();
    }
    /** Points the arm on that side at where the mouse was. */
    private Doll pointing(Doll d, float x, float y, float late) {
        float[] p = aim(late);
        float dx = p[1] - x, dy = p[2] - y, turn = turned(dx, dy);
        return dx > 0 ? d.arms(turn, d.left) : d.arms(d.right, turn);
    }
    /** The turn that points an arm along dx, dy (0 hangs down). */
    private static float turned(float dx, float dy) { return (float) Math.atan2(-dx, dy); }
    /** How far each arm is held out so that hands meet when you stand {@code apart}, {@code h} tall. */
    private static float hands(float apart, float h) { return (float) Math.asin(Math.clamp((apart * 16 / h - 6) / 11.2F, 0, 1)); }

    private static float easeOut(float x) { float k = 1 - Math.clamp(x, 0, 1); return 1 - k * k * k; }
    /** Opens a little too far, then settles: how paper snaps. */
    private static float snap(float x) { x = Math.clamp(x, 0, 1); float k = 1 - x; return 1 - k * k * k * (float) Math.cos(x * 4.2F); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0, 1);
        return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255);
    }

    // ---- One of you

    /** One of you, {@code h} tall, feet at x, y. Paper is drawn at once; your own skin goes over all of it at the next {@link #flush}. */
    private void doll(float x, float y, float h, Doll d) {
        if (d.alpha <= .01F || d.open <= .02F) return;
        for (int pass = 0; pass < 2; pass++) {
            boolean edge = pass == 0;
            if (edge && d.edge < 0) continue;
            for (int i = 0; i < PARTS.length; i++) {
                float[] p = PARTS[i];
                float turn = i == 0 ? d.legs : i == 1 ? -d.legs : i == 3 ? d.left : i == 4 ? d.right : 0, g = edge ? d.wide : 0;
                boolean own = !edge && d.paper < 0, thin = own && slim && (i == 3 || i == 4);
                float w = thin ? 3 : p[2], px = thin ? Math.signum(p[0]) * 5.5F : p[0];
                float[] at = new float[13];
                float cp = (float) Math.cos(turn), sp = sin(turn), cl = (float) Math.cos(d.lean), sl = sin(d.lean), u = h / 32;
                for (int q = 0; q < 4; q++) {
                    float lx = q == 1 || q == 2 ? w / 2 + g : -w / 2 - g, ly = q > 1 ? p[3] + g : -g;
                    float ax = (px + lx * cp - ly * sp) * u * d.open, ay = (p[1] + lx * sp + ly * cp) * u;
                    at[q * 2] = x + ax * cl - ay * sl; at[q * 2 + 1] = y + ax * sl + ay * cl;
                }
                if (own) {
                    at[12] = d.alpha; at[10] = w; at[11] = p[3];
                    for (int layer = 0; layer < 2; layer++) { float[] over = at.clone(); over[8] = p[4 + layer * 2]; over[9] = p[5 + layer * 2]; this.own.add(over); }
                } else quad(at, edge ? d.edge : d.paper, d.alpha);
            }
        }
    }
    private void quad(float[] p, int rgb, float a) {
        out.color(rgb);
        out.tri(p[0], p[1], a, p[2], p[3], a, p[4], p[5], a);
        out.tri(p[0], p[1], a, p[4], p[5], a, p[6], p[7], a);
    }
    /** Everything so far goes on the screen: the paper first, then whoever is in their own skin. */
    private void flush() {
        out.finish(false);
        out = new Light(pose);
        if (own.isEmpty()) return;
        BufferBuilder skins = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (float[] p : own) for (int q = 0; q < 4; q++)
            skins.addVertex(pose, p[q * 2], p[q * 2 + 1], 0).setUv((p[8] + (q == 1 || q == 2 ? p[10] : 0)) / 64, (p[9] + (q > 1 ? p[11] : 0)) / 64).setColor(1, 1, 1, p[12]);
        own.clear();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, skin.texture());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferUploader.drawWithShader(skins.buildOrThrow());
        RenderSystem.enableCull();
    }
    /** A pleated fan round x, y: {@code open} opens it, {@code shut} folds it away. */
    private void fan(float x, float y, float r, float open, float shut, int face, int back) {
        if (open <= 0 || shut >= 1) return;
        int pleats = 28;
        float k = snap(open), span = TAU * Math.clamp(k, 0, 1) * (1 - shut), from = -HALF_PI - span / 2, wide = r * (.4F + .6F * k);
        for (int i = 0; i < pleats; i++) {
            float a0 = from + span * i / pleats, a1 = from + span * (i + 1) / pleats, r0 = i % 2 == 0 ? .94F : 1, r1 = i % 2 == 0 ? 1 : .94F;
            float x0 = (float) Math.cos(a0) * wide, y0 = sin(a0) * wide, x1 = (float) Math.cos(a1) * wide, y1 = sin(a1) * wide;
            quad(new float[]{x + x0 * .2F, y + y0 * .2F, x + x0 * r0, y + y0 * r0, x + x1 * r1, y + y1 * r1, x + x1 * .2F, y + y1 * .2F}, i % 2 == 0 ? face : back, .95F);
        }
    }

    // ---- The crowd in the dark

    private void dark() {
        float h = Math.max(9, c.r * .105F);
        for (Dim m : crowd) {
            float late = .08F + .42F * m.far;
            float[] q = aim(late);
            float near = (float) Math.pow(Math.max(0, 1 - Math.hypot(q[1] - m.x, q[2] - m.y + h * .5F) / (c.r * .62F)), 1.5);
            doll(m.x, m.y, h * m.size, pointing(new Doll().paper(mix(0x2A2519, 0xBAB270, near)).alpha(.34F + .2F * Math.clamp(m.far - .6F, 0, 1) + .3F * near), m.x, m.y - h * .7F, late));
        }
        // And the dark lies over them where the tree is.
        shade(0, .82F, .2F, .82F); shade(.2F, .82F, .9F, .55F); shade(.9F, .55F, 1.25F, 0);
    }
    /** A ring of dark round the middle, {@code r0} to {@code r1} of the way out. */
    private void shade(float r0, float a0, float r1, float a1) {
        out.color(DARK);
        for (int i = 0; i < 40; i++) {
            float x0 = (float) Math.cos(i * TAU / 40) * c.rx, y0 = sin(i * TAU / 40) * c.ry, x1 = (float) Math.cos((i + 1) * TAU / 40) * c.rx, y1 = sin((i + 1) * TAU / 40) * c.ry;
            out.tri(c.cx + x0 * r0, c.cy + y0 * r0, a0, c.cx + x0 * r1, c.cy + y0 * r1, a1, c.cx + x1 * r1, c.cy + y1 * r1, a1);
            if (r0 > 0) out.tri(c.cx + x0 * r0, c.cy + y0 * r0, a0, c.cx + x1 * r1, c.cy + y1 * r1, a1, c.cx + x1 * r0, c.cy + y1 * r0, a0);
        }
    }

    // ---- A branch is a row of paper people

    private void branch(int b, boolean opened) {
        boolean side = CompassTree.side(b), home = b == HOMEWARD;
        float from = c.r * .13F, end = (side ? c.rx : c.ry) + c.r * .05F, lit = from + (REACH[b] - from) * unfolded(), h = c.r * (b == CROWD ? .074F : .094F);
        float step = h * (b == CROWD ? .74F : b == ELSEWHERE ? 1.03F : .86F), arm = hands(step, h), walked = home ? t * .55F : 0, flow = walked - Mth.floor(walked);
        for (int i = 0; from + (i - flow) * step < end; i++) {
            float r = from + (home ? i + 1 - flow : i) * step;
            if (r > end) break;
            float on = Math.clamp((lit - r) / step, 0, 1), dim = Math.clamp((r - from) / (step * .5F), 0, 1) * Math.clamp((end - r) / step, 0, 1);
            int who = home ? i + Mth.floor(walked) : i;
            boolean live = on > 0;
            int paper = live ? Math.floorMod(who, 2) == 1 ? BACK[b] : FACE[b] : CREAM;
            // The first of a row waits half a step out, so nobody stands in the middle with you.
            float a = (live ? 1 : opened ? .11F : .05F) * dim, k = live ? snap(on) : 1;
            switch (b) {
                case IN_STEP -> doll(c.cx + r, c.cy + h * .5F, h, new Doll().paper(paper).alpha(a).open(k).arms(-arm, arm).legs(live ? .38F * Math.max(0, sin(t * 5)) : 0));
                case HOMEWARD -> {
                    float stride = sin(t * 3.5F + who * HALF_PI);
                    doll(c.cx - r, c.cy + h * .5F - (live ? Math.abs(stride) * h * .05F : 0), h, new Doll().paper(paper).alpha(a).open(k).arms(-arm, arm).legs(live ? .3F * stride : 0));
                }
                // Up and down there are two ropes of them, one either side of the skills: hanging by the ankles, or on each other's shoulders.
                case ELSEWHERE -> {
                    for (int q = -1; q < 2; q += 2) {
                        float share = r / c.r, w = t * .9F - share * 2.2F + q * .4F, sway = c.r * .048F * sin(w) * (float) Math.pow(share, 1.3);
                        doll(c.cx + q * c.r * .085F + sway, c.cy + r + h * .62F, h, new Doll().paper(paper).alpha(a).open(k).arms(CompassTree.TAU / 2 + .1F, CompassTree.TAU / 2 - .1F).lean(-.12F * (float) Math.cos(w) * share));
                    }
                }
                default -> {
                    for (int q = -1; q < 2; q += 2) {
                        float up = .25F * Math.max(0, sin(t * 2.2F - i * .7F));
                        doll(c.cx + q * c.r * .085F + c.r * .002F * sin(t * 1.3F + i) * i, c.cy - r + h * .45F, h, new Doll().paper(paper).alpha(a).open(k).arms(q > 0 ? -2.1F - up : -.25F, q < 0 ? 2.1F + up : .25F));
                    }
                }
            }
        }
    }

    // ---- You, and the rest of you folded in behind

    private void middle(int level) {
        float h = c.r * .185F, e = sinceFold(), feet = c.cy + h * .5F, back = e < HOME ? e / HOME : 0;
        float land = e >= HOME - .05F && e < HOME + .45F ? 1 - (e - HOME + .05F) / .5F : 0, hop = e >= HOME && e < HOME + .3F ? sin((float) Math.PI * (e - HOME) / .3F) * h * .12F : 0;
        int pages = level >= 30 ? 4 : level >= 20 ? 3 : level >= 10 ? 2 : 1;
        out.blob(c.cx, c.cy, c.r * .2F, c.r * .2F, DARK, .95F);
        if (land > 0) fan(c.cx, c.cy, c.r * .21F * (1.25F - .25F * land), 1 - (land - .7F) / .3F, Math.clamp(1 - land * 1.6F, 0, 1), CORAL, CORAL_DARK);
        for (int i = pages; i > 0; i--) {
            int out = (i + 1) / 2;
            float off = out * h * .25F * (1 + .12F * sin(t * 1.4F + i)) * (i % 2 == 1 ? 1 : -1) * (1 - back * .8F);
            doll(c.cx + off, feet - hop * .5F - out * h * .03F, h * (1 - .05F * out), pointing(new Doll().edge(CREAM, .75F), c.cx, c.cy - h * .2F, i * .09F));
            flush();
        }
        doll(c.cx, feet - hop, h, pointing(new Doll().edge(land > 0 || back > .7F ? CORAL : CREAM, land > 0 ? 1.3F : .75F), c.cx, c.cy - h * .2F, 0));
        flush();
    }

    // ---- A skill is you, or paper that isn't yet

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean has = is == State.LEARNED && since(p) > OUT, ready = is == State.READY || is == State.LEARNED && !has;
        int b = n.branch();
        float tall = c.unit() * 2.5F, x = p.x(), y = p.y(), far = (float) Math.hypot(x - c.cx, y - c.cy) / c.r, late = .05F + .35F * far, pulse = .55F + .45F * sin(t * 3 + far * 9), e = sinceFold();
        // Fold in, and whoever is out there folds in too.
        float k = !has || e > WHOLE + .3F ? 1 : e < HOME ? Math.clamp(((1 - e / HOME * (e / HOME)) * 1.9F - far) * 6 + 1, 0, 1) : Math.clamp((unfolded() * 2 - far) * 5, 0, 1);
        if (has && e < WHOLE + .3F) k = snap(k);
        out.blob(x, y, tall * .9F, tall * .9F, DARK, .55F);
        if (picked) out.blob(x, y, tall * 1.5F, tall * 1.5F, FACE[b], .42F); else if (has) out.blob(x, y, tall * 1.15F, tall * 1.15F, FACE[b], .2F * k);
        Look look = new Look(has ? -1 : ready ? mix(CREAM_DARK, CREAM, pulse) : is == State.WAITING ? 0x4A453A : 0x3B372E, has ? CREAM : ready ? mix(BACK[b], FACE[b], pulse) : -1, k);
        Place twin = n.evolution() ? c.places().stream().filter(o -> o.node().id().equals(n.rival())).findFirst().orElse(null) : null;
        if (n.signature()) {
            float s = tall * .82F, apart = s * .84F, arm = hands(apart, s);
            for (int i : new int[]{-1, 1, 0}) one(x + i * apart, y + s * .5F, s, look, d -> d.arms(-arm, arm).legs(has ? .35F * Math.max(0, sin(t * 5)) : 0));
        } else if (n.capstone()) {
            float s = tall * .72F, foot = y + s * .88F;
            one(x, foot - s * .75F, s, look, d -> { if (has) pointing(d, x, y, late); else d.arms(-2.2F, 2.2F); });
            for (int i = -1; i < 2; i += 2) { int q = i; one(x + i * s * .3F, foot, s, look, d -> d.arms(q > 0 ? -.5F : 0, q < 0 ? .5F : 0)); }
        } else if (n.active()) one(x, y + tall * .5F, tall, look, d -> { if (has) pointing(d, x, y, late); else d.arms(-1.9F, 0); });
        // The two of an evolution each hold out a hand to the other: a build has one of them.
        else if (twin != null) { float dx = twin.x() - x, turn = turned(dx, twin.y() - y); one(x, y + tall * .5F, tall, look, d -> d.arms(dx > 0 ? turn : 0, dx > 0 ? 0 : turn)); }
        else one(x, y + tall * .5F, tall, look, d -> d.arms(-.12F, .12F));
    }
    private record Look(int paper, int edge, float open) {}
    private void one(float x, float y, float h, Look look, java.util.function.Consumer<Doll> held) {
        Doll dark = new Doll().paper(DARK).edge(DARK, 3.4F).open(look.open), d = new Doll().paper(look.paper).edge(look.edge, look.paper < 0 ? 1.3F : 1.5F).open(look.open);
        held.accept(dark); held.accept(d);
        doll(x, y, h, dark); doll(x, y, h, d);
    }

    // ---- Learning a skill sends one of you out there

    private void run(Place p, float e) {
        if (e > 2) return;
        float tall = c.unit() * 2.5F, from = c.r * .12F, x = p.x() - c.cx, y = p.y() - c.cy, far = (float) Math.hypot(x, y), dx = x / far, dy = y / far, len = far - from, s = len * Math.min(1, e / OUT);
        int prints = Math.max(3, Math.round(len / (c.r * .045F)));
        for (int i = 0; i < prints && e < OUT + .5F; i++) {
            float u = (i + .5F) / prints, a = Math.clamp((e / OUT * 1.5F - u) * 8, 0, 1) * (1 - Math.clamp((e - OUT * .5F - u * OUT) / .35F, 0, 1)), w = c.r * .011F, off = (i % 2 == 0 ? -1 : 1) * w * 1.1F;
            if (a <= 0) continue;
            float px = c.cx + dx * (from + len * u) - dy * off, py = c.cy + dy * (from + len * u) + dx * off + tall * .4F, lx = dx * w * .9F, ly = dy * w * .9F, nx = -dy * w * .5F, ny = dx * w * .5F;
            quad(new float[]{px - lx - nx, py - ly - ny, px + lx - nx, py + ly - ny, px + lx + nx, py + ly + ny, px - lx + nx, py - ly + ny}, CITRON, .9F * a);
        }
        if (e < OUT) {
            float stride = sin(e * 34);
            doll(c.cx + dx * (from + s), c.cy + dy * (from + s) + tall * .5F - Math.abs(stride) * tall * .12F, tall, new Doll().edge(CITRON, 1.3F).legs(.7F * stride).arms(.8F * stride, .8F * stride).lean(.16F * dx));
        } else fan(p.x(), p.y(), tall * 1.25F, (e - OUT) / .18F, Math.clamp((e - OUT - .4F) / .35F, 0, 1), FACE[p.node().branch()], BACK[p.node().branch()]);
    }
}
