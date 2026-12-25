package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.Util;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/**
 * Helixite in bulk, and what the Eclipse makes of it (Trello #248, December 2026). The ladder runs shard, Block of
 * Helixite, Helix Coil (the part every machine is built round), then Eclipsed Helixite: a block left under the open
 * sky through an Eclipse's totality drinks the corona ({@link EclipseCharging}). Eclipsed Helixite is the only store
 * of that light, and it makes Corona Cells (what every machine burns beside its RF) and Overcharged Coils (the best
 * machines' part). See docs/helixite.md.
 */
public final class HelixItems {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, HeroesEvolved.MOD_ID);

    /** A Corona Cell's charge, 0 to {@link CoronaCellItem#MAX}; an Eclipse armour piece's, 0 to its capacity. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CORONA =
            COMPONENTS.registerComponentType("corona", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, CoronaCellItem.MAX))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Nine shards pressed into a block: a faint teal glow, a beacon's base, and what the Eclipse charges. */
    public static final DeferredBlock<Block> HELIXITE_BLOCK = BLOCKS.register("helixite_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(5F, 6F)
                    .requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(state -> 6)));

    /** A Block of Helixite that drank an Eclipse's corona: white-gold in its seams. Made only by the Eclipse. */
    public static final DeferredBlock<Block> ECLIPSED_HELIXITE = BLOCKS.register("eclipsed_helixite",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(5F, 6F)
                    .requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(state -> 13)
                    .emissiveRendering((state, level, pos) -> true)));

    /** A Block of Helixite that drank a ring of fire instead: gold gone to red heat, ringed. Made only by a ring Eclipse, one in five. */
    public static final DeferredBlock<Block> RINGFIRE_HELIXITE = BLOCKS.register("ringfire_helixite",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(5F, 6F)
                    .requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(state -> 15)
                    .emissiveRendering((state, level, pos) -> true)));

    /** Glass with Helixite dust in it: a faint teal tint and a little light of its own. */
    public static final DeferredBlock<TransparentBlock> HELIXITE_GLASS = BLOCKS.register("helixite_glass",
            () -> new TransparentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).strength(0.6F, 3F)
                    .lightLevel(state -> 4).sound(SoundType.GLASS)));

    /** A caged lamp of Helixite round glowstone, its light slowly breathing. */
    public static final DeferredBlock<Block> HELIXITE_LAMP = BLOCKS.register("helixite_lamp",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.5F, 3F)
                    .sound(SoundType.AMETHYST).lightLevel(state -> 15).emissiveRendering((state, level, pos) -> true)));

    public static final DeferredItem<BlockItem> HELIXITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(HELIXITE_BLOCK,
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> ECLIPSED_HELIXITE_ITEM = ITEMS.registerSimpleBlockItem(ECLIPSED_HELIXITE,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> RINGFIRE_HELIXITE_ITEM = ITEMS.registerSimpleBlockItem(RINGFIRE_HELIXITE,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> HELIXITE_GLASS_ITEM = ITEMS.registerSimpleBlockItem(HELIXITE_GLASS);
    public static final DeferredItem<BlockItem> HELIXITE_LAMP_ITEM = ITEMS.registerSimpleBlockItem(HELIXITE_LAMP);

    /** A Helixite core wound in copper: the part every machine is built round. */
    public static final DeferredItem<Item> HELIX_COIL = ITEMS.registerSimpleItem("helix_coil",
            new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Two coils round Eclipsed Helixite: the best machines' part. */
    public static final DeferredItem<Item> OVERCHARGED_COIL = ITEMS.registerSimpleItem("overcharged_coil",
            new Item.Properties().rarity(Rarity.RARE));
    /** Eclipse light sealed in lead and glass: what our machines burn beside their RF. */
    public static final DeferredItem<CoronaCellItem> CORONA_CELL = ITEMS.register("corona_cell",
            () -> new CoronaCellItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** A Block of Helixite hammered flat between four lead ingots: what the Eclipse armour is plated with. */
    public static final DeferredItem<Item> HELIX_PLATE = ITEMS.registerSimpleItem("helix_plate",
            new Item.Properties().rarity(Rarity.UNCOMMON));

    /**
     * The Eclipse armour's material (Trello #247): netherite under Helix Plates, and it guards better than either (the user,
     * December 25, 2026: "+12 would be better" for the chestplate). A set comes to 30, the most armor the game counts, charged
     * or not; what its Corona adds is {@link EclipseArmour}, and its own Eclipse {@link Totality}.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ECLIPSE = MATERIALS.register("eclipse", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 4); m.put(ArmorItem.Type.LEGGINGS, 9);
                m.put(ArmorItem.Type.CHESTPLATE, 12); m.put(ArmorItem.Type.HELMET, 5); m.put(ArmorItem.Type.BODY, 14);
            }), 15, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(HELIX_PLATE.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eclipse"))),
            4F, 0.15F));

    public static final DeferredItem<EclipseArmourItem> ECLIPSE_HELM = eclipse("eclipse_helm", ArmorItem.Type.HELMET);
    public static final DeferredItem<EclipseArmourItem> ECLIPSE_CUIRASS = eclipse("eclipse_cuirass", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<EclipseArmourItem> ECLIPSE_GREAVES = eclipse("eclipse_greaves", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<EclipseArmourItem> ECLIPSE_SABATONS = eclipse("eclipse_sabatons", ArmorItem.Type.BOOTS);

    private static DeferredItem<EclipseArmourItem> eclipse(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new EclipseArmourItem(ECLIPSE, type,
                new Item.Properties().durability(type.getDurability(37)).fireResistant().rarity(Rarity.RARE)));
    }

    /** Card frames and black solar film: watch the Eclipse without the glare (EclipseGlasses). */
    public static final DeferredItem<EclipseGlasses> ECLIPSE_GLASSES = ITEMS.register("eclipse_glasses",
            () -> new EclipseGlasses(new Item.Properties().stacksTo(1)));

    /** Hears the nearest power trace (what, how far, which way, how old; never whose), a Corona a sweep. */
    public static final DeferredItem<TraceScannerItem> TRACE_SCANNER = ITEMS.register("trace_scanner",
            () -> new TraceScannerItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    private HelixItems() {}

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        MATERIALS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }

    /** The creative tab's Helixite rows: a full and an empty cell both, so each can be picked. */
    public static void tab(CreativeModeTab.Output output) {
        output.accept(HELIXITE_BLOCK_ITEM.get());
        output.accept(ECLIPSED_HELIXITE_ITEM.get());
        output.accept(RINGFIRE_HELIXITE_ITEM.get());
        output.accept(HELIXITE_GLASS_ITEM.get());
        output.accept(HELIXITE_LAMP_ITEM.get());
        output.accept(HELIX_COIL.get());
        output.accept(OVERCHARGED_COIL.get());
        output.accept(CoronaCellItem.full());
        output.accept(CoronaCellItem.empty());
        output.accept(ECLIPSE_GLASSES.get());
        output.accept(TRACE_SCANNER.get());
        output.accept(HELIX_PLATE.get());
        for (DeferredItem<EclipseArmourItem> piece : List.of(ECLIPSE_HELM, ECLIPSE_CUIRASS, ECLIPSE_GREAVES, ECLIPSE_SABATONS)) {
            output.accept(piece.get());
            output.accept(EclipseArmour.charged(piece.get()));
        }
    }
}
