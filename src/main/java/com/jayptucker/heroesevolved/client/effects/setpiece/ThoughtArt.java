package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientMinds;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.network.MindsPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.telepathy.ThoughtKind;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Telepathy, drawn by six rules. A thought is a small moving picture over the head it's in: if you can see it, somebody's thinking it.
 * Three colours that always mean the same: lilac is a thought in somebody's head, night (a violet that's nearly black) is a mind with
 * nothing in it, and lamplight is one you're carrying. A mind has one at a time. Dots along the ground run to whoever it's about. No
 * beams, no brains, no purple smoke. And what isn't being thought isn't drawn. What's in which head comes from {@link ClientMinds}, what
 * they're carrying from {@link ClientReserves}; the voices, the strings and the older skills are still {@link TelepathyArt}'s.
 */
public final class ThoughtArt {
    static final float[] LILAC = rgb(0xB7A2F2), NIGHT = rgb(0x1C1340), LAMP = rgb(0xFFDC9C), PALE = rgb(0xE9E2FF), WARN = rgb(0xFF8F86), WHITE = {1, 1, 1};
    private static final float[] DIM = mix(NIGHT, LILAC, .62F);
    private static final String POWER = "telepathy";
    /** How far off the pictures are still drawn, and the dots under them. */
    private static final double FAR = 72, DOTS = 26;
    private ThoughtArt() {}

    static boolean live() { return !ClientMinds.all().isEmpty() || ClientMinds.picture() != null || ClientReserves.any(POWER); }
    private static float light(Canvas c) { return Mth.lerp(c.daylight, 1, .4F); }
    private static float ease(float k) { k = clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static float near(Canvas c, Vec3 p) { return yours ? 1 : smooth(.35F, 1.1F, (float) c.camera().distanceTo(p)); }
    /** Drawing one that's in your own eyes: square to the view, and never faded for being close. */
    private static boolean yours;
    /** How close those are. Nothing gets between you and what you're thinking, so it's nearer than anybody can stand. */
    private static final double MINE = .3;

    // ------------------------------------------------------------------
    // The pictures
    // ------------------------------------------------------------------
    /** One stroke of a picture: points across it, -1 to 1, and how thick. */
    private record Stroke(float w, float[] xy) {}
    private static Stroke arc(float x, float y, float r, float from, float to, int m, float squash, float w) {
        float[] p = new float[(m + 1) * 2];
        for (int i = 0; i <= m; i++) { float g = from + (to - from) * i / m; p[i * 2] = x + cos(g) * r; p[i * 2 + 1] = y + sin(g) * r * squash; }
        return new Stroke(w, p);
    }
    private static Stroke line(float w, float... xy) { return new Stroke(w, xy); }
    private static Stroke teeth(float y, float h, int up, float w) {
        float[] p = new float[18];
        for (int i = 0; i < 9; i++) { p[i * 2] = -.52F + 1.04F * i / 8; p[i * 2 + 1] = y + (i % 2 == 1 ? h * up : 0); }
        return new Stroke(w, p);
    }
    private static Stroke leg(float s) {
        float a = .95F * sin(s), b = a - .55F - .55F * cos(s), kx = .05F + .32F * sin(a), ky = .1F - .32F * cos(a);
        return line(.12F, .05F, .1F, kx, ky, kx + .32F * sin(b), ky - .32F * cos(b));
    }
    /** What each kind of thought looks like, {@code t} ticks into thinking it. */
    private static List<Stroke> picture(ThoughtKind kind, float t) {
        List<Stroke> out = new ArrayList<>(8);
        switch (kind) {
            case GET_THEM -> {
                float o = .1F + .2F * abs(sin(t * .16F));
                out.add(teeth(o, .26F, -1, .1F)); out.add(teeth(-o - .02F, .26F, 1, .1F));
                out.add(arc(0, o, .52F, .12F, PI - .12F, 10, .55F, .07F)); out.add(arc(0, -o - .02F, .52F, PI + .12F, TWO_PI - .12F, 10, .55F, .07F));
            }
            case RUN -> {
                float s = t * .42F;
                out.add(leg(s)); out.add(leg(s + PI));
                out.add(line(.17F, .05F, .1F, .17F, .42F)); out.add(arc(.27F, .6F, .05F, 0, TWO_PI, 8, 1, .15F));
                out.add(line(.05F, -.62F, .35F, -.3F, .35F)); out.add(line(.05F, -.68F, .1F, -.4F, .1F));
            }
            case HUNGRY -> {
                boolean bitten = floor(t / 16) % 4 > 1;
                out.add(arc(0, -.08F, .42F, bitten ? .75F : PI / 2 - 6.2F, bitten ? TWO_PI - .45F : PI / 2, 20, 1, .1F));
                if (bitten) out.add(line(.08F, .31F, .2F, .16F, .13F, .2F, -.02F, .1F, -.13F, .36F, -.27F));
                out.add(line(.08F, 0, .34F, .05F, .6F)); out.add(arc(.2F, .52F, .13F, PI, .1F, 6, .6F, .09F));
            }
            case WAIT_HERE -> {
                // An eye that isn't going anywhere, and blinks now and then.
                float o = abs(sin(t * .045F)) > .12F ? 1 : .08F;
                out.add(arc(0, -.32F, .66F, .6F, PI - .6F, 12, .95F * o + .02F, .09F)); out.add(arc(0, .32F, .66F, PI + .6F, TWO_PI - .6F, 12, .95F * o + .02F, .09F));
                if (o > .5F) out.add(arc(.12F * sin(t * .05F), 0, .1F, 0, TWO_PI, 8, 1, .17F));
            }
            case WAIT_FOR_ME -> {
                for (int i = 0; i < 4; i++) { float u = (t * .016F + i / 4F) % 1, x = -.6F + 1.2F * u, y = i % 2 == 0 ? -.17F : .17F; out.add(line(.19F * sin(u * PI) + .01F, x - .1F, y, x + .1F, y)); }
            }
            case ANY_SECOND -> {
                float u = (t % 40) / 40, x = .38F - .2F * u, y = .62F - .16F * u;
                out.add(arc(-.08F, -.14F, .2F, 0, TWO_PI, 14, 1, .3F)); out.add(line(.07F, .1F, .16F, .2F, .34F, x, y));
                for (int i = 0; i < 4; i++) { float g = i * PI / 4 + t * .3F; out.add(line(.045F, x - .15F * cos(g), y - .15F * sin(g), x + .15F * cos(g), y + .15F * sin(g))); }
            }
            case TUNE -> {
                float y = .07F * sin(t * .3F);
                out.add(arc(-.28F, -.32F + y, .09F, 0, TWO_PI, 8, 1, .17F)); out.add(arc(.24F, -.22F + y, .09F, 0, TWO_PI, 8, 1, .17F));
                out.add(line(.09F, -.12F, -.3F + y, -.12F, .36F + y, .4F, .48F + y, .4F, -.2F + y));
            }
            case SLEEP -> {
                for (int i = 0; i < 3; i++) { float u = (t * .012F + i / 3F) % 1, s = .1F + .16F * u, x = -.35F + .65F * u, y = -.38F + .8F * u; out.add(line(.085F * sin(u * PI) + .004F, x - s, y + s, x + s, y + s, x - s, y - s, x + s, y - s)); }
            }
            case TROUBLE -> {
                float[] p = new float[34];
                for (int i = 0; i < 17; i++) { float g = i / 16F * TWO_PI + .1F, r = i % 2 == 1 ? .26F : .56F + .05F * sin(t * .5F); p[i * 2] = cos(g) * r; p[i * 2 + 1] = sin(g) * r; }
                out.add(new Stroke(.1F, p));
            }
            case HANDS -> {
                float o = .05F * sin(t * .12F);
                out.add(arc(0, -.26F, .24F, 0, TWO_PI, 14, .9F, .12F));
                for (int i = 0; i < 4; i++) { float x = -.21F + .14F * i, far = i == 0 ? .3F : i == 3 ? .34F : .46F; out.add(line(.11F, x, -.02F, x * (1.3F + o), far + o)); }
                out.add(line(.11F, .24F, -.3F, .5F, -.02F + o));
            }
            case NOTHING -> {}
        }
        return out;
    }
    /** A chest, for where something is. */
    private static List<Stroke> chest() { return List.of(line(.1F, -.48F, -.36F, -.48F, .3F, .48F, .3F, .48F, -.36F, -.48F, -.36F), line(.08F, -.48F, .04F, .48F, .04F), line(.16F, 0, .12F, 0, -.1F)); }

    private static Vec3 toward(Canvas c, Vec3 p) { if (yours) return new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector()).scale(-1); Vec3 d = c.camera().subtract(p); return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize(); }
    /** The plane a picture's drawn on: facing you, and rocking a little, like something on a thread. */
    private record Plane(Vec3 at, Vec3 d, Vec3 u, Vec3 v, float s) {
        Vec3 on(float x, float y, double out) { return at.add(u.scale(x * s)).add(v.scale(y * s)).add(d.scale(out * s)); }
    }
    private static Plane plane(Canvas c, Vec3 p, float s, float rock) {
        Vec3 d = toward(c, p), u = UP.cross(d);
        u = u.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = d.cross(u).normalize();
        Vec3 u2 = u.scale(cos(rock)).add(v.scale(sin(rock)));
        return new Plane(p, d, u2, d.cross(u2).normalize(), s);
    }
    private static void strokes(Canvas c, Plane q, List<Stroke> all, float[] col, float a, float thick) {
        for (Stroke k : all) {
            int n = k.xy.length / 2;
            Vec3[] p = new Vec3[n];
            for (int i = 0; i < n; i++) p[i] = q.on(k.xy[i * 2], k.xy[i * 2 + 1], .06);
            c.ribbon(p, k.w * q.s * thick, col, a, a);
        }
    }
    private static void hoop(Canvas c, Plane q, float r, float w, float from, float to, float[] col, float a, boolean dashed, double out) {
        int n = Math.max(6, (int) (40 * Math.abs(to - from) / TWO_PI));
        Vec3[] p = new Vec3[n + 1]; float[] on = new float[n + 1], wide = new float[n + 1];
        for (int i = 0; i <= n; i++) { float g = from + (to - from) * i / n; p[i] = q.on(cos(g) * r, sin(g) * r, out); on[i] = dashed && i % 4 > 1 ? 0 : a; wide[i] = w * q.s; }
        c.ribbon(p, wide, col, on);
    }
    /**
     * One of them, {@code s} blocks across from the middle. {@code lit}: 1 is all there; less, and the ring round it has run down that far.
     * A mind with nothing in it is {@link ThoughtKind#NOTHING}: a broken ring, and three dots.
     */
    static void thought(Canvas c, Vec3 p, ThoughtKind kind, float a, float t, float s, float[] col, float lit) {
        if (c.solid() || a < .02F || s < .01F) return;
        a *= near(c, p);
        boolean empty = kind == ThoughtKind.NOTHING;
        Plane q = plane(c, p, s, .07F * sin(t * .07F));
        float[] ring = empty ? DIM : col;
        if (c.soft()) {
            // Something seen through a keyhole: darkest at the edge, a little lighter at the back, and a shadow of its own round it.
            c.disc(p, q.d, s * 1.3F, NIGHT, .5F * a, 0);
            c.disc(p, q.d, s, NIGHT, .9F * a, .95F * a);
            c.disc(q.on(-.1F, .12F, .01), q.d, s * .72F, mix(NIGHT, ring, empty ? .1F : .26F), .55F * a, 0);
            if (lit < .995F) hoop(c, q, .96F, .1F, 0, TWO_PI, mix(NIGHT, ring, .4F), a * .8F, empty, .03);
            hoop(c, q, .96F, .13F, PI / 2, PI / 2 + TWO_PI * lit, ring, a, empty, .035);
            if (empty) for (int i = 0; i < 3; i++) c.disc(q.on(-.32F + .32F * i, .04F * sin(t * .2F + i), .05), q.d, .1F * s, PALE, a * clamp(sin(t * .14F - i * .7F) + .7F, .15F, 1), a * .3F);
            else strokes(c, q, picture(kind, t), mix(col, WHITE, .3F), a, 1.35F);
        } else {
            float k = a * light(c);
            if (!empty) { c.glow(p, s * 2.1F, col, .22F * k); strokes(c, q, picture(kind, t), col, .4F * k, .7F); }
            hoop(c, q, .96F, .06F, PI / 2, PI / 2 + TWO_PI * lit, ring, (empty ? .3F : .7F) * k, empty, .04);
        }
    }
    static void thought(Canvas c, Vec3 p, ThoughtKind kind, float a, float t, float s, float[] col) { thought(c, p, kind, a, t, s, col, 1); }
    /** On its way from one place to another, over the top. */
    private static Vec3 flit(Vec3 a, Vec3 b, float u, double high) { u = clamp(u, 0, 1); return a.lerp(b, ease(u) * .5 + u * .5).add(0, high * sin(u * PI), 0); }
    /** Something arriving: a few short strokes off it. */
    private static void bump(Canvas c, Vec3 p, float e, float s, float[] col) {
        if (e < 0 || e > 10 || c.solid()) return;
        Plane q = plane(c, p, s, 0);
        float a = (1 - e / 10) * near(c, p) * (c.soft() ? 1 : light(c));
        for (int i = 0; i < 7; i++) {
            float g = i / 7F * TWO_PI + .3F, r0 = 1.15F + .11F * e, r1 = r0 + .5F * (1 - e / 12);
            c.line(q.on(cos(g) * r0, sin(g) * r0, .05), q.on(cos(g) * r1, sin(g) * r1, .05), (c.soft() ? .09F : .05F) * s, col, a, 0);
        }
    }
    /** Dots along the ground, walking from one place to another. */
    private static void dots(Canvas c, Vec3 a, Vec3 b, float t, float k, float[] col, double most) {
        if (c.solid() || k < .03F) return;
        Vec3 way = b.subtract(a).multiply(1, 0, 1);
        double far = way.length();
        if (far < .9 || far > 64) return;
        way = way.scale(1 / far);
        double end = Math.min(far - .55, most), gap = .42;
        for (int i = 0; i * gap < end; i++) {
            double x = (i + (t * .055) % 1) * gap;
            if (x < .45 || x > end) continue;
            double y = Mth.lerp(x / far, a.y, b.y);
            Vec3 q = new Vec3(a.x + way.x * x, y, a.z + way.z * x);
            q = new Vec3(q.x, TowArt.floor(c, q) + .035, q.z);
            float on = k * (float) Math.min(1, Math.min((x - .45) / .4, (end - x) / (most < far ? 1.2 : .3))) * near(c, q);
            if (c.soft()) { c.disc(q, UP, .13F, NIGHT, .55F * on, 0); c.disc(q.add(0, .005, 0), UP, .075F, mix(col, WHITE, .15F), on, on * .8F); }
            else c.glow(q.add(0, .02, 0), .12F, col, .35F * on * light(c));
        }
        if (most >= far) {
            Vec3 foot = new Vec3(b.x, TowArt.floor(c, b) + .035, b.z);
            if (c.soft()) c.ring(foot, UP, .52F + .04F * sin(t * .2F), .07F, 0, TWO_PI, mix(col, NIGHT, .15F), .8F * k);
            else c.ring(foot, UP, .52F + .04F * sin(t * .2F), .03F, 0, TWO_PI, col, .5F * k * light(c));
        }
    }

    // ------------------------------------------------------------------
    // Live: what's in everybody's head, and what's going round theirs
    // ------------------------------------------------------------------
    static void drawLive(Canvas c) {
        if (c.solid()) return;
        float t = c.time();
        Entity eye = Minecraft.getInstance().getCameraEntity();
        List<ClientMinds.Shown> minds = new ArrayList<>(ClientMinds.all());
        minds.sort(Comparator.comparingDouble(s -> { Entity e = c.level.getEntity(s.id); return e == null ? 0 : -e.distanceToSqr(c.camera()); }));
        for (ClientMinds.Shown s : minds) if (c.level.getEntity(s.id) instanceof LivingEntity body && body != eye && body.isAlive() && body.distanceToSqr(c.camera()) < FAR * FAR) mind(c, s, body, t);
        for (ClientReserves.Held h : ClientReserves.drawn(POWER)) carried(c, h, t);
        ThoughtKind given = ClientMinds.picture();
        if (given != null && eye instanceof LivingEntity me) {
            // Somebody's put it there: large, in front of them, and in the way.
            Vec3 look = me.getViewVector(c.partial);
            thought(c, c.camera().add(look.scale(1.7)).add(0, .03 * sin(t * .1F), 0), given, .85F * ClientMinds.pictured(c.partial), t, .46F, LILAC);
        }
    }
    /** Where the picture over somebody is. */
    private static Vec3 over(Canvas c, Entity body, float t) { return body.getPosition(c.partial).add(0, body.getBbHeight() + .55 + .04 * sin(t * .09F + body.getId()), 0); }
    private static float size(Canvas c, Entity body, Vec3 p) { return .3F * clamp((float) c.camera().distanceTo(p) / 8, 1, 2) * clamp(.75F + body.getBbWidth() * .4F, .8F, 1.5F); }

    private static void mind(Canvas c, ClientMinds.Shown s, LivingEntity body, float t) {
        float on = s.on(c.partial), soon = s.soon(c.partial), age = s.since + c.partial;
        // Somebody's walking it: there's a thought in there, all right, and it isn't its own.
        if (on < .02F || SetPieceClient.on(Piece.TELEPATHY_STRINGS, body.getId())) return;
        Vec3 p = over(c, body, t);
        // Till the one they're being given gets there, it's still the one they had.
        if (s.is(MindsPayload.GIVEN) && age < 9 && coming(c, Piece.MIND_GIVE, s.id, 6) > 0) { thought(c, p, s.before, on, t + body.getId() * 7, size(c, body, p) * (.6F + .4F * on), LILAC); return; }
        float r = size(c, body, p), pop = 1 + .35F * (1 - smooth(0, 6, age)) * (s.is(MindsPayload.GIVEN) || s.is(MindsPayload.EMPTY) ? 1 : 0);
        float[] col = mix(LILAC, WARN, soon);
        if (soon > .02F) p = p.add(plane(c, p, r, 0).u.scale(.08 * r * soon * sin(t * 2.4F)));
        float left = s.left > 0 && s.full > 0 ? clamp((s.left - c.partial) / s.full, 0, 1) : 1;
        thought(c, p, s.kind, on, t + body.getId() * 7, r * pop * (.6F + .4F * on), col, left);
        Plane q = plane(c, p, r, 0);
        float a = on * near(c, p) * (c.soft() ? .9F : .5F * light(c));
        // Read all the way: beads going round the outside of it. Pressed in: a second ring, and it isn't coming off.
        if (s.is(MindsPayload.DEEP)) for (int i = 0; i < 3; i++) { float g = t * .06F + i * TWO_PI / 3; hoop(c, q, 1.2F, .05F, g, g + 1.1F, PALE, a, false, .03); }
        if (s.is(MindsPayload.FIXED)) hoop(c, q, 1.17F, .1F, 0, TWO_PI, LILAC, a, false, .03);
        if (soon > .02F) for (int i = 0; i < 4; i++) { float g = PI / 4 + i * PI / 2; c.line(q.on(cos(g) * 1.2F, sin(g) * 1.2F, .05), q.on(cos(g) * 1.62F, sin(g) * 1.62F, .05), .11F * r, WARN, a * soon, a * soon); }
        if (s.is(MindsPayload.EMPTY) || s.about < 0 || !(c.level.getEntity(s.about) instanceof Entity who) || who == body || body.distanceToSqr(c.camera()) > DOTS * DOTS) return;
        // Given one, you can see the whole way to whoever it's about. Their own's only a few steps of it.
        boolean given = s.is(MindsPayload.GIVEN);
        dots(c, body.getPosition(c.partial), who.getPosition(c.partial), t, on * (given ? 1 : .75F), col, given ? 40 : 1.9);
    }

    private static boolean firstPerson(Entity e) { Minecraft mc = Minecraft.getInstance(); return e == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON && !com.jayptucker.heroesevolved.client.effects.PuppetCamera.active(); }
    /** Only their own side can see what somebody's carrying. */
    private static boolean sees(Entity owner) { Player me = Minecraft.getInstance().player; return owner == me || me != null && (me.isSpectator() || ClientTeam.ally(owner.getUUID()) || owner.isAlliedTo(me)); }

    private static void carried(Canvas c, ClientReserves.Held h, float t) {
        if (!(c.level.getEntity(h.entity) instanceof LivingEntity body) || body.isInvisible() && !firstPerson(body) || !sees(body)) return;
        boolean first = firstPerson(body);
        Vec3 feet = body.getPosition(c.partial);
        int n = Mth.ceil(h.shown - .02F);
        Vec3 look = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90), up = right.cross(look).normalize();
        int coming = coming(c, Piece.MIND_PLUCK, h.entity, 9.5F);
        for (int i = 0; i < n && i < 4; i++) {
            float on = clamp(h.shown - i, 0, 1) * (i < n - coming ? 1 : 0);
            ThoughtKind kind = ThoughtKind.of(h.flags >> 4 * i & 15);
            boolean next = i == n - 1;
            if (kind == ThoughtKind.NOTHING || on < .02F) continue;
            if (first) {
                // Your own: up at the edge of what you can see, the next one to go nearest your hand.
                Vec3 p = c.camera().add(look.scale(1.25)).add(right.scale(.98 + .015 * sin(t * .06F + i))).add(up.scale(.12 + .21 * (n - 1 - i) + .012 * sin(t * .09F + i * 2)));
                small(c, p, kind, on * (next ? 1 : .8F), t + i * 13, (next ? .115F : .085F) * (.5F + .5F * on), LAMP);
            } else {
                float g = t * .045F + i * TWO_PI / Math.max(n, 1), r = .7F + .12F * body.getBbWidth();
                Vec3 p = feet.add(cos(g) * r, body.getBbHeight() * (body.isCrouching() ? .92 : 1.06) + .07 * sin(t * .09F + i * 2), sin(g) * r);
                thought(c, p, kind, on, t + i * 13, .19F * (.5F + .5F * on), LAMP);
            }
        }
        float loud = h.surging() ? .55F : h.spent() ? 1 : 0;
        if (loud <= 0) return;
        // Everybody's at once: in their eyes and all round their head, and none of them theirs.
        int crowd = h.spent() ? 14 : 8;
        for (int i = 0; i < crowd; i++) {
            float life = 16 + 10 * hash(i, 3), at = t + 60 * hash(i, 1), u = at % life / life, seed = floor(at / life) * 31 + i;
            ThoughtKind kind = ThoughtKind.of(1 + floor(hash((int) seed, 5) * 6));
            float a = sin(u * PI) * loud * .8F, g = hash((int) seed, 7) * TWO_PI, y = hash((int) seed, 9);
            if (first) {
                Vec3 p = c.camera().add(look.scale(1.4)).add(right.scale(cos(g) * (.75 + .45 * hash((int) seed, 11)))).add(up.scale(sin(g) * (.42 + .3 * hash((int) seed, 12))));
                small(c, p, kind, a * .7F, t, .07F + .07F * y, LILAC);
            } else thought(c, feet.add(cos(g) * (.7 + .5 * u), body.getBbHeight() * (.8 + .5 * y), sin(g) * (.7 + .5 * u)), kind, a, t, .11F + .07F * y, LILAC);
        }
    }
    /** How many of those are still on their way to {@code entity}. */
    private static int coming(Canvas c, Piece piece, int entity, float lands) {
        int n = 0;
        for (Active a : SetPieceClient.running(piece)) if (a.entity() == entity && a.age(c.partial) < lands) n++;
        return n;
    }
    /** One of your own, in the corner of your eye. */
    private static void small(Canvas c, Vec3 p, ThoughtKind kind, float a, float t, float s, float[] col) {
        yours = true;
        thought(c, c.camera().lerp(p, MINE), kind, a, t, (float) (s * MINE), col);
        yours = false;
    }

    // ------------------------------------------------------------------
    // One after another: what's done with them
    // ------------------------------------------------------------------
    private static ThoughtKind kind(Active a) { return ThoughtKind.of(Math.round(a.scale()) - 1); }
    private static Vec3 head(Canvas c, Active a, Vec3 or) { Entity e = a.bound(c); return e == null ? or : e.getPosition(c.partial).add(0, e.getBbHeight() + .55, 0); }
    /** The hand of whoever's doing it. */
    private static Vec3 hand(Canvas c, Entity e, Vec3 or) { return e instanceof Player p ? TelepathyArt.hand(c, p, .5) : e == null ? or : e.getEyePosition(c.partial).add(0, -.3, 0); }

    static void draw(Canvas c, Active a, float t) {
        float life = a.piece().ticks, clock = c.time();
        if (t < 0 || t > life) return;
        Entity on = a.bound(c);
        switch (a.piece()) {
            case MIND_LOOK -> look(c, head(c, a, a.target()), on, t);
            case MIND_DEEP -> { if (!SetPieceClient.superseded(a, Piece.MIND_DEEP, c.level.getGameTime())) deep(c, head(c, a, a.target()), a.scale(), clock, fade(t, life, 0, 5)); }
            case MIND_PLUCK -> pluck(c, a.origin(), hand(c, on, a.target()), kind(a), t, clock);
            case MIND_GIVE -> {
                Vec3 to = on == null ? a.target() : on.getPosition(c.partial).add(0, on.getBbHeight() + (firstPerson(on) ? -.4 : .35), 0);
                float u = t / 7;
                if (u < 1.15F) thought(c, flit(a.origin(), to, u, .5), kind(a), 1 - smooth(.95F, 1.15F, u), clock, Mth.lerp(clamp(u, 0, 1), .13F, .3F), mix(LAMP, LILAC, smooth(.55F, 1, u)));
                bump(c, to, t - 6.5F, .3F, PALE);
            }
            case MIND_WAKING -> waking(c, a, on, t, life, clock);
            case MIND_AWAKE -> awake(c, a, on, t, life, clock);
            case MIND_RING -> ring(c, a.origin(), a.scale(), t, life, 1);
            case MIND_WAKE -> { Vec3 p = head(c, a, a.origin()); bump(c, p, t, .34F, PALE); if (c.soft()) c.disc(p, toward(c, p), .3F * (1 + .1F * t), NIGHT, .6F * (1 - t / life), 0); }
            case MIND_NOISE -> noise(c, a, t, life, clock);
            case MIND_DROPS -> drops(c, a, t, life, clock);
            case MIND_LYING -> lying(c, a.origin(), kind(a), clock, fade(t, life, 4, 4), 0);
            case MIND_STEPPED -> { Vec3 p = a.origin(); lying(c, p, kind(a), clock, 1 - smooth(5, 12, t), ease(t / 10)); bump(c, p.add(0, 1.3, 0), t - 5, .32F, LAMP); }
            case MIND_PASSES -> { Vec3 to = head(c, a, a.target()); float u = t / 8; if (u < 1.1F) thought(c, flit(a.origin(), to, u, .35), kind(a), 1 - smooth(.95F, 1.1F, u), clock, .2F, LILAC); bump(c, to, t - 7, .24F, PALE); }
            case MIND_WATCH -> watch(c, a, on, t, life);
            case MIND_WAY -> way(c, a, t, life, clock);
            case MIND_TIP -> tip(c, a, on, t, life, clock);
            case MIND_TAP, MIND_PALM, MIND_WRIST, MIND_WORD, MIND_LEAN -> strike(c, a, on, t, life);
            case MIND_COUNTER -> {
                // It stops, halfway through; and then it isn't there.
                Vec3 from = head(c, a, a.origin());
                if (t < 7) { thought(c, from, kind(a), 1, 0, .32F, mix(LILAC, WARN, 1 - t / 7), 1 - t / 7); }
                else pluck(c, from, a.target(), kind(a), t - 7, clock);
            }
            case MIND_STRING -> { if (!SetPieceClient.superseded(a, Piece.MIND_STRING, c.level.getGameTime())) string(c, a, on, clock, fade(t, life, 0, 2)); }
            case MIND_INTO -> { if (on != null && !SetPieceClient.superseded(a, Piece.MIND_INTO, c.level.getGameTime())) into(c, a, on, t, clock, fade(t, life, 0, 3)); }
            case MIND_JOINED -> joined(c, a, on, t, life, clock);
            case MIND_LOST_YOU -> lostYou(c, head(c, a, a.origin()), t, life);
            case TELE_ULT_FEARS -> {
                // Every one of them, given back at once.
                Vec3 to = on == null ? a.target() : on.getPosition(c.partial).add(0, on.getBbHeight() * .8, 0);
                float u = t / 10;
                if (u < 1.05F) thought(c, a.origin().lerp(to, u * u), kind(a), fade(u, 1.05F, .15F, .06F), clock, .4F - .12F * u, mix(LAMP, WARN, u));
                bump(c, to, t - 9.5F, .5F, WARN);
            }
            default -> {}
        }
    }

    /** Two lids opening on what's in there. */
    private static void look(Canvas c, Vec3 p, Entity on, float t) {
        float open = ease(t / 7), a = 1 - smooth(7, 13, t), r = on == null ? .34F : size(c, on, p) * 1.15F;
        if (c.solid() || a <= 0) return;
        Plane q = plane(c, p, r * (1 + .25F * smooth(6, 13, t)), 0);
        for (int side = -1; side <= 1; side += 2) {
            Vec3[] l = new Vec3[15]; float[] w = new float[15], k = new float[15];
            for (int i = 0; i < 15; i++) { float g = PI * i / 14; l[i] = q.on(cos(g) * (1.35F - .3F * open), side * sin(g) * 1.05F * open, .1); w[i] = r * (c.soft() ? .13F : .07F) * (.25F + .75F * sin(g)); k[i] = a * near(c, p) * (c.soft() ? 1 : light(c)); }
            c.ribbon(l, w, c.soft() ? LILAC : PALE, k);
        }
    }
    /** Looking further and further down into it. */
    private static void deep(Canvas c, Vec3 p, float k, float clock, float a) {
        if (c.solid() || a <= 0) return;
        a *= near(c, p) * (c.soft() ? .9F : .6F * light(c));
        Plane q = plane(c, p, .34F + .3F * k, 0);
        if (c.soft()) c.disc(p.subtract(q.d.scale(.05)), q.d, q.s * 1.5F, NIGHT, .75F * a, 0);
        int n = 3 + Math.round(4 * k);
        for (int i = 0; i < n; i++) {
            float u = (i + (clock * .05F) % 1) / n, r = 1.5F - 1.15F * u;
            float turn = clock * .02F * (i % 2 == 0 ? 1 : -1) + i;
            hoop(c, q, r, .05F + .04F * (1 - u), turn, turn + 5.2F, mix(PALE, LILAC, u), a * sin(PI * (.08F + .9F * u)), false, -.5 * u);
        }
    }
    /** Drawn out like a hair off somebody's coat: it comes, and it comes, and then it's come. */
    private static void pluck(Canvas c, Vec3 from, Vec3 to, ThoughtKind kind, float t, float clock) {
        if (c.solid()) return;
        float u = t < 3 ? .12F * ease(t / 3) : .12F + .88F * smooth(3, 10, t), a = 1 - smooth(10.5F, 13.5F, t);
        Vec3 p = flit(from, to, u, .45);
        thought(c, p, kind, a, clock, Mth.lerp(u, .3F, .11F), mix(LILAC, LAMP, smooth(.2F, .8F, u)));
        // What it was hanging by, till it lets go.
        float hold = 1 - smooth(4, 6.5F, t);
        if (hold > .02F) {
            Vec3[] l = new Vec3[9]; float[] w = new float[9], k = new float[9];
            Vec3 end = from.lerp(p, .92);
            for (int i = 0; i < 9; i++) { float v = i / 8F; l[i] = from.lerp(end, v).add(0, -.12 * sin(v * PI) * hold, 0); w[i] = (c.soft() ? .035F : .015F) * (1.4F - v); k[i] = hold * near(c, l[i]) * (c.soft() ? .95F : light(c)); }
            c.ribbon(l, w, LILAC, k);
        }
        if (t > 3 && t < 9 && c.soft()) c.disc(from, toward(c, from), .26F * (1 - (t - 3) / 6), NIGHT, .8F, .2F);
        bump(c, to, t - 9.5F, .12F, LAMP);
    }
    /** Everybody inside it. */
    private static void ring(Canvas c, Vec3 at, float r, float t, float life, float big) {
        if (c.solid()) return;
        float k = ease(t / 7), a = 1 - smooth(9, life, t);
        for (int i = 0; i < 36; i++) {
            float g = i * TWO_PI / 36 + t * .02F;
            Vec3 p = at.add(cos(g) * r * k, 0, sin(g) * r * k);
            p = new Vec3(p.x, TowArt.floor(c, p) + .04, p.z);
            if (c.soft()) { c.disc(p, UP, .17F * big, NIGHT, .5F * a, 0); c.disc(p.add(0, .005, 0), UP, .1F * big, LILAC, a, .8F * a); }
            else c.glow(p, .16F * big, LILAC, .35F * a * light(c));
            // And a little of each comes up off the ground.
            if (i % 2 == 0) { float h = .55F * big * sin(clamp((t - 3 - 4 * hash(i, 2)) / 10, 0, 1) * PI); c.line(p, p.add(0, h, 0), big * (c.soft() ? .035F : .02F), LILAC, .8F * a, 0); }
        }
    }
    // ---- Waking up
    /**
     * Somebody who has never heard anybody else's, and now it's everybody's: they come in from further and further off, more of them each
     * time, and go round and round until there's no more room; and then, at the very end, all of them at once.
     */
    private static void waking(Canvas c, Active a, Entity on, float t, float life, float clock) {
        if (on == null || c.solid()) return;
        boolean own = a.scale() > .9F;
        Vec3 feet = on.getPosition(c.partial), head = feet.add(0, on.getBbHeight() + (firstPerson(on) ? -.2 : .12), 0);
        // Whoever it's for: it runs to them.
        if (!own) dots(c, a.target(), feet, clock, smooth(2, 12, t) * (1 - smooth(life - 4, life, t)), LAMP, 99);
        int n = own ? 24 : 7;
        float in = smooth(life - 7, life, t), room = own ? 1 : .8F;
        for (int i = 0; i < n; i++) {
            float born = (life - 17) * (float) Math.pow(i / (double) n, .6), e = t - born;
            if (e < 0) continue;
            float g = i * 2.4F + (a.seed() & 7), u = clamp(e / 11, 0, 1), far = own ? 6 + 9F * i / n : 3.5F;
            Vec3 from = feet.add(cos(g) * far, .8 + 1.3 * hash(i, 3), sin(g) * far);
            float go = g + .6F + e * (.05F + .035F * hash(i, 5)) * (i % 2 == 0 ? 1 : -1), r = room * (1.15F + .95F * hash(i, 8)) * (1 - in);
            Vec3 round = head.add(cos(go) * r, room * (1.35 * hash(i, 11) - .45) * (1 - in), sin(go) * r);
            if (e < 16) dots(c, from, feet, clock, .8F * smooth(0, 3, e) * (1 - smooth(8, 16, e)), LILAC, far - .7);
            thought(c, flit(from, round, u, 1.1), ThoughtKind.of(1 + i % 10), smooth(0, 3, e), clock, Mth.lerp(u, .15F, own ? .27F : .2F) * (1 - .6F * in), LILAC);
        }
    }
    /** And it's theirs: they go back the other way, lit, into every head there is. */
    private static void awake(Canvas c, Active a, Entity on, float t, float life, float clock) {
        Vec3 at = on == null ? a.origin() : on.getPosition(c.partial), head = at.add(0, on == null ? 1.9 : on.getBbHeight() + .12, 0);
        ring(c, at, a.scale(), t, life, 1.9F);
        if (c.solid()) return;
        Entity eye = Minecraft.getInstance().getCameraEntity();
        List<LivingEntity> minds = c.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(a.scale(), 6, a.scale()), e -> e != on && e.isAlive() && (e != eye || !yours));
        minds.sort(Comparator.comparingInt(Entity::getId));
        int n = Math.max(14, Math.min(20, minds.size() + 6));
        // As large as they need to be to be read from where the view's gone to.
        float big = clamp((float) c.camera().distanceTo(head) / 7, 1, 2.4F);
        bump(c, head, t, .6F * big, LAMP);
        for (int i = 0; i < n; i++) {
            float u = (t - .3F * i) / 12;
            if (u <= 0) continue;
            LivingEntity to = i < minds.size() ? minds.get(i) : null;
            float g = i * 2.4F, far = a.scale() * (.45F + .4F * hash(i, 21));
            Vec3 end = to != null ? to.getPosition(c.partial).add(0, to.getBbHeight() + .6, 0) : head.add(cos(g) * far, 1.6 * hash(i, 22) - .7, sin(g) * far);
            float k = Math.min(1, u);
            thought(c, flit(head, end, k, 1.5), ThoughtKind.of(1 + i % 10), to != null ? 1 - smooth(life - 9, life, t) : 1 - smooth(1, 1.7F, u), clock, big * Mth.lerp(k, .16F, to != null ? .36F : .3F), mix(LAMP, LILAC, to == null ? smooth(.6F, 1, u) : 0));
            if (to != null) bump(c, end, t - .3F * i - 12, .36F * big, PALE);
        }
    }
    /** All of it let go, all at once. */
    private static void noise(Canvas c, Active a, float t, float life, float clock) {
        if (c.solid()) return;
        Entity on = a.bound(c);
        Vec3 p = on == null ? a.origin() : on.getEyePosition(c.partial);
        float k = ease(t / 18), f = 1 - smooth(14, life, t);
        for (int i = 0; i < 13; i++) {
            float g = i * 2.4F, y = 1 - 2 * (i + .5F) / 13, r = Mth.sqrt(1 - y * y), far = (1.1F + 2.4F * hash(a.seed(), i)) * k;
            thought(c, p.add(cos(g) * r * far, y * far * .7 + .3 * k, sin(g) * r * far), ThoughtKind.of(1 + i % 6), f, clock + i * 9, .14F + .12F * hash(a.seed(), i + 20), LILAC);
        }
        for (int i = 0; i < 3; i++) {
            float e = t - i * 4;
            if (e < 0 || e > 16) continue;
            Plane q = plane(c, p, .4F + .3F * e, i);
            hoop(c, q, 1, .05F, 0, TWO_PI, LILAC, (1 - e / 16) * (c.soft() ? .8F : .6F * light(c)) * near(c, p), true, 0);
        }
    }
    /** Knocked out of them: down, one bounce, and it's gone out. */
    private static void drops(Canvas c, Active a, float t, float life, float clock) {
        Vec3 way = new Vec3(cos(a.seed() % 7), 0, sin(a.seed() % 7)).scale(.055 * Math.min(t, 16));
        double floor = TowArt.floor(c, a.target()) + .16, h = a.origin().y - floor;
        float fall = (float) Math.sqrt(Math.max(.2, h) / .045);
        double y = t < fall ? h - .045 * t * t : Math.max(0, .55 * (t - fall) * .3 - .045 * (t - fall) * (t - fall) * .5) * 1.6;
        Vec3 p = new Vec3(a.origin().x + way.x, floor + Math.max(0, y), a.origin().z + way.z);
        thought(c, p, kind(a), 1 - smooth(life - 9, life, t), clock, .17F, mix(LAMP, NIGHT, .75F * smooth(fall, life - 4, t)));
        bump(c, p, t - fall, .16F, LAMP);
    }
    /** On the ground, lit, waiting for somebody to think of it. {@code up}: how far it's come up to meet them. */
    private static void lying(Canvas c, Vec3 at, ThoughtKind kind, float clock, float a, float up) {
        if (c.solid() || a <= .01F) return;
        Vec3 foot = new Vec3(at.x, TowArt.floor(c, at) + .035, at.z), p = foot.add(0, .42 + .05 * sin(clock * .1F) + 1.1 * up, 0);
        float k = a * (1 - up);
        if (c.soft()) { c.disc(foot, UP, .75F, NIGHT, .45F * k, 0); c.ring(foot.add(0, .006, 0), UP, .5F + .03F * sin(clock * .13F), .06F, 0, TWO_PI, LAMP, .9F * k); }
        else { c.disc(foot.add(0, .01, 0), UP, 1.1F, LAMP, .22F * k * light(c), 0); c.ring(foot, UP, .5F + .03F * sin(clock * .13F), .03F, 0, TWO_PI, LAMP, .7F * k * light(c)); }
        thought(c, p, kind, a, clock, .25F * (1 - .3F * up), LAMP);
    }
    /** An eye, kept on something. */
    private static void watch(Canvas c, Active a, Entity on, float t, float life) {
        if (c.solid() || firstPerson(on)) return;
        Vec3 p = on == null ? a.origin().add(0, .6, 0) : on.getPosition(c.partial).add(0, on.getBbHeight() + .5, 0);
        float f = fade(t, life, 2, 5) * near(c, p) * (c.soft() ? 1 : .7F * light(c)), open = ease(t / 5) * (Math.abs(t - 12) < 1 ? .1F : 1);
        Plane q = plane(c, p, .3F * a.scale(), 0);
        if (c.soft()) c.disc(p, q.d, q.s * 1.35F, NIGHT, .8F * f, 0);
        List<Stroke> lids = List.of(arc(0, -.32F, .92F, .42F, PI - .42F, 14, .95F * open + .02F, .12F), arc(0, .32F, .92F, PI + .42F, TWO_PI - .42F, 14, .95F * open + .02F, .12F));
        strokes(c, q, lids, LILAC, f, 1);
        if (open < .5F) return;
        // Looking at it, wherever you're looking from.
        Vec3 to = a.target().subtract(p).normalize();
        float x = clamp((float) to.dot(q.u) * .34F, -.3F, .3F), y = clamp((float) to.dot(q.v) * .18F, -.16F, .16F);
        if (c.soft()) { c.disc(q.on(x, y, .06), q.d, q.s * .27F, PALE, f, f); c.disc(q.on(x, y, .08), q.d, q.s * .13F, NIGHT, f, f); }
        else c.glow(q.on(x, y, .06), q.s * .5F, LILAC, .5F * f);
    }
    /** A stretch of the way somebody knows, in lamplight. */
    private static void way(Canvas c, Active a, float t, float life, float clock) {
        if (c.solid()) return;
        Vec3 d = a.target().subtract(a.origin());
        double far = d.length();
        if (far < .1) return;
        float f = fade(t, life, 8, 10);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
        int n = Math.max(1, (int) Math.round(far / .55));
        for (int i = 0; i < n; i++) {
            float u0 = (i + .18F) / n, u1 = (i + .82F) / n, walk = .55F + .45F * sin(clock * .18F - (float) (i / (double) n * far) * 1.6F);
            Vec3 p = a.origin().add(d.scale(u0)), q = a.origin().add(d.scale(u1));
            p = new Vec3(p.x, TowArt.floor(c, p) + .03, p.z); q = new Vec3(q.x, TowArt.floor(c, q) + .03, q.z);
            float k = f * near(c, p), w = c.soft() ? .075F : .05F;
            Vec3 o = side.scale(w), wide = side.scale(w * 2.1);
            if (c.soft()) { flat(c, p, q, wide, NIGHT, .5F * k); flat(c, p.add(0, .006, 0), q.add(0, .006, 0), o, LAMP, k * (.75F + .25F * walk)); }
            else flat(c, p.add(0, .01, 0), q.add(0, .01, 0), o.scale(2.4), LAMP, .5F * k * walk * light(c));
        }
    }
    private static void flat(Canvas c, Vec3 a, Vec3 b, Vec3 o, float[] col, float k) {
        for (int s = -1; s <= 1; s += 2) { Vec3 e = o.scale(s); c.tri(a, b, b.add(e), col, k, k, 0); c.tri(a, b.add(e), a.add(e), col, k, 0, 0); }
    }
    /** There. */
    private static void tip(Canvas c, Active a, Entity on, float t, float life, float clock) {
        if (c.solid()) return;
        boolean place = on == null;
        Vec3 p = place ? a.origin().add(0, 1 + .06 * sin(clock * .12F), 0) : on.getPosition(c.partial).add(0, on.getBbHeight() + .6, 0);
        float f = fade(t, life, 6, 12), s = (place ? .32F : .22F) * clamp((float) c.camera().distanceTo(p) / 9, 1, 2.5F);
        if (!place) { thought(c, p, ThoughtKind.WAIT_FOR_ME, f, clock, s, LAMP); return; }
        Plane q = plane(c, p, s, .06F * sin(clock * .08F));
        float k = f * near(c, p);
        if (c.soft()) { c.disc(p, q.d, s * 1.3F, NIGHT, .5F * k, 0); c.disc(p, q.d, s, NIGHT, .92F * k, .95F * k); hoop(c, q, .96F, .13F, 0, TWO_PI, LAMP, k, false, .03); strokes(c, q, chest(), mix(LAMP, WHITE, .3F), k, 1.2F); }
        else { c.glow(p, s * 2.2F, LAMP, .3F * k * light(c)); strokes(c, q, chest(), LAMP, .5F * k * light(c), .7F); }
        dots(c, a.target().add(0, -1.5, 0), a.origin(), clock, f, LAMP, 40);
    }
    /** Small ones, each in exactly the right place. */
    private static void strike(Canvas c, Active a, Entity on, float t, float life) {
        if (c.solid()) return;
        Vec3 way = a.facing(), to = a.target();
        float f = 1 - smooth(life * .45F, life, t), k = c.soft() ? f : f * light(c) * .8F;
        switch (a.piece()) {
            case MIND_TAP -> {
                // Two fingertips on a forehead, and what's behind it stirs.
                Vec3 p = to.subtract(way.scale(on == null ? .3 : on.getBbWidth() * .5 + .06));
                Plane q = plane(c, p, .16F, 0);
                for (int i = -1; i <= 1; i += 2) if (c.soft()) c.disc(q.on(i * .42F, .1F * i, .2), q.d, .055F, PALE, f, .5F * f); else c.glow(q.on(i * .42F, .1F * i, .2), .16F, PALE, k * (1 - t / 6));
                for (int i = 0; i < 2; i++) { float e = t - i * 2.5F; if (e >= 0 && e < 9) c.ring(p, way, .12F + .065F * e, c.soft() ? .035F : .018F, 0, TWO_PI, LILAC, k * (1 - e / 9)); }
            }
            case MIND_PALM -> {
                // Through one side and out of the other, and a few of its places go with it.
                for (int i = 0; i < 3; i++) { float e = t - i * 1.6F; if (e >= 0 && e < 10) c.ring(to.add(way.scale(-.35 + .16 * i + .1 * e)), way, .16F + .05F * e + .05F * i, c.soft() ? .05F : .025F, 0, TWO_PI, i == 0 ? PALE : LILAC, k * (1 - e / 10)); }
                for (int i = 0; i < 6; i++) {
                    float g = hash(a.seed(), i) * TWO_PI, r = .12F + .25F * hash(a.seed(), i + 9);
                    Vec3 p = to.add(way.scale(.3 + .13 * ease(t / 10) * (4 + 5 * hash(a.seed(), i + 5)))).add(side(way).scale(cos(g) * r * (1 + t * .08))).add(0, sin(g) * r + .2 - .004 * t * t, 0);
                    if (c.soft()) c.disc(p, toward(c, p), .05F, i % 2 == 0 ? NIGHT : LILAC, f, f * .7F); else c.glow(p, .1F, LILAC, .4F * k);
                }
            }
            case MIND_WRIST -> {
                // Its own hand, brought round.
                Vec3 p = to.subtract(way.scale(.35)).add(side(way).scale(.25)), axis = side(way);
                float turn = -1.2F + 4.4F * ease(t / 6);
                c.ring(p, axis, .34F, c.soft() ? .05F : .025F, turn - 2.6F * (1 - t / life), turn, LILAC, k);
                Vec3[] b = {way, UP};
                Vec3 tip = p.add(b[0].scale(cos(turn) * .34)).add(b[1].scale(sin(turn) * .34));
                if (c.soft()) c.disc(tip, toward(c, tip), .08F, PALE, f, 0); else c.glow(tip, .2F, PALE, .6F * k);
            }
            case MIND_WORD -> {
                // Said close to; and there's nobody there.
                Vec3 from = a.origin().add(way.scale(.35)).add(0, .12, 0);
                for (int i = 0; i < 3; i++) {
                    float e = t - i * 2.2F; if (e < 0 || e > 9) continue;
                    Vec3 p = from.lerp(to, e / 9); Plane q = new Plane(p, way, side(way), UP, .1F + .035F * e);
                    hoop(c, q, 1, .22F, -1.1F, 1.1F, LILAC, (1 - e / 9) * k, false, 0); hoop(c, q, 1, .22F, PI - 1.1F, PI + 1.1F, LILAC, (1 - e / 9) * k, false, 0);
                }
                if (t > 6) { Vec3 p = to.add(way.scale(1.35)); nobody(c, p, smooth(6, 9, t) * (1 - smooth(15, life, t)), 0); }
            }
            case MIND_LEAN -> {
                // Where their head was, and where the fist's going.
                Vec3 p = a.origin();
                Plane q = new Plane(p, way, side(way), UP, .3F);
                hoop(c, q, 1, .11F, 0, TWO_PI, LILAC, k, true, 0);
                float e = smooth(1, 6, t);
                Vec3 out = p.add(way.scale(1.3));
                c.line(out, out.lerp(p.subtract(way.scale(.5)), e), c.soft() ? .035F : .018F, PALE, 0, k);
            }
            default -> {}
        }
    }
    private static Vec3 side(Vec3 way) { return new Vec3(-way.z, 0, way.x); }
    /** The outline of somebody who isn't there. {@code gone}: how much of it's come apart. */
    private static void nobody(Canvas c, Vec3 p, float a, float gone) {
        if (a < .02F) return;
        Plane q = plane(c, p, .3F, 0);
        a *= near(c, p) * (c.soft() ? .95F : .6F * light(c));
        for (Stroke k : List.of(arc(0, .32F, .3F, 0, TWO_PI, 20, 1, .1F), arc(0, -.72F, .62F, .15F, PI - .15F, 16, .95F, .1F))) {
            int n = k.xy.length / 2; Vec3[] l = new Vec3[n]; float[] w = new float[n], f = new float[n];
            for (int i = 0; i < n; i++) { float h = hash(i, 17); l[i] = q.on(k.xy[i * 2] + gone * (h - .5F) * .5F, k.xy[i * 2 + 1] + gone * h * .6F, .05); w[i] = k.w * q.s; f[i] = i % 4 == 3 ? 0 : a * clamp(1.6F - gone * (1 + h), 0, 1); }
            c.ribbon(l, w, PALE, f);
        }
    }
    /** They were here a second ago. */
    private static void lostYou(Canvas c, Vec3 p, float t, float life) {
        if (c.solid()) return;
        float a = fade(t, life, 3, 6);
        Plane q = plane(c, p, .34F, 0);
        if (c.soft()) { c.disc(p, q.d, .44F, NIGHT, .5F * a, 0); c.disc(p, q.d, .34F, NIGHT, .92F * a, .92F * a); }
        hoop(c, q, .96F, c.soft() ? .12F : .06F, 0, TWO_PI, DIM, a * (c.soft() ? 1 : .4F * light(c)), t > 10, .03);
        nobody(c, p.add(q.d.scale(.05)).add(0, .02, 0), a, smooth(7, 20, t));
    }
    /** From each hand to one of its own, and from each finger to a knee. */
    /** Between the eyes; a little under them, if they're yours. */
    private static Vec3 brow(Canvas c, Entity e) { return e.getEyePosition(c.partial).add(0, firstPerson(e) ? -.35 : .06, 0); }
    /** Out of one head and into the other. You're the lit one. */
    private static void into(Canvas c, Active a, Entity on, float t, float clock, float f) {
        Entity owner = c.level.getEntity(a.seed());
        Vec3 from = owner == null ? a.origin() : brow(c, owner), to = brow(c, on), bow = new Vec3(0, .1 + .02 * from.distanceTo(to), 0);
        boolean sight = a.scale() > 1.5F;
        if (sight) TelepathyArt.thread(c, to, from, bow, 1, .014F, LILAC, f * .8F, clock * .06F, 4);
        else {
            // The one before it is drawn for two ticks more, and there's only one of you.
            if (t < 2 && SetPieceClient.goesOn(a)) return;
            float at = clamp(a.scale() + t / 30, 0, 1);
            TelepathyArt.thread(c, from, to, bow, 1, .012F, LILAC, f * .55F, clock * .05F, 0);
            Vec3 p = from.lerp(to, at).add(bow.scale(2 * at * (1 - at)));
            float a2 = f * near(c, p);
            if (c.soft()) { c.disc(p, toward(c, p), .13F, LAMP, .35F * a2, 0); c.disc(p, toward(c, p), .06F, mix(LAMP, WHITE, .4F), .95F * a2, .5F); }
            else { c.glow(p, .22F, LAMP, .55F * a2 * light(c)); c.glow(p, .07F, WHITE, .8F * a2 * light(c)); }
        }
    }
    /** Two of them, and each has what the other was thinking. It stays a second or so, and then it's only that they can hear. */
    private static void joined(Canvas c, Active a, Entity on, float t, float life, float clock) {
        Entity owner = c.level.getEntity(a.seed());
        if (on == null || owner == null) return;
        Vec3 x = brow(c, owner), y = brow(c, on), bow = new Vec3(0, .16 + .03 * x.distanceTo(y), 0);
        float f = fade(t, life, 0, 20), reach = ease(t / 6);
        TelepathyArt.thread(c, x, y, bow, reach, .014F, LILAC, f * .8F, clock * .05F, 2);
        TelepathyArt.thread(c, y, x, bow.scale(.4), reach, .014F, LILAC, f * .8F, clock * .05F + .5F, 2);
        Vec3 over = new Vec3(0, .5, 0);
        float u = (t - 2) / 13;
        if (u > 0 && u < 1.1F) {
            float s = 1 - smooth(.95F, 1.1F, u), k = smooth(0, .15F, u) * s;
            thought(c, flit(x.add(over), y.add(over), u, .55), ThoughtKind.HANDS, k, clock, .2F, LAMP);
            thought(c, flit(y.add(over), x.add(over), u, .12), ThoughtKind.HANDS, k, clock + 9, .2F, LILAC);
        }
        bump(c, y.add(over), t - 15, .24F, LAMP);
        bump(c, x.add(over), t - 15, .24F, LILAC);
    }
    private static void string(Canvas c, Active a, Entity on, float clock, float f) {
        if (on == null) return;
        Entity owner = c.level.getEntity(a.seed());
        float h = on.getBbHeight(), yaw = (on instanceof LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : on.getYRot()) * DEG_TO_RAD;
        Vec3 feet = on.getPosition(c.partial), side = new Vec3(cos(yaw), 0, sin(yaw)), fwd = new Vec3(-sin(yaw), 0, cos(yaw));
        Vec3 right, left;
        if (owner instanceof Player p) { right = TelepathyArt.hand(c, p, .5); Vec3 o = Vec3.directionFromRotation(0, firstPerson(p) ? p.getViewYRot(c.partial) : Mth.rotLerp(c.partial, p.yBodyRotO, p.yBodyRot)); left = right.add(side(o).scale(-.72)); }
        else { right = a.origin(); left = a.origin(); }
        for (int s = -1; s <= 1; s += 2) {
            Vec3 from = s > 0 ? right : left;
            Vec3 wrist = feet.add(side.scale(-s * h * .2)).add(fwd.scale(.12)).add(0, h * .48, 0), knee = feet.add(side.scale(-s * h * .08)).add(fwd.scale(.08)).add(0, h * .26, 0);
            TelepathyArt.thread(c, from, wrist, new Vec3(0, .16, 0), 1, .015F, LILAC, f * .95F, clock * .05F + s, 1);
            TelepathyArt.thread(c, from, knee, new Vec3(0, .1, 0), 1, .011F, LILAC, f * .7F, clock * .05F + s + 2, 0);
        }
        TelepathyArt.thread(c, right.lerp(left, .5), feet.add(0, h * .95, 0), new Vec3(0, .25, 0), 1, .013F, PALE, f * .8F, clock * .05F, 0);
    }
}
