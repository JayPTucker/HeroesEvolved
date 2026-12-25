package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.endgame.GraspGeometry.Held;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.entity.client.Dragonskin;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.endgame.GraspGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Sylar's telekinesis shut on all of them at once ({@link com.jayptucker.heroesevolved.endgame.GraspGeometry}), as drawn: the
 * far hand Peter has him in later is his here ({@link GripArt}), one of it for each of them, and every one hangs by its
 * strands from the one palm. Under whoever is about to be gone, the clock of their own power opens on the ground, and
 * runs backwards. When he lets go, the hands come open and the strands fall slack.
 */
final class GraspArt {
    private GraspArt() {}

    private static final Vec3 SKY = new Vec3(0, 1, 0);
    private static final float[] ASH = Canvas.rgb(0xCFC79A), CHIP = Canvas.rgb(0xDBD79C);

    /** Every pass, {@code t} on the film's clock. */
    static void draw(Canvas c, LastCutPayload cut, float t, float comfort) {
        float u = t + GRASP;
        int drops = cut.drops();
        if (u < RAISES || t > drops + 30) return;
        Entity him = LastCutClient.sylar();
        if (him == null) return;
        Vec3 palm = palm(c, cut, him);
        // It gathers in his hand as it goes back.
        if (u < SHUT) { if (c.glow()) c.glow(palm, .14F + .3F * smooth(RAISES, SHUT, u), KineticArt.ORCHID, .6F * smooth(RAISES, SHUT - 2, u)); }
        else if (c.glow() && t < drops + 5) c.glow(palm, .2F, KineticArt.BLUSH, .6F * (1 - smooth(drops, drops + 5, t)));
        for (Held h : cut.held()) {
            Entity e = c.level.getEntity(h.who());
            if (e == null) continue;
            // Out of his hand before anyone else is: it shuts on nothing.
            boolean one = h.who() == cut.stabber();
            hand(c, h, e, palm, u, one ? LastCutGeometry.BLINK_OUT : drops, one, t);
            if (one && cut.blink()) clock(c, h, t, comfort);
        }
    }

    /** One of them in it: {@code lets} is when it no longer has them. */
    private static void hand(Canvas c, Held h, Entity e, Vec3 palm, float u, int lets, boolean gone, float t) {
        float since = u - SHUT + 3, clock = c.time() + h.who() * 7, loose = t - lets;
        if (since < 0) return;
        Vec3 feet = loose > 0 ? at(h, Math.min(t, lets), lets) : e.getPosition(c.partial);
        // (On their knee it has them lower.)
        Vec3 body = feet.subtract(0, .5 * (1 - smooth(SHUT, SHUT + 4, u)), 0), chest = body.add(0, 1.1, 0), way = chest.subtract(palm);
        float out = smooth(0, 3, since), shut = smooth(2, 5, since);
        // The strands run out from his palm ahead of the hand they are the wrist of.
        if (loose <= 0) {
            float hard = 1 - smooth(UP, UP + 14, u);
            // (Thin once he only holds them: there are as many of these as there are of them, and faces to be seen through it.)
            GripArt.strands(c, palm, palm.add(way.scale(out)), way.scale(out), clock, out * (.15F + .6F * hard), .35F + .65F * hard);
            if (shut > 0) GripArt.fist(c, body, way.reverse(), way.reverse(), shut, .5F * hard, .24F + .5F * hard, clock);
            float closed = u - SHUT;
            if (closed >= 0 && closed < 9) GripArt.flung(c, chest, way.normalize(), closed / 9);
        } else if (loose < 12) {
            // Nothing in it: the fingers snap shut on where they were; let go of, they come open.
            float fade = .7F * (1 - loose / 12);
            GripArt.fist(c, body, way.reverse(), way.reverse(), gone ? 1 : 1 - .8F * smooth(0, 7, loose), gone ? 1.6F : 0, .8F * fade * fade, clock);
            GripArt.strands(c, palm.lerp(chest, .5F * loose / 12), chest.subtract(0, .5 * loose / 12, 0), way.scale(1 - .5 * loose / 12), clock, .5F * fade * fade, 0);
        }
        float hoist = u - HOIST;
        if (hoist >= 0 && hoist < 24) InheritanceArt.dust(c, h.mark(), .2F, 1.3F, hoist, 24, 6, .34F, .3F, ASH, h.who());
        float down = t - lets - FALLS;
        if (!gone && down >= 0 && down < 22) InheritanceArt.dust(c, h.mark(), .3F, 1.5F, down, 22, 8, .4F, .34F, ASH, h.who() + 3);
        // What came up off the ground with them, turning under their feet for as long as he has them, and falling after.
        if (c.solid() && hoist > 0 && loose < 9) for (int i = 0; i < 7; i++) {
            float up = smooth(i * .8F, 12 + i * .8F, hoist), turn = hash(71 + h.who(), i) * TWO_PI + clock * (.012F + .012F * hash(72, i)), r = .35F + .55F * hash(73 + h.who(), i), size = .03F + .05F * hash(74, i);
            double high = -.05 + up * (.12 + .9 * hash(76 + h.who(), i) + .05 * sin(clock * .07F + i * 1.9F));
            if (loose > 0) high = Math.max(-.05, high - .05 * loose * loose);
            c.box(h.mark().add(cos(turn) * r, high, sin(turn) * r), size, size * .8F, size, clock * .02F + i, clock * .014F * (i % 2 == 0 ? 1 : -1), i, CHIP, 1);
        }
    }

    /** The clock of whoever can stop time, on the ground under them while he has them: its hands run back, faster and faster, until they are gone. */
    private static void clock(Canvas c, Held h, float t, float comfort) {
        float x = t + GRASP - EYES, gone = t - LastCutGeometry.BLINK_OUT;
        if (!c.glow() || x < -6 || gone > 8) return;
        float k = smooth(-6, 10, x), fade = k * (1 - smooth(0, 8, gone)), radius = .35F + .95F * k, turn = .035F * Math.max(0, x) * Math.max(0, x);
        Vec3 floor = h.mark().add(0, .06, 0);
        c.ring(floor, SKY, radius, .07F, 0, TWO_PI, LastCutArt.GOLD, .95F * fade);
        c.ring(floor, SKY, radius * .8F, .03F, 0, TWO_PI, LastCutArt.AMBER, .7F * fade);
        for (int i = 0; i < 12; i++) c.spoke(floor, SKY, i * TWO_PI / 12, radius * .84F, radius * .96F, i % 3 == 0 ? .06F : .035F, LastCutArt.PALE, .9F * fade);
        c.spoke(floor, SKY, -turn, .05F, radius * .72F, .035F, LastCutArt.PALE, fade);
        c.spoke(floor, SKY, -turn / 12, .05F, radius * .5F, .055F, LastCutArt.GOLD, fade);
        Radiance.lamp(c, floor.add(0, .5, 0), 4, LastCutArt.GOLD, 1.1F * fade * comfort, false, 0, .2F);
    }

    /** His open hand as it was last drawn, or about where it is. */
    private static Vec3 palm(Canvas c, LastCutPayload cut, Entity him) {
        Vec3 at = Dragonskin.drawn(him.getId(), Dragonskin.Point.RIGHT_CLAW), feet = him.getPosition(c.partial);
        if (at != null && at.distanceToSqr(feet) < 9) return at;
        return feet.add(toward(cut.held(), cut.ground(), cut.facing()).scale(.45)).add(0, 1.95, 0);
    }
}
