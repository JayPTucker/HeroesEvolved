package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.assembly.AssemblyGeometry;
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
 * Matter Assembly's blades in the air and what they bounce off, Matter on its way home, and the older pieces the combos and the gifted
 * still send. What's standing is {@link AssemblyWorks}, what happens once is {@link AssemblyActs}, and what's too big to be one piece is
 * {@link AssemblyBuilds}. The parts themselves, and what each colour means, are in {@link AssemblyShapes}; the places and ticks are
 * {@link AssemblyGeometry}'s, the same ones the server builds by.
 */
final class AssemblyArt {
    static final float[] AMBER = rgb(0xF2A848), SEAM = rgb(0xFFE3A0), PLATE = rgb(0xC79A62), DUST = {0.7F, 0.62F, 0.5F},
            CRYSTAL = rgb(0xBFE8FF), CORE = rgb(0xFFF1C8), HEAD = rgb(0x6E655C), HONEY = rgb(0xFFC766), DEEP = rgb(0x7A4513);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private AssemblyArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /** The hand a player builds with: from the shoulder along the look, or just below the view in first person. */
    static Vec3 hand(Canvas c, Player p, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            Vec3 look = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(reach + .15)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .36 : -.36)).subtract(up.scale(.4)));
        }
        return BodyAnchors.mainShoulder(p, c.partial, true).add(p.getViewVector(c.partial).scale(reach));
    }

    /** Where a construct's Matter comes from: the bound builder's hand, or above {@code fallback}. */
    static Vec3 source(Canvas c, Active a, Vec3 fallback) {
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

    /** One bit of Matter: a piece folded flat, turning over on its way along {@code along}, with a warm glint. */
    private static void fragment(Canvas c, Vec3 at, Vec3 along, float size, float spin, float alpha) {
        if (alpha < .02F) return;
        Vec3 d = along.lengthSqr() < 1e-6 ? UP : along.normalize();
        new AssemblyShapes(c).folded(AssemblyShapes.Frame.along(at, d).roll(spin).pitch(spin * .7F), size * 4 * Math.min(1, alpha * 1.6));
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
