package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Which bodies this client knows are supercharged ({@code combat/Supercharge}), since when and until when. The lightning
 * ({@code effects/setpiece/SuperchargeArt}) and the sheen under it ({@link SuperchargeField}) read it every frame.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientSupercharge {
    public record Charged(long start, long until) {}

    private static final Map<Integer, Charged> CHARGED = new HashMap<>();

    private ClientSupercharge() {}

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    public static void supercharged(int entity, int ticks) {
        if (ticks <= 0) { CHARGED.remove(entity); return; }
        Charged old = CHARGED.get(entity);
        CHARGED.put(entity, new Charged(old != null ? old.start : now(), now() + ticks));
    }

    /** This body's supercharge, or null. */
    public static Charged of(int entity) {
        Charged c = CHARGED.get(entity);
        if (c == null) return null;
        if (now() > c.until + 2) { CHARGED.remove(entity); return null; }
        return c;
    }

    public static Map<Integer, Charged> charged() { return CHARGED; }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { forget(); }

    /**
     * Entity ids belong to one world: leaving it (another dimension) forgets everything, and the server resends what the
     * new one holds. The old level unloads while the client handles the change, before any packet for the new one.
     */
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) forget();
    }

    private static void forget() {
        CHARGED.clear();
        SuperchargeField.forget();
    }
}
