package com.jayptucker.heroesevolved.client.effects.intro;

/**
 * Debris in the way back's frozen moment (December 2026, the user: "Obviously time is frozen, so the particles may
 * freeze in mid air as it breaks"). A block a traveller breaks, or the chips knocked off it while they dig, bursts out
 * as anywhere, slows over its first ticks and hangs dead still where time takes it. It stays until everyone goes home
 * (a new world clears every particle) or the hold is lost and time runs again, when it falls as if nothing had held it.
 *
 * <p>Only what breaking makes is held: {@code mixin/FrozenDebrisMixin} marks the particles {@code ParticleEngine.destroy}
 * and {@code crack} add, and {@code mixin/TemporalParticleMixin} ticks them at {@link #rate}. Dust kicked up by running,
 * hits and the powers' own art keep their own clocks.</p>
 */
public final class FrozenDebris {
    private FrozenDebris() {}

    /** Ticks a piece of debris moves before it hangs still: its pace eases from full to nothing over them. */
    public static final int BURST_TICKS = 6;

    /** Whether debris hangs now: this client is in the frozen moment and the hold hasn't been lost. */
    public static boolean hangs() {
        return IntroScene.inMoment() && IntroScene.lostAt < 0;
    }

    /**
     * How fast a piece of debris {@code age} ticks old moves (1 is full pace, 0 hangs still). A chip that would die
     * sooner than {@link #BURST_TICKS} (a breaking chip lives 4 ticks at the least) stops a tick before it would, or the
     * shortest-lived ones vanished mid-burst and fewer were left hanging than burst out.
     */
    public static float rate(int age, int lifetime) {
        int burst = Math.max(1, Math.min(BURST_TICKS, lifetime - 1));
        return Math.max(0F, 1F - age / (float) burst);
    }
}
