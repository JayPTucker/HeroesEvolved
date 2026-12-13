package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ClientStamina;
import com.jayptucker.heroesevolved.network.TimeSpeedInputPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * While you hold Between Seconds with more than one speed open (Trello #271), Shift + the mouse wheel is the speed:
 * down slows time a step further, up lets it run a step faster. A plain scroll stays the hotbar's, since players scroll
 * it in slowed time and kept changing the speed instead (December 2026). Shift is the sneak key as the player has bound
 * it. The speed and how many you have come with the stamina bar ({@link ClientStamina#timeSpeed}); the server checks
 * each notch. With only Slow open the wheel is always the hotbar's, since there is nothing to move between.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientTimeSpeed {
    private static double remainder;

    private ClientTimeSpeed() {}

    /** Whether Shift + the wheel is the speed right now. */
    public static boolean takesWheel() {
        return ClientStamina.timeSpeed() >= 0 && ClientStamina.timeSpeeds() >= 2;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!takesWheel() || mc.player == null || mc.screen != null || !mc.options.keyShift.isDown()) { remainder = 0; return; }
        double delta = event.getScrollDeltaY();
        if (!Double.isFinite(delta) || delta == 0) return;
        event.setCanceled(true);
        if (Math.signum(delta) != Math.signum(remainder)) remainder = 0;
        remainder += delta;
        int notches = Math.min(2, (int) Math.abs(remainder));
        // Up runs time faster (toward Slow), down slows it further (toward Slowest).
        for (int i = 0; i < notches; i++) PacketDistributor.sendToServer(new TimeSpeedInputPayload(delta > 0 ? -1 : 1));
        remainder = Math.copySign(Math.abs(remainder) % 1, delta);
    }
}
