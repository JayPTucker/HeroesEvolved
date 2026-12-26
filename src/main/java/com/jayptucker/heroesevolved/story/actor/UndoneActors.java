package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Scene;
import com.jayptucker.heroesevolved.endgame.UndoneMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Shape;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Track;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;
import static com.jayptucker.heroesevolved.story.actor.ActorMotion.*;

/**
 * Sylar, Peter and Claire in the ending that is undone (docs/the-living-seal.md), on the actors' frames and
 * {@link UndoneGeometry}'s beats. Him: beaten down behind his own arms until there is nothing left to do but throw all of it off;
 * winded, and then so angry he can't stand up straight; and then he looks at his hands and knows what he is going to do. The
 * two of them: fighting him with whatever they have, hung in the air with everyone else, thrown, back on their feet, burnt.
 *
 * <p>Read by {@code SylarRenderer} and {@code StoryActorRenderer} off the film's clock ({@code client/hole/UndoneFilm}). All of
 * it is worked out from that clock and nothing else, so that it runs backwards.</p>
 */
public final class UndoneActors {
    private UndoneActors() {}

    private static Shape shape() { return new Shape(); }

    // ------------------------------------------------------------------ him

    /** Both forearms up between them and his face, going backwards under it. */
    private static Shape covers() {
        return shape().arms(-1.78F, -.72F, .08F, -1.62F, .7F, -.08F).legs(-.42F, .1F, .44F, -.1F).knees(.3F, .28F)
                .body(BodyPose.torso(13, 6, 0).hips(0, -1)).head(16, 0).drop(.045F);
    }
    /** They are getting up again: his arms come away from his sides, and he lets them. */
    private static Shape waits() {
        return shape().arms(-.35F, -.15F, .5F, -.3F, .15F, -.55F).legs(-.04F, .08F, .16F, -.12F).knees(0, .18F)
                .body(BodyPose.torso(-6, 6, -2)).head(8, 0);
    }
    /** All of them on the ends of his arms. */
    private static Shape lifts() {
        return shape().arms(-2.28F, .1F, .62F, -2.2F, -.1F, -.7F).legs(-.24F, .16F, .3F, -.16F).knees(.1F, .16F)
                .body(BodyPose.torso(-13, 0, 0)).head(-13, 0);
    }
    /** The shout: everything clenched, leaning at them. */
    private static Shape shouts() {
        return shape().arms(-.42F, -.1F, .62F, -.36F, .1F, -.66F).legs(-.4F, .14F, .4F, -.14F).knees(.26F, .12F)
                .body(BodyPose.torso(20, 0, 0).hips(0, 1.4)).head(-14, 0).drop(.04F);
    }

    private static final Track FIRST = new Track(covers())
            .to(24, covers().body(BodyPose.torso(17, -8, 3).hips(0, -1.4)).drop(.06F), Ease.SMOOTH)
            // The guard coming apart, a knee going.
            .to(44, shape().arms(-1.35F, -.5F, .2F, -1.0F, .55F, -.3F).legs(-.75F, .1F, .5F, -.1F).knees(.75F, .55F)
                    .body(BodyPose.torso(30, 12, -5).hips(0, -1.6)).head(22, 0).drop(.11F), Ease.SMOOTH)
            .to(GRAB - 5, shape().arms(-.85F, -.35F, .22F, -.7F, .4F, -.25F).legs(-.95F, .1F, .5F, -.1F).knees(1.0F, .8F)
                    .body(BodyPose.torso(46, 0, 0).hips(0, -1)).head(30, 0).drop(.16F), Ease.SMOOTH)
            // Enough.
            .to(GRAB, shape().arms(-1.42F, .25F, 1.02F, -1.42F, -.25F, -1.02F).legs(-.36F, .2F, .36F, -.2F).knees(.2F, .2F)
                    .body(BodyPose.torso(-22, 0, 0).hips(0, 2)).head(-24, 0).drop(.03F), Ease.SNAP)
            .to(HOIST + 1, shape().arms(-1.3F, .25F, 1.06F, -1.3F, -.25F, -1.06F).legs(-.36F, .2F, .36F, -.2F).knees(.24F, .24F)
                    .body(BodyPose.torso(-14, 0, 0).hips(0, 1)).head(-12, 0).drop(.035F), Ease.SMOOTH)
            .to(HELD, lifts(), Ease.SMOOTH)
            .to(ANEW, lifts(), Ease.SMOOTH)
            // Drawn in on itself; and out.
            .to(THROW - 3, shape().arms(-1.5F, -.5F, .12F, -1.5F, .5F, -.12F).legs(-.4F, .16F, .42F, -.16F).knees(.5F, .4F)
                    .body(BodyPose.torso(28, 0, 0).hips(0, -1.6)).head(8, 0).drop(.08F), Ease.DRIVE)
            .to(THROW + 2, shape().arms(-1.12F, .3F, 1.38F, -1.12F, -.3F, -1.38F).legs(-.5F, .22F, .46F, -.22F).knees(.3F, .16F)
                    .body(BodyPose.torso(-17, 0, 0).hips(0, 2.6)).head(-20, 0).drop(.05F), Ease.SNAP)
            .to(THROW + 16, shape().arms(-.62F, .1F, .95F, -.6F, -.1F, -.95F).legs(-.36F, .18F, .36F, -.18F).knees(.24F, .2F)
                    .body(BodyPose.torso(6, 0, 0)).head(4, 0).drop(.035F), Ease.SMOOTH)
            // It took nearly all he had: hands on his thighs, his whole back going with it.
            .to(THROW + 42, shape().arms(-.5F, .1F, .1F, -.5F, -.1F, -.1F).legs(-.4F, .14F, .36F, -.14F).knees(.4F, .34F)
                    .body(BodyPose.torso(44, 5, 0).hips(0, -2)).head(12, 0).drop(.07F), Ease.SMOOTH)
            .to(SHOUT - 14, shape().arms(-.42F, .1F, .14F, -.42F, -.1F, -.14F).legs(-.38F, .14F, .36F, -.14F).knees(.36F, .3F)
                    .body(BodyPose.torso(36, -4, 0).hips(0, -1.6)).head(-16, 0).drop(.06F), Ease.SMOOTH)
            .to(SHOUT - 3, shape().arms(.35F, 0, .5F, .35F, 0, -.5F).legs(-.3F, .14F, .3F, -.14F).knees(.2F, .16F)
                    .body(BodyPose.torso(-10, 0, 0).hips(0, -1)).head(-8, 0).drop(.025F), Ease.SMOOTH)
            .to(SHOUT + 2, shouts(), Ease.SNAP)
            .to(GLOW - 6, shouts().body(BodyPose.torso(14, 0, 0).hips(0, 1)).head(-10, 0), Ease.SMOOTH)
            // His hands, before him. That is how it began for that one too.
            .to(GLOW + 9, shape().arms(-1.12F, -.3F, .1F, -1.05F, .34F, -.12F).legs(-.22F, .12F, .24F, -.12F).knees(.14F, .12F)
                    .body(BodyPose.torso(12, 0, 0)).head(26, 0).drop(.015F), Ease.SMOOTH)
            .to(WAVE - 8, shape().arms(-1.2F, -.2F, .22F, -1.14F, .22F, -.24F).legs(-.22F, .12F, .24F, -.12F).knees(.14F, .12F)
                    .body(BodyPose.torso(8, 0, 0)).head(18, 0).drop(.015F), Ease.SMOOTH)
            .to(WAVE + 2, shape().arms(-.62F, 0, 1.0F, -.62F, 0, -1.0F).legs(-.26F, .2F, .28F, -.2F).knees(.16F, .14F)
                    .body(BodyPose.torso(-13, 0, 0).hips(0, 1)).head(-22, 0).drop(.02F), Ease.SNAP)
            .to(WAVE + 3 * EVERY, shape().arms(-.7F, 0, 1.22F, -.7F, 0, -1.22F).legs(-.24F, .22F, .26F, -.22F).knees(.16F, .14F)
                    .body(BodyPose.torso(-19, 0, 0).hips(0, 1.4)).head(-34, 0).drop(.02F), Ease.SMOOTH)
            .to(BLAST - 9, shape().arms(-.8F, 0, 1.3F, -.8F, 0, -1.3F).legs(-.24F, .22F, .26F, -.22F).knees(.18F, .16F)
                    .body(BodyPose.torso(-24, 0, 0).hips(0, 1.6)).head(-42, 0).drop(.02F), Ease.SMOOTH)
            // All of it in to him first.
            .to(BLAST - 1, shape().arms(-1.05F, -.85F, .06F, -.95F, .9F, -.06F).legs(-.7F, .12F, .4F, -.12F).knees(.8F, .6F)
                    .body(BodyPose.torso(42, 0, 0)).head(30, 0).drop(.13F), Ease.DRIVE)
            .to(BLAST + 4, shape().arms(-1.3F, 0, 1.45F, -1.3F, 0, -1.45F).legs(-.2F, .26F, .2F, -.26F)
                    .body(BodyPose.torso(-28, 0, 0).hips(0, 2)).head(-46, 0), Ease.SNAP);

    /** The second time, from {@link UndoneGeometry#RETURN} until the last cut's thrust. */
    private static final Track AGAIN = new Track(lifts())
            .to(STABS - RETURN - 1, lifts(), Ease.SMOOTH)
            // Through him from behind: the chest goes with it, and everything else is left.
            .to(STABS - RETURN + 2, shape().arms(-1.2F, .35F, 1.0F, -.95F, -.3F, -1.18F).legs(.1F, .14F, .3F, -.12F).knees(.4F, .5F)
                    .body(BodyPose.torso(-30, 5, -3).hips(0, 3)).head(-44, 0).drop(.04F), Ease.SNAP)
            .to(STABS - RETURN + 9, shape().arms(-.7F, .1F, .75F, -.55F, -.1F, -.8F).legs(-.2F, .13F, .3F, -.12F).knees(.35F, .4F)
                    .body(BodyPose.torso(-14, 3, -2).hips(0, 1.6)).head(-18, 0).drop(.045F), Ease.SMOOTH)
            // He looks down at what is standing out of him.
            .to(STABS - RETURN + 20, shape().arms(-.98F, -.42F, .16F, -.85F, .5F, -.14F).legs(-.24F, .12F, .3F, -.12F).knees(.32F, .36F)
                    .body(BodyPose.torso(6, 0, 0)).head(34, 0).drop(.045F), Ease.SMOOTH)
            .to(CALLS - RETURN - 1, shape().arms(-1.0F, -.44F, .14F, -.88F, .5F, -.14F).legs(-.24F, .12F, .3F, -.12F).knees(.34F, .38F)
                    .body(BodyPose.torso(8, 0, 0)).head(30, 0).drop(.05F), Ease.SMOOTH)
            // That voice, at his ear.
            .to(CALLS - RETURN + 7, shape().arms(-.95F, -.36F, .2F, -.8F, .44F, -.2F).legs(-.24F, .12F, .3F, -.12F).knees(.34F, .38F)
                    .body(BodyPose.torso(4, 12, 0)).head(4, 44), Ease.SMOOTH)
            .to(PULLS - RETURN, shape().arms(-.95F, -.4F, .18F, -.82F, .46F, -.18F).legs(-.24F, .12F, .3F, -.12F).knees(.36F, .4F)
                    .body(BodyPose.torso(8, 10, 0)).head(8, 36).drop(.05F), Ease.SMOOTH)
            // It goes out of him, and there is nothing holding him up.
            .to(PULLS - RETURN + 12, shape().arms(-1.0F, -.66F, .06F, -.2F, .1F, -.4F).legs(-.55F, .1F, .46F, -.1F).knees(.6F, .5F)
                    .body(BodyPose.torso(32, -7, 3).hips(0, -1.6)).head(18, 0).drop(.09F), Ease.SMOOTH)
            .to(CLEAR - RETURN + 17, shape().arms(-1.05F, -.72F, .04F, -.1F, .1F, -.32F).legs(-.42F, .1F, .4F, -.1F).knees(.42F, .36F)
                    .body(BodyPose.torso(20, -8, 2).hips(0, -1)).head(-6, 0).drop(.06F), Ease.SMOOTH)
            .to(LEAD - RETURN + LastCutGeometry.BLINK_IN - 2, shape().arms(-1.0F, -.66F, .06F, -.12F, .1F, -.34F).legs(-.36F, .1F, .36F, -.1F).knees(.34F, .3F)
                    .body(BodyPose.torso(15, -6, 2).hips(0, -.6)).head(-4, 0).drop(.05F), Ease.SMOOTH)
            .to(LEAD - RETURN + LastCutGeometry.THRUST, shape().arms(-.9F, -.35F, .2F, -.7F, .3F, -.3F).legs(-.3F, .08F, .3F, -.08F).knees(.24F, .22F)
                    .body(BodyPose.torso(-8, 0, 0).hips(0, -1)).head(6, 0).drop(.03F), Ease.SNAP);

    /** His whole body {@code u} ticks after he brought them there, standing at {@code him} and turned {@code yaw}. */
    public static float[] sylar(Scene scene, Vec3 him, float yaw, float u) {
        boolean again = again(u);
        float s = scene(u);
        Shape out = shape();
        // (However long they take to get to him, he is beaten by the same moment.)
        float upon = scene.upon(), beaten = s >= GRAB ? s : Math.max(0, s - upon) * GRAB / (GRAB - upon);
        float[] first = again ? AGAIN.at(u - RETURN) : FIRST.at(beaten);
        if (scene.down() && s < upon) first = lerp(waits().v, first, Beats.move(s, upon - 9, upon - 1, Ease.DRIVE));
        System.arraycopy(first, 0, out.v, 0, SIZE);
        if (again) {
            out.add(HEAD, (float) Beats.wave(u, 4.3F, .02)).add(BODY, rad(Beats.wave(u, 26, 1.8)));
            // Every breath catches on it.
            float has = Beats.between(u, STABS + 4, STABS + 10) * (1 - Beats.between(u, PULLS, PULLS + 8));
            return out.add(BODY, rad(Beats.wave(u, 3.1F, 1.2 * has))).v;
        }
        if (s < GRAB) {
            // Each of them, from their own side: it goes through him and he comes back up into the next.
            double front = 0, side = 0;
            for (Part p : scene.parts()) {
                if (s < scene.upon()) break;
                float x = Mth.positiveModulo(s - lag(p) - LANDS, BLOW);
                if (s - x < scene.upon()) continue;
                double hard = Math.exp(-x / 2.6) * (1 - Beats.between(s, GRAB - 6, GRAB - 2));
                Vec3 at = LastCutGeometry.facing(him, p.spot(), new Vec3(0, 0, 1));
                double angle = Math.toRadians(Mth.wrapDegrees(LastCutGeometry.yaw(at) - yaw));
                front += hard * Math.cos(angle);
                side += hard * Math.sin(angle);
            }
            out.add(BODY, rad(-13 * front)).add(BODY + 2, rad(11 * side)).add(BODY + 1, rad(8 * side)).add(HEAD, rad(-9 * front)).add(HEAD + 1, rad(7 * side));
            return out.v;
        }
        float holds = Beats.between(s, HOIST, HOIST + 4) * (1 - Beats.between(s, THROW - 4, THROW));
        if (holds > 0) out.add(RIGHT_ARM, (float) (Beats.wave(s, 2.3F, .022) + Beats.wave(s, 31, .05)) * holds).add(LEFT_ARM, (float) (Beats.wave(s, 2.7F, .022) + Beats.wave(s, 37, .05)) * holds).add(BODY, rad(Beats.wave(s, 3.1F, .8) * holds));
        float winded = Beats.between(s, THROW + 24, THROW + 40) * (1 - Beats.between(s, SHOUT - 12, SHOUT - 4));
        out.add(BODY, rad(Beats.wave(s, 17, 6 * winded))).add(DROP, (float) Beats.wave(s, 17, .02 * winded));
        // He shouts it with all of him: "NO!", and then every word he leans on.
        for (int i = 0; i < STRESS.length; i++) {
            float jolt = Beats.jolt(s, SHOUT + STRESS[i], 9) * (i == 0 ? 1.5F : 1);
            out.add(BODY, rad(7 * jolt)).add(HEAD, rad(-6 * jolt)).add(RIGHT_ARM + 2, .16F * jolt).add(LEFT_ARM + 2, -.16F * jolt).add(HEAD + 1, rad((i % 2 == 0 ? 5 : -5) * jolt));
        }
        // It shakes him, more and more; and each wave throws him open.
        float shakes = Beats.between(s, GLOW, BLAST);
        out.add(BODY, rad(Beats.wave(s, 2.1F, 2.2 * shakes))).add(RIGHT_ARM, (float) Beats.wave(s, 1.7F, .06 * shakes)).add(LEFT_ARM, (float) Beats.wave(s, 1.9F, .06 * shakes)).add(HEAD + 1, rad(Beats.wave(s, 2.7F, 2.6 * shakes)));
        for (int i = 0; i < WAVES; i++) {
            float jolt = Beats.jolt(s, WAVE + i * EVERY, 9);
            out.add(BODY, rad(-10 * jolt)).add(HEAD, rad(-8 * jolt)).add(RIGHT_ARM + 2, .2F * jolt).add(LEFT_ARM + 2, -.2F * jolt);
        }
        return out.v;
    }
    /** Where in his shout he throws himself into a word. */
    private static final float[] STRESS = {0, 11, 20, 29};

    // ------------------------------------------------------------------ the two of them

    private static Shape strikes(float rx, float ry, float rz, float lx, float ly, float lz) {
        return shape().arms(rx, ry, rz, lx, ly, lz).legs(-.5F, .08F, .5F, -.08F).knees(.35F, .2F).drop(.05F);
    }
    private static final Track ONSET = new Track(strikes(-1.1F, -.3F, .1F, -.95F, .35F, -.1F).body(BodyPose.torso(8, 0, 0)))
            .to(LANDS - 3, strikes(.3F, 0, .45F, -1.15F, .3F, -.1F).body(BodyPose.torso(4, 34, 0).hips(0, -1)), Ease.SMOOTH)
            .to(LANDS, strikes(-1.6F, -.12F, .02F, .3F, 0, -.35F).body(BodyPose.torso(16, -30, 0).hips(0, 2.4)).head(-6, 0), Ease.SNAP)
            .to(BLOW + LANDS - 3, strikes(-1.05F, -.3F, .1F, .35F, 0, -.45F).body(BodyPose.torso(6, -36, 0).hips(0, -.6)), Ease.SMOOTH)
            .to(BLOW + LANDS, strikes(.3F, 0, .35F, -1.62F, .14F, -.02F).body(BodyPose.torso(16, 30, 0).hips(0, 2.4)).head(-6, 0), Ease.SNAP)
            .to(2 * BLOW + LANDS - 3, strikes(-2.7F, .1F, .1F, -2.6F, -.1F, -.1F).body(BodyPose.torso(-18, 0, 0).hips(0, -1)), Ease.SMOOTH)
            .to(2 * BLOW + LANDS, strikes(-.8F, -.35F, 0, -.8F, .35F, 0).body(BodyPose.torso(34, 0, 0).hips(0, 2.4)).head(-10, 0), Ease.SNAP)
            .to(3 * BLOW, strikes(-1.1F, -.3F, .1F, -.95F, .35F, -.1F).body(BodyPose.torso(8, 0, 0)), Ease.SMOOTH);

    /** Hung by the ribs, both hands dragging at what has them. */
    private static Shape hung() {
        return shape().arms(-.82F, -.62F, 0, -.9F, .62F, 0).legs(-.12F, .07F, .16F, -.09F).knees(.35F, .55F).body(BodyPose.torso(-8, 0, 0)).head(-12, 0);
    }
    private static Shape kneels() {
        return shape().arms(-.6F, 0, .3F, -.6F, 0, -.3F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F).knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(20, 0, 0)).head(4, 0).drop(KNEE_DROP);
    }
    private static final Track SEIZED = new Track(shape().arms(-1.5F, 0, .7F, -1.3F, 0, -.8F).legs(-.5F, .1F, .2F, -.1F).knees(.8F, .7F).body(BodyPose.torso(-22, 0, 0)).head(-30, 0))
            .to(9, hung(), Ease.SMOOTH);
    /** Thrown: ages as {@code endgame/UndoneMotion}'s, {@code AIR} to the ground and {@code LIES} to a stop. */
    private static final Track HURLED = new Track(shape().arms(-1.75F, 0, .1F, -1.75F, 0, -.1F).legs(-1.1F, .06F, -1.0F, -.06F).knees(.2F, .3F).body(BodyPose.torso(40, 0, 0)).head(18, 0))
            .to(6, shape().arms(-2.5F, 0, .8F, -2.3F, 0, -.95F).legs(-.35F, .16F, .1F, -.2F).knees(.3F, .7F).body(BodyPose.torso(-20, 6, -4)).head(-28, 0).laid(.5F), Ease.SNAP)
            .to(20, shape().arms(-1.7F, 0, 1.0F, -1.6F, 0, -1.1F).legs(-.5F, .14F, -.3F, -.16F).knees(.5F, .6F).body(BodyPose.torso(12, 0, 5)).head(24, 0).laid(1), Ease.SMOOTH)
            .to(25, shape().arms(-.4F, 0, 1.35F, -.5F, 0, -1.3F).legs(-.1F, .12F, -.35F, -.14F).knees(.2F, .6F).body(BodyPose.torso(-4, 8, -6)).head(-10, 0).laid(1), Ease.SNAP)
            .to(50, shape().arms(-.2F, 0, 1.0F, -.3F, 0, -.9F).legs(0, .1F, -.2F, -.12F).knees(.05F, .4F).body(BodyPose.torso(0, 0, 0)).head(8, 0).laid(1), Ease.SMOOTH);
    /** Up off their backs; an arm up against it; and burnt. Ages as {@code endgame/UndoneMotion}'s END_BRACED. */
    private static final Track BRACED = new Track(shape().arms(-.2F, 0, 1.0F, -.3F, 0, -.9F).legs(0, .1F, -.2F, -.12F).knees(.05F, .4F).body(BodyPose.torso(0, 0, 0)).head(8, 0).laid(1))
            .to(12, shape().arms(.5F, 0, .4F, .5F, 0, -.4F).legs(-.7F, .1F, -.9F, -.1F).knees(.8F, 1.1F).body(BodyPose.torso(34, 0, 0)).head(10, 0).laid(.72F), Ease.SMOOTH)
            .to(27, kneels(), Ease.SMOOTH)
            .to(38, kneels().head(-6, 0), Ease.SMOOTH)
            .to(56, shape().arms(-.3F, 0, .2F, -.4F, 0, -.3F).legs(-.25F, .08F, .25F, -.08F).knees(.16F, .12F).body(BodyPose.torso(14, 0, 0)).head(-4, 0).drop(.02F), Ease.SMOOTH)
            .to(98, shape().arms(-.2F, 0, .2F, -.3F, 0, -.3F).legs(-.22F, .08F, .22F, -.08F).knees(.12F, .1F).body(BodyPose.torso(8, 0, 0)).head(-2, 0).drop(.015F), Ease.SMOOTH)
            .to(108, shape().arms(-1.86F, -.7F, .1F, .35F, 0, -.5F).legs(-.55F, .1F, .6F, -.1F).knees(.45F, .12F).body(BodyPose.torso(24, 12, 0).hips(0, -1)).head(14, 0).drop(.07F), Ease.DRIVE)
            .to(200, shape().arms(-1.86F, -.7F, .1F, .35F, 0, -.5F).legs(-.55F, .1F, .6F, -.1F).knees(.45F, .12F).body(BodyPose.torso(26, 12, 0).hips(0, -1)).head(14, 0).drop(.07F), Ease.SMOOTH)
            .to(208, shape().arms(-1.3F, -.1F, .5F, -.35F, 0, -.7F).legs(-.4F, .1F, .45F, -.1F).knees(.35F, .1F).body(BodyPose.torso(-6, 4, 0)).head(-12, 0).drop(.045F), Ease.SMOOTH)
            .to(220, shape().arms(-.9F, .1F, 1.05F, -.8F, -.1F, -1.1F).legs(-.3F, .12F, .35F, -.12F).knees(.25F, .1F).body(BodyPose.torso(-24, 0, 0)).head(-34, 0).drop(.03F), Ease.SMOOTH);
    /** Let go of: down on a knee, and up off it when the rest of them are. */
    private static final Track DROPPED = new Track(hung())
            .to(FALLS, shape().arms(-1.2F, 0, .7F, -1.1F, 0, -.8F).legs(-.3F, .1F, .1F, -.1F).knees(.4F, .5F).body(BodyPose.torso(-4, 0, 0)).head(6, 0), Ease.SMOOTH)
            .to(FALLS + 4, kneels().body(BodyPose.torso(42, 0, 0)).head(26, 0).drop(KNEE_DROP + .03F), Ease.DRIVE)
            .to(FALLS + 13, kneels().body(BodyPose.torso(26, 0, 0)).head(-8, 0), Ease.SMOOTH)
            .to(OTHERS - DROPS, kneels().body(BodyPose.torso(20, 0, 0)).head(-12, 0), Ease.SMOOTH)
            .to(OTHERS - DROPS + 18, shape(), Ease.SMOOTH);

    /**
     * Peter's or Claire's body, {@code u} ticks in ({@code p} is them); null for the pose the server has them in. Worked out
     * from where in it they are and nothing drawn before, the few ticks from each thing they do to the next included.
     */
    public static float[] company(Scene scene, Part p, Vec3 him, float u) {
        float s = scene(u);
        if (again(u)) return u < DROPS + FALLS - 3 ? doing(Doing.HUNG, s - GRAB) : u > OTHERS + 26 ? null : into(Doing.HUNG, DROPS + FALLS - 3 - RETURN + ANEW - GRAB, Doing.DROPPED, u - DROPS, u - (DROPS + FALLS - 3));
        int upon = scene.upon();
        float lies = lies(p), air = air(p), x = s - THROW;
        if (s < upon - 12) return null;
        if (s < upon + 4) {
            // Running in on their own legs, and their hands up by the time they are there.
            float[] out = doing(Doing.ONSET, s - lag(p));
            float in = Beats.between(s, upon - 12, upon - 4);
            out[ARMS] *= in;
            out[LEGS] *= Beats.between(s, upon, upon + 4);
            for (int i = BODY; i < SIZE; i++) out[i] *= in;
            out[HEAD] *= in;
            return out;
        }
        if (s < GRAB) return doing(Doing.ONSET, s - lag(p));
        if (s < THROW) return into(Doing.ONSET, GRAB - lag(p), Doing.HUNG, s - GRAB, s - GRAB);
        if (s < lies) return into(Doing.HUNG, THROW - GRAB, Doing.HURLED, x < air ? x / air * UndoneMotion.AIR : UndoneMotion.AIR + (x - air) / roll(p) * (UndoneMotion.LIES - UndoneMotion.AIR), x);
        float burnt = burnt(scene, p, him, s);
        return doing(Doing.BRACED, burnt > 0 ? UndoneMotion.BURNING + (UndoneMotion.BONE - UndoneMotion.BURNING) * Math.min(1, burnt) : Math.min(UndoneMotion.BURNING - 1, moved(s) - lies));
    }

    /** {@code now} at {@code age}, over the first ticks of it ({@code since}) coming out of {@code was} as that ended. */
    private static float[] into(Doing was, float ended, Doing now, float age, float since) {
        float k = Beats.between(since, 0, 3);
        float[] to = doing(now, age);
        return k >= 1 ? to : lerp(doing(was, ended), to, 1 - (1 - k) * (1 - k));
    }

    private static float[] doing(Doing doing, float age) {
        Shape out = shape();
        System.arraycopy(switch (doing) { case ONSET -> ONSET.at(Mth.positiveModulo(age, 3 * BLOW)); case HUNG -> SEIZED.at(age); case HURLED -> HURLED.at(age); case BRACED -> BRACED.at(age); case DROPPED -> DROPPED.at(age); }, 0, out.v, 0, SIZE);
        switch (doing) {
            case HUNG -> {
                float fights = Beats.settled(age, 3) * (1 - .5F * Beats.between(age, 30, 60));
                out.add(RIGHT_LEG, (float) Beats.wave(age, 15, .45) * fights).add(LEFT_LEG, (float) -Beats.wave(age + 2, 15, .45) * fights).add(KNEES, (float) Beats.wave(age + 4, 15, .3) * fights).add(KNEES + 1, (float) -Beats.wave(age + 6, 15, .3) * fights)
                        .add(RIGHT_ARM, (float) Beats.wave(age, 11, .12) * fights).add(LEFT_ARM, (float) -Beats.wave(age, 11, .12) * fights).add(BODY + 1, rad(Beats.wave(age, 13, 9) * fights));
            }
            case BRACED -> {
                float in = Beats.between(age, 104, 110) * (1 - Beats.between(age, 200, 204)), jolt = Beats.jolt(Mth.positiveModulo(age, EVERY), 0, EVERY * .8F);
                out.add(BODY, rad(9 * jolt * in + Beats.wave(age, 27, 2) * Beats.between(age, 27, 56) * (1 - in))).add(RIGHT_ARM, .14F * jolt * in);
                float burns = Beats.between(age, 200, 204);
                out.add(BODY + 1, rad(Beats.wave(age, 2.3F, 1.4 * burns))).add(RIGHT_ARM, (float) Beats.wave(age, 2.1F, .05 * burns)).add(LEFT_ARM, (float) Beats.wave(age, 2.5F, .05 * burns));
            }
            case DROPPED -> out.add(BODY, rad(Beats.wave(age, 24, 2.4 * Beats.between(age, FALLS + 6, FALLS + 13) * (1 - Beats.between(age, OTHERS - DROPS, OTHERS - DROPS + 8)))));
            default -> { }
        }
        return out.v;
    }

    /** What the two of them are at. */
    private enum Doing { ONSET, HUNG, HURLED, BRACED, DROPPED }

    private static float rad(double degrees) { return (float) Math.toRadians(degrees); }
}
