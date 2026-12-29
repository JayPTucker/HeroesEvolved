package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How somebody moves who's got one part that isn't theirs, and has just found out what it weighs. Four families: <b>the shrug</b>, a part's
 * about to change, and that shoulder or hip rolls and the head turns to look at it; <b>the heft</b>, it's too heavy for them and the whole
 * of them goes with it, hips first, the other arm out wide; <b>the tuck</b>, everything in, knees up, chin down, as small as they'll go;
 * and <b>the fit</b>, afterwards, foot to foot, trying it on. They never strike a pose: they're always a beat behind whatever the part
 * wants. A blow's shrug is over in a tick and a half and it lands on {@link PartGeometry#HITS}. The arms are {@code client/ShapePoses}',
 * on the same beats.
 */
public final class ShapeMotion {
    /** Fingers at the temple by here. */
    public static final float STUDIED = 4;
    /** The palm up before the face by here, drawn down over it by {@code SWEPT}. */
    public static final float FACED = 3, SWEPT = 11;
    /** The part's dragged back until here; the blow's in by here; what's left of it carries them on until here. */
    public static final float SHRUGGED = 1.5F, HIT = PartGeometry.HITS, ON = 7;
    /** Shut by here. */
    public static final float TUCKED = 3;
    /** Got hold of whoever's still swinging by here, and over they go by {@link PartGeometry#OVERS}. */
    public static final float CAUGHT = 1.5F;
    /** Reared up by here, held until {@code REARED}, dropped by {@code DROPPED}. */
    public static final float FLUNG = 4, REARED = 16, DROPPED = 22;
    /** The awakening: curled round a hand at the temple for its charge (in ticks); then it unrolls, and they try it on. */
    public static final int AWAKENED = 30;
    public static final float AWAKE_OPEN = AWAKENED + 5, AWAKE_SETTLED = AWAKENED + 24;

    private ShapeMotion() {}

    /** Not quite at home: one shoulder a little high, the weight on one hip. Where everything comes back to. */
    private static final BodyPose UNEASY = BodyPose.torso(4, 0, 4).hips(.5, 0).head(2, 0).stand(1, -1, 1, 1);
    /** Curled up round a change, the near shoulder hiked higher than the other. */
    private static final BodyPose CURLED = BodyPose.torso(20, -6, 10).hips(.3, -.5).head(14, 0).stand(1.5, -1.5, 1, 1.5);
    /** The arm that isn't theirs, hanging: it's pulling them down on that side, and they're looking at it. */
    private static final BodyPose LOOKING = BodyPose.torso(5, -24, 12).hips(.6, -.3).stand(1.5, -2, 1.5, 2.5).head(12, 1);

    // ---- The fit
    /** An arm, a leg: turned this way and that, a roll of the neck. */
    private static final Beats FIT = Beats
            .from(LOOKING)
            .to(4, BodyPose.torso(8, -18, 14).hips(1, 0).stand(1.5, -1.5, 1.5, 2).head(16, 1), Ease.SMOOTH)
            .to(10, BodyPose.torso(-3, 10, -6).hips(-.8, .2).stand(1.5, -1.5, 1.5, 1.5).head(-6, .4), Ease.SMOOTH)
            .to(17, UNEASY, Ease.SMOOTH);
    /** The head cocked to the hand at the temple, the weight dropped on one hip, watching. */
    private static final Beats STUDY = Beats
            .from(UNEASY)
            .to(STUDIED, BodyPose.torso(2, 8, 6).hips(1, 0).head(-4, .5).stand(.5, -1, 1.5, 1.5), Ease.SMOOTH);
    /** Curled down under the hand as it draws the new face, then unrolled through it, chin up. */
    private static final Beats SWEEP = Beats
            .from(UNEASY)
            .to(FACED, BodyPose.torso(-4, 0, 6).head(-10, 0).stand(1, -1, 1, 1), Ease.SMOOTH)
            .to(SWEPT * .6F, CURLED, Ease.SMOOTH)
            .to(SWEPT + 3, BodyPose.torso(-6, 0, -4).hips(-.4, .2).head(-6, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);
    /** Leaning in over the palm, the head tipped to the creature as its shape is taken. */
    private static final Beats TOUCH = Beats
            .from(UNEASY)
            .to(3, BodyPose.torso(16, 12, 4).hips(0, .6).head(6, .4).stand(1, -3, 1, 2.5).aim(1, 0), Ease.SMOOTH);
    /** Curled, then the chest thrown back out of the old one, one shoulder first; then loose again. */
    private static final Beats SHED_OUT = Beats
            .from(CURLED)
            .to(3, BodyPose.torso(-16, 0, -8).hips(-.5, .4).head(-14, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SNAP)
            .hold(7)
            .to(13, UNEASY, Ease.SMOOTH);
    /** Here, have this: down off one shoulder, and pushed across to them. */
    private static final Beats LEND = Beats
            .from(LOOKING)
            .to(3, BodyPose.torso(14, 26, -6).hips(-.2, 1.4).stand(1.2, 3, 1.5, -3).head(0, .1).aim(1, 0), Ease.SNAP)
            .hold(7)
            .to(14, UNEASY, Ease.SMOOTH);

    // ---- The heft: an arm
    /** It drags them round behind it, and then it goes, and they go. */
    private static final Beats CLUB = Beats
            .from(LOOKING)
            .to(SHRUGGED, BodyPose.torso(-4, -40, 17).hips(1.2, -1.2).stand(2, -4, 2, 3).head(6, .7), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(26, 40, -13).hips(-.4, 2.8).stand(1.5, 5.5, 2.2, -4.5).head(-6, .1).aim(.4, 0), Ease.DRIVE)
            .to(ON, BodyPose.torso(33, 56, -17).hips(-1.2, 3).stand(1.5, 5.5, 2.5, -4.5).head(4, .5), Ease.SMOOTH)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Up on the toes, and all of it raked down across. */
    private static final Beats CLAW = Beats
            .from(BodyPose.torso(-4, -20, 10).stand(1.4, -2, 1.4, 2).head(6, .8))
            .to(SHRUGGED, BodyPose.torso(-13, -32, 12).hips(.6, -.6).lift(.7).stand(1.6, -3, 1.6, 2.5).head(-2, .4), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(31, 30, -9).hips(-.2, 2.2).stand(1.5, 4, 2, -4).head(-14, .1), Ease.DRIVE)
            .to(ON, BodyPose.torso(38, 42, -12).hips(-.6, 2.2).stand(1.6, 4, 2, -4).head(-10, .3), Ease.SMOOTH)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Cracked from the hips like a rope; then hauled in, hand over hand, sitting back on it. */
    private static final Beats TENTACLE = Beats
            .from(LOOKING)
            .to(SHRUGGED, BodyPose.torso(9, -46, 8).hips(.8, -1.6).stand(1.6, -4.5, 1.6, 3).head(2, .3), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(17, 32, -5).hips(-.2, 2.2).stand(1.4, 4.5, 1.8, -4).head(-4, .1).aim(1, 0), Ease.SNAP)
            .to(6, BodyPose.torso(13, 28, -4).hips(-.2, 1.8).stand(1.4, 4.5, 1.8, -4).head(-2, .1).aim(1, 0), Ease.SMOOTH)
            .to(9, BodyPose.torso(-16, -26, 5).hips(.4, -2).stand(1.8, 4, 2.4, -3.5).head(6, .1), Ease.SNAP)
            .to(15, UNEASY, Ease.SMOOTH);
    /** Hanging from it, all of them a rope's length behind the hand. */
    private static final Beats REEL = Beats
            .from(BodyPose.torso(-8, -20, 8).head(-10, .2).aim(1, 0))
            .to(2, BodyPose.torso(-6, 38, 10).hips(0, .6).head(-14, .1).aim(1, 0), Ease.SNAP)
            .to(9, BodyPose.torso(16, 26, 6).hips(0, -.4).head(-12, .1).aim(1, 0), Ease.SMOOTH);
    /** Across them as they go by, from the other hip, without breaking step. */
    private static final Beats BACKHAND = Beats
            .from(BodyPose.torso(14, 34, -8).head(4, .3))
            .to(SHRUGGED, BodyPose.torso(17, 48, -12).hips(-.6, .4).head(4, .3), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(6, -34, 12).hips(.8, .6).head(-4, .2), Ease.DRIVE)
            .to(ON + 1, BodyPose.torso(2, -46, 14).hips(1, .2).head(0, .5), Ease.SMOOTH)
            .to(14, BodyPose.torso(6, 0, 0), Ease.SMOOTH);
    /** Down on their haunches, chin on the other arm, and one small hand doing something. */
    private static final Beats CLEVER = Beats
            .from(UNEASY)
            .to(HIT, BodyPose.torso(25, 14, -9).hips(-.6, .8).stand(3.6, 2, 3.6, -3).head(-6, .4).aim(1, 0), Ease.SMOOTH)
            .hold(8)
            .to(14, UNEASY, Ease.SMOOTH);
    /** By the wrist; under it; and it's going over whether anybody likes it or not. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(6, 26, 0).hips(0, 1).stand(1.5, 3, 1.5, -3).head(0, .1).aim(1, 0))
            .to(CAUGHT, BodyPose.torso(20, -30, 14).hips(.6, 1.2).stand(3, 1.5, 3, -2).head(8, .6), Ease.SNAP)
            .to(PartGeometry.OVERS, BodyPose.torso(54, 40, -14).hips(-.6, -1.4).stand(3.6, 2, 3.6, -3).head(10, .3), Ease.DRIVE)
            .hold(10)
            .to(18, UNEASY, Ease.SMOOTH);
    /** The one that's a mistake to stand under: both, from up there. */
    private static final Beats SLAM = Beats
            .from(UNEASY)
            .to(3, BodyPose.torso(-14, 0, 4).hips(0, .2).head(-12, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .to(6, BodyPose.torso(36, 0, -6).hips(0, -.5).head(-18, 0).stand(1.5, -2.5, 1.5, 2.5), Ease.SNAP)
            .hold(10)
            .to(16, UNEASY, Ease.SMOOTH);

    // ---- The heft: legs
    /** They know how to do this. Whoever's on top of them is hanging on. */
    private static final Beats LEAP = Beats
            .from(BodyPose.torso(38, 0, 8).hips(0, -.8).stand(3.4, -1, 3.4, 1).head(-20, 0))
            .to(2.5F, BodyPose.torso(-20, 12, -6).hips(0, 2.4).head(-6, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(-6, 4, 4).hips(0, .8).head(6, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(14, 0, 0).head(12, 0), Ease.SMOOTH);
    /** All the way down into it, and one hand for the ground. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(30, 0, 6).hips(0, -.8).stand(4, -1.5, 4, 2).head(-8, 0))
            .to(2, BodyPose.torso(48, 14, 10).hips(.5, -1.2).stand(5.4, -2, 5.4, 2.5).head(-26, .1), Ease.SNAP)
            .to(4, BodyPose.torso(44, 12, 8).hips(.4, -1).stand(5, -2, 5, 2.5).head(-24, .1), Ease.SMOOTH)
            .to(12, UNEASY, Ease.SMOOTH);
    /** Arched, then level, all of it loose: they'll land the right way up. */
    private static final Beats CAT = Beats
            .from(BodyPose.torso(-14, 20, 14).head(-6, .4))
            .to(4, BodyPose.torso(42, -14, -8).hips(0, -.8).head(-30, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(34, 0, 0).hips(0, -.6).head(-26, 0), Ease.SMOOTH);
    /** On all four, head up. It rocks (see {@link #body}). */
    private static final Beats GALLOP = Beats
            .from(BodyPose.torso(58, 0, 0).hips(0, -1.6).head(-44, 0));
    /** Hands on the ground, look back past an elbow, and both of them out behind. */
    private static final Beats KICK = Beats
            .from(BodyPose.torso(46, 20, 0).hips(0, -1).head(-10, 1))
            .to(2, BodyPose.torso(74, 10, 0).hips(0, -2.4).lift(2).head(10, 1), Ease.DRIVE).hold(5)
            .to(14, UNEASY, Ease.SMOOTH);
    /** One beat: down through it, and they come up. */
    private static final Beats FLAP = Beats
            .from(BodyPose.torso(-8, 0, 0).head(-8, 0))
            .to(3, BodyPose.torso(20, 0, 0).hips(0, -.6).head(-18, 0), Ease.SNAP)
            .to(9, BodyPose.torso(10, 0, 0).head(-14, 0), Ease.SMOOTH);

    // ---- The tuck
    /** In. All of it. */
    private static final Beats TUCK = Beats
            .from(CURLED)
            .to(TUCKED, BodyPose.torso(62, 0, 5).hips(0, -1.4).stand(5.6, -1, 5.6, 1).head(38, 0), Ease.SNAP);
    /** As small as that, and turning over. The turning's {@code FightingStylePoseRenderer}'s. */
    private static final Beats ROLL = Beats
            .from(BodyPose.torso(66, 0, 0).hips(0, -1.8).head(44, 0));
    /** Round, arms and legs out of the way of it, and no idea which way up. */
    private static final Beats BALL = Beats
            .from(BodyPose.torso(44, 0, 0).hips(0, -1).head(30, 0))
            .to(5, BodyPose.torso(26, 0, 0).head(16, 0), Ease.SMOOTH);
    /** Arms in, chin in, elbows out of it, straight through the middle. */
    private static final Beats BRISTLE = Beats
            .from(BodyPose.torso(20, 0, 0).head(16, 0))
            .to(2, BodyPose.torso(37, -10, 6).hips(0, .8).head(-10, 0), Ease.SNAP);
    /** After a dodge: up, square on, head on one side; and it's them. Whatever they do next, so do you. */
    private static final Beats REFLECT = Beats
            .from(CURLED)
            .to(2.5F, BodyPose.torso(-7, 0, -9).hips(-.6, .4).lift(.4).stand(2, -1, 2, 1).head(4, 0), Ease.SNAP)
            .hold(11)
            .to(16, UNEASY, Ease.SMOOTH);
    private static final Beats GUARD = Beats
            .from(UNEASY)
            .to(3, CURLED, Ease.SNAP)
            .hold(12)
            .to(18, UNEASY, Ease.SMOOTH);

    // ---- The heft: a head
    /** The neck goes, and the rest of them is on the end of it. */
    private static final Beats BITE = Beats
            .from(BodyPose.torso(-6, 0, 10).hips(0, -.6).stand(1.6, -2.5, 1.6, 2.5).head(8, 0))
            .to(SHRUGGED + .5F, BodyPose.torso(-15, 8, 12).hips(0, -1.4).stand(1.8, -3, 1.8, 2.5).head(-14, 0), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(48, 0, -5).hips(0, 3).stand(2, 4, 2, -4).head(-36, 0), Ease.DRIVE)
            .to(5.2F, BodyPose.torso(42, 14, 12).hips(.4, 2.2).stand(2, 4, 2, -4).head(-28, .6), Ease.SNAP)
            .to(6.6F, BodyPose.torso(42, -14, -12).hips(-.4, 2.2).stand(2, 4, 2, -4).head(-28, .6), Ease.SNAP)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Down behind the horns, and up through whoever it is. */
    private static final Beats BUTT = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -.8).stand(1.8, -3, 1.8, 2.5).head(26, 0))
            .to(SHRUGGED + .5F, BodyPose.torso(34, 0, 0).hips(0, -1.6).stand(2.2, -3.5, 2.2, 3).head(34, 0), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(38, 0, 0).hips(0, 3.2).stand(1.6, 4.5, 1.6, -4.5).head(4, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(10, 0, 0).hips(0, 2.4).stand(1.6, 4, 1.6, -4).head(-34, 0), Ease.SNAP)
            .to(13, UNEASY, Ease.SMOOTH);
    /** A breath, right down to the hips; and all of it out of the top. */
    private static final Beats SHRIEK = Beats
            .from(BodyPose.torso(-4, 0, 6).head(6, 0).stand(1.8, -2, 1.8, 2))
            .to(SHRUGGED + 1, BodyPose.torso(-24, 0, 5).hips(0, .8).lift(.5).stand(2, -2.5, 2, 2.5).head(-22, 0), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(33, 0, 0).hips(0, -1).stand(2.6, 3, 2.6, -3).head(-30, 0), Ease.SNAP)
            .hold(9)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Head first, and that's all there is to it. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(24, 0, 0).head(20, 0))
            .to(3, BodyPose.torso(68, 0, 0).hips(0, -1).head(12, 0), Ease.SNAP);
    private static final Beats RAM = Beats
            .from(BodyPose.torso(36, 0, 0).hips(0, .4).head(16, 0))
            .to(3, BodyPose.torso(47, 0, 4).hips(0, .8).head(6, 0), Ease.SMOOTH);
    /** Head back, and one long note. */
    private static final Beats CALL = Beats
            .from(BodyPose.torso(10, 0, 4).head(10, 0).stand(1.5, -1.5, 1.5, 1.5))
            .to(5, BodyPose.torso(-19, 6, 5).hips(.3, .9).stand(1.8, -2, 1.8, 2).head(-44, 0), Ease.SMOOTH)
            .hold(12)
            .to(18, UNEASY, Ease.SMOOTH);
    /** Reared up and back as the arms fling wide, crooked, one shoulder high; then dropped. */
    private static final Beats NIGHTMARE = Beats
            .from(CURLED)
            .to(FLUNG, BodyPose.torso(-18, 0, -10).hips(.4, .3).head(-16, 0).stand(1.5, -2, 1.5, 2), Ease.SNAP)
            .hold(REARED)
            .to(DROPPED, UNEASY, Ease.SMOOTH);

    // ---- All of them
    /** Everything they've got, coming out one after another, each of them a surprise. */
    private static final Beats MENAGERIE = Beats
            .from(CURLED)
            .to(3, BodyPose.torso(10, -34, 18).hips(1.2, 0).stand(2.4, -3, 2.4, 3).head(12, 1), Ease.SNAP)
            .to(7, BodyPose.torso(6, 34, -18).hips(-1.2, .4).stand(3, 3, 3, -3).head(12, 1), Ease.SNAP)
            .to(11, BodyPose.torso(-21, 0, 6).hips(0, .8).lift(1).stand(3.6, -3, 3.6, 3).head(-22, 0), Ease.SNAP)
            .hold(15)
            .to(20, UNEASY, Ease.SMOOTH);
    /** The worst parts of all of them. It takes some standing up in. */
    private static final Beats APEX = Beats
            .from(CURLED)
            .to(8, BodyPose.torso(52, 0, 12).hips(0, -1.4).stand(5, -2, 5, 2.5).head(34, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(-20, 0, -4).hips(0, .8).lift(1).stand(4.4, -3, 4.4, 3).head(-24, 0), Ease.DRIVE)
            .hold(18)
            .to(24, BodyPose.torso(16, 0, 0).stand(3, -2.5, 3, 3).head(-10, 0), Ease.SMOOTH);
    /** Curled tighter round a hand at the temple until the change takes; then unrolled through it, and tried on. */
    private static final Beats AWAKEN = Beats
            .from(UNEASY)
            .to(AWAKENED * .7F, BodyPose.torso(26, -8, 14).hips(.3, -.6).head(18, 0).stand(1.5, -1.5, 1, 1.5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKE_OPEN, BodyPose.torso(-12, 0, -6).hips(-.4, .4).head(-12, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH)
            .to(AWAKENED + 14, LOOKING, Ease.SMOOTH)
            .to(AWAKE_SETTLED, UNEASY, Ease.SMOOTH);

    // ---- Changeling: a blow of the style's in by two ticks
    /** A pat. That's all it was. */
    private static final Beats PAW = Beats
            .from(BodyPose.torso(-2, -14, 9).hips(.6, -.4).stand(1.4, -2, 1.4, 2).head(-2, .1))
            .to(1.5F, BodyPose.torso(7, 21, -4).hips(-.2, .9).stand(1.4, 2, 1.4, -2).head(0, .1), Ease.SNAP)
            .to(9, UNEASY, Ease.SMOOTH);
    /** The other one: from down by the knee, up and across. */
    private static final Beats RAKE = Beats
            .from(BodyPose.torso(27, 20, -8).hips(-.6, 0).stand(2, 2, 2, -2.5).head(-14, .1))
            .to(2, BodyPose.torso(-10, -34, 7).hips(.2, 1.4).lift(.4).stand(2, -3, 1.6, 3.5).head(4, .1), Ease.DRIVE)
            .to(10, UNEASY, Ease.SMOOTH);
    /** Knee up to the chest; and there's a horse on the end of it. */
    private static final Beats HOOF = Beats
            .from(BodyPose.torso(20, -12, 0).hips(-.6, -.4).head(-8, .1))
            .to(2, BodyPose.torso(-24, 18, -10).hips(-.4, 1.8).head(16, .1), Ease.DRIVE)
            .to(5, BodyPose.torso(-18, 14, -8).hips(-.4, 1.2).head(12, .1), Ease.SMOOTH)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Down on one hand, and round. The turn's {@code FightingStylePoseRenderer}'s. */
    private static final Beats TAIL = Beats
            .from(BodyPose.torso(40, -10, 0).hips(0, -.8).stand(4.4, -1, 4.4, 1).head(-20, .1))
            .to(2, BodyPose.torso(50, 0, 10).hips(.4, -1.2).stand(5.6, -1, 5.6, 1).head(-28, 0), Ease.SNAP).hold(7)
            .to(14, UNEASY, Ease.SMOOTH);
    /** Up, and up, and then down with both. */
    private static final Beats BEAR = Beats
            .from(BodyPose.torso(-20, 0, 5).hips(0, .6).stand(2.4, -3, 2.4, 3).head(12, 0))
            .to(1, BodyPose.torso(-25, 0, 5).hips(0, .4).lift(1).stand(2.4, -3, 2.4, 3).head(16, 0), Ease.SMOOTH)
            .to(3, BodyPose.torso(44, 8, -6).hips(0, 2.6).stand(2.6, 4.5, 2.6, -4).head(-22, .1), Ease.DRIVE)
            .to(7, BodyPose.torso(50, 12, -8).hips(0, 2.4).stand(2.8, 4.5, 2.8, -4).head(-24, .1), Ease.SMOOTH)
            .to(16, UNEASY, Ease.SMOOTH);
    /** Down, and gone. */
    private static final Beats SMALL = Beats
            .from(BodyPose.torso(50, 0, 0).hips(0, -1).head(-30, 0))
            .to(2, BodyPose.torso(64, 0, 0).hips(0, -1.8).head(-44, 0), Ease.SNAP)
            .to(12, UNEASY, Ease.SMOOTH);

    /** Trying the new weight: the hips rocking side to side from {@code from}, dying away over a second. */
    private static BodyPose rocking(BodyPose pose, float age, float from) {
        double rock = Beats.settled(age, from) * (1 - Beats.between(age, from + 4, from + 24));
        return pose.sway(0, 0, Beats.wave(age, 14, 4 * rock), Beats.wave(age, 14, .8 * rock), 0);
    }
    /** How much of a stride a gallop's in: the back goes down as the front comes up. */
    public static float stride(float age) { return Beats.wave(age, 8, 1) > 0 ? (float) Beats.wave(age, 8, 1) : (float) (.7 * Beats.wave(age, 8, 1)); }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SHIFT_FIT -> rocking(FIT.at(age), age, 6);
            case SHIFT_STUDY -> STUDY.at(age).sway(Beats.wave(age, 7, 1.5) * Beats.settled(age, STUDIED - 2), 0, 0, 0, 0);
            case SHIFT_SWEEP -> rocking(SWEEP.at(age), age, SWEPT);
            case SHIFT_TOUCH -> TOUCH.at(age);
            case SHIFT_SHED -> rocking(SHED_OUT.at(age), age, 7);
            case SHIFT_LEND -> LEND.at(age);
            case SHIFT_CLUB -> CLUB.at(age);
            case SHIFT_CLUB_LEFT -> CLUB.at(age).mirrored();
            case SHIFT_CLAW -> CLAW.at(age);
            case SHIFT_CLAW_LEFT -> CLAW.at(age).mirrored();
            case SHIFT_TENTACLE, SHIFT_LUNGE -> TENTACLE.at(age);
            case SHIFT_TENTACLE_LEFT -> TENTACLE.at(age).mirrored();
            case SHIFT_REEL -> REEL.at(age).sway(0, 0, Beats.wave(age, 9, 4), 0, 0);
            case SHIFT_BACKHAND -> BACKHAND.at(age);
            case SHIFT_CLEVER -> CLEVER.at(age).sway(0, 0, 0, 0, Beats.wave(age, 3, 1.4) * Beats.settled(age, 3) * (1 - Beats.settled(age, 8)));
            case SHIFT_THROW -> THROW.at(age);
            case SHIFT_SLAM -> SLAM.at(age);
            case SHIFT_LEAP -> LEAP.at(age);
            case SHIFT_LAND -> LAND.at(age);
            case SHIFT_CAT -> CAT.at(age).sway(0, Beats.wave(age, 13, 6), Beats.wave(age, 11, 4), 0, 0);
            case SHIFT_GALLOP -> GALLOP.at(age).sway(9 * stride(age), 0, 0, 0, -8 * stride(age));
            case SHIFT_KICK -> KICK.at(age);
            case SHIFT_FLAP -> FLAP.at(age);
            case SHIFT_TUCK -> TUCK.at(age).sway(Beats.wave(age, 26, 1), 0, 0, 0, 0);
            case SHIFT_ROLL -> ROLL.at(age);
            case SHIFT_BALL -> BALL.at(age).sway(0, 0, Beats.wave(age, 8, 6), 0, 0);
            case SHIFT_BRISTLE -> BRISTLE.at(age);
            case SHIFT_REFLECT -> REFLECT.at(age);
            case SHIFT_GUARD -> GUARD.at(age);
            case SHIFT_BITE -> BITE.at(age);
            case SHIFT_BUTT -> BUTT.at(age);
            case SHIFT_SHRIEK -> SHRIEK.at(age).sway(0, 0, 0, 0, Beats.wave(age, 1.7F, 2.4) * Beats.between(age, HIT, HIT + 1) * (1 - Beats.between(age, 8, 10)));
            case SHIFT_DIVE -> DIVE.at(age);
            case SHIFT_RAM -> RAM.at(age);
            case SHIFT_CALL -> CALL.at(age);
            case SHIFT_NIGHTMARE -> NIGHTMARE.at(age).sway(0, 0, Beats.wave(age, 2.3F, 2) * Beats.between(age, FLUNG, REARED), 0, 0);
            case SHIFT_MENAGERIE -> MENAGERIE.at(age);
            case SHIFT_APEX -> APEX.at(age).sway(0, 0, Beats.wave(age, 3, 3) * Beats.between(age, 2, 8) * (1 - Beats.between(age, 8, 11)), 0, 0);
            case SHIFT_PAW -> PAW.at(age);
            case SHIFT_RAKE -> RAKE.at(age);
            case SHIFT_HOOF -> HOOF.at(age);
            case SHIFT_TAIL -> TAIL.at(age);
            case SHIFT_BEAR -> BEAR.at(age);
            case SHIFT_SMALL, SHIFT_SMALL_LEFT, SHIFT_SMALL_RIGHT -> SMALL.at(age);
            case SHIFT_AWAKEN -> {
                if (age >= AWAKENED) yield rocking(AWAKEN.at(age), age, AWAKE_OPEN);
                // The shoulders hitch up unevenly, harder as the change comes.
                double hitch = 1 + 3 * Beats.between(age, 0, AWAKENED);
                yield AWAKEN.at(age).sway(0, 0, Beats.wave(age, 9, hitch), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
