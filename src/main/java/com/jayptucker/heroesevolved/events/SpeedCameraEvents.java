package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Keep native speed attributes from turning the camera into an extreme fisheye. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SpeedCameraEvents {
    @SubscribeEvent public static void fov(ComputeFovModifierEvent event) {
        var speed = event.getPlayer().getAttribute(Attributes.MOVEMENT_SPEED);
        // A Redshift's view opens as they gather speed, as far as their Speed view setting says.
        if (speed != null && speed.hasModifier(com.jayptucker.heroesevolved.redshift.Run.STRIDE) && event.getPlayer() instanceof net.minecraft.client.player.LocalPlayer me)
            event.setNewFovModifier(Math.min(com.jayptucker.heroesevolved.client.effects.RedshiftView.widest(me), event.getNewFovModifier()));
        else if (speed != null && speed.hasModifier(SpeedService.STRIDE))
            event.setNewFovModifier(Math.min(1.12F, event.getNewFovModifier()));
        // Somebody Guynorman holds still sees what is coming at them, not the inside of a telescope.
        else if (speed != null && speed.hasModifier(com.jayptucker.heroesevolved.guynorman.GuyFight.STOPPED))
            event.setNewFovModifier(Math.max(.94F, event.getNewFovModifier()));
    }
}
