package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.DuplicationPoses;
import com.jayptucker.heroesevolved.client.PaperFigure;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.client.effects.setpiece.DupShapes.*;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.LINK;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.snap;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.yaw;

/**
 * Every one of them who isn't a body in the world: the row of paper people that opens as one steps out, guests who are there
 * for one blow, a ring, a gate of seven, a tide of sixty-four. Asked for in the solid pass and drawn together at the end
 * of it, so sixty-four of them are one drawing.
 */
final class DupCrowd {
    /** The most in one frame, and how far off one is drawn without its armour, and without its cut edge. */
    private static final int MOST = 200;
    private static final double BARE = 28 * 28, PLAIN = 44 * 44;
    private static final List<PaperFigure.Of> ASKED = new ArrayList<>();
    /** A shadow somebody throws who isn't standing in it: where it starts, how it lies, and how dark. */
    private record Shade(Level level, Vec3 at, Vec3 along, double across, float strength) {}
    private static final List<Shade> SHADES = new ArrayList<>();
    private static boolean waiting;
    private static Vec3 eye = Vec3.ZERO;
    private static float day = 1;

    private DupCrowd() {}

    /** One of {@code who} standing at {@code at}. What it returns can still be told how it is folded and what colour is round it. */
    static PaperFigure.Of stand(Canvas c, AbstractClientPlayer who, Vec3 at, double yaw, Consumer<PlayerModel<?>> posing) {
        PaperFigure.Of o = new PaperFigure.Of(who, at, yaw, posing);
        if (!c.solid() || who == null) return o;
        ask(c);
        day = c.daylight;
        BlockPos in = BlockPos.containing(at.x, at.y + 1, at.z);
        o.light = LevelRenderer.getLightColor(c.level, in);
        o.bare = at.distanceToSqr(eye) > BARE;
        if (waiting && ASKED.size() < MOST) ASKED.add(o);
        return o;
    }
    private static void ask(Canvas c) {
        if (!waiting) { ASKED.clear(); SHADES.clear(); waiting = BodyCopies.figure(DupCrowd::draw); }
        eye = c.camera();
    }
    /** A soft shadow lying on the ground from {@code at}, {@code along} long. */
    static void shade(Canvas c, Vec3 at, Vec3 along, double across, double strength) {
        if (!c.solid() || strength < .02) return;
        ask(c);
        if (waiting && SHADES.size() < MOST) SHADES.add(new Shade(c.level, at.add(along.scale(.5)), along.scale(.5), across, (float) strength));
    }
    private static void draw(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
        waiting = false;
        List<PaperFigure.Of> all = List.copyOf(ASKED);
        for (Shade s : SHADES) PaperFigure.shadow(s.level, s.at, s.along, s.across, s.strength, eye, pose, buffers);
        ASKED.clear(); SHADES.clear();
        for (PaperFigure.Of o : all) {
            if (o.at.distanceToSqr(eye) > PLAIN) o.edge = 0;
            PaperFigure.draw(o, eye, day, pose, buffers);
        }
    }

    /** As thick as {@code k} says: a sheet of paper, and then, with a snap, a person. Nothing at all at 0. */
    static PaperFigure.Of filled(Canvas c, AbstractClientPlayer who, Vec3 at, double yaw, Consumer<PlayerModel<?>> posing, double k, Ink ink) {
        if (k <= 0) return new PaperFigure.Of(who, at, yaw, posing);
        PaperFigure.Of o = stand(c, who, at, yaw, posing);
        return k >= 1 ? o : o.whole(Math.max(.05, snap(k))).edge(1 - k + .05).halo(ink.c(), ink.d(), 1 - k);
    }
    /** Folding shut for good: flat by {@code k} .5, and then the sheet shuts edge on, to a line, to nothing. */
    static PaperFigure.Of shuts(Canvas c, AbstractClientPlayer who, Vec3 at, double yaw, Consumer<PlayerModel<?>> posing, double k, Ink ink) {
        if (k >= 1) return new PaperFigure.Of(who, at, yaw, posing);
        return stand(c, who, at, yaw, posing).whole(Math.max(.05, 1 - smooth(0, .5, k))).wide(1 - smooth(.45, 1, k)).edge(unit(k * 3)).halo(ink.c(), ink.d(), unit(k * 3));
    }
    /** The line of colour round somebody who is there already. */
    static void rim(Canvas c, AbstractClientPlayer who, Vec3 at, double yaw, Consumer<PlayerModel<?>> posing, Ink ink, double a) {
        if (a > .02 && c.solid()) stand(c, who, at, yaw, posing).ghost().halo(ink.c(), ink.d(), a);
    }

    /** What a row of them is like: how many (0 as many as it takes), how it arches, how sharply it zigzags, and how they run. */
    record Row(int n, double arch, double zig, float stride, float run) {
        static final Row PLAIN = new Row(0, 0, 1, 0, 0);
        static Row of(int n) { return new Row(n, 0, 1, 0, 0); }
        Row arch(double by) { return new Row(n, by, zig, stride, run); }
        Row zig(double by) { return new Row(n, arch, by, stride, run); }
        Row run(float stride, float run) { return new Row(n, arch, zig, stride, run); }
    }
    /**
     * The row of paper people: flat, hand in hand and hinged at the hands, opening from {@code a} to {@code b} as {@code open}
     * goes to 1, and shut onto {@code b} as {@code shut} does. A long one is never more than a dozen of them at once.
     */
    static void chain(Canvas c, AbstractClientPlayer who, Vec3 a, Vec3 b, double open, double shut, Ink ink, Row row) {
        if (!c.solid() || open <= .01) return;
        double far = a.distanceTo(b);
        if (far < .15) return;
        open = unit(open);
        shut = Math.max(unit(shut), open - 14 / far);
        Vec3 p0 = a.lerp(b, shut), p1 = a.lerp(b, open);
        double span = p0.distanceTo(p1);
        if (span < .05) return;
        int n = row.n > 0 ? row.n : Math.clamp((int) Math.ceil(Math.min(14, far) / .95), 2, 13);
        Vec3 way = b.subtract(a), side = right(flat(way));
        // Straight up or down they are still side by side.
        if (way.horizontalDistanceSqr() < .04) side = right(flat(c.camera().subtract(a)));
        double towards = c.camera().subtract(a.lerp(b, .5)).dot(side) > 0 ? 1 : -1, step = span / n, wide = Math.max(step / 2, LINK / 2), deep = Math.sqrt(Math.max(0, wide * wide - step * step / 4)) * .75 * .5 * row.zig;
        for (int i = 0; i < n; i++) {
            Vec3 h0 = p0.lerp(p1, i / (double) n).add(side.scale(i % 2 == 0 ? -deep : deep)), h1 = p0.lerp(p1, (i + 1) / (double) n).add(side.scale(i % 2 == 0 ? deep : -deep));
            Vec3 along = h1.subtract(h0), face = right(flat(along));
            if (face.dot(side) * towards < 0) face = face.scale(-1);
            double fit = Math.clamp(along.horizontalDistance() / LINK, .6, 1.25), up = row.arch * Math.sin(Math.PI * (i + .5) / n);
            stand(c, who, h0.lerp(h1, .5).add(0, up, 0), yaw(face), DuplicationPoses.linked((float) (.62 * fit), row.stride + i, row.run, 0)).whole(.05).edge(1).halo(ink.c(), ink.d(), 1);
        }
    }

    // ---- A ring of them

    /** How far apart their arms must be to reach the next one, {@code gap} blocks off. */
    static float spread(double gap) { return (float) Math.asin(Math.clamp((gap / 2 - .33) / .56, -.25, 1)); }

    /** Running, or standing, as far as {@code far} blocks a tick says. */
    static Consumer<PlayerModel<?>> does(AbstractClientPlayer who, ArmPose pose, double age, double stride, double run) { return DuplicationPoses.doing(who, pose, (float) age, (float) stride, (float) unit(run), false); }
}
