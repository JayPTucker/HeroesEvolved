package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Noonday's guards: a slate field coat, an orange band and a peaked cap ({@code tools/generate-outpost-art.py}), a pistol on the hip until it is drawn. */
public final class MeridianGuardRenderer extends HumanoidMobRenderer<MeridianGuard, PlayerModel<MeridianGuard>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[MeridianGuard.LOOKS];
    static {
        for (int i = 0; i < SKINS.length; i++)
            SKINS[i] = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/meridian_guard_" + i + ".png");
    }

    public MeridianGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false) {
            @Override public void setupAnim(MeridianGuard guard, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
                rightArmPose = guard.aiming() ? HumanoidModel.ArmPose.CROSSBOW_HOLD
                        : guard.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
                leftArmPose = HumanoidModel.ArmPose.EMPTY;
                super.setupAnim(guard, limbSwing, limbAmount, age, yaw, pitch);
            }
        }, .5F);
        addLayer(new HolsterLayer<>(this, context.getItemInHandRenderer()));
    }

    /** Player-sized. */
    @Override protected void scale(MeridianGuard guard, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    @Override public ResourceLocation getTextureLocation(MeridianGuard guard) { return SKINS[guard.look()]; }
}
