package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.entity.TemporalEchoEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders an echo with Minecraft's standard player model and captured skin, in the armour and held items the player had
 * when the snapshot was made (synced for drawing only: {@code TemporalEchoEntity.dress}).
 */
public final class TemporalEchoRenderer
        extends HumanoidMobRenderer<TemporalEchoEntity, PlayerModel<TemporalEchoEntity>> {
    public TemporalEchoRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(TemporalEchoEntity echo) {
        GameProfile profile = new GameProfile(
                echo.getProfileId(),
                echo.getProfileName()
        );
        // getOrLoad requests the captured player's skin when it is not in
        // this client's cache yet. The fallback keeps the renderer safe while
        // that asynchronous lookup finishes.
        return Minecraft.getInstance().getSkinManager()
                .getOrLoad(profile)
                .getNow(Minecraft.getInstance().getSkinManager()
                        .getInsecureSkin(profile))
                .texture();
    }
}
