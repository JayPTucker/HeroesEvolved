package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The machines the Helixite ladder unlocks against Starfall (Trello #250): the Fallfinder ({@link MeteorRadar}) and the Sky Shield ({@link MeteorDeflector}).
 * Both are {@link CellMachine}s: RF from any mod, a Corona Cell seated by hand, a live animation while they work.
 */
public final class HelixMachines {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroesEvolved.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HeroesEvolved.MOD_ID);

    public static final DeferredBlock<MeteorRadar.Block> METEOR_RADAR = BLOCKS.register("meteor_radar",
            () -> new MeteorRadar.Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4F, 6F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion().lightLevel(s -> s.getValue(CellMachine.ACTIVE) ? 5 : 0)));
    public static final DeferredBlock<MeteorDeflector.Block> METEOR_DEFLECTOR = BLOCKS.register("meteor_deflector",
            () -> new MeteorDeflector.Block(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(5F, 8F)
                    .requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(CellMachine.ACTIVE) ? 9 : 0)));

    public static final DeferredItem<BlockItem> METEOR_RADAR_ITEM = ITEMS.registerSimpleBlockItem(METEOR_RADAR,
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> METEOR_DEFLECTOR_ITEM = ITEMS.registerSimpleBlockItem(METEOR_DEFLECTOR,
            new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MeteorRadar.Entity>> RADAR_ENTITY =
            ENTITIES.register("meteor_radar", () -> BlockEntityType.Builder.of(MeteorRadar.Entity::new, METEOR_RADAR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MeteorDeflector.Entity>> DEFLECTOR_ENTITY =
            ENTITIES.register("meteor_deflector", () -> BlockEntityType.Builder.of(MeteorDeflector.Entity::new, METEOR_DEFLECTOR.get()).build(null));

    private HelixMachines() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(HelixMachines::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, RADAR_ENTITY.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, DEFLECTOR_ENTITY.get(), (entity, side) -> entity.energy());
    }

    public static void tab(CreativeModeTab.Output output) {
        output.accept(METEOR_RADAR_ITEM.get());
        output.accept(METEOR_DEFLECTOR_ITEM.get());
    }
}
