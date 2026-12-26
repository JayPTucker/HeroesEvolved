package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.WornOutPayload;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Two days worn out (docs/volume-two-chapter-two.md): whoever held the shield up has a third of their stamina for a day and two thirds for the next, it comes back half as fast, and
 * their Super doesn't answer. Their hands shake and their light flickers ({@code client/WornOutClient}), and the Endborn come for them on both nights
 * ({@code nights/Nights}, {@code nights/NightHunt}), so that for once it is up to everybody else.
 * <p>
 * It is counted for each of them, in ticks they still have to rest, and only while they are here; a night that is slept through counts whole.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Worn {
    /** How long it is, and when the worse half of it is over: ticks. */
    public static final int LASTS = (int) (2 * Days.DAY), HALF = (int) Days.DAY;
    /** What is left of their stamina bar on the first day and on the second, and of how fast it fills. */
    public static final double FIRST = 1 / 3D, SECOND = 2 / 3D, RECOVERY = .5;
    /** How often it is counted, in ticks. */
    private static final int COUNTS = 20;

    private Worn() {}

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** Ticks {@code p} still has to rest, 0 for somebody who is well. */
    public static int left(ServerPlayer p) { return RebornData.get(p.server).worn.getOrDefault(p.getUUID(), 0); }
    /** 0 well, 1 on the first day of it, 2 on the second. */
    public static int stage(ServerPlayer p) { return stage(left(p)); }
    static int stage(int left) { return left <= 0 ? 0 : left > HALF ? 1 : 2; }
    public static boolean out(ServerPlayer p) { return left(p) > 0; }
    /** What a stage leaves of the stamina bar ({@code energy/PlayerEnergyService}; the client draws the rest of it empty). */
    public static double share(int stage) { return stage == 1 ? FIRST : stage == 2 ? SECOND : 1; }
    public static double maximum(ServerPlayer p) { return share(stage(p)); }
    public static double recovery(ServerPlayer p) { return out(p) ? RECOVERY : 1; }

    /** Who is worn out, and for how much longer, for the console. */
    public static String describe(MinecraftServer server) {
        List<String> who = new ArrayList<>();
        RebornData.get(server).worn.forEach((id, left) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            who.add((p == null ? Reborn.cast(server).getOrDefault(id, "somebody") + " (away)" : p.getGameProfile().getName()) + ", " + minutes(left) + " min left");
        });
        return String.join("; ", who);
    }
    private static int minutes(int left) { return Mth.ceil(left / 1200F); }

    // ------------------------------------------------------------------
    // Changed
    // ------------------------------------------------------------------

    /** {@code p} has given all they had. */
    public static void out(ServerPlayer p, int left) {
        RebornData data = RebornData.get(p.server);
        int was = stage(p);
        if (left <= 0) data.worn.remove(p.getUUID()); else data.worn.put(p.getUUID(), left);
        data.setDirty();
        int now = stage(p);
        if (now == was) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new WornOutPayload(p.getId(), now));
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.worn." + now).withStyle(now == 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        if (was == 0) PlayerEnergyService.consumeUpTo(p, PlayerEnergyService.getEnergy(p));
    }

    /** Nobody is, any more: the story is before it again. */
    static void over(MinecraftServer server) {
        RebornData data = RebornData.get(server);
        for (UUID id : List.copyOf(data.worn.keySet())) { ServerPlayer p = server.getPlayerList().getPlayer(id); if (p != null) out(p, 0); }
        if (!data.worn.isEmpty()) { data.worn.clear(); data.setDirty(); }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % COUNTS == 7 && !RebornData.get(server).worn.isEmpty()) rests(server.getPlayerList().getPlayers(), COUNTS);
    }
    /** So many ticks go by for {@code here}. */
    static void rests(List<ServerPlayer> here, int ticks) { for (ServerPlayer p : here) { int left = left(p); if (left > 0) out(p, left - ticks); } }

    /** A night slept through counts whole. (Last, so that it is the morning everybody else has settled on.) */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void slept(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long passed = event.getNewTime() - level.getDayTime();
        if (passed > 0) rests(level.getServer().getPlayerList().getPlayers(), (int) Math.min(passed, LASTS));
    }

    /** Whoever comes to see one of them sees that they are. */
    @SubscribeEvent
    public static void watched(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer p && event.getEntity() instanceof ServerPlayer by && out(p)) PacketDistributor.sendToPlayer(by, new WornOutPayload(p.getId(), stage(p)));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { tells(event.getEntity()); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { tells(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { tells(event.getEntity()); }
    private static void tells(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer p && out(p)) PacketDistributor.sendToPlayer(p, new WornOutPayload(p.getId(), stage(p)));
    }
}
