package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.flat;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Overgrowth's moves (docs/overgrowth.md) on {@link OvergrowthShapes}: seeds in the air, vines on their way, what a plant
 * does when it is picked. What goes on growing is {@link OvergrowthPlants}'; Gone Wild, the signatures and the Supers are
 * {@link OvergrowthGreatArt}'s. Every tick and size here is {@link GrowthGeometry}'s or the piece's own, which the server
 * strikes by.
 */
final class OvergrowthArt {
    private OvergrowthArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case OG_CHIPS -> chips(c, a, t);
            case OG_PICK -> pick(c, a, t);
            case OG_THORN -> oneThorn(c, a, t);
            case OG_GREEN -> meadow(c, a.origin().add(0, .02, 0), 0, .55F + .6F * a.scale(), seed(a), 9, true, (d, i) -> easeOut((t - d * 3) / 6) * (1 - smooth(11, 16, t)));
            case OG_SHOOT -> shoot(c, a, t);
            case OG_MEND -> mend(c, a.origin(), a.bound(c) instanceof LivingEntity f ? f.getPosition(c.partial).add(0, f.getBbHeight() * .6, 0) : a.target(), t, 26, a.scale() > 1.2F ? 9 : 5, seed(a));
            case OG_SPROUT -> sprout(c, a, t);
            case OG_STRUCK -> struck(c, a, t);
            case OG_THROWN -> thrown(c, a, t);
            case OG_BURST -> burst(c, a.origin(), way(a), t, a.scale() * .42F, a.scale(), 14 + 8 * a.seed(), a.seed() >= 2 ? 26 : 9, a.seed() + 3, floor(c, a.origin()));
            case OG_FED -> fed(c, a, t);
            case OG_LASH -> lash(c, a, t);
            case OG_REACH -> reach(c, a, t);
            case OG_COIL -> coil(c, a, t);
            case OG_CREEP -> creep(c, a, t);
            case OG_GRAFT -> graft(c, a, t);
            case OG_KNOT -> knot(c, a, t);
            case OG_SPRING -> { float front = (float) GrowthGeometry.sprung((int) t) + .8F * (t % 1), wide = Math.min(11, front);
                meadow(c, a.origin().add(0, .02, 0), .3F, 11, 5, 2.4F, true, (d, i) -> d > wide ? 0 : smooth(d, d + 1.4F, front) * (1 - smooth(66 + d * 2, 82 + d * 2, t))); }
            case OG_LANDED -> landed(c, a, t);
            case OG_SNAG -> snag(c, a, t);
            case OG_VOLLEY -> volley(c, a, t);
            case OG_CROP -> crop(c, a, t);
            case OG_TIMBER -> timber(c, a, t);
            case OG_DANDELION -> puff(c, a.origin(), t, petals().n(12).out(.9F).up(.5F).life(16).r(.05F).seed(seed(a)).col(new float[]{.86F, .84F, .76F}));
            case OG_QUILLS -> thorns(c, body(c, a).add(0, .2, 0), t, a.scale(), 34, 1.4F, seed(a));
            case OG_MAST -> { Vec3 at = body(c, a); puff(c, at.add(0, .9, 0), t, petals().n(46).out(2.2F).up(1.5F).life(34).r(.1F).seed(seed(a)).floor(at.y)); meadow(c, at.add(0, .02, 0), .2F, 2.6F, 8, 5, true, (d, i) -> smooth(d * 3, d * 3 + 7, t) * (1 - smooth(24, 34, t))); }
            case OG_SLEEP -> asleep(c, a, t);
            case OG_TENDED -> { puff(c, a.origin(), t, petals().n(5).out(.5F).up(.8F).life(16).r(.07F).seed(seed(a)).col(LEAF_L)); puff(c, a.origin(), t, petals().n(3).out(.4F).up(.9F).life(16).r(.06F).seed(seed(a) + 9)); }
            case OG_CANE -> cane(c, a, t);
            case OG_HEAVE -> heave(c, a, t);
            default -> OvergrowthGreatArt.draw(c, a, t);
        }
    }

    // ---- Small sums

    static Vec3 way(Active a) { return norm(a.target().subtract(a.origin())); }
    static int seed(Active a) { return (a.seed() >> 8 & 0xFFF) + a.seed() % 7; }
    static Vec3 body(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : e.getPosition(c.partial); }
    static Vec3 middle(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.target() : e.getPosition(c.partial).add(0, e.getBbHeight() * .55, 0); }
    /** The ground under a place, for what falls. */
    static double floor(Canvas c, Vec3 at) {
        var hit = c.level.clip(new ClipContext(at.add(0, .2, 0), at.add(0, -9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? at.y - 9 : hit.getLocation().y;
    }
    static Vec3 grounded(Canvas c, Vec3 at) { return new Vec3(at.x, floor(c, at.add(0, 1.4, 0)), at.z); }

    /** Thorns let go all round something. */
    static void thorns(Canvas c, Vec3 o, float t, float reach, int n, float tall, int seed) {
        if (!c.solid() || t < 0 || t > 11) return;
        for (int i = 0; i < n; i++) {
            double q = i * 2.4 + seed;
            Vec3 d = norm(new Vec3(Math.cos(q), .05 + .3 * (hash(i, 7) - .4), Math.sin(q)));
            thorn(c, o.add(0, tall * hash(i, 8), 0).add(d.scale(.4 + reach * (1 - Math.exp(-t * .4)))), d, .4F * (1 - smooth(6, 11, t)), .042F);
        }
    }

    // ---- What is thrown, and what it does

    private static void thrown(Canvas c, Active a, float t) {
        int stage = a.seed() & 3, ticks = a.seed() >> 2;
        Vec3 to = a.bound(c) instanceof LivingEntity ? middle(c, a) : a.target();
        if (ticks <= 0) ticks = GrowthGeometry.flight(a.origin().distanceTo(a.target()));
        float k = t / ticks;
        if (k > 1) return;
        Vec3 at = GrowthGeometry.flown(a.origin(), to, k), was = GrowthGeometry.flown(a.origin(), to, Math.max(0, k - .1F)), d = norm(at.subtract(was));
        if (stage == 3) {
            // A hard nut: bark all over, and no hooks.
            float r = .15F * Math.min(2, a.scale());
            if (c.solid()) { Vec3 up = OvergrowthShapes.spin(new Vec3(0, 1, 0), norm(d.cross(UP)), -t * .9); c.shard(at.subtract(up.scale(r)), at.add(up.scale(r * 1.15)), r * .95F, 7, 0, own(c, BARK), 1); c.shard(at.add(up.scale(r * .5)), at.add(up.scale(r * 1.35)), r * .7F, 7, 0, own(c, BARK_D), 1); }
        } else burr(c, at, OvergrowthShapes.spin(d, norm(d.cross(new Vec3(.2, 1, .1))), t * .8), stage == 2 ? 3 : stage == 1 ? 1.8F : .4F, 1.05F * Math.max(.8F, Math.min(1.4F, a.scale())), seed(a) % 9, false, 0);
        if (!c.solid()) return;
        for (int i = 1; i < 6; i++) {
            float e = i * 1.5F, b = k - e / ticks;
            if (b <= 0) break;
            petal(c, GrowthGeometry.flown(a.origin(), to, b).add(.1 * Math.sin(i * 3), -.012 * e * e + .05, .1 * Math.cos(i * 3)), .055F * (1 - e / 10), t * .4F + i, stage == 2 && i % 2 == 0 ? PINK : LEAF_L);
        }
    }

    private static void chips(Canvas c, Active a, float t) {
        float s = a.scale();
        int seed = (int) (a.origin().x * 13 + a.origin().z * 7) & 63;
        if (a.seed() >= 1) { OvergrowthShapes.chips(c, a.origin(), way(a), t, 9, seed, s * 1.25F, BARK_L, BARK, BARK_D); OvergrowthShapes.chips(c, a.origin(), way(a), t, 4, seed + 5, s, LEAF); }
        else OvergrowthShapes.chips(c, a.origin(), way(a), t, 9, seed, s * 1.2F, LEAF_L, LEAF);
    }

    /** A plant coming up by the root: earth, and whatever it was in leaf or blossom with. */
    private static void pick(Canvas c, Active a, float t) {
        int stage = a.seed() & 3;
        var kind = GrowthGeometry.Kind.values()[Math.clamp(a.seed() >> 2, 0, GrowthGeometry.Kind.values().length - 1)];
        double floor = floor(c, a.origin());
        boolean low = a.origin().y - floor < 1.5;
        if (low) soil(c, new Vec3(a.origin().x, floor, a.origin().z), t, 12, seed(a), kind == GrowthGeometry.Kind.TREE ? 2 : 1.1F);
        puff(c, a.origin().add(0, .5, 0), t, petals().n(stage == 2 ? 16 : 8).out(1.1F).up(.9F).life(16).r(.09F).seed(seed(a)).floor(floor).col(stage == 2 ? null : LEAF));
        if (night(c) && stage == 2) c.glow(a.origin().add(0, .5, 0), .9F, PINK, .15F * (1 - unit(t / 6)));
    }

    private static void oneThorn(Canvas c, Active a, float t) {
        double far = a.origin().distanceTo(a.target()), k = t * GrowthGeometry.THORN / Math.max(.1, far);
        if (k <= 1) thorn(c, a.origin().lerp(a.target(), Math.max(0, k - .05)), way(a), .62F, .06F);
        else OvergrowthShapes.chips(c, a.target(), way(a).scale(-1), t - (float) (far / GrowthGeometry.THORN), 5, 4, .8F, LEAF_L, BARK_L);
    }

    /** Something came up: earth thrown, a pair of seed leaves, a few blades. */
    private static void sprout(Canvas c, Active a, float t) {
        Vec3 n = way(a);
        float s = a.scale();
        if (n.y > .6) soil(c, a.origin(), t, 11, seed(a), 1.1F * s); else OvergrowthShapes.chips(c, a.origin(), n, t, 9, seed(a), 1.2F * s, SOIL, LEAF, BARK);
        if (n.y > .6) meadow(c, a.origin().add(0, .02, 0), .1F, .7F * s, seed(a), 14, false, (d, i) -> easeOut(t / 5) * (1 - smooth(11, 18, t)));
        puff(c, a.origin().add(n.scale(.2)), t, petals().n(7).out(.8F * s).up(.8F).life(18).r(.075F).seed(seed(a)).col(LEAF_L));
    }

    /** A blow from any of it: a cross of thorns on the struck side, and torn leaves. */
    private static void struck(Canvas c, Active a, float t) {
        Vec3 d = way(a), at = a.origin();
        float s = a.scale();
        OvergrowthShapes.chips(c, at, d, t, 8, seed(a), 1.3F * s, LEAF_L, LEAF, BARK_L);
        if (c.solid() && t < 6) for (int i = 0; i < 5; i++) {
            Vec3 o = OvergrowthShapes.round(d, i * TWO_PI / 5 + seed(a)), w = norm(o.add(d.scale(-.35)));
            thorn(c, at.add(o.scale(.12 + .42 * s * easeOut(t / 5))), w, .36F * s * (1 - smooth(3, 6, t)), .042F * s);
        }
    }

    /** Bark runs into it, and it is an age older. */
    private static void fed(Canvas c, Active a, float t) {
        if (a.bound(c) != null) return;
        Vec3 at = a.origin().add(0, .3, 0);
        float s = a.scale();
        if (c.solid()) for (int i = 0; i < 12; i++) {
            float e = (t - i * .35F) / 7;
            if (e <= 0 || e >= 1) continue;
            double q = i * 2.4 + e * 5, r = .95 * s * (1 - e);
            c.box(at.add(Math.cos(q) * r, .5 * s * (1 - e) * hash(i, 3), Math.sin(q) * r), .05F, .035F, .04F, (float) q, i, 0, own(c, i % 2 == 0 ? BARK_L : BARK), 1);
        }
        if (t > 5) puff(c, at, t - 5, petals().n(a.seed() >= 2 ? 12 : 8).out(.8F * s).up(.8F).life(13).r(.08F).seed(3).col(a.seed() >= 2 ? null : LEAF_L));
        if (night(c)) c.glow(at, .7F * s, PINK, .12F * fade(t - 5, 8, 1, 6));
    }

    // ---- Vines

    /** A vine snapping straight, or flung across somebody: root to target and past it. */
    private static void lash(Canvas c, Active a, float t) {
        Vec3 root = a.origin(), to = a.seed() == 1 ? a.target() : middle(c, a), d = to.subtract(root), side = norm(d.cross(UP));
        float k = smooth(0, 3.5F, t), gone = smooth(6, 14, t);
        double len = d.length() * 1.18, bow = 1.3 * (1 - k) + .5 * Math.sin(t * 1.3) * Math.exp(-t * .35);
        Path v = Path.through(root, root.add(d.scale(.3)).add(side.scale(bow * .7)).add(0, .5 * (1 - k), 0), root.add(d.scale(.68)).add(side.scale(bow)).add(0, .7 * (1 - k), 0), root.add(norm(d).scale(len)))
                .moved(gone > 0 ? sunk(floor(c, root), gone) : null);
        stem().r(.09F).tip(.35F).fat(.8F).bark(.85F).leaves(.45F, .3F).thorns(.4F, .13F).seed(3).dead(gone).shed(gone).draw(c, v, v.length * smooth(-1, 2.5F, t));
        if (t > 2.5F) { OvergrowthShapes.chips(c, to, norm(d), t - 2.5F, 9, 5, 1.2F, LEAF_L, LEAF, BARK_L); puff(c, to, t - 2.5F, petals().n(a.scale() > 1.5F ? 14 : 6).out(1.3F).life(12).seed(7)); }
    }
    /** On its way to somebody; what holds them after that is a plant. */
    private static void reach(Canvas c, Active a, float t) {
        int ticks = Math.max(1, a.seed() & 255);
        if (t > ticks + 1.2F) return;
        Vec3 to = middle(c, a), root = a.origin();
        float k = unit(t / ticks);
        // It feels its way: a wave that dies as it arrives.
        Vec3 side = norm(to.subtract(root).cross(UP)).scale(.5 * (1 - k) * Math.sin(t * .8));
        Path v = Path.through(root, root.lerp(to, .33).add(side).add(0, .35, 0), root.lerp(to, .7).subtract(side).add(0, .3, 0), to);
        stem().r(.085F).tip(.5F).fat(1.4F).bark(.2F).curl(1 - smooth(.8F, 1, k), .09F).leaves(.5F, .28F).seed(3).draw(c, v, v.length * k);
        soil(c, root, t, 10, 4, 1);
    }
    /** The first thing that ever grew for them: up between two fingers of a raised hand, round one of them, and open. */
    private static void shoot(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        Vec3 h = AuroraShapes.hand(c, body, true), look = Vec3.directionFromRotation(0, body.getViewYRot(c.partial)), side = AuroraShapes.across(look)[0].multiply(1, 0, 1);
        side = side.lengthSqr() < 1e-4 ? new Vec3(-look.z, 0, look.x) : norm(side);
        float up = easeOut(t / 15), round = smooth(11, 24, t), gone = smooth(a.piece().ticks - 14, a.piece().ticks, t), s = 1 - gone;
        if (s <= .02F) return;
        Vec3[] at = new Vec3[15];
        // Out of the gap, straight up; then over, and once and a half round the finger beside it.
        at[0] = h.add(0, -.05, 0); at[1] = h.add(side.scale(.01)).add(0, .06, 0); at[2] = h.add(side.scale(.03)).add(look.scale(.02)).add(0, .16, 0);
        for (int i = 3; i < at.length; i++) {
            double k = (i - 3) / (double) (at.length - 4), g = k * 9.6;
            Vec3 free = h.add(side.scale(.03 + .16 * k)).add(look.scale(.02 + .09 * k)).add(0, .16 + .2 * k + .03 * sin(t * .3F + i), 0);
            Vec3 wound = h.add(side.scale(.085 + .05 * Math.cos(g + 2.6))).add(look.scale(.03 + .05 * Math.sin(g + 2.6))).add(0, .17 - .13 * k, 0);
            at[i] = free.lerp(wound, smooth((float) k * .5F, .5F + (float) k * .5F, round));
        }
        Path p = Path.through(at);
        stem().r(.017F * s).tip(.25F).fat(.4F).curl(.7F * (1 - round), .035F).leaves(.09F, .1F * s).seed(3).step(.03F).sides(5).draw(c, p, p.length * up * s);
        // One bud at the end of it, that opens as everything else is about to.
        float open = smooth(20, 29, t) * s;
        if (open > 0 && up > .95F) flower(c, p.at(p.length), norm(p.way(p.length).add(0, .8, 0)), .085F * s, open, 2);
        if (night(c)) c.glow(h.add(0, .1, 0), .3F, PINK, .12F * open);
    }

    /** From the palm to a ledge, winding up as it hauls them there. */
    private static void coil(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        int ticks = Math.max(1, a.seed() & 255);
        var held = ClientReserves.get(a.entity(), "overgrowth");
        if (t > ticks + 3 && (held == null || !held.flag(OvergrowthService.COILING))) return;
        Vec3 h = AuroraShapes.hand(c, body, true), to = a.target();
        float k = unit(t / ticks);
        leash(c, to, h, 1 - .999F * (1 - k), 0, 1.4F, 0, 0, .25F * (1 - k), body, k);
        if (k >= 1) for (int i = 0; i < 4; i++) {
            Vec3 d = OvergrowthShapes.round(norm(h.subtract(to)), i * 1.6);
            Path f = Path.through(to, to.add(d.scale(.22)), to.add(d.scale(.5)).add(0, -.06, 0));
            stem().r(.05F).tip(.3F).fat(.2F).step(.14F).sides(4).draw(c, f, f.length * smooth(ticks, ticks + 3, t));
        }
    }
    private static void leash(Canvas c, Vec3 ledge, Vec3 hand, float out, float coil, float age, float bloom, float dead, float sag, LivingEntity body, float k) {
        Vec3 tip = hand.lerp(ledge, k);
        double far = hand.distanceTo(tip);
        Path v = OvergrowthShapes.coil(hand, tip, .35F * (1 - unit((float) far / 14)), sag);
        stem().r(.07F).tip(.8F).fat(.6F).bark(.35F).curl(1 - smooth(.9F, 1, k), .08F).leaves(.6F, .24F).seed(5).step(.2F).draw(c, v, v.length);
    }
    /** Along the ground, over whatever is there, until it finds a foot. */
    private static void creep(Canvas c, Active a, float t) {
        int ticks = Math.max(4, a.seed() & 255);
        Vec3 from = a.origin(), d = a.target().subtract(from), side = norm(d.cross(UP));
        int n = Math.clamp((int) (d.length() / 1.1), 4, 16);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { double k = i / (double) n; pts[i] = grounded(c, from.add(d.scale(k)).add(side.scale(.35 * Math.sin(k * d.length() * .9)))).add(0, .06, 0); }
        float gone = smooth(ticks + 5, 30, t);
        Path v = Path.through(pts);
        if (gone > 0) v = v.moved(sunk(from.y - .1, gone));
        stem().r(.085F).tip(.5F).fat(1.6F).bark(.4F).curl(1 - smooth(ticks, ticks + 2, t), .09F).leaves(.32F, .32F).seed(4).dead(gone).shed(gone).draw(c, v, v.length * unit(t / ticks));
        if (t < ticks) soil(c, v.at(v.length * unit(t / ticks)), t % 5, 4, (int) (t / 5), .6F);
    }
    /** Two plants reach for each other, meet and are tied. */
    private static void graft(Canvas c, Active a, float t) {
        Vec3 p = a.origin(), q = a.target(), m = p.lerp(q, .5).add(0, .5, 0);
        float k = smooth(0, 12, t), gone = smooth(19, 26, t);
        for (int e = 0; e < 2; e++) {
            Vec3 from = e == 0 ? p : q;
            Path v = Path.through(from, from.lerp(m, .5).add(0, .35, 0), m.add(from.subtract(m).normalize().scale(-.18)));
            stem().r(.075F).tip(.6F).fat(.8F).bark(.5F).curl(1 - k).leaves(.42F, .28F).seed(e + 2).dead(gone).shed(gone).draw(c, v, v.length * k * (1 - .8F * gone));
        }
        if (t > 10) { ball(c, m, .24F, smooth(10, 16, t) * (1 - gone), 3); flower(c, m.add(0, .24, 0), UP, .3F, smooth(13, 19, t) * (1 - gone), 1); puff(c, m, t - 13, petals().n(10).life(13).out(.9F)); }
    }
    private static void ball(Canvas c, Vec3 at, float r, float k, int turns) {
        if (k <= .02F) return;
        for (int i = 0; i < turns; i++) {
            Vec3[] b = AuroraShapes.across(norm(new Vec3(hash(i, 1) - .5, hash(i, 2) - .5, hash(i, 3) - .5))), pts = new Vec3[17];
            for (int j = 0; j < 17; j++) { double q = j / 16.0 * TWO_PI; pts[j] = at.add(b[0].scale(Math.cos(q) * r)).add(b[1].scale(Math.sin(q) * r)); }
            Path v = Path.raw(pts);
            stem().r(r * .22F).tip(.9F).fat(.1F).step(r * .5F).sides(5).draw(c, v, v.length * k);
        }
    }
    /** Every leash in one knot: whoever is on them is in it. */
    private static void knot(Canvas c, Active a, float t) {
        float n = a.scale(), k = smooth(0, 6, t), gone = smooth(20, 30, t);
        Vec3 at = a.origin();
        ball(c, at, .38F + .06F * n, k * (1 - gone), 5);
        for (int i = 0; i < 6; i++) { Vec3 d = norm(new Vec3(Math.cos(i * 1.05), .45, Math.sin(i * 1.05))); flower(c, at.add(d.scale(.42 + .06 * n)), d, .22F, smooth(5 + i, 10 + i, t) * (1 - gone), i); }
        puff(c, at, t - 6, petals().n(18).out(1.8F).life(22).seed(4));
        thorns(c, at.add(0, -.5, 0), t - 5, 1.6F, 16, .9F, 2);
    }

    // ---- Coming down

    private static void landed(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        for (int i = 0; i < 10; i++) soil(c, flat(o, .5 + 1.6 * easeOut(t / 7) * (.7 + .3 * hash(i, 2)), i * TWO_PI / 10, 0), t, 4, i * 7, 1.3F);
        meadow(c, o.add(0, .02, 0), .3F, a.scale() * .7F, 9, 5, true, (d, i) -> smooth(d * 1.6F, d * 1.6F + 4, t) * (1 - smooth(9, 16, t)));
    }

    /** What walked into a hedge: canes close on it and let it hang there. */
    private static void snag(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive()) return;
        float out = smooth(0, 4, t) * (1 - smooth(24, 30, t)), w = Math.max(.28F, foe.getBbWidth() * .5F + .07F);
        Vec3 at = foe.getPosition(c.partial), root = a.origin();
        float h = foe.getBbHeight(), turn = (float) Math.atan2(root.z - at.z, root.x - at.x);
        for (int i = 0; i < 2; i++) {
            float y = h * (.32F + .3F * i);
            Path v = Path.through(root.add(0, i * .4 - .2, 0), at.add(Math.cos(turn) * w * 1.25, y, Math.sin(turn) * w * 1.25), at.add(Math.cos(turn + 1.2 - 2.4 * i) * w, y + .06, Math.sin(turn + 1.2 - 2.4 * i) * w), at.add(Math.cos(turn + 2.7 - 5.4 * i) * w, y + .12, Math.sin(turn + 2.7 - 5.4 * i) * w),
                    at.add(Math.cos(turn + 4 - 8 * i) * w, y + .18, Math.sin(turn + 4 - 8 * i) * w));
            stem().r(.055F).tip(.5F).fat(.5F).bark(.8F).curl(1 - out).thorns(.26F, .12F).leaves(.5F, .24F).seed(i + 3).step(.15F).draw(c, v, v.length * out);
        }
        OvergrowthShapes.chips(c, middle(c, a), norm(at.subtract(root).multiply(1, 0, 1)), t, 7, 3, 1, LEAF_L, BARK_L);
    }

    /** One stretch of a hedge let go: every thorn on it, along one lane. */
    private static void volley(Canvas c, Active a, float t) {
        boolean ripe = a.scale() >= 10;
        float tall = Math.max(.4F, (ripe ? a.scale() - 20 : a.scale()) * 2);
        Vec3 from = a.origin(), to = a.target(), d = way(a), side = norm(d.cross(UP));
        double far = from.distanceTo(to);
        if (c.solid()) for (int i = 0; i < (ripe ? 13 : 7); i++) {
            double k = GrowthGeometry.THORN * (t - 1.6 * hash(i, 4));
            if (k < 0 || k > far) continue;
            Vec3 dir = norm(d.add(side.scale((hash(i, 2) - .5) * .13)).add(0, (hash(i, 3) - .5) * .08, 0));
            thorn(c, from.add(0, (hash(i, 1) - .5) * tall * .9, 0).add(side.scale((hash(i, 5) - .5) * 1.1)).add(dir.scale(k)), dir, (ripe ? .62F : .4F) * (1 - .5F * (float) (k / far)), ripe ? .06F : .045F);
        }
        if (ripe) puff(c, from, t, petals().n(10).out(1.4F).up(.9F).life(30).seed(a.seed() + (int) (from.x * 5)).floor(from.y - tall * .6));
        else puff(c, from, t, petals().n(5).out(1).life(20).seed(3).col(LEAF_L));
    }

    // ---- Trees coming down

    /** All it was carrying, straight down: fruit if it was ripe, boughs and hard green nuts if it wasn't. */
    private static void crop(Canvas c, Active a, float t) {
        int stage = a.seed() & 3;
        double high = (a.seed() >> 4) / 8.0;
        Vec3 top = a.origin();
        double floor = a.target().y;
        float wide = a.scale();
        int n = Math.clamp((int) (wide * wide * (stage == 2 ? 2.3 : 1.7)), 10, 60);
        if (AuroraShapes.minimal()) n /= 2;
        if (c.solid()) for (int i = 0; i < n; i++) {
            float r = wide * sqrt((i + .5F) / n), q = i * 2.4F, at = 1.6F * hash(i, 5), k = (t - at) / (GrowthGeometry.CROP_FALLS - at);
            Vec3 s = top.add(Math.cos(q) * r, -.12 * high * hash(i, 4) - .5, Math.sin(q) * r);
            double y = mixN((float) s.y, (float) floor + .14F, unit(k) * unit(k)), x = s.x, z = s.z;
            float gone = 1 - smooth(34, 44, t);
            if (k > 1) {
                float e = t - GrowthGeometry.CROP_FALLS, w = hash(i, 9) * TWO_PI;
                double o = .9 * (1 - Math.exp(-e * .2));
                x += Math.cos(w) * o; z += Math.sin(w) * o; y += .5 * Math.max(0, Math.sin(unit(e / 7) * Math.PI));
            }
            Vec3 p = new Vec3(x, y, z);
            if (stage == 2) fruit(c, p, .19F * gone, i);
            else if (i % 3 == 0) { Vec3 d = new Vec3(Math.cos(i), .25 * Math.cos(t * .5 + i) * (k > 1 ? 0 : 1), Math.sin(i)); c.box(p, .5F * gone, .06F * gone, .06F * gone, i, 0, 0, own(c, BARK), 1); for (int j = 0; j < 4; j++) leaf(c, p.add(d.scale(.2 * j - .3)), norm(d.add(0, .5, 0).add(new Vec3(j % 2 - .5, 0, .5 - j % 2))), .34F * gone, .11F, .8F, own(c, LEAF)); }
            else { c.shard(up(p, -.1), up(p, .13), .1F * gone, 6, i, own(c, LEAF_L), 1); }
        }
        if (stage == 2) puff(c, top, t, petals().n(44).out(wide * 1.2F).up(.6F).life(44).r(.11F).seed(3).floor(floor)); else puff(c, top, t, petals().n(22).out(wide).up(.5F).life(38).r(.12F).seed(3).floor(floor).col(LEAF));
        if (t > GrowthGeometry.CROP_FALLS) for (int i = 0; i < 7; i++) soil(c, new Vec3(top.x + Math.cos(i * .9) * wide * .6, floor, top.z + Math.sin(i * .9) * wide * .6), t - GrowthGeometry.CROP_FALLS, 6, i * 3, 1.4F);
    }

    /** One last stretch of growing, and down it comes: slowly, and then all at once. */
    private static void timber(Canvas c, Active a, float t) {
        int falls = Math.max(6, a.seed() & 255);
        Vec3 root = a.origin(), d = a.target().subtract(root).multiply(1, 0, 1), dir = norm(d);
        double len = d.length();
        // Where it will lie, from the moment it leans.
        for (int i = 1; i <= 8; i++) if (t < falls + 4) seedling(c, grounded(c, root.add(dir.scale(len * i / 8.0))), smooth(i * .3F, 3 + i * .3F, t) * (1 - smooth(falls, falls + 4, t)), i, 2);
        float k = t < falls ? (float) Math.pow(t / falls, 2.7) : 1, bump = t > falls ? .05F * Math.abs(sin((t - falls) * .7F)) * (float) Math.exp(-(t - falls) * .25F) : 0, gone = smooth(falls + 18, 56, t);
        double pitch = Math.atan2(grounded(c, a.target()).y - root.y, len), angle = (Math.PI / 2 - .07 - pitch) * k - bump, high = mixN((float) (len * .52), (float) (len - 1.2), easeOut(t / (falls * .7F)));
        float thick = a.scale(), dead = smooth(falls + 8, falls + 26, t);
        // The same tree that stood there: its own boughs, its own crown.
        wood().size(high, high, thick, Math.max(1.2, (a.seed() >> 20 & 255) / 10.0)).seed((a.seed() >> 8 & 0xFFF) % 971).bloom(1 - smooth(falls, falls + 5, t)).keep(1 - .5F * smooth(falls, falls + 5, t) - .5F * smooth(falls + 8, falls + 24, t)).dead(dead)
                .by(gone > 0 ? v -> { Vec3 q = tipped(root.add(0, .2, 0), dir, angle).apply(v); return new Vec3(q.x, q.y - .9 * gone, q.z); } : tipped(root.add(0, .2, 0), dir, angle)).draw(c, root);
        soil(c, root, t - 1, 16, 9, 1.8F);
        if (t < falls) return;
        float e = t - falls;
        for (int i = 0; i < 9; i++) { Vec3 at = grounded(c, root.add(dir.scale(len * (i + .7) / 9)).add(norm(dir.cross(UP)).scale(i % 2 == 0 ? .6 : -.6))); soil(c, at, e, 8, i, 1.7F); }
        Vec3 crown = root.add(dir.scale(len * .7)).add(0, 1, 0);
        puff(c, crown, e, petals().n(46).out(3.6F).up(1.5F).life(40).r(.11F).seed(8).floor(root.y));
        puff(c, crown, e, petals().n(30).out(3.2F).up(1.3F).life(36).r(.12F).seed(3).floor(root.y).col(LEAF));
    }

    // ---- Willow style

    /** A green cane out of the sleeve, bent by how fast it is going. */
    private static void whipped(Canvas c, Vec3 h, Vec3 d, Vec3 side, double len, double bow, float k) {
        if (k <= .02F) return;
        Path v = Path.through(h, h.add(d.scale(len * .33)).add(side.scale(bow * .55)), h.add(d.scale(len * .68)).add(side.scale(bow * .85)), h.add(d.scale(len)));
        stem().r(.08F).tip(.22F).fat(.5F).bark(.25F).leaves(.3F, .3F).unfold(.4F).thorns(.36F, .14F).step(.14F).seed(3).draw(c, v, v.length * k);
    }
    private static void cane(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        boolean back = (a.seed() & 1) != 0, loaded = (a.seed() & 2) != 0, low = (a.seed() & 4) != 0;
        float k = smooth(-1.5F, 1, t) * (1 - smooth(7, 11, t));
        Vec3 h = AuroraShapes.hand(c, body, true);
        if (low) {
            // Right round, a hand's breadth off the grass.
            Vec3 feet = body.getPosition(c.partial), d0 = way(a).multiply(1, 0, 1).normalize();
            double q = Math.atan2(d0.z, d0.x) - 2.4 + 6.6 * easeOut(t / 8);
            Vec3 d = new Vec3(Math.cos(q), -.12, Math.sin(q)), side = new Vec3(Math.sin(q), 0, -Math.cos(q)), from = ConjureArt.self(body) ? feet.add(0, .5, 0).add(d.scale(.4)) : h;
            whipped(c, from, norm(d), side, a.scale() - .3, .8 * (1 - smooth(5, 9, t)), k);
            if (t < 9) for (int i = 0; i < 3; i++) OvergrowthShapes.chips(c, flat(feet, 2.6, q - .5 - i * .7, .1), side.scale(-1).add(0, .6, 0), Math.max(0, t - i), 4, i + 2, .9F, LEAF_L, LEAF);
            return;
        }
        Vec3 to = a.target().subtract(h), aim = norm(to.multiply(1, 0, 1)), right = new Vec3(-aim.z, 0, aim.x).scale(back ? -1 : 1);
        double len = Math.max(2.4, Math.min(4, to.length() + .5)) * (loaded ? 1.15 : 1);
        if (loaded) {
            // Bent right back over the shoulder, and let go.
            float s = smooth(-2, 3.2F, t);
            double up = mixN(1.9F, (float) (to.y / Math.max(1, to.length())) - .05F, s);
            Vec3 d = norm(aim.scale(mixN(-.5F, 1, s)).add(0, up, 0));
            whipped(c, h, d, UP, len, mixN(-.9F, .9F, s) * (1 - smooth(3, 8, t)), k);
        } else {
            float s = smooth(-1.5F, 5, t);
            double q = mixN(-1.45F, 1.3F, s);
            Vec3 d = norm(aim.scale(Math.cos(q)).add(right.scale(Math.sin(q))).add(0, to.y / Math.max(1, to.length()) * Math.cos(q), 0));
            whipped(c, h, d, right.scale(Math.cos(q)).add(aim.scale(-Math.sin(q))), len, -.8 * Math.sin(Math.PI * s), k);
        }
        if (t > 1.5F) { OvergrowthShapes.chips(c, a.target(), right.add(0, .4, 0), t - 1.5F, loaded ? 14 : 7, 5 + a.seed(), loaded ? 1.6F : 1, LEAF_L, LEAF); }
    }
    /** Roots heave out of the ground together, and go back into it. */
    private static void heave(Canvas c, Active a, float t) {
        Vec3 o = a.origin(), d = way(a).multiply(1, 0, 1).normalize(), side = d.cross(UP);
        float g = smooth(0, 5, t), dn = smooth(12, 24, t);
        for (int i = 0; i < 3 && dn < 1; i++) {
            double z = (i - 1) * .4, tall = i == 1 ? 1 : .72;
            Vec3 b = o.subtract(d.scale(1));
            Path r = Path.through(b.add(side.scale(z * .4)).add(0, -.4, 0), b.add(d.scale(.4)).add(side.scale(z)).add(0, .4 * tall, 0), b.add(d.scale(.8 + .1 * i)).add(side.scale(z * 1.2)).add(0, 1.3 * tall, 0),
                    b.add(d.scale(1.35)).add(side.scale(z * .8)).add(0, 2 * tall, 0), b.add(d.scale(1.8)).add(side.scale(z * .3)).add(0, 1.9 * tall, 0)).moved(v -> v.add(0, -2.4 * easeIn(dn), 0));
            stem().r(i == 1 ? .17F : .12F).tip(.3F).fat(.8F).curl(.6F, .08F).seed(i).step(.18F).thorns(.4F, .16F).draw(c, r, r.length * g);
        }
        soil(c, o.subtract(d.scale(.8)), t, 16, 4, 1.6F); soil(c, o, t - 1, 10, 7, 1.4F);
    }

    /** Poppies: they nod, and petals go round their heads for as long as they do. */
    private static void asleep(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive()) return;
        float last = Math.min(90, Math.max(10, a.seed() & 255)), k = smooth(0, 8, t) * (1 - smooth(last - 8, last, t));
        if (k <= 0) return;
        Vec3 at = foe.getPosition(c.partial).add(0, foe.getBbHeight() + .18, 0);
        float clock = clock(c);
        for (int i = 0; i < 3; i++) { double q = clock * .045 + i * TWO_PI / 3; Vec3 p = at.add(Math.cos(q) * .42, .07 * Math.sin(clock * .08 + i * 2), Math.sin(q) * .42); flower(c, p, new Vec3(Math.cos(q) * .4, 1, Math.sin(q) * .4), .15F, k * (.55F + .3F * sin(clock * .06F + i)), i); }
        if (c.solid()) for (int i = 0; i < 6; i++) { float s = (clock * .016F + i / 6F) % 1; double q = i * 2.4 + s * 3; petal(c, at.add(Math.cos(q) * .45, .1 - s * foe.getBbHeight() * .7, Math.sin(q) * .45), .06F * k * sin(s * PI), clock * .1F + i, i % 2 == 0 ? PINK : PINK_L); }
    }
}
