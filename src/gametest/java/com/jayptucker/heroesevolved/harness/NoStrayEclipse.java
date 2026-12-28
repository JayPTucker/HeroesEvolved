package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * In a game-test server, no Eclipse comes by itself. Test code only (src/gametest), so it never ships in the jar.
 * <p>
 * A test's tick lasts about a millisecond, so days go by while a suite runs, and tests set the clock on by more. Now and then a run
 * came to noon on an Eclipse's day, totality switched every power off, and a handful of unrelated tests failed one after another
 * ({@code POWER_SUPPRESSED}, a sprint with no boost, a borrowed power gone): six in the first run on eight machines (December 2026).
 * An Eclipse that this tick would begin now counts as been. A test that wants one starts it, or sets the clock and calls
 * {@code EclipseService.tick} itself; both work as ever.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NoStrayEclipse {
    private NoStrayEclipse() {
    }

    /** Just before the mod's own tick looks at the clock ({@code EclipseEvents}). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(ServerTickEvent.Post event) {
        if (!(event.getServer() instanceof GameTestServer server))
            return;
        HeroesEvolvedConfig.Common config = HeroesEvolvedConfig.COMMON;
        EclipseTimeline planned = new EclipseTimeline(0, config.eclipseApproachTicks.get(), config.eclipseTotalityTicks.get(), config.eclipseDepartureTicks.get(), false);
        long now = server.overworld().getDayTime(), day = EclipseCalendar.day(now);
        long since = EclipseCalendar.timeOfDay(now) - EclipseCalendar.firstContactTimeOfDay(planned.approachTicks(), planned.totalityTicks());
        if (since < 0 || since >= planned.endGameTime())
            return;
        for (EclipseSky sky : EclipseSky.values()) {
            EclipseSavedData data = EclipseSavedData.get(server, sky);
            if (data.isActive() || data.lastEclipseDay() == day || !EclipseCalendar.isEclipseDay(sky, day))
                continue;
            data.begin(planned, day);
            data.end();
            HeroesEvolved.LOGGER.info("No Eclipse on day {} ({}): no test asked for one (harness/NoStrayEclipse)", day + 1, sky);
        }
    }
}
