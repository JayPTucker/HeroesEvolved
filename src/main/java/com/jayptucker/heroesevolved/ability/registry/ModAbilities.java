package com.jayptucker.heroesevolved.ability.registry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Ability;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.jayptucker.heroesevolved.ability.types.RegenerationAbility;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;

import com.jayptucker.heroesevolved.ability.types.FlightAbility;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.resources.ResourceLocation;
import com.jayptucker.heroesevolved.ability.types.TimeManipulationAbility;
import com.jayptucker.heroesevolved.ability.types.QuakeAbility;

public final class ModAbilities {
    public static final DeferredRegister<Ability> ABILITIES =
            DeferredRegister.create(AbilityRegistry.ABILITY_REGISTRY_KEY, HeroesEvolved.MOD_ID);

    public static final ResourceLocation REGENERATION_ID =
        ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "regeneration");

    public static final DeferredHolder<Ability, RegenerationAbility> REGENERATION =
        ABILITIES.register(REGENERATION_ID.getPath(), RegenerationAbility::new);
        
    private ModAbilities() {
    }

    // FLIGHT
    public static final ResourceLocation FLIGHT_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "flight"
        );

    public static final DeferredHolder<Ability, FlightAbility> FLIGHT =
            ABILITIES.register(FLIGHT_ID.getPath(), FlightAbility::new);

    public static final ResourceLocation SONIC_RESONANCE_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_resonance");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.SonicResonanceAbility> SONIC_RESONANCE =
            ABILITIES.register(SONIC_RESONANCE_ID.getPath(), com.jayptucker.heroesevolved.ability.types.SonicResonanceAbility::new);

    public static final ResourceLocation SUPERSPEED_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "superspeed");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.SuperspeedAbility> SUPERSPEED =
            ABILITIES.register(SUPERSPEED_ID.getPath(), com.jayptucker.heroesevolved.ability.types.SuperspeedAbility::new);

    public static final ResourceLocation INVISIBILITY_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "invisibility");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.InvisibilityAbility> INVISIBILITY =
            ABILITIES.register(INVISIBILITY_ID.getPath(), com.jayptucker.heroesevolved.ability.types.InvisibilityAbility::new);
    public static final ResourceLocation PHASING_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "phasing");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.PhasingAbility> PHASING =
            ABILITIES.register(PHASING_ID.getPath(), com.jayptucker.heroesevolved.ability.types.PhasingAbility::new);
    public static final ResourceLocation MIMICRY_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "empathic_mimicry");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.MimicryAbility> MIMICRY =
            ABILITIES.register(MIMICRY_ID.getPath(), com.jayptucker.heroesevolved.ability.types.MimicryAbility::new);

    public static final ResourceLocation PYROKINESIS_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pyrokinesis");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.PyrokinesisAbility> PYROKINESIS =
            ABILITIES.register(PYROKINESIS_ID.getPath(), com.jayptucker.heroesevolved.ability.types.PyrokinesisAbility::new);

    public static final ResourceLocation MATTER_ASSEMBLY_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "matter_assembly");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.MatterAssemblyAbility> MATTER_ASSEMBLY =
            ABILITIES.register(MATTER_ASSEMBLY_ID.getPath(), com.jayptucker.heroesevolved.ability.types.MatterAssemblyAbility::new);

    public static void register(IEventBus modEventBus) {
        ABILITIES.register(modEventBus);
    }

    // TIME MANIPULATION
    public static final ResourceLocation TIME_MANIPULATION_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "time_manipulation"
        );

    public static final DeferredHolder<
            Ability,
            TimeManipulationAbility
    > TIME_MANIPULATION = ABILITIES.register(
            TIME_MANIPULATION_ID.getPath(),
            TimeManipulationAbility::new
    );

    // QUAKE
    public static final ResourceLocation QUAKE_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "quake"
        );

    public static final DeferredHolder<Ability, QuakeAbility> QUAKE =
            ABILITIES.register(QUAKE_ID.getPath(), QuakeAbility::new);

    // ELECTROKINESIS
    public static final ResourceLocation ELECTROKINESIS_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "electrokinesis"
        );

    public static final DeferredHolder<
            Ability,
            com.jayptucker.heroesevolved.ability.types.ElectrokinesisAbility
    > ELECTROKINESIS = ABILITIES.register(
            ELECTROKINESIS_ID.getPath(),
            com.jayptucker.heroesevolved.ability.types.ElectrokinesisAbility::new
    );

    // TELEKINESIS
    public static final ResourceLocation TELEKINESIS_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "telekinesis"
        );

    public static final DeferredHolder<
            Ability,
            com.jayptucker.heroesevolved.ability.types.TelekinesisAbility
    > TELEKINESIS = ABILITIES.register(
            TELEKINESIS_ID.getPath(),
            com.jayptucker.heroesevolved.ability.types.TelekinesisAbility::new
    );

    // TELEPATHY
    public static final ResourceLocation TELEPATHY_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "telepathy"
        );

    public static final DeferredHolder<
            Ability,
            com.jayptucker.heroesevolved.ability.types.TelepathyAbility
    > TELEPATHY = ABILITIES.register(
            TELEPATHY_ID.getPath(),
            com.jayptucker.heroesevolved.ability.types.TelepathyAbility::new
    );

    // CRYOKINESIS
    public static final ResourceLocation CRYOKINESIS_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "cryokinesis"
        );

    public static final DeferredHolder<
            Ability,
            com.jayptucker.heroesevolved.ability.types.CryokinesisAbility
    > CRYOKINESIS = ABILITIES.register(
            CRYOKINESIS_ID.getPath(),
            com.jayptucker.heroesevolved.ability.types.CryokinesisAbility::new
    );

    public static final ResourceLocation VIBE_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "vibe");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.VibeAbility> VIBE =
            ABILITIES.register(VIBE_ID.getPath(), com.jayptucker.heroesevolved.ability.types.VibeAbility::new);

    public static final ResourceLocation SHAPESHIFTING_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shapeshifting");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.ShapeshiftingAbility> SHAPESHIFTING =
            ABILITIES.register(SHAPESHIFTING_ID.getPath(), com.jayptucker.heroesevolved.ability.types.ShapeshiftingAbility::new);

    /** Power Amplification: Ando Masahashi's red lightning, which makes other people's powers stronger. */
    public static final ResourceLocation AMPLIFICATION_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "power_amplification");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.AmplificationAbility> AMPLIFICATION =
            ABILITIES.register(AMPLIFICATION_ID.getPath(), com.jayptucker.heroesevolved.ability.types.AmplificationAbility::new);

    public static final ResourceLocation HYDROKINESIS_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hydrokinesis");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.HydrokinesisAbility> HYDROKINESIS =
            ABILITIES.register(HYDROKINESIS_ID.getPath(), com.jayptucker.heroesevolved.ability.types.HydrokinesisAbility::new);

    /**
     * Power Absorption: Arthur Petrelli's hand on someone's heart. Hold the first key on a person or creature with a
     * power and draw it out of them; its first four moves are yours until you let it go or they kill you for it.
     */
    public static final ResourceLocation ABSORPTION_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "power_absorption");
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.AbsorptionAbility> ABSORPTION =
            ABILITIES.register(ABSORPTION_ID.getPath(), com.jayptucker.heroesevolved.ability.types.AbsorptionAbility::new);

    /** Aurora (2.0): the planet's magnetic field, moving iron, binding foes in ribbons of light and bending every shot. */
    public static final ResourceLocation AURORA_ID = com.jayptucker.heroesevolved.newpower.NewPowers.AURORA;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.AuroraAbility> AURORA =
            ABILITIES.register(AURORA_ID.getPath(), com.jayptucker.heroesevolved.ability.types.AuroraAbility::new);

    /** Sunborn (2.0): sunlight drunk into the veins and given back as shots and beams of light. */
    public static final ResourceLocation SUNBORN_ID = com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.SunbornAbility> SUNBORN =
            ABILITIES.register(SUNBORN_ID.getPath(), com.jayptucker.heroesevolved.ability.types.SunbornAbility::new);

    /** Worldwalking (2.0): Hiro's blade, broken into its bearer at the border of two worlds; what it cuts opens on the old one. */
    public static final ResourceLocation WORLDWALKING_ID = com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.WorldwalkingAbility> WORLDWALKING =
            ABILITIES.register(WORLDWALKING_ID.getPath(), com.jayptucker.heroesevolved.ability.types.WorldwalkingAbility::new);

    /** Redshift (2.0): faster than their own light, so the world always sees them a moment ago; then the light catches up. */
    public static final ResourceLocation REDSHIFT_ID = com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.RedshiftAbility> REDSHIFT =
            ABILITIES.register(REDSHIFT_ID.getPath(), com.jayptucker.heroesevolved.ability.types.RedshiftAbility::new);

    /** Heavyweight (2.0): what you lift, you weigh; every blow, leap and landing is as heavy as what is on your back. */
    public static final ResourceLocation HEAVYWEIGHT_ID = com.jayptucker.heroesevolved.newpower.NewPowers.HEAVYWEIGHT;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.HeavyweightAbility> HEAVYWEIGHT =
            ABILITIES.register(HEAVYWEIGHT_ID.getPath(), com.jayptucker.heroesevolved.ability.types.HeavyweightAbility::new);

    /** Shade (2.0): what your shadow touches, you touch. */
    public static final ResourceLocation SHADE_ID = com.jayptucker.heroesevolved.newpower.NewPowers.SHADE;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.ShadeAbility> SHADE =
            ABILITIES.register(SHADE_ID.getPath(), com.jayptucker.heroesevolved.ability.types.ShadeAbility::new);

    /** Overgrowth (2.0): what you plant goes on growing until you pick it. */
    public static final ResourceLocation OVERGROWTH_ID = com.jayptucker.heroesevolved.newpower.NewPowers.OVERGROWTH;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.OvergrowthAbility> OVERGROWTH =
            ABILITIES.register(OVERGROWTH_ID.getPath(), com.jayptucker.heroesevolved.ability.types.OvergrowthAbility::new);

    /** Entropy (2.0): what it touches gets old, and goes on getting old after the hand is gone. */
    public static final ResourceLocation ENTROPY_ID = com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.EntropyAbility> ENTROPY =
            ABILITIES.register(ENTROPY_ID.getPath(), com.jayptucker.heroesevolved.ability.types.EntropyAbility::new);
    /** Mirage (2.0): it's only real if they believe it. */
    public static final ResourceLocation MIRAGE_ID = com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.MirageAbility> MIRAGE =
            ABILITIES.register(MIRAGE_ID.getPath(), com.jayptucker.heroesevolved.ability.types.MirageAbility::new);

    /** Duplication (2.0): the next one is never a copy, it is them too, and their hearts are shared out between them. */
    public static final ResourceLocation DUPLICATION_ID = com.jayptucker.heroesevolved.newpower.NewPowers.DUPLICATION;
    public static final DeferredHolder<Ability, com.jayptucker.heroesevolved.ability.types.DuplicationAbility> DUPLICATION =
            ABILITIES.register(DUPLICATION_ID.getPath(), com.jayptucker.heroesevolved.ability.types.DuplicationAbility::new);

    /**
     * Powers still being built (none now). Admins can give them, but nothing rolls them, and a power in here may still be
     * without its tree and classes. Take one out when players can come by it in play.
     */
    public static final java.util.Set<ResourceLocation> IN_DEVELOPMENT = java.util.Set.of();

    /**
     * Can this power be handed out at random in the old world (its Eclipse, the Formula, gifted villagers, the bunker,
     * retired-power swaps)? Never a new world's power: those are given out only there, by one rule of their own
     * ({@code newpower/Sleepers}).
     */
    public static boolean rollable(ResourceLocation power) {
        return !IN_DEVELOPMENT.contains(power) && !com.jayptucker.heroesevolved.newpower.NewPowers.is(power);
    }

    // RADIATION (the Glowing Man)
    public static final ResourceLocation RADIATION_ID =
        ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                "radiation"
        );

    public static final DeferredHolder<
            Ability,
            com.jayptucker.heroesevolved.ability.types.RadiationAbility
    > RADIATION = ABILITIES.register(
            RADIATION_ID.getPath(),
            com.jayptucker.heroesevolved.ability.types.RadiationAbility::new
    );
}
