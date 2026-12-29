package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Every {@link Reserve} has to be ticked by its power's own service. Superspeed's wasn't, and it looked right until somebody couldn't stop. */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReservesTickGameTests {
    private ReservesTickGameTests() {}

    @GameTest(template = "rewind_empty", batch = "newpower.reserves", timeoutTicks = 40)
    public static void everyReserveIsTicked(GameTestHelper h) {
        // Found among the mod's own classes, so one that nothing has touched yet counts too.
        String parent = Reserve.class.getName();
        for (var c : ModList.get().getModFileById(HeroesEvolved.MOD_ID).getFile().getScanResult().getClasses())
            if (c.parent().getClassName().equals(parent)) try { Class.forName(c.clazz().getClassName()); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
        h.runAfterDelay(5, () -> {
            long now = h.getLevel().getServer().overworld().getGameTime();
            var asleep = Reserve.everyOne().stream().filter(r -> !r.ticking(now)).map(r -> r.getClass().getSimpleName()).toList();
            if (Reserve.everyOne().size() < 20) h.fail("Only found " + Reserve.everyOne().size() + " of them");
            if (!asleep.isEmpty()) h.fail("Nothing ticks " + asleep);
            h.succeed();
        });
    }
}
