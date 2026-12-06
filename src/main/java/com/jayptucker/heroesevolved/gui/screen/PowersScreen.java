package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.gui.AbilityIcons;
import com.jayptucker.heroesevolved.gui.PowerUiColors;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.WheelLoadout;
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
 * The hero menu's power pages. <b>Loadout</b> lists everything you can cast (your five core abilities, your
 * class ability and the skills you've learned), each tagged Offense, Defense, Support or Utility, beside your
 * eight ability keys: pick an ability, then a key. <b>Skill Tree</b> draws the three branches as trees with a
 * card for the selected skill. <b>Class</b> is where you choose how you play: an Offense, Defense or Support
 * ability, each with a perk that is always on.
 */
public final class PowersScreen extends HeroScreen {
    private static final ResourceLocation HEX_OPEN = hex("open"), HEX_LOCKED = hex("locked"), HEX_LEARNED = hex("learned"),
            HEX_SELECTED = hex("selected");
    private static final int HEX_W = 26, HEX_H = 30, ROW = 24;
    private static final String[] DIRECTIONS = {"Top", "Top right", "Right", "Bottom right",
            "Bottom", "Bottom left", "Left", "Top left"};

    private Tab page = Tab.LOADOUT;
    private String selectedAction = Loadout.base(AbilitySlot.PRIMARY), selectedNode = "";
    private boolean editingWheel;
    private int scroll;
    private boolean pending;
    private SkillTreeStatePayload seenState;
    private Component hover;

    public PowersScreen() { this(null); }

    /** Opened from the inventory's eclipse button; closing returns there. */
    public PowersScreen(Screen parent) { super(Component.translatable("screen.heroesevolved.powers"), parent); }

    private static ResourceLocation hex(String name) { return ResourceLocation.fromNamespaceAndPath("heroesevolved", "hex/" + name); }

    @Override protected Tab tab() { return page; }

    /** Shows one of this screen's pages: Loadout, Skill Tree or Class. */
    public PowersScreen page(Tab tab) {
        if (tab == Tab.LOADOUT || tab == Tab.TREE || tab == Tab.CLASS) { page = tab; scroll = 0; }
        return this;
    }

    /** Selects an ability, skill, or Loadout view as a click would. Used by the UI preview. */
    public void select(String key) {
        if (key.equals("wheel")) { page = Tab.LOADOUT; editingWheel = true; return; }
        if (key.startsWith("core:")) { page = Tab.LOADOUT; selectedAction = Loadout.BASE + key.substring(5); return; }
        if (key.equals("power")) { page = Tab.LOADOUT; return; }
        AbilitySnapshot power = power();
        var node = power == null ? null : SkillCatalog.find(power.abilityId().getPath(), key).orElse(null);
        if (node != null && node.style()) page = Tab.CLASS;
        else { page = Tab.TREE; selectedNode = key; }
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
        PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.BUY, nodeId, AbilitySlot.PRIMARY));
    }

    private void bind(int key, String actionKey) {
        if (minecraft.getConnection() != null) PacketDistributor.sendToServer(new BindKeyPayload(key, actionKey));
    }

    private void bindWheel(String power, int slot, String actionKey) {
        if (minecraft.getConnection() != null)
            PacketDistributor.sendToServer(new BindWheelPayload(power, slot, actionKey));
    }

    // ------------------------------------------------------------------
    // What the player has
    // ------------------------------------------------------------------

    /** One castable ability, as the Loadout page shows it. */
    private record Ability(String actionKey, Component name, Component description, String role, String kind,
                           boolean unlocked, int unlockLevel, int energy, int cooldown, String rank, String id) {
        /** "18 stamina", "20 + 12/s stamina", "free". */
        String stamina() { return com.jayptucker.heroesevolved.ability.PowerBalance.describe(id, energy); }
    }

    private static boolean awake() { AbilitySnapshot p = power(); return p != null && p.unlocked(); }

    private static Set<String> learned() {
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
            Component description = Component.translatable(nameKey + ".desc");
            list.add(new Ability(key, Component.translatable(nameKey), description,
                    roleOf("", description.getString()), "Core ability", entry != null ? entry.unlocked() : awake && power.level() >= action.definition().unlockLevel(),
                    entry != null ? entry.unlockLevel() : PowerLevels.levelForTier(action.definition().unlockLevel()),
                    entry != null ? entry.energy() : action.energyCost(Math.max(1, power.level())),
                    entry != null ? entry.cooldownTicks() : action.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), id));
        }
        // Gifts: every holder has them without learning them (an elemental coat, conjured armour).
        for (AbilityAction gift : com.jayptucker.heroesevolved.conjure.ConjureActions.of(power.abilityId())) {
            String key = gift.definition().id().getPath();
            LoadoutPayload.Entry entry = ClientLoadout.entry(key);
            String nameKey = gift.definition().displayNameKey();
            Component description = Component.translatable(nameKey + ".desc");
            list.add(new Ability(key, Component.translatable(nameKey), description, roleOf("", description.getString()), "Gift (always yours)",
                    entry != null ? entry.unlocked() : awake && power.level() >= gift.definition().unlockLevel(),
                    entry != null ? entry.unlockLevel() : PowerLevels.levelForTier(gift.definition().unlockLevel()),
                    entry != null ? entry.energy() : gift.energyCost(Math.max(1, power.level())),
                    entry != null ? entry.cooldownTicks() : gift.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), key));
        }
        Set<String> learned = learned();
        List<SkillCatalog.Node> nodes = new ArrayList<>(SkillCatalog.styles(path));
        nodes.addAll(SkillCatalog.nodes(path));
        for (SkillCatalog.Node node : nodes) {
            if (!node.active() || node.innate() || !learned.contains(node.id())) continue;
            LoadoutPayload.Entry entry = ClientLoadout.entry(node.id());
            list.add(new Ability(node.id(), Component.literal(node.name()), Component.literal(node.description()),
                    roleOf(node.role(), node.description()), node.style() ? "Class ability" : node.signature() ? "Signature skill" : "Learned skill",
                    awake, PowerLevels.levelForTier(node.level()), entry != null ? entry.energy() : node.energy(),
                    entry != null ? entry.cooldownTicks() : node.cooldown(), entry == null ? "" : rank(entry), node.id()));
        }
        return list;
    }

    private static String rank(LoadoutPayload.Entry entry) {
        String[] names = {"I", "II", "III"};
        String rank = names[Math.clamp(entry.rank(), 1, 3) - 1];
        int next = entry.rank() == 1 ? AbilityRanks.RANK_TWO : entry.rank() == 2 ? AbilityRanks.RANK_THREE : 0;
        return next > 0 ? "Rank " + rank + " (" + entry.uses() + "/" + next + ")" : "Rank " + rank;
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
            case TREE -> renderTree(g, mouseX, mouseY);
            case CLASS -> renderClass(g, mouseX, mouseY);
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
            g.fill(x, y, x + 2, y + ROW - 2, roleColor(a.role));
            AbilityIcons.draw(g, powerPath, a.id, x + 5, y + 3, 16);
            if (!a.unlocked) g.fill(x + 5, y + 3, x + 21, y + 19, 0x99201A16);
            int textX = x + 25, keyIndex = ClientLoadout.keyOf(a.actionKey);
            String keyText = keyIndex > 0 ? key(keyIndex) : "—";
            int keyW = Math.max(16, font.width(keyText) + 6);
            int nameRoom = listW - 25 - keyW - 8;
            if (fitted(g, a.name.getString(), textX, y + 3, nameRoom, a.unlocked ? theme.text() : theme.dim(), false) && over) hover = a.name;
            String facts = !a.unlocked ? "Unlocks at Level " + a.unlockLevel
                    : a.stamina() + " · " + seconds(a.cooldown);
            int pillW = font.width(roleLabel(a.role)) + 6;
            g.drawString(font, ellipsis(facts, nameRoom - pillW - 4), textX, y + 12, theme.muted(), false);
            pill(g, x + listW - keyW - 6 - pillW, y + 11, roleLabel(a.role), roleColor(a.role));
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
            AbilityIcons.draw(g, powerPath, selected.id, rx + 6, top + 6, 16);
            fitted(g, selected.name.getString(), rx + 26, top + 6, rw - 30, theme.text(), true);
            int px = rx + 26 + pill(g, rx + 26, top + 16, roleLabel(selected.role), roleColor(selected.role)) + 4;
            g.drawString(font, ellipsis(selected.kind, rx + rw - px - 4), px, top + 17, theme.muted(), false);
            String stamina = selected.stamina();
            String facts = (stamina.equals("free") ? "Free" : stamina) + "  ·  " + seconds(selected.cooldown) + " cooldown"
                    + (selected.rank.isEmpty() ? "" : "  ·  " + selected.rank);
            g.drawString(font, ellipsis(facts, rw - 12), rx + 6, top + 30, theme.accent(), false);
            int lines = Math.max(1, (detailBottom - (top + 44) - 12) / 10);
            int after = paragraph(g, selected.description, rx + 6, top + 43, rw - 12, lines, theme.text());
            int keyIndex = ClientLoadout.keyOf(selected.actionKey);
            int wheelPosition = ClientLoadout.wheelPosition(selected.actionKey);
            String binding = keyIndex > 0 ? key(keyIndex) : "";
            if (wheelPosition > 0) binding += (binding.isEmpty() ? "" : " · ") + "Wheel " + DIRECTIONS[wheelPosition - 1].toLowerCase(java.util.Locale.ROOT);
            String status = !selected.unlocked ? "Unlocks at Level " + selected.unlockLevel
                    : binding.isEmpty() ? "No key or wheel slot" : binding;
            g.drawString(font, ellipsis(status, rw - 12), rx + 6, Math.min(after + 2, detailBottom - 11),
                    selected.unlocked ? colors.highlight() : theme.dim(), false);
        }
        int ky = detailBottom + 6;
        Map<String, Ability> byKey = new HashMap<>();
        list.forEach(a -> byKey.put(a.actionKey, a));
        bindingButton(g, rx, ky, 35, 12, "Keys", true, !editingWheel, mouseX, mouseY, colors, () -> editingWheel = false);
        bindingButton(g, rx + 38, ky, 39, 12, "Wheel", true, editingWheel, mouseX, mouseY, colors, () -> editingWheel = true);
        if (editingWheel) renderWheelBindings(g, mouseX, mouseY, rx, ky + 14, rw, powerPath, colors, selected, byKey);
        else renderKeyBindings(g, mouseX, mouseY, rx, ky + 14, rw, powerPath, colors, selected, byKey);
    }

    private static void bindingBox(GuiGraphics g, int x, int y, int w, int h,
                                   boolean selected, boolean over, PowerUiColors.Palette colors) {
        g.fill(x, y, x + w, y + h, over ? colors.hover() : selected ? colors.selected() : colors.surface());
        g.renderOutline(x, y, w, h, over ? colors.highlight() : selected ? colors.accent() : colors.edge());
    }

    private void bindingButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean enabled,
                               boolean selected, int mouseX, int mouseY, PowerUiColors.Palette colors, Runnable click) {
        Hit hit = new Hit(x, y, w, h, click, null);
        bindingBox(g, x, y, w, h, selected, enabled && hit.over(mouseX, mouseY), colors);
        g.drawCenteredString(font, ellipsis(label, w - 4), x + w / 2, y + (h - 8) / 2,
                enabled || selected ? PowerUiColors.TEXT : PowerUiColors.MUTED_TEXT);
        if (enabled) hits.add(hit);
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
                AbilityIcons.draw(g, powerPath, on.id, sx + slotW - 14, sy + 2, 12);
                fitted(g, on.name.getString(), sx + 3, sy + 13, slotW - 6, theme.text(), false);
            } else g.drawString(font, "empty", sx + 3, sy + 13, theme.dim(), false);
            int index = k;
            Ability chosen = selected;
            hits.add(new Hit(sx, sy, slotW, 24, () -> {
                if (chosen == null || !chosen.unlocked) return;
                bind(index, holdsSelected ? "" : chosen.actionKey);
            }, () -> bind(index, "")));
            if (over) hover = (on == null ? Component.literal("Empty") : on.name.copy())
                    .append(Component.literal("\nClick to assign. Right-click to clear."));
        }
    }

    private void renderWheelBindings(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, String powerPath,
                                     PowerUiColors.Palette colors, Ability selected, Map<String, Ability> byKey) {
        String pinned = ClientLoadout.get().quickCast();
        for (int i = 0; i < WheelLoadout.SLOTS; i++) {
            int slot = i + 1;
            double angle = Math.PI * i / 4;
            int sx = x + 18 + 16 * (int) Math.round(Math.sin(angle));
            int sy = y + 16 + 16 * (int) Math.round(-Math.cos(angle));
            String bound = ClientLoadout.onWheel(slot);
            Ability on = byKey.get(bound);
            boolean selectedHere = selected != null && selected.actionKey.equals(bound);
            boolean over = mouseX >= sx && mouseX < sx + 15 && mouseY >= sy && mouseY < sy + 15;
            bindingBox(g, sx, sy, 15, 15, selectedHere, over, colors);
            if (on != null) {
                AbilityIcons.draw(g, powerPath, on.id, sx + 1, sy + 1, 13);
                if (bound.equals(pinned)) g.fill(sx + 11, sy + 11, sx + 14, sy + 14, colors.highlight());
            }
            if (over) hover = Component.literal(DIRECTIONS[i] + " · ")
                    .append(on == null ? Component.literal("Empty") : on.name)
                    .append(Component.literal("\nClick to assign. Right-click to clear."));
            hits.add(new Hit(sx, sy, 15, 15, () -> {
                if (selected != null && selected.unlocked) bindWheel(powerPath, slot, selectedHere ? "" : selected.actionKey);
            }, () -> bindWheel(powerPath, slot, "")));
        }

        int px = x + 55, pw = w - 55;
        var wheelKey = ModKeyMappings.ABILITY_WHEEL;
        String label = wheelKey.isUnbound() ? "Quick cast" : "Tap " + wheelKey.getTranslatedKeyMessage().getString();
        int textW = Math.max(1, pw - 18);
        boolean canPin = selected != null && ClientLoadout.wheelPosition(selected.actionKey) > 0;
        Ability target = byKey.get(pinned);
        bindingButton(g, px, y, pw, 15, label, canPin, target != null, mouseX, mouseY, colors,
                () -> bindWheel(powerPath, WheelLoadout.TAP, selected.actionKey.equals(pinned) ? "" : selected.actionKey));
        if (mouseX >= px && mouseX < px + pw && mouseY >= y && mouseY < y + 15) {
            hover = Component.literal(canPin ? "Pin the selected wheel ability to a tap. Right-click to clear."
                    : "Select an ability assigned to the wheel to pin it here.");
        }
        if (target != null) hits.add(new Hit(px, y, pw, 15, null, () -> bindWheel(powerPath, WheelLoadout.TAP, "")));
        if (target != null) {
            AbilityIcons.draw(g, powerPath, target.id, px, y + 17, 15);
            fitted(g, target.name.getString(), px + 17, y + 20, textW, theme.text(), false);
            hits.add(new Hit(px, y + 16, pw, 17, () -> selectedAction = target.actionKey,
                    () -> bindWheel(powerPath, WheelLoadout.TAP, "")));
        } else {
            g.drawString(font, ellipsis("Recasts last pick", pw), px, y + 19, theme.muted(), false);
        }
        String hint = canPin ? (selected.actionKey.equals(pinned) ? "Unpin selected" : "Pin selected") : "Pick a favorite";
        g.drawString(font, ellipsis(hint, pw), px, y + 36, theme.muted(), false);
    }

    // ---- Skill tree

    private void renderTree(GuiGraphics g, int mouseX, int mouseY) {
        AbilitySnapshot power = power();
        String path = power.abilityId().getPath();
        boolean awake = power.unlocked();
        Set<String> learned = learned();
        int points = points(), level = ClientLoadout.get().level();
        List<SkillCatalog.Node> nodes = SkillCatalog.nodes(path);
        if (nodes.stream().noneMatch(n -> n.id().equals(selectedNode)) && !nodes.isEmpty()) selectedNode = nodes.getFirst().id();
        boolean capstoneTaken = nodes.stream().anyMatch(n -> n.capstone() && learned.contains(n.id()));
        int x = contentLeft(), top = contentTop(), bottom = contentBottom() - 4;
        int cardW = Mth.clamp((int) (contentWidth() * 0.34F), 140, 210), areaW = contentWidth() - cardW - 8, colW = areaW / 3;
        Map<String, double[]> place = treePlaces(path);
        int depth = (int) place.values().stream().mapToDouble(p -> p[1]).max().orElse(4);
        int lanes = 1;
        for (int b = 0; b < 3; b++) {
            int fb = b;
            lanes = Math.max(lanes, 1 + (int) nodes.stream().filter(n -> n.branch() == fb).mapToDouble(n -> place.get(n.id())[0]).max().orElse(0));
        }
        // The last row's names need room above the Mastery and stamina bars too, so the rows are spaced
        // with a label's height kept free under the deepest hex: two lines where they fit, else one, else none.
        int treeTop = top + 14, treeSpan = bottom - treeTop - HEX_H, rows = Math.max(1, depth);
        int laneGap = Math.min(40, (colW - HEX_W - 4) / Math.max(1, lanes - 1));
        boolean names = laneGap >= 40, twoLines = names && (treeSpan - LABEL_TWO) / rows >= HEX_H + 19;
        names = names && (twoLines || (treeSpan - LABEL_ONE) / rows >= HEX_H + 12);
        int rowGap = Math.max(HEX_H + 2, (treeSpan - (twoLines ? LABEL_TWO : names ? LABEL_ONE : 0)) / rows);
        Map<String, int[]> at = new HashMap<>();
        for (SkillCatalog.Node n : nodes) {
            double[] p = place.get(n.id());
            int colX = x + n.branch() * colW, laneCount = 1 + (int) nodes.stream().filter(o -> o.branch() == n.branch()).mapToDouble(o -> place.get(o.id())[0]).max().orElse(0);
            int span = (laneCount - 1) * laneGap, left = colX + (colW - span - HEX_W) / 2;
            at.put(n.id(), new int[] {left + (int) Math.round(p[0] * laneGap), treeTop + (int) Math.round(p[1] * rowGap)});
        }
        for (int b = 0; b < 3; b++) {
            String name = SkillCatalog.branchName(path, b).toUpperCase();
            String shown = ellipsis(name, colW - 4);
            g.drawString(font, shown, x + b * colW + (colW - font.width(shown)) / 2, top, theme.text());
            if (b > 0) g.fill(x + b * colW, treeTop, x + b * colW + 1, bottom, 0x22FFFFFF);
        }
        for (SkillCatalog.Node n : nodes) {
            if (n.prerequisite().isEmpty() || !at.containsKey(n.prerequisite())) continue;
            int[] c = at.get(n.id()), p = at.get(n.prerequisite());
            boolean lit = n.innate() ? SkillCatalog.satisfied(n.power(), learned, n.prerequisite()) : learned.contains(n.id());
            int color = lit ? theme.wire() : theme.line();
            int px = p[0] + HEX_W / 2, cx = c[0] + HEX_W / 2, mid = (p[1] + HEX_H + c[1]) / 2;
            g.fill(px - 1, p[1] + HEX_H - 2, px + 1, mid + 1, color);
            g.fill(Math.min(px, cx) - 1, mid - 1, Math.max(px, cx) + 1, mid + 1, color);
            g.fill(cx - 1, mid - 1, cx + 1, c[1] + 2, color);
        }
        SkillCatalog.Node selected = null;
        for (SkillCatalog.Node n : nodes) {
            int[] c = at.get(n.id());
            boolean has = n.innate() || learned.contains(n.id());
            boolean canLearn = canLearn(n, awake, has, level, learned, points, capstoneTaken);
            ResourceLocation sprite = has ? HEX_LEARNED : canLearn ? HEX_OPEN : HEX_LOCKED;
            if (has) inked(g, HEX_LEARNED, c[0], c[1]);
            else g.blitSprite(sprite, c[0], c[1], HEX_W, HEX_H);
            AbilityIcons.draw(g, path, n.id(), c[0] + 5, c[1] + 7, 16);
            if (!has && !canLearn) g.fill(c[0] + 4, c[1] + 7, c[0] + 22, c[1] + 23, 0x88201A16);
            if (n.capstone()) g.drawString(font, "✦", c[0] + HEX_W - 7, c[1] - 1, theme.accent(), true);
            if (n.signature()) g.drawString(font, "★", c[0] + HEX_W - 7, c[1] - 1, 0xFFC77DFF, true);
            if (!has && canLearn && (frame / 10) % 2 == 0) inked(g, HEX_SELECTED, c[0], c[1]);
            boolean over = mouseX >= c[0] && mouseX < c[0] + HEX_W && mouseY >= c[1] && mouseY < c[1] + HEX_H;
            if (n.id().equals(selectedNode)) { selected = n; inked(g, HEX_SELECTED, c[0], c[1]); }
            if (over) { inked(g, HEX_SELECTED, c[0], c[1]); hover = Component.literal(n.name()); }
            if (names) {
                // Each name stays between the midpoints to its neighbours on the same row and inside its branch, so
                // names never run into each other. It sits centred under its hex and slides toward the open side
                // when it needs the room. Names break only between words; a word too wide for the room makes the
                // name a little smaller rather than being cut ("Jetstrea / m").
                int centre = c[0] + HEX_W / 2, colX = x + n.branch() * colW;
                int left = colX + 2, right = colX + colW - 2;
                for (SkillCatalog.Node o : nodes) {
                    int[] oc = at.get(o.id());
                    if (o == n || oc[1] != c[1] || o.branch() != n.branch()) continue;
                    int middle = (oc[0] + c[0]) / 2 + HEX_W / 2;
                    if (oc[0] < c[0]) left = Math.max(left, middle + 2);
                    else right = Math.min(right, middle - 2);
                }
                // Centred in its own half first (wrapping onto a second line if it must); sliding only when not.
                int lines = twoLines ? 2 : 1, centred = 2 * Math.min(centre - left, right - centre);
                Label label = fit(n.name(), centred, lines);
                if (label == null) label = fit(n.name(), right - left, lines);
                if (label == null) label = label(n.name(), Math.max(10, right - left), lines);
                int lineH = Math.round(9 * label.scale());
                for (int line = 0; line < label.lines().size(); line++) {
                    String text = label.lines().get(line);
                    int lw = font.width(text);
                    float shown = lw * label.scale();
                    float lx = Mth.clamp(centre - shown / 2F, left, Math.max(left, right - shown));
                    g.pose().pushPose();
                    g.pose().translate(lx, c[1] + HEX_H + 1 + line * lineH, 0);
                    g.pose().scale(label.scale(), label.scale(), 1);
                    // A dark backing, so a tree line running down behind the name never strikes through it.
                    g.fill(-1, -1, lw + 1, 8, 0x99000000);
                    g.drawString(font, text, 0, 0, has ? theme.accent() : canLearn ? theme.text() : theme.dim(), false);
                    g.pose().popPose();
                }
            }
            String id = n.id();
            boolean buyable = canLearn && !has;
            hits.add(new Hit(c[0], c[1], HEX_W, HEX_H, () -> {
                if (id.equals(selectedNode) && buyable) buy(id);
                selectedNode = id;
            }, null));
        }
        if (selected != null) treeCard(g, selected, x + areaW + 8, top, cardW, bottom - top, mouseX, mouseY, awake, learned, level, points, capstoneTaken);
    }

    /** Space kept under the deepest row for one or two lines of names. */
    private static final int LABEL_ONE = 9, LABEL_TWO = 16;
    private static final float[] LABEL_SCALES = {0.75F, 0.7F, 0.65F, 0.6F};

    /** A skill's name under its hex: its lines and the size they are drawn at. */
    private record Label(List<String> lines, float scale) {}

    /**
     * Lays {@code name} out in {@code room} screen pixels on at most {@code maxLines} lines, breaking only between
     * words: at the usual size if every word fits, otherwise a little smaller. Only a name that cannot fit even at
     * the smallest size ends in "…", and then at a word.
     */
    private Label label(String name, int room, int maxLines) {
        Label whole = fit(name, room, maxLines);
        if (whole != null) return whole;
        String[] words = name.trim().split(" +");
        float scale = LABEL_SCALES[LABEL_SCALES.length - 1];
        int fit = (int) (room / scale);
        List<String> lines = new ArrayList<>(byWords(words, fit, true));
        if (lines.size() > maxLines) {
            String rest = String.join(" ", lines.subList(maxLines - 1, lines.size()));
            lines = new ArrayList<>(lines.subList(0, maxLines - 1));
            lines.add(ellipsis(rest, fit));
        }
        return new Label(lines, scale);
    }

    /** {@code name} in whole words at the largest size that fits {@code room} on {@code maxLines}, or null. */
    private Label fit(String name, int room, int maxLines) {
        String[] words = name.trim().split(" +");
        for (float scale : LABEL_SCALES) {
            List<String> lines = byWords(words, (int) (room / scale), false);
            if (lines != null && lines.size() <= maxLines) return new Label(lines, scale);
        }
        return null;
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
        return awake && !has && level >= PowerLevels.levelForTier(n.level()) && SkillCatalog.satisfied(n.power(), learned, n.prerequisite())
                && points >= n.cost() && !(n.capstone() && capstoneTaken);
    }

    private void treeCard(GuiGraphics g, SkillCatalog.Node n, int x, int y, int w, int h, int mouseX, int mouseY, boolean awake,
                          Set<String> learned, int level, int points, boolean capstoneTaken) {
        panel(g, x, y, w, h);
        String path = n.power();
        boolean has = n.innate() || learned.contains(n.id()), canLearn = canLearn(n, awake, has, level, learned, points, capstoneTaken);
        AbilityIcons.draw(g, n.power(), n.id(), x + 6, y + 6, 16);
        int after = paragraph(g, Component.literal(n.name()).withStyle(ChatFormatting.BOLD), x + 26, y + 6, w - 32, 2, theme.text());
        String kind = n.innate() ? "Passive" : n.capstone() ? "Capstone (one per build)" : n.signature() ? "Signature ability" : n.active() ? "Active skill" : "Passive skill";
        int py = Math.max(after, y + 16);
        if (n.active()) {
            String role = roleOf(n.role(), n.description());
            int pw = pill(g, x + 26, py, roleLabel(role), roleColor(role));
            g.drawString(font, ellipsis(kind, w - 36 - pw), x + 30 + pw, py + 1, theme.muted(), false);
        } else g.drawString(font, kind, x + 26, py + 1, theme.muted(), false);
        int cy = py + 14;
        String facts = n.innate() ? SkillCatalog.branchName(path, n.branch()) + "  ·  Free"
                : SkillCatalog.branchName(path, n.branch()) + "  ·  " + n.cost() + (n.cost() == 1 ? " point" : " points")
                + "  ·  Level " + PowerLevels.levelForTier(n.level());
        cy = paragraph(g, Component.literal(facts), x + 6, cy, w - 12, 2, theme.accent());
        if (n.active()) { g.drawString(font, n.energy() + " stamina  ·  " + seconds(n.cooldown()) + " cooldown", x + 6, cy, theme.accent(), false); cy += 10; }
        if (!n.prerequisite().isEmpty() && !n.innate()) {
            String parent = SkillCatalog.find(path, n.prerequisite()).map(SkillCatalog.Node::name).orElse("its parent");
            cy = paragraph(g, Component.literal("After " + parent), x + 6, cy, w - 12, 1, SkillCatalog.satisfied(path, learned, n.prerequisite()) ? theme.muted() : RED);
        }
        int buttonsY = y + h - 18, respecY = buttonsY;
        boolean anyLearned = !learned.isEmpty();
        if (anyLearned) buttonsY -= 16;
        var keys = net.minecraft.client.Minecraft.getInstance().options;
        Component status = n.innate() ? Component.literal("Always yours. Double-tap " + keys.keyLeft.getTranslatedKeyMessage().getString()
                        + " or " + keys.keyRight.getTranslatedKeyMessage().getString() + " while flying.").withStyle(ChatFormatting.GREEN)
                : has ? Component.literal(n.active() ? "Learned. Put it on a key on the Loadout page." : "Learned.").withStyle(ChatFormatting.GREEN)
                : canLearn ? Component.literal("Ready to learn.").withStyle(ChatFormatting.AQUA)
                : n.capstone() && capstoneTaken ? Component.literal("You already chose a capstone.").withStyle(ChatFormatting.RED)
                : !awake ? Component.literal("Your power hasn't woken yet.").withStyle(ChatFormatting.RED)
                : level < PowerLevels.levelForTier(n.level()) ? Component.literal("Reach Level " + PowerLevels.levelForTier(n.level()) + ".").withStyle(ChatFormatting.RED)
                : !SkillCatalog.satisfied(path, learned, n.prerequisite()) ? Component.literal("Learn the skill above it first.").withStyle(ChatFormatting.RED)
                : Component.literal("Needs " + n.cost() + " points.").withStyle(ChatFormatting.RED);
        List<FormattedCharSequence> statusLines = font.split(status, w - 12);
        int statusY = buttonsY - 4 - statusLines.size() * 10;
        paragraph(g, Component.literal(n.description()), x + 6, cy + 3, w - 12, Math.max(1, (statusY - cy - 6) / 10), theme.text());
        for (FormattedCharSequence line : statusLines) { g.drawString(font, line, x + 6, statusY, theme.text(), false); statusY += 10; }
        if (!has) button(g, x + 6, buttonsY, w - 12, 14, Component.literal(canLearn ? "LEARN  ·  " + n.cost() + (n.cost() == 1 ? " POINT" : " POINTS") : "LOCKED")
                .withStyle(ChatFormatting.BOLD), canLearn && !pending, canLearn, mouseX, mouseY, () -> buy(n.id()));
        else button(g, x + 6, buttonsY, w - 12, 14, Component.literal(n.innate() ? "INNATE" : "LEARNED"), false, true, mouseX, mouseY, () -> { });
        if (anyLearned) button(g, x + 6, respecY, w - 12, 14, Component.literal(font.width("RESPEC (refund all)") < w - 20 ? "RESPEC (refund all)" : "RESPEC"), !pending, false, mouseX, mouseY,
                () -> { pending = true; PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.RESPEC, "", AbilitySlot.PRIMARY)); });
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

    private void renderClass(GuiGraphics g, int mouseX, int mouseY) {
        AbilitySnapshot power = power();
        String path = power.abilityId().getPath();
        boolean awake = power.unlocked();
        Set<String> learned = learned();
        int level = ClientLoadout.get().level(), points = points();
        List<SkillCatalog.Node> styles = SkillCatalog.styles(path);
        var chosen = styles.stream().filter(n -> learned.contains(n.id())).findFirst().orElse(null);
        int x = contentLeft(), top = contentTop(), bottom = contentBottom() - 4, w = contentWidth();
        g.drawString(font, Component.literal("CHOOSE HOW YOU PLAY").withStyle(ChatFormatting.BOLD), x, top, theme.accent(), false);
        String intro = "Pick one class for your power. Its ability is yours to cast and its perk is always on. "
                + "You can switch later, out of combat, and the points come back.";
        int cardsTop = paragraph(g, Component.literal(intro), x, top + 11, w, 2, theme.muted()) + 4;
        if (styles.isEmpty()) { g.drawString(font, "This power has no classes yet.", x, cardsTop, theme.dim(), false); return; }
        int gap = 6, cardW = (w - gap * 2) / 3, cardH = bottom - cardsTop;
        for (int i = 0; i < styles.size(); i++) {
            SkillCatalog.Node n = styles.get(i);
            int cx = x + i * (cardW + gap), color = roleColor(n.role());
            boolean mine = n == chosen;
            int refund = chosen == null ? 0 : chosen.cost();
            boolean reachable = level >= PowerLevels.levelForTier(n.level());
            boolean affordable = points + refund >= n.cost();
            boolean over = mouseX >= cx && mouseX < cx + cardW && mouseY >= cardsTop && mouseY < cardsTop + cardH;
            g.fill(cx, cardsTop, cx + cardW, cardsTop + cardH, mine ? theme.cardMine() : over ? theme.cardOver() : 0x66000000);
            g.fill(cx, cardsTop, cx + cardW, cardsTop + 14, (color & 0x00FFFFFF) | (mine ? 0xCC000000 : 0x77000000));
            if (mine) g.renderOutline(cx, cardsTop, cardW, cardH, color);
            g.drawCenteredString(font, Component.literal(roleLabel(n.role())).withStyle(ChatFormatting.BOLD), cx + cardW / 2, cardsTop + 3, 0xFFFFFFFF);
            int cy = cardsTop + 18;
            AbilityIcons.draw(g, n.power(), n.id(), cx + 5, cy, 16);
            cy = Math.max(paragraph(g, Component.literal(n.name()).withStyle(ChatFormatting.BOLD), cx + 25, cy + 4, cardW - 30, 2, theme.text()), cy + 18) + 2;
            cy = paragraph(g, Component.literal(PERKS[Math.max(0, SkillCatalog.ROLES.indexOf(n.role()))]), cx + 5, cy, cardW - 10, 3, color) + 3;
            g.drawString(font, ellipsis(n.energy() + " stamina · " + seconds(n.cooldown()), cardW - 10), cx + 5, cy, theme.accent(), false);
            cy += 12;
            int buttonY = cardsTop + cardH - 18;
            int keyIndex = mine ? ClientLoadout.keyOf(n.id()) : 0;
            int statusLines = mine ? 1 : 0;
            int room = (buttonY - 4 - statusLines * 10 - cy) / 10;
            List<FormattedCharSequence> desc = font.split(Component.literal(n.description()), cardW - 10);
            paragraph(g, Component.literal(n.description()), cx + 5, cy, cardW - 10, Math.max(1, room), theme.text());
            if (desc.size() > room && over) hover = Component.literal(n.description());
            if (mine) g.drawString(font, ellipsis(keyIndex > 0 ? "On " + key(keyIndex) :
                            ClientLoadout.wheelPosition(n.id()) > 0 ? "On the ability wheel" : "Assign in Loadout", cardW - 10),
                    cx + 5, buttonY - 12, keyIndex > 0 ? GREEN : theme.accent(), false);
            Component label = mine ? Component.literal("YOUR CLASS ✔")
                    : !awake ? Component.literal("NOT AWAKE")
                    : !reachable ? Component.literal("LEVEL " + PowerLevels.levelForTier(n.level()))
                    : !affordable ? Component.literal("NEEDS " + n.cost() + " POINTS")
                    : Component.literal((chosen == null ? "CHOOSE" : "SWITCH") + "  ·  " + n.cost() + " PTS");
            boolean enabled = !mine && awake && reachable && affordable && !pending;
            button(g, cx + 5, buttonY, cardW - 10, 14, label.copy().withStyle(ChatFormatting.BOLD), enabled, mine || enabled, mouseX, mouseY, () -> buy(n.id()));
        }
    }

    // ------------------------------------------------------------------

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Tab.LOADOUT) { scroll -= (int) Math.signum(scrollY); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Tab and Shift+Tab move between the pages.
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
            Tab[] order = {Tab.LOADOUT, Tab.TREE, Tab.CLASS};
            int i = java.util.Arrays.asList(order).indexOf(page);
            page(order[Math.floorMod(i + (hasShiftDown() ? -1 : 1), order.length)]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
