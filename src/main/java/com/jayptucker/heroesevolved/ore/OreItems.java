package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.aerolite.AeroliteItems;
import com.mojang.serialization.Codec;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TintedGlassBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The new world's four ores (December 25, 2026) and everything made of them. Each ore is one rule, used again in every
 * thing made of it: <b>Polarite</b> pulls and steadies ({@link Polarity}), <b>Dayglass</b> is stored sunlight
 * ({@link Sunglass}), <b>Nightglass</b> shows only where there is no light, and hides what wears it ({@link Unlit}), and
 * <b>Ballast</b> is weight ({@link Weight}). A whole set of armour, or a core in a charged Eclipse Chestplate, gives the
 * ore's {@link Gift}.
 *
 * <p>The ores are placed only in the new world and its Nether ({@code heroesevolved:in_dimension}), so they are in no land
 * made before they were added. See docs/new-ores.md.
 */
public final class OreItems {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<PoiType> PLACES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, HeroesEvolved.MOD_ID);

    /** Which core a charged Eclipse Chestplate holds ({@link Gifts#core}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Gift>> CORE = COMPONENTS.registerComponentType("eclipse_core",
            b -> b.persistent(Gift.CODEC).networkSynchronized(Gift.STREAM_CODEC));
    /** The overworld's game time at which an Inheritance Core may save its wearer again. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> CORE_RESTS = COMPONENTS.registerComponentType("eclipse_core_rests",
            b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    /** A Polarite Magnet that is switched on. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ON = COMPONENTS.registerComponentType("magnet_on",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Where desert sand holds Dayglass, and fuses into more. */
    public static final TagKey<Biome> HAS_DAYGLASS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "has_dayglass"));

    // ------------------------------------------------------------------ in the ground

    public static final DeferredBlock<Block> POLARITE_ORE = BLOCKS.register("polarite_ore", () -> new DropExperienceBlock(UniformInt.of(1, 3),
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    /** Sand the sun's flashes fused. It holds still where the sand round it would fall. */
    public static final DeferredBlock<Block> DAYGLASS_ORE = BLOCKS.register("dayglass_ore", () -> new DropExperienceBlock(UniformInt.of(2, 5),
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.2F, 3).requiresCorrectToolForDrops().sound(SoundType.SAND).lightLevel(s -> 7)));
    /** Plain deepslate to look at, wherever any light falls on it ({@code client/ore/NightglassModel}). */
    public static final DeferredBlock<Block> NIGHTGLASS_ORE = BLOCKS.register("nightglass_ore", () -> new DropExperienceBlock(UniformInt.of(3, 7),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
    public static final DeferredBlock<Block> BALLAST_ORE = BLOCKS.register("ballast_ore", () -> new DropExperienceBlock(UniformInt.of(3, 7),
            BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_GOLD_ORE).strength(12, 1200)));

    // ------------------------------------------------------------------ made of them

    /** Steadies machines, redstone and Create round it when power falters ({@link Polarity#steady}). */
    public static final DeferredBlock<Block> POLARITE_BLOCK = BLOCKS.register("polarite_block", () -> new Block(
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DAYGLASS_BLOCK = BLOCKS.register("dayglass_block", () -> new TransparentBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).mapColor(MapColor.COLOR_YELLOW).strength(.8F, 6).lightLevel(s -> 9)));
    /** Glass no light gets through, like tinted glass. */
    public static final DeferredBlock<Block> NIGHTGLASS_BLOCK = BLOCKS.register("nightglass_block", () -> new TintedGlassBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.TINTED_GLASS).mapColor(MapColor.COLOR_BLACK).strength(.8F, 6)));
    public static final DeferredBlock<BallastBlock> BALLAST_BLOCK = BLOCKS.register("ballast_block", () -> new BallastBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK).mapColor(MapColor.TERRACOTTA_BLACK).strength(20, 1200)));
    public static final DeferredBlock<Block> LEAD_BLOCK = BLOCKS.register("lead_block", () -> new Block(
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).mapColor(MapColor.COLOR_GRAY).strength(4, 9)));
    public static final DeferredBlock<DaylightLampBlock> DAYLIGHT_LAMP = BLOCKS.register("daylight_lamp", () -> new DaylightLampBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5F, 6).sound(SoundType.AMETHYST).lightLevel(s -> 15)
                    .emissiveRendering((s, l, p) -> true)));
    public static final DeferredBlock<OneWayGlassBlock> ONE_WAY_GLASS = BLOCKS.register("one_way_glass", () -> new OneWayGlassBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).mapColor(MapColor.COLOR_BLACK).strength(.6F, 6)));

    public static final DeferredItem<BlockItem> POLARITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(POLARITE_ORE),
            DAYGLASS_ORE_ITEM = ITEMS.registerSimpleBlockItem(DAYGLASS_ORE), NIGHTGLASS_ORE_ITEM = ITEMS.registerSimpleBlockItem(NIGHTGLASS_ORE),
            BALLAST_ORE_ITEM = ITEMS.registerSimpleBlockItem(BALLAST_ORE, new Item.Properties().fireResistant());
    public static final DeferredItem<Item> RAW_POLARITE = ITEMS.registerSimpleItem("raw_polarite"), POLARITE_INGOT = ITEMS.registerSimpleItem("polarite_ingot"),
            DAYGLASS_SHARD = ITEMS.registerSimpleItem("dayglass_shard", new Item.Properties().rarity(Rarity.UNCOMMON)),
            NIGHTGLASS_SHARD = ITEMS.registerSimpleItem("nightglass_shard", new Item.Properties().rarity(Rarity.UNCOMMON)),
            RAW_BALLAST = ITEMS.registerSimpleItem("raw_ballast", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()),
            BALLAST_INGOT = ITEMS.registerSimpleItem("ballast_ingot", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<BlockItem> POLARITE_BLOCK_ITEM = told(POLARITE_BLOCK, new Item.Properties()),
            DAYGLASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(DAYGLASS_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON)),
            NIGHTGLASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(NIGHTGLASS_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON)),
            BALLAST_BLOCK_ITEM = told(BALLAST_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()),
            LEAD_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(LEAD_BLOCK),
            DAYLIGHT_LAMP_ITEM = told(DAYLIGHT_LAMP, new Item.Properties().rarity(Rarity.UNCOMMON)),
            ONE_WAY_GLASS_ITEM = told(ONE_WAY_GLASS, new Item.Properties());

    public static final DeferredItem<MagnetItem> POLARITE_MAGNET = ITEMS.register("polarite_magnet", () -> new MagnetItem(new Item.Properties().stacksTo(1)));

    // ------------------------------------------------------------------ worn

    /** Polarite armour is made straight from ingots: diamond's plates, a little less tough. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> POLARITE = material("polarite", 3, 8, 6, 3, 12, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(POLARITE_INGOT.get()), 1, 0),
            DAYGLASS = material("dayglass", 3, 8, 6, 3, 18, SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(DAYGLASS_SHARD.get()), 2.5F, 0),
            NIGHTGLASS = material("nightglass", 3, 8, 6, 3, 18, SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(NIGHTGLASS_SHARD.get()), 2.5F, 0),
            BALLAST = material("ballast", 4, 9, 7, 4, 12, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(BALLAST_INGOT.get()), 4, .25F);

    public static final List<DeferredItem<OreArmorItem>> POLARITE_ARMOR = set("polarite", POLARITE, Gift.POLARITE, 30),
            DAYGLASS_ARMOR = set("dayglass", DAYGLASS, Gift.DAYLIGHT, 35),
            NIGHTGLASS_ARMOR = set("nightglass", NIGHTGLASS, Gift.NIGHT, 35),
            BALLAST_ARMOR = set("ballast", BALLAST, Gift.WEIGHT, 42);
    public static final DeferredItem<CounterweightBootsItem> COUNTERWEIGHT_BOOTS = ITEMS.register("counterweight_boots", () -> new CounterweightBootsItem(
            AeroliteItems.MATERIAL, new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(AeroliteItems.DURABILITY)).fireResistant().rarity(Rarity.RARE)));

    /** The Eclipse Chestplate's cores, one an ore, and the one a ring of fire makes. The Inheritance Core ({@code ModItems}) is the sixth. */
    public static final DeferredItem<CoreItem> POLARITE_CORE = core("polarite_core", Gift.POLARITE), DAYGLASS_CORE = core("dayglass_core", Gift.DAYLIGHT),
            NIGHTGLASS_CORE = core("nightglass_core", Gift.NIGHT), BALLAST_CORE = core("ballast_core", Gift.WEIGHT),
            RINGFIRE_CORE = core("ringfire_core", Gift.RINGFIRE);

    // ------------------------------------------------------------------ found by where they stand

    /** Where each of these stands is kept by the game itself (points of interest), so nothing ever has to search for one. */
    public static final DeferredHolder<PoiType, PoiType> POLARITE_PLACE = place("polarite_block", POLARITE_BLOCK), LAMP_PLACE = place("daylight_lamp", DAYLIGHT_LAMP),
            BALLAST_PLACE = place("ballast_block", BALLAST_BLOCK);

    private OreItems() {}

    private static DeferredItem<BlockItem> told(DeferredBlock<? extends Block> block, Item.Properties properties) {
        return ITEMS.register(block.getId().getPath(), () -> new ToldBlockItem(block.get(), properties));
    }

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> material(String name, int head, int chest, int legs, int feet, int enchant, Holder<SoundEvent> sound,
                                                                         Supplier<Ingredient> mends, float toughness, float stands) {
        return MATERIALS.register(name, () -> new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
            m.put(ArmorItem.Type.HELMET, head); m.put(ArmorItem.Type.CHESTPLATE, chest); m.put(ArmorItem.Type.LEGGINGS, legs);
            m.put(ArmorItem.Type.BOOTS, feet); m.put(ArmorItem.Type.BODY, chest + 3);
        }), enchant, sound, mends, List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name))), toughness, stands));
    }

    private static List<DeferredItem<OreArmorItem>> set(String name, Holder<ArmorMaterial> material, Gift gift, int durability) {
        List<DeferredItem<OreArmorItem>> out = new ArrayList<>();
        for (ArmorItem.Type type : new ArmorItem.Type[] {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) {
            boolean fire = name.equals("ballast");
            out.add(ITEMS.register(name + "_" + type.getName(), () -> {
                Item.Properties p = new Item.Properties().durability(type.getDurability(durability)).rarity(name.equals("polarite") ? Rarity.COMMON : Rarity.UNCOMMON);
                return new OreArmorItem(material, type, gift, fire ? p.fireResistant() : p);
            }));
        }
        return List.copyOf(out);
    }

    private static DeferredItem<CoreItem> core(String name, Gift gift) {
        return ITEMS.register(name, () -> new CoreItem(gift, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));
    }

    private static DeferredHolder<PoiType, PoiType> place(String name, Supplier<? extends Block> block) {
        return PLACES.register(name, () -> new PoiType(Set.copyOf(block.get().getStateDefinition().getPossibleStates()), 0, 1));
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        BLOCKS.register(bus);
        MATERIALS.register(bus);
        ITEMS.register(bus);
        PLACES.register(bus);
    }

    /** Everything here, in the creative tab's order: each ore, then what is made of it. */
    public static List<ItemLike> all() {
        List<ItemLike> out = new ArrayList<>(List.of(POLARITE_ORE_ITEM, RAW_POLARITE, POLARITE_INGOT, POLARITE_BLOCK_ITEM, POLARITE_MAGNET));
        out.addAll(POLARITE_ARMOR);
        out.addAll(List.of(DAYGLASS_ORE_ITEM, DAYGLASS_SHARD, DAYGLASS_BLOCK_ITEM, DAYLIGHT_LAMP_ITEM));
        out.addAll(DAYGLASS_ARMOR);
        out.addAll(List.of(NIGHTGLASS_ORE_ITEM, NIGHTGLASS_SHARD, NIGHTGLASS_BLOCK_ITEM, ONE_WAY_GLASS_ITEM));
        out.addAll(NIGHTGLASS_ARMOR);
        out.addAll(List.of(BALLAST_ORE_ITEM, RAW_BALLAST, BALLAST_INGOT, BALLAST_BLOCK_ITEM));
        out.addAll(BALLAST_ARMOR);
        out.addAll(List.of(COUNTERWEIGHT_BOOTS, POLARITE_CORE, DAYGLASS_CORE, NIGHTGLASS_CORE, BALLAST_CORE, RINGFIRE_CORE, LEAD_BLOCK_ITEM));
        return out;
    }

    public static void tab(CreativeModeTab.Output output) { for (ItemLike item : all()) output.accept(item); }
}
