package com.jayptucker.heroesevolved.registry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.FrostConstructBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.LabBlock;
import com.jayptucker.heroesevolved.formula.SynthesisStationBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Placeable blocks. Helixite is a deep, faintly glowing crystal ore: the
 * mineral the Formula laboratory is built from. See docs/pyrokinesis.md and docs/formula.md.
 */
public final class ModBlocks {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HeroesEvolved.MOD_ID);

    public static final DeferredBlock<FrostConstructBlock> FROST_CONSTRUCT = BLOCKS.register("frost_construct",
            () -> new FrostConstructBlock(BlockBehaviour.Properties.of().strength(.8F).sound(SoundType.GLASS)
                    .noOcclusion().noLootTable()));

    /** Stone that's had too much let down into it ({@code radiation/GlowingSlagBlock}). It never cools. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.radiation.GlowingSlagBlock> GLOWING_SLAG = BLOCKS.register("glowing_slag",
            () -> new com.jayptucker.heroesevolved.radiation.GlowingSlagBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE)
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_ORANGE).lightLevel(state -> 15)));

    /** Veins form between Y -64 and 0, so most generate in deepslate; the stone variant appears near Y 0. */
    public static final DeferredBlock<DropExperienceBlock> HELIXITE_ORE = BLOCKS.register("helixite_ore",
            () -> new DropExperienceBlock(UniformInt.of(4, 8), BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_ORE)
                    .lightLevel(state -> 3).sound(SoundType.AMETHYST)));

    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_HELIXITE_ORE = BLOCKS.register("deepslate_helixite_ore",
            () -> new DropExperienceBlock(UniformInt.of(4, 8), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)
                    .lightLevel(state -> 3).sound(SoundType.AMETHYST)));

    /**
     * Helixite fallen from the sky on a starfall night ({@code meteor/Meteors}): a glowing lump at the bottom of a
     * meteor's crater, richer than the ore.
     */
    public static final DeferredBlock<DropExperienceBlock> HELIXITE_METEORITE = BLOCKS.register("helixite_meteorite",
            () -> new DropExperienceBlock(UniformInt.of(5, 10), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)
                    .lightLevel(state -> 9).emissiveRendering((state, level, pos) -> true).sound(SoundType.AMETHYST)));

    /**
     * Aerolite ore: End stone threaded with pearl-violet crystal, found only in the new world's End
     * ({@code aerolite/InDimensionFilter}). As hard as ancient debris; needs a diamond pickaxe. See docs/aerolite.md.
     */
    public static final DeferredBlock<com.jayptucker.heroesevolved.aerolite.AeroliteOreBlock> AEROLITE_ORE = BLOCKS.register("aerolite_ore",
            () -> new com.jayptucker.heroesevolved.aerolite.AeroliteOreBlock(UniformInt.of(3, 7),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).strength(30F, 1200F).requiresCorrectToolForDrops()
                            .lightLevel(state -> 3).sound(SoundType.CALCITE)));

    /** A Block of Aerolite: the lift (aerolite/AeroliteLift). Six blocks of lift for each block stacked, up to 48. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.aerolite.AeroliteBlock> AEROLITE_BLOCK = BLOCKS.register("aerolite_block",
            () -> new com.jayptucker.heroesevolved.aerolite.AeroliteBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK)
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).lightLevel(state -> 5)
                    .sound(SoundType.AMETHYST)));

    /** A length of steel I-beam in red primer: the picture house in the new world's first town is framed in it. */
    public static final DeferredBlock<GirderBlock> GIRDER = BLOCKS.register("girder",
            () -> new GirderBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_RED)
                    .strength(3, 6).requiresCorrectToolForDrops().noOcclusion().sound(SoundType.METAL)));

    /** The iron door of Noonday's reactor room, which only shuts from the inside, and its gauges: nothing breaks it, and nobody can have it. */
    public static final DeferredBlock<NoonIronworkBlock> NOON_IRONWORK = BLOCKS.register("noon_ironwork",
            () -> new NoonIronworkBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(-1, 3_600_000).noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).sound(SoundType.NETHERITE_BLOCK)));

    /** Where a relay station's mast is plugged in, at its foot: nothing breaks it, and nobody can have it. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.turning.MastSocket.Block> MAST_SOCKET = BLOCKS.register("mast_socket",
            () -> new com.jayptucker.heroesevolved.turning.MastSocket.Block(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(-1, 3_600_000).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.jayptucker.heroesevolved.turning.MastSocket.TURNED) ? 9 : state.getValue(com.jayptucker.heroesevolved.turning.MastSocket.GAUGE))));

    /** Spins Regeneration blood into the Formula's catalyst. Built with Helixite. */
    public static final DeferredBlock<LabBlock> CENTRIFUGE = BLOCKS.register("centrifuge",
            () -> new LabBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).noOcclusion().lightLevel(state -> state.getValue(LabBlock.LIT) ? 5 : 0), true));

    /** A brewing-stand-style bench that turns saline, Helixite and catalyst into the Formula. */
    public static final DeferredBlock<LabBlock> SYNTHESIS_STATION = BLOCKS.register("synthesis_station",
            () -> new LabBlock(BlockBehaviour.Properties.of().strength(2.5F).requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(state -> state.getValue(LabBlock.LIT) ? 7 : 2), false));

    /** A two-block stasis pod: the bunker's sleepers wake in these, and players can build their own. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock> CRYOCHAMBER = BLOCKS.register("cryochamber",
            () -> new com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock(BlockBehaviour.Properties.of().strength(3F, 6F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion().lightLevel(state -> 7)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));

    /** A rotating red alarm light. The stasis bunker's turn from the moment a sleeper wakes. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlock> ALARM_BEACON = BLOCKS.register("alarm_beacon",
            () -> new com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlock(BlockBehaviour.Properties.of().strength(1.5F, 3F)
                    .sound(SoundType.LANTERN).noOcclusion()
                    .lightLevel(state -> state.getValue(com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlock.LIT)
                            ? com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlock.LIGHT : 0)));

    /** A pylon that burns Forge Energy to hold a sphere in which no power answers. See docs/ability-dampener.md. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock> ABILITY_DAMPENER = BLOCKS.register("ability_dampener",
            () -> new com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock(BlockBehaviour.Properties.of().strength(4F, 8F)
                    .requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                    .lightLevel(state -> state.getValue(com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock.ACTIVE) ? 6 : 0)));

    /** Burns Forge Energy to hold a wall round itself that only True Blue breaks. See docs/force-field.md. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlock> FORCE_FIELD_GENERATOR = BLOCKS.register("force_field_generator",
            () -> new com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlock(BlockBehaviour.Properties.of().strength(6F, 1200F)
                    .requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlock.ACTIVE) ? 11 : 0)));

    /** A page that hangs on a wall and keeps the Eclipse's cycle (Trello #294). See docs/eclipse.md, "The Eclipse Calendar". */
    public static final DeferredBlock<com.jayptucker.heroesevolved.events.EclipseCalendarBlock> ECLIPSE_CALENDAR = BLOCKS.register("eclipse_calendar",
            () -> new com.jayptucker.heroesevolved.events.EclipseCalendarBlock(BlockBehaviour.Properties.of().strength(0.4F)
                    .sound(SoundType.WOOL).noCollission().ignitedByLava()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** The Navigator's wall of photographs and string, in the freighter's last cabin (docs/relics-and-dungeons.md, "The chart room"). It has no item. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.landfalls.ChartBlock> LANDING_CHART = BLOCKS.register("landing_chart",
            () -> new com.jayptucker.heroesevolved.landfalls.ChartBlock(BlockBehaviour.Properties.of().strength(1).sound(SoundType.WOOD)
                    .noCollission().noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    /** What lies on the floors of Guynorman's lab in Chapter Two (town/LabWreck): a clock in pieces, in rows; dried blood; broken plates and paper. They have no items. */
    public static final DeferredBlock<com.jayptucker.heroesevolved.town.RemainsBlock> CLOCK_PARTS = remains("clock_parts", SoundType.CHAIN),
            DRIED_BLOOD = remains("dried_blood", SoundType.WOOL), FLOOR_LITTER = remains("floor_litter", SoundType.DECORATED_POT_CRACKED);
    private static DeferredBlock<com.jayptucker.heroesevolved.town.RemainsBlock> remains(String id, SoundType sound) {
        return BLOCKS.register(id, () -> new com.jayptucker.heroesevolved.town.RemainsBlock(BlockBehaviour.Properties.of().instabreak().sound(sound)
                .noCollission().noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CentrifugeBlockEntity>> CENTRIFUGE_ENTITY =
            BLOCK_ENTITIES.register("centrifuge", () -> BlockEntityType.Builder.of(CentrifugeBlockEntity::new, CENTRIFUGE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SynthesisStationBlockEntity>> SYNTHESIS_STATION_ENTITY =
            BLOCK_ENTITIES.register("synthesis_station", () -> BlockEntityType.Builder.of(SynthesisStationBlockEntity::new, SYNTHESIS_STATION.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlockEntity>> ALARM_BEACON_ENTITY =
            BLOCK_ENTITIES.register("alarm_beacon", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlockEntity::new, ALARM_BEACON.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.story.bunker.CryoChamberBlockEntity>> CRYOCHAMBER_ENTITY =
            BLOCK_ENTITIES.register("cryochamber", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.story.bunker.CryoChamberBlockEntity::new, CRYOCHAMBER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity>> ABILITY_DAMPENER_ENTITY =
            BLOCK_ENTITIES.register("ability_dampener", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity::new, ABILITY_DAMPENER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity>> FORCE_FIELD_GENERATOR_ENTITY =
            BLOCK_ENTITIES.register("force_field_generator", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity::new, FORCE_FIELD_GENERATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity>> SUIT_FABRICATOR_ENTITY =
            BLOCK_ENTITIES.register("suit_fabricator", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity::new, com.jayptucker.heroesevolved.hazard.SuitItems.SUIT_FABRICATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity>> ECLIPSE_CALENDAR_ENTITY =
            BLOCK_ENTITIES.register("eclipse_calendar", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity::new, ECLIPSE_CALENDAR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.turning.MastSocket.Entity>> MAST_SOCKET_ENTITY =
            BLOCK_ENTITIES.register("mast_socket", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.turning.MastSocket.Entity::new, MAST_SOCKET.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.jayptucker.heroesevolved.landfalls.ChartBlockEntity>> LANDING_CHART_ENTITY =
            BLOCK_ENTITIES.register("landing_chart", () -> BlockEntityType.Builder.of(
                    com.jayptucker.heroesevolved.landfalls.ChartBlockEntity::new, LANDING_CHART.get()).build(null));

    private ModBlocks() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(ModBlocks::capabilities);
    }

    /** Pipes and other mods see the same sided slots as hoppers. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CENTRIFUGE_ENTITY.get(), SidedInvWrapper::new);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SYNTHESIS_STATION_ENTITY.get(), SidedInvWrapper::new);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SUIT_FABRICATOR_ENTITY.get(), SidedInvWrapper::new);
        // The lab machines take RF from any side and give none back (helix/MachinePower).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CENTRIFUGE_ENTITY.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SYNTHESIS_STATION_ENTITY.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SUIT_FABRICATOR_ENTITY.get(), (entity, side) -> entity.energy());
        // A relay station's mast takes it from any side, until it is turned (turning/MastSocket).
        // Either half of a pod takes a cable; its battery is in the lower.
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) -> {
            var pod = com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.pod(level, state, pos);
            return pod == null ? null : pod.energy();
        }, CRYOCHAMBER.get());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MAST_SOCKET_ENTITY.get(), (entity, side) -> entity.energy());
        // The Ability Dampener takes Forge Energy from any side, and gives it to a Nullifier (or an EMP).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ABILITY_DAMPENER_ENTITY.get(), (entity, side) -> entity.energy());
        // The Force Field Generator takes it from any side and gives none back.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FORCE_FIELD_GENERATOR_ENTITY.get(), (entity, side) -> entity.energy());
        com.jayptucker.heroesevolved.dampener.Nullifier.capabilities(event);
    }
}
