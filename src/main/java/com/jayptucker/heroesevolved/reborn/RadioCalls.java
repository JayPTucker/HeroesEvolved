package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The quiet days, as Guynorman's radio tells them (docs/volume-two-chapter-one.md, "The radio"), and the one place that counts
 * them: from the day the girders fell ({@link RebornData#fell}). On the second morning after it people have stopped talking
 * and Peter's shop is open again; on the fourth he calls for help, once everyone the story waits for is on the server, and
 * goes on calling, now and then ({@link Gathering#due}), until they come. He calls once more when they come out of the ship without her ({@link #moved}): there is
 * another tracker on his wall. Once he has gone out himself it only hisses ({@link Aftermath}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadioCalls {
    /** The mornings (days since the girders) the shop opens again and the call comes. */
    static final int OPENS = 2, CALLS = 4;
    /** How many more days the call waits for the Endborn's first visit. */
    static final int PATIENCE = 4;
    /** From this hour a morning has begun for him, and until this one he doesn't ring anybody up for nothing. */
    static final int UP = 1_500, LATE = 14_000;
    /** How long the first night is quiet before he tries it, and how long that call is left to be heard (ticks). */
    private static final int QUIET = 700, HEARD = 200;

    static final String TEST = "Testing. Testing. This is Guynorman. Pete brought Lily home. She says you had to dash. Over. ...Do I say over?";
    /** The same where there is no Pete to have brought her. */
    static final String ALONE = "Testing. Testing. This is Guynorman. Lily's home. She says you had to dash. Over. ...Do I say over?";
    /** What he says on the days between, by the day: whoever is on the server hears each once. */
    static final List<String> QUIET_DAYS = List.of(
            "Morning! Guynorman. Only me. How's the chest? And how's your friend? The one with the sword?",
            "It's me again. Lily's out with her notebook. She won't say what for. If you see her, tell her there's soup.",
            "Nobody's said a word about that rope since yesterday. They've moved on to the weather. I thought you'd like to know. Over.");
    static final String HELP = "Is anybody there? Please. It's Lily. She's not in her bed, she's not at the mill, she's not anywhere. Come to the house. Please come to the house.";
    static final List<String> STILL = List.of(
            "It's Guynorman. Are you coming? I'm at the house. I don't want to go out in case she comes back.",
            "Please. Whoever's nearest. I've put the kettle on twice and I don't remember either of them.");

    /** The flag of {@link RebornData}: he has called about the tracker moving. Whoever missed it, or wouldn't say, finds him at home. */
    static final String MOVED = "radio:moved";
    /** How far from the one he talks to the others hear it too, how near his own house nobody needs a radio, and how long after somebody was last hurt he leaves them alone. */
    private static final double NEAR = 24, BY_HIM = 64;
    private static final int BUSY = 100;

    /** When he last called each of them for help (server ticks), and how often he has. */
    record Called(long at, int times) {}
    static final Map<UUID, Called> CALLED = new HashMap<>();

    private RadioCalls() {}

    /** Days since the girders fell, by the calendar: 0 that day and that night, 1 the next morning. -1: they haven't. */
    public static int day(MinecraftServer server) {
        long fell = RebornData.get(server).fell;
        return fell < 0 ? -1 : (int) Math.max(0, Math.floorDiv(Days.clock(server.overworld()), Days.DAY) - Math.floorDiv(fell, Days.DAY));
    }

    /**
     * The day he calls: the fourth, or the second after the Endborn's first visit if rain or an empty world put that off, so
     * there is always a day between to tell Peter. Not for ever.
     */
    static int calls(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || !WorldEvent.NIGHTS.on(world)) return CALLS;
        long came = Nights.firstNight(server);
        return came < 0 ? CALLS + PATIENCE : (int) Math.clamp(came - 1 - Math.floorDiv(RebornData.get(server).fell, Days.DAY) + 2, CALLS, CALLS + PATIENCE);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 40 == 11 && Reborn.running(server)) look(server);
    }
    /** Whether they have been. (A world shut in the middle of that night never saw the end of it: the morning after, it is behind them all the same.) */
    private static boolean visited(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        return RebornData.get(server).flag(Reborn.VISITED) || world != null && Nights.behind(world);
    }

    /** What this hour of this day is for. */
    static void look(MinecraftServer server) {
        Beat beat = Reborn.beat(server);
        if (beat == Beat.FAR) moved(server, listening(server));
        if (beat.before(Beat.LOW) || beat.from(Beat.TRACKER)) return;
        int day = day(server);
        long hour = server.overworld().getDayTime() % 24_000;
        boolean morning = hour >= UP && hour < LATE;
        if (beat == Beat.LOW && (day > OPENS || day == OPENS && morning)) Reborn.go(server, beat = Beat.SHOP);
        if (beat == Beat.SHOP && visited(server)) { Reborn.visited(server); beat = Reborn.beat(server); }
        int calls = calls(server);
        if (beat.from(Beat.SHOP) && beat.before(Beat.CALL) && (day > calls || day == calls && morning) && Beat.CALL.before(Beat.BUILT.step(1)) && Reborn.missing(server).isEmpty()) {
            Reborn.go(server, beat = Beat.CALL);
            again();
        }
        if (beat == Beat.CALL) { if (!TrackerScene.playing()) help(listening(server), server.getTickCount()); return; }
        if (day == 0 && Reborn.days(server) * Days.DAY > QUIET && !BarnNight.playing()) quiet(server, "radio:test", OldPeter.here(server) ? TEST : ALONE);
        else if (day >= 1 && day <= QUIET_DAYS.size() && morning) quiet(server, "radio:" + day, QUIET_DAYS.get(day - 1));
    }

    /** Whether the first night at the barn is still Peter's and his: what comes after dark waits for them to have had their say ({@code nights/Nights}). */
    public static boolean holdsTheNight(MinecraftServer server) {
        return BarnNight.playing() || Reborn.at(server, Beat.LOW) && day(server) == 0 && Reborn.days(server) * Days.DAY <= QUIET + HEARD;
    }

    /** One of the lines nobody needs: each player who can hear it hears it once. */
    private static void quiet(MinecraftServer server, String id, String line) {
        RebornData data = RebornData.get(server);
        for (ServerPlayer p : listening(server)) if (data.flag(id + ":" + p.getUUID(), true)) Radios.call(List.of(p), line);
    }

    /** They are out of the ship, and the needle on his own wall has swung round: he asks the first of them who can answer. */
    static void moved(MinecraftServer server, List<ServerPlayer> hear) {
        RebornData data = RebornData.get(server);
        Run ship = Dungeons.run(Freighter.NAME);
        if (data.flag(MOVED)) return;
        // (Not to somebody standing in front of him: they can tell him.)
        StoryActorEntity him = Neighbour.guynorman();
        List<ServerPlayer> out = hear.stream().filter(p -> Reborn.waitsFor(server, p.getUUID()) && (ship == null || ship.room(p.position()) < 0) && (him == null || p.level() != him.level() || p.distanceTo(him) > BY_HIM)
                && (p.getLastHurtByMob() == null || p.tickCount - p.getLastHurtByMobTimestamp() > BUSY)).toList();
        if (out.isEmpty()) return;
        data.flag(MOVED, true);
        ServerPlayer first = out.getFirst();
        List<ServerPlayer> round = out.stream().filter(p -> p.distanceTo(first) < NEAR).toList();
        round.forEach(Radios::crackle);
        Dialogue.group(first, round, first, Speech.NO_FACE, Radios.name(), Neighbour.VOICE, movedScript(server), null);
    }
    static Dialogue.Script movedScript(MinecraftServer server) {
        return new Dialogue.Script()
                .say("Hello? Are you there? It's stopped. I made two, I always make two, and I've been stood here looking at the other one. It stopped, and it's started again, and it's pointing somewhere else.")
                .ask("Have you got her? ...Is she with you?", null,
                        Dialogue.option("They've moved her. To Noonday.", then -> then.say("Noonday? That's the survey people. What would, no. No. Just bring her home.", () -> server.execute(() -> Reborn.go(server, Beat.NOONDAY)))),
                        Dialogue.option("We'll come and tell you.", then -> then.say("Tell me what? ...No. All right. I'm here. I'm not going anywhere.")));
    }

    /** He calls until they come: whoever has lost theirs reads it on the tracker. */
    static void help(List<ServerPlayer> hear, long now) {
        for (ServerPlayer p : hear) {
            Called last = CALLED.get(p.getUUID());
            if (last != null && !Gathering.due(last.at, now)) continue;
            int times = last == null ? 0 : last.times;
            CALLED.put(p.getUUID(), new Called(now, times + 1));
            Radios.call(List.of(p), times == 0 ? HELP : STILL.get((times - 1) % STILL.size()));
        }
    }

    /** Everyone in the new world with one of his radios on them who isn't in the middle of something. */
    static List<ServerPlayer> listening(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(p -> p.level().dimension() == NewWorld.WORLD && p.isAlive() && !p.isSpectator() && !p.isSleeping()
                && Dialogue.of(p) == null && !CutsceneGuard.watching(p) && Radios.has(p)).toList();
    }

    /** The console moved the story: he begins from the beginning. */
    static void again() { CALLED.clear(); }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { CALLED.clear(); }
}
