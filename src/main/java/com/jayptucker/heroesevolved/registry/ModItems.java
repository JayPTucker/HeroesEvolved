package com.jayptucker.heroesevolved.registry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.BloodPurity;
import com.jayptucker.heroesevolved.formula.BloodSampleItem;
import com.jayptucker.heroesevolved.formula.FormulaVialItem;
import com.jayptucker.heroesevolved.formula.PurityItem;
import com.jayptucker.heroesevolved.formula.SyringeItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items, their data components, the Drained effect and the mod's creative tab. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HeroesEvolved.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(HeroesEvolved.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, HeroesEvolved.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BloodPurity>> BLOOD_PURITY =
            COMPONENTS.registerComponentType("blood_purity", builder -> builder
                    .persistent(BloodPurity.CODEC).networkSynchronized(BloodPurity.STREAM_CODEC));

    /** Forge Energy kept in a broken Ability Dampener's item, so picking it up loses nothing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_ENERGY =
            COMPONENTS.registerComponentType("stored_energy", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Range Upgrades fitted to a broken Ability Dampener, kept in its item with its charge (Trello #226). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DAMPENER_UPGRADES =
            COMPONENTS.registerComponentType("dampener_upgrades", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** How far a broken Force Field Generator had been built up, kept in its item with its charge. See forcefield/FieldGeometry. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FIELD_LEVEL =
            COMPONENTS.registerComponentType("field_level", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** The first player an unstackable item belonged to, for a viber's Shift + Read the Vibe. See vibe/Belongings. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.jayptucker.heroesevolved.vibe.Belongings.Owner>> FIRST_OWNER =
            COMPONENTS.registerComponentType("first_owner", builder -> builder
                    .persistent(com.jayptucker.heroesevolved.vibe.Belongings.Owner.CODEC)
                    .networkSynchronized(com.jayptucker.heroesevolved.vibe.Belongings.Owner.STREAM_CODEC));

    /** What the Lighthouse Lens has stored of the sun, in thousandths of its bearer's bar (item/LighthouseLensItem). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_LIGHT =
            COMPONENTS.registerComponentType("stored_light", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Honeycomb rubbed on a thing: how many of an Entropy's touches it still shrugs off. See entropy/Wax. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WAXED =
            COMPONENTS.registerComponentType("waxed", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, 64)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Lead sewn into a piece of armour at a Suit Fabricator: it counts as a piece of a protective suit. See hazard/Suits. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> LEAD_LINED =
            COMPONENTS.registerComponentType("lead_lined", builder -> builder
                    .persistent(com.mojang.serialization.Codec.unit(net.minecraft.util.Unit.INSTANCE))
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /** A dampener round's hold: no power answers until it wears off. See dampener/Dampening. */
    public static final DeferredHolder<MobEffect, MobEffect> DAMPENED = EFFECTS.register("dampened",
            com.jayptucker.heroesevolved.dampener.Dampening.Effect::new);

    /** A gun fried by an electrokinetic's Dead Trigger: it won't fire or reload. See weapons/Jamming. */
    public static final DeferredHolder<MobEffect, MobEffect> JAMMED = EFFECTS.register("jammed",
            com.jayptucker.heroesevolved.weapons.Jamming.Effect::new);

    /** Drenched by a hydrokinetic: no fire, more from lightning, less from burns. See hydro/Soaked. */
    public static final DeferredHolder<MobEffect, MobEffect> SOAKED = EFFECTS.register("soaked",
            com.jayptucker.heroesevolved.hydro.Soaked::new);

    /** Amplified by red lightning (amplify/Amplification): stronger, cheaper, quicker powers. Level 0 a Surge, 1 an Overcharge. */
    public static final DeferredHolder<MobEffect, MobEffect> SUPERCHARGED = EFFECTS.register("supercharged",
            com.jayptucker.heroesevolved.amplify.Amplification.Effect::new);

    /** In the light of a ring of fire: hits harder, runs faster, cheaper and quicker powers. See events/Ringlight. */
    public static final DeferredHolder<MobEffect, MobEffect> RINGLIT = EFFECTS.register("ringlit",
            com.jayptucker.heroesevolved.events.Ringlight.Effect::new);

    /** After a forced draw: weakened, and a regenerating body cannot regrow until it wears off. */
    public static final DeferredHolder<MobEffect, MobEffect> DRAINED = EFFECTS.register("drained",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x7A1020) {});
    /** The Shanti strain: its amplifier is the stage (0 fever, 1 strain, 2 silenced). See formula/ShantiService. */
    public static final DeferredHolder<MobEffect, MobEffect> SHANTI = EFFECTS.register("shanti_strain",
            com.jayptucker.heroesevolved.formula.ShantiService.Effect::new);
    /** Induced Radioactivity's radiation: a stacking dose that burns from inside. See RadiationSickness. */
    public static final DeferredHolder<MobEffect, MobEffect> RADIATION_SICKNESS = EFFECTS.register("radiation_sickness",
            com.jayptucker.heroesevolved.radiation.RadiationSickness::new);
    /** A Company tranquilizer dose; three put a player under. See Tranquilizer. */
    public static final DeferredHolder<MobEffect, MobEffect> TRANQUILIZED = EFFECTS.register("tranquilized",
            com.jayptucker.heroesevolved.company.Tranquilizer::new);
    /** The Wither's Hunger Mark: its star drinks from you while it can see you. A boss curse (combat/BossLocks). */
    public static final DeferredHolder<MobEffect, MobEffect> HUNGERING = EFFECTS.register("hungering",
            () -> new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xA18AE4) {});
    /** The Living Seal's Riftbrand: while it sees you, the Seal drinks from you and mends. A boss curse (combat/BossLocks). */
    public static final DeferredHolder<MobEffect, MobEffect> RIFTBRAND = EFFECTS.register("riftbrand",
            () -> new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xA78AF2) {});

    public static final DeferredItem<Item> HELIXITE_SHARD = ITEMS.registerSimpleItem("helixite_shard",
            new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<?> HELIXITE_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.HELIXITE_ORE);
    public static final DeferredItem<?> DEEPSLATE_HELIXITE_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_HELIXITE_ORE);
    public static final DeferredItem<?> HELIXITE_METEORITE = ITEMS.registerSimpleBlockItem(ModBlocks.HELIXITE_METEORITE);
    public static final DeferredItem<?> GIRDER = ITEMS.registerSimpleBlockItem(ModBlocks.GIRDER);

    /** What a stack that burned on the way into the new world leaves (newworld/Burning). It feeds the ground: half as well as bone meal. */
    public static final DeferredItem<Item> ASH = ITEMS.register("ash", () -> new Item(new Item.Properties().fireResistant()) {
        @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
            net.minecraft.world.level.Level level = context.getLevel();
            net.minecraft.core.BlockPos pos = context.getClickedPos();
            if (!(level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock plant)
                    || !plant.isValidBonemealTarget(level, pos, level.getBlockState(pos))) return net.minecraft.world.InteractionResult.PASS;
            if (!level.isClientSide) {
                if (level.getRandom().nextBoolean() && net.minecraft.world.item.BoneMealItem.applyBonemeal(context.getItemInHand(), level, pos, context.getPlayer())) level.levelEvent(1505, pos, 15);
                else context.getItemInHand().consume(1, context.getPlayer());
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.SAND_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, .7F, 1.3F);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.add(Component.translatable("item.heroesevolved.ash.does").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable("item.heroesevolved.ash.lore").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
        }
    });

    /** Aerolite, End matter that falls up (aerolite/): dropped, these three rise and hover (AeroliteFloat). See docs/aerolite.md. */
    public static final DeferredItem<com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem> RAW_AEROLITE = ITEMS.register("raw_aerolite",
            () -> new com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));
    public static final DeferredItem<com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem> AEROLITE_INGOT = ITEMS.register("aerolite_ingot",
            () -> new com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> AEROLITE_ORE = ITEMS.register("aerolite_ore",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AEROLITE_ORE.get(), new Item.Properties().fireResistant()));
    public static final DeferredItem<com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem.Block> AEROLITE_BLOCK = ITEMS.register("aerolite_block",
            () -> new com.jayptucker.heroesevolved.aerolite.AeroliteMaterialItem.Block(ModBlocks.AEROLITE_BLOCK.get(),
                    new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));

    public static final DeferredItem<?> CENTRIFUGE = ITEMS.registerSimpleBlockItem(ModBlocks.CENTRIFUGE);
    public static final DeferredItem<?> SYNTHESIS_STATION = ITEMS.registerSimpleBlockItem(ModBlocks.SYNTHESIS_STATION);
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> CRYOCHAMBER = ITEMS.register("cryochamber",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.CRYOCHAMBER.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredItem<?> ALARM_BEACON = ITEMS.registerSimpleBlockItem(ModBlocks.ALARM_BEACON);
    public static final DeferredItem<?> ABILITY_DAMPENER = ITEMS.registerSimpleBlockItem(ModBlocks.ABILITY_DAMPENER);
    /** Fitted to an Ability Dampener, opens a wider field: 24, 32 and 48 blocks for the first, second and third (Trello #226). */
    public static final DeferredItem<Item> DAMPENER_RANGE_UPGRADE = ITEMS.registerSimpleItem("dampener_range_upgrade",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FORCE_FIELD_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.FORCE_FIELD_GENERATOR,
            new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    /** Fitted to a Force Field Generator, one level more: 1, 2, 4 and 8 of them, up to level 5. */
    public static final DeferredItem<Item> FIELD_COIL = ITEMS.registerSimpleItem("field_coil", new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<?> ECLIPSE_CALENDAR = ITEMS.registerSimpleBlockItem(ModBlocks.ECLIPSE_CALENDAR);

    public static final DeferredItem<SyringeItem> EMPTY_SYRINGE = ITEMS.register("empty_syringe",
            () -> new SyringeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BloodSampleItem> BLOOD_SAMPLE = ITEMS.register("regenerative_blood_sample",
            () -> new BloodSampleItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<PurityItem> ISOLATED_CATALYST = ITEMS.register("isolated_catalyst",
            () -> new PurityItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> BUFFERED_SALINE = ITEMS.registerSimpleItem("buffered_saline",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> UNSTABLE_COMPOUND = ITEMS.registerSimpleItem("unstable_compound",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<FormulaVialItem> FORMULA_VIAL = ITEMS.register("formula_vial",
            () -> new FormulaVialItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** The Formula drawn up into a syringe: the only way it is injected (Trello #254). */
    public static final DeferredItem<com.jayptucker.heroesevolved.formula.FormulaSyringeItem> FORMULA_SYRINGE = ITEMS.register("formula_syringe",
            () -> new com.jayptucker.heroesevolved.formula.FormulaSyringeItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** A thrown vial of the Shanti strain (formula/ShantiService): it sickens powers, spreads, and can take one for good. */
    public static final DeferredItem<com.jayptucker.heroesevolved.formula.ShantiVialItem> SHANTI_STRAIN = ITEMS.register("shanti_strain",
            () -> new com.jayptucker.heroesevolved.formula.ShantiVialItem(new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    /** The Shanti strain's cure, brewed from regenerating blood: drink it or give it. */
    public static final DeferredItem<com.jayptucker.heroesevolved.formula.ShantiCureItem> SHANTI_CURE = ITEMS.register("shanti_cure",
            () -> new com.jayptucker.heroesevolved.formula.ShantiCureItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    /** What Sylar leaves when he falls: once a life, five seconds back. */
    public static final DeferredItem<com.jayptucker.heroesevolved.story.sylar.SylarsWatchItem> SYLARS_WATCH = ITEMS.register("sylars_watch",
            () -> new com.jayptucker.heroesevolved.story.sylar.SylarsWatchItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    /** Noah Bennet's horn-rimmed glasses, worn on the head and drawn on the face (story/actor and the Last Day). */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.HornRimmedGlassesItem> HORN_RIMMED_GLASSES = ITEMS.register("horn_rimmed_glasses",
            () -> new com.jayptucker.heroesevolved.item.HornRimmedGlassesItem(new Item.Properties().stacksTo(1)));

    /** Activating Evolution, Dr. Chandra Suresh's book: the player's Guide (guidance/EvolutionBookItem). */
    public static final DeferredItem<com.jayptucker.heroesevolved.guidance.EvolutionBookItem> ACTIVATING_EVOLUTION = ITEMS.register("activating_evolution",
            () -> new com.jayptucker.heroesevolved.guidance.EvolutionBookItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    /**
     * The Company's stun gun, a prop with its own boxy yellow model, not a working weapon (the usable taser is the TaCZ
     * Company Taser, weapons/PowerWeapons). Noah Bennet carried it in the Last Day until its December 2026 rework; nothing
     * hands it out now, so it is kept only for its id (worlds and commands that name it) and hidden from recipe viewers.
     */
    public static final DeferredItem<Item> STUN_GUN = ITEMS.register("stun_gun", () -> new Item(new Item.Properties().stacksTo(1)));

    /**
     * Hiro Nakamura's sword: the katana Sylar carries at the end of the Last Day. One of a kind; where it lies in the
     * Overworld is still to come (docs/todo.md).
     */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.HiroSwordItem> HIRO_SWORD = ITEMS.register("hiro_sword",
            com.jayptucker.heroesevolved.item.HiroSwordItem::new);

    /**
     * Hiro's sword after Sylar's dying strike (time/TimeCrack): the hilt and the broken blade, kept like a relic. Out of
     * the creative tab and hidden from recipe viewers: it would give the ending away.
     */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.HiroSwordShardsItem> HIRO_SWORD_SHARDS = ITEMS.register("hiro_sword_shards",
            com.jayptucker.heroesevolved.item.HiroSwordShardsItem::new);

    /** The Haitian's necklace: one in a world (item/Relics), dropped by the first man in the gray suit killed. Worn, your power is quiet. */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.HaitianNecklaceItem> HAITIAN_NECKLACE = ITEMS.register("haitian_necklace",
            com.jayptucker.heroesevolved.item.HaitianNecklaceItem::new);

    /** The freighter's compass: Aurora's relic, one in a world, held by the Navigator (dungeon/Freighter). */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.ShipsCompassItem> SHIPS_COMPASS = ITEMS.register("ships_compass",
            com.jayptucker.heroesevolved.item.ShipsCompassItem::new);

    /** The middle of the lamp the lighthouse's keeper saw by: Sunborn's relic, one in a world (dungeon/Lighthouse). */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.LighthouseLensItem> LIGHTHOUSE_LENS = ITEMS.register("lighthouse_lens",
            com.jayptucker.heroesevolved.item.LighthouseLensItem::new);

    /** What Hugh ran down the line with, and what held the 9:14: Redshift's relic, one in a world (dungeon/Tunnel). */
    public static final DeferredItem<com.jayptucker.heroesevolved.item.RedSignalLampItem> RED_SIGNAL_LAMP = ITEMS.register("red_signal_lamp",
            com.jayptucker.heroesevolved.item.RedSignalLampItem::new);

    /** The other half of what Guynorman sewed into the lining of Lily's bag (reborn/TrackerItem): its needle finds the bag. */
    public static final DeferredItem<com.jayptucker.heroesevolved.reborn.TrackerItem> LILYS_TRACKER = ITEMS.register("lilys_tracker",
            com.jayptucker.heroesevolved.reborn.TrackerItem::new);

    /** What the hole tore out of people, come down in pieces (nights/FallenLight): fills a new power to the brim. */
    public static final DeferredItem<com.jayptucker.heroesevolved.nights.FallenLightItem> FALLEN_LIGHT = ITEMS.register("fallen_light",
            com.jayptucker.heroesevolved.nights.FallenLightItem::new);

    /** A coat button off the Halcyon Drift, left behind on the first night the Endborn come (nights/NightHunt). */
    public static final DeferredItem<com.jayptucker.heroesevolved.nights.DriftButtonItem> DRIFT_BUTTON = ITEMS.register("drift_button",
            com.jayptucker.heroesevolved.nights.DriftButtonItem::new);

    /** One of Noonday's survey men's pass (reborn/ColdRoom), good for the sun arrays' gate and most of what is behind it. */
    public static final DeferredItem<com.jayptucker.heroesevolved.reborn.SurveyPassItem> SURVEY_PASS = ITEMS.register("survey_pass",
            com.jayptucker.heroesevolved.reborn.SurveyPassItem::new);
    /** Lily's scarf, as she threw it to one of them (reborn/IronDoor). It is her father's to be given back. */
    public static final DeferredItem<com.jayptucker.heroesevolved.reborn.LilyScarfItem> LILY_SCARF = ITEMS.register("lily_scarf",
            com.jayptucker.heroesevolved.reborn.LilyScarfItem::new);

    /** Gray &amp; Sons' repair ticket: "Ready for collection." Read it to be taken into Sylar's Collection (story/sylar). */
    public static final DeferredItem<com.jayptucker.heroesevolved.story.sylar.RepairTicketItem> REPAIR_TICKET = ITEMS.register("repair_ticket",
            () -> new com.jayptucker.heroesevolved.story.sylar.RepairTicketItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    /** The record of Sylar's theme: a rare drop when he is beaten again (story/sylar). */
    public static final DeferredItem<Item> MUSIC_DISC_THE_COLLECTION = ITEMS.register("music_disc_the_collection",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.JUKEBOX_SONG,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "the_collection")))));

    /** What every fight with Sylar leaves: the brass works of a watch, for crafting another Repair Ticket. */
    public static final DeferredItem<Item> BRASS_MOVEMENT = ITEMS.register("brass_movement",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** A TaCZ-crafted EMP grenade (weapons/EmpGrenade): thrown, it kills redstone, machines and Create shafts nearby. */
    public static final DeferredItem<com.jayptucker.heroesevolved.weapons.EmpGrenade.GrenadeItem> EMP_GRENADE = ITEMS.register("emp_grenade",
            () -> new com.jayptucker.heroesevolved.weapons.EmpGrenade.GrenadeItem(new Item.Properties().stacksTo(8)));

    /** The mod's emblem: the black sun. Used as the creative tab icon; not obtainable in survival. */
    public static final DeferredItem<Item> ECLIPSE_EMBLEM = ITEMS.registerSimpleItem("eclipse_emblem", new Item.Properties());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.heroesevolved"))
                    .icon(() -> new ItemStack(ECLIPSE_EMBLEM.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(HELIXITE_SHARD.get());
                        output.accept(HELIXITE_ORE.get());
                        output.accept(DEEPSLATE_HELIXITE_ORE.get());
                        output.accept(ASH.get());
                        output.accept(HELIXITE_METEORITE.get());
                        com.jayptucker.heroesevolved.helix.HelixItems.tab(output);
                        com.jayptucker.heroesevolved.helix.HelixMachines.tab(output);
                        com.jayptucker.heroesevolved.aerolite.AeroliteItems.tab(output);
                        com.jayptucker.heroesevolved.ore.OreItems.tab(output);
                        com.jayptucker.heroesevolved.ore.OreGear.all().forEach(output::accept);
                        com.jayptucker.heroesevolved.capture.CaptureItems.tab(output);
                        output.accept(CENTRIFUGE.get());
                        output.accept(SYNTHESIS_STATION.get());
                        output.accept(CRYOCHAMBER.get());
                        output.accept(ALARM_BEACON.get());
                        output.accept(EMPTY_SYRINGE.get());
                        output.accept(BUFFERED_SALINE.get());
                        output.accept(UNSTABLE_COMPOUND.get());
                        output.accept(SHANTI_STRAIN.get());
                        output.accept(SHANTI_CURE.get());
                        output.accept(SYLARS_WATCH.get());
                        output.accept(REPAIR_TICKET.get());
                        output.accept(BRASS_MOVEMENT.get());
                        output.accept(ModItems.INHERITANCE_CORE.get());
                        output.accept(ModItems.ANCHOR_OF_RETURN.get());
                        output.accept(ModItems.WORLDLINE_SIGIL.get());
                        output.accept(ModItems.MUSIC_DISC_INHERITANCE.get());
                        output.accept(ModItems.NOON_GLASS.get());
                        output.accept(ModItems.FRACTURED_STAR.get());
                        output.accept(ModItems.BREACH_SEED.get());
                        output.accept(ModItems.MUSIC_DISC_CONTAINMENT.get());
                        output.accept(MUSIC_DISC_THE_COLLECTION.get());
                        output.accept(ACTIVATING_EVOLUTION.get());
                        output.accept(ECLIPSE_CALENDAR.get());
                        output.accept(GIRDER.get());
                        output.accept(HORN_RIMMED_GLASSES.get());
                        output.accept(HIRO_SWORD.get());
                        output.accept(HAITIAN_NECKLACE.get());
                        output.accept(SHIPS_COMPASS.get());
                        output.accept(LIGHTHOUSE_LENS.get());
                        output.accept(RED_SIGNAL_LAMP.get());
                        output.accept(LILYS_TRACKER.get());
                        output.accept(FALLEN_LIGHT.get());
                        output.accept(DRIFT_BUTTON.get());
                        output.accept(SURVEY_PASS.get());
                        output.accept(LILY_SCARF.get());
                        output.accept(EMP_GRENADE.get());
                        output.accept(ABILITY_DAMPENER.get());
                        output.accept(DAMPENER_RANGE_UPGRADE.get());
                        output.accept(FORCE_FIELD_GENERATOR.get());
                        output.accept(FIELD_COIL.get());
                        ItemStack fullField = new ItemStack(FORCE_FIELD_GENERATOR.get());
                        fullField.set(FIELD_LEVEL.get(), com.jayptucker.heroesevolved.forcefield.FieldGeometry.LEVELS);
                        fullField.set(STORED_ENERGY.get(), com.jayptucker.heroesevolved.forcefield.FieldGeometry.battery(com.jayptucker.heroesevolved.forcefield.FieldGeometry.LEVELS));
                        output.accept(fullField);
                        com.jayptucker.heroesevolved.hazard.SuitItems.tab(output);
                        ItemStack fullDampener = new ItemStack(ABILITY_DAMPENER.get());
                        fullDampener.set(STORED_ENERGY.get(), com.jayptucker.heroesevolved.dampener.DampenerGeometry.CAPACITY);
                        output.accept(fullDampener);
                        ItemStack nullifier = com.jayptucker.heroesevolved.dampener.Nullifier.charged();
                        if (!nullifier.isEmpty()) output.accept(nullifier);
                        ItemStack longshot = com.jayptucker.heroesevolved.dampener.Nullifier.longshot();
                        if (!longshot.isEmpty()) output.accept(longshot);
                        for (boolean donated : new boolean[] {true, false}) {
                            BloodPurity purity = new BloodPurity(donated, 3, "Creative");
                            for (Item item : new Item[] {BLOOD_SAMPLE.get(), ISOLATED_CATALYST.get(), FORMULA_VIAL.get(), FORMULA_SYRINGE.get()}) {
                                ItemStack stack = new ItemStack(item);
                                stack.set(BLOOD_PURITY.get(), purity);
                                output.accept(stack);
                            }
                        }
                    })
                    .build());

    public static final DeferredItem<Item> FRACTURED_STAR = ITEMS.registerSimpleItem("fractured_star", new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<com.jayptucker.heroesevolved.wither.BreachSeedItem> BREACH_SEED = ITEMS.register("breach_seed",
            () -> new com.jayptucker.heroesevolved.wither.BreachSeedItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final DeferredItem<Item> MUSIC_DISC_CONTAINMENT = ITEMS.registerSimpleItem("music_disc_containment",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.JUKEBOX_SONG,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "containment"))));
    public static final DeferredItem<Item> INHERITANCE_CORE = ITEMS.register("inheritance_core", () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()) {
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            com.jayptucker.heroesevolved.ore.CoreItem.tell(com.jayptucker.heroesevolved.ore.Gift.INHERITANCE, lines);
        }
    });
    public static final DeferredItem<Item> ANCHOR_OF_RETURN = ITEMS.register("anchor_of_return", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()) {
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.add(Component.translatable("item.heroesevolved.anchor_of_return.does").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });
    /** What the Director leaves: a lens on a staff that catches the sun and throws it (turning/NoonGlassItem). One each, for good. */
    public static final DeferredItem<com.jayptucker.heroesevolved.turning.NoonGlassItem> NOON_GLASS = ITEMS.register("noon_glass",
            () -> new com.jayptucker.heroesevolved.turning.NoonGlassItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<com.jayptucker.heroesevolved.endgame.WorldlineSigilItem> WORLDLINE_SIGIL = ITEMS.register("worldline_sigil",
            () -> new com.jayptucker.heroesevolved.endgame.WorldlineSigilItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> MUSIC_DISC_INHERITANCE = ITEMS.registerSimpleItem("music_disc_inheritance", new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
            .jukeboxPlayable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.JUKEBOX_SONG,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved","inheritance"))));
    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        ModBlocks.register(modEventBus);
        COMPONENTS.register(modEventBus);
        EFFECTS.register(modEventBus);
        ITEMS.register(modEventBus);
        com.jayptucker.heroesevolved.hazard.SuitItems.register(modEventBus);
        com.jayptucker.heroesevolved.helix.HelixItems.register(modEventBus);
        com.jayptucker.heroesevolved.aerolite.AeroliteItems.register(modEventBus);
        com.jayptucker.heroesevolved.ore.OreItems.register(modEventBus);
        com.jayptucker.heroesevolved.ore.OreGear.register(modEventBus);
        com.jayptucker.heroesevolved.helix.HelixMachines.register(modEventBus);
        com.jayptucker.heroesevolved.capture.CaptureItems.register(modEventBus);
        TABS.register(modEventBus);
        ModMenus.register(modEventBus);
    }
}
