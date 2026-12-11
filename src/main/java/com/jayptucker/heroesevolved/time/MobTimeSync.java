package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.MobTimePayload;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Map;
import java.util.HashMap;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobTimeSync {
    private static final Map<Mob, Integer> SENT = new HashMap<>();
    /** The server tick anything was last held in time (or a mob was touched or released), or -1000. */
    private static int lastHeld = -1000;
    /**
     * How long after the last hold a mob in normal time is still sent its rate when someone starts tracking it: a client
     * that saw it held keeps its slowed clock until 40 ticks after the mob leaves its view (ClientMobTime).
     */
    private static final int RECENT_TICKS = 200;
    /** A touch or release updates the animation clock immediately, including before the next periodic tick. */
    public static void refresh(Mob mob) {
        if (mob.getServer() != null) lastHeld = mob.getServer().getTickCount();
        int interval = TemporalMobTime.interval(mob);
        PacketDistributor.sendToPlayersTrackingEntity(mob, new MobTimePayload(mob.getId(), interval));
        if (interval != 1) SENT.put(mob, interval); else SENT.remove(mob);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        // Nothing sent is off the clock and nothing can be: no need to walk every loaded entity (the usual case).
        if (SENT.isEmpty() && !TemporalMobTime.anyoneHeld()) return;
        lastHeld = event.getServer().getTickCount();
        for (var level : event.getServer().getAllLevels()) {
            if (level.players().isEmpty()) continue;
            for (var entity : level.getAllEntities()) {
                if (!(entity instanceof Mob mob)) continue;
                int interval = TemporalMobTime.interval(mob);
                int old = SENT.getOrDefault(mob, 1);
                if (old != interval) PacketDistributor.sendToPlayersTrackingEntity(mob, new MobTimePayload(mob.getId(), interval));
                if (interval != 1) SENT.put(mob, interval); else SENT.remove(mob);
            }
        }
        SENT.keySet().removeIf(mob -> mob.isRemoved() || mob.level() instanceof net.minecraft.server.level.ServerLevel level && level.players().isEmpty());
    }
    /**
     * Tells a player who starts tracking a mob its rate. Normal time (1) is what a client assumes with no packet, so it
     * is sent only shortly after time was held: every mob anyone came near was sent one, and each built a clock on the
     * client that ran every tick (December 2026 performance audit).
     */
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof Mob mob)) return;
        int interval = TemporalMobTime.interval(mob);
        if (interval == 1 && player.server.getTickCount() - lastHeld > RECENT_TICKS) return;
        PacketDistributor.sendToPlayer(player, new MobTimePayload(mob.getId(), interval));
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { SENT.clear(); lastHeld = -1000; }
}
