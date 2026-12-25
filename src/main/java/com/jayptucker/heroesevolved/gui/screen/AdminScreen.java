package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.admin.AdminLayout;
import com.jayptucker.heroesevolved.admin.AdminLayout.Act;
import com.jayptucker.heroesevolved.admin.AdminLayout.Chapter;
import com.jayptucker.heroesevolved.admin.AdminLayout.Found;
import com.jayptucker.heroesevolved.admin.AdminLayout.Group;
import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Page;
import com.jayptucker.heroesevolved.admin.AdminLayout.Part;
import com.jayptucker.heroesevolved.admin.AdminLayout.Place;
import com.jayptucker.heroesevolved.admin.AdminLayout.Scene;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.events.WorldEventSettings;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Mark;
import com.jayptucker.heroesevolved.network.AdminStatePayload.PlayerEntry;
import com.jayptucker.heroesevolved.network.ClientAdminState;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The admin menu: a switch between the two worlds at the top, a search over both, the players on the left, and seven pages.
 * What is on which page, and the story's order, is {@link AdminLayout}'s; how things stand is the server's
 * ({@link AdminStatePayload}, sent again every two seconds); this only draws them. A button that can't be undone asks
 * first, and only such a button is red ({@link AdminLayout#warning}); one that stops something is gold.
 */
public final class AdminScreen extends Screen {
    private static final int BG = 0xFF11171E, PANEL = 0xFF19222C, RULE = 0xFF303E4C;
    private static final int TEXT = 0xFFE5EDF4, MUTED = 0xFF99ADBE, GOLD = 0xFFF2C66D;
    private static final int TEAL = 0xFF68D8C5, RED = 0xFFEF8A87;
    /** The scroll of the search's answers, after the pages'. */
    private static final int ANSWERS = Page.values().length;

    // Where the menu is: kept from one opening to the next, but for the world and the story's line, which follow the player.
    private static Side side = Side.OLD;
    private static Page page = Page.PLAYER;
    private static UUID selectedPlayer;
    /** What is open on each page with a list (world and page, to a place's id), and which line of each world's story ("" none). */
    private static final Map<String, String> chosen = new HashMap<>();
    private static final Map<Side, String> opened = new EnumMap<>(Side.class);
    /** Something to scroll to as soon as it is drawn: "line:", "place:" or "part:" and its id. */
    private static String jump = "";
    /** Whether {@link #show} said where to open, which is then not where the player is. */
    private static boolean placed;

    private static int powerIndex, playerScroll;
    /** Who gets the selected player's power: an index into {@link #takers}. */
    private static int takerIndex;
    /** The skill tree reset: which tree (an index into {@link #resetScopes}), whether the class goes, and the confirm step. */
    private static int resetIndex;
    private static boolean resetClass, confirmingReset;
    private static UUID resetFor;
    /** The empath's copied set the Mimicry sets controls act on (an index into the player's sets). */
    private static int setIndex;
    /** The Journal objective the Objectives controls act on (an index into {@code Objectives.ALL}). */
    private static int objectiveIndex;
    /** The player search, sent with every refresh: the server lists offline players matching it. */
    private static String playerFilter = "";

    private final int[][] scroll = new int[Side.values().length][Page.values().length + 1];
    private final Map<String, Integer> listScroll = new HashMap<>();
    private String commandFilter = "", search = "", lastChosen = "";
    /** The line (and its stop) "Go to here" was pressed on, until the server says what that would do. */
    private String asked = "";
    private @Nullable Confirm confirm;
    private int confirmScroll, confirmHidden;
    private boolean arriving = true;
    private int left, top, panelWidth, panelHeight, sidebar, bodyTop, bodyBottom, pinned, maxScroll, refreshTicks;
    private String feedback = "Select a player. Each control says where it acts.";
    private static final String MORE = "… (point here)";

    private record Label(int x, int y, int width, String text, int colour) {}
    /** What scrolls with the page, and what stays where it is; and the rules down the side of what is open. */
    private final List<Label> labels = new ArrayList<>(), still = new ArrayList<>();
    private final List<int[]> bars = new ArrayList<>();
    /** How far down the page each thing one can jump to was drawn. */
    private final Map<String, Integer> anchors = new HashMap<>();

    /** A question in front of the menu. {@code does} null: only something to be told. */
    private record Confirm(String title, List<String> lines, List<Answer> answers) {
        Confirm(String title, List<String> lines, String yes, @Nullable Runnable does) { this(title, lines, does == null ? List.of() : List.of(new Answer(yes, does, yes + "."))); }
    }
    /** One answer to it, besides Back. */
    private record Answer(String text, Runnable does, String tip) {}
    /** One button of a {@link #grid}. */
    private record Cell(String text, Runnable pressed, boolean active, boolean lit, int colour, String tip) {}

    /** The rows' names, for the search and the headings. */
    private static final AdminLayout.Rows ROWS = new AdminLayout.Rows() {
        @Override public String title(String row) { var e = event(row); return e == null ? null : e.title(); }
        @Override public List<String> buttons(String row) { var e = event(row); return e == null ? List.of() : e.starts(); }
    };

    public AdminScreen() { super(Component.literal("Heroes Evolved | Admin")); }

    // ------------------------------------------------------------------
    // Opening it at something
    // ------------------------------------------------------------------

    public static void show(Side at, Page on) { side = at; page = on; jump = ""; placed = true; }
    /** At one part of the Player page. */
    public static void showPart(Side at, Part part) { show(at, Page.PLAYER); jump = "part:" + part.name(); }
    /** At a line of the story, open. */
    public static void showLine(String id) {
        for (Side s : Side.values()) if (AdminLayout.lines(s).stream().anyMatch(l -> l.id().equals(id))) {
            show(s, Page.STORY); opened.put(s, id); jump = "line:" + id;
        }
    }
    /** At a place, by its id in {@link AdminLayout}, whichever page it is on. */
    public static void showPlace(String id) {
        for (var spot : AdminLayout.spots()) if (spot.place().id().equals(id)) {
            show(spot.side(), spot.page());
            if (spot.line() != null) opened.put(side, spot.line().id());
            chosen.put(key(), id); jump = "place:" + id;
            return;
        }
    }
    private void go(Found f) {
        search = ""; side = f.side(); page = f.page();
        if (!f.line().isEmpty()) opened.put(side, f.line());
        if (!f.place().isEmpty()) chosen.put(key(), f.place());
        jump = !f.place().isEmpty() ? "place:" + f.place() : !f.line().isEmpty() ? "line:" + f.line() : f.part() != null ? "part:" + f.part().name() : "";
        rebuildWidgets();
    }
    private static String key() { return side + "/" + page; }
    private static boolean listed(Page p) { return p == Page.FIGHTS || p == Page.WORLD || p == Page.POWERS || p == Page.SERVER; }

    public void onStateUpdated() {
        var state = ClientAdminState.get();
        if (!state.feedback().isEmpty()) feedback = state.feedback();
        var ask = state.story().ask();
        if (!asked.isEmpty() && ask.line().equals(asked)) {
            goes(asked, ask);
            asked = ""; confirmScroll = 0;
        }
        rebuild();
    }

    /** What going to {@code id} would do, and the ways to do it. */
    private void goes(String id, AdminStatePayload.Ask ask) {
        int colon = id.indexOf(':');
        Line line = AdminLayout.line(colon < 0 ? id : id.substring(0, colon));
        AdminLayout.Stop stop = line == null || colon < 0 ? null : line.stop(id.substring(colon + 1));
        String title = (line == null ? id : line.title()) + (stop == null ? "" : ": " + stop.title());
        List<String> lines = new ArrayList<>();
        List<Answer> answers = new ArrayList<>();
        if (ask.stuck().isEmpty()) {
            lines.addAll(ask.people());
            answers.add(new Answer("Take " + who() + " there", () -> { send(Action.STORY_GO, id, 2); onClose(); }, "Everything above, for " + who() + ". The menu closes, and you are told how it goes."));
            if (ClientAdminState.get().players().stream().filter(PlayerEntry::online).count() > 1)
                answers.add(new Answer("Take everyone online", () -> { send(Action.STORY_GO, id, 3); onClose(); }, "Everything above, for everyone who is online. The story is put there for " + who() + ", and each of the others' own part of it for them."));
        } else lines.add(ask.stuck());
        if (!ask.changes().isEmpty()) {
            lines.add("");
            lines.add("THE STORY CHANGES");
            ask.changes().forEach(c -> lines.add("- " + c));
        }
        // (The story alone has no stops: it is put where the line begins.)
        if (ask.refused().isEmpty()) answers.add(new Answer("Only change the story", () -> send(Action.STORY_GO, id, 1), "Only what is under THE STORY CHANGES: nobody is taken anywhere, and nothing starts."));
        else if (ask.stuck().isEmpty() && ask.changes().isEmpty()) { lines.add(""); lines.add(ask.refused()); }
        else if (!ask.stuck().isEmpty() && !ask.refused().equals(ask.stuck())) lines.add(ask.refused());
        confirm = new Confirm(ask.stuck().isEmpty() ? "Go to \"" + title + "\"?" : "Can't go to \"" + title + "\"", lines, answers);
    }

    /** Drawn again, with what was being typed in or pressed still in hand. */
    private void rebuild() {
        EditBox typing = getFocused() instanceof EditBox box ? box : null;
        int cursor = typing == null ? 0 : typing.getCursorPosition();
        String focused = getFocused() instanceof AbstractWidget w ? w.getMessage().getString() : "";
        rebuildWidgets();
        if (focused.isEmpty()) return;
        for (var child : children()) {
            if (typing != null && child instanceof EditBox box && box.getMessage().getString().equals(focused)) { setFocused(box); box.setCursorPosition(cursor); box.setHighlightPos(cursor); return; }
            if (typing == null && child instanceof Button b && b.active && b.getMessage().getString().equals(focused)) { setFocused(b); return; }
        }
    }

    private int x() { return left + sidebar + 18; }
    private int w() { return panelWidth - sidebar - 30; }
    private int slot() { return search.isBlank() ? page.ordinal() : ANSWERS; }
    private int scrolled() { return scroll[side.ordinal()][slot()]; }
    private void scrollTo(int to) { scroll[side.ordinal()][slot()] = Math.clamp(to, 0, maxScroll); }
    private int bodyFrom() { return bodyTop + pinned; }
    private int y(int offset) { return bodyFrom() + offset - scrolled(); }
    private boolean narrow() { return panelWidth < 480; }
    private int listWidth() { return narrow() ? 100 : 150; }
    private PlayerEntry target() {
        return ClientAdminState.get().players().stream().filter(p -> p.id().equals(selectedPlayer)).findFirst().orElse(null);
    }
    private String who() { return target() == null ? "the player" : target().name(); }
    private static @Nullable EventEntry event(String row) {
        for (EventEntry e : ClientAdminState.get().events()) if (e.id().equals(row)) return e;
        return null;
    }
    private static @Nullable Mark mark(String line) {
        for (Mark m : ClientAdminState.get().story().marks()) if (m.line().equals(line)) return m;
        return null;
    }
    /** Which line of this world's story is open: the one it was opened at, or the one the story is at. */
    private static String openLine() {
        String open = opened.get(side);
        if (open != null) return open;
        for (Line line : AdminLayout.lines(side)) { Mark m = mark(line.id()); if (m != null && m.state() == 1) return line.id(); }
        return "";
    }

    // ------------------------------------------------------------------
    // The frame: the switch, the search, the pages and the players
    // ------------------------------------------------------------------

    @Override protected void init() {
        panelWidth = Math.min(740, width - 12); panelHeight = Math.min(420, height - 12);
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2;
        sidebar = narrow() ? 92 : 118;
        bodyTop = top + 65; bodyBottom = top + panelHeight - 34;
        labels.clear(); still.clear(); bars.clear(); anchors.clear(); maxScroll = 0; pinned = 0;
        var state = ClientAdminState.get();
        if (state.players().stream().noneMatch(p -> p.id().equals(selectedPlayer)))
            selectedPlayer = state.players().isEmpty() ? null : state.players().getFirst().id();
        if (arriving) {
            arriving = false;
            // It opens on the world the player is in, with the story where it stands.
            if (!placed) {
                side = Side.of(state.story().there().contains(selectedPlayer));
                opened.clear();
                String here = openLine();
                if (page == Page.STORY && !here.isEmpty()) jump = "line:" + here;
            }
            placed = false;
            // (What came with the opening is about whoever opened it.)
            if (minecraft != null && minecraft.player != null && selectedPlayer != null && !selectedPlayer.equals(minecraft.player.getUUID())) send(Action.REFRESH);
        }

        int at = left + (narrow() ? 46 : 98);
        for (Side s : Side.values()) {
            String text = narrow() ? s.brief : s.title;
            int each = font.width(text) + 12;
            button(text, at, top + 7, each, 21, () -> { side = s; search = ""; rebuildWidgets(); }, true, side == s, TEXT, "Everything on every page for the " + s.title.toLowerCase(java.util.Locale.ROOT) + ".");
            at += each + 2;
        }
        int refresh = left + panelWidth - 29 - 52;
        field("Search both worlds", search, "Find anything…", at + 5, top + 9, refresh - at - 10, 17, 40,
                "Find any event, cutscene, boss, setting or button by name, in both worlds. Click an answer to go there.", value -> { search = value; scroll[side.ordinal()][ANSWERS] = 0; });
        button("Refresh", refresh, top + 7, 50, 21, () -> send(Action.REFRESH), true, false, TEXT, "Refresh; also updates every two seconds.");
        button("X", left + panelWidth - 27, top + 7, 20, 21, this::onClose, true, false, TEXT, "Close (Esc)");

        Page[] pages = Page.values();
        int room = panelWidth - 16 - 2 * (pages.length - 1);
        for (Page p : pages) room -= font.width(p.title);
        at = left + 8;
        for (int i = 0; i < pages.length; i++) {
            Page p = pages[i];
            int each = i == pages.length - 1 ? left + panelWidth - 8 - at : font.width(p.title) + room / pages.length;
            button(p.title, at, top + 38, each, 21, () -> { page = p; search = ""; rebuildWidgets(); }, true, search.isBlank() && page == p, TEXT, p.what + ".");
            at += each + 2;
        }

        field("Find a player", playerFilter, "Name or UUID…", left + 8, bodyTop + 2, sidebar - 4, 16, 40,
                "Find online and offline players by part of a name or UUID. Offline players are read from their saved files.", value -> { playerFilter = value; playerScroll = 0; send(Action.REFRESH); });
        int visible = Math.max(1, (bodyBottom - bodyTop - 24) / 23);
        playerScroll = Math.clamp(playerScroll, 0, Math.max(0, state.players().size() - visible));
        for (int i = 0; i < visible && playerScroll + i < state.players().size(); i++) {
            var p = state.players().get(playerScroll + i);
            String text = p.online() ? p.name() : "○ " + p.name() + (p.pending().isEmpty() ? "" : " +" + p.pending().size());
            String tip = p.online() ? p.name() + " | Level " + p.level() + "\n" + powerName(p.powerId()) + "\n" + p.whereabouts()
                    : p.name() + " | OFFLINE\n" + p.whereabouts() + (p.pending().isEmpty() ? "" : "\n" + p.pending().size() + " edit(s) waiting for their login");
            button(text, left + 8, bodyTop + 23 + i * 23, sidebar - 4, 21, () -> { selectedPlayer = p.id(); send(Action.REFRESH); rebuildWidgets(); }, true, p.id().equals(selectedPlayer), TEXT, tip);
        }

        if (!search.isBlank()) answers();
        else switch (page) {
            case PLAYER -> { if (target() != null) player(target(), state); }
            case STORY -> story(state);
            case COMMANDS -> commands(state);
            default -> list(state);
        }

        int before = scrolled(), to = before;
        if (!jump.isEmpty() && !state.events().isEmpty()) {
            Integer found = anchors.get(jump);
            if (found != null) to = listed(page) ? 0 : found - 2;
            jump = "";
        }
        scrollTo(to);
        if (before != scrolled()) { rebuildWidgets(); return; }
        if (confirm != null) question(confirm);
    }

    private void field(String name, String value, String hint, int x, int y, int width, int height, int most, String tip, Consumer<String> typed) {
        EditBox box = new EditBox(font, x, y, width, height, Component.literal(name));
        box.setMaxLength(most);
        box.setValue(value);
        box.setHint(Component.literal(hint));
        box.setTooltip(Tooltip.create(Component.literal(tip)));
        box.setResponder(now -> { typed.accept(now); rebuild(); });
        addRenderableWidget(box);
    }

    // ------------------------------------------------------------------
    // The search's answers
    // ------------------------------------------------------------------

    private void answers() {
        var found = AdminLayout.find(search, side, ROWS);
        pinned = 15;
        still.add(new Label(x(), bodyTop + 2, w(), found.isEmpty() ? "Nothing in either world is called that. (The Commands page searches commands.)" : found.size() + " found in both worlds. Click one to go there.", MUTED));
        int at = 0;
        for (Found f : found) { wide(f.title(), f.where(), x(), at, w(), () -> go(f), false, TEXT, f.title() + "\n" + f.where()); at += 23; }
        extent(at);
    }

    // ------------------------------------------------------------------
    // The story
    // ------------------------------------------------------------------

    private void story(AdminStatePayload state) {
        if (state.events().isEmpty()) { label(0, "Waiting for the server...", MUTED); return; }
        int at = 0;
        EventEntry showing = event(AdminEvents.SHOW);
        if (showing != null && showing.active()) {
            at = wrap(x(), at, w(), showing.status(), TEAL) + 3;
            at = grid(List.of(cell("Stop the showing", Action.EVENT_CANCEL, AdminEvents.SHOW, 0, true, false, "Stop the cutscene being shown. Nothing in a showing counts.")), x(), at, w(), 1) + 5;
        }
        if (!state.story().going().isEmpty()) {
            at = wrap(x(), at, w(), "On the way to " + state.story().going(), TEAL) + 3;
            at = grid(List.of(new Cell("Stop going there", () -> send(Action.STORY_GO, "", 4), true, false, TEXT, "Stop where it has got to. What was done already stays done.")), x(), at, w(), 1) + 5;
        }
        if (side == Side.NEW) at = cast(state, at) + 6;
        String open = openLine();
        for (Chapter chapter : AdminLayout.story(side)) {
            heading(at + 3, chapter.heading()); at += 17;
            for (Line line : chapter.lines()) at = line(line, line.id().equals(open), at);
            at += 5;
        }
        extent(at);
    }

    private int line(Line line, boolean open, int at) {
        Mark mark = mark(line.id());
        int state = mark == null ? 0 : mark.state();
        String now = mark == null ? "" : mark.now();
        anchors.put("line:" + line.id(), at);
        String sign = state == 2 ? "✓ " : state == 1 ? "● " : line.number() == 0 ? "" : "○ ";
        String title = sign + (line.number() == 0 ? "" : line.number() + ". ") + line.title();
        boolean whole = font.width(now) <= ConsoleButton.room(w(), font.width(title));
        wide(title, now, x(), at, w(), () -> { opened.put(side, open ? "" : line.id()); rebuildWidgets(); }, open,
                state == 2 ? TEAL : state == 1 ? GOLD : TEXT, line.title() + (line.number() == 0 ? "" : state == 2 ? " (happened)" : state == 1 ? " (the story is here)" : " (not yet)") + "\n" + line.about() + (now.isEmpty() ? "" : "\n" + now));
        at += 23;
        int from = at;
        for (Scene scene : line.scenes()) at = scene(scene, at);
        if (open) {
            int x = x() + 10, w = w() - 10;
            at = wrap(x, at + 1, w, line.about(), MUTED) + 2;
            if (!whole) at = wrap(x, at, w, now, TEXT) + 4;
            if (line.goes()) {
                List<Cell> stops = new ArrayList<>();
                for (var stop : line.stops()) {
                    String to = line.id() + (stop.id().isEmpty() ? "" : ":" + stop.id());
                    stops.add(new Cell(stop.id().isEmpty() ? "Go to here…" : stop.title() + "…", () -> { asked = to; send(Action.STORY_GO, to, 0); }, target() != null, false, TEXT,
                            stop.tip() + (target() == null ? "\nSelect a player first." : "\nFor " + who() + ", from wherever they and the story are. It says what it will do and asks first.")));
                }
                at = grid(stops.subList(0, 1), x, at, w, 1);
                if (stops.size() > 1) at = grid(stops.subList(1, stops.size()), x, wrap(x, at + 1, w, "Or start from:", MUTED) + 1, w, 3);
                at += 4;
            }
            for (Place place : line.places()) at = place(place, x, at, w, line.places().size() > 1 || !place.title().isEmpty(), now) + 4;
        }
        if (at > from) bars.add(new int[] {x() + 2, from, at - 3, open ? TEAL : RULE});
        return at + 1;
    }

    /** A cutscene where it happens: shown to the selected player, or switched off for everyone. */
    private int scene(Scene scene, int at) {
        EventEntry row = event(scene.row()), switches = event(AdminEvents.CUTSCENES);
        int right = x() + w(), show = font.width(scene.button()) + 14;
        if (scene.cutscene() != null && switches != null && scene.index() < switches.starts().size()) {
            boolean on = switches.starts().get(scene.index()).endsWith(": on");
            right -= 32;
            small(on ? "On" : "Off", right, at, 32, cell(on ? "On" : "Off", Action.EVENT_START, AdminEvents.CUTSCENES, scene.index(), true, on,
                    scene.title() + (on ? " plays when the story comes to it. Click to switch it off for everyone." : " is skipped for everyone. Click to switch it on again.")
                            + "\nWhat it does to the story happens either way. Off: " + scene.cutscene().off + "."));
            right -= 3;
        }
        right -= show;
        small(scene.button(), right, at, show, cell(scene.button(), Action.EVENT_START, scene.row(), scene.start(), row != null && row.canStart(), false,
                scene.tip() + (scene.cutscene() == null ? "" : "\nPlays for " + who() + ". Nothing in it counts.")));
        labels.add(new Label(x() + 10, y(at + 4), right - x() - 14, "▶ " + scene.title(), MUTED));
        return at + 18;
    }

    /** Everyone who fell together, and whether Chapter One waits for each. */
    private int cast(AdminStatePayload state, int at) {
        anchors.put("place:" + AdminLayout.CAST, at);
        heading(at, "WHO HAS TO BE THERE"); at += 14;
        var cast = state.story().cast();
        at = wrap(x(), at, w(), cast.isEmpty() ? "Nobody yet: everyone who falls into the new world together is on this list." : "Chapter One waits for everyone who crossed together. Take off whoever won't be playing.", MUTED) + 3;
        for (var one : cast) {
            String text = one.waited() ? "Take off the list" : "Put back";
            int each = font.width("Take off the list") + 14;
            labels.add(new Label(x(), y(at + 4), w() - each - 6, (one.waited() ? "" : "○ ") + one.name() + "  |  " + (one.waited() ? one.where() : "not waited for"), one.waited() ? TEXT : MUTED));
            small(text, x() + w() - each, at, each, cell(text, Action.STORY_WAIT, one.id().toString(), one.waited() ? 0 : 1, true, false,
                    one.waited() ? "The story stops waiting for " + one.name() + ". They still play whatever they are there for." : "The story waits for " + one.name() + " again."));
            at += 18;
        }
        EventEntry row = event(RebornAdmin.ROW);
        return row == null ? at : grid(starts(AdminLayout.WHO, row), x(), at + 2, w(), 4);
    }

    // ------------------------------------------------------------------
    // Pages with a list down the side
    // ------------------------------------------------------------------

    private void list(AdminStatePayload state) {
        if (state.events().isEmpty()) { label(0, "Waiting for the server...", MUTED); return; }
        List<Object> entries = new ArrayList<>();
        Place open = null;
        for (Group group : AdminLayout.groups(side, page)) {
            entries.add(group.heading());
            for (Place place : group.places()) { entries.add(place); if (open == null || place.id().equals(chosen.get(key()))) open = place; }
        }
        if (open == null) return;
        int room = bodyBottom - bodyTop, end = entries.size(), used = 0;
        while (end > 0 && used + tall(entries.get(end - 1)) <= room) used += tall(entries.get(--end));
        int from = Math.clamp(listScroll.getOrDefault(key(), 0), 0, end);
        if (!lastChosen.equals(key() + open.id())) {
            // What was just chosen from somewhere else is scrolled to.
            lastChosen = key() + open.id();
            int index = entries.indexOf(open), down = 0;
            for (int i = from; i <= index; i++) down += tall(entries.get(i));
            if (index < from) from = Math.max(0, index - 1);
            else while (down > room) down -= tall(entries.get(from++));
        }
        listScroll.put(key(), from);
        int at = bodyTop, listW = listWidth();
        for (int i = from; i < entries.size() && at + tall(entries.get(i)) <= bodyBottom + 2; i++) {
            Object entry = entries.get(i);
            if (entry instanceof String heading) still.add(new Label(x(), at + 4, listW, heading, TEAL));
            else if (entry instanceof Place place) {
                EventEntry row = event(place.row());
                String title = AdminLayout.titled(place, ROWS);
                button((row != null && place.about() == null && row.active() && !AdminEvents.setting(row.id()) ? "● " : "") + title, x(), at, listW, 21, () -> { chosen.put(key(), place.id()); scroll[side.ordinal()][page.ordinal()] = 0; rebuildWidgets(); },
                        true, place == open, TEXT, title + (row == null ? "" : "\n" + row.status()));
            }
            at += tall(entry);
        }
        extent(place(open, x() + listW + 12, 0, w() - listW - 12, true, ""));
    }
    private static int tall(Object entry) { return entry instanceof String ? 15 : 23; }

    /**
     * One thing in the menu, wherever it is: its name, how it stands, its buttons, its own switch, and how to stop it.
     * {@code said} is what the line above it has said already.
     */
    private int place(Place place, int x, int at, int w, boolean named, String said) {
        anchors.put("place:" + place.id(), at);
        if (named) at = wrap(x, at, w, AdminLayout.titled(place, ROWS), GOLD) + 2;
        EventEntry event = event(place.row());
        List<Cell> last = new ArrayList<>();
        if (event != null) {
            // A row of settings reads as settings: changed or not, and a reset. One of upkeep tools has nothing running to cancel.
            boolean settings = AdminEvents.setting(event.id()), tool = AdminEvents.tool(event.id());
            String how = settings ? event.active() ? "CHANGED FROM DEFAULTS" : "DEFAULTS" : tool ? AdminEvents.toolState(event.id(), event.active()) : event.active() ? "ACTIVE / QUEUED" : "IDLE";
            // (Some places have words of their own, for a few buttons the row's aren't about: AdminLayout.)
            boolean whole = place.about() == null;
            if (whole) {
                at = wrap(x, at, w, how + "  |  " + AdminLayout.says(event.scope(), event.id()), event.active() ? TEAL : MUTED) + 3;
                if (!event.status().equals(said)) at = wrap(x, at, w, AdminLayout.says(event.status(), event.id()), TEXT) + 5;
            } else if (!place.about().isEmpty()) at = wrap(x, at, w, place.about(), TEXT) + 5;
            at = grid(starts(place, event), x, at, w, 4);
            String events = side == Side.OLD ? AdminEvents.EVENTS_OLD : AdminEvents.EVENTS_NEW;
            EventEntry switches = event(events);
            var own = WorldEventSettings.buttons(event.id(), side == Side.NEW);
            if (switches != null) for (int i : own) if (i < switches.starts().size()) {
                String label = switches.starts().get(i), name = label.substring(0, Math.max(0, label.indexOf(':')));
                boolean on = label.contains(": on");
                last.add(cell((own.size() > 1 ? name : "Starts by itself") + ": " + (on ? "on" : "off"), Action.EVENT_START, events, i, true, on,
                        name + (on ? " may start by itself in this world. Click to stop that." : " never starts by itself in this world. Click to let it.") + " The buttons above work either way. The same switch is on the Server page."));
            }
            if (settings) last.add(cell("Reset to defaults", Action.EVENT_CANCEL, event.id(), 0, event.active(), false, "Put every setting here back to the mod's own. " + event.scope() + "."));
            else if (!tool && whole) {
                String called = AdminLayout.cancel(event.id());
                boolean here = !AdminLayout.onePlayer(event.id()) || target() != null && target().online();
                if (called == null) called = place.title().isEmpty() && place.starts().isEmpty() ? "Cancel event" : "Cancel: " + event.title();
                if (!called.isEmpty()) last.add(cell(called, Action.EVENT_CANCEL, event.id(), 0, here, false,
                        (called.startsWith("Cancel") ? "Cancel " + event.title() + " and what it has queued. " : called + ". ") + AdminLayout.says(event.scope(), event.id()) + "." + (here ? "" : "\nNeeds them online.")));
            }
        }
        if (place.id().equals(AdminLayout.CHOICES)) at = choices(x, at, w);
        else if (place.id().endsWith(AdminLayout.DIAGNOSTICS)) for (String line : ClientAdminState.get().diagnostics()) at = wrap(x, at, w, line, MUTED) + 4;
        else if (place.id().endsWith(AdminLayout.STOP)) at = wrap(x, at, w, "Stops every world event, queued incident, fight and story scene, in both worlds. How far the story has got stays, and so do damaged ground and monsters already out.", RED) + 5;
        else if (event == null && !place.acts().isEmpty()) at = wrap(x, at, w, place.acts().getFirst().tip(), TEXT) + 5;
        List<Cell> acts = new ArrayList<>();
        for (Act act : place.acts()) {
            boolean can = switch (act.needs()) {
                case NOTHING -> true;
                case PLAYER -> target() != null && waits(act.action());
                case LAST_DAY -> ClientAdminState.get().world().has(AdminStatePayload.World.LAST_DAY);
            };
            acts.add(cell(act.label(), act.action(), act.argument(), act.value(), can, false, act.tip() + later(act.action())));
        }
        at = grid(acts, x, at, w, 4);
        return grid(last, x, at, w, 2) + 4;
    }

    /** A row's buttons, as many as belong at {@code place}. */
    private List<Cell> starts(Place place, EventEntry event) {
        List<Cell> cells = new ArrayList<>();
        for (int i : place.buttons(event.starts().size())) if (i < event.starts().size())
            cells.add(cell(event.starts().get(i), Action.EVENT_START, event.id(), i, event.canStart(), false, event.starts().get(i) + ". " + AdminLayout.says(event.scope(), event.id()) + "."));
        return cells;
    }

    /** Who gets which of the new powers: the selected player's own choices, then everyone it concerns. */
    private int choices(int x, int at, int w) {
        if (target() != null) at = newPowers(target(), ClientAdminState.get(), x, at, w) + 6;
        // (The player search narrows this list as it does the one on the left.)
        var known = ClientAdminState.get().players().stream().filter(e -> e.newPower().known()).toList();
        if (!known.isEmpty()) { labels.add(new Label(x, y(at), w, "EVERYONE", TEAL)); at += 14; }
        for (var e : known) at = wrap(x, at, w, e.name() + (e.online() ? "" : " (offline)") + " | " + e.newPower().line(), e.online() ? TEXT : MUTED) + 3;
        return at;
    }

    // ------------------------------------------------------------------
    // The Player page
    // ------------------------------------------------------------------

    private void player(PlayerEntry p, AdminStatePayload state) {
        // The parts of the page, along its top: a click goes to one.
        int chip = 0, room = w() - 2 * (Part.values().length - 1), at = x();
        for (Part part : Part.values()) chip += font.width(part.title);
        int spare = (room - chip) / Part.values().length;
        // (Too narrow for all of them in one row: two.)
        boolean two = spare < 6;
        int row = bodyTop, half = (Part.values().length + 1) / 2;
        for (Part part : Part.values()) {
            if (two && part.ordinal() == half) { at = x(); row += 18; }
            int count = two ? part.ordinal() < half ? half : Part.values().length - half : Part.values().length;
            int each = two ? (w() - 2 * (count - 1)) / count : font.width(part.title) + spare;
            button(part.title, at, row, each, 16, () -> { jump = "part:" + part.name(); rebuildWidgets(); }, true, false, TEXT, "Go to " + part.title + " on this page.");
            at += each + 2;
        }
        pinned = row - bodyTop + 21;

        int down = about(p, state, 0);
        down = part(Part.POWER, down, side == Side.NEW ? "POWER" : "POWER ASSIGNMENT");
        down = power(p, state, down);
        down = level(p, state, part(Part.LEVEL, down, "PROGRESSION"));
        down = skills(p, part(Part.SKILLS, down, "CLASS & SKILLS"));
        down = travel(p, part(Part.TRAVEL, down, "HEALTH, TRAVEL & ITEMS"));
        down = body(p, part(Part.BODY, down, "BODY"));
        down = journal(p, part(Part.JOURNAL, down, "JOURNAL & TEAM"));
        anchors.put("part:" + Part.MORE.name(), down);
        for (Group group : AdminLayout.groups(side, Page.PLAYER)) {
            heading(down, group.heading()); down += 16;
            for (Place place : group.places()) down = place(place, x(), down, w(), true, "") + 5;
            down += 4;
        }
        extent(down);
    }
    private int part(Part part, int at, String heading) {
        anchors.put("part:" + part.name(), at);
        heading(at, heading);
        return at + 16;
    }

    /** Who they are and what waits for them. */
    private int about(PlayerEntry p, AdminStatePayload state, int at) {
        label(at, p.name() + " / Level " + p.level() + " of " + top(p, state) + (p.online() ? "" : "  (offline)"), GOLD);
        label(at + 14, powerName(p.powerId()) + (p.powerId().isEmpty() ? "" : p.awakened() ? " (awake)" : " (dormant)"), TEXT);
        label(at + 27, "Mastery " + NumberFormat.getIntegerInstance().format(p.mastery()) + " / " + NumberFormat.getIntegerInstance().format(p.masteryForNextLevel())
                + "  |  Stamina " + (p.unlimitedEnergy() ? "unlimited" : p.energy() + " / " + p.maximumEnergy()), TEAL);
        at = wrap(x(), at + 40, w(), p.whereabouts() + (p.team().isEmpty() ? "" : "  |  Team: " + p.team()), MUTED) + 4;
        if (!p.online()) at = wrap(x(), at, w(), "OFFLINE: these figures are their saved file. Edits wait below and apply the moment they join; their file is never written.", GOLD) + 4;
        if (!p.pending().isEmpty()) {
            heading(at + 6, "WAITING FOR LOGIN / " + p.pending().size()); at += 23;
            for (int i = 0; i < p.pending().size(); i++) {
                int index = i;
                int bw = 58;
                labels.add(new Label(x(), y(at + 6), w() - bw - 6, (i + 1) + ". " + p.pending().get(i), TEXT));
                body("Cancel", x() + w() - bw, at, bw, () -> send(Action.CANCEL_PENDING, "", index), true, GOLD, "Drop this waiting edit: " + p.pending().get(i));
                at += 23;
            }
            at = row(at, spec("Cancel all waiting", Action.CANCEL_PENDING, "", -1, true, "Drop every edit waiting for " + p.name() + "."));
        }
        if (p.online() && !p.applied().isEmpty()) {
            heading(at + 6, "APPLIED AT THEIR LAST LOGIN"); at += 22;
            for (String line : p.applied()) at = wrap(x(), at, w(), line, MUTED) + 2;
        }
        return at + 8;
    }

    private int power(PlayerEntry p, AdminStatePayload state, int at) {
        if (!state.powers().isEmpty()) {
            powerIndex = Math.floorMod(powerIndex, state.powers().size()); String power = state.powers().get(powerIndex);
            body("<", x(), at, 22, () -> { powerIndex--; rebuildWidgets(); }, true, "Previous power");
            body(powerName(power), x() + 25, at, w() - 50, () -> { powerIndex++; rebuildWidgets(); }, true,
                    "Choose power " + (powerIndex + 1) + " / " + state.powers().size() + ". Click to cycle forward.");
            body(">", x() + w() - 22, at, 22, () -> { powerIndex++; rebuildWidgets(); }, true, "Next power");
            at += 23;
            // (One player has each power, unless an admin says otherwise: then the same buttons ask, and let them all have it.)
            List<String> others = others(power);
            if (!others.isEmpty()) at = wrap(x(), at + 2, w(), have(others) + " it now.", MUTED) + 3;
            int share = others.isEmpty() ? 0 : 1;
            String too = others.isEmpty() ? "" : "\n" + have(others) + " it now: asks whether " + p.name() + " may have it too.";
            at = row(at, spec("Give awake", Action.GIVE_POWER, power, share, true, "Replace what they have with the chosen power, awake." + too),
                    spec("Dormant", Action.GIVE_DORMANT_POWER, power, share, true, "Replace what they have with it, asleep: it wakes as any does." + too),
                    spec("Remove", Action.REMOVE_POWER, !p.powerId().isEmpty(), "Remove their power."));
            at = move(p, at);
        }
        if (side == Side.NEW) at = newPowers(p, state, x(), at + 4, w());
        return at + 7;
    }

    /** Everyone but the selected player who has {@code power}, by name; whoever isn't here says so. */
    private static List<String> others(String power) {
        return ClientAdminState.get().holders().stream().filter(h -> h.power().equals(power) && !h.id().equals(selectedPlayer)).map(h -> h.name() + (h.online() ? "" : " (offline)")).toList();
    }
    private static String have(List<String> names) { return com.jayptucker.heroesevolved.reborn.Reborn.names(names) + (names.size() == 1 ? " has" : " have"); }

    /** Everyone who could be given {@code p}'s power: whoever is here. */
    private static List<PlayerEntry> takers(PlayerEntry p) {
        return ClientAdminState.get().players().stream().filter(e -> e.online() && !e.id().equals(p.id())).toList();
    }
    private static @Nullable PlayerEntry taker(PlayerEntry p) {
        var all = takers(p);
        return all.isEmpty() ? null : all.get(Math.floorMod(takerIndex, all.size()));
    }

    /** Their power goes to somebody else, and they get another ({@code admin/PowerMove}): whoever left is what it is for. */
    private int move(PlayerEntry p, int at) {
        if (p.powerId().isEmpty()) return at;
        heading(at + 5, "MOVE THEIR POWER"); at += 20;
        PlayerEntry to = taker(p);
        if (to == null) return wrap(x(), at, w(), "Nobody else is online: whoever gets it has to be here.", MUTED) + 4;
        String whom = "to " + to.name() + (to.powerId().isEmpty() ? "" : ", who has " + powerName(to.powerId()));
        if (takers(p).size() == 1) at = wrap(x(), at, w(), "It can go " + whom + ": nobody else is here.", MUTED) + 3;
        else {
            body("<", x(), at, 22, () -> { takerIndex--; rebuildWidgets(); }, true, "The player before");
            body(whom, x() + 25, at, w() - 50, () -> { takerIndex++; rebuildWidgets(); }, true, "Who gets it: anyone who is here. Click for the next.");
            body(">", x() + w() - 22, at, 22, () -> { takerIndex++; rebuildWidgets(); }, true, "The next player");
            at += 23;
        }
        return grid(List.of(cell("Move " + powerName(p.powerId()) + " to " + to.name(), Action.MOVE_POWER, to.id().toString(), 0, true, false,
                "Take it from " + p.name() + ", here or not, and give it to " + to.name() + " as it is, " + (p.awakened() ? "awake" : "asleep") + ". " + p.name() + " gets another. Happens at once.")), x(), at, w(), 1);
    }

    /**
     * Who gets which of the new world's powers (newpower/Choices), for this player, here or not: each power's button sets it
     * for them and the one set is lit; then the mark, and the ways to clear. Everything acts at once; once theirs has
     * woken the server refuses and says why, at the foot of the menu. On the Player page, and under "Who gets which".
     */
    private int newPowers(PlayerEntry p, AdminStatePayload state, int x, int at, int w) {
        var its = p.newPower();
        labels.add(new Label(x, y(at), w, "NEW WORLD POWER (2.0) / " + p.name(), TEAL)); at += 14;
        at = wrap(x, at, w, its.line(), TEXT) + 4;
        if (!p.online()) at = wrap(x, at, w, "These act at once: nothing here waits for their login.", MUTED) + 4;
        List<Cell> cells = new ArrayList<>();
        for (var id : com.jayptucker.heroesevolved.newpower.NewPowers.all()) {
            String power = id.toString(), title = powerName(power);
            String other = state.players().stream().filter(e -> !e.id().equals(p.id()) && e.newPower().set().equals(power)).map(PlayerEntry::name).findFirst().orElse(null);
            cells.add(cell(title, Action.NEW_POWER_SET, power, 0, true, its.set().equals(power),
                    "Set " + title + " for " + p.name() + ". It beats the priority marks, the usual order and who had Space-Time. You can change it until their power has woken."
                            + (other == null ? "" : "\nSet for " + other + " now: this moves it to " + p.name() + ".")
                            + (id.equals(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING) ? "\nThe shards of the blade go to them." : "")));
        }
        at = grid(cells, x, at, w, 4);
        return grid(List.of(
                cell(its.marked() ? "Unmark" : "Priority", Action.NEW_POWER_MARK, "", its.marked() ? 2 : 1, true, its.marked(),
                        (its.marked() ? "Take their mark away." : "Mark " + p.name() + " as a priority player, up to four.")
                                + " The main four (Worldwalking, Redshift, Aurora, Sunborn) go to the marked before anyone else. Whoever had Space-Time has one of them without a mark."),
                cell("Clear", Action.NEW_POWER_CLEAR, "", 0, true, false, "Nothing is set for " + p.name() + " any more, and they aren't marked. A power already asleep in them stays."),
                cell("Clear all", Action.NEW_POWER_CLEAR_ALL, "", 0, true, false, "For every player: nothing is set, and nobody is marked. Powers already asleep or awake in somebody stay.")), x, at, w, 4);
    }

    private int level(PlayerEntry p, AdminStatePayload state, int at) {
        int top = top(p, state);
        boolean climbs = top > com.jayptucker.heroesevolved.progression.PowerLevels.MAX;
        int[] levels = climbs ? new int[] {p.level() - 1, 1, 10, 15, 20, 30, p.level() + 1} : new int[] {p.level() - 1, 1, 10, 15, 20, p.level() + 1};
        Spec[] buttons = new Spec[levels.length];
        for (int i = 0; i < levels.length; i++) buttons[i] = spec(i == 0 ? "-1" : i == levels.length - 1 ? "+1" : i == 1 ? "Lv 1" : "" + levels[i],
                Action.SET_LEVEL, "", levels[i], levels[i] >= 1 && levels[i] <= top && levels[i] != p.level(), "Set Power Level to " + levels[i] + ".");
        at = row(at, buttons);
        at = row(at, spec("+100", Action.ADD_MASTERY, "", 100, true, "Grant 100 Mastery."), spec("+1,000", Action.ADD_MASTERY, "", 1000, true, "Grant 1,000 Mastery."), spec("+10,000", Action.ADD_MASTERY, "", 10000, true, "Grant 10,000 Mastery."),
                spec("Fresh day", Action.FRESH_DAY, true, "Today's everyday Mastery counts in full again (the daily limit starts over)."));
        if (!p.today().isEmpty()) at = wrap(x(), at, w(), "Today: " + p.today() + ".", MUTED) + 6;
        return row(at, spec("Awaken", Action.AWAKEN, !p.powerId().isEmpty() && !p.awakened(), "Awaken with their first scene."), spec("Reset progress", Action.RESET_PROGRESS, true, "Reset this player's Power Level to 1 and Mastery to zero.")) + 7;
    }

    private int skills(PlayerEntry p, int at) {
        at = wrap(x(), at, w(), p.build().isEmpty() ? "No power, so no class or skills." : p.build(), MUTED) + 5;
        boolean awake = !p.powerId().isEmpty() && (p.awakened() || !p.online());
        Spec[] classes = new Spec[com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES.size()];
        for (int i = 0; i < classes.length; i++) {
            String role = com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES.get(i);
            String title = role.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + role.substring(1);
            classes[i] = spec(title, Action.SET_CLASS, role, 0, awake && !p.build().startsWith("Class " + title), "Choose the " + title + " class: free, as on the Build page. Switching needs ten seconds out of combat.");
        }
        at = row(at, classes);
        at = row(at, spec("Reset loadout", Action.RESET_LOADOUT, awake, "Put ability keys 1 to 8 back to their defaults."),
                spec("Reset ranks", Action.RESET_RANKS, !p.powerId().isEmpty(), "Every move of their power back to Rank I.")) + 7;
        at = trees(p, at);
        heading(at, "SKILL POINTS / GIVE & TAKE"); at += 16;
        String keep = "\nLearned skills stay; a reset refunds against the new total.";
        int training = com.jayptucker.heroesevolved.skills.SkillTreeData.Build.MAX_TRAINING;
        at = row(at, spec("+2 training", Action.ADD_TRAINING, !p.powerId().isEmpty(), "Two training points for the power they hold (at most " + training + " count, so this gives nothing once they have them)."),
                spec("Give 1 back", Action.TAKE_SKILL_POINTS, "", -1, p.build().contains(" taken") || !p.online(), "Give back one point you took. Only taken points can come back."),
                spec("Take 1 point", Action.TAKE_SKILL_POINTS, "", 1, true, "Take one skill point away from every build." + keep),
                spec("Take 5", Action.TAKE_SKILL_POINTS, "", 5, true, "Take five skill points away." + keep)) + 7;
        return mimicSets(p, reset(p, at));
    }

    /** Live status of each tree: points earned (and where from), spent and free, and the nodes learned. */
    private int trees(PlayerEntry p, int at) {
        if (p.trees().isEmpty()) return at;
        heading(at, "SKILL TREES / LIVE"); at += 16;
        for (var t : p.trees()) {
            at = wrap(x(), at, w(), powerName(t.power()) + (t.held() ? "" : " (not held)") + (t.role().isEmpty() ? "" : "  |  " + t.role()), TEXT) + 1;
            at = wrap(x(), at, w(), "Earned " + t.earned() + " = " + t.levels() + " from Level + " + t.training() + " training + " + t.notes()
                    + " notes + " + t.bosses() + " bosses" + (t.taken() > 0 ? " - " + t.taken() + " taken" : "") + "  |  spent " + t.spent() + "  |  " + t.free() + " free", TEAL) + 1;
            at = wrap(x(), at, w(), t.learned().isEmpty() ? "Nothing learned." : "Learned (" + t.learned().size() + "): " + String.join(", ", t.learned()), MUTED) + 5;
        }
        return at + 5;
    }

    /**
     * An empath's copied sets, live, and the controls for one: each set's Set Level (capped at their own Power Level),
     * Mastery, points and class; then pick a set and set its Level, or reset its tree, or the whole set.
     */
    private int mimicSets(PlayerEntry p, int at) {
        if (p.sets().isEmpty()) return at;
        heading(at, "MIMICRY SETS / LIVE"); at += 16;
        for (var s : p.sets())
            at = wrap(x(), at, w(), powerName(s.power()) + (s.carried() ? "" : " (not carried)") + "  |  Set Level " + s.setLevel()
                    + "  |  Mastery " + s.mastery() + (s.next() > 0 ? " / " + s.next() : "") + "  |  points " + s.spent() + " of " + s.points()
                    + (s.role().isEmpty() ? "" : "  |  " + s.role()), s.carried() ? TEXT : MUTED) + 2;
        at += 4;
        setIndex = Math.floorMod(setIndex, p.sets().size());
        var set = p.sets().get(setIndex);
        int each = (w() - 16) / 5;
        body(powerName(set.power()) + " ›", x(), at, each, () -> { setIndex++; rebuildWidgets(); }, p.sets().size() > 1,
                "Which copied set the buttons act on. Click to cycle.");
        body("Set Lv -1", x() + each + 4, at, each, () -> { send(Action.MIMIC_SET_LEVEL, set.power(), set.setLevel() - 1); rebuildWidgets(); },
                waits(Action.MIMIC_SET_LEVEL) && set.setLevel() > 1, "Put this set one Set Level lower.");
        body("Set Lv +1", x() + 2 * (each + 4), at, each, () -> { send(Action.MIMIC_SET_LEVEL, set.power(), set.setLevel() + 1); rebuildWidgets(); },
                waits(Action.MIMIC_SET_LEVEL) && set.setLevel() < p.level(), "Put this set one Set Level higher (never past their own Power Level).");
        body("Reset tree", x() + 3 * (each + 4), at, each, () -> { press("Reset tree", Action.MIMIC_SET_RESET_TREE, set.power(), 1); },
                waits(Action.MIMIC_SET_RESET_TREE) && (set.spent() > 0 || !set.role().isEmpty()), RED, "Refund this set's skills and class; its Set Level stays.");
        body("Reset set", x() + 4 * (each + 4), at, each, () -> { press("Reset set", Action.MIMIC_SET_RESET, set.power(), 1); },
                waits(Action.MIMIC_SET_RESET), RED, "This set back to Set Level 1, with an empty tree and no class.");
        at += 25;
        return wrap(x(), at, w(), "A copied set earns the Mastery its empath earns while channeled, on a curve half as long, and never passes their own Level.", MUTED) + 8;
    }

    /**
     * The Journal's objectives, which the FTB Quests chapter mirrors quest for quest: how many are done, then pick one and
     * mark it done as if earned (toast, quest and all), or every open one. Rewards wait to be claimed, paid once.
     */
    private int objectives(PlayerEntry p, int at) {
        var all = com.jayptucker.heroesevolved.journal.Objectives.ALL;
        if (all.isEmpty()) return at;
        int done = (int) all.stream().filter(o -> p.objectives().contains(o.id())).count();
        at = wrap(x(), at, w(), done + " done. Completing one ticks its quest in the FTB Quests chapter too;"
                + " its reward waits in the Journal (or the quest book) and is paid once.", MUTED) + 5;
        objectiveIndex = Math.floorMod(objectiveIndex, all.size());
        var objective = all.get(objectiveIndex);
        boolean finished = p.objectives().contains(objective.id());
        int each = (w() - 8) / 3;
        String name = (finished ? "✓ " : "") + objective.title().getString();
        body(font.plainSubstrByWidth(name, each - 18) + " ›", x(), at, each, () -> { objectiveIndex++; rebuildWidgets(); }, true,
                (objectiveIndex + 1) + " / " + all.size() + ": " + objective.title().getString() + (finished ? " (done)" : "") + "\n"
                        + objective.hint().getString() + "\nClick to cycle.");
        body("Complete", x() + each + 4, at, each, () -> { send(Action.COMPLETE_OBJECTIVE, objective.id(), 0); rebuildWidgets(); },
                waits(Action.COMPLETE_OBJECTIVE) && !finished, "Mark \"" + objective.title().getString() + "\" done as if earned."
                        + (p.online() ? "" : "\nOffline: waits for their login."));
        body("Complete all", x() + 2 * (each + 4), at, each, () -> { press("Complete all", Action.COMPLETE_OBJECTIVE, "all", 0); },
                waits(Action.COMPLETE_OBJECTIVE) && done < all.size(), RED, "Mark every open objective done, with one toast."
                        + (p.online() ? "" : "\nOffline: waits for their login."));
        return at + 25;
    }

    /** What the reset can act on: each tree they have, then all of them. An empty id is the power they hold. */
    private static List<String> resetScopes(PlayerEntry p) {
        List<String> scopes = new ArrayList<>();
        for (var t : p.trees()) scopes.add(t.power());
        if (scopes.isEmpty() && !p.powerId().isEmpty()) scopes.add(p.powerId());
        scopes.add("all");
        return scopes;
    }

    /** A full respec, chosen in two clicks: pick the tree and the class, then confirm what it will do. */
    private int reset(PlayerEntry p, int at) {
        if (!p.id().equals(resetFor)) { resetFor = p.id(); resetIndex = 0; resetClass = false; confirmingReset = false; }
        heading(at, "RESET SKILL TREE"); at += 16;
        var scopes = resetScopes(p);
        resetIndex = Math.floorMod(resetIndex, scopes.size());
        String scope = scopes.get(resetIndex);
        boolean all = scope.equals("all");
        var tree = p.trees().stream().filter(t -> t.power().equals(scope)).findFirst().orElse(null);
        int nodes = all ? p.trees().stream().mapToInt(t -> t.learned().size() + (resetClass && !t.role().isEmpty() ? 1 : 0)).sum()
                : tree == null ? 0 : tree.learned().size() + (resetClass && !tree.role().isEmpty() ? 1 : 0);
        int points = all ? p.trees().stream().mapToInt(AdminStatePayload.Tree::spent).sum() : tree == null ? 0 : tree.spent();
        String what = all ? "every skill tree" : powerName(scope) + " tree";
        boolean can = waits(Action.RESET_SKILL_TREE) && (!p.online() || nodes > 0);
        if (!confirmingReset) {
            int each = (w() - 8) / 3;
            body((all ? "All trees" : powerName(scope)) + " ›", x(), at, each, () -> { resetIndex++; rebuildWidgets(); }, scopes.size() > 1,
                    "Which tree to reset: " + String.join(", ", scopes.stream().map(s -> s.equals("all") ? "all of them" : powerName(s)).toList()) + ". Click to cycle.");
            body(resetClass ? "Class: clear" : "Class: keep", x() + each + 4, at, each, () -> { resetClass = !resetClass; rebuildWidgets(); }, true,
                    "Keep their class (the default) or clear it too, so they choose again on the Build page.");
            body("Reset tree…", x() + 2 * (each + 4), at, each, () -> { confirmingReset = true; rebuildWidgets(); }, can, RED,
                    "Refund every learned node of " + what + ". Asks you to confirm first." + (p.online() ? "" : "\nOffline: waits for their login."));
            at += 25;
            return wrap(x(), at, w(), "A full respec: every node refunded, keys 1 to 8 back to their defaults, points from levels, training and notes kept.", MUTED) + 8;
        }
        at = wrap(x(), at, w(), "Reset " + p.name() + "'s " + what + "? " + (p.online() ? nodes + " node" + (nodes == 1 ? "" : "s") + " come off and "
                + points + " point" + (points == 1 ? "" : "s") + " come back to spend. " : "It waits for their login. ")
                + "Keys 1 to 8 go back to their defaults; points earned stay; the class is " + (resetClass ? "CLEARED." : "kept."), RED) + 4;
        int each = (w() - 4) / 2;
        body("Confirm reset", x(), at, each, () -> {
            confirmingReset = false;
            send(Action.RESET_SKILL_TREE, all ? "all" : scope, resetClass ? 1 : 0); rebuildWidgets();
        }, can, RED, "Reset " + what + " now" + (p.online() ? "." : ", or when they join."));
        body("Back", x() + each + 4, at, each, () -> { confirmingReset = false; rebuildWidgets(); }, true, "Don't reset anything.");
        return at + 33;
    }

    private int travel(PlayerEntry p, int at) {
        at = row(at, spec("Refill stamina", Action.REFILL_ENERGY, true, "Fill stamina."), spec("Full heal", Action.FULL_HEAL, true, "Restore health and food; clear effects and fire."), spec("Reset cooldowns", Action.RESET_COOLDOWNS, true, "Clear all ability cooldowns."));
        at = row(at, spec("God: " + (p.godMode() ? "ON" : "OFF"), Action.TOGGLE_GOD_MODE, "", p.godMode() ? 2 : 1, true, "Prevent all damage and death. Gold outline while enabled."),
                spec("Free stamina: " + (p.unlimitedEnergy() ? "ON" : "OFF"), Action.TOGGLE_UNLIMITED_ENERGY, "", p.unlimitedEnergy() ? 2 : 1, true, "Toggle unlimited stamina."));
        boolean other = minecraft != null && minecraft.player != null && !minecraft.player.getUUID().equals(p.id());
        return row(at, spec("Open inventory", Action.OPEN_INVENTORY, other, "See what they carry and wear, armor and baubles too, and take any of it. They aren't told; the server's log keeps what you took."),
                spec("Go to player", Action.TELEPORT_TO, other, "Teleport yourself to this player and dimension."), spec("Bring here", Action.BRING_HERE, other, "Teleport them to your position and dimension.")) + 7;
    }

    /** How the story stands with them and what science has done to them, and an awakening in progress. */
    private int body(PlayerEntry p, int at) {
        for (String line : p.story().split("; ")) if (!line.isBlank()) at = wrap(x(), at, w(), line, MUTED) + 1;
        at += 4;
        at = row(at, spec("Shanti: infect", Action.SHANTI_INFECT, true, "Give this body the Shanti strain, as a thrown vial would. The lines above show its stage."),
                spec("Shanti: worsen", Action.SHANTI_WORSEN, true, "Move their strain on to its next stage: strain, then silence, then (if the server allows it) the power is lost for good."),
                spec("Shanti: cure", Action.SHANTI_CURE, true, "Cure the strain: a silenced power answers again as it was, and the cure protects them for a while."));
        return row(at, spec("Reset Formula", Action.RESET_FORMULA, true, "Clear this body's Formula history: no tolerance, no wait between doses, and its blood order starts again."),
                spec("Cancel awakening", Action.CANCEL_INTRO, true, "Cancel this player's awakening. (A vision of Odessa is cancelled on the Story page.)")) + 7;
    }

    private int journal(PlayerEntry p, int at) {
        at = objectives(p, at);
        at = row(at, spec("Replay tips", Action.RESET_GUIDANCE, true, "Enable tips and clear this player's saved field-note receipts."),
                spec("Give civilian journal", Action.GIVE_SURVIVOR_JOURNAL, true, "Give one of the recovered Book and Quills from the live loot table."),
                spec("Give tuned radio", Action.GIVE_RADIO, true, "Give a walkie-talkie on 101.10 FM.")) + 3;
        at = wrap(x(), at, w(), p.team().isEmpty() ? "Not on a team." : "On " + p.team() + ". Allies are spared by every power.", MUTED) + 4;
        return row(at, spec("Remove from team", Action.REMOVE_FROM_TEAM, !p.team().isEmpty(), "Take them off their team. A team left with one member closes. /heroesevolved teams has more.")) + 7;
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    private void commands(AdminStatePayload state) {
        field("Filter mod commands", commandFilter, "Search commands…", x(), bodyTop, w(), 19, 96, "Find a command by any part of it.",
                value -> { commandFilter = value; scroll[side.ordinal()][Page.COMMANDS.ordinal()] = 0; });
        String filter = commandFilter.toLowerCase(java.util.Locale.ROOT);
        var commands = state.commands().stream().filter(c -> c.toLowerCase(java.util.Locale.ROOT).contains(filter)).toList();
        still.add(new Label(x(), bodyTop + 24, w(), commands.size() + " commands | edit in chat; runs as you", MUTED));
        pinned = 38;
        int at = 0;
        for (String command : commands) {
            body(command, x(), at, w(), () -> minecraft.setScreen(new ChatScreen(command)), true,
                    command + "\nOpen in chat; replace <arguments> and press Enter. Uses your location and permission, not the selected player's.");
            at += 23;
        }
        extent(at);
    }

    // ------------------------------------------------------------------
    // Buttons and words
    // ------------------------------------------------------------------

    private record Spec(String text, Action action, String argument, int value, boolean active, String tip) {}
    private Spec spec(String text, Action action, boolean active, String tip) { return spec(text, action, "", 0, active, tip); }
    private Spec spec(String text, Action action, String arg, int value, boolean active, String tip) { return new Spec(text, action, arg, value, active, tip); }
    /** The selected player's buttons, in a row if they fit in one; returns how far down they reach. */
    private int row(int offset, Spec... specs) {
        List<Cell> cells = new ArrayList<>();
        for (Spec s : specs) {
            boolean waits = waits(s.action());
            cells.add(cell(s.text(), s.action(), s.argument(), s.value(), s.active() && waits, false, s.tip() + (waits ? later(s.action()) : "\nNeeds them online: it can't wait for their login.")));
        }
        return grid(cells, x(), offset, w(), specs.length);
    }
    /** Whether a button can act on the selected player now or at their login (the server asks the same question). */
    private boolean waits(Action action) {
        var p = target();
        return p == null || p.online() || com.jayptucker.heroesevolved.admin.AdminService.WAITS.contains(action)
                || action == Action.REMOVE_FROM_TEAM || action == Action.CANCEL_PENDING || action == Action.CANCEL_ALL_EVENTS
                || action == Action.RESET_RELICS;
    }
    private String later(Action action) {
        return target() != null && !target().online() && com.jayptucker.heroesevolved.admin.AdminService.WAITS.contains(action) ? "\nOffline: waits for their login." : "";
    }
    /** How far this player's power can climb: 30 for one of the new world, unless this server caps levels lower. */
    private static int top(PlayerEntry p, AdminStatePayload state) {
        int max = com.jayptucker.heroesevolved.progression.PowerLevels.MAX;
        return state.maximumLevel() < max ? state.maximumLevel()
                : com.jayptucker.heroesevolved.progression.PowerLevels.top(p.powerId().substring(p.powerId().indexOf(':') + 1));
    }

    /** A button that asks the server for something, and asks first where that can't be undone. */
    private Cell cell(String text, Action action, String argument, int value, boolean active, boolean lit, String tip) {
        // (Letting two have one power asks too, but it can be undone: only what can't be is red.)
        boolean asks = AdminLayout.warning(action, argument, value, who()) != null || action == Action.MOVE_POWER;
        boolean stops = action == Action.EVENT_CANCEL && !AdminEvents.setting(argument) || action == Action.CANCEL_PENDING || action == Action.CANCEL_INTRO;
        return new Cell(text, () -> press(text, action, argument, value), active, lit, asks ? RED : stops ? GOLD : TEXT, tip + (asks ? "\nAsks you first." : ""));
    }
    private void press(String text, Action action, String argument, int value) {
        PlayerEntry p = target(), to = p == null || action != Action.MOVE_POWER ? null : takers(p).stream().filter(e -> e.id().toString().equals(argument)).findFirst().orElse(null);
        boolean share = value == 1 && (action == Action.GIVE_POWER || action == Action.GIVE_DORMANT_POWER);
        List<String> others = share ? others(argument) : List.of();
        // (Whoever had it may have let it go since the button was drawn: then there is nothing to ask.)
        String warning = !others.isEmpty() ? AdminLayout.sharing(who(), powerName(argument), others)
                : to != null ? AdminLayout.moving(p.name(), p.online(), powerName(p.powerId()), p.awakened(), to.name(), to.powerId().isEmpty() || to.powerId().equals(p.powerId()) ? "" : powerName(to.powerId()), p.powerId().endsWith(":worldwalking"))
                : AdminLayout.warning(action, argument, value, who());
        if (warning == null) { send(action, argument, value); return; }
        confirmScroll = 0;
        confirm = new Confirm(!others.isEmpty() ? "Let " + (others.size() == 1 ? "both" : "them all") + " have " + powerName(argument) + "?" : text + "?", List.of(warning),
                !others.isEmpty() ? "Yes: " + (others.size() == 1 ? "both" : "all of them") : "Yes: " + text, () -> send(action, argument, value));
        rebuildWidgets();
    }

    /** Buttons side by side, as many across as their words leave room for and no more than {@code most}; returns how far down they reach. */
    private int grid(List<Cell> cells, int x, int at, int w, int most) {
        if (cells.isEmpty()) return at;
        int longest = 0;
        for (Cell c : cells) longest = Math.max(longest, font.width(c.text()) + 12);
        int across = Math.clamp((w + 4) / (longest + 4), 1, Math.min(most, cells.size()));
        // (Three and a lonely fourth look like a mistake: two and two.)
        if (across == 3 && cells.size() == 4) across = 2;
        int each = Math.min((w - 4 * (across - 1)) / across, cells.size() == 1 ? Math.max(longest, 160) : w);
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            int y = y(at + i / across * 23);
            if (shown(y, 21)) button(c.text(), x + i % across * (each + 4), y, each, 21, c.pressed(), c.active(), c.lit(), c.colour(), c.tip());
        }
        return at + (cells.size() + across - 1) / across * 23;
    }
    /** A low button in a line of words. */
    private void small(String text, int x, int offset, int width, Cell c) {
        int y = y(offset); if (shown(y, 16)) button(text, x, y, width, 16, c.pressed(), c.active(), c.lit(), c.colour(), c.tip());
    }
    private void body(String text, int x, int offset, int width, Runnable pressed, boolean active, String tip) { body(text, x, offset, width, pressed, active, TEXT, tip); }
    private void body(String text, int x, int offset, int width, Runnable pressed, boolean active, int colour, String tip) {
        int y = y(offset); if (shown(y, 21)) button(text, x, y, width, 21, pressed, active, false, colour, tip);
    }
    /** A whole line that can be clicked: its name on the left, and what there is room for of {@code aside} on the right. */
    private void wide(String text, String aside, int x, int offset, int width, Runnable pressed, boolean lit, int colour, String tip) {
        int y = y(offset); if (!shown(y, 21)) return;
        var button = new ConsoleButton(x, y, width, 21, Component.literal(text), b -> pressed.run(), lit, colour, aside);
        button.setTooltip(Tooltip.create(Component.literal(tip))); addRenderableWidget(button);
    }
    private boolean shown(int y, int height) { return y >= bodyFrom() && y + height <= bodyBottom; }
    private void button(String text, int x, int y, int width, int height, Runnable pressed, boolean active, boolean selected, int colour, String tip) {
        var button = new ConsoleButton(x, y, width, height, Component.literal(text), b -> pressed.run(), selected, colour == TEXT && text.startsWith("○ ") ? MUTED : colour, null);
        button.active = active; button.setTooltip(Tooltip.create(Component.literal(tip))); addRenderableWidget(button);
    }

    private void heading(int offset, String text) { label(offset, text, TEAL); }
    private void label(int offset, String text, int colour) { labels.add(new Label(x(), y(offset), w(), text, colour)); }
    private int wrap(int x, int offset, int width, String text, int colour) {
        for (String line : lines(text, width)) { labels.add(new Label(x, y(offset), width, line, colour)); offset += 11; }
        return offset;
    }
    private List<String> lines(String text, int width) {
        List<String> out = new ArrayList<>();
        for (var line : font.split(Component.literal(text), width)) {
            StringBuilder plain = new StringBuilder();
            line.accept((index, style, cp) -> { plain.appendCodePoint(cp); return true; });
            out.add(plain.toString());
        }
        return out;
    }
    private void extent(int height) { maxScroll = Math.max(0, height - bodyBottom + bodyFrom()); }

    // ------------------------------------------------------------------
    // The question in front of everything
    // ------------------------------------------------------------------

    private void question(Confirm c) {
        // What is behind it can be seen, not pressed.
        for (var child : children()) if (child instanceof AbstractWidget w) { w.active = false; w.setTooltip(null); }
        setFocused(null);
        int bw = Math.min(panelWidth - 24, 380), text = bw - 24;
        List<String> lines = new ArrayList<>();
        for (String line : c.lines()) { if (line.isEmpty()) lines.add(""); else lines.addAll(lines(line, text)); }
        // (Two to a row, and Back always the last of them.)
        int each = (bw - 28) / 2, rows = c.answers().size() / 2 + 1, foot = 37 + rows * 25;
        int room = panelHeight - 24 - foot, tall = Math.min(room, lines.size() * 11), bh = tall + foot;
        confirmHidden = Math.max(0, lines.size() * 11 - tall);
        confirmScroll = Math.clamp(confirmScroll, 0, confirmHidden);
        int bx = left + (panelWidth - bw) / 2, by = top + (panelHeight - bh) / 2;
        addRenderableOnly((g, mx, my, dt) -> {
            // In front of the menu's own words, which stand a little before what is filled after them (and so are the two
            // buttons below: render puts this back).
            g.pose().translate(0, 0, 50);
            g.fill(left, top, left + panelWidth, top + panelHeight, 0xB0080B0F);
            g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, RED);
            g.fill(bx, by, bx + bw, by + bh, BG);
            g.fill(bx, by, bx + bw, by + 20, 0xFF3A2226);
            g.drawString(font, font.plainSubstrByWidth(c.title(), text), bx + 12, by + 6, RED, false);
            g.enableScissor(bx, by + 26, bx + bw, by + 26 + tall);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), bx + 12, by + 27 + i * 11 - confirmScroll, TEXT, false);
            g.disableScissor();
            if (confirmHidden > 0) {
                int thumb = Math.max(10, tall * tall / (tall + confirmHidden)), sy = by + 26 + (tall - thumb) * confirmScroll / confirmHidden;
                g.fill(bx + bw - 6, by + 26, bx + bw - 4, by + 26 + tall, RULE);
                g.fill(bx + bw - 6, sy, bx + bw - 4, sy + thumb, RED);
            }
        });
        int under = by + bh - 3 - rows * 25;
        for (int i = 0; i < c.answers().size(); i++) {
            Answer a = c.answers().get(i);
            button(a.text(), i % 2 == 0 ? bx + 12 : bx + bw - 12 - each, under + i / 2 * 25, each, 21, () -> { confirm = null; a.does().run(); if (minecraft != null && minecraft.screen == this) rebuildWidgets(); }, true, false, RED, a.tip());
        }
        button("Back", bx + bw - 12 - each, under + (rows - 1) * 25, each, 21, () -> { confirm = null; rebuildWidgets(); }, true, false, TEXT, "Change nothing.");
    }

    // ------------------------------------------------------------------
    // The screen itself
    // ------------------------------------------------------------------

    @Override public void tick() { if (++refreshTicks >= 40) { refreshTicks = 0; send(Action.REFRESH); } }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256 && confirm != null) { confirm = null; rebuildWidgets(); return true; }
        if (key == 256 && !search.isEmpty()) { search = ""; rebuildWidgets(); return true; }
        int change = switch (key) { case 266 -> -(bodyBottom - bodyFrom()); case 267 -> bodyBottom - bodyFrom(); default -> 0; };
        if (change != 0 && confirm == null) { scrollTo(scrolled() + change); rebuildWidgets(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy == 0) return super.mouseScrolled(mx, my, dx, dy);
        if (confirm != null) { confirmScroll = Math.clamp(confirmScroll - (int) (dy * 22), 0, confirmHidden); return true; }
        if (my < bodyTop || my >= bodyBottom) return super.mouseScrolled(mx, my, dx, dy);
        if (mx >= left && mx < x()) playerScroll -= (int) Math.signum(dy);
        else if (search.isBlank() && listed(page) && mx >= x() && mx < x() + listWidth()) listScroll.merge(key(), -(int) Math.signum(dy), Integer::sum);
        else if (mx >= x() && mx < left + panelWidth) scrollTo(scrolled() - (int) (dy * 24));
        else return super.mouseScrolled(mx, my, dx, dy);
        rebuildWidgets(); return true;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, width, height, 0xA0000000);
        g.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, RULE);
        g.fill(left, top, left + panelWidth, top + panelHeight, BG);
        g.fill(left, top, left + panelWidth, top + 34, PANEL); g.fill(left, top, left + 3, top + 34, TEAL);
        if (narrow()) g.drawString(font, "ADMIN", left + 10, top + 13, TEAL, false);
        else {
            g.drawString(font, "HEROES EVOLVED", left + 11, top + 8, TEXT, false);
            g.drawString(font, "ADMIN MENU", left + 11, top + 20, TEAL, false);
        }
        g.fill(left + 5, bodyTop - 1, left + sidebar + 8, bodyBottom, PANEL);
        g.enableScissor(x(), bodyFrom(), x() + w(), bodyBottom);
        for (int[] bar : bars) g.fill(bar[0], y(bar[1]), bar[0] + 1, y(bar[2]), bar[3]);
        for (Label l : labels) if (l.y + 9 >= bodyFrom() && l.y < bodyBottom) g.drawString(font, font.plainSubstrByWidth(l.text, l.width), l.x, l.y, l.colour, false);
        g.disableScissor();
        for (Label l : still) g.drawString(font, font.plainSubstrByWidth(l.text, l.width), l.x, l.y, l.colour, false);
        if (maxScroll > 0) {
            int track = bodyBottom - bodyFrom(), thumb = Math.max(16, track * track / (track + maxScroll));
            int sy = bodyFrom() + (track - thumb) * scrolled() / maxScroll;
            g.fill(left + panelWidth - 7, bodyFrom(), left + panelWidth - 5, bodyBottom, RULE);
            g.fill(left + panelWidth - 7, sy, left + panelWidth - 5, sy + thumb, TEAL);
        }
        g.fill(left + 8, bodyBottom + 4, left + panelWidth - 8, bodyBottom + 5, RULE);
        long on = ClientAdminState.get().players().stream().filter(PlayerEntry::online).count();
        g.drawString(font, font.plainSubstrByWidth((target() == null ? "Nobody selected" : "Selected: " + target().name() + (target().online() ? "" : " (offline: edits wait for login)"))
                + "  |  " + on + " online, " + (ClientAdminState.get().players().size() - on) + " offline", panelWidth - 20), left + 10, bodyBottom + 9, TEAL, false);
        // (An answer longer than the line says so: pointing at it shows all of it.)
        boolean more = font.width(feedback) > panelWidth - 22;
        g.drawString(font, more ? font.plainSubstrByWidth(feedback, panelWidth - 22 - font.width(MORE)) + MORE : feedback, left + 10, bodyBottom + 21, TEXT, false);
        g.pose().pushPose();
        super.render(g, mx, my, dt);
        g.pose().popPose();
        if (confirm != null) return;
        if (my >= bodyBottom + 19 && my < bodyBottom + 32 && mx >= left && mx < left + panelWidth) g.renderTooltip(font, font.split(Component.literal(feedback), Math.min(350, panelWidth - 24)), mx, my);
        for (Label l : labels) if (l.y >= bodyFrom() && l.y + 9 < bodyBottom && font.width(l.text) > l.width && mx >= l.x && mx < l.x + l.width && my >= l.y && my < l.y + 10) g.renderTooltip(font, font.split(Component.literal(l.text), 260), mx, my);
    }
    private static String powerName(String power) {
        if (power.isEmpty()) return "No power assigned";
        var id = ResourceLocation.tryParse(power); return id == null ? power : Component.translatable("ability." + id.getNamespace() + "." + id.getPath()).getString();
    }
    private void send(Action action) { send(action, "", 0); }
    private void send(Action action, String argument, int value) {
        UUID target = selectedPlayer != null ? selectedPlayer : minecraft != null && minecraft.player != null ? minecraft.player.getUUID() : new UUID(0, 0);
        // A refresh carries the player search, so the server lists the offline players it matches.
        PacketDistributor.sendToServer(new AdminActionPayload(action, target, action == Action.REFRESH || action == Action.OPEN ? playerFilter : argument, value));
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public boolean isPauseScreen() { return false; }

    /** (The player's items, {@link PlayerItemsScreen}, has the same buttons.) */
    static final class ConsoleButton extends Button {
        private final boolean selected;
        private final int colour;
        /** Not null: a line of a list, its name on the left and this after it, as much as there is room for. */
        private final @Nullable String aside;
        ConsoleButton(int x, int y, int width, int height, Component label, OnPress pressed, boolean selected, int colour, @Nullable String aside) {
            super(x, y, width, height, label, pressed, DEFAULT_NARRATION);
            this.selected = selected; this.colour = colour; this.aside = aside;
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, selected ? 0xFF26483F : isHoveredOrFocused() && active ? 0xFF344958 : PANEL);
            g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, selected ? TEAL : RULE);
            if (selected) g.fill(getX(), getY(), getX() + 2, getY() + height, TEAL);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            String text = cut(getMessage().getString(), width - 8);
            int line = getY() + (height - 9) / 2;
            if (aside == null) { g.drawCenteredString(font, text, getX() + width / 2, line, !active ? 0xFF61707C : selected ? TEAL : colour); return; }
            g.drawString(font, text, getX() + 7, line, active ? colour : 0xFF61707C, false);
            int room = room(width, font.width(text));
            if (room == 0 || aside.isEmpty()) return;
            String rest = cut(aside, room);
            g.drawString(font, rest, getX() + width - 7 - font.width(rest), line, 0xFF6F8494, false);
        }
        /** How much of a line {@code width} wide is left for its aside after a name {@code name} wide: nothing under 40. */
        static int room(int width, int name) { int room = width - name - 30; return room < 40 ? 0 : room; }
        private static String cut(String text, int most) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            return font.width(text) <= most ? text : font.plainSubstrByWidth(text, Math.max(1, most - 7)) + "…";
        }
    }
}
