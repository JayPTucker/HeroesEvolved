package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.Inheritance;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry.Ghost;
import com.jayptucker.heroesevolved.endgame.InheritanceView;
import com.jayptucker.heroesevolved.entity.client.Dragonskin;
import com.jayptucker.heroesevolved.entity.client.Dragonskin.Point;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Sylar in the End, after the Dragon has turned out to be him (endgame/Inheritance): everything his blows leave. One palette:
 * his hide's violet-black, the light in its cracks from violet to white, and the pale of bone. What a blow does it does to
 * the ground: it splits open where the blow will land ({@link Radiance#rift}) with the light coming up out of it, and once it
 * has landed the same cracks cool. Rock thrown up is the island's own end stone; the tower tops are its own obsidian.
 *
 * <p>A slash leaves the talon, wing or tail the player saw move: {@link Dragonskin#trail} keeps where each was drawn.</p>
 */
final class InheritanceArt {
    /** White at its hottest: the Dragon's (setpiece/SealArt) as well as his. */
    static final float[] HOT = rgb(0xF1E4FF);
    private static final float[] VIOLET = rgb(0x9A52FF), DEEP = rgb(0x5B22CC), HIDE = rgb(0x1B1424), BONE = rgb(0xD8CDBE),
            FLAME = rgb(0xD96BFF), SMOKE = rgb(0x2A1B3A), DUST = rgb(0xB9B48A), PAST = rgb(0xA9BCFF), CHAIN = rgb(0x575162), SEAL = rgb(0xFFDD9A),
            CURRENT = rgb(0x3FA2FF), BRASS = rgb(0xC79A4B), LEAD = rgb(0x6E5140);
    private static final BlockState STONE = Blocks.END_STONE.defaultBlockState(), OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState(), WEEPING = Blocks.CRYING_OBSIDIAN.defaultBlockState();

    private InheritanceArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case INHERIT_MARK -> mark(c, a, t);
            case INHERIT_BLOW -> blow(c, a, t);
            case INHERIT_LEAP -> leap(c, a, t);
            case INHERIT_CLASH -> clash(c, a, t);
            case INHERIT_BROKEN -> broken(c, a, t);
            case INHERIT_CHAINS -> chains(c, a, t);
            case INHERIT_FURROW -> furrow(c, a, t);
            case INHERIT_HELD -> held(c, a, t);
            case INHERIT_HAUL -> haul(c, a, t);
            case INHERIT_TEAR -> tear(c, a, t);
            case INHERIT_UNDO -> undo(c, a, t);
            case INHERIT_DIVE -> dive(c, a, t);
            case INHERIT_BREATH -> breath(c, a, t);
            case INHERIT_BURN -> burn(c, a, t);
            case INHERIT_STONE -> stone(c, a, t);
            case INHERIT_RETURN -> returned(c, a, t);
            case INHERIT_LANDED -> landed(c, a, t);
            case INHERIT_CRUMBLE -> crumble(c, a, t);
            case INHERIT_WINGS -> wings(c, a, t);
            case INHERIT_DRAGON -> dragon(c, a, t);
            case INHERIT_RIBS -> { }
            case INHERIT_GHOST -> ghost(c, a, t);
            case INHERIT_ENDINGS -> endings(c, a, t);
            case INHERIT_CATCH -> caught(c, a, t);
            case INHERIT_SEND -> sent(c, a, t);
            case INHERIT_ROCK -> rock(c, a, t);
            case INHERIT_ROCK_THROWN -> thrown(c, a, t);
            case INHERIT_SIPHON -> siphon(c, a, t);
            case INHERIT_CHARGED -> charged(c, a, t);
            case INHERIT_COPY -> copy(c, a, t);
            case INHERIT_FINGER -> finger(c, a, t);
            case INHERIT_HUNGER -> hunger(c, a, t);
            default -> { }
        }
    }

    // =====================================================================================================
    // What he does about a crowd (endgame/InheritanceCrowd)
    // =====================================================================================================

    /**
     * One line of his finger's: a hair of light from its tip, out through whoever it is for and past them, drawn tighter until it
     * lands. Then everything on it is parted: a blade of light its whole length, the air dragged apart along it, and the cut it
     * leaves in the ground closing as it cools.
     */
    private static void finger(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 h = body == null ? null : Dragonskin.drawn(body.getId(), Point.RIGHT_CLAW), tip = h == null ? a.origin() : h, end = a.target(), way = flatWay(end.subtract(a.origin()));
        float up = Math.max(1, a.seed()), own = t - up, seed = seedOf(end);
        int n = 18;
        if (own < 0) {
            float k = clamp(t / up, 0, 1), out = Beats.ease(Beats.Ease.DRIVE, clamp(t / 7, 0, 1)), tight = smooth(up - 7, up, t);
            Vec3[] line = line(tip, tip.lerp(end, out), n);
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                // It shivers, and stops shivering as he means it.
                line[i] = line[i].add(0, .05 * (1 - tight) * sin(u * 26 + c.time() * 1.7F) * sin(u * PI), 0);
                w[i] = .02F + .03F * tight; al[i] = (.35F + .6F * k) * (1 - .3F * u);
            }
            c.ribbon(line, w, HOT, al);
            Radiance.glow(c, tip, .1F + .16F * k, VIOLET, .5F + .5F * k, .9F, .3F, seed);
            return;
        }
        if (own > 16) return;
        float open = 1 - smooth(0, 9, own), run = clamp(own / 1.5F, 0, 1);
        Vec3 from = a.origin();
        Vec3[] line = line(from, from.lerp(end, run), n);
        float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) { float u = i / (float) n; w[i] = .05F + .2F * open * (.6F + .4F * u); al[i] = open; }
        Radiance.plasma(c, line, w, al, VIOLET, .05F, .95F, seed);
        Refraction.streak(c, line[0], line[n], .5F, .9F, .9F * open, .5F, .3F, open);
        // The blade itself, on edge: brightest where it cuts, nothing at its edges and its ends, gone in a few ticks.
        if (c.glow() && own < 6) {
            float shine = 1 - own / 6;
            for (int i = 0; i < n; i++) {
                float ea = .55F * shine * bladed(i / (float) n), eb = .55F * shine * bladed((i + 1) / (float) n);
                for (double far : new double[]{-1.3, .85 * shine}) {
                    Vec3 p = line[i], q = line[i + 1], pf = p.add(0, far * bladed(i / (float) n), 0), qf = q.add(0, far * bladed((i + 1) / (float) n), 0);
                    c.tri(p, q, qf, VIOLET, ea, eb, 0);
                    c.tri(p, qf, pf, VIOLET, ea, 0, 0);
                }
            }
        }
        Vec3 g0 = from.subtract(0, 1.33, 0), g1 = end.subtract(0, 1.33, 0);
        Radiance.rift(c, g0, g1, .3F, run < 1 ? run : 1 + own / 20, VIOLET, 1 - smooth(9, 16, own), seed);
        if (own < 14) for (int i = 0; i < 5; i++) sparks(c, g0.lerp(g1, (i + .7) / 5.4).add(0, .15, 0), way.add(0, 1.3, 0), own - i * .3F, 9, 6, .34F, VIOLET, (int) (seed * 99) + i);
    }

    /** How much of the blade there is {@code u} of the way along it: it swells out of his hand and comes to a point. */
    private static float bladed(float u) { return smooth(0, .16F, u) * (1 - smooth(.5F, 1, u)); }

    /**
     * The thread he draws somebody's power out on: it feels its way out of his hand to their forehead, and then what they can do
     * comes down it to him in its own colour, faster and brighter until he has all of it.
     */
    private static void hunger(Canvas c, Active a, float t) {
        Entity body = a.bound(c), who = c.level.getEntity(a.seed() >> 6);
        if (body == null || who == null || !who.isAlive()) return;
        Vec3 h = Dragonskin.drawn(body.getId(), Point.RIGHT_CLAW), hand = h == null ? body.getPosition(c.partial()).add(0, 1.4, 0) : h;
        // (Seen from behind their own eyes it would be all they saw.)
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean mine = who == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 brow = who.getEyePosition(c.partial()).add(flatWay(hand.subtract(who.position())).scale(.34)).add(0, mine ? -.5 : .08, 0);
        float up = InheritanceGeometry.HUNGER, takes = InheritanceGeometry.HUNGER_TAKES, own = t - up, over = up + takes;
        float[] tint = rgb(com.jayptucker.heroesevolved.mimicry.MimicColors.color((a.seed() & 63) - 1));
        float reach = Beats.ease(Beats.Ease.SMOOTH, clamp(t / (up - 4), 0, 1)), drawn = clamp(own / takes, 0, 1), fade = 1 - smooth(over, over + 8, t);
        int n = 26;
        double far = hand.distanceTo(brow);
        Vec3 way = norm(brow.subtract(hand)), side = norm(way.cross(UP)), lift = side.cross(way);
        for (int strand = 0; strand < 2; strand++) {
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n * reach, belly = sin(u * PI), turn = u * (float) far * .8F + c.time() * (.12F + .3F * drawn) + strand * PI;
                line[i] = hand.lerp(brow, u).add(side.scale(cos(turn) * belly * (.1 + .16 * drawn))).add(lift.scale(sin(turn) * belly * (.1 + .16 * drawn)));
                // What is coming down it: pulses from them to him.
                float pulse = own < 0 ? 0 : (float) Math.pow(.5 + .5 * sin(u * 16 + c.time() * (.5F + .8F * drawn) + strand * 2), 4);
                // (Out of their own forehead it only begins where they can see it as a thread.)
                float gone = i / (float) n * reach, near = mine ? 1 - smooth(.66F, .94F, gone) : 1;
                w[i] = (.035F + .05F * drawn + .14F * pulse) * near * (mine ? 1 - .8F * gone : 1); al[i] = near * fade * (own < 0 ? .5F : .55F + .45F * pulse) * (i == n && reach < 1 ? .2F : 1);
            }
            Radiance.plasma(c, line, w, al, strand == 0 ? tint : own < 0 ? VIOLET : tint, .12F, .35F + .3F * drawn, a.seed() * .01F + strand);
        }
        if (own >= 0) {
            float beat = .5F + .5F * sin(own * (.35F + .5F * drawn));
            if (!mine) Radiance.glow(c, brow, .22F + .1F * beat, tint, fade * (1 - .6F * drawn), .8F, .4F, .3F);
            Radiance.glow(c, hand, .16F + .55F * drawn, tint, fade * (.5F + .5F * beat), .85F, .6F, .7F);
            Radiance.lamp(c, hand, 3 + 6 * drawn, tint, fade * (.3F + .6F * drawn), false, 0, .4F);
            // Motes of it lifting off them, all the way down.
            Vec3 chest = who.getPosition(c.partial()).add(0, 1, 0);
            if (!mine) for (int i = 0; i < (minimal() ? 4 : 10); i++) {
                float life = positiveModulo(own * .045F + hash(a.seed(), i), 1), ang = hash(a.seed(), i + 40) * TWO_PI;
                Vec3 p = chest.add(cos(ang) * .5 * (1 - life), -.8 + 1.6 * life, sin(ang) * .5 * (1 - life));
                Radiance.glow(c, p, .07F, tint, fade * sin(life * PI), .9F, .2F, i * .1F);
            }
        }
        if (t >= over) { float k = (t - over) / 9; c.ring(hand, way, .2F + 1.1F * easeOut(k), .1F * (1 - k), 0, TWO_PI, HOT, 1 - k); }
    }

    // =====================================================================================================
    // More of him (endgame/InheritanceCopies)
    // =====================================================================================================

    /** A person's outline, from the left foot round to the right: across (blocks) and up. */
    private static final float[][] FIGURE = {{-.04F, 0}, {-.24F, 0}, {-.24F, .74F}, {-.46F, .74F}, {-.5F, 1.44F}, {-.24F, 1.46F}, {-.24F, 1.94F}, {.24F, 1.94F}, {.24F, 1.46F}, {.5F, 1.44F}, {.46F, .74F}, {.24F, .74F},
            {.24F, 0}, {.04F, 0}, {.04F, .7F}, {-.04F, .7F}, {-.04F, 0}};

    /** That outline standing at {@code feet} across {@code side}, drawn as far round as {@code drawn} (0 to 1) and folded to {@code wide} of its width. */
    private static void figure(Canvas c, Vec3 feet, Vec3 side, float drawn, float wide, float alpha, float[] tint) {
        if (!c.glow() || alpha <= .01F || drawn <= 0) return;
        float all = (FIGURE.length - 1) * Math.min(1, drawn);
        for (int i = 0; i < all; i++) {
            float k = Math.min(1, all - i);
            Vec3 p = feet.add(side.scale(FIGURE[i][0] * wide)).add(0, FIGURE[i][1], 0), q = feet.add(side.scale(FIGURE[i + 1][0] * wide)).add(0, FIGURE[i + 1][1], 0);
            q = p.lerp(q, k);
            c.line(p, q, .085F, tint, alpha * .35F, alpha * .35F);
            c.line(p, q, .028F, HOT, alpha, alpha);
        }
    }

    /**
     * 0: the Space-Time clock on the ground in one of the places he flickers between, and what he leaves on the air there each
     * time he goes. 1: a butterfly of light comes down where a heel is about to. 2: one of him breaks, and what that costs runs
     * to him. 3: it folds back along the way to him.
     */
    private static void copy(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), way = flatWay(to.subtract(from)), side = new Vec3(-way.z, 0, way.x);
        // An outline seen edge on is nothing at all: it turns enough to the eye to be read.
        Vec3 eye = flatWay(c.camera().subtract(from)), across = new Vec3(-eye.z, 0, eye.x);
        side = norm(side.add(across.scale(side.dot(across) >= 0 ? 1.2 : -1.2)));
        switch (a.seed() & 15) {
            case 0 -> flickers(c, from, side, a.seed() >> 4 & 15, Math.max(1, a.seed() >> 8 & 15), a.seed() >> 12 != 0, t);
            case 1 -> butterfly(c, from, way.scale(-1), t);
            case 2 -> {
                int seed = (int) (seedOf(from) * 997);
                Vec3 feet = from.subtract(0, 1.2, 0);
                float life = 22, shut = 1 - smooth(0, 5, t);
                figure(c, feet, side, 1, 1 + .5F * easeOut(t / 5), shut, HOT);
                sparks(c, from, UP, t, 14, 18, .16F, TimeArt.GOLD, seed);
                // The second it was made of: its clock bursts off the front of it, stopped.
                float burst = smooth(0, 9, t);
                TimeArt.face(c, from, norm(c.camera().subtract(from)), .35F + .9F * easeOut(burst), 10 / 12F, 10 / 60F, TimeArt.GOLD, .95F * (1 - burst));
                // And its glass: flat pieces, turning as they fall.
                if (c.soft() && t < life) for (int i = 0; i < (minimal() ? 10 : 22); i++) {
                    float g = TWO_PI * hash(seed, i * 6), up = hash(seed, i * 6 + 1), fast = .05F + .13F * hash(seed, i * 6 + 2), size = .1F + .13F * hash(seed, i * 6 + 3), fade = 1 - smooth(life * .5F, life, t);
                    Vec3 v = new Vec3(cos(g) * fast, .05 + .1 * hash(seed, i * 6 + 4), sin(g) * fast), p = feet.add(cos(g) * .25, .2 + up * 1.7, sin(g) * .25).add(v.scale(t * (1 - t * .016))).add(0, -.006 * t * t, 0);
                    float turn = g + t * (.25F + .3F * hash(seed, i * 6 + 5));
                    Vec3 u = new Vec3(cos(turn), sin(turn * .8F), sin(turn)).scale(size), w = new Vec3(-sin(turn), cos(turn * 1.3F), cos(turn)).scale(size * .7);
                    float[] tint = i % 3 == 0 ? TimeArt.GOLD : mix(HIDE, TimeArt.VIOLET, hash(seed, i + 300));
                    c.tri(p.subtract(u).subtract(w), p.add(u).subtract(w), p.add(u).add(w), tint, fade, fade, fade);
                    c.tri(p.subtract(u).subtract(w), p.add(u).add(w), p.subtract(u).add(w), tint, fade, fade, fade);
                }
                // What it costs him, running home.
                double far = from.distanceTo(to);
                if (far > 1.6 && t > 2 && t < 20 && c.glow()) {
                    float head = smooth(2, 13, t), tail = smooth(7, 18, t);
                    int n = 10;
                    Vec3[] line = new Vec3[n + 1];
                    float[] w = new float[n + 1], al = new float[n + 1];
                    for (int i = 0; i <= n; i++) {
                        float u = lerp(i / (float) n, tail, head);
                        line[i] = from.lerp(to, u).add(0, sin(u * PI) * Math.min(1.6, far * .14), 0);
                        w[i] = .03F + .09F * i / n; al[i] = .9F * i / n;
                    }
                    c.ribbon(line, w, FLAME, al);
                    if (t > 12) { float hit = (t - 12) / 8; c.ring(to, flatWay(from.subtract(to)), .2F + .7F * easeOut(hit), .08F * (1 - hit), 0, TWO_PI, HOT, 1 - hit); }
                }
            }
            default -> {
                float folds = InheritanceGeometry.FOLDS;
                int n = minimal() ? 3 : 6;
                for (int i = 0; i < n; i++) {
                    float u = i / (float) n, shut = smooth(u * folds, u * folds + 6, t);
                    figure(c, from.lerp(to, u), side, 1, 1 - shut, (1 - shut) * smooth(0, 2, t) * .7F, VIOLET);
                }
                if (c.glow() && t > folds - 2 && t < folds + 8) { float k = (t - folds + 2) / 10; c.ring(to.add(0, 1.2, 0), way, .9F * (1 - k) + .1F, .08F, 0, TWO_PI, VIOLET, 1 - k); }
            }
        }
    }

    /** Place {@code place} of {@code places}: its clock is drawn round before he first comes to it, and flares each time he does. */
    private static void flickers(Canvas c, Vec3 at, Vec3 side, int place, int places, boolean quick, float t) {
        float split = InheritanceGeometry.SPLIT, all = InheritanceGeometry.EVERYWHERE, stays = quick ? InheritanceGeometry.COPIES_WAIT : InheritanceGeometry.MOCKS;
        float alpha = 1 - smooth(split + stays - 12, split + stays, t);
        if (alpha <= .003F) return;
        // When he last came here, and when he last left.
        float came = -1, left = -1;
        if (t >= all) came = all;
        else for (int step = place; InheritanceGeometry.comes(step) <= t; step += places) {
            came = InheritanceGeometry.comes(step);
            float next = InheritanceGeometry.comes(step + 1);
            left = next <= t ? next : -1;
        }
        float lit = came < 0 ? 0 : left >= 0 ? 1 - smooth(0, 6, t - left) : t < split ? 1 : lerp(smooth(split, split + 14, t), 1, .45F);
        // Its hands run back, faster and faster, and all of them stand at twelve as he stays; then they go on.
        float run = (float) Math.pow(clamp(t / split, 0, 1), 1.7), on = Math.max(0, t - split) / 40;
        Vec3 dial = at.add(0, .07, 0);
        TimeArt.mark(c, dial, 1.12F, clamp((t - place * 1.5F) / 8, 0, 1), -run + on / 12, -3 * run + on, lit, alpha);
        if (!c.glow()) return;
        if (came >= 0 && t - came < 7) {
            float k = (t - came) / 7;
            c.ring(dial, 1.1F + .75F * easeOut(k), .09F * (1 - k), TimeArt.GOLD, .9F * (1 - k));
            // The seam he comes in by.
            if (k < .5F) c.line(at.add(0, .05, 0), at.add(0, 2.2, 0), .22F * (1 - 2 * k), TimeArt.GOLD, .7F * (1 - 2 * k), .7F * (1 - 2 * k));
        }
        // What he leaves on the air.
        if (left >= 0 && t - left < 7) figure(c, at, side, 1, 1 - .35F * (t - left) / 7, .9F * (1 - (t - left) / 7), TimeArt.VIOLET);
        if (t > split && t < split + 12) {
            float k = (t - split) / 12;
            c.ring(dial, 1.34F + 1.1F * easeOut(k), .12F * (1 - k), TimeArt.VIOLET, 1 - k);
        }
    }

    /** It flutters down in front of the foot he has up, sits there opening and shutting its wings, and the heel comes down on it. */
    private static void butterfly(Canvas c, Vec3 at, Vec3 ahead, float t) {
        float heel = InheritanceGeometry.HEEL, lands = heel - 14;
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        if (t < heel + .5F) {
            float down = smooth(2, lands, t), up = 1 - down, in = smooth(0, 5, t);
            Vec3 p = at.add(ahead.scale(.9 * up + .18 * Math.sin(t * .31) * up)).add(side.scale(.55 * Math.sin(t * .23) * up)).add(0, .1 + 1.75 * up + .12 * Math.sin(t * .9) * up, 0);
            float flap = t < lands ? .1F + 1.05F * Math.abs(sin(t * .95F)) : .75F + .45F * sin((t - lands) * .5F);
            Vec3 nose = norm(ahead.scale(-1).add(side.scale(.5 * Math.sin(t * .19) * up)));
            flutter(c, p, nose, flap, in);
            if (c.glow()) c.glow(p, .32F, TimeArt.GOLD, .35F * in);
            return;
        }
        float k = (t - heel) / 16;
        if (k >= 1) return;
        Vec3 g = at.add(0, .06, 0);
        if (c.glow()) {
            c.ring(g, .2F + 1.5F * easeOut(k), .12F * (1 - k), TimeArt.GOLD, 1 - k);
            c.ring(g, .1F + .8F * easeOut(k), .07F * (1 - k), TimeArt.VIOLET, 1 - k);
            c.glow(g, .7F * (1 - k), TimeArt.GOLD, .8F * (1 - k) * (1 - k));
        }
        sparks(c, g, UP, t - heel, 16, minimal() ? 8 : 20, .17F, TimeArt.GOLD, (int) (seedOf(at) * 991));
    }

    /** A butterfly's fore and hind wing, round from the shoulder: along its body, and out from it. */
    private static final float[][] FORE = {{.05F, 0}, {.3F, .14F}, {.44F, .36F}, {.36F, .52F}, {.12F, .5F}, {0, .3F}, {0, .04F}},
            HIND = {{-.02F, .02F}, {-.02F, .32F}, {-.14F, .42F}, {-.32F, .36F}, {-.4F, .2F}, {-.3F, .08F}, {-.08F, 0}};

    /** A butterfly at {@code p} heading along {@code nose}, its wings {@code flap} radians up off flat. */
    private static void flutter(Canvas c, Vec3 p, Vec3 nose, float flap, float alpha) {
        if (!c.glow() && !c.soft() || alpha <= .01F) return;
        Vec3 side = new Vec3(-nose.z, 0, nose.x);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 out = side.scale(s * cos(flap)).add(0, sin(flap), 0);
            wing(c, p, nose, out, FORE, TimeArt.GOLD, alpha);
            wing(c, p, nose, out, HIND, TimeArt.VIOLET, alpha);
        }
        if (c.soft()) c.line(p.add(nose.scale(.2)), p.subtract(nose.scale(.2)), .07F, HIDE, alpha, alpha);
        else for (int s = -1; s <= 1; s += 2) c.line(p.add(nose.scale(.18)), p.add(nose.scale(.36)).add(side.scale(s * .09)).add(0, .1, 0), .018F, HOT, .9F * alpha, .5F * alpha);
    }
    private static void wing(Canvas c, Vec3 p, Vec3 nose, Vec3 out, float[][] shape, float[] tint, float alpha) {
        Vec3[] at = new Vec3[shape.length];
        for (int i = 0; i < at.length; i++) at[i] = p.add(nose.scale(shape[i][0])).add(out.scale(shape[i][1]));
        for (int i = 1; i + 1 < at.length; i++) {
            // Its colour laid down plain, dark by the body, then a little light over it.
            if (c.soft()) { c.tri(at[0], at[i], at[i + 1], HIDE, .5F * alpha, .5F * alpha, .5F * alpha); c.tri(at[0], at[i], at[i + 1], tint, .35F * alpha, .95F * alpha, .95F * alpha); }
            else c.tri(at[0], at[i], at[i + 1], tint, .1F * alpha, .4F * alpha, .4F * alpha);
        }
        if (c.glow()) for (int i = 0; i + 1 < at.length; i++) c.line(at[i], at[i + 1], .026F, tint, .9F * alpha, .9F * alpha);
    }

    // =====================================================================================================
    // Small things every blow uses
    // =====================================================================================================

    private static float seedOf(Vec3 at) { return (float) positiveModulo(at.x * .371 + at.z * .713, 1); }
    private static float[] tint(int seed) { return Inheritance.echoed(seed) ? PAST : (seed >> 20 & 1) != 0 ? CURRENT : (seed >> 19 & 1) != 0 ? FLAME : VIOLET; }

    /** The split ground of a mark or its blow: {@code full} 0 to 1 opening, 1 to 2 cooling. */
    private static void rift(Canvas c, Active a, float full, float alpha) {
        float[] tint = tint(a.seed());
        float r = (float) a.target().subtract(a.origin()).horizontalDistance(), s = seedOf(a.origin());
        switch (Inheritance.shape(a.seed())) {
            case LANE, DASH -> Radiance.rift(c, a.origin(), a.target(), a.scale(), full, tint, alpha, s);
            case SLAM -> Radiance.rift(c, a.origin(), a.scale(), 0, full, tint, alpha, s);
            case ROUND -> Radiance.rift(c, a.origin(), a.scale(), Inheritance.inner(a.seed()), full, tint, alpha, s);
            case WEDGE, SCYTHE -> Radiance.rift(c, a.origin(), a.facing(), a.scale(), r, Inheritance.inner(a.seed()), full, tint, alpha, s);
        }
    }

    /** Sparks thrown off a struck place: short hot streaks that fall, along {@code way} and out from it. */
    static void sparks(Canvas c, Vec3 at, Vec3 way, float t, float life, int n, float fast, float[] tint, int seed) {
        if (!c.glow() || t >= life) return;
        if (minimal()) n /= 2;
        for (int i = 0; i < n; i++) {
            float own = life * (.45F + .55F * hash(seed, i * 5 + 4));
            if (t >= own) continue;
            Vec3 v = scatter(way, seed, i, .9F).scale(fast * (.4 + .8 * hash(seed, i * 5 + 3)));
            Vec3 now = fly(at, v, t, .05F), then = fly(at, v, Math.max(0, t - 1.6F), .05F);
            float k = 1 - t / own;
            c.ribbon(new Vec3[] {then, now}, new float[] {.01F, .045F * k + .012F}, mix(tint, HOT, k), new float[] {0, k});
        }
    }
    /** {@code way} knocked off its course by up to {@code by}. */
    static Vec3 scatter(Vec3 way, int seed, int i, float by) {
        Vec3 o = new Vec3(hash(seed, i * 5) * 2 - 1, hash(seed, i * 5 + 1) * 2 - .6, hash(seed, i * 5 + 2) * 2 - 1);
        return norm(norm(way).scale(1 - by * .5).add(o.scale(by)));
    }
    private static Vec3 fly(Vec3 at, Vec3 v, float t, float falls) { return at.add(v.scale(t * (1 - t * .012))).add(0, -falls * t * t * .5, 0); }

    /** Rock of the island thrown up round {@code at}: real blocks, tumbling, that come down, lie, and sink away. */
    static void rocks(Canvas c, Vec3 at, Vec3 way, float t, float life, int n, float round, float up, float size, int seed, BlockState of) {
        if (!c.solid() || t >= life) return;
        if (minimal()) n = n * 2 / 3;
        for (int i = 0; i < n; i++) {
            float a = TWO_PI * (i + hash(seed, i * 7)) / n, out = round * (.35F + .65F * hash(seed, i * 7 + 1));
            Vec3 from = at.add(cos(a) * out * .7, 0, sin(a) * out * .7), v = new Vec3(cos(a) * .1 * (1 + hash(seed, i * 7 + 2)), up * (.5 + .6 * hash(seed, i * 7 + 3)), sin(a) * .1 * (1 + hash(seed, i * 7 + 4))).add(way.scale(.12 * hash(seed, i * 7 + 5)));
            float g = .055F, lands = (float) (2 * v.y / g), s = size * (.45F + .75F * hash(seed, i * 7 + 6)), k = Math.min(t, lands);
            Vec3 p = from.add(v.x * k, v.y * k - g * k * k * .5, v.z * k);
            float spin = k * (.18F + .2F * hash(seed, i)), sink = smooth(life * .6F, life, t);
            c.block(of, p.add(0, s * .5 - sink * s * 1.6, 0), s * (1 - .3F * sink), s * .8F * (1 - .3F * sink), s * (1 - .3F * sink), a + spin, spin * 1.7F, spin * .6F);
        }
    }

    /**
     * Dust off the ground, rolling out from {@code at} and thinning. Each roll of it is several soft pieces, darker underneath
     * and thick here and thin there: whole round clouds of it looked like lumps of glass once anything stood near them.
     */
    static void dust(Canvas c, Vec3 at, float from, float to, float t, float life, int n, float size, float alpha, float[] tint, int seed) {
        if (!c.soft() || t >= life) return;
        if (minimal()) n /= 2;
        float k = easeOut(t / life), fade = alpha * smooth(0, 1.5F, t) * (1 - smooth(life * .35F, life, t));
        float[] low = {tint[0] * .62F, tint[1] * .6F, tint[2] * .62F};
        for (int i = 0; i < n; i++) {
            float a = TWO_PI * (i + .8F * hash(seed, i * 3)) / n, r = lerp(k, from, to) * (.8F + .4F * hash(seed, i * 3 + 1)), s = size * (.5F + .8F * k) * (.7F + .6F * hash(seed, i * 3 + 2));
            Vec3 roll = at.add(cos(a) * r, s * .4 + k * .3, sin(a) * r);
            // (Nobody has it across their eyes.)
            float seen = fade * smooth(s * .5F, s * 2.2F, (float) roll.distanceTo(c.camera()));
            if (seen <= .005F) continue;
            for (int j = 0; j < 7; j++) {
                int h = i * 11 + j;
                float g = TWO_PI * hash(seed + 5, h) + t * .03F, q = s * .85F * (float) Math.sqrt(hash(seed + 6, h)), up = hash(seed + 7, h) - .35F;
                c.glow(roll.add(cos(g) * q, up * s * .8, sin(g) * q), s * (.38F + .42F * hash(seed + 8, h)), mix(low, tint, Math.clamp(up * 1.3F + .45F, 0F, 1F)), seen * (.35F + .55F * hash(seed + 9, h)));
            }
        }
    }

    /**
     * What {@code points} of a body left in the air over the {@code before} ticks up to {@code land}: lines run from where the
     * inner point was drawn out to the edge the mark showed, so the slash is as long as its reach.
     */
    private static void slash(Canvas c, Active a, float t, Point inner, Point outer, int lines, float before, float after, float life, double reach, float[] tint, float width) {
        if (c.solid() || t > life) return;
        Entity body = a.bound(c);
        if (body == null) return;
        float land = body.tickCount + c.partial() - t;
        List<Dragonskin.Frame> trail = Dragonskin.trail(body.getId(), t + before);
        // Only the part of the swing that strikes: not the hand coming up to it.
        List<Dragonskin.Frame> cut = new java.util.ArrayList<>();
        for (int i = 0; i < trail.size(); i++) {
            Dragonskin.Frame f = trail.get(i);
            if (f.time() > land + after) break;
            if (cut.isEmpty() && i + 1 < trail.size()) {
                Dragonskin.Frame g = trail.get(i + 1);
                if (g.at()[outer.ordinal()].subtract(g.root()).distanceTo(f.at()[outer.ordinal()].subtract(f.root())) < .42 * Math.max(.05, g.time() - f.time())) continue;
            }
            cut.add(f);
        }
        // Where he is drawn runs a few ticks behind where he is, so a lunge is still carrying him when the blow lands: the slash goes with him until he stops.
        Vec3 stood = null;
        for (Dragonskin.Frame f : trail) if (stood == null || f.time() <= land + 4) stood = f.root();
        trail = rounded(cut, stood, inner, outer);
        int n = trail.size();
        if (n < 3) return;
        Vec3 mid = a.origin().add(0, 1.1, 0);
        double top = a.origin().y + 2.35;
        float out = 1 - smooth(life * .3F, life, t);
        // The torn air between the talons: one broad crescent, thickest where they met what they struck.
        Vec3[] sheet = new Vec3[n];
        float[] broad = new float[n], thinly = new float[n];
        for (int i = 0; i < n; i++) {
            Vec3 in = trail.get(i).at()[inner.ordinal()], tip = trail.get(i).at()[outer.ordinal()];
            double far = tip.subtract(mid).horizontalDistance();
            Vec3 edge = far < .4 ? tip : tip.add(tip.subtract(mid).multiply(1, .1, 1).normalize().scale(Math.max(0, reach - far) * .8));
            float along = i / (float) (n - 1), belly = sin(Math.min(1, along * 1.12F) * PI * .82F);
            sheet[i] = low(in.lerp(tip, .8).lerp(edge, .45), top);
            broad[i] = Math.max(.05F, (float) (.3 + .34 * edge.distanceTo(in)) * belly * (.55F + .45F * out));
            thinly[i] = .62F * belly * out;
        }
        Radiance.plasma(c, sheet, broad, thinly, tint, .55F, .25F, seedOf(a.origin()) + .4F);
        for (int l = 0; l < lines; l++) {
            float k = lines == 1 ? 1 : l / (float) (lines - 1);
            Vec3[] p = new Vec3[n];
            float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                Dragonskin.Frame f = trail.get(i);
                Vec3 in = f.at()[inner.ordinal()], tip = f.at()[outer.ordinal()];
                double far = tip.subtract(mid).horizontalDistance();
                Vec3 edge = far < .4 ? tip : tip.add(tip.subtract(mid).multiply(1, .15, 1).normalize().scale(Math.max(0, reach - far) * .92));
                p[i] = low(in.lerp(tip, .55 + .45 * k).lerp(edge, k * k * .9 + .08), top);
                float along = i / (float) (n - 1);
                // It thins to nothing at its start and is sharpest where the talon is.
                w[i] = width * 1.5F * (.12F + .88F * along) * (1 - smooth(.80F, 1, along) * .94F) * (1 - .35F * Math.abs(k - .5F)) * (.4F + .6F * out);
                al[i] = along * out * (1 - .7F * smooth(.88F, 1, along));
            }
            Radiance.plasma(c, p, w, al, tint, .06F, .75F - .5F * smooth(0, life * .6F, t), l * .31F + seedOf(a.origin()));
            if (c.glow()) c.ribbon(p, thin(w, .16F), HOT, al);
        }
        if (n > 4) for (int i = 2; i < n; i += Math.max(1, n / 6)) {
            Vec3 p0 = trail.get(i - 2).at()[outer.ordinal()], p1 = trail.get(i).at()[outer.ordinal()];
            Refraction.streak(c, p0, p1, width * 1.4F, width * 1.4F, .5F * out, .25F, .2F, out);
        }
    }
    /**
     * The swing as he made it, on a curve: a frame only every few degrees would leave it corners, and one made in the
     * middle of a lunge would hang in the air behind him. So it is all brought to {@code stood}, where it left him.
     */
    private static List<Dragonskin.Frame> rounded(List<Dragonskin.Frame> cut, Vec3 stood, Point inner, Point outer) {
        int n = cut.size();
        if (n < 3) return cut;
        int between = Math.max(1, Math.min(6, 40 / n));
        List<Dragonskin.Frame> out = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            Dragonskin.Frame f = cut.get(i);
            for (int j = 0; j < (i == n - 1 ? 1 : between); j++) {
                float u = j / (float) between;
                Vec3[] at = f.at().clone();
                for (Point p : new Point[]{inner, outer}) {
                    Vec3 a = held(cut, i - 1, p), b = held(cut, i, p), c = held(cut, i + 1, p), d = held(cut, i + 2, p);
                    at[p.ordinal()] = stood.add(b.scale(2).add(c.subtract(a).scale(u))
                            .add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(u * u))
                            .add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(u * u * u)).scale(.5));
                }
                out.add(new Dragonskin.Frame(f.time(), at, stood));
            }
        }
        return out;
    }
    private static Vec3 held(List<Dragonskin.Frame> cut, int i, Point p) {
        Dragonskin.Frame f = cut.get(Math.max(0, Math.min(cut.size() - 1, i)));
        return f.at()[p.ordinal()].subtract(f.root());
    }
    private static Vec3 low(Vec3 at, double top) { return at.y <= top ? at : new Vec3(at.x, top + (at.y - top) * .2, at.z); }
    private static float[] thin(float[] w, float by) { float[] o = new float[w.length]; for (int i = 0; i < w.length; i++) o[i] = w[i] * by; return o; }

    /** Three or four gouges in the ground where talons went through it, still hot. */
    static void gouges(Canvas c, Vec3 at, Vec3 way, double length, double apart, int n, float t, float life, float[] tint) {
        Vec3 side = new Vec3(-way.z, 0, way.x);
        for (int i = 0; i < n; i++) {
            Vec3 from = at.add(side.scale((i - (n - 1) / 2.0) * apart)), to = from.add(way.scale(length)).add(side.scale((i - (n - 1) / 2.0) * apart * .35));
            Radiance.rift(c, from.subtract(way.scale(length * .3)), to, .24F, 1 + t / life, tint, 1, i * .21F + seedOf(at));
        }
    }

    // =====================================================================================================
    // Marks and blows
    // =====================================================================================================

    private static void mark(Canvas c, Active a, float t) {
        int windup = Inheritance.value(a.seed());
        if (t > windup + .5F) return;
        rift(c, a, clamp(t / Math.max(1, windup), 0, 1), smooth(0, 2.5F, t));
        // Grit lifts off it in the last ticks: it is about to go.
        float k = smooth(windup - 9, windup, t);
        if (k > 0 && c.soft() && !minimal()) {
            var shade = Shades.smoke(c, DUST, 0);
            double r = Inheritance.shape(a.seed()) == Shape.SLAM || Inheritance.shape(a.seed()) == Shape.ROUND ? a.scale() : 1.2;
            for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + seedOf(a.origin()) * 6;
                Vec3 at = a.origin().add(cos(ang) * r * .7, .2 + k * .5, sin(ang) * r * .7);
                c.cloud(at, .28F * k + .1F, .2F * k + .1F, .28F * k + .1F, i, ang, .22F * k, shade);
            }
        }
    }

    private static void blow(Canvas c, Active a, float t) {
        boolean echo = Inheritance.echoed(a.seed());
        float[] tint = tint(a.seed());
        Vec3 at = a.origin(), way = a.facing();
        int seed = (int) (at.x * 31 + at.z * 17);
        rift(c, a, 1 + t / 24, 1 - smooth(16, 26, t));
        double reach = Math.max(2, a.target().subtract(at).horizontalDistance());
        Swing swing = Swing.values()[clamp(Inheritance.value(a.seed()), 0, Swing.values().length - 1)];
        float strong = echo ? .7F : 1;
        switch (swing) {
            case TALON_RIGHT -> slash(c, a, t, Point.RIGHT_WRIST, Point.RIGHT_CLAW, 4, 5, 2.5F, 9, reach, tint, .3F * strong);
            case TALON_LEFT -> slash(c, a, t, Point.LEFT_WRIST, Point.LEFT_CLAW, 4, 5, 2.5F, 9, reach, tint, .3F * strong);
            case TALON_BOTH -> {
                slash(c, a, t, Point.RIGHT_WRIST, Point.RIGHT_CLAW, 4, 5, 1.5F, 9, 3.4, tint, .3F * strong);
                slash(c, a, t, Point.LEFT_WRIST, Point.LEFT_CLAW, 4, 5, 1.5F, 9, 3.4, tint, .3F * strong);
                // It goes into the ground and runs out along it: the slabs either side stand up in turn.
                slabs(c, at.add(way.scale(1.2)), way, reach - 1.2, a.scale() * .8F, 2.4F, t, 26, .42F, seed);
                gouges(c, at.add(way.scale(1.6)), way, reach - 2, .5, 4, t, 26, tint);
                dust(c, at.add(way.scale(2.6)), .4F, 2.8F, t, 18, 9, .85F, .5F, DUST, seed);
                rocks(c, at.add(way.scale(2.4)), way, t, 26, 10, 1.6F, .42F, .26F, seed, STONE);
                sparks(c, at.add(way.scale(2.4)).add(0, .3, 0), way.add(0, 1, 0), t, 12, 18, .5F, tint, seed);
            }
            case IMPALE -> {
                Vec3 end = a.target();
                float k = smooth(0, 9, t);
                Vec3[] line = line(at.add(0, 1.15, 0), end.add(0, 1.15, 0), 14);
                float[] w = new float[15], al = new float[15];
                for (int i = 0; i < 15; i++) { float u = i / 14F; w[i] = .12F + .42F * u * (1 - k); al[i] = smooth(k * 1.1F - .15F, k * 1.1F + .2F, u) * (1 - k); }
                Radiance.plasma(c, line, w, al, tint, .12F, .8F - .6F * k, seedOf(at));
                Refraction.streak(c, line[0], line[14], .3F, 1.2F, .8F * (1 - k), .3F, .2F, 1 - k);
                slash(c, a, t, Point.RIGHT_WRIST, Point.RIGHT_CLAW, 4, 4, 1, 7, 0, tint, .22F * strong);
                for (int i = 0; i < 4; i++) dust(c, at.lerp(end, .15 + i * .25), .1F, 1.1F, t - i * .6F, 15, 4, .55F, .38F, DUST, seed + i);
            }
            case POUNCE -> impact(c, at, a.scale(), t, 26, tint, seed, strong);
            case TAIL -> {
                slash(c, a, t, Point.TAIL_IN, Point.TAIL, 3, 6, 4, 11, reach, tint, .42F * strong);
                // What it swept up off the ground, thrown on round.
                float open = clamp((t + 3) / 7, 0, 1);
                if (c.soft() && t < 18) {
                    var shade = Shades.smoke(c, DUST, 0);
                    float base = (float) Math.atan2(way.z, way.x), fade = .42F * (1 - smooth(5, 18, t));
                    int n = minimal() ? 9 : 20;
                    for (int i = 0; i < n; i++) {
                        float u = i / (float) n;
                        if (u > open) continue;
                        float ang = base + PI - u * TWO_PI, s = .4F + .05F * t + .3F * hash(seed, i);
                        double r = reach * (.78 + .14 * hash(seed, i + 40)) + t * .04;
                        c.cloud(at.add(cos(ang) * r, .3, sin(ang) * r), s, s * .6F, s, i, ang, fade, shade);
                    }
                }
                rocks(c, at, way, t, 22, 9, (float) reach, .24F, .16F, seed, STONE);
            }
            case WINGBLADE -> {
                slash(c, a, t, Point.RIGHT_WING_IN, Point.RIGHT_WING, 4, 5, 4, 11, reach, tint, .46F * strong);
                slash(c, a, t, Point.LEFT_WING_IN, Point.LEFT_WING, 4, 5, 4, 11, reach, tint, .46F * strong);
                // The air they shut on goes out past him in a front.
                float k = easeOut(t / 10);
                if (t < 10) Refraction.band(c, at.add(0, 1.4, 0).add(way.scale(2 + 7 * k)), way, 1 + 2.4F * k, 1.4F + 3 * k, .8F, .9F * (1 - k), .3F, .2F, 1 - k);
                dust(c, at.add(way.scale(5.5)), 1, 4.4F, t, 16, 12, .8F, .36F, DUST, seed);
                rocks(c, at.add(way.scale(6)), way, t, 22, 7, 3, .28F, .16F, seed, STONE);
            }
            default -> dust(c, at, .5F, 2, t, 14, 6, .6F, .3F, DUST, seed);
        }
    }

    /** Slabs of the ground levered up either side of a line, one after the other away from {@code from}, then sinking back. */
    static void slabs(Canvas c, Vec3 from, Vec3 way, double length, float half, float speed, float t, float life, float size, int seed) {
        if (!c.solid()) return;
        Vec3 side = new Vec3(-way.z, 0, way.x);
        float yaw = (float) Math.atan2(way.z, way.x);
        int n = Math.max(2, (int) (length / (size * 1.7)));
        for (int i = 0; i < n; i++) {
            double d = (i + .5) * length / n;
            float own = t - (float) (d / speed);
            if (own <= 0) continue;
            float up = Beats.ease(Beats.Ease.SNAP, clamp(own / 3.5F, 0, 1)), down = smooth(life * .62F, life, own);
            for (int s = -1; s <= 1; s += 2) {
                float h = hash(seed, i * 2 + s), sz = size * (.75F + .55F * h), lean = (.45F + .5F * h) * up * (1 - down * .6F);
                Vec3 p = from.add(way.scale(d + (h - .5) * .3)).add(side.scale(s * (half + .15 * h))).add(0, sz * (up * .85 - .5) * (1 - down) - sz * .75 * down, 0);
                c.block(STONE, p, sz * .85F, sz * .55F, sz, yaw + (h - .5F) * .5F, -s * lean, (h - .5F) * .5F * up);
            }
        }
    }

    /** Something heavy coming down: a ring of slabs driven up round it, rock, dust, and the light coming out through it. */
    static void impact(Canvas c, Vec3 at, float r, float t, float life, float[] tint, int seed, float strong) {
        if (c.solid()) {
            int n = Math.max(7, (int) (r * 3.2F));
            float up = Beats.ease(Beats.Ease.SNAP, clamp(t / 3, 0, 1)), down = smooth(life * .6F, life, t);
            for (int i = 0; i < n; i++) {
                float h = hash(seed, i), a = TWO_PI * (i + .5F * h) / n, s = r * (.13F + .07F * h);
                Vec3 p = at.add(cos(a) * r * (.72 + .12 * h), s * (up * .9 - .4) * (1 - down) - s * down, sin(a) * r * (.72 + .12 * h));
                c.block(STONE, p, s, s * .5F, s * 1.15F, a, 0, (.5F + .5F * h) * up * (1 - .5F * down));
            }
        }
        dust(c, at, r * .3F, r * 1.35F, t, life * .85F, (int) (8 + r * 2), .5F + r * .16F, .5F * strong, DUST, seed);
        rocks(c, at, Vec3.ZERO, t, life, (int) (6 + r * 2), r * .7F, .3F + r * .05F, .12F + r * .035F, seed + 3, STONE);
        sparks(c, at.add(0, .2, 0), UP, t, 14, (int) (12 + r * 3), .35F + r * .06F, tint, seed);
        if (t < 8) {
            float k = easeOut(t / 8);
            Refraction.band(c, at.add(0, .4, 0), UP, r * k * 1.1F, r * k * 1.35F, .7F, 1 - k, .3F, .15F, 1 - k);
            Radiance.lamp(c, at.add(0, 1, 0), r * 3, tint, (1 - k) * .9F * strong, true, 0, seedOf(at));
            // Light straight up out of the cracks, a breath of it.
            Radiance.column(c, at, at.add(0, 1.5 + r * .9, 0), r * .55F, r * .25F, (1 - k) * .55F, 0, tint, .8F, seedOf(at));
        }
    }

    private static void leap(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        int seed = (int) (at.x * 13 + at.z * 7);
        dust(c, at, .2F, 1.8F * a.scale(), t, 18, 8, .6F * a.scale(), .42F, DUST, seed);
        rocks(c, at, a.facing(), t, 18, 7, .8F, .32F, .17F * a.scale(), seed, STONE);
        if (t < 7) {
            float k = t / 7;
            Refraction.band(c, at.add(0, .5 + k * 2, 0), UP, .6F + k * 1.6F, .9F + k * 2.2F, .4F, .8F * (1 - k), .3F, .1F, 1 - k);
        }
    }

    // =====================================================================================================
    // His guard
    // =====================================================================================================

    private static void clash(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = norm(a.target().subtract(at));
        int seed = (int) (at.x * 97 + at.z * 57);
        float s = a.scale(), k = easeOut(t / 9);
        switch (a.seed()) {
            // Turned on a guard: his talons skid, and his own light sprays back off them.
            case 0 -> {
                sparks(c, at, way.scale(-1).add(0, .4, 0), t, 13, 26, .55F * s, HOT, seed);
                chips(c, at, way.scale(-1), t, 18, 7, .3F, .07F, HIDE, seed);
                if (t < 6) { Radiance.glow(c, at, .9F * s * (1 - k * .6F), VIOLET, 1 - k, .8F, .5F, seedOf(at)); Refraction.halo(c, at, 1.5F * k * s, .35F, .9F * (1 - k), .4F, .2F, 1 - k); }
            }
            // Slipped: only the air where they were is cut.
            case 1 -> { if (t < 12) { float q = t / 12; Refraction.halo(c, at, .5F + 1.3F * k, .3F, .7F * (1 - q), .6F, .3F, 1 - q); Radiance.hoop(c, at, way, .5F + 1.2F * k, .12F, -1.2F, 1.2F, PAST, .8F * (1 - q), .1F, .6F, seedOf(at)); } }
            // A rib of the cage throws someone back in.
            case 4 -> { sparks(c, at, way, t, 12, 16, .4F, FLAME, seed); if (t < 8) Radiance.rays(c, at, way, .1F, 2.4F, .7F, FLAME, 1 - t / 8, 5, .6F, seedOf(at)); }
            // An ending stopped by a power: it parts round whoever stopped it.
            case 5 -> {
                sparks(c, at.add(way.scale(.8)), way, t, 16, 30, .7F, HOT, seed);
                if (t < 14) { float q = t / 14; Radiance.halo(c, at.add(way.scale(.9)), way, .5F + 1.8F * k, .7F, VIOLET, 1 - q, .2F, .5F, seedOf(at)); Refraction.band(c, at.add(way.scale(.9)), way, 1.6F * k, 2.4F * k, .7F, 1 - q, .5F, .3F, 1 - q); }
            }
            // Struck hard enough to let go, or to stagger; and undone.
            default -> {
                chips(c, at, way.add(0, .3, 0), t, 20, 12, .34F, .1F, HIDE, seed);
                sparks(c, at, way.add(0, .3, 0), t, 14, 20, .5F * s, a.seed() == 3 ? PAST : VIOLET, seed);
                if (t < 8) Refraction.halo(c, at, .4F + 1.9F * k * s, .4F, 1 - k, .4F, .2F, 1 - k);
            }
        }
    }

    /** Pieces of his hide knocked off him: dark plates with their broken edge still lit. */
    static void chips(Canvas c, Vec3 at, Vec3 way, float t, float life, int n, float fast, float size, float[] col, int seed) {
        if (t >= life || c.soft()) return;
        for (int i = 0; i < n; i++) {
            Vec3 v = scatter(way, seed, i, .85F).scale(fast * (.5 + .8 * hash(seed, i * 5 + 3))), p = fly(at, v, t, .06F);
            float s = size * (.6F + .9F * hash(seed, i * 5 + 4)) * (1 - smooth(life * .6F, life, t)), spin = t * (.25F + .35F * hash(seed, i));
            if (c.solid()) c.box(p, s, s * .32F, s * .8F, spin, spin * 1.3F, spin * .4F, col, 1);
            else c.glow(p, s * 1.8F, VIOLET, .55F * (1 - t / life));
        }
    }

    /** His guard gone: the hide over his chest bursts, and light pours out of him while he is open. */
    private static void broken(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 way = a.facing(), chest = body == null ? a.origin() : Dragonskin.drawn(body.getId(), Point.CHEST);
        if (chest == null) chest = a.origin();
        int how = a.seed() & 7, seed = (int) (a.origin().x * 57 + a.origin().z * 91);
        float[] tint = how == 2 ? SEAL : how == 1 ? PAST : VIOLET;
        chips(c, a.origin(), way.add(0, .5, 0), t, 34, 26, .42F, .13F, HIDE, seed);
        sparks(c, a.origin(), way.add(0, .4, 0), t, 18, 36, .7F, tint, seed);
        float out = 1 - smooth(12, 40, t);
        // Light runs out of him in threads that wander as they go, out and up like blood in water.
        for (int i = 0; i < (minimal() ? 4 : 8); i++) {
            float own = (t * .035F + hash(seed, i + 200)) % 1, long_ = (.9F + 1.1F * hash(seed, i + 210)) * easeOut(t / 6);
            Vec3 dir = scatter(way.add(0, .55, 0), seed + 17, i, 1.0F);
            Vec3[] p = new Vec3[7]; float[] w = new float[7], al = new float[7];
            for (int j = 0; j < 7; j++) {
                float k = j / 6F;
                p[j] = chest.add(dir.scale(k * long_)).add(sin(k * 5 + i * 2.1F + t * .12F) * .13 * k, k * k * .35 + sin(k * 4 + i + t * .09F) * .09 * k, cos(k * 5 + i * 1.3F + t * .1F) * .13 * k);
                w[j] = .10F * (1 - .8F * k); al[j] = out * (1 - k) * (.55F + .45F * sin((own - k) * TWO_PI));
            }
            Radiance.plasma(c, p, w, al, tint, .35F, .55F, i * .13F);
        }
        Radiance.glow(c, chest, .34F + .06F * sin(c.time() * .5F), tint, .8F * out, .6F, .6F, .3F);
        if (t < 9) { float k = easeOut(t / 9); Refraction.halo(c, a.origin(), .5F + 3.4F * k, .7F, 1 - k, .5F, .25F, 1 - k); Radiance.lamp(c, a.origin(), 9, tint, 1 - k, true, 0, .2F); }
        dust(c, a.origin().add(0, -1.1, 0), .4F, 3, t, 20, 9, .7F, .36F, DUST, seed);
    }

    /** An altar's chains go out to him, catch, and pull tight: real links, the altar's light running down them. */
    private static void chains(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 from = a.origin(), chest = body == null ? null : Dragonskin.drawn(body.getId(), Point.CHEST), to = chest == null ? a.target() : chest;
        float out = Beats.ease(Beats.Ease.DRIVE, clamp(t / 9, 0, 1)), gone = smooth(94, 110, t), tight = Beats.ease(Beats.Ease.SNAP, clamp((t - 9) / 5, 0, 1));
        for (int n = 0; n < 3; n++) {
            Vec3 start = from.add(cos(n * 2.1F) * .9, .5 + n * .35, sin(n * 2.1F) * .9), end = start.lerp(to.add(0, (n - 1) * .32, 0), out);
            Vec3 along = end.subtract(start);
            double length = along.length();
            if (length < .3) continue;
            int links = Math.min(90, (int) (length / .42));
            float sag = (1 - tight) * 1.6F + .25F, jerk = tight > 0 && t < 22 ? .12F * sin(t * 4 + n) * (1 - (t - 9) / 13) : 0;
            Vec3 d = along.normalize();
            float yaw = (float) Math.atan2(d.z, d.x), pitch = (float) Math.asin(d.y);
            Vec3[] line = new Vec3[links + 1];
            for (int i = 0; i <= links; i++) {
                float k = i / (float) links, belly = sin(k * PI);
                line[i] = start.lerp(end, k).add(0, -belly * sag + belly * jerk, 0);
                // They let go from his end back.
                if (k > 1 - gone) continue;
                if (c.solid()) { if ((i & 1) == 0) c.box(line[i], .25F, .045F, .12F, yaw, 0, pitch, CHAIN, 1); else c.box(line[i], .25F, .12F, .045F, yaw, 0, pitch, CHAIN, 1); }
            }
            if (!c.solid()) {
                float[] w = new float[links + 1], al = new float[links + 1];
                float pulse = (t * .09F + n * .3F) % 1;
                for (int i = 0; i <= links; i++) { float k = i / (float) links, run = 1 - Math.min(1, Math.abs(k - pulse) * 7); w[i] = .13F + .1F * run; al[i] = (.35F + .65F * run) * (1 - gone) * (k > 1 - gone ? 0 : 1); }
                Radiance.plasma(c, line, w, al, SEAL, .1F, .5F, n * .3F);
            }
        }
        if (t > 9 && t < 20) sparks(c, to, from.subtract(to), t - 9, 11, 22, .5F, SEAL, 5);
    }

    // =====================================================================================================
    // Rend, and what takes hold of you
    // =====================================================================================================

    /** One of three furrows, running out along the ground as the server's edge does. */
    private static void furrow(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), way = a.facing();
        double length = to.subtract(from).horizontalDistance();
        float front = (float) Math.min(length, t * InheritanceGeometry.REND_SPEED), over = (float) (length / InheritanceGeometry.REND_SPEED), seed = seedOf(from) + a.seed() * .3F;
        int s = (int) (from.x * 7 + from.z * 3) + a.seed() * 19;
        Radiance.rift(c, from, to, a.scale(), t < over ? front / (float) length : 1 + (t - over) / (80 - over), VIOLET, 1 - smooth(68, 80, t), seed);
        slabs(c, from.add(way.scale(1)), way, length - 1, a.scale() * .75F, (float) InheritanceGeometry.REND_SPEED, t, 62, .5F, s);
        if (t < over + 5) {
            Vec3 head = from.add(way.scale(front)), side = new Vec3(-way.z, 0, way.x);
            float k = 1 - smooth(over, over + 5, t);
            // Three talons of light under the ground's edge, and what they throw up.
            for (int i = -1; i <= 1; i++) {
                Vec3 tip = head.add(side.scale(i * .5)).add(0, 1.5 - .35 * Math.abs(i), 0), back = head.subtract(way.scale(2.6)).add(side.scale(i * .42)).add(0, .1, 0);
                Radiance.plasma(c, new Vec3[] {back, back.lerp(tip, .55).add(0, .35, 0), tip}, new float[] {.05F, .28F, .06F}, new float[] {0, k, k}, VIOLET, .08F, .8F, i * .2F + .5F);
            }
            Radiance.lamp(c, head.add(0, .8, 0), 5, VIOLET, .8F * k, true, 0, seed);
        }
        for (int i = 0; i < 6; i++) {
            float own = t - i * over / 6;
            Vec3 p = from.add(way.scale(length * (i + .6) / 6));
            dust(c, p, .2F, 1.5F, own, 20, 4, .7F, .4F, DUST, s + i);
            if (own > 0) rocks(c, p, way, own, 24, 4, .9F, .36F, .17F, s + i * 3, STONE);
        }
    }

    private static void held(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, 1.45, 0);
        float k = easeOut(t / 8);
        if (t < 8) { Refraction.halo(c, at, 1.2F * (1 - k) + .2F, .3F, .9F * (1 - k), .4F, .2F, 1 - k); sparks(c, at, UP, t, 9, 12, .3F, VIOLET, a.entity()); }
    }

    /** A talon hand as big as a person, closing on {@code at} from the side of {@code from}: bone seen through until it shuts. */
    private static void hand(Canvas c, Vec3 at, Vec3 from, float size, float close, float alpha, boolean real) {
        Vec3 way = flatWay(at.subtract(from)), side = new Vec3(-way.z, 0, way.x);
        for (int i = 0; i < 5; i++) {
            boolean thumb = i == 4;
            double across = thumb ? 0 : (i - 1.5) * .42;
            Vec3 root = at.subtract(way.scale(size * (1.15 - .2 * close))).add(side.scale(across * size * .8)).add(0, size * (thumb ? -.62 : .55), 0);
            Vec3 bend = at.add(way.scale(size * (thumb ? -.1 : .1) * (1 - close))).add(side.scale(across * size * (1.5 - .8 * close))).add(0, size * (thumb ? -1.05 : 1.15) * (1 - .3 * close), 0);
            Vec3 tip = at.add(way.scale(size * (thumb ? .2 : 1.05 - .55 * close))).add(side.scale(across * size * (1.4 - 1.1 * close))).add(0, size * (thumb ? -.5 : .45) * (1 - close * .8), 0);
            Vec3 knuckle = root.lerp(bend, .55).add(0, size * (thumb ? -.12 : .12), 0);
            if (real ? c.solid() : c.soft()) {
                c.shard(root, knuckle, size * .13F, 5, i, HIDE, real ? 1 : alpha * .6F);
                c.shard(knuckle, bend, size * .11F, 5, i, HIDE, real ? 1 : alpha * .6F);
                c.shard(bend, tip, size * .1F, 5, i, BONE, real ? 1 : alpha * .75F);
            }
            Radiance.plasma(c, new Vec3[] {root, knuckle, bend, tip}, new float[] {.02F, .1F * size, .13F * size, .03F}, new float[] {0, alpha * .6F, alpha, alpha * .8F}, VIOLET, .15F, .55F, i * .17F);
        }
    }
    private static Vec3 flatWay(Vec3 v) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }

    private static void haul(Canvas c, Active a, float t) {
        boolean pull = a.seed() == 1;
        float life = pull ? InheritanceGeometry.HAUL_PULL + 4 : a.seed();
        if (t > life) return;
        Vec3 at = pull ? a.at(c).add(0, 1, 0) : a.origin();
        Vec3 from = pull ? a.target() : hand(a, c);
        float k = clamp(t / life, 0, 1), close = pull ? 1 : Beats.ease(Beats.Ease.DRIVE, clamp((t - life * .55F) / (life * .45F), 0, 1)) * .8F, alpha = pull ? 1 - smooth(life - 4, life, t) : smooth(0, 6, t);
        hand(c, at, from, pull ? 1.5F : 2.6F - .8F * k, close, alpha, pull && t < life - 4);
        // The arm of it: light run out from his own open hand.
        Vec3[] arm = new Vec3[13];
        float[] w = new float[13], al = new float[13];
        float reach = pull ? 1 : Beats.ease(Beats.Ease.SMOOTH, clamp(t / 10, 0, 1));
        for (int i = 0; i < 13; i++) {
            float u = i / 12F;
            arm[i] = from.lerp(at, u).add(0, sin(u * PI) * (pull ? .3 : 1.6), 0);
            w[i] = .07F + .16F * u; al[i] = u > reach ? 0 : alpha * (.4F + .5F * u);
        }
        Radiance.plasma(c, arm, w, al, VIOLET, .3F, .5F, .4F);
        if (!pull && t > life - 1) sparks(c, at, UP, t - life + 1, 6, 10, .4F, VIOLET, 4);
    }
    private static Vec3 hand(Active a, Canvas c) {
        Entity body = a.bound(c);
        Vec3 h = body == null ? null : Dragonskin.drawn(body.getId(), Point.RIGHT_WRIST);
        return h == null ? a.target() : h;
    }

    // =====================================================================================================
    // His own time
    // =====================================================================================================

    /**
     * A tear a person tall, standing open: what is behind it is bent, its lips burn, and the dark in it is deep. It stands
     * {@code seed} ticks before he comes out of it; 1 is him going into one, 2 him just out.
     */
    private static void tear(Canvas c, Active a, float t) {
        boolean step = a.seed() <= 2;
        float stands = step ? 3 : a.seed(), open = step ? smooth(0, 1.5F, t) * (1 - smooth(4, 11, t)) : smooth(0, stands * .8F, t) * (1 - smooth(stands + 3, stands + 10, t));
        if (open <= .01F) return;
        Vec3 at = a.origin().add(0, 1.15, 0), way = a.facing(), side = new Vec3(-way.z, 0, way.x);
        // It turns enough to the eye to be seen from anywhere.
        Vec3 eye = flatWay(c.camera().subtract(at));
        side = norm(side.add(new Vec3(-eye.z, 0, eye.x).scale(side.dot(new Vec3(-eye.z, 0, eye.x)) >= 0 ? .8 : -.8)));
        int n = 12;
        Vec3[][] lip = new Vec3[2][n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        float seed = seedOf(a.origin()), high = 1.5F * (.55F + .45F * open), wide = .62F * open;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, belly = (float) Math.pow(sin(u * PI), .7), rag = .1F * (hash((int) (seed * 99), i) - .5F);
            for (int s = 0; s < 2; s++) lip[s][i] = at.add(0, (u * 2 - 1) * high, 0).add(side.scale((s == 0 ? -1 : 1) * belly * wide + rag * open + .05 * sin(c.time() * .3F + i)));
            w[i] = .05F + .13F * belly; al[i] = Math.min(1, belly * 1.6F) * open;
        }
        if (c.soft()) for (int i = 0; i < n; i++) {
            c.tri(lip[0][i], lip[1][i], lip[1][i + 1], DARK, .92F * open, .92F * open, .92F * open);
            c.tri(lip[0][i], lip[1][i + 1], lip[0][i + 1], DARK, .92F * open, .92F * open, .92F * open);
        }
        for (Vec3[] l : lip) Radiance.plasma(c, l, w, al, PAST, .12F, .85F, seed);
        Refraction.halo(c, at, .5F + wide, .5F, .8F * open, .5F, .2F, open);
        if (!step) Radiance.rays(c, at, way, .1F, 2.6F * open, .5F, PAST, .4F * open, 4, .8F, seed);
        // Torn threads of it hang in the air round the way out.
        if (c.glow()) for (int i = 0; i < 7; i++) {
            float ang = i * 2.399F, r = (.8F + .5F * hash(3, i)) * (1.4F - .5F * open), y = (hash(5, i) * 2 - 1) * high;
            Vec3 p = at.add(side.scale(cos(ang) * r)).add(0, y, 0);
            c.ribbon(new Vec3[] {p, p.lerp(at.add(0, y * .6, 0), .35)}, new float[] {.012F, .03F}, PAST, new float[] {0, .7F * open});
        }
    }
    private static final float[] DARK = rgb(0x08050F);

    /**
     * He takes his guard breaking back: every plate that came off him runs back along the way he came, and where he will stand
     * a moment ago is already there (the copy of him is drawn by {@link BodyCopies}).
     */
    private static void undo(Canvas c, Active a, float t) {
        float life = Math.max(1, a.seed()), k = clamp(t / life, 0, 1), gone = 1 - smooth(life, life + 8, t);
        Vec3 from = a.origin().add(0, 1.1, 0), to = a.target();
        int seed = (int) (a.origin().x * 23 + a.origin().z * 5);
        Radiance.rift(c, to, (float) InheritanceGeometry.UNDO_CATCH, 0, t < life ? k : 1 + (t - life) / 14, PAST, .9F * gone, seedOf(to));
        Vec3 now = a.bound(c) == null ? from : a.at(c).add(0, 1.1, 0);
        if (t < life) for (int i = 0; i < 18; i++) {
            // Scattered, then drawn home, each on its own curve.
            Vec3 lay = from.add(scatter(new Vec3(0, .2, 0), seed, i, 1).scale(1.5 + 2.4 * hash(seed, i + 60)));
            float own = Beats.ease(Beats.Ease.DRIVE, clamp((t - 3 - 10 * hash(seed, i + 90)) / (life - 13), 0, 1));
            Vec3 p = lay.lerp(now, own).add(0, sin(own * PI) * .9, 0), then = lay.lerp(now, Math.max(0, own - .12F)).add(0, sin(Math.max(0, own - .12F) * PI) * .9, 0);
            float s = .11F * (.6F + .8F * hash(seed, i)) * (1 - own * .4F);
            if (c.solid()) c.box(p, s, s * .3F, s * .8F, -t * .3F + i, -t * .2F, i, HIDE, 1);
            else if (c.glow()) c.ribbon(new Vec3[] {then, p}, new float[] {.01F, .06F}, PAST, new float[] {0, .9F});
        }
        Vec3[] thread = line(now, to.add(0, 1.1, 0), 10);
        float[] w = new float[11], al = new float[11];
        for (int i = 0; i < 11; i++) { w[i] = .1F; al[i] = .5F * gone * smooth(0, 6, t); }
        Radiance.plasma(c, thread, w, al, PAST, .4F, .5F, .7F);
        if (c.soft() && t < life) Refraction.halo(c, to.add(0, 1.1, 0), 2.6F * (1 - k) + .5F, .5F, .8F * k, .5F, .2F, k);
    }

    // =====================================================================================================
    // The wings
    // =====================================================================================================

    private static void dive(Canvas c, Active a, float t) {
        Vec3 in = a.origin(), out = a.target(), way = a.facing();
        int seed = (int) (in.x * 3 + in.z * 29);
        float front = clamp(t / InheritanceGeometry.DIVE_PASS, 0, 1), cool = smooth(6, 22, t);
        Radiance.rift(c, in, out, a.scale(), 1 + t / 22, VIOLET, 1 - smooth(15, 22, t), seedOf(in));
        double length = out.subtract(in).horizontalDistance();
        Vec3 side = new Vec3(-way.z, 0, way.x);
        // Two walls of dust thrown up off his wings, peeling away behind him.
        int n = minimal() ? 6 : 13;
        if (c.soft()) {
            var shade = Shades.smoke(c, DUST, 0);
            for (int i = 0; i < n; i++) {
                float u = (i + .5F) / n, own = t - u * InheritanceGeometry.DIVE_PASS;
                if (own <= 0) continue;
                for (int s = -1; s <= 1; s += 2) {
                    float h = hash(seed, i * 2 + s), z = (.6F + .06F * own) * (.8F + .5F * h);
                    c.cloud(in.lerp(out, u).add(side.scale(s * (a.scale() * .7 + own * .09))).add(0, .3 + own * .05, 0), z, z * 1.1F, z, i, h * 6, .42F * (1 - smooth(4, 17, own)), shade);
                }
            }
        }
        if (front < 1) {
            Vec3 head = in.lerp(out, front).add(0, 1.2, 0);
            Refraction.band(c, head, way, 2.6F, .5F, 2.2F, .9F, .3F, .2F, 1);
        }
        for (int s = -1; s <= 1; s += 2) {
            Point tip = s < 0 ? Point.RIGHT_WING : Point.LEFT_WING;
            tipTrail(c, a, t, tip, 7, 14, .15F);
        }
        slabs(c, in, way, length, a.scale() * .8F, (float) (length / InheritanceGeometry.DIVE_PASS), t, 21, .34F, seed);
    }

    /** The line one point of him has left over the last {@code ticks}. */
    private static void tipTrail(Canvas c, Active a, float t, Point point, float ticks, float life, float width) {
        if (t > life || c.solid()) return;
        List<Dragonskin.Frame> trail = Dragonskin.trail(a.entity(), ticks);
        int n = trail.size();
        if (n < 3) return;
        Vec3[] p = new Vec3[n];
        float[] w = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) { float u = i / (n - 1F); p[i] = trail.get(i).at()[point.ordinal()]; w[i] = width * u * (1 - .92F * smooth(.7F, 1, u)); al[i] = u * u * (1 - smooth(.85F, 1, u)) * (1 - smooth(life * .3F, life * .7F, t)); }
        Radiance.plasma(c, p, w, al, VIOLET, .15F, .6F, point.ordinal() * .2F);
    }

    /** His breath: billows that each keep the way they were breathed, so the sweep of it trails behind his turning head. */
    private static void breath(Canvas c, Active a, float t) {
        Vec3 facing = a.facing(), mouth = a.entity() < 0 ? null : Dragonskin.drawn(a.entity(), Point.MOUTH);
        if (mouth == null) mouth = a.origin().add(0, 1.6, 0);
        float sweeps = InheritanceGeometry.BREATH_SWEEPS, speed = 2.1F, fly = (float) InheritanceGeometry.BREATH_REACH / speed;
        int side = a.seed() < 0 ? -1 : 1;
        Vec3 floor = a.origin();
        if (c.soft()) {
            var smoke = Shades.smoke(c, SMOKE, 0);
            float every = minimal() ? .9F : .45F;
            for (float s = Math.max(0, (float) Math.ceil((t - fly - 7) / every) * every); s < Math.min(t, sweeps); s += every) {
                float own = t - s;
                int id = Math.round(s / every);
                Vec3 way = InheritanceGeometry.breath(facing, side, s);
                float gone = Math.min(own * speed, (float) InheritanceGeometry.BREATH_REACH + (own - fly) * .35F), k = gone / (float) InheritanceGeometry.BREATH_REACH;
                float size = .28F + 1.75F * k, late = smooth(fly * .75F, fly + 7, own);
                // Down out of his mouth onto the ground, then rolling along it.
                Vec3 p = new Vec3(mouth.x + way.x * gone, lerp(smooth(0, .55F, k), (float) mouth.y, (float) floor.y + size * .55F) + (hash(id, 1) - .5) * size * .5, mouth.z + way.z * gone)
                        .add(new Vec3(-way.z, 0, way.x).scale((hash(id, 2) - .5) * size * .8));
                float burning = 1 - smooth(.55F, 1, k), al = 1 - late;
                // Each billow a knot of fire that is torn along the way it goes, its own smoke closing over it as it cools.
                if (burning > 0) {
                    Vec3 back = p.subtract(way.scale(size * 1.7)).add(0, (hash(id, 3) - .5) * size * .7, 0), front = p.add(way.scale(size * .9)).add(0, (hash(id, 4) - .3) * size * .6, 0);
                    Radiance.plasma(c, new Vec3[] {back, p, front}, new float[] {size * .5F, size * 1.05F, size * .55F}, new float[] {0, .5F * burning * al, 0}, k < .3F ? FLAME : id % 3 == 0 ? FLAME : VIOLET, .55F, .8F - .6F * k, id * .137F);
                }
                if (k > .42F && id % 2 == 0) c.cloud(p.add(0, size * .35, 0), size * .85F, size * .6F, size * .85F, id, id * 1.3F + own * .1F, .34F * smooth(.42F, .9F, k) * al, smoke);
            }
        }
        if (t < sweeps + 2) {
            Vec3 way = InheritanceGeometry.breath(facing, side, t);
            float on = smooth(0, 3, t) * (1 - smooth(sweeps - 2, sweeps + 2, t));
            Radiance.lamp(c, floor.add(way.scale(7)).add(0, 1.4, 0), 11, FLAME, .85F * on, true, 0, .4F);
            Radiance.glow(c, mouth.add(way.scale(.25)), .42F, FLAME, on, .9F, .4F, .1F);
        }
    }

    /** What his breath leaves: the ground cracked and burning violet, low tongues of it licking up out of the cracks. */
    private static void burn(Canvas c, Active a, float t) {
        float life = InheritanceGeometry.BURNS;
        burning(c, a.origin(), a.scale(), smooth(0, 5, t) * (1 - smooth(life - 12, life, t)), t, FLAME, VIOLET, seedOf(a.origin()) + a.seed() * .13F, (a.seed() & 1) == 0);
    }
    /** Ground on fire {@code r} round {@code at}: cracks full of light, and tongues of it that come up, sway and go. */
    static void burning(Canvas c, Vec3 at, float r, float on, float t, float[] tint, float[] other, float s, boolean lit) {
        if (on <= 0) return;
        Radiance.rift(c, at, r, 0, .92F + .08F * sin(t * .3F) * on, tint, on, s);
        int n = minimal() ? 4 : 9;
        for (int i = 0; i < n; i++) {
            float ang = i * 2.399F + s * 9, out = r * .88F * Mth.sqrt((i + .5F) / n), beat = (t * (.05F + .03F * hash(i, 3)) + hash(i, 5)) % 1, high = (.35F + .75F * hash(i, 7)) * (1 - beat * .5F);
            Vec3 foot = at.add(cos(ang) * out, .02, sin(ang) * out), sway = new Vec3(sin(t * .21F + i) * .16, 0, cos(t * .17F + i * 2) * .16);
            float al = on * sin(beat * PI) * .85F;
            Radiance.plasma(c, new Vec3[] {foot, foot.add(sway.scale(.6)).add(0, high * .5, 0), foot.add(sway.scale(1.6)).add(0, high, 0)}, new float[] {.17F, .13F, .02F}, new float[] {al, al * .8F, 0}, i % 3 == 0 ? other : tint, .3F, .5F, i * .11F);
        }
        if (lit) Radiance.lamp(c, at.add(0, .7, 0), r * 2.4F, tint, .32F * on, false, 0, s);
    }

    // =====================================================================================================
    // Towerfall
    // =====================================================================================================

    /** The top of a tower, about {@code r} blocks across: the same blocks it was, some already gone from its corners. */
    private static void chunk(Canvas c, Vec3 at, float yaw, float tip, float r, int seed) { chunk(c, at, yaw, tip, r, seed, OBSIDIAN, WEEPING); }
    private static void chunk(Canvas c, Vec3 at, float yaw, float tip, float r, int seed, BlockState of, BlockState some) {
        if (!c.solid()) return;
        float cy = cos(yaw), sy = sin(yaw), cp = cos(tip), sp = sin(tip);
        int n = 2;
        float s = r / 2.5F;
        for (int x = -n; x <= n; x++) for (int y = -n; y <= n; y++) for (int z = -n; z <= n; z++) {
            int far = x * x + z * z + (y == -2 ? 2 : y == 2 ? 1 : 0);
            // Only its skin is ever seen.
            if (far > 6 || x * x + y * y + z * z < 3 || far > 4 && hash(seed, x * 31 + y * 7 + z) < .45F) continue;
            double py = y * cp - z * sp, pz = y * sp + z * cp;
            Vec3 p = at.add((x * cy - pz * sy) * s, py * s, (x * sy + pz * cy) * s);
            c.block(hash(seed, x + y * 11 + z * 53) < .18F ? some : of, p, s * .505F, s * .505F, s * .505F, yaw, tip, 0);
        }
    }

    private static void stone(Canvas c, Active a, float t) {
        int seed = a.seed() & 255, lands = a.seed() >> 8;
        if (t >= lands) return;
        for (Active back : SetPieceClient.running(Piece.INHERIT_RETURN)) if (back.seed() == seed && back.start() > a.start()) return;
        Vec3 him = a.at(c), hang = him.add(cos(seed * 2.4F) * 5, 11 + seed % 3, sin(seed * 2.4F) * 5);
        Vec3 at = InheritanceGeometry.stone(a.origin(), hang, a.target(), t, lands), then = InheritanceGeometry.stone(a.origin(), hang, a.target(), Math.max(0, t - 2), lands);
        float r = 1.75F, falling = smooth(lands - 11, lands - 5, t), turn = t * .02F + seed + falling * .6F;
        chunk(c, at, turn, .12F * sin(t * .06F + seed) + falling * .5F, r, seed);
        // Loose bits keep coming off it, and the dark light he holds it with is wrapped round it.
        if (c.solid()) for (int i = 0; i < 6; i++) {
            float own = (t + i * 5.3F) % 32;
            Vec3 p = at.add(cos(i * 2.4F) * r * .8, -r * .5 - own * own * .02, sin(i * 2.4F) * r * .8);
            c.block(OBSIDIAN, p, .12F, .12F, .12F, own * .2F, own * .15F, 0);
        }
        if (falling > 0) {
            Vec3 back = at.subtract(then).scale(-1.4);
            for (int i = 0; i < 4; i++) {
                float ang = i * HALF_PI + turn;
                Vec3 e = at.add(cos(ang) * r * .7, 0, sin(ang) * r * .7);
                Radiance.plasma(c, new Vec3[] {e.add(back.scale(1.6)), e.add(back.scale(.7)), e}, new float[] {.05F, .28F, .34F}, new float[] {0, .5F * falling, .8F * falling}, VIOLET, .2F, .6F, i * .2F);
            }
            Refraction.streak(c, at.add(back.scale(1.8)), at, .8F, 2.2F, .6F * falling, .3F, .1F, falling);
        } else {
            float on = smooth(2, 12, t);
            for (int i = 0; i < 2; i++) Radiance.hoop(c, at.add(0, (i - .5) * 1.5, 0), new Vec3(sin(t * .03F + i) * .4, 1, cos(t * .04F + i) * .4), r * 1.3F, .16F, t * .05F + i * 2, t * .05F + i * 2 + 4.2F, VIOLET, .8F * on, .25F, .5F, i * .4F + seed * .1F);
            Entity body = a.bound(c);
            Vec3 h = body == null ? null : Dragonskin.drawn(body.getId(), seed % 2 == 0 ? Point.RIGHT_CLAW : Point.LEFT_CLAW);
            if (h != null) {
                Vec3[] l = new Vec3[9]; float[] w = new float[9], al = new float[9];
                for (int i = 0; i < 9; i++) { float u = i / 8F; l[i] = h.lerp(at, u).add(0, -sin(u * PI) * 1.2, 0); w[i] = .05F + .06F * u; al[i] = .42F * on; }
                Radiance.plasma(c, l, w, al, VIOLET, .4F, .4F, seed * .1F);
            }
        }
        if (t < 26) dust(c, a.origin(), 1, 3.5F, t, 26, 9, 1.3F, .4F, SMOKE, seed);
    }

    private static void returned(Canvas c, Active a, float t) {
        int fly = InheritanceGeometry.RETURNS, seed = a.seed();
        Entity body = a.bound(c);
        Vec3 to = body == null ? a.target() : body.getPosition(c.partial()).add(0, 1.2, 0);
        if (t < fly) {
            float k = t / fly;
            Vec3 at = a.origin().lerp(to, k * k), back = a.origin().lerp(to, Math.pow(Math.max(0, k - .18), 2));
            chunk(c, at, t * .3F, t * .4F, 1.75F, seed);
            Radiance.plasma(c, new Vec3[] {back, back.lerp(at, .5), at}, new float[] {.3F, 1.1F, 1.5F}, new float[] {0, .5F, .8F}, SEAL, .3F, .7F, .3F);
            if (t < 6) { Refraction.halo(c, a.origin(), 1 + t * .5F, .5F, 1 - t / 6, .4F, .2F, 1 - t / 6); sparks(c, a.origin(), to.subtract(a.origin()), t, 9, 24, .7F, SEAL, seed); }
        } else {
            float own = t - fly;
            rocks(c, to.add(0, -.9, 0), norm(to.subtract(a.origin())), own, 20, 18, 1.4F, .5F, .3F, seed, OBSIDIAN);
            sparks(c, to, to.subtract(a.origin()), own, 14, 30, .7F, VIOLET, seed);
            dust(c, to.add(0, -1, 0), .5F, 3.4F, own, 20, 11, 1, .5F, SMOKE, seed);
            if (own < 8) Refraction.halo(c, to, .6F + own * .45F, .7F, 1 - own / 8, .4F, .2F, 1 - own / 8);
        }
    }

    private static void landed(Canvas c, Active a, float t) {
        int seed = a.seed() + 11;
        Radiance.rift(c, a.origin(), a.scale(), 0, 1 + t / 50, VIOLET, 1 - smooth(38, 50, t), seedOf(a.origin()));
        impact(c, a.origin(), a.scale(), t, 40, VIOLET, seed, 1);
        rocks(c, a.origin().add(0, 1, 0), Vec3.ZERO, t, 34, 12, 1.8F, .5F, .24F, seed, OBSIDIAN);
        dust(c, a.origin(), 1, 5, t, 40, 12, 1.5F, .5F, SMOKE, seed + 1);
    }

    private static void crumble(Canvas c, Active a, float t) {
        rocks(c, a.origin().add(0, 1, 0), Vec3.ZERO, t, 28, 20, 1.6F, .34F, .3F, 7, OBSIDIAN);
        dust(c, a.origin(), .6F, 2.8F, t, 28, 11, 1.1F, .5F, SMOKE, 9);
    }

    // =====================================================================================================
    // The changes of phase
    // =====================================================================================================

    /** The wings tear out of his back at tick {@code seed}; or his cocoon flies open, at once. */
    private static void wings(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 at = body == null ? a.origin() : body.getPosition(c.partial()), back = at.add(0, 1.35, 0).subtract(a.facing().scale(.25));
        float own = t - a.seed();
        if (own < 0) {
            // It has been trying to get out of him for a while: light through his back, the ground shaking grit loose.
            float k = clamp(t / Math.max(1, a.seed()), 0, 1), throb = .5F + .5F * sin(t * (.5F + k));
            sparks(c, back, a.facing().scale(-1).add(0, .8, 0), t % 9, 9, Math.round(4 + 12 * k), .22F, VIOLET, 31 + (int) (t / 9));
            Radiance.glow(c, back, (.22F + .34F * k) * (.8F + .2F * throb), VIOLET, k, .7F, .5F, .1F);
            Radiance.rift(c, at, 2.2F, 0, k, VIOLET, k, seedOf(a.origin()));
            return;
        }
        int seed = 71;
        if (own < 12) {
            float k = easeOut(own / 12);
            Refraction.band(c, at.add(0, 1, 0), UP, a.scale() * k, a.scale() * k * 1.12F, 2.2F, 1 - k, .35F, .2F, 1 - k);
            Refraction.halo(c, back, .6F + a.scale() * .7F * k, .9F, 1 - k, .4F, .2F, 1 - k);
            Radiance.lamp(c, at.add(0, 2, 0), a.scale() * 2, VIOLET, 1 - k, true, 0, .3F);
        }
        dust(c, at, 1, a.scale() * 1.1F, own, 26, 22, 1.2F, .5F, DUST, seed);
        rocks(c, at, Vec3.ZERO, own, 28, 14, a.scale() * .5F, .38F, .2F, seed, STONE);
        chips(c, back, a.facing().scale(-1).add(0, .5, 0), own, 28, 24, .5F, .12F, HIDE, seed);
        sparks(c, back, a.facing().scale(-1).add(0, .6, 0), own, 18, 34, .8F, VIOLET, seed);
    }

    /** What is left of the Dragon goes up out of him and stands behind him: the light in the ground is dragged in to him first. */
    private static void dragon(Canvas c, Active a, float t) {
        Vec3 at = a.at(c), chest = at.add(0, 1.2, 0), floor = a.origin();
        float in = smooth(4, 40, t) * (1 - smooth(InheritanceGeometry.DRAGON_CHANGE - 24, InheritanceGeometry.DRAGON_CHANGE, t)), out = smooth(InheritanceGeometry.GHOST_AT, InheritanceGeometry.GHOST_AT + 14, t) * (1 - smooth(92, 118, t));
        Radiance.drain(c, floor, 13, in, .8F, in, VIOLET, .3F);
        Radiance.glow(c, chest, .55F, VIOLET, in, .7F, .6F, .2F);
        // Streams of dark out of his back, up and round, into the shape over him.
        if (c.soft() && out > 0) {
            var shade = Shades.smoke(c, SMOKE, 0);
            int n = minimal() ? 12 : 34;
            for (int i = 0; i < n; i++) {
                float k = (t * .028F + i / (float) n) % 1, ang = i * 2.399F + k * 2.6F, r = 1 + 5 * k * (1 - k * .3F), s = .5F + 1.8F * k;
                c.cloud(chest.subtract(a.facing().scale(1 + 7 * k)).add(cos(ang) * r, 1 + 7.5 * k, sin(ang) * r), s, s, s, i, ang, .5F * out * sin(k * PI), shade);
            }
        }
        // Embers of its hide, torn up off him with the smoke.
        if (out > 0) for (int i = 0; i < (minimal() ? 10 : 26); i++) {
            float k = (t * .034F + hash(5, i)) % 1, ang = i * 2.399F + k * 3.1F, r = .5F + 4.4F * k * (1 - k * .3F);
            Vec3 at0 = chest.subtract(a.facing().scale(.6 + 6.6 * k)).add(cos(ang) * r, .6 + 7.6 * k, sin(ang) * r);
            float ang1 = ang - .16F, r1 = r * .93F;
            Vec3 at1 = chest.subtract(a.facing().scale(.5 + 6.2 * k)).add(cos(ang1) * r1, .5 + 7.1 * k, sin(ang1) * r1);
            float al = out * sin(k * PI);
            Radiance.plasma(c, new Vec3[] {at1, at1.lerp(at0, .5), at0}, new float[] {.02F, .07F, .1F}, new float[] {0, al * .7F, al}, i % 4 == 0 ? FLAME : VIOLET, .2F, .7F, i * .07F);
        }
    }

    /** Whether anything of his stands with no piece of its own to draw it. */
    static boolean live() { var v = EndClientState.view(); return v.stage() == EndBattle.SYLAR && v.duel().has(InheritanceView.RIBBED); }

    /** The Dragon's ribs, up out of the island and closed over it, for as long as he is fighting inside them. */
    static void drawLive(Canvas c) {
        if (!live()) return;
        var v = EndClientState.view();
        float t = v.duel().ribs() + EndClientState.since(c.partial());
        Vec3 middle = EndGeometry.center(v.floor());
        for (int i = 0; i < InheritanceGeometry.RIB_COUNT; i++) rib(c, middle, i, t);
    }

    private static void rib(Canvas c, Vec3 middle, int i, float t) {
        float own = t - (i * 7 % InheritanceGeometry.RIB_COUNT) * .7F, k = Beats.ease(Beats.Ease.SNAP, clamp(own / (InheritanceGeometry.RIBS_RISE - 16), 0, 1));
        if (own <= 0) return;
        float ang = TWO_PI * (i + .5F) / InheritanceGeometry.RIB_COUNT, h = hash(17, i), lean = (h - .5F) * .12F, high = (float) InheritanceGeometry.RIBS_HIGH * (.9F + .2F * h);
        int n = 9;
        Vec3[] p = new Vec3[n + 1];
        float[] r = new float[n + 1];
        for (int j = 0; j <= n; j++) {
            float u = j / (float) n;
            double up = u * high, out = Inheritance.ribEdge(Math.min(up, InheritanceGeometry.RIBS_HIGH)) + (u < .12F ? 0 : 0);
            // Growing, it is pushed up out of the ground whole, root last.
            double y = up - (1 - k) * (high + 1.5);
            p[j] = middle.add(cos(ang + lean * u) * out, y, sin(ang + lean * u) * out);
            r[j] = lerp((float) Math.pow(u, 1.3), 1.05F, .12F) * (1 + .12F * sin(u * 9 + i));
        }
        if (c.solid()) {
            float[] shade = mix(BONE, HIDE, .12F + .18F * h);
            for (int j = 0; j < n; j++) {
                if (p[j + 1].y < middle.y - .6) continue;
                bone(c, p[j], p[j + 1], r[j], r[j + 1], 6, mix(HIDE, shade, smooth(-.02F, .22F, j / (float) n)));
            }
            // The island's own rock, shouldered aside at its foot.
            Vec3 foot = middle.add(cos(ang) * InheritanceGeometry.RIBS, 0, sin(ang) * InheritanceGeometry.RIBS);
            for (int s = 0; s < 6; s++) {
                float a = s * TWO_PI / 6 + h * 3, z = .34F + .3F * hash(i, s);
                c.block(STONE, foot.add(cos(a) * 1.35, z * (k * .9 - .5), sin(a) * 1.35), z, z * .6F, z * 1.1F, a, 0, .7F * k);
            }
        }
        // The light still in it runs up from the root, and burns harder while it is coming.
        float rise = 1 - smooth(InheritanceGeometry.RIBS_RISE - 8, InheritanceGeometry.RIBS_RISE + 20, t), beat = .5F + .5F * sin(t * .09F - i * .57F);
        Vec3 toward = flatWay(middle.subtract(p[0]));
        Vec3[] seam = new Vec3[n - 1];
        float[] w = new float[n - 1], al = new float[n - 1];
        for (int j = 0; j < n - 1; j++) { float u = j / (float) n; seam[j] = p[j].add(toward.scale(r[j] * .96)); w[j] = .2F * (1 - u); al[j] = seam[j].y < middle.y ? 0 : (.3F + .35F * beat + .5F * rise) * (1 - u); }
        Radiance.plasma(c, seam, w, al, VIOLET, .25F, .4F + .4F * rise, h);
        if (rise > .02F) { Vec3 foot = middle.add(cos(ang) * InheritanceGeometry.RIBS, 0, sin(ang) * InheritanceGeometry.RIBS); dust(c, foot, .6F, 3, own, 44, 7, 1.3F, .45F, DUST, i); }
    }

    /** One round length of bone, tapering, lit by where it faces. */
    private static void bone(Canvas c, Vec3 a, Vec3 b, float r0, float r1, int sides, float[] col) {
        Vec3[] u = across(b.subtract(a));
        for (int i = 0; i < sides; i++) {
            double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides;
            Vec3 n = norm(on(Vec3.ZERO, u, (a0 + a1) / 2, 1));
            float light = (float) Math.clamp(.42 + .34 * n.y + .22 * n.x + .1 * n.z, .16, 1);
            float[] l = {col[0] * light, col[1] * light, col[2] * light};
            Vec3 p0 = on(a, u, a0, r0), p1 = on(a, u, a1, r0), q0 = on(b, u, a0, r1), q1 = on(b, u, a1, r1);
            c.tri(p0, p1, q1, l, 1, 1, 1);
            c.tri(p0, q1, q0, l, 1, 1, 1);
        }
    }

    // =====================================================================================================
    // The Dragon behind him
    // =====================================================================================================

    private static void ghost(Canvas c, Active a, float t) {
        Ghost kind = Ghost.byId(a.seed());
        if (kind == null) return;
        Vec3 at = a.origin(), way = a.facing();
        int seed = (int) (at.x * 41 + at.z * 11);
        float cool = 1 + t / 28, alpha = 1 - smooth(18, 28, t);
        switch (kind) {
            case CLAW -> {
                Radiance.rift(c, at, (float) InheritanceGeometry.CLAW, 0, cool, FLAME, alpha, seedOf(at));
                impact(c, at, (float) InheritanceGeometry.CLAW, t, 28, FLAME, seed, 1);
                gouges(c, at.subtract(way.scale(1)), way, 5, 1.6, 4, t, 28, FLAME);
            }
            case TAIL -> {
                float base = (float) Math.atan2(way.z, way.x), half = (float) InheritanceGeometry.TAIL_HALF, open = clamp((t + 5) / 10, 0, 1);
                Radiance.rift(c, at, way, half, (float) InheritanceGeometry.TAIL_OUT, (float) InheritanceGeometry.TAIL_IN, cool, FLAME, alpha, seedOf(at));
                if (c.soft() && t < 24) {
                    var shade = Shades.smoke(c, DUST, 0);
                    int n = minimal() ? 12 : 34;
                    for (int i = 0; i < n; i++) {
                        float u = i / (float) n;
                        if (u > open) continue;
                        float ang = base - half + u * half * 2, s = 1.1F + .09F * t + .6F * hash(seed, i);
                        double r = lerp(hash(seed, i + 50), 9, 16.5F) + t * .06;
                        c.cloud(at.add(cos(ang) * r, .7, sin(ang) * r), s, s * .7F, s, i, ang, .45F * (1 - smooth(6, 24, t)), shade);
                    }
                }
                for (int i = 0; i < 5; i++) { float ang = base - half + (i + .5F) / 5 * half * 2; rocks(c, at.add(cos(ang) * 12, 0, sin(ang) * 12), Vec3.ZERO, t - i * .7F, 28, 6, 3, .42F, .32F, seed + i, STONE); }
            }
            case JAWS -> {
                double length = InheritanceGeometry.JAWS_LONG;
                Radiance.rift(c, at, at.add(way.scale(length)), (float) InheritanceGeometry.JAWS_HALF, cool, FLAME, alpha, seedOf(at));
                slabs(c, at, way, length, (float) InheritanceGeometry.JAWS_HALF * .85F, 5, t, 27, .75F, seed);
                for (int i = 0; i < 6; i++) dust(c, at.add(way.scale(length * (i + .5) / 6)), .6F, 4, t - i * .5F, 26, 7, 1.4F, .42F, DUST, seed + i);
                rocks(c, at.add(way.scale(length * .7)), way, t, 28, 14, 3.4F, .5F, .34F, seed, STONE);
            }
        }
    }

    // =====================================================================================================
    // All the Endings
    // =====================================================================================================

    /** What the light can see, worked out a little each tick: how much of each spoke, at each step out, is in the open. */
    private static final float[] STAIN = rgb(0x2A0E63);
    private static final int SPOKES = 72, STEPS = 15;
    private static final float[][] SEEN = new float[SPOKES][STEPS];
    private static final Vec3[][] FLOOR = new Vec3[SPOKES][STEPS];
    private static long looked = -1;
    private static int turnOf;
    private static double out(int step) { return step * 2.52; }

    /** Looks along a few more spokes: down onto the ground, and back to the light. */
    private static void look(Canvas c, Vec3 light, Vec3 middle, boolean fresh) {
        long now = c.level.getGameTime();
        var him = net.minecraft.client.Minecraft.getInstance().player;
        if (him == null || now == looked && !fresh) return;
        looked = now;
        int n = fresh ? SPOKES : SPOKES / 8;
        for (int i = 0; i < n; i++) {
            int spoke = turnOf = (turnOf + 1) % SPOKES;
            double a = spoke * Math.PI * 2 / SPOKES;
            for (int s = 0; s < STEPS; s++) {
                double x = light.x + Math.cos(a) * out(s), z = light.z + Math.sin(a) * out(s);
                var down = c.level.clip(new ClipContext(new Vec3(x, middle.y + 2.2, z), new Vec3(x, middle.y - 6, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, him));
                Vec3 at = down.getType() == HitResult.Type.MISS ? new Vec3(x, middle.y, z) : down.getLocation();
                FLOOR[spoke][s] = at.add(0, .06, 0);
                // As the server asks it: someone standing there is seen if their middle or their eyes are.
                boolean seen = false;
                for (double up : new double[] {.9, 1.62}) seen |= c.level.clip(new ClipContext(light, at.add(0, up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, him)).getType() == HitResult.Type.MISS;
                SEEN[spoke][s] = down.getType() != HitResult.Type.MISS && seen ? 1 : 0;
            }
        }
    }

    /**
     * Every way he has seen this end, held over the middle: a black sun with the light getting out round it. Its light falls on
     * everything it can see and not on what it can't, so where the ground stays dark behind a fallen stone is where to stand.
     */
    private static void endings(Canvas c, Active a, float t) {
        Vec3 at = a.origin().add(0, 1.6, 0), middle = new Vec3(at.x, a.target().y, at.z);
        float charge = InheritanceGeometry.ENDINGS, k = clamp(t / charge, 0, 1), blast = t - charge;
        if (c.solid()) { look(c, a.origin().add(0, .42, 0), middle, t < 1.5F); return; }
        if (blast < 0) {
            float r = .3F + 2 * Beats.ease(Beats.Ease.SMOOTH, clamp(t / (charge * .8F), 0, 1)), draw = smooth(charge - 10, charge, t);
            r *= 1 - .45F * draw;
            float hum = 1 + .05F * sin(t * (.4F + k));
            Radiance.eclipse(c, at, null, r * hum, 1, t * .013F, .5F + .5F * k, VIOLET, .37F);
            Radiance.corona(c, at, null, r * hum, r * (1.55F + .5F * k), VIOLET, .16F + .12F * k, 3, smooth(0, 20, t), .61F);
            light(c, .10F + .34F * k + .30F * draw, 0, 36, t);
            // Things that have not happened yet come in to it from all round: threads, drawn faster as it fills.
            for (int i = 0; i < (minimal() ? 7 : 16); i++) {
                float own = (t * (.012F + .012F * k) + hash(91, i)) % 1, ang = i * 2.399F, lift = (hash(92, i) - .35F) * 9, d = 15 * (1 - own) * (1 - own * .3F);
                Vec3 p = at.add(cos(ang + own * 1.6F) * d, lift * (1 - own), sin(ang + own * 1.6F) * d), q = at.add(cos(ang + own * 1.6F + .16F) * d * .84, lift * (1 - own) * .84, sin(ang + own * 1.6F + .16F) * d * .84), m = p.lerp(q, .5);
                float al = sin(own * PI) * .8F * smooth(0, 12, t);
                Radiance.plasma(c, new Vec3[] {p, m, q}, new float[] {.02F, .1F, .15F}, new float[] {0, al, al}, i % 3 == 0 ? PAST : i % 3 == 1 ? FLAME : VIOLET, .2F, .6F, i * .13F);
            }
        } else {
            // It lets go of all of them at once: one front of light, out over the island, that stops at every stone.
            float open = easeOut(blast / 9), fade = 1 - smooth(8, 26, blast);
            float left = 1.3F * (1 - open);
            // The black of it falls in on itself, and what it held goes out from it in shells, each a little after the last.
            if (left > .05F) Radiance.eclipse(c, at, null, left, 1 - open, t * .05F, 1, VIOLET, .37F);
            Radiance.glow(c, at, 3.4F - 1.6F * open, HOT, fade, .9F, .5F, .2F);
            for (int i = 0; i < 3; i++) {
                float own = blast - i * 2.6F, go = easeOut(own / 13);
                if (own <= 0 || go >= 1) continue;
                Refraction.halo(c, at, 2 + 34 * go, 3.4F - i * .7F, (1 - go) * .95F, .5F, .3F, 1 - go);
            }
            // Streaks of it, thrown out and down, each with its own way and its own length.
            for (int i = 0; i < (minimal() ? 14 : 40); i++) {
                float own = blast - 3 * hash(61, i), go = own / (9 + 7 * hash(62, i));
                if (go <= 0 || go >= 1) continue;
                float ang = i * 2.399F, dip = -.55F + 1.1F * hash(63, i), far = 9 + 25 * hash(64, i), e0 = easeOut(go), e1 = easeOut(Math.max(0, go - .22F));
                Vec3 dir = new Vec3(cos(ang) * Math.sqrt(1 - dip * dip), dip, sin(ang) * Math.sqrt(1 - dip * dip)), p = at.add(dir.scale(far * e1)), q = at.add(dir.scale(far * e0));
                Radiance.plasma(c, new Vec3[] {p, p.lerp(q, .5), q}, new float[] {.03F, .16F, .05F}, new float[] {0, 1 - go, .8F * (1 - go)}, i % 3 == 0 ? FLAME : VIOLET, .12F, .8F, i * .11F);
            }
            light(c, .85F * fade, 40 * open - 12, 40 * open, t);
            Radiance.lamp(c, at, 44, FLAME, .9F * fade, true, 0, .3F);
        }
    }

    /** The light on the ground, only where the look said it falls, between {@code from} and {@code to} blocks out. */
    private static void light(Canvas c, float a, float from, float to, float t) {
        if (c.solid() || a <= .01F) return;
        // It stains the pale ground first and lights it after: light alone on end stone is only white.
        boolean stain = c.soft();
        float[] of = stain ? STAIN : DEEP;
        a *= stain ? .85F : .5F;
        for (int i = 0; i < SPOKES; i++) {
            int j = (i + 1) % SPOKES;
            for (int s = 0; s < STEPS - 1; s++) {
                Vec3 p00 = FLOOR[i][s], p01 = FLOOR[i][s + 1], p10 = FLOOR[j][s], p11 = FLOOR[j][s + 1];
                if (p00 == null || p01 == null || p10 == null || p11 == null || SEEN[i][s] + SEEN[i][s + 1] + SEEN[j][s] + SEEN[j][s + 1] <= 0) continue;
                if (Math.abs(p00.y - p11.y) > 2.5) continue;
                float a00 = lit(i, s, a, from, to, t), a01 = lit(i, s + 1, a, from, to, t), a10 = lit(j, s, a, from, to, t), a11 = lit(j, s + 1, a, from, to, t);
                c.tri(p00, p01, p11, of, a00, a01, a11);
                c.tri(p00, p11, p10, of, a00, a11, a10);
            }
        }
    }
    private static float lit(int spoke, int step, float a, float from, float to, float t) {
        // One light, not spokes of it: it swells outward from the middle, a slow wave every couple of seconds.
        float r = (float) out(step), swell = .82F + .18F * sin(r * .32F - t * .16F);
        return SEEN[spoke][step] * a * swell * smooth(from - 6, from + 2, r) * (1 - smooth(to - 7, to, r));
    }

    // =====================================================================================================
    // What he took from other people: the hand that moves things, and lightning
    // =====================================================================================================

    private static List<net.minecraft.world.entity.projectile.Projectile> hanging(Canvas c, Vec3 palm) {
        return c.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, new net.minecraft.world.phys.AABB(palm, palm).inflate(9),
                com.jayptucker.heroesevolved.client.ClientProjectileTime::stopped);
    }

    /** What he has caught, hanging off his palm: the air dented round each of them, and a thread from each to a finger. */
    private static void caught(Canvas c, Active a, float t) {
        for (Active go : SetPieceClient.running(Piece.INHERIT_SEND)) if (go.entity() == a.entity() && go.start() > a.start() && c.time() - go.start() > InheritanceGeometry.AIMS + 3) return;
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 claw = Dragonskin.drawn(body.getId(), Point.RIGHT_CLAW), palm = Dragonskin.drawn(body.getId(), Point.RIGHT_WRIST);
        if (claw == null || palm == null) return;
        Vec3 out = norm(claw.subtract(palm));
        float on = smooth(0, 4, t), hum = .5F + .5F * sin(t * .35F);
        var held = hanging(c, claw);
        // The air in front of his hand is a thing he is holding: it bulges, and shivers when something strikes it.
        Refraction.halo(c, claw.add(out.scale(.7)), .62F + .04F * hum, .34F, .5F * on, .14F, .1F, on);
        Radiance.glow(c, claw.add(out.scale(.15)), .26F + .04F * hum, VIOLET, .75F * on, .7F, .5F, .2F);
        int i = 0;
        for (var shot : held) {
            Vec3 at = shot.getPosition(c.partial()).add(0, shot.getBbHeight() * .5, 0), way = com.jayptucker.heroesevolved.client.ClientProjectileTime.direction(shot);
            float age = shot.tickCount + c.partial(), fresh = clamp(1 - (t - i * .9F) / 10, 0, 1), seed = shot.getId() * .137F;
            if (com.jayptucker.heroesevolved.weapons.PowerWeapons.isBullet(shot)) slug(c, at, way, 1);
            // Rings of dented air it drove up in front of it when it stopped, still standing there.
            Refraction.band(c, at.add(way.scale(.1)), way, .07F + .05F * fresh, .2F + .14F * fresh, .3F, .7F, .4F, .3F, on);
            if (c.glow()) c.glow(at, .16F, VIOLET, .35F * on);
            Vec3[] l = new Vec3[8]; float[] w = new float[8], al = new float[8];
            for (int j = 0; j < 8; j++) {
                float u = j / 7F;
                l[j] = claw.lerp(at, u).add(0, -.1 * sin(u * PI) + .025 * sin(u * 9 + age * .5F), 0);
                w[j] = .035F * (1 - .5F * u); al[j] = on * (.5F + .4F * sin((u * 2 - age * .08F) * TWO_PI));
            }
            Radiance.plasma(c, l, w, al, VIOLET, .2F, .6F, seed);
            if (++i >= 16) break;
        }
    }

    /** A bullet the size it feels when it is coming back at you: brass and a dark nose. */
    private static void slug(Canvas c, Vec3 at, Vec3 way, float size) {
        if (!c.solid()) return;
        float yaw = (float) Math.atan2(way.z, way.x), pitch = (float) Math.asin(clamp((float) way.y, -1, 1));
        c.box(at.subtract(way.scale(.05 * size)), .085F * size, .042F * size, .042F * size, yaw, 0, pitch, BRASS, 1);
        c.box(at.add(way.scale(.065 * size)), .045F * size, .03F * size, .03F * size, yaw, 0, pitch, LEAD, 1);
        c.box(at.add(way.scale(.12 * size)), .02F * size, .017F * size, .017F * size, yaw, 0, pitch, LEAD, 1);
    }

    /** They turn round to face whoever shot them; and at tick AIMS they go, one after another, down the lane he showed. */
    private static void sent(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), way = norm(to.subtract(from));
        double length = to.distanceTo(from) - InheritanceGeometry.SHOT_PAST;
        int n = Math.max(1, a.seed());
        float aims = InheritanceGeometry.AIMS, k = clamp(t / aims, 0, 1);
        if (t < aims) {
            // A thread of dented air down the middle of the lane, drawn tight, running faster as he makes up his mind.
            Vec3[] l = line(from, from.add(way.scale(length)), 18);
            float[] w = new float[19], al = new float[19];
            for (int i = 0; i < 19; i++) { float u = i / 18F; w[i] = .05F + .05F * k; al[i] = smooth(u - .05F, u + .1F, k * 1.7F) * (.25F + .75F * Math.max(0, sin((u * 5 - t * (.10F + .12F * k)) * TWO_PI))) * .8F; }
            Radiance.plasma(c, l, w, al, VIOLET, .1F, .6F, seedOf(to));
            return;
        }
        float own = t - aims;
        int seed = (int) (from.x * 41 + from.z * 23);
        if (own < 7) {
            float q = easeOut(own / 7);
            Refraction.band(c, from.add(way.scale(.3 + q * 1.6)), way, .3F + 1.1F * q, .7F + 1.7F * q, .8F, 1 - q, .5F, .3F, 1 - q);
            sparks(c, from, way, own, 9, 14, .7F, VIOLET, seed);
        }
        for (int i = 0; i < Math.min(n, 16); i++) {
            float go = own - i / 2;
            double at = go * InheritanceGeometry.SHOT_SPEED;
            if (go <= 0 || at > length + 9) continue;
            Vec3 side = scatter(way, seed, i, 1).scale(.3), head = from.add(side).lerp(from.add(way.scale(length)).add(side.scale(.6)), at / Math.max(1, length)), tail = head.subtract(way.scale(Math.min(at, 3.4)));
            Refraction.streak(c, tail, head, .05F, .3F, .9F, .4F, .25F, 1);
            Radiance.plasma(c, new Vec3[] {tail, tail.lerp(head, .6), head}, new float[] {.01F, .05F, .08F}, new float[] {0, .6F, 1}, VIOLET, .05F, .9F, i * .1F);
        }
    }

    /** A piece of the island coming up out of it, hanging over his shoulder, and drawn back just before he throws it. */
    private static void rock(Canvas c, Active a, float t) {
        int i = a.seed() & 7, n = a.seed() >> 3 & 7, leaves = InheritanceGeometry.hurled(i, n);
        if (t >= leaves) return;
        for (Active gone : SetPieceClient.running(Piece.INHERIT_ROCK_THROWN)) if ((gone.seed() & 0xFFFFF) == a.seed() && gone.start() > a.start()) return;
        Vec3 from = a.origin(), at = InheritanceGeometry.risen(from, a.target(), t, i), him = a.at(c);
        float back = Beats.ease(Beats.Ease.SMOOTH, clamp((t - leaves + 9) / 8, 0, 1)), r = .74F;
        at = at.add(flatWay(at.subtract(him)).scale(.75 * back)).add(0, .3 * back, 0);
        boulder(c, at, t * .03F + i * 1.9F + back * .8F, .25F + .14F * sin(t * .07F + i), r, a.seed());
        // The hole it left, and what it shed on its way up.
        float own = t - i * 2;
        if (own > 0) {
            Radiance.rift(c, from, 1.15F, 0, own < 6 ? own / 6 : 1 + (own - 6) / 60, VIOLET, 1 - smooth(40, 66, own), seedOf(from));
            dust(c, from, .3F, 1.7F, own, 22, 7, .6F, .42F, DUST, a.seed());
            rocks(c, from, Vec3.ZERO, own, 30, 6, .9F, .3F, .17F, a.seed(), STONE);
        }
        if (c.solid()) for (int j = 0; j < 5; j++) {
            float fall = (t + j * 5.1F) % 26;
            c.block(STONE, at.add(cos(j * 2.4F) * r * .8, -r * .6 - fall * fall * .02, sin(j * 2.4F) * r * .8), .07F, .07F, .07F, fall * .2F, fall * .15F, 0);
        }
        // What holds it: the air pressed in round it, and a thread down to his hand.
        float on = smooth(3, 10, own);
        Refraction.halo(c, at, r * 1.45F, .35F, .4F * on + .3F * back, .14F, .1F, on);
        Entity body = a.bound(c);
        Vec3 h = body == null ? null : Dragonskin.drawn(body.getId(), i % 2 == 0 ? Point.RIGHT_CLAW : Point.LEFT_CLAW);
        if (h != null) {
            Vec3[] l = new Vec3[9]; float[] w = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) { float u = j / 8F; l[j] = h.lerp(at, u).add(0, -sin(u * PI) * .35, 0); w[j] = .035F + .04F * u + .05F * back * u; al[j] = (.4F + .5F * back) * on; }
            Radiance.plasma(c, l, w, al, VIOLET, .3F, .5F, i * .17F);
        }
    }
    private static void boulder(Canvas c, Vec3 at, float yaw, float tip, float r, int seed) { chunk(c, at, yaw, tip, r, seed, STONE, STONE); }

    /** One of them on its way: at someone (and what it does to the ground there), or, turned, back into him. */
    private static void thrown(Canvas c, Active a, float t) {
        boolean back = (a.seed() >> 20 & 1) != 0;
        int seed = a.seed() & 0xFFFFF;
        float fly = back ? InheritanceGeometry.RETURNS : InheritanceGeometry.HURL_FLIES;
        Vec3 from = a.origin(), to = back && a.bound(c) != null ? a.bound(c).getPosition(c.partial()).add(0, 1.2, 0) : a.target();
        float[] tint = back ? SEAL : VIOLET;
        if (t < fly) {
            float k = back ? (t / fly) * (t / fly) : t / fly, before = Math.max(0, k - .3F);
            Vec3 at = from.lerp(to, k), then = from.lerp(to, before);
            boulder(c, at, t * .35F + seed, t * .5F, .74F, seed);
            Refraction.streak(c, then, at, .3F, 1.5F, .8F, .35F, .15F, 1);
            Radiance.plasma(c, new Vec3[] {then, then.lerp(at, .55), at}, new float[] {.08F, .4F, .55F}, new float[] {0, .35F, .6F}, tint, .35F, .5F, seed * .07F);
            dust(c, then, .1F, .5F, t % 4, 4, 3, .4F, .3F, DUST, seed + (int) (t / 4));
        } else if (back) {
            float own = t - fly;
            rocks(c, to.add(0, -.9, 0), norm(to.subtract(from)), own, 20, 10, 1.1F, .42F, .2F, seed, STONE);
            sparks(c, to, to.subtract(from), own, 13, 18, .6F, VIOLET, seed);
            dust(c, to.add(0, -1, 0), .4F, 2.4F, own, 18, 8, .7F, .4F, DUST, seed);
        } else impact(c, to, a.scale(), t - fly, 32, VIOLET, seed, .7F);
    }

    /**
     * Lightning feeling its way from his claw down to whoever is wearing something charged; then the stroke, and the charge
     * running back up it into him in pulses.
     */
    private static void siphon(Canvas c, Active a, float t) {
        Entity body = a.bound(c), wearer = a.seed() < 0 ? null : c.level.getEntity(a.seed());
        Vec3 h = body == null ? null : Dragonskin.drawn(body.getId(), Point.LEFT_CLAW), claw = h == null ? a.target() : h, mark = a.origin();
        boolean stood = wearer != null && wearer.distanceToSqr(mark) < 9 && Math.hypot(wearer.getX() - mark.x, wearer.getZ() - mark.z) <= InheritanceGeometry.SIPHON_MARK + .2;
        Vec3 chest = wearer == null ? mark.add(0, 1, 0) : wearer.getPosition(c.partial()).add(0, 1.1, 0);
        float up = InheritanceGeometry.SIPHON, own = t - up;
        int seed = (int) (mark.x * 13 + mark.z * 31), tick = (int) c.tick();
        if (own < 0) {
            float k = clamp(t / up, 0, 1);
            Vec3[] path = ElectroArt.channel(claw, mark.add(0, .1, 0), seed + tick / 5, 1.3F);
            ElectroArt.leader(c, path, .15F + .8F * k, .05F, .35F + .45F * k, seed + tick / 5, 2);
            ElectroArt.knot(c, claw, .14F + .2F * k, t, .5F + .5F * k, seed);
            // His own arm lit by it, and small feelers up out of the marked ground, each a different height, answering.
            Radiance.lamp(c, claw, 4 + 4 * k, CURRENT, (.4F + .6F * k) * (.75F + .25F * hash(tick, 3)), false, 0, .2F);
            for (int i = 0; i < 3 + (int) (4 * k); i++) {
                int s = seed + i * 17 + tick / 3;
                float ang = hash(s, 1) * TWO_PI, r = (float) InheritanceGeometry.SIPHON_MARK * Mth.sqrt(hash(s, 2));
                Vec3 foot = mark.add(cos(ang) * r, .03, sin(ang) * r);
                ElectroArt.stroke(c, ElectroArt.channel(foot, foot.add((hash(s, 3) - .5) * .4, (.25 + .9 * hash(s, 4)) * k + .12, (hash(s, 5) - .5) * .4), s, 1.6F), .022F, .7F * k);
            }
            // Static crawling over the suit it is after.
            if (wearer != null && (stood || k < .5F)) crawl(c, chest, .42F, .85F, 2 + (int) (4 * k), .4F + .5F * k, seed + tick / 2);
            return;
        }
        Vec3 end = stood || own > 3 && wearer != null && wearer.distanceToSqr(mark) < 16 ? chest : mark.add(0, .1, 0);
        ElectroArt.bolt(c, end, claw, own, .13F, 1, seed, 0, 2, 4, false);
        ElectroArt.contact(c, end, claw.subtract(end), 1.5F, own, 1, seed);
        if (own < 5) Radiance.lamp(c, end.lerp(claw, .5), 13, CURRENT, 1 - own / 5, true, 0, .1F);
        // The charge going up the channel into him: beads of it, one behind another.
        Vec3[] path = ElectroArt.channel(end, claw, seed, 1);
        float runs = InheritanceGeometry.SIPHON_RUNS;
        if (own < runs) {
            float fade = 1 - smooth(runs - 5, runs, own);
            for (int i = 0; i < 5; i++) {
                float u = own * .13F - i * .22F;
                if (u <= 0 || u >= 1) continue;
                float at = u * (path.length - 1);
                int j = Math.min(path.length - 2, (int) at);
                Vec3 p = path[j].lerp(path[j + 1], at - j);
                Radiance.glow(c, p, .24F, CURRENT, fade, .9F, .4F, i * .2F);
            }
            ElectroArt.knot(c, claw, .3F + .1F * sin(own), t, fade, seed + 5);
            if (stood) crawl(c, chest, .45F, .9F, 5, fade, seed + tick);
        }
    }

    /** Short arcs skinning a body: each from one spot on it to another near by, struck again every tick or two. */
    static void crawl(Canvas c, Vec3 at, float wide, float half, int n, float alpha, int seed) {
        for (int i = 0; i < n; i++) {
            int s = seed * 7 + i * 13;
            float a0 = hash(s, 1) * TWO_PI, a1 = a0 + .7F + hash(s, 2), y0 = (hash(s, 3) * 2 - 1) * half, y1 = clamp(y0 + (hash(s, 4) - .5F) * .7F, -half, half);
            ElectroArt.stroke(c, ElectroArt.channel(at.add(cos(a0) * wide, y0, sin(a0) * wide), at.add(cos(a1) * wide, y1, sin(a1) * wide), s, 1.8F), .02F, alpha);
        }
    }

    /** What he took, on him: his talons spitting, and now and then an arc from hand to horn or down to the ground. */
    private static void charged(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        // (With what he took from them before the fight still in him, this is lost in that: FreeEnergyArt.)
        if (body instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity him && him.supercharged()) return;
        spitting(c, body, smooth(0, 5, t) * smooth(0, 24, InheritanceGeometry.SIPHON_KEEPS - t), t);
    }

    /** The current on him, {@code on} of it: from his hands to his arms, his chest and the ground. */
    static void spitting(Canvas c, Entity body, float on, float t) {
        int tick = (int) c.tick();
        Vec3 chest = Dragonskin.drawn(body.getId(), Point.CHEST);
        for (int s = 0; s < 2; s++) {
            Vec3 claw = Dragonskin.drawn(body.getId(), s == 0 ? Point.RIGHT_CLAW : Point.LEFT_CLAW), wrist = Dragonskin.drawn(body.getId(), s == 0 ? Point.RIGHT_WRIST : Point.LEFT_WRIST);
            if (claw == null || wrist == null) continue;
            int seed = tick / 2 * 5 + s * 31;
            ElectroArt.knot(c, claw, .17F, t, .75F * on, seed);
            ElectroArt.stroke(c, ElectroArt.channel(claw, wrist, seed, 2.2F), .022F, .8F * on);
            if (chest != null && hash(tick / 3, s) > .55F) ElectroArt.stroke(c, ElectroArt.channel(wrist, chest, seed + 3, 1.6F), .02F, .7F * on);
            if (hash(tick / 4, s + 9) > .72F) ElectroArt.stroke(c, ElectroArt.channel(claw, new Vec3(claw.x + hash(seed, 5) - .5, body.getY() + .04, claw.z + hash(seed, 6) - .5), seed + 7, 1.4F), .024F, .8F * on);
        }
        if (chest != null) Radiance.lamp(c, chest, 5, CURRENT, (.35F + .25F * hash(tick, 1)) * on, false, 0, .3F);
    }
}
