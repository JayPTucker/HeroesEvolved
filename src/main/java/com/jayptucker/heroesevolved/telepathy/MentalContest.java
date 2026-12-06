package com.jayptucker.heroesevolved.telepathy;

/** Server-owned resistance rules. Correct fresh presses matter; key repeat and packet spam do not. */
public final class MentalContest {
    public static int gain(int attackerLevel, int defenderLevel) {
        return Math.clamp(22 + (defenderLevel - attackerLevel) * 2, 9, 40);
    }
    public static int windup(int tier) { return 80 - Math.clamp(tier, 1, 5) * 10; }
    // A held body has no time limit: Puppet lasts as long as the telepath pays stamina for it
    // (PossessionService.drainPerSecond), and a held player can still fight free.
    private MentalContest() {}
}
