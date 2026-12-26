package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.SmokePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;

/** What this client knows of the place where the light came down ({@code reborn/Smoke}), for the drawing of it ({@code client/effects/setpiece/CrashArt}). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CrashClient {
    private static SmokePayload smoke = SmokePayload.NONE;

    private CrashClient() {}

    public static void heard(SmokePayload payload) { smoke = payload; }

    /** The smoke this player can see from where they are, or null. */
    public static @Nullable SmokePayload smoke() {
        LocalPlayer p = Minecraft.getInstance().player;
        return smoke.thick() <= 0 || p == null || p.level().dimension() != NewWorld.WORLD ? null : smoke;
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { smoke = SmokePayload.NONE; }
}
