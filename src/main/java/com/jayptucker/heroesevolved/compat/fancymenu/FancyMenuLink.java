package com.jayptucker.heroesevolved.compat.fancymenu;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

/**
 * The one place that speaks to FancyMenu (Keksuccino), the menu-customization mod many modpacks ship with a main menu of
 * their own. Our title screen is part of the mod (the eclipse, its reveal and music, the arranged buttons), and a second
 * custom menu over it broke both, so ours wins (Trello, December 2026):
 * <ul>
 *   <li>FancyMenu is asked, through the blacklist hook it offers other mods, to leave {@link TitleScreen} alone: no
 *   layout, background or editor on it.</li>
 *   <li>A FancyMenu custom GUI set to replace the title screen is turned back into the title screen as it opens.</li>
 *   <li>The Minecraft logo and splash, which FancyMenu adds back to every title screen as widgets of its own (whatever
 *   its settings), are taken off again; its branding and Realms widgets stay, since they stand in for vanilla's.</li>
 * </ul>
 * FancyMenu is optional and not on our classpath, so it is reached by name; every call is guarded, and if FancyMenu
 * changes, this logs once and stops (the title screen then looks as it would without this class).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FancyMenuLink {
    private static final String CUSTOMIZATION = "de.keksuccino.fancymenu.customization.ScreenCustomization";
    private static final String CUSTOM_GUI = "de.keksuccino.fancymenu.customization.customgui.CustomGuiBaseScreen";
    /** The labels of the widgets FancyMenu adds to the title screen in place of vanilla's logo and splash. */
    public static final Set<String> VANILLA_ART = Set.of("fancymenu.widgetified_screens.title_screen.logo",
            "fancymenu.widgetified_screens.title_screen.splash");
    private static Boolean present;
    private static boolean asked, broken;

    private FancyMenuLink() {
    }

    /** Whether FancyMenu is installed. */
    public static boolean present() {
        if (present == null) present = ModList.get() != null && ModList.get().isLoaded("fancymenu");
        return present;
    }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("FancyMenu link failed ({}); FancyMenu may customize the title screen", what, t);
        broken = true;
    }

    /** Asks FancyMenu, once, to leave the title screen alone. */
    static void keepTitleScreen() {
        if (asked || broken || !present()) return;
        asked = true;
        try {
            Class<?> customization = Class.forName(CUSTOMIZATION);
            Class<?> rule = Class.forName(CUSTOMIZATION + "$ScreenBlacklistRule");
            String title = TitleScreen.class.getName();
            Object ours = Proxy.newProxyInstance(rule.getClassLoader(), new Class<?>[]{rule}, (self, method, args) ->
                    switch (method.getName()) {
                        case "isScreenBlacklisted" -> args != null && args.length == 1 && title.equals(args[0]);
                        case "equals" -> self == args[0];
                        case "hashCode" -> System.identityHashCode(self);
                        case "toString" -> "Heroes Evolved keeps its title screen";
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
            customization.getMethod("addScreenBlacklistRule", rule).invoke(null, ours);
            HeroesEvolved.LOGGER.info("FancyMenu will leave the Heroes Evolved title screen alone");
        } catch (Throwable t) {
            fail("blacklist the title screen", t);
        }
    }

    /** Whether FancyMenu would customize this screen (false without FancyMenu); for checks. */
    public static boolean customizes(Screen screen) {
        if (broken || !present()) return false;
        try {
            return (Boolean) Class.forName(CUSTOMIZATION).getMethod("isCustomizationEnabledForScreen", Screen.class).invoke(null, screen);
        } catch (Throwable t) {
            fail("ask about a screen", t);
            return false;
        }
    }

    /** Whether a widget is FancyMenu's stand-in for the vanilla logo or splash. */
    public static boolean vanillaArt(GuiEventListener child) {
        return child instanceof AbstractWidget widget && widget.getMessage().getContents() instanceof TranslatableContents key
                && VANILLA_ART.contains(key.getKey());
    }

    private static boolean customGui(Screen screen) {
        for (Class<?> c = screen.getClass(); c != null; c = c.getSuperclass())
            if (c.getName().equals(CUSTOM_GUI)) return true;
        return false;
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (!present()) return;
        keepTitleScreen();
        Screen next = event.getNewScreen();
        if (broken || next == null || !customGui(next)) return;
        try {
            Object replaced = next.getClass().getMethod("getOverriddenScreen").invoke(next);
            if (replaced instanceof TitleScreen title) event.setNewScreen(title);
        } catch (Throwable t) {
            fail("restore the title screen", t);
        }
    }

    @SubscribeEvent
    public static void initialized(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen) || !present()) return;
        for (GuiEventListener child : List.copyOf(event.getListenersList()))
            if (vanillaArt(child)) event.removeListener(child);
    }
}
