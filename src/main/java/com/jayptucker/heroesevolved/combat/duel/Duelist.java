package com.jayptucker.heroesevolved.combat.duel;

import org.jetbrains.annotations.Nullable;

/** A body that fights hand to hand ({@link Duel}): how a blow finds the fight it belongs to. */
public interface Duelist {
    /** The duel it is fighting now, on the server, or null. */
    @Nullable Duel duel();
}
