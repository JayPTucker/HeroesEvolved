package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.motion.Gestures;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Poses the whole body round a gesture, after vanilla has posed the model ({@code mixin/PlayerModelMixin}):
 *
 * <ol>
 * <li>{@link PowerArmPoses} gives the arms (and some legs) their target, as ever;</li>
 * <li>{@link Blend} carries what was drawn across every change of gesture, so nothing pops;</li>
 * <li>the gesture's {@link BodyPose} bends the torso at the waist, shifts and lowers the hips, plants the feet and keeps
 * the head on the target.</li>
 * </ol>
 *
 * <p>The model is shared by every player with the same arms, so nothing about one player may be kept on it: their state
 * is here, and {@link #before} puts back whatever vanilla doesn't reset itself.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BodyMotion {
    /** How long each kind of change takes, in milliseconds (50 to a tick). */
    static final int STRIKE = 100, HOLD = 150, AMBIENT = 200, REST = 300;

    private static final int LIMBS = 4;

    private static final class State {
        final Blend blend = new Blend();
        final Quaternionf[] turn = new Quaternionf[LIMBS], turnLeft = new Quaternionf[LIMBS];
        final Vector3f[] at = new Vector3f[LIMBS], atLeft = new Vector3f[LIMBS];
        float[] body = new float[BodyPose.SIZE];
        final float[] bodyLeft = new float[BodyPose.SIZE];
        float still = -1;
        BodyPose drawn = BodyPose.NONE;
        /** The shoulders and the ends of the hands as drawn, in model pixels: right, then left. */
        final Vector3f[] shoulder = {new Vector3f(), new Vector3f()}, hand = {new Vector3f(), new Vector3f()};

        State() {
            for (int i = 0; i < LIMBS; i++) {
                turn[i] = new Quaternionf(); turnLeft[i] = new Quaternionf();
                at[i] = new Vector3f(); atLeft[i] = new Vector3f();
            }
        }
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    /** True while a screen draws: the player in an inventory is posed, but never moves the real one's blending. */
    private static boolean screen;

    static { BodyAnchors.drawn(BodyMotion::drawn); }

    private BodyMotion() {}

    /** What a body was last drawn doing. One nobody is drawing (your own, in first person) is worked out instead. */
    private static BodyPose drawn(LivingEntity body) {
        int id = body.getId();
        State state = STATES.get(id);
        if (state != null && state.blend.drawn(ClientArmPoseState.now(id))) return state.drawn;
        return Gestures.settled(body, ClientArmPoseState.get(id), ClientArmPoseState.ageTicks(id));
    }

    /**
     * The shoulder and the end of the hand of an arm exactly as it was last drawn, wherever it points: for an effect that
     * runs along an arm that isn't aimed. Turns of the whole model ({@link #whole}) aren't in it. With no gesture, or for
     * a body nobody is drawing (your own, in first person), it is an arm hanging from the shoulder.
     */
    public static Vec3[] arm(LivingEntity body, float partial, boolean right) {
        State state = STATES.get(body.getId());
        if (state == null || !state.blend.drawn(ClientArmPoseState.now(body.getId()))) {
            Vec3 shoulder = BodyAnchors.shoulder(body, partial, right);
            return new Vec3[]{shoulder, shoulder.subtract(0, .62, 0)};
        }
        int i = right ? 0 : 1;
        return new Vec3[]{world(body, partial, state.shoulder[i]), world(body, partial, state.hand[i])};
    }

    /** A point on a player's model in the world: as LivingEntityRenderer and PlayerRenderer place it. */
    private static Vec3 world(LivingEntity body, float partial, Vector3f at) {
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        double across = -at.x * BodyRig.PIXEL, ahead = -at.z * BodyRig.PIXEL;
        double up = 1.501 * .9375 - at.y * BodyRig.PIXEL - (body.isCrouching() ? .125 : 0);
        return body.getPosition(partial).add(-Math.cos(yaw) * across - Math.sin(yaw) * ahead, up,
                -Math.sin(yaw) * across + Math.cos(yaw) * ahead);
    }

    /** The other way: a place in the world, on the player's model. */
    private static Vector3f model(LivingEntity body, float partial, Vec3 at) {
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        Vec3 d = at.subtract(body.getPosition(partial));
        double across = -Math.cos(yaw) * d.x - Math.sin(yaw) * d.z, ahead = -Math.sin(yaw) * d.x + Math.cos(yaw) * d.z;
        double down = 1.501 * .9375 - d.y - (body.isCrouching() ? .125 : 0);
        return new Vector3f((float) (-across / BodyRig.PIXEL), (float) (down / BodyRig.PIXEL), (float) (-ahead / BodyRig.PIXEL));
    }

    /**
     * Before vanilla poses the model: puts back what it never resets itself. Always, once the model has been bent: an
     * afterimage loads a saved (bent) pose into its model between captures, so the last body posed says nothing about
     * what is on it. Each part's own starting pose is used, since another mod's player model may start elsewhere.
     */
    public static void before(PlayerModel<?> model) {
        LeaningModel leaning = (LeaningModel) model;
        if (!leaning.heroes$bent()) return;
        leaning.heroes$lean(null);
        for (ModelPart part : new ModelPart[]{model.head, model.hat, model.body, model.jacket}) {
            PartPose start = part.getInitialPose();
            part.x = start.x;
            part.z = start.z;
            part.zRot = start.zRot;
        }
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.rightPants, model.leftLeg, model.leftPants})
            leg.x = leg.getInitialPose().x;
    }

    /** Whether this is the model the game draws the body itself with, rather than a copy's. */
    private static boolean draws(PlayerModel<?> model, LivingEntity body) {
        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body) instanceof LivingEntityRenderer<?, ?> renderer
                && renderer.getModel() == model;
    }

    /** After vanilla has posed the model. {@code walking} is how fast the legs swing: 0 standing, 1 running. */
    public static void after(PlayerModel<?> model, LivingEntity body, float walking, float ageInTicks) {
        int id = body.getId();
        ArmPose gesture = ClientArmPoseState.get(id);
        long key = ClientArmPoseState.key(id), source = key * 8192 + PowerArmPoses.ambient(body);
        // Vanilla's own first-person hand calls setupAnim with an age of exactly 0 and resets only the arm's pitch
        // afterwards: anything else we moved would move the hand on screen.
        boolean hand = ageInTicks == 0;
        if (ClientArmPoseState.standsIn(id)) {
            // Somebody else, in this body's place for one drawing: straight into the gesture, and the real one never hears of it.
            PowerArmPoses.apply(model, body, ageInTicks);
            if (gesture == null) return;
            outer(model);
            lean(model, gestured(body, gesture, ClientArmPoseState.ageTicks(id)), main(body));
            return;
        }
        State state = STATES.get(id);
        if (source == 0 && state == null || hand) {
            PowerArmPoses.apply(model, body, ageInTicks);
            return;
        }
        ModelPart[] limbs = {model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        if (screen || !draws(model, body)) {
            // A copy (an afterimage, an echo, the player in an inventory) stands as the body does, with legs of its own
            // swing: it is posed from the body's blending and never changes it.
            PowerArmPoses.apply(model, body, ageInTicks);
            long now = ClientArmPoseState.now(id);
            if (state != null && state.blend.drawn(now)) {
                float left = state.blend.left(now);
                for (int i = 0; left > 0 && i < LIMBS; i++) {
                    Quaternionf turn = new Quaternionf();
                    Vector3f at = new Vector3f();
                    read(limbs[i], turn, at);
                    write(limbs[i], new Quaternionf().slerp(state.turnLeft[i], left).mul(turn), at.fma(left, state.atLeft[i]));
                }
                outer(model);
            }
            lean(model, drawn(body), main(body));
            return;
        }
        if (state == null) {
            // Until now this body was drawn as vanilla poses it, so that is what to carry over.
            prune();
            STATES.put(id, state = new State());
            for (int i = 0; i < LIMBS; i++) read(limbs[i], state.turn[i], state.at[i]);
        }
        PowerArmPoses.apply(model, body, ageInTicks);

        long now = ClientArmPoseState.now(id), seen = state.blend.seen();
        // With no gesture on it, a Redshift's run or a speedster's folds the torso its own way.
        float[] target = (gesture == null ? run(body, Mth.clamp(ageInTicks - body.tickCount, 0, 1)) : gestured(body, gesture, ClientArmPoseState.ageTicks(id))).values();
        Quaternionf[] turn = new Quaternionf[LIMBS];
        Vector3f[] at = new Vector3f[LIMBS];
        for (int i = 0; i < LIMBS; i++) read(limbs[i], turn[i] = new Quaternionf(), at[i] = new Vector3f());
        if (state.blend.changes(source, now, key == 0 ? now : ClientArmPoseState.began(id), length(gesture, source), gesture == null)) {
            boolean stale = state.blend.stale();
            for (int i = 0; i < LIMBS; i++) {
                if (stale) { state.turnLeft[i].identity(); state.atLeft[i].zero(); continue; }
                // The difference, the short way round.
                state.turnLeft[i].set(state.turn[i]).mul(new Quaternionf(turn[i]).conjugate());
                if (state.turnLeft[i].w < 0) state.turnLeft[i].set(-state.turnLeft[i].x, -state.turnLeft[i].y, -state.turnLeft[i].z, -state.turnLeft[i].w);
                state.atLeft[i].set(state.at[i]).sub(at[i]);
            }
            for (int i = 0; i < BodyPose.SIZE; i++) state.bodyLeft[i] = stale ? 0 : state.body[i] - target[i];
        }
        float left = state.blend.left(now);
        for (int i = 0; i < LIMBS; i++) {
            if (left > 0) {
                turn[i] = new Quaternionf().slerp(state.turnLeft[i], left).mul(turn[i]);
                at[i].fma(left, state.atLeft[i]);
                write(limbs[i], turn[i], at[i]);
            }
            state.turn[i].set(turn[i]);
            state.at[i].set(at[i]);
        }
        for (int i = 0; i < BodyPose.SIZE; i++) target[i] += state.bodyLeft[i] * left;
        state.body = target;

        // The legs belong to the movement: the stance comes and goes with it over a few frames, never at once.
        float free = BodyRig.standing(body) ? 1 - Mth.clamp(walking, 0, 1) : 0;
        float passed = seen == 0 ? 1000 : Mth.clamp(now - seen, 0, 100);
        state.still = state.still < 0 ? free : state.still + (free - state.still) * (1 - (float) Math.exp(-passed / 70));
        state.drawn = BodyPose.of(target).grounded(state.still > .995F ? 1 : state.still);
        outer(model);
        lean(model, state.drawn, main(body));
        float partial = Mth.clamp(ageInTicks - body.tickCount, 0, 1);
        Vec3[] fists = com.jayptucker.heroesevolved.client.hole.LastCutClient.fists(body, partial);
        if (fists != null) hold(model, main(body), model(body, partial, fists[0]), model(body, partial, fists[1]), model(body, partial, fists[2]), 1 - left);
        for (int i = 0; i < 2; i++) {
            read(limbs[i], new Quaternionf(), state.shoulder[i]);
            state.hand[i].set(0, 10, 0);
            new Quaternionf().rotationZYX(limbs[i].zRot, limbs[i].yRot, limbs[i].xRot).transform(state.hand[i]).add(state.shoulder[i]);
        }
        if (source == 0 && left <= 0) STATES.remove(id);
    }

    private static int length(ArmPose gesture, long source) {
        if (gesture != null) return Gestures.held(gesture) ? HOLD : STRIKE;
        return source == 0 ? REST : AMBIENT;
    }

    private static float main(LivingEntity body) { return com.jayptucker.heroesevolved.motion.BodyAnchors.rightHanded(body) ? 1 : -1; }

    // ------------------------------------------------------------------
    // Bending the model
    // ------------------------------------------------------------------

    /** The gesture's own body: the other way round for the one Sylar's last cut threw, when the lens is on that side of them. */
    private static BodyPose gestured(LivingEntity body, ArmPose gesture, float age) {
        BodyPose pose = Gestures.body(body, gesture, age);
        return (gesture == ArmPose.END_THROWN || gesture == ArmPose.END_RISE || gesture == ArmPose.END_WOUNDED)
                && com.jayptucker.heroesevolved.client.hole.LastCutClient.mirrored(body) ? pose.mirrored() : pose;
    }

    /**
     * Bends a model by a body pose with nothing else of the gesture system: for bodies that aren't players and pose
     * themselves (story actors, {@code story/actor/ActorMotion}). Call it after the arms and legs are set.
     */
    public static void bend(PlayerModel<?> model, BodyPose pose) { lean(model, pose, 1); }
    /** The same for a body whose main hand is on the side {@code main} says (1 right, -1 left). */
    static void bend(PlayerModel<?> model, BodyPose pose, float main) { outer(model); lean(model, pose, main); }

    private static void lean(PlayerModel<?> model, BodyPose pose, float main) {
        if (pose.none()) return;
        Quaternionf torso = BodyRig.torso(pose, main);
        ModelPart body = model.body;
        Vector3f hips = BodyRig.hips(body.x, body.y, body.z, body.xRot, body.yRot, body.zRot), moved = BodyRig.moved(pose, main);
        ((LeaningModel) model).heroes$lean(new LeaningModel.Lean(torso, hips, moved));
        if (pose.feet() > 0) {
            plant(main > 0 ? model.rightLeg : model.leftLeg, BodyRig.leg(pose, main, true), pose.feet());
            plant(main > 0 ? model.leftLeg : model.rightLeg, BodyRig.leg(pose, main, false), pose.feet());
        }
        move(model.rightLeg, moved);
        move(model.leftLeg, moved);
        bend(body, torso, hips, moved, 1);
        bend(main > 0 ? model.rightArm : model.leftArm, torso, hips, moved, 1 - pose.mainAim());
        bend(main > 0 ? model.leftArm : model.rightArm, torso, hips, moved, 1 - pose.offAim());
        // The chin drops where the player looks, before any of the torso's turn.
        model.head.xRot += pose.nod();
        // An ear toward the shoulder, as the head sits on the neck: before the torso's turn too.
        model.head.zRot -= pose.cock() * main;
        bend(model.head, torso, hips, moved, pose.follow());
        outer(model);
    }

    /** Carries a part round the hips with the torso, and turns it by a share of the torso's turn. */
    private static void bend(ModelPart part, Quaternionf torso, Vector3f hips, Vector3f moved, float share) {
        Vector3f at = BodyRig.carry(torso, hips, new Vector3f(part.x, part.y, part.z)).add(moved);
        Quaternionf turn = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
        if (share > 0) turn = BodyRig.share(torso, share).mul(turn);
        write(part, turn, at);
    }

    /**
     * Both fists closed on something drawn at a place of its own, once the body is bent: {@code lead} is the middle of the
     * main hand's, {@code rear} the other's, {@code ahead} a point further along what they hold (all on the model).
     * {@code weight} eases it in with the gesture. Returns how far the worse of the two is from it, in pixels.
     */
    public static float hold(PlayerModel<?> model, float main, Vector3f lead, Vector3f rear, Vector3f ahead, float weight) {
        Vector3f along = new Vector3f(ahead).sub(lead).normalize();
        ModelPart first = main > 0 ? model.rightArm : model.leftArm, second = main > 0 ? model.leftArm : model.rightArm;
        // (A slim arm's box is centred half a pixel from its pivot, a wide one's a whole one.)
        float centre = ((LeaningModel) model).heroes$slim() ? .5F : 1;
        float miss = Math.max(close(first, lead, along, -main * centre, weight), close(second, rear, along, main * centre, weight));
        outer(model);
        return miss;
    }

    private static float close(ModelPart arm, Vector3f fist, Vector3f along, float centre, float weight) {
        Quaternionf turn = new Quaternionf();
        Vector3f at = new Vector3f();
        read(arm, turn, at);
        com.jayptucker.heroesevolved.motion.Grip.Arm held = com.jayptucker.heroesevolved.motion.Grip.hold(at, fist, along, centre);
        write(arm, turn.slerp(held.turn(), weight), at.lerp(held.at(), weight));
        return held.miss();
    }

    /** Turns a leg toward its foot's spot. */
    private static void plant(ModelPart leg, Quaternionf planted, float weight) {
        Quaternionf turn = new Quaternionf().rotationZYX(leg.zRot, leg.yRot, leg.xRot).slerp(planted, weight);
        write(leg, turn, new Vector3f(leg.x, leg.y, leg.z));
    }

    private static void move(ModelPart part, Vector3f by) { part.x += by.x; part.y += by.y; part.z += by.z; }

    /** The skin's outer layer follows every part: vanilla copied it before we moved anything. */
    private static void outer(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    private static void read(ModelPart part, Quaternionf turn, Vector3f at) {
        turn.rotationZYX(part.zRot, part.yRot, part.xRot);
        at.set(part.x, part.y, part.z);
    }

    private static void write(ModelPart part, Quaternionf turn, Vector3f at) {
        Vector3f angles = BodyRig.angles(turn);
        part.setRotation(angles.x, angles.y, angles.z);
        part.setPos(at.x, at.y, at.z);
    }

    // ------------------------------------------------------------------
    // Turning the whole model (FightingStylePoseRenderer)
    // ------------------------------------------------------------------

    private static final class Whole {
        final Blend blend = new Blend();
        /** Twist, pitch and roll (degrees), then the drop and the shift back (blocks). */
        float[] last = new float[5];
        final float[] left = new float[5];
    }

    private static final Map<Integer, Whole> WHOLE = new HashMap<>();

    /**
     * The whole model's turn for this frame, carried across changes of gesture: {@code target} is twist, pitch and roll
     * in degrees, then the drop and the shift back in blocks (a body leaning out from a wall it runs up keeps its feet on
     * the face). Null when there is nothing to turn. A spin ends where it began, so whole turns
     * left over are dropped and the rest goes the short way round.
     */
    public static float[] whole(LivingEntity body, boolean posed, float[] target) {
        int id = body.getId();
        if (ClientArmPoseState.standsIn(id)) return posed ? target : null;
        Whole whole = WHOLE.get(id);
        if (whole == null) {
            if (!posed) return null;
            WHOLE.put(id, whole = new Whole());
        }
        ArmPose gesture = ClientArmPoseState.get(id);
        long now = ClientArmPoseState.now(id), key = ClientArmPoseState.key(id);
        if (whole.blend.changes(key, now, key == 0 ? now : ClientArmPoseState.began(id), key == 0 ? REST : length(gesture, key), gesture == null))
            for (int i = 0; i < target.length; i++) {
                float gap = whole.last[i] - target[i];
                whole.left[i] = whole.blend.stale() ? 0 : i < 3 ? Mth.wrapDegrees(gap) : gap;
            }
        float left = whole.blend.left(now);
        float[] out = new float[target.length];
        for (int i = 0; i < target.length; i++) out[i] = target[i] + whole.left[i] * left;
        whole.last = out;
        if (!posed && left <= 0) { WHOLE.remove(id); return null; }
        return out;
    }

    private static BodyPose run(LivingEntity body, float partial) { return SpeedRunPose.running(body) ? SpeedRunPose.torso(body, partial) : RedshiftRunPose.torso(body, partial); }

    // ------------------------------------------------------------------

    /** Forgets bodies that are gone, so the map can't grow for a whole session. */
    private static void prune() {
        var level = Minecraft.getInstance().level;
        if (STATES.size() < 32 || level == null) return;
        STATES.keySet().removeIf(id -> level.getEntity(id) == null);
        WHOLE.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) { screen = false; }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void screenBegins(ScreenEvent.Render.Pre event) { screen = true; }

    @SubscribeEvent public static void screenEnds(ScreenEvent.Render.Post event) { screen = false; }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) { STATES.clear(); WHOLE.clear(); }
    }
}
