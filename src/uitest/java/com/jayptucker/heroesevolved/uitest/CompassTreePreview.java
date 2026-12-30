package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The compass trees of the new world's powers on the real Build page: no world, only what the server would have sent. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CompassTreePreview {
    /** {power, Power Level, GUI scale, points to spend, selected node, mouse across and down the window (percent)}. */
    private static final Object[][] SHOTS = {
            {"aurora", 1, 3, 0, "strip", 0, 0}, {"aurora", 12, 3, 9, "rail_line", 45, 30}, {"aurora", 22, 3, 20, "pole_shift", 30, 60}, {"aurora", 30, 3, 33, "magnetar", 0, 0},
            {"aurora", 30, 2, 33, "scrapstorm", 0, 0}, {"aurora", 30, 4, 33, "lodestone_mail", 0, 0}, {"aurora", 16, 4, 12, "mirror", 20, 50},
            {"sunborn", 1, 3, 0, "quick_draw", 0, 0}, {"sunborn", 12, 3, 9, "searing_point", 45, 60}, {"sunborn", 22, 3, 20, "sunburst", 30, 35}, {"sunborn", 30, 3, 33, "daystar", 0, 0},
            {"sunborn", 30, 2, 33, "second_dawn", 0, 0}, {"sunborn", 30, 4, 33, "sun_dogs", 0, 0}, {"sunborn", 16, 4, 12, "daybreak", 52, 70},
            {"worldwalking", 1, 3, 0, "keen_seam", 0, 0}, {"worldwalking", 12, 3, 9, "splinter", 45, 60}, {"worldwalking", 22, 3, 20, "steady_beat", 30, 35}, {"worldwalking", 30, 3, 33, "unbroken", 0, 0},
            {"worldwalking", 30, 2, 33, "old_self", 0, 0}, {"worldwalking", 30, 4, 33, "take_a_hand", 0, 0}, {"worldwalking", 16, 4, 12, "closing_seams", 52, 70},
            {"redshift", 1, 3, 0, "running_start", 0, 0}, {"redshift", 12, 3, 9, "doppler", 45, 30}, {"redshift", 22, 3, 20, "out_of_sight", 30, 35}, {"redshift", 30, 3, 33, "nothing_faster", 0, 0},
            {"redshift", 30, 2, 33, "the_long_way_round", 0, 0}, {"redshift", 30, 4, 33, "take_the_speed", 0, 0}, {"redshift", 16, 4, 12, "long_exposure", 52, 70},
            {"heavyweight", 1, 3, 0, "domino", 0, 0}, {"heavyweight", 12, 3, 9, "round_and_round", 45, 60}, {"heavyweight", 22, 3, 20, "the_whole_house", 30, 35}, {"heavyweight", 30, 3, 33, "shrug", 0, 0},
            {"heavyweight", 30, 2, 33, "is_that_all", 0, 0}, {"heavyweight", 30, 4, 33, "load_bearing", 0, 0}, {"heavyweight", 16, 4, 12, "pull_the_rug", 52, 70},
            {"shade", 1, 3, 0, "turn_around", 0, 0}, {"shade", 12, 3, 9, "sleight_of_hand", 45, 60}, {"shade", 22, 3, 20, "do_as_i_do", 30, 35}, {"shade", 30, 3, 33, "on_good_terms", 0, 0},
            {"shade", 30, 2, 33, "cut_loose", 0, 0}, {"shade", 30, 4, 33, "under_my_shadow", 0, 0}, {"shade", 16, 4, 12, "low_sun", 52, 70},
            {"overgrowth", 1, 3, 0, "barbed", 0, 0}, {"overgrowth", 12, 3, 9, "strangler", 45, 60}, {"overgrowth", 22, 3, 20, "open_garden", 30, 35}, {"overgrowth", 30, 3, 33, "let_it_grow", 0, 0},
            {"overgrowth", 30, 2, 33, "wood_walks", 0, 0}, {"overgrowth", 30, 4, 33, "four_seasons", 0, 0}, {"overgrowth", 16, 4, 12, "knot", 52, 70},
            {"entropy", 1, 3, 0, "rust_runs", 0, 0}, {"entropy", 12, 3, 9, "scrap", 45, 60}, {"entropy", 22, 3, 20, "ashfall", 30, 35}, {"entropy", 30, 3, 33, "even_gold", 0, 0},
            {"entropy", 30, 2, 33, "handful", 0, 0}, {"entropy", 30, 4, 33, "undercut", 0, 0}, {"entropy", 16, 4, 12, "taken_apart", 52, 70},
            {"duplication", 1, 3, 0, "light_work", 0, 0}, {"duplication", 12, 3, 9, "heave", 45, 60}, {"duplication", 22, 3, 20, "everybody_now", 30, 35}, {"duplication", 30, 3, 33, "all_there", 0, 0},
            {"duplication", 30, 2, 33, "doubling", 0, 0}, {"duplication", 30, 4, 33, "fresh_legs", 0, 0}, {"duplication", 16, 4, 12, "clap", 52, 70},
            {"mirage", 1, 3, 0, "first_impression", 0, 0}, {"mirage", 12, 3, 9, "wolf_pack", 45, 60}, {"mirage", 22, 3, 20, "true_to_life", 30, 35}, {"mirage", 30, 3, 33, "everybody_knows", 0, 0},
            {"mirage", 30, 2, 33, "fata_morgana", 0, 0}, {"mirage", 30, 4, 33, "straight_face", 0, 0}, {"mirage", 16, 4, 12, "red_handed", 52, 70},
            {"electrokinesis", 1, 3, 0, "twitch", 0, 0}, {"electrokinesis", 10, 3, 9, "blackout", 45, 60}, {"electrokinesis", 14, 3, 14, "slow_blow", 30, 35}, {"electrokinesis", 20, 3, 28, "spare_fuse", 0, 0},
            {"electrokinesis", 20, 2, 28, "beach_ball", 0, 0}, {"electrokinesis", 20, 4, 28, "opposites_attract", 0, 0},
            {"pyrokinesis", 1, 3, 0, "short_of_air", 0, 0}, {"pyrokinesis", 10, 3, 9, "flashover", 45, 60}, {"pyrokinesis", 14, 3, 14, "white_heat", 30, 35}, {"pyrokinesis", 20, 3, 28, "pillar_of_flame", 0, 0},
            {"pyrokinesis", 20, 2, 28, "wildfire", 0, 0}, {"pyrokinesis", 20, 4, 28, "two_suns", 0, 0},
            {"hydrokinesis", 1, 3, 0, "undertow", 0, 0}, {"hydrokinesis", 10, 3, 9, "geyser", 45, 60}, {"hydrokinesis", 14, 3, 14, "all_aboard", 30, 35}, {"hydrokinesis", 20, 3, 28, "tsunami_heart", 0, 0},
            {"hydrokinesis", 20, 2, 28, "endless_tide", 38, 49}, {"hydrokinesis", 20, 4, 28, "spirit_water", 0, 0},
            {"phasing", 1, 3, 0, "loose_edges", 0, 0}, {"phasing", 10, 3, 9, "fault_line", 45, 60}, {"phasing", 14, 3, 14, "wrong_hole", 30, 35}, {"phasing", 20, 3, 28, "epicenter", 0, 0},
            {"phasing", 20, 2, 28, "mountain_armor", 38, 49}, {"phasing", 20, 4, 28, "swallow", 0, 0},
            {"cryokinesis", 1, 3, 0, "2_0", 0, 0}, {"cryokinesis", 10, 3, 9, "frost_wheel", 45, 60}, {"cryokinesis", 14, 3, 14, "glass_house", 30, 35}, {"cryokinesis", 20, 3, 28, "absolute_zero", 0, 0},
            {"cryokinesis", 20, 2, 28, "shattered_sky", 38, 49}, {"cryokinesis", 20, 4, 28, "cold_storage", 0, 0},
            {"radiation", 1, 3, 0, "1_0", 0, 0}, {"radiation", 10, 3, 9, "cluster", 45, 60}, {"radiation", 14, 3, 14, "steady_hands", 30, 35}, {"radiation", 20, 3, 28, "fuse", 0, 0},
            {"radiation", 20, 2, 28, "reactor", 38, 49}, {"radiation", 20, 4, 28, "containment_dome", 0, 0},
            {"regeneration", 1, 3, 0, "1_0", 0, 0}, {"regeneration", 10, 3, 9, "take_the_wound", 45, 60}, {"regeneration", 14, 3, 14, "give_it_here", 30, 35},
            {"regeneration", 20, 2, 28, "perfect_adaptation", 38, 49}, {"regeneration", 20, 4, 28, "martyr", 0, 0},
            {"shapeshifting", 1, 3, 0, "ambush", 0, 0}, {"shapeshifting", 10, 3, 9, "2_1", 45, 60}, {"shapeshifting", 14, 3, 14, "doppelganger", 30, 35}, {"shapeshifting", 20, 3, 28, "apex_form", 0, 0},
            {"shapeshifting", 20, 2, 28, "chimera", 38, 49}, {"shapeshifting", 20, 4, 28, "trophy_room", 0, 0},
            {"superspeed", 1, 3, 0, "0_0", 0, 0}, {"superspeed", 10, 3, 9, "short_fuse", 45, 60}, {"superspeed", 14, 3, 14, "eye_of_it", 30, 35}, {"superspeed", 20, 3, 28, "flash_time", 0, 0},
            {"superspeed", 20, 2, 28, "pass_it_on", 38, 49}, {"superspeed", 20, 4, 28, "infinite_mass", 0, 0},
            {"telepathy", 1, 3, 0, "0_0", 0, 0}, {"telepathy", 10, 3, 9, "carbon_copy", 45, 60}, {"telepathy", 14, 3, 14, "two_hats", 30, 35}, {"telepathy", 20, 3, 28, "puppeteer", 0, 0},
            {"telepathy", 20, 2, 28, "hive_link", 38, 49}, {"telepathy", 20, 4, 28, "between_the_lines", 0, 0},
            {"matter_assembly", 1, 3, 0, "0_0", 0, 0}, {"matter_assembly", 10, 3, 9, "round_trip", 45, 60}, {"matter_assembly", 14, 3, 14, "hinge", 30, 35}, {"matter_assembly", 20, 3, 28, "ballista", 0, 0},
            {"matter_assembly", 20, 2, 28, "felled_span", 38, 49}, {"matter_assembly", 20, 4, 28, "cradle", 0, 0},
            {"telekinesis", 1, 3, 0, "flick", 0, 0}, {"telekinesis", 10, 3, 9, "0_1", 45, 60}, {"telekinesis", 14, 3, 14, "round_of_applause", 30, 35}, {"telekinesis", 20, 3, 28, "skyfall", 0, 0},
            {"telekinesis", 20, 2, 28, "hands_up", 38, 49}, {"telekinesis", 20, 4, 28, "weightless", 0, 0},
            {"empathic_mimicry", 1, 3, 0, "0_1", 0, 0}, {"empathic_mimicry", 10, 3, 9, "chorus", 45, 60}, {"empathic_mimicry", 14, 3, 14, "simon_says", 30, 35}, {"empathic_mimicry", 20, 3, 28, "dance_partner", 0, 0},
            {"empathic_mimicry", 20, 2, 28, "i_remember_you", 38, 49}, {"empathic_mimicry", 20, 4, 28, "all_of_us", 0, 0},
            {"sonic_resonance", 1, 3, 0, "0_0", 0, 0}, {"sonic_resonance", 10, 3, 9, "echo_map", 45, 60}, {"sonic_resonance", 14, 3, 14, "sing_along", 30, 35}, {"sonic_resonance", 20, 3, 28, "standing_wave", 0, 0},
            {"sonic_resonance", 20, 2, 28, "bell_jar", 38, 49}, {"sonic_resonance", 20, 4, 28, "cartographer", 0, 0},
            {"invisibility", 1, 3, 0, "0_0", 0, 0}, {"invisibility", 10, 3, 9, "blindfold", 45, 60}, {"invisibility", 14, 3, 14, "squeeze", 30, 35}, {"invisibility", 20, 3, 28, "on_edge", 0, 0},
            {"invisibility", 20, 2, 28, "there_all_along", 38, 49}, {"invisibility", 20, 4, 28, "never_here", 0, 0},
            {"flight", 1, 3, 0, "1_0", 0, 0}, {"flight", 10, 3, 9, "loop_the_loop", 45, 60}, {"flight", 14, 3, 14, "no_fly_zone", 30, 35}, {"flight", 20, 3, 28, "sound_barrier", 0, 0},
            {"flight", 20, 2, 28, "pressure_front", 38, 49}, {"flight", 20, 4, 28, "guardian_angel", 0, 0},
            {"vibe", 1, 3, 0, "sand_on_a_plate", 0, 0}, {"vibe", 10, 3, 9, "left_humming", 45, 60}, {"vibe", 14, 3, 14, "second_sight", 30, 35}, {"vibe", 20, 3, 28, "friends_on_the_dial", 0, 0},
            {"vibe", 20, 2, 28, "wide_load", 0, 0}, {"vibe", 20, 4, 28, "somewhere_else", 0, 0}};
    private static final String ONLY = System.getProperty("heroes.preview.compass.only", "");
    private static final int FRAMES = 70;
    /** {@code -Pevery}: every power's Build page, old and new, at the window sizes and GUI scales players use. */
    private static final boolean EVERY = Boolean.getBoolean("heroes.preview.compass.every");
    /** {window width, height, GUI scale}: 960 by 540, 640 by 360, 480 by 270 and 427 by 240 to lay a menu out in. */
    private static final int[][] SIZES = {{1920, 1080, 2}, {1920, 1080, 3}, {1920, 1080, 4}, {1280, 720, 3}};
    private record Every(String power, int level, int spend, int[] size) {}
    private static final List<Every> ALL = new ArrayList<>();
    private static int each;
    private static long since;
    private static boolean shown;
    private static int ticks, frames;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.compass")) return;
        Minecraft mc = Minecraft.getInstance();
        if (shown || ++ticks < 40 || mc.getOverlay() != null || mc.screen == null) return;
        shown = true;
    }

    @SubscribeEvent public static void rendered(RenderFrameEvent.Post event) {
        if (!shown) return;
        Minecraft mc = Minecraft.getInstance();
        if (EVERY) { every(mc); return; }
        int shot = frames / FRAMES, step = frames++ % FRAMES;
        if (shot >= SHOTS.length) { if (step == 2) PreviewQuiet.quit(); return; }
        Object[] s = SHOTS[shot];
        if (!ONLY.isEmpty() && !ONLY.equals(s[0])) { frames += FRAMES - 1; return; }
        if (step == 0) show(mc, (String) s[0], (Integer) s[1], (Integer) s[2], (Integer) s[3], (String) s[4]);
        mouse(mc, (Integer) s[5] / 100.0, (Integer) s[6] / 100.0);
        // The middle is pressed too: Hydrokinesis's water is out on a river when this one is taken, Geokinesis's stones are down, Cryokinesis's ice is broken, Superspeed is off round the lanes and Telepathy has everybody's thoughts.
        if (step == FRAMES - 24 && (s[0].equals("hydrokinesis") || s[0].equals("phasing") || s[0].equals("cryokinesis") || s[0].equals("superspeed") || s[0].equals("telepathy") || s[0].equals("matter_assembly") || s[0].equals("telekinesis") || s[0].equals("empathic_mimicry")) && (Integer) s[2] == 2) mc.screen.mouseClicked(mc.getWindow().getGuiScaledWidth() * .377, mc.getWindow().getGuiScaledHeight() * .493, 0);
        if (step == FRAMES - 2)
            Screenshot.grab(mc.gameDirectory, String.format("%02d-%s-level%d-scale%d.png", shot + 1, s[0], (Integer) s[1], (Integer) s[2]), mc.getMainRenderTarget(), m -> { });
    }

    /** One photograph of each page once its art has had time to grow and settle. */
    private static void every(Minecraft mc) {
        if (ALL.isEmpty()) {
            for (String power : new java.util.TreeSet<>(SkillCatalog.powers())) {
                if (!ONLY.isEmpty() && !List.of(ONLY.split(",")).contains(power)) continue;
                boolean compass = SkillCatalog.compass(power);
                for (int[] size : SIZES) ALL.add(new Every(power, compass ? 30 : 20, 99, size));
                if (compass) for (int[] size : SIZES) ALL.add(new Every(power, 20, 18, size));
            }
        }
        if (each >= ALL.size()) { PreviewQuiet.quit(); return; }
        Every e = ALL.get(each);
        long now = net.minecraft.Util.getMillis();
        if (since == 0) {
            since = now;
            mc.getWindow().setWindowed(e.size[0], e.size[1]);
            show(mc, e.power, e.level, e.size[2], e.spend, "");
        }
        mouse(mc, 0, 0);
        // Art that grows has grown by the first size's photograph; the other sizes only need a few frames.
        if (now - since < (SkillCatalog.compass(e.power) && e.size == SIZES[0] ? 2600 : 450)) return;
        Screenshot.grab(mc.gameDirectory, String.format("every-%s-level%d-%dx%d-scale%d.png", e.power, e.level, e.size[0], e.size[1], e.size[2]), mc.getMainRenderTarget(), m -> { });
        PreviewQuiet.check("TREE_PAGE", tidy(mc), e.power + " level " + e.level + " " + e.size[0] + "x" + e.size[1] + " scale " + e.size[2] + ": every name whole and on nothing else" + how);
        since = 0;
        each++;
    }

    private static String how = "";
    /** Asks the open page whether every skill's name was written whole and clear of everything else. */
    private static boolean tidy(Minecraft mc) {
        try {
            for (String part : List.of("compass", "columns")) {
                var field = PowersScreen.class.getDeclaredField(part);
                field.setAccessible(true);
                Object laid = field.get(mc.screen);
                if (laid instanceof com.jayptucker.heroesevolved.gui.CompassTree tree) { how = " (letters " + tree.lettering() + ", " + Math.round(tree.share() * 100) + "% words)"; return tree.lettering() > 0; }
                if (laid == null) continue;
                how = " (" + laid.toString().replaceAll("(shift|wide)=[^,\\]]*, ", "") + ")";
                var whole = laid.getClass().getDeclaredMethod("whole");
                whole.setAccessible(true);
                return (Boolean) whole.invoke(laid);
            }
            how = " (no tree)";
            return false;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Puts the menu's mouse somewhere without moving the real one. */
    private static void mouse(Minecraft mc, double x, double y) {
        try {
            for (String[] f : new String[][] {{"xpos", "x"}, {"ypos", "y"}}) {
                var field = MouseHandler.class.getDeclaredField(f[0]);
                field.setAccessible(true);
                field.setDouble(mc.mouseHandler, f[1].equals("x") ? x * mc.getWindow().getScreenWidth() : y * mc.getWindow().getScreenHeight());
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static void show(Minecraft mc, String power, int level, int scale, int spend, String select) {
        mc.options.guiScale().set(scale);
        mc.resizeDisplay();
        int tier = PowerLevels.tierFor(level);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
        var ability = AbilityRegistry.ABILITIES.get(id);
        var actions = new ArrayList<AbilityActionSnapshot>();
        var entries = new ArrayList<LoadoutPayload.Entry>();
        var keys = new ArrayList<String>();
        for (AbilitySlot slot : AbilitySlot.values()) {
            var action = ability.actions().get(slot);
            if (action == null) continue;
            int unlock = action.definition().unlockLevel();
            actions.add(new AbilityActionSnapshot(slot, action.definition().displayNameKey(), unlock <= tier, 0, unlock, action.energyCost(tier), action.cooldownTicks(tier)));
            entries.add(new LoadoutPayload.Entry("base:" + slot.name(), action.definition().id().getPath(), action.definition().displayNameKey(),
                    unlock <= tier, PowerLevels.levelForTier(unlock), action.energyCost(tier), action.cooldownTicks(tier), 0, 1, 20));
            if (keys.size() < 5) keys.add("base:" + slot.name());
        }
        while (keys.size() < 8) keys.add("");
        // Spend the points as a player would: what is open, inner rings first, round the four branches.
        Set<String> learned = new HashSet<>();
        var styles = SkillCatalog.styles(power);
        learned.add(styles.getFirst().id());
        int left = spend, caps = 0;
        List<SkillCatalog.Node> nodes = new ArrayList<>(SkillCatalog.nodes(power));
        nodes.sort(java.util.Comparator.comparingInt(SkillCatalog.Node::opensAt));
        for (var n : nodes) {
            if (!n.opens(level) || n.cost() > left || !SkillCatalog.reached(n, learned) || SkillCatalog.locked(n, learned)) continue;
            if (n.capstone() && caps >= SkillCatalog.capstones(level)) continue;
            if (n.capstone()) caps++;
            learned.add(n.id());
            left -= n.cost();
        }
        ClientSuper.preview(63, styles.getFirst().role(), styles.getFirst().id(), 1, 0, false);
        ClientPowerState.update(new PlayerPowerSyncPayload(72, 140, 6, List.of(new AbilitySnapshot(id, true, tier, 5200, 4000, 7000, tier + 1)), actions));
        ClientSkillTreeState.update(new SkillTreeStatePayload(power, true, tier, new SkillTreeData.Build(level, learned, Map.of(), 2)));
        ClientLoadout.update(new LoadoutPayload(level, 640, 800, level >= PowerLevels.EVOLVED, "", 0, 1, 2, entries, keys, power, List.of()));
        mc.setScreen(new PowersScreen());
        if (mc.screen instanceof PowersScreen screen) screen.select(power + "_" + select);
    }
}
