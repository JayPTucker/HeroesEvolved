package com.jayptucker.heroesevolved.client.effects.setpiece;

/**
 * Invisibility's three colours, which always mean the same thing. Clear ({@link #FIELD}, and {@link #EDGE} where a line of it has to be
 * brightest) is what only they and their friends can see; edge blue ({@link #DEEP}, {@link #SHEEN}) is what's been found; coral
 * ({@link #STRESS}) is a crack.
 */
public final class ForcePalette {
    public static final int FIELD = 0xDFEAF0, EDGE = 0xF2F8FB, DEEP = 0x4A8BE6, SHEEN = 0x4A8BE6, STRESS = 0xF28C6A;

    private ForcePalette() {}

    /** {@code colour} with an alpha byte in front, for vertex tints that take ARGB. */
    public static int argb(int alpha, int colour) { return (alpha & 0xFF) << 24 | colour & 0xFFFFFF; }

    /** One channel of {@code colour} as 0 to 1 ({@code shift} 16 red, 8 green, 0 blue). */
    public static float channel(int colour, int shift) { return (colour >> shift & 0xFF) / 255F; }
}
