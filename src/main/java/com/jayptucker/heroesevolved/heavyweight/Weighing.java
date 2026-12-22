package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What everything weighs, in the only place that says so. The tags are the table (data/heroesevolved/tags, by entity type
 * and by block), so a server or another mod's pack can change it; anything untagged is weighed by its size. No move works
 * out a weight for itself.
 */
public final class Weighing {
    private static TagKey<EntityType<?>> bodies(String name) { return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name)); }
    private static TagKey<Block> blocks(String name) { return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name)); }
    public static final TagKey<EntityType<?>> TWO = bodies("weighs_two"), THREE = bodies("weighs_three"), FOUR = bodies("weighs_four"), SIX = bodies("weighs_six"),
            /** Never lifted by anyone: scenery that is an entity, and what belongs to a scene. */
            NEVER = bodies("never_lifted");
    public static final TagKey<Block> TWO_BLOCK = blocks("weighs_two"), HALF_BLOCK = blocks("weighs_half"), NEVER_BLOCK = blocks("never_lifted"),
            /** Comes up with everything still in it (Moving Day). */
            STORE = blocks("lifted_whole"),
            /** What a foot sinks in: every weight slows twice as much on it. */
            SOFT = blocks("soft_ground");
    /** A tree, and a slab of the ground, whatever they are made of. */
    public static final int TREE = 3, SLAB = 3;

    private Weighing() {}

    public static int of(Entity e) {
        int w = own(e);
        for (Entity rider : e.getPassengers()) w += e instanceof LivingEntity ? 1 : Math.max(1, own(rider));
        return light(e.level(), w);
    }
    private static int own(Entity e) {
        EntityType<?> type = e.getType();
        int w = type.is(SIX) ? 6 : type.is(FOUR) ? 4 : type.is(THREE) ? 3 : type.is(TWO) ? 2 : bySize(e);
        return e instanceof LivingEntity body && w == 1 && plated(body) ? 2 : w;
    }
    private static int bySize(Entity e) {
        double size = e.getBbWidth() * (double) e.getBbWidth() * e.getBbHeight();
        return size < 2.4 ? 1 : size < 6 ? 2 : size < 16 ? 3 : size < 40 ? 4 : 6;
    }
    /** In a full suit of iron or better. */
    public static boolean plated(LivingEntity body) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = body.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ArmorItem armor) || armor.getMaterial().is(ArmorMaterials.LEATHER)
                    || armor.getDefense() < ((ArmorItem) (slot == EquipmentSlot.HEAD ? net.minecraft.world.item.Items.IRON_HELMET : slot == EquipmentSlot.CHEST ? net.minecraft.world.item.Items.IRON_CHESTPLATE
                    : slot == EquipmentSlot.LEGS ? net.minecraft.world.item.Items.IRON_LEGGINGS : net.minecraft.world.item.Items.IRON_BOOTS)).getDefense()) return false;
        }
        return true;
    }
    public static int of(Level level, BlockState state) { return light(level, state.is(HALF_BLOCK) ? 1 : state.is(TWO_BLOCK) ? 2 : 1); }

    /** Where things weigh half: the End, and the new world's. */
    public static boolean lighter(Level level) { return level.dimension() == Level.END || level.dimension() == NewWorld.END; }
    public static int light(Level level, int weight) { return lighter(level) ? (weight + 1) / 2 : weight; }
}
