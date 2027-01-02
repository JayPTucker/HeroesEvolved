package com.jayptucker.heroesevolved.client.effects.setpiece;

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

    // ------------------------------------------------------------------ Power combos (combo/Railgun)

}
