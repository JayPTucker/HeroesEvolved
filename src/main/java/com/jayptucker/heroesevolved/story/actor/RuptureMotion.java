package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.PartingGeometry;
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
 * by whatever Peter throws at him; then it goes in him, more of it and more, and nothing he does keeps it in: a wave of it out of him, his own two
 * hands and what is wrong with them, what he has left to say, and up off the ground by the chest, until he goes into the middle of himself.
 *
 * <p>Read by {@code SylarRenderer} off the film's clocks, not off a synced pose, so his body and the shared places he is put
 * at never come apart. Before any of it, with somebody to part from ({@link PartingGeometry}), he is on his knees laughing at them. Shapes that look
 * nothing alike carry it: clamped straight in the grip, shut like a fist, wide open, and bent over his own hands.</p>
 */
public final class RuptureMotion {
    private RuptureMotion() {}

    private static Shape shape() { return new Shape(); }

    /** Hanging by the chest from a hand that is not there: the shoulders up, the arms clamped a little out, the legs loose under him. */
    private static Shape hangs() {
        return shape().arms(.14F, 0, .24F, .1F, 0, -.27F).legs(-.16F, .05F, .12F, -.06F).knees(.22F, .5F)
                .body(BodyPose.torso(7, 0, 0)).head(30, 0);
    }

    /** As the burst left him (SylarRenderer's CRACKING). */
    private static Shape left() { return shape().arms(-.9F, -.35F, .35F, -.9F, .35F, -.35F).legs(0, .04F, 0, -.04F).head(20, 0); }
    /** Down on both knees; {@code sat}, back on his heels. */
    private static Shape knelt(float sat) {
        return shape().legs(Mth.lerp(sat, -.1F, -.98F), .09F, Mth.lerp(sat, -.1F, -.98F), -.09F).knees(Mth.lerp(sat, 1.65F, 2.5F), Mth.lerp(sat, 1.65F, 2.5F)).drop(Mth.lerp(sat, .25F, .41F));
    }
    /** What is left of him by the end of the parting: on his knees and a hand, his face up at the one it was done for, grinning. */
    private static Shape down() { return knelt(.15F).arms(-.55F, -.08F, .26F, -.85F, .74F, 0).body(BodyPose.torso(40, 6, 3)).head(-24, 0); }
    /** On one knee (SylarRenderer's KNEEL). */
    private static Shape kneels() {
        return shape().arms(-.75F, 0, .15F, .3F, 0, -.2F).legs(-1.23F, 0, -.1F, 0).knees(1.23F, 1.65F).body(BodyPose.torso(8, 0, 0)).head(4, 0).drop(.25F);
    }

    /** From thrown open by the light, wherever it had him: doubled over it, at them, stopped dead and hauled up. */
    private static Track lunges(Track track) {
        int lurch = GripGeometry.LURCH - LastCutGeometry.CRACK, closed = GripGeometry.CLOSED - LastCutGeometry.CRACK,
                hoist = GripGeometry.HOIST - LastCutGeometry.CRACK, up = GripGeometry.UP - LastCutGeometry.CRACK;
        return track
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
    }

    /** From {@link LastCutGeometry#CRACK} on the cut's own clock, with Peter there. */
    private static final Track CATCH;
    /** The parting ({@link PartingGeometry}'s clock): down on both knees and a hand, and laughing at them; then the same moment as {@link #CATCH}, from there, and without Peter. */
    private static final Track PARTED, UP_AGAIN, FLOORED;
    /** From his last words' end on the victory's clock, in Peter's grip, and on his knee. */
    private static final Track HUNG, KNELT;

    static {
        // As the burst left him, then thrown open by the light, doubled over it, and at them.
        CATCH = lunges(new Track(left())
                .to(4, shape().arms(-.35F, 0, 1.05F, -.25F, 0, -1.15F).legs(.12F, .1F, -.1F, -.1F)
                        .body(BodyPose.torso(-17, -6, 4)).head(-26, 0), Ease.SNAP));

        PARTED = new Track(left())
                // The legs go: a sway back, and down on both knees; and on over onto a hand, the other arm round where the blade was.
                .to(PartingGeometry.DOWN, shape().arms(-.5F, -.1F, .5F, -.62F, .4F, -.4F).legs(-.3F, .08F, -.22F, -.08F).knees(.55F, .45F)
                        .body(BodyPose.torso(-9, 6, 3).hips(0, -1)).head(-8, 0).drop(.06F), Ease.SMOOTH)
                .to(PartingGeometry.FALLEN - 5, knelt(.0F).arms(-.4F, 0, .55F, -.7F, .5F, -.2F).body(BodyPose.torso(6, 4, 2)).head(16, 0), Ease.DRIVE)
                .to(PartingGeometry.FALLEN, knelt(.1F).arms(-.62F, -.1F, .3F, -.85F, .72F, 0).body(BodyPose.torso(56, 6, 4)).head(20, 0), Ease.DRIVE)
                .to(PartingGeometry.FALLEN + 9, knelt(.12F).arms(-.5F, -.08F, .26F, -.85F, .74F, 0).body(BodyPose.torso(50, 5, 3)).head(26, 0), Ease.SMOOTH)
                .to(PartingGeometry.LAUGHS, knelt(.12F).arms(-.5F, -.08F, .26F, -.85F, .74F, 0).body(BodyPose.torso(49, 4, 3)).head(28, 0), Ease.SMOOTH)
                // A breath of it, to the ground; and then he comes up with it, all the way over, his arms gone wide.
                .to(PartingGeometry.LAUGHS + 10, knelt(.12F).arms(-.5F, -.08F, .26F, -.88F, .76F, 0).body(BodyPose.torso(43, 2, 2)).head(8, 0), Ease.SMOOTH)
                .to(PartingGeometry.HOWLS + 2, knelt(.55F).arms(-.1F, 0, .75F, -.12F, 0, -.85F).body(BodyPose.torso(-20, -4, -2)).head(-44, 0), Ease.SMOOTH)
                .to(PartingGeometry.HOWLS + 30, knelt(.6F).arms(-.02F, 0, .6F, -.35F, .1F, -.6F).body(BodyPose.torso(-13, -6, -2)).head(-34, 0), Ease.SMOOTH)
                // And down again out of it, still at it, to look at the one it was done for.
                .to(PartingGeometry.NEVER - 2, knelt(.35F).arms(-.42F, -.1F, .3F, -.8F, .7F, -.05F).body(BodyPose.torso(24, 4, 2)).head(-16, 0), Ease.SMOOTH)
                .to(PartingGeometry.TICKS, down(), Ease.SMOOTH);
        // The light throws him open where he is; and it is the light that has him up on his feet.
        UP_AGAIN = lunges(new Track(down()).to(4, knelt(.2F).arms(-.35F, 0, 1.25F, -.25F, 0, -1.35F).body(BodyPose.torso(-24, -6, 4)).head(-34, 0), Ease.SNAP));
        FLOORED = new Track(down()).to(4, knelt(.2F).arms(-.35F, 0, 1.25F, -.25F, 0, -1.35F).body(BodyPose.torso(-24, -6, 4)).head(-34, 0), Ease.SNAP)
                .to(16, knelt(.1F).arms(-.95F, -.5F, .2F, -.9F, .55F, -.2F).body(BodyPose.torso(20, 6, 0)).head(10, 0), Ease.SMOOTH)
                .to(LastCutGeometry.CRACKED - LastCutGeometry.CRACK - 6, knelt(.1F).arms(-.3F, 0, .8F, -.3F, 0, -.9F).body(BodyPose.torso(-12, -4, 0)).head(-30, 0), Ease.SMOOTH)
                .to(LastCutGeometry.KNELT - LastCutGeometry.CRACK, kneels(), Ease.SMOOTH);

        int split = EndGeometry.SPLITS[0], gather = GripGeometry.GATHER;
        HUNG = after(new Track(hangs().head(12, 0))
                .to(split - 1, hangs().head(16, 0), Ease.SMOOTH)
                // Something goes in him: he starts at it; he looks down; and he shuts himself round it, to keep it in.
                .to(split + 2, hangs().arms(-.35F, 0, .75F, -.3F, 0, -.8F).body(BodyPose.torso(-13, -5, 0)).head(-20, 0), Ease.SNAP)
                .to(gather + 5, hangs().arms(-.8F, -.55F, .12F, -.72F, .6F, -.12F).body(BodyPose.torso(11, 0, 0)).head(38, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 12, shut(.8F).arms(-1.02F, -.78F, 0, -1.1F, .78F, 0).body(BodyPose.torso(27, 0, 0)).head(24, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 5, shut(.95F).arms(-1.12F, -.86F, 0, -1.2F, .86F, 0).body(BodyPose.torso(33, 0, 0)).head(10, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 1, shut(1.1F).arms(-1.0F, -.9F, 0, -1.06F, .9F, 0).body(BodyPose.torso(41, 0, 0)).head(36, 0), Ease.SMOOTH));
        KNELT = after(new Track(kneels())
                .to(split - 1, kneels().head(10, 0), Ease.SMOOTH)
                .to(split + 2, kneels().arms(-.45F, 0, .7F, -.2F, 0, -.8F).body(BodyPose.torso(-9, -5, 0)).head(-20, 0), Ease.SNAP)
                .to(gather + 5, kneels().arms(-.95F, -.55F, .12F, -.8F, .6F, -.12F).body(BodyPose.torso(17, 0, 0)).head(34, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 12, kneels().arms(-1.15F, -.78F, 0, -1.15F, .78F, 0).body(BodyPose.torso(31, 0, 0)).head(20, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 5, kneels().arms(-1.25F, -.86F, 0, -1.25F, .86F, 0).body(BodyPose.torso(38, 0, 0)).head(8, 0), Ease.SMOOTH)
                .to(EndGeometry.WAVE - 1, kneels().arms(-1.1F, -.9F, 0, -1.1F, .9F, 0).body(BodyPose.torso(45, 0, 0)).head(34, 0), Ease.SMOOTH));
    }

    /** Hanging, his legs drawn up under him, {@code k} of the way. */
    private static Shape shut(float k) { return shape().legs(-.95F * k, .05F, -.62F * k, -.05F).knees(1.25F * k, 1.1F * k); }
    /** All of it going out of him: the head back, the arms gone wide, the legs left behind. */
    private static Shape open(float wide) {
        return shape().arms(-.25F, 0, 1.72F * wide, -.18F, 0, -1.78F * wide).legs(.4F, .2F, .55F, -.22F).knees(.45F, .8F).body(BodyPose.torso(-30 * wide, 0, 0)).head(-42 * wide, 0);
    }
    /** On his feet and not sure of them: one foot {@code ahead} of the other, down {@code drop}. */
    private static Shape reels(float ahead, float drop) { return shape().legs(-ahead, .1F, ahead * .8F, -.1F).knees(.25F + drop * 3, .2F + drop * 2.2F).drop(drop); }

    /**
     * From {@link EndGeometry#WAVE} on it is the same however he got there. It goes, and he had nothing to do with it: dropped on his feet, he reels, and
     * bends over it; it goes in him again, and his hands come up, and there is light where they should have closed; he puts one to it, and that doesn't help; it
     * takes a leg from under him. Then his face comes up, to Peter, and he has something to say about it. And it has him up off the ground by the
     * chest, open at every wave of it and shut between them, until it all turns round, and he is what it goes into.
     */
    private static Track after(Track track) {
        int wave = EndGeometry.WAVE, panics = EndGeometry.PANICS, haunts = EndGeometry.HAUNTS, rises = GripGeometry.RISE_FROM, in = EndGeometry.IMPLODES;
        track.to(wave + 2, open(1), Ease.SNAP)
                .to(wave + GripGeometry.DROPPED, reels(.45F, .13F).arms(.1F, 0, .9F, -.2F, 0, -.95F).body(BodyPose.torso(26, 0, 4).hips(0, 1)).head(12, 0), Ease.DRIVE)
                .to(wave + 15, reels(-.5F, .03F).arms(-.5F, 0, .85F, .25F, 0, -.7F).body(BodyPose.torso(-11, 16, 6).hips(-1, -1.4)).head(-10, 0), Ease.SMOOTH)
                .to(wave + 25, reels(.42F, .05F).arms(-.2F, 0, .4F, -.6F, 0, -.6F).body(BodyPose.torso(19, -13, -5).hips(1, 1)).head(12, 0), Ease.SMOOTH)
                .to(EndGeometry.SPLITS[2] - 2, reels(.3F, .07F).arms(-.42F, .1F, .2F, -.5F, -.05F, -.24F).body(BodyPose.torso(30, -4, 0)).head(16, 0), Ease.SMOOTH)
                // Again, in his side.
                .to(EndGeometry.SPLITS[2] + 2, reels(.24F, .02F).arms(-.2F, 0, .7F, -.75F, .75F, -.05F).body(BodyPose.torso(-7, -14, 8).hips(1, -1)).head(-16, 0), Ease.SNAP)
                // His hands.
                .to(panics + 11, reels(.2F, .02F).arms(-1.28F, -.22F, .1F, -1.2F, .22F, -.1F).body(BodyPose.torso(11, 0, 0)).head(27, 0), Ease.SMOOTH)
                .to(panics + 23, reels(.2F, .02F).arms(-1.34F, -.3F, .06F, -1.14F, .16F, -.12F).body(BodyPose.torso(14, 4, 0)).head(31, 0), Ease.SMOOTH)
                // One of them flat to it, as if that would do; and away again, and there it still is.
                .to(panics + 31, reels(.18F, .03F).arms(-.98F, -.95F, 0, -1.0F, .2F, -.14F).body(BodyPose.torso(18, 6, 0)).head(38, 0), Ease.SMOOTH)
                .to(EndGeometry.SPLITS[3] - 1, reels(.18F, .04F).arms(-1.12F, -.72F, 0, -.9F, .3F, -.16F).body(BodyPose.torso(20, 4, 0)).head(34, 0), Ease.SMOOTH)
                .to(EndGeometry.SPLITS[3] + 3, reels(.75F, .2F).arms(-.35F, -.1F, .75F, -1.0F, .74F, 0).body(BodyPose.torso(39, 9, 4).hips(0, 1.4)).head(10, 0), Ease.SNAP)
                .to(EndGeometry.SPLITS[3] + 18, reels(.6F, .15F).arms(-.45F, -.05F, .25F, -.95F, .74F, 0).body(BodyPose.torso(35, 6, 2)).head(20, 0), Ease.SMOOTH)
                // His face comes up before the rest of him does.
                .to(haunts - 8, reels(.5F, .1F).arms(-.4F, -.05F, .25F, -.8F, .7F, 0).body(BodyPose.torso(28, 2, 0)).head(-20, 0), Ease.SMOOTH)
                .to(haunts + 9, reels(.28F, .02F).arms(-.05F, 0, .3F, -.25F, .3F, -.24F).body(BodyPose.torso(6, 0, 0)).head(-6, 0), Ease.SMOOTH)
                .to(haunts + 24, reels(.24F, .01F).arms(.02F, 0, .42F, 0, 0, -.42F).body(BodyPose.torso(-3, 4, 0)).head(-2, 0), Ease.SMOOTH)
                // "I will ALWAYS haunt all of you": a claw out at all of them.
                .to(haunts + 33, reels(.42F, .04F).arms(-1.42F, -.12F, .06F, .18F, 0, -.5F).body(BodyPose.torso(13, -18, 0).hips(0, 1.6)).head(-10, 0), Ease.DRIVE)
                .to(rises - 1, reels(.42F, .04F).arms(-1.34F, .28F, .1F, .14F, 0, -.46F).body(BodyPose.torso(12, -8, 0).hips(0, 1.4)).head(-8, 0), Ease.SMOOTH)
                // It has him up by the chest, and everything else hangs off that.
                .to(rises + 7, shape().arms(.42F, 0, .34F, .4F, 0, -.42F).legs(.3F, .07F, .42F, -.06F).knees(.35F, .6F).body(BodyPose.torso(-17, -4, 0)).head(-26, 0), Ease.SMOOTH);
        for (int i = 1; i < EndGeometry.WAVES.length; i++) {
            int w = EndGeometry.WAVES[i];
            track.to(w - 2, shut(.7F + .15F * i).arms(-1.0F, -.7F, .1F, -1.08F, .72F, -.1F).body(BodyPose.torso(20 + 6 * i, 0, 0)).head(18, 0), Ease.SMOOTH)
                    .to(w + 2, open(.8F + .1F * i), Ease.SNAP)
                    .to(w + 9, open(.66F + .08F * i), Ease.SMOOTH);
        }
        return track.to(in, open(1.05F), Ease.SMOOTH)
                // And in: all of him, round a thing in the middle of him the size of nothing.
                .to(in + 7, shape().arms(-1.1F, -.6F, .3F, -1.15F, .6F, -.3F).legs(-1.1F, .06F, -1.0F, -.06F).knees(1.5F, 1.4F).body(BodyPose.torso(44, 0, 0)).head(40, 0), Ease.DRIVE)
                .to(EndGeometry.HOLE_OPEN, shape().arms(-1.7F, -1.0F, 0, -1.75F, 1.0F, 0).legs(-2.1F, .04F, -2.0F, -.04F).knees(2.5F, 2.4F).body(BodyPose.torso(88, 24, 0)).head(60, 0), Ease.DRIVE);
    }

    /**
     * His whole body, or null while it is one of the renderer's own poses: {@code c} on the cut's own clock, {@code a} on the
     * victory's, {@code u} into what they say to him, his face lifted to them {@code lift} of the way; {@code p} into the parting (0 or less before it, or with none).
     */
    public static float[] frame(Cast cast, float c, float a, float u, float lift, float p) {
        boolean hung = cast.peter(), parted = p > 0;
        if (a >= EndGeometry.SWALLOWED || a < 0 && (parted ? !hung && c >= LastCutGeometry.KNELT : !hung || c < LastCutGeometry.CRACK)) return null;
        Shape s = new Shape();
        boolean floored = a < 0 && c < LastCutGeometry.CRACK;
        float[] f = a >= 0 ? (hung ? HUNG : KNELT).at(a) : floored ? PARTED.at(p) : (!hung ? FLOORED : parted ? UP_AGAIN : CATCH).at(c - LastCutGeometry.CRACK);
        System.arraycopy(f, 0, s.v, 0, SIZE);
        if (a >= 0) after(s, a, hung); else if (floored) laughs(s, p); else if (hung) caught(s, c, u, lift, GripGeometry.wrung(cast, u)); else torn(s, c);
        return s.v;
    }

    /** On the ground: every breath an effort; and then he laughs, all of him jerking with it. */
    private static void laughs(Shape s, float p) {
        float has = PartingGeometry.laughs(p), down = Beats.between(p, PartingGeometry.FALLEN, PartingGeometry.FALLEN + 8), out = Math.max(0, wave(p - PartingGeometry.LAUGHS, PartingGeometry.HA, 1));
        s.add(BODY, deg(wave(p, 23, 2.6) * down * (1 - has))).add(HEAD, deg(wave(p + 4, 23, 1.8) * down * (1 - has))).add(RIGHT_ARM, wave(p, 3.4F, .02) * down);
        s.add(BODY, deg(7 * has * out)).add(HEAD, deg(-6 * has * out + wave(p, 31, 4) * has)).add(HEAD + 1, deg(wave(p, 37, 9) * has)).add(BODY + 2, deg(wave(p, 29, 3) * has))
                .add(RIGHT_ARM + 2, .1F * has * out).add(LEFT_ARM + 2, -.1F * has * out).add(DROP, .012F * has * out);
    }

    /** The light tearing at him, with nobody to stop it. */
    private static void torn(Shape s, float c) {
        float shake = .06F * (1 - Beats.between(c, LastCutGeometry.CRACKED - 4, LastCutGeometry.KNELT));
        s.add(RIGHT_ARM, wave(c, 2.3F, shake)).add(LEFT_ARM, -wave(c + 1, 2.6F, shake)).add(HEAD, wave(c, 1.9F, shake)).add(BODY + 1, wave(c, 2.1F, shake * .7));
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
        int wave = EndGeometry.WAVE, rises = GripGeometry.RISE_FROM;
        if (hung) dangle(s, a, 1 - Beats.between(a, GripGeometry.GATHER, GripGeometry.GATHER + 10));
        // He can't get his breath; and up there he has none to get.
        float breathes = (hung ? Beats.between(a, wave + 10, wave + 20) : 1) * (1 - Beats.between(a, rises, rises + 6)), quick = Beats.between(a, wave + 20, wave + 36) * (1 - Beats.between(a, EndGeometry.HAUNTS - 6, EndGeometry.HAUNTS + 6));
        s.add(BODY, deg((wave(a, 34, 1.6) * (1 - quick) + wave(a, 13, 2.8) * quick) * breathes)).add(HEAD, deg((wave(a, 34, -1) * (1 - quick) - wave(a, 13, 1.8) * quick) * breathes));
        // Shut, he shakes, and harder; and whenever it goes in him, or out of him, it is all through him.
        float hard = a < wave ? Beats.between(a, GripGeometry.GATHER + 4, wave) : .16F + .3F * Beats.between(a, rises, EndGeometry.IMPLODES);
        for (int at : EndGeometry.SPLITS) if (a >= at) hard = Math.max(hard, 1.25F * (1 - Beats.between(a, at + 2, at + 13)));
        s.add(RIGHT_ARM, wave(a, 1.9F, .07 * hard)).add(LEFT_ARM, -wave(a + 1, 2.2F, .07 * hard)).add(HEAD, wave(a, 1.7F, .05 * hard)).add(BODY + 1, wave(a, 2.1F, .035 * hard));
        // His hands, before his face, are what shakes the worst.
        float hands = Beats.between(a, EndGeometry.PANICS + 6, EndGeometry.PANICS + 12) * (1 - Beats.between(a, EndGeometry.SPLITS[3], EndGeometry.SPLITS[3] + 3));
        s.add(RIGHT_ARM, wave(a, 2.3F, .05 * hands)).add(LEFT_ARM, wave(a + .7F, 2.1F, .05 * hands)).add(HEAD + 1, deg(wave(a, 19, 7) * hands));
        // In the air by the chest: the rest of him swings under it.
        dangle(s, a, 1.6F * Beats.between(a, rises + 2, rises + 12) * (1 - Beats.between(a, EndGeometry.IMPLODES, EndGeometry.IMPLODES + 5)));
    }
}
