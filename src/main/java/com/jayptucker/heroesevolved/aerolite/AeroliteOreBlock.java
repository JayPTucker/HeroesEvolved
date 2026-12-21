package com.jayptucker.heroesevolved.aerolite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Aerolite ore: End stone threaded with pale pearl-violet crystal. Matter from the floating islands that still
 * remembers them, so motes drift up off any open face. Needs a diamond pickaxe; drops Raw Aerolite. See
 * docs/aerolite.md.
 */
public class AeroliteOreBlock extends DropExperienceBlock {
    public AeroliteOreBlock(IntProvider xp, Properties properties) {
        super(xp, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        Direction face = Direction.getRandom(random);
        BlockPos beside = pos.relative(face);
        if (level.getBlockState(beside).isSolidRender(level, beside)) return;
        AeroliteMotes.rise(level, pos, face, random, 0.6F);
    }
}
