package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endportal.Plunge;
import com.jayptucker.heroesevolved.endportal.PortalPact;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The End's fight takes somebody with Space-Time, as opening its portal does (the user, December 24, 2026: "Space time user is
 * required to fight the end battle"): only they can undo how it ends ({@link Undone}). Without one on the island the Dragon
 * circles, harming nobody and unharmed, and Sylar doesn't come back for a second try; everyone there is told whom they are
 * waiting for. It is asked as a fight begins: once it has, whoever it needs can drop out of it and somebody plays their part
 * ({@link Understudy}). The same switch lets a group do without as at the ring ({@link PortalPact#time}: on unless an admin says so).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeNeeded {
    /** How long before somebody is told again, in ticks. */
    private static final int AGAIN = 20 * 20;
    private static final Map<UUID, Integer> TOLD = new HashMap<>();

    private TimeNeeded() {}

    /** Whether {@code p} is somebody it can begin with: in the End, able to fight there, with Space-Time of their own. */
    static boolean bends(ServerPlayer p) { return EndBattle.eligible(p) && SpaceTimeService.awakened(p); }

    /** Whether a fight may begin with whoever is in the End now. */
    public static boolean enough(ServerLevel end) {
        return !PortalPact.get(end.getServer()).time() || end.players().stream().anyMatch(TimeNeeded::bends);
    }

    /** {@link #enough}; if not, each of {@code people} is told why, now and then ({@code sylar}: it is him they came for). */
    static boolean may(ServerLevel end, Collection<ServerPlayer> people, boolean sylar) {
        if (enough(end)) return true;
        // (Not while the portal is still bringing somebody.)
        for (ServerPlayer p : people) if (!Plunge.crossing(p)) refuse(p, sylar);
        return false;
    }

    private static void refuse(ServerPlayer p, boolean sylar) {
        int now = p.server.getTickCount();
        Integer told = TOLD.get(p.getUUID());
        if (told != null && now - told < AGAIN && now >= told) return;
        TOLD.put(p.getUUID(), now);
        Component line = Component.translatable("endgame.heroesevolved.time_needed" + (sylar ? ".sylar" : ""));
        p.sendSystemMessage(line.copy().withStyle(ChatFormatting.GOLD));
        p.displayClientMessage(line.copy().withStyle(ChatFormatting.GOLD), true);
    }

    /** The Dragon has nobody to fight yet: it goes round and round up there, and neither lands nor breathes on anyone. */
    static void circle(EnderDragon dragon) {
        var phases = dragon.getPhaseManager();
        if (phases.getCurrentPhase().getPhase() != EnderDragonPhase.HOLDING_PATTERN && phases.getCurrentPhase().getPhase() != EnderDragonPhase.DYING) phases.setPhase(EnderDragonPhase.HOLDING_PATTERN);
    }

    /** For the console, while no fight is on: whom it is waiting for, or nothing. */
    static String status(MinecraftServer server) {
        ServerLevel end = server.getLevel(net.minecraft.world.level.Level.END);
        return !PortalPact.get(server).time() ? "" : end != null && enough(end) ? " Somebody with Space-Time is in the End." : " It begins once somebody with Space-Time is in the End (the End portal's row: Without Space-Time). Start doesn't ask.";
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { TOLD.clear(); }
}
