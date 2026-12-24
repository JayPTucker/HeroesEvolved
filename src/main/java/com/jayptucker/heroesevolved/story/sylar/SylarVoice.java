package com.jayptucker.heroesevolved.story.sylar;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sylar's voice. What he says to a player's face ({@link #tell}) goes in the dialogue box (story/dialogue/Speech: no
 * character speaks in chat). What he says mid-fight ({@link #say}, {@link #sayNow}) is background and stays in chat,
 * paced with the narration about him through a short per-player queue that delivers at most one line every eight seconds,
 * so a fight never becomes a wall of text. Warnings the player must act on right now (the hold, the pin, the escape)
 * skip the queue.
 */
public final class SylarVoice {
    public static final int GAP_TICKS = 160, QUEUE = 3;
    private record Line(Component text, boolean speech) {}
    private static final Map<UUID, Deque<Line>> QUEUES = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private SylarVoice() {}

    /** His name over the dialogue box, and the pitch of his voice there (as his duel's talk, SylarDuel.VOICE). */
    public static final Component NAME = Component.literal("Sylar").withStyle(ChatFormatting.DARK_RED);
    public static final int VOICE = 70;

    /**
     * Something he says to {@code player}'s face, outside a fight: in the dialogue box, with {@code him} in its frame,
     * or as a voice with nobody to see if {@code him} is null (a whisper from wherever he is).
     */
    public static void tell(ServerPlayer player, net.minecraft.world.entity.Entity him, String key, Object... args) {
        Component line = Component.translatable(key, args);
        if (him != null && !him.isRemoved()) com.jayptucker.heroesevolved.story.dialogue.Speech.say(player, him, NAME, VOICE, line, false);
        else com.jayptucker.heroesevolved.story.dialogue.Speech.voice(player, NAME, VOICE, line, false);
    }

    /** Something he says mid-fight, in his own voice: background, in chat, paced. */
    public static void say(ServerPlayer player, String key, Object... args) { queue(player, new Line(speech(key, args), true)); }

    /** What the player notices. */
    public static void narrate(ServerPlayer player, String key, Object... args) { queue(player, new Line(notice(key, args), false)); }

    /**
     * A line of his said now, ahead of anything waiting: a scene's beat that can't wait its turn (the man behind you, the
     * prisoner's talk, which paces itself). Queued lines then wait their gap after it.
     */
    public static void sayNow(ServerPlayer player, String key, Object... args) { now(player, speech(key, args)); }

    /** What the player notices, now (see {@link #sayNow}). */
    public static void narrateNow(ServerPlayer player, String key, Object... args) { now(player, notice(key, args)); }

    private static Component speech(String key, Object... args) {
        return Component.literal("Sylar: ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }

    private static Component notice(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
    }

    private static void now(ServerPlayer player, Component text) {
        player.sendSystemMessage(text);
        LAST.put(player.getUUID(), player.getServer().overworld().getGameTime());
    }

    /** A warning that cannot wait: on the action bar at once, and never queued. */
    public static void warn(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
    }

    private static void queue(ServerPlayer player, Line line) {
        Deque<Line> queue = QUEUES.computeIfAbsent(player.getUUID(), ignored -> new ArrayDeque<>());
        // When the queue is full, narration gives way to what he says.
        while (queue.size() >= QUEUE) {
            if (!queue.removeIf(l -> !l.speech)) queue.removeFirst();
        }
        queue.addLast(line);
        flush(player, player.getServer().overworld().getGameTime());
    }

    private static void flush(ServerPlayer player, long now) {
        Deque<Line> queue = QUEUES.get(player.getUUID());
        if (queue == null || queue.isEmpty()) return;
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < GAP_TICKS) return;
        player.sendSystemMessage(queue.removeFirst().text);
        LAST.put(player.getUUID(), now);
    }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (var entry : java.util.List.copyOf(QUEUES.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) { QUEUES.remove(entry.getKey()); continue; }
            flush(player, now);
        }
    }

    /** Lines still waiting to be said to this player. */
    public static int pending(ServerPlayer player) {
        Deque<Line> queue = QUEUES.get(player.getUUID());
        return queue == null ? 0 : queue.size();
    }

    public static void forget(UUID player) { QUEUES.remove(player); LAST.remove(player); }

    public static void clear() { QUEUES.clear(); LAST.clear(); }
}
