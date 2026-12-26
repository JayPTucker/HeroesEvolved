package com.jayptucker.heroesevolved.mimicry;

import java.util.List;

/**
 * Each power's colour, as an empath feels it: the tint an imprint takes and a switch blooms into. Shared by the
 * server (which sends a power's index in a set piece's scale) and the client (which draws it).
 */
public final class MimicColors {
    private static final List<String> POWERS = List.of("flight", "electrokinesis", "telekinesis", "telepathy",
            "cryokinesis", "radiation", "sonic_resonance", "superspeed", "regeneration", "pyrokinesis", "invisibility",
            "phasing", "empathic_mimicry", "matter_assembly", "time_manipulation", "vibe", "shapeshifting",
            "hydrokinesis", "power_amplification", "power_absorption", "aurora", "sunborn", "worldwalking", "redshift",
            "heavyweight",
            "shade",
            "overgrowth",
            "entropy",
            "duplication",
            "mirage");
    private static final int[] COLORS = {0xF6F4EC, 0x60B5FF, 0xBC86F5, 0xA070FF, 0xBFEFFF, 0xFF781C,
            0xE5CB78, 0xFFBE45, 0xFFD89B, 0xFF8A2A, 0x9CC8FF, 0x9FE3D6, 0xE8C27A, 0xE7B771, 0x9A7CFF, 0x46BDFF, 0x8FCFC6, 0x3CC2D6, 0xE0263A, 0xB0305A, 0x4CFFA0, 0xFFD36B, 0xC9B4FF, 0xFF33A8,
            0xECE6D8,
            0x4C63C4,
            0x86B04C,
            0x93B49A,
            0xE4F23A,
            0xF0956E};

    static {
        // One short, and every power after it wears its neighbour's colour.
        if (POWERS.size() != COLORS.length) throw new IllegalStateException(POWERS.size() + " powers and " + COLORS.length + " colours");
    }

    private MimicColors() {}

    /** The power's index (sent in a piece's scale), or the empath's own gold when it is unknown. */
    public static int index(String power) {
        int index = POWERS.indexOf(power);
        return index < 0 ? POWERS.indexOf("empathic_mimicry") : index;
    }

    /** The power path at {@code index} (as {@link #index} gives it), or null. */
    public static String power(int index) { return index >= 0 && index < POWERS.size() ? POWERS.get(index) : null; }

    public static int color(int index) { return index >= 0 && index < COLORS.length ? COLORS[index] : 0xE8C27A; }

    public static int color(String power) { return color(index(power)); }
}
