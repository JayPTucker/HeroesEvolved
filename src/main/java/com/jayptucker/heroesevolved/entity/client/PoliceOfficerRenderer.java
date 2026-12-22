package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.PoliceOfficerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** A town's police: people in a navy uniform and cap ({@code tools/GenerateCivilianSkins.java}), a pistol on the hip until it is drawn. */
public final class PoliceOfficerRenderer extends HumanoidMobRenderer<PoliceOfficerEntity, PlayerModel<PoliceOfficerEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[PoliceOfficerEntity.LOOKS];
    static {
        for (int i = 0; i < SKINS.length; i++)
            SKINS[i] = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/officer/officer_" + i + ".png");
    }

    public PoliceOfficerRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false) {
            @Override public void setupAnim(PoliceOfficerEntity officer, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
                rightArmPose = officer.aiming() ? HumanoidModel.ArmPose.CROSSBOW_HOLD
                        : officer.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
                leftArmPose = HumanoidModel.ArmPose.EMPTY;
                super.setupAnim(officer, limbSwing, limbAmount, age, yaw, pitch);
            }
        }, .5F);
        addLayer(new HolsterLayer<>(this, context.getItemInHandRenderer()));
    }

    /** Player-sized, as Odessa's people are. */
    @Override protected void scale(PoliceOfficerEntity officer, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    @Override public ResourceLocation getTextureLocation(PoliceOfficerEntity officer) { return SKINS[officer.look()]; }
}
