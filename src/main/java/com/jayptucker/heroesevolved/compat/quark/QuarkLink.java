package com.jayptucker.heroesevolved.compat.quark;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.gui.components.AbstractWidget;

import java.lang.reflect.Field;

/**
 * The one place that speaks to Quark (Vazkii and the Violet Moon team). Until its button has been clicked once, Quark draws a speech bubble beside
 * it, "Configure Quark Here!", wide enough to lie over two of the title screen's own buttons. On our title screen the button goes without; Quark
 * still says it in the pause menu.
 *
 * <p>Quark is optional and not on our classpath, so its button is known by name; if that changes, this logs once and the bubble is back.
 */
public final class QuarkLink {
    private static final String BUTTON = "org.violetmoon.quark.base.client.config.QButton";
    private static boolean broken;

    private QuarkLink() {}

    /** Takes the bubble off this button, if it is Quark's. */
    public static void hush(AbstractWidget button) {
        if (broken || !button.getClass().getName().equals(BUTTON)) return;
        try {
            Field bubble = button.getClass().getDeclaredField("showBubble");
            bubble.setAccessible(true);
            bubble.setBoolean(button, false);
        } catch (Throwable t) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Quark link failed; its speech bubble may lie over the title screen", t);
        }
    }
}
