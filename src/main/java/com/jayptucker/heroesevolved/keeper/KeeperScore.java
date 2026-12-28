package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.sounds.FightScore;

/**
 * The music the lighthouse's keeper is fought to: "One Slice at a Time" ({@code tools/music/one_slice_at_a_time.py}, {@code sounds/music/one_slice_at_a_time.ogg}). Four bars of it are once round for his
 * lamp ({@link KeeperGeometry#TURN}). In bars: the lamp goes round, it is in his arm, it is out; and he is down, on the two notes the film of the morning begins with. Nothing in the recording may move
 * without these.
 */
public final class KeeperScore {
    private KeeperScore() {}

    public static final int BAR = 60, BEAT = BAR / 4;
    public static final FightScore SCORE = FightScore.of(BAR / 20.0, BEAT / 20.0, 79, 247, new int[] {0, 4, 24}, new int[] {29, 2, 24}, new int[] {56, 2, 20});

    /** The part of it that goes with what he does: he is fought from when his lamp comes on, and the second begins as he takes hold of the lens. */
    public static int part(KeeperAct act, int part, boolean lit) {
        if (act == KeeperAct.DOWN) return FightScore.DOWN;
        if (act == KeeperAct.TAKES) return 2;
        return part > 1 || lit ? part : FightScore.NONE;
    }
}
