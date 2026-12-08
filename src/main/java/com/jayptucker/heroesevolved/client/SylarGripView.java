package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SylarGripPayload;
import com.jayptucker.heroesevolved.story.sylar.SylarGrip;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Held by the throat in "too fast" ({@code story/sylar/SylarDrain}), seen from inside: every tick, from the server's
 * {@link SylarGripPayload} and the shared {@link SylarGrip} timing, it tells {@link DazeView} where this player's feet go
 * next (their own move, so the view stays smooth; the Last Day's snatch taught that), that the eyes are drawn to his, and
 * how tight the grip is (the swim, the dark red edges). Once he has let go and the choke has eased, it lets go of
 * {@link DazeView} too, so nothing else that drives it is overruled.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SylarGripView {
    private static SylarGripPayload grip = SylarGripPayload.NONE;
    /** Whether this view set {@link DazeView}'s grip this tick, so it clears only what it set. */
    private static boolean driving;

    private SylarGripView() {}

    public static void receive(SylarGripPayload payload) {
        grip = payload.start() < 0 ? SylarGripPayload.NONE : payload;
        if (payload.start() < 0) clear();
    }

    /** Whether this player is in his grip now. */
    public static boolean held() { return grip.start() >= 0 && DazeView.held; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (grip.start() < 0 || mc.level == null || mc.player == null) { if (driving) clear(); return; }
        long now = mc.level.getGameTime();
        float t = now - grip.start();
        float drain = grip.drain() < 0 ? -1 : grip.drain() - grip.start();
        float release = grip.release() < 0 ? -1 : grip.release() - grip.start();
        if (release >= 0 && t > release + SylarGrip.EASE) { grip = SylarGripPayload.NONE; clear(); return; }
        boolean holding = release < 0 || t < release;
        driving = true;
        DazeView.held = holding;
        DazeView.heldAt = holding ? SylarGrip.held(grip.from(), grip.hold(), t + 1) : null;
        Entity sylar = mc.level.getEntity(grip.sylar());
        DazeView.lookAt = holding && sylar != null ? sylar.getEyePosition() : null;
        DazeView.strangled = SylarGrip.choke(t, drain, release);
    }

    private static void clear() {
        driving = false;
        DazeView.held = false;
        DazeView.heldAt = null;
        DazeView.lookAt = null;
        DazeView.strangled = 0;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        grip = SylarGripPayload.NONE;
        if (driving) clear();
    }
}
