package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import net.minecraft.util.Mth;

/**
 * How a viber's body moves: the hand leads, and the body does what the note does. Every strong move is the four beats
 * the drawing keeps ({@code VibeArt}): <b>feeling</b> for it, light and a little side-on with the lead hand out
 * ({@link #FEEL}); <b>tuned</b>, wound round the middle behind that hand while a tremor climbs ({@link #TUNED},
 * {@link #tuning}); <b>broke</b>, the hips twisted open and the palm through as it lets go ({@link #BROKE}); and
 * <b>rung</b>, knocked back a step with the arm still out and the whole body shivering as it rings down ({@link #RUNG},
 * {@link #rung}). A blast's casting arm stays on the line from the first tick, because the ring it finds the note in
 * sits on that palm: the body and the other hand tell the rest.
 *
 * <p>Four families. The hand in a fight (palm, cross, the punch that cracks a breach, kick, the seam on the ground, the
 * slide, the hop): thrown on the press, then ringing. Feeling it out (read, the marker's flick, the step, the guard,
 * the channel): light, searching, never braced until something pushes back. The note thrown (blast, Reverb, the
 * held blast, Return Fire): tuned, broke and rung on the server's ticks. Tearing space (open, lock, rift, the
 * awakening). The arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come
 * from the animation skill's references/shapes.md.
 *
 * <p>The presses of the rework ({@code client/VibePoses} has their arms) are four families too, and each does one thing no other
 * power's body does. <b>The strike</b> ({@code SLAM}, {@code SHOULDER}, {@code WIDE}, {@code POINT}, {@code FEEDBACK}): still, still,
 * then all of it from the hips, <i>stopped dead</i>, and the body rings where it stopped. <b>The door</b> ({@code LEAP}, {@code FIST},
 * {@code PLANT}, {@code SCOOP}, {@code UPTURN}, {@code SCATTER}): both hands in one gap, and the weight thrown away from it to get it
 * open. <b>The step</b> ({@code STRIDE}, {@code KNOCK}, {@code REACH}, {@code DIVE}): through without breaking step, already
 * looking for the next one. <b>The feel</b> ({@code LISTEN}, {@code WIND}, {@code BRUSH}, {@code HANG}, {@code DEAF}): a head tipped after
 * a sound, one open hand, and the feet hardly there.
 */
public final class VibeMotion {
    /** A fighting move made on the key press is through by here. */
    public static final float ARRIVED = 1.5F;
    /** A note rings down for this long after it breaks. */
    public static final float RING = 7;
    /** A blast's note breaks on the server's tick: the palm's, and Reverb's. */
    public static final float FOUND_PALM = VibeGeometry.GATHER_PALM, FOUND_HEAVY = VibeGeometry.GATHER_HEAVY;
    /** The held blast: the arm is locked out as the first pulse leaves, and every pulse after it kicks. */
    public static final float GATHERED = VibeGeometry.STREAM_GATHER, PULSE = VibeGeometry.STREAM_PULSE;
    /** Return Fire: the banked rings reach the palm here, and it throws them. */
    public static final float CAUGHT = VibeGeometry.RETURN_TICKS;
    /** A slow push is out by here, and settles back between the others. */
    public static final float PUSHED = 6, SETTLING = 10, SETTLED = 17;
    /** Tearing a breach open: the hands are fully apart by here. */
    public static final float TORN = 9;
    /** Reading a frequency: the hand rises to the eyes between these. */
    public static final float SIGHTING = 7, SIGHTED = 15;
    /** A lock: sunk over the floor by {@code SUNK} while its figure climbs, thrown up as the space lets go (the server's warning ends then). */
    public static final float SUNK = 5, LOCKED = VibeGeometry.LOCK_WARNING_TICKS;
    /** Rift Fall: arms up by here, then dragged down between these, when the ring is full ({@code RiftFall.WARNING}). */
    public static final float RAISED = 5, DRAGGING = RiftFall.WARNING, DRAGGED = RiftFall.WARNING + 3;
    /** The hop: tucked by here, opened out between these. */
    public static final float TUCKED = 2, OPENING = 6, LANDED = 10;
    /** Channelling: the arm locked out at the tear by here. */
    public static final float REACHED = 4;
    /** A landing: the weight is all on one knee by here, and stepped out of by here. */
    public static final float CAME_DOWN = 1.5F, STEPPED = 8;
    /** The presses. Slam: the palms driven down as the recoil throws them up. Wide: gathered low until here, swept open by here (the
     *  server's ring leaves then). Point: the palm is laid on them, nothing moves, and it goes in here (the drawing's too). */
    public static final float DRIVEN = 1.6F, GATHER_LOW = 1.6F, SWEPT = 4, LAID = 2;
    /** Leap: torn open between the feet by here, and gone through it, thin, until here. Fist: hauled apart by here. */
    public static final float RIPPED = 2.4F, THROUGH = 9, HAULED = 1.8F;
    /** The ground turned over: the edge of it gripped by here, and heaved up over their head when the ring is full. */
    public static final float GRIPPED = 5, HEAVE = RiftFall.WARNING, HEAVED = RiftFall.WARNING + 3;
    /** Feedback: held in against the chest until here, then let go of. */
    public static final float CLUTCHED = 3, LOOSED = 5;
    /** The awakening: feeling for the frequency until here (its charge, in ticks), then tearing it open. */
    public static final int AWAKENED = 28;

    // The four silhouettes.

    /** Feeling: light on the feet and a little side-on, the lead hand out ahead, searching. */
    private static final BodyPose FEEL = BodyPose.torso(4, -12, -3).hips(-.4, .2).stand(1.5, -4.5, 1.5, 3.5).head(2, .2);
    /** Tuned: the note found. Wound round the middle behind the hand, the shoulders drawn in and the weight sunk back. */
    private static final BodyPose TUNED = BodyPose.torso(13, -26, -6).hips(-.5, -.6).stand(1.8, -5, 1.8, 4.5).head(8, .2);
    /** Broke: the note let go. The hips twisted open and the palm through along the aim (shapes.md's strike). */
    private static final BodyPose BROKE = BodyPose.torso(11, 32, 5).hips(.3, .9).stand(0, -5.5, 1, 6).head(-4, .2).aim(1, 0);
    /** Rung: knocked back a step by it, the arm still out on the line. */
    private static final BodyPose RUNG = BodyPose.torso(-10, 12, 3).hips(.2, -1.2).stand(1.5, -7.5, 1.5, 4).head(-6, .1).aim(1, 0);
    /** The same from a blow thrown in a fight: half a step. */
    private static final BodyPose KNOCKED = BodyPose.torso(-7, 12, 2).hips(.1, -.8).stand(1.2, -6.5, 1.2, 4.5).head(-4, .1).aim(1, 0);

    // The hand in a fight: thrown on the press, and the body rings.

    /** The palm: through on the press, knocked back half a step as the air rings, the arm still out. */
    private static final Beats PALM = Beats
            .from(BROKE)
            .hold(ARRIVED)
            .to(3.5F, KNOCKED, Ease.SNAP)
            .hold(6)
            .to(12, FEEL, Ease.SMOOTH);

    /** The rear strike: wound round the middle behind crossed wrists, then both hands pulled apart as the hips twist open. */
    private static final Beats CROSS = Beats
            .from(TUNED)
            .hold(.5F)
            .to(2.5F, BodyPose.torso(8, 30, 6).hips(.4, 1).stand(1, -6.5, 1, 5).head(-2, .1).aim(1, 1), Ease.SNAP)
            .hold(7)
            .to(13, FEEL, Ease.SMOOTH);

    /** The punch that cracks a breach: turned away and cocked, driven right through, and stopped dead where the air breaks. */
    private static final Beats PUNCH = Beats
            .from(BodyPose.torso(-4, -28, -6).hips(0, -.6).stand(1.5, -5, 1.5, 4))
            .to(ARRIVED, BodyPose.torso(22, 34, 7).hips(.4, 1.5).stand(1, -6.5, 1, 5).head(-4, .2).aim(1, 0), Ease.DRIVE)
            .hold(6)
            .to(12, FEEL, Ease.SMOOTH);

    /** In through a tear at the side: leaning away from the kick (the turn is the renderer's). The legs are the kick's. */
    private static final Beats KICK = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(-12, 0, 8).head(-6, .1), Ease.SNAP)
            .hold(7)
            .to(12, BodyPose.torso(2, 0, 0), Ease.SMOOTH);

    /** Seam Sweep: a palm slapped flat on the ground, head up on the line it cracks. */
    private static final Beats GROUND = Beats
            .from(FEEL)
            .to(ARRIVED, BodyPose.torso(62, 30, 12).stand(1.5, -8, 2, 8).head(-22, .1).aim(1, 0), Ease.SNAP)
            .hold(10)
            .to(14, FEEL, Ease.SMOOTH);

    /** Blinked sideways through a tear: ducked a little, head down. The legs are the dodge's. */
    private static final Beats SIDESTEP = Beats
            .from(BodyPose.torso(6, 0, 0).head(4, .1))
            .to(ARRIVED, BodyPose.torso(14, 0, 0).head(10, .2), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(4, 0, 0), Ease.SMOOTH);

    /** Breach Hop: thrown head first into a tear behind the crossed forearms, then out of the far one. */
    private static final Beats HOP = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.5, -4.5, 1.5, 3.5))
            .to(TUCKED, BodyPose.torso(26, 0, 0).hips(0, 1.2).stand(.5, -7, .5, 5).head(4, .1), Ease.SNAP)
            .hold(OPENING)
            .to(LANDED, BodyPose.torso(4, 0, 0).stand(1.5, -4.5, 1.5, 3.5), Ease.SMOOTH);

    // Feeling it out: the hand searches, the body stays light.

    /** Fold Back's step: the lead hand up and out on the step, the other back. */
    private static final Beats STEP = Beats
            .from(FEEL)
            .to(2, BodyPose.torso(8, 16, 4).hips(.4, .4).stand(1.5, -5, 1.5, 4).head(0, .1), Ease.SNAP)
            .hold(SETTLING)
            .to(SETTLED, FEEL, Ease.SMOOTH);

    /** Reading: still, the head tipped toward the hand as it rises to the eyes. */
    private static final Beats READ = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .hold(SIGHTING)
            .to(SIGHTED, BodyPose.torso(4, 8, -4).stand(1.5, -3.5, 1.5, 3).head(-4, .3), Ease.SMOOTH);

    /** Marking a spot, or pointing a beast at one: a flick of the lead hand, the shoulder barely following. */
    private static final Beats MARK = Beats
            .from(FEEL)
            .to(ARRIVED, BodyPose.torso(5, 16, 2).hips(.2, .3).stand(1.5, -4.5, 1.5, 3.5).head(-2, .2).aim(1, 0), Ease.SNAP)
            .hold(4)
            .to(9, FEEL, Ease.SMOOTH);

    /**
     * Both palms flat on the breach held in front, as on a door being forced: squared up and leaning into it on a long
     * stance, the head ducked between the arms. (Upright with level arms it read as a sleepwalker.)
     */
    private static final Beats GUARD = Beats
            .from(FEEL)
            .to(3, BodyPose.torso(18, 0, 0).hips(0, .5).stand(2.2, -6.5, 2.2, 6).head(10, 0).aim(1, 1), Ease.SMOOTH);

    /** Holding a tear open with the arm locked straight at it: leaning in against what comes through. */
    private static final Beats CHANNEL = Beats
            .from(BodyPose.torso(8, 4, 0).stand(1.5, -5, 1.5, 4))
            .to(REACHED, BodyPose.torso(19, 9, 2).stand(1.5, -7.5, 1.5, 7).head(-4, .1).aim(1, 0), Ease.SMOOTH);

    // The note thrown: tuned, broke and rung on the server's ticks.

    /** A blast from the palm: wound behind the hand as the note is found, the hips thrown open as it breaks, and rung. */
    private static final Beats BLAST = Beats
            .from(FEEL.aim(1, 0))
            .to(FOUND_PALM - 1.2F, TUNED.aim(1, 0), Ease.SNAP)
            .to(FOUND_PALM, BROKE, Ease.DRIVE)
            .hold(FOUND_PALM + 1.5F)
            .to(FOUND_PALM + 4, RUNG, Ease.SNAP)
            .hold(SETTLING + 1)
            .to(SETTLED, FEEL, Ease.SMOOTH);

    /**
     * Reverb: wound right round the middle behind both hands, crossed at the wrists, as the pitch climbs; then both
     * pulled apart, the hips twisted open, and thrown back by it.
     */
    private static final Beats REVERB = Beats
            .from(FEEL.aim(1, 1))
            .to(FOUND_HEAVY - 2, BodyPose.torso(18, -30, -8).hips(-.6, -.7).stand(2, -5.5, 2, 4.5).head(10, .2).aim(1, 1), Ease.SMOOTH)
            .hold(FOUND_HEAVY - 1)
            .to(FOUND_HEAVY + .5F, BodyPose.torso(8, 26, 6).hips(.4, 1.2).stand(1, -6.5, 1, 5).head(-4, .1).aim(1, 1), Ease.DRIVE)
            .hold(FOUND_HEAVY + 2)
            .to(FOUND_HEAVY + 5, BodyPose.torso(-13, 6, 0).hips(0, -1.3).stand(2.5, -6.5, 2.5, 4).head(-8, 0), Ease.SNAP)
            .hold(FOUND_HEAVY + 8)
            .to(FOUND_HEAVY + 14, FEEL, Ease.SMOOTH);

    /** The held blast: leaning right in behind the locked arm, the other hand gripping its wrist. */
    private static final Beats STREAM = Beats
            .from(TUNED.aim(1, 0))
            .to(GATHERED, BodyPose.torso(21, 10, 2).hips(0, .3).stand(1.5, -7.5, 1.5, 7).head(-5, .1).aim(1, 0), Ease.SNAP);

    /** Return Fire: the palm out to catch what the guard banked, rocked back as it lands; then thrown, and rung. */
    private static final Beats RETURN = Beats
            .from(BodyPose.torso(10, 0, 0).hips(0, -.6).stand(3, -5, 3, 4.5).head(8, .2).aim(1, 0))
            .to(CAUGHT - .5F, BodyPose.torso(-8, -18, -4).hips(-.3, -1).stand(2, -6, 2, 4).head(2, .2).aim(1, 0), Ease.SNAP)
            .to(CAUGHT + .5F, BROKE, Ease.DRIVE)
            .hold(CAUGHT + 2.5F)
            .to(CAUGHT + 5.5F, RUNG, Ease.SNAP)
            .hold(CAUGHT + 9)
            .to(CAUGHT + 14, FEEL, Ease.SMOOTH);

    // Tearing space.

    /** Tearing a breach: wound in behind both hands, then pulled apart and knocked back a step by what opens. */
    private static final Beats OPEN = Beats
            .from(BodyPose.torso(10, -14, -4).stand(1.5, -4, 1.5, 3).head(6, .2))
            .to(TORN, BodyPose.torso(-10, 0, 0).hips(0, -.5).stand(3, -4, 3, 3.5).head(-8, 0), Ease.SMOOTH);

    /**
     * Locking space: sunk wide over the floor with both palms pressed down on its figure while the pitch climbs; then
     * thrown up and open, onto the toes, as the space lets go and the figure lifts.
     */
    private static final Beats LOCK = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2, -3.5, 2, 3))
            .to(SUNK, BodyPose.torso(26, 0, 0).hips(0, -.3).stand(6.2, 2, 6.2, -2).head(-12, .2), Ease.SMOOTH)
            .hold(LOCKED - 1.5F)
            .to(LOCKED + .5F, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(1.2).stand(2.5, -3, 2.5, 3).head(-14, 0), Ease.SNAP)
            .hold(LOCKED + 5)
            .to(LOCKED + 9, BodyPose.torso(4, 0, 0).stand(2, -3.5, 2, 3), Ease.SMOOTH);

    /** Rift Fall: reaching up onto the toes into the sky's tear, then dragged down by it when the ring is full. */
    private static final Beats RIFT = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.5, -3, 1.5, 3))
            .to(RAISED, BodyPose.torso(-16, 0, 0).lift(1.4).stand(1.5, -3, 1.5, 3).head(-16, .3), Ease.SMOOTH)
            .hold(DRAGGING)
            .to(DRAGGED, BodyPose.torso(48, 0, 0).stand(3, -6, 3, 6).head(-10, .2), Ease.SNAP)
            .hold(DRAGGED + 3)
            .to(DRAGGED + 8, BodyPose.torso(6, 0, 0).stand(2, -4, 2, 3.5), Ease.SMOOTH);

    /**
     * The first tear: wound round the middle with one hand out, feeling for the frequency and trembling as it is found;
     * then both hands pull it apart, the hips twist open, and the body is knocked back with the lead arm still up on its
     * edge, and held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, -24, -6).hips(-.3, -.3).stand(2, -4.5, 2, 3.5).head(6, .2))
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-14, 20, 4).hips(0, -1.2).stand(2.5, -7, 2.5, 4).head(-8, .1), Ease.SNAP);

    // ------------------------------------------------------------------ The presses of the rework.

    // The strike: still, then all of it, stopped dead.

    /** From the air: arched for a blink, then folded hard over both palms, and thrown up off it with everything trailing. */
    private static final Beats SLAM = Beats
            .from(BodyPose.torso(-14, 0, 0).head(8, 0))
            .to(DRIVEN, BodyPose.torso(48, 0, 0).head(-26, 0), Ease.SNAP)
            .hold(4)
            .to(8, BodyPose.torso(-20, 10, 4).head(26, .1), Ease.SNAP)
            .hold(11)
            .to(16, BodyPose.torso(4, 0, 0).head(8, .1), Ease.SMOOTH);

    /** The shoulder put through it: turned right round behind the point of it, chin tucked, then opened out again in stride. */
    private static final Beats SHOULDER = Beats
            .from(BodyPose.torso(14, -20, -4).head(4, .1))
            .to(ARRIVED, BodyPose.torso(26, -66, 15).hips(.6, 1.6).stand(.4, -7, .8, 6.6).head(4, .05), Ease.SNAP)
            .hold(5)
            .to(12, BodyPose.torso(9, 6, 2).head(-2, .2), Ease.SMOOTH);

    /** Low and wide: gathered over both hands, then sunk to the floor in a stance as wide as the ring, head up. */
    private static final Beats WIDE = Beats
            .from(BodyPose.torso(22, 0, 0).hips(0, -.4).stand(1.5, -2.5, 1.5, 2.5).head(-4, .2))
            .hold(GATHER_LOW)
            .to(SWEPT, BodyPose.torso(42, 0, 0).hips(0, .3).stand(6.8, 1.2, 6.8, -1.2).head(-34, 0), Ease.SNAP)
            .hold(10)
            .to(18, FEEL, Ease.SMOOTH);

    /** Point blank: a palm laid on them and not a thing moving, then an inch of it out of the hips, stopped dead. */
    private static final Beats POINT = Beats
            .from(BodyPose.torso(2, -16, -3).hips(-.3, -.7).stand(1.4, -4.5, 1.4, 4).head(0, .1).aim(1, 0))
            .hold(LAID - .6F)
            .to(LAID + .5F, BodyPose.torso(15, 30, 4).hips(.3, 1.9).stand(.4, -7, .8, 6.6).head(-4, .1).aim(1, 0), Ease.DRIVE)
            .hold(LAID + 4)
            .to(13, FEEL, Ease.SMOOTH);

    /** Every band at once: hugged in and shaking, then thrown open with the chest at the sky, and left hanging heavy off it. */
    private static final Beats FEEDBACK = Beats
            .from(BodyPose.torso(26, 0, 0).hips(0, -.4).stand(1.4, -2, 1.4, 2).head(16, 0))
            .hold(CLUTCHED)
            .to(LOOSED, BodyPose.torso(-26, 0, 0).hips(0, .6).lift(1.4).stand(4.2, -1.5, 4.2, 1.5).head(-24, 0), Ease.SNAP)
            .hold(15)
            .to(26, BodyPose.torso(10, 0, 0).stand(3.4, -3, 3.4, 3).head(-8, 0), Ease.SMOOTH);

    // The door: both hands in the gap, and the weight thrown the other way.

    /** Torn open between their own feet, and straight down through it: folded over the hands, then as thin as a nail. */
    private static final Beats LEAP = Beats
            .from(BodyPose.torso(52, 0, 0).stand(3.2, -1, 3.2, 1).head(-6, 0))
            .to(RIPPED, BodyPose.torso(30, 0, 0).stand(3.6, 0, 3.6, 0).head(10, 0), Ease.SNAP)
            .to(4.5F, BodyPose.torso(-7, 0, 0).lift(1.2).head(-10, 0), Ease.DRIVE)
            .hold(THROUGH)
            .to(16, BodyPose.torso(16, -10, -2).stand(2.6, -4.5, 2.6, 4).head(-10, .2), Ease.SMOOTH);

    /** Hauled open where the fist was going: right back off it on the rear leg, the head tipped out of its way, watching it go in. */
    private static final Beats FIST = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.5, -4, 1.5, 3.5))
            .to(HAULED, BodyPose.torso(-20, -10, -12).hips(-1.8, -1.6).stand(2.6, -6, 2.6, 5).head(12, .3), Ease.SNAP)
            .hold(8)
            .to(15, FEEL, Ease.SMOOTH);

    /** Planted: both palms set on the air and leaned on till it takes, then peeled off one after the other, stepping back to look. */
    private static final Beats PLANT = Beats
            .from(FEEL)
            .to(2, BodyPose.torso(20, 0, 0).hips(0, 1).stand(1.8, -6.5, 1.8, 6).head(-8, 0).aim(1, 1), Ease.SNAP)
            .hold(5)
            .to(9, BodyPose.torso(-7, -20, -3).hips(-.4, -1.6).stand(1.6, -5.5, 1.6, 3).head(2, .1), Ease.SMOOTH)
            .to(14, FEEL, Ease.SMOOTH);

    /** Falling with a door under them: flat out along it, both arms down ahead scooping, the head up. */
    private static final Beats SCOOP = Beats
            .from(BodyPose.torso(10, 0, 0))
            .to(4, BodyPose.torso(58, 0, 0).head(-38, 0), Ease.SMOOTH);

    /** The ground turned over: down with the fingers under its edge, straining, then heaved up overhead off the thighs. */
    private static final Beats UPTURN = Beats
            .from(BodyPose.torso(20, 0, 0).stand(2, -3, 2, 3))
            .to(GRIPPED, BodyPose.torso(58, 0, 0).hips(0, -1.4).stand(5.4, .6, 5.4, -.6).head(-26, 0), Ease.SMOOTH)
            .hold(HEAVE - 1)
            .to(HEAVED, BodyPose.torso(-24, 0, 0).hips(0, 1).lift(1.4).stand(3, -4, 3, 3.4).head(-14, 0), Ease.DRIVE)
            .hold(HEAVED + 4)
            .to(HEAVED + 9, BodyPose.torso(4, 0, 0).stand(2, -4, 2, 3.5), Ease.SMOOTH);

    /** Doors flung down either side at a run: one shoulder dropped into it, then the other. */
    private static final Beats SCATTER = Beats
            .from(BodyPose.torso(16, 26, 10).head(-8, .1))
            .to(2.5F, BodyPose.torso(26, 34, 18).head(-18, .1), Ease.SNAP)
            .hold(4.5F)
            .to(7, BodyPose.torso(26, -34, -18).head(-18, .1), Ease.SNAP)
            .hold(9)
            .to(14, BodyPose.torso(12, 0, 0).head(-6, .1), Ease.SMOOTH);

    // The step: through without breaking it.

    /** Off one foot through a door in mid-run: hurdling it, one long line from the hand ahead to the foot behind. */
    private static final Beats STRIDE = Beats
            .from(BodyPose.torso(12, -14, 0).head(-6, .1))
            .to(2.5F, BodyPose.torso(34, 24, 4).lift(1).head(-26, .1), Ease.SNAP)
            .hold(6)
            .to(12, BodyPose.torso(14, -6, 0).head(-10, .2), Ease.SMOOTH);

    /** Down out of a door that caught a fall: all of it taken on one knee, a hand to the ground, and pushed straight on into a step. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(8, -8, 0).stand(2, 2, 2, -2).head(-6, .1))
            .to(CAME_DOWN, BodyPose.torso(46, -20, -6).hips(0, .8).stand(3.2, 5.6, 3, -6.4).head(-36, .2), Ease.SNAP)
            .hold(3.5F)
            .to(STEPPED, BodyPose.torso(18, 12, 3).stand(2.2, -5, 2, 4.6).head(-14, .2), Ease.DRIVE)
            .to(14, BodyPose.torso(3, 0, 0).stand(1.4, -1.4, 1.4, 1.4).head(0, .5), Ease.SMOOTH);

    /** A knock: in close with an ear to it, three raps from the wrist, then leaning back to see who comes. */
    private static final Beats KNOCK = Beats
            .from(BodyPose.torso(10, 22, 6).hips(.6, .6).stand(1.4, -4, 1.4, 3.6).head(4, .5))
            .hold(7)
            .to(10, BodyPose.torso(-6, 4, -5).hips(-.5, -.8).stand(1.4, -4, 1.4, 3).head(-4, .3), Ease.SMOOTH);

    /** Reached through it to the shoulder, feeling about for something, then hauled back out with it. */
    private static final Beats REACH = Beats
            .from(FEEL)
            .to(2, BodyPose.torso(20, 46, 10).hips(.5, 1.8).stand(.8, -6.5, 1, 6.4).head(6, .5).aim(1, 0), Ease.DRIVE)
            .hold(7)
            .to(9, BodyPose.torso(-13, -24, -5).hips(-.4, -1.5).stand(1.6, -6.6, 1.6, 3.6).head(6, .1), Ease.SNAP)
            .to(14, FEEL, Ease.SMOOTH);

    /** Out of the sky onto somebody: one palm down at them, one knee up, the other arm thrown straight up behind. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(-8, 0, 0))
            .to(4, BodyPose.torso(34, 30, 8).head(6, .1), Ease.DRIVE);

    // The feel: a head tipped after a sound, one open hand, and the feet hardly there.

    /** Listening: gone quite still, the head right over to one side after it. */
    private static final Beats LISTEN = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1, -1.5, 1, 1.5))
            .to(5, BodyPose.torso(12, -18, -11).hips(-1.1, -.2).stand(1, -1.8, 1, 1.8).head(16, .9), Ease.SMOOTH);

    /** A hand up in the draught of a door that was here: the whole of them following it across. */
    private static final Beats WIND = Beats
            .from(BodyPose.torso(-4, -22, -5).hips(-.8, -.4).stand(1.4, -3.4, 1.4, 3).head(-8, .8))
            .to(16, BodyPose.torso(-6, 28, 6).hips(.9, .1).stand(1.4, -3.4, 1.4, 3).head(-10, .8), Ease.SMOOTH)
            .to(22, FEEL, Ease.SMOOTH);

    /** Past somebody at a run with one hand let trail back over them. */
    private static final Beats BRUSH = Beats
            .from(BodyPose.torso(10, 0, 0))
            .to(3, BodyPose.torso(16, 32, 12).head(-6, .1), Ease.SMOOTH);

    /** Two fingers up, and the blow stops in the air in front of them: hardly bothered, up on one hip. */
    private static final Beats HANG = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.4, -4, 1.4, 3))
            .to(ARRIVED, BodyPose.torso(-10, 24, -7).hips(1.7, -1).stand(1, -4.6, 2.4, 3.2).head(-6, .1).aim(1, 0), Ease.SNAP)
            .hold(9)
            .to(16, FEEL, Ease.SMOOTH);

    /** It stops: both hands clapped to the ears, buckled over them; then the head shaken, and nothing. */
    private static final Beats DEAF = Beats
            .from(BodyPose.torso(-10, 8, 4).stand(2, -4, 2, 3))
            .to(3, BodyPose.torso(38, -8, -6).hips(-.4, -1.2).stand(3.2, -2.4, 3.2, 2.4).head(24, .6), Ease.SNAP)
            .hold(12)
            .to(20, BodyPose.torso(16, 0, 0).stand(2, -3, 2, 3).head(12, .4), Ease.SMOOTH);

    private VibeMotion() {}

    /** The raps of a knock, for the arm and the hand: 1 as each lands. */
    public static float rap(float age) { return Math.max(Beats.jolt(age, 1.2F, 1.8F), Math.max(Beats.jolt(age, 3.6F, 1.8F), Beats.jolt(age, 6, 2))); }

    /** How hard a note that broke at {@code at} still rings: 1 as it breaks, gone {@link #RING} ticks later, 0 before. */
    public static float ringing(float age, float at) { return Beats.jolt(age, at, RING); }

    /** The shiver of that ring-down, either way of nothing: for an arm or a hand. */
    public static float shiver(float age, float at) { return ringing(age, at) * Mth.sin((age - at) * 2.6F); }

    /** How hard the held blast's last pulse still kicks: 1 as it leaves the palm, gone four ticks later. */
    public static float pulse(float age) { return age < GATHERED ? 0 : Beats.jolt((age - GATHERED) % PULSE, 0, 4); }

    /** The tremor of a note being found, for an arm or a hand: nothing at first, climbing to 1 as it breaks at {@code found}. */
    public static float tremor(float age, float found) {
        return age >= found ? 0 : Mth.sin(age * 3.6F) * Beats.between(age, 0, found);
    }

    /**
     * Finding the note, until it breaks at {@code found}: a loose slow sway of the shoulders that dies away as a fast
     * small tremor climbs in its place (the drawing's rings do the same: few loose lobes, then many tight ones).
     */
    private static BodyPose tuning(BodyPose shape, float age, float found) {
        if (age >= found) return shape;
        float k = Beats.between(age, 0, found), in = Beats.settled(age, 0);
        return shape.sway(Beats.wave(age, 1.7F, (.2 + 1.1 * k) * in), Beats.wave(age, 7, 2.2 * (1 - k) * in),
                Beats.wave(age, 2.3F, .8 * k * in), 0, 0);
    }

    /** The ring-down after a note breaks at {@code at}: the whole body shivers, and it dies away in {@link #RING} ticks. */
    private static BodyPose rung(BodyPose shape, float age, float at) {
        float left = ringing(age, at);
        return left <= 0 ? shape : shape.sway(Beats.wave(age - at, 2.2F, 1.6 * left), Beats.wave(age - at, 3.2F, 2.4 * left),
                Beats.wave(age - at, 2.6F, 2.2 * left), 0, 0);
    }

    /** Trembling as the frequency fights back, faded in once the shape has settled. */
    private static BodyPose strained(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 1.8F, size) * Beats.settled(age, from), 0, Beats.wave(age, 2.6F, size * .6) * Beats.settled(age, from), 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case VIBE_PALM -> rung(PALM.at(age), age, ARRIVED);
            case VIBE_CROSS -> rung(CROSS.at(age), age, 2.5F);
            case VIBE_PUNCH -> rung(PUNCH.at(age), age, ARRIVED);
            case VIBE_KICK -> KICK.at(age);
            case VIBE_GROUND -> GROUND.at(age);
            case VIBE_SIDESTEP -> SIDESTEP.at(age);
            case VIBE_HOP -> HOP.at(age);
            case VIBE_STEP -> STEP.at(age);
            // The hand sweeps slowly across what it reads.
            case VIBE_READ -> READ.at(age).sway(0, Beats.wave(age, 13, 2.5) * Beats.settled(age, 2), 0, 0, 0);
            case VIBE_MARK -> MARK.at(age);
            // Braced on the breach, shivering with it.
            case VIBE_GUARD -> GUARD.at(age).sway(Beats.wave(age, 2.1F, .4) * Beats.settled(age, 3), 0, 0, 0, 0);
            // Leaning in against the tear, the tremor climbing as it is forced open.
            case VIBE_CHANNEL -> CHANNEL.at(age).sway(
                    Beats.wave(age, 1.9F, .3 + .9 * Beats.between(age, REACHED, 30)) * Beats.settled(age, REACHED), 0, 0, 0, 0);
            case VIBE_BLAST -> rung(tuning(BLAST.at(age), age, FOUND_PALM), age, FOUND_PALM);
            case VIBE_REVERB -> rung(tuning(REVERB.at(age), age, FOUND_HEAVY), age, FOUND_HEAVY);
            case VIBE_STREAM -> {
                // The held note shakes all of them, and every pulse that leaves the palm rocks them back off it.
                float kick = pulse(age);
                yield STREAM.at(age).sway(Beats.wave(age, 1.8F, .5) * Beats.settled(age, GATHERED) - 5 * kick, 0, 0, 0, -.9 * kick);
            }
            case VIBE_RETURN -> rung(RETURN.at(age), age, CAUGHT + .5F);
            case VIBE_OPEN -> rung(OPEN.at(age), age, TORN);
            case VIBE_LOCK -> rung(tuning(LOCK.at(age), age, LOCKED - 1.5F), age, LOCKED);
            case VIBE_RIFT -> age < DRAGGING ? strained(RIFT.at(age), age, RAISED, .8) : rung(RIFT.at(age), age, DRAGGED);
            case VIBE_AWAKEN -> rung(tuning(AWAKEN.at(age), age, AWAKENED), age, AWAKENED + 1);

            case VIBE_SLAM -> rung(SLAM.at(age), age, DRIVEN);
            case VIBE_SHOULDER -> rung(SHOULDER.at(age), age, ARRIVED);
            case VIBE_WIDE -> rung(WIDE.at(age), age, SWEPT);
            case VIBE_POINT -> rung(POINT.at(age), age, LAID + .5F);
            case VIBE_FEEDBACK -> age < CLUTCHED ? strained(FEEDBACK.at(age), age, -4, 2.2)
                    : FEEDBACK.at(age).sway(Beats.wave(age, 2.1F, 1.5) * (1 - Beats.move(age, 14, 24, Ease.SMOOTH)), 0, Beats.wave(age, 2.7F, 1.8) * (1 - Beats.move(age, 14, 24, Ease.SMOOTH)), 0, 0);
            case VIBE_LEAP -> LEAP.at(age);
            case VIBE_FIST -> rung(FIST.at(age), age, HAULED);
            case VIBE_PLANT -> PLANT.at(age).sway(Beats.wave(age, 1.9F, .7) * (1 - Beats.move(age, 4, 7, Ease.SMOOTH)), 0, 0, 0, 0);
            case VIBE_SCOOP -> SCOOP.at(age).sway(Beats.wave(age, 14, 3), Beats.wave(age, 19, 5), Beats.wave(age, 11, 4), 0, 0);
            case VIBE_UPTURN -> age < HEAVE - 1 ? strained(UPTURN.at(age), age, GRIPPED, .4 + 1.1 * Beats.between(age, GRIPPED, HEAVE)) : rung(UPTURN.at(age), age, HEAVED);
            case VIBE_SCATTER -> SCATTER.at(age);
            case VIBE_STRIDE -> STRIDE.at(age);
            case VIBE_LAND -> LAND.at(age);
            case VIBE_KNOCK -> KNOCK.at(age).sway(1.6 * rap(age), 0, 0, 0, 0);
            case VIBE_REACH -> REACH.at(age).sway(0, Beats.wave(age, 3.4F, 3) * Beats.settled(age, 1) * (1 - Beats.move(age, 6, 7, Ease.SMOOTH)), 0, 0, 0);
            case VIBE_DIVE -> DIVE.at(age).sway(Beats.wave(age, 2.3F, .9), 0, Beats.wave(age, 3.1F, 1.2), 0, 0);
            // Dead still but for a nod, very small, to what they hear.
            case VIBE_LISTEN -> LISTEN.at(age).sway(Math.max(0, Beats.wave(age, 20, 1.6)) * Beats.settled(age, 5), 0, 0, 0, 0);
            case VIBE_WIND -> WIND.at(age).sway(0, 0, Beats.wave(age, 9, 1.6), 0, 0);
            case VIBE_BRUSH -> BRUSH.at(age).sway(0, Beats.wave(age, 12, 3), 0, 0, 0);
            case VIBE_HANG -> rung(HANG.at(age), age, ARRIVED);
            case VIBE_DEAF -> DEAF.at(age).sway(0, Beats.wave(age - 8, 4.5F, 13) * Beats.settled(age, 7) * (1 - Beats.move(age, 14, 19, Ease.SMOOTH)), 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
