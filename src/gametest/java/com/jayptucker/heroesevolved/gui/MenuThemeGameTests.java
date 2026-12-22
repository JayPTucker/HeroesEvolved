package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.RetiredPowers;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

/** The hero menu wears each power's colours, and every one of them can still be read. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MenuThemeGameTests {
    @GameTest(template = "rewind_empty", batch = "menu_theme")
    public static void everyPowerGetsAReadableMenuInItsStaminaColour(GameTestHelper h) {
        Set<Integer> accents = new HashSet<>();
        int powers = 0;
        for (int i = 0; MimicColors.power(i) != null; i++) {
            String power = MimicColors.power(i);
            MenuTheme theme = MenuTheme.of(power);
            powers++;
            // A name added without its colour once shifted every later power onto another's (December 22, 2026).
            h.assertTrue(power.equals("empathic_mimicry") || MimicColors.color(i) != MimicColors.color("empathic_mimicry"),
                    power + ": no colour of its own in MimicColors, so it would show as the empath's gold");
            h.assertTrue(theme.stamina() == PowerUiColors.fill(power), power + ": the menu's stamina colour must be the HUD bar's");
            h.assertTrue(theme.ink() == PowerUiColors.fill(power), power + ": learned hexes must take the power's own colour");
            h.assertTrue(MenuTheme.brightness(theme.accent()) >= MenuTheme.READABLE, power + ": headings too dark to read ("
                    + Integer.toHexString(theme.accent()) + ")");
            float backdrop = Math.max(MenuTheme.brightness(theme.backgroundTop()), MenuTheme.brightness(theme.backgroundBottom()));
            h.assertTrue(backdrop < .25F, power + ": backdrop too bright for light text (" + backdrop + ")");
            h.assertTrue(MenuTheme.brightness(theme.text()) - backdrop > .6F, power + ": body text too close to the backdrop");
            h.assertTrue(MenuTheme.brightness(theme.muted()) - backdrop > .35F, power + ": muted text too close to the backdrop");
            accents.add(theme.accent());
        }
        // Every power in the game has a theme (a new power that MimicColors misses would fall back to the gold book).
        long registered = AbilityRegistry.ABILITIES.keySet().stream().filter(id -> !RetiredPowers.retired(id)).count();
        h.assertTrue(powers == registered, "expected " + registered + " powers, found " + powers);
        h.assertTrue(accents.size() >= powers - 2, "powers should look different from each other; only " + accents.size() + " accents");
        h.assertTrue(MenuTheme.of(null) == MenuTheme.CLASSIC && MenuTheme.of("") == MenuTheme.CLASSIC,
                "a player without a power keeps the gold book");
        h.succeed();
    }
}
