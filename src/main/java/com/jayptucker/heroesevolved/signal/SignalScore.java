package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.sounds.FightScore;

/**
 * The music the Signalman is fought to: "And a Second" ({@code tools/music/and_a_second.py}, {@code sounds/music/and_a_second.ogg}). A bar of it is two blows of his hammer. In bars: one arm, two arms, the
 * cracked lamp, and him on one knee while they are carried out; and he lets it go, on the last note the tune never gets. Nothing in the recording may move without these.
 */
public final class SignalScore {
    private SignalScore() {}

    public static final int BAR = 52, BEAT = BAR / 4;
    /** The part that goes with the rescue: after the last of his own. */
    public static final int HOLDS = 4;
    public static final FightScore SCORE = FightScore.of(BAR / 20.0, BEAT / 20.0, 110, 292, new int[] {0, 4, 24}, new int[] {30, 2, 24}, new int[] {58, 2, 20}, new int[] {82, 2, 24});

    /** The part of it that goes with what he does: the second begins as he reaches for the other arm, the third as the lamp cracks. */
    public static int part(SignalAct act, int part) {
        return switch (act) {
            case LETS_GO -> FightScore.DOWN;
            case KNEELS -> HOLDS;
            case TAKES -> 2;
            case CRACKS -> 3;
            default -> part;
        };
    }
}
