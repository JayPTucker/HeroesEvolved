package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * The quiet days, as Guynorman's radio tells them (docs/volume-two-chapter-one.md, "The radio"), and the one place that counts
 * them: from the day the girders fell ({@link RebornData#fell}). On the second morning after it people have stopped talking
 * and Peter's shop is open again; on the fourth he calls for help, once everyone the story waits for is on the server, and
 * goes on calling until they come. Once he has gone out himself it only hisses ({@link Aftermath}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadioCalls {
    /** The mornings (days since the girders) the shop opens again and the call comes. */
    static final int OPENS = 2, CALLS = 4;
    /** How many more days the call waits for the Endborn's first visit. */
    static final int PATIENCE = 4;
    /** From this hour a morning has begun for him, and until this one he doesn't ring anybody up for nothing. */
    static final int UP = 1_500, LATE = 14_000;
    /** How long the first night is quiet before he tries it, and how long after a call for help he calls again (ticks). */
    private static final int QUIET = 700, AGAIN = 20 * 150;

    static final String TEST = "Testing. Testing. This is Guynorman. Pete brought Lily home. She says you had to dash. Over. ...Do I say over?";
    /** What he says on the days between, by the day: whoever is on the server hears each once. */
    static final List<String> QUIET_DAYS = List.of(
            "Morning! Guynorman. Only me. How's the chest? And how's your friend? The one with the sword?",
            "It's me again. Lily's out with her notebook. She won't say what for. If you see her, tell her there's soup.",
            "Nobody's said a word about that rope since yesterday. They've moved on to the weather. I thought you'd like to know. Over.");
    static final String HELP = "Is anybody there? Please. It's Lily. She's not in her bed, she's not at the mill, she's not anywhere. Come to the house. Please come to the house.";
    static final List<String> STILL = List.of(
            "It's Guynorman. Are you coming? I'm at the house. I don't want to go out in case she comes back.",
            "Please. Whoever's nearest. I've put the kettle on twice and I don't remember either of them.");

    private static long called = -1;
    private static int times;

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
    /** What this hour of this day is for. */
    static void look(MinecraftServer server) {
        Beat beat = Reborn.beat(server);
        if (beat.before(Beat.LOW) || beat.from(Beat.TRACKER)) return;
        int day = day(server);
        long hour = server.overworld().getDayTime() % 24_000;
        boolean morning = hour >= UP && hour < LATE;
        if (beat == Beat.LOW && (day > OPENS || day == OPENS && morning)) Reborn.go(server, beat = Beat.SHOP);
        if (beat == Beat.SHOP && RebornData.get(server).flag(Reborn.VISITED)) Reborn.go(server, beat = Beat.VISITED);
        int calls = calls(server);
        if (beat.from(Beat.SHOP) && beat.before(Beat.CALL) && (day > calls || day == calls && morning) && Beat.CALL.before(Beat.BUILT.step(1)) && Reborn.missing(server).isEmpty()) {
            Reborn.go(server, beat = Beat.CALL);
            called = -1;
            times = 0;
        }
        if (beat == Beat.CALL) { help(server); return; }
        if (day == 0 && Reborn.days(server) * Days.DAY > QUIET && !BarnNight.playing()) quiet(server, "radio:test", TEST);
        else if (day >= 1 && day <= QUIET_DAYS.size() && morning) quiet(server, "radio:" + day, QUIET_DAYS.get(day - 1));
    }

    /** One of the lines nobody needs: each player who can hear it hears it once. */
    private static void quiet(MinecraftServer server, String id, String line) {
        RebornData data = RebornData.get(server);
        for (ServerPlayer p : listening(server)) if (data.flag(id + ":" + p.getUUID(), true)) Radios.call(List.of(p), line);
    }

    /** He calls until they come: whoever has lost theirs reads it in the Journal. */
    private static void help(MinecraftServer server) {
        long now = server.getTickCount();
        if (TrackerScene.playing() || called >= 0 && now - called < AGAIN) return;
        List<ServerPlayer> all = listening(server);
        if (all.isEmpty()) return;
        String line = times == 0 ? HELP : STILL.get((times - 1) % STILL.size());
        called = now;
        times++;
        Radios.call(all, line);
    }

    /** Everyone in the new world with one of his radios on them who isn't in the middle of something. */
    static List<ServerPlayer> listening(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(p -> p.level().dimension() == NewWorld.WORLD && p.isAlive() && !p.isSpectator() && !p.isSleeping()
                && Dialogue.of(p) == null && !CutsceneGuard.watching(p) && Radios.has(p)).toList();
    }

    /** The console moved the story: he begins from the beginning. */
    static void again() { called = -1; times = 0; }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { called = -1; times = 0; }
}
