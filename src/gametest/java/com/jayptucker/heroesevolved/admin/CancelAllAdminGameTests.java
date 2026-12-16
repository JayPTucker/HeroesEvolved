package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.endgame.EndData;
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
 * December 2026: "Cancel all events" stops what is running and takes no progress away. It used to forget the selected
 * player's Journal objectives, send every online player out of an Asylum they were never in (to their bed), and, through
 * the End's row, mark the End as never won with its checkpoint cleared even when no fight was running.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CancelAllAdminGameTests {
    @GameTest(template = "rewind_empty", batch = "admin.cancel_all", timeoutTicks = 40)
    public static void cancelAllEventsTakesNoProgressAndMovesNobody(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "CancelHero"));
        OfflineAdminGameTests.index(server).put(hero.getUUID(), hero);
        OfflineAdminGameTests.listed(server).add(hero);
        EndData end = EndData.get(server);
        boolean wasCompleted = end.completed;
        int wasCheckpoint = end.checkpoint, wasStage = end.stage;
        try {
            String id = Objectives.ALL.getFirst().id();
            Objectives.complete(hero, id);
            end.completed = true;
            end.checkpoint = 2;
            end.changed();
            var at = hero.position();
            AdminService.handle(admin, new AdminActionPayload(Action.CANCEL_ALL_EVENTS, hero.getUUID(), "", 0));
            helper.assertTrue(Objectives.progress(hero).done().contains(id), "The selected player's objectives stay");
            helper.assertTrue(end.completed && end.checkpoint == 2, "The End stays won, its checkpoint kept, with no fight running");
            helper.assertTrue(hero.position().equals(at), "Nobody is sent anywhere: " + at + " -> " + hero.position());
            helper.succeed();
        } finally {
            end.completed = wasCompleted;
            end.checkpoint = wasCheckpoint;
            end.stage = wasStage;
            end.changed();
            Objectives.reset(hero);
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }
}
