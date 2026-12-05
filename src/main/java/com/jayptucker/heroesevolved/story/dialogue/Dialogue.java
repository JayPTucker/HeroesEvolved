package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Face-to-face conversations in a dialogue box: a story character talks to one player, a page at a time, in a box at
 * the bottom of the screen with their portrait and name ({@code gui/screen/DialogueScreen}). The text types itself out
 * ({@link DialogueTiming}); the player clicks to go on, or picks one of a few replies, and each reply leads to its own
 * answer. Nothing of it goes to chat (the user asked for that: the box is the conversation, and chat stays for what
 * matters elsewhere).
 * <p>
 * The server owns the whole of it: the script ({@link Script}), which page is showing, what each reply leads to, and the
 * things that happen as a page is shown (a pose, a turn of the head). The box only shows the page it is sent and says
 * which button was pressed. A conversation breaks off if the two drift apart, either is gone, or the player is knocked
 * flat or carried; Escape leaves it. Words said on the move (a cry across the street, a child on your hip) stay in chat.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Dialogue {
    /** A reply that goes on to the next page, and one that leaves the conversation. */
    public static final int CONTINUE = -1, SKIP = -2;
    /** How far apart the two can drift before the conversation breaks off. */
    static final double REACH = 10;

    private static final Map<UUID, Talk> TALKS = new LinkedHashMap<>();
    private static int nextId = 1;

    private Dialogue() {}

    // ------------------------------------------------------------------
    // Scripts
    // ------------------------------------------------------------------

    /** A reply the player can pick, and what it leads to (more pages, played before the rest of the script). */
    public record Option(String label, Consumer<Script> then) {}

    /** One page: a line (null for an action with no line), its flags, what happens as it shows, and its replies. */
    record Page(Component text, int flags, Runnable onShow, List<Option> options, int auto) {}

    /** A conversation's pages, in order. */
    public static final class Script {
        final List<Page> pages = new ArrayList<>();

        /** A line, clicked past. {@code onShow} (may be null) runs as it appears: a pose, a turn. */
        public Script say(String text, Runnable onShow) { return page(Component.literal(text), 0, onShow, List.of()); }
        public Script say(String text) { return say(text, null); }
        /** A shouted line: bold and red, and the box shakes as it appears. */
        public Script shout(String text, Runnable onShow) { return page(Component.literal(text), DialoguePayload.SHOUT | DialoguePayload.SHAKE, onShow, List.of()); }
        /** What the player sees rather than hears: no portrait, in italics. */
        public Script narrate(Component text) { return page(text, DialoguePayload.NARRATION, null, List.of()); }
        /** As {@link #narrate(Component)}, going on by itself {@code ticks} after it appeared (a scene that won't wait). */
        public Script narrate(Component text, int ticks) {
            pages.add(new Page(text, DialoguePayload.NARRATION, null, List.of(), ticks));
            return this;
        }
        /** As {@link #shout(String, Runnable)}, going on by itself {@code ticks} after it appeared. */
        public Script shout(String text, Runnable onShow, int ticks) {
            pages.add(new Page(Component.literal(text), DialoguePayload.SHOUT | DialoguePayload.SHAKE, onShow, List.of(), ticks));
            return this;
        }
        /** A question, answered by picking one of {@code options}. */
        public Script ask(String text, Runnable onShow, Option... options) { return page(Component.literal(text), 0, onShow, List.of(options)); }
        /** Something that happens between pages, with nothing said. */
        public Script then(Runnable action) { return page(null, 0, action, List.of()); }

        /**
         * A line nobody can click past: it stays until the story moves on ({@link #interrupt}), or by itself
         * {@code ticks} after it appeared when that is above zero. {@code shake}: the box jolts as it appears.
         */
        public Script hold(String text, Runnable onShow, int ticks, boolean shake) {
            pages.add(new Page(Component.literal(text), DialoguePayload.HELD | (shake ? DialoguePayload.SHAKE : 0), onShow, List.of(), ticks));
            return this;
        }

        /**
         * A line that can be clicked past like any other, but goes on by itself {@code ticks} after it appeared: for
         * someone talking while the scene keeps moving (Peter in the Last Day, the stone coming off as he speaks).
         */
        public Script timed(String text, Runnable onShow, int ticks) {
            pages.add(new Page(Component.literal(text), 0, onShow, List.of(), ticks));
            return this;
        }

        private Script page(Component text, int flags, Runnable onShow, List<Option> options) {
            pages.add(new Page(text, flags, onShow, options, 0));
            return this;
        }
    }

    public static Option option(String label, Consumer<Script> then) { return new Option(label, then); }

    // ------------------------------------------------------------------
    // Conversations
    // ------------------------------------------------------------------

    /**
     * A conversation going on between {@link #speaker} and {@link #player}, and anyone else listening in
     * ({@link #viewers}: the whole group, for a scene everyone stands in on). Every viewer sees the same box; whoever
     * clicks or answers first moves it on for all of them.
     */
    public static final class Talk {
        public final int id;
        /** Who it began with (another viewer takes over if they leave). */
        public ServerPlayer player;
        /** Everyone seeing the box, {@link #player} first. */
        public final List<ServerPlayer> viewers = new ArrayList<>();
        public final Entity speaker;
        /** Whose face the box shows: the speaker's entity id, or a client stand-in's (negative). */
        final int portrait;
        final Component name;
        final int voice;
        final Runnable onEnd;
        final Deque<Page> queue = new ArrayDeque<>();
        Page current;
        int page;
        long shownAt;
        boolean over;

        Talk(int id, ServerPlayer player, Entity speaker, int portrait, Component name, int voice, Runnable onEnd) {
            this.id = id; this.player = player; this.speaker = speaker; this.portrait = portrait; this.name = name; this.voice = voice;
            this.onEnd = onEnd;
            viewers.add(player);
        }

        /** Whether the page showing asks a question. */
        public boolean asking() { return current != null && !current.options.isEmpty(); }

        /** The page showing's line, or empty. */
        public String line() { return current == null || current.text == null ? "" : current.text.getString(); }

        public boolean over() { return over; }
    }

    /**
     * {@code speaker} (named {@code name}, typing blips at {@code voice} hundredths of pitch, 0 for none) starts a
     * conversation with {@code player}. {@code onEnd} runs once it's over, however it ended. Any conversation the player
     * was already in ends first.
     */
    public static Talk start(ServerPlayer player, Entity speaker, Component name, int voice, Script script, Runnable onEnd) {
        return start(player, speaker, speaker.getId(), name, voice, script, onEnd);
    }

    /**
     * As {@link #start}, for a speaker who exists only in the drawing (Sylar in the Last Day's fight): {@code anchor} is
     * a server entity the conversation stays near (the player themself will do), {@code portrait} the client stand-in's
     * id for the box ({@code DialogueScreen.STAND_INS}).
     */
    public static Talk start(ServerPlayer player, Entity anchor, int portrait, Component name, int voice, Script script, Runnable onEnd) {
        return start(player, List.of(), anchor, portrait, name, voice, script, onEnd);
    }

    /**
     * {@code speaker} talks to {@code player} with {@code group} listening in: all of them see the box and any of them
     * can move it on, but only {@code player} picks a reply. Anyone already in another conversation leaves it first.
     */
    public static Talk group(ServerPlayer player, Collection<ServerPlayer> group, Entity speaker, Component name, int voice, Script script,
                             Runnable onEnd) {
        return start(player, group, speaker, speaker.getId(), name, voice, script, onEnd);
    }

    private static Talk start(ServerPlayer player, Collection<ServerPlayer> group, Entity anchor, int portrait, Component name, int voice,
                              Script script, Runnable onEnd) {
        Talk talk = new Talk(nextId++, player, anchor, portrait, name, voice, onEnd);
        for (ServerPlayer other : group) if (other != player && !talk.viewers.contains(other)) talk.viewers.add(other);
        for (ServerPlayer viewer : talk.viewers) {
            Talk old = TALKS.get(viewer.getUUID());
            if (old != null) leave(old, viewer);
            TALKS.put(viewer.getUUID(), talk);
        }
        talk.queue.addAll(script.pages);
        next(talk);
        return talk;
    }

    /** {@code viewer} leaves the conversation (Escape, or they drifted off): their box shuts; it ends once nobody is left. */
    private static void leave(Talk talk, ServerPlayer viewer) {
        if (talk.over) return;
        if (talk.viewers.size() <= 1) { end(talk); return; }
        talk.viewers.remove(viewer);
        TALKS.remove(viewer.getUUID(), talk);
        PacketDistributor.sendToPlayer(viewer, DialoguePayload.close(talk.id));
        if (talk.player == viewer) talk.player = talk.viewers.getFirst();
    }

    /** The story moves on mid-conversation: whatever was left is dropped, and {@code script} plays now. */
    public static void interrupt(Talk talk, Script script) {
        if (talk == null || talk.over) return;
        talk.queue.clear();
        talk.queue.addAll(script.pages);
        next(talk);
    }

    /** The conversation {@code player} is in, or null. */
    public static Talk of(ServerPlayer player) { return TALKS.get(player.getUUID()); }

    /** The conversation {@code speaker} is having, or null. */
    public static Talk with(Entity speaker) {
        for (Talk talk : TALKS.values()) if (talk.speaker == speaker) return talk;
        return null;
    }

    /** Ends the conversation quietly (the box shuts); its {@code onEnd} still runs. */
    public static void end(Talk talk) {
        if (talk == null || talk.over) return;
        talk.over = true;
        for (ServerPlayer viewer : talk.viewers) {
            TALKS.remove(viewer.getUUID(), talk);
            PacketDistributor.sendToPlayer(viewer, DialoguePayload.close(talk.id));
        }
        if (talk.onEnd != null) talk.onEnd.run();
    }

    /** The player's answer to the page showing (from the box, or the reply command). */
    public static void reply(ServerPlayer player, int talkId, int page, int choice) {
        Talk talk = TALKS.get(player.getUUID());
        if (talk == null || talk.id != talkId || talk.over) return;
        if (choice == SKIP) { leave(talk, player); return; }
        if (talk.page != page) return;
        // Anyone in it may go on; only the one it's with picks the replies.
        if (choice >= 0 && player != talk.player) return;
        answer(talk, choice);
    }

    private static void answer(Talk talk, int choice) {
        if (choice == SKIP) { end(talk); return; }
        Page p = talk.current;
        if (p == null) return;
        if (p.options.isEmpty()) {
            if (choice != CONTINUE || (p.flags & DialoguePayload.HELD) != 0) return;
            next(talk);
            return;
        }
        if (choice < 0 || choice >= p.options.size()) return;
        Option picked = p.options.get(choice);
        Script then = new Script();
        picked.then.accept(then);
        for (int i = then.pages.size() - 1; i >= 0; i--) talk.queue.addFirst(then.pages.get(i));
        next(talk);
    }

    /** Shows the next page, running any actions on the way; ends the conversation when there's none. */
    private static void next(Talk talk) {
        while (!talk.over) {
            Page p = talk.queue.poll();
            if (p == null) { end(talk); return; }
            if (p.text == null) {
                if (p.onShow != null) p.onShow.run();
                continue;
            }
            talk.current = p;
            talk.page++;
            talk.shownAt = talk.player.server.getTickCount();
            if (p.onShow != null) p.onShow.run();
            if (talk.over) return;
            boolean narration = (p.flags & DialoguePayload.NARRATION) != 0;
            List<Component> options = new ArrayList<>();
            for (Option o : p.options) options.add(Component.literal(o.label()));
            DialoguePayload payload = new DialoguePayload(talk.id, talk.page, narration ? -1 : talk.portrait,
                    talk.name, p.text, options, p.flags, narration ? 0 : talk.voice);
            for (ServerPlayer viewer : talk.viewers) PacketDistributor.sendToPlayer(viewer, payload);
            return;
        }
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (TALKS.isEmpty()) return;
        long now = event.getServer().getTickCount();
        for (Talk talk : new java.util.LinkedHashSet<>(TALKS.values())) {
            Entity s = talk.speaker;
            if (s.isRemoved()) { end(talk); continue; }
            for (ServerPlayer p : List.copyOf(talk.viewers)) {
                boolean apart = p.isRemoved() || p.hasDisconnected() || !p.isAlive() || s.level() != p.level()
                        || p.distanceToSqr(s) > REACH * REACH;
                // Knocked flat (the wave), darted, or picked up: they're out of it.
                boolean down = p.getForcedPose() == Pose.SLEEPING || p.isSleeping() || p.getVehicle() != null && p.getVehicle() != s;
                if (apart || down) leave(talk, p);
            }
            if (talk.over) continue;
            Page c = talk.current;
            if (c != null && c.auto > 0 && now - talk.shownAt >= c.auto) next(talk);
        }
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Talk talk = TALKS.get(event.getEntity().getUUID());
        if (talk != null && event.getEntity() instanceof ServerPlayer player) leave(talk, player);
    }

    // ------------------------------------------------------------------
    // For tests, previews and the reply command
    // ------------------------------------------------------------------

    /** Clicks past the page {@code player} is reading. True if it moved on. */
    public static boolean advance(ServerPlayer player) {
        Talk talk = of(player);
        if (talk == null || talk.asking()) return false;
        int page = talk.page;
        answer(talk, CONTINUE);
        return talk.over || talk.page != page;
    }

    /** Picks reply {@code k} (0 up) on the question {@code player} is reading. True if it was taken. */
    public static boolean choose(ServerPlayer player, int k) {
        Talk talk = of(player);
        if (talk == null || !talk.asking() || k < 0 || k >= talk.current.options.size() || player != talk.player) return false;
        answer(talk, k);
        return true;
    }

    /** Clicks through to the end, picking the first reply to every question. */
    public static void finish(ServerPlayer player) {
        for (int guard = 0; guard < 64; guard++) {
            Talk talk = of(player);
            if (talk == null) return;
            if (talk.asking()) choose(player, 0);
            else if (!advance(player)) { end(talk); return; }
        }
    }
}
