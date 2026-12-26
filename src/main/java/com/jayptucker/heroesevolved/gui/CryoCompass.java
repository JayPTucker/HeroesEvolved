package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.gui.CompassTree.Light;
import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import com.jayptucker.heroesevolved.gui.CompassTree.State;
import com.jayptucker.heroesevolved.cryo.CryoGeometry;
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
import static com.jayptucker.heroesevolved.gui.CompassTree.TAU;
import static com.jayptucker.heroesevolved.gui.CompassTree.hash;
import static com.jayptucker.heroesevolved.gui.CompassTree.sin;
import static com.jayptucker.heroesevolved.gui.CompassTree.size;

/**
 * Cryokinesis's skill tree, drawn as {@code tools/effect-sketches/cryokinesis-rework-tree.html} settled it: a lake frozen over at night,
 * with a pair of cuts from your blades out along every branch you have opened. Everything learned is a block of clear ice standing on it
 * with something still moving inside. Its idea is the power's own: press the middle and all of it breaks, the nearest first, and what was
 * in there goes on out the way it was going; press again and it is all caught.
 */
final class CryoCompass {
    private static final int RIME = 0xE9F6FB, ICE = 0x6FBFE0, DEEP = 0x2B7FA8, CORAL = 0xFF7259, HOT = 0xFFD0BC, NIGHT = 0x060B11, LAKE = 0x142838, SNOW = 0xBACCD8;
    /** How much of the tree the crack crosses in a second. */
    private static final float SPEED = 1.5F;

    /** A block of the lake: its corner, its ice, and whether it is under the snow on the bank. */
    private record Floe(float x, float y, int rgb, boolean bank, int seed) {}

    // One tree at a time is on screen, so what moves is kept here between frames, as the compass's own needle is.
    private static final List<Floe> GROUND = new ArrayList<>();
    private static final List<float[]> CRACKS = new ArrayList<>();
    private static final Map<String, Float> GLOW = new HashMap<>();
    private static final float[] FRONT = new float[3];
    private static String laid = "";
    private static float before, struck = -99, block;
    private static boolean gone, pressed;

    private final CompassTree c;
    private final Light solid, light;
    private final float now, z;
    private final boolean calm;

    private CryoCompass(CompassTree c, Matrix4f pose, float now) {
        this.c = c; this.now = now;
        calm = VisualComfort.reduceFlashing();
        z = Math.clamp(c.r / 170, .55F, 1.2F);
        solid = new Light(pose); light = Light.beside(pose);
    }

    static void draw(CompassTree c, GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over, String selected, float now, float mouseX, float mouseY) {
        if (now < before) { gone = false; struck = -99; }
        CryoCompass p = new CryoCompass(c, g.pose().last().pose(), now);
        p.layout();
        p.step(Math.clamp(now - before, 0, .05F), learned);
        before = now;
        p.ground();
        for (Place at : c.places()) p.spur(at);
        for (int b = 0; b < 3; b++) p.track(b);
        for (Place at : c.places().stream().sorted(Comparator.comparingDouble(Place::y)).toList()) p.node(at, state.apply(at.node()), at == over || at.node().id().equals(selected));
        p.middle(level, learned.size());
        p.solid.finish(false);
        p.light.finish(true);
    }

    static boolean onYou(CompassTree c, double x, double y) { return Math.hypot(x - c.cx, y - c.cy) < c.r * .125F; }
    /** Breathe out and it all breaks; breathe in and it is all caught again. */
    static void crack() { pressed = true; }

    private static float smooth(float a, float b, float v) { float k = Math.clamp((v - a) / (b - a), 0F, 1F); return k * k * (3 - 2 * k); }
    private static int mix(int a, int b, float k) {
        k = Math.clamp(k, 0F, 1F);
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }
    private static float cos(float a) { return (float) Math.cos(a); }

    // ---- The lake: blocks of dark ice, old cracks in them, and snow along the bank

    private float along(int b) { return CompassTree.side(b) ? c.rx : c.ry; }
    /** How far a skater has swung off the straight, this far out. */
    private float swing(int b, float r) { return sin((r / c.r - .1F) * 7.2F + BEARING[b]) * c.r * .02F * smooth(c.r * .1F, c.r * .26F, r); }
    private float[] on(int b, float r, float o) {
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), q = swing(b, r) + o;
        return new float[] {c.cx + ca * r - sa * q, c.cy + sa * r + ca * q};
    }
    /** A line along a branch, {@code o} off its middle. */
    private void cut(int b, float r0, float r1, float o, float w, int rgb, float a) {
        if (r1 <= r0 || a <= .01F) return;
        int n = Math.max(2, (int) Math.ceil((r1 - r0) / (c.r * .025F)));
        float[] l = on(b, r0, o);
        for (int i = 1; i <= n; i++) { float[] p = on(b, Mth.lerp(i / (float) n, r0, r1), o); line(l[0], l[1], p[0], p[1], w, rgb, a); l = p; }
    }
    private float end(int b) { return (float) c.places().stream().filter(p -> p.node().branch() == b).mapToDouble(p -> p.radius() * along(b)).max().orElse(c.r); }

    private void layout() {
        String key = c.left + "," + c.top + "," + c.width + "," + c.height;
        if (key.equals(laid)) return;
        laid = key;
        GROUND.clear(); GLOW.clear(); CRACKS.clear();
        block = Math.max(9, c.r * .086F);
        float ox = ((c.cx - c.left - block / 2) % block) - block, oy = ((c.cy - c.top - block / 2) % block) - block;
        for (int i = 0; ox + i * block < c.width; i++) for (int j = 0; oy + j * block < c.height; j++) {
            float x = c.left + ox + i * block, y = c.top + oy + j * block, v = hash(i * 3.1F + j * 17.3F), mx = x + block / 2, my = y + block / 2, d = Math.min(1, (float) Math.hypot(mx - c.cx, my - c.cy) / (c.r * 1.5F));
            float out = Math.max(Math.abs(mx - c.cx) / (c.width / 2F), Math.max((c.cy - my) / (c.cy - c.top), (my - c.cy) / (c.top + c.height - c.cy)));
            boolean bank = out > .955F - .05F * hash(i * 5.3F + j);
            GROUND.add(new Floe(x, y, bank ? mix(SNOW, NIGHT, .5F + .14F * v) : mix(mix(LAKE, DEEP, .1F + .16F * v), NIGHT, .2F + .45F * d), bank, i * 57 + j));
        }
        for (int i = 0; i < 9; i++) {
            float x = c.cx + (hash(i + .1F) - .5F) * c.width * .85F, y = c.top + hash(i + .2F) * c.height, a = hash(i + .3F) * TAU;
            for (int k = 0; k < 7; k++) {
                a += (hash(i * 7 + k + .7F) - .5F) * 1.3F;
                float nx = x + cos(a) * c.r * .05F, ny = y + sin(a) * c.r * .05F;
                if (inside(x, y) && inside(nx, ny)) CRACKS.add(new float[] {x, y, nx, ny});
                x = nx; y = ny;
            }
        }
        java.util.Arrays.fill(FRONT, -1);
    }
    private boolean inside(float x, float y) { return x > c.left + 1 && y > c.top + 1 && x < c.left + c.width - 1 && y < c.top + c.height - 1; }
    private void rect(float x0, float y0, float x1, float y1, int rgb, float a) {
        x0 = Math.max(x0, c.left); y0 = Math.max(y0, c.top); x1 = Math.min(x1, c.left + c.width); y1 = Math.min(y1, c.top + c.height);
        if (x1 <= x0 || y1 <= y0) return;
        solid.color(rgb);
        solid.tri(x0, y0, a, x0, y1, a, x1, y1, a); solid.tri(x0, y0, a, x1, y1, a, x1, y0, a);
    }
    private void ground() {
        rect(c.left, c.top, c.left + c.width, c.top + c.height, NIGHT, 1);
        float g = Math.max(.3F, block * .016F), px = block / 8;
        for (Floe t : GROUND) {
            rect(t.x + g, t.y + g, t.x + block - g, t.y + block - g, t.rgb, 1);
            // A glint across one corner of the clear ones, and a few flakes on the snowed ones.
            for (int k = 0; k < (t.bank ? 5 : 3); k++) {
                int i = (int) (hash(t.seed * 7 + (t.bank ? k : 0)) * 6), j = (int) (hash(t.seed * 5 + (t.bank ? k + .5F : 0)) * 6);
                float x = t.x + (t.bank ? i + 1 : i + k) * px, y = t.y + (t.bank ? j + 1 : j + 2 - k) * px;
                if (t.bank || hash(t.seed * 3.7F) < .3F) rect(x, y, x + px, y + px, mix(t.rgb, RIME, t.bank ? .25F : .1F), 1);
            }
        }
        for (float[] l : CRACKS) line(l[0], l[1], l[2], l[3], .8F * z, RIME, .1F);
        // Where each branch would go, before anybody has skated it.
        for (int b = 0; b < 3; b++) for (float r = c.r * .1F, far = end(b); r < far; r += c.r * .027F) cut(b, r, Math.min(far, r + c.r * .012F), 0, .8F * z, RIME, .22F);
    }

    // ---- What moves

    private float lit(Place p) { return GLOW.getOrDefault(p.node().id(), 0F); }
    private float scale(Place p) { return c.unit() * size(p.node()) * .82F; }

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
        if (pressed) { pressed = false; if (!learned.isEmpty()) { gone = !gone; struck = now; } }
        if (learned.isEmpty()) gone = false;
    }
    /** Since the crack got to somewhere this far out. */
    private float since(float x, float y) { return now - struck - (float) Math.hypot(x - c.cx, y - c.cy) / (c.r * SPEED) - .1F; }

    // ---- Ice

    private void line(float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        if (a <= .01F) return;
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(.01F, (float) Math.hypot(dx, dy)), sx = -dy / l * w * .5F, sy = dx / l * w * .5F, ex = dx / l * w * .25F, ey = dy / l * w * .25F;
        x0 -= ex; y0 -= ey; x1 += ex; y1 += ey;
        solid.color(rgb);
        solid.tri(x0 + sx, y0 + sy, a, x0 - sx, y0 - sy, a, x1 - sx, y1 - sy, a);
        solid.tri(x0 + sx, y0 + sy, a, x1 - sx, y1 - sy, a, x1 + sx, y1 + sy, a);
    }
    private void fill(float x, float y, float[][] p, float k, int rgb, float a) {
        solid.color(rgb);
        for (int i = 0; i < p.length; i++) { float[] q = p[i], r = p[(i + 1) % p.length]; solid.tri(x, y, a, x + q[0] * k, y + q[1] * k, a, x + r[0] * k, y + r[1] * k, a); }
    }
    private void edge(float x, float y, float[][] p, float k, float w, int rgb, float a) {
        for (int i = 0; i < p.length; i++) { float[] q = p[i], r = p[(i + 1) % p.length]; line(x + q[0] * k, y + q[1] * k, x + r[0] * k, y + r[1] * k, w, rgb, a); }
    }
    private static float[][] poly(int n, float r, float from) {
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) { float a = from + i / (float) n * TAU; out[i] = new float[] {cos(a) * r, sin(a) * r}; }
        return out;
    }
    private static float[][] box(float w, float h) { return new float[][] {{-w, -h}, {w, -h}, {w, h}, {-w, h}}; }
    private static float[][] by(float[][] p, float k) {
        float[][] out = new float[p.length][];
        for (int i = 0; i < p.length; i++) out[i] = new float[] {p[i][0] * k, p[i][1] * k};
        return out;
    }
    /** The outline of a node's ice, by its kind. */
    private float[][] shape(Place p, float s) {
        SkillCatalog.Node n = p.node();
        if (n.signature()) return poly(6, s * 1.25F, (float) Math.PI / 6);
        if (n.active()) return poly(4, s * 1.45F, 0);
        if (n.capstone()) return box(s * 1.1F, s * 1.1F);
        if (!n.evolution()) return box(s, s);
        // Half of something broken in two: its other half is the other choice.
        float ca = cos(BEARING[n.branch()]), sa = sin(BEARING[n.branch()]), off = -(p.x() - c.cx) * sa + (p.y() - c.cy) * ca, k = off < 0 == CompassTree.side(n.branch()) ? 1 : -1, w = s * .7F, h = s * 1.12F;
        float[][] out = {{-w, -h}, {w, -h * .75F}, {w * .55F, -h * .1F}, {w, h * .35F}, {w * .7F, h}, {-w, h}};
        for (int i = 0; i < out.length; i++) { float x = out[i][0] * k, y = out[i][1]; out[i] = CompassTree.side(n.branch()) ? new float[] {y, x} : new float[] {x, y}; }
        return out;
    }
    /** The motion that is in there: a streak along {@code g}, sharp at its front end. */
    private void streak(float x, float y, float g, float length, float w, float a) {
        if (a < .02F) return;
        float ca = cos(g), sa = sin(g);
        light.blob(x + ca * length * .2F, y + sa * length * .2F, length * .6F, length * .6F, CORAL, .3F * a);
        dart(x, y, ca, sa, -length / 2, length * .2F, length / 2, w, CORAL, 0, a);
        dart(x, y, ca, sa, -length * .1F, length * .22F, length * .44F, w * .38F, HOT, .6F * a, .9F * a);
    }
    private void dart(float x, float y, float ca, float sa, float back, float mid, float tip, float w, int rgb, float a0, float a1) {
        float bx = x + ca * back, by = y + sa * back, mx = x + ca * mid, my = y + sa * mid, tx = x + ca * tip, ty = y + sa * tip, ox = -sa * w, oy = ca * w;
        solid.color(rgb);
        solid.tri(bx, by, a0, mx - ox, my - oy, a1, mx + ox, my + oy, a1);
        solid.tri(mx + ox, my + oy, a1, mx - ox, my - oy, a1, tx, ty, a1);
    }
    /** A block of clear ice standing on the lake, up to {@code h}: its back, whatever is inside, then its front and its top. */
    private void block(float x, float y, float[][] p, float h, float a, float s, Runnable inside) {
        float w = Math.max(.6F, s * .11F);
        fill(x, y + s * .12F, p, 1.12F, NIGHT, .55F * a);
        fill(x, y, p, 1, DEEP, .75F * a);
        edge(x, y, p, 1, w * .7F, RIME, .3F * a);
        if (inside != null) inside.run();
        for (int i = 0; i < p.length; i++) {
            float[] m = p[i], n = p[(i + 1) % p.length];
            // Only the sides that face down the page.
            if (n[0] >= m[0]) continue;
            float d = (m[0] - n[0]) / Math.max(.01F, (float) Math.hypot(m[0] - n[0], m[1] - n[1])), q = .42F * a;
            solid.color(mix(DEEP, ICE, .35F + .5F * d));
            solid.tri(x + m[0], y + m[1], q, x + n[0], y + n[1], q, x + n[0], y + n[1] - h, q);
            solid.tri(x + m[0], y + m[1], q, x + n[0], y + n[1] - h, q, x + m[0], y + m[1] - h, q);
            line(x + m[0], y + m[1], x + m[0], y + m[1] - h, w * .6F, RIME, .55F * a);
            line(x + n[0], y + n[1], x + n[0], y + n[1] - h, w * .6F, RIME, .55F * a);
        }
        fill(x, y - h, p, 1, mix(ICE, RIME, .25F), .28F * a);
        edge(x, y - h, p, 1, w, RIME, .95F * a);
    }
    /** It breaks all at once: slabs that fly out, turn, and lie where they land. {@code back} draws them in again. */
    private void shards(float x, float y, float s, float e, float seed, float back) {
        if (e < 0) return;
        float t = Math.min(1, e / .5F), k = 1 - (1 - t) * (1 - t) * (1 - t), q = k * (1 - back), a = .95F * (1 - back * .4F);
        if (q < .01F) return;
        for (int i = 0; i < 9; i++) {
            float g = (i + .7F * hash(seed + i)) / 9 * TAU, r = s * (.5F + 1.5F * hash(seed + i + 9)) * q, w = s * (.2F + .24F * hash(seed + i + 20));
            float px = x + cos(g) * r, py = y + sin(g) * r - s * 1.6F * sin(t * (float) Math.PI) * hash(seed + i + 5) * (1 - back), turn = hash(seed + i + 3) * TAU + 5 * q, ca = cos(turn), sa = sin(turn);
            float[][] at = {{-w, -w * .5F}, {w * .7F, -w * .7F}, {w, w * .4F}, {-w * .4F, w * .7F}};
            for (float[] v : at) { float vx = v[0], vy = v[1]; v[0] = vx * ca - vy * sa; v[1] = vx * sa + vy * ca; }
            fill(px, py, at, 1, mix(DEEP, ICE, hash(seed + i + 31)), .8F * a);
            edge(px, py, at, 1, Math.max(.5F, s * .08F), RIME, .8F * a);
        }
        if (e < .5F && back == 0) edge(x, y, poly(20, s * (1 + 3 * k), 0), 1, 1.2F * z, RIME, (calm ? .4F : .8F) * (1 - e / .5F));
    }

    /** What ties a node to its branch: one more cut of the blade, curving off it. */
    private void spur(Place p) {
        int b = p.node().branch();
        float ca = cos(BEARING[b]), sa = sin(BEARING[b]), dx = p.x() - c.cx, dy = p.y() - c.cy, r = dx * ca + dy * sa, o = -dx * sa + dy * ca, l = lit(p);
        if (Math.abs(o) < c.unit() * 1.5F) return;
        float[] from = on(b, r - c.r * .055F, 0);
        float mx = from[0] + ca * c.r * .05F, my = from[1] + sa * c.r * .05F;
        for (int pass = 0; pass < 3; pass++) {
            float far = pass == 0 ? 1 : l, x = from[0], y = from[1];
            for (int i = 1; i <= 12 && far > .02F; i++) {
                float v = i / 12F * far, u = 1 - v, nx = u * u * from[0] + 2 * v * u * mx + v * v * p.x(), ny = u * u * from[1] + 2 * v * u * my + v * v * p.y();
                line(x, y, nx, ny, (pass == 0 ? .9F : pass == 1 ? 3.4F : 1.2F) * z, pass == 1 ? DEEP : RIME, pass == 0 ? .22F : .9F);
                x = nx; y = ny;
            }
        }
    }
    /** A branch that is open: two long cuts from your blades, with rime along their edges. */
    private void track(int b) {
        float far = FRONT[b], r0 = c.r * .09F, w = c.r * .013F;
        if (far < c.r * .13F) return;
        cut(b, r0, far, 0, w * 5, ICE, .16F);
        for (int s = -1; s <= 1; s += 2) { cut(b, r0, far, s * w, Math.max(1.8F, c.r * .011F), DEEP, .9F); cut(b, r0, far, s * w, Math.max(.8F, c.r * .004F), RIME, .9F); }
        // The crack goes along it, or the breath.
        float e = now - struck, f = c.r * .1F + e * c.r * SPEED * (CompassTree.side(b) ? 1.2F : 1);
        if (e < 1.4F && f < far) cut(b, Math.max(r0, f - c.r * .12F), f, 0, gone ? 2 * z : w * 4, RIME, gone ? .95F : .5F);
    }

    private void node(Place p, State is, boolean picked) {
        SkillCatalog.Node n = p.node();
        boolean ready = is == State.READY, far = is != State.READY && is != State.WAITING, big = n.capstone() || n.signature();
        float x = p.x(), y = p.y(), l = lit(p), s = scale(p), seed = p.radius() * 60 + p.index() * 7, e = since(x, y);
        float back = gone ? 0 : smooth(0, .4F, e), whole = gone ? (e > 0 ? 0 : 1) : e > 0 ? smooth(.15F, .5F, e) : 0, q = whole * l;
        float[][] at = shape(p, s);
        if (picked) light.blob(x, y, s * 4, s * 4, ICE, .45F);
        if (l < .99F) {
            fill(x, y, at, 1, far ? mix(LAKE, NIGHT, .5F) : mix(LAKE, DEEP, .4F), 1);
            edge(x, y, at, 1, 1.1F * z, far ? mix(SNOW, NIGHT, .55F) : mix(SNOW, NIGHT, .25F), 1);
        }
        if (l > .01F) {
            float h = s * (big ? 1.35F : 1), length = s * (big ? 3.2F : 2.5F);
            if (q < 1 && l > .5F) {
                fill(x, y, at, 1, DEEP, .35F); edge(x, y, at, 1, .9F * z, RIME, .5F);
                shards(x, y, s * (big ? 1.25F : 1), gone ? e : 9, seed, back);
            }
            // What was in there: gone on out the way it was going, or on its way back in.
            float m = gone ? Math.max(0, e) : e < 0 ? 9 : Math.max(0, .45F - e) * 1.6F, fly = m * c.r * .75F, a = l * (1 - smooth(.1F, .5F, m)), g = BEARING[n.branch()];
            Runnable in = () -> streak(x + cos(g) * fly, y - h * .5F + sin(g) * fly, g, length * (1 + Math.min(1.4F, m * 5)), s * .26F, a);
            if (q > .02F) {
                block(x, y, by(at, .5F + .5F * q), h * q, Math.min(1, q * 1.5F), s, in);
                if (n.capstone()) block(x, y - h * q, by(at, .5F * q), s * .6F * q, Math.min(1, q * 1.5F), s, null);
                if (n.signature()) for (int i = 0; i < 6; i++) { float u = i / 6F * TAU, r = s * 1.6F * q; line(x + cos(u) * s * 1.3F, y - h * .5F + sin(u) * s * 1.3F, x + cos(u) * r, y - h * .5F + sin(u) * r, Math.max(.7F, s * .1F), RIME, .9F * q); }
            } else in.run();
        }
        // This one could be caught now: rime runs round its edge.
        if (ready) {
            float run = calm ? 0 : now * .9F, a = calm ? .9F : .7F + .3F * sin(now * 3 + seed);
            for (int i = 0; i < at.length; i++) {
                float[] m = at[i], r = at[(i + 1) % at.length];
                int cuts = Math.max(1, Math.round((float) Math.hypot(r[0] - m[0], r[1] - m[1]) / (s * .7F)));
                for (int k = 0; k < cuts; k++) {
                    float u = (k + run % 1) / cuts, v = Math.min(1, u + .6F / cuts);
                    if (u < 1) line(x + Mth.lerp(u, m[0], r[0]) * 1.42F, y + Mth.lerp(u, m[1], r[1]) * 1.42F, x + Mth.lerp(v, m[0], r[0]) * 1.42F, y + Mth.lerp(v, m[1], r[1]) * 1.42F, 1.4F * z, RIME, a);
                }
            }
        }
        for (CompassTree.Ripple r : CompassTree.RIPPLES) if (r.node().equals(n.id())) {
            float t = now - r.at();
            if (t >= 0 && t < .6F) edge(x, y, poly(20, s * (1 + 2.6F * t / .6F), 0), 1, 1.3F * z, RIME, (calm ? .4F : .8F) * (1 - t / .6F));
        }
    }

    // ---- The middle: you from above on your own ice, arms out, with a band of rime on them for each still you can hold

    private void middle(int level, int learned) {
        float r = c.r * .108F, x = c.cx, y = c.cy, e = now - struck;
        float k = gone ? smooth(0, .12F, e) * (1 - smooth(.5F, .9F, e)) : smooth(0, .2F, e) * (1 - smooth(.7F, 1.1F, e));
        int n = CryoGeometry.allowed(level), held = gone ? 0 : Math.min(n, learned);
        float[][] ring = poly(28, r * 1.08F, 0);
        fill(x, y, ring, 1, mix(LAKE, ICE, .35F), .95F); edge(x, y, ring, 1, Math.max(1, r * .05F), RIME, .9F); edge(x, y, ring, .86F, Math.max(.5F, r * .02F), RIME, .35F);
        rect(x - r * .4F, y - r * .17F, x + r * .4F, y + r * .17F, 0x1A222E, 1);
        for (int s = -1; s <= 1; s += 2) {
            // Out from the chest as it goes, and gathered in as it is caught.
            float turn = s * (gone ? .75F * k : -.18F - k), ca = cos(turn), sa = sin(turn), sx = x + s * r * .34F;
            arm(sx, y, ca, sa, s * r * .39F, 0, r * .39F, r * .1F, 0x966C52);
            for (int i = 0; i < n; i++) {
                float at = s * r * (.7F - i * .095F), w = r * .031F;
                arm(sx, y, ca, sa, at, 0, w, r * .14F, i < held ? DEEP : RIME);
                if (i < held) arm(sx, y, ca, sa, at, 0, w * .45F, r * .14F, CORAL);
            }
        }
        rect(x - r * .2F, y - r * .2F, x + r * .2F, y + r * .2F, 0x4A3022, 1);
        if (e < 1.5F) edge(x, y, poly(40, c.r * .1F + e * c.r * SPEED * .6F, 0), 1, gone ? 1.4F * z : c.r * .02F, gone ? RIME : ICE, (calm ? .2F : .45F) * (1 - e / 1.5F));
    }
    /** A box along an arm turned by {@code ca}, {@code sa} about its shoulder. */
    private void arm(float x, float y, float ca, float sa, float mx, float my, float w, float h, int rgb) {
        float[][] p = box(w, h);
        for (float[] q : p) { float px = q[0] + mx, py = q[1] + my; q[0] = x + px * ca - py * sa; q[1] = y + px * sa + py * ca; }
        solid.color(rgb);
        solid.tri(p[0][0], p[0][1], 1, p[1][0], p[1][1], 1, p[2][0], p[2][1], 1); solid.tri(p[0][0], p[0][1], 1, p[2][0], p[2][1], 1, p[3][0], p[3][1], 1);
    }
}
