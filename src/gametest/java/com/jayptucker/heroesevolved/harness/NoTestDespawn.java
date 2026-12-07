package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;

/**
 * In a game-test server, vanilla never despawns a mob. Test code only (src/gametest), so it never ships in the jar.
 * <p>
 * Vanilla's {@code Mob.checkDespawn} discards any mob that isn't persistent on its first tick if the nearest player in
 * its level is more than 128 blocks away. Most tests act through a {@code FakePlayer}, which is not in the level's
 * player list, so their mobs normally have no nearest player and stay. But a test that makes a mock
 * {@code ServerPlayer} puts a real player in the list, and the 1,700 tests are laid out over far more than 128 blocks.
 * Whenever one of those tests was running, any other test's fresh zombie or pillager vanished before its first tick
 * (age 0, removed DISCARDED). Which tests overlapped depended on the run order, so the same five tests failed in every
 * full run after the order changed and passed alone (December 2026). No test relies on vanilla despawning: the mod's
 * own entities decide that themselves.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NoTestDespawn {
    private NoTestDespawn() {
    }

    @SubscribeEvent
    public static void despawn(MobDespawnEvent event) {
        if (event.getLevel().getServer() instanceof GameTestServer)
            event.setResult(MobDespawnEvent.Result.DENY);
    }
}
