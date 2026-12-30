package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.ClientNotes;
import com.jayptucker.heroesevolved.client.ClientNotes.Shown;
import com.jayptucker.heroesevolved.client.ClientNotes.Wall;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.sonic.Note;
import com.jayptucker.heroesevolved.sonic.SonicGeometry;
import com.jayptucker.heroesevolved.sonic.Walls;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Sonic Resonance's notes, their rings, where they cross, and its walls. Six rules make it one power's: three colours (rose is a voice while
 * it's being sung, low blue is a note that's been left, and bell, pale and warm, is where they cross); a note's a plucked string standing in
 * the air; its rings run over the ground and stand up a little as they go; where two meet a bright line runs, a quarter of a second ahead of
 * itself; what hits is worked out from the very rings that are drawn ({@link SonicGeometry#rings}); and a voice is hoops with a gap between
 * each, and never a beam, a cloud or written music. The voice's own moves are {@link SonicArt}'s.
 */
final class NoteArt {
    static final float[] ROSE = rgb(0xEC94A6), ROSE_DEEP = rgb(0xB4506A), BLUE = rgb(0x6FB1DE), BLUE_DEEP = rgb(0x355A70), BELL = rgb(0xF7ECC9), SLATE = rgb(0x39434F), SLATE_EDGE = rgb(0x8B97A6), SAND = rgb(0xCDBB93);
    /** Every sound there is, for somebody who's listening. */
    private static final float[][] HEARD = {rgb(0xEC94A6), rgb(0xF2C27A), rgb(0x9FDDB8), rgb(0x6FB1DE), rgb(0xB49AE0)};
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final String POWER = ModAbilities.SONIC_RESONANCE_ID.getPath();
    /** A crossing's line, in ticks from now: what's been, and what's going to be. */
    private static final float[] LINE = {-9, -7, -5, -3, -1.5F, 0, 1, 2, 3.5F, SonicGeometry.AHEAD};
    private static final int NOW = 5, CROSSINGS = 48;

    private NoteArt() {}

    static boolean live() { return ClientNotes.any() || !ClientNotes.ores().isEmpty() || ClientReserves.any(POWER); }
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    static float out(float k) { k = clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float clock(Canvas c) { return c.tick() % 2400 + c.tickPartial(); }
    private static Vec3[] frame(Vec3 n) { return com.jayptucker.heroesevolved.invisibility.ForceGeometry.frame(n.lengthSqr() < 1e-6 ? UP : n.normalize()); }
    static void halo(Canvas c, Vec3 p, float r, float[] col, float a) { if (a > .02F && c.glow()) c.glow(p, r, col, a * lerp(c.daylight, .5F, .28F)); }

    /** Four corners and how much of the colour's at each. */
    private static void quad(Canvas c, double ax, double ay, double az, float a, double bx, double by, double bz, float b, double dx, double dy, double dz, float d, double ex, double ey, double ez, float e, float[] col) {
        c.v(ax, ay, az, col, a); c.v(bx, by, bz, col, b); c.v(dx, dy, dz, col, d);
        c.v(ax, ay, az, col, a); c.v(dx, dy, dz, col, d); c.v(ex, ey, ez, col, e);
    }
    /**
     * A hoop, and it's always as wide as it should be: a band across its way and another along it, so that side-on it's a barrel and not a
     * hair. {@code from} to {@code to}: how much of the way round.
     */
    static void hoop(Canvas c, Vec3 p, Vec3 way, float r, float w, float[] col, float a, float from, float to) {
        if (a < .02F || r < .03F || c.solid()) return;
        Vec3[] b = frame(way);
        Vec3 n = way.normalize();
        int m = Math.clamp((int) (r * 22), 18, 60);
        float k = a * (c.glow() ? lerp(c.daylight, .5F, .3F) : .92F), hx = (float) n.x * w, hy = (float) n.y * w, hz = (float) n.z * w;
        double px = 0, py = 0, pz = 0, qx = 0, qy = 0, qz = 0, ox = 0, oy = 0, oz = 0;
        for (int i = 0; i <= m; i++) {
            float g = lerp(i / (float) m, from, to), cg = cos(g), sg = sin(g);
            double ux = b[0].x * cg + b[1].x * sg, uy = b[0].y * cg + b[1].y * sg, uz = b[0].z * cg + b[1].z * sg;
            double x = p.x + ux * r, y = p.y + uy * r, z = p.z + uz * r, ix = p.x + ux * (r - w), iy = p.y + uy * (r - w), iz = p.z + uz * (r - w), jx = p.x + ux * (r + w * .5), jy = p.y + uy * (r + w * .5), jz = p.z + uz * (r + w * .5);
            if (i > 0) {
                quad(c, qx, qy, qz, 0, ix, iy, iz, 0, x, y, z, k, px, py, pz, k, col);
                quad(c, px, py, pz, k, x, y, z, k, jx, jy, jz, 0, ox, oy, oz, 0, col);
                quad(c, px - hx, py - hy, pz - hz, 0, x - hx, y - hy, z - hz, 0, x, y, z, k, px, py, pz, k, col);
                quad(c, px, py, pz, k, x, y, z, k, x + hx, y + hy, z + hz, 0, px + hx, py + hy, pz + hz, 0, col);
            }
            px = x; py = y; pz = z; qx = ix; qy = iy; qz = iz; ox = jx; oy = jy; oz = jz;
        }
    }
    static void hoop(Canvas c, Vec3 p, Vec3 way, float r, float w, float[] col, float a) { hoop(c, p, way, r, w, col, a, 0, TWO_PI); }

    /** The air cracking: bright splinters, all at once, out of one place, and gone again as fast. {@code across}: only that far out of the plane square to it, or null for every way. */
    static void crack(Canvas c, Vec3 p, Vec3 across, float r, float t, float life, int n, int seed) {
        if (t < 0 || t >= life) return;
        halo(c, p, r * 1.5F, BELL, t < 4 ? 1 - t / 4 : 0);
        if (!c.solid()) return;
        // Nearer than an arm's length and it'd be all they could see.
        r *= clamp((float) c.camera().distanceTo(p) / 4.4F, .35F, 1);
        Vec3[] b = frame(across == null ? UP : across);
        Vec3 way = across == null ? UP : across.normalize();
        if (minimal()) n = (n + 1) / 2;
        float k = out(t / 1.6F), gone = 1 - smooth(life * .3F, life, t);
        for (int i = 0; i < n; i++) {
            float g = (i + .7F * hash(seed, i)) / n * TWO_PI, h = hash(seed, i + 40), up = (hash(seed, i + 80) - .4F) * (across == null ? 1.7F : .5F);
            Vec3 d = b[0].scale(cos(g)).add(b[1].scale(sin(g))).add(way.scale(up)).normalize();
            Vec3 root = p.add(d.scale(r * (.12 + .3 * k * (1 - gone))));
            c.shard(root, root.add(d.scale(r * (.4 + .65 * h) * k * gone)), .06F * r * gone * (.6F + .7F * h), 4, g, i % 3 == 0 ? ROSE : BELL, 1);
        }
    }

    // ------------------------------------------------------------------ A note
    /** A plucked string standing in the air, {@code e} of the way from one pluck to the next: how wide it's swinging says how lately it was. */
    static void string(Canvas c, Vec3 mid, float high, float swing, float e, float clock, float[] col, float a, int seed) {
        if (a < .03F) return;
        float amp = swing * (1 - .62F * clamp(e, 0, 1)) * a, b = sin(clock * 1.9F + seed) * amp, turn = seed * 1.3F, sx = cos(turn), sz = sin(turn);
        int m = 10;
        if (c.solid()) {
            // A string of little blocks, and the two pins that hold it.
            for (int i = 0; i < m; i++) {
                float u = (i + .5F) / m, s = b * sin(u * PI);
                c.box(mid.add(sx * s, (u - .5F) * high, sz * s), .035F, high / m * .55F, .035F, 0, 0, 0, i % 3 == 1 ? mix(col, BELL, .5F) : col, 1);
            }
            for (int s = -1; s <= 1; s += 2) c.box(mid.add(0, s * high * .5, 0), .07F, .05F, .07F, turn, 0, 0, BLUE_DEEP, 1);
            return;
        }
        Vec3[] line = new Vec3[m + 1];
        float[] w = new float[m + 1], al = new float[m + 1];
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i <= m; i++) {
                float u = i / (float) m, x = s * amp * sin(u * PI);
                line[i] = mid.add(sx * x, (u - .5F) * high, sz * x); w[i] = .032F; al[i] = a * .75F * sin(u * PI) * (c.glow() ? .5F : 1);
            }
            c.ribbon(line, w, col, al);
        }
        for (int i = 1; i <= 3; i++) {
            float u = i / 4F;
            hoop(c, mid.add(0, (u - .5F) * high, 0), UP, (amp + .1F) * sin(u * PI) * 1.35F, .03F, col, a * .85F);
        }
        halo(c, mid, .3F + high * .35F, col, a * (.35F + .5F * (1 - clamp(e * 2, 0, 1))));
    }

    /** One ring, running over the ground and standing up a little as it goes; it stops where the ground does. */
    private static void ring(Canvas c, Shown s, Vec3 base, float r, float[] col, float a, float tall) {
        if (a < .02F || r < .1F || c.solid()) return;
        int n = r > 5 ? ClientNotes.WAYS * 2 : ClientNotes.WAYS;
        float g = c.glow() ? lerp(c.daylight, .42F, .25F) : 1, wake = Math.min(.8F, r * .5F), k = a * g;
        double ly = Double.NaN;
        float lc = 1, ls = 0;
        for (int i = 0; i <= n; i++) {
            float turn = i * TWO_PI / n, cg = cos(turn), sg = sin(turn);
            double y = n == ClientNotes.WAYS ? s.ground(i, r) : i % 2 == 0 ? s.ground(i / 2, r) : between(s.ground(i / 2, r), s.ground(i / 2 + 1, r));
            if (i > 0 && !Double.isNaN(y) && !Double.isNaN(ly) && Math.abs(y - ly) < 1.3) {
                double x0 = base.x + lc * r, z0 = base.z + ls * r, x1 = base.x + cg * r, z1 = base.z + sg * r, y0 = ly + .05, y1 = y + .05;
                // What it's just run over, the lip of it, and the front, standing.
                quad(c, base.x + lc * (r - wake), y0, base.z + ls * (r - wake), 0, base.x + cg * (r - wake), y1, base.z + sg * (r - wake), 0, x1, y1, z1, k * .5F, x0, y0, z0, k * .5F, col);
                quad(c, base.x + lc * (r - .09), y0 + .01, base.z + ls * (r - .09), 0, base.x + cg * (r - .09), y1 + .01, base.z + sg * (r - .09), 0, x1, y1 + .01, z1, k, x0, y0 + .01, z0, k, col);
                quad(c, x0, y0, z0, k, x1, y1, z1, k, base.x + cg * (r + .07), y1, base.z + sg * (r + .07), 0, base.x + lc * (r + .07), y0, base.z + ls * (r + .07), 0, col);
                quad(c, x0, y0, z0, k * .85F, x1, y1, z1, k * .85F, base.x + cg * (r - tall * .3), y1 + tall, base.z + sg * (r - tall * .3), 0, base.x + lc * (r - tall * .3), y0 + tall, base.z + ls * (r - tall * .3), 0, col);
            }
            ly = y; lc = cg; ls = sg;
        }
    }
    private static double between(double a, double b) { return Double.isNaN(a) ? b : Double.isNaN(b) ? a : (a + b) / 2; }
    /** How far the {@code k}th ring of a note has got, or less than nothing. */
    private static float radius(Shown s, int k, float phase) {
        float on = phase - k * s.period, run = on * (float) SonicGeometry.SPEED;
        if (on < 0 || k * s.period >= s.stops || run > s.reach * (s.way == SonicGeometry.BACK ? 2 : 1)) return -1;
        return s.way == SonicGeometry.IN ? s.reach - run : s.way == SonicGeometry.BACK && run > s.reach ? 2 * s.reach - run : run;
    }
    private static float[] colour(Shown s) {
        return switch (s.kind) { case SELF, GHOST -> ROSE; case THEIRS -> SLATE_EDGE; case ECHO -> s.on >= 0 ? ROSE : BLUE; default -> BLUE; };
    }
    /** It's strongest where it starts, and it's nearly nothing by the time it stops. */
    private static float strength(Shown s, float r) {
        float far = r / s.reach, a = s.way == SonicGeometry.IN ? smooth(0, .25F, 1 - far) * smooth(0, .12F, far) : (1 - far * far * far) * smooth(0, .6F, r);
        return a * switch (s.kind) { case SELF -> .8F; case ECHO -> .4F + .4F * Math.min(1, s.loud); case GHOST -> .35F; case HUM -> .5F; case THEIRS -> .45F; default -> .85F; } * (s.hard ? 1.2F : 1);
    }
    private record Out(Shown s, int k, float r) {}

    private static void notes(Canvas c, float clock) {
        Map<Integer, List<Out>> by = new LinkedHashMap<>();
        double[] radii = new double[SonicGeometry.MOST];
        int[] which = new int[SonicGeometry.MOST];
        for (Shown s : ClientNotes.all()) {
            Vec3 at = s.at(c.partial), base = s.base(c.partial);
            if (at.distanceToSqr(c.cx, c.cy, c.cz) > 80 * 80) continue;
            float phase = s.phase(c.partial), going = s.gone() ? 1 - clamp(s.gone(c.partial) / 5, 0, 1) : 1;
            note(c, s, at, base, phase, clock);
            if (c.solid() || going <= 0) continue;
            s.feel(c.partial);
            int n = SonicGeometry.rings(phase, s.stops, s.period, s.reach, s.way, radii, which);
            for (int i = 0; i < n; i++) {
                float r = (float) radii[i];
                boolean met = false;
                // One that comes back goes through the next one out: it crosses itself all the way round.
                for (int j = 0; j < n; j++) met |= j != i && Math.abs(radii[j] - radii[i]) < .7;
                float[] col = met ? BELL : s.hard ? mix(colour(s), BELL, .35F) : colour(s);
                float a = strength(s, r) * going * (met ? 1.25F : 1), tall = (s.hard ? .95F : s.kind == Note.Kind.HUM ? .22F : .42F) * (met ? 1.7F : 1) * (.6F + .4F * a);
                ring(c, s, base, r, col, Math.min(1, a), tall);
                if (c.soft() && r > .5F && r < 9 && s.kind != Note.Kind.GHOST) Refraction.band(c, base.add(0, .2, 0), UP, Math.max(.05F, r - .45F), r, .3F, .5F, .25F, .2F, a * .5F);
                if (s.kind != Note.Kind.THEIRS && s.kind != Note.Kind.GHOST) by.computeIfAbsent(s.owner, q -> new ArrayList<>()).add(new Out(s, which[i], r));
            }
        }
        by.values().forEach(rings -> crossings(c, rings, clock));
    }
    /** The note itself. */
    private static void note(Canvas c, Shown s, Vec3 at, Vec3 base, float phase, float clock) {
        if (!s.kind.counts && s.kind != Note.Kind.SHOWN && s.kind != Note.Kind.GHOST) return;
        if (s.gone() && s.broken) { crack(c, at, null, .8F, s.gone(c.partial), 10, 9, s.id); return; }
        if (phase < -30) return;
        float left = s.stops - phase, a = smooth(-2, 1.5F, phase) * (s.gone() ? 1 - clamp(s.gone(c.partial) / 8, 0, 1) : smooth(-3, 6, left));
        if (a < .03F) return;
        // With a sigh: it sags as it goes.
        if (s.gone()) at = at.add(0, -.3 * out(s.gone(c.partial) / 8), 0);
        float e = phase < 0 ? 1 : phase % s.period / s.period, loud = Math.min(1.5F, s.loud) * (s.period <= SonicGeometry.LOUD_PERIOD ? 1.4F : 1);
        float[] col = s.hard ? mix(BLUE, BELL, .5F) : s.kind == Note.Kind.GHOST ? ROSE : BLUE;
        switch (s.kind) {
            case STUCK -> {
                // Round and round whoever it's on.
                Entity on = s.on();
                float w = on == null ? .5F : on.getBbWidth() * .75F + .1F, h = on == null ? 1.6F : on.getBbHeight();
                for (int i = 0; i < 3; i++) hoop(c, at.add(0, (i - 1) * h * .26, 0), new Vec3(.16 * sin(clock * .16F + i * 2), 1, .16 * cos(clock * .16F + i * 2)), w * (1 + .1F * (1 - e)), .05F, i == 1 ? BELL : col, a * .9F);
                halo(c, at, h * .6F, col, a * .4F * (1 - e));
            }
            case CARRIED -> string(c, at, .55F, .1F * loud, e, clock, col, a, s.id);
            case HUM, GHOST -> {
                string(c, at, 1.1F, .06F, e, clock * .35F, mix(col, BLUE_DEEP, .35F), a * (s.kind == Note.Kind.GHOST ? .45F : .9F), s.id);
                for (int i = 0; i < 2; i++) { float k = frac(clock * .02F + i * .5F); hoop(c, at.add(0, -.5 + k, 0), UP, .3F + .5F * k, .05F, col, a * .4F * sin(k * PI)); }
            }
            // Three of them, a hand apart.
            case CHORD -> { for (int i = 0; i < 3; i++) { float g = i * TWO_PI / 3 + clock * .01F; string(c, at.add(cos(g) * .28, (i - 1) * .1, sin(g) * .28), 1, .11F * loud, e, clock * (1 + .13F * i), i == 1 ? BELL : col, a, s.id + i); } }
            case BELL -> {
                string(c, at, 1, .13F * loud, e, clock, col, a, s.id);
                // The mouth of it, and the ring coming down.
                for (int i = 0; i < 3; i++) hoop(c, at.add(0, -.55 - i * .17, 0), UP, .24F + .14F * i + .03F * (1 - e), .05F, i == 2 ? BELL : col, a * .85F);
                float down = clamp((phase % s.period - (s.period - 7)) / 7, 0, 1);
                if (phase > 0 && down > 0 && left > s.period - 7) for (int i = 0; i < 2; i++) { float k = clamp(down - i * .16F, 0, 1); if (k > 0) hoop(c, at.lerp(base, k).add(0, .1, 0), UP, .6F + .2F * k, .08F, col, a * .8F * k); }
            }
            case SHOWN -> string(c, at, 1.7F, .24F * loud, e, clock, col, a, s.id);
            default -> string(c, at, 1.25F, .17F * loud, e, clock, col, a, s.id);
        }
    }

    /** Where each ring of one note's going through each ring of another: a line along the ground, a bit ahead of itself, and the air splitting on it. */
    private static void crossings(Canvas c, List<Out> rings, float clock) {
        if (rings.size() < 2) return;
        int drawn = 0;
        double[] at = new double[4];
        Vec3[][] line = new Vec3[2][LINE.length];
        for (int a = 0; a < rings.size() && drawn < CROSSINGS; a++) for (int b = a + 1; b < rings.size() && drawn < CROSSINGS; b++) {
            Out p = rings.get(a), q = rings.get(b);
            if (p.s == q.s) continue;
            Vec3 bp = p.s.base(c.partial), bq = q.s.base(c.partial);
            if (Math.abs(bp.y - bq.y) > 4 || !SonicGeometry.meet(bp.x, bp.z, p.r, bq.x, bq.z, q.r, at)) continue;
            drawn++;
            float fp = p.s.phase(c.partial), fq = q.s.phase(c.partial);
            for (int i = 0; i < LINE.length; i++) {
                line[0][i] = line[1][i] = null;
                float rp = radius(p.s, p.k, fp + LINE[i] * p.s.rate), rq = radius(q.s, q.k, fq + LINE[i] * q.s.rate);
                if (rp < 0 || rq < 0 || !SonicGeometry.meet(bp.x, bp.z, rp, bq.x, bq.z, rq, at)) continue;
                for (int s = 0; s < 2; s++) {
                    double x = at[s * 2], z = at[s * 2 + 1], y = height(p.s, bp, x, z), y2 = height(q.s, bq, x, z);
                    if (!Double.isNaN(y) && !Double.isNaN(y2)) line[s][i] = new Vec3(x, Math.max(y, y2) + .08, z);
                }
            }
            float al = Math.min(1, .35F + strength(p.s, p.r) + strength(q.s, q.r)) * (p.s.hard || q.s.hard ? 1.2F : 1);
            for (int s = 0; s < 2; s++) crossing(c, line[s], Math.min(1, al), p.s.id * 31 + p.k * 7 + q.s.id * 13 + q.k + s, clock);
        }
    }
    private static double height(Shown s, Vec3 base, double x, double z) {
        double dx = x - base.x, dz = z - base.z;
        return s.ground((int) Math.round(Math.atan2(dz, dx) / (Math.PI * 2) * ClientNotes.WAYS), Math.sqrt(dx * dx + dz * dz));
    }
    private static void crossing(Canvas c, Vec3[] line, float a, int seed, float clock) {
        if (line[NOW] == null) return;
        Vec3 at = line[NOW];
        if (c.solid()) {
            // It splits: splinters standing on it that weren't there a moment ago.
            int beat = (int) clock / 2;
            for (int i = 0; i < (minimal() ? 2 : 4); i++) {
                float g = hash(seed + beat, i) * TWO_PI, h = hash(seed + beat, i + 9);
                Vec3 root = at.add(cos(g) * .12 * i, -.05, sin(g) * .12 * i);
                c.shard(root, root.add(cos(g) * .22, .32 + .6 * h * a, sin(g) * .22), .05F * a, 4, g, i == 1 ? ROSE : BELL, 1);
            }
            return;
        }
        int n = 0;
        Vec3[] p = new Vec3[LINE.length];
        float[] w = new float[LINE.length], al = new float[LINE.length];
        for (int i = 0; i < LINE.length; i++) {
            if (line[i] == null) { if (i > NOW) break; n = 0; continue; }
            // A corner's no line: a jump that size is the other side of the ring.
            if (n > 0 && p[n - 1].distanceToSqr(line[i]) > 16) { if (i > NOW) break; n = 0; }
            float d = LINE[i];
            p[n] = line[i]; w[n] = d <= 0 ? .05F + .13F * (1 + d / 9) : .055F; al[n] = a * (d <= 0 ? (1 + d / 10) : .9F - d * .11F) * (c.glow() ? .6F : 1); n++;
        }
        if (n < 2) return;
        c.ribbon(java.util.Arrays.copyOf(p, n), java.util.Arrays.copyOf(w, n), BELL, java.util.Arrays.copyOf(al, n));
        halo(c, at.add(0, .2, 0), .8F, BELL, a * .8F);
    }

    // ------------------------------------------------------------------ On whoever's singing
    /** Where each singer last put a foot, and when; and how long they've stood still. */
    private static final class Feet { Vec3 last = Vec3.ZERO, was = Vec3.ZERO; float still; long tick; final ArrayDeque<double[]> steps = new ArrayDeque<>(); }
    private static final Map<Integer, Feet> FEET = new HashMap<>();
    /** Sixty-odd grains that have found somewhere on a ringing plate that isn't moving: where each began, and where it's got to. */
    private static final float[][] GRAINS = grains();
    private static float[][] grains() {
        float[][] out = new float[88][];
        for (int i = 0; i < out.length; i++) {
            double g = hash(911, i) * Math.PI * 2, r = Math.sqrt(hash(912, i)), x = Math.cos(g) * r, z = Math.sin(g) * r, x0 = x, z0 = z;
            for (int k = 0; k < 60; k++) {
                double f = plate(x, z), dx = (plate(x + .01, z) - f) / .01, dz = (plate(x, z + .01) - f) / .01, d = dx * dx + dz * dz + .2;
                x -= .5 * f * dx / d; z -= .5 * f * dz / d;
            }
            out[i] = new float[]{(float) x0, (float) z0, (float) x, (float) z};
        }
        return out;
    }
    private static double plate(double x, double z) { return Math.cos(3 * Math.PI * x / 2) * Math.cos(5 * Math.PI * z / 2) - Math.cos(5 * Math.PI * x / 2) * Math.cos(3 * Math.PI * z / 2); }

    private static void singers(Canvas c, float clock) {
        Minecraft mc = Minecraft.getInstance();
        long now = c.level.getGameTime();
        for (ClientReserves.Held h : ClientReserves.drawn(POWER)) {
            if (!(c.level.getEntity(h.entity) instanceof LivingEntity e) || e.isInvisible() || e.distanceToSqr(c.cx, c.cy, c.cz) > 48 * 48) continue;
            boolean own = e == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON, together = h.capacity >= 3;
            int out = ClientNotes.out(h.entity, c.partial);
            // One at the throat for every note that's still sounding.
            if (out > 0 && !own) {
                Vec3 neck = e.getPosition(c.partial).add(0, e.getBbHeight() * .8, 0);
                if (e instanceof Player p) neck = neck.add(BodyAnchors.neck(p, c.partial));
                for (int i = 0; i < Math.min(4, out); i++) {
                    float spin = clock * .11F + (together ? 0 : i * 1.9F + .06F * clock * i), tilt = .17F + (together ? 0 : .05F * i);
                    hoop(c, neck.add(0, .03 + .045 * i, 0), new Vec3(sin(spin) * tilt, 1, cos(spin) * tilt), .27F + .05F * i, .025F, i == out - 1 ? mix(BLUE, BELL, .4F) : BLUE, .9F);
                }
                halo(c, neck, .45F, BLUE, .15F * out);
            }
            if (!together) continue;
            Feet f = FEET.computeIfAbsent(h.entity, q -> new Feet());
            Vec3 at = e.position();
            if (f.tick != now) {
                f.still = at.distanceToSqr(f.was) < 1e-4 && e.onGround() ? f.still + Math.min(5, now - f.tick) : 0;
                f.was = at; f.tick = now;
                if (e.onGround() && !e.isShiftKeyDown() && !h.flag(com.jayptucker.heroesevolved.sonic.Notes.SOFT) && at.distanceToSqr(f.last) > 2.4) { f.last = at; f.steps.addLast(new double[]{at.x, at.y, at.z, now}); while (f.steps.size() > 6) f.steps.removeFirst(); }
                f.steps.removeIf(s -> now - s[3] > 14);
            }
            for (double[] s : f.steps) { float t = (float) (now - s[3]) + c.partial; hoop(c, new Vec3(s[0], s[1] + .05, s[2]), UP, .2F + .9F * out(t / 14), .05F, BLUE, .45F * (1 - t / 14)); }
            // They've stopped, and the dust round them finds the places that aren't moving.
            if (h.capacity >= 4 && f.still > 14 && c.solid() && !minimal()) {
                float k = smooth(14, 46, f.still + c.partial), grow = smooth(14, 22, f.still + c.partial);
                Vec3 mid = e.getPosition(c.partial);
                for (int i = 0; i < GRAINS.length; i++) {
                    float[] g = GRAINS[i];
                    float shake = (1 - k) * .03F * sin(clock * 3 + i), s = .028F * grow * (.7F + .6F * hash(913, i));
                    c.box(mid.add((lerp(k, g[0], g[2]) + shake) * 1.7, .012, (lerp(k, g[1], g[3]) - shake) * 1.7), s, s * .5F, s, i, 0, 0, i % 4 == 0 ? BELL : SAND, 1);
                }
            }
        }
        if (FEET.size() > 64) FEET.values().removeIf(f -> now - f.tick > 200);
    }

    // ------------------------------------------------------------------ The walls
    private static void walls(Canvas c, float clock) {
        for (Wall w : ClientNotes.walls()) {
            Vec3 at = w.at(c.partial), n = w.normal(c.partial);
            if (at.distanceToSqr(c.cx, c.cy, c.cz) > 80 * 80) continue;
            float age = w.age(c.partial), up = out(age / 4), going = w.gone() ? 1 - clamp(w.gone(c.partial) / 7, 0, 1) : 1, left = w.left(c.partial);
            if (w.gone() && w.broken) {
                float t = w.gone(c.partial);
                Vec3 side = new Vec3(-n.z, 0, n.x);
                int m = w.kind == Walls.Kind.BLOW ? 1 : 4;
                for (int i = 0; i < m; i++) crack(c, at.add(side.scale(((i + .5) / m - .5) * w.width)).add(0, .7 + .8 * hash(w.id, i), 0), n, 1.1F, t, 13, 8, w.id * 5 + i);
            }
            // Nearly over, and it's shaking.
            float a = going * up * (left < 16 && !w.gone() ? .62F + .38F * sin(clock * 1.7F) : 1), rose = Math.max(w.rolling ? .75F : 0, 1 - smooth(2, 14, age));
            float[] col = mix(BLUE, ROSE, rose);
            switch (w.kind) {
                case STANDS, AHEAD -> standing(c, at, n, w.width, col, a, clock, w.rolling);
                case QUIET -> quiet(c, at, n, w.width, a, clock);
                case FLOOR -> {
                    Vec3 on = at.add(0, .03, 0);
                    for (int i = 0; i < 4; i++) hoop(c, on, UP, (.5F + .5F * i) * up * (1 + .025F * sin(clock * .45F + i * 1.3F)) * w.width / 4, .1F, i == 3 ? mix(col, BELL, .4F) : col, a * .9F);
                    if (c.soft()) { c.disc(on, UP, w.width * .5F * up, BLUE, .1F * a, .24F * a); Refraction.band(c, on, UP, .1F, w.width * .5F, .05F, .4F, .2F, .2F, a * .6F); }
                }
                case ROUND -> {
                    for (int i = 0; i < 9; i++) {
                        float g = i * TWO_PI / 9 + clock * .012F;
                        Vec3 o = new Vec3(cos(g), 0, sin(g)), p = at.add(o.scale(SonicGeometry.ROUND)).add(0, 1.25, 0);
                        for (int k = 0; k < 2; k++) hoop(c, p, o, (.92F - .42F * k) * up * (1 + .04F * sin(clock * .5F + i)), .07F, k == 0 ? col : mix(col, BELL, .3F), a * (.8F - .25F * k));
                    }
                    if (c.soft()) Refraction.halo(c, at.add(0, 1.2, 0), (float) SonicGeometry.ROUND, .35F, .5F, .3F, .3F, a * .6F);
                }
                case BLOW -> {
                    Vec3 p = at.add(0, 1.15, 0);
                    for (int i = 0; i < 3; i++) hoop(c, p.add(n.scale(-.08 * i)), n, (.85F - .25F * i) * up, .075F, i == 0 ? BELL : col, a * (1 - .2F * i));
                    if (c.soft()) Refraction.band(c, p, n, .1F, .85F, .1F, .7F, .3F, .4F, a);
                    halo(c, p, .9F, BELL, a * .3F);
                }
            }
        }
    }
    /** Rings that aren't going anywhere: they've come up against each other, and there they stand. */
    private static void standing(Canvas c, Vec3 at, Vec3 n, float width, float[] col, float a, float clock, boolean rolling) {
        Vec3 side = new Vec3(-n.z, 0, n.x);
        int m = 5;
        for (int i = 0; i < m; i++) {
            float u = (i + .5F) / m - .5F, shake = sin(clock * .55F + i * PI);
            Vec3 p = at.add(side.scale(u * width)).add(0, 1.42, 0).add(n.scale(rolling ? -.16 * Math.abs(i - 2) : .05 * shake));
            for (int k = 0; k < 3; k++) hoop(c, p.add(n.scale((k - 1) * .06)), n, (1.4F - .45F * k) * (1 + .035F * shake * (k % 2 == 0 ? 1 : -1)), .075F, k == 1 ? mix(col, BELL, .35F) : col, a * (.9F - .2F * k));
        }
        if (c.soft()) {
            Vec3 l = at.add(side.scale(-width * .5)), r = at.add(side.scale(width * .5));
            quad(c, l.x, l.y + .05, l.z, .2F * a, r.x, r.y + .05, r.z, .2F * a, r.x, r.y + 2.8, r.z, .03F * a, l.x, l.y + 2.8, l.z, .03F * a, col);
            Refraction.streak(c, l.add(0, 1.4, 0), r.add(0, 1.4, 0), 1.5F, 1.5F, .55F, .3F, .3F, a * .7F);
        }
        if (rolling) for (int i = 1; i <= 2; i++) for (int s = -1; s <= 1; s += 2) hoop(c, at.add(n.scale(-i * .8)).add(side.scale(s * width * .28)).add(0, .9, 0), n, .9F - .2F * i, .06F, col, a * (.6F - .2F * i));
    }
    /** The same, only it's shut: slate, and closing in, and nothing on it shines. */
    private static void quiet(Canvas c, Vec3 at, Vec3 n, float width, float a, float clock) {
        Vec3 side = new Vec3(-n.z, 0, n.x);
        if (c.glow()) return;
        for (int i = 0; i < 5; i++) {
            Vec3 p = at.add(side.scale(((i + .5F) / 5 - .5F) * width)).add(0, 1.42, 0);
            for (int k = 0; k < 3; k++) { float u = 1 - frac(clock * .011F + k / 3F + i * .13F); hoop(c, p, n, 1.45F * u, .07F, k == 0 ? SLATE_EDGE : SLATE, a * .8F * sin(u * PI)); }
            hoop(c, p, n, 1.45F, .08F, SLATE, a * .9F);
        }
        if (c.soft()) {
            Vec3 l = at.add(side.scale(-width * .5)), r = at.add(side.scale(width * .5));
            quad(c, l.x, l.y + .05, l.z, .5F * a, r.x, r.y + .05, r.z, .5F * a, r.x, r.y + 2.85, r.z, .22F * a, l.x, l.y + 2.85, l.z, .22F * a, SLATE);
        }
    }

    static void drawLive(Canvas c) {
        if (!ClientNotes.any() && !ClientReserves.any(POWER)) return;
        float clock = clock(c);
        notes(c, clock);
        walls(c, clock);
        singers(c, clock);
    }
    /** Ore a ring's just gone over, seen through whatever's in the way of it. A pass of its own, with no depth. */
    static void ores(Canvas c) {
        if (ClientNotes.ores().isEmpty()) return;
        long now = c.level.getGameTime();
        for (Pass pass : new Pass[]{Pass.SOFT, Pass.GLOW}) {
            OldLandView.begin(c, pass);
            RenderSystem.disableDepthTest();
            ClientNotes.ores().forEach((BlockPos at, Long until) -> {
                float left = until - now - c.partial, a = clamp(left / 12, 0, 1) * (.8F + .2F * sin(clock(c) * .3F + at.hashCode()));
                Vec3 mid = Vec3.atCenterOf(at);
                if (a <= .02F || mid.distanceToSqr(c.cx, c.cy, c.cz) > 60 * 60) return;
                float[] col = HEARD[Math.floorMod(c.level.getBlockState(at).getBlock().getDescriptionId().hashCode(), HEARD.length)];
                if (c.soft()) c.box(mid, .3F, .3F, .3F, 0, 0, 0, col, .4F * a); else c.glow(mid, .6F, col, .4F * a);
            });
            OldLandView.end(c);
            RenderSystem.enableDepthTest();
        }
    }

    // ------------------------------------------------------------------ What happens once
    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        float size = a.scale(), life = a.piece().ticks, clock = clock(c);
        Vec3 way = end.subtract(at);
        switch (a.piece()) {
            case NOTE_WAKING -> waking(c, a, bound, t, life, clock);
            case NOTE_AWAKE -> awake(c, a, t, life, clock);
            case NOTE_MEND -> {
                Vec3 on = bound == null ? at : bound.getPosition(c.partial);
                float k = out(t / life), w = bound == null ? .5F : bound.getBbWidth() * .7F;
                for (int i = 0; i < 2; i++) hoop(c, on.add(0, size * clamp(k - i * .15F, 0, 1), 0), UP, w + .1F, .05F, i == 0 ? BELL : BLUE, 1 - t / life);
            }
            case NOTE_CRACK -> {
                Vec3 on = bound == null ? at : bound.getPosition(c.partial);
                float h = (float) (end.y - at.y), w = bound == null ? .6F : bound.getBbWidth();
                crack(c, on.add(0, h * .55, 0), null, (.55F + .22F * size) * (.7F + w * .5F), t, 12, 9 + 3 * (int) size, a.seed());
                crack(c, on.add(0, .08, 0), UP, .7F + .2F * size + w * .4F, t, life, 8, a.seed() + 5);
                for (int i = 0; i < Math.min(4, (int) size); i++) { float k = out((t - i) / 9); if (k > 0) hoop(c, on.add(0, h * (.2 + .25 * i), 0), UP, w * .5F + (.5F + .12F * size) * k, .07F, i % 2 == 0 ? BELL : ROSE, 1 - k); }
                if (c.soft()) Refraction.halo(c, on.add(0, h * .55, 0), .3F + 1.2F * out(t / 8), .3F, .9F, .6F, .4F, 1 - clamp(t / 9, 0, 1));
            }
            case NOTE_STOPS -> { crack(c, at, way, .55F * Math.max(.7F, size), t, 9, 8, a.seed()); hoop(c, at, way, .15F + .5F * out(t / 7), .05F, BELL, 1 - clamp(t / 9, 0, 1)); }
            case NOTE_CLAP -> {
                boolean ground = Math.abs(way.normalize().y) > .7;
                crack(c, at, way, .5F * size, t, 7, ground ? 9 : 7, a.seed());
                for (int i = 0; i < 2; i++) { float k = out((t - i * 1.5F) / 7); if (k > 0) hoop(c, at.add(way.normalize().scale(ground ? .04 : .1 + .5 * k)), way, (.12F + (ground ? .9F : .55F) * k) * size, .07F, i == 0 ? ROSE : BELL, 1 - k); }
            }
            case NOTE_SENT -> {
                float len = (float) way.length();
                for (int i = 0; i < 4; i++) {
                    float u = (t - i * .9F) / 4.5F;
                    if (u < 0 || u > 1 || len < .4F) continue;
                    hoop(c, at.lerp(end, u), way, .16F + .16F * u, .05F, mix(ROSE, BLUE, u), (1 - .18F * i) * near(c, at.lerp(end, u)));
                }
                if (t > 4) hoop(c, end, UP, .2F + .7F * out((t - 4) / 7), .06F, BLUE, 1 - clamp((t - 4) / 8, 0, 1));
            }
            case NOTE_LISTEN -> {
                boolean mine = bound == Minecraft.getInstance().player;
                float al = (mine ? .75F : .3F) * fade(t, life, 1, 12);
                if (way.y < -4) { for (int i = 0; i < 5; i++) { float u = clamp((t - i * 1.4F) / 18, 0, 1); hoop(c, at.lerp(end, u), UP, .5F + size * .35F * u, .1F, HEARD[i], al * (1 - u * .7F)); } }
                else for (int i = 0; i < 5; i++) {
                    float r = size * out((t - i * .7F) / 24);
                    if (r < .3F) continue;
                    // As thin as a hair close to, and wider the further it's got.
                    hoop(c, at.add(0, .12 + .1 * i, 0), UP, r, .05F + r * .012F, HEARD[i], al * (1 - .7F * r / size));
                }
            }
            case NOTE_FAR -> { float len = (float) way.length(); for (int i = 0; i < 6; i++) { float u = frac(t / 16 - i / 6F); if (t / 16 < i / 6F || len < .5F) continue; Vec3 p = at.lerp(end, u); hoop(c, p.add(0, -.25, 0), way, .2F + .5F * u, .035F, HEARD[i % 5], .8F * (1 - u) * fade(t, life, 1, 8) * near(c, p)); } }
            case NOTE_MISSED -> {
                // It goes by: a hoop leaning over where they were, and the blow through the middle of it.
                Vec3 n = way.lengthSqr() < .01 ? UP : way.normalize();
                for (int i = 0; i < 3; i++) { float k = out((t - i) / 9); if (k > 0) hoop(c, at.add(n.scale(.4 - .5 * k)), n.add(0, .5 * k, 0), .45F + .35F * k + .1F * i, .055F, HEARD[(i * 2 + 1) % 5], (1 - k) * .95F * near(c, at)); }
            }
            case NOTE_TURNS -> {
                boolean up = size > 1.5F, in = way.y > 0 && !up;
                float k = out(t / 10), al = 1 - smooth(8, life, t);
                for (int i = 0; i < 3; i++) {
                    float r = up ? .3F + 1.1F * clamp(k - .18F * i, 0, 1) : in ? 1.3F * (1 - clamp(k - .12F * i, 0, 1)) + .16F : .2F + 1.1F * clamp(k - .12F * i, 0, 1), g = clock * (in ? -.5F : .5F) + i * 2;
                    hoop(c, at.add(0, up ? k * .7 - .25 * i : (i - 1) * .3, 0), new Vec3(sin(g) * .3, 1, cos(g) * .3), r, .06F, i == 0 ? BELL : BLUE, al * .95F);
                }
                halo(c, at, .9F, BELL, t < 6 ? .8F * (1 - t / 6) : 0);
            }
            case NOTE_HOLDS -> {
                Vec3 on = bound == null ? at : bound.getPosition(c.partial);
                float h = bound == null ? 1.8F : bound.getBbHeight(), squeeze = out(t / 5), al = fade(t, life, 0, 5);
                for (int i = 0; i < 4; i++) hoop(c, on.add(0, h * (.14 + .24 * i), 0), new Vec3(.08 * sin(clock + i), 1, .08 * cos(clock + i)), size * (.95F - .35F * squeeze) + .02F * sin(clock * 2 + i), .06F, i % 2 == 0 ? BLUE : BELL, al * .95F);
            }
            case NOTE_MEETS -> {
                // It's going to be here, and it says when: the ring closes, and then they've come.
                float k = clamp(t / size, 0, 1), after = t - size;
                Vec3 on = at.add(0, .07, 0);
                if (after < 0) {
                    hoop(c, on, UP, 1.6F, .1F, BELL, .9F, -HALF_PI, -HALF_PI + TWO_PI * k);
                    hoop(c, on, UP, 1.6F * (1 - k) + .25F, .06F, ROSE, .8F);
                    if (c.soft()) c.disc(on, UP, 1.6F, BELL, .05F + .16F * k, .02F);
                } else { crack(c, on, UP, 1.9F, after, 14, 14, a.seed()); crack(c, on.add(0, 1, 0), null, 1.3F, after, 11, 12, a.seed() + 3); hoop(c, on, UP, 1.6F + 1.6F * out(after / 10), .1F, BELL, 1 - clamp(after / 12, 0, 1)); }
            }
            case NOTE_BAR -> {
                float lasts = size * 2, al = fade(t, lasts, 3, 8);
                if (t < lasts) {
                    string(c, at.add(0, 1.2, 0), 2.3F, .07F, frac(t / 20), clock, mix(BLUE, BELL, .45F), al, a.seed() & 63);
                    if (t < 9) crack(c, at.add(0, .1, 0), UP, .9F, t, 9, 7, a.seed());
                }
            }
            case NOTE_RIDE -> {
                float going = clamp(t / size, 0, 1), al = t < size ? smooth(0, 1.5F, t) : 1 - clamp((t - size) / 7, 0, 1);
                Vec3 d = way.multiply(1, 0, 1).lengthSqr() < .01 ? new Vec3(0, 0, 1) : way.multiply(1, 0, 1).normalize(), on = bound == null || t > size ? at.lerp(end, going) : bound.getPosition(c.partial);
                crest(c, on.add(d.scale(.35)), d, 2.6F, .95F, mix(BLUE, ROSE, .4F), al, clock);
                for (int i = 1; i <= 3; i++) if (going * way.length() > i * 1.1) crest(c, on.subtract(d.scale(i * 1.1 - .35)), d, 2.6F - .35F * i, .5F - .1F * i, BLUE, al * (.75F - .2F * i), clock + i);
            }
            case NOTE_ENCORE -> {
                Vec3 feet = bound == null ? at : bound.getPosition(c.partial), chest = feet.add(0, 1.25, 0);
                if (size < .1F) {
                    // Everything stops: it all comes in, and it's gone.
                    for (int i = 0; i < 4; i++) { float k = clamp((t - i * 1.5F) / 10, 0, 1); hoop(c, feet.add(0, .1 + .5 * i, 0), UP, 4.5F * (1 - out(k)) + .1F, .08F, i % 2 == 0 ? SLATE_EDGE : SLATE, (1 - k * k) * smooth(0, 1, t - i * 1.5F)); }
                    return;
                }
                int n = size > 2.5F ? 5 : 3;
                float wide = size > 2.5F ? 4.6F : 3;
                for (int i = 0; i < n; i++) {
                    float k = clamp((t - i * 1.4F) / 13, 0, 1);
                    if (k <= 0) continue;
                    hoop(c, feet.add(0, .15 + (n - 1 - i) * .5, 0), UP, .3F + wide * out(k), .1F, i % 2 == 0 ? ROSE : BELL, (1 - k) * near(c, chest.add(0, 0, 0)));
                }
                if (c.soft()) Refraction.halo(c, chest, .4F + wide * .7F * out(t / 11), .5F, .9F, .6F, .4F, 1 - clamp(t / 13, 0, 1));
                crack(c, feet.add(0, .08, 0), UP, 1.5F + .3F * size, t, 14, 12, a.seed());
            }
            default -> { }
        }
    }
    /** A piece of a ring going by, stood on: a low wave leaning the way it's going. */
    private static void crest(Canvas c, Vec3 at, Vec3 way, float wide, float high, float[] col, float a, float clock) {
        if (a < .02F || c.solid()) return;
        Vec3 side = new Vec3(-way.z, 0, way.x);
        int m = 14;
        float k = a * (c.glow() ? lerp(c.daylight, .45F, .25F) : .9F);
        Vec3 lf = null, lt = null, lb = null;
        float la = 0;
        for (int i = 0; i <= m; i++) {
            float u = i / (float) m * 2 - 1, h = high * (1 - u * u) * (1 + .07F * sin(clock * .9F + i));
            Vec3 foot = at.add(side.scale(u * wide * .5)).subtract(way.scale(u * u * .8)).add(0, .05, 0), top = foot.add(way.scale(.28 * h)).add(0, h, 0), back = foot.subtract(way.scale(.9 * (1 - u * u * .5)));
            float al = k * (1 - u * u);
            if (lf != null) {
                quad(c, lf.x, lf.y, lf.z, la * .5F, foot.x, foot.y, foot.z, al * .5F, top.x, top.y, top.z, al, lt.x, lt.y, lt.z, la, col);
                quad(c, lt.x, lt.y, lt.z, la, top.x, top.y, top.z, al, back.x, back.y, back.z, 0, lb.x, lb.y, lb.z, 0, col);
            }
            lf = foot; lt = top; lb = back; la = al;
        }
    }
    /** Dims anything close to the camera: nothing within an arm's length. */
    private static float near(Canvas c, Vec3 p) { return (float) clamp((p.distanceTo(c.camera()) - .8) / 2, 0, 1); }

    // ------------------------------------------------------------------ Waking up
    /** They're humming, and don't know it: each one's closer behind the last, and strings nobody's touched stand up round them and start to swing. */
    private static void waking(Canvas c, Active a, Entity on, float t, float life, float clock) {
        if (on == null) return;
        boolean own = a.scale() > .9F;
        Vec3 feet = on.getPosition(c.partial);
        float full = smooth(0, life, t);
        for (int i = 0; i < 10; i++) {
            float e = t - life * (float) Math.pow(i / 10F, .6), k = out(e / 13);
            if (e <= 0 || k >= 1) continue;
            float far = own ? 2 + .45F * i : 1.6F;
            hoop(c, feet.add(0, .1, 0), UP, .35F + far * k, .06F + .1F * (1 - k), i % 2 == 0 ? ROSE : BELL, 1 - k);
            if (own) hoop(c, feet.add(0, on.getBbHeight() * .62, 0), UP, .4F + .5F * far * k, .045F, i % 2 == 0 ? BELL : ROSE, .8F * (1 - k));
        }
        int n = own ? 7 : 3;
        for (int i = 0; i < n; i++) {
            float e = t - life * (.08F + .7F * i / n);
            if (e <= 0) continue;
            float g = i * TWO_PI * (own ? 3 / 7F : 1 / 3F) + .5F, r = own ? 1.75F : 1.2F, up = out(e / 5);
            string(c, feet.add(cos(g) * r, 1.15 + .2 * sin(i * 2F), sin(g) * r), (own ? 1.7F : 1.2F) * up, (.05F + .2F * full) * up, .15F, clock, i % 3 == 0 ? BELL : i % 3 == 1 ? ROSE : BLUE, 1, i + 3);
        }
        // And one long one, from whoever's waking to whoever it's for.
        if (!own && !c.solid()) {
            Vec3 from = a.target().add(0, 1.2, 0), way = feet.add(0, 1.2, 0).subtract(from), side = way.cross(UP).normalize();
            for (int s = -1; s <= 1; s += 2) {
                Vec3[] q = new Vec3[25]; float[] w = new float[25], al = new float[25];
                for (int i = 0; i < 25; i++) { float u = i / 24F; q[i] = from.add(way.scale(u)).add(side.scale(s * (.04 + .22 * full) * sin(u * PI) * sin(clock * 1.9F + 3 * u))); w[i] = .05F; al[i] = .8F * smooth(0, 6, t) * (c.glow() ? .5F : 1); }
                c.ribbon(q, w, s < 0 ? ROSE : BELL, al);
            }
        }
    }
    /** Six notes let go at once, all round them; and everywhere two of their rings cross, it breaks. */
    private static void awake(Canvas c, Active a, float t, float life, float clock) {
        Vec3 at = a.origin();
        float reach = a.scale(), speed = reach / (life - 8), gone = 1 - smooth(life - 12, life, t), off = Math.min(2.4F, reach * .25F);
        crack(c, at.add(0, 1.2, 0), null, 2.4F, t, 13, 20, a.seed());
        crack(c, at.add(0, .1, 0), UP, 2, t, 16, 14, a.seed() + 5);
        Vec3[] from = new Vec3[6];
        for (int i = 0; i < 6; i++) {
            float g = i * TWO_PI / 6 + .3F;
            from[i] = at.add(cos(g) * off, .14, sin(g) * off);
            hoop(c, from[i], UP, .3F + speed * t, .08F + .16F * (1 - t / life), i % 2 == 0 ? ROSE : BLUE, gone);
            string(c, from[i].add(0, 1.05, 0), 1.8F, .5F, t / 14, clock, i % 2 == 0 ? ROSE : BLUE, 1 - smooth(6, 16, t), i + 3);
        }
        for (int i = 0; i < 6; i++) for (int step = 1; step <= 2; step++) {
            Vec3 p = from[i], q = from[(i + step) % 6], mid = p.lerp(q, .5), away = mid.subtract(at).multiply(1, 0, 1).normalize();
            double half = p.distanceTo(q) / 2;
            Vec3[] line = new Vec3[LINE.length];
            for (int k = 0; k < LINE.length; k++) { double r = .3 + speed * (t + LINE[k]); line[k] = t + LINE[k] < 0 || r <= half ? null : mid.add(away.scale(Math.sqrt(r * r - half * half))); }
            crossing(c, line, gone, i * 7 + step, clock);
        }
        if (c.soft()) Refraction.halo(c, at.add(0, 1.2, 0), .5F + reach * .5F * out(t / 13), .6F, .9F, .6F, .4F, 1 - clamp(t / 14, 0, 1));
    }
}
