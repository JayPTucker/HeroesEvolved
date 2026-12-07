package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

/**
 * Fold Space (Blink) can't be spammed early: 3 s between folds at Levels 1-2, shortening with every tier, and never
 * free. From tier 3 it used to have no cooldown at all, so short 4-stamina hops could be chained as fast as the key.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BlinkCooldownGameTests {
    @GameTest(template = "rewind_empty", batch = "time.blink_cooldown")
    public static void foldsWaitLongerAtLowLevelsAndNeverForNothing(GameTestHelper h) {
        AbilityAction blink = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
        h.assertTrue(blink.definition().id().getPath().equals("time_blink"), "The first slot is Fold Space: " + blink.definition().id());
        int[] ticks = new int[5];
        for (int tier = 1; tier <= 5; tier++) ticks[tier - 1] = PowerBalance.cooldown(blink.definition().id(), blink.cooldownTicks(tier));
        h.assertTrue(Arrays.equals(ticks, new int[] {60, 40, 20, 10, 5}),
                "3 s, 2 s, 1 s, 0.5 s, then 0.25 s between folds: " + Arrays.toString(ticks));
        h.succeed();
    }
}
