package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;

/**
 * How Entropy's body moves: somebody with all the time there is. The hand is always open, and nothing is hurried but the
 * dodge. Four families. <b>The touch</b> (prints, catching, taking back, the ground, the wall): the arm goes out at its own
 * pace, the weight comes over it, it stays there a moment too long, and is lifted off, never pulled. <b>The slip</b> (inside,
 * along the arm, behind): one shoulder turned in and the head under it. <b>The knock</b> (the knock, the finger, the
 * hook, the kick): short, from close, the hips and the heel of the hand; the other body does the moving. <b>The lean</b>
 * (leaning, walking somebody, the shoulder, through a wall): head down, arms straight, everything going forward. What it
 * costs is a fifth thing the body does by itself: it stiffens, sags and goes down on a knee ({@code ENT_GREY},
 * {@code ENT_KNEES}). Arms: {@code client/EntropyPoses}.
 */
public final class EntropyMotion {
    /** The awakening's charge: both hands are up in front of a blow until here, and then it doesn't land. */
    public static final int AWAKENED = 30;
    /** A style touch is there by here, stays until here, and has left by here. */
    public static final float THERE = 1.4F, LINGERS = 6, LIFTED = 10;
    /** A print is lifted off by here. */
    public static final float OFF = PRINT_LANDS + 6;
    /** The throw has let go by here (it leaves the hand on {@link EntropyGeometry#SCRAPE}). */
    public static final float WIPED = SCRAPE - 2.4F;
    /** The two hands of Everything Goes are up by here, on the ground by here. */
    public static final float HANDS_UP = 7, HANDS_DOWN = 12;
    /** Good as New: the arms are open by here. */
    public static final float OPENED = 10;

    private EntropyMotion() {}

    // ---- The touch

    /** The heel of the lead hand, set down on the chest rather than struck with. */
    private static final Beats HEEL = Beats
            .from(BodyPose.torso(8, -27, -4).hips(-.2, 1.2).stand(1, 5, .6, -5.5).head(0, .05).aim(0, 1))
            .hold(THERE)
            .to(3, BodyPose.torso(5, -23, -3).hips(-.2, .7).stand(1, 5, .6, -5.5).head(2, .05).aim(0, 1), Ease.SNAP)
            .hold(LINGERS)
            .to(LIFTED, BodyPose.torso(1, -10, -1).stand(1, 3.5, .8, -4).aim(0, 1), Ease.SMOOTH);

    /** Out of that turn and through it: the back of the other hand, from across the chest. */
    private static final Beats BACKHAND = Beats
            .from(BodyPose.torso(10, 34, -5).hips(-.3, .3).stand(1, -4.5, 1.2, 4.5).head(4, .1))
            .to(THERE + .4F, BodyPose.torso(-3, -20, 9).hips(.8, .8).stand(1.6, -5.5, 1.4, 5).head(0, .05), Ease.SNAP)
            .to(LINGERS, BodyPose.torso(-1, -15, 7).hips(.6, .5).stand(1.6, -5.5, 1.4, 5), Ease.SMOOTH)
            .to(LIFTED, BodyPose.torso(0, -4, 2).stand(1.2, -4, 1.2, 3.5), Ease.SMOOTH);

    /** Both palms, from the hips, and the arms never quite straighten: the push is the legs'. */
    private static final Beats PALMS = Beats
            .from(BodyPose.torso(12, 7, 0).hips(0, -1.2).stand(1.6, -4.5, 1.6, 3.5).head(6, .1).aim(1, 1))
            .to(THERE, BodyPose.torso(15, 4, 0).hips(0, 2.4).stand(1, -7.5, 1, 6.5).head(-6, 0).aim(1, 1), Ease.DRIVE)
            .to(4, BodyPose.torso(10, 3, 0).hips(0, 1.6).stand(1, -7.5, 1, 6.5).head(-3, 0).aim(1, 1), Ease.SNAP)
            .hold(8)
            .to(14, BodyPose.torso(1, 2, 0).stand(1, -4, 1, 3.5).aim(1, 1), Ease.SMOOTH);

    /** Down beside them, a palm to the knee. */
    private static final Beats LOW = Beats
            .from(BodyPose.torso(48, 30, 10).hips(.4, .6).stand(1.4, -8, 1.8, 7.5).head(-20, .1))
            .hold(4)
            .to(LIFTED, BodyPose.torso(10, 10, 2).stand(1.2, -5, 1.2, 4).head(-4, .1), Ease.SMOOTH);

    /** The print. Weight over the hand as it arrives, a moment more of it than there need be, and off. */
    private static final Beats PRINT = Beats
            .from(BodyPose.torso(-3, -9, -2).hips(0, -.5).stand(.8, -3, .8, 3).head(2, .1).aim(1, 0))
            .to(PRINT_LANDS, BodyPose.torso(11, 25, 4).hips(.1, 1.3).stand(.7, -6, 1.1, 5).head(4, .1).aim(1, 0), Ease.SMOOTH)
            .to(PRINT_LANDS + 3, BodyPose.torso(14, 27, 5).hips(.1, 1.7).stand(.7, -6, 1.1, 5).head(8, .15).aim(1, 0), Ease.SMOOTH)
            .to(OFF, BodyPose.torso(-1, 12, 2).hips(.2, -.2).stand(.8, -4, 1, 3.5).head(0, .1).aim(1, 0), Ease.SMOOTH);

    /** The hand that stays: the head comes down to look at what it is doing. */
    private static final Beats KEEP = Beats
            .from(BodyPose.torso(14, 27, 5).hips(.1, 1.7).stand(.7, -6, 1.1, 5).head(8, .15).aim(1, 0))
            .to(12, BodyPose.torso(19, 25, 6).hips(.2, 2).stand(1, -7.5, 1.4, 6).head(16, .3).aim(1, 0), Ease.SMOOTH);

    /** Over its head like a boy over a post, the hand on its crown at the top. */
    private static final Beats VAULTED = Beats
            .from(BodyPose.torso(6, 14, 2).head(6, .1))
            .to(VAULT * .5F, BodyPose.torso(46, 6, 8).head(26, .5), Ease.SNAP)
            .to(VAULT, BodyPose.torso(24, -12, 4).head(6, .3), Ease.SMOOTH)
            .to(VAULT + 7, BodyPose.torso(6, -4, 0).head(0, .1), Ease.SMOOTH);

    /** Running past a line of them with an arm out, as along railings. */
    private static final Beats TRAILED = Beats
            .from(BodyPose.torso(14, -6, 8).head(-6, .1))
            .to(3, BodyPose.torso(12, -24, 17).head(-4, .5), Ease.SNAP)
            .to(TRAIL, BodyPose.torso(12, -30, 15).head(-4, .6), Ease.SMOOTH)
            .to(TRAIL + 4, BodyPose.torso(8, 0, 2).head(-2, .1), Ease.SMOOTH);

    /** Unfelt. Only the shoulder dips; the face is somewhere else. */
    private static final Beats QUIET = Beats
            .from(BodyPose.torso(0, 4, 2).hips(.4, 0).stand(.6, -2, .8, 2).head(-2, .6))
            .to(PRINT_LANDS, BodyPose.torso(4, 15, 9).hips(1, .4).stand(.6, -3, 1, 2.6).head(-4, .9), Ease.SMOOTH)
            .to(OFF, BodyPose.torso(-1, 0, 1).hips(.2, 0).stand(.6, -2, .8, 2).head(-3, .3), Ease.SMOOTH);

    /** From behind: stepped in close, the palm flat between its shoulders. */
    private static final Beats BEHIND = Beats
            .from(BodyPose.torso(14, -26, -6).hips(-.4, -.4).stand(1, -3, 1.4, 4).head(4, .1).aim(1, 0))
            .to(PRINT_LANDS, BodyPose.torso(16, 38, 8).hips(.5, 2).stand(1, -7, 1.6, 6).head(2, .1).aim(1, 0), Ease.DRIVE)
            .hold(9)
            .to(14, BodyPose.torso(2, 14, 3).stand(.8, -4, 1.2, 3.5).aim(1, 0), Ease.SMOOTH);

    /** One palm put up, and nothing else about them changes. */
    private static final Beats CATCHES = Beats
            .from(BodyPose.torso(-2, 10, 2).hips(0, -.2).stand(1, -4, 1.2, 3.5).aim(1, 0))
            .to(2, BodyPose.torso(-6, 20, 3).hips(.2, -.8).stand(1.2, -5.5, 1.6, 4.5).head(4, 0).aim(1, 0), Ease.SNAP)
            .hold(CATCH)
            .to(CATCH + 4, BodyPose.torso(0, 8, 1).stand(1, -3, 1, 3).aim(1, 0), Ease.SMOOTH);

    /** It lands in the hand: they give with it onto the back foot, close on it, and press it back. */
    private static final Beats CAUGHT = Beats
            .from(BodyPose.torso(-8, 12, 1).hips(.1, -1.2).stand(1.4, -5, 1.8, 5).head(2, 0).aim(1, 0))
            .to(2.5F, BodyPose.torso(-15, -14, -5).hips(-.3, -2.2).stand(1.6, -5, 2, 5.5).head(6, .1).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(12, 16, 4).hips(.2, 1).stand(1.2, -6, 1.6, 5).head(10, .1).aim(1, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(2, 8, 1).stand(1, -4, 1.2, 3.5).aim(1, 0), Ease.SMOOTH);

    /** Both palms up in front, wide on the feet. It isn't a shield; it is two hands. */
    private static final Beats SHIELD = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.6, -4, 1.6, 3.5).aim(1, 1))
            .to(4, BodyPose.torso(-3, 4, 0).hips(0, -.6).stand(2.6, -5.5, 2.6, 5).head(8, .1).aim(1, 1), Ease.SNAP)
            .to(40, BodyPose.torso(8, 4, 0).hips(0, .6).stand(3, -6.5, 3, 6).head(6, .1).aim(1, 1), Ease.SMOOTH);

    /** Falling, both hands reaching down for ground that will be soft when they get there. */
    private static final Beats SOFTEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(10, .3))
            .to(5, BodyPose.torso(30, 6, 4).head(22, .4), Ease.SMOOTH);

    /** Taken out of its hand at a run. */
    private static final Beats SNATCH = Beats
            .from(BodyPose.torso(20, -28, -7).head(-8, .1))
            .to(3, BodyPose.torso(12, 34, 9).head(-6, .1), Ease.DRIVE)
            .to(12, BodyPose.torso(8, 4, 1).head(-2, .1), Ease.SMOOTH);

    /** In front of a friend: one arm back to keep them there, one palm out. */
    private static final Beats STAND_IN = Beats
            .from(BodyPose.torso(16, 30, 4).hips(0, 1.4).stand(1.4, -7, 1.4, 5).head(-8, .1).aim(1, 0))
            .to(3, BodyPose.torso(-5, 32, 2).hips(0, -.3).stand(4, -4.5, 4, 3.5).head(2, 0).aim(1, 0), Ease.SNAP)
            .hold(13)
            .to(18, BodyPose.torso(0, 10, 0).stand(1.6, -3.5, 1.6, 3).aim(1, 0), Ease.SMOOTH);

    /** Shake hands: very civil, and it goes on too long. */
    private static final Beats SHAKING = Beats
            .from(BodyPose.torso(12, 16, 4).hips(.2, 1).stand(1.2, -6, 1.6, 5).head(8, .1).aim(1, 0))
            .to(5, BodyPose.torso(7, 20, 4).hips(.3, .8).stand(1, -5.5, 1.4, 4.5).head(-2, 0).aim(1, 0), Ease.SMOOTH);

    /** Drawn out of them: the hand out to them, then back to the chest with it, and it goes in like cold water. */
    private static final Beats TAKES = Beats
            .from(BodyPose.torso(8, 14, 2).hips(0, .8).stand(.8, -4.5, 1, 3.5).head(2, .1).aim(1, 0))
            .to(3, BodyPose.torso(13, 24, 3).hips(0, 1.5).stand(.8, -5.5, 1, 4.5).head(2, .1).aim(1, 0), Ease.SMOOTH)
            .to(TAKE, BodyPose.torso(-9, -18, -4).hips(-.2, -1.4).stand(1.4, -4.5, 1.6, 4.5).head(8, .3), Ease.DRIVE)
            .to(TAKE + 4, BodyPose.torso(26, -8, -5).hips(-.2, -.6).stand(2, -4, 2, 3.5).head(20, .4), Ease.SNAP)
            .to(22, BodyPose.torso(4, 0, 0).stand(1, -3, 1, 3).head(4, .2), Ease.SMOOTH);

    // ---- The ground and the wall

    /** Down on one side with a palm flat on it, still looking where it will go. */
    private static final Beats PALM_DOWN = Beats
            .from(BodyPose.torso(8, -10, -2).hips(0, -.4).stand(1, -3.5, 1, 3).head(4, .2))
            .to(EntropyGeometry.PALM_DOWN, BodyPose.torso(62, 34, 13).stand(1.4, -8, 2, 8).head(-24, .1), Ease.DRIVE)
            .hold(12)
            .to(18, BodyPose.torso(10, 12, 3).stand(1.2, -5, 1.2, 4).head(-4, .1), Ease.SMOOTH);

    /** Both of them, and the head hangs: it is a long way to push it. */
    private static final Beats KNEEL = Beats
            .from(BodyPose.torso(62, 30, 12).stand(1.4, -8, 2, 8).head(-10, .2))
            .to(7, BodyPose.torso(74, 6, 4).stand(2.2, -8, 2.2, 8).head(14, .4), Ease.SMOOTH);

    /** Straight down through it with both hands. In the air it is a dive; on it, it is the ground giving. */
    private static final Beats CAVES = Beats
            .from(BodyPose.torso(54, 6, 4).hips(0, .4).stand(2, -7.5, 2, 7.5).head(-6, .2))
            .to(3, BodyPose.torso(77, 8, 4).stand(2, -8, 2, 8).head(-10, .2), Ease.DRIVE)
            .to(14, BodyPose.torso(70, 6, 3).stand(2, -8, 2, 8).head(-18, .1), Ease.SMOOTH);

    /** Both heels together, the toes up. */
    private static final Beats STOMPED = Beats
            .from(BodyPose.torso(16, 0, 0).head(12, .3))
            .to(4, BodyPose.torso(-10, 6, 3).head(20, .3), Ease.SNAP);

    /** One hand low beside them as they run, brushing the road flat. */
    private static final Beats STRIDE = Beats
            .from(BodyPose.torso(20, 16, 6).head(-10, .1))
            .to(4, BodyPose.torso(40, -10, 24).head(-20, .1), Ease.SNAP)
            .hold(9)
            .to(14, BodyPose.torso(10, 0, 3).head(-4, .1), Ease.SMOOTH);

    /** The hand on the wall and the brow very nearly on it too, listening to it go. */
    private static final Beats WALL = Beats
            .from(BodyPose.torso(0, 10, 2).stand(.8, -4, 1, 3).aim(1, 0))
            .to(6, BodyPose.torso(16, 28, 5).hips(.2, 2).stand(1, -7, 1.4, 5.5).head(14, .4).aim(1, 0), Ease.SMOOTH)
            .hold(15)
            .to(22, BodyPose.torso(0, 8, 2).hips(0, -.4).stand(.8, -4, 1, 3).aim(1, 0), Ease.SMOOTH);

    /** Two fingers at the spot, and then downward. */
    private static final Beats POINT = Beats
            .from(BodyPose.torso(0, 24, 3).hips(.3, 0).stand(.8, -4.5, 1.2, 4).aim(1, 0))
            .to(4, BodyPose.torso(-3, 26, 4).hips(.3, -.3).stand(.8, -4.5, 1.2, 4).aim(1, 0), Ease.SMOOTH)
            .to(6.5F, BodyPose.torso(14, 20, 6).hips(.3, .4).stand(1, -5, 1.4, 4.5).head(10, .2), Ease.DRIVE)
            .to(14, BodyPose.torso(1, 8, 1).stand(.8, -3.5, 1, 3), Ease.SMOOTH);

    // ---- The slip

    /** Toward the blow: one shoulder in, the head under the arm, and out the far side already looking back at it. */
    private static final Beats SLIP = Beats
            .from(BodyPose.torso(20, 30, 10).hips(.6, .6).head(-4, .3))
            .to(3, BodyPose.torso(40, 46, 22).hips(1.2, .8).head(4, .5), Ease.SNAP)
            .to(7, BodyPose.torso(20, -10, -4).hips(-.4, .2).head(-6, .2), Ease.SMOOTH)
            .to(10, BodyPose.torso(4, -38, -9).hips(-.6, -.2).head(-4, -.2), Ease.SNAP)
            .to(14, BodyPose.torso(2, -14, -3).head(0, 0), Ease.SMOOTH);

    /** A hand all the way down the arm that swung, from the shoulder to the wrist, going the way it was going. */
    private static final Beats ALONG = Beats
            .from(BodyPose.torso(10, 36, 8).hips(.6, .8).stand(1.2, -5.5, 1.4, 4.5).head(2, .1))
            .to(10, BodyPose.torso(2, -34, -8).hips(-.8, -.2).stand(1.8, -4, 1.6, 4).head(4, .4), Ease.SMOOTH)
            .to(14, BodyPose.torso(0, -18, -4).hips(-.3, 0).stand(1.2, -3.5, 1.2, 3), Ease.SMOOTH);

    /** Its own foot hooked from under it while it is still going past. */
    private static final Beats TRIP = Beats
            .from(BodyPose.torso(26, -30, -8).hips(-.6, 0).stand(1.6, -4, 1.6, 4).head(0, .2))
            .to(4, BodyPose.torso(40, 36, 14).hips(.8, 1.2).stand(1.6, -8, 1.8, 7).head(-14, .1), Ease.DRIVE)
            .to(7, BodyPose.torso(22, 42, 10).hips(.8, .8).stand(1.6, -7, 1.8, 6).head(-8, .1), Ease.SNAP)
            .to(16, BodyPose.torso(2, 12, 2).stand(1, -4, 1, 3.5), Ease.SMOOTH);

    // ---- The knock

    /** Close, short, and it isn't the arm that does it. */
    private static final Beats KNOCK = Beats
            .from(BodyPose.torso(2, -8, -2).hips(0, -.8).stand(1, -4.5, 1.2, 3.5).head(2, .1).aim(1, 0))
            .to(KNOCK_LANDS - 1.4F, BodyPose.torso(6, -24, -5).hips(-.2, -1.8).stand(1.4, -4.5, 1.6, 4).head(4, .1).aim(1, 0), Ease.SMOOTH)
            .to(KNOCK_LANDS, BodyPose.torso(10, 28, 4).hips(.3, 2.2).stand(1, -6.5, 1.2, 6).head(-4, 0).aim(1, 0), Ease.DRIVE)
            .to(KNOCK_LANDS + 2.5F, BodyPose.torso(3, 22, 3).hips(.2, 1).stand(1, -6.5, 1.2, 6).head(0, 0).aim(1, 0), Ease.SNAP)
            .to(14, BodyPose.torso(0, 8, 1).stand(.8, -4, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    /** In behind the edge of a plate, and out with it. */
    private static final Beats HOOK = Beats
            .from(BodyPose.torso(4, 10, 2).stand(.8, -4.5, 1, 4).aim(1, 0))
            .to(HOOK_LANDS - 2, BodyPose.torso(20, 34, 6).hips(.2, 1.8).stand(.8, -7, 1.2, 6).head(8, .1).aim(1, 0), Ease.SMOOTH)
            .to(HOOK_LANDS + .6F, BodyPose.torso(-16, -38, -10).hips(-.4, -2.4).stand(1.8, -4.5, 2, 6).head(-2, 0), Ease.DRIVE)
            .to(10, BodyPose.torso(-10, -30, -7).hips(-.3, -1.6).stand(1.8, -4.5, 2, 6).head(2, .1), Ease.SNAP)
            .to(16, BodyPose.torso(0, -10, -2).stand(1, -3.5, 1.2, 3.5), Ease.SMOOTH);

    /** The flat of the foot to the side of the knee. The leg is {@code client/EntropyPoses}'. */
    private static final Beats KICK = Beats
            .from(BodyPose.torso(4, -8, -4).hips(-.5, -.3).head(4, .1))
            .to(KICK_LANDS - 1.5F, BodyPose.torso(10, -16, -12).hips(-1.2, -.6).head(6, .1), Ease.SMOOTH)
            .to(KICK_LANDS, BodyPose.torso(-16, 20, -16).hips(-1.2, .6).head(6, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(-10, 14, -10).hips(-.8, 0).head(4, .1), Ease.SNAP)
            .to(14, BodyPose.torso(0, 4, -1).head(0, .1), Ease.SMOOTH);

    /** The crooked blade, forehand and across: the only thing they ever swing. */
    private static final Beats CUT = Beats
            .from(BodyPose.torso(-6, -32, -8).hips(-.2, -.4).stand(1.2, -5, 1.2, 4).head(0, 0))
            .to(THERE + .4F, BodyPose.torso(18, 36, 9).hips(.4, 1.5).stand(1, -6.5, 1, 5).head(-2, 0), Ease.DRIVE)
            .to(5, BodyPose.torso(14, 44, 10).hips(.4, 1).stand(1, -6.5, 1, 5), Ease.SNAP)
            .to(LIFTED, BodyPose.torso(2, 14, 2).stand(1, -4, 1, 3.5), Ease.SMOOTH);

    // ---- What is handed on

    /** A palm wiped down the other arm from the elbow, and what comes off it thrown. */
    private static final Beats SCRAPED = Beats
            .from(BodyPose.torso(8, -8, -2).stand(1, -3.5, 1, 3).head(12, .3))
            .to(WIPED, BodyPose.torso(16, -30, -6).hips(-.3, -.8).stand(1.2, -4.5, 1.2, 4).head(18, .5), Ease.SMOOTH)
            .to(SCRAPE, BodyPose.torso(12, 32, 5).hips(.3, 1.5).stand(.8, -6.5, 1, 5.5).head(-2, 0).aim(1, 0), Ease.DRIVE)
            .to(SCRAPE + 3, BodyPose.torso(16, 38, 6).hips(.3, 1.2).stand(.8, -6.5, 1, 5.5).aim(1, 0), Ease.SNAP)
            .to(16, BodyPose.torso(1, 10, 1).stand(.8, -4, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    /** A piece of somebody's armour, over the shoulder and out. */
    private static final Beats THROWN = Beats
            .from(BodyPose.torso(0, -12, -3).hips(0, -.2).stand(1, -4, 1, 3.5).aim(1, 0))
            .to(WIPED, BodyPose.torso(-12, -36, -9).hips(-.3, -1.4).stand(1.4, -5.5, 1.6, 5).head(2, 0).aim(1, 0), Ease.SMOOTH)
            .to(SCRAPE, BodyPose.torso(18, 34, 7).hips(.3, 1.8).stand(1, -7, 1.2, 6).head(-4, 0).aim(1, 0), Ease.DRIVE)
            .to(SCRAPE + 3, BodyPose.torso(26, 40, 9).hips(.3, 1.5).stand(1, -7, 1.2, 6).head(-6, .1).aim(1, 0), Ease.SNAP)
            .to(16, BodyPose.torso(3, 12, 2).stand(1, -4, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    /** Both arms thrown open over whoever is underneath. */
    private static final Beats SCATTER = Beats
            .from(BodyPose.torso(-18, 10, 3).head(-4, .1))
            .to(4, BodyPose.torso(34, -8, -4).head(24, .4), Ease.DRIVE)
            .to(16, BodyPose.torso(14, 0, 0).head(14, .3), Ease.SMOOTH);

    // ---- The lean

    /** Head down, everything going forward, more of it the longer it holds. */
    private static final Beats LEAN = Beats
            .from(BodyPose.torso(16, 4, 0).hips(0, 1.4).stand(1, -6.5, 1, 6).head(10, .3).aim(1, 1))
            .to(8, BodyPose.torso(36, 5, 0).hips(0, 1.8).stand(1.4, -7.5, 1.4, 8).head(30, .6).aim(1, 1), Ease.SMOOTH)
            .to(LEAN_MOST, BodyPose.torso(48, 6, 2).hips(0, 2.4).stand(1.8, -8, 1.8, 8).head(38, .7).aim(1, 1), Ease.SMOOTH);

    /** Hands out as if to part a curtain, and through. */
    private static final Beats THROUGH = Beats
            .from(BodyPose.torso(20, 10, 2).head(12, .2))
            .to(4, BodyPose.torso(26, 16, 4).head(18, .3), Ease.SMOOTH)
            .to(7, BodyPose.torso(-4, -6, -2).head(-4, .1), Ease.SNAP)
            .to(EntropyGeometry.THROUGH + 4, BodyPose.torso(6, 0, 0), Ease.SMOOTH);

    /** Walking somebody backward by the shoulders. */
    private static final Beats WALKED = Beats
            .from(BodyPose.torso(8, 6, 0).head(4, .1).aim(1, 1))
            .to(5, BodyPose.torso(22, 8, 2).hips(0, 1).head(4, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats SHOULDERED = Beats
            .from(BodyPose.torso(22, 24, 4).hips(.2, .6).head(-6, .1))
            .to(3, BodyPose.torso(34, 52, 14).hips(.6, 1.2).head(-14, .1), Ease.SNAP)
            .hold(SHOULDER)
            .to(SHOULDER + 6, BodyPose.torso(6, 10, 2).head(-2, .1), Ease.SMOOTH);

    // ---- The tree's own

    /** A palm out to the side, and it all comes to them. */
    private static final Beats HOLD_OUT = Beats
            .from(BodyPose.torso(-2, 8, 2).hips(.4, 0).stand(.8, -3, 1.2, 2.5).head(0, .1))
            .to(5, BodyPose.torso(-6, 18, 6).hips(1, -.2).stand(.8, -3.5, 1.8, 3).head(2, .4), Ease.SMOOTH)
            .hold(13)
            .to(15, BodyPose.torso(8, 6, 8).hips(1, .2).stand(1, -4, 1.8, 3.4).head(8, .5), Ease.DRIVE)
            .to(20, BodyPose.torso(1, 4, 1).hips(.3, 0).stand(.8, -3, 1.2, 2.5), Ease.SMOOTH);

    /** Rubbed to nothing between two palms, the body following it round over the ground. */
    private static final Beats CRUMBLE = Beats
            .from(BodyPose.torso(14, 0, 0).stand(1.4, -3, 1.4, 3).head(14, .4))
            .to(6, BodyPose.torso(30, -16, -5).stand(2.2, -4, 2.2, 4).head(24, .6), Ease.SMOOTH)
            .to(14, BodyPose.torso(30, 18, 5).stand(2.2, -4, 2.2, 4).head(24, .6), Ease.SMOOTH)
            .to(22, BodyPose.torso(4, 0, 0).stand(1, -3, 1, 3).head(4, .3), Ease.SMOOTH);

    /** Shaken out of the sleeves, over the head and down. */
    private static final Beats SHAKE_OUT = Beats
            .from(BodyPose.torso(10, 0, 0).stand(1.4, -3, 1.4, 3).head(6, .2))
            .to(5, BodyPose.torso(-20, 14, 4).lift(.8).stand(1.6, -3, 1.6, 3).head(-18, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(-14, -14, -4).stand(2, -3.5, 2, 3.5).head(-14, .1), Ease.SMOOTH)
            .to(24, BodyPose.torso(6, 0, 0).stand(1.2, -3, 1.2, 3).head(4, .1), Ease.SMOOTH);

    /** Hands and toes in it. The arms take turns ({@code client/EntropyPoses}); the hips swing after them. */
    private static final BodyPose CLIMBING = BodyPose.torso(-4, 0, 0).head(-14, .1);

    // ---- The Signatures

    /** Over the heart. The gentlest thing in the whole power. */
    private static final Beats HEART = Beats
            .from(BodyPose.torso(-2, 6, 1).hips(0, .4).stand(.6, -4, .8, 3).head(0, .1).aim(1, 0))
            .to(5, BodyPose.torso(8, 28, 3).hips(.1, 1.8).stand(.6, -6.5, 1, 5).head(-4, 0).aim(1, 0), Ease.SMOOTH)
            .hold(12)
            .to(18, BodyPose.torso(-4, 4, 0).hips(0, -.4).stand(.8, -1.4, .8, 1.2).head(2, .1), Ease.SMOOTH);

    /** Standing quite straight with nothing in their hands. */
    private static final Beats WAIT = Beats
            .from(BodyPose.torso(-4, 4, 0).hips(0, -.4).stand(.8, -1.4, .8, 1.2).head(2, .1))
            .to(8, BodyPose.torso(-6, 8, 2).hips(.5, -.3).stand(.6, -1.6, 1.2, 1.4).head(6, 0), Ease.SMOOTH);

    /** One finger, after all that. */
    private static final Beats ONE_FINGER = Beats
            .from(BodyPose.torso(-6, 8, 2).hips(.5, -.3).stand(.6, -1.6, 1.2, 1.4).head(6, 0).aim(1, 0))
            .to(TAKEN_PUSH / 2F - 1, BodyPose.torso(-4, 22, 2).hips(.3, 0).stand(.6, -3.4, 1, 3).head(2, 0).aim(1, 0), Ease.SMOOTH)
            .to(TAKEN_PUSH / 2F, BodyPose.torso(3, 28, 3).hips(.2, .9).stand(.6, -4, 1, 3.6).head(2, 0).aim(1, 0), Ease.SNAP)
            .hold(TAKEN_PUSH)
            .to(TAKEN_PUSH + 10, BodyPose.torso(-3, 4, 0).stand(.6, -1.6, 1, 1.4).aim(1, 0), Ease.SMOOTH);

    /** The open hand held up to the ground out there; as the print sinks, they bear down on it. */
    private static final Beats OPEN_HAND = Beats
            .from(BodyPose.torso(-4, 10, 2).hips(0, -.4).stand(1.2, -4, 1.4, 3.5).head(0, .1))
            .to(8, BodyPose.torso(-14, 18, 5).hips(.4, -1).stand(1.8, -5, 2.2, 4.5).head(4, .1), Ease.SMOOTH)
            .to(HANDFUL_FILL, BodyPose.torso(-17, 16, 5).hips(.4, -1.4).stand(2, -5, 2.4, 5).head(6, .1), Ease.SMOOTH)
            .to(HANDFUL_SINK, BodyPose.torso(20, 24, 7).hips(.2, 1).stand(2, -7, 2.4, 6).head(-4, .1), Ease.DRIVE)
            .to(HANDFUL_SINK + 12, BodyPose.torso(26, 22, 6).hips(.2, 1.2).stand(2.2, -7.4, 2.6, 6.4).head(-6, .1), Ease.SMOOTH);

    /** Closed, and wrung downward. */
    private static final Beats FIST = Beats
            .from(BodyPose.torso(26, 22, 6).hips(.2, 1.2).stand(2.2, -7.4, 2.6, 6.4).head(-6, .1))
            .to(3, BodyPose.torso(4, 34, 4).hips(.4, -.6).stand(2, -6, 2.4, 5.4).head(0, .1), Ease.SNAP)
            .to(HANDFUL_FIST, BodyPose.torso(42, 40, 12).hips(.4, .8).stand(2.4, -8, 2.8, 7).head(-12, .1), Ease.DRIVE)
            .to(18, BodyPose.torso(16, 18, 4).stand(1.6, -5, 1.8, 4.5).head(-4, .1), Ease.SMOOTH);

    // ---- The Supers

    private static final int OUT = (int) HANDS_DOWN + EVERYTHING_OUT, BACK = OUT + EVERYTHING_STILL, HOME = BACK + EVERYTHING_BACK;
    /** Up, down onto it with both hands; held there while it runs; dead still; then hauled home hand over hand, and spent. */
    private static final Beats EVERYTHING = Beats
            .from(BodyPose.torso(10, 0, 0).stand(1.4, -3, 1.4, 3).head(10, .3))
            .to(HANDS_UP, BodyPose.torso(-22, 6, 2).lift(1.2).stand(1.6, -3, 1.6, 3).head(-20, .1), Ease.SMOOTH)
            .to(HANDS_DOWN, BodyPose.torso(76, 6, 3).stand(2.2, -8, 2.2, 8).head(6, .3), Ease.DRIVE)
            .to(HANDS_DOWN + 16, BodyPose.torso(74, 4, 2).stand(2.6, -8, 2.6, 8).head(-8, .3), Ease.SMOOTH)
            .hold(OUT)
            .to(OUT + 5, BodyPose.torso(68, 4, 2).stand(2.6, -8, 2.6, 8).head(-30, .1), Ease.SNAP)
            .hold(BACK)
            .to(BACK + 4, BodyPose.torso(50, -22, -8).hips(-.4, -2).stand(3, -7.5, 3, 8).head(-20, .2), Ease.DRIVE)
            .to(BACK + 13, BodyPose.torso(44, 22, 8).hips(.4, -2.4).stand(3, -7, 3, 8).head(-16, .2), Ease.SMOOTH)
            .to(HOME, BodyPose.torso(-12, 0, 0).hips(0, -1).stand(3, -4, 3, 4).head(-12, .1), Ease.DRIVE)
            .to(HOME + 16, BodyPose.torso(20, -4, -2).stand(2, -3, 2, 3).head(24, .5), Ease.SMOOTH);

    /** Both hands smoothing something flat, out from the middle. After that it does itself. */
    private static final Beats NOTHING = Beats
            .from(BodyPose.torso(16, 0, 0).stand(1.6, -3, 1.6, 3).head(12, .3))
            .to(12, BodyPose.torso(-9, 0, 0).hips(0, -.4).stand(3.2, -3, 3.2, 3).head(-6, .1), Ease.SMOOTH)
            .to(22, BodyPose.torso(-5, 4, 0).stand(3, -3, 3, 3).head(0, .1), Ease.SMOOTH)
            .to(30, BodyPose.torso(0, 4, 0).stand(1.4, -3, 1.4, 2.6), Ease.SMOOTH);

    /** The arms open to all of them, filling; and then it is in them, all of it, and it is heavy. */
    private static final Beats GOOD_AS_NEW = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.2, -3, 1.2, 3).head(10, .3))
            .to(OPENED, BodyPose.torso(-12, 0, 0).hips(0, -.4).stand(2.4, -3, 2.4, 3).head(-10, .1), Ease.SMOOTH)
            .to(GOOD_TAKES - 2, BodyPose.torso(-20, 0, 0).hips(0, -.8).lift(.8).stand(2.6, -3, 2.6, 3).head(-22, .1), Ease.SMOOTH)
            .to(GOOD_TAKES + 3, BodyPose.torso(42, -12, -7).hips(-.4, -.4).stand(3.4, -5, 3.4, 5).head(28, .5), Ease.SNAP)
            .to(GOOD_GIVES, BodyPose.torso(50, -16, -9).hips(-.6, -.4).stand(4, -5.4, 4, 5.4).head(32, .5), Ease.SMOOTH);

    /** Up out of that, and off their hands. */
    private static final Beats GIVES = Beats
            .from(BodyPose.torso(48, -18, -9).hips(-.6, -.8).stand(3.4, -5.4, 3.4, 5.4).head(26, .4).aim(1, 1))
            .to(5, BodyPose.torso(22, -30, -8).hips(-.4, -1.8).stand(2.4, -5.5, 2.4, 5).head(6, .1).aim(1, 1), Ease.SMOOTH)
            .to(8, BodyPose.torso(18, 22, 4).hips(.2, 2.6).stand(1, -8, 1.2, 7).head(-6, 0).aim(1, 1), Ease.DRIVE)
            .hold(13)
            .to(26, BodyPose.torso(-10, 4, 0).stand(1.2, -3, 1.2, 3).head(-12, .1), Ease.SMOOTH);

    // ---- What it costs

    /** It gets to the shoulders. They straighten as if somebody had taken hold of them, and look at their hands. */
    private static final Beats GREY = Beats
            .from(BodyPose.torso(10, -6, -3).stand(1.4, -3, 1.4, 3).head(8, .3))
            .to(4, BodyPose.torso(-17, 10, 4).lift(.8).stand(1.8, -3, 1.8, 3).head(-14, .2), Ease.SNAP)
            .to(9, BodyPose.torso(-12, 6, 3).stand(1.8, -3, 1.8, 3).head(-8, .2), Ease.SMOOTH)
            .to(16, BodyPose.torso(12, -4, 0).stand(1.6, -3, 1.6, 3).head(26, .5), Ease.SMOOTH)
            .to(24, BodyPose.torso(6, 6, 1).stand(1.2, -3.4, 1.2, 3).head(8, .2), Ease.SMOOTH);

    private static final Beats KNEES = Beats
            .from(BodyPose.torso(-6, 0, 0).stand(1.6, -3, 1.6, 3).head(-6, .1))
            .to(6, BodyPose.torso(34, -10, -8).hips(-.4, 0).stand(3.6, -6, 2.6, 6.5).head(24, .4), Ease.DRIVE)
            .to(10, BodyPose.torso(44, -8, -7).hips(-.4, 0).stand(4, -6.5, 2.8, 7).head(30, .5), Ease.SNAP)
            .to(30, BodyPose.torso(38, -6, -5).hips(-.4, 0).stand(3.8, -6.2, 2.6, 6.6).head(26, .5), Ease.SMOOTH);

    /** A statue: one foot forward, a hand held out, and not a breath. */
    private static final BodyPose STATUE = BodyPose.torso(-3, 14, 2).hips(.6, 0).stand(.6, -3.6, 1.6, 2).head(-2, .1);

    /**
     * Somebody swung at them with nothing between but two raised hands. Eyes shut, turned away, folded up small behind
     * them; it comes ({@link #AWAKENED}); nothing happens. They look. The hands come down, slowly, turned over.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(-6, -8, -2).hips(0, -.8).stand(1.4, -3.5, 1.4, 3.5).head(-2, .1))
            .to(6, BodyPose.torso(14, -22, -8).hips(-.4, -1.4).stand(2, -4.5, 2, 4.5).head(20, .6), Ease.SNAP)
            .to(AWAKENED - 2, BodyPose.torso(30, -26, -10).hips(-.6, -1.8).stand(3.2, -5, 3, 5).head(30, .7), Ease.SMOOTH)
            .to(AWAKENED, BodyPose.torso(34, -28, -11).hips(-.6, -2.2).stand(3.4, -5.2, 3.2, 5.4).head(32, .7), Ease.DRIVE)
            .hold(AWAKENED + 8)
            .to(AWAKENED + 16, BodyPose.torso(6, -6, -2).hips(0, -.6).stand(1.8, -4, 1.8, 4).head(-4, .1), Ease.SMOOTH)
            // They look at what they did it with; and then they try to get it off.
            .to(AWAKENED + 24, BodyPose.torso(12, 4, 0).stand(1.4, -3.4, 1.4, 3.4).head(30, .5), Ease.SMOOTH)
            .hold(AWAKENED + 42)
            .to(AWAKENED + EntropyWakes.RELEASES, BodyPose.torso(8, 0, 0).stand(1.2, -3, 1.2, 3).head(20, .4), Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case ENT_HEEL -> HEEL.at(age);
            case ENT_BACKHAND -> BACKHAND.at(age);
            case ENT_PALMS -> PALMS.at(age);
            case ENT_LOW -> LOW.at(age);
            case ENT_CUT -> CUT.at(age);
            case ENT_INSIDE -> SLIP.at(age);
            case ENT_ALONG -> ALONG.at(age);
            case ENT_PRINT -> PRINT.at(age);
            case ENT_KEEP -> KEEP.at(age).sway(Beats.wave(age, 34, 1.4) * Beats.settled(age, 12), 0, Beats.wave(age, 52, 1) * Beats.settled(age, 12), 0, 0);
            case ENT_VAULT -> VAULTED.at(age);
            case ENT_TRAIL -> TRAILED.at(age);
            case ENT_QUIET -> QUIET.at(age);
            case ENT_BACK -> BEHIND.at(age);
            case ENT_CATCH -> CATCHES.at(age);
            case ENT_CAUGHT -> CAUGHT.at(age);
            case ENT_SHIELD -> SHIELD.at(age).sway(Beats.wave(age, 30, 1.2) * Beats.settled(age, 6), Beats.wave(age, 47, 2) * Beats.settled(age, 6), 0, 0, 0);
            case ENT_SOFTEN -> SOFTEN.at(age);
            case ENT_SNATCH -> SNATCH.at(age);
            case ENT_STAND_IN -> STAND_IN.at(age);
            case ENT_SHAKE -> SHAKING.at(age).sway(Beats.wave(age, 9, 2.4) * Beats.settled(age, 4), 0, 0, 0, 0);
            case ENT_TAKE -> TAKES.at(age);
            case ENT_PALM_DOWN -> PALM_DOWN.at(age);
            case ENT_KNEEL -> KNEEL.at(age).sway(Beats.wave(age, 28, 1.2) * Beats.settled(age, 7), Beats.wave(age, 40, 2) * Beats.settled(age, 7), 0, 0, 0);
            case ENT_CAVE -> CAVES.at(age);
            case ENT_STOMP -> STOMPED.at(age);
            case ENT_STRIDE -> STRIDE.at(age);
            case ENT_WALL -> WALL.at(age);
            case ENT_POINT -> POINT.at(age);
            case ENT_TRIP -> TRIP.at(age);
            case ENT_KNOCK -> KNOCK.at(age);
            case ENT_HOOK -> HOOK.at(age);
            case ENT_KICK -> KICK.at(age);
            case ENT_SCRAPE -> SCRAPED.at(age);
            case ENT_THROW -> THROWN.at(age);
            case ENT_SCATTER -> SCATTER.at(age);
            // The strain of it comes in waves, one to every body the push goes on through.
            case ENT_LEAN -> LEAN.at(age).sway(Beats.wave(age, LEAN_STEP, 2) * Beats.settled(age, 6), 0, 0, 0, Beats.wave(age, LEAN_STEP, .4) * Beats.settled(age, 6));
            case ENT_THROUGH -> THROUGH.at(age);
            case ENT_WALK -> WALKED.at(age).sway(0, Beats.wave(age, 14, 5) * Beats.settled(age, 4), Beats.wave(age, 14, 2) * Beats.settled(age, 4), 0, 0);
            case ENT_SHOULDER -> SHOULDERED.at(age);
            case ENT_HOLD_OUT -> HOLD_OUT.at(age);
            case ENT_CRUMBLE -> CRUMBLE.at(age);
            case ENT_SHAKE_OUT -> SHAKE_OUT.at(age).sway(0, Beats.wave(age, 3.4F, 5) * Beats.jolt(age, 5, 15), 0, 0, 0);
            case ENT_CLIMB -> CLIMBING.sway(0, Beats.wave(age, 20, 9), Beats.wave(age, 20, 5), Beats.wave(age, 20, .5), 0);
            case ENT_HEART -> HEART.at(age);
            case ENT_WAIT -> WAIT.at(age).sway(Beats.wave(age, 44, .8) * Beats.settled(age, 8), 0, 0, 0, 0);
            case ENT_ONE_FINGER -> ONE_FINGER.at(age);
            case ENT_OPEN_HAND -> OPEN_HAND.at(age).sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, HANDFUL_SINK + 12), 0, 0, 0, 0);
            case ENT_FIST -> FIST.at(age);
            case ENT_EVERYTHING -> EVERYTHING.at(age);
            case ENT_NOTHING -> NOTHING.at(age);
            case ENT_GOOD -> GOOD_AS_NEW.at(age).sway(Beats.wave(age, 3.2F, .9) * Beats.settled(age, GOOD_TAKES + 3), 0, 0, 0, 0);
            case ENT_GIVE -> GIVES.at(age);
            case ENT_GREY -> GREY.at(age);
            case ENT_KNEES -> KNEES.at(age).sway(Beats.wave(age, 16, 2) * Beats.settled(age, 10), 0, 0, 0, 0);
            case ENT_STATUE -> STATUE;
            case ENT_AWAKEN -> AWAKEN.at(age).sway(age > 6 && age < AWAKENED ? Beats.wave(age, 3.1F, .3 + .9 * Beats.between(age, 6, AWAKENED)) : age > AWAKENED + 23 && age < AWAKENED + 43 ? Beats.wave(age, 5, 1.6) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
