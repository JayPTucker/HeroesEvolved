package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How somebody moves who'd sooner you hadn't noticed: they've put a hand up, and it turns out there was a wall there. Nothing
 * is swung. Nothing's wound up where you'd see it. Four families: <b>the hold</b>, one flat palm on an arm that's never quite
 * straight, and a little more bent each time something hits what's in front of it; <b>the press</b>, slow, off the back foot,
 * with all their weight gone into something that isn't there; <b>the fold</b>, drawn in and turned edge-on until there's
 * nothing left to look at; and <b>nothing</b>, two fingers, a foot put down on air, or only standing still. They never throw
 * a fist, and they never hurry. The arms are {@code client/ForcePoses}', on the same beats.
 */
public final class ForceMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.5F;
    /** Crushing a bubble: the hands have closed by here. */
    public static final float CLOSED = 8;
    /** The awakening: sheltered behind crossed forearms until here (the awakening's charge, in ticks), then thrown open. */
    public static final int AWAKENED = 40;
    /** The nova an Ultimate or a Bastion ends in: open by here. */
    public static final float OPENED = 2.5F;

    /** Where the fighting comes back to: side-on, upright, a palm between them and it. */
    private static final BodyPose GUARD = BodyPose.torso(2, -16, 0).hips(-.2, -.5).stand(1.5, -3, 1.5, 3).head(2, .2);
    /** Standing as if nothing's going on. */
    private static final BodyPose STILL = BodyPose.torso(0, -4, 0).stand(1, -1, 1, 1);

    // ---- The hold.
    /** One flat palm, side-on, and the weight behind it: it's leaning on them already. */
    private static final Beats HOLD = Beats
            .from(BodyPose.torso(2, 6, 0).stand(1.5, -2, 1.5, 2))
            .to(3, BodyPose.torso(4, 24, 2).hips(.2, -.4).stand(1.5, -3.5, 1.5, 4.5).head(2, .3).aim(1, 0), Ease.SMOOTH);
    /** It's been hit. An inch, and it comes back. */
    private static final Beats GIVE = Beats
            .from(BodyPose.torso(4, 24, 2).stand(1.5, -3.5, 1.5, 4.5).aim(1, 0))
            .to(1.2F, BodyPose.torso(-6, 14, -2).hips(-.2, -1.3).stand(1.5, -3.5, 1.5, 5).head(4, .1).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(4, 24, 2).hips(.2, -.4).stand(1.5, -3.5, 1.5, 4.5).head(2, .3).aim(1, 0), Ease.SMOOTH);
    /** It's broken, and they go back with it: a long step, chest open, chin down. */
    private static final Beats KNOCKED = Beats
            .from(BodyPose.torso(0, 16, 0).stand(1.5, -3, 1.5, 4))
            .to(1.5F, BodyPose.torso(-24, -14, -8).hips(-.6, -2.4).lift(.3).stand(2, -5, 2, 5).head(18, .1), Ease.SNAP)
            .to(5, BodyPose.torso(-14, -10, -5).hips(-.4, -1.8).stand(2, -4, 2, 5).head(12, .2), Ease.SMOOTH)
            .to(12, BodyPose.torso(4, 0, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH);
    /** A shoulder behind it, and going. */
    private static final Beats RUN = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(15, -38, -5).hips(0, .5).head(-8, .2), Ease.SNAP);
    /** Down with both hands, like something with corners, and up again without a sound. */
    private static final Beats SET = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(30, 0, 0).hips(0, -1).stand(2.5, -3, 2.5, 2).head(-12, 0), Ease.SMOOTH)
            .to(8, BodyPose.torso(20, 6, 0).hips(0, -.8).stand(2.5, -3, 2.5, 2).head(-8, .1), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);
    /** Leaned back out of the way, with one hand left where they were. */
    private static final Beats SORE = Beats
            .from(BodyPose.torso(-4, 0, -4))
            .to(1.5F, BodyPose.torso(-14, 26, -10).hips(-.8, -1).stand(2, -3, 1.5, 4).head(6, .3).aim(1, 0), Ease.SNAP).hold(5)
            .to(12, STILL, Ease.SMOOTH);
    /** Hanging from one hand, all the length of them. */
    private static final Beats PARASOL = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(4, BodyPose.torso(-6, 8, 9).lift(.4).head(14, .2), Ease.SMOOTH);

    // ---- The press.
    /** Turned away over the back hip, the plate held flat behind it. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(5, BodyPose.torso(8, -46, -4).hips(-.3, -1.1).stand(1.5, -3.5, 2, 4).head(0, .5), Ease.SMOOTH);
    /** And round, flat, and the hips have already gone. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(8, -46, -4).hips(-.3, -1.1).stand(1.5, -3.5, 2, 4).head(0, .5))
            .to(1.8F, BodyPose.torso(12, 40, 4).hips(.3, 1.5).stand(1.5, 3.5, 1.5, -4.5).head(-2, .4), Ease.DRIVE)
            .to(6, BodyPose.torso(16, 52, 6).hips(.3, 1.6).stand(1.5, 3, 1.5, -5).head(2, .4), Ease.SMOOTH)
            .to(14, STILL, Ease.SMOOTH);
    /** From the knees, slowly, because somebody's standing on it. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(26, 0, 0).hips(0, -1.6).stand(3, -2.5, 3, 2).head(-14, 0))
            .to(3, BodyPose.torso(32, 0, 0).hips(0, -1.8).lift(-1).stand(3, -2.5, 3, 2).head(-16, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(-8, 0, 0).hips(0, .4).lift(.4).stand(3, -2, 3, 2).head(-18, .1), Ease.SMOOTH)
            .to(24, STILL, Ease.SMOOTH);
    /** Up, and down on it with both feet. */
    private static final Beats STAMP = Beats
            .from(BodyPose.torso(20, 0, 0).head(8, .1))
            .to(1.5F, BodyPose.torso(-6, 0, 0).lift(.6).head(16, .2), Ease.SNAP)
            .to(12, BodyPose.torso(2, 0, 0), Ease.SMOOTH);
    /** Everything they weigh, slowly, and then a bit further. */
    private static final Beats SHOVE = Beats
            .from(BodyPose.torso(-6, 0, 0).hips(0, -1.8).stand(2, -4, 2, 5).head(4, .2))
            .to(3, BodyPose.torso(20, 6, 0).hips(0, 1.8).stand(1.5, -5.5, 2, 6).head(-10, .1).aim(1, 1), Ease.DRIVE)
            .to(8, BodyPose.torso(26, 8, 0).hips(0, 2.4).stand(1.5, -5, 2, 7).head(-14, .1).aim(1, 1), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);
    /** Taken on the one hand, round through the shoulders, and out of the other. */
    private static final Beats HANDBACK = Beats
            .from(BodyPose.torso(-6, 34, -4).hips(-.2, -1.2).stand(1.5, -3, 1.5, 4))
            .to(3, BodyPose.torso(10, -34, 4).hips(.2, 1.4).stand(1.5, 4, 1.5, -4).head(0, .3).aim(0, 1), Ease.DRIVE)
            .to(7, BodyPose.torso(13, -42, 5).hips(.2, 1.7).stand(1.5, 4, 1.5, -5).head(0, .3).aim(0, 1), Ease.SMOOTH)
            .to(14, STILL, Ease.SMOOTH);

    // ---- The fold.
    /** Turned edge-on, chin down, shoulders in, until there isn't a front to them. */
    private static final Beats FOLD = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(5, BodyPose.torso(10, 56, 0).hips(0, -.3).stand(.4, -1.5, .4, 1.5).head(12, .6), Ease.SMOOTH)
            .to(9, BodyPose.torso(12, 60, 0).hips(0, -.4).stand(.4, -1.5, .4, 1.5).head(14, .6), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);
    /** Knees to the chest, and the head down on them. */
    private static final Beats CURL = Beats
            .from(BodyPose.torso(10, 0, 0))
            .to(4, BodyPose.torso(48, 0, 0).hips(0, -.6).head(26, .1), Ease.SNAP);
    /** Everything of theirs comes back to the middle of them. */
    private static final Beats GATHER = Beats
            .from(BodyPose.torso(-6, 0, 0).stand(1.5, -2, 1.5, 2))
            .to(6, BodyPose.torso(18, 0, 0).hips(0, -.8).lift(-.5).stand(1, -1.5, 1, 1.5).head(16, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(24, 0, 0).hips(0, -1).lift(-.8).stand(1, -1.5, 1, 1.5).head(20, .1), Ease.SMOOTH);
    /** One hand shuts, and the shoulders go in after it. */
    private static final Beats CLOSE = Beats
            .from(BodyPose.torso(0, 14, 0).stand(1.5, -2.5, 1.5, 3).aim(1, 0))
            .to(5, BodyPose.torso(12, 26, 4).hips(0, .7).stand(1.5, -3.5, 1.5, 4).head(6, .4).aim(1, 0), Ease.DRIVE)
            .to(14, STILL, Ease.SMOOTH);
    /** Both hands round somebody else's. */
    private static final Beats FIST = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(3, BodyPose.torso(14, 12, 3).hips(0, .6).stand(1.5, -3, 1.5, 3).head(4, .2).aim(1, 1), Ease.SMOOTH).hold(7)
            .to(14, STILL, Ease.SMOOTH);
    /** A long breath out, and there was never anything there. */
    private static final Beats CLEAR = Beats
            .from(BodyPose.torso(14, -20, 0).head(8, .2))
            .to(9, BodyPose.torso(-7, 22, 0).lift(.3).stand(1, -1.5, 1, 1.5).head(-8, .4), Ease.SMOOTH)
            .to(18, STILL, Ease.SMOOTH);

    // ---- And nothing.
    /** Two fingers. The rest of them hasn't done anything. */
    private static final Beats QUIET = Beats
            .from(STILL)
            .to(4, BodyPose.torso(1, 8, 0).stand(1, -1, 1, 1).head(4, .5), Ease.SMOOTH)
            .to(14, STILL, Ease.SMOOTH);
    /** A foot put out over nothing, and the weight given to it. */
    private static final Beats STEPS = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(-6, -10, 4).hips(.3, .8).lift(.5).head(18, .2), Ease.SMOOTH)
            .to(12, BodyPose.torso(4, 0, 0), Ease.SMOOTH);
    /** Side-on, knees soft, and the weight over the back foot: there's nothing to hold on to. */
    private static final Beats RIDE = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(5, BodyPose.torso(9, 24, -4).hips(0, 1.6).head(-6, .2), Ease.SMOOTH);
    /** A hand all the way round, and them with it, on the one heel. */
    private static final Beats ROUND = Beats
            .from(BodyPose.torso(6, -50, 0).stand(1.5, -2, 1.5, 2))
            .to(9, BodyPose.torso(4, 50, 0).hips(0, .2).stand(1.5, -2, 1.5, 2).head(0, .5), Ease.SMOOTH)
            .to(18, STILL, Ease.SMOOTH);
    /** Hands open. That's all it takes, and it's all gone off. */
    private static final Beats GOES = Beats
            .from(BodyPose.torso(24, 0, 0).hips(0, -1).stand(1, -1.5, 1, 1.5).head(20, .1))
            .to(1.8F, BodyPose.torso(-14, 0, 0).hips(0, .8).lift(.8).stand(2.5, -2.5, 2.5, 2.5).head(-6, .1), Ease.SNAP)
            .to(8, BodyPose.torso(-10, 0, 0).hips(0, .5).lift(.4).stand(2.5, -2.5, 2.5, 2.5).head(-2, .1), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);

    // ---- In a fight: a palm, never a fist.
    /** A palm put up in front of their face, and the shoulder behind it. */
    private static final Beats CROSS = Beats
            .from(GUARD)
            .to(ARRIVED, BodyPose.torso(6, 30, 2).hips(.2, 1.2).stand(1.5, -4, 1.5, 5).head(2, .2).aim(1, 0), Ease.DRIVE).hold(4)
            .to(9, GUARD, Ease.SMOOTH);
    /** The back of the other hand, right across, and three of them go down one after another. */
    private static final Beats FAN = Beats
            .from(BodyPose.torso(4, 34, 0).hips(.3, -.4).stand(1.5, -3, 1.5, 3).head(2, .4))
            .to(2, BodyPose.torso(8, -44, -4).hips(-.3, 1).stand(1.5, 3.5, 1.5, -3.5).head(2, .5), Ease.DRIVE)
            .to(6, BodyPose.torso(10, -54, -5).hips(-.4, 1).stand(1.5, 3.5, 1.5, -3.5).head(2, .5), Ease.SMOOTH)
            .to(12, GUARD, Ease.SMOOTH);
    /** Shut with both palms, and leaned on. */
    private static final Beats DOOR = Beats
            .from(BodyPose.torso(-10, 0, 0).hips(0, -2).stand(2, -3, 2, 5).head(6, .1))
            .to(3, BodyPose.torso(20, 0, 0).hips(0, 2).stand(2, -5.5, 2, 6).head(-10, 0).aim(1, 1), Ease.DRIVE)
            .to(8, BodyPose.torso(24, 0, 0).hips(0, 2.4).stand(2, -5.5, 2, 6.5).head(-12, 0).aim(1, 1), Ease.SMOOTH)
            .to(14, GUARD, Ease.SMOOTH);
    /** A hand low along the ground, and them down behind it. */
    private static final Beats SHIN = Beats
            .from(GUARD)
            .to(2, BodyPose.torso(42, 30, 6).hips(.3, -1.4).stand(2.5, -4.5, 2.5, 5).head(-24, .2), Ease.DRIVE).hold(6)
            .to(13, GUARD, Ease.SMOOTH);
    /** Sideways on nothing, and both palms left where they were. */
    private static final Beats SIDESTEP = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(ARRIVED, BodyPose.torso(6, 0, 0).head(2, .3), Ease.SNAP).hold(3)
            .to(9, BodyPose.torso(2, 0, 0), Ease.SMOOTH);
    /** Off a pane and over (the turn is the renderer's), tucked round the knees, then opened to land. */
    private static final Beats FLIP = Beats
            .from(BodyPose.torso(8, 0, 0).head(6, .1))
            .to(2, BodyPose.torso(26, 0, 0).head(16, .2), Ease.SNAP).hold(9)
            .to(13, BodyPose.torso(6, 0, 0).head(4, .1), Ease.SMOOTH);

    // ---- Older names that still mean what they say, and the light.
    /** A hand round behind somebody, and brought to. */
    private static final Beats BUBBLE = Beats
            .from(BodyPose.torso(2, -14, 0).stand(1.5, -2.5, 1.5, 2.5))
            .to(6, BodyPose.torso(8, 26, 4).hips(.2, .8).stand(1.5, -3.5, 1.5, 4.5).head(0, .3).aim(1, 0), Ease.SMOOTH)
            .to(20, STILL, Ease.SMOOTH);
    /** Both hands come together, and whatever's between them doesn't want them to. */
    private static final Beats CRUSH = Beats
            .from(BodyPose.torso(2, 0, 0).hips(0, -.6).stand(2, -3.5, 2, 4).aim(1, 1))
            .to(CLOSED, BodyPose.torso(22, 0, 0).hips(0, .8).stand(2, -4.5, 2, 5).head(-6, 0).aim(1, 1), Ease.SMOOTH);
    /** Stood back, palms coming up slowly: that high, and that wide. */
    private static final Beats BUILD = Beats
            .from(BodyPose.torso(16, -8, 0).hips(0, -.6).stand(2, -3, 2, 3).head(-4, .2))
            .to(8, BodyPose.torso(-10, 6, 0).hips(0, -.2).lift(.4).stand(2, -3, 2, 3.5).head(-12, .3), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);
    /** The first one: folded small behind crossed forearms, shaking harder, and then there's something in front of them. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(28, 0, 0).hips(0, -.4).stand(2.5, -3.5, 2.5, 3).head(18, .5)).hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-16, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-12, 0), Ease.SNAP);
    /** A step aside, and the light goes on standing where they were. */
    private static final Beats SPLIT = Beats
            .from(BodyPose.torso(0, 0, 0).stand(1, -1.5, 1, 1.5))
            .to(5, BodyPose.torso(4, -36, -7).hips(1.2, -.3).stand(2.5, -2, 1, 2).head(4, .5), Ease.SMOOTH).hold(9)
            .to(14, STILL, Ease.SMOOTH);
    /** Shaken off, from the shoulders down. */
    private static final Beats DISPERSE = Beats
            .from(BodyPose.torso(16, -24, 0).stand(1.5, -2, 1.5, 2).head(12, .3))
            .to(3, BodyPose.torso(-12, 20, 0).hips(0, .5).lift(.5).stand(2, -2.5, 2, 2.5).head(-8, .3), Ease.SNAP)
            .to(8, BodyPose.torso(-6, -8, 0).hips(0, .3).stand(2, -2.5, 2, 2.5).head(-2, .3), Ease.SMOOTH)
            .to(16, STILL, Ease.SMOOTH);

    private ForceMotion() {}

    /** Shaking against something that pushes back, once the shape has settled. */
    private static BodyPose strained(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 1.8F, size) * Beats.settled(age, from), 0, Beats.wave(age, 2.6F, size * .6) * Beats.settled(age, from), 0, 0);
    }
    /** Only breathing. */
    private static BodyPose breath(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 34, size) * Beats.settled(age, from), 0, 0, 0, 0);
    }
    /** One hand past the other, three ticks each: the shoulders go with whichever's in front. */
    private static BodyPose weave(float age) {
        float turn = (float) Math.sin(age * Math.PI / WOVEN);
        return BodyPose.torso(8, 24 * turn, 3 * turn).hips(.4 * turn, 0).stand(2, -3, 2, 3).head(0, .4);
    }
    /** Weaving: one hand passes the other in this many ticks. */
    public static final float WOVEN = 4;

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            // Leaned on, and it gives and comes back: the longer it's up, the more it's holding them up.
            case FORCE_HOLD, FORCE_SHIELD -> breath(HOLD.at(age), age, 3, 2);
            case FORCE_PARASOL -> PARASOL.at(age).sway(0, Beats.wave(age, 26, 7), Beats.wave(age, 34, 5), 0, 0);
            case FORCE_CURL -> breath(CURL.at(age), age, 4, 2);
            case FORCE_GATHER -> strained(GATHER.at(age), age, 5, .5);
            case FORCE_WEAVE -> weave(age);
            case FORCE_PUSH, FORCE_SHOVE -> SHOVE.at(age);
            case FORCE_CRUSH -> strained(CRUSH.at(age), age, 2, .3 + .9 * Beats.between(age, 0, CLOSED));
            case FORCE_NOVA, FORCE_GOES -> GOES.at(age);
            case FORCE_SHIN -> SHIN.at(age);
            case FORCE_AWAKEN -> age < AWAKENED ? strained(AWAKEN.at(age), age, 0, .3 + 1.5 * Beats.between(age, 0, AWAKENED)) : AWAKEN.at(age);
            case OPTICAL_VEIL, FORCE_FOLD -> FOLD.at(age);
            case OPTICAL_SPLIT -> SPLIT.at(age);
            case OPTICAL_DISPERSE -> DISPERSE.at(age);
            case FORCE_GIVE -> GIVE.at(age);
            case FORCE_KNOCKED -> KNOCKED.at(age);
            case FORCE_RUN -> RUN.at(age);
            case FORCE_SET -> SET.at(age);
            case FORCE_SORE -> SORE.at(age);
            case FORCE_DRAW -> DRAW.at(age);
            case FORCE_THROW -> THROW.at(age);
            case FORCE_LIFT -> LIFT.at(age);
            case FORCE_STAMP -> STAMP.at(age);
            case FORCE_HANDBACK -> HANDBACK.at(age);
            case FORCE_CLOSE -> CLOSE.at(age);
            case FORCE_FIST -> FIST.at(age);
            case FORCE_CLEAR -> CLEAR.at(age);
            case FORCE_QUIET -> QUIET.at(age);
            case FORCE_STEPS -> STEPS.at(age);
            case FORCE_RIDE -> RIDE.at(age).sway(0, Beats.wave(age, 31, 4), Beats.wave(age, 23, 5), 0, 0);
            case FORCE_ROUND -> ROUND.at(age);
            case FORCE_CROSS -> CROSS.at(age);
            case FORCE_FAN -> FAN.at(age);
            case FORCE_DOOR -> DOOR.at(age);
            case FORCE_SIDESTEP -> SIDESTEP.at(age);
            case FORCE_FLIP -> FLIP.at(age);
            case FORCE_BUBBLE -> BUBBLE.at(age);
            case FORCE_BUILD -> BUILD.at(age);
            default -> BodyPose.NONE;
        };
    }
}
