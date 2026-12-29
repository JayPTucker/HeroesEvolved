package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * The old world's powers that were made again on the new ones' kit (the user, December 24, 2026: "Keep the 1.0 abilities in a
 * separate document (so vibe and electrokinesis) as they are not apart of the 2.0 world"). They have the six presses, a
 * {@link Reserve}, hidden {@link Techniques} and a compass for a tree, and that is all: {@link NewPowers#is} says no to them, they
 * climb to Level 20 with three branches, and nobody draws one in the new world.
 */
public final class Remade {
    private static final Set<ResourceLocation> ALL = Set.of(ModAbilities.MIMICRY_ID, ModAbilities.TELEKINESIS_ID, ModAbilities.MATTER_ASSEMBLY_ID, ModAbilities.TELEPATHY_ID, ModAbilities.SUPERSPEED_ID, ModAbilities.SONIC_RESONANCE_ID, ModAbilities.SHAPESHIFTING_ID, ModAbilities.REGENERATION_ID, ModAbilities.PYROKINESIS_ID, ModAbilities.HYDROKINESIS_ID, ModAbilities.PHASING_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.FLIGHT_ID, ModAbilities.RADIATION_ID, ModAbilities.INVISIBILITY_ID, ModAbilities.ELECTROKINESIS_ID, ModAbilities.VIBE_ID, ModAbilities.TIME_MANIPULATION_ID);

    private Remade() {}

    public static boolean is(ResourceLocation power) { return power != null && ALL.contains(power); }
    public static boolean is(String path) { return ALL.contains(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path)); }
    /** Whether a power is built on the kit at all: a new one, or one of these. */
    public static boolean kit(String path) { return NewPowers.is(path) || is(path); }
}
