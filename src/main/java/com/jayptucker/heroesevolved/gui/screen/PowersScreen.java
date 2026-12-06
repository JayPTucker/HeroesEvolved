package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.gui.AbilityIcons;
import com.jayptucker.heroesevolved.gui.PowerUiColors;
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
 * one page: the class eclipse (the Super meter, a class in three of its corners) with the three branches running out of
 * it as rows, and a strip along the bottom for the selected skill or class.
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

    public PowersScreen() { this(null); }

    /** Opened from the inventory's eclipse button; closing returns there. */
    public PowersScreen(Screen parent) { super(Component.translatable("screen.heroesevolved.powers"), parent); }

    private static ResourceLocation hex(String name) { return ResourceLocation.fromNamespaceAndPath("heroesevolved", "hex/" + name); }

    @Override protected Tab tab() { return page; }

    /** Shows one of this screen's pages: Loadout or Build. */
    public PowersScreen page(Tab tab) {
        if (tab == Tab.LOADOUT || tab == Tab.BUILD) { page = tab; scroll = 0; }
        return this;
    }

    /** Selects an ability, skill, or Loadout view as a click would. Used by the UI preview. */
    public void select(String key) {
        if (key.startsWith("core:")) { page = Tab.LOADOUT; selectedAction = Loadout.BASE + key.substring(5); return; }
        if (key.equals("power")) { page = Tab.LOADOUT; return; }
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
        PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.BUY, nodeId, AbilitySlot.PRIMARY));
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
                    entry != null ? entry.cooldownTicks() : action.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), id, false));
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
                    entry != null ? entry.cooldownTicks() : gift.cooldownTicks(Math.max(1, power.level())), entry == null ? "" : rank(entry), key, false));
        }
        Set<String> learned = learned();
        // The class's Super: on the Super key, never keys 1 to 8.
        for (SkillCatalog.Node node : SkillCatalog.styles(path)) {
            if (!learned.contains(node.id())) continue;
            list.add(new Ability(node.id(), Component.literal(node.name()), Component.literal(node.description()), node.role(),
                    ClientSuper.rank() == 0 ? "Super" : "Super · Rank " + roman(ClientSuper.rank()),
                    awake && ClientLoadout.get().level() >= com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK,
                    com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK, 0, 0, "", node.id(), true));
        }
        for (SkillCatalog.Node node : SkillCatalog.nodes(path)) {
            if (!node.active() || node.innate() || !learned.contains(node.id())) continue;
            LoadoutPayload.Entry entry = ClientLoadout.entry(node.id());
            list.add(new Ability(node.id(), Component.literal(node.name()), Component.literal(node.description()),
                    roleOf(node.role(), node.description()), node.signature() ? "Signature skill" : "Learned skill",
                    awake, PowerLevels.levelForTier(node.level()), entry != null ? entry.energy() : node.energy(),
                    entry != null ? entry.cooldownTicks() : node.cooldown(), entry == null ? "" : rank(entry), node.id(), false));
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
            g.fill(x, y, x + 2, y + ROW - 2, roleColor(a.role));
            AbilityIcons.draw(g, powerPath, a.id, x + 5, y + 3, 16);
            if (!a.unlocked) g.fill(x + 5, y + 3, x + 21, y + 19, 0x99201A16);
            int textX = x + 25, keyIndex = a.superKey ? Loadout.SUPER : ClientLoadout.keyOf(a.actionKey);
            String keyText = a.superKey ? superKey() : keyIndex > 0 ? key(keyIndex) : "—";
            int keyW = Math.max(16, font.width(keyText) + 6);
            int nameRoom = listW - 25 - keyW - 8;
            if (fitted(g, a.name.getString(), textX, y + 3, nameRoom, a.unlocked ? theme.text() : theme.dim(), false) && over) hover = a.name;
            String facts = !a.unlocked ? "Unlocks at Level " + a.unlockLevel
                    : a.superKey ? (ClientSuper.full() ? "Super ready" : "Super meter " + (int) ClientSuper.shown() + "%")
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
            String facts = selected.superKey ? "No stamina or cooldown  ·  meter " + (int) ClientSuper.shown() + "%"
                    : (stamina.equals("free") ? "Free" : stamina) + "  ·  " + seconds(selected.cooldown) + " cooldown"
                    + (selected.rank.isEmpty() ? "" : "  ·  " + selected.rank);
            g.drawString(font, ellipsis(facts, rw - 12), rx + 6, top + 30, theme.accent(), false);
            int lines = Math.max(1, (detailBottom - (top + 44) - 12) / 10);
            int after = paragraph(g, selected.description, rx + 6, top + 43, rw - 12, lines, theme.text());
            int keyIndex = ClientLoadout.keyOf(selected.actionKey);
            String binding = keyIndex > 0 ? key(keyIndex) : "";
            String status = !selected.unlocked ? "Unlocks at Level " + selected.unlockLevel
                    : selected.superKey ? "On " + superKey() + ", the Super key: fill its meter, then press it"
                    : binding.isEmpty() ? "Not on a key: click a key below" : binding;
            g.drawString(font, ellipsis(status, rw - 12), rx + 6, Math.min(after + 2, detailBottom - 11),
                    selected.unlocked ? colors.highlight() : theme.dim(), false);
        }
        int ky = detailBottom + 6;
        Map<String, Ability> byKey = new HashMap<>();
        list.forEach(a -> byKey.put(a.actionKey, a));
        g.drawString(font, ellipsis("KEYS  ·  click one to put the selected move on it", rw), rx, ky + 2, theme.muted(), false);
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
                AbilityIcons.draw(g, powerPath, on.id, sx + slotW - 14, sy + 2, 12);
                fitted(g, on.name.getString(), sx + 3, sy + 13, slotW - 6, theme.text(), false);
            } else g.drawString(font, "empty", sx + 3, sy + 13, theme.dim(), false);
            int index = k;
            Ability chosen = selected;
            hits.add(new Hit(sx, sy, slotW, 24, () -> {
                if (chosen == null || !chosen.unlocked || chosen.superKey) return;
                bind(index, holdsSelected ? "" : chosen.actionKey);
            }, () -> bind(index, "")));
            if (over) hover = (on == null ? Component.literal("Empty") : on.name.copy())
                    .append(Component.literal("\nClick to assign. Right-click to clear."));
        }
    }

    // ---- Build: the class eclipse and the three branches

    /** The detail strip along the bottom of the Build page. */
    private static final int STRIP_H = 46;

    /**
     * The Build page: the class eclipse on the left (the Super meter's square, a class in three corners and the power's
     * emblem in the fourth, the chosen class under it), the three branches running out of it to the right as rows
     * (each name beside its hex, "learned of total" at the row's end), and the selected skill or class in a strip
     * along the bottom with its buttons.
     */
    private void renderBuild(GuiGraphics g, int mouseX, int mouseY) {
        AbilitySnapshot power = power();
        String path = power.abilityId().getPath();
        boolean awake = power.unlocked();
        Set<String> learned = learned();
        int points = points(), level = ClientLoadout.get().level();
        List<SkillCatalog.Node> nodes = SkillCatalog.nodes(path), styles = SkillCatalog.styles(path);
        SkillCatalog.Node chosen = styles.stream().filter(n -> learned.contains(n.id())).findFirst().orElse(null);
        if (SkillCatalog.find(path, selectedNode).isEmpty())
            selectedNode = chosen != null ? chosen.id() : !nodes.isEmpty() ? nodes.getFirst().id() : "";
        boolean capstoneTaken = nodes.stream().anyMatch(n -> n.capstone() && learned.contains(n.id()));
        int x = contentLeft(), top = contentTop(), bottom = contentBottom() - 4, w = contentWidth();
        int stripTop = bottom - STRIP_H, mainBottom = stripTop - 5;
        int eclipseW = Mth.clamp((int) (w * .3F), 104, 170);
        int[] ray = renderEclipse(g, mouseX, mouseY, path, styles, chosen, awake, level, x, top, eclipseW, mainBottom);
        renderBranches(g, mouseX, mouseY, path, nodes, learned, awake, level, points, capstoneTaken, x + eclipseW + 10, top, x + w, mainBottom, ray);
        SkillCatalog.find(path, selectedNode).ifPresent(n ->
                detailStrip(g, n, x, stripTop, w, STRIP_H, mouseX, mouseY, awake, learned, level, points, capstoneTaken, chosen));
    }

    /** The Super key as the player has it set, for the menu's words. */
    private static String superKey() {
        KeyMapping mapping = ModKeyMappings.SUPER;
        return mapping.isUnbound() ? "the Super key" : mapping.getTranslatedKeyMessage().getString().toUpperCase();
    }

    private static String roman(int rank) { return rank >= 3 ? "III" : rank == 2 ? "II" : "I"; }

    /**
     * The class eclipse in a column {@code w} wide. Its rim is the Super meter, lit from the chosen class's corner; each
     * class sits in its corner (Offense top right, Defense bottom right, Support bottom left), the power's emblem in the
     * empty top left. Returns where the branches' rays leave it.
     */
    private int[] renderEclipse(GuiGraphics g, int mouseX, int mouseY, String path, List<SkillCatalog.Node> styles,
                                SkillCatalog.Node chosen, boolean awake, int level, int x, int top, int w, int bottom) {
        // The class boxes sit just off the square's corners, so the eclipse keeps its own corners and reads as one.
        int cs = Mth.clamp((w - 40) / 6, 16, 22), gap = 3, out = gap + cs;
        // A third of the panel, as on the title, so the corona has room to show round it.
        int pad = 7, side = Mth.clamp(Math.min(Math.min(w - 2 * out - 6, bottom - top - 2 * out - 2 * pad - 32), w * 2 / 5), 20, 64), half = side / 2;
        int cx = x + w / 2, cy = top + pad + out + half;
        String role = chosen == null ? "" : chosen.role();
        int classColor = chosen == null ? theme.stamina() : roleColor(role);
        boolean full = chosen != null && ClientSuper.full();
        float fill = chosen == null ? 0 : ClientSuper.shown() / 100F, pulse = .5F + .5F * Mth.sin(frame * .25F);

        // The night it hangs in: a dark panel, the title's streamers and corona clipped to it, the moon's face black.
        int skyTop = top, skyBottom = cy + half + out + pad;
        g.fill(x + 1, skyTop, x + w - 1, skyBottom, SuperGauge.SKY);
        g.renderOutline(x + 1, skyTop, w - 2, skyBottom - skyTop, theme.line());
        g.enableScissor(x + 2, skyTop + 1, x + w - 2, skyBottom - 1);
        float time = SuperGauge.time();
        SuperGauge.eclipse(g, cx, cy, side, full ? classColor : theme.stamina(),
                chosen == null ? .5F : full ? .85F + .15F * pulse : .5F + .4F * fill, time);
        g.disableScissor();
        // The chromosphere: the square's edge, lit from the class's corner as the meter fills.
        SuperGauge.rim(g, cx, cy, side, SuperGauge.corner(role), 1, 0x40FFFFFF, 1);
        if (chosen != null) SuperGauge.rim(g, cx, cy, side, SuperGauge.corner(role), full ? 1 : fill,
                SuperGauge.lighten(full ? classColor : theme.stamina(), .45F), 2);
        // The glare: light breaking past the moon's edge at the rim's head, on the class's corner at totality.
        if (chosen != null && (full || fill > 0)) {
            float[] at = SuperGauge.head(cx, cy, side, SuperGauge.corner(role), full ? 0 : fill);
            g.enableScissor(x + 2, skyTop + 1, x + w - 2, skyBottom - 1);
            SuperGauge.glare(g, at[0], at[1], side * .55F, full ? .75F + .25F * pulse : .3F + .5F * fill);
            g.disableScissor();
        }

        // The corners: the power's emblem off the top left, a class off each of the others.
        int[][] corners = {{cx - half, cy - half}, {cx + half, cy - half}, {cx + half, cy + half}, {cx - half, cy + half}};
        int[][] boxes = new int[4][];
        for (int i = 0; i < 4; i++) {
            boolean east = i == 1 || i == 2, south = i == 2 || i == 3;
            boxes[i] = new int[] {east ? corners[i][0] + gap : corners[i][0] - gap - cs, south ? corners[i][1] + gap : corners[i][1] - gap - cs};
        }
        int ex = boxes[0][0], ey = boxes[0][1];
        g.fill(ex, ey, ex + cs, ey + cs, 0xEE0A0B0F);
        g.renderOutline(ex, ey, cs, cs, theme.line());
        g.pose().pushPose();
        g.pose().translate(ex + 2, ey + 2, 0);
        g.pose().scale((cs - 4) / 16F, (cs - 4) / 16F, 1);
        g.renderFakeItem(PowerIcons.emblem(path), 0, 0);
        g.pose().popPose();
        boolean open = awake && styles.stream().allMatch(n -> level >= PowerLevels.levelForTier(n.level()));
        for (SkillCatalog.Node n : styles) {
            int[] c = boxes[SuperGauge.corner(n.role())];
            int bx = c[0], by = c[1], color = roleColor(n.role());
            boolean mine = n == chosen, over = mouseX >= bx && mouseX < bx + cs && mouseY >= by && mouseY < by + cs;
            boolean picked = n.id().equals(selectedNode);
            g.fill(bx, by, bx + cs, by + cs, mine ? (color & 0x00FFFFFF) | 0xCC000000 : over ? 0xEE1C1E24 : 0xEE0A0B0F);
            g.renderOutline(bx, by, cs, cs, mine || over || picked ? color : (color & 0x00FFFFFF) | 0x88000000);
            if (picked) g.renderOutline(bx - 1, by - 1, cs + 2, cs + 2, theme.accent());
            int icon = Math.min(16, cs - 4);
            AbilityIcons.draw(g, path, n.id(), bx + (cs - icon) / 2, by + (cs - icon) / 2, icon);
            if (!open && !mine) g.fill(bx + 1, by + 1, bx + cs - 1, by + cs - 1, 0x99000000);
            String id = n.id();
            hits.add(new Hit(bx, by, cs, cs, () -> selectedNode = id, null));
            if (over) hover = Component.literal(roleLabel(n.role()) + ": " + n.name()).withColor(color)
                    .append(Component.literal("\n" + PERKS[Math.max(0, SkillCatalog.ROLES.indexOf(n.role()))]).withColor(0xFFDDDDDD))
                    .append(Component.literal(mine ? "\nYour class." : "\nClick to see it below.").withColor(0xFFAAAAAA));
        }

        // Totality: the diamond ring flashes on the class's corner.
        if (full) SuperGauge.bead(g, cx, cy, side, SuperGauge.corner(role), pulse, 2);

        // Under it: the class, its Super and how full the meter is.
        int iy = skyBottom + 4, room = w - 4;
        if (chosen != null) {
            g.drawCenteredString(font, Component.literal(roleLabel(role)).withStyle(ChatFormatting.BOLD), cx, iy, classColor);
            iy += 10;
            String name = ellipsis(chosen.name(), room);
            g.drawCenteredString(font, name, cx, iy, theme.text());
            iy += 10;
            String meter = ClientSuper.rank() == 0 ? "Super opens at Level " + com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK
                    : full ? "Super ready · " + superKey() : "Super " + (int) ClientSuper.shown() + "% · Rank " + roman(ClientSuper.rank());
            g.drawCenteredString(font, ellipsis(meter, room), cx, iy, full ? classColor : theme.muted());
        } else {
            g.drawCenteredString(font, Component.literal("CHOOSE A CLASS").withStyle(ChatFormatting.BOLD), cx, iy, theme.accent());
            String why = open ? "Free. Skills open after." : !awake ? "Once your power wakes." : "Free, from Level " + PowerLevels.levelForTier(styles.getFirst().level()) + ".";
            g.drawCenteredString(font, ellipsis(why, room), cx, iy + 10, theme.muted());
        }
        // The rays leave from the eclipse's right edge, between the two right-hand classes.
        return new int[] {x + w - 1, cy};
    }

    /**
     * The three branches as rows between {@code top} and {@code bottom}, from {@code x} to {@code right}: each row's
     * tree runs left to right (depth along the row, a fork's two lanes one over the other), joined to the eclipse by a
     * ray that lights once the branch has a learned skill.
     */
    private void renderBranches(GuiGraphics g, int mouseX, int mouseY, String path, List<SkillCatalog.Node> nodes, Set<String> learned,
                                boolean awake, int level, int points, boolean capstoneTaken, int x, int top, int right, int bottom, int[] ray) {
        Map<String, double[]> place = treePlaces(path);
        int depths = 1 + (int) place.values().stream().mapToDouble(p -> p[1]).max().orElse(3);
        int bandH = (bottom - top) / 3, header = 10;
        // One hex size for all three rows, so they line up: full size where two lanes fit, smaller where they don't.
        float scale = Mth.clamp((bandH - header - 3) / (2F * HEX_H + 3), .5F, 1F);
        int hw = Math.round(HEX_W * scale), hh = Math.round(HEX_H * scale), laneGap = 3;
        int step = (right - x) / Math.max(1, depths);
        int nameRoom = step - hw - 5;
        boolean names = nameRoom >= 22;
        int maxLines = Mth.clamp((hh + 1) / 7, 1, 3);
        int spine = x - 5;
        Map<String, int[]> at = new HashMap<>();
        int[] rootY = new int[3];
        boolean[] lit = new boolean[3];
        for (int b = 0; b < 3; b++) {
            int fb = b, bandTop = top + b * bandH;
            int lanes = 1 + (int) nodes.stream().filter(n -> n.branch() == fb).mapToDouble(n -> place.get(n.id())[0]).max().orElse(0);
            int span = lanes * hh + (lanes - 1) * laneGap;
            int laneTop = bandTop + header + Math.max(0, (bandH - header - span) / 2);
            for (SkillCatalog.Node n : nodes) {
                if (n.branch() != b) continue;
                double[] p = place.get(n.id());
                at.put(n.id(), new int[] {x + (int) Math.round(p[1] * step), laneTop + (int) Math.round(p[0] * (hh + laneGap))});
                if (n.prerequisite().isEmpty()) rootY[b] = at.get(n.id())[1] + hh / 2;
                if (!n.innate() && learned.contains(n.id())) lit[b] = true;
            }
            // The row's name and how much of it is learned.
            if (b > 0) g.fill(x, bandTop - 1, right, bandTop, 0x22FFFFFF);
            long total = nodes.stream().filter(n -> n.branch() == fb).count();
            long owned = nodes.stream().filter(n -> n.branch() == fb && (n.innate() || learned.contains(n.id()))).count();
            String count = owned + " of " + total;
            int countW = font.width(count);
            g.drawString(font, ellipsis(SkillCatalog.branchName(path, b).toUpperCase(), right - x - countW - 8), x, bandTop + 1, theme.text(), false);
            g.drawString(font, count, right - countW, bandTop + 1, owned == total ? theme.accent() : theme.muted(), false);
        }
        // Rays: out of the eclipse, down a spine, into each row's first skill.
        int spineTop = Math.min(ray[1], Math.min(rootY[0], Math.min(rootY[1], rootY[2])));
        int spineBottom = Math.max(ray[1], Math.max(rootY[0], Math.max(rootY[1], rootY[2])));
        boolean any = lit[0] || lit[1] || lit[2];
        g.fill(ray[0], ray[1] - 1, spine + 1, ray[1] + 1, any ? theme.wire() : theme.line());
        g.fill(spine - 1, spineTop - 1, spine + 1, spineBottom + 1, any ? theme.wire() : theme.line());
        for (int b = 0; b < 3; b++) g.fill(spine, rootY[b] - 1, x, rootY[b] + 1, lit[b] ? theme.wire() : theme.line());
        // Lines between parents and children: out of the parent's side, across at the child's lane, into the child.
        for (SkillCatalog.Node n : nodes) {
            if (n.prerequisite().isEmpty() || !at.containsKey(n.prerequisite())) continue;
            int[] c = at.get(n.id()), p = at.get(n.prerequisite());
            boolean on = n.innate() ? SkillCatalog.satisfied(n.power(), learned, n.prerequisite()) : learned.contains(n.id());
            int color = on ? theme.wire() : theme.line();
            int py = p[1] + hh / 2, cyy = c[1] + hh / 2, mid = c[0] - Math.max(3, (c[0] - p[0] - hw) / 3);
            g.fill(p[0] + hw - 1, py - 1, mid + 1, py + 1, color);
            g.fill(mid - 1, Math.min(py, cyy) - 1, mid + 1, Math.max(py, cyy) + 1, color);
            g.fill(mid - 1, cyy - 1, c[0] + 1, cyy + 1, color);
        }
        for (SkillCatalog.Node n : nodes) {
            int[] c = at.get(n.id());
            boolean has = n.innate() || learned.contains(n.id());
            boolean canLearn = canLearn(n, awake, has, level, learned, points, capstoneTaken);
            boolean over = mouseX >= c[0] && mouseX < c[0] + hw + (names ? nameRoom : 0) && mouseY >= c[1] && mouseY < c[1] + hh;
            g.pose().pushPose();
            g.pose().translate(c[0], c[1], 0);
            g.pose().scale(scale, scale, 1);
            if (has) inked(g, HEX_LEARNED, 0, 0);
            else g.blitSprite(canLearn ? HEX_OPEN : HEX_LOCKED, 0, 0, HEX_W, HEX_H);
            AbilityIcons.draw(g, path, n.id(), 5, 7, 16);
            if (!has && !canLearn) g.fill(4, 7, 22, 23, 0x88201A16);
            // Badges keep their own colours whatever the theme: a gold capstone on the right, a violet signature on the left.
            if (n.capstone()) g.drawString(font, "✦", HEX_W - 7, -1, CAPSTONE, true);
            if (n.signature()) g.drawString(font, "★", -1, -1, SIGNATURE, true);
            if (!has && canLearn && (frame / 10) % 2 == 0) inked(g, HEX_SELECTED, 0, 0);
            if (n.id().equals(selectedNode) || over) inked(g, HEX_SELECTED, 0, 0);
            g.pose().popPose();
            if (over) hover = badged(n);
            if (names) {
                // Beside its hex, in whole words, as large as fits the room before the next column.
                Label label = fit(n.name(), nameRoom, maxLines);
                if (label == null) label = label(n.name(), nameRoom, maxLines);
                int lineH = Math.round(9 * label.scale());
                int ly = c[1] + (hh - label.lines().size() * lineH) / 2;
                for (int line = 0; line < label.lines().size(); line++) {
                    String text = label.lines().get(line);
                    g.pose().pushPose();
                    g.pose().translate(c[0] + hw + 3, ly + line * lineH, 0);
                    g.pose().scale(label.scale(), label.scale(), 1);
                    // A dark backing, so the line to the next skill never strikes through the name.
                    g.fill(-1, -1, font.width(text) + 1, 8, 0xB0000000);
                    g.drawString(font, text, 0, 0, has ? theme.accent() : canLearn ? theme.text() : theme.dim(), false);
                    g.pose().popPose();
                }
            }
            String id = n.id();
            boolean buyable = canLearn && !has;
            hits.add(new Hit(c[0], c[1], hw + (names ? nameRoom : 0), hh, () -> {
                if (id.equals(selectedNode) && buyable) buy(id);
                selectedNode = id;
            }, null));
        }
    }

    /** One short reason a skill can't be learned yet, for its button; the hover says it in full. */
    private String blocker(SkillCatalog.Node n, boolean awake, int level, Set<String> learned, boolean capstoneTaken) {
        if (!awake) return "NOT AWAKE";
        if (!SkillCatalog.classChosen(n.power(), learned)) return "CLASS FIRST";
        if (level < PowerLevels.levelForTier(n.level())) return "LEVEL " + PowerLevels.levelForTier(n.level());
        if (!SkillCatalog.satisfied(n.power(), learned, n.prerequisite())) return "LEARN ITS PARENT";
        if (n.capstone() && capstoneTaken) return "ONE CAPSTONE";
        return "NEEDS " + n.cost() + (n.cost() == 1 ? " POINT" : " POINTS");
    }

    /**
     * The selected skill or class along the bottom: its icon, name and kind, its facts, its description (all of it on
     * hover), and its buttons (Learn or Choose/Switch, and Respec).
     */
    private void detailStrip(GuiGraphics g, SkillCatalog.Node n, int x, int y, int w, int h, int mouseX, int mouseY, boolean awake,
                             Set<String> learned, int level, int points, boolean capstoneTaken, SkillCatalog.Node chosen) {
        panel(g, x, y, w, h);
        String path = n.power();
        int buttonW = Mth.clamp(w / 4, 86, 124), bx = x + w - buttonW - 5, textX = x + 26, textW = bx - textX - 6;
        AbilityIcons.draw(g, path, n.id(), x + 5, y + 5, 16);
        boolean has = n.innate() || learned.contains(n.id());
        String role = n.style() ? n.role() : n.active() ? roleOf(n.role(), n.description()) : "";
        String kind = n.style() ? "Class · its Super" : n.innate() ? "Passive" : n.signature() && n.capstone() ? "Signature capstone"
                : n.capstone() ? "Capstone" : n.signature() ? "Signature ability" : n.active() ? "Active skill" : "Passive skill";
        // Name, then what it is.
        String name = n.name();
        int nameW = Math.min(font.width(name), textW * 3 / 5);
        if (fitted(g, name, textX, y + 5, nameW, theme.text(), true) && mouseX >= textX && mouseX < textX + nameW && mouseY >= y + 4 && mouseY < y + 14)
            hover = Component.literal(name);
        int px = textX + nameW + 5;
        if (!role.isEmpty() && px + 40 < bx) px += pill(g, px, y + 4, roleLabel(role), roleColor(role)) + 4;
        g.drawString(font, ellipsis(kind, bx - px - 6), px, y + 5, theme.muted(), false);
        // Its facts.
        String facts;
        if (n.style()) {
            facts = "Free · from Level " + PowerLevels.levelForTier(n.level()) + " · no stamina, no cooldown: fills a meter, then " + superKey();
        } else {
            facts = SkillCatalog.branchName(path, n.branch()) + " · " + (n.innate() ? "free" : n.cost() + (n.cost() == 1 ? " point" : " points"))
                    + " · Level " + PowerLevels.levelForTier(n.level());
            if (n.active() && !n.innate()) facts += " · " + n.energy() + " stamina · " + seconds(n.cooldown()) + " cooldown";
            if (!n.prerequisite().isEmpty() && !n.innate())
                facts += " · after " + SkillCatalog.find(path, n.prerequisite()).map(SkillCatalog.Node::name).orElse("its parent");
        }
        // Beside the icon, not under it: a 16 px icon reaches the second line.
        g.drawString(font, ellipsis(facts, textW), textX, y + 17, theme.accent(), false);
        if (font.width(facts) > textW && mouseX >= textX && mouseX < textX + textW && mouseY >= y + 16 && mouseY < y + 26)
            hover = Component.literal(facts);
        // What it does, and what its badges mean.
        StringBuilder about = new StringBuilder();
        if (n.style()) about.append(PERKS[Math.max(0, SkillCatalog.ROLES.indexOf(n.role()))]).append(' ');
        about.append(n.description());
        if (n.signature()) about.append(" ★ ").append(SIGNATURE_MEANS);
        if (n.capstone()) about.append(" ✦ ").append(CAPSTONE_MEANS);
        List<FormattedCharSequence> lines = font.split(Component.literal(about.toString()), bx - x - 12);
        paragraph(g, Component.literal(about.toString()), x + 5, y + 27, bx - x - 12, 2, theme.text());
        if (lines.size() > 2 && mouseX >= x && mouseX < bx && mouseY >= y + 26 && mouseY < y + h) hover = Component.literal(about.toString());

        // Buttons: Learn (or Choose/Switch for a class) over Respec.
        int by = y + 5;
        if (n.style()) {
            boolean mine = n == chosen;
            boolean open = awake && level >= PowerLevels.levelForTier(n.level());
            Component label = mine ? Component.literal("YOUR CLASS ✔") : !awake ? Component.literal("NOT AWAKE")
                    : !open ? Component.literal("LEVEL " + PowerLevels.levelForTier(n.level()))
                    : Component.literal(chosen == null ? "CHOOSE" : "SWITCH");
            boolean enabled = !mine && open && !pending;
            button(g, bx, by, buttonW, 14, label.copy().withStyle(ChatFormatting.BOLD), enabled, mine || enabled, mouseX, mouseY, () -> buy(n.id()));
            if (!mine && chosen != null && mouseX >= bx && mouseX < bx + buttonW && mouseY >= by && mouseY < by + 14)
                hover = Component.literal("Switch needs ten seconds out of combat. Your Super meter carries over.");
        } else if (has) {
            button(g, bx, by, buttonW, 14, Component.literal(n.innate() ? "INNATE" : "LEARNED ✔").withStyle(ChatFormatting.BOLD), false, true, mouseX, mouseY, () -> { });
        } else {
            boolean canLearn = canLearn(n, awake, false, level, learned, points, capstoneTaken);
            // The full label where it fits; at GUI scale 3 the button is too narrow for "POINTS".
            Component full = Component.literal("LEARN · " + n.cost() + (n.cost() == 1 ? " POINT" : " POINTS")).withStyle(ChatFormatting.BOLD);
            Component label = !canLearn ? Component.literal(blocker(n, awake, level, learned, capstoneTaken)).withStyle(ChatFormatting.BOLD)
                    : font.width(full) + 8 <= buttonW ? full : Component.literal("LEARN · " + n.cost()).withStyle(ChatFormatting.BOLD);
            button(g, bx, by, buttonW, 14, label, canLearn && !pending, canLearn, mouseX, mouseY, () -> buy(n.id()));
            if (!canLearn && mouseX >= bx && mouseX < bx + buttonW && mouseY >= by && mouseY < by + 14) hover = Component.literal(
                    !awake ? "Your power hasn't woken yet."
                            : !SkillCatalog.classChosen(path, learned) ? "Choose a class first: click a corner of the square eclipse. It's free, and you can switch later."
                            : level < PowerLevels.levelForTier(n.level()) ? "Reach Level " + PowerLevels.levelForTier(n.level()) + "."
                            : !SkillCatalog.satisfied(path, learned, n.prerequisite()) ? "Learn the skill before it first."
                            : n.capstone() && capstoneTaken ? "You already chose a capstone: a build has one." : "Needs " + n.cost() + " points; you have " + points + ".");
        }
        boolean anySkill = learned.stream().anyMatch(id -> SkillCatalog.find(path, id).filter(s -> !s.style()).isPresent());
        if (anySkill) {
            int ry = by + 17;
            button(g, bx, ry, buttonW, 14, Component.literal("RESPEC"), !pending, false, mouseX, mouseY,
                    () -> { pending = true; PacketDistributor.sendToServer(new SkillTreeActionPayload(SkillTreeActionPayload.Operation.RESPEC, "", AbilitySlot.PRIMARY)); });
            if (mouseX >= bx && mouseX < bx + buttonW && mouseY >= ry && mouseY < ry + 14)
                hover = Component.literal("Refund every skill point. Your class stays. Needs ten seconds out of combat.");
        }
    }

    /** The badges on a hex, which keep these colours in every power's theme. */
    private static final int CAPSTONE = 0xFFF2D27A, SIGNATURE = 0xFFC77DFF;
    private static final String CAPSTONE_MEANS = "Capstone: the end of a branch. You can learn only one.",
            SIGNATURE_MEANS = "Signature: this power's showpiece move.";

    /** A hex's hover text: its name, then what each badge on it means. */
    private static Component badged(SkillCatalog.Node n) {
        var text = Component.literal(n.name());
        if (n.signature()) text.append(Component.literal("\n★ " + SIGNATURE_MEANS).withColor(SIGNATURE));
        if (n.capstone()) text.append(Component.literal("\n✦ " + CAPSTONE_MEANS).withColor(CAPSTONE));
        return text;
    }

    /** Space kept under the deepest row for one or two lines of names. */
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
        return awake && !has && SkillCatalog.classChosen(n.power(), learned)
                && level >= PowerLevels.levelForTier(n.level()) && SkillCatalog.satisfied(n.power(), learned, n.prerequisite())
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
