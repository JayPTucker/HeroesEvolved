package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.radiation.Core;
import com.jayptucker.heroesevolved.radiation.RadiationGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Induced Radioactivity, drawn by five rules. It's all rings, one after another, and every ring is on its way out. Three colours that
 * always mean the same: orange is what's in them, white is what's coming out, and sick green is what's in somebody else. It's too
 * bright in the middle, and every ring has a hard edge and a corona off it ({@code edge}); when it goes off, whoever's there has a black
 * shadow. Never a flame, a sunbeam or a spark for show: this goes straight through. And what's lit
 * on the body is how much there is ({@code render/RadiationGlowLayer}). The older pieces (the rod, the fence, a meltdown's hum, mobs' and
 * the story's) are {@link RadiationArt}'s.
 */
public final class CoreArt {
    static final float[] CORE = rgb(0xFF8B2A), HOT = rgb(0xFFF1D6), DEEP = rgb(0xC9480E), SICK = rgb(0x9FCE2C), SICK_DEEP = rgb(0x4F7A14), LEAD = rgb(0x6A7276), COOL = rgb(0xD9D2C6);
    private CoreArt() {}

    /** The newest of a held thing's pieces, by whose it is: only that one is drawn, sliding over from where the one before it pointed. */
    private record Last(Active now, Vec3 was, Vec3 wasTo) {}
    private static final Map<Integer, Last> LAST = new HashMap<>();
    private static Last newest(Active a, float t) {
        int key = a.entity() * 97 + a.piece().ordinal() * 7 + a.seed();
        Last last = LAST.get(key);
        if (last == null || last.now != a && (a.start() >= last.now.start() || a.start() < last.now.start() - 200)) {
            if (LAST.size() > 256) LAST.clear();
            boolean near = last != null && a.start() - last.now.start() < 14 && last.now.origin().distanceTo(a.origin()) < 12;
            LAST.put(key, last = new Last(a, near ? last.now.origin() : null, near ? last.now.target() : null));
        }
        // It stays the newest once it's gone, or an older one still fading would come back.
        return last.now == a ? last : null;
    }
    private static float light(Canvas c) { return Mth.lerp(c.daylight, .55F, .34F); }
    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float near(Canvas c, Vec3 at, float from, float to) { return smooth(from, to, (float) c.camera().distanceTo(at)); }

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), to = a.target(), way = to.subtract(at);
        float length = (float) way.length(), s = a.scale();
        way = length < 1e-3 ? UP : way.scale(1 / length);
        Entity body = a.bound(c);
        switch (a.piece()) {
            case RAD_CONE -> cone(c, a, body, at, way, length, s, t);
            case RAD_FRONT -> front(c, at, way, length, s, t, a.seed() == 1 ? 10 : 12, a.seed() == 1);
            case RAD_RAY -> ray(c, a, body, at, to, s, t);
            case RAD_JET -> jet(c, at, way, length, s, t);
            case RAD_RING -> ground(c, at, s, t);
            case RAD_BURST -> burst(c, at, s, t, a.start());
            case RAD_HOT -> hot(c, at, s, t, a.piece().ticks, a.start());
            case RAD_DOME -> dome(c, at, s, t, a.seed());
            case RAD_BELL -> bell(c, at, to, s, t);
            case RAD_GATHER -> gather(c, body == null ? at : body.getPosition(c.partial).add(0, 1.1, 0), s, t);
            case RAD_DRAW -> stream(c, at, body == null ? to : chest(c, body), s, t, a.seed());
            case RAD_PRINT -> print(c, at, to, s, t, body);
            case RAD_EARTHED -> earthed(c, body == null ? at : body.getPosition(c.partial), s, t);
            case RAD_PIECE -> lump(c, at.lerp(to, Mth.clamp(t / 2, 0, 1)), s, (a.seed() & 1) == 1 ? 1 - smooth(11, 15, t) : 1 - smooth(4, 7, t));
            case RAD_MARK -> mark(c, at, s, t, a.piece().ticks);
            case RAD_SICK -> { if (body != null) sick(c, body, s, t, a.piece().ticks); }
            case RAD_PASS -> pass(c, at, to, s, t);
            case RAD_SKIN -> { if (body != null) skin(c, body, t, Math.min(a.piece().ticks, s * 20)); }
            case RAD_CARRIER -> { if (body != null) carrier(c, body, t, Math.min(a.piece().ticks, s * 20)); }
            default -> {}
        }
    }

    // ---- Where it comes from
    private static boolean own(Entity e) { return e instanceof LivingEntity l && ConjureArt.self(l); }
    /** Between both palms as the viewer sees them. */
    private static Vec3 palms(Canvas c, LivingEntity e) {
        return own(e) ? ConjureArt.hand(c, e, true).add(ConjureArt.hand(c, e, false)).scale(.5) : RadiationGeometry.palms(e, c.partial);
    }
    private static Vec3 hand(Canvas c, LivingEntity e) { return own(e) ? ConjureArt.hand(c, e, true) : RadiationGeometry.hand(e, c.partial); }
    private static Vec3 chest(Canvas c, Entity e) {
        if (own(e)) return c.camera().add(e.getViewVector(c.partial).scale(.4)).add(0, -.6, 0);
        return e instanceof LivingEntity l && e instanceof Player ? RadiationGeometry.core(l, c.partial) : e.getPosition(c.partial).add(0, e.getBbHeight() * .6, 0);
    }

    // ---- Shared strokes
    /**
     * One ring of it: a hard bright edge on the inside, and off that, all the way round, what it's giving out: a corona of short straight rays, never two
     * the same length and never still. A bare hoop is a hoop.
     */
    private static void edge(Canvas c, Vec3 at, Vec3 axis, float r, float w, float a, float[] lip, float[] body) {
        if (a < .01F || r < .02F) return;
        if (c.soft()) {
            c.ring(at, axis, r, w * 1.7F, 0, TWO_PI, mix(body, DEEP, .55F), a * .3F);
            c.ring(at, axis, r, w * .55F, 0, TWO_PI, mix(lip, body, .35F), a * .85F);
        } else {
            c.ring(at, axis, r, w, 0, TWO_PI, body, a * light(c) * .9F);
            c.ring(at, axis, r, w * .35F, 0, TWO_PI, lip, a * light(c) * 1.3F);
        }
        flare(c, at, axis, r, Math.min(r * .55F, w * 5.5F), a, lip, body);
    }
    private static void flare(Canvas c, Vec3 at, Vec3 axis, float r, float length, float a, float[] lip, float[] body) {
        if (a < .04F || length < .015F) return;
        Vec3 n = axis.normalize();
        Vec3[] f = across(n);
        float near = c.glow() ? a * light(c) * .7F : a * .4F;
        float[] col = c.glow() ? mix(body, lip, .3F) : body;
        // The glare off it, even all round;
        int parts = Mth.clamp(Math.round(16 + r * 7), 18, 64);
        for (int i = 0; i < parts; i++) {
            float g0 = i * TWO_PI / parts, g1 = (i + 1) * TWO_PI / parts;
            Vec3 in0 = on(at, f, g0, r), in1 = on(at, f, g1, r), out0 = on(at, f, g0, r + length * .5F), out1 = on(at, f, g1, r + length * .5F);
            c.tri(in0, in1, out0, col, near * .7F, near * .7F, 0);
            c.tri(in1, out1, out0, col, near * .7F, 0, 0);
        }
        // and the rays, as thin as they are however big it gets.
        int count = Mth.clamp(Math.round(9 + r * 10), 12, UltArt.minimal() ? 24 : 72);
        float time = c.time() * .37F, step = TWO_PI / count, thin = Math.min(step * .3F, (.018F + length * .07F) / Math.max(r, .05F));
        for (int i = 0; i < count; i++) {
            float g = (i + .8F * hash(i, 5)) * step, own = .4F + .75F * hash(i, 9) * (.6F + .4F * Mth.sin(time + i * 2.4F));
            c.tri(on(at, f, g - thin, r), on(at, f, g + thin, r), on(at, f, g, r + length * own), col, near, near, 0);
        }
    }
    private static Vec3 on(Vec3 at, Vec3[] f, float g, float r) {
        double x = Mth.cos(g) * r, y = Mth.sin(g) * r;
        return new Vec3(at.x + f[0].x * x + f[1].x * y, at.y + f[0].y * x + f[1].y * y, at.z + f[0].z * x + f[1].z * y);
    }
    /** It's brighter than the day for a moment, and everybody standing in it has a shadow, away from it and as black as it is bright. */
    private static void shadows(Canvas c, Vec3 at, float reach, float a) {
        if (!c.soft() || a < .02F || c.level == null) return;
        int left = 12;
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(reach, 4, reach))) {
            if (!e.onGround() || e.isInvisible() || e.isSpectator() || left-- <= 0) continue;
            Vec3 feet = e.getPosition(c.partial), off = feet.subtract(at).multiply(1, 0, 1);
            double far = off.length();
            if (far < .7 || far > reach) continue;
            Vec3 way = off.scale(1 / far), side = new Vec3(-way.z, 0, way.x);
            double wide = e.getBbWidth() * .55, length = e.getBbHeight() * (1.2 + far * .45);
            Vec3 o = feet.add(0, .035, 0), end = o.add(way.scale(length)), l = o.add(side.scale(wide)), r = o.subtract(side.scale(wide)), el = end.add(side.scale(wide * 1.7)), er = end.subtract(side.scale(wide * 1.7));
            float k = a * (1 - .5F * (float) (far / reach));
            c.tri(l, r, el, SHADE, k, k, 0);
            c.tri(r, er, el, SHADE, k, 0, 0);
        }
    }
    private static final float[] SHADE = rgb(0x120A06);
    private static void edge(Canvas c, Vec3 at, Vec3 axis, float r, float w, float a) { edge(c, at, axis, r, w, a, HOT, CORE); }
    /** Rings going out along a line: {@code run} is how far along they've come, and there's always another behind it. */
    private static void rings(Canvas c, Vec3 at, Vec3 way, float length, float r0, float r1, float w, float phase, float gap, float a) {
        for (float d = phase % gap; d < length; d += gap) {
            float u = d / length, k = smooth(0, .12F, u) * (1 - smooth(.72F, 1, u));
            edge(c, at.add(way.scale(d)), way, Mth.lerp(u, r0, r1), w * (.6F + .8F * u), a * k);
        }
    }
    /** The inside of it, too bright to look at. */
    private static void middle(Canvas c, Vec3 at, float r, float a) {
        if (c.glow()) { c.glow(at, r * 2.2F, CORE, a * .55F * light(c)); c.glow(at, r, HOT, a * light(c) * 1.6F); }
        else c.disc(at, c.camera().subtract(at).normalize(), r * .8F, HOT, a * .7F, 0);
    }

    // ---- Radiant Heat, and everything else that comes out in front of them
    private static void cone(Canvas c, Active a, Entity body, Vec3 at, Vec3 way, float length, float s, float t) {
        int seed = a.seed();
        boolean held = seed == 1 || seed == 3 || seed == 5;
        float alpha;
        if (held) {
            Last last = newest(a, t);
            if (last == null) return;
            alpha = (last.was == null ? smooth(0, 3, t) : 1) * (1 - smooth(10.5F, 14, t));
            if (body instanceof LivingEntity l && seed == 1) { at = palms(c, l); way = l.getViewVector(c.partial); }
            if (body != null && seed == 5) { at = body.getPosition(c.partial).add(0, .7, 0); length = (float) Math.max(.5, at.y - a.target().y); way = new Vec3(0, -1, 0); }
            if (seed == 3 && last.was != null) at = last.was.lerp(at, Mth.clamp(t / 10, 0, 1));
        } else {
            if (body instanceof LivingEntity l && seed == 0) at = palms(c, l);
            alpha = 1 - smooth(7, 13, t);
        }
        // Not across their own eyes: seen down the middle of it, only the far part shows.
        float clear = own(body) ? .5F : 1;
        if (held) {
            rings(c, at, way, length, .12F, s, .05F + .025F * s, c.time() * .62F, 1.25F, alpha * .8F * clear);
            middle(c, at, .2F, alpha * clear);
            if (seed == 5) edge(c, at.add(way.scale(length - .06)), UP, s * (.75F + .25F * ((c.time() * .09F) % 1)), .1F, alpha * .8F);
        } else for (int i = 0; i < 4; i++) {
            float k = ease((t - i * 1.5F) / 8);
            if (k <= 0 || k >= .999F && t > 11) continue;
            edge(c, at.add(way.scale(length * k)), way, .12F + s * k, .06F + .04F * s * (1 - .5F * k), alpha * (1 - .2F * i) * clear * (1 - .55F * k * k));
        }
        if (!held) middle(c, at, .26F * (1 - t / 14), alpha * clear);
        // Straight through: the lines it goes out along.
        Vec3[] f = across(way);
        float run = held ? 1 : ease(t / 6), end = held ? length : length * run;
        for (int i = 0; i < 7; i++) {
            float g = i * TWO_PI / 7 + a.start() % 7, q = s * (.35F + .5F * hash(i, 4));
            Vec3 tip = at.add(way.scale(end)).add(f[0].scale(Mth.cos(g) * q * run)).add(f[1].scale(Mth.sin(g) * q * run));
            c.line(at.lerp(tip, .12), tip, .035F + .02F * s, c.glow() ? HOT : CORE, alpha * (c.glow() ? light(c) * .6F : .4F) * clear, 0);
        }
    }
    private static Vec3[] across(Vec3 n) {
        Vec3 u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0).cross(n) : UP.cross(n)).normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }
    /** A wall of it that comes off them and goes on: half rings, standing, one behind another. */
    private static void front(Canvas c, Vec3 at, Vec3 way, float length, float s, float t, float life, boolean pulse) {
        float run = Mth.clamp(t / life, 0, 1), a = 1 - smooth(life - 1, life + 6, t);
        Vec3 side = new Vec3(-way.z, 0, way.x).normalize();
        float[] lip = pulse ? HOT : CORE, body = pulse ? COOL : CORE;
        for (int j = 0; j < 4; j++) {
            float d = length * run - j * .75F, k = a * (1 - .24F * j), wide = s * (.7F + .5F * run) * (1 - .08F * j);
            if (d < .1F) continue;
            Vec3 mid = at.add(way.scale(d)).add(0, -.75, 0);
            int n = 17;
            Vec3[] p = new Vec3[n];
            float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                float g = (float) Math.PI * i / (n - 1), x = Mth.cos(g), y = Mth.sin(g);
                p[i] = mid.add(side.scale(x * wide * 1.25)).add(0, y * wide * 1.15, 0).subtract(way.scale(.55 * x * x));
                w[i] = (.09F + .05F * s) * (c.glow() ? .5F : 1); al[i] = k * (c.glow() ? light(c) : .7F) * (.45F + .55F * y);
            }
            c.ribbon(p, w, c.glow() ? HOT : j == 0 ? lip : body, al);
        }
        if (c.glow()) c.glow(at.add(way.scale(length * run)), s * 1.2F, pulse ? COOL : CORE, .3F * a * light(c));
        // The ground it went over.
        if (c.soft()) c.line(at.add(0, -1.02, 0), at.add(way.scale(length * run)).add(0, -1.02, 0), s * .8F, mix(DEEP, body, .4F), 0, .3F * a);
    }

    // ---- The Beam
    private static void ray(Canvas c, Active a, Entity body, Vec3 at, Vec3 to, float s, float t) {
        int seed = a.seed();
        float alpha;
        if (seed == 1 && body != null) {
            Last last = newest(a, t);
            if (last == null) return;
            alpha = 1 - smooth(6, 9, t);
            if (last.wasTo != null) to = last.wasTo.lerp(to, Mth.clamp(t / 3, 0, 1));
            boolean down = to.subtract(at).normalize().y < -.98 && Math.abs(at.y - body.getY() - .7) < 1.5;
            if (down) at = body.getPosition(c.partial).add(0, .7, 0);
            else if (body instanceof LivingEntity l) at = s < .15F ? hand(c, l) : palms(c, l);
        } else if (seed == 1) alpha = t < 1.6F ? 1 : .55F * (1 - smooth(1.6F, 7, t));
        else { alpha = 1 - smooth(3, 10, t); if (seed == 0 && body instanceof LivingEntity l) at = palms(c, l); }
        Vec3 way = to.subtract(at);
        float length = (float) way.length();
        if (length < .05F || alpha <= 0) return;
        way = way.scale(1 / length);
        boolean fine = s < .15F, mine = own(body);
        // A lance is thickest as it goes, and thins away; a held one trembles.
        float w = s * (seed == 1 ? 1 + .1F * Mth.sin(c.time() * 2.1F) : .35F + .65F * (1 - smooth(0, 9, t)));
        Vec3 from = mine && !fine ? at.add(way.scale(.35)) : at;
        if (c.soft()) { c.line(from, to, w * 1.15F, DEEP, .3F * alpha * (mine ? .4F : 1), .3F * alpha); c.line(from, to, w * .62F, CORE, alpha * .8F, alpha * .8F); c.line(from, to, w * .26F, HOT, alpha, alpha); }
        else { c.line(from, to, w * 1.1F, CORE, alpha * .5F * light(c), alpha * .8F * light(c)); c.line(from, to, w * .4F, HOT, alpha * 1.2F * light(c), alpha * 1.4F * light(c)); }
        if (!fine) {
            // Rings running down the outside of it, fast.
            float gap = 1.6F;
            for (float d = (c.time() * 1.9F) % gap; d < length; d += gap) {
                float k = smooth(0, 2.5F, d) * (mine ? smooth(1, 6, d) : 1);
                edge(c, at.add(way.scale(d)), way, w * (.9F + .25F * hash((int) (d * 3), 2)), .05F, alpha * .75F * k);
            }
        }
        // Where it's going in.
        if (c.glow()) { c.glow(to, w * (fine ? 1.6F : 2.2F), HOT, alpha * light(c) * 1.3F); c.glow(to, w * 4, CORE, alpha * light(c) * .5F); }
        if (!fine) for (int i = 0; i < 2; i++) { float k = (c.time() * .12F + i * .5F) % 1; edge(c, to.subtract(way.scale(.05)), way, w * (.6F + 2.2F * k), .06F, alpha * (1 - k)); }
    }

    // ---- Fission Leap
    /** Out through their feet: rings going the other way from them, and a white root. */
    private static void jet(Canvas c, Vec3 at, Vec3 way, float length, float s, float t) {
        // One of a string of them, off somebody on the way down: gone before they've landed.
        if (s < .75F) t *= 2.4F;
        if (t >= 16) return;
        float a = 1 - smooth(6, 15, t), run = ease(t / 7);
        // It's a column if they went up, and it lands on the ground they left.
        for (int i = 0; i < 6; i++) {
            float u = (i + .5F) / 6, k = smooth(u * 5, u * 5 + 2, t);
            edge(c, at.add(way.scale(length * u * run)), way, s * (.65F - .4F * u) * (.7F + .5F * run), .07F, a * k * (1 - .45F * u));
        }
        c.line(at, at.add(way.scale(length * run)), s * .32F * (1 - t / 16), c.glow() ? HOT : CORE, a * (c.glow() ? light(c) * 1.3F : .8F), 0);
        middle(c, at.add(way.scale(.15)), .45F * s * (1 - t / 16), a);
    }
    /** Along the ground, one after another. */
    private static void ground(Canvas c, Vec3 at, float r, float t) {
        for (int i = 0; i < 3; i++) {
            float k = ease((t - i * 2.2F) / 11), a = (1 - smooth(6 + i * 2, 17, t)) * (1 - .25F * i);
            if (k <= 0) continue;
            edge(c, at.add(0, .06 + .01 * i, 0), UP, r * k * (1 - .1F * i), .07F + .035F * r * (1 - .5F * k), a);
        }
        if (c.soft()) c.disc(at.add(0, .05, 0), UP, r * ease(t / 10), CORE, .22F * (1 - smooth(2, 14, t)), .06F * (1 - smooth(4, 16, t)));
    }
    /** It goes off. White, all at once, then the rings of it, tilted every way, and nothing left in the middle. */
    private static void burst(Canvas c, Vec3 at, float r, float t, long start) {
        float k = ease(t / 9), a = 1 - smooth(8, 26, t), flash = 1 - smooth(0, 6, t), eyes = near(c, at, .8F, 3) * .75F + .25F;
        shadows(c, at, 4 + r * 2.5F, .85F * smooth(0, 1, t) * (1 - smooth(4, 13, t)));
        if (c.glow()) {
            c.glow(at, r * (.8F + .5F * k), HOT, flash * 1.1F * eyes * Mth.lerp(c.daylight, .8F, .55F));
            c.glow(at, r * 1.7F, CORE, (1 - smooth(1, 16, t)) * .4F * eyes);
            c.shell(at, r * k, r * k, r * k, (float) Math.PI, CORE, a * .5F * eyes * light(c), .06F, (x, y) -> 1, 0);
        } else {
            c.shell(at, r * k, r * k, r * k, (float) Math.PI, mix(HOT, CORE, k), a * .75F * eyes, .1F, (x, y) -> 1, 0);
            if (t < 7) c.shell(at, r * k * .7F, r * k * .7F, r * k * .7F, (float) Math.PI, HOT, flash * .9F * eyes, .5F, (x, y) -> 1, 0);
        }
        for (int i = 0; i < 5; i++) {
            float q = ease((t - i * 1.1F) / 11), g = i * 1.26F + start % 9, tip = i == 0 ? 0 : .35F + .2F * hash(i, (int) (start % 31));
            if (q <= 0) continue;
            edge(c, at, new Vec3(Mth.sin(tip) * Mth.cos(g), Mth.cos(tip), Mth.sin(tip) * Mth.sin(g)), r * (1.02F + .14F * i) * q, .06F + .04F * r * (1 - .7F * q), a * (1 - .14F * i) * eyes);
        }
    }
    /** The ground it was let go on. It breathes: a slow ring goes out across it, and it's darker at the edge. */
    private static void hot(Canvas c, Vec3 at, float r, float t, float life, long start) {
        // One takes over from the next each second, so they cross over a few ticks, with some to spare for a late one.
        float a = smooth(0, 5, t) * (1 - smooth(23, life, t)), k = (c.time() % 60) / 60;
        Vec3 o = at.add(0, .05, 0);
        if (c.soft()) c.disc(o, UP, r, mix(CORE, DEEP, .3F), .34F * a, .16F * a);
        c.ring(o.add(0, .01, 0), UP, r, .07F, 0, TWO_PI, c.glow() ? CORE : DEEP, a * (c.glow() ? light(c) * .8F : .8F));
        for (int i = 0; i < 2; i++) { float q = (k + i * .5F) % 1; edge(c, o.add(0, .02, 0), UP, r * q, .06F, a * .6F * Mth.sin((float) Math.PI * q)); }
        if (c.glow()) c.glow(at.add(0, .1, 0), r * .9F, DEEP, .3F * a * light(c));
    }

    // ---- The Pulse: white, and nothing you could burn yourself on
    private static void dome(Canvas c, Vec3 at, float r, float t, int seed) {
        boolean in = seed == 1, dead = seed == 2;
        float k = in ? 1 - ease(t / 14) : ease(t / 14), a = in ? smooth(0, 3, t) * (1 - smooth(13, 18, t)) : 1 - smooth(9, 23, t);
        float[] skin = dead ? mix(COOL, LEAD, .45F) : COOL;
        float q = Math.max(.1F, r * k), eyes = Mth.lerp(near(c, at, q * .6F, q * 1.1F), .35F, 1);
        c.shell(at, q, q, q, (float) Math.PI, c.glow() ? HOT : skin, a * (c.glow() ? light(c) * .7F : .5F) * eyes, .02F, (x, y) -> .55F + .45F * Mth.sin(y * 40), 0);
        for (int i = 0; i < 3; i++) {
            float w = q * (1 - .1F * i);
            edge(c, at.add(0, -.92, 0), UP, w, .08F + .015F * r, a * (1 - .28F * i), HOT, skin);
        }
        // Every one of them leaves a hoop standing where it went through.
        for (int i = 1; i <= 3; i++) {
            float h = r * i / 4F, o = 1 - smooth(0, 7, Math.abs(q - h) * 1.6F);
            if (o > 0) edge(c, at.add(0, -.9 + .9 * i, 0), UP, h, .06F, o * a * .6F, HOT, skin);
        }
        if (!in && c.glow()) c.glow(at, 1.8F, HOT, (1 - smooth(0, 7, t)) * light(c) * 1.4F);
    }
    /** It comes down round them, and stands there. */
    private static void bell(Canvas c, Vec3 at, Vec3 to, float r, float t) {
        float down = smooth(0, RadiationGeometry.BELL_FALLS, t), stay = RadiationGeometry.BELL_FALLS + RadiationGeometry.BELL_TICKS, a = smooth(0, 2, t) * (1 - smooth(stay - 4, stay + 5, t));
        Vec3 o = at.lerp(to, down * down);
        float high = 2.6F, pulse = .8F + .2F * Mth.sin(c.time() * .5F);
        // Its shoulder and its skirt.
        c.shell(o.add(0, high * .45, 0), r * .72F, high * .55F, r * .72F, (float) Math.PI / 2, c.glow() ? HOT : COOL, a * (c.glow() ? light(c) * .7F : .6F), .08F, (x, y) -> 1, 0);
        for (int i = 0; i < 5; i++) {
            float u = i / 4F, w = r * (.72F + .28F * u * u);
            edge(c, o.add(0, high * .45 * (1 - u) + .06, 0), UP, w, i == 4 ? .1F : .05F, a * (i == 4 ? 1 : .55F * pulse), HOT, i == 4 ? CORE : COOL);
        }
        if (t > RadiationGeometry.BELL_FALLS) {
            float q = ((t - RadiationGeometry.BELL_FALLS) % 14) / 14;
            edge(c, to.add(0, .05, 0), UP, r * (1 - q), .05F, a * .5F * Mth.sin((float) Math.PI * q), HOT, COOL);
        }
    }

    // ---- In, and across
    /** Drawn in: rings closing on them, tilted every way. The only thing of theirs that ever comes back. */
    private static void gather(Canvas c, Vec3 at, float r, float t) {
        for (int i = 0; i < 2; i++) {
            float k = 1 - ease((t - i * 3) / 11), a = smooth(0, 3, t - i * 3) * smooth(0, .3F, k), g = i * 2.4F + 1;
            if (t < i * 3 || a <= 0) continue;
            edge(c, at, new Vec3(Mth.cos(g) * .5, .8, Mth.sin(g) * .5), .25F + r * k, .05F, a * .6F, CORE, CORE);
        }
        if (c.glow()) c.glow(at, .7F, CORE, .5F * smooth(0, 8, t) * (1 - smooth(10, 14, t)) * light(c));
    }
    /** Out of one and into another, in beads: orange if it's a blast, green if it's their trouble. */
    private static void stream(Canvas c, Vec3 at, Vec3 to, float s, float t, int seed) {
        float a = 1 - smooth(14, 20, t), run = smooth(0, 9, t), tail = smooth(9, 19, t);
        float[] col = seed == 0 ? SICK : seed == 1 ? CORE : COOL;
        Vec3 way = to.subtract(at);
        if (way.lengthSqr() < .01) return;
        Vec3 side = across(way.normalize())[0], up = across(way.normalize())[1];
        int n = 15;
        for (int strand = 0; strand < 2; strand++) {
            Vec3[] p = new Vec3[n];
            for (int i = 0; i < n; i++) {
                float u = Mth.lerp(i / (float) (n - 1), tail, run), bow = Mth.sin((float) Math.PI * u) * .35F * s, g = u * 7 + strand * (float) Math.PI + t * .3F;
                p[i] = at.add(way.scale(u)).add(side.scale(Mth.cos(g) * bow)).add(up.scale(Mth.sin(g) * bow));
            }
            c.ribbon(p, .08F * s, c.glow() ? mix(col, HOT, .35F) : col, a * (c.glow() ? light(c) : .85F) * .5F, a * (c.glow() ? light(c) : .85F));
        }
        for (int i = 0; i < 4; i++) { float u = tail + (run - tail) * (i + .5F) / 4; edge(c, at.add(way.scale(u)), way, .16F * s * (1 + .3F * i), .04F, a * .8F, mix(col, HOT, .5F), col); }
        if (t > 8 && !(c.camera().distanceTo(to) < 1.2)) edge(c, to, way, .5F * s * ease((t - 8) / 9), .06F, 1 - smooth(10, 19, t), mix(col, HOT, .5F), col);
    }
    /** A hand, left on somebody: a palm, four fingers and a thumb, white and then orange and then gone, and two rings off it. */
    private static void print(Canvas c, Vec3 at, Vec3 to, float s, float t, Entity body) {
        Vec3 n = to.subtract(at);
        if (body != null) {
            // On the skin of them, on the side it came from, and it goes with them.
            Vec3 mid = body.getPosition(c.partial).add(0, Mth.clamp(at.y - body.getY(), .2, body.getBbHeight()), 0), off = at.subtract(mid).multiply(1, 0, 1);
            if (off.lengthSqr() < .01) off = c.camera().subtract(mid).multiply(1, 0, 1);
            off = off.normalize(); at = mid.add(off.scale(body.getBbWidth() * .5 + .06)); n = off;
        }
        n = n.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 side = across(n)[0].scale(s), up = side.cross(n).scale(-1);
        if (up.y < 0) up = up.scale(-1);
        float a = 1 - smooth(12, 23, t), cool = smooth(2, 12, t);
        float[] col = mix(HOT, CORE, cool);
        float b = c.glow() ? light(c) * 1.2F * (1 - .5F * cool) : .95F;
        Vec3 o = at;
        c.line(o.subtract(up.scale(.1)), o.add(up.scale(.07)), .1F * s, col, a * b, a * b);
        for (int i = 0; i < 4; i++) { Vec3 k = side.scale(-.08 + .054 * i); c.line(o.add(k).add(up.scale(.08)), o.add(k.scale(1.25)).add(up.scale(.24 - .02 * Math.abs(i - 1.4))), .024F * s, col, a * b, a * b); }
        c.line(o.add(side.scale(.08)).subtract(up.scale(.04)), o.add(side.scale(.2)).add(up.scale(.07)), .026F * s, col, a * b, a * b);
        for (int i = 0; i < 2; i++) { float k = ease((t - i * 2) / 9); if (k > 0) edge(c, at.add(n.scale(.05 + .25 * k)), n, s * (.2F + .65F * k), .045F, (1 - smooth(3, 11, t)) * (1 - .4F * i)); }
        if (c.glow()) c.glow(at, .5F * s, HOT, (1 - smooth(0, 5, t)) * light(c) * 1.2F);
    }
    /** Let down into the ground, quietly: rings that sink. */
    private static void earthed(Canvas c, Vec3 at, float r, float t) {
        for (int i = 0; i < 3; i++) {
            float k = Mth.clamp((t - i * 4) / 12, 0, 1), a = Mth.sin((float) Math.PI * k) * .7F;
            if (a > 0) edge(c, at.add(0, .5 * (1 - k) + .05, 0), UP, r * (.35F + .65F * k), .06F, a, CORE, DEEP);
        }
    }

    // ---- Critical Mass
    /** A piece of it: a hard bright bead, with rings coming off it all the time. */
    private static void lump(Canvas c, Vec3 at, float s, float a) {
        float eyes = near(c, at, .5F, 1.3F) * .7F + .3F, time = c.time();
        if (c.soft()) { c.shell(at, s, s, s, (float) Math.PI, HOT, a, 1, (x, y) -> 1, 0, 8, 14); c.shell(at, s * 1.35F, s * 1.35F, s * 1.35F, (float) Math.PI, CORE, a * .55F, .15F, (x, y) -> 1, 0, 8, 14); }
        else { c.glow(at, s * 3.6F, CORE, a * light(c) * eyes); c.glow(at, s * 1.6F, HOT, a * light(c) * 1.6F * eyes); }
        for (int i = 0; i < 2; i++) { float k = (time * .1F + i * .5F) % 1, g = time * .2F + i * 2; edge(c, at, new Vec3(Mth.cos(g) * .5, .85, Mth.sin(g) * .5), s * (1.2F + 2.4F * k), .02F + .1F * s, a * (1 - k) * eyes); }
    }
    /** Where one's waiting, and how far it'll go: the ring blinks faster than you'd like. */
    private static void mark(Canvas c, Vec3 at, float r, float t, float life) {
        float a = smooth(0, 2, t) * (1 - smooth(life - 3, life, t)), on = .55F + .45F * Mth.sin(c.time() * .9F);
        c.ring(at, UP, r, .06F, 0, TWO_PI, c.glow() ? CORE : DEEP, a * (c.glow() ? light(c) : .85F) * on);
        if (c.soft()) c.disc(at, UP, r, CORE, .05F * a, .2F * a * on);
    }

    // ---- What's in them
    /** A dose: green rings, as many as there are left, going down through them. They come out at the feet. */
    private static void sick(Canvas c, Entity e, float depth, float t, float life) {
        Vec3 at = e.getPosition(c.partial);
        float high = e.getBbHeight(), wide = e.getBbWidth() * .62F + .1F, a = smooth(0, 4, t) * (1 - smooth(20, life, t));
        if (own(e)) a *= .3F;
        int n = Mth.clamp(Mth.ceil(depth), 1, 5);
        for (int i = 0; i < n; i++) {
            float u = (c.time() * .022F + i / (float) n) % 1, k = Mth.sin((float) Math.PI * u);
            edge(c, at.add(0, high * (1 - u) + .04, 0), UP, wide * (1 + .25F * u), .045F, a * (.35F + .65F * k), mix(SICK, HOT, .35F), SICK);
        }
        if (c.glow()) c.glow(at.add(0, high * .55, 0), wide * 1.5F, SICK, a * (.1F + .05F * n) * light(c));
    }
    /** It's gone on to the next of them. A thread, and a bead along it, smaller than it was. */
    private static void pass(Canvas c, Vec3 at, Vec3 to, float depth, float t) {
        float k = smooth(0, 9, t), a = 1 - smooth(9, 14, t);
        Vec3 mid = at.lerp(to, .5).add(0, .55, 0), p = at.lerp(mid, k).lerp(mid.lerp(to, k), k);
        Vec3[] line = new Vec3[9];
        for (int i = 0; i < 9; i++) { float u = k * i / 8F; line[i] = at.lerp(mid, u).lerp(mid.lerp(to, u), u); }
        c.ribbon(line, .06F, c.glow() ? SICK : SICK_DEEP, 0, a * (c.glow() ? light(c) : .8F));
        float s = .07F + .02F * depth;
        if (c.soft()) c.shell(p, s, s, s, (float) Math.PI, mix(SICK, HOT, .4F), a, 1, (x, y) -> 1, 0, 6, 10); else c.glow(p, s * 4, SICK, a * light(c));
        if (t > 8) edge(c, to, UP, .7F * ease((t - 8) / 6), .05F, a, mix(SICK, HOT, .35F), SICK);
    }
    /** Lead Skin: three grey bands that turn slowly, close on them, and go when it does. */
    private static void skin(Canvas c, Entity e, float t, float life) {
        float a = fade(t, life, 5, 8), shut = ease(t / 7), w = e.getBbWidth(), h = e.getBbHeight();
        if (own(e)) return;
        Vec3 at = e.getPosition(c.partial);
        // Lead shingles, three rows of six, that shut on whoever it is and stay a hand's width off them.
        for (int row = 0; row < 3; row++) for (int i = 0; i < 6; i++) {
            float turn = (i + row * .5F) * (float) Math.PI / 3 + (1 - shut) * 1.4F * (row == 1 ? -1 : 1), r = w * .74F + 1.1F * (1 - shut);
            Vec3 o = at.add(Mth.sin(turn) * r, h * (.2 + .24 * row), Mth.cos(turn) * r);
            if (c.glow()) c.glow(o, .16F, CORE, a * .05F);
            else c.box(o, w * .29F, h * .085F, .025F, -turn, -.14F, 0, LEAD, a);
        }
    }
    /** Pointed at: wherever they go, everybody round them gets it. A green ring at their feet, and more going out from it. */
    private static void carrier(Canvas c, Entity e, float t, float life) {
        float a = fade(t, life, 4, 8);
        Vec3 at = e.getPosition(c.partial).add(0, .06, 0);
        c.ring(at, UP, 2, .05F, 0, TWO_PI, c.glow() ? SICK : SICK_DEEP, a * (c.glow() ? light(c) : .85F));
        for (int i = 0; i < 2; i++) { float k = (c.time() * .03F + i * .5F) % 1; edge(c, at, UP, .4F + 1.6F * k, .05F, a * Mth.sin((float) Math.PI * k) * .8F, mix(SICK, HOT, .3F), SICK); }
        // A pointer over them, so the whole fight can see who.
        Vec3 top = e.getPosition(c.partial).add(0, e.getBbHeight() + .45 + .06 * Mth.sin(c.time() * .2F), 0);
        edge(c, top, UP, .24F, .045F, a, mix(SICK, HOT, .3F), SICK);
    }

    // ---- What's in the wielder
    /** Held steady: four lead jaws shut round their chest, and nothing about it moves. */
    private static void clamp(Canvas c, Player p, float light) {
        float yaw = -p.yBodyRotO * Mth.DEG_TO_RAD, w = p.getBbWidth();
        Vec3 at = p.getPosition(c.partial).add(0, p.getBbHeight() * .62, 0);
        for (int i = 0; i < 4; i++) {
            float turn = yaw + (i + .5F) * (float) Math.PI / 2;
            Vec3 o = at.add(Mth.sin(turn) * w * .86, 0, Mth.cos(turn) * w * .86);
            if (c.glow()) c.glow(o, .2F, CORE, .25F * light);
            else { c.box(o, w * .3F, .2F, .045F, -turn, 0, 0, LEAD, 1); c.box(o.add(Mth.sin(turn) * .05, 0, Mth.cos(turn) * .05), w * .3F, .025F, .02F, -turn, 0, 0, CORE, 1); }
        }
    }
    /** Rings coming off somebody who's got a lot of it: slow over forty, faster over ninety, and once it's going they reach. */
    static void drawLive(Canvas c) {
        if (c.solid()) return;
        for (ClientReserves.Held held : ClientReserves.of("radiation")) {
            if (!(c.level.getEntity(held.entity) instanceof Player p) || !p.isAlive() || p.isSpectator() || p.isInvisible() || p.position().distanceToSqr(c.camera()) > 64 * 64) continue;
            boolean own = own(p), going = held.flag(Core.GOING), red = held.surging();
            float hot = held.shown, much = smooth(Core.HOT - 5, Core.MOST, hot);
            if (going) much = 1;
            if (held.flag(Core.STEADY) && !own) clamp(c, p, light(c));
            if (much <= 0) continue;
            Vec3 heart = chest(c, p), feet = p.getPosition(c.partial).add(0, .05, 0);
            float beat = c.time() * (going ? .06F : .014F + .022F * much), eyes = own ? 0 : 1;
            for (int i = 0; i < 2; i++) {
                // Held steady, it stops where it is.
                float k = ((held.flag(Core.STEADY) ? .4F : beat) + i * .5F) % 1, a = (1 - k) * smooth(0, .12F, k) * much * eyes;
                edge(c, heart, p.getViewVector(c.partial).multiply(1, 0, 1).add(0, .001, 0).normalize(), .1F + (.35F + .3F * much) * k, .03F, a * .8F);
            }
            // At the feet, where they can see it too.
            if (hot >= Core.LINE || going || red) for (int i = 0; i < 2; i++) {
                float k = (beat * .8F + i * .5F) % 1;
                edge(c, feet, UP, .5F + (going ? 2.6F : .9F) * k, .05F, (1 - k) * smooth(0, .15F, k) * .8F, red ? HOT : CORE, red ? CORE : DEEP);
            }
            if (c.glow() && eyes > 0) c.glow(heart, .3F + .55F * much, CORE, much * .5F * light(c));
            if (held.flag(Core.FALLING)) c.ring(feet, UP, 1.5F, .05F, 0, TWO_PI * (.5F + .5F * Mth.sin(c.time() * .4F)), c.glow() ? HOT : DEEP, .7F * (c.glow() ? light(c) : 1));
        }
    }
}
