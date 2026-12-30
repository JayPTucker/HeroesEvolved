package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;

/**
 * What grows where something broke. Which of the five it is comes from what did it: tags, how it got there and what was in their hand,
 * never a name. Fire and lightning leave char, blades and claws leave plate, falls, fists and blasts leave bone, anything that sticks in
 * leaves barbs, and poison and magic turn the blood bitter. Whatever nobody has a word for is bone.
 */
public enum Growth {
    CHAR, PLATE, BONE, BARBS, BITTER;

    public static final Growth[] ALL = values();
    /** The order the parts are in everywhere: {@link BodyService.Limb}'s four, then the rest of them. */
    public enum Part {
        RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, BODY;
        public static final Part[] ALL = values();
        public boolean arm() { return this == RIGHT_ARM || this == LEFT_ARM; }
        public boolean leg() { return this == RIGHT_LEG || this == LEFT_LEG; }
        public @Nullable BodyService.Limb limb() { return this == BODY ? null : BodyService.Limb.values()[ordinal()]; }
        /** The one across from it. */
        public Part other() { return switch (this) { case RIGHT_ARM -> LEFT_ARM; case LEFT_ARM -> RIGHT_ARM; case RIGHT_LEG -> LEFT_LEG; case LEFT_LEG -> RIGHT_LEG; case BODY -> RIGHT_ARM; }; }
    }

    /** What hits with weight and not an edge; what sticks in; and what grows nothing at all. */
    public static final TagKey<EntityType<?>> BLUNT = TagKey.create(Registries.ENTITY_TYPE, id("hits_blunt"));
    public static final TagKey<DamageType> STICKS = TagKey.create(Registries.DAMAGE_TYPE, id("grows_barbs")), NOTHING = TagKey.create(Registries.DAMAGE_TYPE, id("grows_nothing")),
            BURNS = TagKey.create(Registries.DAMAGE_TYPE, id("grows_char")), POISONS = TagKey.create(Registries.DAMAGE_TYPE, id("grows_bitter"));
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    /** What this harm grows into, or null for the slow ones: hunger, water, cold and the void leave nothing to grow from. */
    public static @Nullable Growth of(DamageSource s) {
        if (s.is(NOTHING) || s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypeTags.IS_FREEZING) || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return null;
        if (s.is(BURNS) || s.is(DamageTypeTags.IS_FIRE) || s.is(DamageTypeTags.IS_LIGHTNING) || com.jayptucker.heroesevolved.pyro.PyroService.fiery(s)) return CHAR;
        if (s.is(STICKS)) return BARBS;
        if (s.is(POISONS) || s.is(DamageTypeTags.WITCH_RESISTANT_TO)) return BITTER;
        if (s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypes.FLY_INTO_WALL)) return BONE;
        if (s.is(DamageTypeTags.IS_PROJECTILE) || s.getDirectEntity() instanceof Projectile) return BARBS;
        if (!(s.getEntity() instanceof LivingEntity by) || s.getDirectEntity() != by) return BONE;
        var held = by.getMainHandItem();
        if (held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES) || held.is(ItemTags.PICKAXES) || held.is(ItemTags.HOES) || held.is(net.minecraft.world.item.Items.TRIDENT)) return PLATE;
        return by instanceof net.minecraft.world.entity.player.Player || by.getType().is(BLUNT) ? BONE : PLATE;
    }
}
