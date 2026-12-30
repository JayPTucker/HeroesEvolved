package com.jayptucker.heroesevolved.gui;

import net.minecraft.util.FastColor.ARGB32;

/**
 * The hero menu's colours, taken from the power the player holds: the same colour as their stamina bar
 * ({@link PowerUiColors#fill}), worked into a dark backdrop, readable headings, tinted buttons, panels and tree
 * wires. Every page of the menu (and its Settings tab) draws from one of these, so a Cryokinetic's book is ice blue
 * and a Pyrokinetic's is ember orange. {@link #CLASSIC} is the gold book a player without a power sees.
 *
 * <p>Colours that mean something on every page (Offense red, Support green, a warning, a team's own colour) stay
 * fixed and are not part of the theme.
 */
public record MenuTheme(
        /* Headings, the active tab, the points chip, selected outlines. Always light enough to read. */
        int accent,
        int text, int muted, int dim,
        /* Outlines of idle controls. */
        int line,
        int panel, int panelEdge,
        int backgroundTop, int backgroundBottom,
        int tabFill, int chipFill,
        int button, int buttonHover, int buttonPicked, int buttonOff, int buttonPickedOff, int buttonOffEdge,
        /* A chosen row in a side list (the Journal's chapters), and one under the mouse. */
        int rowActive, int rowHover,
        /* A class card that is yours, and one under the mouse. */
        int cardMine, int cardOver,
        /* A lit line between two learned skills. */
        int wire,
        /* What the neutral hex sprites are multiplied by, and the stamina bar's own colour. */
        int ink, int stamina,
        /* The Settings tab's panel. */
        int settingsEdge, int settingsPanel) {

    /** The gold book: what the menu looked like before themes, and what a player without a power sees. */
    public static final MenuTheme CLASSIC = new MenuTheme(0xFFF2D27A, 0xFFEDE3D6, 0xFFB8A99A, 0xFF77695E, 0xFF8A7A6C,
            0x66000000, 0x33F2D27A, 0xEE140A07, 0xF4281008, 0x55F2D27A, 0xAA6A4A14,
            0x88302620, 0xCC7A4A1A, 0xAA6A3A14, 0x88201A16, 0xAA5A3A14, 0xFF4A3F37,
            0x996A4A14, 0x66403020, 0x88302010, 0x77201810, 0xFFD08A4A, 0xFFE8C27A, 0xFF57B6E0,
            0xFF6B101D, 0xFF16090D);

    private static final int DARK = 0xFF0A0B0F, BUTTON_DARK = 0xFF1C1D22, OFF_EDGE = 0xFF3A3D42, WHITE = 0xFFFFFFFF;
    /** How bright (0 to 1, by eye) a heading must be to read on the dark backdrop. */
    static final float READABLE = 0.62F;

    /** The theme for a power's path ({@code "cryokinesis"}), or {@link #CLASSIC} for none. */
    public static MenuTheme of(String power) {
        if (power == null || power.isEmpty()) return CLASSIC;
        int fill = PowerUiColors.fill(power);
        int accent = readable(fill);
        return new MenuTheme(accent,
                mix(.06F, 0xFFF0EEEA, fill), mix(.25F, 0xFFA3A7AE, fill), mix(.22F, 0xFF62666E, fill),
                mix(.45F, 0xFF4A4E55, fill),
                0x66000000, alpha(0x33, accent),
                alpha(0xEE, mix(.08F, DARK, fill)), alpha(0xF4, mix(.17F, DARK, fill)),
                alpha(0x55, accent), alpha(0xAA, mix(.42F, DARK, fill)),
                alpha(0x88, mix(.10F, BUTTON_DARK, fill)), alpha(0xCC, mix(.45F, BUTTON_DARK, fill)),
                alpha(0xAA, mix(.34F, BUTTON_DARK, fill)), alpha(0x88, mix(.04F, BUTTON_DARK, fill)),
                alpha(0xAA, mix(.26F, BUTTON_DARK, fill)), mix(.18F, OFF_EDGE, fill),
                alpha(0x99, mix(.40F, DARK, fill)), alpha(0x66, mix(.22F, DARK, fill)),
                alpha(0x88, mix(.26F, DARK, fill)), alpha(0x77, mix(.14F, DARK, fill)),
                mix(.22F, fill, 0xFF000000), fill, fill,
                mix(.5F, DARK, fill), mix(.08F, 0xFF0C0D10, fill));
    }

    /** {@code color} lifted toward white just far enough to read as text on the menu's dark backdrop. */
    static int readable(int color) {
        for (float t = 0; t < .7F; t += .05F) {
            int lifted = mix(t, color, WHITE);
            if (brightness(lifted) >= READABLE) return lifted;
        }
        return mix(.7F, color, WHITE);
    }

    /** Perceived brightness from 0 to 1 (Rec. 709 weights on the stored values). */
    static float brightness(int color) {
        return (.2126F * ARGB32.red(color) + .7152F * ARGB32.green(color) + .0722F * ARGB32.blue(color)) / 255F;
    }

    private static int mix(float t, int from, int to) { return ARGB32.opaque(ARGB32.lerp(t, from, to)); }

    private static int alpha(int alpha, int color) { return (alpha << 24) | (color & 0x00FFFFFF); }
}
