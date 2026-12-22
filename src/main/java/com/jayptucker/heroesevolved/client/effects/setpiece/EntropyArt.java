package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.aged.AgedTiles;
import com.jayptucker.heroesevolved.client.aged.AshBodies;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.entropy.EntropyNodes;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.EntropyShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Entropy's moves (docs/entropy.md) on {@link EntropyShapes}: what comes off, comes down and comes home. The ageing itself
 * is on the things ({@code client/aged}, {@code ClientAged}, {@code ClientAgedBlocks}); the Supers, Handful and what lies on
 * the ground are {@link EntropyGreatArt}'s, and what lasts as long as the server says is {@link EntropyBody}'s.
 */
final class EntropyArt {
    /** Bodies that are ash or on their way there, by id: they may be gone from the world while their shape still stands. */
    private static final Map<Integer, LivingEntity> KEPT = new HashMap<>();
    private static final Deque<Integer> ORDER = new ArrayDeque<>();

    private EntropyArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case ENT_PRINT -> print(c, a, t);
            case ENT_LEAP -> leap(c, a, t);
            case ENT_SLIP -> slip(c, a, t);
            case ENT_FALLS -> broken(c, a, t);
            case ENT_ASH, ENT_STATUE, ENT_STATUE_FALLS -> ash(c, a, t);
            case ENT_HOME -> { Vec3 to = palm(c, a); home(c, a.origin(), to, t, steps(c, to, 10 + (int) (a.scale() * 9)), .3 + .06 * a.scale(), GREYS, a.seed() & 0xFFFF); }
            case ENT_DRAW -> drawn(c, a, t);
            case ENT_CATCH -> caught(c, a, t);
            case ENT_DUD -> dud(c, a, t);
            case ENT_POWDER -> powder(c, a, t);
            case ENT_SCRAPE -> scraped(c, a, t);
            case ENT_THROWN -> thrown(c, a, t);
            case ENT_SPLASH -> splash(c, a, t);
            case ENT_RAIN -> rain(c, a, t);
            case ENT_KNOCK -> knock(c, a.origin(), norm(a.origin().subtract(a.target())), t, Math.min(3, a.scale()), GREYS, a.seed() & 0xFFFF);
            case ENT_CAVE -> cave(c, a, t);
            case ENT_SCRAP -> scrap(c, a, t);
            case ENT_GREY -> grey(c, a, t);
            case ENT_GIVEN -> given(c, a, t);
            case ENT_WEATHER -> weathered(c, a, t);
            default -> EntropyGreatArt.draw(c, a, t);
        }
    }

    private static int seed(Active a) { return (int) (a.start() * 31 + a.entity() * 7L + (int) (a.origin().x * 13)) & 0xFFFF; }
    /** The bearer's main hand as it is seen now, or where the piece was sent. */
    private static Vec3 palm(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body ? hand(c, body, true) : a.target(); }

    /** A print: a breath of dust pressed out from under the hand, and a few green grains. The mark itself is on the thing. */
    private static void print(Canvas c, Active a, float t) {
        Vec3 n = norm(a.target().subtract(a.origin()));
        float s = a.scale();
        int seed = seed(a);
        if (!c.solid()) return;
        Vec3[] b = across(n);
        float k = light(c, a.origin());
        double low = floor(c, a.origin(), 4);
        for (int i = 0, m = steps(c, a.origin(), (int) (12 * s)); i < m; i++) {
            Vec3 at = on(a.origin().add(n.scale(.04)), b, hash(seed, i) * 6.28, .16 * s * Math.sqrt(hash(seed + 1, i)));
            falls(c, at, n.scale(.02 + .03 * hash(seed + 2, i)).add(0, .01, 0), t - hash(seed + 3, i) * 5, .026 * (1 - t / 18), FALLS, low, i % 3 == 0 ? pick(GREENS, seed, i) : pick(LEAVES, seed, i), k, seed + i);
        }
    }

    /** An edge crossing from one to another: no arc of light, only grit thrown over the gap, green at the front of it. */
    private static void leap(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 from = a.origin(), to = a.bound(c) != null ? a.bound(c).getBoundingBox().getCenter() : a.target();
        int seed = seed(a);
        float k = light(c, from);
        for (int i = 0, m = steps(c, from, (int) (26 * Math.max(1, a.scale()))); i < m; i++) {
            float lag = hash(seed, i) * 5, e = unit((t - lag) / 6.5F);
            if (e <= 0 || e >= 1) continue;
            Vec3 p = from.lerp(to, e).add((hash(seed + 1, i) - .5) * .4, .3 * Math.sin(Math.PI * e) + (hash(seed + 2, i) - .5) * .35, (hash(seed + 3, i) - .5) * .4);
            flake(c, p, .05 * (1 - .4 * e), t * 1.4F, false, lag < 1.4F ? pick(GREENS, seed, i) : pick(LEAVES, seed, i), k, seed + i);
        }
    }

    /** A foot going out from under: two scrapes in the dirt, and what they threw. */
    private static void slip(Canvas c, Active a, float t) {
        Vec3 way = a.facing(), at = a.origin(), side = new Vec3(-way.z, 0, way.x);
        int seed = seed(a);
        if (c.soft()) for (int s = -1; s < 2; s += 2) {
            float run = easeOut(t / 5);
            Vec3 b = at.add(side.scale(.14 * s)).add(0, .02, 0);
            c.ribbon(new Vec3[]{b.subtract(way.scale(.15)), b.add(way.scale(.5 * run)), b.add(way.scale((.75 + .1 * s) * run))}, .1F, EARTH_D, .55F * (1 - smooth(9, 18, t)), 0);
        }
        if (!c.solid()) return;
        float k = light(c, at);
        for (int i = 0; i < 14; i++) {
            Vec3 v = way.scale(.06 + .09 * hash(seed, i)).add(side.scale((hash(seed + 1, i) - .5) * .1)).add(0, .03 + .05 * hash(seed + 2, i), 0);
            falls(c, at.add(way.scale(.1)), v, t, .04 * (1 - t / 19), FALLS, at.y, pick(EARTHS, seed, i), k, seed + i);
        }
    }

    private static final double[] HEIGHT = {.5, .93, .68, .2};
    /** Old things giving way: lumps of what they were, off the places that broke, and the grit after them. */
    private static void broken(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 way = norm(a.target().subtract(a.origin())).multiply(1, 0, 1), mid = a.origin();
        double tall = a.scale(), foot = mid.y - tall * .5, low = floor(c, mid, 6), wide = Math.max(.24, tall * .16);
        float k = light(c, mid), gone = 1 - smooth(34, 46, t), big = (float) Math.min(2.2, Math.max(.6, tall / 1.8));
        int seed = seed(a);
        for (int i = 0; i < 4; i++) {
            if ((a.seed() >> i & 1) == 0) continue;
            int stuff = a.seed() >> 4 + 4 * i & 15;
            float[][] of = left(stuff);
            for (int j = 0; j < 9; j++) {
                int q = seed + i * 40 + j;
                double turn = hash(q, 1) * 6.28;
                // It lets go a little at a time, from the struck side round.
                float e = t - 5 * hash(q, 2);
                Vec3 p = new Vec3(mid.x + Math.cos(turn) * wide, foot + tall * HEIGHT[i] + (hash(q, 3) - .5) * tall * .22, mid.z + Math.sin(turn) * wide);
                double off = .008 + .055 * hash(q, 9) * hash(q, 9);
                Vec3 v = new Vec3(Math.cos(turn) * off, .02 + .05 * hash(q, 4), Math.sin(turn) * off).add(way.scale(.02 + .11 * hash(q, 5)));
                float s = .05F * big * (.6F + hash(q, 6)) * gone;
                // Plates off armour, splinters off wood, crumbs off the rest.
                boolean plate = of == RUSTS || of == GREENS, splinter = of == WOODS;
                lump(c, p, v, e, plate ? s * 1.5F : splinter ? s * .5F : s, plate ? s * .28F : splinter ? s * .5F : s * .8F, plate ? s * 1.3F : splinter ? s * 2.4F : s, low, pick(of, q, 7), k, q);
            }
            for (int j = 0, m = steps(c, mid, 16); j < m; j++) {
                int q = seed + 400 + i * 60 + j;
                double turn = hash(q, 1) * 6.28;
                Vec3 p = new Vec3(mid.x + Math.cos(turn) * wide, foot + tall * HEIGHT[i] + (hash(q, 3) - .5) * tall * .25, mid.z + Math.sin(turn) * wide);
                double off = .004 + .06 * hash(q, 9);
                falls(c, p, new Vec3(Math.cos(turn) * off, .03 * hash(q, 4), Math.sin(turn) * off).add(way.scale(.09 * hash(q, 10))), t - 8 * hash(q, 2), .04 * big * gone, FALLS, low, j % 3 == 0 ? pick(GREYS, q, 8) : pick(of, q, 8), k, q);
            }
        }
    }

    // ---- Ash

    /** A body gone to ash: it stands a moment as it was, and then it comes down from the top, or it is left standing. */
    private static void ash(Canvas c, Active a, float t) {
        if (a.bound(c) instanceof LivingEntity here) keep(here);
        LivingEntity was = KEPT.get(a.entity());
        float tall = a.scale();
        Vec3 at = a.origin(), way = a.piece() == Piece.ENT_STATUE_FALLS ? norm(a.target().subtract(at).multiply(1, 0, 1)) : Vec3.ZERO;
        if (a.piece() == Piece.ENT_STATUE && SetPieceClient.superseded(a, Piece.ENT_STATUE_FALLS, c.level.getGameTime())) return;
        float grey = a.piece() == Piece.ENT_STATUE_FALLS ? 1 : smooth(0, 9, t), fallen = 0, tip = 0;
        if (a.piece() == Piece.ENT_ASH) fallen = smooth(14, 40, t);
        else if (a.piece() == Piece.ENT_STATUE) fallen = smooth(a.piece().ticks - 22, a.piece().ticks, t);
        else { tip = (float) EntropyNodes.topple(t); fallen = t < EntropyNodes.TOPPLE ? 0 : 1; }
        if (was != null && a.piece() != Piece.ENT_STATUE_FALLS) AshBodies.hides(was, c.level.getGameTime() + 3);
        if (!c.solid()) return;
        Vec3 facing = a.facing();
        float yaw = a.piece() == Piece.ENT_STATUE_FALLS && was != null ? was.yBodyRot : (float) Math.toDegrees(Math.atan2(-facing.x, facing.z)), over = tip, came = fallen, k = light(c, at);
        if (was != null && fallen < 1) BodyCopies.figure((pose, buffers) -> AshBodies.draw(was, at, yaw, grey, came, over, way, pose, buffers));
        int seed = seed(a);
        double wide = Math.max(.25, tall * .17);
        if (a.piece() == Piece.ENT_STATUE_FALLS) {
            // Down in one piece, and then not.
            float e = t - EntropyNodes.TOPPLE;
            for (int i = 0, m = steps(c, at, 26); i < m && e >= 0; i++) {
                int q = seed + i;
                Vec3 p = at.add(way.scale(tall * hash(q, 1))).add((hash(q, 2) - .5) * wide * 2, .1 + .25 * hash(q, 3), (hash(q, 4) - .5) * wide * 2);
                float s = .09F * (.5F + hash(q, 5)) * (1 - smooth(10, 20, e));
                lump(c, p, way.scale(.05).add((hash(q, 6) - .5) * .1, .05 + .05 * hash(q, 7), (hash(q, 8) - .5) * .1), e, s, s * .8F, s, at.y, pick(GREYS, q, 9), k, q);
            }
            skirt(c, at.add(way.scale(tall * .6)), e, .8 + tall * .4, 34, GREYS, seed);
            for (int i = 0; i < 3; i++) heap(c, at.add(way.scale(tall * (.25 + .3 * i))), wide * 1.5, .12, smooth(0, 5, e) * (1 - smooth(12, 20, e)), seed + i);
            return;
        }
        if (fallen <= 0 && t > 2 && t < 14 || fallen > 0 && fallen < 1) {
            // What comes off it: from the line it has crumbled down to.
            double line = tall * (1 - fallen);
            for (int i = 0, m = steps(c, at, 60); i < m; i++) {
                int q = seed + i;
                float leaves = 12 + 27 * hash(q, 1), e = t - (a.piece() == Piece.ENT_STATUE ? a.piece().ticks - 24 + leaves * .5F : leaves);
                if (e < 0 || e > 26) continue;
                double turn = hash(q, 2) * 6.28, high = tall * (1 - smooth(14, 40, leaves) * .95);
                falls(c, at.add(Math.cos(turn) * wide, Math.min(high, tall), Math.sin(turn) * wide), new Vec3(Math.cos(turn) * .025, .01, Math.sin(turn) * .025), e, .05 * Math.max(1, wide * 2) * (1 - e / 30), FALLS, at.y, pick(GREYS, q, 3), k, q);
            }
            if (line < 0) return;
        }
        float k2 = a.piece() == Piece.ENT_ASH ? smooth(16, 42, t) * (1 - smooth(52, 64, t)) : fallen * .8F;
        heap(c, at, wide * 1.9, .1 + .07 * tall, k2, seed);
        if (a.piece() == Piece.ENT_ASH) skirt(c, at, t - 20, .5 + wide * 1.6, 26, GREYS, seed + 9);
    }
    private static void keep(LivingEntity body) {
        if (KEPT.put(body.getId(), body) == body) return;
        ORDER.remove(body.getId());
        ORDER.add(body.getId());
        while (ORDER.size() > 48) KEPT.remove(ORDER.poll());
    }
    static void forget() { KEPT.clear(); ORDER.clear(); }

    // ---- Things coming in and going out

    /** The age drawn out of somebody and into the bearer: it leaves them rust, and it is grey by the time it is his. */
    private static void drawn(Canvas c, Active a, float t) {
        LivingEntity p = a.bound(c) instanceof LivingEntity body ? body : null;
        Vec3 from = c.level.getEntity(a.seed()) instanceof LivingEntity other ? other.getBoundingBox().getCenter() : a.origin();
        int seed = seed(a), n = steps(c, from, (int) (24 * Math.max(1, a.scale() * a.scale())));
        home(c, from, p == null ? a.target() : hand(c, p, true), t, n, .5 * a.scale(), RUSTS, seed);
        home(c, from, p == null ? a.target() : hand(c, p, false), t - 3, n, .5 * a.scale(), LEAVES, seed + 71);
    }

    /** A blow taken in an open hand: it folds, and there is only rust of it. */
    private static void caught(Canvas c, Active a, float t) {
        Vec3 n = norm(a.target().subtract(a.origin()));
        int seed = seed(a);
        float[][] of = left(a.seed());
        knock(c, a.origin(), n, t, .8 * a.scale(), of, seed);
        if (!c.solid()) return;
        float k = light(c, a.origin()), gone = 1 - smooth(14, 22, t);
        double low = floor(c, a.origin(), 4);
        for (int i = 0; i < 7; i++) {
            int q = seed + 200 + i;
            Vec3 v = new Vec3((hash(q, 1) - .5) * .12, .03 + .05 * hash(q, 2), (hash(q, 3) - .5) * .12).add(n.scale(.03));
            float s = .035F * a.scale() * gone;
            lump(c, a.origin(), v, t, s * .6F, s * .5F, s * 2.6F, low, pick(of, q, 4), k, q);
        }
    }

    /** A shot that rots on its way: seen to age, sag and drop. {@code seed} 1: it went through paper; 2: a bomb that only coughs. */
    private static void dud(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = norm(a.target().subtract(at));
        int seed = seed(a);
        if (a.seed() == 1) { powderOf(c, at, t, .7, 18, PAPERS, seed); return; }
        if (a.seed() == 2) {
            // A cough, from a thing as big as a barrel: a puff at its foot, and it settles.
            skirt(c, at.subtract(0, .4, 0), t, .5 * a.scale(), 26, GREYS, seed);
            powderOf(c, at.add(0, .3, 0), t, .6 * a.scale(), 22, RUSTS, seed);
            return;
        }
        float age = unit(t / 9), fall = Math.max(0, t - 2);
        double low = floor(c, at, 5);
        Vec3 tip = at.add(way.scale(.5 * (1 - (1 - age) * (1 - age)))).add(0, -.018 * fall * fall, 0);
        if (tip.y > low && a.scale() < 1.3F) arrow(c, tip, way, age, seed);
        if (!c.solid()) return;
        float k = light(c, at);
        for (int i = 0, m = steps(c, at, (int) (18 * a.scale())); i < m; i++) {
            float leaves = 2 + 8 * hash(seed + i, 1);
            falls(c, at.add(way.scale(.4 * hash(seed + i, 2) - .5)).add((hash(seed + i, 5) - .5) * .2 * a.scale(), -.01 * leaves, (hash(seed + i, 6) - .5) * .2 * a.scale()),
                    way.scale(.03).add((hash(seed + i, 3) - .5) * .04, 0, (hash(seed + i, 4) - .5) * .04), t - leaves, .035 * a.scale() * (1 - t / 25), FALLS, low, i % 4 == 0 ? pick(GREENS, seed, i) : i % 2 == 0 ? pick(WOODS, seed, i) : pick(GREYS, seed, i), k, seed + i);
        }
    }

    /** Something gone to powder where it was. */
    private static void powder(Canvas c, Active a, float t) { powderOf(c, a.origin(), t, a.scale(), 30, GREYS, seed(a)); }
    private static void powderOf(Canvas c, Vec3 at, float t, double r, int n, float[][] of, int seed) {
        if (!c.solid()) return;
        float k = light(c, at);
        double low = floor(c, at, 4);
        for (int i = 0, m = steps(c, at, (int) (n * Math.max(.6, Math.min(2.4, r)))); i < m; i++) {
            int q = seed + i;
            double turn = hash(q, 1) * 6.28, out = r * .35 * Math.sqrt(hash(q, 2));
            falls(c, at.add(Math.cos(turn) * out, (hash(q, 3) - .4) * r * .7, Math.sin(turn) * out), new Vec3(Math.cos(turn) * .03, .012 * hash(q, 4), Math.sin(turn) * .03), t - 4 * hash(q, 5), .04 * (1 - t / 27), FALLS * .7, low, pick(of, q, 6), k, q);
        }
    }

    /** The heel of one hand wiped down the other arm: it comes off in a curl of grit and gathers in the palm. */
    private static void scraped(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        LivingEntity p = a.bound(c) instanceof LivingEntity body ? body : null;
        Vec3 off = p == null ? a.origin() : hand(c, p, false), main = p == null ? a.target() : hand(c, p, true);
        int seed = seed(a);
        float k = light(c, main), full = smooth(0, 7, t) * (1 - smooth(12, 14, t));
        for (int i = 0; i < 16; i++) {
            float e = unit((t - 5 * hash(seed, i)) / 5);
            if (e <= 0 || e >= 1) continue;
            flake(c, off.lerp(main, e).add((hash(seed + 1, i) - .5) * .16, .1 * Math.sin(Math.PI * e), (hash(seed + 2, i) - .5) * .16), .028, t * 2, false, pick(i % 2 == 0 ? GREYS : RUSTS, seed, i), k, seed + i);
        }
        clump(c, main, .05F * full, t, k, RUSTS, seed);
    }
    /** A handful of it, held or in the air. */
    static void clump(Canvas c, Vec3 at, float s, float t, float k, float[][] of, int seed) {
        if (!c.solid() || s < .004F) return;
        for (int i = 0; i < 9; i++) {
            Vec3 p = at.add((hash(seed, i) - .5) * 3 * s, (hash(seed + 1, i) - .5) * 2.4 * s, (hash(seed + 2, i) - .5) * 3 * s);
            float r = s * (.45F + .5F * hash(seed + 3, i));
            c.box(p, r, r * .8F, r, t * .3F + i, t * .22F + i * 2, 0, EntropyShapes.scale(pick(of, seed + 4, i), k), 1);
        }
    }

    /** When a throw meets somebody, by {@code upTo}; the drawing stops there by itself, since word of the hit comes a tick or two later. */
    private static float meets(Canvas c, Active a, float upTo) {
        Float known = MET.get(a);
        if (known != null) return known;
        if (c.level == null) return 99;
        Vec3 v = a.target().subtract(a.origin());
        int last = (int) Math.ceil(upTo);
        for (int i = Math.max(0, last - 2); i < last; i++) {
            Vec3 from = a.origin().add(v.scale(i)).subtract(0, .0175 * i * Math.max(0, i - 1), 0), to = a.origin().add(v.scale(i + 1)).subtract(0, .0175 * (i + 1) * i, 0);
            float best = 99;
            for (LivingEntity body : c.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(from, to).inflate(1), e -> e.isAlive() && !(e instanceof net.minecraft.world.entity.player.Player)
                    && !(e instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null))) {
                Vec3 on = body.getBoundingBox().inflate(.1).clip(from, to).orElse(null);
                if (on != null) best = Math.min(best, i + (float) (on.distanceTo(from) / Math.max(.01, to.distanceTo(from))));
            }
            if (best < 99) { MET.put(a, best); return best; }
        }
        return 99;
    }
    private static final Map<Active, Float> MET = new java.util.WeakHashMap<>();

    private static void thrown(Canvas c, Active a, float t) {
        float met = meets(c, a, t);
        if (t > met + 5) return;
        t = Math.min(t, met);
        // The server's own path: thrown out, and falling a little.
        Vec3 v = a.target().subtract(a.origin());
        double fall = .0175 * t * Math.max(0, t - 1);
        Vec3 p = a.origin().add(v.scale(t)).subtract(0, fall, 0);
        if (t > 1 && c.level != null && c.level.getBlockState(BlockPos.containing(p)).isCollisionShapeFullBlock(c.level, BlockPos.containing(p))) return;
        for (Active s : SetPieceClient.running(Piece.ENT_SPLASH)) if (s.start() >= a.start() && p.subtract(a.origin()).dot(v) > s.origin().subtract(a.origin()).dot(v) - .5 && s.origin().distanceToSqr(p) < 40) return;
        int seed = seed(a);
        float k = light(c, p);
        float[][] of = a.seed() > 0 ? left(a.seed() - 1) : RUSTS;
        clump(c, p, .065F * (a.scale() > 1.5F ? 1.6F : 1), t, k, of, seed);
        if (c.solid()) for (int i = 0; i < 12; i++) {
            float back = .4F + i * .32F, at = t - back;
            if (at < 0) break;
            Vec3 q = a.origin().add(v.scale(at)).subtract(0, .0175 * at * Math.max(0, at - 1) + .02 * back * back * .3, 0).add((hash(seed + 5, i) - .5) * .12 * back * .5, 0, (hash(seed + 6, i) - .5) * .12 * back * .5);
            flake(c, q, .036 * (1 - i / 13.0), t + i, false, i < 3 ? pick(GREENS, seed, i) : pick(of, seed, i), k, seed + i);
        }
    }

    /** It bursts on what it hit: a smear on the face of it, and crumbs. */
    private static void splash(Canvas c, Active a, float t) {
        Vec3 n = norm(a.target().subtract(a.origin()));
        int seed = seed(a);
        knock(c, a.origin(), n, t, a.scale(), RUSTS, seed);
        if (!c.solid()) return;
        Vec3[] b = across(n);
        float k = light(c, a.origin());
        double low = floor(c, a.origin(), 4);
        for (int i = 0; i < 10; i++) {
            int q = seed + 90 + i;
            float s = .04F * a.scale() * (.5F + hash(q, 1)) * (1 - smooth(12, 20, t));
            lump(c, a.origin(), on(Vec3.ZERO, b, hash(q, 2) * 6.28, .05 + .07 * hash(q, 3)).add(n.scale(.05)).add(0, .03, 0), t, s, s, s, low, pick(RUSTS, q, 4), k, q);
        }
    }

    /** A sweep of the arms, and it comes down over all of them in a fan. */
    private static void rain(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 from = a.origin(), to = a.target();
        int seed = seed(a);
        float k = light(c, to);
        double wide = a.scale();
        boolean full = a.seed() == 1;
        for (int i = 0, m = steps(c, from, (int) (full ? 420 : 70 + 26 * wide)); i < m; i++) {
            int q = seed + i;
            float fly = 7 + 4 * hash(q, 1), e = t - 4 * hash(q, 2);
            if (e < 0) continue;
            double turn = hash(q, 3) * 6.28, r = wide * Math.sqrt(hash(q, 4)), along = full ? .25 + .75 * hash(q, 5) : 1;
            Vec3 end = from.lerp(to, along).add(Math.cos(turn) * r * along, 0, Math.sin(turn) * r * along);
            double low = floorAt(c, end, full ? from.y - 1.2 : to.y);
            float u = Math.min(1, e / fly);
            Vec3 p = new Vec3(lerp(u, from.x, end.x), lerp(u, from.y, low + .02) + (1.1 + .5 * hash(q, 6)) * Math.sin(Math.PI * u) * (full ? .5 : 1), lerp(u, from.z, end.z));
            flake(c, p, (full ? .05 + .05 * hash(q, 8) : .05) * (1 - smooth(18, 30, t)), e, u >= 1, u < .5F && i % 3 == 0 ? pick(GREENS, q, 7) : i % 2 == 0 ? pick(RUSTS, q, 7) : pick(GREYS, q, 7), k, q);
        }
    }
    private static double floorAt(Canvas c, Vec3 at, double from) {
        if (c.level == null) return from;
        BlockPos p = com.jayptucker.heroesevolved.entropy.EntropyGeometry.surface(c.level, floor(at.x), from + .5, floor(at.z), 2, 4);
        return p == null ? from : p.getY() + 1;
    }

    /** The floor going: grit up from the lip of it, and a cough of dust out of the hole. */
    private static void cave(Canvas c, Active a, float t) {
        int seed = seed(a);
        double r = a.scale();
        skirt(c, a.origin(), t, r * 1.5, (int) (40 + 14 * r), EARTHS, seed);
        if (!c.solid()) return;
        float k = light(c, a.origin());
        for (int i = 0, m = steps(c, a.origin(), (int) (50 + 12 * r)); i < m; i++) {
            int q = seed + i;
            double turn = hash(q, 1) * 6.28, out = r * Math.sqrt(hash(q, 2));
            float e = t - 6 - 12 * hash(q, 3);
            if (e < 0) continue;
            double up = .16 * e - .009 * e * e;
            if (up < -1.5) continue;
            flake(c, a.origin().add(Math.cos(turn) * out, up - .5, Math.sin(turn) * out), .055 * (1 - smooth(30, 44, t)), e, false, pick(i % 3 == 0 ? GREYS : EARTHS, q, 4), k, q);
        }
    }

    /** Scrap off the ground and into the fist, piece by piece, until it is something like a blade. */
    private static void scrap(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 to = palm(c, a);
        int seed = seed(a);
        float k = light(c, to);
        for (int i = 0; i < 9; i++) {
            int q = seed + i;
            float e = unit((t - i * 1.2F) / 8);
            if (e <= 0 || e >= 1) continue;
            double s = e * e * (3 - 2 * e);
            Vec3 p = a.origin().add((hash(q, 1) - .5) * 1.2, .1, (hash(q, 2) - .5) * 1.2).lerp(to, s).add(0, .5 * Math.sin(Math.PI * s), 0);
            float w = .05F * (.7F + .6F * hash(q, 3));
            c.box(p, w, w * .3F, w * 1.9F, t * .5F + i, t * .4F, 0, EntropyShapes.scale(pick(RUSTS, q, 4), k), 1);
            for (int j = 1; j < 4; j++) flake(c, p.subtract(to.subtract(a.origin()).normalize().scale(.09 * j)), .022, t + j, false, pick(GREYS, q, j), k, q + j);
        }
        home(c, a.origin(), to, t, 16, .6, RUSTS, seed + 40);
    }

    /** Gone Grey: every grain that was in the arms lets go at once, and hangs about them. */
    private static void grey(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) != null ? a.bound(c).getPosition(c.partial) : a.origin();
        int seed = seed(a);
        skirt(c, at, t - 1, 2.2, 60, GREYS, seed);
        if (!c.solid()) return;
        float k = light(c, at);
        for (int i = 0, m = steps(c, at, 60); i < m; i++) {
            int q = seed + i;
            double turn = hash(q, 1) * 6.28 + t * .05, out = .3 + .9 * easeOut(t / 14) * hash(q, 2);
            falls(c, at.add(Math.cos(turn) * .3, .3 + 1.5 * hash(q, 3), Math.sin(turn) * .3), new Vec3(Math.cos(turn) * .06 * out, .03 + .04 * hash(q, 4), Math.sin(turn) * .06 * out), t - 3 * hash(q, 5), .05 * (1 - smooth(16, 26, t)), FALLS * .6, at.y, pick(GREYS, q, 6), k, q);
        }
    }

    /** All of the grey put into one of them, through the hand. */
    private static void given(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 to = a.bound(c) != null ? a.bound(c).getBoundingBox().getCenter() : a.target();
        int seed = seed(a);
        float k = light(c, to);
        for (int i = 0, m = steps(c, to, 80); i < m; i++) {
            int q = seed + i;
            float e = unit((t - 10 * hash(q, 1)) / 6);
            if (e <= 0 || e >= 1) continue;
            double twist = t * .4 + hash(q, 2) * 6.28;
            Vec3[] b = across(to.subtract(a.origin()));
            flake(c, on(a.origin().lerp(to, e), b, twist, .24 * Math.sin(Math.PI * e) + .04), .045, t * 1.6F, false, e > .8F ? pick(GREENS, q, 3) : pick(GREYS, q, 3), k, q);
        }
        knock(c, to, norm(a.origin().subtract(to)), t - 6, 1.4, GREYS, seed + 5);
    }

    /** One block as it looks a hundred years on: what it was comes off it in scales. */
    private static void weathered(Canvas c, Active a, float t) {
        if (!c.solid()) return;
        Vec3 at = a.origin();
        BlockState state = a.seed() > 0 ? Block.stateById(a.seed()) : null;
        int seed = seed(a);
        float[] base = state == null ? LEAF : rgb(AgedTiles.colour(state, BlockPos.containing(at)));
        float k = light(c, at.add(0, .6, 0));
        double r = .52 * a.scale(), low = floor(c, at.add(0, -.4, 0), 3);
        for (int i = 0; i < 34; i++) {
            int q = seed + i, side = (int) (hash(q, 1) * 5);
            double u = (hash(q, 2) - .5) * 2 * r, v = (hash(q, 3) - .5) * 2 * r;
            Vec3 n = side == 0 ? UP : side == 1 ? new Vec3(1, 0, 0) : side == 2 ? new Vec3(-1, 0, 0) : side == 3 ? new Vec3(0, 0, 1) : new Vec3(0, 0, -1);
            Vec3 p = at.add(side == 0 ? new Vec3(u, r, v) : n.x != 0 ? new Vec3(n.x * r, u, v) : new Vec3(u, v, n.z * r));
            falls(c, p, n.scale(.02 + .02 * hash(q, 4)).add(0, .01, 0), t - 6 * hash(q, 5), .05 * (1 - t / 21), FALLS, low, i % 4 == 0 ? pick(GREENS, q, 6) : mix(base, pick(LEAVES, q, 6), .5F), k, q);
        }
    }
}
