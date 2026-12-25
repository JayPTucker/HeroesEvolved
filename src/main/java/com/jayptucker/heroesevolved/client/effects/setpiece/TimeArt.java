package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.client.effects.GuestClocks;
import com.jayptucker.heroesevolved.client.effects.TimeGhosts;
import com.jayptucker.heroesevolved.client.effects.TimeVeilClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combo.Elsewhen;
import com.jayptucker.heroesevolved.combo.IceAge;
import com.jayptucker.heroesevolved.combo.ThousandThunders;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SecondSelf;
import com.jayptucker.heroesevolved.time.TimeGeometry;
import com.jayptucker.heroesevolved.time.TimeUltimates;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * What Space-Time does to the world, in {@link TimeShapes}'s clockwork: whatever has stopped is violet, with its hands at ten past ten;
 * whatever is running, hurried or yours is gold; a road through space is a hole that pinches shut, a seam, and a clock that opens
 * where somebody is now. The seconds themselves, the dial and the sword's cuts are {@link SecondArt}'s; the ground a field covers is
 * {@link TimeFieldArt}'s.
 */
final class TimeArt {
    static final float[] GOLD = TimeShapes.GOLD, VIOLET = TimeShapes.VIOLET;
    /** Somebody stopped is let go, or stopped again. */
    private static final Set<Piece> STILL_ENDS = Set.of(Piece.TIME_STASIS, Piece.TIME_RELEASE);
    /** A Stopped Clock's hour gives way to the next sending of itself, or to time catching up. */
    private static final Set<Piece> CLOCK_ENDS = Set.of(Piece.TIME_CLOCK, Piece.TIME_CLOCK_BREAK);

    private TimeArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case TIME_STASIS -> stasis(c, a, t);
            case TIME_RELEASE -> release(c, a, t);
            case TIME_ANCHOR -> anchor(c, a, t);
            case TIME_SECOND -> wayBack(c, a, t);
            case TIME_SEAL -> seal(c, a, t);
            case TIME_SEAL_BREAK -> sealBreak(c, a, t);
            case TIME_CUT -> cut(c, a, t);
            case TIME_SNAP -> snap(c, a, t);
            case TIME_MARK -> known(c, a, t);
            case TIME_FORWARD -> forward(c, a, t);
            case TIME_SPLIT -> split(c, a, t);
            case TIME_OTHER -> other(c, a, t);
            case TIME_CLOCK -> clock(c, a, t);
            case TIME_CLOCK_BREAK -> clockBreak(c, a, t);
            case TIME_FOLD -> reach(c, a, t);
            case TIME_BACK -> back(c, a, t);
            case TIME_HOLE -> hole(c, a.origin(), a.target(), t, clamp(a.scale(), .5F, 1.6F), 1);
            case TIME_TAKES -> takes(c, a, t);
            case TIME_BURST -> burst(c, a, t);
            case TIME_ROAD -> road(c, a, t);
            case TIME_ARRIVE -> arrive(c, a, t);
            case TIME_PULSE -> pulse(c, a, t);
            default -> { }
        }
    }

    /** As {@link TimeShapes#face}, for others who draw with this power's clock: warm colours run, cold ones have stopped. */
    static void face(Canvas c, Vec3 at, Vec3 axis, float r, float hour, float minute, float[] body, float alpha) {
        TimeShapes.face(c, at, axis, r, hour, minute, body[0] > body[2], alpha);
    }

    // ---- Guests: the clock under the feet of whoever moves in a traveller's time

    static boolean guestsLive() { return GuestClocks.live() || TimeGhosts.mark(1) != null; }

    /**
     * Every guest's clock ({@link GuestClocks}): a face flat under their feet, its hands running, because theirs do. Its marks go down one
     * at a time as they join and the rim closes through them; it shrinks away when they leave. Hidden from anyone for whom the guest is.
     */
    static void guests(Canvas c) {
        if (c.solid() || c.level == null) return;
        long now = c.level.getGameTime();
        Vec3 back = TimeGhosts.mark(c.partial);
        if (back != null) {
            // Yours alone: where letting go would put you, and its hands run the way you'd be going.
            float run = -(float) (c.now() % 1200) / 10;
            TimeShapes.face(c, back.add(0, .05, 0), UP, .72F, run / 12, run, true, .9F);
            marks(c, back.add(0, .05, 0), UP, .8F, .08F, .03F, 0, true, .6F);
        }
        for (var clock : GuestClocks.clocks()) {
            Entity guest = c.level.getEntity(clock.entity);
            if (guest != null && (guest.isInvisible() || TimeVeilClient.hidden(guest))) continue;
            Vec3 feet = clock.gone >= 0 || guest == null ? clock.last : guest.getPosition(c.partial);
            if (feet == null || feet.distanceToSqr(c.camera()) > 96 * 96) continue;
            float age = now - clock.since + c.partial, going = clock.gone < 0 ? 0 : Math.min(1, (now - clock.gone + c.partial) / GuestClocks.GONE), alpha = 1 - going * going, r = .82F * (1 - .35F * going);
            if (alpha <= .01F) continue;
            Vec3 at = new Vec3(feet.x, clock.ground + .04, feet.z);
            float build = GuestClocks.BUILD, in = smooth(build * .55F, build, age), minute = (float) (c.now() % 480) / 40F;
            if (in < 1) arc(c, at, UP, r, .06F, smooth(0, build * .8F, age), true, alpha * (1 - in));
            TimeShapes.face(c, at, UP, r, minute / 12, minute, true, alpha * in);
            // They are the only thing here that isn't what the rest is: a stopped rim outside the running one.
            if (clock.stopped) marks(c, at, UP, r * 1.12F, .07F, .03F, 0, false, alpha * in);
            if (age >= build * .7F && age < build * 2) tick(c, at, UP, (age - build * .7F) * 1.4F, true, r * 1.1F, alpha);
        }
    }

    /**
     * The power's mark lying on the ground, for whoever else uses it (Sylar splitting himself, InheritanceArt#copy): the
     * gold clock, inside a violet ring that turns the other way. {@code drawn}: how much of the rim there is yet, then the
     * face in it; {@code lit}: 0 waiting to 1 someone stands in it.
     */
    static void mark(Canvas c, Vec3 at, float r, float drawn, float hour, float minute, float lit, float alpha) {
        if (alpha <= .003F || drawn <= 0) return;
        float in = smooth(.55F, 1, drawn), sweep = Math.min(1, drawn * 1.4F), glow = alpha * (.5F + .5F * lit), turn = minute * PI;
        if (c.soft()) {
            // Its colours laid down plain first, on something dark: on pale ground the light alone comes out white.
            c.disc(at.add(0, -.015, 0), UP, r * 1.4F, DUSK, .72F * alpha * in, .3F * alpha * in);
            c.ring(at, UP, r, .075F, 0, TWO_PI * sweep, AMBER, .9F * alpha);
            for (int i = 0; i < 3; i++) c.ring(at, UP, r * 1.34F, .06F, turn + i * TWO_PI / 3, turn + i * TWO_PI / 3 + 1.35F, VIOLET, .9F * alpha * in);
        }
        if (in < 1) arc(c, at, UP, r, .09F, sweep, true, alpha * (1 - in));
        TimeShapes.face(c, at, UP, r, hour, minute, true, glow * in);
        marks(c, at, UP, r * 1.12F, .06F * r, .03F, 0, true, glow * in * .7F);
        if (!c.glow() || in <= 0) return;
        for (int i = 0; i < 3; i++) {
            float from = turn + i * TWO_PI / 3;
            c.ring(at, UP, r * 1.34F, .12F, from, from + 1.35F, DEEP, .35F * glow * in);
            c.ring(at, UP, r * 1.34F, .045F, from, from + 1.35F, VIOLET, .6F * glow * in);
        }
        if (lit > .01F) {
            c.disc(at, UP, r * 1.05F, AMBER, .42F * lit * alpha, .08F * lit * alpha);
            c.ring(at, UP, r * 1.06F, .07F, 0, TWO_PI, GOLD, .75F * lit * alpha);
        }
    }

    // ---- Stopped

    /**
     * Somebody who has stopped: the clock at their feet, and round them the arc of what is left of it, when that is known (the seed is
     * how long is left and how long it was, {@link TimeGeometry#stopped}; 0 when a hand is holding them and might not let go).
     */
    private static void stasis(Canvas c, Active a, float t) {
        if (c.solid() || SetPieceClient.superseded(a, STILL_ENDS, a.start() + (long) t)) return;
        int held = a.seed() >> 8, left = a.seed() & 255;
        float all = held > 0 ? left : 16;
        if (t >= all) return;
        Entity body = a.bound(c);
        float tall = Math.max(.6F, a.scale()), wide = body == null ? tall * .35F : body.getBbWidth();
        Vec3 feet = a.at(c);
        float f = (held > left ? 1 : unit((t + 1) / 2)) * unit((all - t) / 3) * (.25F + .75F * clear(c, feet.add(0, tall * .5, 0), 1, 2.6F));
        cage(c, feet, tall, wide, held > left ? 9 : held > 0 ? t : 9, held > 0 ? (left - t) / held : -1, f);
        motes(c, feet, wide * .8F + .4F, tall * 1.1F, 9, a.entity() * 31 + 7, 0, 0, false, .85F * f);
    }

    /** Stopped time lets go: their clock flies to pieces, and whatever was done to them meanwhile happens, all of it, at once. */
    private static void release(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity body = a.bound(c);
        Vec3 feet = a.at(c);
        float tall = body == null ? 1.8F : body.getBbHeight(), wide = body == null ? .6F : body.getBbWidth(), k = out(t / 7), f = 1 - smooth(5, a.piece().ticks, t);
        int hits = clamp((int) a.scale(), 0, 8);
        letGo(c, feet, .6F + wide * .5F, t, true, a.seed(), 1);
        TimeShapes.face(c, feet.add(0, .05, 0), UP, .7F + wide * .4F + .5F * k, HOUR + t * .05F, MINUTE + t * .6F, true, f * (1 - .6F * k));
        Vec3 look = toward(c, feet);
        for (int i = 0; i < hits; i++) {
            float g = hash(a.seed(), i) * TWO_PI;
            Vec3 way = norm(new Vec3(cos(g), hash(a.seed(), i + 9) - .5, sin(g)).add(look.scale(.6)), look), at = feet.add(0, tall * (.3 + .5 * hash(a.seed(), i + 18)), 0).add(way.scale(wide * .5 + .06));
            tick(c, at, way, t - i * .4F, true, .7F, clear(c, at, .5F, 2));
        }
        if (c.glow() && t < 6) c.glow(feet.add(0, tall * .55, 0), (1 + .15F * hits) * (1 - t / 6) + .2F, PALE, .7F * clear(c, feet.add(0, tall * .5, 0), .5F, 2));
    }

    /**
     * A globe of stopped time: its hours are marked round the middle and up over the top both ways, and the clock across it says ten past
     * ten. Gone the moment it is thrown.
     */
    private static void seal(Canvas c, Active a, float t) {
        if (c.solid()) return;
        for (Vec3 at : SetPieceClient.where(Piece.TIME_SEAL_BREAK)) if (at.equals(a.origin())) return;
        float f = fade(t, a.piece().ticks, 2, 2), r = a.scale();
        Vec3 o = a.origin();
        TimeShapes.face(c, o, UP, r, HOUR, MINUTE, false, .9F * f);
        for (int i = 0; i < 3; i++) {
            Vec3 axis = new Vec3(cos(i * PI / 3), 0, sin(i * PI / 3));
            marks(c, o, axis, r * .97F, .05F * r, .05F, 0, false, .85F * f);
            c.ring(o, axis, r, c.soft() ? .09F : .035F, 0, TWO_PI, c.soft() ? DUSK : VIOLET, (c.soft() ? .4F : .4F) * f);
        }
        if (c.soft()) c.shell(o, r, r, r, PI, DUSK, .2F * f, .3F, PLAIN, 0);
        else c.shell(o, r, r, r, PI, ICE, .08F * f, .1F, PLAIN, 0);
        motes(c, o.add(0, -r * .8, 0), r * .75F, r * 1.6F, 18, (int) (o.x * 13 + o.z * 7), 0, 0, false, .9F * f);
    }

    /** The globe thrown: it turns over, flat side to the front, and goes down its aim, shedding its hours as it does. */
    private static void sealBreak(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = 1 - smooth(life - 7, life, t), r = a.scale(), k = out(t / 11);
        Vec3 o = a.origin(), aim = norm(a.target().subtract(o), UP), at = o.add(aim.scale(7 * k));
        seam(c, o, at, .07F, true, f * (1 - k * .5F));
        for (int i = 0; i < 3; i++) {
            float go = out((t - i * 1.6F) / 11);
            if (go <= 0) continue;
            Vec3 on = o.add(aim.scale(7 * go));
            loop(c, on, aim, r * (.95F - .5F * go), .1F * (1 - .5F * go), true, f * (1 - go * .6F));
            if (i == 0) marks(c, on, aim, r * (.97F - .5F * go), .14F, .06F, t * .05F, true, f * (1 - go * .5F));
        }
        letGo(c, o, r * .8F, t, true, a.seed(), 1);
        if (c.glow() && t < 6) c.glow(o, r * (1 - t / 6), PALE, .8F);
    }

    /**
     * Stopped Clock: you, outside it. The hour you left lies under your feet with its hands at ten past ten, and its marks stand round
     * you where they were when you stepped off, not one of them moving. Re-sent every second.
     */
    private static void clock(Canvas c, Active a, float t) {
        if (c.solid() || SetPieceClient.superseded(a, CLOCK_ENDS, a.start() + (long) t)) return;
        boolean first = a.scale() > TimeGeometry.CLOCK_FIRST;
        float r = Math.max(.8F, first ? a.scale() - TimeGeometry.CLOCK_FIRST : a.scale()), f = fade(t, a.piece().ticks, first ? 0 : 2, 6);
        Vec3 feet = a.at(c), mid = feet.add(0, .95, 0);
        float near = .25F + .75F * clear(c, mid, .8F, 3), in = first ? smooth(3, 7, t) : 1;
        f *= near;
        if (in < 1) arc(c, feet.add(0, .05, 0), UP, r * 1.15F, .1F, unit(t / 5), false, f);
        TimeShapes.face(c, feet.add(0, .05, 0), UP, r * 1.15F, HOUR, MINUTE, false, f * in);
        for (int i = 0; i < 12; i++) {
            // Upright, like stones: each stood up out of the rim as the clock stopped.
            float g = i * TWO_PI / 12, tall = (i % 3 == 0 ? 1.5F : .8F) * (first ? out((t - 2 - i * .25F) / 4) : 1);
            Vec3 at = feet.add(cos(g) * r * 1.15, .05, sin(g) * r * 1.15);
            if (tall > .02F) seam(c, at, at.add(0, tall, 0), i % 3 == 0 ? .05F : .032F, false, f * .8F);
        }
        arc(c, mid, UP, r, .045F, 1, false, f * in * .7F);
        motes(c, feet, r * .95F, 2.1F, 16, a.entity() * 17 + 3, 0, 0, false, .9F * f * in);
        if (first && t >= 3) tick(c, mid, toward(c, mid), t - 3, false, 1.6F, near);
    }

    /** Time catches up: the hours fall over outward, the hands race to where they should be, and every shot it kept goes home. */
    private static void clockBreak(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, r = (float) TimeGeometry.CLOCK_RADIUS, k = out(t / 7);
        Vec3 feet = a.at(c), mid = feet.add(0, .95, 0);
        float f = (1 - smooth(life - 9, life, t)) * (.3F + .7F * clear(c, mid, .8F, 3));
        TimeShapes.face(c, feet.add(0, .05, 0), UP, r * (1.15F + .4F * k), HOUR + t * .08F, MINUTE + t * .9F, true, f * (1 - .5F * k));
        for (int i = 0; i < 12; i++) {
            float g = i * TWO_PI / 12, fall = in(t / 7) * HALF_PI, tall = i % 3 == 0 ? 1.5F : .8F;
            Vec3 way = new Vec3(cos(g), 0, sin(g)), at = feet.add(way.scale(r * 1.15 + .3 * k)).add(0, .05, 0);
            seam(c, at, at.add(way.scale(tall * sin(fall))).add(0, tall * cos(fall), 0), i % 3 == 0 ? .05F : .032F, true, f * (1 - smooth(6, 12, t)));
        }
        loop(c, feet.add(0, .06, 0), UP, r * (1.2F + 1.6F * k), .1F * (1 - .6F * k), true, f * (1 - k));
        int given = clamp((int) a.scale(), 0, 8);
        for (int i = 0; i < given; i++) {
            float g = hash(a.seed(), i + 40) * TWO_PI;
            Vec3 way = new Vec3(cos(g), .1, sin(g));
            seam(c, mid.add(way.scale(r + 2.2 * in(t / 6))), mid.add(way.scale(r + .6 + 3.6 * k)), .04F, true, f * (1 - smooth(4, 10, t)));
        }
        if (c.glow() && t < 6) c.glow(mid, 1.4F * (1 - t / 6), PALE, .7F * f);
    }

    // ---- Roads

    /** A clock pressed into the ground where you mean to come back to, showing the hour it was: scale is 1 and the hour of the day. */
    private static void anchor(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 1, 9), hour = Math.max(0, a.scale() - 1) % 12, down = in(t / 5);
        Vec3 o = a.origin();
        TimeShapes.face(c, o.add(0, .05 + (1 - down) * 1.1, 0), UP, 1.1F, hour / 12, hour % 1, true, f);
        if (t < 5) return;
        float since = t - 5;
        // Pinned: the pin goes in through the middle, and the marks it knocked up settle back.
        seam(c, o.add(0, .05, 0), o.add(0, .05 + 1.3 * (1 - out(since / 10)), 0), .07F, true, f * (1 - smooth(7, 12, since)));
        marks(c, o.add(0, .06, 0), UP, 1.18F + .35F * out(since / 6), .14F, .05F, 0, true, f * (1 - smooth(8, 18, since)));
        if (c.glow() && since < 5) c.glow(o.add(0, .1, 0), .7F * (1 - since / 5), PALE, .8F);
    }

    /** Back to the last place it was good to stand: the hole, and a clock there whose hands have come backward the whole way. */
    private static void wayBack(Canvas c, Active a, float t) {
        Vec3 now = a.at(c);
        hole(c, a.target(), now, t, 1, 1);
        float back = 1 - in(unit(t / 9));
        TimeShapes.face(c, now.add(0, .06, 0), UP, 1.15F, HOUR + back * .5F, MINUTE + back * 3, false, fade(t, a.piece().ticks, 2, 7));
        marks(c, now.add(0, .06, 0), UP, 1.25F + 1.4F * back, .16F, .05F, back, false, fade(t, a.piece().ticks, 1, 9));
    }

    /** A hole snapping shut on whatever was near it: twelve hours fall into the middle, and it closes with nothing in it. */
    private static void snap(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float r = a.scale(), k = in(t / 7);
        Vec3 o = a.origin().add(0, .9, 0);
        float f = .3F + .7F * clear(c, o, .8F, 3);
        if (t < 8) {
            marks(c, o, UP, r * (1 - k), .12F * r + .2F * r * k * (1 - k) * 4, .05F, t * .012F, false, f);
            loop(c, o, UP, Math.max(.05F, r * (1 - k)), .1F, false, f * .8F);
            if (c.soft()) c.disc(o, UP, r * (1 - k), DUSK, .5F * f, .1F * f);
            for (int i = 0; i < 6; i++) {
                float g = i * TWO_PI / 6 + .26F;
                Vec3 way = new Vec3(cos(g), .5 * (hash(a.seed(), i) - .5), sin(g));
                seam(c, o.add(way.scale(r * (1 - k))), o.add(way.scale(r * (1 - k) + .5F * k * r)), .035F, false, f * k);
            }
            return;
        }
        float since = t - 7;
        if (c.glow()) c.glow(o, .9F * (1 - unit(since / 6)), PALE, .9F * f * (1 - unit(since / 6)));
        tick(c, o, toward(c, o), since, true, 1.3F, f);
    }

    /** The hole two hands' width across that a fist goes into, and the one it comes out of. */
    private static void reach(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean last = a.scale() > 10;
        Entity foe = a.bound(c);
        Vec3 exit = a.target(), struck = foe != null ? foe.getBoundingBox().getCenter() : exit, drive = norm(struck.subtract(exit), new Vec3(0, -1, 0)), hand = a.origin();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.position().distanceToSqr(hand) < 9 && mc.options.getCameraType().isFirstPerson()) hand = palm(c, mc.player, exit);
        Vec3 look = norm(exit.subtract(hand), UP);
        float open = out(t / 2) * (1 - smooth(5, 10, t)), f = 1 - smooth(8, 14, t);
        for (int i = 0; i < 2; i++) {
            Vec3 at = i == 0 ? hand : exit, axis = i == 0 ? look : drive;
            float r = (i == 0 ? .3F : .46F) * open;
            if (r < .03F) continue;
            if (c.soft()) c.disc(at, axis, r, DUSK, .8F, .35F);
            loop(c, at, axis, r, .06F, false, f);
            marks(c, at, axis, r * 1.08F, .06F, .028F, 0, false, f);
        }
        // What comes out of the far one stops dead against them.
        float go = in(unit(t / 2)), back = smooth(3, 7, t);
        Vec3 face = struck.subtract(drive.scale(foe != null ? foe.getBbWidth() * .5 : .3)), head = exit.lerp(face, go);
        if (back < 1) seam(c, exit.lerp(head, back), head, .1F, true, f * (1 - back));
        if (t >= 2) tick(c, face.subtract(drive.scale(.05)), drive, t - 2, true, 1, clear(c, face, .5F, 2));
        if (!last || foe == null) return;
        // The last one shuts on them and brings them along.
        cage(c, foe.getPosition(c.partial), foe.getBbHeight(), foe.getBbWidth(), t, -1, f * smooth(1, 4, t));
        if (t >= 2 && t < 10) seam(c, struck, struck.lerp(hand, smooth(2, 6, t)), .05F, false, f * (1 - smooth(7, 10, t)));
    }

    // ---- Cuts and blows

    /** A blow off somebody's own beat: across them once ({@code scale} 1) or twice. Over {@code REPLAY} it is one that already happened. */
    private static void cut(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean ghost = a.scale() > TimeGeometry.REPLAY;
        int cuts = clamp(Math.round(ghost ? a.scale() - TimeGeometry.REPLAY : a.scale()), 1, 2);
        Vec3 o = a.target(), dir = norm(o.subtract(a.origin()), new Vec3(0, 0, 1)), across = side(dir), up = norm(across.cross(dir), UP);
        float near = clear(c, o, .9F, 3) * (ghost ? .6F : 1);
        for (int k = 0; k < cuts; k++) {
            float tilt = (k == 0 ? .6F : 2.4F) + hash(a.seed(), k) * .25F;
            slash(c, o.subtract(dir.scale(.25)), across.scale(cos(tilt)).add(up.scale(sin(tilt))), t - k * 1.2F, 1.1F, near);
        }
        tick(c, o.subtract(dir.scale(.3)), dir, t, !ghost, .8F, near);
    }

    // ---- The Other You (time/SecondSelf)

    /**
     * You come apart down the middle: a gold seam from the crown to the ground, and when it tears one edge of it stays and the other goes with
     * the other you, the moment between the two of you stretched violet from one to the other until it can't.
     */
    private static void split(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 1, 8), torn = SecondSelf.TORN, solid = SecondSelf.SOLID;
        Vec3 home = a.origin(), there = a.target(), way = norm(there.subtract(home).multiply(1, 0, 1), new Vec3(1, 0, 0));
        float open = out((t - torn) / (solid - torn)), shut = smooth(solid - 1, solid + 4, t), h = 1.95F, near = .3F + .7F * clear(c, home.add(0, 1, 0), .6F, 2.5F);
        Vec3 edge = home.lerp(there, t < torn ? 0 : open);
        f *= near;
        float down = t < torn ? out(t / torn) : 1, line = f * (1 - shut);
        seam(c, home.add(0, h * (1 - down), 0), home.add(0, h, 0), .06F, true, line);
        if (t >= torn && shut < 1) {
            seam(c, edge.add(0, .02, 0), edge.add(0, h, 0), .06F, true, line);
            float sheet = (c.soft() ? .5F : .3F) * line * (1 - open * .5F);
            for (int i = 0; i < 6; i++) {
                Vec3 p = home.lerp(edge, i / 6F), q = home.lerp(edge, (i + 1) / 6F);
                quad(c, p, p.add(0, h, 0), q.add(0, h, 0), q, c.soft() ? DUSK : VIOLET, sheet, sheet, sheet, sheet);
            }
            for (int i = 1; i < 6; i++) { Vec3 at = home.lerp(edge, i / 6F); seam(c, at.add(0, .2 + .1 * i, 0), at.add(0, h - .2, 0), .02F, false, line * .7F); }
        }
        if (t < torn) return;
        for (Vec3 feet : List.of(home, there)) TimeShapes.face(c, feet.add(0, .05, 0), UP, .85F * open, HOUR, MINUTE + (feet == there ? 0 : t * .02F), true, f * (1 - smooth(solid + 6, life, t)));
        if (t >= solid) { tick(c, there.add(0, 1.1, 0), way, t - solid, true, 1.5F, f); if (c.glow() && t < solid + 5) c.glow(there.add(0, 1, 0), 1.1F * (1 - (t - solid) / 5), PALE, .7F * f); }
    }

    /** What your other self has left, over its head, for you alone: {@code scale} of the minute. */
    private static void other(Canvas c, Active a, float t) {
        float f = fade(t, a.piece().ticks, 2, 2), share = unit(a.scale());
        Vec3 top = a.at(c).add(0, 2.35, 0), axis = toward(c, top);
        boolean short_ = share < .17F;
        marks(c, top, axis, .2F, .05F, .024F, 0, !short_, .8F * f);
        arc(c, top, axis, .33F, .06F, share, !short_, f);
        if (c.glow()) c.glow(top, .12F, PALE, .8F * f);
    }

    // ---- What was, and what will be

    /** Somebody whose next move you have already seen: a small clock over them, for you alone, its hands going backward. */
    private static void known(Canvas c, Active a, float t) {
        float f = fade(t, a.piece().ticks, 2, 2), back = -(float) (c.now() % 240) / 20;
        Vec3 o = a.at(c), top = o.add(0, a.scale() + .55, 0);
        TimeShapes.face(c, top, toward(c, top), .27F, back / 12, back, true, .95F * f);
        for (int i = 0; i < 4; i++) {
            float from = i * HALF_PI + .5F;
            c.ring(o.add(0, .05, 0), UP, .66F, c.soft() ? .09F : .05F, from, from + .6F, c.soft() ? BRONZE : GOLD, c.solid() ? 0 : (c.soft() ? .4F : .7F) * f);
        }
    }

    /** Years, quickly: on a foe, on a friend (over {@code FRIEND}), or on the ground all round (over {@code GROWTH}, the rest its radius). */
    private static void forward(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 2, 8), s = a.scale();
        Vec3 o = a.at(c);
        if (s >= TimeGeometry.GROWTH && s < TimeGeometry.FRIEND) {
            float r = s - TimeGeometry.GROWTH, race = t * t * .02F;
            TimeShapes.face(c, o.add(0, .06, 0), UP, r * out(t / 5), race / 12, race, true, f);
            for (int k = 0; k < 3; k++) {
                float q = unit((t - k * 5) / 12);
                if (q > 0 && q < 1) marks(c, o.add(0, .07, 0), UP, r * q, .1F * r, .08F, 0, true, f * (1 - q));
            }
            motes(c, o.add(0, .1, 0), r, 1.6F, 22, a.seed(), -.07F, t, true, .8F * f);
            return;
        }
        boolean friend = s >= TimeGeometry.FRIEND;
        Entity body = a.bound(c);
        float tall = body == null ? 1.8F : body.getBbHeight(), wide = (body == null ? .6F : body.getBbWidth()) * .6F + .35F, race = t * t * (friend ? .012F : .03F);
        f *= .3F + .7F * clear(c, o.add(0, tall * .5, 0), .7F, 2.2F);
        TimeShapes.face(c, o.add(0, .05, 0), UP, wide + .35F, race / 12, race, true, f);
        // Year after year goes up them and off the top.
        for (int k = 0; k < 4; k++) {
            float q = frac(t * (friend ? .05F : .09F) + k / 4F);
            marks(c, o.add(0, .1 + tall * 1.1 * q, 0), UP, wide * (1 - .25F * q), .1F, .035F, q * .5F, true, f * sin(PI * q));
        }
    }

    /**
     * Wound back: the hours of where it was run off along the way it came, backward, and go down one after another round where it is, and
     * the last one stops it.
     */
    private static void back(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 8), tall = Math.max(.8F, a.scale());
        Vec3 then = a.at(c), was = a.target(), mid = was.add(0, tall * .5, 0), to = then.add(0, tall * .5, 0);
        float left = 1 - in(unit(t / 8)), minute = left * 3;
        TimeShapes.face(c, mid, toward(c, mid), .8F * left, HOUR - minute / 12, MINUTE - minute, false, f * left);
        if (was.distanceToSqr(then) > .04 && t < 12) for (int i = 0; i < 12; i++) {
            float k = unit((t - i * .45F) / 5);
            if (k <= 0 || k >= 1) continue;
            Vec3 at = mid.lerp(to, k), way = norm(to.subtract(mid), UP);
            marksOne(c, at, side(way), way, k * 6 + i, f);
        }
        float land = smooth(4, 8, t);
        TimeShapes.face(c, then.add(0, .05, 0), UP, 1, HOUR - minute / 12, MINUTE - minute, false, f * land);
        if (t >= 8) tick(c, to, toward(c, to), t - 8, false, 1.3F, f);
    }
    private static void marksOne(Canvas c, Vec3 at, Vec3 across, Vec3 way, float turn, float alpha) {
        Vec3 out = way.scale(cos(turn)).add(across.scale(sin(turn))).scale(.12);
        seam(c, at.subtract(out), at.add(out), .04F, false, alpha);
    }

    // ---- What everything else in this power says with

    /** Something takes hold: the marks go down round it, one, two, three, and the clock is there. */
    private static void takes(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 8), r = clamp(a.scale(), .9F, 5);
        Vec3 at = a.origin().add(0, .06, 0);
        arc(c, at, UP, r, .08F, unit(t / 6), true, f * (1 - smooth(6, 8, t)));
        TimeShapes.face(c, at, UP, r, t * .012F, t * .14F, true, f * smooth(4, 7, t));
        marks(c, at, UP, r * (1.06F + .5F * out((t - 6) / 8)), .1F * r, .06F, 0, true, t < 6 ? 0 : f * (1 - smooth(7, 15, t)));
        if (c.glow() && t < 6) c.glow(a.origin().add(0, 1, 0), .8F * (1 - t / 6), PALE, .6F * clear(c, a.origin().add(0, 1, 0), .6F, 2));
    }

    /** A moment breaking open. */
    private static void burst(Canvas c, Active a, float t) {
        float s = clamp(a.scale(), .4F, 5);
        Vec3 at = a.origin().add(0, .95, 0);
        float near = .2F + .8F * clear(c, at, .7F, 2.6F);
        tick(c, at, toward(c, at), t, true, .9F + s * .45F, near);
        letGo(c, a.origin(), .4F + .2F * s, t, true, a.seed(), near);
        if (c.glow() && t < 6) c.glow(at, (.7F + .3F * s) * (1 - t / 6), PALE, .7F * near);
    }

    /**
     * One stretch of the road back, laid newest first: {@code scale} (0 to 20) is how far back it is. It is the edge of a clock lying
     * along the ground they walked, minute by minute, and each stretch is gone as soon as it has been undone.
     */
    private static void road(Canvas c, Active a, float t) {
        float since = t - clamp(a.scale() * .5F, 0, 12);
        if (since < 0 || since > 14 || c.solid()) return;
        Vec3 from = a.origin().add(0, .07, 0), to = a.target().add(0, .07, 0);
        float f = (1 - smooth(4, 14, since)) * clear(c, from, .7F, 2.5F);
        Vec3 end = from.lerp(to, out((since + 1) / 3));
        int n = Math.clamp((int) Math.round(from.distanceTo(end) / 1.3), 1, 14);
        Vec3[] road = new Vec3[n + 1];
        float[] lit = new float[n + 1];
        for (int i = 0; i <= n; i++) { road[i] = from.lerp(end, i / (double) n); lit[i] = f; }
        rails(c, road, lit, false, (int) a.scale());
    }

    /** The end of a road back: every hour that was undone falls in on you, backward, and the last one starts the clock. */
    private static void arrive(Canvas c, Active a, float t) {
        float s = clamp(a.scale(), .6F, 3), r = 1 + .35F * s, f = fade(t, a.piece().ticks, 0, 9), left = 1 - in(unit(t / 9));
        Vec3 feet = a.origin(), at = feet.add(0, .06, 0);
        boolean on = t >= 9;
        TimeShapes.face(c, at, UP, r, on ? HOUR + (t - 9) * .02F : HOUR + left * .7F, on ? MINUTE + (t - 9) * .1F : MINUTE + left * 5, on, f);
        for (int i = 0; i < 3; i++) {
            float k = in(unit((t - i * 1.5F) / 7));
            if (k < 1) marks(c, feet.add(0, .1 + .8 * i, 0), UP, r * (1.9F - 1.5F * k), .2F, .05F, (1 - k) * .4F, false, f * unit(t / 2));
        }
        if (on) tick(c, feet.add(0, 1, 0), UP, t - 9, true, 1.5F, .3F + .7F * clear(c, feet.add(0, 1, 0), .6F, 2.4F));
    }

    /** A place where time has changed, told again: {@code seed} 1 stopped, 0 slowed. {@link TimeFieldArt} draws the field itself. */
    private static void pulse(Canvas c, Active a, float t) {
        boolean stopped = a.seed() == 1;
        float f = fade(t, a.piece().ticks, 3, 3), r = clamp(a.scale() * .3F, .9F, 2.6F), run = (float) (c.now() % 24000);
        TimeShapes.face(c, a.origin().add(0, .07, 0), UP, r, stopped ? HOUR : run / 19200, stopped ? MINUTE : run / 1600, !stopped, .85F * f);
        if (ClientTimeFlow.radiusAt(a.origin(), -1) <= 0) {
            // No field anyone keeps: only this spot, so its edge is drawn here.
            float wide = clamp(a.scale(), 1, 6);
            marks(c, a.origin().add(0, .07, 0), UP, wide, .22F, .07F, 0, !stopped, f);
            motes(c, a.origin(), wide, 2, 12, (int) (a.origin().x * 7 + a.origin().z * 13), stopped ? 0 : .012F, run, !stopped, .8F * f);
        }
    }

    // ---- Supers (time/TimeUltimates)

    /**
     * Ten Past Ten: the world stopped round one foe, on a clock as wide as the walk round it. Each step leaves its hour lit on the rim and a
     * cut in the air (with Hiro's sword, its own: {@link SecondArt}); on the snap the hands go round once and all of it happens.
     */
    static void tenPastTen(Canvas c, Active a, float t) {
        if (c.solid() || UltArt.cut(c, a)) return;
        Entity foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing(), feet = foe != null ? foe.getPosition(c.partial) : base;
        float h = Math.max(.8F, a.scale()), r = (float) TimeUltimates.TenPastTen.RADIUS + .5F;
        int seed = a.seed() * 7 + 2, stop = TimeUltimates.TenPastTen.STOP, first = TimeUltimates.TenPastTen.CUT, cuts = TimeUltimates.TenPastTen.CUTS, every = TimeUltimates.TenPastTen.EVERY, snap = TimeUltimates.TenPastTen.SNAP;
        Vec3 mid = feet.add(0, h * .55, 0), floor = base.add(0, .06, 0);
        float still = UltArt.window(t, stop, snap + 1, 3, 1), age = t - snap;
        if (still > 0) {
            if (c.soft()) c.disc(base.add(0, .045, 0), UP, r * 1.02F, DUSK, .5F * still, .28F * still);
            TimeShapes.face(c, floor, UP, r, HOUR, MINUTE, false, still);
            marks(c, floor, UP, r * 1.05F, .22F, .07F, 0, false, still);
            cage(c, feet, h, foe == null ? .6F : foe.getBbWidth(), 9, -1, still);
            motes(c, base, r + 1.6F, 3.4F, 40, seed, 0, 0, false, still);
            if (t < stop + 9) loop(c, floor, UP, r * (1 + 5 * out((t - stop) / 9)), .3F * (1 - (t - stop) / 9), false, still * (1 - (t - stop) / 9));
        }
        boolean sword = a.bound(c) instanceof net.minecraft.world.entity.player.Player p && com.jayptucker.heroesevolved.sword.Katana.is(p.getMainHandItem());
        for (int i = 0; i < cuts; i++) {
            float at = first + i * every + 1;
            if (t < at) break;
            float f = t >= snap ? 1 - smooth(snap, snap + 8, t) : 1, boost = t >= snap ? 1 + 2 * (1 - smooth(snap, snap + 4, t)) : 1;
            if (f <= 0) continue;
            Vec3 spot = TimeUltimates.TenPastTen.step(base, facing, i), dir = norm(mid.subtract(spot.add(0, 1.2, 0)), UP), up = norm(side(dir).cross(dir), UP);
            // The hour they stood on to do it.
            Vec3 out = norm(spot.subtract(base).multiply(1, 0, 1), new Vec3(0, 0, 1));
            seam(c, floor.add(out.scale(r * .84)), floor.add(out.scale(r * 1.12)), .12F, true, f);
            if (sword) continue;
            float tilt = i % 2 == 0 ? .7F : 2.3F;
            Vec3 along = side(dir).scale(cos(tilt)).add(up.scale(sin(tilt))), from = mid.subtract(along.scale(1.5)).add(out.scale(.4));
            seam(c, from, from.add(along.scale(3 * out((t - at + 1) / 3))), .06F * boost, true, f);
        }
        if (age < 0) return;
        for (int i = 0; i < cuts; i++) slash(c, mid, side(toward(c, mid)).scale(cos(i * PI / cuts)).add(0, sin(i * PI / cuts), 0), age - i * .3F, 1.2F * Math.max(1, h * .55F), 1);
        float f = 1 - smooth(6, 26, age), k = out(age / 8);
        TimeShapes.face(c, floor, UP, r, HOUR + k, MINUTE + k, true, f * (1 - .5F * k));
        letGo(c, base, r, age, true, seed, 1);
        if (age < 16) loop(c, floor, UP, r + 6 * out(age / 14), .35F * (1 - age / 16), true, 1 - age / 16);
        if (c.glow() && age < 7) c.glow(mid, 2.4F * (1 - age / 7), PALE, 1 - age / 7);
    }

    /** Lifeline's mark, told again each second (which one is the seed): the hour they mean to come back to, and how much of it is left. */
    static void markUlt(Canvas c, Active a, float t) {
        int second = a.seed(), all = TimeUltimates.SecondChance.TICKS / 20;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (second >= all - 1 ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1)), run = (float) (c.now() % 24000);
        Vec3 at = a.origin().add(0, .06, 0);
        TimeShapes.face(c, at, UP, 1.3F, -(run / 2400F) % 1, -(run / 120F) % 1, true, f * .9F);
        arc(c, at, UP, 1.52F, .09F, 1 - (second + t / 20) / all, true, f);
        // What they came in with stands where they stood.
        if (second == 0 && t < 14) tick(c, a.origin().add(0, 1, 0), UP, t, true, 1.7F, f);
        for (int i = 0; i < 4; i++) { Vec3 p = a.origin().add(cos(i * HALF_PI) * 1.3, .06, sin(i * HALF_PI) * 1.3); seam(c, p, p.add(0, .55, 0), .035F, true, f * .8F); }
    }

    /** Back to it (seed 0): the road runs backward under them and every hour falls in; or (seed 1) only what they had, given back. */
    static void rewindUlt(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = fade(t, life, 0, 12);
        if (a.seed() == 1) {
            TimeShapes.face(c, a.origin().add(0, .06, 0), UP, .5F + 1.2F * out(t / 10), -t / 20F, -t / 6F, true, f);
            tick(c, a.origin().add(0, 1, 0), UP, t, true, 1.4F, .3F + .7F * clear(c, a.origin().add(0, 1, 0), .6F, 2));
            return;
        }
        Vec3 from = a.origin(), to = a.target(), way = norm(to.subtract(from), UP);
        hole(c, from, to, t, 1.2F, 1);
        double far = from.distanceTo(to);
        for (int i = 0; i < Math.min(12, (int) (far / 1.5) + 1); i++) {
            float since = t - i * .5F;
            if (since > 0 && since < 12) marks(c, from.add(0, 1, 0).lerp(to.add(0, 1, 0), (i + .5) / (far / 1.5 + 1)), way, .5F, .14F, .04F, -since * .03F, false, 1 - since / 12);
        }
        float left = 1 - in(unit(t / 10));
        TimeShapes.face(c, to.add(0, .06, 0), UP, 1.5F, HOUR + left, MINUTE + left * 6, false, f);
        if (t >= 10) { tick(c, to.add(0, 1, 0), UP, t - 10, true, 2, f); loop(c, to.add(0, .07, 0), UP, 1.5F + 5 * out((t - 10) / 12), .2F * (1 - unit((t - 10) / 12)), false, 1 - unit((t - 10) / 12)); }
    }

    /** Borrowed Hours, told again every three seconds: a friend's clock racing under them (seed 0), a foe's all but stopped over its head. */
    static void hours(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null || c.solid()) return;
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 3, 6), run = (float) (c.now() % 24000);
        Vec3 feet = body.getPosition(c.partial);
        if (a.seed() == 0) {
            TimeShapes.face(c, feet.add(0, .06, 0), UP, .7F, (run / 40F) % 1, (run / 6F) % 1, true, f);
            for (int i = 0; i < 2; i++) { float q = frac(run * .05F + i * .5F); marks(c, feet.add(0, .1 + h * q, 0), UP, .55F, .07F, .025F, q, true, f * sin(PI * q) * (SecondArt.first(body) ? .3F : 1)); }
        } else {
            Vec3 top = feet.add(0, h + .5, 0);
            TimeShapes.face(c, top, toward(c, top), .34F, (run / 9600F) % 1, (run / 1600F) % 1, false, f);
            marks(c, feet.add(0, .05, 0), UP, .55F + body.getBbWidth() * .4F, .1F, .04F, 0, false, f);
        }
    }

    // ---- The three combos: combo/ThousandThunders, combo/IceAge, combo/Elsewhen

    /** The time-bender's casting hand toward {@code toward}: the visible hand in first person, the model's otherwise. */
    private static Vec3 palm(Canvas c, Entity owner, Vec3 toward) {
        Minecraft mc = Minecraft.getInstance();
        if (owner == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 aim = owner.getViewVector(c.partial), right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
            return c.camera().add(aim.scale(.7)).add(right.scale(.38)).subtract(right.cross(aim).scale(.35));
        }
        Vec3 dir = norm(toward.subtract(owner.getEyePosition(c.partial)), owner.getViewVector(c.partial));
        return owner instanceof LivingEntity body ? TimeGeometry.hand(body, dir, c.partial) : owner.getEyePosition(c.partial);
    }

    /** A moment letting go on the ground: its hours thrown off, and a ring that runs out from them. */
    private static void breakClock(Canvas c, Vec3 base, float r, float age, float f, int seed) {
        letGo(c, base, r, age, true, seed, f);
        if (age < 12) loop(c, base.add(0, .02, 0), UP, r + 4.5F * out(age / 12), .16F * (1 - .5F * age / 12), true, f * (1 - age / 12));
    }

    /**
     * Thousand Thunders, the time-bender's half: a seam comes down where each fold will be and tears open into a lens with the dark of folded
     * space in it, and somebody steps out onto a stopped clock. A great clock counts them round the foe, and goes at the strike. Origin
     * the foe's feet, target the electrokinetic's, scale the foe's height.
     */
    static void thunderFold(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 1, 6), h = Math.max(.8F, a.scale()), radius = (float) ThousandThunders.RADIUS;
        Vec3 foe = a.origin(), electro = a.target();
        int step = ThousandThunders.STEP, charge = ThousandThunders.CHARGE, land = ThousandThunders.LAND;
        for (int i = 0; i < ThousandThunders.COPIES; i++) {
            int open = ThousandThunders.opens(i), leave = ThousandThunders.leaves(i);
            if (t < open - 2) continue;
            Vec3 spot = ThousandThunders.spot(foe, electro, i), in = norm(foe.subtract(spot).multiply(1, 0, 1), new Vec3(1, 0, 0)), across = new Vec3(-in.z, 0, in.x);
            float down = smooth(open - 2, open, t), shut = smooth(leave, leave + 4, t), lens = .55F * smooth(open, open + step, t) * (1 - shut), alpha = f * down * (1 - shut * .9F), tall = 2.2F;
            if (alpha <= .01F) continue;
            int rows = minimal() ? 5 : 9;
            Vec3 lastL = null, lastR = null;
            for (int k = 0; k <= rows; k++) {
                float u = k / (float) rows;
                double bow = sin(PI * u) * lens;
                Vec3 at = spot.add(0, .02 + tall * u, 0), l = at.subtract(across.scale(bow)), r = at.add(across.scale(bow));
                if (lastL != null) {
                    if (c.soft() && lens > .02F) quad(c, lastL, l, r, lastR, DUSK, .75F * alpha, .75F * alpha, .75F * alpha, .75F * alpha);
                    seam(c, lastL, l, .05F, true, alpha);
                    if (lens > .02F) seam(c, lastR, r, .05F, true, alpha);
                }
                lastL = l; lastR = r;
            }
            float stand = smooth(open + 2, open + step + 2, t) * (1 - smooth(leave - 2, leave + 2, t));
            TimeShapes.face(c, spot.add(0, .05, 0), UP, .66F, HOUR, MINUTE, false, f * stand);
            // Its hour on the great clock.
            if (t >= open) tick(c, spot.add(0, 1.1, 0), in, t - open, true, 1.4F, f);
        }
        float laid = smooth(ThousandThunders.FOLD, charge, t);
        arc(c, foe.add(0, .05, 0), UP, radius, .1F, laid, true, f * (1 - smooth(land, land + 10, t)));
        float count = smooth(charge - 8, charge, t) * (1 - smooth(land, land + 3, t)), minute = Math.clamp((t - (charge - 8)) / (land - (charge - 8)), 0, 1);
        TimeShapes.face(c, foe.add(0, .06, 0), UP, 1.25F, HOUR, minute, true, f * count);
        motes(c, foe, 1.4F, h + .8F, 18, a.seed(), 0, 0, false, f * smooth(charge - 6, charge, t) * (1 - smooth(land, land + 2, t)));
        if (t >= land) breakClock(c, foe.add(0, .06, 0), 1.25F, t - land, f, a.seed());
    }

    /**
     * Ice Age, the time-bender's half: a seam flicked out to the foe, a clock laid round it, and an age of the world goes by in a second or
     * two, its years climbing the ice as rings of hours faster and faster; then all of it back, at once. Origin the foe's feet, target the
     * cryokinetic's, scale the foe's height, seed its id; the size is {@link IceAge}'s.
     */
    static void iceAgeClock(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity owner = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F, life = a.piece().ticks, f = fade(t, life, 1, 8);
        int hurried = IceAge.HURRIED, snap = IceAge.SNAP, land = IceAge.LAND, seed = a.seed() * 7 + 4;
        float r = IceAge.radius(width) + .35F, tall = IceAge.height(h), live = f * (1 - smooth(land, land + 2, t));
        Vec3 base = feet.add(0, .06, 0), mid = feet.add(0, h * .55, 0);
        if (owner != null && t < hurried + 4) {
            Vec3 hand = palm(c, owner, mid);
            seam(c, hand, hand.lerp(mid, smooth(1, 5, t)), .05F, true, f * (1 - smooth(hurried, hurried + 4, t)));
        }
        float in = smooth(hurried - 3, hurried, t);
        if (in < 1) arc(c, base, UP, r, .12F, smooth(2, hurried - 2, t), true, live * (1 - in));
        float since = Math.max(0, Math.min(t, snap) - (hurried - 3)), turns = since * .05F + since * since * .012F, minute = t < snap ? turns : turns * (1 - smooth(snap, land, t));
        TimeShapes.face(c, base, UP, r, minute / 12, minute, t < snap, live * in);
        float hurry = f * smooth(hurried - 2, hurried + 2, t) * (1 - smooth(snap, snap + 2, t));
        if (hurry > .01F) for (int i = 0; i < (minimal() ? 2 : 4); i++) {
            float past = Math.max(0, t - (hurried - 2)), u = frac(past * .05F + past * past * .003F + i / 4F);
            marks(c, feet.add(0, .1 + tall * u, 0), UP, r * (1 - .35F * u), .26F, .075F, u * .6F, true, hurry * sin(PI * u));
        }
        if (t >= snap && t < land + 3) {
            // And every one of them back down.
            float k = in(unit((t - snap) / (float) (land - snap))), g = f * (1 - smooth(land, land + 3, t));
            for (int i = 0; i < 3; i++) marks(c, feet.add(0, tall * (.2 + .3 * i), 0), UP, (r + 2.4F) * (1 - k) + r * .55F * k, .4F, .09F, (1 - k) * .5F, false, g);
        }
        if (t >= land) breakClock(c, base, r, t - land, fade(t - land, life - land, 0, 12), seed);
    }

    /**
     * Elsewhen, the time-bender's half: a clock in the mouth of each breach, its hands run back to an hour of its own; out of each walks
     * somebody who was here then, over that hour stopped on the ground, and all of those hours are now. Origin the foe's feet, target where
     * Vibe stood, scale the foe's height, seed its id; places are {@link Elsewhen}'s.
     */
    static void elsewhenClocks(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity owner = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 origin = a.origin(), vibe = a.target();
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1, 8), r = Elsewhen.mouthHalfWidth(foe != null ? PowerCombos.width(foe) : .6F) * .8F;
        int set = Elsewhen.SET, step = Elsewhen.STEP, rush = Elsewhen.RUSH, land = Elsewhen.LAND, seed = a.seed() * 5 + 9;
        for (int i = 0; i < Elsewhen.BREACHES; i++) {
            int open = Elsewhen.opens(i);
            if (t < open + 1) continue;
            Vec3 spot = Elsewhen.spot(origin, vibe, i), n = norm(origin.subtract(spot).multiply(1, 0, 1), new Vec3(0, 0, 1)), mouth = Elsewhen.mouth(spot, h).subtract(n.scale(.05));
            float hour = ((11 - i * 3) % 12) / 12F, left = Math.max(0, set - t), minute = .018F * left * left;
            TimeShapes.face(c, mouth, n, r, hour + minute / 12, minute, false, f * smooth(open + 1, open + 4, t) * (1 - smooth(step - 1, step + 3, t)));
            if (owner != null && t < open + 9) {
                Vec3 hand = palm(c, owner, mouth);
                seam(c, hand, hand.lerp(mouth, smooth(open + 1, open + 3, t)), .04F, false, f * smooth(open + 1, open + 3, t) * (1 - smooth(open + 6, open + 9, t)));
            }
            if (t >= step) tick(c, mouth, n, t - step, true, r * 1.6F, f);
            if (t < step || t >= land + 6) continue;
            Vec3 self = Elsewhen.self(origin, vibe, i, Math.min(t, land));
            float g = f * smooth(step, step + 2, t) * (1 - smooth(land, land + 6, t));
            // The hours it has come through, laid behind it like footprints.
            double gone = self.distanceTo(spot);
            for (int k = 1; k * .9 < gone; k++) { Vec3 at = spot.lerp(self, k * .9 / gone).add(0, .05, 0), across = side(n).scale(k % 3 == 0 ? .3 : .17); seam(c, at.subtract(across), at.add(across), .04F, false, g * .8F); }
            TimeShapes.face(c, self.add(0, .05, 0), UP, .5F, hour, 0, false, g * (1 - smooth(rush, land, t)));
        }
        motes(c, origin, 2.4F, h + .6F, 20, seed, 0, 0, false, f * smooth(step, step + 4, t) * (1 - smooth(land, land + 3, t)));
        if (t < land) return;
        if (c.glow() && t < land + 7) c.glow(origin.add(0, h * .55, 0), 2.4F * (1 - (t - land) / 7), PALE, f * (1 - (t - land) / 7));
        breakClock(c, origin.add(0, .06, 0), 1.3F, t - land, fade(t - land, life - land, 0, 12), seed);
    }
}
