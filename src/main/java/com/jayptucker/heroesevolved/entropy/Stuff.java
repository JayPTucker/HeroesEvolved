package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a thing is made of, as an edge finds it: how fast it goes ({@link #speed}, 1 being skin) and what colour it goes
 * (the client's {@code Ageing}). {@link #NEVER} is gold, glass, obsidian and wax, which the edge goes round.
 */
public enum Stuff {
    FLESH(1), IRON(1.5), COPPER(1.3), WOOD(1.15), LEATHER(1.1), STONE(.7), BONE(.8), HARD(.5), NEVER(0);

    public static final Stuff[] ALL = values();
    public final double speed;
    Stuff(double speed) { this.speed = speed; }

    public boolean metal() { return this == IRON || this == COPPER; }

    /** By its name: every mod names its iron iron. {@code otherwise} when the name says nothing. */
    private static Stuff named(String id, Stuff otherwise) {
        if (id.contains("gold") || id.contains("gilded") || id.contains("glass") || id.contains("obsidian") || id.contains("waxed")) return NEVER;
        if (id.contains("netherite") || id.contains("diamond") || id.contains("emerald") || id.contains("helixite") || id.contains("aerolite")) return HARD;
        if (id.contains("copper")) return COPPER;
        if (id.contains("iron") || id.contains("steel") || id.contains("chain") || id.contains("anvil") || id.contains("rail") || id.contains("machine") || id.contains("tacz") || id.contains("shears") || id.contains("bucket")) return IRON;
        if (id.contains("leather") || id.contains("cloth") || id.contains("wool") || id.contains("suit") || id.contains("rope")) return LEATHER;
        if (id.contains("bone") || id.contains("skull")) return BONE;
        if (id.contains("stone") || id.contains("brick") || id.contains("deepslate")) return STONE;
        if (id.contains("wood") || id.contains("plank") || id.contains("log") || id.contains("bow") || id.contains("stick") || id.contains("shield")) return WOOD;
        return otherwise;
    }

    public static Stuff of(ItemStack stack, Stuff otherwise) {
        if (stack.isEmpty()) return otherwise;
        if (Wax.on(stack) > 0) return NEVER;
        if (PowerWeapons.gunId(stack) != null) return IRON;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return named(id.getNamespace().equals("tacz") ? "tacz" : id.getPath(), otherwise == FLESH ? WOOD : otherwise);
    }

    public static Stuff of(BlockState state) {
        Stuff named = named(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), null);
        if (named != null) return named;
        SoundType sound = state.getSoundType();
        if (sound == SoundType.GLASS) return NEVER;
        if (sound == SoundType.METAL || sound == SoundType.NETHERITE_BLOCK || sound == SoundType.LANTERN) return IRON;
        if (sound == SoundType.COPPER) return COPPER;
        if (sound == SoundType.WOOL) return LEATHER;
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) return WOOD;
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return STONE;
        return FLESH;
    }

    /** Made of metal from end to end: a golem, a drone, a turret. */
    public static boolean machine(LivingEntity body) {
        if (body instanceof IronGolem) return true;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).getPath();
        return id.contains("drone") || id.contains("robot") || id.contains("turret") || id.contains("sentry") || id.contains("mech");
    }

    /** What the body itself is made of. */
    public static Stuff self(LivingEntity body) { return machine(body) ? IRON : body instanceof AbstractSkeleton ? BONE : FLESH; }

    /** What stands at {@code place} on {@code body}: what is worn or held there, or the body itself. */
    public static Stuff at(LivingEntity body, Place place) {
        Stuff self = self(body);
        return switch (place) {
            case HOLDS -> of(body.getMainHandItem().isEmpty() ? body.getOffhandItem() : body.getMainHandItem(), self);
            case HEAD -> of(body.getItemBySlot(EquipmentSlot.HEAD), self);
            case CHEST -> of(body.getItemBySlot(EquipmentSlot.CHEST), self);
            case LEGS -> {
                ItemStack legs = body.getItemBySlot(EquipmentSlot.LEGS);
                yield of(legs.isEmpty() ? body.getItemBySlot(EquipmentSlot.FEET) : legs, self);
            }
        };
    }

    /** The things worn or held at a place. */
    public static EquipmentSlot[] slots(Place place) {
        return switch (place) {
            case HOLDS -> new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
            case HEAD -> new EquipmentSlot[]{EquipmentSlot.HEAD};
            case CHEST -> new EquipmentSlot[]{EquipmentSlot.CHEST};
            case LEGS -> new EquipmentSlot[]{EquipmentSlot.LEGS, EquipmentSlot.FEET};
        };
    }
}
