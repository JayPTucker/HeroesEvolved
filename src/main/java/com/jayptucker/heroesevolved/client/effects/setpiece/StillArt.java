package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientStills;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.cryo.CryoGeometry;
import com.jayptucker.heroesevolved.cryo.Still;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * Ice with a moment in it ({@code cryo/Stills}). Six rules. Ice always has something in it. Three colours: rime is cold on its way,
 * deep ice holds something, and coral is the motion still in there, the only warm thing in the picture. The line of rime on the ground
 * is the way it will go. Ice has flat faces and hard corners: it grows from one point and breaks all at once. What is stopped is
 * stopped, and what is let go starts at the speed it had.
 */
final class StillArt {
    static final float[] RIME = rgb(0xE9F6FB), ICE = rgb(0x6FBFE0), DEEP = rgb(0x2B7FA8), CORAL = rgb(0xFF7259), HOT = rgb(0xFFC2A8);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private StillArt() {}

    static boolean live() { return ClientStills.any(); }
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    static void drawLive(Canvas c) {
        for (ClientStills.Ice s : ClientStills.all()) {
            float p = c.partial();
            Vec3 at = s.at(p);
            if (at.distanceToSqr(c.camera()) > 9216) continue;
            if (s.end == 0) stands(c, s, at, s.way(p), s.age(p));
            else if (s.end == 1) broke(c, s, at, s.way(p), s.gone(p));
            else melted(c, s, at, s.way(p), s.gone(p));
        }
    }

    // ---- Standing

    private static void stands(Canvas c, ClientStills.Ice s, Vec3 at, Vec3 way, float t) {
        // One corner first, then all of it, and it is hard by the fourth tick.
        float k = smooth(0, 4, t), going = Mth.clamp((s.left - c.partial()) / 30, 0, 1);
        float yaw = (float) Mth.atan2(way.z, way.x);
        if (s.kind == Still.Kind.FALL) { angel(c, s, at, k); return; }
        Vec3 mid = at.add(0, s.height * .5, 0);
        float a = s.clear() ? .16F : .3F;
        block(c, mid, s.width * .5F + .04F, s.height * .5F + .03F, yaw, k, a * (.45F + .55F * going), s.id, s.kind == Still.Kind.FOE || s.kind == Still.Kind.BLOW || s.kind == Still.Kind.SPEED);
        if (!s.clear()) moment(c, s, mid, way, k * going, t);
        // About to be nothing: it runs off the corners.
        if (going < 1 && c.solid()) drips(c, at, s.width * .5F, s.height, t, 1 - going, s.id);
        if (!s.clear() && s.kind != Still.Kind.SPEED || s.kind == Still.Kind.SPEED) line(c, new Vec3(at.x, s.floor, at.z), way, s.width * .5F + .15F, reach(s), smooth(2, 9, t) * going);
    }
    private static float reach(ClientStills.Ice s) {
        return switch (s.act) { case SWING -> (float) CryoGeometry.SWING; case RUN -> Mth.clamp(s.pace * 5, 2.5F, 6); case SHOOT, FLY -> Mth.clamp(2 + s.pace * 2, 2.5F, 6); default -> .9F; };
    }

    /** Flat faces, hard white corners cut off square, seams where it grew, and crystals at its foot. {@code k} grown. */
    static void block(Canvas c, Vec3 mid, float r, float h, float yaw, float k, float alpha, int seed, boolean foot) {
        if (k <= .02F || alpha <= .01F) return;
        float g = .4F + .6F * k, R = r * g, H = h * g, cut = Math.min(R, H) * .3F;
        Vec3 q = foot ? mid.add(0, H - h, 0) : mid;
        Vec3 x = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)), z = new Vec3(-x.z, 0, x.x);
        // Eight sides, the corners cut: two rings of them and a lid.
        Vec3[] low = new Vec3[8], high = new Vec3[8], lid = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            int sx = i == 0 || i == 1 || i == 6 || i == 7 ? 1 : -1, sz = i >= 0 && i <= 3 ? 1 : -1;
            boolean onX = i == 0 || i == 3 || i == 4 || i == 7;
            float px = sx * (onX ? R : R - cut), pz = sz * (onX ? R - cut : R), wob = .06F * R * (hash(seed, i) - .5F);
            Vec3 o = x.scale(px + wob).add(z.scale(pz - wob));
            float lift = H * .1F * (hash(seed, i + 8) - .5F);
            low[i] = q.add(o).add(0, -H, 0); high[i] = q.add(o).add(0, H - cut * .7F + lift, 0); lid[i] = q.add(o.scale(.72)).add(0, H + lift * .4, 0);
        }
        if (c.soft()) {
            for (int i = 0; i < 8; i++) {
                int j = (i + 1) % 8;
                // Each face catches the light by itself.
                float lit = .55F + .45F * hash(seed, i + 20);
                float[] side = mix(DEEP, ICE, lit), top = mix(ICE, RIME, .35F + .4F * lit);
                c.tri(low[i], low[j], high[j], side, alpha * 1.25F, alpha * 1.25F, alpha * .8F);
                c.tri(low[i], high[j], high[i], side, alpha * 1.25F, alpha * .8F, alpha * .8F);
                c.tri(high[i], high[j], lid[j], top, alpha * 1.1F, alpha * 1.1F, alpha * 1.3F);
                c.tri(high[i], lid[j], lid[i], top, alpha * 1.1F, alpha * 1.3F, alpha * 1.3F);
                c.tri(lid[i], lid[j], q.add(0, H, 0), top, alpha * 1.3F, alpha * 1.3F, alpha);
            }
            float w = .012F + .012F * Math.min(1.5F, R), e = Math.min(1, alpha * 2.8F) * k;
            for (int i = 0; i < 8; i++) {
                int j = (i + 1) % 8;
                c.line(low[i], high[i], w, RIME, e * .55F, e);
                c.line(high[i], high[j], w * 1.2F, RIME, e, e);
                c.line(lid[i], lid[j], w * .8F, RIME, e * .8F, e * .8F);
                c.line(high[i], lid[i], w * .7F, RIME, e * .8F, e * .7F);
            }
            // Seams: it shut in pieces.
            for (int i = 0; i < 3; i++) {
                int f = (int) (hash(seed, i + 40) * 8), n = (f + 1) % 8;
                float u = .2F + .5F * hash(seed, i + 44);
                Vec3 a = low[f].lerp(high[f], u), b = low[n].lerp(high[n], u + .25F * hash(seed, i + 48)), m = a.lerp(b, .5).add(0, H * .18 * (hash(seed, i + 52) - .3), 0);
                c.line(a, m, w * .5F, RIME, e * .6F, e * .35F); c.line(m, b, w * .5F, RIME, e * .35F, e * .5F);
            }
        }
        if (foot && c.solid()) for (int i = 0; i < (minimal() ? 4 : 9); i++) {
            float an = i * Mth.TWO_PI / 9 + hash(seed, i + 60), up = (.16F + .3F * hash(seed, i + 64)) * Math.min(1.3F, H + .2F) * k;
            Vec3 out = new Vec3(Mth.cos(an), 0, Mth.sin(an)), b = new Vec3(q.x, q.y - H, q.z).add(out.scale(R * (.98 + .1 * hash(seed, i + 70))));
            c.shard(b, b.add(out.scale(.16)).add(0, up, 0), .06F + .05F * hash(seed, i + 74), 4, i, mix(ICE, RIME, .5F), 1);
        }
    }

    /** What is still in there: as long as it was fast, with a sharp front end. A swing is the arc of it; a fuse is one hot spot. */
    private static void moment(Canvas c, ClientStills.Ice s, Vec3 mid, Vec3 way, float a, float t) {
        if (a <= .02F || c.solid()) return;
        // Nothing moves in there. It only strains, very slightly, once in a while.
        float tight = 1 + .03F * Mth.sin(c.time() * .5F) * Math.max(0, Mth.sin(c.time() * .07F + s.id));
        switch (s.act) {
            case SWING -> swing(c, mid, way, Math.min(.75F, s.width * .62F) * tight, .13F, a);
            case FUSE -> {
                if (c.soft()) c.disc(mid, c.camera().subtract(mid), .16F * tight, CORAL, .95F * a, .5F * a);
                if (c.soft()) c.disc(mid, c.camera().subtract(mid), .08F * tight, HOT, a, .8F * a);
                if (c.glow()) c.glow(mid, .55F, CORAL, .4F * a);
            }
            default -> streak(c, s.act == Still.Act.SHOOT ? mid.add(0, s.height * .28, 0) : mid, way, Mth.clamp(.5F + s.pace * 1.1F, .7F, Math.max(1.1F, s.width * 1.5F)) * tight, s.kind == Still.Kind.SPEED ? .16F : .1F, a);
        }
    }
    static void streak(Canvas c, Vec3 p, Vec3 way, float length, float w, float a) {
        if (a <= .02F || c.solid()) return;
        if (c.soft()) {
            Vec3[] q = {p.add(way.scale(-.5 * length)), p.add(way.scale(-.15 * length)), p.add(way.scale(.25 * length)), p.add(way.scale(.42 * length)), p.add(way.scale(.5 * length))};
            c.ribbon(q, new float[] {.01F, w * .7F, w, w * 1.15F, .01F}, CORAL, new float[] {0, .85F * a, a, a, .9F * a});
            c.ribbon(q, new float[] {.005F, w * .2F, w * .35F, w * .45F, .005F}, HOT, new float[] {0, .5F * a, .9F * a, a, a});
        }
        if (c.glow()) c.glow(p.add(way.scale(.3 * length)), .3F + length * .18F, CORAL, .16F * a);
    }
    /** A claw's or a blade's arc: a crescent across the way it was going. */
    static void swing(Canvas c, Vec3 p, Vec3 way, float r, float w, float a) {
        if (a <= .02F || c.solid()) return;
        Vec3 side = new Vec3(-way.z, 0, way.x), tilt = UP.scale(.55).add(side.scale(.83)).normalize();
        Vec3[] q = new Vec3[9]; float[] width = new float[9], al = new float[9];
        for (int i = 0; i < 9; i++) {
            float g = (i / 8F - .5F) * 2.3F, k = i / 8F;
            q[i] = p.add(way.scale((Mth.cos(g) - .55F) * r)).add(tilt.scale(-Mth.sin(g) * r));
            width[i] = w * Mth.sin(Math.min(1, k * 1.15F) * Mth.PI * .85F + .05F); al[i] = a * (.25F + .75F * k);
        }
        if (c.soft()) { c.ribbon(q, width, CORAL, al); for (int i = 0; i < 9; i++) width[i] *= .35F; c.ribbon(q, width, HOT, al); }
        if (c.glow()) c.glow(q[6], .35F + r * .3F, CORAL, .18F * a);
    }

    /** The way it will go: dashes of rime on the ground with a barb at the end, laid from the ice outward. */
    static void line(Canvas c, Vec3 foot, Vec3 way, float from, float length, float a) {
        if (!c.soft() || a <= .02F) return;
        Vec3 d = way.multiply(1, 0, 1);
        if (d.lengthSqr() < .04) return;
        d = d.normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x), b = foot.add(0, .035, 0);
        int n = Math.max(1, Math.round(length / .62F));
        for (int i = 0; i < n; i++) {
            float k = Mth.clamp(a * (n + 1) - i, 0, 1);
            if (k <= 0) break;
            double u = from + i * .62;
            c.line(b.add(d.scale(u)), b.add(d.scale(u + .38)), .09F, DEEP, .5F * k, .5F * k);
            c.line(b.add(0, .004, 0).add(d.scale(u + .02)), b.add(0, .004, 0).add(d.scale(u + .36)), .055F, RIME, .95F * k, .95F * k);
        }
        float k = smooth(.7F, 1, a);
        Vec3 e = b.add(0, .005, 0).add(d.scale(from + length + .1));
        for (int i = -1; i <= 1; i += 2) { Vec3 q = e.subtract(d.scale(.34)).add(side.scale(.28 * i)); c.line(e, q, .1F, DEEP, .5F * k, .5F * k); c.line(e, q, .06F, RIME, k, k); }
    }

    private static void drips(Canvas c, Vec3 at, float r, float h, float t, float k, int seed) {
        for (int i = 0; i < 6; i++) {
            float u = (t * .07F + hash(seed, i)) % 1, an = i * Mth.TWO_PI / 6 + .4F;
            c.box(at.add(Mth.cos(an) * r, h * (1 - u) * .8, Mth.sin(an) * r), .02F, .045F * k, .02F, 0, 0, 0, ICE, 1);
        }
    }

    // ---- Going

    /** All at once: slabs that tumble, chips, one flat ring; and the motion on its way out of the middle of it. */
    private static void broke(Canvas c, ClientStills.Ice s, Vec3 at, Vec3 way, float t) {
        Vec3 mid = at.add(0, s.height * .5, 0);
        float r = s.width * .5F, h = s.height * .5F;
        if (s.kind != Still.Kind.BLOW || s.age - s.gone > 2) shatter(c, mid, at.y, r, h, t, s.id, 1);
        if (s.clear() || t > 12) return;
        float a = 1 - smooth(6, 12, t);
        if (s.act == Still.Act.SWING) {
            // The swing goes on, wider, the way it was pointed; {@link CryoGeometry#swung} is where the server has it.
            float k = Math.min(1, t / CryoGeometry.SWINGING), out = (s.age - s.gone <= 2 ? 8 : (float) CryoGeometry.SWING) * k;
            swing(c, mid.add(way.scale(out)), way, .8F + .35F * k, .22F, 1 - smooth(CryoGeometry.SWINGING - 1, CryoGeometry.SWINGING + 4, t));
        } else if (s.act == Still.Act.RUN || s.act == Still.Act.FLY || s.act == Still.Act.SHOOT) {
            for (int i = -1; i <= 1; i++) {
                Vec3 side = new Vec3(-way.z, 0, way.x).scale(i * r * .8);
                streak(c, mid.add(side).add(0, i * .1 * h, 0).add(way.scale(s.pace * t * (i == 0 ? .9 : .7) - .4)), way, 1.1F + s.pace, i == 0 ? .1F : .05F, a * (i == 0 ? 1 : .7F));
            }
        }
    }
    static void shatter(Canvas c, Vec3 mid, double floor, float r, float h, float t, int seed, float big) {
        if (t < 0 || t > ClientStills.GOING) return;
        int n = Math.round((7 + 10 * Math.min(1.6F, r + h * .3F)) * big * (minimal() ? .5F : 1));
        if (c.solid()) for (int i = 0; i < n; i++) {
            float g = hash(seed, i) * Mth.TWO_PI, v = (.06F + .1F * hash(seed, i + 40)) * (.8F + r * .4F), size = (.05F + .11F * hash(seed, i + 80)) * (.7F + .5F * r) * (1 - smooth(13, 24, t));
            if (size <= .008F) continue;
            float drag = (1 - (float) Math.pow(.9, t)) / .1F;
            double y = Math.max(floor + .03, mid.y + (hash(seed, i + 20) - .5F) * 1.8F * h + (.05F + .1F * hash(seed, i + 60)) * t - .013F * t * t);
            boolean lies = y <= floor + .031;
            float roll = lies ? 0 : t * .22F + i;
            c.box(new Vec3(mid.x + Mth.cos(g) * (r * .5 + v * drag), y, mid.z + Mth.sin(g) * (r * .5 + v * drag)), size, size * .3F, size * .8F, t * (lies ? 0 : .2F) + i, roll, lies ? 0 : i, i % 3 == 0 ? RIME : mix(ICE, RIME, .45F), 1);
        }
        if (c.soft()) {
            float k = 1 - smooth(0, 8, t);
            c.ring(new Vec3(mid.x, floor + .05, mid.z), UP, r * .7F + t * .16F, .05F, 0, Mth.TWO_PI, RIME, .65F * k);
            c.disc(mid, c.camera().subtract(mid), (r + h) * .5F * (.7F + .08F * t), RIME, .4F * (1 - smooth(0, 4, t)), 0);
        }
        CryoArt.chips(c, mid, UP, 1 + r, t, 1 - smooth(8, 16, t), seed);
    }
    /** It sinks into itself and is gone, and nothing happens. */
    private static void melted(Canvas c, ClientStills.Ice s, Vec3 at, Vec3 way, float t) {
        float k = 1 - smooth(0, ClientStills.MELTING, t);
        block(c, at.add(0, s.height * .5 * k, 0), s.width * .5F * (1 + .15F * (1 - k)), Math.max(.04F, s.height * .5F * k), (float) Mth.atan2(way.z, way.x), 1, .22F * k, s.id, false);
        if (c.soft()) c.disc(new Vec3(at.x, s.floor + .03, at.z), UP, s.width * (.5F + .5F * (1 - k)), ICE, .4F * k, .12F * k);
        if (c.solid()) drips(c, at, s.width * .4F, s.height * k, s.age(c.partial()), k, s.id);
    }
    /** A shape left lying in the snow: arms, legs, and the fall in the middle of it. */
    private static void angel(Canvas c, ClientStills.Ice s, Vec3 at, float k) {
        Vec3 p = at.add(0, .04, 0);
        if (c.soft()) {
            c.disc(p, UP, .24F, DEEP, .55F * k, .35F * k);
            for (int i = 0; i < 2; i++) for (int g = 0; g < 4; g++) {
                float an = (i == 0 ? 1 : -1) * (.75F + g * .28F), leg = (i == 0 ? 1 : -1) * (2.75F + g * .08F);
                Vec3 arm = new Vec3(Mth.sin(an), 0, Mth.cos(an));
                c.line(p.add(arm.scale(.18)), p.add(arm.scale(.75)), .2F, DEEP, .4F * k, .2F * k);
                if (g < 2) { Vec3 l = new Vec3(Mth.sin(leg), 0, Mth.cos(leg)); c.line(p.add(l.scale(.18)), p.add(l.scale(.85)), .2F, DEEP, .4F * k, .25F * k); }
            }
            c.disc(p.add(0, .03, 0), UP, .14F, CORAL, .9F * k, .3F * k);
        }
        if (c.glow()) c.glow(p.add(0, .1, 0), .4F, CORAL, .22F * k);
    }

    // ---- Moves

    /** Off two fingers: splinters of cold on a straight line, and a thin edge of it. A fan is the same thing five times. */
    static void breath(Canvas c, Active a, float t) {
        Vec3 from = a.bound(c) instanceof Player p ? hand(c, p) : a.origin(), to = a.target();
        boolean fan = a.scale() > 1.5F;
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-4) return;
        for (int f = fan ? -2 : 0; f <= (fan ? 2 : 0); f++) one(c, from, from.add(d.yRot(f * .22F)), t, a.scale() > .9F ? .26F : .15F, a.seed() + f * 13);
    }
    private static void one(Canvas c, Vec3 from, Vec3 to, float t, float w, int seed) {
        Vec3 d = to.subtract(from);
        double length = d.length();
        d = d.normalize();
        Vec3 u = (Math.abs(d.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(d).normalize(), v = d.cross(u);
        if (c.solid()) for (int i = 0; i < (minimal() ? 6 : 15); i++) {
            float k = (t - 3 * hash(seed, i)) / 6;
            if (k <= 0 || k >= 1) continue;
            float g = hash(seed, i + 20) * Mth.TWO_PI, r = w * (.25F + 1.2F * k) * hash(seed, i + 40);
            Vec3 q = from.add(d.scale(length * k)).add(u.scale(Mth.cos(g) * r)).add(v.scale(Mth.sin(g) * r));
            c.shard(q, q.add(d.scale(.26 + .22 * hash(seed, i + 60))), .03F, 4, i, RIME, 1);
        }
        if (c.soft()) {
            float tail = Mth.clamp((t - 4) / 7, 0, 1), head = Mth.clamp(t / 6, 0, 1), k = 1 - smooth(7, 12, t);
            Vec3 p0 = from.add(d.scale(length * tail)), p2 = from.add(d.scale(length * head));
            c.ribbon(new Vec3[] {p0, p0.lerp(p2, .5), p2}, new float[] {.02F, w * .5F, w * .2F}, RIME, new float[] {0, .5F * k, .8F * k});
        }
    }
    private static Vec3 hand(Canvas c, Player p) { return CryoGeometry.hand(p, c.partial()); }

    /** One crack, running: it is there all at once behind its own front, and gone from the start. */
    static void knock(Canvas c, Active a, float t) {
        float run = Mth.clamp(t / 3, 0, 1), k = 1 - smooth(4, a.piece().ticks, t);
        if (a.origin().distanceToSqr(a.target()) < .01) {
            // In the one place: a star of them.
            if (c.soft()) for (int i = 0; i < 6; i++) {
                float g = i * Mth.TWO_PI / 6 + hash(a.seed(), i);
                Vec3 e = a.origin().add(new Vec3(Mth.cos(g), .5 * (hash(a.seed(), i + 9) - .5), Mth.sin(g)).scale(a.scale() * run));
                c.bolt(a.origin(), e, a.seed() + i, .12F, .03F, RIME, k);
            }
            shatter(c, a.origin(), a.origin().y - .8, .4F, .3F, t, a.seed(), .8F);
            return;
        }
        Vec3 e = a.origin().lerp(a.target(), run);
        if (c.soft()) { c.bolt(a.origin(), e, a.seed(), .1F, .05F * a.scale() + .02F, RIME, k); c.bolt(a.origin(), e, a.seed(), .1F, .12F * a.scale() + .03F, DEEP, .35F * k); }
        if (c.solid() && t < 8) for (int i = 0; i < 5; i++) { Vec3 q = a.origin().lerp(e, hash(a.seed(), i)).add(0, .05 * t - .012 * t * t, 0); c.box(q, .035F, .012F, .03F, t * .3F + i, t * .2F, i, RIME, 1); }
    }
    /** Ice growing where it's told: crystals coming up along the line, the last one last. */
    static void grow(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin());
        int n = Math.clamp((int) (d.length() * 3), 6, 30);
        for (int i = 0; i < n; i++) {
            float u = (i + .5F) / n, k = smooth(u * 6, u * 6 + 2.5F, t) * (1 - smooth(9, 14, t));
            if (k <= .02F) continue;
            Vec3 out = new Vec3(hash(a.seed(), i) - .5, .6, hash(a.seed(), i + 30) - .5).normalize(), p = a.origin().add(d.scale(u)).add((hash(a.seed(), i + 60) - .5) * .5, 0, (hash(a.seed(), i + 90) - .5) * .5);
            if (c.solid()) c.shard(p, p.add(out.scale(.45 * k * a.scale())), .07F * k, 4, i, mix(ICE, RIME, .6F), 1);
        }
        if (c.soft()) c.line(a.origin(), a.origin().add(d.scale(Mth.clamp(t / 6, 0, 1))), .1F, RIME, .1F, .7F * (1 - smooth(6, 14, t)));
    }
    /** Dead calm: the air goes hard round them. Six flat panes, still, a long way out; and everything near them with an edge of rime. */
    static void calm(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) == null ? a.origin() : a.bound(c).getPosition(c.partial());
        float r = a.scale() > .1F ? a.scale() : (float) CryoGeometry.CALM, k = a.seed() == 1 ? 1 - smooth(0, 10, t) : smooth(0, 4, t) * (1 - smooth(14, 20, t)), out = a.seed() == 1 ? 1 + .12F * t : Math.min(1, .5F + t * .12F);
        if (!c.soft() || k <= .02F) return;
        for (int i = 0; i < 6; i++) {
            float g0 = i * Mth.TWO_PI / 6 + .3F, g1 = g0 + Mth.TWO_PI / 6;
            Vec3 p0 = at.add(Mth.cos(g0) * r * out, .03, Mth.sin(g0) * r * out), p1 = at.add(Mth.cos(g1) * r * out, .03, Mth.sin(g1) * r * out), q0 = p0.add(0, 3.2, 0), q1 = p1.add(0, 3.2, 0);
            c.tri(p0, p1, q1, ICE, .16F * k, .16F * k, 0); c.tri(p0, q1, q0, ICE, .16F * k, 0, 0);
            c.line(p0, p1, .07F, RIME, .9F * k, .9F * k); c.line(p0, q0, .035F, RIME, .8F * k, 0);
        }
    }
    /** Snow coming down round a place: small flat squares, straight down, and the ground going white in squares from the middle. */
    static void snow(Canvas c, Active a, float t) { fall(c, a.target(), a.scale(), t, 1 - smooth(14, a.piece().ticks, t), a.seed()); }
    static void fall(Canvas c, Vec3 at, float r, float t, float k, int seed) {
        if (k <= .02F) return;
        if (c.solid()) {
            int n = Math.round((minimal() ? 8 : 22) * Math.min(7, r));
            for (int i = 0; i < n; i++) {
                float g = hash(seed, i) * Mth.TWO_PI, q = r * Mth.sqrt(hash(seed, i + 200)), u = (t * .05F * (.7F + .6F * hash(seed, i + 600)) + hash(seed, i + 400)) % 1;
                float s = .035F * Math.min(1, (1 - u) * 8) * Math.min(1, k * 2);
                c.box(at.add(Mth.cos(g) * q, 4.2 * (1 - u), Mth.sin(g) * q), s, s, s * .35F, i, 0, 0, RIME, 1);
            }
        }
        if (c.soft()) white(c, at, r * smooth(0, 10, t), .6F * k);
    }
    /** The ground gone white, a square to a block. */
    static void white(Canvas c, Vec3 at, float r, float alpha) {
        if (r < .4F || alpha <= .02F) return;
        for (int x = Mth.floor(at.x - r); x <= at.x + r; x++) for (int z = Mth.floor(at.z - r); z <= at.z + r; z++) {
            double dx = x + .5 - at.x, dz = z + .5 - at.z;
            if (dx * dx + dz * dz > r * r) continue;
            double y = top(c, x, at.y, z);
            if (Double.isNaN(y)) continue;
            float al = alpha * (.75F + .25F * hash(x * 7 + 3, z * 13));
            Vec3 p0 = new Vec3(x, y, z), p1 = new Vec3(x + 1, y, z), p2 = new Vec3(x + 1, y, z + 1), p3 = new Vec3(x, y, z + 1);
            c.tri(p0, p1, p2, RIME, al, al, al); c.tri(p0, p2, p3, RIME, al, al, al);
        }
    }
    private static double top(Canvas c, int x, double y, int z) {
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int i = 1; i >= -2; i--) {
            pos.set(x, Mth.floor(y + .1) + i, z);
            var shape = c.level.getBlockState(pos).getCollisionShape(c.level, pos);
            if (!shape.isEmpty()) return i == 1 ? Double.NaN : pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) + .025;
        }
        return Double.NaN;
    }
    /** A front of it, rolling: a bank of flakes and crystals at the head, and the ground white behind. */
    static void front(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin());
        double length = d.length();
        if (length < .1) return;
        d = d.normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        float go = Mth.clamp(t / (float) CryoGeometry.TURNS, 0, 1), k = 1 - smooth(20, 26, t), w = (float) CryoGeometry.LANDING;
        Vec3 head = a.origin().add(d.scale(length * go));
        if (c.solid()) for (int i = 0; i < (minimal() ? 18 : 60); i++) {
            float x = (hash(a.seed(), i) - .5F) * 2, up = (t * .13F + hash(a.seed(), i + 70)) % 1;
            Vec3 p = head.add(side.scale(x * w)).subtract(d.scale(1.3 * hash(a.seed(), i + 140) + x * x)).add(0, 1.9 * Mth.sin(up * Mth.PI) * (.4 + .6 * hash(a.seed(), i + 210)), 0);
            if (i % 5 == 0) c.shard(p, p.add(d.scale(.3)).add(0, .25, 0), .07F * k, 4, i, mix(ICE, RIME, .6F), 1);
            else c.box(p, .06F * k, .06F * k, .02F, i + t * .1F, i, 0, RIME, 1);
        }
        if (c.soft()) for (double u = 0; u < length * go; u += 2) white(c, a.origin().add(d.scale(u)), w * .8F, .3F * k);
    }
}
