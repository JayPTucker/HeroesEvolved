package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroVisit;
import com.jayptucker.heroesevolved.wither.WitherEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

/**
 * A server stopping with someone in another world of ours. FTB Quests drops its quests on {@link ServerStoppingEvent}, at
 * high priority (Architectury's), then crashes on any player who changes world or kills something: by then ours must be
 * done. The event goes out on a bus of the test's own, with one class of ours on it, so nothing else here is closed.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ServerStoppingGameTests {
    private ServerStoppingGameTests() {}

    /** Stops the server as far as {@code handlers} knows; {@code check} looks at the moment another mod lets go. */
    private static void stop(GameTestHelper h, Class<?> handlers, Runnable check) {
        IEventBus bus = BusBuilder.builder().build();
        bus.register(handlers);
        boolean[] looked = {false};
        bus.addListener(EventPriority.HIGH, ServerStoppingEvent.class, event -> { looked[0] = true; check.run(); });
        bus.post(new ServerStoppingEvent(h.getLevel().getServer()));
        h.assertTrue(looked[0], "The other mod heard the server stop");
    }

    @GameTest(template = "rewind_empty", batch = "server_stopping.vision")
    public static void theVisionSendsEveryoneHomeBeforeOtherModsClose(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = FrozenCityGameTests.crosser(h, "stop-vision", new BlockPos(3, 2, 3), false);
        try {
            p.setData(ModDataAttachments.TIME_INTRO_VISIT, TimeIntroVisit.capture(p));
            p.teleportTo(server.getLevel(TimeIntroService.DIMENSION), 4, 64, 70, 180, 0);
            h.assertTrue(TimeIntroService.isVisiting(p) && TimeIntroService.isCity(p.level()), "They are in the vision");
            stop(h, TimeIntroEvents.class, () -> h.assertTrue(p.level() == h.getLevel() && !TimeIntroService.isVisiting(p),
                    "They are home already: " + p.level().dimension().location()));
        } finally {
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "server_stopping.cutscene")
    public static void aCutsceneSendsItsWatcherHomeBeforeOtherModsClose(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = FrozenCityGameTests.crosser(h, "stop-cutscene", new BlockPos(3, 2, 3), false);
        try {
            String said = AdminEvents.start(server, p, AdminEvents.SHOW, Cutscene.DEATH.ordinal());
            h.assertTrue(Cutscenes.showing(p) && p.level() != h.getLevel(), "They are being shown one in another world: " + said);
            stop(h, Cutscenes.class, () -> h.assertTrue(p.level() == h.getLevel() && !Cutscenes.showing(p),
                    "They are home already: " + p.level().dimension().location()));
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /** Left to the logout after the event, a killing blow crashed the stop before the worlds were saved. */
    @GameTest(template = "rewind_empty", batch = "server_stopping.blow")
    public static void blowsStoredInStoppedTimeLandBeforeOtherModsClose(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = FrozenCityGameTests.crosser(h, "stop-blow", new BlockPos(3, 2, 3), true);
        try {
            var pig = h.spawn(EntityType.PIG, new BlockPos(3, 2, 5));
            TimeStopService.start(p, 5);
            h.assertTrue(TimeStopService.storeImpact(pig, p.damageSources().playerAttack(p), 500) && pig.isAlive(), "The blow waits");
            stop(h, TimeRewindEvents.class, () -> h.assertTrue(!pig.isAlive() && !TimeStopService.hasStored(p.getUUID(), pig)
                    && !TimeStopService.hasActiveField(p), "It has landed, and time runs"));
        } finally {
            TimeStopService.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /** Each handler that can move a player to another world, or land a player's killing blow, as the server stops. */
    @GameTest(template = "rewind_empty", batch = "server_stopping.first")
    public static void whateverMovesOrKillsAtTheStopGoesFirst(GameTestHelper h) {
        for (Class<?> type : List.of(TimeIntroEvents.class, TimeRewindEvents.class, VibeEvents.class, CryoEvents.class,
                TelepathyEvents.class, WitherEvents.class, Cutscenes.class))
            h.assertTrue(Arrays.stream(type.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(SubscribeEvent.class))
                            .filter(m -> m.getParameterTypes()[0] == ServerStoppingEvent.class)
                            .anyMatch(m -> m.getAnnotation(SubscribeEvent.class).priority() == EventPriority.HIGHEST),
                    type.getSimpleName() + " closes at the highest priority");
        h.succeed();
    }
}
