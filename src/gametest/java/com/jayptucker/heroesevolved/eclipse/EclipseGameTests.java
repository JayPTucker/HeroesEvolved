package com.jayptucker.heroesevolved.eclipse;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipsePass;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EclipseGameTests {
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "eclipse-test")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) { absMoveTo(x, y, z, yaw, pitch); }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 6))));
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    private static Zombie attacker(GameTestHelper helper, ServerPlayer player) {
        // A husk: it does not burn in the test structure's daylight.
        Zombie zombie = EntityType.HUSK.create(helper.getLevel());
        zombie.setNoAi(true);
        zombie.moveTo(player.getX() + 2, player.getY(), player.getZ());
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static void remove(ServerPlayer player) {
        PowerOwnershipTestSupport.release(player);
        PowerIntroService.forget(player);
        AwakeningService.forget(player);
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void eclipseFallsEveryTenthDayAtANewMoon(GameTestHelper helper) {
        int previous = EclipseCalendar.intervalDays();
        long previousAnchor = EclipseCalendar.anchorDay();
        EclipseCalendar.setIntervalDays(10);
        EclipseCalendar.setAnchorDay(EclipseCalendar.UNANCHORED);
        try {
            helper.assertTrue(EclipseCalendar.isEclipseDay(9) && EclipseCalendar.isEclipseDay(19)
                    && !EclipseCalendar.isEclipseDay(0) && !EclipseCalendar.isEclipseDay(10), "Eclipses fall on the tenth day of each cycle");
            helper.assertTrue(EclipseCalendar.nextEclipseDay(0) == 9 && EclipseCalendar.nextEclipseDay(9) == 9
                    && EclipseCalendar.nextEclipseDay(10) == 19, "The next Eclipse day is found from any day");
            long eclipseNoon = 9 * EclipseCalendar.TICKS_PER_DAY + EclipseCalendar.PEAK_TIME_OF_DAY;
            helper.assertTrue(EclipseCalendar.moonPhase(eclipseNoon) == EclipseCalendar.NEW_MOON, "Eclipse day is a new moon");
            helper.assertTrue(EclipseCalendar.moonPhase(14 * EclipseCalendar.TICKS_PER_DAY) == 0, "The moon is full halfway between Eclipses");
            helper.assertTrue(EclipseCalendar.moonPhase(10 * EclipseCalendar.TICKS_PER_DAY) == 5, "The moon waxes after an Eclipse");
            helper.assertTrue(helper.getLevel().dimensionType().moonPhase(eclipseNoon) == EclipseCalendar.NEW_MOON,
                    "The Overworld's real moon follows the Eclipse calendar");
            helper.assertTrue(EclipseCalendar.firstContactTimeOfDay(3600, 4200) == 300, "Mid-totality lands at noon");
            helper.succeed();
        } finally { EclipseCalendar.setIntervalDays(previous); EclipseCalendar.setAnchorDay(previousAnchor); }
    }

    /** The user, December 25, 2026: every twenty days. A world already waiting for one still gets it on its day, and counts twenty from there. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void aWorldThatChangesItsCountKeepsTheEclipseItWaitsFor(GameTestHelper helper) {
        helper.assertTrue(HeroesEvolvedConfig.COMMON.eclipseIntervalDays.getDefault() == 20 && EclipseCalendar.DEFAULT_INTERVAL_DAYS == 20, "Every twenty days");
        int previous = EclipseCalendar.intervalDays();
        long previousAnchor = EclipseCalendar.anchorDay();
        try {
            // Anchored on day 4 and counted by ten: 4, 14, 24, 34.
            helper.assertTrue(kept(17, 14, 4) == 24, "Three days after one, the next is still the one due: " + kept(17, 14, 4));
            helper.assertTrue(kept(24, 14, 4) == 24, "On its morning it still comes today: " + kept(24, 14, 4));
            helper.assertTrue(kept(24, 24, 4) == 24, "Once today's has begun, the count runs from today: " + kept(24, 24, 4));
            helper.assertTrue(kept(12, 9, EclipseCalendar.UNANCHORED) == 19, "A world from before the anchor, too: " + kept(12, 9, EclipseCalendar.UNANCHORED));
            EclipseCalendar.setIntervalDays(20);
            EclipseCalendar.setAnchorDay(kept(17, 14, 4));
            helper.assertTrue(EclipseCalendar.nextEclipseDay(17) == 24 && EclipseCalendar.nextEclipseDay(25) == 44 && !EclipseCalendar.isEclipseDay(34), "Then every twentieth");
            helper.assertTrue(EclipseCalendar.moonPhase(24 * EclipseCalendar.TICKS_PER_DAY) == EclipseCalendar.NEW_MOON
                    && EclipseCalendar.moonPhase(34 * EclipseCalendar.TICKS_PER_DAY) == 0, "New on its day and full halfway to the next");
            EclipseSavedData fresh = new EclipseSavedData();
            fresh.anchor(4);
            helper.assertTrue(!EclipseService.keepNext(fresh, 20, 2) && fresh.anchorDay() == 4 && fresh.intervalDays() == 20, "A first Eclipse stays where the story put it");
            helper.assertTrue(!EclipseService.keepNext(fresh, 20, 3) && fresh.anchorDay() == 4, "And nothing moves while nothing changes");
            helper.succeed();
        } finally { EclipseCalendar.setIntervalDays(previous); EclipseCalendar.setAnchorDay(previousAnchor); }
    }

    /** The anchor of a world last counted by ten, first by {@code anchor} and with its last Eclipse on {@code last}, once it counts by twenty on {@code today}. */
    private static long kept(long today, long last, long anchor) {
        EclipseSavedData data = new EclipseSavedData();
        data.countBy(10);
        data.anchor(anchor);
        data.begin(new EclipseTimeline(0, 20, 20, 20), last);
        EclipseService.keepNext(data, 20, today);
        return data.anchorDay();
    }

    /** What the sky draws ({@link EclipsePass}): a bite that only grows, no sun at all through totality, and nothing that jumps. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void theMoonTakesTheSunAsARealOneDoes(GameTestHelper helper) {
        EclipseTimeline timeline = new EclipseTimeline(1000, 3600, 4200, 3600);
        for (boolean round : new boolean[] {false, true}) {
            String sky = round ? "round: " : "square: ";
            helper.assertTrue(EclipsePass.at(timeline, 999, round) == EclipsePass.NONE && EclipsePass.at(EclipseTimeline.NONE, 5, round) == EclipsePass.NONE, sky + "nothing before first contact");
            EclipsePass before = EclipsePass.at(timeline, 1000, round);
            helper.assertTrue(before.shows() > .999F && before.z() > 1.8F, sky + "it starts at the sun's western edge with all of the sun left: " + before);
            for (int t = 1005; t < timeline.endGameTime(); t += 5) {
                EclipsePass now = EclipsePass.at(timeline, t, round);
                boolean total = timeline.phaseAt(t) == Phase.TOTALITY;
                helper.assertTrue(now.z() <= before.z() + 1e-4F, sky + "it never turns back, at " + t);
                helper.assertTrue(total == (now.shows() == 0) || !total && now.shows() < .002F, sky + "the sun is gone for totality and only then, at " + t + ": " + now);
                helper.assertTrue(t < timeline.totalityStart() ? now.shows() <= before.shows() : t <= timeline.totalityEnd() || now.shows() >= before.shows(), sky + "the bite only grows, then only shrinks, at " + t);
                helper.assertTrue(Math.abs(now.corona() - before.corona()) < .12F && Math.abs(now.blaze() - before.blaze()) < .3F && Math.abs(now.dark() - before.dark()) < .1F,
                        sky + "nothing jumps, at " + t + ": " + before + " then " + now);
                // The moon hides every part of the sun in totality, or a sliver of it would shine on.
                if (total && round) helper.assertTrue(Math.hypot(now.x(), now.z()) + 1 <= EclipsePass.MOON + 1e-3, sky + "covered to the edge, at " + t + ": " + now);
                if (total && !round) helper.assertTrue(Math.max(Math.abs(now.x()), Math.abs(now.z())) + 1 <= EclipsePass.MOON + 1e-3, sky + "covered to the edge, at " + t + ": " + now);
                before = now;
            }
            helper.assertTrue(before.z() < -1.8F, sky + "it leaves by the eastern edge");
            helper.assertTrue(EclipsePass.at(timeline, timeline.totalityStart() + 1, round).blaze() > .9F
                    && EclipsePass.at(timeline, timeline.totalityStart() + 2100, round).blaze() == 0, sky + "the last bead blazes only at the ends of totality");
        }
        helper.succeed();
    }

    /** Trello #294: the Eclipse Calendar goes only on the side of a wall, and falls with it. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void theCalendarHangsOnlyOnAWall(GameTestHelper helper) {
        var block = com.jayptucker.heroesevolved.registry.ModBlocks.ECLIPSE_CALENDAR.get();
        BlockPos wall = new BlockPos(3, 2, 3), page = wall.north();
        helper.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        var level = helper.getLevel();
        var stack = new net.minecraft.world.item.ItemStack(block);
        java.util.function.BiFunction<BlockPos, net.minecraft.core.Direction, net.minecraft.world.level.block.state.BlockState> place = (at, face) ->
                block.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(level, null,
                        net.minecraft.world.InteractionHand.MAIN_HAND, stack,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(at)), face, helper.absolutePos(at), false)));
        helper.assertTrue(place.apply(page, net.minecraft.core.Direction.NORTH) != null, "It hangs on the side of a wall");
        helper.assertTrue(place.apply(new BlockPos(3, 3, 3), net.minecraft.core.Direction.UP) == null, "Not on a floor");
        helper.assertTrue(place.apply(new BlockPos(6, 2, 6), net.minecraft.core.Direction.NORTH) == null, "Not in the open air");
        helper.setBlock(page, place.apply(page, net.minecraft.core.Direction.NORTH));
        helper.assertBlockPresent(block, page);
        helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "eclipse_calendar")).isPresent(),
                "It is crafted from paper, a clock and an ink sac");
        helper.setBlock(wall, net.minecraft.world.level.block.Blocks.AIR);
        helper.succeedWhen(() -> helper.assertBlockNotPresent(block, page));
    }

    /**
     * Trello #294: the calendar keeps the server's own answer (whether today's Eclipse has run, a moved anchor) and a
     * comparator reads it: 15 while one is under way, 14 on its day, one less for each day before.
     */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void theCalendarCountsDownWithTheServer(GameTestHelper helper) {
        var block = com.jayptucker.heroesevolved.registry.ModBlocks.ECLIPSE_CALENDAR.get();
        BlockPos wall = new BlockPos(3, 2, 3), page = wall.north();
        helper.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(page, block.defaultBlockState().setValue(com.jayptucker.heroesevolved.events.EclipseCalendarBlock.FACING,
                net.minecraft.core.Direction.NORTH));
        var level = helper.getLevel();
        if (!(level.getBlockEntity(helper.absolutePos(page)) instanceof com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity calendar)) {
            helper.fail("The calendar has its block entity");
            return;
        }
        calendar.refresh(level);
        long today = EclipseCalendar.day(level.getServer().overworld().getDayTime());
        long days = EclipseService.daysToNext(level.getServer());
        helper.assertTrue(calendar.active() == days < 0, "It knows whether an Eclipse is under way");
        if (days >= 0) helper.assertTrue(calendar.nextDay() == today + days,
                "Its next Eclipse is the server's: day " + calendar.nextDay() + " against " + (today + days));
        int expected = days < 0 ? 15 : (int) Math.clamp(14 - days, 0, 14);
        helper.assertTrue(calendar.signal() == expected, "A comparator reads " + expected + " with " + days + " days to go, not " + calendar.signal());
        helper.assertTrue(block.defaultBlockState().hasAnalogOutputSignal()
                        && level.getBlockState(helper.absolutePos(page)).getAnalogOutputSignal(level, helper.absolutePos(page)) == expected,
                "The block gives that signal");
        helper.assertTrue(calendar.interval() == EclipseCalendar.intervalDays(), "It knows the cycle's length");
        helper.succeed();
    }

    /** Trello #288: skipping days forward ({@code /time add 2d}) past an Eclipse never loses it, or its powers. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void skippingTimePastAnEclipseBringsItAtTheNextNoon(GameTestHelper helper) {
        int previous = EclipseCalendar.intervalDays();
        long previousAnchor = EclipseCalendar.anchorDay();
        EclipseCalendar.setIntervalDays(10);
        long tpd = EclipseCalendar.TICKS_PER_DAY;
        try {
            EclipseSavedData data = new EclipseSavedData();
            data.anchor(4);
            EclipseCalendar.setAnchorDay(4);
            // Day 13 at dawn, two days on: day 15 at dawn. The Eclipse of day 14 was skipped, so it comes on day 15.
            helper.assertTrue(EclipseService.catchUp(data, 13 * tpd, 15 * tpd) && data.anchorDay() == 15,
                    "Skipped past day 14's Eclipse, it comes on day 15's noon: anchor " + data.anchorDay());
            EclipseCalendar.setAnchorDay(data.anchorDay());
            helper.assertTrue(EclipseCalendar.isEclipseDay(15) && EclipseCalendar.isEclipseDay(25) && !EclipseCalendar.isEclipseDay(24),
                    "and the cycle runs on from there");
            // Skipped from the morning to the afternoon of the day: tomorrow.
            data.anchor(4);
            EclipseCalendar.setAnchorDay(4);
            helper.assertTrue(EclipseService.catchUp(data, 14 * tpd + 500, 14 * tpd + 12_000) && data.anchorDay() == 15,
                    "Skipped past today's noon, it comes tomorrow: " + data.anchorDay());
            // Landing before first contact on the Eclipse day itself loses nothing: no change.
            data.anchor(4);
            EclipseCalendar.setAnchorDay(4);
            helper.assertTrue(!EclipseService.catchUp(data, 12 * tpd, 14 * tpd + 100) && data.anchorDay() == 4,
                    "Landing on the Eclipse morning changes nothing");
            // An Eclipse that already ran is not replayed; ordinary ticking and sleeping through the night are not jumps.
            data.begin(EclipseTimeline.NONE, 14);
            helper.assertTrue(!EclipseService.catchUp(data, 14 * tpd + 500, 16 * tpd) && data.anchorDay() == 4, "One that ran is not replayed");
            helper.assertTrue(!EclipseService.catchUp(data, 23 * tpd + 5_000, 23 * tpd + 5_001), "A tick is not a jump");
            // Before the story has set the calendar, it waits for the story.
            EclipseSavedData untold = new EclipseSavedData();
            helper.assertTrue(!EclipseService.catchUp(untold, 0, 12 * tpd), "Before the story, the story sets the first Eclipse");
            helper.succeed();
        } finally {
            EclipseCalendar.setIntervalDays(previous);
            EclipseCalendar.setAnchorDay(previousAnchor);
        }
    }

    /**
     * The first walk out of the bunker anchors the calendar: the night outside is the starfall, the first Eclipse comes
     * at the noon after it, and every Nth day from there. Only once, and never in a world that has seen an Eclipse.
     */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void theFirstEclipseFollowsTheFirstNightAfterTheStory(GameTestHelper helper) {
        int previous = EclipseCalendar.intervalDays();
        long previousAnchor = EclipseCalendar.anchorDay();
        EclipseCalendar.setIntervalDays(10);
        long tpd = EclipseCalendar.TICKS_PER_DAY;
        try {
            // Out of the bunker on the morning of day 3 (the fourth day): day 4 is the Eclipse.
            EclipseSavedData fresh = new EclipseSavedData();
            helper.assertTrue(EclipseService.anchorAfterStory(fresh, 3 * tpd + 1_000) && fresh.anchorDay() == 4,
                    "The story ending on day 3 sets the first Eclipse for day 4, not " + fresh.anchorDay());
            helper.assertTrue(!EclipseService.anchorAfterStory(fresh, 3 * tpd + 2_000) && fresh.anchorDay() == 4,
                    "A second player out of the bunker does not move it");
            EclipseCalendar.setAnchorDay(fresh.anchorDay());
            helper.assertTrue(EclipseCalendar.isEclipseDay(4) && EclipseCalendar.isEclipseDay(14) && !EclipseCalendar.isEclipseDay(9)
                    && !EclipseCalendar.isEclipseDay(3), "From the anchor on, every tenth day");
            helper.assertTrue(EclipseCalendar.nextEclipseDay(0) == 4 && EclipseCalendar.nextEclipseDay(5) == 14,
                    "The next Eclipse is counted from the anchor");
            helper.assertTrue(EclipseCalendar.moonPhase(4 * tpd + EclipseCalendar.PEAK_TIME_OF_DAY) == EclipseCalendar.NEW_MOON,
                    "The moon is new on the first Eclipse");
            // Out late in the night, or after dawn: a whole night still comes first.
            helper.assertTrue(EclipseService.firstEclipseDayAfterStory(3 * tpd + 15_000) == 4
                    && EclipseService.firstEclipseDayAfterStory(3 * tpd + 21_000) == 5
                    && EclipseService.firstEclipseDayAfterStory(3 * tpd + 23_500) == 5, "Most of a night comes before it");
            // A world that has already had an Eclipse keeps its calendar.
            EclipseSavedData seen = new EclipseSavedData();
            seen.begin(EclipseTimeline.NONE, 9);
            helper.assertTrue(!EclipseService.anchorAfterStory(seen, 3 * tpd) && seen.anchorDay() == EclipseCalendar.UNANCHORED,
                    "An Eclipse already seen keeps the calendar");
            // The dormant power's advancement tells nobody else and names no power.
            var advancement = helper.getLevel().getServer().getAdvancements().get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "something_feels_different"));
            var display = advancement == null ? null : advancement.value().display().orElse(null);
            helper.assertTrue(display != null && !display.shouldAnnounceChat() && display.isHidden()
                    && display.getType() == net.minecraft.advancements.AdvancementType.TASK
                    && !display.getIcon().is(net.minecraft.world.item.Items.CLOCK),
                    "Feels different… is private, plain and hints at no power");
            helper.succeed();
        } finally {
            EclipseCalendar.setIntervalDays(previous);
            EclipseCalendar.setAnchorDay(previousAnchor);
        }
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void moonApproachesCoversTheSunThenLeaves(GameTestHelper helper) {
        int approach = HeroesEvolvedConfig.COMMON.eclipseApproachTicks.get();
        int totality = HeroesEvolvedConfig.COMMON.eclipseTotalityTicks.get();
        helper.assertTrue(totality >= 20 * 60 * 3 && totality <= 20 * 60 * 4, "Totality lasts three to four minutes");
        EclipseTimeline timeline = new EclipseTimeline(1000, approach, totality, 3600);
        helper.assertTrue(timeline.phaseAt(999) == Phase.NONE && timeline.phaseAt(1000) == Phase.APPROACH, "First contact starts the Eclipse");
        helper.assertTrue(timeline.coverage(1000) < 0.01F && timeline.coverage(1000 + approach / 2.0) > 0.4F
                && timeline.coverage(1000 + approach / 2.0) < 0.6F, "The moon slides steadily onto the sun");
        helper.assertTrue(timeline.darkness(1000 + approach / 2.0) < 0.1F, "Half-covered, daylight barely changes");
        helper.assertTrue(timeline.phaseAt(timeline.totalityStart()) == Phase.TOTALITY
                && timeline.coverage(timeline.totalityStart()) == 1, "Totality covers the sun completely");
        helper.assertTrue(timeline.darkness(timeline.totalityStart() + totality / 2.0) == 1, "The shadow is deepest at the peak");
        helper.assertTrue(timeline.phaseAt(timeline.totalityEnd()) == Phase.DEPARTURE
                && timeline.phaseAt(timeline.endGameTime()) == Phase.NONE, "The moon slides off and the Eclipse ends");
        helper.assertTrue(timeline.moonTravel(1000) < -0.99F && timeline.moonTravel(timeline.endGameTime() - 1) > 0.99F,
                "The moon crosses from one side of the sun to the other");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.totality")
    public static void onlyTotalitySuppressesAndHandsOutPowers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        double chance = HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.get();
        HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(1.0D);
        try {
            helper.assertTrue(EclipseService.start(player.getServer()), "An Eclipse can be started");
            helper.assertTrue(EclipseService.phase(player.getServer()) == Phase.APPROACH, "A started Eclipse begins at first contact");
            helper.assertTrue(!EclipseService.arePowersSuppressed(player), "The partial phase leaves powers alone");
            helper.assertTrue(!EclipseService.tryAssignDormantAbility(player), "Nobody is chosen before totality");
            helper.assertTrue(EclipseService.beginTotality(player.getServer()), "Totality can be reached");
            helper.assertTrue(EclipseService.arePowersSuppressed(player), "Totality suppresses powers");
            // A game-test player can't change dimension, so the rule is asked of the other worlds directly.
            helper.assertTrue(EclipseService.silencesPowersIn(player.getServer().overworld()), "Totality silences the Overworld");
            for (var key : java.util.List.of(net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END)) {
                var away = player.getServer().getLevel(key);
                helper.assertTrue(away == null || !EclipseService.silencesPowersIn(away), "Away from the sun, totality leaves powers alone: " + key.location());
            }
            helper.assertTrue(EclipseService.tryAssignDormantAbility(player), "Totality chooses a powerless player");
            var assignment = PlayerAbilityService.getData(player).assignedPower();
            helper.assertTrue(assignment.isPresent() && !assignment.get().getValue().isUnlocked(), "The chosen power waits, dormant");
            helper.assertTrue(player.getData(ModDataAttachments.PLAYER_LAST_ECLIPSE_ROLL.get())
                    == com.jayptucker.heroesevolved.data.EclipseSavedData.get(player.getServer().overworld()).eclipseId(),
                    "The roll is recorded against this Eclipse");
            helper.assertTrue(!EclipseService.beginTotality(player.getServer()), "Totality is not restarted while it runs");
            helper.succeed();
        } finally {
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(chance);
            EclipseService.end(player.getServer());
            remove(player);
        }
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.first_power")
    public static void firstEclipsePicksSomeoneOnlineAndGivesThemSpaceTime(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CompoundTag owners = PowerOwnershipSavedData.get(server).save(new CompoundTag(), server.registryAccess());
        List<ServerPlayer> online = List.of(player(helper), player(helper), player(helper));
        ServerPlayer offline = player(helper);
        double chance = HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.get();
        Set<ServerPlayer> chosen = new HashSet<>();
        try {
            // With the usual roll switched off, only the guaranteed first power can appear.
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(0.0D);
            helper.assertTrue(EclipseService.beginTotality(server), "The first Eclipse reaches totality");

            for (int world = 0; world < 12; world++) {
                // A fresh world: nobody has ever had a power.
                PowerOwnershipTestSupport.replace(server, new PowerOwnershipSavedData());
                for (ServerPlayer player : online) forgetPowers(player);
                forgetPowers(offline);
                helper.assertTrue(EclipseService.firstPowerPending(server), "A world without powers is waiting for its first");

                EclipseService.handOutPowers(server, online);

                List<ServerPlayer> spaceTime = online.stream().filter(player -> PlayerAbilityService.getData(player)
                        .assignedPower().filter(power -> power.getKey().equals(ModAbilities.TIME_MANIPULATION_ID)).isPresent()).toList();
                helper.assertTrue(spaceTime.size() == 1, "Exactly one player online receives Space-Time Manipulation");
                helper.assertTrue(!PlayerAbilityService.getData(spaceTime.getFirst()).assignedPower().orElseThrow().getValue().isUnlocked(),
                        "Space-Time waits dormant, like every Eclipse power");
                helper.assertTrue(online.stream().filter(player -> player != spaceTime.getFirst())
                        .noneMatch(player -> PlayerAbilityService.getData(player).hasAssignedPower()), "Everyone else rolls as usual");
                helper.assertTrue(!PlayerAbilityService.getData(offline).hasAssignedPower(), "Nobody offline is chosen");
                helper.assertTrue(!EclipseService.firstPowerPending(server), "Only the first power is guaranteed");
                chosen.add(spaceTime.getFirst());
            }
            helper.assertTrue(chosen.size() > 1, "The first power goes to a random player, not the first in line");

            // A later Eclipse hands out powers at random, and Space-Time keeps its one owner.
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(1.0D);
            EclipseService.end(server);
            helper.assertTrue(EclipseService.beginTotality(server), "A second Eclipse reaches totality");
            EclipseService.handOutPowers(server, online);
            Set<ResourceLocation> powers = new HashSet<>();
            for (ServerPlayer player : online) {
                var power = PlayerAbilityService.getData(player).assignedPower();
                helper.assertTrue(power.isPresent(), "A later Eclipse still hands out powers");
                helper.assertTrue(powers.add(power.get().getKey()), "Every power still has one owner");
            }
            helper.assertTrue(powers.contains(ModAbilities.TIME_MANIPULATION_ID), "Space-Time stays with its first owner");
            helper.succeed();
        } finally {
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(chance);
            EclipseService.end(server);
            for (ServerPlayer player : online) remove(player);
            remove(offline);
            PowerOwnershipTestSupport.replace(server, PowerOwnershipSavedData.load(owners, server.registryAccess()));
        }
    }

    private static void forgetPowers(ServerPlayer player) {
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        player.setData(ModDataAttachments.PLAYER_LAST_ECLIPSE_ROLL.get(), -1L);
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.adrenaline_calm", timeoutTicks = 60)
    public static void lowHealthAloneDoesNotAwakenAPower(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(player, ModAbilities.REGENERATION_ID), "Dormant power assigned");
            player.setHealth(2);
            AwakeningService.tick(player);
            helper.assertTrue(AwakeningService.hasDormantPower(player), "Low health outside a fight leaves the power asleep");
            helper.assertTrue(AwakeningService.adrenaline(player) == 0, "No fight, no adrenaline");
            helper.succeed();
        } finally { remove(player); }
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.adrenaline_fight", timeoutTicks = 160)
    public static void aFightAtLowHealthAwakensThePowerThatSavesYou(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Zombie zombie = attacker(helper, player);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(player, ModAbilities.REGENERATION_ID), "Dormant power assigned");
            AwakeningService.recordCombat(player, player.damageSources().mobAttack(zombie));
            helper.assertTrue(AwakeningService.inCombat(player), "Being hit by a monster is a fight");
            player.setHealth(10);
            AwakeningService.tick(player);
            helper.assertTrue(AwakeningService.hasDormantPower(player), "A fight above the threshold is not enough");
            player.setHealth(3);
            helper.assertTrue(AwakeningService.adrenaline(player) == 1, "Adrenaline peaks below the threshold");
            AwakeningService.tick(player);
            helper.assertTrue(!AwakeningService.hasDormantPower(player), "Low health in a fight awakens the power");
            helper.assertTrue(PowerIntroService.isActive(player), "The awakening plays its intro");
        } catch (RuntimeException failure) { zombie.discard(); remove(player); throw failure; }
        helper.runAfterDelay(110, () -> {
            try {
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "Regeneration's release saves its owner");
                helper.assertTrue(player.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Every release grants a second wind");
                helper.succeed();
            } finally { zombie.discard(); remove(player); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.adrenaline_lethal", timeoutTicks = 60, skyAccess = true)
    public static void aKillingBlowInAFightWakesThePowerInstead(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Zombie zombie = attacker(helper, player);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(player, ModAbilities.FLIGHT_ID), "Dormant power assigned");
            player.setHealth(6);
            DamageSource blow = player.damageSources().mobAttack(zombie);
            float landed = AwakeningService.interceptDamage(player, blow, 20);
            helper.assertTrue(landed < 6 && player.getHealth() - landed >= 1, "The blow can hurt but cannot kill");
            helper.assertTrue(!AwakeningService.hasDormantPower(player), "The blow wakes the power first");
            helper.assertTrue(AwakeningService.inGrace(player) && PowerIntroService.isActive(player), "The awakened owner is shielded");
            helper.assertTrue(AwakeningService.interceptDamage(player, blow, 2) == 2, "Only a dormant power intercepts");
            helper.succeed();
        } finally { zombie.discard(); remove(player); }
    }

    @GameTest(template = "rewind_empty", batch = "eclipse.adrenaline_totality", timeoutTicks = 60)
    public static void nothingAwakensUnderTheBlackSun(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Zombie zombie = attacker(helper, player);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(player, ModAbilities.REGENERATION_ID), "Dormant power assigned");
            EclipseService.beginTotality(player.getServer());
            AwakeningService.recordCombat(player, player.damageSources().mobAttack(zombie));
            player.setHealth(2);
            helper.assertTrue(!AwakeningService.tryAwakenFromAdrenaline(player), "Totality silences awakenings too");
            helper.assertTrue(AwakeningService.interceptDamage(player, player.damageSources().mobAttack(zombie), 5) == 5,
                    "Totality offers no rescue");
            helper.assertTrue(AwakeningService.hasDormantPower(player), "The power still waits");
            helper.succeed();
        } finally { EclipseService.end(player.getServer()); zombie.discard(); remove(player); }
    }
}
