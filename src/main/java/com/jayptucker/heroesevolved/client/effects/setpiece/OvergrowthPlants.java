package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientPlants;
import com.jayptucker.heroesevolved.client.ClientPlants.Plant;
import com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.Bloom;
import com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.Light;
import com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.Path;
import com.jayptucker.heroesevolved.network.PlantPayload;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Every plant in view ({@link ClientPlants}), drawn from its age and nothing else, so a garden needs no messages to grow.
 * One that stands still is built into a {@link Recording} a few times a second and played back every frame, bent a little
 * by the wind; one that is on somebody, or on the move, is built each frame. Far off it has a third of its leaves.
 */
final class OvergrowthPlants {
    /** Where a plant's shapes are kept between buildings, and what they were built for. */
    private static final class Kept {
        final Recording solid = new Recording();
        final List<Light> lights = new ArrayList<>();
        Plant of;
        double at = -1e9;
        float detail, day;
        /** Where its root was when it was built: one that is carried is drawn from wherever that has got to. */
        Vec3 root = Vec3.ZERO;
        /** How much of a Runner's stem is in here (blocks), so only its end is built each frame. */
        float length;
        boolean stale(Canvas c, Plant g, double now, double every) { return of != g || now - at >= every || now < at || detail != OvergrowthShapes.detail || Math.abs(day - c.daylight) > .03F; }
    }
    private static final Map<Integer, Kept> KEPT = new HashMap<>();
    private static final int MOST = 24;
    /** Since when each of those Entropy has a hand on has been rotting. */
    private static final Map<Integer, Double> ROTTING = new HashMap<>();
    private static final float[] BURNT = rgb(0x241C17), CREAM = {.86F, .84F, .76F};

    private OvergrowthPlants() {}

    static void draw(Canvas c) {
        if (!ClientPlants.any()) { if (!KEPT.isEmpty()) { KEPT.clear(); ROTTING.clear(); } return; }
        Vec3 eye = c.camera(), look = new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector());
        List<Plant> near = new ArrayList<>(ClientPlants.all());
        if (near.size() > MOST) near.sort(Comparator.comparingDouble(g -> g.root(0).distanceToSqr(eye)));
        int drawn = 0;
        for (Plant g : near) {
            Vec3 to = middle(g).subtract(eye);
            double far = to.length(), wide = reach(g);
            if (far > 190 + wide || far > wide + 4 && to.dot(look) < -wide * 1.2) continue;
            if (++drawn > MOST && far > 40) break;
            detail = far - wide * .5 < 20 ? 1 : far < 40 ? .7F : far < 72 ? .5F : .34F;
            try { one(c, g, far); } finally { detail = 1; lights = null; c.recording = null; }
        }
        if (c.glow() && c.level.getGameTime() % 40 == 0) { KEPT.keySet().removeIf(id -> ClientPlants.get(id) == null); ROTTING.keySet().removeIf(id -> ClientPlants.get(id) == null); }
    }
    private static Vec3 middle(Plant g) {
        List<Vec3> path = g.path();
        return g.kind() == Kind.RUNNER || g.kind() == Kind.LINE || g.kind() == Kind.TRELLIS ? path.getFirst().lerp(path.getLast(), .5) : g.root(0).add(0, g.kind() == Kind.TREE ? 4 * g.size() : 1, 0);
    }
    private static double reach(Plant g) {
        return switch (g.kind()) {
            case TREE -> g.is(GrowthGeometry.LEAN) ? 18 : 7 * Math.max(1, g.size()) + (g.is(GrowthGeometry.LIFT) ? 6 : 0);
            case RUNNER, LINE, TRELLIS -> 4 + g.path().getFirst().distanceTo(g.path().getLast()) * .6;
            case HEDGE -> 6; case TENDRIL -> 20; case STRIDER -> 6 * g.size(); default -> 4;
        };
    }

    private static void one(Canvas c, Plant g, double far) {
        float p = c.partial, gone = g.gone(p);
        if (g.behind() && gone < 0) { TogetherArt.behind(c, g); if (g.seen() < 12) return; }
        else if (g.is(GrowthGeometry.LATE)) TogetherArt.late(c, g);
        soft(c, g, p);
        if (g.is(GrowthGeometry.CARRIED)) gripped(c, g, p);
        switch (g.kind()) {
            // These are on somebody, or have a loose end: built each frame.
            case TENDRIL -> tendril(c, g, p);
            case STRIDER -> strider(c, g, p);
            case RUNNER -> runner(c, g, p);
            case HOLLOW -> hollow(c, g, p);
            case BURR -> { if (g.held()) burr(c, g, p); else kept(c, g, far, gone); }
            default -> kept(c, g, far, gone);
        }
        if (g.is(GrowthGeometry.ALIGHT) || gone >= 0 && gone < 16 && (g.how & PlantPayload.BURNT) != 0) fire(c, g, gone < 0 ? 1 : 1 - gone / 16);
    }

    // ---- What stands still

    private static void kept(Canvas c, Plant g, double far, float gone) {
        if (c.soft()) return;
        Kept k = KEPT.computeIfAbsent(g.id, id -> new Kept());
        double now = c.level.getGameTime() + (double) c.partial;
        if (c.solid()) {
            boolean settled = g.growth(0) > GrowthGeometry.RIPE + 26 && !g.is(GrowthGeometry.SWELLS), parting = g.kind() == Kind.HEDGE && !g.is(GrowthGeometry.ROOF) && far < 48 && parted(c, g, c.partial);
            double every = g.lived(0) < 16 || gone >= 0 || g.springing() || parting || g.moving() && far < 32 || g.kind() == Kind.SNARE && g.held() || g.kind() == Kind.ROSE ? 0 : g.is(GrowthGeometry.ROTS) ? 1 : settled ? 40 : far < 20 ? 2 : far < 48 ? 4 : 8;
            if (k.stale(c, g, now, every) || (k.length > 0) != parting) { k.length = parting ? 1 : 0; keep(c, k, g, now, () -> build(c, g, c.partial)); }
            if (g.ball() != null) c.replay(k.solid, carried(c, g, k.root));
            else if (g.kind() == Kind.CACTUS || gone >= 0) c.replay(k.solid, 0, k.solid.size);
            else c.replay(k.solid, wind(c, g));
        } else if (c.daylight < .7F) {
            float night = 1 - smooth(.35F, .7F, c.daylight);
            Warp by = g.ball() == null ? null : carried(c, g, k.root);
            double[] at = new double[3];
            for (Light l : k.lights) {
                Vec3 v = l.at();
                if (by != null) { at[0] = v.x; at[1] = v.y; at[2] = v.z; by.at(at); v = new Vec3(at[0], at[1], at[2]); }
                c.glow(v, l.r(), PINK, l.a() * night);
            }
        }
    }

    /** Builds a plant into its recording, to be drawn when that is played back. */
    private static void keep(Canvas c, Kept k, Plant g, double now, Runnable build) {
        k.solid.clear(); k.lights.clear();
        k.of = g; k.at = now; k.detail = detail; k.day = c.daylight; k.root = g.root(c.partial);
        c.recording = k.solid; c.muted = true; lights = k.lights;
        try { build.run(); } finally { c.recording = null; c.muted = false; lights = null; }
    }

    /** A tree on somebody's hands ({@code overgrowth/GrowingOnMe}): turned with the clod it stands in, as {@code HeftRenderer} turns that. */
    private static Warp carried(Canvas c, Plant g, Vec3 built) {
        var ball = g.ball();
        float p = c.partial, half = ball.half(), age = ball.age(p), t = clock(c);
        LivingEntity by = ball.carrier();
        Vec3 middle = ball.middle(p);
        float yaw = by == null ? ball.getYRot() : net.minecraft.util.Mth.rotLerp(p, by.yBodyRotO, by.yBodyRot);
        org.joml.Quaternionf q = new org.joml.Quaternionf();
        switch (ball.mode()) {
            case com.jayptucker.heroesevolved.entity.HeftEntity.SWUNG -> q.rotateY(-yaw * net.minecraft.util.Mth.DEG_TO_RAD).rotateY((float) -com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.whirl(age)).rotateX(84 * net.minecraft.util.Mth.DEG_TO_RAD);
            case com.jayptucker.heroesevolved.entity.HeftEntity.THROWN -> q.rotateY((float) Math.atan2(ball.heading.x, ball.heading.z)).rotateX(age * (.42F - .05F * Math.min(6, ball.weight())));
            // Its top is always a little behind whoever is under it.
            default -> {
                Vec3 went = by == null ? Vec3.ZERO : new Vec3(by.getX() - by.xo, 0, by.getZ() - by.zo);
                q.rotateZ((float) Math.clamp(went.x * .5, -.16, .16) + .03F * sin(t * .11F)).rotateX((float) Math.clamp(-went.z * .5, -.16, .16) + .025F * sin(t * .09F + 1));
            }
        }
        org.joml.Vector3f v = new org.joml.Vector3f();
        return at -> {
            v.set((float) (at[0] - built.x), (float) (at[1] - built.y) + half, (float) (at[2] - built.z)).rotate(q);
            at[0] = middle.x + v.x; at[1] = middle.y + v.y; at[2] = middle.z + v.z;
        };
    }
    /** Swung, it is the roots they have hold of. */
    private static void gripped(Canvas c, Plant g, float p) {
        var ball = g.ball();
        if (!c.solid() || ball == null || ball.mode() != com.jayptucker.heroesevolved.entity.HeftEntity.SWUNG || ball.carrier() == null) return;
        LivingEntity by = ball.carrier();
        Vec3 to = ball.middle(p), body = by.getPosition(p).add(0, by.getBbHeight() * .62, 0), out = norm(to.subtract(body)), side = norm(out.cross(UP));
        for (int i = 0; i < 4; i++) {
            Vec3 hand = body.add(out.scale(.62)).add(side.scale((i % 2 == 0 ? .1 : -.1))), end = to.subtract(out.scale(.3)).add(side.scale((i - 1.5) * .22)).add(0, i % 3 == 0 ? .2 : -.15, 0);
            Path r = Path.through(hand.subtract(out.scale(.35)).add(0, -.12 * i, 0), hand, hand.lerp(end, .55).add(side.scale(.12 * Math.sin(i * 2 + clock(c) * .3))), end);
            stem().r(.06F).tip(1.3F).fat(.2F).bark(1).step(.2F).seed(i).draw(c, r, r.length);
        }
    }

    /** The wind: nothing at the root, a hand's breadth at the top of a tree. */
    private static Warp wind(Canvas c, Plant g) {
        float t = clock(c) + g.seed() % 100;
        Vec3 root = g.root(0);
        double low = root.y, high = switch (g.kind()) { case TREE -> 7.6 * g.size(); case HEDGE -> g.is(GrowthGeometry.TALL) ? 5 : 2.4; case TRELLIS, BOUGH, LINE -> 1e6; default -> 1.6; };
        double most = switch (g.kind()) { case TREE -> .2; case HEDGE -> .06; default -> .05; };
        double x = Math.sin(t * .045) + .35 * Math.sin(t * .13), z = .7 * Math.cos(t * .037);
        return p -> {
            double h = (p[1] - low) / high;
            if (h <= 0) return;
            double k = most * Math.min(1.4, h * h) , flutter = .5 * k * sin((float) (t * .21 + p[0] * 1.7 + p[2] * 1.3));
            p[0] += x * k + flutter; p[2] += z * k + flutter * .6;
        };
    }

    private static void build(Canvas c, Plant g, float p) {
        switch (g.kind()) {
            case BURR -> burr(c, g, p);
            case HEDGE, CANE -> hedge(c, g, p);
            case TREE -> tree(c, g, p);
            case SNARE -> snare(c, g, p);
            case CACTUS -> cactus(c, g, p);
            case POPPIES -> poppies(c, g, p);
            case TRELLIS -> { if (g.is(GrowthGeometry.NET)) net(c, g, p); else trellis(c, g, p); }
            case LINE -> line(c, g, p);
            case BOUGH -> bough(c, g, p);
            case REED -> reed(c, g, p);
            case SCARECROW -> scarecrow(c, g, p);
            case DAISY -> daisy(c, g, p);
            case ROSE -> rose(c, g, p);
            case FRUIT -> { Vec3 at = g.root(p); fruit(c, up(at, .2), .19F * easeOut(g.lived(p) / 8) * (1 - left(g, p)), g.seed()); leaf(c, up(at, .42), norm(new Vec3(.7, .7, .2)), .2F, .07F, .8F, own(c, LEAF)); }
            default -> {}
        }
    }

    // ---- How a plant looks as it goes

    /** How far gone a withering plant is, 0 to 1. */
    private static float left(Plant g, float p) { float k = g.gone(p); return k < 0 ? 0 : unit(k / GrowthGeometry.GONE); }
    /** Brown first, then down. */
    private static float dead(Plant g, float p) { return Math.max(smooth(0, .3F, left(g, p)), rotten(g, p)); }
    /** How far Entropy's hand has taken it: in blossom at once, and brown all through as it goes. */
    private static float rotten(Plant g, float p) {
        if (!g.is(GrowthGeometry.ROTS)) return 0;
        double now = now(p), since = now - ROTTING.computeIfAbsent(g.id, id -> now);
        return .8F * smooth(4, com.jayptucker.heroesevolved.overgrowth.ComeUpRoses.FUSE, (float) since);
    }
    private static double now(float p) { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime() + (double) p; }
    private static float down(Plant g, float p) { return smooth(.18F, .95F, left(g, p)); }
    private static float[] ash(Plant g) { return (g.how & PlantPayload.BURNT) != 0 || g.is(GrowthGeometry.ALIGHT) && g.gone() ? BURNT : DEAD; }
    private static UnaryOperator<Vec3> sink(Plant g, float p) { float k = down(g, p); return k <= 0 ? null : sunk(g.root(p).y, k); }
    /** Its age, held at grown where it came up bare. */
    private static float aged(Plant g, float p) { float a = age(g.growth(p)); return g.is(GrowthGeometry.BARE) ? Math.min(2, a) : a; }
    /** How far out its blossom is: half where it is dark, and gone the moment it is picked. */
    private static float bloom(Plant g, float p) { return ripe(aged(g, p)) * (g.is(GrowthGeometry.DIM) ? .6F : 1) * (1 - smooth(0, .12F, left(g, p))); }
    private static float swollen(Plant g, float p) { return g.is(GrowthGeometry.SWELLS) ? unit((float) (g.growth(p) - GrowthGeometry.RIPE) / (GrowthGeometry.SWOLLEN - GrowthGeometry.RIPE)) : 0; }

    /** Shade under it, and a breath of pink at the heart of what has swollen. */
    private static void soft(Canvas c, Plant g, float p) {
        if (!c.soft()) return;
        float k = 1 - left(g, p), up = easeOut(g.lived(p) / 8) * k;
        Vec3 root = g.root(p);
        switch (g.kind()) {
            case HEDGE, CANE -> { List<Vec3> path = g.path(p); for (int i = 0; i < path.size(); i += 2) shade(c, path.get(i), .9F, .2F * up); }
            case TREE -> { if (!g.is(GrowthGeometry.LEAN) && !g.is(GrowthGeometry.CARRIED)) shade(c, root, (float) Math.max(1, GrowthGeometry.crown(g.growth(p), g.size()) * 1.1), .32F * up); }
            case STRIDER -> shade(c, root, (float) (1.9 * g.size()), .32F * up);
            case SNARE, CACTUS, SCARECROW, HOLLOW, DAISY, ROSE -> shade(c, root, .8F, .28F * up);
            case BURR -> { if (!g.held()) shade(c, root, .5F, .24F * up); }
            default -> {}
        }
    }

    /** Fire on it: along a hedge, up a tree. */
    private static void fire(Canvas c, Plant g, float k) {
        if (c.solid()) return;
        float p = c.partial, t = clock(c);
        List<Vec3> at = new ArrayList<>();
        double high;
        switch (g.kind()) {
            case HEDGE, CANE -> { high = GrowthGeometry.hedge(g.growth(p), g.lived(p), g.is(GrowthGeometry.TALL)); for (Vec3 v : GrowthGeometry.fine(g.path(p), .8)) at.add(v); }
            case TREE, STRIDER -> { high = 1; double r = GrowthGeometry.crown(g.growth(p), g.size()) * .7, y = GrowthGeometry.tree(g.growth(p), g.lived(p), g.size(), g.is(GrowthGeometry.LIFT)); for (int i = 0; i < 9; i++) at.add(g.root(p).add(Math.cos(i * 2.4) * r * (i % 3) * .5, y * (.55 + .4 * hash(g.seed(), i)), Math.sin(i * 2.4) * r * (i % 3) * .5)); }
            case RUNNER, LINE, TRELLIS, BOUGH -> { high = .4; List<Vec3> path = GrowthGeometry.fine(g.path(p), 1.2); for (int i = 0; i < path.size() && i < 40; i++) at.add(path.get(i)); }
            default -> { high = .7; at.add(g.held() ? g.body(p) : g.root(p)); }
        }
        for (int i = 0; i < at.size(); i++) {
            float f = hash(g.seed(), i), beat = .75F + .25F * sin(t * .5F + i * 2);
            Vec3 from = at.get(i).add((f - .5) * .5, high * (.15 + .5 * f), (hash(g.seed() + 1, i) - .5) * .5);
            PyroArt.emberFlame(c, from, from.add(.15 * Math.sin(t * .3 + i), (.7 + .6 * f) * beat, .15 * Math.cos(t * .27 + i)), .3F * beat, t * .5F + i, .85F * k);
        }
    }

    // ---- Burr

    private static void burr(Canvas c, Plant g, float p) {
        Vec3 at, n;
        Entity on = g.on();
        if (g.held() && on != null) {
            at = GrowthGeometry.seat(on, g.off(p), p);
            Vec3 out = at.subtract(on.getPosition(p).add(0, on.getBbHeight() * .5, 0));
            n = norm(out.multiply(1, .3, 1).add(0, .12, 0));
        } else if (g.held()) { at = g.body(p); n = UP; }
        else { at = g.root(p); n = g.dir(p); }
        float a = aged(g, p), d = down(g, p), s = (g.held() ? 1.35F : 1.5F) * easeOut(g.lived(p) / 5 + .35F);
        if (g.gone()) { if ((g.how & PlantPayload.PICKED) != 0) return; at = up(at, -easeIn(d) * .9); s *= 1 - .7F * d; }
        if (!g.held() && !g.gone() && g.lived(p) < 12) soil(c, at, g.lived(p), 6, g.seed(), .6F);
        OvergrowthShapes.burr(c, at, n, a, s, g.seed() % 97, !g.gone(), swollen(g, p));
    }

    // ---- Hedge

    /** A cane's arch, from where it leaves the ground to where it comes down to it again. */
    private static Path arch(Vec3 root, Vec3 way, Vec3 side, double w, double h, double out) {
        return Path.through(q(root, way, side, 0, 0, .1 * out), q(root, way, side, .02 * w, .45 * h, 0), q(root, way, side, .3 * w, .86 * h, .15 * out), q(root, way, side, .85 * w, h, .35 * out),
                q(root, way, side, 1.4 * w, .72 * h, .6 * out), q(root, way, side, 1.75 * w, .01, .85 * out));
    }
    private static Vec3 q(Vec3 root, Vec3 way, Vec3 side, double x, double y, double z) { return root.add(way.scale(x)).add(side.scale(z)).add(0, y, 0); }
    /** How far along a path its tip is when it first stands so high. */
    private static float risen(Path p, double y) {
        double low = p.points[0].y;
        for (int i = 1; i < p.points.length; i++) if (p.points[i].y - low >= y) {
            double a = p.points[i - 1].y - low, b = p.points[i].y - low;
            return p.sum[i - 1] + (p.sum[i] - p.sum[i - 1]) * (float) ((y - a) / Math.max(1e-6, b - a));
        }
        return -1;
    }
    private record Lean(Vec3 at, float near, float wide) {}
    /** Who a hedge is leaning out of the way of: its own planter's friends, going through it. */
    private static List<Lean> friends(Canvas c, Plant g, float p) {
        List<Lean> out = new ArrayList<>();
        List<Vec3> path = g.path(p);
        AABB box = new AABB(path.getFirst(), path.getLast()).inflate(5, 3, 5);
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!e.isAlive() || e.isSpectator()) continue;
            boolean known = e == Minecraft.getInstance().player ? !g.stops(e) : e.getId() == g.owner;
            Vec3 at = e.getPosition(p);
            double d = GrowthGeometry.flat(GrowthGeometry.nearest(path, at), at);
            // Anybody else who is inside it can only be there because it let them.
            if (known ? d < 2.2 : d < .62) out.add(new Lean(at, known ? .7F : .3F, known ? 2 : .75F));
        }
        return out;
    }
    private static boolean parted(Canvas c, Plant g, float p) { return !g.gone() && !friends(c, g, p).isEmpty(); }

    private static void hedge(Canvas c, Plant g, float p) {
        List<Vec3> points = g.path(p);
        float a = aged(g, p), lived = g.lived(p), dead = dead(g, p), bloom = bloom(g, p);
        double growth = g.growth(p);
        boolean tall = g.is(GrowthGeometry.TALL);
        double now = GrowthGeometry.hedge(growth, lived, tall);
        UnaryOperator<Vec3> sink = sink(g, p);
        if (g.is(GrowthGeometry.ROOF)) { bower(c, g, p, now, a, dead, bloom, sink); return; }
        Path along = Path.raw(points.size() < 2 ? new Vec3[]{points.getFirst(), points.getFirst().add(.01, 0, 0)} : points.toArray(Vec3[]::new));
        List<Lean> friends = g.gone() ? List.of() : friends(c, g, p);
        int n = Math.max(g.kind() == Kind.CANE ? 4 : 3, Math.round(along.length * (tall ? 2.6F : 2.5F))), seed = g.seed() % 971;
        double full = tall ? 4.75 : 2.4, over = smooth(60, 118, (float) growth);
        foliage(c, g, along, friends, sink, now, full, lived, dead, seed);
        for (int i = 0; i < n; i++) {
            float s = along.length * (i + .5F) / n, h1 = hash(seed + 2, i), w = (.8F + .25F * hash(seed + 3, i)) * (tall ? 1.35F : g.kind() == Kind.CANE ? .6F : 1);
            Vec3 at = along.at(s), way = along.way(s).multiply(1, 0, 1).normalize().scale(i % 2 == 0 ? -1 : 1);
            Vec3 side = way.cross(UP).scale((hash(seed, i) > .5F ? 1 : -1) * (.5 + .5 * hash(seed + 1, i)) * .55);
            double h = full * (.84 + .3 * h1);
            Path cane = arch(at, way, side, w, h, 1);
            // Its tip climbs as high as the hedge stands, then goes over and roots again.
            float climbs = risen(cane, now * (.84 + .3 * h1)), crest = risen(cane, h * .98), grown = climbs < 0 ? cane.length : climbs;
            float tip = growth < 60 ? Math.min(grown, crest) : mixN(crest, cane.length, (float) over * unit(1.3F - .3F * hash(seed + 4, i)));
            // Out from where it was sown: the middle first.
            tip *= unit((lived - Math.abs(s - along.length / 2) * .7F) / 5 + .1F);
            List<Vec3> leans = new ArrayList<>();
            for (Lean f : friends) {
                Vec3 v = at.subtract(f.at);
                float k = 1 - smooth(f.near, f.wide, (float) Math.hypot(v.x, v.z));
                if (k > 0) leans.add(way.scale((v.dot(way) >= 0 ? 1 : -1) * k * 1.25));
            }
            if (!leans.isEmpty()) cane = cane.moved(v -> { double y = clamp((v.y - at.y) / .8, 0, 1); for (Vec3 l : leans) v = v.add(l.scale(y)); return v; });
            cane = cane.moved(sink);
            stem().r(tall ? .095F : .072F).tip(.5F).fat(1.3F).bark(barked(a)).curl((1 - (float) over) * (growth < 60 ? 1 : .8F)).leaves(.24F, .34F).thorns(.27F, .21F).seed(seed + i).dead(dead).shed(dead).ash(ash(g))
                    .step(tall ? .34F : .24F).blooms(blooms(bloom, seed + i, .2F, .2F, .36F, .5F, .63F, .78F)).draw(c, cane, tip);
            // Seed leaves along the whole line first, so everyone sees where it will stand.
            if (lived < 16) seedling(c, up(at, .01), smooth(0, 3, lived) * (1 - smooth(9, 15, lived)), i, 1.4F);
        }
    }
    /** What fills a hedge between its canes: clumps of leaf, low ones first, up as high as it stands. */
    private static void foliage(Canvas c, Plant g, Path along, List<Lean> friends, UnaryOperator<Vec3> sink, double now, double full, float lived, float dead, int seed) {
        if (g.kind() == Kind.CANE) return;
        int across = Math.max(2, Math.round(along.length / .82F)), rows = full > 3 ? 6 : 4;
        for (int j = 0; j < rows; j++) for (int i = 0; i < across; i++) {
            int id = seed + j * 31 + i;
            float s = along.length * (i + .5F + (j % 2 == 0 ? .22F : -.22F)) / across;
            // No two at one height, so they fill it and never lie along it in shelves.
            double y = full * Math.max(.1, .12 + .74 * (j + .62 * (hash(id, 1) - .5)) / (rows - 1));
            float k = smooth((float) y * .75F, (float) y * 1.12F, (float) now) * unit((lived - Math.abs(s - along.length / 2) * .7F) / 6 - .1F);
            if (k <= .02F) continue;
            Vec3 side = along.way(s).cross(UP), at = up(along.at(s), y).add(side.scale((hash(id, 2) - .5) * .34));
            for (Lean f : friends) {
                Vec3 v = at.subtract(f.at).multiply(1, 0, 1), way = along.way(s).multiply(1, 0, 1).normalize();
                float near = 1 - smooth(f.near, f.wide, (float) v.length());
                if (near > 0) { at = at.add(way.scale((v.dot(way) >= 0 ? 1 : -1) * near * 1.1)); k *= 1 - .5F * near; }
            }
            clump(c, sink == null ? at : sink.apply(at), (j == rows - 1 ? .5F : .6F) * (.88F + .32F * hash(id, 3)), k, id, 10, 1 - dead, 0, dead, LEAF, ash(g));
        }
    }
    private static Bloom[] blooms(float open, int seed, float size, float... at) {
        if (open <= .02F) return null;
        Bloom[] out = new Bloom[at.length];
        for (int i = 0; i < at.length; i++) out[i] = new Bloom(at[i], smooth(0, .65F, open - .35F * hash(seed, i)), size);
        return out;
    }
    /** Arched over whoever is inside: canes that go up, across the top and down the far side. */
    private static void bower(Canvas c, Plant g, float p, double now, float a, float dead, float bloom, UnaryOperator<Vec3> sink) {
        int n = 13, seed = g.seed() % 971;
        Vec3 o = g.root(p);
        double r = GrowthGeometry.BOWER_WIDE;
        float over = smooth(20, 62, (float) g.growth(p)), lived = g.lived(p);
        for (int i = 0; i < n; i++) {
            double q = i * TWO_PI / n, w = 1.05 + .25 * hash(seed, i);
            Path cane = Path.through(flat(o, r, q, 0), flat(o, r * 1.1, q + .05 * w, .85), flat(o, r * .93, q + .2 * w, 1.85), flat(o, r * .42, q + .5 * w, 2.62), flat(o, r * .44, q + 2.4 * w, 2.66), flat(o, r * .9, q + 2.85 * w, 1.85),
                    flat(o, r * 1.08, q + 3 * w, .9), flat(o, r, q + 3.08 * w, .02));
            float climbs = risen(cane, Math.min(2.5, now)), g0 = climbs < 0 ? cane.length * .42F : climbs, tip = Math.max(g0 * easeOut(lived / 7), cane.length * over);
            stem().r(.07F).tip(.55F).fat(1.4F).bark(barked(a)).curl(1 - smooth(.8F, 1, tip / cane.length)).leaves(.22F, .36F).thorns(.3F, .2F).seed(seed + i).dead(dead).shed(dead).ash(ash(g))
                    .blooms(blooms(bloom, seed + i, .2F, .14F, .28F, .42F, .56F, .7F, .84F)).draw(c, cane.moved(sink), tip);
            if (lived < 16) seedling(c, cane.points[0], smooth(0, 3, lived) * (1 - smooth(9, 15, lived)), i, 1.4F);
        }
    }
    private static Vec3 flat(Vec3 at, double r, double a, double y) { return AuroraShapes.flat(at, r, a, y); }

    // ---- Tree

    private static void tree(Canvas c, Plant g, float p) {
        float a = aged(g, p), dead = dead(g, p), k = left(g, p), lived = g.lived(p), bloom = bloom(g, p);
        double growth = g.growth(p), size = g.size();
        int seed = g.seed() % 971;
        Vec3 root = g.root(p);
        if (lived < 16 && !g.is(GrowthGeometry.LEAN)) {
            for (int i = 0; i < 3; i++) seedling(c, AuroraShapes.flat(root, .28, i * 2.1, 0), smooth(0, 3, lived) * (1 - smooth(8, 14, lived)), i * 2, 1.8F);
            if (!g.is(GrowthGeometry.CARRIED)) soil(c, root, lived - 2, 14, seed, 1.1F);
        }
        if (g.is(GrowthGeometry.LEAN)) { lean(c, g, p, a, dead, k); return; }
        double high = GrowthGeometry.tree(growth, lived, size, g.is(GrowthGeometry.LIFT));
        if (g.is(GrowthGeometry.LIFT)) { lift(c, g, p, root, high, a, bloom, dead); return; }
        // Withering, its leaves go first and drift down; then what is left stands bare a moment, and is gone into the ground.
        float sinks = smooth(.45F, 1, k);
        wood().size(7.6 * size, high, GrowthGeometry.trunk(growth, size) * (1 - .6 * sinks), GrowthGeometry.crown(growth, size)).seed(seed).bark(barked(a)).bloom(bloom).dead(dead).ash(ash(g))
                .keep(1 - smooth(.05F, .5F, k)).by(sinks > 0 ? sunk(root.y, sinks) : null).draw(c, root);
        if (k > 0 && k < .95F) shedding(c, g, root.add(0, high * .85, 0), (float) GrowthGeometry.crown(growth, size), k * GrowthGeometry.GONE, root.y);
    }
    /** What a crown lets go of as it withers. */
    private static void shedding(Canvas c, Plant g, Vec3 top, float wide, float e, double floor) {
        puff(c, top, e, petals().n(26).out(wide).up(.4F).life(30).r(.13F).seed(g.seed() % 97).floor(floor).col(ash(g)));
    }
    /** Up under whoever stands on it, its crown open under their feet like a hand. */
    private static void lift(Canvas c, Plant g, float p, Vec3 root, double high, float a, float bloom, float dead) {
        int seed = g.seed() % 971;
        float k = easeOut(g.lived(p) / 20), r = .3F + .22F * k, bark = Math.max(barked(a), smooth(8, 26, g.lived(p)));
        UnaryOperator<Vec3> sink = sink(g, p);
        double h = Math.max(.3, high);
        Path trunk = Path.through(root, root.add(.16, h * .35, .08), root.add(-.1, h * .7, -.08), root.add(0, h - .08, 0)).moved(sink);
        stem().r(r).tip(.6F).fat(1.2F).bark(bark).sides(8).step(.4F).leaves(1, .4F).seed(seed).dead(dead).ash(ash(g)).draw(c, trunk, trunk.length);
        for (int i = 0; i < 6; i++) {
            double q = i * TWO_PI / 6 + .3, l = .6 + 1.1 * k;
            Path roots = Path.through(up(root, r * 1.6), root.add(Math.cos(q) * r * 1.2, r * .7, Math.sin(q) * r * 1.2), root.add(Math.cos(q + .4) * l, .05, Math.sin(q + .4) * l), root.add(Math.cos(q + .6) * l * 1.3, -.08, Math.sin(q + .6) * l * 1.3)).moved(sink);
            stem().r(r * .45F).tip(.3F).fat(.3F).bark(bark).step(.2F).seed(i).dead(dead).ash(ash(g)).draw(c, roots, roots.length);
        }
        for (int i = 0; i < 9; i++) {
            double q = i * TWO_PI / 9, w = .6 + 1.5 * k;
            Path b = Path.through(root.add(0, h - .5, 0), root.add(Math.cos(q) * w * .5, h - .28, Math.sin(q) * w * .5), root.add(Math.cos(q) * w, h - .22 + .16 * (i % 2), Math.sin(q) * w)).moved(sink);
            stem().r(r * .42F).tip(.4F).fat(.4F).bark(bark).step(.2F).seed(i).dead(dead).ash(ash(g)).draw(c, b, b.length);
            clump(c, b.at(b.length), .85F, smooth(.2F, .9F, k), i * 3 + seed, 14, 1 - dead, bloom, dead, LEAF, ash(g));
        }
    }
    /** A trunk that lies along the way its planter ran, up to where they were going. */
    private static void lean(Canvas c, Plant g, float p, float a, float dead, float k) {
        int seed = g.seed() % 971;
        Path path = Path.of(g.path(p)).moved(sink(g, p));
        float tip = path.length * (float) GrowthGeometry.ease(g.lived(p) / 12), bark = Math.max(barked(a), smooth(6, 20, g.lived(p)));
        stem().r(.52F).tip(.5F).fat(1.8F).bark(bark).curl(1 - smooth(8, 14, g.lived(p)), .12F).sides(8).step(.4F).leaves(1.1F, .42F).seed(seed).dead(dead).ash(ash(g)).draw(c, path, tip);
        Vec3 side = norm(g.dir(p).cross(UP));
        for (int i = 0; i < 8; i++) {
            float s = path.length * (.38F + .6F * i / 7), out = smooth(0, 1, (tip - s) / 2 + (tip >= path.length ? 1 : 0));
            if (out <= 0) continue;
            Vec3 at = path.at(s), d = norm(side.scale(i % 2 == 0 ? 1 : -1).add(path.way(s).scale(.5)).add(0, .1, 0));
            Path b = Path.through(at, at.add(d.scale(.8)).add(0, -.05, 0), at.add(d.scale(1.6)).add(0, .1, 0));
            stem().r(.17F).tip(.3F).fat(.5F).bark(bark).curl(1 - out).seed(seed + i).dead(dead).ash(ash(g)).draw(c, b, b.length * out);
            clump(c, b.at(b.length * out), .8F, smooth(.4F, 1, out), seed + i * 3, 13, 1 - dead, bloom(g, p), dead, LEAF, ash(g));
        }
        for (int i = 0; i < 5; i++) {
            double q = i * TWO_PI / 5;
            Vec3 o = path.points[0];
            Path r = Path.through(up(o, .4), o.add(Math.cos(q) * .6, .2, Math.sin(q) * .6), o.add(Math.cos(q + .4) * 1.5, -.05, Math.sin(q + .4) * 1.5));
            stem().r(.24F).tip(.2F).fat(.4F).bark(bark).seed(i).dead(dead).ash(ash(g)).draw(c, r, r.length * smooth(0, 8, g.lived(p)) * (1 - down(g, p)));
        }
    }

    // ---- Over somebody, and out of what is rotten

    /** One flower over whoever is under it, as tall as they will be when it brings them up; it drinks, and beats with it. */
    private static void daisy(Canvas c, Plant g, float p) {
        float a = aged(g, p), dead = dead(g, p), k = left(g, p), lived = g.lived(p), ripe = ripe(a), up = unit(a / 1.9F), beat = 1 + .05F * ripe * sin(c.time() * .5F);
        int seed = g.seed() % 97;
        Vec3 root = g.root(p);
        double h = mixN(.22F, 1.2F, up) * (1 - .8 * down(g, p));
        // The ground is heaped where they went under, and roots go down into it.
        if (c.solid()) for (int i = 0; i < 9; i++) { float s = (.09F + .07F * hash(seed, i)) * easeOut(lived / 6) * (1 - .8F * k); c.box(flat(root, .16 + .28 * hash(seed + 1, i), i * 2.4, s * .25), s, s * .55F, s, i, .2F * i, .1F, own(c, SOIL), 1); }
        for (int i = 0; i < 4; i++) {
            double q = i * TWO_PI / 4 + .5 + seed;
            Path r = Path.through(up(root, .1), flat(root, .3, q, .13), flat(root, .52, q + .4, .02), flat(root, .66, q + .6, -.12));
            stem().r(.035F + .02F * up).tip(.4F).fat(.3F).bark(barked(a)).step(.12F).sides(4).seed(i).dead(dead).draw(c, r, r.length * unit(lived / 8 - .1F * i));
        }
        Path stalk = Path.through(root, root.add(.07, h * .4, .05), root.add(-.05, h * .75, -.03), root.add(0, h, 0));
        stem().r(.05F).tip(.7F).fat(.6F).bark(.25F * up).curl((1 - up) * .9F, .07F).step(.12F).seed(seed).dead(dead).ash(ash(g)).draw(c, stalk, stalk.length);
        for (int i = 0; i < 6; i++) { double q = i * 2.4 + seed; leaf(c, stalk.at(stalk.length * (.05F + .1F * i)), norm(new Vec3(Math.cos(q), .45 - .7 * dead, Math.sin(q))), (.42F - .035F * i) * smooth(0, .9F, a) * (1 - k), .1F, .75F, own(c, mix(i % 2 == 0 ? LEAF : LEAF_L, ash(g), dead))); }
        if (a > .8F) {
            // It nods while it is young, and looks straight up when it is ready.
            Vec3 n = norm(new Vec3(.8 * (1 - ripe), .25 + ripe, .35 * (1 - ripe)));
            flower(c, stalk.points[stalk.points.length - 1], n, (.2F + .24F * ripe) * beat * (1 - k), .3F + .7F * ripe, seed);
        }
    }
    /** Up out of rot in a third of a second, ripe as it comes; then it swells, and shakes, until it goes. */
    private static void rose(Canvas c, Plant g, float p) {
        float lived = g.lived(p), k = left(g, p), dead = dead(g, p), up = easeOut(lived / 7), fuse = com.jayptucker.heroesevolved.overgrowth.ComeUpRoses.FUSE, swells = smooth(fuse * .45F, fuse, lived);
        int seed = g.seed() % 97;
        Vec3 root = g.root(p), shake = new Vec3(Math.sin(c.time() * 2.3 + seed), 0, Math.cos(c.time() * 2.9 + seed)).scale(.035 * swells * swells);
        if (lived < 16) soil(c, root, lived, 10, seed, .8F);
        for (int i = 0; i < 5; i++) {
            double q = i * TWO_PI / 5 + seed, h = (.85 + .4 * hash(seed, i)) * (1 - .7 * down(g, p)), out = .34 + .3 * hash(seed + 1, i);
            Path cane = Path.through(root, flat(root, out * .3, q, h * .45), flat(root, out * .8, q + .25, h * .85), flat(root, out * 1.15, q + .4, h).add(shake));
            // The foot of it is what it grew on.
            stem().r(.045F).tip(.6F).fat(.5F).bark(1).leaves(.22F, .26F).thorns(.2F, .16F).step(.13F).seed(seed + i).dead(Math.max(dead, .22F)).ash(rgb(0x7A3B1E)).draw(c, cane, cane.length * up);
            float open = smooth(3 + i * .8F, 9 + i * .8F, lived) * (1 - smooth(0, .12F, k)), size = (.21F + .06F * hash(seed + 2, i)) * (1 + .4F * swells);
            if (open > .02F) flower(c, cane.points[cane.points.length - 1], norm(flat(Vec3.ZERO, .5, q + .4, .8)), size, open, seed + i);
        }
        flower(c, root.add(0, .95 * up, 0).add(shake), UP, .3F * (1 + .45F * swells) * up, smooth(4, 10, lived) * (1 - smooth(0, .12F, k)), seed);
    }

    // ---- Tendril and snare

    private static void tendril(Canvas c, Plant g, float p) {
        if (!c.solid() && !(c.glow() && c.daylight < .7F)) return;
        Vec3 root = g.root(p), to = g.body(p);
        Entity on = g.on();
        float a = aged(g, p), dead = dead(g, p), k = left(g, p), lived = g.lived(p);
        double far = Math.max(1, g.size());
        int reach = GrowthGeometry.reaches(root.distanceTo(to));
        float out = smooth(-.05F, 1, lived / reach), bloom = bloom(g, p);
        boolean friend = on != null && !(on instanceof net.minecraft.world.entity.monster.Enemy) && g.size() <= 1.01;
        float coil = g.held() && lived > reach ? unit(1 - (float) (GrowthGeometry.leash(g.growth(p), far) / Math.max(1.4, far))) * .95F * (friend ? .2F : 1) : 0;
        if (g.gone()) { coil *= 1 - smooth(0, .1F, k); to = to.lerp(root.add(norm(to.subtract(root).multiply(1, 0, 1)).scale(1.4)).add(0, .15, 0), smooth(.08F, .45F, k)); }
        leash(c, root, to, out, coil, a, bloom, dead, (.32F * (1 - smooth(reach, reach + 14, lived)) + (friend ? .3F : 0)) * out, .085F, g.seed() % 97, ash(g), sink(g, p));
        if (lived < 14) soil(c, root, lived, 10, g.seed() % 97, 1);
        // Round whoever it has, a turn at a time as it closes.
        if (on != null && !g.gone()) {
            float w = Math.max(.22F, on.getBbWidth() * .5F + .06F), h = on.getBbHeight();
            wound(c, on.getPosition(p), h * .3F, h * mixN(.62F, .8F, unit(a / 2)), w, 1.6F + 1.6F * unit(a / 2), smooth(reach - 2, reach + 20 + 60 * unit(a - 1), lived), PI, .055F + .02F * unit(a - 1), barked(a), bloom, 0, g.seed() % 97);
        }
    }
    /** A vine from its root to what it has hold of: its slack wound up in coils, and its foot gripping the ground. */
    static void leash(Canvas c, Vec3 root, Vec3 to, float out, float coil, float a, float bloom, float dead, float sag, float r, int seed, float[] ash, UnaryOperator<Vec3> by) {
        Path p = coil(root, to, coil, sag).moved(by);
        stem().r(r).tip(.6F).fat(1).bark(barked(a) * .9F).curl(1 - smooth(.85F, 1, out)).leaves(.55F + .9F * coil, .3F).seed(seed).step(coil > .05F ? .17F : .26F).dead(dead).shed(dead).ash(ash)
                .blooms(blooms(bloom, seed, .2F, .12F, .3F, .5F, .7F, .88F)).draw(c, p, p.length * out);
        if (out > .02F && detail > .4F) for (int i = 0; i < 4; i++) {
            double q = i * 1.6 + .4;
            Path f = Path.through(up(root, .12), root.add(Math.cos(q) * .28, .09, Math.sin(q) * .28), root.add(Math.cos(q) * .58, -.05, Math.sin(q) * .58));
            stem().r(r * .7F).tip(.4F).fat(.2F).bark(barked(a)).step(.15F).sides(4).dead(dead).ash(ash).draw(c, f, f.length * (1 - dead * .6F));
        }
    }

    /** A sapling bent right over to a loop on the ground; and, sprung, straight up with somebody hanging off it. */
    private static void snare(Canvas c, Plant g, float p) {
        Vec3 noose = g.root(p), d = g.dir(p).multiply(1, 0, 1);
        d = d.lengthSqr() < .01 ? new Vec3(1, 0, 0) : d.normalize();
        Vec3 foot = noose.subtract(d.scale(2.2)), way = d;
        boolean asleep = g.is(GrowthGeometry.ASLEEP);
        float a = aged(g, p), lived = g.lived(p), dead = dead(g, p), bloom = bloom(g, p);
        Entity on = g.on();
        float since = asleep ? 0 : SPRUNG.computeIfAbsent(g.id, id -> c.level.getGameTime()) == null ? 0 : c.level.getGameTime() + p - SPRUNG.get(g.id);
        if (asleep) SPRUNG.remove(g.id);
        if (SPRUNG.size() > 64) SPRUNG.clear();
        // It overshoots, and shivers to a stop.
        double up = asleep ? 0 : 1 - Math.exp(-since * .42) * Math.cos(since * .62), k = asleep ? smooth(6, 18, lived) : 1 - up * .86;
        double[][] straight = {{0, 0}, {.1, 1.35}, {.2, 2.6}, {.75, 3.75}, {1.7, 4.7}}, bent = {{0, 0}, {.15, 1.3}, {.9, 2.15}, {1.95, 1.35}, {2.2, .12}};
        Vec3[] pts = new Vec3[5];
        for (int i = 0; i < 5; i++) pts[i] = foot.add(way.scale(clampedLerp(straight[i][0], bent[i][0], k))).add(0, clampedLerp(straight[i][1], bent[i][1], k), 0);
        Path path = Path.through(pts).moved(sink(g, p));
        stem().r(.14F).tip(.3F).bark(.25F + .75F * barked(a)).curl(1 - smooth(4, 12, lived)).leaves(.32F, .36F).seed(g.seed() % 97).step(.2F).dead(dead).shed(dead).ash(ash(g)).blooms(blooms(bloom, g.seed() % 97, .22F, .4F, .55F, .7F, .82F, .93F))
                .draw(c, path, path.length * smooth(0, 8, lived));
        if (lived < 14) soil(c, foot, lived, 8, 3, 1);
        if (asleep && k > .3) {
            Vec3 side = way.cross(UP);
            Vec3[] loop = new Vec3[15];
            for (int i = 0; i < 15; i++) { double q = i / 14.0 * TWO_PI * k; loop[i] = noose.add(way.scale(.42 * Math.cos(q))).add(side.scale(.42 * Math.sin(q))).add(0, .06, 0); }
            Path l = Path.raw(loop);
            stem().r(.05F).tip(.7F).bark(.4F).fat(.3F).step(.14F).leaves(.42F, .2F).sides(4).draw(c, l, l.length);
        }
        if (on != null && !g.gone()) {
            Vec3 tip = path.points[path.points.length - 1], feet = on.getPosition(p);
            float w = Math.max(.2F, on.getBbWidth() * .32F);
            Path l = Path.through(tip, tip.lerp(feet.add(0, on.getBbHeight() * .96, 0), .5).add(.05, 0, 0), feet.add(0, on.getBbHeight() * .9, 0));
            stem().r(.055F).tip(.8F).bark(.6F).step(.14F).sides(4).draw(c, l, l.length);
            wound(c, feet, on.getBbHeight() * .78F, on.getBbHeight() * .94F, w, 2, smooth(0, 3, since), 0, .05F, .6F, 0, 0, 3);
        }
    }
    private static final Map<Integer, Long> SPRUNG = new HashMap<>();

    // ---- The small ones

    private static void cactus(Canvas c, Plant g, float p) {
        Vec3 o = g.root(p);
        float a = aged(g, p), dead = dead(g, p), k = (float) GrowthGeometry.back(g.lived(p) / 8);
        UnaryOperator<Vec3> sink = sink(g, p);
        Path body = Path.through(up(o, -.05), up(o, .45 * k), up(o, .95 * k), up(o, 1.32 * k)).moved(sink);
        ribbed(c, body, .33F, dead, ash(g));
        for (int s = -1; s <= 1; s += 2) {
            double q = g.seed() + (s > 0 ? 0 : 2.6), y = s > 0 ? .55 : .75;
            Vec3 d = new Vec3(Math.cos(q), 0, Math.sin(q));
            float out = smooth(.6F, 1, k) * (.6F + .4F * unit(a - 1));
            Path arm = Path.through(up(o, y), o.add(d.scale(.42)).add(0, y + .02, 0), o.add(d.scale(.58)).add(0, y + .2, 0), o.add(d.scale(.6)).add(0, y + .6 * out, 0)).moved(sink);
            if (out > .05F) ribbed(c, arm, .16F, dead, ash(g));
        }
        float bloom = bloom(g, p);
        if (bloom > 0) for (int i = 0; i < 3; i++) flower(c, up(o, 1.36 * k).add(Math.cos(i * 2.1) * .15, 0, Math.sin(i * 2.1) * .15), new Vec3(Math.cos(i * 2.1) * .5, 1, Math.sin(i * 2.1) * .5), .22F, bloom, i);
        if (g.lived(p) < 12) soil(c, o, g.lived(p), 8, 3, 1);
    }
    /** A fat green column with ribs down it, and spines along each rib. */
    private static void ribbed(Canvas c, Path p, float r, float dead, float[] ash) {
        if (!c.solid()) return;
        int n = 9, ribs = 7;
        float[] deep = own(c, mix(mix(LEAF_D, LEAF, .45F), ash, dead)), light = own(c, mix(mix(LEAF, LEAF_L, .25F), ash, dead));
        for (int j = 0; j < ribs; j++) for (int i = 0; i < n; i++) {
            float s0 = p.length * i / n, s1 = p.length * (i + 1) / n, r0 = r * round(i / (float) n), r1 = r * round((i + 1F) / n);
            Vec3 a = p.at(s0), b = p.at(s1), w = p.way(s0);
            double q = j * TWO_PI / ribs, e = TWO_PI / ribs / 2;
            Vec3 out = OvergrowthShapes.round(w, q), in0 = OvergrowthShapes.round(w, q - e), in1 = OvergrowthShapes.round(w, q + e);
            Vec3 r00 = a.add(out.scale(r0)), r11 = b.add(out.scale(r1));
            for (int s = 0; s < 2; s++) {
                Vec3 in = s == 0 ? in0 : in1, v0 = a.add(in.scale(r0 * .74)), v1 = b.add(in.scale(r1 * .74)), n0 = norm(out.add(in.scale(.6)));
                face(c, r00, r11, v1, light, n0); face(c, r00, v1, v0, deep, n0);
            }
            if (i % 2 == 1 && detail > .6F) for (int t = -1; t <= 1; t++) thorn(c, r00, norm(out.add(w.scale(.4 * t + .2)).add(in0.scale(.3 * t))), .15F * (1 - dead * .5F), .014F);
        }
    }
    private static float round(float k) { return k > .82F ? sqrt(Math.max(.02F, 1 - (k - .82F) * (k - .82F) / .0324F)) : k < .1F ? .8F + 2 * k : 1; }

    private static void poppies(Canvas c, Plant g, float p) {
        Vec3 o = g.root(p);
        float lived = g.lived(p), dead = dead(g, p), d = down(g, p), t = clock(c);
        int n = Math.round(46 * Math.max(.45F, detail));
        for (int i = 0; i < n; i++) {
            float r = (float) g.size() * sqrt((i + .5F) / n), q = i * 2.4F + g.seed() % 7, k = easeOut((lived - r * 3 - hash(i, 3) * 4) / 9), lean = .12F * sin(t * .06F + i);
            if (k <= 0) continue;
            Vec3 at = AuroraShapes.flat(o, r, q, 0);
            float h = (.42F + .34F * hash(i, 5)) * k * (1 - .9F * easeIn(d));
            Path s = Path.through(at, at.add(.04, h * .5, .02), at.add(lean + .1 * dead, h, .06));
            stem().r(.018F).tip(.8F).fat(.1F).bark(0).step(.2F).sides(3).dead(dead).ash(ash(g)).draw(c, s, s.length);
            leaf(c, up(at, .03), norm(new Vec3(Math.cos(q * 3), .7, Math.sin(q * 3))), .3F * k, .07F, .8F, own(c, mix(LEAF, ash(g), dead)));
            flower(c, s.points[s.points.length - 1], new Vec3(lean, 1, .2), .19F, smooth(.5F, 1, k) * (1 - dead), i);
        }
    }

    private static void trellis(Canvas c, Plant g, float p) {
        Vec3 low = g.path().getFirst(), high = g.path().getLast(), n = g.dir(), side = norm(n.cross(UP));
        double h = high.y - low.y, up = h * GrowthGeometry.ease(g.lived(p) / 14), w = g.size() * .5;
        float dead = dead(g, p), a = aged(g, p), bark = Math.max(.3F, barked(a));
        UnaryOperator<Vec3> sink = sink(g, p);
        int across = 5, seed = g.seed() % 97;
        for (int i = 0; i < across; i++) {
            Vec3[] pts = new Vec3[Math.max(3, (int) (h / 1.4) + 2)];
            for (int j = 0; j < pts.length; j++) {
                double k = j / (pts.length - 1.0), x = w * Math.sin(k * h * .55 + i * TWO_PI / across + seed) * .95;
                pts[j] = low.add(side.scale(x)).add(n.scale(.09 + .05 * Math.cos(k * h * .55 + i))).add(0, h * k, 0);
            }
            Path v = Path.through(pts).moved(sink);
            stem().r(.055F).tip(.5F).fat(1).bark(bark).curl(1 - smooth(.9F, 1, (float) (up / Math.max(.1, h)))).leaves(.42F, .34F).seed(seed + i).step(.3F).dead(dead).shed(dead).ash(ash(g)).blooms(blooms(bloom(g, p), i, .18F, .3F, .6F, .9F)).draw(c, v, v.length * (float) (up / Math.max(.1, h)));
        }
        if (g.lived(p) < 14) soil(c, low, g.lived(p), 8, seed, 1);
    }
    /** Vines laid over nothing: ropes along, and across them a weave you can walk on. */
    private static void net(Canvas c, Plant g, float p) {
        Vec3 from = g.path().getFirst(), to = g.path().getLast(), d = norm(to.subtract(from)), side = norm(d.cross(UP));
        float len = (float) from.distanceTo(to), out = len * (float) GrowthGeometry.ease(g.lived(p) / 16), dead = dead(g, p), dn = down(g, p), a = aged(g, p), bark = Math.max(.35F, barked(a));
        double w = g.size() * .5;
        UnaryOperator<Vec3> fall = dn <= 0 ? null : v -> v.add(0, -4 * easeIn(dn) * Math.sin(Math.PI * clamp(v.subtract(from).dot(d) / len, .1, .9)), 0);
        for (int i = 0; i < 5; i++) {
            double x = w * (i / 2.0 - 1);
            Vec3[] pts = new Vec3[Math.max(4, (int) len)];
            for (int j = 0; j < pts.length; j++) { double k = j / (pts.length - 1.0); pts[j] = from.add(d.scale(len * k)).add(side.scale(x + .12 * Math.sin(k * len * 1.3 + i))).add(0, -.09 + .03 * Math.sin(k * len * 2 + i * 2), 0); }
            Path v = Path.through(pts).moved(fall);
            stem().r(i % 4 == 0 ? .09F : .055F).tip(.7F).fat(1).bark(bark).curl(1 - smooth(.92F, 1, out / len)).leaves(.55F, .28F).roll(new Vec3(0, 1, 0)).seed(i).step(.4F).dead(dead).ash(ash(g)).draw(c, v, v.length * out / len);
        }
        int n = (int) (len / .7);
        for (int i = 1; i < n; i++) {
            float s = len * i / n, k = smooth(0, 1.5F, out - s);
            if (k <= 0) continue;
            double sk = i % 2 == 0 ? .5 : -.5;
            Path v = Path.through(from.add(d.scale(s - sk)).add(side.scale(-w)).add(0, -.09, 0), from.add(d.scale(s)).add(0, -.12, 0), from.add(d.scale(s + sk)).add(side.scale(w)).add(0, -.09, 0)).moved(fall);
            stem().r(.04F).tip(.8F).fat(.3F).bark(bark * .8F).step(.4F).sides(4).leaves(.9F, .24F).seed(i).dead(dead).ash(ash(g)).draw(c, v, v.length * k);
        }
    }

    private static void line(Canvas c, Plant g, float p) {
        Vec3 from = g.path().getFirst(), to = g.path().getLast();
        float out = unit(g.lived(p) / GrowthGeometry.reaches(g.size())), dead = dead(g, p), k = down(g, p), a = aged(g, p);
        Path v = OvergrowthShapes.coil(from, to, 0, (float) Math.min(1.1, g.size() * .03) + 5 * easeIn(k));
        stem().r(.07F).tip(.9F).fat(.8F).bark(barked(a)).curl(1 - smooth(.95F, 1, out)).leaves(.8F, .28F).seed(g.seed() % 97).step(.4F).dead(dead).shed(dead).ash(ash(g)).blooms(blooms(bloom(g, p), 3, .18F, .1F, .3F, .5F, .7F, .9F)).draw(c, v, v.length * out);
        // Both ends hold on with fingers.
        for (int e = 0; e < 2; e++) {
            Vec3 o = e == 0 ? from : to, d = norm(to.subtract(from)).scale(e == 0 ? -1 : 1);
            if (e == 1 && out < 1) break;
            for (int i = 0; i < 4; i++) {
                Vec3 r = OvergrowthShapes.round(d, i * 1.6);
                Path f = Path.through(o, o.add(r.scale(.22)).add(d.scale(.08)), o.add(r.scale(.5)).add(d.scale(.14)));
                stem().r(.045F).tip(.3F).fat(.2F).bark(1).step(.15F).sides(4).dead(dead).ash(ash(g)).draw(c, f, f.length * (1 - k));
            }
        }
    }

    private static void bough(Canvas c, Plant g, float p) {
        float out = smooth(0, 5, g.lived(p)), dead = dead(g, p);
        Path v = Path.of(g.path(p)).moved(sink(g, p));
        stem().r(.24F).tip(.45F).fat(.8F).bark(1).curl(1 - out).leaves(.6F, .36F).seed(g.seed() % 97).sides(7).dead(dead).shed(dead).ash(ash(g)).draw(c, v, v.length * out);
        for (int i = 0; i < 4; i++) {
            float s = v.length * (.45F + .55F * i / 3), k = smooth(3 + i, 9 + i, g.lived(p));
            Vec3 at = v.at(s), side = v.way(s).cross(UP).normalize().scale(i % 2 == 0 ? .45 : -.45);
            clump(c, i == 3 ? at : at.add(side).add(0, -.12, 0), .7F, k, i * 5 + 2, 13, 1 - dead, 0, dead, LEAF, ash(g));
        }
    }

    private static void reed(Canvas c, Plant g, float p) {
        Vec3 low = g.path().getFirst(), high = g.path().getLast();
        float out = easeOut(g.lived(p) / 9), dead = dead(g, p);
        double h = high.y - low.y + 1.1;
        UnaryOperator<Vec3> sink = sink(g, p);
        for (int i = 0; i < 6; i++) {
            double q = i * 2.4, r = .1 + .05 * i, top = h * (.75 + .25 * hash(i, 3));
            Vec3 o = AuroraShapes.flat(low, r, q, 0);
            Path v = Path.through(o, o.add(Math.cos(q) * .05, top * .5, Math.sin(q) * .05), o.add(Math.cos(q) * .18, top, Math.sin(q) * .18)).moved(sink);
            stem().r(.035F).tip(.6F).fat(.6F).bark(0).step(.4F).sides(4).leaves(1.1F, .5F).seed(i).dead(dead).ash(ash(g)).draw(c, v, v.length * out);
            if (out > .8F && c.solid()) { Vec3 t = v.at(v.length); c.shard(up(t, -.05), up(t, .32), .06F, 6, 0, own(c, mix(BARK, ash(g), dead)), 1); }
        }
    }

    /** Two crossed poles of living wood in a coat of leaves, with a face of bark and somebody's idea of a crown. */
    private static void scarecrow(Canvas c, Plant g, float p) {
        Vec3 o = g.root(p), f = norm(g.dir(p).multiply(1, 0, 1)), side = f.cross(UP);
        float out = smooth(0, 12, g.lived(p)), dead = dead(g, p), t = clock(c);
        UnaryOperator<Vec3> sink = sink(g, p);
        Path pole = Path.through(up(o, -.05), o.add(side.scale(.05)).add(0, .7, 0), o.add(side.scale(-.04)).add(0, 1.4, 0), up(o, 1.85)).moved(sink);
        stem().r(.09F).tip(.8F).bark(1).fat(.4F).seed(2).dead(dead).ash(ash(g)).draw(c, pole, pole.length * out);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 sh = up(o, 1.35), d = side.scale(s);
            Path arm = Path.through(sh, sh.add(d.scale(.45)).add(0, .1, 0), sh.add(d.scale(.9)).add(0, -.02 + .05 * Math.sin(t * .07 + s), 0)).moved(sink);
            float k = smooth(8, 16, g.lived(p));
            stem().r(.065F).tip(.6F).bark(1).fat(.3F).leaves(.16F, .3F).seed(3 + s).dead(dead).ash(ash(g)).draw(c, arm, arm.length * k);
            for (int i = 0; i < 3; i++) { Vec3 h = arm.at(arm.length * k); thorn(c, h, norm(d.add(0, (i - 1) * .7, 0).add(f.scale(.3))), .22F * k, .025F); }
        }
        float k = smooth(10, 20, g.lived(p)) * (1 - dead);
        // The coat hangs in tiers.
        for (int i = 0; i < 3; i++) for (int j = 0; j < 9; j++) {
            double q = j * TWO_PI / 9 + i * .35;
            Vec3 d = new Vec3(Math.cos(q), 0, Math.sin(q));
            leaf(c, o.add(d.scale(.1 + .05 * i)).add(0, 1.42 - .3 * i, 0), norm(d.scale(.55).add(0, -1, 0)), .52F * k, .15F, .7F, own(c, mix((i + j) % 2 == 0 ? LEAF : mix(LEAF, LEAF_D, .6F), ash(g), dead)));
        }
        if (c.solid() && k > .05F) {
            Vec3 head = up(o, 2.02);
            c.shard(up(head, -.24 * k), up(head, .3 * k), .23F * k, 7, 1, own(c, BARK), 1);
            // Two buds for eyes: shut until somebody hostile is near enough to see them open.
            for (int s = -1; s <= 1; s += 2) flower(c, head.add(f.scale(.2)).add(side.scale(.085 * s)).add(0, .06, 0), f, .085F, k, s);
            for (int j = 0; j < 7; j++) { double q = j * TWO_PI / 7; leaf(c, up(head, .2 * k), norm(new Vec3(Math.cos(q), .8, Math.sin(q))), .32F * k, .09F, .6F, own(c, j % 2 == 0 ? LEAF_L : LEAF)); }
        }
    }

    /** Staves of wood shut round a friend, that open out again like petals. */
    private static void hollow(Canvas c, Plant g, float p) {
        if (!c.solid()) return;
        float lived = g.lived(p), k = left(g, p), out = smooth(0, 7, lived), shut = smooth(3, 10, lived) * (1 - smooth(0, .4F, k));
        Vec3 o = g.root(p);
        // From inside, in your own eyes, they stand a little farther back.
        boolean in = ConjureArt.self(Minecraft.getInstance().player) && g.on() == Minecraft.getInstance().player;
        staves(c, o, out * (1 - .85F * smooth(.35F, 1, k)), shut, 9, in ? .95F : .76F, (float) GrowthGeometry.HOLLOW_HIGH - .1F, in ? .2F : .27F, smooth(0, 12, lived), smooth(.3F, .9F, k), smooth(70, 90, lived) * (1 - dead(g, p)), g.seed() % 7);
        // A small live crown out of the top of it, so it is a tree somebody is inside and not a shell. It comes apart as the trunk opens.
        Vec3 neck = up(o, GrowthGeometry.HOLLOW_HIGH - .3);
        if (k > 0) puff(c, neck.add(0, .4, 0), k * GrowthGeometry.GONE, petals().n(26).out(1.3F).up(.5F).life(28).r(.12F).seed(g.seed() % 97).floor(o.y).col(LEAF));
        for (int i = 0; i < 5; i++) {
            double q = i * 2.4 + g.seed(), l = .75 + .2 * (i % 3);
            float grow = smooth(6 + i, 15 + i, lived) * (1 - smooth(0, .14F, k));
            if (grow <= .02F) continue;
            Path b = Path.through(up(neck, -.2), neck.add(Math.cos(q) * l * .4, .3, Math.sin(q) * l * .4), neck.add(Math.cos(q) * l, .45 + .1 * i, Math.sin(q) * l));
            stem().r(.1F).tip(.35F).fat(.4F).seed(i).step(.2F).draw(c, b, b.length * grow);
            clump(c, b.at(b.length * grow), .62F, smooth(.4F, 1, grow), i * 3 + g.seed() % 97, 12, 1, smooth(70, 90, lived) * grow, 0, LEAF, ash(g));
        }
        if (lived < 14) soil(c, o, lived, 14, 3, 1.2F);
    }

    // ---- The Runner

    /** A stem that grows on under whoever rides it: what has grown is kept, and only its end is built each frame. */
    private static void runner(Canvas c, Plant g, float p) {
        if (c.soft()) return;
        List<Vec3> path = g.path();
        int n = path.size();
        if (n < 2) return;
        float dead = dead(g, p), gone = g.gone(p);
        Kept k = KEPT.computeIfAbsent(g.id, id -> new Kept());
        double now = c.level.getGameTime() + (double) p;
        if (c.solid()) {
            // Its end grows from the point before to the newest.
            List<Vec3> seen = new ArrayList<>(path);
            float tip = g.tip(p);
            Vec3 last = seen.get(n - 2).lerp(seen.get(n - 1), tip);
            seen.set(n - 1, last);
            Path line = Path.of(seen).moved(sink(g, p));
            // All of it once nobody is on it; all but its newest six blocks while it is still growing.
            boolean whole = gone >= 0 || tip >= 1 && !riding(g);
            float stands = whole ? line.length : Math.max(0, line.length - 6);
            if (k.stale(c, g, now, gone >= 0 ? 0 : 40) || stands - k.length > (whole ? .01F : 4) || k.length > line.length + .01F) {
                k.length = stands;
                keep(c, k, g, now, () -> rope(c, line, 0, stands, whole ? 0 : 99, dead, ash(g), g.seed() % 97));
            }
            c.replay(k.solid, 0, k.solid.size);
            if (k.length < line.length - .01F) rope(c, line, k.length, line.length, 0, dead, ash(g), g.seed() % 97);
        }
    }
    private static boolean riding(Plant g) { var held = com.jayptucker.heroesevolved.client.ClientReserves.get(g.owner, "overgrowth"); return held != null && held.flag(com.jayptucker.heroesevolved.overgrowth.OvergrowthService.RUNNING); }
    /** Three stems laid together, broad enough to stand on, between two places along it. {@code past} is how much more has grown beyond the second. */
    private static void rope(Canvas c, Path p, float from, float to, float past, float dead, float[] ash, int seed) {
        if (to - from < .1F) return;
        for (int i = 0; i < 3; i++) {
            float x = (i - 1) * .27F;
            // Each lies beside the last, over and under.
            int m = Math.max(2, (int) Math.ceil((to - from) / .45F));
            Vec3[] pts = new Vec3[m + 1];
            float[] rad = new float[m + 1];
            float[][] col = new float[m + 1][];
            for (int j = 0; j <= m; j++) {
                float s = mixN(from, to, j / (float) m), back = to - s + past;
                Vec3 way = p.way(s), side = way.cross(UP); side = side.lengthSqr() < .01 ? new Vec3(1, 0, 0) : side.normalize();
                double turn = s * .8 + i * TWO_PI / 3;
                pts[j] = p.at(s).add(side.scale(x + .11 * Math.sin(turn))).add(0, -.16 + .07 * Math.cos(turn), 0);
                rad[j] = (i == 1 ? .19F : .14F) * (.3F + .7F * smooth(0, 2.4F, back));
                col[j] = own(c, mix(mix(LEAF_L, j % 2 == 0 ? BARK : mix(BARK, BARK_D, .35F), smooth(.8F, 3.2F, back)), ash, dead * .85F));
            }
            tube(c, pts, rad, col, m + 1, detail < .6F ? 4 : 6);
        }
        float apart = .5F / Math.max(.4F, detail);
        for (int i = (int) Math.ceil(from / apart); i * apart < to; i++) {
            float s = i * apart, back = to - s + past, k = smooth(.1F, 1.3F, back);
            if (hash(seed + 5, i) < dead) continue;
            Vec3 way = p.way(s), side = way.cross(UP); side = side.lengthSqr() < .01 ? new Vec3(1, 0, 0) : side.normalize();
            for (int e = -1; e <= 1; e += 2) leaf(c, p.at(s).add(side.scale(.3 * e)).add(0, -.12, 0), norm(side.scale(e).add(way.scale(.55)).add(0, .22 + .2 * hash(seed, i), 0)), (.42F + .2F * hash(seed + e, i)) * k, .14F, k,
                    own(c, mix(mix(LEAF_L, hash(seed + 2, i) < .4F ? mix(LEAF, LEAF_D, .7F) : LEAF, smooth(.3F, 2, back)), ash, dead)));
        }
        // Its end is still curled up.
        if (past <= 0 && dead <= 0) {
            Vec3 way = p.way(to);
            Path end = Path.raw(new Vec3[]{p.at(to).subtract(way.scale(.3)).add(0, -.12, 0), p.at(to).add(way.scale(.35)).add(0, -.02, 0)});
            stem().r(.13F).tip(.7F).bark(0).curl(1, .13F).roll(UP).draw(c, end, end.length);
        }
    }

    // ---- The Wood Walks

    /** A tree up on its roots: the crown is kept and carried, and its five legs step over each other. */
    private static void strider(Canvas c, Plant g, float p) {
        if (c.soft()) return;
        double size = g.size();
        float s = (float) size, t = clock(c), lived = g.lived(p), up = smooth(0, GrowthGeometry.WALK_UP, lived) * (1 - left(g, p)), dead = dead(g, p);
        int seed = g.seed() % 971;
        Vec3 root = g.root(p), dir = g.dir(p), off = g.off(p);
        double walked = off.y;
        boolean going = g.moving();
        float swing = lived - (float) off.x;
        float wind = swing >= 0 && swing < 26 ? smooth(0, 6, swing) - smooth(6, 10, swing) : 0, hit = swing >= 0 && swing < 40 ? smooth(6, 10, swing) * (1 - smooth(14, 28, swing)) : 0;
        double phase = walked * 1.05 + seed, lift = 1.05 * s * up, bob = .12 * s * up * Math.abs(Math.sin(phase * Math.PI)) * (going ? 1 : .15);
        Vec3 o = root.add(0, lift + bob, 0), side = dir.cross(UP);
        double sway = .09 * Math.sin(phase * Math.PI) * up + .03 * Math.sin(t * .08), pitch = -(.1 * up * (going ? 1 : .3) + .24 * hit - .14 * wind), turn = -.75 * wind + 1.05 * hit;
        Kept k = KEPT.computeIfAbsent(g.id, id -> new Kept());
        if (c.solid()) {
            double now = c.level.getGameTime() + (double) p;
            // Told of again every few steps, it is still the same tree.
            if (k.of != null && !g.gone()) k.of = g;
            if (k.stale(c, g, now, g.gone() ? 0 : 60)) keep(c, k, g, now, () -> wood().size(4.6 * size, 4.6 * size, .42 * size, 1.95 * size).seed(seed).boughs(7, 15).bloom(1 - dead).dead(dead).keep(1 - dead).ash(ash(g)).rootless().draw(c, Vec3.ZERO));
            double yaw = Math.atan2(dir.z, dir.x), cy = Math.cos(yaw + turn), sy = Math.sin(yaw + turn), cp = Math.cos(pitch), sp = Math.sin(pitch), cr = Math.cos(sway), sr = Math.sin(sway), bend = .1 * hit - .06 * wind;
            c.replay(k.solid, v -> {
                // Bent along itself first, then leant forward, rolled, and turned to face the way it goes.
                double x = v[0] + (bend) * v[1] * v[1] * .3, y = v[1], z = v[2] + .02 * Math.sin(t * .1 + v[1]) * v[1];
                double x1 = x * cp - y * sp, y1 = x * sp + y * cp, y2 = y1 * cr - z * sr, z2 = y1 * sr + z * cr;
                v[0] = o.x + x1 * cy - z2 * sy; v[1] = o.y + y2; v[2] = o.z + x1 * sy + z2 * cy;
            });
            for (int i = 0; i < 5; i++) {
                double q = i * TWO_PI / 5 + .5 + seed, ox = Math.cos(q) * .95 * s, oz = Math.sin(q) * .95 * s, stride = 1.5 * Math.max(.7, s);
                double u = walked / stride + i * .4 + seed * .3, n = Math.floor(u), f = u - n, step = smooth(.62F, 1, (float) f);
                // A foot stays where it was set down until it is lifted over the rest.
                double ahead = (n + step - u + .5) * stride, high = .55 * s * Math.sin(Math.PI * clamp((f - .62) / .38, 0, 1)) * up;
                Vec3 out = new Vec3(ox, 0, oz), foot = root.add(out.scale(1.35)).add(dir.scale(ahead * up)).add(0, high - .12 * (1 - up), 0), hip = o.add(Math.cos(q) * .2 * s, .4 * s, Math.sin(q) * .2 * s);
                Vec3 knee = hip.lerp(foot, .5).add(out.scale(.45 * up)).add(0, .55 * s * up + .1, 0);
                Path leg = Path.through(hip, knee, up(foot, .12), foot.add(out.scale(.3)).add(0, -.06 + high * .5, 0));
                stem().r(.2F * s).tip(.35F).fat(.4F).step(.18F).seed(i).dead(dead).ash(ash(g)).draw(c, leg, leg.length);
            }
            if (lived < 24) for (int i = 0; i < 5; i++) soil(c, AuroraShapes.flat(root, 1.2 * s, i * TWO_PI / 5 + seed, 0), lived - 1 - i, 9, i + seed, 1.2F);
        } else if (c.daylight < .7F) {
            double yaw = Math.atan2(dir.z, dir.x) + turn, cy = Math.cos(yaw), sy = Math.sin(yaw);
            for (Light l : k.lights) c.glow(o.add(l.at().x * cy - l.at().z * sy, l.at().y, l.at().x * sy + l.at().z * cy), l.r(), PINK, l.a());
        }
    }
}
