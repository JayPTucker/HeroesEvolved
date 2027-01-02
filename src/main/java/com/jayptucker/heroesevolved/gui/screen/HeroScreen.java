package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.gui.MenuTheme;
import com.jayptucker.heroesevolved.gui.PowerUiColors;
import com.jayptucker.heroesevolved.network.AbilitySnapshot;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.ClientSkillTreeState;
import com.jayptucker.heroesevolved.network.LoadoutPayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncPayload;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The frame every page of the hero menu shares: your power and level along the top, the tabs (Loadout,
 * Build, Team, Settings; before your gift wakes only Team and Settings) under it, your Mastery and stamina along the bottom, and a few small
 * drawing helpers so every page looks like the same book.
 */
public abstract class HeroScreen extends Screen {
    /** Colours that mean the same on every page whatever the theme: a warning, something done. */
    public static final int RED = 0xFFE07A6A, GREEN = 0xFF9BD67A;
    public static final int OFFENSE = 0xFFE3685A, DEFENSE = 0xFF5FA8E0, SUPPORT = 0xFF7ACB6A, UTILITY = 0xFFB8A99A;

    public enum Tab {
        LOADOUT("LOADOUT"), BUILD("BUILD"), TEAM("TEAM"), SETTINGS("SETTINGS");
        final String label;
        Tab(String label) { this.label = label; }
    }

    /** A clickable area: a button, a chip, a card. */
    protected record Hit(int x, int y, int w, int h, Runnable click, Runnable rightClick) {
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    protected final Screen parent;
    protected final List<Hit> hits = new ArrayList<>();
    protected int frame;
    /** This frame's colours, from the power the player holds ({@link MenuTheme#of}); set at the start of each render. */
    protected MenuTheme theme = MenuTheme.CLASSIC;

    protected HeroScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    protected abstract Tab tab();

    protected abstract void renderPage(GuiGraphics g, int mouseX, int mouseY, float partial);

    /** What the Powers key opens: the player's power, or the Team page (with Settings beside it) while they have none awake. */
    public static Screen opened() { return awakened() ? new PowersScreen() : new TeamScreen(null); }

    /** Switches to another tab. Pages of the abilities screen switch in place; the others open their own screen. */
    protected void open(Tab tab) {
        Screen root = parent;
        switch (tab) {
            case TEAM -> minecraft.setScreen(new TeamScreen(root));
            case SETTINGS -> minecraft.setScreen(new EffectsSettingsScreen(this));
            default -> {
                if (this instanceof PowersScreen powers) powers.page(tab);
                else minecraft.setScreen(new PowersScreen(root).page(tab));
            }
        }
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { }
    @Override public void tick() { frame++; }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    protected int contentLeft() { return Math.max(6, (width - contentWidth()) / 2); }
    protected int contentWidth() { return Math.min(width - 12, 560); }
    protected int contentRight() { return contentLeft() + contentWidth(); }
    protected int contentTop() { return 48; }
    protected int contentBottom() { return height - 24; }

    /**
     * The tabs shown: all of them once the player's gift is awake; before that only Team and Settings ({@link #opened}).
     */
    public static Tab[] tabs() {
        return awakened() ? Tab.values() : new Tab[] {Tab.TEAM, Tab.SETTINGS};
    }

    private int tabX(Tab[] tabs, int index) {
        int total = 0;
        for (Tab t : tabs) total += font.width(t.label) + 16;
        int x = (width - total) / 2;
        for (int i = 0; i < index; i++) x += font.width(tabs[i].label) + 16;
        return x + 8;
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        hits.clear();
        theme = theme();
        g.fillGradient(0, 0, width, height, theme.backgroundTop(), theme.backgroundBottom());
        g.fillGradient(0, height - height / 3, width, height, 0x00000000, 0x70000000);
        renderHeader(g, mouseX, mouseY);
        renderPage(g, mouseX, mouseY, partial);
        renderFooter(g);
        super.render(g, mouseX, mouseY, partial);
        renderTooltips(g, mouseX, mouseY);
        renderMasteryHelp(g, mouseX, mouseY);
    }

    /** With the mouse on the Mastery bar: where Mastery comes from, and the feat that Level 20 takes as well. */
    private void renderMasteryHelp(GuiGraphics g, int mouseX, int mouseY) {
        int x = contentLeft(), y = height - 18;
        if (!awakened() || mouseX < x || mouseX >= x + (contentWidth() - 12) / 2 || mouseY < y - 2 || mouseY >= y + 16) return;
        LoadoutPayload loadout = ClientLoadout.get();
        List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>(font.split(Component.translatable("screen.heroesevolved.hero.mastery_help"), 220));
        if (!loadout.evolved() && !loadout.trial().isEmpty())
            lines.addAll(font.split(Component.translatable("screen.heroesevolved.hero.trial_help", loadout.trial(), loadout.trialProgress(), loadout.trialGoal()).withStyle(ChatFormatting.GOLD), 220));
        g.renderTooltip(font, lines, mouseX, mouseY);
    }

    /** The menu's colours for the player's awake power; the gold book before it wakes, so a dormant gift stays hidden. */
    public static MenuTheme theme() {
        AbilitySnapshot power = power();
        return MenuTheme.of(power == null || !power.unlocked() ? null : power.abilityId().getPath());
    }

    /** Hover text drawn last, over everything. */
    protected void renderTooltips(GuiGraphics g, int mouseX, int mouseY) { }

    private void renderHeader(GuiGraphics g, int mouseX, int mouseY) {
        AbilitySnapshot power = power();
        int x = contentLeft();
        if (power != null && power.unlocked()) {
            String path = power.abilityId().getPath();
            g.renderFakeItem(PowerIcons.emblem(path), x, 5);
            g.drawString(font, Component.translatable("ability." + power.abilityId().getNamespace() + "." + path).withStyle(ChatFormatting.BOLD), x + 20, 5, theme.accent(), true);
            LoadoutPayload loadout = ClientLoadout.get();
            int level = loadout.level();
            g.drawString(font, "Level " + level + " · " + PowerLevels.stage(level).title, x + 20, 16, theme.muted(), false);
            int points = headerPoints();
            String label = points + (points == 1 ? " point" : " points");
            int w = font.width(label) + 14, px = contentRight() - w - 18;
            g.fill(px, 6, px + w, 20, points > 0 ? theme.chipFill() : (theme.buttonOff() & 0x00FFFFFF) | 0x66000000);
            g.renderOutline(px, 6, w, 14, points > 0 ? theme.accent() : theme.line());
            g.drawString(font, "◆", px + 3, 9, theme.accent(), false);
            g.drawString(font, label, px + 11, 9, points > 0 ? theme.accent() : theme.muted(), false);
        } else {
            g.drawString(font, Component.literal("Heroes Evolved").withStyle(ChatFormatting.BOLD), x, 8, theme.accent(), true);
        }
        // Close button.
        int cx = contentRight() - 12;
        boolean overClose = mouseX >= cx && mouseX < cx + 12 && mouseY >= 6 && mouseY < 20;
        g.drawString(font, "✕", cx + 2, 9, overClose ? theme.text() : theme.muted(), false);
        hits.add(new Hit(cx, 6, 12, 14, this::onClose, null));
        // Tabs.
        g.fill(contentLeft(), 27, contentRight(), 28, 0x33FFFFFF);
        Tab[] tabs = tabs();
        for (int i = 0; i < tabs.length; i++) {
            int tx = tabX(tabs, i), tw = font.width(tabs[i].label);
            boolean active = tabs[i] == tab(), over = mouseY >= 30 && mouseY < 44 && mouseX >= tx - 6 && mouseX < tx + tw + 6;
            if (active) g.fill(tx - 6, 29, tx + tw + 6, 44, theme.tabFill());
            g.drawString(font, tabs[i].label, tx, 33, active ? theme.accent() : over ? theme.text() : theme.muted(), false);
            if (active) g.fill(tx - 6, 43, tx + tw + 6, 44, theme.accent());
            Tab target = tabs[i];
            hits.add(new Hit(tx - 6, 29, tw + 12, 15, () -> { if (target != tab()) open(target); }, null));
        }
    }

    private void renderFooter(GuiGraphics g) {
        AbilitySnapshot power = power();
        PlayerPowerSyncPayload sync = ClientPowerState.getSnapshot();
        int x = contentLeft(), y = height - 18, w = contentWidth();
        int half = (w - 12) / 2;
        if (power != null && power.unlocked()) {
            LoadoutPayload loadout = ClientLoadout.get();
            // A new-world power goes on past Evolved, to 30.
            boolean top = loadout.evolved() && loadout.level() >= PowerLevels.top(power.abilityId().getPath());
            float progress = top || loadout.masteryNeeded() <= 0 ? 1 : Mth.clamp(loadout.masteryInto() / (float) loadout.masteryNeeded(), 0, 1);
            g.fill(x, y, x + half, y + 3, 0xFF2A2A2A);
            // The day's full-rate Mastery spent (MasteryService.everyday): a duller bar, and the line says so.
            boolean tired = loadout.fullLeftToday() == 0;
            g.fill(x, y, x + (int) (half * progress), y + 3, top ? 0xFFC77DFF : tired ? 0xFF3C6A7E : 0xFF5FA8C8);
            String mastery = top ? PowerLevels.stage(loadout.level()).title
                    : !loadout.evolved() && loadout.level() >= PowerLevels.EVOLVED - 1 && progress >= 1 ? "Evolve: " + loadout.trial() + " " + loadout.trialProgress() + "/" + loadout.trialGoal()
                    : "Mastery " + loadout.masteryInto() + " / " + loadout.masteryNeeded() + " to Level " + (loadout.level() + 1)
                            + (tired ? "  " + net.minecraft.network.chat.Component.translatable("screen.heroesevolved.hero.tired").getString() : "");
            g.drawString(font, font.plainSubstrByWidth(mastery, half), x, y + 6, theme.muted(), false);
        }
        boolean live = com.jayptucker.heroesevolved.network.ClientStamina.known();
        float now = live ? com.jayptucker.heroesevolved.network.ClientStamina.stamina() : sync.energy();
        int max = live ? (int) com.jayptucker.heroesevolved.network.ClientStamina.maximum() : sync.maximumEnergy();
        float fraction = max <= 0 ? 0 : Mth.clamp(now / max, 0, 1);
        int sx = x + w - half;
        int energyColor = theme.stamina();
        g.fill(sx, y, sx + half, y + 3, PowerUiColors.TRACK);
        g.fill(sx, y, sx + (int) (half * fraction), y + 3, energyColor);
        // Base recovery from the full sync; the live packet adds the calm bonus.
        String rate = live && com.jayptucker.heroesevolved.network.ClientStamina.regen() > 0
                ? String.format("%.1f", com.jayptucker.heroesevolved.network.ClientStamina.regen()) : String.valueOf(sync.energyRegenerationPerSecond());
        String stamina = "Stamina " + (int) now + " / " + max + "  (+" + rate + "/s)";
        g.drawString(font, font.plainSubstrByWidth(stamina, half), sx + half - Math.min(half, font.width(stamina)), y + 6, energyColor, false);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Whether the local player's gift has woken. The inventory's eclipse button is there only then; before it the Powers key
     * opens the frame on the pages everybody has.
     */
    public static boolean awakened() {
        AbilitySnapshot power = power();
        return power != null && power.unlocked();
    }

    public static AbilitySnapshot power() {
        var sync = ClientPowerState.getSnapshot();
        return sync.abilities().stream().findFirst().orElse(null);
    }

    /** The points the header shows: the player's own unless a page shows another tree's. */
    protected int headerPoints() { return points(); }

    /** Unspent skill points, or 0 if the tree hasn't arrived yet. */
    protected static int points() {
        AbilitySnapshot power = power();
        if (power == null || !power.unlocked()) return 0;
        var tree = ClientSkillTreeState.get();
        if (!tree.power().equals(power.abilityId().getPath())) return 0;
        return SkillCatalog.available(tree.power(), tree.build(), ClientLoadout.get().storyPoints());
    }

    protected void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, theme.panel());
        g.fill(x, y, x + w, y + 1, theme.panelEdge());
    }

    /** A labelled button; returns its width. Disabled buttons are drawn dim and do nothing. */
    protected int button(GuiGraphics g, int x, int y, int w, int h, Component label, boolean enabled, boolean highlighted, int mouseX, int mouseY, Runnable click) {
        boolean over = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int fill = !enabled ? (highlighted ? theme.buttonPickedOff() : theme.buttonOff()) : over ? theme.buttonHover() : highlighted ? theme.buttonPicked() : theme.button();
        int edge = !enabled ? (highlighted ? theme.accent() : theme.buttonOffEdge()) : over ? 0xFFFFFFFF : highlighted ? theme.accent() : theme.line();
        g.fill(x, y, x + w, y + h, fill);
        g.renderOutline(x, y, w, h, edge);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, enabled || highlighted ? theme.text() : theme.dim());
        if (enabled) hits.add(new Hit(x, y, w, h, () -> {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
            click.run();
        }, null));
        return w;
    }

    /** A small coloured tag: OFFENSE, DEFENSE, SUPPORT. */
    /**
     * Draws a name in {@code room} pixels without cutting it mid-word: full size if it fits, a little smaller if that
     * fits, and otherwise smaller still with an ellipsis. Returns true when the name had to be shortened.
     */
    protected boolean fitted(GuiGraphics g, String text, int x, int y, int room, int color, boolean shadow) {
        int full = font.width(text);
        if (full <= room) { g.drawString(font, text, x, y, color, shadow); return false; }
        float scale = 0.8F;
        String shown = full * scale <= room ? text : ellipsis(text, (int) (room / scale));
        g.pose().pushPose();
        g.pose().translate(x, y + 1, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, shown, 0, 0, color, shadow);
        g.pose().popPose();
        return !shown.equals(text);
    }

    /** The longest start of {@code text} that fits {@code room} with "…" after it, cut at a word where it can be. */
    protected String ellipsis(String text, int room) {
        if (font.width(text) <= room) return text;
        String cut = font.plainSubstrByWidth(text, Math.max(0, room - font.width("…")));
        int space = cut.lastIndexOf(' ');
        if (space > cut.length() / 2) cut = cut.substring(0, space);
        return cut.stripTrailing() + "…";
    }

    protected int pill(GuiGraphics g, int x, int y, String text, int color) {
        int w = font.width(text) + 6;
        g.fill(x, y, x + w, y + 10, (color & 0x00FFFFFF) | 0x55000000);
        g.renderOutline(x, y, w, 10, color);
        g.drawString(font, text, x + 3, y + 1, color, false);
        return w;
    }

    /** Wrapped text from {@code y}, at most {@code maxLines} lines (the last one ending in an ellipsis if cut); returns the y after it. */
    protected int paragraph(GuiGraphics g, Component text, int x, int y, int width, int maxLines, int color) {
        List<FormattedCharSequence> lines = font.split(text, width);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            if (i == maxLines - 1 && lines.size() > maxLines)
                g.drawString(font, font.plainSubstrByWidth(lineText(lines.get(i)), width - font.width("…")) + "…", x, y, color, false);
            else g.drawString(font, lines.get(i), x, y, color, false);
            y += 10;
        }
        return y;
    }

    private static String lineText(FormattedCharSequence line) {
        StringBuilder out = new StringBuilder();
        line.accept((index, style, code) -> { out.appendCodePoint(code); return true; });
        return out.toString();
    }

    public static int roleColor(String role) {
        return switch (role) {
            case "offense" -> OFFENSE;
            case "defense" -> DEFENSE;
            case "support" -> SUPPORT;
            default -> UTILITY;
        };
    }

    public static String roleLabel(String role) {
        return switch (role) {
            case "offense" -> "OFFENSE";
            case "defense" -> "DEFENSE";
            case "support" -> "SUPPORT";
            default -> "UTILITY";
        };
    }

    /**
     * What an ability is for, from what it does: class abilities say so outright; for the rest the description
     * is read for who it helps and how, so the Loadout page can show how a build leans.
     */
    public static String roleOf(String role, String description) {
        if (!role.isEmpty()) return role;
        String d = " " + description.toLowerCase().replaceAll("[^a-z ]", " ") + " ";
        int support = count(d, " friend", " ally", " allies", " teammate", " companion", " heal them", " heals them", " others ");
        int defense = count(d, " shield", " reflect", " resistance", " resist ", " armor", " armour", " protect", " absorb", " dodge",
                " deflect", " invulnerab", " immune", " less damage", " intercept", " interception", " shelter", " block incoming");
        int offense = count(d, " damage", " strike", " burn", " blast", " explo", " attack", " enem", " foe", " shock", " stun", " pierc",
                " ignite", " bolt", " lance", " detonat", " slam", " knock", " scorch", " sear");
        int utility = count(d, " fly", " flight", " glide", " teleport", " dash", " sprint", " see ", " reveal", " sense", " carry",
                " lift ", " climb", " walk through", " find ", " invisible", " unseen", " speed ");
        if (support > 0 && support >= offense) return "support";
        if (defense > 0 && defense >= offense) return "defense";
        if (utility > offense) return "utility";
        return offense > 0 ? "offense" : utility > 0 ? "utility" : defense > 0 ? "defense" : "utility";
    }

    private static int count(String text, String... words) {
        int n = 0;
        for (String word : words) if (text.contains(word)) n++;
        return n;
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Hit hit : List.copyOf(hits)) {
            if (!hit.over(mouseX, mouseY)) continue;
            if (button == 1 && hit.rightClick != null) { hit.rightClick.run(); return true; }
            if (button == 0 && hit.click != null) { hit.click.run(); return true; }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
