package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The switches of {@link WorldEvent}, changed in game: the admin console's "Events: old world" and "Events: new world"
 * rows ({@code AdminEvents.EVENTS_OLD}, {@code EVENTS_NEW}) and {@code /heroesevolved events}. Each change is written to
 * the common config file at once, so it outlasts a restart.
 * <ul>
 *     <li>{@code events}: every switch, in both worlds.</li>
 *     <li>{@code events old_world|new_world all off|on}, {@code ... <event> off|on}, {@code ... defaults}: change them.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WorldEventSettings {
    /** Whether a change is written to the config file. Off only in a game test (see TimeFieldSettings.writes). */
    static boolean writes = true;

    /** The console's rows for single events, and the switch each one answers to. */
    private static final Map<String, WorldEvent> ROWS = Map.ofEntries(
            Map.entry("eclipse", WorldEvent.ECLIPSE), Map.entry("blackout", WorldEvent.BLACKOUT),
            Map.entry("meltdown", WorldEvent.MELTDOWN), Map.entry("gifts", WorldEvent.AWAKENING),
            Map.entry("overload", WorldEvent.AWAKENING), Map.entry("starfall", WorldEvent.STARFALL),
            Map.entry("meteors", WorldEvent.STARFALL), Map.entry("company", WorldEvent.COMPANY),
            Map.entry("capture", WorldEvent.COMPANY), Map.entry("travellers", WorldEvent.TRAVELLERS),
            Map.entry("foretold", WorldEvent.PAINTINGS), Map.entry("sylarstalk", WorldEvent.SYLAR),
            Map.entry("sylarultimatum", WorldEvent.SYLAR), Map.entry("sylardrain", WorldEvent.SYLAR));

    /** Rows whose events have a switch but no word in front of their status ({@link #marked}). */
    private static final Map<String, List<WorldEvent>> ALSO = Map.of(
            "raid", List.of(WorldEvent.GIFTED_RAIDERS), "nights", List.of(WorldEvent.NIGHTS, WorldEvent.FALLEN_LIGHT));

    private WorldEventSettings() {}

    /** Which of {@link #buttons}'s are {@code row}'s own switches in that world: the admin menu shows them on the row too. */
    public static List<Integer> buttons(String row, boolean inNewWorld) {
        List<WorldEvent> its = NEW_ECLIPSE.equals(row) ? inNewWorld ? List.of(WorldEvent.ECLIPSE) : List.of()
                : inNewWorld && row.equals("eclipse") ? List.of() : ROWS.containsKey(row) ? List.of(ROWS.get(row)) : ALSO.getOrDefault(row, List.of());
        List<WorldEvent> all = switches(inNewWorld);
        return its.stream().map(all::indexOf).filter(i -> i >= 0).toList();
    }

    private static String world(boolean inNewWorld) { return inNewWorld ? "the new world" : "the old world"; }

    /** The events with a switch in that world, in the order of their buttons. */
    public static List<WorldEvent> switches(boolean inNewWorld) {
        return Arrays.stream(WorldEvent.values()).filter(e -> e.setting(inNewWorld) != null).toList();
    }

    public static boolean changed(boolean inNewWorld) {
        return switches(inNewWorld).stream().map(e -> e.setting(inNewWorld)).anyMatch(s -> !s.get().equals(s.getDefault()));
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** One button for each event, then one that switches them all off. */
    public static List<String> buttons(boolean inNewWorld) {
        List<String> out = new ArrayList<>();
        for (WorldEvent e : switches(inNewWorld)) out.add(e.title + (e.setting(inNewWorld).get() ? ": on > off" : ": off > on"));
        out.add("Turn all off");
        return out;
    }

    public static String press(boolean inNewWorld, int button) {
        List<WorldEvent> switches = switches(inNewWorld);
        if (button == switches.size()) return all(inNewWorld, false);
        if (button < 0 || button > switches.size()) return "Unknown setting.";
        WorldEvent e = switches.get(button);
        return set(e, inNewWorld, !e.setting(inNewWorld).get());
    }

    /** The console's status for a row: what is on, what is off, and what a switch does. */
    public static String status(boolean inNewWorld) {
        String never = Arrays.stream(WorldEvent.values()).filter(e -> e.setting(inNewWorld) == null).map(e -> e.title).collect(Collectors.joining(", "));
        return describe(inNewWorld) + (never.isEmpty() ? "" : " Never happen there, so no switch: " + never + ".")
                + " An event that is off never starts by itself. What is already under way runs on until its own row cancels it.";
    }

    /** The switches of one world in a line. */
    public static String describe(boolean inNewWorld) {
        return (inNewWorld ? "New world" : "Old world") + ". On: " + names(inNewWorld, true) + ". Off: " + names(inNewWorld, false) + ".";
    }

    private static String names(boolean inNewWorld, boolean on) {
        String names = switches(inNewWorld).stream().filter(e -> e.setting(inNewWorld).get() == on).map(e -> e.title).collect(Collectors.joining(", "));
        return names.isEmpty() ? "none" : names;
    }

    /** The console's row for the new world's own Eclipse, the one event with a row for each world. */
    public static final String NEW_ECLIPSE = "new_eclipse";

    /** {@code row} with a word in front of its status when its event is switched off in its world. */
    public static EventEntry marked(MinecraftServer server, EventEntry row) {
        boolean fresh = NEW_ECLIPSE.equals(row.id());
        WorldEvent event = fresh ? WorldEvent.ECLIPSE : ROWS.get(row.id());
        if (event == null || event.setting(fresh) == null || event.setting(fresh).get()) return row;
        return new EventEntry(row.id(), row.title(), row.story(), row.scope(),
                "SWITCHED OFF: it never starts by itself in " + world(fresh) + ". " + row.status(), row.active(), row.canStart(), row.starts());
    }

    // ------------------------------------------------------------------
    // Changing them
    // ------------------------------------------------------------------

    public static String set(WorldEvent event, boolean inNewWorld, boolean on) {
        BooleanValue setting = event.setting(inNewWorld);
        if (setting == null) return event.title + ": never happens in " + world(inNewWorld) + ", so there is nothing to switch.";
        if (setting.get() == on) return event.title + ": already " + (on ? "on" : "off") + " in " + world(inNewWorld) + ".";
        save(setting, on);
        return event.title + ": now " + (on ? "on in " + world(inNewWorld) + " (" + event.what + ")."
                : "off in " + world(inNewWorld) + ". Nothing new starts by itself; anything already under way runs on until its own row cancels it.");
    }

    /** Switches every event of one world on or off. */
    public static String all(boolean inNewWorld, boolean on) {
        int n = 0;
        for (WorldEvent e : switches(inNewWorld)) if (e.setting(inNewWorld).get() != on) { save(e.setting(inNewWorld), on); n++; }
        return n == 0 ? "Every event is already " + (on ? "on" : "off") + " in " + world(inNewWorld) + "."
                : "Switched " + n + " event(s) " + (on ? "on" : "off") + " in " + world(inNewWorld) + "."
                + (on ? "" : " Nothing new starts by itself; anything already under way runs on until its own row cancels it.");
    }

    public static String defaults(boolean inNewWorld) {
        if (!changed(inNewWorld)) return "The events of " + world(inNewWorld) + " are already at the defaults.";
        for (WorldEvent e : switches(inNewWorld)) save(e.setting(inNewWorld), e.setting(inNewWorld).getDefault());
        return "Back to the defaults. " + describe(inNewWorld);
    }

    private static void save(BooleanValue setting, boolean to) {
        if (setting.get() == to) return;
        setting.set(to);
        if (writes) try {
            setting.save();
        } catch (RuntimeException error) {
            HeroesEvolved.LOGGER.warn("Couldn't write the world event setting to the config file: {}", error.toString());
        }
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("events")
                        .executes(c -> reply(c.getSource(), describe(false) + " " + describe(true)))
                        .then(world("old_world", false))
                        .then(world("new_world", true))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> world(String name, boolean inNewWorld) {
        var world = Commands.literal(name).executes(c -> reply(c.getSource(), describe(inNewWorld)))
                .then(Commands.literal("defaults").executes(c -> reply(c.getSource(), defaults(inNewWorld))))
                .then(Commands.literal("all")
                        .then(Commands.literal("on").executes(c -> reply(c.getSource(), all(inNewWorld, true))))
                        .then(Commands.literal("off").executes(c -> reply(c.getSource(), all(inNewWorld, false)))));
        for (WorldEvent e : WorldEvent.values())
            if (inNewWorld ? e.reachesNewWorld : !e.onlyNewWorld)
                world.then(Commands.literal(e.id)
                        .then(Commands.literal("on").executes(c -> reply(c.getSource(), set(e, inNewWorld, true))))
                        .then(Commands.literal("off").executes(c -> reply(c.getSource(), set(e, inNewWorld, false)))));
        return world;
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
