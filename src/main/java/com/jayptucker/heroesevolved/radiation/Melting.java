package com.jayptucker.heroesevolved.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/** What a finger's heat does to one block: boils, thaws, melts, dries, lights and smelts it. */
final class Melting {
    private Melting() {}

    static ItemStack smelted(ServerLevel level, ItemStack in) {
        if (in.isEmpty()) return ItemStack.EMPTY;
        var input = new net.minecraft.world.item.crafting.SingleRecipeInput(in.copyWithCount(1));
        return level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level)
                .map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }
    /** Something raw. */
    static boolean food(ServerLevel level, ItemStack in) { return !in.isEmpty() && in.has(net.minecraft.core.component.DataComponents.FOOD) && !smelted(level, in).isEmpty(); }
    /** Cooks or smelts up to {@code most} of what's lying there. False if it doesn't. */
    static boolean cook(ServerLevel level, ItemEntity item, int most) {
        ItemStack in = item.getItem(), out = smelted(level, in);
        if (out.isEmpty()) return false;
        int n = Math.min(most, in.getCount());
        Vec3 at = item.position();
        ItemStack left = in.copy();
        left.shrink(n);
        out = out.copyWithCount(out.getCount() * n);
        ItemEntity done = new ItemEntity(level, at.x, at.y, at.z, out, 0, .08, 0);
        done.setDefaultPickUpDelay();
        level.addFreshEntity(done);
        if (left.isEmpty()) item.discard(); else item.setItem(left);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + .2, at.z, 4, .1, .1, .1, .01);
        return true;
    }
    private static boolean ice(BlockState s) { return s.is(net.minecraft.tags.BlockTags.ICE); }
    static boolean snow(BlockState s) { return s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW); }
    private static boolean lights(BlockState s) {
        return net.minecraft.world.level.block.CampfireBlock.canLight(s) || net.minecraft.world.level.block.CandleBlock.canLight(s) || net.minecraft.world.level.block.CandleCakeBlock.canLight(s);
    }
    /** How long it takes, or 0 if a finger won't do it. */
    static int ticks(ServerLevel level, BlockPos pos, BlockState s) {
        if (lights(s) || s.is(Blocks.TNT)) return 5;
        if (s.is(Blocks.WATER) || snow(s) || s.is(Blocks.WET_SPONGE) || s.is(Blocks.MUD)) return 6;
        if (ice(s)) return 10;
        if (s.is(Blocks.IRON_DOOR) || s.is(Blocks.IRON_TRAPDOOR) || s.is(Blocks.IRON_BARS) || s.is(Blocks.CHAIN)) return 16;
        if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, pos) < 0) return 0;
        return smelted(level, new ItemStack(s.getBlock())).isEmpty() ? 0 : 14;
    }
    static void melt(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState s) {
        Vec3 at = Vec3.atCenterOf(pos);
        if (lights(s)) level.setBlock(pos, s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), 11);
        else if (s.is(Blocks.TNT)) { net.minecraft.world.level.block.TntBlock.explode(level, pos); level.removeBlock(pos, false); }
        else if (s.is(Blocks.WATER) || snow(s)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        else if (s.is(Blocks.WET_SPONGE)) level.setBlock(pos, Blocks.SPONGE.defaultBlockState(), 3);
        else if (s.is(Blocks.MUD)) level.setBlock(pos, Blocks.PACKED_MUD.defaultBlockState(), 3);
        else if (ice(s)) level.setBlock(pos, level.dimensionType().ultraWarm() ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), 3);
        else if (s.is(Blocks.IRON_DOOR) || s.is(Blocks.IRON_TRAPDOOR) || s.is(Blocks.IRON_BARS) || s.is(Blocks.CHAIN)) level.destroyBlock(pos, true, p);
        else {
            ItemStack out = smelted(level, new ItemStack(s.getBlock()));
            if (out.getItem() instanceof net.minecraft.world.item.BlockItem block) level.setBlock(pos, block.getBlock().defaultBlockState(), 3);
            else { level.destroyBlock(pos, false, p); net.minecraft.world.level.block.Block.popResource(level, pos, out); }
        }
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + .3, at.z, 5, .3, .3, .3, .02);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.PLAYERS, .8F, .9F);
    }
}
