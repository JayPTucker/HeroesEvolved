package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.jayptucker.heroesevolved.network.EclipseVisualSyncService;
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
 * noon. The moon slides onto the sun (approach), covers it completely (totality), then slides
 * off (departure). Dormant powers are handed out at totality, and only totality suppresses
 * powers. The first power a world ever sees is always Space-Time Manipulation, given to one
 * player chosen at random from everyone online at that totality; every later power is random.
 */
public final class EclipseService {
    private static final ResourceLocation SOMETHING_FEELS_DIFFERENT_ADVANCEMENT =
            ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "something_feels_different"
            );

    private EclipseService() {
    }

    /** The day time seen last tick, to notice a jump ({@code /time add}); {@link #seenFor} is the server it was seen on. */
    private static long seenDayTime;
    private static MinecraftServer seenFor;
    /** A day time that moves further than this in one tick was set, not lived through. */
    static final long JUMP = 1_200;

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        EclipseSavedData eclipseData = EclipseSavedData.get(level);
        EclipseCalendar.setIntervalDays(HeroesEvolvedConfig.COMMON.eclipseIntervalDays.get());
        EclipseCalendar.setAnchorDay(eclipseData.anchorDay());
        long gameTime = level.getGameTime();
        if (seenFor == server && WorldEvent.ECLIPSE.on(level) && catchUp(eclipseData, seenDayTime, level.getDayTime())) {
            EclipseCalendar.setAnchorDay(eclipseData.anchorDay());
            EclipseVisualSyncService.syncToAll(server);
        }
        seenFor = server;
        seenDayTime = level.getDayTime();

        if (eclipseData.isActive()) {
            Phase phase = eclipseData.timeline().phaseAt(gameTime);

            if (phase == Phase.NONE) {
                end(server);
            } else if (phase != eclipseData.announced()) {
                enterPhase(server, eclipseData, phase);
            }
            return;
        }

        long dayTime = level.getDayTime();
        long day = EclipseCalendar.day(dayTime);
        eclipseData.rewindCalendar(day);

        if (!WorldEvent.ECLIPSE.on(level) || !EclipseCalendar.isEclipseDay(day) || eclipseData.lastEclipseDay() == day) {
            return;
        }

        EclipseTimeline planned = configuredTimeline(0);
        long sinceFirstContact = EclipseCalendar.timeOfDay(dayTime)
                - EclipseCalendar.firstContactTimeOfDay(planned.approachTicks(), planned.totalityTicks());

        // A server that comes up mid-Eclipse joins it in progress, so the peak still lands at noon.
        if (sinceFirstContact >= 0 && sinceFirstContact < planned.endGameTime()) {
            begin(server, configuredTimeline(gameTime - sinceFirstContact), day);
        }
    }

    /**
     * Time was skipped forward from {@code from} to {@code to} ({@code /time add 2d}, Trello #288) past an Eclipse's
     * totality that never ran: the Eclipse, and the powers it hands out, are not lost. The calendar is anchored again so
     * the missed Eclipse comes at the next noon (today's, if first contact is still ahead), and the cycle runs on from
     * there. Before the story has set the calendar it waits for the story instead. Returns whether it moved the calendar.
     */
    public static boolean catchUp(EclipseSavedData data, long from, long to) {
        if (to - from <= JUMP || data.neverEclipsed() && data.anchorDay() == EclipseCalendar.UNANCHORED) return false;
        EclipseTimeline planned = configuredTimeline(0);
        long over = EclipseCalendar.PEAK_TIME_OF_DAY + planned.totalityTicks() / 2;
        long missed = -1;
        for (long e = EclipseCalendar.nextEclipseDay(EclipseCalendar.day(from)); e * EclipseCalendar.TICKS_PER_DAY + over <= to;
             e = EclipseCalendar.nextEclipseDay(e + 1)) {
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
        ServerLevel level = server.overworld();
        EclipseSavedData data = EclipseSavedData.get(level);
        EclipseCalendar.setIntervalDays(HeroesEvolvedConfig.COMMON.eclipseIntervalDays.get());
        EclipseCalendar.setAnchorDay(data.anchorDay());
        long now = level.getDayTime(), day = EclipseCalendar.day(now);
        // The day skipped over just now, before the next tick finds it and puts its Eclipse at today's noon.
        if (catchUp(data, from, now)) EclipseCalendar.setAnchorDay(data.anchorDay());
        seenFor = server;
        seenDayTime = now;
        boolean on = data.isActive();
        boolean owed = on ? phase(server) == Phase.APPROACH && EclipseCalendar.isEclipseDay(data.lastEclipseDay())
                : EclipseCalendar.isEclipseDay(day) && data.lastEclipseDay() != day;
        if (!on && !owed) return;
        data.end();
        if (owed) {
            data.anchor(day + 1);
            EclipseCalendar.setAnchorDay(day + 1);
        }
        EclipseVisualSyncService.syncToAll(server);
        HeroesEvolved.LOGGER.info("The sky is kept clear on day {}{}", day + 1, owed ? ": its Eclipse comes the day after" : "");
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
    public static boolean start(MinecraftServer server) {
        if (isActive(server)) {
            return false;
        }

        ServerLevel level = server.overworld();
        begin(server, configuredTimeline(level.getGameTime()), EclipseCalendar.day(level.getDayTime()));
        return true;
    }

    /** Jumps straight to totality, starting an Eclipse if needed. Used by admins and tests. */
    public static boolean beginTotality(MinecraftServer server) {
        ServerLevel level = server.overworld();
        EclipseSavedData eclipseData = EclipseSavedData.get(level);

        if (phase(server) == Phase.TOTALITY) {
            return false;
        }

        EclipseTimeline timeline = configuredTimeline(
                level.getGameTime() - HeroesEvolvedConfig.COMMON.eclipseApproachTicks.get());

        if (eclipseData.isActive()) {
            eclipseData.retime(timeline);
            enterPhase(server, eclipseData, Phase.TOTALITY);
        } else {
            // begin(...) already enters totality: entering it again said it twice and handed out powers twice.
            begin(server, timeline, EclipseCalendar.day(level.getDayTime()));
        }
        return true;
    }

    public static boolean end(MinecraftServer server) {
        EclipseSavedData eclipseData = EclipseSavedData.get(server.overworld());

        if (!eclipseData.isActive()) {
            return false;
        }

        eclipseData.end();
        say(server, Component.literal("The eclipse fades from the sky."));
        EclipseVisualSyncService.syncToAll(server);
        return true;
    }

    public static boolean isActive(MinecraftServer server) {
        return EclipseSavedData.get(server.overworld()).isActive();
    }

    public static EclipseTimeline timeline(MinecraftServer server) {
        return EclipseSavedData.get(server.overworld()).timeline();
    }

    public static Phase phase(MinecraftServer server) {
        return timeline(server).phaseAt(server.overworld().getGameTime());
    }

    public static boolean isTotality(MinecraftServer server) {
        return phase(server) == Phase.TOTALITY;
    }

    /**
     * Only the black sun silences powers, and only under it: in the Overworld, during totality. The partial phases
     * before and after do not, and nor does anywhere the sun isn't (the Nether, the End and its fight, the past, story
     * places), a choice the user made in December 2026; until then totality switched powers off in every dimension.
     */
    public static boolean arePowersSuppressed(ServerPlayer player) {
        return player.level() instanceof ServerLevel level && silencesPowersIn(level);
    }

    /** Whether totality is switching powers off in this world right now: the Overworld only. */
    public static boolean silencesPowersIn(ServerLevel level) {
        return level.dimension() == net.minecraft.world.level.Level.OVERWORLD && isTotality(level.getServer());
    }

    /** Days until the next Eclipse: 0 on Eclipse day before it begins, -1 while one is on (a wanderer's hint, travel/Wanderer). */
    public static long daysToNext(MinecraftServer server) {
        if (isActive(server)) return -1;
        ServerLevel level = server.overworld();
        long today = EclipseCalendar.day(level.getDayTime());
        EclipseSavedData eclipseData = EclipseSavedData.get(level);
        return EclipseCalendar.nextEclipseDay(eclipseData.lastEclipseDay() == today ? today + 1 : today) - today;
    }

    /** A one-line status for admins: the current phase, or when the next Eclipse falls. */
    public static Component describe(MinecraftServer server) {
        ServerLevel level = server.overworld();
        EclipseTimeline timeline = timeline(server);
        long now = level.getGameTime();

        return switch (timeline.phaseAt(now)) {
            case APPROACH -> Component.literal("Eclipse approaching totality: " + seconds(timeline.totalityStart() - now) + " left.");
            case TOTALITY -> Component.literal("Totality: powers suppressed for " + seconds(timeline.totalityEnd() - now) + ".");
            case DEPARTURE -> Component.literal("Eclipse departing: " + seconds(timeline.endGameTime() - now) + " left.");
            case NONE -> {
                long today = EclipseCalendar.day(level.getDayTime());
                EclipseSavedData eclipseData = EclipseSavedData.get(level);
                long next = EclipseCalendar.nextEclipseDay(eclipseData.lastEclipseDay() == today ? today + 1 : today);
                String why = eclipseData.neverEclipsed() ? eclipseData.anchorDay() != EclipseCalendar.UNANCHORED
                        ? " The world's first, set by the first walk out of the bunker."
                        : " The world's first; it moves to the day after the first walk out of the bunker." : "";
                yield Component.literal("No Eclipse is active. Next Eclipse: day " + (next + 1)
                        + (next == today ? " (today, totality at noon)." : " (in " + (next - today) + " days, totality at noon).") + why);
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
     * Totality's hand-out. While the world has no power yet, one player chosen at random from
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

    /** Gives an eligible player one roll for the current totality. */
    public static boolean tryAssignDormantAbility(ServerPlayer player) {
        MinecraftServer server = player.getServer();

        if (server == null || !isTotality(server) || !canRoll(server, player)) {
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

        // The chosen feel it; nobody is told what it is, or that it waits for a fight.
        player.sendSystemMessage(Component.literal("Something in your blood answers the dark.")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 0.8F);
        awardSomethingFeelsDifferent(server, player);
        return true;
    }

    private static EclipseTimeline configuredTimeline(long startGameTime) {
        return new EclipseTimeline(
                startGameTime,
                HeroesEvolvedConfig.COMMON.eclipseApproachTicks.get(),
                HeroesEvolvedConfig.COMMON.eclipseTotalityTicks.get(),
                HeroesEvolvedConfig.COMMON.eclipseDepartureTicks.get()
        );
    }

    private static void begin(MinecraftServer server, EclipseTimeline timeline, long day) {
        EclipseSavedData eclipseData = EclipseSavedData.get(server.overworld());
        eclipseData.begin(timeline, day);
        Phase phase = timeline.phaseAt(server.overworld().getGameTime());

        if (phase != Phase.NONE) {
            enterPhase(server, eclipseData, phase);
        }
    }

    /** Whether {@code player} lives under this sun: anywhere but the new world, which has a sun of its own. */
    static boolean under(ServerPlayer player) { return !com.jayptucker.heroesevolved.newworld.NewWorld.is(player.level()); }

    private static List<ServerPlayer> witnesses(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(EclipseService::under).toList();
    }

    private static void say(MinecraftServer server, Component line) {
        HeroesEvolved.LOGGER.info("Eclipse: {}", line.getString());
        for (ServerPlayer player : witnesses(server)) player.sendSystemMessage(line);
    }

    private static void enterPhase(MinecraftServer server, EclipseSavedData eclipseData, Phase phase) {
        eclipseData.announce(phase);

        switch (phase) {
            case APPROACH -> say(server, Component.literal("The moon begins to slide across the sun..."));
            case TOTALITY -> {
                say(server, Component.literal("Totality. The sun is gone, and every power on Earth falls silent.").withStyle(ChatFormatting.DARK_AQUA));

                for (ServerPlayer player : witnesses(server)) {
                    player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 1.0F, 0.5F);
                }

                handOutPowers(server, witnesses(server));
            }
            case DEPARTURE -> {
                say(server, Component.literal("A diamond of light breaks the dark. The sun, and your powers, return."));

                for (ServerPlayer player : witnesses(server)) {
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
