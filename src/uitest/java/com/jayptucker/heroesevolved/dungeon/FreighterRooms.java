package com.jayptucker.heroesevolved.dungeon;

/** What the checks and previews may do to the ship's rooms. No client class may be named here: a dedicated server runs it ({@code reborn/ChapterCheck}). */
public final class FreighterRooms {
    private FreighterRooms() {}

    /** Everything before {@code room} is won. */
    public static void won(Run at, int room) { while (at.open() < room) at.won(); }
    /** Who keeps the last of them. */
    public static NavigatorEntity keeper(Run at) { return at.fight() instanceof Freighter.AfterHold a ? a.keeper : null; }
}
