package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.formula.FormulaHistory;
import com.jayptucker.heroesevolved.formula.ShantiService;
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

    @GameTest(template = "rewind_empty", batch = "admin.formula")
    public static void anOperatorInfectsWorsensAndCuresTheShantiStrain(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "Feverish"));
        hero.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        OfflineAdminGameTests.index(server).put(hero.getUUID(), hero);
        OfflineAdminGameTests.listed(server).add(hero);
        try {
            var forger = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "NotAnOp"));
            AdminService.handle(forger, AdminActionPayload.of(Action.SHANTI_INFECT, hero.getUUID()));
            helper.assertTrue(!ShantiService.infected(hero), "Only an operator may infect someone");
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), forger);

            AdminService.handle(admin, AdminActionPayload.of(Action.SHANTI_INFECT, hero.getUUID()));
            helper.assertTrue(ShantiService.infected(hero), "Infect gives them the strain");
            var entry = OfflineAdminGameTests.entry(admin, hero.getUUID());
            helper.assertTrue(entry != null && entry.story().contains("Shanti strain: carrying it"),
                    "The player's line shows the strain: " + (entry == null ? "none" : entry.story()));
            AdminService.handle(admin, AdminActionPayload.of(Action.SHANTI_WORSEN, hero.getUUID()));
            helper.assertTrue(!ShantiService.infected(hero), "Worsening a carrier runs it to its end: it passes");
            AdminService.handle(admin, AdminActionPayload.of(Action.SHANTI_INFECT, hero.getUUID()));
            AdminService.handle(admin, AdminActionPayload.of(Action.SHANTI_CURE, hero.getUUID()));
            helper.assertTrue(!ShantiService.infected(hero) && ShantiService.immune(hero), "Cure clears it and protects them");
            helper.assertTrue(AdminService.WAITS.containsAll(java.util.List.of(Action.SHANTI_INFECT, Action.SHANTI_CURE, Action.SHANTI_WORSEN)),
                    "Each can wait for an offline player's login");
            helper.succeed();
        } finally {
            ShantiService.cure(hero);
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }
}
