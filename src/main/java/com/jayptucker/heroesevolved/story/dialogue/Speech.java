package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Every line a character speaks out loud, in one place. The user, December 19, 2026: "NO ONE, not a single NPC should be
 * speaking in chat anymore. It's all dialogue boxes unless what they are saying is supposed to be in the background
 * (during a fight or something)."
 * <ul>
 *   <li>{@link #say}: the line goes to the dialogue box ({@link Dialogue}), as a page said in passing. The box is drawn
 *   over the HUD, not as a screen (gui/screen/DialogueScreen), so the player keeps moving; it goes on and shuts by itself
 *   once read ({@link #LINGER}). If the player is reading that speaker's box already, the line joins it and comes up as
 *   soon as the one before has typed out ({@link #BREATH}); a line from someone else waits for the box to be free.</li>
 *   <li>{@link #voice}: the same, from a voice with no body to show (a call over the radio, a whisper with nobody there).</li>
 *   <li>{@link #aside}: a line said in the background, in chat as {@code <Name> line}: a taunt mid-fight, a cry across a
 *   crowded street, a word thrown over the shoulder on the run. Choose it at the call, on purpose.</li>
 * </ul>
 * A line meant for the box still goes to chat for a listener who can only overhear it: one in a conversation face to
 * face with someone else (the box would cut it off), one out of earshot ({@link #EARSHOT}), or one whose box stayed busy
 * until the line went stale ({@link #STALE}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Speech {
    /** How long a line said in passing stays up once it has typed out, before its box goes on or shuts by itself. */
    public static final int LINGER = 50;
    /** The breath after a line has typed out before the next waiting behind it comes up. */
    static final int BREATH = 14;
    /**
     * How far off a listener a scene speaks to can be and still be spoken to rather than overhear: a scene names its
     * listeners, and a voice from inside a breach or across a hall is still meant for them.
     */
    public static final double EARSHOT = 48;
    /** How long a line from someone else waits for the box to be free before it is only overheard (chat). */
    public static final int STALE = 200;
    /** How many lines from others can wait for one listener; past that the oldest is only overheard. */
    static final int WAITING = 4;
    /** The portrait of a voice with no body: an empty frame over the nameplate. */
    public static final int NO_FACE = -1;

    private record Line(Entity speaker, int portrait, Component name, int voice, Component text, boolean shout, long at) {}
    private static final Map<ServerPlayer, Deque<Line>> WAITING_LINES = new IdentityHashMap<>();

    private Speech() {}

    /** {@code speaker} (shown as {@code name}, typing blips at {@code voice}) says {@code line} to each of {@code listeners}. */
    public static void say(Entity speaker, Component name, int voice, String line, boolean shout, Collection<ServerPlayer> listeners) {
        for (ServerPlayer p : listeners) say(p, speaker, name, voice, Component.literal(line), shout, EARSHOT);
    }

    /** {@code speaker} says {@code line} to {@code p}, in the dialogue box. */
    public static void say(ServerPlayer p, Entity speaker, Component name, int voice, String line, boolean shout) {
        say(p, speaker, name, voice, Component.literal(line), shout, EARSHOT);
    }

    /** As above, a translated line. */
    public static void say(ServerPlayer p, Entity speaker, Component name, int voice, Component line, boolean shout) {
        say(p, speaker, name, voice, line, shout, EARSHOT);
    }

    /**
     * As {@link #say(ServerPlayer, Entity, Component, int, String, boolean)}, to a listener up to {@code reach} blocks
     * away (a speech made to a whole room).
     */
    public static void say(ServerPlayer p, Entity speaker, Component name, int voice, Component line, boolean shout, double reach) {
        boolean near = speaker.level() == p.level() && p.distanceToSqr(speaker) <= reach * reach;
        if (!near) { aside(p, name, line); return; }
        deliver(p, new Line(speaker, speaker.getId(), name, voice, line, shout, now(p)));
    }

    /**
     * A voice with no body to show says {@code line} to {@code p}, in the dialogue box with an empty frame for a face: a
     * call over the radio, a whisper from nobody they can see. Lines under one {@code name} share a box.
     */
    public static void voice(ServerPlayer p, Component name, int voice, Component line, boolean shout) {
        deliver(p, new Line(p, NO_FACE, name, voice, line, shout, now(p)));
    }

    /** A line said in the background, to each of {@code listeners}' chat. */
    public static void aside(Component name, String line, Collection<ServerPlayer> listeners) {
        for (ServerPlayer p : listeners) aside(p, name, line);
    }

    /** A line said in the background, to {@code p}'s chat, as {@code <Name> line}. */
    public static void aside(ServerPlayer p, Component name, String line) { aside(p, name, Component.literal(line)); }

    /** As above, a translated line. */
    public static void aside(ServerPlayer p, Component name, Component line) {
        p.sendSystemMessage(Component.literal("<").append(name.copy()).append(Component.literal("> ")).append(line.copy()));
    }

    /** Whoever is speaking to {@code listeners} in passing is cut off where they are: the box goes, mid-word or not. (A conversation is left alone.) */
    public static void cut(Collection<ServerPlayer> listeners) {
        for (ServerPlayer p : java.util.List.copyOf(listeners)) {
            WAITING_LINES.remove(p);
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null && talk.passing()) Dialogue.end(talk);
        }
    }

    /** How long a line said in passing stays up: its typing, then {@link #LINGER} to read it. */
    public static int ticks(String line) { return DialogueTiming.ticks(line) + LINGER; }
    public static int ticks(Component line) { return ticks(line.getString()); }

    /** How many lines from others wait for {@code p}'s box to be free (tests read it). */
    public static int waiting(ServerPlayer p) {
        Deque<Line> q = WAITING_LINES.get(p);
        return q == null ? 0 : q.size();
    }

    private static void deliver(ServerPlayer p, Line l) {
        if (!p.isAlive()) { aside(p, l.name, l.text); return; }
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk != null && !talk.over() && same(talk, l)) { Dialogue.append(talk, page(l)); return; }
        if (talk != null && !talk.passing()) { aside(p, l.name, l.text); return; }
        Deque<Line> q = WAITING_LINES.get(p);
        if (talk != null || q != null && !q.isEmpty()) {
            // Someone else's line is up: this one waits its turn, a few at most.
            q = WAITING_LINES.computeIfAbsent(p, k -> new ArrayDeque<>());
            for (Line waiting : q)
                if (waiting.speaker == l.speaker && waiting.portrait == l.portrait && waiting.name.getString().equals(l.name.getString())) {
                    // Joins the box its speaker's earlier line will open.
                    q.addLast(l);
                    trim(p, q);
                    return;
                }
            q.addLast(l);
            trim(p, q);
            return;
        }
        open(p, l);
    }

    private static boolean same(Dialogue.Talk talk, Line l) {
        return talk.speaker == l.speaker && talk.portrait == l.portrait && talk.name.getString().equals(l.name.getString());
    }

    private static void open(ServerPlayer p, Line l) {
        Dialogue.start(p, l.speaker, l.portrait, l.name, l.voice, page(l), null);
    }

    private static void trim(ServerPlayer p, Deque<Line> q) {
        while (q.size() > WAITING) { Line old = q.pollFirst(); aside(p, old.name, old.text); }
    }

    private static Dialogue.Script page(Line l) {
        return new Dialogue.Script().passing(l.text, l.shout, ticks(l.text));
    }

    private static long now(ServerPlayer p) { return p.server.getTickCount(); }

    /** Lines waiting for a free box: the next speaker's come up as soon as it is, together; stale ones are overheard. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (WAITING_LINES.isEmpty()) return;
        for (Iterator<Map.Entry<ServerPlayer, Deque<Line>>> it = WAITING_LINES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = e.getKey();
            Deque<Line> q = e.getValue();
            if (p.isRemoved() || p.hasDisconnected()) { it.remove(); continue; }
            long now = now(p);
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk == null || !talk.passing()) {
                while (!q.isEmpty() && (now - q.peekFirst().at > STALE || talk != null || !p.isAlive())) {
                    Line old = q.pollFirst();
                    aside(p, old.name, old.text);
                }
            }
            if (talk == null && !q.isEmpty()) {
                Line first = q.pollFirst();
                open(p, first);
                Dialogue.Talk opened = Dialogue.of(p);
                // The same speaker's other waiting lines join the box it opened.
                for (Iterator<Line> rest = q.iterator(); rest.hasNext(); ) {
                    Line l = rest.next();
                    if (opened != null && same(opened, l)) { Dialogue.append(opened, page(l)); rest.remove(); }
                }
            }
            if (q.isEmpty()) it.remove();
        }
    }
}
