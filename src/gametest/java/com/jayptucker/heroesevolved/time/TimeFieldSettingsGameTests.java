package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The admin console's "Time field settings" row changes the server's settings and puts the defaults back. Every change
 * is made and undone inside one tick, so the tests running beside this one never see a server-wide or resized field.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeFieldSettingsGameTests {
    private static EventEntry row(MinecraftServer server) {
        return AdminEvents.describe(server, null).stream().filter(e -> e.id().equals(AdminEvents.SETTINGS)).findFirst().orElseThrow();
    }

    @GameTest(template = "rewind_empty", batch = "time.settings")
    public static void theConsoleChangesTimeFieldSettingsAndResetsThem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TimeFieldSettings.writes = false;
        try {
            EventEntry row = row(server);
            h.assertTrue(!row.story() && row.canStart() && row.starts().size() == 6, "The row needs no player and has six buttons");
            h.assertTrue(row.starts().get(0).equals("Reach: area > whole server") && row.starts().get(2).equals("Fields: 50 > 64")
                    && row.starts().get(5).equals("Catches: Everyone > PvP only"), "Each button says what it is and what a click makes it: " + row.starts());

            h.assertTrue(AdminEvents.start(server, null, AdminEvents.SETTINGS, 0).contains("whole server") && TimeFlow.serverWide(),
                    "Reach switches to the whole server");
            AdminEvents.start(server, null, AdminEvents.SETTINGS, 0);
            h.assertTrue(!TimeFlow.serverWide(), "and back to an area");

            AdminEvents.start(server, null, AdminEvents.SETTINGS, 2);
            h.assertTrue(TimeFlow.radius() == 64, "Larger steps 50 to 64");
            AdminEvents.start(server, null, AdminEvents.SETTINGS, 1);
            h.assertTrue(TimeFlow.radius() == 32, "Smaller steps 64 to 32");
            AdminEvents.start(server, null, AdminEvents.SETTINGS, 3);
            h.assertTrue(TimeFlow.perceptionRadius() == 32 && TimeFlow.radius() == 32, "Perception has its own size");
            TimeFieldSettings.radius(16);
            h.assertTrue(row(server).starts().get(1).equals("Fields: 16 (smallest)")
                    && AdminEvents.start(server, null, AdminEvents.SETTINGS, 1).contains("already") && TimeFlow.radius() == 16,
                    "The smallest size goes no smaller");

            AdminEvents.start(server, null, AdminEvents.SETTINGS, 5);
            h.assertTrue(HeroesEvolvedConfigAccess.catches() == TimeFlow.Catches.PVP, "Catches cycles Everyone to PvP only");
            AdminEvents.start(server, null, AdminEvents.SETTINGS, 5);
            AdminEvents.start(server, null, AdminEvents.SETTINGS, 5);
            h.assertTrue(HeroesEvolvedConfigAccess.catches() == TimeFlow.Catches.ALWAYS, "and round to Everyone");

            h.assertTrue(row(server).active() && TimeFieldSettings.changed(), "Changed settings mark the row");
            h.assertTrue(AdminEvents.cancel(server, null, AdminEvents.SETTINGS).contains("back to the defaults")
                    && !TimeFieldSettings.changed() && TimeFlow.radius() == 128 && TimeFlow.perceptionRadius() == 128,
                    "Reset puts back an area of 128 blocks");
            h.assertTrue(AdminEvents.cancel(server, null, AdminEvents.SETTINGS).contains("already"), "and says so when nothing changed");
            h.assertTrue(AdminEvents.setting(AdminEvents.SETTINGS) && !AdminEvents.setting("timefields"),
                    "Cancel all events skips the settings row");
            h.succeed();
        } finally {
            TimeFieldSettings.writes = true;
            TimeFieldTestSupport.reset();
        }
    }

    /** The catches rule as the config holds it. */
    private static final class HeroesEvolvedConfigAccess {
        static TimeFlow.Catches catches() {
            return com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.get();
        }
    }
}
