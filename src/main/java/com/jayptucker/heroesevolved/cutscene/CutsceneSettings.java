package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Which cutscenes this server plays: the admin console's "Cutscenes: on or off" row ({@code AdminEvents.CUTSCENES}) and
 * {@code /heroesevolved cutscene on|off}. Each change is written to the common config file at once. A scene switched off
 * still does what it does to the story ({@link Cutscene#off}); the console can still play it for someone.
 */
public final class CutsceneSettings {
    /** Whether a change is written to the config file. Off only in a game test (see TimeFieldSettings.writes). */
    static boolean writes = true;

    private CutsceneSettings() {}

    private static ModConfigSpec.BooleanValue value(Cutscene c) { return HeroesEvolvedConfig.COMMON.cutscenes.get(c); }

    /** Whether the server plays {@code c} when the story comes to it. */
    public static boolean on(Cutscene c) { return value(c).get(); }

    public static boolean changed() {
        for (Cutscene c : Cutscene.values()) if (!on(c)) return true;
        return false;
    }

    public static String describe() {
        List<String> off = new ArrayList<>();
        for (Cutscene c : Cutscene.values()) if (!on(c)) off.add(c.title + " (" + c.off + ")");
        return off.isEmpty() ? "Every cutscene plays when the story comes to it. One switched off is skipped for everyone, and what it does to the story still happens."
                : "Skipped for everyone: " + String.join("; ", off) + ". What they do to the story still happens.";
    }

    /** One button for each scene, in {@link Cutscene}'s order. */
    public static List<String> buttons() {
        List<String> out = new ArrayList<>();
        for (Cutscene c : Cutscene.values()) out.add(c.title + (on(c) ? ": on" : ": off"));
        return out;
    }

    public static String press(int button) {
        if (button < 0 || button >= Cutscene.values().length) return "Unknown cutscene.";
        Cutscene c = Cutscene.values()[button];
        return set(c, !on(c));
    }

    public static String set(Cutscene c, boolean on) {
        if (on(c) == on) return c.title + " is already " + (on ? "on." : "off.");
        save(c, on);
        return on ? c.title + " is on: it plays when the story comes to it." : c.title + " is off. Instead: " + c.off + ".";
    }

    public static String defaults() {
        if (!changed()) return "Every cutscene is already on.";
        for (Cutscene c : Cutscene.values()) if (!on(c)) save(c, true);
        return "Every cutscene is on again.";
    }

    private static void save(Cutscene c, boolean on) {
        value(c).set(on);
        if (writes) try {
            value(c).save();
        } catch (RuntimeException error) {
            HeroesEvolved.LOGGER.warn("Couldn't write a cutscene's switch to the config file: {}", error.toString());
        }
    }
}
