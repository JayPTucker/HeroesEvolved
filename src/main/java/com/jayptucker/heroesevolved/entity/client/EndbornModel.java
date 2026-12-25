package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.newworld.FeltGeometry;
import com.jayptucker.heroesevolved.newworld.ThroneGeometry;
import com.jayptucker.heroesevolved.reborn.ShipGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * An Endborn's body: an enderman's long bones under somebody's clothes. The torso hinges at the hips and carries the arms
 * and head; elbows and knees bend. Every move is a row of key poses ({@link #act}) on {@link EndbornEntity}'s own clock,
 * so an arm comes through on the tick it hits.
 *
 * <p>{@code tools/generate-endborn-textures.py} reads the {@code box} lines below for where to paint: keep each on one line.</p>
 */
public final class EndbornModel extends HierarchicalModel<EndbornEntity> implements ArmedModel {
    public static final ModelLayerLocation STRIDER = layer("endborn_strider"), HAULER = layer("endborn_hauler"), NAVIGATOR = layer("endborn_navigator");
    private static ModelLayerLocation layer(String name) { return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name), "main"); }

    private final ModelPart root, whole, torso, head, jaw, rightArm, leftArm, rightFore, leftFore, rightLeg, leftLeg, rightShin, leftShin, wheel;
    private final float hip;

    public EndbornModel(ModelPart root) {
        this.root = root;
        whole = root.getChild("whole");
        torso = whole.getChild("torso");
        head = torso.getChild("head");
        jaw = head.getChild("jaw");
        rightArm = torso.getChild("right_arm");
        leftArm = torso.getChild("left_arm");
        rightFore = rightArm.getChild("fore");
        leftFore = leftArm.getChild("fore");
        rightLeg = whole.getChild("right_leg");
        leftLeg = whole.getChild("left_leg");
        rightShin = rightLeg.getChild("shin");
        leftShin = leftLeg.getChild("shin");
        wheel = torso.hasChild("wheel") ? torso.getChild("wheel") : null;
        hip = torso.y;
    }
    @Override public ModelPart root() { return root; }

    // ------------------------------------------------------------------ the boxes

    private static CubeListBuilder box(CubeListBuilder on, String name, int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return on.texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }
    private static CubeListBuilder one(String name, int u, int v, float x, float y, float z, int w, int h, int d, float grow) { return box(CubeListBuilder.create(), name, u, v, x, y, z, w, h, d, grow); }
    /** Three long fingers under a forearm {@code length} long. */
    private static void hand(PartDefinition fore, int u, int v, float length, float wide, int w) {
        fore.addOrReplaceChild("f0", CubeListBuilder.create().texOffs(u, v).addBox(-wide, 0, -.5F, w, 5, 1), PartPose.offsetAndRotation(0, length, 0, 0, 0, .22F));
        fore.addOrReplaceChild("f1", CubeListBuilder.create().texOffs(u, v).addBox(-w / 2F, 0, -1.2F, w, 6, 1), PartPose.offsetAndRotation(0, length, 0, -.14F, 0, 0));
        fore.addOrReplaceChild("f2", CubeListBuilder.create().texOffs(u, v).addBox(wide - w, 0, -.5F, w, 5, 1), PartPose.offsetAndRotation(0, length, 0, 0, 0, -.22F));
    }

    public static LayerDefinition strider() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition whole = mesh.getRoot().addOrReplaceChild("whole", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        CubeListBuilder body = one("s_torso", 0, 16, -4, -12, -2, 8, 12, 4, 0);
        box(body, "s_coat", 24, 16, -4, -12, -2, 8, 14, 4, .45F);
        PartDefinition torso = whole.addOrReplaceChild("torso", body, PartPose.offset(0, -26, 0));
        CubeListBuilder skull = one("s_head", 0, 0, -4, -8, -4, 8, 6, 8, 0);
        box(skull, "s_hair", 32, 0, -4, -8, -4, 8, 6, 8, .35F);
        PartDefinition head = torso.addOrReplaceChild("head", skull, PartPose.offset(0, -12, 0));
        head.addOrReplaceChild("jaw", one("s_jaw", 64, 0, -3.5F, 0, -7.5F, 7, 2, 7, 0), PartPose.offset(0, -2, 3.8F));
        PartDefinition ra = torso.addOrReplaceChild("right_arm", one("s_sleeve_r", 0, 34, -1.5F, -1, -1.5F, 3, 13, 3, .15F), PartPose.offset(-5.4F, -10.6F, 0));
        PartDefinition rf = ra.addOrReplaceChild("fore", one("s_fore", 12, 34, -1, 0, -1, 2, 14, 2, 0), PartPose.offset(0, 11.6F, 0));
        hand(rf, 20, 34, 13.6F, 1.5F, 1);
        PartDefinition la = torso.addOrReplaceChild("left_arm", one("s_sleeve_l", 0, 50, -1.5F, -1, -1.5F, 3, 13, 3, .15F), PartPose.offset(5.4F, -10.6F, 0));
        PartDefinition lf = la.addOrReplaceChild("fore", one("s_fore_l", 12, 50, -1, 0, -1, 2, 14, 2, 0), PartPose.offset(0, 11.6F, 0));
        hand(lf, 20, 34, 13.6F, 1.5F, 1);
        PartDefinition rl = whole.addOrReplaceChild("right_leg", one("s_thigh_r", 48, 34, -1.5F, 0, -1.5F, 3, 13, 3, .2F), PartPose.offset(-2, -26, 0));
        rl.addOrReplaceChild("shin", one("s_shin_r", 60, 34, -1, 0, -1, 2, 13, 2, .1F), PartPose.offset(0, 13, 0));
        PartDefinition ll = whole.addOrReplaceChild("left_leg", one("s_thigh_l", 48, 50, -1.5F, 0, -1.5F, 3, 13, 3, .2F), PartPose.offset(2, -26, 0));
        ll.addOrReplaceChild("shin", one("s_shin_l", 60, 50, -1, 0, -1, 2, 13, 2, .1F), PartPose.offset(0, 13, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition hauler() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition whole = mesh.getRoot().addOrReplaceChild("whole", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        CubeListBuilder body = one("h_torso", 0, 20, -7, -15, -4, 14, 15, 8, 0);
        box(body, "h_vest", 44, 20, -7, -15, -4, 14, 12, 8, .5F);
        box(body, "h_belt", 0, 44, -7, -2, -4, 14, 3, 8, .4F);
        PartDefinition torso = whole.addOrReplaceChild("torso", body, PartPose.offset(0, -23, 0));
        // Hung low between the shoulders.
        CubeListBuilder skull = one("h_head", 0, 0, -4, -7, -6, 8, 6, 8, 0);
        box(skull, "h_cap", 32, 0, -4, -8, -6, 8, 4, 8, .4F);
        PartDefinition head = torso.addOrReplaceChild("head", skull, PartPose.offset(0, -13, -2));
        head.addOrReplaceChild("jaw", one("h_jaw", 64, 0, -3.5F, 0, -7, 7, 2, 7, 0), PartPose.offset(0, -1, 1.4F));
        // The right arm grew.
        PartDefinition ra = torso.addOrReplaceChild("right_arm", one("h_arm_r", 0, 56, -3, -2, -3, 6, 14, 6, 0), PartPose.offset(-9.4F, -12, 0));
        PartDefinition rf = ra.addOrReplaceChild("fore", one("h_fore_r", 24, 56, -3, 0, -3, 6, 14, 6, .35F), PartPose.offset(0, 12, 0));
        hand(rf, 94, 0, 13.6F, 3, 2);
        PartDefinition la = torso.addOrReplaceChild("left_arm", one("h_sleeve_l", 48, 56, -2, -2, -2, 4, 14, 4, .2F), PartPose.offset(8.8F, -12, 0));
        PartDefinition lf = la.addOrReplaceChild("fore", one("h_fore_l", 64, 56, -1.5F, 0, -1.5F, 3, 14, 3, 0), PartPose.offset(0, 12, 0));
        hand(lf, 94, 0, 13.6F, 2, 1);
        PartDefinition rl = whole.addOrReplaceChild("right_leg", one("h_thigh_r", 0, 78, -2.5F, 0, -2.5F, 5, 12, 5, 0), PartPose.offset(-3.6F, -23, 0));
        rl.addOrReplaceChild("shin", one("h_shin_r", 20, 78, -2, 0, -2, 4, 11, 4, .2F), PartPose.offset(0, 12, 0));
        PartDefinition ll = whole.addOrReplaceChild("left_leg", one("h_thigh_l", 40, 78, -2.5F, 0, -2.5F, 5, 12, 5, 0), PartPose.offset(3.6F, -23, 0));
        ll.addOrReplaceChild("shin", one("h_shin_l", 60, 78, -2, 0, -2, 4, 11, 4, .2F), PartPose.offset(0, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** The Navigator: a long officer's coat, a peaked cap, and the ship's wheel grown into her back. */
    public static LayerDefinition navigator() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition whole = mesh.getRoot().addOrReplaceChild("whole", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        CubeListBuilder body = one("n_torso", 0, 16, -4, -13, -2, 8, 13, 4, 0);
        box(body, "n_coat", 24, 16, -4, -13, -2, 8, 13, 4, .5F);
        PartDefinition torso = whole.addOrReplaceChild("torso", body, PartPose.offset(0, -27, 0));
        whole.addOrReplaceChild("skirt", one("n_skirt", 0, 70, -4.5F, 0, -2.5F, 9, 15, 5, .3F), PartPose.offset(0, -27, 0));
        CubeListBuilder skull = one("n_head", 0, 0, -4, -8, -4, 8, 6, 8, 0);
        box(skull, "n_hair", 64, 56, -4, -8, -4, 8, 11, 8, .3F);
        box(skull, "n_cap", 64, 34, -4.5F, -11, -4.5F, 9, 3, 9, .3F);
        box(skull, "n_peak", 64, 46, -4, -8.4F, -7, 8, 1, 3, 0);
        PartDefinition head = torso.addOrReplaceChild("head", skull, PartPose.offset(0, -13, 0));
        head.addOrReplaceChild("jaw", one("n_jaw", 64, 0, -3.5F, 0, -7.5F, 7, 2, 7, 0), PartPose.offset(0, -2, 3.8F));
        PartDefinition ra = torso.addOrReplaceChild("right_arm", one("n_sleeve_r", 0, 34, -1.5F, -1, -1.5F, 3, 13, 3, .25F), PartPose.offset(-5.6F, -11.4F, 0));
        PartDefinition rf = ra.addOrReplaceChild("fore", one("n_fore_r", 12, 34, -1, 0, -1, 2, 15, 2, .15F), PartPose.offset(0, 11.6F, 0));
        hand(rf, 20, 34, 14.6F, 1.6F, 1);
        PartDefinition la = torso.addOrReplaceChild("left_arm", one("n_sleeve_l", 0, 51, -1.5F, -1, -1.5F, 3, 13, 3, .25F), PartPose.offset(5.6F, -11.4F, 0));
        PartDefinition lf = la.addOrReplaceChild("fore", one("n_fore_l", 12, 51, -1, 0, -1, 2, 15, 2, .15F), PartPose.offset(0, 11.6F, 0));
        hand(lf, 20, 34, 14.6F, 1.6F, 1);
        PartDefinition rl = whole.addOrReplaceChild("right_leg", one("n_thigh_r", 28, 34, -1.5F, 0, -1.5F, 3, 14, 3, 0), PartPose.offset(-2, -27, 0));
        rl.addOrReplaceChild("shin", one("n_shin_r", 40, 34, -1.5F, 0, -1.5F, 3, 13, 3, .1F), PartPose.offset(0, 14, 0));
        PartDefinition ll = whole.addOrReplaceChild("left_leg", one("n_thigh_l", 28, 51, -1.5F, 0, -1.5F, 3, 14, 3, 0), PartPose.offset(2, -27, 0));
        ll.addOrReplaceChild("shin", one("n_shin_l", 40, 51, -1.5F, 0, -1.5F, 3, 13, 3, .1F), PartPose.offset(0, 14, 0));
        // The wheel: a hub, eight spokes run out into handles, and a rim with two of its eight parts broken away.
        PartDefinition wheel = torso.addOrReplaceChild("wheel", one("n_hub", 80, 16, -1.5F, -1.5F, -1, 3, 3, 2, 0), PartPose.offset(0, -10, 4.2F));
        for (int i = 0; i < 8; i++) {
            float a = Mth.TWO_PI * i / 8;
            int length = i == 3 ? 7 : 12;
            wheel.addOrReplaceChild("spoke" + i, CubeListBuilder.create().texOffs(100, 16).addBox(-.5F, 1, -.5F, 1, length, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, a));
            if (i == 2 || i == 3) continue;
            PartDefinition arm = wheel.addOrReplaceChild("rim" + i, CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, a + Mth.TWO_PI / 16));
            arm.addOrReplaceChild("bar", CubeListBuilder.create().texOffs(80, 22).addBox(-3.8F, -.8F, -.8F, 7, 2, 1, new CubeDeformation(.15F)), PartPose.offset(.3F, 8.2F, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    // ------------------------------------------------------------------ the poses

    /**
     * A pose: angles in radians, {@code drop} in pixels. Torso and head turn on x (down), y (side) and z (tilt). LEAN tips the
     * whole body from its feet; KNEES turns them out, for legs held out in front (SPREAD opens legs that stand).
     */
    private static final int TX = 0, TY = 1, TZ = 2, HX = 3, HZ = 4, RX = 5, RY = 6, RZ = 7, RF = 8, LX = 9, LY = 10, LZ = 11, LF = 12, RL = 13, RK = 14, LL = 15, LK = 16, JAW = 17, DROP = 18, SPREAD = 19, LEAN = 20, KNEES = 21, SIZE = 22;
    private static float[] p(double... v) { float[] f = new float[SIZE]; for (int i = 0; i < v.length; i++) f[i] = (float) v[i]; return f; }

    // Named still poses, in the order above.
    private static final float[] HANG = p(.08, 0, 0, 0, 0, .05, 0, .09, -.12, .05, 0, -.09, -.12, 0, 0, 0, 0, 0, 0, .03),
            LURK = p(.75, .15, 0, .35, .1, -.35, .2, -.3, -1.7, -.2, -.3, .35, -1.9, -1.15, 1.5, -.85, 1.35, 0, 8.5, .1),
            RAKE_BACK = p(-.22, -.3, 0, .1, 0, -2.75, 0, .55, -.5, -2.5, 0, -.65, -.7, .35, .15, -.35, .3, .5, 1.2, .1),
            RAKE_OUT = p(.62, .35, 0, -.35, 0, -.55, -.5, -.25, -.1, -.35, .55, .2, -.1, -.75, .6, .55, .3, .9, 3.2, .1),
            DRAWN_IN = p(.35, 0, 0, .5, 0, -1.15, -.75, .1, -1.75, -1.05, .75, -.1, -1.85, -.35, .6, -.25, .5, 0, 2.2, 0),
            REEL_A = p(-.38, .25, .18, -.4, .35, -.35, 0, 1.05, -.6, .3, 0, -.75, -.35, .3, .35, -.5, .75, .7, 2.5, .15),
            REEL_B = p(-.12, -.2, -.22, .15, -.3, .25, 0, .7, -.4, -.45, 0, -1.1, -.7, -.35, .6, .3, .3, .35, 2.5, .15),
            STOOP = p(1.05, 0, 0, -.35, 0, -1.0, .15, .1, -.2, -1.0, -.15, -.1, -.2, -.95, 1.25, -.85, 1.15, 0, 6.5, .12),
            CARRY = p(.1, 0, 0, .05, 0, -1.25, -.25, -.05, -.55, -1.25, .25, .05, -.55, .12, 0, -.12, 0, 0, .6, .05),
            OVERHEAD = p(-.28, 0, 0, -.25, 0, -2.85, .1, .05, -.35, -2.85, -.1, -.05, -.35, .35, .2, -.4, .35, .7, 1.4, .08),
            HURLED = p(.6, 0, 0, -.35, 0, -.7, -.15, .05, -.05, -.7, .15, -.05, -.05, -.7, .55, .5, .35, .6, 3, .08),
            FISTS_DOWN = p(.85, 0, 0, -.3, 0, -.6, -.2, .1, -.05, -.6, .2, -.1, -.05, -.85, 1.1, -.55, .85, .4, 5.5, .15),
            POINT = p(-.04, -.55, 0, 0, 0, -1.55, .5, 0, 0, .35, 0, -.5, -.7, .25, .1, -.25, .2, 0, .8, .08),
            POINT_CAST = p(.3, .1, 0, -.15, 0, -1.1, -.1, .1, 0, .6, 0, -.55, -.4, -.5, .45, .35, .2, .5, 2.4, .08),
            REACH_UP = p(-.18, 0, 0, -.5, 0, -2.75, 0, .5, -.25, -2.75, 0, -.5, -.25, .1, 0, -.1, 0, .3, 0, .06),
            DRAG_DOWN = p(.5, 0, 0, -.1, 0, -.75, 0, .35, -1.0, -.75, 0, -.35, -1.0, -.45, .7, -.35, .6, .6, 3.5, .1),
            HELM = p(-.1, 0, 0, -.12, 0, -.75, 0, 1.15, -.25, -.75, 0, -1.15, -.25, .06, 0, -.06, 0, .15, 0, .05),
            NORTH_FALLS = p(.7, 0, 0, -.2, 0, -.45, 0, .6, -.1, -.45, 0, -.6, -.1, -.8, 1.05, -.6, .85, .9, 5, .14),
            SPENT = p(.95, 0, 0, .35, 0, -.75, 0, .12, -.3, -.75, 0, -.12, -.3, -.5, .85, -.4, .75, .35, 3.8, .12),
            KNEEL = p(.42, 0, 0, .3, 0, -.85, -.35, .1, -1.15, -.85, .35, -.1, -1.15, -.35, 1.75, -.35, 1.75, .25, 15, .1),
            // Tall, arms straight down, its head a little to one side. And both hands up by the shoulders, open, elbows in.
            TALL = p(-.05, 0, 0, .12, .2, .02, 0, .04, -.04, .02, 0, -.04, -.04, 0, 0, 0, 0, 0, 0, .01),
            HANDS_UP = p(.06, .05, 0, .1, .07, -.7, .2, .32, -1.95, -.66, -.24, -.34, -2.0, .04, .06, -.04, .1, 0, .6, .04),
            // On the ground, its knees up by its chin and its arms round them.
            SITTING = p(.42, 0, 0, .1, 0, -1.02, -.38, .92, -1.76, -1.03, .35, -.9, -1.92, -2.3, 1.72, -2.22, 1.62, 0, 23.4, .1),
            // Both hands pushed flat into something at the height of its chest, then drawn wide, and held there.
            INTO = p(.24, 0, 0, -.1, 0, -1.5, .12, 0, -.2, -1.5, -.12, 0, -.2, -.3, .3, .25, .1, 0, .8, .06),
            DRAWN = p(.1, 0, 0, -.28, 0, -1.42, .3, 1.02, -.35, -1.42, -.3, -1.02, -.35, -.38, .42, .3, .2, .15, 1.6, .12),
            // Somebody held against its chest, one arm under the knees and one behind the back.
            CRADLES = p(-.04, .1, 0, .3, .12, -.72, -.4, 0, -1.02, -.66, .52, 0, -1.12, .06, .05, -.06, .08, 0, .7, .06),
            GLASS = p(.2, 0, 0, .15, 0, -1.25, .1, .1, -.45, -1.25, -.1, -.1, -.45, -.15, .2, .1, .15, 0, .6, .05),
            // Hands behind her, closed on the rim of the wheel in her back. And one of them lifted off it, pointing without looking.
            AT_WHEEL = p(.1, 0, 0, .16, 0, .78, 0, .62, -1.35, .78, 0, -.62, -1.35, .05, .04, -.05, .06, 0, .3, .04),
            ONE_HAND = p(.06, .06, -.04, .1, .08, .78, 0, .62, -1.35, -.5, 0, -1.5, -.18, .05, .04, -.05, .06, 0, .3, .04),
            // Running for its life, legs apart (stride()): one arm held in against its side, the other going.
            RUNNING = p(.1, 0, 0, -.12, 0, -.35, .1, .22, -1.5, .1, 0, -.3, -1.15, 0, 0, 0, 0, .35, 0, 0, .17),
            // Its heels out in front of it and its arms anywhere; down on one knee, a hand on the floor; its head and that hand up; that
            // arm flung back the way it came; and leaning in, the hand held out.
            SKIDS = p(.38, .18, 0, -.2, 0, -.62, .45, .76, -1.21, 1.23, .09, -1.52, -1.58, -.5, .02, .15, 1, .5, 5.6, 0, -.2),
            BENT = p(.78, .1, 0, .25, 0, -.28, 0, .1, -1.44, -.17, 0, -.86, -2.4, .12, 1.5, -1.5, 1.5, .4, 12.6),
            SIR = p(.28, -.1, 0, -.05, 0, -.43, .14, 0, -2.11, -.6, .37, -.75, -1.75, .12, 1.5, -1.5, 1.5, 0, 12.6),
            BACK_THERE = p(.2, -.5, 0, -.05, 0, 1.46, -.14, 1.32, -.05, -1.04, .66, -.39, -1.03, .12, 1.5, -1.5, 1.5, 0, 12.6),
            HERE = p(.55, .12, 0, -.1, 0, -1.25, .27, 1.26, -1.03, -.38, .11, -.79, -2.14, .12, 1.5, -1.5, 1.5, 0, 12.6),
            // In the seat (ThroneGeometry.KING; the arms lie along its arms, solved against the ship's own drawing): at rest, and leaning out of it.
            ENTHRONED = p(-.08, 0, 0, .06, 0, -.92, -.01, .95, -.44, -.8, 0, -.95, -.64, -1.4, 1.3, -1.33, 1.02, 0, 10.9, 0, 0, .2),
            LEANS_OUT = p(.34, .1, 0, -.05, 0, -.97, .18, 1.62, -.69, -.5, -.16, -1.55, -1.07, -1.4, 1.3, -1.33, 1.02, 0, 10.9, 0, 0, .2),
            // A jolt through one that stands: up on its toes, its shoulders back, its arms come away from its sides with the hands open.
            JOLTED = p(-.16, 0, 0, .04, .16, -.2, 0, .3, -.62, -.2, 0, -.3, -.62, .05, 0, -.05, 0, .3, -.5, .02);

    /** The pose {@code t} ticks into a list of (tick, pose): eased between each. */
    private static float[] keys(float t, Object... row) {
        float at = ((Number) row[0]).floatValue();
        float[] pose = (float[]) row[1];
        if (t <= at) return pose.clone();
        for (int i = 2; i < row.length; i += 2) {
            float next = ((Number) row[i]).floatValue();
            if (t <= next) return mix(pose, (float[]) row[i + 1], smooth((t - at) / Math.max(.001F, next - at)));
            at = next;
            pose = (float[]) row[i + 1];
        }
        return pose.clone();
    }
    private static float smooth(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
    private static float[] mix(float[] a, float[] b, float k) { float[] m = new float[SIZE]; for (int i = 0; i < SIZE; i++) m[i] = Mth.lerp(k, a[i], b[i]); return m; }

    /** What its body does {@code t} ticks into {@code act}. */
    private static float[] act(EndbornEntity e, Act act, float t, float age) {
        return switch (act) {
            case NONE -> null;
            case LURK -> { float[] m = LURK.clone(); m[TX] += Mth.sin(age * .05F) * .02F; m[HZ] += Mth.sin(age * .031F) * .06F; yield m; }
            case RAKE -> keys(t, 0, HANG, EndbornEntity.RAKE_LANDS - 3, RAKE_BACK, EndbornEntity.RAKE_LANDS, RAKE_OUT, EndbornEntity.RAKE_LANDS + 3, RAKE_OUT, EndbornEntity.RAKE_LANDS + 9, HANG);
            case FOLD -> keys(t, 0, HANG, EndbornEntity.FOLD_AT * .7F, DRAWN_IN, 200, DRAWN_IN);
            case REEL -> { float k = Mth.sin(t * .28F) * .5F + .5F; yield mix(HANG, mix(REEL_A, REEL_B, k), smooth(t / 3)); }
            case LIFT -> keys(t, 0, HANG, 7, STOOP, 10, STOOP, 18, CARRY);
            case HOLD -> { float[] m = CARRY.clone(); m[TZ] += Mth.sin(age * .11F) * .05F; yield m; }
            case THROW -> keys(t, 0, CARRY, EndbornEntity.THROW_LEAVES - 3, OVERHEAD, EndbornEntity.THROW_LEAVES, HURLED, EndbornEntity.THROW_LEAVES + 4, HURLED, EndbornEntity.THROW_LEAVES + 12, HANG);
            case SLAM -> keys(t, 0, HANG, EndbornEntity.SLAM_LANDS - 4, OVERHEAD, EndbornEntity.SLAM_LANDS, FISTS_DOWN, EndbornEntity.SLAM_LANDS + 5, FISTS_DOWN, EndbornEntity.SLAM_LANDS + 12, HANG);
            case BEARING -> keys(t, 0, HANG, 7, POINT, FreighterGeometry.BEARING_STRIKES - 2, POINT, FreighterGeometry.BEARING_STRIKES, POINT_CAST, FreighterGeometry.BEARING_STRIKES + 6, POINT_CAST, FreighterGeometry.BEARING_STRIKES + 14, HANG);
            case DEADFALL -> keys(t, 0, HANG, 9, REACH_UP, FreighterGeometry.DEADFALL_LANDS - 5, REACH_UP, FreighterGeometry.DEADFALL_LANDS - 1, DRAG_DOWN, FreighterGeometry.DEADFALL_LANDS + 5, DRAG_DOWN, FreighterGeometry.DEADFALL_LANDS + 10, HANG);
            case NORTH -> {
                float[] m = keys(t, 0, HANG, 14, HELM, FreighterGeometry.NORTH_STRIKES - 12, HELM, FreighterGeometry.NORTH_STRIKES - 4, OVERHEAD, FreighterGeometry.NORTH_STRIKES, NORTH_FALLS);
                // Her weight goes with the needle until it settles.
                m[TZ] += Mth.sin((float) FreighterGeometry.needleLeft(t)) * .16F;
                yield m;
            }
            case SPENT -> { float[] m = keys(t, 0, NORTH_FALLS, 10, SPENT, 300, SPENT); m[TX] += Mth.sin(age * .22F) * .05F; yield m; }
            case WATCH -> { float[] m = keys(t, 0, HANG, 9, TALL, 400, TALL); m[HZ] += Mth.sin(age * .023F) * .1F; yield m; }
            case HANDS -> {
                // They aren't quite steady; he never lets them down.
                float[] m = HANDS_UP.clone();
                m[RF] += Mth.sin(age * .13F) * .05F; m[LF] += Mth.sin(age * .11F + 1.4F) * .05F;
                m[RX] += Mth.sin(age * .05F) * .04F; m[LX] += Mth.sin(age * .047F + 2) * .04F;
                m[TX] += Mth.sin(age * .06F) * .02F;
                yield m;
            }
            case SIT -> { float[] m = mix(HANG, SITTING, smooth(t / 16)); m[TX] += Mth.sin(age * .045F) * .018F; m[HZ] += Mth.sin(age * .021F) * .05F; yield m; }
            case PART -> {
                float[] m = keys(t, 0, HANG, ShipGeometry.HANDS_IN, INTO, ShipGeometry.PARTS, INTO, ShipGeometry.OPEN, DRAWN, ShipGeometry.STEPS_BACK - 10, DRAWN, ShipGeometry.STEPS_BACK, HANG);
                // It is heavy, and it pulls back.
                float strain = Mth.clamp((t - ShipGeometry.PARTS) / 10, 0, 1) * Mth.clamp((ShipGeometry.STEPS_BACK - 8 - t) / 6, 0, 1);
                m[RZ] += Mth.sin(age * 1.3F) * .03F * strain; m[LZ] += Mth.sin(age * 1.5F + 1) * .03F * strain; m[TX] += Mth.sin(age * .9F) * .012F * strain;
                yield m;
            }
            case CRADLE -> { float[] m = keys(t, 0, HANG, 9, GLASS, 15, GLASS, 27, CRADLES); m[TZ] += Mth.sin(age * .05F) * .015F; yield m; }
            case HELD -> { float[] m = AT_WHEEL.clone(); m[HZ] += Mth.sin(age * .03F) * .05F; m[TX] += Mth.sin(age * .05F) * .015F; yield m; }
            case WHEEL -> {
                float[] m = keys(t, 0, AT_WHEEL, ShipGeometry.LIFTS_HAND, AT_WHEEL, ShipGeometry.LIFTS_HAND + 14, ONE_HAND, ShipGeometry.TAKES + 16, ONE_HAND, ShipGeometry.TAKES + 34, AT_WHEEL,
                        ShipGeometry.LETS_GO - 4, AT_WHEEL, ShipGeometry.LETS_GO + 9, HANG, 2_000, HANG);
                m[HZ] += Mth.sin(age * .03F) * .05F;
                yield m;
            }
            case RUNS_IN -> runsIn(t, age);
            case ENTHRONED -> enthroned(t, age);
            case FEELS -> e.kind() == Kind.FIRST ? knows(t, age) : feels(t, age);
            case DYING -> { float[] m = keys(t, 0, REEL_A, 10, REEL_B, 24, KNEEL, 400, KNEEL); m[TZ] += Mth.sin(age * 1.7F) * .02F * Mth.clamp(t / 60, 0, 1); yield m; }
        };
    }

    /** One leg through a stride, {thigh, knee}: it lands ahead at 0, is under it at .18, leaves the floor behind at .36, and folds and comes through. */
    private static final float[][] THIGH = {{0, -.78F}, {.18F, -.18F}, {.36F, .52F}, {.52F, .3F}, {.72F, -.72F}, {.88F, -1.02F}},
            KNEE = {{0, .3F}, {.18F, .34F}, {.36F, .42F}, {.52F, 1.45F}, {.72F, 1.55F}, {.88F, .62F}};
    /** Smoothly round a ring of (place, value) keys, {@code u} of the way round. */
    private static float round(float[][] ring, float u) {
        u = Mth.positiveModulo(u, 1);
        int n = ring.length, i = 0;
        while (i + 1 < n && ring[i + 1][0] <= u) i++;
        float[] a = ring[i], b = ring[(i + 1) % n], before = ring[(i + n - 1) % n], after = ring[(i + 2) % n];
        float at = a[0], to = i + 1 < n ? b[0] : 1, from = i > 0 ? before[0] : before[0] - 1, on = after[0] + (i + 2 < n ? 0 : 1), wide = to - at, k = (u - at) / wide;
        float in = (b[1] - before[1]) / (to - from) * wide, out = (after[1] - a[1]) / (on - at) * wide, k2 = k * k, k3 = k2 * k;
        return (2 * k3 - 3 * k2 + 1) * a[1] + (k3 - 2 * k2 + k) * in + (3 * k2 - 2 * k3) * b[1] + (k3 - k2) * out;
    }

    /** With news for the First ({@link ThroneGeometry}, whose ticks these are): in at a dead run, heels out, down on one knee, and it gets the words out between breaths. */
    private static float[] runsIn(float t, float age) {
        // Its feet by how far it has come, so they stay where they land.
        float u = (float) (ThroneGeometry.run(t) / ThroneGeometry.STRIDE), swing = Mth.cos(u * Mth.TWO_PI);
        float[] run = RUNNING.clone();
        run[RL] = round(THIGH, u); run[RK] = round(KNEE, u);
        run[LL] = round(THIGH, u + .5F); run[LK] = round(KNEE, u + .5F);
        run[DROP] = 1.3F - 1.3F * Mth.cos(Mth.TWO_PI * (2 * u - .28F));
        run[TY] = -.2F * swing; run[TZ] = .05F * Mth.sin(u * Mth.TWO_PI);
        run[RX] += .4F * swing; run[RF] -= .15F * swing;
        run[LX] -= .95F * swing; run[LF] += .35F * swing;
        float[] m = t < ThroneGeometry.BRAKES ? run : keys(t, ThroneGeometry.BRAKES, run, ThroneGeometry.BRAKES + 4, SKIDS, ThroneGeometry.STOPS - 2, SKIDS, ThroneGeometry.KNEELS, BENT,
                ThroneGeometry.SAYS - 4, BENT, ThroneGeometry.SAYS + 1, SIR, ThroneGeometry.SAYS + 11, SIR, ThroneGeometry.SAYS + 16, BACK_THERE, ThroneGeometry.SAYS + 35, BACK_THERE,
                ThroneGeometry.SAYS + 42, HERE, 2_000, HERE);
        // Out of breath: quick and all of it at first, and it never quite gets it back.
        float out = Mth.clamp((t - ThroneGeometry.STOPS) / 6, 0, 1), blown = out * Mth.clamp(1.25F - (t - ThroneGeometry.STOPS) / 110, .45F, 1), breath = Mth.sin(age * .62F);
        m[TX] += breath * .075F * blown; m[HX] -= breath * .05F * blown;
        m[RX] += breath * .04F * blown; m[LX] -= breath * .05F * blown;
        m[TZ] += Mth.sin(age * .17F) * .03F * out;
        m[JAW] = Math.max(Math.max(m[JAW], ThroneGeometry.mouth(ThroneGeometry.RUNNER_LINE, t - ThroneGeometry.SAYS)), (.22F - .16F * breath) * blown);
        return m;
    }

    /** The First where it sits, hearing them out and then answering: nothing moves but its head, and then all of it leans out at them. */
    private static float[] enthroned(float t, float age) {
        float said = t - ThroneGeometry.ANSWERS;
        // The first two words cost it nothing. It comes forward on the rest.
        float[] m = keys(said, 9, ENTHRONED, 30, LEANS_OUT, 2_000, LEANS_OUT);
        float still = 1 - Mth.clamp((said - 9) / 20, 0, 1);
        m[TX] += Mth.sin(age * .055F) * .014F;
        m[HZ] += .16F * still * smooth((t - ThroneGeometry.SHOT_B) / 30);
        // Its head comes up as they say it, and drives each part of what it says.
        m[HX] += .1F * still - .16F * smooth((t - ThroneGeometry.SAYS - 12) / 14) * still;
        m[HX] += .09F * bump(said, 0, 9) + .07F * bump(said, 15, 27) + .1F * bump(said, 38, 54);
        m[HZ] += .1F * bump(said, 14, 40);
        m[JAW] = ThroneGeometry.mouth(ThroneGeometry.KING_LINE, said);
        return m;
    }
    /** The First as it feels one of them wake ({@link FeltGeometry}): it doesn't look up for that. It looks up when it has something to say about it. */
    private static float[] knows(float t, float age) {
        float up = smooth((t - FeltGeometry.LOOKS) / 12), says = t - FeltGeometry.KNOWS;
        float[] m = mix(ENTHRONED, LEANS_OUT, .45F * smooth((says + 4) / 16));
        m[TX] += Mth.sin(age * .055F) * .014F + .1F * (1 - up);
        // Its chin on its chest, and a small hard nod with each half of it.
        m[HX] += .2F * (1 - up) + .1F * bump(t - FeltGeometry.SAYS, 0, 12) + .1F * bump(says, 0, 16);
        m[HZ] += .1F * (1 - up) - .07F * up;
        m[JAW] = Math.max(ThroneGeometry.mouth(FeltGeometry.LATE, t - FeltGeometry.SAYS), ThroneGeometry.mouth(FeltGeometry.KNOWS_LINE, says));
        return m;
    }
    /** Those who stand along the hall: still as posts, and then it goes through all of them at once and never quite lets go. */
    private static float[] feels(float t, float age) {
        float since = t - FeltGeometry.FEELS, left = since < 0 ? 0 : smooth(since / 2.5F) * (.3F + .7F * (float) Math.exp(-Math.max(0, since - 3) / 7));
        float[] m = mix(TALL, JOLTED, left);
        m[HZ] += Mth.sin(age * .023F) * .06F;
        m[RF] += Mth.sin(age * 1.9F) * .03F * left; m[LF] += Mth.sin(age * 1.7F + 1) * .03F * left;
        return m;
    }
    /** Up from 0 and back over {@code from} to {@code to}. */
    private static float bump(float t, float from, float to) { return Mth.sin(Mth.clamp((t - from) / (to - from), 0, 1) * Mth.PI); }

    /** Winding up a power it was given, letting it go, or with the power gone out of it: as an illager's arms do (mixin/IllagerCastPoseMixin). */
    private static void gifted(EndbornEntity e, float[] m, float age) {
        ClientGifted.State s = ClientGifted.get(e);
        if (s == null) return;
        float partial = age - e.tickCount;
        float[] to;
        float k;
        if (s.dampened() || s.staggered() && !s.casting()) { to = SPENT; k = s.dampened() ? .5F : .8F; }
        else if (s.casting()) { to = cast(s.pose(), false); k = smooth(s.castProgress(0, partial) * 2); }
        else {
            float since = s.sinceRelease(partial);
            if (since >= 14 || s.releasedPose() == 0) return;
            to = since < 4 ? mix(cast(s.releasedPose(), false), cast(s.releasedPose(), true), smooth(since / 4)) : cast(s.releasedPose(), true);
            k = since < 4 ? 1 : 1 - (since - 4) / 10;
        }
        for (int i = 0; i < SIZE; i++) m[i] = Mth.lerp(k, m[i], to[i]);
    }
    private static float[] cast(int pose, boolean released) {
        return switch (MobMoves.Pose.values()[Math.clamp(pose, 0, MobMoves.Pose.values().length - 1)]) {
            case POINT -> released ? POINT_CAST : POINT;
            case SLAM -> released ? FISTS_DOWN : OVERHEAD;
            default -> released ? HURLED : REACH_UP;
        };
    }

    private float held;
    @Override public void prepareMobModel(EndbornEntity e, float limb, float amount, float partial) { held = e.actTicks(partial); }

    @Override public void setupAnim(EndbornEntity e, float limb, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(1, amount);
        boolean heavy = e.kind() == Kind.HAULER;
        // Walking: long unhurried strides with a real knee, arms trailing, the torso rocking over each step (a Hauler's more).
        float stride = heavy ? .55F : .42F, step = limb * stride, reach = (heavy ? .55F : .75F) * amount;
        float[] m = HANG.clone();
        if (heavy) { m[TX] += .32F; m[HX] -= .25F; }
        m[RL] += Mth.cos(step) * reach;
        m[LL] -= Mth.cos(step) * reach;
        m[RK] += Math.max(0, Mth.sin(step)) * 1.1F * amount;
        m[LK] += Math.max(0, -Mth.sin(step)) * 1.1F * amount;
        m[RX] += -Mth.cos(step - .5F) * .5F * amount;
        m[LX] += Mth.cos(step - .5F) * .5F * amount;
        m[RF] -= .25F * amount; m[LF] -= .25F * amount;
        m[TX] += (heavy ? .08F : .16F) * amount;
        m[TZ] += Mth.sin(step) * (heavy ? .1F : .035F) * amount;
        m[TY] += Mth.cos(step) * .1F * amount;
        m[DROP] += Math.abs(Mth.cos(step)) * (heavy ? 1.4F : .9F) * amount;
        // Standing, it sways and its fingers never quite stop: neither half is at rest.
        float still = 1 - amount;
        m[TX] += Mth.sin(age * .06F) * .025F * still;
        m[RX] += Mth.sin(age * .07F) * .05F * still; m[LX] += Mth.sin(age * .061F + 2) * .05F * still;
        m[HZ] += Mth.sin(age * .043F) * .07F * still;
        if (!e.onGround() && e.getDeltaMovement().y < -.2) { m[RX] -= .8F; m[LX] -= .6F; m[RZ] += .7F; m[LZ] -= .7F; }

        Act act = e.act();
        float[] a = act(e, act, held, age);
        if (a != null) {
            float legs = switch (act) { case HOLD, BEARING -> 1 - amount; default -> 1; };
            float in = act == Act.SPENT || act == Act.THROW || act == Act.HOLD || act == Act.RUNS_IN || act == Act.ENTHRONED || act == Act.FEELS ? 1 : smooth(held / 2.5F);
            if (act == Act.WATCH || act == Act.HANDS || act == Act.CRADLE || act == Act.PART) legs = 1 - amount;
            for (int i = 0; i < SIZE; i++) m[i] = Mth.lerp(i >= RL && i <= LK || i == DROP ? in * legs : in, m[i], a[i]);
        } else if (e.isAggressive() || e.getTarget() != null) m[JAW] += .15F;
        if (a == null) gifted(e, m, age);

        torso.xRot = m[TX]; torso.yRot = m[TY]; torso.zRot = m[TZ];
        // The head keeps looking where it looks, whatever the body under it does.
        head.yRot = Mth.clamp(yaw, -70, 70) * Mth.DEG_TO_RAD - m[TY];
        head.xRot = pitch * Mth.DEG_TO_RAD + m[HX] - m[TX] * .8F;
        head.zRot = m[HZ] - m[TZ] * .6F;
        jaw.xRot = m[JAW] * .6F;
        rightArm.xRot = m[RX]; rightArm.yRot = m[RY]; rightArm.zRot = m[RZ]; rightFore.xRot = m[RF];
        leftArm.xRot = m[LX]; leftArm.yRot = m[LY]; leftArm.zRot = m[LZ]; leftFore.xRot = m[LF];
        rightLeg.xRot = m[RL]; rightShin.xRot = m[RK]; rightLeg.yRot = m[KNEES]; rightLeg.zRot = m[SPREAD];
        leftLeg.xRot = m[LL]; leftShin.xRot = m[LK]; leftLeg.yRot = -m[KNEES]; leftLeg.zRot = -m[SPREAD];
        whole.y = 24 + m[DROP];
        whole.xRot = m[LEAN];
        if (heavy) torso.y = hip;
        if (wheel != null) {
            float turn = switch (act) {
                case NORTH -> (float) FreighterGeometry.needleLeft(held);
                case BEARING -> (float) Math.pow(Mth.clamp(1 - held / (FreighterGeometry.BEARING_STRIKES * .6F), 0, 1), 3) * 6;
                case DYING -> held * held * .004F;
                // (Held: it has nothing to steer by.)
                case HELD, WHEEL -> Mth.sin(age * .019F) * .12F;
                case SPENT, REEL -> Mth.sin(held * .6F) * .5F * Mth.clamp(1 - held / 20, 0, 1);
                default -> age * .012F;
            };
            wheel.zRot = turn;
            ModelPart skirt = whole.getChild("skirt");
            skirt.xRot = m[TX] * .18F + Math.min(0, Math.min(m[RL], m[LL])) * .45F + .05F;
            float wide = Math.min(1.6F, Math.abs(m[RL] - m[LL]));
            skirt.zScale = 1 + wide * .55F;
        }
    }

    @Override public void translateToHand(HumanoidArm side, PoseStack stack) {
        whole.translateAndRotate(stack);
        torso.translateAndRotate(stack);
        boolean right = side == HumanoidArm.RIGHT;
        (right ? rightArm : leftArm).translateAndRotate(stack);
        (right ? rightFore : leftFore).translateAndRotate(stack);
        stack.translate(0, 4 / 16F, 0);
    }
    /** How far its head is now from where it is when it stands up straight, in the model's pixels: sat down, it is a good way lower. */
    org.joml.Vector3f headMoved() {
        PoseStack at = new PoseStack();
        whole.translateAndRotate(at);
        torso.translateAndRotate(at);
        org.joml.Vector3f now = at.last().pose().transformPosition(head.x / 16, head.y / 16, head.z / 16, new org.joml.Vector3f()).mul(16);
        var w = whole.getInitialPose();
        var t = torso.getInitialPose();
        var h = head.getInitialPose();
        return now.sub(w.x + t.x + h.x, w.y + t.y + h.y, w.z + t.z + h.z);
    }
    /** To between its hands, for what it carries. */
    void translateToCargo(PoseStack stack) {
        whole.translateAndRotate(stack);
        torso.translateAndRotate(stack);
        rightArm.translateAndRotate(stack);
        rightFore.translateAndRotate(stack);
    }
}
