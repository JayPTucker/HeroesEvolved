package com.jayptucker.heroesevolved.cutscene;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * One cutscene as the console plays it ({@link Cutscenes}): the story's own scene, run for one player with nothing it
 * would change changed. {@link Cutscenes} keeps where they were and takes them back; a rehearsal only puts the scene up.
 */
public interface Rehearsal {
    /** Why it can't be put on now, in words for the console, or null if it can. */
    default @Nullable String refuses(ServerPlayer p) { return null; }

    /** Where in the new world it is put on, or null (nowhere there, or it sees to its own land): the land is made before anybody is taken to it. */
    default @Nullable BlockPos where(ServerPlayer p) { return null; }

    /** The screen is dark: whatever has to be there first is set up (they may be moved to it now). */
    default void set(ServerPlayer p) {}

    /** Whether the scene is ready to be seen; it is put on anyway after {@link Cutscenes#DARK_MOST}. */
    default boolean ready(ServerPlayer p) { return true; }

    /** The scene begins. */
    void begin(ServerPlayer p);

    /** One tick of it, {@code t} ticks after it began; true once it has played out. */
    boolean tick(ServerPlayer p, int t);

    /** It is over, played out or stopped (at any point, even before it began): nothing of it is left. */
    void end(ServerPlayer p);
}
