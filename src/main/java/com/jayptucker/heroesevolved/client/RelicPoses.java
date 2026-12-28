package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.relic.RelicGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;
import static com.jayptucker.heroesevolved.relic.RelicMotion.*;

/** The arms that use a relic, on {@link com.jayptucker.heroesevolved.relic.RelicMotion}'s beats, in third person and first. What is in them is {@link RelicLayer}'s. */
public final class RelicPoses {
    private RelicPoses() {}

    public static boolean owns(ArmPose pose) { return pose == ArmPose.RELIC_HILT || pose == ArmPose.RELIC_NEEDLE || pose == ArmPose.RELIC_LENS || pose == ArmPose.RELIC_LAMP; }

    static void third(PlayerModel<?> model, ArmPose pose, int id, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        switch (pose) {
            case RELIC_HILT -> {
                // Round behind, to the small of the back, a turn of the wrist, and away from it as if it were hot.
                float there = move(age, -.5F, FOUND, Ease.SMOOTH), turned = Beats.jolt(age, APART_TURNED, 4), away = move(age, LEFT, HILT_TICKS, Ease.SMOOTH);
                set(main, (.62F + .12F * turned) * there * (1 - away), in * .3F * there * (1 - away), in * (.42F - .16F * turned) * there * (1 - away));
                set(off, (-.35F * there - .25F * turned) * (1 - away), 0, -in * (.12F + .5F * turned) * (1 - away));
            }
            case RELIC_NEEDLE -> {
                float read = move(age, -.5F, 4, Ease.SMOOTH), goes = move(age, NEEDLE_SETTLES - 1, GONE, Ease.SNAP), shake = goes * Mth.sin(age * 2.1F) * .025F;
                float[] way = way(id);
                set(main, Mth.lerp(goes, -1.12F * read, way[0]) + shake, Mth.lerp(goes, in * .5F * read, way[1]) + shake, 0);
                // The other hand steadies it, and then is only along for the ride, as the legs are.
                set(off, Mth.lerp(goes, -.95F * read, .75F), -in * .62F * read * (1 - goes), -in * .3F * goes);
                if (goes > 0 && !(level(id) instanceof Entity e && e.onGround())) {
                    float kick = Mth.sin(age * .5F) * .16F;
                    set(model.rightLeg, Mth.lerp(goes, model.rightLeg.xRot, .75F + kick), 0, .05F);
                    set(model.leftLeg, Mth.lerp(goes, model.leftLeg.xRot, .6F - kick), 0, -.05F);
                }
            }
            case RELIC_LENS -> {
                // From the chest, straight up over the head, one hand on each side of it.
                float up = move(age, 0, LAMP_RAISED - 2, Ease.DRIVE), down = move(age, LAMP_RAISED + LAMP_ROUND, LAMP_TICKS, Ease.SMOOTH), high = up * (1 - down);
                float x = Mth.lerp(high, -1.05F * (1 - down), -2.93F), z = in * Mth.lerp(high, 0, .17F);
                set(main, x, in * .4F * (1 - high) * (1 - down), z);
                set(off, x, -in * .4F * (1 - high) * (1 - down), -z);
            }
            case RELIC_LAMP -> {
                // The near hand down behind their hip to it, and off it; the other up from there and straight out, and it stays out.
                float there = move(age, -.5F, RED_TAPPED - 1.5F, Ease.SMOOTH), rap = Beats.jolt(age, RED_TAPPED, 5), away = move(age, RED_TAPPED + 3, RED_TAPPED + 11, Ease.SMOOTH);
                set(off, (.62F - .22F * rap) * there * (1 - away), -in * .2F * there * (1 - away), -in * (.3F + .22F * rap) * there * (1 - away));
                float out = move(age, RED_TAPPED - .5F, RED_OUT, Ease.SNAP), down = move(age, RED_OUT + 11, RED_POSE, Ease.SMOOTH), stiff = Beats.jolt(age, RED_OUT, 6) * .09F;
                set(main, Mth.lerp(out, -.25F * there, -1.5F - stiff) * (1 - down), in * -.42F * out * (1 - down), 0);
            }
            default -> { }
        }
    }

    private static Entity level(int id) { return Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id); }

    /** The way the needle points from {@code id}'s shoulders, as an arm's own turns: down and across, off the way their body faces. */
    private static float[] way(int id) {
        var piece = SetPieceClient.boundTo(Piece.RELIC_NEEDLE, id);
        if (piece == null || !(level(id) instanceof LivingEntity body)) return new float[] {-Mth.HALF_PI, 0};
        Vec3 to = toFriend(piece, body, 1);
        double level = to.horizontalDistance();
        float yaw = Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - body.yBodyRot);
        return new float[] {-Mth.HALF_PI - (float) Mth.atan2(to.y, level), Math.clamp(yaw, -75, 75) * Mth.DEG_TO_RAD};
    }
    /** From {@code body} to whoever it points at: where they are, or were when it began if they are out of sight. */
    public static Vec3 toFriend(SetPieceClient.Active needle, Entity body, float partial) {
        Entity friend = level(needle.seed());
        Vec3 to = (friend == null || friend == body ? needle.target() : friend.getPosition(partial)).subtract(body.getPosition(partial));
        return to.lengthSqr() < 1e-4 ? body.getViewVector(partial) : to.normalize();
    }

    static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        (switch (pose) {
            case RELIC_HILT -> main ? FirstHand.LOW.to(FirstHand.GONE, move(age, -.5F, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, LEFT, HILT_TICKS, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.OPEN.by(.06, -.1, .02), Beats.jolt(age, APART_TURNED, 8));
            case RELIC_NEEDLE -> main ? FirstHand.LOW.to(READ, move(age, -.5F, 4, Ease.SMOOTH)).to(PULLED.by(.006 * Math.sin(age * 2.1), .005 * Math.sin(age * 2.7), 0), move(age, NEEDLE_SETTLES - 1, GONE, Ease.SNAP))
                    : FirstHand.LOW.to(READ.by(.02, -.12, .05).turned(-6, 16), move(age, -.5F, 4, Ease.SMOOTH)).to(FirstHand.GONE, move(age, NEEDLE_SETTLES - 1, GONE, Ease.SNAP));
            // The hand held up in front of all of it, flat; the other goes down out of sight to where the lamp hangs, and comes back.
            case RELIC_LAMP -> main ? FirstHand.LOW.to(STOPS.by(0, .02 * Beats.jolt(age, RED_OUT, 6), -.05 * Beats.jolt(age, RED_OUT, 6)), move(age, RED_TAPPED - .5F, RED_OUT, Ease.SNAP)).to(FirstHand.LOW, move(age, RED_OUT + 11, RED_POSE, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.GONE, move(age, -.5F, RED_TAPPED - 1.5F, Ease.SMOOTH)).to(FirstHand.LOW, move(age, RED_TAPPED + 3, RED_TAPPED + 11, Ease.SMOOTH));
            default -> FirstHand.CHEST.by(0, .06, -.1).to(LIFTS, move(age, 0, LAMP_RAISED - 2, Ease.DRIVE)).to(FirstHand.LOW, move(age, LAMP_RAISED + LAMP_ROUND, RelicGeometry.LAMP_TICKS, Ease.SMOOTH));
        }).apply(stack, side);
    }
    /** The compass held where it can be read, and out ahead, pulling; and the lens over the top of the view, a hand up each side to it. */
    private static final FirstHand READ = new FirstHand(.2F, -.42F, -.5F, -62, 22, 0), PULLED = new FirstHand(.2F, -.34F, -.62F, -84, 10, 0),
            STOPS = new FirstHand(.24F, -.2F, -.62F, -96, 4, 4),
            LIFTS = new FirstHand(.56F, -.24F, -.46F, -30, 2, 12);

    /** From reading it to being pulled along by it, 0 to 1. */
    static float pulls(float age) { return move(age, NEEDLE_SETTLES - 1, GONE, Ease.SNAP); }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}
