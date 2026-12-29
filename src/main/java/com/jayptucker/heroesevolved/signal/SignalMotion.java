package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.keeper.KeeperPose.Ease;
import com.jayptucker.heroesevolved.signal.SignalPose.Keys;

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * How the Signalman moves: his body at any tick of anything he does. The keys are the sketches' own (tools/effect-sketches/signalman.js). He is stiff and
 * exact, and never does anything his arm hasn't said first; what goes with the arm goes with a jolt, as a signal's does on its wire.
 */
public final class SignalMotion {
    private SignalMotion() {}

    /**
     * What he is doing at one moment.
     *
     * @param age    ticks into {@code act}, as it was designed, and {@code lasts} how long he is down, if it is that
     * @param says   what his arm says, {@code said} what it said before that, and {@code since} how many ticks ago it began to change
     * @param walked how far he has gone on his feet, in blocks, and {@code pace} how much of a walk it is now, 0 to 1
     * @param rust   how fast something has his arm half way, 0 to 1
     * @param clock  his own ticks, for all that never stops
     */
    public record Show(SignalAct act, double age, int lasts, int part, Aspect says, Aspect said, double since, double walked, double pace, double rust, double clock) {}

    public static SignalPose pose(Show s) {
        double t = s.age;
        SignalPose at = stands(s);
        SignalPose p = switch (s.act) {
            case WALK -> at;
            case TAP -> tap(at, t);
            case NECK -> neck(at).pose(t);
            case KNEE -> knee(at).pose(t);
            case OVER -> over(at).pose(t);
            case CLIPS -> clips(at).pose(t);
            case DOWN -> down(at, s).pose(t);
            case TAKES -> takes(at).pose(t);
            case CRACKS -> cracks(at).pose(t);
            case PROPS -> props(at, t);
            case KNEELS -> kneels(at, t);
            case LETS_GO -> letsGo(kneels(at, 40)).pose(t);
        };
        if (s.pace > 0 && (s.act == SignalAct.WALK || s.act == SignalAct.TAP)) paces(p, s.walked, s.pace);
        // In the last part it shakes, and what is under it shakes with it.
        if (s.part == 3 && s.act != SignalAct.LETS_GO && s.act != SignalAct.DOWN) {
            double held = s.act == SignalAct.PROPS || s.act == SignalAct.KNEELS ? .5 : 1;
            p.add(SignalPose.ARM, held * (.05 * Math.sin(s.clock * 1.3) + .035 * Math.sin(s.clock * 2.3))).add(SignalPose.CHEST, .012 * Math.sin(s.clock * 1.1));
        }
        double breath = Math.sin(s.clock * .08) * (s.act == SignalAct.DOWN ? .4 : 1);
        return p.add(SignalPose.CHEST + 1, .02 * breath).add(SignalPose.HEAD + 1, .025 * breath).add(SignalPose.LOOK, .04 * Math.sin(s.clock * .05));
    }

    /** On his feet, with his arm wherever it is on its way to. */
    private static SignalPose stands(Show s) {
        SignalPose p = SignalPose.rest().two(s.part == 2 && s.act != SignalAct.TAKES ? 1 : 0).has(s.part == 2 ? 0 : 1).crack(s.part == 3 ? .75 : 0);
        boolean red = s.says.any();
        double k = red ? smooth(0, GOES_UP + 4, s.since) : 0;
        // It comes up from behind him with a swing, goes past, and seats; it falls faster than it went up, and jolts.
        p.arm(goes(s.said.arm(), s.says.arm(), s.since)).other(goes(s.said.other(), s.says.other(), s.since));
        if (s.rust > 0) p.arm(p.arm() + (Math.min(p.arm(), -.52 + .02 * Math.sin(s.clock * .9)) - p.arm()) * s.rust);
        if (red) p.chest(.1 - .1 * k, 2.62 + .06 * k, 0).head(.34 - .06 * k, 3.14 + .08 * k, 0).look(0, .12 - .1 * k);
        else if (s.says == Aspect.CLEAR) { double j = smooth(GOES_DOWN - 2, GOES_DOWN, s.since) * (1 - smooth(GOES_DOWN, GOES_DOWN + 10, s.since)); p.add(SignalPose.CHEST + 1, -.07 * j).add(SignalPose.HEAD + 1, -.09 * j).add(SignalPose.HIP + 1, -.04 * j); }
        // Nothing to say, and time to: he goes along the line and listens to it.
        if (s.says == Aspect.NONE && s.part == 1 && s.act == SignalAct.WALK) {
            double on = smooth(10, 30, s.since);
            SignalPose taps = p.copy().hand(.8, 1.5, -.7).hammer(.55, -1, .55 * Math.sin(s.walked * STEPS + 1)).look(0, .42);
            p = SignalPose.mix(p, taps, on * s.pace);
        }
        return p;
    }
    private static double goes(double from, double to, double t) {
        if (from == to) return to;
        if (to == 0) return Ease.OUT.of(Math.min(1, Math.max(0, (t - 3) / (GOES_UP - 4)))) * (to + .1 - from) + from - .15 * smooth(0, 3, t) * (1 - smooth(3, 7, t)) - .1 * smooth(GOES_UP - 1, GOES_UP + 4, t);
        if (to == HANGS_AT) return from + (to - from) * smooth(0, 22, t);
        double up = .12 * smooth(0, 2, t);
        return from + up + (to - .1 - from - up) * Ease.HIT.of(Math.min(1, Math.max(0, (t - 1) / (GOES_DOWN - 1)))) + .1 * smooth(GOES_DOWN, GOES_DOWN + 6, t);
    }
    /** How far round one of his steps a block is. */
    static final double STEPS = 2;
    /** Short exact steps, like somebody pacing out sleepers. */
    private static void paces(SignalPose p, double walked, double go) {
        double s = Math.sin(walked * STEPS), q = Math.cos(walked * STEPS);
        p.add(SignalPose.FOOT_R, .5 * s * go).add(SignalPose.FOOT_R + 1, Math.max(0, .2 * q) * go).add(SignalPose.FOOT_L, -.5 * s * go).add(SignalPose.FOOT_L + 1, Math.max(0, -.2 * q) * go)
                .add(SignalPose.HIP + 1, -.05 * Math.abs(s) * go).add(SignalPose.CHEST + 1, -.05 * Math.abs(s) * go).add(SignalPose.HEAD + 1, -.04 * Math.abs(s) * go).add(SignalPose.SWAY, .35 * go);
    }

    /** Up over his shoulder in one hand, and down on the place. The arm goes on saying what it says. */
    private static SignalPose tap(SignalPose at, double t) {
        double up = smooth(0, 9, t), down = Ease.HIT.of(Math.clamp((t - 10) / (TAP_LANDS - 10), 0, 1)), back = smooth(TAP_LANDS + 4, TAP_ENDS, t);
        SignalPose high = at.copy().hand(.1, 3.5, -.7).hammer(-.7, .8, .1).grip(.25).add(SignalPose.CHEST, -.18).add(SignalPose.HEAD, -.1).add(SignalPose.FOOT_L, .3);
        SignalPose low = at.copy().hand(1.15, 1.7, -.2).hammer(.8, -.75, .05).grip(.25).add(SignalPose.CHEST, .35).add(SignalPose.CHEST + 1, -.12).add(SignalPose.HEAD, .42).add(SignalPose.HEAD + 1, -.14).add(SignalPose.LOOK + 1, .3).add(SignalPose.FOOT_L, .5);
        return SignalPose.mix(SignalPose.mix(SignalPose.mix(at, high, up), low, down), at, back);
    }
    /** The arm drawn back level behind him, and then all the way round at the height of a neck. */
    private static Keys neck(SignalPose at) {
        return Keys.from(at).at(10, Ease.OUT, k -> k.arm(.1).front(-.5).hip(0, 1.45, 0).chest(0, 2.46, .05).head(.26, 2.98, .02)).at(ROUND_TELL - 4, k -> k.front(-.75).arm(-.16).hip(0, 1.22, 0).chest(.1, 2.2, .05).head(.4, 2.7, .02).footR(-.32, 0, .45).footL(.38, 0, -.4)).at(ROUND_TELL, Ease.HIT, k -> k.front(.1).arm(-.22).chest(.14, 2.2, 0))
                .holds(ROUND_TELL + ROUND - 4).at(ROUND_TELL + ROUND, k -> k.front(.1).sway(.5));
    }
    /** The other way, bent low, at the height of a knee. */
    private static Keys knee(SignalPose at) {
        return Keys.from(at.copy().arm(0).front(.1)).at(10, k -> k.arm(-.3).front(.6)).at(ROUND_TELL - 4, k -> k.arm(-.52).front(.95).hip(0, 1.15, 0).chest(.35, 2, .1).head(.65, 2.45, .05).footR(.45, 0, .45).footL(-.45, 0, -.4))
                .at(ROUND_TELL, Ease.HIT, k -> k.front(.1)).holds(ROUND_TELL + ROUND);
    }
    /** Round with it, and on round, and bent over it with his back to whoever it was meant for. */
    private static Keys over(SignalPose at) {
        SignalPose from = at.copy().arm(-.52).front(.1).hip(0, 1.15, 0).chest(.35, 2, .1).head(.65, 2.45, .05).footR(.45, 0, .45).footL(-.45, 0, -.4);
        return Keys.from(from).at(9, Ease.OUT, k -> k.arm(-1.2).front(0).hip(.1, 1.35, 0).chest(.55, 2.2, .1).head(.95, 2.5, 0).look(0, .6)).holds(OVER - 14).back(OVER, at);
    }
    private static Keys clips(SignalPose at) {
        return Keys.from(at).at(10, k -> k.hip(-.1, 1, 0).chest(.45, 1.75, 0).head(.95, 1.95, 0).look(0, .7).footR(.5, 0, .35).footL(-.5, 0, -.3).hand(1.2, .35, -.3).hammer(.3, .2, -1).grip(1).open(.5)).at(CLIP - 2, k -> k.open(0)).at(CLIP, k -> k.hand(1.2, .22, -.3)).holds(CLIP + 3).back(CLIP + 14, at);
    }
    /** Flat on his back a good way off, with the glasses off the lamp. It takes him a while. */
    private static Keys down(SignalPose at, Show s) {
        double up = s.lasts;
        return Keys.from(at.copy().hand(.9, 2.2, -.6).look(0, -.1)).at(12, Ease.OUT, k -> k.hip(-.1, .5, 0).chest(-.85, .75, 0).head(-1.35, 1, 0).look(0, -.9).arm(.4).front(.4).other(.35).hand(-1, .3, -1.3).hammer(-.2, .05, -1).footR(.95, .05, .4).footL(.8, .1, -.45).bare(1))
                .holds(up - 30).at(up - 14, k -> k.hip(-.2, .8, 0).chest(.2, 1.75, 0).head(.55, 2.15, 0).look(0, .3).arm(-.9).front(0).hand(.5, .4, -.7).footR(.5, 0, .35).footL(-.5, .05, -.3).bare(0)).back(up, at);
    }
    /** Hammer down; a hand up to the gantry behind him; and the other arm comes off it and goes on over his own. */
    private static Keys takes(SignalPose at) {
        SignalPose from = at.copy().two(0).has(1);
        return Keys.from(from).at(12, k -> k.hand(1, 1.7, -1).hammer(1, -.4, -.5)).at(18, Ease.OUT, k -> k.hand(.7, 2.9, -.9).has(0).open(1)).at(TAKES_IT, k -> k.hand(.1, 3.9, -.7).head(.2, 3.25, 0).look(-.4, -.5).open(0))
                .at(SETS_IT - 7, k -> k.hand(.3, 2.7, -.6).look(0, .1).head(.34, 3.14, 0)).holds(SETS_IT - 1).at(SETS_IT, Ease.LINE, k -> k.two(1).other(-1.2)).at(SETS_IT + 13, k -> k.other(-1.6).arm(-1.6)).back(TAKEN, at.copy().two(1).has(0));
    }
    /** The lamp goes with a noise like ice, and the second arm slides off him. He finds the hammer with his foot. */
    private static Keys cracks(SignalPose at) {
        SignalPose from = at.copy().two(1).has(0).crack(0);
        return Keys.from(from).at(10, Ease.OUT, k -> k.chest(-.25, 2.5, 0).head(-.1, 2.95, 0).look(0, -.35).arm(-.6).other(-.7)).at(12, Ease.LINE, k -> k.crack(1)).at(20, Ease.HIT, k -> k.other(-1.5).chest(.35, 2.4, -.05).head(.7, 2.85, 0).look(0, .5))
                .at(21, Ease.LINE, k -> k.two(0).hand(.3, 1.4, -.8).open(1)).at(40, k -> k.hip(-.05, 1.05, 0).chest(.5, 1.9, 0).head(.95, 2.15, 0).hand(.9, .3, -.5).footR(.4, 0, .35).footL(-.5, 0, -.3)).at(44, Ease.LINE, k -> k.has(1).open(0).hammer(.2, .1, -1))
                .back(CRACKS, at.copy().has(1));
    }
    /** The shaft of the hammer under it, and both of them shaking. */
    private static SignalPose props(SignalPose at, double t) {
        return SignalPose.mix(at, at.copy().hand(.35, 2.75, .55).hammer(.1, 1, .3).grip(1.2).look(.5, -.2).chest(0, 2.5, .05), smooth(0, 16, t));
    }
    private static SignalPose kneels(SignalPose at, double t) {
        return SignalPose.mix(props(at, 40), at.copy().hip(-.1, .92, 0).chest(.1, 1.95, 0).head(.38, 2.42, .05).footR(.7, 0, .3).footL(-.75, .05, -.2).hand(.35, 2.1, .55).hammer(.1, 1, .3).grip(1.2).look(.25, .05), smooth(0, 18, t));
    }
    private static Keys letsGo(SignalPose at) {
        return Keys.from(at).at(20, k -> k.look(0, .35).chest(.12, 1.9, 0)).at(36, k -> k.hand(.6, 1, -.3).hammer(.6, -.4, -.6).open(1)).at(44, Ease.HIT, k -> k.arm(CLEAR_AT - .1)).at(50, k -> k.arm(CLEAR_AT));
    }
}
