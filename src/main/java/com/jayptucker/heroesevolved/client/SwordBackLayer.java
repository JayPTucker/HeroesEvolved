package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.KatanaTrail;
import com.jayptucker.heroesevolved.hazard.SuitArmorItem;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.sword.Katana;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Hiro's sword on the body of whoever has it: the black sheath across the back on its strap, with the sword in it until it
 * is in a hand; and the sword itself while it is being drawn, put away or swung, because it then belongs to the sheath, the
 * hand and a turning wrist by turns ({@link KatanaMotion}), which vanilla's held-item layer knows nothing of
 * ({@code mixin/FistsHandItemMixin} leaves it out there). The sheath is a model of its own in the sword's space, so one matrix
 * places both. All of it and the strap's texture come from {@code tools/generate-hiro-sword.py}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SwordBackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ModelResourceLocation SHEATH =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "item/hiro_sword_sheath"));
    private static final ResourceLocation STRAP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/hiro_sword_strap.png");
    private static final float PX = 1 / 16F;

    private SwordBackLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) { event.register(SHEATH); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new SwordBackLayer(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partial, float bob, float headYaw, float headPitch) {
        boolean worn = KatanaClient.worn(player);
        Quaternionf wrist = KatanaClient.wrist(player);
        if (!worn) return;
        ArmPose playing = ClientArmPoseState.get(player.getId());
        ArmPose move = playing != null && KatanaMotion.owns(playing) ? playing : null;
        float age = ClientArmPoseState.ageTicks(player.getId()), main = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        boolean held = Katana.is(player.getMainHandItem()), drawn = Katana.drawn(player) && !com.jayptucker.heroesevolved.client.hole.UndoneFilm.sheathed(player);
        float off = over(player);
        ItemStack sword = KatanaClient.carried(player);

        PlayerModel<AbstractClientPlayer> model = getParentModel();
        if (!player.isInvisible()) {
            pose.pushPose();
            model.body.translateAndRotate(pose);
            strap(pose, buffers, light, main, off > 0);
            pose.scale(PX, PX, PX);
            pose.pushPose();
            pose.mulPose(KatanaMotion.sheath(main, 0, off));
            pose.scale(16, 16, 16);
            pose.translate(.5F, .5F, .5F);
            Minecraft mc = Minecraft.getInstance();
            mc.getItemRenderer().render(sword, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, mc.getModelManager().getModel(SHEATH));
            pose.popPose();
            // At rest on the back. (While it is being drawn it is in a hand by the game's reckoning already.)
            if (!drawn && move != ArmPose.KATANA_SHEATHE) {
                pose.mulPose(KatanaMotion.sheath(main, 0, off));
                KatanaClient.draw(player, sword, pose, buffers, light);
            }
            pose.popPose();
        }

        boolean away = move == ArmPose.KATANA_SHEATHE && !held;
        if (!away && (!held || wrist == null) || KatanaClient.stowed(player, player.getMainHandItem())) return;
        // The hand's frame, as vanilla's held-item layer builds it, and the sheath's, both from the drawn body.
        Matrix4f hand = hand(model, player.getMainArm(), main).mul(KatanaMotion.held(wrist == null ? new Quaternionf() : wrist));
        float home = move == null ? 0 : KatanaMotion.home(move, age);
        Matrix4f at = hand;
        if (home > 0) at = KatanaMotion.mix(hand, body(model).mul(KatanaMotion.sheath(main, KatanaMotion.slid(move, age), off)), home);
        pose.pushPose();
        pose.scale(PX, PX, PX);
        pose.pushPose();
        pose.mulPose(at);
        KatanaClient.draw(player, sword, pose, buffers, light);
        pose.popPose();
        if (move != null && KatanaMotion.cut(move)) {
            float still = BodyRig.standing(player) ? 1 - Math.clamp(limbSwingAmount, 0, 1) : 0;
            boolean free = player.getOffhandItem().isEmpty();
            Matrix4f fix = new Matrix4f(at).mul(plain(move, age, main, still, free).invert());
            KatanaTrail.draw(pose, buffers, move, age, t -> new Matrix4f(fix).mul(plain(move, t, main, still, free)), 1, 0);
        }
        pose.popPose();
    }

    /** The sword in the hand at an age of a cut, in the model's pixels, from the motion alone. */
    private static Matrix4f plain(ArmPose move, float age, float main, float still, boolean free) {
        return inBody(KatanaMotion.body(move, age).grounded(still), KatanaMotion.frame(move, age, main, free), main);
    }

    /** A sword held as {@code frame} says by a body posed as {@code body} says (Worldwalking's shard blade too: {@link ShardBlade}). */
    static Matrix4f inBody(BodyPose body, KatanaMotion.Frame frame, float main) {
        Quaternionf torso = BodyRig.torso(body, main);
        Vector3f shoulder = BodyRig.carry(torso, new Vector3f(0, 12, 0), new Vector3f(-KatanaMotion.SHOULDER_X * main, KatanaMotion.SHOULDER_Y, 0))
                .add(BodyRig.moved(body, main));
        return inHand(new Matrix4f().translate(shoulder).rotate(BodyRig.share(torso, 1 - body.mainAim())).rotate(frame.main()), main)
                .mul(KatanaMotion.held(frame.wrist()));
    }

    /** Vanilla's step from an arm to the item in its hand ({@code ItemInHandLayer.renderArmWithItem}), in pixels. */
    private static Matrix4f inHand(Matrix4f arm, float main) {
        return arm.rotateX(-(float) Math.PI / 2).rotateY((float) Math.PI).translate(main, 2, -10);
    }

    static Matrix4f hand(PlayerModel<?> model, HumanoidArm arm, float main) {
        PoseStack stack = new PoseStack();
        model.translateToHand(arm, stack);
        return inHand(pixels(stack), main);
    }

    private static Matrix4f body(PlayerModel<?> model) {
        PoseStack stack = new PoseStack();
        model.body.translateAndRotate(stack);
        return pixels(stack);
    }

    /** A part's transform in the model's pixels rather than blocks. */
    private static Matrix4f pixels(PoseStack stack) {
        return new Matrix4f().scale(16).mul(stack.last().pose()).scale(PX);
    }

    /** How much further off the back it hangs, in pixels: over a coat's tank, a pair of wings, a chestplate or a cape. */
    private static float over(AbstractClientPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof SuitArmorItem) return 2.5F;
        if (chest.is(Items.ELYTRA)) return 1.7F;
        boolean cape = player.isModelPartShown(PlayerModelPart.CAPE) && player.getSkin().capeTexture() != null;
        return chest.isEmpty() ? cape ? .6F : 0 : cape ? 1.4F : .9F;
    }

    // ------------------------------------------------------------------
    // The strap
    // ------------------------------------------------------------------

    /** Over the main shoulder, down across the chest under the other arm, and up the back to the sheath's two collars. */
    private static void strap(PoseStack pose, MultiBufferSource buffers, int light, float main, boolean armour) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(STRAP));
        PoseStack.Pose p = pose.last();
        float z = armour ? 3.14F : 2.34F, x = armour ? 5.14F : 4.34F, top = armour ? -1.12F : -.34F, k = -main;
        // Model space: y runs down from the shoulders, the chest faces -z, -x is the wearer's right. The band is 2.5 px wide.
        // Its texture runs 8 texels a pixel along u: row 0 the punched front, row 1 plain.
        float hip = 6.6F, low = hip + 2.9F, a = 4.05F, b = 1.45F, front = 0, plain = 20 / 64F, w = 20 / 64F;
        quad(out, p, light, 0, 0, -1, v(k * a, top, -z, 0, front + w), v(k * b, top, -z, 0, front), v(-k * x, hip, -z, .92F, front), v(-k * x, low, -z, .92F, front + w));
        quad(out, p, light, 0, -1, 0, v(k * a, top, -z, 0, plain + w), v(k * b, top, -z, 0, plain), v(k * b, top, z, .4F, plain), v(k * a, top, z, .4F, plain + w));
        quad(out, p, light, -k, 0, 0, v(-k * x, hip, -z, 0, plain), v(-k * x, low, -z, 0, plain + w), v(-k * x, low, z, .4F, plain + w), v(-k * x, hip, z, .4F, plain));
        // The back: from the shoulder down to the sheath, and from under the other arm across to its lower collar.
        quad(out, p, light, 0, 0, 1, v(k * a, top, z, 0, plain + w), v(k * b, top, z, 0, plain), v(k * .3F, 3.1F, z, .25F, plain), v(k * 2.9F, 3.6F, z, .25F, plain + w));
        quad(out, p, light, 0, 0, 1, v(-k * x, hip, z, 0, plain), v(-k * x, low, z, 0, plain + w), v(-k * -.4F, 7.6F, z, .3F, plain + w), v(-k * .2F, 5.1F, z, .3F, plain));
        // The buckle, standing off the band high on the chest, turned to lie along it.
        float along = .3F, cx = mix(k * (a + b) / 2, -k * x, along), cy = mix(top, (hip + low) / 2, along), face = -z - .16F;
        float dx = -k * x - k * (a + b) / 2, dy = (hip + low) / 2 - top, len = (float) Math.sqrt(dx * dx + dy * dy);
        dx /= len; dy /= len;
        float h = 1.25F, t = 1.5F, u = 20 / 128F, v0 = 40 / 64F, v1 = 1;
        quad(out, p, light, 0, 0, -1,
                v(cx - dx * h + dy * t, cy - dy * h - dx * t, face, 0, v0), v(cx - dx * h - dy * t, cy - dy * h + dx * t, face, 0, v1),
                v(cx + dx * h - dy * t, cy + dy * h + dx * t, face, u, v1), v(cx + dx * h + dy * t, cy + dy * h - dx * t, face, u, v0));
    }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }

    private static float[] v(float x, float y, float z, float u, float w) { return new float[] {x * PX, y * PX, z * PX, u, w}; }

    private static void quad(VertexConsumer out, PoseStack.Pose p, int light, float nx, float ny, float nz, float[]... corners) {
        for (float[] c : corners)
            out.addVertex(p.pose(), c[0], c[1], c[2]).setColor(255, 255, 255, 255).setUv(c[3], c[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(p, nx, ny, nz);
    }
}
