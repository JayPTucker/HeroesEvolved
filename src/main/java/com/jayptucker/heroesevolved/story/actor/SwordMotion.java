package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Shape;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Track;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.story.actor.ActorMotion.*;

/**
 * How Sylar's body fights with Hiro's sword (story/sylar/FrozenCityBlade): the whole body for each {@link Swing}, on the
 * actors' frames ({@link ActorMotion}). The server syncs one number (which swing, how long its windup is, and a serial),
 * and {@code SylarRenderer} reads the frame at its age, so the cut in the drawing lands on the tick the server lands it.
 * <p>
 * Every swing is one track in windups: 0 its start, 1 the tick it lands, and after that a tenth a tick. The wind-up arrives
 * early and <b>holds</b> (a coil the player can read, and time, whatever its length), then the body whips and the arm
 * arrives last. A right cut's coil and a left cut's are opposite shapes; the overhead stands tallest; the leap is lowest.
 * <p>
 * Arms: with the arm level ({@code x} about -90 degrees) a roll ({@code z}) of -90 lays the blade out to his right and
 * +90 to his left, and {@code x} then carries the arm across: -135 is far on the blade's side, -40 far on the other.
 */
public final class SwordMotion {
    /** What his body is doing. The order is synced: add at the end. */
    public enum Swing {
        /** Nothing of ours: vanilla's body, or one of his hall's poses. */
        NONE,
        /** Between moves: the sword up in front, weight low, walking round you. */
        GUARD,
        /** The cuts: from his right, from his left, over the head, the dash through you, the leap, all the way round. */
        RIGHT, LEFT, OVERHEAD, LUNGE, LEAP, SPIN,
        /** A hop back out of reach. */
        BACKSTEP,
        /** Stolen Second: a hand up, a flicker of cuts, and the hand closing on them. */
        SECOND,
        /** After his last cut: the blade low, breathing. The window. */
        RECOVER,
        /** A charged hit through a windup; his guard broken wide open. */
        FLINCH, REEL,
        /** His gifts, by how he shapes them: a hand out, both, both raised, low. */
        CAST_ONE, CAST_TWO, CAST_RAISED, CAST_LOW,
        /** Out of somebody's trap, in every one of his fights (story/sylar/Unbound): his hands pull the cage apart; whoever built it, thrown. */
        SHED, HOIST,
        /** Beaten. */
        KNEEL,
        // The End's Sylar, with the Dragon in him (endgame/Inheritance; the tracks are DragonskinMotion's).
        /** Between moves, claws hanging. */
        PROWL,
        /** One claw, the other, both; the thrust; the pounce; the tail (he turns with it); the wings shut like shears. */
        TALON_RIGHT, TALON_LEFT, TALON_BOTH, IMPALE, POUNCE, TAIL, WINGBLADE,
        /** The furrows; the hand for your throat, holding, throwing. */
        REND, GRAB, HOLD, HURL,
        /** Into the air, hanging there, diving; the breath drawn and let go; shut in his wings. */
        RISE, HOVER, DIVE, BREATH, BREATHES, COCOON,
        /** The towers' tops; a hand raised over it all; a flyer pulled down; gone. */
        TEAR, COMMAND, HAUL, VANISH,
        /** Out of breath; out of the sky. */
        SPENT, TUMBLE,
        /** A palm up at what you shot; sending it back; a claw up for the charge in your suit, and a laugh. */
        CATCH, SEND, SIPHON, LAUGH,
        /** The end of his reveal (endgame/FreeEnergy): a hand out, and what they brought pouring into it; and all of it bursting out of him. */
        DRINK, SURGE,
        /** Splitting himself (endgame/InheritanceCopies): another shape in every place he flickers through; and all of him mocking you, a heel brought down as it lands. */
        FLICKER, MOCK,
        /** One finger put out at all of you, and drawn across as its lines land (endgame/InheritanceCrowd). */
        FINGER,
        /**
         * His reveal (endgame/Reveal): his hands behind his back, in no hurry at all; the last of the Dragon taken off his face, looked at,
         * and let go of; all that light going into him; and his arms opening on how many of him there are.
         */
        CALM, UNMASK, FED, MANY
    }

    private static final Swing[] ALL = Swing.values();

    private SwordMotion() {}

    // ------------------------------------------------------------------
    // The synced number
    // ------------------------------------------------------------------

    public static int pack(Swing swing, int windup, int serial) { return (serial & 0x7FFF) << 16 | Math.clamp(windup, 0, 255) << 8 | swing.ordinal(); }
    public static Swing swing(int packed) { return ALL[Math.clamp(packed & 0xFF, 0, ALL.length - 1)]; }
    public static int windup(int packed) { return Math.max(1, packed >> 8 & 0xFF); }

    // ------------------------------------------------------------------
    // The tracks
    // ------------------------------------------------------------------

    private static final Map<Swing, Track> TRACKS = new EnumMap<>(Swing.class);

    private static Shape shape() { return new Shape(); }

    /** {@code ticks} after the landing, on a track's clock. */
    private static float after(float ticks) { return 1 + ticks / 10; }

    static {
        Shape guard = guard();
        TRACKS.put(Swing.GUARD, new Track(guard));

        // From his right: the hips wind away, the sword far back on that side with his left hand pointing at you; then the
        // hips come round first and the blade last, past you, and it carries him a step.
        Shape rightCoil = shape().arms(-2.45F, 0, -1.5F, -1.35F, .25F, 0).body(BodyPose.torso(10, -52, 6).hips(1.5, -2).stand(3, -4, 2, 3));
        TRACKS.put(Swing.RIGHT, new Track(guard)
                .to(.5F, rightCoil, Ease.SNAP)
                .to(.8F, shape().arms(-2.6F, 0, -1.55F, -1.25F, .3F, 0).body(BodyPose.torso(14, -60, 8).hips(1.8, -2.5).stand(3, -4.5, 2, 3)), Ease.SMOOTH)
                .to(1, shape().arms(-1.2F, 0, -1.45F, .5F, 0, -.7F).body(BodyPose.torso(16, 30, -4).hips(-.5, 2).stand(2, 4, 3, -4)), Ease.DRIVE)
                .to(after(2), shape().arms(-.55F, 0, -1.4F, .8F, 0, -.8F).body(BodyPose.torso(20, 48, -8).hips(-1, 3).stand(2, 5, 3, -5)), Ease.SNAP)
                .to(after(10), shape().arms(-.6F, 0, -1.3F, .6F, 0, -.6F).body(BodyPose.torso(16, 40, -6).hips(-1, 2.5).stand(2, 5, 3, -5)), Ease.SMOOTH));

        // From his left, the backhand: the sword drawn across his body to the far hip, his back half to you, then thrown open.
        TRACKS.put(Swing.LEFT, new Track(shape().arms(-.55F, 0, -1.4F, .8F, 0, -.8F).body(BodyPose.torso(18, 44, -7).hips(-1, 3).stand(2, 5, 3, -5)))
                .to(.45F, shape().arms(-2.35F, 0, 1.45F, -.9F, .7F, 0).body(BodyPose.torso(14, 58, -6).hips(-1.5, 1).stand(2, 4, 3, -3)), Ease.SNAP)
                .to(.78F, shape().arms(-2.5F, 0, 1.5F, -.8F, .8F, 0).body(BodyPose.torso(17, 64, -8).hips(-2, 1).stand(2, 4, 3, -3)), Ease.SMOOTH)
                .to(1, shape().arms(-1.25F, 0, 1.4F, .4F, 0, -.6F).body(BodyPose.torso(12, -18, 4).hips(1, 2.5).stand(3, -3, 2, 4)), Ease.DRIVE)
                .to(after(2), shape().arms(-.55F, 0, 1.35F, .7F, 0, -.9F).body(BodyPose.torso(10, -42, 8).hips(2, 3).stand(3, -4, 2, 5)), Ease.SNAP)
                .to(after(10), shape().arms(-.6F, 0, 1.2F, .5F, 0, -.7F).body(BodyPose.torso(8, -34, 6).hips(1.5, 2.5).stand(3, -4, 2, 5)), Ease.SMOOTH));

        // Over the head, and he makes you wait for it: up on his toes, both hands on the grip, everything still. It comes down
        // through two metres of road and stays there.
        Shape high = shape().arms(-2.85F, -.32F, .1F, -2.8F, .4F, -.1F).body(BodyPose.torso(-16, -8, 0).hips(0, -2.5).stand(2, 3, 2, -4).head(6, 0));
        TRACKS.put(Swing.OVERHEAD, new Track(guard)
                .to(.36F, high, Ease.SNAP)
                .to(.86F, shape().arms(-3.02F, -.32F, .1F, -2.95F, .4F, -.1F).body(BodyPose.torso(-21, -10, 0).hips(0, -3.2).stand(2, 3, 2, -4.5).head(8, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.75F, -.3F, 0, -.75F, .42F, 0).body(BodyPose.torso(38, 4, 0).hips(0, 3).stand(3.5, 6, 3.5, -5).head(-16, 0)), Ease.DRIVE)
                .to(after(2), shape().arms(-.55F, -.3F, 0, -.55F, .42F, 0).body(BodyPose.torso(46, 5, 0).hips(0, 3.5).stand(4, 6.5, 4, -5.5).head(-20, 0)), Ease.SNAP)
                .to(after(14), shape().arms(-.6F, -.28F, 0, -.6F, .4F, 0).body(BodyPose.torso(40, 4, 0).hips(0, 3).stand(4, 6, 4, -5).head(-16, 0)), Ease.SMOOTH));

        // The drawn cut: folded low over the front foot with the sword at the far hip as if it were sheathed, dead still; then
        // he is past you, the arm thrown out behind it.
        TRACKS.put(Swing.LUNGE, new Track(guard)
                .to(.42F, shape().arms(-.95F, -.75F, .5F, -.75F, .35F, .15F).body(BodyPose.torso(34, 46, -6).hips(-1, 1).stand(4, 7, 4, -7).head(-26, 0)), Ease.SNAP)
                .to(.76F, shape().arms(-.85F, -.85F, .55F, -.7F, .4F, .15F).body(BodyPose.torso(40, 54, -8).hips(-1, 0).stand(4.5, 7, 4.5, -8).head(-30, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.3F, 0, 1.45F, .8F, 0, -.9F).body(BodyPose.torso(30, -20, 6).hips(0, 4).stand(4, 8, 4, -9).head(-22, 0)), Ease.DRIVE)
                .to(after(3), shape().arms(-.5F, 0, 1.5F, 1.0F, 0, -.8F).body(BodyPose.torso(24, -48, 10).hips(1, 4).stand(4, 8, 4, -9).head(-16, 0)), Ease.SNAP)
                .to(after(14), shape().arms(-.45F, 0, 1.3F, .7F, 0, -.6F).body(BodyPose.torso(18, -38, 8).hips(1, 3).stand(4, 7, 4, -8).head(-12, 0)), Ease.SMOOTH));

        // The leap: down onto his heels, a hand to the road; up with the sword over his head and his knees drawn in; down with
        // all of him behind it.
        TRACKS.put(Swing.LEAP, new Track(guard)
                .to(.3F, shape().arms(.5F, 0, .5F, -.7F, .2F, -.1F).body(BodyPose.torso(48, -14, 0).hips(0, -2).stand(5.5, 4, 5.5, -5).head(-34, 0)), Ease.SNAP)
                .to(.42F, shape().arms(.6F, 0, .55F, -.6F, .2F, -.1F).body(BodyPose.torso(52, -16, 0).hips(0, -2.5).stand(6, 4, 6, -5).head(-38, 0)), Ease.SMOOTH)
                .to(.56F, shape().arms(-2.7F, -.3F, .1F, -2.7F, .4F, -.1F).legs(.5F, .1F, -.5F, -.1F).knees(.9F, .8F).body(BodyPose.torso(-18, 0, 0).head(10, 0)), Ease.SNAP)
                .to(.86F, shape().arms(-3.0F, -.32F, .1F, -2.95F, .42F, -.1F).legs(-.7F, .12F, -.35F, -.12F).knees(1.2F, 1.1F).body(BodyPose.torso(-26, 0, 0).head(24, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.7F, -.3F, 0, -.7F, .42F, 0).body(BodyPose.torso(50, 4, 0).hips(0, 2).stand(6, 6, 6, -5).head(-24, 0)), Ease.DRIVE)
                .to(after(2), shape().arms(-.45F, -.3F, 0, -.45F, .42F, 0).body(BodyPose.torso(58, 4, 0).hips(0, 2).stand(6.5, 6, 6.5, -5.5).head(-30, 0)), Ease.SNAP)
                .to(after(16), shape().arms(-.55F, -.28F, 0, -.5F, .4F, 0).body(BodyPose.torso(48, 4, 0).hips(0, 2).stand(5.5, 5.5, 5.5, -5).head(-24, 0)), Ease.SMOOTH));

        // All the way round (the renderer turns the body, {@link #spin}): wound up low past his own hip, then the arm out flat.
        TRACKS.put(Swing.SPIN, new Track(guard)
                .to(.5F, shape().arms(-2.4F, 0, 1.45F, -.7F, .8F, 0).body(BodyPose.torso(26, 62, -4).hips(0, -1).stand(4.5, 3, 4.5, -4).head(-12, .3)), Ease.SNAP)
                .to(.82F, shape().arms(-2.5F, 0, 1.5F, -.65F, .85F, 0).body(BodyPose.torso(30, 68, -5).hips(0, -1).stand(5, 3, 5, -4).head(-14, .3)), Ease.SMOOTH)
                .to(1, shape().arms(-.85F, 0, 1.5F, .3F, 0, -1.3F).body(BodyPose.torso(14, -24, 0).stand(4, 2, 4, -3)), Ease.DRIVE)
                .to(after(4), shape().arms(-.45F, 0, 1.5F, .4F, 0, -1.4F).body(BodyPose.torso(10, -34, 0).stand(4, 2, 4, -3)), Ease.SNAP)
                .to(after(12), shape().arms(-.5F, 0, 1.3F, .4F, 0, -.9F).body(BodyPose.torso(16, -30, 0).stand(4.5, 3, 4.5, -4)), Ease.SMOOTH));

        // Back out of reach, the blade left between you.
        TRACKS.put(Swing.BACKSTEP, new Track(guard)
                .to(.3F, shape().arms(-1.3F, 0, -.7F, .6F, 0, -.7F).legs(-.55F, .1F, .2F, -.05F).knees(.5F, .2F).body(BodyPose.torso(-20, 16, 0).lift(1).head(12, 0)), Ease.SNAP)
                .to(.85F, shape().arms(-1.2F, 0, -.6F, .7F, 0, -.8F).legs(-.4F, .1F, .35F, -.05F).knees(.3F, .5F).body(BodyPose.torso(-14, 18, 0).head(8, 0)), Ease.SMOOTH)
                .to(after(3), shape().arms(-1.1F, -.1F, -.2F, -.2F, .1F, -.4F).body(BodyPose.torso(26, 8, 0).stand(4, -3, 4, 4).head(-16, 0)), Ease.SNAP)
                .to(after(10), guard, Ease.SMOOTH));

        // Stolen Second: his free hand goes up and the second stops; three cuts nobody sees being made (the arm jumps from one
        // to the next); then the hand closes, and what it left hanging comes down.
        TRACKS.put(Swing.SECOND, new Track(guard)
                .to(.28F, shape().arms(-.3F, 0, .5F, -2.7F, .2F, -.35F).body(BodyPose.torso(-10, -16, -4).stand(2, -3, 2, 3).head(-6, 0)), Ease.SNAP)
                .to(.44F, shape().arms(-.55F, 0, -1.4F, -2.75F, .2F, -.35F).body(BodyPose.torso(16, 44, -6).stand(2, 4, 3, -4)), Ease.SNAP)
                .to(.56F, shape().arms(-.55F, 0, 1.35F, -2.75F, .2F, -.35F).body(BodyPose.torso(10, -40, 6).stand(3, -4, 2, 5)), Ease.SNAP)
                .to(.68F, shape().arms(-.6F, -.3F, 0, -2.75F, .2F, -.35F).body(BodyPose.torso(34, 6, 0).stand(3, 5, 3, -5).head(-14, 0)), Ease.SNAP)
                .to(.88F, shape().arms(-.2F, 0, .45F, -2.5F, .1F, -.2F).body(BodyPose.torso(0, -12, 0).stand(2, -3, 2, 3).head(-4, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.1F, 0, .5F, -1.45F, .1F, 0).body(BodyPose.torso(10, -24, 0).stand(2, -3, 2, 4)), Ease.DRIVE)
                .to(after(10), guard, Ease.SMOOTH));

        // The window: bent over the blade, its point on the road, shoulders going.
        TRACKS.put(Swing.RECOVER, new Track(shape().arms(-.6F, -.2F, 0, -.2F, .1F, -.15F).body(BodyPose.torso(36, 6, 0).hips(0, 2).stand(4, 5, 4, -5).head(-6, 0)))
                .to(1, shape().arms(-.42F, -.12F, .05F, .05F, 0, -.12F).body(BodyPose.torso(28, 4, 0).hips(0, 1.5).stand(3.5, 4, 3.5, -4).head(4, 0)), Ease.SMOOTH)
                .to(after(14), guard, Ease.SMOOTH));

        TRACKS.put(Swing.FLINCH, new Track(shape().arms(.5F, 0, 1.0F, -2.0F, .55F, -.3F).body(BodyPose.torso(-26, -26, 8).hips(0, -3).stand(3, -6, 2, 1).head(-20, .4)))
                .to(.35F, shape().arms(.35F, 0, .8F, -2.1F, .6F, -.25F).body(BodyPose.torso(-20, -20, 6).hips(0, -3).stand(3, -6, 2, 1).head(-12, .4)), Ease.SMOOTH)
                .to(1, guard, Ease.SMOOTH));

        // His guard broken: thrown back with both arms wide, a step to catch himself that doesn't, and down on one knee over
        // the sword, open, until he can stand.
        Shape down = shape().arms(-1.0F, .1F, .1F, .15F, 0, -.35F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F).knees(FOLD_FRONT, FOLD_BACK)
                .body(BodyPose.torso(34, 10, 0)).head(26, 0).drop(KNEE_DROP);
        TRACKS.put(Swing.REEL, new Track(shape().arms(-.4F, 0, 1.7F, -.5F, 0, -1.7F).body(BodyPose.torso(-34, -10, 6).hips(0, -4).stand(3, -7, 3, 1).head(-30, 0)))
                .to(.1F, shape().arms(.2F, 0, 1.4F, .1F, 0, -1.5F).body(BodyPose.torso(-24, 14, -8).hips(0, -4).stand(4, 1, 4, -7).head(-18, 0)), Ease.SMOOTH)
                .to(.22F, down, Ease.DRIVE)
                .to(.86F, down, Ease.SMOOTH)
                .to(1, guard, Ease.SMOOTH));

        // His gifts: each shaped with the free hand or both, the sword kept clear of it.
        TRACKS.put(Swing.CAST_ONE, new Track(guard)
                .to(.3F, shape().arms(.35F, 0, .5F, -1.2F, -.1F, -.1F).body(BodyPose.torso(-6, 24, -4).stand(2, 3, 2, -3)), Ease.SNAP)
                .to(.85F, shape().arms(.45F, 0, .55F, -1.05F, -.25F, -.2F).body(BodyPose.torso(-10, 32, -6).stand(2, 3, 2, -3.5)), Ease.SMOOTH)
                .to(1, shape().arms(.55F, 0, .4F, -1.6F, .05F, 0).body(BodyPose.torso(12, -28, 4).hips(0, 2).stand(3, -4, 3, 5)), Ease.DRIVE)
                .to(after(12), guard, Ease.SMOOTH));
        TRACKS.put(Swing.CAST_TWO, new Track(guard)
                .to(.3F, shape().arms(-1.1F, .5F, .4F, -1.1F, -.5F, -.4F).body(BodyPose.torso(-10, 0, 0).hips(0, -2).stand(3, 2, 3, -3).head(4, 0)), Ease.SNAP)
                .to(.85F, shape().arms(-1.0F, .7F, .5F, -1.0F, -.7F, -.5F).body(BodyPose.torso(-15, 0, 0).hips(0, -3).stand(3, 2, 3, -3).head(6, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.5F, -.25F, 0, -1.5F, .25F, 0).body(BodyPose.torso(20, 0, 0).hips(0, 3).stand(3, 4, 3, -5).head(-10, 0)), Ease.DRIVE)
                .to(after(12), guard, Ease.SMOOTH));
        TRACKS.put(Swing.CAST_RAISED, new Track(guard)
                .to(.3F, shape().arms(-2.5F, .1F, .35F, -2.6F, -.1F, -.35F).body(BodyPose.torso(-14, 0, 0).hips(0, -2).stand(3, 2, 3, -3).head(-14, 0)), Ease.SNAP)
                .to(.88F, shape().arms(-2.8F, .1F, .3F, -2.9F, -.1F, -.3F).body(BodyPose.torso(-20, 0, 0).hips(0, -3).stand(3, 2, 3, -3).head(-20, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.7F, .1F, .2F, -.7F, -.1F, -.2F).body(BodyPose.torso(34, 0, 0).hips(0, 3).stand(4, 4, 4, -5).head(-12, 0)), Ease.DRIVE)
                .to(after(12), guard, Ease.SMOOTH));
        TRACKS.put(Swing.CAST_LOW, new Track(guard)
                .to(.35F, shape().arms(.55F, 0, .7F, -.5F, .1F, -.2F).body(BodyPose.torso(50, 20, 0).hips(0, -1).stand(6, 3, 6, -4).head(-36, 0)), Ease.SNAP)
                .to(.86F, shape().arms(.65F, 0, .75F, -.4F, .1F, -.25F).body(BodyPose.torso(56, 26, 0).hips(0, -1).stand(6.5, 3, 6.5, -4).head(-40, 0)), Ease.SMOOTH)
                .to(1, shape().arms(.3F, 0, .9F, -1.1F, 0, -.1F).body(BodyPose.torso(40, -26, 0).hips(0, 3).stand(5, -4, 5, 6).head(-28, 0)), Ease.DRIVE)
                .to(after(12), guard, Ease.SMOOTH));

        // The bars in both fists, and then nowhere: he comes out of the pull with his arms still wide and lets them hang there.
        TRACKS.put(Swing.SHED, new Track(guard)
                .to(.55F, shape().arms(-1.3F, -.75F, .15F, -1.3F, .75F, -.15F).body(BodyPose.torso(24, 0, 0).hips(0, -2).stand(5, 3, 5, -3).head(12, 0)), Ease.SNAP)
                .to(1, shape().arms(-.7F, .25F, 1.35F, -.7F, -.25F, -1.35F).body(BodyPose.torso(-16, 0, 0).hips(0, 2).stand(3, 4, 3, -5).head(-14, 0)), Ease.DRIVE)
                .to(after(8), shape().arms(-.4F, .2F, 1.1F, -.4F, -.2F, -1.1F).body(BodyPose.torso(-10, 0, 0).hips(0, 1).stand(2, 3, 2, -4).head(-8, 0)), Ease.SMOOTH)
                .to(after(17), guard, Ease.SMOOTH));
        // His weight goes down and back and an open hand goes in under you; then all of him comes up with it, and you do too.
        TRACKS.put(Swing.HOIST, new Track(guard)
                .to(.35F, shape().arms(.35F, 0, .5F, -.6F, .15F, -.35F).body(BodyPose.torso(28, 24, -4).hips(0, -2).stand(5, 3, 5, -4).head(-20, 0)), Ease.SNAP)
                .to(.87F, shape().arms(.45F, 0, .6F, -.35F, .1F, -.45F).body(BodyPose.torso(36, 32, -6).hips(0, -3).stand(6.5, 3, 6.5, -4).head(-28, 0)), Ease.SMOOTH)
                .to(1, shape().arms(.6F, 0, .5F, -2.25F, -.15F, -.5F).body(BodyPose.torso(-14, -26, 6).hips(0, 3).stand(2, -4, 2, 5).head(-14, 0)), Ease.DRIVE)
                .to(after(6), shape().arms(.5F, 0, .5F, -2.45F, -.2F, -.6F).body(BodyPose.torso(-20, -30, 6).hips(0, 3).stand(2, -4, 2, 5).head(-22, 0)), Ease.SMOOTH)
                .to(after(17), guard, Ease.SMOOTH));

        TRACKS.put(Swing.KNEEL, new Track(guard).to(.35F, down, Ease.DRIVE));
        DragonskinMotion.into(TRACKS);
    }

    /** The sword up in front in his right hand, the left open and low, the weight down and a little side on. His legs are vanilla's. */
    private static Shape guard() {
        return shape().arms(-.95F, -.28F, .06F, -.35F, .15F, -.3F).body(BodyPose.torso(12, -16, 0).head(-6, 0));
    }

    /** His whole body {@code age} ticks into {@code swing}, or null for vanilla's. */
    public static float[] frame(Swing swing, int windup, float age) {
        Track track = TRACKS.get(swing);
        if (track == null) return null;
        age = Math.max(0, age);
        float u = age < windup ? age / windup : after(age - windup);
        float[] f = track.at(u);
        // A held shape breathes; a coil trembles a little more the longer he makes you wait.
        float breath = (float) Beats.wave(age, winded(swing) ? 22 : 44, Math.toRadians(swing == Swing.RECOVER || swing == Swing.SPENT ? 3.4 : winded(swing) ? 2 : 1.4));
        f[BODY] += breath;
        f[HEAD] -= breath * .5F;
        if ((swing == Swing.OVERHEAD || swing == Swing.LUNGE || swing == Swing.LEAP) && u > .4F && u < .9F)
            f[RIGHT_ARM] += (float) Beats.wave(age, 2.3F, .02);
        if ((swing == Swing.TALON_BOTH || swing == Swing.REND || swing == Swing.TEAR || swing == Swing.IMPALE) && u > .4F && u < .95F || swing == Swing.BREATHES) {
            float strain = (float) Beats.wave(age, 2.1F, .035);
            f[RIGHT_ARM] += strain;
            f[LEFT_ARM] -= strain;
        }
        if (swing == Swing.DRINK && u > 1 || swing == Swing.SURGE && u > .5F && u < 1) {
            // It is a great deal at once: his arm fights to stay where it is, and the rest of him shakes with it.
            float strain = (float) (Beats.wave(age, 2.1F, .045) + Beats.wave(age, 3.7F, .025));
            f[RIGHT_ARM] += strain;
            f[RIGHT_ARM + 2] += strain * .6F;
            f[LEFT_ARM] -= strain * .7F;
            f[BODY] += strain * .35F;
            f[HEAD] -= strain * .3F;
        }
        if (swing == Swing.MOCK) {
            // The claw wags, and he sways on the one foot; then the heel is ground round on whatever is under it; then he laughs.
            float wire = Beats.between(age, windup * .5F, windup * .6F) * (1 - Beats.between(age, windup - 2, windup)), grind = Beats.between(age, windup, windup + 2) * (1 - Beats.between(age, windup + 8, windup + 11));
            f[RIGHT_ARM + 2] += (float) Beats.wave(age, 7, .3) * wire;
            f[BODY + 2] += (float) Beats.wave(age, 17, .07) * wire;
            f[LEFT_ARM + 2] += (float) Beats.wave(age, 17, .16) * wire;
            f[BODY + 1] += (float) Beats.wave(age, 5, .3) * grind;
            if (age > windup + 11) {
                float shake = (float) (Math.sin(age * 1.5) * .1 * (1 - Beats.between(age, windup + 14, windup + 26)));
                f[BODY] += shake;
                f[HEAD] -= shake * 1.4F;
            }
        }
        if (swing == Swing.LAUGH && age > 4) {
            // Three goes at it, each shorter: his shoulders, then his head after them.
            float shake = (float) (Math.sin(age * 1.5) * .11 * (1 - Beats.between(age, 14, 40)));
            f[BODY] += shake;
            f[HEAD] -= shake * 1.4F;
            f[RIGHT_ARM] += shake * .7F;
            f[LEFT_ARM] += shake * .7F;
        }
        return f;
    }

    private static boolean winded(Swing swing) {
        return switch (swing) { case RECOVER, REEL, KNEEL, SPENT, COCOON -> true; default -> false; };
    }

    /** Ticks a swing takes to blend in from the one before. */
    private static float blendTicks(Swing swing) {
        return switch (swing) {
            case FLINCH, REEL, TUMBLE -> 1.5F;
            case NONE, GUARD, RECOVER, KNEEL, PROWL, SPENT, HOVER -> 5;
            case LAUGH -> 4;
            case DRINK -> 7;
            case CALM, UNMASK, FED, MANY -> 9;
            case FLICKER -> .5F;
            case MOCK -> 4;
            default -> 2.5F;
        };
    }

    /** {@code to} at {@code age}, blended out of what he was doing before it. */
    public static float[] blend(int from, float fromAge, int to, float age) {
        float[] now = frame(swing(to), windup(to), age);
        float k = Beats.ease(Ease.SMOOTH, Beats.between(age, 0, blendTicks(swing(to))));
        if (k >= 1) return now;
        float[] before = frame(swing(from), windup(from), fromAge);
        if (before == null && now == null) return null;
        if (before == null) before = vanillaLike(now);
        if (now == null) now = vanillaLike(before);
        return lerp(before, now, k);
    }

    /** How far round the whole body has turned in a {@link Swing#SPIN} or a {@link Swing#TAIL}, in degrees: one turn, over seven ticks. */
    public static float spin(Swing swing, int windup, float age) {
        return swing == Swing.SPIN || swing == Swing.TAIL ? -360 * Beats.move(age, windup - (swing == Swing.TAIL ? 4 : 2), windup + (swing == Swing.TAIL ? 4 : 5), Ease.SMOOTH) : 0;
    }

    /** How close a blow is: 0 as it winds up to 1 as it lands, and out again soon after. Between blows, 0. */
    public static float near(Swing swing, int windup, float age) {
        return switch (swing) {
            case NONE, GUARD, PROWL, RECOVER, SPENT, KNEEL, REEL, FLINCH, TUMBLE, HOVER, HOLD, COCOON, BACKSTEP, VANISH, CATCH, LAUGH, DRINK, SURGE, FLICKER, MOCK, CALM, UNMASK, FED, MANY -> 0;
            case BREATHES -> 1;
            default -> age < windup ? (float) Math.pow(Beats.between(age, windup * .15F, windup), 1.6) : 1 - Beats.between(age, windup + 2, windup + 9);
        };
    }

    /** How far forward the whole body lies, in degrees: flat out along the lane of a {@link Swing#DIVE}. */
    public static float pitch(Swing swing, int windup, float age) {
        return swing == Swing.DIVE ? 78 * Beats.move(age, windup, windup + 3, Ease.SNAP) * (1 - Beats.move(age, windup + 9, windup + 14, Ease.SMOOTH)) : 0;
    }
}
