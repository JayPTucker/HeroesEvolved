package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Who carries the blade's shards: decided once a world, at the last cut ({@code endgame/LastCut.burst}), and kept in
 * {@link NewWorldData}. Everything that asks whose the shards are asks here. They wait for a bearer who stops playing;
 * only an admin moves them.
 *
 * <p>Until the power wakes in them, the bearer only hears it: two slow beats that aren't quite their own, now and then,
 * from the moment they come down in the new world.
 */
public final class Bearer {
    /** Between one pair of beats and the next, in ticks. */
    private static final int LEAST = 700, MOST = 1500;
    private static long next = -1;

    private Bearer() {}

    /**
     * The sword has just burst. The shards go into whoever ran him through with it; if it was another blade (or nobody),
     * into whoever had Hiro's sword on them; else into whoever struck. Nothing changes if they were given out before.
     */
    public static void decide(MinecraftServer server, @Nullable ServerPlayer stabber, boolean hiros, List<ServerPlayer> holders) {
        NewWorldData data = NewWorldData.get(server);
        if (data.bearer() != null) return;
        ServerPlayer to = stabber != null && hiros ? stabber : !holders.isEmpty() ? holders.getFirst() : stabber;
        if (to == null) return;
        data.bearer(to.getUUID(), to.getGameProfile().getName());
        SteelHearts.settle(to);
    }

    public static boolean is(ServerPlayer p) { return p.getServer() != null && p.getUUID().equals(NewWorldData.get(p.getServer()).bearer()); }

    /** The console's: gives them to {@code p}, or (null) to nobody. */
    public static String set(MinecraftServer server, @Nullable ServerPlayer p) {
        NewWorldData.get(server).bearer(p == null ? null : p.getUUID(), p == null ? "" : p.getGameProfile().getName());
        next = -1;
        SteelHearts.settle(server);
        if (p != null) SteelHearts.settle(p);
        return p == null ? "Nobody carries the blade's shards now; the next last cut decides." : p.getGameProfile().getName() + " carries the blade's shards now: two of their hearts are steel.";
    }
    public static String status(MinecraftServer server) {
        NewWorldData data = NewWorldData.get(server);
        return data.bearer() == null ? "nobody carries the blade's shards" : data.bearerName() + " carries the blade's shards";
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 10 != 0) return;
        UUID id = NewWorldData.get(server).bearer();
        ServerPlayer p = id == null ? null : server.getPlayerList().getPlayer(id);
        // Once it has woken, their heart really skips (Heartbeat).
        if (p == null || !p.isAlive() || !NewWorld.is(p.level().dimension()) || Landfall.falling(p) || LastCut.watching(p) || NewPowers.wields(p, NewPowers.WORLDWALKING)) { next = -1; return; }
        if (next < 0) { next = now + 200; return; }
        if (now < next) return;
        next = now + LEAST + p.getRandom().nextInt(MOST - LEAST);
        NewWorldData data = NewWorldData.get(server);
        beat(p, .9F);
        server.tell(new net.minecraft.server.TickTask(server.getTickCount() + 11, () -> beat(p, .7F)));
        if (!data.heard()) {
            data.heard(true);
            p.sendSystemMessage(Component.translatable("worldwalking.heroesevolved.first_beat").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
    /** Theirs alone to hear. */
    private static void beat(ServerPlayer p, float volume) { if (p.connection != null) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, volume, .6F); }

    static void clear() { next = -1; }
}
