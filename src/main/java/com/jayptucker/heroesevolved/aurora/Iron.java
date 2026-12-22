package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What the field can hold: the one question every Aurora move asks. Packs extend it through the {@code iron} tags. */
public final class Iron {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "iron");
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, ID);
    public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, ID);
    public static final TagKey<EntityType<?>> ENTITIES = TagKey.create(Registries.ENTITY_TYPE, ID);
    public static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** How hard the field takes hold of living blood alone, of one worn piece of iron, and the most it can. */
    public static final double BLOOD = .45, PIECE = .22, MOST = 1.5;

    private Iron() {}

    public static boolean is(BlockState state) { return state.is(BLOCKS); }
    public static boolean is(ItemStack stack) { return !stack.isEmpty() && stack.is(ITEMS); }

    public static int pieces(LivingEntity body) {
        int n = 0;
        for (EquipmentSlot slot : ARMOUR) if (is(body.getItemBySlot(slot))) n++;
        return n;
    }

    public static boolean armed(LivingEntity body) { return is(body.getMainHandItem()) || is(body.getOffhandItem()); }

    /** Wears or is made of iron. */
    public static boolean armoured(Entity e) { return e.getType().is(ENTITIES) || e instanceof LivingEntity body && pieces(body) > 0; }

    /** A thing with no life in it the field can throw about. */
    public static boolean loose(Entity e) {
        return e instanceof ItemEntity item && is(item.getItem()) || e instanceof FallingBlockEntity f && is(f.getBlockState())
                || !(e instanceof LivingEntity) && e.getType().is(ENTITIES);
    }

    /** How hard the field holds it: weakly by the blood, harder by every piece of iron it wears. */
    public static double grip(LivingEntity body) {
        double grip = BLOOD + PIECE * pieces(body) + (armed(body) ? .1 : 0);
        if (body.getType().is(ENTITIES)) grip = Math.max(grip, 1.2);
        if (AuroraField.magnetized(body)) grip += .35;
        // A Worldwalker's shard in them is as good as armour.
        if (com.jayptucker.heroesevolved.worldwalking.Seams.stuck(body)) grip += .35;
        return Math.min(MOST, grip);
    }

    /** The planet's own field: thin in the Nether, none beneath you in the End. */
    public static double field(Level level) { return level.dimension() == Level.NETHER ? .8 : level.dimension() == Level.END ? .65 : 1; }

    /** Iron in the ground or on it just under someone's feet. */
    public static boolean under(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy >= -4; dy--) {
            BlockPos at = feet.offset(dx, dy, dz);
            if (p.level().hasChunkAt(at) && is(p.level().getBlockState(at))) return true;
        }
        return false;
    }

    /** How much iron is round someone, 0 to 1: blocks near enough to feel (a sample, asked once a second). */
    public static double around(ServerPlayer p) {
        int found = 0;
        BlockPos feet = p.blockPosition();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (!p.level().hasChunkAt(at.set(feet.getX() + dx, feet.getY(), feet.getZ() + dz))) continue;
            for (int dy = -2; dy <= 3; dy++) {
                at.set(feet.getX() + dx, feet.getY() + dy, feet.getZ() + dz);
                if (is(p.level().getBlockState(at)) && ++found >= 6) return 1;
            }
        }
        return found / 6.0;
    }

    /** The nearest iron block to a point within {@code radius}, or null. */
    public static BlockPos nearest(Level level, Vec3 from, int radius) {
        BlockPos centre = BlockPos.containing(from), best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos at : BlockPos.withinManhattan(centre, radius, radius, radius)) {
            double d = at.distToCenterSqr(from);
            if (d >= least || d > radius * radius || !level.hasChunkAt(at) || !is(level.getBlockState(at))) continue;
            least = d; best = at.immutable();
            if (d < 2.5) break;
        }
        return best;
    }
}
