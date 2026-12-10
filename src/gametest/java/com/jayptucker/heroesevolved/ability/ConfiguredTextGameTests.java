package com.jayptucker.heroesevolved.ability;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.network.ConfiguredTextPayload;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.time.TimeFlow;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Descriptions name the numbers the server configures, not the ones typed into en_us.json (a tester's server set
 * Between Seconds to 32 blocks and the card still said 128). Each test changes the config and puts it back in the same
 * tick, in a batch of its own, so the tests beside it never see the change.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ConfiguredTextGameTests {
    private static final JsonObject LANG = lang();

    private static JsonObject lang() {
        try (var stream = ConfiguredText.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json")) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    /** The text as a player reads it: en_us.json's format with the configured values in. */
    private static String read(String key, Object... leading) {
        return Component.translatableWithFallback(key, LANG.get(key).getAsString(), ConfiguredText.args(key, leading)).getString();
    }

    private static Object[] guideKeys() {
        Object[] keys = new Object[14];
        for (int i = 0; i < keys.length; i++) keys[i] = "[key " + (i + 1) + "]";
        return keys;
    }

    @GameTest(template = "rewind_empty", batch = "configured_text.radius")
    public static void betweenSecondsCardShowsTheConfiguredRadius(GameTestHelper h) {
        var config = HeroesEvolvedConfig.COMMON;
        double radius = config.timeFieldRadius.get(), perception = config.timeFieldPerceptionRadius.get();
        TimeFlow.Reach reach = config.timeFieldReach.get();
        try {
            config.timeFieldReach.set(TimeFlow.Reach.AREA);
            config.timeFieldRadius.set(32D);
            config.timeFieldPerceptionRadius.set(40D);
            String card = read("action.heroesevolved.time_slow.desc");
            h.assertTrue(card.startsWith("Slow time within 32 blocks of the spot where you cast it") && !card.contains("128"),
                    "Between Seconds' card names the server's 32 blocks, not 128: " + card);
            h.assertTrue(read("action.heroesevolved.time_stop.desc").startsWith("Stop time within 32 blocks"), "Still World's too");
            h.assertTrue(read("guide.heroesevolved.trouble.5", guideKeys()).contains("32 blocks in every direction"),
                    "and the Guide's help for someone caught in one");
            h.assertTrue(read("action.heroesevolved.superspeed_perception.desc").contains("within 40 blocks of where you started it")
                    && SkillCatalog.find("superspeed", "superspeed_perception").orElseThrow().description().contains("within 40 blocks"),
                    "Perception's card and its skill node name its own size");

            config.timeFieldReach.set(TimeFlow.Reach.SERVER);
            h.assertTrue(read("action.heroesevolved.time_slow.desc").startsWith("Slow time across the whole server,"),
                    "A server-wide reach says so instead of a size");
            h.succeed();
        } finally {
            config.timeFieldReach.set(reach);
            config.timeFieldRadius.set(radius);
            config.timeFieldPerceptionRadius.set(perception);
        }
    }

    @GameTest(template = "rewind_empty", batch = "configured_text.remote")
    public static void aRemoteClientReadsTheServersNumbers(GameTestHelper h) {
        var config = HeroesEvolvedConfig.COMMON;
        double radius = config.timeFieldRadius.get();
        try {
            // The server works out its numbers and sends them; the payload carries them whole.
            config.timeFieldRadius.set(32D);
            Map<String, String> sent = ConfiguredText.compute();
            h.assertTrue(sent.get("time.fieldRadius").contains("32 blocks"), "The server's value: " + sent.get("time.fieldRadius"));
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            ConfiguredTextPayload.STREAM_CODEC.encode(buffer, new ConfiguredTextPayload(sent));
            Map<String, String> arrived = ConfiguredTextPayload.STREAM_CODEC.decode(buffer).values();
            h.assertTrue(arrived.equals(sent), "The payload carries every value unchanged");

            // A client whose own config file still says 128 reads the server's 32 once it arrives.
            config.timeFieldRadius.set(128D);
            ConfiguredText.receive(arrived);
            String card = read("action.heroesevolved.time_slow.desc");
            h.assertTrue(card.contains("within 32 blocks") && !card.contains("128"), "The client reads what the server sent: " + card);

            // The card header's held drain follows the server's cost scale too, not the client's file.
            Map<String, String> doubled = new HashMap<>(arrived);
            doubled.put(ConfiguredText.COST_SCALE.name(), "2");
            ConfiguredText.receive(doubled);
            h.assertTrue(PowerBalance.describe("time_slow", 20).equals("20 + 10/s stamina"),
                    "A doubled cost scale doubles the header's drain: " + PowerBalance.describe("time_slow", 20));
            h.succeed();
        } finally {
            ConfiguredText.receive(Map.of());
            config.timeFieldRadius.set(radius);
        }
    }

    @GameTest(template = "rewind_empty", batch = "configured_text.world")
    public static void worldNumbersFollowTheConfig(GameTestHelper h) {
        var config = HeroesEvolvedConfig.COMMON;
        int interval = config.eclipseIntervalDays.get(), notice = config.sylarNoticePowerLevel.get(), second = config.timeSecondSelfSeconds.get();
        double strength = config.mobLevelScalingStrength.get(), cost = config.staminaCostScale.get();
        try {
            config.eclipseIntervalDays.set(7);
            config.sylarNoticePowerLevel.set(6);
            config.timeSecondSelfSeconds.set(90);
            config.mobLevelScalingStrength.set(0.5D);
            config.staminaCostScale.set(2D);
            h.assertTrue(read("guide.heroesevolved.world.8", guideKeys()).startsWith("An Eclipse comes every 7 days at noon"), "Eclipse interval");
            h.assertTrue(read("guide.heroesevolved.watched.1", guideKeys()).startsWith("Once your power reaches Power Level 6"), "Sylar notices");
            h.assertTrue(read("action.heroesevolved.time_second_self.desc").contains("for 90 seconds"), "The Other You's time");
            String growth = read("guide.heroesevolved.growth.9", guideKeys());
            h.assertTrue(growth.contains("at Level 10 it has 25% more health and hits 12.5% harder, at Level 20 50% more health and hits 25% harder"),
                    "Mob scaling at half strength: " + growth);
            h.assertTrue(read("action.heroesevolved.time_slow.desc").contains("for 6, 8 and 10 stamina a second"),
                    "A held drain doubles with the cost scale (Slow, Slower, Slowest)");
            h.succeed();
        } finally {
            config.eclipseIntervalDays.set(interval);
            config.sylarNoticePowerLevel.set(notice);
            config.timeSecondSelfSeconds.set(second);
            config.mobLevelScalingStrength.set(strength);
            config.staminaCostScale.set(cost);
        }
    }

    /** Every filled text formats with nothing left over: each placeholder has its value and each value a place. */
    @GameTest(template = "rewind_empty", batch = "configured_text.all")
    public static void everyFilledTextFormatsWhole(GameTestHelper h) {
        for (var entry : ConfiguredText.args().entrySet()) {
            String key = entry.getKey();
            String text;
            if (LANG.has(key)) {
                text = read(key, key.startsWith("guide.heroesevolved.") ? guideKeys() : new Object[0]);
            } else {
                String power = key.substring(0, key.indexOf('_'));
                text = SkillCatalog.find(power, key).map(SkillCatalog.Node::description).orElse(null);
                h.assertTrue(text != null, "No text or skill node for " + key);
            }
            h.assertTrue(!text.matches("(?s).*%(\\d+\\$)?s.*"), key + " has a placeholder left: " + text);
            for (var value : entry.getValue()) {
                String shown = ConfiguredText.get(value);
                h.assertTrue(!shown.equals("?") && text.contains(shown), key + " shows " + value.name() + " (" + shown + "): " + text);
            }
        }
        h.succeed();
    }
}
