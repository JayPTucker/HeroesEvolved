package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientShade;
import com.jayptucker.heroesevolved.shade.Crawl;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.shade.Shadows;
import com.jayptucker.heroesevolved.shade.Under;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.*;

/**
 * The world as it looks from inside a shadow. The eye is under the floor ({@link ClientShade#shot}); lit ground is a pale
 * ceiling over it, dark ground is open, and everyone's shadow is a hole in the light, in their own shape, with them standing
 * at its edge. Beneath there is nothing: midnight blue going down to black, drawn over whatever caves are really there. It
 * is only a drawing: what is seen through the holes is the real world.
 */
final class ShadeBeneath {
    private static final int FAR = 22;
    private static final float[] DAY = {.86F, .84F, .7F}, LAMP = {.8F, .72F, .5F}, WALL = Canvas.mix(INK, DEEP, .42F);

    /** What each spot of the ceiling is, by the block, with the tick it is asked again: lit positive, dark negative. */
    private static final Long2LongOpenHashMap CELLS = new Long2LongOpenHashMap();
    private static Direction faceWas = Direction.UP;

    private ShadeBeneath() {}

    static void clear() { CELLS.clear(); }

    private static boolean first() { return ClientShade.eyes(); }
    private static Direction face(LocalPlayer self) { Under.State s = Under.of(self); return s == null ? Direction.UP : s.face; }
    private static Vec3 spot(LocalPlayer self, float p) {
        Vec3 at = self.getPosition(p);
        Under.State s = Under.of(self);
        return s != null && Under.lying(self) ? Crawl.spot(at, s.face) : at;
    }

    /** The cells round the eye, a few hundred a tick, nearest first: asking for all of them at once would be two thousand rays. */
    static void tick(ClientLevel level, LocalPlayer self) {
        if (ClientShade.down(1) <= 0 || !first()) { if (!CELLS.isEmpty()) CELLS.clear(); return; }
        Direction face = face(self);
        if (face != faceWas) { CELLS.clear(); faceWas = face; }
        if (CELLS.size() > 9000) CELLS.clear();
        Vec3 at = spot(self, 1);
        long now = level.getGameTime();
        int left = CELLS.size() < 200 ? 900 : 260;
        for (int r = 0; r <= FAR && left > 0; r++) for (int i = -r; i <= r && left > 0; i++) for (int j = -r; j <= r && left > 0; j += Math.abs(i) == r ? 1 : 2 * Math.max(1, r)) {
            Vec3 mid = cell(level, at, face, i, j);
            long key = BlockPos.asLong(Mth.floor(mid.x), Mth.floor(mid.y), Mth.floor(mid.z)), known = CELLS.get(key);
            if (known != 0 && Math.abs(known) > now) continue;
            left--;
            boolean lit = Shadows.lit(level, mid.add(face.getStepX() * .1, face.getStepY() * .1, face.getStepZ() * .1));
            long until = now + 14 + (long) (Canvas.hash(i * 31 + 5, j * 17 + 3) * 14);
            CELLS.put(key, lit ? until : -until);
        }
    }
    /** The middle of the cell {@code i, j} from the one {@code at} is in, on this face. Level ground follows the ground; a wall is flat. */
    private static Vec3 cell(ClientLevel level, Vec3 at, Direction face, int i, int j) {
        return switch (face.getAxis()) {
            case Y -> {
                double x = Mth.floor(at.x) + i + .5, z = Mth.floor(at.z) + j + .5, g = face == Direction.UP ? height(level, x, at.y + .05, z) : at.y;
                yield new Vec3(x, Double.isNaN(g) ? at.y : g, z);
            }
            case X -> new Vec3(at.x, Mth.floor(at.y) + i + .5, Mth.floor(at.z) + j + .5);
            case Z -> new Vec3(Mth.floor(at.x) + i + .5, Mth.floor(at.y) + j + .5, at.z);
        };
    }

    /** Drawn by itself before the solid pass: first the dark below, over everything that is there, then the ceiling. */
    static void draw(Canvas c) {
        LocalPlayer self = Minecraft.getInstance().player;
        float p = c.partial, k = ClientShade.down(p);
        if (self == null || k < .55F || !first() || ClientShade.showsYou()) return;
        Direction face = face(self);
        Vec3 spot = spot(self, p), n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        // Until the eye is through the floor there is nothing to see from beneath.
        if (c.camera().subtract(spot).dot(n) > -.12) return;
        Vec3 u = face.getAxis() == Direction.Axis.Y ? new Vec3(1, 0, 0) : new Vec3(-n.z, 0, n.x), v = n.cross(u);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        mesh(c, () -> below(c, spot, u, v, n));
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        mesh(c, () -> ceiling(c, self, spot, face, u, v, n));
    }
    private static void mesh(Canvas c, Runnable draw) {
        c.pass = Canvas.Pass.SOLID;
        c.out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try { draw.run(); } finally {
            MeshData mesh = c.out.build();
            c.out = null;
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        }
    }

    private static void below(Canvas c, Vec3 spot, Vec3 u, Vec3 v, Vec3 n) {
        float[] high = {DEEP[0] * .5F, DEEP[1] * .5F, DEEP[2] * .5F};
        Vec3 eye = c.camera(), top = eye.add(n.scale(spot.subtract(eye).dot(n))), deep = top.subtract(n.scale(9));
        int of = 20;
        double r = 40;
        for (int i = 0; i < of; i++) {
            double a = i * TAU / of, b = (i + 1) * TAU / of;
            Vec3 x = u.scale(Math.cos(a) * r).add(v.scale(Math.sin(a) * r)), y = u.scale(Math.cos(b) * r).add(v.scale(Math.sin(b) * r));
            Vec3 a0 = top.add(x), b0 = top.add(y), a1 = deep.add(x), b1 = deep.add(y);
            corner(c, a0, high); corner(c, b0, high); corner(c, b1, INK); corner(c, a0, high); corner(c, b1, INK); corner(c, a1, INK);
            corner(c, deep, INK); corner(c, a1, INK); corner(c, b1, INK);
        }
    }
    private static void corner(Canvas c, Vec3 p, float[] col) { c.v(p.x, p.y, p.z, col[0], col[1], col[2], 1); }

    /** One hole in the light: its shape over the world's own x and z, and the box it fits in. */
    private record Hole(double[] poly, double x0, double z0, double x1, double z1) {}
    /** Everyone's shadow, over the world. */
    private static List<Hole> holes(Canvas c, Vec3 at) {
        List<Hole> out = new ArrayList<>();
        double[] o = new double[3];
        for (ShadeBody.Thrown t : ShadeBody.thrown()) {
            if (t.strong(c.partial) < .08 || !(c.level.getEntity(t.id) instanceof LivingEntity e) || e.position().distanceToSqr(at) > 30 * 30) continue;
            ShadeOutline.Cast cast = ShadeOutline.taken(t.id, ClientReserves.get(t.id, "shade") != null);
            if (cast == null || cast.empty() || e == Minecraft.getInstance().player) continue;
            ShadeBody.Laid l = ShadeBody.laid(c, t, e, cast);
            for (double[] q : l.polys()) {
                double[] w = new double[q.length];
                double x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
                for (int i = 0; i < q.length; i += 2) {
                    l.on().at(q[i], q[i + 1], o);
                    w[i] = o[0] - at.x; w[i + 1] = o[2] - at.z;
                    x0 = Math.min(x0, w[i]); x1 = Math.max(x1, w[i]); z0 = Math.min(z0, w[i + 1]); z1 = Math.max(z1, w[i + 1]);
                }
                out.add(new Hole(w, x0, z0, x1, z1));
            }
        }
        return out;
    }

    private static final int WIDE = FAR * 2 + 3;
    /** The spots of the ceiling as they are this frame: 0 open, 1 light, 2 something standing on it; how high; and what colour. */
    private static final byte[] IS = new byte[WIDE * WIDE];
    private static final double[] HIGH_AT = new double[WIDE * WIDE];
    private static final float[][] COL = new float[WIDE * WIDE][3];
    private static final double[] AROUND = new double[16];

    private static void ceiling(Canvas c, LocalPlayer self, Vec3 spot, Direction face, Vec3 u, Vec3 v, Vec3 n) {
        boolean up = face == Direction.UP;
        float[] base = Shadows.day(c.level) ? DAY : LAMP;
        List<Hole> holes = up ? holes(c, spot) : List.of();
        List<double[]> cut = new ArrayList<>();
        // The ways the spots are counted (see cell), and the corner they are counted from.
        Vec3 g = face.getAxis() == Direction.Axis.X ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0), h = face.getAxis() == Direction.Axis.Z ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1), near = cell(c.level, spot, face, -FAR - 1, -FAR - 1).subtract(spot);
        for (int i = 0; i < WIDE; i++) for (int j = 0; j < WIDE; j++) {
            int at = i * WIDE + j;
            Vec3 mid = cell(c.level, spot, face, i - FAR - 1, j - FAR - 1);
            boolean wall = up && Double.isNaN(height(c.level, mid.x, spot.y + .05, mid.z));
            long known = CELLS.get(BlockPos.asLong(Mth.floor(mid.x), Mth.floor(mid.y), Mth.floor(mid.z)));
            IS[at] = (byte) (wall ? 2 : known < 0 ? 0 : 1);
            HIGH_AT[at] = mid.subtract(spot).dot(n);
            // Whatever stands on the ground is a dark footprint in it: nothing to come up through.
            float tile = .96F + .06F * Canvas.hash(Mth.floor(mid.x) * 31 + Mth.floor(mid.y) * 7 + 7, Mth.floor(mid.z) * 17 + 3), fade = .85F * (float) smooth(2.5, FAR * .85, mid.distanceTo(spot));
            for (int k = 0; k < 3; k++) COL[at][k] = wall || known == 0 ? WALL[k] : Mth.lerp(fade, base[k] * tile, DEEP[k] * .75F);
        }
        // From the middle of one spot to the middle of the next: the light fades smoothly, and its edge cuts the corners.
        for (int i = 0; i < WIDE - 1; i++) for (int j = 0; j < WIDE - 1; j++) {
            if (Math.hypot(i - FAR - .5, j - FAR - .5) > FAR + .6) continue;
            int a = i * WIDE + j, b = a + WIDE, d = a + 1, e = b + 1;
            int[] at = {a, b, e, d};
            int lit = 0;
            double lo = 1e9, hi = -1e9;
            for (int k : at) { if (IS[k] != 0) lit++; lo = Math.min(lo, HIGH_AT[k]); hi = Math.max(hi, HIGH_AT[k]); }
            if (lit == 0) continue;
            double x0 = near.dot(g) + i, z0 = near.dot(h) + j;
            if (hi - lo > .6) {
                // A step in the ground: each corner keeps to its own height.
                for (int k = 0; k < 4; k++) if (IS[at[k]] != 0) {
                    double qx = k == 1 || k == 2 ? .5 : 0, qz = k > 1 ? .5 : 0;
                    piece(c, spot, g, h, n, new double[]{x0 + qx, z0 + qz, x0 + (qx + .5), z0 + qz, x0 + (qx + .5), z0 + (qz + .5), x0 + qx, z0 + (qz + .5)}, COL[at[k]], COL[at[k]], COL[at[k]], COL[at[k]], HIGH_AT[at[k]], HIGH_AT[at[k]], HIGH_AT[at[k]], HIGH_AT[at[k]], x0, z0, holes, cut);
                }
                continue;
            }
            int m = 0, lip = -1;
            for (int k = 0; k < 4; k++) {
                int next = (k + 1) % 4;
                double kx = k == 1 || k == 2 ? 1 : 0, kz = k > 1 ? 1 : 0, nx = next == 1 || next == 2 ? 1 : 0, nz = next > 1 ? 1 : 0;
                if (IS[at[k]] != 0) { AROUND[m++] = x0 + kx; AROUND[m++] = z0 + kz; }
                if (IS[at[k]] != 0 != (IS[at[next]] != 0)) { if (IS[at[k]] != 0) lip = m; AROUND[m++] = x0 + (kx + nx) / 2; AROUND[m++] = z0 + (kz + nz) / 2; }
            }
            // Where the open spots are dark, not something standing there, the corners between borrow the colour of the lit ones.
            float[][] col = {COL[a], COL[b], COL[e], COL[d]};
            if (lit < 4) { float[] from = null; for (int k = 0; k < 4; k++) if (IS[at[k]] != 0) from = COL[at[k]]; for (int k = 0; k < 4; k++) if (IS[at[k]] == 0) col[k] = from; }
            double[] poly = Arrays.copyOf(AROUND, m);
            piece(c, spot, g, h, n, poly, col[0], col[1], col[2], col[3], HIGH_AT[a], HIGH_AT[b], HIGH_AT[e], HIGH_AT[d], x0, z0, holes, cut);
            if (lip >= 0 && lit < 4) {
                double lx = poly[lip], lz = poly[lip + 1], mx = poly[(lip + 2) % m], mz = poly[(lip + 3) % m], ox = 0, oz = 0;
                for (int k = 0; k < m; k += 2) { ox += poly[k] * 2 / m; oz += poly[k + 1] * 2 / m; }
                double ix = ox - (lx + mx) / 2, iz = oz - (lz + mz) / 2, l = Math.max(.01, Math.hypot(ix, iz)), y = lo - .012;
                ix *= .07 / l; iz *= .07 / l;
                quad(c, on(spot, g, h, n, lx, lz, y), on(spot, g, h, n, mx, mz, y), on(spot, g, h, n, mx + ix, mz + iz, y), on(spot, g, h, n, lx + ix, lz + iz, y), Canvas.mix(col[0], MOON, .75F), 1, 1, 1, 1);
            }
        }
        // Beyond what is worth asking about, by day it is all light, a long way off.
        if (Shadows.day(c.level)) {
            float[] col = {DEEP[0] * .75F, DEEP[1] * .75F, DEEP[2] * .75F};
            for (int i = 0; i < 32; i++) {
                double a = i * TAU / 32, b = (i + 1) * TAU / 32;
                Vec3 x = u.scale(Math.cos(a)).add(v.scale(Math.sin(a))), y = u.scale(Math.cos(b)).add(v.scale(Math.sin(b)));
                quad(c, spot.add(x.scale(FAR)), spot.add(x.scale(41)), spot.add(y.scale(41)), spot.add(y.scale(FAR)), col, 1, 1, 1, 1);
            }
        }
    }

    private static Vec3 on(Vec3 spot, Vec3 u, Vec3 v, Vec3 n, double x, double z, double high) { return spot.add(u.scale(x)).add(v.scale(z)).add(n.scale(high)); }
    /** A piece of the light between four spots, less every shadow lying on it; colour and height run from corner to corner. */
    private static void piece(Canvas c, Vec3 spot, Vec3 u, Vec3 v, Vec3 n, double[] poly, float[] c0, float[] c1, float[] c2, float[] c3, double h0, double h1, double h2, double h3,
                              double x0, double z0, List<Hole> holes, List<double[]> cut) {
        cut.clear();
        for (Hole h : holes) if (h.x0 < x0 + 1 && h.x1 > x0 && h.z0 < z0 + 1 && h.z1 > z0) cut.add(h.poly);
        double[] r;
        int rows;
        if (cut.isEmpty() && poly.length == 8) { r = new double[]{0, 0, 0, 0, 0, 0}; rows = -1; }
        else { Rows of = less(List.of(poly), cut.isEmpty() ? null : cut, .5, 24).cut(); r = of.r; rows = of.n; }
        double[][] q = new double[4][2];
        for (int i = 0; i < Math.abs(rows); i++) {
            if (rows < 0) for (int k = 0; k < 4; k++) { q[k][0] = poly[k * 2]; q[k][1] = poly[k * 2 + 1]; }
            else { int o = i * 6; q[0][0] = r[o + 2]; q[1][0] = r[o + 3]; q[2][0] = r[o + 5]; q[3][0] = r[o + 4]; q[0][1] = q[1][1] = r[o]; q[2][1] = q[3][1] = r[o + 1]; }
            for (int k : FAN) {
                double fx = Math.clamp(q[k][0] - x0, 0, 1), fz = Math.clamp(q[k][1] - z0, 0, 1), w0 = (1 - fx) * (1 - fz), w1 = fx * (1 - fz), w2 = fx * fz, w3 = (1 - fx) * fz;
                Vec3 at = on(spot, u, v, n, q[k][0], q[k][1], h0 * w0 + h1 * w1 + h2 * w2 + h3 * w3 - .004);
                c.v(at.x, at.y, at.z, (float) (c0[0] * w0 + c1[0] * w1 + c2[0] * w2 + c3[0] * w3), (float) (c0[1] * w0 + c1[1] * w1 + c2[1] * w2 + c3[1] * w3), (float) (c0[2] * w0 + c1[2] * w1 + c2[2] * w2 + c3[2] * w3), 1);
            }
        }
    }
    private static final int[] FAN = {0, 1, 2, 0, 2, 3};

    /** The lip of every hole, in moonlight. */
    static void edges(Canvas c) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || face(self) != Direction.UP) return;
        for (ShadeBody.Thrown t : ShadeBody.thrown()) {
            if (t.strong(c.partial) < .08 || !(c.level.getEntity(t.id) instanceof LivingEntity e) || e == self) continue;
            ShadeOutline.Cast cast = ShadeOutline.taken(t.id, ClientReserves.get(t.id, "shade") != null);
            if (cast == null || cast.empty() || e.distanceToSqr(self) > 24 * 24) continue;
            ShadeBody.Laid l = ShadeBody.laid(c, t, e, cast);
            Lay on = (u, v, o) -> { l.on().at(u, v, o); o[1] -= .05; };
            for (int s = -1; s <= 1; s += 2) ink(c, less(move(l.polys(), .05 * s, .045 * s, 1, 0), l.polys(), .07, 90), on, new Ink().ink(MOON).body(.9).soft(.06).rim(0).blue(0).deep(0).fine(.014).wide(.6));
        }
    }

    /** Their own arms, swimming, down there; and, standing in for a shadow in Turnabout, its hands. Last, a blink of dark on the way through the floor. */
    static void arms(Canvas c) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || !first() || ClientShade.showsYou()) return;
        float p = c.partial, down = ClientShade.down(p), stood = ShadeBody.stood(self.getId(), p);
        Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 f = new Vec3(cam.getLookVector()), up = new Vec3(cam.getUpVector()), side = new Vec3(cam.getLeftVector()).scale(-1), eye = c.camera();
        double dn = smooth(.7, 1, down), t = c.time(), k = Math.max(dn, stood);
        if (k > .01) for (int s = 1; s >= -1; s -= 2) {
            boolean swims = dn > 0;
            double w = t * (self.input.hasForwardImpulse() || Minecraft.getInstance().options.keyUp.isDown() ? .34 : .13), pull = swims ? .5 - .5 * Math.cos(w) : .12 + .05 * Math.sin(t * .1 + s);
            Vec3 at = eye.add(f.scale(.62 + .1 * Math.sin(w) * (swims ? 1 : .2))).add(side.scale(s * (.32 + .2 * pull))).add(up.scale(-.35 - .6 * (1 - k)));
            Vec3 way = f.scale(.27).add(up.scale(.13)).normalize(), out = side.add(f.scale(.15 * s)), face;
            out = out.subtract(way.scale(out.dot(way))).normalize(); face = way.cross(out);
            if (face.dot(up) > 0) face = face.scale(-1);
            double[] pts = new double[15];
            for (int i = 0; i < 5; i++) { double q = -.3 * (1 - i / 4.0); pts[i * 3] = at.x + way.x * q; pts[i * 3 + 1] = at.y + way.y * q; pts[i * 3 + 2] = at.z + way.z * q; }
            ShadeFlesh.Bones b = new ShadeFlesh.Bones().chain(0, 1, pts, new double[]{.05, .042, .036, .03, .023}, .9, .7, .4, .25, .16);
            // The thumb is on the inside.
            ShadeFlesh.dark(c, ShadeFlesh.grasp(b, at, out.scale(s), way, face, .3, .35 + .3 * pull, .8, swims ? 1.1 : 1.25), new ShadeFlesh.Look().fine(.002).rim(swims ? 1.8 : 1.2));
        }
        double through = down > 0 && down < 1 ? Math.max(0, 1 - Math.abs(down - .5) * 3.2) : 0;
        if (through > .01) {
            ShadeArt.screen(c, .72 * through, INK);
        }
    }
}
