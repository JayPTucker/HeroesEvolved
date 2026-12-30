package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientWakes;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.network.WakePayload;
import com.jayptucker.heroesevolved.speed.Sparks;
import com.jayptucker.heroesevolved.speed.WakeGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Superspeed, drawn by five rules. Whatever they run past comes with them, so every stroke here is air with something in it, and it all
 * leans one way. Three colours that always mean the same: gold is them, pulled air (a pale grey) is the wake and whatever's in it, and
 * skid (a burnt red) is where they stopped and where it's all going. Long and low, and nothing's ever straight for long. The ground's own
 * grass, sand, snow and leaves are what shows it. And never a glow for its own sake. The wake itself is the runner's own way there
 * ({@link ClientWakes}), so it bends where they bent. The tornado's still {@link SpeedCyclone}'s and the ultimates' sky {@link SpeedArt}'s.
 */
public final class TowArt {
    static final float[] GOLD = rgb(0xF3B53A), HOT = rgb(0xFFE6A0), AIR = rgb(0xDADFE0), SHADE = rgb(0x6E7579), SKID = rgb(0xB5361F), EMBER = rgb(0xFF7B3A), GREY = rgb(0x9AA0A4);
    private static final String POWER = "superspeed";
    private TowArt() {}

    static boolean live() { return !ClientWakes.all().isEmpty() || ClientReserves.any(POWER); }
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static float light(Canvas c) { return Mth.lerp(c.daylight, .7F, .4F); }
    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float near(Canvas c, Vec3 p, float from, float to) { return smooth(from, to, (float) c.camera().distanceTo(p)); }
    private static Vec3 side(Vec3 way) { return new Vec3(-way.z, 0, way.x); }

    // ---- Shared strokes
    /** A long bent line of air: soft, with a shade under it so it reads on a bright sky, and a thin core in the glow. {@code k}: how much of it's there at each point. */
    private static void stroke(Canvas c, Vec3[] p, float[] k, float width, float[] color, float a) {
        if (a < .01F || c.solid()) return;
        int n = p.length;
        float[] w = new float[n], on = new float[n], wide = new float[n], under = new float[n];
        for (int i = 0; i < n; i++) {
            float swell = Mth.sin((float) Math.PI * (.07F + .88F * i / (n - 1F)));
            w[i] = width * (.3F + .7F * swell) * (c.glow() ? .38F : 1);
            on[i] = a * k[i] * swell * (c.glow() ? light(c) * (color == AIR || color == GREY ? .35F : .9F) : .85F);
            wide[i] = w[i] * 2; under[i] = on[i] * .3F;
        }
        if (c.soft()) c.ribbon(p, wide, color == SKID ? rgb(0x3A1610) : SHADE, under);
        c.ribbon(p, w, c.glow() ? color == GOLD ? HOT : color == SKID ? EMBER : color : color, on);
    }
    private static void stroke(Canvas c, Vec3[] p, float width, float[] color, float a) { float[] k = new float[p.length]; java.util.Arrays.fill(k, 1); stroke(c, p, k, width, color, a); }
    /** From one place to another, bowed out by {@code bow}. */
    private static Vec3[] bent(Vec3 a, Vec3 b, Vec3 bow, int n) {
        Vec3[] p = new Vec3[n];
        for (int i = 0; i < n; i++) { float u = i / (n - 1F); p[i] = a.lerp(b, u).add(bow.scale(4 * u * (1 - u))); }
        return p;
    }
    /**
     * Air going round {@code axis}, {@code r} out, in pieces and never a hoop: torn off at both ends, each on a way of its own, and leaning on along
     * {@code axis} as it goes. {@code alpha} is for the pass that's being drawn, as it is for {@link Canvas#ring}.
     */
    static void torn(Canvas c, Vec3 at, Vec3 axis, float r, float width, float[] color, float alpha, int seed) {
        if (alpha <= .003F || r <= .02F) return;
        Vec3 n = axis.normalize(), u = n.cross(Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).normalize(), v = n.cross(u);
        int count = r > 3 ? 7 : r > 1.2F ? 5 : 4;
        Vec3[] p = new Vec3[10];
        float[] w = new float[10], a = new float[10];
        for (int i = 0; i < count; i++) {
            float from = (i + .8F * hash(seed, i)) * TWO_PI / count, long_ = (.55F + .75F * hash(seed, i + 13)) * 5 / count, out = .82F + .24F * hash(seed, i + 29), over = .1F + .22F * hash(seed, i + 41);
            for (int j = 0; j < 10; j++) {
                float k = j / 9F, g = from + long_ * k, q = r * out * (1 + .16F * k), thick = sin(PI * (float) Math.pow(k, .7));
                p[j] = at.add(u.scale(cos(g) * q)).add(v.scale(sin(g) * q)).add(n.scale(over * Math.min(r, 3) * k * k));
                w[j] = width * (.25F + 1.9F * thick);
                a[j] = alpha * thick;
            }
            c.ribbon(p, w, color, a);
        }
    }
    /** A flat patch burnt on the ground, from one place to another. */
    private static void burnt(Canvas c, Vec3 a, Vec3 b, float width, float age, float life, float s) {
        if (c.solid()) return;
        Vec3 way = b.subtract(a).multiply(1, 0, 1);
        if (way.lengthSqr() < 1e-4) return;
        Vec3 o = side(way.normalize()).scale(width / 2);
        float k = 1 - smooth(life * .45F, life, age), hot = 1 - smooth(2, 15, age);
        double ay = floor(c, a) + .022, by = floor(c, b) + .022;
        Vec3 p = new Vec3(a.x, ay, a.z), q = new Vec3(b.x, by, b.z);
        if (c.soft()) { flat(c, p, q, o.scale(1.7), rgb(0x2A1712), .1F * k, .5F * k * s); flat(c, p, q, o, SKID, .12F * k, .75F * k * s); }
        else flat(c, p, q, o.scale(.7), EMBER, 0, .8F * hot * s);
    }
    private static void flat(Canvas c, Vec3 a, Vec3 b, Vec3 o, float[] col, float ka, float kb) {
        Vec3 a1 = a.add(o.scale(.55)), a2 = a.subtract(o.scale(.55)), b1 = b.add(o), b2 = b.subtract(o);
        for (int half = 0; half < 2; half++) {
            // Darkest down the middle, nothing at the edges.
            Vec3 ea = half == 0 ? a1 : a2, eb = half == 0 ? b1 : b2;
            c.tri(a, b, eb, col, ka, kb, 0); c.tri(a, eb, ea, col, ka, 0, 0);
        }
    }

    // ---- What's on the ground
    /** The top of whatever's under somewhere, and what it is. */
    private record Under(double y, BlockState state, BlockPos pos, boolean grown) {}
    private static final java.util.Map<Long, Under> UNDER = new java.util.HashMap<>();
    private static long underAt;
    private static Under under(Canvas c, Vec3 p) {
        long now = c.level.getGameTime() / 20;
        if (underAt != now || UNDER.size() > 4000) { UNDER.clear(); underAt = now; }
        BlockPos at = BlockPos.containing(p.x, p.y + .6, p.z);
        return UNDER.computeIfAbsent(at.asLong(), k -> {
            boolean grown = false;
            for (int i = 0; i < 4; i++) {
                BlockPos q = at.below(i);
                if (!c.level.hasChunkAt(q)) return null;
                BlockState s = c.level.getBlockState(q);
                if (!s.getFluidState().isEmpty()) return null;
                var shape = s.getCollisionShape(c.level, q);
                if (s.is(Blocks.SNOW)) return new Under(q.getY() + Math.max(.12, shape.isEmpty() ? .12 : shape.max(net.minecraft.core.Direction.Axis.Y)), s, q, false);
                if (!shape.isEmpty()) return new Under(q.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), s, q, grown);
                if (!s.isAir()) grown = true;
            }
            return null;
        });
    }
    static double floor(Canvas c, Vec3 p) { Under u = under(c, p); return u == null ? p.y : u.y; }
    private static boolean grassy(Under u) { return u.state.is(net.minecraft.tags.BlockTags.DIRT) && (u.grown || u.state.is(Blocks.GRASS_BLOCK)); }
    private static boolean loose(Under u) { return u.state.is(net.minecraft.tags.BlockTags.SAND) || u.state.is(net.minecraft.tags.BlockTags.SNOW) || u.state.is(net.minecraft.tags.BlockTags.DIRT) || u.state.is(Blocks.GRAVEL) || u.state.is(net.minecraft.tags.BlockTags.TERRACOTTA); }
    private static float[] colour(Canvas c, Under u) {
        if (grassy(u) && u.state.is(Blocks.GRASS_BLOCK)) return rgb(BiomeColors.getAverageGrassColor(c.level, u.pos));
        return rgb(u.state.getMapColor(c.level, u.pos).col);
    }
    /** What's loose there: a leaf off a lawn, a pinch of sand, a lump of snow. */
    private static BlockState bit(Under u, int seed) {
        if (u == null) return null;
        if (u.state.is(net.minecraft.tags.BlockTags.SNOW)) return Blocks.SNOW_BLOCK.defaultBlockState();
        if (grassy(u)) return (seed % 3 == 0 ? Blocks.OAK_LEAVES : seed % 3 == 1 ? Blocks.BIRCH_LEAVES : Blocks.DARK_OAK_LEAVES).defaultBlockState();
        return u.state.getBlock() instanceof LeavesBlock || loose(u) ? u.state : null;
    }
    /** A little of whatever it is, turning over. */
    private static void tumble(Canvas c, BlockState s, Vec3 p, int seed, float time, float size) {
        if (!c.solid() || s == null) return;
        boolean leaf = s.getBlock() instanceof LeavesBlock;
        float r = size * (leaf ? .1F : .055F) * (.7F + .6F * hash(seed, 5));
        c.block(s, p, r, leaf ? .012F : r * .8F, r * (leaf ? .75F : 1), time * (.2F + .25F * hash(seed, 1)) + seed, time * (.3F + .3F * hash(seed, 2)), time * .17F * (seed % 2 == 0 ? 1 : -1));
    }
    private static void dust(Canvas c, Vec3 p, float r, float a, float[] col, int seed) {
        if (c.soft() && a > .01F) c.cloud(p, r * 1.3F, r * .7F, r * 1.3F, seed, seed * 1.7F, a * near(c, p, 1.2F, 3.5F), Shades.smoke(c, col, 0));
    }
    /** One blade: standing, or gone over the way the air went. */
    private static void blade(Canvas c, Vec3 p, Vec3 way, float over, float tall, float[] col, float a) {
        if (!c.soft() || a < .02F) return;
        Vec3 o = side(way).scale(.028), tip = p.add(way.scale(tall * Mth.sin(over))).add(0, Math.max(.03, tall * Mth.cos(over)), 0), mid = p.lerp(tip, .5).add(0, .1 * tall, 0);
        // As light as the grass it's part of, and only a little paler on the underside.
        float lit = Mth.lerp(c.daylight, .16F, 1);
        float[] dark = {col[0] * .5F * lit, col[1] * .54F * lit, col[2] * .5F * lit}, pale = {col[0] * .86F * lit, col[1] * .88F * lit, col[2] * .8F * lit};
        c.tri(p.add(o), p.subtract(o), mid.add(o), dark, a, a, a); c.tri(p.subtract(o), mid.subtract(o), mid.add(o), dark, a, a, a);
        c.tri(mid.add(o), mid.subtract(o), tip, pale, a, a, a);
    }

    // ---------------------------------------------------------------- Live: the wake
    static void drawLive(Canvas c) {
        for (ClientWakes.Shown s : List.copyOf(ClientWakes.all())) {
            if (!(s.body() instanceof LivingEntity body) || body.isInvisible()) continue;
            ClientReserves.Held held = ClientReserves.get(s.runner, POWER);
            float hushed = held == null ? 0 : held.eased(Sparks.HUSHED, c.partial);
            if (hushed < .98F) wake(c, s, body, held == null ? 0 : held.growth, 1 - hushed);
            for (WakePayload.One o : s.carried()) carried(c, s, o);
        }
        for (ClientReserves.Held h : ClientReserves.drawn(POWER)) sparks(c, h);
    }
    /** The way they came, with everything still going along it. */
    private static void wake(Canvas c, ClientWakes.Shown s, LivingEntity body, float growth, float shown) {
        float pace = Mth.lerp(c.partial, (float) s.was, (float) s.pace), on = smooth((float) WakeGeometry.JOG * .6F, (float) WakeGeometry.JOG * 1.6F, pace) * shown, time = c.time();
        if (s.trail.empty() || s.trail.length() < .5) return;
        // The trail's a tick's worth of steps; between them, they're this much further on than the end of it.
        Vec3 feet = body.getPosition(c.partial), last = s.trail.last(), way = s.way;
        double ahead = Mth.clamp(feet.subtract(last).dot(way), -4, 4);
        float full = Mth.clamp((pace - (float) WakeGeometry.JOG) / (float) (WakeGeometry.FLAT_OUT - WakeGeometry.JOG), 0, 1);
        double length = Math.min(s.length(c.partial), s.trail.length() - .3);
        grass(c, s, feet, length, ahead, growth, shown);
        if (on <= .01F || length < 1) return;
        float[] air = s.cantStop ? mix(AIR, EMBER, .35F) : AIR;
        // The trough: strands of it either side, low by the ground and higher on the outside, all being pulled along after them.
        int strands = minimal() ? 2 : 4, n = 16;
        for (int hand = -1; hand <= 1; hand += 2) for (int j = 0; j < strands; j++) {
            float u0 = .05F + .1F * hash(j * 7 + hand, 3), reach = (.62F + .38F * hash(j * 5 + hand, 9)), wide = (float) WakeGeometry.WIDE * (.32F + .26F * j);
            Vec3[] p = new Vec3[n]; float[] k = new float[n];
            for (int i = 0; i < n; i++) {
                float u = u0 + (reach - u0) * i / (n - 1F);
                double back = u * length;
                Vec3 q = soft(s, Math.max(0, back - ahead));
                Vec3 d = s.trail.way(Math.max(0, back - ahead), way);
                float open = wide * (.3F + .7F * smooth(0, 2.6F, (float) back)), rock = Mth.sin((float) back * .9F + time * .55F + j * 2 + hand) * .13F;
                p[i] = q.add(side(d).scale(hand * (open + rock))).add(0, .1 + .3 * j * smooth(.3F, 3, (float) back) + .06 * Mth.sin((float) back * 1.7F + j), 0);
                k[i] = (.45F + .55F * Mth.sin((float) back * 1.25F + time * 1.15F + j * 1.9F + hand)) * (1 - .55F * u) * near(c, p[i], .8F, 2.6F);
            }
            relax(p); relax(p); relax(p);
            stroke(c, p, k, .055F + .035F * full + .012F * j, air, on * (.5F + .35F * full));
        }
        // Gold, and it's only ever them: off the shoulders and the heels, and gone in a stride or two.
        double tail = Math.min(length, 1.2 + 2.6 * full + (s.cantStop ? 3 : 0));
        for (int hand = -1; hand <= 1; hand += 2) for (int j = 0; j < 2; j++) {
            Vec3[] p = new Vec3[9]; float[] k = new float[9];
            for (int i = 0; i < 9; i++) {
                float u = i / 8F; double back = .15 + tail * u;
                Vec3 q = s.trail.at(Math.max(0, back - ahead)), d = s.trail.way(Math.max(0, back - ahead), way);
                if (back < ahead) q = feet.subtract(way.scale(back));
                p[i] = q.add(side(d).scale(hand * (j == 0 ? .3 : .13) * (1 + .25 * u))).add(0, (j == 0 ? 1.22 : .16) * body.getScale() - (j == 0 ? .34 * u : 0) + .05 * Mth.sin(u * 5 + time * 1.4F + hand), 0);
                k[i] = (1 - u) * near(c, p[i], .7F, 2);
            }
            stroke(c, p, k, j == 0 ? .075F : .055F, GOLD, on * (.35F + .5F * full));
        }
        // What's in it: whatever was lying about.
        int bits = minimal() ? 4 : Math.round(5 + 9 * full + (s.cantStop ? 8 : 0));
        for (int i = 0; i < bits; i++) {
            float u = (hash(i, 21) + time * (.011F + .012F * hash(i, 22))) % 1;
            double back = 1.2 + (1 - u) * (length - 1.2);
            Vec3 q = s.trail.towed(Math.max(0, back - ahead), way), d = s.trail.way(Math.max(0, back - ahead), way);
            Under g = under(c, q);
            BlockState b = bit(g, i);
            if (b == null) continue;
            float lift = .12F + .95F * hash(i, 23) * (.4F + .6F * Mth.sin(time * .21F + i * 2.1F) * Mth.sin(time * .21F + i * 2.1F));
            Vec3 at = q.add(side(d).scale((hash(i, 24) * 2 - 1) * WakeGeometry.WIDE * .85)).add(0, lift, 0);
            tumble(c, b, at, i, time, (1 - .5F * smooth(.8F, 1, u)) * on * near(c, at, .8F, 1.8F));
        }
        // And the ground under it, where it's the sort that comes up.
        if (c.soft() && !minimal()) {
            double ran = s.trail.ran();
            for (int i = 0; i < 9; i++) {
                double mark = Math.floor(ran / 1.3 - i) * 1.3, back = ran + ahead - mark;
                if (mark <= 0 || back > length) break;
                if (back < .1) continue;
                Vec3 q = s.trail.at(ran - mark);
                Under g = under(c, q);
                if (g == null || !loose(g) || grassy(g)) continue;
                int seed = (int) (mark * 10);
                float u = (float) (back / length), r = .16F + .55F * u;
                dust(c, new Vec3(q.x, g.y + r * .55, q.z).add(side(s.trail.way(back, way)).scale((seed % 2 == 0 ? 1 : -1) * (.35 + .5 * u))), r, .36F * on * (1 - u) * smooth(0, .8F, (float) back), colour(c, g), seed);
            }
        }
    }
    /** A strand with its corners pulled out. */
    private static void relax(Vec3[] p) {
        Vec3 was = p[0];
        for (int i = 1; i < p.length - 1; i++) { Vec3 now = p[i]; p[i] = now.scale(.4).add(was.scale(.3)).add(p[i + 1].scale(.3)); was = now; }
    }
    /** Where the air is that far back: it cuts the corners they didn't. */
    private static Vec3 soft(ClientWakes.Shown s, double back) {
        double by = Math.min(back, 1.1 + back * .18);
        return s.trail.towed(back, s.way).scale(.4).add(s.trail.towed(back - by, s.way).scale(.3)).add(s.trail.towed(back + by, s.way).scale(.3));
    }
    /** Grass goes over as they pass; once they've grown into it, it stays over for a good while. */
    private static void grass(Canvas c, ClientWakes.Shown s, Vec3 feet, double length, double ahead, float growth, float shown) {
        if (!c.soft() || minimal() || c.camera().distanceTo(feet) > 40) return;
        double ran = s.trail.ran(), stays = growth >= .5F ? 16 : Math.min(length, 4), most = Math.min(s.trail.length() - .2, stays);
        for (int i = 0; i < 48; i++) {
            // How far behind their feet it is now, which aren't quite where the trail ends yet.
            double mark = (Math.floor(ran / .38) - i) * .38, back = ran + ahead - mark;
            if (mark <= 0 || back > most) break;
            if (back < .05) continue;
            int seed = (int) Math.round(mark / .38);
            Vec3 d = s.trail.way(ran - mark, s.way), on = s.trail.at(ran - mark);
            for (int j = 0; j < 3; j++) {
                Vec3 q = on.add(side(d).scale((hash(seed, j) * 2 - 1) * WakeGeometry.WIDE * .8)).add(d.scale(hash(seed, j + 9) * .38));
                Under g = under(c, q);
                if (g == null || !grassy(g)) continue;
                float over = 1.42F * smooth(.1F, 1.3F, (float) back) + .1F * Mth.sin((float) back * 2 + seed), a = (1 - smooth((float) most * .6F, (float) most, (float) back)) * smooth(0, .5F, (float) back);
                blade(c, new Vec3(q.x, g.y, q.z), d, over, .3F + .22F * hash(seed, j + 4), colour(c, g), a * shown);
            }
        }
    }
    /** Somebody in it: the air's got hold of them, and they're only going one way. */
    private static void carried(Canvas c, ClientWakes.Shown s, WakePayload.One o) {
        Entity e = c.level.getEntity(o.id());
        if (e == null || c.solid()) return;
        Vec3 mid = e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0), way = s.trail.way(o.back(), s.way);
        float w = e.getBbWidth() * .75F + .25F, time = c.time() + o.id() * 3, pace = smooth(.1F, .9F, (float) s.pace);
        float[] col = o.willing() ? GOLD : AIR;
        int n = e instanceof LivingEntity ? 3 : 1;
        for (int i = 0; i < n; i++) {
            float turn = i * TWO_PI / n + time * .23F;
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) {
                float u = j / 8F, g = turn + u * 2.4F, r = w * (.75F + .45F * u);
                p[j] = mid.add(side(way).scale(Mth.cos(g) * r)).add(0, Mth.sin(g) * r * .8, 0).subtract(way.scale(-.55 + 1.7 * u));
            }
            stroke(c, p, .05F, col, (o.willing() ? .45F : .6F) * (.35F + .65F * pace) * near(c, mid, 1, 2.4F));
        }
    }
    /** One for each thing they can drag without noticing: at their heels, or on whatever it is it's got hold of. */
    private static void sparks(Canvas c, ClientReserves.Held h) {
        Entity e = c.level.getEntity(h.entity);
        if (!(e instanceof LivingEntity body) || body.isInvisible() || c.solid() || h.spent()) return;
        int all = Math.round(h.capacity), free = Math.round(h.amount);
        float hushed = h.eased(Sparks.HUSHED, c.partial), heavy = h.eased(Sparks.HEAVY, c.partial), time = c.time();
        if (hushed > .97F || all <= 0) return;
        ClientWakes.Shown s = ClientWakes.of(e);
        float pace = s == null ? 0 : Mth.lerp(c.partial, (float) s.was, (float) s.pace), run = smooth(.2F, .7F, pace), rest = 1 - run;
        // Grown into it, they show whether or not anybody's running; at first, they only come with the running.
        float show = (1 - hushed) * Math.max(run, h.surging() ? 1 : h.growth >= .95F ? .85F : h.growth >= .5F ? .5F : .25F);
        Vec3 feet = e.getPosition(c.partial), way = s != null && run > .1F ? s.way : Vec3.directionFromRotation(0, body.yBodyRot), out = side(way);
        float[] col = mix(GOLD, GREY, heavy), core = mix(HOT, AIR, heavy);
        List<Integer> busy = new ArrayList<>();
        if (s != null) for (WakePayload.One o : s.carried()) if (!o.willing()) busy.add(o.id());
        Vec3[] line = new Vec3[all];
        for (int i = 0; i < all; i++) {
            Vec3 p;
            boolean out2 = i >= free && i - free < busy.size();
            if (out2) {
                Entity on = c.level.getEntity(busy.get(i - free));
                if (on == null) { line[i] = null; continue; }
                p = on.getPosition(c.partial).add(0, on.getBbHeight() * .55 + .12 * Mth.sin(time * .4F + i), 0).subtract(way.scale(on.getBbWidth() * .6));
                line[i] = null;
            } else {
                float g = (i + .5F) / all * 2 - 1, hop = Math.abs(Mth.sin(time * (.55F + .1F * (i % 3)) + i * 1.9F));
                // Standing, they skip about on the ground round the heels; running, they're strung out behind them.
                Vec3 still = feet.add(out.scale(g * .55)).subtract(way.scale(.34 - .16 * Math.abs(g))).add(0, .05 + .16 * hop, 0);
                Vec3 going = feet.subtract(way.scale(.35 + .34 * i)).add(out.scale(.2 * Mth.sin(time * .9F + i * 1.4F))).add(0, .12 + .1 * hop, 0);
                p = still.lerp(going, run);
                line[i] = p;
            }
            float a = show * near(c, p, .5F, 1.4F), r = (.055F + .02F * hop(time, i)) * (h.surging() ? 1.5F : 1);
            Vec3 d = way.scale(r * (1.6 + 3 * run)), up = new Vec3(0, r, 0), o = out.scale(r * .7);
            float[] use = c.glow() ? core : col;
            float k = a * (c.glow() ? light(c) : .95F);
            // A splinter of light, long the way they're going.
            c.tri(p.add(d), p.add(up), p.subtract(d), use, k, k, 0); c.tri(p.add(d), p.subtract(up), p.subtract(d), use, k, k, 0);
            c.tri(p.add(d), p.add(o), p.subtract(d), use, k, k, 0); c.tri(p.add(d), p.subtract(o), p.subtract(d), use, k, k, 0);
            if (c.glow()) c.glow(p, .16F, col, .14F * a * light(c));
        }
        // Later on they join up.
        if (h.growth >= .5F && show > .05F) for (int i = 0; i + 1 < all; i++) if (line[i] != null && line[i + 1] != null) {
            Vec3 a = line[i], b = line[i + 1];
            if (c.soft()) c.line(a, b, .022F, col, .55F * show * (.35F + .65F * run) * near(c, a, .5F, 1.4F), .55F * show * (.35F + .65F * run) * near(c, b, .5F, 1.4F));
            else c.bolt(a, b, (int) (c.tick() / 2 % 997) * 31 + i, .05F, .014F, core, .7F * show * light(c) * (.35F + .65F * run) * near(c, a, .5F, 1.4F));
        }
    }
    private static float hop(float time, int i) { return .5F + .5F * Mth.sin(time * .8F + i * 2.3F); }

    // ---------------------------------------------------------------- Pieces
    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = a.target().subtract(at);
        double length = way.length();
        way = length < 1e-3 ? new Vec3(0, 0, 1) : way.scale(1 / length);
        float s = a.scale();
        int seed = a.seed();
        switch (a.piece()) {
            case WAKE_TAKES -> { Entity e = a.bound(c); takes(c, e == null ? at : e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0), way, s, t, seed); }
            case WAKE_HITS -> hits(c, at, way, s, t, seed);
            case WAKE_SKID -> skid(c, at, a.target(), s, t, a.piece().ticks, seed);
            case WAKE_CANT_STOP -> { Entity e = a.bound(c); cantStop(c, e == null ? at : e.getPosition(c.partial), way, t, seed); }
            case WAKE_THROWN -> { Entity e = a.bound(c); if (e != null) thrown(c, e, way, s, t); }
            case WAKE_HANGS -> { Entity e = a.bound(c); if (!SetPieceClient.superseded(a, Piece.WAKE_HANGS, c.level.getGameTime())) hangs(c, e == null ? at : e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0), way, s, t, a.piece().ticks); }
            case WAKE_STOP -> { if (s < 0) eased(c, at, way, t, seed); else stop(c, at, way, s, t, seed); }
            case WAKE_DOWN -> down(c, at, a.target(), s, t, seed);
            case WAKE_WHIP -> whip(c, at, way, s > 1.5F ? -1 : 1, t, seed);
            case WAKE_DASH -> dash(c, at, a.target(), way, (float) length, s, t, seed);
            case WAKE_WINDS -> { if (!SetPieceClient.superseded(a, Piece.WAKE_WINDS, c.level.getGameTime())) winds(c, at, way, s, seed, fade(t, a.piece().ticks, 0, 4)); }
            case WAKE_OFF -> off(c, at, way, s, t, seed);
            case WAKE_ROUND -> round(c, at, a.target(), s, t, seed);
            case WAKE_CLAP -> clap(c, at, way, s, t, seed);
            case WAKE_WEDGE -> { Entity e = a.bound(c); if (!SetPieceClient.superseded(a, Piece.WAKE_WEDGE, c.level.getGameTime())) wedge(c, e == null ? at : e.getPosition(c.partial), way, fade(t, a.piece().ticks, s < 3 ? 3 : 0, 4)); }
            case WAKE_TIDY -> tidy(c, at, s, t, seed);
            case WAKE_LAP -> lap(c, at, s, t, seed);
            case WAKE_TOP -> top(c, at, (float) length, s, t, seed);
            case WAKE_RING -> { Entity e = a.bound(c); if (!SetPieceClient.superseded(a, Piece.WAKE_RING, c.level.getGameTime())) ring(c, e == null ? at : e.getPosition(c.partial), s, fade(t, a.piece().ticks, 0, 5), 1, 1.8F); }
            case WAKE_TIGHT -> { Entity e = a.bound(c); tight(c, e == null ? at : e.getPosition(c.partial), s, t, a.piece().ticks); }
            case WAKE_SECOND -> { if (!SetPieceClient.superseded(a, Piece.WAKE_SECOND, c.level.getGameTime())) second(c, at, s, fade(t, a.piece().ticks, 0, 5)); }
            case WAKE_STEP -> step(c, at, t);
            case WAKE_LOOK -> look(c, at, a.target(), s, t);
            case WAKE_BOW -> { if (!SetPieceClient.superseded(a, Piece.WAKE_BOW, c.level.getGameTime())) bow(c, at, way, s, seed); }
            case WAKE_WORLD -> world(c, at, way, t, seed);
            default -> { }
        }
    }
    /** Whipped off its feet: three hooks of air shutting on it, and off after them. */
    private static void takes(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        float k = ease(t / 6), a = 1 - smooth(5, 14, t);
        way = way.multiply(1, 0, 1).lengthSqr() < 1e-4 ? way : way.multiply(1, 0, 1).normalize();
        for (int i = 0; i < 4; i++) {
            float g = i * TWO_PI / 4 + .5F + seed % 7;
            Vec3[] p = new Vec3[11];
            for (int j = 0; j < 11; j++) {
                float u = j / 10F, w = g + 2.1F * u * k, r = s * (1.5F - .9F * k * u);
                p[j] = at.add(side(way).scale(Mth.cos(w) * r)).add(0, Mth.sin(w) * r * .85, 0).add(way.scale(-1.1 + (1.1 + 2.2 * k) * u));
            }
            stroke(c, p, .08F, i == 0 ? GOLD : AIR, a * .95F);
        }
        torn(c, at.subtract(way.scale(.3)), way, s * (1.6F - .8F * k), .05F, AIR, a * .6F * (c.glow() ? light(c) * .5F : c.soft() ? 1 : 0), seed);
    }
    /** It's met something. That's where all of it went. */
    private static void hits(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        float k = ease(t / 6), a = 1 - smooth(4, 15, t);
        Vec3[] f = frame(way);
        if (!c.solid()) {
            for (int i = 0; i < 9; i++) {
                float g = (i + .6F * hash(seed, i)) * TWO_PI / 9, far = s * (.9F + .8F * hash(seed, i + 20));
                Vec3 o = f[0].scale(Mth.cos(g)).add(f[1].scale(Mth.sin(g)));
                Vec3[] p = new Vec3[7];
                for (int j = 0; j < 7; j++) { float u = k * (.2F + .8F * j / 6F); p[j] = at.add(o.scale(far * u)).add(o.cross(way).scale(far * .45 * u * u)).add(way.scale(far * .55 * u * (1 - u))).add(0, -.5 * u * u * t / 15, 0); }
                stroke(c, p, .07F + .04F * s, i % 3 == 0 ? SKID : AIR, a);
            }
            for (int i = 0; i < 3; i++) { float g = i * TWO_PI / 3 + seed % 6; c.ring(at, way, s * (.2F + .62F * k), .05F + .06F * (1 - k), g, g + 1.5F, c.glow() ? EMBER : SKID, a * (c.glow() ? light(c) : .8F)); }
            if (c.glow()) c.glow(at, .8F * s, EMBER, .5F * (1 - smooth(0, 5, t)) * light(c));
        }
        // A bit of whatever it was.
        BlockPos into = BlockPos.containing(at.add(way.scale(.9)));
        BlockState wall = c.level.getBlockState(into);
        if (wall.isAir() || !wall.getFluidState().isEmpty()) { Under u = under(c, at.subtract(0, .6, 0)); wall = u == null ? wall : u.state; }
        if (c.solid() && !minimal()) for (int i = 0; i < 9; i++) {
            Vec3 v = f[0].scale(hash(seed, i + 40) * 2 - 1).add(f[1].scale(hash(seed, i + 50) * 2 - 1)).scale(.13).subtract(way.scale(.06 + .06 * hash(seed, i))).add(0, .12, 0);
            tumble(c, wall, at.add(v.scale(t)).add(0, -.018 * t * t, 0), seed + i, t * 1.6F, 1.5F * (1 - smooth(9, 16, t)));
        }
    }
    private static void skid(Canvas c, Vec3 from, Vec3 to, float s, float t, float life, int seed) {
        Vec3 d = to.subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        Vec3 o = side(d.normalize()).scale(.2 * s);
        burnt(c, from.add(o), to.add(o), .24F * s, t, life, 1); burnt(c, from.subtract(o), to.subtract(o).add(d.normalize().scale(.15)), .24F * s, t, life, .85F);
        Under u = under(c, to);
        if (u == null) return;
        for (int i = 0; i < 3; i++) {
            float r = .16F + .035F * t;
            dust(c, new Vec3(to.x, u.y + r * .6 + .01 * t, to.z).add(o.scale((i - 1) * 2.4)).add(d.normalize().scale(.04 * t)), r, .34F * (1 - smooth(3, 17, t)), mix(colour(c, u), rgb(0x7D6A5E), .4F), seed + i);
        }
    }
    /** It's got them now. */
    private static void cantStop(Canvas c, Vec3 at, Vec3 way, float t, int seed) {
        gust(c, at, 4.6F, t, 16, seed, GOLD);
        float a = 1 - smooth(10, 30, t), k = ease(t / 9);
        Vec3 mid = at.add(0, .9, 0);
        for (int i = 0; i < 10; i++) {
            float g = i * TWO_PI / 10 + .3F;
            Vec3 o = side(way).scale(Mth.cos(g)).add(0, Mth.sin(g), 0);
            Vec3[] p = new Vec3[8];
            for (int j = 0; j < 8; j++) { float u = j / 7F; p[j] = mid.add(o.scale(.5 + .8 * u * k)).subtract(way.scale(.2 + 5.5 * u * k)); }
            stroke(c, p, .1F, i % 3 == 0 ? SKID : GOLD, a * .8F * near(c, mid, .8F, 2.5F));
        }
    }
    private static void thrown(Canvas c, Entity e, Vec3 way, float s, float t) {
        Vec3 mid = e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0), v = e.position().subtract(e.xo, e.yo, e.zo);
        if (v.lengthSqr() > .02) way = v.normalize();
        float speed = smooth(.05F, .7F, (float) v.length()), a = (1 - smooth(12, 21, t)) * Math.max(speed, 1 - smooth(1, 4, t));
        Vec3[] f = frame(way);
        for (int i = 0; i < 5; i++) {
            float g = i * TWO_PI / 5 + t * .1F, far = 1.4F + 2.4F * hash(i, 4);
            Vec3 o = f[0].scale(Mth.cos(g) * s * .62).add(f[1].scale(Mth.sin(g) * s * .62));
            Vec3[] p = new Vec3[8];
            for (int j = 0; j < 8; j++) { float u = j / 7F; p[j] = mid.add(o.scale(1 - .25 * u)).add(way.scale(.35 - far * u * Math.min(1, t / 4))).add(0, .12 * u * Mth.sin(t * .5F + i), 0); }
            stroke(c, p, .07F, i % 2 == 0 ? SKID : AIR, a * .85F);
        }
    }
    /** Hung there, and the way it'll go. */
    private static void hangs(Canvas c, Vec3 at, Vec3 way, float s, float t, float life) {
        if (c.solid()) return;
        float a = 1 - smooth(life - 4, life, t), time = c.time(), beat = .75F + .25F * Mth.sin(time * .35F);
        Vec3 from = at.add(way.scale(s * .7 + .15)), to = from.add(way.scale(1.35)), o = side(way.multiply(1, 0, 1).lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : way.multiply(1, 0, 1).normalize());
        stroke(c, bent(from, to, Vec3.ZERO, 6), .08F, SKID, a * beat);
        stroke(c, bent(to, to.subtract(way.scale(.42)).add(o.scale(.27)), Vec3.ZERO, 5), .075F, SKID, a * beat);
        stroke(c, bent(to, to.subtract(way.scale(.42)).subtract(o.scale(.27)), Vec3.ZERO, 5), .075F, SKID, a * beat);
        // The air's stopped as well.
        for (int i = 0; i < 6; i++) {
            Vec3 p = at.add(o.scale((hash(i, 1) * 2 - 1) * (s + .5))).add(0, (hash(i, 2) * 2 - 1) * (s + .45), 0).subtract(way.scale(.5 + .9 * hash(i, 3)));
            stroke(c, bent(p, p.subtract(way.scale(.5 + .5 * hash(i, 4))), new Vec3(0, .04, 0), 5), .035F, AIR, a * .6F);
        }
    }
    /** They've stopped. It hasn't. */
    private static void stop(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        way = way.multiply(1, 0, 1).lengthSqr() < 1e-4 ? way : way.multiply(1, 0, 1).normalize();
        Vec3 o = side(way);
        burnt(c, at.subtract(way.scale(.9)), at.add(way.scale(.35)), .55F, t, 50, .9F);
        float run = ease(t / 13), a = 1 - smooth(8, 22, t), far = 4.5F + 3.2F * s;
        // The front of it: bowed sheets of air, one after another, wider as they go.
        for (int j = 0; j < 3; j++) {
            float u = (t - j * 1.8F) / 15;
            if (u <= 0 || u >= 1) continue;
            float d = far * ease(u), wide = (1 + 1.3F * s) * (.5F + 1.1F * u), k = Mth.sin((float) Math.PI * Math.min(1, u * 1.15F + .1F)) * (1 - .25F * j);
            for (int h = 0; h < 4; h++) {
                Vec3[] p = new Vec3[13];
                for (int i = 0; i < 13; i++) { float v = i / 6F - 1; p[i] = at.add(way.scale(d - .5 * wide * v * v)).add(o.scale(wide * v)).add(0, .14 + .5 * h * (1 - .35 * v * v) + .05 * Mth.sin(v * 5 + t * .4F + h), 0); }
                stroke(c, p, .1F + .03F * s, j == 0 && h == 0 ? SKID : AIR, k * (.85F - .13F * h));
            }
        }
        // And everything after it.
        int n = Math.min(18, Math.round(9 + 4 * s));
        for (int i = 0; i < n; i++) {
            float v = (hash(seed, i) * 2 - 1), u0 = .2F * hash(seed, i + 30), high = .1F + 1.5F * hash(seed, i + 60);
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F, d = far * run * (u0 + (.55F + .4F * hash(seed, i + 9)) * u); p[j] = at.add(way.scale(d)).add(o.scale(v * (.9 + .75 * s * d / far))).add(0, high + .25 * Mth.sin(u * 3), 0); }
            stroke(c, p, .06F + .02F * hash(seed, i + 12), i % 4 == 0 ? SKID : AIR, a * .75F);
        }
        Under g = under(c, at);
        if (g == null) return;
        BlockState b = bit(g, seed);
        for (int i = 0; i < (minimal() ? 4 : 12); i++) {
            float d = far * run * (.35F + .75F * hash(seed, i + 80)), v = hash(seed, i + 90) * 2 - 1;
            Vec3 q = at.add(way.scale(d)).add(o.scale(v * (1 + .7 * s * d / far)));
            tumble(c, bit(g, seed + i), q.add(0, .15 + 1.4 * hash(seed, i + 95) * Mth.sin((float) Math.PI * Math.min(1, t / 18)), 0), seed + i, t * 1.3F, 1.1F * (1 - smooth(13, 22, t)));
            if (i < 6 && loose(g)) dust(c, q.add(0, .2 + .02 * t, 0), .2F + .035F * t, .3F * (1 - smooth(4, 18, t)), grassy(g) ? mix(colour(c, g), rgb(0x8A7A5C), .7F) : colour(c, g), seed + i);
        }
    }
    /** Eased off: it all comes past, slower and slower, and it's put down. */
    private static void eased(Canvas c, Vec3 at, Vec3 way, float t, int seed) {
        float run = ease(t / 24), a = fade(t, 34, 3, 16);
        Vec3 o = side(way);
        for (int i = 0; i < 9; i++) {
            float v = (i - 4) / 4F;
            Vec3[] p = new Vec3[10];
            for (int j = 0; j < 10; j++) { float u = j / 9F, d = 3.4F * run * u; p[j] = at.add(way.scale(d - .6)).add(o.scale(v * (1.4 + .25 * u))).add(0, .06 + (.75 - .15 * Math.abs(v)) * (1 - run) * (1 - u) + .35 * (1 - run) * Mth.sin(u * 4), 0); }
            stroke(c, p, .07F, i == 4 ? GOLD : AIR, a * .6F);
        }
    }
    /** Straight down, all of it, and out along the floor. */
    private static void down(Canvas c, Vec3 at, Vec3 to, float s, float t, int seed) {
        float fall = ease(t / 5), a = 1 - smooth(6, 18, t);
        double high = at.y - to.y;
        Under g = under(c, new Vec3(to.x, Math.max(to.y, at.y - 12), to.z));
        for (int i = 0; i < 11; i++) {
            float ang = (i + hash(seed, i)) * TWO_PI / 11, r = s * (.35F + .9F * hash(seed, i + 20));
            Vec3 o = new Vec3(Mth.cos(ang) * r, 0, Mth.sin(ang) * r);
            Vec3[] p = new Vec3[8];
            for (int j = 0; j < 8; j++) { float u = j / 7F; p[j] = at.add(o.scale(.6 + .5 * u)).subtract(0, high * fall * (.15 + .85 * u) * (.75 + .25 * hash(seed, i + 40)), 0); }
            stroke(c, p, .09F, i % 3 == 0 ? SKID : AIR, a * .85F);
        }
        Vec3 floor = new Vec3(to.x, g == null ? to.y : g.y, to.z);
        if (t > 2.5F) gust(c, floor, 2.6F + 1.6F * s, t - 2.5F, 18, seed, SKID);
    }
    /** Air pushed out along the ground from somewhere, and what was lying on it. */
    private static void gust(Canvas c, Vec3 at, float r, float t, float life, int seed, float[] first) {
        float k = ease(t / (life * .7F)), a = 1 - smooth(life * .4F, life, t);
        if (a <= 0) return;
        int n = r > 4 ? 14 : 9;
        for (int i = 0; i < n; i++) {
            float g = (i + hash(seed, i) * .7F) * TWO_PI / n, bend = .55F + .3F * hash(seed, i + 9), far = r * k * (.8F + .3F * hash(seed, i + 30));
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F, q = far * (.5F + .5F * u), w = g + bend * u; p[j] = at.add(Mth.cos(w) * q, .1 + .3 * u * u, Mth.sin(w) * q); }
            stroke(c, p, .08F, i % 4 == 0 ? first : AIR, a * .8F);
        }
        torn(c, at.add(0, .07, 0), UP, r * k, .1F * (1 - .5F * k) + .03F, first == GOLD ? c.glow() ? HOT : GOLD : c.glow() ? EMBER : SKID, a * (c.glow() ? light(c) * .8F : c.soft() ? .7F : 0), seed);
        Under g = under(c, at);
        if (g == null) return;
        for (int i = 0; i < (minimal() ? 3 : 9); i++) {
            float ang = (i + hash(seed, i + 50)) * TWO_PI / 9, far = r * k * (.6F + .5F * hash(seed, i + 60));
            Vec3 q = at.add(Mth.cos(ang) * far, 0, Mth.sin(ang) * far);
            tumble(c, bit(g, seed + i), q.add(0, .1 + 1.1 * Mth.sin((float) Math.PI * Math.min(1, t / life)) * (.4 + .6 * hash(seed, i + 70)), 0), seed + i, t * 1.4F, 1.1F * (1 - smooth(life * .6F, life, t)));
            if (loose(g) && !grassy(g)) dust(c, q.add(0, .2, 0), .2F + .03F * t, .32F * a, colour(c, g), seed + i);
        }
    }
    /** The end of the wake coming round after them, and what it does when it gets there. */
    private static void whip(Canvas c, Vec3 at, Vec3 way, int hand, float t, int seed) {
        float k = Mth.clamp(t / 8, 0, 1), go = k * k * (3 - 2 * k), a = 1 - smooth(9, 22, t);
        Vec3 o = side(way).scale(hand);
        for (int j = 0; j < 6; j++) {
            float r = (float) WakeGeometry.WHIP * (.42F + .116F * j), late = go - .035F * j;
            Vec3[] p = new Vec3[18]; float[] w = new float[18];
            for (int i = 0; i < 18; i++) {
                float u = i / 17F, ang = -1.9F + 3.5F * late - 1.7F * (1 - u) * (.6F + .4F * go), q = r * (.55F + .45F * u);
                p[i] = at.add(way.scale(Mth.cos(ang) * q)).subtract(o.scale(Mth.sin(ang) * q)).add(0, .3 + .16 * j + .18 * Mth.sin(u * 5 + t * .3F), 0);
                w[i] = .2F + .8F * u;
            }
            stroke(c, p, w, .1F + .02F * j, j == 5 ? SKID : j == 0 ? GOLD : AIR, a * (.95F - .08F * j));
        }
        // Crack.
        if (t > 6.5F) {
            float ang = -1.9F + 3.5F * go;
            Vec3 tip = at.add(way.scale(Mth.cos(ang) * WakeGeometry.WHIP)).subtract(o.scale(Mth.sin(ang) * WakeGeometry.WHIP)).add(0, .95, 0);
            hits(c, tip, way.scale(-Mth.sin(ang)).subtract(o.scale(Mth.cos(ang))).normalize(), 1.6F, t - 6.5F, seed);
        }
        burnt(c, at.add(o.scale(-.5)), at.add(way.scale(.6)), .5F, t, 28, .9F);
    }
    /** From there to there, and it's the air between that shows it. */
    private static void dash(Canvas c, Vec3 at, Vec3 to, Vec3 way, float length, float s, float t, int seed) {
        if (length < .05F) { gust(c, at, 1.8F, t, 16, seed, GOLD); return; }
        float a = 1 - smooth(4, 18, t), up = s < .35F ? 0 : .95F * s;
        if (c.solid()) {
            if (s < .5F || minimal()) return;
            for (int i = 0; i < Math.min(14, 3 + length); i++) {
                float u = Math.min(1, hash(seed, i) + t * .03F);
                Vec3 q = at.lerp(to, u).add(side(way).scale((hash(seed, i + 9) * 2 - 1) * 1.1 * s));
                tumble(c, bit(under(c, q), seed + i), q.add(0, .1 + .9 * hash(seed, i + 3) * Mth.sin((float) Math.PI * Math.min(1, t / 17)), 0), seed + i, t * 1.2F, 1.1F * (1 - smooth(12, 19, t)));
            }
            return;
        }
        Vec3[] f = frame(way);
        // Two of gold for them, bending, brightest where they ended up; the rest's the air catching up.
        int n = s < .35F ? 2 : 7;
        for (int i = 0; i < n; i++) {
            float g = i * TWO_PI / n + 1 + seed % 5, r = s * (i < 2 ? .22F : .55F + .5F * hash(seed, i));
            Vec3 o = f[0].scale(Mth.cos(g) * r).add(f[1].scale(Mth.sin(g) * r * .8));
            float from = i < 2 ? smooth(2, 13, t) * .9F : smooth(0, 16, t) * (.5F + .5F * hash(seed, i + 40)), late = i < 2 ? 1 : .8F + .2F * ease(t / 8);
            Vec3[] p = new Vec3[12]; float[] k = new float[12];
            for (int j = 0; j < 12; j++) {
                float u = from + (late - from) * j / 11F;
                p[j] = at.lerp(to, u).add(0, up, 0).add(o.scale(1 + .35 * Mth.sin(u * 5 + g))).add(o.scale(.05 * t * (i < 2 ? 0 : 1)));
                k[j] = (i < 2 ? .25F + .75F * u : .5F + .5F * Mth.sin((float) Math.PI * u)) * near(c, p[j], .8F, 2.4F);
            }
            stroke(c, p, k, s < .35F ? .045F : i < 2 ? .11F * s : .07F * s, i < 2 ? GOLD : AIR, a * (i < 2 ? 1 : .75F));
        }
        if (s >= .5F) torn(c, at.add(0, up, 0), way, s * (.3F + .9F * ease(t / 8)), .06F, AIR, .65F * a * (c.glow() ? light(c) * .4F : 1) * near(c, at.add(0, up, 0), .8F, 2.4F), seed);
    }
    /** Down on their toes, and the ground behind them's going somewhere. */
    private static void winds(Canvas c, Vec3 at, Vec3 way, float s, int seed, float a) {
        float time = c.time(), k = Mth.clamp(s, 0, 1.3F);
        Vec3 o = side(way);
        Under g = under(c, at);
        double y = g == null ? at.y : g.y;
        // Air drawn in from in front, past the hips and out behind.
        for (int i = 0; i < 9; i++) {
            float u0 = (time * (.05F + .05F * k) + hash(i, 3)) % 1, v = (i % 2 == 0 ? 1 : -1) * (.35F + .5F * hash(i, 5)), high = .15F + 1.3F * hash(i, 7);
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = u0 * 1.6F - .8F + .55F * j / 8F, q = u * 2.6F; p[j] = at.subtract(way.scale(q)).add(o.scale(v * (.55 + .8 * u * u))).add(0, high * (1 - .3 * smooth(0, 1, u)), 0); }
            stroke(c, p, .05F + .03F * k, AIR, a * k * .75F * Mth.sin((float) Math.PI * u0));
        }
        // Their heels, burning on the one spot.
        for (int i = -1; i <= 1; i += 2) burnt(c, at.add(o.scale(.14 * i)).add(way.scale(.2)), at.add(o.scale(.17 * i)).subtract(way.scale(.35 + .75 * k)), .16F + .1F * k, 1, 60, a * k);
        for (int i = 0; i < 4; i++) {
            float ang = time * .9F + i * TWO_PI / 4, r = .3F + .3F * k;
            c.ring(new Vec3(at.x, y + .05 + .035 * i, at.z), UP, r + .06F * i, .05F, ang, ang + 1.1F, c.glow() ? HOT : GOLD, a * k * (c.glow() ? light(c) : c.soft() ? .9F : 0));
        }
        if (g == null) return;
        for (int i = 0; i < 8; i++) {
            float u = (time * (.06F + .03F * k) + hash(i, 13)) % 1;
            Vec3 q = new Vec3(at.x, y, at.z).subtract(way.scale(.3 + 2.4 * k * u)).add(o.scale((hash(i, 14) * 2 - 1) * (.2 + .8 * u)));
            tumble(c, bit(g, i), q.add(0, .08 + 1.1 * k * u * (1 - u) * 2, 0), i, time, 1.1F * a * k * (1 - u * .6F));
            if (i < 5) dust(c, q.add(0, .15 + .3 * u, 0), .12F + .4F * u * k, .34F * a * k * (1 - u), grassy(g) ? rgb(0x8A7A5C) : colour(c, g), i);
        }
    }
    /** Two footprints, and everything behind them blown out of the way. */
    private static void off(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        if (way.y > .8) { gust(c, at, 2.4F * s + .6F, t, 22, seed, GOLD); return; }
        Vec3 level = way.multiply(1, 0, 1).lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : way.multiply(1, 0, 1).normalize(), o = side(level);
        boolean ground = Math.abs(way.y) < .3 && under(c, at) != null && at.y - floor(c, at) < .4;
        if (ground) for (int i = -1; i <= 1; i += 2) burnt(c, at.add(o.scale(.16 * i)).subtract(level.scale(.5)), at.add(o.scale(.16 * i)).add(level.scale(.55 + .5 * s)), .26F, t, 32, 1);
        Vec3 mid = at.add(0, ground ? .25 : .7, 0);
        float k = ease(t / 9), a = 1 - smooth(6, 20, t);
        // A fan of it, backwards.
        for (int i = 0; i < 13; i++) {
            float v = (i - 6) / 6F, far = (2.2F + 2.4F * s) * (.7F + .5F * hash(seed, i));
            Vec3 d = way.scale(-Mth.cos(v * .95F)).add(o.scale(Mth.sin(v * .95F))).add(0, ground ? .12 + .35 * hash(seed, i + 9) : (hash(seed, i + 9) - .5) * .9, 0).normalize();
            Vec3[] p = new Vec3[8];
            float curl = (.55F + .5F * hash(seed, i + 30)) * (v < 0 ? -1 : 1);
            for (int j = 0; j < 8; j++) { float u = k * (.25F + .75F * j / 7F); p[j] = mid.add(d.scale(far * u)).add(o.scale(curl * far * .3 * u * u)).add(0, (ground ? .5 * u * u : 0) + .16 * Mth.sin(u * 6 + i), 0); }
            stroke(c, p, .08F + .02F * s, i % 4 == 0 ? GOLD : AIR, a * .85F);
        }
        Vec3 collar = mid.add(0, .6, 0).add(way.scale(.6));
        torn(c, collar, way, (.5F + .8F * Math.min(s, 1)) * k, .1F + .12F * (1 - k), AIR, (1 - smooth(3, 11, t)) * .8F * (c.glow() ? light(c) * .5F : c.soft() ? 1 : 0) * near(c, collar, 1, 3), seed);
        Under g = under(c, at);
        if (g == null || !ground) return;
        for (int i = 0; i < 8; i++) {
            float v = hash(seed, i + 40) * 2 - 1, far = (1.4F + 2.4F * s) * k * (.4F + .8F * hash(seed, i + 50));
            Vec3 q = at.subtract(level.scale(far)).add(o.scale(v * (.3 + .4 * far)));
            tumble(c, bit(g, seed + i), q.add(0, .1 + 1.5 * hash(seed, i + 60) * Mth.sin((float) Math.PI * Math.min(1, t / 20)), 0), seed + i, t * 1.5F, 1.2F * (1 - smooth(14, 22, t)));
            dust(c, q.add(0, .2 + .015 * t, 0), .2F + .035F * t, .36F * (1 - smooth(5, 20, t)), grassy(g) ? rgb(0x8A7A5C) : colour(c, g), seed + i);
        }
    }
    /** Once round somebody. {@code s} of 2 is six blows from six sides. */
    private static void round(Canvas c, Vec3 at, Vec3 from, float s, float t, int seed) {
        boolean six = s == 2;
        float r = six ? 1.5F : Math.max(.9F, s), g0 = (float) Math.atan2(from.z - at.z, from.x - at.x), go = ease(t / 6) * (six ? TWO_PI * 1.9F : TWO_PI * .95F), a = 1 - smooth(5, 15, t);
        for (int j = 0; j < 3; j++) {
            float back = 1.6F + .8F * j;
            Vec3[] p = new Vec3[16]; float[] k = new float[16];
            for (int i = 0; i < 16; i++) { float u = i / 15F, g = g0 + Math.max(0, go - back * (1 - u)); p[i] = at.add(Mth.cos(g) * (r + .16 * j), .35 + .5 * j + .25 * Mth.sin(g * 2 + j), Mth.sin(g) * (r + .16 * j)); k[i] = .15F + .85F * u; }
            stroke(c, p, k, .1F, j == 1 ? GOLD : AIR, a);
        }
        if (six) for (int i = 0; i < 6; i++) {
            float w = t - i * .7F, g = i * TWO_PI * 2 / 6 + (i > 2 ? TWO_PI / 6 : 0) + g0;
            if (w < 0 || w > 9) continue;
            Vec3 o = new Vec3(Mth.cos(g), 0, Mth.sin(g)), mid = at.add(0, .7 + .17 * i, 0);
            stroke(c, bent(mid.add(o.scale(1.7)), mid.add(o.scale(1.7 - 1.45 * ease(w / 2))), new Vec3(0, .12, 0), 7), .11F, GOLD, 1 - smooth(3, 9, w));
        }
    }
    /** One wall of it. */
    private static void clap(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        float u = Mth.clamp(t / 13, 0, 1), d = .8F + ((float) WakeGeometry.CLAP * s - .8F) * ease(u), wide = (float) WakeGeometry.CLAP_WIDE * (.35F + .65F * ease(u * 1.4F)), a = 1 - smooth(8, 20, t);
        Vec3 o = side(way.multiply(1, 0, 1).lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : way.multiply(1, 0, 1).normalize()), up = o.cross(way).normalize();
        if (up.y < 0) up = up.scale(-1);
        Vec3 mid = at.add(0, 1.2, 0).add(way.scale(d));
        // Bowed both ways, like a sail with nobody holding it.
        for (int h = 0; h < 7; h++) {
            float v = h / 3F - 1;
            Vec3[] p = new Vec3[13];
            for (int i = 0; i < 13; i++) { float x = i / 6F - 1; p[i] = mid.add(o.scale(wide * x * Math.sqrt(1 - .45 * v * v))).add(up.scale(1.45 * v * Math.sqrt(1 - .35 * x * x))).subtract(way.scale(.75 * (x * x + v * v) + .06 * Mth.sin(x * 6 + t * .5F + h))); }
            stroke(c, p, .09F, h == 3 ? GOLD : AIR, a * (.95F - .35F * Math.abs(v)));
        }
        for (int i = 0; i < 9; i++) {
            float x = hash(seed, i) * 2 - 1, v = hash(seed, i + 20) * 2 - 1, back = 1.4F + 2.2F * hash(seed, i + 40);
            Vec3 q = mid.add(o.scale(wide * .85 * x)).add(up.scale(1.25 * v)).subtract(way.scale(.75 * (x * x + v * v)));
            stroke(c, bent(q, q.subtract(way.scale(Math.min(back, d - .5))), Vec3.ZERO, 6), .055F, AIR, a * .6F * near(c, q, 1, 3));
        }
        if (c.soft() && t < 3) torn(c, at.add(0, 1.25, 0).add(way.scale(.75)), way, .25F + .3F * t, .06F, AIR, (1 - t / 3) * .8F, seed);
        Under g = under(c, at.add(way.scale(d)));
        if (g != null && Math.abs(way.y) < .4) for (int i = 0; i < 6; i++) {
            Vec3 q = at.add(way.scale(d - .4)).add(o.scale(wide * (i / 2.5 - 1)));
            tumble(c, bit(g, seed + i), new Vec3(q.x, g.y + .15 + .7 * hash(seed, i + 9) * u, q.z), seed + i, t * 1.5F, 1.1F * a);
            if (loose(g)) dust(c, new Vec3(q.x, g.y + .2, q.z), .3F, .3F * a, grassy(g) ? rgb(0x8A7A5C) : colour(c, g), seed + i);
        }
    }
    /** The air goes first: two sheets of it either side of a point. */
    private static void wedge(Canvas c, Vec3 at, Vec3 way, float a) {
        Vec3 o = side(way), tip = at.add(way.scale(1.9));
        float time = c.time(), eyes = near(c, at.add(0, 1.6, 0), .3F, 2.2F) * .75F + .25F;
        for (int hand = -1; hand <= 1; hand += 2) for (int h = 0; h < 5; h++) {
            Vec3[] p = new Vec3[11]; float[] k = new float[11];
            for (int i = 0; i < 11; i++) {
                float u = i / 10F;
                p[i] = tip.subtract(way.scale(4.2 * u)).add(o.scale(hand * (.05 + 2 * Math.pow(u, .75)))).add(0, .1 + .45 * h * (.45 + .55 * u) + .05 * Mth.sin(u * 7 - time * .9F + h), 0);
                k[i] = .55F + .45F * Mth.sin(u * 6 - time * 1.1F + h * 1.7F);
            }
            stroke(c, p, k, .09F, h == 0 ? GOLD : AIR, a * eyes * (.95F - .12F * h));
        }
        Under g = under(c, tip);
        if (g != null && loose(g)) for (int hand = -1; hand <= 1; hand += 2) for (int i = 0; i < 3; i++) {
            float u = (time * .09F + i / 3F) % 1;
            dust(c, new Vec3(0, .2, 0).add(tip.subtract(way.scale(4 * u)).add(o.scale(hand * 1.9 * Math.pow(u, .75)))), .18F + .3F * u, .3F * a * (1 - u), grassy(g) ? rgb(0x8A7A5C) : colour(c, g), i * 2 + hand);
        }
    }
    /** A draught, inwards. */
    private static void tidy(Canvas c, Vec3 at, float s, float t, int seed) {
        float k = ease(t / 20), a = fade(t, 28, 3, 9), r = Math.max(3, s);
        for (int i = 0; i < 13; i++) {
            float g = (i + hash(seed, i)) * TWO_PI / 13, late = Mth.clamp(k * 1.35F - .3F * hash(seed, i + 20), 0, 1);
            Vec3[] p = new Vec3[12];
            for (int j = 0; j < 12; j++) { float u = j / 11F, q = r * (1 - late * (.35F + .6F * u)) * (1 - .1F * u) + .35F, w = g + .8F * late + .5F * u; p[j] = at.add(Mth.cos(w) * q, .08 + .5 * (1 - q / r) * u, Mth.sin(w) * q); }
            stroke(c, p, .07F, i % 5 == 0 ? GOLD : AIR, a * .7F);
        }
        for (int i = 0; i < (minimal() ? 3 : 10); i++) {
            float g = i * 2.4F + .9F * k, q = r * (.35F + .6F * hash(seed, i + 40)) * (1 - .9F * k) + .3F;
            Vec3 p = at.add(Mth.cos(g) * q, 0, Mth.sin(g) * q);
            tumble(c, bit(under(c, p), seed + i), p.add(0, .06 + .3 * Mth.sin((float) Math.PI * k), 0), seed + i, t, 1.1F * a);
        }
    }
    /** Once round the lot of them, and in it all goes. */
    private static void lap(Canvas c, Vec3 at, float s, float t, int seed) {
        float k = ease(t / 9), a = 1 - smooth(9, 24, t);
        for (int i = 0; i < 16; i++) {
            float g = i * TWO_PI / 16 + .4F * k, high = .15F + 1.5F * hash(seed, i);
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F, q = s * (1 - k * (.3F + .62F * u)) + .3F, w = g + .75F * u * k; p[j] = at.add(Mth.cos(w) * q, high * (1 - .4 * u * k) + .4 * u * k, Mth.sin(w) * q); }
            stroke(c, p, .1F, i % 4 == 0 ? SKID : AIR, a * .85F);
        }
        for (int j = 0; j < 3; j++) torn(c, at.add(0, .06 + .5 * j, 0), UP, s * (1 - .1F * j) * (1 - .15F * k), .08F, j == 0 ? c.glow() ? HOT : GOLD : AIR, (1 - smooth(2, 12, t)) * (c.glow() ? light(c) * .7F : c.soft() ? .8F : 0), seed + j);
        if (t > 7) gust(c, at, 2.4F, t - 7, 16, seed, SKID);
    }
    /** Out through the top, and it all comes up after them. */
    private static void top(Canvas c, Vec3 at, float high, float s, float t, int seed) {
        float k = ease(t / 14), a = 1 - smooth(14, 34, t);
        high = Math.max(6, high);
        for (int i = 0; i < 6; i++) {
            float g0 = i * TWO_PI / 6;
            Vec3[] p = new Vec3[44];
            for (int j = 0; j < 44; j++) { float u = j / 43F, y = high * k * u, g = g0 + u * 7 + t * .22F, r = Math.max(.5F, s * (.75F - .5F * u + .35F * (1 - k))); p[j] = at.add(Mth.cos(g) * r, y, Mth.sin(g) * r); }
            stroke(c, p, .13F, i % 3 == 0 ? GOLD : AIR, a * .85F);
        }
        Vec3 out = at.add(0, high * k, 0);
        torn(c, out, UP, .6F + 2.6F * smooth(6, 18, t), .1F, AIR, a * smooth(5, 8, t) * (c.glow() ? light(c) * .4F : c.soft() ? .8F : 0), seed);
        gust(c, at, 3, t, 20, seed, GOLD);
    }
    /** A ring that goes on going round: the air, the bits in it, and whoever it is that's doing it. */
    private static void ring(Canvas c, Vec3 at, float r, float a, int turns, float high) {
        float time = c.time() * turns;
        for (int j = 0; j < 7; j++) {
            float g0 = j * 2.4F + time * (.42F - .02F * j), y = .1F + high * hash(j, 3), q = r * (.86F + .2F * hash(j, 5));
            Vec3[] p = new Vec3[14]; float[] k = new float[14];
            for (int i = 0; i < 14; i++) { float u = i / 13F, g = g0 - turns * 1.9F * (1 - u); p[i] = at.add(Mth.cos(g) * q, y + .12 * Mth.sin(g * 3), Mth.sin(g) * q); k[i] = (.2F + .8F * u) * near(c, p[i], .7F, 2); }
            stroke(c, p, k, .09F, j == 0 ? GOLD : AIR, a * .8F);
        }
        c.ring(at.add(0, .05, 0), UP, r, .07F, 0, TWO_PI, AIR, a * (c.glow() ? light(c) * .25F : c.soft() ? .45F : 0));
        for (int i = 0; i < (minimal() ? 3 : 9); i++) {
            float g = i * 2.4F + time * (.3F + .05F * hash(i, 8)), q = r * (.8F + .3F * hash(i, 9));
            Vec3 p = at.add(Mth.cos(g) * q, 0, Mth.sin(g) * q);
            Under u = under(c, p);
            tumble(c, bit(u, i), p.add(0, .15 + high * .8 * hash(i, 10) * (.6 + .4 * Mth.sin(time * .1F + i)), 0), i, c.time(), 1.1F * a);
            if (i < 5 && u != null && loose(u) && !grassy(u)) dust(c, p.add(0, .25, 0), .35F, .26F * a, colour(c, u), i);
        }
    }
    private static void tight(Canvas c, Vec3 at, float s, float t, float life) {
        float a = fade(t, life, 3, 8), r = Math.max(1.3F, s);
        ring(c, at, r, a, 1, 2.2F);
        // Closer and closer.
        float time = c.time();
        for (int i = 0; i < 3; i++) {
            Vec3[] p = new Vec3[16];
            for (int j = 0; j < 16; j++) { float u = j / 15F, g = i * TWO_PI / 3 + time * .5F + u * 4.2F, q = r * (1 - .55F * u); p[j] = at.add(Mth.cos(g) * q, .15 + 2 * u, Mth.sin(g) * q); }
            stroke(c, p, .08F, i == 0 ? SKID : AIR, a * .75F);
        }
    }
    /** The other one, turning the other way. */
    private static void second(Canvas c, Vec3 at, float s, float a) {
        if (s < 1.5F) { ring(c, at, (float) WakeGeometry.LAP * .62F, a, -1, 2.2F); return; }
        float time = c.time();
        for (int i = 0; i < 9; i++) {
            float g0 = i * TWO_PI / 9 - time * .3F;
            Vec3[] p = new Vec3[16]; float[] k = new float[16];
            for (int j = 0; j < 16; j++) { float u = j / 15F, y = 11 * u, r = .7F + 3.6F * (float) Math.pow(u, 1.35), g = g0 - 2.6F * u + .3F * Mth.sin(time * .05F + i); p[j] = at.add(Mth.cos(g) * r + .5 * u * Mth.sin(time * .06F), y, Mth.sin(g) * r); k[j] = 1 - .45F * u; }
            stroke(c, p, k, .2F, i % 4 == 0 ? GOLD : AIR, a * .75F);
        }
        ring(c, at, 1.7F, a, -1, 1);
    }
    /** Something that isn't falling, being stood on. */
    private static void step(Canvas c, Vec3 at, float t) {
        float k = ease(t / 8), a = 1 - smooth(3, 12, t);
        if (c.solid()) return;
        c.ring(at.add(0, .02, 0), UP, .3F + .6F * k, .045F, 0, TWO_PI, c.glow() ? HOT : GOLD, a * (c.glow() ? light(c) : .85F));
        c.ring(at.add(0, .01, 0), UP, .2F + .3F * k, .03F, 0, TWO_PI, AIR, a * (c.glow() ? light(c) * .4F : .7F));
    }
    /** They've had time to look twice. */
    private static void look(Canvas c, Vec3 at, Vec3 eyes, float s, float t) {
        if (c.solid()) return;
        float a = fade(t, 24, 1.5F, 10), k = ease(t / 16);
        Vec3 way = eyes.subtract(at);
        if (way.lengthSqr() < 1e-3) return;
        way = way.normalize();
        // Rings that hardly move: that's what it looks like from in there.
        for (int j = 0; j < 4; j++) {
            Vec3 q = at.add(way.scale(.35 + .32 * j * (1 + .4 * k)));
            c.ring(q, way, s * (.34F + .2F * j + .12F * k), .035F, 0, TWO_PI, j == 0 ? c.glow() ? HOT : GOLD : AIR, a * (.9F - .17F * j) * (c.glow() ? light(c) * (j == 0 ? 1 : .4F) : 1) * near(c, q, .4F, 1.2F));
        }
        for (int i = 0; i < 6; i++) {
            float g = i * TWO_PI / 6 + .4F;
            Vec3[] f = frame(way);
            Vec3 o = f[0].scale(Mth.cos(g) * .5 * s).add(f[1].scale(Mth.sin(g) * .5 * s)), q = at.add(o).add(way.scale(.15));
            stroke(c, bent(q, q.add(way.scale(.55 + .35 * k)).add(o.scale(.35)), Vec3.ZERO, 5), .035F, i % 3 == 0 ? GOLD : AIR, a * .8F * near(c, q, .5F, 1.5F));
        }
    }
    /** Their friend's water, stood up behind them, as wide as a street. */
    private static void bow(Canvas c, Vec3 at, Vec3 way, float s, int seed) {
        float time = c.time(), high = 4 * Math.min(1, s), wide = 4.2F * (.6F + .4F * Math.min(1, s));
        Vec3 level = way.multiply(1, 0, 1).lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : way.multiply(1, 0, 1).normalize();
        WaterShapes.wave(c, at, level, high, wide, time * .12F, .85F, true, WaterShapes.Look.PLAIN);
    }

    // ---------------------------------------------------------------- Round the world, and what came back with them
    private static void world(Canvas c, Vec3 at, Vec3 way, float t, int seed) {
        way = way.multiply(1, 0, 1).lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : way.multiply(1, 0, 1).normalize();
        Vec3 o = side(way);
        if (t < 34) stop(c, at, way, 1.9F, t * .8F, seed);
        double y = floor(c, at);
        float gone = 1 - smooth(88, 108, t);
        // Sand, out of one side of it and snow out of the other, and it settles where it falls.
        for (int side = -1; side <= 1; side += 2) {
            float[] col = side < 0 ? rgb(0xE3D3A0) : rgb(0xF4F8FC);
            if (!minimal()) for (int i = 0; i < 7; i++) {
                float d = (1.6F + 5 * hash(seed, i + 9 * side)) * ease(t / 16), v = side * (.7F + 1.9F * hash(seed, i + 40)) * ease(t / 14), r = .35F + .045F * Math.min(t, 24);
                dust(c, new Vec3(at.x, y + .3 + r * .4 + .9 * Mth.sin((float) Math.PI * Math.min(1, t / 22)) * hash(seed, i + 60), at.z).add(way.scale(d)).add(o.scale(v)), r, .4F * (1 - smooth(8, 34, t)), col, seed + i);
            }
            if (c.solid()) for (int i = 0; i < 12; i++) {
                float d = (1.2F + 6 * hash(seed, i + 70 * side)) * ease(t / 18), v = side * (.4F + 2.4F * hash(seed, i + 90)) * ease(t / 16), up = 2.2F * hash(seed, i + 110) * Mth.sin((float) Math.PI * Math.min(1, t / (16 + 9 * hash(seed, i))));
                boolean down = t > 16 + 9 * hash(seed, i);
                tumble(c, (side < 0 ? Blocks.SAND : Blocks.SNOW_BLOCK).defaultBlockState(), new Vec3(at.x, y + .05 + up, at.z).add(way.scale(d)).add(o.scale(v)), seed + i, down ? 3 : t * 1.4F, 1.7F * gone);
            }
        }
        // A lot of leaves, and none of them in a hurry any more.
        if (c.solid()) for (int i = 0; i < (minimal() ? 10 : 34); i++) {
            float d = (.6F + 7 * hash(seed, i + 200)) * ease(t / 14), v = (hash(seed, i + 240) * 2 - 1) * 3.6F * ease(t / 18), lands = 34 + 50 * hash(seed, i + 280), top = .8F + 3 * hash(seed, i + 320);
            float up = t < 10 ? top * ease(t / 10) : top * (1 - Mth.clamp((t - 10) / (lands - 10), 0, 1));
            boolean down = t >= lands;
            Vec3 sway = o.scale(down ? 0 : .35 * Mth.sin(t * .16F + i));
            tumble(c, (i % 4 == 0 ? Blocks.CHERRY_LEAVES : i % 4 == 1 ? Blocks.OAK_LEAVES : i % 4 == 2 ? Blocks.SPRUCE_LEAVES : Blocks.JUNGLE_LEAVES).defaultBlockState(), new Vec3(at.x, y + .03 + up, at.z).add(way.scale(d)).add(o.scale(v)).add(sway), seed + i, down ? lands * .5F : t * .55F, 1.5F * gone);
        }
        penguin(c, new Vec3(at.x, y, at.z).add(o.scale(1.5)), way, o, t);
    }
    /** He was asleep. */
    private static void penguin(Canvas c, Vec3 from, Vec3 way, Vec3 o, float t) {
        if (!c.solid() || t < 1) return;
        float slid = ease((t - 1) / 22), up = smooth(30, 37, t), gone = smooth(100, 108, t), s = 1 - gone;
        // On his front, slower and slower; up; and off, without a word.
        float walks = Math.max(0, t - 74), turn = smooth(64, 72, t);
        Vec3 at = from.add(way.scale(5.2 * slid)).add(o.scale(walks * .032));
        float face = (float) Math.atan2(-way.x, way.z), back = (float) Math.atan2(-o.x, o.z);
        // He looks round at whoever did it, for quite a while.
        float yaw = face + (float) Math.PI * smooth(40, 46, t) * (1 - turn) + Mth.wrapDegrees((back - face) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * turn;
        float lie = (1 - up) * 84 * Mth.DEG_TO_RAD, shake = up * (t < 42 ? .3F * Mth.sin(t * 2.6F) * (1 - smooth(37, 42, t)) : 0), waddle = walks > 0 ? .16F * Mth.sin(walks * .75F) : 0;
        float[] black = rgb(0x22262E), white = rgb(0xEDEFEA), beak = rgb(0xE79A2C);
        org.joml.Matrix4f m = new org.joml.Matrix4f().rotateY(-yaw + shake).rotateZ(waddle).rotateX(lie);
        double lift = .12 * (1 - up);
        part(c, at, m, lift, 0, .34F, 0, .19F, .28F, .16F, black, s);
        part(c, at, m, lift, 0, .32F, .055F, .145F, .235F, .125F, white, s);
        // The head comes up off the ground on the way, so he can see what's coming.
        org.joml.Matrix4f h = new org.joml.Matrix4f(m).translate(0, .66F, 0).rotateX(-lie * .8F + .1F * Mth.sin(t * .09F));
        part(c, at, h, lift, 0, .1F, 0, .135F, .125F, .13F, black, s);
        part(c, at, h, lift, 0, .075F, .035F, .1F, .075F, .115F, white, s);
        part(c, at, h, lift, 0, .085F, .175F, .04F, .025F, .07F, beak, s);
        for (int i = -1; i <= 1; i += 2) {
            // One brow each. They're not happy ones.
            org.joml.Matrix4f brow = new org.joml.Matrix4f(h).translate(i * .062F, .145F, .135F).rotateZ(-i * .5F);
            part(c, at, brow, lift, 0, 0, 0, .042F, .012F, .012F, rgb(0x11141A), s);
            part(c, at, h, lift, i * .06F, .108F, .14F, .016F, .018F, .01F, rgb(0x11141A), s);
            float flap = i * (.18F + .9F * (1 - up) + (t > 37 && t < 44 ? .7F * Math.abs(Mth.sin(t * 1.9F)) : 0));
            org.joml.Matrix4f wing = new org.joml.Matrix4f(m).translate(i * .2F, .52F, 0).rotateZ(flap);
            part(c, at, wing, lift, 0, -.16F, 0, .025F, .17F, .08F, black, s);
            org.joml.Matrix4f foot = new org.joml.Matrix4f(m).translate(i * .09F, .035F, .04F + (walks > 0 ? .06F * Mth.sin(walks * .75F) * i : 0));
            part(c, at, foot, lift, 0, 0, .03F, .055F, .022F, .085F, beak, s);
        }
    }
    /** A box on a body turned by {@code m} about its feet. */
    private static void part(Canvas c, Vec3 at, org.joml.Matrix4f m, double lift, float x, float y, float z, float sx, float sy, float sz, float[] col, float s) {
        double[][] k = new double[8][];
        for (int i = 0; i < 8; i++) {
            org.joml.Vector3f v = m.transformPosition(new org.joml.Vector3f(x + ((i & 1) == 0 ? -sx : sx), y + ((i & 2) == 0 ? -sy : sy), z + ((i & 4) == 0 ? -sz : sz)));
            k[i] = new double[]{at.x + v.x * s, at.y + lift + v.y * s, at.z + v.z * s};
        }
        c.hull(k, col, 1);
    }

    private static Vec3[] frame(Vec3 axis) {
        Vec3 u = (Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(axis).normalize();
        return new Vec3[]{u, axis.cross(u).normalize()};
    }
}
