package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.flat;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.*;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Overgrowth's great moments on {@link OvergrowthShapes}: waking, Gone Wild and how it ends, the two signatures and the
 * three Supers. Their beats are {@link GrowthGeometry}'s, which the server strikes by.
 */
final class OvergrowthGreatArt {
    /** Autumn is the one time it is any other colour, and only in Four Seasons. */
    private static final float[] AMBER = {.78F, .42F, .16F}, GOLD = {.85F, .6F, .22F};
    /** What a long one has settled into, so a tree that stands for twelve seconds is built once. */
    private static final class Still { final Recording solid = new Recording(); final List<Light> lights = new ArrayList<>(); double at = -1e9; float day, detail; }
    private static final Map<Active, Still> STILL = new WeakHashMap<>();
    private static final Map<Active, List<Vec3>> THICKETS = new WeakHashMap<>();

    private OvergrowthGreatArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case OG_AWAKEN -> awaken(c, a, t);
            case OG_WILD -> wild(c, a, t);
            case OG_SELF -> self(c, a, t);
            case OG_SPLIT -> split(c, a, t);
            case OG_UPROOT -> uproot(c, a, t);
            case OG_YEAR -> year(c, a, t);
            case OG_ULT_TRAP -> trap(c, a, t);
            case OG_ULT_OAK -> oak(c, a, t);
            case OG_BOUGH -> bough(c, a, t);
            case OG_ULT_ORCHARD -> orchard(c, a, t);
            default -> {}
        }
    }

    /** Draws {@code build}, keeping it once it has settled ({@code settled}); after that it is only played back, moving a little in the wind. */
    private static void still(Canvas c, Active a, boolean settled, Vec3 root, double high, Runnable build) {
        if (c.soft()) return;
        if (!settled) { build.run(); return; }
        Still s = STILL.computeIfAbsent(a, k -> new Still());
        double now = c.level.getGameTime() + (double) c.partial;
        if (c.solid()) {
            if (now - s.at > 60 || now < s.at || Math.abs(s.day - c.daylight) > .03F || s.detail != detail) {
                s.solid.clear(); s.lights.clear(); s.at = now; s.day = c.daylight; s.detail = detail;
                c.recording = s.solid; c.muted = true; lights = s.lights;
                try { build.run(); } finally { c.recording = null; c.muted = false; lights = null; }
            }
            float t = clock(c);
            double x = Math.sin(t * .04) + .3 * Math.sin(t * .11), z = .7 * Math.cos(t * .033);
            c.replay(s.solid, p -> {
                double h = (p[1] - root.y) / high;
                if (h <= 0) return;
                double k = .16 * h * h;
                p[0] += x * k; p[2] += z * k;
            });
        } else if (c.daylight < .7F) for (Light l : s.lights) c.glow(l.at(), l.r(), PINK, l.a());
    }
    private static void near(Canvas c, Vec3 at) { double far = at.distanceTo(c.camera()); detail = far < 34 ? 1 : far < 60 ? .7F : .45F; }

    // ---- Waking

    /** The ground wakes with them: grass runs out from their feet, and young canes come up round them and meet overhead, in blossom. */
    private static void awaken(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float r = a.scale(), front = r * easeOut(t / 34), gone = smooth(62, 80, t);
        meadow(c, o.add(0, .02, 0), .3F, r, 5, 4.6F, true, (d, i) -> smooth(d, d + 1.2F, front * 1.15F) * (1 - smooth(58 + d * 2, 68 + d * 2, t)));
        for (int i = 0; i < 9; i++) {
            double q = i * TWO_PI / 9 + .3;
            float up = smooth(10 + i * 1.4F, 46 + i, t);
            Vec3 root = flat(o, 2.5, q, 0);
            seedling(c, root, smooth(4 + i, 10 + i, t) * (1 - smooth(16 + i, 26 + i, t)), i, 1.8F);
            Path v = Path.through(root, flat(o, 2.75, q + .08, 1.1), flat(o, 2.3, q + .3, 2.4), flat(o, 1.1, q + .75, 3.4), flat(o, .25, q + 1.3, 3.75)).moved(gone > 0 ? sunk(o.y, gone) : null);
            stem().r(.1F).tip(.4F).fat(1.5F).bark(smooth(24, 44, t)).curl(1 - smooth(40, 50, t), .1F).leaves(.3F, .36F).seed(i + 2).dead(gone).shed(gone)
                    .blooms(smooth(44 + i, 54 + i, t) * (1 - gone), .22F, .35F, .55F, .72F, .88F).draw(c, v, v.length * up);
            if (t > 9 + i) soil(c, root, t - 10 - i, 8, i, 1);
        }
        puff(c, o.add(0, 3.2, 0), t - 50, petals().n(70).out(3.4F).up(1).life(30).r(.11F).seed(4).floor(o.y));
        if (c.glow()) c.glow(o.add(0, 2.4, 0), 3, PINK, .3F * fade(t - 44, 24, 5, 14));
    }

    // ---- Gone Wild

    private static void wild(Canvas c, Active a, float t) {
        Vec3 o = body(c, a);
        meadow(c, a.origin().add(0, .02, 0), .2F, 3.6F, 6, 6, true, (d, i) -> smooth(d * 1.2F, d * 1.2F + 4, t) * (1 - smooth(28, 40, t)));
        for (int i = 0; i < 8; i++) soil(c, flat(a.origin(), .9, i * TWO_PI / 8, 0), t, 6, i, 1.4F);
        puff(c, o.add(0, 1.6, 0), t - 1, petals().n(54).out(3).up(1.5F).life(38).r(.11F).seed(2).floor(a.origin().y));
        puff(c, o.add(0, 1.2, 0), t, petals().n(26).out(2.4F).up(1.2F).life(32).r(.12F).seed(7).floor(a.origin().y).col(LEAF_L));
        if (c.glow()) c.glow(o.add(0, 1.2, 0), 2.2F, PINK, .45F * (1 - unit(t / 9)));
    }

    /** They picked themselves: all that bark, and everything under it, let go at once. */
    private static void self(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float r = a.scale(), k = (a.seed() & 255) / 100F;
        int n = 18 + (int) (30 * k);
        if (c.solid()) for (int i = 0; i < n; i++) {
            double q = i * 2.4;
            Vec3 d = norm(new Vec3(Math.cos(q), .25 + .5 * hash(i, 2), Math.sin(q))), p = o.add(0, .4 + 1.2 * hash(i, 3), 0).add(d.scale(r * .85 * (1 - Math.exp(-t * .16))));
            boolean lies = p.y - .012 * t * t < o.y + .05;
            p = new Vec3(p.x, Math.max(o.y + .05, p.y - .012 * t * t), p.z);
            float s = 1 - smooth(30, 40, t);
            c.box(p, .17F * s, .035F, .11F * s, (float) q + (lies ? 0 : t * .3F), lies ? 0 : t * .25F, 0, own(c, i % 3 == 0 ? BARK_L : i % 3 == 1 ? BARK : BARK_D), 1);
        }
        thorns(c, o.add(0, .2, 0), t, r, 40 + (int) (30 * k), 1.6F, 3);
        puff(c, o.add(0, 1.3, 0), t, petals().n(40 + (int) (40 * k)).out(r * .95F).up(1.4F).life(40).r(.11F).seed(5).floor(o.y));
        meadow(c, o.add(0, .02, 0), .2F, r, 8, 2.4F, true, (d, i) -> smooth(d * .8F, d * .8F + 4, t) * (1 - smooth(26, 38, t)));
        if (c.glow()) c.glow(o.add(0, 1.1, 0), 1.6F + 1.6F * k, PINK, .55F * (1 - unit(t / 8)));
    }

    /** The wood lets them go. */
    private static void split(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float die = smooth(4, 26, t);
        if (t > 5) staves(c, o, 1 - .75F * die, .04F, 10, .62F, 2.5F, .25F, 1, die, 0, 3);
        puff(c, o.add(0, 2.6, 0), t, petals().n(60).out(3).up(.8F).life(30).r(.11F).seed(4).floor(o.y));
        thorns(c, o.add(0, .3, 0), t, 2.6F, 24, 1.6F, 2);
        for (int i = 0; i < 6; i++) OvergrowthShapes.chips(c, flat(o, .7, i, 1.2), flat(Vec3.ZERO, 1, i, .4), t, 5, i, 1.5F, BARK_L, BARK, LEAF);
    }

    // ---- The Wood Walks

    /** A tree pulls one root at a time out of the ground, and stands up on them. */
    private static void uproot(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float s = a.scale();
        for (int i = 0; i < 6; i++) { Vec3 at = flat(o, (.8 + .3 * hash(i, 2)) * s, i * TWO_PI / 6 + .4, 0); soil(c, at, t - i * 1.6F, 13, i + 2, 1.7F * s); }
        puff(c, o.add(0, 3.4 * s, 0), t, petals().n(24).out(2.2F * s).up(.8F).life(26).r(.11F).seed(3).floor(o.y));
        puff(c, o.add(0, 3.4 * s, 0), t, petals().n(16).out(2 * s).up(.6F).life(26).r(.12F).seed(6).floor(o.y).col(LEAF));
    }

    // ---- Four Seasons

    private static final double[][] SPOTS = {{.2, .1}, {.44, -.08}, {-.12, .42}, {-.2, -.38}, {.6, .46}, {.46, -.56}, {-.56, .02}, {.02, -.8}, {-.62, .6}};
    /** One thicket under each foe, and enough others that their crowns meet over the whole of it. */
    private static List<Vec3> thickets(Canvas c, Active a) {
        return THICKETS.computeIfAbsent(a, k -> {
            Vec3 o = a.origin();
            float r = a.scale();
            List<Vec3> out = new ArrayList<>();
            for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(o, o).inflate(r, 4, r)))
                if (e instanceof Enemy && e.isAlive() && GrowthGeometry.flat(e.position(), o) < r && out.size() < 6 && out.stream().noneMatch(v -> GrowthGeometry.flat(v, e.position()) < 1.4)) out.add(grounded(c, e.position()));
            for (double[] s : SPOTS) {
                Vec3 at = o.add(s[0] * r, 0, s[1] * r);
                if (out.size() < 9 && out.stream().noneMatch(v -> GrowthGeometry.flat(v, at) < 2)) out.add(grounded(c, at));
            }
            return out;
        });
    }
    private static void year(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float r = a.scale();
        // The plan: seed leaves all round the edge, before anything comes up.
        if (t < 34) for (int i = 0; i < 30; i++) {
            float q = i * TWO_PI / 30, k = smooth(i * .2F, 5 + i * .2F, t) * (1 - smooth(22, 33, t));
            if (k > .02F) seedling(c, grounded(c, flat(o, r, q, 0)), k, q, 2.3F);
        }
        if (t < SPRING_AT - 2) { if (c.solid()) for (int i = 0; i < 9; i++) seedling(c, grounded(c, o.add(SPOTS[i][0] * r, 0, SPOTS[i][1] * r)), smooth(4 + i * .5F, 11 + i * .5F, t), i, 2); return; }
        List<Vec3> spots = thickets(c, a);
        float su = smooth(SUMMER_AT - 4, SUMMER_AT + 8, t), au = smooth(AUTUMN_AT - 6, AUTUMN_AT + 2, t), fall = unit((t - AUTUMN_AT) / (WINTER_AT - AUTUMN_AT)), wi = smooth(WINTER_AT - 6, WINTER_AT, t), gone = smooth(YEAR - 2, YEAR + 24, t), e = t - WINTER_AT;
        float[] col = mix(LEAF, AMBER, au);
        double floor = o.y;
        near(c, o);
        try {
            for (int i = 0; i < spots.size(); i++) {
                Vec3 b = spots.get(i);
                for (int j = 0; j < 4; j++) {
                    double q = j * TWO_PI / 4 + i;
                    float h = 3.5F + .6F * hash(i, j), g = .5F * easeOut((t - SPRING_AT - j * .7F) / 7) + .5F * smooth(SPRING_AT + 7, SUMMER_AT + 6, t);
                    if (g <= 0 || gone >= 1) continue;
                    Path p = Path.through(flat(b, .75, q, 0), flat(b, 1.12, q, h * .4), flat(b, .68, q, h * .75), flat(b, .15, q + .6, h));
                    float drop = easeIn(e / 9);
                    // In winter they snap where they are thinnest, and the tops come down.
                    UnaryOperator<Vec3> snap = drop <= 0 ? null : v -> v.y - b.y > h * .42 ? new Vec3(v.x + (v.x - b.x) * .8 * drop, Math.max(b.y + .06, b.y + (v.y - b.y) * (1 - drop)), v.z + (v.z - b.z) * .8 * drop) : new Vec3(v.x, b.y + (v.y - b.y) * (1 - gone), v.z);
                    stem().r(.11F * (1 - .6F * gone)).tip(.4F).fat(1.4F).bark(smooth(SPRING_AT + 8, SUMMER_AT + 6, t)).curl(1 - smooth(.7F, 1, g)).leaves(t < AUTUMN_AT + 4 ? .5F : 0, .34F).green(col).seed(i * 4 + j).step(.28F).dead(.55F * wi + .4F * gone).draw(c, p.moved(snap), p.length * g);
                    if (t > SUMMER_AT - 10 && t < WINTER_AT) clump(c, p.at(p.length * Math.min(1, g)), 1.05F, smooth(SUMMER_AT - 10 + j, SUMMER_AT + 8 + j, t), i * 5 + j, 13, 1 - smooth(0, 1, fall), 0, 0, col, DEAD);
                }
                soil(c, b, t - SPRING_AT, 12, i, 1.4F);
                if (e > 0) OvergrowthShapes.chips(c, b.add(0, 1.6, 0), UP, e, 12, i, 2.2F, BARK_L, BARK, BARK_D);
            }
            // Autumn: hard leaves, straight down, point first.
            if (c.solid() && t > AUTUMN_AT - 1) for (int i = 0; i < (AuroraShapes.minimal() ? 90 : 190); i++) {
                float t0 = AUTUMN_AT + (WINTER_AT - AUTUMN_AT - 6) * hash(i, 3), f = (t - t0) / 5, go = 1 - smooth(YEAR, YEAR + 16, t);
                if (f < 0 || go <= 0) continue;
                Vec3 p = flat(o, r * .97 * Math.sqrt(hash(i, 2)), hash(i, 1) * TWO_PI, mixN(3.7F, .16F, Math.min(1, f * f)));
                leaf(c, up(p, .3), norm(new Vec3(.15 * Math.sin(i), -1, .15 * Math.cos(i))), .48F * go, .14F, .55F, own(c, i % 3 == 0 ? GOLD : AMBER));
            }
        } finally { detail = 1; }
        if (c.soft()) shade(c, o, r * 1.1F, .3F * su * (1 - wi));
        // And it is spring again: what the year leaves behind it is grass.
        if (t > WINTER_AT + 4) meadow(c, o.add(0, .02, 0), .2F, r, 6, 2.2F, true, (d, i) -> smooth(WINTER_AT + 4 + d * 2, WINTER_AT + 14 + d * 2, t) * (1 - smooth(YEAR + 14, YEAR + 26, t)));
    }

    // ---- The Supers

    /** One of a Flytrap's two leaves, hinged through {@code o}: {@code sd} which side, {@code g} how far out its edge has grown, {@code th} its angle (0 flat on the ground, half a turn of a right angle shut). */
    private static void trapLeaf(Canvas c, Vec3 o, Vec3 f, Vec3 s, int sd, float g, float th, double r, double l, float dead) {
        if (!c.solid() || g <= .02F) return;
        int nu = 14, nw = 6;
        double cs = Math.cos(th), sn = Math.sin(th), belly = .12 + .95 * sn, open = 1 - smooth(.15F, .9F, th);
        Vec3[][][] at = new Vec3[2][nu + 1][nw + 1];
        for (int k = 0; k < 2; k++) for (int i = 0; i <= nu; i++) for (int j = 0; j <= nw; j++) {
            double u = -.985 + 1.97 * i / nu, w = j / (double) nw, off = .07 * k, wide = r * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(u), 2.4))) * g, q = w * wide;
            double bl = belly * Math.sin(Math.PI * Math.min(1, w * .98)) * Math.pow(wide / r / Math.max(.01, g), .7) * g + off;
            at[k][i][j] = o.add(f.scale(sd * (q * cs + bl * sn))).add(s.scale(u * l * (.35 + .65 * g))).add(0, .24 + q * sn - (bl - off) * cs * (1 - open) - off * cs + .3 * w * w * open, 0);
        }
        float[] in = mix(PINK_D, DEAD, dead), rim = mix(PINK, DEAD, dead), out = mix(LEAF, DEAD, dead), edge = mix(LEAF_L, DEAD, dead);
        Vec3 inward = f.scale(-sd * sn).add(0, cs, 0);
        for (int i = 0; i < nu; i++) for (int j = 0; j < nw; j++) {
            float w = (j + .5F) / nw, rib = i % 2 == 0 ? 1.05F : .92F;
            float[] a = own(c, times(mix(in, rim, w), rib)), b = own(c, times(mix(out, edge, w * w), rib));
            face(c, at[0][i][j], at[0][i + 1][j], at[0][i + 1][j + 1], a, inward); face(c, at[0][i][j], at[0][i + 1][j + 1], at[0][i][j + 1], a, inward);
            Vec3 outward = inward.scale(-1);
            face(c, at[1][i][j], at[1][i + 1][j], at[1][i + 1][j + 1], b, outward); face(c, at[1][i][j], at[1][i + 1][j + 1], at[1][i][j + 1], b, outward);
        }
        float[] tooth = own(c, edge);
        for (int i = 0; i <= 15; i++) {
            double u = clamp(-.93 + 1.86 * i / 15 + (sd > 0 ? .06 : 0), -.98, .98), k = (u + .985) / 1.97 * nu;
            int i0 = Math.min(nu - 1, (int) k);
            Vec3 p = at[0][i0][nw].lerp(at[0][i0 + 1][nw], k - i0);
            double th2 = th < .5 ? 1.15 : th + .5 * smooth(1.2F, 1.5F, th);
            Vec3 d = norm(f.scale(sd * Math.cos(th2)).add(s.scale(.12 * u)).add(0, Math.sin(th2), 0));
            c.shard(p.subtract(d.scale(.05)), p.add(d.scale(1.1 * r / 3.7 * smooth(.6F, 1, g) * (1 - .35 * Math.abs(u)))), .08F * (float) (r / 3.7), 4, i, tooth, 1);
        }
    }
    private static void trap(Canvas c, Active a, float t) {
        Vec3 o = a.origin(), f = way(a).multiply(1, 0, 1).normalize(), s = f.cross(UP);
        double size = Math.max(1, a.scale()), r = 3.8 * size, l = 3.6 * size;
        float g = smooth(0, 6, t), gone = smooth(TRAP - 8, TRAP + 22, t), shut = easeIn((t - 6.5F) / (TRAP_SHUTS - 6.5F)), spit = smooth(TRAP_SPITS - 1, TRAP_SPITS + 4, t), chew = 0;
        for (int i = 1; i <= 3; i++) chew += fade(t - (TRAP_SHUTS + i * TRAP_CHEW) + 4, 9, 4, 5);
        float th = t < 6.5F ? 1.35F * (1 - smooth(0, 6, t)) : 1.585F * shut * (1 - .55F * spit) - .22F * chew;
        // It chews: the whole of it works from side to side.
        Vec3 at = o.add(s.scale(.14 * chew * Math.sin(t * 1.4))).add(0, -r * .5 * easeIn(gone), 0);
        for (int sd = -1; sd <= 1; sd += 2) trapLeaf(c, at.add(f.scale(sd * .05)), f, s, sd, g * (1 - .6F * gone), th, r * (1 - .05 * chew), l, smooth(0, .5F, gone));
        if (gone < 1) {
            Path hinge = Path.through(o.add(s.scale(-l)).add(0, .1, 0), o.add(s.scale(-l * .45)).add(0, .24, 0), o.add(s.scale(l * .45)).add(0, .24, 0), o.add(s.scale(l)).add(0, .1, 0)).moved(gone > 0 ? sunk(o.y, gone) : null);
            stem().r(.26F * (float) size).tip(.7F).fat(.5F).bark(.35F).seed(2).dead(gone).draw(c, hinge, hinge.length * g);
            for (int i = 0; i < 8; i++) {
                double q = i * TWO_PI / 8 + .2;
                Path root = Path.through(up(o, .25), flat(o, 1.6 * size, q, .3), flat(o, 3.4 * size, q + .25, .1), flat(o, 4.6 * size, q + .4, -.12)).moved(gone > 0 ? sunk(o.y, gone) : null);
                stem().r(.17F).tip(.25F).fat(.8F).bark(.8F).thorns(.5F, .2F).seed(i).dead(gone).draw(c, root, root.length * smooth(0, 9, t));
            }
        }
        for (int i = 0; i < 9; i++) soil(c, flat(o, 2.6 * size, i * TWO_PI / 9, 0), t, 8, i, 1.8F);
        for (int i = 0; i < 6; i++) soil(c, flat(o, 1.4, i, 0), t - TRAP_SHUTS, 8, i + 20, 1.8F);
        for (int i = 1; i <= 3; i++) { float e = t - TRAP_SHUTS - i * TRAP_CHEW; if (e >= 0 && e < 14) for (int j = 0; j < 4; j++) OvergrowthShapes.chips(c, o.add(s.scale((j - 1.5) * 1.3)).add(0, r * .9, 0), UP, e, 5, j + i * 4, 1.6F, LEAF_L, PINK, LEAF); }
        puff(c, o.add(0, 2.4, 0), t - TRAP_SPITS, petals().n(60).out(3.8F).up(1.7F).life(38).r(.12F).seed(3).floor(o.y));
        if (c.glow()) c.glow(o.add(0, 1.8, 0), 2.4F * (float) size, PINK, .22F * chew + .35F * fade(t - TRAP_SPITS + 1, 10, 1, 8));
        shade(c, o, (float) (4 * size), .34F * g * (1 - gone));
    }

    /** Older than anything near it. Its roots run out as far as it will reach. */
    private static void oak(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float up = easeOut(t / OAK_UP), gone = smooth(OAK, OAK + 24, t);
        near(c, o.add(0, 5, 0));
        UnaryOperator<Vec3> sink = gone > 0 ? sunk(o.y, smooth(.35F, 1, gone)) : null;
        try {
            still(c, a, t > OAK_UP + 16 && gone <= 0, o, 11, () -> {
                float leafy = smooth(OAK_UP * .5F, OAK_UP + 14, t);
                wood().size(10.5, 10.5 * Math.max(.05, up), .5 + .75 * up, 1.4 + 4.6 * leafy).seed(11).boughs(11, 17).bark(smooth(1, 12, t)).dead(gone).keep(1 - smooth(0, .6F, gone)).by(sink).rootless().draw(c, o);
                for (int i = 0; i < 9; i++) {
                    double q = i * TWO_PI / 9 + .2, far = OAK_REACH * (.8 + .2 * hash(i, 4));
                    Path r = Path.through(up(o, 1.7), flat(o, 1.3, q, .75), flat(o, 2.9, q + .12, .2), flat(o, far * .6, q + .22 * (i % 2 == 0 ? 1 : -1), .12), flat(o, far * .82, q + .3 * (i % 2 == 0 ? 1 : -1), .06), flat(o, far, q + .2, -.12)).moved(sink);
                    stem().r(.42F).tip(.14F).fat(2.4F).step(.35F).sides(6).seed(i).dead(gone).draw(c, r, r.length * smooth(2, OAK_UP + 4, t));
                    // Small things grow along the roots, out to where its shelter ends.
                    if (up > .9F) for (int j = 1; j < 5; j++) { Vec3 at = r.at(r.length * (.4F + .14F * j)); leaf(c, at, norm(new Vec3(Math.cos(j * 2 + i), .9, Math.sin(j * 2 + i))), .4F * leafy * (1 - gone), .13F, .8F, own(c, mix(LEAF, DEAD, gone))); }
                }
                // Three great low boughs, held over whoever stands in front.
                for (int i = 0; i < 5; i++) {
                    Vec3 f = way(a).multiply(1, 0, 1).normalize(), d = OvergrowthShapes.spin(f, UP, (i - 2) * .62);
                    float g = smooth(OAK_UP * .4F + i, OAK_UP + 8 + i, t);
                    Path b = Path.through(up(o, 5.2 + .3 * i), o.add(d.scale(2.6)).add(0, 6.3, 0), o.add(d.scale(5.2)).add(0, 5.4, 0), o.add(d.scale(7.2)).add(0, 3.9 + .3 * (i % 2), 0)).moved(sink);
                    stem().r(.34F).tip(.3F).fat(1.5F).sides(6).step(.35F).curl(1 - g).seed(i).dead(gone).draw(c, b, b.length * g);
                    clump(c, b.at(b.length * g), 1.25F, smooth(.6F, 1, g), i * 7 + 2, 17, 1 - gone, 0, gone, LEAF, DEAD);
                    clump(c, b.at(b.length * g * .8F).add(0, .3, 0), 1.05F, smooth(.6F, 1, g), i * 5 + 3, 14, 1 - gone, 0, gone, LEAF, DEAD);
                }
            });
        } finally { detail = 1; }
        for (int i = 0; i < 10; i++) soil(c, flat(o, 1.6 + 2.4 * hash(i, 3), i * TWO_PI / 10, 0), t - i * .5F, 10, i, 2.2F);
        if (gone > 0) puff(c, o.add(0, 8, 0), t - OAK, petals().n(60).out(6).up(.6F).life(24).r(.15F).seed(5).floor(o.y).col(DEAD));
        shade(c, o, 8.5F, .34F * up * (1 - gone));
    }
    /** A bough comes down off an oak: under a shot, or across whoever came too near. */
    private static void bough(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), d = to.subtract(from), flat = norm(d.multiply(1, 0, 1)), side = flat.cross(UP);
        boolean sweeps = a.seed() == 2;
        float out = smooth(-3, 2.5F, t) * (1 - smooth(10, 24, t));
        if (out <= .02F) return;
        Vec3 end = to.add(sweeps ? side.scale(2.2 * (1 - 2 * smooth(0, 7, t))).add(flat.scale(.6)) : flat.scale(.25)), rest = from.add(flat.scale(3.2)).add(0, .6, 0);
        end = rest.lerp(end, smooth(-3, 2, t) * (1 - smooth(9, 22, t)));
        Path b = Path.through(from, from.lerp(end, .35).add(0, 1.2, 0), from.lerp(end, .75).add(0, .8, 0), end);
        stem().r(.27F).tip(.35F).fat(1.2F).sides(6).step(.3F).seed(3).draw(c, b, b.length * out);
        clump(c, b.at(b.length * out), 1, 1, 5, 17, 1, 0, 0, LEAF, DEAD);
        clump(c, b.at(b.length * out * .8F), .8F, 1, 9, 13, 1, 0, 0, LEAF, DEAD);
        OvergrowthShapes.chips(c, to, sweeps ? side.scale(-1).add(0, .4, 0) : flat.add(0, .4, 0), t - 1, 12, 3, 2, LEAF_L, LEAF, BARK_L);
    }

    /** A tree for each friend, already in fruit, and a bough that hands them one. */
    private static void orchard(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        LivingEntity friend = c.level.getEntity(a.seed() - 1) instanceof LivingEntity f ? f : null;
        int seed = a.seed() % 13 + 4;
        float up = easeOut(t / 15), ripe = smooth(13, ORCHARD_UP - 3, t), gone = smooth(ORCHARD, ORCHARD + 24, t);
        UnaryOperator<Vec3> sink = gone > 0 ? sunk(o.y, smooth(.4F, 1, gone)) : null;
        near(c, o.add(0, 2, 0));
        try {
            still(c, a, t > ORCHARD_UP + 10 && gone <= 0, o, 4.6, () -> {
                wood().size(4.5, 4.5 * Math.max(.08, up), .16 + .24 * up, .5 + 1.7 * up).seed(seed).boughs(7, 14).bark(smooth(2, 10, t)).bloom(smooth(8, 14, t) * (1 - .55F * ripe) * (1 - smooth(0, .2F, gone))).dead(gone).keep(1 - smooth(0, .6F, gone)).by(sink).draw(c, o);
                if (ripe > 0) for (int i = 0; i < 14; i++) { double q = i * 2.4 + seed, r = 2 * Math.sqrt((i + .5) / 14); fruit(c, o.add(Math.cos(q) * r, 2.35 + 1.5 * hash(i, 3) * (1 - r * .3) - 1.9 * easeIn(gone), Math.sin(q) * r), .2F * ripe * (1 - gone), i); }
            });
        } finally { detail = 1; }
        soil(c, o, t, 14, seed, 1.5F);
        shade(c, o, 2.4F, .3F * up * (1 - gone));
        // One bough bends down to them, and it is in their hand.
        if (friend == null || t > ORCHARD_UP + 34) return;
        Vec3 h = friend.getPosition(c.partial).add(0, friend.getBbHeight() * .62, 0).add(norm(o.subtract(friend.position()).multiply(1, 0, 1)).scale(.45)), s = up(o, 2.5), rest = h.add(0, 2, 0);
        float bend = smooth(8, ORCHARD_UP, t) * (1 - smooth(ORCHARD_UP + 10, ORCHARD_UP + 30, t)), out = smooth(4, 14, t) * (1 - smooth(ORCHARD_UP + 20, ORCHARD_UP + 34, t));
        Vec3 e = rest.lerp(h, bend);
        Path b = Path.through(s, s.lerp(e, .45).add(0, .85, 0), s.lerp(e, .85).add(0, .4, 0), e);
        stem().r(.13F).tip(.35F).fat(.8F).leaves(.38F, .36F).seed(seed).step(.2F).curl(1 - out).draw(c, b, b.length * out);
        float ate = smooth(ORCHARD_UP + 1, ORCHARD_UP + 7, t);
        if (out > .9F || t < ORCHARD_UP) fruit(c, up(e, -.22), .2F * ripe * (1 - ate), 2);
        if (t > ORCHARD_UP) mend(c, h.add(0, .5, 0), friend.getPosition(c.partial).add(0, friend.getBbHeight() * .6, 0), t - ORCHARD_UP, 26, 9, seed);
        puff(c, h, t - ORCHARD_UP, petals().n(16).out(1.2F).up(.9F).life(26).seed(seed).floor(o.y));
    }
}
