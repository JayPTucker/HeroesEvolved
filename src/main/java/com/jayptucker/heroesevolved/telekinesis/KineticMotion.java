package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;

/**
 * How a telekinetic moves: somebody whose hands don't have to go anywhere, because two others do. Everybody else throws themselves at things. They stand
 * on one leg and turn a wrist.
 *
 * <p>Four families. <b>The reach</b>: one arm out, quite relaxed, and the fingers do exactly what the far ones do. <b>The weight</b>: if it's heavy, it's
 * heavy for them too, so the knees bend and the back goes, and they sit back against it. <b>The let go</b>: the fingers open, and they've already
 * looked away. <b>The pocket</b>: both hands put away, and they point with the chin; that's the whole of how they fight. They never push at
 * anything as if it might push back, and nobody's ever seen them hurry. The arms are {@code client/KineticPoses}', on the same ticks.
 */
public final class KineticMotion {
    /** An arm's out by here, the fingers shut on whatever it is by here, and it's had by here. */
    public static final float OUT = 1.5F, SHUT = KineticGeometry.REACHES, HAD = 5.5F;
    /** Let go: swung by here, and they've looked away by here. */
    public static final float AWAY = 1.8F, ELSEWHERE = 6;
    /** Sat back against the weight of it by here. */
    public static final float BRACED = 5;
    /** The awakening: things begin to rise round them until here (its charge, in ticks), then they lift them all. */
    public static final int AWAKENED = 40;
    /** The beat a juggler keeps, and the turn somebody goes round at when there's a friend on the end of them. */
    public static final float KEEPS = 13.3F, ROUND = 7;

    private static final Map<ArmPose, Beats> BODIES = new EnumMap<>(ArmPose.class);
    private KineticMotion() {}

    /** All on one leg, and the other foot out of the way. */
    private static BodyPose easy(double fold, double turn) { return BodyPose.torso(fold, turn, 0).hips(-.7, 0).stand(1.8, 1.6, .6, -1.2); }
    private static final BodyPose REST = easy(0, 6).cock(4);
    /** Feet apart, and sat back against something that's a long way off. */
    private static BodyPose braced(double fold, double back) { return BodyPose.torso(fold, 0, 0).hips(0, -back).stand(3, -4, 3, 3.6); }
    /** Hands in pockets, weight on the heels. */
    private static BodyPose pocket(double fold, double turn, double tilt) { return BodyPose.torso(fold, turn, tilt).hips(0, -.3).stand(1.5, -1, 1.5, 1.4); }
    private static final BodyPose IDLE = pocket(-4, 0, 0);

    private static void put(ArmPose pose, Beats beats) { BODIES.put(pose, beats); }

    static {
        // ---- The reach: an arm, and hardly anything else
        // Look: nothing. A shoulder up, and the head over.
        put(FAR_NOTHING, Beats.from(easy(3, 0)).to(2, easy(-6, 0).lift(.3).head(-2, 0).cock(-20), Ease.SNAP).hold(8).to(13, REST, Ease.SMOOTH));
        put(FAR_TAKE, Beats.from(easy(5, 16).hips(-.4, .6).aim(1, 0)).to(SHUT, easy(6, 20).hips(-.4, .9).aim(1, 0), Ease.SMOOTH)
                .to(HAD, easy(-5, 8).hips(-.6, -.5).head(-2, .2).aim(1, 0), Ease.SNAP).hold(8).to(14, REST, Ease.SMOOTH));
        // A turn of the wrist, and the shoulder that goes with it.
        put(FAR_USE, Beats.from(easy(-2, -12).aim(1, 0)).to(2.5F, easy(4, 18).aim(1, 0), Ease.SNAP).hold(5).to(12, easy(0, 8).aim(.5, 0), Ease.SMOOTH));
        put(FAR_OFFER, Beats.from(easy(2, 6)).to(4, easy(8, 14).hips(-.4, .6).head(6, 0).cock(9), Ease.SMOOTH).hold(10).to(15, REST, Ease.SMOOTH));
        put(FAR_PUT, Beats.from(easy(0, 14).aim(.5, 0)).to(6, BodyPose.torso(17, 10, 0).hips(0, -1).stand(2, -2.6, 2, 2.4).head(10, 0), Ease.SMOOTH).hold(9).to(15, REST, Ease.SMOOTH));
        // It swung, and there's a hand round its wrist. They've leant back out of the way of the rest of it.
        put(FAR_ARM, Beats.from(BodyPose.torso(-8, 10, -5).hips(0, -.7).stand(1.6, -3, 1.6, 3).aim(1, 0)).to(2, BodyPose.torso(-14, 16, -7).hips(0, -1.1).stand(1.8, -3.6, 1.8, 3.4).head(6, 0).cock(-12).aim(1, 0), Ease.SNAP)
                .hold(8).to(14, REST, Ease.SMOOTH));
        // At a run: it's hooked out of their hand behind you, and you haven't looked round.
        put(FAR_PASSING, Beats.from(BodyPose.torso(7, -10, 0)).to(3, BodyPose.torso(8, -26, 3).head(-3, .6), Ease.SNAP).hold(7).to(12, BodyPose.torso(6, 10, 0), Ease.DRIVE).to(17, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        put(FAR_FINGER, Beats.from(easy(2, 10).aim(1, 0)).to(3, easy(5, 16).hips(-.4, .5).cock(8).aim(1, 0), Ease.SNAP).to(6, easy(1, 12).cock(8).aim(1, 0), Ease.SMOOTH).hold(8).to(13, REST, Ease.SMOOTH));
        put(FAR_ONE_FINGER, Beats.from(easy(1, 14).head(3, 0).cock(6).aim(1, 0)).hold(1).to(2.2F, easy(-4, 10).cock(6).aim(1, 0), Ease.SNAP).to(13, REST, Ease.SMOOTH));
        // A thumb on somebody, and all the time in the world.
        put(FAR_PIN, Beats.from(easy(4, 18).aim(1, 0)).to(4, easy(-3, 22).head(2, 0).cock(9).aim(1, 0), Ease.SMOOTH));
        put(FAR_PICKPOCKET, Beats.from(easy(0, 0)).to(3, easy(-3, -24).head(-7, .7).cock(12), Ease.SMOOTH).hold(8).to(14, easy(0, 4), Ease.SMOOTH));
        put(FAR_LEAVE, Beats.from(easy(6, 12).aim(1, 0)).to(3, easy(9, 16).hips(-.4, .7).aim(1, 0), Ease.SMOOTH).hold(6).to(9, easy(-3, -10).head(-3, .5), Ease.SMOOTH).to(15, REST, Ease.SMOOTH));
        put(FAR_LEND, Beats.from(easy(2, -8)).to(5, easy(9, 16).hips(-.3, .8).head(7, 0).cock(8), Ease.SMOOTH).hold(12).to(17, REST, Ease.SMOOTH));
        put(FAR_HIGH_FIVE, Beats.from(easy(0, -14)).to(2, BodyPose.torso(3, 18, -4).hips(0, .6).lift(.4).stand(1.4, -3, 1.4, 2.6).head(-7, 0), Ease.SNAP).hold(4).to(13, REST, Ease.SMOOTH));
        // Bent over the light, getting the ears right.
        put(FAR_RABBIT, Beats.from(easy(6, 0)).to(5, easy(14, 0).head(6, 0).cock(10), Ease.SMOOTH));

        // ---- The weight: it's heavy for them as well
        put(FAR_BOTH, Beats.from(BodyPose.torso(9, 0, 0).hips(0, .7).stand(2.4, -3.6, 2.4, 3.2).aim(.6, .6)).to(BRACED, braced(-10, 1.5).head(7, 0).aim(.6, .6), Ease.SMOOTH));
        put(FAR_LEAN, Beats.from(BodyPose.torso(8, 0, 0).hips(0, .8).stand(1.6, -5, 1.6, 4).aim(1, 1)).to(4, BodyPose.torso(20, 0, 0).hips(0, 1.5).stand(1.6, -6, 1.6, 6.6).head(-6, 0).aim(1, 1), Ease.SMOOTH));
        put(FAR_PLOUGH, Beats.from(BodyPose.torso(8, 14, 0)).to(3, BodyPose.torso(14, 24, 5).head(-5, 0).aim(1, .4), Ease.SMOOTH));
        put(FAR_HAUL, Beats.from(BodyPose.torso(10, 26, 4).hips(0, .7).stand(1.2, -4.5, 1.2, 4).aim(1, 0)).to(4, BodyPose.torso(-9, 18, 3).stand(1, -2, 1.4, 3.4).head(-8, 0).aim(1, 0), Ease.SMOOTH));
        // By one hand, and the rest of them hasn't been told.
        put(FAR_HANG, Beats.from(BodyPose.torso(-6, 14, 7).head(-6, 0)).to(5, BodyPose.torso(-4, 18, 12).stand(1.2, -2.6, .4, 2.2).head(4, 0).cock(-8), Ease.SMOOTH));
        put(FAR_ROUND_UP, Beats.from(BodyPose.torso(-8, 0, 0).stand(2.4, -2.6, 2.4, 2.6)).to(6, BodyPose.torso(15, 0, 0).hips(0, -1).stand(3, -4, 3, 3.6).head(-5, 0), Ease.DRIVE));
        put(FAR_SKYFALL, Beats.from(BodyPose.torso(6, 16, 5).hips(0, .4).stand(2.2, -4, 2.2, 4).aim(1, 0))
                .to(KineticGeometry.SKYFALL_HAUL, BodyPose.torso(-20, 12, -6).hips(0, -1.5).stand(3.6, -5, 3.6, 4.6).head(-15, 0), Ease.SMOOTH)
                .to(KineticGeometry.SKYFALL_HAUL + 6, BodyPose.torso(-22, 10, -6).hips(0, -1.2).stand(3.2, -4.6, 3.2, 4.4).head(-17, 0), Ease.SMOOTH));
        put(FAR_UP_YOU_GET, Beats.from(BodyPose.torso(26, 0, 0).hips(0, -1.6).stand(3.4, -3.6, 3.4, 3).head(-12, 0)).hold(1).to(6, BodyPose.torso(-12, 0, 0).lift(.7).hips(0, .2).stand(1.8, -2, 1.8, 2).head(-12, 0), Ease.DRIVE)
                .hold(13).to(22, REST, Ease.SMOOTH));
        put(FAR_WEIGHTLESS, Beats.from(BodyPose.torso(18, 0, 0).hips(0, -1).stand(3, -3, 3, 3)).to(10, BodyPose.torso(-8, 0, 0).lift(.5).stand(2.2, -2, 2.2, 2).head(-9, 0), Ease.SMOOTH));
        put(FAR_HANDS_UP_ALL, Beats.from(BodyPose.torso(8, 0, 0).stand(2, -3, 2, 3)).to(3, BodyPose.torso(-9, 0, 0).lift(.5).hips(0, -.5).stand(2.4, -3, 2.4, 3).head(3, 0).cock(10), Ease.SNAP).hold(16).to(22, REST, Ease.SMOOTH));
        // Sent right back on its heels: they've been stuck up.
        put(FAR_HANDS_UP, Beats.from(BodyPose.torso(-9, 0, 0).hips(0, -.7).stand(1.6, -2, 1.6, 3).head(-5, 0)).to(3, BodyPose.torso(-6, 0, 0).lift(.4).stand(1.4, -1, 1.4, 1.4).head(-3, 0), Ease.SNAP));
        // Right back on it, and it's only rubber.
        put(FAR_STRETCH, Beats.from(BodyPose.torso(0, 24, 0).hips(0, -.5).stand(1.4, -5, 1.4, 4).aim(0, 1)).to(8, BodyPose.torso(-13, 34, -4).hips(0, -2).stand(1.6, -7, 1.8, 4).head(4, 0).aim(0, 1), Ease.SMOOTH));
        // Round and round, sat right back against whoever's on the end of it.
        put(FAR_SWING, Beats.from(braced(-6, .8)).to(6, BodyPose.torso(-20, 0, 0).hips(0, -2).stand(3, -4.4, 3, 2.6).head(6, 0), Ease.SMOOTH));

        // ---- The let go: it's gone, and so's their interest
        put(FAR_THROW, Beats.from(easy(-3, -30).hips(-.3, -.6).aim(1, 0)).to(AWAY, BodyPose.torso(9, 30, 4).hips(0, 1.1).stand(1.4, -4, 1.4, 3.6).aim(1, 0), Ease.DRIVE)
                .to(ELSEWHERE, easy(1, -6).head(-2, .8).cock(6), Ease.SMOOTH).hold(9).to(15, REST, Ease.SMOOTH));
        put(FAR_HEAVE, Beats.from(BodyPose.torso(8, -36, -4).hips(0, -1.6).stand(3, -3.6, 3, 4)).hold(.6F).to(2.6F, BodyPose.torso(14, 34, 6).hips(0, 2).stand(1.8, -6, 1.8, 5).head(-4, 0), Ease.DRIVE)
                .to(6, BodyPose.torso(16, 44, 6).hips(0, 1.6).stand(1.8, -5, 1.8, 4), Ease.SMOOTH).to(15, REST, Ease.SMOOTH));
        put(FAR_PALM, Beats.from(BodyPose.torso(7, 26, 0).hips(0, 1.2).stand(1.2, -5, 1.2, 4).aim(1, 0)).hold(1).to(3.4F, BodyPose.torso(-7, 18, 0).hips(0, -.3).stand(1.2, -4.4, 1.2, 3).aim(1, 0), Ease.SNAP).to(13, REST, Ease.SMOOTH));
        // Something batted off a sleeve.
        put(FAR_SLAP_ASIDE, Beats.from(BodyPose.torso(-4, 24, 4).stand(1.6, -2.4, 1.6, 2.4)).to(1.6F, BodyPose.torso(-6, -28, -6).hips(0, -.4).stand(1.8, -2.6, 1.8, 2.6).head(-2, .3), Ease.SNAP).hold(5).to(13, REST, Ease.SMOOTH));
        put(FAR_CLUB, Beats.from(BodyPose.torso(-4, -40, -5).hips(0, -1).stand(2.6, -3, 2.6, 4)).to(3, BodyPose.torso(-2, -46, -6).hips(0, -1.2).stand(2.8, -3, 2.8, 4), Ease.SMOOTH)
                .to(KineticGeometry.CLUB_HIT, BodyPose.torso(12, 42, 7).hips(0, 1.4).stand(2.2, -5.4, 2.2, 4.6), Ease.DRIVE).hold(9).to(16, REST, Ease.SMOOTH));
        put(FAR_CLAP_OPEN, Beats.from(BodyPose.torso(-3, 0, 0).stand(2, -2.4, 2, 2.4)).to(5, BodyPose.torso(-13, 0, 0).hips(0, -.7).stand(2.6, -3, 2.6, 3).head(6, 0), Ease.SMOOTH));
        put(FAR_CLAP, claps(1));
        put(FAR_ENCORE, claps(1.5));
        put(FAR_OVERHEAD, Beats.from(BodyPose.torso(4, 0, 0).stand(2.2, -2.6, 2.2, 2.6)).to(KineticGeometry.CLAP_HIT - 1.5F, BodyPose.torso(-9, 0, 0).stand(2.6, -2.8, 2.6, 2.8).head(-20, 0), Ease.SMOOTH)
                .to(KineticGeometry.CLAP_HIT, BodyPose.torso(-15, 0, 0).lift(.9).stand(1.6, -2, 1.6, 2).head(-25, 0), Ease.SNAP).hold(9).to(18, REST, Ease.SMOOTH));
        put(FAR_SWEEP, Beats.from(BodyPose.torso(6, 0, 0).head(-2, 0)).to(KineticGeometry.SWEEPS, BodyPose.torso(16, 0, 0).head(-8, 0), Ease.SMOOTH).to(KineticGeometry.SWEEPS + 7, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        // Hand over hand: one, and then the other, and it's off.
        put(FAR_PULL, Beats.from(BodyPose.torso(8, 22, 0).hips(0, .6).stand(2, -4, 2, 3.4).aim(1, 0)).to(3.4F, BodyPose.torso(-4, -20, 0).hips(0, -.5).stand(2.2, -4, 2.2, 3.4), Ease.SNAP)
                .to(6.4F, BodyPose.torso(-13, 20, 0).hips(0, -1.4).stand(2.4, -4.6, 2.4, 3), Ease.SNAP).hold(8).to(15, REST, Ease.SMOOTH));
        put(FAR_BLADE, Beats.from(BodyPose.torso(-6, 0, 0).hips(0, -.7).stand(2, -3.4, 2, 3)).to(2, BodyPose.torso(-3, 0, 0).hips(0, -.5).stand(2.2, -3.6, 2.2, 3.2).head(5, 0), Ease.SNAP).hold(8)
                .to(11, BodyPose.torso(-4, -24, -4).stand(2, -3, 2, 3).head(0, .4), Ease.SNAP).to(17, REST, Ease.SMOOTH));
        put(FAR_CATCH, Beats.from(easy(-2, 12)).to(3, easy(-6, 16).head(2, 0).cock(7), Ease.SMOOTH));
        put(FAR_CATCH_RUN, Beats.from(BodyPose.torso(5, 8, 0)).to(3, BodyPose.torso(6, 16, 0), Ease.SMOOTH));
        put(FAR_SEND, Beats.from(easy(-7, 10).hips(-.4, -.6)).to(2, BodyPose.torso(11, 24, 0).hips(0, 1).stand(1.4, -4.4, 1.4, 3.6).aim(1, 0), Ease.SNAP).to(7, easy(0, 0).head(-2, .7).cock(5), Ease.SMOOTH).to(14, REST, Ease.SMOOTH));
        put(FAR_SEND_BACK, Beats.from(easy(-9, -8).hips(-.4, -.8)).to(1.8F, easy(6, 22).hips(-.2, .6).aim(1, 0), Ease.SNAP).to(6, easy(0, 0).head(-2, .7), Ease.SMOOTH).to(13, REST, Ease.SMOOTH));
        put(FAR_DROP, Beats.from(easy(-3, 10)).to(2, easy(6, 6).head(12, 0).cock(6), Ease.SNAP).hold(6).to(11, REST, Ease.SMOOTH));
        put(FAR_JUGGLE, Beats.from(BodyPose.torso(-3, 0, 0).stand(2, -1.6, 2, 1.6)).to(3, BodyPose.torso(-6, 0, 0).stand(2.2, -1.6, 2.2, 1.6).head(-13, 0), Ease.SMOOTH));
        put(FAR_ALL_OF_IT, Beats.from(BodyPose.torso(-6, -20, 0).stand(1.8, -3.6, 1.8, 3.4).aim(.8, .8)).to(2, BodyPose.torso(6, 16, 0).hips(0, .8).stand(1.8, -4.4, 1.8, 3.8).aim(.8, .8), Ease.SNAP));
        // Pat, pat, pat, along the top of them.
        put(FAR_ROW, Beats.from(BodyPose.torso(4, 0, 0).stand(2, -2, 2, 2)).to(14, BodyPose.torso(12, -14, 0).hips(0, -.4).stand(2.2, -2.4, 2.2, 2.2).head(6, 0), Ease.SMOOTH).to(26, BodyPose.torso(12, 18, 0).hips(0, -.4).stand(2.2, -2.4, 2.2, 2.2).head(6, 0), Ease.SMOOTH)
                .to(34, REST, Ease.SMOOTH));
        put(FAR_SPIKE, Beats.from(BodyPose.torso(-19, 0, 0).hips(0, -.6).lift(.5).stand(2, -3.6, 2, 3.6).head(-10, 0)).hold(.5F).to(2, BodyPose.torso(29, 0, 0).hips(0, .4).stand(3, -5, 3, 4.4).head(-6, 0), Ease.DRIVE).hold(5).to(14, REST, Ease.SMOOTH));
        put(FAR_CATCH_ME, Beats.from(BodyPose.torso(15, -26, 0).hips(0, -1.4).stand(3, -3.6, 3, 3.6)).to(3, BodyPose.torso(-10, 20, 0).lift(.6).hips(0, .6).stand(1.6, -3.6, 1.6, 3.4).head(-10, 0), Ease.DRIVE)
                // And then it's got to be there to catch them.
                .to(12, BodyPose.torso(4, 0, 0).hips(0, -.4).stand(2.4, -3, 2.4, 2.8).head(-9, 0), Ease.SMOOTH));
        put(FAR_THROWN, Beats.from(BodyPose.torso(-10, 0, 0).head(8, 0)).to(5, BodyPose.torso(16, 0, 0).head(-20, 0), Ease.SMOOTH));

        // ---- Getting about
        put(FAR_JUMP, Beats.from(BodyPose.torso(18, 0, 0).hips(0, -.8).stand(1.6, -1.6, 1.6, 1.6).head(-6, 0)).to(2, BodyPose.torso(-6, 0, 0).lift(.6).stand(.8, 1, .8, 2.2).head(-9, 0), Ease.SNAP).to(13, BodyPose.torso(0, 0, 0), Ease.SMOOTH));
        put(FAR_STEP, Beats.from(BodyPose.torso(-15, 0, 0).hips(0, 1.6).head(5, 0)).to(3, BodyPose.torso(-20, 0, 0).hips(0, 2).stand(1.4, -3, 1.4, 2).head(9, 0), Ease.SNAP).to(14, BodyPose.torso(0, 0, 0), Ease.SMOOTH));
        // Sat up there with one knee over the other, in no hurry to come down.
        put(FAR_LEVITATE, Beats.from(BodyPose.torso(-2, 0, 0).stand(1, -1.4, 1, .6)).to(6, BodyPose.torso(-9, 8, 3).stand(.4, -4.6, .8, -1.4).head(5, 0).cock(6), Ease.SMOOTH));
        put(FAR_SIT, Beats.from(BodyPose.torso(-4, 0, 0)).to(5, BodyPose.torso(-13, 0, 4).head(8, 0).cock(5), Ease.SMOOTH));

        // ---- The pocket: a nod's as good as a slap
        put(FAR_SLAP, Beats.from(pocket(-2, -12, -4).cock(10)).to(KineticGeometry.SLAP_HIT, pocket(2, 17, 5).head(-3, 0).cock(-17), Ease.SNAP).hold(5).to(10, IDLE, Ease.SMOOTH));
        put(FAR_SLAP_TWO, Beats.from(pocket(-2, 12, 4).cock(-10)).to(KineticGeometry.SLAP_HIT, pocket(2, -17, -5).head(-3, 0).cock(17), Ease.SNAP).hold(5).to(10, IDLE, Ease.SMOOTH));
        // The chin goes down while it's cocked, and up when it isn't.
        put(FAR_FLICK, Beats.from(pocket(2, 0, 0).head(7, 0)).to(KineticGeometry.FLICK_COCK - .8F, pocket(6, 0, 0).hips(0, .3).head(14, 0), Ease.SMOOTH).to(KineticGeometry.FLICK_COCK + .4F, pocket(-13, 0, 0).hips(0, -.7).head(-15, 0), Ease.SNAP).hold(8).to(14, IDLE, Ease.SMOOTH));
        // They only step over it.
        put(FAR_FEET, Beats.from(pocket(-6, 8, 0).stand(1, -4.6, 1.4, 1.6)).to(KineticGeometry.FEET_HIT, pocket(-3, 14, 4).hips(0, .4).stand(1, -6, 1.4, 2.6).head(11, 0), Ease.SNAP).hold(7).to(14, IDLE, Ease.SMOOTH));
        // Up by the collar: the shoulders come up round the ears and everything else hangs.
        put(FAR_SCRUFF, Beats.from(BodyPose.torso(10, 0, 7).head(12, 0)).to(2, BodyPose.torso(14, 0, 11).lift(1).stand(.4, -.8, .4, 1.4).head(17, 0), Ease.SNAP).hold(KineticGeometry.SCRUFF_TICKS - 1)
                .to(KineticGeometry.SCRUFF_TICKS + 2, pocket(5, 0, 0).hips(0, -.8).stand(2, -2, 2, 2), Ease.DRIVE).to(14, IDLE, Ease.SMOOTH));
        // It can't reach. They've found something to look at over there.
        put(FAR_ARMS_LENGTH, Beats.from(pocket(-4, 0, 0)).to(4, pocket(-10, -16, 0).hips(-.6, -.4).head(-7, .9).cock(9), Ease.SMOOTH));

        // ---- Eight of them, and none
        put(FAR_EIGHT, Beats.from(BodyPose.torso(13, 0, 0).hips(0, -.6).stand(2.4, -2.4, 2.4, 2.4).head(13, 0)).to(3, BodyPose.torso(17, 0, 0).hips(0, -.8).stand(2.8, -2.8, 2.8, 2.8).head(17, 0), Ease.SMOOTH)
                .to(7, BodyPose.torso(-13, 0, 0).lift(.6).stand(2.8, -2.6, 2.8, 2.6).head(-9, 0), Ease.DRIVE).hold(16).to(25, BodyPose.torso(-6, 0, 0).stand(2.2, -2, 2.2, 2), Ease.SMOOTH));
        put(FAR_LIMP, Beats.from(BodyPose.torso(8, 0, 0).head(8, 0)).to(8, BodyPose.torso(20, 4, 3).hips(0, -.6).stand(1.4, -1.8, 1.4, 1.6).head(14, 0).cock(6), Ease.SMOOTH));

        // ---- The supers
        put(FAR_WRECK_LIFT, Beats.from(BodyPose.torso(10, 18, 0).hips(0, .8).stand(2, -5, 2, 4).aim(1, 0)).to(3, BodyPose.torso(12, 22, 0).hips(0, 1).stand(2, -5.4, 2, 4.4).aim(1, 0), Ease.SMOOTH)
                .to(12, BodyPose.torso(-17, 14, -5).hips(0, -1.5).stand(3.4, -5, 3.4, 4.4).head(-10, 0), Ease.SMOOTH));
        put(FAR_WRECK_TEAR, Beats.from(BodyPose.torso(16, -20, 6).hips(0, -1).stand(3.6, -4, 3.6, 4)).to(3, BodyPose.torso(24, -26, 8).hips(0, -1.4).stand(4, -4, 4, 4).head(-8, 0), Ease.SMOOTH)
                .to(12, BodyPose.torso(-15, 8, -4).lift(.4).hips(0, -1).stand(3.4, -4, 3.4, 4).head(-9, 0), Ease.DRIVE));
        put(FAR_WRECK_ACROSS, Beats.from(BodyPose.torso(-4, -36, -6).hips(-.6, -.8).stand(3.4, -3.4, 3.4, 4)).to(6, BodyPose.torso(10, 44, 10).hips(.8, 1).stand(3.4, -5, 3.4, 4.4).head(-5, 0), Ease.DRIVE).to(10, BodyPose.torso(8, 48, 10).hips(.8, .8).stand(3.4, -5, 3.4, 4.4).head(-5, 0), Ease.SMOOTH));
        put(FAR_WRECK_BACK, Beats.from(BodyPose.torso(8, 46, 9).hips(.8, .8).stand(3.4, -5, 3.4, 4.4)).to(6, BodyPose.torso(-3, -40, -10).hips(-.8, -.6).stand(3.6, -3.4, 3.6, 4.4).head(-5, 0), Ease.DRIVE).to(10, BodyPose.torso(-4, -44, -10).hips(-.8, -.8).stand(3.6, -3.4, 3.6, 4.4).head(-5, 0), Ease.SMOOTH));
        put(FAR_WRECK_CRUSH, Beats.from(BodyPose.torso(-13, 0, 0).hips(0, -.8).stand(3, -4, 3, 4).head(-6, 0)).to(3, BodyPose.torso(12, 0, 0).hips(0, -.6).stand(3.4, -4, 3.4, 4).head(-8, 0), Ease.DRIVE)
                .to(9, BodyPose.torso(15, 0, 0).hips(0, -.8).stand(3.6, -4, 3.6, 4).head(-10, 0), Ease.SMOOTH).to(12, BodyPose.torso(-19, 0, 0).hips(0, -.8).lift(.6).stand(2.6, -3.6, 2.6, 3.6).head(-10, 0), Ease.DRIVE));
        put(FAR_WRECK_DOWN, Beats.from(BodyPose.torso(-20, 0, 0).hips(0, -.6).lift(.6).stand(2.6, -3.6, 2.6, 3.6).head(-10, 0)).to(3.4F, BodyPose.torso(35, 0, 0).hips(0, .4).stand(4, -5, 4, 4.6).head(-10, 0), Ease.DRIVE).hold(10).to(16, BodyPose.torso(12, 0, 0).stand(2.6, -3.6, 2.6, 3.4), Ease.SMOOTH));
        // One hand up. That's all it takes.
        put(FAR_STOP, Beats.from(easy(4, -8)).to(3, easy(-6, 20).hips(-.4, .3).head(3, 0), Ease.SNAP).to(12, easy(-3, 16).cock(6), Ease.SMOOTH));
        put(FAR_CRADLE, Beats.from(BodyPose.torso(-10, 0, 0).stand(2.4, -2.4, 2.4, 2.4).head(-6, 0)).to(14, BodyPose.torso(11, 0, 0).hips(0, -.8).stand(2.8, -2.6, 2.8, 2.6).head(10, 0).cock(5), Ease.SMOOTH));

        // The first time: one hand up and shaking, as things round them begin to rise; then both thrown up, and everything goes, and rocks them onto their heels.
        put(KINETIC_AWAKEN, Beats.from(BodyPose.torso(4, 10, 0).stand(1.5, -3, 1.5, 3).head(4, .2).aim(1, 0))
                .to(AWAKENED - 4, BodyPose.torso(-10, 14, -2).hips(0, -1).stand(2.5, -4.5, 2.5, 4).head(-6, .2).aim(1, 0), Ease.SMOOTH).hold(AWAKENED)
                .to(AWAKENED + 2, BodyPose.torso(-22, 0, 0).hips(0, -1.6).lift(.8).stand(3, -4, 3, 4).head(-16, 0), Ease.SNAP).to(AWAKENED + 10, BodyPose.torso(-14, 0, 0).hips(0, -1).stand(3, -4, 3, 4).head(-12, 0), Ease.SMOOTH)
                .to(AWAKENED + 30, BodyPose.torso(-8, 0, 0).hips(0, -.6).stand(2.5, -4, 2.5, 4).head(-8, 0), Ease.SMOOTH));
    }
    /** Shut, on the tick theirs do; an encore's from wider, and it hops. */
    private static Beats claps(double hard) {
        return Beats.from(BodyPose.torso(-10 * hard, 0, 0).hips(0, -.7).stand(2.4, -3, 2.4, 3).head(5, 0)).to(KineticGeometry.CLAP_HIT - 2, BodyPose.torso(-14 * hard, 0, 0).hips(0, -1).stand(2.6, -3, 2.6, 3).head(6, 0), Ease.SMOOTH)
                .to(KineticGeometry.CLAP_HIT, BodyPose.torso(11 * hard, 0, 0).lift(.5 * (hard - 1)).hips(0, .8).stand(2, -4, 2, 3.4).head(-3, 0), Ease.SNAP).to(KineticGeometry.CLAP_HIT + 3, BodyPose.torso(4, 0, 0).stand(2, -3.4, 2, 3), Ease.SMOOTH)
                .to(KineticGeometry.CLAP + 3, REST, Ease.SMOOTH);
    }

    /** Which of a juggler's hands is up, -1 to 1: the arms, the shoulders and the far ones all go by it. */
    public static float keeps(float age) { return (float) Math.sin(age * Math.PI * 2 / KEEPS); }

    /** Their body for one of their gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        Beats beats = BODIES.get(pose);
        if (beats == null) return BodyPose.NONE;
        BodyPose at = beats.at(age);
        return switch (pose) {
            // Held: the far weight sways, and they ride it.
            case FAR_BOTH, FAR_WRECK_LIFT -> at.sway(Beats.wave(age, 22, 1.6) * Beats.settled(age, BRACED), Beats.wave(age, 31, 2) * Beats.settled(age, BRACED), 0, 0, Beats.wave(age, 22, .3) * Beats.settled(age, BRACED));
            case FAR_LEAN -> at.sway(Beats.wave(age, 9, 1.4) * Beats.settled(age, 4), Beats.wave(age, 18, 3) * Beats.settled(age, 4), 0, 0, Beats.wave(age, 9, .4) * Beats.settled(age, 4));
            case FAR_SKYFALL -> at.sway(Beats.wave(age, 2.6F, .9 * Beats.between(age, 0, KineticGeometry.SKYFALL_HAUL)), 0, 0, 0, 0);
            case FAR_PIN, FAR_CATCH, FAR_ARMS_LENGTH, FAR_STOP -> at.sway(Beats.wave(age, 34, 1.2) * Beats.settled(age, 4), 0, 0, Beats.wave(age, 68, .3) * Beats.settled(age, 4), 0);
            case FAR_LEVITATE, FAR_SIT -> at.sway(Beats.wave(age, 52, 1.8) * Beats.settled(age, 6), 0, Beats.wave(age, 75, 1.6) * Beats.settled(age, 6), 0, 0);
            case FAR_HANG -> at.sway(0, Beats.wave(age, 46, 7) * Beats.settled(age, 5), Beats.wave(age, 46, 3) * Beats.settled(age, 5), 0, 0);
            case FAR_JUGGLE -> at.sway(0, 5 * keeps(age), 2.4 * keeps(age), .4 * keeps(age), 0);
            case FAR_ALL_OF_IT -> at.sway(0, Beats.wave(age, KineticGeometry.JUGGLE_THROWS * 2, 15) * Beats.settled(age, 2), 0, 0, 0);
            case FAR_SWING -> at.sway(0, Beats.wave(age, ROUND, 5), Beats.wave(age, ROUND, 5), 0, 0);
            case FAR_ROUND_UP, FAR_CRADLE, FAR_WEIGHTLESS -> at.sway(Beats.wave(age, 40, 1.4) * Beats.settled(age, 10), 0, 0, 0, 0);
            case FAR_LIMP -> at.sway(Beats.wave(age, 30, 2) * Beats.settled(age, 8), Beats.wave(age, 47, 3) * Beats.settled(age, 8), 0, 0, 0);
            case FAR_STRETCH -> at.sway(Beats.wave(age, 2.3F, .8) * Beats.settled(age, 6), 0, 0, 0, 0);
            case FAR_THROWN -> at.sway(0, 0, Beats.wave(age, 11, 10), 0, 0);
            case FAR_HANDS_UP -> at.sway(Beats.wave(age, 5, .7), Beats.wave(age, 13, 2), 0, 0, 0);
            case FAR_RABBIT -> at.sway(0, Beats.wave(age, 26, 3), Beats.wave(age, 26, 2), 0, 0);
            // Shaking as it builds, then holding everything up.
            case KINETIC_AWAKEN -> at.sway(age < AWAKENED ? Beats.wave(age, 3, .3 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0, 0, 0);
            default -> at;
        };
    }
}
