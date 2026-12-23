package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.endgame.HaltGeometry.*;

/**
 * Time that won't stop (endgame/HaltGeometry; the user, December 23, 2026: "We may see the space-time user's clock under
 * their feet, indicating them trying to use their powers, but the black hole sucks theirs first"). In {@link TimeArt}'s
 * violet, on the ground under whoever tries it:
 * <ul>
 *   <li>The rim is drawn round from twelve o'clock and the face snaps in, its hands running.</li>
 *   <li>The hands slow and slow, and the edge of a stopped second starts out along the ground from it: it is working.</li>
 *   <li>The hole has hold of their power (TornPowerArt): the edge is dragged back in, the hands stick, shudder and run
 *   backward, and the face lifts off the ground on the side the hole is on.</li>
 *   <li>It goes: the rim breaks in twelve, and every piece of it, its hours and its hands, is torn up into the hole.</li>
 * </ul>
 */
final class HaltArt {
    private static final float[] VIOLET = rgb(0x9A7CFF), DEEP = rgb(0x5B3FD1), ICE = rgb(0xBFE4FF), PALE = rgb(0xF4EEFF), DUSK = rgb(0x1C1433);

    private HaltArt() {}

    /** {@code age} ticks after they reached out ({@link #REACH}). */
    static void draw(Canvas c, Active a, float age) {
        float t = age + REACH;
        Vec3 core = a.origin(), at = a.target().add(0, .05, 0);
        if (t < BREAK) whole(c, at, core, t);
        else torn(c, at, core, t - BREAK, a.seed());
    }

    private static void whole(Canvas c, Vec3 at, Vec3 core, float t) {
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1, fails = Mth.clamp((t - TEAR) / (BREAK - TEAR), 0, 1);
        // Stuttering as its power goes: dimmer in fits, worse and worse.
        float stutter = 1 - fails * (.25F + .3F * hash(17, (int) (t / 2))) * comfort;
        float sweep = Mth.TWO_PI * smooth(REACH, DRAWN - 3, t), in = smooth(DRAWN - 5, DRAWN, t);
        Vec3 axis = tipped(at, core, t);
        if (in < 1) {
            // The plan: the rim drawn round, a hot point at its end.
            if (c.soft()) c.ring(at, UP, RADIUS, .14F, 0, sweep, DUSK, .35F * (1 - in));
            if (c.glow()) {
                c.ring(at, UP, RADIUS, .24F, 0, sweep, DEEP, .4F);
                c.ring(at, UP, RADIUS, .07F, 0, sweep, VIOLET, .95F);
                c.ring(at, UP, RADIUS, .024F, 0, sweep, PALE, .9F);
                if (sweep < Mth.TWO_PI - .01F) c.glow(at.add(Mth.cos(sweep) * RADIUS, .06, Mth.sin(sweep) * RADIUS), .4F, PALE, .8F * comfort);
            }
        }
        if (in > 0) {
            float minute = minute(t), jitter = t > TEAR ? .012F * fails * Mth.sin(t * 5.3F) : 0;
            // It snaps in a little large, and settles.
            float r = RADIUS * (1 + .12F * in * (1 - smooth(DRAWN, DRAWN + 5, t)));
            TimeArt.face(c, at, axis, r, minute / 12 + .83F, minute + jitter, VIOLET, in * stutter);
            if (c.glow()) c.ring(at, axis, r * 1.12F, .03F, 0, Mth.TWO_PI, ICE, .5F * in * stutter);
        }
        if (!c.glow()) return;
        // The snap of it, thrown out along the ground.
        if (t >= DRAWN && t < DRAWN + 9) {
            float k = (t - DRAWN) / 9;
            c.ring(at, UP, RADIUS + 2.6F * smooth(0, 1, k), .12F * (1 - k), 0, Mth.TWO_PI, PALE, .8F * (1 - k) * comfort);
        }
        // The edge of the stopped second: out from the clock as the hands slow, and dragged back in.
        float out = smooth(SLOWS - 4, TEAR + 2, t) * (1 - smooth(TEAR + 3, FAILS + 4, t));
        if (out > .01F) {
            float r = RADIUS + 3.4F * out + .1F * Mth.sin(t * 2.1F) * (t > TEAR ? 1 : .2F);
            c.ring(at, UP, r, .3F, 0, Mth.TWO_PI, DEEP, .4F * out);
            c.ring(at, UP, r, .07F, 0, Mth.TWO_PI, ICE, .9F * out);
            // What the pull is carrying past hangs still in it, for as long as it holds.
            for (int i = 0; i < 26; i++) {
                float turn = hash(5, i) * Mth.TWO_PI, far = RADIUS * .5F + (r - RADIUS * .5F) * Mth.sqrt(hash(6, i));
                Vec3 p = at.add(Mth.cos(turn) * far, .3 + 2.1 * hash(7, i), Mth.sin(turn) * far);
                if (t > TEAR) p = HoleGeometry.flying(p, core, .16F * smooth(TEAR, FAILS + 4, t) * (.5F + hash(8, i)), 1);
                c.glow(p, .07F + .05F * hash(9, i), i % 3 == 0 ? PALE : ICE, .8F * out);
            }
        }
    }

    /** The face's axis: flat, then lifted toward the hole on the side it is on, shuddering. */
    private static Vec3 tipped(Vec3 at, Vec3 core, float t) {
        float k = smooth(FAILS - 4, BREAK, t);
        if (k <= 0) return UP;
        Vec3 away = LastCutGeometry.facing(core, at, new Vec3(1, 0, 0));
        // (The far edge lifts first: tipped to face it, never down through the ground on the near side.)
        return UP.add(away.scale(-(.02 + .07 * k + .02 * k * Mth.sin(t * 3.7F)))).normalize();
    }

    /** Torn up off the ground, {@code t} ticks since it broke: twelve pieces of the rim, the hours, the hands. */
    private static void torn(Canvas c, Vec3 at, Vec3 core, float t, int seed) {
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        // Where it was, on the ground: a mark that cools and is gone.
        float mark = 1 - smooth(2, FLIES + 10, t);
        if (c.soft()) c.ring(at, UP, RADIUS, .16F, 0, Mth.TWO_PI, DUSK, .5F * mark);
        if (!c.glow()) return;
        c.ring(at, UP, RADIUS, .05F, 0, Mth.TWO_PI, DEEP, .5F * mark);
        if (t < 8) {
            float k = t / 8;
            c.ring(at, UP, RADIUS + 3 * smooth(0, 1, k), .16F * (1 - k), 0, Mth.TWO_PI, PALE, .9F * (1 - k) * comfort);
            c.glow(at.add(0, .3, 0), 1.6F + k, VIOLET, .5F * (1 - k) * comfort);
        }
        // The pieces nearest the hole go first.
        Vec3 near = LastCutGeometry.facing(at, core, new Vec3(1, 0, 0));
        for (int i = 0; i < 26; i++) {
            boolean hand = i >= 24, hour = !hand && i >= 12;
            float turn = (i % 12 + (hour ? 0 : .5F)) * Mth.TWO_PI / 12;
            Vec3 out = new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), from = at.add(out.scale(hand ? RADIUS * .3 : hour ? RADIUS * .78 : RADIUS));
            float late = hand ? 5 : (float) (1 - out.dot(near)) * 3.5F + 1.5F * hash(seed, i), k = (t - late) / FLIES;
            if (k >= 1) continue;
            Vec3 across = hour || hand ? out : new Vec3(-out.z, 0, out.x);
            float half = (hand ? RADIUS * (i == 24 ? .26F : .4F) : hour ? RADIUS * .09F : RADIUS * .24F), fade = 1 - smooth(.8F, 1, k);
            Vec3 p = HoleGeometry.flying(from, core, k, 1);
            if (k > 0) {
                // Tumbling as it goes, and drawn out behind it.
                float spin = k * (5 + 5 * hash(seed, i + 40));
                across = across.scale(Mth.cos(spin)).add(new Vec3(hash(seed, i + 60) - .5, 1, hash(seed, i + 80) - .5).normalize().scale(Mth.sin(spin)));
                c.line(p, HoleGeometry.flying(from, core, k - .07F, 1), .05F, VIOLET, .7F * fade, 0);
            }
            Vec3 one = p.add(across.scale(half * (1 - .5F * Math.max(0, k)))), two = p.subtract(across.scale(half * (1 - .5F * Math.max(0, k))));
            c.line(one, two, .16F, DEEP, .5F * fade, .5F * fade);
            c.line(one, two, .06F, hour && i % 3 == 0 ? PALE : VIOLET, fade, fade);
            c.line(one, two, .02F, PALE, fade, fade);
        }
    }
}
