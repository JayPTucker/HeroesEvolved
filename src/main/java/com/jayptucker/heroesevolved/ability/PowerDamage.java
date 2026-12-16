package com.jayptucker.heroesevolved.ability;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

/**
 * The damage a power does that is not a blow, fire, cold or lightning of its own kind: radiation, a psychic crush, a
 * resonance, an amplified backlash. It is {@code heroesevolved:power}, which behaves as vanilla indirect magic does (it
 * passes armour and wolf armour, it panics animals, it counts as {@code c:is_magic}) but is not in
 * {@code minecraft:witch_resistant_to}. Every power once used vanilla indirect magic, so witches took 15% of it, and a
 * few hits had no attacker, so their kills gave no experience or player loot and no foe fought back (December 2026).
 *
 * <p>Always name who did it. A creature's own powers (gifted mobs, bosses) keep their own sources.</p>
 */
public final class PowerDamage {
    public static final ResourceKey<DamageType> POWER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "power"));

    private PowerDamage() {}

    /** A power's hit by {@code attacker}, who is credited with it. */
    public static DamageSource of(Entity attacker) {
        return of(attacker, attacker);
    }

    /** A power's hit carried by {@code direct} (a field, a shard) for {@code attacker}. Vanilla indirect magic if a datapack removed ours. */
    public static DamageSource of(Entity direct, Entity attacker) {
        Entity any = attacker != null ? attacker : direct;
        var own = any.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(POWER);
        return own.isPresent() ? new DamageSource(own.get(), direct, attacker) : any.damageSources().indirectMagic(direct, attacker);
    }
}
