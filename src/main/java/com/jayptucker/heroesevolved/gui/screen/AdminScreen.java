package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.jayptucker.heroesevolved.network.AdminStatePayload.PlayerEntry;
import com.jayptucker.heroesevolved.network.ClientAdminState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Operator console. Server-owned event state, independent target selection and scrollable pages. */
public final class AdminScreen extends Screen {
    private static final int BG = 0xFF11171E, PANEL = 0xFF19222C, RULE = 0xFF303E4C;
    private static final int TEXT = 0xFFE5EDF4, MUTED = 0xFF99ADBE, GOLD = 0xFFF2C66D;
    private static final int TEAL = 0xFF68D8C5, RED = 0xFFEF8A87;
    private enum Tab { PLAYER, EVENTS, STORY, DEBUG, COMMANDS }
    private static Tab tab = Tab.PLAYER;
    private static UUID selectedPlayer;
    private static int powerIndex, playerScroll, eventScroll;
    private static String selectedEvent = "eclipse";
    /** The skill tree reset: which tree (an index into {@link #resetScopes}), whether the class goes, and the confirm step. */
    private static int resetIndex;
    private static boolean resetClass, confirmingReset;
    private static UUID resetFor;
    /** The empath's copied set the Mimicry sets controls act on (an index into the player's sets). */
    private static int setIndex;
    /** The Journal objective the Objectives controls act on (an index into {@code Objectives.ALL}). */
    private static int objectiveIndex;
    private final int[] scroll = new int[Tab.values().length];
    private String commandFilter = "";
    /** The player search, sent with every refresh: the server lists offline players matching it. */
    private static String playerFilter = "";
    private EditBox commandSearch, playerSearch;
    private int left, top, panelWidth, panelHeight, sidebar, bodyTop, bodyBottom, maxScroll, refreshTicks;
    private String lastEvent = "";
    private String feedback = "Select a player. Event cards show where their controls act.";
    private final List<Label> labels = new ArrayList<>();
    private record Label(int x, int y, int width, String text, int colour) {}

    public AdminScreen() { super(Component.literal("Heroes Evolved | Admin")); }
    public static void showPlayer() { tab = Tab.PLAYER; }
    public static void showWorld() { tab = Tab.EVENTS; selectedEvent = "eclipse"; }
    public static void showIncidents() { showEvent("gifts"); }
    public static void showDebug() { tab = Tab.DEBUG; }
    public static void showCommands() { tab = Tab.COMMANDS; }
    public static void showStory() { tab = Tab.STORY; selectedEvent = "sylar"; }
    public static void showStory(String id) { tab = Tab.STORY; selectedEvent = id; }
    public static void showEvent(String id) { selectedEvent = id; tab = Tab.EVENTS; }
    public void onStateUpdated() {
        boolean editing = commandSearch != null && getFocused() == commandSearch;
        boolean searching = playerSearch != null && getFocused() == playerSearch;
        int cursor = editing ? commandSearch.getCursorPosition() : searching ? playerSearch.getCursorPosition() : 0;
        String focused = getFocused() instanceof Button b ? b.getMessage().getString() : "";
        if (!ClientAdminState.get().feedback().isEmpty()) feedback = ClientAdminState.get().feedback();
        rebuildWidgets();
        if (editing && commandSearch != null) { setFocused(commandSearch); commandSearch.setCursorPosition(cursor); }
        if (searching && playerSearch != null) { setFocused(playerSearch); playerSearch.setCursorPosition(cursor); }
        if (!focused.isEmpty()) for (var child : children())
            if (child instanceof Button b && b.active && b.getMessage().getString().equals(focused)) { setFocused(b); break; }
    }
    private int x() { return left + sidebar + 18; }
    private int w() { return panelWidth - sidebar - 30; }
    private int y(int offset) { return bodyTop + offset - scroll[tab.ordinal()]; }
    private PlayerEntry target() {
        return ClientAdminState.get().players().stream().filter(p -> p.id().equals(selectedPlayer)).findFirst().orElse(null);
    }

    @Override protected void init() {
        panelWidth = Math.min(740, width - 12); panelHeight = Math.min(420, height - 12);
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2;
        sidebar = panelWidth < 480 ? 92 : 118;
        bodyTop = top + 72; bodyBottom = top + panelHeight - 38;
        labels.clear(); maxScroll = 0;
        var state = ClientAdminState.get();
        if (state.players().stream().noneMatch(p -> p.id().equals(selectedPlayer)))
            selectedPlayer = state.players().isEmpty() ? null : state.players().getFirst().id();
        button("Refresh", left + panelWidth - 88, top + 9, 55, () -> send(Action.REFRESH), true, false, "Refresh; also updates every two seconds.");
        button("X", left + panelWidth - 29, top + 9, 20, this::onClose, true, false, "Close (Esc)");
        String[] names = {"Players", "Events", "Story", "Debug", "Commands"}; int each = (w() - 3 * (names.length - 1)) / names.length;
        for (Tab t : Tab.values()) button(names[t.ordinal()], x() + t.ordinal() * (each + 3), top + 40, each,
                () -> { tab = t; eventScroll = 0; rebuildWidgets(); }, true, tab == t, names[t.ordinal()] + " controls");
        playerSearch = new EditBox(font, left + 8, top + 56, sidebar - 4, 16, Component.literal("Find a player"));
        playerSearch.setMaxLength(40);
        playerSearch.setValue(playerFilter);
        playerSearch.setHint(Component.literal("Name or UUID…"));
        playerSearch.setTooltip(Tooltip.create(Component.literal("Find online and offline players by part of a name or UUID. Offline players are read from their saved files.")));
        playerSearch.setResponder(value -> {
            int cursor = playerSearch.getCursorPosition();
            playerFilter = value; playerScroll = 0; send(Action.REFRESH);
            rebuildWidgets(); setFocused(playerSearch); playerSearch.setCursorPosition(cursor);
        });
        addRenderableWidget(playerSearch);
        int visible = Math.max(1, (bodyBottom - top - 78) / 25);
        playerScroll = Math.clamp(playerScroll, 0, Math.max(0, state.players().size() - visible));
        for (int i = 0; i < visible && playerScroll + i < state.players().size(); i++) {
            var p = state.players().get(playerScroll + i);
            String text = p.online() ? p.name() : "○ " + p.name() + (p.pending().isEmpty() ? "" : " +" + p.pending().size());
            String tip = p.online() ? p.name() + " | Level " + p.level() + "\n" + powerName(p.powerId()) + "\n" + p.whereabouts()
                    : p.name() + " | OFFLINE\n" + p.whereabouts() + (p.pending().isEmpty() ? "" : "\n" + p.pending().size() + " edit(s) waiting for their login");
            button(text, left + 8, top + 78 + i * 25, sidebar - 4, () -> {
                selectedPlayer = p.id(); send(Action.REFRESH); rebuildWidgets();
            }, true, p.id().equals(selectedPlayer), tip);
        }
        switch (tab) {
            case PLAYER -> { if (target() != null) player(target(), state); }
            case EVENTS, STORY -> events(state);
            case DEBUG -> debug(state);
            case COMMANDS -> commands(state);
        }
        int old = scroll[tab.ordinal()]; scroll[tab.ordinal()] = Math.clamp(old, 0, maxScroll);
        if (old != scroll[tab.ordinal()]) rebuildWidgets();
    }

    private void player(PlayerEntry p, AdminStatePayload state) {
        label(0, p.name() + " / Level " + p.level() + " of " + top(p, state) + (p.online() ? "" : "  (offline)"), GOLD);
        label(15, powerName(p.powerId()) + (p.powerId().isEmpty() ? "" : p.awakened() ? " (awake)" : " (dormant)"), TEXT);
        label(30, "Mastery " + NumberFormat.getIntegerInstance().format(p.mastery()) + " / " + NumberFormat.getIntegerInstance().format(p.masteryForNextLevel()), MUTED);
        label(44, "Stamina " + (p.unlimitedEnergy() ? "unlimited" : p.energy() + " / " + p.maximumEnergy()), TEAL);
        int at = wrap(x(), 59, w(), p.whereabouts() + (p.team().isEmpty() ? "" : "  |  Team: " + p.team()), MUTED) + 4;
        if (!p.online()) at = wrap(x(), at, w(), "OFFLINE: these figures are their saved file. Edits wait below and apply the moment they join; their file is never written.", GOLD) + 4;
        if (!p.pending().isEmpty()) {
            heading(at + 6, "WAITING FOR LOGIN / " + p.pending().size()); at += 23;
            for (int i = 0; i < p.pending().size(); i++) {
                int index = i;
                int bw = 58;
                labels.add(new Label(x(), y(at + 6), w() - bw - 6, (i + 1) + ". " + p.pending().get(i), TEXT));
                body("Cancel", x() + w() - bw, at, bw, () -> send(Action.CANCEL_PENDING, "", index), true, "Drop this waiting edit: " + p.pending().get(i));
                at += 23;
            }
            row(at, spec("Cancel all waiting", Action.CANCEL_PENDING, "", -1, true, "Drop every edit waiting for " + p.name() + "."));
            at += 25;
        }
        if (p.online() && !p.applied().isEmpty()) {
            heading(at + 6, "APPLIED AT THEIR LAST LOGIN"); at += 22;
            for (String line : p.applied()) at = wrap(x(), at, w(), line, MUTED) + 2;
        }
        at += 10; heading(at, "POWER ASSIGNMENT"); at += 16;
        if (!state.powers().isEmpty()) {
            powerIndex = Math.floorMod(powerIndex, state.powers().size()); String power = state.powers().get(powerIndex);
            body("<", x(), at, 22, () -> { powerIndex--; rebuildWidgets(); }, true, "Previous power");
            body(powerName(power), x() + 25, at, w() - 50, () -> { powerIndex++; rebuildWidgets(); }, true,
                    "Choose power " + (powerIndex + 1) + " / " + state.powers().size() + ". Click to cycle forward.");
            body(">", x() + w() - 22, at, 22, () -> { powerIndex++; rebuildWidgets(); }, true, "Next power");
            at += 25;
            row(at, spec("Give awake", Action.GIVE_POWER, power, 0, true, "Replace with the chosen awakened power. Unique ownership applies."),
                    spec("Dormant", Action.GIVE_DORMANT_POWER, power, 0, true, "Assign without an awakening scene."),
                    spec("Remove", Action.REMOVE_POWER, !p.powerId().isEmpty(), "Remove their power."));
            at += 32;
        }
        at = newPowers(p, state, x(), at, w()) + 7;
        heading(at, "PROGRESSION"); at += 16;
        int top = top(p, state);
        boolean climbs = top > com.jayptucker.heroesevolved.progression.PowerLevels.MAX;
        int[] levels = climbs ? new int[] {p.level() - 1, 1, 10, 15, 20, 30, p.level() + 1} : new int[] {p.level() - 1, 1, 10, 15, 20, p.level() + 1};
        Spec[] buttons = new Spec[levels.length];
        for (int i = 0; i < levels.length; i++) buttons[i] = spec(i == 0 ? "-1" : i == levels.length - 1 ? "+1" : i == 1 ? "Lv 1" : "" + levels[i],
                Action.SET_LEVEL, "", levels[i], levels[i] >= 1 && levels[i] <= top && levels[i] != p.level(), "Set Power Level to " + levels[i] + ".");
        row(at, buttons); at += 25;
        row(at, spec("+100", Action.ADD_MASTERY, "", 100, true, "Grant 100 Mastery."), spec("+1,000", Action.ADD_MASTERY, "", 1000, true, "Grant 1,000 Mastery."), spec("+10,000", Action.ADD_MASTERY, "", 10000, true, "Grant 10,000 Mastery."),
                spec("Fresh day", Action.FRESH_DAY, true, "Today's everyday Mastery counts in full again (the daily limit starts over).")); at += 25;
        if (!p.today().isEmpty()) at = wrap(x(), at, w(), "Today: " + p.today() + ".", MUTED) + 6;
        row(at, spec("Awaken", Action.AWAKEN, !p.powerId().isEmpty() && !p.awakened(), "Awaken with their first scene."), spec("Reset progress", Action.RESET_PROGRESS, true, "Reset this player's Power Level to 1 and Mastery to zero.")); at += 32;
        heading(at, "CLASS & SKILLS"); at += 16;
        at = wrap(x(), at, w(), p.build().isEmpty() ? "No power, so no class or skills." : p.build(), MUTED) + 5;
        boolean awake = !p.powerId().isEmpty() && (p.awakened() || !p.online());
        Spec[] classes = new Spec[com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES.size()];
        for (int i = 0; i < classes.length; i++) {
            String role = com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES.get(i);
            String title = role.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + role.substring(1);
            classes[i] = spec(title, Action.SET_CLASS, role, 0, awake && !p.build().startsWith("Class " + title), "Choose the " + title + " class: free, as on the Build page. Switching needs ten seconds out of combat.");
        }
        row(at, classes); at += 25;
        row(at, spec("Reset loadout", Action.RESET_LOADOUT, awake, "Put ability keys 1 to 8 back to their defaults."),
                spec("Reset ranks", Action.RESET_RANKS, !p.powerId().isEmpty(), "Every move of their power back to Rank I."));
        at += 32;
        at = trees(p, at);
        heading(at, "SKILL POINTS / GIVE & TAKE"); at += 16;
        String keep = "\nLearned skills stay; a reset refunds against the new total.";
        int training = com.jayptucker.heroesevolved.skills.SkillTreeData.Build.MAX_TRAINING;
        row(at, spec("+2 training", Action.ADD_TRAINING, !p.powerId().isEmpty(), "Two training points for the power they hold (at most " + training + " count, so this gives nothing once they have them)."),
                spec("Give 1 back", Action.TAKE_SKILL_POINTS, "", -1, p.build().contains(" taken") || !p.online(), "Give back one point you took. Only taken points can come back."));
        at += 25;
        row(at, spec("Take 1 point", Action.TAKE_SKILL_POINTS, "", 1, true, "Take one skill point away from every build." + keep),
                spec("Take 5", Action.TAKE_SKILL_POINTS, "", 5, true, "Take five skill points away." + keep));
        at += 32;
        at = reset(p, at);
        at = mimicSets(p, at);
        at = objectives(p, at);
        heading(at, "RECOVERY & TRAVEL"); at += 16;
        row(at, spec("Refill stamina", Action.REFILL_ENERGY, true, "Fill stamina."), spec("Full heal", Action.FULL_HEAL, true, "Restore health and food; clear effects and fire.")); at += 25;
        boolean other = minecraft != null && minecraft.player != null && !minecraft.player.getUUID().equals(p.id());
        row(at, spec("Go to player", Action.TELEPORT_TO, other, "Teleport yourself to this player and dimension."), spec("Bring here", Action.BRING_HERE, other, "Teleport them to your position and dimension."));
        extent(at + 27);
    }

    /**
     * Who gets which of the new world's powers (newpower/Choices), for this player, here or not: each power's button sets it
     * for them and the one set is lit; then the mark, and the ways to clear. Everything acts at once; once theirs has
     * woken the server refuses and says why, at the foot of the console. On the Players page, and under "New powers waking".
     */
    private int newPowers(PlayerEntry p, AdminStatePayload state, int x, int at, int w) {
        var its = p.newPower();
        labels.add(new Label(x, y(at), w, "NEW WORLD POWER (2.0) / " + p.name(), TEAL)); at += 14;
        at = wrap(x, at, w, its.line(), TEXT) + 4;
        if (!p.online()) at = wrap(x, at, w, "These act at once: nothing here waits for their login.", MUTED) + 4;
        var powers = com.jayptucker.heroesevolved.newpower.NewPowers.all();
        int across = w < 300 ? 2 : 4, each = (w - 4 * (across - 1)) / across;
        for (int i = 0; i < powers.size(); i++) {
            String power = powers.get(i).toString(), title = powerName(power);
            String other = state.players().stream().filter(e -> !e.id().equals(p.id()) && e.newPower().set().equals(power)).map(PlayerEntry::name).findFirst().orElse(null);
            pick(title, x + i % across * (each + 4), at + i / across * 25, each, () -> send(Action.NEW_POWER_SET, power, 0), its.set().equals(power),
                    "Set " + title + " for " + p.name() + ". It beats the priority marks, the usual order and who had Space-Time. You can change it until their power has woken."
                            + (other == null ? "" : "\nSet for " + other + " now: this moves it to " + p.name() + ".")
                            + (powers.get(i).equals(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING) ? "\nThe shards of the blade go to them." : ""));
        }
        at += (powers.size() + across - 1) / across * 25;
        int third = (w - 8) / 3;
        pick(its.marked() ? "Unmark" : "Priority", x, at, third, () -> send(Action.NEW_POWER_MARK, "", its.marked() ? 2 : 1), its.marked(),
                (its.marked() ? "Take their mark away." : "Mark " + p.name() + " as a priority player, up to four.")
                        + " The main four (Worldwalking, Redshift, Aurora, Sunborn) go to the marked before anyone else. Whoever had Space-Time has one of them without a mark.");
        pick("Clear", x + third + 4, at, third, () -> send(Action.NEW_POWER_CLEAR), false, "Nothing is set for " + p.name() + " any more, and they aren't marked. A power already asleep in them stays.");
        pick("Clear all", x + 2 * (third + 4), at, third, () -> send(Action.NEW_POWER_CLEAR_ALL), false, "For every player: nothing is set, and nobody is marked. Powers already asleep or awake in somebody stay.");
        return at + 25;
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
        body("Reset tree", x() + 3 * (each + 4), at, each, () -> { send(Action.MIMIC_SET_RESET_TREE, set.power(), 1); rebuildWidgets(); },
                waits(Action.MIMIC_SET_RESET_TREE) && (set.spent() > 0 || !set.role().isEmpty()), "Refund this set's skills and class; its Set Level stays.");
        body("Reset set", x() + 4 * (each + 4), at, each, () -> { send(Action.MIMIC_SET_RESET, set.power(), 1); rebuildWidgets(); },
                waits(Action.MIMIC_SET_RESET), "This set back to Set Level 1, with an empty tree and no class.");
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
        heading(at, "OBJECTIVES / QUESTS"); at += 16;
        int done = (int) all.stream().filter(o -> p.objectives().contains(o.id())).count();
        at = wrap(x(), at, w(), done + " of " + all.size() + " done. Completing one ticks its quest in the FTB Quests chapter too;"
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
        body("Complete all", x() + 2 * (each + 4), at, each, () -> { send(Action.COMPLETE_OBJECTIVE, "all", 0); rebuildWidgets(); },
                waits(Action.COMPLETE_OBJECTIVE) && done < all.size(), "Mark every open objective done, with one toast."
                        + (p.online() ? "" : "\nOffline: waits for their login."));
        return at + 32;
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
            body("Reset tree…", x() + 2 * (each + 4), at, each, () -> { confirmingReset = true; rebuildWidgets(); }, can,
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
        }, can, "Reset " + what + " now" + (p.online() ? "." : ", or when they join."));
        body("Back", x() + each + 4, at, each, () -> { confirmingReset = false; rebuildWidgets(); }, true, "Don't reset anything.");
        return at + 33;
    }

    private void events(AdminStatePayload state) {
        var entries = state.events().stream().filter(e -> e.story() == (tab == Tab.STORY)).toList();
        if (entries.isEmpty()) { label(0, "Waiting for event state...", MUTED); return; }
        EventEntry event = entries.stream().filter(e -> e.id().equals(selectedEvent)).findFirst().orElse(entries.getFirst());
        selectedEvent = event.id(); int listW = panelWidth < 480 ? 96 : 124;
        int visible = Math.max(1, (bodyBottom - bodyTop - 16) / 25);
        if (!lastEvent.equals(selectedEvent)) {
            int index = entries.indexOf(event);
            if (index < eventScroll || index >= eventScroll + visible) eventScroll = Math.max(0, index - visible + 1);
            lastEvent = selectedEvent;
        }
        eventScroll = Math.clamp(eventScroll, 0, Math.max(0, entries.size() - visible));
        for (int i = 0; i < visible && eventScroll + i < entries.size(); i++) {
            EventEntry e = entries.get(eventScroll + i);
            button((e.active() ? "* " : "") + e.title(), x(), bodyTop + i * 25, listW, () -> {
                selectedEvent = e.id(); scroll[tab.ordinal()] = 0; rebuildWidgets();
            }, true, e.id().equals(event.id()), e.title() + "\n" + e.status());
        }
        labels.add(new Label(x(), bodyBottom - 11, listW, entries.size() + " events | scroll", MUTED));
        int dx = x() + listW + 12, dw = w() - listW - 12, at = 0;
        at = wrap(dx, at, dw, event.title(), GOLD) + 5;
        // A row of settings (AdminEvents.SETTINGS) reads as settings: changed or not, buttons that change them, a reset.
        boolean settings = com.jayptucker.heroesevolved.admin.AdminEvents.setting(event.id());
        // A row of upkeep tools (AdminEvents.tool) has nothing running to cancel: it reads as found or all clear.
        boolean tool = com.jayptucker.heroesevolved.admin.AdminEvents.tool(event.id());
        at = wrap(dx, at, dw, settings ? event.active() ? "CHANGED FROM DEFAULTS" : "DEFAULTS"
                : tool ? com.jayptucker.heroesevolved.admin.AdminEvents.toolState(event.id(), event.active())
                : event.active() ? "ACTIVE / QUEUED" : "IDLE", event.active() ? TEAL : MUTED) + 8;
        at = wrap(dx, at, dw, event.scope(), MUTED) + 10;
        at = wrap(dx, at, dw, event.status(), TEXT) + 12;
        for (int i = 0; i < event.starts().size(); i++) {
            int variant = i;
            body(event.starts().get(i), dx, at, dw, () -> send(Action.EVENT_START, event.id(), variant), event.canStart(),
                    (settings ? "Change " : tool ? "" : "Start ") + event.starts().get(i) + ". " + event.scope()); at += 25;
        }
        if (settings) body("Reset to defaults", dx, at + 5, dw, () -> send(Action.EVENT_CANCEL, event.id(), 0), event.active(),
                "Put every setting here back to the mod's own. " + event.scope());
        else if (!tool) body("Cancel event", dx, at + 5, dw, () -> send(Action.EVENT_CANCEL, event.id(), 0), true, "Cancel this event and its queued starts. " + event.scope());
        at += 35;
        if (event.id().equals("sylar")) {
            body("Advance story", dx, at, dw, () -> send(Action.SYLAR_NEXT), target() != null, "Advance the story one step: wake him, let him out, then this player's next sighting."); at += 25;
            body("Give Repair Ticket", dx, at, dw, () -> send(Action.SYLAR_TICKET), target() != null, "Give this player a Collection ticket (it opens once he is beaten at the End)."); at += 25;
        }
        if (event.id().equals(com.jayptucker.heroesevolved.admin.AdminEvents.NEW_POWERS)) {
            if (target() != null) at = newPowers(target(), state, dx, at - 20, dw) + 6;
            // Everyone it concerns, here or not (the player search narrows this list as it does the one on the left).
            var known = state.players().stream().filter(e -> e.newPower().known()).toList();
            if (!known.isEmpty()) { labels.add(new Label(dx, y(at), dw, "EVERYONE", TEAL)); at += 14; }
            for (var e : known) at = wrap(dx, at, dw, e.name() + (e.online() ? "" : " (offline)") + " | " + e.newPower().line(), e.online() ? TEXT : MUTED) + 3;
        }
        if (event.id().equals("prologue")) {
            body("Jump all to pods", dx, at, dw, () -> send(Action.SKIP_TO_POD), state.world().has(AdminStatePayload.World.LAST_DAY), "Skip the shared Last Day to the cryopods."); at += 25;
        }
        extent(at + 5);
    }

    private void debug(AdminStatePayload state) {
        heading(0, "LIVE SERVER DIAGNOSTICS"); int at = 18;
        for (String line : state.diagnostics()) at = wrap(x(), at, w(), line, MUTED) + 4;
        at += 9; heading(at, "SELECTED PLAYER / TESTING"); at += 18;
        var p = target(); boolean player = p != null;
        row(at, spec("God: " + (player && p.godMode() ? "ON" : "OFF"), Action.TOGGLE_GOD_MODE, "", player && p.godMode() ? 2 : 1, player, "Prevent all damage and death. Gold outline while enabled."), spec("Free stamina: " + (player && p.unlimitedEnergy() ? "ON" : "OFF"), Action.TOGGLE_UNLIMITED_ENERGY, "", player && p.unlimitedEnergy() ? 2 : 1, player, "Toggle unlimited stamina.")); at += 25;
        row(at, spec("Reset cooldowns", Action.RESET_COOLDOWNS, player, "Clear all ability cooldowns."), spec("Cancel awakening", Action.CANCEL_INTRO, player, "Cancel this player's awakening. Cancel time visions under Story.")); at += 25;
        row(at, spec("Give tuned radio", Action.GIVE_RADIO, player, "Give a walkie-talkie on 101.10 FM."),
                spec("Reset Formula", Action.RESET_FORMULA, player, "Clear this body's Formula history: no tolerance, no wait between doses, and its blood order starts again. The Story line shows it.")); at += 25;
        row(at, spec("Shanti: infect", Action.SHANTI_INFECT, player, "Give this body the Shanti strain, as a thrown vial would. The Story line shows its stage."),
                spec("Shanti: worsen", Action.SHANTI_WORSEN, player, "Move their strain on to its next stage: strain, then silence, then (if the server allows it) the power is lost for good."),
                spec("Shanti: cure", Action.SHANTI_CURE, player, "Cure the strain: a silenced power answers again as it was, and the cure protects them for a while.")); at += 25;
        row(at, spec("Relics: found again", Action.RESET_RELICS, true, "Let Hiro's sword, the Haitian's necklace and the Ship's Compass be found again in this world (the next duel won against Sylar, the next man in the gray suit killed, the next time the Navigator falls). Use it only if the one that came out was deleted; the Diagnostics show where each stands."),
                spec("Give back taken power", Action.ABSORPTION_RETURN, player, "Power Absorption: if this player holds someone's power, it goes back to them; if someone holds theirs, it comes back to them. The Story line shows who holds what.")); at += 32;
        heading(at, "PLAYER GUIDANCE"); at += 17;
        row(at, spec("Replay tips", Action.RESET_GUIDANCE, player, "Enable tips and clear this player's saved field-note receipts."),
                spec("Give civilian journal", Action.GIVE_SURVIVOR_JOURNAL, player, "Give one of the recovered Book and Quills from the live loot table.")); at += 32;
        heading(at, "HERO TEAM"); at += 17;
        at = wrap(x(), at, w(), player && !p.team().isEmpty() ? "On " + p.team() + ". Allies are spared by every power." : "Not on a team.", MUTED) + 5;
        row(at, spec("Remove from team", Action.REMOVE_FROM_TEAM, player && !p.team().isEmpty(), "Take them off their team. A team left with one member closes. /heroesevolved teams has more.")); at += 32;
        heading(at, "COMPANY ATTENTION"); at += 17;
        row(at, spec("Clear", Action.SET_ATTENTION, "", 0, player, "Set attention to zero. Cancel operations under Events."), spec("Noticed", Action.SET_ATTENTION, "", 25, player, "Set attention to 25."), spec("Watched", Action.SET_ATTENTION, "", 50, player, "Set attention to 50."), spec("Hunted", Action.SET_ATTENTION, "", 100, player, "Set attention to 100.")); at += 34;
        heading(at, "EVENT CLEANUP / ENTIRE SERVER"); at += 17;
        at = wrap(x(), at, w(), "Stops world events, queued incidents and stories. Existing terrain damage and surviving mobs remain.", RED) + 7;
        row(at, spec("Cancel all events", Action.CANCEL_ALL_EVENTS, true, "Server-wide cleanup including queued village starts and Company operations.")); extent(at + 28);
    }

    private void commands(AdminStatePayload state) {
        commandSearch = new EditBox(font, x(), bodyTop, w(), 20, Component.literal("Filter mod commands"));
        commandSearch.setMaxLength(96);
        commandSearch.setValue(commandFilter);
        commandSearch.setHint(Component.literal("Search commands…"));
        commandSearch.setResponder(value -> {
            int cursor = commandSearch.getCursorPosition();
            commandFilter = value; scroll[Tab.COMMANDS.ordinal()] = 0;
            rebuildWidgets(); setFocused(commandSearch); commandSearch.setCursorPosition(cursor);
        });
        addRenderableWidget(commandSearch);
        String filter = commandFilter.toLowerCase(java.util.Locale.ROOT);
        var commands = state.commands().stream().filter(c -> c.toLowerCase(java.util.Locale.ROOT).contains(filter)).toList();
        labels.add(new Label(x(), bodyTop + 26, w(), commands.size() + " commands | edit in chat; runs as you", MUTED));
        int at = 44;
        for (String command : commands) {
            if (at - scroll[Tab.COMMANDS.ordinal()] >= 44)
                body(command, x(), at, w(), () -> minecraft.setScreen(new ChatScreen(command)), true,
                        command + "\nOpen in chat; replace <arguments> and press Enter. Uses your location and permission, not the selected player's.");
            at += 25;
        }
        extent(at + 3);
    }

    private record Spec(String text, Action action, String argument, int value, boolean active, String tip) {}
    private Spec spec(String text, Action action, boolean active, String tip) { return spec(text, action, "", 0, active, tip); }
    private Spec spec(String text, Action action, String arg, int value, boolean active, String tip) { return new Spec(text, action, arg, value, active, tip); }
    private void row(int offset, Spec... specs) {
        int each = (w() - 4 * (specs.length - 1)) / specs.length;
        for (int i = 0; i < specs.length; i++) {
            Spec s = specs[i]; boolean waits = waits(s.action());
            body(s.text(), x() + i * (each + 4), offset, each, () -> send(s.action(), s.argument(), s.value()), s.active() && waits,
                    waits ? s.tip() + (target() != null && !target().online() && s.action() != Action.CANCEL_PENDING ? "\nOffline: waits for their login." : "")
                            : s.tip() + "\nNeeds them online: it can't wait for their login.");
        }
    }
    /** Whether a button can act on the selected player now or at their login (the server asks the same question). */
    private boolean waits(Action action) {
        var p = target();
        return p == null || p.online() || com.jayptucker.heroesevolved.admin.AdminService.WAITS.contains(action)
                || action == Action.REMOVE_FROM_TEAM || action == Action.CANCEL_PENDING || action == Action.CANCEL_ALL_EVENTS
                || action == Action.RESET_RELICS;
    }
    /** How far this player's power can climb: 30 for one of the new world, unless this server caps levels lower. */
    private static int top(PlayerEntry p, AdminStatePayload state) {
        int max = com.jayptucker.heroesevolved.progression.PowerLevels.MAX;
        return state.maximumLevel() < max ? state.maximumLevel()
                : com.jayptucker.heroesevolved.progression.PowerLevels.top(p.powerId().substring(p.powerId().indexOf(':') + 1));
    }

    private void heading(int offset, String text) { label(offset, text, TEAL); }
    private void label(int offset, String text, int colour) { labels.add(new Label(x(), y(offset), w(), text, colour)); }
    private int wrap(int x, int offset, int width, String text, int colour) {
        for (var line : font.split(Component.literal(text), width)) {
            StringBuilder plain = new StringBuilder();
            line.accept((index, style, cp) -> { plain.appendCodePoint(cp); return true; });
            labels.add(new Label(x, y(offset), width, plain.toString(), colour)); offset += 11;
        }
        return offset;
    }
    private void extent(int height) { maxScroll = Math.max(0, height - bodyBottom + bodyTop); }
    private void body(String text, int x, int offset, int width, Runnable pressed, boolean active, String tip) {
        int y = y(offset); if (y >= bodyTop && y + 21 <= bodyBottom) button(text, x, y, width, pressed, active, false, tip);
    }
    /** One of a set, the chosen one lit. */
    private void pick(String text, int x, int offset, int width, Runnable pressed, boolean lit, String tip) {
        int y = y(offset); if (y >= bodyTop && y + 21 <= bodyBottom) button(text, x, y, width, pressed, true, lit, tip);
    }
    private void button(String text, int x, int y, int width, Runnable pressed, boolean active, boolean selected, String tip) {
        var button = new ConsoleButton(x, y, width, Component.literal(text), b -> pressed.run(), selected);
        button.active = active; button.setTooltip(Tooltip.create(Component.literal(tip))); addRenderableWidget(button);
    }
    @Override public void tick() { if (++refreshTicks >= 40) { refreshTicks = 0; send(Action.REFRESH); } }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        int change = switch (key) { case 266 -> -(bodyBottom - bodyTop); case 267 -> bodyBottom - bodyTop; default -> 0; };
        if (change != 0) { scroll[tab.ordinal()] = Math.clamp(scroll[tab.ordinal()] + change, 0, maxScroll); rebuildWidgets(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy == 0 || my < bodyTop || my >= bodyBottom) return super.mouseScrolled(mx, my, dx, dy);
        if (mx >= left && mx < x()) { playerScroll -= (int) Math.signum(dy); }
        else if ((tab == Tab.EVENTS || tab == Tab.STORY) && mx >= x() && mx < x() + (panelWidth < 480 ? 96 : 124)) eventScroll -= (int) Math.signum(dy);
        else if (mx >= x() && mx < x() + w()) scroll[tab.ordinal()] = Math.clamp(scroll[tab.ordinal()] - (int) (dy * 24), 0, maxScroll);
        else return super.mouseScrolled(mx, my, dx, dy);
        rebuildWidgets(); return true;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, width, height, 0xA0000000);
        g.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, RULE);
        g.fill(left, top, left + panelWidth, top + panelHeight, BG);
        g.fill(left, top, left + panelWidth, top + 34, PANEL); g.fill(left, top, left + 3, top + 34, TEAL);
        g.drawString(font, "HEROES EVOLVED", left + 11, top + 8, TEXT, false);
        g.drawString(font, "ADMIN CONSOLE", left + 11, top + 21, TEAL, false);
        g.fill(left + 5, top + 38, left + sidebar + 8, bodyBottom, PANEL);
        long on = ClientAdminState.get().players().stream().filter(PlayerEntry::online).count();
        g.drawString(font, font.plainSubstrByWidth(on + " ON / " + (ClientAdminState.get().players().size() - on) + " OFF", sidebar - 4), left + 10, top + 44, MUTED, false);
        g.enableScissor(x(), bodyTop, x() + w(), bodyBottom);
        for (Label l : labels) if (l.y + 9 >= bodyTop && l.y < bodyBottom) g.drawString(font, font.plainSubstrByWidth(l.text, l.width), l.x, l.y, l.colour, false);
        g.disableScissor();
        if (maxScroll > 0) {
            int track = bodyBottom - bodyTop, thumb = Math.max(16, track * track / (track + maxScroll));
            int sy = bodyTop + (track - thumb) * scroll[tab.ordinal()] / maxScroll;
            g.fill(left + panelWidth - 7, bodyTop, left + panelWidth - 5, bodyBottom, RULE);
            g.fill(left + panelWidth - 7, sy, left + panelWidth - 5, sy + thumb, TEAL);
        }
        g.fill(left + 8, bodyBottom + 6, left + panelWidth - 8, bodyBottom + 7, RULE);
        g.drawString(font, (target() == null ? "No target" : "Target: " + target().name() + (target().online() ? "" : " (offline: edits wait for login)")) + " | Live / 2s", left + 10, bodyBottom + 11, TEAL, false);
        g.drawString(font, font.plainSubstrByWidth(feedback, panelWidth - 22), left + 10, bodyBottom + 23, TEXT, false);
        super.render(g, mx, my, dt);
        if (my >= bodyBottom + 21 && my < bodyBottom + 34 && mx >= left && mx < left + panelWidth) g.renderTooltip(font, font.split(Component.literal(feedback), Math.min(350, panelWidth - 24)), mx, my);
        for (Label l : labels) if (l.y >= bodyTop && l.y + 9 < bodyBottom && font.width(l.text) > l.width && mx >= l.x && mx < l.x + l.width && my >= l.y && my < l.y + 10) g.renderTooltip(font, font.split(Component.literal(l.text), 260), mx, my);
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
    private static final class ConsoleButton extends Button {
        private final boolean selected;
        ConsoleButton(int x, int y, int width, Component label, OnPress pressed, boolean selected) { super(x, y, width, 21, label, pressed, DEFAULT_NARRATION); this.selected = selected; }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, selected ? 0xFF26483F : isHoveredOrFocused() && active ? 0xFF344958 : PANEL);
            g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, selected ? TEAL : RULE);
            if (selected) g.fill(getX(), getY(), getX() + 2, getY() + height, TEAL);
            var font = net.minecraft.client.Minecraft.getInstance().font; String text = getMessage().getString();
            if (font.width(text) > width - 8) text = font.plainSubstrByWidth(text, Math.max(1, width - 15)) + "…";
            boolean cleanup = getMessage().getString().startsWith("Cancel") || getMessage().getString().equals("Remove") || getMessage().getString().equals("Reset progress")
                    || getMessage().getString().equals("Confirm reset");
            boolean away = getMessage().getString().startsWith("○ ");
            g.drawCenteredString(font, text, getX() + width / 2, getY() + 6, !active ? 0xFF61707C : selected ? TEAL : cleanup ? RED : away ? MUTED : TEXT);
        }
    }
}
