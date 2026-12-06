package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Game tests run side by side, so a server-wide Still World in one test would freeze every other test's mobs, and so
 * would a field of the game's own 128 blocks. The test server keeps time fields to an area of {@link #RADIUS} (what the
 * older tests were written for); a test that needs the whole server or the full size sets it in its own batch and puts
 * it back in {@code finally}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeFieldTestSupport {
    /** The test server's field size, for Between Seconds, Still World and Perception alike. */
    static final double RADIUS = 50;

    private TimeFieldTestSupport() {}

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void start(ServerStartedEvent event) { reset(); }

    /** Back to the test server's own: kept to an area of {@link #RADIUS}, every player caught. */
    static void reset() {
        serverWide(false);
        radius(RADIUS);
        catches(TimeFlow.Catches.ALWAYS);
    }

    static void serverWide(boolean on) { HeroesEvolvedConfig.COMMON.timeFieldReach.set(on ? TimeFlow.Reach.SERVER : TimeFlow.Reach.AREA); }

    static void radius(double blocks) {
        HeroesEvolvedConfig.COMMON.timeFieldRadius.set(blocks);
        HeroesEvolvedConfig.COMMON.timeFieldPerceptionRadius.set(blocks);
    }

    static void catches(TimeFlow.Catches rule) { HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.set(rule); }
}
