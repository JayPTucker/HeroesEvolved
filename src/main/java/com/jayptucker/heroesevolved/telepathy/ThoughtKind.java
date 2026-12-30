package com.jayptucker.heroesevolved.telepathy;

import net.minecraft.network.chat.Component;

/**
 * What can be going round a head. The order is what the art and the packets go by (four bits each on the one carrying them), so new
 * ones go at the end, and there's room for fifteen.
 */
public enum ThoughtKind {
    /** Nothing at all: what's left when it has been taken. */
    NOTHING(1),
    GET_THEM(1), RUN(1), HUNGRY(1), WAIT_HERE(1), WAIT_FOR_ME(1),
    /** A lit fuse. Given away, it's eyes shut and hands over ears, and nothing happens. */
    ANY_SECOND(.5),
    /** A tune out of a jukebox: whoever has it dances, and whoever hears them does too. */
    TUNE(1),
    /** Counting Sheep: sleep, for somebody else. */
    SLEEP(1),
    /** What was the matter with a friend (slow, blind, frightened): whoever's given it has it now. */
    TROUBLE(1),
    /** A player's: whatever is in their hands. A picture and nothing more. */
    HANDS(1);

    /** How long somebody thinks it for, next to the ten seconds most of them last. */
    public final double lasts;
    ThoughtKind(double lasts) { this.lasts = lasts; }
    private static final ThoughtKind[] ALL = values();
    public static ThoughtKind of(int ordinal) { return ordinal < 0 || ordinal >= ALL.length ? NOTHING : ALL[ordinal]; }
    public String key() { return "thought.heroesevolved." + name().toLowerCase(java.util.Locale.ROOT); }
    public Component title() { return Component.translatable(key()); }
    /** One that a hit knocks out of them: nobody goes on having lunch. */
    boolean idle() { return this == HUNGRY || this == WAIT_HERE || this == TUNE || this == SLEEP || this == ANY_SECOND; }
}
