package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.Beginning;
import com.jayptucker.heroesevolved.story.VolumeOne;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * The test server's world has both volumes in it: an old world whose story goes on, so that what is kept of Volume One ({@link VolumeOne}) stays
 * tested, and nobody falls out of the sky by joining. A test of the game as it is for players says so itself, for the one tick it takes:
 * {@code boolean was = VolumeOne.tell(false)}, and back in a {@code finally}. {@code -Dheroes.test.volumeone=false} has the whole run without it: then only tests of Volume One may fail.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TestWorlds {
    private TestWorlds() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void starting(ServerAboutToStartEvent event) {
        Beginning.byItself(false);
        VolumeOne.tell(!"false".equals(System.getProperty("heroes.test.volumeone")));
    }
}
