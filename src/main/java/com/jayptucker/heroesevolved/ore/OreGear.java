package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * What people make of the four ores besides armour and lamps ({@link OreItems}): Launch Pads ({@link LaunchPadBlock}), Dayglass
 * Arrows and Rounds ({@link DayglassArrow}, {@link DayglassRounds}), the Nightglass Panel and what it hides
 * ({@link HiddenCacheBlock}), the Ballast Hammer ({@link BallastHammerItem}) and three loaded syringes ({@link DoseItem}).
 */
public final class OreGear {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HeroesEvolved.MOD_ID);

    /** How many Dayglass Rounds are left in a gun. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ROUNDS = COMPONENTS.registerComponentType("dayglass_rounds",
            b -> b.persistent(Codec.intRange(0, DayglassRounds.MOST)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Heat stays out of them: see {@link DoseItem}. */
    public static final DeferredHolder<MobEffect, MobEffect> COOLED = EFFECTS.register("cooled", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x7FD6E8) {});

    public static final DeferredBlock<LaunchPadBlock> LAUNCH_PAD = BLOCKS.register("launch_pad", () -> new LaunchPadBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2, 6).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.NORMAL)));
    /** A chest behind a Nightglass Panel: it looks like the wall it is in ({@code client/ore/HiddenCacheModel}). It has no item of its own. */
    public static final DeferredBlock<HiddenCacheBlock> HIDDEN_CACHE = BLOCKS.register("hidden_cache", () -> new HiddenCacheBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2, 6).sound(SoundType.STONE).pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HiddenCacheBlock.Entity>> HIDDEN_CACHE_ENTITY = BLOCK_ENTITIES.register("hidden_cache",
            () -> BlockEntityType.Builder.of(HiddenCacheBlock.Entity::new, HIDDEN_CACHE.get()).build(null));

    public static final DeferredItem<BlockItem> LAUNCH_PAD_ITEM = ITEMS.register("launch_pad", () -> new ToldBlockItem(LAUNCH_PAD.get(), new Item.Properties()));
    public static final DeferredItem<NightglassPanelItem> NIGHTGLASS_PANEL = ITEMS.register("nightglass_panel", () -> new NightglassPanelItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<DayglassArrow.Ammo> DAYGLASS_ARROW = ITEMS.register("dayglass_arrow", () -> new DayglassArrow.Ammo(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<DayglassRounds> DAYGLASS_ROUNDS = ITEMS.register("dayglass_rounds", () -> new DayglassRounds(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BallastHammerItem> BALLAST_HAMMER = ITEMS.register("ballast_hammer", () -> new BallastHammerItem(BallastHammerItem.TIER,
            new Item.Properties().fireResistant().rarity(Rarity.RARE).attributes(DiggerItem.createAttributes(BallastHammerItem.TIER, 6, -3.2F))));
    public static final DeferredItem<DoseItem> SALINE_SYRINGE = dose("saline_syringe", DoseItem.Dose.SALINE), HEALING_SYRINGE = dose("healing_syringe", DoseItem.Dose.HEALING),
            STAMINA_SYRINGE = dose("stamina_syringe", DoseItem.Dose.STAMINA), COOLING_SYRINGE = dose("cooling_syringe", DoseItem.Dose.COOLING);

    public static final DeferredHolder<EntityType<?>, EntityType<DayglassArrow>> DAYGLASS_ARROW_ENTITY = ENTITIES.register("dayglass_arrow",
            id -> EntityType.Builder.<DayglassArrow>of(DayglassArrow::new, MobCategory.MISC).sized(.5F, .5F).eyeHeight(.13F).clientTrackingRange(4).updateInterval(20).build(id.toString()));

    private OreGear() {}

    private static DeferredItem<DoseItem> dose(String name, DoseItem.Dose dose) {
        return ITEMS.register(name, () -> new DoseItem(dose, new Item.Properties().stacksTo(16)));
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        EFFECTS.register(bus);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
    }

    /** Everything here a player can hold, in the creative tab's order. */
    public static List<ItemLike> all() {
        return List.of(LAUNCH_PAD_ITEM, DAYGLASS_ARROW, DAYGLASS_ROUNDS, NIGHTGLASS_PANEL, BALLAST_HAMMER, SALINE_SYRINGE, HEALING_SYRINGE, STAMINA_SYRINGE, COOLING_SYRINGE);
    }
}
