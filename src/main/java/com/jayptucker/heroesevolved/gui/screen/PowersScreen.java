package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.gui.CompassTree;
import com.jayptucker.heroesevolved.gui.AbilityIcons;
import com.jayptucker.heroesevolved.gui.PowerUiColors;
import com.jayptucker.heroesevolved.gui.RankBadge;
import com.jayptucker.heroesevolved.gui.SuperGauge;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The hero menu's power pages. <b>Loadout</b> lists everything you can cast (your five core abilities, the skills
 * you've learned and your class's Super), each tagged Offense, Defense, Support or Utility, beside your eight ability
 * keys: pick an ability, then a key (the Super has a key of its own). <b>Build</b> is the class and the skill tree on
 * one page: a class header (the eclipse whose rim is the Super meter, and the three classes as buttons), the three
 * branches as columns with a row per Level, and a card down the right for the selected skill or class.
 */
public final class PowersScreen extends HeroScreen {
    private static final ResourceLocation HEX_OPEN = hex("open"), HEX_LOCKED = hex("locked"), HEX_LEARNED = hex("learned"),
            HEX_SELECTED = hex("selected");
    private static final int HEX_W = 26, HEX_H = 30, ROW = 24;

    private Tab page = Tab.LOADOUT;
    private String selectedAction = Loadout.base(AbilitySlot.PRIMARY), selectedNode = "";
    private int scroll;
    private boolean pending;
    private SkillTreeStatePayload seenState;
    private Component hover;
    /**
     * The Build page's tree, by the arrows an empath has: 0 their own (Mimicry's), 1 and on the sets they carry in the
     * wheel's order (the near one first). Each set has its own Set Level, points, class and tree.
     */
    private int view;
    /** The set the Build page is drawing right now, or null for the player's own tree (read by the static helpers). */
    private static MimicMemoryPayload.Slot shownSet;

    public PowersScreen() { this(null); }

    /** Opened from the inventory's eclipse button; closing returns there. */
    public PowersScreen(Screen parent) { super(Component.translatable("screen.heroesevolved.powers"), parent); }

    /** A tree has more to show than a list has: Build takes most of a wide window, so its names stand apart. */
    @Override protected int contentWidth() { return page == Tab.BUILD ? Math.min(width - 12, 860) : super.contentWidth(); }

    private static ResourceLocation hex(String name) { return ResourceLocation.fromNamespaceAndPath("heroesevolved", "hex/" + name); }

    @Override protected Tab tab() { return page; }

    /** The header's points: a set's own while the Build page shows it (its purchases spend those). */
    @Override protected int headerPoints() {
        MimicMemoryPayload.Slot set = page == Tab.BUILD ? viewedSet() : null;
        return set != null ? set.points() : points();
    }

    /** Shows one of this screen's pages: Loadout or Build. */
    public PowersScreen page(Tab tab) {
        if (tab == Tab.LOADOUT || tab == Tab.BUILD) { page = tab; scroll = 0; }
        return this;
    }

    /** Selects an ability, skill, or Loadout view as a click would. Used by the UI preview. */
    public void select(String key) {
        if (key.startsWith("core:")) { page = Tab.LOADOUT; selectedAction = Loadout.BASE + key.substring(5); return; }
        if (key.equals("power")) { page = Tab.LOADOUT; return; }
        if (key.startsWith("loadout:")) { page = Tab.LOADOUT; selectedAction = key.substring(8); return; }
        page = Tab.BUILD;
        selectedNode = key;
    }

    @Override protected void init() {
        if (minecraft.getConnection() != null)
            PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.OPEN, "", AbilitySlot.PRIMARY));
    }

    @Override public void tick() {
        super.tick();
        if (ClientSkillTreeState.get() != seenState) { seenState = ClientSkillTreeState.get(); pending = false; }
        if (frame % 60 == 0 && minecraft.getConnection() != null)
            PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.OPEN, "", AbilitySlot.PRIMARY));
    }

    private void buy(String nodeId) {
        if (minecraft.getConnection() == null || pending) return;
        pending = true;
        MimicMemoryPayload.Slot set = viewedSet();
        PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.BUY, nodeId, AbilitySlot.PRIMARY,
                set == null ? "" : set.power()));
    }

    /** The sets an empath's Build arrows step through (none for anyone else). */
    private static List<MimicMemoryPayload.Slot> sets() {
        AbilitySnapshot power = power();
        if (power == null || !power.unlocked() || !power.abilityId().getPath().equals("empathic_mimicry")) return List.of();
        return ClientMimicMemory.get().slots();
    }

    /** The set the Build page shows, or null for the player's own tree. */
    private MimicMemoryPayload.Slot viewedSet() {
        List<MimicMemoryPayload.Slot> sets = sets();
        if (view > sets.size()) view = 0;
        return view == 0 ? null : sets.get(view - 1);
    }

    /** Steps the Build page's arrows: your own tree, then each set carried, and round. Used by the UI preview too. */
    public PowersScreen step(int by) {
        int count = sets().size() + 1;
        view = Math.floorMod(view + by, count);
        selectedNode = "";
        return this;
    }

    private void bind(int key, String actionKey) {
        if (minecraft.getConnection() != null) PacketDistributor.sendToServer(new BindKeyPayload(key, actionKey));
    }

    // ------------------------------------------------------------------
    // What the player has
    // ------------------------------------------------------------------

    /** One castable ability, as the Loadout page shows it. */
    private record Ability(String actionKey, Component name, Component description, String role, String kind,
                           boolean unlocked, int unlockLevel, int energy, int cooldown, String rank, String id, boolean superKey) {
        /** Its Rank (1 to 3) from the loadout, or 0 for a move that doesn't rank (a Super, or one not sent yet). */
        int rankLevel() {
            if (superKey) return 0;
            LoadoutPayload.Entry entry = ClientLoadout.entry(actionKey);
            return entry == null ? 0 : entry.rank();
        }
        int uses() {
            LoadoutPayload.Entry entry = ClientLoadout.entry(actionKey);
            return entry == null ? 0 : entry.uses();
        }
        /** "18 stamina", "20 + 12/s stamina", "free". */
        String stamina() { return com.jayptucker.heroesevolved.ability.PowerBalance.describe(id, energy); }
        /** Its name, or "???" while it is locked: a locked move is a mystery until its Level. */
        Component shownName() { return unlocked ? name : Component.literal(MYSTERY); }
    }

    /** What a locked ability, skill or class is called until it opens. */
    private static final String MYSTERY = "???";

    /** All a locked ability says about itself: the Power Level it opens at (a set's Build page: its Set Level). */
    private static String unlocksAt(int level) { return "Unlocks at " + (shownSet != null ? "Set" : "Power") + " Level " + level; }

    /**
     * A locked move on the Loadout page. An empath's Echo locked at a Level they have already passed is waiting for the
     * channeled set's Set Level (the server sends that level), so it says so.
     */
    private static String unlocksAt(Ability a) { return "Unlocks at " + levelWord(a) + " Level " + a.unlockLevel; }

    private static String levelWord(Ability a) {
        return !a.unlocked && !sets().isEmpty() && a.unlockLevel <= ClientLoadout.get().level() ? "Set" : "Power";
    }

    private static boolean awake() { AbilitySnapshot p = power(); return p != null && p.unlocked(); }

    private static Set<String> learned() {
        if (shownSet != null) return shownSet.learned();
        AbilitySnapshot power = power();
        var tree = ClientSkillTreeState.get();
        return power != null && tree.power().equals(power.abilityId().getPath()) ? tree.build().learned() : Set.of();
    }

    private List<Ability> abilities() {
        List<Ability> list = new ArrayList<>();
        AbilitySnapshot power = power();
        if (power == null) return list;
        String path = power.abilityId().getPath();
        var ability = AbilityRegistry.ABILITIES.get(power.abilityId());
        boolean awake = power.unlocked();
        for (AbilitySlot slot : AbilitySlot.values()) {
            AbilityAction action = ability == null ? null : ability.actions().get(slot);
            if (action == null) continue;
            String key = Loadout.base(slot);
            LoadoutPayload.Entry entry = ClientLoadout.entry(key);
            String id = entry == null ? action.definition().id().getPath() : entry.path();
            String nameKey = entry == null ? action.definition().displayNameKey() : entry.nameKey();
            Component description = com.jayptucker.heroesevolved.ability.ConfiguredText.translatable(nameKey + ".desc");
            list.add(new Ability(key, Component.translatable(nameKey), withPerks(description, path, id, entry == null ? 0 : entry.rank()),
                    roleOf("", description.getString()), "Core ability", entry != null ? entry.unlocked() : awake && power.level() >= action.definition().unlockLevel(),
                    entry != null ? entry.unlockLevel() : PowerLevels.levelForTier(action.definition().unlockLevel()),
                    entry != null ? entry.energy() : action.energyCost(Math.max(1, power.level())),
                    entry != null ? entry.cooldownTicks() : action.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), id, false));
        }
        // Gifts: every holder has them without learning them (an elemental coat, conjured armour).
        for (AbilityAction gift : com.jayptucker.heroesevolved.conjure.ConjureActions.of(power.abilityId())) {
            String key = gift.definition().id().getPath();
            LoadoutPayload.Entry entry = ClientLoadout.entry(key);
            String nameKey = gift.definition().displayNameKey();
            Component description = com.jayptucker.heroesevolved.ability.ConfiguredText.translatable(nameKey + ".desc");
            list.add(new Ability(key, Component.translatable(nameKey), description, roleOf("", description.getString()), "Gift (always yours)",
                    entry != null ? entry.unlocked() : awake && power.level() >= gift.definition().unlockLevel(),
                    entry != null ? entry.unlockLevel() : PowerLevels.levelForTier(gift.definition().unlockLevel()),
                    entry != null ? entry.energy() : gift.energyCost(Math.max(1, power.level())),
                    entry != null ? entry.cooldownTicks() : gift.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), key, false));
        }
        Set<String> learned = learned();
        // An empath's channeled set: its own tree's skills, cast from Mimicry's keys while it is channeled, and its
        // class's Super from Set Level 15 (the Super key then casts it instead of Mimicry's own).
        MimicMemoryPayload.Slot channeled = path.equals("empathic_mimicry") ? channeledSet() : null;
        SkillCatalog.Node setSuper = channeled == null || channeled.setLevel() < SuperMeter.UNLOCK ? null
                : SkillCatalog.styles(channeled.power()).stream().filter(n -> channeled.learned().contains(n.id())).findFirst().orElse(null);
        if (setSuper != null) list.add(new Ability(setSuper.id(), Component.literal(setSuper.name()), Component.literal(setSuper.description()),
                setSuper.role(), "Super · your " + setName(channeled) + " set", true, SuperMeter.UNLOCK, 0, 0, superNext(), setSuper.id(), true));
        if (channeled != null) for (SkillCatalog.Node node : SkillCatalog.nodes(channeled.power())) {
            if (!node.active() || node.innate() || !channeled.learned().contains(node.id())) continue;
            LoadoutPayload.Entry entry = ClientLoadout.entry(node.id());
            list.add(new Ability(node.id(), Component.literal(node.name()),
                    withPerks(Component.literal(node.description()), channeled.power(), node.id(), entry == null ? 0 : entry.rank()),
                    roleOf(node.role(), node.description()), "Set skill · " + setName(channeled), awake, node.opensAt(),
                    entry != null ? entry.energy() : node.energy(), entry != null ? entry.cooldownTicks() : node.cooldown(),
                    entry == null ? "" : rank(entry), node.id(), false));
        }
        // The class's Super: on the Super key, never keys 1 to 8.
        for (SkillCatalog.Node node : SkillCatalog.styles(path)) {
            if (!learned.contains(node.id()) || setSuper != null) continue;
            list.add(new Ability(node.id(), Component.literal(node.name()), Component.literal(node.description()), node.role(),
                    ClientSuper.rank() == 0 ? "Super" : "Super · Level " + roman(ClientSuper.rank()) + " of " + roman(SuperMeter.TOP),
                    awake && superOpen(), SuperMeter.UNLOCK, 0, 0, superNext(), node.id(), true));
        }
        for (SkillCatalog.Node node : SkillCatalog.nodes(path)) {
            if (!node.active() || node.innate() || !learned.contains(node.id())) continue;
            LoadoutPayload.Entry entry = ClientLoadout.entry(node.id());
            list.add(new Ability(node.id(), Component.literal(node.name()),
                    withPerks(Component.literal(node.description()), path, node.id(), entry == null ? 0 : entry.rank()),
                    roleOf(node.role(), node.description()), node.signature() ? "Signature skill" : "Learned skill",
                    awake, node.opensAt(), entry != null ? entry.energy() : node.energy(),
                    entry != null ? entry.cooldownTicks() : node.cooldown(), entry == null ? "" : rank(entry), node.id(), false));
        }
        return list;
    }

    /** The set an empath channels now, or null. */
    private static MimicMemoryPayload.Slot channeledSet() {
        MimicMemoryPayload memory = ClientMimicMemory.get();
        return memory.selected() >= 0 && memory.selected() < memory.slots().size() ? memory.slots().get(memory.selected()) : null;
    }

    private static String setName(MimicMemoryPayload.Slot set) {
        return Component.translatable("ability.heroesevolved." + set.power()).getString();
    }

    /** A move's description with its rank rewards after it ({@link SkillCatalog#perkText}), for the Loadout card. */
    private static Component withPerks(Component description, String power, String move, int rank) {
        String perks = SkillCatalog.perkText(power, move, rank);
        return perks.isEmpty() ? description : description.copy().append(" " + perks);
    }

    private static String rank(LoadoutPayload.Entry entry) {
        String[] names = {"I", "II", "III"};
        String rank = names[Math.clamp(entry.rank(), 1, 3) - 1];
        int next = entry.rank() == 1 ? AbilityRanks.RANK_TWO : entry.rank() == 2 ? AbilityRanks.RANK_THREE : 0;
        return next > 0 ? "Rank " + rank + " (" + entry.uses() + "/" + next + ")" : "Rank " + rank;
    }

    /** A learned move's Rank from the loadout (1 to 3), or 0 when the server hasn't sent one. */
    private static int rankOf(String actionKey) {
        LoadoutPayload.Entry entry = ClientLoadout.entry(actionKey);
        return entry == null ? 0 : entry.rank();
    }

    private static int usesOf(String actionKey) {
        LoadoutPayload.Entry entry = ClientLoadout.entry(actionKey);
        return entry == null ? 0 : entry.uses();
    }

    /** "II · 40/75" for the detail card's Rank row; "III" at the top. */
    private static String rankShort(int rank, int uses) {
        String[] names = {"I", "II", "III"};
        int r = Math.clamp(rank, 1, 3);
        return r >= 3 ? "III" : names[r - 1] + " · " + uses + "/" + (r == 1 ? AbilityRanks.RANK_TWO : AbilityRanks.RANK_THREE);
    }

    private static String seconds(long ticks) {
        if (ticks <= 0) return "none";
        double s = ticks / 20.0;
        return s == Math.floor(s) ? (int) s + "s" : String.format("%.1fs", s);
    }

    /** Ability key {@code index} (1 to 8) as the player has it set in Controls. */
    private static String key(int index) {
        KeyMapping mapping = ModKeyMappings.ABILITY_KEYS[index - 1];
        return mapping.isUnbound() ? "#" + index : mapping.getTranslatedKeyMessage().getString().toUpperCase();
    }

    // ------------------------------------------------------------------
    // Pages
    // ------------------------------------------------------------------

    @Override protected void renderPage(GuiGraphics g, int mouseX, int mouseY, float partial) {
        hover = null;
        AbilitySnapshot power = power();
        if (power == null) {
            g.drawCenteredString(font, Component.literal("NO POWER YET").withStyle(ChatFormatting.BOLD), width / 2, height / 2 - 30, theme.accent());
            int y = height / 2 - 12;
            for (FormattedCharSequence line : font.split(Component.translatable("screen.heroesevolved.no_power"), Math.min(320, width - 40)))
                { g.drawCenteredString(font, line, width / 2, y, theme.text()); y += 11; }
            return;
        }
        switch (page) {
            case BUILD -> renderBuild(g, mouseX, mouseY);
            default -> renderLoadout(g, mouseX, mouseY);
        }
    }

    @Override protected void renderTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (hover != null) g.renderTooltip(font, font.split(hover, 220), mouseX, mouseY);
    }

    // ---- Loadout

    private void renderLoadout(GuiGraphics g, int mouseX, int mouseY) {
        List<Ability> list = abilities();
        String powerPath = power().abilityId().getPath();
        var colors = PowerUiColors.forPower(powerPath);
        int x = contentLeft(), top = contentTop(), bottom = contentBottom() - 4;
        int listW = Math.min(250, (int) (contentWidth() * 0.55F));
        g.drawString(font, "YOUR ABILITIES", x, top, theme.accent(), false);
        g.drawString(font, list.size() + "", x + font.width("YOUR ABILITIES") + 6, top, theme.muted(), false);
        int listTop = top + 12, visible = Math.max(1, (bottom - listTop) / ROW);
        scroll = Mth.clamp(scroll, 0, Math.max(0, list.size() - visible));
        Ability selected = list.stream().filter(a -> a.actionKey.equals(selectedAction)).findFirst().orElse(list.isEmpty() ? null : list.getFirst());
        if (selected != null) selectedAction = selected.actionKey;
        for (int i = scroll; i < Math.min(list.size(), scroll + visible); i++) {
            Ability a = list.get(i);
            int y = listTop + (i - scroll) * ROW;
            boolean isSelected = a == selected, over = mouseX >= x && mouseX < x + listW && mouseY >= y && mouseY < y + ROW - 2;
            g.fill(x, y, x + listW, y + ROW - 2, isSelected ? colors.selected() : over ? colors.surface() : 0x55000000);
            if (isSelected) g.renderOutline(x, y, listW, ROW - 2, colors.accent());
            g.fill(x, y, x + 2, y + ROW - 2, a.unlocked ? roleColor(a.role) : theme.line());
            if (a.unlocked) AbilityIcons.draw(g, powerPath, a.id, x + 5, y + 3, 16);
            else AbilityIcons.locked(g, x + 5, y + 3, 16);
            if (a.unlocked && a.rankLevel() > 0) {
                RankBadge.draw(g, x + 4, y + ROW - 10, a.rankLevel());
                if (mouseX >= x + 3 && mouseX < x + 21 && mouseY >= y + 2 && mouseY < y + ROW - 2)
                    hover = Component.literal(RankBadge.describe(a.rankLevel(), a.uses()));
            }
            int textX = x + 25, keyIndex = a.superKey ? Loadout.SUPER : ClientLoadout.keyOf(a.actionKey);
            String keyText = a.superKey ? superKey() : keyIndex > 0 ? key(keyIndex) : "—";
            int keyW = Math.max(16, font.width(keyText) + 6);
            int nameRoom = listW - 25 - keyW - 8;
            if (fitted(g, a.shownName().getString(), textX, y + 3, nameRoom, a.unlocked ? theme.text() : theme.dim(), false) && over) hover = a.shownName();
            String facts = !a.unlocked ? unlocksAt(a)
                    : a.superKey ? (ClientSuper.full() ? "Super ready" : "Super meter " + (int) ClientSuper.shown() + "%")
                    : a.stamina() + " · " + seconds(a.cooldown);
            String tag = a.unlocked ? roleLabel(a.role) : "LOCKED";
            int pillW = font.width(tag) + 6;
            g.drawString(font, ellipsis(facts, nameRoom - pillW - 4), textX, y + 12, theme.muted(), false);
            pill(g, x + listW - keyW - 6 - pillW, y + 11, tag, a.unlocked ? roleColor(a.role) : theme.dim());
            int kx = x + listW - keyW - 3;
            g.fill(kx, y + 4, kx + keyW, y + 17, keyIndex > 0 ? colors.surface() : 0x55000000);
            g.renderOutline(kx, y + 4, keyW, 13, keyIndex > 0 ? colors.edge() : theme.line());
            g.drawCenteredString(font, keyText, kx + keyW / 2, y + 7, keyIndex > 0 ? colors.highlight() : theme.dim());
            String target = a.actionKey;
            hits.add(new Hit(x, y, listW, ROW - 2, () -> selectedAction = target, null));
        }
        if (list.size() > visible) {
            int barX = x + listW + 2, barH = bottom - listTop, thumb = Math.max(10, barH * visible / list.size());
            int thumbY = listTop + (barH - thumb) * scroll / Math.max(1, list.size() - visible);
            g.fill(barX, listTop, barX + 2, bottom, 0x33FFFFFF);
            g.fill(barX, thumbY, barX + 2, thumbY + thumb, theme.accent());
        }
        // The selected ability and its two ways of assigning it.
        int rx = x + listW + 8, rw = contentRight() - rx;
        int keysH = 2 * 26 + 14, detailBottom = bottom - keysH - 6;
        panel(g, rx, top, rw, detailBottom - top);
        if (selected != null) {
            boolean open = selected.unlocked;
            if (open) AbilityIcons.draw(g, powerPath, selected.id, rx + 6, top + 6, 16);
            else AbilityIcons.locked(g, rx + 6, top + 6, 16);
            fitted(g, selected.shownName().getString(), rx + 26, top + 6, rw - 30, open ? theme.text() : theme.dim(), true);
            int px = rx + 26 + (open ? pill(g, rx + 26, top + 16, roleLabel(selected.role), roleColor(selected.role))
                    : pill(g, rx + 26, top + 16, "LOCKED", theme.dim())) + 4;
            g.drawString(font, ellipsis(selected.kind, rx + rw - px - 4), px, top + 17, theme.muted(), false);
            String stamina = selected.stamina();
            // Locked: no costs, numbers or words about what it does, only what opens it.
            String facts = !open ? unlocksAt(selected)
                    // The kind above already names the Super Level: here the meter, what the next level needs, and no costs.
                    : selected.superKey ? "Meter " + (int) ClientSuper.shown() + "%"
                    + (selected.rank.isEmpty() ? "" : "  ·  next " + selected.rank) + "  ·  no stamina or cooldown"
                    : (stamina.equals("free") ? "Free" : stamina) + "  ·  " + seconds(selected.cooldown) + " cooldown"
                    + (selected.rank.isEmpty() ? "" : "  ·  " + selected.rank);
            g.drawString(font, ellipsis(facts, rw - 12), rx + 6, top + 30, open ? theme.accent() : theme.muted(), false);
            int lines = Math.max(1, (detailBottom - (top + 44) - 12) / 10);
            Component about = open ? selected.description : Component.literal("Locked. What this move is stays hidden until you reach " + levelWord(selected)
                    + " Level " + selected.unlockLevel + ". Until then it can't go on a key.");
            int after = paragraph(g, about, rx + 6, top + 43, rw - 12, lines, open ? theme.text() : theme.dim());
            int keyIndex = ClientLoadout.keyOf(selected.actionKey);
            String binding = keyIndex > 0 ? key(keyIndex) : "";
            String status = !selected.unlocked ? unlocksAt(selected)
                    : selected.superKey ? "On " + superKey() + ", the Super key: fill its meter, then press it"
                    : binding.isEmpty() ? "Not on a key: click a key below" : binding;
            // A locked move's facts line already says what opens it.
            if (open) g.drawString(font, ellipsis(status, rw - 12), rx + 6, Math.min(after + 2, detailBottom - 11), colors.highlight(), false);
        }
        int ky = detailBottom + 6;
        Map<String, Ability> byKey = new HashMap<>();
        list.forEach(a -> byKey.put(a.actionKey, a));
        g.drawString(font, ellipsis(selected != null && !selected.unlocked ? "KEYS  ·  a locked move can't go on a key"
                : "KEYS  ·  click one to put the selected move on it", rw), rx, ky + 2, theme.muted(), false);
        renderKeyBindings(g, mouseX, mouseY, rx, ky + 14, rw, powerPath, colors, selected, byKey);
    }

    private static void bindingBox(GuiGraphics g, int x, int y, int w, int h,
                                   boolean selected, boolean over, PowerUiColors.Palette colors) {
        g.fill(x, y, x + w, y + h, over ? colors.hover() : selected ? colors.selected() : colors.surface());
        g.renderOutline(x, y, w, h, over ? colors.highlight() : selected ? colors.accent() : colors.edge());
    }

    private void renderKeyBindings(GuiGraphics g, int mouseX, int mouseY, int rx, int y, int rw, String powerPath,
                                   PowerUiColors.Palette colors, Ability selected, Map<String, Ability> byKey) {
        int slotW = (rw - 9) / 4;
        for (int k = 1; k <= Loadout.KEYS; k++) {
            int sx = rx + ((k - 1) % 4) * (slotW + 3), sy = y + ((k - 1) / 4) * 25;
            String bound = ClientLoadout.onKey(k);
            Ability on = byKey.get(bound);
            boolean holdsSelected = selected != null && bound.equals(selected.actionKey);
            boolean over = mouseX >= sx && mouseX < sx + slotW && mouseY >= sy && mouseY < sy + 24;
            bindingBox(g, sx, sy, slotW, 24, holdsSelected, over, colors);
            g.drawString(font, key(k), sx + 3, sy + 2, colors.highlight(), false);
            if (on != null) {
                if (on.unlocked) AbilityIcons.draw(g, powerPath, on.id, sx + slotW - 14, sy + 2, 12);
                else AbilityIcons.locked(g, sx + slotW - 14, sy + 2, 12);
                if (on.unlocked && on.rankLevel() > 0)
                    RankBadge.draw(g, sx + slotW - 16 - RankBadge.width(on.rankLevel()), sy + 3, on.rankLevel());
                fitted(g, on.unlocked ? on.name.getString() : "Locked", sx + 3, sy + 13, slotW - 6, on.unlocked ? theme.text() : theme.dim(), false);
            } else g.drawString(font, "empty", sx + 3, sy + 13, theme.dim(), false);
            int index = k;
            Ability chosen = selected;
            hits.add(new Hit(sx, sy, slotW, 24, () -> {
                if (chosen == null || !chosen.unlocked || chosen.superKey) return;
                bind(index, holdsSelected ? "" : chosen.actionKey);
            }, () -> bind(index, "")));
            if (over) hover = (on == null ? Component.literal("Empty") : on.unlocked ? on.name.copy()
                    : Component.literal("Locked: unlocks at " + levelWord(on) + " Level " + on.unlockLevel))
                    .append(Component.literal(chosen != null && !chosen.unlocked ? "\nA locked move can't go on a key. Right-click to clear."
                            : "\nClick to assign. Right-click to clear."));
        }
    }

    // ---- Build: the class header, the branches as columns, the detail card

    /**
     * The Build page (December 2026, the user's pick of three mockups). Over the tree, the class header: a small square
     * eclipse whose rim is the Super meter, the Super's name and fill, and the three classes as buttons. Under it the
     * three branches as columns, depth as rows labelled with the Level each opens at, every name under its hex. Down the
     * right, a card for the selected skill or class: its facts as rows, its whole description and its buttons.
     */
    private void renderBuild(GuiGraphics g, int mouseX, int mouseY) {
        MimicMemoryPayload.Slot set = viewedSet();
        int stripH = sets().isEmpty() ? 0 : renderSetStrip(g, mouseX, mouseY, set);
        shownSet = set;
        try { renderTree(g, mouseX, mouseY, set, stripH); }
        finally { shownSet = null; }
    }

    /**
     * An empath's strip over the Build page: arrows either side and, between them, whose tree this is. For a set, its
     * Set Level and a bar of the Mastery to the next (it earns while channeled, never past your own Level).
     */
    private int renderSetStrip(GuiGraphics g, int mouseX, int mouseY, MimicMemoryPayload.Slot set) {
        int x = contentLeft(), top = contentTop(), w = contentWidth(), h = 16, arrowW = 18;
        button(g, x, top, arrowW, h, Component.literal("‹").withStyle(ChatFormatting.BOLD), true, false, mouseX, mouseY, () -> step(-1));
        button(g, x + w - arrowW, top, arrowW, h, Component.literal("›").withStyle(ChatFormatting.BOLD), true, false, mouseX, mouseY, () -> step(1));
        int mx = x + arrowW + 4, mw = w - 2 * arrowW - 8, count = sets().size() + 1;
        panel(g, mx, top, mw, h);
        String page = (view + 1) + " / " + count;
        if (set == null) {
            fitted(g, "YOUR OWN TREE · EMPATHIC MIMICRY", mx + 5, top + 4, mw - font.width(page) - 14, theme.text(), true);
        } else {
            int color = 0xFF000000 | com.jayptucker.heroesevolved.mimicry.MimicColors.color(set.power());
            String name = Component.translatable("ability.heroesevolved." + set.power()).getString().toUpperCase();
            boolean channeled = ClientMimicMemory.get().slots().indexOf(set) == ClientMimicMemory.get().selected();
            String title = name + " · SET LEVEL " + set.setLevel() + (channeled ? " · CHANNELED" : "");
            int titleW = Math.min(font.width(title) + 4, mw * 11 / 20);
            fitted(g, title, mx + 5, top + 4, titleW, color, true);
            int bx = mx + 10 + titleW, bw = mx + mw - font.width(page) - 12 - bx;
            if (bw > 24) {
                float fill = set.needed() <= 0 ? 1 : Math.min(1F, set.into() / (float) set.needed());
                g.fill(bx, top + 6, bx + bw, top + 9, 0x66000000);
                g.fill(bx, top + 6, bx + Math.round(bw * fill), top + 9, set.held() ? theme.dim() : color);
            }
            if (mouseX >= mx && mouseX < mx + mw && mouseY >= top && mouseY < top + h)
                hover = Component.literal(name + ", Set Level " + set.setLevel()).withColor(color)
                        .append(Component.literal("\n" + (set.needed() <= 0 ? "The top." : set.held()
                                ? "Held at your own Level: it grows again when you do."
                                : "Mastery " + set.into() + " / " + set.needed() + " to Set Level " + (set.setLevel() + 1) + "."))
                                .withColor(0xFFDDDDDD))
                        .append(Component.literal("\nA set earns the Mastery you earn while it is channeled, on a curve half as long."
                                + " Its moves open by its Set Level; its tree has half the points, and its class's Super opens at Set Level "
                                + SuperMeter.UNLOCK + ".").withColor(0xFFAAAAAA));
        }
        g.drawString(font, page, mx + mw - font.width(page) - 5, top + 4, theme.muted(), false);
        return h + 4;
    }

    private void renderTree(GuiGraphics g, int mouseX, int mouseY, MimicMemoryPayload.Slot set, int stripH) {
        AbilitySnapshot power = power();
        String path = set != null ? set.power() : power.abilityId().getPath();
        boolean awake = set != null || power.unlocked();
        Set<String> learned = learned();
        int points = set != null ? set.points() : points(), level = set != null ? set.setLevel() : ClientLoadout.get().level();
        List<SkillCatalog.Node> nodes = SkillCatalog.nodes(path), styles = new ArrayList<>(SkillCatalog.styles(path));
        styles.sort(java.util.Comparator.comparingInt(n -> SkillCatalog.ROLES.indexOf(n.role())));
        SkillCatalog.Node chosen = styles.stream().filter(n -> learned.contains(n.id())).findFirst().orElse(null);
        // Nothing picked yet: the class, or with none chosen the first class, since a class comes before any skill.
        if (SkillCatalog.find(path, selectedNode).isEmpty())
            selectedNode = chosen != null ? chosen.id() : !styles.isEmpty() ? styles.getFirst().id() : !nodes.isEmpty() ? nodes.getFirst().id() : "";
        // A build holds one capstone, and a second once Evolved: "taken" means it holds as many as it may. A set never
        // holds one.
        boolean capstoneTaken = set != null || nodes.stream().filter(n -> n.capstone() && learned.contains(n.id())).count() >= SkillCatalog.capstones(level);
        int x = contentLeft(), top = contentTop() + stripH, bottom = contentBottom() - 4, w = contentWidth();
        int cardW = Mth.clamp(w * 3 / 10, 112, 190), cardX = x + w - cardW, treeRight = cardX - 6;
        int headerH = Mth.clamp((bottom - top) / 8, 28, 36);
        renderClassHeader(g, mouseX, mouseY, styles, chosen, awake, level, x, top, treeRight - x, headerH);
        if (SkillCatalog.compass(path)) renderCompass(g, mouseX, mouseY, path, learned, awake, level, points, capstoneTaken, x, top + headerH + 5, treeRight, bottom);
        else renderColumns(g, mouseX, mouseY, path, nodes, learned, awake, level, points, capstoneTaken, x, top + headerH + 5, treeRight, bottom);
        SkillCatalog.find(path, selectedNode).ifPresent(n ->
                detailCard(g, n, cardX, top, cardW, bottom - top, mouseX, mouseY, awake, learned, level, points, capstoneTaken, chosen));
    }

    /** The Super key as the player has it set, for the menu's words. */
    private static String superKey() {
        KeyMapping mapping = ModKeyMappings.SUPER;
        return mapping.isUnbound() ? "the Super key" : mapping.getTranslatedKeyMessage().getString().toUpperCase();
    }

    private static String roman(int rank) { return SuperMeter.roman(Math.max(1, rank)); }

    /** Whether the Super has opened (Power Level {@link SuperMeter#UNLOCK}); before that it is a mystery, as any lock is. */
    private static boolean superOpen() { return (shownSet != null ? shownSet.setLevel() : ClientLoadout.get().level()) >= SuperMeter.UNLOCK; }

    /** The next Super Level in a few words, "Lv 18 · 9/15 casts", or "" at the top. */
    private static String superNext() {
        int rank = ClientSuper.rank();
        if (rank == 0) return "Lv " + SuperMeter.UNLOCK;
        if (rank >= SuperMeter.TOP) return "";
        int l = rank + 1, level = ClientLoadout.get().level(), casts = ClientSuper.casts();
        String lv = level < SuperMeter.LEVEL_POWER[l] ? "Lv " + SuperMeter.LEVEL_POWER[l] : "";
        String cast = casts < SuperMeter.LEVEL_CASTS[l] ? casts + "/" + SuperMeter.LEVEL_CASTS[l] + " casts" : "";
        return lv + (!lv.isEmpty() && !cast.isEmpty() ? " · " : "") + cast;
    }

    /** Where the Super stands, in a few words: "63% · Level II", "Ready · Y", "unlocks at Level 15". */
    private static String meter() {
        return ClientSuper.rank() == 0 || !superOpen() ? "unlocks at Level " + SuperMeter.UNLOCK
                : ClientSuper.full() ? "Ready · " + superKey() : (int) ClientSuper.shown() + "% · Level " + roman(ClientSuper.rank());
    }

    /** The meter alone, for the class card, whose Super Level has a row of its own: "63%", "Ready · Y". */
    private static String meterFill() {
        return ClientSuper.full() ? "Ready · " + superKey() : (int) ClientSuper.shown() + "%";
    }

    /**
     * The class header, {@code w} wide and {@code h} high: the eclipse (its rim the Super meter, lit from the class's
     * corner), the chosen Super's name, a bar and its fill, and the classes as buttons on the right. A click on a class
     * shows it in the card; a second click chooses it, as a skill's hex does.
     */
    private void renderClassHeader(GuiGraphics g, int mouseX, int mouseY, List<SkillCatalog.Node> styles, SkillCatalog.Node chosen,
                                   boolean awake, int level, int x, int top, int w, int h) {
        String role = chosen == null ? "" : chosen.role();
        int classColor = chosen == null ? theme.stamina() : roleColor(role);
        boolean full = chosen != null && ClientSuper.full();
        float fill = chosen == null ? 0 : ClientSuper.shown() / 100F, pulse = .5F + .5F * Mth.sin(frame * .25F);
        // The eclipse: a square of night the header's height, the moon's black square in it, the rim the meter.
        int side = Math.max(8, Math.round(h * .4F)), cx = x + h / 2, cy = top + h / 2, rimW = h >= 32 ? 2 : 1;
        g.fill(x, top, x + h, top + h, SuperGauge.SKY);
        g.enableScissor(x + 1, top + 1, x + h - 1, top + h - 1);
        SuperGauge.eclipse(g, cx, cy, side, full ? classColor : theme.stamina(),
                chosen == null ? .5F : full ? .85F + .15F * pulse : .5F + .4F * fill, SuperGauge.time());
        g.disableScissor();
        g.renderOutline(x, top, h, h, theme.line());
        SuperGauge.rim(g, cx, cy, side, SuperGauge.corner(role), 1, 0x40FFFFFF, 1);
        if (chosen != null) SuperGauge.rim(g, cx, cy, side, SuperGauge.corner(role), full ? 1 : fill,
                SuperGauge.lighten(full ? classColor : theme.stamina(), .45F), rimW);
        if (full) SuperGauge.bead(g, cx, cy, side, SuperGauge.corner(role), pulse, rimW);
        if (mouseX >= x && mouseX < x + h && mouseY >= top && mouseY < top + h)
            hover = Component.literal(chosen == null ? "Your Super's meter. Choose a class first." : !superOpen() ? "Your Super " + meter()
                            : chosen.name() + ": " + meter() + (superNext().isEmpty() ? "" : "\n" + ClientSuper.next(ClientLoadout.get().level())))
                    .append(Component.literal(!superOpen() && chosen != null ? "\nWhat it is stays hidden until then."
                            : "\nIts rim fills as you play your class's role.").withColor(0xFFAAAAAA));

        // The classes, as buttons on the right.
        int count = Math.max(1, styles.size()), gap = 3;
        int bw = Mth.clamp((w - h - 8) * 13 / 20 / count - gap, 40, 110), bx0 = x + w - count * bw - (count - 1) * gap;
        boolean open = awake && styles.stream().allMatch(s -> opens(s, level));
        for (int i = 0; i < styles.size(); i++) {
            SkillCatalog.Node s = styles.get(i);
            int bx = bx0 + i * (bw + gap), color = roleColor(s.role());
            boolean mine = s == chosen, picked = s.id().equals(selectedNode);
            boolean over = mouseX >= bx && mouseX < bx + bw && mouseY >= top && mouseY < top + h;
            g.fill(bx, top, bx + bw, top + h, mine ? (color & 0x00FFFFFF) | 0x55000000 : over ? theme.buttonHover() : theme.panel());
            // With no class yet, the classes blink like a skill that can be learned: this is the first choice.
            boolean beckon = chosen == null && open && (frame / 10) % 2 == 0;
            g.renderOutline(bx, top, bw, h, mine || picked || over || beckon ? color : (color & 0x00FFFFFF) | 0x77000000);
            if (picked) g.renderOutline(bx - 1, top - 1, bw + 2, h + 2, theme.accent());
            int ly = top + (h - 18) / 2;
            boolean tick = mine && font.width(Component.literal(roleLabel(s.role()) + " ✔").withStyle(ChatFormatting.BOLD)) * .75F <= bw - 4;
            centered(g, roleLabel(s.role()) + (tick ? " ✔" : ""), bx + bw / 2, ly, bw - 4, color, true);
            boolean shown = revealed(s, awake, level, learned());
            // A Super stays a mystery until it opens; the class (and its perk) is chosen long before.
            String under = !awake ? "Not awake" : !shown || !open && !mine ? "Level " + s.opensAt() : superOpen() ? s.name() : "Super: Lv " + SuperMeter.UNLOCK;
            inBox(g, under, bx + 2, ly + 10, bw - 4, top + h - 2 - (ly + 10), open || mine ? theme.text() : theme.dim());
            String id = s.id();
            boolean choosable = !mine && open && !pending;
            hits.add(new Hit(bx, top, bw, h, () -> {
                if (id.equals(selectedNode) && choosable) buy(id);
                selectedNode = id;
            }, null));
            if (over && !shown) hover = Component.literal(roleLabel(s.role()) + ": locked").withColor(color)
                    .append(Component.literal("\n" + (awake ? unlocksAt(s.opensAt()) + "." : "Once your power wakes.")).withColor(0xFFAAAAAA));
            else if (over) hover = Component.literal(roleLabel(s.role()) + ": " + (superOpen() ? s.name() : "its Super unlocks at " + (shownSet != null ? "Set" : "Power") + " Level " + SuperMeter.UNLOCK)).withColor(color)
                    .append(Component.literal("\n" + PERKS[Math.max(0, SkillCatalog.ROLES.indexOf(s.role()))]).withColor(0xFFDDDDDD))
                    .append(Component.literal(mine ? "\nYour class." : picked && choosable ? "\nClick again to " + (chosen == null ? "choose" : "switch to") + " it. It's free."
                            : "\nClick to see it in the card.").withColor(0xFFAAAAAA));
        }

        // Between them: the Super's name, its bar and its fill, or the call to choose.
        int ix = x + h + 5, room = bx0 - ix - 5, iy = top + (h - 27) / 2;
        if (room < 24) return;
        if (chosen != null) {
            fitted(g, superOpen() ? chosen.name() : MYSTERY, ix, iy, room, superOpen() ? theme.text() : theme.dim(), true);
            g.fill(ix, iy + 11, ix + room, iy + 14, 0x66000000);
            if (ClientSuper.rank() > 0 && superOpen()) g.fill(ix, iy + 11, ix + Math.round(room * (full ? 1 : fill)), iy + 14, classColor);
            fitted(g, "Super " + meter(), ix, iy + 18, room, full ? classColor : theme.muted(), false);
        } else {
            fitted(g, "CHOOSE A CLASS", ix, iy + 2, room, theme.accent(), true);
            String why = open ? "Free. Skills open after." : !awake ? "Once your power wakes." : "Free, from Level "
                    + styles.getFirst().opensAt() + ".";
            fitted(g, why, ix, iy + 15, room, theme.muted(), false);
        }
    }

    /** The compass last laid out, kept while the page keeps its size. */
    private CompassTree compass;
    private String compassKey = "";

    /**
     * A new-world power's tree: a compass of four branches in the power's own art ({@code CompassTree} lays it out and
     * draws it). What a node is, what it says and what a click does are the same as in the columns.
     */
    private void renderCompass(GuiGraphics g, int mouseX, int mouseY, String path, Set<String> learned, boolean awake, int level,
                               int points, boolean capstoneTaken, int x, int top, int right, int bottom) {
        String key = path + x + "," + top + "," + right + "," + bottom + "," + minecraft.getWindow().getGuiScale();
        if (compass == null || !key.equals(compassKey)) {
            compass = new CompassTree(path, x, top, right - x, bottom - top);
            compassKey = key;
        }
        compass.draw(g, font, n -> {
            boolean shown = revealed(n, awake, level, learned), has = shown && learned.contains(n.id());
            return has ? CompassTree.State.LEARNED
                    : !shown ? CompassTree.State.LOCKED
                    : canLearn(n, awake, false, level, learned, points, capstoneTaken) ? CompassTree.State.READY
                    : CompassTree.State.WAITING;
        }, learned, level, selectedNode, mouseX, mouseY);
        g.renderOutline(x, top, right - x, bottom - top, theme.line());
        if (mouseX < x || mouseX >= right || mouseY < top || mouseY >= bottom) return;
        var over = compass.at(mouseX, mouseY);
        if (over == null) {
            Runnable middle = compass.middle(mouseX, mouseY);
            if (middle != null) hits.add(new Hit(x, top, right - x, bottom - top, middle, null));
            return;
        }
        SkillCatalog.Node n = over.node();
        boolean shown = revealed(n, awake, level, learned), buyable = canLearn(n, awake, learned.contains(n.id()), level, learned, points, capstoneTaken);
        hover = !shown ? Component.literal("Locked").append(Component.literal("\n" + unlocks(n, awake, level, learned) + ".").withColor(0xFFAAAAAA))
                : badged(n);
        hits.add(new Hit(x, top, right - x, bottom - top, () -> {
            if (n.id().equals(selectedNode) && buyable) buy(n.id());
            selectedNode = n.id();
        }, null));
    }

    /**
     * The three branches as columns between {@code x} and {@code right}: each branch's name and a bar of how much of it
     * is learned on top, its root under that, a fork's lanes side by side and each child a row below its parent. Every
     * row is labelled on the left with the Level it opens at; each name sits under its hex, in whole words.
     */
    private void renderColumns(GuiGraphics g, int mouseX, int mouseY, String path, List<SkillCatalog.Node> nodes, Set<String> learned,
                               boolean awake, int level, int points, boolean capstoneTaken, int x, int top, int right, int bottom) {
        Map<String, double[]> place = treePlaces(path);
        int depths = 1 + (int) place.values().stream().mapToDouble(p -> p[1]).max().orElse(3);
        // The Level each row opens at: the lowest of its skills', and the highest when they differ (since 1.2 a
        // capstone opens at 18 beside skills of its tier that open at 10 or 15).
        int[] rowLevel = new int[depths], rowMost = new int[depths];
        java.util.Arrays.fill(rowLevel, Integer.MAX_VALUE);
        for (SkillCatalog.Node n : nodes) {
            int d = (int) place.get(n.id())[1];
            rowLevel[d] = Math.min(rowLevel[d], n.opensAt());
            rowMost[d] = Math.max(rowMost[d], n.opensAt());
        }
        int railW = font.width("Lv 20") + 4, allX = x + railW, allW = right - allX;
        int headH = 15, rowsTop = top + headH, rowH = Math.max(12, (bottom - rowsTop) / depths);
        int[] lanes = new int[3];
        for (int b = 0; b < 3; b++) {
            int fb = b;
            lanes[b] = 1 + (int) nodes.stream().filter(n -> n.branch() == fb).mapToDouble(n -> place.get(n.id())[0]).max().orElse(0);
        }
        // One hex size and one size of letters everywhere, so the rows line up. Names go under the hexes, or beside them
        // where the rows are too low for that (a tree of six rows in a small window).
        // A branch that forks gets a wider column when three even ones leave its names no room.
        String key = path + allW + "," + rowH + "," + minecraft.getWindow().getGuiScale();
        if (columns == null || !key.equals(columnsKey)) {
            columns = columns(nodes, place, lanes, new int[] {allW / 3, allW / 3, allW / 3}, rowH);
            if (!columns.whole()) {
                float parts = lanes[0] + lanes[1] + lanes[2] + 1.5F;
                Columns uneven = columns(nodes, place, lanes, new int[] {(int) (allW * (lanes[0] + .5F) / parts), (int) (allW * (lanes[1] + .5F) / parts), (int) (allW * (lanes[2] + .5F) / parts)}, rowH);
                if (uneven.whole()) columns = uneven;
            }
            columnsKey = key;
        }
        Columns fit = columns;
        int[] colW = fit.wide(), colX = {allX, allX + colW[0], allX + colW[0] + colW[1]};
        float scale = fit.hex();
        int hw = Math.round(HEX_W * scale), hh = Math.round(HEX_H * scale);
        float lineH = 9 * fit.text();
        // Under each hex: its name, then a gap for the line that crosses over the next row's hexes (a fork's line once
        // struck through "World Frequency" in Vibe's six rows at GUI scale 3).
        int block = fit.beside() ? hh : hh + 1 + Math.min(rowH - hh - 6, Mth.ceil(fit.lines() * lineH)), offset = Math.max(0, (rowH - block) / 2);

        // The rows: every other one shaded, each labelled with its Level (both, one over the other, when its skills
        // open at two, and the room allows).
        for (int d = 0; d < depths; d++) {
            int ry = rowsTop + d * rowH;
            if (d % 2 == 1) g.fill(x, ry, right, ry + rowH, 0x12FFFFFF);
            if (rowLevel[d] == Integer.MAX_VALUE) continue;
            int labelY = ry + offset + (hh - 8) / 2;
            boolean two = rowMost[d] > rowLevel[d] && rowH >= 24;
            g.drawString(font, "Lv " + rowLevel[d], x + 1, two ? labelY - 5 : labelY, level >= rowLevel[d] ? theme.muted() : theme.dim(), false);
            if (two) g.drawString(font, "Lv " + rowMost[d], x + 1, labelY + 5, level >= rowMost[d] ? theme.muted() : theme.dim(), false);
        }
        // Where every hex sits: its top left, the width of its lane, where its lane starts, and the room for its name.
        Map<String, int[]> at = new HashMap<>();
        for (SkillCatalog.Node n : nodes) {
            double[] p = place.get(n.id());
            float laneW = colW[n.branch()] / (float) lanes[n.branch()];
            int centre = colX[n.branch()] + Math.round((float) (p[0] + .5) * laneW);
            int start = centre - Math.round(laneW / 2), hexX = centre - hw / 2 - (fit.beside() ? fit.shift()[n.branch()] : 0);
            at.put(n.id(), new int[] {hexX, rowsTop + (int) p[1] * rowH + offset, Math.round(laneW), start});
        }
        // The branch heads: a name, a bar of what's learned, and a stem down into the root.
        for (int b = 0; b < 3; b++) {
            int fb = b, cx = colX[b] + colW[b] / 2;
            if (b > 0) g.fill(colX[b], top, colX[b] + 1, bottom, 0x14FFFFFF);
            long total = nodes.stream().filter(n -> n.branch() == fb).count();
            long owned = nodes.stream().filter(n -> n.branch() == fb && (n.innate() && opens(n, level) || learned.contains(n.id()))).count();
            String name = SkillCatalog.branchName(path, b).toUpperCase();
            centered(g, name, cx, top + 1, colW[b] - 4, theme.text(), false);
            int barW = Math.min(colW[b] - 12, 56), barX = cx - barW / 2;
            g.fill(barX, top + 11, barX + barW, top + 13, 0x66000000);
            g.fill(barX, top + 11, barX + (int) (barW * owned / Math.max(1, total)), top + 13, owned == total ? theme.accent() : theme.wire());
            boolean lit = nodes.stream().anyMatch(n -> n.branch() == fb && !n.innate() && learned.contains(n.id()));
            nodes.stream().filter(n -> n.branch() == fb && n.prerequisite().isEmpty()).forEach(root -> {
                int[] r = at.get(root.id());
                int rx = r[0] + hw / 2;
                if (r[1] > top + 13) g.fill(rx - 1, top + 13, rx + 1, r[1], lit ? theme.wire() : theme.line());
            });
            if (mouseX >= colX[b] && mouseX < colX[b] + colW[b] && mouseY >= top && mouseY < top + 14)
                hover = Component.literal(SkillCatalog.branchName(path, b) + ": " + owned + " of " + total + " learned");
        }
        // Lines from each parent down to its children: down from the hex, across just over the child, into it.
        for (SkillCatalog.Node n : nodes) {
            if (n.prerequisite().isEmpty() || !at.containsKey(n.prerequisite())) continue;
            int[] c = at.get(n.id()), p = at.get(n.prerequisite());
            boolean on = n.innate() ? SkillCatalog.satisfied(n.power(), learned, n.prerequisite()) : learned.contains(n.id());
            int color = on ? theme.wire() : theme.line();
            int px = p[0] + hw / 2, ccx = c[0] + hw / 2, py = p[1] + hh, mid = c[1] - 3;
            g.fill(px - 1, py - 1, px + 1, mid + 1, color);
            g.fill(Math.min(px, ccx) - 1, mid - 1, Math.max(px, ccx) + 1, mid + 1, color);
            g.fill(ccx - 1, mid - 1, ccx + 1, c[1] + 1, color);
        }
        for (SkillCatalog.Node n : nodes) {
            int[] c = at.get(n.id());
            int cellX = c[3], cellY = c[1] - offset;
            boolean shown = revealed(n, awake, level, learned);
            boolean has = shown && (n.innate() || learned.contains(n.id()));
            boolean canLearn = canLearn(n, awake, has, level, learned, points, capstoneTaken);
            boolean over = mouseX >= cellX && mouseX < cellX + c[2] && mouseY >= cellY && mouseY < cellY + rowH;
            g.pose().pushPose();
            g.pose().translate(c[0], c[1], 0);
            g.pose().scale(scale, scale, 1);
            if (has) inked(g, HEX_LEARNED, 0, 0);
            else g.blitSprite(canLearn ? HEX_OPEN : HEX_LOCKED, 0, 0, HEX_W, HEX_H);
            if (!shown) AbilityIcons.locked(g, 5, 7, 16);
            else AbilityIcons.draw(g, path, n.id(), 5, 7, 16);
            if (shown && !has && !canLearn) g.fill(4, 7, 22, 23, 0x88201A16);
            // Badges keep their own colours whatever the theme: a gold capstone on the right, a violet signature on the
            // left. A locked skill shows neither: what it is stays a surprise.
            if (shown && n.capstone()) g.drawString(font, "✦", HEX_W - 7, -1, CAPSTONE, true);
            if (shown && n.signature()) g.drawString(font, "★", -1, -1, SIGNATURE, true);
            // A learned move's Rank, at the foot of its hex (Trello #270).
            int nodeRank = has && n.active() && !n.innate() ? rankOf(n.id()) : 0;
            if (nodeRank > 0) RankBadge.draw(g, (HEX_W - RankBadge.width(nodeRank)) / 2, HEX_H - RankBadge.height() - 1, nodeRank);
            if (!has && canLearn && (frame / 10) % 2 == 0) inked(g, HEX_SELECTED, 0, 0);
            if (n.id().equals(selectedNode) || over) inked(g, HEX_SELECTED, 0, 0);
            g.pose().popPose();
            if (over) hover = shown ? badged(n) : Component.literal("Locked").append(Component.literal("\n" + unlocks(n, awake, level, learned) + ".").withColor(0xFFAAAAAA));
            // Its name in whole words, under its hex or beside it; "???" while locked.
            int room = fit.beside() ? besideRoom(n, nodes, place, lanes, colW[n.branch()], hw, fit.shift()[n.branch()]) : Math.max(16, c[2] - 3);
            Label label = label(shown ? n.name() : MYSTERY, room, fit.lines(), fit.text());
            float high = label.lines().size() * 9 * label.scale() - label.scale();
            for (int line = 0; line < label.lines().size(); line++) {
                String text = label.lines().get(line);
                g.pose().pushPose();
                if (fit.beside()) g.pose().translate(c[0] + hw + 3, c[1] + (hh - high) / 2 + line * 9 * label.scale(), 0);
                else g.pose().translate(c[0] + hw / 2F - font.width(text) * label.scale() / 2, c[1] + hh + 1 + line * lineH, 0);
                g.pose().scale(label.scale(), label.scale(), 1);
                // A dark backing, so a line past the name never strikes through it.
                g.fill(-1, -1, font.width(text) + 1, 8, 0xB0000000);
                g.drawString(font, text, 0, 0, has ? theme.accent() : canLearn ? theme.text() : theme.dim(), false);
                g.pose().popPose();
            }
            String id = n.id();
            boolean buyable = canLearn && !has;
            hits.add(new Hit(cellX, cellY, c[2], rowH, () -> {
                if (id.equals(selectedNode) && buyable) buy(id);
                selectedNode = id;
            }, null));
        }
    }

    /**
     * How a power's columns are drawn: how large its hexes are, the size of every name and the most lines one takes, and
     * whether names stand beside the hexes; then {@code shift} is how far left each branch's hexes move to make room.
     * {@code wide} is how wide each branch's column is. {@code whole} is false when the page is too small to write every name out.
     */
    private record Columns(float hex, float text, int lines, boolean beside, int[] shift, int[] wide, boolean whole) {}
    /** The columns last laid out, kept while the page keeps its size. */
    private Columns columns;
    private String columnsKey = "";

    /**
     * The largest hexes and letters with which every name of the tree is written whole, in whole words. Names go under
     * the hexes where the rows are high enough, else beside them; a page too small for either has them under, the longest
     * cut short.
     */
    private Columns columns(List<SkillCatalog.Node> nodes, Map<String, double[]> place, int[] lanes, int[] colW, int rowH) {
        float narrow = Math.min(colW[0] / (float) lanes[0], Math.min(colW[1] / (float) lanes[1], colW[2] / (float) lanes[2]));
        Columns best = null;
        for (float text : CompassTree.letterSizes()) for (int lines = 1; lines <= 3; lines++) {
            int most = lines;
            float under = Math.min(1, Math.min((narrow - 4) / HEX_W, (rowH - 6F - Mth.ceil(lines * 9 * text)) / HEX_H));
            if (lines < 3 && under >= SMALLEST_HEX && (best == null || worth(under, text, false) > worth(best))
                    && nodes.stream().allMatch(n -> fits(n.name(), Math.max(16, Math.round(colW[n.branch()] / (float) lanes[n.branch()]) - 3), most, text)))
                best = new Columns(under, text, lines, false, new int[3], colW, true);
            if (lines * 9 * text > rowH - 4) continue;
            // Beside them, the hexes give way to the names a little at a time.
            for (float hex = Math.min(1, (rowH - 5F) / HEX_H); hex >= SMALLEST_HEX; hex -= .05F) {
                if (best != null && worth(hex, text, true) <= worth(best)) break;
                int hw = Math.round(HEX_W * hex);
                int[] shift = new int[3];
                for (SkillCatalog.Node n : nodes) {
                    // Hex and name together stand in the middle of the lane, as far as the lane lets them.
                    Label label = label(n.name(), Math.round(colW[n.branch()] / (float) lanes[n.branch()]) - hw - 6, most, text);
                    for (String line : label.lines()) shift[n.branch()] = Math.max(shift[n.branch()], Math.round((font.width(line) * text + 3) / 2));
                }
                if (nodes.stream().allMatch(n -> fits(n.name(), besideRoom(n, nodes, place, lanes, colW[n.branch()], hw, shift[n.branch()]), most, text)))
                    best = new Columns(hex, text, lines, true, shift, colW, true);
            }
        }
        if (best != null) return best;
        float text = CompassTree.letterSizes().getLast();
        int lines = rowH - SMALLEST_HEX * HEX_H - 6 >= Mth.ceil(18 * text) ? 2 : 1;
        return new Columns(Mth.clamp(Math.min((narrow - 4) / HEX_W, (rowH - 6F - Mth.ceil(lines * 9 * text)) / HEX_H), SMALLEST_HEX, 1F), text, lines, false, new int[3], colW, false);
    }
    private static final float SMALLEST_HEX = .45F;
    /** What a layout is worth: big hexes, letters that are easy to read (past three quarters it hardly matters), names under rather than beside. */
    private static float worth(float hex, float text, boolean beside) { return Math.min(hex, .85F) + Math.min(text, .75F) * 1.2F + Math.max(0, text - .75F) * .4F - (beside ? .1F : 0); }
    private static float worth(Columns c) { return worth(c.hex, c.text, c.beside); }
    private boolean fits(String name, int room, int lines, float scale) {
        List<String> whole = byWords(name.trim().split(" +"), (int) (room / scale), false);
        return whole != null && whole.size() <= lines;
    }
    /** The pixels from beside a hex to the next lane, or to the end of its column when it is alone in its row. */
    private static int besideRoom(SkillCatalog.Node n, List<SkillCatalog.Node> nodes, Map<String, double[]> place, int[] lanes, int colW, int hexW, int shift) {
        double[] p = place.get(n.id());
        float laneW = colW / (float) lanes[n.branch()], centre = (float) (p[0] + .5) * laneW;
        boolean alone = nodes.stream().filter(o -> o.branch() == n.branch() && place.get(o.id())[1] == p[1]).count() == 1;
        return Math.round((alone ? colW : centre + laneW / 2) - (centre - shift + hexW / 2F) - 6);
    }

    /** A fact's value, ending at {@code end}: smaller if it must be, and only then cut short (true when it was). */
    private boolean right(GuiGraphics g, String text, int end, int y, int room) {
        float scale = Mth.clamp(room / (float) Math.max(1, font.width(text)), 2 / 3F, 1);
        String shown = ellipsis(text, (int) (room / scale));
        g.pose().pushPose();
        g.pose().translate(end - font.width(shown) * scale, y + 4 * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, shown, 0, 0, theme.text(), false);
        g.pose().popPose();
        return !shown.equals(text);
    }

    /** A name in a small box, centred: on one line if it fits at a readable size, or on two, or smaller. */
    private void inBox(GuiGraphics g, String text, int x, int y, int w, int h, int color) {
        // Two lines only once one would have to be small.
        for (float scale : new float[] {1, .85F, .75F, 2 / 3F, .6F, small()}) for (int most = 1; most <= (scale > .75F ? 1 : 2); most++) {
            if (!fits(text, w, most, scale) || (9 * most - 1) * scale > h) continue;
            List<String> lines = byWords(text.trim().split(" +"), (int) (w / scale), false);
            float top = y + (h - (9 * lines.size() - 1) * scale) / 2;
            for (int i = 0; i < lines.size(); i++) {
                g.pose().pushPose();
                g.pose().translate(x + (w - font.width(lines.get(i)) * scale) / 2, top + i * 9 * scale, 0);
                g.pose().scale(scale, scale, 1);
                g.drawString(font, lines.get(i), 0, 0, color, false);
                g.pose().popPose();
            }
            return;
        }
        centered(g, text, x + w / 2, y + (h - 8) / 2, w, color, false);
    }

    /** One line centred on {@code cx} in {@code room}: full size if it fits, a little smaller, or shortened. */
    private void centered(GuiGraphics g, String text, int cx, int y, int room, int color, boolean bold) {
        Component full = bold ? Component.literal(text).withStyle(ChatFormatting.BOLD) : Component.literal(text);
        int width = font.width(full);
        if (width <= room) { g.drawString(font, full, cx - width / 2, y, color, false); return; }
        float scale = Math.max(.6F, room / (float) width);
        String shown = width * scale <= room ? text : ellipsis(text, (int) (room / scale) - (bold ? 6 : 0));
        Component line = bold ? Component.literal(shown).withStyle(ChatFormatting.BOLD) : Component.literal(shown);
        g.pose().pushPose();
        g.pose().translate(cx - font.width(line) * scale / 2, y + 1, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, line, 0, 0, color, false);
        g.pose().popPose();
    }

    /**
     * {@code text} wrapped into the box at the largest of a few sizes that fits it all; at the smallest, a last line
     * that is cut ends in "…". Returns true when it was cut (the caller shows the whole text on hover).
     */
    private boolean block(GuiGraphics g, String text, int x, int y, int w, int h, int color) {
        float[] scales = {1F, .85F, .75F, small()};
        for (float scale : scales) {
            List<FormattedCharSequence> lines = font.split(Component.literal(text), (int) (w / scale));
            boolean last = scale == scales[scales.length - 1];
            if (lines.size() * 10 * scale > h && !last) continue;
            int max = Math.max(1, (int) (h / (10 * scale)));
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(scale, scale, 1);
            for (int i = 0; i < Math.min(max, lines.size()); i++) {
                if (i == max - 1 && lines.size() > max)
                    g.drawString(font, font.plainSubstrByWidth(plain(lines.get(i)), (int) (w / scale) - font.width("…")) + "…", 0, i * 10, color, false);
                else g.drawString(font, lines.get(i), 0, i * 10, color, false);
            }
            g.pose().popPose();
            return lines.size() > max;
        }
        return false;
    }

    private static String plain(FormattedCharSequence line) {
        StringBuilder out = new StringBuilder();
        line.accept((index, style, code) -> { out.appendCodePoint(code); return true; });
        return out.toString();
    }

    /** One short reason a skill can't be learned yet, for its button; the hover says it in full. */
    private String blocker(SkillCatalog.Node n, boolean awake, int level, Set<String> learned, boolean capstoneTaken) {
        if (!awake) return "NOT AWAKE";
        if (!SkillCatalog.classChosen(n.power(), learned)) return "CLASS FIRST";
        if (!opens(n, level)) return "LEVEL " + n.opensAt();
        if (SkillCatalog.locked(n, learned)) return "OTHER ONE CHOSEN";
        if (!SkillCatalog.reached(n, learned)) return SkillCatalog.compass(n.power()) ? "NOT REACHED YET" : "LEARN ITS PARENT";
        if (n.capstone() && shownSet != null) return "NOT FOR SETS";
        if (n.capstone() && capstoneTaken) return switch (SkillCatalog.capstones(level)) { case 1 -> "ONE CAPSTONE"; case 2 -> "TWO CAPSTONES"; default -> "THREE CAPSTONES"; };
        return "NEEDS " + n.cost() + (n.cost() == 1 ? " POINT" : " POINTS");
    }

    /**
     * The card down the right for the selected skill or class: its icon, name, role and kind; its facts as rows (a
     * label on the left, the value on the right); its whole description, smaller if it must be, with the rest on hover;
     * and its buttons at the foot (Learn, or Choose/Switch for a class, over Respec).
     */
    private void detailCard(GuiGraphics g, SkillCatalog.Node n, int x, int y, int w, int h, int mouseX, int mouseY, boolean awake,
                            Set<String> learned, int level, int points, boolean capstoneTaken, SkillCatalog.Node chosen) {
        panel(g, x, y, w, h);
        g.renderOutline(x, y, w, h, theme.line());
        String path = n.power();
        int pad = 5, ix = x + pad, iw = w - 2 * pad;
        if (!revealed(n, awake, level, learned)) { lockedCard(g, n, x, y, w, h, mouseX, mouseY, awake, level, learned); return; }
        AbilityIcons.draw(g, path, n.id(), ix, y + pad, 16);
        boolean has = n.innate() || learned.contains(n.id());
        String role = n.style() ? n.role() : n.active() ? roleOf(n.role(), n.description()) : "";
        String kind = n.style() ? "Class" : n.innate() ? "Passive" : n.signature() && n.capstone() ? "Signature capstone"
                : n.capstone() ? "Capstone" : n.signature() ? "Signature" : n.evolution() ? "Evolution" : n.active() ? "Active skill" : "Passive skill";
        if (fitted(g, n.name(), ix + 20, y + pad, iw - 20, theme.text(), true)
                && mouseX >= ix + 20 && mouseX < ix + iw && mouseY >= y + pad && mouseY < y + pad + 10) hover = Component.literal(n.name());
        int px = ix + 20, py = y + pad + 11;
        if (!role.isEmpty()) px += pill(g, px, py, roleLabel(role), roleColor(role)) + 4;
        g.drawString(font, ellipsis(kind, ix + iw - px), px, py + 1, theme.muted(), false);

        // Its facts, one to a row.
        List<String[]> rows = new ArrayList<>();
        if (n.style()) {
            rows.add(new String[] {"Cost", "Free"});
            rows.add(new String[] {"Opens", "Level " + n.opensAt()});
            if (!superOpen()) rows.add(new String[] {"Super", MYSTERY + " · Level " + SuperMeter.UNLOCK});
            else {
                rows.add(new String[] {"Super", n.name()});
                rows.add(new String[] {"Cast with", superKey()});
            }
            if (n == chosen && superOpen()) {
                rows.add(new String[] {"Meter", meterFill()});
                rows.add(new String[] {"Super Level", roman(ClientSuper.rank()) + " of " + roman(SuperMeter.TOP)});
                rows.add(new String[] {"Next", superNext().isEmpty() ? "the top" : superNext()});
            }
        } else {
            rows.add(new String[] {"Branch", SkillCatalog.branchName(path, n.branch())});
            rows.add(new String[] {"Cost", n.innate() ? "Free" : n.cost() + (n.cost() == 1 ? " point" : " points")});
            rows.add(new String[] {"Opens", "Level " + n.opensAt()});
            if (!n.prerequisite().isEmpty() && !n.innate())
                rows.add(new String[] {SkillCatalog.compass(path) ? "Needs" : "After", SkillCatalog.find(path, n.prerequisite()).map(SkillCatalog.Node::name).orElse("its parent")});
            if (n.evolution()) rows.add(new String[] {"Or", SkillCatalog.find(path, n.rival()).filter(o -> revealed(o, awake, level, learned)).map(SkillCatalog.Node::name).orElse(MYSTERY)});
            if (n.active() && !n.innate()) {
                rows.add(new String[] {"Stamina", String.valueOf(n.energy())});
                rows.add(new String[] {"Cooldown", seconds(n.cooldown())});
                int nodeRank = learned.contains(n.id()) ? rankOf(n.id()) : 0;
                if (nodeRank > 0) rows.add(new String[] {"Rank", rankShort(nodeRank, usesOf(n.id()))});
            }
        }
        int ry = y + pad + 26;
        for (String[] row : rows) {
            g.drawString(font, row[0], ix, ry, theme.muted(), false);
            int labelW = font.width(row[0]) + 6;
            boolean cut = right(g, row[1], ix + iw, ry, iw - labelW);
            if (cut && mouseX >= ix && mouseX < ix + iw && mouseY >= ry - 1 && mouseY < ry + 9) hover = Component.literal(row[1]);
            ry += 10;
        }
        g.fill(ix, ry + 1, ix + iw, ry + 2, theme.line());

        // The buttons at the foot, the description between.
        boolean anySkill = learned.stream().anyMatch(id -> SkillCatalog.find(path, id).filter(s -> !s.style()).isPresent());
        int learnH = 16, respecH = 13, by = y + h - pad - learnH - (anySkill ? respecH + 3 : 0);
        StringBuilder about = new StringBuilder();
        if (n.style()) about.append(PERKS[Math.max(0, SkillCatalog.ROLES.indexOf(n.role()))]).append(' ');
        // A Super stays a mystery until it opens, as every locked ability does; the class's perk works from Level 1.
        if (n.style() && !superOpen()) about.append("Its Super unlocks at ").append(shownSet != null ? "Set" : "Power")
                .append(" Level ").append(SuperMeter.UNLOCK)
                .append(": what it is stays hidden until then. It then grows through five Super Levels as you climb to 20 and cast it.");
        else about.append(n.description());
        // Its rank rewards: what using it earns (passives that left the tree, December 2026).
        if (n.active() && !n.style()) {
            String perks = SkillCatalog.perkText(path, n.id(), learned.contains(n.id()) ? rankOf(n.id()) : 0);
            if (!perks.isEmpty()) about.append(' ').append(perks);
        }
        if (n.style() && superOpen()) about.append(" Super Levels: each needs a Power Level (15 to 20) and casts of this Super, and adds damage, healing, guard and meter speed.");
        if (n.signature()) about.append(" ★ ").append(SIGNATURE_MEANS);
        if (n.capstone()) about.append(" ✦ ").append(capstoneMeans(n));
        if (n.evolution()) about.append(" ").append(EVOLUTION_MEANS);
        int dy = ry + 6, dh = by - 4 - dy;
        if (dh >= 8 && block(g, about.toString(), ix, dy, iw, dh, theme.text())
                && mouseX >= ix && mouseX < ix + iw && mouseY >= dy && mouseY < dy + dh) hover = Component.literal(about.toString());

        if (n.style()) {
            boolean mine = n == chosen;
            boolean open = awake && opens(n, level);
            Component label = mine ? Component.literal("YOUR CLASS ✔") : !awake ? Component.literal("NOT AWAKE")
                    : !open ? Component.literal("LEVEL " + n.opensAt())
                    : Component.literal(chosen == null ? "CHOOSE · FREE" : "SWITCH · FREE");
            boolean enabled = !mine && open && !pending;
            button(g, ix, by, iw, learnH, label.copy().withStyle(ChatFormatting.BOLD), enabled, mine || enabled, mouseX, mouseY, () -> buy(n.id()));
            if (!mine && chosen != null && mouseX >= ix && mouseX < ix + iw && mouseY >= by && mouseY < by + learnH)
                hover = Component.literal("Switch needs ten seconds out of combat. Your Super meter carries over.");
        } else if (has) {
            button(g, ix, by, iw, learnH, Component.literal(n.innate() ? "INNATE" : "LEARNED ✔").withStyle(ChatFormatting.BOLD), false, true, mouseX, mouseY, () -> { });
        } else {
            boolean canLearn = canLearn(n, awake, false, level, learned, points, capstoneTaken);
            // The full label where it fits; in a narrow card "POINTS" is dropped.
            Component full = Component.literal("LEARN · " + n.cost() + (n.cost() == 1 ? " POINT" : " POINTS")).withStyle(ChatFormatting.BOLD);
            Component label = !canLearn ? Component.literal(blocker(n, awake, level, learned, capstoneTaken)).withStyle(ChatFormatting.BOLD)
                    : font.width(full) + 8 <= iw ? full : Component.literal("LEARN · " + n.cost()).withStyle(ChatFormatting.BOLD);
            button(g, ix, by, iw, learnH, label, canLearn && !pending, canLearn, mouseX, mouseY, () -> buy(n.id()));
            if (!canLearn && mouseX >= ix && mouseX < ix + iw && mouseY >= by && mouseY < by + learnH) hover = Component.literal(
                    !awake ? "Your power hasn't woken yet."
                            : !SkillCatalog.classChosen(path, learned) ? "Choose a class first: one of the three at the top of Build. It's free, and you can switch later."
                            : !opens(n, level) ? "Reach Level " + n.opensAt() + "."
                            : SkillCatalog.locked(n, learned) ? "You chose the other version of this move. RESPEC to choose again."
                            : !SkillCatalog.reached(n, learned) ? SkillCatalog.waitsFor(n, learned)
                            : n.capstone() && shownSet != null ? "A copied set never takes a capstone: its tree has "
                            + com.jayptucker.heroesevolved.mimicry.MimicSets.MOST_POINTS + " points at most."
                            : n.capstone() && capstoneTaken ? (SkillCatalog.capstones(level) > 2 ? "You hold three capstones, the most there are."
                            : SkillCatalog.capstones(level) > 1 ? com.jayptucker.heroesevolved.newpower.NewPowers.is(path) ? "You hold two capstones. Level 30 opens a third." : "You hold two capstones, an Evolved build's most."
                            : "You already chose a capstone: a build holds one until your power Evolves (Level 20), which opens a second.")
                            : "Needs " + n.cost() + " points; you have " + points + ".");
        }
        if (anySkill) {
            int rby = by + learnH + 3;
            button(g, ix, rby, iw, respecH, Component.literal("RESPEC"), !pending, false, mouseX, mouseY,
                    () -> { pending = true; MimicMemoryPayload.Slot viewed = viewedSet();
                        PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.RESPEC, "", AbilitySlot.PRIMARY,
                                viewed == null ? "" : viewed.power())); });
            if (mouseX >= ix && mouseX < ix + iw && mouseY >= rby && mouseY < rby + respecH)
                hover = Component.literal("Refund every skill point. Your class stays. Needs ten seconds out of combat.");
        }
    }

    /**
     * Whether a skill or class shows what it is. A learned one always does; otherwise it opens at its Level once the
     * power is awake, and a skill also needs a class chosen first (an innate skill needs none: nothing is chosen for it).
     * The same rules the server buys by ({@link #opens}, {@link SkillCatalog#classChosen}); until then it is a mystery.
     */
    private static boolean revealed(SkillCatalog.Node n, boolean awake, int level, Set<String> learned) {
        if (learned.contains(n.id())) return true;
        return awake && opens(n, level) && (n.style() || n.innate() || SkillCatalog.classChosen(n.power(), learned));
    }

    /** Whether Power Level {@code level} has reached the Level a skill or class opens at (the server's own question). */
    private static boolean opens(SkillCatalog.Node n, int level) { return n.opens(level); }

    /** The one thing a locked skill or class says: what opens it. */
    private static String unlocks(SkillCatalog.Node n, boolean awake, int level, Set<String> learned) {
        if (!awake) return "Opens once your power wakes";
        if (!opens(n, level)) return unlocksAt(n.opensAt());
        return "Needs a class: choose one at the top of Build";
    }

    /**
     * The card for a locked skill or class: the padlock, "???", and only what opens it. No cost, numbers, role or words
     * about what it does; its button is shut.
     */
    private void lockedCard(GuiGraphics g, SkillCatalog.Node n, int x, int y, int w, int h, int mouseX, int mouseY,
                            boolean awake, int level, Set<String> learned) {
        int pad = 5, ix = x + pad, iw = w - 2 * pad;
        AbilityIcons.locked(g, ix, y + pad, 16);
        fitted(g, MYSTERY, ix + 20, y + pad, iw - 20, theme.dim(), true);
        int px = ix + 20, py = y + pad + 11;
        if (n.style()) px += pill(g, px, py, roleLabel(n.role()), roleColor(n.role())) + 4;
        else px += pill(g, px, py, "LOCKED", theme.dim()) + 4;
        g.drawString(font, ellipsis(n.style() ? "Class" : n.innate() ? "Passive" : "Skill", ix + iw - px), px, py + 1, theme.muted(), false);
        List<String[]> rows = new ArrayList<>();
        if (!n.style()) rows.add(new String[] {"Branch", SkillCatalog.branchName(n.power(), n.branch())});
        rows.add(new String[] {"Opens", "Level " + n.opensAt()});
        if (!n.style() && !n.innate() && opens(n, level) && !SkillCatalog.classChosen(n.power(), learned)) rows.add(new String[] {"Needs", "A class"});
        int ry = y + pad + 26;
        for (String[] row : rows) {
            g.drawString(font, row[0], ix, ry, theme.muted(), false);
            right(g, row[1], ix + iw, ry, iw - font.width(row[0]) - 6);
            ry += 10;
        }
        g.fill(ix, ry + 1, ix + iw, ry + 2, theme.line());
        int learnH = 16, by = y + h - pad - learnH;
        String why = unlocks(n, awake, level, learned) + ". What it is stays hidden until then.";
        int dy = ry + 6, dh = by - 4 - dy;
        if (dh >= 8) block(g, why, ix, dy, iw, dh, theme.dim());
        String label = !awake ? "NOT AWAKE" : !opens(n, level) ? "LOCKED · LEVEL " + n.opensAt() : "CLASS FIRST";
        Component full = Component.literal(label).withStyle(ChatFormatting.BOLD);
        button(g, ix, by, iw, learnH, font.width(full) + 8 <= iw ? full : Component.literal("LOCKED").withStyle(ChatFormatting.BOLD),
                false, false, mouseX, mouseY, () -> { });
        if (mouseX >= ix && mouseX < ix + iw && mouseY >= by && mouseY < by + learnH) hover = Component.literal(unlocks(n, awake, level, learned) + ".");
    }

    /** The badges on a hex, which keep these colours in every power's theme. */
    private static final int CAPSTONE = 0xFFF2D27A, SIGNATURE = 0xFFC77DFF;
    private static final String CAPSTONE_MEANS = "Capstone: the end of a branch. A build holds one, and a second once your power Evolves (Level 20).",
            SIGNATURE_MEANS = "Signature: this power's showpiece move.",
            EVOLUTION_MEANS = "An evolution changes a move you already have. A build takes one of its two versions, until a respec.";
    private static String capstoneMeans(SkillCatalog.Node n) {
        return com.jayptucker.heroesevolved.newpower.NewPowers.is(n.power()) ? "Capstone: the end of a branch. A build holds one, a second once your power Evolves (Level 20) and a third at Level 30."
                : CAPSTONE_MEANS;
    }

    /** A hex's hover text: its name, then what each badge on it means. */
    private static Component badged(SkillCatalog.Node n) {
        var text = Component.literal(n.name());
        if (n.signature()) text.append(Component.literal("\n★ " + SIGNATURE_MEANS).withColor(SIGNATURE));
        if (n.capstone()) text.append(Component.literal("\n✦ " + capstoneMeans(n)).withColor(CAPSTONE));
        if (n.evolution()) text.append(Component.literal("\n" + EVOLUTION_MEANS).withColor(0xFFAAAAAA));
        return text;
    }

    /** The smallest letters the menu writes. */
    private static float small() { return CompassTree.letterSizes().getLast(); }

    /** A skill's name under its hex: its lines and the size they are drawn at. */
    private record Label(List<String> lines, float scale) {}

    /**
     * Lays {@code name} out in {@code room} screen pixels on at most {@code maxLines} lines, breaking only between
     * words. A name that cannot fit ends in "…", and then at a word.
     */
    private Label label(String name, int room, int maxLines, float scale) {
        String[] words = name.trim().split(" +");
        int fit = (int) (room / scale);
        List<String> lines = new ArrayList<>(byWords(words, fit, true));
        if (lines.size() > maxLines) {
            String rest = String.join(" ", lines.subList(maxLines - 1, lines.size()));
            lines = new ArrayList<>(lines.subList(0, maxLines - 1));
            lines.add(ellipsis(rest, fit));
        }
        return new Label(lines, scale);
    }

    /**
     * {@code words} filled greedily into lines of {@code room} pixels. A word wider than the room gives null, or,
     * when {@code shorten}, a line of its own ending in "…".
     */
    private List<String> byWords(String[] words, int room, boolean shorten) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : words) {
            if (font.width(word) > room) {
                if (!shorten) return null;
                if (!line.isEmpty()) lines.add(line);
                lines.add(ellipsis(word, room));
                line = "";
                continue;
            }
            String joined = line.isEmpty() ? word : line + " " + word;
            if (font.width(joined) <= room) line = joined;
            else { lines.add(line); line = word; }
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    /** A neutral hex sprite (learned, selected) drawn in the power's own colour. */
    private void inked(GuiGraphics g, ResourceLocation sprite, int x, int y) {
        int ink = theme.ink();
        g.setColor(((ink >> 16) & 255) / 255F, ((ink >> 8) & 255) / 255F, (ink & 255) / 255F, 1F);
        g.blitSprite(sprite, x, y, HEX_W, HEX_H);
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static boolean canLearn(SkillCatalog.Node n, boolean awake, boolean has, int level, Set<String> learned, int points, boolean capstoneTaken) {
        return awake && !has && SkillCatalog.classChosen(n.power(), learned)
                && opens(n, level) && SkillCatalog.reached(n, learned) && !SkillCatalog.locked(n, learned)
                && points >= n.cost() && !(n.capstone() && capstoneTaken);
    }

    /**
     * Where each node sits in its branch: {lane, depth}. Depth is the distance from the branch root; every
     * leaf path gets its own lane, left to right in catalog order, and a parent sits centred over its children.
     */
    private static Map<String, double[]> treePlaces(String power) {
        Map<String, double[]> places = new HashMap<>();
        for (int branch = 0; branch < 3; branch++) {
            final int b = branch;
            List<SkillCatalog.Node> nodes = SkillCatalog.nodes(power).stream().filter(n -> n.branch() == b).toList();
            int[] nextLane = {0};
            for (SkillCatalog.Node root : nodes) if (root.prerequisite().isEmpty()) place(root, nodes, 0, nextLane, places);
        }
        return places;
    }

    private static double place(SkillCatalog.Node node, List<SkillCatalog.Node> nodes, int depth, int[] nextLane, Map<String, double[]> places) {
        List<SkillCatalog.Node> children = nodes.stream().filter(n -> n.prerequisite().equals(node.id())).toList();
        double lane;
        if (children.isEmpty()) lane = nextLane[0]++;
        else {
            double sum = 0;
            for (SkillCatalog.Node child : children) sum += place(child, nodes, depth + 1, nextLane, places);
            lane = sum / children.size();
        }
        places.put(node.id(), new double[] {lane, depth});
        return lane;
    }

    // ---- Class

    private static final String[] PERKS = {
            "Always on: your attacks deal 10% more damage.",
            "Always on: you take 12% less damage.",
            "Always on: friends within 12 blocks regenerate, and so do you while one is near."};

    // ------------------------------------------------------------------

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Tab.LOADOUT) { scroll -= (int) Math.signum(scrollY); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Tab and Shift+Tab move between the pages.
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
            Tab[] order = {Tab.LOADOUT, Tab.BUILD};
            int i = java.util.Arrays.asList(order).indexOf(page);
            page(order[Math.floorMod(i + (hasShiftDown() ? -1 : 1), order.length)]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
