package com.jayptucker.heroesevolved.compat.jei;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.screen.LabScreens;
import com.jayptucker.heroesevolved.client.screen.SuitFabricatorScreen;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.ore.OreGear;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.logging.LogUtils;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.slf4j.Logger;

/**
 * Heroes Evolved in JEI. JEI is optional: it finds this class by its annotation, and only this package imports JEI, so
 * the mod loads the same without it (see docs/agents/compat.md).
 *
 * <p>Vanilla-type recipes (crafting, smelting, blasting) show by themselves, and TaCZ's own JEI plugin shows our gun
 * smith table recipes. This adds what JEI can't know: the Suit Fabricator's patterns, the Centrifuge and the Synthesis
 * Station (each drawn from the machine's own rules), info pages for things found rather than crafted, click areas on
 * our machines' screens, and moving ingredients in with the + button ({@link JeiTransfers}). Items not meant to be had are hidden with the
 * {@code c:hidden_from_recipe_viewers} item tag, which JEI, EMI and REI all read. Every step is guarded, so a change in
 * JEI's API turns one feature off with a log line instead of a crash.
 */
@JeiPlugin
public final class HeroesJeiPlugin implements IModPlugin {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean broken;

    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "jei");
    }

    /**
     * Stacks of one item that aren't the same thing: given blood and taken blood (all the way to the Formula, whose odds they set),
     * and a force field generator of each level. Without this JEI lists only the first of them. Only its lists tell them
     * apart ({@code UidContext.Ingredient}): a recipe takes either, so looking one up finds the recipe from both.
     */
    @Override public void registerItemSubtypes(ISubtypeRegistration registration) {
        guard("subtypes", () -> {
            for (ItemLike item : new ItemLike[] {ModItems.BLOOD_SAMPLE.get(), ModItems.ISOLATED_CATALYST.get(), ModItems.FORMULA_VIAL.get(), ModItems.FORMULA_SYRINGE.get()})
                kinds(registration, item, stack -> {
                    var purity = stack.get(ModItems.BLOOD_PURITY.get());
                    return purity == null ? null : purity.donated();
                });
            kinds(registration, ModItems.FORCE_FIELD_GENERATOR.get(), stack -> stack.get(ModItems.FIELD_LEVEL.get()));
        });
    }

    private static void kinds(ISubtypeRegistration registration, ItemLike item, java.util.function.Function<ItemStack, Object> kind) {
        registration.registerSubtypeInterpreter(item.asItem(), new ISubtypeInterpreter<ItemStack>() {
            @Override public Object getSubtypeData(ItemStack stack, UidContext context) {
                return context == UidContext.Ingredient ? kind.apply(stack) : null;
            }
            @Override public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                Object data = getSubtypeData(stack, context);
                return data == null ? "" : data.toString();
            }
        });
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        guard("categories", () -> {
            var gui = registration.getJeiHelpers().getGuiHelper();
            registration.addRecipeCategories(new JeiCategories.Fabricator(gui), new JeiCategories.Centrifuge(gui),
                    new JeiCategories.Synthesis(gui));
        });
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        guard("recipes", () -> {
            registration.addRecipes(JeiCategories.FABRICATOR, SuitPatterns.all());
            registration.addRecipes(JeiCategories.CENTRIFUGE, JeiCategories.spins());
            registration.addRecipes(JeiCategories.SYNTHESIS, JeiCategories.Brew.all());
        });
        guard("info", () -> {
            info(registration, ModItems.HELIXITE_SHARD.get(), "helixite", ModItems.HELIXITE_ORE.get(), ModItems.DEEPSLATE_HELIXITE_ORE.get());
            info(registration, ModItems.HELIXITE_METEORITE.get(), "helixite_meteorite");
            info(registration, ModItems.ASH.get(), "ash");
            info(registration, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSED_HELIXITE_ITEM.get(), "eclipsed_helixite");
            info(registration, com.jayptucker.heroesevolved.helix.HelixItems.RINGFIRE_HELIXITE_ITEM.get(), "ringfire_helixite", OreItems.RINGFIRE_CORE.get());
            info(registration, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS.get(), "eclipse_armour",
                    com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_HELM.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_GREAVES.get(),
                    com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_SABATONS.get());
            info(registration, SuitItems.RAW_LEAD.get(), "lead", SuitItems.LEAD_ORE_ITEM.get(), SuitItems.DEEPSLATE_LEAD_ORE_ITEM.get());
            info(registration, ModItems.RAW_AEROLITE.get(), "aerolite", ModItems.AEROLITE_ORE.get(), ModItems.AEROLITE_INGOT.get());
            info(registration, ModItems.AEROLITE_BLOCK.get(), "aerolite_block");
            info(registration, com.jayptucker.heroesevolved.aerolite.AeroliteItems.HELMET.get(), "aerolite_gear",
                    com.jayptucker.heroesevolved.aerolite.AeroliteItems.gear().stream().skip(1).map(item -> (ItemLike) item.get()).toArray(ItemLike[]::new));
            info(registration, OreItems.POLARITE_ORE_ITEM.get(), "polarite", OreItems.RAW_POLARITE.get(), OreItems.POLARITE_INGOT.get(), OreItems.POLARITE_BLOCK_ITEM.get());
            info(registration, OreItems.DAYGLASS_ORE_ITEM.get(), "dayglass", OreItems.DAYGLASS_SHARD.get(), OreItems.DAYLIGHT_LAMP_ITEM.get());
            info(registration, OreItems.NIGHTGLASS_ORE_ITEM.get(), "nightglass", OreItems.NIGHTGLASS_SHARD.get());
            info(registration, OreItems.BALLAST_ORE_ITEM.get(), "ballast", OreItems.RAW_BALLAST.get(), OreItems.BALLAST_INGOT.get(), OreItems.BALLAST_BLOCK_ITEM.get());
            info(registration, OreItems.POLARITE_CORE.get(), "eclipse_cores", OreItems.DAYGLASS_CORE.get(), OreItems.NIGHTGLASS_CORE.get(), OreItems.BALLAST_CORE.get(),
                    OreItems.RINGFIRE_CORE.get(), ModItems.INHERITANCE_CORE.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS.get());
            info(registration, OreGear.LAUNCH_PAD_ITEM.get(), "launch_pad");
            info(registration, OreGear.DAYGLASS_ARROW.get(), "dayglass_shots", OreGear.DAYGLASS_ROUNDS.get());
            info(registration, OreGear.NIGHTGLASS_PANEL.get(), "nightglass_panel");
            info(registration, OreGear.BALLAST_HAMMER.get(), "ballast_hammer");
            info(registration, OreGear.SALINE_SYRINGE.get(), "syringes", ModItems.EMPTY_SYRINGE.get(), OreGear.HEALING_SYRINGE.get(), OreGear.STAMINA_SYRINGE.get(),
                    OreGear.COOLING_SYRINGE.get(), OreGear.OVERCHARGE_SYRINGE.get(), OreGear.PRACTICE_SYRINGE.get(), OreGear.LAST_BREATH_SYRINGE.get());
            for (var flask : OreGear.FLASKS.values()) info(registration, flask.get(), "flasks");
            info(registration, ModItems.SYNTHESIS_STATION.get(), "synthesis_station");
            info(registration, ModItems.CENTRIFUGE.get(), "centrifuge");
            info(registration, ModItems.ALARM_BEACON.get(), "alarm_beacon");
            info(registration, ModItems.CRYOCHAMBER.get(), "cryochamber");
            info(registration, ModItems.ABILITY_DAMPENER.get(), "ability_dampener");
            info(registration, ModItems.BLOOD_SAMPLE.get(), "blood_sample");
            info(registration, ModItems.HIRO_SWORD.get(), "hiro_sword");
            info(registration, ModItems.REPAIR_TICKET.get(), "repair_ticket", ModItems.BRASS_MOVEMENT.get());
            info(registration, ModItems.HAITIAN_NECKLACE.get(), "haitian_necklace");
            info(registration, ModItems.SHIPS_COMPASS.get(), "ships_compass");
            info(registration, ModItems.LIGHTHOUSE_LENS.get(), "lighthouse_lens");
            info(registration, ModItems.RED_SIGNAL_LAMP.get(), "red_signal_lamp");
            info(registration, ModItems.LILYS_TRACKER.get(), "lilys_tracker");
            info(registration, ModItems.FALLEN_LIGHT.get(), "fallen_light");
            info(registration, ModItems.DRIFT_BUTTON.get(), "drift_button");
            info(registration, ModItems.SURVEY_PASS.get(), "survey_pass");
            info(registration, ModItems.LILY_SCARF.get(), "lily_scarf");
            info(registration, ModItems.ACTIVATING_EVOLUTION.get(), "activating_evolution");
            info(registration, ModItems.FORMULA_VIAL.get(), "formula_vial");
            info(registration, ModItems.FORMULA_SYRINGE.get(), "formula_syringe");
            info(registration, com.jayptucker.heroesevolved.helix.HelixItems.TRACE_SCANNER.get(), "trace_scanner");
            info(registration, com.jayptucker.heroesevolved.helix.HelixMachines.METEOR_RADAR_ITEM.get(), "meteor_radar");
            info(registration, com.jayptucker.heroesevolved.helix.HelixMachines.METEOR_DEFLECTOR_ITEM.get(), "meteor_deflector");
            info(registration, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_GLASSES.get(), "eclipse_glasses");
            info(registration, ModItems.ECLIPSE_CALENDAR.get(), "eclipse_calendar");
            info(registration, ModItems.DAMPENER_RANGE_UPGRADE.get(), "dampener_range_upgrade");
            info(registration, ModItems.FORCE_FIELD_GENERATOR.get(), "force_field_generator");
            info(registration, ModItems.FIELD_COIL.get(), "field_coil");
            info(registration, com.jayptucker.heroesevolved.capture.CaptureItems.DAMPENER_CUFFS.get(), "dampener_cuffs");
            info(registration, ModItems.SHANTI_STRAIN.get(), "shanti_strain");
            info(registration, ModItems.SHANTI_CURE.get(), "shanti_cure");
            info(registration, ModItems.SYLARS_WATCH.get(), "sylars_watch");
            info(registration, ModItems.NOON_GLASS.get(), "noon_glass");
            info(registration, ModItems.FRACTURED_STAR.get(), "fractured_star");
            info(registration, ModItems.INHERITANCE_CORE.get(), "inheritance_core");
            info(registration, ModItems.ANCHOR_OF_RETURN.get(), "anchor_of_return");
            info(registration, ModItems.WORLDLINE_SIGIL.get(), "worldline_sigil");
            info(registration, ModItems.MUSIC_DISC_INHERITANCE.get(), "inheritance_record");
            info(registration, ModItems.BREACH_SEED.get(), "breach_seed");
            info(registration, ModItems.MUSIC_DISC_CONTAINMENT.get(), "containment");
            info(registration, net.minecraft.world.item.Items.ENDER_EYE, "end_portal");
            info(registration, ModItems.EMP_GRENADE.get(), "emp_grenade");
            info(registration, SuitItems.SUIT_FABRICATOR_ITEM.get(), "suit_fabricator");
        });
    }

    /** One info page, shared by {@code item} and {@code also}: {@code jei.heroesevolved.info.<key>}. */
    private static void info(IRecipeRegistration registration, ItemLike item, String key, ItemLike... also) {
        Component text = Component.translatable("jei.heroesevolved.info." + key);
        registration.addIngredientInfo(item, text);
        for (ItemLike other : also) registration.addIngredientInfo(other, text);
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        guard("catalysts", () -> {
            registration.addRecipeCatalyst(SuitItems.SUIT_FABRICATOR_ITEM.get(), JeiCategories.FABRICATOR);
            registration.addRecipeCatalyst(ModItems.CENTRIFUGE.get(), JeiCategories.CENTRIFUGE);
            registration.addRecipeCatalyst(ModItems.SYNTHESIS_STATION.get(), JeiCategories.SYNTHESIS);
        });
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // The suit in the fabricator's bay, the centrifuge's rotor and the station's column open their recipes. Our screens draw inside their own bounds, so JEI's list never covers them.
        guard("click areas", () -> {
            registration.addRecipeClickArea(SuitFabricatorScreen.class, SuitFabricatorScreen.BAY_X0, SuitFabricatorScreen.BAY_Y0,
                    SuitFabricatorScreen.BAY_X1 - SuitFabricatorScreen.BAY_X0, SuitFabricatorScreen.BAY_Y1 - SuitFabricatorScreen.BAY_Y0, JeiCategories.FABRICATOR);
            registration.addRecipeClickArea(LabScreens.CentrifugeScreen.class, LabScreens.CentrifugeScreen.ROTOR_X, LabScreens.CentrifugeScreen.ROTOR_Y,
                    LabScreens.CentrifugeScreen.ROTOR, LabScreens.CentrifugeScreen.ROTOR, JeiCategories.CENTRIFUGE);
            registration.addRecipeClickArea(LabScreens.SynthesisStationScreen.class, LabScreens.SynthesisStationScreen.COLUMN_X - 3,
                    LabScreens.SynthesisStationScreen.COLUMN_Y - 3, LabScreens.SynthesisStationScreen.COLUMN_W + 6,
                    LabScreens.SynthesisStationScreen.COLUMN_H + 6, JeiCategories.SYNTHESIS);
        });
    }

    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        guard("transfer", () -> JeiTransfers.register(registration));
    }

    private static void guard(String step, Runnable run) {
        try {
            run.run();
        } catch (Throwable t) {
            if (!broken) LOG.warn("Heroes Evolved's JEI support skipped {}: {}", step, t.toString());
            broken = true;
        }
    }
}
