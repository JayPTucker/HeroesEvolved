package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/**
 * The Living Seal's body language on the native Dragon model, from the synced {@link SealView}: each move in its five
 * beats (an opening pose held through the windup, the signal, a snapping strike, the held end pose, the return) and its
 * states (stunned, slumped, falling). Common-side math the client mixins read (EnderDragonRendererPoseMixin,
 * DragonModelPoseMixin, EnderDragonPoseMixin); the server never calls it.
 *
 * <p>Units: {@code pitch} and {@code roll} in degrees (pitch up is nose up), {@code lift} in blocks, {@code head} in
 * radians (positive is nose down), {@code jaw} 0 shut to 1 wide, {@code raise} -1 wings slammed down to 1 high,
 * {@code spread} 0 vanilla to 1 flat and wide, {@code sweep} 0 to 1 folded back, {@code hold} how much the pose
 * overrides vanilla's flap, {@code front} 0 to 1 front legs reaching, {@code crouch} 0 to 1, {@code neck} degrees per
 * neck segment (negative raises it), {@code tail} -1 swept to its left to 1 to its right, {@code curl} 0 to 1 the tail
 * raised and curled, {@code sway} degrees the neck bends sideways (an S toward the head), {@code throat} 0 to 1 its
 * throat's light (Brood Spew).
 *
 * <p>December 2026: the tail and the neck's sway bend the native model's chain of segments (mixin/DragonModelPoseMixin
 * offsets each segment's place in the body's history, so every segment follows the one before), strikes overshoot and
 * settle, and on the ground it breathes and its tail drifts.
 */
public final class DragonPose {
    public float pitch, roll, lift, head, jaw, raise, spread, sweep, hold, front, crouch, neck, tail, curl, sway, throat;
    /** The whole model's size about its feet (the change folds it to nothing: EndGeometry.foldScale). */
    public float scale = 1;
    /** How far the tail's tip swings at {@code tail} 1, and how high its curl lifts the tip, in blocks of the model's history. */
    public static final float TAIL_SWING = 34, CURL_RISE = 4.2F;

    private DragonPose() {}
    private static DragonPose p() { return new DragonPose(); }
    private DragonPose pitch(float v) { pitch = v; return this; }
    private DragonPose roll(float v) { roll = v; return this; }
    private DragonPose lift(float v) { lift = v; return this; }
    private DragonPose head(float v) { head = v; return this; }
    private DragonPose jaw(float v) { jaw = v; return this; }
    private DragonPose wings(float raise, float spread, float sweep) { this.raise = raise; this.spread = spread; this.sweep = sweep; hold = 1; return this; }
    private DragonPose front(float v) { front = v; return this; }
    private DragonPose crouch(float v) { crouch = v; return this; }
    private DragonPose neck(float v) { neck = v; return this; }
    private DragonPose tail(float side, float curl) { tail = side; this.curl = curl; return this; }
    private DragonPose sway(float v) { sway = v; return this; }
    private DragonPose throat(float v) { throat = v; return this; }

    /** {@code a} toward {@code b} by {@code k}. */
    private static DragonPose mix(DragonPose a, DragonPose b, float k) {
        DragonPose o = p();
        o.pitch = Mth.lerp(k, a.pitch, b.pitch); o.roll = Mth.lerp(k, a.roll, b.roll); o.lift = Mth.lerp(k, a.lift, b.lift);
        o.head = Mth.lerp(k, a.head, b.head); o.jaw = Mth.lerp(k, a.jaw, b.jaw); o.raise = Mth.lerp(k, a.raise, b.raise);
        o.spread = Mth.lerp(k, a.spread, b.spread); o.sweep = Mth.lerp(k, a.sweep, b.sweep); o.hold = Mth.lerp(k, a.hold, b.hold);
        o.front = Mth.lerp(k, a.front, b.front); o.crouch = Mth.lerp(k, a.crouch, b.crouch); o.neck = Mth.lerp(k, a.neck, b.neck);
        o.tail = Mth.lerp(k, a.tail, b.tail); o.curl = Mth.lerp(k, a.curl, b.curl); o.sway = Mth.lerp(k, a.sway, b.sway); o.throat = Mth.lerp(k, a.throat, b.throat);
        return o;
    }
    private static float smooth(float a, float b, float x) { float t = Mth.clamp((x - a) / Math.max(1e-4F, b - a), 0, 1); return t * t * (3 - 2 * t); }

    /** The opening pose a move holds through its windup. */
    private static DragonPose open(Move move) {
        return switch (move) {
            case BITE -> p().head(-.35F).neck(-2).crouch(.3F).jaw(.1F).tail(.15F, .3F);
            case TAIL -> p().roll(14).crouch(.5F).head(-.15F).wings(.2F, .2F, .3F).tail(-.95F, .35F).sway(8);
            case BUFFET -> p().wings(1, .6F, 0).head(-.3F).pitch(8).neck(-1.5F);
            case SCORCH -> p().head(-.55F).neck(-4).jaw(1).pitch(10).wings(.3F, .5F, 0);
            case RUSH -> p().head(.3F).neck(3).crouch(.6F).front(-.5F).pitch(-8).wings(-.2F, 0, .6F).tail(0, .5F);
            case ROAR -> p().pitch(28).lift(1.5F).jaw(1).head(-.5F).wings(.8F, 1, 0).front(1).neck(-3).tail(0, .7F);
            case LEAP -> p().crouch(1).pitch(-6).head(.2F).wings(-.3F, 0, .5F).tail(0, .9F);
            case TAKEOFF -> p().crouch(.8F).wings(1, .4F, 0).head(-.2F);
            case DESCENT -> p().front(1).wings(.4F, 1, 0).pitch(12).head(-.2F);
            case RIFTDIVE -> p().wings(.1F, 0, .9F).neck(-3).pitch(10).head(-.2F).tail(0, .5F);
            case BREATH -> p().neck(-3).head(-.4F).jaw(.6F).wings(.2F, .6F, 0);
            case STARFALL -> p().pitch(22).wings(.7F, 1, 0).head(-.6F).jaw(.5F).neck(-3);
            case HARPOON -> p().head(0).neck(1).jaw(1);
            case UNMAKING -> p().pitch(18).wings(.9F, 1, 0).head(-.7F).jaw(1).neck(-4).tail(0, .6F);
            // Rears with its throat swelling with light, neck arched back, wings half raised.
            case BROOD -> p().pitch(18).lift(.8F).neck(-4).head(-.6F).jaw(.45F).wings(.5F, .4F, 0).tail(0, .45F).throat(1);
            // Wings high and wide, claws dug in, head low, tail braced.
            case GALE -> p().wings(1, 1, 0).crouch(.7F).head(.2F).neck(1).pitch(6).tail(0, .3F);
            // Drops in behind, legs gathering, wings half folded.
            case SNATCH -> p().wings(.1F, .2F, .8F).pitch(8).neck(-2).head(-.1F).front(.2F).tail(0, .4F);
            // Banks into its circle, neck curled inward, jaw opening.
            case MAELSTROM -> p().roll(24).wings(.4F, .8F, 0).sway(10).jaw(.6F).head(.1F).tail(.35F, .2F);
        };
    }
    /** The strike, snapped to and held as the end pose. */
    private static DragonPose strike(Move move) {
        return switch (move) {
            case BITE -> p().head(.55F).neck(3).jaw(.95F).pitch(-6).crouch(.2F).tail(-.2F, .1F);
            case TAIL -> p().roll(-16).crouch(.4F).head(.1F).wings(.1F, .2F, .3F).tail(1, .1F).sway(-10);
            case BUFFET -> p().wings(-.9F, .4F, 0).pitch(-4).crouch(.5F).head(.2F);
            case SCORCH -> p().head(.35F).neck(1).jaw(1).pitch(2).wings(.3F, .5F, 0);
            case RUSH -> p().head(.35F).neck(3).crouch(.3F).front(.4F).pitch(-12).wings(-.3F, 0, .9F).tail(0, .2F);
            case ROAR -> p().pitch(24).lift(1.3F).jaw(1).head(-.4F).wings(.9F, 1, 0).front(1).neck(-4).roll(3);
            case LEAP -> p().front(.8F).wings(.6F, .8F, 0).pitch(4).tail(0, .25F);
            case TAKEOFF -> p().wings(-1, .5F, 0).pitch(15).crouch(0);
            case DESCENT -> p().wings(.8F, .2F, 0).crouch(.7F).front(.2F).head(.3F);
            case RIFTDIVE -> p().pitch(-25).wings(0, 0, 1).jaw(.6F).head(.2F);
            case BREATH -> p().head(.25F).jaw(1).neck(-1).wings(.1F, .6F, .2F);
            case STARFALL -> p().pitch(20).wings(.8F, 1, 0).head(-.4F).jaw(.8F).neck(-3);
            case HARPOON -> p().head(.3F).neck(2).jaw(.3F);
            case UNMAKING -> p().pitch(10).wings(1, 1, 0).head(-.2F).jaw(1).neck(-2).tail(0, .4F);
            // Thrusts its neck forward, jaw wide, and retches its brood.
            case BROOD -> p().pitch(-4).neck(3).head(.45F).jaw(1).wings(.3F, .6F, 0).tail(0, .2F).throat(.6F);
            // The beats themselves are drawn in of(); this is where each lands: wings slammed forward.
            case GALE -> p().wings(-.6F, .8F, 0).pitch(-6).crouch(.5F).head(.25F).neck(1).tail(0, .15F);
            // Talons reaching, nose up as it flares over you.
            case SNATCH -> p().front(1).crouch(.2F).pitch(10).wings(.6F, .9F, 0).jaw(.5F).head(-.1F).tail(0, .3F);
            // Hard over in its circle, breathing down and in.
            case MAELSTROM -> p().roll(32).jaw(1).sway(14).head(.3F).neck(1).wings(.3F, .9F, 0).tail(.5F, .1F);
        };
    }
    /**
     * How far body-history entry {@code index} (vanilla's latency buffer: 0 the head, 1 to 4 the neck, 12 to 23 the tail)
     * is turned and lifted for this pose: {yaw degrees, height}. The entries the body's own roll reads (5, 6, 10, 11) never
     * move, so only the chains bend.
     */
    public static double[] bend(DragonPose pose, int index, float time) {
        if (index >= 0 && index <= 4) return new double[]{pose.sway * (5 - index) / 5F, 0};
        if (index < 12 || index > 23) return new double[]{0, 0};
        float k = (index - 11) / 12F;
        // A lazy drift on top of the pose: it is never quite still.
        float drift = Mth.sin(time * .07F + k * 2.4F) * .12F;
        double yaw = (pose.tail + drift) * TAIL_SWING * Math.pow(k, .85);
        double rise = -pose.curl * CURL_RISE * Math.pow(k, 1.5);
        return new double[]{yaw, rise};
    }
    /** Stunned on the ground: head down, wings sprawled, jaw slack. */
    private static final DragonPose STUNNED = p().head(.7F).neck(5).wings(-.9F, .3F, 0).crouch(1).jaw(.4F).roll(8);
    /** Slumped after a chain, its guard open. */
    private static final DragonPose SLUMPED = p().head(.4F).neck(3).wings(-.5F, 0, .2F).crouch(.5F).jaw(.2F);
    /** Thrown out of the sky. */
    private static final DragonPose FALLING = p().pitch(-30).roll(22).wings(1, .2F, 0).jaw(.7F).head(-.3F);
    /** Where it fell (EndBattle.FALL), the head lifting off the ground to laugh: wings still sprawled, jaw loose. */
    private static final DragonPose PROPPED = p().head(-.2F).neck(-2.5F).crouch(.85F).jaw(.3F).wings(-.65F, .3F, .2F).roll(4).tail(.2F, .25F);
    /** Folding in on itself (EndBattle.CHANGE): wings wrapped close, neck bowed and tail coiled round the body. */
    private static final DragonPose FOLDED = p().head(.65F).neck(4.5F).crouch(1).wings(-.3F, 0, 1).tail(.95F, 1).sway(16).roll(-3);

    /** The pose for this Dragon now, or null when it isn't the Living Seal (vanilla poses it). */
    public static DragonPose of(EnderDragon dragon, float partial) {
        if (!dragon.level().isClientSide) return null;
        EndView view = EndClientState.view();
        if (!view.dragonFight() || view.dragon() != dragon.getId()) return null;
        if (view.stage() == EndBattle.CHANGE) {
            // The change: from where the laugh left it, coiling in on itself as it shrinks inside the shell.
            float age = EndClientState.age(partial);
            DragonPose folded = mix(PROPPED, FOLDED, EndGeometry.fold(age));
            folded.scale = EndGeometry.foldScale(age);
            folded.lift += Mth.sin((dragon.tickCount + partial) * .5F) * .05F * EndGeometry.fold(age); // a shudder as it gives
            return folded;
        }
        SealView s = view.seal();
        float since = EndClientState.since(partial);
        DragonPose pose = p();
        Move move = s.move();
        if (move != null) {
            float t = s.age() + since, w = Math.max(1, s.windup());
            int strike = SealGeometry.strike(move), end = Math.round(w) + strike + SealGeometry.hold(move);
            float open = smooth(0, Math.max(4, w * .6F), t), hit = smooth(w, w + 2, t), back = 1 - smooth(end, end + 8, t);
            // The strike overshoots by a fifth and settles back into its end pose: weight, not a slide.
            float over = hit * (1 - smooth(w + 2, w + 7, t)) * .2F;
            DragonPose shaped = mix(mix(p(), open(move), open), strike(move), hit + over);
            pose = mix(p(), shaped, back);
            if (s.has(SealView.FEINT) && t < w) pose.pitch += Mth.sin(t * .6F) * 1.5F; // a feint trembles in its coil
            if (move == Move.GALE && t >= w && t < w + SealGeometry.GALE_TICKS) {
                // Three beats: each a fast slam forward and a slower lift back.
                float beat = ((t - w) % SealGeometry.GALE_BEAT) / SealGeometry.GALE_BEAT;
                pose.raise = beat < .35F ? Mth.lerp(smooth(0, .35F, beat), 1, -.75F) : Mth.lerp(smooth(.35F, 1, beat), -.75F, 1);
                pose.pitch += beat < .35F ? -4 * smooth(0, .35F, beat) : -4 * (1 - smooth(.35F, 1, beat));
                pose.hold = 1;
            }
            if (move == Move.BROOD && t < w) pose.jaw += Mth.sin(t * 1.7F) * .08F * open; // the retch working in its throat
        }
        float time = dragon.tickCount + partial;
        if (!s.has(SealView.AIRBORNE)) {
            // Breathing on the ground: the chest rises and falls, the head with it.
            pose.lift += Mth.sin(time * .09F) * .12F;
            pose.head += Mth.sin(time * .09F - .6F) * .03F;
        }
        if (s.crash() > 0 || s.has(SealView.STAGGERED)) pose = mix(pose, STUNNED, .9F);
        else if (s.has(SealView.SLUMPED)) pose = mix(pose, SLUMPED, .8F);
        if (s.has(SealView.FALLING)) pose = mix(pose, FALLING, .9F);
        if (s.has(SealView.STAGGERED)) pose.head += Mth.sin((dragon.tickCount + partial) * 1.3F) * .12F;
        if (view.stage() == EndBattle.FALL) {
            // Lying where it fell; then the head comes up off the ground and the chest heaves with each laugh
            // (EndGeometry.LAUGH, the same ticks as the sound).
            float laughing = EndClientState.age(partial) - EndGeometry.LAUGH_AT;
            pose = mix(pose, PROPPED, smooth(-6, 30, laughing));
            float heave = EndGeometry.laugh(laughing);
            pose.lift += .5F * heave; pose.pitch += 6 * heave; pose.head -= .3F * heave; pose.neck -= 1.4F * heave;
            pose.jaw = Math.min(1, pose.jaw + .6F * heave);
        }
        return pose;
    }
}
