package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.assembly.AssemblyGeometry;
import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.Frame;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.Pass;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * What happens once: a piece leaving a hand and opening where it lands, one machine setting off another, a spring under somebody, a door
 * nobody else can see, the tools they fight with, and the Big Machine going up and coming to bits. Everything's one of the shapes in
 * {@link AssemblyShapes}, and it's gone when it's done its job.
 */
final class AssemblyActs {
    private AssemblyActs() {}

    private static boolean own(Entity e) { Minecraft mc = Minecraft.getInstance(); return e != null && e == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON; }
    private static float k(float a, float b, float t) { return Mth.clamp((t - a) / (b - a), 0, 1); }
    private static float out(float k) { return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float sin(float v) { return Mth.sin(v); }
    /** Where the thing in somebody's hand is, and which way the arm that holds it points. In your own eyes it's where the first-person hand is. */
    private static Vec3[] arm(Canvas c, Entity who, boolean main, Vec3 fallback, Vec3 way) {
        if (!(who instanceof LivingEntity body)) return new Vec3[]{fallback, way};
        boolean right = main == (body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        if (own(who)) {
            Vec3 look = body.getViewVector(c.partial), side = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90), up = side.cross(look).normalize();
            Vec3 at = c.camera().add(look.scale(.75)).add(side.scale(right ? .36 : -.36)).subtract(up.scale(.34));
            return new Vec3[]{body instanceof Player p && main ? OwnHand.at(c, p, true, at) : at, look};
        }
        Vec3[] a = BodyMotion.arm(body, c.partial, right);
        Vec3 d = a[1].subtract(a[0]);
        return new Vec3[]{a[1], d.lengthSqr() < 1e-6 ? way : d.normalize()};
    }
    /** A ring on something flat, or facing somebody. */
    private static void ring(Canvas c, Vec3 at, Vec3 axis, float r, float width, float[] col, float a) {
        if (a < .02F || c.solid()) return;
        if (c.soft()) c.ring(at, axis, r, width * 2, 0, TAU, DEEP, a * .5F); else c.ring(at, axis, r, width, 0, TAU, col, a);
    }
    /** Something of theirs hits something. */
    static void bang(Canvas c, Vec3 at, float e, float size) {
        if (e < 0 || e > 10) return;
        float k = e / 10;
        ring(c, at, c.camera().subtract(at), size * (.15F + .75F * out(k)), .05F * size, SPARK, 1 - k);
        if (c.glow()) c.glow(at, .7F * size, SPARK, .8F * Math.max(0, 1 - e / 5));
        for (int i = 0; i < 5; i++) {
            Vec3 d = new Vec3(hash(i, 3) - .5, hash(i, 7) - .2, hash(i, 11) - .5).normalize();
            AssemblyWorks.chip(c, at.add(d.scale(size * (.1 + .9 * out(k)))), i + e * .5F, .05F * size, 1 - k);
        }
    }
    /** Where somebody's going to come down: dashes that run along it, and a ring at the end. */
    static void arc(Canvas c, Vec3 from, Vec3 to, float clock, float alpha) {
        if (c.solid() || to.lengthSqr() < 1e-6) return;
        double high = 2 + from.distanceTo(to) * .22;
        int n = Math.clamp((int) (from.distanceTo(to) * 2), 8, 40);
        for (int i = 0; i < n; i++) {
            float a = (i + (clock * .12F) % 1) / n, b = Math.min(1, a + .55F / n);
            Vec3 p = along(from, to, high, a), q = along(from, to, high, b);
            if (c.soft()) c.line(p, q, .13F, DEEP, .5F * alpha, .5F * alpha); else c.line(p, q, .055F, HONEY, alpha, alpha);
        }
        ring(c, to.add(0, .06, 0), Frame.UP, .55F + .06F * sin(clock * .3F), .06F, HONEY, alpha);
    }
    private static Vec3 along(Vec3 from, Vec3 to, double high, float u) { return from.lerp(to, u).add(0, high * 4 * u * (1 - u), 0); }

    /** Whether the next bit of its way has turned up, so this one needn't guess at it any more. */
    private static boolean followed(Active a) {
        for (Active b : SetPieceClient.running(a.piece())) if (b != a && b.start() >= a.start() && b.origin().distanceToSqr(a.target()) < .04) return true;
        return false;
    }
    /** How far along its bit of the way (0 to 1) it is, and a little further if it's going on and hasn't been told where. Less than nothing once it's not there. */
    private static float along(Active a, float t, boolean on) { return t <= 1 ? Math.max(0, t) : on ? t < 2.2F && !followed(a) ? t : -1 : t < 1.3F ? 1 : -1; }
    private static void trail(Canvas c, Vec3 from, Vec3 head, float width, float strong) {
        if (strong <= .02F) return;
        if (c.soft()) c.line(from, head, width * 1.8F, DEEP, 0, .3F * strong);
        else if (c.glow()) c.line(from, head, width, HONEY, 0, .4F * strong);
    }
    /** A blade that's been thrown ({@code assembly/Shards}): end over end, or straight as a spear, or flat and spinning, which comes back. */
    static void blade(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), step = a.target().subtract(from);
        if (step.lengthSqr() < 1e-6) return;
        int how = (int) (a.scale() / 8);
        float bright = a.scale() % 8, u = along(a, t, (how & 4) != 0);
        trail(c, from, from.add(step.scale(Math.max(0, u < 0 ? 1 : u))), .07F + .03F * bright, 1 - k(0, 4, t));
        if (u < 0) return;
        float clock = c.tick() % 2400 + c.tickPartial();
        Frame f = Frame.along(from.add(step.scale(u)), step);
        AssemblyShapes s = new AssemblyShapes(c);
        if ((how & 1) != 0) s.blade(f.roll(clock * .5F).on(-.75, 0, 0), 1.6, .13);
        else if ((how & 2) != 0) for (int i = 0; i < 2; i++) s.blade(f.roll(HALF - .6F).pitch(clock * 1.15F + i * 1.9F).on(-.08, 0, 0), .95, .16);
        else s.blade(f.pitch(-clock * 1.4F).on(-.42, 0, 0), .95, .11);
        if (c.glow()) c.glow(f.p(), .3F + .12F * bright, AMBER, .2F + .08F * bright);
    }
    /** Round Trip's ({@code assembly/RoundTrip}): a wheel with teeth, on its side. */
    static void disc(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), step = a.target().subtract(from);
        boolean on = a.scale() >= 8;
        float u = along(a, t, on), r = (float) AssemblyGeometry.DISC_RADIUS;
        trail(c, from, from.add(step.scale(Math.max(0, u < 0 ? 1 : u))), r * .9F, 1 - k(0, 4, t));
        if (u < 0) return;
        Frame f = Frame.along(from.add(step.scale(u)), step.multiply(1, .3, 1).add(1e-6, 0, 0));
        new AssemblyShapes(c).wheel(f.roll(HALF - .45F), r, (c.tick() % 2400 + c.tickPartial()) * 1.1F, .06, true);
        if (c.glow()) c.glow(f.p(), r * 1.5F, AMBER, .3F);
    }
    /** It's still in them. It hums a bit, and then it's chips. */
    private static void stuck(Canvas c, AssemblyShapes s, Entity who, Vec3 dir, float t, int seed) {
        if (!(who instanceof LivingEntity body) || !body.isAlive() && t > 6) return;
        Vec3 at = body.getPosition(c.partial).add(0, body.getBbHeight() * (.5 + .22 * hash(seed, 5)), 0).add(new Vec3(-dir.z, 0, dir.x).scale(body.getBbWidth() * .3 * (hash(seed, 9) - .5)));
        Vec3 root = at.subtract(dir.scale(body.getBbWidth() * .5 + .5));
        if (t < 13) { s.blade(Frame.along(root, dir).pitch(.22F * sin(t * 3.4F) * (float) Math.exp(-t * .3)), .85, .1); return; }
        float e = t - 13;
        for (int i = 0; i < 6; i++) AssemblyWorks.chip(c, root.add(dir.scale(i * .12)).add((hash(i, seed) - .5) * .09 * e, .03 * e - .018 * e * e, (hash(i, seed + 3) - .5) * .09 * e), i + e * .4F, .06F, 1 - e / 9);
    }
    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), to = a.target(), way = to.subtract(at);
        Vec3 dir = way.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : way.normalize(), flat = way.multiply(1, 0, 1).lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : way.multiply(1, 0, 1).normalize();
        Entity bound = a.bound(c);
        float size = a.scale(), life = a.piece().ticks;
        AssemblyShapes s = new AssemblyShapes(c);
        switch (a.piece()) {
            case MATTER_WAKE -> wake(c, s, bound, at, t);
            case MATTER_STUCK -> stuck(c, s, bound, dir, t, a.seed());
            case MATTER_FLIES -> {
                Vec3 from = bound == null || own(bound) ? arm(c, bound, true, at, dir)[0] : at;
                if (t < AssemblyGeometry.FLIES) { packet(c, s, from, to, t / AssemblyGeometry.FLIES, t, 1); return; }
                float e = (t - AssemblyGeometry.FLIES) / 8;
                if (e < 1) ring(c, to.add(0, .1, 0), Frame.UP, .3F + .8F * out(e), .05F, HONEY, .8F * (1 - e));
            }
            case MATTER_GATHERS -> {
                int n = Math.clamp(Math.round(size), 1, 6);
                Vec3 home = bound == null ? to : bound.getPosition(c.partial).add(0, 1.4, 0);
                for (int i = 0; i < n * 2; i++) { float u = (t - i * 1.1F) / 11; if (u > 0 && u < 1) packet(c, s, at.add((hash(i, a.seed() % 97) - .5) * .9, hash(i, 5) * .8 - .3, (hash(i, 9) - .5) * .9), home, u * u * (3 - 2 * u), t + i, .85F); }
            }
            case MATTER_LEADS -> {
                // Along the ground, and there.
                float u = k(0, 4, t), f = 1 - k(5, life, t);
                Vec3 p = at.add(0, -.3, 0), q = to.add(0, -.3, 0), head = p.lerp(q, u);
                if (c.soft()) c.line(p, head, .16F, DEEP, .1F * f, .6F * f);
                if (c.glow()) { c.line(p, head, .07F, HONEY, .1F * f, f); c.glow(head, .7F, SPARK, .8F * f); }
                AssemblyWorks.clack(c, to, t - 4, .8F);
            }
            case MATTER_CONE -> {
                if (SetPieceClient.superseded(a, Piece.MATTER_CONE, 0) || c.solid()) return;
                float f = 1 - k(5, life, t), clock = AssemblyWorks.clock(c);
                Vec3 eye = bound == null ? at : bound.getEyePosition(c.partial), look = bound == null ? dir : bound.getViewVector(c.partial);
                // It goes out in rings, and they get bigger, and they don't stop at the first thing they come to.
                double far = Math.min(24, way.length());
                for (int i = 0; i < 4; i++) { float u = (clock * .025F + i / 4F) % 1; if (u > .08F) ring(c, eye.add(look.scale(far * u)), look, (float) (far * u * .55), .05F + .05F * u, HONEY, .55F * f * smooth(.08F, .25F, u) * (1 - u)); }
            }
            case MATTER_KNOWS -> {
                Vec3 over = (bound == null ? at : bound.getPosition(c.partial)).add(0, (bound == null ? 1.8 : bound.getBbHeight()) + .55, 0);
                float in = opens(t, 5) * (1 - k(life - 4, life, t));
                s.eye(Frame.along(over, to.subtract(over)), .3 * in, t < 9 ? 1 : blink(t * 2 + 75));
            }
            case MATTER_LINE -> arc(c, at.add(0, .4, 0), to, AssemblyWorks.clock(c), 1 - k(2, life, t));
            case MATTER_WOUND -> {
                Frame f = Frame.of(at.add(0, 1.1, 0), 0).yaw(t * .5F);
                float in = opens(t, 4) * (1 - k(12, life, t));
                s.sized(f.p(), in);
                s.box(f, .04, .22, .04, RESIN);
                for (int i = -1; i <= 1; i += 2) s.box(f, i * .2, .32, 0, .16, .12, .03, SPARK);
                ring(c, at, Frame.UP, .5F + .9F * out(t / life), .06F, HONEY, 1 - t / life);
            }
            case MATTER_PARRY -> {
                Vec3[] h = arm(c, bound, true, at, dir);
                float in = opens(t, 3) * (1 - k(8, life, t));
                s.sized(h[0], Math.max(.01F, in));
                s.blade(Frame.along(h[0], flat).pitch(HALF - .25F).on(-.25, 0, 0), 1.15, .14);
                bang(c, h[0].add(flat.scale(.45)).add(0, .35, 0), t - 1, 1.2F);
            }
            case MATTER_BOUNCED -> {
                s.sized(at, 1 - k(12, life, t));
                s.spring(Frame.along(at, flat), pop(t + 1), Math.clamp(Math.round(size), 1, 3));
                ring(c, at.add(0, .1, 0), Frame.UP, .4F + (.9F + .3F * size) * out(t / life), .07F, SPARK, 1 - t / life);
            }
            case MATTER_SWING -> {
                // It comes round on its hinge.
                float u = k(0, 4, t), back = smooth(8, life, t), g = HALF * (1 - out(u));
                Frame f = Frame.along(at, flat).yaw(size < 0 ? -g : g);
                double w = Math.abs(size);
                if (c.solid()) return;
                for (int i = 1; i <= 3; i++) { Vec3 p = f.at(w * i / 3 * Math.sin(g), .4 + .5 * i, w * i / 3 * Math.cos(g)); if (c.glow()) c.line(p, p.subtract(flat.scale(.9 * (1 - u) + .2)), .08F, SPARK, .8F * (1 - back), 0); }
                bang(c, f.at(.3, 1, w * .5), t - 3, 1.4F);
            }
            case MATTER_TOPPLE -> {
                float g = HALF * sq(k(0, 6, t));
                s.sized(at, 1 - k(12, life, t));
                Frame f = Frame.along(at, flat).pitch(-g);
                s.plate(f.on(0, 1, 0), Math.max(.5, size * .5), 1);
                bang(c, at.add(flat.scale(1.6)).add(0, .2, 0), t - 6, 1.1F);
            }
            case MATTER_WHEELS -> {
                if (SetPieceClient.superseded(a, Piece.MATTER_WHEELS, 0) || !(bound instanceof LivingEntity body)) return;
                Vec3 feet = body.getPosition(c.partial), v = feet.subtract(new Vec3(body.xOld, body.yOld, body.zOld)).multiply(1, 0, 1);
                float clock = AssemblyWorks.clock(c);
                Vec3 facing = Vec3.directionFromRotation(0, Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot));
                Frame f = Frame.along(feet, facing);
                boolean goes = body.getPosition(1).subtract(body.getPosition(0)).horizontalDistanceSqr() > .002;
                if (size >= 1.5F) s.wheel(f.on(.02, .46, 0), .42, goes ? clock * .9F : clock * .05F, .07, false);
                else for (int i = -1; i <= 1; i += 2) { double x = goes ? .34 * Math.sin(clock * .2F) * i : 0; s.wheel(f.on(x, .16, i * .15), .15, clock * 1.1F, .05, false); }
                if (goes && c.glow()) for (int i = -1; i <= 1; i += 2) { Vec3 q = f.at(0, .05, i * (size >= 1.5F ? .05 : .15)); c.line(q, q.subtract(facing.scale(1.5)), .06F, HONEY, .7F, 0); }
            }
            case MATTER_RUNS_ON -> {
                float u = k(0, 10, t);
                s.sized(at.lerp(to, u).add(0, .4, 0), 1 - k(9, 13, t));
                s.wheel(Frame.along(at.lerp(to, u).add(0, .4, 0), flat), .38, u * (float) way.length() / .38F);
                if (c.glow()) c.line(at.lerp(to, Math.max(0, u - .25F)).add(0, .1, 0), at.lerp(to, u).add(0, .1, 0), .1F, HONEY, 0, .7F * (1 - k(9, life, t)));
            }
            case MATTER_LOADED -> {
                BitKind bit = BitKind.values()[Math.clamp(Math.round(size) - 1, 0, 4)];
                float u = k(0, 6, t);
                Frame f = Frame.along(at.add(0, 1.15 + 1.2 * (1 - u) * (1 - u), 0), flat);
                if (t < 14) { s.sized(f.p(), 1 - k(9, 14, t)); s.small(bit, f, t * .3F); }
                AssemblyWorks.clack(c, at.add(0, 1.2, 0), t - 6, 1);
            }
            case MATTER_SUIT_UP -> {
                Vec3 mid = (bound == null ? at : bound.getPosition(c.partial)).add(0, 1.3, 0);
                int n = Math.clamp(Math.round(size) * 3, 9, 26);
                for (int i = 0; i < n; i++) {
                    float u = k(i * .35F, i * .35F + 8, t), g = i * 2.4F + t * .25F;
                    if (u > 0 && u < 1) packet(c, s, mid.add(Math.cos(g) * 3.2, -1 + 2.4 * hash(i, 4), Math.sin(g) * 3.2), mid.add((hash(i, 1) - .5) * 1.1, (hash(i, 2) - .5) * 1.8, (hash(i, 3) - .5) * 1.1), u, t + i, .9F);
                }
                AssemblyWorks.clack(c, mid, t - 15, 2.4F);
                ring(c, mid.subtract(0, 1.25, 0), Frame.UP, 1 + 2.4F * out(k(14, life, t)), .12F, HONEY, t < 14 ? 0 : 1 - k(14, life, t));
            }
            case MATTER_SUIT_DOWN -> {
                // It hasn't got legs any more.
                Frame f = Frame.along(at, flat);
                int n = Math.clamp(Math.round(size), 3, 14) + 8;
                float fade = 1 - k(life - 12, life, t);
                for (int i = 0; i < n; i++) {
                    float side = hash(i, 1) - .5F, ahead = hash(i, 2) - .5F, drop = 3 + 5 * hash(i, 3), u = k(1 + i * .25F, 1 + i * .25F + drop, t);
                    Vec3 from = f.at(ahead * .8, .5 + 1.9 * hash(i, 4), side * 1.4), land = f.at(ahead * 3.8, .1, side * 3.6);
                    Vec3 p = from.lerp(land, u).add(0, (from.y - land.y) * (u - u * u) + (u >= 1 ? .3 * Math.abs(Math.sin((t - drop) * .7)) * Math.exp(-(t - drop) * .25) : 0), 0);
                    Frame g = Frame.of(p, i * 57).pitch(i * 2 + (1 - u) * 3 + (u >= 1 ? 0 : t * .3F)).roll(i);
                    if (c.solid() && fade > .02F) { if (i % 4 == 0) s.pin(g, .11 * fade); else s.box(g, (.12 + .32 * hash(i, 5)) * fade, .06 * fade, (.06 + .12 * hash(i, 6)) * fade, i % 3 == 0 ? HONEY : AMBER); }
                }
                ring(c, at.add(0, .1, 0), Frame.UP, .8F + 2.6F * out(k(4, 20, t)), .12F, DEEP, t < 4 ? 0 : 1 - k(4, 20, t));
            }
            case MATTER_FIST -> {
                Vec3 eye = (bound == null ? at.add(0, 1.6, 0) : bound.getEyePosition(c.partial)), look = bound == null ? dir : bound.getViewVector(c.partial);
                Vec3 side = look.cross(Frame.UP).normalize().scale(size < 0 ? -.8 : .8), hit = eye.add(look.scale(3)).subtract(0, .3, 0);
                float f = 1 - k(4, life, t);
                if (c.glow() && t > 1.5F) for (int i = -1; i <= 1; i++) c.line(eye.add(side).add(look.scale(1)).add(0, i * .3, 0), hit.add(0, i * .25, 0).add(side.scale(.3)), .1F, HONEY, 0, .7F * f);
                bang(c, hit, t - 4, 1.5F + .08F * Math.abs(size));
            }
            case MATTER_STAMP -> {
                float u = out(k(0, 12, t)), f = 1 - k(4, life, t);
                ring(c, at.add(0, .08, 0), Frame.UP, .5F + size * u, .2F * (1 - u) + .05F, SPARK, f);
                ring(c, at.add(0, .1, 0), Frame.UP, .3F + size * .6F * u, .1F, HONEY, f * .8F);
                for (int i = 0; i < 12; i++) {
                    float g = i * TAU / 12 + a.seed() % 7, r = size * (.35F + .5F * hash(i, 2)) * u;
                    AssemblyWorks.chip(c, at.add(Math.cos(g) * r, .15 + 1.3 * k(0, 5, t) * (1 - k(5, 14, t)) * hash(i, 3), Math.sin(g) * r), i + t * .3F, .12F, f);
                }
            }
            case MATTER_HAMMER -> tool(c, s, bound, at, dir, flat, t, life, 1);
            case MATTER_SAW -> saw(c, s, bound, at, flat, t, life);
            case MATTER_SPANNER -> {
                Vec3 foot = to.add(0, .22, 0);
                Vec3[] h = arm(c, bound, true, at.add(0, .5, 0), flat);
                Vec3 on = foot.subtract(h[0]);
                Frame f = Frame.along(h[0], on).roll(t < 5 ? 0 : 1.5F * out(k(5, 9, t)));
                s.sized(h[0], opens(t, 3) * (1 - k(12, life, t)));
                double l = Math.clamp(on.length(), .7, 1.5);
                s.box(f, l * .45, 0, 0, l * .45, .05, .035, AMBER);
                for (int i = -1; i <= 1; i += 2) s.box(f, l + .06, i * .14, 0, .16, .05, .05, HONEY);
                s.box(f, l * .9, 0, 0, .05, .18, .05, RESIN);
                bang(c, foot, t - 5, .9F);
            }
            case MATTER_CREEPER -> {
                if (SetPieceClient.superseded(a, Piece.MATTER_CREEPER, 0)) return;
                Vec3 feet = bound == null ? at : bound.getPosition(c.partial);
                Frame f = Frame.along(feet.add(0, .16, 0), bound instanceof LivingEntity b ? Vec3.directionFromRotation(0, Mth.rotLerp(c.partial, b.yBodyRotO, b.yBodyRot)) : flat);
                s.sized(feet, SetPieceClient.goesOn(a) ? 1 : opens(t, 4));
                s.floor(f, .34, .95);
                float clock = AssemblyWorks.clock(c);
                for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) s.wheel(f.on(x * .7, -.07, z * .32), .08, clock * 2, .03, false);
                if (c.glow()) for (int z = -1; z <= 1; z += 2) c.line(f.at(-.8, -.1, z * .3), f.at(-2.2, -.1, z * .3), .05F, HONEY, .7F, 0);
            }
            case MATTER_SLIDING_DOOR -> {
                // It opens beside them and shoves them a step, and it's still there for a second.
                float u = out(k(0, 4, t));
                Frame f = Frame.along(at, flat);
                s.sized(at.add(0, 1, 0), 1 - k(16, life, t));
                Vec3 from = f.at(0, 1, 0).subtract(flat.scale(1.3 * (1 - u)));
                s.plate(new Frame(from, f.x(), f.y(), f.z()), .62, 1);
                for (int i = -1; i <= 1; i += 2) s.box(f, -.6, i > 0 ? 2.02 : .03, 0, .7, .03, .05, RESIN);
                if (c.glow()) for (int i = 0; i < 3; i++) c.line(from.subtract(flat.scale(.2)).add(0, -.6 + .6 * i, 0), from.subtract(flat.scale(1.2)).add(0, -.6 + .6 * i, 0), .06F, HONEY, .7F * (1 - k(3, 8, t)), 0);
            }
            case MATTER_JACK -> {
                // There's a spring under them; and then there's the big hammer.
                s.spring(Frame.along(to, flat), pop(t), 2);
                if (t < 8) { ring(c, to.add(0, .1, 0), Frame.UP, .3F + 1.1F * out(t / 8), .07F, SPARK, 1 - t / 8); return; }
                tool(c, new AssemblyShapes(c), bound, at, dir, flat, t - 8, life - 8, 1.6F);
            }
            default -> {}
        }
    }
    private static float sq(float v) { return v * v; }

    /** A folded piece on its way, turning over as it goes, {@code u} of the way there. */
    private static void packet(Canvas c, AssemblyShapes s, Vec3 from, Vec3 to, float u, float t, float size) {
        Vec3 p = from.lerp(to, u).add(0, .6 * Math.sin(u * PI), 0);
        // What comes past their own eyes gets small on the way, or two of them are the whole view.
        size *= (float) Math.clamp((p.distanceTo(c.camera()) - .55) / 1.7, 0, 1);
        if (size < .03F) return;
        s.folded(Frame.of(p, 0).yaw(t * .9F).pitch(t * 1.1F), size);
        float v = Math.max(0, u - .3F);
        Vec3 q = from.lerp(to, v).add(0, .6 * Math.sin(v * PI), 0);
        if (c.glow()) { c.line(q, p, .13F * size, AMBER, 0, .65F); c.glow(p, .4F * size, HONEY, .4F); }
    }

    /**
     * The first one they ever make. Five pieces come in to their hands, one at a time, and it won't hold: twice it's nearly something, and
     * twice it jumps apart. When they get up with it, it locks ({@code AssemblyMotion.AWAKENED}), and it's a plate with a spring on it and a
     * wheel and a blade either side and an eye on top, looking about. It does nothing at all. Then it's Matter, and it's theirs.
     */
    private static void wake(Canvas c, AssemblyShapes s, Entity bound, Vec3 at, float t) {
        int whole = com.jayptucker.heroesevolved.assembly.AssemblyMotion.AWAKENED, over = whole + 18;
        Vec3 feet = bound == null ? at : bound.getPosition(c.partial);
        Vec3 ahead = Vec3.directionFromRotation(0, bound instanceof LivingEntity b ? Mth.rotLerp(c.partial, b.yBodyRotO, b.yBodyRot) : 0);
        Vec3[] one = arm(c, bound, true, feet.add(0, 1, 0).add(ahead.scale(.6)), ahead), two = arm(c, bound, false, feet.add(0, 1, 0).add(ahead.scale(.6)), ahead);
        Vec3 mid = one[0].lerp(two[0], .5).add(ahead.scale(.12));
        float up = smooth(whole, whole + 8, t);
        mid = mid.add(0, .12 + .5 * up, 0);
        // How near it is to holding: in, and out again, and in, and out, and in.
        float loose = t < 22 ? 1 - .72F * smooth(6, 21, t) : t < 26 ? Mth.lerp(out(k(22, 25, t)), .28F, .95F) : t < 38 ? Mth.lerp(smooth(26, 37, t), .95F, .2F) : t < 42 ? Mth.lerp(out(k(38, 41, t)), .2F, .9F) : Mth.lerp(smooth(42, whole, t), .9F, 0);
        BitKind[] all = BitKind.values();
        Frame f = Frame.along(mid, ahead).yaw(t < whole ? t * .06F : .06F * whole + .35F * sin((t - whole) * .3F) * up);
        if (t < over) for (int i = 0; i < all.length; i++) {
            float come = 2 + i * 4, g = i * TAU / 5;
            // Where it goes in the end, and where it is till then.
            Vec3 home = switch (all[i]) { case PLATE -> f.at(0, -.18, 0); case SPRING -> f.at(0, -.12, 0); case WHEEL -> f.at(0, .02, .24); case BLADE -> f.at(.05, .04, -.24); case EYE -> f.at(0, .34, 0); };
            Vec3 away = f.at(Math.cos(g) * .55, .1 + .16 * sin(g * 2 + t * .2F), Math.sin(g) * .55), p = home.lerp(away, loose);
            if (t < come + 5) { packet(c, s, feet.add(Math.cos(g) * .8, 1.1, Math.sin(g) * .8), p, k(come, come + 5, t), t + i * 3, .5F); continue; }
            float shake = t < whole ? (.05F + .12F * (1 - loose)) * k(come + 5, whole, t) : 0;
            Frame q = new Frame(p, f.x(), f.y(), f.z()).yaw(loose * (i * 1.3F + t * .1F) + shake * sin(t * 2.7F + i * 2)).roll(loose * .8F * sin(t * .23F + i) + shake * sin(t * 3.1F + i));
            s.sized(p, Math.min(1, .3F + (t - come - 5) * .2F));
            switch (all[i]) {
                case PLATE -> s.floor(q, .3, .3);
                case SPRING -> s.coil(q, .3, .13, 2);
                case WHEEL -> s.wheel(q, .2, t * (t < whole ? .1F : .5F), .04, false);
                case BLADE -> s.blade(q.on(-.2, 0, 0), .5, .07);
                case EYE -> s.eye(q, .14, blink(t + 30));
            }
            s.sized(p, 1);
        }
        // It nearly holds. It doesn't.
        for (int bad : new int[]{22, 38}) if (t >= bad) AssemblyWorks.clack(c, mid, (t - bad) * 1.6F, .45F);
        AssemblyWorks.clack(c, mid, t - whole, 1.9F);
        ring(c, feet.add(0, .08, 0), Frame.UP, .6F + 3.4F * out(k(whole, whole + 14, t)), .14F, HONEY, t < whole ? 0 : 1 - k(whole + 3, whole + 14, t));
        // And it goes round them, where it'll stay.
        if (t >= over) for (int i = 0; i < 8; i++) {
            float g = i * TAU / 8;
            packet(c, s, mid, feet.add(Math.cos(g) * .85, 1.1, Math.sin(g) * .85), k(over, over + 6, t), t + i * 3, .4F);
        }
    }

    /** A hammer, from the elbow: back over the shoulder, and down on the tick it lands (the third). */
    private static void tool(Canvas c, AssemblyShapes s, Entity who, Vec3 at, Vec3 dir, Vec3 flat, float t, float life, float size) {
        Vec3[] h = arm(c, who, true, at.add(0, 1.2, 0), flat);
        float down = sq(k(0, 3, t)), gone = opens(t + 1, 3) * (1 - k(life - 4, life, t));
        Frame f = Frame.along(h[0], flat).pitch(Mth.lerp(down, 2.2F, .12F));
        s.sized(h[0], Math.max(.01F, gone));
        double l = .85 * size;
        s.box(f, l * .5, 0, 0, l * .5, .035 * size, .035 * size, HONEY);
        s.box(f, l, 0, 0, .13 * size, .28 * size, .14 * size, AMBER);
        s.box(f, l, 0, 0, .15 * size, .07 * size, .16 * size, RESIN);
        s.box(f, l, -.3 * size, 0, .12 * size, .03 * size, .13 * size, SPARK);
        // The way it came.
        if (c.glow() && t < 7) {
            Vec3[] path = new Vec3[9];
            for (int i = 0; i < 9; i++) path[i] = Frame.along(h[0], flat).pitch(Mth.lerp(down * i / 8F, 2.2F, .12F)).at(l, 0, 0);
            c.ribbon(path, .24F * size, HONEY, 0, .6F * (1 - k(3, 7, t)));
        }
        bang(c, f.at(l + .15, -.25 * size, 0), t - 3, size);
    }
    /** A saw across by the third tick, and back the other way by the sixth. */
    private static void saw(Canvas c, AssemblyShapes s, Entity who, Vec3 at, Vec3 flat, float t, float life) {
        Vec3[] h = arm(c, who, true, at.add(0, 1.2, 0), flat);
        boolean back = t > 3.5F;
        float u = back ? out(k(3.5F, 6.5F, t)) : out(k(0, 3, t)), side = back ? -1 : 1, g = Mth.lerp(u, 1.15F, -1.05F) * side;
        Frame f = Frame.along(h[0], flat).yaw(g);
        s.sized(h[0], Math.max(.01F, opens(t + 1.5F, 3) * (1 - k(life - 4, life, t))));
        s.box(f, .7, 0, 0, .65, .1, .02, HONEY);
        for (int i = 0; i < 9; i++) s.box(f.on(.15 + i * .14, -.12, 0).pitch(PI / 4), .052, .052, .018, SPARK);
        s.box(f, .1, .15, .05, RESIN);
        if (!c.glow() || t > 9) return;
        Vec3[] path = new Vec3[11];
        for (int i = 0; i < 11; i++) path[i] = Frame.along(h[0], flat).yaw(Mth.lerp(u * i / 10F, 1.15F, -1.05F) * side).at(1.3, 0, 0);
        c.ribbon(path, .16F, SPARK, 0, .75F * (1 - (back ? k(6, 9, t) : k(2.5F, 3.5F, t))));
    }

    // ------------------------------------------------------------------ through whatever's in the way

    /** Whoever an eye sees, and where there's a way through: a pass of its own, with no depth. Only their own side's ever sent these. */
    static void through(Canvas c) {
        List<Active> marks = SetPieceClient.running(Piece.MATTER_MARK), doors = SetPieceClient.running(Piece.MATTER_DOOR);
        if (marks.isEmpty() && doors.isEmpty()) return;
        for (Pass pass : new Pass[]{Pass.SOFT, Pass.GLOW}) {
            OldLandView.begin(c, pass);
            RenderSystem.disableDepthTest();
            java.util.Set<Integer> done = new java.util.HashSet<>();
            for (int i = marks.size() - 1; i >= 0; i--) if (done.add(marks.get(i).entity())) mark(c, marks.get(i));
            for (Active d : doors) door(c, d);
            OldLandView.end(c);
            RenderSystem.enableDepthTest();
        }
    }
    /** Four corners round them. */
    private static void mark(Canvas c, Active a) {
        Entity e = a.bound(c);
        if (e == null || !e.isAlive()) return;
        float t = a.age(c.partial), f = 1 - k(a.piece().ticks - 4, a.piece().ticks, t), h = e.getBbHeight() * .5F + .12F, w = Math.max(.4F, e.getBbWidth() * .5F + .15F);
        Vec3 mid = e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0), out = c.camera().subtract(mid).multiply(1, 0, 1);
        Vec3 side = (out.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : out.normalize()).cross(Frame.UP);
        float far = (float) Math.sqrt(mid.distanceToSqr(c.camera())), thick = Math.clamp(far * .003F, .025F, .12F);
        for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) {
            Vec3 corner = mid.add(side.scale(x * w)).add(0, y * h, 0), p = corner.subtract(side.scale(x * w * .45)), q = corner.subtract(0, y * h * .3, 0);
            float width = c.soft() ? thick * 2.2F : thick;
            float[] col = c.soft() ? DEEP : HONEY;
            c.line(corner, p, width, col, f * (c.soft() ? .5F : 1), f * .3F); c.line(corner, q, width, col, f * (c.soft() ? .5F : 1), f * .3F);
        }
    }
    private static void door(Canvas c, Active a) {
        float t = a.age(c.partial), f = .75F * Canvas.fade(t, a.piece().ticks, 4, 5);
        Vec3 n = a.target().subtract(a.origin()).multiply(1, 0, 1), side = (n.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : n.normalize()).cross(Frame.UP).scale(.42);
        double h = Math.max(1, a.scale()) - .08;
        Vec3 l = a.origin().subtract(side).add(0, .05, 0), r = a.origin().add(side).add(0, .05, 0);
        Vec3[] round = {l, l.add(0, h, 0), r.add(0, h, 0), r, l};
        for (int i = 0; i < 4; i++) { if (c.soft()) c.line(round[i], round[i + 1], .08F, DEEP, .5F * f, .5F * f); else c.line(round[i], round[i + 1], .035F, HONEY, f, f); }
        if (c.glow()) c.glow(r.lerp(l, .12).add(0, h * .48, 0), .16F, SPARK, f);
    }
}
