package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.conjure.ConjureGeometry;
import com.jayptucker.heroesevolved.conjure.ConjureMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * The gestures of coats and conjured armour, in third person ({@link #third}, from {@code PowerArmPoses}) and first
 * person ({@link #first}, from {@code FirstPersonArmGeometry}). {@code x} negative raises an arm ahead; a positive second number brings the hand in. The timing is
 * {@link ConjureMotion}'s, which bends the body under these arms.
 *
 * <p>A coat: the tool raised across the chest, point up toward the off shoulder, and the free palm stroked along it from
 * grip to tip, finishing as the coat closes. Mail: the arms crossed over the chest, then flung down and out as the first
 * plate is called up, held open while the plates climb, then let fall.</p>
 */
public final class ConjurePoses {
    private ConjurePoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case CRYO_COAT, FIRE_COAT, ELECTRO_COAT, EARTH_COAT, CRYO_MAIL, EARTH_MAIL -> true;
            default -> false;
        };
    }

    /** The coat gestures, whose main hand keeps holding the tool in first person ({@code FirstPersonArmEvents}). */
    public static boolean holdsTool(ArmPose pose) { return pose != null && coat(pose); }

    /**
     * First person, the tool hand of a coat: the tool stays where vanilla holds it (its arm transform, then its own
     * first-person display), lifted a little toward the middle of the view while the free palm runs along it, and back
     * exactly to vanilla's place by the end, so nothing jumps when vanilla takes it over again.
     */
    public static float toolLift(float age) {
        float lift = move(age, 0, ConjureMotion.RAISED, Ease.SMOOTH), ease = move(age, ConjureMotion.EASING, ConjureMotion.EASED, Ease.SMOOTH);
        return lift * (1 - ease);
    }

    public static void firstTool(PoseStack stack, float side, float age) {
        float up = toolLift(age);
        stack.translate(side * (.56F - TOOL_IN * up), -.52F + TOOL_UP * up, -.72F);
        stack.mulPose(Axis.ZP.rotationDegrees(side * TOOL_TILT * up));
    }

    /** How far the tool is lifted in, up and over (degrees, toward the middle) in first person; the art reads them too. */
    public static final float TOOL_IN = .25F, TOOL_UP = .04F, TOOL_TILT = 18;

    private static boolean coat(ArmPose pose) {
        return pose == ArmPose.CRYO_COAT || pose == ArmPose.FIRE_COAT || pose == ArmPose.ELECTRO_COAT || pose == ArmPose.EARTH_COAT;
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        switch (pose) {
            case CRYO_COAT, FIRE_COAT, ELECTRO_COAT, EARTH_COAT -> coatArms(pose, age, ageInTicks, main, off, inward);
            case CRYO_MAIL, EARTH_MAIL -> mailArms(pose, age, main, off, inward);
            default -> {}
        }
    }

    private static void coatArms(ArmPose pose, float age, float ageInTicks, ModelPart main, ModelPart off, float inward) {
        float lift = move(age, 0, ConjureMotion.RAISED, Ease.SMOOTH), stroke = move(age, ConjureMotion.STROKE, ConjureGeometry.COAT, Ease.SMOOTH);
        float ease = move(age, ConjureMotion.EASING, ConjureMotion.EASED, Ease.SMOOTH);
        float twitch = pose == ArmPose.ELECTRO_COAT ? Mth.sin(ageInTicks * 4.1F) * .03F * (1 - ease) : 0;
        float heavy = pose == ArmPose.EARTH_COAT ? .15F : 0;
        float up = lift * (1 - ease);
        // The tool held up before the chest, rolled so its point leans across toward the off shoulder.
        set(main, -1.55F * up + heavy * up + twitch, inward * .5F * up, -inward * .3F * up);
        // The free palm laid on it at the grip, then run up along it to the tip.
        float reach = up * Mth.lerp(stroke, .7F, 1);
        set(off, Mth.lerp(stroke, -1.45F, -2.25F) * reach + heavy * reach - twitch, -inward * Mth.lerp(stroke, .7F, .3F) * reach,
                inward * .1F * reach);
    }

    private static void mailArms(ArmPose pose, float age, ModelPart main, ModelPart off, float inward) {
        float cross = move(age, 0, ConjureMotion.CROSSED, Ease.SMOOTH), fling = move(age, ConjureMotion.CROSSED, ConjureGeometry.FLASH, Ease.SNAP);
        float fall = move(age, ConjureMotion.RISEN, ConjureMotion.SETTLED, Ease.SMOOTH);
        boolean stone = pose == ArmPose.EARTH_MAIL;
        // Crossed: hands to the opposite shoulders. Flung: down and out (stone drives the fists straight down beside the hips).
        float flungX = stone ? .15F : -.25F, flungZ = (stone ? .45F : 1.05F) * (1 - fall * .75F);
        float x = Mth.lerp(fling, -1.45F * cross, flungX * (1 - fall));
        set(main, x, inward * .85F * cross * (1 - fling), -inward * Mth.lerp(fling, .05F, flungZ));
        set(off, x, -inward * .85F * cross * (1 - fling), inward * Mth.lerp(fling, .05F, flungZ));
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        float tilt = 0, twist = 0;
        if (coat(pose)) {
            float lift = move(age, 0, ConjureMotion.RAISED, Ease.SMOOTH), stroke = move(age, ConjureMotion.STROKE, ConjureGeometry.COAT, Ease.SMOOTH);
            float ease = move(age, ConjureMotion.EASING, ConjureMotion.EASED, Ease.SMOOTH), up = lift * (1 - ease);
            float shiver = pose == ArmPose.ELECTRO_COAT ? Mth.sin(time * 4.1F) * 1.2F * (1 - ease) : 0;
            if (main) {
                // The fist raised at the lower corner and turned over, so the tool stands up from it toward the middle of
                // the view with its flat to the eye (held as in third person, the tool points along the knuckles: with
                // the forearm reaching forward it would hang below the arm, out of sight).
                spread = Mth.lerp(up, .5F, .85F); height = Mth.lerp(up, -.62F, -.4F); depth = -.55F;
                pitch = Mth.lerp(up, -60, -100) + shiver; yaw = 50 * up; tilt = side * 10 * up; twist = 180 * up;
            } else {
                // The free palm comes up from the other corner to the grip and runs up along the tool toward its tip,
                // the shoulder kept below the view.
                spread = Mth.lerp(up, .62F, .1F); height = Mth.lerp(up, -.74F, Mth.lerp(stroke, -.6F, -.4F));
                depth = -.55F; pitch = Mth.lerp(up, -50, Mth.lerp(stroke, -50, -40)) - shiver; yaw = Mth.lerp(stroke, 50, 70) * up;
                roll = side * Mth.lerp(stroke, 20, 0) * up;
            }
        } else {
            float cross = move(age, 0, ConjureMotion.CROSSED, Ease.SMOOTH), fling = move(age, ConjureMotion.CROSSED, ConjureGeometry.FLASH, Ease.SNAP);
            float fall = move(age, ConjureMotion.RISEN, ConjureMotion.SETTLED, Ease.SMOOTH);
            boolean stone = pose == ArmPose.EARTH_MAIL;
            // Crossed before the chest, then flung out past the bottom corners of the view.
            float out = fling * (1 - fall * .6F);
            spread = Mth.lerp(cross, .5F, .04F) + out * (stone ? .32F : .5F);
            height = Mth.lerp(cross, -.7F, -.42F) - out * (stone ? .34F : .22F);
            depth = -.4F; pitch = Mth.lerp(cross, -60, -84) + out * (stone ? 34 : 20);
            yaw = 30 * cross * (1 - fling); roll = side * (12 * cross * (1 - fling) - 30 * out);
        }
        stack.translate(side * spread, height, depth);
        // Tilt: the whole arm leaned in the plane of the screen. Twist: turned about its own length.
        if (tilt != 0) stack.mulPose(Axis.ZP.rotationDegrees(tilt));
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        FirstHand.roll(stack, roll, pitch);
        if (twist != 0) stack.mulPose(Axis.YP.rotationDegrees(twist));
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}
