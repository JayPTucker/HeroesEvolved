package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * December 21, 2026: Sylar's bars are his own painted bars (client/SylarBossBar), found by their names' keys. A real
 * Sylar's bar and a real frozen-city fight's are read here, so a renamed bar can't slip back to vanilla unnoticed.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarBarGameTests {

    @GameTest(template = "rewind_empty", batch = "sylar.bars")
    public static void sylarsBarsAreHisOwnFromTheFirstFrame(GameTestHelper h) {
        SylarEntity sylar = ModEntities.SYLAR.get().create(h.getLevel());
        h.assertTrue(sylar != null, "Sylar can be made");
        h.assertTrue(BossBars.of(sylar.bar().getName()) == BossBars.Look.SYLAR, "His Collection's bar is his before it is named");
        sylar.updateBarName();
        h.assertTrue(BossBars.of(sylar.bar().getName()) == BossBars.Look.SYLAR, "His Collection's bar is his once named");
        h.assertTrue(sylar.bar().getName().getContents() instanceof TranslatableContents t && t.getArgs().length == 1,
                "Its name still counts the cases standing");
        var fight = new FrozenCityFight.Fight(h.getLevel(), sylar);
        h.assertTrue(BossBars.of(fight.bar.getName()) == BossBars.Look.SYLAR, "The frozen city's bar is his from its first frame");
        sylar.discard();
        h.succeed();
    }
}
