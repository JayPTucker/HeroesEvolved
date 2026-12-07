package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The server's side of Sylar's snatch on the Last Day ({@link Snatch} has the timing and the geometry, shared with the
 * drawing). After the wave, once someone is on their way back from Theresa to Guynorman with their hands free, and after a random
 * moment more, at a point in the fight where it can be held ({@link LastDayFight#holdable}), Sylar breaks off and comes
 * for them: lifts them by the throat and says "You...". The box offers two answers; the moment they answer (or after
 * {@link Snatch#REPLY_WAIT} without one) he begins his reply, and Peter hits him before he can finish. Once a day.
 */
final class LastDaySnatch {
    /** What they can say back. */
    static final String[] REPLIES = {"Who— who are you??", "I... don't know what you're talking about..."};
    /** What he begins to say to each, cut off by Peter as its dash is typed. */
    static final String[] ANSWERS = {"You don't remember me. Not yet. But I remember yo—",
            "Don't. I know exactly what you are. I've watched you—"};
    /** The client's stand-in for Sylar, for the box's portrait ({@code gui/screen/DialogueScreen}'s stand-ins). */
    static final int SYLAR_PORTRAIT = Snatch.PORTRAIT;
    /** Pitch of his voice in the box, in hundredths. */
    static final int VOICE = 62;

    Snatch snatch = Snatch.NONE;
    ServerPlayer victim;
    /** How long someone has been on their way back to Guynorman, and how long to let them before he comes. */
    int eligible;
    final int delay;
    boolean done;
    int reply = -1;
    private Dialogue.Talk talk;

    LastDaySnatch(RandomSource random) { delay = 20 + random.nextInt(60); }

    /** The fight's own clock at light tick {@code t}. */
    int fight(int t) { return (int) snatch.fight(t); }

    /**
     * Every tick of the light: watches for someone to take, then plays it. {@code candidates}: the members on their way
     * back to Guynorman right now (the caller decides who is). True when clients need the snatch sent again.
     */
    boolean tick(ServerLevel city, int t, List<ServerPlayer> candidates, LastDayFight.Facades f) {
        if (!snatch.on()) {
            if (done || !LastDayFight.holdable(t)) return false;
            if (candidates.isEmpty()) { eligible = 0; return false; }
            if (++eligible < delay) return false;
            begin(candidates.get(city.random.nextInt(candidates.size())), t);
            return true;
        }
        if (done) return false;
        int u = t - snatch.start();
        boolean gone = victim == null || victim.isRemoved() || !victim.isAlive() || victim.level() != city;
        if (snatch.rescue() < 0) {
            // They answered, didn't, or are gone: he begins his reply and Peter comes.
            if (gone && u >= Snatch.GRIP) return rescueAt(t + Snatch.PETER_RUN);
            if (u >= Snatch.YOU + Snatch.REPLY_WAIT) return rescueAt(t + Snatch.PETER_RUN);
        }
        if (!gone && snatch.gripping(t)) hold(snatch.held(t, f));
        if (u == Snatch.YOU && !gone) ask(city);
        if (snatch.rescue() >= 0 && t == snatch.rescue()) release(f);
        if (!snatch.playing(t + 1)) { done = true; Dialogue.end(talk); }
        return false;
    }

    /** Starts it now on {@code p} (also for tests and previews). */
    void begin(ServerPlayer p, int t) {
        victim = p;
        Dialogue.end(Dialogue.of(p));
        Vec3 from = p.position();
        snatch = new Snatch(t, p.getId(), from, Snatch.findHold(p.level(), from, Snatch.sylarAt(t, PrologueService.facades())), -1);
    }

    /** Peter's hit at light tick {@code at}. Always true (the clients need it). */
    private boolean rescueAt(int at) {
        snatch = snatch.rescued(Math.max(at, snatch.start() + Snatch.GRIP + 4));
        return true;
    }

    /** How far the body may drift from his grip before the server puts it back (blocks). */
    static final double DRIFT = 1.0;

    /**
     * Hangs them in the air in his grip. Their own client moves them along the same path ({@code LastDayArt}, from the
     * shared timing) and eases their eyes to his every frame, so the view stays smooth. A teleport every tick, with the
     * server's stale copy of their turn, snapped the view back and stopped the camera's in-between frames: the turn
     * shook (Trello #223). So only a body that has drifted (a late or lagging client, a test body with no client) is put
     * back, and never its turn.
     */
    private void hold(Vec3 at) {
        if (victim.position().distanceToSqr(at) > DRIFT * DRIFT)
            victim.connection.teleport(at.x, at.y, at.z, 0, 0, net.minecraft.world.entity.RelativeMovement.ROTATION);
        victim.absMoveTo(at.x, at.y, at.z);
        victim.setDeltaMovement(Vec3.ZERO);
        victim.fallDistance = 0;
        Airborne.moved(victim);
    }

    /** "You..." and their two answers, in the box, his face in the portrait. */
    private void ask(ServerLevel city) {
        Dialogue.Script s = new Dialogue.Script()
                .ask("You...", null,
                        Dialogue.option(REPLIES[0], b -> answered(b, 0)),
                        Dialogue.option(REPLIES[1], b -> answered(b, 1)));
        talk = Dialogue.start(victim, victim, SYLAR_PORTRAIT, Component.literal(Role.SYLAR.display).withStyle(Role.SYLAR.color), VOICE, s, null);
    }

    /** They answered: he begins to, and Peter hits him just as he gets to the end of it. */
    private void answered(Dialogue.Script then, int k) {
        reply = k;
        String line = ANSWERS[k];
        then.hold(line, null, 0, false);
        int t = PrologueService.lightTick();
        rescueAt(t + Math.max(Snatch.PETER_RUN, DialogueTiming.ticks(line) - 1));
        PrologueService.snatchChanged(victim.server);
    }

    /** Peter hits him: the box shuts, the grip lets go, and they drop. */
    private void release(LastDayFight.Facades f) {
        Dialogue.end(talk);
        if (victim == null || victim.isRemoved()) return;
        Vec3 away = victim.position().subtract(snatch.hold(f)).multiply(1, 0, 1);
        if (away.lengthSqr() > 1e-4) away = away.normalize().scale(0.25);
        victim.setDeltaMovement(away.x, 0.1, away.z);
        victim.hurtMarked = true;
        victim.fallDistance = 0;
        Airborne.moved(victim);
    }

    /** Whether {@code p} is the one in his grip (nothing else should start a conversation with them or move them). */
    boolean holding(ServerPlayer p) { return snatch.on() && !done && victim == p; }
}
