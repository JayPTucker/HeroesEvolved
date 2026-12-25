package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.network.SunLeanPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells the server where this player's own sun is, when a shader pack draws it off the game's path ({@code helix/EclipseGlasses}). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SunLeanClient {
    /** What the server was last told: it takes every sun to be the game's own till it hears otherwise. */
    private static float told;

    private SunLeanClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getConnection() == null || mc.level.getGameTime() % 20 != 0) return;
        float lean = IrisLink.shadersOn() ? IrisLink.sunPathRotation() : 0;
        if (lean == told) return;
        told = lean;
        PacketDistributor.sendToServer(new SunLeanPayload(lean));
    }

    @SubscribeEvent
    public static void left(ClientPlayerNetworkEvent.LoggingOut event) { told = 0; }
}
