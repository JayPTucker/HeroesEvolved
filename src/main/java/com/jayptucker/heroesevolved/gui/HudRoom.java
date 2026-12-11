package com.jayptucker.heroesevolved.gui;

import net.minecraft.client.Minecraft;

/**
 * The one place that knows where our HUD sits, so other mods' HUD pieces can be moved out of its way instead of being
 * drawn over (or drawing over it).
 *
 * <ul>
 *   <li><b>The stamina bar</b> takes the first row above the hunger bar through NeoForge's shared stack
 *       ({@code Gui.rightHeight}): every status bar drawn after it (air, a mount's hearts, a thirst or temperature mod's
 *       bar, Iron's Spells' mana bar, the action bar text, the held item's name) is pushed above it by NeoForge's own
 *       rule, with no list of mods. Before this, Iron's Spells' mana bar drew right over the stamina bar.
 *       See {@link #claimRight}.</li>
 *   <li><b>The ability keys and rings</b> sit in the top-left corner (moved by {@code hudKeysX/Y} in the client config).
 *       Simple Voice Chat's group heads and FTB Ultimine's info panel default to that corner too;
 *       {@code mixin/VoiceGroupHudMixin} and {@code mixin/UltimineHudMixin} ask {@link #belowKeys} where to put them.</li>
 * </ul>
 */
public final class HudRoom {
    /** How long a frame's record of the top-left block counts; a cancelled HUD (a cinematic) leaves no stale room. */
    private static final long FRESH_MS = 250;
    private static int keysRight, keysBottom;
    private static long keysStamp = -1000;

    private HudRoom() {
    }

    /** Where the ability keys and rings start this frame: the client config's offset, kept on the screen. */
    public static int keysX(int guiWidth) {
        return clamp(setting(true), 0, Math.max(0, guiWidth - 32));
    }

    public static int keysY(int guiHeight) {
        return clamp(setting(false), 0, Math.max(0, guiHeight - 80));
    }

    /** The top-left block drew from its corner to here this frame (nothing drawn: pass its own corner). */
    static void keysDrawn(int left, int top, int right, int bottom) {
        boolean empty = right <= left || bottom <= top;
        keysRight = empty ? 0 : right;
        keysBottom = empty ? 0 : bottom;
        keysStamp = System.currentTimeMillis();
    }

    /**
     * Where another mod's HUD piece anchored at {@code (x, y)} from the top-left should start so that it clears our keys
     * and rings: below them when it would start inside them, otherwise where it was. Pieces anchored to another edge
     * (negative positions, the way Simple Voice Chat counts them) are left alone.
     */
    public static double belowKeys(double x, double y) {
        if (x < 0 || y < 0 || keysBottom <= 0 || System.currentTimeMillis() - keysStamp > FRESH_MS) return y;
        if (x >= keysRight || y >= keysBottom) return y;
        return keysBottom + 4;
    }

    /**
     * Takes {@code height} pixels of the right-hand status stack above the hunger bar and returns the top of the row we
     * were given ({@code guiHeight - rightHeight}, where vanilla would draw its next row of icons). Everything drawn after
     * us that follows NeoForge's rule moves up by {@code height}.
     */
    public static int claimRight(int guiHeight, int height) {
        var gui = Minecraft.getInstance().gui;
        int top = guiHeight - gui.rightHeight;
        gui.rightHeight += height;
        return top;
    }

    private static int setting(boolean x) {
        try {
            var value = x ? com.jayptucker.heroesevolved.config.ClientVisualSettings.HUD_KEYS_X
                    : com.jayptucker.heroesevolved.config.ClientVisualSettings.HUD_KEYS_Y;
            return value.get();
        } catch (RuntimeException notLoaded) {
            return 8;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
