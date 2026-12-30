package com.jayptucker.heroesevolved.effects;

import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Makes an entity glow through walls for one viewer only, for a while.
 *
 * <p>The viewer is sent a private copy of the entity's shared-flags byte
 * with the glowing bit set. The server re-sends the real flags whenever
 * they change, so a glow is sent again when they do, and the real flags
 * are restored when a glow ends.</p>
 *
 * <p>Every glow was re-sent every 5 ticks, changed or not (a sonic sweep glows every creature in 32 blocks; December
 * 2026 performance audit). Now it is re-sent the tick the real flags change and the tick after (the entity's tracker
 * sends them on the next tick, before this runs), and at once when the entity comes back into view ({@link #tracked}),
 * and every {@link #BACKSTOP_TICKS} in case the viewer was sent the real flags some other way.</p>
 */
public final class PrivateGlow {
    private static final int BACKSTOP_TICKS = 20;
    private static final Map<Key, Glow> GLOWS = new HashMap<>();

    private PrivateGlow() {
    }

    public static void glow(ServerPlayer viewer, Entity entity, int durationTicks) {
        if (viewer == entity) {
            return;
        }
        long now = viewer.serverLevel().getGameTime(), until = now + durationTicks;
        Key key = new Key(viewer.getUUID(), entity.getId());
        Glow existing = GLOWS.get(key);
        if (existing != null) {
            existing.until = Math.max(until, existing.until);
            return;
        }
        Glow glow = new Glow(entity, until);
        glow.real = flags(entity, false);
        glow.sentAt = now;
        // Once more next tick, after the tracker has sent any change made this tick.
        glow.again = 1;
        GLOWS.put(key, glow);
        sendFlags(viewer, entity, true);
    }

    /** For the tests: whether {@code entity} shows for {@code viewer}. */
    public static boolean shows(ServerPlayer viewer, Entity entity) { return GLOWS.containsKey(new Key(viewer.getUUID(), entity.getId())); }

    /** {@code viewer} started tracking {@code entity} again and was sent its real flags: send the glow again this tick. */
    public static void tracked(ServerPlayer viewer, Entity entity) {
        Glow glow = GLOWS.get(new Key(viewer.getUUID(), entity.getId()));
        if (glow != null) glow.again = Math.max(glow.again, 1);
    }

    public static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        Iterator<Map.Entry<Key, Glow>> iterator = GLOWS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Key, Glow> entry = iterator.next();
            ServerPlayer viewer = server.getPlayerList().getPlayer(entry.getKey().viewerId);
            Glow glow = entry.getValue();
            if (viewer == null) {
                iterator.remove();
                continue;
            }

            boolean gone = glow.entity.isRemoved()
                    || glow.entity.level() != viewer.level();
            if (gone || gameTime >= glow.until) {
                iterator.remove();
                if (!gone) {
                    sendFlags(viewer, glow.entity, false);
                }
            } else {
                byte real = flags(glow.entity, false);
                if (real != glow.real) {
                    glow.real = real;
                    glow.again = 2;
                }
                if (glow.again > 0 || gameTime - glow.sentAt >= BACKSTOP_TICKS || gameTime < glow.sentAt) {
                    if (glow.again > 0) glow.again--;
                    glow.sentAt = gameTime;
                    sendFlags(viewer, glow.entity, true);
                }
            }
        }
    }

    /** Ends every glow a viewer sees, restoring the real flags. */
    public static void clearFor(ServerPlayer viewer) {
        Iterator<Map.Entry<Key, Glow>> iterator = GLOWS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Key, Glow> entry = iterator.next();
            if (entry.getKey().viewerId.equals(viewer.getUUID())) {
                if (!entry.getValue().entity.isRemoved()) {
                    sendFlags(viewer, entry.getValue().entity, false);
                }
                iterator.remove();
            }
        }
    }

    private static void sendFlags(ServerPlayer viewer, Entity entity, boolean reveal) {
        // Data id 0 is Entity's shared-flags byte.
        viewer.connection.send(new ClientboundSetEntityDataPacket(entity.getId(),
                List.of(new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, flags(entity, reveal)))));
    }

    /** The entity's shared-flags byte as its getters read now, with the glowing bit forced on when {@code reveal}. */
    private static byte flags(Entity entity, boolean reveal) {
        byte flags = 0;
        if (entity.isOnFire()) {
            flags |= 1;
        }
        if (entity.isShiftKeyDown()) {
            flags |= 1 << 1;
        }
        if (entity.isSprinting()) {
            flags |= 1 << 3;
        }
        if (entity.isSwimming()) {
            flags |= 1 << 4;
        }
        if (entity.isInvisible()) {
            flags |= 1 << 5;
        }
        if (reveal || entity.isCurrentlyGlowing()) {
            flags |= 1 << 6;
        }
        if (entity instanceof LivingEntity living && living.isFallFlying()) {
            flags |= (byte) (1 << 7);
        }
        return flags;
    }

    private record Key(UUID viewerId, int entityId) {
    }

    private static final class Glow {
        final Entity entity;
        long until;
        /** The real flags when last looked at, when the glow was last sent, and how many more ticks to send it. */
        byte real;
        long sentAt = -1000;
        int again;

        Glow(Entity entity, long until) {
            this.entity = entity;
            this.until = until;
        }
    }
}
