package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.DialogueGroupPayload;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import net.minecraft.ChatFormatting;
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
 * matters elsewhere). Since December 19, 2026 no character speaks in chat at all: a line said in passing goes to the
 * box too ({@link Speech}), and only what is said in the background (a fight, a crowd, a cry on the move) stays in chat.
 * <p>
 * The server owns the whole of it: the script ({@link Script}), which page is showing, what each reply leads to, and the
 * things that happen as a page is shown (a pose, a turn of the head). The box only shows the page it is sent and says
 * which button was pressed. A conversation breaks off if the two drift apart, either is gone, or the player is knocked
 * flat or carried; Escape leaves it. Words said on the move (a cry across the street, a child on your hip) stay in chat.
 * <p>
 * <b>Together, one player leads</b> (the user, December 2026). Everyone in a group conversation sees the same box, but
 * only its leader ({@link Talk#player}) goes on and picks the replies; the box says who leads, and the leader can hand
 * the lead to anyone else in it ({@link #handOff}). Anyone else may leave on their own (Escape, logging out, dying,
 * being carried off): the others go on, and one chat line says who left. If the leader leaves, it ends for everyone
 * ({@link Talk#abandoned()}): one chat line says so, and the story puts the conversation back to be started again
 * ({@link Talk#again}). Alone, leaving just ends it, as it always has.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Dialogue {
    /** A reply that goes on to the next page, and one that leaves the conversation. */
    public static final int CONTINUE = -1, SKIP = -2;
    /** How far apart the two can drift before the conversation breaks off. */
    static final double REACH = 10;
    /** Somebody a scene began it with from further off than that may go this much further, and no more. */
    static final double DRIFT = 4;

    private static final Map<UUID, Talk> TALKS = new LinkedHashMap<>();
    private static int nextId = 1;

    private Dialogue() {}

    // ------------------------------------------------------------------
    // Scripts
    // ------------------------------------------------------------------

    /** A reply the player can pick, and what it leads to (more pages, played before the rest of the script). */
    public record Option(String label, Consumer<Script> then) {}

    /** One page: a line (null for an action with no line), its flags, what happens as it shows, and its replies. */
    record Page(Component text, int flags, Runnable onShow, List<Option> options, int auto, Voice by) {
        Page(Component text, int flags, Runnable onShow, List<Option> options, int auto) { this(text, flags, onShow, options, auto, null); }
        boolean vote() { return (flags & DialoguePayload.VOTE) != 0; }
    }

    /** Whose face, name and typing blips the pages that follow have ({@link Script#by}). */
    record Voice(java.util.function.IntSupplier portrait, Component name, int voice) {}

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
        /**
         * What the player sees, said in passing: italic with no portrait like {@link #narrate(Component)}, but over the
         * HUD while they go on moving, and on by itself {@code ticks} after it appeared (the Dragon's laugh: EndBattle).
         */
        public Script seen(Component text, int ticks) {
            pages.add(new Page(text, DialoguePayload.NARRATION | DialoguePayload.PASSING, null, List.of(), ticks));
            return this;
        }
        /** As {@link #shout(String, Runnable)}, going on by itself {@code ticks} after it appeared. */
        public Script shout(String text, Runnable onShow, int ticks) {
            pages.add(new Page(Component.literal(text), DialoguePayload.SHOUT | DialoguePayload.SHAKE, onShow, List.of(), ticks));
            return this;
        }
        /**
         * A line said in passing ({@link Speech}): it goes on by itself {@code ticks} after it appeared, or as soon as it has
         * typed out when another line is waiting behind it, so a scene's lines keep pace with it; and it stays up if its
         * speaker steps out of sight while it is showing.
         */
        public Script passing(Component text, boolean shout, int ticks) {
            pages.add(new Page(text, DialoguePayload.PASSING | (shout ? DialoguePayload.SHOUT | DialoguePayload.SHAKE : 0), null, List.of(), ticks));
            return this;
        }
        /**
         * A question, answered by picking one of {@code options}. More than one page holds
         * ({@link DialoguePayload#MAX_REPLIES}) are paged: the last place on a page is {@link #MORE}, which asks the same
         * question with the rest, and a later page ends with {@link #BACK} to the first. So no menu can grow past what
         * the network carries (Claire's nine at home dropped the connection, December 20, 2026).
         */
        public Script ask(String text, Runnable onShow, Option... options) {
            return page(Component.literal(text), 0, onShow, paged(text, List.of(options), 0));
        }
        /**
         * A question everyone in the conversation answers, not only its leader: each picks one of {@code options} (and may
         * change their mind) while the box counts down {@code ticks} and shows the tally. Most votes win once everyone has
         * voted or the time is up; a tie goes to the leader's vote, and with no vote of theirs among the tied, to the
         * first of them. The winner's pages play as a reply's would.
         */
        public Script vote(String text, Runnable onShow, int ticks, Option... options) {
            List<Option> all = List.of(options);
            // Everyone picks at once, so a vote can't be paged: past the cap it keeps the first, and says so in the log.
            if (all.size() > DialoguePayload.MAX_REPLIES) {
                HeroesEvolved.LOGGER.error("A vote offered {} replies, more than the {} a page can carry; the rest are dropped: {}",
                        all.size(), DialoguePayload.MAX_REPLIES, text);
                all = all.subList(0, DialoguePayload.MAX_REPLIES);
            }
            pages.add(new Page(Component.literal(text), DialoguePayload.VOTE, onShow, List.copyOf(all), ticks));
            return this;
        }
        /**
         * From here on {@code who} is talking: somebody else in the same conversation (a table with three people round it). The
         * conversation still belongs to whoever started it, and stays near them.
         */
        public Script by(Entity who, Component name, int voice) {
            int id = who.getId();
            pages.add(new Page(null, 0, null, List.of(), 0, new Voice(() -> id, name, voice)));
            return this;
        }
        /** The same for somebody who only turns up part way through it: {@code who} is asked for when their first line comes. */
        public Script by(java.util.function.Supplier<? extends Entity> who, Component name, int voice) {
            pages.add(new Page(null, 0, null, List.of(), 0, new Voice(() -> { Entity e = who.get(); return e == null ? Speech.NO_FACE : e.getId(); }, name, voice)));
            return this;
        }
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

    /** The replies that page a menu too long for one page ({@link Script#ask}). */
    public static final String MORE = "(More...)", BACK = "(Back...)";

    /**
     * The replies of {@code all} shown on the page that starts at {@code from}: everything left if it fits, else as many
     * as leave room for {@link #MORE}; any page but the first also keeps a place for {@link #BACK}.
     */
    static List<Option> paged(String text, List<Option> all, int from) {
        int max = DialoguePayload.MAX_REPLIES;
        boolean first = from == 0;
        int room = first ? max : max - 1;
        List<Option> out = new ArrayList<>();
        if (all.size() - from <= room) {
            out.addAll(all.subList(from, all.size()));
        } else {
            int next = from + room - 1;
            out.addAll(all.subList(from, next));
            out.add(option(MORE, s -> s.page(Component.literal(text), 0, null, paged(text, all, next))));
        }
        if (!first) out.add(option(BACK, s -> s.page(Component.literal(text), 0, null, paged(text, all, 0))));
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------
    // Conversations
    // ------------------------------------------------------------------

    /**
     * A conversation going on between {@link #speaker} and {@link #player}, and anyone else listening in
     * ({@link #viewers}: the whole group, for a scene everyone stands in on). Every viewer sees the same box; only the
     * leader ({@link #player}) moves it on or answers.
     */
    public static final class Talk {
        public final int id;
        /** Its leader: the only one who goes on or picks a reply. Who it began with, until they hand it over. */
        public ServerPlayer player;
        /** Everyone seeing the box, {@link #player} first at the start. */
        public final List<ServerPlayer> viewers = new ArrayList<>();
        /** Whether more than one player was in it: the box shows who leads, and leaving says so in chat. */
        boolean grouped;
        /** Ended because its leader left while others were still in it. */
        boolean abandoned;
        /** Ended because everybody still in it was taken out of it: logged out, died, drifted off, knocked flat, or its speaker went. */
        boolean lost;
        /** How far from its speaker somebody can drift before they are out of it. */
        double reach = REACH;
        /** Puts the story back so the conversation can be started again, once abandoned; false if it has moved on. */
        java.util.function.BooleanSupplier again;
        /** The last chat line about who left or ended it (tests read it). */
        Component notice;
        public final Entity speaker;
        /** Whose face the box shows: the speaker's entity id, or a client stand-in's (negative). */
        int portrait;
        Component name;
        int voice;
        final Runnable onEnd;
        final Deque<Page> queue = new ArrayDeque<>();
        Page current;
        int page;
        long shownAt;
        boolean over;
        /** On a vote page: each voter's pick, in the order they first voted. */
        final Map<UUID, Integer> votes = new LinkedHashMap<>();
        /** The reply the last vote settled on (-1 before any). */
        int decided = -1;

        Talk(int id, ServerPlayer player, Entity speaker, int portrait, Component name, int voice, Runnable onEnd) {
            this.id = id; this.player = player; this.speaker = speaker; this.portrait = portrait; this.name = name; this.voice = voice;
            this.onEnd = onEnd;
            viewers.add(player);
        }

        /** Whether the page showing asks a question. */
        public boolean asking() { return current != null && !current.options.isEmpty(); }

        /** The page showing's line, or empty. */
        public String line() { return current == null || current.text == null ? "" : current.text.getString(); }

        /** How many pages have been shown so far, and how many wait behind the one showing (tests read them). */
        public int shown() { return page; }
        public int waiting() { return queue.size(); }

        public boolean over() { return over; }

        /** The name over the box. */
        public Component name() { return name; }

        /** Whether the page showing is a line said in passing ({@link Speech}). */
        public boolean passing() { return current != null && (current.flags & DialoguePayload.PASSING) != 0; }

        /** Whether it ended because its leader left the group (see {@link #again}). */
        public boolean abandoned() { return abandoned; }

        /**
         * Whether it was cut short by anything but Escape alone: its leader walked out on the others, or everybody in it was
         * lost to it. <b>A scene that hangs something on having been heard asks this, not {@link #abandoned()}:</b> somebody
         * playing alone whose game drops in the middle has not heard the rest. (Escape alone stays a way to skip it.)
         */
        public boolean broken() { return abandoned || lost; }

        /** Whether the page showing is a vote everyone answers. */
        public boolean voting() { return current != null && current.vote(); }

        /** On a vote: how many picked each reply. */
        public int[] tally() {
            int[] counts = new int[current == null ? 0 : current.options.size()];
            for (int k : votes.values()) if (k >= 0 && k < counts.length) counts[k]++;
            return counts;
        }

        /** The reply the last vote in it settled on, or -1. */
        public int decided() { return decided; }

        /** The last chat line about someone leaving it, or null. */
        public Component notice() { return notice; }

        /**
         * If the leader walks out of it with others still in it, it ends for everyone, and then (after {@code onEnd})
         * {@code reset} puts the story back so the group can start it again: clear the flags its start set, and keep it
         * from opening again by itself straight away. It returns false if the story has moved on and there is nothing to
         * start again; the chat line then doesn't promise it.
         */
        public Talk again(java.util.function.BooleanSupplier reset) {
            this.again = reset;
            return this;
        }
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
     * {@code speaker} talks to {@code player} with {@code group} listening in: all of them see the box, and
     * {@code player} leads it (goes on, picks the replies) until they hand it over. Anyone already in another
     * conversation leaves it first.
     */
    public static Talk group(ServerPlayer player, Collection<ServerPlayer> group, Entity speaker, Component name, int voice, Script script,
                             Runnable onEnd) {
        return start(player, group, speaker, speaker.getId(), name, voice, script, onEnd);
    }

    /** The same for somebody who isn't there (a voice over a radio): {@code anchor} and {@code portrait} as for {@link #start}. */
    public static Talk group(ServerPlayer player, Collection<ServerPlayer> group, Entity anchor, int portrait, Component name, int voice, Script script,
                             Runnable onEnd) {
        return start(player, group, anchor, portrait, name, voice, script, onEnd);
    }

    private static Talk start(ServerPlayer player, Collection<ServerPlayer> group, Entity anchor, int portrait, Component name, int voice,
                              Script script, Runnable onEnd) {
        Talk talk = new Talk(nextId++, player, anchor, portrait, name, voice, onEnd);
        for (ServerPlayer other : group) if (other != player && !talk.viewers.contains(other)) talk.viewers.add(other);
        for (ServerPlayer viewer : talk.viewers) {
            Talk old = TALKS.get(viewer.getUUID());
            if (old != null) lose(old, viewer);
            TALKS.put(viewer.getUUID(), talk);
        }
        talk.grouped = talk.viewers.size() > 1;
        // Whoever it begins with hears it from where they stand: a scene may leave them further off than anybody else is let drift.
        for (ServerPlayer viewer : talk.viewers) if (viewer.level() == anchor.level()) talk.reach = Math.max(talk.reach, viewer.distanceTo(anchor) + DRIFT);
        // Who leads goes out before the first page, so the box knows from its first frame.
        sync(talk, null);
        talk.queue.addAll(script.pages);
        next(talk);
        return talk;
    }

    /**
     * {@code viewer} leaves the conversation (Escape, logging out, dying, drifting off): their box shuts. Alone, that
     * ends it. Anyone but the leader leaves on their own, the others go on, and a chat line tells them all; the leader
     * leaving ends it for everyone ({@link #abandon}).
     */
    private static void leave(Talk talk, ServerPlayer viewer) {
        if (talk.over || !talk.viewers.contains(viewer)) return;
        if (talk.viewers.size() <= 1) { end(talk); return; }
        if (viewer == talk.player) { abandon(talk); return; }
        talk.viewers.remove(viewer);
        talk.votes.remove(viewer.getUUID());
        TALKS.remove(viewer.getUUID(), talk);
        PacketDistributor.sendToPlayer(viewer, DialoguePayload.close(talk.id));
        Component line = Component.translatable("dialogue.heroesevolved.left", who(viewer), talk.name.copy())
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        talk.notice = line;
        viewer.sendSystemMessage(line);
        for (ServerPlayer other : talk.viewers) other.sendSystemMessage(line);
        // Chat is hidden behind the box: the box says it too.
        sync(talk, line);
        // Everyone left has voted: it is settled.
        if (talk.voting()) { tally(talk); if (talk.votes.size() >= talk.viewers.size()) settle(talk); }
    }

    /** {@code viewer} is taken out of it by something other than their own Escape: nobody else in it, and it is {@link Talk#broken()}. */
    private static void lose(Talk talk, ServerPlayer viewer) {
        if (talk.viewers.size() <= 1) talk.lost = true;
        leave(talk, viewer);
    }

    /**
     * The leader walked out of a group conversation: it ends for everyone, the story puts it back to be started again
     * ({@link Talk#again}), and one chat line tells them all.
     */
    private static void abandon(Talk talk) {
        ServerPlayer leader = talk.player;
        List<ServerPlayer> told = List.copyOf(talk.viewers);
        talk.abandoned = true;
        end(talk);
        boolean again = talk.again != null && talk.again.getAsBoolean();
        Component line = (again
                ? Component.translatable("dialogue.heroesevolved.ended_again", who(leader), talk.name.copy())
                : Component.translatable("dialogue.heroesevolved.ended", who(leader), talk.name.copy()))
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        talk.notice = line;
        for (ServerPlayer p : told) p.sendSystemMessage(line);
    }

    private static Component who(ServerPlayer player) { return Component.literal(player.getGameProfile().getName()); }

    /**
     * Hands the lead of the conversation {@code leader} is leading to {@code to}, who must be in it too. True if it
     * changed hands; the box changes for everyone.
     */
    public static boolean handOff(ServerPlayer leader, ServerPlayer to) {
        Talk talk = of(leader);
        if (talk == null || talk.over || talk.player != leader || to == leader || !talk.viewers.contains(to)) return false;
        talk.player = to;
        sync(talk, Component.translatable("dialogue.heroesevolved.handed", who(leader), who(to)));
        return true;
    }

    /** From the box: hand the lead of conversation {@code talkId} to the player with {@code to}'s id. */
    public static void handOff(ServerPlayer leader, int talkId, UUID to) {
        Talk talk = of(leader);
        if (talk == null || talk.id != talkId) return;
        for (ServerPlayer p : talk.viewers) if (p.getUUID().equals(to)) { handOff(leader, p); return; }
    }

    /** {@code player} leaves the conversation they're in, as Escape does. True if they were in one. */
    public static boolean quit(ServerPlayer player) {
        Talk talk = of(player);
        if (talk == null) return false;
        leave(talk, player);
        return true;
    }

    /** Tells everyone in a group conversation who leads it and who's in it, with {@code notice} (may be null) to show. */
    private static void sync(Talk talk, Component notice) {
        if (!talk.grouped || talk.over) return;
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : talk.viewers) { ids.add(p.getUUID()); names.add(p.getGameProfile().getName()); }
        for (ServerPlayer p : talk.viewers)
            PacketDistributor.sendToPlayer(p, new DialogueGroupPayload(talk.id, talk.player.getUUID(), ids, names,
                    notice == null ? Component.empty() : notice));
    }

    /**
     * {@code player} sits in on {@code talk}, which has begun without them: they see what everybody in it sees, from the page now showing, and
     * its leader goes on leading it. For somebody more than one of them has something to ask (Peter, in his shop). False if there is
     * nothing there to sit in on.
     */
    public static boolean join(Talk talk, ServerPlayer player) {
        if (talk == null || talk.over || talk.current == null || talk.passing() || talk.viewers.contains(player)) return false;
        Talk old = of(player);
        if (old != null) lose(old, player);
        talk.viewers.add(player);
        talk.grouped = true;
        TALKS.put(player.getUUID(), talk);
        // As at the start of one: who leads it goes out before the page.
        sync(talk, Component.translatable("dialogue.heroesevolved.joined", who(player), talk.name.copy()));
        PacketDistributor.sendToPlayer(player, showing(talk));
        if (talk.voting()) tally(talk);
        return true;
    }

    /** {@code script} plays after whatever is left of the conversation (a line said in passing, {@link Speech}). */
    public static void append(Talk talk, Script script) {
        if (talk == null || talk.over) return;
        talk.queue.addAll(script.pages);
        if (talk.current == null) next(talk);
    }

    /** The story moves on mid-conversation: whatever was left is dropped, and {@code script} plays now. */
    public static void interrupt(Talk talk, Script script) {
        if (talk == null || talk.over) return;
        talk.queue.clear();
        talk.queue.addAll(script.pages);
        next(talk);
    }

    /**
     * From the next page on, the speaker goes by {@code name} with {@code voice}: a disguise dropped mid-conversation
     * (Sylar as a Company agent, story/sylar/SylarDrain). The portrait follows the entity, so it shows whatever it looks
     * like now.
     */
    public static void rename(Talk talk, Component name, int voice) {
        if (talk == null) return;
        talk.name = name;
        talk.voice = voice;
    }

    /** The conversation {@code player} is in, or null. */
    public static Talk of(ServerPlayer player) { return TALKS.get(player.getUUID()); }

    /** The conversation {@code speaker} is having, or null. */
    public static Talk with(Entity speaker) {
        for (Talk talk : TALKS.values()) if (talk.speaker == speaker) return talk;
        return null;
    }

    /** Stands {@code speaker} still and turned to {@code listener}. Call it each tick they talk, or they wander off mid-word. */
    public static void face(net.minecraft.world.entity.Mob speaker, Entity listener) {
        if (speaker instanceof net.minecraft.world.entity.npc.Villager v) v.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        speaker.getNavigation().stop();
        speaker.getLookControl().setLookAt(listener);
        double dx = listener.getX() - speaker.getX(), dz = listener.getZ() - speaker.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        speaker.setYBodyRot(yaw);
        speaker.setYRot(yaw);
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
        if (talk.voting()) { vote(talk, player, choice); return; }
        // Only its leader goes on or picks a reply.
        if (player != talk.player) return;
        answer(talk, choice);
    }

    /** {@code player}'s vote on the page showing: counted, shown to everyone, and settled once all have voted. */
    private static void vote(Talk talk, ServerPlayer player, int choice) {
        if (choice < 0 || choice >= talk.current.options.size() || !talk.viewers.contains(player)) return;
        talk.votes.put(player.getUUID(), choice);
        tally(talk);
        if (talk.votes.size() >= talk.viewers.size()) settle(talk);
    }

    /** The count so far, and each viewer's own pick, to every box. */
    private static void tally(Talk talk) {
        if (talk.over || !talk.voting()) return;
        int[] counts = talk.tally();
        List<Integer> list = new ArrayList<>();
        for (int c : counts) list.add(c);
        long now = talk.player.server.getTickCount();
        int left = (int) Math.max(0, talk.current.auto - (now - talk.shownAt));
        for (ServerPlayer viewer : talk.viewers)
            PacketDistributor.sendToPlayer(viewer, new com.jayptucker.heroesevolved.network.DialogueVotePayload(talk.id, talk.page,
                    list, talk.votes.getOrDefault(viewer.getUUID(), -1), left, talk.votes.size(), talk.viewers.size()));
    }

    /** The vote is over: most votes win, a tie goes to the leader's pick, else the first of the tied. */
    private static void settle(Talk talk) {
        if (talk.over || !talk.voting()) return;
        int[] counts = talk.tally();
        int best = 0;
        for (int c : counts) best = Math.max(best, c);
        Integer lead = talk.votes.get(talk.player.getUUID());
        int winner = -1;
        if (lead != null && counts[lead] == best) winner = lead;
        else for (int k = 0; k < counts.length; k++) if (counts[k] == best) { winner = k; break; }
        talk.votes.clear();
        talk.decided = winner;
        answer(talk, winner);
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
                if (p.by != null) { talk.portrait = p.by.portrait.getAsInt(); talk.name = p.by.name; talk.voice = p.by.voice; }
                if (p.onShow != null) p.onShow.run();
                continue;
            }
            talk.current = p;
            talk.votes.clear();
            talk.page++;
            talk.shownAt = talk.player.server.getTickCount();
            if (p.onShow != null) p.onShow.run();
            if (talk.over) return;
            DialoguePayload payload = showing(talk);
            for (ServerPlayer viewer : talk.viewers) PacketDistributor.sendToPlayer(viewer, payload);
            if (p.vote()) tally(talk);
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
            // A line said in passing stays up for its time even if its speaker folds away or the scene moves the player.
            boolean passing = talk.passing();
            if (s.isRemoved() && !passing) { talk.lost = true; end(talk); continue; }
            List<ServerPlayer> gone = new ArrayList<>();
            for (ServerPlayer p : talk.viewers) {
                boolean apart = p.isRemoved() || p.hasDisconnected() || !p.isAlive()
                        || !passing && (s.level() != p.level() || p.distanceToSqr(s) > talk.reach * talk.reach);
                // Knocked flat (the wave), darted, or picked up: they're out of it. (Somebody on a bench is only sitting down.)
                boolean down = p.getForcedPose() == Pose.SLEEPING || p.isSleeping()
                        || p.getVehicle() != null && p.getVehicle() != s && !(p.getVehicle() instanceof com.jayptucker.heroesevolved.reborn.Prop.Seat);
                if (apart || down) gone.add(p);
            }
            // Everyone out of it at once (the wave knocks them all flat): the scene ended it, nobody walked out.
            if (!gone.isEmpty() && gone.size() >= talk.viewers.size()) { talk.lost = true; end(talk); continue; }
            // The others first, so a leader who goes with them ends it for whoever is left.
            for (ServerPlayer p : gone) if (p != talk.player) leave(talk, p);
            if (gone.contains(talk.player)) leave(talk, talk.player);
            if (talk.over) continue;
            Page c = talk.current;
            if (c != null && c.vote()) { if (now - talk.shownAt >= c.auto) settle(talk); continue; }
            // Another line waiting behind one said in passing: on as soon as this one has typed out and been taken in.
            if (passing && !talk.queue.isEmpty() && c.text != null
                    && now - talk.shownAt >= DialogueTiming.ticks(c.text.getString()) + Speech.BREATH) { next(talk); continue; }
            if (c != null && c.auto > 0 && now - talk.shownAt >= c.auto) next(talk);
        }
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Talk talk = TALKS.get(event.getEntity().getUUID());
        if (talk != null && event.getEntity() instanceof ServerPlayer player) lose(talk, player);
    }

    // ------------------------------------------------------------------
    // For tests, previews and the reply command
    // ------------------------------------------------------------------

    /**
     * The page {@code talk} is showing, as it goes to every box (null between pages). Tests put it through the real
     * codec: single-player never encodes a packet, so a page the network can't carry shows only on a server.
     */
    public static DialoguePayload showing(Talk talk) {
        Page p = talk.current;
        if (p == null || p.text == null) return null;
        boolean narration = (p.flags & DialoguePayload.NARRATION) != 0;
        List<Component> options = new ArrayList<>();
        for (Option o : p.options) options.add(Component.literal(o.label()));
        return new DialoguePayload(talk.id, talk.page, narration ? -1 : talk.portrait, talk.name, p.text, options, p.flags,
                narration ? 0 : talk.voice);
    }

    /**
     * Every menu {@code open} leads to, for tests and the multiplayer check: each reached by its own path of replies from
     * a fresh talk with {@code player}, {@code onPage} seeing every page shown on the way. A menu seen before isn't
     * walked again, and it stops after 400 talks. Returns every question asked and every reply offered.
     */
    public static java.util.Set<String> explore(ServerPlayer player, Runnable open, Consumer<Talk> onPage) {
        java.util.Set<String> menus = new java.util.LinkedHashSet<>(), said = new java.util.LinkedHashSet<>();
        Deque<List<Integer>> todo = new ArrayDeque<>();
        todo.add(List.of());
        for (int runs = 0; !todo.isEmpty() && runs < 400; runs++) {
            List<Integer> path = todo.poll();
            end(of(player));
            open.run();
            Talk talk = of(player);
            if (talk == null) break;
            boolean reached = true;
            for (int k : path) {
                read(player, talk, onPage);
                if (talk.over || !talk.asking() || !choose(player, k)) { reached = false; break; }
            }
            if (!reached) continue;
            read(player, talk, onPage);
            if (talk.over || !talk.asking()) continue;
            List<String> replies = replies(talk);
            said.add(talk.line());
            said.addAll(replies);
            if (!menus.add(talk.line() + " " + replies)) continue;
            for (int i = 0; i < replies.size(); i++) {
                List<Integer> next = new ArrayList<>(path);
                next.add(i);
                todo.add(next);
            }
        }
        end(of(player));
        return said;
    }

    /** Clicks on through {@code talk}'s lines to its next question (or its end), {@code onPage} seeing each. */
    private static void read(ServerPlayer player, Talk talk, Consumer<Talk> onPage) {
        for (int guard = 0; guard < 64 && !talk.over; guard++) {
            if (talk.current != null && talk.current.text != null) onPage.accept(talk);
            if (talk.asking() || !advance(player)) return;
        }
    }

    /** The labels of the replies on the page showing, in order (tests walk menus by them). */
    public static List<String> replies(Talk talk) {
        List<String> out = new ArrayList<>();
        if (talk.current != null) for (Option o : talk.current.options) out.add(o.label());
        return out;
    }

    /** {@code player} clicks past the page they're reading (only its leader can). True if it moved on. */
    public static boolean advance(ServerPlayer player) {
        Talk talk = of(player);
        if (talk == null || talk.asking() || player != talk.player) return false;
        int page = talk.page;
        answer(talk, CONTINUE);
        return talk.over || talk.page != page;
    }

    /** Picks reply {@code k} (0 up) on the question {@code player} is reading (any of them, on a vote). True if it was taken. */
    public static boolean choose(ServerPlayer player, int k) {
        Talk talk = of(player);
        if (talk != null && talk.voting() && k >= 0 && k < talk.current.options.size()) { vote(talk, player, k); return true; }
        if (talk == null || !talk.asking() || k < 0 || k >= talk.current.options.size() || player != talk.player) return false;
        answer(talk, k);
        return true;
    }

    /** Clicks the conversation {@code player} is in through to the end as its leader, picking the first reply to each question. */
    public static void finish(ServerPlayer player) {
        Talk first = of(player);
        for (int guard = 0; guard < 64; guard++) {
            Talk talk = of(player);
            if (talk == null || talk != first) return;
            ServerPlayer lead = talk.player;
            if (talk.voting()) for (ServerPlayer p : List.copyOf(talk.viewers)) { if (of(p) == talk && talk.voting()) choose(p, 0); }
            else if (talk.asking()) choose(lead, 0);
            else if (!advance(lead)) { end(talk); return; }
        }
    }
}
