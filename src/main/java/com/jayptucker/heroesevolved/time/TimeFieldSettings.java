package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.time.TimeFlow.Catches;
import com.jayptucker.heroesevolved.time.TimeFlow.Reach;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Time fields' server settings changed in game: how far a field reaches (an area or the whole server), how big
 * Between Seconds, Still World and Perception are, and which players they catch. The admin console's "Time field
 * settings" row and {@code /heroesevolved timefields reach|radius|perception|catches|defaults} both come here; each
 * change is written to the common config file at once, so it outlasts a restart.
 * <p>
 * Between Seconds and Still World read their size live, so a running one grows or shrinks with the setting; a running
 * Perception keeps the size it began with.
 */
public final class TimeFieldSettings {
    /** The sizes the console steps through, in blocks across the ground (the config allows 8 to 256). */
    public static final int[] SIZES = {16, 32, 64, 96, 128, 160, 192, 224, 256};

    /**
     * Whether a change is written to the config file. Off only in a game test: NeoForge reloads a saved file a moment
     * later, which would put the saved values over the test server's own while other tests run.
     */
    static boolean writes = true;

    private TimeFieldSettings() {}

    private static ModConfigSpec.EnumValue<Reach> reachValue() { return HeroesEvolvedConfig.COMMON.timeFieldReach; }
    private static ModConfigSpec.DoubleValue radiusValue() { return HeroesEvolvedConfig.COMMON.timeFieldRadius; }
    private static ModConfigSpec.DoubleValue perceptionValue() { return HeroesEvolvedConfig.COMMON.timeFieldPerceptionRadius; }
    private static ModConfigSpec.EnumValue<Catches> catchesValue() { return HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers; }

    /** Whether any setting differs from the mod's own defaults. */
    public static boolean changed() {
        return reachValue().get() != reachValue().getDefault() || radiusValue().get() != (double) radiusValue().getDefault()
                || perceptionValue().get() != (double) perceptionValue().getDefault() || catchesValue().get() != catchesValue().getDefault();
    }

    /** The settings in a line, for the console's status and the commands. */
    public static String describe() {
        return "Reach: " + (TimeFlow.serverWide() ? "whole server" : "an area round where each field began")
                + ". Between Seconds and Still World: " + Math.round(TimeFlow.radius()) + " blocks. Perception: "
                + Math.round(TimeFlow.perceptionRadius()) + " blocks" + (TimeFlow.serverWide() ? " (unused while server-wide)" : "")
                + ". Catches players: " + label(catchesValue().get()) + ".";
    }

    /** The console's buttons, each saying what it is now and what a click makes it. */
    public static List<String> buttons() {
        int radius = (int) Math.round(TimeFlow.radius()), perception = (int) Math.round(TimeFlow.perceptionRadius());
        Catches now = catchesValue().get();
        return List.of(
                TimeFlow.serverWide() ? "Reach: whole server > area" : "Reach: area > whole server",
                step("Fields", radius, -1), step("Fields", radius, 1),
                step("Perception", perception, -1), step("Perception", perception, 1),
                "Catches: " + label(now) + " > " + label(next(now)));
    }

    private static String step(String name, int now, int direction) {
        int to = stepped(now, direction);
        return to == now ? name + ": " + now + " (" + (direction < 0 ? "smallest" : "largest") + ")" : name + ": " + now + " > " + to;
    }

    /** One of the console's buttons, by its place in {@link #buttons}. */
    public static String press(int button) {
        return switch (button) {
            case 0 -> reach(TimeFlow.serverWide() ? Reach.AREA : Reach.SERVER);
            case 1, 2 -> radius(stepped((int) Math.round(TimeFlow.radius()), button == 1 ? -1 : 1));
            case 3, 4 -> perception(stepped((int) Math.round(TimeFlow.perceptionRadius()), button == 3 ? -1 : 1));
            case 5 -> catches(next(catchesValue().get()));
            default -> "Unknown setting.";
        };
    }

    /** The next size in {@link #SIZES} from {@code now}, smaller or larger; {@code now} itself at either end. */
    static int stepped(int now, int direction) {
        if (direction < 0) {
            for (int i = SIZES.length - 1; i >= 0; i--) if (SIZES[i] < now) return SIZES[i];
        } else {
            for (int size : SIZES) if (size > now) return size;
        }
        return now;
    }

    public static String reach(Reach reach) {
        if (reachValue().get() == reach) return "Time fields already reach " + (reach == Reach.SERVER ? "the whole server." : "an area.");
        save(reachValue(), reach);
        return reach == Reach.SERVER ? "Time fields now reach the whole server, every world. Running fields too."
                : "Time fields now reach an area of " + Math.round(TimeFlow.radius()) + " blocks round where each began. Running fields too.";
    }

    public static String radius(double blocks) {
        double size = Math.clamp(blocks, 8, 256);
        if (size == TimeFlow.radius()) return "Between Seconds and Still World are already " + Math.round(size) + " blocks.";
        save(radiusValue(), size);
        return "Between Seconds and Still World now reach " + Math.round(size) + " blocks, running ones too"
                + (TimeFlow.serverWide() ? " (once the reach is set back to an area)." : ".");
    }

    public static String perception(double blocks) {
        double size = Math.clamp(blocks, 8, 256);
        if (size == TimeFlow.perceptionRadius()) return "Perception is already " + Math.round(size) + " blocks.";
        save(perceptionValue(), size);
        return "A speedster's Perception now reaches " + Math.round(size) + " blocks from its next use"
                + (TimeFlow.serverWide() ? " (once the reach is set back to an area)." : ".");
    }

    public static String catches(Catches rule) {
        if (catchesValue().get() == rule) return "Time fields already catch: " + label(rule) + ".";
        save(catchesValue(), rule);
        return "Time fields now catch " + switch (rule) {
            case ALWAYS -> "every other player in them.";
            case PVP -> "only players their caster could hurt; allies, and everyone while PvP is off, move freely.";
            case NEVER -> "no other player; only creatures and things.";
        };
    }

    /** Every setting back to the mod's own: an area of 128 blocks, Perception 128, every player caught. */
    public static String defaults() {
        if (!changed()) return "Time field settings are already the defaults.";
        save(reachValue(), reachValue().getDefault());
        save(radiusValue(), radiusValue().getDefault());
        save(perceptionValue(), perceptionValue().getDefault());
        save(catchesValue(), catchesValue().getDefault());
        return "Time field settings are back to the defaults. " + describe();
    }

    private static String label(Catches rule) {
        return switch (rule) {
            case ALWAYS -> "Everyone";
            case PVP -> "PvP only";
            case NEVER -> "No players";
        };
    }

    private static Catches next(Catches rule) { return Catches.values()[(rule.ordinal() + 1) % Catches.values().length]; }

    /** Sets a value, writes the config file, and has the place question gather the fields again. */
    private static <T> void save(ModConfigSpec.ConfigValue<T> value, T to) {
        value.set(to);
        if (writes) try {
            value.save();
        } catch (RuntimeException error) {
            // A config that isn't loaded from a file (some test setups) still takes the value for this run.
            HeroesEvolved.LOGGER.warn("Couldn't write the time field setting to the config file: {}", error.toString());
        }
        TimeFlow.regather();
        com.jayptucker.heroesevolved.ability.ConfiguredText.sendAll();
    }
}
