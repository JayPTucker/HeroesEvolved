package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.admin.AdminLayout.Act;
import com.jayptucker.heroesevolved.admin.AdminLayout.Found;
import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Page;
import com.jayptucker.heroesevolved.admin.AdminLayout.Scene;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.admin.AdminLayout.Spot;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.events.WorldEventSettings;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The admin menu's one list ({@link AdminLayout}): everything the server offers has a place in it. A row added to
 * {@link AdminEvents}, a button added to a row, or a new {@link Cutscene} fails here until it is given one.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AdminLayoutGameTests {
    private static Map<String, EventEntry> rows(GameTestHelper h) {
        Map<String, EventEntry> rows = new LinkedHashMap<>();
        for (EventEntry e : AdminEvents.describe(h.getLevel().getServer(), null)) rows.put(e.id(), e);
        return rows;
    }
    private static AdminLayout.Rows names(Map<String, EventEntry> rows) {
        return new AdminLayout.Rows() {
            @Override public String title(String row) { return rows.containsKey(row) ? rows.get(row).title() : null; }
            @Override public List<String> buttons(String row) { return rows.containsKey(row) ? rows.get(row).starts() : List.of(); }
        };
    }

    @GameTest(template = "rewind_empty", batch = "admin.layout")
    public static void everyRowAndEveryButtonHasAPlace(GameTestHelper h) {
        Map<String, EventEntry> rows = rows(h);
        Map<String, Set<Integer>> reached = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Spot spot : AdminLayout.spots()) {
            var place = spot.place();
            h.assertTrue(ids.add(place.id()), "Two places called " + place.id());
            if (place.row().isEmpty()) { h.assertTrue(!place.title().isEmpty(), place.id() + " has no row, so it needs a title"); continue; }
            EventEntry row = rows.get(place.row());
            h.assertTrue(row != null, place.id() + " is for a row the server doesn't have: " + place.row());
            for (int i : place.buttons(row.starts().size())) {
                h.assertTrue(i >= 0 && i < row.starts().size(), place.id() + " asks for button " + i + " of " + place.row() + ", which has " + row.starts().size());
                reached.computeIfAbsent(place.row(), k -> new HashSet<>()).add(i);
            }
            reached.computeIfAbsent(place.row(), k -> new HashSet<>());
        }
        for (Side side : Side.values()) for (Line line : AdminLayout.lines(side)) for (Scene scene : line.scenes()) {
            EventEntry row = rows.get(scene.row());
            h.assertTrue(row != null && scene.start() >= 0 && scene.start() < row.starts().size(), "▶ " + scene.title() + " has a button of " + scene.row());
            reached.computeIfAbsent(scene.row(), k -> new HashSet<>()).add(scene.start());
        }
        AdminLayout.DRAWN.forEach((row, buttons) -> reached.get(row).addAll(buttons));
        for (EventEntry row : rows.values()) {
            h.assertTrue(reached.containsKey(row.id()), "The row " + row.id() + " (" + row.title() + ") has no place in the admin menu: give it one in AdminLayout");
            for (int i = 0; i < row.starts().size(); i++)
                h.assertTrue(reached.get(row.id()).contains(i), "\"" + row.starts().get(i) + "\", button " + i + " of " + row.id() + ", has no place in the admin menu: give it one in AdminLayout");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.layout")
    public static void theStoryIsInOrderWithEveryCutsceneInIt(GameTestHelper h) {
        Map<String, EventEntry> rows = rows(h);
        Map<Cutscene, String> where = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Side side : Side.values()) {
            int next = 1;
            for (Line line : AdminLayout.lines(side)) {
                h.assertTrue(ids.add(line.id()) && line.id().length() <= 64, "One line called " + line.id());
                if (line.number() > 0) h.assertTrue(line.number() == next++, line.title() + " is number " + line.number());
                // (The crossing is no step of the chapter, and can be fallen through again.)
                h.assertTrue(line.goes() == (line.number() > 0 || line.id().equals("crossing")), "A step of the story can be gone to, and only a step: " + line.title());
                h.assertTrue(line.goes() != line.stops().isEmpty() && (line.stops().isEmpty() || line.stops().getFirst().id().isEmpty()), "It begins somewhere: " + line.title());
                h.assertTrue(line.stops().stream().map(AdminLayout.Stop::id).distinct().count() == line.stops().size() && line.stops().stream().noneMatch(s -> s.title().isEmpty() || s.tip().isEmpty()), "Each place to start " + line.title() + " from is one of its own");
                for (Scene scene : line.scenes()) if (scene.cutscene() != null) {
                    h.assertTrue(where.put(scene.cutscene(), line.id()) == null, scene.title() + " is in the story twice");
                    h.assertTrue(rows.get(AdminEvents.SHOW).starts().get(scene.index()).equals(scene.cutscene().title) && rows.get(AdminEvents.CUTSCENES).starts().get(scene.index()).startsWith(scene.cutscene().title),
                            "Show and the switch of " + scene.title() + " are its own");
                }
            }
            h.assertTrue(next == (side == Side.OLD ? 16 : 22), "As the plan has it: " + (next - 1) + " steps in the " + side.brief);
        }
        for (Cutscene c : Cutscene.values()) h.assertTrue(where.containsKey(c), c.title + " has no place in the story: give it a Scene in AdminLayout");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.layout")
    public static void theSearchFindsThingsInBothWorlds(GameTestHelper h) {
        var names = names(rows(h));
        for (Cutscene c : Cutscene.values())
            h.assertTrue(AdminLayout.find(c.title, Side.OLD, names).stream().anyMatch(f -> f.title().endsWith(c.title) && f.page() == Page.STORY), "Finds " + c.title);
        List<Found> eclipse = AdminLayout.find("eclipse", Side.OLD, names);
        h.assertTrue(eclipse.stream().anyMatch(f -> f.side() == Side.NEW) && eclipse.getFirst().side() == Side.OLD, "Both worlds, this one first: " + eclipse);
        h.assertTrue(AdminLayout.find("NAVIGATOR", Side.OLD, names).stream().anyMatch(f -> f.side() == Side.NEW && f.page() == Page.FIGHTS && !f.place().isEmpty()), "The Navigator, from the old world, whatever the letters");
        h.assertTrue(AdminLayout.find("cancel all events", Side.NEW, names).stream().anyMatch(f -> f.page() == Page.SERVER && f.side() == Side.NEW), "A button by its name");
        h.assertTrue(AdminLayout.find("god mode", Side.OLD, names).stream().anyMatch(f -> f.page() == Page.PLAYER && f.part() == AdminLayout.Part.TRAVEL), "What the Player page draws by itself");
        h.assertTrue(AdminLayout.find("  ", Side.OLD, names).isEmpty() && AdminLayout.find("zebra crossing", Side.OLD, names).isEmpty(), "Nothing for nothing");
        h.assertTrue(AdminLayout.find("heavyweight", Side.NEW, names).stream().anyMatch(f -> f.place().equals("houses")), "A row by its own name, where the menu calls it something shorter");
        // Two words needn't be side by side.
        h.assertTrue(AdminLayout.find("sword duel", Side.OLD, names).stream().anyMatch(f -> f.line().equals("duel")), "The duel for Hiro's sword");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.layout")
    public static void whatCantBeUndoneAsksFirst(GameTestHelper h) {
        for (Action a : List.of(Action.REMOVE_POWER, Action.RESET_PROGRESS, Action.RESET_LOADOUT, Action.CANCEL_ALL_EVENTS, Action.RESET_RELICS, Action.NEW_POWER_CLEAR_ALL))
            h.assertTrue(AdminLayout.warning(a, "", 0, "Jo") != null, a + " asks first");
        for (Action a : List.of(Action.FULL_HEAL, Action.ADD_MASTERY, Action.TELEPORT_TO, Action.GIVE_RADIO, Action.REFRESH))
            h.assertTrue(AdminLayout.warning(a, "", 0, "Jo") == null, a + " simply does it");
        h.assertTrue(AdminLayout.warning(Action.EVENT_CANCEL, "dragon", 0, "Jo").contains("win") && AdminLayout.warning(Action.EVENT_CANCEL, "company", 0, "Jo") == null, "A cancel that forgets a win asks; one that stops a run doesn't");
        h.assertTrue(AdminLayout.warning(Action.EVENT_START, "newworld", 0, "Jo").startsWith("Jo ") && AdminLayout.warning(Action.EVENT_START, "newworld", 2, "Jo") == null, "Crossing asks, and names who; visiting doesn't");
        // Every button that is warned about is one that exists, and is the one the words are about.
        Map<String, EventEntry> rows = rows(h);
        Map<String, String> meant = Map.ofEntries(Map.entry("hole 7", "eat"), Map.entry("towns 0", "merge"), Map.entry("population 4", "town"), Map.entry("mayor 5", "statue"), Map.entry("sylarstalk 2", "forget"),
                Map.entry("sylardrain 2", "forget"), Map.entry("wayback 2", "reset"), Map.entry("peter 1", "reset"), Map.entry("claire 4", "reset"), Map.entry("reborn 2", "start"), Map.entry("meridian 4", "minute"), Map.entry("newpowers 2", "forget"));
        meant.forEach((button, word) -> {
            String row = button.split(" ")[0];
            int i = Integer.parseInt(button.split(" ")[1]);
            String label = rows.get(row).starts().get(i);
            h.assertTrue(AdminLayout.warning(Action.EVENT_START, row, i, "Jo") != null, button + " asks first");
            h.assertTrue(label.toLowerCase(java.util.Locale.ROOT).contains(word), "Button " + button + " is still the one meant: " + label);
        });
        // The names of the ways to stop things are for rows there are, and forgetting is never behind a plain "Cancel event".
        for (String row : AdminLayout.cancels()) h.assertTrue(rows.containsKey(row) && !AdminEvents.setting(row) && !AdminEvents.tool(row), "A name for stopping " + row + ", which can't be");
        for (EventEntry row : rows.values()) if (!AdminEvents.setting(row.id()) && AdminLayout.warning(Action.EVENT_CANCEL, row.id(), 0, "Jo") != null)
            h.assertTrue(AdminLayout.cancel(row.id()) != null, "Stopping " + row.id() + " asks first, so its button says what it does");
        // A row's words are written with "cancel"; where the button has a name of its own they must say that name.
        for (String row : AdminLayout.cancels()) for (String words : List.of(rows.get(row).scope(), rows.get(row).status())) {
            String says = AdminLayout.says(words, row);
            h.assertTrue(!says.toLowerCase(java.util.Locale.ROOT).matches("(?s).*\\bcancel\\b.*"), row + " speaks of a button it hasn't got: " + says);
        }
        h.assertValueEqual(AdminLayout.says("Near Jo / cancel: all fighters", "sylar"), "Near Jo / Close the Collection: all fighters", "A scope with the button's name");
        h.assertValueEqual(AdminLayout.says("None. Cancel sends him off.", "peter"), "None. \"Send him home\" sends him off.", "A sentence with the button's name");
        for (Spot spot : AdminLayout.spots()) for (Act act : spot.place().acts()) h.assertTrue(!act.tip().isEmpty(), act.label() + " says what it does");
        h.succeed();
    }

    /** An event's own switch, shown on its row too, is the right one of the row of switches. */
    @GameTest(template = "rewind_empty", batch = "admin.layout")
    public static void anEventsOwnSwitchIsFoundOnItsRow(GameTestHelper h) {
        Map<String, WorldEvent> of = Map.of("eclipse", WorldEvent.ECLIPSE, "company", WorldEvent.COMPANY, "sylardrain", WorldEvent.SYLAR, "raid", WorldEvent.GIFTED_RAIDERS);
        of.forEach((row, event) -> {
            List<Integer> at = WorldEventSettings.buttons(row, false);
            h.assertTrue(at.size() == 1 && WorldEventSettings.buttons(false).get(at.getFirst()).startsWith(event.title + ":"), row + " is switched by " + event.title + ": " + at);
        });
        h.assertTrue(WorldEventSettings.buttons("eclipse", true).isEmpty() && WorldEventSettings.buttons(WorldEventSettings.NEW_ECLIPSE, false).isEmpty(), "Each world's Eclipse has its own world's switch");
        h.assertTrue(WorldEventSettings.buttons(true).get(WorldEventSettings.buttons(WorldEventSettings.NEW_ECLIPSE, true).getFirst()).startsWith(WorldEvent.ECLIPSE.title + ":"), "and the new one has one");
        h.assertTrue(WorldEventSettings.buttons("nights", true).size() == 2 && WorldEventSettings.buttons("nights", false).isEmpty(), "The nights are two switches, in the new world only");
        h.assertTrue(WorldEventSettings.buttons("company", true).isEmpty(), "What never happens in a world has no switch there");
        h.assertTrue(WorldEventSettings.buttons("hole", false).isEmpty(), "Nor has what isn't an event");
        h.succeed();
    }
}
