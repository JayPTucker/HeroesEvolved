package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Someone who dies fighting the Dragon or Sylar in the End (the user, December 22, 2026: "make sure if a player dies in the
 * boss fight, they do not lose their items and just spawn at the area they need to in the end and 1 of their 3 lives is
 * removed"). The life is {@code combat/BossLives}'s; the rest is here. Everything they carry stays on them, each thing in its
 * own slot and their experience with it, as it would with the keepInventory rule (mixin/KeepsBelongingsMixin); they wake at
 * the refuge on the island's edge, a few steps from the fight, wherever their bed is; and the fight waits for them.
 *
 * <p>Who has fallen is saved with the End ({@link EndData#fallen}), so a server that stops while they look at the death screen
 * still gives everything back. What another mod drops for them (its own slots) is caught by {@link EndEvents#drops}.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FallenFighter {
    /** How long the fight waits for someone who has fallen before it counts them gone. */
    public static final int WAITS = 1200;
    /** When each fell, in server ticks: only for the waiting. */
    private static final Map<UUID, Integer> SINCE = new HashMap<>();

    private FallenFighter() {}

    /** {@code p} has died in the finale and it cost a life ({@code combat/BossLives.died}): nothing of theirs is dropped. */
    public static void fell(ServerPlayer p) {
        EndData data = EndData.get(p.getServer());
        data.fallen.add(p.getUUID());
        data.changed();
        SINCE.put(p.getUUID(), p.getServer().getTickCount());
    }

    /** Whether {@code p}, dead now, keeps everything they carry. */
    public static boolean keeps(Player p) {
        return p instanceof ServerPlayer s && s.isDeadOrDying() && s.getServer() != null && EndData.get(s.getServer()).fallen.contains(s.getUUID());
    }

    /** Is anyone in {@code ids} on their way back into the fight? It neither ends without them nor mends meanwhile. */
    public static boolean returning(net.minecraft.server.MinecraftServer server, Iterable<UUID> ids) {
        for (UUID id : ids) {
            Integer since = SINCE.get(id);
            if (since != null && server.getTickCount() - since < WAITS) return true;
        }
        return false;
    }
    /** They stand in the fight again. */
    static void back(UUID id) { SINCE.remove(id); }

    /** A death is judged afresh each time: one that something undid must not cover the next. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void dying(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.getServer() != null) forget(p);
    }

    /** They wake at the refuge while the End is still to be won. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void wakes(PlayerRespawnPositionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !keeps(p)) return;
        EndData data = EndData.get(p.getServer());
        ServerLevel end = p.getServer().getLevel(Level.END);
        if (end == null || data.completed || com.jayptucker.heroesevolved.newworld.NewWorld.crossed(p)) return;
        Vec3 at = refuge(end, data, p);
        Vec3 in = EndGeometry.center(data.floor).subtract(at);
        event.setDimensionTransition(new DimensionTransition(end, at, Vec3.ZERO, SealGeometry.yaw(in), 0,
                event.getDimensionTransition().missingRespawnBlock(), event.getDimensionTransition().postDimensionTransition()));
    }

    @SubscribeEvent
    public static void woke(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !EndData.get(p.getServer()).fallen.contains(p.getUUID())) return;
        forget(p);
        if (p.level().dimension().equals(Level.END))
            p.sendSystemMessage(Component.translatable("endgame.heroesevolved.woke").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { SINCE.clear(); }

    private static void forget(ServerPlayer p) {
        EndData data = EndData.get(p.getServer());
        if (data.fallen.remove(p.getUUID())) data.changed();
    }

    /** Clear ground at the refuge for {@code p}: it may have been built over, or given back to the island since. */
    static Vec3 refuge(ServerLevel level, EndData data, ServerPlayer p) {
        Vec3 at = data.refuge.add(0, 1, 4);
        for (int radius = 0; radius <= 8; radius++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
            BlockPos column = BlockPos.containing(at.add(dx, 0, dz));
            level.getChunk(column);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            if (y < 40 || y > level.getMaxBuildHeight() - 3) continue;
            Vec3 there = new Vec3(column.getX() + .5, y + .05, column.getZ() + .5);
            if (level.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(there))) return there;
        }
        return at;
    }
}
