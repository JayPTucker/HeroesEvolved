package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Two worlds, two suns: the new world's Eclipse has a calendar, a totality and a switch of its own, and leaves the old one's alone. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewWorldEclipseGameTests {
    /** Two days after the first landing at noon, then as often as the old one's; kept with the world; the old calendar doesn't move. */
    @GameTest(template = "rewind_empty", batch = "eclipse.new_calendar")
    public static void itsFirstComesTwoDaysAfterSomeoneLands(GameTestHelper h) {
        long wasOld = EclipseCalendar.anchorDay(), wasNew = EclipseCalendar.firstEclipseDay(EclipseSky.NEW);
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        try {
            EclipseSavedData data = new EclipseSavedData();
            h.assertTrue(EclipseService.anchorAfterLandfall(data, 24000L * 14 + 9000), "Somebody has landed, on day 14");
            h.assertTrue(data.anchorDay() == 16, "Its first is on day 16: " + data.anchorDay());
            h.assertTrue(!EclipseService.anchorAfterLandfall(data, 24000L * 30) && data.anchorDay() == 16, "The next to land doesn't move it");
            h.assertTrue(data.save(new CompoundTag(), registries).toString().contains("16"), "and it is kept");
            EclipseCalendar.setAnchorDay(EclipseSky.OLD, 3);
            EclipseCalendar.setAnchorDay(EclipseSky.NEW, 16);
            int every = EclipseCalendar.intervalDays();
            h.assertTrue(EclipseCalendar.nextEclipseDay(EclipseSky.NEW, 14) == 16 && EclipseCalendar.isEclipseDay(EclipseSky.NEW, 16) && !EclipseCalendar.isEclipseDay(EclipseSky.NEW, 15), "Day 16, and not before");
            h.assertTrue(EclipseCalendar.nextEclipseDay(EclipseSky.NEW, 17) == 16 + every, "Then every " + every + " days");
            h.assertTrue(EclipseCalendar.nextEclipseDay(3) == 3 && EclipseCalendar.nextEclipseDay(4) == 3 + every, "The old world's calendar is its own");
        } finally {
            EclipseCalendar.setAnchorDay(EclipseSky.OLD, wasOld);
            EclipseCalendar.setAnchorDay(EclipseSky.NEW, wasNew);
        }
        h.succeed();
    }

    /** Dark over one of them, and only there: powers fall silent under that sun, nothing climbs out of the ground, and the console starts and stops each. */
    @GameTest(template = "rewind_empty", batch = "eclipse.new_totality")
    public static void eachSunGoesDarkAlone(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel old = server.overworld(), fresh = NewWorld.world(server);
        h.assertTrue(fresh != null, "The server has the new world");
        long shift = old.getDayTime();
        try {
            EclipseService.end(server, EclipseSky.OLD);
            EclipseService.end(server, EclipseSky.NEW);
            h.assertTrue(EclipseSky.of(old) == EclipseSky.OLD && EclipseSky.of(fresh) == EclipseSky.NEW && EclipseSky.of(server.getLevel(Level.NETHER)) == EclipseSky.OLD
                    && EclipseSky.of(server.getLevel(NewWorld.NETHER)) == EclipseSky.NEW, "Every level belongs to one of the two");
            h.assertTrue(EclipseSky.over(server.getLevel(NewWorld.NETHER)) == null && EclipseSky.over(fresh) == EclipseSky.NEW, "and only two of them have a sky to see it in");
            AdminEvents.start(server, null, WorldEventSettings.NEW_ECLIPSE, 1);
            h.assertTrue(EclipseService.isTotality(server, EclipseSky.NEW) && !EclipseService.isActive(server), "Totality there, and nothing at all here");
            h.assertTrue(EclipseService.silencesPowersIn(fresh) && !EclipseService.silencesPowersIn(old) && !EclipseService.silencesPowersIn(server.getLevel(NewWorld.NETHER))
                    && !EclipseService.silencesPowersIn(server.getLevel(NewWorld.END)), "It silences powers under it, and nowhere else");
            h.assertTrue(EclipseService.phaseOver(fresh) == Phase.TOTALITY && EclipseService.phaseOver(old) == Phase.NONE, "Each level knows its own");
            h.assertTrue(!WorldEvent.BLACKOUT.on(fresh) && !WorldEvent.MELTDOWN.on(fresh), "Nothing of the old world's blackout comes with it");
            h.assertTrue(AdminEvents.cancel(server, null, WorldEventSettings.NEW_ECLIPSE).contains("Cancelled") && !EclipseService.isActive(server, EclipseSky.NEW), "Stopped");
            EclipseService.beginTotality(server, EclipseSky.OLD);
            h.assertTrue(EclipseService.silencesPowersIn(old) && !EclipseService.silencesPowersIn(fresh), "and the other way about");
            EclipseService.end(server, EclipseSky.OLD);
            var crossed = java.util.Map.copyOf(com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed());
            if (crossed.isEmpty()) h.assertTrue(EclipseService.tomorrow(server, EclipseSky.NEW).contains("Nobody has landed there yet"), "None comes to an empty world");
            UUID lander = UUID.randomUUID();
            com.jayptucker.heroesevolved.newworld.NewWorldTestSupport.crossed(server, lander, "lander", null);
            String said = EclipseService.tomorrow(server, EclipseSky.NEW);
            com.jayptucker.heroesevolved.newworld.NewWorldTestSupport.forget(server, lander);
            h.assertTrue(said.contains("in 1 days"), "The console can bring it tomorrow: " + said);
            h.assertTrue(HeroesEvolvedConfig.COMMON.newWorldEvents.get(WorldEvent.ECLIPSE).getDefault(), "It is on there unless an admin says otherwise");
        } finally {
            EclipseService.end(server, EclipseSky.OLD);
            EclipseService.end(server, EclipseSky.NEW);
            EclipseSavedData.get(server, EclipseSky.NEW).anchor(EclipseCalendar.UNANCHORED);
            EclipseCalendar.setAnchorDay(EclipseSky.NEW, EclipseCalendar.UNANCHORED);
            old.setDayTime(shift);
        }
        h.succeed();
    }

    private static final class Watcher extends FakePlayer {
        final List<String> told = new ArrayList<>();
        Watcher(ServerLevel level, BlockPos at, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
            level.addNewPlayer(this);
        }
        @Override public void sendSystemMessage(Component c) { told.add(c.getString()); }
        boolean told(String part) { return told.stream().anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(part)); }
    }

    /**
     * The night before the new world's first Eclipse (the user, December 2026: "of course no meteor shower or 'stars are
     * falling' the night before anymore"). Stars are falling on the old world at that very hour, which is as bad as it
     * can get: over there nobody is told, nothing comes down, no machine hears one, and nobody on the road says it will.
     */
    @GameTest(template = "rewind_empty", batch = "eclipse.new_eve", timeoutTicks = 200)
    public static void nothingFallsAndNothingIsSaidTheNightBefore(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel old = server.overworld(), fresh = NewWorld.world(server);
        long clock = old.getDayTime(), there = fresh.getDayTime();
        BlockPos up = new BlockPos(40, 200, 40);
        Watcher here = new Watcher(old, h.absolutePos(new BlockPos(2, 2, 2)), "eve-old"), over = new Watcher(fresh, up, "eve-new");
        Runnable undo = () -> {
            Starfall.force(server, false);
            Meteors.cancelAll();
            for (Watcher w : List.of(here, over)) w.serverLevel().removePlayerImmediately(w, Entity.RemovalReason.DISCARDED);
            EclipseSavedData.get(server, EclipseSky.NEW).anchor(EclipseCalendar.UNANCHORED);
            EclipseCalendar.setAnchorDay(EclipseSky.NEW, EclipseCalendar.UNANCHORED);
            old.setDayTime(clock);
            fresh.setDayTime(there);
        };
        try {
            EclipseService.end(server, EclipseSky.OLD);
            EclipseService.end(server, EclipseSky.NEW);
            EclipseService.tomorrow(server, EclipseSky.NEW);
            // The switch doesn't exist there, so an admin who turns everything on still gets no falling stars.
            h.assertTrue(WorldEvent.STARFALL.setting(true) == null && !WorldEvent.STARFALL.on(fresh), "Falling stars are never the new world's");
            Starfall.force(server, false);
            Starfall.force(server, true);
            h.assertTrue(here.told("stars are falling"), "The old world is told: " + here.told);
            h.assertTrue(Starfall.active(old) && !Starfall.active(fresh), "They fall on one world only");
        } catch (RuntimeException | AssertionError failure) { undo.run(); throw failure; }
        h.runAfterDelay(100, () -> {
            try {
                h.assertTrue(!over.told("star") && !over.told("meteor"), "Nobody there is told of any: " + over.told);
                h.assertTrue(Meteors.all().stream().noneMatch(m -> m.level() == fresh), "and nothing is coming down on them");
                for (ServerLevel level : List.of(old, fresh)) {
                    List<String> sky = com.jayptucker.heroesevolved.travel.WandererGameTests.sky(level);
                    h.assertTrue(sky.stream().noneMatch(s -> s.contains("night before")), "Nobody on the road ties the two together any more: " + sky);
                    h.assertTrue(sky.stream().anyMatch(s -> s.contains("the stars come down")) == (level == old), "and only the old world's talk of falling stars: " + sky);
                }
            } finally { undo.run(); }
            h.succeed();
        });
    }
}
