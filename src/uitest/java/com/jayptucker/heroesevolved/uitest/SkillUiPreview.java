package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.network.ClientSkillTreeState;
import com.jayptucker.heroesevolved.network.SkillTreeStatePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Render-only fixture; point purchases and networking are covered by GameTests. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SkillUiPreview {
    private static boolean shown;
    private static int ticks, frames;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.skills")) return;
        Minecraft mc = Minecraft.getInstance();
        if (shown || ++ticks < 40 || mc.getOverlay() != null || mc.screen == null) return;
        shown = true;
        mc.options.guiScale().set(2);
        mc.resizeDisplay();
        mc.setScreen(new PaintingScreen());
    }

    /** The Abilities page for a level-4 Pyrokinetic with these skills learned and these keys assigned. */
    private static void abilities(Minecraft mc, Set<String> learned, Map<String, String> slots, String select) {
        var id = com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID;
        var actions = new java.util.ArrayList<com.jayptucker.heroesevolved.network.AbilityActionSnapshot>();
        var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(id);
        for (var slot : com.jayptucker.heroesevolved.ability.AbilitySlot.values()) {
            var action = ability.actions().get(slot);
            String override = slots.get(slot.name());
            String key = override != null ? "action.heroesevolved." + override : action.definition().displayNameKey();
            actions.add(new com.jayptucker.heroesevolved.network.AbilityActionSnapshot(slot, key, action.definition().unlockLevel() <= 4, 0,
                    action.definition().unlockLevel(), action.energyCost(4), action.cooldownTicks(4)));
        }
        com.jayptucker.heroesevolved.network.ClientPowerState.update(new com.jayptucker.heroesevolved.network.PlayerPowerSyncPayload(72, 140, 6,
                java.util.List.of(new com.jayptucker.heroesevolved.network.AbilitySnapshot(id, true, 4, 5200, 4000, 7000, 5)), actions));
        ClientSkillTreeState.update(new SkillTreeStatePayload("pyrokinesis", true, 4, new SkillTreeData.Build(4, learned, slots)));
        if (!(mc.screen instanceof PowersScreen)) mc.setScreen(new PowersScreen());
        if (mc.screen instanceof PowersScreen screen) screen.select(select);
    }

    /** What the server would send a Level 10 Pyrokinetic: the base kit (Level 15's ability locked), learned skills, keys 1-8. */
    private static void loadout(Set<String> learned) {
        var id = com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID;
        var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(id);
        var entries = new java.util.ArrayList<com.jayptucker.heroesevolved.network.LoadoutPayload.Entry>();
        int rank = 1;
        for (var slot : com.jayptucker.heroesevolved.ability.AbilitySlot.values()) {
            var action = ability.actions().get(slot);
            int tier = action.definition().unlockLevel();
            entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry("base:" + slot.name(), action.definition().id().getPath(),
                    action.definition().displayNameKey(), tier <= 4, com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(tier),
                    action.energyCost(4), action.cooldownTicks(4), 0, Math.min(3, rank++), rank * 20));
        }
        for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.all("pyrokinesis"))
            if (node.active() && learned.contains(node.id()))
                entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry(node.id(), node.id(), node.action().definition().displayNameKey(),
                        true, com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(node.level()), node.energy(), node.cooldown(), 0, 1, 3));
        com.jayptucker.heroesevolved.network.ClientLoadout.update(new com.jayptucker.heroesevolved.network.LoadoutPayload(10, 640, 800, false,
                "Defeat 60 enemies with your power", 0, 60, 2, entries,
                java.util.List.of("base:PRIMARY", "base:SECONDARY", "base:TERTIARY", "base:QUATERNARY", "base:QUINARY", "pyrokinesis_blue_lance", "", ""),
                "pyrokinesis", java.util.List.of()));
    }

    @SubscribeEvent public static void rendered(RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown || !(mc.screen instanceof PaintingScreen) && !(mc.screen instanceof PowersScreen)
                && !(mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.JournalScreen)
                && !(mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.GuideScreen)
                && !(mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen)) return;
        frames++;
        if (Boolean.getBoolean("heroes.preview.levels")) { levels(mc); return; }
        if (frames == 5) capture(mc, "unwritten-paintings.png");
        // Nothing learned: the roots of all three branches are ready and pulse.
        if (frames == 6) abilities(mc, Set.of(), Map.of(), "pyrokinesis_0_0");
        if (frames == 10) capture(mc, "abilities-fresh.png");
        // One branch partly learned down its technique path, and the technique on a key.
        if (frames == 11) abilities(mc, Set.of("pyrokinesis_1_0", "pyrokinesis_blue_lance", "pyrokinesis_white_heat"), Map.of("QUATERNARY", "pyrokinesis_blue_lance"), "pyrokinesis_blue_lance");
        if (frames == 15) capture(mc, "abilities-one-branch.png");
        // A wider build: both paths of one branch and the roots of the others.
        if (frames == 16) abilities(mc, Set.of("pyrokinesis_0_0", "pyrokinesis_0_1", "pyrokinesis_ember_mine", "pyrokinesis_1_0", "pyrokinesis_blue_lance", "pyrokinesis_2_0"),
                Map.of("QUATERNARY", "pyrokinesis_blue_lance"), "pyrokinesis_1_1");
        if (frames == 20) capture(mc, "abilities-scale2.png");
        if (frames == 21) { mc.options.guiScale().set(3); mc.resizeDisplay(); }
        if (frames == 25) capture(mc, "abilities-scale3.png");
        // The eight key chips, for a Level 10 Pyrokinetic with two learned skills.
        if (frames == 26) { mc.options.guiScale().set(2); mc.resizeDisplay(); }
        if (frames == 27) {
            loadout(Set.of("pyrokinesis_1_0", "pyrokinesis_blue_lance", "pyrokinesis_ember_mine"));
            abilities(mc, Set.of("pyrokinesis_1_0", "pyrokinesis_blue_lance", "pyrokinesis_ember_mine"), Map.of("KEY6", "pyrokinesis_blue_lance"), "pyrokinesis_blue_lance");
        }
        if (frames == 31) capture(mc, "abilities-keys.png");
        // The Loadout and Class pages for a Level 10 Pyrokinetic who chose Offense (Sunfall) and put it on key 7.
        Set<String> chose = Set.of("pyrokinesis_1_0", "pyrokinesis_blue_lance", "pyrokinesis_ember_mine", "pyrokinesis_sunfall");
        if (frames == 42) {
            loadout(chose);
            mc.setScreen(new PowersScreen());
            abilities(mc, chose, Map.of("KEY6", "pyrokinesis_blue_lance", "KEY7", "pyrokinesis_sunfall"), "core:PRIMARY");
        }
        if (frames == 46) capture(mc, "hero-loadout.png");
        if (frames == 47) abilities(mc, chose, Map.of("KEY6", "pyrokinesis_blue_lance", "KEY7", "pyrokinesis_sunfall"), "pyrokinesis_sunfall");
        if (frames == 51) capture(mc, "hero-class.png");
        if (frames == 52) { mc.options.guiScale().set(3); mc.resizeDisplay(); }
        if (frames == 56) capture(mc, "hero-class-scale3.png");
        if (frames == 57) abilities(mc, chose, Map.of("KEY6", "pyrokinesis_blue_lance", "KEY7", "pyrokinesis_sunfall"), "core:PRIMARY");
        if (frames == 61) capture(mc, "hero-loadout-scale3.png");
        if (frames == 62) abilities(mc, chose, Map.of("KEY6", "pyrokinesis_blue_lance", "KEY7", "pyrokinesis_sunfall"), "pyrokinesis_1_1");
        if (frames == 66) capture(mc, "hero-tree-scale3.png");
        if (frames == 67) {
            mc.options.guiScale().set(2); mc.resizeDisplay();
            com.jayptucker.heroesevolved.network.ClientJournalState.update(new com.jayptucker.heroesevolved.network.StoryJournalPayload(
                    "Two occupied pods are calling from an old Company site. Find the relay ruins in the Overworld.",
                    java.util.List.of("Stasis Wing: Orientation", "Lockdown Order 7", "Assay: Helixite"), 9,
                    java.util.List.of("A man was glowing in the street. Like the sun had come down.", "Everyone ran south."), 5, true, 0b00011, 4, 1,
                    java.util.List.of("heroesevolved:telekinesis"),
                    java.util.List.of("x|R. Calder", "s|C. Bennet", "X|Hollis Ashby (Sonic Resonance), a village near 120, -340",
                            "o|Marta Vance (Flight), a village near -400, 210", "y|Dev", "g|Gabriel Gray"),
                    com.jayptucker.heroesevolved.story.LastSignalService.Phase.RECEIVED,
                    new net.minecraft.core.BlockPos(1742, 72, -930), 0));
            com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(1);
            com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null);
        }
        if (frames == 71) capture(mc, "journal-signal.png");
        if (frames == 72) { com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(2); com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null); }
        if (frames == 76) capture(mc, "journal-records.png");
        if (frames == 77) { com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(4); com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null); }
        if (frames == 81) capture(mc, "journal-way-back.png");
        if (frames == 82) { mc.options.guiScale().set(3); mc.resizeDisplay(); com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(1); com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null); }
        if (frames == 86) capture(mc, "journal-signal-scale3.png");
        if (frames == 87) {
            // Loadout's keys (no ability wheel): Blue Lance learned onto key 6.
            abilities(mc, chose, Map.of("KEY6", "pyrokinesis_blue_lance"), "core:PRIMARY");
        }
        if (frames == 91) capture(mc, "hero-keys-scale3.png");
        if (frames == 92) { mc.options.guiScale().set(2); mc.resizeDisplay(); }
        if (frames == 96) capture(mc, "hero-keys-scale2.png");
        // The menu in each power's colours (MenuTheme): every page, then the gold book a player without a power sees.
        int themed = frames - 97;
        if (themed >= 0 && themed % 5 == 0 && themed / 5 < THEMED.length) {
            String[] shot = THEMED[themed / 5];
            themed(mc, shot[0], shot[1]);
        }
        if (themed >= 0 && themed % 5 == 4 && themed / 5 < THEMED.length) {
            String[] shot = THEMED[themed / 5];
            capture(mc, "theme-" + (shot[0].isEmpty() ? "none" : shot[0]) + "-" + shot[1] + ".png");
        }
        if (themed == THEMED.length * 5 + 2) PreviewQuiet.quit();
    }

    /** {Power Level, Super casts, page} for the levels shots (flag heroes.preview.levels): the climb from 14 to 20. */
    private static final Object[][] LEVELS = {
            {14, 0, "capstone"}, {14, 0, "class"},
            {15, 0, "capstone"}, {15, 0, "class"},
            {18, 15, "capstone"}, {18, 15, "class"},
            {20, 25, "second"}, {20, 25, "class"}, {20, 25, "loadout"}};

    /** Five frames a shot: set the state and page, then photograph it; quit after the last. */
    private static void levels(Minecraft mc) {
        int shot = (frames - 6) / 5, step = (frames - 6) % 5;
        if (frames < 6) return;
        if (shot >= LEVELS.length) { if (step == 2) PreviewQuiet.quit(); return; }
        int level = (Integer) LEVELS[shot][0], casts = (Integer) LEVELS[shot][1];
        String page = (String) LEVELS[shot][2];
        if (step == 0) levelShot(mc, level, casts, page);
        if (step == 4) capture(mc, "levels-" + level + "-" + page + ".png");
    }

    /**
     * An Electrokinetic at {@code level} with the Offense class chosen, {@code casts} of its Super and the path to a
     * capstone learned, on {@code page}: "capstone" selects that capstone, "second" learns it and selects another branch's
     * (Evolved builds hold two), "class" the class card, "loadout" the Super's Loadout entry.
     */
    private static void levelShot(Minecraft mc, int level, int casts, String page) {
        String power = "electrokinesis";
        int tier = com.jayptucker.heroesevolved.progression.PowerLevels.tierFor(level);
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
        var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(id);
        var actions = new java.util.ArrayList<com.jayptucker.heroesevolved.network.AbilityActionSnapshot>();
        var entries = new java.util.ArrayList<com.jayptucker.heroesevolved.network.LoadoutPayload.Entry>();
        var keys = new java.util.ArrayList<String>();
        for (var slot : com.jayptucker.heroesevolved.ability.AbilitySlot.values()) {
            var action = ability.actions().get(slot);
            if (action == null) continue;
            int unlock = action.definition().unlockLevel();
            actions.add(new com.jayptucker.heroesevolved.network.AbilityActionSnapshot(slot, action.definition().displayNameKey(), unlock <= tier, 0,
                    unlock, action.energyCost(tier), action.cooldownTicks(tier)));
            entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry("base:" + slot.name(), action.definition().id().getPath(),
                    action.definition().displayNameKey(), unlock <= tier, com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(unlock),
                    action.energyCost(tier), action.cooldownTicks(tier), 0, 1, 20));
            if (unlock <= tier && keys.size() < 5) keys.add("base:" + slot.name());
        }
        var nodes = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power);
        var styles = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power);
        var capstones = nodes.stream().filter(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::capstone).toList();
        Set<String> learned = new java.util.HashSet<>();
        // The capstone shown: the first branch's, its whole path learned; "second" learns it and shows another branch's.
        var shown = page.equals("second") && capstones.size() > 1 ? capstones.get(1) : capstones.getFirst();
        for (var cap : page.equals("second") ? capstones.subList(0, Math.min(2, capstones.size())) : List.of(shown))
            learnPath(nodes, cap, learned);
        if (page.equals("second")) learned.add(capstones.getFirst().id());
        learned.add(styles.getFirst().id());
        int rank = com.jayptucker.heroesevolved.combat.SuperMeter.rank(level, casts);
        com.jayptucker.heroesevolved.network.ClientSuper.preview(63, styles.getFirst().role(), styles.getFirst().id(), rank, casts, false);
        for (var node : nodes)
            if (node.active() && learned.contains(node.id()) && node.action() != null) {
                entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry(node.id(), node.id(), node.action().definition().displayNameKey(),
                        true, node.opensAt(), node.energy(), node.cooldown(), 0, 1, 3));
                if (keys.size() < 7) keys.add(node.id());
            }
        while (keys.size() < 8) keys.add("");
        com.jayptucker.heroesevolved.network.ClientPowerState.update(new com.jayptucker.heroesevolved.network.PlayerPowerSyncPayload(72, 140, 6,
                java.util.List.of(new com.jayptucker.heroesevolved.network.AbilitySnapshot(id, true, tier, 5200, 4000, 7000, tier + 1)), actions));
        ClientSkillTreeState.update(new SkillTreeStatePayload(power, true, tier, new SkillTreeData.Build(level, learned, Map.of(), 2)));
        com.jayptucker.heroesevolved.network.ClientLoadout.update(new com.jayptucker.heroesevolved.network.LoadoutPayload(level, 640, 800,
                level >= com.jayptucker.heroesevolved.progression.PowerLevels.EVOLVED, "", 0, 1, 2, entries, keys, power, java.util.List.of()));
        mc.setScreen(new PowersScreen());
        if (!(mc.screen instanceof PowersScreen screen)) return;
        switch (page) {
            case "class" -> screen.select(styles.getFirst().id());
            case "loadout" -> screen.select("loadout:" + styles.getFirst().id());
            default -> screen.select(shown.id());
        }
    }

    /** Learns everything on the way to {@code node}, but not the node itself. */
    private static void learnPath(List<com.jayptucker.heroesevolved.skills.SkillCatalog.Node> nodes,
                                  com.jayptucker.heroesevolved.skills.SkillCatalog.Node node, Set<String> learned) {
        String before = node.prerequisite();
        if (before.isEmpty()) return;
        nodes.stream().filter(n -> n.id().equals(before)).findFirst().ifPresent(n -> { learned.add(n.id()); learnPath(nodes, n, learned); });
    }

    /** {power, page} for the theme shots; an empty power is a player without one. */
    private static final String[][] THEMED = {
            {"cryokinesis", "loadout"}, {"cryokinesis", "build"}, {"cryokinesis", "settings"},
            {"power_amplification", "loadout"}, {"power_amplification", "build"},
            {"time_manipulation", "loadout"}, {"time_manipulation", "class"}, {"time_manipulation", "radius32"},
            {"electrokinesis", "loadout"}, {"electrokinesis", "signature"}, {"cryokinesis", "capstone"}, {"electrokinesis", "guide"}, {"electrokinesis", "journal"},
            {"flight", "loadout"}, {"flight", "build"}, {"flight", "build3"},
            {"hydrokinesis", "loadout"}, {"telepathy", "full"}, {"radiation", "build"}, {"regeneration", "noclass"},
            {"vibe", "build"}, {"vibe", "build3"}, {"superspeed", "full3"},
            {"pyrokinesis", "loadout"}, {"pyrokinesis", "build"},
            {"", "guide"}};

    /**
     * A Level 10 holder of {@code power} with the first skill of each branch learned and the Offense class chosen (its
     * Super meter at 63%, Rank II), on {@code page}. Pages ending in 3 are at GUI scale 3; "full" fills the meter,
     * "noclass" chooses no class, "class" selects Support. The HUD's Super gauge is photographed by StaminaHudPreview.
     */
    private static void themed(Minecraft mc, String power, String page) {
        int scale = page.endsWith("3") ? 3 : 2;
        if (mc.options.guiScale().get() != scale) { mc.options.guiScale().set(scale); mc.resizeDisplay(); }
        boolean noClass = page.equals("noclass");
        if (power.isEmpty()) {
            com.jayptucker.heroesevolved.network.ClientPowerState.update(new com.jayptucker.heroesevolved.network.PlayerPowerSyncPayload(72, 140, 6,
                    java.util.List.of(), java.util.List.of()));
            com.jayptucker.heroesevolved.network.ClientLoadout.update(com.jayptucker.heroesevolved.network.LoadoutPayload.EMPTY);
        } else {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
            var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(id);
            var actions = new java.util.ArrayList<com.jayptucker.heroesevolved.network.AbilityActionSnapshot>();
            var entries = new java.util.ArrayList<com.jayptucker.heroesevolved.network.LoadoutPayload.Entry>();
            var keys = new java.util.ArrayList<String>();
            for (var slot : com.jayptucker.heroesevolved.ability.AbilitySlot.values()) {
                var action = ability.actions().get(slot);
                if (action == null) continue;
                int tier = action.definition().unlockLevel();
                actions.add(new com.jayptucker.heroesevolved.network.AbilityActionSnapshot(slot, action.definition().displayNameKey(), tier <= 4, 0,
                        tier, action.energyCost(4), action.cooldownTicks(4)));
                entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry("base:" + slot.name(), action.definition().id().getPath(),
                        action.definition().displayNameKey(), tier <= 4, com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(tier),
                        action.energyCost(4), action.cooldownTicks(4), 0, 1, 20));
                if (tier <= 4 && keys.size() < 5) keys.add("base:" + slot.name());
            }
            Set<String> learned = new java.util.HashSet<>();
            for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power))
                if (node.prerequisite().isEmpty() && !node.innate()) learned.add(node.id());
            var styles = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power);
            if (!styles.isEmpty() && !noClass) learned.add(styles.getFirst().id());
            boolean full = page.startsWith("full");
            if (noClass || styles.isEmpty()) com.jayptucker.heroesevolved.network.ClientSuper.preview(0, "", "", 1, false);
            else com.jayptucker.heroesevolved.network.ClientSuper.preview(full ? 100 : 63, styles.getFirst().role(), styles.getFirst().id(), 2, false);
            for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power))
                if (node.active() && learned.contains(node.id()) && node.action() != null) {
                    entries.add(new com.jayptucker.heroesevolved.network.LoadoutPayload.Entry(node.id(), node.id(), node.action().definition().displayNameKey(),
                            true, com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(node.level()), node.energy(), node.cooldown(), 0, 1, 3));
                    if (keys.size() < 7) keys.add(node.id());
                }
            while (keys.size() < 8) keys.add("");
            com.jayptucker.heroesevolved.network.ClientPowerState.update(new com.jayptucker.heroesevolved.network.PlayerPowerSyncPayload(72, 140, 6,
                    java.util.List.of(new com.jayptucker.heroesevolved.network.AbilitySnapshot(id, true, 4, 5200, 4000, 7000, 5)), actions));
            ClientSkillTreeState.update(new SkillTreeStatePayload(power, true, 4, new SkillTreeData.Build(4, learned, Map.of())));
            com.jayptucker.heroesevolved.network.ClientLoadout.update(new com.jayptucker.heroesevolved.network.LoadoutPayload(10, 640, 800, false,
                    "Defeat 60 enemies with your power", 0, 60, 2, entries, keys, power, java.util.List.of()));
        }
        switch (page) {
            case "build", "build3", "full", "full3", "noclass" -> {
                var first = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power).stream().filter(n -> !n.prerequisite().isEmpty()).findFirst();
                mc.setScreen(new PowersScreen());
                if (mc.screen instanceof PowersScreen screen) first.ifPresent(n -> screen.select(n.id()));
            }
            case "signature", "capstone" -> {
                // A badged skill selected, so its card explains the mark.
                boolean signature = page.equals("signature");
                var badged = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power).stream()
                        .filter(n -> signature ? n.signature() : n.capstone() && !n.signature()).findFirst();
                mc.setScreen(new PowersScreen());
                if (mc.screen instanceof PowersScreen screen) badged.ifPresent(n -> screen.select(n.id()));
            }
            case "class" -> {
                // The Support corner selected while Offense is the class: its strip offers to switch.
                mc.setScreen(new PowersScreen());
                var styles = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power);
                if (mc.screen instanceof PowersScreen screen && !styles.isEmpty()) screen.select(styles.getLast().id());
            }
            case "guide" -> mc.setScreen(new com.jayptucker.heroesevolved.gui.screen.GuideScreen(null));
            case "journal" -> { com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(4); com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null); }
            case "settings" -> mc.setScreen(new com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen(null));
            case "radius32" -> {
                // A server whose time fields reach 32 blocks: its numbers arrive (ConfiguredText), and Between
                // Seconds' card names 32, not the 128 typed into en_us.json.
                var config = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
                double radius = config.timeFieldRadius.get();
                config.timeFieldRadius.set(32D);
                com.jayptucker.heroesevolved.ability.ConfiguredText.receive(com.jayptucker.heroesevolved.ability.ConfiguredText.compute());
                config.timeFieldRadius.set(radius);
                mc.setScreen(new PowersScreen());
                if (mc.screen instanceof PowersScreen screen) screen.select("core:SECONDARY");
            }
            default -> { mc.setScreen(new PowersScreen()); if (mc.screen instanceof PowersScreen screen) screen.select("core:PRIMARY"); }
        }
    }

    private static final class PaintingScreen extends net.minecraft.client.gui.screens.Screen {
        private net.minecraft.resources.ResourceLocation before, after;
        PaintingScreen() { super(net.minecraft.network.chat.Component.literal("The Unfinished Hour")); }
        private net.minecraft.resources.ResourceLocation texture(String name, byte[] pixels) {
            var image = new com.mojang.blaze3d.platform.NativeImage(128, 128, false);
            for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) image.setPixelRGBA(x, y, net.minecraft.world.level.material.MapColor.getColorFromPackedId(pixels[x + y * 128] & 255));
            return minecraft.getTextureManager().register(name, new net.minecraft.client.renderer.texture.DynamicTexture(image));
        }
        @Override protected void init() {
            before = texture("unwritten_before", com.jayptucker.heroesevolved.expansion.PropheticPainting.pixels(com.jayptucker.heroesevolved.expansion.FacilityData.Phase.PLANNED, false, 0));
            after = texture("unwritten_after", com.jayptucker.heroesevolved.expansion.PropheticPainting.pixels(com.jayptucker.heroesevolved.expansion.FacilityData.Phase.SAVED, true, 3));
        }
        @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float p) {
            g.fill(0, 0, width, height, 0xFF0C1420);
            int left = (width - 284) / 2, top = (height - 128) / 2;
            g.drawCenteredString(font, "THE UNFINISHED HOUR", width / 2, top - 36, 0xFFF4D18F);
            g.drawCenteredString(font, "FORETOLD", left + 64, top - 14, 0xFFE4A76E);
            g.drawCenteredString(font, "REVISED", left + 220, top - 14, 0xFF9FE3E8);
            g.blit(before, left, top, 0, 0, 128, 128, 128, 128);
            g.blit(after, left + 156, top, 0, 0, 128, 128, 128, 128);
            g.drawCenteredString(font, "Hold it. Frame it. Share it. Change it.", width / 2, top + 145, 0xFFD1D9E0);
        }
        @Override public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int x, int y, float p) {}
    }
    private static void capture(Minecraft mc, String name) {
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            File dir = new File(mc.gameDirectory, "screenshots");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create UI screenshot folder");
            image.writeToFile(new File(dir, name));
            System.out.println("UI_CAPTURE " + name);
        } catch (IOException error) { throw new RuntimeException(error); }
    }
}
