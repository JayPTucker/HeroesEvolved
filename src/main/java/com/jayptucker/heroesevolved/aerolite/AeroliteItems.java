package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/**
 * Aerolite's gear, a tier past netherite, and what registers with it: the armour material and its equip sound, the
 * tool tier, and the ore's placement filter. The ore, the raw piece, the ingot and the block are in
 * {@code registry/ModBlocks} and {@code ModItems} ({@code AEROLITE_ORE}, {@code AEROLITE_BLOCK}, {@code RAW_AEROLITE},
 * {@code AEROLITE_INGOT}). Netherite and an Aerolite Ingot make each piece: tools at a smithing table, with no template
 * ({@code data/heroesevolved/recipe/aerolite_*_smithing.json}), armour at the Suit Fabricator ({@code hazard/SuitPatterns}). See
 * docs/aerolite.md.
 */
public final class AeroliteItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, HeroesEvolved.MOD_ID);

    /** {@code heroesevolved:in_dimension}: a placed feature's filter that passes only in one dimension. */
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<InDimensionFilter>> IN_DIMENSION =
            PLACEMENTS.register("in_dimension", () -> () -> InDimensionFilter.CODEC);

    /** The armour's own equip sound: a light clink or a crystal chime (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> EQUIP = SOUNDS.register("item.armor.equip_aerolite",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "item.armor.equip_aerolite")));

    /** Durability multiplier (netherite's is 37) and enchantability (netherite's 15). */
    public static final int DURABILITY = 40, ENCHANTABILITY = 18;
    /** Armour toughness per piece (netherite 3). Knockback resistance is none: it is light. */
    public static final float TOUGHNESS = 3.5F;

    /** Aerolite armour: 4/9/7/4 (netherite 3/8/6/3), toughness 3.5, no knockback resistance. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = MATERIALS.register("aerolite", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 4); m.put(ArmorItem.Type.LEGGINGS, 7);
                m.put(ArmorItem.Type.CHESTPLATE, 9); m.put(ArmorItem.Type.HELMET, 4); m.put(ArmorItem.Type.BODY, 13);
            }), ENCHANTABILITY, EQUIP, () -> Ingredient.of(ModItems.AEROLITE_INGOT.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aerolite"))),
            TOUGHNESS, 0F));

    /** The tool tier: 2,500 uses (netherite 2,031), speed 10 (9), +5 damage (+4), enchantability 18; mines what netherite mines. */
    public static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2500, 10F, 5F, ENCHANTABILITY,
            () -> Ingredient.of(ModItems.AEROLITE_INGOT.get()));

    /** Attack speeds: the sword and axe are quicker than netherite's (-2.4 and -3.0); the rest match it. */
    public static final float SWORD_SPEED = -2.2F, AXE_SPEED = -2.9F;

    public static final DeferredItem<AeroliteArmorItem> HELMET = armour("aerolite_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<AeroliteArmorItem> CHESTPLATE = armour("aerolite_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<AeroliteArmorItem> LEGGINGS = armour("aerolite_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<AeroliteArmorItem> BOOTS = armour("aerolite_boots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<AeroliteWeapons.Sword> SWORD = ITEMS.register("aerolite_sword",
            () -> new AeroliteWeapons.Sword(TIER, tool().attributes(SwordItem.createAttributes(TIER, 3, SWORD_SPEED))));
    public static final DeferredItem<PickaxeItem> PICKAXE = ITEMS.register("aerolite_pickaxe",
            () -> new PickaxeItem(TIER, tool().attributes(DiggerItem.createAttributes(TIER, 1F, -2.8F))));
    public static final DeferredItem<AeroliteWeapons.Axe> AXE = ITEMS.register("aerolite_axe",
            () -> new AeroliteWeapons.Axe(TIER, tool().attributes(DiggerItem.createAttributes(TIER, 5F, AXE_SPEED))));
    public static final DeferredItem<ShovelItem> SHOVEL = ITEMS.register("aerolite_shovel",
            () -> new ShovelItem(TIER, tool().attributes(DiggerItem.createAttributes(TIER, 1.5F, -3F))));
    /** A hoe hits for 1 whatever its tier, as in vanilla: its base cancels the tier's bonus. */
    public static final DeferredItem<HoeItem> HOE = ITEMS.register("aerolite_hoe",
            () -> new HoeItem(TIER, tool().attributes(DiggerItem.createAttributes(TIER, -5F, 0F))));

    /** Every piece, armour first, in the creative tab's order. */
    public static List<DeferredItem<? extends Item>> gear() {
        return List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS, SWORD, PICKAXE, AXE, SHOVEL, HOE);
    }

    private static Item.Properties tool() {
        return new Item.Properties().fireResistant().rarity(Rarity.UNCOMMON);
    }

    private static DeferredItem<AeroliteArmorItem> armour(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new AeroliteArmorItem(MATERIAL, type,
                new Item.Properties().durability(type.getDurability(DURABILITY)).fireResistant().rarity(Rarity.UNCOMMON)));
    }

    private AeroliteItems() {}

    public static void register(IEventBus modEventBus) {
        PLACEMENTS.register(modEventBus);
        SOUNDS.register(modEventBus);
        MATERIALS.register(modEventBus);
        ITEMS.register(modEventBus);
    }

    /** The creative tab's Aerolite rows: the ore and its materials, then the gear. */
    public static void tab(CreativeModeTab.Output output) {
        output.accept(ModItems.AEROLITE_ORE.get());
        output.accept(ModItems.RAW_AEROLITE.get());
        output.accept(ModItems.AEROLITE_INGOT.get());
        output.accept(ModItems.AEROLITE_BLOCK.get());
        for (DeferredItem<? extends Item> piece : gear()) output.accept(piece.get());
    }
}
