package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a Synthesis Station makes: the one list {@code formula/SynthesisStationBlockEntity} brews from, and its screen and JEI show.
 * The Formula and the Shanti strain, from a bottle of water up. In a bottle, saline and an ore make a flask to throw
 * ({@link Flasks}); in a syringe, saline takes a dose ({@link DoseItem}); and an ore left in saline long enough grows: one becomes
 * two ({@link #GROWS}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Brews {
    /** How long an ore takes to grow: five minutes, against a brew's twenty seconds. */
    public static final int GROWING = 6000, BREWING = 400;
    /** What grows: this mod's ores, as what they are smelted or broken into. A pack can add to it. */
    public static final TagKey<Item> GROWS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "grows_in_saline"));

    /** {@code bottle} goes in one of the three below; {@code with} is the one thing on top that turns all three. {@code makes} is empty where an ore only grows. */
    public record Brew(Ingredient bottle, Ingredient with, ItemStack makes, int count, int ticks) {
        /** What {@code bottle} is once {@code with} has gone into it. */
        public ItemStack of(ItemStack bottle, ItemStack with) {
            if (makes.isEmpty()) return bottle.copyWithCount(count);
            ItemStack out = makes.copyWithCount(count);
            // A vial of the Formula stays as pure as the blood in it was.
            if (out.is(ModItems.FORMULA_VIAL.get())) out.set(ModItems.BLOOD_PURITY.get(), with.get(ModItems.BLOOD_PURITY.get()));
            return out;
        }
    }

    private static List<Brew> brews;

    private Brews() {}

    public static List<Brew> all() {
        if (brews != null) return brews;
        List<Brew> list = new ArrayList<>();
        ItemLike saline = ModItems.BUFFERED_SALINE.get(), syringe = OreGear.SALINE_SYRINGE.get(), compound = ModItems.UNSTABLE_COMPOUND.get();
        list.add(new Brew(DataComponentIngredient.of(false, DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER), Items.POTION), Ingredient.of(Items.BONE_MEAL), new ItemStack(saline), 1, BREWING));
        add(list, saline, ModItems.HELIXITE_SHARD.get(), compound);
        add(list, compound, ModItems.ISOLATED_CATALYST.get(), ModItems.FORMULA_VIAL.get());
        // The Shanti strain: the compound turned against the body. Its cure is regenerating blood in saline.
        add(list, compound, Items.FERMENTED_SPIDER_EYE, ModItems.SHANTI_STRAIN.get());
        add(list, saline, ModItems.ISOLATED_CATALYST.get(), ModItems.SHANTI_CURE.get());
        add(list, saline, OreItems.DAYGLASS_SHARD.get(), Flasks.Kind.DAYGLASS.item());
        add(list, saline, OreItems.NIGHTGLASS_SHARD.get(), Flasks.Kind.NIGHTGLASS.item());
        add(list, saline, OreItems.BALLAST_INGOT.get(), Flasks.Kind.BALLAST.item());
        add(list, saline, OreItems.POLARITE_INGOT.get(), Flasks.Kind.POLARITE.item());
        add(list, ModItems.EMPTY_SYRINGE.get(), saline, syringe);
        add(list, syringe, Items.GLISTERING_MELON_SLICE, OreGear.HEALING_SYRINGE.get());
        add(list, syringe, Items.GLOW_BERRIES, OreGear.STAMINA_SYRINGE.get());
        add(list, syringe, OreItems.NIGHTGLASS_SHARD.get(), OreGear.COOLING_SYRINGE.get());
        add(list, syringe, ModItems.FALLEN_LIGHT.get(), OreGear.OVERCHARGE_SYRINGE.get());
        add(list, syringe, Items.EXPERIENCE_BOTTLE, OreGear.PRACTICE_SYRINGE.get());
        add(list, syringe, Items.GOLDEN_APPLE, OreGear.LAST_BREATH_SYRINGE.get());
        list.add(new Brew(Ingredient.of(GROWS), Ingredient.of(saline), ItemStack.EMPTY, 2, GROWING));
        return brews = List.copyOf(list);
    }

    private static void add(List<Brew> list, ItemLike bottle, ItemLike with, ItemLike makes) {
        list.add(new Brew(Ingredient.of(bottle), Ingredient.of(with), new ItemStack(makes), 1, BREWING));
    }

    /** The brew {@code bottle} and {@code with} make, or null. One of an ore grows; a stack in the slot doesn't. */
    public static @Nullable Brew of(ItemStack bottle, ItemStack with) {
        if (bottle.isEmpty() || with.isEmpty() || bottle.getCount() > 1) return null;
        for (Brew brew : all()) if (brew.bottle.test(bottle) && brew.with.test(with)) return brew;
        return null;
    }

    /** What grows is a tag's to say, and tags are read again with the packs. */
    @SubscribeEvent
    public static void tags(TagsUpdatedEvent event) { brews = null; }

    public static boolean bottle(ItemStack stack) {
        for (Brew brew : all()) if (brew.bottle.test(stack)) return true;
        return false;
    }

    public static boolean ingredient(ItemStack stack) {
        for (Brew brew : all()) if (brew.with.test(stack)) return true;
        return false;
    }
}
