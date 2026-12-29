package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.entity.client.KneeLeg;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.motion.Grip;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Somebody as a film has them, whoever they are: in no level, and as the film says from the hips up and down. The story's people have poses of their own
 * ({@link Doubles}); this is for a scene where a hand has to be on the thing it is on, somebody lies down, or everybody has to stop in the middle of what they
 * are doing. It is the game's own body and the game's own arms, as long as they are: a hand goes toward where it is told to, and no further than it gets.
 * <p>
 * Set what it does, {@link #draw} it, and {@link #palm} and {@link #on} say where that left it. One is drawn at a time, and starts from nothing each time
 * ({@link #stand}, {@link #lie}).
 */
public final class Figure {
    /** Whose body it is: their skin, whether their arms are the slim ones, and what they wear. */
    record Look(ResourceLocation skin, boolean slim, Likeness.Gear gear) {
        /** One of the story's people, by their skin. */
        static Look of(String name, boolean slim) { return new Look(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png"), slim, Likeness.Gear.NONE); }
        /** A player, with nothing in their hands. */
        static Look of(AbstractClientPlayer p) {
            Likeness.Gear g = Likeness.gear(p);
            return new Look(p.getSkin().texture(), p.getSkin().model() == PlayerSkin.Model.SLIM, new Likeness.Gear(g.head(), g.chest(), g.legs(), g.feet(), ItemStack.EMPTY, ItemStack.EMPTY, g.mainArm(), g.wearer(), g.conjured()));
        }
        /** The same with another skin, and nothing over it above the waist. */
        Look bare(ResourceLocation other) { return new Look(other, slim, new Likeness.Gear(gear.head(), ItemStack.EMPTY, gear.legs(), gear.feet(), ItemStack.EMPTY, ItemStack.EMPTY, gear.mainArm(), gear.wearer(), null)); }
    }

    /** A pixel of a body, in blocks. */
    static final double PX = BodyRig.PIXEL;
    /** How far down an arm its end is from where it turns, and how far a shoulder gives. */
    private static final float END = 10, GIVES = 2;

    private static @Nullable PlayerModel<Player> wide, thin;
    private static @Nullable KneeLeg rightKnee, leftKnee;

    private Look look = Look.of("guynorman", false);
    private PlayerModel<Player> model;
    private Vec3 neck = Vec3.ZERO;
    private final Quaternionf turn = new Quaternionf();
    private BodyPose body = BodyPose.NONE;
    private @Nullable Vec3 right, left;
    /** What they look at, and whatever they turn to after that, each with how far they have. */
    private record Seen(Vec3 at, float k) {}
    private final List<Seen> sees = new ArrayList<>();
    private float nod, tilt, raises;
    private final float[] arms = new float[6], legs = new float[4], knees = new float[2];
    private boolean jacket = true, head = true, lies;
    private int tint = -1;

    /** Upright, with their feet at {@code feet} and their front to {@code toward}. */
    Figure stand(Look who, Vec3 feet, Vec3 toward) {
        Vec3 ahead = toward.subtract(feet).multiply(1, 0, 1).normalize();
        return begin(who, feet.add(0, 24 * PX, 0), new Vec3(0, 1, 0), ahead);
    }
    /** Any way up: the pit of their neck is at {@code neck}, their head is {@code up} from there, and they face {@code ahead}. */
    Figure lie(Look who, Vec3 neck, Vec3 up, Vec3 ahead) { begin(who, neck, up, ahead); lies = true; return this; }
    private Figure begin(Look who, Vec3 at, Vec3 up, Vec3 ahead) {
        look = who;
        neck = at;
        // The model's own way of it: x to their left, y down, z out of their back.
        Vec3 l = up.cross(ahead).normalize(), d = up.normalize().scale(-1), b = l.cross(d);
        turn.setFromNormalized(new Matrix3f(l.toVector3f(), d.toVector3f(), b.toVector3f()));
        body = BodyPose.NONE;
        right = left = null;
        sees.clear();
        nod = tilt = 0;
        raises = 1;
        java.util.Arrays.fill(arms, 0);
        java.util.Arrays.fill(legs, 0);
        java.util.Arrays.fill(knees, 0);
        jacket = head = true;
        lies = false;
        tint = -1;
        return this;
    }

    /** The waist, the hips and the feet. */
    Figure bent(BodyPose pose) { body = pose; return this; }
    Figure looks(Vec3 at) { ahead(); sees.add(new Seen(at, 1)); return this; }
    /** Straight ahead of their own chest, however they lie or sit. */
    Figure ahead() { sees.clear(); return this; }
    /**
     * And from that to something else, {@code k} of the way there: round their neck, as a head goes. (Never a point that goes from the one to the other: that one can
     * pass right by their face, and the head goes round with it in a tick or two.)
     */
    Figure turns(Vec3 to, float k) { if (k > 0) sees.add(new Seen(to, k)); return this; }
    /** Their chin down so far, and their head to one side, on top of where they look; in degrees. */
    Figure head(double down, double side) { nod = (float) Math.toRadians(down); tilt = (float) Math.toRadians(side); return this; }
    /** Where the end of a hand goes. Null: it hangs as {@link #hang} has it. */
    Figure right(@Nullable Vec3 to) { right = to; return this; }
    /** The same, {@code k} of the way there from where it hangs. */
    Figure right(Vec3 to, float k) { right = k > 0 ? to : null; raises = k; return this; }
    Figure left(@Nullable Vec3 to) { left = to; return this; }
    /** What the arms do that aren't told where to go: forward and out, in degrees. */
    Figure hang(double rightAhead, double rightOut, double leftAhead, double leftOut) {
        arms[0] = (float) -Math.toRadians(rightAhead); arms[2] = (float) Math.toRadians(rightOut);
        arms[3] = (float) -Math.toRadians(leftAhead); arms[5] = (float) -Math.toRadians(leftOut);
        return this;
    }
    /** The legs: forward and out, and how far the knee is bent; in degrees. */
    Figure legs(double rightAhead, double rightOut, double rightKnee, double leftAhead, double leftOut, double leftKnee) {
        legs[0] = (float) -Math.toRadians(rightAhead); legs[1] = (float) Math.toRadians(rightOut);
        legs[2] = (float) -Math.toRadians(leftAhead); legs[3] = (float) -Math.toRadians(leftOut);
        knees[0] = (float) Math.toRadians(rightKnee); knees[1] = (float) Math.toRadians(leftKnee);
        return this;
    }
    /** Without what a skin has over its shirt. */
    Figure noJacket() { jacket = false; return this; }
    /** Without their head: the lens is where it was. */
    Figure headless() { head = false; return this; }
    Figure lit(int colour) { tint = colour; return this; }

    /** A place in the world on the model, in its pixels. */
    private Vector3f in(Vec3 at) {
        Vector3f d = at.subtract(neck).toVector3f();
        return turn.conjugate(new Quaternionf()).transform(d).div((float) PX);
    }
    private Vec3 out(Vector3f at) { return new Vec3(turn.transform(new Vector3f(at))).scale(PX).add(neck); }
    /** Where the middle of the end of a hand was drawn. */
    Vec3 palm(boolean rightHand) { return on(rightHand ? model.rightArm : model.leftArm, rightHand ? look.slim ? -.5F : -1 : look.slim ? .5F : 1, END, 0); }
    /** A place on their chest as it was drawn: pixels to their own left, down from the neck, and out from the middle of it to the front. */
    Vec3 chest(double toLeft, double down, double ahead) { return on(model.body, (float) toLeft, (float) down, (float) -ahead); }
    /** One on their head: the middle of it is four up from the neck. */
    Vec3 face(double toLeft, double up, double ahead) { return on(model.head, (float) toLeft, (float) -up, (float) -ahead); }
    private Vec3 on(ModelPart part, float x, float y, float z) {
        return out(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).transform(new Vector3f(x, y, z)).add(part.x, part.y, part.z));
    }

    /** Works out where everything of them is, without drawing it. */
    Figure pose() {
        if (wide == null || thin == null) {
            var baked = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(baked.bakeLayer(ModelLayers.PLAYER), false);
            thin = new PlayerModel<>(baked.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            // (A model is a child's until it is told otherwise.)
            wide.young = thin.young = false;
            rightKnee = KneeLeg.right();
            leftKnee = KneeLeg.left();
        }
        model = look.slim ? thin : wide;
        BodyMotion.before(model);
        ModelPart[] all = {model.head, model.hat, model.body, model.jacket, model.rightArm, model.rightSleeve, model.leftArm, model.leftSleeve, model.rightLeg, model.rightPants, model.leftLeg, model.leftPants};
        for (ModelPart p : all) { p.loadPose(p.getInitialPose()); p.visible = true; }
        model.rightArm.setRotation(arms[0], arms[1], arms[2] + .05F);
        model.leftArm.setRotation(arms[3], arms[4], arms[5] - .05F);
        model.rightLeg.setRotation(legs[0], 0, legs[1]);
        model.leftLeg.setRotation(legs[2], 0, legs[3]);
        BodyMotion.bend(model, body);
        // (Somebody on their back turns their head on the shoulders they have by then: by the way they lay, their own feet are straight down, and a head that looks
        // straight down has no left or right. It went right round as they sat up.)
        Quaternionf shoulders = lies ? new Quaternionf().rotationZYX(model.body.zRot, model.body.yRot, model.body.xRot) : new Quaternionf(), round = shoulders.conjugate(new Quaternionf());
        if (lies) model.head.setRotation(0, 0, 0);
        for (Seen seen : sees) {
            Vector3f to = round.transform(in(seen.at).sub(model.head.x, model.head.y - 4, model.head.z));
            model.head.yRot = Mth.lerp(seen.k, model.head.yRot, Mth.clamp((float) Math.atan2(-to.x, -to.z), -1.35F, 1.35F));
            model.head.xRot = Mth.lerp(seen.k, model.head.xRot, Mth.clamp((float) Math.atan2(to.y, Math.hypot(to.x, to.z)), -1.1F, 1.2F));
        }
        model.head.xRot += nod;
        model.head.zRot += tilt;
        if (lies) {
            Vector3f angles = BodyRig.angles(shoulders.mul(new Quaternionf().rotationZYX(model.head.zRot, model.head.yRot, model.head.xRot)));
            model.head.setRotation(angles.x, angles.y, angles.z);
        }
        if (right != null) reach(model.rightArm, in(raises < 1 ? palm(true).lerp(right, raises) : right), look.slim ? -.5F : -1);
        if (left != null) reach(model.leftArm, in(left), look.slim ? .5F : 1);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
        model.jacket.visible = jacket;
        model.head.visible = model.hat.visible = head;
        return this;
    }
    private static void reach(ModelPart arm, Vector3f to, float centre) {
        // (The back of the hand up, or, for one that goes straight up, away from them.)
        Grip.Arm held = Grip.reach(new Vector3f(arm.x, arm.y, arm.z), to, new Vector3f(0, -.35F, -1), centre, END, GIVES);
        Vector3f angles = BodyRig.angles(held.turn());
        arm.setRotation(angles.x, angles.y, angles.z);
        arm.setPos(held.at().x, held.at().y, held.at().z);
    }

    /** On the screen, seen from {@code cam}. */
    Figure draw(Vec3 cam, int light, PoseStack stack, MultiBufferSource buffers) {
        pose();
        stack.pushPose();
        place(cam, stack);
        try {
            VertexConsumer skin = buffers.getBuffer(model.renderType(look.skin));
            boolean r = knees[0] > .01F, l = knees[1] > .01F;
            model.rightLeg.visible = model.rightPants.visible = !r;
            model.leftLeg.visible = model.leftPants.visible = !l;
            model.renderToBuffer(stack, skin, light, OverlayTexture.NO_OVERLAY, tint);
            model.rightLeg.visible = model.rightPants.visible = model.leftLeg.visible = model.leftPants.visible = true;
            if (r) rightKnee.render(model.rightLeg, model.rightPants, knees[0], stack, skin, light, OverlayTexture.NO_OVERLAY, tint);
            if (l) leftKnee.render(model.leftLeg, model.leftPants, knees[1], stack, skin, light, OverlayTexture.NO_OVERLAY, tint);
            // (Their armour bends at the knee no more than anybody's does.)
            Likeness.drawIn(model, look.slim, look.gear, stack, buffers, light);
        } finally { stack.popPose(); }
        return this;
    }
    /** Something that goes on the model itself, drawn on whoever was drawn last. */
    void over(Vec3 cam, PoseStack stack, java.util.function.BiConsumer<PoseStack, PlayerModel<?>> what) {
        stack.pushPose();
        place(cam, stack);
        try { what.accept(stack, model); } finally { stack.popPose(); }
    }
    private void place(Vec3 cam, PoseStack stack) {
        stack.translate(neck.x - cam.x, neck.y - cam.y, neck.z - cam.z);
        stack.mulPose(turn);
        stack.scale(.9375F, .9375F, .9375F);
    }

    /** The meshes are baked again from what there is by then. */
    public static void reset() { wide = thin = null; }
}
