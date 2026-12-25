package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.jayptucker.heroesevolved.network.EclipseVisualSyncService;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.turning.NoonFight;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Comparator;
import java.util.List;

/**
 * Coordinates Eclipse timing, dormant-power rolls, and global announcements.
 *
 * <p>An Eclipse falls on every {@link EclipseCalendar#intervalDays() Nth} day with its peak at
 * noon. The moon comes onto the sun (approach), covers it completely (totality), then goes
 * off it (departure). Dormant powers are handed out at totality, and only totality suppresses
 * powers. The first power a world ever sees is always Space-Time Manipulation, given to one
 * player chosen at random from everyone online at that totality; every later power is random.
 *
 * <p>There are two suns ({@link EclipseSky}): the old world's, which all of the above is about, and the new world's (2.0),
 * whose first Eclipse comes {@link #FIRST_AFTER_LANDFALL} days after the first landfall and whose totality gives one of
 * the new powers to everyone under it who has none ({@code newpower/Sleepers.totality}), for as long as it is dark. A
 * method that names no sky is about the old world's.
 *
 * <p>Now and then ({@link EclipseSavedData#nextIsRing}) the calendar's Eclipse is a <b>ring of fire</b>: the moon is too far off to
 * cover the sun, so its middle is a {@link Phase#RING} and not totality. It hands out powers and charges Helixite as totality does,
 * but nothing goes dark: no power falls silent, no blackout comes, and everyone out under it is stronger ({@link Ringlight}).
 */
public final class EclipseService {
    private static final ResourceLocation SOMETHING_FEELS_DIFFERENT_ADVANCEMENT =
            ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "something_feels_different"
            );

    private EclipseService() {
    }

    /**
     * The new world's first Eclipse: at noon this many days after the day someone first lands there (or after the day this
     * was first run, in a world where they already had). By then whatever slept in those who crossed has had a night to
     * wake in, and whoever has none has not waited long.
     */
    public static final int FIRST_AFTER_LANDFALL = 2;
    /** How often, in the new world's totality, anyone without a power is looked for (ticks). */
    private static final int GIVES_EVERY = 10;

    /** The day time seen last tick, to notice a jump ({@code /time add}); {@link #seenFor} is the server it was seen on. */
    private static long seenDayTime;
    private static MinecraftServer seenFor;
    /** A day time that moves further than this in one tick was set, not lived through. */
    static final long JUMP = 1_200;

    public static void tick(MinecraftServer server) {
        long dayTime = server.overworld().getDayTime();
        EclipseCalendar.setIntervalDays(HeroesEvolvedConfig.COMMON.eclipseIntervalDays.get());
        for (EclipseSky sky : EclipseSky.values()) tick(server, sky, dayTime);
        seenFor = server;
        seenDayTime = dayTime;
    }

    /** Whether Eclipses come by themselves under {@code sky}: its switch, and in the new world, someone there to see one. */
    private static boolean comes(MinecraftServer server, EclipseSky sky) {
        ServerLevel level = server.getLevel(sky.dimension);
        return level != null && WorldEvent.ECLIPSE.on(level) && (sky == EclipseSky.OLD || NewWorldData.get(server).any());
    }

    private static void tick(MinecraftServer server, EclipseSky sky, long dayTime) {
        EclipseSavedData eclipseData = EclipseSavedData.get(server, sky);
        long gameTime = server.overworld().getGameTime();
        long day = EclipseCalendar.day(dayTime);
        boolean comes = comes(server, sky);
        if (sky == EclipseSky.NEW && comes && anchorAfterLandfall(eclipseData, dayTime)) {
            EclipseVisualSyncService.syncToAll(server);
            HeroesEvolved.LOGGER.info("The new world's first Eclipse comes on day {}.", eclipseData.anchorDay() + 1);
        }
        EclipseCalendar.setAnchorDay(sky, eclipseData.anchorDay());
        if (keepNext(eclipseData, EclipseCalendar.intervalDays(), day)) {
            EclipseCalendar.setAnchorDay(sky, eclipseData.anchorDay());
            EclipseVisualSyncService.syncToAll(server);
            HeroesEvolved.LOGGER.info("Eclipses come every {} days now, on from the one of day {}.", EclipseCalendar.intervalDays(), eclipseData.anchorDay() + 1);
        }
        if (seenFor == server && comes && catchUp(sky, eclipseData, seenDayTime, dayTime)) {
            EclipseCalendar.setAnchorDay(sky, eclipseData.anchorDay());
            EclipseVisualSyncService.syncToAll(server);
        }
        // Noonday's light is what the Director's fight is about: nothing crosses the sun over it.
        if (sky == EclipseSky.NEW && NoonFight.now() != null) {
            keepClear(server, sky, day);
            return;
        }

        if (eclipseData.isActive()) {
            Phase phase = eclipseData.timeline().phaseAt(gameTime);

            if (phase == Phase.NONE) {
                end(server, sky);
            } else if (phase != eclipseData.announced()) {
                enterPhase(server, sky, eclipseData, phase);
            } else if (phase.middle() && sky == EclipseSky.NEW && gameTime % GIVES_EVERY == 0) {
                handOutNewPowers(server, witnesses(server, sky));
            }
            return;
        }

        eclipseData.rewindCalendar(day);

        if (!comes || !EclipseCalendar.isEclipseDay(sky, day) || eclipseData.lastEclipseDay() == day) {
            return;
        }

        EclipseTimeline planned = configuredTimeline(0, false);
        long sinceFirstContact = EclipseCalendar.timeOfDay(dayTime)
                - EclipseCalendar.firstContactTimeOfDay(planned.approachTicks(), planned.totalityTicks());

        // A server that comes up mid-Eclipse joins it in progress, so the peak still lands at noon.
        if (sinceFirstContact >= 0 && sinceFirstContact < planned.endGameTime()) {
            begin(server, sky, configuredTimeline(gameTime - sinceFirstContact, nextIsRing(eclipseData)), day);
        }
    }

    /**
     * The days between Eclipses are {@code days} now and were something else when {@code data}'s calendar was last counted (the
     * default went from 10 to 20, or a server set its own): the Eclipse everyone is waiting for still comes on its day,
     * and the new count runs from that one. On an Eclipse's own day, once it has begun, it runs from today's. A world whose
     * story has yet to set its first Eclipse has nothing to keep. Returns whether it moved the calendar.
     */
    public static boolean keepNext(EclipseSavedData data, int days, long today) {
        int before = data.intervalDays();
        data.countBy(days);
        if (before <= 0 || before == days || data.neverEclipsed()) return false;
        long first = data.anchorDay() == EclipseCalendar.UNANCHORED ? before - 1 : data.anchorDay();
        // (Rounded up to a whole count, and none before the first.)
        data.anchor(data.lastEclipseDay() == today ? today : first + Math.max(0, Math.ceilDiv(today - first, before)) * before);
        return true;
    }

    /**
     * Time was skipped forward from {@code from} to {@code to} ({@code /time add 2d}, Trello #288) past an Eclipse's
     * totality that never ran: the Eclipse, and the powers it hands out, are not lost. The calendar is anchored again so
     * the missed Eclipse comes at the next noon (today's, if first contact is still ahead), and the cycle runs on from
     * there. Before the story has set the calendar it waits for the story instead. Returns whether it moved the calendar.
     */
    public static boolean catchUp(EclipseSavedData data, long from, long to) { return catchUp(EclipseSky.OLD, data, from, to); }

    static boolean catchUp(EclipseSky sky, EclipseSavedData data, long from, long to) {
        if (to - from <= JUMP || data.neverEclipsed() && data.anchorDay() == EclipseCalendar.UNANCHORED) return false;
        EclipseTimeline planned = configuredTimeline(0, false);
        long over = EclipseCalendar.PEAK_TIME_OF_DAY + planned.totalityTicks() / 2;
        long missed = -1;
        for (long e = EclipseCalendar.nextEclipseDay(sky, EclipseCalendar.day(from)); e * EclipseCalendar.TICKS_PER_DAY + over <= to;
             e = EclipseCalendar.nextEclipseDay(sky, e + 1)) {
            if (e * EclipseCalendar.TICKS_PER_DAY + over > from && data.lastEclipseDay() != e) missed = e;
        }
        if (missed < 0) return false;
        long firstContact = EclipseCalendar.firstContactTimeOfDay(planned.approachTicks(), planned.totalityTicks());
        long next = EclipseCalendar.day(to) + (EclipseCalendar.timeOfDay(to) < firstContact ? 0 : 1);
        data.anchor(next);
        HeroesEvolved.LOGGER.info("Time was skipped past the Eclipse of day {}; it comes on day {} instead.", missed + 1, next + 1);
        return true;
    }

    /**
     * Nothing crosses the sun today: someone alone is about to fall out of the new world's sunny sky ({@code
     * newworld/NewWorld.sunny}, which may have just moved the clock on from {@code from}). An Eclipse due today, or under
     * way and not yet total, comes tomorrow instead with the powers it hands out, and the cycle runs on from there; one
     * past that has handed them out, and is only over.
     */
    public static void clearSky(MinecraftServer server, long from) {
        long now = server.overworld().getDayTime(), day = EclipseCalendar.day(now);
        EclipseCalendar.setIntervalDays(HeroesEvolvedConfig.COMMON.eclipseIntervalDays.get());
        for (EclipseSky sky : EclipseSky.values()) {
            EclipseSavedData data = EclipseSavedData.get(server, sky);
            EclipseCalendar.setAnchorDay(sky, data.anchorDay());
            // The day skipped over just now, before the next tick finds it and puts its Eclipse at today's noon.
            if (catchUp(sky, data, from, now)) EclipseCalendar.setAnchorDay(sky, data.anchorDay());
            // The new world's first is counted from the day they really land on.
            if (sky == EclipseSky.NEW && data.neverEclipsed() && data.anchorDay() != EclipseCalendar.UNANCHORED && data.anchorDay() < day + FIRST_AFTER_LANDFALL) {
                data.anchor(day + FIRST_AFTER_LANDFALL);
                EclipseCalendar.setAnchorDay(sky, data.anchorDay());
            }
            keepClear(server, sky, day);
        }
        seenFor = server;
        seenDayTime = now;
        EclipseVisualSyncService.syncToAll(server);
    }

    /** Nothing is on {@code sky}'s sun today: what is goes off it, and one still owed its hand-out comes tomorrow instead. */
    private static void keepClear(MinecraftServer server, EclipseSky sky, long day) {
        EclipseSavedData data = EclipseSavedData.get(server, sky);
        boolean on = data.isActive();
        boolean owed = on ? phase(server, sky) == Phase.APPROACH && EclipseCalendar.isEclipseDay(sky, data.lastEclipseDay())
                : EclipseCalendar.isEclipseDay(sky, day) && data.lastEclipseDay() != day && comes(server, sky);
        if (!on && !owed) return;
        data.end();
        if (owed) {
            data.anchor(day + 1);
            EclipseCalendar.setAnchorDay(sky, day + 1);
        }
        EclipseVisualSyncService.syncToAll(server);
        HeroesEvolved.LOGGER.info("The sky is kept clear on day {}{}", day + 1, owed ? ": its Eclipse comes the day after" : "");
    }

    /** Anchors the new world's calendar {@link #FIRST_AFTER_LANDFALL} days on from {@code dayTime}, once. Returns whether it did. */
    static boolean anchorAfterLandfall(EclipseSavedData data, long dayTime) {
        if (data.anchorDay() != EclipseCalendar.UNANCHORED) return false;
        data.anchor(EclipseCalendar.day(dayTime) + FIRST_AFTER_LANDFALL);
        return true;
    }

    /**
     * The intro story is over for {@code player}: they have climbed out of the stasis bunker into the world. The first
     * time anyone does, in a world that has never had an Eclipse, the calendar is anchored on the next day: they spend
     * one night outside, and the first Eclipse (always Space-Time's) comes at the noon after. Later players, and worlds
     * that have already seen an Eclipse, keep their calendar.
     */
    public static void storyEnded(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel level = server.overworld();
        if (anchorAfterStory(EclipseSavedData.get(level), level.getDayTime())) {
            EclipseCalendar.setAnchorDay(EclipseSavedData.get(level).anchorDay());
            EclipseVisualSyncService.syncToAll(server);
            HeroesEvolved.LOGGER.info("The first walk out of the bunker set the first Eclipse for day {}.",
                    EclipseSavedData.get(level).anchorDay() + 1);
        }
    }

    /**
     * Anchors {@code data}'s calendar so a whole night comes between {@code dayTime} and the first Eclipse: the next day,
     * or the day after it when less than a quarter of tonight's starfall is left. Only if no Eclipse has happened and
     * nothing anchored it yet.
     */
    public static boolean anchorAfterStory(EclipseSavedData data, long dayTime) {
        if (!data.neverEclipsed() || data.anchorDay() != EclipseCalendar.UNANCHORED) return false;
        data.anchor(firstEclipseDayAfterStory(dayTime));
        return true;
    }

    /** The day of the first Eclipse for a story that ends at {@code dayTime}: after the next night with most of it left. */
    public static long firstEclipseDayAfterStory(long dayTime) {
        long lateNight = Starfall.DAWN - (Starfall.DAWN - Starfall.DUSK) / 4;
        return EclipseCalendar.day(dayTime) + (EclipseCalendar.timeOfDay(dayTime) >= lateNight ? 2 : 1);
    }

    /** Starts a full Eclipse now, from first contact. */
    public static boolean start(MinecraftServer server) { return start(server, EclipseSky.OLD); }

    public static boolean start(MinecraftServer server, EclipseSky sky) { return start(server, sky, false); }

    /** The same, all the way dark or, {@code ring}, a ring of fire. */
    public static boolean start(MinecraftServer server, EclipseSky sky, boolean ring) {
        if (isActive(server, sky)) {
            return false;
        }

        ServerLevel level = server.overworld();
        begin(server, sky, configuredTimeline(level.getGameTime(), ring), EclipseCalendar.day(level.getDayTime()));
        return true;
    }

    /** Jumps straight to totality, starting an Eclipse if needed. Used by admins and tests. */
    public static boolean beginTotality(MinecraftServer server) { return beginTotality(server, EclipseSky.OLD); }

    public static boolean beginTotality(MinecraftServer server, EclipseSky sky) { return beginMiddle(server, sky, false); }

    /** The same for a ring of fire: straight to the ring, from whatever is over that sun now. */
    public static boolean beginRing(MinecraftServer server, EclipseSky sky) { return beginMiddle(server, sky, true); }

    private static boolean beginMiddle(MinecraftServer server, EclipseSky sky, boolean ring) {
        ServerLevel level = server.overworld();
        EclipseSavedData eclipseData = EclipseSavedData.get(server, sky);
        Phase middle = ring ? Phase.RING : Phase.TOTALITY;

        if (phase(server, sky) == middle) {
            return false;
        }

        EclipseTimeline timeline = configuredTimeline(
                level.getGameTime() - HeroesEvolvedConfig.COMMON.eclipseApproachTicks.get(), ring);

        if (eclipseData.isActive()) {
            eclipseData.retime(timeline);
            enterPhase(server, sky, eclipseData, middle);
        } else {
            // begin(...) already enters the middle: entering it again said it twice and handed out powers twice.
            begin(server, sky, timeline, EclipseCalendar.day(level.getDayTime()));
        }
        return true;
    }

    public static boolean end(MinecraftServer server) { return end(server, EclipseSky.OLD); }

    public static boolean end(MinecraftServer server, EclipseSky sky) {
        EclipseSavedData eclipseData = EclipseSavedData.get(server, sky);

        if (!eclipseData.isActive()) {
            return false;
        }

        eclipseData.end();
        say(server, sky, Component.literal("The eclipse fades from the sky."));
        EclipseVisualSyncService.syncToAll(server);
        return true;
    }

    public static boolean isActive(MinecraftServer server) { return isActive(server, EclipseSky.OLD); }

    public static boolean isActive(MinecraftServer server, EclipseSky sky) {
        return EclipseSavedData.get(server, sky).isActive();
    }

    public static Phase phase(MinecraftServer server) { return phase(server, EclipseSky.OLD); }

    public static Phase phase(MinecraftServer server, EclipseSky sky) {
        return EclipseSavedData.get(server, sky).timeline().phaseAt(server.overworld().getGameTime());
    }

    public static boolean isTotality(MinecraftServer server) { return isTotality(server, EclipseSky.OLD); }

    public static boolean isTotality(MinecraftServer server, EclipseSky sky) {
        return phase(server, sky) == Phase.TOTALITY;
    }

    /** Whether the Eclipse over that sun now is a ring of fire, from its first bite to its last. */
    public static boolean isRing(MinecraftServer server, EclipseSky sky) {
        EclipseSavedData data = EclipseSavedData.get(server, sky);
        return data.isActive() && data.timeline().ring();
    }

    /** Whether the calendar's next Eclipse there is a ring of fire. */
    public static boolean nextIsRing(MinecraftServer server, EclipseSky sky) { return nextIsRing(EclipseSavedData.get(server, sky)); }

    private static boolean nextIsRing(EclipseSavedData data) { return data.nextIsRing(HeroesEvolvedConfig.COMMON.eclipseRingEvery.get()); }

    /** The next of the calendar's Eclipses there is a ring of fire after all, or is not (the console). */
    public static String setNextRing(MinecraftServer server, EclipseSky sky, boolean ring) {
        int every = HeroesEvolvedConfig.COMMON.eclipseRingEvery.get();
        if (ring && every <= 0) return "Rings of fire are switched off (eclipse.ringEvery is 0). Start one now if you want to see it.";
        EclipseSavedData data = EclipseSavedData.get(server, sky);
        if (ring && data.neverEclipsed()) return "A world's first Eclipse is never a ring of fire. Start one now if you want to see it.";
        data.ringNext(ring, every);
        EclipseVisualSyncService.syncToAll(server);
        return describe(server, sky).getString();
    }

    /** Puts the next Eclipse at noon tomorrow, and the cycle on from there (the console). */
    public static String tomorrow(MinecraftServer server, EclipseSky sky) {
        if (isActive(server, sky)) return "An Eclipse is on now.";
        if (sky == EclipseSky.NEW && !NewWorldData.get(server).any())
            return "Nobody has landed there yet: the first comes " + FIRST_AFTER_LANDFALL + " days after someone does. Start one now if you want to see it.";
        EclipseSavedData data = EclipseSavedData.get(server, sky);
        data.anchor(EclipseCalendar.day(server.overworld().getDayTime()) + 1);
        EclipseCalendar.setAnchorDay(sky, data.anchorDay());
        EclipseVisualSyncService.syncToAll(server);
        return describe(server, sky).getString();
    }

    /** The phase of the Eclipse in {@code level}'s own sky: none where there is no sun. */
    public static Phase phaseOver(ServerLevel level) {
        EclipseSky sky = EclipseSky.over(level);
        return sky == null ? Phase.NONE : phase(level.getServer(), sky);
    }

    /**
     * Only the black sun silences powers, and only under it: in the Overworld or the new world (each its own sun), during
     * totality. The partial phases
     * before and after do not, and nor does anywhere the sun isn't (the Nether, the End and its fight, the past, story
     * places), a choice the user made in December 2026; until then totality switched powers off in every dimension.
     */
    public static boolean arePowersSuppressed(ServerPlayer player) {
        return player.level() instanceof ServerLevel level && silencesPowersIn(level);
    }

    /** Whether totality is switching powers off in this world right now: only where its sun is overhead. */
    public static boolean silencesPowersIn(ServerLevel level) {
        return phaseOver(level) == Phase.TOTALITY;
    }

    /** Days until the next Eclipse: 0 on Eclipse day before it begins, -1 while one is on (a wanderer's hint, travel/Wanderer). */
    public static long daysToNext(MinecraftServer server) { return daysToNext(server, EclipseSky.OLD); }

    public static long daysToNext(MinecraftServer server, EclipseSky sky) {
        if (isActive(server, sky)) return -1;
        long today = EclipseCalendar.day(server.overworld().getDayTime());
        return EclipseCalendar.nextEclipseDay(sky, EclipseSavedData.get(server, sky).lastEclipseDay() == today ? today + 1 : today) - today;
    }

    /** A one-line status for admins: the current phase, or when the next Eclipse falls. */
    public static Component describe(MinecraftServer server) { return describe(server, EclipseSky.OLD); }

    public static Component describe(MinecraftServer server, EclipseSky sky) {
        ServerLevel level = server.overworld();
        EclipseSavedData eclipseData = EclipseSavedData.get(server, sky);
        EclipseTimeline timeline = eclipseData.timeline();
        long now = level.getGameTime();

        return switch (timeline.phaseAt(now)) {
            case APPROACH -> Component.literal((timeline.ring() ? "Ring of fire coming: " : "Eclipse approaching totality: ") + seconds(timeline.totalityStart() - now) + " left.");
            case RING -> Component.literal("Ring of fire: powers work, and everyone out under it is stronger, for " + seconds(timeline.totalityEnd() - now) + ".");
            case TOTALITY -> Component.literal("Totality: powers suppressed for " + seconds(timeline.totalityEnd() - now) + ".");
            case DEPARTURE -> Component.literal("Eclipse departing: " + seconds(timeline.endGameTime() - now) + " left.");
            case NONE -> {
                long today = EclipseCalendar.day(level.getDayTime());
                if (sky == EclipseSky.NEW && !comes(server, sky))
                    yield Component.literal(NewWorldData.get(server).any() ? "No Eclipse is active, and none comes by itself (Events: new world)."
                            : "No Eclipse is active. The first comes " + FIRST_AFTER_LANDFALL + " days after someone first lands there.");
                long next = EclipseCalendar.nextEclipseDay(sky, eclipseData.lastEclipseDay() == today ? today + 1 : today);
                String why = eclipseData.neverEclipsed() ? sky == EclipseSky.NEW ? " That world's first." : eclipseData.anchorDay() != EclipseCalendar.UNANCHORED
                        ? " The world's first, set by the first walk out of the bunker."
                        : " The world's first; it moves to the day after the first walk out of the bunker." : "";
                String peak = nextIsRing(eclipseData) ? "a ring of fire at noon" : "totality at noon";
                yield Component.literal("No Eclipse is active. Next Eclipse: day " + (next + 1)
                        + (next == today ? " (today, " + peak + ")." : " (in " + (next - today) + " days, " + peak + ").") + why);
            }
        };
    }

    /**
     * True until the world's first power is handed out. That one is always Space-Time
     * Manipulation, and it skips the usual chance roll.
     */
    public static boolean firstPowerPending(MinecraftServer server) {
        return PowerOwnershipSavedData.get(server).noneClaimed();
    }

    /**
     * Totality's hand-out, or a ring of fire's. While the world has no power yet, one player chosen at random from
     * {@code online} receives Space-Time Manipulation first; then everyone gets their usual roll.
     */
    public static void handOutPowers(MinecraftServer server, List<ServerPlayer> online) {
        if (firstPowerPending(server)) {
            List<ServerPlayer> eligible = online.stream().filter(player -> canRoll(server, player)).toList();

            if (!eligible.isEmpty()) {
                tryAssignDormantAbility(eligible.get(server.overworld().getRandom().nextInt(eligible.size())));
            }
        }

        for (ServerPlayer player : online) {
            tryAssignDormantAbility(player);
        }
    }

    /**
     * Powerless, and has not rolled during this Eclipse yet. Not from the new world: this is the old world's sun, and what
     * it wakes is one of the old world's powers.
     */
    private static boolean canRoll(MinecraftServer server, ServerPlayer player) {
        return under(player) && !PlayerAbilityService.getData(player).hasAssignedPower()
                && player.getData(ModDataAttachments.PLAYER_LAST_ECLIPSE_ROLL.get())
                != EclipseSavedData.get(server.overworld()).eclipseId();
    }

    /** Gives an eligible player one roll for the current totality, or ring. */
    public static boolean tryAssignDormantAbility(ServerPlayer player) {
        MinecraftServer server = player.getServer();

        if (server == null || !phase(server).middle() || !canRoll(server, player)) {
            return false;
        }

        // Record the attempt before rolling so reconnecting cannot reroll.
        player.setData(
                ModDataAttachments.PLAYER_LAST_ECLIPSE_ROLL.get(),
                EclipseSavedData.get(server.overworld()).eclipseId()
        );

        ResourceLocation abilityId;

        if (firstPowerPending(server)) {
            abilityId = ModAbilities.TIME_MANIPULATION_ID;
        } else {
            if (server.overworld().getRandom().nextDouble()
                    >= HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.get()) {
                return false;
            }

            List<ResourceLocation> abilityIds = AbilityRegistry.ABILITIES.keySet()
                    .stream()
                    .filter(power -> PlayerAbilityService.availableTo(player, power))
                    .filter(com.jayptucker.heroesevolved.ability.registry.ModAbilities::rollable)
                    .sorted(Comparator.comparing(ResourceLocation::toString))
                    .toList();

            if (abilityIds.isEmpty()) {
                HeroesEvolved.LOGGER.warn(
                        "Skipped Eclipse ability assignment because no unclaimed abilities remain."
                );
                return false;
            }

            abilityId = abilityIds.get(
                    server.overworld().getRandom().nextInt(abilityIds.size())
            );
        }

        if (!PlayerAbilityService.assignDormantAbility(player, abilityId)) {
            return false;
        }

        chosen(server, player);
        return true;
    }

    /** The new world's hand-out: one of the new powers, asleep, for everyone under its black sun who has none. No roll: they have waited for it. */
    static void handOutNewPowers(MinecraftServer server, List<ServerPlayer> under) {
        for (ServerPlayer player : Sleepers.totality(server, under)) chosen(server, player);
    }

    /** The chosen feel it; nobody is told what it is, or that it waits for a fight. */
    private static void chosen(MinecraftServer server, ServerPlayer player) {
        boolean ring = phaseOver(player.serverLevel()) == Phase.RING;
        player.sendSystemMessage(Component.literal("Something in your blood answers the " + (ring ? "fire." : "dark."))
                .withStyle(ring ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 0.8F);
        awardSomethingFeelsDifferent(server, player);
    }

    private static EclipseTimeline configuredTimeline(long startGameTime, boolean ring) {
        return new EclipseTimeline(
                startGameTime,
                HeroesEvolvedConfig.COMMON.eclipseApproachTicks.get(),
                HeroesEvolvedConfig.COMMON.eclipseTotalityTicks.get(),
                HeroesEvolvedConfig.COMMON.eclipseDepartureTicks.get(),
                ring
        );
    }

    private static void begin(MinecraftServer server, EclipseSky sky, EclipseTimeline timeline, long day) {
        EclipseSavedData eclipseData = EclipseSavedData.get(server, sky);
        eclipseData.begin(timeline, day);
        Phase phase = timeline.phaseAt(server.overworld().getGameTime());

        if (phase != Phase.NONE) {
            enterPhase(server, sky, eclipseData, phase);
        }
    }

    /** Whether {@code player} lives under the old world's sun: anywhere but the new world, which has a sun of its own. */
    static boolean under(ServerPlayer player) { return EclipseSky.of(player.level()) == EclipseSky.OLD; }

    private static List<ServerPlayer> witnesses(MinecraftServer server, EclipseSky sky) {
        return server.getPlayerList().getPlayers().stream().filter(p -> EclipseSky.of(p.level()) == sky).toList();
    }

    private static void say(MinecraftServer server, EclipseSky sky, Component line) {
        HeroesEvolved.LOGGER.info("Eclipse ({}): {}", sky, line.getString());
        for (ServerPlayer player : witnesses(server, sky)) player.sendSystemMessage(line);
    }

    /** What is said as one begins. The new world's sun is a whole one until the day it is struck, and nobody has a word to say about it before. */
    public static String bite(MinecraftServer server, EclipseSky sky, boolean ring) {
        return "The moon takes its first bite out of the " + (sky == EclipseSky.NEW && FlareWatch.struck(server) ? "wounded " : "") + "sun" + (ring ? ". It looks small today, too small to cover it." : "...");
    }

    private static void enterPhase(MinecraftServer server, EclipseSky sky, EclipseSavedData eclipseData, Phase phase) {
        eclipseData.announce(phase);
        boolean fresh = sky == EclipseSky.NEW, ring = eclipseData.timeline().ring();
        // (An Eclipse an admin starts on some other day is not one of the calendar's, and puts off no ring.)
        if (phase.middle() && EclipseCalendar.isEclipseDay(sky, eclipseData.lastEclipseDay()))
            eclipseData.counted(ring, HeroesEvolvedConfig.COMMON.eclipseRingEvery.get());

        switch (phase) {
            case APPROACH -> say(server, sky, Component.literal(bite(server, sky, ring)));
            case RING -> {
                say(server, sky, Component.literal("A ring of fire. The sun burns all the way round the moon, and whoever stands in its light is stronger.").withStyle(ChatFormatting.GOLD));

                for (ServerPlayer player : witnesses(server, sky)) {
                    player.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 1.0F, 0.6F);
                }

                if (fresh) handOutNewPowers(server, witnesses(server, sky));
                else handOutPowers(server, witnesses(server, sky));
            }
            case TOTALITY -> {
                say(server, sky, Component.literal("Totality. The sun is gone, and every power " + (fresh ? "under it" : "on Earth") + " falls silent.").withStyle(ChatFormatting.DARK_AQUA));

                for (ServerPlayer player : witnesses(server, sky)) {
                    player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 1.0F, 0.5F);
                }

                if (fresh) handOutNewPowers(server, witnesses(server, sky));
                else handOutPowers(server, witnesses(server, sky));
            }
            case DEPARTURE -> {
                say(server, sky, Component.literal(ring ? "The ring breaks, and its strength goes with it. The moon slides off the sun."
                        : "A diamond of light breaks the dark. The sun, and your powers, return."));

                for (ServerPlayer player : witnesses(server, sky)) {
                    player.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1.0F, 0.7F);
                }
            }
            case NONE -> {
            }
        }

        EclipseVisualSyncService.syncToAll(server);
    }

    private static String seconds(long ticks) {
        long total = Math.max(0, ticks) / 20;
        return total >= 60 ? total / 60 + "m " + total % 60 + "s" : total + "s";
    }

    private static void awardSomethingFeelsDifferent(
            MinecraftServer server,
            ServerPlayer player
    ) {
        AdvancementHolder advancement = server.getAdvancements().get(
                SOMETHING_FEELS_DIFFERENT_ADVANCEMENT
        );

        if (advancement == null) {
            HeroesEvolved.LOGGER.error(
                    "Could not find Eclipse advancement {}.",
                    SOMETHING_FEELS_DIFFERENT_ADVANCEMENT
            );
            return;
        }

        player.getAdvancements().award(advancement, "granted");
    }
}
