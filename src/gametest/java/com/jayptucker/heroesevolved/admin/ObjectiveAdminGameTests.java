package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The console's Objectives controls ({@code COMPLETE_OBJECTIVE}, December 2026): one chosen objective done as if earned
 * (its FTB quest with it), its reward in their pack, the console's live list showing it; then every open one at once.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ObjectiveAdminGameTests {
    @GameTest(template = "rewind_empty", batch = "admin.objectives", timeoutTicks = 40)
    public static void theConsoleCompletesAChosenObjectiveThenTheRest(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "QuestHero"));
        OfflineAdminGameTests.index(server).put(hero.getUUID(), hero);
        OfflineAdminGameTests.listed(server).add(hero);
        try {
            String id = Objectives.ALL.getLast().id();
            helper.assertTrue(!Objectives.progress(hero).done().contains(id), "Fixture: " + id + " is open");
            AdminService.handle(admin, new AdminActionPayload(Action.COMPLETE_OBJECTIVE, hero.getUUID(), id, 0));
            var progress = Objectives.progress(hero);
            helper.assertTrue(progress.done().contains(id) && progress.paid().contains(id) && !hero.getInventory().isEmpty(),
                    "The chosen objective is done and paid: " + progress);
            var status = OfflineAdminGameTests.entry(admin, hero.getUUID());
            helper.assertTrue(status != null && status.objectives().contains(id), "The console shows it done: " + (status == null ? "-" : status.objectives()));

            AdminService.handle(admin, new AdminActionPayload(Action.COMPLETE_OBJECTIVE, hero.getUUID(), "all", 0));
            helper.assertTrue(Objectives.progress(hero).done().size() == Objectives.ALL.size(), "Complete all does every open one");
            helper.assertTrue(AdminService.WAITS.contains(Action.COMPLETE_OBJECTIVE), "It can wait for an offline player's login");
            helper.succeed();
        } finally {
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }
}
