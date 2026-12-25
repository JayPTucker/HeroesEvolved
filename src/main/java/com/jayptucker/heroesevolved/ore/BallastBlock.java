package com.jayptucker.heroesevolved.ore;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Block of Ballast. It falls, and what it falls on is hurt as by an anvil, only more. While it stands, hostile flyers over
 * it are dragged down to it and nobody near it is knocked about ({@link Weight}).
 */
public final class BallastBlock extends FallingBlock {
    public static final MapCodec<BallastBlock> CODEC = simpleCodec(BallastBlock::new);
    /** Hurt for each block it fell, and the most it does. */
    public static final float CRUSH = 3;
    public static final int MOST = 60;
    /** How often it reaches for what flies over it. */
    static final int EVERY = 5;

    public BallastBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<? extends FallingBlock> codec() { return CODEC; }

    @Override protected void falling(FallingBlockEntity falling) { falling.setHurtsEntities(CRUSH, MOST); }

    @Override public void onLand(Level level, BlockPos pos, BlockState state, BlockState into, FallingBlockEntity falling) {
        if (!falling.isSilent()) level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1, .55F);
    }

    @Override public DamageSource getFallDamageSource(Entity entity) { return entity.damageSources().anvil(entity); }

    /** Its own tick: down, if there is nothing under it; else a pull on whatever flies above. */
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (!level.getBlockState(pos).is(this)) return;
        Weight.drag(level, pos);
        level.scheduleTick(pos, this, EVERY);
    }

    @Override public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) { return 0xFF2B2A2E; }
}
