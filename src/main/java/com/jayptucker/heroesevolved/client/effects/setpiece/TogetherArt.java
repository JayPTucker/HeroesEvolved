package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.RedshiftRunPose;
import com.jayptucker.heroesevolved.client.RedshiftRunPose.Stride;
import com.jayptucker.heroesevolved.client.ClientPlants;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.ClientRoads.Mark;
import com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.Path;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Ink;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Lay;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Riser;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.heavyweight.WaitForIt;
import com.jayptucker.heroesevolved.overgrowth.ComeUpRoses;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Grown;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.shade.HoldThatPose;
import com.jayptucker.heroesevolved.shade.LookUp;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What 2.0's five newest powers do to each other (docs/new-power-reactions.md), all of it in one place because each belongs
 * to two of them. Nothing here has a look of its own: every shape is one of the two powers', in that power's colours, and
 * what is new is only what they do. The rules are in the powers' own packages ({@code newpower/Together} lists them).
 */
final class TogetherArt {
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    private TogetherArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case TG_WEIGHTS -> weights(c, a, t);
            case TG_POSE -> pose(c, a, t);
            case TG_KNEW -> knew(c, a, t);
            case TG_LOOK -> { if (a.seed() > 0) slides(c, a, t); else taken(c, a, t); }
            case TG_ROOTS -> roots(c, a, t);
            case TG_PULLED -> pulled(c, a, t);
            case TG_ROSE -> rose(c, a, t);
            case TG_SIFT -> sift(c, a, t);
            case TG_TREAD -> tread(c, a, t);
            case TG_BURST -> burst(c, a, t);
            default -> {}
        }
    }

    private static float bump(float t, float a, float b, float d, float e) { return smooth(a, b, t) * (1 - smooth(d, e, t)); }
    private static Vec3 level(Vec3 v) { v = v.multiply(1, 0, 1); return v.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : v.normalize(); }
    private static Vec3 facing(LivingEntity e, float p) { return Vec3.directionFromRotation(0, rotLerp(p, e.yBodyRotO, e.yBodyRot)); }
    private static Vec3 turn(double a) { return new Vec3(Math.cos(a), 0, Math.sin(a)); }
    private static int seed(Active a) { return HeavyweightShapes.salt(a); }

    // ---- Wait for It: Redshift and Heavyweight

    /** Their weight catching up: a slab comes home every {@link WaitForIt#EVERY} ticks, and the ground goes down a step for each. */
    private static void weights(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        int n = Math.max(1, a.seed()), first = RedshiftGeometry.SOFT, every = WaitForIt.EVERY;
        float last = first + (n - 1) * every, r = a.scale(), fills = smooth(last + 34, last + 56, t);
        // Where it is all going to come down, chalked before any of it does.
        HeavyweightShapes.ring(c, at, r, smooth(0, 9, t), .1, .85F * (1 - smooth(last - 2, last + 4, t)), .4F, seed(a));
        HeavyweightShapes.dent(c, a, at, r * .92, t - first, n, every, fills, false, false);
        LivingEntity who = near(c, at, 1.6);
        double head = who == null ? 1.9 : who.getBbHeight() + .1;
        for (Entity e : who == null ? List.<Entity>of() : who.getPassengers()) if (e instanceof HeftEntity heft) head = Math.max(head, heft.middle(c.partial).y + heft.half() - at.y);
        HeavyweightShapes.stack(c, at.add(0, head, 0), DOWN, n, first, t, new HeavyweightShapes.Pile(.8, .1, 2.4, every, 7));
        for (int i = 0; i < n; i++) {
            float e = t - first - i * every, k = (i + 1F) / n;
            if (e < 0 || e > 34) continue;
            boolean end = i == n - 1;
            HeavyweightShapes.crown(c, at, .8F + r * .55F * k, .35F + .9F * k * k, e, end ? 32 : 15, .5F + .35F * k, seed(a) + i * 13);
            HeavyweightShapes.clods(c, at.add(0, .1, 0), 5 + (int) (16 * k), e, HeavyweightShapes.under(c, at), .05 + .1 * k, .12 + .16 * k, .07F + .06F * k, seed(a) + i * 7, null);
        }
    }
    private static LivingEntity near(Canvas c, Vec3 at, double r) {
        return c.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at.add(0, .9, 0), r * 2, 3, r * 2), LivingEntity::isAlive).stream().min(Comparator.comparingDouble(e -> e.position().distanceToSqr(at))).orElse(null);
    }

    /**
     * What a late image wears that its runner had on them: the weight it is still carrying ({@link Mark#laden}), and the hand
     * somebody laid on their back. {@code k}: how much of the way home it has come, or below 0 while it stands.
     */
    static void worn(Canvas c, Mark i, Held held, Vec3 at, float yaw, Stride s, float a, double now, float k) {
        if (a <= .02F) return;
        Vec3 way = Vec3.directionFromRotation(0, yaw);
        if (i.laden()) {
            // Flat over its head; on the way home it tips forward and comes in like a ram, then up over whose it is.
            float tilt = k < 0 ? 0 : smooth(0, .25F, k) * (1 - smooth(.72F, 1, k)), up = k < 0 ? 0 : smooth(.72F, 1, k);
            Vec3 axis = norm(UP.scale(1 - tilt).add(way.scale(tilt)));
            HeavyweightShapes.slab(c, at.add(way.scale(.95 * tilt)).add(0, 2.2 - 1.05 * tilt + 1.3 * up + (k < 0 ? .03 * Math.sin(now * .12 + i.s) : 0), 0), axis, tilt > .5F ? UP : way, .66, .1, a);
        }
        if (held != null && (held.flag(RedshiftService.PRINTED) || held.flag(RedshiftService.STAINED))) print(c, at, way, s, .5, a);
    }

    // ---- Stripped: Redshift and Entropy

    /** Up from the feet: where a player folds, the middle of their back, and how far behind them it is. */
    private static final double WAIST = .7, CHEST = 1.13, BACK = .15;

    /** Entropy's hand on somebody's back: verdigris, with rust coming through it from the wrist. */
    private static void print(Canvas c, Vec3 feet, Vec3 way, Stride s, double size, float a) {
        if (c.solid() || a <= .02F) return;
        // The back it is on: folded at the waist, then tipped and banked from the feet, as RedshiftRunPose has the body.
        float fold = s.k() <= .01F ? 0 : s.fold(), tip = s.tumble(), bank = s.roll();
        double rise = CHEST - WAIST, high = WAIST + rise * cos(fold) + BACK * sin(fold), ahead = rise * sin(fold) - BACK * cos(fold);
        Vec3 right = UP.cross(way), over = UP.scale(cos(bank)).subtract(right.scale(sin(bank)));
        Vec3 at = feet.add(over.scale(high * cos(tip) - ahead * sin(tip))).add(way.scale(ahead * cos(tip) + high * sin(tip)));
        Vec3 up = over.scale(cos(fold + tip)).add(way.scale(sin(fold + tip))), out = over.scale(sin(fold + tip)).subtract(way.scale(cos(fold + tip)));
        Lay on = ShadeShapes.plane(at.add(up.scale(-.5 * size)), out.cross(up).scale(size), up.scale(size));
        var rows = ShadeShapes.handRows(.8, 1, 1, 0);
        if (c.glow()) { ShadeShapes.fill(c, rows, on, EntropyShapes.VERD, .12 * a); return; }
        ShadeShapes.fill(c, rows, on, mix(EntropyShapes.VERD_D, EntropyShapes.VERD, .35F + .6F * c.daylight), EntropyShapes.RUST, (u, v) -> smooth(.35F, -.05F, (float) v), null, .95 * a, 0, 0, 9);
    }
    /** The same on the runner themself, while it lasts. */
    static void printed(Canvas c, LivingEntity body, Held held) {
        float a = held.eased(RedshiftService.PRINTED, c.partial);
        if (a <= .02F || c.solid()) return;
        Vec3 way = facing(body, c.partial);
        Stride s = RedshiftRunPose.of(body, c.partial);
        print(c, body.getPosition(c.partial).add(0, body.isCrouching() ? -.22 : 0, 0), way, s == null ? Stride.STILL : s, .46, a);
    }

    // ---- Hold That Pose: Redshift and Shade

    /** By day the image's own shadow turns, winds up and hits; where the image is the only light, it is the foe's shadow that does. */
    private static void pose(Canvas c, Active a, float t) {
        int hits = HoldThatPose.WINDS;
        boolean night = (a.seed() & 1) == 1;
        LivingEntity foe = night && a.bound(c) instanceof LivingEntity b ? b : near(c, a.target(), 2);
        Vec3 at = a.origin(), to = foe == null ? a.target() : foe.getPosition(c.partial);
        if (t < hits) to = foe == null ? to : to; else to = a.target();
        Vec3 from = level(to.subtract(at)), look = foe == null ? from : facing(foe, c.partial), foot = to;
        float tall = foe == null ? 1 : clamp(foe.getBbHeight() / 1.9F, .6F, 2);
        if (t >= hits) blow(c, a.target().add(0, 1.1 * tall, 0), look, t - hits, 1.1F * tall, seed(a));
        if (!c.soft()) return;
        if (night) {
            // Thrown away from the image, longer as it burns: and hands come up on both sides of it.
            double length = 2.4 + .8 * smooth(0, hits, t);
            Lay on = ShadeShapes.ground(c, foot, new Vec3(-from.z, 0, from.x), from.scale(length / 1.9));
            ShadeArt.lay(c, ShadeArt.LOW, foot, () -> ShadeShapes.ink(c, ShadeShapes.rows(ShadeShapes.person(.5 + 1.9 * smooth(1, 7, t), .5 + 1.9 * smooth(1, 7, t), .12, .12), .05), on, new Ink().a(bump(t, -1, 3, 17, 24)).rim(.9).w(.06).light(0, -1).deep((u, v) -> .75 * smooth(.4F, 2, (float) v))));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 side = new Vec3(-from.z, 0, from.x).scale(s), dir = norm(side.scale(-.8).subtract(from.scale(.6)));
                hand(c, foot.add(from.scale(.75)).add(side.scale(.7)), dir, bump(t, 3 + s, hits - 1, 15, 22), .1 + .95 * smooth(hits - 2, hits + 1, t), 1.05 * tall, s);
            }
            return;
        }
        Shadows.Fall fall = Shadows.drop(c.level, at, 1.8, true);
        Vec3 lies = fall.along();
        double natural = clamp((float) fall.length(), 1, 4), reach = Math.max(1.4, Math.hypot(to.x - at.x, to.z - at.z) + .35);
        float swings = bump(t, 0, 6, 15, 22), winds = bump(t, 4, hits - 2, hits - 1, hits + 2), strikes = bump(t, hits - 2, hits, hits + 4, 20);
        double g0 = Math.atan2(lies.z, lies.x), g1 = Math.atan2(from.z, from.x), g = g0 + wrapDegrees((float) Math.toDegrees(g1 - g0)) * DEG_TO_RAD * swings, length = lerp(swings, (float) natural, (float) reach);
        Vec3 along = turn(g);
        Lay on = ShadeShapes.ground(c, at, new Vec3(-along.z, 0, along.x), along.scale(length / 1.92));
        // Both arms back for the wind-up, then the one that hits goes right over and out past its own head.
        double right = .5 + 2.2 * winds + 2.5 * strikes, left = .6 + .9 * winds - .2 * strikes;
        ShadeArt.lay(c, ShadeArt.LOW, at, () -> ShadeShapes.ink(c, ShadeShapes.rows(ShadeShapes.person(right, left, .35 - .2 * strikes, .45 + .15 * strikes), .05), on, new Ink().a(bump(t, -1, 2, 18, 24)).rim(.95).w(.06).light(.75, -.6).deep((u, v) -> .15 + .6 * smooth(.6F, 2.2F, (float) v))));
        // And the fist of it, up out of the ground behind them.
        hand(c, foot, look, bump(t, 4, hits - 1, hits + 5, 21), .02 + 1.05 * smooth(hits - 2, hits, t), 1.35 * tall, 1);
    }
    private static void hand(Canvas c, Vec3 at, Vec3 dir, double up, double shut, double size, int side) { if (up > .01) ShadeArt.lay(c, ShadeArt.HIGH, at, () -> ShadeShapes.riser(c, at, dir, up, shut, size, new Riser().side(side))); }
    private static void blow(Canvas c, Vec3 at, Vec3 dir, float e, float size, int seed) {
        if (e < 0 || c.solid()) return;
        if (c.soft()) ShadeArt.lay(c, ShadeArt.HIGH, at, () -> ShadeShapes.answer(c, at, dir, e, size, seed)); else ShadeShapes.answer(c, at, dir, e, size, seed);
    }

    // ---- Before You Know It: Redshift and Overgrowth

    /** All a foe has to go by: two seed leaves where the plant was sown, redder round the edge than any leaf is. */
    static void behind(Canvas c, ClientPlants.Plant g) {
        if (!c.solid()) return;
        float in = easeOut(g.lived(c.partial) / 6), beat = 1 + .05F * sin(c.time() * .22F + g.seed());
        List<Vec3> path = g.path(c.partial);
        double long_ = path.size() < 2 ? 0 : path.getFirst().distanceTo(path.getLast());
        int n = Math.max(1, (int) Math.round(long_ / 1.2));
        for (int i = 0; i < n; i++) {
            Vec3 at = path.size() < 2 ? g.root(c.partial) : path.get(Math.min(path.size() - 1, (int) ((i + .5) / n * path.size())));
            float yaw = hash(g.seed(), i) * TWO_PI, s = 1.5F * beat;
            sprout(c, at, in, yaw, s * 1.22F, mix(RedshiftShapes.RED_D, RedshiftShapes.RED, .55F), -.012);
            sprout(c, at, in, yaw, s, OvergrowthShapes.LEAF_L, .012);
        }
    }
    private static void sprout(Canvas c, Vec3 at, float k, float yaw, float s, float[] col, double lifts) {
        float h = .17F * s * k;
        Vec3 top = at.add(0, h + lifts, 0);
        float[] own = OvergrowthShapes.own(c, col);
        c.box(at.add(0, h / 2, 0), .012F * s, h / 2, .012F * s, 0, 0, 0, own, 1);
        for (int i = 0; i < 2; i++) {
            double g = yaw + i * Math.PI;
            OvergrowthShapes.leaf(c, top, norm(new Vec3(Math.cos(g), .3, Math.sin(g))), .19F * s * k, .085F * s, .9F, own);
        }
    }
    /** To a friend it is all there; only its light is on the way yet, and runs up it from the root in teal. */
    static void late(Canvas c, ClientPlants.Plant g) {
        if (c.solid()) return;
        List<Vec3> path = g.path(c.partial);
        double high = Math.max(.5, Math.min(3.4, g.kind() == com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind.TREE ? 3.4 : 1.7));
        int n = Math.clamp((int) Math.round(path.size() < 2 ? 3 : path.getFirst().distanceTo(path.getLast()) * 1.6), 3, 16);
        for (int i = 0; i < n; i++) {
            float life = c.time() * .035F + hash(g.seed(), i), k = life - floor(life);
            Vec3 at = path.size() < 2 ? g.root(c.partial).add(turn(i * 2.1).scale(.45)) : path.get(Math.min(path.size() - 1, (int) ((i + hash(g.seed() + floor(life), i)) / n * path.size())));
            float al = sin(PI * k) * (c.soft() ? .55F : .4F);
            Vec3 low = at.add(0, high * k * .8, 0);
            c.ribbon(new Vec3[]{low, low.add(0, high * .16, 0), low.add(0, high * .32, 0)}, new float[]{.02F, .055F, .02F}, c.soft() ? RedshiftShapes.TEAL_D : RedshiftShapes.TEAL, new float[]{0, al, 0});
        }
    }
    /** Its light is here: a front of teal goes along it, and everything it passes throws off the leaves nobody saw it grow. */
    private static void knew(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), way = a.target().subtract(from);
        double length = way.length();
        float grown = Math.max(1, a.scale()), high = .6F + .62F * grown, runs = 7;
        int n = Math.max(1, (int) Math.round(length / 1.1)) + 1;
        for (int i = 0; i < n; i++) {
            float k = n == 1 ? 0 : i / (n - 1F), e = t - runs * k;
            Vec3 at = from.add(way.scale(k));
            if (e < 0) continue;
            for (int j = 0; j < 2; j++) OvergrowthShapes.puff(c, at.add(0, high * (.35 + .45 * j), 0), e, OvergrowthShapes.petals().n(n == 1 ? 14 : 5).seed(seed(a) + i * 5 + j).out(.9F).up(.55F).life(30).r(.1F).floor(at.y)
                    .col(j == 0 ? OvergrowthShapes.LEAF_L : grown > 2.5F ? OvergrowthShapes.PINK_L : OvergrowthShapes.LEAF));
            OvergrowthShapes.soil(c, at, e, 5, seed(a) + i, .7F);
        }
        if (c.solid() || t > 14) return;
        // The front itself, bent like the light it is, and a few thinner ones after it.
        Vec3 along = length < .5 ? null : way.scale(1 / length);
        for (int j = 0; j < 4; j++) {
            float e = t - j * 1.1F, k = unit(e / runs), al = (1 - smooth(runs, runs + 3, e)) * (1 - .22F * j) * (c.soft() ? .8F : .75F);
            if (e < 0 || al <= .01F) continue;
            float[] col = c.soft() ? RedshiftShapes.TEAL_D : j == 0 ? RedshiftShapes.MINT : RedshiftShapes.TEAL;
            if (along != null) {
                Vec3 at = from.add(way.scale(k)), s = RedshiftShapes.right(along);
                Vec3[] arc = new Vec3[9];
                float[] w = new float[9], q = new float[9];
                for (int i = 0; i < 9; i++) { double g = Math.PI * i / 8; arc[i] = at.add(s.scale(Math.cos(g) * .85)).add(0, Math.sin(g) * high * 1.1, 0).add(along.scale(.45 * Math.sin(g))); w[i] = .05F + .1F * sin(PI * i / 8); q[i] = al * sin(PI * (.1F + .8F * i / 8)); }
                c.ribbon(arc, w, col, q);
            } else for (int i = 0; i < 5; i++) {
                Vec3 at = from.add(turn(i * TWO_PI / 5 + j * .3).scale(.5 + .1 * j)).add(0, high * k * 1.3, 0);
                c.ribbon(new Vec3[]{at.add(0, -.7, 0), at, at.add(0, .25, 0)}, new float[]{.02F, .09F, .02F}, col, new float[]{0, al, 0});
            }
        }
    }

    // ---- Look Up: Heavyweight and Shade

    /** Shade has hold of the shadow of what somebody holds up: it goes blacker, and has fingers. */
    private static void taken(Canvas c, Active a, float t) {
        if (!c.soft() || !(a.bound(c) instanceof LivingEntity who)) return;
        boolean lifts = false;
        for (Entity e : who.getPassengers()) lifts |= e instanceof HeftEntity heft && heft.held();
        if (!lifts) return;
        Vec3 at = who.getPosition(c.partial);
        for (Shadows.Patch patch : Shadows.patches(c.level)) if (patch.by() instanceof HeftEntity heft && heft.getVehicle() == who) at = patch.at().add(at.subtract(who.position()));
        double r = a.scale() * (.75 + .3 * smooth(0, 6, t));
        dark(c, at, r, a.seed() + 3, smooth(0, 5, t) * (1 - smooth(192, 200, t)));
        for (int i = 0; i < 5; i++) {
            double g = i * TWO_PI / 5 + .3;
            hand(c, at.add(turn(g).scale(r * .72)), turn(g), .16 + .07 * Math.sin(c.time() * .13 + i * 2), 0, .62, i % 2 == 0 ? 1 : -1);
        }
    }
    /** Thrown: its shadow is there long before it is, and opens. */
    private static void slides(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float T = a.seed(), there = smooth(0, (float) LookUp.SLIDES * T, t), shut = smooth((float) (LookUp.CLOSES - .12) * T, (float) LookUp.CLOSES * T, t), out = 1 - smooth(T - 1, T + 4, t);
        double r = a.scale();
        Vec3 way = a.target().subtract(a.origin());
        // What it leaves behind it as it slides.
        if (there < .98F) for (int i = 3; i > 0; i--) {
            float k = smooth(0, (float) LookUp.SLIDES * T, t - i * 1.1F);
            Vec3 at = a.origin().add(way.scale(k));
            float al = .2F * (4 - i) / 3;
            ShadeArt.lay(c, ShadeArt.LOW, at, () -> ShadeShapes.fill(c, blot(r * (.7 + .3 * k), 5, 0), ShadeShapes.ground(c, at), ShadeShapes.INK, al));
        }
        Vec3 at = a.origin().add(way.scale(there));
        dark(c, at, r * (.65 + .4 * there), 5, out);
        // The hands: out of its edge all round, up, and in over whoever stands there.
        int n = Math.clamp((int) Math.round(r * 3.2), 6, 14);
        float up = smooth((float) LookUp.SLIDES * T, (float) LookUp.CLOSES * T, t);
        for (int i = 0; i < n; i++) {
            double g = i * TWO_PI / n + .2 * hash(7, i), far = r * (i % 2 == 0 ? .92 : .55);
            hand(c, a.target().add(turn(g).scale(far)), turn(g).scale(-1), up * out * (.85 + .15 * hash(8, i)), .15 + .75 * shut + .06 * Math.sin(c.time() * .4 + i), (1.15 + .4 * hash(9, i)) * Math.min(1.3, .7 + .16 * r), i % 2 == 0 ? 1 : -1);
        }
    }
    private static ShadeShapes.Rows blot(double r, int seed, float time) {
        double[] q = new double[56];
        for (int i = 0; i < 28; i++) { double th = i * TWO_PI / 28, w = r * (1 + .07 * Math.sin(th * 3 + seed + time * .07) + .05 * Math.sin(th * 5 - time * .05)); q[i * 2] = w * Math.cos(th); q[i * 2 + 1] = w * Math.sin(th); }
        return ShadeShapes.rows(List.of(q), Math.max(.06, r / 26));
    }
    /** A great piece of dark on the ground: midnight blue deep in it, moonlight along one side. */
    private static void dark(Canvas c, Vec3 at, double r, int seed, float a) { if (a > .01F && r > .1) ShadeArt.lay(c, ShadeArt.LOW, at, () -> ShadeShapes.ink(c, blot(r, seed, c.time()), ShadeShapes.ground(c, at), new Ink().a(a).rim(1).w(.08).wide(.5).light(.7, .7).deep((u, v) -> .95 - 1.1 * Math.hypot(u, v) / r))); }

    /** Under a grown tree, or whatever is held overhead, the ground is dark at noon: shown while there is a Shade to use it. */
    static void shade(Canvas c) {
        if (!c.soft()) return;
        for (Shadows.Patch patch : Shadows.patches(c.level)) {
            double far = patch.at().distanceTo(c.camera());
            if (far > 48) continue;
            Vec3 at = patch.at();
            if (patch.by() instanceof HeftEntity heft && heft.getVehicle() != null) at = at.add(heft.getVehicle().getPosition(c.partial).subtract(heft.getVehicle().position()));
            Vec3 here = at;
            double r = patch.radius();
            // As leaves let it through: ragged, and moving a little, where it is a tree's.
            boolean tree = patch.by() instanceof Grown;
            double[] q = new double[72];
            for (int i = 0; i < 36; i++) { double th = i * TWO_PI / 36, w = r * (1 + (tree ? .11 : .04) * Math.sin(th * 5 + r * 7 + c.time() * .02) + (tree ? .07 : 0) * Math.sin(th * 11 - c.time() * .03)); q[i * 2] = w * Math.cos(th); q[i * 2 + 1] = w * Math.sin(th); }
            ShadeShapes.fill(c, ShadeShapes.rows(List.of(q), Math.max(.08, r / 22)), ShadeShapes.ground(c, here), ShadeShapes.PLAIN, null, null, (u, v) -> 1 - .75 * smooth(.55F, 1, (float) (Math.hypot(u, v) / r)), .46 * (1 - smooth(36, 48, (float) far)), 0, 0, .6);
        }
    }

    // ---- Growing on Me: Heavyweight and Overgrowth

    /** Roots, up round whoever has hold of what isn't theirs: each piece carries on where the last left off. */
    private static void roots(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        float life = a.seed(), hard = a.scale(), step = 10F / com.jayptucker.heroesevolved.overgrowth.GrowingOnMe.GRIPS;
        float g = hard >= .99F && life > 20 ? smooth(0, 7, t) * (1 - smooth(life - 6, life, t)) : Math.max(0, hard - step * (1 - unit(t / 10)));
        if (t > life || g <= .02F) return;
        Vec3 at = e.getPosition(c.partial);
        float w = Math.max(.24F, e.getBbWidth() * .5F), h = e.getBbHeight();
        for (int i = 0; i < 3; i++) OvergrowthShapes.wound(c, at, 0, h * (.3F + .5F * g), w * (1.02F + .05F * i), .9F + .8F * g, unit(g * 1.25F - .1F * i), i * TWO_PI / 3, .045F + .035F * g, 1, 0, 0, i + 3);
        if (!c.solid()) return;
        for (int i = 0; i < 5; i++) {
            Vec3 d = turn(i * TWO_PI / 5 + .5), s = turn(i * TWO_PI / 5 + 1.1);
            Path p = Path.through(at.add(d.scale(w * .9)).add(0, .28, 0), at.add(d.scale(w * 1.5)).add(0, .1, 0), at.add(d.scale(w * 2.4)).add(s.scale(.2)).add(0, -.06, 0));
            OvergrowthShapes.stem().r(.06F + .03F * g).tip(.3F).fat(.3F).bark(1).step(.15F).seed(i).draw(c, p, p.length * unit(g * 1.8F));
        }
        if (t < 5) OvergrowthShapes.soil(c, at, t * 1.6F, 6, seed(a), .8F);
    }

    // ---- Pushing Up Daisies: Shade and Overgrowth

    /** Up they come by the flower on their head, with everything it had grown round them. */
    private static void pulled(Canvas c, Active a, float t) {
        Vec3 root = a.origin();
        float s = a.scale() / .95F;
        for (int i = 0; i < 2; i++) OvergrowthShapes.soil(c, root, t - i * 1.5F, 22, seed(a) + i * 3, 1.7F * s);
        HeavyweightShapes.clods(c, root.add(0, .1, 0), 12, t, HeavyweightShapes.under(c, root), .07, .2, .08F * s, seed(a), null);
        if (c.soft()) ShadeArt.lay(c, ShadeArt.LOW, root, () -> ShadeBody.pool(c, root, .75 * s * (1 - smooth(6, 20, t)), 7, 1));
        if (!(a.bound(c) instanceof LivingEntity e)) return;
        Vec3 feet = e.getPosition(c.partial), top = feet.add(0, e.getBbHeight(), 0);
        float gone = smooth(22, 34, t), ripe = clamp(a.seed() / 2F, .35F, 1);
        if (c.solid()) for (int i = 0; i < 6; i++) {
            // Roots still have hold of both ends; then of neither.
            Vec3 d = turn(i * TWO_PI / 6 + .4), hung = feet.add(d.scale(e.getBbWidth() * .4)).add(0, .1, 0);
            float slack = smooth(5 + i, 9 + i, t), long_ = (float) Math.min(hung.distanceTo(root), 3.4) * (1 - .62F * slack);
            if (long_ < .1F || gone >= 1) continue;
            Vec3 end = hung.lerp(root.add(d.scale(.35)), Math.min(1, long_ / Math.max(.1, hung.distanceTo(root))));
            Path p = Path.through(hung, hung.lerp(end, .5).add(d.scale(.12 + .1 * Math.sin(t * .6 + i))), end);
            OvergrowthShapes.stem().r(.045F * s).tip(.25F).fat(.3F).bark(1).step(.2F).seed(i).dead(gone).draw(c, p, p.length * (1 - gone));
        }
        // The flower, and the leaves it stands in.
        Vec3 stalk = top.add(.05 * Math.sin(t * .5), .34 * s, .05 * Math.cos(t * .43));
        if (gone < 1) {
            Path p = Path.through(top.add(0, -.05, 0), top.lerp(stalk, .5).add(.03, 0, 0), stalk);
            OvergrowthShapes.stem().r(.035F * s).tip(.8F).fat(.2F).bark(0).step(.1F).seed(2).draw(c, p, p.length);
            for (int i = 0; i < 4; i++) { double g = i * Math.PI / 2 + .3; OvergrowthShapes.leaf(c, top.add(0, .02, 0), norm(new Vec3(Math.cos(g), .35, Math.sin(g))), .34F * s * (1 - gone), .09F * s, .85F, OvergrowthShapes.own(c, OvergrowthShapes.LEAF)); }
            OvergrowthShapes.flower(c, stalk, new Vec3(.15, 1, .1), .32F * s * (1 - gone), ripe, 1);
        }
        OvergrowthShapes.puff(c, stalk, t - 3, OvergrowthShapes.petals().n(16).out(1.5F).up(.4F).seed(seed(a)).floor(root.y));
    }

    // ---- Come Up Roses: Overgrowth and Entropy

    /** A picked rose on its way, or one bursting: brown dust out of the middle of it, and pink. */
    private static void rose(Canvas c, Active a, float t) {
        if (a.seed() > 0) {
            float k = t / a.seed();
            if (k > 1) return;
            Vec3 way = a.target().subtract(a.origin()), at = a.origin().add(way.scale(k)).add(0, .5 * Math.sin(Math.PI * k), 0), dir = norm(way);
            OvergrowthShapes.flower(c, at, dir, .34F, 1, t * .3F);
            if (c.solid()) {
                OvergrowthShapes.leaf(c, at, norm(dir.scale(-1).add(0, .4, 0)), .4F, .11F, .7F, OvergrowthShapes.own(c, OvergrowthShapes.LEAF));
                for (int i = 0; i < 4; i++) { float b = k - .07F * (i + 1); if (b > 0) OvergrowthShapes.petal(c, a.origin().add(way.scale(b)).add((hash(4, i) - .5) * .2, .5 * Math.sin(Math.PI * b) - .02 * i, (hash(5, i) - .5) * .2), .1F, t * .4F + i, i % 2 == 0 ? OvergrowthShapes.PINK : OvergrowthShapes.PINK_L); }
            }
            return;
        }
        Vec3 at = a.origin();
        double low = EntropyShapes.floor(c, at, 4);
        int s = seed(a);
        OvergrowthShapes.burst(c, at, UP, t, 1.15F, (float) ComeUpRoses.BURSTS, 22, 26, s, low);
        // It is grown on rot, and that is what it is full of.
        EntropyShapes.skirt(c, new Vec3(at.x, low, at.z), t - 1, a.scale() * .95, 34, s % 2 == 0 ? EntropyShapes.RUSTS : EntropyShapes.EARTHS, s);
        EntropyShapes.knock(c, at, UP, t, 1.3, EntropyShapes.LEAVES, s + 9);
    }

    // ---- Tread Lightly: Heavyweight and Entropy

    /** What goes at the next step lets go of its dust at this one: threads of it, straight down. */
    private static void sift(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        int s = seed(a) + (int) (a.origin().x * 3 + a.origin().z * 7 + a.origin().y);
        double low = EntropyShapes.floor(c, a.origin(), 8);
        float k = EntropyShapes.light(c, a.origin());
        Vec3 near = level(a.target().subtract(a.origin()));
        for (int j = 0; j < 3; j++) {
            // Off the side that faces the foot that shook it.
            Vec3 at = a.origin().add(near.scale(.52)).add(new Vec3(-near.z, 0, near.x).scale((hash(s, j) - .5) * .9)).add(0, .4 - .5 * hash(s + 1, j), 0);
            for (int i = 0; i < 9; i++) {
                float e = t - j * 1.5F - i * 1.2F;
                EntropyShapes.falls(c, at.add((hash(s + 2, i) - .5) * .06, 0, (hash(s + 3, i) - .5) * .06), new Vec3((hash(s + 4, i) - .5) * .01, 0, (hash(s + 5, i) - .5) * .01), e, .032 * (1 - smooth(22, 32, t)), .02, low, EntropyShapes.pick(i % 3 == 0 ? EntropyShapes.GREYS : EntropyShapes.RUSTS, s, i + j * 9), k, s + i + j * 9);
            }
        }
    }
    /** One footfall: the ground goes down under it, and the shake runs out along the floor to whatever is old. */
    private static void tread(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = level(a.target().subtract(at));
        float w = a.seed(), reach = a.scale();
        HeavyweightShapes.footfall(c, at, w, t);
        HeavyweightShapes.dent(c, a, at, 1.1 + .12 * w, t, 1, 10, smooth(16, 30, t), false, false);
        // Pavement jumping as it goes by, a row further out each tick: chalk off the heavy one, rust off the old.
        if (c.solid()) for (int i = 0; i < 26; i++) {
            float d = .8F + (reach - .8F) * hash(seed(a), i), e = t - d * .8F;
            Vec3 side = new Vec3(-way.z, 0, way.x), p = at.add(way.scale(d)).add(side.scale((hash(seed(a) + 1, i) - .5) * (1 + .7 * d)));
            float k = EntropyShapes.light(c, p);
            for (int j = 0; j < 3; j++) EntropyShapes.falls(c, p.add(0, .03, 0), new Vec3((hash(seed(a) + 2, i + j * 30) - .5) * .05, .09 + .07 * hash(seed(a) + 3, i + j * 30), (hash(seed(a) + 4, i + j * 30) - .5) * .05), e, .04 * (1 - smooth(20, 30, t)), .012, p.y, EntropyShapes.pick(j == 0 ? EntropyShapes.RUSTS : EntropyShapes.GREYS, seed(a), i + j), k, i * 5 + j);
        }
        HeavyweightShapes.crown(c, at, .6F + .08F * w, .3F + .06F * w, t, 18, .6F, .4F, seed(a), way);
    }
    /** What they were holding up comes down on them in lumps, brown right through. */
    private static void burst(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float s = a.scale();
        int sd = seed(a), n = 14 + 3 * Math.min(8, a.seed());
        double low = EntropyShapes.floor(c, a.target().add(0, .4, 0), 4);
        if (c.solid()) for (int i = 0; i < n; i++) {
            float k = EntropyShapes.light(c, at), big = (.08F + .12F * hash(sd, i)) * s * (1 - smooth(34, 46, t));
            Vec3 from = at.add((hash(sd + 1, i) - .5) * s * 1.5, (hash(sd + 2, i) - .5) * s * 1.2, (hash(sd + 3, i) - .5) * s * 1.5);
            EntropyShapes.lump(c, from, from.subtract(at).multiply(.09, .06, .09).add(0, .05, 0), t, big, big * .7F, big, low, EntropyShapes.pick(i % 3 == 0 ? EntropyShapes.RUSTS : EntropyShapes.EARTHS, sd, i), k, sd + i);
        }
        EntropyShapes.knock(c, at, UP, t, 1.8 * s, EntropyShapes.RUSTS, sd);
        EntropyShapes.skirt(c, new Vec3(a.target().x, low, a.target().z), t - 6, 1.7 * s, 40, EntropyShapes.EARTHS, sd + 5);
        HeavyweightShapes.crown(c, new Vec3(a.target().x, low, a.target().z), 1.1F * s, .7F, t - 6, 26, .6F, .8F, sd, null);
        if (t < 3) HeavyweightShapes.clods(c, at, 6, t, Blocks.ROOTED_DIRT.defaultBlockState(), .08, .1, .1F * s, sd, null);
    }
}
