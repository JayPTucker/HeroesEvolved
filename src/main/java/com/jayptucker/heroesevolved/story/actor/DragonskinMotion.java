package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.InheritanceGeometry;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Shape;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Track;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;

import java.util.Map;

import static com.jayptucker.heroesevolved.story.actor.ActorMotion.*;

/**
 * How Sylar's body fights with the Dragon in it (endgame/Inheritance), on {@link SwordMotion}'s clock. A swordsman stands
 * side on behind his blade; this is a man who has never fought with his hands before today and has the biggest animal in the
 * world inside them: low, both claws out in front, wide open when he winds up and all of him behind it when he lands. No
 * two of his wind-ups make the same outline: claws are one arm up behind the head, the thrust is one hand at the hip, the
 * tail is his back to you, the wings are both arms thrown wide, the furrows are both hands in the ground.
 */
final class DragonskinMotion {
    private DragonskinMotion() {}

    private static Shape shape() { return new Shape(); }
    private static float after(float ticks) { return 1 + ticks / 10; }

    /** The same shape made with his other side. */
    private static Shape other(Shape s) {
        Shape m = s.copy();
        for (int i = 0; i < 3; i++) {
            float turn = i == 0 ? 1 : -1;
            m.v[RIGHT_ARM + i] = s.v[LEFT_ARM + i] * turn; m.v[LEFT_ARM + i] = s.v[RIGHT_ARM + i] * turn;
            m.v[RIGHT_LEG + i] = s.v[LEFT_LEG + i] * turn; m.v[LEFT_LEG + i] = s.v[RIGHT_LEG + i] * turn;
        }
        m.v[HEAD + 1] = -s.v[HEAD + 1];
        m.v[AIM_RIGHT] = s.v[AIM_LEFT]; m.v[AIM_LEFT] = s.v[AIM_RIGHT];
        m.v[KNEES] = s.v[KNEES + 1]; m.v[KNEES + 1] = s.v[KNEES];
        float[] body = new float[BodyPose.SIZE];
        System.arraycopy(s.v, BODY, body, 0, body.length);
        return m.body(BodyPose.of(body).mirrored());
    }

    static void into(Map<Swing, Track> tracks) {
        // Between blows: stalking, both claws hanging open in front of his knees. His legs are vanilla's.
        Shape prowl = shape().arms(-.85F, -.15F, .42F, -.6F, .2F, -.5F).body(BodyPose.torso(26, -10, 0).head(-20, 0));
        tracks.put(Swing.PROWL, new Track(prowl));

        // One claw. It goes up behind his head with the elbow out, the other hand reaching for you; the shoulders bring it
        // round and down across him, and it ends by the far knee.
        Shape up = shape().arms(-3.45F, 0, -.62F, -1.25F, .15F, -.1F).body(BodyPose.torso(-8, -48, 12).hips(1.5, -2).stand(3, -4, 2, 4).head(6, .1));
        Shape over = shape().arms(-3.62F, 0, -.7F, -1.05F, .25F, -.1F).body(BodyPose.torso(-12, -56, 15).hips(2, -2.6).stand(3, -4.5, 2, 4).head(8, .1));
        Shape rake = shape().arms(-1.35F, -.35F, -.2F, .55F, 0, -.75F).body(BodyPose.torso(28, 24, -8).hips(-.5, 2.5).stand(2, 4, 3.5, -4).head(-14, 0));
        Shape low = shape().arms(-.62F, -1.0F, .1F, .85F, 0, -.85F).body(BodyPose.torso(38, 46, -14).hips(-1.5, 3).stand(2.5, 5, 4, -5).head(-22, 0));
        tracks.put(Swing.TALON_RIGHT, new Track(prowl).to(.5F, up, Ease.SNAP).to(.8F, over, Ease.SMOOTH).to(1, rake, Ease.DRIVE)
                .to(after(2), low, Ease.SNAP).to(after(9), low.copy().add(BODY, -.12F), Ease.SMOOTH));
        tracks.put(Swing.TALON_LEFT, new Track(low).to(.45F, other(up), Ease.SNAP).to(.78F, other(over), Ease.SMOOTH).to(1, other(rake), Ease.DRIVE)
                .to(after(2), other(low), Ease.SNAP).to(after(9), other(low).add(BODY, -.12F), Ease.SMOOTH));

        // Both together, and he makes you wait: his whole front open, claws hooked over the back of his head, on his toes.
        Shape reared = shape().arms(-3.5F, .1F, -.35F, -3.5F, -.1F, .35F).body(BodyPose.torso(-24, 0, 0).hips(0, -3).stand(2.5, 3, 2.5, -4).head(14, 0));
        tracks.put(Swing.TALON_BOTH, new Track(prowl)
                .to(.34F, reared, Ease.SNAP)
                .to(.86F, shape().arms(-3.72F, .1F, -.4F, -3.72F, -.1F, .4F).body(BodyPose.torso(-31, 0, 0).hips(0, -3.8).stand(2.5, 3, 2.5, -4.5).head(18, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.0F, .1F, -.1F, -1.0F, -.1F, .1F).body(BodyPose.torso(44, 0, 0).hips(0, 3).stand(4, 6, 4, -5).head(-22, 0)), Ease.DRIVE)
                .to(after(2), shape().arms(-.72F, .1F, .15F, -.72F, -.1F, -.15F).body(BodyPose.torso(60, 0, 0).hips(0, 3.5).stand(5, 6.5, 5, -5.5).head(-34, 0)), Ease.SNAP)
                .to(after(14), shape().arms(-.75F, .1F, .15F, -.75F, -.1F, -.15F).body(BodyPose.torso(52, 0, 0).hips(0, 3).stand(4.5, 6, 4.5, -5).head(-26, 0)), Ease.SMOOTH));

        // Straight through you: the claw closed to a point at his hip, the other hand measuring you; then he is all one line.
        tracks.put(Swing.IMPALE, new Track(prowl)
                .to(.4F, shape().arms(.95F, .1F, .3F, -1.5F, -.1F, 0).body(BodyPose.torso(16, -62, 6).hips(1, -2).stand(4, -6, 3, 5).head(-10, 0)), Ease.SNAP)
                .to(.82F, shape().arms(1.2F, .1F, .35F, -1.55F, -.1F, 0).body(BodyPose.torso(20, -72, 8).hips(1.5, -3).stand(4.5, -7, 3.5, 5).head(-12, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.6F, -.05F, 0, 1.0F, 0, -.4F).body(BodyPose.torso(26, 52, 0).hips(0, 5).stand(3, 9, 4, -9).head(-18, 0)), Ease.DRIVE)
                .to(after(5), shape().arms(-1.55F, -.05F, 0, 1.15F, 0, -.45F).body(BodyPose.torso(30, 58, 0).hips(0, 5.5).stand(3, 9.5, 4, -9.5).head(-20, 0)), Ease.SNAP)
                .to(after(14), shape().arms(-1.2F, -.1F, .1F, .6F, 0, -.4F).body(BodyPose.torso(26, 30, 0).hips(0, 3).stand(3, 6, 4, -6).head(-16, 0)), Ease.SMOOTH));

        // Down on all fours; up with his knees under him and both claws back; down on you with everything.
        tracks.put(Swing.POUNCE, new Track(prowl)
                .to(.3F, shape().arms(-.75F, .1F, .3F, -.75F, -.1F, -.3F).body(BodyPose.torso(68, 0, 0).hips(0, -2).stand(6, 4, 6, -5).head(-52, 0)), Ease.SNAP)
                .to(.43F, shape().arms(-.6F, .1F, .35F, -.6F, -.1F, -.35F).body(BodyPose.torso(74, 0, 0).hips(0, -3).stand(6.5, 4, 6.5, -5).head(-58, 0)), Ease.SMOOTH)
                .to(.58F, shape().arms(-3.3F, .1F, -.5F, -3.3F, -.1F, .5F).legs(.6F, .12F, .3F, -.12F).knees(.9F, 1.2F).body(BodyPose.torso(-26, 0, 0).head(14, 0)), Ease.SNAP)
                .to(.86F, shape().arms(-3.6F, .1F, -.6F, -3.6F, -.1F, .6F).legs(-.9F, .16F, -.7F, -.16F).knees(1.4F, 1.3F).body(BodyPose.torso(-20, 0, 0).head(26, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.95F, .1F, .1F, -.95F, -.1F, -.1F).body(BodyPose.torso(62, 0, 0).hips(0, 2).stand(6, 5, 6, -5).head(-40, 0)), Ease.DRIVE)
                .to(after(2), shape().arms(-.7F, .1F, .3F, -.7F, -.1F, -.3F).body(BodyPose.torso(74, 0, 0).hips(0, 2).stand(6.5, 5, 6.5, -5).head(-52, 0)), Ease.SNAP)
                .to(after(14), shape().arms(-.8F, .1F, .3F, -.75F, -.1F, -.35F).body(BodyPose.torso(56, 0, 0).hips(0, 2).stand(5.5, 5, 5.5, -5).head(-36, 0)), Ease.SMOOTH));

        // His back to you, folded low over the turn; then all the way round (SwordMotion.spin), arms flung out by it.
        tracks.put(Swing.TAIL, new Track(prowl)
                .to(.5F, shape().arms(-.9F, -.9F, .2F, .7F, 0, -.9F).body(BodyPose.torso(40, 72, 0).hips(0, -1).stand(5, 4, 5, -5).head(-20, .5)), Ease.SNAP)
                .to(.8F, shape().arms(-.8F, -1.0F, .2F, .8F, 0, -1.0F).body(BodyPose.torso(46, 80, 0).hips(0, -1).stand(5.5, 4, 5.5, -5).head(-24, .5)), Ease.SMOOTH)
                .to(1, shape().arms(-.3F, 0, 1.35F, -.3F, 0, -1.35F).body(BodyPose.torso(34, -30, 0).stand(5.5, 2, 5.5, -3).head(-16, 0)), Ease.DRIVE)
                .to(after(5), shape().arms(-.2F, 0, 1.5F, -.2F, 0, -1.5F).body(BodyPose.torso(30, -46, 0).stand(5.5, 2, 5.5, -3).head(-14, 0)), Ease.SNAP)
                .to(after(12), prowl, Ease.SMOOTH));

        // The wings: both arms and both wings thrown wide, his chest open to you; then they shut like shears.
        tracks.put(Swing.WINGBLADE, new Track(prowl)
                .to(.42F, shape().arms(-.15F, 0, 1.72F, -.15F, 0, -1.72F).body(BodyPose.torso(-22, 0, 0).hips(0, -2.5).stand(4, 3, 4, -4).head(4, 0)), Ease.SNAP)
                .to(.84F, shape().arms(.15F, 0, 1.85F, .15F, 0, -1.85F).body(BodyPose.torso(-28, 0, 0).hips(0, -3).stand(4, 3, 4, -4.5).head(8, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.5F, -.55F, .1F, -1.35F, .55F, -.1F).body(BodyPose.torso(26, 6, 0).hips(0, 2.5).stand(4, 5, 4, -5).head(-14, 0)), Ease.DRIVE)
                .to(after(3), shape().arms(-1.25F, -.95F, .15F, -1.0F, .95F, -.15F).body(BodyPose.torso(36, 10, 0).hips(0, 3).stand(4.5, 5.5, 4.5, -5).head(-20, 0)), Ease.SNAP)
                .to(after(13), prowl, Ease.SMOOTH));

        // Both hands in the ground to the wrist, hauling; and up, with three furrows coming out of it.
        tracks.put(Swing.REND, new Track(prowl)
                .to(.32F, shape().arms(-1.15F, .1F, .1F, -1.15F, -.1F, -.1F).body(BodyPose.torso(84, 0, 0).hips(0, -1).stand(6.5, 5, 6.5, -5).head(-50, 0)), Ease.SNAP)
                .to(.85F, shape().arms(-1.0F, .1F, .15F, -1.0F, -.1F, -.15F).body(BodyPose.torso(90, 0, 0).hips(0, -2.5).stand(7, 5, 7, -5.5).head(-56, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-2.2F, 0, -.25F, -2.2F, 0, .25F).body(BodyPose.torso(4, 0, 0).hips(0, 2).stand(4, 4, 4, -5).head(-6, 0)), Ease.DRIVE)
                .to(after(3), shape().arms(-2.75F, 0, -.45F, -2.75F, 0, .45F).body(BodyPose.torso(-20, 0, 0).hips(0, 1).stand(3.5, 3, 3.5, -5).head(10, 0)), Ease.SNAP)
                .to(after(16), prowl, Ease.SMOOTH));

        // The hand for your throat: drawn back open and low, then out ahead of him the whole way.
        tracks.put(Swing.GRAB, new Track(prowl)
                .to(.45F, shape().arms(.6F, .2F, .9F, -.9F, .7F, -.2F).body(BodyPose.torso(34, -44, 0).hips(0, -2).stand(5, -5, 4, 4).head(-26, 0)), Ease.SNAP)
                .to(.76F, shape().arms(.75F, .2F, 1.05F, -.8F, .8F, -.2F).body(BodyPose.torso(40, -52, 0).hips(0, -3).stand(5.5, -6, 4, 4).head(-30, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.62F, .02F, 0, .8F, 0, -.7F).body(BodyPose.torso(20, 38, 0).hips(0, 4).stand(3, 8, 4, -8).head(-12, 0)), Ease.DRIVE)
                .to(after(12), shape().arms(-1.4F, 0, .1F, .5F, 0, -.6F).body(BodyPose.torso(24, 26, 0).hips(0, 3).stand(3, 6, 4, -6).head(-14, 0)), Ease.SMOOTH));
        // Someone hanging from it: he looks up at them, his other hand loose, in no hurry.
        Shape hold = shape().arms(-2.05F, .05F, 0, .15F, 0, -.3F).body(BodyPose.torso(-8, 22, -4).hips(0, -1).stand(3, 5, 3, -4).head(-18, 0));
        tracks.put(Swing.HOLD, new Track(shape().arms(-1.6F, 0, 0, .6F, 0, -.6F).body(BodyPose.torso(16, 34, 0).stand(3, 6, 4, -6))).to(1, hold, Ease.SNAP));
        tracks.put(Swing.HURL, new Track(hold)
                .to(.6F, shape().arms(-2.9F, 0, -.7F, -1.0F, .3F, -.2F).body(BodyPose.torso(-20, -58, 10).hips(1, -2).stand(3, -5, 3, 4).head(6, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.4F, -.15F, 0, .7F, 0, -.8F).body(BodyPose.torso(36, 44, -8).hips(0, 4).stand(3, 7, 4, -6).head(-18, 0)), Ease.DRIVE)
                .to(after(4), shape().arms(-.7F, -.6F, 0, .9F, 0, -.9F).body(BodyPose.torso(46, 58, -12).hips(0, 4).stand(3, 7, 4, -6).head(-26, 0)), Ease.SNAP)
                .to(after(14), prowl, Ease.SMOOTH));

        // Up: folded right down, and thrown open by the beat of his wings.
        tracks.put(Swing.RISE, new Track(prowl)
                .to(.7F, shape().arms(.4F, 0, .5F, .4F, 0, -.5F).body(BodyPose.torso(58, 0, 0).hips(0, -1).stand(6, 4, 6, -5).head(-40, 0)), Ease.SNAP)
                .to(1, shape().arms(-.4F, 0, 1.5F, -.4F, 0, -1.5F).legs(.25F, .1F, .45F, -.1F).knees(.2F, .5F).body(BodyPose.torso(-22, 0, 0).head(-10, 0)), Ease.DRIVE)
                .to(after(10), shape().arms(-.3F, 0, .9F, -.3F, 0, -.9F).legs(-.2F, .1F, .25F, -.1F).knees(.6F, .7F).body(BodyPose.torso(-6, 0, 0).head(6, 0)), Ease.SMOOTH));
        // Hanging there by the wings, looking down, his legs their own weight.
        Shape hover = shape().arms(-.45F, -.1F, .6F, -.35F, .1F, -.7F).legs(-.35F, .08F, .15F, -.08F).knees(.8F, .55F).body(BodyPose.torso(14, 0, 0).head(8, 0));
        tracks.put(Swing.HOVER, new Track(hover));
        // The stoop: wings up, claws back, still; then flat out along the lane (SwordMotion.pitch lays him down).
        tracks.put(Swing.DIVE, new Track(hover)
                .to(.45F, shape().arms(.7F, 0, .9F, .7F, 0, -.9F).legs(-1.1F, .1F, -.9F, -.1F).knees(1.5F, 1.4F).body(BodyPose.torso(38, 0, 0).head(-24, 0)), Ease.SNAP)
                .to(.9F, shape().arms(.95F, 0, 1.05F, .95F, 0, -1.05F).legs(-1.25F, .1F, -1.05F, -.1F).knees(1.6F, 1.5F).body(BodyPose.torso(46, 0, 0).head(-30, 0)), Ease.SMOOTH)
                .to(after(1.5F), shape().arms(-2.95F, 0, -.2F, -2.95F, 0, .2F).legs(.15F, .05F, .3F, -.05F).knees(.1F, .25F).body(BodyPose.torso(-6, 0, 0).head(-48, 0)), Ease.DRIVE)
                .to(after(9), shape().arms(-2.8F, 0, -.3F, -2.8F, 0, .3F).legs(.2F, .05F, .35F, -.05F).knees(.1F, .3F).body(BodyPose.torso(-10, 0, 0).head(-44, 0)), Ease.SMOOTH)
                .to(after(14), hover, Ease.SMOOTH));

        // A breath too big for him: chest out, arms dragged back, his face to the sky; then his whole weight behind his mouth.
        tracks.put(Swing.BREATH, new Track(prowl)
                .to(.4F, shape().arms(.65F, 0, .8F, .65F, 0, -.8F).body(BodyPose.torso(-28, 0, 0).hips(0, -2.5).stand(4, 3, 4, -5).head(-30, 0)), Ease.SNAP)
                .to(.86F, shape().arms(.9F, 0, 1.05F, .9F, 0, -1.05F).body(BodyPose.torso(-38, 0, 0).hips(0, -3.5).stand(4, 3, 4, -5.5).head(-40, 0)), Ease.SMOOTH)
                .to(1, shape().arms(.4F, 0, .9F, .4F, 0, -.9F).body(BodyPose.torso(34, 0, 0).hips(0, 3).stand(5, 5, 5, -6).head(-30, 0)), Ease.DRIVE));
        Shape breathes = shape().arms(.5F, 0, .95F, .5F, 0, -.95F).body(BodyPose.torso(38, 0, 0).hips(0, 3).stand(5.5, 5, 5.5, -6).head(-34, 0));
        tracks.put(Swing.BREATHES, new Track(breathes).to(1, breathes, Ease.SMOOTH).to(after(8), prowl, Ease.SMOOTH));

        // The towers: both hands up into nothing, closed on it, and dragged down hand over hand.
        tracks.put(Swing.TEAR, new Track(prowl)
                .to(.2F, shape().arms(-2.9F, 0, -.5F, -2.9F, 0, .5F).body(BodyPose.torso(-18, 0, 0).hips(0, -2).stand(3, 3, 3, -4).head(-24, 0)), Ease.SNAP)
                .to(.42F, shape().arms(-2.2F, 0, -.2F, -3.1F, 0, .45F).body(BodyPose.torso(2, 22, -8).hips(0, -1).stand(4, 3, 4, -5).head(-20, 0)), Ease.DRIVE)
                .to(.62F, shape().arms(-3.1F, 0, -.45F, -2.2F, 0, .2F).body(BodyPose.torso(0, -22, 8).hips(0, -1).stand(4, 3, 4, -5).head(-20, 0)), Ease.DRIVE)
                .to(.84F, shape().arms(-3.2F, 0, -.4F, -3.2F, 0, .4F).body(BodyPose.torso(-22, 0, 0).hips(0, -3).stand(4, 3, 4, -5).head(-22, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.8F, 0, .1F, -.8F, 0, -.1F).body(BodyPose.torso(46, 0, 0).hips(0, 2.5).stand(5, 5, 5, -5).head(-26, 0)), Ease.DRIVE)
                .to(after(14), prowl, Ease.SMOOTH));

        // Shut in his own wings: small, arms over his chest, his forehead down.
        Shape shut = shape().arms(-1.15F, -.75F, 0, -1.0F, .75F, 0).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F).knees(FOLD_FRONT, FOLD_BACK)
                .body(BodyPose.torso(36, 0, 0)).head(34, 0).drop(KNEE_DROP);
        tracks.put(Swing.COCOON, new Track(prowl).to(.4F, shape().arms(-.2F, 0, 1.6F, -.2F, 0, -1.6F).body(BodyPose.torso(-16, 0, 0).stand(4, 3, 4, -4)), Ease.SNAP).to(1, shut, Ease.DRIVE));

        // One hand slowly up, palm open, as if something behind him were getting up with it.
        tracks.put(Swing.COMMAND, new Track(prowl)
                .to(1, shape().arms(-2.75F, 0, -.3F, -.25F, 0, -.7F).body(BodyPose.torso(-14, -14, 6).head(-10, 0)), Ease.SMOOTH)
                .to(after(30), shape().arms(-2.95F, 0, -.35F, -2.7F, 0, .5F).body(BodyPose.torso(-20, 0, 0).head(-16, 0)), Ease.SMOOTH));

        // A hand up at whoever is up there, closed, and dragged down to his hip.
        tracks.put(Swing.HAUL, new Track(prowl)
                .to(.35F, shape().arms(-2.5F, 0, -.1F, .2F, 0, -.4F).body(BodyPose.torso(-14, 30, 0).hips(0, 1).stand(3, 5, 3, -4).head(-26, 0)), Ease.SNAP)
                .to(.85F, shape().arms(-2.7F, 0, -.15F, .3F, 0, -.5F).body(BodyPose.torso(-20, 36, 0).hips(0, 1).stand(3, 5, 3, -4.5).head(-32, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.2F, .1F, .35F, -.7F, .3F, 0).body(BodyPose.torso(32, -40, 0).hips(0, -2).stand(4, -4, 4, 5).head(-18, 0)), Ease.DRIVE)
                .to(after(12), prowl, Ease.SMOOTH));

        // What you shot at him: one palm up in front of it, his weight back off it, the other hand not even bothering.
        Shape halt = shape().arms(-1.72F, .12F, .1F, .28F, .1F, -.35F).body(BodyPose.torso(-15, 34, -5).hips(-.5, -2.5).stand(3, 5, 3.5, -5).head(4, -.1));
        tracks.put(Swing.CATCH, new Track(prowl)
                .to(.16F, shape().arms(-2.1F, .3F, .2F, .5F, .1F, -.6F).body(BodyPose.torso(-22, 42, -8).hips(-1, -3.5).stand(3, 5, 3.5, -5.5).head(8, -.1)), Ease.SNAP)
                .to(.3F, halt, Ease.SMOOTH)
                .to(1, shape().arms(-1.62F, .16F, .06F, .15F, .1F, -.3F).body(BodyPose.torso(-9, 30, -3).hips(-.5, -1.5).stand(3, 5, 3.5, -5).head(-4, -.25)), Ease.SMOOTH));
        // And back to you: the hand gathered in across his chest to the far shoulder, then flung open at the end of a whole turn of him.
        tracks.put(Swing.SEND, new Track(halt)
                .to(.42F, shape().arms(-1.75F, -1.15F, .1F, .55F, .2F, -.75F).body(BodyPose.torso(8, 62, 6).hips(1, -2.5).stand(4, -4, 3.5, 5).head(-6, 0)), Ease.SNAP)
                .to(.8F, shape().arms(-1.85F, -1.3F, .1F, .7F, .2F, -.85F).body(BodyPose.torso(12, 72, 8).hips(1.5, -3).stand(4.5, -5, 3.5, 5).head(-8, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.6F, .25F, .15F, .8F, 0, -.9F).body(BodyPose.torso(16, -30, -8).hips(-1, 3.5).stand(3, 6, 4, -6).head(-10, 0)), Ease.DRIVE)
                .to(after(3), shape().arms(-1.35F, .7F, .35F, .95F, 0, -1.0F).body(BodyPose.torso(20, -46, -10).hips(-1.5, 3.5).stand(3, 6.5, 4, -6).head(-12, 0)), Ease.SNAP)
                .to(after(13), prowl, Ease.SMOOTH));
        // For the charge in your suit: one claw straight up, the other out open at you; then all of it dragged down into his chest.
        tracks.put(Swing.SIPHON, new Track(prowl)
                .to(.3F, shape().arms(-1.5F, .35F, .3F, -3.05F, -.1F, .25F).body(BodyPose.torso(-12, -20, 6).hips(1, -2).stand(3, 4, 3, -5).head(-8, .1)), Ease.SNAP)
                .to(.84F, shape().arms(-1.6F, .4F, .35F, -3.25F, -.1F, .3F).body(BodyPose.torso(-20, -26, 8).hips(1.5, -3).stand(3, 4, 3, -5.5).head(-14, .15)), Ease.SMOOTH)
                .to(1, shape().arms(-1.05F, -.85F, 0, -1.0F, .85F, 0).body(BodyPose.torso(34, 0, 0).hips(0, 1.5).stand(5, 5, 5, -5).head(-12, 0)), Ease.DRIVE)
                .to(after(5), shape().arms(-.95F, -.9F, 0, -.9F, .9F, 0).body(BodyPose.torso(42, 0, 0).hips(0, 1.5).stand(5.5, 5, 5.5, -5).head(-6, 0)), Ease.SNAP));
        // It goes down well: head thrown back, both arms open to show you what he has now.
        tracks.put(Swing.LAUGH, new Track(shape().arms(-.95F, -.9F, 0, -.9F, .9F, 0).body(BodyPose.torso(42, 0, 0).hips(0, 1.5).stand(5.5, 5, 5.5, -5).head(-6, 0)))
                .to(.35F, shape().arms(-.65F, .15F, 1.15F, -.65F, -.15F, -1.15F).body(BodyPose.torso(-30, 0, 0).hips(0, -3).stand(3, 4, 3, -5).head(-30, 0)), Ease.SNAP)
                .to(.8F, shape().arms(-.5F, .15F, .95F, -.5F, -.15F, -.95F).body(BodyPose.torso(-22, 0, 0).hips(0, -2).stand(3, 4, 3, -5).head(-22, 0)), Ease.SMOOTH)
                .to(1, prowl, Ease.SMOOTH));

        // The charge in their suits, before the fight, while he is still only a man in a coat: the hand drawn back past his hip and
        // put out at them; the current hits it and shoves him off his front foot; he leans away and hauls on it.
        Shape hauling = shape().arms(-1.5F, .18F, .1F, .75F, 0, -.95F).body(BodyPose.torso(-24, -30, -6).hips(-1, -3).stand(4, 6, 4, -6).head(10, .1));
        tracks.put(Swing.DRINK, new Track(shape().arms(-.05F, 0, .08F, -.05F, 0, -.08F))
                .to(.45F, shape().arms(.55F, .2F, .55F, -.25F, .1F, -.2F).body(BodyPose.torso(4, 34, 2).hips(.5, -1).stand(2.5, 4, 2.5, -4).head(-2, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-1.62F, .08F, .08F, .3F, 0, -.45F).body(BodyPose.torso(12, -24, -3).hips(-.5, 2).stand(3, 5.5, 3, -5).head(-8, 0)), Ease.DRIVE)
                .to(after(3), shape().arms(-1.95F, .05F, .16F, .65F, 0, -.85F).body(BodyPose.torso(-20, -20, -4).hips(-.5, -2.5).stand(3.5, 5.5, 4, -6).head(8, 0)), Ease.SNAP)
                .to(after(16), shape().arms(-1.62F, .12F, .1F, .6F, 0, -.8F).body(BodyPose.torso(-14, -26, -5).hips(-.8, -2).stand(4, 6, 4, -6).head(4, .1)), Ease.SMOOTH)
                .to(after(50), hauling, Ease.SMOOTH));
        // Then folded over it, both fists at his chest; and it throws him open, chin up. He stands there and lets them look.
        tracks.put(Swing.SURGE, new Track(hauling)
                .to(.55F, shape().arms(-1.2F, -.95F, 0, -1.2F, .95F, 0).body(BodyPose.torso(40, 0, 0).hips(0, 1.5).stand(5.5, 4.5, 5.5, -4.5).head(14, 0)), Ease.SNAP)
                .to(.92F, shape().arms(-1.3F, -1.05F, 0, -1.3F, 1.05F, 0).body(BodyPose.torso(47, 0, 0).hips(0, 2).stand(6, 4.5, 6, -4.5).head(18, 0)), Ease.SMOOTH)
                .to(1, shape().arms(-.55F, .1F, 1.4F, -.55F, -.1F, -1.4F).body(BodyPose.torso(-28, 0, 0).hips(0, -3).stand(3, 5, 3, -5).head(-30, 0)), Ease.DRIVE)
                .to(after(8), shape().arms(-.5F, .1F, 1.2F, -.5F, -.1F, -1.2F).body(BodyPose.torso(-22, 0, 0).hips(0, -2.5).stand(3, 5, 3, -5).head(-20, 0)), Ease.SMOOTH)
                .to(after(34), shape().arms(-.3F, .1F, .62F, -.3F, -.1F, -.62F).body(BodyPose.torso(-8, 0, 0).hips(0, -1).stand(2.5, 4, 2.5, -4).head(-4, 0)), Ease.SMOOTH));

        // In one place and then another: a different second of him in each, and nothing between them. Then all of them at once,
        // every arm of him thrown open.
        Shape[] seconds = {
                shape().arms(-.75F, 0, .75F, -.75F, 0, -.75F).body(BodyPose.torso(20, 0, 0).hips(0, -1).stand(3, 4, 3, -4).head(18, 0)),
                shape().arms(-1.55F, .5F, .5F, .5F, 0, -.95F).body(BodyPose.torso(-10, -42, 8).hips(1, 2).stand(3, 5.5, 3, -5).head(-4, .3)),
                shape().arms(-2.95F, .1F, -.4F, -2.95F, -.1F, .4F).body(BodyPose.torso(-20, 0, 0).hips(0, -2.5).stand(2, 3, 2, -4).head(-18, 0)),
                shape().arms(-.95F, .1F, .35F, -2.1F, .3F, -1.0F).body(BodyPose.torso(46, 22, 0).hips(0, -2).stand(5.5, 5.5, 5.5, -5).head(-34, 0)),
                shape().arms(.45F, .1F, .95F, -1.6F, -.5F, -.45F).body(BodyPose.torso(-6, 40, -8).hips(-1, 2).stand(3, -5, 3, 5.5).head(-6, -.35))};
        Shape everywhere = shape().arms(-.7F, .1F, 1.4F, -.7F, -.1F, -1.4F).body(BodyPose.torso(-18, 0, 0).hips(0, -2).stand(3, 4.5, 3, -4.5).head(10, 0));
        Track flicker = new Track(seconds[0]);
        for (int step = 1, all = InheritanceGeometry.EVERYWHERE; InheritanceGeometry.comes(step) <= all; step++) {
            float at = InheritanceGeometry.comes(step) / (float) all;
            boolean last = InheritanceGeometry.comes(step) == all;
            // (Never the same two together, however many places there are.)
            flicker.to(at - .001F, seconds[(step - 1 + (step - 1) / 5) % 5], Ease.SMOOTH).to(at, last ? everywhere : seconds[(step + step / 5) % 5], Ease.SNAP);
        }
        tracks.put(Swing.FLICKER, flicker);
        // "Remember?": a claw at his temple, and his head on one side. "Don't step on a butterfly...": up on his toes with that foot
        // held high over it, wagging the claw at you, arms out like a man on a wire. And down goes the heel. Then he laughs.
        Shape tap = shape().arms(-2.5F, -.12F, .34F, -.35F, .1F, -.5F).body(BodyPose.torso(12, 14, 13).hips(-1, 1).stand(1.5, 2.5, 1.5, -2).head(-8, .2));
        Shape wire = shape().arms(-2.75F, .05F, -.28F, -.35F, 0, -1.4F).legs(-1.45F, .1F, .06F, -.04F).knees(1.55F, 0).body(BodyPose.torso(-9, -8, -9).head(12, .1));
        tracks.put(Swing.MOCK, new Track(everywhere)
                .to(.13F, tap, Ease.SMOOTH)
                .to(.2F, tap.copy().add(BODY, -.12F).add(RIGHT_ARM, .25F), Ease.SMOOTH)
                .to(.26F, tap, Ease.SNAP)
                .to(.36F, tap.copy().add(BODY, -.05F), Ease.SMOOTH)
                .to(.52F, wire, Ease.SMOOTH)
                .to(.93F, wire.copy().add(BODY, -.1F).add(RIGHT_LEG, -.14F), Ease.SMOOTH)
                .to(1, shape().arms(.55F, 0, .55F, .65F, 0, -.7F).legs(-.55F, .06F, .3F, -.05F).knees(.12F, .2F).body(BodyPose.torso(26, 0, 0).head(16, 0)), Ease.DRIVE)
                .to(after(9), shape().arms(.35F, 0, .5F, .4F, 0, -.6F).legs(-.5F, .06F, .28F, -.05F).knees(.12F, .2F).body(BodyPose.torso(20, 0, 0).head(12, 0)), Ease.SMOOTH)
                .to(after(13), shape().arms(-.65F, .15F, 1.15F, -.65F, -.15F, -1.15F).body(BodyPose.torso(-26, 0, 0).hips(0, -3).stand(3, 4, 3, -5).head(-24, 0)), Ease.SNAP)
                .to(after(20), shape().arms(-.5F, .15F, .95F, -.5F, -.15F, -.95F).body(BodyPose.torso(-20, 0, 0).hips(0, -2).stand(3, 4, 3, -5).head(-18, 0)), Ease.SMOOTH)
                .to(after(26), prowl, Ease.SMOOTH));

        // One finger, put out at all of them at arm's length down the line of it, his other hand behind his back: he need not even
        // step. It lifts a little as it settles, holds, and is drawn across them, level, as if he were turning a page.
        Shape finger = shape().arms(-1.6F, -.42F, .06F, .42F, -.35F, .3F).body(BodyPose.torso(-6, -36, -3).hips(-.6, -1.5).stand(2.5, 4, 2.5, -4.5).head(-2, .1));
        tracks.put(Swing.FINGER, new Track(prowl)
                .to(.3F, finger.copy().add(RIGHT_ARM, -.3F).add(BODY, -.06F), Ease.SNAP)
                .to(.55F, finger, Ease.SMOOTH)
                .to(.86F, finger.copy().add(RIGHT_ARM + 1, -.16F).add(BODY + 1, -.12F), Ease.SMOOTH)
                .to(1, shape().arms(-1.52F, .62F, .1F, .5F, -.3F, .3F).body(BodyPose.torso(6, 30, 4).hips(.6, 1).stand(2.5, 4, 2.5, -4.5).head(-2, -.25)), Ease.DRIVE)
                .to(after(4), shape().arms(-1.42F, .84F, .16F, .5F, -.3F, .25F).body(BodyPose.torso(8, 38, 5).hips(.6, 1).stand(2.5, 4, 2.5, -4.5).head(-2, -.3)), Ease.SNAP)
                .to(after(16), prowl, Ease.SMOOTH));

        // His reveal, all of it without a claw on him. Between his lines he has his hands behind his back and his chin a little up, and
        // walks like that. (His legs are vanilla's.)
        Shape calm = shape().arms(.62F, .1F, -.34F, .62F, -.1F, .34F).body(BodyPose.torso(-4, 0, 0).head(-3, 0));
        tracks.put(Swing.CALM, new Track(calm));
        // The last of the Dragon is on his face: his right hand comes up round and flat over it, has it, and takes it off and down; he
        // looks at it in his hand; and opens the hand.
        Shape has = shape().arms(-2.18F, -.62F, .1F, .5F, -.1F, .3F).body(BodyPose.torso(3, -9, 0).head(13, 0));
        tracks.put(Swing.UNMASK, new Track(calm)
                .to(.62F, has, Ease.SMOOTH)
                .to(.8F, has.copy().add(BODY, .05F), Ease.SMOOTH)
                .to(1, shape().arms(-1.75F, -.2F, .12F, .45F, -.1F, .26F).body(BodyPose.torso(-5, 4, 0).head(-6, 0)), Ease.DRIVE)
                .to(after(9), shape().arms(-1.32F, .1F, .14F, .3F, 0, .1F).body(BodyPose.torso(2, 8, 2).head(12, .34)), Ease.SMOOTH)
                .to(after(34), shape().arms(-1.27F, .12F, .16F, .28F, 0, .08F).body(BodyPose.torso(3, 8, 2).head(14, .36)), Ease.SMOOTH)
                .to(after(40), shape().arms(-1.2F, .4F, .34F, .24F, 0, .02F).body(BodyPose.torso(0, 4, 0).head(-2, .06)), Ease.SNAP)
                .to(after(56), shape().arms(-.3F, .1F, .16F, .1F, 0, -.1F).body(BodyPose.torso(-3, 0, 0).head(-5, 0)), Ease.SMOOTH));
        // Every Eclipse: it comes down into his chest, and he stands open to it with his head going back.
        tracks.put(Swing.FED, new Track(shape().arms(-.3F, .1F, .16F, .1F, 0, -.1F).body(BodyPose.torso(-3, 0, 0).head(-5, 0)))
                .to(1, shape().arms(-.42F, .1F, .66F, -.42F, -.1F, -.66F).body(BodyPose.torso(-9, 0, 0).hips(0, -1).head(-10, 0)), Ease.SMOOTH)
                .to(after(26), shape().arms(-.55F, .1F, .86F, -.55F, -.1F, -.86F).body(BodyPose.torso(-15, 0, 0).hips(0, -1.6).head(-17, 0)), Ease.SMOOTH)
                .to(after(44), shape().arms(-1.0F, -.85F, .05F, .12F, 0, -.2F).body(BodyPose.torso(5, 5, 0).head(6, 0)), Ease.SMOOTH));
        // His back to them, and his arms go out from his sides as if he were lifting something: every one of him there is.
        tracks.put(Swing.MANY, new Track(calm)
                .to(1, shape().arms(-.2F, .1F, 1.12F, -.2F, -.1F, -1.12F).body(BodyPose.torso(-8, 0, 0).hips(0, -1).head(-10, 0)), Ease.SMOOTH)
                .to(after(60), shape().arms(-.25F, .1F, 1.36F, -.25F, -.1F, -1.36F).body(BodyPose.torso(-13, 0, 0).hips(0, -1.6).head(-15, 0)), Ease.SMOOTH));

        // Gone: an arm across his eyes, and he folds up into it.
        tracks.put(Swing.VANISH, new Track(prowl)
                .to(.5F, shape().arms(-1.9F, -.85F, 0, .3F, 0, -.3F).body(BodyPose.torso(14, 40, 0).stand(2, 3, 2, -4).head(20, .5)), Ease.SNAP)
                .to(1, shape().arms(-2.0F, -.95F, 0, .4F, 0, -.3F).body(BodyPose.torso(26, 52, 0).stand(2.5, 3, 2.5, -4).head(28, .5)), Ease.SMOOTH));

        // Out of breath: hands on his knees, his back going up and down. The window.
        tracks.put(Swing.SPENT, new Track(shape().arms(-.75F, .1F, .2F, -.75F, -.1F, -.2F).body(BodyPose.torso(54, 6, 0).hips(0, 2).stand(5, 4, 5, -5).head(-14, 0)))
                .to(1, shape().arms(-.55F, .1F, .16F, -.55F, -.1F, -.16F).body(BodyPose.torso(46, 0, 0).hips(0, -1).stand(4.5, 2.5, 4.5, -3).head(8, 0)), Ease.SMOOTH));

        // Out of the sky, or off his own feet: arms and legs left behind him.
        tracks.put(Swing.TUMBLE, new Track(shape().arms(-2.3F, 0, -.9F, -2.5F, 0, .9F).legs(-1.1F, .3F, -.6F, -.25F).knees(.5F, .9F).body(BodyPose.torso(-30, 14, 0).head(-20, 0))));
    }
}
