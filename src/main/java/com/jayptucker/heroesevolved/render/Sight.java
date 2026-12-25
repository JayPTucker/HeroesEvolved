package com.jayptucker.heroesevolved.render;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * How much of the sky the eyes behind the camera see. The game draws no sky at all for somebody blind or in the Warden's dark, but
 * what we draw over it knows nothing of that: whoever stared at an Eclipse went blind and still had the sun burning in front of them
 * (December 2026). Whatever is drawn in the sky takes its strength times this.
 */
final class Sight {
    private Sight() {}

    /** 1 with clear eyes, 0 when blind, coming back over blindness's last second as the game's own fog does. */
    static float ofTheSky(Minecraft minecraft, float partialTick) {
        if (!(minecraft.gameRenderer.getMainCamera().getEntity() instanceof LivingEntity body)) return 1;
        MobEffectInstance blind = body.getEffect(MobEffects.BLINDNESS), dark = body.getEffect(MobEffects.DARKNESS);
        float sight = blind == null ? 1 : blind.isInfiniteDuration() ? 0 : 1 - Mth.clamp((blind.getDuration() - partialTick) / 20, 0, 1);
        return dark == null ? sight : sight * (1 - dark.getBlendFactor(body, partialTick));
    }
}
