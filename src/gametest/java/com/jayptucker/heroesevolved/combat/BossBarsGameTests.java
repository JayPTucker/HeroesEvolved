package com.jayptucker.heroesevolved.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * December 21, 2026: Sylar's bars and the Living Seal's were made painted bars like the Wither's. The client finds each
 * boss's bar by the translation key of its name ({@link BossBars#of}); every other bar stays vanilla.
 * (SylarBarGameTests reads the names off a real Sylar and a real frozen-city fight.)
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BossBarsGameTests {

    private static void is(GameTestHelper h, BossBars.Look look, String key, String why) {
        h.assertTrue(BossBars.of(Component.translatable(key)) == look, why + ": " + key + " was " + BossBars.of(key));
    }

    @GameTest(template = "rewind_empty", batch = "combat.bars")
    public static void eachBossBarIsFoundByItsName(GameTestHelper h) {
        // Sylar's three fights.
        is(h, BossBars.Look.SYLAR, "story.heroesevolved.sylar.bar", "His Collection's bar before it is named");
        for (String phase : new String[]{"1", "2", "3", "end"})
            h.assertTrue(BossBars.of(Component.translatable("story.heroesevolved.sylar.bar." + phase, 9)) == BossBars.Look.SYLAR,
                    "His Collection's bar, with the cases still standing, phase " + phase);
        for (int phase = 1; phase <= 3; phase++) is(h, BossBars.Look.SYLAR, "story.heroesevolved.sylar.city.bar." + phase, "The frozen city");
        for (int phase = 1; phase <= 3; phase++) is(h, BossBars.Look.SYLAR_INHERITANCE, "endgame.heroesevolved.sylar." + phase, "His Inheritance in the End");
        for (String key : new String[]{"endgame.heroesevolved.absorption", "endgame.heroesevolved.release", "endgame.heroesevolved.complete"})
            is(h, BossBars.Look.SYLAR_INHERITANCE, key, "The End after the Dragon");
        // The Living Seal's phases.
        for (int phase = 1; phase <= 3; phase++) is(h, BossBars.Look.SEAL, "endgame.heroesevolved.dragon." + phase, "The Living Seal");
        // The Wither, as before.
        is(h, BossBars.Look.WITHER, "entity.heroesevolved.rift_wither", "The Wither's first name");
        for (String key : new String[]{"wither.heroesevolved.phase.2", "wither.heroesevolved.phase.3", "wither.heroesevolved.collapsing"})
            is(h, BossBars.Look.WITHER, key, "The Wither's phases");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combat.bars")
    public static void everyOtherBarStaysVanilla(GameTestHelper h) {
        // A gifted mob's bar, built as GiftedMob builds it (a literal name, its rarity and power), even one named Sylar.
        Component gifted = Component.literal("Sylar").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("  Champion Telekinesis").withStyle(ChatFormatting.GRAY));
        h.assertTrue(BossBars.of(gifted) == null, "A gifted mob's bar is never taken");
        h.assertTrue(BossBars.of(Component.empty()) == null, "A bar with no name yet stays vanilla");
        for (String literal : new String[]{"Great meteor", "Meltdown", "Company camp", "Company salvage"})
            h.assertTrue(BossBars.of(Component.literal(literal)) == null, literal + " stays vanilla");
        // A hostage under the Wither's bar is her own vanilla bar, not a second Wither.
        h.assertTrue(BossBars.of(Component.translatable("wither.heroesevolved.claire.bar").withStyle(ChatFormatting.GOLD)) == null,
                "Claire's bar under the Wither's stays vanilla");
        // Sylar's clockwork is a countdown, not a fight.
        h.assertTrue(BossBars.of(Component.translatable("story.heroesevolved.sylar.ultimatum.bar.bomb", "0, 0", "60")) == null,
                "His clockwork's countdown stays vanilla");
        h.assertTrue(BossBars.of(Component.translatable("story.heroesevolved.sylar.ultimatum.bar.hostage", "Ann", "0, 0", "60")) == null,
                "His hostage's countdown stays vanilla");
        h.succeed();
    }
}
