package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.entity.client.Dragonskin;
import com.jayptucker.heroesevolved.entity.client.Dragonskin.Point;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.minimal;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.endgame.EndGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The charge in what they wear, at the end of his reveal (endgame/FreeEnergy), on {@link EndGeometry}'s beats: the ring he
 * hears it with, going out over the ground; each charged suit answering as it is crossed; his hand feeling for them; a bolt
 * standing between that hand and each of them, with the charge running up it, thinner as the suit empties; all of it folded
 * into his chest, and out of him. It is Electrokinesis's own lightning (ElectroArt), in blue: nothing else about him is.
 * Then what is left of it on him for as long as he has it, and its way into the ground when his guard is broken.
 */
final class FreeEnergyArt {
    private static final float[] CURRENT = rgb(0x3FA2FF), PALE = rgb(0xBFE4FF), SOOT = rgb(0x3B3F48), DUST = rgb(0xB9B48A);

    private FreeEnergyArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case INHERIT_FREE -> suit(c, a, t);
            case INHERIT_SUPER -> him(c, a, t);
            case INHERIT_GROUNDED -> grounded(c, a, t);
            default -> { }
        }
    }

    /** His open hand, or about where it is while he isn't on the screen. */
    private static Vec3 palm(Canvas c, Entity him) {
        Vec3 at = Dragonskin.drawn(him.getId(), Point.RIGHT_CLAW);
        return at != null ? at : him.getPosition(c.partial()).add(him.getLookAngle().multiply(.7, 0, .7)).add(0, 1.35, 0);
    }
    private static Vec3 chest(Canvas c, Entity him) {
        Vec3 at = Dragonskin.drawn(him.getId(), Point.CHEST);
        return at != null ? at : him.getPosition(c.partial()).add(0, 1.2, 0);
    }

    /** One suit: it answers him, his bolt finds it, and it runs dry. */
    private static void suit(Canvas c, Active a, float t) {
        Entity wearer = a.bound(c), him = c.level.getEntity(a.seed());
        if (wearer == null || him == null || EndClientState.view().stage() != EndBattle.CHANGE) return;
        // Through their own eyes it crawls over the front of them, below where they look out.
        boolean self = wearer == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        Vec3 feet = wearer.getPosition(c.partial()), chest = feet.add(0, self ? .95 : 1.1, 0), palm = palm(c, him);
        float half = self ? .4F : .85F, crossed = (float) feet.distanceTo(him.getPosition(c.partial())) / FREE_SWEEP;
        int tick = (int) c.tick(), seed = wearer.getId() * 131;
        float taken = freeTaken(t), woken = smooth(crossed, crossed + 3, t), alive = woken * (1 - smooth(FREE_DRY - 3, FREE_DRY + 2, t));
        if (alive > .01F) {
            float pull = smooth(FREE_REACH, FREE_BOLT, t), on = alive * (.45F + .55F * pull) * (1 - .6F * taken);
            InheritanceArt.crawl(c, chest, .42F, half, 2 + (int) (5 * pull), on, seed + tick / 2);
            // It lights as the ring goes over it.
            float struck = t - crossed;
            if (struck > 0 && struck < 9) Radiance.glow(c, chest, .5F + .5F * easeOut(struck / 9), CURRENT, 1 - struck / 9, .7F, .4F, 0);
            Radiance.lamp(c, chest, 4 + 5 * pull, CURRENT, on * (.55F + .3F * hash(tick, 3)), false, 0, .2F);
        }
        if (t >= FREE_REACH + 3 && t < FREE_BOLT) {
            // Feeling its way out of his hand to it, forking as it comes.
            float k = clamp((t - FREE_REACH - 3) / (FREE_BOLT - FREE_REACH - 3), 0, 1);
            int s = seed + tick / 4;
            ElectroArt.leader(c, ElectroArt.channel(palm, chest, s, 1.2F), .1F + .9F * k, .05F, .4F + .5F * k, s, 2);
        }
        float own = t - FREE_BOLT;
        if (own >= 0 && t < FREE_DRY) {
            // The stroke; then the channel held open, struck again and again, and the charge running up it into him.
            ElectroArt.bolt(c, chest, palm, own, .17F, 1, seed, 0, 2, 4, false);
            ElectroArt.contact(c, chest, palm.subtract(chest), 1.6F, own, 1, seed);
            float full = 1 - .7F * taken;
            for (int i = 0; i < (minimal() ? 1 : 3); i++) {
                int s = seed + i * 41 + (tick + i) / 3 * 7;
                ElectroArt.stroke(c, ElectroArt.channel(chest, palm, s, .75F + .35F * i), (i == 0 ? .085F : .035F) * full, (i == 0 ? .95F : .6F) * (.75F + .25F * hash(s, 9)));
            }
            Vec3[] line = ElectroArt.channel(chest, palm, seed + tick / 3 * 7, .75F);
            int beads = minimal() ? 3 : 7;
            for (int i = 0; i < beads; i++) {
                float u = (own * .075F + i / (float) beads) % 1, at = u * (line.length - 1);
                int j = Math.min(line.length - 2, (int) at);
                Radiance.glow(c, line[j].lerp(line[j + 1], at - j), (.2F + .16F * u) * full, PALE, smooth(0, .08F, u) * smooth(0, 5, own), .95F, .35F, i * .2F);
            }
            Radiance.lamp(c, chest.lerp(palm, .5), 12, CURRENT, (own < 4 ? 1.2F : .55F + .2F * hash(tick, 5)) * full, own < 4, 0, .1F);
        }
        float after = t - FREE_DRY;
        if (after >= 0 && after < 20) {
            // The end of it leaves them and runs home along the way it came, and what they wear smokes.
            if (after < 7) {
                Vec3[] line = ElectroArt.channel(chest, palm, seed + 3, .7F);
                int from = Math.min(line.length - 2, (int) (after / 7 * (line.length - 1)));
                ElectroArt.stroke(c, java.util.Arrays.copyOfRange(line, from, line.length), .05F, 1 - after / 9);
                Radiance.glow(c, line[from], .3F, PALE, 1 - after / 8, .9F, .3F, 1);
            }
            InheritanceArt.dust(c, chest.add(0, -.2, 0), .15F, .6F, after, 20, 7, .3F, .4F, SOOT, seed);
        }
    }

    /** Him: the ring he hears with, what gathers in his hand, and what it does when he shuts it in his chest. */
    private static void him(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof SylarEntity him)) return;
        int stage = EndClientState.view().stage();
        // (Once he fights, EndBattleArt draws what is on him, a moment after it starts.)
        if (stage != EndBattle.CHANGE && !(stage == EndBattle.SYLAR && EndClientState.age(c.partial()) < 10)) return;
        Vec3 feet = him.getPosition(c.partial()), chest = chest(c, him), palm = palm(c, him);
        int tick = (int) c.tick(), many = Math.max(1, a.seed());
        if (t < FREE_REACH) sweep(c, feet, t);
        float grown = smooth(FREE_REACH + 4, FREE_BOLT, t) * .3F + .7F * freeTaken(t), size = .16F + (.34F + .05F * Math.min(4, many)) * grown;
        if (t >= FREE_REACH + 3 && t < FREE_BURST) {
            // In his hand until he shuts it; then in between his fists, and smaller and smaller.
            float shut = smooth(FREE_DRY, FREE_DRY + 5, t), small = smooth(FREE_DRY + 3, FREE_BURST, t);
            Vec3 at = palm.lerp(chest, shut);
            ElectroArt.knot(c, at, size * (1 - .7F * small), t, 1, him.getId() + 3);
            Radiance.lamp(c, at, 6 + 10 * grown, CURRENT, (.5F + .7F * grown) * (.8F + .2F * hash(tick, 1)), true, 0, .2F);
            if (t >= FREE_BOLT) {
                // Up his arm and over all of him, more of it the more he has.
                for (int i = 0; i < 2; i++) ElectroArt.stroke(c, ElectroArt.channel(palm, chest, tick / 2 * 5 + i * 17, 1.9F), .035F, .85F * (1 - shut));
                InheritanceArt.crawl(c, feet.add(0, 1, 0), .4F, .9F, 2 + (int) (7 * grown), .35F + .6F * grown, tick / 2 * 3 + 11);
                if (hash(tick / 3, 7) < grown) earth(c, chest, feet, 1.2F + 1.4F * hash(tick / 3, 8), hash(tick / 3, 9) * TWO_PI, .035F, .8F, tick / 3);
            }
            // The air is drawn in round him before it goes.
            if (small > 0) Refraction.halo(c, chest, 3.6F * (1 - small) + .35F, .8F, small, .5F, .3F, small);
        }
        float out = t - FREE_BURST;
        if (out >= 0 && out < 26) burst(c, feet, chest, out, 1 + .12F * Math.min(4, many), him.getId());
        if (out >= 0) held(c, him, smooth(0, 6, out));
    }

    /** What he hears with: a thin ring over the lie of the island, and gone. */
    private static void sweep(Canvas c, Vec3 feet, float t) {
        if (!c.glow()) return;
        float r = .6F + t * FREE_SWEEP, on = smooth(0, 3, t) * (1 - smooth(14, 32, t));
        if (on <= .01F) return;
        int n = minimal() ? 40 : 80;
        for (int back = 0; back < 3; back++) {
            float at = r - back * .9F;
            if (at <= .3F) continue;
            Vec3[] line = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) { float ang = i * TWO_PI / n; line[i] = EndBattleArt.ground(c, feet.add(cos(ang) * at, 0, sin(ang) * at)).add(0, .06, 0); }
            c.ribbon(line, back == 0 ? .16F : .07F, back == 0 ? PALE : CURRENT, on * (back == 0 ? .8F : .4F), on * (back == 0 ? .8F : .4F));
        }
    }

    /** All of it out of him at once: a white heart, a ring over the ground, and bolts down into it on every side. */
    private static void burst(Canvas c, Vec3 feet, Vec3 chest, float t, float size, int seed) {
        float k = easeOut(Math.min(1, t / 14)), gone = 1 - smooth(6, 26, t);
        Radiance.glow(c, chest, (1 + 2.4F * k) * size, CURRENT, 1 - smooth(2, 14, t), 1, .5F, .3F);
        Radiance.lamp(c, chest, 26, CURRENT, 1.6F * (1 - smooth(0, 16, t)), true, 0, .1F);
        if (t < 16) Refraction.halo(c, chest, .4F + 7 * k, 1, 1 - t / 16, .5F, .3F, 1 - t / 16);
        ring(c, feet, .8F + 7.5F * size * k, .3F * gone + .04F, gone);
        int n = minimal() ? 5 : 11;
        for (int i = 0; i < n; i++) {
            float ang = (i + .6F * hash(seed, i)) * TWO_PI / n, reach = (3 + 4.5F * hash(seed, i + 20)) * size, late = 4 * hash(seed, i + 40);
            Vec3 foot = EndBattleArt.ground(c, feet.add(cos(ang) * reach, 0, sin(ang) * reach));
            ElectroArt.bolt(c, chest, foot, t - late, .1F, 1, seed + i * 53, 1, 2, 2, false);
            if (t >= late + 1) ElectroArt.contact(c, foot, UP, .8F, t - late - 1, .9F, seed + i);
        }
        InheritanceArt.dust(c, feet, .6F, 6 * size, t, 26, 18, .8F, .4F, DUST, seed);
    }

    private static void ring(Canvas c, Vec3 feet, float r, float width, float alpha) {
        if (!c.glow() || alpha <= .01F) return;
        int n = minimal() ? 32 : 64;
        Vec3[] line = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { float ang = i * TWO_PI / n; line[i] = EndBattleArt.ground(c, feet.add(cos(ang) * r, 0, sin(ang) * r)).add(0, .07, 0); }
        c.ribbon(line, width, CURRENT, alpha, alpha);
        c.ribbon(line, width * .35F, PALE, alpha, alpha);
    }

    /** From him to the ground beside him. */
    private static void earth(Canvas c, Vec3 from, Vec3 feet, float out, float ang, float width, float alpha, int seed) {
        Vec3 foot = EndBattleArt.ground(c, feet.add(cos(ang) * out, 0, sin(ang) * out));
        ElectroArt.stroke(c, ElectroArt.channel(from, foot, seed * 11, 1.3F), width, alpha);
        if (c.glow()) c.glow(foot.add(0, .05, 0), .22F, PALE, alpha * .7F);
    }

    /** What he has of theirs, for as long as he has it: his hands spitting, current all over him, and every few moments a bolt to earth. */
    static void held(Canvas c, SylarEntity him, float on) {
        if (on <= .01F) return;
        int tick = (int) c.tick();
        Vec3 feet = him.getPosition(c.partial()), chest = chest(c, him);
        InheritanceArt.spitting(c, him, on, c.time());
        InheritanceArt.crawl(c, feet.add(0, 1, 0), .5F, .95F, minimal() ? 2 : 6, .8F * on, tick / 2 * 3 + 5);
        int beat = tick / 4;
        if (hash(beat, 21) > .45F) earth(c, chest, feet, 1.1F + 1.8F * hash(beat, 22), hash(beat, 23) * TWO_PI, .04F * (1 - (tick % 4) * .2F), on * (1 - (tick % 4) * .22F), beat);
        Radiance.lamp(c, chest, 9, CURRENT, (.55F + .4F * hash(tick, 24)) * on, false, 0, .3F);
    }

    /** His guard breaks, and it finds the ground: out of him on every side, and none of it left. */
    private static void grounded(Canvas c, Active a, float t) {
        Vec3 feet = a.origin(), chest = a.target();
        float gone = 1 - smooth(4, 24, t);
        int seed = (int) (feet.x * 13 + feet.z * 31), n = minimal() ? 4 : 9;
        Radiance.glow(c, chest, 1.4F * (1 - smooth(0, 10, t)) + .1F, CURRENT, 1 - smooth(0, 10, t), .9F, .5F, .7F);
        Radiance.lamp(c, chest, 18, CURRENT, 1.3F * (1 - smooth(0, 14, t)), true, 0, .1F);
        for (int i = 0; i < n; i++) {
            float ang = (i + .7F * hash(seed, i)) * TWO_PI / n, reach = 1.6F + 2.6F * hash(seed, i + 20), late = 7 * hash(seed, i + 40);
            Vec3 foot = EndBattleArt.ground(c, feet.add(cos(ang) * reach, 0, sin(ang) * reach));
            ElectroArt.bolt(c, chest, foot, t - late, .08F, 1, seed + i * 53, 0, 2, 2, false);
            // It runs on along the ground from there, and is gone.
            float ran = t - late;
            if (ran > 0 && ran < 12) {
                Vec3 far = EndBattleArt.ground(c, feet.add(cos(ang) * (reach + 2.4F * easeOut(ran / 12)), 0, sin(ang) * (reach + 2.4F * easeOut(ran / 12)))).add(0, .06, 0);
                ElectroArt.stroke(c, ElectroArt.channel(foot.add(0, .06, 0), far, seed + i + tick(c) / 2, 1.5F), .035F, (1 - ran / 12) * gone);
            }
        }
        InheritanceArt.dust(c, feet, .4F, 3, t, 24, 10, .6F, .4F, SOOT, seed);
    }
    private static int tick(Canvas c) { return (int) c.tick(); }
}
