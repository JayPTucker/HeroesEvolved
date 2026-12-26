package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.ClientShade;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.shade.HandShadows;
import com.jayptucker.heroesevolved.shade.Marks;
import com.jayptucker.heroesevolved.shade.ShadeGeometry;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.shade.Shadows;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.*;

/**
 * Shade's moves (docs/shade.md) on {@link ShadeShapes}: a hand running out along the ground, hands peeling up behind
 * someone, a beast cut out of the dark. What lasts as long as the server says is {@link ShadeBody}. Every tick and size here
 * is {@link ShadeGeometry}'s or the piece's own, which the server strikes by.
 *
 * <p>See-through things write no depth, so their order is ours to keep: a piece says which layer it is in and {@link #flush}
 * lays the ground first, then everything standing from far to near, then a veil over it all, then what shines through one.
 */
final class ShadeArt {
    static final int LOW = 0, HIGH = 1;
    private static final int VEIL = 2, OVER = 3;
    private record Laid(int layer, double far, double time, double lag, Runnable draw) {}
    private static final List<Laid> QUEUE = new ArrayList<>();
    /** What a piece was found to be about when it was first drawn: whose feet it starts from, which wall it is on. */
    private static final Map<Active, Object> KNOWN = new WeakHashMap<>();
    private static final Object NOBODY = new Object();
    private static final float[] FLAME = rgb(0xFFB45E);

    private ShadeArt() {}

    static void lay(Canvas c, int layer, Vec3 at, Runnable draw) { if (c.soft()) QUEUE.add(new Laid(layer, at.distanceToSqr(c.cx, c.cy, c.cz), c.effectTime, c.lag, draw)); }
    /** Draws what the pieces of this frame have left: the {@code ground} things, or everything over them. */
    static void flush(Canvas c, boolean ground) {
        if (!c.soft() || QUEUE.isEmpty()) return;
        double time = c.effectTime, lag = c.lag;
        List<Laid> now = new ArrayList<>();
        for (Laid l : QUEUE) if ((l.layer == LOW) == ground) now.add(l);
        if (!ground) now.sort(Comparator.comparingInt(Laid::layer).thenComparing(Laid::far, Comparator.reverseOrder()));
        QUEUE.removeAll(now);
        for (Laid l : now) { c.effectTime = l.time; c.lag = l.lag; l.draw.run(); }
        c.effectTime = time; c.lag = lag;
    }

    // ---- Small things

    /** A crescent, in its place: on the ground under everything, or in the air among the standing things. */
    private static void mark(Canvas c, Vec3 at, Vec3 axis, double r, double mid, double span, double w, double a) { mark(c, axis == UP ? LOW : HIGH, at, axis, r, mid, span, w, a); }
    private static void mark(Canvas c, int layer, Vec3 at, Vec3 axis, double r, double mid, double span, double w, double a) {
        if (a <= .003 || r <= 0 || c.solid()) return;
        if (c.soft()) lay(c, layer, at, () -> crescent(c, at, axis, r, mid, span, w, a)); else crescent(c, at, axis, r, mid, span, w, a);
    }
    private static void struck(Canvas c, Vec3 at, Vec3 dir, double e, double size, int seed) {
        if (e < 0 || e > 34 || c.solid()) return;
        if (c.soft()) lay(c, HIGH, at, () -> answer(c, at, dir, e, size, seed)); else answer(c, at, dir, e, size, seed);
    }
    private static void rings(Canvas c, Vec3 at, double yaw, double e) {
        if (e < 0 || e > 14 || c.solid()) return;
        if (c.soft()) lay(c, LOW, at, () -> ripple(c, at, yaw, e)); else ripple(c, at, yaw, e);
    }
    private static void hand(Canvas c, Vec3 at, Vec3 dir, double up, double shut, double size, Riser o) { if (up > .01) lay(c, HIGH, at, () -> riser(c, at, dir, up, shut, size, o)); }
    private static void hand(Canvas c, Vec3 at, Vec3 dir, double up, double shut, double size) { hand(c, at, dir, up, shut, size, new Riser()); }
    private static void hole(Canvas c, Vec3 at, double r, int seed) { if (r > .03) lay(c, LOW, at, () -> ShadeBody.pool(c, at, r, seed, 1)); }
    private static void arm(Canvas c, Vec3 from, Vec3 to, double k, double size, double bow, double open, double a) { if (k > .01 && a > .01) lay(c, LOW, to, () -> reach(c, from, to, k, size, .34, bow, open, a)); }
    /**
     * One of the shapes hands make. It runs the way its maker looks, so from behind their own eyes all of it would be its back:
     * for them it is turned a little, about the spot it does its work on ({@code pivot} along it), with its body to the left of the view.
     */
    private static void creature(Canvas c, Active a, Supplier<ShadeFlesh.Bones> s, Vec3 at, Vec3 dir, double size, double k, double pivot, double most) {
        if (k <= .01) return;
        LocalPlayer self = Minecraft.getInstance().player;
        double turn = 0;
        if (self != null && a.entity() == self.getId()) {
            Vec3 look = at.add(dir.scale(pivot * size)).subtract(c.camera()).multiply(1, 0, 1);
            if (look.lengthSqr() > .01) turn = most * smooth(.7, .93, look.normalize().dot(dir));
        }
        Vec3 d = turn < .01 ? dir : dir.scale(Math.cos(turn)).add(side(dir).scale(Math.sin(turn))), from = turn < .01 ? at : at.add(dir.subtract(d).scale(pivot * size));
        lay(c, HIGH, from, () -> ShadeFlesh.beast(c, s.get(), from, d, size, k, 1));
    }

    /** Something dark over everything the camera sees. */
    static void veil(Canvas c, double a, float[] col) {
        if (a <= .005 || !c.soft()) return;
        lay(c, VEIL, c.camera(), () -> screen(c, a, col));
    }
    static void screen(Canvas c, double a, float[] col) {
        Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 m = c.camera().add(new Vec3(cam.getLookVector()).scale(.12)), u = new Vec3(cam.getLeftVector()).scale(.7), v = new Vec3(cam.getUpVector()).scale(.45);
        float al = (float) a;
        quad(c, m.subtract(u).subtract(v), m.add(u).subtract(v), m.add(u).add(v), m.subtract(u).add(v), col, al, al, al, al);
    }

    private static Vec3 side(Vec3 dir) { return new Vec3(-dir.z, 0, dir.x); }
    private static Vec3 turn(double a) { return new Vec3(Math.cos(a), 0, Math.sin(a)); }
    private static Vec3 look(Entity e, float p) { float y = (e instanceof LivingEntity l ? Mth.rotLerp(p, l.yHeadRotO, l.yHeadRot) : e.getYRot()) * Mth.DEG_TO_RAD; return new Vec3(-Math.sin(y), 0, Math.cos(y)); }
    private static Vec3 chest(Entity e, float p) { return e.getPosition(p).add(0, e.getBbHeight() * .6, 0); }
    /** How far a body has gone from where it was when this began, for what was put down round it. */
    private static Vec3 with(Canvas c, Active a, Vec3 put, Vec3 was) { Entity e = a.bound(c); return e == null ? put : put.add(e.getPosition(c.partial).subtract(was)); }
    private static float marked(Active a, Marks what, Canvas c, float t) { return t < 5 ? 1 : ClientShade.marked(a.entity(), what, c.partial); }

    /** Where a hand starts: at the feet of whoever sent it, if that is where it began, and it goes with them. */
    private static Vec3 feet(Canvas c, Active a, Vec3 from, int body) {
        Entity e = body < 0 ? null : c.level.getEntity(body);
        Object known = KNOWN.get(a);
        if (known == null) KNOWN.put(a, known = e != null && e.position().distanceToSqr(from) < 9 ? e.position() : NOBODY);
        if (e == null || !(known instanceof Vec3 was)) return from;
        Vec3 now = e.getPosition(c.partial);
        return new Vec3(now.x, Math.abs(now.y - was.y) < .01 ? from.y : Math.min(now.y, from.y + Math.max(0, now.y - was.y)), now.z);
    }

    /** What a piece bound to {@code body} makes of the edge of its shadow: 0, or up to 1 while something has it. */
    static float hot(int body, float partial) {
        double k = 0;
        for (Active a : SetPieceClient.on(body)) {
            double t = a.age(partial);
            k = Math.max(k, switch (a.piece()) {
                case SHADE_PUNCH, SHADE_RISE -> bump(t, 0, 2, 7, 16);
                case SHADE_WAIT, SHADE_KNEES, SHADE_SHOULDER -> bump(t, 0, 3, a.piece().ticks - 12, a.piece().ticks - 2);
                case SHADE_CUT -> bump(t, 0, 4, 12, 20);
                default -> 0;
            });
        }
        return (float) k;
    }

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), to = a.target(), dir = a.facing();
        double s = a.scale();
        switch (a.piece()) {
            case SHADE_SHORT -> { Vec3 from = feet(c, a, at, a.entity()); arm(c, from, to, bump(t, 0, 6, 8, 17), 1.1, .2, .7, 1); mark(c, to.add(0, .05, 0), UP, .4, ShadeBody.facing(dir), 2, .1, bump(t, 4, 7, 9, 15)); }
            case SHADE_TOUCH -> struck(c, at, to.subtract(at).normalize(), t * 1.1, s, a.seed() + (int) (a.start() % 97));
            case SHADE_HOLE -> { hole(c, at, .95 * s * bump(t, 0, 3, 8, 16), (int) (a.start() % 31)); rings(c, at, dir.x, t); }
            case SHADE_HOME -> home(c, a, t);
            case SHADE_FALL -> { hole(c, to, 1.15 * bump(t, 0, 2, 8, 16), 3); rings(c, to, 0, t - 1); mark(c, to.add(0, .05, 0), UP, .7 + .16 * t, 1, 5, .2, bump(t, 1, 3, 6, 14)); }
            case SHADE_SLIP, SHADE_ROAD -> road(c, a, t);
            case SHADE_SWING -> { Vec3 e = with(c, a, to, at); mark(c, HIGH, at.add(dir.scale(.6)).add(0, 1.1, 0), side(dir), .75, mixN(-1.6, .4, easeOut(t / 7)), 2, .2, bump(t, 0, 1, 4, 12)); struck(c, to.add(0, 1.1, 0), dir.scale(-1).add(0, .5, 0), t - 2, 1.2, 4); if (e == null) return; }
            case SHADE_RISE -> rise(c, a, t);
            case SHADE_TRIP -> trip(c, a, t);
            case SHADE_HAND -> creeping(c, a, t);
            case SHADE_SHUT -> shut(c, a, t);
            case SHADE_WAIT -> waiting(c, a, t);
            case SHADE_SHOULDER -> shoulder(c, a, t);
            case SHADE_BURST -> burst(c, a, t);
            case SHADE_GRIP -> grip(c, a, t);
            case SHADE_ARM -> caughtArm(c, a, t);
            case SHADE_PULL -> pull(c, a, t);
            case SHADE_EYES -> eyes(c, a, t);
            case SHADE_SPAT -> spat(c, a, t);
            case SHADE_SNARE -> snare(c, a, t);
            case SHADE_PALM -> palm(c, a, t);
            case SHADE_COVER -> cover(c, a, t);
            case SHADE_DUSK -> dusk(c, a, t);
            case SHADE_TAKE -> flame(c, at, hand(c, a, to), t / 9, 1 - smooth(8, 12, t));
            case SHADE_SET -> { if (t < 12) flame(c, at, to, t / 7, 1 - smooth(7, 11, t)); }
            case SHADE_THROWN -> thrown(c, a, t);
            case SHADE_FLARE -> flare(c, a, t);
            case SHADE_CROC -> crocodile(c, a, t);
            case SHADE_BITE -> bite(c, a, t);
            case SHADE_STAG -> stag(c, a, t);
            case SHADE_SHELL -> shell(c, a, t);
            case SHADE_HERON -> heron(c, a, t);
            case SHADE_PUNCH -> punch(c, a, t);
            case SHADE_DUCK -> { hole(c, at, .8 * bump(t, 0, 2, 4, 10), 2); hole(c, to, .8 * bump(t, 2, 4, 6, 13), 5); slide(c, at, to, smooth(0, 7, t), bump(t, 0, 1, 7, 12)); mark(c, to.add(0, .05, 0), UP, .6 + .07 * t, ShadeBody.facing(dir), 2.4, .16, bump(t, 3, 5, 7, 13)); }
            case SHADE_UPPERCUT -> uppercut(c, a, t);
            case SHADE_KNEES -> knees(c, a, t);
            case SHADE_STANDS -> { rings(c, at, 0, t); hole(c, at, 1.1 * bump(t, 0, 4, 9, a.piece().ticks), 6); for (int i = 0; i < 2; i++) mark(c, at.add(0, .05, 0), UP, 1.5 - .06 * t, .8 + i * Math.PI, 2.4, .22, bump(t, 0, 3, 7, 14)); }
            case SHADE_THROUGH -> struck(c, at, dir, t, 1, 8);
            case SHADE_RUNS -> { rings(c, at, 0, t); hole(c, at, .9 * bump(t, 0, 2, 5, 13), 4); struck(c, at.add(0, .2, 0), new Vec3(0, 1, 0), t, .8, 11); }
            case SHADE_CAUGHT -> caught(c, a, t);
            case SHADE_SHEET -> sheeted(c, a, t);
            case SHADE_MOTHS -> moths(c, a, t);
            case SHADE_PUPPETS -> puppets(c, a, t);
            case SHADE_LOW_SUN -> lowSun(c, a, t);
            case SHADE_DRAGGED -> { Entity e = a.bound(c); if (e != null) arm(c, to, ground(c, e.getPosition(c.partial)), 1, .9, 0, .05, bump(t, -1, 1, a.seed() - 3, a.seed() + 3)); }
            case SHADE_CUT -> cut(c, a, t);
            case SHADE_LOOSE_HIT -> { Vec3 d = to.subtract(at).normalize(); struck(c, to, d, t, 1.2, 13 + (int) (a.start() % 40)); mark(c, HIGH, at.add(d.scale(.5)).add(0, .3, 0), side(d), .8, mixN(1.9, 0, easeOut(t / 5)), 1.6, .2, bump(t, 0, 1, 4, 10)); }
            case SHADE_ULT_FALLS -> fallsFirst(c, a, t);
            case SHADE_FALLS_DOWN -> { Entity e = a.bound(c); if (e != null) { mark(c, at.add(0, .05, 0), UP, .4 + .1 * t, .5, 4.4, .16, bump(t, 1, 3, 5, 12)); if (t > 10) mark(c, e.getPosition(c.partial).add(0, .05, 0), UP, .4 + .12 * (t - 10), 2, 5, .2, bump(t, 10, 12, 14, 22)); } }
            case SHADE_ULT_HANDS -> cupped(c, a, t);
            case SHADE_THROWN_BACK -> { for (int i = 0; i < 6; i++) { double r = 5 + 9 * easeOut((t - i % 2 * 2) / 18); mark(c, at.add(0, .1 + .5 * (i % 3), 0), UP, r, i * TAU / 6 + .3 * (i % 2), .9, .7, bump(t, 0, 2, 7, 22)); } if (c.glow()) c.glow(at.add(0, 1.5, 0), (float) (5 + .4 * t), MOON, (float) (.35 * (1 - smooth(0, 10, t)))); }
            case SHADE_ULT_NIGHT -> night(c, a, t);
            default -> { }
        }
    }
    private static Vec3 ground(Canvas c, Vec3 at) { double g = Shadows.ground(c.level, at.x, at.y + .1, at.z, .6, 12); return Double.isNaN(g) ? at : new Vec3(at.x, g, at.z); }

    // ---- Underhand

    /** The hand on its way: what everybody sees coming. */
    private static void creeping(Canvas c, Active a, float t) {
        Vec3 from = feet(c, a, a.origin(), a.seed()), to = a.target();
        double far = Math.hypot(a.origin().x - to.x, a.origin().z - to.z);
        int touch = ShadeGeometry.touch(far);
        double k = ShadeGeometry.crept(t, far) * (1 - smooth(touch + 6, Math.min(touch + 17, a.piece().ticks), t));
        double bow = (hash(a.seed(), (int) (a.start() % 13)) - .5) * Math.min(1.6, far * .16);
        arm(c, from, to, k, 1.55 * a.scale(), bow, .4 + .6 * smooth(touch * .4, touch, t) - .7 * smooth(touch, touch + 3, t), 1);
        mark(c, to.add(0, .05, 0), UP, .5 * a.scale() + .05 * (t - touch), ShadeBody.facing(a.facing()), 2.6, .14, bump(t, touch - 2, touch, touch + 2, touch + 8));
    }
    private static void trip(Canvas c, Active a, float t) {
        double far = Math.hypot(a.origin().x - a.target().x, a.origin().z - a.target().z);
        int touch = ShadeGeometry.touch(far);
        double k = ShadeGeometry.crept(t, far), on = bump(t, 0, 2, touch + 1, touch + 7), w = t * .9;
        Vec3 at = a.origin().lerp(a.target(), k), dir = a.facing(), s = side(dir);
        if (c.soft() && on > .01) lay(c, LOW, at, () -> ShadeBody.lone(c, person(2.3 + .7 * Math.sin(w), 2.3 - .7 * Math.sin(w), .6 * Math.sin(w), -.6 * Math.sin(w)), laid(c, at, dir, 1.3, .95), lit(c, at), .9, on, at));
        for (int i = -1; i <= 1; i += 2) hand(c, a.target().add(s.scale(i * .75)), s.scale(-i), bump(t, touch - 3, touch, touch + 4, touch + 8), .95, 1, new Riser().wrist(.4).side(i));
        for (int i = 0; i < 3; i++) mark(c, a.origin().lerp(a.target(), Math.max(0, k - .1 * i)).add(0, .05, 0), UP, .7 + .15 * i, ShadeBody.facing(dir), 2, .2, on * (1 - .3 * i) * .7);
    }
    /** A flat thing lying at {@code at} with its head along {@code dir}: v = {@code mid} is over the spot. */
    private static Lay laid(Canvas c, Vec3 at, Vec3 dir, double k, double mid) { Lay on = ShadeShapes.ground(c, at, side(dir), dir); return (u, v, o) -> on.at(u * k, (v - mid) * k, o); }
    private static double lit(Canvas c, Vec3 at) { return Shadows.lit(c.level, at.add(0, .1, 0)) ? 1 : 0; }

    /** Up behind them, and over: it strikes as the piece is {@link ShadeGeometry#RISE} old. */
    private static void rise(Canvas c, Active a, float t) {
        Vec3 at = with(c, a, a.origin(), a.target());
        double big = Math.clamp(a.scale(), .8, 2.2), tall = a.bound(c) == null ? 1 : Math.clamp(a.bound(c).getBbHeight() / 1.9, .55, 1.7);
        hand(c, at, a.facing(), bump(t, -1, ShadeGeometry.RISE - 1, 11, 19), .02 + 1.05 * bump(t, ShadeGeometry.RISE - 2, ShadeGeometry.RISE, ShadeGeometry.RISE + 4, 14), (1.15 + .5 * big) * tall, new Riser());
        mark(c, at.add(0, .05, 0), UP, .45 + .05 * t, ShadeBody.facing(a.facing()), 3, .16, bump(t, 0, 2, 5, 12));
    }
    private static void shut(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) == null ? a.origin() : a.at(c);
        double s = a.scale();
        Vec3 way = ShadeBody.level(at.subtract(c.camera())), d = side(way);
        if (s > 1.2) {
            // The first blow at somebody sheltered: it lands on the shadow over them.
            for (int i = -1; i <= 1; i += 2) hand(c, at.add(d.scale(i * .8)), d.scale(-i), bump(t, 0, 2, 7, 14), .5 + .4 * smooth(1, 4, t), 1.25, new Riser().side(i).wrist(.7));
            struck(c, at.add(0, 1.2, 0), way.scale(-1), t, 1.1, 5);
        } else hand(c, at.subtract(d.scale(.4)), d, bump(t, 0, 3, 7, 14), smooth(2, 6, t), 1.1 * s, new Riser().wrist(.45));
        mark(c, at.add(0, .05, 0), UP, .7 - .03 * t, 1, 4.6, .12, bump(t, 3, 5, 6, 12));
    }
    private static void waiting(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        Held by = ClientReserves.get(a.seed(), "shade");
        if (foe == null || by == null) return;
        double on = t < 3 ? 1 : by.eased(ShadeService.WAITING, c.partial), k = smooth(0, 3, t) * on;
        if (k <= .01) return;
        Vec3 at = ground(c, foe.getPosition(c.partial)), from = feet(c, a, a.target(), a.seed());
        arm(c, from, at, k, 1.7 + .35 * smooth(0, ShadeGeometry.WAIT, t), 0, .7 - .3 * (.5 + .5 * Math.sin(t * .35)), 1);
        // How long it has waited: a mark for every half second.
        for (int i = 0; i < 6; i++) mark(c, at.add(0, .05, 0), UP, 1.05, i * TAU / 6 - 1.4, .8, .13, smooth(i * 10, i * 10 + 5, t) * k);
    }
    private static void shoulder(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        if (foe == null) return;
        Vec3 at = with(c, a, a.target(), a.origin()), dir = a.origin().subtract(a.target()).multiply(1, 0, 1).normalize();
        double tall = Math.clamp(foe.getBbHeight() / 1.9, .5, 2), tap = .3 * Math.max(0, Math.sin((t - 4) / 5 * Math.PI)) * bump(t, 4, 5, 13, 14);
        hand(c, at, dir, bump(t, 0, 4, 14, 22), .25 + tap, 1.05 * tall, new Riser().wrist(1).open(.15));
        for (int i = 0; i < 2; i++) { double e = t - 6 - i * 5; if (e > 0) mark(c, HIGH, foe.getPosition(c.partial).add(0, foe.getBbHeight() * .82, 0).subtract(dir.scale(.25)), side(dir), .2 + .05 * e, 1, 2, .08, 1 - e / 6); }
    }
    private static void burst(Canvas c, Active a, float t) {
        double r = a.scale(), open = bump(t, -1, 3, 11, 21);
        Vec3 at = a.origin();
        hole(c, at, r * .36 * open, 7);
        // Five fingers, a yard wide: the hand you were falling into, coming up.
        for (int i = 0; i < 5; i++) {
            double th = i * TAU / 5 + .35 + .2 * Math.sin(i * 3), length = r * (.95 + .12 * Math.sin(i * 5));
            Vec3 d = turn(th), foot = at.add(d.scale(r * .27));
            lay(c, HIGH, at.add(d.scale(r * .6)), () -> {
                double l = length * mixN(.5, 1, open);
                Lay m = sheet(foot, d, v -> (.55 + .95 * smooth(0, l * .5, v) - .45 * smooth(l * .68, l, v)) * open, l, 18);
                ShadeFlesh.Bones b = ShadeFlesh.digit(l, .11 * r, .03 * r).over(m);
                ShadeFlesh.seated(c, b, foot, .17 * r * open, open, 1);
                ShadeFlesh.dark(c, b, new ShadeFlesh.Look().a(smooth(0, .25, open)).ground(foot.y).melt(.15 * r));
            });
        }
        for (int i = 0; i < 4; i++) mark(c, at.add(0, .06, 0), UP, r * (.4 + .75 * easeOut(t / 12)), i * TAU / 4 + .4, 1.2, .3, bump(t, 0, 2, 5, 15));
    }

    // ---- Go Under

    /** One of theirs on its way home over the ground, on its own feet. */
    private static void home(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        double ticks = Math.max(4, a.scale() * 40), k = t / ticks;
        if (e == null || k > 1 || !c.soft()) return;
        // Over the ground, whatever they were sent from: one let go high up walked home through the sky.
        Vec3 end = ground(c, e.getPosition(c.partial)), over = a.origin().lerp(end, smooth(0, 1, k) * .5 + k * .5), dir = ShadeBody.level(end.subtract(a.origin()));
        double g = Shadows.ground(c.level, over.x, Math.max(over.y, end.y) + .1, over.z, .6, 16);
        if (Double.isNaN(g)) return;
        Vec3 at = new Vec3(over.x, g, over.z);
        if (at.distanceToSqr(c.cx, c.cy, c.cz) > 40 * 40) return;
        double w = t * .7;
        lay(c, LOW, at, () -> ShadeBody.lone(c, person(.6 * Math.sin(w), -.6 * Math.sin(w), .55 * Math.sin(w), -.55 * Math.sin(w)), laid(c, at, dir, .8, .95), lit(c, at), .7, smooth(0, 3, t) * (1 - smooth(.93, 1, k)), at));
    }
    private static void slide(Canvas c, Vec3 from, Vec3 to, double k, double a) {
        if (a <= .01) return;
        Vec3 at = from.lerp(to, k), dir = ShadeBody.level(to.subtract(from));
        lay(c, LOW, at, () -> ShadeBody.lone(c, person(2.7, 2.7, .1, .1), laid(c, at, dir, 1, .95), lit(c, at), 1, a, at));
    }
    /** From one shadow to another: what goes along it is themselves ({@link ShadeBody}); this is the wash they leave. */
    private static void road(Canvas c, Active a, float t) {
        boolean road = a.piece() == Piece.SHADE_ROAD;
        double ticks = Math.max(2, a.scale() * (road ? 40 : 10)), k = Math.clamp(t / ticks, 0, 1), gone = 1 - smooth(ticks, ticks + 12, t);
        Vec3 from = a.origin(), to = a.target(), dir = a.facing();
        double length = Math.hypot(to.x - from.x, to.z - from.z), wide = road ? .26 : .16;
        if (gone <= 0) return;
        if (road && c.soft()) lay(c, LOW, from, () -> {
            // Their own evening shadow, right across the land, and them running down the middle of it.
            Vec3 s = side(dir);
            double tall = length / 1.95;
            Lay on = (u, v, o) -> {
                double x = Math.clamp(v / 1.95, 0, 1), y = mixN(from.y, to.y, x), px = from.x + dir.x * v * tall + s.x * u * (1 + 1.4 * x), pz = from.z + dir.z * v * tall + s.z * u * (1 + 1.4 * x), g = height(c.level, px, y + .05, pz);
                if (Double.isNaN(g)) g = Shadows.ground(c.level, px, y, pz, 12, 16);
                o[0] = px; o[1] = (Double.isNaN(g) ? y : g) + .03 + .002 * Math.hypot(px - c.cx, pz - c.cz); o[2] = pz;
            };
            ink(c, rows(person(.12, .12, .05, .05), .014, 150), on, new Ink().a(gone * smooth(0, 4, t)).rim(.4).w(.05).light(1, 0).soft(v -> .02 + .07 * v).most(340).deep((u, v) -> .08 + .9 * Math.max(0, 1 - Math.abs(v / 1.95 - k) * 7) + .1 * v));
        });
        for (int i = 0; i < 3; i++) {
            double x = Math.clamp(k - (road ? .02 : .09) * i, 0, 1);
            Vec3 at = ground(c, from.lerp(to, x).add(0, .4, 0));
            mark(c, at.add(0, .06, 0), UP, .7 + .18 * i, ShadeBody.facing(dir), 2.1, wide, bump(t, 0, 2, ticks, ticks + 5) * (1 - .3 * i));
        }
        rings(c, from, 0, t); rings(c, to, 0, t - ticks);
        hole(c, from, .95 * bump(t, -2, 1, 4, 11), 9); hole(c, to, .95 * bump(t, ticks - 3, ticks, ticks + 4, ticks + 11), 3);
    }

    // ---- Stay Put

    private static void grip(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        float p = c.partial;
        double life = Math.max(12, a.seed()), held = marked(a, Marks.GRIPPED, c, t), sunk = ClientShade.marked(a.entity(), Marks.SUNK, p), tall = Math.clamp(e.getBbHeight() / 1.9, .5, 2.2) * a.scale();
        if (held <= .01) return;
        Vec3 at = ground(c, e.getPosition(p));
        double r = e.getBbWidth() * .5 + .3;
        int n = sunk > .1 ? 7 : 5;
        for (int i = 0; i < n; i++) {
            Vec3 d = turn(i * TAU / n + .5 + a.seed());
            double up = bump(t, i * .7 - 1, 5 + i * .7, life - 2, life + 8) * held;
            hand(c, at.add(d.scale(r)), d.scale(-1), up, smooth(4 + i * .7, 9 + i * .7, t) * (.75 + .1 * Math.sin(t * .4 + i)), (.85 + .2 * (i % 2)) * tall * (1 - .35 * Math.min(1, sunk)), new Riser().wrist(.35 + .21 * (i % 3)).side(i % 2 == 0 ? -1 : 1));
        }
        if (sunk <= .05) hole(c, at, r * 1.05 * smooth(0, 5, t) * held * (1 - smooth(life, life + 8, t)), a.entity());
        rings(c, at, 0, t);
    }
    /** Its own shadow has it by the wrist. */
    private static void caughtArm(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        double k = marked(a, Marks.ARMED, c, t) * bump(t, -1, 4, a.seed(), a.seed() + 8), tall = Math.clamp(e.getBbHeight() / 1.9, .5, 2.2);
        Vec3 d = look(e, c.partial), s = side(d), at = ground(c, e.getPosition(c.partial)).add(s.scale(e.getBbWidth() * .5 + .5)).add(d.scale(.3));
        hand(c, at, s.scale(-1), k, .75 + .1 * Math.sin(t * .5), .72 * tall, new Riser().wrist(1.35));
        if (t < 12) struck(c, chest(e, c.partial).add(s.scale(.4)), s, t - 2, .8, 6);
    }
    /** Hands up out of a flyer's shadow, however high it is, and down again with it. */
    private static void pull(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e) || !c.soft()) return;
        double life = a.seed(), on = marked(a, Marks.GRIPPED, c, t) * (1 - smooth(life, life + 8, t));
        if (on <= .01) return;
        Vec3 q = chest(e, c.partial), foot = ground(c, e.getPosition(c.partial));
        if (q.y - foot.y > 48) foot = a.origin();
        double held = smooth(8, 12, t);
        for (int i = 0; i < 3; i++) {
            double th = .4 + i * 2.1, k = smooth(i, 7 + i, t) * on;
            if (k <= .01) continue;
            Vec3 o = foot.add(turn(th).scale(.55)), to = q.add(turn(th).scale(e.getBbWidth() * .5)).subtract(o);
            double hd = Math.hypot(to.x, to.z), inc = Math.atan2(Math.max(.3, to.y), hd), tall = Math.max(1.5, Math.hypot(hd, to.y) + .35) * k, arm = Math.max(.1, tall - 1.15), sway = .22 * Math.sin(t * .13 + i * 2) * k;
            Vec3 d = hd < .1 ? turn(th + 2) : new Vec3(to.x / hd, 0, to.z / hd), s = side(d);
            Lay m = (u, v0, out) -> {
                double v = v0 + arm, x = v / tall, over = held * 1.3 * smooth(arm + .4, arm + 1.3, v), hz = v * Math.cos(inc) * smooth(0, 1, x) + .35 * over, w = u + sway * Math.sin(Math.PI * Math.clamp(x, 0, 1));
                out[0] = o.x + d.x * hz + s.x * w; out[1] = o.y + Math.max(.03, v * Math.sin(inc) - .25 * over); out[2] = o.z + d.z * hz + s.z * w;
            };
            lay(c, HIGH, o, () -> {
                ShadeFlesh.Bones b = ShadeFlesh.hand(.9 - .6 * held, 1.1, 1, arm, 1.25, .3 + 1.3 * held, .13, .3, .8).over(m);
                ShadeFlesh.seated(c, b, o, .4 * k, k, 1);
                ShadeFlesh.dark(c, b, new ShadeFlesh.Look().a(smooth(0, .2, k)).ground(o.y).melt(.5).most(340));
            });
        }
        hole(c, foot, .9 * smooth(0, 5, t) * on, a.entity());
    }
    /** Two hands from behind, over its eyes. */
    private static void eyes(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        double life = a.seed(), k = bump(t, 0, 4, life, life + 7), size = Math.clamp(e.getBbWidth() / .6, .5, 2.4) * .56;
        Vec3 d = look(e, c.partial), s = side(d), eye = e.getEyePosition(c.partial).add(d.scale(e.getBbWidth() * .45 + .09));
        arm(c, a.origin(), ground(c, e.getPosition(c.partial)), smooth(0, 5, t) * (1 - smooth(8, 18, t)), 1.2, .3, .5, 1);
        for (int i = -1; i <= 1; i += 2) {
            int n = i;
            Vec3 at = eye.add(s.scale(i * size * mixN(1.5, .62, k))).add(0, -size * .16, 0).add(d.scale(i * .012));
            if (k > .01) lay(c, HIGH, at, () -> {
                // Come from behind, out of nothing: past the wrist it thins out to none.
                Vec3 way = s.scale(-n).add(d.scale(-.12)).normalize();
                ShadeFlesh.Bones b = ShadeFlesh.hand(.12, 1, 1, .5, 1, .35, .1, .03, 1.1).over((u, v, o) -> { o[0] = at.x + way.x * v * size; o[1] = at.y - u * size; o[2] = at.z + way.z * v * size; }).thick(size);
                ShadeFlesh.dark(c, b, new ShadeFlesh.Look().a(smooth(0, .3, k)).fine(.004));
            });
        }
    }
    private static void spat(Canvas c, Active a, float t) {
        Vec3 at = ground(c, a.origin());
        double r = a.bound(c) == null ? .9 : a.bound(c).getBbWidth() * .8 + .45;
        hole(c, at, r * bump(t, -3, 1, 5, 15), a.entity());
        rings(c, at, 0, t);
        struck(c, at.add(0, .3, 0), new Vec3(.1, 1, 0), t, 1.1 + .4 * a.scale(), 9);
        for (int i = 0; i < 3; i++) hand(c, at.add(turn(i * 2.1).scale(r * .9)), turn(i * 2.1), bump(t, -1, 2, 5, 12), 0, .7, new Riser().wrist(.4).open(1));
    }
    /** A hand left lying in somebody else's shadow. Whoever left it sees it plainly; anyone else has to look. */
    private static void snare(Canvas c, Active a, float t) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (!c.soft() || self == null) return;
        boolean mine = self.getId() == a.seed() || c.level.getEntity(a.seed()) instanceof Player o && Allies.allied(self, o);
        double k = bump(t, 4, 12, ShadeGeometry.SNARE, ShadeGeometry.SNARE + 10), th = hash(a.seed(), (int) (a.start() % 51)) * TAU, twitch = .06 * Math.max(0, Math.sin(t * .11)) * Math.sin(t * .9);
        Vec3 at = a.origin(), d = turn(th + twitch);
        lay(c, LOW, at, () -> { Lay on = laid(c, at, d, 1.3, .45); ink(c, handRows(.85 + .15 * Math.sin(t * .05), 1.15, 1, .3), on, new Ink().kept(3).a(k * (mine ? 1 : .6)).rim(mine ? .7 : .15).w(.03).light(.7, .6).soft(v -> .025 + .12 * (1 - smooth(-.3, .2, v))).fine(.01).deep((u, v) -> .3 - .3 * Math.hypot(u, v - .3))); });
    }
    /** A great hand under whoever is falling: it takes the weight, and lets them down. */
    private static void palm(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        Vec3 at = e.getPosition(c.partial), foot = ground(c, at);
        double high = Math.max(0, at.y - foot.y - .06), k = smooth(0, 5, t), h = high * k, on = Math.min(1, smooth(.03, .5, high) + 1 - smooth(4, 10, t)) * (1 - smooth(a.piece().ticks - 10, a.piece().ticks, t)) * smooth(0, 2, t);
        if (on <= .01) return;
        Vec3 d = turn((a.entity() * 37 % 360) * Mth.DEG_TO_RAD), from = foot.subtract(d.scale(1.5));
        double length = h + 3.4, w = .32;
        lay(c, HIGH, at, () -> {
            Lay m = sheet(from, d, s -> 1.5 * (1 - smooth(h - .5, h + .5, s)) * (h > .3 ? 1 : h / .3) + .85 * smooth(h + 2.1, h + 3.2, s), length, 48);
            // Cupped: its edges stand higher than its middle.
            ShadeFlesh.Bones b = ShadeFlesh.hand(.9, 1.1, 1, h + .15, 2.5, .3, .11, w * 1.4, .8).over((u, v, o) -> { m.at(u, v + h + .15, o); o[1] += .32 * u * u * smooth(0, .8, v + .15); });
            ShadeFlesh.seated(c, b, from, .5, on, 1);
            ShadeFlesh.dark(c, b, new ShadeFlesh.Look().a(on).ground(from.y).melt(.45).most(380));
        });
        hole(c, from, .9 * on, 4);
        if (t < 14) for (int i = 0; i < 2; i++) mark(c, HIGH, at.add(0, -.05, 0), new Vec3(0, 1, .001), .9 + .1 * t, i * Math.PI + .5, 2.6, .2, bump(t, 3, 5, 7, 14));
    }

    // ---- Lights Out

    private static void cover(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) == null ? a.origin() : chest(a.bound(c), c.partial);
        for (int i = 0; i < 2; i++) mark(c, HIGH, at, new Vec3(0, 1, .001), .38 * a.scale() + .07 * Math.max(0, t - 5), i * Math.PI + t * .1, 2.6, .12, bump(t, 4, 6, 8, 17));
        if (c.glow()) c.glow(at, .8F, FLAME, (float) (.5 * (1 - smooth(1, 7, t))));
        if (!(a.bound(c) instanceof Entity e)) return;
        // A fuse is a light too.
        Vec3 foot = e.getPosition(c.partial), way = ShadeBody.level(foot.subtract(c.camera()));
        for (int i = -1; i <= 1; i += 2) hand(c, foot.add(way.scale(i * .7)), way.scale(-i), bump(t, 0, 5, 16, 25), .25 + .7 * smooth(3, 7, t), 1.3 * Math.max(.6, e.getBbHeight() / 1.7), new Riser().wrist(.75).open(.6).side(i));
    }
    /** Drawn in from every side, like a cloth by its edges. */
    private static void dusk(Canvas c, Active a, float t) {
        double r = a.scale(), k = easeOut(t / 16);
        for (int i = 0; i < 9; i++) mark(c, ground(c, a.origin()).add(0, .07, 0), UP, r * mixN(1.15, .25 + .1 * (i % 3), k), i * TAU / 9 + .25 * (i % 2), .5, .12 + .02 * r, bump(t, 0, 3, 9, 18));
    }
    /** Where a carried light is: in the hand of whoever has it. */
    private static Vec3 hand(Canvas c, Active a, Vec3 or) {
        Entity e = a.bound(c);
        if (e == null) return or;
        var limbs = com.jayptucker.heroesevolved.client.BodyTrace.of(e);
        return limbs != null && limbs.hand[0] != null ? limbs.hand[0] : e.getPosition(c.partial).add(0, 1, 0);
    }
    private static void flame(Canvas c, Vec3 from, Vec3 to, double k, double a) {
        if (!c.glow() || a <= 0) return;
        for (int i = 0; i < 5; i++) {
            double x = Math.clamp(k - i * .07, 0, 1);
            Vec3 at = from.lerp(to, smooth(0, 1, x)).add(0, .8 * Math.sin(Math.PI * x), 0);
            c.glow(at, (float) (.42 - .06 * i), FLAME, (float) (a * (.6 - .11 * i)));
            if (i == 0) c.glow(at, .15F, MOON, (float) a);
        }
    }
    private static Vec3 flown(Active a, double t) { Vec3 v = a.target().subtract(a.origin()); return a.origin().add(v.scale(t)).add(0, -.025 * t * Math.max(0, t - 1), 0); }
    private static void thrown(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        for (Active f : SetPieceClient.running(Piece.SHADE_FLARE)) if (f.start() >= a.start() && f.origin().distanceToSqr(flown(a, f.start() - a.start())) < 9) return;
        for (int i = 0; i < 6; i++) if (t - i * .5 > 0) c.glow(flown(a, t - i * .5), .5F - .06F * i, FLAME, .7F - .11F * i);
        c.glow(flown(a, t), .2F, MOON, 1);
    }
    private static void flare(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        if (c.glow()) { c.glow(at, (float) (1 + a.scale() * .7 * easeOut(t / 5)), MOON, (float) (.9 * (1 - smooth(1, 12, t)))); c.glow(at, 1.2F, FLAME, (float) (.8 * (1 - smooth(4, 16, t)))); }
        // Every shadow is driven off from it.
        Vec3 g = ground(c, at);
        for (int i = 0; i < 8; i++) {
            Vec3 d = turn(i * TAU / 8 + .2);
            double r = a.scale() * easeOut(t / 10);
            mark(c, g.add(0, .06, 0), UP, r, ShadeBody.facing(d), .5, .35, bump(t, 0, 1, 4, 12));
        }
    }

    // ---- Hand Shadows

    /** Until it bites it goes with whoever it is under, as the server's does. */
    private static Vec3 under(Canvas c, Active a, float t) {
        Object known = KNOWN.get(a);
        if (known == null) {
            LivingEntity by = a.bound(c) instanceof LivingEntity l ? l : null;
            known = c.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(a.origin(), 4, 4, 4), e -> e != by && !(e instanceof Player o && by instanceof Player q && Allies.allied(q, o))).stream()
                    .min(Comparator.comparingDouble(e -> e.position().distanceToSqr(a.origin()))).<Object>map(Entity::getId).orElse(NOBODY);
            KNOWN.put(a, known);
        }
        if (!(known instanceof Integer id) || !(c.level.getEntity(id) instanceof LivingEntity e)) return a.origin();
        Vec3 to = ground(c, e.getPosition(c.partial)).subtract(a.origin());
        double most = .16 * t;
        return a.origin().add(to.length() < most ? to : to.normalize().scale(most));
    }
    private static void crocodile(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, Piece.SHADE_BITE, 0) && SetPieceClient.running(Piece.SHADE_BITE).stream().anyMatch(b -> b.entity() == a.entity() && b.seed() == a.seed() && b.start() >= a.start())) return;
        // A jaw from an earlier press would open again with the next one: only the newest is up.
        for (Active o : SetPieceClient.running(a.piece())) if (o.entity() == a.entity() && o.start() > a.start()) return;
        Held by = ClientReserves.get(a.entity(), "shade");
        double k = smooth(0, ShadeGeometry.CROC_UP - 1, t) * (t < 6 || by == null ? 1 : smooth(0, 1, by.eased(ShadeService.JAWS, c.partial)));
        double size = a.scale() * HandShadows.grown(t), open = smooth(1, 12, t) * (1 + .04 * Math.sin(t * .7));
        Vec3 d = a.facing(), at = under(c, a, t).subtract(d.scale(1.45 * size));
        creature(c, a, () -> ShadeFlesh.crocodile(open), at, d, size, k, 1.45, .4);
    }
    private static void bite(Canvas c, Active a, float t) {
        int in = ShadeGeometry.CROC_BITE - ShadeGeometry.CROC_UP;
        double size = a.scale(), open = (1 - smooth(in - 1.5, in + .5, t)) * mixN(1, 1.12, smooth(0, in - 2, t)) + .07 * bump(t, in + 1, in + 3, in + 4, in + 7), k = 1 - smooth(in + 7, a.piece().ticks, t);
        Vec3 d = a.facing(), at = a.origin().subtract(d.scale(1.45 * size));
        creature(c, a, () -> ShadeFlesh.crocodile(open), at, d, size, k, 1.45, .4);
        if (a.seed() == 0) struck(c, a.origin().add(0, .5 * size, 0), side(d).add(0, .8, 0), (t - in) * 1.4, 1.1 + .4 * size, 3);
    }
    private static void stag(Canvas c, Active a, float t) {
        Vec3 way = a.target().subtract(a.origin()), d = a.facing();
        double far = way.length(), run = Math.min(far, t * ShadeGeometry.STAG_SPEED), end = Math.min(ShadeGeometry.STAG_TICKS, far / ShadeGeometry.STAG_SPEED), k = bump(t, -1, 4, end, end + 11);
        Vec3 at = ground(c, a.origin().add(way.scale(far < .01 ? 0 : run / far)).add(0, .3, 0));
        double toss = -.5 * smooth(2, 7, t) * (1 - smooth(end, end + 4, t));
        // Up goes its head whenever there is somebody on it.
        if (c.soft()) for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at.add(d.scale(1.6 * a.scale())), 3 * a.scale(), 6, 3 * a.scale()), e -> e.getId() != a.entity() && e.hurtTime > 0)) { double q = e.hurtTime / 10.0; toss += 1.4 * Math.sin(Math.PI * Math.clamp(q, 0, 1)); break; }
        double tossed = Math.clamp(toss, -.6, .7);
        creature(c, a, () -> ShadeFlesh.stag(-t * .85, tossed), at.subtract(d.scale(.8 * a.scale())), d, a.scale(), k, .8, .35);
        for (int i = 0; i < 2; i++) mark(c, at.subtract(d.scale(.8 + .8 * i)).add(0, .05, 0), UP, .7 + .2 * i, ShadeBody.facing(d), 1.8, .16, .7 * k * (1 - .4 * i));
    }
    /** Each plate of the Tortoise is a little domed, so the sun is on one side of every one. */
    private static Field hide(double R, double th, Vec3 sun) {
        double q = R / 1.75, x = Math.cos(th), z = Math.sin(th);
        return (u, v) -> {
            boolean low = v < 1.25 * q;
            double e = v / R, a = .7 * u / ((low ? .55 : .36) * q), b = .7 * (v / q - (low ? .66 : 1.75)) / .55, out = Math.cos(e) - b * Math.sin(e), nx = x * out - z * a, ny = Math.sin(e) + b * Math.cos(e), nz = z * out + x * a, l = Math.sqrt(nx * nx + ny * ny + nz * nz);
            return (.06 + .94 * Math.pow(Math.max(0, (nx * sun.x + ny * sun.y + nz * sun.z) / l), 1.8) + .25 * Math.pow(Math.max(0, ny / l), 2)) * (.8 + .2 * Math.sin(9 * Math.max(Math.abs(a), Math.abs(b)) / .7));
        };
    }
    private static void shell(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        double R = a.scale(), life = ShadeGeometry.SHELL_TICKS, k = bump(t, 0, ShadeGeometry.SHELL_SHUTS, life, life + 10), g = R / 1.75 * smooth(-2, 4, t) * (1 - smooth(life + 1, life + 11, t));
        Vec3 at = a.origin();
        // The tortoise itself, flat on the ground round them: head, feet and tail.
        if (g > .02) lay(c, LOW, at, () -> {
            List<double[]> p = new ArrayList<>();
            p.add(round(0, 0, 1.78 * g, 34)); p.add(limb(new double[]{1.5 * g, 0, 2.35 * g, .03}, .3 * g, .22 * g)); p.add(round(2.5 * g, .03, .34 * g, 16));
            for (int i = 0; i < 4; i++) { double x = i < 2 ? 1.25 : -1.25, y = i % 2 == 0 ? 1.25 : -1.25; p.add(round(x * g, y * g, .42 * g, 14)); p.add(round(x * 1.3 * g, y * 1.26 * g, .33 * g, 14)); }
            p.add(new double[]{-1.6 * g, .2 * g, -2.3 * g, 0, -1.6 * g, -.2 * g});
            ink(c, rows(p, .07), ShadeShapes.ground(c, at), new Ink().a(Math.min(1, g)).rim(.35).soft(.1).deep(.15).fine(.018).most(280));
        });
        if (k <= .01) return;
        int n = 8;
        double arc = Math.PI * R / 2, q = R / 1.75;
        boolean inside = c.camera().distanceToSqr(at) < R * R * 1.05;
        Vec3 sun = ShadeFlesh.toLight(c, at);
        for (int i = 0; i < n; i++) {
            double th = i * TAU / n + .2, kk = smooth(0, 1, Math.clamp(k * 1.5 - .06 * i, 0, 1));
            Vec3 out = turn(th), foot = at.add(out.scale(R));
            int nth = i;
            if (kk <= .01) continue;
            lay(c, HIGH, at.add(out.scale(R * .8)).add(0, R * .4, 0), () -> {
                Lay m = sheet(foot, out.scale(-1), s -> (Math.PI / 2 * (1 - s / arc) + .12) * kk, arc, 16);
                double[] plate = new double[44];
                for (int j = 0; j <= 10; j++) { double x = j / 10.0, w = Math.PI * R / n * Math.cos(x * Math.PI / 2 * .985) * 1.02; plate[j * 2] = -w; plate[j * 2 + 1] = x * arc; plate[42 - j * 2] = w; plate[43 - j * 2] = x * arc; }
                double al = smooth(0, .2, kk) * (inside ? .5 : 1);
                // Eight of each, and what lies on them changes no faster than the sun, so they are painted once.
                Rows whole = rows(List.of(plate), .14 * q);
                whole.key = List.of("plate", R);
                ink(c, whole, m, new Ink().kept(inside ? 2 : 1).rim(0).a(al).wide(.6).deep(inside ? .5 : .05));
                Lay up = (u, v, o) -> { m.at(u, v, o); o[0] += .014 * out.x; o[1] += .014; o[2] += .014 * out.z; };
                List<double[]> scutes = move(List.of(new double[]{-.36, .1, .36, .1, .58, .62, .45, 1.22, -.45, 1.22, -.58, .62}, new double[]{-.4, 1.28, .4, 1.28, .29, 1.95, 0, 2.4, -.29, 1.95}), 0, 0, q, 0);
                Rows marks = rows(scutes, .1 * q);
                marks.key = List.of("scutes", R, nth, Math.round(sun.x * 6), Math.round(sun.y * 6), Math.round(sun.z * 6));
                ink(c, marks, up, new Ink().kept(inside ? 2 : 1).lit(hide(R, th, sun)).rim(.55 * smooth(.5, 1, kk)).w(.03).light(.3, .8).soft(.02).halo(.05).a(al).wide(.6).deep(inside ? .6 : .1));
            });
        }
    }
    private static void heron(Canvas c, Active a, float t0) {
        float t = t0 - a.seed() * 6;
        if (t < 0) return;
        int in = ShadeGeometry.HERON_IN;
        double jab = -.25 * bump(t, 1, ShadeGeometry.HERON_BACK - 1, in - 2, in - 1) + bump(t, in - 1.6, in, in + 4, in + 9), k = bump(t, 0, 4, in + 6, in + 12), s = a.scale();
        Vec3 d = a.facing(), at = a.origin().add(d.scale(.9 + .3 * jab)).add(side(d).scale(a.seed() == 0 ? -.55 : .8)), tip = a.origin().add(d.scale(ShadeGeometry.HERON_LONG * s)).add(0, 1.2 * s, 0);
        creature(c, a, () -> ShadeFlesh.heron(jab), at, d, s * 1.05, k, 2.7, .25);
        Vec3 beak = at.add(d.scale(2.9 * s)).add(0, 1.4 * s, 0);
        for (int i = 0; i < 2; i++) mark(c, HIGH, beak.lerp(tip, .5 * i), d, .25 + .12 * (t - in) * (1 + i), i * 1.3, 4.4, .1, bump(t, in - 1, in, in + 1, in + 7) * (1 - .4 * i));
    }

    // ---- Shadowboxing

    /** Your fist stops short, or goes into the ground: what lands is on the ground, and behind them. */
    private static void punch(Canvas c, Active a, float t) {
        ComboStyle.Move move = ComboStyle.Move.values()[Math.clamp(a.seed(), 0, 3)];
        Vec3 fist = a.origin(), d = a.facing(), s = side(d);
        LivingEntity foe = a.bound(c) instanceof LivingEntity l && l.position().distanceToSqr(fist) > .8 ? l : null;
        double e = t - 1;
        switch (move) {
            case LEAD -> mark(c, fist.add(d.scale(.25 + .05 * e)), s, .3 + .05 * e, 0, 2.4, .13, bump(t, 0, 2, 3, 9));
            case REAR -> mark(c, fist.add(d.scale(.2)).add(0, -.25, 0), s, .45 + .05 * e, -.7, 2.2, .16, bump(t, 0, 2, 4, 10));
            case FINISHER -> mark(c, fist.add(0, .2, 0), s, .55, mixN(-1.4, 1.2, easeOut(t / 7)), 1.7, .2, bump(t, 0, 2, 5, 12));
            case LOW -> { Vec3 at = ground(c, fist); for (int i = 0; i < 2; i++) mark(c, at.add(0, .06 + .05 * i, 0), UP, 1.7 + .35 * i, ShadeBody.facing(d) + mixN(1.1, -1, easeOut(t / 7)), 1.9, .34, bump(t, 0, 2, 5, 12) * (1 - .35 * i)); }
        }
        if (foe == null) return;
        Vec3 at = ground(c, foe.getPosition(c.partial));
        if (move == ComboStyle.Move.REAR) for (int i = 0; i < 2; i++) mark(c, at.add(0, .05, 0), UP, .4 + .3 * i + .09 * e, .6, 4.4, .16, bump(t, 1, 3, 5, 11));
        if (move == ComboStyle.Move.LEAD) mark(c, at.add(0, .05, 0), UP, .5, ShadeBody.facing(d), 2, .12, bump(t, 1, 2, 4, 9));
        struck(c, chest(foe, c.partial).subtract(d.scale(-foe.getBbWidth() * .3)), d.scale(-1).add(0, .3, 0), t - 2, move == ComboStyle.Move.LEAD ? .7 : .95, a.entity() + a.seed());
    }
    private static void uppercut(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        double tall = Math.clamp(e.getBbHeight() / 1.9, .5, 2);
        Vec3 d = look(e, c.partial), at = a.origin().add(d.scale(e.getBbWidth() * .5 + .35));
        hole(c, at, .7 * bump(t, -1, 2, 8, 16), 5);
        hand(c, at, d.scale(-1), bump(t, -1, 3, 9, 17), .08, 1.15 * tall, new Riser().wrist(.55).open(.1).stand(1.4));
        mark(c, HIGH, at.add(0, 1.1 * tall, 0), side(d), .75, mixN(2.4, .5, easeOut(t / 6)), 1.6, .2, bump(t, 0, 2, 5, 11));
    }
    private static void knees(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        double tall = Math.clamp(e.getBbHeight() / 1.9, .5, 2);
        Vec3 s = side(look(e, c.partial)), at = ground(c, e.getPosition(c.partial));
        for (int i = -1; i <= 1; i += 2) hand(c, at.add(s.scale(i * (e.getBbWidth() * .5 + .4))), s.scale(-i), bump(t, 0, 4, 17, 25), .9 * smooth(3, 7, t), .95 * tall * (1 - .25 * smooth(4, 8, t)), new Riser().wrist(.7).side(i));
        rings(c, at, 0, t - 5);
    }
    private static void caught(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) == null ? a.origin() : ground(c, a.at(c));
        for (int i = 0; i < 3; i++) mark(c, at.add(0, .05, 0), UP, Math.max(.2, (1.7 - .13 * t) * a.scale()), i * TAU / 3 + t * .12, 1.7, .2, bump(t, 0, 2, 7, 13));
        rings(c, at, 0, t - 8);
    }
    /** Their shadow gets up on both sides of a friend, and closes. */
    private static void sheeted(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        Vec3 s = side(look(e, c.partial)), at = ground(c, e.getPosition(c.partial));
        for (int i = -1; i <= 1; i += 2) hand(c, at.add(s.scale(i * .85)), s.scale(-i), bump(t, 3, 10, 16, 25), .2 + .7 * smooth(8, 16, t), 1.3 * Math.clamp(e.getBbHeight() / 1.8, .5, 1.6), new Riser().wrist(.7).side(i));
        for (int i = 0; i < 2; i++) mark(c, at.add(0, .05, 0), UP, 1.3 - .03 * t, i * Math.PI, 2.6, .16, bump(t, 2, 6, 12, 22));
    }

    // ---- The rest of the tree

    /** Small dark wings round the one light that is left. */
    private static void moths(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        double k = bump(t, 0, 10, 46, 60);
        if (c.glow()) c.glow(at, .9F, FLAME, (float) (.4 * k));
        if (c.soft()) lay(c, HIGH, at, () -> {
            for (int i = 0; i < 7; i++) {
                double th = t * (.13 + .03 * hash(3, i)) * (i % 2 == 0 ? 1 : -1) + i * 2.3, r = .45 + .35 * hash(5, i) + .12 * Math.sin(t * .21 + i), flap = .5 + .45 * Math.sin(t * 1.9 + i * 2);
                Vec3 m = at.add(Math.cos(th) * r, .35 * Math.sin(t * .17 + i * 1.7) + .1, Math.sin(th) * r), go = new Vec3(-Math.sin(th), 0, Math.cos(th)), s = turn(th).scale(.13 * (1.1 - flap)).add(0, .11 * flap, 0), o = turn(th + Math.PI).scale(.13 * (1.1 - flap)).add(0, .11 * flap, 0);
                float al = (float) (.95 * k);
                for (Vec3 w : new Vec3[]{s, o}) quad(c, m, m.add(w).add(go.scale(.07)), m.add(w.scale(1.05)).subtract(go.scale(.05)), m.subtract(go.scale(.09)), INK, al, al, al, al);
            }
        });
    }
    /** As big as the wall. */
    private static void puppets(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Object known = KNOWN.get(a);
        if (known == null) {
            Vec3 eye = a.origin().add(0, 1.4, 0);
            Entity e = a.bound(c);
            BlockHitResult hit = e == null ? null : c.level.clip(new ClipContext(eye, eye.add(a.facing().scale(14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
            KNOWN.put(a, known = hit == null || hit.getType() == HitResult.Type.MISS ? NOBODY : hit);
        }
        if (!(known instanceof BlockHitResult wall)) return;
        double k = bump(t, 3, 12, 34, 44);
        Vec3 n = new Vec3(wall.getDirection().getStepX(), 0, wall.getDirection().getStepZ());
        if (n.lengthSqr() < .5) return;
        Vec3 s = side(n), at = new Vec3(wall.getLocation().x, a.origin().y, wall.getLocation().z).add(n.scale(.04));
        Beast b = ShadeShapes.stag(1.2, .28 * Math.sin(t * .12));
        lay(c, HIGH, at, () -> {
            Lay on = (u, v, o) -> { double x = u * 1.32 * mixN(.5, 1, k); o[0] = at.x + s.x * x; o[1] = at.y + Math.max(.02, v * 1.32 * k); o[2] = at.z + s.z * x; };
            ink(c, rows(b.polys(), .045, 100), on, new Ink().a(k).rim(.4).w(.04).light(.2, -.8).soft(.05).fine(.014).most(320).deep(.1));
            fill(c, rows(b.eye(), .02), on, MOON, k);
        });
    }

    // ---- Signatures

    /** How low the sun has been pulled, for whoever's shadow is asked for: its age, or -1. */
    static Active sunk(Vec3 at) {
        for (Active a : SetPieceClient.running(Piece.SHADE_LOW_SUN)) if (a.origin().distanceToSqr(at) < ShadeGeometry.LOW_SUN * ShadeGeometry.LOW_SUN) return a;
        return null;
    }
    /** Where every shadow runs to. */
    static Vec3 underPalm(Active a) { return a.origin().add(a.facing().scale(1)); }
    private static void lowSun(Canvas c, Active a, float t) {
        int shut = ShadeGeometry.LOW_SUN_CLOSES;
        double k = bump(t, 4, 44, ShadeGeometry.LOW_SUN_HEAP, ShadeGeometry.LOW_SUN_HEAP + 16), near = 1 - smooth(a.scale(), a.scale() + 16, c.camera().distanceTo(a.origin()));
        Vec3 d = a.facing(), s = side(d), palm = underPalm(a);
        boolean day = a.seed() == 0;
        veil(c, (day ? .46 : .22) * k * near, mix(INK, DEEP, .35F));
        // The sun by day, the moon by night, sliding down the sky behind them.
        if (near > .01) {
            Vec3 sky = a.origin().add(d.scale(70)).add(s.scale(mixN(-34, -5, k))).add(0, mixN(46, 9, k), 0);
            double on = smooth(.02, .22, k) * near;
            if (c.soft()) lay(c, OVER, sky, () -> c.disc(sky, d, 6, MOON, (float) (.95 * on), (float) (.9 * on)));
            else c.glow(sky, 20, MOON, (float) (.5 * on));
        }
        double g = bump(t, 0, 10, ShadeGeometry.LOW_SUN_HEAP + 4, ShadeGeometry.LOW_SUN_HEAP + 16), cl = smooth(shut - 2, shut + 1, t);
        if (g > .01) lay(c, LOW, palm, () -> { Lay on = ShadeShapes.ground(c, palm, s, d); ink(c, handRows(1 - .85 * cl, 1.1, 1, .3), (u, v, o) -> on.at(u * 1.9 * g, (v * 1.9 - .5) * g, o), new Ink().kept(4).rim(.6).w(.03).soft(v -> .025 + .12 * (1 - smooth(-.3, .2, v))).fine(.01).deep((u, v) -> .55 - .5 * Math.hypot(u, v))); });
        if (t > shut) for (int i = 0; i < 3; i++) mark(c, palm.add(d.scale(.7)).add(0, .06, 0), UP, Math.max(.2, 6 - 1.4 * i - .45 * (t - shut)), ShadeBody.facing(d), 2.2, .4, bump(t, shut, shut + 2, shut + 8, shut + 13));
    }
    private static void cut(Canvas c, Active a, float t) {
        int at = ShadeGeometry.CUT_LOOSE_AT;
        Vec3 foot = with(c, a, a.origin(), a.target());
        mark(c, foot.add(0, .07, 0), UP, .75, mixN(-2.4, 1.2, (t - at + 4) / 7), 1.8, .3, bump(t, at - 4, at - 1, at + 1, at + 6));
        struck(c, foot.add(0, .15, 0), a.facing().add(0, .7, 0), t - at, .95, 3);
        rings(c, foot, 0, t - at);
    }

    // ---- Supers

    /** Every light goes out. Nothing but pale crescents, one after another. */
    private static void fallsFirst(Canvas c, Active a, float t) {
        double near = 1 - smooth(a.scale() * 1.6, a.scale() * 2.4, c.camera().distanceTo(a.origin()));
        double dark = bump(t, ShadeGeometry.FALLS_DARK - 5, ShadeGeometry.FALLS_DARK, ShadeGeometry.FALLS_LIGHT - 5, ShadeGeometry.FALLS_LIGHT + 2) * near;
        // Each blow lets a little moonlight in, so what is in the dark shows for as long as it takes to be hit.
        double lets = 0;
        for (int n = 0; n < 8; n++) lets = Math.max(lets, bump(t - (12 + n * 4) + 1, 0, 1, 1.5, 3.5));
        veil(c, (.985 - .1 * lets) * dark, INK);
        List<LivingEntity> foes = foes(c, a);
        for (int n = 0; n < 8; n++) {
            double h = 12 + n * 4, b = t - h + 1;
            if (b < 0 || b > 8) continue;
            Vec3 at = foes.isEmpty() ? a.origin().add(turn(n * 2.4).scale(2)).add(0, 1.1, 0) : chest(foes.get(n % foes.size()), c.partial);
            double th = hash(9, n) * 3;
            mark(c, OVER, at, new Vec3(Math.sin(th), .5 * Math.cos(th * 2), Math.cos(th)), 1.05 + .08 * b, mixN(-1.4, 1.6, easeOut(b / 6)) + th, 2.3, .46, bump(b, 0, 1.5, 3, 8));
        }
    }
    @SuppressWarnings("unchecked")
    private static List<LivingEntity> foes(Canvas c, Active a) {
        Object known = KNOWN.get(a);
        if (known == null) {
            Entity by = c.level.getEntity(a.seed());
            KNOWN.put(a, known = c.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(a.origin(), a.scale() * 1.2, 12, a.scale() * 1.2), e -> e != by && e.isAlive() && !(e instanceof Player o && by instanceof Player q && Allies.allied(q, o)))
                    .stream().sorted(Comparator.comparingDouble(e -> e.position().distanceToSqr(a.origin()))).limit(8).toList());
        }
        return known instanceof List<?> l ? (List<LivingEntity>) l : List.of();
    }

    /** Two hands, each as big as a house, bent over the team from either side, fingers down between each other's. */
    private static void cupped(Canvas c, Active a, float t) {
        double R = a.scale(), end = ShadeGeometry.HANDS_TICKS, k = bump(t, 0, ShadeGeometry.HANDS_UP_AT, end, end + 13), b = R / 3;
        Vec3 at = a.origin(), z = a.facing(), x = side(z);
        for (int i = 0; i < 2; i++) mark(c, at.add(0, .06, 0), UP, R * 1.08, i * Math.PI, 2.3, .8, .8 * bump(t, 0, 5, 14, 26));
        if (!c.soft() || k <= .01) return;
        boolean inside = c.camera().distanceToSqr(at) < R * R * 1.02;
        double th = (1 - smooth(0, 1, k)) * 1.75, cs = Math.cos(th), sn = Math.sin(th);
        for (int i = -1; i <= 1; i += 2) {
            int n = i;
            Lay on = (u, v, o) -> {
                double across = u * 5.6 * b + n * .17 * b, ph = (v + .22) / 1.32 * 1.95, q = mixN(1, Math.sqrt(Math.max(.06, 1 - across * across / (R * R * 1.69))), .7);
                double x0 = (R - R * Math.cos(ph)) * q + R * (1 - q) * .5, y0 = R * Math.sin(ph) * q, xx = x0 * cs - y0 * sn, yy = x0 * sn * -1 + y0 * cs, side = -n * (R - xx);
                o[0] = at.x + x.x * side + z.x * across; o[1] = at.y + Math.max(.03, yy); o[2] = at.z + x.z * side + z.z * across;
            };
            lay(c, HIGH, at.add(x.scale(-n * R * .7)).add(0, R * .4, 0), () -> {
                double big = 5.6 * b;
                ShadeFlesh.Bones h = ShadeFlesh.hand(.5, 1.15, n, .25 * big, .9 * big, .12, .12, .233 * R, .8).over((u, v, o) -> on.at(u / big, v / big, o));
                ShadeFlesh.dark(c, h, new ShadeFlesh.Look().a(smooth(0, .15, k) * (inside ? .8 : 1)).ground(at.y).melt(.27 * R).most(400).fine(.01));
            });
        }
    }

    /** A whole night, pulled over from the far side like a blanket: stars, and a moon that is not the real one. */
    private static void night(Canvas c, Active a, float t) {
        double life = ShadeGeometry.NIGHT_TICKS, in = 1 - smooth(a.scale(), a.scale() + 10, c.camera().distanceTo(a.origin())), gone = smooth(life - 22, life, t), top = Math.PI * smooth(0, ShadeGeometry.NIGHT_FALLS, t), al = (1 - gone) * in;
        if (al <= .01) return;
        Vec3 eye = c.camera();
        boolean day = c.daylight > .5;
        double R = 150;
        if (c.soft()) {
            lay(c, LOW, eye, () -> {
                int A = 24, E = 14;
                for (int j = 0; j < E; j++) for (int i = 0; i < A; i++) {
                    float[] col = j == E - 1 && top < 3.1 ? mix(DEEP, MOON, .5F) : mix(INK, DEEP, .6F);
                    float q = (float) ((day ? .96 : .7) * al);
                    quad(c, dome(eye, R, i, j, A, E, top), dome(eye, R, i, j + 1, A, E, top), dome(eye, R, i + 1, j + 1, A, E, top), dome(eye, R, i + 1, j, A, E, top), col, q, q, q, q);
                }
                // And down past the edge of the land, on whichever side it has reached, or a strip of day is left along the ground.
                // It hangs where the land is about to go pale with distance, not out where the sky is.
                double L = Math.min(R, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * .8);
                for (int i = 0; i < 48; i++) {
                    double from = i * TAU / 48, to = (i + 1) * TAU / 48, near = smooth(.02, .3, Math.sin((from + to) / 2) > 0 ? top : top - Math.PI + .3);
                    if (near <= 0) continue;
                    Vec3 l = new Vec3(Math.cos(from), 0, -Math.sin(from)).scale(L), r = new Vec3(Math.cos(to), 0, -Math.sin(to)).scale(L);
                    float q = (float) ((day ? .96 : .7) * al * near);
                    quad(c, eye.add(l).add(0, day ? .05 * L : 0, 0), eye.add(r).add(0, day ? .05 * L : 0, 0), eye.add(r).add(0, -.5 * L, 0), eye.add(l).add(0, -.5 * L, 0), mix(INK, DEEP, .6F), q, q, q, q);
                }
                for (int i = 0; i < 110; i++) {
                    double u = .12 + 2.9 * hash(5, i), b = .05 + 2.9 * hash(6, i), s = R * .0035 * (.6 + hash(7, i)) * (.8 + .2 * Math.sin(t * .2 + i));
                    float q = (float) (smooth(b, b + .25, top) * al);
                    if (q <= 0) continue;
                    Vec3 p = eye.add(sky(u, b).scale(R * .97)), w = sky(u + .01, b).subtract(sky(u - .01, b)).normalize().scale(s), v = sky(u, b + .01).subtract(sky(u, b - .01)).normalize().scale(s);
                    quad(c, p.add(w), p.add(v), p.subtract(w), p.subtract(v), MOON, q, q, q, q);
                }
                Vec3 moon = eye.add(sky(1.1, .75).scale(R * .95));
                crescent(c, moon, moon.subtract(eye).normalize(), 9, 2.4, 3.6, 5.5, smooth(16, 32, t) * al * 1.2);
            });
            veil(c, (day ? .4 : .1) * smooth(4, ShadeGeometry.NIGHT_FALLS, t) * al, mix(INK, DEEP, .4F));
        } else if (c.glow()) c.glow(eye.add(sky(1.1, .75).scale(R * .95)), 24, MOON, (float) (.3 * smooth(16, 32, t) * al));
    }
    private static Vec3 sky(double a, double b) { return new Vec3(Math.cos(a), Math.sin(a) * Math.sin(b), -Math.sin(a) * Math.cos(b)); }
    private static Vec3 dome(Vec3 eye, double r, int i, int j, int A, int E, double top) { return eye.add(sky(i / (double) A * Math.PI, j / (double) E * top).scale(r)); }
}
