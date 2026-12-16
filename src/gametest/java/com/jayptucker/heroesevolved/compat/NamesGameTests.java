package com.jayptucker.heroesevolved.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Everything the mod registers has its English name (December 2026). A missing name never shows in a log: the player
 * just reads the raw key in their inventory, in JEI and Jade, in a death message or on a painting.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NamesGameTests {
    private static JsonObject lang() {
        try (var stream = NamesGameTests.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json")) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private static <T> void need(Registry<T> registry, Function<T, String> key, JsonObject lang, List<String> missing) {
        for (var entry : registry.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (!id.getNamespace().equals(HeroesEvolved.MOD_ID)) continue;
            String k = key.apply(entry.getValue());
            if (!lang.has(k)) missing.add(k);
        }
    }

    @GameTest(template = "rewind_empty", batch = "compat.names")
    public static void everythingRegisteredHasAnEnglishName(GameTestHelper helper) {
        JsonObject lang = lang();
        List<String> missing = new ArrayList<>();
        need(BuiltInRegistries.ITEM, item -> item.getDescriptionId(), lang, missing);
        need(BuiltInRegistries.BLOCK, block -> block.getDescriptionId(), lang, missing);
        need(BuiltInRegistries.ENTITY_TYPE, type -> type.getDescriptionId(), lang, missing);
        need(BuiltInRegistries.MOB_EFFECT, effect -> effect.getDescriptionId(), lang, missing);
        need(AbilityRegistry.ABILITIES, ability -> "ability.heroesevolved." + AbilityRegistry.ABILITIES.getKey(ability).getPath(), lang, missing);
        var access = helper.getLevel().registryAccess();
        need(access.registryOrThrow(Registries.DAMAGE_TYPE), type -> "death.attack." + type.msgId(), lang, missing);
        var paintings = access.registryOrThrow(Registries.PAINTING_VARIANT);
        need(paintings, variant -> Util.makeDescriptionId("painting", paintings.getKey(variant)) + ".title", lang, missing);
        need(paintings, variant -> Util.makeDescriptionId("painting", paintings.getKey(variant)) + ".author", lang, missing);
        // A death message can come from vanilla's own text, which en_us.json does not repeat.
        missing.removeIf(k -> k.startsWith("death.attack.") && net.minecraft.locale.Language.getInstance().has(k));
        helper.assertTrue(missing.isEmpty(), missing.size() + " names missing from en_us.json: " + missing);
        helper.succeed();
    }

    /**
     * compat.md's checklist: every item is in a creative tab, or tagged {@code c:hidden_from_recipe_viewers} because it
     * can't be had. One in neither is missing from creative mode and JEI, or shows in JEI with no way to get it.
     */
    @GameTest(template = "rewind_empty", batch = "compat.names")
    public static void everyItemIsInATabOrHiddenOnPurpose(GameTestHelper helper) {
        var level = helper.getLevel();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        java.util.Set<net.minecraft.world.item.Item> shown = new java.util.HashSet<>();
        for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB)
            for (var stack : tab.getDisplayItems()) shown.add(stack.getItem());
        var hidden = net.minecraft.tags.TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));
        List<String> neither = new ArrayList<>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (!id.getNamespace().equals(HeroesEvolved.MOD_ID)) continue;
            var item = entry.getValue();
            if (!shown.contains(item) && !item.builtInRegistryHolder().is(hidden)) neither.add(id.getPath());
        }
        helper.assertTrue(neither.isEmpty(), neither.size() + " items in no creative tab and not hidden: " + neither);
        helper.succeed();
    }
}
