package com.jayptucker.heroesevolved.radio;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Words spoken over a player's own radio (Trello #241): a short clip of 48 kHz mono audio put on the frequency a radio is
 * tuned to, from a transmitter beside the listener, so everyone tuned to that frequency nearby hears it as Simple Radio
 * plays any voice (the friend whose voice it is too). The words also show in chat for the listener, marked as coming
 * over the radio, so a server without the radio mod, or a radio that isn't on, still carries them.
 *
 * <p>Only {@link RadioLink} touches Simple Radio; this class streams through it, one tick's audio at a time, and closes
 * each transmitter when its clip is done (or the server stops).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadioVoice {
    private record OnAir(UUID id, String frequency, boolean am, Object transmitter, short[] pcm, int[] at) {}

    private static final List<OnAir> ON_AIR = new ArrayList<>();
    /** A clip is cut to this long (ten seconds) at most. */
    public static final int MAX_SAMPLES = EmergencyBand.SAMPLE_RATE * 10;

    private RadioVoice() {}

    /** The frequency a radio {@code p} carries is tuned to ("88.50 FM"), or null if they carry no tuned radio. */
    public static String tunedTo(Player p) {
        RadioLink.Tuning t = RadioLink.tuning(p);
        return t == null ? null : t.frequency() + (t.am() ? " AM" : " FM");
    }

    /**
     * Shows {@code words} to {@code listener} as said over their radio by {@code speaker}, and puts {@code pcm} (48 kHz
     * mono, may be null) on the frequency their radio is tuned to, from where they stand. Returns false (and says nothing)
     * if they carry no tuned radio; true if the words went out, whether or not any audio did.
     */
    public static boolean say(ServerPlayer listener, Component speaker, Component words, short[] pcm) {
        RadioLink.Tuning t = RadioLink.tuning(listener);
        if (t == null) return false;
        listener.sendSystemMessage(Component.literal("📻 " + t.frequency() + (t.am() ? " AM  " : " FM  ")).withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.translatable("chat.type.text", speaker, words).withStyle(ChatFormatting.WHITE)));
        if (pcm != null && pcm.length > 0) broadcast(listener.serverLevel(), listener.position().add(0, 1.5, 0), t, pcm);
        return true;
    }

    /**
     * Puts {@code pcm} (static, a hiss) on the frequency a radio {@code listener} carries is tuned to, with no words in
     * chat (the solar flare's storm, flare/SolarFlare). False if they carry no tuned radio.
     */
    public static boolean hiss(ServerPlayer listener, short[] pcm) {
        RadioLink.Tuning t = RadioLink.tuning(listener);
        if (t == null || pcm == null || pcm.length == 0) return false;
        broadcast(listener.serverLevel(), listener.position().add(0, 1.5, 0), t, pcm);
        return true;
    }

    private static void broadcast(ServerLevel level, Vec3 at, RadioLink.Tuning t, short[] pcm) {
        short[] clip = pcm.length > MAX_SAMPLES ? java.util.Arrays.copyOf(pcm, MAX_SAMPLES) : pcm;
        UUID id = UUID.randomUUID();
        Object transmitter = RadioLink.open(level, BlockPos.containing(at), id, t.frequency(), t.am());
        if (transmitter != null) ON_AIR.add(new OnAir(id, t.frequency(), t.am(), transmitter, clip, new int[1]));
    }

    /** Clips on the air now (tests). */
    public static int onAir() { return ON_AIR.size(); }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        for (OnAir air : List.copyOf(ON_AIR)) {
            int from = air.at()[0], n = Math.min(EmergencyBand.SAMPLES_PER_TICK, air.pcm().length - from);
            if (n <= 0) { close(air); continue; }
            short[] chunk = new short[EmergencyBand.SAMPLES_PER_TICK];
            System.arraycopy(air.pcm(), from, chunk, 0, n);
            air.at()[0] = from + n;
            RadioLink.push(air.transmitter(), chunk);
        }
    }

    private static void close(OnAir air) {
        ON_AIR.remove(air);
        RadioLink.close(air.frequency(), air.am(), air.id());
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        for (OnAir air : List.copyOf(ON_AIR)) close(air);
    }
}
