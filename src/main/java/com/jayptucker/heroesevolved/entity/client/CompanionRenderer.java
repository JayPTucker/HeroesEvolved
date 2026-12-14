package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Peter at home (story/companion/CompanionEntity): the player model in his role's skin (bandaged under the torn shirt,
 * {@code tools/GenerateStoryActorTextures.java}), player-sized. Down after a killing blow he lies on his back, as any
 * downed guardian does (gifted/GuardianDown).
 */
public final class CompanionRenderer extends HumanoidMobRenderer<CompanionEntity, PlayerModel<CompanionEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[CompanionEntity.Role.values().length];

    static {
        for (CompanionEntity.Role role : CompanionEntity.Role.values())
            SKINS[role.ordinal()] = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + role.skin + ".png");
    }

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), .5F);
    }

    /** Player-sized, as a player is drawn (the player renderer's own 15/16). */
    @Override protected void scale(CompanionEntity companion, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    @Override public ResourceLocation getTextureLocation(CompanionEntity companion) { return SKINS[companion.role().ordinal()]; }
}
