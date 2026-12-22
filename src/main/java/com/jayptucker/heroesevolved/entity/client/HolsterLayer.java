package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.weapons.Holstered;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A holstered gun on the right hip, barrel down along the thigh and grip up by the hand, so you can see they're armed
 * before they draw (the Last Day's agents until the fight starts, a town's police all day).
 */
final class HolsterLayer<T extends LivingEntity & Holstered> extends RenderLayer<T, PlayerModel<T>> {
    private final ItemInHandRenderer items;

    HolsterLayer(RenderLayerParent<T, PlayerModel<T>> parent, ItemInHandRenderer items) {
        super(parent);
        this.items = items;
    }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, T wearer, float limbSwing, float limbAmount, float partial,
                                 float age, float yaw, float pitch) {
        ItemStack gun = wearer.holstered();
        if (gun.isEmpty() || !wearer.showsHolster()) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        // Held as a right hand would hold it with the arm swung back level: the same transform the held-item layer
        // uses, less the arm's own swing, puts the grip at the hand and the barrel straight down. The pivot is set so
        // the grip lands at the right hip, just outside the jacket; it sways a little with the leg's stride.
        float stride = getParentModel().rightLeg.xRot * 0.25F;
        pose.translate(-4.3F / 16F, 9.4F / 16F, -0.66F);
        pose.mulPose(Axis.XP.rotation(stride));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(1F / 16F, 0.125F, -0.625F);
        pose.scale(0.85F, 0.85F, 0.85F);
        items.renderItem(wearer, gun, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
        pose.popPose();
    }
}
