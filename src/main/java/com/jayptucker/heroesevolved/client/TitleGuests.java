package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.compat.quark.QuarkLink;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.ClientHooks;

import java.util.ArrayList;
import java.util.List;

/**
 * The buttons other mods put on the title screen. Quark, Create, Supplementaries and many more hang a small one of their own beside a vanilla
 * button, found by its label, where vanilla leaves room; our buttons stand in two columns, so theirs came to lie on top of them (Jay: "fix the
 * title screen to where quark and other mods dont get in our way"). Whatever another mod puts on the buttons, right beside them or over the
 * name goes to the bottom right corner instead, in rows above the copyright line, and works as it did. What stands anywhere else stays there.
 *
 * <p>Looked at anew before every frame, not once as the screen opens: other mods add theirs after ours are arranged, some of them last of all.
 */
public final class TitleGuests {
    /** How near a button of ours is in the way: the mods leave 4 pixels between theirs and the one they hang on. */
    private static final int BESIDE = 12;
    private static final int GAP = 3, EDGE = 4, ROW = 20;
    /** A button this narrow has only a picture or a letter on it, and says on being pointed at which mod it is from. */
    private static final int ICON = 24;
    /** Mods that lay the whole screen out themselves, round our buttons, and go on moving their own. */
    private static final List<String> LAY_OUT_THEMSELVES = List.of("gg.essential.", "de.keksuccino.");

    /** The ones in the corner, from the right. */
    private static final List<AbstractWidget> CORNER = new ArrayList<>();

    private TitleGuests() {}

    /** The screen's own buttons have been made and arranged anew. */
    static void begin() {
        CORNER.clear();
    }

    /** Whether another mod put this on the title screen, and leaves it to us where it stands. */
    public static boolean guest(GuiEventListener child) {
        return child instanceof AbstractWidget widget && !TitleMenu.OWN.contains(TitleMenu.key(widget))
                && LAY_OUT_THEMSELVES.stream().noneMatch(widget.getClass().getName()::startsWith);
    }

    static void settle(TitleScreen screen, ScreenRectangle buttons, ScreenRectangle name) {
        ScreenRectangle near = new ScreenRectangle(buttons.left() - BESIDE, buttons.top() - GAP, buttons.width() + 2 * BESIDE, buttons.height() + 2 * GAP);
        boolean found = false;
        for (GuiEventListener child : screen.children()) {
            if (!guest(child)) continue;
            AbstractWidget widget = (AbstractWidget) child;
            if (!widget.visible || !widget.getRectangle().overlaps(near) && !widget.getRectangle().overlaps(name)) continue;
            found = true;
            if (CORNER.contains(widget)) continue;
            CORNER.add(widget);
            QuarkLink.hush(widget);
            if (widget.getWidth() <= ICON && widget.getTooltip() == null) sign(widget);
        }
        if (found) lay(screen, near);
    }

    private static void lay(TitleScreen screen, ScreenRectangle near) {
        List<ScreenRectangle> taken = new ArrayList<>();
        for (GuiEventListener child : screen.children())
            if (child instanceof AbstractWidget widget && widget.visible && !CORNER.contains(widget)) taken.add(widget.getRectangle());
        int right = screen.width - EDGE;
        // (The game's word of a newer NeoForge stands over the copyright line.)
        int bottom = screen.height - 14 - (ClientHooks.forgeStatusLine == null ? 0 : 10);
        int left = Math.min(near.right(), right - ROW);
        for (AbstractWidget widget : CORNER) {
            // (Its words run along inside a button too short for them.)
            if (widget.getWidth() > right - left) widget.setWidth(right - left);
            ScreenRectangle place = free(taken, left, right, bottom, widget.getWidth(), widget.getHeight());
            widget.setPosition(place.left(), place.top());
            taken.add(place);
        }
    }

    /** The first room there is, going left from the corner and then up, row by row. */
    private static ScreenRectangle free(List<ScreenRectangle> taken, int left, int right, int bottom, int width, int height) {
        for (int low = bottom; low - height >= 0; low -= ROW + GAP) {
            int x = right - width;
            while (x >= left) {
                ScreenRectangle place = new ScreenRectangle(x, low - height, width, height);
                ScreenRectangle other = taken.stream().filter(place::overlaps).findFirst().orElse(null);
                if (other == null) return place;
                x = other.left() - GAP - width;
            }
        }
        return new ScreenRectangle(right - width, bottom - height, width, height);
    }

    private static void sign(AbstractWidget widget) {
        // (A mod's classes are in a module named after it.)
        String module = widget.getClass().getModule().getName();
        if (module == null) return;
        ModList.get().getModContainerById(module).ifPresent(mod ->
                widget.setTooltip(Tooltip.create(Component.literal(mod.getModInfo().getDisplayName()))));
    }
}
