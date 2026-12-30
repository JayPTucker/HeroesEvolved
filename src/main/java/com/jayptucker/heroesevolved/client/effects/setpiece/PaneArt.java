package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientPanes;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.invisibility.Found;
import com.jayptucker.heroesevolved.invisibility.ForceGeometry;
import com.jayptucker.heroesevolved.invisibility.Pane;
import com.jayptucker.heroesevolved.invisibility.Panes;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Invisibility's things, drawn by five rules. Three colours that always mean the same: clear is what only they and their friends can
 * see, edge blue is what's been found, coral is a crack. A pane is a thin outline and nothing else, until something hits it, and then
 * it's the place where it was hit. Every pane has six sides, and so has every piece of one. The ones they've got left go round them.
 * Never smoke, never a shimmer for show, and never glass that looks like glass.
 */
final class PaneArt {
    static final float[] CLEAR = rgb(ForcePalette.FIELD), EDGE = rgb(ForcePalette.DEEP), CORAL = rgb(ForcePalette.STRESS);
    private static final float PI = Mth.PI;
    private PaneArt() {}

    // ---- Small things
    /** What light adds is less by day, when there's more of it already. */
    private static float dim(Canvas c) { return c.glow() ? Mth.lerp(c.daylight, .4F, .22F) : 1; }
    private static float out(float k) { k = Mth.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float cos(float a) { return Mth.cos(a); }
    private static float sin(float a) { return Mth.sin(a); }
    private static float[] fill(int n, float v) { float[] f = new float[n]; java.util.Arrays.fill(f, v); return f; }
    private static void line(Canvas c, Vec3[] q, float w, float[] col, float a) {
        if (a < .02F || c.solid()) return;
        // By day a pale line has a darker one behind it, or it's lost against the sky.
        if (c.soft() && col == CLEAR && c.daylight > .3F) c.ribbon(q, fill(q.length, w * 2.4F), EDGE, fill(q.length, a * .22F * c.daylight));
        c.ribbon(q, fill(q.length, w * (c.glow() ? 2 : 1)), col, fill(q.length, a * dim(c)));
    }
    private static void face(Canvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, float[] col, float al) { c.tri(a, b, d, col, al, al, al); c.tri(a, d, e, col, al, al, al); }

    /** A six-sided piece at {@code p}, facing {@code n}, {@code r} across. */
    static void hex(Canvas c, Vec3 p, Vec3 n, float r, float[] col, float a, float fill, float turn, float w) {
        if (a < .02F || c.solid() || r < .01F) return;
        Vec3[] b = ForceGeometry.frame(n), q = new Vec3[7];
        for (int i = 0; i < 7; i++) { float g = turn + i / 6F * TWO_PI + PI / 6; q[i] = p.add(b[0].scale(cos(g) * r)).add(b[1].scale(sin(g) * r)); }
        if (c.soft() && fill > 0) { face(c, q[0], q[1], q[2], q[3], col, fill * a); face(c, q[3], q[4], q[5], q[6], col, fill * a); }
        if (w > 0) line(c, q, w, col, a);
    }
    private static Vec3 bit(Canvas c, Vec3 p) { Vec3 d = c.camera().subtract(p); return d.lengthSqr() < 1e-6 ? UP : d.normalize(); }
    private static void halo(Canvas c, Vec3 p, float r, float[] col, float a) { if (a > .02F && c.glow()) c.glow(p, r * 1.3F, col, .5F * a * Mth.lerp(c.daylight, 1, .6F)); }

    /** The outline of a pane: longer than it's high, and six-sided whatever it is. */
    private static Vec3[] rim(Vec3 at, Vec3[] b, float w, float h) {
        float ch = Math.min(w * .25F, h * .35F);
        float[][] r = {{w / 2, 0}, {w / 2 - ch, h / 2}, {ch - w / 2, h / 2}, {-w / 2, 0}, {ch - w / 2, -h / 2}, {w / 2 - ch, -h / 2}, {w / 2, 0}};
        Vec3[] out = new Vec3[7];
        for (int i = 0; i < 7; i++) out[i] = at.add(b[0].scale(r[i][0])).add(b[1].scale(r[i][1]));
        return out;
    }
    private static boolean inside(float u, float v, float w, float h) {
        float ch = Math.min(w * .25F, h * .35F);
        return Math.abs(v) < h / 2 - .06F && Math.abs(u) < w / 2 - .06F - ch * Math.abs(v) / (h / 2);
    }
    static void outline(Canvas c, Vec3 at, Vec3 n, float w, float h, float a, float width) {
        if (a < .02F || c.solid() || w < .05F) return;
        Vec3[] q = rim(at, ForceGeometry.frame(n), w, h);
        if (c.soft()) { face(c, q[0], q[1], q[2], q[3], CLEAR, .07F * a); face(c, q[3], q[4], q[5], q[6], CLEAR, .07F * a); }
        line(c, q, width, CLEAR, a);
    }

    // ---- The panes
    private static void pane(Canvas c, ClientPanes.Shown s) {
        float p = c.partial(), age = s.age(p), gone = s.gone(p);
        Vec3 at = s.at(p), n = s.normal(p);
        if (at.distanceToSqr(c.camera()) > 80 * 80) return;
        if (gone >= 0 && (s.wire & (PanePayload.BROKEN | PanePayload.BURST)) != 0) { shards(c, gone, at, n, s.width, s.height, (s.wire & PanePayload.BURST) != 0 ? .22F : .09F, s.id); return; }
        float a = gone < 0 ? 1 : 1 - smooth(0, 7, gone);
        if (a < .02F) return;
        boolean own = s.kind.carried() && s.owner == (Minecraft.getInstance().getCameraEntity() == null ? -1 : Minecraft.getInstance().getCameraEntity().getId()) && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        if (s.kind == Pane.Kind.BRIDGE) { bridge(c, s, a, age); return; }
        float k = out(age / 6), w = s.width * k, h = s.height * k;
        Vec3[] b = ForceGeometry.frame(n);
        if (s.ours()) {
            float al = a * (own ? .4F : .85F);
            outline(c, at, n, w, h, al, .028F);
            if (s.nobody()) outline(c, at, n, w * .93F, h * .93F, al * .7F, .016F);
            // It goes up from the bottom, one line of it.
            if (age < 10) { float u = age / 10; Vec3 g = at.add(b[1].scale(h * (u - .5F))); if (!c.solid()) c.ribbon(new Vec3[] {g.subtract(b[0].scale(w * .4)), g, g.add(b[0].scale(w * .4))}, new float[] {.01F, .05F, .01F}, CLEAR, new float[] {0, (1 - u) * dim(c), 0}); }
        }
        found(c, s, at, b, n, w, h, a * (own ? .7F : 1), age);
    }
    /** What's been found of it: six-sided bits, thickest where it was hit; and once that's all of it, the cracks. */
    private static void found(Canvas c, ClientPanes.Shown s, Vec3 at, Vec3[] b, Vec3 n, float w, float h, float a, float age) {
        if (s.patches.isEmpty() || c.solid()) return;
        long now = c.level.getGameTime();
        float p = c.partial();
        // It's forgotten evenly, all over.
        float fresh = Mth.clamp(s.share * 6, 0, 1);
        boolean cracked = s.cracked >= 0;
        float g = w * h > 14 ? .3F : .2F;
        int rows = Mth.ceil(h / 2 / g / 1.5F), cols = Mth.ceil(w / 2 / g / 1.732F) + 1;
        for (int j = -rows; j <= rows; j++) for (int i = -cols; i <= cols; i++) {
            float u = i * g * 1.732F + ((j & 1) == 1 ? g * .866F : 0), v = j * g * 1.5F;
            if (!inside(u, v, w, h)) continue;
            float f = cracked ? .75F : 0;
            for (int k = 0; k < s.patches.size(); k++) {
                Found.Patch q = s.patches.get(k);
                float e = now - s.opened.getOrDefault(k, now) + p, d = Mth.sqrt((u - q.across()) * (u - q.across()) + (v - q.up()) * (v - q.up()));
                f = Math.max(f, (.75F + .25F * hash(i, j)) * smooth(0, .16F, q.size() * out(e / 5) + .1F - d));
                // And a ring of it goes out from where it was hit, once.
                if (e < 16) f = Math.max(f, .5F * (1 - e / 16) * (1 - smooth(0, .25F, Math.abs(d - e * .14F))));
            }
            f *= fresh;
            if (f > .04F) hex(c, at.add(b[0].scale(u)).add(b[1].scale(v)), n, g * .92F, cracked ? mix(EDGE, CORAL, .55F + .45F * hash(i * 3, j)) : EDGE, a * f, .42F, 0, .018F);
        }
        if (cracked) {
            Found.Patch q = s.patches.getLast();
            float k = out((now - s.cracked + p) / 6);
            for (int i = 0; i < 7; i++) {
                float g0 = i / 7F * TWO_PI + hash(s.id, i);
                List<Vec3> l = new ArrayList<>();
                for (int m = 0; m < 4; m++) {
                    float r = m / 3F * Math.max(w, h) * .6F * k, g1 = g0 + .4F * (hash(i, m * 9 + s.id) - .5F), x = q.across() + cos(g1) * r, y = q.up() + sin(g1) * r;
                    if (inside(x, y, w, h)) l.add(at.add(b[0].scale(x)).add(b[1].scale(y)));
                }
                if (l.size() > 1) line(c, l.toArray(Vec3[]::new), .04F, CORAL, a * fresh);
            }
        }
        float hit = now - s.hit + p;
        if (hit < 9) { Found.Patch q = s.patches.getLast(); halo(c, at.add(b[0].scale(q.across())).add(b[1].scale(q.up())), .5F, CLEAR, 1 - hit / 9); }
    }
    /** A bridge: a row of them, one to a step. */
    private static void bridge(Canvas c, ClientPanes.Shown s, float a, float age) {
        ForceGeometry.Span b = ForceGeometry.bridgeSpan(s.at, s.end);
        double along = b.heading().stride();
        Vec3 way = new Vec3(b.heading().x(), 0, b.heading().z()).normalize();
        for (int i = 0; i < b.length(); i++) {
            float in = out((age - i * .8F) / 5);
            if (in <= 0) continue;
            Vec3 at = b.origin().add(way.scale(i * along)).add(0, Mth.floor(b.origin().y + b.slope() * i + 1e-4) - b.origin().y + .01, 0);
            Vec3[] f = {way, way.cross(UP).normalize()};
            if (s.ours()) for (int side = -1; side <= 1; side++) hex(c, at.add(f[1].scale(side * .98)), UP, .56F * in, CLEAR, a * .7F, .08F, (float) -Mth.atan2(way.z, way.x) + PI / 6, .02F);
            // What's been found of it: as much of it as has been.
            float g = smooth(0, .12F, s.share - hash(s.id, i));
            if (g > 0) for (int side = -1; side <= 1; side++) hex(c, at.add(f[1].scale(side * .98)), UP, .5F, s.cracked >= 0 ? CORAL : EDGE, a * g, .4F, (float) -Mth.atan2(way.z, way.x) + PI / 6, .02F);
        }
    }
    /** What's left of one: its pieces, turning, on their way off. */
    static void shards(Canvas c, float e, Vec3 at, Vec3 n, double w, double h, float toss, int seed) {
        if (e < 0 || e > 26 || c.solid()) return;
        Vec3[] b = ForceGeometry.frame(n);
        float a = 1 - smooth(10, 26, e);
        int m = Math.min(26, Math.round((float) (8 + w * h * 3)));
        for (int i = 0; i < m; i++) {
            double u = (hash(seed, i) - .5) * w, v = (hash(seed + 7, i) - .5) * h;
            Vec3 d = n.scale(toss * (.4 + hash(seed + 3, i)) * (toss > .15F && (i & 1) == 1 ? -1 : 1)).add(b[0].scale(u * .03)).add(0, .05 * hash(seed + 4, i), 0);
            Vec3 p = at.add(b[0].scale(u)).add(b[1].scale(v)).add(d.scale(e)).add(0, -.0055 * e * e, 0);
            hex(c, p, new Vec3(cos(e * .2F + i), .5 * sin(i + e * .13F), sin(e * .2F + i)), .09F + .1F * hash(seed + 6, i), i % 3 != 0 ? EDGE : CORAL, a, .45F, 0, .018F);
        }
        halo(c, at, .9F, CLEAR, 1 - smooth(0, 8, e));
    }
    /** One goes off: six-sided, straight out, and in pieces. */
    private static void bang(Canvas c, Vec3 p, float e, float r) {
        if (e < 0 || e > 24 || c.solid()) return;
        float k = out(e / 10), a = 1 - smooth(6, 22, e);
        for (int j = 0; j < 3; j++) hex(c, p.add(0, -.75 + .02 * j, 0), UP, r * k * (1 - .2F * j), j > 0 ? EDGE : CLEAR, a * (1 - .25F * j), 0, j * .2F, .07F - .017F * j);
        hex(c, p, bit(c, p), r * .75F * k, CLEAR, 1 - smooth(2, 12, e), .1F, 0, .045F);
        for (int i = 0; i < 18; i++) {
            float g = i / 18F * TWO_PI, q = r * k * (.6F + .4F * hash(3, i));
            hex(c, p.add(cos(g) * q, -.5 + 1.4 * hash(4, i) * sin(Mth.clamp(e / 22, 0, 1) * PI), sin(g) * q), new Vec3(cos(g + e * .2F), .3, sin(g + e * .2F)), .14F, i % 2 == 0 ? CLEAR : EDGE, a, .4F, 0, .02F);
        }
        halo(c, p, r * .55F, CLEAR, 1 - smooth(0, 7, e));
    }
    /**
     * All the way round: a hoop as wide as it is however you look at it, and twenty faint pieces. {@code share} of them have been
     * found. {@code spin} turns it about {@code axis}.
     */
    static void ball(Canvas c, Vec3 p, float r, float a, float share, boolean cracked, boolean ours, float spin, Vec3 axis) {
        if (a < .02F || c.solid() || r < .05F) return;
        if (ours) {
            Vec3 n = bit(c, p);
            Vec3[] b = ForceGeometry.frame(n), q = new Vec3[37];
            for (int i = 0; i <= 36; i++) { float g = i / 36F * TWO_PI; q[i] = p.add(b[0].scale(cos(g) * r)).add(b[1].scale(sin(g) * r)); }
            line(c, q, .026F, CLEAR, .85F * a);
        }
        for (int i = 0; i < 20; i++) {
            Vec3 d = way(i, 20);
            if (spin != 0) d = turn(d, axis, spin);
            float f = smooth(i / 20F - .05F, i / 20F + .05F, share);
            if (share <= .001F) f = 0;
            if (f > .5F) hex(c, p.add(d.scale(r)), d, r * .36F, cracked ? CORAL : EDGE, a * .9F, .4F, i, .02F);
            else if (ours) hex(c, p.add(d.scale(r)), d, r * .36F, CLEAR, a * .2F, .12F, i, .016F);
        }
    }
    private static Vec3 way(int i, int of) { float g = i * 2.4F + .4F, z = 1 - 2 * (i + .5F) / of, f = Mth.sqrt(1 - z * z); return new Vec3(cos(g) * f, z, sin(g) * f); }
    private static Vec3 turn(Vec3 d, Vec3 axis, float g) { Vec3 k = axis.normalize(); return d.scale(cos(g)).add(k.cross(d).scale(sin(g))).add(k.scale(k.dot(d) * (1 - cos(g)))); }

    // ---- Waking up
    /** It's round them already, and every piece of it shows only as it comes: found, and then no more than an edge. It won't hold still, and by the end it's cracking. */
    private static void waking(Canvas c, Active a, Entity on, float t, float life) {
        if (on == null) return;
        boolean own = a.scale() > .9F;
        Vec3 feet = on.getPosition(c.partial()), mid = feet.add(0, on.getBbHeight() * .55, 0);
        int n = own ? 26 : 14;
        float full = t / life, size = on.getBbHeight() / 1.8F, strain = smooth(life * .55F, life, t);
        for (int i = 0; i < n; i++) {
            int k = i * 11 % n;
            float e = t - life * .72F * k / n;
            if (e < 0) continue;
            Vec3 d = way(i, n);
            float r = size * (1.02F + .5F * full + .16F * sin(e * .8F) * (1 - smooth(0, 14, e)) + .06F * strain * sin(t * 2.3F + i * 1.7F)), found = 1 - smooth(2, 10, e);
            boolean bad = i % 3 == 1 && hash(i, 4) < strain * 1.2F;
            hex(c, mid.add(d.x * r * .92, d.y * r * 1.12, d.z * r * .92), d, size * (own ? .4F : .5F) * out(e / 3), bad ? CORAL : found > .4F ? EDGE : CLEAR, 1, bad ? .4F : .1F + .4F * found, i, bad ? .04F : .028F);
            if (e < 5) halo(c, mid.add(d.scale(r)), .3F, CLEAR, 1 - e / 5);
        }
        // To whoever it's for, a pane at a time.
        if (!own) {
            Vec3 from = a.target().add(0, 1, 0), way = mid.subtract(from);
            double far = way.length() - 1.4;
            int m = Mth.clamp((int) (far / 1.1), 0, 16);
            way = way.normalize();
            for (int i = 0; i < m; i++) { float e = t - life * .6F * i / m; if (e > 0) hex(c, from.add(way.scale(.9 + i * 1.1)), way, .34F * out(e / 3), e < 5 ? EDGE : CLEAR, 1, .08F + .35F * (1 - smooth(0, 6, e)), i, .026F); }
        }
    }
    /** And then all of it, outward, as far as it goes. */
    private static void awake(Canvas c, Vec3 p, float t, float reach) {
        bang(c, p, t, reach);
        float a = 1 - smooth(10, 27, t);
        for (int i = 0; i < 26; i++) {
            Vec3 d = way(i, 26);
            double far = 1.5 + reach * (.55 + .4 * hash(i, 6)) * out(t / 11);
            hex(c, p.add(d.x * far, d.y * far * .7 - .0045 * t * t, d.z * far), turn(d, new Vec3(hash(i, 1) - .5, 1, hash(i, 2) - .5), t * (i % 2 == 0 ? .16F : -.13F)), .42F * (1 - .3F * t / 28), i % 3 == 0 ? CORAL : EDGE, a, .42F, i, .035F);
        }
    }

    // ---- The pieces
    static void draw(Canvas c, Active a, float t) {
        if (c.solid() && a.piece() != Piece.FORCE_MITT) return;
        Vec3 o = a.origin(), to = a.target();
        float s = a.scale();
        switch (a.piece()) {
            case FORCE_BUBBLE -> bubble(c, a, t);
            case FORCE_WAKING -> waking(c, a, a.bound(c), t, a.piece().ticks);
            case FORCE_AWAKE -> awake(c, o.add(0, 1, 0), t, s);
            case FORCE_FOUND -> { Entity e = a.bound(c); if (!SetPieceClient.superseded(a, Piece.FORCE_FOUND, c.level.getGameTime()) && !SetPieceClient.superseded(a, Piece.FORCE_SHATTER, c.level.getGameTime()))
                ball(c, e == null ? o : ForceGeometry.bubbleCentre(e).add(e.getPosition(c.partial()).subtract(e.position())), s * 1.08F, 1 - smooth(18, 24, t), (float) (to.y - o.y), to.y - o.y > .97, false, 0, UP); }
            case FORCE_SHATTER -> { Vec3 p = to.subtract(o).lengthSqr() < 1e-4 ? o : o.lerp(to, .5); for (int i = 0; i < 24; i++) { Vec3 d = way(i, 24); hex(c, p.add(d.scale((s > 30 ? 1.2F : s) + .09 * t)).add(0, -.004 * t * t, 0), d, .15F, i % 3 != 0 ? EDGE : CORAL, 1 - t / 18, .4F, t * .2F, .02F); } halo(c, p, 1, CLEAR, 1 - t / 6); }
            // Somewhere on something of theirs, and it's been hit there.
            case FORCE_RIPPLE -> {
                Vec3 n = to.subtract(o); n = n.lengthSqr() < 1e-4 ? UP : n.normalize();
                Vec3[] b = ForceGeometry.frame(n);
                float k = Mth.clamp(s, .4F, 2.4F), al = 1 - smooth(3, 8, t);
                for (int j = 0; j < 7; j++) hex(c, j == 0 ? o : o.add(b[0].scale(cos(j / 6F * TWO_PI) * .3 * k)).add(b[1].scale(sin(j / 6F * TWO_PI) * .3 * k)), n, .17F * k * out(t / 3), EDGE, al * (j == 0 ? 1 : .7F), .45F, 0, .02F);
                halo(c, o, .5F * k, CLEAR, 1 - t / 6);
            }
            case FORCE_NOBODY -> {
                // Edge-on, and then there's nothing.
                Vec3 p = a.at(c).add(0, 1, 0);
                float k = out(t / 14);
                for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI + t * .05F; Vec3 d = new Vec3(cos(g), 0, sin(g)); hex(c, p.add(d.scale(2.6 * (1 - k) + .3)), turn(d, UP, k * PI / 2), .8F * (1 - .6F * k), CLEAR, 1 - smooth(12, 22, t), .12F, 0, .03F); }
                halo(c, p, 1.6F, CLEAR, (1 - Math.abs(t - 13) / 5) * .8F);
            }
            case FORCE_DOWN -> { Entity e = a.bound(c); if (e != null) { float al = (1 - smooth(4, 14, t)); Vec3 p = e.getPosition(c.partial()).add(0, .08, 0); for (int j = 0; j < 2; j++) hex(c, p, UP, (.5F + .6F * out(t / 6)) * (1 - .25F * j), j == 0 ? CLEAR : EDGE, al, 0, j * .3F, .04F); } }
            case FORCE_PLATE -> {
                float far = (float) to.distanceTo(o), d = Math.min(far, t * (float) ForceGeometry.PLATE_SPEED), al = 1 - smooth(far - .5F, far + 2, t * (float) ForceGeometry.PLATE_SPEED);
                if (far < .1F) return;
                Vec3 n = to.subtract(o).normalize(), p = o.lerp(to, far < .1F ? 0 : d / far);
                Vec3 edge = turn(n, n.cross(UP).normalize(), t * .5F);
                hex(c, p, edge, .55F, CLEAR, al, .14F, t * .3F, .03F);
                hex(c, p, edge, .4F, CLEAR, al * .5F, 0, t * .3F, .014F);
            }
            case FORCE_SMACK -> {
                Vec3 n = to.subtract(o); n = n.lengthSqr() < 1e-4 ? UP : n.normalize();
                Vec3[] b = ForceGeometry.frame(n);
                float k = out(t / 5), al = 1 - smooth(4, 13, t), g = .16F * s;
                for (int i = 0; i < 19; i++) {
                    float r = i == 0 ? 0 : i < 7 ? 1 : 2, h = i == 0 ? 0 : i < 7 ? (i - 1) / 6F * TWO_PI : (i - 7) / 12F * TWO_PI;
                    float f = al * smooth(r * .28F, r * .28F + .3F, k * 1.1F) * (1 - .22F * r) * (.7F + .3F * hash(a.seed(), i));
                    hex(c, o.add(b[0].scale(cos(h) * r * g * 1.75)).add(b[1].scale(sin(h) * r * g * 1.75)), n, g * .92F, EDGE, f, .45F, 0, .018F);
                }
                hex(c, o, n, s * (.3F + .7F * k), CLEAR, al, 0, 0, .035F);
                halo(c, o, .7F * s, CLEAR, 1 - t / 5);
            }
            case FORCE_WAVE -> {
                double far = to.distanceTo(o), d = Math.min(far, t * ForceGeometry.SHOVE_SPEED);
                Vec3 n = to.subtract(o).normalize(), side = n.cross(UP).normalize();
                float al = 1 - smooth((float) far - 2, (float) far, (float) d);
                for (int i = -2; i <= 2; i++) outline(c, o.add(n.scale(d - Math.abs(i) * .22)).add(side.scale(i * s * .42)), turn(n, UP, -i * .12F), s * .5F, 2.4F, al, .026F);
            }
            case FORCE_GOES -> bang(c, o, t, s);
            case FORCE_PULL -> {
                float k = Mth.clamp(t / 16, 0, 1), al = smooth(0, .25F, k) * (1 - smooth(.85F, 1, k));
                for (int j = 0; j < 3; j++) { float r = s * (1 - out(Mth.clamp(k * 1.25F - j * .12F, 0, 1))); hex(c, o.add(0, -.8 + j * .5, 0), UP, r + .2F, j == 1 ? EDGE : CLEAR, al, 0, k * 1.4F + j, .045F); }
                for (int i = 0; i < 14; i++) { Vec3 d = way(i, 14); float r = s * (1 - k * (.7F + .3F * hash(9, i))); hex(c, o.add(d.x * r, Math.abs(d.y) * 1.4, d.z * r), d, .13F, i % 2 == 0 ? CLEAR : EDGE, al, .3F, t * .2F, .018F); }
            }
            case FORCE_SPLINTER -> { float k = Mth.clamp(t / 3, 0, 1); Vec3 p = o.lerp(to, k); hex(c, p, turn(UP, to.subtract(o).normalize(), t), .16F, EDGE, 1 - smooth(4, 8, t), .5F, t, .02F); line(c, new Vec3[] {o.lerp(to, Math.max(0, k - .5F)), p}, .03F, CLEAR, .8F * (1 - smooth(3, 7, t))); }
            case FORCE_CHUTE -> {
                if (SetPieceClient.superseded(a, Piece.FORCE_CHUTE, c.level.getGameTime())) return;
                Vec3 p = a.at(c).add(0, 3.1, 0);
                float w = .06F * sin(c.time() * .12F);
                for (int i = 0; i < 7; i++) { float g = i / 6F * TWO_PI; Vec3 d = i == 0 ? Vec3.ZERO : new Vec3(cos(g), 0, sin(g)); hex(c, p.add(d.scale(1.05)).add(0, (i == 0 ? .22 : -.12) + w, 0), UP.add(d.scale(.45)).normalize(), .6F, CLEAR, .8F, .1F, 0, .026F); if (i > 0) line(c, new Vec3[] {p.add(d.scale(1.45)).add(0, -.3 + w, 0), a.at(c).add(0, 2.05, 0)}, .009F, CLEAR, .35F); }
            }
            case FORCE_ORBIT -> {
                Entity e = a.bound(c);
                float al = smooth(0, 5, t) * (1 - smooth(s * 20 - 6, s * 20, t));
                if (e != null) for (int i = 0; i < 4; i++) { float g = t * .32F + i * TWO_PI / 4; Vec3 d = new Vec3(cos(g), 0, sin(g)); hex(c, a.at(c).add(0, 1.05 + .15 * sin(i * 2 + t * .1F), 0).add(d.scale(1.75)), d, .62F, i == 0 ? EDGE : CLEAR, al, i == 0 ? .3F : .1F, 0, .03F); }
            }
            case FORCE_MITT -> mitt(c, a, t);
            case FORCE_KEPT -> {
                boolean flying = s < 0;
                float len = Math.abs(s) * 20, k = flying ? Mth.clamp(t / len, 0, 1) : 0;
                if (t > len) return;
                Vec3 p = o.lerp(to, k);
                float beat = .5F + .5F * sin(t * (.25F + t / len * .5F));
                ball(c, p, .55F + .06F * beat, 1, 0, false, true, t * .1F, UP);
                for (int i = 0; i < 8; i++) { Vec3 d = turn(way(i, 8), UP, t * .5F + i); hex(c, p.add(d.scale(.3 + .1 * beat)), d, .13F, CORAL, .9F, .5F, t, .02F); }
                halo(c, p, .7F, CORAL, .5F + .5F * beat);
            }
            case FORCE_HIDDEN -> { if (t > s * 20) return; float al = .6F * smooth(0, 8, t) * (1 - smooth(s * 20 - 10, s * 20, t)); for (int i = 0; i < 4; i++) { float g = i * TWO_PI / 4 + PI / 4; Vec3 d = new Vec3(cos(g), 0, sin(g)); hex(c, o.add(d.scale(.72)).add(0, -.42, 0), UP, .1F, CLEAR, al, .2F, 0, .016F); } hex(c, o, UP, .72F * (1 + .6F * (1 - out(t / 10))), CLEAR, al, 0, 0, .018F); }
            case FORCE_SUNBEAM -> { float al = smooth(0, 4, t) * (1 - smooth(16, 30, t)); Vec3 n = to.subtract(o).normalize(); Vec3[] b = ForceGeometry.frame(n); for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI; line(c, new Vec3[] {o.add(b[0].scale(cos(g) * .5)).add(b[1].scale(sin(g) * .5)), to}, .014F, CLEAR, .7F * al); } halo(c, to, .4F, CORAL, al); }
            case FORCE_SQUEEZE -> { Entity e = a.bound(c); Vec3 mid = e == null ? o : o.add(e.getPosition(c.partial()).subtract(o)).add(0, e.getBbHeight() / 2, 0), side = to.subtract(o); double near = 1 - .82 * Math.pow(Mth.clamp((t - 4) / 8, 0, 1), 3); float al = smooth(0, 3, t) * (1 - smooth(12, 16, t)); for (int i = -1; i <= 1; i += 2) outline(c, mid.add(side.scale(i * near)), side.normalize(), 2.1F, s, al, .035F); }
            // Turned sideways there's hardly any of it.
            case FORCE_EDGE -> { float k = Mth.clamp(t / s, 0, 1); Vec3 way = to.subtract(o).normalize(), p = o.lerp(to, k * k); float al = 1 - smooth(s, s + 4, t); for (int i = -1; i <= 1; i++) line(c, new Vec3[] {p.subtract(way.scale(1.4 - Math.abs(i) * .4)).add(0, i * .05, 0), p.add(way.scale(.5)).add(0, i * .02, 0)}, i == 0 ? .05F : .02F, i == 0 ? CLEAR : EDGE, al); }
            default -> { }
        }
    }
    /** Round one of them, or one of their own: told again and again, so only the last is drawn. */
    private static void bubble(Canvas c, Active a, float t) {
        long now = c.level.getGameTime();
        for (Piece by : new Piece[] {Piece.FORCE_CRUSH, Piece.FORCE_SHATTER, Piece.FORCE_BUBBLE}) if (SetPieceClient.superseded(a, by, now)) return;
        boolean shelter = a.scale() >= ForceGeometry.SHELTER_FLAG;
        float r = shelter ? a.scale() - ForceGeometry.SHELTER_FLAG : a.scale(), al = Mth.clamp((a.piece().ticks - t) / 2, 0, 1);
        Entity e = a.bound(c);
        Vec3 at = e == null ? a.origin() : e.getPosition(c.partial()).add(0, e.getBbHeight() * .5, 0), roll = shelter ? Vec3.ZERO : a.target().subtract(a.origin());
        float share = shelter ? (float) (a.target().y - a.origin().y) : 0;
        boolean own = e != null && e == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        boolean rolling = roll.lengthSqr() > .01;
        ball(c, at, r * (shelter ? 1.08F : 1), al * (own ? .4F : 1), share, share > .97F, true, rolling ? c.time() * .45F : 0, rolling ? roll.normalize().cross(UP).scale(-1) : UP);
    }
    /** Round a fist, round a head, or round all of somebody with snow in it. */
    private static void mitt(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e) || t > a.scale() * 20) return;
        float al = smooth(0, 4, t) * (1 - smooth(a.scale() * 20 - 5, a.scale() * 20, t));
        Vec3 feet = e.getPosition(c.partial()), right = Vec3.directionFromRotation(0, e.yBodyRot + 90), fore = Vec3.directionFromRotation(0, e.yBodyRot);
        if (a.seed() == 1) { ball(c, feet.add(0, e.getEyeHeight() + .05, 0), .52F, al, .3F, false, true, 0, UP); return; }
        if (a.seed() == 3) { tank(c, feet.add(0, e.getBbHeight() * .5, 0), (float) ForceGeometry.bubbleRadius(e), al, t); return; }
        if (a.seed() != 2) { ball(c, feet.add(0, e.getBbHeight() * .62, 0).add(right.scale(e.getBbWidth() * .5)).add(fore.scale(e.getBbWidth() * .8)), .34F, al, .5F, false, true, t * .06F, fore); return; }
        float r = (float) ForceGeometry.bubbleRadius(e);
        Vec3 mid = feet.add(0, e.getBbHeight() * .5, 0);
        if (!c.solid()) { ball(c, mid, r, al, 0, false, true, 0, UP); return; }
        for (int i = 0; i < 40; i++) {
            float g = i * 2.4F + t * (.03F + .04F * hash(1, i)), k = ((t * (.012F + .012F * hash(2, i)) + hash(3, i)) % 1), y = 1 - 2 * k, q = r * .9F * Mth.sqrt(Math.max(0, 1 - y * y)) * Mth.sqrt(hash(4, i));
            c.box(mid.add(cos(g) * q, y * r * .9, sin(g) * q), .03F, .03F, .03F, g, g, 0, CLEAR, al);
        }
    }

    /** A bubble with water in it: everybody sees the water, so everybody sees who's in it. */
    private static void tank(Canvas c, Vec3 mid, float r, float al, float t) {
        float full = smooth(0, 10, t);
        if (!c.solid()) {
            ball(c, mid, r * .97F, al, .55F * full, false, true, 0, UP);
            for (int k = 0; k < 3; k++) {
                // The top of it slops about, and so does what's under it.
                Vec3[] line = new Vec3[25];
                float y = Mth.lerp(full, -.9F, .62F) - k * .42F, q = r * Mth.sqrt(Math.max(.02F, 1 - y * y));
                for (int i = 0; i <= 24; i++) { float g = i * TWO_PI / 24; line[i] = mid.add(cos(g) * q, y * r + .06F * sin(g * 2 + t * .22F + k), sin(g) * q); }
                line(c, line, k == 0 ? .05F : .025F, k == 0 ? CLEAR : EDGE, al * (k == 0 ? .9F : .5F));
            }
            return;
        }
        for (int i = 0; i < 22; i++) {
            float g = i * 2.4F, k = (t * (.012F + .02F * hash(2, i)) + hash(3, i)) % 1, y = -.85F + 1.45F * k * full, q = r * .8F * Mth.sqrt(Math.max(0, 1 - y * y)) * Mth.sqrt(hash(4, i)), w = .025F + .035F * hash(5, i);
            c.box(mid.add(cos(g) * q, y * r, sin(g) * q), w, w, w, g, g, 0, CLEAR, al);
        }
    }

    /**
     * Bastion: the dome is only there where it's been hit. Its own side sees the outline of it; what's been found of it, {@code target}'s
     * height above the origin over its radius, less one, everybody sees.
     */
    static void bastion(Canvas c, Active a, float t) {
        if (c.solid() || SetPieceClient.superseded(a, Piece.FORCE_BASTION, c.level.getGameTime()) || SetPieceClient.superseded(a, Piece.FORCE_BASTION_BURST, c.level.getGameTime())) return;
        Vec3 at = a.origin();
        float r = a.scale(), al = Mth.clamp((a.piece().ticks - t) / 2, 0, 1), rise = a.seed() == 0 ? out(t / 8) : 1, share = (float) ((a.target().y - at.y) / r - 1);
        boolean ours = a.seed() >= 0;
        if (ours) {
            hex(c, at.add(0, .06, 0), UP, r * 1.02F, CLEAR, al * .9F, 0, 0, .04F);
            Vec3 view = bit(c, at).multiply(1, 0, 1).normalize(), side = view.cross(UP);
            for (int k = 0; k < 2; k++) { Vec3 s = k == 0 ? side : view; Vec3[] q = new Vec3[19]; for (int i = 0; i <= 18; i++) { float g = i / 18F * PI; q[i] = at.add(s.scale(cos(g) * r)).add(0, sin(g) * r * rise, 0); } line(c, q, k == 0 ? .04F : .02F, CLEAR, al * (k == 0 ? .9F : .45F)); }
        }
        for (int i = 0; i < 44; i++) {
            Vec3 d = way(i, 88);
            if (d.y < .04) continue;
            boolean found = hash(77, i) < share;
            if (found || ours) hex(c, at.add(d.x * r, d.y * r * rise, d.z * r), d, r * (found ? .19F : .2F), found ? EDGE : CLEAR, al * (found ? .85F : .22F), found ? .35F : .05F, i, .024F);
        }
    }
    static void bastionBurst(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin();
        float inner = (float) (a.target().y - at.y), r = Mth.lerp(out(t / 12), inner, a.scale()), al = 1 - smooth(6, 22, t);
        for (int j = 0; j < 2; j++) hex(c, at.add(0, .08, 0), UP, r * (1 - .15F * j), j == 0 ? CLEAR : EDGE, al, 0, j * .2F, .07F);
        for (int i = 0; i < 44; i++) { Vec3 d = way(i, 88); if (d.y > .02) hex(c, at.add(d.x * r, Math.max(.1, d.y * r - .006 * t * t), d.z * r), turn(d, UP, t * .15F + i), .45F, i % 3 == 0 ? EDGE : CLEAR, al, .3F, t * .1F, .03F); }
        halo(c, at.add(0, 1.4, 0), 2.6F, CLEAR, 1 - t / 7);
    }

    // ---- What nobody told us of: the panes, and what's round them
    static boolean live() { return ClientPanes.any() || ClientReserves.any("invisibility"); }
    static void drawLive(Canvas c) {
        if (c.solid() || c.level == null) return;
        for (ClientPanes.Shown s : ClientPanes.all()) pane(c, s);
        for (ClientReserves.Held held : ClientReserves.of("invisibility")) {
            if (!(c.level.getEntity(held.entity) instanceof Player p) || !p.isAlive() || p.isSpectator() || p.position().distanceToSqr(c.camera()) > 64 * 64) continue;
            var me = Minecraft.getInstance().player;
            boolean friend = me != null && (p == me || ClientTeam.ally(p.getUUID()));
            boolean first = p == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (first) continue;
            boolean faded = held.flag(Panes.FADED);
            if (faded) body(c, p, held.flags >> Panes.SHARE & 15, friend);
            if (friend) left(c, p, Math.round(held.shown), held.capacity >= 6 ? 2 : held.capacity >= 4 ? 1 : 0);
            if (held.flag(Panes.SHINING)) for (int i = 0; i < 2; i++) { float k = (c.time() * .05F + i * .5F) % 1; hex(c, p.getPosition(c.partial()).add(0, 1, 0), bit(c, p.position().add(0, 1, 0)), .6F + 1.1F * k, i == 0 ? CLEAR : EDGE, (1 - k) * .9F, 0, 0, .05F); }
        }
    }
    /** How many there are left. They lie closer the longer they've had them. */
    private static void left(Canvas c, Player p, int n, int g) {
        Vec3 feet = p.getPosition(c.partial()), fore = Vec3.directionFromRotation(0, Mth.rotLerp(c.partial(), p.yBodyRotO, p.yBodyRot)), right = Vec3.directionFromRotation(0, Mth.rotLerp(c.partial(), p.yBodyRotO, p.yBodyRot) + 90);
        double low = p.isCrouching() ? -.2 : 0;
        for (int i = 0; i < n; i++) {
            if (g == 0) { float h = c.time() * .03F + i / 3F * TWO_PI; Vec3 d = new Vec3(cos(h), 0, sin(h)); hex(c, feet.add(d.scale(.62)).add(0, 1.05 + low + .25 * sin(i * 2.2F + c.time() * .03F), 0), d, .22F, CLEAR, .7F, .1F, 0, .016F); }
            else if (g == 1) {
                int s = i % 2 == 0 ? 1 : -1;
                Vec3 shoulder = feet.add(0, 1.42 + low, 0).add(right.scale(s * .4));
                if (i < 2) hex(c, shoulder.add(0, .06, 0), UP.scale(.8).add(right.scale(s)).normalize(), .17F, CLEAR, .85F, .14F, 0, .018F);
                else { Vec3 hand = hand(p, c.partial(), s > 0); hex(c, shoulder.lerp(hand, .55).add(right.scale(s * .1)), right.scale(s), .17F, CLEAR, .85F, .14F, 0, .018F); }
            } else {
                // They fit: six round the body, each up against the next.
                float h = i / 6F * TWO_PI + PI / 6;
                Vec3 d = right.scale(cos(h)).add(fore.scale(sin(h)));
                hex(c, feet.add(d.scale(.36)).add(0, 1.12 + low, 0), d, .235F, CLEAR, .9F, .16F, 0, .018F);
                hex(c, feet.add(d.scale(.34)).add(0, .78 + low, 0), d, .16F, CLEAR, .5F, .08F, 0, .012F);
            }
        }
    }
    static Vec3 hand(LivingEntity e, float partial, boolean right) { return BodyAnchors.mainShoulder(e, partial, right).add(e.getViewVector(partial).scale(.55)); }
    /** A body nobody can see: what's been found of it, which anybody can; and, for a friend, where it is. */
    private static void body(Canvas c, Player p, int share, boolean friend) {
        Vec3 feet = p.getPosition(c.partial()), fore = Vec3.directionFromRotation(0, Mth.rotLerp(c.partial(), p.yBodyRotO, p.yBodyRot)), right = Vec3.directionFromRotation(0, Mth.rotLerp(c.partial(), p.yBodyRotO, p.yBodyRot) + 90);
        double k = p.isCrouching() ? .82 : 1;
        if (friend) {
            box(c, feet.add(0, 1.62 * k, 0), right, fore, .25, .25, .25);
            box(c, feet.add(0, 1.05 * k, 0), right, fore, .25, .36, .14);
            box(c, feet.add(0, .35 * k, 0).add(right.scale(.13)), right, fore, .11, .35, .12);
            box(c, feet.add(0, .35 * k, 0).subtract(right.scale(.13)), right, fore, .11, .35, .12);
            for (int s = -1; s <= 1; s += 2) line(c, new Vec3[] {feet.add(0, 1.38 * k, 0).add(right.scale(s * .36)), hand(p, c.partial(), s > 0)}, .03F, CLEAR, .55F);
        }
        for (int i = 0; i < 46; i++) {
            if (hash(p.getId(), i) * 15 >= share) continue;
            float g = i * 2.4F, y = .15F + 1.65F * i / 46F, r = y > 1.4F ? .27F : y > .7F ? .3F : .2F;
            Vec3 d = right.scale(cos(g)).add(fore.scale(sin(g)));
            hex(c, feet.add(d.scale(r)).add(0, y * k, 0), d, .13F, EDGE, .9F, .42F, 0, .016F);
        }
    }
    /** Only the edges of it. */
    private static void box(Canvas c, Vec3 at, Vec3 x, Vec3 z, double w, double h, double d) {
        for (int i = 0; i < 4; i++) {
            Vec3 a = corner(at, x, z, w, d, i), b = corner(at, x, z, w, d, i + 1);
            line(c, new Vec3[] {a.add(0, -h, 0), a.add(0, h, 0)}, .014F, CLEAR, .55F);
            for (int s = -1; s <= 1; s += 2) line(c, new Vec3[] {a.add(0, s * h, 0), b.add(0, s * h, 0)}, .014F, CLEAR, .55F);
        }
    }
    private static Vec3 corner(Vec3 at, Vec3 x, Vec3 z, double w, double d, int i) { i &= 3; return at.add(x.scale(i == 0 || i == 3 ? w : -w)).add(z.scale(i < 2 ? d : -d)); }
}
