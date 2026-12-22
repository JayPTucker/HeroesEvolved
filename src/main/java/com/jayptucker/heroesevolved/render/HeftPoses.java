package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.client.CarryVisuals;
import com.jayptucker.heroesevolved.client.HeavyBodies;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * How a body lies on a Heavyweight: folded over a shoulder, astride both, flat across two hands, held out in front, swung
 * by the ankles; and how one turns over in the air and lies where it came down. {@link EntityCarryPoseRenderer} asks
 * this for every body it draws, so there is one place that bends a carried one.
 */
final class HeftPoses {
    private HeftPoses() {}

    /** Bends the entry on top of {@code stack} for {@code body}; false if nobody has hold of it and it hasn't been thrown. */
    static boolean pose(LivingEntity body, PoseStack stack, float partial) {
        if (body.getVehicle() instanceof HeftEntity heft && heft.carrier() != null) { held(body, heft, heft.carrier(), stack, partial); return true; }
        HeavyBodies.Tumble t = HeavyBodies.tumble(body);
        if (t != null && !body.isPassenger()) {
            PoseBracket.open(stack, body, PoseBracket.Kind.LIVING);
            float age = body.level().getGameTime() - t.since() + partial, half = body.getBbHeight() / 2, yaw = (float) Mth.atan2(t.way().x, t.way().z);
            stack.translate(0, half, 0);
            stack.mulPose(Axis.YP.rotation(yaw));
            // Over backwards, feet leading.
            stack.mulPose(Axis.XP.rotation(-age * t.spin()));
            stack.mulPose(Axis.YP.rotation(-yaw));
            stack.translate(0, -half, 0);
            return true;
        }
        float flat = body.isPassenger() ? 0 : HeavyBodies.flat(body, partial);
        if (flat <= .001F) return false;
        PoseBracket.open(stack, body, PoseBracket.Kind.LIVING);
        float yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        stack.translate(0, .12 * flat, body.getBbHeight() * .45 * flat);
        stack.mulPose(Axis.XP.rotationDegrees(-88 * flat));
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        return true;
    }

    private static void held(LivingEntity body, HeftEntity heft, LivingEntity by, PoseStack stack, float partial) {
        float yaw = Mth.rotLerp(partial, by.yBodyRotO, by.yBodyRot), own = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
        Vec3 here = new Vec3(Mth.lerp(partial, body.xOld, body.getX()), Mth.lerp(partial, body.yOld, body.getY()), Mth.lerp(partial, body.zOld, body.getZ()));
        Vec3 at = heft.middle(partial).subtract(here);
        boolean lies = Load.lies(body), mainRight = by.getMainArm() == HumanoidArm.RIGHT, mine = CarryVisuals.isLocalFirstPersonCarrier(by);
        double tall = body.getBbHeight(), hip = CarryGeometry.HIP_HEIGHT * Math.min(1.6, tall / 1.9), up = heft.risen(partial);
        up = up * up * (3 - 2 * up);
        PoseBracket.open(stack, body, PoseBracket.Kind.LIVING);
        stack.translate(at.x, at.y, at.z);
        // Into the carrier's frame: x to their left, y up, z ahead.
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        int seat = heft.seat();
        if (heft.mode() == HeftEntity.SWUNG) {
            // By the ankles, head out.
            stack.mulPose(Axis.YP.rotation((float) -HeavyweightGeometry.whirl(heft.age(partial))));
            stack.mulPose(Axis.XP.rotationDegrees(82));
            stack.translate(0, -tall / 2, 0);
        } else if (seat == HeavyweightGeometry.ARM) {
            // On their own feet, bent over the arm that has theirs.
            stack.translate(0, -.9, 0);
            stack.mulPose(Axis.YP.rotationDegrees(mainRight ? -70 : 70));
            stack.mulPose(Axis.XP.rotationDegrees(24));
        } else if (seat == HeavyweightGeometry.FRONT) {
            // Out in front by the collar, facing whoever is coming.
            stack.mulPose(Axis.XP.rotationDegrees(lies ? -8 : 0));
            stack.translate(0, -tall * (lies ? .58 : .5), 0);
        } else if (seat == HeavyweightGeometry.UNDER) {
            stack.mulPose(Axis.XP.rotationDegrees(90));
            stack.translate(0, -tall / 2, 0);
        } else if (!lies) {
            // Anything on four legs stands on the hands it is held up by.
            stack.mulPose(Axis.YP.rotationDegrees(seat == HeavyweightGeometry.OVER ? 90 : 0));
            stack.translate(0, -tall / 2, 0);
        } else if (seat == HeavyweightGeometry.RIDER) {
            if (mine) stack.translate(0, .1, -.1);
            stack.translate(0, .08 - hip, 0);
        } else if (seat == HeavyweightGeometry.OVER) {
            // Across both hands, on their back.
            stack.mulPose(Axis.ZP.rotationDegrees(-90));
            stack.mulPose(Axis.YP.rotationDegrees(-90));
            stack.translate(0, -tall / 2, 0);
        } else {
            // Folded over the shoulder: head down the back, legs down the front.
            boolean right = (seat == HeavyweightGeometry.MAIN) == mainRight;
            if (mine) stack.translate(right ? -.16 : .16, 0, -.12);
            stack.mulPose(Axis.YP.rotationDegrees((right ? 6 : -6)));
            stack.mulPose(Axis.XP.rotationDegrees((float) Mth.lerp(up, 0, -126)));
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.translate(0, -Mth.lerp(up, tall / 2, hip), 0);
        }
        // Its own renderer turns it by its body's yaw next.
        stack.mulPose(Axis.YP.rotationDegrees(own));
    }
    static boolean held(Entity body) { return body.getVehicle() instanceof HeftEntity heft && heft.held(); }
}
