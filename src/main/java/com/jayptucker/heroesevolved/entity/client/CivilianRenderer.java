package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Odessa's people, drawn as people: the player model in one of {@link CivilianEntity#LOOKS} everyday skins
 * ({@code tools/GenerateCivilianSkins.java}), with the Last Day's dust and blood once the wave has gone over them and
 * frost when they're sealed in a frosted pod.
 */
public final class CivilianRenderer extends HumanoidMobRenderer<CivilianEntity, PlayerModel<CivilianEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[CivilianEntity.LOOKS];

    static {
        for (int i = 0; i < SKINS.length; i++)
            SKINS[i] = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, String.format("textures/entity/civilian/civilian_%02d.png", i));
    }

    public CivilianRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), .5F);
        addLayer(com.jayptucker.heroesevolved.render.LastDayGrimeLayer.players(this));
        addLayer(com.jayptucker.heroesevolved.render.PodFrostLayer.civilians(this));
    }

    /** Player-sized, as a player is drawn (the player renderer's own 15/16), so they fit a pod as a player does. */
    @Override protected void scale(CivilianEntity civilian, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    @Override public ResourceLocation getTextureLocation(CivilianEntity civilian) { return SKINS[civilian.look()]; }

    /** A texture for look {@code look}, for stand-ins drawn without an entity. */
    public static ResourceLocation skin(int look) { return SKINS[Math.floorMod(look, SKINS.length)]; }
}
