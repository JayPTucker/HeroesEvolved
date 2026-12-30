package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.GrowthModel;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combo.GroundZero;
import com.jayptucker.heroesevolved.regeneration.Growth;
import com.jayptucker.heroesevolved.regeneration.RegenGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Regeneration's things, drawn by five rules. It's all matter: blood, bone, char, plate, barbs, and bile, and each one hits in its own
 * way, so you can tell what they're made of from the blow. Blood goes back in more than it comes out. A strand of it between two people
 * is always one of them paying for the other. New skin is the only soft colour there is, and it means it's shut. And a heart is two
 * throws of drops off the ground, the second one smaller: never a trace, never a line drawn round it, never a cross, never gold light. What's grown on a body itself is
 * {@code client/GrowthLayer}'s, from the same boxes ({@link GrowthModel}).
 */
final class RegenArt {
    private static final float[] BLOOD = GrowthModel.BLOOD, BRIGHT = rgb(0xE0464C), CLOT = rgb(0x4A1016), LIFE = GrowthModel.SKIN, BONE = GrowthModel.BONE, CORE = BONE,
            CHAR = GrowthModel.CHAR, EMBER = GrowthModel.EMBER, FLAME = rgb(0xFFD070), BITTER = GrowthModel.BITTER, VENOM = GrowthModel.VENOM, BARB = GrowthModel.BARB, MEAT = GrowthModel.MEAT;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private RegenArt() {}

    // ---- What each thing's made of
    private static float out(float k) { k = clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static Vec3 toward(Canvas c, Vec3 p) { Vec3 d = c.camera().subtract(p); return d.lengthSqr() < 1e-6 ? UP : d.normalize(); }
    private static Vec3[] frame(Vec3 n) { return com.jayptucker.heroesevolved.invisibility.ForceGeometry.frame(n.lengthSqr() < 1e-6 ? UP : n.normalize()); }
    /** The growths a seed says it's made of. */
    private static List<Growth> of(int seed) { List<Growth> out = new ArrayList<>(); for (Growth g : Growth.ALL) if ((seed & 1 << g.ordinal()) != 0) out.add(g); return out; }
    private static float[] matter(int seed, int i) { List<Growth> k = of(seed); return k.isEmpty() ? BLOOD : GrowthModel.matter(k.get(i % k.size())); }
    private static void halo(Canvas c, Vec3 p, float r, float[] col, float a) { if (a > .02F && c.glow()) c.glow(p, r * 1.3F, col, a * lerp(c.daylight, .5F, .3F)); }
    private static void spot(Canvas c, Vec3 p, float r, float[] col, float a) { if (a > .02F && c.soft()) c.disc(p, toward(c, p), r, col, a, a * .85F); }

    /**
     * What a beat throws up, all the way round at {@code r}: heavy drops with a tail each, none of them the same size or quite
     * where the next one is, up and over and down again by the time {@code u} is 1. Never a line drawn round something.
     */
    private static void crown(Canvas c, Vec3 at, Vec3 axis, float r, float u, float alpha, int seed, float[] col) {
        if (c.solid() || u <= 0 || u >= 1 || alpha < .02F) return;
        Vec3[] b = frame(axis);
        int n = clamp(Math.round(7 + r * 5), 7, 30);
        if (minimal()) n = (n + 1) / 2;
        float gone = 1 - smooth(.55F, 1, u), high = Math.min(.55F, .12F + r * .12F);
        for (int i = 0; i < n; i++) {
            float g = (i + .8F * hash(seed, i)) / n * TWO_PI, far = r * (.78F + .34F * hash(seed, i + 40)), up = high * (.35F + .65F * hash(seed, i + 80)) * sin(u * PI);
            float fat = (.035F + .05F * hash(seed, i + 120)) * Math.min(1.3F, .6F + r * .25F);
            Vec3 way = b[0].scale(cos(g)).add(b[1].scale(sin(g))), head = at.add(way.scale(far)).add(axis.scale(up));
            Vec3 tail = head.subtract(way.scale(fat * 5 * (1 - u))).subtract(axis.scale(high * .7 * (1 - 2 * u)));
            if (c.soft()) { c.line(tail, head, fat * 1.5F, col, 0, alpha * gone); c.disc(head, toward(c, head), fat, col, alpha * gone, alpha * gone * .85F); }
            else if (i % 3 == 0) c.glow(head, fat * 1.6F, BRIGHT, alpha * gone * .3F);
        }
    }
    /** Something's cracked, across the way it was hit: bone-white, kinked, and no two of them as long. */
    private static void fracture(Canvas c, Vec3 p, Vec3 axis, float r, float t, float alpha, int seed) {
        if (c.solid() || alpha < .02F) return;
        Vec3[] b = frame(axis);
        float u = out(t / 4);
        for (int i = 0; i < 7; i++) {
            float g = (i + .7F * hash(seed, i)) / 7 * TWO_PI, l = r * (.55F + .6F * hash(seed, i + 9)) * u;
            Vec3[] q = new Vec3[5]; float[] w = new float[5], al = new float[5];
            for (int j = 0; j < 5; j++) {
                float k = j / 4F, off = j == 0 || j == 4 ? 0 : (hash(seed + i * 5, j) - .5F) * .5F;
                q[j] = p.add(b[0].scale(cos(g + off) * l * k)).add(b[1].scale(sin(g + off) * l * k));
                w[j] = (.13F * (1 - k) + .012F) * r * (c.glow() ? .6F : 1); al[j] = alpha * (c.glow() ? .22F : .95F);
            }
            c.ribbon(q, w, i % 3 == 2 ? BLOOD : BONE, al);
        }
    }

    /** Two of them over the ground, the second one after the first and smaller: a heart. */
    private static void thump(Canvas c, Vec3 at, float t, float reach, float[] col) {
        if (c.solid()) return;
        for (int i = 0; i < 2; i++) {
            float u = (t - i * 6) / 14;
            if (u <= 0 || u >= 1) continue;
            float r = reach * (i == 0 ? 1 : .72F) * out(u), a = 1 - u;
            if (c.soft()) c.ring(at.add(0, .06, 0), UP, r, .08F + .3F * a, 0, TWO_PI, col, .6F * a);
            crown(c, at.add(0, .08, 0), UP, r, u, .9F, i * 31 + 5, col);
        }
    }
    /** Pieces of something thrown out along {@code way}, tumbling, and lying where they land until they're gone. */
    private static void chips(Canvas c, Vec3 p, Vec3 way, float t, float life, int seed, int kinds, int n, float speed, float size, double floor) {
        if (!c.solid() || t < 0 || t > life) return;
        Vec3[] b = frame(way);
        Vec3 d = way.lengthSqr() < 1e-6 ? UP : way.normalize();
        if (minimal()) n = (n + 1) / 2;
        for (int i = 0; i < n; i++) {
            float g = hash(seed, i) * TWO_PI, w = .25F + .75F * hash(seed, i + 30), s = size * (.6F + .8F * hash(seed, i + 60)) * (1 - smooth(life * .6F, life, t));
            Vec3 v = d.scale(.5 + .7 * hash(seed, i + 90)).add(b[0].scale(cos(g) * w)).add(b[1].scale(sin(g) * w)).scale(speed);
            double y = p.y + v.y * t + .05 * t - .013 * t * t;
            boolean down = y < floor + s * .5;
            float spin = down ? 0 : t * (.2F + .3F * hash(seed, i + 120));
            c.box(new Vec3(p.x + v.x * Math.min(t, 14), Math.max(floor + s * .5, y), p.z + v.z * Math.min(t, 14)), s, s * .6F, s * .8F, i + spin, down ? 0 : i * 2 + spin, 0, matter(kinds, i), 1);
        }
    }
    /** Fire standing on {@code p}, in cubes. */
    private static void flame(Canvas c, Vec3 p, float high, float wide, float a, int seed) {
        if (a < .03F) return;
        float t = c.time();
        if (c.solid()) for (int i = 0; i < 9; i++) {
            float u = frac(t * .06F + hash(seed, i)), r = (1 - u) * a, h = .1F * r * high + .012F;
            c.box(p.add((hash(seed, i + 20) - .5) * wide * (1 - .6 * u), high * u, (hash(seed, i + 40) - .5) * wide * (1 - .6 * u)), h, h * 1.3F, h, i + t * .04F, 0, 0, u < .3F ? FLAME : i % 2 == 0 ? rgb(0xE8541E) : rgb(0xFF9A3A), 1);
        }
        halo(c, p.add(0, high * .4, 0), .7F * high, EMBER, .7F * a);
    }
    /** One lands. What it does to them is what it was made of; made of nothing yet, it's knuckles, and less bone. */
    private static void blow(Canvas c, Vec3 p, Vec3 way, float t, int seed, float r) {
        List<Growth> kinds = of(seed);
        Vec3 d = way.lengthSqr() < 1e-6 ? UP : way.normalize();
        Vec3[] b = frame(d);
        float a = 1 - smooth(8, 16, t);
        if (t < 5) halo(c, p, .55F * r, kinds.isEmpty() ? BONE : GrowthModel.colour(kinds.getFirst()), 1 - t / 5);
        if (kinds.isEmpty() || kinds.contains(Growth.BONE)) {
            // Something broke, and not all of it was theirs.
            fracture(c, p, d, r, t, 1 - smooth(3, 11, t), seed + (int) (p.x * 31));
            chips(c, p, d, t, 16, seed + 5, 1 << Growth.BONE.ordinal(), kinds.isEmpty() ? 5 : 11, .16F * r, .055F * r, p.y - 1.1);
        }
        for (Growth k : kinds) switch (k) {
            case CHAR -> {
                flame(c, p.add(0, -.3, 0), 1.1F * r, .8F * r, 1 - smooth(4, 16, t), seed);
                for (int i = 0; i < 10; i++) spot(c, p.add(d.scale(t * (.06 + .06 * hash(seed, i)))).add(b[0].scale(t * .13 * (hash(seed, i + 9) - .5))).add(0, .06 * t * hash(seed, i + 18) - .005 * t * t, 0), .05F * r, EMBER, a);
            }
            case PLATE -> {
                // Three cuts, side by side, and it's their blood in them.
                if (!c.solid()) for (int j = -1; j < 2; j++) {
                    float u = out((t - j) / 5), f = 1 - smooth(5, 12, t);
                    if (u <= 0 || f <= 0) continue;
                    Vec3[] q = new Vec3[9]; float[] w = new float[9], al = new float[9];
                    for (int i = 0; i < 9; i++) {
                        float g = lerp(i / 8F * u, -.9F, .9F) + .25F;
                        q[i] = p.add(d.scale(.12 * j + .3 * cos(g) * r)).add(b[0].scale((sin(g) * .95 + .22 * j) * r)).add(b[1].scale(sin(g * 1.4F) * .6 * r));
                        w[i] = .1F * r * sin(i / 8F * PI) + .004F; al[i] = f * (c.glow() ? .3F : 1);
                    }
                    c.ribbon(q, w, mix(BONE, BLOOD, .3F), al);
                }
                bleed(c, p, d, t, 6, seed);
            }
            case BARBS -> {
                if (c.solid() && t < 12) for (int i = 0; i < 9; i++) {
                    float g = i / 9F * TWO_PI, go = .1F + .12F * Math.min(t, 5);
                    Vec3 v = d.add(b[0].scale(cos(g) * .8)).add(b[1].scale(sin(g) * .8)).normalize(), q = p.add(v.scale(go * r));
                    c.shard(q, q.add(v.scale(.34 * r)), .035F * r * (1 - smooth(8, 12, t)), 4, i, i % 2 == 0 ? BONE : BARB, 1);
                }
            }
            case BITTER -> { for (int i = 0; i < 14; i++) {
                float g = hash(seed, i + 3) * TWO_PI, u = out(t / 13);
                spot(c, p.add(b[0].scale(cos(g) * .75 * u * r)).add(b[1].scale(sin(g) * .75 * u * r)).add(d.scale(.5 * hash(seed, i + 33) * u)), (.05F + .07F * hash(seed, i + 50)) * r, i % 3 == 0 ? VENOM : BITTER, .8F * a);
            } }
            default -> { }
        }
    }
    /** Heavy drops out of a wound; there aren't many, and they land. */
    private static void bleed(Canvas c, Vec3 p, Vec3 way, float t, int n, int seed) {
        if (!c.soft() || t < 0 || t > 20) return;
        for (int i = 0; i < n; i++) {
            Vec3 v = way.scale(.05 + .07 * hash(seed, i)).add(.05 * (hash(seed, i + 11) - .5), .05 + .05 * hash(seed, i + 22), .05 * (hash(seed, i + 33) - .5));
            spot(c, p.add(v.scale(t)).add(0, -.0095 * t * t, 0), .045F, BLOOD, 1 - smooth(12, 20, t));
        }
    }
    /** What's grown, on somebody it isn't {@code client/GrowthLayer}'s to draw it on: standing there, arms at their sides. */
    private static void grown(Canvas c, Vec3 feet, float yaw, float high, int seed, float a, Growth.Part... parts) {
        List<Growth> kinds = of(seed);
        if (!c.solid() || kinds.isEmpty() || a < .03F) return;
        float px = high / 32, t = c.time(), fx = -sin(yaw * DEG_TO_RAD), fz = cos(yaw * DEG_TO_RAD);
        double[][] corner = new double[8][3];
        for (int n = 0; n < parts.length; n++) {
            Growth.Part part = parts[n];
            boolean trunk = part == Growth.Part.BODY;
            float side = part == Growth.Part.LEFT_ARM || part == Growth.Part.LEFT_LEG ? -1 : 1;
            float ox = (part.arm() ? 6 : part.leg() ? 2 : 0) * side, oy = part.leg() ? 6 : 18;
            GrowthModel.growth((x, y, z, w, h, l, turn, col, lit) -> {
                for (int i = 0; i < 8; i++) {
                    float u = (i & 1) == 0 ? -w : w, v = (i & 2) == 0 ? -h : h, q = (i & 4) == 0 ? -l : l, dx = u, dy = v, dz = q;
                    if (turn != null) { dx = turn[0] * u + turn[3] * v + turn[6] * q; dy = turn[1] * u + turn[4] * v + turn[7] * q; dz = turn[2] * u + turn[5] * v + turn[8] * q; }
                    // Forward along the way they face; to the side, their own right.
                    float ahead = (x + dx) * px, right = (side * (z + dz) + ox) * px;
                    corner[i][0] = feet.x + fx * ahead - fz * right; corner[i][1] = feet.y + (oy + y + dy) * px; corner[i][2] = feet.z + fz * ahead + fx * right;
                }
                c.hull(corner, col, 1);
            }, kinds.get(n % kinds.size()), trunk, 2, 6, trunk ? 4 : 2, a, 1.15F, t);
        }
    }
    private static float facing(Entity e, float partial) { return e instanceof LivingEntity b ? rotLerp(partial, b.yBodyRotO, b.yBodyRot) : e.getYRot(); }
    /** An arm that isn't on anybody: skin, a red end, and the bone in it. */
    private static void arm(Canvas c, Vec3 at, float yaw, float pitch, float a) {
        if (!c.solid() || a < .03F) return;
        Vec3 along = new Vec3(-sin(yaw) * cos(pitch), -sin(pitch), cos(yaw) * cos(pitch));
        c.box(at, .11F * a, .11F * a, .32F * a, -yaw, pitch, 0, rgb(0xD9A488), 1);
        c.box(at.add(along.scale(.18 * a)), .115F * a, .115F * a, .05F * a, -yaw, pitch, 0, rgb(0xC48E74), 1);
        c.box(at.add(along.scale(-.34 * a)), .095F * a, .095F * a, .025F * a, -yaw, pitch, 0, BLOOD, 1);
        c.box(at.add(along.scale(-.42 * a)), .035F * a, .035F * a, .08F * a, -yaw, pitch, 0, BONE, 1);
    }
    /** Blood along the ground and up into a body again, and new skin where it went. */
    private static void knit(Canvas c, Vec3 feet, float size, float t, int seed, float of) {
        Vec3 chest = feet.add(0, 1.1 * size, 0);
        int n = Math.round((minimal() ? 7 : 14) * of);
        for (int i = 0; i < n; i++) {
            float u = clamp((t - 5 * hash(seed, i)) / 8, 0, 1);
            if (u <= 0 || u >= 1) continue;
            float g = hash(seed, i + 20) * TWO_PI, r = 1.1F * size * (1 - u * u);
            Vec3 q = chest.add(cos(g) * r, (hash(seed, i + 40) - .6) * r, sin(g) * r), was = chest.add(cos(g) * r * 1.2, (hash(seed, i + 40) - .6) * r * 1.2, sin(g) * r * 1.2);
            spot(c, q, .055F * size, BLOOD, 1);
            if (c.soft()) c.line(was, q, .05F * size, BLOOD, 0, .8F);
        }
        // The new skin comes in from the feet up, a bit at a time.
        float up = (t - 6) / 11;
        if (up > 0 && up < 1 && c.solid()) for (int i = 0; i < 18; i++) {
            float own = up * 1.5F - .5F * hash(seed, i + 70), k = sin(clamp((own - i / 18F) * 3, 0, 1) * PI), g = i * 2.4F;
            if (k > .05F) c.box(feet.add(cos(g) * .3 * size, (.12 + 1.6 * i / 18F) * size, sin(g) * .3 * size), .02F * size, .1F * k * size, .09F * k * size, -g, 0, 0, i % 4 == 0 ? BONE : LIFE, 1);
        }
    }

    /** When the heart of somebody who's waking goes: slow, and then not. */
    private static final int[] WAKES = {2, 17, 28, 36, 42, 46};
    /** Everything they've lost is still theirs. It runs out over the ground from under them in roots, and then it turns round: up out of the ground, and home, a beat at a time. */
    private static void waking(Canvas c, Active a, Entity on, float t, float life) {
        if (on == null) return;
        boolean own = a.scale() > .9F;
        Vec3 feet = on.getPosition(c.partial), chest = chest(on, c.partial);
        float size = own ? 1 : .6F, full = smooth(0, life, t), dry = 1 - smooth(life - 8, life, t);
        if (!own) { Vec3 from = a.target().add(0, 1.1, 0); float k = smooth(2, 12, t) * smooth(0, 3, life - t); strand(c, from, chest, t * .05F, .09F + .05F * full, k, .5F); drops(c, from, chest, t * .05F, 6, .09F, k, .5F); }
        int n = own ? 11 : 6;
        if (!c.solid()) for (int i = 0; i < n; i++) {
            float g = (i + .6F * hash(31, i)) / n * TWO_PI, l = (2.1F + 2.3F * hash(32, i)) * size, shown = out((t - i * .6F) / (life * .6F)) * (.15F + .85F * dry);
            if (shown < .03F) continue;
            Vec3[] q = new Vec3[10]; float[] dark = new float[10], wet = new float[10], al = new float[10], lit = new float[10];
            for (int j = 0; j < 10; j++) {
                float u = j / 9F * shown, bend = (hash(33 + i, j / 3) - .5F) * .7F * u;
                q[j] = feet.add(cos(g + bend) * l * u, .045 + .003 * i, sin(g + bend) * l * u);
                float taper = 1 - j / 9F;
                dark[j] = (.05F + .2F * taper) * size; wet[j] = dark[j] * .55F; al[j] = .92F; lit[j] = c.glow() ? .1F : 1;
            }
            if (c.soft()) c.ribbon(q, dark, CLOT, al);
            c.ribbon(q, wet, c.glow() ? BRIGHT : BLOOD, lit);
            // What's in it, on its way home.
            for (int j = 0; j < 3; j++) { float u = 1 - frac(t * (.025F + .05F * full) + j / 3F + hash(34, i)); int k = Math.min(8, (int) (u * 9)); spot(c, q[k].lerp(q[k + 1], u * 9 - k).add(0, .04, 0), .065F * size, BRIGHT, smooth(4, 12, t)); }
        }
        // And up off the ground, and in.
        for (int i = 0; i < (own ? 20 : 8); i++) {
            float e = t - life * .22F - i * .9F, u = frac(e / 15);
            if (e < 0 || e > (int) ((life - life * .22F - i * .9F) / 15) * 15) continue;
            float g = i * 2.4F, r = (1.1F + 1.3F * hash(35, i)) * size;
            Vec3 low = feet.add(cos(g) * r, .05, sin(g) * r), p = path(low, chest, u), was = path(low, chest, Math.max(0, u - .12F));
            spot(c, p, (.05F + .05F * hash(36, i)) * size, i % 4 == 0 ? BRIGHT : BLOOD, smooth(0, .1F, u));
            if (c.soft()) c.line(was, p, .07F * size, BLOOD, 0, .85F);
        }
        for (int i = 0; i < WAKES.length; i++) {
            float e = t - WAKES[i];
            if (e <= 0) break;
            thump(c, feet, e, (1.1F + .4F * i) * size, BLOOD);
            knit(c, feet, on.getBbHeight() / 1.8F, e, 40 + i, .7F);
        }
    }
    /** Off the ground first, and then across. */
    private static Vec3 path(Vec3 low, Vec3 in, float u) { float over = u * u * u; return new Vec3(lerp(over, low.x, in.x), lerp(1 - (1 - u) * (1 - u), low.y, in.y), lerp(over, low.z, in.z)); }

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        float life = a.piece().ticks, size = a.scale();
        int seed = a.seed();
        Vec3 feet = bound == null ? at : bound.getPosition(c.partial);
        switch (a.piece()) {
            case REGEN_STREAM -> {
                // It goes across, and the end of it that's left catches up.
                float takes = Math.max(1, size), head = clamp(t / takes, 0, 1), tail = smooth(takes * .6F, takes + 5, t);
                Vec3 to = bound == null ? end : chest(bound, c.partial);
                if (tail >= 1) return;
                double sag = .1 + .05 * at.distanceTo(to);
                float w = .07F;
                Vec3[] q = new Vec3[19]; float[] wide = new float[19], al = new float[19];
                for (int i = 0; i < 19; i++) { float u = lerp(i / 18F, tail, head); q[i] = at.lerp(to, u).add(0, -sag * 4 * u * (1 - u), 0); wide[i] = w * (.75F + .4F * sin(i * .9F - t * .5F)) * (c.glow() ? 1.6F : 1); al[i] = c.glow() ? .18F : 1; }
                if (!c.solid()) c.ribbon(q, wide, BLOOD, al);
                for (int i = 0; i < 4; i++) { float u = lerp(frac(t * .09F + i / 4F), tail, head); spot(c, at.lerp(to, u).add(0, -sag * 4 * u * (1 - u), 0), w * 1.25F, i == 0 ? BRIGHT : BLOOD, 1); }
                if (t >= takes) spot(c, to, .16F * (1 - tail), LIFE, .8F * (1 - tail));
            }
            case REGEN_FAN -> fan(c, at, end.subtract(at), t, seed, size);
            case REGEN_CPR -> {
                float high = Math.max(.6F, size);
                Vec3 on = feet.add(0, .35, 0);
                thump(c, feet, t, .9F + .2F * high, BLOOD);
                for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI, u = 1 - out(t / 8); if (u > 0 && t < 10) spot(c, on.add(cos(g) * u, .2 * u, sin(g) * u), .05F, BLOOD, 1); }
            }
            case REGEN_BLOW -> blow(c, at, end.subtract(at), t, seed, size);
            case REGEN_STUCK -> {
                if (!c.solid() || bound == null) return;
                float yaw = facing(bound, c.partial) * DEG_TO_RAD, s = Math.min(1, t / 1.5F) * (1 - smooth(life - 8, life, t));
                for (int i = 0; i < 7; i++) {
                    float g = yaw + i * 2.4F, wide = bound.getBbWidth() * .42F;
                    Vec3 out = new Vec3(cos(g), .3 + .4 * hash(seed, i), sin(g)).normalize(), p = feet.add(cos(g) * wide, size * (.35 + .5 * hash(seed + 7, i)), sin(g) * wide);
                    c.shard(p, p.add(out.scale(.3 * s)), .035F, 4, i, i % 2 == 0 ? BONE : BARB, 1);
                }
            }
            case REGEN_THUMP -> thump(c, feet, t, size, BLOOD);
            case REGEN_WAKING -> waking(c, a, bound, t, life);
            case REGEN_KNIT -> knit(c, feet, size, t, a.entity(), Math.max(.6F, size));
            case REGEN_THROWN -> {
                float u = t / Math.max(1, size);
                double high = Math.min(.5, .04 * at.distanceTo(end));
                if (u <= 1) {
                    Vec3 p = RegenGeometry.along(at, end, u, high), was = RegenGeometry.along(at, end, u - .12F, high);
                    if (c.solid()) for (int i = 0; i < 4; i++) c.box(p.add((hash(seed, i) - .5) * .16, (hash(seed, i + 4) - .5) * .16, (hash(seed, i + 8) - .5) * .16), .09F, .06F, .12F, i + t * .7F, t * .9F + i, 0, matter(seed, i), 1);
                    if (!c.solid()) c.line(was, p, .09F, BLOOD, 0, c.glow() ? .3F : .8F);
                    if (of(seed).contains(Growth.CHAR)) flame(c, p.add(0, -.1, 0), .5F, .2F, 1, seed);
                } else blow(c, end, end.subtract(at).multiply(1, 0, 1).add(0, .2, 0), t - size, seed, .9F);
            }
            case REGEN_SLAM -> slam(c, at, t, size, seed);
            case REGEN_TORN -> { Vec3 way = end.subtract(at); chips(c, at, way.lengthSqr() < 1e-4 ? UP.scale(.2) : way, t, life, a.entity() * 7 + seed + (int) (at.x * 31), seed, seed == 0 ? 6 : 8, way.lengthSqr() < 1e-4 ? .03F : .09F, .05F * Math.max(.7F, size), ground(at)); if (seed == 0) bleed(c, at, way, t, 6, 3); }
            case REGEN_OUT -> {
                Vec3 mid = chest(bound == null ? null : bound, c.partial, at.add(0, 1.1, 0));
                int n = clamp(Math.round(size), 5, 14);
                for (int i = 0; i < n; i++) {
                    float g = i * 2.4F, e = t - 3 - i % 3;
                    Vec3 v = new Vec3(cos(g), .35 + .5 * hash(n, i), sin(g)).normalize();
                    if (e < 0) continue;
                    Vec3 p = mid.add(v.scale(.25 + .17 * e)).add(0, -.012 * e * e, 0);
                    if (c.solid()) c.shard(p, p.add(v.scale(.4 * (1 - smooth(10, 17, e)))), .03F, 4, 0, i % 3 == 0 ? BONE : BARB, 1);
                    if (e < 9) spot(c, mid.add(v.scale(.2 + .2 * e)).add(0, -.02 * e * e, 0), .05F, i % 2 == 0 ? VENOM : BLOOD, 1 - e / 9);
                }
                crown(c, mid, UP, .4F + .8F * out((t - 2) / 7), (t - 2) / 9, .9F, n, BLOOD);
            }
            case REGEN_LENT -> {
                if (bound == null || SetPieceClient.superseded(a, Piece.REGEN_LENT, 0)) return;
                float left = size * 20 - t;
                if (left < 0) return;
                grown(c, feet, facing(bound, c.partial), bound.getBbHeight(), seed, out(t / 8) * smooth(0, 5, left), Growth.Part.RIGHT_ARM, Growth.Part.BODY, Growth.Part.LEFT_ARM);
                if (of(seed).contains(Growth.CHAR)) halo(c, chest(bound, c.partial), .3F, EMBER, .5F * smooth(0, 5, left));
            }
            case REGEN_RAIN -> {
                double fall = at.y - end.y;
                int n = minimal() ? 30 : 70;
                for (int i = 0; i < n; i++) {
                    float g = hash(seed, i) * TWO_PI, r = size * sqrt(hash(seed, i + 100)), e = t - 5 * hash(seed, i + 200);
                    if (e < 0) continue;
                    double y = at.y - Math.min(fall, .35 * e + .06 * e * e), x = at.x + cos(g) * r * Math.min(1, .35 + e * .13), z = at.z + sin(g) * r * Math.min(1, .35 + e * .13);
                    if (y > end.y + .03) { if (c.soft()) c.line(new Vec3(x, y + .35, z), new Vec3(x, y, z), .045F, BLOOD, 0, .95F); }
                    else if (c.soft()) c.disc(new Vec3(x, end.y + .03, z), UP, .13F, BLOOD, .8F * (1 - smooth(10, 20, t)), .3F * (1 - smooth(10, 20, t)));
                }
            }
            case REGEN_LIMB -> {
                if (SetPieceClient.superseded(a, Piece.REGEN_LIMB, 0) && a.scale() > .1F) return;
                float left = size * 20 - t;
                if (left <= 0) return;
                Vec3 way = a.facing();
                float s = Math.min(1, smooth(0, 6, left)), yaw = (float) Math.atan2(-way.x, way.z);
                arm(c, at.add(0, .11 + (t < 5 ? .5 * (1 - t / 5) : 0), 0), yaw, t < 5 ? .6F * (1 - t / 5) : 0, s);
                // The fingers haven't been told.
                if (c.solid()) for (int i = -1; i < 2; i++) { Vec3 tip = at.add(way.scale(.36)).add(way.z * i * .07, .1 + .05 * Math.max(0, sin(t * .35F + i)), -way.x * i * .07); c.box(tip, .028F * s, .03F * s, .07F * s, -yaw, .3F * sin(t * .35F + i), 0, rgb(0xD9A488), 1); }
            }
            case REGEN_ARM -> {
                float flies = Math.max(1, size), u = t / flies, home = (t - flies) / flies;
                boolean back = seed != 0;
                if (u > 1 && (!back || home > 1)) { if (!back && t < flies + 14) arm(c, end.add(0, -.0, 0), t, .1F, 1 - smooth(flies + 8, flies + 14, t)); return; }
                Vec3 p = u <= 1 ? RegenGeometry.along(at, end, u, 1) : RegenGeometry.along(end, at, home, 1.4);
                arm(c, p, t * .5F, t * .8F, 1);
                if (t < 8) bleed(c, at, end.subtract(at).normalize(), t, 6, 9);
            }
            case REGEN_PLANT -> {
                float left = size * 20 - t, k = out(t / 5) * smooth(0, 6, left);
                if (left < 0) return;
                Vec3 way = a.facing(), side = new Vec3(way.z, 0, -way.x);
                if (c.solid()) for (int s = -1; s < 2; s += 2) for (int i = 0; i < 4; i++) {
                    // Bone, out of the heels and into it.
                    float g = (i - 1.5F) * .7F;
                    Vec3 from = feet.add(side.scale(s * .2)).add(way.scale(-.12)), dir = way.scale(-cos(g)).add(side.scale(sin(g))).add(0, -.35, 0);
                    c.shard(from.add(0, .28, 0), from.add(0, .2, 0).add(dir.scale(.55 * k)), .06F * k, 4, i, BONE, 1);
                }
                if (c.soft()) for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI + .3F; gash(c, feet.add(0, .04, 0), feet.add(cos(g) * .9 * k, .04, sin(g) * .9 * k), i, .06F, .8F * k); }
            }
            case REGEN_BOND -> {
                if (bound == null || SetPieceClient.superseded(a, Piece.REGEN_BOND, 0)) return;
                Entity whose = c.level.getEntity(seed);
                float left = size * 20 - t;
                if (whose == null || left < 0) return;
                Vec3 from = chest(whose, c.partial), to = chest(bound, c.partial);
                float beat = Math.max(0, 1 - Math.floorMod(c.tick(), 20) / 5F), k = size > 2 ? out(t / 6) : 1, f = smooth(0, 5, left);
                strand(c, from, from.lerp(to, k), c.time() * .02F, .035F + .02F * beat, .85F * f, .15F + .03F * (float) from.distanceTo(to));
                // It runs from them to whoever's paying.
                drops(c, to, from, c.time() * .03F, 3, .055F, f * k, .15F + .03F * (float) from.distanceTo(to));
            }
            case REGEN_HUSK -> {
                float left = size * 20 - t;
                if (bound == null || left < 0) return;
                grown(c, feet, facing(bound, c.partial), bound.getBbHeight(), seed, 1, Growth.Part.RIGHT_ARM, Growth.Part.BODY, Growth.Part.LEFT_ARM, Growth.Part.RIGHT_LEG, Growth.Part.LEFT_LEG);
                // It's a skin. There's a seam up the back of it, and nobody in there.
                float yaw = facing(bound, c.partial) * DEG_TO_RAD;
                Vec3 back = feet.add(sin(yaw) * .17, 0, -cos(yaw) * .17), side = new Vec3(cos(yaw), 0, sin(yaw));
                if (c.solid()) for (int i = 0; i < 6; i++) for (int s = -1; s < 2; s += 2) c.box(back.add(side.scale(s * (.05 + .02 * sin(i)))).add(0, .75 + i * .13, 0), .035F, .07F, .03F, -yaw, .3F * s, 0, i % 2 == 0 ? LIFE : MEAT, 1);
                if (t < 12) chips(c, feet.add(0, 1, 0), UP, t, 12, seed + 4, seed, 6, .05F, .05F, feet.y);
            }
            case REGEN_BURST -> {
                Vec3 mid = at.add(0, 1.1, 0);
                List<Growth> kinds = of(seed);
                float u = out(t / 8);
                chips(c, mid, UP.scale(.12), t, life, seed + 11, seed, minimal() ? 14 : 34, .075F * Math.min(size, 5) + .05F, .1F, at.y);
                if (t < 6) halo(c, mid, .5F + .2F * size, kinds.isEmpty() ? BONE : GrowthModel.colour(kinds.getFirst()), 1 - t / 6);
                if (c.soft() && t < 14) c.ring(at.add(0, .06, 0), UP, size * u, .6F * (1 - t / 14), 0, TWO_PI, rgb(0x9A8E7E), .5F * (1 - t / 14));
                for (int i = 0; i < 9; i++) { float g = (i + .6F * hash(11, i)) / 9 * TWO_PI, l = size * (.5F + .5F * hash(12, i)) * u; gash(c, at.add(cos(g) * .3, .05, sin(g) * .3), at.add(cos(g) * l, .05, sin(g) * l), i, .1F, 1 - smooth(14, 26, t)); }
                for (int i = 0; i < 8 && t < 14; i++) { float g = i / 8F * TWO_PI; Vec3 way = new Vec3(cos(g), .25, sin(g)); bleed(c, mid, way.scale(1.5), t, 2, i); }
                for (Growth k : kinds) {
                    if (k == Growth.CHAR) for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI; flame(c, at.add(cos(g) * size * .6 * u, 0, sin(g) * size * .6 * u), .8F, .5F, 1 - smooth(6, 18, t), i); }
                    if (k == Growth.BITTER) for (int i = 0; i < 26; i++) {
                        float g = i * 2.4F + hash(6, i), far = size * u * (.35F + .5F * hash(7, i)), up = .5F + .9F * hash(5, i) - .004F * t * t;
                        if (up > .02F) spot(c, at.add(cos(g) * far, up, sin(g) * far), .05F + .07F * hash(8, i), i % 3 == 0 ? VENOM : BITTER, .8F * (1 - smooth(6, 16, t)));
                    }
                    if (k == Growth.BARBS && c.solid()) for (int i = 0; i < 14 && t < 14; i++) { float g = i / 14F * TWO_PI; Vec3 way = new Vec3(cos(g), .12, sin(g)), p = mid.add(way.scale(.4 + size * .8 * u)); c.shard(p, p.add(way.scale(.45 * (1 - smooth(9, 14, t)))), .04F, 4, i, i % 2 == 0 ? BONE : BARB, 1); }
                }
            }
            default -> { }
        }
    }

    private static double ground(Vec3 at) { return Math.floor(at.y - .3); }
    private static Vec3 chest(Entity e, float partial, Vec3 otherwise) { return e == null ? otherwise : chest(e, partial); }

    /** Down on it: the ground breaks from the middle out, and what they're made of is in the cracks. */
    private static void slam(Canvas c, Vec3 at, float t, float r, int seed) {
        float u = out(t / 5), f = 1 - smooth(16, 28, t);
        int n = Math.max(6, Math.round(r * 2.6F));
        List<Growth> kinds = of(seed);
        for (int i = 0; i < n; i++) {
            float g = i / (float) n * TWO_PI + .4F * hash(i, 3), l = r * (.65F + .35F * hash(i, 5)) * u;
            Vec3 tip = at.add(cos(g) * l, .05, sin(g) * l);
            gash(c, at.add(cos(g) * .2, .05, sin(g) * .2), tip, i, .1F, f);
            if (kinds.contains(Growth.CHAR) && c.glow()) c.line(at.add(0, .06, 0), tip, .07F, EMBER, .7F * f, 0);
            // Bone comes up through it, all the way round.
            if (c.solid() && kinds.contains(Growth.BONE)) { float h = (.3F + .3F * hash(i, 8)) * out((t - 1) / 4) * (1 - smooth(18, 27, t)) * Math.min(1.4F, .5F + r * .14F); Vec3 b = at.add(cos(g) * l * .8, 0, sin(g) * l * .8); if (h > .03F) c.shard(b, b.add(cos(g) * h * .5, h, sin(g) * h * .5), .09F, 4, i, BONE, 1); }
        }
        if (c.soft() && t < 12) c.ring(at.add(0, .06, 0), UP, r * out(t / 10), .5F * (1 - t / 12), 0, TWO_PI, rgb(0x9A8E7E), .55F * (1 - t / 12));
        chips(c, at.add(0, .15, 0), UP.scale(.5), t, 24, 17, seed == 0 ? 1 << Growth.BONE.ordinal() : seed, 8 + Math.round(r * 2), .1F + .012F * r, .07F, at.y);
        if (kinds.contains(Growth.PLATE) && c.solid()) for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI + .5F, h = .45F * out(t / 4) * (1 - smooth(16, 24, t)); if (h > .03F) c.box(at.add(cos(g) * r * .45, h * .5, sin(g) * r * .45), .22F, h, .05F, -g, .4F, 0, GrowthModel.PLATE, 1); }
        if (kinds.contains(Growth.BITTER)) for (int i = 0; i < 10; i++) { float g = i / 10F * TWO_PI; spot(c, at.add(cos(g) * r * .6 * u, .3 + .3 * hash(i, 2), sin(g) * r * .6 * u), .3F, i % 2 == 0 ? BITTER : VENOM, .4F * (1 - smooth(5, 20, t))); }
    }

    /** Bloodletting: a fan of blood flung from the palm, arcing and falling, splashing where it lands. */
    private static void fan(Canvas c, Vec3 from, Vec3 dir, float t, int seed) { fan(c, from, dir, t, seed, 1); }
    /** A handful of it, thrown. Under 1 it's {@code tight}: straight in their eyes, and there at once. */
    private static void fan(Canvas c, Vec3 from, Vec3 dir, float t, int seed, float tight) {
        Vec3 d = dir.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = d.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        float reach = (float) dir.length();
        int count = minimal() ? 9 : 18;
        boolean straight = tight < 1;
        double up = straight ? .12 : .6, down = straight ? .12 : 1.6;
        float travel = clamp(t / (straight ? 2.5F : 7), 0, 1);
        for (int i = 0; i < count; i++) {
            float spread = (i / (float) (count - 1) - 0.5F) * (straight ? .3F : 1.2F) + (hash(seed, i) - 0.5F) * 0.15F;
            float far = reach * (straight ? .85F + .15F * hash(seed, i + 40) : .55F + .45F * hash(seed, i + 40));
            Vec3 aim = d.add(side.scale(spread)).normalize();
            float k = travel;
            Vec3 p = from.add(aim.scale(far * k)).add(0, up * k - down * k * k, 0);
            Vec3 tail = from.add(aim.scale(far * Math.max(0, k - 0.15F))).add(0, up * (k - .15) - down * (k - .15) * (k - .15), 0);
            float alpha = fade(t, 16, 0.5F, 6);
            if (c.soft()) c.line(tail, p, 0.06F, BLOOD, alpha * 0.5F, alpha);
            if (c.glow()) c.glow(p, 0.06F, BRIGHT, alpha * 0.5F);
            if (travel >= 1 && c.soft()) {
                // A splash where it lands.
                Vec3 land = from.add(aim.scale(far)).add(0, -1.0, 0);
                c.disc(land, UP, 0.15F + 0.1F * hash(seed, i + 70), CLOT, alpha * 0.7F, alpha * 0.2F);
            }
        }
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** A ribbon of blood from one point to another, sagging by {@code sag} and wavering, with a wet glowing line along it. */
    static void strand(Canvas c, Vec3 from, Vec3 to, float phase, float width, float alpha, float sag) {
        if (alpha < 0.01F) return;
        int n = 24;
        Vec3[] pts = new Vec3[n + 1];
        Vec3 dir = to.subtract(from);
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, bend = 4 * u * (1 - u);
            pts[i] = from.add(dir.scale(u)).add(0, -sag * bend, 0).add(side.scale(0.05 * bend * sin(u * 12 + phase * 6)));
        }
        // Each point fades near the camera, so a stream passing the viewer doesn't fill the screen.
        float[] w = new float[n + 1], wet = new float[n + 1], body = new float[n + 1], shine = new float[n + 1];
        Vec3 eye = c.camera();
        for (int i = 0; i <= n; i++) {
            float near = (float) clamp((pts[i].distanceTo(eye) - 1.2) / 2.4, 0, 1);
            w[i] = width; wet[i] = width * 0.3F; body[i] = alpha * near; shine[i] = alpha * 0.6F * near;
        }
        if (c.soft()) c.ribbon(pts, w, BLOOD, body);
        if (c.glow()) c.ribbon(pts, wet, BRIGHT, shine);
    }

    /** Beads of blood moving along a sagging line; {@code phase} slides them. */
    static void drops(Canvas c, Vec3 from, Vec3 to, float phase, int count, float size, float alpha, float sag) {
        if (alpha < 0.01F) return;
        Vec3 dir = to.subtract(from);
        for (int i = 0; i < count; i++) {
            float u = frac(phase + i / (float) count), bend = 4 * u * (1 - u);
            Vec3 p = from.add(dir.scale(u)).add(0, -sag * bend, 0);
            if (c.soft()) c.disc(p, c.camera().subtract(p), size, BLOOD, alpha, alpha * 0.5F);
            if (c.glow()) c.glow(p, size * 0.6F, BRIGHT, alpha * 0.4F);
        }
    }

    /** A dark, jagged split in the ground (soft pass, normal blending, so it stays dark). */
    static void gash(Canvas c, Vec3 from, Vec3 to, int seed, float width, float alpha) {
        if (!c.soft() || alpha < 0.01F) return;
        Vec3 d = to.subtract(from), side = d.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 last = from;
        for (int i = 1; i <= 5; i++) {
            float u = i / 5F, kink = i == 5 ? 0 : (hash(seed, i) - 0.5F) * 0.35F * (float) d.length() / 2;
            Vec3 next = from.add(d.scale(u)).add(side.scale(kink));
            c.line(last, next, width * (1.2F - u * 0.7F), CLOT, alpha, alpha);
            last = next;
        }
    }

    /** A heart, across {@code axis}: what it throws off jumps twice (lub-dub) and falls back, the second less than the first. */
    static void beat(Canvas c, Vec3 at, Vec3 axis, float radius, float t, float alpha) {
        if (alpha < 0.01F || t < 0) return;
        for (int i = 0; i < 2; i++) {
            float k = clamp((t - i * 4) / 15, 0, 1);
            if (k <= 0 || k >= 1) continue;
            float r = radius * (i == 0 ? 1 : .7F) * out(k);
            if (c.soft() && radius > 1) c.ring(at, axis, r, .06F + .1F * radius * (1 - k), 0, TWO_PI, BLOOD, alpha * (1 - k) * .3F);
            crown(c, at, axis, r, k, alpha, i * 31 + (int) (radius * 10), BLOOD);
        }
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /** A point on a shell round {@code centre}, the same for every viewer. */
    private static Vec3 shellPoint(Vec3 centre, double radius, int seed, int i) {
        double a = hash(seed, i) * TWO_PI, y = hash(seed, i + 50) * 1.6 - .8;
        double r = Math.sqrt(Math.max(0, 1 - y * y * .6));
        return centre.add(Math.cos(a) * r * radius, y * radius * .7, Math.sin(a) * r * radius);
    }

    /**
     * What the older short {@code REGEN_*} effects draw now (the kind's ordinal in the seed's high bits), in blood that
     * moves the wrong way: drawn back into the body, flowing along a strand to a friend, pushed out of a wound; with a
     * heartbeat for every save.
     */
    static void fx(Canvas c, Active a, float t) {
        var kinds = com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.values();
        int ordinal = a.seed() >>> 16, seed = a.seed() & 0xFFFF;
        if (ordinal >= kinds.length) return;
        Vec3 o = a.origin(), to = a.target();
        float size = a.scale(), clock = c.tick() % 2400 + c.tickPartial();
        switch (kinds[ordinal]) {
            case REGENERATION -> {
                float alpha = fade(t, 12, 2, 6);
                Vec3 chest = o.add(0, 1.1, 0);
                for (int i = 0; i < (minimal() ? 2 : 4); i++) {
                    Vec3 from = shellPoint(chest, .9 * Math.max(.6, size), seed, i);
                    drops(c, from, chest, smooth(0, 10, t), 1, .06F, alpha, .1F);
                }
                if (c.glow()) c.glow(chest, .25F, LIFE, alpha * .35F);
            }
            case REGEN_MEND -> {
                // Blood rushes back in from all round, and new skin closes up the body from the feet.
                float alpha = fade(t, 24, 1, 8);
                Vec3 chest = o.add(0, 1.1, 0);
                int strands = minimal() ? 4 : 8;
                float pull = smooth(0, 9, t);
                for (int i = 0; i < strands; i++) {
                    Vec3 from = shellPoint(chest, 1.6, seed, i);
                    Vec3 head = from.lerp(chest, pull);
                    strand(c, from.lerp(chest, Math.max(0, pull - .45F)), head, clock * .4F + i, .045F, alpha * (1 - smooth(9, 13, t)), .15F);
                    drops(c, from, chest, pull, 1, .07F, alpha * (1 - smooth(9, 13, t)), .15F);
                }
                knit(c, o, 1, t - 3, seed, .4F);
                beat(c, o.add(0, .06, 0), UP, .8F + Math.max(0, size) * .3F, t - 8, alpha);
            }
            case BLOOD_THREAD, REGEN_BOND -> {
                boolean drawnIn = kinds[ordinal] == com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.REGEN_BOND;
                float alpha = fade(t, 16, 1, 6), flow = smooth(0, 8, t);
                Vec3 from = drawnIn ? to : o, end = drawnIn ? o : to;
                strand(c, from, from.lerp(end, flow), clock * .4F, .05F + .03F * Math.min(2, size), alpha * .8F, .35F);
                drops(c, from, end, flow, minimal() ? 2 : 4, .07F, alpha, .35F);
                if (t > 6) {
                    if (c.glow()) c.glow(end, .45F * (1 - smooth(10, 16, t)), drawnIn ? BRIGHT : LIFE, alpha * .7F);
                    beat(c, end, UP, .45F, t - 6, alpha * .8F);
                }
            }
            case REGEN_EJECT -> {
                Vec3 out = to.subtract(o);
                fan(c, o, out.lengthSqr() < 1e-4 ? UP : out.normalize().scale(.6), t, seed);
                if (c.glow() && t < 4) c.glow(o, .35F, CORE, 1 - t / 4);
            }
            case REGEN_RECKLESS -> {
                float alpha = fade(t, 12, .5F, 6);
                Vec3 axis = o.subtract(to);
                axis = axis.lengthSqr() < 1e-4 ? UP : axis.normalize();
                Vec3 side = (Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(), up = side.cross(axis).normalize();
                if (c.soft()) for (int i = 0; i < 4; i++) {
                    double ang = i * Math.PI / 2 + hash(seed, i) * .6;
                    Vec3 d = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                    gash(c, o, o.add(d.scale(.35 + .2 * hash(seed, i + 4))), seed + i, .04F, alpha);
                }
                beat(c, o, axis, .45F, t, alpha * .8F);
                if (c.glow() && t < 3) c.glow(o, .5F, CORE, alpha * (1 - t / 3));
            }
            case REGEN_SECOND_LIFE -> {
                float alpha = fade(t, 30, 2, 10), h = Math.max(1, size), climb = smooth(0, 14, t);
                if (c.soft()) for (int i = 0; i < 2; i++) c.helix(o.add(0, .05, 0), h * climb, .55F, .42F, 1.8F, clock * .05F + i * PI, .09F, i == 0 ? BLOOD : LIFE, alpha * .9F, 30);
                Vec3 chest = o.add(0, h * .6, 0);
                beat(c, chest, UP, .7F, t - 10, alpha);
                beat(c, chest, UP, .95F, t - 18, alpha * .8F);
            }
            case REGEN_REVIVE -> {
                float alpha = fade(t, 30, .5F, 10);
                Vec3 chest = o.add(0, Math.max(.6, size * .6), 0);
                if (c.glow() && t < 6) { c.glow(chest, 1.4F * (1 - t / 6), BRIGHT, alpha); c.glow(chest, .6F * (1 - t / 6), CORE, alpha); }
                for (int i = 0; i < (minimal() ? 4 : 9); i++)
                    drops(c, shellPoint(chest, 2.2, seed, i), chest, smooth(0, 10, t), 1, .08F, alpha * (1 - smooth(10, 14, t)), .1F);
                for (int k = 0; k < 3; k++) beat(c, o.add(0, .08, 0), UP, 1.2F + k * 1.4F, t - k * 5, alpha * (1 - k * .2F));
            }
            case REGEN_SEVER -> {
                Vec3 out = to.subtract(o);
                fan(c, o, out.lengthSqr() < 1e-4 ? UP : out.normalize(), t, seed);
                if (c.glow() && t < 6) c.glow(o, .3F, BONE, 1 - t / 6);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ Last One Standing (the signature)

    /**
     * Claire, standing her ground: her heart beats out across the ground in crimson rings a little harder each second, a
     * ring of dried blood marks how far she is drawing them from, and fine cracks open and close over her body as the
     * wounds land and heal. Re-sent while it lasts; the seed's low bits count the seconds so far.
     */
    static void stand(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        float alpha = fade(t, a.piece().ticks, 2, 2), r = Math.max(2, a.scale());
        float clock = c.tick() % 2400 + c.tickPartial(), beatT = clock % 20;
        int second = a.seed() & 0xFF;
        float hard = Math.min(1, .4F + second * .12F);
        beat(c, feet.add(0, .06, 0), UP, 1.4F + 2.2F * hard, beatT, alpha * hard);
        if (c.soft()) c.ring(feet.add(0, .05, 0), UP, r, .18F, 0, TWO_PI, CLOT, alpha * .35F);
        if (c.glow()) c.ring(feet.add(0, .07, 0), UP, r, .03F, 0, TWO_PI, BRIGHT, alpha * .45F);
        float h = e != null ? e.getBbHeight() : 1.8F;
        if (c.soft()) for (int i = 0; i < 5; i++) {
            float open = sin((clock * .15F + hash(a.entity(), i) * 6.28F)) * .5F + .5F;
            double ang = hash(a.entity(), i + 10) * TWO_PI, y = .3 + h * .6 * hash(a.entity(), i + 20);
            Vec3 at = feet.add(Math.cos(ang) * .33, y, Math.sin(ang) * .33);
            gash(c, at, at.add(0, .25 * open, 0).add(Math.cos(ang) * .02, 0, Math.sin(ang) * .02), i, .025F, alpha * open);
        }
    }

    /** A foe drawn to her: a sagging cord of blood from its head to her chest, pulsing with her heart. */
    static void taunt(Canvas c, Active a, float t) {
        Entity foe = a.bound(c), her = c.level.getEntity(a.seed());
        if (foe == null || her == null) return;
        float alpha = fade(t, a.piece().ticks, 2, 2);
        float clock = c.tick() % 2400 + c.tickPartial();
        float beatK = Math.max(0, 1 - (clock % 20) / 4);
        Vec3 from = foe.getPosition(c.partial).add(0, foe.getBbHeight() * .85, 0);
        Vec3 chest = her.getPosition(c.partial).add(0, her.getBbHeight() * .62, 0);
        strand(c, from, chest, clock * .3F, .03F + .02F * beatK, alpha * .7F, .5F);
        if (c.glow()) c.glow(from, .14F + .1F * beatK, BRIGHT, alpha * .6F);
    }

    // ------------------------------------------------------------------ The December 2026 actives

    /** Where a body's chest is drawn: the same height the server aims at ({@code PassItOn.chest}). */
    private static Vec3 chest(Entity e, float partial) { return e.getPosition(partial).add(0, e.getBbHeight() * .62, 0); }

    /** Her hand, as it is seen: the first-person hand from your own eyes, the body's otherwise. */
    private static Vec3 palm(Canvas c, Entity her, Vec3 fallback) {
        return her instanceof LivingEntity body ? ConjureArt.hand(c, body, true) : fallback;
    }

    /**
     * In Harm's Way ({@code regeneration/InHarmsWay}): the first sending draws her leap, a streak of blood thrown on an arc
     * from where she stood to where she lands, and her heart as she comes down between them and the enemy. While it
     * lasts, a cord of blood runs from her chest to theirs and once round them, pulsing with her heart, and drops of it lie on
     * the ground all round to mark how far she may go ({@code InHarmsWay.REACH}, the scale). Out of it, the cord goes thin and
     * the drops jump. Re-sent every second; the newer sending takes its place.
     */
    static void cover(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.REGEN_COVER, a.start() + (long) t)) return;
        Entity friend = a.bound(c), her = c.level.getEntity(a.seed());
        boolean first = a.origin().distanceToSqr(a.target()) > .25;
        float life = a.piece().ticks, f = fade(t, life, first ? 0 : 2, 6), reach = Math.max(1, a.scale());
        float clock = c.tick() % 2400 + c.tickPartial(), pulse = Math.max(0, 1 - (clock % 20) / 4);
        if (first && t < 16) {
            // The leap: a streak of blood on an arc, its head bright, then the landing's lub-dub on the ground.
            float k = smooth(0, 6, t), gone = 1 - smooth(6, 14, t);
            arc(c, a.origin(), a.target(), .9F, Math.max(0, k - .4F), k, .07F, gone);
            if (c.glow() && k < 1) c.glow(arcPoint(a.origin(), a.target(), .9F, k), .25F, BRIGHT, .8F);
            beat(c, a.target().add(0, -.94, 0), UP, 1.4F, t - 6, gone);
        }
        if (friend == null) return;
        Vec3 feet = friend.getPosition(c.partial), heart = chest(friend, c.partial);
        boolean close = her != null && her.distanceTo(friend) <= reach;
        float hold = close ? 1 : .3F;
        if (her != null) strand(c, chest(her, c.partial), heart, clock * .3F, (.03F + .02F * pulse) * (close ? 1 : .5F), f * .75F * hold, .25F);
        // It goes once round them and lies against them: they're covered.
        float round = Math.max(.42F, friend.getBbWidth() * .8F);
        Vec3[] q = new Vec3[21]; float[] w = new float[21], al = new float[21];
        for (int i = 0; i <= 20; i++) { float g = i / 20F * TWO_PI * 1.25F + clock * .05F; q[i] = heart.add(cos(g) * round, .16 - .32 * i / 20, sin(g) * round); w[i] = (.035F + .025F * pulse) * (1 - .5F * i / 20F); al[i] = f * hold * (c.glow() ? .2F : .9F); }
        if (!c.solid()) c.ribbon(q, w, c.glow() ? BRIGHT : BLOOD, al);
        // How far she may go: drops of it lying on the ground all round, and they jump when she's past them.
        int n = clamp(Math.round(reach * 5), 12, 48);
        for (int i = 0; i < n; i++) {
            float g = (i + .5F * hash(41, i)) / n * TWO_PI, up = close ? 0 : .22F * pulse * hash(42, i);
            Vec3 lies = feet.add(cos(g) * reach, .05 + up, sin(g) * reach);
            if (c.soft()) c.disc(lies, close ? UP : toward(c, lies), .06F + .06F * hash(43, i), close ? CLOT : BLOOD, f * (close ? .6F : .95F), f * (close ? .4F : .8F));
        }
    }

    /**
     * A blow meant for a friend, taken (In Harm's Way): where it would have landed on them it cracks, and shuts (it never
     * lands); the wound torn out of them and drawn across in a cord of blood with beads running
     * ahead; then a gash opening across her chest, her heart answering, and the gash closing. Bigger for a bigger wound.
     */
    static void taken(Canvas c, Active a, float t) {
        Entity her = a.bound(c), friend = c.level.getEntity(a.seed());
        Vec3 from = friend != null ? chest(friend, c.partial) : a.origin(), to = her != null ? chest(her, c.partial) : a.target();
        float life = a.piece().ticks, f = fade(t, life, 0, 6), wound = clamp(a.scale() / 10, .3F, 2);
        Vec3 axis = to.subtract(from);
        axis = axis.lengthSqr() < 1e-4 ? UP : axis.normalize();
        // Spared: it cracks there, across the way to her, and what comes out of it comes her way.
        if (t < 8) { fracture(c, from.add(axis.scale(.3)), axis, .45F + .2F * wound, t, f * (1 - smooth(3, 8, t)), a.seed()); crown(c, from.add(axis.scale(.25)), axis, .35F + .2F * wound, t / 8, f, a.seed() + 3, BLOOD); }
        float pull = smooth(0, 5, t), gone = 1 - smooth(5, 9, t);
        strand(c, from.lerp(to, Math.max(0, pull - .55F)), from.lerp(to, pull), t * .2F, .05F + .03F * wound, f * gone, .12F);
        drops(c, from, to, pull * .95F, minimal() ? 2 : 4, .06F, f * gone, .12F);
        if (t < 5) return;
        // Hers now: a gash across her chest that opens and closes, and her heart answering.
        Vec3 across = axis.cross(UP);
        across = across.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : across.normalize();
        float open = smooth(5, 7, t) * (1 - smooth(9, life, t)) * (.18F + .1F * wound);
        if (open > .01F) gash(c, to.subtract(across.scale(open)).add(0, .05, 0), to.add(across.scale(open)).add(0, -.05, 0), a.seed(), .045F, f);
        beat(c, to, UP, .6F + .35F * wound, t - 5, f);
        if (c.glow() && t < 9) c.glow(to, .4F * (1 - (t - 5) / 4), BRIGHT, f);
    }

    /** A point on a low arc from {@code from} to {@code to}, raised {@code lift} at its middle. */
    private static Vec3 arcPoint(Vec3 from, Vec3 to, float lift, float u) {
        return from.lerp(to, u).add(0, lift * 4 * u * (1 - u), 0);
    }

    /** A length of blood along that arc, from {@code u0} to {@code u1}, with its wet line glowing. */
    private static void arc(Canvas c, Vec3 from, Vec3 to, float lift, float u0, float u1, float width, float alpha) {
        if (alpha < .01F || u1 - u0 < 1e-3F) return;
        if (c.soft()) arcLine(c, from, to, lift, u0, u1, width, BLOOD, alpha * .85F);
        if (c.glow()) arcLine(c, from, to, lift, u0, u1, width * .3F, BRIGHT, alpha * .6F);
    }

    private static void arcLine(Canvas c, Vec3 from, Vec3 to, float lift, float u0, float u1, float width, float[] col, float alpha) {
        int n = 16;
        Vec3[] pts = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        Vec3 eye = c.camera();
        for (int i = 0; i <= n; i++) {
            float u = u0 + (u1 - u0) * i / n;
            pts[i] = arcPoint(from, to, lift, u);
            // The tail thins out behind the head, and nothing fills the screen as it passes the camera.
            float near = (float) clamp((pts[i].distanceTo(eye) - .8) / 1.6, 0, 1);
            w[i] = width * (.35F + .65F * i / n);
            al[i] = alpha * near * (.3F + .7F * i / n);
        }
        c.ribbon(pts, w, col, al);
    }

    // ------------------------------------------------------------------
    // Ultimates (regeneration/RegenUltimates)
    // ------------------------------------------------------------------

    /**
     * Can't Stop Me ({@code RegenUltimates.CantStopMe}): the gash the foe opens across her chest, closing from the edges
     * in over the rest of it; her heart jumping at every blow she lands (a wound closing); blood
     * thrown out of the foe at each; a smear of it as she lifts the foe; and the ground broken where she puts them.
     */
    static void brawl(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity her = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 facing = a.facing();
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 13 + 3;
        int walk = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.WALK,
                first = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.FIRST,
                every = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.EVERY,
                blows = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.BLOWS,
                slam = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.SLAM,
                closed = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.CLOSED;
        if (her != null && t >= walk) {
            // The gash across her chest, closing from both ends toward the middle as the fight goes on.
            Vec3 chest = her.getPosition(c.partial).add(0, 1.3, 0).add(facing.scale(.22));
            Vec3 across = UltArt.side(facing).scale(.32);
            float open = 1 - smooth(walk + 4, closed, t);
            if (open > .02F) gash(c, chest.subtract(across.scale(open)), chest.add(across.scale(open)).add(0, -.18 * open, 0), seed, .06F, 1);
            if (t < walk + 10) drops(c, chest, chest.add(facing.scale(.6)).add(0, -1.2, 0), (t - walk) / 10F, 5, .05F, 1 - smooth(walk + 4, walk + 10, t), .1F);
            if (t >= closed && t < closed + 14) {
                float k = smooth(closed, closed + 14, t);
                if (c.glow()) c.glow(chest, .5F * (1 - k), BRIGHT, .6F * (1 - k));
                beat(c, chest, facing, 1.4F, t - closed, 1);
            }
        }
        Vec3 foeChest = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .6, 0) : a.target().add(0, h * .6, 0);
        for (int i = 0; i < blows; i++) {
            float at = first + i * every, age = t - at;
            if (age < 0 || age > 14) continue;
            float f = 1 - smooth(2, 14, age);
            fan(c, foeChest, facing, age, seed + i * 7);
            if (her != null) {
                Vec3 heart = her.getPosition(c.partial).add(0, 1.25, 0);
                beat(c, heart, UP, .9F, age, f);
                if (c.glow()) c.glow(heart, .4F * (1 - smooth(0, 6, age)), BRIGHT, .6F * f);
            }
        }
        if (t >= slam) {
            float age = t - slam, f = fade(age, a.piece().ticks - slam, 0, 14);
            Vec3 floor = (foe != null ? foe.getPosition(c.partial) : a.target()).add(0, .05, 0);
            // Broken over the knee and into the ground: the ground goes the way a slam of theirs breaks it.
            slam(c, floor, age, 3.8F, 1 << Growth.BONE.ordinal());
            beat(c, floor, UP, 3.4F, age, f);
            for (int i = 0; i < 8; i++) { float ang = i * TWO_PI / 8 + hash(seed, i); fan(c, floor.add(0, .3, 0), new Vec3(Math.cos(ang), .5, Math.sin(ang)), age, seed + 40 + i); }
        }
    }

    /**
     * Unkillable, one second (re-sent each second; the second in the seed, -1 the burst): the ground under them cracks a bit further
     * with every beat, and blood that's knocked out of them hangs, turns round and goes back in; the burst throws it all out.
     */
    static void undying(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        if (second < 0) {
            float f = 1 - smooth(4, a.piece().ticks, t);
            beat(c, feet.add(0, .06, 0), UP, 5, t, 1);
            for (int i = 0; i < 12; i++) {
                float ang = i * TWO_PI / 12;
                Vec3 dir = new Vec3(Math.cos(ang), .35, Math.sin(ang));
                drops(c, feet.add(0, 1.2, 0), feet.add(dir.scale(5)), smooth(0, 14, t) * .9F, 3, .07F, f, 1.2F);
            }
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.regeneration.RegenUltimates.Unkillable.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        Vec3 heart = feet.add(0, 1.25, 0);
        // The ground takes the beat, and gives way a bit further each second they're still up.
        float kick = Math.max(0, 1 - t / 7), wide = 1.1F + .12F * Math.min(second, 10);
        beat(c, feet.add(0, .07, 0), UP, wide, t, f);
        for (int i = 0; i < 9; i++) {
            float ang = (i + .7F * hash(41, i)) / 9 * TWO_PI, l = wide * (.55F + .5F * hash(42, i)) * (.9F + .1F * kick);
            gash(c, feet.add(cos(ang) * .25, .05, sin(ang) * .25), feet.add(cos(ang) * l, .05, sin(ang) * l), i, .06F + .05F * kick, .8F * f);
        }
        // What's knocked out of them doesn't get far: it hangs, turns round, and goes back in.
        for (int i = 0; i < (minimal() ? 6 : 14); i++) {
            float ang = hash(second * 17 + 3, i) * TWO_PI, u = clamp((t - 3 * hash(second * 17 + 3, i + 20)) / 16, 0, 1), far = 1.15F * sin(u * PI) * (.6F + .6F * hash(second * 17 + 3, i + 40));
            if (u <= 0 || u >= 1) continue;
            Vec3 way = new Vec3(cos(ang), hash(second * 17 + 3, i + 60) * 1.3 - .5, sin(ang)), p = heart.add(way.scale(far)), was = heart.add(way.scale(Math.max(0, far - .22 * cos(u * PI))));
            spot(c, p, .055F, BLOOD, f);
            if (c.soft()) c.line(was, p, .06F, BLOOD, 0, .8F * f);
        }
        if (c.glow()) c.glow(heart, .3F + .25F * kick, BRIGHT, f * (.25F + .5F * kick));
        if (second == 0) beat(c, feet.add(0, .06, 0), UP, 3, t, 1);
    }

    /**
     * Lifeblood to one friend (bound to them; her id in the seed): a strand of blood from her open palm to them with
     * beads running along it, going on up round them from the feet, and in.
     */
    static void lifeblood(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity friend = a.bound(c), her = a.seed() >= 0 ? c.level.getEntity(a.seed()) : null;
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 2, 12);
        Vec3 to = friend != null ? friend.getPosition(c.partial).add(0, h * .6, 0) : a.target().add(0, 1, 0);
        Vec3 from = her != null ? UltArt.hand(her, c.partial, 1, .55) : a.origin().add(0, 1.3, 0);
        float reach = smooth(0, 10, t), kick = Math.max(0, 1 - Math.floorMod(c.tick(), 20) / 6F), sag = .25F + .05F * (float) from.distanceTo(to);
        // Thick as a wrist where it leaves, swelling with the heart that's pumping it, and a finer one wound round it.
        strand(c, from, from.lerp(to, reach), t * .05F, .1F + .05F * kick, f, sag);
        strand(c, from, from.lerp(to, reach), -t * .07F + 2, .04F, f * .9F, sag * .55F);
        drops(c, from, to, t * .04F, 6, .1F, f * reach, sag);
        // It goes on round them, up from the feet, and in.
        if (t >= 9 && t < 34) {
            float up = smooth(9, 22, t), in = smooth(20, 32, t), round = (friend != null ? friend.getBbWidth() : .6F) * (.95F - .5F * in);
            Vec3 base = to.add(0, -h * .6, 0);
            if (c.soft()) for (int i = 0; i < 2; i++) c.helix(base.add(0, .05, 0), h * up, round, round * .8F, 1.6F, i * PI + t * .12F, .1F * (1 - .6F * in), BLOOD, .95F * (1 - in) * f, 32);
            if (c.glow()) c.helix(base.add(0, .05, 0), h * up, round, round * .8F, 1.6F, t * .12F, .03F, BRIGHT, .5F * (1 - in) * f, 32);
        }
        if (t >= 22) beat(c, to, UP, 1, t - 22, f);
    }

    /** A friend held at their last heart by Lifeblood: what should've come out of them stops in the air, and goes back. */
    static void saved(Canvas c, Active a, float t) {
        net.minecraft.world.entity.Entity friend = a.bound(c);
        Vec3 feet = friend != null ? friend.getPosition(c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 0, 10);
        Vec3 chest = feet.add(0, h * .6, 0);
        // It should've come out of them. It stops, and goes back.
        if (c.glow()) c.glow(chest, 1.2F * (1 - smooth(0, 8, t)), BRIGHT, .7F * f);
        for (int i = 0; i < 16; i++) {
            Vec3 way = shellPoint(chest, 1.7, 9, i).subtract(chest);
            float out = sin(clamp(t / 16, 0, 1) * PI);
            Vec3 p = chest.add(way.scale(out));
            spot(c, p, .07F, BLOOD, f);
            if (c.soft()) c.line(chest.add(way.scale(Math.max(0, out - .25))), p, .06F, BLOOD, 0, .8F * f);
        }
        if (t >= 14) knit(c, feet, h / 1.8F, t - 14, a.entity(), 1);
        beat(c, feet.add(0, .07, 0), UP, 1.8F, t - 14, f);
    }

    // ------------------------------------------------------------------
    // Combos (combat/PowerCombos)
    // ------------------------------------------------------------------

    private static final float[] SCORCH = rgb(0xFF8A3A);

    /**
     * Ground Zero, the regenerator's half: their heart as they seize the foe, and a strand of blood from their chest to it
     * while they hold on. In the blast they burn: cracks of fire all over the body. Then the heart starts again, two beats, and
     * new skin climbs the body from the feet, closing the cracks behind it. Origin the ground under the foe, target the
     * regenerator's start, scale the foe's height, seed its id; the beats are GroundZero's.
     */
    static void zeroBody(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        int grab = GroundZero.GRAB, critical = GroundZero.CRITICAL, land = GroundZero.LAND, beatAt = GroundZero.BEAT,
                mended = GroundZero.MENDED, seed = a.seed() * 37 + 1;
        float f = fade(t, a.piece().ticks, 1, 6), tall = Math.max(.6F, a.scale());
        Vec3 feet = body.getPosition(c.partial), chest = feet.add(0, 1.1, 0), core = GroundZero.core(a.origin(), tall);
        Vec3 toFoe = core.subtract(chest).multiply(1, 0, 1);
        toFoe = toFoe.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : toFoe.normalize();
        // The grip: a heartbeat toward the foe as they seize it, and a strand of blood holding on.
        if (t >= grab && t < land) {
            beat(c, chest, toFoe, .5F, t - grab, f * .8F);
            strand(c, chest, core, t * .3F, .06F, .55F * f, .1F);
        }
        // The burn: cracks of fire over the body, from critical until new skin closes them, from the feet up.
        if (t >= critical && c.glow()) {
            float burn = smooth(critical, land, t), band = smooth(beatAt, mended, t) * 2.0F;
            int n = minimal() ? 8 : 20;
            for (int i = 0; i < n; i++) {
                float y = .1F + hash(seed, i) * 1.75F;
                if (y < band) continue;
                float ang = hash(seed, i + 40) * TWO_PI, len = .16F + .2F * hash(seed, i + 80), flick = .7F + .3F * sin(t * 1.7F + i);
                Vec3 p = feet.add(cos(ang) * .3, y, sin(ang) * .3);
                Vec3 q = p.add(cos(ang + 1.6F) * len * .5, (hash(seed, i + 120) - .5F) * len, sin(ang + 1.6F) * len * .5);
                c.line(p, q, .05F, SCORCH, flick * burn * f, flick * burn * f * .5F);
            }
            if (t >= land && t < land + 6) c.glow(chest, 1.4F, SCORCH, .6F * (1 - (t - land) / 6));
        }
        if (t >= beatAt) knit(c, feet, 1, (t - beatAt) * 17F / Math.max(1, mended - beatAt), seed, 1);
        // The heart starting again: two beats from the chest.
        if (t >= beatAt) beat(c, chest, UP, .8F, t - beatAt, f);
    }
}
