package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.formula.FormulaHistory;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FormulaAdminGameTests {
    @GameTest(template = "rewind_empty", batch = "admin.formula")
    public static void anOperatorSeesAndClearsABodysFormulaHistory(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "Dosed"));
        OfflineAdminGameTests.index(server).put(hero.getUUID(), hero);
        OfflineAdminGameTests.listed(server).add(hero);
        try {
            hero.setData(ModDataAttachments.FORMULA_HISTORY, new FormulaHistory(2, Days.clock(helper.getLevel())));
            var entry = OfflineAdminGameTests.entry(admin, hero.getUUID());
            helper.assertTrue(entry != null && entry.story().contains("Formula: 2 awakenings") && entry.story().contains("next dose in"),
                    "The player's line shows their Formula history and wait: " + (entry == null ? "none" : entry.story()));
            AdminService.handle(admin, new AdminActionPayload(Action.RESET_FORMULA, hero.getUUID(), "", 0));
            helper.assertTrue(hero.getData(ModDataAttachments.FORMULA_HISTORY).equals(FormulaHistory.NONE),
                    "Reset Formula clears awakenings and the wait");
            helper.assertTrue(AdminService.WAITS.contains(Action.RESET_FORMULA), "It can wait for an offline player's login");

            var forger = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "NotAnOp"));
            hero.setData(ModDataAttachments.FORMULA_HISTORY, new FormulaHistory(3, -1));
            AdminService.handle(forger, AdminActionPayload.of(Action.RESET_FORMULA, hero.getUUID()));
            helper.assertTrue(hero.getData(ModDataAttachments.FORMULA_HISTORY).awakenings() == 3, "Only an operator may clear it");
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), forger);
            helper.succeed();
        } finally {
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }
}
