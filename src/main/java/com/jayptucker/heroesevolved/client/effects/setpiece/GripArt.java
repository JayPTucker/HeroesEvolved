package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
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
 * Peter's hold on Sylar, the wave that breaks it, and Sylar's way up into the sky and into the middle of himself, as drawn ({@link GripGeometry} and
 * {@link EndGeometry} have the beats and places; {@link LastCutArt} calls this). The hold is his telekinesis, so it is {@link KineticArt}'s far hand:
 * the force leaves the palm the player sees, five fingers of bent air shut on him, and strands of it run back to that palm
 * and tighten whenever he does. What breaks it is the light out of the cracks: violet and white, drawn in to his chest from
 * everything round him and then let go along the ground; more of it every time he splits, shell after shell of it once he is in the air, and at
 * the last all of it back the way it came.
 */
final class GripArt {
    private GripArt() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float[] ASH = Canvas.rgb(0xCFC79A), CHIP = Canvas.rgb(0xDBD79C), DEEP = Canvas.rgb(0x5B3FA8);

    /** Every pass, from the burst until the hole has him; {@code beat} is the cut's own clock, {@code him} where his feet are drawn. */
    static void draw(Canvas c, LastCutPayload cut, float t, float beat, Vec3 him) {
        float a = t - cut.after(), comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        if (cut.company().cast().peter() && beat >= GripGeometry.SEIZE - GripGeometry.WINDUP && a < EndGeometry.WAVE + 16) grip(c, cut, t, beat, a, him, comfort);
        if (a < 0) return;
        if (a >= GripGeometry.GATHER && a < EndGeometry.WAVE + 6) gather(c, cut, a, him, comfort);
        if (a >= EndGeometry.WAVE && a < EndGeometry.WAVE + 60) wave(c, cut, a - EndGeometry.WAVE, comfort);
        for (int i = 0; i < EndGeometry.SPLITS.length; i++) splits(c, him, a - EndGeometry.SPLITS[i], i, comfort);
        for (int i = 1; i < EndGeometry.WAVES.length; i++) aloft(c, cut, a - EndGeometry.WAVES[i], i, comfort);
        if (a >= GripGeometry.RISE_FROM && a < EndGeometry.SWALLOWED + 8) rise(c, cut, a, him, comfort);
        implodes(c, cut, a, him, comfort);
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
    static void fist(Canvas c, Vec3 him, Vec3 to, Vec3 front, float close, float squeeze, float alpha, float clock) {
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
    static void strands(Canvas c, Vec3 from, Vec3 to, Vec3 way, float clock, float alpha, float hard) {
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
    static void flung(Canvas c, Vec3 at, Vec3 along, float k) {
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

    /** He splits, {@code x} ticks ago, the {@code n}th time: spears of light out of him wherever it went, and slivers of it thrown off. */
    private static void splits(Canvas c, Vec3 him, float x, int n, float comfort) {
        if (x < 0 || x > 24) return;
        float worse = n / (EndGeometry.SPLITS.length - 1F), k = x / 14, fade = k >= 1 ? 0 : (1 - k) * (1 - k);
        Vec3 heart = him.add(0, 1.15, 0);
        if (fade > 0) {
            for (int i = 0; i < 5 + n / 2; i++) {
                float turn = hash(131 + n, i) * TWO_PI, up = 1.7F * hash(141 + n, i) - .55F;
                Vec3 aim = new Vec3(cos(turn), up, sin(turn)).normalize(), from = him.add(0, .35 + 1.35 * hash(151 + n, i), 0).add(aim.scale(.16));
                float reach = (.8F + 1.5F * hash(161 + n, i)) * (.8F + .8F * worse) * smooth(0, 2.5F, x);
                Radiance.rays(c, from, aim, .03F, reach, .13F + .12F * hash(171 + n, i), i % 3 == 0 ? PALE : VIOLET, fade * comfort, 3, .75F, n + i * .37F);
            }
            Radiance.glow(c, heart, .7F + .8F * worse, Canvas.mix(VIOLET, WHITE, .35F), fade * comfort, .5F, .45F, n + .3F);
            Radiance.lamp(c, heart, 7 + 4 * worse, Canvas.mix(VIOLET, WHITE, .4F), (1.6F + 1.4F * worse) * fade * comfort, true, 0, n + .1F);
        }
        if (c.glow()) for (int i = 0; i < 12; i++) {
            float turn = hash(181 + n, i) * TWO_PI, speed = .1F + .16F * hash(191 + n, i), life = 12 + 12 * hash(201 + n, i), q = x / life;
            if (q >= 1) continue;
            Vec3 at = him.add(cos(turn) * (.25 + speed * x), .6 + 1.1 * hash(211 + n, i) + .07 * x - .009 * x * x, sin(turn) * (.25 + speed * x));
            c.glow(at, .07F * (1 - q) + .02F, i % 2 == 0 ? PALE : VIOLET, (1 - q));
        }
    }

    /** The {@code n}th wave, {@code x} ticks after it went, out of him in the air: a shell of it every way at once, and where that meets the ground, along the ground. */
    private static void aloft(Canvas c, LastCutPayload cut, float x, int n, float comfort) {
        if (x < 0 || x > 46) return;
        Vec3 ground = cut.ground(), heart = GripGeometry.rising(cut.company().cast(), ground, LastCutClient.hole(), EndGeometry.WAVES[n]).add(0, 1.15, 0);
        float r = (float) GripGeometry.front(x), out = 1 - smooth(8, 30, x), flash = 1 - smooth(0, 12, x);
        Radiance.glow(c, heart, 1.5F + 2.6F * smooth(0, 5, x), Canvas.mix(VIOLET, WHITE, .5F), flash * comfort, .8F, .4F, n + 1.1F);
        Radiance.lamp(c, heart, 20 + 3 * n, Canvas.mix(VIOLET, WHITE, .5F), (3.4F + .7F * n) * (1 - smooth(0, 18, x)) * comfort, true, 0, n + .4F);
        if (out > 0) {
            // Rings of it, each lying its own way, so that it is a ball of it going out from wherever it is seen.
            for (int i = 0; i < 4; i++) {
                double lean = i == 0 ? 0 : .75 + .35 * hash(221 + n, i), turn = n * 1.3 + i * TWO_PI / 3;
                Vec3 axis = new Vec3(Math.sin(lean) * Math.cos(turn), Math.cos(lean), Math.sin(lean) * Math.sin(turn));
                Radiance.hoop(c, heart, axis, r * (1 - .05F * i), (i == 0 ? .42F : .26F) + .2F * out, 0, Radiance.ROUND, i == 0 ? VIOLET : i == 1 ? PALE : DEEP, (i == 0 ? .95F : .7F) * out, .9F, .7F, n * 5 + i);
            }
            if (x < 14) for (int i = 0; i < 6; i++) {
                float turn = i * TWO_PI / 6 + n, up = i % 2 == 0 ? .7F : -.45F;
                Radiance.rays(c, heart, new Vec3(cos(turn), up, sin(turn)).normalize(), .2F, 1.4F + r * .5F, .4F, i % 2 == 0 ? PALE : VIOLET, .7F * (1 - x / 14) * comfort, 5, .8F, n + i * .21F);
            }
        }
        double high = heart.y - ground.y;
        if (r > high) {
            float along = (float) Math.sqrt(r * r - high * high), since = x - (float) GripGeometry.reaches(high);
            float low = 1 - smooth(12, 32, x);
            if (low > 0) {
                Radiance.hoop(c, ground.add(0, .3, 0), UP, along, .4F + .2F * low, 0, Radiance.ROUND, VIOLET, .85F * low, .9F, .7F, n + 21);
                Radiance.hoop(c, ground.add(0, .15, 0), UP, along * 1.05F, .14F, 0, Radiance.ROUND, PALE, .75F * low, .5F, .9F, n + 23);
            }
            InheritanceArt.dust(c, ground, .6F, 13, since, 40, 20, .9F, .4F, ASH, 41 + n);
            if (c.solid()) for (int i = 0; i < 22; i++) {
                float turn = hash(231 + n, i) * TWO_PI, speed = .26F + .4F * hash(241 + n, i), size = .04F + .08F * hash(251 + n, i), lift = .12F + .2F * hash(261 + n, i);
                float far = 1 + speed * 15 * (1 - (float) Math.exp(-since / 13)), up = lift * since - .015F * since * since;
                Vec3 at = ground.add(cos(turn) * far, .06 + Math.max(0, up), sin(turn) * far);
                if (up < -.05F && since > 4 || at.distanceToSqr(c.camera()) < 6) continue;
                c.box(at, size, size * .75F, size, since * .33F + i, since * .27F, i, CHIP, 1);
            }
        }
    }

    /** All of it turns round: every wave he let go comes back in, light and stone after it, closer and faster, until there is a point of it and then no light at all. */
    private static void implodes(Canvas c, LastCutPayload cut, float a, Vec3 him, float comfort) {
        float x = a - EndGeometry.IMPLODES, length = EndGeometry.HOLE_OPEN - EndGeometry.IMPLODES;
        if (x < -2 || x > length + 7) return;
        Vec3 heart = LastCutClient.hole(), ground = cut.ground();
        float k = clamp(x / length, 0, 1), fade = 1 - smooth(length, length + 5, x), clock = c.time();
        // Shells of it, shutting.
        for (int i = 0; i < 4; i++) {
            float q = clamp((x - 2.6F * i) / (length - 2.6F * i), 0, 1);
            if (x < 2.6F * i || q >= 1) continue;
            float r = 11 * (1 - q * q) + .1F, lean = .3F + .5F * i;
            Vec3 axis = new Vec3(Math.sin(lean) * Math.cos(i * 2.1), Math.cos(lean), Math.sin(lean) * Math.sin(i * 2.1));
            Radiance.hoop(c, heart, axis, r, .2F + .3F * (1 - q), 0, Radiance.ROUND, i % 2 == 0 ? VIOLET : PALE, smooth(0, .3F, q) * fade * .95F, .9F, .7F, 61 + i);
        }
        // Lengths of light from every side.
        for (int i = 0; i < 18; i++) {
            float late = .45F * hash(271, i), run = clamp((k - late) / (1 - late), 0, 1.0F);
            if (run <= 0 || run >= 1) continue;
            float turn = hash(272, i) * TWO_PI, up = 2 * hash(273, i) - 1, far = 6 + 6 * hash(274, i);
            Vec3 way = new Vec3(cos(turn) * Math.sqrt(1 - up * up), up, sin(turn) * Math.sqrt(1 - up * up)), bend = way.cross(UP).normalize();
            Vec3[] line = new Vec3[8];
            float[] w = new float[8], al = new float[8];
            for (int j = 0; j < 8; j++) {
                float at = clamp(run * run - .22F * (1 - j / 7F) * (1 - run * .5F), 0, 1);
                line[j] = heart.add(way.scale(far * (1 - at))).add(bend.scale(1.6 * Math.sin(Math.PI * at)));
                w[j] = .04F + .1F * j / 7;
                al[j] = smooth(0, .15F, run) * fade * j / 7F;
            }
            Radiance.plasma(c, line, w, al, i % 3 == 0 ? PALE : VIOLET, .3F, .7F, i * 1.7F);
        }
        // What it has off the ground, up into him.
        if (c.solid()) for (int i = 0; i < 40; i++) {
            float late = .5F * hash(281, i), run = clamp((k - late) / (1 - late), 0, 1);
            if (run <= 0 || run >= 1) continue;
            float turn = hash(282, i) * TWO_PI, r = 1 + 6 * hash(283, i), size = (.05F + .1F * hash(284, i)) * (1 - .8F * run);
            c.box(ground.add(cos(turn) * r, .1, sin(turn) * r).lerp(heart, run * run * run), size, size * .8F, size, clock * .3F + i, clock * .2F, i, CHIP, 1);
        }
        float hot = smooth(0, length * .8F, x);
        Radiance.glow(c, heart, .5F + 1.8F * (1 - k) + .9F * hot, Canvas.mix(VIOLET, WHITE, .3F + .6F * k), hot * fade * comfort, .5F + .5F * k, .35F, 3.3F);
        Radiance.lamp(c, heart, 24, Canvas.mix(VIOLET, WHITE, .5F), 4.6F * hot * hot * fade * comfort, true, 0, .7F);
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

    /** On his way up: the light that has him, and what it lifts off the ground after him. */
    private static void rise(Canvas c, LastCutPayload cut, float a, Vec3 him, float comfort) {
        float on = smooth(GripGeometry.RISE_FROM, GripGeometry.RISE_FROM + 14, a), gone = 1 - smooth(EndGeometry.IMPLODES + 4, EndGeometry.HOLE_OPEN, a), k = on * gone, clock = c.time();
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
        InheritanceArt.dust(c, ground, .5F, 3.2F, positiveModulo(a - GripGeometry.RISE_FROM, 30), 30, 9, .5F, .26F * k, ASH, 31 + (int) ((a - GripGeometry.RISE_FROM) / 30));
        if (c.solid()) for (int i = 0; i < 26; i++) {
            float run = positiveModulo(hash(111, i) + a * (.012F + .01F * hash(112, i)), 1), turn = hash(113, i) * TWO_PI + run * 2.4F, r = .5F + 1.9F * hash(114, i) * (1 - .5F * run), size = (.03F + .06F * hash(115, i)) * smooth(0, .12F, run) * (1 - smooth(.75F, 1, run)) * k;
            if (size > .004F) c.box(ground.add(cos(turn) * r, run * (high + 1), sin(turn) * r), size, size * .8F, size, clock * .09F + i, clock * .07F, i, CHIP, 1);
        }
    }
}
