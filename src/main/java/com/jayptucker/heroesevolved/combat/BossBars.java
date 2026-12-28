package com.jayptucker.heroesevolved.combat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Whose painted boss bar a bar is (Bosses'Rise gives each boss a bar built from its own shapes; ours are drawn by
 * {@code client/PaintedBossBar}), read from the translation key of the bar's name. The one place that question is
 * answered: the client asks it to draw, the game tests to check. Common code, so a test can load it.
 *
 * <p>Every other bar stays vanilla: gifted mobs and renegades, meteors, villager meltdowns, overloads, the Company's
 * camps, raids and salvage, a hostage's bar under the Wither's (Claire's), and Sylar's clockwork countdown.</p>
 */
public final class BossBars {
    /** The painted bars. */
    public enum Look {
        /** The Wither: a bone shaft with rib teeth and its three skulls. */
        WITHER,
        /** The native Dragon as the Living Seal: a crystal blade under its wings, the Seal on its chest. */
        SEAL,
        /** Sylar in his Collection and in the frozen city: the works of a watch, a pocket watch over the middle. */
        SYLAR,
        /** Sylar's Inheritance in the End: the same works, the Seal's light shut in his watch. */
        SYLAR_INHERITANCE,
        /** The Navigator, the freighter's keeper: her ship's hull, a coil at each end, the compass over the middle. */
        NAVIGATOR,
        /** The Director at Noonday: a brass sextant's arc, the noon line through a sun behind the shutters. */
        DIRECTOR,
        /** Guynorman, as the arm has him: the arm laid down, the split alight, its five blades standing out of it. */
        GUYNORMAN,
        /** The lighthouse's keeper: his pole laid down, and the lamp over it, lit as far as it is turned to you. */
        KEEPER,
        /** The Signalman of the 9:14: his arm straight out, and over it the two glasses of his lamp, one of them lit. */
        SIGNALMAN
    }

    private BossBars() {}

    /** Whose painted bar this name belongs to, or null for a vanilla bar. */
    public static Look of(Component name) {
        return name != null && name.getContents() instanceof TranslatableContents t ? of(t.getKey()) : null;
    }

    /** Whose painted bar a bar named by this translation key is, or null for a vanilla bar. */
    public static Look of(String key) {
        if (key.equals("entity.heroesevolved.rift_wither")
                || key.startsWith("wither.heroesevolved.") && !key.startsWith("wither.heroesevolved.claire")) return Look.WITHER;
        if (key.startsWith("endgame.heroesevolved.dragon.")) return Look.SEAL;
        if (key.startsWith("dungeon.heroesevolved.navigator.bar")) return Look.NAVIGATOR;
        if (key.equals("story.heroesevolved.sylar.bar") || key.startsWith("story.heroesevolved.sylar.bar.")
                || key.startsWith("story.heroesevolved.sylar.city.bar.")) return Look.SYLAR;
        if (key.startsWith("endgame.heroesevolved.sylar.") || key.equals("endgame.heroesevolved.absorption")
                || key.equals("endgame.heroesevolved.release") || key.equals("endgame.heroesevolved.complete")) return Look.SYLAR_INHERITANCE;
        if (key.startsWith("turning.heroesevolved.director.")) return Look.DIRECTOR;
        if (key.equals("entity.heroesevolved.guynorman")) return Look.GUYNORMAN;
        if (key.equals("dungeon.heroesevolved.lighthouse.keeper.bar")) return Look.KEEPER;
        if (key.startsWith("dungeon.heroesevolved.tunnel.signalman.bar")) return Look.SIGNALMAN;
        return null;
    }
}
