package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.assembly.AssemblyGeometry;
import com.jayptucker.heroesevolved.assembly.AssemblyUltimates.Citadel;
import com.jayptucker.heroesevolved.assembly.AssemblyUltimates.FieldHospital;
import com.jayptucker.heroesevolved.assembly.AssemblyUltimates.GrandDesign;
import com.jayptucker.heroesevolved.assembly.Ballista;
import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.Frame;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;


import static com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * What's too big to be one piece: a bridge and a hut on their way up, a wall that comes down on somebody, plates folded onto a friend, the
 * Ballista, and the three Ultimates. All of it goes up the same way, and that's how you can tell what it'll be before it is: thin lines
 * where a part's going, the part comes out of the builder's hand folded flat, and it opens where it lands with a spark. The parts are the
 * ones in {@link AssemblyShapes}, so a hammer six blocks high is the Hammer again and a roof is Plates.
 */
final class AssemblyBuilds {
    private AssemblyBuilds() {}

    private static final Vec3 UP = Frame.UP;
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static float k(float a, float b, float t) { return Mth.clamp((t - a) / (b - a), 0, 1); }
    /** A part going from nothing to all there in three ticks, a little past it, and back. */
    private static float opens(float e) { return e <= 0 ? .01F : e < 2 ? 1.12F * smooth(-.4F, 2, e) : 1.12F - .12F * smooth(2, 3.5F, e); }
    /** A folded piece {@code u} of the way there, up and over. */
    static void fly(Canvas c, AssemblyShapes s, Vec3 from, Vec3 to, float u, double over, float size, int seed) {
        if (u <= 0 || u >= 1) return;
        float e = u * u * (3 - 2 * u), was = Math.max(0, e - .16F);
        Vec3 at = from.lerp(to, e).add(0, Mth.sin(e * PI) * over, 0), tail = from.lerp(to, was).add(0, Mth.sin(was * PI) * over, 0);
        size *= (float) Math.clamp((at.distanceTo(c.camera()) - .4) / 1.5, 0, 1);
        if (size < .03F) return;
        s.folded(Frame.of(at, seed * 47).yaw(u * 7).pitch(u * 8 + seed), size);
        if (c.glow()) { c.line(tail, at, .12F * size, AMBER, 0, .6F); c.glow(at, .38F * size, HONEY, .35F); }
    }
    private static void clack(Canvas c, Vec3 at, float e, float size) { AssemblyWorks.clack(c, at, e, size); }
    private static void ring(Canvas c, Vec3 at, float r, float width, float[] col, float a) {
        if (a < .02F || c.solid()) return;
        if (c.soft()) c.ring(at, UP, r, width * 2, 0, TAU, DEEP, a * .5F); else c.ring(at, UP, r, width, 0, TAU, col, a);
    }

    // ------------------------------------------------------------------ a bridge, a hut

    /** The blocks go up by themselves, four a tick. This is what they're made out of, on its way: from their hands, along the length of it. */
    static void rise(Canvas c, Active a, float t) {
        AssemblyShapes s = new AssemblyShapes(c);
        Vec3 from = AssemblyArt.source(c, a, a.target()), mid = a.origin(), half = mid.subtract(a.target().add(0, .5, 0));
        // Something that's further off than it's wide has a length to it; round them, it hasn't.
        boolean goes = half.horizontalDistance() > a.scale() * .5;
        double wide = goes ? 1.1 : a.scale() * .75;
        int n = Math.clamp(Math.round(a.scale() * 3), 8, minimal() ? 8 : 24);
        for (int i = 0; i < n; i++) {
            float at = i * 11F / n, u = (t - at) / 6;
            Vec3 to = mid.add(goes ? half.scale(-.9 + 1.8 * i / n) : Vec3.ZERO).add((hash(a.seed(), i) - .5) * 2 * wide, (hash(a.seed(), i + 40) - .5) * (goes ? .8 : 1.6 * wide), (hash(a.seed(), i + 80) - .5) * 2 * wide);
            fly(c, s, from, to, u, .7 + .06 * i, .7F, i);
            if (i % 2 == 0) clack(c, to, t - at - 6, .55F);
        }
    }

    // ------------------------------------------------------------------ Felled Span (assembly/FelledSpan)

    /**
     * Where it's coming down is on the ground from the start, and it doesn't move: a frame that fills as the time goes. The wall's lines, its
     * blocks one a tick, bottom row first ({@code AssemblyGeometry.spanArrival}); a moment standing; and it goes over about the far foot of
     * its base ({@code spanTilt}) and lies where the real ones then are. Scale its rows, and under one it's been called off.
     */
    static void span(Canvas c, Active a, float t) {
        int rows = Math.min(Math.round(a.scale()), AssemblyGeometry.SPAN_ROWS);
        if (rows < 1 || SetPieceClient.superseded(a, Piece.MATTER_SPAN, c.tick())) return;
        Vec3 n = a.target().subtract(a.origin()), along = Vec3.atLowerCornerOf(Direction.getNearest(n.x, 0, n.z).getNormal());
        Vec3 foot = Vec3.atBottomCenterOf(net.minecraft.core.BlockPos.containing(a.origin().add(0, .1, 0)));
        AssemblyShapes s = new AssemblyShapes(c);
        Frame ground = Frame.along(foot.add(along.scale(.5)), along);
        int land = AssemblyGeometry.SPAN_LAND, cells = rows * AssemblyGeometry.SPAN_WIDTH;
        if (t < land) {
            // The strip.
            float warn = smooth(0, 3, t), beat = .6F + .4F * Mth.sin(t * (.35F + .9F * t / land)), full = rows * smooth(2, land, t);
            Vec3 l = ground.at(0, .03, -1.5), r = ground.at(0, .03, 1.5), fl = ground.at(rows, .03, -1.5), fr = ground.at(rows, .03, 1.5);
            if (c.soft()) {
                float fill = warn * .3F * beat;
                Vec3 ml = ground.at(full, .03, -1.5), mr = ground.at(full, .03, 1.5);
                c.tri(l, r, mr, AMBER, fill, fill, fill); c.tri(l, mr, ml, AMBER, fill, fill, fill);
            }
            for (Vec3[] e : new Vec3[][]{{l, r}, {fl, fr}, {l, fl}, {r, fr}}) line(c, e[0], e[1], .035F, warn);
            // The wall: over about the far foot of its base, which is where the strip starts.
            Frame up = ground.pitch(-AssemblyGeometry.spanTilt(t));
            Vec3 from = AssemblyArt.source(c, a, a.origin());
            for (int i = 0; i < cells; i++) {
                float at = AssemblyGeometry.spanArrival(i);
                Frame f = up.on(-.5, i / 3 + .5, i % 3 - 1);
                if (t < at) { s.sized(f.p(), 1).ghost(.55F * warn).cell(f); s.ghost(0); fly(c, s, from, f.p(), (t - at + 5) / 5, .7, .8F, i); }
                else { s.sized(f.p(), opens(t - at)).cell(f); s.sized(f.p(), 1); clack(c, f.p(), t - at, .5F); }
            }
            // It takes the air with it.
            if (t > AssemblyGeometry.SPAN_TOPPLE + 2 && c.glow()) {
                Frame was = ground.pitch(-AssemblyGeometry.spanTilt(t - 2));
                for (int i = -1; i <= 1; i++) c.line(was.at(-.5, rows - .3, i * 1.3), up.at(-.5, rows - .1, i * 1.3), .14F, HONEY, 0, .55F);
            }
            return;
        }
        float e = t - land;
        Vec3 mid = ground.at(rows * .5, .1, 0);
        ring(c, mid, 1 + (1.4F + rows * .55F) * smooth(0, 9, e), .11F, HONEY, 1 - k(2, 12, e));
        for (int i = 0; i < rows; i++) clack(c, ground.at(i + .5, .6, i % 2 == 0 ? -1.2 : 1.2), e - i * .5F, .8F);
        AssemblyWorks.burst(c, mid.add(0, .3, 0), e, minimal() ? 5 : 12, a.seed());
    }
    /** A line that shows at noon. */
    private static void line(Canvas c, Vec3 a, Vec3 b, float w, float alpha) {
        if (alpha < .02F) return;
        if (c.soft()) c.line(a, b, w * 2, DEEP, alpha * .5F, alpha * .5F); else if (c.glow()) c.line(a, b, w, HONEY, alpha, alpha);
    }

    // ------------------------------------------------------------------ Breakaway (assembly/Breakaway)

    /**
     * Plates on somebody's front, side, back and side, going round with them ({@code AssemblyGeometry.plateAt}). Sent again every second and
     * whenever one bursts. The seed's first four bits are the ones still on, and the rest is how long ago it was cast: one that hasn't got
     * there yet is lines, and a piece on its way from the hand at the origin.
     */
    static void brace(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        int on = a.seed() & 15;
        if (on == 0 || body == null || !body.isAlive() || SetPieceClient.superseded(a, Piece.MATTER_BRACE, c.tick()) || t > a.piece().ticks - .5F) return;
        float age = t + (a.seed() >>> 4), w = body.getBbWidth(), h = body.getBbHeight();
        float yaw = body instanceof LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : body.getYRot();
        Vec3 feet = body.getPosition(c.partial);
        Minecraft mc = Minecraft.getInstance();
        boolean self = body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
        double hw = Mth.clamp(w * .42, .16, .6), hh = Mth.clamp(h * .18, .14, .55);
        AssemblyShapes s = new AssemblyShapes(c);
        for (int i = 0; i < AssemblyGeometry.BRACE_PLATES; i++) {
            if ((on & 1 << i) == 0) continue;
            Vec3 out = AssemblyGeometry.plateFacing(i, yaw), at = AssemblyGeometry.plateAt(feet, w, h, out).add(out.scale(.03));
            // In their own eyes there's the bottom edge of it, and nothing in the way.
            if (self) at = at.subtract(0, .28, 0);
            Frame f = Frame.along(at, out);
            float land = AssemblyGeometry.braceArrival(i), e = age - land;
            if (e < 0) { s.sized(at, 1).ghost(.6F * smooth(0, 2, age)).plate(f, hw, hh); s.ghost(0); fly(c, s, a.origin(), at, (age - land + 5) / 5, .5, .6F, i); continue; }
            s.sized(at, opens(e)).plate(f, hw, hh);
            s.pin(f.on(.05, 0, 0), .05);
            s.sized(at, 1);
            clack(c, at.add(out.scale(.1)), e, .6F);
        }
    }

    // ------------------------------------------------------------------ the Ballista (assembly/Ballista)

    /** The parts of it, in the order {@code Ballista.lands} brings them: three legs, what's on top of them, the stock, two limbs, the string and the bolt. */
    private static final int LEGS = 3, HUB = 3, STOCK = 4, LIMB = 5, STRING = 7, BOLT = 8;
    /** Standing at {@code base} and turned on {@code aim}. */
    private static Frame aimed(Vec3 base, Vec3 aim) {
        Vec3 top = base.add(0, Ballista.MUZZLE, 0), d = aim.subtract(top);
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        d = d.normalize();
        double up = Mth.clamp(d.y, -.6, .6);
        Vec3 flat = d.multiply(1, 0, 1);
        flat = flat.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : flat.normalize();
        return Frame.along(top, flat.scale(Math.sqrt(1 - up * up)).add(0, up, 0));
    }
    /** Where the part is when it's on. */
    private static Vec3 seat(Vec3 base, Frame f, int part) {
        if (part < LEGS) { double g = part * TAU / 3 + .5; return base.add(Math.cos(g) * .4, .5, Math.sin(g) * .4); }
        return switch (part) { case HUB -> base.add(0, 1.05, 0); case STOCK -> f.at(.1, 0, 0); case LIMB -> f.at(.5, 0, .45); case LIMB + 1 -> f.at(.5, 0, -.45); default -> f.at(.15, .1, 0); };
    }
    /** One of them. {@code draw}: how far the string's back. */
    private static void part(AssemblyShapes s, Vec3 base, Frame f, int part, float draw) {
        if (part < LEGS) {
            double g = part * TAU / 3 + .5;
            Vec3 foot = base.add(Math.cos(g) * .78, .06, Math.sin(g) * .78);
            s.beam(foot, base.add(Math.cos(g) * .08, 1, Math.sin(g) * .08), .05, HONEY);
            s.box(Frame.of(foot, 0), .13, .05, .13, AMBER);
            return;
        }
        double back = -.05 - .5 * draw;
        switch (part) {
            case HUB -> { s.pin(Frame.of(base.add(0, 1.05, 0), 0), .15); s.box(Frame.along(base.add(0, 1.2, 0), f.x().multiply(1, 0, 1)), .12, .12, .06, AMBER); }
            case STOCK -> { s.box(f, .1, -.03, 0, .75, .07, .1, AMBER); for (int i = -1; i <= 1; i += 2) s.box(f, .1, .06, i * .08, .75, .03, .025, HONEY); s.box(f, -.6, -.06, 0, .1, .12, .12, RESIN); }
            case LIMB, LIMB + 1 -> {
                // Bent back when it's drawn, and straight when it's gone.
                int side = part == LIMB ? 1 : -1;
                Vec3 root = f.at(.72, 0, side * .1), knee = f.at(.7 - .1 * draw, .02, side * .5), tip = f.at(.52 - .28 * draw, 0, side * .92);
                s.beam(root, knee, .075, AMBER); s.beam(knee, tip, .05, HONEY);
                s.pin(new Frame(root, f.x(), f.y(), f.z()), .09); s.box(new Frame(tip, f.x(), f.y(), f.z()), .06, .06, .06, RESIN);
            }
            case STRING -> { for (int i = -1; i <= 1; i += 2) s.beam(f.at(.52 - .28 * draw, 0, i * .92), f.at(back, .08, 0), .014, SPARK); }
            default -> s.blade(f.on(back + .03, .1, 0), 1.05, .07);
        }
    }
    /** The parts come out of the hand and go on, legs first, on the ticks {@code Ballista.lands} gives. */
    static void ballista(Canvas c, Active a, float t) {
        if (newer(a, Piece.MATTER_TURRET)) return;
        AssemblyShapes s = new AssemblyShapes(c);
        Vec3 base = a.origin(), from = AssemblyArt.source(c, a, base);
        Frame f = aimed(base, a.target().add(0, Ballista.MUZZLE, 0));
        for (int i = 0; i < Ballista.PARTS; i++) {
            float land = Ballista.lands(i);
            Vec3 at = seat(base, f, i);
            if (t < land) { s.sized(at, 1).ghost(.55F * smooth(0, 3, t)); part(s, base, f, i, 1); s.ghost(0); fly(c, s, from, at, (t - land + 6) / 6, .9, .75F, i); continue; }
            s.sized(at, opens(t - land)); part(s, base, f, i, 1); s.sized(at, 1);
            clack(c, at, t - land, .7F);
        }
    }
    /**
     * One beat of it: turned on whoever it's on, and with one in the seed the bolt's gone, at {@code Ballista.BOLT_SPEED}, and the next goes on
     * before the beat's out. Two in the seed and it's been taken apart. What's been put in it is in the scale.
     */
    static void turret(Canvas c, Active a, float t) {
        Vec3 base = a.origin(), aim = a.target();
        AssemblyShapes s = new AssemblyShapes(c);
        boolean fired = a.seed() == 1;
        if (a.seed() < 2 && !newer(a, Piece.MATTER_TURRET)) {
            Frame f = aimed(base, aim);
            float next = k(Ballista.SHOT - 8, Ballista.SHOT - 2, t), draw = fired ? Math.max(1 - k(0, 1.2F, t), smooth(0, 1, next)) : 1;
            for (int i = 0; i < BOLT; i++) part(s, base, f, i, draw);
            if (!fired || next > 0) { s.sized(f.p(), fired ? opens(next * 4) : 1); part(s, base, f, BOLT, draw); s.sized(f.p(), 1); }
            int in = Math.round(a.scale()) - 2;
            if (in >= 0 && in < BitKind.values().length) s.small(BitKind.values()[in], Frame.along(base.add(0, 1.3, 0), f.x().multiply(1, 0, 1)).on(-.55, .1, 0), a.age(c.partial) * .2F);
        }
        if (!fired) return;
        Vec3 from = base.add(0, Ballista.MUZZLE + .1, 0), way = aim.subtract(from).normalize();
        double far = from.distanceTo(aim), gone = t * Ballista.BOLT_SPEED;
        if (gone < far) {
            s.blade(Frame.along(from.add(way.scale(gone)), way).roll(t * .6F), 1.05, .07);
            Vec3 at = from.add(way.scale(gone));
            if (c.soft()) c.line(at.subtract(way.scale(Math.min(gone, 3.5))), at, .16F, DEEP, 0, .4F);
            else if (c.glow()) c.line(at.subtract(way.scale(Math.min(gone, 3.5))), at, .09F, HONEY, 0, .8F);
        }
    }
    /** Whether {@code by} has been sent for the same place since. */
    private static boolean newer(Active a, Piece by) {
        boolean after = a.piece() != by;
        for (Active o : SetPieceClient.running(by)) { if (o == a) after = true; else if (after && o.origin().equals(a.origin())) return true; }
        return false;
    }

    // ------------------------------------------------------------------ Ultimates (assembly/AssemblyUltimates)

    /** How long the great hammer's handle is, how high up it's held, and how far it's come down. */
    private static final double HANDLE = 4;
    private static final float HELD = 1.05F, BACK = 1.6F, DOWN = -.21F;
    /**
     * Grand Design. A cage goes up round somebody, a bar at a time ({@code GrandDesign.bar}). Then lines, high up, and it's a hammer, and that
     * goes up as well ({@code part}). It goes back, and it comes down through the cage and them, and what's left of all of it goes home.
     * Scale: how tall they are, and eight for every other piece of theirs that's gone into it, which makes it bigger.
     */
    static void design(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Entity foe = UltArt.foe(c, a);
        int more = (int) (a.scale() / 8), seed = a.seed() * 7 + 5;
        float tall = Math.max(.8F, a.scale() - more * 8);
        double big = 1 + more * .08;
        Vec3 base = a.target(), hand = p != null ? AssemblyArt.hand(c, p, .62) : a.origin().add(0, 1.3, 0), feet = foe != null ? foe.getPosition(c.partial) : base;
        AssemblyShapes s = new AssemblyShapes(c);
        // The cage.
        if (t >= GrandDesign.CAGE_PLAN && t < GrandDesign.IMPACT) {
            double hy = tall * .55 + .15;
            Frame f = Frame.along(feet.add(0, hy, 0), a.facing().multiply(1, 0, 1));
            for (int i = 0; i < GrandDesign.BARS; i++) {
                Vec3[] e = bar(f, i, .85, hy);
                Vec3 mid = e[0].lerp(e[1], .5);
                int lands = GrandDesign.bar(i);
                if (t < lands) { s.ghost(.6F * smooth(GrandDesign.CAGE_PLAN, GrandDesign.CAGE_PLAN + 4, t)).beam(e[0], e[1], .05, HONEY); s.ghost(0); fly(c, s, hand, mid, (t - lands + 8) / 8, 1.1, .9F, seed + i); continue; }
                s.sized(mid, opens(t - lands)).beam(e[0], e[1], .055, i % 2 == 0 ? HONEY : AMBER);
                s.sized(mid, 1);
                for (Vec3 end : e) s.box(new Frame(end, f.x(), f.y(), f.z()), .1, .1, .1, RESIN);
                clack(c, mid, t - lands, .7F);
            }
        }
        // The hammer: it swings about the end of its handle, and that's where the ground is when it's down.
        if (t >= GrandDesign.HAMMER_PLAN && t < GrandDesign.HOME) {
            float u = (t - GrandDesign.SWING) / (GrandDesign.IMPACT - GrandDesign.SWING);
            float up = u <= 0 ? HELD + .03F * Mth.sin(t * .3F) : u < .45F ? Mth.lerp(smooth(0, .45F, u), HELD, BACK) : u < 1 ? Mth.lerp(k(.45F, 1, u) * k(.45F, 1, u), BACK, DOWN) : DOWN + .1F * Mth.sin((t - GrandDesign.IMPACT) * 1.5F) * (float) Math.exp(-(t - GrandDesign.IMPACT) * .7F);
            double l = HANDLE * big;
            Vec3 flat = a.facing().multiply(1, 0, 1).normalize();
            Frame h = Frame.along(base.subtract(flat.scale(l * Math.cos(DOWN))).add(0, big - l * Math.sin(DOWN), 0), flat).pitch(up);
            for (int i = 0; i < GrandDesign.PARTS; i++) {
                Vec3 at = h.at(new double[]{l, l, l, l * .62, l * .22, 0}[i], new double[]{.55 * big, -.55 * big, 0, 0, 0, 0}[i], 0);
                int lands = GrandDesign.part(i);
                if (t < lands) { s.ghost(.6F * smooth(GrandDesign.HAMMER_PLAN, GrandDesign.HAMMER_PLAN + 4, t)); hammer(s, h, i, l, big); s.ghost(0); fly(c, s, hand, at, (t - lands + 10) / 10, 3, 1.4F, seed + 20 + i); continue; }
                s.sized(at, opens(t - lands)); hammer(s, h, i, l, big); s.sized(at, 1);
                clack(c, at, t - lands, 1.5F);
            }
            // Down through the air.
            if (u > .5F && u < 1.3F && c.glow()) {
                float was = Mth.lerp(k(.45F, 1, u - .3F) * k(.45F, 1, u - .3F), BACK, DOWN);
                for (int i = -1; i <= 1; i++) c.line(new Frame(h.p(), flat, UP, h.z()).pitch(was).at(l, -big, i * .4 * big), h.at(l, -.6 * big, i * .4 * big), .3F, HONEY, 0, .7F * (1 - k(1, 1.3F, u)));
            }
            // The light runs along it before it goes.
            float shine = k(GrandDesign.SHEEN, GrandDesign.SHEEN + 5, t);
            if (shine > 0 && shine < 1 && c.glow()) c.glow(h.at(l * shine, .1, 0), 1.1F * (float) big, SPARK, .9F * Mth.sin(shine * PI));
        }
        float e = t - GrandDesign.IMPACT;
        if (e >= 0) {
            Vec3 at = base.add(0, .1, 0);
            AssemblyActs.bang(c, at.add(0, .4, 0), e, 3.4F * (float) big);
            for (int i = 0; i < 2; i++) ring(c, at.add(0, .02 + i * .04, 0), .8F + (6.5F - i * 2.5F) * (1 - (1 - k(0, 13, e)) * (1 - k(0, 13, e))), .2F, i == 0 ? HONEY : SPARK, 1 - k(3, 14, e));
            // What the cage was, all over the place.
            int n = minimal() ? 8 : 20;
            float home = t - GrandDesign.HOME;
            for (int i = 0; i < n; i++) {
                float g = hash(seed, i) * TAU, far = 1.5F + 3 * hash(seed, i + 20), v = Math.min(1, e / 10);
                Vec3 lies = base.add(Math.cos(g) * far * v, .15 + 1.8 * (v - v * v) * 2, Math.sin(g) * far * v);
                float u = (home - i * .7F) / 13;
                if (u <= 0) s.box(Frame.of(lies, i * 61).pitch(v < 1 ? e * .6F + i : i).roll(i * 2), .35, .05, .05, i % 2 == 0 ? HONEY : AMBER);
                else fly(c, s, lies, hand, u, 1.4, .9F, seed + 50 + i);
            }
        }
    }
    /** The hammer's six parts on {@code h}, which is the end of its handle: the two halves of its head, the band that keeps them together, and three of handle. */
    private static void hammer(AssemblyShapes s, Frame h, int part, double l, double k) {
        switch (part) {
            case 0 -> { s.box(h, l, .58 * k, 0, .5 * k, .42 * k, .5 * k, AMBER); s.box(h, l, .97 * k, 0, .42 * k, .05 * k, .42 * k, HONEY); }
            case 1 -> { s.box(h, l, -.58 * k, 0, .5 * k, .42 * k, .5 * k, AMBER); s.box(h, l, -.97 * k, 0, .44 * k, .06 * k, .44 * k, SPARK); }
            case 2 -> { s.box(h, l, 0, 0, .55 * k, .17 * k, .55 * k, RESIN); for (int i = -1; i <= 1; i += 2) s.box(h, l, 0, i * .56 * k, .16 * k, .1 * k, .03 * k, HONEY); s.pin(h.on(l + .5 * k, 0, 0), .12 * k); }
            case 3 -> { s.box(h, l * .66, 0, 0, l * .22, .11 * k, .11 * k, HONEY); s.box(h, l * .46, 0, 0, .1 * k, .15 * k, .15 * k, RESIN); }
            case 4 -> { s.box(h, l * .24, 0, 0, l * .2, .1 * k, .1 * k, AMBER); for (int i = 0; i < 3; i++) s.box(h, l * (.1 + .1 * i), 0, 0, .05 * k, .125 * k, .125 * k, DEEP); }
            default -> s.pin(h, .17 * k);
        }
    }
    /** Edge {@code i} of a box round {@code f}: the four at the bottom, the four that stand, the four on top. */
    private static Vec3[] bar(Frame f, int i, double hw, double hy) {
        double[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        double[] a = q[i % 4], b = q[(i + 1) % 4];
        return i / 4 == 1 ? new Vec3[]{f.at(a[0] * hw, -hy, a[1] * hw), f.at(a[0] * hw, hy, a[1] * hw)}
                : new Vec3[]{f.at(a[0] * hw, i < 4 ? -hy : hy, a[1] * hw), f.at(b[0] * hw, i < 4 ? -hy : hy, b[1] * hw)};
    }

    /** One side of something that isn't square: beams round it, the glass, a bar across, and a pin where that meets. */
    private static void side(Canvas c, AssemblyShapes s, Vec3[] q, float open, boolean ghost) {
        Vec3 mid = Vec3.ZERO;
        for (Vec3 v : q) mid = mid.add(v.scale(1D / q.length));
        s.sized(mid, open).ghost(ghost ? open : 0);
        if (ghost) s.sized(mid, 1);
        for (int i = 0; i < q.length; i++) s.beam(q[i], q[(i + 1) % q.length], .05, HONEY);
        if (!ghost) {
            for (int i = 0; i < q.length; i++) s.beam(mid, q[i].lerp(q[(i + 1) % q.length], .5), .022, DEEP);
            s.pin(Frame.along(mid, q[1].subtract(q[0])), .06);
            if (c.soft()) for (int i = 1; i < q.length - 1; i++) {
                Vec3 m = mid;
                Vec3[] v = {q[0], q[i], q[i + 1]};
                for (int j = 0; j < 3; j++) v[j] = m.add(v[j].subtract(m).scale(open * .97));
                c.tri(v[0], v[1], v[2], AMBER, .36F, .36F, .36F);
            }
        }
        s.ghost(0).sized(mid, 1);
    }
    /** The {@code i}th of the Citadel's twelve, six round the bottom and six leaning in over them. */
    private static Vec3[] wall(Vec3 feet, float r, int i) {
        double a = Citadel.angle(i), half = Math.PI / 6 - .02, y0 = i < 6 ? .05 : 1.33, y1 = i < 6 ? 1.27 : 2.5, r1 = i < 6 ? r : r * .8;
        return new Vec3[]{feet.add(Math.cos(a - half) * r, y0, Math.sin(a - half) * r), feet.add(Math.cos(a + half) * r, y0, Math.sin(a + half) * r),
                feet.add(Math.cos(a + half) * r1, y1, Math.sin(a + half) * r1), feet.add(Math.cos(a - half) * r1, y1, Math.sin(a - half) * r1)};
    }
    private static Vec3 middle(Vec3[] q) { Vec3 m = Vec3.ZERO; for (Vec3 v : q) m = m.add(v.scale(1D / q.length)); return m; }
    /**
     * The Citadel: twelve Plates round them that go where they go. Sent again every second (which one's in the seed, and less than none is it
     * coming apart). Scale: its radius, and eight for every one they've taken off the inside to use somewhere else.
     */
    static void citadel(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a) || SetPieceClient.superseded(a, Piece.MATTER_ULT_CITADEL, c.tick())) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Vec3 feet = p != null ? p.getPosition(c.partial) : a.origin(), hand = p != null ? AssemblyArt.hand(c, p, .62) : feet.add(0, 1.3, 0);
        int off = (int) (a.scale() / 8), second = a.seed(), n = Citadel.PANELS - off;
        float r = a.scale() - off * 8, whole = second * 20 + t;
        AssemblyShapes s = new AssemblyShapes(c);
        for (int i = 0; i < n; i++) {
            Vec3[] q = wall(feet, r, i);
            if (second < 0) { float u = (t - i * .6F) / 11; if (u <= 0) side(c, s, q, 1, false); else fly(c, s, middle(q), hand, u, 1, .9F, i); continue; }
            int lands = Citadel.panel(i);
            if (whole < lands) { side(c, s, q, .55F * smooth(0, 3, whole), true); fly(c, s, hand, middle(q), (whole - lands + 6) / 6, .8, .9F, i); continue; }
            side(c, s, q, opens(whole - lands), false);
            clack(c, middle(q), whole - lands, 1);
        }
    }

    /**
     * The Field Hospital: four posts and a roof with eight sides, over a place. Sent again every second, like the Citadel. Whatever comes down
     * on the roof stops there.
     */
    static void hospital(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, Piece.MATTER_ULT_HOSPITAL, c.tick())) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Vec3 mid = a.origin(), hand = p != null ? AssemblyArt.hand(c, p, .62) : mid.add(0, 1.3, 0);
        float r = a.scale(), whole = a.seed() * 20 + t;
        double h = FieldHospital.HEIGHT;
        boolean over = a.seed() < 0;
        AssemblyShapes s = new AssemblyShapes(c);
        for (int i = 0; i < FieldHospital.PILLARS; i++) {
            double g = Math.PI / 4 + i * Math.PI / 2;
            Vec3 foot = mid.add(Math.cos(g) * r * .85, 0, Math.sin(g) * r * .85), top = foot.add(0, h, 0), half = foot.lerp(top, .5);
            int lands = FieldHospital.pillar(i);
            if (over) { float u = (t - i * .6F) / 12; if (u > 0) { fly(c, s, half, hand, u, 1.4, 1, i); continue; } }
            else if (whole < lands) { s.ghost(.6F * smooth(0, 3, whole)).beam(foot, top, .09, HONEY); s.ghost(0); fly(c, s, hand, half, (whole - lands + 5) / 5, 1, 1, i); continue; }
            Frame f = Frame.along(foot, mid.subtract(foot).multiply(1, 0, 1));
            s.sized(foot, over ? 1 : opens(whole - lands));
            s.box(f, 0, h * .5, 0, .08, h * .5, .08, HONEY); s.box(f, 0, .06, 0, .3, .06, .3, AMBER); s.box(f, 0, h * .5, 0, .11, .12, .11, RESIN);
            s.beam(f.at(0, h - .9, 0), f.at(.75, h + .1, 0), .05, AMBER);
            s.sized(foot, 1);
            if (!over) clack(c, half, whole - lands, 1.1F);
        }
        Vec3 apex = mid.add(0, h + 1.1, 0);
        for (int i = 0; i < FieldHospital.PANELS; i++) {
            double g0 = i * TAU / FieldHospital.PANELS, g1 = (i + 1) * TAU / FieldHospital.PANELS;
            Vec3[] q = {mid.add(Math.cos(g0) * r, h, Math.sin(g0) * r), mid.add(Math.cos(g1) * r, h, Math.sin(g1) * r), apex};
            int lands = FieldHospital.roof(i);
            if (over) { float u = (t - 2 - i * .6F) / 12; if (u > 0) { fly(c, s, middle(q), hand, u, 1.4, 1, 9 + i); continue; } side(c, s, q, 1, false); continue; }
            if (whole < lands) { side(c, s, q, .55F * smooth(4, 8, whole), true); fly(c, s, hand, middle(q), (whole - lands + 8) / 8, 1.6, 1, 9 + i); continue; }
            side(c, s, q, opens(whole - lands), false);
            clack(c, middle(q), whole - lands, 1.2F);
        }
        if (!over && whole >= FieldHospital.roof(FieldHospital.PANELS - 1)) s.eye(Frame.of(apex.add(0, .2, 0), whole * 2), .24, 1);
        if (!over) ring(c, mid.add(0, .05, 0), r, .05F, HONEY, .4F * smooth(0, 6, whole));
    }
}
