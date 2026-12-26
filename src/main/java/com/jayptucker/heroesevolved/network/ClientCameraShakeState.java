package com.jayptucker.heroesevolved.network;

import net.minecraft.client.Minecraft;

/** Client-side camera shake timer. The strongest active shake wins. */
public final class ClientCameraShakeState {
    private static final float MAXIMUM_INTENSITY = 4.0F;

    private static float intensity;
    private static long startGameTime;
    private static long endGameTime = -1L;

    /** A steady rumble under any shake: how strong it was last tick and is now, and when it was last told. */
    private static float rumbleFrom, rumbleTo;
    private static long rumbleAt = -1000L;

    private ClientCameraShakeState() {
    }

    /**
     * A rumble that goes on, told once a tick: it swells between ticks. (Timed shakes set off one after another, each
     * fading before the next, lurched two and a half times a second, and read as the game dropping frames.)
     */
    public static void rumble(float strength, long gameTime) {
        rumbleFrom = gameTime - rumbleAt == 1 ? rumbleTo : 0.0F;
        rumbleTo = Math.min(Math.max(0.0F, strength), MAXIMUM_INTENSITY);
        rumbleAt = gameTime;
    }

    /** How strong the steady rumble is this frame; none once it has stopped being told. */
    public static float getRumble(long gameTime, float partialTick) {
        long since = gameTime - rumbleAt;
        if (since < 0 || since > 2) return 0.0F;
        return since > 0 ? rumbleTo : rumbleFrom + (rumbleTo - rumbleFrom) * partialTick;
    }

    public static void start(float newIntensity, int durationTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || durationTicks <= 0
                || newIntensity <= 0.0F) {
            return;
        }

        long now = minecraft.level.getGameTime();
        // A weaker tremor arriving mid-earthquake must not cut it short.
        if (getStrength(now, 0.0F) >= newIntensity) {
            endGameTime = Math.max(endGameTime, now + durationTicks);
            return;
        }

        intensity = Math.min(newIntensity, MAXIMUM_INTENSITY);
        startGameTime = now;
        endGameTime = now + durationTicks;
    }

    /**
     * Called when leaving a world. The timer stores absolute game times, so
     * a shake left over from a world with a later clock would otherwise keep
     * running in the next world until that world's clock caught up.
     */
    public static void reset() {
        intensity = 0.0F;
        startGameTime = 0L;
        endGameTime = -1L;
        rumbleFrom = rumbleTo = 0.0F;
        rumbleAt = -1000L;
    }

    /** Current shake strength, easing out across the shake's duration. */
    public static float getStrength(long gameTime, float partialTick) {
        // A clock earlier than the shake's start means a different world.
        if (gameTime < startGameTime) {
            reset();
        }
        if (endGameTime <= startGameTime) {
            return 0.0F;
        }

        double now = gameTime + (double) partialTick;
        if (now >= endGameTime) {
            return 0.0F;
        }

        double remaining = (endGameTime - now) / (endGameTime - startGameTime);
        return (float) (intensity * Math.min(1.0D, remaining * 1.5D));
    }
}
