package com.jayptucker.heroesevolved.telepathy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A puppeteer speaks through the body they hold: while a telepath works a body with Puppet, their microphone is heard
 * from its mouth by everyone near it, and not at all from their own entranced body. A zombie talks in your voice; a
 * possessed friend says what you say (and their own voice still comes out too, protesting). The server works out who is
 * near each body once a tick ({@link #compute}, {@link #publish}); {@link MindVoice} reads the snapshot on the voice
 * chat's thread, sends the voice from the mouth and cancels the ordinary broadcast. No voice chat imports, so the rules
 * are tested directly.
 */
public final class PuppetVoice {
    /** A thrown voice: heard by {@code listeners}, from {@code mouth}, over {@code range} blocks. */
    public record Thrown(Vec3 mouth, List<UUID> listeners, double range) {}

    private static volatile Map<UUID, Thrown> thrown = Map.of();

    private PuppetVoice() {}

    /** Every listener within voice range of the body's mouth, in its level: never the puppeteer, never a spectator. */
    public static Thrown compute(ServerPlayer puppeteer, LivingEntity body, double range) {
        Vec3 mouth = body.getEyePosition();
        List<UUID> listeners = new ArrayList<>();
        for (ServerPlayer listener : body.level().getEntitiesOfClass(ServerPlayer.class, body.getBoundingBox().inflate(range)))
            if (listener != puppeteer && !listener.isSpectator() && listener.getEyePosition().distanceToSqr(mouth) <= range * range)
                listeners.add(listener.getUUID());
        return new Thrown(mouth, List.copyOf(listeners), range);
    }

    public static void publish(Map<UUID, Thrown> next) {
        thrown = next.isEmpty() ? Map.of() : Map.copyOf(next);
    }

    /** Where this speaker's voice is coming from now, or null when they aren't speaking through a body. */
    public static Thrown of(UUID speaker) { return thrown.get(speaker); }

    public static void clear() { thrown = Map.of(); }

    /** The puppeteer let go: their voice is their own again at once, not at the next tick. */
    public static void drop(UUID speaker) {
        Map<UUID, Thrown> now = thrown;
        if (!now.containsKey(speaker)) return;
        Map<UUID, Thrown> next = new HashMap<>(now);
        next.remove(speaker);
        publish(next);
    }

    /** For building a snapshot. */
    static Map<UUID, Thrown> collector() { return new HashMap<>(); }
}
