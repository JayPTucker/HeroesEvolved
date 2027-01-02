package com.jayptucker.heroesevolved.compat.ftbquests;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.journal.Objectives;
import net.minecraft.locale.Language;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A Heroes Evolved chapter for FTB Quests (Trello #295), written when FTB Quests is installed: one quest per
 * objective ({@code journal/Objectives}), in the same parts and order.
 * <ul>
 *     <li><b>No FTB Quests code.</b> It is a file FTB Quests reads, so an FTB update can't crash us. Each quest's task is
 *     FTB's own advancement task on the objective's criterion of {@link Objectives#ADVANCEMENT}, which is
 *     granted when the objective is done: one question, answered in one place.</li>
 *     <li><b>No reward of its own.</b> The objective pays the moment it is done; the quest only says what.</li>
 *     <li><b>Written before FTB Quests loads</b> ({@link ServerAboutToStartEvent} at the highest priority; FTB Quests
 *     loads its file on the same event at normal priority), only if the file is missing, so a pack's edited copy is
 *     kept. One we wrote while rewards were claimed is set aside and written again ({@link #outdated}). Config {@code compat.ftbQuestsChapter} turns it off.</li>
 * </ul>
 * Volume Two's quests are invisible until they are done, whoever looks; the tracker has each when the story gets near it.
 * Titles and text are written in English from our own lang file (inline titles, which FTB Quests moves into its lang
 * files the first time someone edits the chapter in game).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FtbQuestsChapter {
    public static final String FILE = "heroes_evolved";
    private FtbQuestsChapter() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void aboutToStart(ServerAboutToStartEvent event) {
        if (!ModList.get().isLoaded("ftbquests") || !HeroesEvolvedConfig.COMMON.ftbQuestsChapter.get()) return;
        write(FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests/chapters/" + FILE + ".snbt"));
    }

    /** Writes the chapter to {@code file} if it isn't there; true if it was written. */
    public static boolean write(Path file) {
        try {
            if (Files.exists(file)) {
                if (!outdated(Files.readString(file, StandardCharsets.UTF_8))) return false;
                Files.move(file, file.resolveSibling(file.getFileName() + ".old"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, snbt(), StandardCharsets.UTF_8);
            HeroesEvolved.LOGGER.info("Wrote the Heroes Evolved chapter for FTB Quests: {}", file);
            return true;
        } catch (Exception e) {
            HeroesEvolved.LOGGER.warn("Could not write the Heroes Evolved chapter for FTB Quests", e);
            return false;
        }
    }

    /** Whether {@code chapter} is one of ours as we wrote it before January 2027, with rewards to claim. (FTB Quests takes the text out of a chapter the first time somebody edits it.) */
    static boolean outdated(String chapter) { return chapter.contains("Claim it here or in your Journal; it is paid once."); }

    // ------------------------------------------------------------------
    // The chapter, in FTB's SNBT
    // ------------------------------------------------------------------

    /** The chapter file's text: the chapter, then a quest per objective, each part a row. */
    public static String snbt() {
        Map<String, String> lang = lang();
        StringBuilder out = new StringBuilder("{\n");
        line(out, 1, "default_hide_dependency_lines: false");
        line(out, 1, "default_quest_shape: \"\"");
        line(out, 1, "filename: " + quote(FILE));
        line(out, 1, "group: \"\"");
        line(out, 1, "icon: " + item("heroesevolved:eclipse_calendar", 1));
        line(out, 1, "id: " + quote(id("chapter")));
        line(out, 1, "order_index: 0");
        line(out, 1, "quest_links: [ ]");
        line(out, 1, "quests: [");
        Objectives.Part part = null;
        int column = 0, row = -1;
        for (Objectives.Objective o : Objectives.ALL) {
            if (o.part() != part) { part = o.part(); column = 0; row++; }
            List<String> description = List.of(
                    text(lang, "objective.heroesevolved.part." + part.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT),
                    "",
                    text(lang, "objective.heroesevolved." + o.id() + ".hint"),
                    "",
                    "Reward: " + rewards(lang, o) + ". It is paid the moment this is done.");
            line(out, 2, "{");
            line(out, 3, "description: [" + String.join(" ", description.stream().map(FtbQuestsChapter::quote).toList()) + "]");
            // The objective's own toast says what it paid; FTB's would be a second one for the same moment.
            line(out, 3, "disable_toast: true");
            line(out, 3, "icon: " + item(o.icon(), 1));
            line(out, 3, "id: " + quote(id("quest/" + o.id())));
            // (FTB shows one chapter to everybody: these would tell the story before it happens.)
            if (part.volumeTwo()) line(out, 3, "invisible: true");
            line(out, 3, "rewards: [ ]");
            line(out, 3, "subtitle: " + quote(text(lang, "objective.heroesevolved." + o.id() + ".hint")));
            line(out, 3, "tasks: [{");
            line(out, 4, "advancement: " + quote(Objectives.ADVANCEMENT.toString()));
            line(out, 4, "criterion: " + quote(o.id()));
            line(out, 4, "id: " + quote(id("task/" + o.id())));
            line(out, 4, "title: " + quote(text(lang, "objective.heroesevolved." + o.id())));
            line(out, 4, "type: \"advancement\"");
            line(out, 3, "}]");
            line(out, 3, "title: " + quote(text(lang, "objective.heroesevolved." + o.id())));
            line(out, 3, "x: " + (column * 1.5) + "d");
            line(out, 3, "y: " + (row * 2.0) + "d");
            line(out, 2, "}");
            column++;
        }
        line(out, 1, "]");
        line(out, 1, "title: \"Heroes Evolved\"");
        out.append("}\n");
        return out.toString();
    }

    /** A stable 16-digit hex id for FTB Quests, from what it names. */
    static String id(String what) {
        long hash = 0xcbf29ce484222325L;
        for (byte b : ("heroesevolved/ftbquests/" + what).getBytes(StandardCharsets.UTF_8)) { hash ^= b & 0xff; hash *= 0x100000001b3L; }
        if (hash == 0) hash = 1;
        return String.format(java.util.Locale.ROOT, "%016X", hash);
    }

    private static String item(String id, int count) { return "{ count: " + count + ", id: " + quote(id) + " }"; }

    private static void line(StringBuilder out, int depth, String text) { out.append("\t".repeat(depth)).append(text).append('\n'); }

    static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    /** "8 Bread, 16 Torch, 20 experience", in English whatever the server's language. */
    static String rewards(Map<String, String> lang, Objectives.Objective o) {
        StringBuilder out = new StringBuilder();
        for (Objectives.Reward reward : o.rewards()) {
            ItemStack stack = reward.stack();
            if (stack.isEmpty()) continue;
            if (!out.isEmpty()) out.append(", ");
            String key = stack.getDescriptionId();
            out.append(reward.count()).append(' ').append(lang.getOrDefault(key, Language.getInstance().getOrDefault(key)));
        }
        if (o.xp() > 0) out.append(out.isEmpty() ? "" : ", ").append(o.xp()).append(" experience");
        return out.toString();
    }

    private static String text(Map<String, String> lang, String key) { return lang.getOrDefault(key, key); }

    /** Our own English text, read from the jar (a dedicated server has no client language loaded). */
    public static Map<String, String> lang() {
        Map<String, String> out = new HashMap<>();
        try (var stream = FtbQuestsChapter.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json")) {
            if (stream == null) return out;
            JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var entry : json.entrySet()) out.put(entry.getKey(), entry.getValue().getAsString());
        } catch (Exception e) {
            HeroesEvolved.LOGGER.debug("Could not read our lang file for FTB Quests", e);
        }
        return out;
    }
}
