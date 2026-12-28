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
    /** How little the neck bends when the body turns (0 as the game has it, 1 not at all): while it spins with a chain in its jaws. */
    public float stiff;
    /**
     * How much of it stands on the ground, 0 in the air to 1. The game banks and tilts its Dragon by how far it has turned
     * and climbed lately, which suits one that only ever flies; standing, a quick turn threw this one on its back.
     */
    public float still;
    /**
     * How far the game's own wingbeat is stopped, 0 to 1. That one clock moves far more than the wings: it bobs the whole body by
     * nearly half a block, weaves the neck and tail and snaps the jaw, twice a second, under any pose laid over it. So wherever it
     * stands, or a pose holds its wings, the clock all but stops (mixin/EnderDragonPoseMixin) and the bob and the jaw go
     * (mixin/DragonModelPoseMixin). Only for the Living Seal: whoever else borrows this body sets its clock.
     */
    public float calm;
    /** How fast the wingbeat's clock still runs at {@link #calm} 1: the neck and tail stir about once in five seconds. */
    public static final float CALM_CLOCK = .1F;
    /** How far a turn banks it and a climb tilts it (degrees), in the air and standing. */
    private static final float BANK = 24, TILT = 38, BANK_STILL = 3, TILT_STILL = 6;
    /** {@link #still} for the Living Seal, eased from one to the other as it lands and leaves. */
    private static float standing;
    /** Which Dragon the eases below are for, and the moment they have reached. */
    private static int eased = -1;
    private static float stood;
    /** How far its head is down to speak, and how much it is speaking now (endgame/Greeting), eased as it is drawn. */
    private static float proud, bowed, talking;
    /** The whole model's size about its feet (the change folds it to nothing: EndGeometry.foldScale). */
    public float scale = 1;
    /** How far the tail's tip swings at {@code tail} 1, and how high its curl lifts the tip, in blocks of the model's history. */
    public static final float TAIL_SWING = 34, CURL_RISE = 4.2F;

    private DragonPose() {}
    static DragonPose p() { return new DragonPose(); }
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
    private DragonPose stiff(float v) { stiff = v; return this; }

    /** {@code a} toward {@code b} by {@code k}. */
    private static DragonPose mix(DragonPose a, DragonPose b, float k) {
        DragonPose o = p();
        o.pitch = Mth.lerp(k, a.pitch, b.pitch); o.roll = Mth.lerp(k, a.roll, b.roll); o.lift = Mth.lerp(k, a.lift, b.lift);
        o.head = Mth.lerp(k, a.head, b.head); o.jaw = Mth.lerp(k, a.jaw, b.jaw); o.raise = Mth.lerp(k, a.raise, b.raise);
        o.spread = Mth.lerp(k, a.spread, b.spread); o.sweep = Mth.lerp(k, a.sweep, b.sweep); o.hold = Mth.lerp(k, a.hold, b.hold);
        o.front = Mth.lerp(k, a.front, b.front); o.crouch = Mth.lerp(k, a.crouch, b.crouch); o.neck = Mth.lerp(k, a.neck, b.neck);
        o.tail = Mth.lerp(k, a.tail, b.tail); o.curl = Mth.lerp(k, a.curl, b.curl); o.sway = Mth.lerp(k, a.sway, b.sway); o.throat = Mth.lerp(k, a.throat, b.throat); o.stiff = Mth.lerp(k, a.stiff, b.stiff); o.still = Mth.lerp(k, a.still, b.still);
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
            case RIFTDIVE, SWOOP -> p().wings(.1F, 0, .9F).neck(-3).pitch(10).head(-.2F).tail(0, .5F);
            case BREATH -> p().neck(-3).head(-.4F).jaw(.6F).wings(.2F, .6F, 0);
            case STARFALL -> p().pitch(22).wings(.7F, 1, 0).head(-.6F).jaw(.5F).neck(-3);
            case HARPOON -> p().head(0).neck(1).jaw(1);
            // Up over the middle it draws the whole sky in: reared right back, throat full.
            case UNMAKING -> p().pitch(34).lift(1).wings(.9F, 1, 0).head(-.8F).jaw(1).neck(-5).tail(0, .9F).throat(1);
            // Low, its weight back, the chain in its teeth and its neck wound round to one side.
            case SWEEP -> p().crouch(.9F).pitch(-5).head(.5F).neck(3.5F).jaw(.3F).wings(.35F, .2F, .5F).front(-.2F).tail(-.5F, .4F).sway(10).stiff(.85F);
            // Tips over onto its head, wings coming in.
            case UNDERTOW -> p().pitch(-24).wings(.5F, .2F, .7F).neck(1).head(.2F).front(-.4F).tail(0, .6F);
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
            // Flat out over the top of a pillar, talons down and raking.
            case SWOOP -> p().pitch(-7).front(1).wings(.15F, .5F, .5F).jaw(.7F).head(.3F).neck(1).tail(0, .25F);
            case RIFTDIVE -> p().pitch(-25).wings(0, 0, 1).jaw(.6F).head(.2F);
            case BREATH -> p().head(.25F).jaw(1).neck(-1).wings(.1F, .6F, .2F);
            case STARFALL -> p().pitch(20).wings(.8F, 1, 0).head(-.4F).jaw(.8F).neck(-3);
            case HARPOON -> p().head(.3F).neck(2).jaw(.3F);
            // Nose down at the ground, held there by its wings (they go on beating: hold is 0).
            case UNMAKING -> p().pitch(-22).head(.55F).jaw(1).neck(1.5F).front(.3F).tail(0, .5F).throat(1).stiff(.6F);
            case SWEEP -> p().crouch(.7F).pitch(-7).head(.35F).neck(2.6F).jaw(.15F).wings(.15F, .5F, .4F).front(.2F).tail(.6F, .1F).roll(-7).stiff(.8F);
            case UNDERTOW -> p().pitch(-72).wings(0, 0, 1).neck(0).head(0).front(-.6F).tail(0, .1F).stiff(1);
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
    /** How far the game may tilt the whole of it for its climb, in degrees: less as {@link #still} and {@link #stiff} hold it. */
    public float tilt(float degrees) {
        float most = Mth.lerp(still, TILT, TILT_STILL) * (1 - stiff);
        return Mth.clamp(degrees, -most, most);
    }
    /**
     * The body's past at entry {@code index}, kept within what a body can do of where it is now ({@code spine}, entry 6):
     * its neck and tail trail a turn, and don't wind round it.
     */
    public static void follow(DragonPose pose, int index, double[] at, double[] spine) {
        if (index == 6) return;
        float far = index < 5 ? Mth.lerp(pose.still, 55, 20) * (6 - index) / 6 : index <= 11 ? Mth.lerp(pose.still, BANK, BANK_STILL) / 2 : Mth.lerp(pose.still, 100, 52) * (index - 11) / 12F;
        double rise = Mth.lerp(pose.still, 7, .8);
        at[0] = spine[0] + Mth.clamp(Mth.wrapDegrees(at[0] - spine[0]), -far, far);
        at[1] = Mth.clamp(at[1], spine[1] - rise, spine[1] + rise);
    }
    /** Stunned on the ground: head down, wings sprawled, jaw slack. */
    private static final DragonPose STUNNED = p().head(.7F).neck(5).wings(-.9F, .3F, 0).crouch(1).jaw(.4F).roll(8);
    /** Slumped after a chain, its guard open. */
    private static final DragonPose SLUMPED = p().head(.4F).neck(3).wings(-.5F, 0, .2F).crouch(.5F).jaw(.2F);
    /** Thrown out of the sky. */
    private static final DragonPose FALLING = p().pitch(-30).roll(22).wings(1, .2F, 0).jaw(.7F).head(-.3F);
    /** Where it fell (EndBattle.FALL), the head lifting off the ground to laugh: wings still sprawled, jaw loose. */
    private static final DragonPose PROPPED = p().head(-.2F).neck(-2.5F).crouch(.85F).jaw(.3F).wings(-.65F, .3F, .2F).roll(4).tail(.2F, .25F);
    /**
     * Its head brought down to look at whoever has come, wings half shut, chest low over its claws (endgame/Greeting). Standing,
     * the game bends each length of its neck and its head further down than the last: less than nothing here arches the neck
     * out over them and holds its face up at theirs. (More, and it curls under with its nose in the ground.)
     */
    private static final DragonPose BOWED = p().pitch(-2).head(-.2F).neck(-2.6F).crouch(.35F).jaw(.08F).wings(-.35F, .15F, .35F).front(-.1F).tail(.15F, .3F);
    /** Landed before them, and nothing said yet (the chapter's title hangs before it): reared up over them on its hind legs, wings wide. */
    private static final DragonPose PROUD = p().pitch(17).lift(.9F).head(.1F).neck(-4.2F).jaw(.06F).wings(.75F, 1, 0).front(.55F).tail(0, .6F);
    /** Its wings when it stands and no move or pose says anything of them: brought in, half shut, as it holds them to speak. */
    private static final DragonPose REST = p().wings(-.35F, .1F, .5F);
    /** Folding in on itself (EndBattle.CHANGE): wings wrapped close, neck bowed and tail coiled round the body. */
    private static final DragonPose FOLDED = p().head(.65F).neck(4.5F).crouch(1).wings(-.3F, 0, 1).tail(.95F, 1).sway(16).roll(-3);

    /** The Dragon that stands behind Sylar in the last part of the End, and its pose this frame (entity/client/GhostDragon). */
    private static EnderDragon ghost;
    private static DragonPose ghostly;

    /** At rest it is up over his shoulder with its wings half open and its neck bent down at whoever he faces. */
    private static final DragonPose OVER = p().pitch(16).wings(.55F, .7F, 0).neck(-1.6F).head(.55F).jaw(.12F).front(.35F).tail(0, .35F);

    /**
     * Poses {@code dragon} as the one behind him: {@code t} ticks into {@code blow} (null at rest), {@code ending} ticks into
     * All the Endings or -1. The blow is shown on the server's clock: it lands at {@code blow.windup}.
     */
    public static void ghost(EnderDragon dragon, InheritanceGeometry.Ghost blow, float t, float time, float ending) {
        DragonPose pose = mix(OVER, OVER, 0);
        pose.lift += .35F * Mth.sin(time * .06F);
        pose.head += .06F * Mth.sin(time * .06F - .8F);
        if (blow != null) {
            float w = blow.windup, open = smooth(0, w * .6F, t), hit = smooth(w - 3, w + 1, t), over = hit * (1 - smooth(w + 1, w + 6, t)) * .2F, back = smooth(w + 9, w + 16, t);
            DragonPose up = switch (blow) {
                case CLAW -> p().pitch(38).lift(2).wings(1, 1, 0).neck(-4).head(.3F).jaw(.7F).front(1).tail(0, .7F);
                case TAIL -> p().roll(20).crouch(.4F).wings(.3F, .3F, .5F).tail(-.8F, .2F).sway(10).head(-.1F).jaw(.3F);
                case JAWS -> p().pitch(14).neck(-4.5F).head(-.35F).jaw(.75F).wings(.8F, .5F, .3F).front(.2F).tail(0, .5F);
            }, down = switch (blow) {
                case CLAW -> p().pitch(-20).wings(-.8F, .7F, 0).neck(2.4F).head(.35F).jaw(1).front(1).crouch(.5F).tail(0, .4F);
                case TAIL -> p().roll(-22).crouch(.7F).wings(.1F, .4F, .4F).tail(1, 0).sway(-12).head(.1F).jaw(.6F);
                case JAWS -> p().pitch(-10).neck(2).head(.1F).jaw(t < w + 1 ? 1 : .05F).wings(-.2F, .1F, 1).front(-.4F).tail(0, .1F);
            };
            pose = mix(pose, mix(mix(pose, up, open), down, hit + over), 1 - back);
        } else if (ending >= 0) {
            // It opens itself over the whole island, and draws breath with him.
            float k = smooth(0, 30, ending), full = smooth(0, InheritanceGeometry.ENDINGS, ending);
            pose = mix(pose, p().pitch(30).lift(3).wings(1, 1, 0).neck(-4).head(-.4F).jaw(.4F + .6F * full).front(1).tail(0, .8F), k);
            pose.head += Mth.sin(time * 1.7F) * .03F * full;
        }
        ghost = dragon;
        ghostly = pose;
    }

    /**
     * One of its brood ({@link Riftwing}), drawn on a Dragon that is nobody's: folded as it is spat out and thrown open in the
     * air, tucked in to dive with its jaw coming open as its throat fills, reared back on its wings when it has spat.
     */
    public static void wing(EnderDragon dragon, Riftwing.State state, float since, float time, float climbing, float charge, float dying) {
        DragonPose fly = p().tail(0, .1F).front(-.5F);
        fly.lift += .25F * Mth.sin(time * .16F);
        fly.head += .05F * Mth.sin(time * .11F);
        DragonPose pose = switch (state) {
            case LAUNCH -> mix(p().wings(-.5F, 0, 1).crouch(.8F).head(.3F).neck(2).tail(0, .8F).pitch(40 * (1 - smooth(0, 14, since))), p().wings(.9F, 1, 0).pitch(14).neck(-2).jaw(.8F).tail(0, .2F).front(.6F), smooth(8, 15, since));
            // Tips over with its wings coming in; its neck goes out straight at whoever it is after.
            case DIVE -> mix(fly, p().wings(.15F, .1F, .95F).neck(1.4F).head(-.15F).jaw(charge * charge).front(-.7F).tail(0, 0), smooth(0, 7, since));
            // It has spat: thrown back by it, hanging on its wings, claws out.
            case STALL -> mix(p().wings(.9F, 1, 0).pitch(38).neck(-3).head(.2F).jaw(1).front(1).tail(.1F * Mth.sin(time * .5F), .7F), p().wings(.35F + .45F * Mth.sin(time * .8F), 1, 0).pitch(24).neck(-1).head(.35F).jaw(.25F).front(.6F).tail(.2F * Mth.sin(time * .3F), .5F), smooth(5, 14, since));
            case HOME -> mix(fly, p().neck(1).jaw(.3F).front(-.7F), smooth(0, 8, since));
            default -> fly;
        };
        pose.pitch += climbing * (state == Riftwing.State.STALL ? 0 : 1);
        if (dying > 0) pose = mix(pose, p().wings(-.6F, 0, .7F).roll(130).pitch(-50).neck(3).jaw(.9F).tail(.8F, .9F), Math.min(1, dying * 1.4F));
        ghost = dragon;
        ghostly = pose;
    }
    /**
     * How long since the eases were last moved on, and moves them on to {@code time}. One frame asks for the pose a dozen times, some
     * of them for the start of the tick, and again for a shader pack's shadows. Time that stepped back and forth inside a tick used to
     * count each step forward anew, so what should take a second and a half was over in two frames.
     */
    static float passed(EnderDragon dragon, float time) {
        if (dragon.getId() != eased || time < stood - 20) { eased = dragon.getId(); stood = time; }
        float dt = Mth.clamp(time - stood, 0, 20);
        stood = Math.max(stood, time);
        return dt;
    }
    /** Standing, whatever of its wings no pose holds is folded, where in the air the game beats them. */
    static void rest(DragonPose pose) {
        float hold = Mth.clamp(pose.hold, 0, 1), k = pose.still * (1 - hold);
        pose.raise = Mth.lerp(k, pose.raise, REST.raise);
        pose.spread = Mth.lerp(k, pose.spread, REST.spread);
        pose.sweep = Mth.lerp(k, pose.sweep, REST.sweep);
        pose.hold = hold + k;
        pose.calm = Math.max(pose.still, pose.hold);
    }
    /** The pose for this Dragon now, or null when it isn't the Living Seal (vanilla poses it). */
    public static DragonPose of(EnderDragon dragon, float partial) {
        if (!dragon.level().isClientSide) return null;
        if (dragon == ghost) return ghostly;
        EndView view = EndClientState.view();
        if (!view.dragonFight() || view.dragon() != dragon.getId()) return null;
        if (view.stage() == EndBattle.CHANGE) {
            // The change: from where the laugh left it, coiling in on itself as it shrinks inside the shell.
            float age = EndClientState.age(partial);
            DragonPose folded = mix(PROPPED, FOLDED, EndGeometry.fold(age));
            folded.still = folded.calm = 1;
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
            if (move == Move.SWEEP && t >= w && t < w + strike) {
                // Down along the ground for the first way round; between the two it heaves its head up, and leans the other way.
                float up = SealGeometry.raised(t - w), lean = 1 - 2 * smooth(SealGeometry.SWEEP_TURN + 4, SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_PAUSE - 2, t - w);
                pose.neck = Mth.lerp(up, pose.neck, -2.4F);
                pose.head = Mth.lerp(up, pose.head, .05F);
                pose.pitch = Mth.lerp(up, pose.pitch, 9);
                pose.roll *= lean;
                pose.tail *= lean;
            }
            if (move == Move.UNDERTOW && t >= w + SealGeometry.UNDER_PLUNGE + SealGeometry.UNDER_SINK + 6 && t < w + strike) {
                // Nobody sees it turn over down there: it comes back out the way it went in, then levels off and opens its wings.
                float off = smooth(strike - SealGeometry.UNDER_OUT - 2, strike - 4, t - w);
                pose = mix(p().pitch(74).wings(-.2F, 0, 1).jaw(.9F).head(-.1F).front(.9F).tail(0, 0).stiff(1), p().pitch(8).wings(1, 1, 0).jaw(.3F).tail(0, .3F), off);
            }
            if (move == Move.BROOD && t < w) pose.jaw += Mth.sin(t * 1.7F) * .08F * open; // the retch working in its throat
        }
        float time = dragon.tickCount + partial, down = s.has(SealView.AIRBORNE) && view.stage() != EndBattle.FALL ? 0 : 1, dt = passed(dragon, time);
        standing = down > standing ? Math.min(down, standing + dt / 7) : Math.max(down, standing - dt / 9);
        pose.still = standing;
        if (view.greeting()) {
            bowed = Mth.clamp(bowed + (s.has(SealView.BOWED) ? dt / 32 : -dt / 10), 0, 1);
            talking = Mth.clamp(talking + (s.has(SealView.TALKING) ? dt / 4 : -dt / 5), 0, 1);
            boolean up = !s.has(SealView.AIRBORNE) && !s.has(SealView.BOWED) && (move == null || move == Move.DESCENT);
            proud = Mth.clamp(proud + (up ? dt / 22 : -dt / 34), 0, 1);
            pose = mix(mix(pose, PROUD, proud * proud * (3 - 2 * proud)), BOWED, bowed * bowed * (3 - 2 * bowed));
            pose.still = standing;
            // Words, not a chew: the jaw opens on some of them and barely moves on others, and the head goes with the weight of it.
            float word = Math.max(0, Mth.sin(time * .62F) * .6F + Mth.sin(time * .97F + 1) * .5F) * (.55F + .45F * Mth.sin(time * .13F));
            pose.jaw = Math.min(1, pose.jaw + .38F * talking * word);
            pose.head += talking * (.05F * Mth.sin(time * .17F) - .05F * word);
            pose.neck += talking * .25F * Mth.sin(time * .071F);
            pose.sway += talking * 1.6F * Mth.sin(time * .043F);
        } else proud = bowed = talking = 0;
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
        // (The poses mixed in above know nothing of where it stands.)
        pose.still = standing;
        rest(pose);
        return pose;
    }
}
