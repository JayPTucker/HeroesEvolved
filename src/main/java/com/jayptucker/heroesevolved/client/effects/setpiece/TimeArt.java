package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * Space-Time's skill tree, in the power's grammar: clockwork made of light. Every piece is built from three primitives:
 * a clock {@link #face} (two rings, twelve marks with every third longer, and two hands), a {@link #seam} (a three-layer
 * line of folded space) and hanging {@link #motes}. Colour and the hands carry the meaning:
 * <ul>
 *   <li>stopped time is cold violet and ice, hands held at ten past ten, motes perfectly still;</li>
 *   <li>hurried time is amber and gold, hands racing forward, sand pouring;</li>
 *   <li>undone time is violet, hands spinning backward;</li>
 *   <li>space is a gold seam and a hole that pinches shut.</li>
 * </ul>
 */
final class TimeArt {
    static final float[] GOLD = rgb(0xFFD27A), VIOLET = rgb(0x9A7CFF);
    private static final float[] AMBER = rgb(0xE8A43C), DEEP = rgb(0x5B3FD1),
            PALE = rgb(0xF4EBFF), ICE = rgb(0xC9C2FF);
    /** Dark outlines drawn with normal blending behind the light, so the colours hold against a bright sky. */
    private static final float[] DUSK = rgb(0x2E1F6B), BRONZE = rgb(0x6B4310);
    /** Ten past ten, the hands of a stopped clock: hour and minute as fractions of a turn. */
    private static final float STOP_HOUR = 10 / 12F + 1 / 72F, STOP_MINUTE = 10 / 60F;
    private static final Set<Piece> RELEASED = Set.of(Piece.TIME_RELEASE);
    /** A Stopped Clock's shell gives way to the next sending of itself, or to time catching up. */
    private static final Set<Piece> CLOCK_ENDS = Set.of(Piece.TIME_CLOCK, Piece.TIME_CLOCK_BREAK);

    private TimeArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        switch (a.piece()) {
            case TIME_STASIS -> stasis(c, a, t);
            case TIME_RELEASE -> release(c, a, t);
            case TIME_ANCHOR -> anchor(c, a, t);
            case TIME_SECOND -> second(c, a, t);
            case TIME_SEAL -> seal(c, a, t);
            case TIME_SEAL_BREAK -> sealBreak(c, a, t);
            case TIME_CUT -> cut(c, a, t);
            case TIME_SNAP -> snap(c, a, t);
            case TIME_MARK -> mark(c, a, t);
            case TIME_FORWARD -> forward(c, a, t);
            case TIME_SPLIT -> split(c, a, t);
            case TIME_OTHER -> other(c, a, t);
            case TIME_CLOCK -> clock(c, a, t);
            case TIME_CLOCK_BREAK -> clockBreak(c, a, t);
            case TIME_FOLD -> fold(c, a, t);
            case TIME_BACK -> back(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Guests: the clock under the feet of whoever moves in a traveller's time
    // ------------------------------------------------------------------

    static boolean guestsLive() { return com.jayptucker.heroesevolved.client.effects.GuestClocks.live(); }

    /**
     * Every guest's clock ({@code GuestClocks}): a face flat on the ground under their feet, its hands running while the
     * world round them crawls (amber and gold in slowed time) or stands still (violet in stopped time), inside a thin ring
     * drawn like the field's own edge. It builds in as Matter Assembly's pieces do: the rim is drawn round first (the
     * plan), then the marks and hands snap in with a bright ring thrown out across the ground; it shrinks away when
     * they leave. Hidden from anyone for whom the guest is hidden (frozen viewers of stopped time).
     */
    static void guests(Canvas c) {
        if (c.solid() || c.level == null) return;
        long now = c.level.getGameTime();
        for (var clock : com.jayptucker.heroesevolved.client.effects.GuestClocks.clocks()) {
            net.minecraft.world.entity.Entity guest = c.level.getEntity(clock.entity);
            if (guest != null && (guest.isInvisible() || com.jayptucker.heroesevolved.client.effects.TimeVeilClient.hidden(guest))) continue;
            Vec3 feet = clock.gone >= 0 || guest == null ? clock.last : guest.getPosition(c.partial);
            if (feet == null || feet.distanceToSqr(c.camera()) > 96 * 96) continue;
            float age = now - clock.since + c.partial;
            float going = clock.gone < 0 ? 0 : Math.min(1, (now - clock.gone + c.partial) / com.jayptucker.heroesevolved.client.effects.GuestClocks.GONE);
            guestClock(c, new Vec3(feet.x, clock.ground + .04, feet.z), age, going, clock.stopped);
        }
    }

    private static void guestClock(Canvas c, Vec3 at, float age, float going, boolean stopped) {
        float build = com.jayptucker.heroesevolved.client.effects.GuestClocks.BUILD;
        float[] body = stopped ? VIOLET : AMBER, trim = stopped ? ICE : GOLD;
        float leave = 1 - going * going;
        float r = .82F * (1 - .35F * going), alpha = leave;
        if (alpha <= .003F) return;
        // The plan: the rim drawn round from twelve o'clock.
        float sweep = Mth.TWO_PI * smooth(0, build * .6F, age);
        if (sweep < Mth.TWO_PI - 1e-3F) {
            if (c.soft()) c.ring(at, UP, r, .08F, 0, sweep, shade(body), .3F * alpha);
            if (c.glow()) {
                c.ring(at, UP, r, .16F, 0, sweep, DEEP, .3F * alpha);
                c.ring(at, UP, r, .045F, 0, sweep, body, .85F * alpha);
                c.ring(at, UP, r, .015F, 0, sweep, PALE, .8F * alpha);
            }
        }
        // Then the face snaps in, its hands running: a turn of the minute hand every two seconds.
        float in = smooth(build * .55F, build, age);
        if (in > 0) {
            float minute = age / 40F, hour = minute / 12F;
            face(c, at, UP, r, hour, minute, body, alpha * in);
            // The thin ring round it, drawn like the field's edge along the ground.
            if (c.soft()) c.ring(at, UP, r * 1.2F, .05F, 0, Mth.TWO_PI, shade(body), .25F * alpha * in);
            if (c.glow()) {
                c.ring(at, UP, r * 1.2F, .1F, 0, Mth.TWO_PI, body, .22F * alpha * in);
                c.ring(at, UP, r * 1.2F, .022F, 0, Mth.TWO_PI, trim, .7F * alpha * in);
            }
            if (c.soft()) c.disc(at.add(0, -.01, 0), UP, r * 1.05F, shade(body), .12F * alpha * in, 0);
        }
        // The seam as it lands: a bright ring thrown out across the ground, and a flash at the hub.
        if (c.glow() && age >= build * .55F && age < build * 1.8F) {
            float k = smooth(build * .55F, build * 1.8F, age);
            c.ring(at, UP, r * (1 + .7F * k), .05F * (1 - k) + .01F, 0, Mth.TWO_PI, trim, .9F * (1 - k) * alpha);
            c.glow(at.add(0, .02, 0), .25F + .3F * (1 - k), PALE, .6F * (1 - k) * alpha);
        }
    }

    /**
     * The power's mark lying on the ground, for whoever else uses it (Sylar splitting himself, InheritanceArt#copy): the
     * gold clock, inside a violet ring that turns the other way. {@code drawn}: how much of the rim there is yet, then the
     * face in it; {@code lit}: 0 waiting to 1 someone stands in it.
     */
    static void mark(Canvas c, Vec3 at, float r, float drawn, float hour, float minute, float lit, float alpha) {
        if (alpha <= .003F || drawn <= 0) return;
        float in = smooth(.55F, 1, drawn), sweep = Mth.TWO_PI * Math.min(1, drawn * 1.4F), glow = alpha * (.5F + .5F * lit);
        float turn = minute * Mth.TWO_PI * .5F;
        if (c.soft()) {
            // Its colours laid down plain first, on something dark: on pale ground the light alone comes out white.
            c.disc(at.add(0, -.015, 0), UP, r * 1.4F, DUSK, .72F * alpha * in, .3F * alpha * in);
            c.ring(at, UP, r, .075F, 0, sweep, AMBER, .9F * alpha);
            c.ring(at, UP, r * 1.2F, .035F, 0, sweep, AMBER, .75F * alpha * in);
            for (int i = 0; i < 3; i++) c.ring(at, UP, r * 1.34F, .06F, turn + i * Mth.TWO_PI / 3, turn + i * Mth.TWO_PI / 3 + 1.35F, VIOLET, .9F * alpha * in);
        }
        if (in < 1 && c.glow()) {
            c.ring(at, UP, r, .16F, 0, sweep, DEEP, .3F * alpha);
            c.ring(at, UP, r, .05F, 0, sweep, GOLD, .9F * alpha);
            c.ring(at, UP, r, .016F, 0, sweep, PALE, .8F * alpha);
        }
        face(c, at, UP, r, hour, minute, AMBER, glow * in * .8F);
        if (!c.glow() || in <= 0) return;
        c.ring(at, UP, r * 1.2F, .022F, 0, Mth.TWO_PI, GOLD, .5F * glow * in);
        // Three arcs of the outer wheel, against the hands.
        for (int i = 0; i < 3; i++) {
            float from = turn + i * Mth.TWO_PI / 3;
            c.ring(at, UP, r * 1.34F, .12F, from, from + 1.35F, DEEP, .35F * glow * in);
            c.ring(at, UP, r * 1.34F, .045F, from, from + 1.35F, VIOLET, .6F * glow * in);
        }
        if (lit > .01F) {
            c.disc(at, UP, r * 1.05F, AMBER, .42F * lit * alpha, .08F * lit * alpha);
            c.ring(at, UP, r * 1.06F, .07F, 0, Mth.TWO_PI, GOLD, .75F * lit * alpha);
        }
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /**
     * A clock face across {@code axis}: hands at {@code hour} and {@code minute} (fractions of a turn). The rim is a
     * halo, a body and a core; the marks and hands take the body's colour with pale cores.
     */
    static void face(Canvas c, Vec3 at, Vec3 axis, float r, float hour, float minute, float[] body, float alpha) {
        if (alpha <= .003F || r <= .02F) return;
        float k = Math.min(1, r / 1.5F) * .6F + .4F;
        float h = -hour * Mth.TWO_PI, m = -minute * Mth.TWO_PI;
        if (c.soft()) {
            // A dark rim and hands behind the light: in daylight the glow alone washes out to white.
            float[] dark = shade(body);
            c.ring(at, axis, r, .11F * k, 0, Mth.TWO_PI, dark, .32F * alpha);
            c.ring(at, axis, r * .86F, .05F * k, 0, Mth.TWO_PI, dark, .2F * alpha);
            c.spoke(at, axis, h, 0, r * .5F, .1F * k, dark, .3F * alpha);
            c.spoke(at, axis, m, 0, r * .78F, .08F * k, dark, .3F * alpha);
            return;
        }
        if (!c.glow()) return;
        c.ring(at, axis, r, .2F * k, 0, Mth.TWO_PI, DEEP, .35F * alpha);
        c.ring(at, axis, r, .055F * k, 0, Mth.TWO_PI, body, .85F * alpha);
        c.ring(at, axis, r, .018F * k, 0, Mth.TWO_PI, PALE, .75F * alpha);
        c.ring(at, axis, r * .86F, .03F * k, 0, Mth.TWO_PI, body, .55F * alpha);
        boolean fine = !minimal();
        for (int i = 0; i < 12; i++) {
            if (!fine && i % 3 != 0) continue;
            boolean major = i % 3 == 0;
            float ang = i * Mth.TWO_PI / 12;
            c.spoke(at, axis, ang, r * (major ? .66F : .74F), r * .84F, (major ? .05F : .03F) * k, major ? PALE : body, .9F * alpha);
        }
        c.spoke(at, axis, h, 0, r * .5F, .07F * k, body, .9F * alpha);
        c.spoke(at, axis, h, 0, r * .5F, .022F * k, PALE, alpha);
        c.spoke(at, axis, m, 0, r * .78F, .05F * k, body, .9F * alpha);
        c.spoke(at, axis, m, 0, r * .78F, .018F * k, PALE, alpha);
        c.glow(at, .16F * k + .04F, PALE, .8F * alpha);
    }

    private static float[] shade(float[] body) { return body == GOLD || body == AMBER ? BRONZE : DUSK; }

    /** A line of folded space: deep halo, violet body, pale core. */
    private static void seam(Canvas c, Vec3 a, Vec3 b, float width, float[] body, float alpha) {
        if (alpha <= .003F) return;
        if (c.soft()) { c.line(a, b, width * 1.8F, shade(body), .3F * alpha, .3F * alpha); return; }
        if (!c.glow()) return;
        c.line(a, b, width * 3.2F, DEEP, .4F * alpha, .4F * alpha);
        c.line(a, b, width, body, .85F * alpha, .85F * alpha);
        c.line(a, b, width * .35F, PALE, alpha, alpha);
    }

    /**
     * Motes round a point: {@code fall} 0 hangs them still (stopped time), more lets them drift down at that many blocks a
     * tick (hurried sand). Deterministic from the seed.
     */
    private static void motes(Canvas c, Vec3 at, float r, float h, int seed, int n, float fall, float time, float[] col, float alpha) {
        if (!c.glow() || alpha <= .003F) return;
        if (minimal()) n = Math.max(2, n / 3);
        for (int i = 0; i < n; i++) {
            float ang = hash(seed, i) * Mth.TWO_PI, rr = r * Mth.sqrt(hash(seed, i + 40));
            float y = hash(seed, i + 80) * h;
            if (fall != 0) y = ((y - fall * time) % h + h) % h;
            c.glow(at.add(Mth.cos(ang) * rr, y, Mth.sin(ang) * rr), .07F + hash(seed, i + 120) * .05F, col, alpha * (.5F + hash(seed, i + 160) * .5F));
        }
    }

    // ------------------------------------------------------------------
    // Stillness
    // ------------------------------------------------------------------

    /**
     * Selective Stasis (and anything a seal or Moment's Edge holds): a cold clock under the creature with its hands
     * stopped at ten past ten, a crown face over its head, and a cage of three ice rings that do not turn. Motes hang
     * round it, perfectly still. Stops drawing the moment the release arrives.
     */
    private static void stasis(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, RELEASED, a.start() + (long) t)) return;
        float h = Math.max(.6F, a.scale()), r = Math.max(.6F, h * .45F);
        Vec3 o = a.at(c);
        // Dimmed when it is right by the camera: Moment's Edge lands you a step behind a caged creature.
        float f = fade(t, a.piece().ticks, 2, 2) * near(c, o.add(0, h * .5, 0), 1, 3);
        face(c, o.add(0, .04, 0), UP, r * 1.35F, STOP_HOUR, STOP_MINUTE, VIOLET, .8F * f);
        face(c, o.add(0, h + .25, 0), UP, r * .55F, STOP_HOUR, STOP_MINUTE, ICE, .7F * f);
        for (int k = 0; k < 3; k++) {
            float tilt = k * Mth.PI / 3;
            Vec3 axis = new Vec3(Mth.cos(tilt), .35, Mth.sin(tilt)).normalize();
            Vec3 mid = o.add(0, h * .5, 0);
            if (c.soft()) c.ring(mid, axis, h * .62F, .07F, 0, Mth.TWO_PI, DUSK, .3F * f);
            else if (c.glow()) {
                c.ring(mid, axis, h * .62F, .12F, 0, Mth.TWO_PI, DEEP, .22F * f);
                c.ring(mid, axis, h * .62F, .035F, 0, Mth.TWO_PI, VIOLET, .7F * f);
                c.ring(mid, axis, h * .62F, .012F, 0, Mth.TWO_PI, ICE, .7F * f);
            }
        }
        motes(c, o, r * 1.2F, h * 1.1F, a.entity() * 31 + 7, 10, 0, t, ICE, .6F * f);
        if (c.soft()) c.disc(o.add(0, .03, 0), UP, r * 1.35F, DEEP, .16F * f, 0);
    }

    /**
     * Stopped time lets go: the clock under them cracks outward, its hands race on, and a gold slash for each stored
     * blow bursts from them at once.
     */
    private static void release(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 9);
        Vec3 o = a.at(c);
        int hits = Mth.clamp((int) a.scale(), 1, 8);
        float burst = 1 - (float) Math.pow(1 - smooth(0, 6, t), 3);
        face(c, o.add(0, .04, 0), UP, .8F + 1.6F * burst, STOP_HOUR + t * .06F, STOP_MINUTE + t * .7F, GOLD, f * (1 - burst * .5F));
        if (!c.glow()) return;
        Vec3 mid = o.add(0, 1, 0);
        for (int i = 0; i < hits; i++) {
            float ang = hash(a.seed(), i) * Mth.TWO_PI, rise = (hash(a.seed(), i + 9) - .5F) * 1.2F;
            Vec3 dir = new Vec3(Mth.cos(ang), rise, Mth.sin(ang)).normalize();
            Vec3 tip = mid.add(dir.scale(.4 + 1.5 * burst));
            c.line(mid.add(dir.scale(.25 * burst)), tip, .1F, AMBER, .5F * f, 0);
            c.line(mid.add(dir.scale(.25 * burst)), tip, .03F, PALE, f, 0);
        }
        c.glow(mid, 1.3F * (1 - smooth(0, 5, t)) + .2F, PALE, .9F * f);
        c.ring(mid, UP, .5F + 2.4F * burst, .08F, 0, Mth.TWO_PI, GOLD, .7F * f * (1 - burst));
    }

    /**
     * Stasis Seal: a sphere of stopped time, faint as glass, with a clock face round its equator whose hands are stopped
     * and motes hanging inside. Stops drawing as soon as it is thrown.
     */
    private static void seal(Canvas c, Active a, float t) {
        for (Vec3 at : SetPieceClient.where(Piece.TIME_SEAL_BREAK)) if (at.equals(a.origin())) return;
        float f = fade(t, a.piece().ticks, 2, 2), r = a.scale();
        Vec3 o = a.origin();
        face(c, o, UP, r, STOP_HOUR, STOP_MINUTE, VIOLET, .9F * f);
        if (c.glow()) {
            c.shell(o, r, r, r, Mth.PI, ICE, .1F * f, .35F, PLAIN, 0);
            c.ring(o, new Vec3(1, 0, 0), r, .03F, 0, Mth.TWO_PI, ICE, .4F * f);
            c.ring(o, new Vec3(0, 0, 1), r, .03F, 0, Mth.TWO_PI, ICE, .4F * f);
        }
        motes(c, o.add(0, -r * .8, 0), r * .75F, r * 1.6F, (int) (o.x * 13 + o.z * 7), 14, 0, t, ICE, .7F * f);
        if (c.soft()) c.disc(o, UP, r, DEEP, .12F * f, 0);
    }

    /** The seal thrown: the sphere bursts along your aim, and three rings fly out after what it held. */
    private static void sealBreak(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 8), r = a.scale();
        Vec3 o = a.origin(), aim = a.target().subtract(o).normalize();
        float burst = 1 - (float) Math.pow(1 - smooth(0, 7, t), 3);
        face(c, o, UP, r * (1 + .3F * burst), STOP_HOUR + t * .05F, STOP_MINUTE + t * .6F, GOLD, f * (1 - burst * .6F));
        seam(c, o, o.add(aim.scale(1 + 7 * burst)), .05F, GOLD, .8F * f * (1 - burst * .7F));
        if (!c.glow()) return;
        c.shell(o, r * (1 + .5F * burst), r * (1 + .5F * burst), r * (1 + .5F * burst), Mth.PI, ICE, .14F * f * (1 - burst), .5F, PLAIN, 0);
        for (int k = 0; k < 3; k++) {
            float go = smooth(k * 2, k * 2 + 9, t);
            if (go <= 0) continue;
            Vec3 at = o.add(aim.scale(go * 7));
            float rr = r * (.8F - .2F * k) * (1 - go * .5F);
            c.ring(at, aim, rr, .14F, 0, Mth.TWO_PI, DEEP, .3F * f * (1 - go));
            c.ring(at, aim, rr, .05F, 0, Mth.TWO_PI, VIOLET, .8F * f * (1 - go));
            c.ring(at, aim, rr, .016F, 0, Mth.TWO_PI, PALE, f * (1 - go));
        }
        c.glow(o, r * .7F * (1 - smooth(0, 5, t)), PALE, .8F * f);
    }

    // ------------------------------------------------------------------
    // Wayfinder
    // ------------------------------------------------------------------

    /**
     * One cut of Moment's Edge, or a Behind You strike: a crescent of gold light opens across the target, ticked like a
     * clock's rim, with a pale core. A second cut crosses the first. A replayed blow (Era's End) is a violet ghost of one.
     */
    private static void cut(Canvas c, Active a, float t) {
        if (!c.glow() && !c.soft()) return;
        boolean ghost = a.scale() > TimeGeometry.REPLAY;
        int cuts = Mth.clamp((int) (ghost ? a.scale() - TimeGeometry.REPLAY : a.scale()), 1, 2);
        Vec3 o = a.target(), from = a.origin();
        // Dimmed near the camera, or the cut you just made fills your own view.
        float close = near(c, o, 1.2F, 3.5F);
        float life = a.piece().ticks, f = fade(t, life, 0, 7) * (ghost ? .7F : 1) * close * close;
        Vec3 dir = o.subtract(from);
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        float open = 1 - (float) Math.pow(1 - smooth(0, 3, t), 3);
        float[] body = ghost ? VIOLET : GOLD, halo = ghost ? DEEP : AMBER;
        for (int k = 0; k < cuts; k++) {
            float tilt = (k == 0 ? .55F : -.6F) + hash(a.seed(), k) * .2F;
            Vec3 u = up.scale(Mth.cos(tilt)).add(side.scale(Mth.sin(tilt)));
            Vec3 v = u.cross(dir).normalize();
            int n = 14;
            Vec3[] pts = new Vec3[n];
            float[] w = new float[n], al = new float[n], wc = new float[n];
            for (int i = 0; i < n; i++) {
                float q = i / (float) (n - 1), ang = (-1.2F + 2.4F * q) * open;
                pts[i] = o.add(v.scale(Mth.sin(ang) * 1.05)).add(u.scale(Mth.cos(ang) * .35 - .1)).add(dir.scale(-Mth.cos(ang) * .3));
                float taper = Mth.sin(q * Mth.PI);
                w[i] = .16F * taper; wc[i] = .04F * taper; al[i] = f * taper;
            }
            if (c.soft()) {
                c.ribbon(pts, scaled(w, 1.5F), ghost ? DUSK : BRONZE, scaled(al, .35F));
                continue;
            }
            c.ribbon(pts, scaled(w, 2.2F), halo, scaled(al, .35F));
            c.ribbon(pts, w, body, al);
            c.ribbon(pts, wc, PALE, al);
            if (!minimal()) for (int i = 2; i < n - 2; i += 3) {
                Vec3 p = pts[i], out = p.subtract(o).normalize();
                c.line(p, p.add(out.scale(.14)), .025F, PALE, .8F * f, 0);
            }
        }
        if (c.glow()) c.glow(o, .5F * (1 - smooth(0, 4, t)) + .1F, PALE, .7F * f);
    }

    /** 0.3 at {@code close} blocks from the camera or nearer, rising to 1 at {@code clear}. */
    private static float near(Canvas c, Vec3 at, float close, float clear) {
        double dx = at.x - c.cx, dy = at.y - c.cy, dz = at.z - c.cz;
        return .3F + .7F * Mth.clamp(((float) Math.sqrt(dx * dx + dy * dy + dz * dz) - close) / (clear - close), 0, 1);
    }

    private static float[] scaled(float[] v, float k) {
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i] * k;
        return out;
    }

    /**
     * Snap Shut: the hole you left pinches closed. Violet rings fall in on it, three arms of a spiral wind into the
     * middle, and it closes in a flash with a last ripple; a dark core shows where space is missing.
     */
    private static void snap(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 1, 4), r = a.scale();
        Vec3 o = a.origin().add(0, .9, 0);
        float close = smooth(0, 8, t);
        if (c.soft()) {
            c.glow(o, .55F * (1 - close) + .05F, DEEP, .55F * f * (1 - smooth(7, 9, t)));
            return;
        }
        if (!c.glow()) return;
        for (int k = 0; k < 3; k++) {
            float q = smooth(k * 1.5F, 7 + k * 1.5F, t);
            if (q <= 0 || q >= 1) continue;
            c.ring(o, UP, r * (1 - q), .05F, 0, Mth.TWO_PI, VIOLET, .8F * f * Mth.sin(q * Mth.PI));
            c.ring(o, UP, r * (1 - q), .14F, 0, Mth.TWO_PI, DEEP, .25F * f);
        }
        int steps = 24;
        for (int arm = 0; arm < (minimal() ? 1 : 3); arm++) {
            Vec3[] pts = new Vec3[steps];
            for (int i = 0; i < steps; i++) {
                float q = i / (float) (steps - 1), ang = arm * Mth.TWO_PI / 3 + q * 4 + t * .5F;
                float rr = r * (1 - q) * (1 - close * .9F);
                pts[i] = o.add(Mth.cos(ang) * rr, (q - .5F) * .3F * (1 - close), Mth.sin(ang) * rr);
            }
            c.ribbon(pts, .05F, VIOLET, .1F * f, .8F * f);
        }
        float flash = smooth(7, 8, t) * (1 - smooth(8, 12, t));
        if (flash > 0) {
            c.glow(o, 1.1F, PALE, flash * f);
            c.ring(o, UP, .3F + 2 * smooth(8, 13, t), .06F, 0, Mth.TWO_PI, GOLD, .7F * f * (1 - smooth(8, 13, t)));
        }
    }

    /**
     * Spatial Anchor: a gold clock face presses down into the ground and settles, its hands showing the hour of the day
     * (in the piece's scale), with a ring pulsing outward as it lands.
     */
    private static void anchor(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 2, 10);
        float hour = Math.max(0, a.scale() - 1) % 12, settle = smooth(0, 6, t);
        Vec3 o = a.origin().add(0, .04 + (1 - settle) * .8, 0);
        float r = 1.2F + (1 - settle) * .5F;
        face(c, o, UP, r, hour / 12F, hour % 1, GOLD, f);
        if (!c.glow()) return;
        float pulse = smooth(5, 16, t);
        if (pulse > 0 && pulse < 1) c.ring(a.origin().add(0, .05, 0), UP, 1.2F + 2.2F * pulse, .07F, 0, Mth.TWO_PI, AMBER, .7F * f * (1 - pulse));
        c.line(o, o.add(0, 1.6 * (1 - smooth(4, 14, t)), 0), .06F, GOLD, .7F * f, 0);
    }

    // ------------------------------------------------------------------
    // The Other You (time/SecondSelf)
    // ------------------------------------------------------------------

    /**
     * The split: while the hand presses in, a gold seam runs down your middle, flickering as the body shudders, a small
     * clock over the heart racing forward. On the tear the seam opens sideways: one edge stays with you, the other slides
     * out with the other self to where it stands, the space between them a thin violet sheet, and it snaps shut there
     * with a flash and a ring on the ground under each of you, two faces held at ten past ten as it fades. Origin your
     * feet, target its feet.
     */
    private static void split(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        Vec3 home = a.origin(), there = a.target();
        Vec3 across = there.subtract(home).multiply(1, 0, 1);
        if (across.lengthSqr() < 1e-4) across = new Vec3(1, 0, 0);
        Vec3 way = across.normalize();
        float torn = com.jayptucker.heroesevolved.time.SecondSelf.TORN, solid = com.jayptucker.heroesevolved.time.SecondSelf.SOLID;
        float open = smooth(torn, solid, t), shut = smooth(solid, solid + 3, t);
        Vec3 edge = home.lerp(there, 1 - (1 - open) * (1 - open));
        float shudder = t < torn ? Mth.sin(t * 2.7F) * .03F : 0;
        Vec3 jitter = way.scale(shudder);
        float h = 1.9F;
        // The seam down your middle (and, once torn, down the other self's).
        float seam = f * (t < torn ? .55F + .45F * smooth(0, 3, t) : 1 - shut * .7F);
        seam(c, home.add(jitter).add(0, .05, 0), home.add(jitter).add(0, h, 0), .05F, GOLD, seam);
        if (t >= torn) {
            seam(c, edge.add(0, .05, 0), edge.add(0, h, 0), .05F, GOLD, seam);
            // The sheet of folded space between the two edges, thinning as it shuts.
            if (c.glow() && shut < 1) {
                for (int k = 0; k <= 4; k++) {
                    float y = .1F + k * (h - .2F) / 4;
                    c.line(home.add(0, y, 0), edge.add(0, y, 0), .03F, VIOLET, .45F * f * (1 - shut), .45F * f * (1 - shut));
                }
            }
        }
        // A small clock over the heart, racing while the hand presses in.
        if (t < solid) {
            Vec3 heart = home.add(jitter).add(0, 1.35, 0).add(way.scale(.32));
            float run = t * t * .01F + t * .06F;
            face(c, heart, way, .28F, run / 12F, run, AMBER, f * (1 - open));
        }
        if (t >= solid && c.glow()) {
            float pulse = smooth(solid, solid + 9, t);
            c.glow(there.add(0, 1, 0), 1.1F, PALE, (1 - smooth(solid, solid + 4, t)) * f);
            for (Vec3 feet : List.of(home, there)) {
                c.ring(feet.add(0, .05, 0), UP, .3F + 1.2F * pulse, .06F, 0, Mth.TWO_PI, GOLD, .7F * f * (1 - pulse));
                face(c, feet.add(0, .05, 0), UP, .75F, STOP_HOUR, STOP_MINUTE, GOLD, .7F * f * (1 - pulse * .5F));
            }
        }
    }

    /**
     * The other self's clock, seen only by you: a small gold face over its head, turned toward you, its rim burnt down to
     * the share of the minute it has left (the piece's scale), the minute hand sweeping. Violet when ten seconds are left.
     */
    private static void other(Canvas c, Active a, float t) {
        if (!c.glow() && !c.soft()) return;
        float f = fade(t, a.piece().ticks, 2, 2);
        Vec3 o = a.at(c), top = o.add(0, 2.35, 0);
        Vec3 toward = new Vec3(c.cx - top.x, 0, c.cz - top.z);
        toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float share = Math.clamp(a.scale(), 0, 1);
        float[] body = share < .17F ? VIOLET : GOLD;
        face(c, top, toward, .26F, share, c.time() * .02F, body, .8F * f);
        if (c.glow()) c.ring(top, toward, .34F, .035F, 0, Mth.TWO_PI * share, body, .85F * f);
    }

    // ------------------------------------------------------------------
    // Historian
    // ------------------------------------------------------------------

    /** Second Chance: violet rings close in on you from wide to tight, over a clock whose hands spin backward. */
    private static void second(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 1, 7);
        Vec3 o = a.at(c);
        face(c, o.add(0, .04, 0), UP, 1.1F, .4F - t * .08F, .2F - t * .9F, VIOLET, f);
        if (!c.glow()) return;
        for (int k = 0; k < 3; k++) {
            float q = smooth(k * 2, k * 2 + 9, t);
            if (q <= 0 || q >= 1) continue;
            float rr = 2.6F * (1 - q) + .35F;
            Vec3 at = o.add(0, .3 + k * .55, 0);
            c.ring(at, UP, rr, .16F, 0, Mth.TWO_PI, DEEP, .3F * f);
            c.ring(at, UP, rr, .05F, 0, Mth.TWO_PI, VIOLET, .85F * f * Mth.sin(q * Mth.PI));
            c.ring(at, UP, rr, .016F, 0, Mth.TWO_PI, PALE, f * Mth.sin(q * Mth.PI));
        }
        float flash = smooth(8, 11, t) * (1 - smooth(11, 18, t));
        if (flash > 0) c.glow(o.add(0, 1, 0), .9F, PALE, flash * f);
    }

    /**
     * Foreknowledge's mark, seen only by you: a small violet clock over their head, turned toward you, its hands spinning
     * backward, and a thin ring at their feet.
     */
    private static void mark(Canvas c, Active a, float t) {
        if (!c.glow() && !c.soft()) return;
        float f = fade(t, a.piece().ticks, 2, 2);
        Vec3 o = a.at(c), top = o.add(0, a.scale() + .55, 0);
        Vec3 toward = new Vec3(c.cx - top.x, 0, c.cz - top.z);
        toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float spin = (c.time()) * .05F;
        face(c, top, toward, .3F, -spin * .1F, -spin, VIOLET, .9F * f);
        if (c.glow()) c.ring(o.add(0, .05, 0), UP, .6F, .03F, 0, Mth.TWO_PI, VIOLET, .5F * f);
    }

    /**
     * Fast Forward. On an enemy: an amber clock round them whose hands race forward, ring after ring of years climbing
     * up their body, and sand pouring. On a friend the same in gold, gentler. With nothing aimed: a wide gold face on the
     * ground with racing hands, and rings of growth spreading over it.
     */
    private static void forward(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 2, 8), s = a.scale();
        Vec3 o = a.at(c);
        if (s >= TimeGeometry.GROWTH && s < TimeGeometry.FRIEND) {
            float r = s - TimeGeometry.GROWTH;
            face(c, o.add(0, .05, 0), UP, r, t * .08F, t * .9F, GOLD, f);
            if (c.glow()) for (int k = 0; k < 3; k++) {
                float q = smooth(k * 4, k * 4 + 12, t);
                if (q > 0 && q < 1) c.ring(o.add(0, .06, 0), UP, r * q, .07F, 0, Mth.TWO_PI, AMBER, .7F * f * (1 - q));
            }
            motes(c, o.add(0, .2, 0), r, 1.6F, a.seed(), 18, -.08F, t, GOLD, .6F * f);
            return;
        }
        boolean friend = s >= TimeGeometry.FRIEND;
        float[] body = friend ? GOLD : AMBER;
        float race = friend ? .5F : 1.1F;
        face(c, o.add(0, .04, 0), UP, 1.1F, t * .09F * race, t * race, body, f);
        if (c.glow()) for (int k = 0; k < 5; k++) {
            float q = ((t * .09F * race + k / 5F) % 1);
            Vec3 at = o.add(0, .2 + q * 2, 0);
            float a0 = f * Mth.sin(q * Mth.PI);
            c.ring(at, UP, .75F - q * .35F, .045F, 0, Mth.TWO_PI, body, .8F * a0);
            c.ring(at, UP, .75F - q * .35F, .015F, 0, Mth.TWO_PI, PALE, a0);
        }
        motes(c, o, .7F, 2.2F, a.seed(), 14, friend ? .03F : .12F, t, friend ? PALE : GOLD, .7F * f);
    }

    private static boolean minimal() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.options.particles().get() == ParticleStatus.MINIMAL;
    }

    private static float fade(float age, float life, float in, float out) {
        if (age < 0 || age >= life) return 0;
        return (in > 0 ? smooth(0, in, age) : 1) * (out > 0 ? 1 - smooth(life - out, life, age) : 1);
    }

    // ------------------------------------------------------------------
    // Ultimates (time/TimeUltimates)
    // ------------------------------------------------------------------

    /**
     * Ten Past Ten ({@code TimeUltimates.TenPastTen}): stopped time round the foe (motes hanging perfectly still, a cold
     * clock under it with its hands at ten past ten, a cage of still rings), a cut of light left hanging across the foe
     * at every step, all of them flashing at once on the snap, and the clock shattering into its hour marks.
     */
    static void tenPastTen(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing();
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 7 + 2;
        int stop = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.STOP,
                cut = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.CUT,
                cuts = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.CUTS,
                every = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.EVERY,
                snap = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.SNAP;
        Vec3 feet = foe != null ? foe.getPosition(c.partial) : base;
        Vec3 mid = feet.add(0, h * .55, 0);
        float still = UltArt.window(t, stop, snap + 1, 3, 1);
        if (still > 0) {
            face(c, base.add(0, .06, 0), UP, 2.4F, 10 / 12F, 10 / 60F, VIOLET, still);
            motes(c, base, 3.2F, 3, seed, 26, 0, 0, ICE, still * .9F);
            for (int i = 0; i < 3; i++) {
                Vec3 axis = new Vec3(Math.cos(i * 2.1), .5, Math.sin(i * 2.1)).normalize();
                if (c.glow()) c.ring(mid, axis, .9F + .1F * i, .025F, 0, Mth.TWO_PI, ICE, still * .6F);
            }
            if (c.soft()) c.shell(mid, 3, 2.4F, 3, Mth.PI, DUSK, still * .12F, .3F, Canvas.PLAIN, 0);
        }
        // The cuts: a seam of light across the foe from each step, hanging there until the snap.
        for (int i = 0; i < cuts; i++) {
            float at = cut + i * every + 1;
            if (t < at) break;
            float flash = t >= snap ? 1 - smooth(snap, snap + 8, t) : 1;
            if (flash <= 0) continue;
            Vec3 from = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.step(base, facing, i).add(0, 1.2, 0);
            Vec3 dir = mid.subtract(from).normalize();
            Vec3 a0 = mid.subtract(dir.scale(1.3)).add(0, (i % 2 == 0 ? .5 : -.4), 0), a1 = mid.add(dir.scale(1.3)).add(0, (i % 2 == 0 ? -.5 : .4), 0);
            float grow = smooth(at, at + 2, t);
            float boost = t >= snap ? 1 + 2 * (1 - smooth(snap, snap + 4, t)) : 1;
            seam(c, a0, a0.lerp(a1, grow), .05F * boost, t >= snap ? PALE : GOLD, flash * .9F);
        }
        // The snap: every cut lands, the clock breaks into its hour marks, a ring runs out.
        if (t >= snap) {
            float age = t - snap, f = 1 - smooth(6, 30, age);
            if (c.glow() && age < 6) c.glow(mid, 2.2F * (1 - age / 6), PALE, 1 - age / 6);
            for (int i = 0; i < 12; i++) {
                float ang = i * Mth.TWO_PI / 12;
                Vec3 dir = new Vec3(Mth.cos(ang), .3 + .2 * hash(seed, i), Mth.sin(ang));
                Vec3 p = base.add(Mth.cos(ang) * 2.2, .1, Mth.sin(ang) * 2.2).add(dir.scale(age * .25)).add(0, -.01 * age * age, 0);
                seam(c, p, p.add(dir.scale(.3)), .03F, i % 3 == 0 ? PALE : VIOLET, f);
            }
            if (c.glow()) c.ring(base.add(0, .08, 0), UP, .5F + 6 * smooth(0, 12, age), .06F, 0, Mth.TWO_PI, VIOLET, f * (1 - smooth(0, 14, age)));
        }
    }

    /** Second Chance's mark (re-sent each second; the second in the seed): a gold clock on the ground, its hands turning backward. */
    static void markUlt(Canvas c, Active a, float t) {
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.time.TimeUltimates.SecondChance.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float now = c.tick() % 24000 + c.tickPartial();
        face(c, a.origin().add(0, .06, 0), UP, 1.3F, -(now / 2400F) % 1, -(now / 120F) % 1, GOLD, f * .8F);
        motes(c, a.origin(), 1.2F, 2.2F, 41, 10, -.01F, now, AMBER, f * .6F);
    }

    /**
     * A rewind (seed 0): a violet trail drawn from where they were back to the mark, ghosts along it newest first, and
     * the mark's clock spinning back; or (seed 1) the hours given back, a gold pulse where they stand.
     */
    static void rewindUlt(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 12);
        if (a.seed() == 1) {
            face(c, a.origin().add(0, .06, 0), UP, .5F + 1.5F * smooth(0, 10, t), -t / 20F, -t / 6F, GOLD, f);
            if (c.glow()) c.glow(a.origin().add(0, 1, 0), 1.2F * (1 - smooth(0, 10, t)), PALE, f);
            return;
        }
        Vec3 from = a.origin().add(0, 1, 0), to = a.target().add(0, 1, 0);
        float k = smooth(0, 8, t);
        seam(c, from.lerp(to, k), from, .06F, VIOLET, f);
        face(c, a.target().add(0, .06, 0), UP, 1.4F, -t / 8F, -t / 2F, VIOLET, f);
        if (c.glow() && t < 8) c.glow(to, 1.2F * (1 - t / 8), PALE, 1 - t / 8);
    }

    /**
     * Borrowed Hours on a body (bound; re-sent every three seconds): seed 0, a friend, a gold clock under their feet with
     * its hands racing; seed 1, a foe, a violet clock over its head with its hands barely crawling.
     */
    static void hours(Canvas c, Active a, float t) {
        net.minecraft.world.entity.Entity body = a.bound(c);
        if (body == null) return;
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 3, 6), now = c.tick() % 24000 + c.tickPartial();
        if (a.seed() == 0) {
            face(c, body.getPosition(c.partial).add(0, .06, 0), UP, .7F, (now / 40F) % 1, (now / 6F) % 1, GOLD, f);
            motes(c, body.getPosition(c.partial), .6F, h, body.getId(), 6, .08F, now, AMBER, f * .7F);
        } else {
            face(c, body.getPosition(c.partial).add(0, h + .5, 0), UP, .4F, (now / 9600F) % 1, (now / 1600F) % 1, VIOLET, f);
        }
    }

    // ------------------------------------------------------------------
    // Power combos (combo/ThousandThunders)
    // ------------------------------------------------------------------

    /**
     * Thousand Thunders, the time-bender's half: space folds open round the foe, one seam after another, each tearing
     * into a lens of gold with violet folded space inside it as a copy of the electrokinetic steps out of it; a clock
     * under the foe counts the moment down to the strike, motes hang dead still round it, and at the strike the clock
     * snaps and a ring of gold runs out. After it each fold pinches shut behind its copy. Origin the foe's feet, target
     * the electrokinetic's feet, scale the foe's height.
     */
    static void thunderFold(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 1, 6);
        Vec3 foe = a.origin(), electro = a.target();
        float h = Math.max(.8F, a.scale());
        int copies = com.jayptucker.heroesevolved.combo.ThousandThunders.COPIES,
                step = com.jayptucker.heroesevolved.combo.ThousandThunders.STEP,
                charge = com.jayptucker.heroesevolved.combo.ThousandThunders.CHARGE,
                land = com.jayptucker.heroesevolved.combo.ThousandThunders.LAND;
        float radius = (float) com.jayptucker.heroesevolved.combo.ThousandThunders.RADIUS;
        for (int i = 0; i < copies; i++) {
            int open = com.jayptucker.heroesevolved.combo.ThousandThunders.opens(i),
                    leave = com.jayptucker.heroesevolved.combo.ThousandThunders.leaves(i);
            if (t < open - 2) continue;
            Vec3 spot = com.jayptucker.heroesevolved.combo.ThousandThunders.spot(foe, electro, i);
            Vec3 in = foe.subtract(spot).multiply(1, 0, 1);
            in = in.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : in.normalize();
            Vec3 across = new Vec3(-in.z, 0, in.x);
            // The seam: a line of gold down where the fold will open, two ticks before it does.
            float seamIn = smooth(open - 2, open, t), shut = smooth(leave, leave + 4, t);
            float wide = smooth(open, open + step, t) * (1 - shut);
            float lens = .5F * wide, height = 2.15F, alpha = f * seamIn * (1 - shut * .9F);
            if (alpha <= .01F) continue;
            int rows = minimal() ? 4 : 8;
            Vec3 prevL = null, prevR = null;
            for (int k = 0; k <= rows; k++) {
                float u = k / (float) rows;
                double bow = Mth.sin(Mth.PI * u) * lens;
                Vec3 mid = spot.add(0, .02 + height * u, 0);
                Vec3 l = mid.add(across.scale(-bow)), r = mid.add(across.scale(bow));
                if (prevL != null) {
                    seam(c, prevL, l, .045F, GOLD, alpha);
                    if (lens > .02F) seam(c, prevR, r, .045F, GOLD, alpha);
                }
                // Folded space inside: violet threads across the lens.
                if (lens > .05F && c.glow() && k > 0 && k < rows) c.line(l, r, .03F, VIOLET, .4F * alpha, .4F * alpha);
                prevL = l;
                prevR = r;
            }
            // The flash as it tears, and a face held at ten past ten under the copy while it stands there.
            if (c.glow() && t >= open && t < open + 5) c.glow(spot.add(0, 1.1, 0), 1.2F, PALE, f * (1 - smooth(open, open + 5, t)));
            float stand = smooth(open + 2, open + step + 2, t) * (1 - smooth(leave - 2, leave + 2, t));
            face(c, spot.add(0, .04, 0), UP, .62F, STOP_HOUR, STOP_MINUTE, GOLD, .7F * f * stand);
            if (c.glow() && t >= leave && t < leave + 4) c.glow(spot.add(0, 1, 0), .8F, GOLD, f * (1 - smooth(leave, leave + 4, t)));
        }
        // The ring the folds stand on, drawn round as each opens.
        float laid = smooth(com.jayptucker.heroesevolved.combo.ThousandThunders.FOLD, charge, t);
        if (c.glow() && laid > 0) {
            float ringF = f * (1 - smooth(land, land + 10, t));
            Vec3 ground = foe.add(0, .05, 0);
            c.ring(ground, UP, radius, .05F, 0, Mth.TWO_PI * laid, GOLD, .55F * ringF);
            c.ring(ground, UP, radius, .016F, 0, Mth.TWO_PI * laid, PALE, .7F * ringF);
        }
        // The clock under the foe counting the moment down: its minute hand sweeps round to twelve at the strike.
        float count = smooth(charge - 8, charge, t) * (1 - smooth(land, land + 3, t));
        float minute = Math.clamp((t - (charge - 8)) / (land - (charge - 8)), 0, 1);
        face(c, foe.add(0, .06, 0), UP, 1.15F, STOP_HOUR, minute, minute > .8F ? PALE : AMBER, .9F * f * count);
        motes(c, foe, 1.2F, h + .6F, a.seed(), 14, 0, t, PALE, .7F * f * smooth(charge - 6, charge, t) * (1 - smooth(land, land + 2, t)));
        // The snap: the moment lets go and a ring of gold runs out from the foe.
        if (t >= land && t < land + 10 && c.glow()) {
            float k = smooth(land, land + 10, t), g = f * (1 - k);
            c.ring(foe.add(0, .08, 0), UP, .6F + radius * 1.6F * k, .09F, 0, Mth.TWO_PI, GOLD, .8F * g);
            c.ring(foe.add(0, h * .55, 0), UP, .4F + radius * k, .05F, 0, Mth.TWO_PI, PALE, .6F * g);
        }
    }

    // ------------------------------------------------------------------
    // Power combos (combo/IceAge, combo/Elsewhen)
    // ------------------------------------------------------------------

    /** The time-bender's casting hand toward {@code toward}: the visible hand in first person, the model's otherwise. */
    private static Vec3 palm(Canvas c, net.minecraft.world.entity.Entity owner, Vec3 toward) {
        Minecraft mc = Minecraft.getInstance();
        if (owner == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 aim = owner.getViewVector(c.partial), right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
            return c.camera().add(aim.scale(.7)).add(right.scale(.38)).subtract(right.cross(aim).scale(.35));
        }
        Vec3 dir = toward.subtract(owner.getEyePosition(c.partial));
        dir = dir.lengthSqr() < 1e-4 ? owner.getViewVector(c.partial) : dir.normalize();
        return owner instanceof net.minecraft.world.entity.LivingEntity body ? TimeGeometry.hand(body, dir, c.partial) : owner.getEyePosition(c.partial);
    }

    /** The clock's hands thrown out as twelve hour marks when a moment breaks, and a ring running out. */
    private static void breakClock(Canvas c, Vec3 base, float r, float age, float f, int seed, float[] body) {
        float g = f * (1 - smooth(6, 26, age));
        for (int i = 0; i < 12; i++) {
            float ang = i * Mth.TWO_PI / 12;
            Vec3 dir = new Vec3(Mth.cos(ang), .3 + .25 * hash(seed, i), Mth.sin(ang));
            Vec3 p = base.add(Mth.cos(ang) * r, .1, Mth.sin(ang) * r).add(dir.scale(age * .22)).add(0, -.01 * age * age, 0);
            seam(c, p, p.add(dir.scale(.3)), .03F, i % 3 == 0 ? PALE : body, g);
        }
        if (c.glow() && age < 12) {
            float k = smooth(0, 12, age);
            c.ring(base.add(0, .02, 0), UP, r + 4.5F * k, .08F, 0, Mth.TWO_PI, GOLD, .8F * f * (1 - k));
            c.ring(base.add(0, .02, 0), UP, r + 4.5F * k, .025F, 0, Mth.TWO_PI, PALE, .8F * f * (1 - k));
        }
    }

    /**
     * Ice Age, the time-bender's half: a crown flicked forward sends a seam of gold to the foe; a clock is drawn round
     * under it and snaps in with its hands racing, faster and faster, while amber rings climb a column of hurried time
     * round the glacier and sand pours through it; at the snap the hands race backward, violet rings fall in on the ice
     * from all round and the moment flashes; at the blow the clock breaks into its hour marks. Origin the foe's feet,
     * target the cryokinetic's, scale the foe's height, seed its id; the size is {@code IceAge}'s.
     */
    static void iceAgeClock(Canvas c, Active a, float t) {
        if (c.solid()) return;
        var owner = a.bound(c);
        var foe = c.level.getEntity(a.seed());
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        int hurried = com.jayptucker.heroesevolved.combo.IceAge.HURRIED, snap = com.jayptucker.heroesevolved.combo.IceAge.SNAP,
                land = com.jayptucker.heroesevolved.combo.IceAge.LAND;
        float R = com.jayptucker.heroesevolved.combo.IceAge.radius(width) + .35F, H = com.jayptucker.heroesevolved.combo.IceAge.height(h);
        int seed = a.seed() * 7 + 4;
        Vec3 base = feet.add(0, .06, 0), mid = feet.add(0, h * .55, 0);
        // The flick: a seam of gold from the hand to the foe.
        if (owner != null && t < hurried + 4) {
            Vec3 hand = palm(c, owner, mid);
            float k = smooth(1, 5, t), g = f * (1 - smooth(hurried, hurried + 4, t));
            seam(c, hand, hand.lerp(mid, k), .04F, GOLD, g);
            if (c.glow()) c.glow(hand, .18F, PALE, g);
        }
        // The clock: its rim drawn round first (the plan), then the face snaps in with its hands running.
        float live = f * (1 - smooth(land, land + 2, t));
        float sweep = Mth.TWO_PI * smooth(2, hurried - 2, t);
        if (sweep > 0 && sweep < Mth.TWO_PI - 1e-3F) {
            if (c.soft()) c.ring(base, UP, R, .1F, 0, sweep, BRONZE, .3F * live);
            if (c.glow()) {
                c.ring(base, UP, R, .2F, 0, sweep, DEEP, .3F * live);
                c.ring(base, UP, R, .055F, 0, sweep, AMBER, .85F * live);
                c.ring(base, UP, R, .018F, 0, sweep, PALE, .8F * live);
            }
        }
        float in = smooth(hurried - 3, hurried, t);
        if (in > 0) {
            // Faster and faster while time is hurried; at the snap they race back to where they began and stop.
            float since = Math.max(0, Math.min(t, snap) - (hurried - 3)), turns = since * .05F + since * since * .012F;
            float minute = t < snap ? turns : turns * (1 - smooth(snap, land, t));
            face(c, base, UP, R, minute / 12, minute, t < snap ? AMBER : VIOLET, live * in);
            if (c.soft()) c.disc(base.add(0, -.01, 0), UP, R * 1.02F, BRONZE, .12F * live * in, 0);
            if (c.glow() && t < hurried + 6) {
                float k = smooth(hurried - 3, hurried + 6, t);
                c.ring(base, UP, R * (1 + .6F * k), .05F * (1 - k) + .01F, 0, Mth.TWO_PI, GOLD, .9F * (1 - k) * f);
                c.glow(base.add(0, .1, 0), .3F + .4F * (1 - k), PALE, .6F * (1 - k) * f);
            }
        }
        // The hurried time: amber rings climbing a column round the glacier, quicker as it goes, and sand pouring through.
        float hurry = f * smooth(hurried - 2, hurried + 2, t) * (1 - smooth(snap, snap + 2, t));
        if (hurry > .01F) {
            int rings = minimal() ? 2 : 4;
            float since = Math.max(0, t - (hurried - 2)), climbed = since * .05F + since * since * .003F;
            for (int i = 0; i < rings; i++) {
                float u = (climbed + i / (float) rings) % 1, a0 = hurry * Mth.sin(u * Mth.PI);
                Vec3 at = feet.add(0, .1 + H * u, 0);
                float r = R * (1 - .35F * u);
                if (c.soft()) c.ring(at, UP, r, .07F, 0, Mth.TWO_PI, BRONZE, .22F * a0);
                if (c.glow()) {
                    c.ring(at, UP, r, .14F, 0, Mth.TWO_PI, AMBER, .3F * a0);
                    c.ring(at, UP, r, .04F, 0, Mth.TWO_PI, GOLD, .8F * a0);
                    c.ring(at, UP, r, .013F, 0, Mth.TWO_PI, PALE, .8F * a0);
                }
            }
            motes(c, feet, R * .9F, H + .5F, seed, 18, .3F, t, GOLD, hurry * .8F);
        }
        // The snap back: violet rings falling in on the ice from all round, and a flash.
        if (t >= snap && t < land + 3) {
            float k = smooth(snap, land, t), g = f * (1 - smooth(land, land + 3, t));
            for (int i = 0; i < 3; i++) {
                Vec3 at = feet.add(0, H * (.2 + .3 * i), 0);
                float r = (R + 2.2F) * (1 - k) + R * .55F * k;
                if (c.soft()) c.ring(at, UP, r, .08F, 0, Mth.TWO_PI, DUSK, .3F * g);
                if (c.glow()) {
                    c.ring(at, UP, r, .16F, 0, Mth.TWO_PI, DEEP, .4F * g);
                    c.ring(at, UP, r, .05F, 0, Mth.TWO_PI, VIOLET, .9F * g);
                    c.ring(at, UP, r, .016F, 0, Mth.TWO_PI, PALE, g);
                }
            }
            if (c.glow() && t < snap + 4) c.glow(mid, 2.2F, PALE, f * (1 - smooth(snap, snap + 4, t)));
        }
        if (t >= land) breakClock(c, base, R, t - land, fade(t - land, life - land, 0, 12), seed, VIOLET);
    }

    /**
     * Elsewhen, the time-bender's half: as each breach opens a clock appears in its mouth, facing the foe, its hands
     * spinning backward and slowing until each stops at its own hour; a seam runs from the hand to each as it is set. As
     * the past selves step out the clocks flash away; each self walks in over a small stopped clock, a violet seam behind
     * it, while motes hang still round the foe; at the blow every moment lands at once and the hour marks are thrown out.
     * Origin the foe's feet, target where Vibe stood, scale the foe's height, seed its id; places are {@code Elsewhen}'s.
     */
    static void elsewhenClocks(Canvas c, Active a, float t) {
        if (c.solid()) return;
        var owner = a.bound(c);
        var foe = c.level.getEntity(a.seed());
        Vec3 origin = a.origin(), vibe = a.target();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        int set = com.jayptucker.heroesevolved.combo.Elsewhen.SET, step = com.jayptucker.heroesevolved.combo.Elsewhen.STEP,
                rush = com.jayptucker.heroesevolved.combo.Elsewhen.RUSH, land = com.jayptucker.heroesevolved.combo.Elsewhen.LAND;
        int seed = a.seed() * 5 + 9;
        float r = com.jayptucker.heroesevolved.combo.Elsewhen.mouthHalfWidth(width) * .8F;
        for (int i = 0; i < com.jayptucker.heroesevolved.combo.Elsewhen.BREACHES; i++) {
            int open = com.jayptucker.heroesevolved.combo.Elsewhen.opens(i);
            if (t < open + 1) continue;
            Vec3 spot = com.jayptucker.heroesevolved.combo.Elsewhen.spot(origin, vibe, i);
            Vec3 n = origin.subtract(spot).multiply(1, 0, 1).normalize();
            Vec3 mouth = com.jayptucker.heroesevolved.combo.Elsewhen.mouth(spot, h).add(n.scale(-.05));
            // Each its own moment: hands spinning backward, slowing, stopped at its hour by the time the clocks are set.
            float hour = ((11 - i * 3) % 12) / 12F, left = Math.max(0, set - t), minute = .018F * left * left;
            float in = smooth(open + 1, open + 4, t), out = smooth(step - 1, step + 3, t);
            face(c, mouth, n, r, hour + minute / 12, minute, VIOLET, f * in * (1 - out));
            // The seam from the hand while it is set.
            if (owner != null && t >= open + 1 && t < open + 9) {
                float g = f * smooth(open + 1, open + 3, t) * (1 - smooth(open + 6, open + 9, t));
                Vec3 hand = palm(c, owner, mouth);
                seam(c, hand, hand.lerp(mouth, smooth(open + 1, open + 3, t)), .03F, VIOLET, g * .8F);
            }
            if (c.glow() && t >= step && t < step + 5) c.glow(mouth, r * 1.6F, PALE, f * (1 - smooth(step, step + 5, t)));
            // The trail each past self leaves, and the stopped clock it walks over.
            if (t >= step && t < land + 6) {
                Vec3 self = com.jayptucker.heroesevolved.combo.Elsewhen.self(origin, vibe, i, Math.min(t, land));
                float g = f * smooth(step, step + 2, t) * (1 - smooth(land, land + 6, t));
                seam(c, spot.add(0, .05, 0), self.add(0, .05, 0), .03F, VIOLET, g * .7F);
                face(c, self.add(0, .05, 0), UP, .45F, hour, 0, VIOLET, g * .7F * (1 - smooth(rush, land, t)));
            }
        }
        // Stillness round the foe while its past walks in.
        motes(c, origin, 2.4F, h + .6F, seed, 16, 0, t, PALE, .7F * f * smooth(step, step + 4, t) * (1 - smooth(land, land + 3, t)));
        // The blow: every moment at once.
        if (t >= land) {
            float age = t - land;
            if (c.glow() && age < 6) c.glow(origin.add(0, h * .55, 0), 2.4F * (1 - age / 6), PALE, f * (1 - age / 6));
            breakClock(c, origin.add(0, .06, 0), 1.2F, age, fade(age, life - land, 0, 12), seed, VIOLET);
        }
    }

    // ------------------------------------------------------------------
    // The actives added in December 2026: Stopped Clock, Shortcut, Take It Back
    // ------------------------------------------------------------------

    /**
     * Stopped Clock: you outside time. A shell of glass round the body, three clock faces turned on tilted axes like a
     * gyroscope that has stopped dead (their hands at ten past ten), a face flat under the feet and motes hanging still.
     * The plan first, as every build of this kit: the rims are drawn round, then the marks and hands snap in with a ring
     * thrown out along the ground. Re-sent every second; the newer sending, or time catching up, takes its place.
     */
    private static void clock(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, CLOCK_ENDS, a.start() + (long) t)) return;
        boolean first = a.scale() > TimeGeometry.CLOCK_FIRST;
        float r = Math.max(.8F, first ? a.scale() - TimeGeometry.CLOCK_FIRST : a.scale()), f = fade(t, a.piece().ticks, first ? 0 : 2, 6);
        Vec3 feet = a.at(c), mid = feet.add(0, .95, 0);
        // Dimmed when it is round the camera: in first person you stand inside it.
        float close = near(c, mid, .8F, 3);
        f *= close;
        float build = first ? 6 : 0, sweep = build <= 0 ? Mth.TWO_PI : Mth.TWO_PI * smooth(0, build * .7F, t);
        float in = build <= 0 ? 1 : smooth(build * .6F, build, t);
        for (int k = 0; k < 3; k++) {
            float tilt = k * Mth.PI / 3 + .4F;
            Vec3 axis = new Vec3(Mth.cos(tilt), .55 - .35 * k, Mth.sin(tilt)).normalize();
            if (sweep < Mth.TWO_PI - 1e-3F && c.glow()) {
                c.ring(mid, axis, r, .05F, 0, sweep, VIOLET, .8F * f);
                c.ring(mid, axis, r, .016F, 0, sweep, PALE, .8F * f);
            }
            face(c, mid, axis, r * (.92F - .06F * k), STOP_HOUR, STOP_MINUTE, k == 1 ? ICE : VIOLET, .75F * f * in);
        }
        face(c, feet.add(0, .04, 0), UP, r * 1.15F, STOP_HOUR, STOP_MINUTE, VIOLET, .8F * f * in);
        if (c.glow()) c.shell(mid, r, r * 1.08F, r, Mth.PI, ICE, .09F * f * in, .35F, PLAIN, 0);
        motes(c, feet, r * .95F, 2.1F, a.entity() * 17 + 3, 14, 0, t, ICE, .65F * f * in);
        // The faces landing: a bright ring thrown out across the ground and a flash at the chest.
        if (build > 0 && c.glow() && t >= build * .6F && t < build * 2) {
            float k = smooth(build * .6F, build * 2, t);
            c.ring(feet.add(0, .03, 0), UP, r * (1.1F + .9F * k), .05F * (1 - k) + .01F, 0, Mth.TWO_PI, ICE, .9F * (1 - k) * f);
            c.glow(mid, .4F + .5F * (1 - k), PALE, .6F * (1 - k) * f);
        }
        if (c.soft()) c.disc(feet.add(0, .03, 0), UP, r * 1.15F, DEEP, .14F * f * in, 0);
    }

    /**
     * Time catches up: the shell bursts outward in shards, the faces' hands race forward in gold, and a ring is thrown
     * along the ground. The more shots it gives back (its scale), the more gold streaks leave it.
     */
    private static void clockBreak(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 8), r = (float) TimeGeometry.CLOCK_RADIUS;
        Vec3 feet = a.at(c), mid = feet.add(0, .95, 0);
        float burst = 1 - (float) Math.pow(1 - smooth(0, 6, t), 3);
        f *= near(c, mid, .8F, 3);
        face(c, feet.add(0, .04, 0), UP, r * (1.1F + .5F * burst), STOP_HOUR + t * .08F, STOP_MINUTE + t * .9F, GOLD, f * (1 - burst * .5F));
        breakClock(c, feet, r, t, f, a.seed(), ICE);
        if (!c.glow()) return;
        // The shell in pieces: twelve shards thrown off its surface.
        for (int i = 0; i < 12; i++) {
            float ang = hash(a.seed(), i) * Mth.TWO_PI, rise = (hash(a.seed(), i + 20) - .4F) * 1.4F;
            Vec3 dir = new Vec3(Mth.cos(ang), rise, Mth.sin(ang)).normalize();
            Vec3 at = mid.add(dir.scale(r * (1 + 1.6 * burst))).add(0, -.02 * t * t, 0);
            c.line(at, at.add(dir.scale(.28)), .05F, ICE, .8F * f * (1 - burst * .4F), 0);
            c.line(at, at.add(dir.scale(.28)), .016F, PALE, f, 0);
        }
        int given = Mth.clamp((int) a.scale(), 0, 8);
        for (int i = 0; i < given; i++) {
            float ang = hash(a.seed(), i + 40) * Mth.TWO_PI;
            Vec3 dir = new Vec3(Mth.cos(ang), .1, Mth.sin(ang)).normalize();
            c.line(mid.add(dir.scale(r)), mid.add(dir.scale(r + 3 * burst)), .06F, AMBER, .6F * f, 0);
            c.line(mid.add(dir.scale(r)), mid.add(dir.scale(r + 3 * burst)), .02F, PALE, f, 0);
        }
        c.glow(mid, 1.4F * (1 - smooth(0, 5, t)) + .1F, PALE, .8F * f);
    }

    /**
     * One Shortcut strike. A small violet ring opens in front of the visible hand and swallows the fist; at the same
     * instant a ring opens beside the foe ({@link TimeGeometry#foldSide}, the target) and a fist of gold light drives out
     * of it into the foe. The hit answers: a flash on the struck side, a ring on its plane, chips thrown off it. The last
     * strike (scale over 10) closes a clock round the foe and a seam pulls it to you.
     */
    private static void fold(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 6);
        boolean last = a.scale() > 10;
        net.minecraft.world.entity.Entity foe = a.bound(c);
        Vec3 exit = a.target();
        Vec3 struck = foe != null ? foe.getBoundingBox().getCenter() : exit;
        Vec3 drive = struck.subtract(exit);
        drive = drive.lengthSqr() < 1e-4 ? new Vec3(0, -1, 0) : drive.normalize();
        // The hand's ring: from the caster's visible hand toward where they struck.
        Vec3 hand = a.origin();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.position().distanceToSqr(hand) < 9 && mc.options.getCameraType().isFirstPerson())
            hand = palm(c, mc.player, exit);
        Vec3 look = exit.subtract(hand);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        float open = 1 - (float) Math.pow(1 - smooth(0, 2, t), 3), shut = smooth(5, 10, t);
        float rr = .32F * open * (1 - shut);
        if (rr > .02F) {
            if (c.soft()) { c.ring(hand, look, rr, .06F, 0, Mth.TWO_PI, DUSK, .35F * f); c.ring(exit, drive, rr * 1.5F, .08F, 0, Mth.TWO_PI, DUSK, .35F * f); }
            if (c.glow()) {
                c.ring(hand, look, rr, .07F, 0, Mth.TWO_PI, DEEP, .35F * f);
                c.ring(hand, look, rr, .025F, 0, Mth.TWO_PI, VIOLET, .9F * f);
                c.ring(hand, look, rr, .01F, 0, Mth.TWO_PI, PALE, f);
                c.ring(exit, drive, rr * 1.5F, .1F, 0, Mth.TWO_PI, DEEP, .35F * f);
                c.ring(exit, drive, rr * 1.5F, .035F, 0, Mth.TWO_PI, VIOLET, .9F * f);
                c.ring(exit, drive, rr * 1.5F, .012F, 0, Mth.TWO_PI, PALE, f);
                for (int i = 0; i < 12; i += 3) c.spoke(exit, drive, i * Mth.TWO_PI / 12, rr * 1.2F, rr * 1.5F, .03F, PALE, .9F * f);
            }
        }
        // The fist of light: out of the far ring and into the foe in two ticks.
        float reach = smooth(0, 2, t), back = smooth(3, 7, t);
        if (reach > 0 && back < 1) {
            Vec3 head = exit.lerp(struck, Math.min(1, reach) * .92), tail = exit.lerp(head, back);
            seam(c, tail, head, .09F, GOLD, f * (1 - back));
            if (c.glow()) c.glow(head, .28F, PALE, .9F * f * (1 - back));
        }
        // The hit answers on the struck side.
        if (t >= 2 && c.glow()) {
            float age = t - 2, k = smooth(0, 6, age);
            Vec3 face = struck.subtract(drive.scale(foe != null ? foe.getBbWidth() * .5 : .3));
            c.glow(face, .6F * (1 - k) + .05F, PALE, .9F * f * (1 - k));
            c.ring(face, drive, .2F + .7F * k, .05F * (1 - k) + .01F, 0, Mth.TWO_PI, GOLD, .9F * f * (1 - k));
            if (!minimal()) for (int i = 0; i < 6; i++) {
                float ang = hash(a.seed(), i) * Mth.TWO_PI;
                Vec3 side = drive.cross(UP);
                side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
                Vec3 up = side.cross(drive).normalize();
                Vec3 out = side.scale(Mth.cos(ang)).add(up.scale(Mth.sin(ang))).add(drive.scale(-.6)).normalize();
                Vec3 at = face.add(out.scale(.15 + age * .16)).add(0, -.012 * age * age, 0);
                c.line(at, at.add(out.scale(.12)), .025F, i % 2 == 0 ? PALE : AMBER, f * (1 - k), 0);
            }
        }
        if (!last || foe == null) return;
        // The last: a clock closes round the foe, and a seam pulls it to you.
        Vec3 feet = foe.getPosition(c.partial);
        float g = f * smooth(1, 4, t);
        face(c, feet.add(0, .05, 0), UP, .9F * (1 - .4F * smooth(4, 12, t)), STOP_HOUR, STOP_MINUTE + t * .05F, VIOLET, g);
        if (t >= 2 && t < 10) seam(c, struck, struck.lerp(hand, smooth(2, 6, t)), .04F, VIOLET, g * (1 - smooth(7, 10, t)));
    }

    /**
     * Take It Back: the foe wound back four seconds. Where it was (target) a violet clock spins backward and shrinks
     * away; a seam runs back along to where it stands now (origin, its feet then), and a second clock there spins back
     * and stops dead as it arrives. Motes fall upward: time running the wrong way.
     */
    private static void back(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 8), h = Math.max(.8F, a.scale());
        Vec3 then = a.at(c), was = a.target();
        float spin = Math.max(0, 1 - t / 10F);
        float minute = -(1 - spin * spin) * 2.5F;
        // Where it was: a clock spinning back, shrinking away.
        float leave = smooth(2, 10, t);
        face(c, was.add(0, h * .55, 0), c.camera().subtract(was).normalize(), .7F * (1 - leave) + .05F, STOP_HOUR + minute / 12, minute, VIOLET, f * (1 - leave));
        // The way back.
        if (was.distanceToSqr(then) > .04 && t < 10) {
            float k = smooth(0, 6, t);
            seam(c, was.add(0, h * .5, 0), was.lerp(then, k).add(0, h * .5, 0), .05F, VIOLET, f * (1 - smooth(6, 10, t)));
        }
        // Where it is now: a clock that spins back and stops at ten past ten as it lands.
        float land = smooth(3, 7, t);
        face(c, then.add(0, .05, 0), UP, .95F, STOP_HOUR + minute / 12, STOP_MINUTE + minute, VIOLET, f * land);
        if (c.glow() && t >= 5 && t < 12) {
            float k = smooth(5, 12, t);
            c.ring(then.add(0, .04, 0), UP, .95F + 1.4F * k, .05F * (1 - k) + .01F, 0, Mth.TWO_PI, ICE, .8F * f * (1 - k));
            c.glow(then.add(0, h * .55, 0), .6F * (1 - k), PALE, .7F * f * (1 - k));
        }
        motes(c, then, .7F, h + .4F, a.seed(), 10, -.05F, t, ICE, .6F * f);
    }
}
