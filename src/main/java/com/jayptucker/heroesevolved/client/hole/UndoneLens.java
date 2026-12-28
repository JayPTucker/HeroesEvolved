package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera.Shot;
import com.jayptucker.heroesevolved.effects.CameraClearance;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.TriesGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Scene;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.ease;
import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.look;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.BREAKS;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.THINK;
import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;

/**
 * The lens for the ending that nearly happened ({@link UndoneFilm}), from the shared places alone: round all of them as they
 * beat him down, and in on him; him, with every one of them in the air; ahead of whoever can stop time all the way out to
 * the island's edge; him, shouting it, and what begins in his hands; what comes off him, going over the others, and over
 * them; him going off; the others in its way, one after another; the one who has to watch; the fire, stopped, and what they
 * say to it, and the sword; every other time they tried, which is {@link TriesLens}'s. Then all of it running back, to the same picture of him with everyone in the air, and somebody
 * behind him.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class UndoneLens {
    private UndoneLens() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** Where one shot cuts to the next. */
    private static final float CLOSER = 38, AWAY = THROW + 3, LYING = SHOUT - 26, HANDS = GLOW + 6, OVER = WAVE + EVERY - 2, WATCHING = WAVE + 3 * EVERY - 2,
            CURLS = BLAST - 13, RISES_UP = BLAST + 7, COMPANY = BLAST + 48, OTHER = BLAST + 98, FACE = BLAST + 132, WALL = STOP - 13, STILL = SAYS - 13,
            BACK = TriesLens.UNTIL, NEARER = RETURN - 25, SEAM = ARRIVES - 5, SHOULDER = CALLS - 7, THEM = STANDS - 3, PULLED = PULLS - 3, READY = TAKES - 1;

    private static float k(float u, float from, float to) { return ease((u - from) / (to - from)); }

    /** The way (flat) from {@code a} to {@code b}, and off to the right of a way. */
    private static Vec3 way(Vec3 a, Vec3 b, Vec3 or) { return LastCutGeometry.facing(a, b, or); }
    private static Vec3 right(Vec3 way) { return way.cross(UP).normalize(); }

    /** How far in the lens is, for shots with something far off in them: 1 for the player's own. */
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        float u = UndoneFilm.u((float) event.getPartialTick());
        if (u < 0 || u >= LEAD || !LastCutFilm.playing()) return;
        double zoom = 1;
        if (u >= RISES_UP && u < COMPANY) zoom = Mth.lerp(k(u, RISES_UP, COMPANY), .66, 1);
        else if (u >= BACK && u < NEARER) zoom = Mth.lerp(k(u, BACK, NEARER), .9, .42);
        else if (u >= STILL && u < DRAWS) zoom = .8;
        else if (u >= TriesLens.FROM && u < BACK) zoom = TriesLens.zoom(u);
        event.setFOV(event.getFOV() * zoom);
    }

    /** Not level, while whoever it is on isn't ({@link TriesLens#roll}). */
    @SubscribeEvent public static void roll(ViewportEvent.ComputeCameraAngles event) {
        float u = UndoneFilm.u((float) event.getPartialTick());
        if (u < THINK || u >= BREAKS || !LastCutFilm.playing()) return;
        event.setRoll(event.getRoll() + TriesLens.roll(u) * com.jayptucker.heroesevolved.client.VisualComfort.shakeScale());
    }

    /** The lens, {@code t} on the last cut's clock, with {@code side} the side that is filmed from. */
    static Shot shot(LastCutPayload cut, float t, Vec3 side, float partial) {
        float u = t + LEAD, s = scene(u);
        Scene scene = cut.undone();
        Vec3 him = cut.ground(), f = cut.facing(), way = toward(scene, him, f), across = right(way);
        // To the last cut's side of him, so nobody changes places when it comes.
        if (across.dot(side) < 0) across = across.reverse();
        Part w = scene.witness();
        Vec3 out = way(him, w.rest(), f), off = right(out);
        if (off.dot(side) < 0) off = off.reverse();
        Vec3 rest = UndoneFilm.at(cut, w, STOP), face = him.add(0, 1.6, 0);

        if (u < CLOSER) {
            // Round all of them, on him from every side.
            Vec3 eye = round(him, side, f, u, 0, false);
            if (scene.down()) {
                // (They come at him from further out than it is: from the side fewest of them pass it on.)
                double most = -1;
                for (int i = -8; i <= 8; i++) {
                    double near = 3 - .02 * Math.abs(i);
                    for (float at = 2; at <= CLOSER; at += 4) for (Part p : scene.parts()) near = Math.min(near, UndoneFilm.at(cut, p, at).distanceTo(round(him, side, f, at, i * .13, true)) - .02 * Math.abs(i));
                    if (near > most) { most = near; eye = round(him, side, f, u, i * .13, true); }
                }
            }
            float in = u / CLOSER;
            return clear(face, eye.add(0, scene.down() ? 1.1 + .5 * in : 2.1 - .5 * in, 0), him.add(0, .95 + .1 * in, 0));
        }
        if (u < GRAB + 2) {
            // In among them, low, on what is left of him behind his own arms; until he looks up.
            float in = k(u, CLOSER, GRAB + 2);
            Vec3 between = gap(scene, him, side);
            return clear(face, him.add(between.scale(3.8 - .7 * in)).add(0, .8, 0), him.add(0, 1.2 + .15 * in, 0));
        }
        if (u < AWAY) return held(scene, him, way, across, k(u, GRAB + 2, HELD + 8), k(u, THROW - 4, AWAY));
        if (u < LYING) {
            Vec3 at = UndoneFilm.at(cut, w, u);
            float down = touches(w), lies = Math.min(lies(w), LYING - 8);
            // Ahead of them, looking back past them at how far off he already is; ahead still as they come down before it and roll up
            // to it, and lie there; and down to their face as it comes up.
            float lands = k(u, down - 6, down + 3), stops = k(u, down, lies), lifts = k(u, lies + 6, LYING);
            Vec3 flies = at.add(out.scale(3.4)).add(off.scale(1.5)).add(0, .5, 0);
            Vec3 waits = rest.add(out.scale(1.9)).add(off.scale(2.3 - .3 * lifts)).add(0, .75 - .1 * lifts, 0);
            Vec3 by = at.add(out.scale(2.7)).add(off.scale(2.3)).add(0, .7, 0);
            Vec3 from = flies.lerp(by.lerp(waits, stops), lands);
            return clear(at.add(0, .9, 0), from, at.add(0, Mth.lerp(lands, .95, .42) + .2 * lifts, 0));
        }
        if (u < SHOUT - 3) {
            // From over them, on a knee now, all the way back along the ground to him.
            float in = k(u, LYING, SHOUT);
            Vec3 at = rest.add(0, 1.0, 0);
            return clear(at, rest.add(out.scale(2.9 - .4 * in)).add(off.scale(1.05)).add(0, 1.55, 0), rest.add(out.scale(.15 - .15 * in)).subtract(off.scale(.1)).add(0, .4 + .55 * in, 0));
        }
        if (u < HANDS) {
            // What he has to say to them, up from under it.
            float in = k(u, SHOUT - 3, HANDS);
            return over(him.add(out.scale(2.15 - .55 * in)).add(off.scale(.75)).add(0, 1.15 + .1 * in, 0), him.add(0, 1.62, 0));
        }
        if (u < OVER) {
            // His hands, and the light coming up in them; and then the first of it, past the lens.
            float in = k(u, HANDS, WAVE - 6), back = k(u, WAVE - 2, OVER);
            return over(him.add(out.scale(2.5 + 1.9 * back)).add(off.scale(.9 + .3 * back)).add(0, 1.75 - .4 * back, 0), him.add(0, 1.25 + .1 * in, 0));
        }
        List<Part> others = burnt(scene, him);
        if (u < WATCHING) {
            // Out past the others, as it goes over them.
            Vec3 middle = Vec3.ZERO;
            int n = Math.min(3, others.size());
            for (int i = 0; i < n; i++) middle = middle.add(others.get(i).rest());
            if (n == 0) return look(him.add(out.scale(11)).add(off.scale(3)).add(0, 1.2, 0), him.add(0, 1.6, 0));
            middle = middle.scale(1.0 / n);
            Vec3 from = way(him, middle, way), beside = right(from);
            float in = (u - OVER) / (WATCHING - OVER);
            // (On whichever side of the way in to him nobody else fills the picture.)
            Vec3 at = null;
            double room = -1;
            for (int i = -6; i <= 6; i++) {
                Vec3 lens = middle.add(from.scale(5.4 - .5 * in)).add(beside.scale(1.1 * i)).add(0, .95, 0);
                double near = 4;
                for (Part p : others) near = Math.min(near, p.rest().add(0, 1, 0).distanceTo(lens));
                if (near - .12 * Math.abs(i) > room) { room = near - .12 * Math.abs(i); at = lens; }
            }
            return clear(middle.add(0, 1.2, 0), at, him.lerp(middle, .45).add(0, 1.35, 0));
        }
        if (u < CURLS) {
            // Whoever is furthest from it, an arm up against the light.
            float in = k(u, WATCHING, CURLS);
            return clear(rest.add(0, 1, 0), rest.subtract(out.scale(2.4 - .4 * in)).add(off.scale(.9)).add(0, .95, 0), rest.add(0, .95, 0));
        }
        if (u < RISES_UP) {
            // All of it back into him; and out.
            float in = k(u, CURLS, BLAST);
            return look(him.add(out.scale(5.4 - .9 * in)).add(off.scale(1.3)).add(0, .55, 0), him.add(0, 1.15, 0));
        }
        if (u < COMPANY || others.isEmpty() && u < FACE) {
            // From behind the one watching: the whole of the island, and that on it.
            float in = Mth.clamp((u - RISES_UP) / ((others.isEmpty() ? FACE : COMPANY) - RISES_UP), 0, 1);
            Vec3 from = rest.add(out.scale(3.2)).add(off.scale(1.5)).add(0, 1.15 + .15 * in, 0);
            return clear(rest.add(0, 1, 0), from, him.add(0, 14 + 15 * in, 0));
        }
        if (u < FACE) {
            // The others, side on, and it coming: those two first, and then whoever else.
            boolean first = u < OTHER;
            List<Part> who = pair(others, !first);
            float in = (u - (first ? COMPANY : OTHER)) / ((first ? OTHER : FACE) - (first ? COMPANY : OTHER));
            Vec3 middle = who.getFirst().rest().lerp(who.getLast().rest(), .5), from = way(him, middle, way), beside = right(from);
            // (From the side with more room between them and everyone else, so nobody stands across the picture.)
            if (room(others, who, middle, beside) < room(others, who, middle, beside.reverse())) beside = beside.reverse();
            double apart = who.getFirst().rest().distanceTo(who.getLast().rest());
            return clear(middle.add(0, 1.2, 0), middle.add(beside.scale(2.9 + .75 * apart - .45 * in)).add(from.scale(1.25 + .3 * in)).add(0, 1.05, 0), middle.subtract(from.scale(.35)).add(0, 1.05, 0));
        }
        if (u < WALL) {
            // Their face, with all of it on it.
            float in = k(u, FACE, WALL);
            return clear(rest.add(0, 1, 0), rest.subtract(out.scale(1.85 - .25 * in)).add(off.scale(.55)).add(0, 1.0, 0), rest.add(0, 1.12, 0));
        }
        if (u < STILL) {
            // Behind them, both hands up; and it stops.
            float in = k(u, WALL, STOP + 6);
            return clear(rest.add(0, 1.2, 0), rest.add(out.scale(3.4 - .5 * in)).add(off.scale(1.35)).add(0, .75 + .3 * in, 0), rest.subtract(out.scale(1.2)).add(0, 1.75 - .2 * in, 0));
        }
        if (u < DRAWS - 2) {
            // "No...": side on, them and it, a step apart.
            float in = k(u, STILL, DRAWS);
            return over(rest.add(off.scale(2.3 - .4 * in)).subtract(out.scale(.75)).add(0, 1.45, 0), rest.subtract(out.scale(.5)).add(0, 1.5, 0));
        }
        if (u < TriesLens.FROM) {
            // The sword; and what it does.
            float in = k(u, DRAWS - 2, TriesGeometry.FIRST);
            return clear(rest.add(0, 1.2, 0), rest.subtract(out.scale(1.7)).add(off.scale(2.9 - .3 * in)).add(0, 1.0, 0), rest.subtract(out.scale(.45)).add(0, 1.2 + .1 * in, 0));
        }
        TriesFilm.Place tries = u < BACK ? TriesFilm.place(cut) : null;
        if (tries != null) return TriesLens.shot(tries, u);
        if (u < NEARER) {
            // From where they stood: all of it going back in to him.
            return look(rest.add(out.scale(1.5)).add(off.scale(.8)).add(0, 2.4, 0), him.add(0, Mth.lerp(k(u, BACK, NEARER), 9, 2), 0));
        }
        if (u < SEAM) return held(scene, him, way, across, Mth.lerp(k(u, NEARER, RETURN + 2), .45F, 1), 0);
        Vec3 later = LastCutGeometry.front(him, behind(scene, him, f)), mid = him.lerp(later, .4);
        if (u < SHOULDER) {
            // Behind him, a seam in the air, and somebody out of it.
            float in = k(u, SEAM, STABS + 4);
            return look(mid.add(across.scale(3.9 - .9 * in)).subtract(way.scale(.9 - 1.1 * in)).add(0, 1.55, 0), mid.add(0, 1.2, 0));
        }
        if (u < THEM) {
            // Past his shoulder, onto whoever it is.
            float in = k(u, SHOULDER, THEM);
            return over(him.add(way.scale(1.0 - .1 * in)).add(across.scale(1.55)).add(0, 1.72, 0), later.add(way.scale(.35)).add(0, 1.6, 0));
        }
        Vec3 mark = w.mark(), at = way(mark, him, way.reverse()), by = right(at);
        if (by.dot(side) < 0) by = by.reverse();
        if (u < PULLED) {
            // The one it was said to, on a knee, and up off it.
            float in = k(u, THEM, PULLED);
            return clear(mark.add(0, 1, 0), mark.add(at.scale(2.5 - .3 * in)).add(by.scale(.9)).add(0, .7 + .35 * in, 0), mark.add(0, .95 + .4 * in, 0));
        }
        if (u < READY) {
            // The two of them, over the shoulder of the one it was said to: and one of them wrenching the blade back out of him.
            float in = k(u, PULLED, READY);
            return clear(mark.add(0, 1.6, 0), him.subtract(at.scale(3.3 - .4 * in)).add(by.scale(1.6)).add(0, 1.5, 0), mid.add(0, 1.25, 0));
        }
        // The same sword, out of the same sheath.
        float in = k(u, READY, LEAD + LastCutGeometry.BLINK_OUT);
        return clear(mark.add(0, 1.2, 0), mark.add(at.scale(2.6 - .4 * in)).add(by.scale(1.0)).add(0, 1.15, 0), mark.add(0, 1.3, 0));
    }

    /** On the ring the opening goes round him on, at {@code u}, turned {@code more} along it; {@code still}, only on in along it (they pass it). */
    private static Vec3 round(Vec3 him, Vec3 side, Vec3 f, float u, double more, boolean still) {
        double angle = (still ? -.35 + .16 * u / CLOSER : -.75 + .8 * u / CLOSER) + more, far = (still ? 7.4 : 6.4) - 1.7 * u / CLOSER;
        return him.add(side.scale(Math.cos(angle) * far)).add(f.scale(Math.sin(angle) * far));
    }

    /** Past his shoulder, all of them in the air before him, {@code in} of the way in to it; {@code goes}, they are on their way out of it. */
    private static Shot held(Scene scene, Vec3 him, Vec3 way, Vec3 across, float in, float goes) {
        Vec3 them = Vec3.ZERO;
        for (Part p : scene.parts()) them = them.add(p.mark());
        them = them.scale(1.0 / scene.parts().size());
        return clear(him.add(0, 1.8, 0), him.subtract(way.scale(3.2 - .7 * in + goes)).add(across.scale(2.9 - .4 * in)).add(0, 1.75 + .75 * in, 0), him.lerp(them, .66).add(0, 1.3 + .6 * in, 0));
    }

    /** Which way in to him from the lens's side has nobody standing in it. */
    private static Vec3 gap(Scene scene, Vec3 him, Vec3 side) {
        Vec3 best = side;
        double most = -9;
        for (int i = -4; i <= 4; i++) {
            Vec3 way = side.yRot(i * .2F);
            double near = 9;
            for (Part p : scene.parts()) near = Math.min(near, Math.acos(Mth.clamp(way(him, p.spot(), side).dot(way), -1, 1)));
            near = Math.min(near, .55) - Math.abs(i) * .03;
            if (near > most) { most = near; best = way; }
        }
        return best;
    }

    /** Everyone in its way, in the order it has them. */
    private static List<Part> burnt(Scene scene, Vec3 him) {
        List<Part> all = new ArrayList<>(scene.parts());
        all.remove(scene.witness());
        all.sort(java.util.Comparator.comparingDouble(p -> p.rest().distanceToSqr(him)));
        return all;
    }
    /** One of them, or the two that are side by side: from the nearest, or ({@code last}) whoever is left after those. */
    private static List<Part> pair(List<Part> all, boolean last) {
        if (!last || all.size() < 3) return last ? List.of(all.getLast()) : all.size() > 1 && all.get(0).rest().distanceTo(all.get(1).rest()) < 5 ? List.of(all.get(0), all.get(1)) : List.of(all.getFirst());
        // (Whoever it has nearest to the end of the shot.)
        return List.of(all.get(Math.min(all.size() - 1, 3)));
    }
    private static double room(List<Part> all, List<Part> who, Vec3 middle, Vec3 beside) {
        double room = 9;
        for (Part p : all) if (!who.contains(p)) {
            Vec3 to = p.rest().subtract(middle);
            double along = to.dot(beside);
            if (along > 0) room = Math.min(room, to.subtract(beside.scale(along)).horizontalDistance());
        }
        return room;
    }

    /** A shot whose subject sits above the middle of the picture, clear of the dialogue box under it. */
    static Shot over(Vec3 from, Vec3 at) { return look(from, at.subtract(0, .17 * from.distanceTo(at), 0)); }

    /** From {@code from} (or as near it as {@code anchor} can be seen from) at {@code at}. */
    static Shot clear(Vec3 anchor, Vec3 from, Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        // (With no game, tools/cut-stills.py: nothing is in the way.)
        Vec3 eye = mc == null || mc.level == null ? null : CameraClearance.eye(mc.level, anchor, from, mc.player);
        return look(eye == null ? from : eye, at);
    }
}
