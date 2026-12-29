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
import java.util.Comparator;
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
 * Telepathy's skill tree, drawn as {@code tools/effect-sketches/telepathy-rework-tree.html} settled it: a crowd at night, from above, all
 * minding their own business, and every skill something somebody's thinking. Its idea is the power's own: press yourself, in the middle, and
 * everything you've learned comes out of their heads, goes round yours, and goes home with somebody else. For a while they've all got the
 * wrong one, and then they remember.
 */
final class TelepathyCompass {
    private static final int WHITE = 0xFFFFFF, LILAC = 0xB7A2F2, LAMP = 0xFFDC9C, HEAD = 0x1C1340, NIGHT = 0x090810, IDLE = 0x78709E, SKIN = 0xAA7A5E;
    private static final int[] COAT = {0x3A2C42, 0x28364E, 0x423030, 0x2C3E3C, 0x363256}, HAIR = {0x22181A, 0x30241C, 0x1A1622, 0x3E3228};
    /** Seconds one takes to come, to go round, and to go home with somebody; when they all remember, and when it's over. */
    private static final float IN = .75F, HOLD = 1.9F, OUT = .75F, WEAR = 4.4F, DONE = 5.4F;
    private static final float PI = (float) Math.PI;

    /** What each skill looks like when somebody's thinking it. */
    private enum Pic { STRINGS, LINK, GET, RUN, EAT, WAIT, FOLLOW, ANY, OUCH, SLEEP, TUNE, COME, DOOR, COIN, CHEST, BOLT, LOOK }
    private static final Map<String, Pic> THINKS = Map.ofEntries(Map.entry("0_0", Pic.FOLLOW), Map.entry("0_1", Pic.COME), Map.entry("persuasion", Pic.COIN),
            Map.entry("clean_sweep", Pic.GET), Map.entry("carbon_copy", Pic.LOOK), Map.entry("catching", Pic.RUN), Map.entry("fixed_idea", Pic.GET), Map.entry("puppeteer", Pic.STRINGS),
            Map.entry("two_hats", Pic.STRINGS), Map.entry("old_habits", Pic.EAT), Map.entry("own_worst_enemy", Pic.OUCH), Map.entry("edens_voice", Pic.TUNE), Map.entry("1_0", Pic.WAIT),
            Map.entry("1_1", Pic.TUNE), Map.entry("memory_walk", Pic.FOLLOW), Map.entry("skim", Pic.WAIT), Map.entry("between_the_lines", Pic.BOLT), Map.entry("1_2", Pic.LOOK),
            Map.entry("saw_it_coming", Pic.BOLT), Map.entry("tip_of_the_tongue", Pic.CHEST), Map.entry("dreamweaver", Pic.SLEEP), Map.entry("2_0", Pic.COME), Map.entry("daydream", Pic.SLEEP),
            Map.entry("hive_link", Pic.LINK), Map.entry("common_knowledge", Pic.WAIT), Map.entry("penny_for_them", Pic.COIN), Map.entry("chain_of_thought", Pic.LINK), Map.entry("look_out", Pic.ANY),
            Map.entry("2_2", Pic.OUCH), Map.entry("mind_network", Pic.DOOR));

    /** Somebody in the crowd. */
    private record One(float x, float y, float turn, int coat, int hair, float a) {}
    /** One line of a picture: points across it, -1 to 1 and up, and how thick. */
    private record Line(float w, float... xy) {}
    /** Whose thought goes where: which it is of how many, who has it after, whose this one gets, and when it sets off. */
    private record Swap(int i, int of, Place to, Place from, float at) {}
    private record Thinks(Place whose, float k, float fresh) {}
    private record Air(float x, float y, float k) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<One> CROWD = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final Map<String, Swap> SWAPS = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99;
    private static boolean pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private TelepathyCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) struck = -99;
        TelepathyCompass p = new TelepathyCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.night();
        for (int b = 0; b < 3; b++) p.trail(b);
        for (Place at : c.places()) p.spur(at);
        p.middle(level);
        for (Place at : c.places()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        for (Place at : c.places()) p.flying(at);
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Take, and give: whatever you've learned goes home with somebody else. */
    static void take() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The crowd

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    private float end(int b) {
        float end = c.r * .13F;
        for (Place p : c.places()) if (p.node().branch() == b) end = Math.max(end, (p.x() - c.cx) * cos(BEARING[b]) + (p.y() - c.cy) * sin(BEARING[b]));
        return end;
    }
    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        CROWD.clear(); GLOW.clear(); SWAPS.clear(); struck = -99;
        float s = body();
        for (int i = 0; i < 420; i++) {
            int col = i % 28, row = i / 28;
            float x = c.left + (col + .5F + (row % 2 == 1 ? .5F : 0) + .5F * (hash(i + .1F) - .5F)) / 28 * c.width * 1.02F, y = c.top + (row + .5F + .5F * (hash(i + 700.2F) - .5F)) / 15 * c.height;
            float dx = x - c.cx, dy = y - c.cy, d = (float) Math.hypot(dx, dy);
            if (d < c.r * .27F || hash(i * 5.3F) < .2F || x - s < c.left + 1 || x + s > c.left + c.width - 1 || y - s < c.top + 1 || y + s > c.top + c.height - 1) continue;
            boolean taken = false;
            for (Place p : c.places()) taken |= Math.hypot(p.x() - x, p.y() - y) < scale(p) * 1.6F + s * 1.2F;
            for (int b = 0; b < 3; b++) {
                float al = dx * cos(BEARING[b]) + dy * sin(BEARING[b]), off = Math.abs(-dx * sin(BEARING[b]) + dy * cos(BEARING[b]));
                taken |= al > 0 && al < end(b) * 1.1F && off < c.r * .075F;
            }
            // Nobody stands on anybody's name.
            for (CompassLabels.Label n : c.names()) { CompassLabels.Box q = n.box(); taken |= x + s > q.x() && x - s < q.x() + q.w() && y + s > q.y() && y - s < q.y() + q.h(); }
            if (!taken) CROWD.add(new One(x, y, hash(i * 3.1F) * TAU, COAT[i % 5], HAIR[i % 4], .85F * (1 - .75F * smooth(c.r * .5F, c.r * 1.6F, d))));
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    /** How wide half of one of them is. */
    private float body() { return c.r * .032F; }
    private void night() {
        solid.color(NIGHT); rect(c.left, c.top, c.left + c.width, c.top + c.height);
        solid.blob(c.cx, c.cy, c.r * 1.75F, c.r * 1.35F, 0x18142E, 1);
        solid.blob(c.cx, c.cy, c.r * .95F, c.r * .75F, 0x2E2654, .9F);
        float s = body();
        for (One o : CROWD) {
            disc(o.x + s * .1F, o.y + s * .12F, s * .95F, NIGHT, .5F * o.a);
            box(o.x, o.y, s * .88F, s * .36F, o.turn, o.coat, o.a);
            box(o.x, o.y, s * .41F, s * .41F, o.turn, o.hair, o.a);
        }
    }
    private void rect(float x0, float y0, float x1, float y1) { solid.tri(x0, y0, 1, x0, y1, 1, x1, y1, 1); solid.tri(x0, y0, 1, x1, y1, 1, x1, y0, 1); }

    private float px(int b, float r, float o) { return c.cx + cos(BEARING[b]) * r - sin(BEARING[b]) * o; }
    private float py(int b, float r, float o) { return c.cy + sin(BEARING[b]) * r + cos(BEARING[b]) * o; }

    /** What each branch goes along: strings, dots over the ground, or a thread with words in it. */
    private void trail(int b) {
        run(b, end(b), IDLE, .4F, false);
        run(b, FRONT[b], LILAC, .9F, true);
    }
    private void run(int b, float to, int rgb, float a, boolean live) {
        float r0 = c.r * .14F, w = calm ? 0 : now;
        if (to < r0 + 4) return;
        if (b == 0) for (float o : new float[] {-.024F, -.008F, .008F, .024F}) {
            float hx = 0, hy = 0;
            for (int i = 0; i <= 30; i++) {
                float r = Mth.lerp(i / 30F, r0, to), off = c.r * o * (1 + .12F * sin(r / c.r * 20 - w * 3 % TAU + o * 90)), x = px(b, r, off), y = py(b, r, off);
                if (i > 0) line(hx, hy, x, y, 1.2F * z, rgb, a);
                hx = x; hy = y;
            }
        } else if (b == 1) {
            float gap = c.r * .036F; int n = (int) ((to - r0) / gap);
            for (int i = 0; i < n; i++) { float r = r0 + gap * (i + (live ? w * .9F % 1 : 0)); disc(px(b, r, 0), py(b, r, 0), c.r * .0085F, rgb, a); }
        } else {
            for (int q = -1; q <= 1; q += 2) {
                float hx = 0, hy = 0;
                for (int i = 0; i <= 60; i++) {
                    float r = Mth.lerp(i / 60F, r0, to), off = q * c.r * .017F * sin(r / c.r * 24 - w * 1.6F % TAU), x = px(b, r, off), y = py(b, r, off);
                    if (i > 0) line(hx, hy, x, y, 1.7F * z, rgb, a);
                    hx = x; hy = y;
                }
            }
            if (live) for (int i = 0; i < 5; i++) {
                float r = Mth.lerp((i / 5F + w * .09F) % 1, r0, to), off = c.r * .017F * sin(r / c.r * 24 - w * 1.6F % TAU);
                disc(px(b, r, off), py(b, r, off), c.r * .009F, i % 2 == 1 ? LAMP : WHITE, .95F);
            }
        }
    }
    /** What ties a node to its branch. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float x = c.cx + ca * r, y = c.cy + sa * r;
        // Not through anybody's name: it stops at one side of it, and goes on from the other.
        int parts = Math.max(6, (int) (Math.abs(o) / 3));
        for (int i = 0; i < parts; i++) {
            float k0 = i / (float) parts, k1 = (i + 1F) / parts, x0 = Mth.lerp(k0, x, p.x()), y0 = Mth.lerp(k0, y, p.y()), x1 = Mth.lerp(k1, x, p.x()), y1 = Mth.lerp(k1, y, p.y());
            if (named((x0 + x1) / 2, (y0 + y1) / 2)) continue;
            line(x0, y0, x1, y1, 1.2F * z, IDLE, .45F);
            if (l >= k1 - .001F) line(x0, y0, x1, y1, 1.7F * z, LILAC, .85F);
        }
    }
    private boolean named(float x, float y) {
        for (CompassLabels.Label n : c.names()) { CompassLabels.Box b = n.box(); if (x > b.x() - 2 && x < b.x() + b.w() + 2 && y > b.y() - 1 && y < b.y() + b.h() + 1) return true; }
        return false;
    }

    // ---- What's going on

    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    private float scale(Place p) { return c.unit() * size(p.node()) * 1.12F; }
    private void step(float dt, Set<String> learned) {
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
        if (pressed) { pressed = false; struck = now; swap(); }
    }
    /** Everybody's goes to whoever is a third of the way round from them. */
    private void swap() {
        SWAPS.clear();
        List<Place> all = new ArrayList<>(c.places().stream().filter(p -> lit(p) > .5F).toList());
        all.sort(Comparator.comparing((Place p) -> Math.atan2(p.y() - c.cy, p.x() - c.cx)));
        int m = all.size(), step = Math.max(1, m / 3);
        for (int i = 0; i < m; i++) SWAPS.put(all.get(i).node().id(), new Swap(i, m, all.get((i + step) % m), all.get((i - step + m) % m), .5F * i / m));
    }
    private float e() { return now - struck; }
    private boolean on() { return !calm && !SWAPS.isEmpty() && e() >= 0 && e() < DONE; }
    /** What's in this one's head at the moment: whose it is (null for nothing at all), how much of it's there, how new it is. */
    private Thinks thinks(Place p) {
        Swap g = SWAPS.get(p.node().id());
        if (!on() || g == null || e() < g.at) return new Thinks(p, 1, 0);
        float land = SWAPS.get(g.from.node().id()).at + HOLD + OUT;
        if (e() < land) return new Thinks(null, 1, 0);
        if (e() < WEAR) return new Thinks(g.from, 1, 1 - smooth(land, land + .9F, e()));
        float u = (e() - WEAR) / (DONE - WEAR);
        return u < .5F ? new Thinks(g.from, 1 - 2 * u, 0) : new Thinks(p, 2 * u - 1, 0);
    }
    /** One in the air: on its way to you, going round, or on its way home. Null if it isn't. */
    private Air air(Place p) {
        Swap g = SWAPS.get(p.node().id());
        if (!on() || g == null || e() < g.at || e() > g.at + HOLD + OUT) return null;
        float a = g.i / (float) g.of * TAU + e() * 2.1F, r = c.r * (.17F + .05F * (g.i % 2)), x = c.cx + cos(a) * r, y = c.cy + sin(a) * r * .92F, q = e() - g.at;
        if (q < IN) { float u = smooth(0, 1, q / IN); return new Air(Mth.lerp(u, p.x(), x), Mth.lerp(u, p.y(), y), q / IN); }
        if (q < HOLD) return new Air(x, y, 1);
        float u = smooth(0, 1, (q - HOLD) / OUT);
        return new Air(Mth.lerp(u, x, g.to.x()), Mth.lerp(u, y, g.to.y()), 1);
    }
    private void flying(Place p) {
        Air at = air(p);
        if (at != null) carried(pic(p), at.x, at.y, scale(p) * (.95F - .25F * at.k));
    }

    // ---- The pictures

    private static Pic pic(Place p) { return THINKS.getOrDefault(p.node().id().substring("telepathy_".length()), Pic.ANY); }
    private static Line arc(float w, float x, float y, float r, float from, float to, int m, float flat) {
        float[] out = new float[2 * m + 2];
        for (int i = 0; i <= m; i++) { float g = Mth.lerp(i / (float) m, from, to); out[2 * i] = x + cos(g) * r; out[2 * i + 1] = y + sin(g) * r * flat; }
        return new Line(w, out);
    }
    private static Line zig(float y, float h) {
        float[] out = new float[18];
        for (int i = 0; i < 9; i++) { out[2 * i] = -.52F + 1.04F * i / 8; out[2 * i + 1] = y + (i % 2 == 1 ? h : 0); }
        return new Line(.1F, out);
    }
    private static Line leg(float q) {
        float a = .95F * sin(q), b = a - .55F - .55F * cos(q), kx = .05F + .32F * sin(a), ky = .1F - .32F * cos(a);
        return new Line(.12F, .05F, .1F, kx, ky, kx + .32F * sin(b), ky - .32F * cos(b));
    }
    /** {@code t}: twentieths of a second, never so many that they lose their place. */
    private static List<Line> lines(Pic pic, float t) {
        List<Line> l = new ArrayList<>();
        switch (pic) {
            case STRINGS -> {
                float s = .05F * sin(t * .1F);
                l.add(new Line(.12F, -.46F, .46F, .46F, .46F));
                for (int i = 0; i < 4; i++) { float x = -.4F + .267F * i; l.add(new Line(.05F, x, .44F, x * .8F + s * (i % 2 == 1 ? 1 : -1), -.12F)); }
                l.add(arc(.13F, 0, -.3F, .15F, 0, TAU, 12, 1));
            }
            case LINK -> { float d = .04F * sin(t * .15F); l.add(arc(.13F, -.42F, d, .17F, 0, TAU, 12, 1)); l.add(arc(.13F, .42F, -d, .17F, 0, TAU, 12, 1)); l.add(arc(.08F, 0, .28F, .42F, PI + .65F, TAU - .65F, 8, 1)); }
            case GET -> {
                float o = .1F + .2F * Math.abs(sin(t * .16F));
                l.add(zig(o, -.26F)); l.add(zig(-o - .02F, .26F));
                l.add(arc(.07F, 0, o, .52F, .12F, PI - .12F, 10, .55F)); l.add(arc(.07F, 0, -o - .02F, .52F, PI + .12F, TAU - .12F, 10, .55F));
            }
            case RUN -> {
                float s = t * .42F % TAU;
                l.add(leg(s)); l.add(leg(s + PI)); l.add(new Line(.17F, .05F, .1F, .17F, .42F)); l.add(arc(.15F, .27F, .6F, .05F, 0, TAU, 8, 1));
                l.add(new Line(.05F, -.62F, .35F, -.3F, .35F)); l.add(new Line(.05F, -.68F, .1F, -.4F, .1F));
            }
            case EAT -> {
                boolean bitten = (int) (t / 16) % 4 > 1;
                l.add(arc(.1F, 0, -.08F, .42F, bitten ? .75F : HALF_PI - 6.2F, bitten ? TAU - .45F : HALF_PI, 20, 1));
                if (bitten) l.add(new Line(.08F, .31F, .2F, .16F, .13F, .2F, -.02F, .1F, -.13F, .36F, -.27F));
                l.add(new Line(.08F, 0, .34F, .05F, .6F)); l.add(arc(.09F, .2F, .52F, .13F, PI, .1F, 6, .6F));
            }
            case WAIT -> {
                float o = Math.abs(sin(t * .045F)) > .12F ? 1 : .08F;
                l.add(arc(.09F, 0, -.32F, .66F, .6F, PI - .6F, 12, .95F * o + .02F)); l.add(arc(.09F, 0, .32F, .66F, PI + .6F, TAU - .6F, 12, .95F * o + .02F));
                if (o > .5F) l.add(arc(.17F, .12F * sin(t * .05F), 0, .1F, 0, TAU, 8, 1));
            }
            case FOLLOW -> { for (int i = 0; i < 4; i++) { float u = (t * .016F + i / 4F) % 1, x = -.6F + 1.2F * u, y = i % 2 == 1 ? .17F : -.17F; l.add(new Line(.19F * sin(u * PI) + .01F, x - .1F, y, x + .1F, y)); } }
            case ANY -> {
                float u = t % 40 / 40, x = .38F - .2F * u, y = .62F - .16F * u;
                l.add(arc(.34F, -.08F, -.14F, .24F, 0, TAU, 16, 1)); l.add(new Line(.07F, .1F, .16F, .2F, .34F, x, y));
                for (int i = 0; i < 4; i++) { float g = i * PI / 4 + t * .3F % TAU; l.add(new Line(.045F, x - .15F * cos(g), y - .15F * sin(g), x + .15F * cos(g), y + .15F * sin(g))); }
            }
            case OUCH -> {
                float[] p = new float[34];
                for (int i = 0; i <= 16; i++) { float g = i / 16F * TAU + .1F, r = i % 2 == 1 ? .26F : .56F + .05F * sin(t * .5F % TAU); p[2 * i] = cos(g) * r; p[2 * i + 1] = sin(g) * r; }
                l.add(new Line(.1F, p));
            }
            case SLEEP -> { for (int i = 0; i < 3; i++) { float u = (t * .012F + i / 3F) % 1, s = .1F + .16F * u, x = -.35F + .65F * u, y = -.38F + .8F * u; l.add(new Line(.085F * sin(u * PI) + .004F, x - s, y + s, x + s, y + s, x - s, y - s, x + s, y - s)); } }
            case TUNE -> {
                float y = .07F * sin(t * .3F % TAU);
                l.add(arc(.17F, -.28F, -.32F + y, .09F, 0, TAU, 8, 1)); l.add(arc(.17F, .24F, -.22F + y, .09F, 0, TAU, 8, 1));
                l.add(new Line(.09F, -.12F, -.3F + y, -.12F, .36F + y, .4F, .48F + y, .4F, -.2F + y));
            }
            case COME -> { float d = .09F * sin(t * .25F % TAU); l.add(new Line(.12F, 0, .5F + d, 0, -.4F + d)); l.add(new Line(.12F, -.3F, -.1F + d, 0, -.42F + d, .3F, -.1F + d)); }
            case DOOR -> { l.add(new Line(.1F, -.42F, -.42F, -.42F, .12F, 0, .5F, .42F, .12F, .42F, -.42F, -.42F, -.42F)); l.add(new Line(.2F, 0, -.4F, 0, -.1F)); }
            case COIN -> { l.add(arc(.09F, 0, 0, .44F, 0, TAU, 20, 1)); l.add(new Line(.1F, 0, .26F, 0, -.26F)); l.add(new Line(.07F, -.14F, .14F, .14F, .14F)); }
            case CHEST -> { l.add(new Line(.1F, -.48F, -.36F, -.48F, .3F, .48F, .3F, .48F, -.36F, -.48F, -.36F)); l.add(new Line(.08F, -.48F, .04F, .48F, .04F)); l.add(new Line(.16F, 0, .12F, 0, -.1F)); }
            case BOLT -> l.add(new Line(.13F, .12F, .6F, -.24F, .02F, .1F, .04F, -.12F, -.6F));
            case LOOK -> { float y = .12F * sin(t * .15F); l.add(arc(.1F, -.22F + y, 0, .13F, 0, TAU, 10, 1)); l.add(arc(.1F, .22F + y, 0, .13F, 0, TAU, 10, 1)); }
        }
        return l;
    }
    /** @param still as nobody has thought it yet: it doesn't move */
    private void picture(Pic pic, float x, float y, float s, int rgb, float a, boolean still) {
        if (a <= .01F) return;
        for (Line l : lines(pic, still ? 30 : calm ? 30 : now * 20 % 8000)) {
            float w = Math.max(.8F, l.w * s * 1.2F);
            for (int i = 0; i + 3 < l.xy.length; i += 2) line(x + l.xy[i] * s, y - l.xy[i + 1] * s, x + l.xy[i + 2] * s, y - l.xy[i + 3] * s, w, rgb, a);
            // Where one stretch meets the next, only if it's thick enough to show a corner.
            if (w > 1.6F) for (int i = 0; i + 1 < l.xy.length; i += 2) disc(x + l.xy[i] * s, y - l.xy[i + 1] * s, w * .5F, rgb, a);
        }
    }
    /** One of your own, in the air. */
    private void carried(Pic pic, float x, float y, float s) {
        light.blob(x, y, s * 2.2F, s * 2.2F, LAMP, .3F);
        disc(x, y, s, HEAD, .95F);
        ring(x, y, s, Math.max(1, s * .12F), LAMP, 1);
        picture(pic, x, y, s * .95F, mix(LAMP, WHITE, .2F), 1, false);
    }

    // ---- A skill: a head, and what's in it

    /** The edge of one: whole, or, for an evolution, with a flat side to the one you didn't pick. */
    private float[] edge(Place p, float s) {
        Place other = null;
        if (p.node().evolution()) {
            float best = 1e9F;
            for (Place o : c.places()) if (o != p && o.node().evolution() && o.node().branch() == p.node().branch()) { float d = (float) Math.hypot(o.x() - p.x(), o.y() - p.y()); if (d < best) { best = d; other = o; } }
        }
        int n = 28;
        float from = 0, to = TAU;
        if (other != null) { float a = (float) Math.atan2(other.y() - p.y(), other.x() - p.x()); from = a + .72F; to = a - .72F + TAU; }
        float[] out = new float[2 * n + 2];
        for (int i = 0; i <= n; i++) { float g = Mth.lerp(i / (float) n, from, to); out[2 * i] = p.x() + cos(g) * s; out[2 * i + 1] = p.y() + sin(g) * s; }
        return out;
    }
    private void outline(float[] e, float w, int rgb, float a, boolean dashed) {
        int n = e.length / 2;
        for (int i = 0; i < n; i++) { int j = (i + 1) % n; if (!dashed || i % 3 != 2) line(e[2 * i], e[2 * i + 1], e[2 * j], e[2 * j + 1], w, rgb, a); }
    }
    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, big = n.signature() || n.capstone();
        float l = lit(p), s = scale(p), x = p.x(), y = p.y();
        boolean has = l > .5F;
        Thinks in = has ? thinks(p) : new Thinks(p, 1, 0);
        // It's learned in the lamplight it came to you by, and then it's theirs again.
        int own = mix(big ? mix(LILAC, WHITE, .3F) : LILAC, LAMP, Math.max(in.fresh, 1 - Math.clamp((l - .3F) / .7F, 0, 1))), rim = has ? own : IDLE;
        float a = has ? .95F : .55F;
        if (picked) light.blob(x, y, s * 3.4F, s * 3.4F, own, .4F);
        else if (l > .05F) light.blob(x, y, s * 2.3F, s * 2.3F, own, (in.whose != null ? .28F : .08F) * l);
        disc(x, y, s * 1.3F, NIGHT, .7F);
        if (n.signature()) {
            // Strings, down to it.
            for (int i = 0; i < 4; i++) { float g = -HALF_PI + (i - 1.5F) * .42F; line(x + cos(g) * s, y + sin(g) * s, x + (i - 1.5F) * s * .55F, y - s * 1.75F, 1.1F * z, rim, a); }
            line(x - s * 1.05F, y - s * 1.75F, x + s * 1.05F, y - s * 1.75F, s * .16F, rim, a);
        }
        if (n.capstone()) for (int i = 0; i < 3; i++) {
            float g = i / 3F * TAU + (calm ? 0 : now * .8F % TAU), qx = x + cos(g) * s * 1.5F, qy = y + sin(g) * s * 1.5F;
            disc(qx, qy, s * .24F, HEAD, 1); ring(qx, qy, s * .24F, 1.3F * z, rim, a);
        }
        float[] e = edge(p, s);
        solid.color(HEAD);
        for (int i = 2; i + 3 < e.length; i += 2) solid.tri(e[0], e[1], .96F, e[i + 2], e[i + 3], .96F, e[i], e[i + 1], .96F);
        float w = Math.max(1.1F, s * .11F);
        if (has && in.whose != null) {
            outline(e, w, own, 1, false);
            picture(pic(in.whose), x, y, s * (.92F + .15F * in.fresh), mix(own, WHITE, .25F), in.k, false);
        } else {
            outline(e, w, has ? LILAC : IDLE, far ? .5F : .95F, true);
            // Nothing in there: it's trying to remember.
            if (has) for (int i = 0; i < 3; i++) disc(x + (i - 1) * s * .34F, y, s * .09F, LILAC, .35F + .6F * Math.clamp(sin(now * 5 % TAU - i * .8F), 0, 1));
            else picture(pic(p), x, y, s * .88F, IDLE, far ? .32F : .62F, true);
        }
        if (n.active()) ring(x, y, s * 1.24F, 1.2F * z, rim, a);
        // You could have this one now: it's nearly come to you.
        if (ready) for (int k = 0; k < 2; k++) { float u = calm ? .4F : (now * .45F + k * .5F + x * .01F) % 1; ring(x, y, s * (1.3F + .6F * u), 1.7F * z, LAMP, .9F * (1 - u)); }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float u = (now - r.at()) / .8F;
            if (u > 0 && u < 1) for (int i = 0; i < 3; i++) { float v = Math.clamp(u * 1.3F - i * .12F, 0, 1); disc(Mth.lerp(v, c.cx, x), Mth.lerp(v, c.cy, y), s * .18F * (1 - .25F * i), LAMP, 1 - u); }
        }
    }

    // ---- The middle: you from above, two fingers to your head, with as many going round it as you can carry

    private float unit, turn;
    private void middle(int level) {
        float r = unit = c.r * .105F, e = e(), b = on() ? smooth(0, .3F, e) * (1 - smooth(HOLD, HOLD + OUT, e)) : 0;
        solid.blob(c.cx, c.cy, r * 2.2F, r * 2.2F, mix(0x463878, LAMP, .35F * b), .95F);
        light.blob(c.cx, c.cy, r * 1.6F, r * 1.6F, mix(0x463878, LAMP, b), .3F + .3F * b);
        turn = calm ? 0 : .06F * sin(now * .6F % TAU);
        part(0, .06F, .92F, .34F, 0, 0x1E2230);
        part(.4F + .12F * b, -.12F - .1F * b, .17F, .46F, -.45F + .9F * b, SKIN);
        part(-.42F - .1F * b, .02F - .2F * b, .17F, .42F, .1F - .5F * b, SKIN);
        part(0, -.02F, .42F, .42F, 0, 0x4A3022);
        if (on() && e < HOLD + OUT + .6F) return;
        int k = level >= 20 ? 3 : level >= 10 ? 2 : 1;
        Pic[] mine = {Pic.GET, Pic.RUN, Pic.EAT};
        for (int i = 0; i < k; i++) { float a = i / (float) k * TAU + (calm ? .6F : now * .7F % TAU); carried(mine[i], c.cx + cos(a) * r * 1.08F, c.cy + sin(a) * r * 1.02F, r * .27F); }
    }
    private float gx(float x, float y) { return c.cx + (x * cos(turn) - y * sin(turn)) * unit; }
    private float gy(float x, float y) { return c.cy + (x * sin(turn) + y * cos(turn)) * unit; }
    /** One box of you, in lengths of the middle's own size, with a dark edge. */
    private void part(float x, float y, float w, float h, float turned, int rgb) {
        float u = w * unit / 2, v = h * unit / 2;
        box(gx(x, y), gy(x, y), u + .8F * z, v + .8F * z, turned + turn, NIGHT, .55F);
        box(gx(x, y), gy(x, y), u, v, turned + turn, rgb, 1);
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
        solid.color(rgb);
        for (int i = 0; i < n; i++) {
            float p = i / (float) n * TAU, q = (i + 1F) / n * TAU, in = r - w / 2, out = r + w / 2;
            float ax = x + cos(p) * in, ay = y + sin(p) * in, bx = x + cos(p) * out, by = y + sin(p) * out, dx = x + cos(q) * in, dy = y + sin(q) * in, ex = x + cos(q) * out, ey = y + sin(q) * out;
            solid.tri(ax, ay, a, bx, by, a, ex, ey, a); solid.tri(ax, ay, a, ex, ey, a, dx, dy, a);
        }
    }
    private void box(float x, float y, float w, float h, float turn, int rgb, float a) {
        float ca = cos(turn), sa = sin(turn), x0 = x - w * ca + h * sa, y0 = y - w * sa - h * ca, x1 = x + w * ca + h * sa, y1 = y + w * sa - h * ca, x2 = x + w * ca - h * sa, y2 = y + w * sa + h * ca, x3 = x - w * ca - h * sa, y3 = y - w * sa + h * ca;
        solid.color(rgb);
        solid.tri(x0, y0, a, x3, y3, a, x2, y2, a); solid.tri(x0, y0, a, x2, y2, a, x1, y1, a);
    }
}
