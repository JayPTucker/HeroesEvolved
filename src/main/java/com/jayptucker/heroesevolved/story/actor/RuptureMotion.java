package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Shape;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Track;
import net.minecraft.util.Mth;

import static com.jayptucker.heroesevolved.story.actor.ActorMotion.*;

/**
 * How Sylar's body dies (docs/the-living-seal.md, "His death and the black hole"), on the actors' frames
 * ({@link ActorMotion}) and {@link GripGeometry}'s beats: the light breaks through him and he starts at the one he threw
 * again; Peter's grip stops him mid-step and hauls him up, and he hangs in it, breathing, fighting it now and then, crushed
 * by whatever Peter throws at him; then all he has drawn in to his chest, flung open for the wave, a long look down at them,
 * and up, until both hands go up and tear the hole open and it has him by them. With no Peter he gets up off his knee for it.
 *
 * <p>Read by {@code SylarRenderer} off the film's clocks, not off a synced pose, so his body and the shared places he is put
 * at never come apart. Three shapes that look nothing alike carry it: clamped straight in the grip, shut like a fist before
 * the wave, and wide open in it.</p>
 */
public final class RuptureMotion {
    private RuptureMotion() {}

    private static Shape shape() { return new Shape(); }

    /** Hanging by the chest from a hand that is not there: the shoulders up, the arms clamped a little out, the legs loose under him. */
    private static Shape hangs() {
        return shape().arms(.14F, 0, .24F, .1F, 0, -.27F).legs(-.16F, .05F, .12F, -.06F).knees(.22F, .5F)
                .body(BodyPose.torso(7, 0, 0)).head(30, 0);
    }

    /** From {@link LastCutGeometry#CRACK} on the cut's own clock, with Peter there. */
    private static final Track CATCH;
    /** From his last words' end on the victory's clock, out of Peter's grip, and up off his knee. */
    private static final Track HUNG, KNELT;

    static {
        int lurch = GripGeometry.LURCH - LastCutGeometry.CRACK, closed = GripGeometry.CLOSED - LastCutGeometry.CRACK,
                hoist = GripGeometry.HOIST - LastCutGeometry.CRACK, up = GripGeometry.UP - LastCutGeometry.CRACK;
        // As the burst left him (SylarRenderer's CRACKING), then thrown open by the light, doubled over it, and at them.
        CATCH = new Track(shape().arms(-.9F, -.35F, .35F, -.9F, .35F, -.35F).legs(0, .04F, 0, -.04F).head(20, 0))
                .to(4, shape().arms(-.35F, 0, 1.05F, -.25F, 0, -1.15F).legs(.12F, .1F, -.1F, -.1F)
                        .body(BodyPose.torso(-17, -6, 4)).head(-26, 0), Ease.SNAP)
                .to(lurch, shape().arms(.45F, .1F, .35F, -.55F, .2F, -.15F).legs(.35F, .06F, -.3F, -.06F).knees(.3F, .35F)
                        .body(BodyPose.torso(20, -20, 0).hips(0, -1)).head(-16, 0).drop(.03F), Ease.SMOOTH)
                // Two dragging steps, a clawed hand out in front of him.
                .to(lurch + 7, shape().arms(-1.5F, -.08F, .02F, .55F, 0, -.45F).legs(-.52F, .06F, .5F, -.05F).knees(.2F, .3F)
                        .body(BodyPose.torso(21, 22, 0).hips(0, 1.6)).head(-18, 0).drop(.045F), Ease.DRIVE)
                .to(closed - 2, shape().arms(-1.68F, -.1F, 0, .6F, 0, -.5F).legs(.5F, .05F, -.55F, -.06F).knees(.35F, .15F)
                        .body(BodyPose.torso(26, 26, 0).hips(0, 2.2)).head(-22, 0).drop(.05F), Ease.SMOOTH)
                // Stopped dead: whatever was reaching is slammed shut against him, the back straight, the chin forced up.
                .to(closed + 2, shape().arms(-.12F, .05F, .03F, .1F, 0, -.04F).legs(.28F, .02F, -.34F, -.02F).knees(.2F, .1F)
                        .body(BodyPose.torso(-9, 4, 0)).head(-32, 0).drop(.02F), Ease.SNAP)
                .to(hoist, shape().arms(-.08F, .05F, .02F, .06F, 0, -.02F).legs(.2F, .01F, -.26F, -.01F).knees(.12F, .06F)
                        .body(BodyPose.torso(-11, 2, 0)).head(-34, 0), Ease.SMOOTH)
                // Hauled back and up: the chest goes first, and the head and legs are left behind it.
                .to(hoist + 5, shape().arms(-.7F, 0, .3F, -.6F, 0, -.35F).legs(-.75F, .08F, -.45F, -.06F).knees(.7F, .45F)
                        .body(BodyPose.torso(24, 0, 0)).head(22, 0), Ease.SNAP)
                .to(up + 3, shape().arms(.3F, 0, .35F, .25F, 0, -.4F).legs(.3F, .05F, .42F, -.06F).knees(.4F, .6F)
                        .body(BodyPose.torso(-5, 0, 0)).head(8, 0), Ease.SMOOTH)
                .to(up + 14, hangs(), Ease.SMOOTH);

        HUNG = after(new Track(hangs().head(12, 0))
                // His last line: the chin comes up, and the shoulders go back against the hand that has him.
                .to(EndGeometry.HOLE_LINE - 2, hangs().head(14, 0), Ease.SMOOTH)
                .to(EndGeometry.HOLE_LINE + 6, hangs().arms(.2F, 0, .3F, .2F, 0, -.3F).body(BodyPose.torso(-4, 0, 0)).head(-2, 0), Ease.SMOOTH)
                .to(GripGeometry.GATHER, hangs().arms(.22F, 0, .34F, .22F, 0, -.34F).body(BodyPose.torso(-6, 0, 0)).head(2, 0), Ease.SMOOTH),
                true);
        KNELT = after(new Track(shape().arms(-.75F, 0, .15F, .3F, 0, -.2F).legs(-1.23F, 0, -.1F, 0).knees(1.23F, 1.65F)
                        .body(BodyPose.torso(8, 0, 0)).head(4, 0).drop(.25F))
                // A hand on the knee, everything pushed up through it; still bent as he comes up, and then not.
                .to(7, shape().arms(-.62F, -.1F, .1F, .2F, 0, -.2F).legs(-1.23F, 0, -.1F, 0).knees(1.23F, 1.65F)
                        .body(BodyPose.torso(25, 0, 0)).head(10, 0).drop(.25F), Ease.SMOOTH)
                .to(17, shape().arms(-.5F, -.05F, .1F, .05F, 0, -.16F).legs(-.8F, .08F, .2F, -.05F).knees(.8F, .95F)
                        .body(BodyPose.torso(29, 0, 0)).head(4, 0).drop(.107F), Ease.SMOOTH)
                .to(EndGeometry.HOLE_LINE + 2, shape().arms(.08F, 0, .16F, .1F, 0, -.18F).legs(-.1F, .06F, .14F, -.07F).knees(.05F, .08F)
                        .body(BodyPose.torso(11, 0, 0)).head(-4, 0), Ease.SMOOTH)
                .to(GripGeometry.GATHER, shape().arms(.14F, 0, .24F, .14F, 0, -.26F).legs(-.12F, .07F, .15F, -.08F)
                        .body(BodyPose.torso(-3, 0, 0)).head(0, 0), Ease.SMOOTH),
                false);
    }

    /** From {@link GripGeometry#GATHER} on it is the same for both but for his feet: under him in the grip, on the ground without it. */
    private static Track after(Track track, boolean hung) {
        int wave = EndGeometry.WAVE, open = EndGeometry.HOLE_OPEN;
        return track
                // Drawn in: shut round his own heart, both fists hauled in to it, tighter and tighter.
                .to(GripGeometry.GATHER + 13, legs(hung, .8F, shape().arms(-1.02F, -.72F, 0, -1.1F, .72F, 0).body(BodyPose.torso(27, 0, 0)).head(24, 0)), Ease.SMOOTH)
                .to(wave - 5, legs(hung, .95F, shape().arms(-1.12F, -.8F, 0, -1.2F, .8F, 0).body(BodyPose.torso(33, 0, 0)).head(30, 0)), Ease.SMOOTH)
                .to(wave - 1, legs(hung, 1.1F, shape().arms(-1.0F, -.86F, 0, -1.06F, .86F, 0).body(BodyPose.torso(39, 0, 0)).head(36, 0)), Ease.SMOOTH)
                // And let go.
                .to(wave + 2, shape().arms(-.2F, 0, 1.72F, -.14F, 0, -1.78F).legs(.42F, .2F, .55F, -.22F).knees(.5F, .85F)
                        .body(BodyPose.torso(-30, 0, 0)).head(-40, 0), Ease.SNAP)
                .to(wave + 9, shape().arms(-.12F, 0, 1.5F, -.08F, 0, -1.55F).legs(.32F, .16F, .46F, -.18F).knees(.42F, .8F)
                        .body(BodyPose.torso(-23, 0, 0)).head(-32, 0), Ease.SMOOTH)
                // A look down at what it did to them.
                .to(wave + 18, shape().arms(.12F, 0, .62F, .1F, 0, -.66F).legs(-.1F, .06F, .14F, -.06F).knees(.24F, .4F)
                        .body(BodyPose.torso(4, 0, 0)).head(28, 0), Ease.SMOOTH)
                .to(wave + 32, shape().arms(.02F, 0, .78F, .02F, 0, -.82F).legs(-.42F, .05F, .1F, -.05F).knees(.86F, .2F)
                        .body(BodyPose.torso(1, 0, 0)).head(24, 0), Ease.SMOOTH)
                // His face goes up to where it will be, and then all of him winds up to it.
                .to(GripGeometry.REACHES, shape().arms(-.05F, 0, .95F, -.05F, 0, -1.0F).legs(-.36F, .05F, .12F, -.05F).knees(.8F, .24F)
                        .body(BodyPose.torso(-6, 0, 0)).head(-26, 0), Ease.SMOOTH)
                .to(open - 7, shape().arms(.72F, 0, .42F, .72F, 0, -.42F).legs(-.62F, .06F, -.4F, -.06F).knees(1.1F, .95F)
                        .body(BodyPose.torso(20, 0, 0)).head(-24, 0), Ease.SMOOTH)
                .to(open, shape().arms(-2.75F, .12F, .2F, -2.75F, -.12F, -.2F).legs(.26F, .08F, .38F, -.08F).knees(.2F, .4F)
                        .body(BodyPose.torso(-19, 0, 0)).head(-42, 0), Ease.DRIVE)
                // It has him by them.
                .to(open + 12, shape().arms(-3.0F, .05F, .12F, -2.92F, -.05F, -.1F).legs(.16F, .05F, .26F, -.05F).knees(.14F, .3F)
                        .body(BodyPose.torso(-10, 0, 0)).head(-36, 0), Ease.SMOOTH)
                .to(EndGeometry.SWALLOWED, shape().arms(-3.1F, 0, .04F, -3.08F, 0, -.03F).legs(.05F, .02F, .08F, -.02F).knees(.03F, .06F)
                        .body(BodyPose.torso(-4, 0, 0)).head(-30, 0), Ease.SMOOTH);
    }

    /** Drawn up under him, or bent over his own feet on the ground, {@code k} of the way. */
    private static Shape legs(boolean hung, float k, Shape s) {
        return hung ? s.legs(-.95F * k, .05F, -.62F * k, -.05F).knees(1.25F * k, 1.1F * k)
                : s.legs(-.72F * k, .12F, -.12F * k, -.13F).knees(.97F * k, .74F * k).drop(.085F * k);
    }

    /**
     * His whole body, or null while it is one of the renderer's own poses: {@code c} on the cut's own clock, {@code a} on the
     * victory's, {@code u} into what they say to him, his face lifted to them {@code lift} of the way.
     */
    public static float[] frame(Cast cast, float c, float a, float u, float lift) {
        boolean hung = cast.peter();
        if (a >= EndGeometry.SWALLOWED || a < 0 && (!hung || c < LastCutGeometry.CRACK)) return null;
        Shape s = new Shape();
        float[] f = a >= 0 ? (hung ? HUNG : KNELT).at(a) : CATCH.at(c - LastCutGeometry.CRACK);
        System.arraycopy(f, 0, s.v, 0, SIZE);
        if (a >= 0) after(s, a, hung); else caught(s, c, u, lift, GripGeometry.wrung(cast, u));
        return s.v;
    }

    private static float wave(float t, float period, double size) { return (float) Beats.wave(t, period, size); }
    private static float deg(double d) { return (float) Math.toRadians(d); }

    private static void caught(Shape s, float c, float u, float lift, float wrung) {
        // The light tearing at him; then everything he has against the hand that stopped him.
        float torn = (1 - Beats.between(c, GripGeometry.LURCH - 4, GripGeometry.LURCH + 4)), stopped = Beats.between(c, GripGeometry.CLOSED, GripGeometry.CLOSED + 2);
        float shake = .05F * torn + .045F * stopped * (1 - Beats.between(c, GripGeometry.UP + 4, GripGeometry.UP + 18));
        s.add(RIGHT_ARM, wave(c, 2.3F, shake)).add(LEFT_ARM, -wave(c + 1, 2.6F, shake)).add(HEAD, wave(c, 1.9F, shake)).add(BODY + 1, wave(c, 2.1F, shake * .7));
        float hangs = Beats.settled(c, GripGeometry.UP);
        if (hangs <= 0) return;
        dangle(s, c, hangs * (1 - .7F * wrung));
        // Every few seconds he fights it: the back arches off it, a knee comes up, the shoulders wrench round; and it does nothing.
        float x = (c + 38) % 83, fights = c < GripGeometry.UP + 24 ? 0 : hangs * Mth.clamp(Math.min(x / 3, (17 - x) / 8), 0, 1) * (1 - wrung);
        int side = ((int) ((c + 38) / 83) & 1) == 0 ? 1 : -1;
        s.add(BODY, deg(-13 * fights)).add(BODY + 1, side * deg(15 * fights + wave(x, 3.1F, 3) * fights)).add(HEAD, deg(-14 * fights))
                .add(RIGHT_ARM + 2, .12F * fights + wave(x, 2.3F, .05) * fights).add(LEFT_ARM + 2, -.12F * fights - wave(x, 2.6F, .05) * fights)
                .add(side > 0 ? RIGHT_LEG : LEFT_LEG, -.5F * fights).add(side > 0 ? KNEES : KNEES + 1, .75F * fights);
        // His face comes up to them.
        s.add(HEAD, deg(-20 * lift * (1 - wrung)));
        // The hand shuts on him: the arms slammed in, the head driven back, the legs pulled up out of it.
        s.add(RIGHT_ARM + 2, -.2F * wrung).add(LEFT_ARM + 2, .23F * wrung).add(BODY, deg(-16 * wrung)).add(HEAD, deg(-44 * wrung))
                .add(RIGHT_LEG, -.35F * wrung).add(KNEES, .55F * wrung).add(LEFT_LEG, -.2F * wrung).add(KNEES + 1, .3F * wrung)
                .add(BODY + 1, wave(u, 2.2F, .05 * wrung)).add(RIGHT_ARM, wave(u, 1.9F, .05 * wrung)).add(LEFT_ARM, wave(u, 2.3F, .05 * wrung));
    }

    /** Loose under whatever holds him up: a slow turn, breath, the legs after the rest of him. */
    private static void dangle(Shape s, float t, float k) {
        s.add(BODY, deg(wave(t, 41, 1.6) * k)).add(BODY + 1, deg(wave(t, 97, 4) * k)).add(BODY + 2, deg(wave(t, 73, 2.2) * k)).add(HEAD, deg(wave(t + 6, 41, 1.4) * k))
                .add(RIGHT_LEG, wave(t, 73, .07) * k).add(LEFT_LEG, wave(t + 19, 73, .08) * k)
                .add(RIGHT_ARM, wave(t, 59, .04) * k).add(LEFT_ARM, wave(t + 9, 59, .04) * k);
    }

    private static void after(Shape s, float a, boolean hung) {
        int wave = EndGeometry.WAVE;
        if (hung) dangle(s, a, 1 - Beats.between(a, GripGeometry.GATHER, GripGeometry.GATHER + 10));
        else s.add(BODY, deg(wave(a, 38, 1.6))).add(HEAD, deg(wave(a, 38, -1)));
        // Shut, he shakes, and harder; open, it is still tearing out of him.
        float hard = a < wave ? Beats.between(a, GripGeometry.GATHER + 4, wave) : 1.25F * (1 - Beats.between(a, wave + 4, wave + 16));
        s.add(RIGHT_ARM, wave(a, 1.9F, .07 * hard)).add(LEFT_ARM, -wave(a + 1, 2.2F, .07 * hard)).add(HEAD, wave(a, 1.7F, .05 * hard)).add(BODY + 1, wave(a, 2.1F, .035 * hard));
        // In the air on nothing: the slow drift of someone holding himself up.
        float floats = Beats.between(a, wave + 12, wave + 24) * (1 - Beats.between(a, GripGeometry.REACHES, GripGeometry.REACHES + 6));
        s.add(RIGHT_ARM + 2, wave(a, 47, .07) * floats).add(LEFT_ARM + 2, -wave(a + 5, 47, .07) * floats).add(LEFT_LEG, wave(a, 39, .06) * floats).add(BODY + 1, deg(wave(a, 61, 4) * floats));
        // By the hands into it: everything behind them streams and whips.
        float streams = Beats.between(a, EndGeometry.HOLE_OPEN, EndGeometry.HOLE_OPEN + 10);
        s.add(RIGHT_LEG, wave(a, 8, .24) * streams).add(LEFT_LEG, wave(a + 3, 8, .24) * streams).add(KNEES, .12F * streams + wave(a, 8, .12) * streams)
                .add(KNEES + 1, .12F * streams + wave(a + 3, 8, .12) * streams).add(BODY + 1, deg(wave(a, 15, 7) * streams)).add(HEAD + 1, wave(a, 13, .1) * streams);
    }
}
