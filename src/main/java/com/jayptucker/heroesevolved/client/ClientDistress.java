package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.DistressPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Distress flares burning over villages in trouble ({@link DistressPayload}), drawn every frame by
 * {@code VillageArt.flares} however far off they are. The server re-sends each every five seconds; one not heard of
 * for fifteen has gone. One that ends with an outcome burns on for {@link #ENDING} ticks while it bursts all clear,
 * amber, or goes dark.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientDistress {
    /**
     * One flare: where, which kind of trouble (its colour), when it was first and last heard of, and once it has ended,
     * how ({@code outcome}: {@code VillageMemory.Outcome} ordinal + 1) and when ({@code ended}, -1 while it burns).
     */
    public record Flare(UUID id, Vec3 at, int kind, long since, long heard, int outcome, long ended) {
        public boolean ending() { return outcome > 0; }
    }

    private static final Map<UUID, Flare> FLARES = new HashMap<>();
    private static ClientLevel world;
    static final int STALE = 300;
    /** How long a flare's ending plays: the bursts, then the column fading out. */
    public static final int ENDING = 140;

    private ClientDistress() {}

    public static void accept(DistressPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        Flare old = FLARES.get(p.id());
        if (!p.live()) {
            if (p.outcome() <= 0) FLARES.remove(p.id());
            // Its ending: drawn as a flare that has been burning a while (no climb-in), from now.
            else FLARES.put(p.id(), new Flare(p.id(), p.at(), p.kind(), old != null ? old.since() : now - 40, now, p.outcome(), now));
            return;
        }
        if (old != null && old.ending()) return;
        FLARES.put(p.id(), new Flare(p.id(), p.at(), p.kind(), old != null ? old.since() : now, now, 0, -1));
    }

    public static Iterable<Flare> all() { return FLARES.values(); }

    public static boolean any() { return !FLARES.isEmpty(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { FLARES.clear(); world = level; }
        if (level != null) FLARES.values().removeIf(f -> f.ending() ? level.getGameTime() - f.ended() > ENDING
                : level.getGameTime() - f.heard() > STALE);
    }
}
