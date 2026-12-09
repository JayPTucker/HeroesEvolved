package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Other players the server holds flat lie flat here too ({@code motion/LaidFlat}). A remote body works its pose out
 * again every tick, or takes it only from the server, which never sends a forced one, so both the forced pose and the
 * pose are put back each tick for as long as it lasts. The local player is left to
 * whatever laid it down ({@link DazeView}, the Last Day's cinematic, an intro), which already lays its own view down.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LaidFlatClient {
    private static final Set<Integer> FLAT = new HashSet<>();
    private static ClientLevel world;

    private LaidFlatClient() {}

    public static void set(int id, boolean flat) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { FLAT.clear(); world = mc.level; }
        if (flat) { FLAT.add(id); apply(mc, id); return; }
        if (FLAT.remove(id) && mc.level != null && mc.level.getEntity(id) instanceof Player p && p != mc.player) {
            if (p.getForcedPose() == Pose.SLEEPING) p.setForcedPose(null);
            if (p.getPose() == Pose.SLEEPING) p.setPose(Pose.STANDING);
        }
    }

    public static boolean flat(Entity entity) { return entity.level() == world && FLAT.contains(entity.getId()); }

    private static void apply(Minecraft mc, int id) {
        if (!(mc.level != null && mc.level.getEntity(id) instanceof Player p) || p == mc.player) return;
        // The forced pose for anything that works the pose out again; the pose itself for a body that only takes it
        // from the server, which never sent one.
        if (p.getForcedPose() != Pose.SLEEPING) p.setForcedPose(Pose.SLEEPING);
        if (p.getPose() != Pose.SLEEPING) p.setPose(Pose.SLEEPING);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre event) {
        if (FLAT.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { FLAT.clear(); world = mc.level; return; }
        for (int id : FLAT) apply(mc, id);
    }

    /**
     * A body that leaves this world is forgotten: a respawned player comes back with the same entity id, and was drawn
     * lying down while standing until they logged out and in. If it comes back into sight still flat, the server says
     * so again ({@code LaidFlat.tracking}).
     */
    @SubscribeEvent
    public static void left(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && !FLAT.isEmpty()) FLAT.remove(event.getEntity().getId());
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { FLAT.clear(); world = null; }
}
