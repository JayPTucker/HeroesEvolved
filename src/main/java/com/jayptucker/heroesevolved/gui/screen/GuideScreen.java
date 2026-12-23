package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.PlayerGuidance;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.AbilitySnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * <i>Activating Evolution</i>, open in your hands: Dr. Chandra Suresh's book is the player's Guide
 * ({@code guidance/EvolutionBookItem}). The left page holds the title, the contents and the Key bindings and Tips buttons;
 * the right page the chapter, a line of Chandra's own under its heading, then the Guide's text, turned page by page.
 * Claire's copy has her lines inside the cover. Teaches inputs and signposts discoveries without solving the story.
 * Chandra wrote it before the explosion, and his only window on later days is Isaac Mendez's paintings: the End, its
 * dragon, the Wither's cage, the Asylum and the sun are canvases he saw, and no boss's moves, phases or locks are listed
 * (the user, December 19, 2026). The fights show those themselves.
 * <p>
 * Two parts (Trello #295): Chandra's field notes (the Guide's topics) and <i>The Gifts</i>, a chapter for every power:
 * his notes in his own voice ({@code guide.heroesevolved.power.<path>.N}), then a catalogue read from the game's own
 * data (core abilities, paths, Signatures, Supers, combos), so it never goes stale. The contents page has a tab for each
 * part; turning pages runs from the last note into the first gift.
 */
public final class GuideScreen extends Screen {
    /** The highest line number a topic may use ({@code guide.heroesevolved.<topic>.N}); world reached 21 in December 2026. */
    static final int MAX_LINES = 24;
    /**
     * The field notes. "Being watched" left the book, and most of Following leads and Gear with it, when the user ruled
     * that a writer from before the explosion can't seem to know the world after it (December 19, 2026).
     */
    private static final String[] TOPICS = {"start", "controls", "growth", "combat", "team", "world", "gear", "portal", "wither", "dragon", "asylum", "trouble"};
    /** A chapter of The Gifts is {@code power:<path>} in the chapter list. */
    private static final String GIFT = "power:";
    /** The book's colours: an indigo cloth cover with a gilt rule, cream paper, brown-black ink and a red rubric. */
    private static final int COVER = 0xFF1C2742, COVER_EDGE = 0xFF0C1222, GILT = 0xFFC7A35E, PAPER = 0xFFF2EAD6,
            PAPER_EDGE = 0xFFD8CAA9, INK = 0xFF2B241E, FADED = 0xFF7A6751, RUBRIC = 0xFF8E2E24, CLAIRE_INK = 0xFF2B4E8E;
    /** One line of text on a page. */
    private static final int LINE = 10;

    private record Hit(int x, int y, int w, int h, Runnable click) {
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Screen parent;
    private final boolean claire;
    private final List<Hit> hits = new ArrayList<>();
    /** Every chapter in reading order: the notes ({@link #TOPICS}), then the gifts by name. */
    private final List<String> chapters = chapters();
    /** The chapter open (an index into {@link #chapters}), its page, and which part the contents page shows (0 notes, 1 gifts). */
    private int topic, page, pages = 1, part;
    /** Where the Tips button was last drawn (x, y, width, height), for previews that click it. */
    private final int[] tips = new int[4];

    public GuideScreen(Screen parent) { this(parent, false); }

    /** {@code claire}: Claire's own copy, with her lines inside the cover. */
    public GuideScreen(Screen parent, boolean claire) {
        super(Component.translatable("guide.heroesevolved.title"));
        this.parent = parent;
        this.claire = claire;
    }

    /** Opens at chapter {@code id} (a topic, or {@code power:<path>} for a gift), on its first page. */
    public GuideScreen topic(String id) {
        int at = chapters.indexOf(id);
        if (at >= 0) topic = at;
        page = 0;
        part = partOf(topic);
        return this;
    }

    /** Opens at the chapter on {@code power} in The Gifts. */
    public GuideScreen gift(net.minecraft.resources.ResourceLocation power) { return topic(GIFT + power.getPath()); }

    /** Shows the contents of part {@code which} (0 notes, 1 gifts) without turning the page, as its tab does. */
    public GuideScreen contents(int which) { part = which; return this; }

    /** The notes, then every power that has a tree, sorted by the name the reader sees. */
    static List<String> chapters() {
        List<String> out = new ArrayList<>(List.of(TOPICS));
        List<net.minecraft.resources.ResourceLocation> gifts = new ArrayList<>();
        for (var id : com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.keySet())
            if (id.getNamespace().equals(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID)
                    && com.jayptucker.heroesevolved.skills.SkillCatalog.powers().contains(id.getPath())
                    // Chandra wrote before the explosion: he never knew the new world's powers.
                    && !com.jayptucker.heroesevolved.newpower.NewPowers.is(id)) gifts.add(id);
        gifts.sort(java.util.Comparator.comparing(id -> I18n.get("ability." + id.getNamespace() + "." + id.getPath())));
        for (var id : gifts) out.add(GIFT + id.getPath());
        return List.copyOf(out);
    }

    private static int partOf(int chapter) { return chapter >= TOPICS.length ? 1 : 0; }

    /** The power a gift chapter is about, or null for a note. */
    private static String giftPath(String chapter) { return chapter.startsWith(GIFT) ? chapter.substring(GIFT.length()) : null; }

    /** The lang prefix of a chapter's own lines: a topic's, or a gift's under {@code guide.heroesevolved.power}. */
    private static String base(String chapter) {
        String gift = giftPath(chapter);
        return gift == null ? "guide.heroesevolved." + chapter : "guide.heroesevolved.power." + gift;
    }

    private static Component heading(String chapter) {
        String gift = giftPath(chapter);
        return Component.translatable(gift == null ? "guide.heroesevolved." + chapter + ".title" : "ability.heroesevolved." + gift);
    }

    /** Whether a gift chapter is about the reader's own woken power. */
    private static boolean yours(String chapter) {
        String gift = giftPath(chapter);
        AbilitySnapshot power = HeroScreen.power();
        return gift != null && power != null && power.unlocked() && power.abilityId().getPath().equals(gift);
    }

    /** Roman numerals for the notes' chapter numbers, however many there come to be. */
    static String numeral(int n) {
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] marks = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.length; i++) while (n >= values[i]) { out.append(marks[i]); n -= values[i]; }
        return out.toString();
    }

    /** The middle of the Tips button as last drawn, for a preview to click. */
    public int[] tipsButton() { return new int[] {tips[0] + tips[2] / 2, tips[1] + tips[3] / 2}; }

    /** Whether this is Claire's copy. */
    public boolean claires() { return claire; }

    /** The chapter open now and the page it is on (0-based), and how many pages it has. */
    public int[] at() { return new int[] {topic, page, pages}; }

    /** Turns to the chapter's last page. */
    public GuideScreen last() { page = Integer.MAX_VALUE; return this; }

    public static Component key(KeyMapping mapping) {
        return mapping.isUnbound() ? Component.translatable("guide.heroesevolved.unbound") : mapping.getTranslatedKeyMessage();
    }

    /**
     * Resolve bindings when drawing, so rebinding never leaves stale instructions. %2$s was the ability wheel's key
     * before the wheel was removed; it is now ability key 1, so the other numbers keep their places. %14$s is the Movement
     * key (December 2026); configured values follow it from %15$s.
     */
    public static Component text(String translationKey) {
        Minecraft mc = Minecraft.getInstance();
        Component powers = ModKeyMappings.OPEN_POWERS.isUnbound() ? Component.translatable("guide.heroesevolved.inventory_shortcut") : key(ModKeyMappings.OPEN_POWERS);
        Component journal = ModKeyMappings.OPEN_JOURNAL.isUnbound() ? Component.translatable("guide.heroesevolved.journal_shortcut") : key(ModKeyMappings.OPEN_JOURNAL);
        return com.jayptucker.heroesevolved.ability.ConfiguredText.translatable(translationKey, powers, key(ModKeyMappings.ABILITY_1),
                journal, key(mc.options.keyShift), key(ModKeyMappings.COMBO),
                key(mc.options.keyAttack), key(mc.options.keyLeft), key(mc.options.keyRight), key(mc.options.keyDown),
                key(mc.options.keyJump), key(mc.options.keySprint), key(ModKeyMappings.MEMORY_WHEEL), key(ModKeyMappings.SUPER),
                key(ModKeyMappings.MOVEMENT));
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fillGradient(0, 0, width, height, 0xB0080A10, 0xD0080A10);
    }

    // ------------------------------------------------------------------
    // The open book
    // ------------------------------------------------------------------

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        hits.clear();
        int bw = Math.min(width - 16, 520), bh = Math.min(height - 12, 300);
        int bx = (width - bw) / 2, by = (height - bh) / 2, half = bw / 2;
        int lx = bx + 7, ly = by + 6, lw = half - 7, ph = bh - 12, rx = bx + half, rw = half - 7;

        // The cover, its gilt rule, and the page block's edge below each page.
        g.fill(bx, by, bx + bw, by + bh, COVER);
        g.renderOutline(bx, by, bw, bh, COVER_EDGE);
        g.renderOutline(bx + 2, by + 2, bw - 4, bh - 4, (GILT & 0x00FFFFFF) | 0x90000000);
        g.fill(lx + 2, ly + ph, rx - 1, ly + ph + 2, PAPER_EDGE);
        g.fill(rx + 1, ly + ph, rx + rw - 2, ly + ph + 2, PAPER_EDGE);
        // The paper, darkening into the spine.
        g.fill(lx, ly, rx, ly + ph, PAPER);
        g.fill(rx, ly, rx + rw, ly + ph, PAPER);
        g.fill(lx, ly, lx + 1, ly + ph, PAPER_EDGE);
        g.fill(rx + rw - 1, ly, rx + rw, ly + ph, PAPER_EDGE);
        for (int i = 0; i < 10; i++) {
            int shade = ((10 - i) * 5) << 24 | 0x3A2810;
            g.fill(rx - 1 - i, ly, rx - i, ly + ph, shade);
            g.fill(rx + i, ly, rx + i + 1, ly + ph, shade);
        }
        // A ribbon marker hanging out under the spine.
        g.fill(rx + 9, ly + ph - 2, rx + 13, Math.min(height - 1, by + bh + 5), RUBRIC);
        g.fill(rx + 10, ly + ph - 2, rx + 11, Math.min(height - 1, by + bh + 5), 0x40FFFFFF);

        renderContents(g, lx, ly, lw, ph, mx, my);
        renderChapter(g, rx, ly, rw, ph, mx, my);
    }

    /** The left page: the title, Chandra's name, a helix, Claire's lines in her copy, the contents and two buttons. */
    private void renderContents(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        int cx = x + w / 2, top = y + 11;
        Component title = Component.translatable("guide.heroesevolved.title").withStyle(ChatFormatting.BOLD);
        centered(g, title, cx, top, w - 20, INK);
        top += 12;
        centered(g, Component.translatable("guide.heroesevolved.author").withStyle(ChatFormatting.ITALIC), cx, top, w - 20, FADED);
        top += 13;
        helix(g, cx, top + 3, Math.min(96, w - 40));
        top += 12;
        if (claire) {
            for (FormattedCharSequence line : font.split(Component.translatable("guide.heroesevolved.claire_inscription").withStyle(ChatFormatting.ITALIC), w - 30)) {
                g.drawString(font, line, cx - font.width(line) / 2, top, CLAIRE_INK, false);
                top += 9;
            }
            top += 4;
        }
        // A tab for each part: Chandra's field notes, and The Gifts.
        int tabW = (w - 24) / 2;
        for (int t = 0; t < 2; t++) {
            int tx = x + 12 + t * tabW, which = t;
            boolean shown = part == t, over = mx >= tx && mx < tx + tabW && my >= top - 2 && my < top + 10;
            Component label = Component.translatable(t == 0 ? "guide.heroesevolved.notes_tab" : "guide.heroesevolved.gifts_tab");
            String text = font.plainSubstrByWidth(label.getString().toUpperCase(Locale.ROOT), tabW - 4);
            g.drawString(font, text, tx + (tabW - font.width(text)) / 2, top, shown ? RUBRIC : over ? INK : FADED, false);
            g.fill(tx + 2, top + 10, tx + tabW - 2, top + 11, shown ? RUBRIC : PAPER_EDGE);
            hits.add(new Hit(tx, top - 2, tabW, 13, () -> { if (part != which) { part = which; turned(); } }));
        }
        top += 15;
        int foot = y + h - 20;
        if (part == 0) {
            int row = Mth.clamp((foot - 4 - top) / TOPICS.length, 9, 13);
            for (int i = 0; i < TOPICS.length; i++) {
                int ry = top + i * row, chosen = i;
                boolean picked = i == topic, over = mx >= x + 8 && mx < x + w - 8 && my >= ry - 1 && my < ry + row - 1;
                if (picked || over) g.fill(x + 8, ry - 1, x + w - 8, ry + row - 1, picked ? 0x248E2E24 : 0x14000000);
                int colour = picked ? RUBRIC : INK;
                String numeral = numeral(i + 1) + ".";
                g.drawString(font, numeral, x + 30 - font.width(numeral), ry + (row - 8) / 2, picked ? RUBRIC : FADED, false);
                Component name = Component.translatable("guide.heroesevolved." + TOPICS[i] + ".title");
                g.drawString(font, font.plainSubstrByWidth(name.getString(), w - 50), x + 34, ry + (row - 8) / 2, colour, false);
                hits.add(new Hit(x + 8, ry - 1, w - 16, row, () -> open(chosen)));
            }
        } else {
            // The Gifts in two columns, the reader's own marked with a rubric square.
            int count = chapters.size() - TOPICS.length, perColumn = (count + 1) / 2;
            int row = Mth.clamp((foot - 4 - top) / Math.max(1, perColumn), 9, 13), colW = (w - 16) / 2;
            for (int i = 0; i < count; i++) {
                int chosen = TOPICS.length + i, cx0 = x + 8 + (i / perColumn) * colW, ry = top + (i % perColumn) * row;
                String chapter = chapters.get(chosen);
                boolean picked = chosen == topic, over = mx >= cx0 && mx < cx0 + colW && my >= ry - 1 && my < ry + row - 1;
                if (picked || over) g.fill(cx0, ry - 1, cx0 + colW - 2, ry + row - 1, picked ? 0x248E2E24 : 0x14000000);
                if (yours(chapter)) g.fill(cx0 + 3, ry + (row - 8) / 2 + 2, cx0 + 7, ry + (row - 8) / 2 + 6, RUBRIC);
                fittedLeft(g, heading(chapter), cx0 + 10, ry + (row - 8) / 2, colW - 14, picked ? RUBRIC : INK);
                hits.add(new Hit(cx0, ry - 1, colW - 2, row, () -> open(chosen)));
            }
        }
        int bw = (w - 28) / 2;
        button(g, x + 12, foot, bw, 14, Component.translatable("guide.heroesevolved.controls_button"), true, mx, my,
                () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options)));
        tips[0] = x + 16 + bw; tips[1] = foot; tips[2] = bw; tips[3] = 14;
        button(g, x + 16 + bw, foot, bw, 14, Component.translatable(PlayerGuidance.enabled()
                ? "guide.heroesevolved.tips_on" : "guide.heroesevolved.tips_off"), PlayerGuidance.known(), mx, my, PlayerGuidance::toggle);
    }

    /** Opens chapter {@code chosen} from the contents. */
    private void open(int chosen) { if (topic != chosen) { topic = chosen; page = 0; part = partOf(topic); turned(); } }

    /** The right page: the chapter's heading and Chandra's line on its first page, then the Guide's text, page by page. */
    private void renderChapter(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        int tx = x + 13, tw = w - 25, top = y + 10, foot = y + h - 15;
        String id = chapters.get(topic);
        Component heading = heading(id);
        List<FormattedCharSequence> epigraph = I18n.exists(base(id) + ".epigraph")
                ? font.split(Component.translatable(base(id) + ".epigraph").withStyle(ChatFormatting.ITALIC), tw - 8) : List.of();
        int firstBody = top + 10 + 13 + epigraph.size() * 9 + (epigraph.isEmpty() ? 0 : 3) + 6, laterBody = top + 15;
        int first = Math.max(1, (foot - 4 - firstBody) / LINE), later = Math.max(1, (foot - 4 - laterBody) / LINE);
        firstPage = first;
        laterPage = later;
        List<FormattedCharSequence> lines = lines(tw);
        pages = 1 + Math.max(0, (lines.size() - first + later - 1) / later);
        page = Mth.clamp(page, 0, pages - 1);

        int ty;
        if (page == 0) {
            Component over = giftPath(id) == null ? Component.translatable("guide.heroesevolved.chapter", numeral(topic + 1))
                    : Component.translatable(yours(id) ? "guide.heroesevolved.gifts.chapter_yours" : "guide.heroesevolved.gifts.chapter");
            g.drawString(font, over, tx, top, yours(id) ? RUBRIC : FADED, false);
            fittedLeft(g, heading.copy().withStyle(ChatFormatting.BOLD), tx, top + 10, tw, RUBRIC);
            ty = top + 23;
            for (FormattedCharSequence line : epigraph) { g.drawString(font, line, tx + 4, ty, FADED, false); ty += 9; }
            if (!epigraph.isEmpty()) ty += 3;
            g.fill(tx, ty + 1, tx + tw, ty + 2, PAPER_EDGE);
            ty = firstBody;
        } else {
            String head = heading.getString().toUpperCase(Locale.ROOT);
            g.drawString(font, font.plainSubstrByWidth(head, tw), tx + (tw - Math.min(tw, font.width(head))) / 2, top, FADED, false);
            g.fill(tx, top + 11, tx + tw, top + 12, PAPER_EDGE);
            ty = laterBody;
        }
        int from = page == 0 ? 0 : first + (page - 1) * later, count = page == 0 ? first : later;
        boolean leading = true;
        for (int i = from; i < Math.min(lines.size(), from + count); i++) {
            if (leading && lines.get(i) == FormattedCharSequence.EMPTY) continue;
            leading = false;
            g.drawString(font, lines.get(i), tx, ty, INK, false);
            ty += LINE;
        }

        // Turning: the arrows and the page number at the foot.
        boolean back = topic > 0 || page > 0, on = topic < chapters.size() - 1 || page < pages - 1;
        arrow(g, tx, foot, "‹", back, mx, my, () -> turn(-1));
        arrow(g, tx + tw - 12, foot, "›", on, mx, my, () -> turn(1));
        String number = (page + 1) + " / " + pages;
        g.drawString(font, number, tx + (tw - font.width(number)) / 2, foot + 2, FADED, false);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, Component label, boolean enabled, int mx, int my, Runnable click) {
        boolean over = enabled && mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, over ? 0x26000000 : 0x10000000);
        g.renderOutline(x, y, w, h, enabled ? FADED : PAPER_EDGE);
        String text = font.plainSubstrByWidth(label.getString(), w - 4);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, enabled ? INK : PAPER_EDGE, false);
        if (enabled) hits.add(new Hit(x, y, w, h, () -> {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
            click.run();
        }));
    }

    private void arrow(GuiGraphics g, int x, int y, String glyph, boolean enabled, int mx, int my, Runnable click) {
        boolean over = enabled && mx >= x - 2 && mx < x + 12 && my >= y - 1 && my < y + 11;
        if (over) g.fill(x - 2, y - 1, x + 12, y + 11, 0x18000000);
        g.drawString(font, glyph, x + 3, y + 1, !enabled ? PAPER_EDGE : over ? RUBRIC : INK, false);
        if (enabled) hits.add(new Hit(x - 2, y - 1, 14, 12, click));
    }

    /** {@code text} centred on {@code cx}, scaled down to fit {@code room} if it must be. */
    private void centered(GuiGraphics g, Component text, int cx, int y, int room, int colour) {
        int full = font.width(text);
        float scale = full <= room ? 1 : Math.max(0.6F, room / (float) full);
        g.pose().pushPose();
        g.pose().translate(cx - full * scale / 2, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, colour, false);
        g.pose().popPose();
    }

    private void fittedLeft(GuiGraphics g, Component text, int x, int y, int room, int colour) {
        int full = font.width(text);
        float scale = full <= room ? 1 : Math.max(0.6F, room / (float) full);
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, colour, false);
        g.pose().popPose();
    }

    /** The book's mark: a double helix lying on its side, the near strand in rubric and the far one in the cover's indigo. */
    private static void helix(GuiGraphics g, int cx, int cy, int width) {
        int from = cx - width / 2;
        for (int i = 0; i <= width; i++) {
            double phase = i * Math.PI * 2 / 26;
            int a = (int) Math.round(Math.sin(phase) * 3.5), b = -a;
            boolean aFront = Math.cos(phase) > 0;
            if (i % 6 == 3 && Math.abs(a) > 1) g.fill(from + i, cy + Math.min(a, b), from + i + 1, cy + Math.max(a, b) + 1, 0x60A08A6A);
            int near = aFront ? a : b, far = aFront ? b : a;
            g.fill(from + i, cy + far, from + i + 1, cy + far + 1, COVER);
            g.fill(from + i, cy + near, from + i + 1, cy + near + 1, RUBRIC);
        }
    }

    // ------------------------------------------------------------------
    // The text
    // ------------------------------------------------------------------

    private List<FormattedCharSequence> lines(int room) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        String id = chapters.get(topic);
        String gift = giftPath(id);
        if (gift != null) {
            boolean any = false;
            for (int i = 1; i <= MAX_LINES; i++) {
                String key = base(id) + "." + i;
                if (!I18n.exists(key)) continue;
                lines.addAll(font.split(text(key), room));
                lines.add(FormattedCharSequence.EMPTY);
                any = true;
            }
            if (!any) {
                lines.addAll(font.split(Component.translatable("guide.heroesevolved.gifts.unwritten").withStyle(ChatFormatting.ITALIC), room));
                lines.add(FormattedCharSequence.EMPTY);
            }
            catalogue(gift, room, lines);
            while (!lines.isEmpty() && lines.getLast() == FormattedCharSequence.EMPTY) lines.removeLast();
            return lines;
        }
        // Only line 1 is required: a topic may skip any later number (each subject keeps its own line, and pages
        // about the later world were taken out without renumbering what stayed).
        for (int i = 1; i <= MAX_LINES; i++) {
            String key = "guide.heroesevolved." + id + "." + i;
            if (i > 1 && !net.minecraft.client.resources.language.I18n.exists(key)) continue;
            lines.addAll(font.split(text(key), room));
            lines.add(FormattedCharSequence.EMPTY);
        }
        AbilitySnapshot power = HeroScreen.power();
        if (id.equals("combat") && power != null && power.unlocked()) {
            // The combos this player's own power is part of (combat/PowerCombos), and the partner each one needs.
            var own = power.abilityId();
            Component ownName = Component.translatable("ability." + own.getNamespace() + "." + own.getPath());
            List<FormattedCharSequence> combos = new ArrayList<>();
            for (var combo : com.jayptucker.heroesevolved.combat.PowerCombos.all()) {
                var partner = combo.first().equals(own) ? combo.second() : combo.second().equals(own) ? combo.first() : null;
                if (partner == null) continue;
                combos.addAll(font.split(Component.translatable("guide.heroesevolved.combat.combo",
                        Component.translatable("combo.heroesevolved." + combo.id()),
                        Component.translatable("ability." + partner.getNamespace() + "." + partner.getPath())), room));
            }
            Component blue = trueBlue(own, "guide.heroesevolved.combat.combo");
            if (blue != null) {
                combos.addAll(font.split(blue, room));
                combos.addAll(font.split(Component.translatable("guide.heroesevolved.combat.true_blue",
                        com.jayptucker.heroesevolved.combo.TrueBlue.LEVEL, ModKeyMappings.COMBO.getTranslatedKeyMessage()), room));
            }
            lines.addAll(font.split(Component.translatable(combos.isEmpty() ? "guide.heroesevolved.combat.no_combos"
                    : "guide.heroesevolved.combat.yours", ownName), room));
            lines.addAll(combos);
            lines.add(FormattedCharSequence.EMPTY);
        }
        if (id.equals("controls")) {
            for (int i = 0; i < ModKeyMappings.ABILITY_KEYS.length; i++)
                lines.addAll(font.split(Component.translatable("guide.heroesevolved.ability_key", i + 1, key(ModKeyMappings.ABILITY_KEYS[i])), room));
            lines.addAll(font.split(Component.translatable("guide.heroesevolved.super_key", key(ModKeyMappings.SUPER)), room));
        }
        var loadout = com.jayptucker.heroesevolved.network.ClientLoadout.get();
        if (id.equals("growth") && power != null && power.unlocked() && !loadout.trial().isEmpty()) {
            lines.addAll(font.split(Component.translatable("guide.heroesevolved.your_trial", loadout.trial(),
                    loadout.trialProgress(), loadout.trialGoal()), room));
        }
        while (!lines.isEmpty() && lines.getLast() == FormattedCharSequence.EMPTY) lines.removeLast();
        return lines;
    }

    /**
     * What Chandra has catalogued of a gift, read from the game itself so it never goes stale: its core abilities (with
     * the Power Level each shows at, or a tick where the reader already has it), its three paths and where each ends,
     * its Signatures, its three classes and their Supers, and the combos it makes with a second gift.
     */
    private void catalogue(String path, int room, List<FormattedCharSequence> lines) {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, path);
        AbilitySnapshot own = HeroScreen.power();
        boolean yours = own != null && own.unlocked() && own.abilityId().equals(id);
        int level = yours ? own.level() : 0;
        lines.addAll(font.split(Component.translatable("guide.heroesevolved.gifts.catalogue").withStyle(ChatFormatting.BOLD)
                .withColor(RUBRIC & 0xFFFFFF), room));
        var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(id);
        List<Component> abilities = new ArrayList<>();
        if (ability != null) for (var slot : com.jayptucker.heroesevolved.ability.AbilitySlot.values()) {
            var action = ability.actions().get(slot);
            if (action == null) continue;
            int opens = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(action.definition().unlockLevel());
            Component name = Component.translatable(action.definition().displayNameKey());
            abilities.add(yours && level >= opens ? Component.translatable("guide.heroesevolved.gifts.known", name)
                    : Component.translatable("guide.heroesevolved.gifts.ability", name, opens));
        }
        for (var gift : com.jayptucker.heroesevolved.conjure.ConjureActions.of(id))
            abilities.add(Component.translatable("guide.heroesevolved.gifts.gift", Component.translatable(gift.definition().displayNameKey())));
        section(lines, "guide.heroesevolved.gifts.abilities", abilities, room);

        var nodes = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(path);
        List<Component> paths = new ArrayList<>();
        for (int branch = 0; branch < 3; branch++) {
            int b = branch;
            var end = nodes.stream().filter(n -> n.branch() == b).max(java.util.Comparator.comparingInt(
                    com.jayptucker.heroesevolved.skills.SkillCatalog.Node::tier));
            if (end.isEmpty()) continue;
            String name = titled(com.jayptucker.heroesevolved.skills.SkillCatalog.branchName(path, branch));
            // A path named after the ability it ends in (Pyrokinesis's Phoenix) reads once, not "Phoenix, toward Phoenix".
            boolean same = name.equalsIgnoreCase(String.valueOf(end.get().name()));
            paths.add(same ? Component.translatable("guide.heroesevolved.gifts.path_named", name)
                    : Component.translatable("guide.heroesevolved.gifts.path", name, end.get().name()));
        }
        section(lines, "guide.heroesevolved.gifts.paths", paths, room);
        section(lines, "guide.heroesevolved.gifts.signatures", nodes.stream()
                .filter(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::signature)
                .map(n -> (Component) Component.translatable("guide.heroesevolved.gifts.signature", n.name())).toList(), room);
        section(lines, "guide.heroesevolved.gifts.supers", com.jayptucker.heroesevolved.skills.SkillCatalog.styles(path).stream()
                .map(n -> (Component) Component.translatable("guide.heroesevolved.gifts.super", n.name(),
                        Component.translatable("guide.heroesevolved.gifts.role." + n.role()))).toList(), room);
        List<Component> combos = new ArrayList<>();
        for (var combo : com.jayptucker.heroesevolved.combat.PowerCombos.all()) {
            var partner = combo.first().equals(id) ? combo.second() : combo.second().equals(id) ? combo.first() : null;
            if (partner != null) combos.add(Component.translatable("guide.heroesevolved.gifts.combo",
                    Component.translatable("combo.heroesevolved." + combo.id()),
                    Component.translatable("ability." + partner.getNamespace() + "." + partner.getPath())));
        }
        Component blue = trueBlue(id, "guide.heroesevolved.gifts.combo");
        if (blue != null) combos.add(blue);
        section(lines, "guide.heroesevolved.gifts.combos", combos, room);
    }

    /** The one Aurora and Sunborn have, which is no {@code PowerCombos.Combo} ({@code combo/TrueBlue}); null for any other power. */
    private static Component trueBlue(net.minecraft.resources.ResourceLocation own, String line) {
        boolean aurora = own.equals(com.jayptucker.heroesevolved.newpower.NewPowers.AURORA);
        if (!aurora && !own.equals(com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN)) return null;
        var partner = aurora ? com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN : com.jayptucker.heroesevolved.newpower.NewPowers.AURORA;
        return Component.translatable(line, Component.translatable("combo.heroesevolved." + com.jayptucker.heroesevolved.combo.TrueBlue.ID),
                Component.translatable("ability." + partner.getNamespace() + "." + partner.getPath()));
    }

    /** How many lines the chapter's first page and each later page hold, worked out before its lines are laid. */
    private int firstPage = MAX_LINES, laterPage = MAX_LINES;

    /**
     * A catalogue heading and its entries, each entry indented under it; nothing at all when there are no entries. A
     * section that would straddle a page break starts on the next page instead (one that fits on a page), so no page
     * begins with a lone entry cut from its heading.
     */
    private void section(List<FormattedCharSequence> lines, String heading, List<Component> entries, int room) {
        if (entries.isEmpty()) return;
        List<FormattedCharSequence> block = new ArrayList<>(font.split(
                Component.translatable(heading).withStyle(ChatFormatting.ITALIC).withColor(FADED & 0xFFFFFF), room));
        for (Component entry : entries) block.addAll(font.split(entry, room));
        int at = lines.size();
        int end = at < firstPage ? firstPage : firstPage + ((at - firstPage) / laterPage + 1) * laterPage;
        if (at + 1 + block.size() > end && block.size() <= laterPage) {
            while (lines.size() < end) lines.add(FormattedCharSequence.EMPTY);
        } else lines.add(FormattedCharSequence.EMPTY);
        lines.addAll(block);
    }

    /** A branch name as the tree prints it (BLUE FLAME) in the book's case (Blue Flame). */
    static String titled(String name) {
        StringBuilder out = new StringBuilder();
        String[] words = name.toLowerCase(Locale.ROOT).split(" ");
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            if (i > 0) out.append(' ');
            boolean small = i > 0 && java.util.Set.of("of", "the", "and", "a", "in", "on", "to").contains(word);
            out.append(small || word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return out.toString();
    }

    // ------------------------------------------------------------------
    // Turning pages
    // ------------------------------------------------------------------

    /** One page on ({@code +1}) or back ({@code -1}), running on into the next chapter or back into the last one. */
    private void turn(int by) {
        int wasTopic = topic, wasPage = page;
        page += by;
        if (page < 0) {
            if (topic > 0) { topic--; page = Integer.MAX_VALUE; } else page = 0;
        } else if (page >= pages) {
            if (topic < chapters.size() - 1) { topic++; page = 0; } else page = pages - 1;
        }
        if (topic != wasTopic) part = partOf(topic);
        if (topic != wasTopic || page != wasPage) turned();
    }

    private void chapter(int by) {
        int next = Mth.clamp(topic + by, 0, chapters.size() - 1);
        if (next != topic) { topic = next; page = 0; part = partOf(topic); turned(); }
    }

    private void turned() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F)); }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) for (Hit hit : List.copyOf(hits)) if (hit.over(mouseX, mouseY)) { hit.click.run(); return true; }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0) turn(vertical > 0 ? -1 : 1);
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turn(-1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turn(1);
            case GLFW.GLFW_KEY_UP -> chapter(-1);
            case GLFW.GLFW_KEY_DOWN -> chapter(1);
            case GLFW.GLFW_KEY_HOME -> page = 0;
            case GLFW.GLFW_KEY_END -> page = pages - 1;
            default -> { return super.keyPressed(key, scan, modifiers); }
        }
        return true;
    }
}
