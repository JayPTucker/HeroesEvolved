package com.jayptucker.heroesevolved.client;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Worn armour, a line a box. A layer method starts with {@link #mesh} (vanilla's parts, each at its own inflation) and adds
 * each detail with {@link #one}, {@link #twin} (both sides of one part) or {@link #pair} (both arms, or both legs). The
 * texture generators read those very lines ({@code tools/armour_boxes.py}), so a box is written down once: keep each call
 * on one line, with plain numbers.
 *
 * <p>Pixels, y down, in the part's own frame (the armor skill, "3D details"). {@code u, v} is the box's corner in a 128x64
 * texture; {@code gx, gy, gz} how much it swells each way.
 */
public final class ArmourBoxes {
    public static final String[] ARMS = {"right_arm", "left_arm"}, LEGS = {"right_leg", "left_leg"};

    private ArmourBoxes() {}

    /** Vanilla's armour mesh with each part at its own inflation and no hat box (its texture is the details' room). */
    public static MeshDefinition mesh(float head, float body, float arms, float legs) {
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(body));
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(head)), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(body)), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(arms)), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(arms)), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(legs)), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(legs)), PartPose.offset(1.9F, 12, 0));
        return mesh;
    }

    /** Where a turned detail hangs, and its turn in degrees. */
    public static PartPose at(float x, float y, float z, float xTurn, float yTurn, float zTurn) {
        return PartPose.offsetAndRotation(x, y, z, (float) Math.toRadians(xTurn), (float) Math.toRadians(yTurn), (float) Math.toRadians(zTurn));
    }

    public static void one(PartDefinition part, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz) {
        one(part, name, u, v, x, y, z, w, h, d, gx, gy, gz, PartPose.ZERO);
    }

    public static void one(PartDefinition part, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz, PartPose pose) {
        part.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(gx, gy, gz)), pose);
    }

    /** The same box turned over to the part's other side. */
    private static void other(PartDefinition part, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz, PartPose pose) {
        part.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).mirror().addBox(-x - w, y, z, w, h, d, new CubeDeformation(gx, gy, gz)),
                PartPose.offsetAndRotation(-pose.x, pose.y, pose.z, pose.xRot, -pose.yRot, -pose.zRot));
    }

    public static void twin(PartDefinition part, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz) {
        twin(part, name, u, v, x, y, z, w, h, d, gx, gy, gz, PartPose.ZERO);
    }

    public static void twin(PartDefinition part, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz, PartPose pose) {
        one(part, name, u, v, x, y, z, w, h, d, gx, gy, gz, pose);
        other(part, name + "_left", u, v, x, y, z, w, h, d, gx, gy, gz, pose);
    }

    public static void pair(PartDefinition[] limbs, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz) {
        pair(limbs, name, u, v, x, y, z, w, h, d, gx, gy, gz, PartPose.ZERO);
    }

    /** The right limb's box, and the same turned over on the left one. */
    public static void pair(PartDefinition[] limbs, String name, int u, int v, float x, float y, float z, float w, float h, float d, float gx, float gy, float gz, PartPose pose) {
        one(limbs[0], name, u, v, x, y, z, w, h, d, gx, gy, gz, pose);
        other(limbs[1], name, u, v, x, y, z, w, h, d, gx, gy, gz, pose);
    }

    public static PartDefinition[] limbs(PartDefinition root, String[] names) { return new PartDefinition[] {root.getChild(names[0]), root.getChild(names[1])}; }

    /** Only the parts {@code slot}'s piece covers, as the armour layer shows them. */
    public static void show(HumanoidModel<?> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> model.head.visible = true;
            case CHEST -> { model.body.visible = true; model.rightArm.visible = true; model.leftArm.visible = true; }
            case LEGS -> { model.body.visible = true; model.rightLeg.visible = true; model.leftLeg.visible = true; }
            default -> { model.rightLeg.visible = true; model.leftLeg.visible = true; }
        }
    }
}
