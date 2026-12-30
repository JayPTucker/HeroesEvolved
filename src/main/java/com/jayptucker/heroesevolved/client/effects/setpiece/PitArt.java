package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientPits;
import com.jayptucker.heroesevolved.phasing.EarthGeometry;
import com.jayptucker.heroesevolved.phasing.GeoGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * The holes a geokinetic's stone leaves ({@code phasing/Pits}). A dug one is really there, so only its jade edge and its shutting are
 * drawn. One in ground nobody may dig (or that somebody built) is drawn on top of it, and has depth all the same: each layer of
 * it is its outline pulled toward the point under the eye, which is just what a floor further down looks like from up there, cut off
 * at the edge of the hole.
 */
final class PitArt {
    private static final int LAYERS = 5;
    private PitArt() {}

    static boolean live() { return ClientPits.any(); }

    static void drawLive(Canvas c) {
        for (ClientPits.Hole h : ClientPits.all()) {
            if (h.now == null || h.middle.distanceToSqr(c.camera()) > 9216) continue;
            float t = h.age(c.partial());
            switch (h.state) {
                case WARNED -> warned(c, h, t);
                case OPEN -> open(c, h, t);
                case SHUTTING -> shutting(c, h, t);
                case SHUT -> shut(c, h, t);
            }
        }
    }

    /** The line runs round it, and the ground in it has already begun to give. */
    private static void warned(Canvas c, ClientPits.Hole h, float t) {
        float k = h.warn(c.partial());
        line(c, h, k, .55F + .45F * k);
        if (c.soft()) for (ClientPits.Edge e : h.rim) c.line(e.a().add(0, .02, 0), e.b().add(0, .02, 0), .1F, EarthArt.CRACK, .6F * k, .6F * k);
        List<BlockPos> cells = h.now.cells();
        if (k > .4F) for (int i = 0; i < cells.size(); i++) {
            int seed = h.id * 31 + i;
            if (hash(seed, 1) > .5F || cells.size() > 30 && i % 3 != 0) continue;
            EarthArt.crack(c, top(cells.get(i)).subtract(hash(seed, 2) * .6 - .3, 0, .3), hash(seed, 3) * Mth.TWO_PI, .75F * (k - .4F) / .6F, seed, .4F * k, k);
        }
    }

    private static void open(Canvas c, ClientPits.Hole h, float t) {
        float down = Mth.clamp(t / 4, 0, 1);
        down = 1 - (1 - down) * (1 - down);
        ground(c, h, h.now.depth() * down, 1);
        // A thin seam of jade is left in the edge of it: this one is somebody's, and can shut.
        float left = 1 - smooth(0, 12, t);
        line(c, h, 1, .16F + .06F * Mth.sin((c.level.getGameTime() % 24000 + c.partial()) * .12F) + .8F * left);
        if (t < 14) lip(c, h, t, 14, .5F);
    }

    private static void shutting(Canvas c, ClientPits.Hole h, float t) {
        float left = h.due - t, up = 1 - Mth.clamp(left / GeoGeometry.CLOSES, 0, 1);
        up *= up;
        ground(c, h, h.now.depth() * (1 - up), 1);
        line(c, h, h.warn(c.partial()), 1);
        // The last of it: the very ground that was there, coming up level.
        if (h.now.dug() && up > 0 && c.solid()) {
            List<BlockPos> cells = h.now.cells();
            for (int i = 0; i < cells.size(); i++) {
                Vec3 at = top(cells.get(i)).add(0, -.5 - h.now.depth() * (1 - up), 0);
                c.block(EarthGeometry.construct(h.blocks.get(i)), at, .49F, .5F, .49F, 0, 0, 0);
            }
        }
    }

    /** Shut: the edge flashes and goes, dust squeezes out along it, and if it was meant the ground jumps. */
    private static void shut(Canvas c, ClientPits.Hole h, float t) {
        float k = 1 - smooth(0, h.hard ? ClientPits.SETTLES : 9, t);
        if (k <= 0) return;
        if (c.soft()) for (ClientPits.Edge e : h.rim) c.line(e.a().add(0, .02, 0), e.b().add(0, .02, 0), .12F, EarthArt.CRACK, .8F * k, .8F * k);
        line(c, h, 1, h.hard ? k : .4F * k);
        lip(c, h, t, h.hard ? ClientPits.SETTLES : 9, h.hard ? 1 : .35F);
    }

    /** Dust and lumps along the edge, thrown out from it. */
    private static void lip(Canvas c, ClientPits.Hole h, float t, float life, float much) {
        int every = Math.max(1, h.rim.size() / (EarthArt.minimal() ? 8 : 24));
        for (int i = 0; i < h.rim.size(); i += every) {
            ClientPits.Edge e = h.rim.get(i);
            int seed = h.id * 17 + i;
            Vec3 at = e.a().lerp(e.b(), hash(seed, 1));
            float go = 1 - (float) Math.pow(1 - Mth.clamp(t / life, 0, 1), 2);
            EarthArt.dust(c, at.add(e.out().scale(.2 + 1.1 * go * much)).add(0, .12 + .25 * go * much, 0), (.18F + .35F * go) * (.6F + .4F * much), .5F * much * (1 - smooth(life * .3F, life, t)), seed & 7);
            float r = hash(seed, 2);
            if (r > .3F + .5F * much || t > life * .8F) continue;
            Vec3 p = at.add(e.out().scale(.1 + (.05 + .07 * r) * t)).add(0, .1 + (.16 + .2 * r) * much * t - .028 * t * t, 0);
            if (p.y > at.y - .1) EarthArt.chunk(c, p, .07F + .08F * r, seed, t * .3F, t * .2F, EarthArt.ground(c, at.add(e.out())), 1 - smooth(life * .5F, life * .8F, t), seed);
        }
    }

    /** The jade line, {@code run} of the way round from both ends. */
    private static void line(Canvas c, ClientPits.Hole h, float run, float alpha) {
        if (!c.glow() || alpha <= .003F || run <= 0) return;
        int n = h.rim.size();
        float reach = run * n / 2;
        for (int i = 0; i < n; i++) {
            float from = Math.min(i, n - 1 - i), k = Mth.clamp(reach - from, 0, 1);
            if (k <= 0) continue;
            ClientPits.Edge e = h.rim.get(i);
            boolean back = i >= n / 2;
            Vec3 a = (back ? e.b() : e.a()).add(0, .035, 0), b = a.lerp((back ? e.a() : e.b()).add(0, .035, 0), k);
            c.line(a, b, .16F, EarthArt.JADE_DEEP, .4F * alpha, .4F * alpha);
            c.line(a, b, .06F, EarthArt.JADE, .85F * alpha, .85F * alpha);
            c.line(a, b, .02F, EarthArt.JADE_PALE, .9F * alpha, .9F * alpha);
        }
    }

    /** What is seen looking into it, {@code depth} deep now. */
    private static void ground(Canvas c, ClientPits.Hole h, float depth, float alpha) {
        if (!c.soft() || depth <= .02F) return;
        List<BlockPos> cells = h.now.cells();
        if (h.now.dug()) {
            // It is really there; the light only takes a while to get down it.
            for (BlockPos cell : cells) if (c.level.getBlockState(cell).isAir()) {
                double y = cell.getY() + 1.012 - h.now.depth();
                rect(c, cell.getX(), cell.getZ(), cell.getX() + 1, cell.getZ() + 1, y, EarthArt.CRACK, .42F * alpha);
            }
            return;
        }
        Vec3 eye = c.camera();
        for (int i = 0; i < cells.size(); i++) {
            BlockPos cell = cells.get(i);
            double y = cell.getY() + 1, high = eye.y - y;
            if (high < .05) continue;
            BlockState state = h.blocks.get(i);
            int map = state.getMapColor(c.level, cell).col;
            float[] soil = mix(map == 0 ? EarthArt.GREY : rgb(map), EarthArt.SOIL, .55F), lit = new float[3];
            for (int k = 0; k < LAYERS; k++) {
                float d = depth * k / (LAYERS - 1), dark = k == LAYERS - 1 ? .3F : .78F - .4F * k / (LAYERS - 1) - (k % 2) * .06F;
                c.lit(0, 1, 0, new float[]{soil[0] * dark, soil[1] * dark, soil[2] * dark}, lit);
                double s = high / (high + d), up = y + .012 + .003 * k;
                if (k == 0) { rect(c, cell.getX(), cell.getZ(), cell.getX() + 1, cell.getZ() + 1, up, lit, alpha); continue; }
                // What of the outline at that depth shows through this cell.
                for (BlockPos o : cells) {
                    double x0 = eye.x + (o.getX() - eye.x) * s, z0 = eye.z + (o.getZ() - eye.z) * s;
                    double ax = Math.max(cell.getX(), x0), az = Math.max(cell.getZ(), z0), bx = Math.min(cell.getX() + 1, x0 + s), bz = Math.min(cell.getZ() + 1, z0 + s);
                    if (ax < bx && az < bz) rect(c, ax, az, bx, bz, up, lit, alpha);
                }
            }
        }
    }

    private static void rect(Canvas c, double x0, double z0, double x1, double z1, double y, float[] col, float alpha) {
        c.v(x0, y, z0, col, alpha); c.v(x0, y, z1, col, alpha); c.v(x1, y, z1, col, alpha);
        c.v(x0, y, z0, col, alpha); c.v(x1, y, z1, col, alpha); c.v(x1, y, z0, col, alpha);
    }

    private static Vec3 top(BlockPos cell) { return new Vec3(cell.getX() + .5, cell.getY() + 1, cell.getZ() + .5); }

    // ---- The big ones

    /** Broken Ground: everything round them in slabs of three, the joints lit, and each a little out of true. */
    static void broken(Canvas c, SetPieceClient.Active a, float t) {
        float life = a.piece().ticks, r = a.scale(), f = EarthArt.fade(t, life, 4, 8);
        Vec3 o = a.origin();
        int n = (int) Math.ceil(r / 3), bx = Mth.floor(o.x), bz = Mth.floor(o.z);
        // The first of these is the ground breaking; the rest only keep it lit.
        boolean first = r <= GeoGeometry.BROKEN + .2;
        float run = first ? r * smooth(0, 12, t) : r;
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double cx = bx + x * 3 - 1, cz = bz + z * 3 - 1, far = Math.hypot(cx + 1.5 - o.x, cz + 1.5 - o.z);
            if (far > run) continue;
            int seed = x * 73 + z * 151;
            BlockPos under = surface(c, BlockPos.containing(cx + 1.5, o.y, cz + 1.5));
            if (under == null) continue;
            double y = under.getY() + 1.03;
            float edge = 1 - smooth(r * .7F, r, (float) far), beat = .5F + .5F * Mth.sin(t * .35F - (float) far * .5F);
            Vec3 p = new Vec3(cx, y, cz), q = p.add(3, 0, 0), s = p.add(0, 0, 3);
            if (c.soft()) { c.line(p, q, .16F, EarthArt.CRACK, .85F * f * edge, .85F * f * edge); c.line(p, s, .16F, EarthArt.CRACK, .85F * f * edge, .85F * f * edge); }
            if (c.glow()) {
                float g = f * edge * (.25F + .45F * beat);
                c.line(p, q, .07F, EarthArt.JADE, g, g); c.line(p, s, .07F, EarthArt.JADE, g, g);
            }
            if (first && t < 16 && hash(seed, 1) < .5F) {
                float age = t - (float) far * .7F;
                if (age > 0 && age < 9) EarthArt.dust(c, p.add(1.5, .2, 1.5), .5F + .05F * age, .35F * (1 - age / 9), seed & 7);
            }
        }
        if (first) EarthArt.seam(c, o.add(0, .06, 0), UP, run, .1F, 0, Mth.TWO_PI, 1 - smooth(6, 14, t));
    }

    /** Earthquake: a jolt out through the whole floor, the ground thrown up behind the front of it. */
    static void quake(Canvas c, SetPieceClient.Active a, float t) {
        float r = a.scale(), run = r * (1 - (float) Math.pow(1 - Mth.clamp(t / 14, 0, 1), 2)), f = 1 - smooth(12, a.piece().ticks, t);
        Vec3 o = a.origin();
        EarthArt.seam(c, o.add(0, .06, 0), UP, run, .12F, 0, Mth.TWO_PI, f);
        int n = EarthArt.minimal() ? 14 : 34;
        for (int i = 0; i < n; i++) {
            float ang = (i + hash(a.seed(), i)) * Mth.TWO_PI / n, at = r * (.15F + .85F * hash(a.seed(), i + 50)), age = t - 14 * (1 - (float) Math.sqrt(1 - Math.min(1, at / r)));
            Vec3 p = o.add(Mth.cos(ang) * at, 0, Mth.sin(ang) * at);
            BlockPos under = surface(c, BlockPos.containing(p));
            if (under == null || age < 0) continue;
            p = new Vec3(p.x, under.getY() + 1, p.z);
            EarthArt.crack(c, p, ang + hash(a.seed(), i + 9) - .5F, 1.6F * smooth(0, 4, age), a.seed() + i, .5F * f, f);
            float hop = age < 9 ? .55F * Mth.sin(age / 9 * Mth.PI) : 0;
            if (hop > 0) EarthArt.block(c, p.add(0, hop - .3, 0), .3F, .3F, .3F, ang, hop * .5F, hop * .3F, EarthArt.ground(c, p));
            EarthArt.dust(c, p.add(0, .2 + age * .02, 0), .3F + .04F * age, .4F * f * (1 - smooth(4, 14, age)), i & 7);
        }
    }

    /**
     * Epicenter: eight faults run out to a ring, the ground between them tips up in slabs of itself with everyone on it, and it all comes
     * down again, all but the faults. Origin the centre on the ground, scale the radius; the timings are {@code phasing/Epicenter}'s.
     */
    static void epicenter(Canvas c, SetPieceClient.Active a, float t) {
        int heave = com.jayptucker.heroesevolved.phasing.Epicenter.HEAVE, drop = com.jayptucker.heroesevolved.phasing.Epicenter.DROP, seams = com.jayptucker.heroesevolved.phasing.Epicenter.SEAMS, seed = a.seed();
        float r = Math.max(2, a.scale()), run = smooth(0, 10, t), warn = smooth(4, heave, t), f = 1 - smooth(drop, drop + 8, t);
        Vec3 o = a.origin();
        for (int i = 0; i < seams; i++) EarthArt.crack(c, o.add(0, .04, 0), i * Mth.TWO_PI / seams, r * run, seed + i, .4F + .6F * warn, f);
        // Where it will tip up: the ring closes round as it's about to.
        if (t < heave) EarthArt.seam(c, o.add(0, .06, 0), UP, r, .06F + .05F * warn, 0, Mth.TWO_PI * smooth(2, heave, t), 1);
        float up = smooth(heave - 1, heave + 4, t), down = smooth(drop - 1, drop + 3, t), tilt = up * (1 - down);
        if (tilt > .01F) for (int i = 0; i < seams; i++) {
            float yaw = (i + .5F) * Mth.TWO_PI / seams;
            for (int k = 0; k < 5; k++) for (int side = -1; side <= 1; side += 2) {
                float at = r * (.2F + .18F * k), aside = side * at * .19F, size = Math.min(.95F, .4F + .13F * k), wob = hash(seed, i * 10 + k * 2 + side) - .5F;
                Vec3 p = o.add(Mth.cos(yaw) * at - Mth.sin(yaw) * aside, 0, Mth.sin(yaw) * at + Mth.cos(yaw) * aside);
                BlockPos under = surface(c, BlockPos.containing(p));
                if (under == null) continue;
                EarthArt.block(c, new Vec3(p.x, under.getY() + .55 + tilt * (.55 + .3 * k + .3 * wob), p.z), size, .42F, size * .85F, -yaw + wob * .3F, -(.45F + .35F * hash(seed, i + k * 9)) * tilt, wob * .6F * tilt, EarthArt.ground(c, p));
            }
        }
        // Dust, low along the ring: out as it goes up, and again as it lands.
        for (int wave = 0; wave < 2; wave++) {
            float age = t - (wave == 0 ? heave : drop + 1);
            if (age < 0 || age > 12) continue;
            int n = EarthArt.minimal() ? 10 : 22;
            for (int i = 0; i < n; i++) {
                float ang = (i + hash(seed, i + wave * 40)) * Mth.TWO_PI / n, at = r * (.35F + .7F * hash(seed, i + 90 + wave * 40)) + age * .06F;
                EarthArt.dust(c, o.add(Mth.cos(ang) * at, .15 + age * .02, Mth.sin(ang) * at), .5F + .05F * age, .5F * (1 - age / 12), i & 7);
            }
        }
    }

    /** The top of the ground within two blocks of here, or null. */
    private static BlockPos surface(Canvas c, BlockPos at) {
        for (int y = 2; y >= -3; y--) {
            BlockPos p = at.above(y);
            if (!c.level.getBlockState(p).getCollisionShape(c.level, p).isEmpty() && c.level.getBlockState(p.above()).getCollisionShape(c.level, p.above()).isEmpty()) return p;
        }
        return null;
    }
}
