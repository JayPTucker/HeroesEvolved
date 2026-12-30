package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.flight.FlightGeometry;
import com.jayptucker.heroesevolved.flight.Height;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.render.FlightPoseRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Flight, drawn by five rules. The air only moves because somebody went through it. Three colours that always mean the same: slate is
 * height, saved; late sun is speed, about to be spent; cloud is air pushed out of the way. Long lines that bend, and nothing has a
 * corner. The ribbons are where the boots have been ({@link FlightContrails}), so they're as long as somebody is fast. And every blow is
 * seen coming. The older pieces (booms, the Microburst, Windbreak and the ultimates) are {@link FlightArt}'s.
 */
public final class WindArt {
    static final float[] CLOUD = rgb(0xF4F1EA), SLATE = rgb(0x7F93AD), SUN = rgb(0xF2B84B), SHADE = rgb(0x6C7480), HOT = rgb(0xFFE3A6);
    private WindArt() {}

    /** Slate, through to gold: how much of their best speed somebody has. */
    static float[] pace(float swift) { return mix(SLATE, SUN, smooth(.15F, .85F, swift)); }
    private static float light(Canvas c) { return Mth.lerp(c.daylight, .6F, .35F); }

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), way = a.target().subtract(at);
        double length = way.length();
        way = length < 1e-3 ? UP : way.scale(1 / length);
        float s = a.scale();
        switch (a.piece()) {
            case FLIGHT_BLOW -> blow(c, at, way, s, t, a.seed());
            case FLIGHT_GUST -> gust(c, at, way, s, t, a.seed());
            case FLIGHT_SHOVE -> { Entity body = a.bound(c); shove(c, body == null ? at : at.add(body.getPosition(c.partial).subtract(at)).add(0, 1, 0), way, (float) length, s, t, a.seed()); }
            case FLIGHT_BOOM -> { Entity body = a.bound(c); boom(c, body == null ? at : body.getPosition(c.partial).add(0, .9, 0), way, s, t); }
            case FLIGHT_MARK -> marked(c, a, at, s, t);
            case FLIGHT_LANDING -> { gust(c, at, UP, s * 1.5F, t, a.seed()); landing(c, at, s, t, a.seed()); }
            case FLIGHT_SNATCH -> snatch(c, at, a.target(), s, t);
            case FLIGHT_STILL -> still(c, at, (float) length, s, t);
            case FLIGHT_WARM -> warm(c, at, (float) length, s, t, a.piece().ticks);
            case FLIGHT_LINE -> flown(c, at, a.target(), t, a.piece().ticks, a.seed());
            case FLIGHT_FIRE -> burning(c, at, (float) length, s, t);
            default -> {}
        }
    }

    // ---- Shared strokes
    /** A long bent line of air: soft, with a shade under it so it reads on a bright sky, and a bright core in the glow. */
    private static void stroke(Canvas c, Vec3[] points, float width, float[] color, float a) {
        if (a < .004F) return;
        int n = points.length;
        float[] w = new float[n], k = new float[n], under = new float[n], wide = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (float) (n - 1), swell = Mth.sin((float) Math.PI * (.06F + .9F * u));
            w[i] = width * (.25F + .75F * swell) * (c.glow() ? .4F : 1); k[i] = a * swell * (c.glow() ? light(c) * .9F : .8F);
            wide[i] = w[i] * 1.9F; under[i] = k[i] * .22F;
        }
        if (c.soft()) c.ribbon(points, wide, SHADE, under);
        c.ribbon(points, w, c.glow() ? mix(color, HOT, color == CLOUD ? 0 : .3F) : color, k);
    }
    private static Vec3[] frame(Vec3 axis) {
        Vec3 u = Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0).cross(axis) : UP.cross(axis);
        u = u.normalize();
        return new Vec3[]{u, axis.cross(u).normalize()};
    }
    private static Vec3 out(Vec3[] f, float angle) { return f[0].scale(Mth.cos(angle)).add(f[1].scale(Mth.sin(angle))); }
    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }

    /** Gold, spent all at once, in lines that bend away from where it landed. */
    private static void blow(Canvas c, Vec3 at, Vec3 way, float s, float t, int seed) {
        float k = ease(t / 9), a = 1 - smooth(4, 14, t), size = .8F + .75F * s;
        if (a <= 0) return;
        Vec3[] f = frame(way);
        if (c.glow()) c.glow(at, .9F * size * (1 - .5F * k), HOT, .5F * (1 - smooth(0, 6, t)));
        TowArt.torn(c, at.add(way.scale(.25 * k)), way, size * (.2F + .8F * k), .05F + .05F * s, c.glow() ? HOT : SUN, a * (c.glow() ? light(c) : .75F), seed);
        int n = 6 + Math.round(4 * s);
        for (int i = 0; i < n; i++) {
            float g = (i + .7F * hash(seed, i)) * TWO_PI / n, far = size * (1.3F + .9F * hash(seed, i + 20));
            Vec3 o = out(f, g), turn = out(f, g + 1.3F);
            Vec3[] p = new Vec3[7];
            for (int j = 0; j < 7; j++) { float u = k * (.25F + .75F * j / 6F); p[j] = at.add(o.scale(far * u)).add(way.scale(far * u * u * .9)).add(turn.scale(far * u * u * .35)); }
            stroke(c, p, .07F + .04F * s, i % 3 == 0 ? CLOUD : SUN, a);
        }
    }
    /** Air pushed out of the way, going outward along the ground: long bent lines, and a low skirt of it. */
    static void gust(Canvas c, Vec3 at, Vec3 up, float r, float t, int seed) {
        float k = ease(t / 13), a = 1 - smooth(7, 18, t);
        if (a <= 0) return;
        Vec3[] f = frame(up);
        int n = r > 5 ? 16 : 10;
        for (int i = 0; i < n; i++) {
            float g = (i + hash(seed, i) * .7F) * TWO_PI / n, bend = (.5F + .3F * hash(seed, i + 9)) * (i % 2 == 0 ? 1 : .8F), far = r * k * (.82F + .25F * hash(seed, i + 30));
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F, q = far * (.55F + .45F * u); p[j] = at.add(out(f, g + bend * u).scale(q)).add(up.scale(.12 + .5 * (1 - k) * u + .3 * u * u * Math.min(1, r / 4))); }
            stroke(c, p, .09F + .02F * Math.min(4, r), CLOUD, a * .85F);
        }
        if (c.soft()) {
            c.ring(at.add(up.scale(.05)), up, r * k, .3F + .08F * r * (1 - k), 0, TWO_PI, CLOUD, .3F * a);
            // Not in their own eyes.
            float eyes = smooth(1.2F, 4, (float) c.camera().distanceTo(at) - r * k * .4F);
            for (int i = 0; i < n; i++) {
                float g = (i + hash(seed, i + 50)) * TWO_PI / n, w = .22F + .1F * Math.min(4, r) * k;
                c.cloud(at.add(out(f, g).scale(r * k * .95F)).add(up.scale(w * .5)), w * 1.4F, w * .7F, w * 1.4F, i, g, .3F * a * eyes, Shades.smoke(c, CLOUD, 0));
            }
        }
    }
    /** Air going along a line: bent fronts, one behind another, and the lines it drags. */
    private static void shove(Canvas c, Vec3 at, Vec3 way, float length, float r, float t, int seed) {
        Vec3[] f = frame(way);
        float life = 16;
        for (int j = 0; j < 4; j++) {
            float u = (t - j * 1.6F) / (life - 5);
            if (u <= 0 || u >= 1) continue;
            float d = length * ease(u), a = Mth.sin((float) Math.PI * u) * (1 - .16F * j), q = r * (.45F + .6F * u);
            // Bowed: the middle of it is ahead.
            for (int arm = 0; arm < 4; arm++) {
                float g = arm * TWO_PI / 4 + j * .5F + hash(seed, j) * 3;
                Vec3 o = out(f, g);
                Vec3[] p = new Vec3[9];
                for (int i = 0; i < 9; i++) { float v = i / 4F - 1; p[i] = at.add(way.scale(d - q * .8 * v * v)).add(o.scale(q * v)); }
                stroke(c, p, .06F + .05F * r, CLOUD, a * .75F);
            }
        }
        float a = 1 - smooth(6, life, t), run = ease(t / 10);
        for (int i = 0; i < 6; i++) {
            float g = (i + hash(seed, i + 5)) * TWO_PI / 6, q = r * (.4F + .6F * hash(seed, i + 12));
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F, d = length * run * (.35F + .65F * u); p[j] = at.add(way.scale(d)).add(out(f, g + u * .9F).scale(q * (.7F + .5F * u))); }
            stroke(c, p, .07F, i % 3 == 0 ? pace(.9F) : CLOUD, a * .6F);
        }
    }
    /** A disc of cloud square across the way they were going. */
    private static void boom(Canvas c, Vec3 at, Vec3 way, float r, float t) {
        float k = ease(t / 12), a = 1 - smooth(5, 20, t), clear = smooth(.9F, 2.4F, (float) c.camera().distanceTo(at)) * .75F + .25F;
        Vec3 back = at.subtract(way.scale(k * r * .6));
        float g = c.glow() ? light(c) : .8F;
        c.ring(back, way, r * k * 1.3F, .06F + .12F * r * (1 - k * .6F), 0, TWO_PI, CLOUD, a * g * clear);
        c.ring(back.subtract(way.scale(.35 * r * k)), way, r * k, .05F + .05F * r, 0, TWO_PI, c.glow() ? HOT : SUN, a * g * .8F * clear);
        if (c.soft()) c.disc(back, way, r * k * 1.25F, CLOUD, .02F * a, .22F * a * clear);
    }
    /** The latest ring of each flyer's (its seed says whose), and where the one before it was. */
    private record Mark(Active now, Vec3 was, float since) {}
    private static final java.util.Map<Integer, Mark> MARKS = new java.util.HashMap<>();
    private static void marked(Canvas c, Active a, Vec3 at, float r, float t) {
        float life = a.piece().ticks;
        if (a.seed() >= 0) { mark(c, at, r, t, life, smooth(0, 4, t)); return; }
        Mark m = MARKS.get(a.seed());
        if (m == null || m.now != a && t <= m.since) {
            // It slides over from the last one, if that was near, and doesn't fade in again.
            boolean near = m != null && m.now.origin().distanceTo(at) < 12;
            MARKS.put(a.seed(), m = new Mark(a, near ? m.now.origin() : null, t));
        }
        if (m.now != a) return;
        if (t > life - 1) MARKS.remove(a.seed()); else if (t > m.since) MARKS.put(a.seed(), m = new Mark(a, m.was, t));
        mark(c, m.was == null ? at : m.was.lerp(at, Mth.clamp(t / 4, 0, 1)), r, t, 14, m.was == null ? smooth(0, 4, t) : 1);
    }
    /** Where they'll come down: a ring that closes as they do. */
    private static void mark(Canvas c, Vec3 at, float r, float t, float life, float in) {
        float a = in * (1 - smooth(life - 8, life, t)), g = c.glow() ? light(c) : .85F, turn = t * .06F;
        c.ring(at, UP, r, .07F, 0, TWO_PI, SLATE, a * g);
        c.ring(at.add(0, .02, 0), UP, r * .84F, .05F, turn, turn + 1.9F, SUN, a * g * .9F);
        c.ring(at.add(0, .02, 0), UP, r * .84F, .05F, turn + (float) Math.PI, turn + (float) Math.PI + 1.9F, SUN, a * g * .9F);
        if (c.soft()) c.disc(at, UP, r, SUN, 0, .12F * a);
    }
    /** All of it, into the floor. */
    private static void landing(Canvas c, Vec3 at, float r, float t, int seed) {
        float k = ease(t / 8), a = 1 - smooth(8, 26, t);
        TowArt.torn(c, at.add(0, .06, 0), UP, r * k, .12F + .1F * (1 - k), c.glow() ? HOT : SUN, a * (c.glow() ? light(c) : .85F), seed);
        if (c.glow()) c.glow(at.add(0, .4, 0), r * .9F, HOT, .5F * (1 - smooth(0, 7, t)));
        // Lines thrown up off it, bending over at the top.
        int n = 10 + Math.round(r * 1.5F);
        for (int i = 0; i < n; i++) {
            float g = (i + hash(seed, i) * .8F) * TWO_PI / n, far = r * (.75F + .4F * hash(seed, i + 40)), high = (1.1F + 1.6F * hash(seed, i + 60)) * (.6F + .15F * r);
            Vec3 o = new Vec3(Mth.cos(g), 0, Mth.sin(g));
            Vec3[] p = new Vec3[8];
            for (int j = 0; j < 8; j++) { float u = k * j / 7F; p[j] = at.add(o.scale(far * (.35F + .75F * u))).add(0, high * Mth.sin(u * 2.1F) * (1 - .4F * smooth(8, 24, t)), 0); }
            stroke(c, p, .08F + .02F * r, i % 3 == 0 ? CLOUD : SUN, a * .8F);
        }
    }
    /** A hand closing on somebody: three lines drawn in tight. */
    private static void snatch(Canvas c, Vec3 at, Vec3 to, float s, float t) {
        float a = 1 - smooth(5, 12, t), k = ease(t / 6);
        for (int i = 0; i < 3; i++) {
            Vec3[] p = new Vec3[12];
            for (int j = 0; j < 12; j++) { float u = j / 11F, g = i * TWO_PI / 3 + u * 4 + t * .35F, r = s * (1.5F - 1.1F * k) * (.4F + .6F * u); p[j] = at.lerp(to, u * k).add(Mth.cos(g) * r, ((i - 1) * .35 * (1 - .4 * k) + .3 * Mth.sin(g * .5F)) * s, Mth.sin(g) * r); }
            stroke(c, p, .08F, i == 0 ? SUN : CLOUD, a);
        }
    }
    /** Air that isn't moving: slow level bands in slate, one over another, and nothing going up or down. */
    private static void still(Canvas c, Vec3 at, float high, float r, float t) {
        float a = fade(t, 24, 6, 8);
        int n = Math.max(4, Math.round(high / 1.6F));
        float time = c.time();
        for (int i = 0; i < n; i++) {
            float y = high * (i + .3F) / n, g = i * 2.4F + time * .012F * (i % 2 == 0 ? 1 : -1), q = r * (.86F + .12F * hash(i, 3));
            for (int half = 0; half < 2; half++) {
                Vec3[] p = new Vec3[14];
                for (int j = 0; j < 14; j++) { float w = g + half * (float) Math.PI + j / 13F * 2.2F; p[j] = at.add(Mth.cos(w) * q, y + .08 * Mth.sin(w * 3 + i), Mth.sin(w) * q); }
                stroke(c, p, .09F, SLATE, a * .65F);
            }
        }
        if (c.soft()) c.tube(at, r * .96F, high, SLATE, .1F * a, .02F * a, (u, v) -> 1, 0);
        c.ring(at.add(0, .06, 0), UP, r, .08F, 0, TWO_PI, SLATE, a * (c.glow() ? light(c) * .7F : .7F));
    }
    /** Warm air going up, in slate, because it's height. */
    private static void warm(Canvas c, Vec3 at, float high, float r, float t, float life) {
        float a = fade(t, life, 5, 6), time = c.time();
        for (int i = 0; i < 12; i++) {
            float u = (time * .014F + hash(i, 1)) % 1, g = i * 2.1F, q = r * (.3F + .7F * hash(i, 2));
            Vec3[] p = new Vec3[9];
            for (int j = 0; j < 9; j++) { float v = u * high + j * .28F, w = g + v * .22F; p[j] = at.add(Mth.cos(w) * q + .12 * Mth.sin(v * 2 + time * .1F), v, Mth.sin(w) * q); }
            stroke(c, p, .08F, i % 4 == 0 ? SUN : SLATE, a * Mth.sin((float) Math.PI * u) * .55F);
        }
        c.ring(at.add(0, .08, 0), UP, r, .05F, 0, TWO_PI, SLATE, a * .5F * (c.glow() ? light(c) : 1));
    }
    /** The line they've just flown. It's still going. */
    private static void flown(Canvas c, Vec3 from, Vec3 to, float t, float life, int seed) {
        float a = fade(t, life, 6, 24), time = c.time();
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() < 1e-3) return;
        Vec3 n = way.normalize();
        Vec3[] f = frame(n);
        for (int i = 0; i < 3; i++) {
            float g = i * TWO_PI / 3;
            Vec3[] p = new Vec3[8];
            for (int j = 0; j < 8; j++) { float u = -.15F + 1.3F * j / 7F; p[j] = from.add(way.scale(u)).add(out(f, g + time * .12F).scale(.55)); }
            stroke(c, p, .08F, i == 0 ? SUN : CLOUD, a * .45F);
        }
        // Something bright running along it, so everybody can see which way it goes.
        float u = (time * .09F + seed % 5 * .2F) % 1;
        if (c.glow()) c.line(from.add(way.scale(Math.max(0, u - .4))), from.add(way.scale(u)), .07F, HOT, 0, .6F * a * light(c));
    }
    /** What it went through is in it now. */
    private static void burning(Canvas c, Vec3 at, float high, float r, float t) {
        float a = fade(t, 10, 2, 4), time = c.time();
        float[] fire = rgb(0xFF8A2E);
        for (int i = 0; i < 7; i++) {
            Vec3[] p = new Vec3[12];
            for (int j = 0; j < 12; j++) { float u = j / 11F, g = i * TWO_PI / 7 - time * .42F + u * 5, q = r * (.3F + .8F * u); p[j] = at.add(Mth.cos(g) * q, high * u, Mth.sin(g) * q); }
            stroke(c, p, .13F, i % 2 == 0 ? fire : SUN, a);
        }
        if (c.glow()) c.glow(at.add(0, high * .3, 0), r * 1.4F, fire, .22F * a);
    }

    // ---- The flyer's own: the slate line
    /** The height they've got, hanging from their boots to the ground: slate, turning to gold from the top as they come down it. */
    static void drawLive(Canvas c) {
        if (c.solid()) return;
        Player p = Minecraft.getInstance().player;
        if (p == null || p.onGround() || p.isSpectator()) return;
        int id = p.getId();
        var held = ClientReserves.get(id, "flight");
        if (held == null || !ClientFlightVisualState.isFlightEnabled(id) || ClientFlightVisualState.isPyroFlight(id) || held.flag(Height.HANGING) || held.flag(Height.OUT)) return;
        Vec3 at = p.getPosition(c.partial).add(0, .1, 0);
        var frame = FlightPoseRenderer.frame(p, c.partial);
        if (frame != null) at = p.getPosition(c.partial).add(frame.carryPosition(new Vec3(0, .05, 0), frame.yaw()));
        HitResult hit = c.level.clip(new ClipContext(at, at.add(0, -FlightGeometry.LINE, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (hit.getType() == HitResult.Type.MISS) return;
        Vec3 g = hit.getLocation().add(0, .05, 0);
        float high = (float) (at.y - g.y), a = smooth(1.4F, 3, high) * .8F, k = c.glow() ? light(c) * .7F : 1;
        if (a <= 0) return;
        float swift = Mth.clamp(held.shown / (float) FlightGeometry.FULL, 0, 1), near = smooth(.5F, 2.2F, (float) c.camera().distanceTo(at));
        // As much of it is gold as they've fallen.
        Vec3 turn = at.lerp(g, Math.min(.9, swift * .6));
        if (swift > .02F) c.line(at, turn, .05F, SUN, a * k * near, a * k);
        c.line(turn, g, .045F, SLATE, a * k * (swift > .02F ? 1 : near), a * k * .85F);
        float r = .45F + .03F * high;
        c.ring(g, UP, r, .05F + .01F * r, 0, TWO_PI, held.flag(Height.LOADED) || swift > .8F ? SUN : SLATE, a * k);
        if (held.flag(Height.LOADED)) c.ring(g, UP, r * 1.4F, .04F, 0, TWO_PI, SUN, a * k * .7F);
    }
}
