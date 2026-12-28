package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.ClientObjectives;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.network.ClientJournalState;
import com.jayptucker.heroesevolved.network.ObjectiveActionPayload;
import com.jayptucker.heroesevolved.network.JournalRequestPayload;
import com.jayptucker.heroesevolved.network.StoryJournalPayload;
import com.jayptucker.heroesevolved.story.LastSignalService.Phase;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Objectives (things worth doing, each with a reward to claim: {@code journal/Objectives}, Trello #295), the current
 * signal objective, optional discoveries, and the player's story milestones. The Journal opens on the Objectives.
 */
public final class JournalScreen extends HeroScreen {
    private static final int LEAD = 0xFF60C8D0, BAD = 0xFFE06060;

    private enum Chapter {
        OBJECTIVES("Objectives"), SIGNAL("The Last Signal"), RECORDS("Records"), DREAMS("Dreams"), WAY_BACK("The way back"), WATCHMAKER("The watchmaker");
        final String title;
        Chapter(String title) { this.title = title; }
    }

    private static final String[][] MILESTONES = {
            {"The Last Day", "Stand in Odessa at 6:14 and escape the light."},
            {"No One Left Behind", "Carry a companion through space, or share stopped time."},
            {"A Place to Return", "Establish a spatial anchor."},
            {"The Butterfly Effect", "Successfully rewrite fifteen seconds."},
            {"The Road Not Taken", "Swap into your other self."}
    };

    private static Chapter last = Chapter.OBJECTIVES;
    private Chapter chapter = last;
    private int scroll;

    private JournalScreen(Screen parent) { super(Component.literal("Journal"), parent); }

    public static void open(Screen parent) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new JournalRequestPayload());
        Minecraft.getInstance().setScreen(new JournalScreen(parent));
    }

    /** Chooses the chapter to open in the UI preview. */
    public static void openAt(int chapter) { last = Chapter.values()[Math.clamp(chapter, 0, Chapter.values().length - 1)]; }

    /** New story progress arrived; the page reads it as it draws. */
    public void onContentsUpdated() { }

    @Override protected Tab tab() { return Tab.JOURNAL; }

    // ------------------------------------------------------------------

    @Override protected void renderPage(GuiGraphics g, int mouseX, int mouseY, float partial) {
        StoryJournalPayload journal = ClientJournalState.get();
        int x = contentLeft(), top = contentTop(), bottom = contentBottom() - 4;
        int sideW = Mth.clamp(contentWidth() / 4, 100, 140);
        // The chapters.
        for (int i = 0; i < Chapter.values().length; i++) {
            Chapter c = Chapter.values()[i];
            int y = top + i * 22;
            boolean active = c == chapter, over = mouseX >= x && mouseX < x + sideW && mouseY >= y && mouseY < y + 20;
            g.fill(x, y, x + sideW, y + 20, active ? theme.rowActive() : over ? theme.rowHover() : 0x44000000);
            if (active) g.fill(x, y, x + 2, y + 20, theme.accent());
            g.drawString(font, font.plainSubstrByWidth(title(c, journal), sideW - 10), x + 7, y + 3, active ? theme.accent() : theme.text(), false);
            String progress = progress(c, journal);
            if (!progress.isEmpty()) g.drawString(font, font.plainSubstrByWidth(progress, sideW - 10), x + 7, y + 11, theme.muted(), false);
            hits.add(new Hit(x, y, sideW, 20, () -> { chapter = c; last = c; scroll = 0; }, null));
        }
        int px = x + sideW + 8, pw = contentRight() - px;
        panel(g, px, top, pw, bottom - top);
        if (chapter == Chapter.OBJECTIVES) { renderObjectives(g, px, top, pw, bottom, mouseX, mouseY); return; }
        if (journal == null) {
            g.drawString(font, "Gathering your memories...", px + 8, top + 8, theme.muted(), false);
            return;
        }
        g.drawString(font, Component.literal(title(chapter, journal).toUpperCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.BOLD), px + 8, top + 6, theme.accent(), false);
        List<Line> lines = lines(journal, pw - 16);
        int areaTop = top + 18, visible = Math.max(0, (bottom - areaTop - 4) / 10);
        scroll = Mth.clamp(scroll, 0, Math.max(0, lines.size() - visible));
        g.enableScissor(px, areaTop, px + pw, bottom);
        for (int i = scroll; i < Math.min(lines.size(), scroll + visible); i++) {
            Line line = lines.get(i);
            g.drawString(font, line.text, px + 8 + line.indent, areaTop + (i - scroll) * 10, line.color, false);
        }
        g.disableScissor();
        if (lines.size() > visible) {
            int barH = bottom - areaTop - 4, thumb = Math.max(10, barH * visible / lines.size());
            int y = areaTop + (barH - thumb) * scroll / Math.max(1, lines.size() - visible);
            g.fill(px + pw - 3, areaTop, px + pw - 1, areaTop + barH, 0x33FFFFFF);
            g.fill(px + pw - 3, y, px + pw - 1, y + thumb, theme.accent());
        }
    }

    /** A chapter's name: the story's own page is Volume Two's for whoever has crossed into it. */
    private static String title(Chapter c, StoryJournalPayload j) { return c == Chapter.SIGNAL && j != null && j.crossed() ? second() ? "\"Truth and Consequences\"" : "\"Reborn\"" : c.title; }
    private static boolean second() { return com.jayptucker.heroesevolved.client.reborn.RebornClient.known().chapter() == 2; }

    private static String progress(Chapter c, StoryJournalPayload j) {
        if (c == Chapter.OBJECTIVES) {
            if (!ClientObjectives.known()) return "";
            int waiting = ClientObjectives.claimable();
            return waiting > 0 ? waiting + (waiting == 1 ? " reward to claim" : " rewards to claim")
                    : ClientObjectives.done() + " of " + ClientObjectives.all() + " done";
        }
        if (j == null) return "";
        if (c == Chapter.SIGNAL && j.crossed()) return second() ? "Volume Two, Chapter Two" : "Volume Two, Chapter One";
        return switch (c) {
            case OBJECTIVES -> "";
            case SIGNAL -> switch (j.signalPhase()) {
                case UNHEARD -> "search for the relay";
                case RECEIVED, SEARCHING -> "relay ruins";
                case ISOLATE, COOL -> "stasis annex";
                case RESCUE -> "extraction";
                case COMPLETE -> "both sleepers safe";
            };
            case RECORDS -> j.records().size() + " of " + j.recordTotal() + " found";
            case DREAMS -> j.memories().size() + " of " + j.memoryTotal() + " heard";
            case WAY_BACK -> Integer.bitCount(j.temporalMilestones() & 31) + " of " + MILESTONES.length;
            case WATCHMAKER -> switch (j.sylarChapter()) {
                case 0 -> "nothing yet";
                case 1 -> "the prisoner";
                case 2 -> "his cell is open";
                case 3 -> "beaten";
                default -> "beaten " + j.sylarDefeats() + "x";
            };
        };
    }

    // ------------------------------------------------------------------
    // Objectives
    // ------------------------------------------------------------------

    private static final int GOLD = 0xFFE8C766;

    /** One drawn row: an objective (or a part's heading when {@code objective} is null), its top and height. */
    private record Row(Objectives.Objective objective, Objectives.Part part, int y, int h, List<FormattedCharSequence> hint) {}

    /**
     * Every objective by part: a mark (open, reward waiting, claimed), its name and hint, its rewards as items, and a
     * button: Claim for a waiting reward, Track for an open one. The header has the tracker's on/off switch.
     */
    private void renderObjectives(GuiGraphics g, int px, int top, int pw, int bottom, int mouseX, int mouseY) {
        g.drawString(font, Component.literal("OBJECTIVES").withStyle(ChatFormatting.BOLD), px + 8, top + 6, theme.accent(), false);
        boolean hidden = ClientObjectives.hidden();
        int switchW = 92;
        button(g, px + pw - switchW - 6, top + 3, switchW, 13, Component.literal(hidden ? "Tracker: off" : "Tracker: on"), true, !hidden,
                mouseX, mouseY, () -> ObjectiveActionPayload.send(hidden ? Objectives.AUTO : Objectives.HIDDEN, false));
        if (!ClientObjectives.known()) {
            g.drawString(font, "Gathering your notes...", px + 8, top + 24, theme.muted(), false);
            return;
        }
        int areaTop = top + 20, areaBottom = bottom - 4, textW = pw - 16 - 62 - 86;
        List<Row> rows = new ArrayList<>();
        int y = 0;
        Objectives.Part part = null;
        for (Objectives.Objective o : mine()) {
            if (o.part() != part) {
                part = o.part();
                rows.add(new Row(null, part, y, 14, List.of()));
                y += 14;
            }
            List<FormattedCharSequence> hint = font.split(ClientObjectives.hint(o), textW);
            int h = Math.max(24, 12 + hint.size() * 9 + 4);
            rows.add(new Row(o, part, y, h, hint));
            y += h;
        }
        int total = y, view = areaBottom - areaTop;
        int offset = Mth.clamp(scroll * 10, 0, Math.max(0, total - view));
        scroll = offset / 10;
        Objectives.Objective current = ClientObjectives.current();
        g.enableScissor(px, areaTop, px + pw, areaBottom);
        for (Row row : rows) {
            int ry = areaTop + row.y() - offset;
            if (ry + row.h() < areaTop || ry > areaBottom) continue;
            if (row.objective() == null) {
                long done = Objectives.ALL.stream().filter(o -> o.part() == row.part() && ClientObjectives.listed(o) && ClientObjectives.state(o) > 0).count();
                long all = Objectives.ALL.stream().filter(o -> o.part() == row.part() && ClientObjectives.listed(o)).count();
                g.drawString(font, Component.translatable(row.part().key()).getString().toUpperCase(java.util.Locale.ROOT), px + 8, ry + 4, theme.accent(), false);
                String count = done + " / " + all;
                g.drawString(font, count, px + pw - 8 - font.width(count), ry + 4, theme.muted(), false);
                continue;
            }
            Objectives.Objective o = row.objective();
            int state = ClientObjectives.state(o);
            boolean tracked = o == current;
            if (tracked) g.fill(px + 2, ry, px + pw - 2, ry + row.h() - 2, 0x22FFFFFF);
            String mark = state == 2 ? "✔" : state == 1 ? "★" : "○";
            g.drawString(font, mark, px + 8, ry + 3, state == 2 ? GREEN : state == 1 ? GOLD : theme.muted(), false);
            Component title = o.title().copy().withStyle(tracked ? ChatFormatting.BOLD : ChatFormatting.RESET);
            g.drawString(font, title, px + 20, ry + 3, state == 2 ? theme.muted() : theme.text(), false);
            int hy = ry + 13;
            for (FormattedCharSequence line : row.hint()) { g.drawString(font, line, px + 20, hy, theme.muted(), false); hy += 9; }
            // The rewards, as items, with experience last, right-aligned against the button so a long label never runs under it.
            int bx = px + pw - 8 - 60, by = ry + 4;
            String xp = o.xp() > 0 ? o.xp() + " xp" : "";
            int items = (int) o.rewards().stream().filter(r -> !r.stack().isEmpty()).count();
            int ix = bx - 6 - (xp.isEmpty() ? 0 : font.width(xp) + 2) - items * 18 + 2;
            for (Objectives.Reward reward : o.rewards()) {
                var stack = reward.stack();
                if (stack.isEmpty()) continue;
                g.renderFakeItem(stack, ix, ry + 2);
                g.renderItemDecorations(font, stack, ix, ry + 2);
                if (mouseX >= ix && mouseX < ix + 16 && mouseY >= ry + 2 && mouseY < ry + 18 && mouseY >= areaTop && mouseY < areaBottom)
                    tip = stack.getHoverName().copy().append(" x" + reward.count());
                ix += 18;
            }
            if (!xp.isEmpty()) g.drawString(font, xp, ix, ry + 6, 0xFF9BE07A, false);
            if (by >= areaTop && by + 14 <= areaBottom) {
                if (state == 1) button(g, bx, by, 60, 14, Component.literal("Claim"), true, true, mouseX, mouseY,
                        () -> ObjectiveActionPayload.send(o.id(), true));
                else if (state == 0) button(g, bx, by, 60, 14, Component.literal(tracked && !ClientObjectives.tracked().isEmpty() ? "Tracking" : "Track"),
                        true, tracked, mouseX, mouseY, () -> ObjectiveActionPayload.send(o.id().equals(ClientObjectives.tracked()) ? Objectives.AUTO : o.id(), false));
                else g.drawString(font, "Claimed", bx + 30 - font.width("Claimed") / 2, by + 3, theme.muted(), false);
            }
        }
        g.disableScissor();
        if (total > view) {
            int barH = view, thumb = Math.max(10, barH * view / total);
            int ty = areaTop + (barH - thumb) * offset / Math.max(1, total - view);
            g.fill(px + pw - 3, areaTop, px + pw - 1, areaTop + barH, 0x33FFFFFF);
            g.fill(px + pw - 3, ty, px + pw - 1, ty + thumb, theme.accent());
        }
    }

    /** This player's objectives, part by part; Volume Two's come first for whoever has crossed, and what they did in the old world last. */
    private static List<Objectives.Objective> mine() {
        List<Objectives.Objective> out = new ArrayList<>(Objectives.ALL.stream().filter(ClientObjectives::listed).toList());
        if (out.stream().anyMatch(o -> o.part().volumeTwo())) out.sort(java.util.Comparator.comparingInt(o -> switch (o.part()) {
            // (The chapter they are in first.)
            case TRUTH -> 0;
            case REBORN -> 1;
            case GROWTH -> 2;
            case WORLD -> 3;
            case STORY -> 4;
            case FIGHTS -> 5;
        }));
        return out;
    }

    /** A reward's name under the mouse, drawn last. */
    private Component tip;

    @Override protected void renderTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (tip != null) g.renderTooltip(font, tip, mouseX, mouseY);
        tip = null;
    }

    private record Line(FormattedCharSequence text, int color, int indent) {}

    private List<Line> lines(StoryJournalPayload j, int wrap) {
        List<Line> out = new ArrayList<>();
        switch (chapter) {
            case SIGNAL -> {
                add(out, Component.literal(j.lead()), LEAD, wrap, 0);
                if (j.crossed()) {
                    if (!j.sofar().isEmpty()) { gap(out); heading(out, "WHAT YOU MISSED"); add(out, Component.literal(j.sofar()), theme.text(), wrap, 0); }
                    if (!j.roll().isEmpty()) {
                        gap(out);
                        heading(out, "WHO FELL WITH YOU");
                        for (String who : j.roll()) add(out, Component.literal(who.startsWith("+") ? "✔  " + who.substring(1) : "○  " + who.substring(1) + ", not in the town"),
                                who.startsWith("+") ? theme.text() : theme.muted(), wrap, 4);
                    }
                    break;
                }
                if (j.signalLocation() != null && j.signalPhase() != Phase.COMPLETE) {
                    gap(out);
                    add(out, Component.literal("Relay ruins  ·  X " + j.signalLocation().getX() + "  Z " + j.signalLocation().getZ()), theme.text(), wrap, 0);
                }
                if (j.signalPhase() == Phase.RESCUE || j.signalPhase() == Phase.COMPLETE) {
                    gap(out);
                    add(out, Component.literal(j.signalRescued() + " of 2 sleepers safe"), theme.text(), wrap, 0);
                }
            }
            case RECORDS -> {
                if (j.records().isEmpty()) add(out, Component.literal("Nothing found yet."), theme.muted(), wrap, 0);
                for (String record : j.records()) add(out, Component.literal("• " + record), theme.text(), wrap, 4);
                int unfound = j.recordTotal() - j.records().size();
                if (unfound > 0) {
                    gap(out);
                    add(out, Component.literal(unfound + (unfound == 1 ? " record is" : " records are")
                            + " still to find in the bunker and ruins."), theme.muted(), wrap, 0);
                }
            }
            case DREAMS -> {
                if (j.memories().isEmpty()) add(out, Component.literal("Villagers dream of a city none of them has seen. A telepath could hear them."), theme.muted(), wrap, 0);
                for (int i = 0; i < j.memoryTotal(); i++) {
                    if (i < j.memories().size()) { add(out, Component.literal((i + 1) + ".  “" + j.memories().get(i) + "”"), theme.text(), wrap, 0); gap(out); }
                    else if (i == j.memories().size()) add(out, Component.literal((i + 1) + ".  ???  Another mind holds the next piece."), theme.muted(), wrap, 0);
                }
                if (j.seenFutureCity()) { gap(out); add(out, Component.literal("You have stood in the city they dream of.").withStyle(ChatFormatting.ITALIC), LEAD, wrap, 0); }
            }
            case WAY_BACK -> {
                for (int i = 0; i < MILESTONES.length; i++) {
                    boolean done = (j.temporalMilestones() & (1 << i)) != 0;
                    add(out, Component.literal((done ? "✔  " : "○  ") + MILESTONES[i][0]).withStyle(ChatFormatting.BOLD), done ? GREEN : theme.text(), wrap, 0);
                    add(out, Component.literal(MILESTONES[i][1]), done ? theme.muted() : theme.text(), wrap, 14);
                    gap(out);
                }
            }
            case WATCHMAKER -> {
                add(out, Component.literal(switch (Math.max(0, Math.min(4, j.sylarChapter()))) {
                    case 0 -> "Nothing has happened... yet.";
                    case 1 -> "A hatch has opened in the floor of Cell 3, Gabriel Gray's old cell in the bunker's containment block. Below it is "
                            + "Level 5, where the Company kept him, and he is still there, behind glass, a hundred and three years later. "
                            + "By his cell, their watch list is being crossed out, one name a night. Stay near the people on it after dark.";
                    case 2 -> "His cell is open and he is out. He doesn't come for you; he watches. Once your power grows (Power Level 4), "
                            + "look twice: a man who stands too still, an animal that stares, a friend who says the wrong thing. Catch him "
                            + "looking and he goes; let him watch and he learns how you fight. One day he will want to see it for himself, "
                            + "on open ground, and nobody dies of that.";
                    case 3 -> "He has been beaten. A brass movement from his watch makes a Repair Ticket, and Gray & Sons will see you in his Collection.";
                    default -> "You beat him in his Collection. Break the case he draws from and his own power turns on him; "
                            + "a brass movement from his watch makes a Repair Ticket for another fight.";
                }), j.sylarChapter() == 0 ? theme.muted() : theme.text(), wrap, 0);
                if (!j.sylarList().isEmpty()) {
                    gap(out);
                    heading(out, "THE WATCH LIST");
                    for (String row : j.sylarList()) {
                        if (row.length() < 2 || row.charAt(0) == 'w') continue;
                        char mark = row.charAt(0);
                        String text = row.substring(2);
                        Component line = switch (mark) {
                            case 'x', 'X', 'g' -> Component.literal(text).withStyle(ChatFormatting.STRIKETHROUGH);
                            case 'y' -> Component.literal(text + "  (you)").withStyle(ChatFormatting.BOLD);
                            default -> Component.literal(text);
                        };
                        int color = switch (mark) {
                            case 'x', 'g' -> theme.muted();
                            case 'X' -> BAD;
                            default -> theme.text();
                        };
                        add(out, line, color, wrap, 4);
                    }
                }
                List<String> watched = j.sylarList().stream().filter(row -> row.startsWith("w|")).toList();
                if (!watched.isEmpty()) {
                    gap(out);
                    heading(out, "WATCHED");
                    for (String row : watched) add(out, Component.literal(row.substring(2)), theme.text(), wrap, 4);
                }
                if (!j.sylarLearned().isEmpty()) {
                    gap(out);
                    heading(out, "HIS COLLECTION");
                    for (String id : j.sylarLearned()) {
                        ResourceLocation power = ResourceLocation.tryParse(id);
                        add(out, Component.literal("• " + (power == null ? id : Component.translatable("ability." + power.getNamespace() + "." + power.getPath()).getString())), BAD, wrap, 4);
                    }
                }
                if (j.sylarDefeats() > 0) {
                    gap(out);
                    add(out, Component.literal("You have beaten him " + j.sylarDefeats() + (j.sylarDefeats() == 1 ? " time." : " times.")), theme.text(), wrap, 0);
                }
            }
        }
        return out;
    }

    private void heading(List<Line> out, String text) { out.add(new Line(Component.literal(text).withStyle(ChatFormatting.BOLD).getVisualOrderText(), theme.accent(), 0)); }

    private void add(List<Line> out, Component text, int color, int wrap, int indent) {
        for (FormattedCharSequence line : font.split(text, wrap - indent)) out.add(new Line(line, color, indent));
    }

    private void gap(List<Line> out) { out.add(new Line(FormattedCharSequence.EMPTY, 0, 0)); }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY) * 3;
        return true;
    }
}
