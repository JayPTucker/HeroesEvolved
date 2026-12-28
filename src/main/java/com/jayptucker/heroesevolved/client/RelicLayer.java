package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.item.LighthouseLensItem;
import com.jayptucker.heroesevolved.item.RelicsWorn;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientRelicsWorn;
import com.jayptucker.heroesevolved.network.RelicsWornPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.relic.RelicGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The new world's relics on the body of whoever has them on ({@code item/RelicsWorn}): the Ship's Compass on a cord from the belt,
 * swinging as they walk; the Lighthouse Lens in the middle of a strap across the chest, shining with what daylight is in it; Hiro's hilt
 * thrust through the belt behind; the Red Signal Lamp on a loop behind the other hip, lit. Each is its own item's model, so what is in the hand is what is on the body, and one that is in a hand is
 * not drawn here. Lengths are the body model's pixels: y runs down from the shoulders, the chest faces -z, -x is the wearer's right.
 * The leather is {@code tools/generate-relic-straps.py}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class RelicLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation STRAPS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/relic_straps.png");
    static final float PX = 1 / 16F;
    /** The belt, from its upper edge to its lower. */
    private static final float BELT = 9.6F, BELT_FOOT = 11.1F;
    /** How far the compass hangs under the belt, and how big each is beside its item. */
    private static final float CORD = 1.1F, COMPASS = .33F, LENS = .35F, HILT = .74F, LAMP = .5F;
    /** And in the hands that use them. */
    private static final float PALM = .5F, RAISED = .62F, IN_VIEW = .3F;
    private static final ItemStack[] LENSES = new ItemStack[4], LAMPS = new ItemStack[2];

    private RelicLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new RelicLayer(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partial, float bob, float headYaw, float headPitch) {
        if (player.isInvisible() || player.isSpectator()) return;
        ArmPose using = using(player);
        if (using == ArmPose.RELIC_NEEDLE) {
            pose.pushPose();
            getParentModel().translateToHand(player.getMainArm(), pose);
            inPalm(pose, buffers, light, player, player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1);
            pose.popPose();
        } else if (using == ArmPose.RELIC_LENS) overhead(pose, buffers, light, player, partial);
        RelicsWornPayload worn = ClientRelicsWorn.of(player.getId());
        if (worn == null) return;
        boolean compass = shows(player, worn, RelicsWorn.COMPASS, ModItems.SHIPS_COMPASS.get()), lens = shows(player, worn, RelicsWorn.LENS, ModItems.LIGHTHOUSE_LENS.get()),
                hilt = shows(player, worn, RelicsWorn.HILT, ModItems.HIRO_SWORD_SHARDS.get()), lamp = shows(player, worn, RelicsWorn.LAMP, ModItems.RED_SIGNAL_LAMP.get());
        if (!compass && !lens && !hilt && !lamp) return;
        // Off the shirt's outer layer, or a chestplate's; the belt off the leggings' too.
        float off = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? .34F : 1.12F, main = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float waist = Math.max(off, player.getItemBySlot(EquipmentSlot.LEGS).isEmpty() ? 0 : .62F);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        pose.pushPose();
        model.body.translateAndRotate(pose);
        if (compass || hilt || lamp) belt(pose, buffers, light, waist);
        if (lens) lens(pose, buffers, light, player, -main, off, worn.light());
        if (compass) compass(pose, buffers, light, player, main, waist, model, limbSwing, limbSwingAmount);
        if (hilt) hilt(pose, buffers, light, player, main, waist);
        if (lamp) lamp(pose, buffers, light, player, main, waist, model, limbSwing, limbSwingAmount, (worn.light() & RelicsWorn.LAMP_UP) != 0);
        pose.popPose();
    }

    private static boolean shows(AbstractClientPlayer player, RelicsWornPayload worn, int which, Item relic) {
        ArmPose using = using(player);
        if (using == ArmPose.RELIC_NEEDLE && which == RelicsWorn.COMPASS || using == ArmPose.RELIC_LENS && which == RelicsWorn.LENS) return false;
        return (worn.what() & which) != 0 && !player.getMainHandItem().is(relic) && !player.getOffhandItem().is(relic);
    }

    // ------------------------------------------------------------------ in the hands that use it (relic/RelicMoves)

    /** Which relic these hands are using, if it is one they hold up. */
    private static @Nullable ArmPose using(LivingEntity body) {
        ArmPose pose = ClientArmPoseState.get(body.getId());
        return pose == ArmPose.RELIC_NEEDLE || pose == ArmPose.RELIC_LENS ? pose : null;
    }
    /** Whether what this body holds is left out for it: the relic is in its hands instead, worn or held a moment ago. */
    public static boolean takes(LivingEntity body) { return body instanceof AbstractClientPlayer && using(body) != null; }

    /** In first person, with the pose already the arm's and {@code view} as it was before: the relic faces the eye, whichever way the wrist is turned. */
    public static void firstPersonArm(PoseStack arms, Matrix4f view, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm arm, ArmPose gesture, float age) {
        if (arm != player.getMainArm() || gesture != ArmPose.RELIC_NEEDLE && gesture != ArmPose.RELIC_LENS) return;
        Vector3f hand = view.invert(new Matrix4f()).mul(arms.last().pose()).transformPosition(new Vector3f(0, 10 * PX, 0));
        PoseStack pose = new PoseStack();
        pose.mulPose(view);
        ItemStack stack;
        if (gesture == ArmPose.RELIC_NEEDLE) {
            // On the hand, its card tipped to be read; levelled as it pulls.
            float goes = RelicPoses.pulls(age);
            pose.translate(hand.x, hand.y + Mth.lerp(goes, .15F, .13F), hand.z + .15F);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(goes, 58, 24)));
            pose.scale(IN_VIEW, IN_VIEW, IN_VIEW);
            stack = new ItemStack(ModItems.SHIPS_COMPASS.get());
        } else {
            // Over the top of the view, between the two hands.
            pose.translate(0, hand.y + .06F, hand.z - .06F);
            pose.mulPose(Axis.XP.rotationDegrees(24));
            pose.scale(IN_VIEW * 1.1F, IN_VIEW * 1.1F, IN_VIEW * 1.1F);
            stack = new ItemStack(ModItems.LIGHTHOUSE_LENS.get());
            LighthouseLensItem.light(stack, 1);
            light = LightTexture.FULL_BRIGHT;
        }
        item(stack, player, pose, buffers, light);
    }

    /** The compass on the upper side of a hand held out, north the way the hand points. */
    private static void inPalm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float side) {
        pose.pushPose();
        pose.translate(side * PX, 9.2F * PX, -(2.2F + 3.8F * PALM) * PX);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(PALM, PALM, PALM);
        item(new ItemStack(ModItems.SHIPS_COMPASS.get()), player, pose, buffers, light);
        pose.popPose();
    }

    /** The lens between two raised hands, turned the way its light goes. */
    private void overhead(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float partial) {
        var piece = SetPieceClient.boundTo(Piece.RELIC_LENS, player.getId());
        Vec3 way = piece == null ? player.getForward() : piece.target().subtract(piece.origin());
        double at = Math.atan2(way.z, way.x) + (piece == null ? 0 : RelicGeometry.turned(piece.age(partial)));
        Vector3f middle = palm(getParentModel().rightArm).add(palm(getParentModel().leftArm)).mul(.5F);
        pose.pushPose();
        pose.translate(middle.x, middle.y - 2.4F * PX, middle.z);
        pose.mulPose(Axis.YP.rotation((float) (at - Math.PI / 2) - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(RAISED, RAISED, RAISED);
        ItemStack stack = new ItemStack(ModItems.LIGHTHOUSE_LENS.get());
        LighthouseLensItem.light(stack, 1);
        item(stack, player, pose, buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    /** Where an arm's hand is, in the model's own space. */
    private static Vector3f palm(ModelPart arm) {
        PoseStack own = new PoseStack();
        arm.translateAndRotate(own);
        return own.last().pose().transformPosition(new Vector3f(0, 10 * PX, 0));
    }

    // ------------------------------------------------------------------ each of them

    /** On the main hand's side, its card outward. The thigh under it pushes it as they walk. */
    private static void compass(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float main, float off,
                                PlayerModel<?> model, float limbSwing, float amount) {
        ModelPart leg = main > 0 ? model.rightLeg : model.leftLeg;
        // (As far as the thigh comes forward, or the thigh comes through it.)
        float pushed = Math.clamp(leg.xRot - model.body.xRot, -1.3F, 0), sways = Mth.cos(limbSwing * .6662F) * Math.min(1, amount) * .12F;
        pose.pushPose();
        pose.translate(-main * 2.35F * PX, (BELT + .6F) * PX, -(2.12F + off) * PX);
        pose.mulPose(Axis.XP.rotation(pushed - .02F));
        pose.mulPose(Axis.ZP.rotation(sways));
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(STRAPS));
        PoseStack.Pose p = pose.last();
        // The cord: over the belt, and down to the brass eye.
        float eye = BELT_FOOT - BELT - .6F + CORD, w = .32F;
        for (float side : new float[] {-.2F, .2F})
            quad(out, p, light, 0, 0, -1, v(side - w, -.75F, -.12F, 0, CORD_V), v(side - w, eye + .5F, -.5F, .12F, CORD_V), v(side * .4F + w, eye + .5F, -.5F, .12F, CORD_FOOT), v(side + w, -.75F, -.12F, 0, CORD_FOOT));
        // It lies in a hand; here its north is up and its card outward. (Its middle, 6.5 units under its eye; its back, 3.8 under the model's.)
        pose.translate(0, (eye + 6.3F * COMPASS) * PX, -3.8F * COMPASS * PX);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(COMPASS, COMPASS, COMPASS);
        item(new ItemStack(ModItems.SHIPS_COMPASS.get()), player, pose, buffers, light);
        pose.popPose();
    }

    /** Across the chest from {@code side}'s shoulder, hung by its two lugs. */
    private static void lens(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float side, float off, int full) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(STRAPS));
        PoseStack.Pose p = pose.last();
        // As the sheath's strap goes (SwordBackLayer), over the other shoulder: whoever has both wears them crossed.
        float z = 2.02F + off, x = 4.02F + off, top = -.02F - off, k = -side, a = 3.75F, b = 2.05F, hip = 7.2F, low = hip + 2;
        quad(out, p, light, 0, 0, -1, v(k * a, top, -z, 0, BAND_FOOT), v(k * b, top, -z, 0, BAND_V), v(-k * x, hip, -z, .62F, BAND_V), v(-k * x, low, -z, .62F, BAND_FOOT));
        quad(out, p, light, 0, 0, 1, v(k * a, top, z, 0, BAND_FOOT), v(k * b, top, z, 0, BAND_V), v(-k * x, hip, z, .62F, BAND_V), v(-k * x, low, z, .62F, BAND_FOOT));
        quad(out, p, light, 0, -1, 0, v(k * a, top, -z, .2F, PLAIN_FOOT), v(k * b, top, -z, .2F, PLAIN_V), v(k * b, top, z, .5F, PLAIN_V), v(k * a, top, z, .5F, PLAIN_FOOT));
        quad(out, p, light, -k, 0, 0, v(-k * x, hip, -z, .2F, PLAIN_V), v(-k * x, low, -z, .2F, PLAIN_FOOT), v(-k * x, low, z, .5F, PLAIN_FOOT), v(-k * x, hip, z, .5F, PLAIN_V));
        float sx = k * (a + b) / 2, ex = -k * x, sy = top, ey = (hip + low) / 2, along = .44F;
        pose.pushPose();
        pose.translate(Mth.lerp(along, sx, ex) * PX, Mth.lerp(along, sy, ey) * PX, -(z + .42F) * PX);
        pose.mulPose(Axis.ZP.rotation((float) Mth.atan2(sx - ex, ey - sy)));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(LENS, LENS, LENS);
        if (LENSES[full & 3] == null) {
            LENSES[full & 3] = new ItemStack(ModItems.LIGHTHOUSE_LENS.get());
            LighthouseLensItem.light(LENSES[full & 3], new float[] {0, .3F, .6F, 1}[full & 3]);
        }
        item(LENSES[full & 3], player, pose, buffers, light);
        pose.popPose();
    }

    /** Thrust through the belt behind (the user, December 28, 2026: "on the back of their waist"), its grip out to the main hand's side for that hand to find. */
    private static void hilt(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float main, float off) {
        pose.pushPose();
        pose.translate(main * 1.3F * PX, (BELT + .5F) * PX, (2 + off + .62F) * PX);
        pose.mulPose(Axis.ZP.rotationDegrees(-main * 76));
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.scale(HILT, HILT, HILT);
        pose.translate(0, .6F * PX, 0);             // the guard, 7.4 up it, rests on the belt
        item(new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()), player, pose, buffers, light);
        pose.popPose();
    }

    /** On the other hand's side and a little behind it, by its bail from a loop on the belt, where that hand can find it ({@code relic/OnRed}). It is heavy: it hangs back as they run, and swings. */
    private static void lamp(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float main, float off, PlayerModel<?> model, float limbSwing, float amount, boolean up) {
        ModelPart leg = main > 0 ? model.leftLeg : model.rightLeg;
        float going = Math.min(1, amount), beat = limbSwing * .6662F;
        // It hangs straight down whatever they lean, and out behind them as they run; the thigh behind it pushes it further.
        float back = Math.clamp(-model.body.xRot + .42F * going + .2F * going * Mth.sin(beat * 2 + .6F), -.2F, 1.2F), pushed = Math.max(back, Math.min(1, leg.xRot - model.body.xRot) * .8F), side = Mth.cos(beat + .4F) * going * .2F;
        pose.pushPose();
        pose.translate(main * (3.1F + off * .6F) * PX, (BELT + .5F) * PX, (2.12F + off) * PX);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(STRAPS));
        PoseStack.Pose p = pose.last();
        float w = .5F, eye = BELT_FOOT - BELT + .2F, reach = 1.5F;
        // The loop: over the belt, and out to where its grip hangs clear of them.
        quad(out, p, light, 0, 0, 1, v(-w, -.75F, .12F, 0, CORD_V), v(-w, eye, reach, .14F, CORD_V), v(w, eye, reach, .14F, CORD_FOOT), v(w, -.75F, .12F, 0, CORD_FOOT));
        quad(out, p, light, 0, -1, 0, v(-w, eye, 0, 0, CORD_V), v(-w, eye, reach, .1F, CORD_V), v(w, eye, reach, .1F, CORD_FOOT), v(w, eye, 0, 0, CORD_FOOT));
        pose.translate(0, eye * PX, reach * PX);
        pose.mulPose(Axis.XP.rotation(pushed));
        pose.mulPose(Axis.ZP.rotation(side - main * .1F));
        // Its grip is 5.75 over its middle.
        pose.translate(0, 5.75F * LAMP * PX, 0);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(LAMP, LAMP, LAMP);
        int n = up ? 1 : 0;
        if (LAMPS[n] == null) LAMPS[n] = new ItemStack(ModItems.RED_SIGNAL_LAMP.get());
        // (So long that it is up for as long as anybody looks at this one.)
        if (up) com.jayptucker.heroesevolved.item.RedSignalLampItem.burns(LAMPS[n], player.level(), 1200);
        item(LAMPS[n], player, pose, buffers, light);
        pose.popPose();
    }

    /** An item's own model with its middle here, in the pose as it is. */
    private static void item(ItemStack stack, AbstractClientPlayer player, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, player.level(), player, 0);
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
    }

    // ------------------------------------------------------------------ the leather

    private static final float BAND_V = 0, BAND_FOOT = 12 / 32F, CORD_V = 12 / 32F, CORD_FOOT = 17 / 32F, PLAIN_V = 18 / 32F, PLAIN_FOOT = 30 / 32F;

    /** All the way round, with its buckle in front. */
    private static void belt(PoseStack pose, MultiBufferSource buffers, int light, float off) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(STRAPS));
        PoseStack.Pose p = pose.last();
        float x = 4.06F + off, z = 2.06F + off;
        float[][] corners = {{x, -z}, {-x, -z}, {-x, z}, {x, z}};
        float u = 0;
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i], b = corners[(i + 1) % 4];
            float long_ = (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1])) / 16;
            float nx = i == 1 ? -1 : i == 3 ? 1 : 0, nz = i == 0 ? -1 : i == 2 ? 1 : 0;
            quad(out, p, light, nx, 0, nz, v(a[0], BELT, a[1], 0, BAND_V), v(a[0], BELT_FOOT, a[1], 0, BAND_FOOT), v(b[0], BELT_FOOT, b[1], long_, BAND_FOOT), v(b[0], BELT, b[1], long_, BAND_V));
        }
        float w = .95F, face = -z - .14F, r = 14 / 128F;
        quad(out, p, light, 0, 0, -1, v(w, BELT - .08F, face, 0, PLAIN_V), v(w, BELT_FOOT + .08F, face, 0, PLAIN_FOOT), v(-w, BELT_FOOT + .08F, face, r, PLAIN_FOOT), v(-w, BELT - .08F, face, r, PLAIN_V));
    }

    private static float[] v(float x, float y, float z, float u, float w) { return new float[] {x * PX, y * PX, z * PX, u, w}; }

    private static void quad(VertexConsumer out, PoseStack.Pose p, int light, float nx, float ny, float nz, float[]... corners) {
        for (float[] c : corners)
            out.addVertex(p.pose(), c[0], c[1], c[2]).setColor(255, 255, 255, 255).setUv(c[3], c[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(p, nx, ny, nz);
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    static final class Forgetting {
        @SubscribeEvent static void leave(EntityLeaveLevelEvent event) {
            if (event.getLevel().isClientSide && event.getEntity() instanceof Player player) ClientRelicsWorn.forget(player.getId());
        }
        @SubscribeEvent static void out(ClientPlayerNetworkEvent.LoggingOut event) { ClientRelicsWorn.clear(); }
    }
}
