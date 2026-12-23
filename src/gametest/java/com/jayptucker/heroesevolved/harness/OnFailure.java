package com.jayptucker.heroesevolved.harness;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;

/**
 * Cleans up after a test that fails. A failed step of a sequence ends its test on that tick, so nothing after it runs: not
 * the last step that puts things away, and not a {@code runAtTickTime} set for just before the timeout. What the test left
 * on the server (a listed player, a trip under way) then fails tests that come later.
 */
public final class OnFailure {
    private OnFailure() { }

    /**
     * Runs {@code cleanUp} once if this test fails, by a step or by its timeout, and never if it passes. By then the next
     * batch's arenas may be placed and their chunks held (not yet ticked): never let go of a forced chunk in it.
     */
    public static void run(GameTestHelper h, Runnable cleanUp) {
        h.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) { }
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { cleanUp.run(); }
            @Override public void testAddedForRerun(GameTestInfo test, GameTestInfo again, GameTestRunner runner) { }
        });
    }
}
