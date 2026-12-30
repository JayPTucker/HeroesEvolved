package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientWaters;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.setpiece.WaterShapes.Look;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.HydroMoves;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WaterShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Hydrokinesis's one body of water (docs/hydrokinesis.md), wherever it is: {@link #drawLive} draws it from {@link ClientWaters} alone,
 * by the server's own clock ({@code hydro/HydroGeometry}), and the pieces are what it does in passing. While it is away the
 * waist is bare. Before it comes home the ground shows the line, wet, for half a second; then it comes, low, front first.
 */
final class WaterArt {
    private static final String POWER = "hydrokinesis";

    private WaterArt() {}

    // ---- What it does in passing

    static void draw(Canvas c, Active a, float t) {
        if (!c.soft() && a.piece() != Piece.HYDRO_LIVE) return;
        boolean thin = a.scale() >= HydroGeometry.THIN;
        float size = a.scale() - (thin ? HydroGeometry.THIN : 0), life = a.piece().ticks, k = thin ? .7F : 1, clock = c.time();
        Look look = thin ? new Look(mix(DEEP, WATER, .4F), mix(WATER, PALE, .4F), .85F) : Look.PLAIN;
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        Player who = bound instanceof Player p ? p : null;
        LivingEntity body = bound instanceof LivingEntity l ? l : null;
        Vec3 on = body == null ? at : body.getPosition(c.partial);
        int seed = a.seed();
        switch (a.piece()) {
            case HYDRO_CRACK -> {
                // It leaps out of where it lay and drags the rest of itself after it.
                if (who != null && t < 5) at = hand(c, who, true);
                thrown(c, at, end, t, 4, .26F * k * (.6F + .4F * Math.min(1.6F, size)), look, .32F);
                breaks(c, at, end, t - 3.6F, .5F * size, seed, look);
            }
            case HYDRO_PAST -> {
                boolean round = size > 1.5F;
                Vec3 mid = at.lerp(end, .5), way = end.subtract(at), side = new Vec3(-way.z, 0, way.x).normalize().scale((round ? -1 : 1) * Math.min(1.7, .35 + way.length() * .3));
                Vec3[] p = {at, at.lerp(end, .3).add(side.scale(.6)).add(0, .45, 0), mid.add(side).add(0, .6, 0), end.add(side.scale(.45)).add(0, .3, 0), end.add(0, .1, 0)};
                float head = smooth(0, 4.5F, t), tail = smooth(3, 9, t);
                if (head - tail > .03F) rope(c, line(16, u -> curve(p, lerp(u, tail, head))), u -> .17F * k * (.25F + .75F * sin(PI * (.15F + .7F * u))), clock, 3, look);
                breaks(c, at, end, t - 5, .6F, seed, look);
                if (body != null && body != who) drops(c, body.getBoundingBox().getCenter(), t - 2, 9, .16F, seed, 1, way.normalize().scale(.1), 14, 1);
            }
            case HYDRO_HAUL -> {
                if (body == null) return;
                Vec3 grip = on.add(0, body.getBbHeight() * .5, 0);
                float in = smooth(0, 2, t), out = 1 - smooth(life - 4, life, t);
                arm(c, at, at.lerp(grip, in), clock, .15F * k, new Vec3(0, .35, 0), .6F, 0, look.fade(out));
                for (int i = 0; i < 2; i++) coil(c, on.add(0, body.getBbHeight() * (.35 + .28 * i), 0), body.getBbWidth() * .62F, .075F, clock * 1.6F + i * 2, look.fade(in * out));
            }
            case HYDRO_ROUND -> {
                Vec3 feet = on;
                float yaw = (float) atan2(end.z - at.z, end.x - at.x) + HALF_PI, head = Math.min(1, t / 9F), tail = Math.max(0, head - .55F * (1 - smooth(9, 12, t)));
                Vec3[] line = line(26, u -> { float w = lerp(u, tail, head), g = yaw - w * TWO_PI, r = size * smooth(0, .22F, w) * (1 - .75F * smooth(.86F, 1, w)); return feet.add(cos(g) * r, .55 + .2 * sin(w * 8), sin(g) * r); });
                rope(c, line, u -> .3F * k * (.1F + .9F * sin(PI * Math.min(1, .1F + .72F * u))), clock, 4, look.fade(1 - smooth(10, 12, t)));
                Vec3 tip = line[line.length - 1];
                drops(c, tip, t % 4, 5, .16F, seed + (int) (t / 4), 1, Vec3.ZERO, 10, 1);
                way(c, List.of(line).stream().map(q -> new Vec3(q.x, feet.y, q.z)).toList(), 0, 40, .5F, .35F * (1 - smooth(8, 12, t)), 0);
            }
            case HYDRO_RING_MARK -> {
                float in = smooth(0, 9, t);
                wet(c, at, size * (.4F + .6F * in), .5F * in);
                edge(c, at, size, .1F, .8F * in);
            }
            case HYDRO_RING -> {
                breaks(c, at.add(0, 1, 0), at, t, Math.min(2.6F, .5F + size * .4F), seed, look);
                // The rest of it runs out over the ground as one low wave, all the way round.
                float r = size * (1 - (float) Math.pow(1 - Math.min(1, t / 8), 2)), h = Math.min(1.1F, .22F * size) * smooth(0, 2, t) * (1 - smooth(6, 13, t));
                if (size > 1.4F && h > .04F) surge(c, at, r, h, clock, look);
                wet(c, at, r * 1.05F, .45F * (1 - smooth(8, life, t)));
            }
            case HYDRO_FLOW -> {
                // A skate: the water runs out flat under their feet, stands up on either side of them, and is let go behind.
                Vec3 feet = body == null ? at.lerp(end, smooth(0, 5, t)) : on, start = at, run = feet.subtract(at).multiply(1, 0, 1);
                if (run.length() < .25) return;
                Vec3 d = run.normalize(), s = new Vec3(-d.z, 0, d.x);
                float let = smooth(6, life, t);
                for (int i = 0; i <= 5; i++) wet(c, at.add(run.scale(i / 5.0)), .85F, .4F * (1 - let));
                rope(c, line(14, u -> start.add(run.scale(lerp(u, let * .9F, 1))).add(0, .07, 0)), u -> .24F * (1 - let) * (float) Math.pow(sin(PI * (.08F + .72F * u)), .7), clock, 2, look);
                for (int i = -1; i <= 1; i += 2) {
                    int hand = i;
                    rope(c, line(12, u -> feet.add(d.scale(.55 - 2.1 * u)).add(s.scale(hand * (.12 + .95 * u))).add(0, .08 + .5 * sin(PI * Math.min(1, u * 1.25F)), 0)), u -> .13F * (1 - let) * sin(PI * (.1F + .85F * u)), clock + i, 3, look);
                }
                drops(c, feet.add(0, .15, 0), t, 8, .14F, seed, 1.3F, d.scale(-.06), 12, 1);
            }
            case HYDRO_BREAK -> {
                Vec3 d = flat(end.subtract(at)), s = new Vec3(-d.z, 0, d.x);
                int n = minimal() ? 3 : 5;
                for (int i = 0; i < n; i++) { float u = i / (n - 1F) * 2 - 1; splash(c, at.add(s.scale(u * size * .8)).add(d.scale(.5 - .5 * u * u)), t - hash(seed, i) * 1.5F, .75F + size * .16F, seed + i * 7, look); }
            }
            case HYDRO_SLICK -> {
                float k2 = smooth(0, 5, t) * (1 - smooth(life - 25, life, t));
                int n = Math.max(2, (int) (at.distanceTo(end)));
                for (int i = 0; i <= n; i++) { Vec3 p = at.lerp(end, i / (double) n); wet(c, p, .5F + .25F * hash(seed, i), .28F * k2); }
            }
            case HYDRO_DASHED -> {
                Vec3 d = end.subtract(at);
                Vec3 centre = body == null ? at : body.getBoundingBox().getCenter();
                drops(c, centre, t, 14, .19F, seed, 1, d.scale(.13), 12, 1);
                // A sheet of it goes over them and off the back.
                float u = smooth(0, 4, t), h = size;
                if (u < 1) arm(c, centre.subtract(d.scale(.9)).add(0, -h * .4, 0), centre.subtract(d.scale(.9)).lerp(centre.add(d.scale(1.1)), u), clock, .28F, new Vec3(0, h * .7, 0), .8F, 3, look.fade(1 - u * .4F));
            }
            case HYDRO_CAUGHT -> {
                Vec3 feet = body == null ? at : on;
                float in = smooth(0, 7, t), out = 1 - smooth(11, life, t), r = lerp(in, 1.5F * size, .5F);
                for (int i = 0; i < 2; i++) { float turn = clock * .5F + i * PI + in * 3; rope(c, line(18, u -> { float g = turn + u * PI * 1.3F; return feet.add(cos(g) * r, .25 + (.75 - .55 * (1 - in)) * u + .1, sin(g) * r); }), u -> .13F * sin(PI * (.1F + .85F * u)), clock, 2, look.fade(out)); }
                breaks(c, feet.add(0, 1, 0), feet, t, .8F * size, seed, look);
            }
            case HYDRO_SHATTER, HYDRO_ICED -> {
                boolean own = a.piece() == Piece.HYDRO_ICED;
                Vec3 middle = own && body != null ? body.getBoundingBox().getCenter() : at.add(0, .5, 0);
                for (int i = 0; i < (minimal() ? 5 : own ? 8 : 14); i++) {
                    Vec3 v = new Vec3(hash(seed, i) - .5, .2 + .5 * hash(seed, i + 20), hash(seed, i + 40) - .5).scale(own ? .22 : .36);
                    Vec3 p = middle.add(v.scale(t)).add(0, -.012 * t * t, 0), tip = new Vec3(hash(seed, i + 60) - .5, hash(seed, i + 70) - .5, hash(seed, i + 80) - .5).normalize().scale(own ? .16 : .28);
                    c.shard(p.subtract(tip), p.add(tip), own ? .05F : .1F, 5, t * .2F + i, ICY, 1 - smooth(life * .6F, life, t));
                }
            }
            case HYDRO_TIDE -> tide(c, a, on, size, t, clock);
            case HYDRO_EBB -> {
                float u = smooth(0, life * .8F, t), r = size * u;
                surge(c, at, r, .55F * (1 - u) * smooth(0, 3, t), clock, look);
                edge(c, at, r, .2F, .7F * (1 - u));
            }
            case HYDRO_STEAM -> { for (int i = 0; i < (minimal() ? 2 : 5); i++) { float u = t / life; Vec3 p = at.lerp(end, u).add((hash(seed, i) - .5) * .8 * size, .25 * i, (hash(seed, i + 9) - .5) * .8 * size); float r = (.25F + .45F * u) * size; c.cloud(p, r, r * .8F, r, seed + i, t * .02F, .4F * smooth(0, 4, t) * (1 - smooth(life * .5F, life, t)) * clear(c, p, 1.2F), Shades.smoke(c, FOAM, 0)); } }
            case HYDRO_ARM -> {
                Vec3 to = body == null ? end : body.getBoundingBox().getCenter();
                float out = smooth(0, 3, t) * (1 - smooth(5, 10, t));
                Vec3 d = to.subtract(at), side = new Vec3(-d.z, 0, d.x).normalize().scale((seed & 1) == 0 ? .5 : -.5);
                arm(c, at, at.lerp(to, out), clock, .2F * k, side.add(0, .7, 0).scale(Math.min(1.2, d.length() * .3)), .5F, 3, look);
                drops(c, to, t - 2.6F, 10, .18F, seed, 1, d.normalize().scale(.1), 12, 1);
            }
            case HYDRO_ALL_ARMS -> {
                float out = smooth(0, 4, t), fall = smooth(6, 14, t);
                for (int i = 0; i < 8; i++) {
                    float g = i / 8F * TWO_PI + .2F; Vec3 d = new Vec3(cos(g), 0, sin(g)), root = on.add(0, 1.1, 0).add(d.scale(.35)), tip = on.add(d.scale(size * out)).add(0, .9 - .8 * fall, 0);
                    arm(c, root.lerp(tip, fall * .8), tip, clock, .24F * k * (1 - .5F * fall), new Vec3(0, .7, 0), .4F, 4, look.fade(1 - smooth(10, 16, t)));
                    if (t > 5) splash(c, on.add(d.scale(size * .95)), t - 5 - (i % 3) * .5F, .55F, seed + i, look);
                }
            }
            case HYDRO_INK -> {
                float k2 = fade(t, life, 3, 4);
                for (int i = 0; i < (minimal() ? 4 : 9); i++) { float g = i * 2.4F + clock * .03F, r = size * .75F * sqrt((i + .5F) / 9); Vec3 p = at.add(cos(g) * r, .35 + .55 * hash(seed / 9, i), sin(g) * r); float w = size * (.3F + .12F * hash(3, i)); c.cloud(p, w, w * .8F, w, i, clock * .02F, .62F * k2 * clear(c, p, 1.6F), Shades.smoke(c, BLACK, 0)); }
                wet(c, at, size, .6F * k2);
            }
            case HYDRO_FETCH -> {
                Vec3 to = bound == null ? end : bound.getPosition(c.partial).add(0, bound.getBbHeight() * .5, 0);
                float out = smooth(0, 6, t), k2 = 1 - smooth(life - 4, life, t);
                Vec3 d = to.subtract(at), side = new Vec3(-d.z, 0, d.x).normalize().scale(.75);
                for (int i = -1; i <= 1; i += 2) arm(c, at.add(side.scale(.4 * i)), at.add(side.scale(.4 * i)).lerp(to.add(side.scale(.3 * i)), out), clock + i * 7, .16F * k, side.scale(i * (.4 + out)).add(0, .3, 0), .8F, 3, look.fade(k2));
            }
            case HYDRO_DROWN -> {
                if (body == null) return;
                // Up to the neck: a column of it standing round them, turning.
                float in = smooth(0, 7, t) * (1 - smooth(life - 6, life, t)), h = size * .82F * in, r = .55F + body.getBbWidth() * .6F;
                pillar(c, on, h, r * 1.25F, r, clock * 1.5F, look.fade(.72F * in));
                coil(c, on.add(0, h, 0), r * 1.05F, .1F, clock * 2, look.fade(in));
            }
            case HYDRO_PLUG -> {
                float down = smooth(0, 6, t);
                if (down < 1) whirl(c, at, size * (1.4F - down * 1.2F), clock * (2 + 3 * down), .35F, false, look.fade(1 - down * .5F));
                if (seed == 0) splash(c, end, t - 5, 1.7F, seed, look);
            }
            case HYDRO_MEND -> {
                Vec3 feet = body == null ? at : on;
                float u = smooth(0, 13, t), k2 = 1 - smooth(13, life, t), h = size;
                rope(c, line(18, q -> { float w = Math.max(0, u - .4F * (1 - q)), g = w * 9 + clock * .05F; return feet.add(cos(g) * .48, h * w, sin(g) * .48); }), q -> .085F * sin(PI * (.08F + .8F * q)), clock, 2, look.fade(k2));
                drops(c, feet.add(0, h, 0), t - 11, 5, .07F, seed, 1, Vec3.ZERO, 9, 1);
            }
            case HYDRO_KNOT -> { if (body != null) for (int i = 0; i < 2; i++) coil(c, on.add(0, size * (.18 + .2 * i), 0), .5F + .9F * (1 - smooth(0, 5, t)), .09F, clock * 2 + i, look.fade(1 - smooth(12, 16, t))); }
            case HYDRO_ROPE -> {
                if (body == null) return;
                float k2 = fade(t, life, 1, 2);
                arm(c, at, on.add(0, body.getBbHeight() * .4, 0), clock, .11F, new Vec3(0, -.05, 0), 1, 0, look.fade(k2));
                coil(c, on.add(0, body.getBbHeight() * .4, 0), body.getBbWidth() * .65F, .08F, clock, look.fade(k2));
            }
            case HYDRO_LIVE -> { if (c.glow()) for (int i = 0; i < 2; i++) c.bolt(at.add(0, .1, 0), body == null ? end : body.getBoundingBox().getCenter(), seed + i * 13 + (int) (t / 2) * 7, .25F, .05F, rgb(0x9FD0FF), 1 - t / life); }
            case HYDRO_SELF -> self(c, at, end, size, t, life, clock, seed, look);
            case HYDRO_SPIRIT -> {
                Vec3 feet = on;
                float shut = smooth(0, 9, t), open = smooth(20, 34, t), h = size * 1.15F * shut * (1 - open);
                if (h > .1F) pillar(c, feet, h, 1.15F - .35F * shut, .75F, clock, look.fade(.9F));
                if (h > .1F && shut > .8F) mound(c, feet.add(0, h - .05, 0), .72F, .4F, clock, .4F, false, look.fade(.9F));
                splash(c, feet, t - 21, 2, seed, look);
            }
            case HYDRO_TOWED -> {
                // Ahead of them and under them, low, the way they are going.
                if (who == null) return;
                Vec3 d = flat(end.subtract(on).lengthSqr() < .5 ? Vec3.directionFromRotation(0, who.getYRot()) : end.subtract(on));
                float k2 = fade(t, life, 2, 4);
                wave(c, on.add(d.scale(1.1)), d, .75F * k2, 1.6F, clock * 1.6F, .8F, true, look.fade(k2));
                rope(c, line(12, u -> on.add(d.scale(-2.2 + 3.4 * u)).add(0, .12 + .1 * u, 0)), u -> .3F * sin(PI * (.05F + .7F * u)), clock * 1.5F, 0, look.fade(k2));
            }
            case HYDRO_TINT -> { ClientWaters.tint(at, seed & 0xFFFFFF); splash(c, at.add(0, .3, 0), t, .8F, seed, Look.PLAIN.tint(rgb(seed & 0xFFFFFF), .75F)); }
            case HYDRO_SKIP -> { thrown(c, at, end, t, 4, .14F, look, .3F); splash(c, end, t - 3.5F, .55F, seed, look); }
            default -> { }
        }
    }

    /** A rope of it thrown {@code from} here to there in {@code flight} ticks, arriving as a whole. */
    /** A crown where it lands on the ground, and a burst where it lands on somebody. */
    private static void breaks(Canvas c, Vec3 from, Vec3 on, float t, float s, int seed, Look look) {
        Vec3 ground = t < 0 ? null : HydroGeometry.ground(c.level, on, 0, 1);
        if (ground != null && on.y - ground.y < .5) splash(c, on, t, s, seed, look); else burst(c, on, on.subtract(from), t, s * 1.7F, seed, look);
    }
    private static void thrown(Canvas c, Vec3 from, Vec3 to, float t, float flight, float w, Look look, float lift) {
        float head = Math.min(1, t / flight), tail = smooth(flight * .55F, flight * 2, t);
        if (head - tail < .03F) return;
        double high = from.distanceTo(to) * lift * .5;
        rope(c, line(16, u -> { float q = lerp(u, tail, head); return from.lerp(to, q).add(0, high * sin(PI * q), 0); }), u -> w * (.16F + .84F * (float) Math.pow(sin(Math.min(1, u * 1.05F) * PI * .72F), 1.2)), t * 2, 3, look);
    }
    private static void coil(Canvas c, Vec3 at, float r, float w, float t, Look look) {
        rope(c, line(20, u -> { float g = t * .2F + u * TWO_PI * 1.06F; return at.add(cos(g) * r, .06 * sin(g * 2 + t * .1F), sin(g) * r); }), u -> w * (.5F + .5F * sin(PI * u)), t, 0, look);
    }
    /** A broken line of foam round a place, on whatever ground is there. */
    private static void edge(Canvas c, Vec3 at, float r, float w, float alpha) {
        if (r < .2F || alpha < .03F) return;
        int n = clamp((int) (r * 9), 16, 64);
        foam(c, line(n, u -> { float g = u * TWO_PI; return on(c, at.add(cos(g) * r, 0, sin(g) * r)).add(0, .07, 0); }), w, alpha);
    }
    /** A low wave running outward all the way round. */
    static void surge(Canvas c, Vec3 at, float r, float h, float t, Look look) {
        if (r < .3F || h < .04F) return;
        float[] out = {-1.6F, -.7F, -.1F, .25F, .3F, .45F}, up = {0, .55F, 1, .82F, .4F, 0};
        int m = minimal() ? 24 : 44;
        Vec3[][] g = new Vec3[out.length][m];
        for (int j = 0; j < m; j++) {
            float a = j / (float) m * TWO_PI, tall = h * (1 + .16F * sin(a * 7 + t * .2F));
            Vec3 d = new Vec3(cos(a), 0, sin(a)), foot = on(c, at.add(d.scale(r)));
            for (int i = 0; i < out.length; i++) g[i][j] = foot.add(d.scale(Math.max(-r + .05F, out[i] * h * 1.4F))).add(0, .03 + up[i] * tall, 0);
        }
        skin(c, g, true, true, 1, look, (i, j) -> i == 3 ? .95F : i == 2 ? .35F : i == 5 ? .8F : 0);
    }

    /** The ground under a point, found once and kept for a second: rings and the tide lie on whatever is there. */
    private static final Map<Long, double[]> GROUND = new HashMap<>();
    private static Vec3 on(Canvas c, Vec3 p) {
        int x = floor(p.x), y = floor(p.y + .5), z = floor(p.z);
        long key = net.minecraft.core.BlockPos.asLong(x, y, z), now = c.level.getGameTime();
        double[] kept = GROUND.get(key);
        if (kept == null || Math.abs(now - kept[1]) > 20) {
            if (GROUND.size() > 4000) GROUND.clear();
            Vec3 f = HydroGeometry.ground(c.level, new Vec3(x + .5, y + .1, z + .5), 2, 5);
            GROUND.put(key, kept = new double[] {f == null ? p.y : f.y, now});
        }
        return new Vec3(p.x, kept[0], p.z);
    }

    /** High Tide: the ground shines, and small waves run through all of it. */
    private static void tide(Canvas c, Active a, Vec3 on, float reach, float t, float clock) {
        boolean first = a.seed() != 1;
        float in = first ? smooth(0, 14, t) : smooth(0, 6, t), k = in * (1 - smooth(22, 30, t));
        float r = first ? reach * in : reach;
        int n = minimal() ? 26 : 64;
        for (int i = 0; i < n; i++) {
            float d = r * sqrt((i + .5F) / n), g = i * 2.39996F;
            Vec3 p = on(c, new Vec3(floor(on.x), on.y, floor(on.z)).add(.5 + cos(g) * d, 0, .5 + sin(g) * d));
            wet(c, p, 1.7F + hash(3, i), .42F * k);
            // Here and there it stands up a little, as if something were about to.
            float beat = frac(clock * .012F + hash(7, i));
            if (i % 3 == 0 && !minimal()) mound(c, p, .55F, .28F * sin(PI * beat), clock + i * 7, .5F, false, Look.PLAIN.fade(k * smooth(0, .2F, beat) * (1 - smooth(.8F, 1, beat))));
        }
        edge(c, on, r, .2F, .85F * k);
        if (first) surge(c, on, r, .7F * (1 - in) + .12F, clock, Look.PLAIN.fade(k));
    }

    /** Water left standing in somebody's shape. */
    private static void self(Canvas c, Vec3 at, Vec3 end, float h, float t, float life, float clock, int who, Look look) {
        var waters = ClientWaters.get(who, 0);
        // It is over as soon as it is called or moved.
        float k = (1 - smooth(life - 8, life, t)) * (waters != null && waters.shape == Waters.Shape.LYING && waters.now.at().distanceToSqr(at) < 4 ? 1 : 0);
        if (k < .02F) { splash(c, at, Math.max(0, t - life + 8), 1, who, look); return; }
        float sway = .03F * sin(clock * .1F);
        Look l = look.fade(k);
        Vec3 d = flat(end.subtract(at)), s = new Vec3(-d.z, 0, d.x);
        for (int i = -1; i <= 1; i += 2) {
            int i2 = i;
            rope(c, line(7, u -> at.add(s.scale(i2 * (.17 - .03 * u))).add(0, h * .44 * u, 0)), u -> .13F, clock, 0, l);
            rope(c, line(8, u -> at.add(s.scale(i2 * (.27 + .12 * u + sway))).add(d.scale(.1 * u)).add(0, h * (.76 - .36 * u), 0)), u -> .1F - .02F * u, clock, 0, l);
        }
        rope(c, line(9, u -> at.add(s.scale(sway * u)).add(0, h * (.42 + .36 * u), 0)), u -> .24F + .05F * u, clock, 0, l);
        mound(c, at.add(s.scale(sway)).add(0, h * .77, 0), .23F, h * .25F, clock, 0, false, l);
        if (t % 9 < 1) drops(c, at.add(0, h * .5, 0), t % 9, 3, .05F, who, 1, Vec3.ZERO, 10, k);
    }

    // ---- Wherever it is now

    static boolean live() { return ClientWaters.any(); }

    static void drawLive(Canvas c) {
        if (!c.soft()) return;
        Minecraft mc = Minecraft.getInstance();
        float clock = c.time();
        for (ClientWaters.Water w : List.copyOf(ClientWaters.all())) {
            if (!(c.level.getEntity(w.owner) instanceof Player p) || !p.isAlive() || p.isSpectator()) continue;
            boolean self = p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
            Vec3 feet = p.getPosition(c.partial);
            var held = ClientReserves.get(w.owner, POWER);
            int grown = held == null ? 1 : clamp((int) held.growth, 1, 3);
            float size = w.size(c.partial), t = clock + w.owner * 3.7F + w.which * 11;
            boolean dog = size < .5F;
            Look look = dog ? new Look(mix(DEEP, WATER, .3F), mix(WATER, PALE, .25F), .95F) : Look.PLAIN;
            if (w.tint >= 0) look = look.tint(rgb(w.tint), .6F);
            if (w.which == 0 && held != null) {
                if (held.eased(HydroMoves.OCTOPUS, c.partial) > .02F) worn(c, feet, p, held.eased(HydroMoves.OCTOPUS, c.partial), t, self, look);
                if (held.eased(HydroMoves.LEGS, c.partial) > .02F) legs(c, feet, p, held.eased(HydroMoves.LEGS, c.partial), t, look);
                if (held.flag(HydroMoves.RIDING) && !held.flag(HydroMoves.LEAPING)) ridden(c, feet, p, held.eased(HydroMoves.RIDING, c.partial), t, look);
                if (held.eased(HydroMoves.SPOUT, c.partial) > .02F) {
                    Vec3 ground = HydroGeometry.ground(c.level, feet, 0, 14);
                    float h = (float) (feet.y - (ground == null ? feet.y - 8 : ground.y)) * held.eased(HydroMoves.SPOUT, c.partial);
                    if (h > .2F) { pillar(c, feet.add(0, -h, 0), h, 1, .62F, t, look); edge(c, feet.add(0, -h, 0), 1.3F, .22F, .8F); }
                }
            }
            float home = w.waist(c.partial);
            if (home > .02F) belt(c, waist(feet, p), .5F + (p.isCrouching() ? .05F : 0), t, home, w.which == 1 ? 1 : grown, (dog ? .06F : .085F) + .018F * size, grown >= 3 && !minimal(), look);
            body(c, w, p, size, grown, t, look);
        }
    }
    private static Vec3 waist(Vec3 feet, LivingEntity p) { return feet.add(0, p.getBbHeight() * (p.isCrouching() ? .46 : .53), 0); }

    /** Lying, coming, standing up as a wave or a wall, turning, wrapped round a friend, or frozen where it was. */
    private static void body(Canvas c, ClientWaters.Water w, Player owner, float size, int grown, float t, Look look) {
        Vec3 at = w.now.at(), to = w.now.to();
        float age = w.age(c.partial), wide = lerp(Math.min(1, size), .66F, 1) + Math.max(0, size - 1) * .6F;
        Vec3 d = to.subtract(at).multiply(1, 0, 1).lengthSqr() < 1e-6 ? flat(owner.getPosition(c.partial).subtract(at)) : flat(to.subtract(at));
        switch (w.shape) {
            case LYING -> {
                float in = smooth(0, 6, age), r = (float) HydroGeometry.POOL * .72F * wide * sqrt(in);
                boolean trap = w.now.life() == 1;
                // From Level 10 it stands up a little and faces them; a trap only ripples, once a second.
                float h = (trap ? .07F : .34F * wide * (1 + (grown >= 2 ? .8F * smooth(14, 40, age) : 0))) * in;
                mound(c, at, trap ? r * 1.25F : r, h, t, .5F * (1 - smooth(0, 12, age)), grown >= 3 && !trap && !minimal(), look);
                if (trap) edge(c, at, r * 1.25F * frac(t / 20), .06F, .5F * (1 - frac(t / 20)));
                if (grown >= 2 && !trap && age > 20) { Vec3 look2 = flat(owner.getPosition(c.partial).subtract(at)); float lean = smooth(20, 45, age); mound(c, at.add(look2.scale(r * .35)).add(0, h * .75, 0), r * .42F, .3F * lean * wide, t * 1.1F, .1F, false, look); }
            }
            case COMING -> {
                List<Vec3> road = w.now.road();
                if (road.size() < 2) return;
                double length = HydroGeometry.length(road), far = Math.min(length, w.front(c.partial));
                float before = 1 - smooth(HydroGeometry.WARNING, HydroGeometry.WARNING + 3, age);
                if (w.now.life() > 1 || w.now.life() == -1) {
                    float shown = smooth(0, 5, age);
                    way(c, road, far, length * shown, .55F * wide, .6F * shown, .7F * shown * before + .25F);
                    if (far < .1) mound(c, at, (float) HydroGeometry.POOL * .72F * wide, .34F * wide * (1 + .25F * sin(age * 1.6F)), t, 1, false, look);
                }
                boolean swell = w.now.life() < 0;
                trip(c, road, far, length, wide, (float) (swell ? HydroGeometry.SWELL_WIDTH : HydroGeometry.RUN_WIDTH) * 2 * wide, swell, false, t, look);
            }
            case WAVE, CLIMB -> {
                List<Vec3> road = w.now.road();
                boolean climb = w.shape == Waters.Shape.CLIMB;
                float h = climb ? (float) HydroGeometry.climb(age) * smooth(0, 5, age) : w.now.life() / 10F * smooth(w.was == Waters.Shape.CLIMB ? -8 : 0, HydroGeometry.WAVE_RISE, age);
                Vec3 p = at;
                if (!climb && road.size() > 1) {
                    double length = HydroGeometry.length(road), far = HydroGeometry.waveFront(age, length);
                    p = HydroGeometry.along(road, far); d = flat(HydroGeometry.along(road, far + .5).subtract(HydroGeometry.along(road, Math.max(0, far - .5))));
                    h *= 1 - .35F * (float) smooth((float) length - 2, (float) length, (float) far);
                    way(c, road, Math.max(0, far - 16), Math.max(0, far - h * .6), h * .55F, .4F, 0);
                }
                float across = 2 * (float) HydroGeometry.waveHalf(climb ? h : w.now.life() / 10.0, Math.round(size));
                wave(c, p, d, h, across, t * 1.3F, climb ? .15F + .1F * sin(t * .2F) : .55F + .45F * smooth(0, 10, age), true, look);
            }
            case WALL -> { float in = smooth(0, 5, age) * (1 - smooth(w.now.life() - 6, w.now.life(), age)); wall(c, at, d, 6 * Math.max(.8F, wide), 3.1F * in, t, false, look); }
            case ARMS -> {
                float in = smooth(0, 6, age) * (1 - smooth(w.now.life() - 6, w.now.life(), age));
                mound(c, at, .95F * wide, .5F * wide, t, .7F, false, look);
                for (int i = 0; i < 8; i++) { float g = i / 8F * TWO_PI + .3F * sin(t * .05F); curl(c, at.add(cos(g) * .5 * wide, .25, sin(g) * .5 * wide), g, (2.5F + .4F * sin(i * 2.1F)) * in * (.8F + .2F * wide), t + i * 9, i, .2F * (.7F + .3F * wide), look); }
            }
            case WHIRL -> whirl(c, at, 7 * Math.max(.8F, wide) * smooth(0, 12, age) * (1 - smooth(w.now.life() - 6, w.now.life() + 1, age)) * (w.now.life() <= 60 ? .3F : 1), t * 1.3F, .4F, false, look);
            case POOL -> whirl(c, at, 3.5F * Math.max(.8F, wide) * smooth(0, 10, age) * (1 - smooth(w.now.life() - 8, w.now.life() + 1, age)), t * .3F, .06F, true, new Look(mix(DEEP, WATER, .5F), mix(WATER, PALE, .35F), .8F));
            case GUEST -> { if (c.level.getEntity(w.now.guest()) instanceof LivingEntity g) belt(c, waist(g.getPosition(c.partial), g), g.getBbWidth() * .5F + .22F, t, smooth(0, 8, age), 1, .09F, false, look); }
            case FROZEN -> {
                boolean tall = to.distanceToSqr(at) > 2;
                // Ice has no time in it: the water's shape, stopped.
                if (tall && w.was == com.jayptucker.heroesevolved.hydro.Waters.Shape.WALL) wall(c, at, d, 6 * Math.max(.8F, wide), 3.1F, w.owner, true, Look.ICE);
                else if (tall) wave(c, at, d, 2.6F, 5, w.owner, .9F, false, Look.ICE); else mound(c, at, 1.05F * wide, .5F * wide, w.owner, 0, false, Look.ICE);
            }
            default -> { }
        }
    }

    /** Eight of them round whoever wears it, and a skin of it low on the body. */
    private static void worn(Canvas c, Vec3 feet, Player p, float k, float t, boolean self, Look look) {
        float yaw = lerp(c.partial, p.yBodyRotO, p.yBodyRot) * DEG_TO_RAD;
        if (!self) mound(c, feet, .62F * k, .55F * k, t, .4F, false, look.fade(.9F));
        for (int i = 0; i < 8; i++) {
            float g = yaw + (i + .5F) / 8 * TWO_PI + .15F * sin(t * .06F + i);
            Vec3 root = feet.add(cos(g) * .38, .55 + .25 * (i % 2), sin(g) * .38);
            curl(c, root, g, (1.9F + .35F * sin(i * 1.9F)) * k, t + i * 11, i, .14F, look);
        }
    }

    /** Running on eight of them: each foot is put down, stays there while the body goes on, and is lifted over. */
    private static void legs(Canvas c, Vec3 feet, Player p, float k, float t, Look look) {
        Vec3 travel = feet.subtract(new Vec3(p.xo, p.yo, p.zo)).multiply(1, 0, 1), go = flat(Vec3.directionFromRotation(0, p.yBodyRot));
        float run = p.walkAnimation.position(c.partial) * .55F, moving = Math.min(1, p.walkAnimation.speed(c.partial) * 1.5F);
        for (int i = 0; i < 8; i++) {
            float side = i % 2 == 0 ? 1 : -1, row = (i / 2 - 1.5F), step = frac(run / TWO_PI + (i % 4 < 2 ? 0 : .5F) + i * .06F);
            Vec3 s = new Vec3(-go.z, 0, go.x).scale(side), hip = feet.add(s.scale(.24)).add(go.scale(row * .12)).add(0, .72, 0);
            float swing = moving * (step < .5F ? .5F - step * 2 : -1.5F + step * 2), lift = step < .5F ? 0 : sin((step - .5F) * TWO_PI) * .45F * moving;
            Vec3 foot = on(c, feet.add(s.scale(1.25 + .18 * Math.abs(row))).add(go.scale(row * .75 + swing * .85))).add(0, lift, 0);
            if (feet.y - foot.y > 3) foot = new Vec3(foot.x, feet.y - 1.4, foot.z);
            arm(c, hip, hip.lerp(foot, k), t + i * 5, .12F, s.scale(.35).add(0, .75, 0), .7F, 0, look);
            if (lift < .02F && moving > .2F && step < .12F) edge(c, foot, .3F, .05F, .7F);
        }
        rope(c, line(14, u -> { float g = u * TWO_PI * 1.05F + t * .1F; return feet.add(cos(g) * .36, .72 + .04 * sin(g * 2), sin(g) * .36); }), u -> .11F * k, t, 0, look);
        if (travel.lengthSqr() > .3) drops(c, feet, t % 8, 3, .1F, (int) (t / 8), 1, Vec3.ZERO, 8, 1);
    }

    /** The crest stands just behind their heels and they ride its face. */
    private static void ridden(Canvas c, Vec3 feet, Player p, float k, float t, Look look) {
        Vec3 travel = feet.subtract(new Vec3(p.xo, p.yo, p.zo)).multiply(1, 0, 1), d = travel.lengthSqr() > 1e-3 ? flat(travel) : flat(Vec3.directionFromRotation(0, p.yBodyRot));
        wave(c, feet.subtract(d.scale(.85)).add(0, -.1, 0), d, 1.7F * k, 3.4F, t * 1.6F, .45F, true, look);
        Vec3 s = new Vec3(-d.z, 0, d.x);
        foam(c, line(10, u -> feet.add(s.scale((u - .5) * 2.4)).add(d.scale(.45 - 1.6 * (u - .5) * (u - .5))).add(0, .07 + .05 * sin(t * .5F + u * 9), 0)), .2F, .85F * k);
        for (int i = 0; i < 4; i++) wet(c, feet.subtract(d.scale(1.6 + i * 1.3)), 1.1F, .3F * k * (1 - i * .2F));
    }

    private static Vec3 flat(Vec3 v) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-5 ? new Vec3(0, 0, 1) : f.normalize(); }
    private static Vec3 hand(Canvas c, Player owner, boolean main) { return HydroArt.hand(c, owner, main); }
    static boolean right(Player p) { return p.getMainArm() == HumanoidArm.RIGHT; }
}
