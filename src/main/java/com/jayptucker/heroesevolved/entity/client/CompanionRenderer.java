package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Peter and Claire at home (story/companion/CompanionEntity): the player model in what each has on
 * ({@link CompanionEntity#skin}, {@code tools/generate-companion-skins.py}), Claire slim-armed, player-sized. Down after a killing blow he lies on his back, as any
 * downed guardian does (gifted/GuardianDown).
 */
public final class CompanionRenderer extends HumanoidMobRenderer<CompanionEntity, PlayerModel<CompanionEntity>> {
    /** Each role's two outfits: what they were saved in, and what they change into at home. */
    private static final ResourceLocation[][] SKINS = new ResourceLocation[CompanionEntity.Role.values().length][];

    static {
        for (CompanionEntity.Role role : CompanionEntity.Role.values())
            SKINS[role.ordinal()] = new ResourceLocation[] {skin(role.skin), skin(role.homeSkin)};
    }

    private static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png");
    }

    private final PlayerModel<CompanionEntity> wide, slim;

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), .5F);
        wide = model;
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override public void render(CompanionEntity companion, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model = companion.role() == CompanionEntity.Role.CLAIRE ? slim : wide;
        super.render(companion, yaw, partial, pose, buffers, light);
    }

    /** Player-sized, as a player is drawn (the player renderer's own 15/16). */
    @Override protected void scale(CompanionEntity companion, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    @Override public ResourceLocation getTextureLocation(CompanionEntity companion) { return SKINS[companion.role().ordinal()][companion.changed() ? 1 : 0]; }
}
