package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.story.claire.SignalGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.story.claire.SignalGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The breach Claire's call breaks open (story/claire/SignalCrack; what it is and when, {@link SignalGeometry}). One idea: a
 * second that was held still, broken like a pane of glass. It speaks in four things:
 * <ul>
 *   <li><b>the pane</b>, cold violet and ice as all stopped time is ({@link TimeArt}): cracked a little further with every
 *   tick of its clock, then burst, its glass stopped dead in the air and hung round the hole;</li>
 *   <li><b>the clock</b> round it, twelve marks and one hand that comes to twelve as it breaks, and sticks there;</li>
 *   <li><b>what is behind it</b>, seen through the hole as through a window (drawn on its face where the eye would see it, so
 *   it moves as you do): the Ossuary's ribs, a small gold light in a cage on a chain, and something under it, breathing;</li>
 *   <li><b>her radio</b>, still jammed in the edge, spitting static.</li>
 * </ul>
 * Gold is only ever Claire. Nothing here is particles.
 */
final class SignalArt {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float[] ICE = rgb(0xC9C2FF), VIOLET = rgb(0x9A7CFF), DEEP = rgb(0x2C1E5C), PALE = rgb(0xF4EBFF), DUSK = rgb(0x2E1F6B),
            DARK = rgb(0x04050B), MINT = rgb(0x6EE9CF), WHITE = rgb(0xE8FFF4), GOLD = rgb(0xFFD27A), BRASS = rgb(0x8F6A2B), BONE = rgb(0x9C9581),
            CASE = rgb(0x2B302F), GRILLE = rgb(0x596260), LAMP = rgb(0xFF5A4A);
    /** The light its glass catches, from over the viewer's left shoulder. */
    private static final Vec3 SUN = new Vec3(.45, .7, .55).normalize();
    /** Each of these takes the last one's place, in the same spot. */
    private static final Set<Piece> ITSELF = Set.of(Piece.SIGNAL_CRACK, Piece.SIGNAL_BREAK, Piece.SIGNAL_BREACH, Piece.SIGNAL_SHUT);

    private SignalArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (a.piece() == Piece.SIGNAL_THREAD) { thread(c, a, t); return; }
        if (SetPieceClient.superseded(a, ITSELF, c.level.getGameTime())) return;
        // A copy of what is already standing waits until it takes over; only the first of them fades in.
        float alpha = 1 - smooth(a.piece().ticks - 4, a.piece().ticks, t);
        if (a.age(0) < 2) {
            Active before = before(a);
            if (before != null && before.piece() == a.piece()) return;
            if (before == null) alpha *= smooth(0, 2, t);
        }
        Frame f = new Frame(c, a);
        switch (a.piece()) {
            case SIGNAL_CRACK -> crack(c, f, a.seed() + t, alpha);
            case SIGNAL_BREAK -> breaking(c, f, t, alpha);
            case SIGNAL_BREACH -> standing(c, f, a.seed() + t, alpha);
            case SIGNAL_SHUT -> shut(c, f, t);
            default -> { }
        }
    }

    private static Active before(Active a) {
        for (Piece piece : ITSELF) for (Active o : SetPieceClient.running(piece)) if (o.start() < a.start() && o.origin().equals(a.origin())) return o;
        return null;
    }

    // ------------------------------------------------------------------
    // Where things are
    // ------------------------------------------------------------------

    /** Its face: across (x, blocks to the right), up (y) and out of it (z, toward the front). */
    private static final class Frame {
        final Vec3 at, side, out, eye;
        final double ground;
        /** The eye, in the frame's own directions; {@code ez} is always the side it is on, at least a little way off. */
        final double ex, ey, ez, facing;
        Frame(Canvas c, Active a) {
            at = a.origin();
            out = a.facing();
            side = out.cross(UP).normalize();
            ground = at.y - LIFT;
            eye = c.camera();
            Vec3 d = eye.subtract(at);
            ex = d.dot(side); ey = d.y;
            double z = d.dot(out);
            facing = z >= 0 ? 1 : -1;
            ez = Math.max(.05, Math.abs(z));
        }
        Vec3 on(double x, double y, double z) { return at.add(side.x * x + out.x * z, y, side.z * x + out.z * z); }
        /** On its oval, {@code turn} of a turn past twelve o'clock, {@code r} times its size out. */
        Vec3 oval(float turn, float r, double z) { return on(sin(turn * TWO_PI) * W * r, cos(turn * TWO_PI) * H * r, z); }
    }

    /**
     * What is behind the hole, seen through it: a point {@code depth} blocks past its face is drawn on the face, where the
     * line from the eye to it goes through, so the view shifts as the viewer moves and nothing sticks out of the back.
     */
    private static final class Window {
        final Frame f;
        final float open;
        /** What {@link #look} found: how much smaller it is from here, and how surely it is inside the hole (0: hidden by its edge). */
        float size, inside;
        Window(Frame f, float open) { this.f = f; this.open = open; }
        Vec3 look(double x, double y, double depth) {
            double k = f.ez / (f.ez + depth), px = f.ex + (x - f.ex) * k, py = f.ey + (y - f.ey) * k;
            size = (float) k;
            double q = Math.sqrt(px * px / (W * W) + py * py / (H * H)) / Math.max(.02, open);
            inside = 1 - smooth(.72F, .9F, (float) q);
            return f.on(px, py, .015 * f.facing);
        }
    }

    // ------------------------------------------------------------------
    // The pane: thirty-three pieces that fit
    // ------------------------------------------------------------------

    private static final int SECTORS = 11;
    private static final float[] RINGS = {0, .38F, .71F, 1};
    /** One piece of glass: its corners in the oval's own measure (1 is its edge), and the middle of them. */
    private record Glass(float[] x, float[] y, float cx, float cy, float r) {}
    private static final Glass[] PANE = pane();

    private static Glass[] pane() {
        float[][] vx = new float[4][SECTORS], vy = new float[4][SECTORS];
        for (int r = 0; r < 4; r++) for (int i = 0; i < SECTORS; i++) {
            float a = (i + (r == 0 ? 0 : (hash(71 + r, i) - .5F) * .75F)) * TWO_PI / SECTORS, out = RINGS[r] * (1 + (hash(81 + r, i) - .5F) * (r == 3 ? .1F : .26F));
            vx[r][i] = r == 0 ? .07F : sin(a) * out;
            vy[r][i] = r == 0 ? -.05F : cos(a) * out;
        }
        Glass[] out = new Glass[3 * SECTORS];
        for (int r = 0; r < 3; r++) for (int i = 0; i < SECTORS; i++) {
            int j = (i + 1) % SECTORS;
            float[] x = r == 0 ? new float[] {vx[0][i], vx[1][i], vx[1][j]} : new float[] {vx[r][i], vx[r + 1][i], vx[r + 1][j], vx[r][j]};
            float[] y = r == 0 ? new float[] {vy[0][i], vy[1][i], vy[1][j]} : new float[] {vy[r][i], vy[r + 1][i], vy[r + 1][j], vy[r][j]};
            float cx = 0, cy = 0;
            for (int k = 0; k < x.length; k++) { cx += x[k] / x.length; cy += y[k] / x.length; }
            out[r * SECTORS + i] = new Glass(x, y, cx, cy, sqrt(cx * cx + cy * cy));
        }
        return out;
    }

    /** The hole's edge, as the glass left it: straight breaks, with a bite between every two. */
    private static float[] edge(int i) {
        int n = SECTORS * 2, k = Math.floorMod(i, n);
        Glass g = PANE[2 * SECTORS + k / 2];
        if (k % 2 == 0) return new float[] {g.x[1], g.y[1]};
        float bite = .88F + .1F * hash(91, k);
        return new float[] {(g.x[1] + g.x[2]) / 2 * bite, (g.y[1] + g.y[2]) / 2 * bite};
    }

    /** Where piece {@code i} hangs round the open hole (blocks: across, up, out). */
    private static double[] hangs(int i) {
        Glass g = PANE[i];
        float turn = (float) Math.atan2(g.cx, g.cy) + (hash(101, i) - .5F) * .5F, r = 1.2F + .62F * hash(102, i) * hash(103, i) + .1F * hash(104, i);
        double x = sin(turn) * W * r, y = cos(turn) * H * r, low = -LIFT + .35 + hash(105, i) * .9;
        // The ones that would hang in the ground stand to the sides of its foot instead.
        if (y < low) { y = low; x = (x < 0 ? -1 : 1) * (W + .45 + 1.7 * hash(106, i)); }
        return new double[] {x, y, (hash(107, i) - .5) * 1.7};
    }

    /** Where the burst throws it, to stop dead. */
    private static double[] thrown(int i) {
        Glass g = PANE[i];
        double r = Math.max(.12, g.r), far = 1.5 + 2.9 * hash(111, i);
        double x = g.cx * W + g.cx / r * far, y = Math.max(-LIFT + .3 + hash(112, i) * .8, g.cy * H + g.cy / r * far * .8);
        // Most of it toward whoever it opens for.
        return new double[] {x, y, (hash(113, i) < .68F ? 1 : -.7) * (.8 + 3.6 * hash(114, i) * (1.2 - .6 * g.r))};
    }

    /**
     * Piece {@code i} of the pane with its middle at {@code x, y, z}, turned over by {@code turn} about a line of its own.
     * {@code lit}: how much light is in it (1: as glass; more while it whitens).
     */
    private static void glass(Canvas c, Frame f, int i, double x, double y, double z, float turn, float alpha, float lit) {
        if (alpha <= .004F || c.solid()) return;
        Glass g = PANE[i];
        float way = hash(121, i) * TWO_PI, ax = cos(way), ay = sin(way), ct = cos(turn), st = sin(turn);
        int n = g.x.length;
        Vec3[] p = new Vec3[n + 1];
        for (int k = 0; k < n; k++) {
            float ox = (g.x[k] - g.cx) * W * .97F, oy = (g.y[k] - g.cy) * H * .97F, along = ox * ax + oy * ay, across = -ox * ay + oy * ax;
            p[k] = f.on(x + along * ax - across * ct * ay, y + along * ay + across * ct * ax, z + across * st);
        }
        p[n] = p[0];
        // How its face stands to the light: a piece turned to it shines, one edge on goes dark.
        Vec3 face = f.out.scale(ct).add(f.side.scale(st * ay)).add(0, -st * ax, 0);
        float shine = Math.abs((float) face.dot(SUN));
        shine *= shine;
        if (c.soft()) {
            float body = alpha * (.34F + .3F * shine);
            float[] col = mix(mix(DUSK, VIOLET, .62F), PALE, .1F + .8F * shine);
            for (int k = 1; k + 1 < n; k++) c.tri(p[0], p[k], p[k + 1], col, body * 1.35F, body * .6F, body);
            c.ribbon(p, .035F, DUSK, alpha * .4F, alpha * .4F);
            return;
        }
        for (int k = 1; k + 1 < n; k++) c.tri(p[0], p[k], p[k + 1], lit > 1 ? PALE : ICE, alpha * (.1F * shine + .3F * (lit - 1)), 0, alpha * (.05F * shine + .3F * (lit - 1)));
        // Light lying across it, that slides as the viewer moves: the glass itself is still.
        double seen = face.dot(f.eye.subtract(p[0]).normalize()) * 2.4 + hash(128, i);
        float slide = (float) (seen - Math.floor(seen)), gleam = alpha * (.16F + .4F * shine) * sin(PI * slide);
        c.line(p[0].lerp(p[1], slide), p[n - 1].lerp(p[n - 2], slide), .16F * g.r + .05F, PALE, gleam, gleam * .5F);
        c.ribbon(p, .035F, VIOLET, alpha * .3F, alpha * .3F);
        c.ribbon(p, .008F + .012F * shine, PALE, alpha * (.3F + .6F * shine), alpha * (.3F + .6F * shine));
    }

    // ------------------------------------------------------------------
    // The clock
    // ------------------------------------------------------------------

    /** Its twelve marks, {@code lit} of them (from twelve o'clock round) bright and the rest faint, and the broken ring they stand on. */
    private static void dial(Canvas c, Frame f, float lit, float alpha) {
        if (c.solid() || alpha <= .004F) return;
        for (int i = 0; i < 12; i++) {
            float turn = i / 12F, k = i == 0 ? (lit >= 12 ? 1 : .3F) : i <= lit ? 1 : .3F;
            boolean major = i % 3 == 0;
            Vec3 in = f.oval(turn, 1.08F, 0), out = f.oval(turn, major ? 1.2F : 1.15F, 0);
            // The ring runs mark to mark, broken off short of every other one.
            Vec3[] arc = new Vec3[7];
            float reach = (.55F + .4F * hash(131, i)) / 12;
            for (int s = 0; s < arc.length; s++) arc[s] = f.oval(turn + reach * s / (arc.length - 1), 1.08F, 0);
            if (c.soft()) {
                c.line(in, out, major ? .13F : .09F, DUSK, .5F * alpha * k, .5F * alpha * k);
                c.ribbon(arc, .06F, DUSK, .4F * alpha, .2F * alpha);
            } else {
                c.line(in, out, major ? .1F : .07F, VIOLET, .8F * alpha * k, .8F * alpha * k);
                c.line(in, out, major ? .035F : .022F, PALE, alpha * k, alpha * k);
                c.ribbon(arc, .04F, VIOLET, .6F * alpha * k, .35F * alpha * k);
                c.ribbon(arc, .012F, PALE, .7F * alpha * k, .3F * alpha * k);
            }
        }
    }

    /** Its one hand, {@code turn} of a turn past twelve. */
    private static void hand(Canvas c, Frame f, float turn, float alpha) {
        if (c.solid() || alpha <= .004F) return;
        Vec3 tail = f.oval(turn + .5F, .16F, .05 * f.facing), hub = f.on(0, 0, .05 * f.facing), tip = f.oval(turn, .97F, .05 * f.facing);
        if (c.soft()) { c.line(tail, tip, .08F, DUSK, .45F * alpha, .45F * alpha); return; }
        c.line(tail, tip, .1F, VIOLET, .5F * alpha, .7F * alpha);
        c.line(tail, tip, .024F, PALE, alpha, alpha);
        c.glow(hub, .16F, PALE, .8F * alpha);
        c.glow(tip, .22F, ICE, .7F * alpha);
    }

    /** The hand on mark {@code mark}, {@code into} ticks after it stepped there: it lands a little past and settles. */
    private static float stepped(int mark, float into) {
        return (mark - 1 + smooth(0, 1.5F, into)) / 12F + .009F * sin(into * 1.9F) * Math.max(0, 1 - into / 7);
    }

    // ------------------------------------------------------------------
    // What is behind it
    // ------------------------------------------------------------------

    /** The hole itself: black, with a torn edge of light, and the Ossuary a long way down it. */
    private static void hole(Canvas c, Frame f, float open, float alpha, float time) {
        if (open <= .01F || alpha <= .004F || c.solid()) return;
        int n = SECTORS * 2;
        Vec3[] rim = new Vec3[n + 1], lip = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float[] e = edge(i);
            rim[i] = f.on(e[0] * W * open, e[1] * H * open, 0);
            lip[i] = f.on(e[0] * W * open * .86, e[1] * H * open * .9, 0);
        }
        Window w = new Window(f, open);
        if (c.soft()) {
            for (int i = 0; i < n; i++) {
                c.tri(f.at, lip[i], lip[i + 1], DARK, alpha, alpha, alpha);
                c.tri(lip[i], rim[i], rim[i + 1], DEEP, alpha, alpha * .92F, alpha * .92F);
                c.tri(lip[i], rim[i + 1], lip[i + 1], DEEP, alpha, alpha * .92F, alpha);
            }
        }
        behind(c, w, alpha, time);
        if (!c.glow()) return;
        c.ribbon(rim, .26F, VIOLET, alpha * .45F, alpha * .45F);
        c.ribbon(lip, .16F, MINT, alpha * .22F, alpha * .22F);
        c.ribbon(rim, .07F, ICE, alpha * .9F, alpha * .9F);
        c.ribbon(rim, .02F, WHITE, alpha, alpha);
    }

    private static void behind(Canvas c, Window w, float alpha, float time) {
        // The cut Sylar made, falling away: its own torn edge, over and over, smaller and fainter.
        if (c.glow()) for (int k = 1; k <= 4; k++) {
            int n = SECTORS * 2;
            Vec3[] p = new Vec3[n + 1];
            float[] al = new float[n + 1], wide = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float[] e = edge(i + k * 3);
                float ang = (float) Math.atan2(e[0], e[1]) - k * 6 * PI / n, r = sqrt(e[0] * e[0] + e[1] * e[1]);
                p[i] = w.look(sin(ang) * r * W * 1.1, cos(ang) * r * H * 1.05, .9 * k * k);
                al[i] = alpha * w.inside * (.62F - .12F * k);
                wide[i] = .1F * w.size + .015F;
            }
            c.ribbon(p, wide, mix(ICE, VIOLET, k / 4F), al);
        }
        // The Ossuary's ribs, one behind another.
        if (c.soft()) for (int r = 4; r >= 0; r--) {
            double depth = 8 + r * 3.4;
            int n = 18;
            Vec3[] p = new Vec3[n + 1];
            float[] al = new float[n + 1], wide = new float[n + 1], dim = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float a = (i / (float) n - .5F) * PI * 1.12F;
                p[i] = w.look(sin(a) * 6.2, -3.6 + cos(a) * 9.4, depth);
                al[i] = alpha * w.inside * (.95F - .15F * r) * smooth(0, 4, Math.min(i, n - i));
                wide[i] = w.size * (.62F - .2F * cos(a));
                dim[i] = al[i] * .9F;
            }
            c.ribbon(p, wide, mix(BONE, DEEP, .16F * r + .1F), al);
            for (int i = 0; i <= n; i++) wide[i] *= .4F;
            c.ribbon(p, wide, mix(rgb(0xE6DFC8), DEEP, .16F * r), dim);
        }
        float sway = .34F * sin(time * .045F), breath = .5F + .5F * sin(time * .07F);
        double cageX = sway, cageY = 1.5, cageDepth = 11.5, starY = -3.4, starDepth = 16;
        if (c.soft()) {
            // The chain, and the cage on it: bone bars bound with brass.
            Vec3 top = w.look(0, 9, cageDepth), hook = w.look(cageX, cageY + 1.75, cageDepth);
            c.line(top, hook, .07F * w.size + .008F, BRASS, alpha * w.inside * .3F, alpha * w.inside);
            for (int i = -2; i <= 2; i++) {
                Vec3[] bar = new Vec3[7];
                for (int s = 0; s < bar.length; s++) {
                    float v = s / (float) (bar.length - 1);
                    bar[s] = w.look(cageX + i * .42 * Math.pow(sin(PI * (.12F + .76F * v)), .4), cageY + 1.75 - 3.1 * v, cageDepth);
                }
                c.ribbon(bar, .1F * w.size + .006F, rgb(0xCFC6AA), alpha * w.inside, alpha * w.inside);
            }
            for (double y : new double[] {1.05, -.95}) {
                Vec3 l = w.look(cageX - .84, cageY + y, cageDepth), r = w.look(cageX + .84, cageY + y, cageDepth);
                c.line(l, r, .13F * w.size + .008F, BRASS, alpha * w.inside, alpha * w.inside);
            }
        }
        if (!c.glow()) return;
        // Claire: a small gold light, beating.
        float beat = .8F + .2F * sin(time * .3F) * sin(time * .3F);
        Vec3 her = w.look(cageX, cageY + .1, cageDepth);
        c.glow(her, 2.3F * w.size * beat, GOLD, alpha * w.inside * .6F);
        c.glow(her, .75F * w.size, PALE, alpha * w.inside * .9F);
        // Her thread, running down to what drinks it.
        Vec3[] thread = new Vec3[9];
        float[] al = new float[9], wide = new float[9];
        for (int i = 0; i < 9; i++) {
            float k = i / 8F;
            thread[i] = w.look(cageX * (1 - k) + .5 * sin(PI * k), lerp(k, cageY - .4, starY), lerp(k, cageDepth, starDepth));
            al[i] = alpha * w.inside * (.55F + .45F * sin(time * .22F - k * 7));
            wide[i] = .07F * w.size + .006F;
        }
        c.ribbon(thread, wide, GOLD, al);
        // And it: a star behind bones, swelling and sinking, with three pairs of eyes that don't always look.
        Vec3 star = w.look(0, starY, starDepth);
        c.glow(star, (4.2F + 1.5F * breath) * w.size, MINT, alpha * w.inside * (.26F + .22F * breath));
        c.glow(star, (1.1F + .3F * breath) * w.size, WHITE, alpha * w.inside * (.55F + .3F * breath));
        for (int h = -1; h <= 1; h++) {
            float shut = smooth(.965F, .985F, sin(time * .035F + h * 1.9F));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 eye = w.look(h * 2.6 + s * .36, starY + (h == 0 ? 2.5 : 1.7) + .16 * breath, starDepth - 1.5);
                c.glow(eye, .42F * w.size, WHITE, alpha * w.inside * .95F * (1 - shut));
            }
        }
        // Its breath comes up out of the dark toward you.
        for (int i = 0; i < 16; i++) {
            float u = (time * .006F + hash(141, i)) % 1, ang = hash(142, i) * TWO_PI;
            Vec3 mote = w.look(cos(ang) * (1 + 2.4 * hash(143, i)), starY * (1 - u) + sin(ang) * 2, starDepth * (1 - u) + .4);
            c.glow(mote, .05F + .05F * w.size, i % 4 == 0 ? WHITE : MINT, alpha * w.inside * .8F * sin(PI * u));
        }
    }

    // ------------------------------------------------------------------
    // Round its foot, and over it
    // ------------------------------------------------------------------

    /** Whether the ground at {@code x, z} is level with its foot. */
    private static BlockState under(Canvas c, double x, double z, double ground) {
        BlockPos at = BlockPos.containing(x, ground - .5, z);
        BlockState s = c.level.getBlockState(at);
        return s.isCollisionShapeFullBlock(c.level, at) && !c.level.getBlockState(at.above()).isCollisionShapeFullBlock(c.level, at.above()) ? s : null;
    }

    /**
     * Pieces of the real ground lifted round it and left hanging ({@code lift}: 1 where they hang), cracks running out from
     * its foot. {@code jolt}: how hard the stuck second is shaking them.
     */
    private static void foot(Canvas c, Frame f, float lift, float cracks, float alpha, float jolt) {
        if (c.solid() && lift > .02F) for (int i = 0; i < 13; i++) {
            // To either side, never in the way in.
            float ang = (i % 2 == 0 ? 0 : PI) + (hash(151, i) - .5F) * 1.9F, r = 1.9F + 2.3F * hash(152, i);
            Vec3 at = f.on(cos(ang) * r, 0, sin(ang) * r);
            BlockState s = under(c, at.x, at.z, f.ground);
            if (s == null) continue;
            float size = .1F + .17F * hash(153, i) * hash(154, i) + .03F, high = .35F + 2.7F * hash(155, i) * (1 - .55F * (r - 1.9F) / 2.3F);
            c.block(s, new Vec3(at.x, f.ground - size + (high + size) * lift + jolt * .05 * hash(156, i), at.z), size, size, size,
                    hash(157, i) * TWO_PI + lift * .6F, (hash(158, i) - .5F) * 1.6F * lift, (hash(159, i) - .5F) * 1.6F * lift);
        }
        if (cracks > .02F && !c.solid()) for (int i = 0; i < 11; i++) {
            float ang = (i + hash(161, i) * .8F) * TWO_PI / 11, far = (.9F + 2.3F * hash(162, i)) * cracks;
            Vec3 from = f.on(cos(ang) * .25, -LIFT + .035, sin(ang) * .12), to = f.on(cos(ang) * far, -LIFT + .035, sin(ang) * far);
            if (under(c, to.x, to.z, f.ground) == null) continue;
            if (c.soft()) c.bolt(from, to, 400 + i, .16F, .035F, DARK, alpha * .8F);
            else c.bolt(from, to, 400 + i, .16F, .012F, VIOLET, alpha * (.55F + .4F * jolt));
        }
    }

    /** The line of light standing over it, broken like a bad signal: what is seen of it from a long way off. */
    private static void beacon(Canvas c, Frame f, float reach, float alpha, float time) {
        if (c.solid() || reach <= .01F || alpha <= .004F) return;
        int n = 26;
        float high = 58 * reach, base = H * 1.24F;
        for (int i = 0; i < n; i++) {
            float k = i / (float) n, held = hash(181 + (int) (time / 5), i), fade = (1 - k) * (1 - k * .4F);
            // Most of it holds; some of it drops out, a different part every quarter of a second.
            if (held < .2F + .25F * k) continue;
            Vec3 a = f.on(0, base + high * k * k * .5 + high * k * .5, 0), b = f.on(0, base + high * (k + .9 / n) * (k + .9 / n) * .5 + high * (k + .9 / n) * .5, 0);
            if (c.soft()) { c.line(a, b, .3F + .3F * k, VIOLET, alpha * .3F * fade, alpha * .3F * fade); continue; }
            c.line(a, b, .22F + .3F * k, VIOLET, alpha * .34F * fade, alpha * .34F * fade);
            c.line(a, b, .035F + .05F * k, PALE, alpha * .95F * fade, alpha * .95F * fade);
        }
    }

    /** Her father's radio, pushed through from her side and stuck in the edge: its lamp still lit, spitting static. */
    private static void radio(Canvas c, Frame f, float in, float alpha, float time) {
        if (in <= .02F) return;
        double x = W * .9, y = -H * .3, z = .1 * f.facing;
        float yaw = (float) Math.atan2(f.side.z, f.side.x), tilt = -.42F, k = in;
        Vec3 at = f.on(x, y, z);
        if (c.solid()) {
            c.box(at, .17F * k, .29F * k, .085F * k, yaw, 0, tilt, CASE, 1);
            c.box(at.add(rolled(f, 0, .1, .075 * f.facing, tilt)), .115F * k, .1F * k, .02F * k, yaw, 0, tilt, GRILLE, 1);
            c.box(at.add(rolled(f, 0, -.12, .075 * f.facing, tilt)), .1F * k, .035F * k, .02F * k, yaw, 0, tilt, GRILLE, 1);
            c.box(at.add(rolled(f, .11, .5, 0, tilt)), .018F * k, .24F * k, .018F * k, yaw, 0, tilt, CASE, 1);
        }
        if (!c.glow()) return;
        c.glow(at.add(rolled(f, -.1, .22, .11 * f.facing, tilt)), .09F, LAMP, alpha * (.6F + .4F * sin(time * .5F)));
        Vec3 tip = at.add(rolled(f, .11, .74, 0, tilt));
        for (int i = 0; i < 3; i++) {
            if (hash(191 + (int) (time / 2), i) < .55F) continue;
            float ang = hash(192 + (int) (time / 2), i) * TWO_PI;
            c.bolt(tip, tip.add(f.side.scale(cos(ang) * .5)).add(0, sin(ang) * .5, 0), (int) (time / 2) * 5 + i, .1F, .012F, ICE, alpha * .9F);
        }
    }

    /** A point on the radio, tipped with it. */
    private static Vec3 rolled(Frame f, double x, double y, double z, float tilt) {
        double rx = x * cos(tilt) - y * sin(tilt), ry = x * sin(tilt) + y * cos(tilt);
        return f.side.scale(rx).add(f.out.scale(z)).add(0, ry, 0);
    }

    // ------------------------------------------------------------------
    // Its story
    // ------------------------------------------------------------------

    /** The second, cracking: {@code t} ticks since it showed itself. */
    private static void crack(Canvas c, Frame f, float t, float alpha) {
        float cracked = cracked(t), first = smooth(0, 9, t), into = t % 20, jolt = 1 - smooth(0, 6, into);
        cracks(c, f, cracked, first, alpha, jolt);
        dial(c, f, mark(t), alpha * smooth(4, 16, t));
        hand(c, f, stepped(mark(t), into), alpha * smooth(6, 18, t));
        foot(c, f, 0, cracked, alpha, jolt);
        beacon(c, f, first * (.25F + .75F * cracked), alpha, c.time());
    }

    /**
     * The whole pane, cracked {@code cracked} of the way: a sheen on the air, the first split down the middle of it
     * ({@code first}), and the breaks between its pieces, the middle ones before the rest. They hold perfectly still.
     */
    private static void cracks(Canvas c, Frame f, float cracked, float first, float alpha, float jolt) {
        if (c.solid()) return;
        if (c.soft()) for (int i = 0; i < SECTORS; i++) {
            Glass g = PANE[2 * SECTORS + i];
            c.tri(f.at, f.on(g.x[1] * W, g.y[1] * H, 0), f.on(g.x[2] * W, g.y[2] * H, 0), mix(VIOLET, ICE, hash(201, i)), alpha * first * .06F,
                    alpha * first * (.12F + .16F * cracked), alpha * first * (.12F + .16F * cracked));
        }
        for (int i = 0; i < PANE.length; i++) {
            Glass g = PANE[i];
            for (int k = 0; k < g.x.length; k++) {
                // The breaks that run outward, and the ones across: each piece draws its first two, so none is drawn twice.
                if (k > 1) break;
                int j = (k + 1) % g.x.length;
                float at = .06F + .5F * g.r + .32F * hash(202 + k, i), show = smooth(at, at + .05F, cracked);
                if (show <= .01F) continue;
                Vec3 a = f.on(g.x[k] * W, g.y[k] * H, 0), b = f.on(g.x[j] * W, g.y[j] * H, 0);
                if (c.soft()) c.bolt(a, b, 500 + i * 3 + k, .05F, .03F, DUSK, alpha * show * .55F);
                else c.bolt(a, b, 500 + i * 3 + k, .05F, .013F, mix(VIOLET, PALE, .4F + .6F * jolt), alpha * show * (.6F + .4F * jolt));
            }
        }
        // The first of them, top to bottom: a hairline of light.
        Vec3 top = f.on(.05, H * .96 * first, 0), bottom = f.on(-.04, -H * .96 * first, 0);
        if (c.soft()) { c.bolt(bottom, top, 61, .13F, .05F, DUSK, alpha * .6F); return; }
        c.bolt(bottom, top, 61, .13F, .035F, PALE, alpha);
        c.ribbon(new Vec3[] {bottom, f.at, top}, new float[] {.05F, .55F, .05F}, VIOLET, new float[] {0, alpha * (.3F + .25F * jolt), 0});
    }

    /** It breaks, {@code t} ticks in: whitens, bursts, stops dead, and is drawn back round the open hole. */
    private static void breaking(Canvas c, Frame f, float t, float alpha) {
        float time = c.time(), open = t < BURST ? 0 : open(t), flung = flung(t), drawn = drawn(t), white = smooth(2, BURST, t) * (1 - smooth(BURST, STOPS + 2, t));
        if (t < BURST) {
            // Every piece at once shows its edges, and the pane swells toward whoever it opens for.
            for (int i = 0; i < PANE.length; i++) {
                Glass g = PANE[i];
                float bulge = smooth(3, BURST, t) * (1 - g.r * g.r) * .55F, shake = .035F * smooth(0, BURST, t) * sin(t * 5 + i);
                glass(c, f, i, g.cx * W + shake, g.cy * H - shake, bulge, 0, alpha, 1 + white);
            }
            cracks(c, f, 1, 1, alpha, 1);
        } else {
            hole(c, f, open, alpha, time);
            for (int i = 0; i < PANE.length; i++) {
                Glass g = PANE[i];
                double[] far = thrown(i), hang = hangs(i);
                float turn = lerp(drawn, flung * (1.4F + 3.4F * hash(122, i)), hung(i));
                double x = lerp(drawn, lerp(flung, g.cx * W, far[0]), hang[0]), y = lerp(drawn, lerp(flung, g.cy * H, far[1]), hang[1]),
                        z = lerp(drawn, lerp(flung, 0, far[2]), hang[2]);
                glass(c, f, i, x, y, z, turn, alpha, 1 + white);
            }
        }
        dial(c, f, 12, alpha);
        float into = t < BURST ? t : 20;
        hand(c, f, t < BURST ? stepped(12, into) : -.012F * smooth(BURST, STOPS, t), alpha);
        // The ground goes up with it, a little further than it will hang.
        foot(c, f, flung * (1.4F - .4F * drawn), 1, alpha, white);
        beacon(c, f, 1 + .5F * white, alpha, time);
        radio(c, f, smooth(DRAWN, DRAWN + 8, t), alpha, time);
        if (!c.glow()) return;
        // The burst: a flash in the hole and a ring along the ground, which stops where the glass does, and goes back.
        c.glow(f.at, 5.5F, PALE, .75F * (1 - smooth(BURST, BURST + 7, t)) * smooth(BURST - 2, BURST, t));
        if (t < BURST) c.glow(f.at, 1.5F + 2.5F * white, ICE, .4F * white);
        float r = 6.5F * flung * (1 - smooth(DRAWN, OPEN, t));
        if (r > .2F) {
            Vec3 floor = f.on(0, -LIFT + .12, 0);
            c.ring(floor, UP, r, .4F, 0, TWO_PI, VIOLET, .4F * alpha);
            c.ring(floor, UP, r, .06F, 0, TWO_PI, PALE, .85F * alpha);
            c.ring(f.at, f.out, r * .8F, .1F, 0, TWO_PI, ICE, .4F * alpha * (1 - smooth(STOPS, DRAWN + 6, t) * .6F));
        }
        // Grit, hung in the air where the burst left it, then gone down the hole.
        float gone = smooth(DRAWN, OPEN - 2, t);
        for (int i = 0; i < 46; i++) {
            float ang = hash(211, i) * TWO_PI, up = hash(212, i) * 2 - 1, far = (1.5F + 5 * hash(213, i)) * flung;
            Vec3 at = f.on(cos(ang) * far * .9, Math.max(-LIFT + .2, up * far * .8), sin(ang) * far * .8), to = at.lerp(f.at, gone * gone);
            if (gone > 0 && gone < 1) c.line(to, at.lerp(f.at, Math.max(0, gone * gone - .16)), .02F, ICE, .8F * alpha * (1 - gone), 0);
            c.glow(to, .06F + .05F * hash(214, i), i % 3 == 0 ? PALE : ICE, flung * .85F * alpha * (1 - gone));
        }
    }

    /** How far over piece {@code i} has turned where it hangs. */
    private static float hung(int i) { return .35F + 1.5F * hash(123, i); }

    /** Standing open. Its hand tries for twelve every second and falls back, and everything round it jolts. */
    private static void standing(Canvas c, Frame f, float t, float alpha) {
        float time = c.time(), into = t % 20, jolt = (1 - smooth(0, 7, into)) * smooth(0, 1, into);
        hole(c, f, 1, alpha, time);
        for (int i = 0; i < PANE.length; i++) {
            double[] at = hangs(i);
            float shove = .05F * jolt * (.4F + hash(124, i)), r = Math.max(.5F, (float) Math.sqrt(at[0] * at[0] + at[1] * at[1]));
            glass(c, f, i, at[0] * (1 + shove / r), at[1] + at[1] * shove / r, at[2], hung(i) + jolt * .06F * (hash(125, i) - .5F), alpha, 1 + .25F * jolt * hash(126, i));
        }
        dial(c, f, 12, alpha);
        hand(c, f, -.012F - .02F * smooth(3, 9, into) + .02F * jolt, alpha);
        foot(c, f, 1, 1, alpha, jolt);
        beacon(c, f, 1, alpha, time);
        radio(c, f, 1, alpha, time);
        if (c.glow()) c.glow(f.at, H * 1.7F, VIOLET, alpha * .07F);
    }

    /** Mended, once the Wither is dead: every piece flies home, the pane is whole for a moment, the hand goes past twelve, and it is only air. */
    private static void shut(Canvas c, Frame f, float t) {
        float home = smooth(0, HOME, t), whole = 1 - smooth(WHOLE, GONE, t), time = c.time();
        if (t < HOME + 1) hole(c, f, 1 - smooth(HOME * .35F, HOME, t), 1, time);
        for (int i = 0; i < PANE.length; i++) {
            Glass g = PANE[i];
            double[] at = hangs(i);
            float k = smooth(HOME * .3F * hash(127, i), HOME, t);
            glass(c, f, i, lerp(k, at[0], g.cx * W), lerp(k, at[1], g.cy * H), lerp(k, at[2], 0), hung(i) * (1 - k), whole, 1 + .8F * smooth(HOME - 3, HOME, t));
        }
        dial(c, f, 12, whole);
        hand(c, f, -.012F * (1 - smooth(HOME, HOME + 2, t)) + smooth(WHOLE - 4, GONE, t) * .1F, whole);
        // What was hanging falls.
        float fall = clamp((t - HOME) / 9F, 0, 1);
        foot(c, f, 1 - fall * fall, 1 - smooth(HOME, GONE, t), whole, 0);
        beacon(c, f, 1 - home, 1 - home, time);
        if (!c.glow()) return;
        c.glow(f.at, 4, PALE, .55F * smooth(HOME - 2, HOME, t) * (1 - smooth(HOME, HOME + 8, t)));
        float r = smooth(WHOLE - 2, GONE + 14, t);
        if (r > 0) c.ring(f.at, f.out, 1 + 5 * r, .1F * (1 - r) + .01F, 0, TWO_PI, ICE, .8F * (1 - r));
    }

    /** A taut line of light from whoever held that second to where it is cracking: they are still holding its other end. */
    private static void thread(Canvas c, Active a, float t) {
        if (c.solid() || !(a.bound(c) instanceof Entity e) || SetPieceClient.superseded(a, Piece.SIGNAL_THREAD, c.level.getGameTime())) return;
        float age = a.seed() + t, alpha = smooth(0, 14, age) * (1 - smooth(a.piece().ticks - 4, a.piece().ticks, t));
        // (The copy before it still draws for its first two ticks.)
        if (a.seed() > 0 && a.age(0) < 2) for (Active o : SetPieceClient.running(Piece.SIGNAL_THREAD)) if (o.entity() == a.entity() && o.start() < a.start()) return;
        Vec3 from = e.getPosition(c.partial()).add(0, e.getBbHeight() * .66, 0), to = a.origin(), way = to.subtract(from);
        if (way.lengthSqr() < 4) return;
        Vec3 across = way.cross(UP).normalize(), over = across.cross(way).normalize(), eye = c.camera();
        int n = 40;
        Vec3[] p = new Vec3[n + 1];
        float[] al = new float[n + 1], wide = new float[n + 1];
        float reach = smooth(0, 14, age), time = c.time();
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n * reach, hum = .035F * sin(PI * k) * sin(k * 40 + time * 2.1F);
            p[i] = from.add(way.scale(k)).add(over.scale(hum)).add(across.scale(hum * .6));
            al[i] = alpha * smooth(1, 4, (float) p[i].distanceTo(eye));
            wide[i] = .05F;
        }
        if (c.soft()) { c.ribbon(p, wide, DUSK, scaled(al, .35F)); return; }
        c.ribbon(p, wide, VIOLET, scaled(al, .7F));
        for (int i = 0; i <= n; i++) wide[i] = .013F;
        c.ribbon(p, wide, PALE, al);
        // Light runs down it from them, faster as it comes to breaking.
        for (int i = 0; i < 4; i++) {
            float k = (age * (.012F + .00008F * age) + i / 4F) % 1 * reach;
            Vec3 at = from.add(way.scale(k));
            c.glow(at, .2F, ICE, alpha * .9F * smooth(1, 4, (float) at.distanceTo(eye)) * sin(PI * k));
        }
    }

    private static float[] scaled(float[] v, float k) {
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i] * k;
        return out;
    }
}
