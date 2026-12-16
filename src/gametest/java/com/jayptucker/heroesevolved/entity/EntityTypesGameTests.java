package com.jayptucker.heroesevolved.entity;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Every entity type the mod registers can be made (December 2026). A living one with no attributes registered crashes
 * in its constructor the first time the world spawns it, and an /summon of a type that can't be made does nothing, so
 * both are found here instead of in a player's world.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EntityTypesGameTests {
    @GameTest(template = "rewind_empty", batch = "entity.types")
    public static void everyEntityTypeCanBeMade(GameTestHelper helper) {
        List<String> broken = new ArrayList<>();
        int made = 0;
        for (var entry : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
            var id = entry.getKey().location();
            if (!id.getNamespace().equals(HeroesEvolved.MOD_ID)) continue;
            var type = entry.getValue();
            Entity e;
            try {
                e = type.create(helper.getLevel());
            } catch (Throwable t) {
                broken.add(id.getPath() + " (" + t + ")");
                continue;
            }
            if (e == null) {
                // Types that refuse a plain create are made by their own code (a player-like body, a part); not a fault.
                continue;
            }
            made++;
            if (e instanceof LivingEntity && !DefaultAttributes.hasSupplier(type)) broken.add(id.getPath() + " (no attributes)");
            e.discard();
        }
        helper.assertTrue(made > 0, "The mod's entity types were found");
        helper.assertTrue(broken.isEmpty(), broken.size() + " entity types can't be made: " + broken);
        helper.succeed();
    }
}
