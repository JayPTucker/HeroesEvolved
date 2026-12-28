package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.assembly.AssemblyGeometry;
import com.jayptucker.heroesevolved.client.ClientMatterState;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Matter Assembly drawn as one idea: <b>crystal folded out of thin air</b>. Matter is a ring of amber fragments
 * orbiting the body; building throws fragments from the hands into a blueprint outline, and each cell snaps solid
 * with a bright seam; Shards are spinning crystals that flash where they ricochet; whatever is taken apart flies home
 * into the orbit. Palette: {@code 7A4513} deep amber (dark seams, in the soft pass), {@code F2A848} amber,
 * {@code FFC766} honey, {@code FFE3A0} seam light, {@code FFF1C8} core, {@code BFE8FF} ice glint. Shapes come from
 * {@link AssemblyGeometry}, the same ones the server builds.
 */
final class AssemblyArt {
    static final float[] AMBER = rgb(0xF2A848), SEAM = rgb(0xFFE3A0), PLATE = rgb(0xC79A62), DUST = {0.7F, 0.62F, 0.5F},
            CRYSTAL = rgb(0xBFE8FF), CORE = rgb(0xFFF1C8), HEAD = rgb(0x6E655C), HONEY = rgb(0xFFC766), DEEP = rgb(0x7A4513);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private AssemblyArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /** The hand a player builds with: from the shoulder along the look, or just below the view in first person. */
    private static Vec3 hand(Canvas c, Player p, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            Vec3 look = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(reach + .15)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .36 : -.36)).subtract(up.scale(.4)));
        }
        return BodyAnchors.mainShoulder(p, c.partial, true).add(p.getViewVector(c.partial).scale(reach));
    }

    /** Where a construct's Matter comes from: the bound builder's hand, or above {@code fallback}. */
    private static Vec3 source(Canvas c, Active a, Vec3 fallback) {
        return a.bound(c) instanceof Player p ? hand(c, p, .62) : fallback.add(0, 1.3, 0);
    }

    /** A cell's twelve edges, lit: a thin seam of light (and a dark seam behind it so it reads at noon). */
    private static void edges(Canvas c, BlockPos cell, float width, float[] col, float alpha) {
        if (alpha < .01F) return;
        double inset = -.01;
        double x0 = cell.getX() + inset, y0 = cell.getY() + inset, z0 = cell.getZ() + inset, s = 1 - 2 * inset;
        int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] pair : e) {
            Vec3 a = new Vec3(x0 + (pair[0] & 1) * s, y0 + (pair[0] >> 1 & 1) * s, z0 + (pair[0] >> 2 & 1) * s);
            Vec3 b = new Vec3(x0 + (pair[1] & 1) * s, y0 + (pair[1] >> 1 & 1) * s, z0 + (pair[1] >> 2 & 1) * s);
            if (c.soft()) c.line(a, b, width * 2.2F, DEEP, alpha * .35F, alpha * .35F);
            if (c.glow()) c.line(a, b, width, col, alpha, alpha);
        }
    }

    /** One fragment of Matter: a small amber diamond pointing along {@code along}, with a warm glint. */
    private static void fragment(Canvas c, Vec3 at, Vec3 along, float size, float spin, float alpha) {
        if (alpha < .02F) return;
        Vec3 d = along.lengthSqr() < 1e-6 ? UP : along.normalize();
        if (c.solid()) c.shard(at.subtract(d.scale(size * .8)), at.add(d.scale(size)), size * .45F, 4, spin, AMBER, 1);
        if (c.glow()) c.glow(at, size * 1.3F, HONEY, .38F * alpha);
    }

    /** A fragment's flight from {@code from} to {@code to} over its own window: an arc, and a short bright tail. */
    private static void flight(Canvas c, Vec3 from, Vec3 to, float k, float lift, float size, int seed, float alpha) {
        if (k <= 0 || k >= 1) return;
        float e = k * k * (3 - 2 * k), back = Math.max(0, e - .18F);
        Vec3 at = from.lerp(to, e).add(0, Mth.sin(e * Mth.PI) * lift, 0);
        Vec3 tail = from.lerp(to, back).add(0, Mth.sin(back * Mth.PI) * lift, 0);
        fragment(c, at, at.subtract(tail), size, seed + k * 9, alpha);
        if (c.glow()) {
            c.line(tail, at, size * .55F, AMBER, 0, .55F * alpha);
            c.line(tail.lerp(at, .5), at, size * .2F, CORE, 0, .8F * alpha);
        }
    }

    // ------------------------------------------------------------------ Matter: the orbit

    /**
     * Every assembler's Matter, drawn every frame: fragments in two tilted rings round the chest, turning opposite
     * ways. The ring grows and thins one fragment at a time as Matter is spent and comes home ({@link ClientMatterState}
     * eases the count); in first person the fragments that would pass through the view are left out.
     */
    static void drawLive(Canvas c) {
        if (c.soft() || ClientMatterState.assemblers().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float clock = (c.tick() % 24000 + c.tickPartial());
        for (ClientMatterState.Assembler a : ClientMatterState.assemblers()) {
            if (!(c.level.getEntity(a.entity) instanceof Player p) || !p.isAlive() || p.isInvisible()
                    || p.position().distanceToSqr(c.camera()) > 64 * 64) continue;
            boolean self = p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
            int whole = (int) Math.floor(a.shown);
            float partial = a.shown - whole;
            int n = Math.min(32, whole + (partial > .02F ? 1 : 0));
            if (n <= 0) continue;
            Vec3 feet = p.getPosition(c.partial);
            double height = p.isCrouching() ? .9 : 1.12;
            int inner = (n + 1) / 2, outer = n / 2;
            for (int i = 0; i < n; i++) {
                boolean ringA = i % 2 == 0;
                int k = i / 2, count = ringA ? inner : outer;
                float speed = ringA ? .045F : -.034F, tilt = ringA ? .26F : -.33F;
                float angle = clock * speed + k * Mth.TWO_PI / Math.max(1, count) + (ringA ? 0 : .4F);
                float r = ringA ? .66F : .82F;
                Vec3 at = feet.add(Mth.cos(angle) * r, height + Mth.sin(angle) * r * tilt + Mth.sin(clock * .17F + i) * .035, Mth.sin(angle) * r);
                if (self && at.distanceToSqr(c.camera()) < .5) continue;
                Vec3 along = new Vec3(-Mth.sin(angle) * Math.signum(speed), Mth.cos(angle) * tilt * Math.signum(speed), Mth.cos(angle) * Math.signum(speed));
                // The last fragment fades in or out as the count moves.
                float alpha = i == n - 1 && partial > .02F ? partial : 1;
                fragment(c, at, along, .085F * (.5F + .5F * alpha), i * 1.7F + clock * .1F, alpha);
            }
        }
    }

    // ------------------------------------------------------------------ building

    /**
     * A construct folding together: fragments leave the builder's hand in arcs and land in its shape, its cells
     * flashing in as they arrive, and a lattice of light runs over it and fades. Origin the shape's centre, target the
     * builder's feet, scale its size; bound to the builder.
     */
    static void rise(Canvas c, Active a, float t) {
        int fragments = minimal() ? 8 : 18;
        Vec3 from = source(c, a, a.target());
        for (int i = 0; i < fragments; i++) {
            float start = hash(a.seed(), i + 200) * 8, k = Mth.clamp((t - start) / 9, 0, 1);
            if (t < start) continue;
            float s = a.scale() * 0.8F;
            Vec3 to = a.origin().add((hash(a.seed(), i + 80) - 0.5) * 2 * s, (hash(a.seed(), i + 120) - 0.5) * 1.6 * s, (hash(a.seed(), i + 160) - 0.5) * 2 * s);
            flight(c, from, to, k, .8F + a.scale() * .25F, .1F, i, 1);
            if (k >= 1 && t - start - 9 < 5 && c.glow()) c.glow(to, .4F * (1 - (t - start - 9) / 5), SEAM, .7F);
        }
        float lattice = smooth(10, 16, t) * Mth.clamp((a.piece().ticks - t) / 10, 0, 1);
        if (lattice > 0.01F) {
            float s = a.scale();
            if (c.glow()) c.shell(a.origin(), s, s * 0.8F, s, Mth.PI, SEAM, 0.45F * lattice, 0.1F, Canvas.hexes(5, 0.07F, 0.04F), t * 0.02F);
            if (c.glow()) c.glow(a.origin(), s * 1.4F, AMBER, 0.18F * lattice);
        }
    }

    /**
     * Panel: a blueprint of the shape is drawn in thin light first, then fragments fly from the hand into it one cell
     * after another, each cell snapping solid with a bright seam, and a sheen sweeps across the finished pane.
     */
    static void panel(Canvas c, Active a, float t) {
        int flags = Math.round(a.scale());
        boolean flat = (flags & AssemblyGeometry.FLAT) != 0, wings = (flags & AssemblyGeometry.WINGS) != 0;
        Vec3 n = a.target().subtract(a.origin());
        Direction facing = flat ? Direction.NORTH : Direction.getNearest(n.x, 0, n.z);
        BlockPos base = BlockPos.containing(a.origin());
        List<BlockPos> cells = AssemblyGeometry.panel(base, facing, flat, wings);
        float f = Canvas.fade(t, a.piece().ticks, 0, 5);
        Vec3 from = source(c, a, a.origin());
        // The blueprint: every cell outlined faintly before any Matter arrives.
        float blueprint = smooth(0, 2, t) * (1 - smooth(6, 12, t));
        for (BlockPos cell : cells) edges(c, cell, .014F, SEAM, .45F * blueprint * f);
        for (int i = 0; i < cells.size(); i++) {
            BlockPos cell = cells.get(i);
            Vec3 center = Vec3.atCenterOf(cell);
            float arrive = AssemblyGeometry.panelArrival(i) + .5F;
            int per = minimal() ? 1 : 2;
            for (int j = 0; j < per; j++) {
                float start = arrive - 4 - j * .7F;
                Vec3 jitter = new Vec3(hash(a.seed(), i * 7 + j) - .5, hash(a.seed(), i * 7 + j + 3) - .5, hash(a.seed(), i * 7 + j + 5) - .5).scale(.5);
                flight(c, from, center.add(jitter), Mth.clamp((t - start) / 4, 0, 1), .5F, .09F, i * 3 + j, f);
            }
            // The snap: the cell's seams flare as it locks, then settle.
            float snap = smooth(arrive - .5F, arrive, t) * (1 - smooth(arrive, arrive + 7, t));
            if (snap > .01F) {
                edges(c, cell, .03F, CORE, snap * f);
                if (c.glow()) c.glow(center, .62F, AMBER, .35F * snap * f);
            }
        }
        // The sheen: a band of light wiping across the finished pane.
        float done = AssemblyGeometry.panelArrival(cells.size()) + .5F, wipe = smooth(done, done + 6, t);
        if (wipe > 0 && wipe < 1 && c.glow()) {
            Direction side = facing.getClockWise();
            Vec3 across = flat ? new Vec3(1, 0, 0) : Vec3.atLowerCornerOf(side.getNormal());
            Vec3 normal = flat ? UP : Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 middle = Vec3.atCenterOf(base).add(flat ? Vec3.ZERO : UP.scale(.5)).add(normal.scale(-.52));
            Vec3 band = middle.add(across.scale(-1.5 + 3 * wipe));
            Vec3 spanDir = flat ? new Vec3(0, 0, 1) : UP;
            double span = flat ? 1.5 : 1;
            c.line(band.add(spanDir.scale(-span)), band.add(spanDir.scale(span)), .09F, SEAM, .7F * f, .7F * f);
            c.line(band.add(spanDir.scale(-span)), band.add(spanDir.scale(span)), .03F, CORE, f, f);
        }
    }

    /**
     * A Skywalk plate (scale 1): fragments converge under the foot and the three cells flash as they hold. At the start
     * of a Skywalk (scale 2, bound to the walker): the air under the feet firms into a ring that spreads and fades.
     */
    static void plate(Canvas c, Active a, float t) {
        float f = Canvas.fade(t, a.piece().ticks, 0, 6);
        if (a.scale() >= 1.5F) {
            Vec3 feet = a.bound(c) != null ? a.bound(c).getPosition(c.partial) : a.origin();
            float grow = smooth(0, 10, t);
            if (c.glow()) {
                c.ring(feet.add(0, .04, 0), UP, .4F + 1.6F * grow, .05F, t * .1F, Mth.TWO_PI, SEAM, f * (1 - grow));
                c.ring(feet.add(0, .04, 0), UP, .3F + .9F * grow, .03F, -t * .15F, Mth.TWO_PI - 1, AMBER, f * (1 - grow));
            }
            return;
        }
        Vec3 n = a.target().subtract(a.origin());
        Direction forward = Direction.getNearest(n.x, 0, n.z), side = forward.getClockWise();
        BlockPos middle = BlockPos.containing(a.origin());
        for (int o = -1; o <= 1; o++) {
            BlockPos cell = middle.relative(side, o);
            edges(c, cell, .022F, SEAM, f * (1 - smooth(2, 12, t)));
            if (t < 4) for (int j = 0; j < (minimal() ? 1 : 2); j++) {
                float ang = hash(a.seed(), o * 5 + j) * Mth.TWO_PI;
                Vec3 from = Vec3.atCenterOf(cell).add(Mth.cos(ang) * 1.3, -.9, Mth.sin(ang) * 1.3);
                flight(c, from, Vec3.atCenterOf(cell), smooth(0, 3.5F, t + j * .5F), .2F, .07F, o * 5 + j, f);
            }
        }
    }

    // ------------------------------------------------------------------ Launch Pad

    /**
     * A Launch Pad held: a crystal plate lying flat, two rings of light (the inner one turning), and three chevrons
     * running out along the way it throws. A pad hanging in the air (scale 2) also sheds slow glints downward, so it
     * reads as floating. Placed: fragments rain down into the plate, the rings lock with a flash, and the chevrons fire once.
     */
    static void pad(Canvas c, Active a, float t, boolean placed) {
        Vec3 center = a.origin().add(0, .05, 0);
        Vec3 along = a.target().subtract(a.origin());
        along = along.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(along.x, 0, along.z).normalize();
        Vec3 side = along.cross(UP).normalize();
        boolean floating = a.scale() >= 1.5F;
        float clock = c.tick() % 2400 + c.tickPartial();
        float f = placed ? Canvas.fade(t, a.piece().ticks, 0, 2) : Canvas.fade(t, a.piece().ticks, 2, 2);
        float half = (float) AssemblyGeometry.PAD_HALF;
        float lock = placed ? smooth(6, 9, t) : 1;
        if (placed) for (int i = 0; i < (minimal() ? 6 : 12); i++) {
            float ang = hash(a.seed(), i) * Mth.TWO_PI, r = half * (.3F + .7F * hash(a.seed(), i + 9));
            Vec3 to = center.add(Mth.cos(ang) * r, 0, Mth.sin(ang) * r);
            flight(c, to.add((hash(a.seed(), i + 20) - .5) * 2, 2.6, (hash(a.seed(), i + 30) - .5) * 2), to, smooth(i * .4F, i * .4F + 6, t), -.3F, .08F, i, f);
        }
        if (c.soft()) c.disc(center, UP, half * lock, DEEP, .0F, .18F * f * lock);
        if (c.glow()) {
            c.disc(center.add(0, .01, 0), UP, half * lock, AMBER, .14F * f, .05F * f);
            c.ring(center, UP, half * lock, .06F, 0, Mth.TWO_PI, SEAM, .85F * f);
            c.ring(center, UP, half * .62F * lock, .035F, clock * .06F, clock * .06F + Mth.TWO_PI * .8F, AMBER, .75F * f);
            if (placed && t > 6 && t < 12) c.ring(center, UP, half * (1 + .5F * smooth(6, 12, t)), .1F, 0, Mth.TWO_PI, CORE, f * (1 - smooth(6, 12, t)));
            for (int k = 0; k < 3; k++) {
                float u = placed ? Mth.clamp((t - 9 - k * 2) / 6, 0, 1) : (clock * .05F + k / 3F) % 1;
                if (u <= 0 || u >= 1) continue;
                float glow = Mth.sin(u * Mth.PI) * f * lock;
                Vec3 tip = center.add(along.scale(-half * .8 + u * half * 1.9)).add(0, .02, 0);
                Vec3 wingA = tip.subtract(along.scale(.38)).add(side.scale(.42)), wingB = tip.subtract(along.scale(.38)).add(side.scale(-.42));
                c.line(wingA, tip, .07F, AMBER, glow * .7F, glow * .7F);
                c.line(wingB, tip, .07F, AMBER, glow * .7F, glow * .7F);
                c.line(wingA, tip, .025F, CORE, glow, glow);
                c.line(wingB, tip, .025F, CORE, glow, glow);
            }
            if (floating) for (int i = 0; i < (minimal() ? 1 : 3); i++) {
                float drop = ((clock * .04F + hash(a.seed(), i)) % 1);
                float ang = hash(a.seed(), i + 40) * Mth.TWO_PI;
                Vec3 g = center.add(Mth.cos(ang) * half * .8, -drop * 1.4, Mth.sin(ang) * half * .8);
                c.glow(g, .07F, HONEY, .5F * f * (1 - drop));
            }
        }
    }

    /**
     * A throw off a pad: the plate flashes and a ring bursts out, a column of light leaps up along the throw, and a
     * rope of light trails the body for a moment. A thrown foe (scale 2) also wears a turning reticle: shoot it now.
     */
    static void launch(Canvas c, Active a, float t) {
        float f = Canvas.fade(t, a.piece().ticks, 0, 5);
        Vec3 pad = a.origin().add(0, .06, 0), dir = a.target().subtract(a.origin());
        Vec3 up = dir.lengthSqr() < 1e-6 ? UP : dir.normalize();
        float burst = smooth(0, 8, t);
        if (c.glow()) {
            c.ring(pad, UP, 1 + 1.8F * burst, .09F, 0, Mth.TWO_PI, CORE, f * (1 - burst));
            c.ring(pad, UP, .8F + 1.2F * burst, .05F, 0, Mth.TWO_PI, AMBER, f * (1 - burst));
            c.glow(pad, 1.2F * (1 - smooth(0, 5, t)), HONEY, .6F * f);
            float reach = 1.5F + 5 * smooth(0, 4, t);
            c.line(pad, pad.add(up.scale(reach)), .22F * (1 - burst), AMBER, .5F * f, 0);
            c.line(pad, pad.add(up.scale(reach)), .07F * (1 - burst), CORE, .9F * f, 0);
        }
        Entity body = a.bound(c);
        if (body == null || !body.isAlive()) return;
        Vec3 at = body.getPosition(c.partial).add(0, body.getBbHeight() * .4, 0);
        if (c.glow() && t < 12) {
            Vec3 tail = at.subtract(up.scale(Math.min(3, at.distanceTo(pad))));
            c.line(tail, at, .12F, AMBER, 0, .55F * f * (1 - smooth(6, 12, t)));
            c.line(tail, at, .035F, CORE, 0, .9F * f * (1 - smooth(6, 12, t)));
        }
        if (a.scale() >= 1.5F && c.glow()) {
            float spin = t * .25F, r = Math.max(.6F, body.getBbWidth() * .9F);
            c.ring(at, UP, r, .04F, spin, spin + Mth.TWO_PI * .8F, SEAM, .8F * f);
            for (int k = 0; k < 4; k++) {
                float ang = spin + k * Mth.HALF_PI;
                Vec3 out = new Vec3(Mth.cos(ang), 0, Mth.sin(ang));
                c.line(at.add(out.scale(r + .08)), at.add(out.scale(r + .32)), .035F, HONEY, f, f);
            }
        }
    }

    // ------------------------------------------------------------------ Kaleidoscope

    /**
     * Kaleidoscope: fragments fly from the builder into a ring of mirrors round the foe; then the inner faces shine with
     * sheens sliding up them, and a star of reflected light turns slowly between the walls.
     */
    static void kaleido(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = Canvas.fade(t, life, 2, 10);
        Vec3 feet = a.origin();
        BlockPos center = BlockPos.containing(feet.add(0, .1, 0));
        List<BlockPos> cells = AssemblyGeometry.kaleidoscope(center);
        if (t < AssemblyGeometry.kaleidoArrival(cells.size()) + 2) {
            Vec3 from = source(c, a, a.target());
            for (int i = 0; i < cells.size(); i++) {
                float arrive = AssemblyGeometry.kaleidoArrival(i) + .5F;
                flight(c, from, Vec3.atCenterOf(cells.get(i)), Mth.clamp((t - arrive + 4) / 4, 0, 1), .7F, .08F, i, f);
            }
        }
        for (BlockPos cell : cells) {
            float arrive = AssemblyGeometry.kaleidoArrival(cells.indexOf(cell)) + .5F;
            edges(c, cell, .022F, CORE, f * (1 - smooth(arrive, arrive + 8, t)) * smooth(arrive - .5F, arrive, t));
        }
        if (!c.glow() || t < 6) return;
        float clock = c.tick() % 2400 + c.tickPartial();
        // Sheens sliding up the four inner faces.
        for (int w = 0; w < 4; w++) {
            Direction face = Direction.from2DDataValue(w);
            Vec3 n = Vec3.atLowerCornerOf(face.getNormal()), s = n.cross(UP);
            Vec3 plane = Vec3.atBottomCenterOf(center).add(n.scale(.52));
            float slide = (clock * .03F + w * .25F) % 1;
            Vec3 lo = plane.add(0, slide * 2, 0);
            c.line(lo.add(s.scale(-.5)), lo.add(s.scale(.5)).add(0, .35, 0), .05F, SEAM, .45F * f, .1F * f);
        }
        // The star: reflected rays bouncing round between the mirrors, turning.
        for (int level = 0; level < 2; level++) {
            Vec3 mid = Vec3.atBottomCenterOf(center).add(0, .55 + level * .9, 0);
            float turn = clock * (level == 0 ? .03F : -.025F);
            for (int k = 0; k < 4; k++) {
                float a0 = turn + k * Mth.HALF_PI, a1 = a0 + Mth.PI * .75F;
                Vec3 p0 = mid.add(Mth.cos(a0) * .5, 0, Mth.sin(a0) * .5), p1 = mid.add(Mth.cos(a1) * .5, 0, Mth.sin(a1) * .5);
                c.line(p0, p1, .022F, CRYSTAL, .55F * f, .55F * f);
                c.glow(p0, .08F, CORE, .6F * f);
            }
        }
    }

    // ------------------------------------------------------------------ Shards

    /**
     * One step of a Shard: the crystal crosses the step in a tick, turning end over end, with an amber tail that
     * thins behind it. Brighter (scale) for every ricochet it has taken.
     */
    static void shard(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), d = to.subtract(from);
        if (d.lengthSqr() < 1e-6) return;
        Vec3 dir = d.normalize();
        float bright = Math.max(1, a.scale()), u = Mth.clamp(t, 0, 1), fadeOut = 1 - smooth(0, 4, t);
        Vec3 head = from.lerp(to, u);
        if (t < 1.05F) {
            float spin = t * 3 + a.seed();
            if (c.solid()) c.shard(head.subtract(dir.scale(.32)), head.add(dir.scale(.28)), .075F * (.8F + .2F * bright), 4, spin,
                    bright > 1.4F ? CORE : CRYSTAL, 1);
            if (c.glow()) {
                c.glow(head, .28F * bright, AMBER, .5F);
                c.glow(head, .1F * bright, CORE, .9F);
            }
        }
        if (c.glow() && fadeOut > 0) {
            c.line(from, head, .055F * bright, AMBER, .05F * fadeOut, .55F * fadeOut);
            c.line(from, head, .016F * bright, CORE, .1F * fadeOut, .9F * fadeOut);
        }
    }

    /**
     * A ricochet off your own matter: a flash where it struck, a ring spreading flat on the face it bounced from, and
     * a spray of chips off the face. More ricochets, a bigger flash.
     */
    static void bounce(Canvas c, Active a, float t) {
        float f = Canvas.fade(t, a.piece().ticks, 0, 6), k = smooth(0, 7, t), power = Math.max(1, a.scale());
        Vec3 at = a.origin(), n = a.target().subtract(a.origin());
        n = n.lengthSqr() < 1e-6 ? UP : n.normalize();
        if (c.glow()) {
            c.glow(at, (.5F + .2F * power) * (1 - smooth(0, 4, t)), CORE, f);
            c.ring(at, n, .12F + (.6F + .15F * power) * k, .05F, 0, Mth.TWO_PI, SEAM, f * (1 - k));
        }
        int chips = minimal() ? 2 : 5;
        for (int i = 0; i < chips; i++) {
            Vec3 spray = n.add((hash(a.seed(), i) - .5) * 1.4, (hash(a.seed(), i + 5) - .5) * 1.4, (hash(a.seed(), i + 9) - .5) * 1.4).normalize();
            Vec3 p = at.add(spray.scale(.8 * k)).add(0, -.25 * k * k, 0);
            fragment(c, p, spray, .05F, i + t, f * (1 - k));
        }
    }

    /**
     * Matter flying home: as many fragments as came back (up to sixteen drawn) lift off where the construct stood and
     * arc into the owner's orbit one after another, each with a small glint as it rejoins.
     */
    static void returning(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        if (owner == null) return;
        int n = Math.min(minimal() ? 6 : 16, Math.max(1, Math.round(a.scale())));
        Vec3 chest = owner.getPosition(c.partial).add(0, 1.12, 0);
        float spread = .5F + Math.min(2, a.scale() * .05F);
        for (int i = 0; i < n; i++) {
            float start = i * (12F / n), k = Mth.clamp((t - start) / 10, 0, 1);
            Vec3 from = a.origin().add((hash(a.seed(), i) - .5) * 2 * spread, (hash(a.seed(), i + 4) - .5) * spread, (hash(a.seed(), i + 8) - .5) * 2 * spread);
            float ang = hash(a.seed(), i + 12) * Mth.TWO_PI;
            Vec3 to = chest.add(Mth.cos(ang) * .7, 0, Mth.sin(ang) * .7);
            flight(c, from, to, k, 1.1F, .08F, i, 1);
            if (k >= 1 && t - start - 10 < 4 && c.glow()) c.glow(to, .22F * (1 - (t - start - 10) / 4), CORE, .8F);
        }
    }

    // ------------------------------------------------------------------ Felled Span (assembly/FelledSpan)

    /**
     * A felled wall's cell, across {@code x} and up {@code row}, tipped {@code tilt} radians about the far foot of its base
     * ({@code pivot}): the cell's middle. Standing it is the cell above the base; lying, the cell {@code row + 1} out, as
     * {@code AssemblyGeometry.spanFallen} lays it.
     */
    private static Vec3 spanCell(Vec3 pivot, Vec3 along, Vec3 side, int x, int row, float tilt) {
        double w = -.5, u = row + .5, cos = Math.cos(tilt), sin = Math.sin(tilt);
        return pivot.add(side.scale(x)).add(along.scale(w * cos + u * sin)).add(0, u * cos - w * sin, 0);
    }

    /**
     * Felled Span: the strip it will fall on glows from the cast to the landing (the telegraph, fixed where it was aimed),
     * quickening as the moment nears. The standing wall's blueprint is drawn first, then its cells fly from the hand,
     * bottom row first, and snap in on {@code AssemblyGeometry.spanArrival}; a sheen runs up it. At {@code SPAN_TOPPLE} it
     * tips away from the builder about the far foot of its base, faster as it goes, and at {@code SPAN_LAND} it lies on
     * the strip: a flash and a ring along it, chips thrown off it, and the fallen cells' seams flaring as the real ones
     * appear. Origin the base cell's foot, target a step along the fall, scale its rows (under 1: called off, which stops
     * an earlier copy at once); bound to the builder.
     */
    static void span(Canvas c, Active a, float t) {
        int rows = Math.round(a.scale());
        if (rows < 1 || SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.MATTER_SPAN, c.tick())) return;
        rows = Math.min(rows, AssemblyGeometry.SPAN_ROWS);
        Vec3 n = a.target().subtract(a.origin());
        Direction facing = Direction.getNearest(n.x, 0, n.z), sideDir = facing.getClockWise();
        Vec3 along = Vec3.atLowerCornerOf(facing.getNormal()), side = Vec3.atLowerCornerOf(sideDir.getNormal());
        BlockPos base = BlockPos.containing(a.origin().add(0, .1, 0));
        Vec3 pivot = Vec3.atBottomCenterOf(base).add(along.scale(.5));
        int land = AssemblyGeometry.SPAN_LAND, topple = AssemblyGeometry.SPAN_TOPPLE, cells = rows * AssemblyGeometry.SPAN_WIDTH;
        float f = Canvas.fade(t, a.piece().ticks, 0, 6);
        float yaw = (float) Mth.atan2(-along.x, along.z);
        // The telegraph: the strip it will land on, outlined on the ground and filling in, pulsing faster as it comes.
        if (t < land + 2) {
            float warn = smooth(0, 3, t) * (1 - smooth(land, land + 2, t));
            float pulse = .55F + .45F * Mth.sin(t * (.35F + .9F * Math.min(1, t / land)));
            Vec3 floor = Vec3.atLowerCornerOf(base).add(.5, .03, .5);
            Vec3 near = floor.add(along.scale(.5)), far = floor.add(along.scale(.5 + rows));
            Vec3 l = side.scale(-1.5), r = side.scale(1.5);
            if (c.soft()) {
                float fill = warn * (.1F + .22F * smooth(0, land, t)) * pulse;
                c.tri(near.add(l), near.add(r), far.add(r), AMBER, fill, fill, fill);
                c.tri(near.add(l), far.add(r), far.add(l), AMBER, fill, fill, fill);
            }
            seam(c, near.add(l), near.add(r), .02F, warn * .8F);
            seam(c, far.add(l), far.add(r), .02F, warn * .8F);
            seam(c, near.add(l), far.add(l), .02F, warn * .8F);
            seam(c, near.add(r), far.add(r), .02F, warn * .8F);
            for (int row = 1; row < rows; row++)
                seam(c, near.add(along.scale(row)).add(l), near.add(along.scale(row)).add(r), .01F, warn * .45F * pulse);
        }
        List<BlockPos> standing = AssemblyGeometry.spanStanding(base, facing, rows);
        Vec3 from = source(c, a, a.origin());
        if (t < land) {
            // The blueprint: every cell of the standing wall outlined before the Matter arrives.
            float plan = smooth(0, 2, t) * (1 - smooth(AssemblyGeometry.spanArrival(cells - 1), topple, t));
            float tilt = AssemblyGeometry.spanTilt(t);
            for (int i = 0; i < cells; i++) {
                BlockPos cell = standing.get(i);
                int x = i % 3 - 1, row = i / 3;
                float arrive = AssemblyGeometry.spanArrival(i);
                if (t < arrive) {
                    edges(c, cell, .014F, SEAM, .45F * plan * f);
                    flight(c, from, Vec3.atCenterOf(cell), Mth.clamp((t - arrive + 4) / 4, 0, 1), .7F, .1F, i, f);
                    continue;
                }
                // Snapped in: a slab of crystal, its seams flaring as it locks; it tips with the rest.
                Vec3 at = spanCell(pivot, along, side, x, row, tilt);
                builtBox(c, at, .49F, .49F, .49F, yaw, tilt, f, 1 - smooth(arrive, arrive + 6, t));
            }
            // The sheen up the finished wall.
            float built = AssemblyGeometry.spanArrival(cells - 1) + 1, wipe = smooth(built, topple, t);
            if (wipe > 0 && wipe < 1 && c.glow()) {
                Vec3 face = Vec3.atBottomCenterOf(base).add(along.scale(-.52)).add(0, rows * wipe, 0);
                c.line(face.add(side.scale(-1.5)), face.add(side.scale(1.5)), .09F, SEAM, .7F * f, .7F * f);
                c.line(face.add(side.scale(-1.5)), face.add(side.scale(1.5)), .03F, CORE, f, f);
            }
            // As it falls, its top edge draws an arc behind it.
            if (t > topple && c.glow()) {
                float back = AssemblyGeometry.spanTilt(Math.max(topple, t - 2.5F));
                for (int x = -1; x <= 1; x += 2) {
                    Vec3 top = spanCell(pivot, along, side, x, rows - 1, tilt).add(0, 0, 0), trail = spanCell(pivot, along, side, x, rows - 1, back);
                    c.line(trail, top, .12F, AMBER, 0, .5F * f);
                }
            }
            return;
        }
        // Landed: the wall lies on the strip (real cells now). Its seams flare once, a flash runs down the strip, a ring
        // spreads on the ground and chips fly off it.
        float age = t - land, k = smooth(0, 10, age);
        List<BlockPos> fallen = AssemblyGeometry.spanFallen(base, facing, rows);
        for (int i = 0; i < fallen.size(); i++) {
            BlockPos cell = fallen.get(i);
            if (age < 3) builtBox(c, Vec3.atCenterOf(cell), .49F, .49F, .49F, yaw, Mth.HALF_PI, f * (1 - age / 3), 1);
            edges(c, cell, .03F, CORE, f * (1 - smooth(0, 8, age)));
        }
        Vec3 middle = Vec3.atBottomCenterOf(base).add(along.scale(.5 + rows * .5)).add(0, .1, 0);
        if (c.glow()) {
            if (age < 4) c.glow(middle, 1.2F + rows * .4F, CORE, f * (1 - age / 4));
            c.ring(middle, UP, .8F + (1.6F + rows * .6F) * k, .08F, 0, Mth.TWO_PI, HONEY, f * (1 - k));
        }
        int chips = minimal() ? 4 : 10;
        for (int i = 0; i < chips; i++) {
            float g = hash(a.seed(), i) * Mth.TWO_PI;
            Vec3 dir = new Vec3(Mth.cos(g), .5 + hash(a.seed(), i + 30), Mth.sin(g));
            Vec3 start = middle.add(along.scale((hash(a.seed(), i + 60) - .5) * rows)).add(side.scale((hash(a.seed(), i + 90) - .5) * 2.6));
            fragment(c, start.add(dir.scale(age * .2)).add(0, -.012 * age * age, 0), dir, .07F, i + age, f * (1 - k));
        }
    }

    // ------------------------------------------------------------------ Round Trip (assembly/RoundTrip)

    /**
     * One server step of Round Trip's disc, as a Shard's step is drawn: a wheel of six crystal blades round a bright hub
     * crosses the step in a tick, turning fast (on the world clock, so one step's spin runs on into the next), its rim a
     * ring of light, a wide amber blur and a hot line behind it that thin over the next ticks. Origin and target the
     * step's ends; scale 1 going out, 2 flying home (its line honey).
     */
    static void disc(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), d = to.subtract(from);
        Vec3 dir = d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
        boolean home = a.scale() >= 1.5F;
        float u = Mth.clamp(t, 0, 1), fadeOut = 1 - smooth(0, 4, t);
        Vec3 head = from.lerp(to, u);
        float r = (float) AssemblyGeometry.DISC_RADIUS, spin = (c.tick() % 2400 + c.tickPartial()) * 1.3F;
        // It flies nearly flat, tipped a little into the throw.
        Vec3 normal = UP.add(dir.scale(.25)).normalize();
        Vec3 e1 = dir.subtract(normal.scale(dir.dot(normal)));
        e1 = e1.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : e1.normalize();
        Vec3 e2 = normal.cross(e1).normalize();
        if (t < 1.05F) {
            if (c.solid()) for (int k = 0; k < 6; k++) {
                float ang = spin + k * Mth.TWO_PI / 6;
                Vec3 out = e1.scale(Mth.cos(ang)).add(e2.scale(Mth.sin(ang))), back = e1.scale(-Mth.sin(ang)).add(e2.scale(Mth.cos(ang)));
                // A blade swept back from the hub, like a saw's tooth.
                c.shard(head.add(out.scale(r * .2)), head.add(out.scale(r)).subtract(back.scale(r * .38)), .075F, 4, ang, k % 2 == 0 ? CRYSTAL : AMBER, 1);
            }
            if (c.glow()) {
                c.ring(head, normal, r * .95F, .035F, 0, Mth.TWO_PI, SEAM, .8F);
                c.glow(head, .2F, CORE, .9F);
                c.glow(head, r * 1.3F, AMBER, .3F);
            }
        }
        if (c.glow() && fadeOut > 0) {
            c.line(from, head, r * .85F, AMBER, .04F * fadeOut, .28F * fadeOut);
            c.line(from, head, .03F, home ? HONEY : CORE, .1F * fadeOut, .85F * fadeOut);
        }
    }

    // ------------------------------------------------------------------ Breakaway (assembly/Breakaway)

    /**
     * Breakaway's plates on the body they guard, turned with it: a slab of crystal on its chest, its right side, its
     * back and its left, at {@code AssemblyGeometry.plateAt}. Bound to that body and re-sent every second (and at once
     * when a plate breaks), so the newest copy replaces the last. Seed bits 0-3 are the plates still on and, from bit 4,
     * the ticks since the cast when this copy was sent: a plate not yet landed is drawn as its plan and as fragments
     * flying from the builder's hand (the origin), snapping on at {@code braceArrival}. In first person a wearer's own
     * plates fade near the view.
     */
    static void brace(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        int mask = a.seed() & 15;
        if (mask == 0 || body == null || !body.isAlive()
                || SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.MATTER_BRACE, c.tick())) return;
        float age = t + (a.seed() >>> 4), f = Canvas.fade(t, a.piece().ticks, 0, 3);
        float yaw = body instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : body.getYRot();
        Vec3 feet = body.getPosition(c.partial);
        float w = body.getBbWidth(), h = body.getBbHeight();
        Minecraft mc = Minecraft.getInstance();
        boolean self = body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
        float hx = Mth.clamp(w * .4F, .16F, .6F), hy = Mth.clamp(h * .17F, .14F, .5F);
        for (int i = 0; i < AssemblyGeometry.BRACE_PLATES; i++) {
            if ((mask & 1 << i) == 0) continue;
            Vec3 out = AssemblyGeometry.plateFacing(i, yaw), at = AssemblyGeometry.plateAt(feet, w, h, out);
            float land = AssemblyGeometry.braceArrival(i);
            float near = self ? smooth(.45F, 1, (float) at.distanceTo(c.camera())) : 1;
            float plateYaw = (float) Mth.atan2(-out.x, out.z);
            if (age < land) {
                // The plan of the plate, then its fragments on their way from the hand.
                for (Vec3[] e : boxEdges(at, hx, hy, .04, plateYaw, 0)) seam(c, e[0], e[1], .008F, .5F * smooth(0, 2, age) * near);
                for (int j = 0; j < (minimal() ? 1 : 2); j++)
                    flight(c, a.origin(), at.add(out.scale(.05 * j)), (age - (land - 5) + j * .6F) / 5, .5F, .08F, i * 3 + j, f * near);
                continue;
            }
            builtBox(c, at, hx, hy, .04F, plateYaw, 0, f * near, 1 - smooth(land, land + 5, age));
            if (c.glow() && near > .05F) c.glow(at.add(out.scale(.06)), .14F, HONEY, .35F * f * near);
        }
    }

    // ------------------------------------------------------------------ Ballista

    /** One part of the ballista: a shard (a to b, radius r), a box (centre a, half-sizes in b, turned by yaw/pitch) or a string. */
    private record Part(int kind, Vec3 a, Vec3 b, float r, float yaw, float pitch) {}

    /** The ballista's nine parts, in the order {@code Ballista.lands} brings them, facing {@code aim} from {@code base}. */
    private static Part[] ballistaParts(Vec3 base, Vec3 aim, float draw) {
        Vec3 hub = base.add(0, 1.05, 0), muzzle = base.add(0, com.jayptucker.heroesevolved.assembly.Ballista.MUZZLE, 0);
        Vec3 d = aim.subtract(muzzle);
        Vec3 flat = d.multiply(1, 0, 1);
        Vec3 fwd = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        float up = (float) Mth.clamp(d.lengthSqr() < 1e-4 ? 0 : d.normalize().y, -.6, .6);
        Vec3 dir = fwd.scale(Math.sqrt(1 - up * up)).add(0, up, 0);
        Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
        float yaw = (float) Mth.atan2(-fwd.x, fwd.z), pitch = -(float) Math.asin(up);
        Part[] p = new Part[9];
        for (int i = 0; i < 3; i++) {
            float ang = yaw + i * Mth.TWO_PI / 3 + Mth.PI;
            p[i] = new Part(0, base.add(-Mth.sin(ang) * .75, .02, Mth.cos(ang) * .75), hub, .09F, 0, 0);
        }
        p[3] = new Part(1, hub, new Vec3(.21, .17, .21), 0, yaw, 0);
        p[4] = new Part(1, muzzle.add(dir.scale(.15)), new Vec3(.12, .09, .6), 0, yaw, pitch);
        Vec3 front = muzzle.add(dir.scale(.65));
        Vec3 tipR = front.add(side.scale(.8)).subtract(dir.scale(.28)), tipL = front.subtract(side.scale(.8)).subtract(dir.scale(.28));
        p[5] = new Part(0, front.add(side.scale(.05)), tipR, .075F, 0, 0);
        p[6] = new Part(0, front.subtract(side.scale(.05)), tipL, .075F, 0, 0);
        Vec3 nock = muzzle.subtract(dir.scale(.4 * draw)).add(dir.scale(.3 * (1 - draw)));
        p[7] = new Part(2, tipR, tipL, 0, 0, 0);
        p[8] = new Part(0, nock.add(dir.scale(-.05)), nock.add(dir.scale(.95)), .06F, 0, 0);
        // The string runs tip to nock to tip; store the nock in the shard's r-less slot via the bolt part.
        return p;
    }

    private static void ballistaPart(Canvas c, Part part, int i, float scale, float alpha) {
        if (scale <= .01F) return;
        switch (part.kind()) {
            case 0 -> {
                if (c.solid()) c.shard(part.a(), part.a().lerp(part.b(), scale), part.r(), 5, i, i == 8 ? CORE : i >= 5 ? CRYSTAL : AMBER, 1);
                if (c.glow() && i >= 5) c.line(part.a(), part.a().lerp(part.b(), scale), .02F, SEAM, .5F * alpha, .5F * alpha);
            }
            case 1 -> {
                if (c.solid()) c.box(part.a(), (float) part.b().x * scale, (float) part.b().y * scale, (float) part.b().z * scale, part.yaw(), part.pitch(), 0, i == 3 ? DEEP : AMBER, 1);
                if (c.glow() && i == 4) c.glow(part.a(), .3F, HONEY, .35F * alpha);
            }
            default -> { }
        }
    }

    /** The bow's string: from each limb tip to the nock (the bolt's tail). */
    private static void ballistaString(Canvas c, Part[] p, float alpha) {
        if (!c.glow() || alpha < .01F) return;
        Vec3 nock = p[8].a();
        c.line(p[7].a(), nock, .018F, CORE, alpha, alpha);
        c.line(p[7].b(), nock, .018F, CORE, alpha, alpha);
    }

    /**
     * Ballista folding together ({@code assembly/Ballista}): its blueprint drawn in seams of light over the spot, then
     * each of its nine parts leaving the engineer's hand along an arc with a hot tail and snapping into place at the tick
     * {@code Ballista.lands} gives, a bright seam flashing as it lands and a lattice sheen over the finished engine.
     * Origin its foot, target a point it faces; bound to the engineer.
     */
    static void ballista(Canvas c, Active a, float t) {
        Vec3 base = a.origin();
        Part[] parts = ballistaParts(base, a.target().add(0, com.jayptucker.heroesevolved.assembly.Ballista.MUZZLE, 0), 1);
        int build = com.jayptucker.heroesevolved.assembly.Ballista.BUILD;
        float f = Canvas.fade(t, a.piece().ticks, 1, 1);
        Vec3 from = source(c, a, base);
        // The blueprint, fading as the real parts arrive.
        float plan = smooth(0, 4, t) * (1 - smooth(build - 4, build, t));
        if (c.glow() && plan > .01F) {
            for (Part p : parts) {
                if (p.kind() == 0 || p.kind() == 2) c.line(p.a(), p.b(), .015F, SEAM, plan * .6F, plan * .6F);
                else {
                    Vec3 half = p.b();
                    c.line(p.a().add(-half.x, -half.y, 0), p.a().add(half.x, half.y, 0), .015F, SEAM, plan * .5F, plan * .5F);
                }
            }
            c.ring(base.add(0, .04, 0), UP, .75F, .02F, 0, Mth.TWO_PI, SEAM, plan * .6F);
        }
        for (int i = 0; i < parts.length; i++) {
            float land = com.jayptucker.heroesevolved.assembly.Ballista.lands(i), leave = Math.max(0, land - 6);
            Part p = parts[i];
            Vec3 seat = p.kind() == 1 ? p.a() : p.a().lerp(p.b(), .5);
            if (t < land) {
                flight(c, from, seat, (t - leave) / (land - leave), .9F, .09F, i, f);
                continue;
            }
            ballistaPart(c, p, i, smooth(land, land + 1.5F, t) * .9F + .1F, f);
            float snap = 1 - smooth(land, land + 4, t);
            if (c.glow() && snap > 0) {
                c.glow(seat, .35F, CORE, snap * f);
                if (p.kind() == 0) c.line(p.a(), p.b(), .05F, SEAM, snap * f, snap * f);
            }
        }
        if (t >= com.jayptucker.heroesevolved.assembly.Ballista.lands(7)) ballistaString(c, parts, f);
        if (c.glow() && t >= build - 3) {
            float k = smooth(build - 3, build + 2, t);
            c.ring(base.add(0, .2 + 1.1 * k, 0), UP, .7F, .04F, 0, Mth.TWO_PI, HONEY, .7F * (1 - k));
        }
    }

    /**
     * One beat of a standing Ballista: the engine turned on its target, the string drawn, and (seed 1) the bolt loosed:
     * the string snaps forward, a crystal bolt flies at {@code Ballista.BOLT_SPEED} with a seam tail, and the next is
     * folded onto the stock before the beat ends. Origin its foot, target where it aims.
     */
    static void turret(Canvas c, Active a, float t) {
        Vec3 base = a.origin(), aim = a.target();
        boolean fired = a.seed() == 1;
        float life = a.piece().ticks, reload = smooth(life - 4, life - 1, t);
        float draw = fired ? Math.max(1 - smooth(0, 1.2F, t), reload) : 1;
        Part[] parts = ballistaParts(base, aim, draw);
        for (int i = 0; i < 8; i++) ballistaPart(c, parts[i], i, 1, 1);
        if (!fired || t >= life - 4) {
            ballistaPart(c, parts[8], 8, fired ? reload : 1, 1);
            if (fired && c.glow()) c.glow(parts[8].a().lerp(parts[8].b(), .5), .25F, CORE, 1 - reload);
        }
        ballistaString(c, parts, 1);
        if (c.glow()) c.glow(base.add(0, 1.05, 0), .3F, HONEY, .4F);
        if (!fired) return;
        Vec3 muzzle = base.add(0, com.jayptucker.heroesevolved.assembly.Ballista.MUZZLE, 0);
        double dist = muzzle.distanceTo(aim);
        int lands = com.jayptucker.heroesevolved.assembly.Ballista.flight(dist);
        if (c.glow() && t < 2.5F) c.glow(muzzle.add(aim.subtract(muzzle).normalize().scale(.7)), .5F, CORE, 1 - t / 2.5F);
        if (t <= lands) {
            float k = Mth.clamp(t / lands, 0, 1);
            Vec3 head = muzzle.lerp(aim, k), dir = aim.subtract(muzzle).normalize();
            if (c.solid()) c.shard(head.subtract(dir.scale(.45)), head.add(dir.scale(.3)), .06F, 5, t, CORE, 1);
            if (c.glow()) {
                c.line(muzzle.lerp(aim, Math.max(0, k - .25F)), head, .07F, AMBER, 0, .6F);
                c.line(muzzle.lerp(aim, Math.max(0, k - .15F)), head, .02F, CORE, 0, .9F);
                c.glow(head, .2F, HONEY, .6F);
            }
        }
    }

    /**
     * A sentinel's head: a crystal turning over its pillar, a ring of light round it tilting as it turns, and a
     * pale beam sweeping slowly round as it searches. Gone with the pillar.
     */
    static void sentinel(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        BlockPos pillar = BlockPos.containing(o.x, o.y - 1.4, o.z);
        if (c.level != null && c.level.getBlockState(pillar).isAir()) return;
        float f = Canvas.fade(t, a.piece().ticks, 10, 20), spin = t * 0.08F, bob = Mth.sin(t * 0.15F) * 0.08F;
        Vec3 core = o.add(0, bob, 0);
        if (c.solid() && f > 0.5F) {
            for (int i = 0; i < 4; i++) {
                float ang = spin + i * Mth.HALF_PI;
                Vec3 out = new Vec3(Mth.cos(ang) * 0.42, 0, Mth.sin(ang) * 0.42);
                c.shard(core, core.add(out), 0.16F, 4, ang, CRYSTAL, 1);
            }
            c.shard(core, core.add(0, 0.55, 0), 0.2F, 4, spin, CRYSTAL, 1);
            c.shard(core, core.add(0, -0.45, 0), 0.18F, 4, -spin, CRYSTAL, 1);
        }
        if (c.glow()) {
            c.glow(core, 0.7F, CORE, 0.8F * f);
            c.ring(core, new Vec3(Mth.sin(spin) * 0.3, 1, Mth.cos(spin) * 0.3), 0.75F, 0.05F, 0, Mth.TWO_PI, AMBER, 0.8F * f);
            float sweep = t * 0.05F;
            Vec3 beam = core.add(Mth.cos(sweep) * 6, -0.8, Mth.sin(sweep) * 6);
            c.line(core, beam, 0.05F, CRYSTAL, 0.5F * f, 0);
        }
    }

    // ------------------------------------------------------------------ Ultimates (assembly/AssemblyUltimates)

    /** A seam of light between two points: a dark seam behind it in the soft pass so it reads at noon, honey and a hot core. */
    private static void seam(Canvas c, Vec3 a, Vec3 b, float width, float alpha) {
        if (alpha < .01F) return;
        if (c.soft()) c.line(a, b, width * 2.2F, DEEP, alpha * .35F, alpha * .35F);
        if (c.glow()) {
            c.line(a, b, width, SEAM, alpha, alpha);
            c.line(a, b, width * .35F, CORE, alpha, alpha);
        }
    }

    /** The twelve edges of a box (half sizes, turned by {@code yaw} and tipped by {@code pitch}). */
    private static Vec3[][] boxEdges(Vec3 centre, double hx, double hy, double hz, float yaw, float pitch) {
        Vec3[] corner = new Vec3[8];
        float cy = Mth.cos(yaw), sy = Mth.sin(yaw), cp = Mth.cos(pitch), sp = Mth.sin(pitch);
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -hx : hx, y = (i & 2) == 0 ? -hy : hy, z = (i & 4) == 0 ? -hz : hz;
            double y2 = y * cp - z * sp, z2 = y * sp + z * cp;
            corner[i] = centre.add(x * cy - z2 * sy, y2, x * sy + z2 * cy);
        }
        int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        Vec3[][] out = new Vec3[12][];
        for (int i = 0; i < 12; i++) out[i] = new Vec3[]{corner[e[i][0]], corner[e[i][1]]};
        return out;
    }

    /** A built part: a lit amber slab with its seams, and a flare along them for the few ticks after it snaps in. */
    private static void builtBox(Canvas c, Vec3 centre, float hx, float hy, float hz, float yaw, float pitch, float alpha, float flare) {
        if (alpha < .01F) return;
        if (c.solid()) c.box(centre, hx, hy, hz, yaw, pitch, 0, PLATE, 1);
        for (Vec3[] e : boxEdges(centre, hx + .01, hy + .01, hz + .01, yaw, pitch)) seam(c, e[0], e[1], .02F + .03F * flare, alpha * (.45F + .55F * flare));
    }

    /**
     * Grand Design ({@code AssemblyUltimates.GrandDesign}): the cage's plan, its bars flying from her hand and locking in
     * on the server's ticks; the hammer's plan overhead, its parts flying up and snapping in, the sheen; the swing; the
     * shattering, shards thrown at everyone near; and every fragment flying home.
     */
    static void design(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        var foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing();
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 7 + 5;
        Vec3 handAt = p != null ? hand(c, p, .62) : a.origin().add(0, 1.3, 0);
        int plan = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.CAGE_PLAN,
                bars = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.BARS,
                hammerPlan = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.HAMMER_PLAN,
                parts = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.PARTS,
                sheen = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.SHEEN,
                impact = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.IMPACT,
                home = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.HOME;
        Vec3 feet = foe != null ? foe.getPosition(c.partial) : base;
        Vec3 cageAt = feet.add(0, h * .5, 0);
        float yaw = (float) Math.atan2(facing.z, facing.x);
        // The cage: plan first, then each bar flies in and locks.
        float cageAlive = UltArt.window(t, plan, impact + 1, 2, 1);
        Vec3[][] cage = boxEdges(cageAt, .75, h * .55 + .1, .75, yaw, 0);
        for (int i = 0; i < bars; i++) {
            int lands = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.bar(i);
            Vec3 mid = cage[i][0].lerp(cage[i][1], .5);
            if (t < lands) {
                seam(c, cage[i][0], cage[i][1], .008F, cageAlive * .5F);
                flight(c, handAt, mid, (t - (lands - 8)) / 8F, 1.1F, .12F, seed + i, cageAlive);
            } else {
                Vec3 d = cage[i][1].subtract(cage[i][0]);
                float flare = 1 - smooth(lands, lands + 6, t);
                if (c.solid() && cageAlive > .01F) c.shard(cage[i][0], cage[i][1], .06F, 4, i, AMBER, 1);
                seam(c, cage[i][0], cage[i][1], .02F + .03F * flare, cageAlive * (.5F + .5F * flare));
                if (flare > 0 && c.glow()) c.glow(mid, .3F * flare, CORE, cageAlive);
            }
        }
        // The hammer overhead: plan, parts flying up and snapping in, the sheen, then the swing down.
        float swing = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.swing(t);
        float ang = swing * Mth.PI * .55F;
        Vec3 pivot = base.subtract(facing.scale(2.2)).add(0, com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.HAMMER_HEIGHT - .4, 0);
        Vec3 arm = facing.scale(2.2 * Math.cos(ang - .1) + .3).add(0, -(2.2 * Math.sin(ang)) + .4, 0);
        Vec3 head = pivot.add(arm);
        float pitch = -ang;
        float hammerAlive = UltArt.window(t, hammerPlan, impact + 1, 2, 1);
        float[][] partBox = {{-.75F, 0, 0, .7F, .65F, .6F}, {.75F, 0, 0, .7F, .65F, .6F}, {0, .7F, 0, 1.45F, .12F, .65F},
                {0, -1.4F, 0, .14F, .75F, .14F}, {0, -2.6F, 0, .12F, .5F, .12F}, {0, -3.2F, 0, .22F, .14F, .22F}};
        Vec3 handleDir = pivot.subtract(head).normalize();
        Vec3 across = new Vec3(-facing.z, 0, facing.x);
        for (int i = 0; i < parts; i++) {
            int lands = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign.part(i);
            float[] b = partBox[i];
            Vec3 at = i < 3 ? head.add(across.scale(b[0])).add(0, b[1], 0) : head.add(handleDir.scale(-b[1]));
            float pyaw = yaw + Mth.HALF_PI;
            if (t < lands) {
                for (Vec3[] e : boxEdges(at, b[3], b[4], b[5], pyaw, i < 3 ? pitch : pitch)) seam(c, e[0], e[1], .008F, hammerAlive * .5F);
                flight(c, handAt, at, (t - (lands - 10)) / 10F, 3.5F, .14F, seed + 20 + i, hammerAlive);
            } else {
                builtBox(c, at, b[3], b[4], b[5], pyaw, pitch, hammerAlive, 1 - smooth(lands, lands + 6, t));
            }
        }
        if (t >= sheen && t < sheen + 8 && c.glow()) {
            float s = smooth(sheen, sheen + 8, t);
            Vec3 a0 = head.add(across.scale(-1.5 + 3 * s)).add(0, -.7, 0), a1 = a0.add(0, 1.5, 0);
            c.line(a0, a1, .16F, CORE, (1 - s) * hammerAlive, (1 - s) * hammerAlive);
        }
        // The shattering: amber shards thrown out, a flash, a ring along the ground.
        if (t >= impact) {
            float age = t - impact, f = Canvas.fade(age, a.piece().ticks - impact, 0, 14);
            Vec3 at = feet.add(0, .6, 0);
            for (int i = 0; i < (minimal() ? 8 : 18); i++) {
                float g = hash(seed, i) * Mth.TWO_PI;
                Vec3 dir = new Vec3(Mth.cos(g), .3 + hash(seed, i + 40), Mth.sin(g));
                Vec3 q = at.add(dir.scale(age * .3)).add(0, -.012 * age * age, 0);
                if (age < home - impact) fragment(c, q, dir, .16F, age * .4F + i, f);
            }
            if (c.glow()) {
                if (age < 5) c.glow(at, 2.4F * (1 - age / 5), CORE, 1 - age / 5);
                c.ring(feet.add(0, .06, 0), UP, .5F + 6 * smooth(0, 10, age), .07F, 0, Mth.TWO_PI, HONEY, f * (1 - smooth(0, 14, age)));
            }
        }
        // Home: every fragment arcing back into her orbit.
        if (t >= home) {
            int n = minimal() ? 8 : 18;
            for (int i = 0; i < n; i++) {
                float k = (t - home - i * .8F) / 14F;
                float g = hash(seed, i) * Mth.TWO_PI;
                Vec3 from = feet.add(Mth.cos(g) * 1.5, .5 + hash(seed, i + 40), Mth.sin(g) * 1.5);
                flight(c, from, handAt, k, 1.2F, .12F, seed + 50 + i, 1);
            }
        }
    }

    /** The {@code i}th Citadel panel's corners round {@code feet}: a quad on a hexagonal shell, the lower ring first. */
    private static Vec3[] citadelPanel(Vec3 feet, float r, int i) {
        double a = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.Citadel.angle(i), half = Math.PI / 6;
        double y0 = i < 6 ? 0 : 1.25, y1 = i < 6 ? 1.3 : 2.5;
        double r1 = i < 6 ? r : r * .82;
        Vec3 a0 = feet.add(Math.cos(a - half) * r, y0, Math.sin(a - half) * r), a1 = feet.add(Math.cos(a + half) * r, y0, Math.sin(a + half) * r);
        Vec3 b0 = feet.add(Math.cos(a - half) * r1, y1, Math.sin(a - half) * r1), b1 = feet.add(Math.cos(a + half) * r1, y1, Math.sin(a + half) * r1);
        return new Vec3[]{a0, a1, b1, b0};
    }

    /** A crystal panel: amber glass, its four seams lit, a flare along them as it snaps in. */
    private static void glassPanel(Canvas c, Vec3[] q, float alpha, float flare) {
        if (alpha < .01F) return;
        if (c.soft()) {
            c.tri(q[0], q[1], q[2], AMBER, alpha * .28F, alpha * .28F, alpha * .28F);
            c.tri(q[0], q[2], q[3], AMBER, alpha * .28F, alpha * .28F, alpha * .28F);
        }
        for (int e = 0; e < 4; e++) seam(c, q[e], q[(e + 1) % 4], .02F + .03F * flare, alpha * (.55F + .45F * flare));
        if (flare > 0 && c.glow()) c.glow(q[0].lerp(q[2], .5), .5F * flare, CORE, alpha);
    }

    /**
     * Citadel, one second (re-sent each second; the second in the seed, -1 coming apart): the shell's twelve panels round
     * the builder; the first second draws the plan and each panel flying in from the hand and locking at its tick.
     */
    static void citadelUlt(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Vec3 feet = p != null ? p.getPosition(c.partial) : a.origin();
        float r = a.scale();
        int second = a.seed(), panels = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.Citadel.PANELS;
        if (second < 0) {
            Vec3 to = p != null ? hand(c, p, .62) : feet.add(0, 1.3, 0);
            for (int i = 0; i < panels; i++) {
                Vec3[] q = citadelPanel(feet, r, i);
                flight(c, q[0].lerp(q[2], .5), to, (t - i * .6F) / 12, 1, .13F, i * 7, 1);
            }
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.assembly.AssemblyUltimates.Citadel.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        Vec3 handAt = p != null ? hand(c, p, .62) : feet.add(0, 1.3, 0);
        for (int i = 0; i < panels; i++) {
            Vec3[] q = citadelPanel(feet, r, i);
            if (second == 0) {
                int lands = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.Citadel.panel(i);
                if (t < lands) {
                    for (int e = 0; e < 4; e++) seam(c, q[e], q[(e + 1) % 4], .008F, .5F);
                    flight(c, handAt, q[0].lerp(q[2], .5), (t - (lands - 6)) / 6F, .8F, .13F, i * 5, 1);
                    continue;
                }
                glassPanel(c, q, f, 1 - smooth(lands, lands + 6, t));
            } else glassPanel(c, q, f, 0);
        }
    }

    /**
     * Field Hospital, one second (re-sent each second; the second in the seed, -1 coming apart): four pillars and an
     * eight-panel roof over the place; the first second draws the plan, the pillars and panels flying in from the hand
     * and locking at their ticks, and a sheen across the roof.
     */
    static void hospital(Canvas c, Active a, float t) {
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Vec3 centre = a.origin();
        float r = a.scale();
        double height = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.HEIGHT;
        int second = a.seed();
        int pillars = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.PILLARS,
                panels = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.PANELS;
        Vec3 handAt = p != null ? hand(c, p, .62) : centre.add(0, 1.3, 0);
        Vec3 apex = centre.add(0, height + 1.1, 0);
        if (second < 0) {
            for (int i = 0; i < pillars + panels; i++) {
                double g = i * Math.PI * 2 / 8;
                Vec3 from = centre.add(Math.cos(g) * r * .7, height, Math.sin(g) * r * .7);
                flight(c, from, handAt, (t - i * .6F) / 12, 1.4F, .13F, i * 9, 1);
            }
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        for (int i = 0; i < pillars; i++) {
            double g = Math.PI / 4 + i * Math.PI / 2;
            Vec3 foot = centre.add(Math.cos(g) * r * .85, 0, Math.sin(g) * r * .85), top = foot.add(0, height, 0);
            int lands = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.pillar(i);
            if (second == 0 && t < lands) {
                seam(c, foot, top, .008F, .5F);
                flight(c, handAt, foot.lerp(top, .5), (t - (lands - 6)) / 6F, 1, .13F, i * 11, 1);
            } else builtBox(c, foot.lerp(top, .5), .12F, (float) height * .5F, .12F, (float) g, 0, f, second == 0 ? 1 - smooth(lands, lands + 6, t) : 0);
        }
        for (int i = 0; i < panels; i++) {
            double g0 = i * Math.PI * 2 / panels, g1 = (i + 1) * Math.PI * 2 / panels;
            Vec3 e0 = centre.add(Math.cos(g0) * r, height, Math.sin(g0) * r), e1 = centre.add(Math.cos(g1) * r, height, Math.sin(g1) * r);
            Vec3[] q = {e0, e1, apex, apex};
            int lands = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.roof(i);
            if (second == 0 && t < lands) {
                seam(c, e0, e1, .008F, .5F);
                seam(c, e0, apex, .008F, .5F);
                flight(c, handAt, e0.lerp(e1, .5).lerp(apex, .3), (t - (lands - 8)) / 8F, 1.6F, .13F, i * 13, 1);
                continue;
            }
            if (c.soft()) c.tri(e0, e1, apex, AMBER, f * .25F, f * .25F, f * .25F);
            float flare = second == 0 ? 1 - smooth(lands, lands + 6, t) : 0;
            seam(c, e0, e1, .02F + .03F * flare, f);
            seam(c, e0, apex, .02F + .03F * flare, f * .8F);
        }
        int sheen = com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital.SHEEN;
        if (second == 0 && t >= sheen && t < sheen + 8 && c.glow()) {
            float s = smooth(sheen, sheen + 8, t);
            c.ring(centre.add(0, height + .5 * s, 0), UP, r * (1 - .8F * s), .1F, 0, Mth.TWO_PI, CORE, 1 - s);
        }
        if (c.glow()) c.ring(centre.add(0, .05, 0), UP, r, .03F, 0, Mth.TWO_PI, HONEY, f * .4F);
    }

    // ------------------------------------------------------------------ Power combos (combo/Railgun)

    /** Where the slug is at {@code t}: set at the breech, down the rails, through the aim and on to {@code far}. */
    private static Vec3 slugAt(Vec3 breech, Vec3 muzzle, Vec3 aim, Vec3 far, float t) {
        int fire = com.jayptucker.heroesevolved.combo.Railgun.FIRE, land = com.jayptucker.heroesevolved.combo.Railgun.LAND;
        if (t <= fire) return breech;
        if (t <= fire + 1) return breech.lerp(muzzle, t - fire);
        if (t <= land) return muzzle.lerp(aim, (t - fire - 1) / (land - fire - 1));
        double beyond = far.distanceTo(aim);
        return aim.lerp(far, Math.min(1, (t - land) * 6 / Math.max(.5, beyond)));
    }

    /**
     * Railgun, the engineer's half: the plan of two long rails drawn in seams of light from the breech toward the foe,
     * then each rail built segment by segment, the parts thrown from the hand along arcs and snapping in with a seam,
     * ties across beneath them and a breech block; a sheen runs down the finished rails and a crystal slug is set
     * between them. It fires down the rails and on through the foe: a flash on the struck face, a ring on its plane,
     * chips thrown back; the rails glow, cool, and fly home to the hand. Origin where the foe stood, target the breech
     * ({@code Railgun.breech}), scale the foe's height; the shapes and beats are {@code Railgun}'s.
     */
    static void railgunRails(Canvas c, Active a, float t) {
        Vec3 breech = a.target(), aim = com.jayptucker.heroesevolved.combo.Railgun.aim(a.origin(), Math.max(.6F, a.scale()));
        Vec3 along = com.jayptucker.heroesevolved.combo.Railgun.along(breech, aim), across = com.jayptucker.heroesevolved.combo.Railgun.across(along);
        double length = com.jayptucker.heroesevolved.combo.Railgun.length(breech, aim), gap = com.jayptucker.heroesevolved.combo.Railgun.GAP;
        Vec3 muzzle = breech.add(along.scale(length)), down = along.cross(across).normalize().scale(-1);
        if (down.y > 0) down = down.scale(-1);
        Vec3 far = com.jayptucker.heroesevolved.combo.Railgun.far(c.level, aim, along);
        int segments = com.jayptucker.heroesevolved.combo.Railgun.SEGMENTS, built = com.jayptucker.heroesevolved.combo.Railgun.BUILT,
                slug = com.jayptucker.heroesevolved.combo.Railgun.SLUG, fire = com.jayptucker.heroesevolved.combo.Railgun.FIRE,
                land = com.jayptucker.heroesevolved.combo.Railgun.LAND, home = com.jayptucker.heroesevolved.combo.Railgun.HOME,
                plan = com.jayptucker.heroesevolved.combo.Railgun.PLAN;
        float f = Canvas.fade(t, a.piece().ticks, 1, 4);
        float yaw = (float) Mth.atan2(-along.x, along.z), pitch = -(float) Math.asin(Mth.clamp(along.y, -1, 1));
        Vec3 hand = source(c, a, breech.subtract(0, 1.15, 0));
        double piece = length / segments;
        float hx = .06F, hy = .1F, hz = (float) (piece * .5 * .96);
        // The plan: both rails, the ties and the breech in thin seams, drawn out from the breech, gone once built.
        float drawn = smooth(0, plan, t), planned = drawn * (1 - smooth(built - 3, built + 1, t));
        if (c.glow() && planned > .01F) for (int s = -1; s <= 1; s += 2) {
            Vec3 off = across.scale(s * gap);
            Vec3 a0 = breech.add(off), a1 = breech.add(off).add(along.scale(length * drawn));
            c.line(a0.add(down.scale(-hy)), a1.add(down.scale(-hy)), .015F, SEAM, planned * .6F, planned * .6F);
            c.line(a0.add(down.scale(hy)), a1.add(down.scale(hy)), .015F, SEAM, planned * .4F, planned * .4F);
        }
        if (c.glow() && planned > .01F) c.ring(muzzle, along, (float) gap + .15F, .02F, 0, Mth.TWO_PI, SEAM, planned * .5F * drawn);
        // The rails: each segment flies from the hand, snaps in with a seam, and at the end flies home.
        for (int k = 0; k < segments; k++) {
            int lands = com.jayptucker.heroesevolved.combo.Railgun.segmentAt(k), leave = Math.max(0, lands - 6);
            int goes = home + (segments - 1 - k), back = goes + 8;
            Vec3 mid = breech.add(along.scale(piece * (k + .5)));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 seat = mid.add(across.scale(s * gap));
                if (t < lands) { flight(c, hand, seat, (t - leave) / (float) (lands - leave), .7F, .09F, k * 2 + (s + 1) / 2, f); continue; }
                if (t >= goes) { flight(c, seat, hand, (t - goes) / (float) (back - goes), .5F, .08F, k * 2 + 7, f); continue; }
                float flare = 1 - smooth(lands, lands + 4, t);
                // Hot after the shot: the seams glow honey and cool.
                float hot = t >= fire ? 1 - smooth(fire, home, t) : 0;
                builtBox(c, seat, hx, hy, hz, yaw, pitch, f, Math.max(flare, hot * .8F));
            }
            // A tie beneath both rails at every other segment, landing with them.
            if (k % 2 == 0 && t >= lands && t < goes) {
                Vec3 tie = mid.add(down.scale(hy + .05));
                builtBox(c, tie, (float) gap + .09F, .035F, .06F, yaw, pitch, f * smooth(lands, lands + 1, t), 1 - smooth(lands, lands + 4, t));
            }
        }
        // The breech block, with the first segments.
        int first = com.jayptucker.heroesevolved.combo.Railgun.segmentAt(0);
        if (t >= first && t < home + segments) {
            Vec3 block = breech.subtract(along.scale(.18));
            builtBox(c, block, (float) gap + .12F, .15F, .13F, yaw, pitch, f * smooth(first, first + 1, t), 1 - smooth(first, first + 4, t));
        } else if (t < first) flight(c, hand, breech.subtract(along.scale(.18)), (t - first + 6) / 6F, .6F, .11F, 40, f);
        // Built: a sheen down the rails.
        if (c.glow() && t >= built && t < built + 6) {
            float s = smooth(built, built + 6, t);
            Vec3 at = breech.add(along.scale(length * s));
            for (int side = -1; side <= 1; side += 2)
                c.glow(at.add(across.scale(side * gap)), .3F, CORE, (1 - s) * f);
            c.line(at.add(across.scale(-gap)), at.add(across.scale(gap)), .05F, SEAM, (1 - s) * f, (1 - s) * f);
        }
        // The slug: thrown from the hand, set at the breech, fired.
        Vec3 head = slugAt(breech, muzzle, aim, far, t);
        if (t < slug) flight(c, hand, breech, (t - slug + 6) / 6F, .5F, .12F, 50, f);
        else if (t < land + 3) {
            Vec3 tail = slugAt(breech, muzzle, aim, far, Math.max(fire, t - .6F));
            if (c.solid()) c.shard(head.subtract(along.scale(.32)), head.add(along.scale(.26)), .09F, 6, t * (t > fire ? 1.2F : .1F), CRYSTAL, 1);
            if (c.glow()) {
                c.glow(head, .22F + (t > fire ? .2F : 0), HONEY, .6F * f);
                if (t > fire && head.distanceToSqr(tail) > .01) {
                    c.line(tail, head, .14F, AMBER, 0, .7F * f);
                    c.line(tail, head, .04F, CORE, 0, f);
                }
            }
        }
        // The strike: a flash on the struck face, a ring on its plane, chips thrown back off it.
        if (t >= land && t < land + 14) {
            float age = t - land, k = smooth(0, 10, age);
            Vec3 face = aim.subtract(along.scale(.35));
            if (c.glow()) {
                if (age < 3) c.glow(face, .9F * (1 - age / 3) + .3F, CORE, f * (1 - age / 3));
                c.ring(face, along, .3F + 1.4F * k, .06F * (1 - k) + .01F, 0, Mth.TWO_PI, HONEY, (1 - k) * f);
            }
            int chips = minimal() ? 4 : 8;
            for (int i = 0; i < chips; i++) {
                float ang = i * Mth.TWO_PI / chips + hash(i, 3) * .6F;
                Vec3 out = across.scale(Mth.cos(ang)).add(down.scale(-Mth.sin(ang))).scale(.6).subtract(along.scale(.7 + .4 * hash(i, 5)));
                Vec3 at = face.add(out.scale(.28 * age)).add(0, -.012 * age * age, 0);
                fragment(c, at, out, .06F, i + age, f * (1 - smooth(8, 14, age)));
            }
            // And where it stopped, if a wall stopped it.
            if (far.distanceToSqr(aim) < com.jayptucker.heroesevolved.combo.Railgun.PIERCE * com.jayptucker.heroesevolved.combo.Railgun.PIERCE - .5
                    && c.glow() && age > 1) {
                float w = smooth(1, 10, age);
                c.ring(far.subtract(along.scale(.05)), along, .2F + .8F * w, .04F, 0, Mth.TWO_PI, HONEY, (1 - w) * f);
                if (age < 4) c.glow(far, .5F, CORE, f * (1 - age / 4));
            }
        }
    }

    /**
     * Drop Hammer, the engineer's half ({@code combo/DropHammer}): the plan of a pile driver over the foe; two posts, the
     * beam, the ram and its cap flying from the hand and snapping in on the server's ticks; the sheen; the ram falling;
     * the strike's flash and ring; the frame shattering, and every fragment flying home. Origin the foe's feet, target
     * where the engineer stood, seed the foe's id, scale the foe's height.
     */
    static void hammerFrame(Canvas c, Active a, float t) {
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Entity body = c.level.getEntity(a.seed());
        Vec3 feet = a.origin(), engineer = a.target();
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int plan = com.jayptucker.heroesevolved.combo.DropHammer.PLAN, sheen = com.jayptucker.heroesevolved.combo.DropHammer.SHEEN,
                land = com.jayptucker.heroesevolved.combo.DropHammer.LAND, home = com.jayptucker.heroesevolved.combo.DropHammer.HOME,
                parts = com.jayptucker.heroesevolved.combo.DropHammer.PARTS;
        float life = a.piece().ticks;
        int seed = a.seed() * 7 + 21;
        Vec3 handAt = p != null ? hand(c, p, .62) : engineer.add(0, 1.3, 0);
        Vec3 across = com.jayptucker.heroesevolved.combo.DropHammer.across(feet, engineer);
        float yaw = (float) Math.atan2(across.z, across.x);
        double top = com.jayptucker.heroesevolved.combo.DropHammer.top(h), half = com.jayptucker.heroesevolved.combo.DropHammer.ramHalf(width);
        Vec3 left = com.jayptucker.heroesevolved.combo.DropHammer.post(feet, engineer, width, -1),
                right = com.jayptucker.heroesevolved.combo.DropHammer.post(feet, engineer, width, 1);
        Vec3 ram = com.jayptucker.heroesevolved.combo.DropHammer.ram(feet, h, t);
        // The parts, as boxes: centre and half sizes along across, up and the frame's depth.
        Vec3[] at = {left.add(0, top * .5, 0), right.add(0, top * .5, 0), feet.add(0, top, 0), ram, ram.add(0, .62, 0)};
        float[][] size = {{.14F, (float) top * .5F + .14F, .14F}, {.14F, (float) top * .5F + .14F, .14F},
                {(float) (half + com.jayptucker.heroesevolved.combo.DropHammer.APART) + .3F, .14F, .2F},
                {(float) half, .55F, (float) half}, {(float) half * .7F, .08F, (float) half * .7F}};
        // The frame stands until the ram has rested on the foe a moment, then shatters; the ram and cap fall with the ram.
        int shatter = com.jayptucker.heroesevolved.combo.DropHammer.SHATTER;
        float standing = t < shatter ? Canvas.fade(t, life, 2, 0) : 0;
        for (int i = 0; i < parts; i++) {
            int lands = com.jayptucker.heroesevolved.combo.DropHammer.part(i);
            float[] s = size[i];
            if (t < plan || t >= shatter) continue;
            if (t < lands) {
                for (Vec3[] e : boxEdges(at[i], s[0], s[1], s[2], yaw, 0)) seam(c, e[0], e[1], .008F, standing * .5F);
                flight(c, handAt, at[i], (t - (lands - 8)) / 8F, 1.6F + i * .4F, .14F, seed + i, standing);
            } else {
                builtBox(c, at[i], s[0], s[1], s[2], yaw, 0, standing, 1 - smooth(lands, lands + 6, t));
                if (t < lands + 3 && c.glow()) c.glow(at[i], .5F * (1 - (t - lands) / 3), CORE, standing);
            }
        }
        // Chains from the beam to the cap while it hangs.
        if (t >= com.jayptucker.heroesevolved.combo.DropHammer.part(4) && t < com.jayptucker.heroesevolved.combo.DropHammer.DROP + 1) {
            Vec3 beam = feet.add(0, top - .14, 0), cap = ram.add(0, .7, 0);
            for (int k = -1; k <= 1; k += 2) {
                Vec3 off = across.scale(k * half * .5);
                seam(c, beam.add(off), cap.add(off), .025F, standing);
            }
        }
        // The sheen down the frame.
        if (t >= sheen && t < sheen + 8 && c.glow()) {
            float s = smooth(sheen, sheen + 8, t);
            Vec3 a0 = left.add(across.scale(-.3)).lerp(right.add(across.scale(.3)), s);
            c.line(a0, a0.add(0, top + .3, 0), .14F, CORE, (1 - s) * standing, (1 - s) * standing);
        }
        // The strike: a flash on the foe's head and a ring along the ground; then the frame shatters, amber shards thrown
        // out from every part of it.
        if (t >= land) {
            float hit = t - land, f = Canvas.fade(hit, life - land, 0, 12);
            Vec3 head = feet.add(0, h, 0);
            if (c.glow()) {
                if (hit < 5) c.glow(head, 2.2F * (1 - hit / 5), CORE, 1 - hit / 5);
                c.ring(feet.add(0, .06, 0), UP, .5F + 5 * smooth(0, 10, hit), .08F, 0, Mth.TWO_PI, HONEY, f * (1 - smooth(0, 12, hit)));
                if (hit < 4) c.ring(head.add(0, .02, 0), UP, (float) half + .2F + hit * .4F, .06F, 0, Mth.TWO_PI, CORE, 1 - hit / 4);
            }
        }
        if (t >= shatter) {
            float age = t - shatter, f = Canvas.fade(age, life - shatter, 0, 12);
            int n = minimal() ? 10 : 24;
            for (int i = 0; i < n; i++) {
                int part = i % parts;
                Vec3 from = at[part].add(across.scale((hash(seed, i) - .5) * 2 * size[part][0])).add(0, (hash(seed, i + 9) - .5) * 2 * size[part][1], 0);
                float g = hash(seed, i + 20) * Mth.TWO_PI;
                Vec3 dir = new Vec3(Mth.cos(g), .2 + hash(seed, i + 40) * .6, Mth.sin(g));
                Vec3 q = from.add(dir.scale(age * .22)).add(0, -.014 * age * age, 0);
                if (t < home) fragment(c, q, dir, .15F, age * .4F + i, f);
            }
            if (c.glow() && age < 3) for (Vec3 part : at) c.glow(part, .6F * (1 - age / 3), CORE, 1 - age / 3);
        }
        // Home: the Matter arcs back into the engineer's orbit.
        if (t >= home) {
            int n = minimal() ? 8 : 16;
            for (int i = 0; i < n; i++) {
                float k = (t - home - i * .6F) / 12F;
                float g = hash(seed, i + 20) * Mth.TWO_PI;
                Vec3 from = feet.add(Mth.cos(g) * 2, 1 + hash(seed, i + 40) * 1.5, Mth.sin(g) * 2);
                flight(c, from, handAt, k, 1.2F, .12F, seed + 50 + i, 1);
            }
        }
    }
}
