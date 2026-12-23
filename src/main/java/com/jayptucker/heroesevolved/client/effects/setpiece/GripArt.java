package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.LastCutArt.PALE;
import static com.jayptucker.heroesevolved.client.effects.setpiece.LastCutArt.VIOLET;
import static com.jayptucker.heroesevolved.client.effects.setpiece.LastCutArt.WHITE;
import static net.minecraft.util.Mth.*;

/**
 * Peter's hold on Sylar, the wave that breaks it, and Sylar's way up into the sky, as drawn ({@link GripGeometry} has the
 * beats and places; {@link LastCutArt} calls this). The hold is his telekinesis, so it is {@link KineticArt}'s far hand:
 * the force leaves the palm the player sees, five fingers of bent air shut on him, and strands of it run back to that palm
 * and tighten whenever he does. What breaks it is the light out of the cracks: violet and white, drawn in to his chest from
 * everything round him and then let go along the ground.
 */
final class GripArt {
    private GripArt() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float[] ASH = Canvas.rgb(0xCFC79A), CHIP = Canvas.rgb(0xDBD79C), DEEP = Canvas.rgb(0x5B3FA8);

    /** Every pass, from the burst until the hole has him; {@code beat} is the cut's own clock, {@code him} where his feet are drawn. */
    static void draw(Canvas c, LastCutPayload cut, float t, float beat, Vec3 him) {
        float a = t - cut.after(), comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        if (cut.company().cast().peter() && beat >= GripGeometry.SEIZE - GripGeometry.WINDUP && a < EndGeometry.WAVE + 16) grip(c, cut, t, beat, a, him, comfort);
        if (a >= GripGeometry.GATHER && a < EndGeometry.WAVE + 6) gather(c, cut, a, him, comfort);
        if (a >= EndGeometry.WAVE && a < EndGeometry.WAVE + 60) wave(c, cut, a - EndGeometry.WAVE, comfort);
        if (a >= EndGeometry.WAVE + 6 && a < EndGeometry.SWALLOWED) rise(c, cut, a, him, comfort);
    }

    // ------------------------------------------------------------------
    // The far hand
    // ------------------------------------------------------------------

    private static void grip(Canvas c, LastCutPayload cut, float t, float beat, float a, Vec3 him, float comfort) {
        Entity peter = LastCutClient.company(Who.PETER);
        if (!(peter instanceof StoryActorEntity actor)) return;
        Vec3 drawn = StoryActorRenderer.palm(actor);
        Vec3 palm = peter.getPosition(c.partial).add(drawn == null ? new Vec3(0, 1.4, 0) : drawn), chest = him.add(0, 1.15, 0), way = chest.subtract(palm);
        float since = beat - GripGeometry.SEIZE, clock = c.time(), wrung = GripGeometry.wrung(cut.company().cast(), t - cut.over());
        if (since < 0) {
            // It gathers in the hand as it goes back.
            float k = 1 + since / GripGeometry.WINDUP;
            if (c.glow()) c.glow(palm, .16F + .2F * k, KineticArt.ORCHID, .55F * k);
            return;
        }
        float flight = GripGeometry.CLOSED - GripGeometry.SEIZE - 1;
        if (since < flight) {
            // On its way: the strands run out from the palm ahead of the hand they will be the wrist of.
            float u = smooth(0, flight, since);
            Vec3 tip = palm.lerp(chest, u);
            strands(c, palm, tip, tip.subtract(palm), clock, .9F, .5F);
            if (c.soft()) c.disc(tip, way, .25F + .4F * u, KineticArt.SHADOW, .4F, 0);
            if (c.glow()) c.glow(tip, .2F + .3F * u, KineticArt.ORCHID, .7F);
        }
        float shut = smooth(flight - 1, flight + 2, since), hauls = smooth(GripGeometry.HOIST - 2, GripGeometry.HOIST + 1, beat) * (1 - smooth(GripGeometry.UP, GripGeometry.UP + 14, beat));
        // It gives as he draws everything in, and comes apart as he lets go.
        float gives = a < GripGeometry.STRAINS ? 0 : smooth(GripGeometry.STRAINS, EndGeometry.WAVE, a), broken = a < EndGeometry.WAVE ? 0 : a - EndGeometry.WAVE;
        float hard = Math.max(Math.max(hauls, wrung), Math.max(gives, 1 - smooth(GripGeometry.CLOSED + 4, GripGeometry.CLOSED + 16, beat)));
        if (broken > 0) { shattered(c, him, palm, broken); return; }
        if (shut > 0) {
            // Thinner while he only holds him, so faces can be seen through it.
            float alpha = .3F + .6F * hard;
            fist(c, him, way.reverse(), cut.facing(), shut * (1 - .3F * gives), Math.max(wrung, hauls) - .4F * gives, alpha, clock);
            strands(c, palm, chest, way, clock, shut * (.32F + .6F * hard), hard);
            if (c.glow()) c.glow(palm, .16F + .1F * hard, KineticArt.BLUSH, .4F + .35F * hard);
        }
        float closed = beat - GripGeometry.CLOSED;
        if (closed >= 0 && closed < 22) {
            // What doesn't fit in it, squeezed out from between the fingers as they shut.
            if (closed < 9) flung(c, chest, way.normalize(), closed / 9);
            InheritanceArt.dust(c, cut.ground().add(cut.facing().scale(GripGeometry.LURCHED)), .3F, 1.7F, closed, 22, 9, .4F, .4F, ASH, 7);
        }
        float hoist = beat - GripGeometry.HOIST;
        if (hoist >= 0 && hoist < 26) InheritanceArt.dust(c, cut.ground(), .2F, 1.5F, hoist, 26, 8, .38F, .34F, ASH, 9);
        // What it pulled up off the ground with him, turning slowly under his feet for as long as it has him.
        if (c.solid() && hoist > 0) for (int i = 0; i < 9; i++) {
            float up = smooth(i * .8F, 12 + i * .8F, hoist), turn = hash(71, i) * TWO_PI + clock * (.012F + .012F * hash(72, i)), r = .45F + .65F * hash(73, i), size = .035F + .055F * hash(74, i);
            float bob = .05F * sin(clock * .07F + i * 1.9F) + .12F * wrung * hash(75, i), shiver = .05F * gives * sin(clock * 2.1F + i * 3);
            c.box(cut.ground().add(cos(turn) * r, -.06 + up * (.15 + .5 * hash(76, i) + bob), sin(turn) * r + shiver), size, size * .8F, size, clock * .02F + i, clock * .014F * (i % 2 == 0 ? 1 : -1), i, CHIP, 1);
        }
    }

    /**
     * The far hand, shut round him from Peter's side ({@code to} him): the palm against that arm, four fingers one over
     * another round the {@code front} of him and away behind, the thumb round the other way. From his hips to his shoulders, so his
     * face is his own.
     */
    private static void fist(Canvas c, Vec3 him, Vec3 to, Vec3 front, float close, float squeeze, float alpha, float clock) {
        if (c.solid() || alpha * close <= .01F) return;
        Vec3 near = new Vec3(to.x, 0, to.z).normalize(), across = near.cross(UP).normalize(), side = across.dot(front) < 0 ? across.reverse() : across;
        double r = .56 - .08 * squeeze + .75 * (1 - close);
        for (int f = 0; f < 4; f++) {
            double high = .7 + .225 * f, reach = (3.7 - .22 * Math.abs(f - 1.6)) * (.5 + .5 * close), shake = (.015 + .03 * Math.max(0, squeeze)) * Math.sin(clock * 1.9 + f * 2.1);
            Vec3[] finger = new Vec3[13];
            for (int i = 0; i < finger.length; i++) {
                double u = i / (finger.length - 1.0), angle = -.5 + reach * u;
                finger[i] = him.add(near.scale(Math.cos(angle) * (r + shake))).add(side.scale(Math.sin(angle) * (r + shake))).add(0, high + .07 * Math.sin(Math.PI * u) - .05 * u, 0);
            }
            KineticArt.finger(c, finger, .15F - .012F * Math.abs(f - 1.5F), close * alpha);
            if (c.glow()) for (int joint : new int[]{4, 8, 12}) c.glow(finger[joint], .06F, joint == 12 ? KineticArt.CORE : KineticArt.BLUSH, close * alpha * .45F);
        }
        Vec3[] thumb = new Vec3[9];
        for (int i = 0; i < thumb.length; i++) {
            double u = i / (thumb.length - 1.0), angle = .35 - 2.15 * (.5 + .5 * close) * u;
            thumb[i] = him.add(near.scale(Math.cos(angle) * (r + .03))).add(side.scale(Math.sin(angle) * (r + .03))).add(0, 1.02 + .34 * u, 0);
        }
        KineticArt.finger(c, thumb, .17F, close * alpha);
        // The palm, and the wrist going back toward his own.
        Vec3 palm = him.add(near.scale(r + .06)).add(0, 1.04, 0);
        if (c.soft()) c.disc(palm, near, .44F, KineticArt.SHADOW, .3F * close * alpha, .05F * close * alpha);
        if (c.glow()) c.disc(palm, near, .42F, KineticArt.ORCHID, .1F * close * alpha, .3F * close * alpha);
        KineticArt.stroke(c, new Vec3[]{palm.add(near.scale(.9)), palm.add(near.scale(.35)), palm}, .3F, 0, .5F * close * alpha);
    }

    /** Strands of bent air from his palm to what it holds, bowed round each other, light running along them to it. */
    private static void strands(Canvas c, Vec3 from, Vec3 to, Vec3 way, float clock, float alpha, float hard) {
        if (c.solid() || way.lengthSqr() < .04) return;
        Vec3 d = way.normalize(), side = d.cross(UP).normalize(), lift = side.cross(d);
        double length = way.length();
        for (int s = 0; s < 3; s++) {
            Vec3[] line = new Vec3[15];
            for (int i = 0; i < line.length; i++) {
                double k = i / (line.length - 1.0), bow = Math.sin(Math.PI * k) * Math.min(.34, .06 * length) * (1 - .55 * hard), turn = s * TWO_PI / 3 + k * 3.4 - clock * .05;
                double shake = .03 * hard * Math.sin(clock * 2.3 + i * 1.7 + s);
                line[i] = from.add(way.scale(k)).add(side.scale(Math.cos(turn) * bow + shake)).add(lift.scale(Math.sin(turn) * bow - shake));
            }
            KineticArt.stroke(c, line, .075F + .05F * hard, alpha, alpha * .75F);
            if (c.glow()) {
                float run = positiveModulo(clock * .045F + s / 3F, 1);
                int at = Math.min(line.length - 2, (int) (run * (line.length - 1)));
                c.glow(line[at].lerp(line[at + 1], run * (line.length - 1) - at), .09F + .05F * hard, KineticArt.CORE, alpha * (float) Math.sin(Math.PI * run));
            }
        }
    }

    /** The fingers blown off him, and what is left of the strands snapping back at the hand. */
    private static void shattered(Canvas c, Vec3 him, Vec3 palm, float x) {
        float fade = 1 - x / 16;
        if (fade <= 0) return;
        for (int i = 0; i < 22; i++) {
            float turn = hash(81, i) * TWO_PI, high = .2F + 2.1F * hash(82, i);
            Vec3 out = new Vec3(cos(turn), .7 * (hash(83, i) - .3), sin(turn)).normalize();
            Vec3 at = him.add(0, high, 0).add(out.scale(.6 + GripGeometry.front(x) * (.45 + .4 * hash(84, i))));
            Vec3 along = out.cross(new Vec3(hash(85, i) - .5, 1, hash(86, i) - .5)).normalize().scale(.18 + .3 * hash(87, i));
            KineticArt.stroke(c, new Vec3[]{at.subtract(along), at.add(out.scale(.08)), at.add(along)}, .09F, fade, fade * .4F);
        }
        if (c.glow()) c.glow(palm, .5F * fade, KineticArt.CORE, .8F * fade);
    }

    /** Short flicks of force out of a hand shutting at {@code at}, {@code k} of the way gone: across the way it came ({@code along}), no two alike. */
    private static void flung(Canvas c, Vec3 at, Vec3 along, float k) {
        Vec3 across = along.cross(UP).normalize(), up = across.cross(along).normalize();
        for (int i = 0; i < 13; i++) {
            float turn = (i + .8F * hash(121, i)) / 13 * TWO_PI, late = .25F * hash(122, i), u = clamp((k - late) / (1 - late), 0, 1);
            if (u <= 0) continue;
            Vec3 out = across.scale(cos(turn)).add(up.scale(sin(turn))).add(along.scale(.9 * (hash(123, i) - .35))).normalize();
            float far = .55F + (.5F + .9F * hash(124, i)) * (1 - (1 - u) * (1 - u)), length = (.2F + .35F * hash(125, i)) * (1 - u) + .04F, fade = 1 - u * u;
            Vec3 tip = at.add(out.scale(far)).subtract(0, .25 * u * u, 0);
            KineticArt.stroke(c, new Vec3[]{tip.subtract(out.scale(length)), tip.subtract(out.scale(length * .4)).add(0, .02, 0), tip}, .07F * (1 - .5F * u), fade, fade * .5F);
        }
    }

    // ------------------------------------------------------------------
    // The wave
    // ------------------------------------------------------------------

    /** Everything goes in to him: light off the ground in long curves, dust after it, and his chest burning brighter for it. */
    private static void gather(Canvas c, LastCutPayload cut, float a, Vec3 him, float comfort) {
        float k = clamp((a - GripGeometry.GATHER) / (EndGeometry.WAVE - GripGeometry.GATHER), 0, 1), fade = 1 - smooth(EndGeometry.WAVE, EndGeometry.WAVE + 4, a), clock = c.time();
        Vec3 chest = him.add(0, 1.1, 0), ground = cut.ground();
        Radiance.drain(c, ground.add(0, .05, 0), 7.5F, .35F + .65F * k, .45F * k, .85F * smooth(0, .3F, k) * fade, VIOLET, .3F);
        for (int i = 0; i < 11; i++) {
            // Each is a length of light on its way in: out at the rim, over the ground, and up into him, quicker as it goes on.
            float run = positiveModulo(hash(91, i) + (a - GripGeometry.GATHER) * (.028F + .03F * k), 1), turn = hash(92, i) * TWO_PI + i, live = smooth(0, .15F, run) * (1 - smooth(.86F, 1, run)) * smooth(0, .2F, k) * fade;
            if (live <= .01F) continue;
            Vec3[] line = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) {
                float at = clamp(run - .3F * (1 - j / 8F), 0, 1), r = (6.5F + 2.5F * hash(93, i)) * (1 - at) * (1 - at) + .12F, spin = turn + 2.2F * at;
                double high = lerp(at * at * at, .12F + .5F * hash(94, i), (float) (chest.y - ground.y));
                line[j] = new Vec3(chest.x + cos(spin) * r, ground.y + high, chest.z + sin(spin) * r);
                w[j] = .05F + .11F * j / 8;
                al[j] = live * j / 8F * .95F;
            }
            Radiance.plasma(c, line, w, al, i % 3 == 0 ? PALE : VIOLET, .35F, .55F, i * 1.3F);
        }
        if (c.solid()) for (int i = 0; i < 16; i++) {
            float run = positiveModulo(hash(95, i) + (a - GripGeometry.GATHER) * (.02F + .025F * k), 1), turn = hash(96, i) * TWO_PI + 1.6F * run, r = 6 * (1 - run) * (1 - run) + .7F, size = (.03F + .05F * hash(97, i)) * smooth(0, .15F, run) * (1 - smooth(.8F, 1, run)) * fade;
            if (size > .004F) c.box(ground.add(cos(turn) * r, .05 + .9 * run * run, sin(turn) * r), size, size, size, clock * .15F + i, clock * .1F, i, CHIP, 1);
        }
        Radiance.glow(c, chest, .7F + 1.5F * k, VIOLET, (.35F + .65F * k) * fade * comfort, .25F + .6F * k, .35F, .7F);
        Radiance.lamp(c, chest, 5 + 6 * k, Canvas.mix(VIOLET, WHITE, .4F), 1.9F * k * k * fade, true, 0, .2F);
    }

    /** It goes: light out of every crack in him, and the front of it along the ground with everything loose carried before it. */
    private static void wave(Canvas c, LastCutPayload cut, float x, float comfort) {
        Vec3 ground = cut.ground(), heart = ground.add(0, 1.6, 0);
        float r = (float) GripGeometry.front(x), out = 1 - smooth(12, 34, x);
        // The flash of it, on him and on everything near.
        Radiance.glow(c, heart, 1.6F + 3.2F * smooth(0, 5, x), Canvas.mix(VIOLET, WHITE, .5F), (1 - smooth(1, 13, x)) * comfort, .8F, .4F, 1.1F);
        Radiance.lamp(c, heart, 18, Canvas.mix(VIOLET, WHITE, .55F), 4.4F * (1 - smooth(0, 20, x)) * comfort, true, 0, .4F);
        // Light bursting out of every crack in him.
        if (x < 12) {
            float skin = (1 - x / 12) * (1 - x / 12);
            for (int i = 0; i < 5; i++) {
                // (Up and out of him every way but down: the ground has the rest.)
                Vec3 aim = new Vec3(Math.cos(i * TWO_PI / 4 + .5), i == 4 ? 3 : .55, Math.sin(i * TWO_PI / 4 + .5)).normalize();
                Radiance.rays(c, heart, aim, .2F, 1.5F + r * .75F, .55F, i % 2 == 0 ? PALE : VIOLET, .8F * skin * comfort, 5, .8F, .13F + i * .21F);
            }
        }
        // The front: a low wall of light, ragged, its foot on the ground, and a thinner one riding ahead of it.
        if (out > 0) {
            Radiance.hoop(c, ground.add(0, .32, 0), UP, r, .5F + .3F * out, 0, TWO_PI, VIOLET, .95F * out, .9F, .75F, 11);
            Radiance.hoop(c, ground.add(0, .95 + .02 * x, 0), UP, r * .97F, .34F, 0, TWO_PI, DEEP, .8F * out, 1.1F, .35F, 12);
            Radiance.hoop(c, ground.add(0, .16, 0), UP, r * 1.05F, .16F, 0, TWO_PI, PALE, .9F * out, .5F, .9F, 13);
        }
        InheritanceArt.dust(c, ground, .8F, 17, x, 46, 30, 1.0F, .5F, ASH, 21);
        InheritanceArt.dust(c, ground, .4F, 9, x, 54, 16, .9F, .42F, ASH, 22);
        // Chips of the island, thrown out along the ground with it.
        if (c.solid()) for (int i = 0; i < 40; i++) {
            float turn = hash(101, i) * TWO_PI, speed = .28F + .5F * hash(102, i), lift = .1F + .2F * hash(103, i), size = .04F + .09F * hash(104, i);
            float far = 1 + speed * 16 * (1 - (float) Math.exp(-x / 14)), high = lift * x - .016F * x * x;
            Vec3 at = ground.add(cos(turn) * far, .06 + Math.max(0, high), sin(turn) * far);
            // (None across the lens.)
            if (high < -.05F && x > 4 || at.distanceToSqr(c.camera()) < 6) continue;
            c.box(at, size, size * .75F, size, x * .35F + i, x * .28F, i, CHIP, 1);
        }
    }

    // ------------------------------------------------------------------
    // Up
    // ------------------------------------------------------------------

    /** On his way up: the light he stands on, what it lifts off the ground after him, and both hands' worth of it thrown at the sky. */
    private static void rise(Canvas c, LastCutPayload cut, float a, Vec3 him, float comfort) {
        float on = smooth(EndGeometry.WAVE + 6, GripGeometry.RISE_FROM + 8, a), gone = 1 - smooth(EndGeometry.HOLE_OPEN + 18, EndGeometry.SWALLOWED - 14, a), k = on * gone, clock = c.time();
        if (k <= .01F) return;
        Vec3 ground = cut.ground(), feet = him.add(0, .05, 0);
        double high = Math.max(.2, him.y - ground.y);
        Radiance.glow(c, feet, .5F, PALE, .6F * k * comfort, .6F, .5F, 1.9F);
        // Two ribbons of it wind up from the ground to his feet, and die away below him as he leaves them.
        for (int s = 0; s < 3; s++) {
            Vec3[] line = new Vec3[19];
            float[] w = new float[19], al = new float[19];
            double tail = Math.min(high, 5.5);
            for (int i = 0; i < 19; i++) {
                float q = i / 18F, turn = s * TWO_PI / 3 + q * 5.2F - clock * .16F, r = .16F + .75F * q * (1 - .35F * q);
                line[i] = feet.add(cos(turn) * r, -tail * q, sin(turn) * r);
                w[i] = .07F + .12F * q;
                al[i] = k * (1 - q) * (1 - q) * .95F;
            }
            Radiance.plasma(c, line, w, al, s == 0 ? PALE : VIOLET, .5F, .5F, s * 2.7F);
        }
        Radiance.lamp(c, him.add(0, .8, 0), 8, Canvas.mix(VIOLET, WHITE, .35F), 1.3F * k, true, 0, .6F);
        if (a < EndGeometry.HOLE_OPEN + 10) InheritanceArt.dust(c, ground, .5F, 3.2F, positiveModulo(a - GripGeometry.RISE_FROM, 30), 30, 9, .5F, .26F * k, ASH, 31 + (int) ((a - GripGeometry.RISE_FROM) / 30));
        if (c.solid()) for (int i = 0; i < 26; i++) {
            float run = positiveModulo(hash(111, i) + a * (.012F + .01F * hash(112, i)), 1), turn = hash(113, i) * TWO_PI + run * 2.4F, r = .5F + 1.9F * hash(114, i) * (1 - .5F * run), size = (.03F + .06F * hash(115, i)) * smooth(0, .12F, run) * (1 - smooth(.75F, 1, run)) * k;
            if (size > .004F) c.box(ground.add(cos(turn) * r, run * (high + 1), sin(turn) * r), size, size * .8F, size, clock * .09F + i, clock * .07F, i, CHIP, 1);
        }
        // It opens where his hands put it.
        float x = a - EndGeometry.HOLE_OPEN + 3;
        if (x > 0 && x < 26) {
            Vec3 hole = LastCutClient.hole();
            float runs = smooth(0, 5, x), fade = 1 - smooth(9, 26, x);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 hand = him.add(cut.facing().cross(UP).normalize().scale(.34 * s)).add(0, 2.05, 0);
                Vec3[] line = new Vec3[13];
                float[] w = new float[13], al = new float[13];
                for (int i = 0; i < 13; i++) {
                    float q = runs * i / 12F;
                    double bow = Math.sin(Math.PI * i / 12) * .55 * s;
                    line[i] = hand.lerp(hole, q).add(cut.facing().cross(UP).normalize().scale(bow + .12 * Math.sin(clock * 1.3 + i)));
                    w[i] = .14F + .1F * i / 12;
                    al[i] = fade;
                }
                Radiance.plasma(c, line, w, al, VIOLET, .6F, .85F, 5 + s);
                Radiance.glow(c, hand, .6F, WHITE, fade * comfort, .8F, .3F, 2);
            }
        }
    }
}
