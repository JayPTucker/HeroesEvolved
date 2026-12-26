package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.keeper.KeeperPose.Ease;
import com.jayptucker.heroesevolved.keeper.KeeperPose.Keys;

import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/**
 * How the keeper moves: his body at any tick of anything he does. The keys are the sketches' own (tools/effect-sketches/keeper.js).
 * He never hurries. What is quick about him is only ever what comes out of the light.
 */
public final class KeeperMotion {
    private KeeperMotion() {}

    /**
     * What he is doing at one moment.
     *
     * @param age    ticks into {@code act}, as it was designed
     * @param holds  whether the lens is in his arm
     * @param walked how far he has gone on his feet, in blocks, and {@code pace} how much of a walk it is now, 0 to 1
     * @param turn   how far to his right whatever he has just seen is, in radians, and {@code found} how sure of it he is, 0 to 1
     * @param clock  his own ticks, for all that never stops
     */
    public record Show(KeeperAct act, double age, int part, boolean holds, double walked, double pace, double turn, double found, double clock) {}

    public static KeeperPose pose(Show s) {
        double t = s.age;
        KeeperPose at = s.holds ? KeeperPose.holding() : KeeperPose.rest();
        KeeperPose p = switch (s.act) {
            case WALK -> s.part == 3 ? hunts(at) : taps(at, s);
            case FEEL -> feels(at, s.clock);
            case REACH -> reach(at).pose(t);
            case CAUGHT -> mix(reach(at).pose(REACH_LANDS), at, smooth(CAUGHT - 12, CAUGHT, t));
            case MISSED -> missed(reach(at).pose(REACH_LANDS), at, t);
            case GROPE -> gropes(at, t);
            case ROUND -> round(at, t);
            case HOME -> at.left(1.4, 2.5, -.4).open(1).look(0, 0);
            case PULL -> Keys.from(at).at(12, k -> k.right(1.75, 2, .35).pole(1, -.05, 0).grip(2.3).chest(.4, 2.7, .1)).pose(t).has(t > 6 ? 1 : 0);
            case STAMP -> stamp(at).pose(t);
            case FACE -> face(at, t);
            case TAKES -> takes(t);
            case BURN -> burn(at).pose(t);
            case TURNS -> at.pole(.8, -.7, .4);
            case SWING -> swing(at).pose(t);
            case SNUFF -> Keys.from(at).at(16, k -> k.right(.9, 2.3, -.1).has(1).chest(.3, 2.75, 0)).at(26, k -> k.right(.85, 2.05, -.25).head(.6, 3.05, 0).look(0, .5))
                    .at(44, k -> k.right(.95, 1.75, .75).left(.3, 1.3, -.65).has(0).look(0, .1).head(.55, 3.2, 0)).pose(t);
            case STRIKE -> strike(at).pose(t);
            case BLIND -> blind(at, t, s.clock);
            case DOWN -> down(t);
        };
        if (s.pace > 0) paces(p, s.walked, s.pace);
        // His head comes round to whatever the light has on it, and lifts.
        if (s.found > 0 && s.act != KeeperAct.DOWN) p.add(KeeperPose.LOOK, s.turn * s.found).add(KeeperPose.LOOK + 1, -.14 * s.found).add(KeeperPose.HEAD + 1, .12 * s.found);
        double breath = Math.sin(s.clock * .07) * (1 - p.gone());
        return p.add(KeeperPose.CHEST + 1, .02 * breath).add(KeeperPose.HEAD + 1, .03 * breath).add(KeeperPose.LOOK, .05 * Math.sin(s.clock * .045) * (1 - p.gone()));
    }
    private static KeeperPose mix(KeeperPose a, KeeperPose b, double k) { return KeeperPose.mix(a, b, k); }

    /** Long slow steps: a foot stays where it is put until it is lifted. */
    private static void paces(KeeperPose p, double walked, double go) {
        double s = Math.sin(walked * STEPS), q = Math.cos(walked * STEPS);
        p.add(KeeperPose.FOOT_R, .55 * s * go).add(KeeperPose.FOOT_R + 1, Math.max(0, .22 * q) * go).add(KeeperPose.FOOT_L, -.55 * s * go).add(KeeperPose.FOOT_L + 1, Math.max(0, -.22 * q) * go);
        p.add(KeeperPose.HIP + 1, -.06 * Math.abs(s) * go).add(KeeperPose.CHEST + 1, -.05 * Math.abs(s) * go).add(KeeperPose.HEAD + 1, -.04 * Math.abs(s) * go).add(KeeperPose.SWAY, .35 * go);
    }
    /** How far round one of his steps a block is. */
    static final double STEPS = 1.8;

    /** The pole goes before him, a tap to the left and a tap to the right, one for each step. */
    private static KeeperPose taps(KeeperPose p, Show s) { return p.pole(.62, -1, .1 + .42 * Math.sin(s.walked * STEPS) * s.pace); }
    /** After the only thing he can see: bent, the pole out ahead of him. */
    private static KeeperPose hunts(KeeperPose p) { return p.pole(.9, -.5, .2).chest(.32, 2.68, 0).head(.75, 3.02, 0).look(0, .1).left(.7, 1.5, -.75).open(1); }
    /** Nothing to see by: he stands, and feels about him with everything he has. */
    private static KeeperPose feels(KeeperPose p, double t) {
        return p.pole(1, -.62, .75 * Math.sin(t * .13)).look(.8 * Math.sin(t * .08), .3).left(.95, 1.8 + .2 * Math.sin(t * .1), -.5 - .3 * Math.sin(t * .07)).open(1);
    }
    private static Keys reach(KeeperPose at) {
        return Keys.from(at).at(4, k -> k.look(0, .05).head(.5, 3.4, 0)).at(16, k -> k.right(1.35, 2.75, .45).chest(.35, 2.75, .1).has(1)).holds(34)
                .at(37, k -> k.right(.9, 3.4, .5).chest(.05, 2.85, 0)).at(REACH_LANDS, Ease.HIT, k -> k.right(1.75, 1.7, .2).chest(.75, 2.5, 0).head(1.1, 2.8, 0).hip(.15, 1.6, 0).footR(.7, 0, .3));
    }
    /** Up to the shoulder in it, and pulling. */
    private static KeeperPose missed(KeeperPose in, KeeperPose at, double t) {
        KeeperPose p = mix(in, at, smooth(MISSED - 12, MISSED, t));
        double pulls = Math.sin(t * .9) * (1 - smooth(MISSED - 14, MISSED - 6, t));
        return p.add(KeeperPose.CHEST, -.08 * pulls).add(KeeperPose.HIP, -.05 * pulls).add(KeeperPose.HAND_R, .05 * pulls).look(.3 * pulls, .3);
    }
    private static KeeperPose gropes(KeeperPose at, double t) {
        double k = smooth(0, 5, t) * (1 - smooth(32, 40, t)), side = Math.sin(t * .24);
        return mix(at, at.copy().right(1.4, 1.8, .2 + .6 * side).look(.6 * side, .3).pole(.7, -.8, .5 * side).left(.9, 1.9, -.6), k);
    }
    /** He hooks his pole into the brass of the lamp and leans, and the lamp takes it round. */
    private static KeeperPose round(KeeperPose at, double t) {
        return Keys.from(at).at(16, k -> k.right(1.5, .9, .2).left(1.3, .9, -.3).chest(.75, 2.25, 0).hip(0, 1.5, 0).head(1.15, 2.5, 0).footR(.5, 0, .4).footL(-.8, 0, -.3).has(1)).holds(154)
                .at(164, k -> k.chest(1, 2, .1).head(1.4, 2.1, .1).look(0, .5).right(1.3, .7, .5).left(.9, .5, -.6)).holds(174).at(ROUND_ENDS, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length)).pose(t);
    }
    /** At his feet: the pole comes across, and his boot down. */
    private static Keys stamp(KeeperPose at) {
        return Keys.from(at.copy().right(1.75, 2, .35).pole(1, -.05, 0).grip(2.3).has(1)).at(8, k -> k.right(.2, 2.2, .8).chest(0, 2.8, .1))
                .at(26, k -> k.right(.8, 1.6, .9).pole(.2, -1, .2).grip(.9).has(0).footR(.7, 1.15, .25)).at(STAMPS, Ease.HIT, k -> k.footR(.95, .1, .2).chest(.4, 2.65, 0).hip(.2, 1.6, 0)).holds(52)
                .at(STAMPS + 30, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length));
    }
    /** He is looking at himself. His hand goes up to its face, and it is his. */
    private static KeeperPose face(KeeperPose at, double t) {
        KeeperPose p = Keys.from(at).at(10, Ease.OUT, k -> k.look(0, .02).head(.42, 3.42, 0).chest(.05, 2.9, 0).pole(.2, -1, .3)).holds(24).at(42, k -> k.left(.92, 3.3, -.1).open(.2).head(.4, 3.3, 0))
                .at(74, k -> k.look(.12, .05)).holds(LOOKS_AT_HIMSELF - 16).at(LOOKS_AT_HIMSELF - 10, k -> k.right(.2, 3.6, .9).chest(-.1, 2.85, .1).pole(.4, 1, .2).left(.6, 2, -.7))
                .at(LOOKS_AT_HIMSELF - 6, Ease.HIT, k -> k.right(1.7, 1.9, .4).chest(.6, 2.6, 0).pole(1, -.2, 0)).at(LOOKS_AT_HIMSELF, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length)).pose(t);
        double shakes = smooth(30, 60, t) * (1 - smooth(LOOKS_AT_HIMSELF - 20, LOOKS_AT_HIMSELF - 12, t));
        return p.add(KeeperPose.HAND_L, .015 * Math.sin(t * 1.7) * shakes).add(KeeperPose.HEAD + 2, .012 * Math.sin(t * 1.3) * shakes);
    }
    /** Both arms round it, up, and into the crook of his arm. */
    private static KeeperPose takes(double t) {
        KeeperPose holds = KeeperPose.holding();
        return Keys.from(KeeperPose.rest().pole(.6, -1, 0)).holds(34)
                .at(GRIPS + 4, k -> k.right(1.75, 2.5, .75).left(1.75, 2.5, -.75).chest(.5, 2.7, 0).head(.75, 3.3, 0).has(1)).holds(LIFTS - 6)
                .at(LIFTS + 12, k -> k.right(1.4, 3.5, .5).left(1.4, 3.5, -.5).chest(.1, 2.9, 0).head(.35, 3.45, 0).look(0, -.2))
                .at(LIFTS + 30, k -> k.right(1.05, 2, .2).left(1, 1.72, -.12).chest(-.05, 2.75, 0).head(.25, 3.3, 0).look(0, .1)).at(TAKEN, k -> System.arraycopy(holds.is, 0, k.is, 0, holds.is.length)).pose(t);
    }
    private static Keys burn(KeeperPose at) {
        return Keys.from(at).at(20, k -> k.left(1.15, 2.1, -.2).right(1.05, 2.35, .3).chest(.35, 2.7, 0).head(.6, 3.25, 0).has(1)).holds(BURN_STOPS).at(BURN_STOPS + 14, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length));
    }
    private static Keys swing(KeeperPose at) {
        return Keys.from(at).at(SWING_LANDS - 4, k -> k.right(-.2, 1.7, 1.2).pole(-.6, -.1, 1).grip(.5).chest(.1, 2.6, .15).hip(0, 1.6, 0).look(.5, .2)).at(SWING_LANDS, Ease.LINE, k -> k.right(1, 1.4, .8).pole(.6, -.12, 1))
                .at(SWING_LANDS + 6, Ease.LINE, k -> k.right(1.2, 1.4, -.1).pole(1, -.12, -.2)).at(SWING_LANDS + 12, Ease.OUT, k -> k.right(.6, 1.4, -.7).pole(.1, -.12, -1).chest(.25, 2.62, -.1)).holds(34)
                .at(44, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length));
    }
    private static Keys strike(KeeperPose at) {
        return Keys.from(at).at(STRIKE_LANDS - 5, k -> k.right(.1, 3.5, .5).left(.3, 3.2, -.1).pole(-.5, .8, 0).grip(.6).chest(-.15, 2.85, 0).head(.2, 3.35, 0).hip(-.1, 1.75, 0))
                .at(STRIKE_LANDS, Ease.HIT, k -> k.right(1.5, 1.35, .2).left(1.25, 1.55, .1).pole(1, -.32, 0).chest(.75, 2.45, 0).head(1.05, 2.75, 0).hip(.15, 1.55, 0).footR(.75, 0, .3)).holds(STRIKE_LANDS + 14)
                .at(54, k -> System.arraycopy(at.is, 0, k.is, 0, at.is.length));
    }
    private static KeeperPose blind(KeeperPose at, double t, double clock) {
        double k = smooth(0, 6, t) * (1 - smooth(BLIND - 12, BLIND, t));
        return mix(at, at.copy().left(.7, 3.3, .05).right(.5, 3, .5).chest(-.35, 2.65, .1 * Math.sin(clock * .3)).head(-.15, 3.05, 0).hip(-.2, 1.55, 0).pole(.1, -.4, 1).look(.2 * Math.sin(clock * .21), -.35).sway(-.4).open(.6), k);
    }

    /** When he has found the glass, sat down, looked, taken his hat off, and gone, in ticks of {@link KeeperAct#DOWN}. */
    public static final int GLASS = 34, SITS = 72, LOOKS = 148, HATS = 198, GOES = 232, ENDS = 330;

    /** He gets to the glass by feel, and sits down in front of it like somebody at the end of a shift. */
    private static KeeperPose down(double t) {
        KeeperPose p = Keys.from(KeeperPose.rest().left(1.25, 2.3, -.2).open(1).pole(.3, -1, .3).look(0, .2)).at(40, k -> k.left(1.35, 2.3, -.2)).holds(46)
                .at(SITS, k -> k.hip(-.15, .42, 0).chest(.02, 1.45, 0).head(.3, 1.9, 0).left(.75, .75, -.55).right(.7, .7, .6).footR(1.35, 0, .35).footL(1.2, 0, -.4).pole(.15, .25, 1).grip(2).open(0).look(0, .35)).holds(140)
                .at(164, k -> k.look(0, -.02).head(.3, 1.98, 0).chest(-.02, 1.5, 0)).holds(186).at(HATS, k -> k.left(.55, 2.34, -.42).open(.6)).at(HATS + 8, k -> k.left(.75, 2.5, -.5)).at(HATS + 28, k -> k.left(.75, .55, -.95).open(0)).pose(t);
        p.eye(smooth(LOOKS, LOOKS + 16, t));
        p.bare(smooth(HATS, HATS + 26, t)).hat(.75, .12, -1.15);
        double fades = smooth(GOES, GOES + 26, t);
        if (fades > 0) p.gone(fades).add(KeeperPose.HIP + 1, -.3 * fades).add(KeeperPose.CHEST + 1, -.75 * fades).add(KeeperPose.CHEST, .1 * fades);
        return p;
    }
}
