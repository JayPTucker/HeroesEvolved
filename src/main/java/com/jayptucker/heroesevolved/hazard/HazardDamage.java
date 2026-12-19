package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Two kinds of burning up. Both ignore ordinary armor (the suits work by their own rules, in {@link Suits}), and a death
 * by either breaks the body apart (RadiationDeaths). Neither names an attacker: a meltdown is nobody's blow, so it reaches
 * friends and players where PvP is off, like lava.
 */
public final class HazardDamage {
    /** The heat and radiation pouring off someone melting down: their near-field and their shock waves. */
    public static final ResourceKey<DamageType> MELTDOWN = key("meltdown");
    /** A speedster's own friction at speeds their clothes can't take. */
    public static final ResourceKey<DamageType> FRICTION = key("friction");
    /** A storm that is nobody's blow: an overload's tornado wall ({@code village/overload/Supercell}). Armor counts. */
    public static final ResourceKey<DamageType> OVERLOAD = key("overload");
    /** A meteor landing ({@code meteor/Meteors}): an explosion, so blast protection and armor count. */
    public static final ResourceKey<DamageType> METEOR = key("meteor");
    /**
     * Ted's blast, held still in the way back, still burning: its dust sears anyone who walks into it
     * ({@code time/wayback/WayBackDust}). Not fire, so a fire-proof body is no way through.
     */
    public static final ResourceKey<DamageType> FROZEN_BLAST = key("frozen_blast");
    /** The solar flare's heat on anyone left standing under open sky by day in its last stretch (flare/SolarFlare). */
    public static final ResourceKey<DamageType> SOLAR_FLARE = key("solar_flare");
    /** Open water boiling under the flare's sun, a day or so after it hits, scalding whatever is in it (flare/SolarFlare). */
    public static final ResourceKey<DamageType> BOILING_WATER = key("boiling_water");

    private static ResourceKey<DamageType> key(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path));
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }

    /** As above, crediting {@code by} for the death message (only where no PvP rule should apply, as with a villager). */
    public static DamageSource source(Level level, ResourceKey<DamageType> type, Entity by) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), by);
    }

    private HazardDamage() {}
}
