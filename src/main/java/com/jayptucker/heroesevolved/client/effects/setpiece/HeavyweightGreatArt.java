package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.HeavyweightArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.HeavyweightShapes.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Heavyweight's great moves: Pull the Rug, Is That All?, the three Supers, One More, Buckled and Shrug. All of them are the
 * same slate, chalk and real ground as {@link HeavyweightArt}'s, only much more of it, on the clock the server strikes by.
 */
final class HeavyweightGreatArt {
    private static final Vec3 DOWN = new Vec3(0, -1, 0);
    private HeavyweightGreatArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case HEAVY_RUG -> rug(c, a, t);
            case HEAVY_SAG -> sag(c, a, t);
            case HEAVY_HEAP_OUT -> { if (a.seed() < 0) roofFalls(c, a, t); else heapFlies(c, a, t); }
            case HEAVY_ONE_MORE -> oneMore(c, a, t);
            case HEAVY_BUCKLE -> buckle(c, a, t);
            case HEAVY_SHRUG -> shrug(c, a, t);
            case HEAVY_ULT_SWING -> bigSwing(c, a, t);
            case HEAVY_ULT_SKY -> { if (a.seed() < 0) roofHit(c, a, t); else sky(c, a, t); }
            case HEAVY_ULT_HANDS -> { if (a.seed() == 0) clapRound(c, a, t); else handed(c, a, t); }
            default -> {}
        }
    }

    // ---- Pull the Rug

    private record Turf(double along, double across, double top, BlockState state, int id) {}
    private static final Map<Object, List<Turf>> RUGS = new WeakHashMap<>();
    /** The strip of real ground, block by block, laid out along the way it is pulled. */
    private static List<Turf> turf(Canvas c, Active a, Vec3 d, Vec3 side) {
        return RUGS.computeIfAbsent(a, k -> {
            List<Turf> out = new ArrayList<>();
            int half = (int) RUG_HALF;
            for (int i = 0; i <= (int) RUG_LENGTH; i++) for (int j = -half; j < half; j++) {
                double al = i + .5, ac = j + .5;
                Vec3 p = a.origin().add(d.scale(al)).add(side.scale(ac));
                double top = groundY(c, p.x, p.y, p.z);
                BlockPos cell = BlockPos.containing(p.x, top - .05, p.z);
                BlockState s = c.level.getBlockState(cell);
                if (s.isCollisionShapeFullBlock(c.level, cell) && !s.hasBlockEntity()) out.add(new Turf(al, ac, top, s, i * 31 + j));
            }
            return out;
        });
    }
    private static void rug(Canvas c, Active a, float t) {
        Vec3 d = norm(way(a).multiply(1, 0, 1)), side = norm(d.cross(UP));
        float yaw = (float) Math.atan2(d.x, d.z), gone = smooth(RUG_TICKS + 6, RUG_TICKS + 20, t);
        double crest = wave(t);
        // Three chalk lines: it is folded back at their feet, and runs as far as it will be pulled.
        float plan = smooth(0, RUG_PULLS - 1, t), left = 1 - smooth(RUG_WHIPS + 6, RUG_TICKS, t);
        for (int s = -1; s <= 1; s += 2) line(c, a.origin().add(side.scale(RUG_HALF * s)), a.origin().add(side.scale(RUG_HALF * s)).add(d.scale(RUG_LENGTH * plan)), .13, .9F * left, 5 + s);
        if (plan > .9F) line(c, a.origin().add(side.scale(-RUG_HALF)).add(d.scale(RUG_LENGTH)), a.origin().add(side.scale(RUG_HALF)).add(d.scale(RUG_LENGTH)), .13, .9F * left, 9);
        if (c.solid() && t > RUG_PULLS - 3 && gone < 1) {
            // Pulled toward the hands, and then snapped: the crest goes down it, and what it has passed settles again.
            float pull = smooth(RUG_PULLS - 1, RUG_PULLS + 3, t) * (1 - smooth(RUG_WHIPS, RUG_TICKS + 4, t));
            for (Turf q : turf(c, a, d, side)) {
                double off = q.along - crest, wave = t < RUG_WHIPS - 2 ? 0 : off > 0 ? Math.exp(-off * off / 1.7) : Math.exp(-off * off / 5.5);
                float lift = (float) (1.75 * wave + .1 * pull * (1 + .6 * Math.sin(q.along * 1.7 + t * .7))) * (1 - gone);
                // The end in their hands comes right up off the ground.
                float hand = smooth(2.2F, 0, (float) q.along) * fade(t - RUG_PULLS, RUG_WHIPS - RUG_PULLS + 4, 5, 4);
                lift += .9F * hand;
                if (lift < .015F) continue;
                double slope = 1.75 * wave * (off > 0 ? -2 * off / 1.7 : -2 * off / 5.5);
                Vec3 at = a.origin().add(d.scale(q.along - .55 * pull)).add(side.scale(q.across));
                float s = .485F - .06F * Math.min(1, lift), rough = (hash(q.id, 1) - .5F) * .16F * Math.min(1, lift);
                c.block(q.state, new Vec3(at.x, q.top + lift - .3 * s - .13, at.z), s, s * .62F, s, yaw, (float) Math.clamp(-Math.atan(slope) * .8, -.9, .9) + rough, rough);
            }
        }
        if (c.soft() && t > RUG_PULLS) {
            float k = smooth(RUG_PULLS, RUG_PULLS + 4, t) * (1 - gone);
            for (int i = 0; i < 10; i++) {
                Vec3 at = a.origin().add(d.scale(1 + 2 * i));
                c.disc(laid(c, at.x, at.y, at.z).add(0, .04, 0), UP, 2.4F, dim(c, BRUISE), .62F * k * (.5F + .5F * (float) Math.exp(-Math.pow((1 + 2 * i - crest) / 5, 2))), 0);
            }
        }
        // Dust off both edges as it goes by, and slabs driving the crest.
        for (int i = 0; i < 10; i++) for (int s = -1; s <= 1; s += 2) {
            Vec3 at = a.origin().add(d.scale(2 * i + 1)).add(side.scale(RUG_HALF * s));
            crown(c, laid(c, at.x, at.y, at.z), .9F, .55F, t - RUG_WHIPS - (2 * i + 1) * (RUG_TICKS - RUG_WHIPS) / (float) RUG_LENGTH, 15, .42F, .45F, i * 3 + s, null);
        }
        if (t > RUG_WHIPS && crest < RUG_LENGTH) {
            float k = smooth(RUG_WHIPS, RUG_WHIPS + 3, t) * (1 - smooth(RUG_TICKS - 4, RUG_TICKS, t));
            for (int i = 0; i < 3; i++) {
                Vec3 at = a.origin().add(d.scale(crest - 1.5 - .85 * i)).add(0, 1.15 - .3 * i, 0);
                slab(c, at, d.add(0, .35, 0), UP, 1.0 - .08 * i, .07, k * (1 - .2F * i) * clear(c, at, 1.2F));
            }
        }
        Vec3 end = a.origin().add(d.scale(RUG_LENGTH));
        crown(c, end, 2.6F, 1.1F, t - RUG_TICKS, 20, .5F, .4F, 5, d);
        clods(c, end.add(0, .2, 0), 14, t - RUG_TICKS, under(c, end), .16, .34, .13F, 8, d);
    }

    // ---- Is That All?

    private static void sag(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float k = (float) HeavyweightGeometry.sag(t), r = a.scale();
        BlockState of = state(a.seed());
        ring(c, at, r - .4, smooth(0, 12, t), .16, .9F * (1 - smooth(HEAP_CLOSES - 4, HEAP_CLOSES + 6, t)), .6F, 4);
        bowl(c, a, at, r, k, t);
        // Their weight, drawn down through their hands: one step for each.
        for (int i = 0; i < 5; i++) { stack(c, at.add(0, .08, 0), DOWN, 1, 5 + i * 6, t, new Pile(.75 + .1 * i, .06, 1.7, 1, 2.5F)); crown(c, at, 1.4F + .5F * i, .22F, t - 5 - i * 6, 13, .34F, i); }
        // Clods run down the slope from the rim, under everybody's feet.
        if (c.solid() && t < HEAP_CLOSES + 4) for (int i = 0; i < 34; i++) {
            float q = (t * .03F * (.6F + .8F * hash(9, i)) + hash(10, i)) % 1, th = hash(11, i) * TWO_PI, far = r * (1.05F - q);
            float s = (.07F + .09F * hash(12, i)) * k * smooth(0, .15F, q);
            c.block(of, at.add(cos(th) * far, 1.05 * k * Math.pow(far / r, 2) + s, sin(th) * far), s, s, s, i + t * .2F, t * .25F, 0);
        }
        // Then it closes over them, all of it, and nothing moves.
        float shut = smooth(HEAP_CLOSES - 8, HEAP_CLOSES, t);
        if (shut > 0 && t < HEAP_THROWS) heap(c, a, of, at.add(0, heapUp(t), 0), 2.5F, shut, t);
        crown(c, at, 3.6F, 1.1F, t - HEAP_CLOSES, 24, .55F, .5F, 21, null);
        crown(c, at, 3.2F, 1, t - HEAP_STANDS, 20, .5F, .5F, 22, null);
        clods(c, at.add(0, .4, 0), 16, t - HEAP_STANDS, of, .2, .34, .14F, 23, null);
        if (t > HEAP_CLOSES && t < HEAP_STANDS) for (int i = 0; i < 2; i++) {
            // One thump, and another: something in there is not done.
            float e = t - HEAP_CLOSES - 8 - 7 * i;
            crown(c, at, 3.1F, .3F, e, 9, .4F, .5F, 31 + i, null);
        }
    }
    private static double heapUp(float t) { return .35 + 2.6 * smooth(HEAP_STANDS, HEAP_THROWS - 1, t); }
    /** The ground round them drawn down: the rim stands up all the way round, higher the farther the middle has gone. */
    private static void bowl(Canvas c, Active a, Vec3 at, float r, float k, float t) {
        if (k <= .02F) return;
        float gone = 1 - k;
        dent(c, a, at, r, t < HEAP_STANDS ? 40 : 60, 1, 1, gone, false, false, 1.15F);
    }
    /** A heap of ground: lumps packed over a dome, or a ball of it once it is off the ground. */
    private static void heap(Canvas c, Object key, BlockState of, Vec3 mid, float r, float shut, float t) {
        if (!c.solid()) return;
        int n = AuroraShapes.minimal() ? 40 : 74;
        float thump = .12F * (fade(t - HEAP_CLOSES - 8, 6, 1, 5) + fade(t - HEAP_CLOSES - 15, 6, 1, 5));
        for (int i = 0; i < n; i++) {
            float y = 1 - 2 * (i + .5F) / n, th = i * 2.39996F, w = sqrt(1 - y * y);
            float from = 1 + (1 - shut) * (2.1F + hash(3, i)), s = .42F + .26F * hash(4, i);
            Vec3 p = mid.add(cos(th) * w * r * from * (1 + thump), Math.max(-.2, y * r * (.95 + thump) * shut), sin(th) * w * r * from * (1 + thump));
            // From the inside you see out between them.
            double near = p.distanceTo(c.camera());
            s *= smooth(.7F, 1.6F, (float) near) * smooth(0, .3F, shut);
            c.block(hash(5, i) < .3F ? Blocks.COARSE_DIRT.defaultBlockState() : of, p, s, s, s, i, hash(6, i) * 2.5F, hash(7, i) * 2.5F);
        }
    }
    private static void heapFlies(Canvas c, Active a, float t) {
        BlockState of = state(a.seed());
        float k = unit(t / 8), r = a.scale();
        Vec3 from = a.origin().add(0, 1.2, 0), at = flight(from, a.target().add(0, 1, 0), 3, k);
        if (t < 8.5F) {
            if (c.solid()) for (int i = 0; i < 56; i++) {
                float y = 1 - 2 * (i + .5F) / 56, th = i * 2.39996F + t * .3F, w = sqrt(1 - y * y), loose = 1 + .25F * k * hash(3, i), s = .4F + .24F * hash(4, i);
                Vec3 p = at.add(cos(th) * w * 2.2 * loose, y * 2.1 * loose, sin(th) * w * 2.2 * loose);
                s *= smooth(1, 2, (float) p.distanceTo(c.camera()));
                c.block(hash(5, i) < .3F ? Blocks.COARSE_DIRT.defaultBlockState() : of, p, s, s, s, i + t * .1F, hash(6, i) * 2.5F + t * .2F, 0);
            }
            riders(c, at, a.target().subtract(a.origin()).add(0, 4 - 10 * k, 0), 5, fade(t, 9, 1, 3), 1.2);
        }
        float e = t - 8;
        stack(c, a.target().add(0, .1, 0), DOWN, 7, 8, t, new Pile(Math.min(2.4, r * .5), .09, 3, 1, 3));
        crown(c, a.target(), r * 1.05F, 1.7F, e, 28, .6F, .5F, 7, null);
        clods(c, a.target().add(0, .3, 0), 34, e, of, .34, .44, .2F, 9, null);
        clods(c, a.target().add(0, .3, 0), 16, e, Blocks.COARSE_DIRT.defaultBlockState(), .26, .36, .16F, 10, null);
    }

    // ---- One More, Buckled, Shrug

    /** Chalk plates burst off both arms, and what they hold goes up. Behind the chalk the bruise shows. */
    private static void oneMore(Canvas c, Active a, float t) {
        Vec3[] h = hands(c, a);
        Vec3 feet = feet(c, a);
        boolean me = mine(c, a);
        float e = t - 9;
        if (e > 0 && c.soft()) for (int i = 0; i < 26; i++) {
            Vec3 from = h[i & 1].add(0, -.55 * hash(3, i), 0);
            float th = hash(4, i) * TWO_PI, v = .1F + .13F * hash(5, i), s = (.05F + .06F * hash(6, i)) * (1 - smooth(9, 18, e)) * (me ? .6F : 1);
            Vec3 p = from.add(cos(th) * v * e, .09 * e - .016 * e * e, sin(th) * v * e);
            Vec3[] m = frame(new Vec3(cos(i + e * .5F), .5, sin(i + e * .4F)), null);
            WorldwalkingShapes.quad(c, put(p, m, -s, 0, -s), put(p, m, s, 0, -s * .7), put(p, m, s * .8, 0, s), put(p, m, -s * .9, 0, s * .8), dim(c, CHALK), 1, 1, 1, 1);
        }
        for (int s = 0; s < 2; s++) puff(c, h[s], .3F + .05F * Math.max(0, e), .65F * fade(e, 16, 1, 12), 5 + s, CHALK);
        int n = Math.clamp(a.seed(), 1, 9);
        stack(c, feet.add(0, .07, 0), DOWN, Math.min(5, n), 10, t, new Pile(.8, .06, me ? .5 : 1.8, 1.3F, 4));
        crown(c, feet, 1.7F, .5F, e, 18, .5F, .3F, 4, null);
        dent(c, a, feet, 1.9, e, 3, 1.3F, smooth(8, 20, e), false, false);
    }
    /** It comes down on them, slab by slab, and slides off toward whoever is there to take some. */
    private static void buckle(Canvas c, Active a, float t) {
        Vec3 feet = feet(c, a);
        int n = Math.clamp(a.seed(), 2, 8);
        float every = 12F / n, slide = smooth(24, 38, t);
        Vec3 side = norm(way(a).cross(UP));
        boolean me = mine(c, a);
        for (int i = 0; i < n; i++) {
            float e = t - 1 - i * every;
            if (e < -4) continue;
            double fall = e < 0 ? 2.2 * Math.pow(-e / 4, 1.5) : 0, out = slide * (.5 + .28 * i);
            Vec3 at = feet.add(0, 1.0 - .2 * smooth(0, 14, t) + .13 * i + fall - slide * (.9 + .13 * i), 0).add(side.scale(out * (i % 2 == 0 ? 1 : -1)));
            slab(c, at, UP.add(side.scale(slide * .7 * (i % 2 == 0 ? 1 : -1))), null, me ? .5 : .62, .055, smooth(-4, -1, e) * (1 - smooth(32, 40, t)) * clear(c, at, 1));
            crown(c, feet, .9F + .2F * i, .22F, e, 13, .36F, i);
        }
        dent(c, a, feet, a.scale(), t - 13, 4, 1.2F, smooth(24, 38, t), false, false);
        crown(c, feet, a.scale(), .9F, t - 13, 24, .55F, .35F, 9, null);
        clods(c, feet.add(0, .2, 0), 18, t - 13, under(c, feet), .22, .28, .12F, 6, null);
    }
    /** All of it straightened out of at once: the slabs on their back go off every way. */
    private static void shrug(Canvas c, Active a, float t) {
        int n = Math.clamp(a.seed(), 4, 10);
        float e = t - 8;
        for (int i = 0; i < n; i++) {
            float th = (float) i / n * TWO_PI + .3F;
            Vec3 way = new Vec3(cos(th), 0, sin(th));
            if (e < 0) { slab(c, a.origin().add(0, 1.5 + .12 * i, 0), UP, null, .55, .05, smooth(0, 4, t) * clear(c, a.origin().add(0, 1.6, 0), .9F)); continue; }
            Vec3 at = a.origin().add(way.scale(.8 + 4.2 * easeOut(e / 9))).add(0, 1.3 + .7 * sin(Math.min(1, e / 9) * PI) - 1.1 * smooth(4, 9, e), 0);
            slab(c, at, way.add(0, -.4 + .1 * e, 0), UP, .62, .06, (1 - smooth(9, 15, e)) * clear(c, at, 1.2F));
        }
        crown(c, a.origin(), a.scale(), 1.1F, e, 24, .6F, .3F, 6, null);
        dent(c, a, a.origin(), a.scale() * .8, e, 2, 1.4F, smooth(18, 30, e), false, false);
        clods(c, a.origin().add(0, .2, 0), 14, e, under(c, a.origin()), .26, .24, .11F, 7, null);
    }

    // ---- The Big Swing

    private static Vec3 round(Vec3 facing, Vec3 side, double angle) { return facing.scale(Math.cos(angle)).add(side.scale(Math.sin(angle))); }
    private static BlockState leaves(BlockState log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        String name = id.getPath().replace("stripped_", "").replace("_log", "_leaves").replace("_wood", "_leaves").replace("_stem", "_wart_block").replace("crimson_wart", "nether_wart");
        BlockState s = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), name)).defaultBlockState();
        return s.isAir() ? Blocks.OAK_LEAVES.defaultBlockState() : s.hasProperty(LeavesBlock.PERSISTENT) ? s.setValue(LeavesBlock.PERSISTENT, true) : s;
    }
    private static void bigSwing(Canvas c, Active a, float t) {
        Vec3 f = norm(way(a).multiply(1, 0, 1)), side = new Vec3(-f.z, 0, f.x), feet = feet(c, a), root = a.origin();
        boolean tree = a.scale() > 1.5F;
        BlockState of = state(a.seed());
        float s0 = SWING_LIFTS, s1 = SWING_LIFTS + SWING_ROUND, dn = SWING_LANDS;
        double ang = -swing(t);
        // The circle it will go round, and then the line it will come down.
        ring(c, laid(c, feet.x, feet.y, feet.z), SWING_REACH - .5, smooth(s0 - 14, s0 - 1, t), .17, .85F * (1 - smooth(s1, s1 + 9, t)), (float) Math.atan2(f.z, f.x), 6);
        float plan = smooth(s1, s1 + 10, t), pa = .9F * (1 - smooth(dn - 1, dn + 4, t));
        if (plan > 0) for (int s = -1; s <= 1; s += 2) line(c, feet.add(f.scale(.8)).add(side.scale(1.9 * s)), feet.add(f.scale(.8 + SWING_LINE * plan)).add(side.scale(1.9 * s)), .15, pa, 5 + s);

        // Where the trunk is: standing, then hauled up out of the ground, round, up over the shoulder and down.
        Vec3 hand = feet.add(0, 1.15, 0), dir = f, foot;
        double el = 0, up = smooth(s0 - 9, s0, t);
        if (t > s1) { double lift = smooth(s1, dn - 10, t), fall = unit((t - (dn - 5)) / 5F); el = 1.95 * lift * (1 - fall * fall); hand = feet.add(0, 1.15 + .75 * lift * (1 - fall) - .75 * fall * fall, 0); }
        Vec3 level = round(f, side, ang);
        dir = level.scale(Math.cos(el)).add(0, Math.sin(el), 0);
        foot = hand.add(dir.scale(.5));
        if (t < s0) {
            double pull = smooth(4, s0 - 8, t), wob = .05 * Math.sin(t * 1.3) * (1 - up);
            Vec3 stand = tree ? root : root.add(0, -8.5 * (1 - smooth(3, 13, t)), 0);
            dir = norm(UP.add(f.scale(wob)).lerp(f, up * up));
            foot = stand.add(0, .5 * pull, 0).lerp(hand.add(dir.scale(.5)), up);
        }
        float gone = smooth(dn + 18, dn + 32, t);
        if (gone < 1 && c.solid()) {
            float yaw = (float) Math.atan2(dir.x, dir.z), pitch = (float) Math.acos(Math.clamp(dir.y, -1, 1));
            Vec3 across = norm(Math.abs(dir.y) > .98 ? side : dir.cross(UP)), over = across.cross(dir);
            int n = 9;
            for (int i = 0; i < n; i++) {
                Vec3 p = foot.add(dir.scale(i * .95));
                if (!tree && p.y < a.origin().y - 1 && t < 14) continue;
                float s = (tree ? .44F : .5F - .012F * i) * (1 - gone);
                if (p.distanceTo(c.camera()) < 1.1) continue;
                if (!tree) p = p.add(across.scale((hash(3, i) - .5) * .16)).add(over.scale((hash(4, i) - .5) * .16));
                c.block(i == 0 && !tree ? of : tree ? of : i < 6 ? Blocks.STONE.defaultBlockState() : of, p, s, .49F * (1 - gone), s, yaw, pitch, 0);
            }
            if (tree) {
                BlockState leaf = leaves(of);
                for (int i = 0; i < 30; i++) {
                    double l = 6 + 3.6 * hash(5, i), th = hash(6, i) * TWO_PI, r = .8 + 1.3 * hash(7, i);
                    // They trail behind it as it goes round.
                    Vec3 lag = t > s0 && t < s1 ? round(f, side, ang - Math.PI / 2).scale(.5 * hash(8, i)) : Vec3.ZERO;
                    Vec3 p = foot.add(dir.scale(l)).add(across.scale(Math.cos(th) * r)).add(over.scale(Math.sin(th) * r)).add(lag);
                    c.block(leaf, p, .5F * (1 - gone), .5F * (1 - gone), .5F * (1 - gone), yaw, pitch, i);
                }
                // The roots, with earth still in them.
                for (int i = 0; i < 7; i++) {
                    double th = i / 7.0 * TWO_PI;
                    Vec3 p = foot.add(dir.scale(-.45 - .15 * hash(9, i))).add(across.scale(Math.cos(th) * .5)).add(over.scale(Math.sin(th) * .5));
                    if (t > s0 - 9) c.block(Blocks.ROOTED_DIRT.defaultBlockState(), p, .2F * (1 - gone), .26F * (1 - gone), .2F * (1 - gone), yaw + i, pitch + .4F, 0);
                }
            }
        }
        // Out of the ground it comes with a good deal of it.
        BlockState earth = under(c, root);
        crown(c, root, 1.9F, 1, t - (s0 - 9), 22, .55F, .6F, 5, null); clods(c, root.add(0, .2, 0), 18, t - (s0 - 9), earth, .18, .32, .15F, 6, null);
        crown(c, root, 1.2F, .3F, t - 5, 14, .4F, .6F, 7, null);
        // Round: slabs strung out behind the sweep.
        if (t > s0 + 3 && t < s1 + 3) for (int i = 1; i <= 5; i++) {
            Vec3 q = round(f, side, ang - .17 * i);
            Vec3 at = feet.add(0, 1.15, 0).add(q.scale(5.6));
            slab(c, at, round(f, side, ang - .17 * i + Math.PI / 2), UP, 1.05, .07, .9F * (1 - i / 7F) * smooth(s0 + 3, s0 + 9, t) * (1 - smooth(s1 - 3, s1 + 3, t)) * clear(c, at, 1.5F));
        }
        if (t > s0 + 2 && t < s1 + 16) for (int i = 0; i < 12; i++) {
            float th = i / 12F * TWO_PI, when = s0;
            while (when < s1 && -swing(when) < th) when += .5F;
            Vec3 at = feet.add(round(f, side, th).scale(SWING_REACH - 1));
            crown(c, laid(c, at.x, at.y, at.z), 1.5F, .35F, t - when, 14, .32F, .3F, i, round(f, side, th + Math.PI / 2));
        }
        // Down: all the way along the line.
        for (int i = 0; i < 6; i++) {
            Vec3 at = feet.add(f.scale(1.8 + i * 2)), low = laid(c, at.x, at.y, at.z);
            stack(c, low.add(0, .75, 0), DOWN, 3, dn + i * .4F, t, new Pile(.95 * clear(c, low.add(0, 1, 0), 1.2F), .08, 2.4, 1.4F, 3));
            crown(c, low, 2.3F, 1.5F, t - dn - i * .4F, 30, .5F, .4F, i, null);
        }
        clods(c, feet.add(f.scale(7)).add(0, .3, 0), 34, t - dn, earth, .42, .42, .16F, 11, null);
        if (tree && c.solid() && t > dn && t < dn + 34) for (int i = 0; i < 16; i++) clodLeaf(c, leaves(of), feet.add(f.scale(6 + 4 * hash(1, i))), t - dn, i);
    }
    private static void clodLeaf(Canvas c, BlockState leaf, Vec3 at, float e, int i) {
        float th = hash(2, i) * TWO_PI, v = .1F + .16F * hash(3, i), s = .16F * (1 - smooth(20, 34, e));
        c.block(leaf, at.add(cos(th) * v * e, Math.max(.1, .5 + .24 * e - .012 * e * e), sin(th) * v * e), s, s, s, i + e * .1F, e * .12F, 0);
    }

    // ---- Hold Up the Sky

    /** How often each holder's roof has been hit, and when last: the blows come as pieces of their own. */
    private static final Map<Integer, float[]> HITS = new HashMap<>();

    private static void sky(Canvas c, Active a, float t) {
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        int key = body == null ? 0 : body.getId();
        if (t < 2) HITS.remove(key);
        float[] hit = HITS.getOrDefault(key, new float[]{0, -100});
        Vec3 f = norm(way(a).multiply(1, 0, 1)), feet = feet(c, a);
        float r = a.scale(), lifts = SKY_LIFTS, throwsAt = SKY_TICKS + 14;
        // A square on the ground first, so everybody sees what is coming up.
        float sq = smooth(1, 9, t), fa = .95F * (1 - smooth(lifts - 4, lifts, t));
        Vec3[] q = {a.origin().add(-r, 0, -r), a.origin().add(r, 0, -r), a.origin().add(r, 0, r), a.origin().add(-r, 0, r)};
        for (int i = 0; i < 4; i++) { float k = unit(sq * 4 - i); if (k > .05F) line(c, q[i], q[i].lerp(q[(i + 1) % 4], k), .16, fa, i + 2); }
        if (t < lifts - 7 || t > throwsAt) return;
        float since = (float) (c.level.getGameTime() % 100000) + c.partial - hit[1], jolt = since < 0 ? 0 : fade(since, 10, .5F, 9);
        double up = smooth(lifts - 7, lifts + 2, t), sink = Math.min(.7, hit[0] * .05), y = lerp(up, -.45, 3.12 - sink - .22 * jolt);
        float wind = smooth(throwsAt - 8, throwsAt, t), rock = .03F * jolt * sin(since * 1.7F) + .012F * sin(t * .11F);
        Vec3 mid = feet.add(0, y + .3 * wind, 0).add(f.scale(-.5 * wind));
        roof(c, state(a.seed()), mid, r, rock + (float) (f.x > 0 ? 1 : -1) * 0, t, up, body != null && ConjureArt.self(body));
        crown(c, a.origin(), r * 1.15F, 1.1F, t - lifts + 5, 26, .5F, .55F, 3, null);
        dent(c, a, feet, 2.2, t - lifts, 3, 1.5F, smooth(SKY_TICKS + 6, SKY_TICKS + 24, t), false, false);
        // Dust sifts down from the edges while it is held.
        if (c.soft() && up > .9) for (int i = 0; i < 14; i++) {
            float o = (t * .021F + hash(4, i)) % 1, th = hash(5, i) * 4;
            Vec3 e = edge(mid, r, th);
            c.line(e.add(0, -.4 - 2.4 * o, 0), e.add(0, -.4 - 2.4 * o - .3, 0), .05F, dim(c, mix(CHALK_D, EARTH, .5F)), .45F * sin(PI * o), 0);
        }
    }
    private static Vec3 edge(Vec3 mid, float r, float k) {
        int s = (int) k; double u = (k - s) * 2 * r - r;
        return switch (s) { case 0 -> mid.add(u, 0, -r); case 1 -> mid.add(r, 0, u); case 2 -> mid.add(-u, 0, r); default -> mid.add(-r, 0, -u); };
    }
    /** The roof itself: a square of real ground nine blocks each way, two deep, ragged underneath, cracking where it has been hit. */
    private static void roof(Canvas c, BlockState of, Vec3 mid, float r, float rock, float t, double k, boolean me) {
        if (!c.solid()) return;
        BlockState low = of.is(Blocks.GRASS_BLOCK) || of.is(Blocks.PODZOL) || of.is(Blocks.MYCELIUM) ? Blocks.DIRT.defaultBlockState() : of;
        int n = Math.round(r * 2);
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            double px = x + .5 - r, pz = z + .5 - r;
            int id = x * 31 + z;
            // Its edges come up last, like anything lifted by its middle.
            double far = Math.max(Math.abs(px), Math.abs(pz)) / r, y = -.35 * (1 - k) * far - .05 * far * far + rock * px + rock * .6 * pz;
            Vec3 at = mid.add(px, y + .5, pz);
            c.block(of, at, .5F, .5F, .5F, 0, rock * .6F, -rock);
            if (hash(id, 1) < .82F - .35F * (float) far) {
                float s = .34F + .14F * hash(id, 2), d = .2F + .28F * hash(id, 3);
                c.block(low, at.add((hash(id, 4) - .5) * .2, -.5 - d * .7, (hash(id, 5) - .5) * .2), s, d, s, 0, 0, 0);
            }
        }
    }
    private static void roofHit(Canvas c, Active a, float t) {
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        int key = body == null ? 0 : body.getId(), n = -a.seed();
        if (t < 4) HITS.put(key, new float[]{Math.max(n, HITS.getOrDefault(key, new float[]{0, 0})[0]), (a.start() % 100000)});
        Vec3 at = a.origin().add(0, 1.05, 0);
        stack(c, at, DOWN, Math.min(6, 2 + n / 3), 0, t, new Pile(.8, .08, 2, 1.3F, 3));
        crown(c, at, 2, .8F, t, 20, .5F, .3F, n, null);
        clods(c, at, 8, t, Blocks.STONE.defaultBlockState(), .22, .3, .14F, n, null);
        // It goes all the way down through them.
        if (body != null) crown(c, body.getPosition(c.partial), 1.8F, .3F, t - 2, 15, .4F, .3F, n + 3, null);
    }
    private static void roofFalls(Canvas c, Active a, float t) {
        BlockState of = state(-a.seed());
        float k = unit(t / 9), r = a.scale();
        Vec3 at = flight(a.origin(), a.target().add(0, .1, 0), 2.6, k), d = norm(a.target().subtract(a.origin()).multiply(1, 0, 1));
        if (t < 26) roof(c, of, at.add(0, -.9 * smooth(12, 26, t), 0), r, .22F * sin(PI * k) * (d.x > 0 ? -1 : 1), t, 1, false);
        if (t < 9) riders(c, at.add(0, 1.4, 0), DOWN, 4, k, 1.6);
        stack(c, a.target().add(0, 1.15, 0), DOWN, 6, 9, t, new Pile(2.4, .09, 3, 1, 3));
        crown(c, a.target(), r * 1.4F, 2, t - 9, 27, .6F, .45F, 5, null);
        clods(c, a.target().add(0, .6, 0), 34, t - 9, of, .4, .42, .18F, 6, null);
    }

    // ---- Many Hands

    private static void clapRound(Canvas c, Active a, float t) {
        Vec3[] h = hands(c, a);
        Vec3 mid = h[0].lerp(h[1], .5), feet = feet(c, a);
        float e = t - HANDS_CLAP;
        if (e < 0) { for (int s = 0; s < 2; s++) puff(c, h[s], .16F, .5F * smooth(0, 5, t), 3 + s, CHALK); return; }
        if (e > 30 || !c.soft()) return;
        crown(c, feet, 2.6F, .5F, e, 22, .45F, .1F, 4, null);
        // Out of the clap in every way at once, low, at everybody's hands.
        for (int i = 0; i < 40; i++) {
            float th = i * 2.39996F, far = (1.2F + 5.5F * hash(3, i)) * easeOut(e / 13);
            Vec3 p = mid.add(cos(th) * far, (hash(4, i) - .35) * .7 * Math.min(1, far * .4) - .012 * e, sin(th) * far);
            puff(c, p, .22F + .045F * e, .55F * (1 - smooth(7, 24, e)) * clear(c, p, .8F), i, CHALK);
        }
    }
    /** Chalk on a friend's hands: it comes over in an arc, and lands in both. */
    private static void handed(Canvas c, Active a, float t) {
        if (t > 40) return;
        Vec3[] h = hands(c, a);
        Vec3 from = a.target().add(0, 1.3, 0);
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < 6; i++) {
                float k = unit((t - i * .7F) / 9);
                if (k <= 0 || k >= 1) continue;
                puff(c, flight(from, h[s], 1.6, k), .22F - .02F * i, .7F * (1 - .12F * i), s * 9 + i, CHALK);
            }
            puff(c, h[s], .2F + .03F * Math.max(0, t - 9), .7F * fade(t - 8, 18, 1, 14), 31 + s, CHALK);
        }
        stack(c, feet(c, a).add(0, .07, 0), DOWN, 2, 10, t, new Pile(mine(c, a) ? .6 : .5, .055, mine(c, a) ? .5 : 1.4, 1.6F, 3));
    }
}
